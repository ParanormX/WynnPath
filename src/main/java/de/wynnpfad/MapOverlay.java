package de.wynnpfad;

import com.wynntils.screens.maps.AbstractMapScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.lang.reflect.Field;
import java.util.List;

/**
 * Halbtransparente Farm-Flächen über der großen Wynntils-Karte, nach Level gefärbt. Wynntils selbst zeichnet
 * keine Flächen, deshalb lesen wir Mittelpunkt und Zoom der Karte aus und malen sie darüber.
 */
public final class MapOverlay {
    private static final int[] COLORS = {0x45D85A, 0xF2D43D, 0xFF9632, 0xFF4F4F, 0xC668FF, 0x4FB4FF};

    private final Ui.Frame frame = new Ui.Frame();

    public boolean press(double x, double y) {
        return frame.press(x, y);
    }

    private static int color(int level) {
        if (level <= 0) return 0xB0B0B0;
        return COLORS[Math.min(COLORS.length - 1, (level - 1) / 20)];
    }

    /** Einmal gesucht, dann gemerkt (früher elfmal pro Bild neu). */
    private static final java.util.Map<String, Field> FIELDS = new java.util.HashMap<>();

    private static float read(AbstractMapScreen screen, String name) throws ReflectiveOperationException {
        Field field = FIELDS.get(name);
        if (field == null) {
            field = AbstractMapScreen.class.getDeclaredField(name);
            field.setAccessible(true);
            FIELDS.put(name, field);
        }
        return field.getFloat(screen);
    }

    public void draw(GuiGraphicsExtractor g, Font font, AbstractMapScreen screen, int mouseX, int mouseY) {
        frame.start(mouseX, mouseY);
        float mapX;
        float mapZ;
        float centerX;
        float centerZ;
        float zoom;
        int left;
        int top;
        int right;
        int bottom;
        try {
            mapX = read(screen, "mapCenterX");
            mapZ = read(screen, "mapCenterZ");
            centerX = read(screen, "centerX");
            centerZ = read(screen, "centerZ");
            zoom = read(screen, "zoomRenderScale");
            left = (int) (read(screen, "renderX") + read(screen, "renderedBorderXOffset"));
            top = (int) (read(screen, "renderY") + read(screen, "renderedBorderYOffset"));
            right = left + (int) read(screen, "mapWidth");
            bottom = top + (int) read(screen, "mapHeight");
        } catch (ReflectiveOperationException e) {
            return;
        }
        int level = Game.level();
        String hovered = null;
        if (Store.state.areas) {
            g.enableScissor(left, top, right, bottom);
            for (Data.Area area : Data.areas) {
                if (!Store.state.areasAllLevels && level > 0 && area.level > 0 && Math.abs(area.level - level) > 12) {
                    continue;
                }
                int n = area.points.length;
                float[] xs = new float[n];
                float[] ys = new float[n];
                float minX = Float.MAX_VALUE;
                float maxX = -Float.MAX_VALUE;
                float minY = Float.MAX_VALUE;
                float maxY = -Float.MAX_VALUE;
                for (int i = 0; i < n; i++) {
                    xs[i] = centerX + (area.points[i][0] - mapX) * zoom;
                    ys[i] = centerZ + (area.points[i][1] - mapZ) * zoom;
                    minX = Math.min(minX, xs[i]);
                    maxX = Math.max(maxX, xs[i]);
                    minY = Math.min(minY, ys[i]);
                    maxY = Math.max(maxY, ys[i]);
                }
                if (maxX < left || minX > right || maxY < top || minY > bottom) continue;
                int rgb = color(area.level);
                boolean inside = fill(g, xs, ys, Math.max(top, (int) minY), Math.min(bottom, (int) maxY),
                        0x48000000 | rgb, mouseX, mouseY);
                if (inside && mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom) {
                    hovered = area.label + (area.level > 0 ? " · " + (area.exact ? "" : "~") + "Lv " + area.level : "")
                            + (area.count > 0 ? " · " + area.count + Lang.t(" spawn points", " Spawnpunkte") : "");
                }
            }
            g.disableScissor();
        }

        if (Store.state.mapSpots) hovered = drawSpots(g, font, mapX, mapZ, centerX, centerZ, zoom, left, top, right,
                bottom, level, mouseX, mouseY, hovered);

        if (Store.state.warEstimate && hovered == null && screen instanceof com.wynntils.screens.maps.GuildMapScreen
                && mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom) {
            drawEstimate(g, font, (mouseX - centerX) / zoom + mapX, (mouseY - centerZ) / zoom + mapZ, left, bottom);
        }

        // Legende und Schalter
        int x = left + 6;
        int y = top + 6;
        x += Ui.button(g, font, frame, Lang.t("WynnPath map", "WynnPath-Karte"), x, y, false,
                () -> com.wynntils.utils.mc.McUtils.setScreen(new MapScreen(null))) + 3;
        x += Ui.button(g, font, frame, Lang.t("Farm spots", "Farm-Orte"), x, y, Store.state.mapSpots, () -> {
            Store.state.mapSpots = !Store.state.mapSpots;
            Store.changed();
        }) + 3;
        x += Ui.button(g, font, frame, Lang.t("Farm areas", "Farm-Flächen"), x, y, Store.state.areas, () -> {
            Store.state.areas = !Store.state.areas;
            Store.changed();
        }) + 3;
        if (Store.state.areas || Store.state.mapSpots) {
            x += Ui.button(g, font, frame, Store.state.areasAllLevels ? Lang.t("All levels", "Alle Level")
                    : Lang.t("My level", "Mein Level"), x, y, false, () -> {
                Store.state.areasAllLevels = !Store.state.areasAllLevels;
                Store.changed();
            }) + 8;
            for (int i = 0; i < COLORS.length; i++) {
                String label = (i * 20 + 1) + (i == COLORS.length - 1 ? "+" : "-" + (i + 1) * 20);
                g.fill(x, y + 4, x + 7, y + 11, 0xFF000000 | COLORS[i]);
                Ui.text(g, font, label, x + 9, y + 4, Ui.TEXT);
                x += 13 + font.width(label);
            }
        }
        if (hovered != null) frame.tooltip(font, List.of(hovered.split("\n")));
        frame.drawTooltip(g, font);
    }

    private java.util.Map<String, com.wynntils.models.territories.TerritoryInfo> territories = java.util.Map.of();
    private long territoriesAt;

    /** Gildenkarte: Schätzwerte zum Gebiet unter der Maus, unten links. */
    private void drawEstimate(GuiGraphicsExtractor g, Font font, float worldX, float worldZ, int left, int bottom) {
        long now = System.currentTimeMillis();
        if (now - territoriesAt > 5000) {
            territoriesAt = now;
            var all = new java.util.HashMap<String, com.wynntils.models.territories.TerritoryInfo>();
            for (var poi : com.wynntils.core.components.Models.Territory.getTerritoryPois()) {
                if (poi.getTerritoryInfo() != null) all.put(poi.getTerritoryInfo().getName(), poi.getTerritoryInfo());
            }
            territories = all;
        }
        for (var info : territories.values()) {
            if (worldX < Math.min(info.getStartX(), info.getEndX()) || worldX > Math.max(info.getStartX(), info.getEndX())
                    || worldZ < Math.min(info.getStartZ(), info.getEndZ()) || worldZ > Math.max(info.getStartZ(), info.getEndZ())) continue;
            List<String> lines = War.estimate(info, territories::get);
            int w = 0;
            for (String l : lines) w = Math.max(w, font.width(l));
            int y = bottom - 12 - lines.size() * 11;
            Ui.panel(g, left + 6, y, w + 14, lines.size() * 11 + 8);
            for (int i = 0; i < lines.size(); i++) Ui.text(g, font, lines.get(i), left + 13, y + 5 + i * 11, Ui.TEXT);
            return;
        }
    }

    /** Welche Orte auf die Karte kommen, in der Reihenfolge ihres Vorrangs bei Überlappung. */
    private static final String[][] KINDS = {{"own", "white_banner"}, {"altar", "lodestone"},
            {"grind", "iron_sword"}, {"hot", "rotten_flesh"}, {"mat", "iron_pickaxe"}};

    /**
     * Farm-Orte als kleine Item-Plätze mit Levelfarbe am Rand. Zeigen: Name, Level, Grund. Klick: als Ziel
     * (Wynntils-Wegpunkt mit Lichtsäule) setzen oder wieder entfernen. Nur feste Orte, kein Radar.
     */
    private String drawSpots(GuiGraphicsExtractor g, Font font, float mapX, float mapZ, float centerX, float centerZ,
                             float zoom, int left, int top, int right, int bottom, int level, int mouseX, int mouseY,
                             String hovered) {
        int size = 12;
        java.util.Set<Long> taken = new java.util.HashSet<>();
        g.enableScissor(left, top, right, bottom);
        frame.clip(top, bottom);
        String tip = hovered;
        for (String[] kind : KINDS) {
            for (Data.Spot s : Spots.of(kind[0])) {
                boolean marked = Spots.isMarked(s);
                if (!marked && !kind[0].equals("own") && !Store.state.areasAllLevels && level > 0 && s.level > 0
                        && (s.level > level + 8 || (s.max > 0 ? s.max : s.level + 10) < level - 12)) continue;
                int px = Math.round(centerX + (s.x - mapX) * zoom);
                int py = Math.round(centerZ + (s.z - mapZ) * zoom);
                if (px < left - size || px > right + size || py < top - size || py > bottom + size) continue;
                // Überlappung: je Raster-Feld nur der wichtigste Ort (gewählte immer)
                long cell = ((long) Math.floorDiv(px, size + 2) << 32) ^ (Math.floorDiv(py, size + 2) & 0xFFFFFFFFL);
                if (!marked && !taken.add(cell)) continue;
                int x = px - size / 2;
                int y = py - size / 2;
                g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF000000);
                Ui.slot(g, x, y, size, marked ? Ui.ON_EDGE : 0xFF000000 | color(s.level));
                Ui.bigItem(g, Ui.icon(kind[1]), x + 1, y + 1, 0.625f);
                if (marked) Ui.text(g, font, s.name(), px - font.width(s.name()) / 2, y + size + 2, Ui.ON_TEXT);
                if (frame.hover(x, y, size, size)) {
                    String lv = s.level > 0 ? " · " + (s.exact ? "" : "~") + "Lv " + s.level
                            + (s.max > 0 ? "-" + s.max : "") : "";
                    String why = Lang.t(s.why == null ? "" : s.why, s.whyDe == null ? (s.why == null ? "" : s.why) : s.whyDe);
                    tip = "§e" + s.name() + "§7" + lv + "\n§f" + why + "\n" + (marked
                            ? Lang.t("§aClick: remove waypoint", "§aKlick: Wegpunkt entfernen")
                            : Lang.t("§aClick: set waypoint", "§aKlick: als Wegpunkt setzen"));
                }
                frame.click(x, y, size, size, () -> {
                    if (marked) Spots.unmark();
                    else Spots.mark(s);
                });
            }
        }
        frame.noClip();
        g.disableScissor();
        return tip;
    }

    /** Füllt ein konvexes Vieleck Zeile für Zeile; meldet, ob die Maus darin liegt. */
    private static boolean fill(GuiGraphicsExtractor g, float[] xs, float[] ys, int from, int to, int color,
                                int mouseX, int mouseY) {
        boolean inside = false;
        for (int y = from; y < to; y += 2) {
            float low = Float.MAX_VALUE;
            float high = -Float.MAX_VALUE;
            float mid = y + 1;
            for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
                if ((ys[i] <= mid) == (ys[j] <= mid)) continue;
                float x = xs[i] + (mid - ys[i]) / (ys[j] - ys[i]) * (xs[j] - xs[i]);
                low = Math.min(low, x);
                high = Math.max(high, x);
            }
            if (high <= low) continue;
            g.fill((int) low, y, (int) high, y + 2, color);
            if (mouseY >= y && mouseY < y + 2 && mouseX >= low && mouseX < high) inside = true;
        }
        return inside;
    }
}
