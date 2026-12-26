package de.wynnpfad.mixin;

import de.wynnpfad.View;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Liest die Spielzeit des Servers mit, für die Anzeige „TPS“. */
@Mixin(value = ClientPacketListener.class, remap = false)
public abstract class TimeMixin {
    @Inject(method = "handleSetTime", at = @At("TAIL"), require = 0)
    private void wynnpfad$time(ClientboundSetTimePacket packet, CallbackInfo info) {
        View.time(packet.gameTime());
    }
}
