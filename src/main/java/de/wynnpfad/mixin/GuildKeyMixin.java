package de.wynnpfad.mixin;

import com.wynntils.features.map.GuildMapFeature;
import de.wynnpfad.MapScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Die Taste der Gildenkarte (Standard J) öffnet die WynnPath-Karte in der Gilden-Ansicht. */
@Mixin(value = GuildMapFeature.class, remap = false)
public abstract class GuildKeyMixin {
    @Inject(method = "openGuildMap", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$open(CallbackInfo info) {
        if (MapScreen.openGuild()) info.cancel();
    }
}
