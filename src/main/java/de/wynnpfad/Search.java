package de.wynnpfad;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nachschlagewerk für Items und Zutaten. Suchtext: Begriffe mit Komma getrennt, z. B.
 * „thunder damage > 20, mana regen, 80-100“. Ein Begriff trifft Name, Major-ID, Mob oder einen Wert.
 * Copyright (c) 2026 WynnPath.
 */
public final class Search {
    private static final Pattern COMPARE = Pattern.compile("(.+?)\\s*([<>])\\s*(-?\\d+)");
    private static final Pattern RANGE = Pattern.compile("(?:lv|lvl|level)?\\s*(\\d{1,3})\\s*-\\s*(\\d{1,3})");

    private Search() {}

    /** Ein Suchbegriff: entweder Levelbereich, Wert mit Grenze oder freier Text. */
    private record Term(String text, char op, int value, int from, int to) {}

    private static List<Term> terms(String query) {
        List<Term> out = new ArrayList<>();
        for (String raw : query.toLowerCase(Locale.ROOT).split(",")) {
            String t = raw.strip();
            if (t.isEmpty()) continue;
            Matcher range = RANGE.matcher(t);
            Matcher cmp = COMPARE.matcher(t);
            if (range.matches()) {
                out.add(new Term("", 'r', 0, Integer.parseInt(range.group(1)), Integer.parseInt(range.group(2))));
            } else if (cmp.matches() && cmp.group(3).length() < 9) {
                out.add(new Term(cmp.group(1), cmp.group(2).charAt(0), Integer.parseInt(cmp.group(3)), 0, 0));
            } else {
                out.add(new Term(t, 't', 0, 0, 0));
            }
        }
        return out;
    }

    /** "rawEarthMainAttackDamage" -> "Raw Earth Main Attack Damage", "raw3rdSpellCost" -> "Raw 3rd Spell Cost". */
    public static String label(String key) {
        String s = key.replaceAll("(?<=[a-z])(?=[A-Z0-9])|(?<=(?:st|nd|rd|th))(?=[A-Z])", " ");
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Einheit eines Werts: feste Werte ohne, Prozentwerte mit %, sonst wie im Spiel. */
    public static String unit(String key) {
        if (key.startsWith("raw") || key.endsWith("Raw") || key.equals("jumpHeight")) return "";
        return switch (key) {
            case "manaRegen" -> "/5s";
            case "manaSteal", "lifeSteal", "poison" -> "/3s";
            default -> "%";
        };
    }

    /** Kleiner ist besser (Zauberkosten). */
    public static boolean inverted(String key) {
        return key.endsWith("SpellCost");
    }

    public static String line(String key, int value) {
        boolean good = inverted(key) ? value < 0 : value > 0;
        return (good ? "§a" : "§c") + (value > 0 ? "+" : "") + value + unit(key) + " §7" + label(key);
    }

    /** Wert eines Items zu einem Suchbegriff, null wenn es ihn nicht hat. */
    static Integer value(Data.Item item, String name) {
        switch (name) {
            case "level", "lv", "lvl" -> {
                return item.level;
            }
            case "dps" -> {
                return item.dps > 0 ? (int) item.dps : null;
            }
            case "health", "hp" -> {
                int hp = item.hp + item.ids.getOrDefault("rawHealth", 0);
                return hp == 0 ? null : hp;
            }
            case "slots", "powder" -> {
                return item.powder;
            }
            default -> {
                for (int a = 0; a < 5; a++) {
                    if (Planner.SKILLS[a].toLowerCase(Locale.ROOT).equals(name)) return item.sp[a] == 0 ? null : item.sp[a];
                }
                return best(item.ids, name);
            }
        }
    }

    /** Erst der genau so heißende Wert, sonst der kürzeste, der den Begriff enthält. */
    private static Integer best(Map<String, Integer> ids, String name) {
        String hit = null;
        for (String key : ids.keySet()) {
            String l = LABELS.computeIfAbsent(key, k -> label(k).toLowerCase(Locale.ROOT));
            if (l.equals(name)) return ids.get(key);
            if (l.contains(name) && (hit == null || key.length() < hit.length()
                    || key.length() == hit.length() && key.compareTo(hit) < 0)) hit = key;
        }
        return hit == null ? null : ids.get(hit);
    }

    private static final Map<String, String> LABELS = new java.util.concurrent.ConcurrentHashMap<>();

    private static boolean ok(Term t, Integer v) {
        return v != null && (t.op == '>' ? v > t.value : v < t.value);
    }

    /**
     * slot: Item-Art, "weapon" oder "" für alle; tier: Seltenheit oder ""; max: höchstes Level;
     * major: nur mit Major-ID. Sortiert nach dem ersten genannten Wert, sonst nach Level.
     */
    public static List<Data.Item> items(String query, String slot, String tier, int max, boolean major) {
        List<Term> terms = terms(query);
        List<Data.Item> out = new ArrayList<>();
        List<Data.Item> pool = new ArrayList<>(Data.items.values());
        pool.addAll(Craft.items());
        for (Data.Item item : pool) {
            if (item.level > max || (major && (item.majors == null || item.majors.isEmpty()))) continue;
            if (!slot.isEmpty() && !(slot.equals("weapon") ? Planner.isWeapon(item.slot) : slot.equals(item.slot))) continue;
            if (!tier.isEmpty() && !tier.equals(item.tier)) continue;
            if (terms.stream().allMatch(t -> matches(item, t))) out.add(item);
        }
        Comparator<Data.Item> order = Comparator.comparingInt((Data.Item i) -> -i.level).thenComparing(i -> i.name);
        // Ein Begriff, der bei keinem Treffer im Namen steht, ist ein Wert: danach sortieren
        for (Term t : terms) {
            if (t.op == 'r' || t.text.isEmpty()) continue;
            if (t.op == 't' && out.stream().noneMatch(i -> value(i, t.text) != null)) continue;
            int sign = t.text.contains("cost") ? 1 : -1;
            order = Comparator.<Data.Item>comparingInt(i -> {
                Integer v = value(i, t.text);
                return v == null ? Integer.MAX_VALUE : sign * v;
            }).thenComparing(order);
            break;
        }
        out.sort(order);
        return out;
    }

    private static boolean matches(Data.Item item, Term t) {
        if (t.op == 'r') return item.level >= t.from && item.level <= t.to;
        if (t.op != 't') return ok(t, value(item, t.text));
        if (item.name.toLowerCase(Locale.ROOT).contains(t.text) || value(item, t.text) != null) return true;
        if (item.majors != null) {
            for (List<String> m : item.majors) if (m.get(0).toLowerCase(Locale.ROOT).contains(t.text)) return true;
        }
        Data.SkillSet set = Planner.setOf(item.name);
        return set != null && set.name != null && set.name.toLowerCase(Locale.ROOT).contains(t.text);
    }

    // ------------------------------------------------------------- Zutaten

    /** skill: Beruf in Kleinschreibung oder "", tier: 0 bis 3 oder -1. */
    public static List<String> ingredients(String query, String skill, int tier, int max) {
        List<Term> terms = terms(query);
        List<String> out = new ArrayList<>();
        Map<String, EditorData.Ingredient> all = EditorData.ingredients();
        for (var e : all.entrySet()) {
            EditorData.Ingredient i = e.getValue();
            if (i.level > max || (tier >= 0 && (i.powder != null ? 4 : i.tier) != tier) || (!skill.isEmpty() && !i.skills.contains(skill))) continue;
            if (terms.stream().allMatch(t -> matches(e.getKey(), i, t))) out.add(e.getKey());
        }
        Comparator<String> order = Comparator.comparingInt((String n) -> -all.get(n).level).thenComparing(n -> n);
        for (Term t : terms) {
            if (t.op == 'r' || t.text.isEmpty() || out.stream().noneMatch(n -> value(all.get(n), t.text) != null)) continue;
            int sign = t.text.contains("cost") ? 1 : -1;
            order = Comparator.<String>comparingInt(n -> {
                Integer v = value(all.get(n), t.text);
                return v == null ? Integer.MAX_VALUE : sign * v;
            }).thenComparing(order);
            break;
        }
        out.sort(order);
        return out;
    }

    static Integer value(EditorData.Ingredient i, String name) {
        return switch (name) {
            case "level", "lv", "lvl" -> i.level;
            case "durability" -> i.dura == 0 ? null : i.dura;
            case "duration" -> i.time == 0 ? null : i.time;
            case "charges" -> i.charges == 0 ? null : i.charges;
            default -> {
                Map<String, Integer> top = new java.util.HashMap<>();
                i.ids.forEach((k, v) -> top.put(k, inverted(k) ? v[0] : v[1]));
                yield best(top, name);
            }
        };
    }

    private static boolean matches(String name, EditorData.Ingredient i, Term t) {
        if (t.op == 'r') return i.level >= t.from && i.level <= t.to;
        if (t.op != 't') return ok(t, value(i, t.text));
        return name.toLowerCase(Locale.ROOT).contains(t.text) || value(i, t.text) != null || i.powder != null && t.text.equals("pulver")
                || i.mobs.stream().anyMatch(m -> m.toLowerCase(Locale.ROOT).contains(t.text));
    }

    // ------------------------------------------------------------- Beschreibung

    /** Alle Werte eines Items als Tooltip-Zeilen (mittlerer Wurf). */
    public static List<String> card(Data.Item item) {
        List<String> out = new ArrayList<>(Ui.itemInfo(item.name));
        if (item.el != null) {
            StringBuilder dmg = new StringBuilder("§7DPS §f" + (int) item.dps);
            String[] codes = {"§6✤", "§2✤", "§e✦", "§b✽", "§c✹", "§f❋"};
            for (int i = 0; i < 6; i++) if (item.el[i] > 0) dmg.append("  ").append(codes[i]).append((int) item.el[i]);
            out.add(dmg.toString());
        }
        if (item.hp != 0) out.add("§7" + Lang.t("Health ", "Leben ") + "§f" + item.hp);
        for (int a = 0; a < 5; a++) {
            if (item.sp[a] != 0) out.add((item.sp[a] > 0 ? "§a+" : "§c") + item.sp[a] + " §7" + Planner.SKILLS[a]);
        }
        item.ids.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> out.add(line(e.getKey(), e.getValue())));
        if (item.powder > 0) out.add("§7" + Lang.t("Powder slots: ", "Pulverplätze: ") + "§f" + item.powder);
        if (item.majors != null) {
            for (List<String> m : item.majors) out.add("§b" + m.get(0) + ": §3" + m.get(1));
        }
        return out;
    }

    /** Ein Pulver mit dem, was es als Zutat bringt (halbe Wirkung). */
    private static List<String> powder(String name, EditorData.Ingredient i) {
        int e = i.powder[0];
        int t = i.powder[1];
        int[] hit = Damage.POWDER[e - 1][t - 1];
        int[] defence = Craft.powderDefence(e, t);
        List<String> out = new ArrayList<>();
        out.add("§e" + name);
        out.add("§7" + String.join(", ", i.skills));
        out.add("§7" + Lang.t("Weapon: ", "Waffe: ") + "§a+" + (hit[0] + hit[1]) / 4 + " " + Craft.element(e) + "§7, §f"
                + hit[2] / 2 + (hit[2] % 2 == 0 ? "" : ".5") + "% §7" + Lang.t("of neutral damage converted", "vom neutralen Schaden umgewandelt"));
        out.add("§7" + Lang.t("Armour: ", "Rüstung: ") + "§a+" + Damage.POWDER_HEALTH[t - 1] / 2 + " §7" + Lang.t("Health", "Leben"));
        for (int a = 0; a < 5; a++) {
            if (defence[a] != 0) out.add("  " + Craft.element(a + 1) + " §7" + Lang.t("Defence", "Abwehr") + (defence[a] > 0 ? " §a+" : " §c") + defence[a]);
        }
        out.add("§c" + i.dura + " §7" + Lang.t("Durability", "Haltbarkeit"));
        if (i.need[e - 1] > 0) out.add("§c+" + i.need[e - 1] + " §7" + Planner.SKILLS[e - 1] + " Min.");
        out.add("§8" + Lang.t("As an ingredient, powder has half its usual effect.", "Als Zutat wirkt Pulver nur halb so stark."));
        return out;
    }

    /** Alle Werte einer Zutat als Tooltip-Zeilen. */
    public static List<String> card(String name, EditorData.Ingredient i) {
        if (i.powder != null) return powder(name, i);
        List<String> out = new ArrayList<>();
        out.add("§e" + name + " §6" + "★".repeat(i.tier) + "§8" + "☆".repeat(3 - i.tier));
        out.add("§7" + Lang.t("Crafting level ", "Crafting-Level ") + i.level + " · " + String.join(", ", i.skills));
        i.ids.forEach((k, v) -> {
            boolean good = inverted(k) ? v[1] <= 0 : v[0] >= 0;
            out.add((good ? "§a" : "§c") + v[0] + (v[0] == v[1] ? "" : Lang.t(" to ", " bis ") + v[1]) + unit(k)
                    + " §7" + label(k));
        });
        if (i.dura != 0) out.add((i.dura > 0 ? "§a+" : "§c") + i.dura + " §7" + Lang.t("Durability", "Haltbarkeit"));
        if (i.time != 0) out.add((i.time > 0 ? "§a+" : "§c") + i.time + "s §7" + Lang.t("Duration", "Dauer"));
        if (i.charges != 0) out.add((i.charges > 0 ? "§a+" : "§c") + i.charges + " §7" + Lang.t("Charges", "Ladungen"));
        if (i.need != null) {
            for (int a = 0; a < 5; a++) {
                if (i.need[a] != 0) out.add((i.need[a] < 0 ? "§a" : "§c+") + i.need[a] + " §7" + Planner.SKILLS[a] + " Min.");
            }
        }
        i.pos.forEach((where, pct) -> out.add((pct > 0 ? "§a+" : "§c") + pct + "% §7" + place(where)));
        if (!i.mobs.isEmpty()) {
            out.add("§7" + Lang.t("From: ", "Von: ") + "§f" + String.join(", ", i.mobs.stream().limit(6).toList())
                    + (i.mobs.size() > 6 ? " …" : ""));
        }
        return out;
    }

    static String place(String where) {
        return switch (where) {
            case "left" -> Lang.t("strength of ingredients to the left", "Wirkung der Zutaten links");
            case "right" -> Lang.t("strength of ingredients to the right", "Wirkung der Zutaten rechts");
            case "above" -> Lang.t("strength of ingredients above", "Wirkung der Zutaten darüber");
            case "under" -> Lang.t("strength of ingredients below", "Wirkung der Zutaten darunter");
            case "touching" -> Lang.t("strength of touching ingredients", "Wirkung berührender Zutaten");
            default -> Lang.t("strength of ingredients not touching", "Wirkung nicht berührender Zutaten");
        };
    }
}
