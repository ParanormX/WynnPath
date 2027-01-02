package de.wynnpfad.mixin;

import com.wynntils.features.players.CustomNametagRendererFeature;
import de.wynnpfad.Store;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Vor Spielernamen eine schlichte Raute statt des Logos; sie sagt dasselbe: Dieser Spieler nutzt Wynntils. */
@Mixin(value = CustomNametagRendererFeature.class, remap = false)
public abstract class NameTagMixin {
    @Redirect(method = "addAccountTypeNametag", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)"
                    + "Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent wynnpfad$sign(String text) {
        return Component.literal(Store.state.ownIcons ? "◆" : text);
    }

    @Redirect(method = "addAccountTypeNametag", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/Style;withFont("
                    + "Lnet/minecraft/network/chat/FontDescription;)Lnet/minecraft/network/chat/Style;"))
    private Style wynnpfad$font(Style style, FontDescription font) {
        return Store.state.ownIcons ? style : style.withFont(font);
    }
}
