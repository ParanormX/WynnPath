package de.wynnpfad.mixin;

import com.wynntils.features.inventory.ItemHighlightFeature;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.RenderUtils;
import com.wynntils.utils.render.Texture;
import de.wynnpfad.Skin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Unsere Kachel hinter Items mit Seltenheit; Wynntils setzt sein Bild 8 Pixel nach oben und links versetzt an. */
@Mixin(value = ItemHighlightFeature.class, remap = false)
public abstract class ItemBackMixin {
    @Redirect(method = {"onRenderSlot", "onRenderHotbarSlot"}, require = 0,
            at = @At(value = "INVOKE", target = "Lcom/wynntils/utils/render/RenderUtils;drawSprite("
                    + "Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lcom/wynntils/utils/render/Texture;"
                    + "Lcom/wynntils/utils/colors/CustomColor;FF)V"))
    private void wynnpfad$back(GuiGraphicsExtractor g, Texture texture, CustomColor color, float x, float y) {
        boolean held = texture == Texture.HOTBAR_SELECTED_HIGHLIGHT;
        if (!Skin.back(g, color.asInt(), held, Math.round(x) + 8, Math.round(y) + 8)) {
            RenderUtils.drawSprite(g, texture, color, x, y);
        }
    }
}
