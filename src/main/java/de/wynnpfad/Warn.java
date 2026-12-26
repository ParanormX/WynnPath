package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.abilities.type.ShamanTotem;
import com.wynntils.models.statuseffects.type.StatusEffect;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Warnt kurz bevor ein eigener Effekt oder ein eigenes Totem endet. Grundlage sind die Restzeiten, die das Spiel dem
 * Spieler zeigt und die Wynntils liest. WynnPath trinkt und zaubert nichts nach. Copyright (c) 2026 WynnPath.
 */
public final class Warn {
    /** Nur lange Effekte (Tränke, Schriftrollen, Essen); kurze Kampf-Effekte wären Dauerlärm. */
    private static final int LONG_EFFECT = 60;

    /** Längste gesehene Restzeit und ob für diesen Durchgang schon gewarnt wurde. */
    public static final class Seen {
        int longest;
        boolean warned;
    }

    private static final Map<String, Seen> EFFECTS = new HashMap<>();
    private static final Map<String, Seen> TOTEMS = new HashMap<>();
    /** Totem-Nummer → {letzter Wert vom Spiel, daraus gerechnetes Ende in ms}. */
    private static final Map<Integer, long[]> CLOCK = new HashMap<>();

    private Warn() {}

    /** Jetzt warnen? Einmal je Durchgang, wenn die Restzeit unter at fällt; steigt sie wieder, beginnt ein neuer. */
    public static boolean due(Map<String, Seen> all, String key, int left, int at, int minimum) {
        if (left < 0) return false;
        Seen seen = all.computeIfAbsent(key, k -> new Seen());
        seen.longest = Math.max(seen.longest, left);
        if (left > at) {
            seen.warned = false;
            return false;
        }
        if (seen.warned || seen.longest < minimum) return false;
        seen.warned = true;
        return true;
    }

    /** Restzeit in Sekunden, die weiterläuft, wenn das Spiel außer Sicht keine neuen Werte schickt. */
    public static int left(Map<Integer, long[]> clock, int number, int value, long now) {
        long[] c = clock.get(number);
        if (c == null || c[0] != value) {
            c = new long[]{value, now + value * 1000L};
            clock.put(number, c);
        }
        return (int) Math.max(0, (c[1] - now + 999) / 1000);
    }

    static int left(ShamanTotem totem) {
        return left(CLOCK, totem.getTotemNumber(), totem.getTime(), System.currentTimeMillis());
    }

    static String name(StatusEffect e) {
        return Chat.clean((e.getModifier().getStringWithoutFormatting() + e.getModifierSuffix().getStringWithoutFormatting()
                + " " + e.getName().getStringWithoutFormatting())).replaceAll("\\s+", " ").trim();
    }

    /** Aus dem Client-Tick, zweimal je Sekunde. */
    static void tick() {
        if (!Game.playing()) return;
        try {
            effects();
            totems();
        } catch (RuntimeException e) {
            // ohne Effekt-Daten gibt es nichts zu warnen
        }
    }

    private static void effects() {
        if (!Store.state.warnEffects) {
            EFFECTS.clear();
            return;
        }
        // Gleicher Name mehrfach (zwei Tränke): es zählt der längste
        Map<String, Integer> now = new HashMap<>();
        var hide = Chat.words(Store.state.effectHide);
        for (StatusEffect e : Models.StatusEffect.getStatusEffects()) {
            String name = name(e);
            if (!name.isEmpty() && e.getDuration() >= 0 && !Chat.hides(name, hide)) {
                now.merge(name, e.getDuration(), Math::max);
            }
        }
        EFFECTS.keySet().retainAll(now.keySet());
        now.forEach((name, left) -> {
            if (!due(EFFECTS, name, left, Store.state.warnEffectsAt, LONG_EFFECT)) return;
            Notice.show(name, Lang.t("ends in ", "endet in ") + left + " s", Ui.YELLOW);
            Notice.sound(2);
        });
    }

    private static void totems() {
        Set<Integer> there = new HashSet<>();
        Set<String> keys = new HashSet<>();
        var active = Models.ShamanTotem.getActiveTotems();
        Combat.totems(active);
        for (ShamanTotem t : active) {
            if (t.getTime() < 0) continue;
            there.add(t.getTotemNumber());
            String key = String.valueOf(t.getTotemNumber());
            keys.add(key);
            int left = left(t);
            totem(key, left);
        }
        // Totems, die Wynntils außer Sicht vergisst, laufen auf der eigenen Uhr weiter
        Combat.away().forEach((number, left) -> {
            keys.add(String.valueOf(number));
            totem(String.valueOf(number), left);
        });
        CLOCK.keySet().retainAll(there);
        TOTEMS.keySet().retainAll(keys);
    }

    private static void totem(String key, int left) {
        if (!due(TOTEMS, key, left, Store.state.warnTotemAt, 0) || !Store.state.warnTotem) return;
        Notice.show("Totem " + key, Lang.t("ends in ", "endet in ") + left + " s", Ui.YELLOW);
        Notice.sound(2);
    }
}
