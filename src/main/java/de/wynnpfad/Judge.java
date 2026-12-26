package de.wynnpfad;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bewertet einen Tausch am ganzen Charakter statt am einzelnen Teil: Schaden, Leben, Mana, Heilung,
 * Lauftempo, Beute und XP, jeweils vorher und nachher, gewichtet nach dem Build. Eine Schätzung:
 * Elementboni zählen nur auf den Elementanteil der Waffe (mit Pulvern). Major-IDs sind nicht eingerechnet.
 * Ist der Ability-Baum des Spielers bekannt ({@link #tree}), zählen Umwandlung und Masteries daraus.
 */
public final class Judge {
    public enum Axis { DAMAGE, HEALTH, MANA, SUSTAIN, SPEED, LOOT, XP }

    public enum Outcome { UPGRADE, DOWNGRADE, SIMILAR }

    /**
     * Ein getragenes Teil: seine Zusatzwerte nach API-Namen und die Grundwerte (null bei Gecraftetem).
     * damage = Grundschaden einer Waffe je Element (neutral, Erde, Donner, Wasser, Feuer, Luft).
     */
    public record Gear(Map<String, Integer> stats, Data.Item base, double[] damage) {
        public Gear(Map<String, Integer> stats, Data.Item base) {
            this(stats, base, base == null ? null : base.el);
        }
    }

    /** change = relative Änderung je Achse, goal = worauf der Build geht, total = Ziel zuerst, dann der Rest. */
    public record Verdict(Outcome outcome, double[] change, Axis goal, double total) {}

    private static final Map<String, Double> GENERIC =
            Map.of("weapon", 3.0, "spell", 1.5, "main", 1.0, "hp", 1.0, "sustain", 1.0, "mana", 1.0,
                    "speed", 0.5, "def", 0.3);

    /** Werte, die unabhängig vom Gear am Charakter hängen (angelegte Tomes). */
    public static Map<String, Integer> character = Map.of();

    /** Der Zauber, nach dem die Elemente eines Spell-Builds gerechnet werden. */
    private static final Map<String, String> MAIN_SPELL = Map.of("archer", "Arrow Storm", "warrior", "Bash",
            "mage", "Meteor", "assassin", "Spin Attack", "shaman", "Totem");
    private static final java.util.regex.Pattern PART =
            java.util.regex.Pattern.compile("\\(\\W*(Damage|Earth|Thunder|Water|Fire|Air)(?: Damage)?:\\s*(\\d+)%\\)");

    private Judge() {}

    /** Umwandlung des Hauptzaubers in Prozent {neutral, Erde, Donner, Wasser, Feuer, Luft}, sonst null. */
    public static double[] conversion(Data.Build build) {
        if (build == null || build.cls == null || Data.abilities == null) return null;
        String spell = MAIN_SPELL.get(build.cls);
        Map<String, String> texts = Data.abilities.get(build.cls);
        String text = spell == null || texts == null ? null : texts.get(spell);
        if (text == null) return null;
        double[] out = new double[6];
        java.util.regex.Matcher m = PART.matcher(text);
        while (m.find()) {
            int i = switch (m.group(1)) {
                case "Damage" -> 0;
                case "Earth" -> 1;
                case "Thunder" -> 2;
                case "Water" -> 3;
                case "Fire" -> 4;
                default -> 5;
            };
            if (out[i] == 0) out[i] = Integer.parseInt(m.group(2));
        }
        return sum(out) > 0 ? out : null;
    }

    public static String name(Axis axis) {
        return switch (axis) {
            case DAMAGE -> Lang.t("Damage", "Schaden");
            case HEALTH -> Lang.t("Health", "Leben");
            case MANA -> "Mana";
            case SUSTAIN -> Lang.t("Healing", "Heilung");
            case SPEED -> Lang.t("Walk speed", "Tempo");
            case LOOT -> Lang.t("Loot", "Beute");
            case XP -> "XP";
        };
    }

    public static double weight(Data.Build build, Axis axis) {
        Map<String, Double> w = build == null || build.w == null ? GENERIC : build.w;
        return switch (axis) {
            case DAMAGE -> Math.max(0.4, Math.min(1.2, Math.max(g(w, "spell"), g(w, "main")) / 2.0));
            case HEALTH -> Math.max(0.25, 0.4 * g(w, "hp") + 0.2 * g(w, "def"));
            case MANA -> 0.45 * g(w, "mana");
            case SUSTAIN -> 0.2 * g(w, "sustain");
            case SPEED -> 0.3 * g(w, "speed");
            case LOOT -> 0.6 * g(w, "loot");
            case XP -> 0.6 * g(w, "xp");
        };
    }

    /** Worauf der Build geht: die am stärksten gewichtete Achse, im Zweifel Schaden. */
    public static Axis goal(Data.Build build) {
        Axis goal = Axis.DAMAGE;
        for (Axis axis : Axis.values()) {
            if (weight(build, axis) > weight(build, goal)) goal = axis;
        }
        return goal;
    }

    /**
     * Mehr vom Ziel des Builds ist immer besser, auch wenn Nebenwerte sinken (die werden nur angezeigt).
     * Erst wenn sich am Ziel nichts ändert, entscheiden die übrigen Werte.
     */
    public static Verdict compare(List<Gear> before, List<Gear> after, int[] assigned, Data.Build build, int level) {
        return compare(before, after, assigned, assigned, build, level);
    }

    public static Verdict compare(List<Gear> before, List<Gear> after, int[] assignedBefore, int[] assignedAfter,
                                  Data.Build build, int level) {
        double[] a = profile(before, assignedBefore, build, level);
        double[] b = profile(after, assignedAfter, build, level);
        double[] change = new double[Axis.values().length];
        Axis goal = goal(build);
        double rest = 0;
        for (Axis axis : Axis.values()) {
            int i = axis.ordinal();
            change[i] = (b[i] - a[i]) / Math.max(a[i], 1);
            if (axis != goal) rest += weight(build, axis) * Math.max(-1.5, Math.min(1.5, change[i]));
        }
        double main = change[goal.ordinal()];
        boolean decided = Math.abs(main) >= 0.01;
        double deciding = decided ? main : rest;
        double limit = decided ? 0 : 0.02;
        Outcome outcome = deciding > limit ? Outcome.UPGRADE
                : deciding < -limit ? Outcome.DOWNGRADE : Outcome.SIMILAR;
        // Ein neuer Set-Bonus darf ein kleines Minus beim Ziel aufwiegen, wenn er sonst viel bringt
        if (outcome == Outcome.DOWNGRADE && decided && main > -0.05 && rest > 0.1 && setGain(before, after)) {
            outcome = Outcome.UPGRADE;
        }
        // Für die Wahl zwischen zwei Ringen: das Ziel zählt weit mehr als der Rest
        return new Verdict(outcome, change, goal, 100 * (decided ? main : 0) + rest);
    }

    /** Major-IDs, die durch den Tausch dazukommen oder wegfallen, je eine Zeile. */
    public static String majorChanges(List<Gear> before, List<Gear> after) {
        Map<String, String> old = majors(before);
        Map<String, String> now = majors(after);
        List<String> out = new java.util.ArrayList<>();
        now.forEach((name, text) -> {
            if (!old.containsKey(name)) out.add(Lang.t("Major ID gained – ", "Major-ID neu – ") + name + ": " + text);
        });
        old.forEach((name, text) -> {
            if (!now.containsKey(name)) out.add(Lang.t("Major ID lost – ", "Major-ID fällt weg – ") + name + ": " + text);
        });
        if (!out.isEmpty()) out.add(Lang.t("Major IDs are not part of the verdict", "Major-IDs zählen nicht ins Urteil"));
        return String.join("\n", out);
    }

    private static Map<String, String> majors(List<Gear> gear) {
        Map<String, String> out = new java.util.LinkedHashMap<>();
        List<Data.Item> bases = bases(gear);
        for (Data.Item item : bases) {
            if (item.majors == null) continue;
            for (List<String> major : item.majors) out.put(major.get(0), major.get(1));
        }
        Planner.setCounts(bases).forEach((set, count) -> {
            List<String> names = Planner.setStep(set.major, count);
            if (names != null) names.forEach(n -> out.putIfAbsent(n, "Set " + set.name));
        });
        return out;
    }

    private static List<Data.Item> bases(List<Gear> gear) {
        return gear.stream().map(Gear::base).filter(java.util.Objects::nonNull).toList();
    }

    /** Kommt durch den Tausch bei einem Set ein Teil dazu? */
    private static boolean setGain(List<Gear> before, List<Gear> after) {
        Map<Data.SkillSet, Integer> old = Planner.setCounts(bases(before));
        return Planner.setCounts(bases(after)).entrySet().stream()
                .anyMatch(e -> e.getValue() >= 2 && e.getValue() > old.getOrDefault(e.getKey(), 0));
    }

    /** "Morph-Set 5 → 6 Teile: Leben +950 · ..." für jedes Set, bei dem sich die Teilezahl ändert. */
    public static String setChanges(List<Gear> before, List<Gear> after) {
        Map<Data.SkillSet, Integer> old = Planner.setCounts(bases(before));
        Map<Data.SkillSet, Integer> now = Planner.setCounts(bases(after));
        java.util.Set<Data.SkillSet> sets = new java.util.LinkedHashSet<>(old.keySet());
        sets.addAll(now.keySet());
        List<String> out = new java.util.ArrayList<>();
        for (Data.SkillSet set : sets) {
            int a = old.getOrDefault(set, 0);
            int b = now.getOrDefault(set, 0);
            if (a == b || Math.max(a, b) < 2) continue;
            List<String> parts = new java.util.ArrayList<>();
            Map<String, Integer> idsOld = orEmpty(Planner.setStep(set.ids, a));
            Map<String, Integer> idsNew = orEmpty(Planner.setStep(set.ids, b));
            part(parts, Lang.t("Health", "Leben"), idsNew, idsOld, "rawHealth", "");
            part(parts, "Mana Regen", idsNew, idsOld, "manaRegen", "/5s");
            int[] spOld = Planner.setStep(set.sp, a);
            int[] spNew = Planner.setStep(set.sp, b);
            int points = (spNew == null ? 0 : java.util.Arrays.stream(spNew).sum())
                    - (spOld == null ? 0 : java.util.Arrays.stream(spOld).sum());
            if (points != 0) parts.add(Lang.t("Skill points ", "Skillpunkte ") + (points > 0 ? "+" : "") + points);
            String[] spells = {"1st", "2nd", "3rd", "4th"};
            for (int i = 0; i < 4; i++) {
                part(parts, Lang.t(spells[i] + " spell cost", (i + 1) + ". Zauberkosten"), idsNew, idsOld,
                        "raw" + spells[i] + "SpellCost", "");
            }
            part(parts, Lang.t("Loot", "Beute"), idsNew, idsOld, "lootBonus", "%");
            out.add((set.name == null ? "Set" : set.name + "-Set") + " " + a + " → " + b
                    + Lang.t(" pieces", " Teile") + (parts.isEmpty() ? "" : ": " + String.join(" · ", parts)));
        }
        return String.join("\n", out);
    }

    private static Map<String, Integer> orEmpty(Map<String, Integer> map) {
        return map == null ? Map.of() : map;
    }

    private static void part(List<String> parts, String label, Map<String, Integer> now, Map<String, Integer> old,
                             String key, String unit) {
        int d = now.getOrDefault(key, 0) - old.getOrDefault(key, 0);
        if (d != 0) parts.add(label + " " + (d > 0 ? "+" : "") + d + unit);
    }

    /** Anteil der Kurve, der als Element-% ankommt: Verteidigung/Feuer und Agilität/Luft sind schwächer. */
    static final double[] SKILL_FACTOR = {1, 1, 1, 0.867, 0.951};

    /** Wie viel Prozent ein Skillpunkte-Wert bringt (Kurve aus dem Spiel, ab 150 gedeckelt). */
    static double skillPercent(int points) {
        if (points <= 0) return 0;
        double r = 0.9908;
        return r / (1 - r) * (1 - Math.pow(r, Math.min(points, 150))) / 100;
    }

    /**
     * Pulver auf der Waffe: jedes wandelt einen Teil des neutralen Grundschadens in sein Element um und
     * legt eigenen Schaden drauf. Je Pulver: {Element 1-5, min, max, umgewandelte Prozent}.
     */
    static double[] powdered(double[] base, List<int[]> powders) {
        double[] out = base.clone();
        for (int[] p : powders) {
            double moved = Math.min(out[0], base[0] * p[3] / 100.0);
            out[0] -= moved;
            out[p[0]] += moved + (p[1] + p[2]) / 2.0;
        }
        return out;
    }

    /** Anteile der Elemente am Schaden. Ohne bekannte Waffe: etwas neutral, der Rest die Build-Elemente. */
    private static double[] shares(double[] damage, List<String> elements) {
        double[] out = new double[6];
        double sum = 0;
        if (damage != null) {
            for (double d : damage) sum += d;
        }
        if (sum > 0) {
            for (int i = 0; i < 6; i++) out[i] = damage[i] / sum;
            return out;
        }
        out[0] = elements.isEmpty() ? 1 : 0.4;
        for (String element : elements) {
            for (int i = 0; i < 5; i++) {
                if (Planner.ELEMENTS[i].equalsIgnoreCase(element)) out[i + 1] = 0.6 / elements.size();
            }
        }
        return out;
    }

    /**
     * Was der Ability-Baum für die Rechnung festlegt: Umwandlung des Hauptzaubers samt Verstärkungen
     * (z. B. Windstorm, Nimble String), Element-Masteries flach und in Prozent, Manakosten des Hauptzaubers.
     * Die Werte je Knoten kommen aus dem Generator (builds.json "mods", gleiche Regeln wie tools/optimize.py).
     */
    public record Spell(String cls, double[] conv, double[] flat, double[] pct, int cost, List<String> nodes) {
        public static Spell of(String cls, List<String> unlocked) {
            Map<String, Data.Mod> mods = Data.mods == null ? null : Data.mods.get(cls);
            if (mods == null || unlocked == null || unlocked.isEmpty()) return null;
            double[] conv = new double[6];
            double[] flat = new double[6];
            double[] pct = new double[6];
            int cost = 0;
            List<String> used = new java.util.ArrayList<>();
            boolean spell = unlocked.stream().anyMatch(n -> mods.containsKey(n) && mods.get(n).base);
            boolean replaced = unlocked.stream().anyMatch(n -> mods.containsKey(n) && mods.get(n).replace != null);
            for (String name : unlocked) {
                Data.Mod m = mods.get(name);
                // Verstärkungen zählen nur mit dem Zauber selbst
                if (m == null || (!spell && (m.base || m.replace != null || sum(m.conv) != 0 || m.cost != 0))) continue;
                // Ersetzt ein Knoten den Zauber (Phantom Ray), gilt dessen Umwandlung statt der des Zaubers
                double[] add = m.replace != null ? m.replace : m.base && replaced ? new double[6] : m.conv;
                for (int i = 0; i < 6; i++) {
                    conv[i] += add[i];
                    flat[i] += m.flat[i];
                    pct[i] += m.pct[i];
                }
                cost += m.cost;
                used.add(name);
            }
            for (int i = 0; i < 6; i++) conv[i] = Math.max(0, conv[i]);
            return new Spell(cls, sum(conv) > 0 ? conv : null, flat, pct, Math.max(1, cost), used);
        }

        /** Elemente, die der Baum betont: Umwandlung oder Mastery. */
        public List<String> elements() {
            List<String> out = new java.util.ArrayList<>();
            for (int i = 0; i < 5; i++) {
                if ((conv != null && conv[i + 1] > 0) || pct[i + 1] > 0) out.add(Planner.ELEMENTS[i]);
            }
            return out;
        }
    }

    /** Der gerade gelesene Baum des Spielers (Game setzt ihn), null solange unbekannt. */
    public static volatile Spell tree;

    private static Spell spellFor(Data.Build build) {
        Spell t = tree;
        return t != null && build != null && t.cls().equals(build.cls) ? t : null;
    }

    /** Alles, was nicht von den selbst verteilten Skillpunkten abhängt: einmal je Ausrüstung rechnen. */
    static final class Totals {
        final int[] sp = new int[5];
        double dps;
        double[] share;
        final double[] pct = new double[6];
        double pctAll;
        double flat;
        double crit;
        double hp;
        double manaIn = 25;
        double cost;
        double regenRaw;
        double regenPct;
        double lifeSteal;
        double speed = 100;
        double walk = 100; // nur „Walk Speed“; speed zählt fürs Urteil auch das Sprinten anteilig
        double loot = 100;
        double xp = 100;
        int level;
    }

    static double[] profile(List<Gear> gear, int[] assigned, Data.Build build, int level) {
        return finish(totals(gear, build, level), assigned);
    }

    static Totals totals(List<Gear> gear, Data.Build build, int level) {
        return totals(gear, build, level, spellFor(build));
    }

    /** Wie oben, aber mit einem vorgegebenen Baum (der Optimierer rechnet unabhängig von {@link #tree}). */
    static Totals totals(List<Gear> gear, Data.Build build, int level, Spell tree) {
        Map<String, Double> w = build == null || build.w == null ? GENERIC : build.w;
        List<String> elements = build == null ? List.of() : build.el;
        boolean spellish = g(w, "spell") >= g(w, "main");
        // Meteor ist beim Mage der 3. Zauber, sonst ist der Hauptzauber der erste
        int mainSpell = build != null && "mage".equals(build.cls) ? 2 : 0;
        Spell spell = spellish ? tree : null;
        Totals t = new Totals();
        t.level = level;
        int[] sp = t.sp;
        double[] weapon = null;
        double[] raw = new double[7];
        t.hp = 5 * level + 5;
        List<Map<String, Integer>> all = new java.util.ArrayList<>();
        List<Data.Item> bases = bases(gear);
        int[] bonus = Planner.setBonus(bases);
        for (int i = 0; i < 5; i++) sp[i] += bonus[i];
        for (Gear piece : gear) {
            all.add(piece.stats());
            if (piece.base() != null) {
                t.hp += piece.base().hp;
                if (Planner.isWeapon(piece.base().slot)) {
                    t.dps = piece.base().dps;
                    weapon = piece.damage() == null ? null : piece.damage().clone();
                    double plain = sum(piece.base().el);
                    if (plain > 0) t.dps *= sum(weapon) / plain;
                }
                for (int i = 0; i < 5; i++) sp[i] += piece.base().sp[i];
            }
        }
        if (spell != null && weapon != null && sum(weapon) > 0 && sum(spell.flat()) > 0) {
            // Masteries legen Grundschaden drauf: die Zauber-DPS wachsen im selben Verhältnis
            double before = sum(weapon);
            for (int i = 0; i < 6; i++) weapon[i] += spell.flat()[i];
            t.dps *= sum(weapon) / before;
        }
        if (spell != null) {
            for (int i = 0; i < 6; i++) t.pct[i] += spell.pct()[i];
        }
        Planner.setCounts(bases).forEach((set, count) -> {
            Map<String, Integer> ids = Planner.setStep(set.ids, count);
            if (ids != null) all.add(ids);
        });
        all.add(character);
        for (Map<String, Integer> stats : all) {
            for (Map.Entry<String, Integer> e : stats.entrySet()) {
                String key = e.getKey();
                double v = e.getValue();
                String low = key.toLowerCase(Locale.ROOT);
                if (low.contains("spellcost")) {
                    // Wer einen Zauber spammt, merkt vor allem dessen Kosten
                    int nr = low.contains("1st") ? 0 : low.contains("2nd") ? 1 : low.contains("3rd") ? 2 : 3;
                    double weight = !spellish ? 0.25 : nr == mainSpell ? 0.7 : 0.1;
                    t.cost += weight * (key.startsWith("raw") ? v / 35 : v / 100);
                } else if (low.contains("damage") && !key.equals("criticalDamageBonus")) {
                    if (spellish ? low.contains("mainattack") : low.contains("spell")) continue;
                    int element = element(low);
                    if (key.startsWith("raw")) raw[element < 0 ? 6 : element] += v;
                    else if (element >= 0) t.pct[element] += v;
                    else if (low.contains("elemental")) {
                        for (int i = 1; i < 6; i++) t.pct[i] += v;
                    } else t.pctAll += v;
                } else {
                    switch (key) {
                        case "criticalDamageBonus" -> t.crit += v / 100;
                        case "rawHealth" -> t.hp += v;
                        // Nur Set-Boni und Tomes: bei Items stehen diese Punkte in den Grundwerten
                        case "rawStrength" -> sp[0] += (int) v;
                        case "rawDexterity" -> sp[1] += (int) v;
                        case "rawIntelligence" -> sp[2] += (int) v;
                        case "rawDefence" -> sp[3] += (int) v;
                        case "rawAgility" -> sp[4] += (int) v;
                        case "manaRegen" -> t.manaIn += v;
                        case "manaSteal" -> t.manaIn += 0.8 * v;
                        case "healthRegenRaw" -> t.regenRaw += v;
                        case "healthRegen" -> t.regenPct += v;
                        case "lifeSteal" -> t.lifeSteal += v;
                        case "walkSpeed" -> {
                            t.speed += v;
                            t.walk += v;
                        }
                        case "sprint" -> t.speed += 0.2 * v;
                        case "lootBonus" -> t.loot += v;
                        case "lootQuality" -> t.loot += 0.5 * v;
                        case "combatExperience" -> t.xp += v;
                        default -> { }
                    }
                }
            }
        }
        double[] share = shares(weapon, spell != null && !spell.elements().isEmpty() ? spell.elements() : elements);
        // Zauber wandeln einen Teil des Schadens um: neutraler Anteil behält die Verteilung der Waffe
        double[] conversion = !spellish ? null : spell != null && spell.conv() != null ? spell.conv() : conversion(build);
        if (conversion != null) {
            double total = sum(conversion);
            for (int i = 0; i < 6; i++) {
                share[i] = (conversion[0] * share[i] + (i == 0 ? 0 : conversion[i])) / total;
            }
        }
        t.share = share;
        t.flat = raw[6];
        for (int i = 0; i < 6; i++) {
            if (share[i] > 0) t.flat += raw[i];
        }
        return t;
    }

    /** Schaden je nach Skillpunkten; assigned = von Hand verteilt, ohne Item- und Set-Boni. */
    static double damage(Totals t, int[] assigned) {
        double mix = 0;
        for (int i = 0; i < 6; i++) {
            // Skillpunkte verstärken je ein Element: Stärke Erde, Geschick Donner, ... Agilität Luft
            double skill = i == 0 ? 0 : skillPercent(assigned[i - 1] + t.sp[i - 1]) * SKILL_FACTOR[i - 1];
            mix += t.share[i] * Math.max(0, 1 + (t.pctAll + t.pct[i]) / 100 + skill);
        }
        return (Math.max(t.dps, 1) * Math.max(0.2, mix) + Math.max(0, t.flat))
                * (1 + skillPercent(assigned[0] + t.sp[0]) + skillPercent(assigned[1] + t.sp[1]) * (1 + t.crit));
    }

    /**
     * Lebensregeneration der Ausrüstung je Takt (alle 4 Sekunden, Wiki „Identifications“). Bei einem Minus rechnen wir
     * mit dem reinen Wert: wie Prozente darauf wirken, ist nicht belegt. Unter -100 % kippt ein Plus ins Minus.
     */
    static double regen(Totals t) {
        return t.regenRaw < 0 ? t.regenRaw : t.regenRaw * (1 + t.regenPct / 100);
    }

    /** Zieht das Teil für sich allein spürbar Leben ab? Solche Teile schlagen wir nie vor (wie drains in tools/gen_builds.py). */
    static boolean drains(Data.Item it, int level) {
        return it.ids.getOrDefault("healthRegenRaw", 0) < -0.01 * (60 * level + 100)
                || it.ids.getOrDefault("healthRegen", 0) <= -100;
    }

    /** Langsamer soll kein Vorschlag machen (wie SPEED_MIN in tools/gen_builds.py), in Prozent vom normalen Tempo. */
    static final double SPEED_MIN = 85;

    /** Dauer-Nachteile: 0 = keine, sonst wie schwer. Lebensabzug, Lebensraub im Minus, stark gebremst, zu wenig Leben. */
    static double burden(Totals t, double hpMin) {
        double usual = 60.0 * t.level + 100;
        return Math.max(0, -regen(t)) / (0.02 * usual) + Math.max(0, -t.lifeSteal) / (0.05 * usual)
                + Math.max(0, SPEED_MIN - t.walk) / 10 + Math.max(0, hpMin - t.hp) / (0.2 * usual);
    }

    /** Warnungen in Klartext zu einer ganzen Ausrüstung, leer wenn nichts dauerhaft schadet. */
    public static List<String> warnings(List<Data.Item> items, int level) {
        List<Gear> gear = new java.util.ArrayList<>();
        for (Data.Item item : items) if (item != null) gear.add(new Gear(item.ids, item));
        Totals t = totals(gear, null, level, null);
        List<String> out = new java.util.ArrayList<>();
        long loss = Math.round(-regen(t) / 4);
        if (loss > 0) {
            out.add(Lang.t("Loses about " + loss + " health per second",
                    "Verliert etwa " + loss + " Leben pro Sekunde"));
        }
        if (t.lifeSteal < 0) out.add(Lang.t("Main attacks cost health", "Normalangriffe kosten Leben"));
        if (t.hp < 0.25 * level * level) { // etwa ein Viertel des Üblichen (typical_health in tools/gen_builds.py)
            out.add(Lang.t("Very little health: " + Math.round(t.hp), "Sehr wenig Leben: " + Math.round(t.hp)));
        }
        if (t.walk < SPEED_MIN) {
            out.add(Lang.t("Slows you down by " + Math.round(100 - t.walk) + "%", "Bremst dich um " + Math.round(100 - t.walk) + " %"));
        }
        return out;
    }

    static double mana(Totals t, int[] assigned) {
        return Math.max(1, t.manaIn) * (1 + 0.5 * skillPercent(assigned[2] + t.sp[2])) / Math.max(0.5, 1 + t.cost);
    }

    static double[] finish(Totals t, int[] assigned) {
        int[] sp = new int[5];
        for (int i = 0; i < 5; i++) sp[i] = assigned[i] + t.sp[i];
        double health = Math.max(1, t.hp) * (1 + 0.3 * skillPercent(sp[3]) + 0.3 * skillPercent(sp[4]));
        // Ein Minus zählt voll: es zieht dauernd Leben ab
        double sustain = Math.max(1, 5 * t.level + 10 + regen(t) + 0.5 * t.lifeSteal);
        return new double[]{damage(t, assigned), health, mana(t, assigned), sustain, Math.max(10, t.speed),
                Math.max(10, t.loot), Math.max(10, t.xp)};
    }

    /** 0 neutral, 1-5 Erde bis Luft, -1 wenn der Wert kein bestimmtes Element nennt. */
    private static int element(String low) {
        if (low.contains("neutral")) return 0;
        for (int i = 0; i < 5; i++) {
            if (low.contains(Planner.ELEMENTS[i].toLowerCase(Locale.ROOT))) return i + 1;
        }
        return -1;
    }

    static double sum(double[] values) {
        double total = 0;
        if (values != null) {
            for (double v : values) total += v;
        }
        return total;
    }

    private static double g(Map<String, Double> w, String key) {
        return w.getOrDefault(key, 0.0);
    }
}
