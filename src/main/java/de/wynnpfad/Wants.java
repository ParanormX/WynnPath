package de.wynnpfad;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Einkaufsliste: was der Spieler noch braucht und wie viel davon schon in Lager und Inventar liegt.
 * Nur Rechnen und Anzeigen, kein Kaufen und kein Suchen im Handelsmarkt. Copyright (c) 2026 WynnPath.
 */
public final class Wants {
    public static final class Want {
        public String name;
        public int count = 1;
    }

    private static final Pattern COUNT_FIRST = Pattern.compile("^(\\d{1,6})\\s*[x×]?\\s+(.+)$");
    private static final Pattern COUNT_LAST = Pattern.compile("^(.+?)\\s+[x×]\\s*(\\d{1,6})$");

    private Wants() {}

    /** "12 Aeolipile", "12x Aeolipile", "Aeolipile x12" oder nur der Name; null bei leerem Text. */
    public static Want parse(String text) {
        String s = text.trim();
        if (s.isEmpty()) return null;
        Want want = new Want();
        Matcher first = COUNT_FIRST.matcher(s);
        Matcher last = COUNT_LAST.matcher(s);
        if (first.matches()) {
            want.count = Math.max(1, Integer.parseInt(first.group(1)));
            s = first.group(2).trim();
        } else if (last.matches()) {
            want.count = Math.max(1, Integer.parseInt(last.group(2)));
            s = last.group(1).trim();
        }
        want.name = proper(s);
        return want;
    }

    /** Richtige Schreibweise, wenn das Item in den Daten steht. */
    private static String proper(String name) {
        for (String known : names()) if (known.equalsIgnoreCase(name)) return known;
        return name;
    }

    private static List<String> names;

    private static List<String> names() {
        if (names == null) {
            List<String> out = new ArrayList<>(Data.items.keySet());
            out.addAll(Data.resources.keySet());
            names = out;
        }
        return names;
    }

    /** Vorschläge zu einem angefangenen Namen (ohne Mengenangabe). */
    public static List<String> suggest(String text, int max) {
        Want w = parse(text);
        if (w == null || w.name.length() < 2) return List.of();
        String q = w.name.toLowerCase(Locale.ROOT);
        List<String> start = new ArrayList<>();
        List<String> inside = new ArrayList<>();
        for (String n : names()) {
            String l = n.toLowerCase(Locale.ROOT);
            if (l.startsWith(q)) start.add(n);
            else if (l.contains(q)) inside.add(n);
        }
        start.sort(String::compareTo);
        inside.sort(String::compareTo);
        start.addAll(inside);
        return start.subList(0, Math.min(max, start.size()));
    }

    /** Stand eines Eintrags: wie viel schon da ist und wo es liegt. */
    public record Progress(Want want, int have, List<String> places) {
        public boolean done() {
            return have >= want.count;
        }
    }

    private static List<Progress> progress = List.of();
    private static long countedAt;

    /** Alle Einträge mit gezähltem Bestand; Lager und Inventar werden höchstens einmal je Sekunde durchgezählt. */
    static List<Progress> progress() {
        long now = System.currentTimeMillis();
        List<Want> list = Store.state.wants;
        boolean same = progress.size() == list.size();
        for (int i = 0; same && i < list.size(); i++) same = progress.get(i).want() == list.get(i);
        if (same && now - countedAt < 1000) return progress;
        countedAt = now;
        List<Progress> out = new ArrayList<>();
        for (Want want : list) {
            List<String> where = new ArrayList<>();
            out.add(new Progress(want, Storage.count(want.name, where), where));
        }
        progress = out;
        return out;
    }

    /** Kurze Liste für HUD, Bank und Handelsmarkt: nur was noch fehlt, höchstens max Zeilen. */
    static List<String> hud(int max) {
        return lines(progress(), max);
    }

    public static List<String> lines(List<Progress> all, int max) {
        List<Progress> open = all.stream().filter(p -> !p.done()).toList();
        if (open.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        out.add("§6" + Lang.t("Shopping list", "Einkaufsliste"));
        for (Progress p : open.subList(0, Math.min(max, open.size()))) {
            out.add("§f" + p.want().name + " §e" + p.have() + "/" + p.want().count);
        }
        if (open.size() > max) out.add("§7+" + (open.size() - max) + Lang.t(" more", " weitere"));
        return out;
    }

    static void add(Want want) {
        if (want == null) return;
        for (Want w : Store.state.wants) {
            if (w.name.equalsIgnoreCase(want.name)) {
                w.count += want.count;
                Store.changed();
                return;
            }
        }
        Store.state.wants.add(want);
        Store.changed();
    }

    /** Fehlende Teile des gefolgten Builds für die aktuelle Level-Stufe; gibt zurück, wie viele dazukamen. */
    static int addBuild() {
        Data.Build build = Game.followed();
        if (build == null) return 0;
        String[] gear = build.gear[Planner.bandIndex(Game.level())][Game.luxury() ? 1 : 0];
        List<String> owned = Game.ownedGear();
        int added = 0;
        for (String name : Arrays.stream(gear).distinct().toList()) {
            if (name == null || name.isEmpty()) continue;
            int need = (int) Arrays.stream(gear).filter(name::equals).count();
            boolean listed = Store.state.wants.stream().anyMatch(w -> w.name.equals(name));
            if (listed || owned.contains(name) && need == 1) continue;
            Want w = new Want();
            w.name = name;
            w.count = need;
            Store.state.wants.add(w);
            added++;
        }
        if (added > 0) Store.changed();
        return added;
    }
}
