package de.wynnpfad.mixin;

import com.wynntils.features.map.MainMapFeature;
import de.wynnpfad.MapScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Die Kartentaste von Wynntils (Standard M) öffnet die WynnPath-Karte, solange die Option an ist. */
@Mixin(value = MainMapFeature.class, remap = false)
public abstract class MapKeyMixin {
    @Inject(method = "openMainMap", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$open(CallbackInfo info) {
        if (MapScreen.openInstead()) info.cancel();
    }
}
