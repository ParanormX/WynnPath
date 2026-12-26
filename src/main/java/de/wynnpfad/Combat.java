package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.abilities.AbilityModel;
import com.wynntils.models.abilities.type.AbilityCooldown;
import com.wynntils.models.abilities.type.ShamanTotem;
import com.wynntils.models.character.type.CharacterGamemode;
import com.wynntils.models.characterstats.type.PowderSpecialInfo;
import com.wynntils.models.elements.type.Powder;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.core.Position;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Uhren für eigene Kampf-Fähigkeiten: Blood Sorrow, Curse (Pulver-Special), Provoke, Radiance und Totems außer Sicht.
 * Gerechnet aus der eigenen Anzeige (Blood Pool, Pulver-Ladung, Abklingzeiten); keine Gegner, keine Mitspieler.
 * Dauern und Quellen: wissen/kampf-uhren.md. Copyright (c) 2026 WynnPath.
 */
public final class Combat {
    public static final double SORROW = 5;
    public static final double CURSE = 4;
    public static final double PROVOKE = 1.5;
    public static final double RADIANCE = 8;
    /** So viel Blood Pool kostet Blood Sorrow; etwas Spielraum, weil sich der Vorrat nebenbei auffüllt. */
    private static final int SORROW_COST = 60;
    /** Ab dieser Entfernung gilt ein verschwundenes Totem als außer Sicht statt als beendet. */
    private static final double FAR = 24;

    private static int pool = -1;
    private static long sneakAt;
    private static long sorrowUntil;
    private static float charge;
    private static ItemStack chargedWith = ItemStack.EMPTY;
    private static long curseUntil;
    private static String huntedFor = "";

    /** Totem, das Wynntils nicht mehr führt: Ort und berechnetes Ende. */
    record Far(int number, long until, double x, double y, double z) {}

    private static final Map<Integer, Far> SEEN = new HashMap<>();
    private static final Map<Integer, Far> AWAY = new TreeMap<>();
    private static String seenClass = "";

    private Combat() {}

    /** Jeder Client-Tick; liest nur ein paar Zahlen. */
    static void tick() {
        if (!Game.playing() || McUtils.player() == null) {
            pool = -1;
            charge = 0;
            SEEN.clear();
            AWAY.clear();
            return;
        }
        long now = System.currentTimeMillis();
        try {
            if (McUtils.player().isShiftKeyDown()) sneakAt = now;
            int current = AbilityModel.bloodPoolBar.isActive() ? AbilityModel.bloodPoolBar.getBarProgress().value().current() : -1;
            if (sorrow(pool, current, now - sneakAt)) {
                sorrowUntil = now + (long) (1000 * (SORROW + bonus("shaman", "Blood Sorrow")));
            }
            pool = current;

            PowderSpecialInfo powder = Models.CharacterStats.getPowderSpecialInfo().orElse(null);
            float full = powder == null || powder.powder() != Powder.WATER ? 0 : powder.charge();
            ItemStack hand = McUtils.player().getMainHandItem();
            if (cursed(charge, full, ItemStack.isSameItemSameComponents(hand, chargedWith) || hand.getItem() == chargedWith.getItem()
                    && hand.getHoverName().equals(chargedWith.getHoverName()))) {
                curseUntil = now + (long) (1000 * CURSE);
            }
            if (full > 0) chargedWith = hand;
            charge = full;
        } catch (RuntimeException e) {
            // ohne diese Anzeige läuft keine Uhr
        }
    }

    /** Blood Pool fällt beim Schleichen auf einen Schlag um die Kosten: Blood Sorrow. */
    public static boolean sorrow(int before, int after, long sinceSneak) {
        return before >= SORROW_COST && after >= 0 && before - after >= SORROW_COST - 5 && sinceSneak < 500;
    }

    /** Volle Wasser-Ladung ist weg und die Waffe noch dieselbe: Curse wurde ausgelöst. */
    public static boolean cursed(float before, float after, boolean sameWeapon) {
        return before >= 0.99f && after < 0.5f && sameWeapon;
    }

    /** Verlängerung durch einen angelegten Aspekt der eigenen Klasse, in Sekunden. */
    private static double bonus(String cls, String ability) {
        for (EditorData.Aspect a : EditorData.get().aspects.getOrDefault(cls, List.of())) {
            double[] steps = bonus(a, ability);
            if (steps == null || Models.Aspect.getEquippedAspectByName(a.name).isEmpty()) continue;
            int tier = Models.Aspect.getAspectTierByName(a.name).orElse(1);
            return steps[Math.max(0, Math.min(steps.length, tier) - 1)];
        }
        return 0;
    }

    /** Sekunden je Stufe („Radiance gains +1.65s Duration.“) oder null. */
    public static double[] bonus(EditorData.Aspect aspect, String ability) {
        Pattern p = Pattern.compile(Pattern.quote(ability) + " gains \\+([\\d.]+)s Duration");
        List<String> texts = aspect.steps();
        double[] out = new double[texts.size()];
        for (int i = 0; i < out.length; i++) {
            Matcher m = p.matcher(texts.get(i));
            if (!m.find()) return null;
            out[i] = Double.parseDouble(m.group(1));
        }
        return out;
    }

    private static String seconds(double left) {
        return String.format(Locale.ROOT, "%.1fs", Math.max(0, left));
    }

    /** Zeilen für das HUD; leer, wenn nichts läuft. */
    static List<String> hud() {
        List<String> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        if (sorrowUntil > now) out.add("§cBlood Sorrow §f" + seconds((sorrowUntil - now) / 1000.0));
        if (curseUntil > now) out.add("§bCurse §f" + seconds((curseUntil - now) / 1000.0));
        for (AbilityCooldown c : Models.Ability.getActiveCooldowns()) {
            if (c != AbilityCooldown.PROVOKE && c != AbilityCooldown.RADIANCE) continue;
            boolean provoke = c == AbilityCooldown.PROVOKE;
            double last = provoke ? PROVOKE : RADIANCE + bonus("warrior", "Radiance");
            double left = Models.Ability.getInterpolatedCooldown(c);
            double active = active(c.getMaxSeconds(), left, last);
            out.add("§6" + c.getName() + " " + (active > 0 ? "§a" + seconds(active) + Lang.t(" active", " aktiv")
                    : "§7" + Lang.t("again in ", "wieder in ") + seconds(left)));
        }
        return out;
    }

    /** Restliche Wirkzeit aus der Abklingzeit: Beide beginnen gleichzeitig. */
    public static double active(double cooldown, double left, double duration) {
        return Math.max(0, duration - (cooldown - left));
    }

    // ------------------------------------------------------------- Gejagt

    static boolean hunted() {
        try {
            return Game.playing() && Models.Character.hasGamemode(CharacterGamemode.HUNTED);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Einmal je Sekunde: Hinweis beim Betreten der Welt mit einem Gejagt-Charakter. */
    static void hint() {
        if (!Game.playing()) {
            huntedFor = "";
            return;
        }
        String id = Game.characterId();
        if (id.isEmpty() || id.equals(huntedFor)) return;
        if (!hunted()) return;
        huntedFor = id;
        if (!Store.state.huntedHint) return;
        Notice.show("PvP", Lang.t("Hunted mode: others can attack you outside towns", "Gejagt-Modus: außerhalb der Städte bist du angreifbar"), Ui.RED);
        Notice.sound(1);
    }

    // ------------------------------------------------------------- Totems außer Sicht

    /**
     * Vergleicht die Totems von Wynntils mit denen von eben: Verschwindet eins weit weg vom Spieler vor seiner Zeit,
     * läuft seine Uhr hier weiter. Ein neues mit derselben Nummer ersetzt es. Zweimal je Sekunde aus Warn.
     */
    static void totems(List<ShamanTotem> active) {
        String cls = Game.cls();
        if (!cls.equals(seenClass)) {
            seenClass = cls;
            SEEN.clear();
            AWAY.clear();
        }
        long now = System.currentTimeMillis();
        Map<Integer, Far> there = new HashMap<>();
        for (ShamanTotem t : active) {
            if (t.getTime() < 0 || t.getPosition() == null) continue;
            Position p = t.getPosition();
            there.put(t.getTotemNumber(), new Far(t.getTotemNumber(), now + Warn.left(t) * 1000L, p.x(), p.y(), p.z()));
        }
        var me = McUtils.player().position();
        for (Far f : SEEN.values()) {
            if (!there.containsKey(f.number()) && goesOn(f.until() - now, me.distanceTo(new net.minecraft.world.phys.Vec3(f.x(), f.y(), f.z())))) {
                AWAY.put(f.number(), f);
            }
        }
        AWAY.values().removeIf(f -> f.until() <= now || there.containsKey(f.number()));
        SEEN.clear();
        SEEN.putAll(there);
    }

    /** Zählt ein verschwundenes Totem weiter? Nur mit Restzeit und weit weg; in der Nähe hat es wirklich geendet. */
    public static boolean goesOn(long left, double distance) {
        return left > 1000 && distance > FAR;
    }

    /** Totem-Nummer → Restsekunden der Totems außer Sicht. */
    static Map<Integer, Integer> away() {
        Map<Integer, Integer> out = new TreeMap<>();
        long now = System.currentTimeMillis();
        for (Far f : AWAY.values()) if (f.until() > now) out.put(f.number(), (int) ((f.until() - now + 999) / 1000));
        return out;
    }
}
