package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.containers.containers.CharacterInfoContainer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Getragene Ausrüstung als Spalte neben dem Kompass-Menü, wo man sie sonst nicht sieht. Nur Anzeige. */
final class WornStrip {
    private static List<ItemStack> worn = List.of();
    private static long readAt;

    private WornStrip() {}

    static void draw(GuiGraphicsExtractor g, Font font, int left, int top, int mouseX, int mouseY) {
        if (!Store.state.wornStrip || !Game.playing()
                || !(Models.Container.getCurrentContainer() instanceof CharacterInfoContainer)) return;
        if (System.currentTimeMillis() - readAt > 1000) {
            readAt = System.currentTimeMillis();
            worn = Game.wornStacks().stream().filter(s -> !s.isEmpty()).toList();
        }
        if (worn.isEmpty()) return;
        int x = left - 28;
        Ui.panel(g, x, top, 24, worn.size() * 19 + 5);
        for (int i = 0; i < worn.size(); i++) {
            ItemStack stack = worn.get(i);
            int y = top + 3 + i * 19;
            Ui.slot(g, x + 3, y, 18, 0);
            g.item(stack, x + 4, y + 1);
            if (mouseX >= x + 3 && mouseX < x + 21 && mouseY >= y && mouseY < y + 18) {
                g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
    }
}
