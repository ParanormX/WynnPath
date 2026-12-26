package de.wynnpfad.mixin;

import com.wynntils.overlays.GameNotificationOverlay;
import com.wynntils.overlays.StatusEffectsOverlay;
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

/** Meldungen und Effekte als unsere Schilder. Was angezeigt wird und wie lange, entscheidet Wynntils. */
@Mixin(value = {GameNotificationOverlay.class, StatusEffectsOverlay.class}, remap = false)
public abstract class MessagesMixin {
    @Redirect(method = "render", require = 0, at = @At(value = "INVOKE", target = "Lcom/wynntils/utils/render/FontRenderer;"
            + "renderTextsWithAlignment(Lnet/minecraft/client/gui/GuiGraphicsExtractor;FFLjava/util/List;FF"
            + "Lcom/wynntils/utils/render/type/HorizontalAlignment;Lcom/wynntils/utils/render/type/VerticalAlignment;F)V"))
    private void wynnpfad$draw(FontRenderer font, GuiGraphicsExtractor g, float x, float y, List<TextRenderTask> texts,
                               float width, float height, HorizontalAlignment across, VerticalAlignment down, float scale) {
        if (!Plates.messages(g, x, y, texts, width, height, across, down, scale)) {
            font.renderTextsWithAlignment(g, x, y, texts, width, height, across, down, scale);
        }
    }
}
