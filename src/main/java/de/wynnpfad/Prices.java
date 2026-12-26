package de.wynnpfad;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wynntils.core.components.Models;
import com.wynntils.utils.mc.LoreUtils;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Preise aus zwei Quellen: die WynnVentory-Datenbank (mit dem Schlüssel des Spielers, nur Lesen, nur für das
 * Item, auf das er gerade zeigt) und Angebote, die er selbst im Handelsmarkt angesehen hat.
 */
public final class Prices {
    private static final String BASE = "https://www.wynnventory.com/api/v2/market/items/";
    private static final long KEEP = 30 * 60_000L;
    private static final Logger LOG = LoggerFactory.getLogger("wynnpath");
    private static final int SOLD_ITEM_SLOT = 22;

    /** value: günstigstes Angebot; typical: Median oder Schnitt (0 = unbekannt). value < 0: Item unbekannt. */
    record Entry(long value, long typical, boolean average, long fetched) {}

    public enum Status { DATABASE, SEEN, UNKNOWN, LOADING }

    /** average: typical ist ein Schnitt, kein Median. odd: das billigste Angebot ist offensichtlich falsch. */
    public record Quote(Status status, long value, long typical, long time, boolean average, boolean odd) {}

    /** So lange gilt ein selbst im Markt gesehener Preis mehr als die Datenbank. */
    private static final long FRESH = 24 * 3600_000L;

    private static final Map<String, Entry> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> RUNNING = ConcurrentHashMap.newKeySet();
    private static volatile boolean keyRejected;
    private static volatile long pausedUntil;
    private static HttpClient client;

    private Prices() {}

    public static boolean hasKey() {
        return Store.state.apiKey != null && !Store.state.apiKey.isBlank();
    }

    public static boolean keyRejected() {
        return keyRejected;
    }

    /** Nach einem neuen Schlüssel alles neu versuchen. */
    public static void reset() {
        CACHE.clear();
        keyRejected = false;
        pausedUntil = 0;
    }

    public static Quote get(Items.Info item) {
        Store.Price seen = Store.state.prices.get(item.key());
        if (seen != null && System.currentTimeMillis() - seen.time < FRESH) return seenQuote(seen);
        if (hasKey() && !keyRejected) {
            Entry entry = CACHE.get(item.key());
            if (entry == null || System.currentTimeMillis() - entry.fetched > KEEP) {
                fetch(item);
                if (entry == null && seen == null) return new Quote(Status.LOADING, 0, 0, 0, false, false);
            }
            if (entry != null && entry.value >= 0) {
                return new Quote(Status.DATABASE, entry.value, entry.typical, entry.fetched, entry.average,
                        Planner.oddOffer(item.name(), entry.value, entry.typical));
            }
        }
        if (seen != null) return seenQuote(seen);
        return new Quote(Status.UNKNOWN, 0, 0, 0, false, false);
    }

    private static Quote seenQuote(Store.Price seen) {
        return new Quote(Status.SEEN, seen.lowest, seen.last, seen.time, false, false);
    }

    private static void fetch(Items.Info item) {
        if (System.currentTimeMillis() < pausedUntil || RUNNING.size() >= 3 || !RUNNING.add(item.key())) return;
        String name = URLEncoder.encode(item.name(), StandardCharsets.UTF_8).replace("+", "%20");
        String query = "?shiny=false" + (item.tier() > 0 ? "&tier=" + item.tier() : "");
        request(item.key(), BASE + name + "/price" + query, BASE + name + "/history/latest" + query);
    }

    private static void request(String key, String url, String fallback) {
        try {
            if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Api-Key " + Store.state.apiKey.trim())
                    .header("User-Agent", "WynnPath")
                    .GET().build();
            client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, error) -> {
                long now = System.currentTimeMillis();
                // Fürs Nachvollziehen im Log: Abfrage und Antwort, nie der Schlüssel
                String asked = url.substring(BASE.length());
                if (error != null) {
                    LOG.info("WynnPath: Preis {} -> Fehler {}", asked, error.toString());
                } else {
                    Entry read = parse(response.statusCode(), response.body(), now);
                    LOG.info("WynnPath: Preis {} -> {}, ab {}, Median {}", asked, response.statusCode(), read.value(), read.typical());
                }
                if (error == null && response.statusCode() == 404 && fallback != null) {
                    request(key, fallback, null);
                    return;
                }
                if (error != null) {
                    CACHE.put(key, new Entry(-1, 0, false, now - KEEP + 60_000));
                } else if (response.statusCode() == 401 || response.statusCode() == 403) {
                    keyRejected = true;
                } else if (response.statusCode() == 429) {
                    pausedUntil = now + 60_000;
                } else {
                    CACHE.put(key, parse(response.statusCode(), response.body(), now));
                }
                RUNNING.remove(key);
            });
        } catch (RuntimeException e) {
            // z. B. ein Schlüssel mit Zeichen, die in keinen Header passen
            keyRejected = true;
            RUNNING.remove(key);
        }
    }

    static Entry parse(int status, String body, long now) {
        if (status == 200) {
            try {
                JsonObject data = JsonParser.parseString(body).getAsJsonObject().getAsJsonObject("data");
                // Die Datenbank zählt Angebote, keine Verkäufe: Durchschnitte liegen wegen Wunschpreisen
                // weit über dem Markt. Deshalb zählt das günstigste Angebot, daneben der Median.
                long lowest = first(data, "lowest_price", "unidentified_lowest_price");
                // Median des Tages, sonst der geglättete (Feldnamen: wissen/wynnventory.md)
                long typical = first(data, "p50_price", "average_p50_ema_price", "unidentified_p50_price",
                        "unidentified_average_p50_ema_price");
                boolean average = typical == 0;
                if (average) typical = first(data, "average_mid_80_percent_price", "average_price");
                if (lowest > 0 || typical > 0) {
                    return new Entry(lowest > 0 ? lowest : typical, typical, average, now);
                }
            } catch (RuntimeException ignored) {
                return new Entry(-1, 0, false, now - KEEP + 60_000);
            }
        }
        return new Entry(-1, 0, false, now);
    }

    /** Für den Test: günstigstes Angebot, üblicher Preis und ob der nur ein Durchschnitt ist (1/0). */
    public static long[] read(String body) {
        Entry e = parse(200, body, 0);
        return new long[]{e.value, e.typical, e.average ? 1 : 0};
    }

    private static long first(JsonObject data, String... keys) {
        for (String key : keys) {
            if (data.has(key) && !data.get(key).isJsonNull()) {
                long value = Math.round(data.get(key).getAsDouble());
                if (value > 0) return value;
            }
        }
        return 0;
    }

    private static String lastSeen;

    private static final Pattern COLOR = Pattern.compile("§#[0-9a-fA-F]{8}|§.");
    private static final Pattern RECOMMENDED = Pattern.compile("Recommended Price:\\D{0,6}([\\d,]+)");
    private static final Pattern CHEAPEST = Pattern.compile("Cheapest Sell Offer:\\D{0,6}([\\d,]+)");
    private static final Pattern HIGHEST = Pattern.compile("Highest Buy Offer:\\D{0,6}([\\d,]+)");

    /**
     * Liest den Preis-Check, den ein Handelsmarkt-Fenster dem Spieler gerade anzeigt (Verkaufen und
     * Order-Ersteller). Es wird nichts angeklickt und nichts gelesen, was nicht schon offen ist.
     */
    public static void readMarketScreen() {
        if (!Models.TradeMarket.inTradeMarket() || !(McUtils.screen() instanceof ContainerScreen screen)) {
            lastSeen = null;
            return;
        }
        // Die letzten 36 Plätze sind das eigene Inventar
        int chest = screen.getMenu().slots.size() - 36;
        for (int i = 0; i < chest; i++) {
            ItemStack check = screen.getMenu().getSlot(i).getItem();
            if (check.isEmpty()) continue;
            String text = COLOR.matcher(LoreUtils.getStringLore(check).getString()).replaceAll("");
            long recommended = number(RECOMMENDED, text);
            long ask = number(CHEAPEST, text);
            long bid = number(HIGHEST, text);
            if (recommended + ask + bid == 0) continue;
            Items.Info item = traded(screen, chest, i);
            if (item == null) return;
            String seen = item.key() + "|" + recommended + "|" + ask + "|" + bid;
            if (!seen.equals(lastSeen)) {
                lastSeen = seen;
                Store.seeMarket(item.key(), ask, bid, recommended);
                LOG.info("WynnPath: Preis-Check gelesen für {}", item.key());
            }
            return;
        }
    }

    /** Das Item, um das es im Fenster geht: Platz 22, sonst das erste echte Item im Fenster. */
    private static Items.Info traded(ContainerScreen screen, int chest, int checkSlot) {
        if (chest > SOLD_ITEM_SLOT && checkSlot != SOLD_ITEM_SLOT) {
            Items.Info item = Items.of(screen.getMenu().getSlot(SOLD_ITEM_SLOT).getItem()).orElse(null);
            if (item != null) return item;
        }
        for (int i = 0; i < chest; i++) {
            if (i == checkSlot) continue;
            Items.Info item = Items.of(screen.getMenu().getSlot(i).getItem()).orElse(null);
            if (item != null && item.kind() != Items.Kind.OTHER) return item;
        }
        return null;
    }

    private static long number(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        if (!m.find()) return 0;
        try {
            return Long.parseLong(m.group(1).replace(",", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Eine Zeile für Tooltip und Karte. */
    public static String line(Items.Info item) {
        if (item.kind() == Items.Kind.TOME) {
            Data.Tome tome = Data.tomes.get(item.name());
            if (tome != null && tome.untradable) return Lang.t("Not tradable", "Nicht handelbar");
        }
        if (item.kind() == Items.Kind.CRAFTED) {
            return Lang.t("Price: not known (crafted)", "Preis: nicht bekannt (gecraftet)");
        }
        Quote quote = get(item);
        return switch (quote.status()) {
            case DATABASE, SEEN -> quote.odd()
                    ? Lang.t("Price: avg ", "Preis: Schnitt ") + Ui.shortEmeralds(quote.typical())
                    : Lang.t("Price: from ", "Preis: ab ") + Ui.emeralds(quote.value());
            case LOADING -> Lang.t("Price: loading...", "Preis: lädt...");
            case UNKNOWN -> hasKey() ? Lang.t("Price: not known", "Preis: nicht bekannt")
                    : Lang.t("Price: not known (no price key yet)", "Preis: nicht bekannt (noch kein Preis-Schlüssel)");
        };
    }
}
