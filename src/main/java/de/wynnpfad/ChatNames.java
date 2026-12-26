package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rechtsklick auf einen Spielernamen im offenen Chat öffnet dessen Akte. Der Linksklick bleibt unberührt, damit die
 * Klick-Funktionen des Servers weiter gehen. Copyright (c) 2026 WynnPath.
 */
public final class ChatNames {
    /** Der Server nennt zu einem Spitznamen beim Zeigen den echten Namen. */
    private static final Pattern REAL = Pattern.compile("real (?:user)?name is\\s+([A-Za-z0-9_]{3,16})");
    private static final Pattern GUILD = Pattern.compile("\\[([A-Za-z]{3,4})\\]");
    private static final Pattern WORLD = Pattern.compile("[A-Z]{2}\\d{1,3}");

    private ChatNames() {}

    /** Wahr = der Klick war ein Name und ist verbraucht. */
    static boolean press(MouseButtonEvent event) {
        if (!event.isRightMouse() || !Game.playing()) return false;
        try {
            var mc = McUtils.mc();
            Finder finder = new Finder(mc.font, event.x(), event.y());
            mc.gui.hud.getChat().captureClickableText(finder, mc.getWindow().getGuiScaledHeight(),
                    mc.gui.hud.getGuiTicks(), ChatComponent.DisplayMode.FOREGROUND);
            if (finder.index < 0) return false;
            String whole = Chat.whole(finder.line);
            Sheet build = Sheet.fromCode(whole);
            if (build != null) {
                if (EditorScreen.add(build)) McUtils.setScreen(new EditorScreen(null));
                return true;
            }
            if (Store.state.chatRecord) {
                String guild = guild(finder.line, finder.index);
                if (guild != null) {
                    HubScreen.openGuild(guild);
                    return true;
                }
                String name = real(finder.style);
                if (name == null) name = at(finder.line, finder.index, party());
                if (name != null) {
                    HubScreen.openRecord(name);
                    return true;
                }
            }
            if (!Store.state.chatCopy || whole.isBlank()) return false;
            mc.keyboardHandler.setClipboard(whole);
            Game.say(Lang.t("Message copied.", "Nachricht kopiert."));
            return true;
        } catch (RuntimeException e) {
            System.err.println("WynnPath: Name im Chat nicht lesbar: " + e);
            return false;
        }
    }

    private static List<String> party() {
        return Models.Party.isInParty() ? Models.Party.getPartyMembers() : List.of();
    }

    /** Echter Name aus dem Zeige-Text eines Spitznamens oder null. */
    private static String real(Style style) {
        return style != null && style.getHoverEvent() instanceof HoverEvent.ShowText text
                ? realName(text.value().getString()) : null;
    }

    public static String realName(String hover) {
        Matcher m = REAL.matcher(hover.replaceAll("§.", "").replaceAll("\\s+", " "));
        return m.find() ? m.group(1) : null;
    }

    /**
     * Der Spielername an einer Stelle der Zeile oder null. Namen stehen vor dem ersten Doppelpunkt („Name: Text“,
     * „Name shouts: Text“); dahinter zählen nur bekannte Namen (Party), sonst würde jedes Wort nachgeschlagen.
     */
    public static String at(String line, int index, List<String> known) {
        if (index < 0 || index >= line.length() || !part(line.charAt(index))) return null;
        int from = index;
        int to = index + 1;
        while (from > 0 && part(line.charAt(from - 1))) from--;
        while (to < line.length() && part(line.charAt(to))) to++;
        String word = line.substring(from, to);
        for (String k : known) if (k.equalsIgnoreCase(word)) return k;
        int colon = line.indexOf(':');
        if (colon < 0 || from > colon || word.length() < 3 || word.length() > 16) return null;
        if (word.equals("shouts") || WORLD.matcher(word).matches() || word.chars().allMatch(Character::isDigit)) return null;
        return word;
    }

    /** Gilden-Kürzel in eckigen Klammern an dieser Stelle („[ABC]“) oder null. */
    public static String guild(String line, int index) {
        Matcher m = GUILD.matcher(line);
        while (m.find()) if (index >= m.start() && index < m.end()) return m.group(1);
        return null;
    }

    private static boolean part(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
    }

    /** Sucht die Chatzeile und das Zeichen unter der Maus. */
    private static final class Finder implements ActiveTextCollector {
        private final Font font;
        private final double mouseX;
        private final double mouseY;
        private Parameters parameters = new Parameters(new Matrix3x2f());
        private String line = "";
        private int index = -1;
        private Style style;

        Finder(Font font, double mouseX, double mouseY) {
            this.font = font;
            this.mouseX = mouseX;
            this.mouseY = mouseY;
        }

        @Override
        public Parameters defaultParameters() {
            return parameters;
        }

        @Override
        public void defaultParameters(Parameters p) {
            parameters = p;
        }

        @Override
        public void accept(TextAlignment alignment, int x, int y, Parameters p, FormattedCharSequence text) {
            if (index >= 0) return;
            Vector2f mouse = p.pose().invert(new Matrix3x2f()).transformPosition(new Vector2f((float) mouseX, (float) mouseY));
            if (mouse.y < y || mouse.y >= y + 9) return;
            float[] at = {alignment.calculateLeft(x, font, text)};
            if (mouse.x < at[0]) return;
            StringBuilder all = new StringBuilder();
            text.accept((position, s, code) -> {
                float w = font.width(FormattedCharSequence.codepoint(code, s));
                if (index < 0 && mouse.x >= at[0] && mouse.x < at[0] + w) {
                    index = all.length();
                    style = s;
                }
                at[0] += w;
                all.appendCodePoint(code);
                return true;
            });
            line = all.toString();
        }

        @Override
        public void acceptScrolling(Component text, int a, int b, int c, int d, int e, Parameters p) {
            // Laufschrift gibt es im Chat nicht
        }
    }
}
