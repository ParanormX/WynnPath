package de.wynnpfad.mixin;

import com.wynntils.services.map.pois.WaypointPoi;
import com.wynntils.utils.render.Texture;
import de.wynnpfad.Waypoint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Karte und Minimap: unser Wegpunkt bekommt den Platzhalter, andere bleiben wie sie sind. */
@Mixin(value = WaypointPoi.class, remap = false)
public abstract class WaypointPoiMixin {
    @Inject(method = "getIcon", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$icon(CallbackInfoReturnable<Texture> info) {
        if (Waypoint.isOurs(((WaypointPoi) (Object) this).getName())) info.setReturnValue(Waypoint.PLACEHOLDER);
    }
}
