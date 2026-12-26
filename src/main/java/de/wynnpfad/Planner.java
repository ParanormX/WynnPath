package de.wynnpfad;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Reine Rechenlogik ohne Minecraft-Abhängigkeiten, damit sie testbar bleibt. */
public final class Planner {
    public static final String[] SKILLS = {"Strength", "Dexterity", "Intelligence", "Defence", "Agility"};
    public static final String[] SKILLS_DE = {"Stärke", "Geschick", "Intelligenz", "Verteidigung", "Agilität"};
    public static final String[] ELEMENTS = {"earth", "thunder", "water", "fire", "air"};
    private static final Set<String> WEAPONS = Set.of("bow", "spear", "dagger", "wand", "relik");

    private Planner() {}

    public static int bandIndex(int level) {
        for (int i = 0; i < Data.bands.length; i++) {
            if (level <= Data.bands[i][1]) return i;
        }
        return Data.bands.length - 1;
    }

    /** Ein Angebot weit unter allem, was sonst verlangt wird, z. B. ein Mythic für 2 E. */
    public static boolean oddOffer(String name, long lowest, long typical) {
        Data.Item item = Data.items == null ? null : Data.items.get(name);
        long factor = item != null && "mythic".equals(item.tier) ? 20 : 1000;
        return lowest > 0 && lowest * factor < typical;
    }

    /** Welche Abwehr ein Pulver senkt: Erde senkt Luft, Donner senkt Erde, ... */
    private static final Map<String, String> WEAKENS =
            Map.of("earth", "air", "thunder", "earth", "water", "thunder", "fire", "water", "air", "fire");
    private static final Map<String, String> WEAPON_SPECIAL = Map.of("earth", "Quake", "thunder", "Chain Lightning",
            "water", "Curse", "fire", "Courage", "air", "Wind Prison");
    private static final Map<String, String> ARMOUR_SPECIAL = Map.of("earth", "Rage", "thunder", "Kill Streak",
            "water", "Concentration", "fire", "Endurance", "air", "Dodge");

    /**
     * Pulver-Vorschlag für ein Teil: das Hauptelement des Builds, ab zwei Plätzen mit dem Spezialeffekt.
     * Die Stiefel gleichen die Abwehr aus, die diese Pulver senken. "" ohne Pulverplätze oder Build-Element.
     */
    public static String powderTip(Data.Item item, Data.Build build) {
        if (item == null || item.powder <= 0 || build == null || build.el == null || build.el.isEmpty()) return "";
        String main = build.el.get(0).toLowerCase(java.util.Locale.ROOT);
        if (!WEAKENS.containsKey(main)) return "";
        boolean boots = item.slot.equals("boots");
        String element = boots ? WEAKENS.get(main) : main;
        String text = item.powder + "× " + Character.toUpperCase(element.charAt(0)) + element.substring(1);
        if (item.powder >= 2) {
            text += " IV+ → " + (WEAPONS.contains(item.slot) ? WEAPON_SPECIAL : ARMOUR_SPECIAL).get(element);
        }
        return text;
    }

    /**
     * better von total Builds der Klasse gewinnen durch das Teil. names = wofür es taugt: zuerst Builds, die es
     * selbst verwenden (listed), sonst die mit dem größten Gewinn. preferred steht vorn, wenn er dazugehört.
     */
    public record Fit(int better, int total, List<Data.Build> names, boolean listed) {}

    /** gain: Änderung der Zielachse eines Builds, wenn das Teil für ihn besser ist, sonst null. */
    public static Fit fit(String cls, String item, Data.Build preferred, java.util.function.Function<Data.Build, Double> gain) {
        Map<Data.Build, Double> gains = new java.util.LinkedHashMap<>();
        List<Data.Build> using = new ArrayList<>();
        int total = 0;
        for (Data.Build build : Data.builds) {
            if (!build.cls.equals(cls)) continue;
            total++;
            Double g = gain.apply(build);
            if (g != null) gains.put(build, g);
            if (uses(build, item)) using.add(build);
        }
        List<Data.Build> names = new ArrayList<>(using.isEmpty() ? gains.keySet() : using);
        names.sort(Comparator.<Data.Build>comparingInt(b -> b == preferred ? 0 : 1)
                .thenComparingDouble(b -> -gains.getOrDefault(b, -1.0)));
        return new Fit(gains.size(), total, names, !using.isEmpty());
    }

    /** Kommt das Teil in irgendeiner Levelstufe dieses Builds vor? */
    public static boolean uses(Data.Build build, String item) {
        for (String[][] band : build.gear) {
            for (String[] variant : band) {
                if (variant != null && Arrays.asList(variant).contains(item)) return true;
            }
        }
        return false;
    }

    public static int skillBudget(int level) {
        return Math.max(0, Math.min(200, 2 * (level - 1)));
    }

    public static int abilityPoints(int level) {
        int n = 0;
        for (int l : Data.apLevels) {
            if (l <= level) n++;
        }
        return n;
    }

    /** Die Fähigkeiten, die man auf diesem Level im Build haben sollte, in Freischalt-Reihenfolge. */
    public static List<String> abilities(Data.Build build, int level) {
        int ap = abilityPoints(level);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < build.ab.size(); i++) {
            if (build.abCost[i] > ap) break;
            out.add(build.ab.get(i));
        }
        return out;
    }

    public static final int MAX_AP = 50;

    /**
     * Wie es von den schon freigeschalteten Fähigkeiten aus weitergeht.
     * add = nächste Fähigkeiten in Reihenfolge, cost = verbrauchte Punkte nach jeder davon,
     * extra = freigeschaltet, aber nicht Teil des Builds, blocked = ohne Reset nicht mehr erreichbar.
     */
    public record Path(List<String> add, List<Integer> cost, List<String> extra, List<String> blocked) {
        /** Die Schritte, die mit so vielen Punkten schon möglich sind. */
        public List<String> ready(int points) {
            int n = 0;
            while (n < add.size() && cost.get(n) <= points) n++;
            return add.subList(0, n);
        }
    }

    public static Path path(Data.Build build, List<String> unlocked) {
        Data.Tree tree = Data.trees.get(build.cls);
        Set<String> have = new LinkedHashSet<>();
        List<String> extra = new ArrayList<>();
        int spent = 0;
        for (String name : unlocked) {
            Data.Node node = tree.nodes.get(name);
            if (node == null || !have.add(name)) continue;
            spent += node.cost;
            if (!build.ab.contains(name)) extra.add(name);
        }
        List<String> add = new ArrayList<>();
        List<Integer> cost = new ArrayList<>();
        List<String> blocked = new ArrayList<>();
        while (true) {
            String step = null;
            for (String name : build.ab) {
                if (!have.contains(name) && canUnlock(tree, have, name, spent)) {
                    step = name;
                    break;
                }
            }
            // Nichts direkt möglich: über die wenigsten Zwischenknoten zur nächsten Fähigkeit des Builds
            if (step == null) {
                for (String name : build.ab) {
                    if (have.contains(name) || blocked.contains(name)) continue;
                    step = towards(tree, have, name, spent);
                    if (step != null) break;
                    blocked.add(name);
                }
            }
            if (step == null) break;
            have.add(step);
            spent += tree.nodes.get(step).cost;
            add.add(step);
            cost.add(spent);
        }
        blocked.clear();
        for (String name : build.ab) {
            if (!have.contains(name)) blocked.add(name);
        }
        return new Path(add, cost, extra, blocked);
    }

    static boolean canUnlock(Data.Tree tree, Set<String> have, String name, int spent) {
        Data.Node node = tree.nodes.get(name);
        if (node == null || spent + node.cost > MAX_AP) return false;
        boolean connected = name.equals(tree.root) || node.adj.stream().anyMatch(have::contains);
        return connected && have.containsAll(node.need) && !locked(tree, have, name) && archetypeOk(tree, have, node);
    }

    static boolean locked(Data.Tree tree, Set<String> have, String name) {
        List<String> locks = tree.nodes.get(name).locks;
        return have.stream().anyMatch(h -> locks.contains(h) || tree.nodes.get(h).locks.contains(name));
    }

    static boolean archetypeOk(Data.Tree tree, Set<String> have, Data.Node node) {
        if (node.req == null) return true;
        return have.stream().filter(h -> node.req.equals(tree.nodes.get(h).arch)).count() >= node.amount;
    }

    /** Erster Schritt auf dem kürzesten Weg zum Ziel, oder null. */
    private static String towards(Data.Tree tree, Set<String> have, String target, int spent) {
        if (!tree.nodes.containsKey(target) || locked(tree, have, target)) return null;
        Map<String, String> first = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        for (Map.Entry<String, Data.Node> e : tree.nodes.entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).toList()) {
            if (!have.contains(e.getKey()) && canUnlock(tree, have, e.getKey(), spent)) {
                first.put(e.getKey(), e.getKey());
                queue.add(e.getKey());
            }
        }
        while (!queue.isEmpty()) {
            String at = queue.poll();
            if (at.equals(target)) return first.get(at);
            for (String next : tree.nodes.get(at).adj) {
                if (first.containsKey(next) || have.contains(next) || locked(tree, have, next)) continue;
                first.put(next, first.get(at));
                queue.add(next);
            }
        }
        return null;
    }

    /** Die Teile einer Levelstufe, die der Spieler noch nicht besitzt (zwei gleiche Ringe zählen doppelt). */
    public static List<String> wanted(Data.Build build, int band, boolean luxury, List<String> owned) {
        List<String> have = new ArrayList<>(owned);
        List<String> out = new ArrayList<>();
        for (String name : build.gear[band][luxury ? 1 : 0]) {
            if (name != null && !have.remove(name)) out.add(name);
        }
        return out;
    }

    /**
     * Skillpunkte passend zur gerade getragenen Ausrüstung: erst das Minimum, damit alles tragbar ist,
     * der Rest nach den Vorlieben des Builds. null, wenn die Punkte dafür nicht reichen.
     */
    public static int[] skillPoints(Data.Build build, List<String> wornNames, int level) {
        List<Data.Item> worn = new ArrayList<>();
        for (String name : wornNames) {
            Data.Item item = Data.items.get(name);
            if (item != null) worn.add(item);
        }
        int[] need = minimum(worn);
        int budget = skillBudget(level);
        if (need == null || Arrays.stream(need).sum() > budget) return null;
        int[] points = need.clone();
        for (int rest = budget - Arrays.stream(points).sum(); rest > 0; rest--) {
            int best = -1;
            for (int a = 0; a < 5; a++) {
                if (points[a] >= 100 || build.prio[a] <= 0) continue;
                if (best < 0 || build.prio[a] / (points[a] + 8) > build.prio[best] / (points[best] + 8)) best = a;
            }
            if (best < 0) break;
            points[best]++;
        }
        return points;
    }

    /** Skillpunkte aus den angelegten Tomes (St, Ge, In, Ve, Ag), sobald die Mod sie gesehen hat. */
    public static int[] tomePoints = new int[5];

    /** Kleinste Verteilung, mit der alle Teile tragbar sind. Boni der Waffe zählen nicht für andere Teile. */
    public static int[] minimum(List<Data.Item> gear) {
        return minimum(gear, tomePoints);
    }

    /** Wie oben mit vorgegebenen Tome-Punkten (Build-Editor). */
    public static int[] minimum(List<Data.Item> gear, int[] tomes) {
        int[] total = setBonus(gear);
        for (int a = 0; a < 5; a++) total[a] += tomes[a];
        for (Data.Item item : gear) {
            if (!WEAPONS.contains(item.slot)) {
                for (int a = 0; a < 5; a++) total[a] += item.sp[a];
            }
        }
        int[] need = new int[5];
        for (Data.Item item : gear) {
            boolean weapon = WEAPONS.contains(item.slot);
            for (int a = 0; a < 5; a++) {
                if (item.req[a] == 0) continue;
                need[a] = Math.max(need[a], item.req[a] - total[a] + (weapon ? 0 : item.sp[a]));
            }
        }
        // Lässt sich das auch nacheinander anziehen? Sonst dort nachlegen, wo es klemmt.
        // Ein Set-Bonus zählt erst, wenn die Teile schon angezogen sind.
        List<Data.Item> order = new ArrayList<>(gear);
        order.sort(Comparator.comparingInt((Data.Item i) -> WEAPONS.contains(i.slot) ? 1 : 0)
                .thenComparingInt(i -> Arrays.stream(i.req).sum()));
        for (int round = 0; round < 600; round++) {
            for (int a = 0; a < 5; a++) {
                if (need[a] > 100) return null;
            }
            List<Data.Item> open = new ArrayList<>(order);
            List<Data.Item> on = new ArrayList<>();
            int[] current = need.clone();
            for (int a = 0; a < 5; a++) current[a] += tomes[a];
            boolean progress = true;
            while (!open.isEmpty() && progress) {
                progress = false;
                for (int i = 0; i < open.size(); i++) {
                    if (short_(current, open.get(i)) >= 0) continue;
                    on.add(open.remove(i));
                    current = setBonus(on);
                    for (int a = 0; a < 5; a++) current[a] += need[a] + tomes[a];
                    for (Data.Item worn : on) {
                        if (!WEAPONS.contains(worn.slot)) {
                            for (int a = 0; a < 5; a++) current[a] += worn.sp[a];
                        }
                    }
                    progress = true;
                    break;
                }
            }
            if (open.isEmpty()) return need;
            need[short_(current, open.get(0))]++;
        }
        return null;
    }

    /** Erstes Attribut, das für dieses Teil noch fehlt, sonst -1. */
    private static int short_(int[] current, Data.Item item) {
        for (int a = 0; a < 5; a++) {
            if (item.req[a] != 0 && current[a] < item.req[a]) return a;
        }
        return -1;
    }

    /** Getragene Teile je Set. Zwei gleiche Ringe zählen zweimal (manche Sets bestehen nur aus einem Ring). */
    public static Map<Data.SkillSet, Integer> setCounts(List<Data.Item> gear) {
        Map<Data.SkillSet, Integer> out = new java.util.LinkedHashMap<>();
        if (Data.sets == null) return out;
        int[] counts = null;
        for (Data.Item item : gear) {
            Integer index = item == null ? null : setIndex().get(item.name);
            if (index == null) continue;
            if (counts == null) counts = new int[Data.sets.size()];
            counts[index]++;
        }
        if (counts == null) return out;
        // Reihenfolge wie in Data.sets
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > 0) out.put(Data.sets.get(i), counts[i]);
        }
        return out;
    }

    private static List<Data.SkillSet> indexedSets;
    private static Map<String, Integer> setIndex = Map.of();

    /** Teil -> Position seines Sets in Data.sets; einmal aufgebaut (wird pro Bild und im Optimierer oft gefragt). */
    static Map<String, Integer> setIndex() {
        List<Data.SkillSet> sets = Data.sets;
        if (sets != indexedSets) {
            Map<String, Integer> index = new HashMap<>();
            for (int i = 0; i < sets.size(); i++) {
                for (String part : sets.get(i).parts) index.putIfAbsent(part, i);
            }
            setIndex = index;
            indexedSets = sets;
        }
        return setIndex;
    }

    /** Das Set, zu dem ein Teil gehört, sonst null. */
    public static Data.SkillSet setOf(String name) {
        if (Data.sets == null) return null;
        Integer index = setIndex().get(name);
        return index == null ? null : Data.sets.get(index);
    }

    /** Der Bonus, der bei dieser Anzahl gilt: die höchste Stufe bis dahin, sonst null. */
    public static <T> T setStep(Map<String, T> steps, int count) {
        if (steps == null) return null;
        for (int n = count; n > 0; n--) {
            T step = steps.get(String.valueOf(n));
            if (step != null) return step;
        }
        return null;
    }

    /** Skillpunkte, die die getragenen Teile als Set zusätzlich geben. */
    static int[] setBonus(List<Data.Item> gear) {
        int[] out = new int[5];
        setCounts(gear).forEach((set, count) -> {
            int[] bonus = setStep(set.sp, count);
            if (bonus != null) {
                for (int a = 0; a < 5; a++) out[a] += bonus[a];
            }
        });
        return out;
    }

    public static boolean isWeapon(String slot) {
        return WEAPONS.contains(slot);
    }

    // ------------------------------------------------------------- Bewertung wie im Generator

    private static final Map<String, Double> GENERIC = Map.of("weapon", 3.0, "spell", 1.5, "main", 1.0, "hp", 1.0,
            "sustain", 1.0, "mana", 1.0, "cost", 1.0, "speed", 0.5, "def", 0.3);

    /** Nutzwert eines Teils für ein Gewichtsprofil; stats sind die echten Werte nach API-Namen. */
    public static double score(Map<String, Integer> stats, Data.Item item, int[] skill, Data.Build build, int level) {
        Map<String, Double> w = build == null || build.w == null ? GENERIC : build.w;
        List<String> elements = build == null ? List.of() : build.el;
        double lv = Math.max(level, 5);
        double s = 0;
        for (Map.Entry<String, Integer> entry : stats.entrySet()) {
            String key = entry.getKey();
            double v = entry.getValue();
            String low = key.toLowerCase(Locale.ROOT);
            String element = null;
            for (String e : ELEMENTS) {
                if (low.contains(e)) {
                    element = e;
                    break;
                }
            }
            boolean raw = key.startsWith("raw");
            if (low.contains("spellcost")) {
                double gain = raw ? -v / 3.0 : -v / 30.0;
                s += gain * g(w, "cost") * (key.contains("1st") ? w.getOrDefault("c1", 1.0) : 1);
            } else if (key.endsWith("Defence")) {
                s += v / 100.0 * g(w, "def");
            } else if (low.contains("damage") && !key.equals("criticalDamageBonus")) {
                double value = raw ? v / (4.0 * lv + 20) : v / 100.0;
                double m = low.contains("spell") ? g(w, "spell") : low.contains("mainattack") ? g(w, "main")
                        : Math.max(g(w, "spell"), g(w, "main"));
                if (element != null) m *= elements.isEmpty() || elements.contains(element) ? 1.0 : 0.15;
                else if (low.contains("elemental")) m *= elements.isEmpty() ? 0.5 : 0.9;
                s += value * m;
            } else {
                switch (key) {
                    case "criticalDamageBonus" -> s += v / 100.0 * Math.max(g(w, "spell"), g(w, "main")) * 0.5;
                    case "rawHealth" -> s += v / (35.0 * lv + 100) * g(w, "hp");
                    case "healthRegenRaw" -> s += v / (4.0 * lv + 10) * g(w, "sustain") * (v > 0 ? 0.6 : 1.8);
                    case "healthRegen" -> s += v / 100.0 * g(w, "sustain") * 0.5;
                    case "lifeSteal" -> s += v / (6.0 * lv + 20) * g(w, "sustain");
                    case "manaRegen" -> s += v / 10.0 * g(w, "mana");
                    case "manaSteal" -> s += v / 10.0 * g(w, "mana") * 0.8;
                    case "rawMaxMana" -> s += v / 30.0 * g(w, "mana") * 0.5;
                    case "walkSpeed" -> s += v / 100.0 * g(w, "speed");
                    case "sprint" -> s += v / 100.0 * g(w, "speed") * 0.3;
                    case "sprintRegen" -> s += v / 100.0 * g(w, "speed") * 0.2;
                    case "jumpHeight" -> s += v / 2.0 * g(w, "jump");
                    case "rawAttackSpeed" -> s += v / 3.0 * g(w, "atkspd");
                    case "exploding" -> s += v / 100.0 * g(w, "explode");
                    case "poison" -> s += v / (40.0 * lv + 100) * g(w, "poison");
                    case "thorns", "reflection" -> s += v / 100.0 * g(w, "thorns");
                    case "lootBonus" -> s += v / 100.0 * g(w, "loot");
                    case "lootQuality", "stealing" -> s += v / 100.0 * g(w, "loot") * 0.5;
                    case "combatExperience" -> s += v / 100.0 * g(w, "xp");
                    case "healingEfficiency" -> s += v / 100.0 * g(w, "heal");
                    default -> { }
                }
            }
        }
        for (int a = 0; a < 5; a++) s += skill[a] / 25.0;
        if (item != null) {
            if (item.hp != 0) s += item.hp / (35.0 * lv + 100) * g(w, "hp") * 0.6;
            if (WEAPONS.contains(item.slot)) s += item.dps / (6.0 * lv + 20) * w.getOrDefault("weapon", 3.0);
            for (int a = 0; a < 5; a++) {
                if (item.req[a] != 0 && !elements.isEmpty() && !elements.contains(ELEMENTS[a])) s -= item.req[a] / 250.0;
            }
        }
        return s;
    }

    private static double g(Map<String, Double> w, String key) {
        return w.getOrDefault(key, 0.0);
    }

    // ------------------------------------------------------------- Passung zur Ausrüstung

    /** Wie gut ein Build zu dem passt, was der Spieler schon hat. Anteile in Prozent, -1 = unbekannt. */
    public record Match(Data.Build build, int percent, int ability, int gear, int style, List<String> keep,
                        List<String> next) {}

    public static List<Match> matches(String cls, List<String> owned, List<String> unlocked, int level,
                                      boolean luxury) {
        int band = bandIndex(level);
        List<Match> out = new ArrayList<>();
        for (Data.Build build : Data.builds) {
            if (!build.cls.equals(cls)) continue;
            Set<String> now = new HashSet<>();
            Set<String> near = new HashSet<>();
            Set<String> any = new HashSet<>();
            for (int b = 0; b < build.gear.length; b++) {
                for (String[] variant : build.gear[b]) {
                    for (String name : variant) {
                        if (name == null) continue;
                        any.add(name);
                        if (b == band) now.add(name);
                        if (Math.abs(b - band) <= 1) near.add(name);
                    }
                }
            }
            double gearSum = 0;
            for (String name : owned) {
                gearSum += now.contains(name) ? 1.0 : near.contains(name) ? 0.6 : any.contains(name) ? 0.3 : 0;
            }
            int gear = owned.isEmpty() ? -1 : (int) Math.round(100 * Math.min(1, gearSum / Math.min(9, owned.size())));
            int ability = -1;
            if (!unlocked.isEmpty()) {
                long fit = unlocked.stream().filter(build.ab::contains).count();
                ability = (int) Math.round(100.0 * fit / unlocked.size());
            }
            double[] mine = elementVector(owned);
            double[] theirs = elementVector(Arrays.stream(build.gear[band][luxury ? 1 : 0])
                    .filter(Objects::nonNull).toList());
            double dot = 0;
            double a2 = 0;
            double b2 = 0;
            for (int a = 0; a < 5; a++) {
                dot += mine[a] * theirs[a];
                a2 += mine[a] * mine[a];
                b2 += theirs[a] * theirs[a];
            }
            int style = a2 == 0 || b2 == 0 ? -1 : (int) Math.round(100 * dot / Math.sqrt(a2 * b2));
            double total = 0;
            double weight = 0;
            if (ability >= 0) {
                total += 0.5 * ability;
                weight += 0.5;
            }
            if (gear >= 0) {
                total += 0.35 * gear;
                weight += 0.35;
            }
            if (style >= 0) {
                total += 0.15 * style;
                weight += 0.15;
            }
            List<String> keep = new ArrayList<>(owned);
            keep.retainAll(near);
            List<String> next = new ArrayList<>();
            for (String name : build.gear[band][luxury ? 1 : 0]) {
                if (name != null && !owned.contains(name)) next.add(name);
            }
            next.sort(Comparator.comparingInt(n -> Data.items.get(n).level > level ? 1 : 0));
            out.add(new Match(build, weight == 0 ? 0 : (int) Math.round(total / weight), ability, gear, style,
                    keep, next));
        }
        out.sort(Comparator.comparingInt((Match m) -> -m.percent()));
        return out;
    }

    private static double[] elementVector(List<String> names) {
        double[] v = new double[5];
        for (String name : names) {
            Data.Item item = Data.items.get(name);
            if (item == null) continue;
            for (int a = 0; a < 5; a++) v[a] += item.req[a] + Math.max(0, item.sp[a]) * 3;
        }
        return v;
    }
}
