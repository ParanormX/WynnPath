package de.wynnpfad.mixin;

import com.wynntils.features.map.WorldWaypointDistanceFeature;
import com.wynntils.utils.render.Texture;
import de.wynnpfad.Waypoint;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Zeichnet in der Welt anstelle des Platzhalters den Wegstern. */
@Mixin(value = WorldWaypointDistanceFeature.class, remap = false)
public abstract class WorldMarkerMixin {
    @Redirect(method = "onRenderGuiPost", require = 0,
            at = @At(value = "INVOKE",
                    target = "Lcom/wynntils/utils/render/Texture;identifier()Lnet/minecraft/resources/Identifier;"))
    private Identifier wynnpfad$identifier(Texture texture) {
        return Waypoint.identifier(texture);
    }

    @Redirect(method = "onRenderGuiPost", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/wynntils/utils/render/Texture;width()I"))
    private int wynnpfad$width(Texture texture) {
        return Waypoint.width(texture);
    }

    @Redirect(method = "onRenderGuiPost", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/wynntils/utils/render/Texture;height()I"))
    private int wynnpfad$height(Texture texture) {
        return Waypoint.height(texture);
    }
}
