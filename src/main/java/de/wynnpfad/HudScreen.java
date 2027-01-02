package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Jeden HUD-Block einzeln mit der Maus verschieben. Copyright (c) 2026 WynnPath. */
public final class HudScreen extends Screen {
    private final Screen back;
    private final Ui.Frame frame = new Ui.Frame();
    private Map<String, int[]> blocks = new LinkedHashMap<>();
    /** Kennung des Blocks an der Maus oder null. */
    private String dragging;
    private double grabX;
    private double grabY;

    HudScreen(Screen back) {
        super(Component.literal("WynnPath HUD"));
        this.back = back;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        frame.start(mouseX, mouseY);
        g.fill(0, 0, width, height, 0x60000000);
        Map<String, int[]> now = new LinkedHashMap<>(Hud.drawBlocks(g, font, Hud.collect(true), width, height));
        now.put("bombs", Bombs.draw(g, font, width, height, true));
        if (Store.state.infoCard) now.put("card", InfoCard.sample(g, font, width, height));
        int[] anni = Anni.bar(g, font, width, height, true);
        if (anni != null) now.put("anni", anni);
        now.put("notice", Notice.draw(g, font, width, height, true));
        blocks = now;
        String over = dragging != null ? dragging : at(mouseX, mouseY);
        blocks.forEach((id, b) -> g.renderOutline(b[0] - 4, b[1] - 3, b[2] + 8, b[3] + 4,
                id.equals(over) ? 0xFFFFFFFF : Store.state.hudPos.containsKey(id) ? Ui.GOLD : Ui.ON_EDGE));
        String hint = Lang.t("Drag each block to where you want it. Right-click: back to its old place.",
                "Zieh jeden Block dorthin, wo du ihn haben willst. Rechtsklick: zurück an den alten Platz.");
        int y = height - 46;
        Ui.text(g, font, Ui.cut(font, hint, width - 10), Math.max(5, (width - font.width(hint)) / 2), y, Ui.TEXT);
        String done = Lang.t("Done", "Fertig");
        String reset = Lang.t("Reset all", "Alle zurücksetzen");
        int x = (width - font.width(done) - font.width(reset) - 32) / 2;
        x += Ui.button(g, font, frame, done, x, y + 14, true, this::onClose) + 4;
        Ui.button(g, font, frame, reset, x, y + 14, false, () -> {
            Store.state.hudPos.clear();
            Store.changed();
        });
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** Der oberste Block unter der Maus oder null. */
    private String at(double x, double y) {
        String found = null;
        for (var e : blocks.entrySet()) {
            int[] b = e.getValue();
            if (x >= b[0] - 4 && x < b[0] + b[2] + 4 && y >= b[1] - 3 && y < b[1] + b[3] + 3) found = e.getKey();
        }
        return found;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && frame.press(event.x(), event.y())) return true;
        String id = at(event.x(), event.y());
        if (id == null) return super.mouseClicked(event, doubleClick);
        if (event.button() == 1) {
            if (Store.state.hudPos.remove(id) != null) Store.changed();
            return true;
        }
        dragging = id;
        grabX = event.x() - blocks.get(id)[0];
        grabY = event.y() - blocks.get(id)[1];
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        int[] b = dragging == null ? null : blocks.get(dragging);
        if (b == null) return super.mouseDragged(event, dx, dy);
        double x = Math.max(3, Math.min(width - b[2] - 3, event.x() - grabX));
        double y = Math.max(3, Math.min(height - b[3] - 3, event.y() - grabY));
        Store.state.hudPos.put(dragging, Hud.anchor(x, y, b[2], width, height, dragging.equals("notice")));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != null) Store.changed();
        dragging = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        McUtils.setScreen(back);
    }
}
