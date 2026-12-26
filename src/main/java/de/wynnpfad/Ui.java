package de.wynnpfad;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Gemeinsames Aussehen: Karten, Knöpfe und Tooltips. Rahmen- und Akzentfarben setzt {@link Theme}. */
public final class Ui {
    public static int EDGE = 0xFF3C3947;
    public static final int EDGE_DARK = 0xFF0B0A0E;
    public static int GLASS = 0xF5141319;
    public static int HEADER = 0xFF1C1A23;
    public static final int ROW = 0x12FFFFFF;
    public static final int ROW_HOVER = 0x26FFFFFF;
    public static int ACTIVE = 0x3DE6B955;
    public static int GOLD = 0xFFE6B955;
    public static final int TEXT = 0xFFECEAF1;
    public static final int MUTED = 0xFF97939F;
    /** Gut/schlecht und „an“: nicht fest, weil der Farbschwäche-Modus sie tauscht (siehe {@link #colors}). */
    public static int GREEN = 0xFF62D08B;
    public static int RED = 0xFFEF6F69;
    public static final int YELLOW = 0xFFE9CD62;
    public static final int CYAN = 0xFF86CFE8;
    /** Block-Stil: Stein-Fläche mit heller Ober-/Linkskante und dunkler Unter-/Rechtskante. */
    public static final int STONE = 0xF02B2730;
    public static final int STONE_LIGHT = 0xFF4A4452;
    public static final int STONE_DARK = 0xFF120F15;
    public static final int SLOT = 0xFF17141B;
    public static int MC_GREEN = 0xFF3C8527;
    /** Gewählt/an: Rand, Fläche, Schrift, Balken, Knopf beim Zeigen, Knopf-Unterkante. */
    public static int ON_EDGE = 0xFF6CBF4F;
    public static int ON_FACE = 0xFF213A1B;
    public static int ON_TEXT = 0xFFB6F08F;
    public static int BAR = 0xFF80FF20;
    private static int onHover = 0xFF4A9A32;
    private static int onBottom = 0xFF1D4D13;
    private static boolean blind;

    /** Farbschwäche-Modus: Blau statt Grün, Orange statt Rot. Beide unterscheiden sich auch in der Helligkeit. */
    public static void colors(boolean colorBlind) {
        blind = colorBlind;
        GREEN = blind ? 0xFF56B4E9 : 0xFF62D08B;
        RED = blind ? 0xFFFF9A3D : 0xFFEF6F69;
        MC_GREEN = blind ? 0xFF1F6FA8 : 0xFF3C8527;
        ON_EDGE = blind ? 0xFF56B4E9 : 0xFF6CBF4F;
        ON_FACE = blind ? 0xFF16324A : 0xFF213A1B;
        ON_TEXT = blind ? 0xFFA9DCFF : 0xFFB6F08F;
        BAR = blind ? 0xFF3FA9F5 : 0xFF80FF20;
        onHover = blind ? 0xFF2F87C6 : 0xFF4A9A32;
        onBottom = blind ? 0xFF0E3A5C : 0xFF1D4D13;
    }

    /** Dieselbe Übersetzung für Farbcodes im Text: §a (gut) wird §b, §c (schlecht) wird §6. */
    public static String tint(String text) {
        return blind ? text.replace("§a", "§b").replace("§c", "§6") : text;
    }

    private static final Identifier BUTTON = Identifier.fromNamespaceAndPath("wynnpath", "textures/gui/button.png");
    private static final Identifier BUTTON_HOVER =
            Identifier.fromNamespaceAndPath("wynnpath", "textures/gui/button_hover.png");
    public static final int ICON_SIZE = 24;

    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    /** Klickflächen und Tooltip eines Bildes; wird jedes Frame neu aufgebaut. */
    public static final class Frame {
        private record Hit(int x, int y, int w, int h, Runnable action) {}

        private final List<Hit> hits = new ArrayList<>();
        private List<FormattedCharSequence> tooltip;
        public int mouseX;
        public int mouseY;
        /** Sichtbarer Streifen einer scrollenden Fläche: Klicks und Hover nur dort. */
        private int clipTop = Integer.MIN_VALUE;
        private int clipBottom = Integer.MAX_VALUE;

        /** Verschiebung der gerade gezeichneten Fläche (Seiteninhalt rechts der Leiste). */
        private int ox;

        public void offset(int x) {
            ox = x;
        }

        public void clip(int top, int bottom) {
            clipTop = top;
            clipBottom = bottom;
        }

        public void noClip() {
            clipTop = Integer.MIN_VALUE;
            clipBottom = Integer.MAX_VALUE;
        }

        public void start(int mouseX, int mouseY) {
            noClip();
            ox = 0;
            hits.clear();
            tooltip = null;
            this.mouseX = mouseX;
            this.mouseY = mouseY;
        }

        public boolean hover(int x, int y, int w, int h) {
            if (mouseY < clipTop || mouseY >= clipBottom) return false;
            int mouseX = this.mouseX - ox;
            return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        }

        public void click(int x, int y, int w, int h, Runnable action) {
            int top = Math.max(y, clipTop);
            int bottom = (int) Math.min((long) y + h, clipBottom);
            if (bottom <= top) return;
            hits.add(new Hit(x + ox, top, w, bottom - top, action));
        }

        public boolean press(double x, double y) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit hit = hits.get(i);
                if (x >= hit.x && x < hit.x + hit.w && y >= hit.y && y < hit.y + hit.h) {
                    hit.action.run();
                    return true;
                }
            }
            return false;
        }

        public void tooltip(Font font, List<String> lines) {
            List<FormattedCharSequence> out = new ArrayList<>();
            for (String line : lines) {
                out.addAll(split(font, tint(line), 220));
            }
            tooltip = out;
        }

        public void drawTooltip(GuiGraphicsExtractor g, Font font) {
            if (tooltip != null) g.setTooltipForNextFrame(font, tooltip, mouseX, mouseY);
        }
    }

    private Ui() {}

    public static ItemStack icon(String id) {
        return ICONS.computeIfAbsent(id, k ->
                new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(k))));
    }

    /** Karte im Block-Stil: schwarzer Umriss, Steinfläche, Kanten wie ein Minecraft-Fenster. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
        g.fill(x, y, x + w, y + h, STONE);
        g.fill(x, y, x + w, y + 2, STONE_LIGHT);
        g.fill(x, y, x + 2, y + h, STONE_LIGHT);
        g.fill(x, y + h - 2, x + w, y + h, STONE_DARK);
        g.fill(x + w - 2, y + 2, x + w, y + h, STONE_DARK);
    }

    /** Eingelassener Item-Platz (wie im Inventar); frame = Randfarbe oder 0 für den normalen Rand. */
    public static void slot(GuiGraphicsExtractor g, int x, int y, int size, int frame) {
        g.fill(x, y, x + size, y + size, SLOT);
        g.fill(x, y, x + size, y + 1, 0xFF0B090D);
        g.fill(x, y, x + 1, y + size, 0xFF0B090D);
        g.fill(x, y + size - 1, x + size, y + size, STONE_LIGHT);
        g.fill(x + size - 1, y, x + size, y + size, STONE_LIGHT);
        if (frame != 0) g.outline(x, y, size, size, frame);
    }

    public static int alpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    /** Eingeritzte Linie: dunkel, darunter hell. */
    public static void divider(GuiGraphicsExtractor g, int x, int y, int w) {
        g.fill(x, y + 2, x + w, y + 3, STONE_DARK);
        g.fill(x, y + 3, x + w, y + 4, alpha(STONE_LIGHT, 0xA0));
    }

    /** Listenzeile als eingelassene Leiste; gewählt grün umrandet, beim Zeigen heller. */
    public static void row(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent, boolean active,
                           boolean hover) {
        g.fill(x, y, x + w, y + h, active ? ON_FACE : hover ? 0xFF2A2531 : 0xFF1D1A21);
        g.fill(x, y, x + w, y + 1, 0xFF0B090D);
        g.fill(x, y + h - 1, x + w, y + h, alpha(STONE_LIGHT, 0xC0));
        if (active) g.outline(x, y, w, h, ON_EDGE);
        g.fill(x, y, x + 2, y + h, active ? ON_EDGE : accent);
    }

    /** Ein Bild aus textures/gui der Mod, in Originalgröße mal scale. */
    public static void sprite(GuiGraphicsExtractor g, Identifier id, int x, int y, int size, float scale) {
        if (scale == 1f) {
            g.blit(GuiPipeline.TEXTURED, id, x, y, 0f, 0f, size, size, size, size);
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.blit(GuiPipeline.TEXTURED, id, 0, 0, 0f, 0f, size, size, size, size);
        g.pose().popMatrix();
    }

    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    public static Identifier texture(String name) {
        return TEXTURES.computeIfAbsent(name, n -> Identifier.fromNamespaceAndPath("wynnpath", "textures/gui/" + n + ".png"));
    }

    /** Wertung 1 bis max als gefüllte und leere Rauten (Schwierigkeit, Schaden ...). */
    public static int pips(GuiGraphicsExtractor g, int x, int y, int value, int max, int color) {
        for (int i = 0; i < max; i++) {
            int c = i < value ? color : 0x40FFFFFF;
            int cx = x + i * 7 + 2;
            g.fill(cx, y, cx + 1, y + 5, c);
            g.fill(cx - 1, y + 1, cx + 2, y + 4, c);
            g.fill(cx - 2, y + 2, cx + 3, y + 3, c);
        }
        return max * 7;
    }

    /** Text in doppelter Größe. */
    public static void big(GuiGraphicsExtractor g, Font font, String text, int x, int y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, true);
        g.pose().popMatrix();
    }

    public static void bigItem(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }

    /** Der Knopf mit dem WynnPath-Zeichen. */
    public static void iconButton(GuiGraphicsExtractor g, Frame frame, int x, int y, Runnable action) {
        boolean hover = frame.hover(x, y, ICON_SIZE, ICON_SIZE);
        g.blit(GuiPipeline.TEXTURED, hover ? BUTTON_HOVER : BUTTON, x, y, 0f, 0f,
                ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
        g.outline(x - 1, y - 1, ICON_SIZE + 2, ICON_SIZE + 2, GOLD);
        frame.click(x, y, ICON_SIZE, ICON_SIZE, action);
    }

    public static String cut(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width(".."))) + "..";
    }

    public static void text(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color) {
        g.text(font, text, x, y, color, true);
    }

    /** Umbrochene Zeilen, zwischengespeichert: font.split je Bild war eine der teuersten Stellen im Hub. */
    private static final Map<String, List<FormattedCharSequence>> SPLITS =
            new java.util.LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<FormattedCharSequence>> eldest) {
                    return size() > 600;
                }
            };

    public static List<FormattedCharSequence> split(Font font, String text, int w) {
        String key = w + "|" + text;
        List<FormattedCharSequence> lines = SPLITS.get(key);
        if (lines == null) {
            lines = font.split(Component.literal(text), w);
            SPLITS.put(key, lines);
        }
        return lines;
    }

    /** Umbrochener Text; gibt das neue y zurück. */
    public static int paragraph(GuiGraphicsExtractor g, Font font, String text, int x, int y, int w, int color) {
        for (FormattedCharSequence line : split(font, text, w)) {
            g.text(font, line, x, y, color, true);
            y += 10;
        }
        return y;
    }

    /** Knopf; gibt die Breite zurück, damit man Knöpfe aneinanderreihen kann. */
    public static int button(GuiGraphicsExtractor g, Font font, Frame frame, String label, int x, int y,
                             boolean active, Runnable action) {
        int w = font.width(label) + 14;
        boolean hover = frame.hover(x, y, w, 15);
        // Grün = gewählt / Hauptaktion, Stein-Grau = alles andere; dicke dunkle Unterkante wie ein Block-Knopf
        int face = active ? (hover ? onHover : MC_GREEN) : (hover ? 0xFF5B5465 : STONE_LIGHT);
        int top = active ? ON_EDGE : 0xFF6E6779;
        int bottom = active ? onBottom : 0xFF1C1820;
        g.fill(x - 1, y - 1, x + w + 1, y + 16, 0xFF000000);
        g.fill(x, y, x + w, y + 15, face);
        g.fill(x, y, x + w, y + 1, top);
        g.fill(x, y + 13, x + w, y + 15, bottom);
        if (hover && !active) g.outline(x - 1, y - 1, w + 2, 17, 0xFFE6E0F0);
        g.text(font, label, x + 7, y + 3, 0xFFFFFFFF, true);
        frame.click(x, y, w, 15, action);
        return w;
    }

    public static int tierColor(String tier) {
        return switch (tier) {
            case "mythic" -> 0xFFC06CFF;
            case "fabled" -> 0xFFFF5E5E;
            case "legendary" -> 0xFF5CF4F4;
            case "rare" -> 0xFFFF70D8;
            case "unique" -> 0xFFF7E85A;
            case "set" -> 0xFF6BF06B;
            case "crafted" -> 0xFF3FB6C9;
            default -> 0xFFF4F4F4;
        };
    }

    /** "thunder" -> "Donner" bzw. "Thunder". */
    public static String elementName(String element) {
        return switch (element) {
            case "earth" -> Lang.t("Earth", "Erde");
            case "thunder" -> Lang.t("Thunder", "Donner");
            case "water" -> Lang.t("Water", "Wasser");
            case "fire" -> Lang.t("Fire", "Feuer");
            case "air" -> Lang.t("Air", "Luft");
            default -> element;
        };
    }

    public static String slotName(String slot) {
        return switch (slot) {
            case "helmet" -> Lang.t("Helmet", "Helm");
            case "chestplate" -> Lang.t("Chest", "Brust");
            case "leggings" -> Lang.t("Legs", "Hose");
            case "boots" -> Lang.t("Boots", "Schuhe");
            case "ring" -> "Ring";
            case "bracelet" -> Lang.t("Bracelet", "Armband");
            case "necklace" -> Lang.t("Necklace", "Kette");
            default -> Lang.t("Weapon", "Waffe");
        };
    }

    public static ItemStack slotIcon(String slot) {
        return icon(switch (slot) {
            case "helmet" -> "iron_helmet";
            case "chestplate" -> "iron_chestplate";
            case "leggings" -> "iron_leggings";
            case "boots" -> "iron_boots";
            case "ring" -> "gold_nugget";
            case "bracelet" -> "iron_chain";
            case "necklace" -> "amethyst_shard";
            case "food" -> "bread";
            case "potion" -> "potion";
            case "scroll" -> "paper";
            case "bow" -> "bow";
            case "spear" -> "iron_shovel";
            case "dagger" -> "shears";
            case "wand" -> "stick";
            default -> "bone";
        });
    }

    public static String emeralds(long e) {
        StringBuilder out = new StringBuilder();
        if (e >= 262144) out.append(e / 262144).append(" stx ");
        if (e % 262144 >= 4096) out.append(e % 262144 / 4096).append(" LE ");
        if (e % 4096 >= 64) out.append(e % 4096 / 64).append(" EB ");
        if (e % 64 > 0 || e == 0) out.append(e % 64).append(" E");
        return out.toString().trim();
    }

    /** Nur die zwei größten Einheiten, damit auch Millionenbeträge in die Karte passen. */
    public static String shortEmeralds(long e) {
        if (e >= 262144) return emeralds(e - e % 4096);
        return emeralds(e >= 4096 ? e - e % 64 : e);
    }

    public static String age(long time) {
        long minutes = (System.currentTimeMillis() - time) / 60_000;
        if (minutes < 5) return Lang.t("just now", "gerade eben");
        if (minutes < 120) return Lang.t(minutes + " min ago", "vor " + minutes + " Min.");
        long hours = minutes / 60;
        if (hours < 48) return Lang.t(hours + " h ago", "vor " + hours + " Std.");
        return Lang.t(hours / 24 + " days ago", "vor " + hours / 24 + " Tagen");
    }

    /** "quest|Name" aus den Daten als lesbarer Text. */
    public static String source(String code) {
        String[] parts = code.split("\\|", 2);
        String label = switch (parts[0]) {
            case "quest" -> "Quest";
            case "merchant" -> Lang.t("Merchant", "Händler");
            case "miniboss" -> "Miniboss";
            case "challenge" -> "Challenge";
            case "altar" -> "Boss Altar";
            case "raid" -> "Raid";
            case "dungeon" -> "Dungeon";
            case "discovery" -> Lang.t("Discovery", "Entdeckung");
            case "drop" -> Lang.t("Drops, chests or trade market", "Drops, Kisten oder Handelsmarkt");
            case "craft" -> Lang.t("Crafted, your own recipe", "Gecraftet, eigenes Rezept");
            case "lootchest" -> Lang.t("Loot chests or trade market", "Lootchests oder Handelsmarkt");
            default -> Lang.t("Special source", "Spezialquelle");
        };
        return parts.length < 2 || parts[1].isEmpty() ? label : label + ": " + parts[1];
    }

    /** Die Zeilen, die zu einem Ausrüstungsteil erklären, woher man es bekommt und was es kostet. */
    public static List<String> itemInfo(String name) {
        List<String> lines = new ArrayList<>();
        Data.Item item = Data.item(name);
        if (item == null) return lines;
        lines.add("§e" + name + " §7(" + slotName(item.slot) + ", " + item.tier + ")");
        StringBuilder need = new StringBuilder("§7" + Lang.t("From level ", "Ab Level ") + item.level);
        String[] skills = Lang.de() ? Planner.SKILLS_DE : Planner.SKILLS;
        for (int a = 0; a < 5; a++) {
            if (item.req[a] > 0) need.append(", ").append(item.req[a]).append(' ').append(skills[a]);
        }
        lines.add(need.toString());
        lines.add("§7" + Lang.t("Where: ", "Woher: ") + "§f" + source(item.source));
        lines.add("§a" + Prices.line(new Items.Info(name, 0, Items.Kind.GEAR)));
        return lines;
    }
}
