package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.activities.type.ActivityInfo;
import com.wynntils.models.activities.type.ActivityRewardType;
import com.wynntils.models.activities.type.ActivityStatus;
import com.wynntils.models.activities.type.ActivityTrackingState;
import com.wynntils.models.activities.type.ActivityType;
import com.wynntils.screens.activities.widgets.ContentBookActionWidget;
import com.wynntils.screens.activities.widgets.ContentBookWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Das Abenteuerbuch: Quests, Höhlen, Dungeons und Entdeckungen mit den Symbolen unserer Karte links und einer festen
 * Detail-Tafel rechts. Wir legen nur Plätze fest und zeichnen; jeder Klick des Spielers geht unverändert an genau den
 * Eintrag, auf den er zeigt. Copyright (c) 2026 WynnPath.
 */
public final class Journal {
    private static final int ROWS = 9;
    private static final int ROW = 18;
    private static final int TOP = 46;
    private static final int HEIGHT = TOP + ROWS * ROW + 26;
    /** Das Suchfeld von Wynntils ragt so weit nach links über seine Position hinaus. */
    private static final int SEARCH_EDGE = 15;

    private Journal() {}

    /** Alles, was das Fenster gerade zeigt. */
    public record View(List<ContentBookWidget> entries, Collection<ContentBookActionWidget> actions, ActivityInfo tracked,
                       boolean tutorial, boolean up, boolean down, AbstractWidget upButton, AbstractWidget downButton,
                       AbstractWidget search) {}

    private static Field infoField;
    private static Field matchField;
    private static Method compass;
    private static Method map;
    private static boolean broken;

    private static boolean ready() {
        if (infoField != null || broken) return !broken;
        try {
            matchField = ContentBookWidget.class.getDeclaredField("searchMatch");
            compass = ContentBookWidget.class.getDeclaredMethod("canSetCompass");
            map = ContentBookWidget.class.getDeclaredMethod("canOpenMap");
            Field info = ContentBookWidget.class.getDeclaredField("activityInfo");
            matchField.setAccessible(true);
            compass.setAccessible(true);
            map.setAccessible(true);
            info.setAccessible(true);
            infoField = info;
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            LoggerFactory.getLogger("wynnpath").warn("Abenteuerbuch: Wynntils hat sich geändert", e);
        }
        return !broken;
    }

    /** Für Tests: findet die Mod alles, was sie im Fenster braucht? */
    public static boolean works() {
        return ready();
    }

    private static <T> T call(java.util.concurrent.Callable<T> read, T fallback) {
        try {
            return read.call();
        } catch (Exception e) {
            return fallback;
        }
    }

    /** Plätze im Fenster: x, y, Breite, Spaltenbreite, x und Breite der Tafel. */
    record Layout(int x, int y, int w, int col, int side, int sideW) {
        static Layout of(int width, int height) {
            int w = Math.min(width - 8, 500);
            int col = Math.min(150, (w - 24) * 3 / 10);
            int x = (width - w) / 2;
            int side = x + 8 + 2 * (col + 2) + 6;
            return new Layout(x, Math.max(2, (height - HEIGHT) / 2), w, col, side, x + w - 8 - side);
        }
    }

    /** Zeichnet das Buch; false = Wynntils zeichnet selbst. */
    public static boolean draw(GuiGraphicsExtractor g, Screen screen, View view) {
        if (!Store.state.ownSkin || !ready()) return false;
        Font font = Minecraft.getInstance().font;
        Layout at = Layout.of(screen.width, screen.height);
        int x = at.x;
        int y = at.y;
        int mx = g.mouseX();
        int my = g.mouseY();
        Ui.panel(g, x, y, at.w, HEIGHT);

        // Kopf: Titel und Weg zum nächsten Level
        Ui.text(g, font, Lang.t("Adventure journal", "Abenteuerbuch"), x + 8, y + 7, Ui.GOLD);
        var level = Models.CombatXp.getCombatLevel();
        if (!level.isAtCap()) {
            String xp = Lang.t(number(Models.CombatXp.getXpPointsNeededToLevelUp()) + " XP to level " + (level.current() + 1),
                    "Noch " + number(Models.CombatXp.getXpPointsNeededToLevelUp()) + " XP bis Level " + (level.current() + 1));
            Ui.text(g, font, xp, x + at.w - 8 - font.width(xp), y + 7, Ui.MUTED);
        }

        // Suche und die Knöpfe des Servers (Filter, Sortieren, Fortschritt, Gespräche)
        place(view.search, x + 8 + SEARCH_EDGE, y + 20, 235, 20);
        view.search.extractRenderState(g);
        int bx = x + at.w - 8;
        List<ContentBookActionWidget> actions = new ArrayList<>(view.actions);
        for (int i = actions.size() - 1; i >= 0; i--) {
            ContentBookActionWidget action = actions.get(i);
            bx -= 22;
            place(action, bx + 2, y + 22, 16, 16);
            boolean hover = action.isMouseOver(mx, my);
            Ui.slot(g, bx, y + 20, 20, hover ? 0xFFFFFFFF : 0);
            action.extractRenderState(g);
            if (hover) {
                g.setTooltipForNextFrame(font, action.getTooltipLines().stream()
                        .map(net.minecraft.network.chat.Component::getVisualOrderText).toList(), mx, my);
            }
        }

        // Einträge in zwei Spalten
        ContentBookWidget pointed = null;
        for (int i = 0; i < view.entries.size(); i++) {
            ContentBookWidget entry = view.entries.get(i);
            int ex = x + 8 + i % 2 * (at.col + 2);
            int ey = y + TOP + i / 2 * ROW;
            place(entry, ex, ey, at.col, ROW - 2);
            boolean hover = entry.isMouseOver(mx, my);
            if (hover) pointed = entry;
            entry(g, font, info(entry), ex, ey, at.col, hover);
            if (view.tutorial) g.outline(ex, ey, at.col, ROW - 2, Ui.RED);
            if (!call(() -> matchField.getBoolean(entry), true)) g.fill(ex, ey, ex + at.col, ey + ROW - 2, 0xA0000000);
        }

        // Blättern
        int fy = y + TOP + ROWS * ROW + 3;
        int half = at.col;
        arrow(g, font, view.upButton, view.up, Lang.t("Up", "Hoch"), x + 8, fy, half, mx, my);
        arrow(g, font, view.downButton, view.down, Lang.t("Down", "Runter"), x + 10 + half, fy, half, mx, my);

        // Der Menü-Reiter von Wynntils bleibt weg, auch für Klicks
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget w && child.getClass().getSimpleName().equals("WynntilsMenuTag")) w.setX(-1000);
        }

        // Tafel: worauf man zeigt, sonst was gerade verfolgt wird
        int sy = y + TOP;
        int sh = ROWS * ROW + 18;
        g.fill(at.side, sy, at.side + at.sideW, sy + sh, 0xFF1D1A21);
        g.outline(at.side, sy, at.sideW, sh, 0xFF0B090D);
        ActivityInfo shown = pointed != null ? info(pointed) : view.tracked;
        g.enableScissor(at.side + 1, sy + 1, at.side + at.sideW - 1, sy + sh - 1);
        if (shown == null) {
            Ui.paragraph(g, font, Lang.t("Point at an entry to see details here. Click it to track it.",
                    "Zeig auf einen Eintrag, dann stehen hier die Details. Mit einem Klick verfolgst du ihn."),
                    at.side + 7, sy + 8, at.sideW - 14, Ui.MUTED);
        } else {
            details(g, font, shown, pointed, at.side + 7, sy + 7, at.sideW - 14, sy + sh - 6);
        }
        g.disableScissor();
        return true;
    }

    private static ActivityInfo info(ContentBookWidget entry) {
        return call(() -> (ActivityInfo) infoField.get(entry), null);
    }

    private static void place(AbstractWidget widget, int x, int y, int w, int h) {
        widget.setX(x);
        widget.setY(y);
        widget.setWidth(w);
        widget.setHeight(h);
    }

    private static void arrow(GuiGraphicsExtractor g, Font font, AbstractWidget button, boolean active, String label,
                              int x, int y, int w, int mx, int my) {
        place(button, x, y, w, 15);
        boolean hover = active && button.isMouseOver(mx, my);
        g.fill(x - 1, y - 1, x + w + 1, y + 16, 0xFF000000);
        g.fill(x, y, x + w, y + 15, active ? hover ? 0xFF5B5465 : Ui.STONE_LIGHT : 0xFF26222B);
        g.fill(x, y, x + w, y + 1, active ? 0xFF6E6779 : 0xFF302B36);
        g.fill(x, y + 13, x + w, y + 15, 0xFF1C1820);
        Ui.text(g, font, label, x + (w - font.width(label)) / 2, y + 3, active ? Ui.TEXT : 0xFF5E5867);
    }

    private static void entry(GuiGraphicsExtractor g, Font font, ActivityInfo info, int x, int y, int w, boolean hover) {
        if (info == null) return;
        MapIcons.Icon icon = WorldSigns.icon(info.type());
        boolean tracked = info.trackingState() == ActivityTrackingState.TRACKED;
        boolean closed = info.status() == ActivityStatus.UNAVAILABLE;
        Ui.row(g, x, y, w, ROW - 2, icon.color(), tracked, hover);
        MapIcons.draw(g, icon.image(), x + 5, y + 1.5f, 0.8f);
        String right = info.status() == ActivityStatus.COMPLETED ? "✔" : info.status() == ActivityStatus.STARTED ? "…" : level(info);
        int rw = right.isEmpty() ? 0 : font.width(right) + 5;
        boolean low = info.requirements() != null && info.requirements().level() != null && !info.requirements().level().b();
        Ui.text(g, font, right, x + w - rw, y + 4, info.status() == ActivityStatus.COMPLETED ? Ui.GREEN
                : info.status() == ActivityStatus.STARTED ? Ui.GOLD : low ? Ui.RED : Ui.MUTED);
        Ui.text(g, font, Ui.cut(font, info.name(), w - 24 - rw), x + 21, y + 4, closed ? Ui.MUTED : tracked ? Ui.GOLD : Ui.TEXT);
    }

    private static String level(ActivityInfo info) {
        if (info.requirements() == null || info.requirements().level() == null) return "";
        int level = info.requirements().level().a();
        return level > 0 ? String.valueOf(level) : "";
    }

    private static void details(GuiGraphicsExtractor g, Font font, ActivityInfo info, ContentBookWidget entry, int x, int y,
                                int w, int bottom) {
        MapIcons.Icon icon = WorldSigns.icon(info.type());
        MapIcons.draw(g, icon.image(), x, y + 1, 1f);
        int cy = Ui.paragraph(g, font, info.name(), x + 22, y, w - 22, Ui.GOLD);
        Ui.text(g, font, Ui.cut(font, type(info.type()), w - 22), x + 22, cy, Ui.CYAN);
        cy = Math.max(cy + 11, y + 20);
        Ui.divider(g, x, cy, w);
        cy += 7;

        boolean tracked = info.trackingState() == ActivityTrackingState.TRACKED;
        String state = tracked ? Lang.t("You are tracking this", "Verfolgst du gerade") : status(info.status());
        int color = tracked || info.status() == ActivityStatus.STARTED ? Ui.GOLD
                : info.status() == ActivityStatus.UNAVAILABLE ? Ui.RED : Ui.GREEN;
        cy = Ui.paragraph(g, font, state, x, cy, w, color) + 2;

        // Bedingungen, erfüllt grün, sonst rot
        var needs = info.requirements();
        if (needs != null) {
            if (needs.level() != null && needs.level().a() > 0) cy = need(g, font, "Level " + needs.level().a(), needs.level().b(), x, cy, w);
            for (var p : needs.professionLevels()) cy = need(g, font, p.a().a().getDisplayName() + " " + p.a().b(), p.b(), x, cy, w);
            for (var q : needs.quests()) cy = need(g, font, q.a(), q.b(), x, cy, w);
        }
        List<String> facts = new ArrayList<>();
        info.distance().ifPresent(d -> facts.add(distance(d.name())));
        info.length().ifPresent(l -> facts.add(length(l.name())));
        info.difficulty().ifPresent(d -> facts.add(difficulty(d.name())));
        if (!facts.isEmpty()) cy = Ui.paragraph(g, font, String.join(" · ", facts), x, cy, w, Ui.TEXT) + 3;

        // Was man damit machen kann, steht fest unten
        List<String> hints = new ArrayList<>();
        if (entry != null) {
            hints.add(call(() -> (Boolean) compass.invoke(entry), false) ? Lang.t("Left: set waypoint", "Links: Wegpunkt setzen")
                    : tracked ? Lang.t("Left: stop tracking", "Links: nicht mehr verfolgen") : Lang.t("Left: track", "Links: verfolgen"));
            if (call(() -> (Boolean) map.invoke(entry), false)) hints.add(Lang.t("Middle: show on map", "Mitte: auf der Karte zeigen"));
            hints.add(Lang.t("Right: open wiki", "Rechts: Wiki öffnen"));
            if (info.type().supportsFastTravel() && info.status() == ActivityStatus.AVAILABLE) {
                hints.add(Lang.t("Shift + right: fast travel", "Shift + rechts: Schnellreise"));
            }
        }
        int end = bottom - hints.size() * 10 - (hints.isEmpty() ? 0 : 6);

        if (!info.rewards().isEmpty() && cy + 20 <= end) {
            Ui.text(g, font, Lang.t("Rewards", "Belohnung"), x, cy, Ui.GOLD);
            cy += 11;
            for (var reward : info.rewards().entrySet()) {
                int c = reward.getKey() == ActivityRewardType.XP ? Ui.GREEN : reward.getKey() == ActivityRewardType.EMERALDS ? 0xFF6BCB57
                        : reward.getKey() == ActivityRewardType.ACCESS ? Ui.CYAN : Ui.TEXT;
                for (var line : reward.getValue()) {
                    for (var part : Ui.split(font, clean(line.getStringWithoutFormatting()), w)) {
                        if (cy + 10 > end) break;
                        g.text(font, part, x, cy, c, true);
                        cy += 10;
                    }
                }
            }
            cy += 3;
        }
        if (info.description().isPresent()) {
            for (var part : Ui.split(font, clean(info.description().get().getStringWithoutFormatting()), w)) {
                if (cy + 10 > end) break;
                g.text(font, part, x, cy, Ui.MUTED, true);
                cy += 10;
            }
        }
        if (hints.isEmpty()) return;
        Ui.divider(g, x, end, w);
        for (int i = 0; i < hints.size(); i++) Ui.text(g, font, Ui.cut(font, hints.get(i), w), x, end + 7 + i * 10, Ui.CYAN);
    }

    private static int need(GuiGraphicsExtractor g, Font font, String text, boolean met, int x, int y, int w) {
        return Ui.paragraph(g, font, (met ? "✔ " : "✘ ") + text, x, y, w, met ? Ui.GREEN : Ui.RED) + 1;
    }

    /** Zeichen aus den Symbol-Schriften des Servers entfernen. */
    static String clean(String text) {
        return text.replaceAll("[\\uE000-\\uF8FF]|[\\uD800-\\uDFFF]", "").replaceAll("\\s+", " ").trim();
    }

    private static String number(int value) {
        String plain = String.format(Locale.ROOT, "%,d", value);
        return Lang.de() ? plain.replace(',', '.') : plain;
    }

    private static String status(ActivityStatus status) {
        return switch (status) {
            case STARTED -> Lang.t("Started", "Begonnen");
            case AVAILABLE -> Lang.t("Can be started", "Kann gestartet werden");
            case UNAVAILABLE -> Lang.t("Still locked", "Noch gesperrt");
            case COMPLETED -> Lang.t("Completed", "Geschafft");
        };
    }

    static String type(ActivityType type) {
        return switch (type) {
            case RECOMMENDED -> Lang.t("Recommended", "Empfohlen");
            case QUEST -> "Quest";
            case STORYLINE_QUEST -> Lang.t("Story quest", "Haupt-Quest");
            case MINI_QUEST -> "Mini-Quest";
            case WORLD_EVENT -> Lang.t("World event", "Welt-Ereignis");
            case SECRET_DISCOVERY -> Lang.t("Secret discovery", "Geheime Entdeckung");
            case WORLD_DISCOVERY -> Lang.t("World discovery", "Welt-Entdeckung");
            case TERRITORIAL_DISCOVERY -> Lang.t("Territorial discovery", "Gebiets-Entdeckung");
            case CAVE -> Lang.t("Cave", "Höhle");
            case DUNGEON -> "Dungeon";
            case RAID -> "Raid";
            case BOSS_ALTAR -> Lang.t("Boss altar", "Boss-Altar");
            case LOOTRUN_CAMP -> Lang.t("Lootrun camp", "Lootrun-Lager");
            case MOUNT_ENCLOSURE -> Lang.t("Mount enclosure", "Reittier-Gehege");
            case TIME_TRIAL -> Lang.t("Time trial", "Zeitrennen");
        };
    }

    private static String distance(String name) {
        return switch (name) {
            case "VERY_NEAR" -> Lang.t("very near", "sehr nah");
            case "NEAR" -> Lang.t("near", "nah");
            case "MEDIUM" -> Lang.t("some way off", "etwas entfernt");
            default -> Lang.t("far away", "weit weg");
        };
    }

    private static String length(String name) {
        return switch (name) {
            case "SHORT" -> Lang.t("short", "kurz");
            case "LONG" -> Lang.t("long", "lang");
            default -> Lang.t("medium length", "mittellang");
        };
    }

    private static String difficulty(String name) {
        return switch (name) {
            case "EASY" -> Lang.t("easy", "leicht");
            case "HARD" -> Lang.t("hard", "schwer");
            default -> Lang.t("medium", "mittel");
        };
    }

    /** Für Tests: Überschneidungen und Ränder bei üblichen Fenstergrößen, leer wenn alles passt. */
    public static String problems() {
        StringBuilder out = new StringBuilder();
        for (int[] size : new int[][]{{427, 240}, {480, 270}, {640, 360}, {960, 540}}) {
            Layout at = Layout.of(size[0], size[1]);
            if (at.x < 0 || at.y < 0 || at.y + HEIGHT > size[1] || at.sideW < 110 || at.x + at.w > size[0]) {
                out.append(size[0]).append('x').append(size[1]).append(' ').append(at).append("; ");
            }
            if (8 + 249 + 4 * 22 + 8 > at.w) out.append("Suche und Knöpfe überdecken sich; ");
        }
        for (ActivityType type : ActivityType.values()) {
            if (!MapIcons.exists(WorldSigns.icon(type).image())) out.append("Bild ").append(type).append("; ");
        }
        return out.toString();
    }
}
