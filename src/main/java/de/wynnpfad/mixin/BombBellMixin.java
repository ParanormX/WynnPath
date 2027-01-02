package de.wynnpfad.mixin;

import com.mojang.blaze3d.platform.Window;
import com.wynntils.core.consumers.overlays.Overlay;
import com.wynntils.core.persisted.config.Config;
import com.wynntils.models.worlds.type.BombSortOrder;
import com.wynntils.models.worlds.type.BombType;
import com.wynntils.overlays.BombBellOverlay;
import de.wynnpfad.Plates;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unsere Bomben-Liste am Platz der Liste von Wynntils, mit denselben Einstellungen. */
@Mixin(value = BombBellOverlay.class, remap = false)
public abstract class BombBellMixin {
    @Shadow
    @Final
    private Config<Float> fontScale;

    @Shadow
    @Final
    private Config<Boolean> groupBombs;

    @Shadow
    @Final
    private Config<Integer> maxBombs;

    @Shadow
    @Final
    private Config<BombSortOrder> sortOrder;

    @Shadow
    @Final
    private Config<Boolean> alwaysShowCurrentWorld;

    @Shadow
    @Final
    private Map<BombType, Supplier<Boolean>> bombTypeMap;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void wynnpfad$draw(GuiGraphics g, DeltaTracker deltaTracker, Window window, CallbackInfo info) {
        if (Plates.bombs(g, (Overlay) (Object) this, fontScale.get(), groupBombs.get(), sortOrder.get(), maxBombs.get(),
                alwaysShowCurrentWorld.get(), bombTypeMap)) info.cancel();
    }
}
