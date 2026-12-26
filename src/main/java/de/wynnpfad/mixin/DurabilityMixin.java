package de.wynnpfad.mixin;

import com.wynntils.features.inventory.DurabilityOverlayFeature;
import de.wynnpfad.Skin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unsere Haltbarkeits-Kästchen. */
@Mixin(value = DurabilityOverlayFeature.class, remap = false)
public abstract class DurabilityMixin {
    @Inject(method = "drawDurability", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$draw(GuiGraphicsExtractor g, ItemStack stack, int x, int y, CallbackInfo info) {
        if (Skin.durability(g, stack, x, y)) info.cancel();
    }
}
