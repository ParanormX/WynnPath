package de.wynnpfad;

import com.google.gson.Gson;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Alte Items: nicht mehr erhältlich oder ganz aus dem Spiel entfernt (Liste aus dem Wiki, tools/gen_legacy.py,
 * wissen/legacy-items.md). Sammlerstücke sollen nicht aus Versehen verkauft oder weggeworfen werden.
 * Nur Anzeige: ein Eckrahmen im Platz und eine Zeile im Tooltip.
 */
public final class Legacy {
    public enum Kind { DISCONTINUED, REMOVED }

    private static final class Entry {
        String n;
        String k;
    }

    private static final class File {
        List<Entry> items;
    }

    private static Map<String, Kind> names;
    /** Je ItemStack einmal prüfen (Plätze werden jedes Bild gezeichnet). */
    private static final Map<ItemStack, Kind> SEEN = new WeakHashMap<>();
    private static final Kind NONE = null;
    private static final Object NO = new Object();
    private static final Map<ItemStack, Object> MISS = new WeakHashMap<>();

    private Legacy() {}

    static Map<String, Kind> names() {
        if (names == null) {
            Map<String, Kind> out = new HashMap<>();
            try (InputStream in = Legacy.class.getResourceAsStream("/assets/wynnpath/legacy.json")) {
                if (in != null) {
                    File file = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), File.class);
                    for (Entry e : file.items) {
                        out.put(e.n.toLowerCase(Locale.ROOT), "removed".equals(e.k) ? Kind.REMOVED : Kind.DISCONTINUED);
                    }
                }
            } catch (Exception ignored) {
                // ohne Liste keine Markierung
            }
            names = out;
        }
        return names;
    }

    /** Art des alten Items nach Name, null wenn es keins ist. */
    public static Kind byName(String name) {
        if (name == null || name.isEmpty()) return NONE;
        return names().get(name.toLowerCase(Locale.ROOT));
    }

    public static Kind of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return NONE;
        Kind hit = SEEN.get(stack);
        if (hit != null) return hit;
        if (MISS.containsKey(stack)) return NONE;
        Kind kind = byName(Items.plainName(stack));
        if (kind == null) MISS.put(stack, NO);
        else SEEN.put(stack, kind);
        return kind;
    }

    /** Tooltip-Zeile oder null. */
    public static String line(ItemStack stack) {
        if (!Store.state.legacyMarks) return null;
        Kind kind = of(stack);
        if (kind == null) return null;
        return kind == Kind.REMOVED
                ? "§6✦ " + Lang.t("Legacy item: removed from the game, a collector's piece",
                "Altes Item: aus dem Spiel entfernt, ein Sammlerstück")
                : "§6✦ " + Lang.t("Legacy item: can no longer be obtained, think twice before selling",
                "Altes Item: nicht mehr erhältlich, vor dem Verkauf gut überlegen");
    }

    static final String[][] SHAPES = {{"corners", "Ecken"}, {"frame", "Rahmen"}, {"background", "Hintergrund"}, {"dot", "Punkt"}};
    static final String[][] COLORS = {{"Gold", "Gold"}, {"Purple", "Lila"}, {"Cyan", "Türkis"}, {"Pink", "Pink"},
            {"White", "Weiß"}, {"Gold to pink", "Gold nach Pink"}, {"Cyan to purple", "Türkis nach Lila"}, {"Rainbow", "Regenbogen"}};
    private static final int[][] TINTS = {{0xFFFFC040, 0xFFE89A3C}, {0xFFB57BFF, 0xFFB57BFF}, {0xFF55E0E8, 0xFF55E0E8},
            {0xFFFF7AC8, 0xFFFF7AC8}, {0xFFFFFFFF, 0xFFFFFFFF}, {0xFFFFC040, 0xFFFF5FB0}, {0xFF55E0E8, 0xFFA45BFF}};

    /** Farbe an dieser Stelle (0 oben links bis 1 unten rechts) der gewählten Farbe oder des Verlaufs. */
    public static int tint(int choice, boolean removed, float part) {
        int n = Math.floorMod(choice, COLORS.length);
        if (n == TINTS.length) return 0xFF000000 | java.awt.Color.HSBtoRGB(part * 0.85f, 0.6f, 1f);
        // Gold ohne Verlauf: entfernte Items heller als nicht mehr erhältliche
        if (n == 0) return TINTS[0][removed ? 0 : 1];
        return Weigh.mix(TINTS[n][0], TINTS[n][1], part);
    }

    /** Markierung im Platz in gewählter Form und Farbe. */
    public static void mark(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        if (!Store.state.legacyMarks || Store.state.legacyShape == 2) return;
        Kind kind = of(stack);
        if (kind != null) shape(g, x, y, Store.state.legacyShape, Store.state.legacyColor, kind == Kind.REMOVED);
    }

    /** Die Hintergrund-Form liegt unter dem Item. */
    static void back(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        if (!Store.state.legacyMarks || Store.state.legacyShape != 2) return;
        Kind kind = of(stack);
        if (kind != null) shape(g, x, y, 2, Store.state.legacyColor, kind == Kind.REMOVED);
    }

    private static void shape(GuiGraphicsExtractor g, int x, int y, int shape, int choice, boolean removed) {
        if (shape == 2) {
            for (int i = 0; i < 16; i++) g.fill(x, y + i, x + 16, y + i + 1, Ui.alpha(tint(choice, removed, i / 15f), 150));
            return;
        }
        if (shape == 3) {
            g.fill(x, y, x + 5, y + 5, 0xD0000000);
            g.fill(x + 1, y + 1, x + 4, y + 4, tint(choice, removed, 0.3f));
            return;
        }
        // Rand 18×18 um das Item; bei Ecken nur je vier Pixel
        for (int i = 0; i < 17; i++) {
            if (shape == 0 && i > 3 && i < 13) continue;
            int first = tint(choice, removed, i / 32f);
            int second = tint(choice, removed, (i + 16) / 32f);
            g.fill(x - 1 + i, y - 1, x + i, y, first);
            g.fill(x - 1, y - 1 + i, x, y + i, first);
            g.fill(x - 1 + i, y + 15, x + i, y + 16, second);
            g.fill(x + 15, y - 1 + i, x + 16, y + i, second);
        }
    }

    // ------------------------------------------------------------- Verzauberungen und alte Würfe

    private static final Map<ItemStack, List<String>> EXTRA = new WeakHashMap<>();

    /** Zusätzliche Tooltip-Zeilen, je Item einmal berechnet. */
    static List<String> extra(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return List.of();
        List<String> known = EXTRA.get(stack);
        if (known != null) return known;
        // Wynntils liest die Werte manchmal erst etwas später: so lange nicht festhalten
        boolean early = com.wynntils.core.components.Models.Item.getWynnItem(stack).orElse(null)
                instanceof com.wynntils.models.items.items.game.GearItem gear && gear.getIdentifications().isEmpty();
        List<String> made = java.util.Optional.of(stack).map(s -> {
            List<String> out = new java.util.ArrayList<>();
            try {
                if (Store.state.legacyMagic && of(s) != null) out.addAll(magic(s));
                if (Store.state.legacyRolls) out.addAll(rolls(s));
            } catch (RuntimeException e) {
                // unlesbares Item: ohne Zusatz
            }
            return out;
        }).get();
        if (!early) EXTRA.put(stack, made);
        return made;
    }

    /** Nach dem Umschalten der Optionen neu rechnen. */
    static void forget() {
        EXTRA.clear();
    }

    private static List<String> magic(ItemStack stack) {
        var all = stack.get(net.minecraft.core.component.DataComponents.ENCHANTMENTS);
        if (all == null || all.isEmpty()) return List.of();
        List<String> out = new java.util.ArrayList<>();
        for (var e : all.entrySet()) {
            out.add("§7" + net.minecraft.world.item.enchantment.Enchantment.getFullname(e.getKey(), e.getIntValue()).getString());
        }
        return out;
    }

    /** -1 unter, 1 über, 0 in der Spanne (Grenzen in beliebiger Reihenfolge). */
    public static int outside(int value, int a, int b) {
        return value < Math.min(a, b) ? -1 : value > Math.max(a, b) ? 1 : 0;
    }

    private static List<String> rolls(ItemStack stack) {
        var item = com.wynntils.core.components.Models.Item.getWynnItem(stack).orElse(null);
        if (!(item instanceof com.wynntils.models.items.items.game.GearItem gear) || gear.isUnidentified()) return List.of();
        List<String> out = new java.util.ArrayList<>();
        for (var value : gear.getIdentifications()) {
            var range = gear.getItemInfo().getPossibleValues(value.statType());
            if (range == null || range.isPreIdentified() || range.range().isFixed()) continue;
            int side = outside(value.value(), range.range().low(), range.range().high());
            if (side == 0) continue;
            int sign = value.statType().displayAsInverted() ? -1 : 1;
            int low = Math.min(sign * range.range().low(), sign * range.range().high());
            int high = Math.max(sign * range.range().low(), sign * range.range().high());
            String unit = value.statType().getUnit().getDisplayName();
            // Zauberkosten: weniger ist besser, die Werte stehen bei Wynntils umgedreht
            out.add((side < 0 ? "§c▼ §7" : "§a▲ §7") + value.statType().getDisplayName() + " " + sign * value.value() + unit
                    + " §8(" + Lang.t("today ", "heute ") + low + unit + " / " + high + unit + ")");
        }
        if (!out.isEmpty()) out.add(0, "§6⌛ " + Lang.t("Rolled before a change; outside today's range:",
                "Vor einer Änderung gewürfelt; außerhalb der heutigen Spanne:"));
        return out;
    }
}
