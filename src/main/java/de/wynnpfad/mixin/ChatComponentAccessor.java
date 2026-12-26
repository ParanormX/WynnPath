package de.wynnpfad.mixin;

import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** Remap-sicherer Zugriff auf ChatComponent für das Stapeln gleicher Chatzeilen. */
@Mixin(ChatComponent.class)
public interface ChatComponentAccessor {
    @Accessor("allMessages")
    List<GuiMessage> wynnpfad$allMessages();

    @Invoker("refreshTrimmedMessages")
    void wynnpfad$refreshTrimmedMessages();
}
