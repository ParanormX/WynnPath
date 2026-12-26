package de.wynnpfad;

import com.mojang.blaze3d.platform.InputConstants;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/**
 * Setzt oder verschiebt einen Wegpunkt in der sichtbaren Welt: Tasten bewegen nur die Vorschau, nie den Spieler.
 * Copyright (c) 2026 WynnPath.
 */
public final class MarkPlace extends Screen {
    private final Screen parent;
    private final Marks.Pack pack;
    /** Punkt, der verschoben wird, oder null für einen neuen. */
    private final Marks.Point moving;
    private final Ui.Frame frame = new Ui.Frame();
    private final Marks.Point at;

    MarkPlace(Screen parent, Marks.Pack pack, Marks.Point moving) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        this.pack = pack;
        this.moving = moving;
        at = new Marks.Point();
        if (moving != null) {
            at.name = moving.name;
            at.x = moving.x;
            at.y = moving.y;
            at.z = moving.z;
        } else if (McUtils.player() != null) {
            // Anfang: der Block im Blick, sonst drei Blöcke vor dem Spieler
            var player = McUtils.player();
            var look = player.getEyePosition().add(player.getLookAngle().scale(3));
            at.x = (int) Math.floor(look.x);
            at.y = (int) Math.floor(look.y);
            at.z = (int) Math.floor(look.z);
            at.name = Marks.freeName(pack.points.stream().map(o -> o.name).toList(), Lang.t("Point", "Punkt"));
        }
        Marks.preview = at;
    }

    @Override
    public void removed() {
        Marks.preview = null;
        super.removed();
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
        // die Welt bleibt sichtbar
    }

    private void save() {
        if (moving != null) {
            moving.x = at.x;
            moving.y = at.y;
            moving.z = at.z;
        } else {
            Marks.Point p = new Marks.Point();
            p.name = at.name;
            p.x = at.x;
            p.y = at.y;
            p.z = at.z;
            pack.points.add(p);
            at.name = Marks.freeName(pack.points.stream().map(o -> o.name).toList(), Lang.t("Point", "Punkt"));
        }
        Store.changed();
        Notice.sound(1);
        if (moving != null) onClose();
    }

    /** Schritt in Blickrichtung (vor/zurück) oder quer dazu. */
    private void move(int ahead, int side, int up, int steps) {
        Direction d = McUtils.player() == null ? Direction.NORTH : McUtils.player().getDirection();
        Direction r = d.getClockWise();
        at.x += (d.getStepX() * ahead + r.getStepX() * side) * steps;
        at.z += (d.getStepZ() * ahead + r.getStepZ() * side) * steps;
        at.y += up * steps;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int steps = event.hasShiftDown() ? 10 : 1;
        switch (event.key()) {
            case InputConstants.KEY_UP, InputConstants.KEY_W -> move(1, 0, 0, steps);
            case InputConstants.KEY_DOWN, InputConstants.KEY_S -> move(-1, 0, 0, steps);
            case InputConstants.KEY_RIGHT, InputConstants.KEY_D -> move(0, 1, 0, steps);
            case InputConstants.KEY_LEFT, InputConstants.KEY_A -> move(0, -1, 0, steps);
            case InputConstants.KEY_PAGEUP, InputConstants.KEY_E -> move(0, 0, 1, steps);
            case InputConstants.KEY_PAGEDOWN, InputConstants.KEY_Q -> move(0, 0, -1, steps);
            case InputConstants.KEY_RETURN -> save();
            case InputConstants.KEY_DELETE -> {
                if (pack.points.removeIf(p -> p.x == at.x && p.y == at.y && p.z == at.z)) Store.changed();
            }
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        frame.start(mouseX, mouseY);
        Marks.draw(g, font, width, height);
        String[] lines = {pack.name + " · " + at.name + " · " + Marks.place(at),
                Lang.t("W A S D or arrows: move · E / Q: up and down · Shift: 10 blocks",
                        "W A S D oder Pfeile: verschieben · E / Q: hoch und runter · Shift: 10 Blöcke"),
                Lang.t("Enter: save · Delete: remove the point at this place · Esc: back",
                        "Enter: speichern · Entf: Punkt an dieser Stelle löschen · Esc: zurück")};
        int w = 0;
        for (String l : lines) w = Math.max(w, font.width(l));
        w = Math.min(w + 16, width - 10);
        int x = (width - w) / 2;
        int y = height - 74;
        Ui.panel(g, x, y, w, 64);
        for (int i = 0; i < lines.length; i++) Ui.text(g, font, Ui.cut(font, lines[i], w - 12), x + 8, y + 6 + i * 12, i == 0 ? Ui.GOLD : Ui.TEXT);
        int bx = x + 8;
        bx += Ui.button(g, font, frame, Lang.t("Save", "Speichern"), bx, y + 44, true, this::save) + 4;
        Ui.button(g, font, frame, Lang.t("Back", "Zurück"), bx, y + 44, false, this::onClose);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        return event.button() == 0 && frame.press(event.x(), event.y()) || super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        move(0, 0, dy > 0 ? 1 : -1, 1);
        return true;
    }
}
