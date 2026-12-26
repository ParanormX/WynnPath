package de.wynnpfad.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Remap-sicherer Zugriff auf die Position des Inventar-/Lagerfensters. */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
    @Accessor("leftPos")
    int wynnpfad$leftPos();

    @Accessor("topPos")
    int wynnpfad$topPos();
}
