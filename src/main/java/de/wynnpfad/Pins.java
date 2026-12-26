package de.wynnpfad;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vergleichsplätze: bis zu drei Items, die der Spieler per Taste merkt, nebeneinander mit ihren Grundwerten
 * (offizielle Item-Daten, mittlere Rolle). Reine Anzeige, nichts im Spiel wird ausgelöst.
 * Copyright (c) 2026 WynnPath.
 */
public final class Pins {
    public static final int MAX = 3;

    /** Eine Vergleichszeile: Werte je Platz, höher besser oder niedriger besser. */
    public record Line(String label, int[] values, boolean higherBetter, boolean signed) {
        /** Platz mit dem besten Wert, -1 wenn alle gleich. */
        public int best() {
            int best = -1;
            boolean tie = true;
            for (int i = 0; i < values.length; i++) {
                if (best < 0) {
                    best = i;
                    continue;
                }
                if (values[i] != values[best]) tie = false;
                if (higherBetter ? values[i] > values[best] : values[i] < values[best]) best = i;
            }
            return tie ? -1 : best;
        }
    }

    private static List<Line> cache;
    private static String cacheKey = "";

    private Pins() {}

    public static List<String> names() {
        Store.state.pins.removeIf(n -> !Data.items.containsKey(n));
        return Store.state.pins;
    }

    /** Merken oder wieder entfernen. Rückgabe: true = jetzt gemerkt. Ist alles voll, fällt der älteste raus. */
    public static boolean toggle(String name) {
        List<String> pins = Store.state.pins;
        boolean added;
        if (pins.remove(name)) {
            added = false;
        } else {
            if (pins.size() >= MAX) pins.remove(0);
            pins.add(name);
            added = true;
        }
        Store.changed();
        return added;
    }

    public static void remove(String name) {
        if (Store.state.pins.remove(name)) Store.changed();
    }

    public static void clear() {
        Store.state.pins.clear();
        Store.changed();
    }

    /** Die Vergleichstabelle; neu gerechnet nur, wenn sich die Plätze ändern. */
    public static List<Line> table() {
        List<String> pins = names();
        String key = String.join("|", pins) + "|" + Lang.de();
        if (cache != null && key.equals(cacheKey)) return cache;
        List<Data.Item> items = new ArrayList<>();
        for (String n : pins) items.add(Data.items.get(n));
        List<Line> out = new ArrayList<>();
        int n = items.size();
        if (n == 0) {
            cache = out;
            cacheKey = key;
            return out;
        }
        out.add(line(Lang.t("Level", "Level"), false, items, it -> it.level));
        out.add(line(Lang.t("Health", "Leben"), true, items, it -> it.hp));
        if (items.stream().anyMatch(it -> it.dps > 0)) {
            out.add(line(Lang.t("Damage per second", "Schaden pro Sekunde"), true, items, it -> (int) Math.round(it.dps)));
        }
        out.add(line(Lang.t("Powder slots", "Pulverplätze"), true, items, it -> it.powder));
        out.add(line(Lang.t("Skill points needed", "Nötige Skillpunkte"), false, items, Pins::sum));
        out.add(line(Lang.t("Skill point bonus", "Skillpunkt-Bonus"), true, true, items, it -> it.sp == null ? 0 : sumOf(it.sp)));
        // Zusatzwerte: alle, die irgendein Platz hat, die wichtigsten (größter Betrag) zuerst
        Set<String> ids = new LinkedHashSet<>();
        for (Data.Item it : items) ids.addAll(it.ids.keySet());
        List<String> sorted = new ArrayList<>(ids);
        sorted.sort(Comparator.comparingInt((String id) -> -items.stream()
                .mapToInt(it -> Math.abs(it.ids.getOrDefault(id, 0))).max().orElse(0)).thenComparing(id -> id));
        for (String id : sorted.subList(0, Math.min(14, sorted.size()))) {
            boolean lower = id.toLowerCase().contains("cost");
            out.add(line(pretty(id), !lower, true, items, it -> it.ids.getOrDefault(id, 0)));
        }
        cache = out;
        cacheKey = key;
        return out;
    }

    private static Line line(String label, boolean higherBetter, List<Data.Item> items,
                             java.util.function.ToIntFunction<Data.Item> value) {
        return line(label, higherBetter, false, items, value);
    }

    private static Line line(String label, boolean higherBetter, boolean signed, List<Data.Item> items,
                             java.util.function.ToIntFunction<Data.Item> value) {
        int[] values = new int[items.size()];
        for (int i = 0; i < values.length; i++) values[i] = value.applyAsInt(items.get(i));
        return new Line(label, values, higherBetter, signed);
    }

    private static int sum(Data.Item it) {
        return it.req == null ? 0 : sumOf(it.req);
    }

    private static int sumOf(int[] values) {
        int s = 0;
        for (int v : values) s += v;
        return s;
    }

    /** "rawSpellDamage" → "Raw Spell Damage". */
    public static String pretty(String id) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (i == 0) {
                b.append(Character.toUpperCase(c));
            } else if (Character.isUpperCase(c) && !Character.isUpperCase(id.charAt(i - 1))) {
                b.append(' ').append(c);
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }

    /** Für Tests: Tabelle aus beliebigen Items. */
    public static List<Line> tableOf(List<String> names) {
        List<String> saved = new ArrayList<>(Store.state.pins);
        Store.state.pins.clear();
        Store.state.pins.addAll(names);
        cache = null;
        List<Line> out = table();
        Store.state.pins.clear();
        Store.state.pins.addAll(saved);
        cache = null;
        return out;
    }

    static Map<String, Integer> idsOf(String name) {
        Data.Item it = Data.items.get(name);
        return it == null ? Map.of() : it.ids;
    }
}
