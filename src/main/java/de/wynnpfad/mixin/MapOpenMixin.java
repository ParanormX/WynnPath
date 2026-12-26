package de.wynnpfad.mixin;

import com.wynntils.screens.maps.MainMapScreen;
import de.wynnpfad.MapScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** „Auf der Karte zeigen“ öffnet unsere Karte an der Stelle, solange die Option an ist. */
@Mixin(value = MainMapScreen.class, remap = false)
public abstract class MapOpenMixin {
    @Inject(method = "create(FF)Lnet/minecraft/client/gui/screens/Screen;", at = @At("HEAD"), cancellable = true, require = 0)
    private static void wynnpfad$show(float x, float z, CallbackInfoReturnable<Screen> info) {
        Screen mine = MapScreen.at(x, z);
        if (mine != null) info.setReturnValue(mine);
    }
}
