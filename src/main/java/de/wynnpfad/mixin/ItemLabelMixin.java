package de.wynnpfad.mixin;

import com.wynntils.features.inventory.ItemTextOverlayFeature;
import com.wynntils.utils.render.FontRenderer;
import com.wynntils.utils.render.TextRenderTask;
import de.wynnpfad.Skin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Unser Schildchen für die Kurztexte auf Items. */
@Mixin(value = ItemTextOverlayFeature.class, remap = false)
public abstract class ItemLabelMixin {
    @Redirect(method = "drawTextOverlay", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/wynntils/utils/render/FontRenderer;renderText("
                    + "Lnet/minecraft/client/gui/GuiGraphicsExtractor;FFLcom/wynntils/utils/render/TextRenderTask;)V"))
    private void wynnpfad$label(FontRenderer font, GuiGraphicsExtractor g, float x, float y, TextRenderTask task) {
        if (!Skin.label(font, g, x, y, task)) font.renderText(g, x, y, task);
    }
}
