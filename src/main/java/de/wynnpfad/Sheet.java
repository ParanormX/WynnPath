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
 * Eine Arbeitsfläche des Build-Editors: Ausrüstung mit Pulvern, Skillpunkte, Ability-Baum, Tomes, Aspekte
 * und eingeschaltete Boosts. Wird in den Einstellungen gespeichert und als lesbarer Text geteilt.
 * Copyright (c) 2026 WynnPath.
 */
public final class Sheet {
    /** Tome-Plätze laut Wiki „Mastery Tomes“: 14 Stück. */
    public static final String[] TOME_SLOTS = {"weapon_tome", "weapon_tome", "armour_tome", "armour_tome",
            "armour_tome", "armour_tome", "mysticism_tome", "mysticism_tome", "expertise_tome", "expertise_tome",
            "marathon_tome", "marathon_tome", "lootrun_tome", "guild_tome"};
    /** Ab diesem Level gibt es je einen weiteren Aspekt-Platz (Wiki „Aspects“). */
    public static final int[] ASPECT_LEVELS = {1, 20, 40, 60, 80};
    private static final String LETTERS = "etwfa";

    public String name = "";
    public String cls = "archer";
    public int level = 1;
    /** Namen je Platz, Reihenfolge wie Optimizer.SLOTS (0 = Waffe). */
    public String[] gear = new String[Optimizer.SLOTS.length];
    /** Pulver je Platz als „t7t7e6“. */
    public String[] powders = new String[Optimizer.SLOTS.length];
    /** Fähigkeiten in der Reihenfolge des Freischaltens. */
    public List<String> tree = new ArrayList<>();
    /** Von Hand verteilte Skillpunkte; null = WynnPath verteilt. */
    public int[] skills;
    public String[] tomes = new String[TOME_SLOTS.length];
    /** Aspekt -> Stufe ab 1. */
    public Map<String, Integer> aspects = new LinkedHashMap<>();
    public List<String> boosts = new ArrayList<>();

    /** Nach dem Laden: Felder, die es früher nicht gab oder die von Hand kaputtgingen, auffüllen. */
    public Sheet fix() {
        if (name == null) name = "";
        if (cls == null || !Data.trees.containsKey(cls)) cls = "archer";
        level = Math.max(1, Math.min(maxLevel(), level));
        gear = size(gear, Optimizer.SLOTS.length);
        powders = size(powders, Optimizer.SLOTS.length);
        tomes = size(tomes, TOME_SLOTS.length);
        for (int i = 0; i < gear.length; i++) {
            if (gear[i] != null && Data.item(gear[i]) == null) gear[i] = null;
            if (gear[i] == null) powders[i] = null;
            else powders[i] = cleanPowders(powders[i], Data.item(gear[i]));
        }
        for (int i = 0; i < tomes.length; i++) {
            Data.Tome t = tomes[i] == null ? null : Data.tomes.get(tomes[i]);
            if (t == null || !t.sub.equals(TOME_SLOTS[i])) tomes[i] = null;
        }
        tree = tree == null ? new ArrayList<>() : valid(cls, tree);
        if (skills != null && skills.length != 5) skills = null;
        if (skills != null) for (int i = 0; i < 5; i++) skills[i] = Math.max(0, Math.min(100, skills[i]));
        if (aspects == null) aspects = new LinkedHashMap<>();
        aspects.keySet().removeIf(a -> aspect(cls, a) == null);
        aspects.replaceAll((a, t) -> Math.max(1, Math.min(aspect(cls, a).need.length, t == null ? 1 : t)));
        if (boosts == null) boosts = new ArrayList<>();
        return this;
    }

    private static String[] size(String[] in, int n) {
        return in == null ? new String[n] : in.length == n ? in : Arrays.copyOf(in, n);
    }

    public static int maxLevel() {
        return Data.bands[Data.bands.length - 1][1];
    }

    public Sheet copy() {
        Sheet s = new Sheet();
        s.name = name;
        s.cls = cls;
        s.level = level;
        s.gear = gear.clone();
        s.powders = powders.clone();
        s.tree = new ArrayList<>(tree);
        s.skills = skills == null ? null : skills.clone();
        s.tomes = tomes.clone();
        s.aspects = new LinkedHashMap<>(aspects);
        s.boosts = new ArrayList<>(boosts);
        return s;
    }

    public String label() {
        return !name.isBlank() ? name : gear[0] != null ? gear[0] : Lang.t("New build", "Neuer Build");
    }

    /** Teil einsetzen (null = Platz leeren). Eine Waffe einer anderen Klasse wechselt die Klasse. */
    public void put(int slot, String item) {
        gear[slot] = item;
        powders[slot] = item == null ? null : cleanPowders(powders[slot], Data.item(item));
        if (slot == 0 && item != null) {
            String c = BuildImport.classOf(Data.item(item).slot);
            if (c != null) setClass(c);
        }
    }

    public void setClass(String c) {
        if (c.equals(cls)) return;
        cls = c;
        tree.clear();
        aspects.clear();
        boosts.clear();
        if (gear[0] != null && !c.equals(BuildImport.classOf(Data.item(gear[0]).slot))) {
            gear[0] = null;
            powders[0] = null;
        }
    }

    // ------------------------------------------------------------- Pulver

    /** Mindestlevel des Items je Pulverstufe I bis VII (Wiki „Powders“). */
    private static final int[] POWDER_LEVEL = {1, 5, 15, 25, 40, 55, 70};

    /** Höchste Pulverstufe, die auf ein Item dieses Levels passt. */
    public static int maxPowder(int itemLevel) {
        int tier = 1;
        for (int i = 0; i < 7; i++) if (itemLevel >= POWDER_LEVEL[i]) tier = i + 1;
        return tier;
    }

    /** Nur gültige Pulver, höchstens so viele wie Plätze da sind. */
    static String cleanPowders(String text, Data.Item item) {
        if (text == null || item == null || item.powder <= 0) return null;
        StringBuilder out = new StringBuilder();
        String t = text.toLowerCase(Locale.ROOT);
        for (int i = 0; i + 1 < t.length() && out.length() < item.powder * 2; i += 2) {
            int tier = t.charAt(i + 1) - '0';
            if (LETTERS.indexOf(t.charAt(i)) < 0 || tier < 1 || tier > 7) continue;
            out.append(t.charAt(i)).append(Math.min(tier, maxPowder(item.level)));
        }
        return out.isEmpty() ? null : out.toString();
    }

    /** „t7e6“ -> {{2,7},{1,6}}: Element 1 bis 5, Stufe. */
    public static List<int[]> powderList(String text) {
        List<int[]> out = new ArrayList<>();
        if (text == null) return out;
        for (int i = 0; i + 1 < text.length(); i += 2) {
            out.add(new int[]{LETTERS.indexOf(text.charAt(i)) + 1, text.charAt(i + 1) - '0'});
        }
        return out;
    }

    public void addPowder(int slot, int element, int tier) {
        Data.Item item = gear[slot] == null ? null : Data.item(gear[slot]);
        if (item == null) return;
        String now = powders[slot] == null ? "" : powders[slot];
        if (now.length() / 2 >= item.powder) return;
        powders[slot] = cleanPowders(now + LETTERS.charAt(element - 1) + tier, item);
    }

    public void removePowder(int slot, int index) {
        String now = powders[slot];
        if (now == null || index * 2 + 1 >= now.length()) return;
        now = now.substring(0, index * 2) + now.substring(index * 2 + 2);
        powders[slot] = now.isEmpty() ? null : now;
    }

    // ------------------------------------------------------------- Ability-Baum

    public int spent() {
        return spent(cls, tree);
    }

    static int spent(String cls, List<String> have) {
        return have.stream().mapToInt(a -> Data.trees.get(cls).nodes.get(a).cost).sum();
    }

    /** Warum sich eine Fähigkeit gerade nicht freischalten lässt, oder null, wenn es geht. */
    public String blocked(String node) {
        Data.Tree t = Data.trees.get(cls);
        Data.Node n = t.nodes.get(node);
        Set<String> have = new HashSet<>(tree);
        if (Planner.locked(t, have, node)) {
            String by = tree.stream().filter(h -> n.locks.contains(h) || t.nodes.get(h).locks.contains(node))
                    .findFirst().orElse("");
            return Lang.t("Blocked by " + by, "Blockiert durch " + by);
        }
        for (String need : n.need) {
            if (!have.contains(need)) return Lang.t("Needs " + need + " first", "Braucht zuerst " + need);
        }
        if (!node.equals(t.root) && n.adj.stream().noneMatch(have::contains)) {
            return Lang.t("Not connected to your tree yet", "Noch nicht mit deinem Baum verbunden");
        }
        if (!Planner.archetypeOk(t, have, n)) {
            return Lang.t("Needs " + n.amount + " abilities of " + n.req, "Braucht " + n.amount + " Fähigkeiten von "
                    + n.req);
        }
        if (spent() + n.cost > Planner.abilityPoints(level)) {
            return Lang.t("Not enough ability points at this level", "Nicht genug Ability-Punkte auf diesem Level");
        }
        return null;
    }

    /** Freischalten oder zurücknehmen; mit einer Fähigkeit fällt alles weg, was ohne sie nicht mehr geht. */
    public boolean toggle(String node) {
        if (tree.contains(node)) {
            tree.remove(node);
            tree = valid(cls, tree);
            return true;
        }
        if (blocked(node) != null) return false;
        tree.add(node);
        return true;
    }

    /** Was aus einer Liste von Fähigkeiten nach den Regeln des Baums übrig bleibt, in möglicher Reihenfolge. */
    public static List<String> valid(String cls, List<String> wanted) {
        Data.Tree t = Data.trees.get(cls);
        List<String> open = new ArrayList<>(wanted);
        open.removeIf(n -> n == null || !t.nodes.containsKey(n));
        List<String> out = new ArrayList<>();
        Set<String> have = new HashSet<>();
        int spent = 0;
        boolean more = true;
        while (more) {
            more = false;
            for (int i = 0; i < open.size(); i++) {
                String n = open.get(i);
                if (have.contains(n) || !Planner.canUnlock(t, have, n, spent)) continue;
                out.add(n);
                have.add(n);
                spent += t.nodes.get(n).cost;
                open.remove(i);
                more = true;
                break;
            }
        }
        return out;
    }

    // ------------------------------------------------------------- Aspekte

    public static EditorData.Aspect aspect(String cls, String name) {
        return EditorData.get().aspects.get(cls).stream().filter(a -> a.name.equals(name)).findFirst().orElse(null);
    }

    public int aspectSlots() {
        return (int) Arrays.stream(ASPECT_LEVELS).filter(l -> level >= l).count();
    }

    /** Eine Stufe weiter; nach der höchsten wieder aus. Gibt einen Grund zurück, wenn es nicht geht. */
    public String cycleAspect(String aspect) {
        EditorData.Aspect a = aspect(cls, aspect);
        Integer tier = aspects.get(aspect);
        if (tier != null) {
            if (tier >= a.need.length) aspects.remove(aspect);
            else aspects.put(aspect, tier + 1);
            return null;
        }
        if (aspects.size() >= aspectSlots()) {
            return Lang.t("All aspect slots of this level are in use", "Alle Aspekt-Plätze dieses Levels sind belegt");
        }
        if (a.rarity.equals("mythic") && aspects.keySet().stream().anyMatch(x -> aspect(cls, x).rarity.equals("mythic"))) {
            return Lang.t("Only one mythic aspect at a time", "Nur ein mythischer Aspekt gleichzeitig");
        }
        aspects.put(aspect, 1);
        return null;
    }

    // ------------------------------------------------------------- Kurzer Code für den Chat

    private static final String DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_";
    private static final java.util.regex.Pattern CODE = java.util.regex.Pattern.compile("WPB1\\.([0-9A-Za-z_\\-.~\\s]{20,400}?)!");
    private static final String[] CLASSES = {"archer", "assassin", "mage", "shaman", "warrior"};

    /** Fester Kurzname aus n Zeichen; hängt nur am Namen und bleibt gleich, wenn Items dazukommen. */
    static String tag(String name, int n) {
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        long v = crc.getValue() * 2654435761L & 0xFFFFFFFFFFFFL;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            out.append(DIGITS.charAt((int) (v >>> 42 - 6 * i & 63)));
        }
        return out.toString();
    }

    /** Klasse, Level, Ausrüstung mit Pulvern und Ability-Baum in höchstens 240 Zeichen. */
    public String toCode() {
        StringBuilder out = new StringBuilder("WPB1.").append(Arrays.asList(CLASSES).indexOf(cls)).append(Integer.toString(level, 36)).append('.');
        for (String item : gear) out.append(item == null || item.startsWith(Craft.MARK) ? "~~~~~" : tag(item, 5));
        out.append('.');
        for (int i = 0; i < powders.length; i++) {
            if (powders[i] != null && !powders[i].isEmpty() && gear[i] != null) out.append(i).append('-').append(powders[i]).append('~');
        }
        out.append('.');
        for (String node : tree) if (out.length() < 236) out.append(tag(node, 3));
        return out.append('!').toString();
    }

    /** Sucht einen Code in einer Chatzeile (auch mit Leerzeichen vom Umbruch); null, wenn keiner darin steht. */
    public static Sheet fromCode(String text) {
        if (text == null) return null;
        java.util.regex.Matcher m = CODE.matcher(text);
        if (!m.find()) return null;
        String[] part = m.group(1).replaceAll("\\s+", "").split("\\.", -1);
        if (part.length != 4 || !part[0].matches("[0-4][0-9a-z]{1,2}")) return null;
        Sheet s = new Sheet();
        s.cls = CLASSES[part[0].charAt(0) - '0'];
        s.level = Integer.parseInt(part[0].substring(1), 36);
        Map<String, String> items = new java.util.HashMap<>();
        for (String name : Data.items.keySet()) items.put(tag(name, 5), name);
        for (int i = 0; i < s.gear.length && i * 5 + 5 <= part[1].length(); i++) {
            Data.Item item = Data.item(items.get(part[1].substring(i * 5, i * 5 + 5)));
            if (item != null && s.fits(i, item)) s.gear[i] = item.name;
        }
        for (String powder : part[2].split("~")) {
            if (powder.matches("[0-8]-[etwfa1-7]{2,12}") && s.gear[powder.charAt(0) - '0'] != null) s.powders[powder.charAt(0) - '0'] = powder.substring(2);
        }
        Map<String, String> nodes = new java.util.HashMap<>();
        for (String node : Data.trees.get(s.cls).nodes.keySet()) nodes.put(tag(node, 3), node);
        for (int i = 0; i + 3 <= part[3].length(); i += 3) {
            String node = nodes.get(part[3].substring(i, i + 3));
            if (node != null) s.tree.add(node);
        }
        return s.fix();
    }

    // ------------------------------------------------------------- Teilen als Text

    public String toText() {
        StringBuilder out = new StringBuilder("WynnPath build: ").append(label()).append('\n');
        out.append("Class: ").append(cls).append('\n').append("Level: ").append(level).append('\n');
        for (int i = 0; i < gear.length; i++) {
            if (gear[i] == null) continue;
            out.append("> ").append(gear[i]);
            if (powders[i] != null) out.append(" [").append(powders[i]).append(']');
            out.append('\n');
        }
        for (Craft.Plan p : Store.state.crafts) {
            if (Arrays.asList(gear).contains(Craft.MARK + p.name)) out.append(p.toLine()).append('\n');
        }
        if (skills != null) out.append("Skills: ").append(join(skills)).append('\n');
        if (!tree.isEmpty()) out.append("Tree: ").append(String.join("; ", tree)).append('\n');
        List<String> books = Arrays.stream(tomes).filter(t -> t != null).toList();
        if (!books.isEmpty()) out.append("Tomes: ").append(String.join("; ", books)).append('\n');
        if (!aspects.isEmpty()) {
            List<String> list = new ArrayList<>();
            aspects.forEach((a, t) -> list.add(a + " " + t));
            out.append("Aspects: ").append(String.join("; ", list)).append('\n');
        }
        if (!boosts.isEmpty()) out.append("Boosts: ").append(String.join("; ", boosts)).append('\n');
        return out.toString();
    }

    private static String join(int[] values) {
        return String.join(" ", Arrays.stream(values).mapToObj(String::valueOf).toList());
    }

    /** Liest eigenen Text und einfache Item-Listen. null, wenn nichts Brauchbares darin steht. */
    public static Sheet fromText(String text) {
        if (text == null || text.isBlank() || text.length() > 20_000) return null;
        Sheet s = new Sheet();
        boolean any = false;
        boolean levelSet = false;
        List<String> rest = new ArrayList<>();
        Map<String, String> crafted = new LinkedHashMap<>();
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.strip();
            int colon = line.indexOf(": ");
            String key = colon < 0 ? "" : line.substring(0, colon);
            String value = colon < 0 ? "" : line.substring(colon + 2).strip();
            switch (key) {
                case "WynnPath build" -> s.name = value.length() > 40 ? value.substring(0, 40) : value;
                case "Class" -> {
                    if (Data.trees.containsKey(value)) s.cls = value;
                }
                case "Level" -> {
                    if (value.matches("\\d{1,3}")) {
                        s.level = Integer.parseInt(value);
                        levelSet = true;
                    }
                }
                case "Skills" -> {
                    String[] parts = value.split(" +");
                    if (parts.length == 5 && Arrays.stream(parts).allMatch(p -> p.matches("\\d{1,3}"))) {
                        s.skills = Arrays.stream(parts).mapToInt(Integer::parseInt).toArray();
                    }
                }
                case "Tree" -> s.tree = new ArrayList<>(List.of(value.split("; ")));
                case "Tomes" -> {
                    for (String t : value.split("; ")) s.putTome(t);
                }
                case "Aspects" -> {
                    for (String a : value.split("; ")) {
                        int cut = a.lastIndexOf(' ');
                        if (cut > 0 && a.substring(cut + 1).matches("\\d")) {
                            s.aspects.put(a.substring(0, cut), Integer.parseInt(a.substring(cut + 1)));
                        }
                    }
                }
                case "Boosts" -> s.boosts = new ArrayList<>(List.of(value.split("; ")));
                case "WynnPath craft" -> {
                    Craft.Plan p = Craft.Plan.parse(line);
                    if (p != null && !Craft.eaten(p.type)) crafted.put(Craft.MARK + p.name, Craft.MARK + Craft.take(p).name);
                }
                default -> rest.add(line);
            }
        }
        for (String line : rest) {
            if (line.startsWith("> " + Craft.MARK)) {
                String own = line.substring(2);
                String[] powder = {null};
                int open = own.lastIndexOf(" [");
                if (open > 0 && own.endsWith("]")) {
                    powder[0] = own.substring(open + 2, own.length() - 1);
                    own = own.substring(0, open);
                }
                Data.Item item = Data.item(crafted.get(own));
                int slot = item == null ? -1 : s.freeSlot(item);
                if (slot < 0) continue;
                s.gear[slot] = item.name;
                s.powders[slot] = powder[0];
                if (slot == 0) s.cls = BuildImport.classOf(item.slot);
                any = true;
                continue;
            }
            for (String part : line.split(",(?![^\\[]*])|;")) {
                Data.Item item = BuildImport.find(BuildImport.clean(part));
                if (item == null) continue;
                int slot = s.freeSlot(item);
                if (slot < 0) continue;
                s.gear[slot] = item.name;
                int open = part.indexOf('[');
                int close = part.indexOf(']', open + 1);
                if (open > 0 && close > open) s.powders[slot] = part.substring(open + 1, close).replace(" ", "");
                if (slot == 0) s.cls = BuildImport.classOf(item.slot);
                if (!levelSet) s.level = Math.max(s.level, item.level);
                any = true;
            }
        }
        if (!any && s.tree.isEmpty()) return null;
        return s.fix();
    }

    private void putTome(String name) {
        Data.Tome t = Data.tomes.get(name);
        if (t == null) return;
        for (int i = 0; i < TOME_SLOTS.length; i++) {
            if (tomes[i] == null && TOME_SLOTS[i].equals(t.sub)) {
                tomes[i] = name;
                return;
            }
        }
    }

    /** Erster freier passender Platz für ein Item, -1 wenn keiner frei ist. */
    public int freeSlot(Data.Item item) {
        for (int i = 0; i < gear.length; i++) if (gear[i] == null && fits(i, item)) return i;
        return -1;
    }

    public static boolean fits(int slot, Data.Item item) {
        return slot == 0 ? Planner.isWeapon(item.slot) : Optimizer.SLOTS[slot].equals(item.slot);
    }

    /** Aus einem WynnPath-Build für eine Stufe. */
    public static Sheet of(Data.Build b, int band, boolean luxury) {
        Sheet s = new Sheet();
        s.name = b.name();
        s.cls = b.cls;
        s.level = Data.bands[band][1];
        String[] from = b.gear[band][luxury ? 1 : 0];
        for (int i = 0; i < from.length && i < s.gear.length; i++) s.gear[i] = from[i];
        int points = Planner.abilityPoints(s.level);
        List<String> fit = new ArrayList<>();
        int spent = 0;
        for (String a : b.ab) {
            Data.Node n = Data.trees.get(b.cls).nodes.get(a);
            if (n == null || spent + n.cost > points) continue;
            spent += n.cost;
            fit.add(a);
        }
        s.tree = fit;
        return s.fix();
    }

    /** Als eigener Build in die Liste „Eigene“ übernehmen. */
    public Data.Build toBuild() {
        String[] parts = gear.clone();
        // Gecraftete Teile kennt nur der Editor
        for (int i = 0; i < parts.length; i++) if (Craft.item(parts[i]) != null) parts[i] = null;
        BuildImport.Parsed p = new BuildImport.Parsed(parts, cls, level, List.of(), null);
        Data.Build b = BuildImport.create(p);
        b.name = label();
        b.nameDe = label();
        if (!tree.isEmpty()) {
            b.ab = new ArrayList<>(tree);
            b.abCost = new int[tree.size()];
            int sum = 0;
            for (int i = 0; i < tree.size(); i++) {
                sum += Data.trees.get(cls).nodes.get(tree.get(i)).cost;
                b.abCost[i] = sum;
            }
        }
        b.desc = "Your own build from the build editor, gear from level " + level + ".";
        b.descDe = "Dein eigener Build aus dem Build-Editor, Ausrüstung ab Level " + level + ".";
        b.how = "Gear and ability tree as you put them together in the editor.";
        b.howDe = "Ausrüstung und Ability-Baum so, wie du sie im Editor zusammengestellt hast.";
        b.source = null;
        return b;
    }
}
