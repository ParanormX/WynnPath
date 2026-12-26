package de.wynnpfad;

import com.wynntils.core.text.StyledText;
import com.wynntils.handlers.chat.event.ChatMessageEvent;
import com.wynntils.handlers.chat.type.RecipientType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ändert Chatzeilen nur in der eigenen Anzeige: Links anklickbar (auch über Zeilenumbrüche hinweg), ||Spoiler||
 * verdeckt, echte Namen statt Spitznamen. Copyright (c) 2026 WynnPath.
 */
public final class ChatEdit {
    /** Link in einer Zeile: Anfang, Ende im Text und die vollständige Adresse ohne Umbrüche. */
    public record Link(int start, int end, String url) {}

    private record Run(String text, Style style) {}

    private static final Pattern URL = Pattern.compile("https?://[!-~]+");
    private static final Pattern REST = Pattern.compile("\\G\\n[^!-~\\n]*([!-~]+)");
    private static final Pattern SPOILER = Pattern.compile("\\|\\|(.+?)\\|\\|", Pattern.DOTALL);
    /** Erst ab dieser Länge bricht der Server mitten im Link um; kürzere passen ganz in eine Zeile. */
    private static final int LONG = 30;

    ChatEdit() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onEdit(ChatMessageEvent.Edit event) {
        if (!Game.playing()) return;
        boolean guild = event.getRecipientType() == RecipientType.GUILD;
        try {
            Component changed = change(event.getMessage().getComponent(), Store.state.chatLinks,
                    Store.state.chatSpoiler && guild, Store.state.chatNick);
            if (changed != null) event.setMessage(StyledText.fromComponent(changed));
        } catch (RuntimeException e) {
            System.err.println("WynnPath: Chatzeile unverändert gelassen: " + e);
        }
    }

    /** Alle Links einer Nachricht. Umbrochene werden nur verbunden, wenn der Link die ganze Zeile füllt. */
    public static List<Link> links(String text) {
        List<Link> out = new ArrayList<>();
        Matcher m = URL.matcher(text);
        int from = 0;
        while (m.find(from)) {
            int end = m.end();
            StringBuilder url = new StringBuilder(m.group());
            int line = text.lastIndexOf('\n', m.start()) + 1;
            boolean alone = Chat.clean(text.substring(line, m.start())).isEmpty();
            int piece = m.group().length();
            Matcher rest = REST.matcher(text);
            while (alone && piece >= LONG && rest.find(end)) {
                url.append(rest.group(1));
                piece = rest.group(1).length();
                end = rest.end();
            }
            from = end;
            while (url.length() > 8 && ".,;:!?)\"'".indexOf(url.charAt(url.length() - 1)) >= 0) {
                url.setLength(url.length() - 1);
                end--;
            }
            out.add(new Link(m.start(), end, url.toString()));
        }
        return out;
    }

    /** Stellen {Anfang, Ende} von ||Spoilern||. */
    public static List<int[]> spoilers(String text) {
        List<int[]> out = new ArrayList<>();
        Matcher m = SPOILER.matcher(text);
        while (m.find()) out.add(new int[]{m.start(), m.end()});
        return out;
    }

    /** Neue Fassung der Nachricht oder null, wenn nichts zu ändern ist. */
    public static Component change(Component message, boolean links, boolean spoiler, boolean nick) {
        List<Run> runs = new ArrayList<>();
        message.visitUnbounded((style, text) -> {
            if (!text.isEmpty()) runs.add(new Run(text, style));
            return Optional.empty();
        }, Style.EMPTY);
        boolean changed = nick && names(runs);
        StringBuilder all = new StringBuilder();
        for (Run r : runs) all.append(r.text);
        String text = all.toString();
        if (links && text.contains("http")) {
            for (Link l : links(text)) changed |= link(runs, l);
        }
        if (spoiler && text.contains("||")) {
            List<int[]> found = spoilers(text);
            // Von hinten, damit die Stellen davor gültig bleiben
            for (int i = found.size() - 1; i >= 0; i--) {
                int[] at = found.get(i);
                String hidden = text.substring(at[0] + 2, at[1] - 2);
                int first = split(runs, at[0]);
                int last = split(runs, at[1]);
                Style style = runs.get(first).style;
                runs.subList(first, last).clear();
                runs.add(first, new Run("▒".repeat(Math.min(12, Math.max(3, hidden.length()))), style.withColor(ChatFormatting.DARK_GRAY)
                        .withClickEvent(null).withHoverEvent(new HoverEvent.ShowText(Component.literal(hidden)))));
                changed = true;
            }
        }
        if (!changed) return null;
        MutableComponent out = Component.empty();
        for (Run r : runs) out.append(Component.literal(r.text).setStyle(r.style));
        return out;
    }

    /** Macht die Stelle anklickbar; ein Klick-Ziel des Servers bleibt. Minecraft fragt vor dem Öffnen nach. */
    private static boolean link(List<Run> runs, Link l) {
        URI uri;
        try {
            uri = URI.create(l.url);
        } catch (IllegalArgumentException e) {
            return false;
        }
        int first = split(runs, l.start);
        int last = split(runs, l.end);
        boolean changed = false;
        for (int i = first; i < last; i++) {
            Run r = runs.get(i);
            if (r.style.getClickEvent() != null) continue;
            runs.set(i, new Run(r.text, r.style.withUnderlined(true).withClickEvent(new ClickEvent.OpenUrl(uri))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal(l.url)))));
            changed = true;
        }
        return changed;
    }

    /** Trennt die Stücke an einer Textstelle und gibt den Index des Stücks zurück, das dort beginnt. */
    private static int split(List<Run> runs, int at) {
        int pos = 0;
        for (int i = 0; i < runs.size(); i++) {
            if (pos == at) return i;
            Run r = runs.get(i);
            if (at < pos + r.text.length()) {
                runs.set(i, new Run(r.text.substring(0, at - pos), r.style));
                runs.add(i + 1, new Run(r.text.substring(at - pos), r.style));
                return i + 1;
            }
            pos += r.text.length();
        }
        return runs.size();
    }

    /** Ersetzt Spitznamen durch den echten Namen, den der Server beim Zeigen nennt. */
    private static boolean names(List<Run> runs) {
        boolean changed = false;
        for (int i = 0; i < runs.size(); i++) {
            HoverEvent hover = runs.get(i).style.getHoverEvent();
            String real = hover instanceof HoverEvent.ShowText t ? ChatNames.realName(t.value().getString()) : null;
            if (real == null) continue;
            int end = i + 1;
            StringBuilder shown = new StringBuilder(runs.get(i).text);
            while (end < runs.size() && hover.equals(runs.get(end).style.getHoverEvent())) shown.append(runs.get(end++).text);
            if (shown.toString().contains(real)) {
                i = end - 1;
                continue;
            }
            Style style = runs.get(i).style;
            runs.subList(i, end).clear();
            runs.add(i, new Run(real, style.withItalic(true)));
            changed = true;
        }
        return changed;
    }
}
