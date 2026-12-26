package de.wynnpfad.mixin;

import com.wynntils.core.consumers.overlays.Overlay;
import com.wynntils.core.consumers.overlays.TextOverlay;
import com.wynntils.core.persisted.config.Config;
import com.wynntils.core.text.StyledText;
import com.wynntils.utils.colors.CustomColor;
import de.wynnpfad.Plates;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Alle Textanzeigen von Wynntils (Lootrun, Raid, Turm, Stoppuhr, Infoboxen) auf unserem Schild. */
@Mixin(value = TextOverlay.class, remap = false)
public abstract class TextPlateMixin {
    @Shadow
    @Final
    protected Config<Boolean> fitText;

    @Shadow
    protected abstract CustomColor getRenderColor();

    @Inject(method = "renderTemplate", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$draw(GuiGraphicsExtractor g, StyledText[] lines, float scale, CallbackInfo info) {
        if (Plates.lines(g, (Overlay) (Object) this, lines, scale, fitText.get(), getRenderColor().asInt())) info.cancel();
    }
}
