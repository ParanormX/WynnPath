package de.wynnpfad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Rechnet eine Arbeitsfläche des Editors durch: Schaden je Angriff (normal, kritisch, Schnitt), Leben, Mana,
 * Zauberkosten, Skillpunkte. Formel und Quellen: wissen/schaden-und-skillpunkte.md. Nicht enthalten:
 * Major-IDs, Aspekte und die Elementabwehr des Gegners. Copyright (c) 2026 WynnPath.
 */
public final class Damage {
    private static final String[] ELEMENTS = {"neutral", "earth", "thunder", "water", "fire", "air"};
    /** Treffer je Sekunde von Super Slow bis Super Fast. */
    private static final double[] SPEEDS = {0.51, 0.83, 1.5, 2.05, 2.5, 3.1, 4.3};
    /** Pulver: je Element (Erde, Donner, Wasser, Feuer, Luft) und Stufe {min, max, umgewandelte Prozent}. */
    static final int[][][] POWDER = {
            {{4, 5, 17}, {6, 7, 21}, {7, 9, 25}, {8, 9, 31}, {9, 11, 38}, {11, 13, 46}, {12, 14, 52}},
            {{1, 8, 9}, {1, 12, 11}, {2, 14, 13}, {2, 15, 17}, {3, 17, 22}, {4, 19, 28}, {5, 21, 32}},
            {{3, 4, 13}, {5, 6, 15}, {6, 8, 17}, {7, 8, 21}, {8, 10, 26}, {10, 13, 32}, {11, 15, 38}},
            {{2, 5, 14}, {4, 7, 16}, {5, 9, 19}, {6, 9, 24}, {7, 11, 30}, {9, 14, 37}, {10, 16, 44}},
            {{2, 6, 11}, {3, 9, 14}, {4, 11, 17}, {5, 11, 22}, {7, 12, 28}, {8, 15, 35}, {9, 17, 42}}};
    static final int[] POWDER_HEALTH = {5, 10, 20, 30, 45, 60, 75};

    private Damage() {}

    /** Ein Angriff mit Schaden je Treffer; parts = Schnitt je Element, melee = Normalangriff. */
    public record Row(String node, String name, String per, boolean melee, double normal, double crit, double average,
                      double[] parts, double[] conv) {}

    public record Spell(String name, String combo, int cost, int base) {}

    /**
     * need = von Hand nötige Punkte, damit alles tragbar ist (null = geht gar nicht), assigned = verteilt,
     * total = mit Item-, Set- und Tome-Punkten, budget = verfügbare Punkte, ids = Summe aller Werte.
     */
    public record Result(List<Row> rows, List<Spell> spells, int[] need, int[] assigned, int[] total, int budget,
                         double health, double effective, double critChance, double hits, double manaRegen,
                         Map<String, Integer> ids, List<String> problems) {}

    // ------------------------------------------------------------- Vorbereitung

    /** Alles, was nicht von den Skillpunkten abhängt. */
    private static final class Base {
        double[] weapon;
        double baseHits;
        double hits;
        Map<String, Integer> ids = new LinkedHashMap<>();
        int[] bonus = new int[5];
        double health;
        double[] flat = new double[6];
        double[] mastery = new double[6];
        double strengthBoost;
        double vuln;
        List<EditorData.Boost> mult = new ArrayList<>();
        List<EditorData.Attack> attacks = new ArrayList<>();
        int id(String key) {
            return ids.getOrDefault(key, 0);
        }
    }

    /** Grundschaden mit Pulvern: gleiche Elemente zusammen, in der Reihenfolge ihres ersten Pulvers. */
    static double[] withPowders(double[] base, String powders) {
        double[] out = base.clone();
        Map<Integer, double[]> sum = new LinkedHashMap<>();
        for (int[] p : Sheet.powderList(powders)) {
            int[] v = POWDER[p[0] - 1][p[1] - 1];
            double[] s = sum.computeIfAbsent(p[0], k -> new double[2]);
            s[0] += (v[0] + v[1]) / 2.0;
            s[1] += v[2];
        }
        for (var e : sum.entrySet()) {
            double moved = Math.min(out[0], base[0] * e.getValue()[1] / 100);
            out[0] -= moved;
            out[e.getKey()] += moved + e.getValue()[0];
        }
        return out;
    }

    private static List<Data.Item> items(Sheet s) {
        return Arrays.stream(s.gear).filter(n -> n != null).map(Data::item).toList();
    }

    private static Base base(Sheet s) {
        Base b = new Base();
        EditorData.ClassTree tree = EditorData.get().trees.get(s.cls);
        List<Data.Item> items = items(s);
        b.health = 5 * s.level + 5;
        for (int i = 0; i < s.gear.length; i++) {
            if (s.gear[i] == null) continue;
            Data.Item item = Data.item(s.gear[i]);
            item.ids.forEach((k, v) -> b.ids.merge(k, v, Integer::sum));
            for (int a = 0; a < 5; a++) b.bonus[a] += item.sp[a];
            b.health += item.hp;
            if (i == 0) {
                double plain = Judge.sum(item.el);
                if (item.el != null && plain > 0) {
                    b.weapon = withPowders(item.el, s.powders[0]);
                    b.baseHits = item.dps / plain;
                }
            } else {
                for (int[] p : Sheet.powderList(s.powders[i])) b.health += POWDER_HEALTH[p[1] - 1];
            }
        }
        int[] sets = Planner.setBonus(items);
        for (int a = 0; a < 5; a++) b.bonus[a] += sets[a];
        Planner.setCounts(items).forEach((set, count) -> {
            Map<String, Integer> ids = Planner.setStep(set.ids, count);
            if (ids != null) ids.forEach((k, v) -> b.ids.merge(k, v, Integer::sum));
        });
        for (String tome : s.tomes) {
            Map<String, Integer> ids = tome == null ? null : EditorData.get().tomeIds.get(tome);
            if (ids != null) ids.forEach((k, v) -> b.ids.merge(k, v, Integer::sum));
        }
        int[] books = tomePoints(s);
        for (int a = 0; a < 5; a++) b.bonus[a] += books[a];
        b.health += b.id("rawHealth");
        // Angriffstempo: Stufe der Waffe plus Stufen von Items, nur für Normalangriffe
        int speed = 0;
        for (int i = 0; i < SPEEDS.length; i++) {
            if (Math.abs(SPEEDS[i] - b.baseHits) < Math.abs(SPEEDS[speed] - b.baseHits)) speed = i;
        }
        b.hits = SPEEDS[Math.max(0, Math.min(SPEEDS.length - 1, speed + b.id("rawAttackSpeed")))];

        Set<String> have = new HashSet<>(s.tree);
        Map<String, Data.Mod> mods = Data.mods.getOrDefault(s.cls, Map.of());
        for (String n : s.tree) {
            Data.Mod m = mods.get(n);
            if (m == null) continue;
            for (int i = 0; i < 6; i++) {
                b.flat[i] += m.flat[i];
                b.mastery[i] += m.pct[i];
            }
        }
        for (EditorData.Boost boost : boosts(s)) {
            if (!s.boosts.contains(boost.name)) continue;
            switch (boost.kind) {
                case "strength" -> b.strengthBoost = Math.max(b.strengthBoost, boost.value);
                case "vuln" -> b.vuln = Math.max(b.vuln, boost.value);
                default -> b.mult.add(boost);
            }
        }
        // Normalangriff zuerst, dann die Angriffe aus dem Baum mit ihren Verstärkungen
        EditorData.Attack main = new EditorData.Attack();
        main.node = "main";
        main.name = Lang.t("Main attack", "Normalangriff");
        main.per = have.contains("Double Shots") || have.contains("Triple Shots")
                ? Lang.t("per arrow", "je Pfeil") : "";
        main.melee = true;
        int melee = 100 + tree.melee.entrySet().stream().filter(e -> have.contains(e.getKey()))
                .mapToInt(Map.Entry::getValue).sum();
        main.conv = new double[]{melee, 0, 0, 0, 0, 0};
        b.attacks.add(main);
        int proficiency = tree.melee.entrySet().stream()
                .filter(e -> have.contains(e.getKey()) && e.getKey().contains("Proficiency"))
                .mapToInt(Map.Entry::getValue).sum();
        for (EditorData.Attack own : tree.own) {
            if (!have.contains(own.node)) continue;
            EditorData.Attack a = new EditorData.Attack();
            a.node = own.node;
            a.name = own.name;
            a.per = own.per == null ? "" : own.per;
            a.melee = own.melee;
            a.conv = own.conv.clone();
            if (own.melee) a.conv[0] += proficiency;
            if (own.name.equals(own.node)) {
                for (EditorData.Plus p : tree.plus) {
                    if (!p.on.equals(own.node) || !have.contains(p.node)) continue;
                    if (p.with != null && !have.contains(p.with)) continue;
                    if (p.without != null && have.contains(p.without)) continue;
                    for (int i = 0; i < 6; i++) a.conv[i] += p.conv[i];
                }
            }
            for (int i = 0; i < 6; i++) a.conv[i] = Math.max(0, a.conv[i]);
            b.attacks.add(a);
        }
        return b;
    }

    /** Skillpunkte aus Tomes. */
    static int[] tomePoints(Sheet s) {
        String[] keys = {"rawStrength", "rawDexterity", "rawIntelligence", "rawDefence", "rawAgility"};
        int[] out = new int[5];
        for (String tome : s.tomes) {
            Map<String, Integer> ids = tome == null ? null : EditorData.get().tomeIds.get(tome);
            if (ids == null) continue;
            for (int a = 0; a < 5; a++) out[a] += ids.getOrDefault(keys[a], 0);
        }
        return out;
    }

    /** Boosts, die zu Klasse und Baum passen. */
    public static List<EditorData.Boost> boosts(Sheet s) {
        List<EditorData.Boost> out = new ArrayList<>();
        for (EditorData.Boost b : EditorData.get().boosts) {
            if (b.cls.isEmpty() || (b.cls.equals(s.cls) && s.tree.contains(b.node))) out.add(b);
        }
        return out;
    }

    // ------------------------------------------------------------- Ein Angriff

    private static double skill(int total, int a) {
        return Judge.skillPercent(total) * Judge.SKILL_FACTOR[a];
    }

    private static Row row(Base b, EditorData.Attack attack, int[] sp) {
        String kind = attack.melee ? "MainAttackDamage" : "SpellDamage";
        double[] d = new double[6];
        double whole = 0;
        for (int i = 0; i < 6; i++) {
            d[i] = b.weapon[i] * (attack.melee ? 1 : b.baseHits);
            whole += d[i];
        }
        double conv = Judge.sum(attack.conv) / 100;
        double sum = 0;
        for (int i = 0; i < 6; i++) {
            d[i] = d[i] * attack.conv[0] / 100 + (i == 0 ? 0 : whole * attack.conv[i] / 100);
            // Mastery-Schaden zählt nur, wenn das Element schon vorkommt
            if (d[i] > 0) d[i] += b.flat[i];
            sum += d[i];
        }
        double elemental = sum - d[0];
        double all = b.id("damage") + b.id(attack.melee ? "mainAttackDamage" : "spellDamage");
        double rawAll = b.id("rawDamage") + b.id("raw" + kind);
        double rawElemental = b.id("rawElementalDamage") + b.id("rawElemental" + kind);
        double[] out = new double[6];
        double total = 0;
        for (int i = 0; i < 6; i++) {
            if (d[i] <= 0) continue;
            String e = ELEMENTS[i];
            String big = e.substring(0, 1).toUpperCase(Locale.ROOT) + e.substring(1);
            double pct = all + b.id(e + "Damage") + b.id(e + kind) + b.mastery[i];
            if (i > 0) pct += b.id("elementalDamage") + b.id("elemental" + kind) + 100 * skill(sp[i - 1], i - 1);
            double raw = b.id("raw" + big + "Damage") + b.id("raw" + big + kind) + rawAll * d[i] / sum
                    + (i > 0 && elemental > 0 ? rawElemental * d[i] / elemental : 0);
            out[i] = Math.max(0, d[i] * Math.max(0, 1 + pct / 100) + raw * conv);
            total += out[i];
        }
        double mult = 1 + b.vuln / 100;
        for (EditorData.Boost boost : b.mult) {
            if (boost.on.isEmpty() || List.of(boost.on.split("\\|")).contains(attack.node)) mult *= 1 + boost.value / 100.0;
        }
        double strength = 1 + skill(sp[0], 0) + b.strengthBoost / 100;
        double critical = Math.max(0, strength + 1 + b.id("criticalDamageBonus") / 100.0);
        double chance = skill(sp[1], 1);
        double normal = total * strength * mult;
        double crit = total * critical * mult;
        double average = normal * (1 - chance) + crit * chance;
        for (int i = 0; i < 6; i++) out[i] = total > 0 ? out[i] / total * average : 0;
        return new Row(attack.node, attack.name, attack.per, attack.melee, normal, crit, average, out, attack.conv);
    }

    // ------------------------------------------------------------- Ganze Arbeitsfläche

    /** focus = Name des Angriffs, für den freie Punkte verteilt werden; null = stärkster eigener Zauber. */
    public static Result calc(Sheet s, String focus) {
        Base b = base(s);
        List<Data.Item> items = items(s);
        List<String> problems = new ArrayList<>();
        for (Data.Item item : items) {
            if (item.level > s.level) {
                problems.add(Lang.t(item.name + " needs level " + item.level, item.name + " braucht Level " + item.level));
            }
        }
        for (String t : s.tomes) {
            if (t != null && Data.tomes.get(t).level > s.level) {
                int lv = Data.tomes.get(t).level;
                problems.add(Lang.t(t + " needs level " + lv, t + " braucht Level " + lv));
            }
        }
        int ap = Planner.abilityPoints(s.level);
        if (s.spent() > ap) {
            problems.add(Lang.t("Tree uses " + s.spent() + " of " + ap + " ability points",
                    "Der Baum braucht " + s.spent() + " von " + ap + " Ability-Punkten"));
        }
        if (s.aspects.size() > s.aspectSlots()) {
            problems.add(Lang.t("More aspects than slots at this level", "Mehr Aspekte als Plätze auf diesem Level"));
        }
        int budget = Planner.skillBudget(s.level);
        int[] need = Planner.minimum(items, tomePoints(s));
        int[] assigned;
        if (s.skills != null) {
            assigned = s.skills.clone();
        } else if (need == null || Arrays.stream(need).sum() > budget) {
            assigned = need == null ? new int[5] : need.clone();
        } else {
            assigned = distribute(b, need, budget, focus);
        }
        if (need == null) {
            problems.add(Lang.t("This gear cannot be worn together: a skill would need more than 100 points.",
                    "Diese Teile gehen nicht zusammen: ein Skill bräuchte über 100 Punkte."));
        } else if (Arrays.stream(need).sum() > budget) {
            int sum = Arrays.stream(need).sum();
            problems.add(Lang.t("Needs " + sum + " skill points, you have " + budget,
                    "Braucht " + sum + " Skillpunkte, du hast " + budget));
        } else if (s.skills != null) {
            String[] names = Lang.de() ? Planner.SKILLS_DE : Planner.SKILLS;
            for (int a = 0; a < 5; a++) {
                if (assigned[a] < need[a]) {
                    int missing = need[a] - assigned[a];
                    problems.add(Lang.t(names[a] + ": " + missing + " points missing", names[a] + ": " + missing
                            + " Punkte fehlen"));
                }
            }
            int used = Arrays.stream(assigned).sum();
            if (used > budget) {
                problems.add(Lang.t(used + " of " + budget + " skill points used", used + " von " + budget
                        + " Skillpunkten verteilt"));
            }
        }
        int[] total = new int[5];
        for (int a = 0; a < 5; a++) total[a] = assigned[a] + b.bonus[a];
        List<Row> rows = new ArrayList<>();
        if (b.weapon != null) for (EditorData.Attack a : b.attacks) rows.add(row(b, a, total));
        double health = Math.max(1, b.health);
        double effective = health / Math.max(0.05, (1 - skill(total[3], 3)) * (1 - 0.9 * skill(total[4], 4)));
        return new Result(rows, spells(s, b, total), need, assigned, total, budget, health, effective,
                skill(total[1], 1), b.hits, b.id("manaRegen"), b.ids, problems);
    }

    /** Freie Punkte in Fünferschritten dorthin, wo der gewählte Angriff am meisten gewinnt. */
    private static int[] distribute(Base b, int[] need, int budget, String focus) {
        int[] pts = need.clone();
        EditorData.Attack target = b.weapon == null ? null : focus(b, focus);
        if (target == null) return pts;
        int rest = budget - Arrays.stream(pts).sum();
        int[] sp = new int[5];
        while (rest > 0) {
            for (int a = 0; a < 5; a++) sp[a] = pts[a] + b.bonus[a];
            double now = row(b, target, sp).average();
            int best = -1;
            double gain = 1e-9;
            for (int a = 0; a < 5; a++) {
                int add = Math.min(5, Math.min(rest, 100 - pts[a]));
                if (add <= 0) continue;
                sp[a] += add;
                double g = (row(b, target, sp).average() - now) / add;
                sp[a] -= add;
                if (g > gain) {
                    gain = g;
                    best = a;
                }
            }
            if (best < 0) break;
            int add = Math.min(5, Math.min(rest, 100 - pts[best]));
            pts[best] += add;
            rest -= add;
        }
        return pts;
    }

    private static EditorData.Attack focus(Base b, String name) {
        for (EditorData.Attack a : b.attacks) if (a.name.equals(name)) return a;
        return b.attacks.stream().filter(a -> !a.melee).findFirst().orElse(b.attacks.get(0));
    }

    private static final String[] NTH = {"1st", "2nd", "3rd", "4th"};

    /** Manakosten: Grundkosten, Rabatt durch Intelligenz, feste Werte, Prozente, mindestens 1. */
    private static List<Spell> spells(Sheet s, Base b, int[] total) {
        EditorData.ClassTree tree = EditorData.get().trees.get(s.cls);
        List<Spell> out = new ArrayList<>();
        List<List<String>> spells = Data.spells.get(s.cls);
        for (int i = 0; i < spells.size() && i < 4; i++) {
            String name = spells.get(i).get(1);
            EditorData.Cost start = tree.cost.get(name);
            if (start == null || !s.tree.contains(name)) continue;
            int base = start.v;
            for (var e : tree.cost.entrySet()) {
                if (!e.getKey().equals(name) && e.getValue().on.equals(name) && s.tree.contains(e.getKey())) {
                    base += e.getValue().v;
                }
            }
            double cost = base * (1 - 0.619 * Judge.skillPercent(total[2])) + b.id("raw" + NTH[i] + "SpellCost");
            cost *= 1 + b.id(NTH[i] + "SpellCost") / 100.0;
            out.add(new Spell(name, spells.get(i).get(0), (int) Math.max(1, Math.round(cost)), base));
        }
        return out;
    }
}
