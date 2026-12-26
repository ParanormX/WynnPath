package de.wynnpfad.mixin;

import de.wynnpfad.View;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zeigt auf Wunsch das eigene Namensschild in der Außenansicht. */
@Mixin(value = AvatarRenderer.class, remap = false)
public abstract class OwnNameMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void wynnpfad$name(Avatar avatar, double distance, CallbackInfoReturnable<Boolean> info) {
        if (!info.getReturnValue() && View.ownName(avatar)) info.setReturnValue(true);
    }
}
