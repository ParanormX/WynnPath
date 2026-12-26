package de.wynnpfad.mixin;

import com.wynntils.features.map.BeaconBeamFeature;
import com.wynntils.mc.event.SubmitCustomGeometryEvent;
import de.wynnpfad.Beams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unsere Lichtsäule an Zielen. */
@Mixin(value = BeaconBeamFeature.class, remap = false)
public abstract class BeamMixin {
    @Inject(method = "onSubmitCustomGeometry", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$draw(SubmitCustomGeometryEvent event, CallbackInfo info) {
        if (Beams.draw(event)) info.cancel();
    }
}
