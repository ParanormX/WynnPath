package de.wynnpfad;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Die mitgelieferten, vorab berechneten Daten. */
public final class Data {
    public static final class Build {
        public String id;
        public String cls;
        public String name;
        public String nameDe;
        public String icon;
        public String tag;
        public String desc;
        public String descDe;
        public String how;
        public String howDe;
        public String arch;
        /** Woher der Build stammt, wenn er nicht von uns ist. */
        public String source;
        public List<String> el;
        public double[] prio;
        public List<String> ab;
        public int[] abCost;
        /** [Levelstufe][0 = Budget, 1 = Luxus][Slot] */
        public String[][][] gear;
        public Map<String, Double> w;
        /** Rolle (Tank, Heiler, Spam ...), beim Laden aus den Gewichten bestimmt. */
        public transient Role role;

        public String name() {
            return Lang.t(name, nameDe);
        }

        public String desc() {
            return Lang.t(desc, descDe);
        }

        public String how() {
            return Lang.t(how, howDe);
        }
    }

    /** Grobe Rolle eines Builds, abgeleitet aus seinen Gewichten (gen_builds.py W(...)). */
    public enum Role {
        TANK("tank", "Tank", "Tank"), HEAL("heal", "Healer", "Heiler"), SPAM("spam", "Spell spam", "Zauber-Spam"),
        MELEE("melee", "Main attack", "Normalangriff"), BURST("burst", "Glass cannon", "Glaskanone"),
        ALLROUND("allround", "All-round", "Allround"), DPS("dps", "Damage", "Schaden"),
        MOVE("move", "Mobility", "Tempo"), FARM("farm", "Farming", "Farmen");

        public final String id;
        private final String en;
        private final String de;

        Role(String id, String en, String de) {
            this.id = id;
            this.en = en;
            this.de = de;
        }

        public String label() {
            return Lang.t(en, de);
        }

        public String hint() {
            return switch (this) {
                case TANK -> Lang.t("Lots of health and defence: survives bosses and holds the front.",
                        "Viel Leben und Verteidigung: übersteht Bosse und hält die Front.");
                case HEAL -> Lang.t("Heals and protects the group (raids, dungeons).",
                        "Heilt und schützt die Gruppe (Raids, Dungeons).");
                case SPAM -> Lang.t("Mana regeneration and cheap spells: cast without a break.",
                        "Manaregeneration und günstige Zauber: ohne Pause zaubern.");
                case MELEE -> Lang.t("Strong normal attacks, few spells. Easy to play.",
                        "Starke Normalangriffe, wenig Zauber. Einfach zu spielen.");
                case BURST -> Lang.t("Maximum damage, almost no defence.", "Maximaler Schaden, kaum Verteidigung.");
                case ALLROUND -> Lang.t("Balanced damage and health.", "Ausgewogen zwischen Schaden und Leben.");
                case DPS -> Lang.t("Damage first, usually with an element.", "Schaden zuerst, meist mit Element.");
                case MOVE -> Lang.t("Speed and jumps: travel and dodge.", "Tempo und Sprünge: reisen und ausweichen.");
                case FARM -> Lang.t("More XP or loot while grinding.", "Mehr XP oder Beute beim Grinden.");
            };
        }

        static Role of(Map<String, Double> w) {
            if (w == null) return DPS;
            if (get(w, "heal") >= 2) return HEAL;
            if (get(w, "hp") >= 2.2 || get(w, "def") >= 0.9) return TANK;
            if (get(w, "mana") >= 2 && get(w, "cost") >= 2) return SPAM;
            if (get(w, "main") >= 2.5 || get(w, "atkspd") >= 1) return MELEE;
            if (get(w, "weapon") >= 4 && get(w, "hp") <= 0.2) return BURST;
            if (get(w, "xp") >= 2 || get(w, "loot") >= 2) return FARM;
            if (get(w, "speed") >= 2 || get(w, "jump") >= 2) return MOVE;
            if (get(w, "hp") >= 1.5 && get(w, "spell") >= 2 && get(w, "weapon") >= 3) return ALLROUND;
            return DPS;
        }

        private static double get(Map<String, Double> w, String key) {
            Double v = w.get(key);
            return v == null ? 0 : v;
        }
    }

    /** Eine Klasse laut Wynncraft-API (classes.json, tools/gen_classes.py). */
    public static final class ClassInfo {
        public String id;
        public String name;
        public String nameDe;
        public String lore;
        public String loreDe;
        public int difficulty;
        public int max;
        public String weapon;
        public String weaponDe;
        public List<Archetype> archetypes;

        public String name() {
            return Lang.t(name, nameDe);
        }

        public String lore() {
            return Lang.t(lore, loreDe);
        }
    }

    public static final class Archetype {
        public String key;
        public String name;
        public int difficulty;
        public int damage;
        public int defence;
        public int range;
        public int speed;
        @com.google.gson.annotations.SerializedName("short")
        public String shortText;
        public String shortDe;
        public String desc;
        public String descDe;
    }

    private static final class ClassFile {
        List<ClassInfo> classes;
    }

    public static final class Node {
        public int cost;
        public List<String> adj;
        public List<String> need;
        public List<String> locks;
        public String arch;
        public String req;
        public int amount;
    }

    public static final class Tree {
        public String root;
        public Map<String, Node> nodes;
    }

    public static final class Tome {
        public String sub;
        public int level;
        public boolean untradable;
        public List<String[]> stats;
        public String from;

        public String kind() {
            return switch (sub) {
                case "weapon_tome" -> Lang.t("Weapon Tome", "Waffen-Tome");
                case "armour_tome" -> Lang.t("Armour Tome", "Rüstungs-Tome");
                case "guild_tome" -> Lang.t("Guild Tome", "Gilden-Tome");
                case "lootrun_tome" -> "Lootrun-Tome";
                case "expertise_tome" -> "Expertise-Tome";
                case "mysticism_tome" -> "Mysticism-Tome";
                case "marathon_tome" -> "Marathon-Tome";
                default -> "Tome";
            };
        }
    }

    public static final class SkillSet {
        public String name;
        /** Anzahl getragener Teile -> übrige Werte nach API-Namen. */
        public Map<String, Map<String, Integer>> ids;
        /** Anzahl getragener Teile -> Major-IDs des Sets. */
        public Map<String, List<String>> major;
        public List<String> parts;
        /** Anzahl getragener Teile -> Skillpunkte. */
        public Map<String, int[]> sp;
    }

    public static final class Item {
        public String name;
        public String slot;
        public int level;
        public String tier;
        public int[] req;
        public int[] sp;
        public String source;
        public int hp;
        public double dps;
        /** Nur Waffen: Grundschaden je Element (neutral, Erde, Donner, Wasser, Feuer, Luft). */
        public double[] el;
        /** Pulverplätze. */
        public int powder;
        /** Major-IDs als {Name, Beschreibung}. */
        public List<List<String>> majors;
        /** Zusatzwerte nach API-Namen (mittlere Rolle, ohne Skillpunkte, die stehen in sp). */
        public Map<String, Integer> ids = Map.of();
        /** Normal erhältlich (kein Event, kein reines Quest-/Entwickler-Item). */
        public boolean obtainable = true;
    }

    /** Was ein Ability-Knoten an der Ausrüstungs-Rechnung ändert (siehe Judge.Spell). */
    public static final class Mod {
        /** Der Hauptzauber selbst. */
        public boolean base;
        /** Umwandlung je Element in Prozent (neutral, Erde, Donner, Wasser, Feuer, Luft); bei Verstärkungen die Änderung. */
        public double[] conv;
        /** Nur wenn der Knoten den Zauber ersetzt (Phantom Ray): dessen Umwandlung statt der des Zaubers. */
        public double[] replace;
        /** Mastery: mittlerer flacher Grundschaden je Element. */
        public double[] flat;
        /** Mastery: Prozent je Element. */
        public double[] pct;
        /** Manakosten (Zauber) oder Änderung daran. */
        public int cost;
    }

    public static final class Spot {
        /** grind, hot, ing, mat, altar oder own */
        public String kind;
        public String name;
        public String nameDe;
        public int x;
        public int y;
        public int z;
        public int level;
        public int max;
        public boolean exact;
        public String why;
        public String whyDe;
        public String search;

        public String name() {
            return Lang.t(name, nameDe == null ? name : nameDe);
        }

        public String why() {
            return why == null ? "" : Lang.t(why, whyDe);
        }

        public String key() {
            return kind + "|" + name + "|" + x + "|" + z;
        }
    }

    public static final class Area {
        public int level;
        public String label;
        public int count;
        public boolean exact;
        public int[][] points;
    }

    public static final class Resource {
        public String type;
        public int level;
        public List<String> skills;
        public List<String> mobs;
        public List<String> effects;
        public int[] pos;
        /** Item-Arten, die daraus entstehen können. */
        public List<String> makes;
        public String mount;
    }

    private static final class Raw {
        int[] apLevels;
        int[][] bands;
        Map<String, List<Object>> items;
        Map<String, Map<String, String>> abilities;
        Map<String, List<List<String>>> spells;
        List<Build> builds;
        List<SkillSet> sets;
        Map<String, Tree> trees;
        Map<String, Map<String, Mod>> mods;
    }

    public static Map<String, ClassInfo> classes = Map.of();
    private static Map<String, Build> byId = Map.of();
    public static int[] apLevels;
    public static int[][] bands;
    public static Map<String, Item> items;
    public static Map<String, Map<String, String>> abilities;
    public static Map<String, List<List<String>>> spells;
    public static List<Build> builds;
    public static List<Spot> spots;
    public static List<SkillSet> sets;
    public static Map<String, Tree> trees;
    /** Klasse -> Knoten -> Wirkung auf die Rechnung. */
    public static Map<String, Map<String, Mod>> mods;
    public static List<Area> areas;
    public static Map<String, Resource> resources;
    public static Map<String, Tome> tomes;

    private Data() {}

    /** Echtes Item oder ein selbst gespeichertes gecraftetes Teil. */
    public static Item item(String name) {
        Item item = items.get(name);
        return item != null ? item : Craft.item(name);
    }

    public static void load() {
        Gson gson = new Gson();
        Raw raw = read(gson, "builds.json", Raw.class);
        apLevels = raw.apLevels;
        bands = raw.bands;
        abilities = raw.abilities;
        spells = raw.spells;
        builds = raw.builds;
        sets = raw.sets;
        trees = raw.trees;
        mods = raw.mods == null ? Map.of() : raw.mods;
        items = new HashMap<>();
        raw.items.forEach((name, row) -> {
            Item item = new Item();
            item.name = name;
            item.slot = (String) row.get(0);
            item.level = ((Number) row.get(1)).intValue();
            item.tier = (String) row.get(2);
            item.req = ints((List<?>) row.get(3));
            item.sp = ints((List<?>) row.get(4));
            item.source = (String) row.get(5);
            item.hp = ((Number) row.get(6)).intValue();
            item.dps = ((Number) row.get(7)).doubleValue();
            if (row.size() > 8 && row.get(8) != null) {
                item.el = ((List<?>) row.get(8)).stream().mapToDouble(n -> ((Number) n).doubleValue()).toArray();
            }
            if (row.size() > 9) item.powder = ((Number) row.get(9)).intValue();
            if (row.size() > 10) {
                item.majors = new java.util.ArrayList<>();
                for (Object major : (List<?>) row.get(10)) {
                    item.majors.add(((List<?>) major).stream().map(String::valueOf).toList());
                }
            }
            if (row.size() > 11 && row.get(11) instanceof Map<?, ?> map) {
                Map<String, Integer> ids = new HashMap<>();
                map.forEach((k, v) -> ids.put(String.valueOf(k), ((Number) v).intValue()));
                item.ids = ids;
            }
            if (row.size() > 12) item.obtainable = Boolean.TRUE.equals(row.get(12));
            items.put(name, item);
        });
        List<Spot> allSpots = new ArrayList<>(read(gson, "spots.json", new TypeToken<List<Spot>>() {}.getType()));
        // Boss-Altäre (feste Orte aus dem Wynncraft-Wiki, siehe wissen/boss-altaere.md)
        allSpots.addAll(read(gson, "altars.json", new TypeToken<List<Spot>>() {}.getType()));
        spots = allSpots;
        areas = read(gson, "areas.json", new TypeToken<List<Area>>() {}.getType());
        resources = read(gson, "resources.json", new TypeToken<Map<String, Resource>>() {}.getType());
        tomes = read(gson, "tomes.json", new TypeToken<Map<String, Tome>>() {}.getType());
        Map<String, Build> index = new HashMap<>();
        for (Build b : builds) {
            b.role = Role.of(b.w);
            index.put(b.id, b);
        }
        byId = index;
        Map<String, ClassInfo> info = new java.util.LinkedHashMap<>();
        ClassFile file = read(gson, "classes.json", ClassFile.class);
        for (ClassInfo c : file.classes) info.put(c.id, c);
        classes = info;
    }

    /** Eigenen Build zur Liste nehmen (BuildImport); die Liste aus builds.json bleibt sonst unverändert. */
    public static void addBuild(Build b) {
        if (b == null || b.id == null || b.gear == null || byId.containsKey(b.id)) return;
        if (b.role == null) b.role = Role.of(b.w);
        List<Build> list = new ArrayList<>(builds);
        list.add(b);
        builds = list;
        Map<String, Build> index = new HashMap<>(byId);
        index.put(b.id, b);
        byId = index;
        usedByClass = null;
    }

    public static void removeBuild(Build b) {
        List<Build> list = new ArrayList<>(builds);
        list.removeIf(x -> x.id.equals(b.id));
        builds = list;
        Map<String, Build> index = new HashMap<>(byId);
        index.remove(b.id);
        byId = index;
        usedByClass = null;
    }

    public static Build build(String id) {
        return id == null ? null : byId.get(id);
    }

    private static Map<String, java.util.Set<String>> usedByClass;

    /** Loot-Ampel: welche Klassen haben dieses Item in irgendeinem WynnPath-Build (einmal aufgebaut). */
    public static java.util.Set<String> classesUsing(String item) {
        if (usedByClass == null) {
            Map<String, java.util.Set<String>> index = new HashMap<>();
            for (Build b : builds) {
                if (b.gear == null) continue;
                for (String[][] band : b.gear) {
                    for (String[] variant : band) {
                        if (variant == null) continue;
                        for (String name : variant) {
                            if (name != null) index.computeIfAbsent(name, k -> new java.util.TreeSet<>()).add(b.cls);
                        }
                    }
                }
            }
            usedByClass = index;
        }
        return usedByClass.getOrDefault(item, java.util.Set.of());
    }

    private static int[] ints(List<?> list) {
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) out[i] = ((Number) list.get(i)).intValue();
        return out;
    }

    private static <T> T read(Gson gson, String file, Type type) {
        try (InputStream in = Data.class.getResourceAsStream("/assets/wynnpath/" + file);
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return gson.fromJson(reader, type);
        } catch (IOException e) {
            throw new IllegalStateException("WynnPath: " + file + " nicht lesbar", e);
        }
    }
}
