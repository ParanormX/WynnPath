package de.wynnpfad.mixin;

import com.mojang.blaze3d.platform.Window;
import com.wynntils.core.consumers.overlays.Overlay;
import com.wynntils.core.persisted.config.Config;
import com.wynntils.overlays.minimap.MinimapOverlay;
import de.wynnpfad.MiniMap;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zeichnet am Platz der Minimap von Wynntils unsere kleine Karte. Platz, Größe, Zoom-Tasten, Drehen und wann sie
 * überhaupt sichtbar ist, bleiben so, wie der Spieler es in Wynntils eingestellt hat.
 */
@Mixin(value = MinimapOverlay.class, remap = false)
public abstract class MiniMapMixin {
    @Shadow
    @Final
    private Config<Float> zoomLevel;

    @Shadow
    @Final
    private Config<Boolean> followPlayerRotation;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$draw(GuiGraphics g, DeltaTracker deltaTracker, Window window, CallbackInfo info) {
        Overlay me = (Overlay) (Object) this;
        if (MiniMap.draw(g, me.getRenderX(), me.getRenderY(), me.getWidth(), me.getHeight(), zoomLevel.get(),
                followPlayerRotation.get())) info.cancel();
    }
}
