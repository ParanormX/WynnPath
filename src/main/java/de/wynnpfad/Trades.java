package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.trademarket.type.TradeMarketState;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handels-Verlauf: was laut Chat fertig verkauft oder gekauft wurde und noch im Handelsmarkt zum Abholen liegt.
 * Liest nur Meldungen, die der Server dem Spieler ohnehin schickt (wissen/handelsmarkt-meldungen.md); fragt nichts ab
 * und klickt nichts. Copyright (c) 2026 WynnPath.
 */
public final class Trades {
    /** Ein fertiger Handel; open = seitdem war das Fenster „meine Angebote“ nicht offen. */
    public static final class Deal {
        public String item;
        public boolean sold;
        public long time;
        public boolean open;
    }

    private static final Pattern DONE = Pattern.compile("Finished (selling|buying) (.{1,60}?)\\.(?:\\s|$)");
    private static final Pattern AWAY = Pattern.compile("(\\d+) items? (?:was|were) sold on the Trade Market");
    private static final int KEEP = 200;
    /** Dieselbe Meldung kommt über zwei Wege und oft in zwei Teilen an. */
    private static final long SAME = 2_000;

    private Trades() {}

    /** Ganze Chat-Nachricht ohne Farbcodes. */
    public static boolean feed(String text, long now) {
        if (text.contains(" shouts: ")) return false;
        List<Deal> deals = Store.state.deals;
        Matcher away = AWAY.matcher(text);
        if (away.find() && text.contains("Welcome to Wynncraft")) {
            int count = Integer.parseInt(away.group(1).length() > 4 ? "9999" : away.group(1));
            if (Store.state.soldAway == count && now - Store.state.soldAwayAt < SAME) return false;
            Store.state.soldAway = count;
            Store.state.soldAwayAt = now;
            Store.changed();
            return true;
        }
        Matcher m = DONE.matcher(text);
        // Vor der Meldung stehen nur Zeichen des Servers; steht dort ein Name, hat es ein Spieler geschrieben
        if (!m.find() || !text.substring(0, m.start()).isBlank()) return false;
        String item = m.group(2).trim();
        boolean sold = m.group(1).equals("selling");
        for (Deal d : deals) {
            if (d.sold == sold && d.item.equals(item) && Math.abs(now - d.time) < SAME) return false;
        }
        Deal deal = new Deal();
        deal.item = item;
        deal.sold = sold;
        deal.time = now;
        deal.open = true;
        deals.add(deal);
        while (deals.size() > KEEP) deals.remove(0);
        Store.changed();
        return true;
    }

    /** Das Fenster mit den eigenen Angeboten ist offen: ab jetzt weiß der Spieler Bescheid. */
    static void check() {
        if (Models.TradeMarket.getTradeMarketState() == TradeMarketState.VIEWING_TRADES) visited();
    }

    public static void visited() {
        boolean change = Store.state.soldAway != 0;
        Store.state.soldAway = 0;
        for (Deal d : Store.state.deals) {
            change |= d.open;
            d.open = false;
        }
        if (change) Store.changed();
    }

    /** Offene Verkäufe oder Käufe. */
    public static int open(boolean sold) {
        int n = 0;
        for (Deal d : Store.state.deals) if (d.open && d.sold == sold) n++;
        return n;
    }

    /** Neueste zuerst. */
    public static List<Deal> latest() {
        List<Deal> out = new ArrayList<>(Store.state.deals);
        java.util.Collections.reverse(out);
        return out;
    }
}
