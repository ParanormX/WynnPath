package de.wynnpfad.mixin;

import com.wynntils.utils.render.Texture;
import de.wynnpfad.Skin;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Unsere Bilder für Fenster, Knöpfe, Balken und Symbole von Wynntils. */
@Mixin(value = Texture.class, remap = false)
public abstract class SkinMixin {
    @Inject(method = "identifier", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$mine(CallbackInfoReturnable<Identifier> info) {
        Identifier mine = Skin.of((Texture) (Object) this);
        if (mine != null) info.setReturnValue(mine);
    }
}
