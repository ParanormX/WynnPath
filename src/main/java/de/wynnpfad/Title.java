package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Eigenes Bild als Hintergrund im Hauptmenü: config/wynnpath/title.png. WynnPath bringt keins mit. Copyright (c) 2026 WynnPath. */
public final class Title {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("wynnpath", "title");
    private static final int MOST = 24 * 1024 * 1024;
    private static boolean looked;
    private static int[] size;

    private Title() {}

    /** Breite und Höhe aus dem Kopf einer PNG-Datei, null wenn es keine ist. */
    public static int[] size(byte[] png) {
        if (png.length < 24 || (png[0] & 0xFF) != 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G') return null;
        java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(png);
        int w = b.getInt(16);
        int h = b.getInt(20);
        return w < 16 || h < 16 || w > 8192 || h > 8192 ? null : new int[]{w, h};
    }

    /** Ausschnitt {x, y, Breite, Höhe} im Bild, der den Bildschirm ganz füllt; breitere Bilder gleiten langsam hin und her. */
    public static float[] part(int imageW, int imageH, int screenW, int screenH, double swing) {
        double scale = Math.max(screenW / (double) imageW, screenH / (double) imageH);
        double w = screenW / scale;
        double h = screenH / scale;
        return new float[]{(float) ((imageW - w) * swing), (float) ((imageH - h) / 2), (float) w, (float) h};
    }

    /** Falsch = kein eigenes Bild, dann zeichnet Minecraft wie immer. */
    public static boolean draw(GuiGraphics g, int screenW, int screenH) {
        if (!Store.state.titleImage) return false;
        if (!looked) {
            looked = true;
            load();
        }
        if (size == null || screenW <= 0 || screenH <= 0) return false;
        double swing = 0.5 - 0.5 * Math.cos(System.currentTimeMillis() % 120_000 / 120_000.0 * 2 * Math.PI);
        float[] p = part(size[0], size[1], screenW, screenH, swing);
        g.pose().pushMatrix();
        g.pose().scale(screenW / p[2], screenH / p[3]);
        g.pose().translate(-p[0], -p[1]);
        g.blit(RenderPipelines.GUI_TEXTURED, ID, 0, 0, 0f, 0f, size[0], size[1], size[0], size[1]);
        g.pose().popMatrix();
        return true;
    }

    private static void load() {
        Path file = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("wynnpath").resolve("title.png");
        try {
            if (!Files.isRegularFile(file) || Files.size(file) > MOST) return;
            byte[] png = Files.readAllBytes(file);
            int[] found = size(png);
            if (found == null) return;
            NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
            McUtils.mc().getTextureManager().register(ID, new DynamicTexture(() -> "wynnpath_title", image));
            size = found;
        } catch (IOException | RuntimeException e) {
            System.err.println("WynnPath: Hintergrundbild nicht lesbar: " + e);
        }
    }
}
