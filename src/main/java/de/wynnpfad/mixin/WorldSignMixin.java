package de.wynnpfad.mixin;

import com.mojang.blaze3d.platform.Window;
import com.wynntils.core.components.Models;
import com.wynntils.core.persisted.config.Config;
import com.wynntils.features.map.WorldWaypointDistanceFeature;
import com.wynntils.mc.event.RenderEvent;
import com.wynntils.utils.type.RenderElementType;
import de.wynnpfad.WorldSigns;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Zeichnet alle Ziele in der Welt (Quests, Wegpunkte, Angriffe) mit unseren Schildern statt mit denen von Wynntils. */
@Mixin(value = WorldWaypointDistanceFeature.class, remap = false)
public abstract class WorldSignMixin {
    @Shadow
    @Final
    private List<?> renderedMarkers;

    @Shadow
    @Final
    private Config<Integer> maxWaypointTextDistance;

    @Shadow
    @Final
    private Config<Float> scale;

    @Shadow
    private Vec2 getBoundingIntersectPoint(Vec3 position, Window window) {
        throw new AssertionError();
    }

    @Inject(method = "onRenderGuiPost", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$draw(RenderEvent.Pre event, CallbackInfo info) {
        if (!WorldSigns.on()) return;
        info.cancel();
        if (event.getType() != RenderElementType.HOTBAR || Models.Cutscene.isCutsceneActive()) return;
        for (Object marker : renderedMarkers) {
            WorldSigns.draw(event.getGuiGraphics(), marker, event.getWindow(), maxWaypointTextDistance.get(), scale.get(),
                    at -> getBoundingIntersectPoint(at, event.getWindow()));
        }
    }
}
