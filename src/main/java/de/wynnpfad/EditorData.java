package de.wynnpfad;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Daten für Build-Editor und Nachschlagewerk (editor.json, ingredients.json aus tools/gen_editor.py), erst beim
 * ersten Gebrauch geladen. Quelle: offizielle API, Boost-Werte siehe wissen/schaden-und-skillpunkte.md.
 * Copyright (c) 2026 WynnPath.
 */
public final class EditorData {
    /** Ein eigener Angriff: Umwandlung je Element in Prozent (neutral, Erde, Donner, Wasser, Feuer, Luft). */
    public static final class Attack {
        public String node;
        public String name;
        public double[] conv;
        public boolean melee;
        /** Worauf sich der Wert bezieht ("per arrow"), sonst leer. */
        public String per;
    }

    /** Verstärkung eines Angriffs durch eine andere Fähigkeit. */
    public static final class Plus {
        public String node;
        public String on;
        public double[] conv;
        public String with;
        public String without;
    }

    /** Stück Verbindungslinie im Baum; b = Richtungen (1 oben, 2 rechts, 4 unten, 8 links). */
    public static final class Line {
        public int x;
        public int y;
        public int b;
        public List<String> of;
    }

    public static final class Cost {
        public String on;
        public int v;
    }

    public static final class ClassTree {
        /** Fähigkeit -> {x 1-9, y ab 1, Farbe 0-6}. */
        public Map<String, int[]> nodes;
        public List<Line> lines;
        public List<Attack> own;
        public List<Plus> plus;
        public Map<String, Cost> cost;
        /** Aufschlag auf den Normalangriff in Prozent. */
        public Map<String, Integer> melee;
        public Map<String, String> text;
        /** Kennung der offiziellen API -> Name der Fähigkeit. */
        public Map<String, String> ids;
    }

    public static final class Aspect {
        public String name;
        public String rarity;
        public int[] need;
        public List<String> text;

        /** Wirkung je Stufe, niedrigste zuerst. */
        public List<String> steps() {
            return text;
        }

        /** Die API nennt die Stufen mancher Aspekte durcheinander; geordnet wird nach der nötigen Anzahl. */
        private void sort() {
            Integer[] order = new Integer[need.length];
            for (int i = 0; i < order.length; i++) order[i] = i;
            java.util.Arrays.sort(order, java.util.Comparator.comparingInt(i -> need[i]));
            int[] sorted = new int[order.length];
            List<String> texts = new java.util.ArrayList<>();
            for (int i = 0; i < order.length; i++) {
                sorted[i] = need[order[i]];
                texts.add(text.get(order[i]));
            }
            need = sorted;
            text = texts;
        }
    }

    /** kind: strength (zur Stärke, nur der höchste), vuln (Gegner, nur der höchste), mult (malnehmen). */
    public static final class Boost {
        public String cls;
        public String node;
        public String name;
        public String nameDe;
        public String kind;
        public int value;
        /** Nur für diese Angriffe ("A|B"), "main" = Normalangriff, leer = alle. */
        public String on;

        public String label() {
            return Lang.t(name, nameDe);
        }
    }

    public static final class Ingredient {
        public int tier;
        public int level;
        public List<String> skills = List.of();
        /** API-Name -> {min, max}. */
        public Map<String, int[]> ids = Map.of();
        /** Wirkung auf andere Zutaten im Raster in Prozent. */
        public Map<String, Integer> pos = Map.of();
        /** Zusätzliche Anforderung je Skill. */
        public int[] need;
        public int dura;
        public int time;
        public int charges;
        public List<String> mobs = List.of();
        /** Pulver als Zutat: {Element 1 bis 5, Stufe}; sonst null. */
        public transient int[] powder;
    }

    public Map<String, ClassTree> trees;
    public Map<String, List<Aspect>> aspects;
    public List<Boost> boosts;
    @SerializedName("tomes")
    public Map<String, Map<String, Integer>> tomeIds;

    private static EditorData data;
    private static Map<String, Ingredient> ingredients;

    public static synchronized EditorData get() {
        if (data == null) {
            EditorData read = read("editor.json", EditorData.class);
            read.aspects.values().forEach(all -> all.forEach(Aspect::sort));
            data = read;
        }
        return data;
    }

    public static synchronized Map<String, Ingredient> ingredients() {
        if (ingredients == null) {
            Map<String, Ingredient> all = read("ingredients.json", new TypeToken<Map<String, Ingredient>>() {}.getType());
            all.putAll(Craft.powders());
            ingredients = all;
        }
        return ingredients;
    }

    static <T> T read(String file, Type type) {
        try (InputStream in = EditorData.class.getResourceAsStream("/assets/wynnpath/" + file)) {
            if (in == null) throw new IllegalStateException(file + " fehlt");
            return new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), type);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(file, e);
        }
    }
}
