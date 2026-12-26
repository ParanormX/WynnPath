package de.wynnpfad.mixin;

import com.wynntils.services.map.pois.IconPoi;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.Texture;
import de.wynnpfad.Waypoint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Zeichnet auf den Karten anstelle des Platzhalters den Wegstern. */
@Mixin(value = IconPoi.class, remap = false)
public abstract class IconPoiMixin {
    @Redirect(method = {"renderAt", "getWidth", "getHeight"}, require = 0,
            at = @At(value = "INVOKE", target = "Lcom/wynntils/utils/render/Texture;width()I"))
    private int wynnpfad$width(Texture texture) {
        return Waypoint.width(texture);
    }

    @Redirect(method = {"renderAt", "getWidth", "getHeight"}, require = 0,
            at = @At(value = "INVOKE", target = "Lcom/wynntils/utils/render/Texture;height()I"))
    private int wynnpfad$height(Texture texture) {
        return Waypoint.height(texture);
    }

    @Redirect(method = "renderAt", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/wynntils/utils/render/RenderUtils;drawScalingTexturedRect("
                    + "Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lcom/wynntils/utils/render/Texture;"
                    + "Lcom/wynntils/utils/colors/CustomColor;FFFF)V"))
    private void wynnpfad$draw(GuiGraphicsExtractor g, Texture texture, CustomColor color, float x, float y,
                               float width, float height) {
        Waypoint.draw(g, texture, color, x, y, width, height);
    }
}
