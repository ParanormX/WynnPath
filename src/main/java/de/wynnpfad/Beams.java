package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.mc.event.SubmitCustomGeometryEvent;
import com.wynntils.models.marker.type.MarkerInfo;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.mc.McUtils;
import com.wynntils.utils.render.CustomBeaconRenderer;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Lichtsäule an jedem Ziel: schmal, mit nach oben laufenden Pfeilen, in der Farbe der Kachel am Ziel.
 * Copyright (c) 2026 WynnPath.
 */
public final class Beams {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("wynnpath", "textures/gui/beam.png");
    /** Ab dieser Nähe (Blöcke) blendet die Säule aus, damit sie nicht im Weg steht. */
    private static final double NEAR = 8;

    private Beams() {}

    /** Farbe eines Ziels: die unserer Kachel, sonst die des Ziels, sonst Gold. */
    static int color(MarkerInfo m) {
        MapIcons.Icon icon = WorldSigns.icon(m.texture());
        if (icon != null) return icon.color();
        CustomColor own = m.beaconColor();
        return own == null || own == CustomColor.NONE ? 0xFFE8B830 : solid(own);
    }

    /** Wynncraft kennzeichnet Regenbogen und Purpurrot mit Ersatzfarben, die erst sein Ressourcenpaket umfärbt. */
    static int solid(CustomColor color) {
        int rgb = color.asInt() & 0xFFFFFF;
        if (rgb == 0x00F000) return 0xFF000000 | java.awt.Color.HSBtoRGB(System.currentTimeMillis() % 4000 / 4000f, 0.75f, 1f);
        return 0xFF000000 | (rgb == 0x00F010 ? 0xC2183C : rgb);
    }

    public static boolean draw(SubmitCustomGeometryEvent event) {
        if (!Store.state.ownHud) return false;
        List<MarkerInfo> markers = Models.Marker.getAllMarkers().toList();
        if (markers.isEmpty()) return true;
        var eye = event.getCameraRenderState().pos;
        double view = McUtils.options().renderDistance().get() * 16;
        float time = Math.floorMod(event.getLevelRenderState().gameTime, 40L)
                + McUtils.mc().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var pose = event.getPoseStack();
        for (MarkerInfo m : markers) {
            var to = m.location();
            if (to == null) continue;
            double dx = to.x() - eye.x();
            double dz = to.z() - eye.z();
            double far = Math.sqrt(dx * dx + dz * dz);
            int alpha = (int) (255 * Math.max(0, Math.min(1, (far - 2) / (NEAR - 2))));
            if (alpha == 0) continue;
            // Weiter weg als die Sichtweite: auf ihren Rand holen, damit die Richtung sichtbar bleibt
            double pull = far > view ? view / far : 1;
            pose.pushPose();
            pose.translate(dx * pull, to.y() - eye.y(), dz * pull);
            CustomBeaconRenderer.submitBeaconBeam(pose, event.getSubmitNodeCollector(), TEXTURE, time, 1f, 0, 2048,
                    Ui.alpha(color(m), alpha), 0.14f, 0.24f);
            pose.popPose();
        }
        return true;
    }
}
