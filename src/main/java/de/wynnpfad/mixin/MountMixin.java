package de.wynnpfad.mixin;

import com.mojang.blaze3d.platform.Window;
import com.wynntils.core.consumers.overlays.Overlay;
import com.wynntils.overlays.MountTraitsOverlay;
import de.wynnpfad.Plates;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unsere Balken für Energie und Robustheit des Reittiers. */
@Mixin(value = MountTraitsOverlay.class, remap = false)
public abstract class MountMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$draw(GuiGraphics g, DeltaTracker deltaTracker, Window window, CallbackInfo info) {
        Overlay me = (Overlay) (Object) this;
        if (Plates.mount(g, me.getRenderX(), me.getRenderY())) info.cancel();
    }
}
