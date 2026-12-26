package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.items.items.game.CraftedGearItem;
import com.wynntils.models.containers.containers.MasteryTomesContainer;
import com.wynntils.models.items.items.game.GearItem;
import com.wynntils.models.items.items.game.TomeItem;
import com.wynntils.models.stats.type.StatActualValue;
import com.wynntils.models.stats.type.StatType;
import com.wynntils.models.wynnitem.parsing.WynnItemParser;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Ist das neue Teil besser als das, was der Spieler auf diesem Platz trägt? */
public final class Compare {
    public enum Verdict { UPGRADE, DOWNGRADE, SIMILAR, LATER, WORN, BEST, NOT_COMPARED }

    /** before/after = dieses Teil; charBefore/charAfter = Summe über den ganzen Charakter. */
    public record Row(String label, String unit, int before, int after, int charBefore, int charAfter,
                      boolean better) {}

    public record Result(Verdict verdict, String other, List<Row> rows, int pointsBefore, int pointsAfter, String note, double[] change,
                         String set, java.util.function.Supplier<Planner.Fit> fit) {
        public Result(Verdict verdict, String other, List<Row> rows, int pointsBefore, int pointsAfter, String note, double[] change) {
            this(verdict, other, rows, pointsBefore, pointsAfter, note, change, "", () -> null);
        }
    }

    private static final Set<String> RAW_SKILLS =
            Set.of("rawStrength", "rawDexterity", "rawIntelligence", "rawDefence", "rawAgility");
    private static final Set<String> WEAPONS = Set.of("bow", "spear", "dagger", "wand", "relik");

    /** Ein Teil, wie es gerade vorliegt. */
    private record Piece(String name, String slot, Data.Item base, Map<StatType, Integer> stats, boolean crafted,
                         double[] damage, int powderHealth) {}

    private record Cached(long version, long time, Result result) {}

    private static final Map<ItemStack, Cached> CACHE = new WeakHashMap<>();

    /**
     * Alles, was für jeden Vergleich gleich ist (getragene Teile, Waffen, Skillpunkte, Build). Früher wurde das
     * für jeden Platz neu gerechnet, alle 0,7 Sekunden: bei offenem Inventar dutzende Male auf einmal.
     */
    private record Context(long version, Set<ItemStack> wornIds, List<Piece> worn, Data.Build build, int[] assigned,
                           List<WeaponPick.Bow> carried, Map<String, WeaponPick.Bow> seen,
                           Map<WeaponPick.Bow, Piece> pieces, String buildWeapon) {}

    private static Context context;
    private static long version;
    private static String contextKey = "";
    private static long keyCheckedAt;
    /** Wird erhöht, wenn sich etwas ändert, das im Schlüssel nicht steckt (Tomes). */
    private static int manual;

    /** Rechenzeit für die Pfeile auf den Plätzen: höchstens so viel je Bild, der Rest kommt im nächsten. */
    private static final long SLOT_BUDGET_NANOS = 2_000_000L;
    private static long budgetWindow;
    private static long budgetSpent;

    /** Schon gesehene Waffen: liegt eine gerade im Reroll-, Schmiede- oder Marktfenster, ist sie so bekannt. */
    private static final Map<String, Piece> SEEN = new LinkedHashMap<>();
    private static Piece lastWeapon;
    private static String lastOwner;

    private Compare() {}

    /** Tragbare Waffen der eigenen Klasse in der Hand und in der Schnellleiste, je mit ihrem Stack. */
    private static Map<ItemStack, Piece> weapons() {
        String own = weaponOf(Game.cls());
        var inventory = McUtils.player().getInventory();
        List<ItemStack> stacks = new ArrayList<>();
        stacks.add(McUtils.player().getMainHandItem());
        for (int i = 0; i < 9; i++) stacks.add(inventory.getItem(i));
        Map<ItemStack, Piece> out = new LinkedHashMap<>();
        for (ItemStack stack : stacks) {
            Piece p = piece(stack);
            if (p != null && p.slot.equals(own) && (p.base == null || p.base.level <= Game.level())) out.put(stack, p);
        }
        return out;
    }

    /** Regelmäßig aufgerufen, damit die Waffen bekannt sind, bevor man sie aus der Hand gibt. */
    public static void remember() {
        if (!Game.playing()) return;
        if (!java.util.Objects.equals(lastOwner, Game.characterId())) {
            SEEN.clear();
            lastWeapon = null;
            lastOwner = Game.characterId();
        }
        readTomes();
        Map<ItemStack, Piece> held = weapons();
        for (Piece p : held.values()) SEEN.put(p.name, p);
        held.values().stream().max(java.util.Comparator.comparingDouble(Compare::dps))
                .ifPresent(p -> lastWeapon = p);
    }

    /** null, wenn der Stack keine vergleichbare Ausrüstung ist. Für das Teil unter der Maus: immer sofort. */
    public static Result of(ItemStack stack) {
        if (!Game.playing()) return null;
        refreshKey();
        Cached cached = CACHE.get(stack);
        long now = System.currentTimeMillis();
        // Unter der Maus etwas öfter frisch, weil Wynntils Pulver erst nach dem Seitenwechsel kennt
        if (cached != null && cached.version == version && now - cached.time < 3000) return cached.result;
        return store(stack, now);
    }

    /**
     * Für die Pfeile auf den Plätzen. Rechnet nur, solange in diesem Bild noch Zeit übrig ist; sonst bleibt bis
     * zum nächsten Bild das alte Ergebnis stehen (oder vorerst kein Pfeil).
     */
    public static Result forSlot(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !Game.playing()) return null;
        refreshKey();
        Cached cached = CACHE.get(stack);
        long now = System.currentTimeMillis();
        if (cached != null && cached.version == version && now - cached.time < 60_000) return cached.result;
        long start = System.nanoTime();
        if (start - budgetWindow > 16_000_000L) {
            budgetWindow = start;
            budgetSpent = 0;
        }
        if (budgetSpent > SLOT_BUDGET_NANOS) return cached == null ? null : cached.result;
        Result result = store(stack, now);
        budgetSpent += System.nanoTime() - start;
        return result;
    }

    private static Result store(ItemStack stack, long now) {
        Result result = compute(stack);
        CACHE.put(stack, new Cached(version, now, result));
        return result;
    }

    /** Alle Urteile neu rechnen lassen. */
    static void invalidate() {
        manual++;
        keyCheckedAt = 0;
    }

    /**
     * Prüft höchstens viermal pro Sekunde, ob sich der Stand geändert hat. Billig: nur Namen und Kennungen der
     * Teile, nichts wird ausgelesen oder gerechnet.
     */
    private static void refreshKey() {
        long now = System.currentTimeMillis();
        if (now - keyCheckedAt < 250) return;
        keyCheckedAt = now;
        StringBuilder key = new StringBuilder();
        Data.Build reference = Game.reference();
        key.append(Game.characterId()).append('|').append(Game.level()).append('|').append(Game.luxury())
                .append('|').append(reference == null ? "-" : reference.id).append('|').append(Lang.de())
                .append('|').append(manual).append('|');
        for (ItemStack stack : Game.wornStacks()) key.append(System.identityHashCode(stack)).append(',');
        key.append('|').append(System.identityHashCode(McUtils.player().getMainHandItem()));
        var inventory = McUtils.player().getInventory();
        for (int i = 0; i < 9; i++) key.append(',').append(System.identityHashCode(inventory.getItem(i)));
        key.append('|').append(String.join(",", SEEN.keySet()))
                .append('|').append(lastWeapon == null ? "-" : lastWeapon.name);
        String now_ = key.toString();
        if (!now_.equals(contextKey)) {
            contextKey = now_;
            version++;
            context = null;
        }
    }

    /** Das Gemeinsame aller Vergleiche, einmal je Stand. */
    private static Context context() {
        if (context != null && context.version == version) return context;
        remember();
        String own = weaponOf(Game.cls());
        Set<ItemStack> wornIds = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        List<Piece> worn = new ArrayList<>();
        for (ItemStack other : Game.wornStacks()) {
            Piece p = piece(other);
            if (p != null && p.slot.equals(own)) continue;
            if (p != null) {
                worn.add(p);
                wornIds.add(other);
            }
        }
        // Bewertet wird nach dem Build, dem man folgt, sonst nach dem, der am besten zum Stand passt
        Data.Build build = Game.reference();
        int[] assigned = build == null ? null : Planner.skillPoints(build, Game.wornGear(), Game.level());
        if (assigned == null) {
            assigned = new int[5];
            java.util.Arrays.fill(assigned, Planner.skillBudget(Game.level()) / 5);
        }
        // Maßstab ist die stärkste eigene Waffe, egal welche gerade in der Hand ist
        List<WeaponPick.Bow> carried = new ArrayList<>();
        Map<String, WeaponPick.Bow> seen = new LinkedHashMap<>();
        Map<WeaponPick.Bow, Piece> pieces = new java.util.IdentityHashMap<>();
        for (var entry : weapons().entrySet()) {
            WeaponPick.Bow bow = bow(entry.getKey(), entry.getValue(), worn, assigned, build);
            carried.add(bow);
            pieces.put(bow, entry.getValue());
        }
        for (Piece p : SEEN.values()) {
            WeaponPick.Bow bow = bow(p, p, worn, assigned, build);
            seen.put(p.name, bow);
            pieces.put(bow, p);
        }
        String buildWeapon = build == null ? null
                : build.gear[Planner.bandIndex(Game.level())][Game.luxury() ? 1 : 0][0];
        context = new Context(version, wornIds, List.copyOf(worn), build, assigned, List.copyOf(carried), seen,
                pieces, buildWeapon);
        return context;
    }

    /** Name eines identifizierten Ausrüstungsteils (Wynntils merkt sich die Erkennung am Stack: billig). */
    public static String nameOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        return Models.Item.asWynnItem(stack, GearItem.class).map(GearItem::getName).orElse(null);
    }

    private static Piece piece(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        var gear = Models.Item.asWynnItem(stack, GearItem.class);
        if (gear.isPresent()) {
            GearItem item = gear.get();
            if (item.isUnidentified()) return null;
            Data.Item base = Data.items.get(item.getName());
            if (base == null) return null;
            double[] damage = base.el == null ? null : damage(stack, item, base);
            int powderHealth = base.el == null ? powderHealth(stack, item, base) : 0;
            return new Piece(item.getName(), base.slot, base, stats(item.getIdentifications()), false, damage,
                    powderHealth);
        }
        var crafted = Models.Item.asWynnItem(stack, CraftedGearItem.class);
        if (crafted.isPresent()) {
            CraftedGearItem item = crafted.get();
            String slot = item.getGearType().name().toLowerCase(java.util.Locale.ROOT);
            return new Piece(item.getName(), slot, null, stats(item.getIdentifications()), true, null, 0);
        }
        return null;
    }

    /** Leben, das Pulver auf der Rüstung dazugeben: wie angezeigt, sonst aus den bekannten Pulvern. */
    private static int powderHealth(ItemStack stack, GearItem item, Data.Item base) {
        if (base.powder == 0) return 0;
        if (WynnItemParser.parseTooltipPage(stack) == 0) {
            try {
                int shown = WynnItemParser.parseItemStackStatsPage(stack, item.getItemInfo().getVariableStatsMap())
                        .health();
                if (shown > base.hp) return shown - base.hp;
            } catch (RuntimeException e) {
                // Tooltip nicht lesbar: unten aus den bekannten Pulvern rechnen
            }
        }
        int health = 0;
        for (var powder : item.getPowders()) {
            var info = Models.Element.getPowderTierInfo(powder.a(), powder.b());
            if (info != null) health += info.health();
        }
        return health;
    }

    /** Tomes gehen nur aus dem geöffneten Tome-Menü hervor; was dort liegt, ist angelegt. */
    private static void readTomes() {
        Store.Character c = Store.state.characters.get(Game.characterId());
        if (Models.Container.getCurrentContainer() instanceof MasteryTomesContainer) {
            Map<String, Integer> sum = new LinkedHashMap<>();
            List<String> names = new java.util.ArrayList<>();
            var menu = McUtils.containerMenu();
            // die letzten 36 Plätze sind das eigene Inventar
            for (int i = 0; i < menu.slots.size() - 36; i++) {
                Models.Item.asWynnItem(menu.getSlot(i).getItem(), TomeItem.class).ifPresent(tome -> {
                    names.add(tome.getName());
                    for (StatActualValue value : tome.getIdentifications()) {
                        int shown = value.statType().displayAsInverted() ? -value.value() : value.value();
                        sum.merge(value.statType().getApiName(), shown, Integer::sum);
                    }
                });
            }
            if (!sum.isEmpty() && c == null) {
                c = new Store.Character();
                Store.state.characters.put(Game.characterId(), c);
            }
            if (c != null && !names.isEmpty() && !names.equals(c.tomeNames)) {
                c.tomeNames = names;
                Store.changed();
            }
            if (c != null && !sum.isEmpty() && !sum.equals(c.tomes)) {
                c.tomes = sum;
                invalidate();
                Game.say(Lang.t("WynnPath: tomes are now included.", "WynnPath: Deine Tomes zählen jetzt mit."));
            }
        }
        Judge.character = c == null || c.tomes == null ? Map.of() : c.tomes;
        String[] keys = {"rawStrength", "rawDexterity", "rawIntelligence", "rawDefence", "rawAgility"};
        int[] points = new int[5];
        for (int i = 0; i < 5; i++) points[i] = Judge.character.getOrDefault(keys[i], 0);
        Planner.tomePoints = points;
    }

    /**
     * Waffenschaden je Element. Zuerst so, wie ihn der Tooltip zeigt (Pulver inbegriffen). Wynntils kennt die
     * Pulver erst, nachdem man die Tooltip-Seite gewechselt hat, deshalb nicht allein darauf verlassen.
     */
    private static double[] damage(ItemStack stack, GearItem item, Data.Item base) {
        if (WynnItemParser.parseTooltipPage(stack) == 0) {
            try {
                var shown = WynnItemParser.parseItemStackStatsPage(stack, item.getItemInfo().getVariableStatsMap());
                double[] out = new double[6];
                for (var pair : shown.damages()) {
                    int element = switch (pair.a().name()) {
                        case "NEUTRAL" -> 0;
                        case "EARTH" -> 1;
                        case "THUNDER" -> 2;
                        case "WATER" -> 3;
                        case "FIRE" -> 4;
                        case "AIR" -> 5;
                        default -> -1;
                    };
                    if (element >= 0) out[element] += (pair.b().low() + pair.b().high()) / 2.0;
                }
                if (Judge.sum(out) > 0) return out;
            } catch (RuntimeException e) {
                // Tooltip nicht lesbar: unten aus Grundwerten und bekannten Pulvern rechnen
            }
        }
        List<int[]> powders = new ArrayList<>();
        for (var powder : item.getPowders()) {
            var info = Models.Element.getPowderTierInfo(powder.a(), powder.b());
            if (info != null) {
                powders.add(new int[]{powder.a().ordinal() + 1, info.min(), info.max(), info.convertedFromNeutral()});
            }
        }
        return Judge.powdered(base.el, powders);
    }

    /** DPS samt Pulvern: Grund-DPS im Verhältnis des tatsächlichen zum Grundschaden. */
    private static double dps(Piece piece) {
        if (piece == null || piece.base == null) return 0;
        double plain = Judge.sum(piece.base.el);
        return plain > 0 && piece.damage != null
                ? piece.base.dps * Judge.sum(piece.damage) / plain : piece.base.dps;
    }

    private static Map<StatType, Integer> stats(List<StatActualValue> values) {
        Map<StatType, Integer> out = new LinkedHashMap<>();
        for (StatActualValue value : values) {
            if (!RAW_SKILLS.contains(value.statType().getApiName())) {
                // Zauberkosten speichert Wynntils umgedreht: hier zählt der Wert, den das Spiel anzeigt
                int shown = value.statType().displayAsInverted() ? -value.value() : value.value();
                out.put(value.statType(), shown);
            }
        }
        return out;
    }

    private static WeaponPick.Bow bow(Object key, Piece piece, List<Piece> rest, int[] assigned, Data.Build build) {
        List<Judge.Gear> with = new ArrayList<>();
        for (Piece p : rest) with.add(gear(p));
        with.add(gear(piece));
        return new WeaponPick.Bow(key, piece.name, piece.stats, Judge.profile(with, assigned, build, Game.level())[0]);
    }

    private static Result strongestAlone(Piece piece) {
        return new Result(Verdict.BEST, null, List.of(), 0, 0, "", null, "",
                once(() -> usedBy(Game.cls(), piece.name)));
    }

    private static Result worn(Piece piece) {
        return new Result(Verdict.WORN, null, List.of(), 0, 0, Lang.t("Equipped", "Angelegt"), null, "",
                once(() -> usedBy(Game.cls(), piece.name)));
    }

    /** Ohne Vergleich: nur die Builds, die das Teil selbst verwenden. */
    private static Planner.Fit usedBy(String cls, String item) {
        return Planner.fit(cls, item, Game.reference(), build -> null);
    }

    private static String classOf(String slot) {
        for (Data.Build build : Data.builds) {
            if (slot.equals(weaponOf(build.cls))) return build.cls;
        }
        return "";
    }

    private static Result compute(ItemStack stack) {
        Piece candidate = piece(stack);
        if (candidate == null) return null;
        String slot = candidate.slot;
        boolean weapon = WEAPONS.contains(slot);
        if (weapon && !slot.equals(weaponOf(Game.cls()))) {
            return new Result(Verdict.NOT_COMPARED, null, List.of(), 0, 0,
                    Lang.t("Weapon of another class", "Waffe einer anderen Klasse"), null, "",
                    once(() -> usedBy(classOf(slot), candidate.name)));
        }
        Context ctx = context();
        if (ctx.wornIds.contains(stack)) return worn(candidate);
        List<Piece> worn = new ArrayList<>(ctx.worn);
        Data.Build build = ctx.build;
        int[] assigned = ctx.assigned.clone();
        List<WeaponPick.Bow> carried = ctx.carried;
        Map<String, WeaponPick.Bow> seen = ctx.seen;
        Map<WeaponPick.Bow, Piece> pieces = ctx.pieces;
        String buildWeapon = ctx.buildWeapon;
        WeaponPick.Pick pick = WeaponPick.pick(weapon ? bow(stack, candidate, worn, assigned, build) : null,
                carried, seen, buildWeapon);
        boolean strongest = pick.strongest();
        Piece best = pick.reference() == null ? null : pieces.get(pick.reference());
        Piece remembered = best != null && !carried.contains(pick.reference()) ? best : null;
        if (best == null) {
            if (strongest) return strongestAlone(candidate);
            best = lastWeapon;
            remembered = lastWeapon;
        }
        if (best == null) {
            // Ohne Waffe wäre jeder Schadensvergleich Unsinn
            return new Result(Verdict.NOT_COMPARED, null, List.of(), 0, 0,
                    Lang.t("Put your weapon in the hotbar to compare",
                            "Zum Vergleichen die Waffe in die Schnellleiste legen"), null);
        }
        worn.add(best);
        // Welches Teil man ersetzen würde: bei zwei Ringen der, bei dem der Tausch am meisten bringt
        List<Piece> same = worn.stream().filter(p -> p.slot.equals(slot)).toList();
        List<Piece> options = new ArrayList<>();
        if (same.isEmpty() || (slot.equals("ring") && same.size() < 2)) options.add(null);
        else options.addAll(same);
        Piece old = null;
        Judge.Verdict judged = null;
        for (Piece option : options) {
            List<Judge.Gear> now = new ArrayList<>();
            List<Judge.Gear> next = new ArrayList<>();
            for (Piece p : worn) {
                now.add(gear(p));
                if (p != option) next.add(gear(p));
            }
            next.add(gear(candidate));
            Judge.Verdict v = judge(now, next, worn, option, candidate, assigned, build);
            if (judged == null || v.total() > judged.total()) {
                judged = v;
                old = option;
            }
        }
        Verdict verdict = switch (judged.outcome()) {
            case UPGRADE -> Verdict.UPGRADE;
            case DOWNGRADE -> Verdict.DOWNGRADE;
            case SIMILAR -> Verdict.SIMILAR;
        };

        List<Data.Item> before = new ArrayList<>();
        List<Data.Item> after = new ArrayList<>();
        for (Piece p : worn) {
            if (p.base == null) continue;
            before.add(p.base);
            if (p != old) after.add(p.base);
        }
        if (candidate.base != null) after.add(candidate.base);
        int[] needBefore = Planner.minimum(before);
        int[] needAfter = Planner.minimum(after);
        int pointsBefore = needBefore == null ? -1 : java.util.Arrays.stream(needBefore).sum();
        int pointsAfter = needAfter == null ? -1 : java.util.Arrays.stream(needAfter).sum();
        String note = "";
        int required = candidate.base == null ? 0 : candidate.base.level;
        if (pointsAfter < 0 || pointsAfter > Planner.skillBudget(200)) {
            note = Lang.t("Needs too many skill points with your gear", "Zu viele Skillpunkte für deine Ausrüstung");
            if (verdict == Verdict.UPGRADE) verdict = Verdict.LATER;
        } else {
            int forPoints = levelFor(pointsAfter);
            int needed = Math.max(required, forPoints);
            if (needed > Game.level()) {
                note = forPoints > required
                        ? Lang.t("From level " + needed + " (skill points)", "Erst ab Level " + needed + " (Skillpunkte)")
                        : Lang.t("Needs level " + needed, "Braucht Level " + needed);
                if (verdict == Verdict.UPGRADE) verdict = Verdict.LATER;
            }
        }
        if (candidate.crafted || (old != null && old.crafted)) {
            note = Lang.t("Crafted: base values not included", "Gecraftet: Grundwerte fehlen im Vergleich");
        }
        if (note.isEmpty()) note = reskillNote(reskill(worn, old, candidate, assigned, build));
        if (strongest) {
            verdict = Verdict.BEST;
            note = "";
        }
        String other = old == null ? null : old.name;
        if (old != null && old == remembered) other += Lang.t(" (last held)", " (zuletzt geführt)");
        Piece replaced = old;
        List<Judge.Gear> wornNow = new ArrayList<>();
        List<Judge.Gear> wornNext = new ArrayList<>();
        for (Piece p : worn) {
            wornNow.add(gear(p));
            if (p != old) wornNext.add(gear(p));
        }
        wornNext.add(gear(candidate));
        String sets = java.util.stream.Stream
                .of(Judge.setChanges(wornNow, wornNext), Judge.majorChanges(wornNow, wornNext))
                .filter(text -> !text.isEmpty()).collect(java.util.stream.Collectors.joining("\n"));
        return new Result(verdict, other, rows(candidate, old, worn), pointsBefore,
                pointsAfter, note, judged.change(), sets, once(() -> suits(candidate, replaced, worn, build)));
    }

    /** Für wie viele Builds der Klasse der Tausch mit der jetzigen Ausrüstung ein Gewinn ist. */
    private static Planner.Fit suits(Piece candidate, Piece old, List<Piece> worn, Data.Build reference) {
        List<Judge.Gear> now = new ArrayList<>();
        List<Judge.Gear> next = new ArrayList<>();
        for (Piece p : worn) {
            now.add(gear(p));
            if (p != old) next.add(gear(p));
        }
        next.add(gear(candidate));
        List<String> wornGear = Game.wornGear();
        int level = Game.level();
        return Planner.fit(Game.cls(), candidate.name, reference, build -> {
            int[] assigned = Planner.skillPoints(build, wornGear, level);
            if (assigned == null) {
                assigned = new int[5];
                java.util.Arrays.fill(assigned, Planner.skillBudget(level) / 5);
            }
            Judge.Verdict v = judge(now, next, worn, old, candidate, assigned, build);
            return v.outcome() == Judge.Outcome.UPGRADE ? v.change()[v.goal().ordinal()] : null;
        });
    }

    /** Erst rechnen, wenn jemand fragt (nur Karte und Tooltip), dann merken. */
    private static <T> java.util.function.Supplier<T> once(java.util.function.Supplier<T> source) {
        Object[] value = new Object[1];
        return () -> {
            if (value[0] == null) value[0] = source.get();
            @SuppressWarnings("unchecked") T result = (T) value[0];
            return result;
        };
    }

    /** Kleinstes Level, dessen Skillpunkte reichen. */
    static int levelFor(int points) {
        return points <= 0 ? 1 : (points + 1) / 2 + 1;
    }

    /**
     * Passt das neue Teil zur jetzigen Punkteverteilung, bleibt sie. Sonst werden beide Seiten mit neu
     * verteilten Punkten gerechnet, auf dem Level, ab dem man das Teil tragen kann.
     */
    private static Judge.Verdict judge(List<Judge.Gear> now, List<Judge.Gear> next, List<Piece> worn, Piece option,
                                       Piece candidate, int[] assigned, Data.Build build) {
        Points p = reskill(worn, option, candidate, assigned, build);
        if (p == null) return Judge.compare(now, next, assigned, build, Game.level());
        return Judge.compare(now, next, p.before, p.after, build, p.level);
    }

    /** Skillpunkte vor und nach dem Tausch, falls das Teil nur mit anderer Verteilung tragbar ist. */
    private record Points(int[] before, int[] after, int level) {}

    private static Points reskill(List<Piece> worn, Piece option, Piece candidate, int[] assigned, Data.Build build) {
        List<String> names = new ArrayList<>();
        List<String> nextNames = new ArrayList<>();
        List<Data.Item> after = new ArrayList<>();
        for (Piece p : worn) {
            names.add(p.name);
            if (p != option) {
                nextNames.add(p.name);
                if (p.base != null) after.add(p.base);
            }
        }
        nextNames.add(candidate.name);
        if (candidate.base != null) after.add(candidate.base);
        int[] need = Planner.minimum(after);
        int level = Game.level();
        if (candidate.base != null) level = Math.max(level, candidate.base.level);
        if (need != null) level = Math.max(level, levelFor(java.util.Arrays.stream(need).sum()));
        boolean fits = level == Game.level() && need != null;
        for (int i = 0; fits && i < 5; i++) fits = need[i] <= assigned[i];
        if (fits || build == null) return null;
        int[] before = Planner.skillPoints(build, names, level);
        int[] later = Planner.skillPoints(build, nextNames, level);
        return new Points(before == null ? assigned : before, later == null ? assigned : later, level);
    }

    /** Sagt dazu, dass das Urteil neu verteilte Skillpunkte voraussetzt, sonst leer. */
    private static String reskillNote(Points p) {
        if (p == null || java.util.Arrays.equals(p.before, p.after)) return "";
        String[] names = Lang.t("Str,Dex,Int,Def,Agi", "St,Ge,In,Ve,Ag").split(",");
        List<String> out = new ArrayList<>();
        for (int i = 0; i < 5; i++) out.add(names[i] + " " + p.after[i]);
        return Lang.t("Only after reskilling: ", "Nur umgeskillt: ") + String.join(" · ", out);
    }

    private static Judge.Gear gear(Piece piece) {
        Map<String, Integer> byName = new LinkedHashMap<>();
        piece.stats.forEach((type, value) -> byName.put(type.getApiName(), value));
        if (piece.powderHealth > 0) byName.merge("rawHealth", piece.powderHealth, Integer::sum);
        return new Judge.Gear(byName, piece.base, piece.damage);
    }

    /** "Schaden +27% · Tempo -13%": zuerst das Ziel des Builds, dann die größten übrigen Änderungen. */
    public static String summary(Result result, int max) {
        if (result.change() == null) return "";
        Data.Build build = Game.reference();
        return java.util.Arrays.stream(Judge.Axis.values())
                .filter(a -> Math.abs(result.change()[a.ordinal()]) >= (a == Judge.goal(build) ? 0.005 : 0.02)
                        && Judge.weight(build, a) >= 0.1)
                .sorted((a, b) -> a == Judge.goal(build) ? -1 : b == Judge.goal(build) ? 1
                        : Double.compare(Judge.weight(build, b) * Math.abs(result.change()[b.ordinal()]),
                                Judge.weight(build, a) * Math.abs(result.change()[a.ordinal()])))
                .limit(max)
                .map(a -> Judge.name(a) + " " + percent(result.change()[a.ordinal()]))
                .collect(java.util.stream.Collectors.joining(" · "));
    }

    public static String percent(double change) {
        long value = Math.round(change * 100);
        return (value > 0 ? "+" : "") + value + "%";
    }

    private static List<Row> rows(Piece now, Piece old, List<Piece> worn) {
        List<Row> rows = new ArrayList<>();
        int hpOld = old == null || old.base == null ? 0 : old.base.hp;
        int hpNew = now.base == null ? 0 : now.base.hp;
        if (hpOld != 0 || hpNew != 0) {
            int total = worn.stream().mapToInt(p -> p.base == null ? 0 : p.base.hp).sum();
            rows.add(new Row(Lang.t("Health", "Leben"), "", hpOld, hpNew, total, total - hpOld + hpNew,
                    hpNew >= hpOld));
        }
        double dpsOld = dps(old);
        double dpsNew = dps(now);
        if (dpsOld != 0 || dpsNew != 0) {
            int a = (int) Math.round(dpsOld);
            int b = (int) Math.round(dpsNew);
            rows.add(new Row("DPS", "", a, b, a, b, b >= a));
        }
        String[] skills = Lang.de() ? Planner.SKILLS_DE : Planner.SKILLS;
        for (int i = 0; i < 5; i++) {
            int a = old == null || old.base == null ? 0 : old.base.sp[i];
            int b = now.base == null ? 0 : now.base.sp[i];
            if (a == 0 && b == 0) continue;
            int skill = i;
            int total = worn.stream().mapToInt(p -> p.base == null ? 0 : p.base.sp[skill]).sum();
            rows.add(new Row(skills[i], "", a, b, total, total - a + b, b >= a));
        }
        Map<StatType, Integer> union = new LinkedHashMap<>(now.stats);
        if (old != null) old.stats.keySet().forEach(k -> union.putIfAbsent(k, 0));
        for (StatType type : union.keySet()) {
            int a = old == null ? 0 : old.stats.getOrDefault(type, 0);
            int b = now.stats.getOrDefault(type, 0);
            int total = worn.stream().mapToInt(p -> p.stats.getOrDefault(type, 0)).sum();
            boolean better = type.treatAsInverted() != type.displayAsInverted() ? b <= a : b >= a;
            rows.add(new Row(type.getDisplayName(), type.getUnit().getDisplayName(), a, b, total, total - a + b,
                    better));
        }
        return rows;
    }

    private static String weaponOf(String cls) {
        return switch (cls) {
            case "warrior" -> "spear";
            case "assassin" -> "dagger";
            case "mage" -> "wand";
            case "shaman" -> "relik";
            default -> "bow";
        };
    }

    /** "Für Archer: besser in 12/48 Builds" und "Geeignet für: ...". Leer, wenn es nichts zu sagen gibt. */
    public static List<String> fitLines(Result result, int names) {
        Planner.Fit fit = result.fit().get();
        List<String> lines = new ArrayList<>();
        if (fit == null || fit.total() == 0) return lines;
        if (result.verdict() != Verdict.WORN && result.verdict() != Verdict.BEST
                && result.verdict() != Verdict.NOT_COMPARED) {
            String cls = fit.names().isEmpty() ? Game.cls() : fit.names().get(0).cls;
            cls = Character.toUpperCase(cls.charAt(0)) + cls.substring(1).toLowerCase(java.util.Locale.ROOT);
            lines.add(Lang.t("For " + cls + ": better in ", "Für " + cls + ": besser in ")
                    + fit.better() + "/" + fit.total() + " Builds");
        }
        if (!fit.names().isEmpty()) {
            String list = fit.names().stream().limit(names).map(Data.Build::name)
                    .collect(java.util.stream.Collectors.joining(", "));
            if (fit.names().size() > names) list += " " + Lang.t("and ", "und ") + (fit.names().size() - names)
                    + Lang.t(" more", " weitere");
            lines.add((fit.listed() ? Lang.t("Made for: ", "Geeignet für: ")
                    : Lang.t("Gains most: ", "Bringt am meisten: ")) + list);
        }
        return lines;
    }
}
