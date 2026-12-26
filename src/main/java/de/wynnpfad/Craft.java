package de.wynnpfad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Crafting-Rechner: aus Rezept, Materialstufen und bis zu sechs Zutaten im 2×3-Raster das Ergebnis mit
 * Wurfbereich. Regeln und Quellen: wissen/crafting-und-pulver.md. Rechnet nur. Copyright (c) 2026 WynnPath.
 */
public final class Craft {
    /** Vor dem Namen gecrafteter Teile im Build-Editor, damit sie nie wie ein echtes Item heißen. */
    static final String MARK = "✎ ";
    public static final String[] TYPES = {"spear", "dagger", "bow", "wand", "relik", "helmet", "chestplate", "leggings",
            "boots", "ring", "bracelet", "necklace", "food", "potion", "scroll"};
    /** Tempo Slow, Normal, Fast: Schläge je Sekunde. */
    static final double[] HITS = {1.5, 2.05, 2.5};
    /** Pulver-/Stufenfaktor der Materialien in Prozent, Stufe 1 bis 3. */
    private static final int[] TIER = {100, 125, 140};
    private static final String[] POINTS = {"rawStrength", "rawDexterity", "rawIntelligence", "rawDefence", "rawAgility"};

    /** Pulver als Zutat (Wiki „Powders“): Haltbarkeit und Mindestwert im Skill je Stufe, beides nicht halbiert. */
    private static final int[] POWDER_DURA = {-49, -67, -84, -105, -126, -147, -168};
    private static final int[] POWDER_NEED = {0, 0, 10, 20, 28, 36, 44};
    /** Je Element und Stufe {Abwehr des eigenen Elements, Abzug beim vorigen Element}, volle Werte. */
    private static final int[][][] POWDER_DEFENCE = {
            {{2, 1}, {5, 2}, {9, 3}, {14, 4}, {22, 7}, {29, 7}, {37, 12}},
            {{2, 1}, {4, 1}, {8, 2}, {13, 3}, {20, 5}, {28, 6}, {36, 11}},
            {{3, 1}, {6, 1}, {11, 3}, {16, 4}, {23, 6}, {32, 10}, {40, 15}},
            {{3, 1}, {6, 1}, {10, 2}, {15, 3}, {22, 5}, {31, 9}, {39, 14}},
            {{3, 1}, {6, 2}, {10, 3}, {16, 5}, {23, 7}, {30, 8}, {38, 13}}};
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};
    private static final String[] POWDER_NAMES = {"Earth", "Thunder", "Water", "Fire", "Air"};

    /** Name eines Pulvers wie im Spiel, Element 1 bis 5, Stufe 1 bis 7. */
    public static String powderName(int element, int tier) {
        return POWDER_NAMES[element - 1] + " Powder " + ROMAN[tier - 1];
    }

    /** Alle 35 Pulver als Zutaten für Waffen, Rüstung und Schmuck. */
    static Map<String, EditorData.Ingredient> powders() {
        Map<String, EditorData.Ingredient> out = new LinkedHashMap<>();
        for (int e = 1; e <= 5; e++) {
            for (int t = 1; t <= 7; t++) {
                EditorData.Ingredient i = new EditorData.Ingredient();
                i.powder = new int[]{e, t};
                i.level = 1;
                i.skills = List.of("weaponsmithing", "woodworking", "armouring", "tailoring", "jeweling");
                i.dura = POWDER_DURA[t - 1];
                i.need = new int[5];
                i.need[e - 1] = POWDER_NEED[t - 1];
                out.put(powderName(e, t), i);
            }
        }
        return out;
    }

    /** Abwehr je Element durch ein Pulver als Zutat: halbe Werte, abgerundet. */
    static int[] powderDefence(int element, int tier) {
        int[] out = new int[5];
        int[] v = POWDER_DEFENCE[element - 1][tier - 1];
        out[element - 1] = Math.floorDiv(v[0], 2);
        out[(element + 3) % 5] = Math.floorDiv(-v[1], 2);
        return out;
    }

    /**
     * Mittlerer Schaden je Element nach den Pulvern, der Reihe nach: jedes wandelt einen Teil des noch übrigen
     * neutralen Schadens um und legt eigenen dazu, immer abgerundet. half = als Zutat (seit 2.1 halbe Wirkung).
     */
    public static int[] powdered(int neutral, List<int[]> powders, boolean half) {
        int[] out = new int[6];
        out[0] = neutral;
        int part = half ? 2 : 1;
        for (int[] p : powders) {
            int[] v = Damage.POWDER[p[0] - 1][p[1] - 1];
            int moved = out[0] * v[2] / (100 * part);
            out[0] -= moved;
            out[p[0]] += moved + (v[0] + v[1]) / (2 * part);
        }
        return out;
    }

    /** Ein Rezept aus der offiziellen API. */
    public record Recipe(String type, int from, int to, String skill, String first, int firstCount, String second,
                         int secondCount, int low, int high, int lifeLow, int lifeHigh, int basic, int xp) {
        public String label() {
            return typeName(type) + " Lv " + from + "-" + to;
        }

        boolean eaten() {
            return Craft.eaten(type);
        }
    }

    /** Gespeichertes Rezept des Spielers. */
    public static final class Plan {
        public String name = "";
        public String type = "spear";
        /** Kleinstes Level des Rezepts. */
        public int from = 1;
        public int tier1 = 1;
        public int tier2 = 1;
        /** 0 Slow, 1 Normal, 2 Fast. */
        public int speed = 1;
        /** Zeilenweise: 0 1 / 2 3 / 4 5. */
        public String[] grid = new String[6];

        /** Nach dem Laden und Einlesen: nur gültige Werte. */
        public Plan fix() {
            if (name == null) name = "";
            if (type == null || !recipes().containsKey(type)) type = "spear";
            from = recipe().from();
            tier1 = Math.max(1, Math.min(3, tier1));
            tier2 = Math.max(1, Math.min(3, tier2));
            speed = Math.max(0, Math.min(2, speed));
            grid = grid == null ? new String[6] : Arrays.copyOf(grid, 6);
            for (int i = 0; i < 6; i++) if (grid[i] != null && !EditorData.ingredients().containsKey(grid[i])) grid[i] = null;
            return this;
        }

        public Recipe recipe() {
            List<Recipe> all = recipes().get(type);
            Recipe best = all.get(0);
            for (Recipe r : all) if (r.from() <= from) best = r;
            return best;
        }

        public Plan copy() {
            Plan p = new Plan();
            p.name = name;
            p.type = type;
            p.from = from;
            p.tier1 = tier1;
            p.tier2 = tier2;
            p.speed = speed;
            p.grid = grid.clone();
            return p;
        }

        public String label() {
            return name.isBlank() ? recipe().label() : name;
        }

        public String toLine() {
            StringBuilder out = new StringBuilder("WynnPath craft: ").append(label().replace("|", "/")).append(" | ")
                    .append(type).append(" | ").append(from).append(" | ").append(tier1).append(' ').append(tier2)
                    .append(' ').append(speed);
            for (String s : grid) out.append(" | ").append(s == null ? "-" : s);
            return out.toString();
        }

        /** Gegenstück zu toLine; null, wenn die Zeile kein Rezept ist. */
        public static Plan parse(String line) {
            if (line == null) return null;
            String s = line.strip();
            if (!s.startsWith("WynnPath craft: ") || s.length() > 1000) return null;
            String[] part = s.substring(16).split(" \\| ");
            if (part.length != 10 || !recipes().containsKey(part[1]) || !part[2].matches("\\d{1,3}")
                    || !part[3].matches("[1-3] [1-3] [0-2]")) return null;
            Plan p = new Plan();
            p.name = part[0].length() > 40 ? part[0].substring(0, 40) : part[0];
            p.type = part[1];
            p.from = Integer.parseInt(part[2]);
            p.tier1 = part[3].charAt(0) - '0';
            p.tier2 = part[3].charAt(2) - '0';
            p.speed = part[3].charAt(4) - '0';
            for (int i = 0; i < 6; i++) p.grid[i] = part[4 + i].equals("-") ? null : part[4 + i];
            return p.fix();
        }
    }

    /** Ergebnis; Bereiche als {min, max}. */
    public static final class Result {
        public Recipe recipe;
        /** Wirkung jeder Zutat in Prozent. */
        public int[] strength;
        public final Map<String, int[]> ids = new LinkedHashMap<>();
        public final int[] need = new int[5];
        /** Haltbarkeit oder Dauer in Sekunden. */
        public int[] life;
        public int charges;
        /** Leben (Rüstung) oder Heilung (Verbrauchsgut ohne Zutaten), sonst {0, 0}. */
        public int[] health = {0, 0};
        /** Waffen: kleinster und größter Treffer des schlechtesten und besten Wurfs. */
        public int[] damage;
        /** Waffen mit Pulver: derselbe Bereich je Element (neutral zuerst); sonst null. */
        public int[][] parts;
        /** Mittlerer Treffer je Element. */
        public double[] elements;
        public double dps;
        /** Rüstung mit Pulver: Abwehr je Element; sonst Nullen. */
        public final int[] defence = new int[5];
        /** Liegt Pulver im Raster, das zu diesem Rezept passt? */
        public boolean powdered;
        public int powders;
        public final List<String> problems = new ArrayList<>();
    }

    private static final class File {
        Map<String, List<List<Object>>> recipes;
        long[] levelXp;
    }

    private static Map<String, List<Recipe>> recipes;
    private static long[] levelXp;

    private Craft() {}

    private static synchronized void load() {
        if (recipes != null) return;
        File file = EditorData.read("recipes.json", File.class);
        Map<String, List<Recipe>> all = new LinkedHashMap<>();
        for (String type : TYPES) {
            List<Recipe> rows = new ArrayList<>();
            for (List<Object> r : file.recipes.get(type)) {
                rows.add(new Recipe(type, n(r, 0), n(r, 1), (String) r.get(2), (String) r.get(3), n(r, 4),
                        (String) r.get(5), n(r, 6), n(r, 7), n(r, 8), n(r, 9), n(r, 10), n(r, 11), n(r, 12)));
            }
            rows.sort(Comparator.comparingInt(Recipe::from));
            all.put(type, rows);
        }
        levelXp = file.levelXp;
        recipes = all;
    }

    private static int n(List<Object> row, int i) {
        return ((Number) row.get(i)).intValue();
    }

    public static Map<String, List<Recipe>> recipes() {
        load();
        return recipes;
    }

    /** XP von diesem Berufs-Level zum nächsten, 0 über der Tabelle. */
    public static long levelXp(int level) {
        load();
        return level < 1 || level > levelXp.length ? 0 : levelXp[level - 1];
    }

    public static boolean eaten(String type) {
        return type.equals("food") || type.equals("potion") || type.equals("scroll");
    }

    public static boolean armour(String type) {
        return type.equals("helmet") || type.equals("chestplate") || type.equals("leggings") || type.equals("boots");
    }

    static String typeName(String type) {
        return Crafting.name(type);
    }

    // ------------------------------------------------------------- Raster

    /** Wirkung jeder der sechs Zutaten in Prozent, nachdem alle Raster-Effekte zusammengezählt sind. */
    public static int[] strength(String[] grid) {
        int[] out = new int[6];
        Arrays.fill(out, 100);
        for (int from = 0; from < 6; from++) {
            EditorData.Ingredient ing = grid[from] == null ? null : EditorData.ingredients().get(grid[from]);
            if (ing == null || ing.pos.isEmpty()) continue;
            for (int to = 0; to < 6; to++) {
                if (to == from) continue;
                int down = to / 2 - from / 2;
                int right = to % 2 - from % 2;
                if (down == 0 && right < 0) out[to] += ing.pos.getOrDefault("left", 0);
                if (down == 0 && right > 0) out[to] += ing.pos.getOrDefault("right", 0);
                if (right == 0 && down < 0) out[to] += ing.pos.getOrDefault("above", 0);
                if (right == 0 && down > 0) out[to] += ing.pos.getOrDefault("under", 0);
                boolean touch = Math.abs(down) + Math.abs(right) == 1;
                out[to] += ing.pos.getOrDefault(touch ? "touching" : "notTouching", 0);
            }
        }
        return out;
    }

    /** Ein Zutatenwert nach Rasterwirkung, immer abgerundet; {min, max}. */
    static int[] scaled(int[] range, int strength) {
        int a = Math.floorDiv(range[0] * strength, 100);
        int b = Math.floorDiv(range[1] * strength, 100);
        return new int[]{Math.min(a, b), Math.max(a, b)};
    }

    /** Materialfaktor in Prozent mal 100, nach Menge gewichtet. */
    private static double material(Recipe r, int tier1, int tier2) {
        return (r.firstCount() * TIER[tier1 - 1] + r.secondCount() * TIER[tier2 - 1])
                / (100.0 * (r.firstCount() + r.secondCount()));
    }

    static int powderSlots(int level) {
        return level <= 30 ? 1 : level <= 70 ? 2 : 3;
    }

    public static Result calc(Plan p) {
        Recipe r = p.recipe();
        Result out = new Result();
        out.recipe = r;
        out.strength = strength(p.grid);
        double mult = material(r, p.tier1, p.tier2);
        boolean eaten = r.eaten();
        boolean plain = Arrays.stream(p.grid).allMatch(s -> s == null);
        int life = 0;
        int charges = 0;
        int bonusLife = 0;
        List<int[]> powders = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            if (p.grid[i] == null) continue;
            EditorData.Ingredient ing = EditorData.ingredients().get(p.grid[i]);
            if (ing.powder != null) {
                // Kein Beleg, dass das Raster Pulver verstärkt: immer 100 %
                out.strength[i] = 100;
                if (!eaten) {
                    powders.add(ing.powder);
                    bonusLife += Damage.POWDER_HEALTH[ing.powder[1] - 1] / 2;
                    if (armour(r.type())) {
                        int[] add = powderDefence(ing.powder[0], ing.powder[1]);
                        for (int a = 0; a < 5; a++) out.defence[a] += add[a];
                    }
                }
            }
            if (!ing.skills.contains(r.skill())) {
                out.problems.add(p.grid[i] + Lang.t(" does not fit this profession", " passt nicht zu diesem Beruf"));
            }
            if (ing.level > r.to()) {
                out.problems.add(p.grid[i] + Lang.t(" needs a recipe of level ", " braucht ein Rezept ab Level ") + ing.level);
            }
            int s = out.strength[i];
            ing.ids.forEach((k, v) -> {
                int[] add = scaled(v, s);
                int[] sum = out.ids.computeIfAbsent(k, x -> new int[2]);
                sum[0] += add[0];
                sum[1] += add[1];
            });
            if (ing.need != null && !eaten) {
                for (int a = 0; a < 5; a++) out.need[a] += Math.floorDiv(ing.need[a] * s, 100);
            }
            life += eaten ? ing.time : ing.dura;
            charges += ing.charges;
        }
        out.ids.values().removeIf(v -> v[0] == 0 && v[1] == 0);
        if (eaten && plain) {
            out.life = new int[]{r.basic(), r.basic()};
            out.charges = 3;
            out.health = new int[]{(int) (r.low() * mult), (int) (r.high() * mult)};
        } else {
            out.life = new int[]{(int) (r.lifeLow() * mult) + life, (int) (r.lifeHigh() * mult) + life};
            if (eaten) out.charges = Math.max(1, powderSlots(r.from()) + charges);
            if (out.life[0] <= 0) {
                out.problems.add(eaten ? Lang.t("No duration left with these ingredients", "Mit diesen Zutaten bleibt keine Dauer übrig")
                        : Lang.t("No durability left with these ingredients", "Mit diesen Zutaten bleibt keine Haltbarkeit übrig"));
            }
        }
        if (!eaten) out.powders = armour(r.type()) || Planner.isWeapon(r.type()) ? powderSlots(r.from()) : 0;
        out.powdered = !powders.isEmpty();
        if (armour(r.type())) out.health = new int[]{(int) (r.low() * mult) + bonusLife, (int) (r.high() * mult) + bonusLife};
        if (Planner.isWeapon(r.type())) {
            // Gleicher Schaden pro Sekunde bei jedem Tempo; das Rezept nennt den Treffer bei Normal
            int[] low = powdered(hit(r.low(), mult, p.speed), powders, true);
            int[] high = powdered(hit(r.high(), mult, p.speed), powders, true);
            out.damage = new int[4];
            int[][] parts = new int[6][];
            out.elements = new double[6];
            for (int e = 0; e < 6; e++) {
                parts[e] = new int[]{low[e] * 9 / 10, low[e] * 11 / 10, high[e] * 9 / 10, high[e] * 11 / 10};
                for (int k = 0; k < 4; k++) out.damage[k] += parts[e][k];
                out.elements[e] = (low[e] + high[e]) / 2.0;
            }
            if (out.powdered) {
                out.parts = parts;
                out.dps = Arrays.stream(out.elements).sum() * HITS[p.speed];
            } else {
                out.dps = (r.low() + r.high()) / 2.0 * mult * HITS[1];
                out.elements[0] = out.dps / HITS[p.speed];
            }
        }
        return out;
    }

    /** Mittlerer Treffer eines Wurfs vor den Pulvern: erst Material, dann Tempo, beide Male abgerundet. */
    private static int hit(int roll, double mult, int speed) {
        return (int) ((int) (roll * mult + 1e-9) * HITS[1] / HITS[speed] + 1e-9);
    }

    /**
     * Wie wahrscheinlich jeder Wert einer Eigenschaft ist, beginnend beim kleinsten. Annahme: jede Zutat würfelt
     * einzeln und jeder Wert ihres Bereichs ist gleich wahrscheinlich.
     */
    public static double[] chances(Plan p, String id) {
        int[] strength = strength(p.grid);
        double[] now = {1};
        for (int i = 0; i < 6; i++) {
            EditorData.Ingredient ing = p.grid[i] == null ? null : EditorData.ingredients().get(p.grid[i]);
            int[] range = ing == null ? null : ing.ids.get(id);
            if (range == null) continue;
            int[] to = scaled(range, strength[i]);
            // Einzelne Zutaten stehen in den API-Daten mit vertauschten Grenzen
            int low = Math.min(range[0], range[1]);
            int high = Math.max(range[0], range[1]);
            double[] one = new double[to[1] - to[0] + 1];
            for (int v = low; v <= high; v++) {
                one[Math.floorDiv(v * strength[i], 100) - to[0]] += 1.0 / (high - low + 1);
            }
            double[] next = new double[now.length + one.length - 1];
            for (int a = 0; a < now.length; a++) for (int b = 0; b < one.length; b++) next[a + b] += now[a] * one[b];
            now = next;
        }
        return now;
    }

    // ------------------------------------------------------------- Im Build-Editor

    private static final Map<String, Data.Item> ITEMS = new HashMap<>();

    /** Gespeichertes Rezept als Ausrüstungsteil mit mittleren Werten; null für andere Namen und Verbrauchsgüter. */
    public static Data.Item item(String name) {
        if (name == null || !name.startsWith(MARK)) return null;
        Data.Item known = ITEMS.get(name);
        if (known != null) return known;
        for (Plan p : Store.state.crafts) {
            if (p.name.equals(name.substring(MARK.length())) && !eaten(p.type)) {
                Data.Item item = item(p);
                ITEMS.put(name, item);
                return item;
            }
        }
        return null;
    }

    public static Data.Item item(Plan p) {
        Result r = calc(p);
        Data.Item item = new Data.Item();
        item.name = MARK + p.name;
        item.slot = p.type;
        item.level = r.recipe.from();
        item.tier = "crafted";
        item.req = Arrays.stream(r.need).map(v -> Math.max(0, v)).toArray();
        item.sp = new int[5];
        item.source = "craft|";
        item.hp = (r.health[0] + r.health[1]) / 2;
        item.dps = r.dps;
        if (r.elements != null) item.el = r.elements.clone();
        item.powder = r.powders;
        item.majors = List.of();
        Map<String, Integer> ids = new HashMap<>();
        r.ids.forEach((k, v) -> {
            int mid = Math.round((v[0] + v[1]) / 2f);
            int point = Arrays.asList(POINTS).indexOf(k);
            if (point >= 0) item.sp[point] = mid;
            else if (mid != 0) ids.put(k, mid);
        });
        item.ids = ids;
        item.obtainable = false;
        return item;
    }

    /** Alle gespeicherten Teile, die in den Build-Editor passen. */
    static List<Data.Item> items() {
        return Store.state.crafts.stream().filter(p -> !eaten(p.type)).map(p -> item(MARK + p.name))
                .filter(i -> i != null).toList();
    }

    /** Speichert unter einem freien Namen (gleicher Name wird ersetzt) und gibt das gespeicherte Rezept zurück. */
    public static Plan save(Plan p) {
        Plan kept = p.copy().fix();
        if (kept.name.isBlank()) {
            String base = kept.recipe().label();
            kept.name = base;
            for (int i = 2; taken(kept.name); i++) kept.name = base + " (" + i + ")";
        }
        Store.state.crafts.removeIf(c -> c.name.equals(kept.name));
        Store.state.crafts.add(kept);
        changed();
        return kept;
    }

    /** Übernimmt ein eingefügtes Rezept; ein anderes eigenes mit gleichem Namen bleibt unangetastet. */
    static Plan take(Plan p) {
        Plan kept = p.copy().fix();
        for (Plan c : Store.state.crafts) if (c.toLine().equals(kept.toLine())) return c;
        String base = kept.label();
        kept.name = base;
        for (int i = 2; taken(kept.name); i++) kept.name = base + " (" + i + ")";
        return save(kept);
    }

    private static boolean taken(String name) {
        return Store.state.crafts.stream().anyMatch(c -> c.name.equals(name));
    }

    static void changed() {
        ITEMS.clear();
        Store.changed();
    }

    // ------------------------------------------------------------- Beschreibung

    public static List<String> lines(Plan p, Result r) {
        List<String> out = new ArrayList<>();
        if (r.damage != null) {
            out.add("§7" + Lang.t("Damage ", "Schaden ") + "§f" + r.damage[0] + "-" + r.damage[1] + Lang.t(" to ", " bis ")
                    + r.damage[2] + "-" + r.damage[3]);
            out.add("§7DPS §f" + Math.round(r.dps));
            for (int e = 0; r.parts != null && e < 6; e++) {
                int[] v = r.parts[e];
                if (v[3] > 0) out.add(element(e) + " §f" + v[0] + "-" + v[1] + Lang.t(" to ", " bis ") + v[2] + "-" + v[3]);
            }
        }
        if (r.health[1] > 0) {
            out.add("§7" + (r.recipe.eaten() ? Lang.t("Heals ", "Heilt ") : Lang.t("Health ", "Leben ")) + "§f" + range(r.health));
        }
        for (int a = 0; a < 5; a++) {
            if (r.defence[a] != 0) {
                out.add(element(a + 1) + " §7" + Lang.t("Defence", "Abwehr") + (r.defence[a] > 0 ? " §a+" : " §c") + r.defence[a]);
            }
        }
        if (r.recipe.eaten()) {
            out.add("§7" + Lang.t("Duration ", "Dauer ") + "§f" + time(r.life[0])
                    + (r.life[0] == r.life[1] ? "" : Lang.t(" to ", " bis ") + time(r.life[1])));
            out.add("§7" + Lang.t("Charges ", "Ladungen ") + "§f" + r.charges);
        } else {
            out.add("§7" + Lang.t("Durability ", "Haltbarkeit ") + "§f" + range(r.life));
            if (r.powders > 0) out.add("§7" + Lang.t("Powder slots: ", "Pulverplätze: ") + "§f" + r.powders);
        }
        String[] skills = Lang.de() ? Planner.SKILLS_DE : Planner.SKILLS;
        for (int a = 0; a < 5; a++) if (r.need[a] > 0) out.add("§7" + skills[a] + " Min. §f" + r.need[a]);
        return out;
    }

    /** Zeichen und Name eines Elements, 0 = neutral. */
    static String element(int e) {
        String[] codes = {"§6✤ ", "§2✤ ", "§e✦ ", "§b✽ ", "§c✹ ", "§f❋ "};
        return codes[e] + (e == 0 ? Lang.t("Neutral", "Neutral") : Ui.elementName(Planner.ELEMENTS[e - 1]));
    }

    static String range(int[] v) {
        return v[0] == v[1] ? String.valueOf(v[0]) : v[0] + Lang.t(" to ", " bis ") + v[1];
    }

    static String time(int seconds) {
        return Math.max(0, seconds) / 60 + ":" + String.format("%02d", Math.max(0, seconds) % 60) + " min";
    }

    static String idLine(String key, int[] v) {
        boolean good = Search.inverted(key) ? v[1] <= 0 : v[0] >= 0;
        boolean bad = Search.inverted(key) ? v[0] >= 0 : v[1] <= 0;
        return (good ? "§a" : bad ? "§c" : "§e") + (v[0] > 0 ? "+" : "") + range(v) + Search.unit(key) + " §7" + Search.label(key);
    }
}
