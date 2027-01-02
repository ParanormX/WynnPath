package de.wynnpfad;

import com.google.gson.Gson;
import com.wynntils.core.components.Models;
import com.wynntils.core.text.StyledText;
import com.wynntils.models.items.properties.DurableItemProperty;
import com.wynntils.utils.mc.McUtils;
import com.wynntils.utils.render.FontRenderer;
import com.wynntils.utils.render.TextRenderTask;
import com.wynntils.utils.render.Texture;
import com.wynntils.utils.render.type.TextShadow;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Das WynnPath-Aussehen für alles, was Wynntils selbst zeichnet: Fenster, Knöpfe, Balken, Symbole und die Zeichen auf
 * den Items. Wynntils fragt für jede Grafik nach ihrem Namen; hier bekommt es unseren. Die Bilder zeichnet
 * tools/make_skin.py, einzelne Symbole sind Item-Bilder aus Minecraft. Funktion, Text und Klicks bleiben unberührt.
 * Copyright (c) 2026 WynnPath.
 */
public final class Skin {
    /** Inhalt von skin.json: eigene Bilder, davon welche Symbole sind, und Item-Bilder aus Minecraft. */
    public static final class File {
        public List<String> own = List.of();
        public List<String> icons = List.of();
        public Map<String, String> items = Map.of();
    }

    private static final Identifier[] MINE = new Identifier[Texture.values().length];
    private static final boolean[] ICON = new boolean[Texture.values().length];

    static {
        load();
    }

    private Skin() {}

    public static File read() {
        try (InputStream in = Skin.class.getResourceAsStream("/assets/wynnpath/skin.json")) {
            File file = in == null ? null : new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), File.class);
            return file == null ? new File() : file;
        } catch (java.io.IOException | RuntimeException e) {
            return new File();
        }
    }

    private static void load() {
        File file = read();
        java.util.Set<String> icons = new java.util.HashSet<>(file.icons);
        for (Texture texture : Texture.values()) {
            String item = file.items.get(texture.name());
            if (item != null) {
                MINE[texture.ordinal()] = Identifier.withDefaultNamespace("textures/item/" + item + ".png");
                ICON[texture.ordinal()] = true;
            } else if (file.own.contains(texture.name())) {
                MINE[texture.ordinal()] = Identifier.fromNamespaceAndPath("wynnpath",
                        "textures/skin/" + texture.name().toLowerCase(java.util.Locale.ROOT) + ".png");
                ICON[texture.ordinal()] = icons.contains(texture.name());
            }
        }
    }

    /** Unser Bild anstelle dieser Grafik, null = die Grafik bleibt. */
    public static Identifier of(Texture texture) {
        int i = texture.ordinal();
        if (MINE[i] == null) return null;
        return (ICON[i] ? Store.state.ownIcons : Store.state.ownSkin) ? MINE[i] : null;
    }

    /** Ob diese Grafik zu den Symbolen/Icons zählt (über {@link Store.State#ownIcons} schaltbar). */
    public static boolean isIcon(Texture texture) {
        return ICON[texture.ordinal()];
    }

    // ------------------------------------------------------------- Zeichen auf den Items

    /** Hintergrund eines Items nach Seltenheit: getönte Kachel mit Kante, das Item in der Hand mit goldenen Ecken. */
    public static boolean back(GuiGraphics g, int color, boolean held, int x, int y) {
        if (!Store.state.ownSkin) return false;
        int alpha = color >>> 24;
        if (alpha == 0) return true;
        g.fill(x, y, x + 16, y + 16, Ui.alpha(color, 0x48 * alpha / 255));
        g.fill(x, y + 10, x + 16, y + 16, Ui.alpha(color, 0x38 * alpha / 255));
        g.fill(x, y + 15, x + 16, y + 16, Ui.alpha(color, 0xE0 * alpha / 255));
        g.fill(x, y, x + 1, y + 1, color);
        g.fill(x + 15, y, x + 16, y + 1, color);
        if (held) {
            for (int side = 0; side < 4; side++) {
                int cx = side % 2 == 0 ? x : x + 12;
                int cy = side < 2 ? y : y + 15;
                g.fill(cx, cy, cx + 4, cy + 1, Ui.GOLD);
                int ex = side % 2 == 0 ? x : x + 15;
                int ey = side < 2 ? y : y + 12;
                g.fill(ex, ey, ex + 1, ey + 4, Ui.GOLD);
            }
        }
        return true;
    }

    /** Kurztext auf einem Item (Stufe, Ladungen, Schlüssel …) auf dunklem Schildchen. */
    public static boolean label(FontRenderer font, GuiGraphics g, float x, float y, TextRenderTask task) {
        if (!Store.state.ownSkin || task == null || task.getText() == null) return false;
        StyledText text = task.getText();
        int width = McUtils.mc().font.width(text.getComponent());
        if (width <= 0) return true;
        float left = switch (task.getSetting().horizontalAlignment()) {
            case CENTER -> x - width / 2f;
            case RIGHT -> x - width;
            default -> x;
        };
        g.pose().pushMatrix();
        g.pose().translate(left, y);
        g.fill(-1, -1, width + 1, 9, 0xB4100D13);
        g.pose().popMatrix();
        font.renderText(g, x, y, new TextRenderTask(text, task.getSetting().withTextShadow(TextShadow.NORMAL)));
        return true;
    }

    /** Haltbarkeit als fünf Kästchen am unteren Rand; volle Haltbarkeit zeigt nichts. */
    public static boolean durability(GuiGraphics g, ItemStack stack, int x, int y) {
        if (!Store.state.ownSkin) return false;
        var item = Models.Item.asWynnItemProperty(stack, DurableItemProperty.class);
        if (item.isEmpty()) return true;
        var left = item.get().getDurability();
        if (left == null || left.isAtCap() || left.max() <= 0) return true;
        int full = boxes(left.current(), left.max());
        int color = full >= 4 ? Ui.GREEN : full >= 2 ? Ui.YELLOW : Ui.RED;
        g.fill(x, y + 13, x + 16, y + 16, 0xFF000000);
        for (int i = 0; i < 5; i++) g.fill(x + 1 + 3 * i, y + 14, x + 3 + 3 * i, y + 15, i < full ? color : Ui.STONE_LIGHT);
        return true;
    }

    /** Gefüllte Kästchen (0 bis 5); solange etwas übrig ist, mindestens eins. */
    public static int boxes(int current, int max) {
        if (current <= 0 || max <= 0) return 0;
        return Math.max(1, Math.min(5, Math.round(5f * current / max)));
    }
}
