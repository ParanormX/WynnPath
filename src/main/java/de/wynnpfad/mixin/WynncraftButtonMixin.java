package de.wynnpfad.mixin;

import com.wynntils.utils.render.Texture;
import net.minecraft.resources.Identifier;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Liest das Wynncraft-Symbol beim Zeichnen frisch, statt das beim Start zwischengespeicherte BUTTON_ICON zu nutzen. */
@Mixin(targets = "com.wynntils.features.ui.WynncraftButtonFeature$WynncraftButton")
public abstract class WynncraftButtonMixin {
    @Redirect(method = "renderContents(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", require = 0,
            at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
                    target = "Lcom/wynntils/features/ui/WynncraftButtonFeature$WynncraftButton;BUTTON_ICON:Lnet/minecraft/resources/Identifier;"))
    private Identifier wynnpfad$buttonIcon() {
        return Texture.WYNNCRAFT_ICON.identifier();
    }
}
