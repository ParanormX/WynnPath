package de.wynnpfad.mixin;

import com.mojang.blaze3d.platform.Window;
import com.wynntils.core.consumers.overlays.Overlay;
import com.wynntils.overlays.minimap.CoordinatesOverlay;
import de.wynnpfad.TopBar;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unser Kompass am Platz der Koordinaten-Anzeige von Wynntils. */
@Mixin(value = CoordinatesOverlay.class, remap = false)
public abstract class CompassMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$draw(GuiGraphics g, DeltaTracker deltaTracker, Window window, CallbackInfo info) {
        Overlay me = (Overlay) (Object) this;
        if (TopBar.compass(g, me.getRenderX(), me.getRenderY(), me.getWidth(), me.getHeight())) info.cancel();
    }
}
