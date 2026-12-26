package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.items.items.game.MountItem;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Farbige Flächen hinter Items: Güte der Würfe und Farbe des Reittiers. Copyright (c) 2026 WynnPath. */
public final class Backs {
    static final String[][] SHAPES = {{"off", "aus"}, {"filled", "gefüllt"}, {"frame", "Rahmen"},
            {"corner", "Ecke"}, {"bar", "Balken"}};

    /** Farbnamen der Reittiere (Liste von Wynntils) → eigene Farbwerte, dem Namen nach gewählt. */
    private static final Map<String, Integer> MOUNTS = new HashMap<>();

    static {
        String all = "cherry B0303C,bay 7A3B1E,chestnut 954535,gold E6B422,tan D2B48C,beige E8DCC0,black 26242A,"
                + "gray 808088,silver C0C4CC,white F4F4F4,sable 3B2A22,rich 5C2E1A,reddish B5523B,dawn F2A477,"
                + "dusk 5A4A78,fawn E5AA70,night 1C2447,ash A8A59E,argent D5DBE3,pale EADFD0,azure 2F8FE8,"
                + "cerulean 2AA5C9,bronze CD7F32,ebony 2E2723,fledge C9D7A8,golden F0C030,hollow 6B6F7A,"
                + "infernal D8401C,jade 2FA36B,mystic 9A5CE0,cinder 6E4038,horn CDB68A,kander 57A05A,onyx 23252E,"
                + "quartz EFD9DE,sapphire 2348C8,rose EE7A98,shell F3D9C4,ivory F6F0DC,tusk E6DCBE,crimson BE1931,"
                + "dust B8A78C,amber FFAE1A,emerald 22B455,cobalt 1F4FB0,plum 7D3570,albino FBF3F1,blood 7E0F16,"
                + "tawny C07434,moss 6F8238,royal 4B3FD0,misty B4C3CE,maroon 6E1C2C,raven 1D1E2C,sage 9CB08C,"
                + "bleach F1EFE2";
        for (String entry : all.split(",")) {
            String[] part = entry.split(" ");
            MOUNTS.put(part[0], 0xFF000000 | Integer.parseInt(part[1], 16));
        }
    }

    private Backs() {}

    /** Farbe zu einem Farbnamen oder 0, wenn er neu und unbekannt ist. */
    public static int mountColor(String key) {
        return key == null ? 0 : MOUNTS.getOrDefault(key.toLowerCase(java.util.Locale.ROOT), 0);
    }

    /** Vor dem Item gezeichnet, damit es darauf liegt. */
    static void draw(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        if (stack == null || stack.isEmpty()) return;
        if (Store.state.mountBack) {
            var mount = Models.Item.asWynnItem(stack, MountItem.class);
            if (mount.isPresent()) {
                var info = mount.get().getMountInfo();
                int color = info == null || info.primaryColorInfo() == null ? 0
                        : mountColor(info.primaryColorInfo().key());
                if (color != 0) shape(g, x, y, Ui.alpha(color, 0xB0), 1);
                return;
            }
        }
        if (Store.state.rateBack == 0) return;
        Weigh.Score score = Weigh.forSlot(stack);
        if (score == null) return;
        int alpha = Math.max(40, Math.min(255, 255 * Store.state.rateAlpha / 100));
        shape(g, x, y, Ui.alpha(Weigh.color(score.total()), alpha), Store.state.rateBack);
    }

    static void shape(GuiGraphicsExtractor g, int x, int y, int color, int shape) {
        switch (shape) {
            case 1 -> g.fill(x, y, x + 16, y + 16, color);
            case 2 -> {
                g.fill(x, y, x + 16, y + 1, color);
                g.fill(x, y + 15, x + 16, y + 16, color);
                g.fill(x, y + 1, x + 1, y + 15, color);
                g.fill(x + 15, y + 1, x + 16, y + 15, color);
            }
            case 3 -> {
                for (int i = 0; i < 7; i++) g.fill(x, y + i, x + 7 - i, y + i + 1, color);
            }
            case 4 -> g.fill(x, y + 14, x + 16, y + 16, color);
            default -> { }
        }
    }
}
