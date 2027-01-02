package de.wynnpfad.mixin;

import com.mojang.blaze3d.platform.Window;
import com.wynntils.core.consumers.overlays.Overlay;
import com.wynntils.models.abilities.type.AbilityCooldown;
import de.wynnpfad.Plates;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unsere Kachel für eine Abklingzeit. */
@Mixin(targets = "com.wynntils.overlays.AbilityCooldownsOverlay$AbilityCooldownOverlay", remap = false)
public abstract class CooldownMixin {
    @Shadow
    @Final
    private AbilityCooldown cooldown;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$draw(GuiGraphics g, DeltaTracker deltaTracker, Window window, CallbackInfo info) {
        Overlay me = (Overlay) (Object) this;
        if (Plates.cooldown(g, cooldown, me.getRenderX(), me.getRenderY())) info.cancel();
    }
}
