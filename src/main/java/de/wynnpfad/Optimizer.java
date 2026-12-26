package de.wynnpfad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Sucht je Level-Stufe die Ausrüstung mit dem meisten Schaden für den gelesenen Ability-Baum.
 * Gleiche Regeln wie tools/optimize.py: Schaden nach der Formel aus {@link Judge}, Skillpunkte müssen aufgehen
 * ({@link Planner#minimum}, höchstens 100 je Skill von Hand) und das Mana darf nicht schlechter werden als mit der
 * jetzigen Ausrüstung, Leben mindestens der gewählte Anteil von jetzt, kein dauernder Lebensabzug und nicht stark
 * gebremst ({@link Judge#burden}). Ein Set (z. B. Morph) bleibt nur, wo es rechnerisch
 * vorne liegt.
 * Reine Rechnung, nichts im Spiel wird ausgelöst. Läuft nur auf Klick in einem eigenen Thread.
 */
public final class Optimizer {
    /** Reihenfolge wie build.gear in builds.json. */
    static final String[] SLOTS = {"weapon", "chestplate", "leggings", "helmet", "boots", "ring", "ring", "bracelet",
            "necklace"};
    private static final Map<String, String> WEAPON = Map.of("archer", "bow", "warrior", "spear", "mage", "wand",
            "assassin", "dagger", "shaman", "relik");
    private static final int WIDTH = 40;
    private static final int PER_SLOT = 40;
    /** Wählbares Mindestleben, Anteil vom jetzigen Leben. */
    public static final int[] HEALTH = {50, 75, 100};
    /** Stufe, mit der der Pulver-Vorschlag gerechnet wird (IV: ab da gibt es den Spezialeffekt). */
    private static final int POWDER_TIER = 4;

    /**
     * Eine Stufe: Teile in Slot-Reihenfolge (null = leer), Schaden, Mana, Leben, Skillpunkte (gesamt, Pflicht).
     * powder = Element 1-5, das als Pulver IV in allen Plätzen der Waffe am meisten bringt (0 = keins), powdered =
     * der Schaden damit bei gleichen Skillpunkten.
     */
    public record Result(int band, int low, int high, Data.Item[] slots, double damage, double mana, int hp,
                         int[] points, int[] need, int powder, double powdered) {
        public int pieces(String set) {
            if (set == null) return 0;
            return (int) Arrays.stream(slots).filter(i -> i != null && set.equals(setOf(i))).count();
        }
    }

    /** now/manaNow = die jetzige Ausrüstung als Maßstab; focus = das Set, das gerade am meisten getragen wird. */
    public record Plan(Judge.Spell spell, double now, double manaNow, String focus, List<Result> bands) {}

    private static volatile Plan last;
    private static volatile String lastKey = "";
    private static volatile CompletableFuture<Plan> running;
    private static volatile String progress = "";

    private final String cls;
    private final Judge.Spell spell;
    private final Data.Build build;
    private final boolean luxury;
    private final Map<String, int[]> needs = new HashMap<>();
    /** Mindestleben [Vermutung]: ein Anteil von jetzt, damit keine Glaskanone mit 800 Leben herauskommt. */
    double hpMin;

    Optimizer(String cls, Judge.Spell spell, boolean luxury) {
        this.cls = cls;
        this.spell = spell;
        this.luxury = luxury;
        build = new Data.Build();
        build.id = "tree";
        build.cls = cls;
        build.el = spell.elements();
        // Zauber-Build: so rechnet Judge die Zauber statt der Normalangriffe
        build.w = Map.of("spell", 2.5, "main", 0.6, "mana", 1.5);
    }

    // ------------------------------------------------------------- Aufruf aus dem Hub

    /** Startet die Rechnung im Hintergrund, falls sich etwas geändert hat. */
    public static void start(String cls, List<String> unlocked, int level, List<String> worn, boolean luxury,
                             int health) {
        String key = cls + "|" + unlocked.hashCode() + "|" + level + "|" + worn.hashCode() + "|" + luxury + "|" + health;
        if (running != null && !running.isDone()) return;
        if (key.equals(lastKey) && last != null) return;
        List<String> tree = List.copyOf(unlocked);
        List<String> gear = List.copyOf(worn);
        progress = Lang.t("starting…", "startet…");
        running = CompletableFuture.supplyAsync(() -> plan(cls, tree, level, gear, luxury, health)).whenComplete((plan, error) -> {
            if (error != null) {
                progress = Lang.t("Calculation failed", "Rechnung fehlgeschlagen") + ": " + error.getMessage();
                return;
            }
            last = plan;
            lastKey = key;
            progress = "";
        });
    }

    public static Plan last() {
        return last;
    }

    public static boolean busy() {
        return running != null && !running.isDone();
    }

    public static String progress() {
        return progress;
    }

    // ------------------------------------------------------------- Plan

    /** health = Mindestleben in Prozent vom jetzigen. */
    public static Plan plan(String cls, List<String> unlocked, int level, List<String> worn, boolean luxury, int health) {
        Judge.Spell spell = Judge.Spell.of(cls, unlocked);
        if (spell == null || !WEAPON.containsKey(cls)) return null;
        Optimizer opt = new Optimizer(cls, spell, luxury);
        List<Data.Item> wornItems = new ArrayList<>();
        for (String name : worn) {
            Data.Item item = Data.items.get(name);
            if (item != null) wornItems.add(item);
        }
        Eval now = wornItems.isEmpty() ? null : opt.evaluate(wornItems, Planner.skillBudget(level), 0);
        double manaMin = now == null ? 0 : now.mana;
        opt.hpMin = now == null ? 0 : health / 100.0 * now.hp;
        String focus = focusSet(wornItems);
        List<Result> bands = new ArrayList<>();
        int first = Planner.bandIndex(Math.max(1, level));
        for (int b = first; b < Data.bands.length; b++) {
            int low = Data.bands[b][0];
            // Die laufende Stufe rechnet mit dem eigenen Level: alles soll jetzt schon tragbar sein
            int high = b == first ? Math.max(1, level) : Data.bands[b][1];
            progress = Lang.t("Level ", "Stufe ") + low + "–" + Data.bands[b][1] + " (" + (b - first + 1) + "/"
                    + (Data.bands.length - first) + ")";
            Result best = opt.best(b, low, high, manaMin, focus);
            // Ein Set der Stufe davor ist auch hier tragbar; die Suche ist nicht perfekt
            for (Result prev : bands) {
                Eval e = opt.evaluate(prev.slots(), Planner.skillBudget(high), manaMin);
                if (e != null && e.burden <= 0 && (best == null || e.damage > best.damage())) {
                    best = opt.result(b, low, high, prev.slots(), e);
                }
            }
            if (best != null) bands.add(best);
        }
        return new Plan(spell, now == null ? 0 : now.damage, manaMin, focus, bands);
    }

    /** Das Set, von dem der Spieler gerade die meisten Teile trägt (ab drei), sonst null. */
    static String focusSet(List<Data.Item> worn) {
        Map<String, Integer> counts = new HashMap<>();
        for (Data.Item item : worn) {
            String set = setOf(item);
            if (set != null) counts.merge(set, 1, Integer::sum);
        }
        return counts.entrySet().stream().filter(e -> e.getValue() >= 3).max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(null);
    }

    static String setOf(Data.Item item) {
        Data.SkillSet set = Planner.setOf(item.name);
        return set == null ? null : set.name;
    }

    /** Beste Lösung einer Stufe: frei gesucht, mit vollem Set, mit je einem Set-Teil weniger und ganz ohne Set. */
    Result best(int band, int low, int high, double manaMin, String focus) {
        List<Result> options = new ArrayList<>();
        options.add(search(band, low, high, manaMin, List.of(), Set.of()));
        if (focus != null) {
            List<Data.Item> pieces = Data.items.values().stream()
                    .filter(i -> focus.equals(setOf(i)) && i.level <= high)
                    .sorted(Comparator.comparing(i -> i.name)).toList();
            options.add(search(band, low, high, manaMin, pieces, Set.of()));
            for (Data.Item drop : pieces) {
                options.add(search(band, low, high, manaMin, pieces.stream().filter(p -> p != drop).toList(), Set.of()));
            }
            Set<String> names = new HashSet<>();
            pieces.forEach(p -> names.add(p.name));
            options.add(search(band, low, high, manaMin, List.of(), names));
        }
        return options.stream().filter(java.util.Objects::nonNull)
                .max(Comparator.comparingDouble(Result::damage)).orElse(null);
    }

    // ------------------------------------------------------------- Bewertung

    /** burden = Dauer-Nachteile (Lebensabzug, stark gebremst, zu wenig Leben), 0 = alles in Ordnung. */
    record Eval(double damage, double mana, double hp, int[] points, int[] need, double burden) {}

    private Judge.Totals totals(List<Data.Item> gear, int level) {
        List<Judge.Gear> list = new ArrayList<>(gear.size());
        for (Data.Item item : gear) {
            if (item != null) list.add(new Judge.Gear(item.ids, item));
        }
        return Judge.totals(list, build, level, spell);
    }

    private int[] need(List<Data.Item> gear) {
        List<Data.Item> worn = gear.stream().filter(java.util.Objects::nonNull).toList();
        String key = worn.stream().map(i -> i.name).sorted().reduce("", (a, b) -> a + "|" + b);
        return needs.computeIfAbsent(key, k -> {
            int[] n = Planner.minimum(worn);
            return n == null ? new int[]{-1} : n;
        });
    }

    Eval evaluate(Data.Item[] slots, int budget, double manaMin) {
        return evaluate(Arrays.asList(slots), budget, manaMin);
    }

    Eval evaluate(List<Data.Item> gear, int budget, double manaMin) {
        int[] need = need(gear);
        if (need.length < 5 || Arrays.stream(need).sum() > budget) return null;
        Judge.Totals t = totals(gear, budget / 2 + 1);
        int[] points = allocate(t, need, budget, manaMin);
        return points == null ? null : new Eval(Judge.damage(t, points), Judge.mana(t, points), t.hp, points, need,
                Judge.burden(t, hpMin));
    }

    /** Erst Intelligenz, bis das Mana reicht, dann je fünf Punkte dorthin, wo der Schaden am meisten wächst. */
    static int[] allocate(Judge.Totals t, int[] need, int budget, double manaMin) {
        int[] pts = need.clone();
        int rest = budget - Arrays.stream(pts).sum();
        while (Judge.mana(t, pts) < manaMin) {
            if (rest <= 0 || pts[2] >= 100) return null;
            int add = Math.min(5, Math.min(rest, 100 - pts[2]));
            pts[2] += add;
            rest -= add;
        }
        while (rest > 0) {
            int best = -1;
            double gain = 0;
            double now = Judge.damage(t, pts);
            for (int a : new int[]{0, 1, 3, 4}) {
                if (pts[a] >= 100) continue;
                int add = Math.min(5, Math.min(rest, 100 - pts[a]));
                pts[a] += add;
                double g = Judge.damage(t, pts) - now;
                pts[a] -= add;
                if (g > gain) {
                    best = a;
                    gain = g;
                }
            }
            if (best < 0) break;
            int add = Math.min(5, Math.min(rest, 100 - pts[best]));
            pts[best] += add;
            rest -= add;
        }
        return pts;
    }

    // ------------------------------------------------------------- Suche

    /** Vorauswahl je Slot: Schaden zusammen mit einer Bezugswaffe, dazu die Teile mit dem meisten Mana. */
    Map<String, List<Data.Item>> candidates(int low, int high, Set<String> exclude) {
        String weaponSlot = WEAPON.get(cls);
        Map<String, List<Data.Item>> pools = new LinkedHashMap<>();
        Data.Item ref = null;
        for (Data.Item it : Data.items.values()) {
            if (!it.obtainable || it.level > high || it.level < low - 30 || exclude.contains(it.name) || Judge.drains(it, high)) continue;
            if (!luxury && ("fabled".equals(it.tier) || "mythic".equals(it.tier))) continue;
            String slot = it.slot;
            if (Planner.isWeapon(slot)) {
                if (!slot.equals(weaponSlot)) continue;
                slot = "weapon";
                if (ref == null || it.dps > ref.dps || (it.dps == ref.dps && it.name.compareTo(ref.name) < 0)) ref = it;
            }
            pools.computeIfAbsent(slot, k -> new ArrayList<>()).add(it);
        }
        Map<String, List<Data.Item>> out = new HashMap<>();
        Data.Item weapon = ref;
        double base = weapon == null ? 0 : Judge.damage(totals(List.of(weapon), high), new int[5]);
        pools.forEach((slot, pool) -> {
            pool.sort(Comparator.comparing(i -> i.name));
            if (slot.equals("weapon")) {
                Map<Data.Item, Double> value = new HashMap<>();
                pool.forEach(i -> value.put(i, Judge.damage(totals(List.of(i), high), new int[5])));
                out.put(slot, pool.stream().sorted(Comparator.comparingDouble(i -> -value.get(i))).limit(PER_SLOT).toList());
                return;
            }
            Map<Data.Item, Double> dmg = new HashMap<>();
            Map<Data.Item, Double> mana = new HashMap<>();
            for (Data.Item i : pool) {
                List<Data.Item> pair = weapon == null ? List.of(i) : List.of(weapon, i);
                dmg.put(i, Judge.damage(totals(pair, high), new int[5]) - base);
                mana.put(i, Judge.mana(totals(List.of(i), high), new int[5]));
            }
            LinkedHashMap<String, Data.Item> pick = new LinkedHashMap<>();
            pool.stream().sorted(Comparator.comparingDouble(i -> -dmg.get(i))).limit(PER_SLOT).forEach(i -> pick.put(i.name, i));
            pool.stream().sorted(Comparator.comparingDouble(i -> -mana.get(i))).limit(8).forEach(i -> pick.putIfAbsent(i.name, i));
            out.put(slot, new ArrayList<>(pick.values()));
        });
        return out;
    }

    private record State(Data.Item[] slots, double score, double mana, double hp, double burden) {}

    Result search(int band, int low, int high, double manaMin, List<Data.Item> forced, Set<String> exclude) {
        int budget = Planner.skillBudget(high);
        Map<String, List<Data.Item>> cands = candidates(low, high, exclude);
        List<Data.Item> open = new ArrayList<>(forced);
        List<State> states = List.of(new State(new Data.Item[SLOTS.length], 0, 0, 0, 0));
        for (int s = 0; s < SLOTS.length; s++) {
            String slot = SLOTS[s];
            List<Data.Item> pool = cands.getOrDefault(slot, List.of());
            Data.Item take = null;
            for (Data.Item f : open) {
                if (f.slot.equals(slot) || (slot.equals("weapon") && Planner.isWeapon(f.slot))) {
                    take = f;
                    break;
                }
            }
            if (take != null) {
                open.remove(take);
                pool = List.of(take);
            }
            Map<String, State> next = new HashMap<>();
            for (State state : states) {
                for (Data.Item it : pool) {
                    // Ein Set-Teil zählt nur einmal
                    if (setOf(it) != null && Arrays.stream(state.slots()).anyMatch(x -> x == it)) continue;
                    Data.Item[] slots = state.slots().clone();
                    slots[s] = it;
                    String key = Arrays.stream(slots).filter(java.util.Objects::nonNull).map(i -> i.name).sorted()
                            .reduce("", (a, b) -> a + "|" + b);
                    if (next.containsKey(key)) continue;
                    // Mana erst am Ende hart prüfen, unterwegs zählt der Schaden
                    Eval e = evaluate(slots, budget, 0);
                    if (e != null) next.put(key, new State(slots, e.damage, e.mana, e.hp, e.burden));
                }
            }
            if (next.isEmpty() && take != null) return null; // ein Pflichtteil passt nicht in die Skillpunkte
            if (!next.isEmpty()) {
                List<State> ranked = next.values().stream()
                        .sorted(Comparator.comparingDouble((State st) -> -st.score())).limit(WIDTH * 3L).toList();
                List<State> keep = new ArrayList<>(ranked.subList(0, Math.min(WIDTH, ranked.size())));
                // Die besten nach Mana nicht verlieren, sonst scheitert am Ende die Mana-Bedingung
                ranked.stream().skip(WIDTH).sorted(Comparator.comparingDouble((State st) -> -st.mana()))
                        .limit(WIDTH / 2).forEach(keep::add);
                // ebenso die mit dem meisten Leben (Mindestleben)
                ranked.stream().skip(WIDTH).filter(st -> !keep.contains(st))
                        .sorted(Comparator.comparingDouble((State st) -> -st.hp())).limit(WIDTH / 4).forEach(keep::add);
                // und die mit den wenigsten Nachteilen: ein Lebensabzug muss am Ende ausgeglichen sein
                next.values().stream().filter(st -> !keep.contains(st))
                        .sorted(Comparator.comparingDouble(State::burden).thenComparingDouble(st -> -st.score()))
                        .limit(WIDTH / 2).forEach(keep::add);
                states = keep;
            }
        }
        Result best = null;
        for (State state : states) {
            Eval e = evaluate(state.slots(), budget, manaMin);
            if (e != null && e.burden <= 0 && (best == null || e.damage > best.damage())) {
                best = result(band, low, high, state.slots(), e);
            }
        }
        return best;
    }

    Result result(int band, int low, int high, Data.Item[] slots, Eval e) {
        List<Data.Item> gear = Arrays.stream(slots).filter(java.util.Objects::nonNull).toList();
        Judge.Totals t = totals(gear, high);
        int powder = 0;
        double most = e.damage;
        for (int element = 1; element <= 5; element++) {
            double d = Judge.damage(powdered(gear, element, high), e.points);
            if (d > most) {
                most = d;
                powder = element;
            }
        }
        return new Result(band, low, high, slots.clone(), e.damage, e.mana, (int) Math.round(t.hp), e.points, e.need,
                powder, most);
    }

    /** Die Summen mit demselben Pulver in allen Plätzen der Waffe. */
    private Judge.Totals powdered(List<Data.Item> gear, int element, int level) {
        int[] v = Damage.POWDER[element - 1][POWDER_TIER - 1];
        List<Judge.Gear> list = new ArrayList<>(gear.size());
        for (Data.Item item : gear) {
            boolean weapon = Planner.isWeapon(item.slot) && item.el != null && item.powder > 0;
            list.add(!weapon ? new Judge.Gear(item.ids, item) : new Judge.Gear(item.ids, item, Judge.powdered(item.el,
                    java.util.Collections.nCopies(item.powder, new int[]{element, v[0], v[1], v[2]}))));
        }
        return Judge.totals(list, build, level, spell);
    }
}
