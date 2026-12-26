package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Große Einblendung für ein paar Sekunden: Stichwort im Chat, kaputtes Item, auslaufender Effekt. Zeigt nur an, was
 * der Spieler ohnehin sehen kann (eigener Chat, eigene Effekte, eigene Ausrüstung). Copyright (c) 2026 WynnPath.
 */
public final class Notice {
    /** Wählbare Töne, Bewegungen und Farben: Englisch, Deutsch. */
    static final String[][] SOUNDS = {{"no sound", "kein Ton"}, {"Pling", "Pling"}, {"Bell", "Glocke"},
            {"Orb", "Kugel"}, {"Anvil", "Amboss"}, {"own file", "eigene Datei"}};
    static final String[][] MOVES = {{"fade", "Einblenden"}, {"pulse", "Pulsieren"}, {"still", "Ruhig"}};
    static final String[][] COLORS = {{"theme", "Design"}, {"red", "Rot"}, {"blue", "Blau"}, {"pink", "Pink"},
            {"white", "Weiß"}};
    private static final int[] TINTS = {0, 0xFFFF6A5A, 0xFF6EC1FF, 0xFFFF8FE0, 0xFFFFFFFF};

    private static final long SHOW = 3500;
    private static String title = "";
    private static String sub = "";
    private static int color;
    private static long since;

    private Notice() {}

    /** Eine neue Einblendung ersetzt die laufende. */
    static void show(String head, String line, int tint) {
        title = head;
        sub = line;
        color = tint;
        since = System.currentTimeMillis();
    }

    /** Farbe, die der Spieler für Stichworte gewählt hat. */
    static int chosenColor() {
        int tint = TINTS[Math.floorMod(Store.state.noticeColor, TINTS.length)];
        return tint == 0 ? Ui.GOLD : tint;
    }

    static void sound(int which) {
        if (which == 5) {
            Sounds.play(Store.state.ownSound);
            return;
        }
        Holder<SoundEvent> sound = switch (which) {
            case 1 -> SoundEvents.NOTE_BLOCK_PLING;
            case 2 -> SoundEvents.NOTE_BLOCK_BELL;
            case 3 -> BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.EXPERIENCE_ORB_PICKUP);
            case 4 -> BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.ANVIL_LAND);
            default -> null;
        };
        if (sound == null) return;
        McUtils.mc().getSoundManager().play(SimpleSoundInstance.forUI(sound, which == 4 ? 1f : 1.4f, 0.6f));
    }

    /** Deckkraft 0 bis 1 nach Alter: kurz ein, kurz aus. */
    public static float strength(long age, long show, int move) {
        if (age < 0 || age >= show) return 0;
        if (move == 2) return 1;
        float in = Math.min(1, age / 200f);
        float out = Math.min(1, (show - age) / 500f);
        float base = Math.min(in, out);
        return move == 1 ? base * (0.65f + 0.35f * (float) Math.cos(age / 130.0)) : base;
    }

    /** Zeichnet die laufende Einblendung (oder ein Beispiel) und gibt {x, y, Breite, Höhe} zurück. */
    static int[] draw(GuiGraphicsExtractor g, Font font, int screenW, int screenH, boolean sample) {
        String head = sample ? Lang.t("Notice", "Einblendung") : title;
        String line = sample ? Lang.t("Keyword, broken item, ending effect", "Stichwort, kaputtes Item, Effekt endet")
                : sub;
        float part = sample ? 1 : strength(System.currentTimeMillis() - since, SHOW, Store.state.noticeMove);
        if (part <= 0.03f) return null;
        int max = Math.max(80, screenW * 2 / 3);
        head = Ui.cut(font, head, max / 2);
        line = Ui.cut(font, line, max);
        int w = Math.max(font.width(head) * 2, font.width(line)) + 12;
        int h = line.isEmpty() ? 24 : 36;
        int[] at = Hud.place("notice", w, h, screenW, screenH, new int[]{500, 220, 2});
        int alpha = Math.max(8, Math.round(255 * part));
        g.fill(at[0], at[1], at[0] + w, at[1] + h, (alpha / 2) << 24);
        int tint = Ui.alpha(sample ? chosenColor() : color, alpha);
        g.fill(at[0], at[1], at[0] + w, at[1] + 1, tint);
        g.fill(at[0], at[1] + h - 1, at[0] + w, at[1] + h, tint);
        Ui.big(g, font, head, at[0] + (w - font.width(head) * 2) / 2, at[1] + 5, 2f, tint);
        if (!line.isEmpty()) {
            Ui.text(g, font, line, at[0] + (w - font.width(line)) / 2, at[1] + 24, Ui.alpha(Ui.TEXT, alpha));
        }
        return new int[]{at[0], at[1], w, h};
    }
}
