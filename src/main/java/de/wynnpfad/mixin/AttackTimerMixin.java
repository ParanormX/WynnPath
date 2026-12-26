package de.wynnpfad.mixin;

import com.wynntils.overlays.TerritoryAttackTimerOverlay;
import com.wynntils.utils.render.FontRenderer;
import com.wynntils.utils.render.TextRenderTask;
import com.wynntils.utils.render.type.HorizontalAlignment;
import com.wynntils.utils.render.type.VerticalAlignment;
import de.wynnpfad.Plates;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/** Angriffs-Uhren der Gilde als unsere Schilder. Was angezeigt wird und wie lange, entscheidet Wynntils. */
@Mixin(value = TerritoryAttackTimerOverlay.class, remap = false)
public abstract class AttackTimerMixin {
    @Redirect(method = "render", require = 0, at = @At(value = "INVOKE", target = "Lcom/wynntils/utils/render/FontRenderer;"
            + "renderTextsWithAlignment(Lnet/minecraft/client/gui/GuiGraphicsExtractor;FFLjava/util/List;FF"
            + "Lcom/wynntils/utils/render/type/HorizontalAlignment;Lcom/wynntils/utils/render/type/VerticalAlignment;)V"))
    private void wynnpfad$draw(FontRenderer font, GuiGraphicsExtractor g, float x, float y, List<TextRenderTask> texts,
                               float width, float height, HorizontalAlignment across, VerticalAlignment down) {
        if (!Plates.messages(g, x, y, texts, width, height, across, down, 1f)) {
            font.renderTextsWithAlignment(g, x, y, texts, width, height, across, down);
        }
    }
}
