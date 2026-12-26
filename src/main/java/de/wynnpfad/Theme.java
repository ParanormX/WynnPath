package de.wynnpfad;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** Das Aussehen wächst mit dem Level: je Abschnitt eine Gegend mit eigenen Farben und Ornamenten. */
public final class Theme {
    public enum Motif { LEAVES, SAND, FROST, MIRE, THORNS, EMBERS, CROWN, VOID }

    public record Look(String id, int from, String en, String de, int accent, int accent2, int edge, int glass,
                       int header, Motif motif) {
        public String title() {
            return Lang.t(en, de);
        }
    }

    /** Stufen nach den Gegenden, in denen die Quests des Levels liegen; Fruma ab 101, Void als Abschluss. */
    public static final List<Look> LOOKS = List.of(
            new Look("ragni", 1, "Ragni Meadows", "Wiesen von Ragni",
                    0xFF9BD65A, 0xFFE6C95A, 0xFF3E4A33, 0xF5121710, 0xFF1B2417, Motif.LEAVES),
            new Look("almuj", 20, "Almuj Dunes", "Dünen von Almuj",
                    0xFFEBC06A, 0xFFD9804A, 0xFF54432C, 0xF51A140D, 0xFF291F13, Motif.SAND),
            new Look("nesaak", 35, "Nesaak Frost", "Frost von Nesaak",
                    0xFF9FDCF5, 0xFFE8F6FF, 0xFF35505F, 0xF50E151B, 0xFF162530, Motif.FROST),
            new Look("olux", 50, "Olux Swamp", "Sumpf von Olux",
                    0xFF5FD6B0, 0xFFA8D84E, 0xFF2C4A40, 0xF50C1614, 0xFF12251F, Motif.MIRE),
            new Look("darkforest", 60, "Dark Forest", "Dunkelwald",
                    0xFFB69CF0, 0xFF6FCF97, 0xFF40375A, 0xF5110E19, 0xFF1C172A, Motif.THORNS),
            new Look("molten", 80, "Molten Heights", "Molten Heights",
                    0xFFFF9A52, 0xFFFF5A3C, 0xFF5E3324, 0xF5190E0B, 0xFF2A140E, Motif.EMBERS),
            new Look("fruma", 101, "Fruma", "Fruma",
                    0xFFF0C65C, 0xFFD4507A, 0xFF6B3550, 0xF5180C14, 0xFF2B1222, Motif.CROWN),
            new Look("void", 115, "Void", "Void",
                    0xFFC4A0FF, 0xFF5CF0E6, 0xFF4A2C7A, 0xF507050F, 0xFF120C24, Motif.VOID));

    private static Look current = LOOKS.get(0);

    private Theme() {}

    public static Look current() {
        return current;
    }

    public static int indexFor(int level) {
        int index = 0;
        for (int i = 0; i < LOOKS.size(); i++) {
            if (level >= LOOKS.get(i).from()) index = i;
        }
        return index;
    }

    /** Wählt das Design (automatisch nach Level oder fest) und meldet eine neu erreichte Stufe. */
    public static void refresh() {
        boolean playing = Game.playing();
        int level = playing ? Game.level() : 0;
        String choice = Store.state.theme;
        Look look = null;
        for (Look l : LOOKS) {
            if (l.id().equals(choice)) look = l;
        }
        if (look == null && level > 0) look = LOOKS.get(indexFor(level));
        if (look != null) apply(look);
        if (level <= 0) return;

        Store.Character c = Store.character(Game.characterId());
        int reached = indexFor(level);
        if (reached == c.look) return;
        boolean unlocked = c.look >= 0 && reached > c.look;
        c.look = reached;
        Store.changed();
        if (unlocked) {
            Game.say(Lang.t("New look unlocked: §e", "Neues Design freigeschaltet: §e")
                    + LOOKS.get(reached).title());
        }
    }

    private static void apply(Look look) {
        current = look;
        Ui.GOLD = look.accent();
        Ui.EDGE = look.edge();
        Ui.GLASS = look.glass();
        Ui.HEADER = look.header();
        Ui.ACTIVE = (look.accent() & 0x00FFFFFF) | 0x3D000000;
    }

    /** Farbe zwischen a und b, t von 0 bis 1. */
    public static int mix(int a, int b, float t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int from = (a >>> shift) & 0xFF;
            int to = (b >>> shift) & 0xFF;
            out |= Math.round(from + (to - from) * t) << shift;
        }
        return out;
    }

    private static int alpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    /**
     * Schmuck einer Karte. Alles bleibt am Rand oder liegt schwach hinter dem Text, der erst danach
     * gezeichnet wird.
     */
    public static void decorate(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        Look look = current;
        long time = System.currentTimeMillis();

        // Kopfkante: Verlauf zwischen den beiden Farben, zu den Ecken hin ausgeblendet, Krone in der Mitte
        int steps = Math.min(24, Math.max(1, w / 6));
        for (int i = 0; i < steps; i++) {
            float t = i / (float) Math.max(1, steps - 1);
            int fade = Math.round(255 * (1 - Math.abs(t - 0.5f) * 1.4f));
            g.fill(x + w * i / steps, y + 1, x + w * (i + 1) / steps, y + 2,
                    alpha(mix(look.accent(), look.accent2(), t), Math.max(40, fade)));
        }
        for (int i = 0; i < 5; i++) g.fill(x + 3, y + 2 + i, x + w - 3, y + 3 + i, alpha(look.accent(), 18 - i * 3));
        if (w > 40) {
            int mid = x + w / 2;
            g.fill(mid - 3, y, mid + 4, y + 1, look.accent());
            g.fill(mid - 1, y - 2, mid + 2, y + 3, look.accent());
            g.fill(mid, y - 3, mid + 1, y + 4, mix(look.accent(), 0xFFFFFFFF, 0.5f));
        }

        int b = y + h;
        switch (look.motif()) {
            case LEAVES -> {
                for (int side = 0; side < 2; side++) {
                    int dir = side == 0 ? 1 : -1;
                    int cx = side == 0 ? x + 1 : x + w - 2;
                    leaf(g, cx + dir, b - 4, look.accent());
                    leaf(g, cx + dir * 5, b - 3, look.accent2());
                }
            }
            case SAND -> {
                for (int px = x + 2; px + 12 < x + w; px += 12) {
                    g.fill(px, b - 2, px + 10, b - 1, alpha(look.accent(), 0xA0));
                    g.fill(px + 3, b - 3, px + 7, b - 2, alpha(look.accent2(), 0xA0));
                }
            }
            case FROST -> {
                for (int corner = 0; corner < 4; corner++) {
                    int dx = corner % 2 == 0 ? 1 : -1;
                    int dy = corner < 2 ? 1 : -1;
                    int cx = corner % 2 == 0 ? x + 1 : x + w - 2;
                    int cy = corner < 2 ? y + 3 : b - 2;
                    for (int i = 0; i < 5; i++) dot(g, cx + dx * i, cy + dy * i, look.accent2());
                    for (int i = 2; i < 5; i++) {
                        dot(g, cx + dx * i, cy, look.accent());
                        dot(g, cx, cy + dy * i, look.accent());
                    }
                }
            }
            case MIRE -> {
                for (int i = 1, px = x + 9; px < x + w - 4; i++, px += 17 + i % 3 * 5) {
                    g.fill(px, y + 2, px + 1, y + 3 + i % 3, look.accent());
                }
                // Blasen steigen vom Grund auf
                for (int i = 0; i < 5; i++) {
                    float t = ((time / 30 + i * 37) % 100) / 100f;
                    int px = x + 6 + (i * 53) % Math.max(1, w - 12);
                    dot(g, px, b - 2 - Math.round(t * 10), alpha(look.accent2(), Math.round((1 - t) * 160)));
                }
            }
            case THORNS -> {
                for (int px = x + 3; px + 8 < x + w; px += 8) {
                    int tall = (px - x) % 24 < 8 ? 3 : 2;
                    g.fill(px, b - 1 - tall, px + 1, b - 1, alpha(look.accent(), 0xB0));
                    g.fill(px + 1, b - 2, px + 4, b - 1, alpha(look.accent2(), 0x90));
                }
            }
            case EMBERS -> {
                g.fill(x + 1, b - 2, x + w - 1, b - 1, alpha(look.accent2(), 0xB0));
                for (int i = 0; i < 9; i++) {
                    float t = ((time / 25 + i * 29) % 100) / 100f;
                    int px = x + 4 + (i * 41 + (int) (Math.sin(t * 6 + i) * 3)) % Math.max(1, w - 8);
                    dot(g, px, b - 3 - Math.round(t * 16),
                            alpha(mix(look.accent(), look.accent2(), t), Math.round((1 - t) * 190)));
                }
            }
            case CROWN -> {
                diamond(g, x + w / 2, y + 1, look.accent());
                diamond(g, x + 2, b - 3, look.accent2());
                diamond(g, x + w - 3, b - 3, look.accent2());
                shimmer(g, x, y, w, time, 0xFFFFF3C4);
            }
            case VOID -> {
                float pulse = (float) (Math.sin(time / 700.0) + 1) / 2;
                g.outline(x, y + 2, w, h - 2, alpha(mix(look.accent(), look.accent2(), pulse), 0x90));
                int stars = Math.min(40, w * h / 900);
                for (int i = 0; i < stars; i++) {
                    int px = x + 3 + (i * 97 + 13) % Math.max(1, w - 6);
                    int py = y + 4 + (i * 61 + 7) % Math.max(1, h - 7);
                    double twinkle = (Math.sin(time / 450.0 + i * 1.7) + 1) / 2;
                    dot(g, px, py, alpha(i % 3 == 0 ? look.accent2() : look.accent(), (int) (20 + twinkle * 90)));
                }
                shimmer(g, x, y, w, time, 0xFFFFFFFF);
            }
        }
    }

    private static void dot(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y, x + 1, y + 1, color);
    }

    private static void leaf(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y, x + 1, y + 3, color);
        g.fill(x - 1, y + 1, x + 2, y + 2, color);
    }

    private static void diamond(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y - 2, x + 1, y + 3, color);
        g.fill(x - 1, y - 1, x + 2, y + 2, color);
        g.fill(x - 2, y, x + 3, y + 1, color);
    }

    /** Ein Lichtreflex, der alle paar Sekunden über die Kopfkante läuft. */
    private static void shimmer(GuiGraphicsExtractor g, int x, int y, int w, long time, int color) {
        int pos = (int) (time / 8 % (w * 3L)) - 12;
        for (int i = 0; i < 12; i++) {
            int px = pos + i;
            if (px < 0 || px >= w) continue;
            g.fill(x + px, y, x + px + 1, y + 2, alpha(color, 220 - Math.abs(i - 6) * 34));
        }
    }
}
