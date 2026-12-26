package de.wynnpfad;

import com.mojang.blaze3d.platform.NativeImage;
import com.wynntils.utils.SystemUtils;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

/**
 * Item als Bild: zeichnet die Tooltip-Zeilen für ein einziges Bild auf eine schlichte Karte in der Ecke, schneidet sie
 * aus dem Bildschirmfoto aus und legt sie in die Zwischenablage. Copyright (c) 2026 WynnPath.
 */
final class Shot {
    private static ItemStack stack = ItemStack.EMPTY;
    private static List<Component> lines = List.of();
    private static long seen;
    /** 0 = nichts, 1 = im nächsten Bild zeichnen, 2 = gezeichnet, jetzt ausschneiden. */
    private static int step;
    private static long started;
    private static int cutW;
    private static int cutH;

    private Shot() {}

    /** Merkt sich den Tooltip, der gerade zu sehen ist. */
    static void see(ItemStack item, List<Component> text) {
        stack = item;
        lines = text;
        seen = System.currentTimeMillis();
    }

    /** Startet die Aufnahme, wenn gerade ein Item unter der Maus liegt. */
    static boolean take() {
        if (step != 0 || lines.isEmpty() || System.currentTimeMillis() - seen > 300) return false;
        step = 1;
        started = System.currentTimeMillis();
        return true;
    }

    /** Während der Aufnahme bleibt der normale Tooltip weg, damit er die Karte nicht verdeckt. */
    static boolean busy() {
        if (step != 0 && System.currentTimeMillis() - started > 1000) step = 0;
        return step != 0;
    }

    static void draw(GuiGraphicsExtractor g, Font font, int screenW, int screenH) {
        if (!busy()) return;
        if (step == 2) {
            step = 0;
            capture();
            return;
        }
        int w = 30;
        for (int i = 0; i < lines.size(); i++) w = Math.max(w, font.width(lines.get(i)) + (i == 0 ? 20 : 0));
        w += 16;
        int h = lines.size() * 10 + 22;
        float scale = Math.min(1f, Math.min(screenW / (float) w, screenH / (float) h));
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        g.nextStratum();
        g.fill(0, 0, w, h, 0xFF14111A);
        g.outline(0, 0, w, h, Ui.GOLD);
        g.outline(1, 1, w - 2, h - 2, 0xFF3A3344);
        g.item(stack, 7, 6);
        int y = 10;
        for (int i = 0; i < lines.size(); i++) {
            g.text(font, lines.get(i), i == 0 ? 27 : 8, y, 0xFFFFFFFF, true);
            y += i == 0 ? 14 : 10;
        }
        g.pose().popMatrix();
        double pixels = McUtils.mc().getWindow().getGuiScale();
        cutW = (int) Math.floor(w * scale * pixels);
        cutH = (int) Math.floor(h * scale * pixels);
        step = 2;
    }

    private static void capture() {
        String name = Items.plainName(stack).replaceAll("[^A-Za-z0-9]+", "-");
        try {
            Screenshot.takeScreenshot(McUtils.mc().gameRenderer.mainRenderTarget(), image -> {
                try (NativeImage all = image) {
                    keep(cut(all, cutW, cutH), name);
                } catch (Exception | java.awt.AWTError e) {
                    Game.say(Lang.t("The picture could not be made.", "Das Bild hat nicht geklappt."));
                }
            });
        } catch (RuntimeException e) {
            Game.say(Lang.t("The picture could not be made.", "Das Bild hat nicht geklappt."));
        }
    }

    private static BufferedImage cut(NativeImage all, int w, int h) {
        w = Math.min(w, all.getWidth());
        h = Math.min(h, all.getHeight());
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out.setRGB(x, y, all.getPixel(x, y));
        return out;
    }

    /** Zwischenablage; wo Java dort kein Bild ablegen kann, stattdessen in den Screenshot-Ordner. */
    private static void keep(BufferedImage image, String name) throws java.io.IOException {
        if (!SystemUtils.isMac() && !SystemUtils.isWayland()) {
            SystemUtils.copyImageToClipboard(image);
            Game.say(Lang.t("Item copied as a picture.", "Item als Bild kopiert."));
            return;
        }
        File dir = new File(McUtils.mc().gameDirectory, "screenshots");
        dir.mkdirs();
        File file = new File(dir, "wynnpath-" + name + "-" + System.currentTimeMillis() + ".png");
        javax.imageio.ImageIO.write(image, "png", file);
        Game.say(Lang.t("Picture saved: ", "Bild gespeichert: ") + file.getName());
    }
}
