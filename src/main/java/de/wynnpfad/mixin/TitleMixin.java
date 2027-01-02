package de.wynnpfad.mixin;

import de.wynnpfad.Title;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Eigenes Hintergrundbild in den Menüs außerhalb einer Welt. */
@Mixin(Screen.class)
public abstract class TitleMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderPanorama(Lnet/minecraft/client/gui/GuiGraphics;F)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$title(GuiGraphics g, float partialTick, CallbackInfo info) {
        if (Title.draw(g, width, height)) info.cancel();
    }
}
