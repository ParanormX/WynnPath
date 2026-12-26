package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.core.consumers.overlays.Overlay;
import com.wynntils.core.text.StyledText;
import com.wynntils.models.abilities.type.AbilityCooldown;
import com.wynntils.models.lootrun.beacons.LootrunBeaconKind;
import com.wynntils.models.lootrun.type.LootrunningState;
import com.wynntils.models.worlds.type.BombInfo;
import com.wynntils.models.worlds.type.BombSortOrder;
import com.wynntils.models.worlds.type.BombType;
import com.wynntils.overlays.lootrun.LootrunBeaconCountOverlay;
import com.wynntils.utils.render.TextRenderTask;
import com.wynntils.utils.render.type.HorizontalAlignment;
import com.wynntils.utils.render.type.VerticalAlignment;
import com.wynntils.utils.type.CappedValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Die übrigen Anzeigen am Bildschirm als dunkle Schilder mit farbigem Streifen: Texte, Bomben, Meldungen, Lootrun,
 * Abklingzeiten, Reittier, Zeitrennen. Platz und Sichtbarkeit kommen aus den Einstellungen von Wynntils.
 * Copyright (c) 2026 WynnPath.
 */
public final class Plates {
    private static final int BACK = 0xB0100E14;
    private static final int GOLD = 0xFFE8B830;
    private static final int TITLE = 0xFFFFE27A;
    private static final int TEXT = 0xFFE8E4F0;
    private static final int MUTED = 0xFFA9A2B5;

    private Plates() {}

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    // ------------------------------------------------------------- Platz

    /** Ein gezeichnetes Schild: gewünschte Höhe, Reihenfolge, Lage, Zeitpunkt. */
    record Spot(float wish, int order, int x, int y, int w, int h, long at) {}

    private static final Map<Object, Spot> SPOTS = new IdentityHashMap<>();

    /** Merkt sich ein fest stehendes Schild (Kompass, Quest-Zeile), dem die anderen ausweichen. */
    static void taken(Object key, int x, int y, int w, int h) {
        SPOTS.put(key, new Spot(-1, order(key), x, y, w, h, System.currentTimeMillis()));
    }

    private static int order(Object key) {
        Spot old = SPOTS.get(key);
        return old != null ? old.order : SPOTS.size();
    }

    /** Lage eines Schilds: im Bild, und unter allen Schildern, die über ihm stehen sollen. */
    static int[] place(Object key, float x, float y, int w, int h, int screenW, int screenH) {
        long now = System.currentTimeMillis();
        int order = order(key);
        List<Spot> above = new ArrayList<>();
        for (Map.Entry<Object, Spot> e : SPOTS.entrySet()) {
            Spot s = e.getValue();
            if (e.getKey() == key || now - s.at > 250) continue;
            if (s.wish < y || s.wish == y && s.order < order) above.add(s);
        }
        int[] at = free(above, Math.round(x), Math.round(y), w, h, screenW, screenH);
        SPOTS.put(key, new Spot(y, order, at[0], at[1], w, h, now));
        return at;
    }

    /** Rückt nach unten, bis nichts mehr überlappt; ist unten kein Platz, dann neben das letzte Hindernis. */
    static int[] free(List<Spot> above, int x, int y, int w, int h, int screenW, int screenH) {
        x = Math.max(2, Math.min(screenW - w - 2, x));
        Spot hit = null;
        for (int tries = 0; tries <= above.size(); tries++) {
            Spot next = null;
            for (Spot s : above) {
                if (x < s.x + s.w && x + w > s.x && y < s.y + s.h + 3 && y + h + 3 > s.y) next = s;
            }
            if (next == null) break;
            hit = next;
            y = next.y + next.h + 3;
        }
        if (y + h > screenH - 2) {
            y = Math.max(2, screenH - h - 2);
            if (hit != null) x = hit.x + hit.w / 2 < screenW / 2 ? hit.x + hit.w + 4 : hit.x - w - 4;
            x = Math.max(2, Math.min(screenW - w - 2, x));
        }
        return new int[]{x, y};
    }

    /** Linke Kante im Rahmen der Anzeige; links ausgerichtete in der rechten Bildhälfte halten die rechte Kante. */
    private static float across(float x, float width, float w, HorizontalAlignment how, int screenW) {
        return switch (how) {
            case LEFT -> x + width / 2 > screenW * 0.6f ? x + width - w : x;
            case CENTER -> x + (width - w) / 2;
            case RIGHT -> x + width - w;
        };
    }

    private static float down(float y, float height, float h, VerticalAlignment how) {
        return switch (how) {
            case TOP -> y;
            case MIDDLE -> y + (height - h) / 2;
            case BOTTOM -> y + height - h;
        };
    }

    /** Stellt ein Schild der Größe w × h auf und verschiebt die Zeichnung dorthin; danach popMatrix. */
    private static void open(GuiGraphicsExtractor g, Overlay o, int w, int h, float scale) {
        float x = across(o.getRenderX(), o.getWidth(), w * scale, o.getRenderHorizontalAlignment(), g.guiWidth());
        float y = down(o.getRenderY(), o.getHeight(), h * scale, o.getRenderVerticalAlignment());
        int[] at = place(o, x, y, Math.round(w * scale), Math.round(h * scale), g.guiWidth(), g.guiHeight());
        g.pose().pushMatrix();
        g.pose().translate(at[0], at[1]);
        g.pose().scale(scale, scale);
    }

    private static void plate(GuiGraphicsExtractor g, int w, int h, int stripe) {
        g.fill(0, 0, w, h, BACK);
        g.fill(0, 0, 2, h, stripe);
    }

    private static void title(GuiGraphicsExtractor g, Font font, String item, String title, int w) {
        Ui.bigItem(g, Ui.icon(item), 5, 2, 0.625f);
        g.text(font, title, 18, 3, TITLE, true);
        g.fill(5, 13, w - 4, 14, 0x40FFFFFF);
    }

    /** Balken in Stufen, wie die Leisten im Spiel. */
    private static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, double part, int color) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
        g.fill(x, y, x + w, y + h, Ui.SLOT);
        int full = (int) Math.round(w * Math.max(0, Math.min(1, part)));
        g.fill(x, y, x + full, y + h, color);
        if (h > 1) g.fill(x, y, x + full, y + 1, 0x50FFFFFF);
    }

    // ------------------------------------------------------------- Texte

    /** Symbol und Überschrift der bekannten Textanzeigen, nach dem Klassennamen in Wynntils. */
    private static String[] head(Overlay o) {
        return switch (o.getClass().getSimpleName()) {
            case "LootrunMissionsOverlay" -> new String[]{"filled_map", Lang.t("Missions", "Missionen")};
            case "LootrunTrialsOverlay" -> new String[]{"iron_sword", Lang.t("Trials", "Prüfungen")};
            case "LootrunTaskNameOverlay" -> new String[]{"compass", Lang.t("Next tasks", "Nächste Aufgaben")};
            case "LootrunBeaconCountOverlay" -> new String[]{"beacon", Lang.t("Beacons", "Leuchtfeuer")};
            case "RaidProgressOverlay" -> new String[]{"nether_star", "Raid"};
            case "TowerStatsOverlay" -> new String[]{"stone_bricks", Lang.t("Tower", "Turm")};
            default -> null;
        };
    }

    /** Eine Textanzeige: leere Zeilen am Rand fallen weg, ohne Text bleibt der Platz leer. */
    public static boolean lines(GuiGraphicsExtractor g, Overlay o, StyledText[] lines, float scale, boolean fit, int color) {
        if (!Store.state.ownHud) return false;
        if (o instanceof LootrunBeaconCountOverlay && Models.Lootrun.getState() != LootrunningState.NOT_RUNNING) {
            beacons(g, o, scale);
            return true;
        }
        if (lines == null) return true;
        int from = 0;
        int to = lines.length;
        while (from < to && lines[from].isBlank()) from++;
        while (to > from && lines[to - 1].isBlank()) to--;
        if (from == to) return true;
        Font font = font();
        FormattedCharSequence[] text = new FormattedCharSequence[to - from];
        int w = 0;
        for (int i = from; i < to; i++) {
            text[i - from] = lines[i].getComponent().getVisualOrderText();
            w = Math.max(w, font.width(text[i - from]));
        }
        String[] head = head(o);
        if (head != null) w = Math.max(w, 13 + font.width(head[1]));
        w += 10;
        int top = head != null ? 16 : 3;
        int h = top + text.length * 10 + 1;
        if (fit && w * scale > o.getWidth()) scale = o.getWidth() / w;
        open(g, o, w, h, scale);
        plate(g, w, h, GOLD);
        if (head != null) title(g, font, head[0], head[1], w);
        for (int i = 0; i < text.length; i++) g.text(font, text[i], 6, top + i * 10, 0xFF000000 | color, true);
        g.pose().popMatrix();
        return true;
    }

    // ------------------------------------------------------------- Lootrun

    private static String name(LootrunBeaconKind kind) {
        return switch (kind) {
            case GREEN -> Lang.t("Green", "Grün");
            case YELLOW -> Lang.t("Yellow", "Gelb");
            case BLUE -> Lang.t("Blue", "Blau");
            case PURPLE -> Lang.t("Purple", "Lila");
            case GRAY -> Lang.t("Gray", "Grau");
            case ORANGE -> Lang.t("Orange", "Orange");
            case RED -> Lang.t("Red", "Rot");
            case DARK_GRAY -> Lang.t("Dark gray", "Dunkelgrau");
            case WHITE -> Lang.t("White", "Weiß");
            case AQUA -> Lang.t("Aqua", "Hellblau");
            case PINK -> Lang.t("Pink", "Pink");
            case VIOLET -> Lang.t("Violet", "Violett");
            case CRIMSON -> Lang.t("Crimson", "Purpurrot");
            case RAINBOW -> Lang.t("Rainbow", "Regenbogen");
        };
    }

    /** Höchstzahl je Lootrun, wo es eine gibt (Quelle: wissen/lootrun.md). */
    private static int limit(LootrunBeaconKind kind) {
        return switch (kind) {
            case BLUE -> 30;
            case GRAY -> 3;
            case DARK_GRAY, CRIMSON -> 2;
            case WHITE -> 1;
            default -> 0;
        };
    }

    /** Gewählte Leuchtfeuer: Farbfeld, Name, Anzahl; nur Farben, die schon vorkamen. */
    private static void beacons(GuiGraphicsExtractor g, Overlay o, float scale) {
        Font font = font();
        var model = Models.LootrunBeacon;
        List<LootrunBeaconKind> kinds = new ArrayList<>();
        List<String> counts = new ArrayList<>();
        int names = 0;
        int right = 0;
        for (LootrunBeaconKind kind : LootrunBeaconKind.values()) {
            int n = model.getBeaconCount(kind);
            if (n == 0) continue;
            String count = limit(kind) > 0 ? n + "/" + limit(kind) : String.valueOf(n);
            int active = kind == LootrunBeaconKind.ORANGE ? model.getActiveOrangeBeacons()
                    : kind == LootrunBeaconKind.RAINBOW ? model.getActiveRainbowBeacons()
                    : kind == LootrunBeaconKind.RED ? model.getRedBeaconTaskCount() : 0;
            if (active > 0 && kind == LootrunBeaconKind.ORANGE) {
                count += Lang.t(" · " + active + " active, next ends in " + model.getChallengesTillNextOrangeExpires(),
                        " · " + active + " aktiv, nächstes endet in " + model.getChallengesTillNextOrangeExpires());
            } else if (active > 0) {
                count += Lang.t(" · " + active + " left", " · noch " + active);
            }
            kinds.add(kind);
            counts.add(count);
            names = Math.max(names, font.width(name(kind)));
            right = Math.max(right, font.width(count));
        }
        if (kinds.isEmpty()) return;
        String[] head = head(o);
        int w = Math.max(16 + names + 8 + right, 18 + font.width(head[1])) + 5;
        int h = 17 + kinds.size() * 10;
        open(g, o, w, h, scale);
        plate(g, w, h, GOLD);
        title(g, font, head[0], head[1], w);
        for (int i = 0; i < kinds.size(); i++) {
            int y = 16 + i * 10;
            g.fill(6, y, 14, y + 8, 0xFF000000);
            g.fill(7, y + 1, 13, y + 7, Beams.solid(kinds.get(i).getDisplayColor()));
            g.text(font, name(kinds.get(i)), 17, y, TEXT, true);
            g.text(font, counts.get(i), 17 + names + 8, y, TITLE, true);
        }
        g.pose().popMatrix();
    }

    // ------------------------------------------------------------- Bomben

    private static List<BombInfo> bombs = List.of();
    private static long bombsAt;
    private static long bombsDrawn;

    private static String item(BombType type) {
        return switch (type) {
            case COMBAT_XP -> "diamond_sword";
            case DUNGEON -> "wither_skeleton_skull";
            case LOOT -> "emerald";
            case LOOT_CHEST -> "chest";
            case PROFESSION_XP -> "experience_bottle";
            case PROFESSION_SPEED -> "golden_pickaxe";
        };
    }

    /** Steht diese Bombe schon in der Liste? Dann zeigt unsere Bomben-Uhr sie nicht noch einmal. */
    static boolean listed(String type, String world) {
        if (System.currentTimeMillis() - bombsDrawn > 500) return false;
        for (BombInfo b : bombs) {
            if (b.server().equals(world) && b.bomb().getDisplayName().equalsIgnoreCase(type)) return true;
        }
        return false;
    }

    /** Gemeldete Bomben: Symbol, Art, Welt (die eigene grün), Restzeit als Text und Balken. */
    public static boolean bombs(GuiGraphicsExtractor g, Overlay o, float scale, boolean group, BombSortOrder order, int max,
                                boolean own, Map<BombType, Supplier<Boolean>> shown) {
        if (!Store.state.ownHud) return false;
        long now = System.currentTimeMillis();
        if (now - bombsAt > 500) {
            bombsAt = now;
            bombs = Models.Bomb.getBombBellStream(group, order, max, own).filter(b -> {
                Supplier<Boolean> wanted = shown.get(b.bomb());
                return wanted != null && wanted.get();
            }).toList();
        }
        if (bombs.isEmpty()) return true;
        bombsDrawn = now;
        Font font = font();
        int names = 0;
        int worlds = 0;
        int times = 0;
        for (BombInfo b : bombs) {
            names = Math.max(names, font.width(b.bomb().getDisplayName()));
            worlds = Math.max(worlds, font.width(b.server()));
            times = Math.max(times, font.width(clock(b.getRemainingLong())));
        }
        int w = 18 + names + 8 + worlds + 8 + times + 5;
        int h = 3 + bombs.size() * 14;
        String here = Bombs.world();
        open(g, o, w, h, scale);
        plate(g, w, h, 0xFFC9403A);
        for (int i = 0; i < bombs.size(); i++) {
            BombInfo b = bombs.get(i);
            int y = 3 + i * 14;
            long left = b.getRemainingLong();
            String time = clock(left);
            Ui.bigItem(g, Ui.icon(item(b.bomb())), 5, y, 0.625f);
            g.text(font, b.bomb().getDisplayName(), 18, y, TEXT, true);
            g.text(font, b.server(), 18 + names + 8, y, b.server().equals(here) ? 0xFF7BE36B : MUTED, true);
            g.text(font, time, w - 5 - font.width(time), y, TITLE, true);
            double part = b.length() <= 0 ? 0 : left / (b.length() * 60_000.0);
            g.fill(18, y + 10, w - 5, y + 11, 0xFF2A2531);
            g.fill(18, y + 10, 18 + (int) ((w - 23) * Math.max(0, Math.min(1, part))), y + 11,
                    part > 0.25 ? GOLD : 0xFFE0563F);
        }
        g.pose().popMatrix();
        return true;
    }

    /** Restzeit als m:ss. */
    static String clock(long ms) {
        long s = Math.max(0, ms) / 1000;
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    // ------------------------------------------------------------- Meldungen

    private static final Map<String, List<FormattedCharSequence>> SPLIT = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<FormattedCharSequence>> eldest) {
            return size() > 48;
        }
    };

    /** Meldungen untereinander, jede auf ihrem Schild; der Streifen steht an der Außenkante. */
    public static boolean messages(GuiGraphicsExtractor g, float x, float y, List<TextRenderTask> texts, float width,
                                   float height, HorizontalAlignment across, VerticalAlignment down, float scale) {
        if (!Store.state.ownHud) return false;
        Font font = font();
        int max = Math.max(60, (int) (width / scale) - 10);
        List<List<FormattedCharSequence>> rows = new ArrayList<>();
        int total = 0;
        for (TextRenderTask task : texts) {
            StyledText text = task.getText();
            if (text.isBlank()) continue;
            List<FormattedCharSequence> split = SPLIT.computeIfAbsent(max + "|" + text.getString(),
                    k -> font.split(text.getComponent(), max));
            rows.add(split);
            total += split.size() * 10 + 6;
        }
        if (rows.isEmpty()) return true;
        // Füllt Wynntils oben mit leeren Zeilen auf, sollen die Meldungen von unten nach oben wachsen
        if (texts.getFirst().getText().isBlank()) down = VerticalAlignment.BOTTOM;
        float top = Math.max(2, Math.min(g.guiHeight() - total * scale, down(y, height, total * scale, down)));
        g.pose().pushMatrix();
        g.pose().translate(x, top);
        g.pose().scale(scale, scale);
        int full = Math.round(width / scale);
        int at = 0;
        for (List<FormattedCharSequence> row : rows) {
            int w = 0;
            for (FormattedCharSequence line : row) w = Math.max(w, font.width(line));
            w += 10;
            int h = row.size() * 10 + 4;
            int l = across == HorizontalAlignment.LEFT ? 0 : across == HorizontalAlignment.RIGHT ? full - w : (full - w) / 2;
            boolean right = across == HorizontalAlignment.RIGHT;
            g.fill(l, at, l + w, at + h, BACK);
            g.fill(right ? l + w - 2 : l, at, right ? l + w : l + 2, at + h, GOLD);
            for (int i = 0; i < row.size(); i++) g.text(font, row.get(i), l + (right ? 4 : 6), at + 3 + i * 10, TEXT, true);
            at += h + 2;
        }
        g.pose().popMatrix();
        return true;
    }

    // ------------------------------------------------------------- Abklingzeiten

    /** Symbol je Fähigkeit, nach dem Namen in der Liste von Wynntils. */
    private static final Map<String, String> ABILITIES = Map.ofEntries(
            Map.entry("ARCANE_SPEED", "sugar"), Map.entry("ARMOUR_BREAKER", "iron_axe"), Map.entry("BAKALS_GRASP", "dragon_breath"),
            Map.entry("BAMBOOZLE", "firework_star"), Map.entry("BILLOWING_DEATH", "wither_rose"), Map.entry("BOILING_BLOOD", "redstone"),
            Map.entry("BURIED_LIGHT", "glowstone_dust"), Map.entry("BURNING_SIGIL", "blaze_powder"), Map.entry("CHILLING_SNARE", "cobweb"),
            Map.entry("CLEANSING_BREEZE", "feather"), Map.entry("COURSING_RESTRAINTS", "iron_chain"), Map.entry("DEFLAGRATE", "fire_charge"),
            Map.entry("DEVITALIZE", "fermented_spider_eye"), Map.entry("DIMENSIONAL_TEAR", "ender_pearl"), Map.entry("DISPLACEMENT", "chorus_fruit"),
            Map.entry("FIERCE_STOMP", "iron_boots"), Map.entry("FIRE_CREEP", "magma_cream"), Map.entry("FORTIFIED_FORMATION", "iron_chestplate"),
            Map.entry("FORTITUDE", "shield"), Map.entry("FREEZING_SIGIL", "snowball"), Map.entry("GHOSTLY_TRIGGER", "ghast_tear"),
            Map.entry("HEAVENLY_TRUMPET", "goat_horn"), Map.entry("HOP", "rabbit_foot"), Map.entry("JUDRAJIM", "totem_of_undying"),
            Map.entry("LEAP", "slime_ball"), Map.entry("LUSTER_PURGE", "prismarine_crystals"), Map.entry("MANTLE_OF_THE_BOVEMISTS", "leather_chestplate"),
            Map.entry("MIRAGE", "glass_bottle"), Map.entry("MIRROR_IMAGE", "armor_stand"), Map.entry("OVERCHARGE", "lightning_rod"),
            Map.entry("PARTING_GIFT", "tnt"), Map.entry("PROVOKE", "bell"), Map.entry("PURIFICATION", "milk_bucket"),
            Map.entry("RADIANCE", "nether_star"), Map.entry("REPEL", "piston"), Map.entry("RIFT_RUPTURE", "end_crystal"),
            Map.entry("RIFTBOUND", "ender_eye"), Map.entry("SANDBAGGING", "sand"), Map.entry("SECOND_CHANCE", "golden_apple"),
            Map.entry("SHADOW_DANCE", "black_dye"), Map.entry("SHADOW_PROJECTION", "echo_shard"), Map.entry("STRIDES_OF_HERESY", "netherite_boots"),
            Map.entry("SUNFLARE", "sunflower"), Map.entry("VANISH", "phantom_membrane"), Map.entry("VIOLENT_VORTEX", "wind_charge"));

    /** Item-Platz mit Symbol; die Abdeckung sinkt wie bei Minecraft-Items, darunter die Restzeit. */
    public static boolean cooldown(GuiGraphicsExtractor g, AbilityCooldown c, float x, float y) {
        if (!Store.state.ownHud) return false;
        float left = Models.Ability.getInterpolatedCooldown(c);
        float part = c.getMaxSeconds() <= 0 ? 0 : Math.max(0, Math.min(1, left / c.getMaxSeconds()));
        int l = Math.round(x) + 1;
        int t = Math.round(y);
        g.fill(l - 1, t - 1, l + 21, t + 21, 0xFF000000);
        Ui.slot(g, l, t, 20, 0);
        Ui.bigItem(g, Ui.icon(ABILITIES.getOrDefault(c.name(), "clock")), l + 2, t + 2, 1f);
        int cover = Math.round(18 * part);
        g.fill(l + 1, t + 19 - cover, l + 19, t + 19, 0xA0100E14);
        if (cover > 0 && cover < 18) g.fill(l + 1, t + 19 - cover, l + 19, t + 20 - cover, GOLD);
        Font font = font();
        String time = left >= 10 ? String.valueOf((int) Math.ceil(left)) : String.format(Locale.ROOT, "%.1f", left);
        g.text(font, time, l + 10 - font.width(time) / 2, t + 22, left < 3 ? 0xFF7BE36B : TEXT, true);
        return true;
    }

    // ------------------------------------------------------------- Reittier und Zeitrennen

    /** Zwei stehende Balken: Energie (Zucker) und Robustheit (Schild). */
    public static boolean mount(GuiGraphicsExtractor g, float x, float y) {
        if (!Store.state.ownHud) return false;
        CappedValue energy = Models.Mount.getCurrentMountEnergy().orElse(null);
        CappedValue tough = Models.Mount.getCurrentMountToughness().orElse(null);
        if (energy == null || tough == null) return true;
        int l = Math.round(x) - 2;
        int t = Math.round(y);
        Ui.panel(g, l, t, 28, 66);
        upright(g, l + 5, t + 5, energy, 0xFF5BC24A);
        upright(g, l + 16, t + 5, tough, 0xFF5A9BE0);
        Ui.bigItem(g, Ui.icon("sugar"), l + 4, t + 53, 0.5625f);
        Ui.bigItem(g, Ui.icon("shield"), l + 15, t + 53, 0.5625f);
        return true;
    }

    /** Stehender Balken mit Kerben; im letzten Viertel rot. */
    private static void upright(GuiGraphicsExtractor g, int x, int y, CappedValue value, int color) {
        double part = value.max() <= 0 ? 0 : Math.max(0, Math.min(1, value.current() / (double) value.max()));
        int full = (int) Math.round(46 * part);
        g.fill(x - 1, y - 1, x + 8, y + 47, 0xFF000000);
        g.fill(x, y, x + 7, y + 46, Ui.SLOT);
        g.fill(x, y + 46 - full, x + 7, y + 46, part <= 0.25 ? 0xFFE0563F : color);
        g.fill(x, y + 46 - full, x + 1, y + 46, 0x50FFFFFF);
        for (int i = 1; i < 4; i++) g.fill(x, y + i * 46 / 4, x + 7, y + i * 46 / 4 + 1, 0x80000000);
    }

    /** Laufendes Zeitrennen: Name, Zeit, Punkte mit Balken, Zeit am letzten Punkt. */
    public static boolean trial(GuiGraphicsExtractor g, Overlay o) {
        if (!Store.state.ownHud) return false;
        var run = Models.TimeTrial.getCurrentTimeTrial();
        if (run == null) return true;
        Font font = font();
        CappedValue points = run.getCheckpoints();
        long last = Models.TimeTrial.getPreviousCheckpointTime();
        String name = run.getTimeTrialName() == null ? Lang.t("Time trial", "Zeitrennen") : run.getTimeTrialName();
        String count = points == null ? "" : points.current() + "/" + points.max();
        String before = last > 0 ? Lang.t("Last: ", "Zuletzt: ") + exact(last) : "";
        String time = exact(run.getElapsedTime());
        int w = Math.max(Math.max(18 + font.width(name), 12 + font.width(time) + font.width(count) + 8),
                6 + font.width(before)) + 6;
        int h = before.isEmpty() ? 33 : 43;
        open(g, o, w, h, 1);
        plate(g, w, h, 0xFF3E6FC4);
        title(g, font, "clock", name, w);
        g.text(font, time, 6, 17, 0xFFFFFFFF, true);
        g.text(font, count, w - 5 - font.width(count), 17, TITLE, true);
        if (points != null) {
            bar(g, 7, 28, w - 13, 2, points.max() <= 0 ? 0 : points.current() / (double) points.max(), 0xFF5A9BE0);
        }
        if (!before.isEmpty()) g.text(font, before, 6, 33, MUTED, true);
        g.pose().popMatrix();
        return true;
    }

    /** Zeit als m:ss.hh, unter einer Minute s.hh. */
    static String exact(long ms) {
        long m = ms / 60_000;
        long s = ms / 1000 % 60;
        long c = ms / 10 % 100;
        return m > 0 ? String.format(Locale.ROOT, "%d:%02d.%02d", m, s, c) : String.format(Locale.ROOT, "%d.%02d", s, c);
    }

    // ------------------------------------------------------------- Test

    /** Für Tests: Fehler in Platzwahl, Zeiten und Symbolen, leer wenn alles stimmt. */
    public static String problems() {
        StringBuilder out = new StringBuilder();
        List<Spot> above = List.of(new Spot(0, 0, 5, 300, 100, 40, 0), new Spot(1, 1, 5, 343, 80, 30, 0));
        int[] a = free(above, 5, 320, 90, 50, 960, 540);
        if (a[0] != 5 || a[1] != 376) out.append("Platz unten ").append(a[0]).append('/').append(a[1]).append("; ");
        int[] b = free(above, 5, 320, 90, 50, 960, 400);
        if (b[0] != 89 || b[1] != 348) out.append("Platz daneben ").append(b[0]).append('/').append(b[1]).append("; ");
        int[] c = free(List.of(), 900, 20, 100, 50, 960, 540);
        if (c[0] != 858 || c[1] != 20) out.append("Rand; ");
        if (!clock(192_400).equals("3:12") || !clock(-5).equals("0:00")) out.append("Restzeit; ");
        if (!exact(21_657).equals("21.65") || !exact(63_470).equals("1:03.47")) out.append("Rennzeit; ");
        List<String> items = new ArrayList<>(List.of("filled_map", "iron_sword", "compass", "beacon", "nether_star",
                "stone_bricks", "clock", "sugar", "shield"));
        for (AbilityCooldown ability : AbilityCooldown.values()) {
            String item = ABILITIES.get(ability.name());
            if (item == null) out.append("Fähigkeit ").append(ability).append("; ");
            else items.add(item);
        }
        for (BombType type : BombType.values()) items.add(item(type));
        for (String image : WorldSigns.taskItems()) if (!MapIcons.exists(image)) out.append("Bild ").append(image).append("; ");
        for (String item : items) {
            if (Plates.class.getResource("/assets/minecraft/items/" + item + ".json") == null) out.append("Item ").append(item).append("; ");
        }
        return out.toString();
    }
}
