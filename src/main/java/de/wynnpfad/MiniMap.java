package de.wynnpfad;

import com.wynntils.core.components.Managers;
import com.wynntils.core.components.Services;
import com.wynntils.features.map.MainMapFeature;
import com.wynntils.services.hades.HadesUser;
import com.wynntils.services.map.MapTexture;
import com.wynntils.utils.mc.McUtils;
import com.wynntils.utils.render.MapRenderer;
import com.wynntils.utils.type.BoundingBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Die kleine Karte im Spiel: Steinrahmen, dieselben Symbole und Filter wie die große Karte, Himmelsrichtungen und
 * Wegpunkt am Rand. Nur feste Orte und die eigenen Mitspieler, kein Radar. Copyright (c) 2026 WynnPath.
 */
public final class MiniMap {
    private static final int EDGE = 5;

    private MiniMap() {}

    /** Zeichnet die Karte; false = Wynntils soll selbst zeichnen. */
    public static boolean draw(GuiGraphicsExtractor g, float x, float y, float width, float height, float zoomLevel, boolean turn) {
        if (!Store.state.miniMap) return false;
        if (McUtils.player() == null) return true;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float part = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 at = McUtils.player().getPosition(part);
        float yaw = McUtils.player().getViewYRot(part);
        float zoom = MapRenderer.getZoomRenderScaleFromLevel(zoomLevel);

        int l = Math.round(x) + EDGE;
        int t = Math.round(y) + EDGE;
        int r = Math.round(x + width) - EDGE;
        int b = Math.round(y + height) - EDGE;
        if (r - l < 20 || b - t < 20) return true;
        float cx = (l + r) / 2f;
        float cy = (t + b) / 2f;

        // So weit reicht der Ausschnitt, auch gedreht
        float reach = (float) Math.hypot(r - l, b - t) / 2 / zoom;
        List<MapTexture> parts;
        try {
            parts = Services.Map.getMapsForBoundingBox(new BoundingBox((float) at.x - reach, (float) at.z - reach,
                    (float) at.x + reach, (float) at.z + reach));
        } catch (RuntimeException e) {
            return false;
        }
        // In Dungeons und Raids gibt es kein Kartenbild: dann gar keine Karte
        if (parts == null || parts.stream().noneMatch(p -> at.x >= p.getX1() && at.x <= p.getX2() + 1 && at.z >= p.getZ1() && at.z <= p.getZ2() + 1)) return true;

        Ui.panel(g, l - EDGE, t - EDGE, r - l + 2 * EDGE, b - t + 2 * EDGE);
        g.fill(l - 1, t - 1, r + 1, b + 1, 0xFF000000);
        g.fill(l, t, r, b, 0xFF1B2A3A);

        // Gedreht zeigt die Blickrichtung immer nach oben (Norden = 180 Grad)
        double angle = turn ? Math.toRadians(180 - yaw) : 0;
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        g.enableScissor(l, t, r, b);
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate((float) angle);
        for (MapTexture p : parts) {
            int w = p.getTextureWidth();
            int h = p.getTextureHeight();
            if (w <= 0 || h <= 0) continue;
            g.pose().pushMatrix();
            g.pose().translate((float) (p.getX1() - at.x) * zoom, (float) (p.getZ1() - at.z) * zoom);
            g.pose().scale(zoom * (p.getX2() - p.getX1()) / w, zoom * (p.getZ2() - p.getZ1()) / h);
            g.blit(GuiPipeline.TEXTURED, p.identifier(), 0, 0, 0f, 0f, w, h, w, h);
            g.pose().popMatrix();
        }
        g.pose().popMatrix();
        g.fill(l, t, r, b, 0x18000000);

        List<MapScreen.Pin> pins = MapScreen.mini(zoom);
        for (int pass = 0; pass < 2; pass++) {
            for (int i = pins.size() - 1; i >= 0; i--) {
                MapScreen.Pin pin = pins.get(i);
                if (pin.dot != (pass == 0)) continue;
                float dx = (float) (pin.point.x() - at.x) * zoom;
                float dy = (float) (pin.point.z() - at.z) * zoom;
                int size = pin.dot ? MapScreen.DOT - 1 : pin.size;
                int px = Math.round(cx + dx * cos - dy * sin) - size / 2;
                int py = Math.round(cy + dx * sin + dy * cos) - size / 2;
                if (px + size < l || px > r || py + size < t || py > b) continue;
                if (pin.dot) {
                    MapScreen.dot(g, px, py, size, MapIcons.dot(pin.point.layer()));
                } else {
                    MapScreen.symbol(g, pin.icon(), px, py, size, 0, false);
                }
            }
        }
        for (HadesUser user : friends()) {
            float dx = (float) (user.getX() - at.x) * zoom;
            float dy = (float) (user.getZ() - at.z) * zoom;
            friend(g, user, Math.round(cx + dx * cos - dy * sin), Math.round(cy + dx * sin + dy * cos));
        }
        me(g, cx, cy, turn ? 0 : (float) Math.toRadians(yaw + 180));
        g.disableScissor();

        compass(g, font, cx, cy, (r - l) / 2f, (b - t) / 2f, cos, sin);
        for (Goal goal : Goal.all()) target(g, font, goal, at, cx, cy, l, t, r, b, zoom, cos, sin);
        return true;
    }

    /** Mitspieler, die Wynntils kennt (Gruppe, Freunde, Gilde) und laut seinen Einstellungen auf der Karte sein sollen. */
    static List<HadesUser> friends() {
        MainMapFeature map = Managers.Feature.getFeatureInstance(MainMapFeature.class);
        if (map == null) return List.of();
        return Services.Hades.getHadesUsers().filter(u -> switch (u.getRelation()) {
            case PARTY -> map.renderRemotePartyPlayers.get();
            case FRIEND -> map.renderRemoteFriendPlayers.get();
            case GUILD -> map.renderRemoteGuildPlayers.get();
            default -> false;
        }).toList();
    }

    static void friend(GuiGraphicsExtractor g, HadesUser user, int x, int y) {
        g.fill(x - 4, y - 4, x + 4, y + 4, 0xFF000000);
        g.fill(x - 3, y - 3, x + 3, y + 3, 0xFFFFFFFF);
        g.fill(x - 2, y - 2, x + 2, y + 2, 0xFF000000 | user.getRelationColor().asInt());
    }

    private static final Identifier ARROW = Identifier.parse("wynnpath:textures/map/player_arrow.png");
    private static final Identifier CONE = Identifier.parse("wynnpath:textures/map/player_cone.png");

    /**
     * Der Spieler selbst: Kopf des eigenen Skins im goldenen Rahmen, dahinter Pfeilspitze und Lichtkegel in
     * Blickrichtung (angle 0 = nach oben). Der Kopf bleibt immer aufrecht.
     */
    static void me(GuiGraphicsExtractor g, float cx, float cy, float angle) {
        int x = Math.round(cx);
        int y = Math.round(cy);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate(angle);
        g.blit(GuiPipeline.TEXTURED, CONE, -24, -40, 0f, 0f, 48, 40, 48, 40);
        g.blit(GuiPipeline.TEXTURED, ARROW, -8, -15, 0f, 0f, 16, 16, 16, 16);
        g.pose().popMatrix();
        g.fill(x - 6, y - 5, x + 6, y + 5, 0xFF000000);
        g.fill(x - 5, y - 6, x + 5, y + 6, 0xFF000000);
        g.fill(x - 5, y - 5, x + 5, y, 0xFFFFE27A);
        g.fill(x - 5, y, x + 5, y + 5, 0xFFC08A24);
        PlayerFaceExtractor.extractRenderState(g, McUtils.player().getSkin(), x - 4, y - 4, 8);
    }

    private static final int[][] SIDES = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    /** Himmelsrichtungen als kleine Schilder auf dem Rahmen; Norden in Gold. */
    private static void compass(GuiGraphicsExtractor g, Font font, float cx, float cy, float w, float h, float cos, float sin) {
        String[] names = {"N", Lang.t("E", "O"), "S", "W"};
        for (int i = 3; i >= 0; i--) {
            float dx = SIDES[i][0] * cos - SIDES[i][1] * sin;
            float dy = SIDES[i][0] * sin + SIDES[i][1] * cos;
            float far = Math.min(w / Math.max(0.001f, Math.abs(dx)), h / Math.max(0.001f, Math.abs(dy)));
            int x = Math.round(cx + dx * far);
            int y = Math.round(cy + dy * far);
            g.fill(x - 5, y - 6, x + 5, y + 5, 0xFF000000);
            g.fill(x - 4, y - 5, x + 4, y + 4, i == 0 ? 0xFF6B4A12 : 0xFF2A2531);
            g.text(font, names[i], x - font.width(names[i]) / 2, y - 4, i == 0 ? 0xFFFFE27A : 0xFFD8D2E0, false);
        }
    }

    /** Quest-Ziel oder Wegpunkt; außerhalb des Ausschnitts am Rand mit Entfernung. */
    private static void target(GuiGraphicsExtractor g, Font font, Goal s, Vec3 at, float cx, float cy, int l, int t, int r, int b,
                               float zoom, float cos, float sin) {
        float dx = (float) (s.x() - at.x) * zoom;
        float dy = (float) (s.z() - at.z) * zoom;
        float sx = dx * cos - dy * sin;
        float sy = dx * sin + dy * cos;
        int half = s.quest() ? 10 : Waypoint.SIZE / 2;
        float w = (r - l) / 2f - half - 2;
        float h = (b - t) / 2f - half - 2;
        float over = Math.max(Math.abs(sx) / w, Math.abs(sy) / h);
        if (over > 1) {
            sx /= over;
            sy /= over;
        }
        int x = Math.round(cx + sx);
        int y = Math.round(cy + sy);
        if (s.quest()) {
            g.fill(x - 10, y - 10, x + 10, y + 10, 0xFF000000);
            g.fill(x - 9, y - 9, x + 9, y + 9, 0xFFFFE27A);
            g.fill(x - 8, y - 8, x + 8, y + 8, 0xFF1D1A21);
            MapIcons.draw(g, s.icon().image(), x - 8, y - 8, 1f);
        } else {
            Ui.sprite(g, Waypoint.TEXTURE, x - half, y - half, Waypoint.SIZE, 1f);
        }
        if (over <= 1) return;
        double d = Math.hypot(s.x() - at.x, s.z() - at.z);
        String far = d >= 1000 ? String.format(java.util.Locale.ROOT, "%.1f km", d / 1000) : Math.round(d) + " m";
        int fw = font.width(far);
        int fx = Math.max(l + 2, Math.min(r - fw - 2, x - fw / 2));
        int fy = y + half + 11 < b ? y + half + 1 : y - half - 10;
        g.fill(fx - 2, fy - 1, fx + fw + 2, fy + 9, 0xC0000000);
        g.text(font, far, fx, fy, 0xFFFFE27A, false);
    }
}
