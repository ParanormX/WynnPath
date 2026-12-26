package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.containers.containers.ItemIdentifierContainer;
import com.wynntils.models.items.items.game.GearItem;
import com.wynntils.models.stats.type.StatActualValue;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.Set;

/**
 * Beim Identifizieren füllen sich die Würfe des neuen Teils nacheinander als Balken, zum Schluss steht die
 * Gesamtnote. Dazu ein nicht ganz ernster Rat. Nur Anzeige, geklickt wird nichts. Copyright (c) 2026 WynnPath.
 */
public final class Reveal {
    private static final String[][] TIPS = {
            {"The next roll is always the good one. Surely.", "Der nächste Wurf ist immer der gute. Bestimmt."},
            {"Your emeralds are not gone, they just live with someone else now.",
                    "Deine Smaragde sind nicht weg, sie wohnen jetzt nur woanders."},
            {"A calm hand rolls the same as a shaky one.", "Eine ruhige Hand würfelt genauso wie eine zittrige."},
            {"Three bad rolls in a row say nothing about the fourth.",
                    "Drei schlechte Würfe sagen nichts über den vierten."},
            {"Buying a good roll is often cheaper than chasing one.",
                    "Einen guten Wurf zu kaufen ist oft billiger, als ihm nachzujagen."},
            {"Set a limit before you start. Then stick to it.", "Setz dir vorher ein Limit. Und halt dich dran."},
            {"92% is not \"almost 100%\". It is 92%.", "92 % sind nicht „fast 100 %“. Es sind 92 %."},
            {"The identifier has a nice house. Guess why.", "Der Identifizierer hat ein schönes Haus. Rate, warum."}};
    private static final int STEP = 160;
    private static final int FILL = 450;

    private static final Set<String> KNOWN = new HashSet<>();
    private static int openId = -1;
    private static long openedAt;
    private static long checkedAt;
    private static int tip;
    private static String name = "";
    private static Weigh.Score score;
    private static int tint;
    private static long since;

    private Reveal() {}

    static void draw(GuiGraphicsExtractor g, Font font, int screenW, int left, int top) {
        if (!Store.state.reveal && !Store.state.rollTip) return;
        if (!Game.playing() || !(Models.Container.getCurrentContainer() instanceof ItemIdentifierContainer)) return;
        long now = System.currentTimeMillis();
        var menu = McUtils.containerMenu();
        if (menu.containerId != openId) {
            openId = menu.containerId;
            openedAt = now;
            KNOWN.clear();
            score = null;
            tip = (int) (now / 1000 % TIPS.length);
        }
        if (Store.state.reveal && now - checkedAt > 150) {
            checkedAt = now;
            look(now);
        }
        if (Store.state.rollTip) {
            String text = "„" + Lang.t(TIPS[tip][0], TIPS[tip][1]) + "“";
            int w = Math.min(screenW - 10, font.width(text) + 14);
            int x = (screenW - w) / 2;
            int y = Math.max(2, top - 20);
            Ui.panel(g, x, y, w, 16);
            Ui.text(g, font, Ui.cut(font, text, w - 12), x + 7, y + 4, Ui.MUTED);
        }
        if (Store.state.reveal && score != null) bars(g, font, left, top, now);
    }

    /** Neues identifiziertes Teil im Fenster? Was beim Öffnen schon da war, zählt nicht. */
    private static void look(long now) {
        boolean start = now - openedAt < 700;
        for (var slot : McUtils.containerMenu().slots) {
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) continue;
            var found = Models.Item.asWynnItem(stack, GearItem.class);
            if (found.isEmpty() || found.get().isUnidentified() || found.get().getIdentifications().isEmpty()) continue;
            GearItem gear = found.get();
            StringBuilder key = new StringBuilder(gear.getName()).append('|').append(gear.getRerollCount());
            for (StatActualValue value : gear.getIdentifications()) {
                key.append('|').append(value.statType().getKey()).append(value.value());
            }
            if (!KNOWN.add(key.toString()) || start) continue;
            Weigh.Score fresh = Weigh.compute(gear, Game.reference());
            if (fresh == null) continue;
            score = fresh;
            name = gear.getName();
            Data.Item item = Data.items.get(name);
            tint = item == null ? Ui.TEXT : Ui.tierColor(item.tier);
            since = now;
            tip = (tip + 1) % TIPS.length;
        }
    }

    /** Füllstand des i-ten Balkens, 0 bis 1, am Ende langsamer. */
    public static double fill(long age, int i) {
        double p = Math.max(0, Math.min(1, (age - (long) i * STEP) / (double) FILL));
        return 1 - Math.pow(1 - p, 3);
    }

    private static void bars(GuiGraphicsExtractor g, Font font, int left, int top, long now) {
        int count = Math.min(9, score.parts().size());
        int w = Math.max(110, Math.min(170, left - 12));
        int h = 34 + count * 14;
        int x = Math.max(4, left - w - 6);
        long age = now - since;
        Ui.panel(g, x, top, w, h);
        Ui.text(g, font, Ui.cut(font, name, w - 14), x + 7, top + 7, tint);
        for (int i = 0; i < count; i++) {
            Weigh.Part part = score.parts().get(i);
            int y = top + 20 + i * 14;
            double p = fill(age, i);
            double shown = part.percent() * p;
            String value = Math.round(shown) + "%";
            Ui.text(g, font, Ui.cut(font, part.label(), w - 18 - font.width("100%")), x + 7, y, Ui.TEXT);
            Ui.text(g, font, value, x + w - 7 - font.width(value), y, p < 1 ? Ui.MUTED : Weigh.color(part.percent()));
            g.fill(x + 7, y + 10, x + w - 7, y + 12, 0x40FFFFFF);
            g.fill(x + 7, y + 10, x + 7 + (int) Math.round((w - 14) * shown / 100), y + 12, Weigh.color(shown));
        }
        if (fill(age, count) >= 1) {
            Ui.text(g, font, Ui.cut(font, Weigh.headline(score), w - 14), x + 7, top + h - 12, Weigh.color(score.total()));
        }
    }
}
