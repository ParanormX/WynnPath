package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Alle gemerkten Lagerseiten mit ihren Items ansehen und durchsuchen, auch die Banken der anderen Charaktere und ohne
 * an der Bank zu stehen. Zeigt nur, was der Spieler selbst geöffnet hatte. Copyright (c) 2026 WynnPath.
 */
public final class VaultScreen extends Screen {
    private static final int TOP = 32;

    private final Screen parent;
    private final Ui.Frame frame = new Ui.Frame();
    private static String query = "";
    /** Gewähltes Lager („Art|Besitzer“) oder leer = alle. */
    private static String store = "";
    private int scroll;
    private float shown;

    VaultScreen(Screen parent) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        EditBox box = new EditBox(font, 12, TOP + 4, side() - 12, 14, Component.literal("search"));
        box.setMaxLength(60);
        box.setHint(Component.literal(Lang.t("Search all storages", "Alle Lager durchsuchen")));
        box.setValue(query);
        box.setResponder(v -> {
            query = v;
            scroll = 0;
        });
        addRenderableWidget(box);
        setInitialFocus(box);
    }

    private int side() {
        return Math.max(110, Math.min(180, width / 4));
    }

    @Override
    public void onClose() {
        McUtils.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // eigener Hintergrund in extractRenderState
    }

    /** „CHARACTER_BANK|abc|3“ → „CHARACTER_BANK|abc“. */
    private static String group(String key) {
        return key.substring(0, Math.max(0, key.lastIndexOf('|')));
    }

    private static int page(String key) {
        try {
            return Integer.parseInt(key.substring(key.lastIndexOf('|') + 1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Name des Lagers; bei Charakter-Banken mit dem Charakter dahinter. */
    static String groupName(String group) {
        String name = Storage.placeName(group + "|1");
        name = name.substring(0, name.lastIndexOf(" · "));
        String[] part = group.split("\\|");
        if (part.length < 2 || !part[0].equals("CHARACTER_BANK")) return name;
        Store.Character c = Store.state.characters.get(part[1]);
        String who = c != null && c.label != null ? c.label : part[1].substring(0, Math.min(6, part[1].length()));
        return who + (part[1].equals(Game.characterId()) ? " ✦" : "") + " §7" + name;
    }

    private static int hits(BankBook.Page p, String q) {
        int n = 0;
        for (String word : p.words()) if (word.contains(q)) n++;
        return n;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        frame.start(mouseX, mouseY);
        g.fillGradient(0, 0, width, height, 0xF00D0C11, 0xF018151D);
        Ui.panel(g, 0, 0, width, 27);
        Ui.text(g, font, Lang.t("My storages", "Meine Lager"), 10, 10, Ui.GOLD);
        String back = Lang.t("Back", "Zurück");
        Ui.button(g, font, frame, back, width - 20 - font.width(back), 6, false, this::onClose);

        String q = query.trim().toLowerCase(Locale.ROOT);
        Map<String, Integer> groups = new LinkedHashMap<>();
        List<String> keys = new ArrayList<>();
        for (String key : new TreeSet<>(BankBook.keys())) {
            BankBook.Page p = BankBook.page(key);
            int n = q.isEmpty() ? p.filled() : hits(p, q);
            groups.merge(group(key), n, Integer::sum);
            if ((q.isEmpty() || n > 0) && (store.isEmpty() || store.equals(group(key)))) keys.add(key);
        }
        keys.sort(java.util.Comparator.comparing(VaultScreen::group).thenComparingInt(VaultScreen::page));

        int bottom = height - 8;
        int side = side();
        Ui.panel(g, 6, TOP - 2, side, bottom - TOP + 4);
        int y = TOP + 24;
        y = pick(g, 10, y, side - 8, Lang.t("All storages", "Alle Lager"), "", groups.values().stream().mapToInt(i -> i).sum());
        for (var e : groups.entrySet()) {
            if (y + 14 > bottom) break;
            y = pick(g, 10, y, side - 8, groupName(e.getKey()), e.getKey(), e.getValue());
        }

        int x = side + 12;
        int w = width - x - 6;
        Ui.panel(g, x, TOP - 2, w, bottom - TOP + 4);
        if (keys.isEmpty()) {
            Ui.paragraph(g, font, groups.isEmpty() ? Lang.t("Nothing remembered yet. Open your bank pages once; every page you open is kept here.",
                    "Noch nichts gemerkt. Öffne deine Bankseiten einmal; jede Seite, die du öffnest, bleibt hier sichtbar.")
                    : Lang.t("Not on any remembered page.", "Auf keiner gemerkten Seite."), x + 10, TOP + 8, w - 20, Ui.MUTED);
        } else {
            drawPages(g, keys, q, x + 4, TOP + 2, w - 8, bottom - TOP - 4);
        }
        super.render(g, mouseX, mouseY, partialTick);
        frame.drawTooltip(g, font);
    }

    private int pick(GuiGraphics g, int x, int y, int w, String name, String id, int count) {
        String n = String.valueOf(count);
        Ui.row(g, x, y, w, 14, Ui.EDGE, store.equals(id), frame.hover(x, y, w, 14));
        Ui.text(g, font, Ui.cut(font, name, w - font.width(n) - 14), x + 6, y + 3, store.equals(id) ? Ui.ON_TEXT : Ui.TEXT);
        Ui.text(g, font, n, x + w - font.width(n) - 4, y + 3, Ui.MUTED);
        frame.click(x, y, w, 14, () -> {
            store = id;
            scroll = 0;
        });
        return y + 16;
    }

    private void drawPages(GuiGraphics g, List<String> keys, String q, int x, int y, int w, int h) {
        int cell = Math.max(9, Store.state.bankCell);
        shown = Glide.step(shown, scroll);
        g.enableScissor(x, y, x + w, y + h);
        frame.clip(y, y + h);
        int px = x;
        int py = y - Math.round(shown);
        int line = 0;
        for (String key : keys) {
            BankBook.Page p = BankBook.page(key);
            int tw = p.cols * cell + 6;
            int th = p.rows() * cell + 19;
            if (px > x && px + tw > x + w) {
                px = x;
                py += line + 4;
                line = 0;
            }
            line = Math.max(line, th);
            if (py + th >= y && py <= y + h) tile(g, key, p, q, px, py, tw, th, cell);
            px += tw + 4;
        }
        int total = py + line - y + Math.round(shown);
        frame.noClip();
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, total - h));
        if (total > h) {
            int bar = Math.max(14, h * h / total);
            int by = y + Math.round((h - bar) * Math.min(1, shown / Math.max(1, total - h)));
            g.fill(x + w - 2, y, x + w, y + h, 0x60000000);
            g.fill(x + w - 2, by, x + w, by + bar, 0xFF8C8499);
        }
    }

    private void tile(GuiGraphics g, String key, BankBook.Page p, String q, int x, int y, int w, int h, int cell) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF35303B);
        Ui.text(g, font, Ui.cut(font, BankView.title(key), w - 8), x + 4, y + 3, Ui.GOLD);
        if (frame.hover(x, y, w, 13)) {
            frame.tooltip(font, List.of("§e" + BankView.title(key), "§f" + groupName(group(key)),
                    "§7" + Lang.t("seen ", "gesehen ") + Ui.age(p.time)));
        }
        String[] words = p.words();
        for (int i = 0; i < p.items.length; i++) {
            int cx = x + 3 + i % p.cols * cell;
            int cy = y + 15 + i / p.cols * cell;
            boolean hit = !q.isEmpty() && words[i].contains(q);
            g.fill(cx, cy, cx + cell - 1, cy + cell - 1, hit ? 0xFF6A5418 : Ui.SLOT);
            ItemStack stack = p.items[i];
            if (stack.isEmpty()) continue;
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().scale(cell / 18f, cell / 18f);
            g.renderItem(stack, 1, 1);
            g.renderItemDecorations(font, stack, 1, 1);
            g.pose().popMatrix();
            if (!q.isEmpty() && !hit) g.fill(cx, cy, cx + cell - 1, cy + cell - 1, 0xB0100E13);
            if (hit) g.renderOutline(cx, cy, cell - 1, cell - 1, Ui.GOLD);
            if (frame.hover(cx, cy, cell, cell)) g.setTooltipForNextFrame(font, stack, frame.mouseX, frame.mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (super.mouseClicked(event, doubled)) return true;
        return event.button() == 0 && frame.press(event.x(), event.y());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        scroll = Math.max(0, scroll - (int) Math.round(dy * 36));
        return true;
    }
}
