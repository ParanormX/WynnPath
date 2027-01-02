package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Fenster „Meine Erfolge“. Copyright (c) 2026 WynnPath. */
public final class FeatScreen extends Screen {
    private final Screen parent;
    private final Ui.Frame frame = new Ui.Frame();
    private final Set<String> fresh = new HashSet<>();
    private int scroll;
    private boolean asked;
    private boolean taken;

    FeatScreen(Screen parent) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        Feats.local();
        note();
    }

    /** Neu erreichte Stufen für dieses Fenster merken und als gesehen ablegen. */
    private void note() {
        for (Feats.Feat f : Feats.fresh()) {
            fresh.add(f.id());
            Store.state.featSeen.put(f.id(), Feats.rank(Feats.value(f), f.steps()));
            Store.changed();
        }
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
        g.fillGradient(0, 0, width, height, 0xF00D0C11, 0xF018151D);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        frame.start(mouseX, mouseY);
        Ui.panel(g, 0, 0, width, 27);
        int stars = 0;
        for (Feats.Feat f : Feats.ALL) stars += Feats.rank(Feats.value(f), f.steps());
        Ui.text(g, font, Lang.t("My achievements", "Meine Erfolge") + " §f" + stars + "/" + Feats.ALL.size() * 5, 10, 10, Ui.GOLD);
        String back = Lang.t("Back", "Zurück");
        int right = width - 20 - font.width(back);
        Ui.button(g, font, frame, back, right, 6, false, this::onClose);

        String self = McUtils.player() == null ? "" : McUtils.player().getName().getString();
        Lookup.Result r = asked && !self.isEmpty() ? Lookup.get(Lookup.Kind.PLAYER, self) : null;
        if (r != null && r.data() != null && !taken) {
            taken = true;
            Feats.take(r.data());
            note();
        }
        String load = r != null && r.loading() ? Lang.t("Loading …", "Lade …") : r != null && r.error() != null ? r.error()
                : Lang.t("Update numbers", "Zahlen holen");
        int lx = right - font.width(load) - 18;
        Ui.button(g, font, frame, load, lx, 6, !asked, () -> {
            asked = true;
            taken = false;
        });
        if (frame.hover(lx, 6, font.width(load) + 14, 15)) {
            frame.tooltip(font, List.of("§f" + Lang.t("Asks the official Wynncraft API for your own record.",
                    "Fragt die offizielle Wynncraft-API nach deiner eigenen Akte.")));
        }

        int top = 33;
        int bottom = height - 6;
        int cols = Math.max(1, (width - 12) / 190);
        int w = (width - 12 - (cols - 1) * 4) / cols;
        g.enableScissor(0, top, width, bottom);
        frame.clip(top, bottom);
        for (int i = 0; i < Feats.ALL.size(); i++) card(g, Feats.ALL.get(i), 6 + i % cols * (w + 4), top + i / cols * 42 - scroll, w);
        frame.noClip();
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, (Feats.ALL.size() + cols - 1) / cols * 42 - (bottom - top)));
        frame.drawTooltip(g, font);
    }

    private void card(GuiGraphics g, Feats.Feat f, int x, int y, int w) {
        long value = Feats.value(f);
        int rank = Feats.rank(value, f.steps());
        int color = rank == 0 ? 0xFF5A5563 : Feats.COLORS[rank - 1];
        Ui.panel(g, x, y, w, 39);
        if (fresh.contains(f.id())) g.renderOutline(x, y, w, 39, color);
        g.renderItem(Ui.icon(f.icon()), x + 7, y + 7);
        Ui.text(g, font, Ui.cut(font, Lang.t(f.en(), f.de()), w - 36), x + 28, y + 6, Ui.TEXT);
        boolean all = rank == f.steps().length;
        String goal = Lookup.count(value) + (all ? "" : " / " + Lookup.count(f.steps()[rank]));
        Ui.text(g, font, goal, x + 28, y + 17, rank == 0 ? Ui.MUTED : color);
        if (rank > 0) {
            String name = Lang.t(Feats.RANKS[rank - 1][0], Feats.RANKS[rank - 1][1]);
            Ui.text(g, font, name, x + w - font.width(name) - 7, y + 17, color);
        }
        int bw = w - 14;
        long from = rank == 0 ? 0 : f.steps()[rank - 1];
        double part = all ? 1 : Math.max(0, Math.min(1, (value - from) / (double) (f.steps()[rank] - from)));
        g.fill(x + 7, y + 30, x + 7 + bw, y + 33, 0xFF000000);
        g.fill(x + 7, y + 30, x + 7 + (int) Math.round(bw * part), y + 33, all ? color : Feats.COLORS[rank]);
        if (!frame.hover(x, y, w, 39)) return;
        List<String> tip = new java.util.ArrayList<>();
        tip.add("§e" + Lang.t(f.en(), f.de()));
        for (int i = 0; i < f.steps().length; i++) {
            tip.add((i < rank ? "§a✔ " : "§7○ ") + Lang.t(Feats.RANKS[i][0], Feats.RANKS[i][1]) + " §f" + Lookup.count(f.steps()[i]));
        }
        if (value == 0 && !f.field().isEmpty()) tip.add("§8" + Lang.t("Press “Update numbers” above.", "Oben auf „Zahlen holen“ klicken."));
        frame.tooltip(font, tip);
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
