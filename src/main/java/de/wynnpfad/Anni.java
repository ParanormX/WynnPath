package de.wynnpfad;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Annihilation-Uhr. Zwei Quellen (wissen/annihilation.md):
 * 1. die Ankündigung im Chat („… at the Corruption Portal in 3h 59m!“, dann 1h 59m, 59m, 29m, 19m, 9m vorher),
 * 2. die offizielle API /v3/map/world-events („Prelude to Annihilation“, Startzeit nur im 15-Minuten-Fenster).
 * Nur Anzeige, nichts wird im Spiel ausgelöst.
 */
public final class Anni {
    static final Pattern ANNOUNCE = Pattern.compile(
            "Corruption Portal\\s+in\\s+(?:(\\d+)h)?\\s*(?:(\\d+)m)?\\s*(?:(\\d+)s)?\\s*!");
    private static final String API = "https://api.wynncraft.com/v3/map/world-events";
    private static final String EVENT = "Prelude to Annihilation";
    /** Laut Wiki dauert das Ereignis rund 20 Minuten. */
    static final long LENGTH = 20 * 60_000L;
    private static final long POLL = 5 * 60_000L;
    private static HttpClient client;
    private static long lastPoll;
    private static boolean polling;

    private Anni() {}

    /** Ganze Chat-Nachricht (Zeilen mit Leerzeichen verbunden, ohne Farbcodes). */
    public static boolean feed(String text, long now) {
        Matcher m = ANNOUNCE.matcher(text);
        if (!m.find()) return false;
        long h = m.group(1) == null ? 0 : Long.parseLong(m.group(1));
        long min = m.group(2) == null ? 0 : Long.parseLong(m.group(2));
        long s = m.group(3) == null ? 0 : Long.parseLong(m.group(3));
        set(now + ((h * 60 + min) * 60 + s) * 1000L);
        return true;
    }

    static void set(long at) {
        if (Math.abs(Store.state.anniAt - at) < 1000) return;
        Store.state.anniAt = at;
        note(Store.state.anniSeen, at);
        Store.changed();
    }

    /** Startzeit oder 0, wenn unbekannt oder längst vorbei. */
    public static long at(long now) {
        long at = Store.state.anniAt;
        return at > 0 && now < at + LENGTH ? at : 0;
    }

    /** „3h 12m“, „12m“, „jetzt“. */
    public static String left(long now) {
        long at = at(now);
        if (at == 0) return "";
        if (now >= at) return Lang.t("now", "jetzt");
        long m = (at - now + 59_999) / 60_000;
        return m >= 60 ? m / 60 + "h " + m % 60 + "m" : m + "m";
    }

    // ------------------------------------------------------------- Schätzung des nächsten Termins

    /** Abstand zweier eigener Beobachtungen (17.12.2026 18:59 bis 21.12.2026 02:25): 3 Tage 7 h 26 min. */
    public static final long RHYTHM = (79 * 60 + 26) * 60_000L;

    /** Merkt eine Startzeit; Angaben, die weniger als eine Stunde auseinanderliegen, sind derselbe Termin. */
    public static void note(List<Long> seen, long at) {
        seen.removeIf(old -> Math.abs(old - at) < 3_600_000L);
        seen.add(at);
        seen.sort(null);
        while (seen.size() > 20) seen.remove(0);
    }

    /** Mittlerer Abstand der eigenen Beobachtungen, sonst der Vorgabewert. Lücken zählen als mehrere Abstände. */
    public static long rhythm(List<Long> seen) {
        if (seen.size() < 2) return RHYTHM;
        long span = 0;
        long steps = 0;
        for (int i = 1; i < seen.size(); i++) {
            long gap = seen.get(i) - seen.get(i - 1);
            long n = Math.round(gap / (double) RHYTHM);
            if (n < 1 || n > 4 || Math.abs(gap - n * RHYTHM) > n * RHYTHM / 6) continue;
            span += gap;
            steps += n;
        }
        return steps == 0 ? RHYTHM : span / steps;
    }

    /** Geschätzter nächster Start nach now, 0 wenn die letzte Beobachtung zu lange her ist. */
    public static long guess(List<Long> seen, long now) {
        if (seen.isEmpty()) return 0;
        long last = seen.get(seen.size() - 1);
        long step = rhythm(seen);
        long n = Math.max(1, (now - last + step - 1) / step);
        return n > 3 ? 0 : last + n * step;
    }

    // ------------------------------------------------------------- Ort (offizielle API, wissen/annihilation.md)

    static final int[] CENTER = {315, 31, -1291};
    static final int RADIUS = 48;
    static final int[] MEET = {350, 29, -1291};

    static Data.Spot meeting() {
        Data.Spot spot = new Data.Spot();
        spot.kind = "mark";
        spot.name = "Annihilation";
        spot.x = MEET[0];
        spot.y = MEET[1];
        spot.z = MEET[2];
        return spot;
    }

    /** Text für Gilde oder Party, englisch. */
    static String share(long now) {
        return "Annihilation" + (at(now) == 0 ? "" : now >= at(now) ? " is running" : " in " + left(now))
                + ", meet at " + MEET[0] + " " + MEET[1] + " " + MEET[2] + " (Corruption Portal)";
    }

    // ------------------------------------------------------------- Leiste und Ton

    private static long rang;

    /** Einmal je Termin, kurz vorher. */
    static void ring() {
        int before = Store.state.anniSound;
        long now = System.currentTimeMillis();
        long at = at(now);
        if (!Store.state.anniHud || before == 0 || at == 0 || at == rang || now >= at || at - now > before * 60_000L) return;
        rang = at;
        Notice.show("Annihilation", Lang.t("starts in ", "beginnt in ") + left(now), 0xFFE0A0FF);
        Notice.sound(Math.max(1, Store.state.noticeSound));
    }

    /** Leiste oben: füllt sich über die letzten vier Stunden und blinkt in den letzten zehn Minuten. */
    static int[] bar(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int screenW, int screenH, boolean sample) {
        if (!Store.state.anniHud || !Store.state.anniBar) return null;
        long now = System.currentTimeMillis();
        long at = sample ? now + 42 * 60_000L : at(now);
        if (at == 0 || at - now > 4 * 3_600_000L) return null;
        int w = 160;
        int h = 17;
        int[] xy = Hud.place("anni", w, h, screenW, screenH, new int[]{500, 120, 2});
        boolean soon = at - now < 10 * 60_000L;
        String text = "Annihilation · " + (sample ? "42m" : left(now));
        float blink = soon ? 0.6f + 0.4f * (float) Math.cos(now / 160.0) : 1;
        int color = Ui.alpha(soon ? 0xFFFF5A5A : 0xFFC77BFF, Math.round(255 * blink));
        g.fill(xy[0], xy[1] + 10, xy[0] + w, xy[1] + h, 0xD0000000);
        double part = Math.max(0, Math.min(1, 1 - (at - now) / (4 * 3_600_000.0)));
        g.fill(xy[0] + 1, xy[1] + 11, xy[0] + 1 + (int) Math.round((w - 2) * part), xy[1] + h - 1, color);
        g.text(font, text, xy[0] + (w - font.width(text)) / 2, xy[1], color, true);
        return new int[]{xy[0], xy[1], w, h};
    }

    /** Alle 5 Minuten im Spiel die offizielle API fragen (nur wenn die Uhr an ist). */
    static void tick() {
        if (!Store.state.anniHud || !Game.playing() || polling) return;
        long now = System.currentTimeMillis();
        if (now - lastPoll < POLL) return;
        lastPoll = now;
        polling = true;
        if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(API)).timeout(Duration.ofSeconds(12))
                .header("Accept", "application/json").header("User-Agent", "WynnPath").GET().build();
        client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, failure) -> {
            polling = false;
            if (failure != null || response == null || response.statusCode() != 200) return;
            long at = fromApi(response.body());
            if (at > 0) net.minecraft.client.Minecraft.getInstance().execute(() -> set(at));
        });
    }

    /** Startzeit von „Prelude to Annihilation“ aus der API-Antwort, 0 wenn nicht im Fenster. */
    static long fromApi(String body) {
        try {
            JsonElement root = JsonParser.parseString(body);
            JsonArray list = root.isJsonArray() ? root.getAsJsonArray() : new JsonArray();
            for (JsonElement e : list) {
                if (!e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                if (!o.has("name") || !EVENT.equals(o.get("name").getAsString())) continue;
                JsonElement s = o.get("schedule");
                if (s == null || s.isJsonNull()) return 0;
                return OffsetDateTime.parse(s.getAsString()).toInstant().toEpochMilli();
            }
        } catch (RuntimeException ignored) {
            // kaputte Antwort: Chat-Quelle bleibt
        }
        return 0;
    }

    /** Die HUD-Zeile über der Bomben-Uhr, ab 4 Stunden vorher bis zum Ende; sonst null. */
    static Bombs.Row row() {
        if (!Store.state.anniHud || Store.state.anniBar) return null;
        long now = System.currentTimeMillis();
        long at = at(now);
        if (at == 0 || at - now > 4 * 3_600_000L) return null;
        return new Bombs.Row("wither_rose", "Annihilation · " + left(now), at - now < 10 * 60_000L ? Ui.RED : 0xFFE0A0FF);
    }

    /** Für den SmokeTest. */
    static void reset() {
        Store.state.anniAt = 0;
    }
}
