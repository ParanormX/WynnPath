package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Einfaches Lesefenster: Überschrift, Absätze, Kopieren. Zeilen mit „# “ sind Überschriften. Copyright (c) 2026 WynnPath. */
public final class TextScreen extends Screen {
    private final Screen parent;
    private final String head;
    private final List<String> lines;
    private final String copy;
    private final Ui.Frame frame = new Ui.Frame();
    private int scroll;

    TextScreen(Screen parent, String head, List<String> lines, String copy) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        this.head = head;
        this.lines = lines;
        this.copy = copy;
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
        g.fill(0, 0, width, height, 0xA0000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        frame.start(mouseX, mouseY);
        int w = Math.min(420, width - 24);
        int x = (width - w) / 2;
        int top = 14;
        int bottom = height - 14;
        Ui.panel(g, x, top, w, bottom - top);
        Ui.big(g, font, Ui.cut(font, head, (int) ((w - 150) / 1.4f)), x + 10, top + 9, 1.4f, Ui.GOLD);
        String close = Lang.t("Close", "Schließen");
        int bx = x + w - font.width(close) - 24;
        Ui.button(g, font, frame, close, bx, top + 7, false, this::onClose);
        if (copy != null) {
            String label = Lang.t("Copy", "Kopieren");
            Ui.button(g, font, frame, label, bx - font.width(label) - 18, top + 7, false,
                    () -> McUtils.mc().keyboardHandler.setClipboard(copy));
        }
        int from = top + 30;
        g.enableScissor(x, from, x + w, bottom - 6);
        frame.clip(from, bottom - 6);
        int y = from + 2 - scroll;
        for (String line : lines) {
            if (line.startsWith("# ")) {
                Ui.text(g, font, line.substring(2), x + 10, y + 4, Ui.GOLD);
                y += 17;
            } else {
                y = Ui.paragraph(g, font, line, x + 10, y, w - 20, Ui.TEXT) + 4;
            }
        }
        frame.noClip();
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, y + scroll - bottom + 8));
        frame.drawTooltip(g, font);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        return event.button() == 0 && frame.press(event.x(), event.y()) || super.mouseClicked(event, twice);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        scroll = Math.max(0, scroll - (int) Math.round(dy * 24));
        return true;
    }
}
