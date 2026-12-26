package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Ability-Baum eines Charakters aus der Spieler-Akte ansehen (offizielle API, nur nach Klick geladen) und
 * in den Build-Editor oder zu den gespeicherten Bäumen übernehmen. Copyright (c) 2026 WynnPath.
 */
public final class TreeScreen extends Screen {
    private final Screen parent;
    private final String player;
    private final String query;
    private final String cls;
    private final int level;
    private final Ui.Frame frame = new Ui.Frame();
    private int scroll;
    private List<String> nodes;
    private boolean saved;

    TreeScreen(Screen parent, String player, String character, String cls, int level) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        this.player = player;
        this.query = player + "/" + character;
        this.cls = cls;
        this.level = level;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // eigener Hintergrund in extractRenderState
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        frame.start(mouseX, mouseY);
        g.fillGradient(0, 0, width, height, 0xF00D0C11, 0xF018151D);
        Ui.panel(g, 0, 0, width, 27);
        String title = player + " · " + Data.classes.get(cls).name() + " Lv " + level;
        Lookup.Result r = nodes == null ? Lookup.get(Lookup.Kind.ABILITIES, query) : null;
        if (r != null && r.data() != null) nodes = Lookup.abilities(r.data(), cls);
        int right = width - 6;
        String back = Lang.t("Back", "Zurück");
        right -= font.width(back) + 14;
        Ui.button(g, font, frame, back, right, 6, false, this::onClose);
        if (nodes != null && !nodes.isEmpty()) {
            String edit = Lang.t("Open in editor", "Im Editor öffnen");
            right -= font.width(edit) + 18;
            Ui.button(g, font, frame, edit, right, 6, true, () -> {
                Sheet s = new Sheet();
                s.name = player.length() > 40 ? player.substring(0, 40) : player;
                s.cls = cls;
                s.level = level;
                s.tree = nodes;
                if (EditorScreen.add(s)) McUtils.setScreen(new EditorScreen(parent, EditorScreen.TREE));
            });
            String save = saved ? "✔ " + Lang.t("Saved", "Gespeichert") : Lang.t("Save tree", "Baum speichern");
            right -= font.width(save) + 18;
            Ui.button(g, font, frame, save, right, 6, false, () -> {
                EditorScreen.saveTree(cls, nodes, player);
                saved = true;
            });
        }
        Ui.text(g, font, Ui.cut(font, title, right - 12), 8, 10, Ui.GOLD);

        int top = 34;
        int bottom = height - 8;
        int w = Math.min(width - 16, TreeView.WIDTH + 24);
        int x = (width - w) / 2;
        Ui.panel(g, x, top - 2, w, bottom - top + 4);
        if (nodes == null || nodes.isEmpty()) {
            String text = nodes != null ? Lang.t("No abilities unlocked.", "Keine Fähigkeiten freigeschaltet.")
                    : r != null && r.error() != null ? r.error() : Lang.t("Loading…", "Lädt …");
            Ui.paragraph(g, font, text, x + 8, top + 8, w - 16, Ui.MUTED);
        } else {
            frame.clip(top, bottom);
            g.enableScissor(x + 2, top, x + w - 2, bottom);
            TreeView.draw(g, font, frame, x + (w - TreeView.WIDTH) / 2, top + 2 - scroll, top, bottom, cls, nodes,
                    n -> false, null, null);
            g.disableScissor();
            frame.noClip();
            scroll = Math.max(0, Math.min(scroll, TreeView.height(cls) - (bottom - top)));
        }
        super.render(g, mouseX, mouseY, partialTick);
        frame.drawTooltip(g, font);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && frame.press(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        scroll = Math.max(0, scroll - (int) (dy * 24));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        McUtils.setScreen(parent);
    }
}
