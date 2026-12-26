package de.wynnpfad;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Klassischer Tooltip: der Text des Servers in schlichter Standardschrift, ohne Symbol-Zeichen und Sonderschriften,
 * Farben bleiben. Eigene Umsetzung, keine fremden Grafiken. Nur Anzeige, standardmäßig aus.
 */
public final class Classic {
    /** Je ItemStack: Zeilenzahl vorher → umgeschriebene Zeilen (Tooltips werden jedes Bild neu gebaut). */
    private static final Map<ItemStack, Object[]> CACHE = new WeakHashMap<>();

    private Classic() {}

    public static List<Component> apply(ItemStack stack, List<Component> lines) {
        if (!Store.state.classicTooltip || lines.isEmpty()) return lines;
        Object[] hit = CACHE.get(stack);
        String first = lines.get(0).getString();
        if (hit != null && (int) hit[0] == lines.size() && first.equals(hit[1])) {
            @SuppressWarnings("unchecked") List<Component> done = (List<Component>) hit[2];
            return done;
        }
        List<Component> out = rewrite(lines);
        CACHE.put(stack, new Object[]{lines.size(), first, out});
        return out;
    }

    /** Zeilen umschreiben; doppelte Leerzeilen fallen weg. */
    static List<Component> rewrite(List<Component> lines) {
        List<Component> out = new ArrayList<>(lines.size());
        boolean lastBlank = false;
        for (Component line : lines) {
            MutableComponent plain = Component.empty();
            StringBuilder all = new StringBuilder();
            line.visitWithoutResult((style, text) -> {
                String clean = strip(text);
                if (!clean.isEmpty()) {
                    Style s = style.getFont() == FontDescription.DEFAULT ? style : style.withFont(FontDescription.DEFAULT);
                    plain.append(Component.literal(clean).setStyle(s));
                    all.append(clean);
                }
                return java.util.Optional.empty();
            }, Style.EMPTY);
            boolean blank = all.toString().isBlank();
            if (blank && (lastBlank || out.isEmpty())) continue;
            out.add(blank ? Component.empty() : plain);
            lastBlank = blank;
        }
        while (!out.isEmpty() && out.get(out.size() - 1).getString().isBlank()) out.remove(out.size() - 1);
        return out.isEmpty() ? lines : out;
    }

    /** Symbol-Zeichen (private Bereiche) raus, Leerraum am Rand der Zeile bleibt wie er ist. */
    static String strip(String text) {
        StringBuilder b = new StringBuilder(text.length());
        text.codePoints().forEach(cp -> {
            boolean symbol = (cp >= 0xE000 && cp <= 0xF8FF) || cp >= 0xF0000;
            if (!symbol) b.appendCodePoint(cp);
        });
        return b.toString();
    }
}
