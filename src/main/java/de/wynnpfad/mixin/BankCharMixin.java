package de.wynnpfad.mixin;

import de.wynnpfad.BankView;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leitet Zeicheneingaben in Lagerfenstern an das Suchfeld der Bank-Übersicht weiter. */
@Mixin(KeyboardHandler.class)
public abstract class BankCharMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "charTyped(JLnet/minecraft/client/input/CharacterEvent;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$charTyped(long window, CharacterEvent event, CallbackInfo info) {
        if (window == minecraft.getWindow().handle()
                && minecraft.screen instanceof AbstractContainerScreen<?>
                && BankView.type(event)) {
            info.cancel();
        }
    }
}
