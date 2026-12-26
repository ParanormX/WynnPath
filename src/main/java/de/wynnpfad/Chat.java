package de.wynnpfad;

import com.wynntils.handlers.chat.event.ChatMessageEvent;
import com.wynntils.handlers.chat.type.RecipientType;
import com.wynntils.utils.mc.McUtils;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Chat-Werkzeuge: Ton bei eigenem Namen, Stichwort oder Privatnachricht, Zeilen mit unerwünschten Wörtern und
 * Wiederholungen ausblenden, durchsuchbarer Verlauf. Arbeitet nur mit Zeilen, die ohnehin im eigenen Chat
 * ankommen; schreibt nichts, klickt nichts. Copyright (c) 2026 WynnPath.
 */
public final class Chat {
    /** Eine Zeile im Verlauf. */
    public record Line(String text, RecipientType type, long at) {}

    private static final int KEEP = 400;
    private static final long REPEAT_MS = 30_000;

    private static long lastPing;
    private static final Map<String, List<String>> WORDS = new HashMap<>();
    private static final Deque<Line> LOG = new ArrayDeque<>();
    private static final Map<String, Long> RECENT = new HashMap<>();
    static int hidden;

    Chat() {}

    static void register() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) feed(message.getString());
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> feed(message.getString()));
    }

    /** Bomben- und Annihilation-Uhr füttern (doppelte Meldungen stören dort nicht). */
    private static void feed(String raw) {
        if (!Game.playing() || McUtils.player() == null) return;
        long at = System.currentTimeMillis();
        String world = Bombs.world();
        Bombs.own = McUtils.player().getName().getString();
        for (String part : raw.split("\\\\n|\n")) Bombs.feed(clean(part), at, world);
        String whole = clean(String.join(" ", raw.split("\\\\n|\n"))).replaceAll("\\s+", " ");
        Bombs.feed(whole, at, world);
        Anni.feed(whole, at);
        Trades.feed(whole, at);
    }

    /** Jede Zeile des Servers mit ihrer Art, so wie Wynntils sie erkennt. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onMessage(ChatMessageEvent.Match event) {
        if (!Game.playing() || McUtils.player() == null) return;
        String raw = event.getMessage().getStringWithoutFormatting();
        feed(raw);
        String line = clean(raw).replaceAll("\\s+", " ");
        if (line.isBlank()) return;
        long now = System.currentTimeMillis();
        boolean hide = hides(line, words(Store.state.chatHide));
        if (!hide && Store.state.chatStack) {
            int times = times(line, now, Store.state.chatStackMin * 60_000L);
            if (times > 1 && stack(line, times)) {
                event.cancelChat();
                return;
            }
        } else if (!hide && Store.state.chatRepeat) {
            hide = repeated(line, now);
        }
        LOG.addLast(new Line(line, event.getRecipientType(), now));
        while (LOG.size() > KEEP) LOG.removeFirst();
        if (hide) {
            hidden++;
            event.cancelChat();
            return;
        }
        String self = McUtils.player().getName().getString();
        boolean guild = event.getRecipientType() == RecipientType.GUILD;
        if (Store.state.bombAsk && (guild || event.getRecipientType() == RecipientType.PARTY) && !own(line, self) && Suggest.asks(line)) {
            McUtils.mc().execute(() -> Suggest.asked(guild));
        }
        boolean direct = Store.state.chatPrivate && event.getRecipientType() == RecipientType.PRIVATE
                && !own(line, self);
        String hit = match(line, self, Store.state.chatName, keys(Store.state.chatWords));
        if (hit != null && Store.state.noticeWords) {
            Notice.show(hit.equals(self) ? Lang.t("Your name", "Dein Name") : label(Store.state.chatWords, hit), line,
                    Notice.chosenColor());
        }
        if (hit == null && !direct || now - lastPing < 1500) return;
        lastPing = now;
        if (hit != null) Notice.sound(Store.state.noticeSound);
        else McUtils.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.2f, 0.6f));
    }

    /** Stichworte ohne ihren Anzeigetext: aus „raid=Raid geht los“ wird „raid“. */
    public static List<String> keys(String source) {
        return words(source).stream().map(w -> w.contains("=") ? w.substring(0, w.indexOf('=')).trim() : w)
                .filter(w -> w.length() >= 2).toList();
    }

    /** Text der Einblendung zu einem Stichwort: der selbst gewählte hinter „=“, sonst das Stichwort. */
    public static String label(String source, String key) {
        for (String w : source.split(",")) {
            int cut = w.indexOf('=');
            if (cut > 0 && w.substring(0, cut).trim().equalsIgnoreCase(key) && !w.substring(cut + 1).isBlank()) {
                return w.substring(cut + 1).trim();
            }
        }
        return key;
    }

    /** Eigene Privatnachricht? Dann steht der eigene Name als Erster in der Zeile. */
    public static boolean own(String line, String self) {
        String head = line.toLowerCase(Locale.ROOT);
        String me = self.toLowerCase(Locale.ROOT);
        int at = head.indexOf(me);
        return at >= 0 && head.substring(0, at).replaceAll("[^a-z0-9_]", "").isEmpty();
    }

    /** Enthält die Zeile eins der Wörter? */
    public static boolean hides(String line, List<String> words) {
        if (words.isEmpty()) return false;
        String lower = line.toLowerCase(Locale.ROOT);
        for (String w : words) if (lower.contains(w)) return true;
        return false;
    }

    /** Genau dieselbe Zeile schon in den letzten 30 Sekunden? */
    public static boolean repeated(String line, long now) {
        if (RECENT.size() > 200) RECENT.values().removeIf(t -> now - t > REPEAT_MS);
        Long before = RECENT.put(line, now);
        return before != null && now - before < REPEAT_MS;
    }

    private static final Map<String, long[]> TIMES = new HashMap<>();

    /** Wie oft diese Zeile schon kam, ohne längere Pause als das Zeitfenster; die erste zählt 1. */
    public static int times(String line, long now, long window) {
        if (TIMES.size() > 200) TIMES.values().removeIf(t -> now - t[1] > window);
        long[] seen = TIMES.computeIfAbsent(line, l -> new long[2]);
        seen[0] = now - seen[1] > window ? 1 : seen[0] + 1;
        seen[1] = now;
        return (int) seen[0];
    }

    private static java.lang.reflect.Field shown;
    private static java.lang.reflect.Method refresh;
    private static final Pattern COUNTED = Pattern.compile(" \\(×\\d+\\)$");

    /** Holt die frühere gleiche Zeile nach unten und hängt den Zähler an. Falsch = Zeile nicht gefunden. */
    @SuppressWarnings("unchecked")
    private static boolean stack(String line, int times) {
        try {
            var chat = McUtils.mc().gui.hud.getChat();
            if (shown == null || refresh == null) {
                shown = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
                refresh = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredMethod("refreshTrimmedMessages");
                shown.setAccessible(true);
                refresh.setAccessible(true);
            }
            List<GuiMessage> all = (List<GuiMessage>) shown.get(chat);
            for (int i = 0; i < all.size() && i < 100; i++) {
                GuiMessage old = all.get(i);
                String text = clean(old.content().getString()).replaceAll("\\s+", " ");
                boolean counted = COUNTED.matcher(text).find();
                if (!COUNTED.matcher(text).replaceFirst("").equals(line)) continue;
                Component base = counted && old.content().getSiblings().size() == 2 ? old.content().getSiblings().get(0) : old.content();
                Component now = Component.empty().append(base).append(Component.literal(" §7(×" + times + ")"));
                all.remove(i);
                all.add(0, new GuiMessage(McUtils.mc().gui.hud.getGuiTicks(), now, old.signature(), old.source(), old.tag()));
                refresh.invoke(chat);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.err.println("WynnPath: Chatzeilen nicht stapelbar: " + e);
        }
        return false;
    }

    /** Die ganze Nachricht zu einem Stück einer umgebrochenen Chatzeile; sonst das Stück selbst. */
    static String whole(String part) {
        String p = clean(part).replaceAll("\\s+", " ");
        if (p.length() < 3) return p;
        for (var it = LOG.descendingIterator(); it.hasNext(); ) {
            Line l = it.next();
            if (l.text().contains(p)) return l.text();
        }
        return p;
    }

    /** Verlauf, neueste Zeile zuerst, gefiltert. */
    static List<Line> log(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Line> out = new ArrayList<>();
        for (var it = LOG.descendingIterator(); it.hasNext(); ) {
            Line l = it.next();
            if (q.isEmpty() || l.text().toLowerCase(Locale.ROOT).contains(q)) out.add(l);
        }
        return out;
    }

    /**
     * Welches Stichwort trifft? null = keins. Der eigene Name zählt nicht, wenn er vor dem ersten Doppelpunkt
     * steht (dann ist es die eigene Nachricht).
     */
    public static String match(String line, String self, boolean nameOn, List<String> keys) {
        String lower = line.toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        String body = colon >= 0 ? lower.substring(colon + 1) : lower;
        String head = colon >= 0 ? lower.substring(0, colon) : "";
        if (self != null && !self.isEmpty()) {
            String me = self.toLowerCase(Locale.ROOT);
            if (head.contains(me)) return null; // eigene Zeile
            if (nameOn && body.contains(me)) return self;
        }
        for (String k : keys) {
            if (!k.isEmpty() && body.contains(k)) return k;
        }
        return null;
    }

    /** Komma-getrennte Wörter, klein geschrieben, mindestens 2 Zeichen; je Text nur einmal zerlegt. */
    public static List<String> words(String source) {
        if (source == null || source.isBlank()) return List.of();
        if (WORDS.size() > 50) WORDS.clear();
        return WORDS.computeIfAbsent(source, src -> {
            List<String> out = new ArrayList<>();
            for (String w : src.split(",")) {
                String t = w.trim().toLowerCase(Locale.ROOT);
                if (t.length() >= 2) out.add(t);
            }
            return out;
        });
    }

    /** Farbcodes und Wynncraft-Schriftzeichen (private Unicode-Bereiche) entfernen. */
    public static String clean(String s) {
        return s.replaceAll("§.", "").replaceAll("[\\uE000-\\uF8FF]|[\\uDB80-\\uDBFF][\\uDC00-\\uDFFF]", "").trim();
    }
}
