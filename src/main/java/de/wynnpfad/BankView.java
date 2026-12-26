package de.wynnpfad;

import com.mojang.blaze3d.platform.InputConstants;
import com.wynntils.core.components.Models;
import com.wynntils.models.containers.containers.personal.PersonalStorageContainer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bank-Übersicht: zeigt neben dem offenen Lager alle gemerkten Seiten mit ihren Items, dazu Suche und eigene
 * Seitennamen. Das echte Lagerfenster bleibt unangetastet in der Mitte; nur dort nimmt und legt der Spieler Items.
 * Klicks auf die Übersicht schicken nichts an den Server und blättern nicht um. Copyright (c) 2026 WynnPath.
 */
public final class BankView {
    private static final int HEAD = 13;
    private static final int[] SIZES = {9, 12, 16};

    private static final Ui.Frame FRAME = new Ui.Frame();
    /** Flächen der Übersicht {x, y, w, h}: Klicks und Mausrad dort gehören uns. */
    private static final List<int[]> AREAS = new ArrayList<>();

    private static String query = "";
    /** 0 = kein Eingabefeld aktiv, 1 = Suche, 2 = Seite umbenennen. */
    private static int focus;
    private static String renameKey;
    private static String renameText = "";
    private static int scroll;
    private static float shownAt;
    private static String flashKey;
    private static long flashAt;
    private static long tileHoverAt;
    private static boolean swallowed;
    /** Sind die Anzeige-Schalter unter der Suche aufgeklappt? */
    private static boolean options;

    private static final Map<String, boolean[]> HITS = new HashMap<>();
    private static String hitsFor = "";

    private BankView() {}

    /** Ist gerade ein Lager offen und die Übersicht an? */
    static boolean active() {
        return Store.state.bankView && Storage.open() != null;
    }

    /** Zeigt die Maus auf ein gemerktes Item? Dann bleibt die Info-Karte weg, sie läge genau darüber. */
    static boolean hoveringTile() {
        return System.currentTimeMillis() - tileHoverAt < 250;
    }

    // ------------------------------------------------------------- Zeichnen

    static void draw(GuiGraphicsExtractor g, Font font, Screen screen, int left, int top) {
        AREAS.clear();
        FRAME.start(g.mouseX(), g.mouseY());
        PersonalStorageContainer storage = Storage.open();
        if (storage == null) {
            focus = 0;
            return;
        }
        String label = Lang.t("Bank overview", "Bank-Übersicht");
        int bw = font.width(label) + 14;
        if (!Store.state.bankView) {
            int bx = screen.width - bw - 6;
            Ui.button(g, font, FRAME, label, bx, 6, false, BankView::toggle);
            AREAS.add(new int[]{bx - 1, 5, bw + 2, 18});
            return;
        }
        int x = screen.width - left + 6;
        int w = screen.width - x - 6;
        if (w < 84) return;
        int y = 6;
        int h = screen.height - 12;
        if (Store.state.bankRows > 0) {
            var b = storage.getBounds();
            int tile = (b.endRow() - b.startRow() + 1) * cell(w - 8, b.endCol() - b.startCol() + 1) + 6 + HEAD;
            h = Math.min(h, 34 + (options && w >= 110 ? 45 : 0) + Store.state.bankRows * (tile + 4));
        }
        AREAS.add(new int[]{x - 2, y - 2, w + 4, h + 4});
        Ui.panel(g, x, y, w, h);

        List<String> keys = keys(storage);
        // Kopf: Suche, Größe, Schließen
        int close = 15;
        int sizeW = 21;
        boolean roomy = w >= 110;
        int field = w - 22 - close - sizeW - (roomy ? 23 : 0);
        drawField(g, font, x + 6, y + 6, field, focus == 1, query, Lang.t("Search all pages", "Alle Seiten durchsuchen"),
                () -> focus = 1);
        Ui.button(g, font, FRAME, "±", x + 6 + field + 4, y + 6, false, BankView::nextSize);
        if (FRAME.hover(x + 6 + field + 4, y + 6, sizeW, 15)) {
            FRAME.tooltip(font, List.of(Lang.t("Change item size", "Item-Größe ändern")));
        }
        Ui.button(g, font, FRAME, "×", x + w - 6 - close - 4, y + 6, false, BankView::toggle);
        if (FRAME.hover(x + w - 6 - close - 4, y + 6, 19, 15)) {
            FRAME.tooltip(font, List.of(Lang.t("Hide the overview", "Übersicht ausblenden")));
        }

        int gear = x + 6 + field + 4 + sizeW + 3;
        if (roomy) Ui.button(g, font, FRAME, "≡", gear, y + 6, options, () -> options = !options);
        if (roomy && FRAME.hover(gear, y + 6, 19, 15)) {
            FRAME.tooltip(font, List.of(Lang.t("What the overview shows", "Was die Übersicht zeigt")));
        }
        int py = y + 26;
        if (options && roomy) {
            py = option(g, font, x + 6, py, w - 12, Lang.t("Hide empty pages", "Leere Seiten ausblenden"),
                    Store.state.bankHideEmpty, () -> Store.state.bankHideEmpty = !Store.state.bankHideEmpty);
            py = option(g, font, x + 6, py, w - 12, Lang.t("Hide pages never opened", "Nie geöffnete ausblenden"),
                    Store.state.bankHideUnseen, () -> Store.state.bankHideUnseen = !Store.state.bankHideUnseen);
            py = option(g, font, x + 6, py, w - 12, Lang.t("Search without the open page", "Offene Seite nicht durchsuchen"),
                    Store.state.bankSkipOpen, () -> Store.state.bankSkipOpen = !Store.state.bankSkipOpen);
        }

        drawPages(g, font, storage, keys, x + 4, py, w - 8, y + h - 4 - py);
        // Links unter den Seiten-Knöpfen von Wynntils: Treffer oder Überblick
        int ly = Math.max(6, top + 116);
        int lw = Math.min(left - 14, 220);
        int lh = screen.height - 6 - ly;
        if (lw >= 100 && lh >= 46) {
            int lx = left - 8 - lw;
            AREAS.add(new int[]{lx - 2, ly - 2, lw + 4, lh + 4});
            Ui.panel(g, lx, ly, lw, lh);
            drawSummary(g, font, storage, keys, lx + 7, ly + 7, lw - 14, lh - 12);
        }
        FRAME.drawTooltip(g, font);
    }

    private static int option(GuiGraphicsExtractor g, Font font, int x, int y, int w, String label, boolean on,
                              Runnable flip) {
        Ui.row(g, x, y, w, 13, Ui.EDGE, on, FRAME.hover(x, y, w, 13));
        Ui.text(g, font, Ui.cut(font, (on ? "✔ " : "") + label, w - 10), x + 6, y + 3, on ? Ui.ON_TEXT : Ui.TEXT);
        FRAME.click(x, y, w, 13, () -> {
            flip.run();
            Store.changed();
        });
        return y + 15;
    }

    /**
     * Gehört eine Seite in die Übersicht? Beim Suchen nur Seiten mit Treffern (die offene auf Wunsch nicht), sonst
     * ohne leere und nie geöffnete, wenn der Spieler das so will. Die offene Seite bleibt ohne Suche immer sichtbar.
     */
    public static boolean shows(boolean open, boolean seen, int filled, boolean searching, int hits, boolean hideEmpty,
                                boolean hideUnseen, boolean skipOpen) {
        if (searching) return seen && hits > 0 && !(open && skipOpen);
        if (open) return true;
        return seen ? filled > 0 || !hideEmpty : !hideUnseen;
    }

    private static void drawField(GuiGraphicsExtractor g, Font font, int x, int y, int w, boolean on, String text,
                                  String hint, Runnable click) {
        g.fill(x - 1, y - 1, x + w + 1, y + 16, on ? Ui.ON_EDGE : 0xFF000000);
        g.fill(x, y, x + w, y + 15, Ui.SLOT);
        boolean caret = on && System.currentTimeMillis() / 500 % 2 == 0;
        String shown = text;
        while (!shown.isEmpty() && font.width(shown) > w - 10) shown = shown.substring(1);
        if (text.isEmpty() && !on) Ui.text(g, font, Ui.cut(font, hint, w - 8), x + 4, y + 4, Ui.MUTED);
        else Ui.text(g, font, shown + (caret ? "_" : ""), x + 4, y + 4, Ui.TEXT);
        FRAME.click(x, y, w, 15, click);
    }

    /** Alle Seiten des offenen Lagers; auch solche, die laut Wynntils existieren, aber noch nie geöffnet wurden. */
    private static List<String> keys(PersonalStorageContainer storage) {
        List<String> out = new ArrayList<>();
        int last = Math.max(1, Models.Bank.getFinalPage());
        for (int p = 1; p <= 40; p++) {
            String key = Storage.key(storage.getPersonalStorageType(), p);
            if (key != null && (p <= last || BankBook.page(key) != null)) out.add(key);
        }
        return out;
    }

    private static int number(String key) {
        return Integer.parseInt(key.substring(key.lastIndexOf('|') + 1));
    }

    static String title(String key) {
        String own = Store.state.pageNames.get(key);
        String page = Lang.t("Page ", "Seite ") + number(key);
        return own == null || own.isBlank() ? page : number(key) + " · " + own;
    }

    /** Treffer der Suche auf einer Seite; null = es wird nicht gesucht. */
    private static boolean[] hits(String key, BankBook.Page page) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return null;
        if (!q.equals(hitsFor) || HITS.size() > 200) {
            HITS.clear();
            hitsFor = q;
        }
        return HITS.computeIfAbsent(key + "|" + page.time, k -> {
            String[] words = page.words();
            boolean[] out = new boolean[words.length];
            for (int i = 0; i < words.length; i++) out[i] = words[i].contains(q);
            return out;
        });
    }

    private static int count(boolean[] hits) {
        int n = 0;
        if (hits != null) for (boolean b : hits) if (b) n++;
        return n;
    }

    private static void drawPages(GuiGraphicsExtractor g, Font font, PersonalStorageContainer storage,
                                  List<String> keys, int x, int y, int w, int h) {
        var bounds = storage.getBounds();
        int cols = bounds.endCol() - bounds.startCol() + 1;
        int rows = bounds.endRow() - bounds.startRow() + 1;
        int cell = cell(w, cols);
        int tileW = cols * cell + 6;
        int tileH = rows * cell + 6 + HEAD;
        int per = Math.max(1, (w + 4) / (tileW + 4));
        if (Store.state.bankCols > 0) per = Math.min(per, Store.state.bankCols);
        String open = Storage.openKey();
        boolean searching = !query.isBlank();

        List<String> shown = new ArrayList<>();
        for (String key : keys) {
            BankBook.Page page = BankBook.page(key);
            boolean seen = page != null;
            if (shows(key.equals(open), seen, seen ? page.filled() : 0, searching,
                    seen && searching ? count(hits(key, page)) : 0, Store.state.bankHideEmpty,
                    Store.state.bankHideUnseen, Store.state.bankSkipOpen)) shown.add(key);
        }
        int total = (shown.size() + per - 1) / per * (tileH + 4);
        scroll = Math.max(0, Math.min(scroll, total - h));
        shownAt = Glide.step(shownAt, scroll);
        int pos = Math.round(shownAt);
        if (shown.isEmpty()) {
            Ui.paragraph(g, font, searching ? Lang.t("Not on any remembered page.", "Auf keiner gemerkten Seite.")
                    : Lang.t("All pages are hidden.", "Alle Seiten sind ausgeblendet."), x + 4, y + 6, w - 8, Ui.MUTED);
            return;
        }
        g.enableScissor(x, y, x + w, y + h);
        FRAME.clip(y, y + h);
        int indent = Math.max(0, (w - per * (tileW + 4) + 4) / 2);
        for (int i = 0; i < shown.size(); i++) {
            String key = shown.get(i);
            int tx = x + indent + i % per * (tileW + 4);
            int ty = y + i / per * (tileH + 4) - pos;
            if (key.equals(flashKey) && System.currentTimeMillis() - flashAt < 60) {
                scroll = Math.max(0, i / per * (tileH + 4) - 4);
            }
            if (ty + tileH < y || ty > y + h) continue;
            drawTile(g, font, key, tx, ty, tileW, tileH, cell, key.equals(open));
        }
        FRAME.noClip();
        g.disableScissor();
        if (total > h) {
            int bar = Math.max(14, h * h / total);
            int by = y + (h - bar) * Math.min(pos, total - h) / Math.max(1, total - h);
            g.fill(x + w - 2, y, x + w, y + h, 0x60000000);
            g.fill(x + w - 2, by, x + w, by + bar, 0xFF8C8499);
        }
    }

    /** Kantenlänge eines Platzes: gewählte Größe, kleiner, wenn sonst die gewünschten Spalten nicht passen. */
    private static int cell(int w, int cols) {
        int want = Math.max(1, Store.state.bankCols);
        return Math.max(6, Math.min(Store.state.bankCell, ((w + 4) / want - 10) / cols));
    }

    private static void drawTile(GuiGraphicsExtractor g, Font font, String key, int x, int y, int w, int h, int cell,
                                 boolean open) {
        boolean flash = key.equals(flashKey) && System.currentTimeMillis() - flashAt < 1500;
        int edge = open ? Ui.ON_EDGE : flash ? Ui.GOLD : 0xFF000000;
        g.fill(x, y, x + w, y + h, edge);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, open ? Ui.ON_FACE : 0xFF35303B);
        BankBook.Page page = BankBook.page(key);
        // Kopf der Seite: Name (Klick = umbenennen), belegte Plätze
        if (focus == 2 && key.equals(renameKey)) {
            drawRename(g, font, x + 2, y + 2, w - 4);
        } else {
            String fill = page == null ? "" : page.filled() + "/" + page.items.length;
            int fw = font.width(fill);
            boolean over = FRAME.hover(x, y, w, HEAD);
            Ui.text(g, font, Ui.cut(font, title(key), w - fw - 10), x + 4, y + 3,
                    over ? 0xFFFFFFFF : open ? Ui.ON_TEXT : Ui.GOLD);
            Ui.text(g, font, fill, x + w - fw - 3, y + 3, Ui.MUTED);
            if (over) {
                List<String> tip = new ArrayList<>();
                tip.add("§e" + title(key));
                tip.add("§7" + (open ? Lang.t("This page is open right now.", "Diese Seite ist gerade offen.")
                        : page == null ? Lang.t("Not opened yet.", "Noch nicht geöffnet.")
                        : Lang.t("seen ", "gesehen ") + Ui.age(page.time)));
                tip.add("§a" + Lang.t("Click: rename", "Klick: umbenennen"));
                FRAME.tooltip(font, tip);
            }
            FRAME.click(x, y, w, HEAD, () -> {
                renameKey = key;
                renameText = Store.state.pageNames.getOrDefault(key, "");
                focus = 2;
            });
        }
        int gx = x + 3;
        int gy = y + HEAD + 2;
        if (page == null) {
            Ui.paragraph(g, font, Lang.t("Open this page once.", "Öffne diese Seite einmal."), gx + 2, gy + 4, w - 10,
                    Ui.MUTED);
            return;
        }
        boolean[] hits = hits(key, page);
        float scale = cell / 18f;
        for (int i = 0; i < page.items.length; i++) {
            int cx = gx + i % page.cols * cell;
            int cy = gy + i / page.cols * cell;
            if (cy + cell > y + h) break;
            boolean hit = hits != null && hits[i];
            g.fill(cx, cy, cx + cell - 1, cy + cell - 1, hit ? 0xFF6A5418 : Ui.SLOT);
            ItemStack stack = page.items[i];
            if (stack.isEmpty()) continue;
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().scale(scale, scale);
            g.item(stack, 1, 1);
            g.itemDecorations(font, stack, 1, 1);
            g.pose().popMatrix();
            if (hits != null && !hit) g.fill(cx, cy, cx + cell - 1, cy + cell - 1, 0xB0100E13);
            if (hit) g.outline(cx, cy, cell - 1, cell - 1, Ui.GOLD);
            if (FRAME.hover(cx, cy, cell, cell)) {
                g.outline(cx, cy, cell - 1, cell - 1, 0xFFFFFFFF);
                tileHoverAt = System.currentTimeMillis();
                g.setTooltipForNextFrame(font, stack, FRAME.mouseX, FRAME.mouseY);
            }
        }
    }

    private static void drawRename(GuiGraphicsExtractor g, Font font, int x, int y, int w) {
        g.fill(x, y, x + w, y + HEAD - 1, Ui.SLOT);
        boolean caret = System.currentTimeMillis() / 500 % 2 == 0;
        String shown = renameText;
        while (!shown.isEmpty() && font.width(shown) > w - 10) shown = shown.substring(1);
        if (renameText.isEmpty()) {
            Ui.text(g, font, Ui.cut(font, Lang.t("Name, Enter", "Name, Enter"), w - 6), x + 3, y + 2, Ui.MUTED);
        } else {
            Ui.text(g, font, shown + (caret ? "_" : ""), x + 3, y + 2, Ui.TEXT);
        }
    }

    private static void drawSummary(GuiGraphicsExtractor g, Font font, PersonalStorageContainer storage,
                                    List<String> keys, int x, int y, int w, int h) {
        int bottom = y + h;
        if (query.isBlank()) {
            int seen = 0;
            int used = 0;
            int size = 0;
            for (String key : keys) {
                BankBook.Page page = BankBook.page(key);
                if (page == null) continue;
                seen++;
                used += page.filled();
                size += page.items.length;
            }
            Ui.text(g, font, Lang.t("Bank overview", "Bank-Übersicht"), x, y, Ui.GOLD);
            y += 12;
            Ui.text(g, font, Lang.t("Pages seen: ", "Gesehene Seiten: ") + seen + "/" + keys.size(), x, y,
                    seen < keys.size() ? Ui.YELLOW : Ui.GREEN);
            y += 11;
            Ui.text(g, font, Lang.t("Slots used: ", "Belegte Plätze: ") + used + "/" + size, x, y, Ui.TEXT);
            y += 14;
            y = drawBags(g, font, keys, x, y, w, bottom);
            y = drawWants(g, font, x, y, w, bottom);
            if (y + 30 < bottom) {
                Ui.paragraph(g, font, Lang.t("Take and store items only in the open page (green). Turn pages yourself.",
                        "Nehmen und Ablegen nur in der offenen Seite (grün). Umblättern musst du selbst."), x, y, w,
                        Ui.MUTED);
            }
            return;
        }
        // Treffer zusammengefasst: Item, Menge, Seite
        record Row(String name, int count, String key) {}
        List<Row> rows = new ArrayList<>();
        for (String key : keys) {
            BankBook.Page page = BankBook.page(key);
            if (page == null) continue;
            boolean[] hits = hits(key, page);
            Map<String, Integer> sum = new java.util.TreeMap<>();
            if (Store.state.bankSkipOpen && key.equals(Storage.openKey())) continue;
            for (int i = 0; i < hits.length; i++) {
                if (hits[i]) sum.merge(String.valueOf(Storage.name(page.items[i])), page.items[i].getCount(), Integer::sum);
            }
            sum.forEach((n, c) -> rows.add(new Row(n, c, key)));
        }
        Ui.text(g, font, Lang.t("Hits: ", "Treffer: ") + rows.size(), x, y, Ui.GOLD);
        y += 12;
        for (Row row : rows) {
            if (y + 11 > bottom) break;
            String where = Lang.t("p. ", "S. ") + number(row.key());
            int ww = font.width(where);
            if (FRAME.hover(x - 2, y - 1, w + 4, 11)) {
                g.fill(x - 2, y - 1, x + w + 2, y + 10, Ui.ROW_HOVER);
                FRAME.tooltip(font, List.of("§e" + row.name() + " §7×" + row.count(), "§b" + title(row.key())));
            }
            Ui.text(g, font, Ui.cut(font, row.count() + "× " + row.name(), w - ww - 6), x, y, Ui.TEXT);
            Ui.text(g, font, where, x + w - ww, y, Ui.CYAN);
            FRAME.click(x - 2, y - 1, w + 4, 11, () -> {
                flashKey = row.key();
                flashAt = System.currentTimeMillis();
            });
            y += 11;
        }
    }

    /** Crafter-Taschen aller gemerkten Seiten dieses Lagers, je Raid und Stufe. */
    private static int drawBags(GuiGraphicsExtractor g, Font font, List<String> keys, int x, int y, int w, int bottom) {
        Map<String, Integer> all = new java.util.TreeMap<>();
        for (String key : keys) {
            BankBook.Page page = BankBook.page(key);
            if (page != null) page.bags().forEach((bag, n) -> all.merge(bag, n, Integer::sum));
        }
        if (all.isEmpty() || y + 23 > bottom) return y;
        Ui.text(g, font, Lang.t("Crafter bags", "Crafter-Taschen"), x, y, Ui.GOLD);
        y += 11;
        for (var e : all.entrySet()) {
            if (y + 11 > bottom) return y;
            String n = "×" + e.getValue();
            Ui.text(g, font, Ui.cut(font, e.getKey(), w - font.width(n) - 6), x, y, Ui.TEXT);
            Ui.text(g, font, n, x + w - font.width(n), y, Ui.CYAN);
            y += 11;
        }
        return y + 4;
    }

    /** Einkaufsliste neben der Bank; Klick auf einen Eintrag sucht ihn auf allen Seiten. */
    private static int drawWants(GuiGraphicsExtractor g, Font font, int x, int y, int w, int bottom) {
        List<Wants.Progress> open = Wants.progress().stream().filter(p -> !p.done()).toList();
        if (open.isEmpty() || y + 23 > bottom) return y;
        Ui.text(g, font, Lang.t("Shopping list", "Einkaufsliste"), x, y, Ui.GOLD);
        y += 11;
        for (Wants.Progress p : open) {
            if (y + 11 > bottom) return y;
            boolean hover = FRAME.hover(x - 2, y - 1, w + 4, 11);
            if (hover) {
                g.fill(x - 2, y - 1, x + w + 2, y + 10, Ui.ROW_HOVER);
                List<String> tip = new ArrayList<>(List.of("§e" + p.want().name));
                for (String place : p.places()) tip.add("§b" + place);
                tip.add("§a" + Lang.t("Click: search all pages", "Klick: alle Seiten durchsuchen"));
                FRAME.tooltip(font, tip);
            }
            String n = p.have() + "/" + p.want().count;
            Ui.text(g, font, Ui.cut(font, p.want().name, w - font.width(n) - 6), x, y, Ui.TEXT);
            Ui.text(g, font, n, x + w - font.width(n), y, Ui.YELLOW);
            FRAME.click(x - 2, y - 1, w + 4, 11, () -> {
                query = p.want().name;
                scroll = 0;
            });
            y += 11;
        }
        return y + 4;
    }

    /** Einkaufsliste links neben dem Handelsmarkt. Nur Anzeige: gesucht und gekauft wird dort von Hand. */
    static void drawMarket(GuiGraphicsExtractor g, Font font, int left, int top) {
        if (!Game.playing() || Store.state.wants.isEmpty() || !Models.TradeMarket.inTradeMarket()) return;
        List<String> lines = Wants.hud(12);
        int w = Math.min(left - 14, 170);
        if (lines.isEmpty() || w < 80) return;
        int x = left - 8 - w;
        Ui.panel(g, x, top, w, lines.size() * 11 + 12);
        for (int i = 0; i < lines.size(); i++) {
            Ui.text(g, font, Ui.cut(font, lines.get(i), w - 12), x + 6, top + 7 + i * 11, 0xFFFFFFFF);
        }
    }

    /** In der echten, offenen Seite: Treffer golden, der Rest dunkel. */
    static void mark(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        if (query.isBlank() || stack.isEmpty() || !active()) return;
        if (BankBook.searchText(Storage.name(stack)).contains(query.trim().toLowerCase(Locale.ROOT))) {
            g.outline(x - 1, y - 1, 18, 18, Ui.GOLD);
        } else {
            g.fill(x, y, x + 16, y + 16, 0xA0100E13);
        }
    }

    // ------------------------------------------------------------- Eingaben

    private static void toggle() {
        Store.state.bankView = !Store.state.bankView;
        focus = 0;
        Store.changed();
    }

    private static void nextSize() {
        int at = 0;
        for (int i = 0; i < SIZES.length; i++) if (SIZES[i] == Store.state.bankCell) at = i;
        Store.state.bankCell = SIZES[(at + 1) % SIZES.length];
        Store.changed();
    }

    private static boolean ours(double x, double y) {
        if (Storage.open() == null) return false;
        for (int[] a : AREAS) if (x >= a[0] && x < a[0] + a[2] && y >= a[1] && y < a[1] + a[3]) return true;
        return false;
    }

    /**
     * Klick auf die Übersicht? Dann bekommt ihn das Lagerfenster nicht: ein Klick neben das Fenster würde ein Item
     * am Mauszeiger sonst wegwerfen.
     */
    static boolean press(MouseButtonEvent event) {
        boolean mine = ours(event.x(), event.y());
        if (focus == 2) commit();
        else focus = 0;
        swallowed = mine;
        if (mine && event.isLeftMouse()) FRAME.press(event.x(), event.y());
        if (mine && event.isRightMouse()) query = "";
        return mine;
    }

    /** Das Loslassen gehört uns, wenn das Drücken uns gehörte oder die Maus über der Übersicht ist. */
    static boolean release(MouseButtonEvent event) {
        boolean mine = swallowed || ours(event.x(), event.y());
        swallowed = false;
        return mine;
    }

    static boolean wheel(double x, double y, double amount) {
        if (!ours(x, y)) return false;
        scroll -= (int) Math.round(amount * 28);
        return true;
    }

    /** Tippen im Suchfeld: das Lagerfenster bekommt die Taste nicht (E würde es schließen). */
    static boolean key(KeyEvent event) {
        if (focus == 0 || Storage.open() == null) return false;
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            focus = 0;
        } else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            if (focus == 2) commit();
            focus = 0;
        } else if (key == InputConstants.KEY_BACKSPACE) {
            if (focus == 1) query = shorter(query);
            else renameText = shorter(renameText);
            scroll = 0;
        }
        return true;
    }

    private static String shorter(String s) {
        return s.isEmpty() ? s : s.substring(0, s.offsetByCodePoints(s.length(), -1));
    }

    static boolean type(CharacterEvent event) {
        if (focus == 0 || Storage.open() == null) return false;
        if (event.isAllowedChatCharacter()) {
            if (focus == 1 && query.length() < 40) query += event.codepointAsString();
            if (focus == 2 && renameText.length() < 24) renameText += event.codepointAsString();
            if (focus == 1) scroll = 0;
        }
        return true;
    }

    private static void commit() {
        if (renameKey != null) {
            if (renameText.isBlank()) Store.state.pageNames.remove(renameKey);
            else Store.state.pageNames.put(renameKey, renameText.trim());
            Store.changed();
        }
        renameKey = null;
        focus = 0;
    }
}
