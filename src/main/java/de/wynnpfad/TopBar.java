package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.activities.type.ActivityType;
import com.wynntils.models.marker.type.MarkerInfo;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Kompass, Quest-Zeile und Gebietsschild. Sie stehen dort, wo der Spieler die Anzeigen in Wynntils hingestellt hat, und
 * sind nur sichtbar, wenn diese es wären. Copyright (c) 2026 WynnPath.
 */
public final class TopBar {
    /** Höhe des Kompasses. */
    private static final int HEIGHT = 28;
    /** Sichtbarer Winkel auf dem Band, links und rechts der Mitte. */
    private static final int VIEW = 75;

    private static int compassLeft;
    private static int compassBottom;
    private static long compassAt;

    private TopBar() {}

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    /** Winkel von a nach b, zwischen -180 und 180. */
    static float turn(float from, float to) {
        float d = (to - from) % 360;
        return d > 180 ? d - 360 : d < -180 ? d + 360 : d;
    }

    /** Blickwinkel zu einem Ort, wie Minecraft zählt: 0 = Süden, 90 = Westen. */
    static float bearing(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** Für Tests: Fehler in der Kompass-Rechnung und den Ziel-Symbolen, leer wenn alles stimmt. */
    public static String problems() {
        StringBuilder out = new StringBuilder();
        // dx, dz, erwarteter Winkel: Süden, Westen, Norden, Osten
        double[][] sides = {{0, 1, 0}, {-1, 0, 90}, {0, -1, 180}, {1, 0, -90}};
        for (double[] s : sides) {
            if (Math.abs(turn((float) s[2], bearing(s[0], s[1]))) > 0.01) out.append("Winkel ").append(s[2]).append("; ");
        }
        if (turn(170, -170) != 20 || turn(-170, 170) != -20 || turn(725, 0) != -5) out.append("Drehung; ");
        for (ActivityType type : ActivityType.values()) {
            MapIcons.Icon icon = WorldSigns.icon(type.getTexture());
            if (icon == null || !MapIcons.exists(icon.image())) out.append("Symbol ").append(type).append("; ");
        }
        return out.toString();
    }

    /** Himmelsrichtungen ab Süden im Uhrzeigersinn, alle 45 Grad. */
    private static String[] names() {
        return new String[]{"S", "SW", "W", "NW", "N", Lang.t("NE", "NO"), Lang.t("E", "O"), Lang.t("SE", "SO")};
    }

    /** Steinrahmen mit laufendem Kompassband, darunter die Koordinaten. Ziele sind farbige Striche auf dem Band. */
    public static boolean compass(GuiGraphicsExtractor g, float x, float y, float width, float height) {
        if (!Store.state.ownHud) return false;
        var player = McUtils.player();
        if (player == null) return true;
        Font font = font();
        int l = Math.round(x);
        int t = Math.round(y);
        int w = Math.round(width);
        Ui.panel(g, l, t, w, HEIGHT);
        int bl = l + 4;
        int br = l + w - 4;
        int bt = t + 4;
        int bb = bt + 11;
        g.fill(bl - 1, bt - 1, br + 1, bb + 1, 0xFF000000);
        g.fill(bl, bt, br, bb, Ui.SLOT);
        float yaw = player.getViewYRot(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        float mid = (bl + br) / 2f;
        float perDegree = (br - bl) / 2f / VIEW;
        g.enableScissor(bl, bt, br, bb);
        String[] names = names();
        for (int i = 0; i < 24; i++) {
            float d = turn(yaw, i * 15);
            if (Math.abs(d) > VIEW + 10) continue;
            int px = Math.round(mid + d * perDegree);
            if (i % 3 == 0) {
                String n = names[i / 3];
                g.text(font, n, px - font.width(n) / 2, bt + 2, i == 12 ? 0xFFFFE27A : i % 6 == 0 ? 0xFFFFFFFF : 0xFF9A93A6, false);
            } else {
                g.fill(px, bb - 4, px + 1, bb - 1, 0xFF5B5465);
            }
        }
        for (MarkerInfo m : Models.Marker.getAllMarkers().toList()) {
            var to = m.location();
            if (to == null) continue;
            float d = turn(yaw, bearing(to.x() + 0.5 - player.getX(), to.z() + 0.5 - player.getZ()));
            // Ziele hinter dem Rücken bleiben am Rand des Bandes sichtbar
            int px = Math.round(mid + Math.max(-VIEW + 2, Math.min(VIEW - 2, d)) * perDegree);
            g.fill(px - 2, bb - 4, px + 2, bb, 0xFF000000);
            g.fill(px - 1, bb - 3, px + 1, bb, Beams.color(m));
        }
        g.disableScissor();
        // Blickrichtung: goldene Kerbe oben in der Mitte
        int m = Math.round(mid);
        for (int i = 0; i < 3; i++) g.fill(m - 2 + i, bt - 1 + i, m + 3 - i, bt + i, 0xFFE8B830);
        String at = player.getBlockX() + "  §7" + player.getBlockY() + "§r  " + player.getBlockZ();
        Ui.text(g, font, at, l + (w - font.width(at)) / 2, bb + 3, Ui.TEXT);
        compassLeft = l;
        compassBottom = t + HEIGHT;
        compassAt = System.currentTimeMillis();
        Plates.taken("compass", l, t, w, HEIGHT);
        return true;
    }

    private static String taskFor = "";
    private static List<FormattedCharSequence> task = List.of();

    /** Verfolgte Quest: Symbol, Art und Name, darunter die Aufgabe. */
    public static boolean tracker(GuiGraphicsExtractor g, float x, float y, float width, float height) {
        if (!Store.state.ownHud) return false;
        if (!Models.Activity.isTracking()) return true;
        Font font = font();
        ActivityType type = Models.Activity.getTrackedType();
        MapIcons.Icon icon = WorldSigns.tracked(type);
        String title = Models.Activity.getTrackedName();
        int max = Math.max(80, Math.min(210, Math.round(width) - 28));
        var text = Models.Activity.getTrackedTask();
        String now = max + "|" + text.getString();
        if (!now.equals(taskFor)) {
            taskFor = now;
            Component line = text.getComponent();
            task = text.isBlank() ? List.of() : font.split(line, max);
        }
        int inner = font.width(title);
        for (FormattedCharSequence line : task) inner = Math.max(inner, font.width(line));
        int w = inner + 26;
        int h = Math.max(20, 14 + task.size() * 10);
        // Am äußeren Rand ausgerichtet; steht der Kompass im Weg, dann darunter
        boolean right = x + width / 2 > g.guiWidth() / 2f;
        int l = Math.round(right ? x + width - w : x);
        int t = Math.round(y);
        if (System.currentTimeMillis() - compassAt < 500 && l + w > compassLeft && t < compassBottom + 4) t = compassBottom + 5;
        g.fill(l, t, l + w, t + h, 0xB0100E14);
        g.fill(l, t, l + 2, t + h, icon.color());
        Plates.taken("tracker", l, t, w, h);
        MapScreen.symbol(g, icon, l + 6, t + 3, MapScreen.PIN, 0, false);
        g.text(font, title, l + 22, t + 3, 0xFFFFE27A, true);
        for (int i = 0; i < task.size(); i++) g.text(font, task.get(i), l + 22, t + 13 + i * 10, 0xFFE8E4F0, true);
        return true;
    }

    private static String area = "";
    private static long areaAt;

    /** Name des Gebiets als Steinschild unter der kleinen Karte. */
    public static boolean area(GuiGraphicsExtractor g, float x, float y, float width, float height) {
        if (!Store.state.ownHud) return false;
        if (McUtils.player() == null) return true;
        long now = System.currentTimeMillis();
        if (now - areaAt > 500) {
            areaAt = now;
            TerritoryInfo here = Models.Territory.getApiTerritoryInfoForPosition(McUtils.player().position());
            area = here == null ? "" : here.getName();
        }
        if (area.isEmpty()) return true;
        Font font = font();
        int w = font.width(area) + 14;
        int l = Math.round(x + (width - w) / 2);
        int t = Math.round(y + height / 2) - 7;
        Ui.panel(g, l, t, w, 14);
        Ui.text(g, font, area, l + 7, t + 3, Ui.GOLD);
        return true;
    }
}
