package de.wynnpfad;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bomben-Uhr: erkennt Bomben auf der eigenen Welt aus dem eigenen Chat und zeigt Art und Restzeit.
 * Wynncraft kündigt nur Bomben der Welt an, auf der man ist (siehe wissen/bomben.md). Kein Fremd-Server.
 * Copyright (c) 2026 WynnPath.
 */
public final class Bombs {
    /** Eine laufende Bombe: Art (z. B. "Combat XP"), Welt, Werfer, Ende in Millisekunden. */
    public record Bomb(String type, String world, String thrower, long end) {
        public long minutesLeft(long now) {
            return Math.max(0, (end - now + 59_999) / 60_000);
        }
    }

    private static final Pattern THROWN_SHORT = Pattern.compile("^(\\S+) has thrown an? (.+?) Bomb\\.?$");
    /** Dieselbe Meldung als eine Zeile (Wynntils setzt umbrochene Zeilen wieder zusammen). */
    private static final Pattern THROWN_LONG =
            Pattern.compile("(\\S+) has thrown an? (.+?) Bomb and everyone gets.*?(?:for the next (\\d+) minutes|$)");
    private static final Pattern THROWN_START = Pattern.compile("^(\\S+) has thrown an?$");
    private static final Pattern EVERYONE = Pattern.compile("^(.+?) Bomb and everyone gets$");
    private static final Pattern MINUTES = Pattern.compile("for the next (\\d+) minutes");
    private static final Pattern EXPIRED = Pattern.compile("^(\\S+) (.+?) Bomb has expired!");

    private static final List<Bomb> ACTIVE = new ArrayList<>();
    private static String pendingThrower;
    private static long pendingAt;
    private static Bomb last;
    /** Eigener Spielername, damit die abgelaufene eigene Bombe erkannt wird. */
    static String own = "";

    private Bombs() {}

    /** Laufzeit nach Wiki, falls die Meldung keine Minuten nennt. */
    static int defaultMinutes(String type) {
        String t = type.toLowerCase(Locale.ROOT);
        if (t.contains("speed") || t.contains("dungeon")) return 10;
        return 20;
    }

    /** Eine Chat-Zeile (schon ohne Farbcodes) verarbeiten. */
    public static synchronized void feed(String line, long now, String world) {
        String s = line.trim();
        if (s.isEmpty()) return;
        Matcher whole = THROWN_LONG.matcher(s);
        if (whole.find()) {
            add(whole.group(2), world, whole.group(1), now, whole.group(3) == null ? defaultMinutes(whole.group(2))
                    : Integer.parseInt(whole.group(3)));
            return;
        }
        Matcher m = THROWN_SHORT.matcher(s);
        if (m.find()) {
            add(m.group(2), world, m.group(1), now, defaultMinutes(m.group(2)));
            return;
        }
        m = THROWN_START.matcher(s);
        if (m.find()) {
            pendingThrower = m.group(1);
            pendingAt = now;
            return;
        }
        m = EVERYONE.matcher(s);
        if (m.find() && pendingThrower != null && now - pendingAt < 5000) {
            add(m.group(1), world, pendingThrower, now, defaultMinutes(m.group(1)));
            pendingThrower = null;
            return;
        }
        m = MINUTES.matcher(s);
        if (m.find() && last != null && now - (last.end() - defaultMinutes(last.type()) * 60_000L) < 5000) {
            // genaue Dauer aus der Meldung übernehmen
            ACTIVE.remove(last);
            last = new Bomb(last.type(), last.world(), last.thrower(), now + Integer.parseInt(m.group(1)) * 60_000L);
            ACTIVE.add(last);
            return;
        }
        m = EXPIRED.matcher(s);
        if (m.find()) {
            String thrower = m.group(1);
            String kind = m.group(2).toLowerCase(Locale.ROOT);
            if (thrower.equalsIgnoreCase(own)) Suggest.ended(m.group(2));
            ACTIVE.removeIf(b -> b.thrower().equalsIgnoreCase(thrower) && (kind.contains(word(b.type()))
                    || word(b.type()).contains(firstWord(kind))));
        }
    }

    private static String word(String type) {
        return firstWord(type.toLowerCase(Locale.ROOT));
    }

    private static String firstWord(String s) {
        int space = s.indexOf(' ');
        return space < 0 ? s : s.substring(0, space);
    }

    private static void add(String type, String world, String thrower, long now, int minutes) {
        String clean = type.replace("Experience", "XP").trim();
        ACTIVE.removeIf(b -> b.type().equalsIgnoreCase(clean) && b.world().equals(world));
        last = new Bomb(clean, world, thrower, now + minutes * 60_000L);
        ACTIVE.add(last);
    }

    /** Laufende Bomben, die neueste zuerst; abgelaufene fallen heraus. */
    public static synchronized List<Bomb> active(long now) {
        ACTIVE.removeIf(b -> b.end() <= now);
        List<Bomb> out = new ArrayList<>(ACTIVE);
        out.sort((a, b) -> Long.compare(b.end(), a.end()));
        return out;
    }

    static synchronized void clear() {
        ACTIVE.clear();
        pendingThrower = null;
        last = null;
    }

    /** Aktuelle Welt laut Wynntils, sonst "?". */
    static String world() {
        try {
            String w = com.wynntils.core.components.Models.WorldState.getCurrentWorldName();
            return w == null || w.isBlank() ? "?" : w;
        } catch (RuntimeException e) {
            return "?";
        }
    }

    /** Eine Zeile der Uhr: Symbol, Text, Farbe. */
    record Row(String icon, String text, int color) {}

    private static List<Row> rows() {
        List<Row> out = new ArrayList<>();
        Row anni = Anni.row();
        if (anni != null) out.add(anni);
        if (!Store.state.bombHud) return out;
        long now = System.currentTimeMillis();
        List<Bomb> list = active(now);
        if (list.isEmpty()) return out;
        String here = world();
        for (Bomb b : list) {
            if (Plates.listed(b.type(), b.world())) continue;
            boolean mine = b.world().equals(here);
            out.add(new Row("tnt", b.type() + " · " + b.minutesLeft(now) + " min" + (mine ? "" : " (" + b.world() + ")"),
                    mine ? Ui.BAR : 0xFFB0B0B0));
        }
        return out;
    }

    /** Bomben- und Annihilation-Uhr, nur solange etwas läuft. */
    static void hud(GuiGraphicsExtractor g, Font font, int screenW, int screenH) {
        if (Game.playing() && !(com.wynntils.utils.mc.McUtils.screen() instanceof HudScreen)) {
            draw(g, font, screenW, screenH, false);
            Anni.bar(g, font, screenW, screenH, false);
        }
    }

    /** Zeichnet die Uhr (oder ein Beispiel) an ihrem Platz; gibt {x, y, Breite, Höhe} zurück. */
    static int[] draw(GuiGraphicsExtractor g, Font font, int screenW, int screenH, boolean sample) {
        List<Row> rows = sample ? List.of(new Row("tnt", "Combat XP · 12 min", Ui.BAR)) : rows();
        if (rows.isEmpty()) return null;
        int w = 0;
        for (Row r : rows) w = Math.max(w, font.width(r.text()) + 18);
        int h = rows.size() * 13;
        int[] at = Hud.place("bombs", w, h, screenW, screenH, new int[]{1000, 333, 1});
        boolean right = at[0] + w / 2 > screenW / 2;
        int y = at[1] + 2;
        for (Row r : rows) {
            int rw = font.width(r.text()) + 18;
            int x = right ? at[0] + w - rw : at[0];
            g.fill(x, y - 2, x + rw, y + 10, 0x90000000);
            Ui.bigItem(g, Ui.icon(r.icon()), x + 2, y - 1, 0.625f);
            g.text(font, r.text(), x + 15, y, r.color(), true);
            y += 13;
        }
        return new int[]{at[0], at[1], w, h};
    }
}
