package de.wynnpfad;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Akten: Spieler und Gilden aus der offiziellen Wynncraft-API (v3), nur auf Klick, mit 2 Minuten Zwischenspeicher
 * (so lange speichert auch die API). Gesendet wird nur der gesuchte Name. Siehe wissen/api-wynncraft.md.
 * Copyright (c) 2026 WynnPath.
 */
public final class Lookup {
    private static final String BASE = "https://api.wynncraft.com/v3/";
    private static final long KEEP = 2 * 60_000L;

    /** CHARACTER: query "spieler/charakter-uuid"; BOARD: query = Name der Bestenliste. */
    public enum Kind { PLAYER, CHARACTERS, CHARACTER, GUILD, GUILD_PREFIX, BOARD, BOARD_TYPES, ABILITIES }

    /** Ergebnis: data bei Erfolg, sonst error (lesbarer Text); loading, solange die Anfrage läuft. */
    public record Result(JsonObject data, String error, boolean loading, long time) {}

    private static final Map<String, Result> CACHE = new ConcurrentHashMap<>();
    private static HttpClient client;

    private Lookup() {}

    public static Result get(Kind kind, String query) {
        String q = query.trim();
        if (q.isEmpty()) return null;
        String key = kind + "|" + q.toLowerCase();
        Result hit = CACHE.get(key);
        if (hit != null && (hit.loading || System.currentTimeMillis() - hit.time < KEEP)) return hit;
        CACHE.put(key, new Result(null, null, true, System.currentTimeMillis()));
        fetch(kind, q, key);
        return CACHE.get(key);
    }

    /** Bereits geladenes Ergebnis, ohne eine neue Anfrage zu starten. */
    public static Result peek(Kind kind, String query) {
        return CACHE.get(kind + "|" + query.trim().toLowerCase());
    }

    private static void fetch(Kind kind, String q, String key) {
        String name = URLEncoder.encode(q, StandardCharsets.UTF_8).replace("+", "%20");
        String path = switch (kind) {
            case PLAYER -> "player/" + name;
            case CHARACTERS -> "player/" + name + "/characters";
            case GUILD -> "guild/" + name;
            case GUILD_PREFIX -> "guild/prefix/" + name;
            case CHARACTER -> {
                int cut = q.lastIndexOf('/');
                yield "player/" + enc(q.substring(0, Math.max(0, cut))) + "/characters/" + enc(q.substring(cut + 1));
            }
            case ABILITIES -> {
                int cut = q.lastIndexOf('/');
                yield "player/" + enc(q.substring(0, Math.max(0, cut))) + "/characters/" + enc(q.substring(cut + 1))
                        + "/abilities";
            }
            case BOARD_TYPES -> "leaderboards/types";
            case BOARD -> "leaderboards/" + name + "?resultLimit=50";
        };
        if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(BASE + path)).timeout(Duration.ofSeconds(12))
                .header("Accept", "application/json").header("User-Agent", "WynnPath").GET().build();
        client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, failure) -> {
            long now = System.currentTimeMillis();
            if (failure != null) {
                LoggerFactory.getLogger("wynnpath").info("WynnPath: Akte nicht geladen: {}", failure.toString());
                CACHE.put(key, new Result(null, Lang.t("No connection to the Wynncraft API.",
                        "Keine Verbindung zur Wynncraft-API."), false, now));
                return;
            }
            CACHE.put(key, parse(response.statusCode(), response.body(), now));
        });
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static Result parse(int status, String body, long now) {
        JsonObject json = null;
        try {
            JsonElement element = JsonParser.parseString(body);
            if (element.isJsonObject()) json = element.getAsJsonObject();
            if (element.isJsonArray()) {
                // Reine Listen (Namen der Bestenlisten) unter einem festen Namen ablegen
                json = new JsonObject();
                json.add("list", element);
            }
        } catch (RuntimeException ignored) {
            // kein JSON: Fehlertext unten
        }
        if (status == 200 && json != null) return new Result(json, null, false, now);
        String error = switch (status) {
            case 300 -> Lang.t("Several matches. Use the exact name or the UUID.",
                    "Mehrere Treffer. Genauen Namen oder die UUID eingeben.");
            case 400 -> Lang.t("Unknown entry.", "Unbekannter Eintrag.");
            case 403 -> Lang.t("This player keeps these stats private.", "Dieser Spieler hält diese Werte privat.");
            case 404 -> Lang.t("Not found.", "Nicht gefunden.");
            case 429 -> Lang.t("Too many requests. Try again in a minute.",
                    "Zu viele Anfragen. In einer Minute noch mal.");
            default -> Lang.t("The Wynncraft API answered with an error: ", "Die Wynncraft-API meldet einen Fehler: ")
                    + status;
        };
        return new Result(null, error, false, now);
    }

    /** Freigeschaltete Fähigkeiten aus der Antwort zu ABILITIES. */
    public static java.util.List<String> abilities(JsonObject data, String cls) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (data == null || !data.has("list")) return out;
        Map<String, String> names = EditorData.get().trees.get(cls).ids;
        for (JsonElement e : data.getAsJsonArray("list")) {
            if (!e.isJsonObject() || !"ability".equals(str(e.getAsJsonObject(), "type"))) continue;
            String name = names.get(str(obj(e.getAsJsonObject(), "meta"), "id"));
            if (name != null && !out.contains(name)) out.add(name);
        }
        return Sheet.valid(cls, out);
    }

    /** Unsere Klassenkennung zur API-Angabe (auch für die gekauften Aussehen), sonst null. */
    public static String cls(String type) {
        if (type == null) return null;
        return switch (type.toUpperCase(java.util.Locale.ROOT)) {
            case "ARCHER", "HUNTER" -> "archer";
            case "WARRIOR", "KNIGHT" -> "warrior";
            case "MAGE", "DARKWIZARD" -> "mage";
            case "ASSASSIN", "NINJA" -> "assassin";
            case "SHAMAN", "SKYSEER" -> "shaman";
            default -> null;
        };
    }

    // ------------------------------------------------------------- Lesehilfen (fehlende Felder = versteckt)

    public static JsonObject obj(JsonObject o, String key) {
        if (o == null || !o.has(key) || !o.get(key).isJsonObject()) return null;
        return o.getAsJsonObject(key);
    }

    public static String str(JsonObject o, String key) {
        if (o == null || !o.has(key) || o.get(key).isJsonNull()) return null;
        JsonElement e = o.get(key);
        return e.isJsonPrimitive() ? e.getAsString() : null;
    }

    public static long num(JsonObject o, String key) {
        if (o == null || !o.has(key) || !o.get(key).isJsonPrimitive()) return -1;
        try {
            return (long) o.get(key).getAsDouble();
        } catch (RuntimeException e) {
            return -1;
        }
    }

    public static boolean bool(JsonObject o, String key) {
        return o != null && o.has(key) && o.get(key).isJsonPrimitive() && o.get(key).getAsBoolean();
    }

    /** Neueste Gilden-Saison laut Bestenlisten-Namen („guildSeason34“), 0 = keine gefunden. */
    public static int newestSeason(JsonObject types) {
        int newest = 0;
        if (types == null || !types.has("list") || !types.get("list").isJsonArray()) return 0;
        for (JsonElement e : types.getAsJsonArray("list")) {
            if (!e.isJsonPrimitive() || !e.getAsString().matches("guildSeason\\d{1,4}")) continue;
            newest = Math.max(newest, Integer.parseInt(e.getAsString().substring("guildSeason".length())));
        }
        return newest;
    }

    /** Name → Anzahl aus {"list": {…}}, größte zuerst; corrupted trennt die verdorbenen Dungeons ab (null = alle). */
    public static java.util.List<Map.Entry<String, Long>> list(JsonObject group, Boolean corrupted) {
        java.util.List<Map.Entry<String, Long>> out = new java.util.ArrayList<>();
        JsonObject list = obj(group, "list");
        if (list == null) return out;
        for (String name : list.keySet()) {
            if (corrupted != null && corrupted != name.startsWith("Corrupted ")) continue;
            out.add(Map.entry(name, num(list, name)));
        }
        out.sort(java.util.Comparator.comparingLong((Map.Entry<String, Long> e) -> -e.getValue())
                .thenComparing(Map.Entry::getKey));
        return out;
    }

    /** Zahl lesbar oder „versteckt“. */
    public static String count(long value) {
        return value < 0 ? Lang.t("hidden", "versteckt") : String.format(java.util.Locale.ROOT, "%,d", value);
    }

    /** ISO-Datum (2020-01-31T…) → 31.01.2020. */
    public static String date(String iso) {
        if (iso == null || iso.length() < 10) return Lang.t("hidden", "versteckt");
        return iso.substring(8, 10) + "." + iso.substring(5, 7) + "." + iso.substring(0, 4);
    }
}
