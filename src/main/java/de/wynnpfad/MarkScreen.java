package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Verwaltet die Wegpunkt-Pakete: anlegen, umbenennen, Kategorien, Darstellung, Teilen als Text. Copyright (c) 2026 WynnPath. */
public final class MarkScreen extends Screen {
    private static final int TOP = 32;
    private final Screen parent;
    private final Ui.Frame frame = new Ui.Frame();
    private static Marks.Pack pack;
    /** Gewählter Punkt oder gewählte Kategorie; das Feld oben ändert ihren Namen, sonst den des Pakets. */
    private static Object chosen;
    private int scroll;
    private int listScroll;
    private Object armed;
    private long armedAt;
    private String note = "";
    private long noteAt;

    MarkScreen(Screen parent) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        if (pack == null || !Store.state.packs.contains(pack)) pack = Store.state.packs.isEmpty() ? null : Store.state.packs.get(0);
    }

    private int leftW() {
        return Math.max(120, Math.min(180, width / 3));
    }

    @Override
    protected void init() {
        if (pack == null) return;
        int x = leftW() + 18;
        EditBox box = new EditBox(font, x + 2, TOP + 4, Math.max(80, Math.min(170, width - x - 150)), 14, Component.literal("name"));
        box.setMaxLength(40);
        box.setValue(chosen instanceof Marks.Point p ? p.name : chosen instanceof Marks.Group g ? g.name : pack.name);
        box.setResponder(v -> {
            if (chosen instanceof Marks.Point p) p.name = v.strip();
            else if (chosen instanceof Marks.Group g) Marks.renameGroup(pack, g, v);
            else if (!v.isBlank()) pack.name = v.strip();
            Store.changed();
        });
        addRenderableWidget(box);
    }

    private void choose(Object what) {
        chosen = what;
        rebuildWidgets();
    }

    private void open(Marks.Pack p) {
        pack = p;
        chosen = null;
        scroll = 0;
        rebuildWidgets();
    }

    private void say(String text) {
        note = text;
        noteAt = System.currentTimeMillis();
    }

    @Override
    public void onClose() {
        Store.save();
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

    /** Knopf, der erst beim zweiten Klick innerhalb von vier Sekunden wirkt. */
    private int sure(GuiGraphics g, String label, Object what, int x, int y, Runnable action) {
        boolean ready = what.equals(armed) && System.currentTimeMillis() - armedAt < 4000;
        return Ui.button(g, font, frame, ready ? Lang.t("Really?", "Wirklich?") : label, x, y, ready, () -> {
            if (ready) {
                armed = null;
                action.run();
                Store.changed();
            } else {
                armed = what;
                armedAt = System.currentTimeMillis();
            }
        });
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        frame.start(mouseX, mouseY);
        g.fillGradient(0, 0, width, height, 0xF00D0C11, 0xF018151D);
        Ui.panel(g, 0, 0, width, 27);
        String title = Lang.t("Waypoint packs", "Wegpunkt-Pakete");
        Ui.text(g, font, title, 10, 10, Ui.GOLD);
        if (System.currentTimeMillis() - noteAt < 5000) Ui.text(g, font, Ui.cut(font, note, width - font.width(title) - 100), 20 + font.width(title), 10, Ui.GREEN);
        String back = Lang.t("Back", "Zurück");
        Ui.button(g, font, frame, back, width - 20 - font.width(back), 6, false, this::onClose);
        int bottom = height - 10;
        Ui.panel(g, 6, TOP - 2, leftW(), bottom - TOP + 6);
        drawPacks(g, 12, TOP + 4, leftW() - 12, bottom);
        int x = leftW() + 18;
        int w = width - x - 12;
        Ui.panel(g, x - 6, TOP - 2, w + 12, bottom - TOP + 6);
        if (pack == null) {
            Ui.paragraph(g, font, Lang.t("No pack yet. Create one on the left or paste one that somebody shared with you.",
                    "Noch kein Paket. Lege links eins an oder füge eins ein, das jemand mit dir geteilt hat."), x, TOP + 6, w, Ui.MUTED);
        } else {
            drawPack(g, x, w, bottom);
        }
        super.render(g, mouseX, mouseY, partialTick);
        frame.drawTooltip(g, font);
    }

    private void drawPacks(GuiGraphics g, int x, int y, int w, int bottom) {
        int by = bottom - 18;
        int bx = x + Ui.button(g, font, frame, "+ " + Lang.t("New", "Neu"), x, by, false, () -> open(Marks.create(
                Marks.freeName(Store.state.packs.stream().map(p -> p.name).toList(), Lang.t("My pack", "Mein Paket"))))) + 3;
        Ui.button(g, font, frame, Lang.t("Paste", "Einfügen"), bx, by, false, () -> {
            Marks.Pack in = Marks.fromText(McUtils.mc().keyboardHandler.getClipboard());
            if (in == null) {
                say(Lang.t("No waypoint pack in the clipboard.", "Kein Wegpunkt-Paket in der Zwischenablage."));
                return;
            }
            add(in);
        });
        by -= 18;
        Ui.button(g, font, frame, Ui.cut(font, "+ " + Lang.t("Time Trial starts", "Starts der Zeitrennen"), w - 14), x, by, false,
                () -> add(Marks.trials()));
        by -= 18;
        Ui.button(g, font, frame, Ui.cut(font, "+ " + Lang.t("Parkour and mazes", "Parkour und Irrgärten"), w - 14), x, by, false,
                () -> add(Marks.courses()));
        by -= 4;
        g.enableScissor(x - 2, y, x + w + 2, by);
        frame.clip(y, by);
        int cy = y - listScroll;
        for (Marks.Pack p : Store.state.packs) {
            Ui.row(g, x, cy, w, 24, p.on ? Ui.GREEN : Ui.EDGE, p == pack, frame.hover(x, cy, w, 24));
            Ui.text(g, font, Ui.cut(font, p.name, w - 40), x + 6, cy + 3, p == pack ? Ui.GOLD : Ui.TEXT);
            Ui.text(g, font, p.points.size() + Lang.t(" points", " Punkte"), x + 6, cy + 13, Ui.MUTED);
            frame.click(x, cy, w, 24, () -> open(p));
            String on = p.on ? Lang.t("ON", "AN") : Lang.t("OFF", "AUS");
            Ui.button(g, font, frame, on, x + w - font.width(on) - 16, cy + 4, p.on, () -> {
                p.on = !p.on;
                Store.changed();
            });
            cy += 26;
        }
        frame.noClip();
        g.disableScissor();
        listScroll = Math.max(0, Math.min(listScroll, cy + listScroll - by));
    }

    private void add(Marks.Pack in) {
        in.name = Marks.freeName(Store.state.packs.stream().map(p -> p.name).toList(), in.name);
        Store.state.packs.add(in);
        Store.changed();
        open(in);
        say(Lang.t("Added: ", "Hinzugefügt: ") + in.name + " (" + in.points.size() + ")");
    }

    private void drawPack(GuiGraphics g, int x, int w, int bottom) {
        int bx = x + Math.max(80, Math.min(170, width - x - 150)) + 8;
        if (chosen != null) {
            bx += Ui.button(g, font, frame, Lang.t("Done", "Fertig"), bx, TOP + 3, true, () -> choose(null)) + 3;
        }
        Ui.text(g, font, chosen instanceof Marks.Point ? Lang.t("Waypoint", "Wegpunkt") : chosen instanceof Marks.Group
                ? Lang.t("Category", "Kategorie") : Lang.t("Pack", "Paket"), bx, TOP + 7, Ui.MUTED);
        int y = TOP + 23;
        bx = x;
        bx += Ui.button(g, font, frame, "+ " + Lang.t("Where I stand", "Wo ich stehe"), bx, y, false, () -> {
            if (McUtils.player() == null) return;
            Marks.Point p = here();
            pack.points.add(p);
            Store.changed();
            choose(p);
        }) + 3;
        bx += Ui.button(g, font, frame, Lang.t("Place in the world", "In der Welt setzen"), bx, y, false,
                () -> McUtils.setScreen(new MarkPlace(this, pack, null))) + 3;
        Ui.button(g, font, frame, "+ " + Lang.t("Category", "Kategorie"), bx, y, false, () -> {
            Marks.Group n = new Marks.Group();
            n.name = Marks.freeName(pack.groups.stream().map(o -> o.name).toList(), Lang.t("Category", "Kategorie"));
            n.color = Marks.COLORS[(pack.groups.size() + 1) % Marks.COLORS.length];
            pack.groups.add(n);
            Store.changed();
            choose(n);
        });
        y += 18;
        bx = x;
        Marks.Pack p = pack;
        bx += Ui.button(g, font, frame, Lang.t("Copy as text", "Als Text kopieren"), bx, y, false, () -> {
            McUtils.mc().keyboardHandler.setClipboard(Marks.toText(p));
            say(Lang.t("Copied. Anyone with WynnPath can paste it.", "Kopiert. Wer WynnPath hat, kann es einfügen."));
        }) + 3;
        bx += Ui.button(g, font, frame, Lang.t("Duplicate", "Verdoppeln"), bx, y, false, () -> add(Marks.copy(p))) + 3;
        sure(g, Lang.t("Delete pack", "Paket löschen"), p, bx, y, () -> {
            Store.state.packs.remove(p);
            pack = Store.state.packs.isEmpty() ? null : Store.state.packs.get(0);
            chosen = null;
            rebuildWidgets();
        });
        int top = y + 20;
        g.enableScissor(x - 4, top, x + w + 4, bottom);
        frame.clip(top, bottom);
        int cy = top - scroll;
        for (Marks.Group group : List.copyOf(pack.groups)) cy = drawGroup(g, group, x, cy, w);
        if (pack.groups.isEmpty() && pack.points.isEmpty()) {
            cy = Ui.paragraph(g, font, Lang.t("Empty pack. Stand at a place and add it, or place a point in the world.",
                    "Leeres Paket. Stell dich an einen Ort und füge ihn hinzu, oder setze einen Punkt in der Welt."), x, cy + 2, w, Ui.MUTED);
        }
        cy += 4;
        for (Marks.Point point : List.copyOf(pack.points)) cy = drawPoint(g, point, x, cy, w);
        frame.noClip();
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, cy + scroll - bottom + 4));
    }

    static Marks.Point here() {
        Marks.Point p = new Marks.Point();
        p.x = McUtils.player().getBlockX();
        p.y = McUtils.player().getBlockY();
        p.z = McUtils.player().getBlockZ();
        p.name = Marks.freeName(pack.points.stream().map(o -> o.name).toList(), Lang.t("Point", "Punkt"));
        return p;
    }

    private int drawGroup(GuiGraphics g, Marks.Group group, int x, int y, int w) {
        Ui.row(g, x - 2, y, w + 4, 17, 0xFF000000 | group.color, group == chosen, frame.hover(x - 2, y, w + 4, 17));
        frame.click(x - 2, y, w + 4, 17, () -> choose(group == chosen ? null : group));
        int bx = x + w - 20;
        sure(g, "✖", group, bx - 4, y + 1, () -> {
            Marks.removeGroup(pack, group);
            if (chosen == group) choose(null);
        });
        String on = group.on ? Lang.t("ON", "AN") : Lang.t("OFF", "AUS");
        bx -= font.width(on) + 22;
        Ui.button(g, font, frame, on, bx, y + 1, group.on, () -> {
            group.on = !group.on;
            Store.changed();
        });
        bx -= 18;
        g.fill(bx, y + 3, bx + 12, y + 14, 0xFF000000 | group.color);
        g.renderOutline(bx, y + 3, 12, 11, 0xFFFFFFFF);
        frame.click(bx, y + 3, 12, 11, () -> {
            int i = 0;
            while (i < Marks.COLORS.length && Marks.COLORS[i] != group.color) i++;
            group.color = Marks.COLORS[(i + 1) % Marks.COLORS.length];
            Store.changed();
        });
        long n = pack.points.stream().filter(p -> p.group.equals(group.name)).count();
        Ui.text(g, font, Ui.cut(font, "▣ " + group.name + " §7" + n, bx - x - 10), x + 5, y + 5, Ui.TEXT);
        return y + 19;
    }

    private int drawPoint(GuiGraphics g, Marks.Point p, int x, int y, int w) {
        boolean open = p == chosen;
        int h = open ? 52 : 15;
        int color = 0xFF000000 | Marks.color(pack, p);
        Ui.row(g, x - 2, y, w + 4, h, color, open, frame.hover(x - 2, y, w + 4, h));
        frame.click(x - 2, y, w + 4, 15, () -> choose(open ? null : p));
        String at = Marks.place(p);
        Ui.text(g, font, at, x + w - font.width(at) - 2, y + 4, Ui.MUTED);
        Ui.text(g, font, Ui.cut(font, (p.name.isEmpty() ? "–" : p.name) + (p.group.isEmpty() ? "" : " §7" + p.group), w - font.width(at) - 14),
                x + 5, y + 4, p.on ? Ui.TEXT : Ui.MUTED);
        if (!open) return y + 17;
        int by = y + 16;
        int bx = x + 5;
        bx += flag(g, Lang.t("Visible", "Sichtbar"), p.on, bx, by, () -> p.on = !p.on);
        bx += flag(g, Lang.t("Cube", "Würfel"), p.block, bx, by, () -> p.block = !p.block);
        bx += flag(g, "Name", p.text, bx, by, () -> p.text = !p.text);
        bx += flag(g, Lang.t("Distance", "Entfernung"), p.distance, bx, by, () -> p.distance = !p.distance);
        flag(g, Lang.t("Through walls", "Durch Wände"), p.through, bx, by, () -> p.through = !p.through);
        by += 17;
        bx = x + 5;
        bx += Ui.button(g, font, frame, Lang.t("Category: ", "Kategorie: ") + (p.group.isEmpty() ? "–" : p.group), bx, by, false, () -> {
            int i = -1;
            for (int n = 0; n < pack.groups.size(); n++) if (pack.groups.get(n).name.equals(p.group)) i = n;
            p.group = i + 1 >= pack.groups.size() ? "" : pack.groups.get(i + 1).name;
            Store.changed();
        }) + 3;
        bx += Ui.button(g, font, frame, Lang.t("Move", "Verschieben"), bx, by, false, () -> McUtils.setScreen(new MarkPlace(this, pack, p))) + 3;
        bx += Ui.button(g, font, frame, "◎ " + Lang.t("Target", "Ziel"), bx, by, false, () -> Spots.mark(spot(p))) + 3;
        sure(g, "✖", p, bx, by, () -> {
            pack.points.remove(p);
            choose(null);
        });
        return y + h + 2;
    }

    static Data.Spot spot(Marks.Point p) {
        Data.Spot s = new Data.Spot();
        s.kind = "mark";
        s.name = p.name.isEmpty() ? Marks.place(p) : p.name;
        s.x = p.x;
        s.y = p.y;
        s.z = p.z;
        return s;
    }

    private int flag(GuiGraphics g, String label, boolean on, int x, int y, Runnable flip) {
        return Ui.button(g, font, frame, label, x, y, on, () -> {
            flip.run();
            Store.changed();
        }) + 3;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (super.mouseClicked(event, doubled)) return true;
        setFocused(null);
        return event.button() == 0 && frame.press(event.x(), event.y());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (x < leftW() + 8) listScroll = Math.max(0, listScroll - (int) (dy * 26));
        else scroll = Math.max(0, scroll - (int) (dy * 26));
        return true;
    }
}
