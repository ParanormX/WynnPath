package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Build aus kopiertem Text übernehmen: eine Liste von Item-Namen, eine Zeile je Item (so wie Build-Rechner
 * im Netz sie zum Teilen kopieren, gern mit „> “ davor und Pulvern in eckigen Klammern dahinter).
 * Gelesen werden nur Namen, die WynnPath aus der offiziellen API kennt; nichts geht ins Netz.
 * Den Weg bis zum Level der Items liefert der ähnlichste WynnPath-Build derselben Klasse.
 */
public final class BuildImport {
    /** Klasse je Waffentyp (offizielle Item-Typen). */
    private static final Map<String, String> CLASS_OF = Map.of("bow", "archer", "spear", "warrior", "wand", "mage",
            "dagger", "assassin", "relik", "shaman");

    private BuildImport() {}

    /** Klasse zu einem Waffentyp oder null. */
    static String classOf(String weapon) {
        return CLASS_OF.get(weapon);
    }

    /** Ergebnis des Lesens: gefundene Items in Build-Reihenfolge oder ein Hinweis, was fehlt. */
    public record Parsed(String[] gear, String cls, int level, List<String> unknown, String problem) {}

    public static Parsed parse(String text) {
        if (text == null || text.isBlank()) {
            return problem(Lang.t("The clipboard is empty.", "Die Zwischenablage ist leer."));
        }
        String[] gear = new String[Optimizer.SLOTS.length];
        List<String> unknown = new ArrayList<>();
        boolean onlyLink = true;
        for (String raw : text.split("\\r?\\n|,|;")) {
            String line = clean(raw);
            if (line.isEmpty()) continue;
            if (line.startsWith("http") || line.startsWith("(") || line.endsWith(":")) continue;
            onlyLink = false;
            Data.Item item = find(line);
            if (item == null) {
                unknown.add(line);
                continue;
            }
            place(gear, item);
        }
        String weapon = gear[0];
        if (weapon == null) {
            if (onlyLink) {
                return problem(Lang.t("Only a link was copied. Copy the item list instead (on the build page: "
                        + "copy for sharing), then click again.", "Nur ein Link kopiert. Bitte die Item-Liste "
                        + "kopieren (auf der Build-Seite: zum Teilen kopieren) und noch einmal klicken."));
            }
            return problem(Lang.t("No weapon found, so the class is unclear.",
                    "Keine Waffe gefunden, daher ist die Klasse unklar."));
        }
        String cls = CLASS_OF.get(Data.items.get(weapon).slot);
        int level = 1;
        for (String name : gear) {
            if (name != null) level = Math.max(level, Data.items.get(name).level);
        }
        return new Parsed(gear, cls, level, unknown, null);
    }

    /** Neuer eigener Build aus dem Gelesenen; Weg bis dahin vom ähnlichsten WynnPath-Build. */
    public static Data.Build create(Parsed p) {
        Data.Build base = closest(p);
        Data.Build b = new Data.Build();
        b.id = "mine-" + System.currentTimeMillis();
        b.cls = p.cls;
        b.tag = "mine";
        b.icon = base != null ? base.icon : "writable_book";
        String weapon = p.gear[0];
        b.name = "Imported: " + weapon;
        b.nameDe = "Eigener: " + weapon;
        String path = base == null ? "" : base.name;
        b.desc = "Your own build from a copied item list, gear from level " + p.level + "."
                + (base == null ? "" : " Up to then the path of " + path + ".");
        b.descDe = "Dein eigener Build aus einer kopierten Item-Liste, Ausrüstung ab Level " + p.level + "."
                + (base == null ? "" : " Bis dahin der Weg von " + path + ".");
        b.how = "Imported item list. Skill points are worked out by WynnPath; the ability path"
                + (base == null ? " is not part of the list." : " comes from " + path + ".");
        b.howDe = "Eingefügte Item-Liste. Skillpunkte rechnet WynnPath selbst; der Ability-Pfad"
                + (base == null ? " steht nicht in der Liste." : " stammt von " + path + ".");
        b.source = "import";
        if (base != null) {
            b.arch = base.arch;
            b.el = base.el;
            b.prio = base.prio;
            b.ab = base.ab;
            b.abCost = base.abCost;
            b.w = base.w;
        } else {
            b.arch = "";
            b.el = List.of();
            b.prio = new double[5];
            b.ab = List.of();
            b.abCost = new int[0];
        }
        int bands = Data.bands.length;
        b.gear = new String[bands][2][];
        int from = Planner.bandIndex(p.level);
        for (int i = 0; i < bands; i++) {
            for (int v = 0; v < 2; v++) {
                if (i >= from) {
                    String[] own = p.gear.clone();
                    String[] fill = base != null ? base.gear[i][v] : null;
                    for (int s = 0; s < own.length; s++) {
                        if (own[s] == null && fill != null) own[s] = fill[s];
                    }
                    b.gear[i][v] = own;
                } else {
                    b.gear[i][v] = base != null ? base.gear[i][v].clone() : new String[Optimizer.SLOTS.length];
                }
            }
        }
        b.role = Data.Role.of(b.w);
        return b;
    }

    /** Text aus der Zwischenablage lesen, Build anlegen, merken. Gibt den neuen Build zurück oder null. */
    public static Data.Build fromClipboard() {
        String text = McUtils.mc().keyboardHandler.getClipboard();
        Parsed p = parse(text);
        if (p.problem != null) {
            Game.say(p.problem);
            return null;
        }
        Data.Build b = create(p);
        Store.state.imported.add(b);
        Store.changed();
        Store.save();
        Data.addBuild(b);
        int found = (int) Arrays.stream(p.gear).filter(s -> s != null).count();
        Game.say(Lang.t("Build imported: " + found + " items", "Build übernommen: " + found + " Items")
                + (p.unknown.isEmpty() ? "" : Lang.t(", unknown: ", ", unbekannt: ") + String.join(", ", p.unknown)));
        return b;
    }

    public static void remove(Data.Build b) {
        Store.state.imported.removeIf(x -> x.id.equals(b.id));
        Store.changed();
        Store.save();
        Data.removeBuild(b);
    }

    private static Parsed problem(String text) {
        return new Parsed(null, null, 0, List.of(), text);
    }

    /** „> Warp [a7a7a7]“ → „Warp“. */
    static String clean(String raw) {
        String s = raw.strip();
        while (s.startsWith(">") || s.startsWith("-") || s.startsWith("*")) s = s.substring(1).strip();
        int bracket = s.indexOf('[');
        if (bracket > 0) s = s.substring(0, bracket).strip();
        return s;
    }

    static Data.Item find(String name) {
        Data.Item exact = Data.items.get(name);
        if (exact != null) return exact;
        String lower = name.toLowerCase(Locale.ROOT);
        for (Data.Item item : Data.items.values()) {
            if (item.name.toLowerCase(Locale.ROOT).equals(lower)) return item;
        }
        return null;
    }

    private static void place(String[] gear, Data.Item item) {
        String slot = CLASS_OF.containsKey(item.slot) ? "weapon" : item.slot;
        for (int i = 0; i < Optimizer.SLOTS.length; i++) {
            if (Optimizer.SLOTS[i].equals(slot) && gear[i] == null) {
                gear[i] = item.name;
                return;
            }
        }
    }

    /** WynnPath-Build derselben Klasse, der in den hohen Stufen die meisten gleichen Items trägt. */
    private static Data.Build closest(Parsed p) {
        Data.Build best = null;
        int bestScore = -1;
        int band = Planner.bandIndex(p.level);
        List<String> mine = Arrays.stream(p.gear).filter(s -> s != null).toList();
        for (Data.Build b : Data.builds) {
            if (!b.cls.equals(p.cls) || "mine".equals(b.tag) || b.gear == null) continue;
            int score = 0;
            for (int i = Math.max(0, band - 1); i < b.gear.length; i++) {
                for (String[] variant : b.gear[i]) {
                    if (variant == null) continue;
                    for (String name : variant) if (mine.contains(name)) score++;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = b;
            }
        }
        return best;
    }
}
