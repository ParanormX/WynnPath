package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.containers.containers.CharacterSelectionContainer;
import com.wynntils.models.items.items.gui.CharacterItem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Karten neben der Charakter-Auswahl: Klasse in eigener Farbe, Level, Fortschritt und was sonst im Tooltip steht.
 * Zeigen hebt den Platz im Menü hervor; gewählt wird wie immer mit dem eigenen Klick dort. Copyright (c) 2026 WynnPath.
 */
public final class Chars {
    private static final Pattern PROGRESS = Pattern.compile("Level: (\\d+).*?\\((\\d+(?:\\.\\d+)?)%\\)");

    record Card(int slot, ItemStack stack, String name, String cls, int level, double percent, List<String> more) {}

    private static List<Card> cards = List.of();
    private static long at;

    private Chars() {}

    static int color(String cls) {
        return switch (cls.toLowerCase(Locale.ROOT)) {
            case "warrior", "knight" -> 0xFFFF8A5C;
            case "mage", "dark wizard" -> 0xFF6FC3FF;
            case "archer", "hunter" -> 0xFF8DF07A;
            case "assassin", "ninja" -> 0xFFE58BFF;
            case "shaman", "skyseer" -> 0xFF5CF0D0;
            default -> Ui.TEXT;
        };
    }

    /** {Level, Prozent} aus einer Tooltip-Zeile oder null. */
    public static double[] progress(String line) {
        Matcher m = PROGRESS.matcher(line);
        return m.find() ? new double[]{Integer.parseInt(m.group(1)), Double.parseDouble(m.group(2))} : null;
    }

    private static Card card(int slot, ItemStack stack) {
        CharacterItem item = Models.Item.asWynnItem(stack, CharacterItem.class).orElse(null);
        if (item == null || item.isFromCreation()) return null;
        List<String> more = new ArrayList<>();
        double percent = -1;
        for (var line : stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
            String text = line.getString().replaceAll("§.", "").strip();
            double[] p = progress(text);
            if (p != null) {
                percent = p[1];
                continue;
            }
            // Nur "- Name: Wert"-Zeilen; Klasse steht schon oben
            if (!text.startsWith("- ") || !text.contains(": ") || text.startsWith("- Class")) continue;
            more.add(text.substring(2));
        }
        return new Card(slot, stack, stack.getHoverName().getString().replaceAll("§.", "").strip(), item.getClassName(),
                item.getLevel(), percent, more);
    }

    static void draw(GuiGraphicsExtractor g, Font font, Screen screen, int left, int top, int mx, int my) {
        if (!Store.state.charCards || !(screen instanceof AbstractContainerScreen<?> menu)
                || !(Models.Container.getCurrentContainer() instanceof CharacterSelectionContainer)) return;
        var slots = menu.getMenu().slots;
        long now = System.currentTimeMillis();
        if (now - at > 500) {
            at = now;
            List<Card> out = new ArrayList<>();
            for (int i = 0; i < slots.size() - 36; i++) {
                Card c = slots.get(i).getItem().isEmpty() ? null : card(i, slots.get(i).getItem());
                if (c != null) out.add(c);
            }
            cards = out;
        }
        int w = Math.min(left - 14, 170);
        if (w < 90 || cards.isEmpty()) return;
        int lines = Math.min(Store.state.charLines, 4);
        int h = 27 + lines * 10;
        // Erst links untereinander, der Rest rechts vom Fenster
        int fit = Math.max(1, (screen.height - 12) / (h + 3));
        int rightX = Math.min(screen.width - w - 6, screen.width - left + 8);
        for (int i = 0; i < Math.min(cards.size(), fit * 2); i++) {
            Card c = cards.get(i);
            if (c.slot >= slots.size()) continue;
            int x = i < fit ? left - 8 - w : rightX;
            int y = 6 + i % fit * (h + 3);
            Slot slot = slots.get(c.slot);
            int sx = left + slot.x;
            int sy = top + slot.y;
            boolean here = mx >= x && mx < x + w && my >= y && my < y + h || mx >= sx && mx < sx + 16 && my >= sy && my < sy + 16;
            int color = color(c.cls);
            Ui.row(g, x, y, w, h, color, here, here);
            g.item(c.stack, x + 6, y + 5);
            Ui.text(g, font, Ui.cut(font, c.name, w - 32), x + 27, y + 4, here ? Ui.GOLD : Ui.TEXT);
            Ui.text(g, font, Ui.cut(font, c.cls + " §fLv " + c.level + (c.percent >= 0 ? " §7" + c.percent + "%" : ""), w - 32),
                    x + 27, y + 14, color);
            if (c.percent >= 0) g.fill(x + 2, y + h - 2, x + 2 + (int) ((w - 4) * c.percent / 100), y + h - 1, color);
            for (int l = 0; l < Math.min(lines, c.more.size()); l++) {
                Ui.text(g, font, Ui.cut(font, c.more.get(l), w - 12), x + 6, y + 25 + l * 10, Ui.MUTED);
            }
            if (here) g.outline(sx - 1, sy - 1, 18, 18, color);
        }
    }
}
