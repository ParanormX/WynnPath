package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Vorschläge zum Anklicken und Texte zum Teilen. Ein Klick legt den Text nur ins Chatfeld; abgeschickt wird er vom
 * Spieler mit Enter. Copyright (c) 2026 WynnPath.
 */
public final class Suggest {
    private static final Pattern ASKED = Pattern.compile("\\bbombs?\\b.*\\?", Pattern.CASE_INSENSITIVE);
    private static long askedAt;
    private static long endedAt;

    private Suggest() {}

    /** Fragt die Zeile nach Bomben? */
    public static boolean asks(String line) {
        return ASKED.matcher(line).find();
    }

    /** „Bombs WC12: Combat XP 12m, Loot 5m“; leer, wenn nichts läuft. Englisch, weil es andere lesen. */
    public static String bombs(List<Bombs.Bomb> list, long now) {
        StringBuilder out = new StringBuilder();
        String world = null;
        for (Bombs.Bomb b : list) {
            if (!b.world().equals(world)) {
                out.append(out.isEmpty() ? "Bombs " : " | ").append(b.world()).append(": ");
                world = b.world();
            } else {
                out.append(", ");
            }
            out.append(b.type()).append(' ').append(b.minutesLeft(now)).append('m');
        }
        return out.length() > 230 ? out.substring(0, 230) : out.toString();
    }

    private static MutableComponent button(String label, String fill) {
        return Component.literal(" [" + label + "]").withStyle(s -> s.withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent.SuggestCommand(fill)).withHoverEvent(new HoverEvent.ShowText(
                        Component.literal(Lang.t("Puts the text into the chat box. You send it with Enter.",
                                "Legt den Text ins Chatfeld. Abschicken musst du mit Enter.")))));
    }

    private static void line(String text, MutableComponent... buttons) {
        MutableComponent out = Component.literal("§6[WynnPath] §f" + text);
        for (MutableComponent b : buttons) out.append(b);
        McUtils.sendMessageToClient(out);
    }

    /** Jemand fragt im Gilden- oder Party-Chat nach Bomben. */
    static void asked(boolean guild) {
        long now = System.currentTimeMillis();
        String text = bombs(Bombs.active(now), now);
        if (text.isEmpty() || now - askedAt < 60_000) return;
        askedAt = now;
        line(Lang.t("Share the running bombs?", "Laufende Bomben teilen?"), button(guild ? Lang.t("Guild", "Gilde") : "Party",
                (guild ? "/g " : "/p ") + text));
    }

    /** Die eigene Bombe ist abgelaufen. */
    static void ended(String type) {
        long now = System.currentTimeMillis();
        if (!Store.state.bombAgain || now - endedAt < 10_000) return;
        endedAt = now;
        line(Lang.t("Your bomb has ended: ", "Deine Bombe ist abgelaufen: ") + type, button(Lang.t("Open the shop", "Shop öffnen"), "/use"));
    }

    /** Öffnet das Chatfeld mit fertigem Text. */
    static void compose(String text) {
        McUtils.setScreen(new ChatScreen(text.length() > 256 ? text.substring(0, 256) : text, false));
    }

    static String channel(String text, boolean guild) {
        return (guild ? "/g " : "/p ").toLowerCase(Locale.ROOT) + text;
    }
}
