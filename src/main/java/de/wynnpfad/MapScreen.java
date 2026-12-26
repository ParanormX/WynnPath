package de.wynnpfad;

import com.google.gson.Gson;
import com.wynntils.core.components.Services;
import com.wynntils.services.map.MapTexture;
import com.wynntils.utils.mc.McUtils;
import com.wynntils.utils.type.BoundingBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Die WynnPath-Karte: eigener Bildschirm im Block-Stil mit eigenen Symbolen, Gebietsnamen und Filtern.
 * Orte und Gebiete kommen aus der offiziellen Wynncraft-API (tools/gen_map.py), das Geländebild aus dem
 * Kartendienst von Wynntils (Abhängigkeit, wird nicht mitgeliefert). Nur feste Orte, kein Radar.
 * Copyright (c) 2026 WynnPath.
 */
public final class MapScreen extends Screen {
    /** Gebiet (Rechteck) und Ort aus map.json. */
    static final class Territory {
        String n;
        int x1;
        int z1;
        int x2;
        int z2;
    }

    static final class Marker {
        String k;
        String n;
        int x;
        int y;
        int z;
        /** Höhlen: Level, Länge, Schwierigkeit (Wiki); q = Name vermutet, weil Kartenpunkt und Eingang auseinanderliegen. */
        int l;
        String t;
        String d;
        int q;
    }

    /** Stadt mit Ausdehnung und den Nummern ihrer Orte in der Marker-Liste. */
    static final class City {
        String n;
        int x1;
        int z1;
        int x2;
        int z2;
        int[] m;
    }

    static final class File {
        List<Territory> territories = List.of();
        List<Marker> markers = List.of();
        List<City> cities = List.of();
    }

    private static File file;

    static File data() {
        if (file == null) {
            try (InputStream in = MapScreen.class.getResourceAsStream("/assets/wynnpath/map.json")) {
                file = in == null ? new File()
                        : new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), File.class);
            } catch (Exception e) {
                file = new File();
            }
        }
        return file;
    }

    /** Filter: Schlüssel, Name EN/DE. Reihenfolge = Vorrang bei Überlappung. */
    private static final String[][] LAYERS = {
            {"cities", "City names", "Städtenamen"},
            {"own", "My spots", "Meine Orte"},
            {"mark", "Waypoint packs", "Wegpunkt-Pakete"},
            {"raid", "Raids", "Raids"},
            {"dungeon", "Dungeons", "Dungeons"},
            {"altar", "Boss altars", "Boss-Altäre"},
            {"travel", "Fast travel", "Schnellreise"},
            {"service", "Blacksmith, identifier, market", "Schmied, Identifizierer, Markt"},
            {"grind", "Grind spots", "Grind-Orte"},
            {"discovery", "Ultimate discoveries", "Große Entdeckungen"},
            {"quest", "Quests", "Quests"},
            {"hot", "Mob hotspots", "Mob-Hotspots"},
            {"mat", "Material spots", "Material-Stellen"},
            {"craft", "Crafting stations", "Handwerk-Stationen"},
            {"merchant", "Merchants", "Händler"},
            {"cave", "Caves", "Höhlen"},
            {"names", "Territories (names and borders)", "Gebiete (Namen und Grenzen)"},
    };

    private static String layerName(String key) {
        for (String[] layer : LAYERS) if (layer[0].equals(key)) return Lang.t(layer[1], layer[2]);
        return key;
    }

    /** Breite der Städteliste links. */
    private static final int MENU = 156;
    /** Platz je Symbol samt Kontur: Wichtiges groß, alles andere klein. */
    static final int BIG = 20;
    static final int PIN = 14;
    private static final Set<String> LARGE = Set.of("own", "raid", "dungeon", "altar", "grind");
    private static final int HEAD = 28;
    private static final float MIN_ZOOM = 0.08f;
    private static final float MAX_ZOOM = 6f;

    private final Screen parent;
    private final Ui.Frame frame = new Ui.Frame();
    private float centerX;
    private float centerZ;
    private float zoom = 1f;
    private boolean dragging;
    private boolean moved;
    private double dragStartX;
    private double dragStartY;

    public MapScreen(Screen parent) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        if (McUtils.player() != null) {
            centerX = (float) McUtils.player().getX();
            centerZ = (float) McUtils.player().getZ();
        }
    }

    @Override
    protected void init() {
        marks++;
    }

    /** Statt der Wynntils-Karte öffnen; false, wenn die Option aus ist. */
    public static boolean openInstead() {
        return open(false);
    }

    /** Taste der Gildenkarte (Standard J): dieselbe Karte, nur gleich in der Gilden-Ansicht. */
    public static boolean openGuild() {
        return open(true);
    }

    private static boolean open(boolean guildView) {
        if (!Store.state.ownMap) return false;
        if (McUtils.screen() == null) {
            guild = guildView;
            McUtils.setScreen(new MapScreen(null));
        }
        return true;
    }

    /** Gilden-Ansicht: wem welches Gebiet gehört, statt der Orte. */
    private static boolean guild;

    private static boolean on(String layer) {
        return !Store.state.mapHidden.contains(layer);
    }

    private int mapLeft() {
        return Store.state.mapMenu ? MENU + 12 : 6;
    }

    private int mapTop() {
        return HEAD + 6;
    }

    private int mapRight() {
        return width - 6;
    }

    private int mapBottom() {
        return height - 6;
    }

    private float screenX(double worldX) {
        return (mapLeft() + mapRight()) / 2f + (float) (worldX - centerX) * zoom;
    }

    private float screenZ(double worldZ) {
        return (mapTop() + mapBottom()) / 2f + (float) (worldZ - centerZ) * zoom;
    }

    private double worldX(double sx) {
        return centerX + (sx - (mapLeft() + mapRight()) / 2.0) / zoom;
    }

    private double worldZ(double sy) {
        return centerZ + (sy - (mapTop() + mapBottom()) / 2.0) / zoom;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        // eigener Hintergrund in extractRenderState
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        frame.start(g.mouseX(), g.mouseY());
        g.fillGradient(0, 0, width, height, 0xF00D0C11, 0xF018151D);
        int l = mapLeft();
        int t = mapTop();
        int r = mapRight();
        int b = mapBottom();
        // Rahmen um die Karte im Block-Stil
        Ui.panel(g, l - 4, t - 4, r - l + 8, b - t + 8);
        g.fill(l - 1, t - 1, r + 1, b + 1, 0xFF000000);
        g.fill(l, t, r, b, 0xFF1B2A3A);

        g.enableScissor(l, t, r, b);
        boolean tiles = drawTiles(g, l, t, r, b);
        layout();
        // Alles hängt an einem gemeinsamen Ursprung: Symbole und Namen wandern beim Ziehen starr mit der Karte
        float ox = screenX(0);
        float oz = screenZ(0);
        baseX = (int) Math.floor(ox);
        baseZ = (int) Math.floor(oz);
        g.pose().pushMatrix();
        g.pose().translate(ox - baseX, oz - baseZ);
        frame.clip(t, b);
        if (guild) {
            guilds.draw(g, font, frame, this::px, this::pz, zoom, l, t, r, b);
        } else {
            if (on("names")) drawTerritories(g, l, t, r, b);
            drawEvent(g, l, t, r, b);
            drawMarkers(g, l, t, r, b);
            if (on("cities")) drawCityNames(g, l, t, r, b);
        }
        drawFriends(g, l, t, r, b);
        g.pose().popMatrix();
        drawPlayer(g);
        for (Goal goal : Goal.all()) drawTarget(g, goal, l, t, r, b);
        frame.noClip();
        g.disableScissor();
        if (!tiles) {
            String msg = Lang.t("Map images are still loading…", "Kartenbilder laden noch …");
            Ui.text(g, font, msg, (l + r - font.width(msg)) / 2, (t + b) / 2 - 4, Ui.MUTED);
        }

        drawHeader(g);
        if (Store.state.mapMenu) drawCities(g, t, b);
        drawZoom(g, r, b);
        if (frame.mouseX >= l && frame.mouseX < r && frame.mouseY >= t && frame.mouseY < b) {
            String pos = (int) Math.floor(worldX(frame.mouseX)) + ", " + (int) Math.floor(worldZ(frame.mouseY));
            Ui.slot(g, l + 4, b - 16, font.width(pos) + 8, 0);
            g.fill(l + 4, b - 16, l + 12 + font.width(pos), b - 4, Ui.SLOT);
            Ui.text(g, font, pos, l + 8, b - 14, Ui.TEXT);
        }
        frame.drawTooltip(g, font);
    }

    /** Geländebild aus dem Kartendienst, pro Teilbild einmal mit passender Skalierung. */
    private boolean drawTiles(GuiGraphicsExtractor g, int l, int t, int r, int b) {
        List<MapTexture> parts;
        try {
            parts = Services.Map.getMapsForBoundingBox(new BoundingBox((float) worldX(l), (float) worldZ(t),
                    (float) worldX(r), (float) worldZ(b)));
        } catch (RuntimeException e) {
            return false;
        }
        if (parts == null || parts.isEmpty()) return false;
        for (MapTexture part : parts) {
            int texW = part.getTextureWidth();
            int texH = part.getTextureHeight();
            if (texW <= 0 || texH <= 0) continue;
            float sx = screenX(part.getX1());
            float sz = screenZ(part.getZ1());
            float scaleX = zoom * (part.getX2() - part.getX1()) / texW;
            float scaleZ = zoom * (part.getZ2() - part.getZ1()) / texH;
            g.pose().pushMatrix();
            g.pose().translate(sx, sz);
            g.pose().scale(scaleX, scaleZ);
            g.blit(GuiPipeline.TEXTURED, part.identifier(), 0, 0, 0f, 0f, texW, texH, texW, texH);
            g.pose().popMatrix();
        }
        // leicht abdunkeln, damit Symbole und Namen lesbar bleiben
        g.fill(l, t, r, b, 0x22000000);
        return true;
    }

    /** Gebietsgrenzen als feine Linien, Namen mittig, sobald das Gebiet groß genug erscheint. */
    /** Unsere Karte statt der von Wynntils an dieser Stelle, null wenn die Option aus ist. */
    public static Screen at(float x, float z) {
        return Store.state.ownMap ? at(null, Math.round(x), Math.round(z)) : null;
    }

    /** Öffnet die Karte an dieser Stelle. */
    static MapScreen at(Screen parent, int x, int z) {
        MapScreen map = new MapScreen(parent);
        map.jump = new int[]{x, z};
        map.centerX = x;
        map.centerZ = z;
        return map;
    }

    private int[] jump;

    /** Rand des Annihilation-Gebiets: vor und während des Ereignisses und wenn man danach sucht. */
    private void drawEvent(GuiGraphicsExtractor g, int l, int t, int r, int b) {
        if (jump == null && Anni.at(System.currentTimeMillis()) == 0) return;
        float radius = Anni.RADIUS * zoom;
        int cx = px(Anni.CENTER[0]);
        int cz = pz(Anni.CENTER[2]);
        if (cx + radius < l || cx - radius > r || cz + radius < t || cz - radius > b) return;
        int dots = Math.max(24, Math.min(240, Math.round(radius * 2)));
        for (int i = 0; i < dots; i++) {
            double a = 2 * Math.PI * i / dots;
            int x = cx + (int) Math.round(Math.cos(a) * radius);
            int z = cz + (int) Math.round(Math.sin(a) * radius);
            g.fill(x - 1, z - 1, x + 1, z + 1, i % 2 == 0 ? 0xFFE0A0FF : 0xC0803AB0);
        }
        String name = "Annihilation";
        int y = cz - Math.round(radius) - 12;
        g.fill(cx - font.width(name) / 2 - 3, y - 2, cx + font.width(name) / 2 + 3, y + 9, 0xB0000000);
        Ui.text(g, font, name, cx - font.width(name) / 2, y, 0xFFE0A0FF);
    }

    private final GuildLayer guilds = new GuildLayer();

    /** Gruppe, Freunde und Gilde, wie in Wynntils eingestellt. */
    private void drawFriends(GuiGraphicsExtractor g, int l, int t, int r, int b) {
        for (var user : MiniMap.friends()) {
            int x = px(Math.round(user.getX()));
            int y = pz(Math.round(user.getZ()));
            if (x < l || x >= r || y < t || y >= b) continue;
            MiniMap.friend(g, user, x, y);
            String name = user.getName();
            int w = font.width(name);
            g.fill(x - w / 2 - 2, y + 5, x + w / 2 + 2, y + 15, 0xB0000000);
            Ui.text(g, font, name, x - w / 2, y + 6, Ui.TEXT);
        }
    }

    private void drawTerritories(GuiGraphicsExtractor g, int l, int t, int r, int b) {
        for (Territory terr : data().territories) {
            int ix1 = px(terr.x1);
            int iz1 = pz(terr.z1);
            int ix2 = px(terr.x2);
            int iz2 = pz(terr.z2);
            if (ix2 < l || ix1 > r || iz2 < t || iz1 > b) continue;
            int line = 0x40FFFFFF;
            g.fill(ix1, iz1, ix2, iz1 + 1, line);
            g.fill(ix1, iz2 - 1, ix2, iz2, line);
            g.fill(ix1, iz1, ix1 + 1, iz2, line);
            g.fill(ix2 - 1, iz1, ix2, iz2, line);
            if (on("cities") && cityNames().contains(terr.n)) continue;
            int w = font.width(terr.n);
            if (ix2 - ix1 > w + 6 && iz2 - iz1 > 14) {
                g.text(font, terr.n, (ix1 + ix2 - w) / 2, (iz1 + iz2) / 2 - 4, 0xD0FFF3C8, true);
            }
        }
    }

    private static Set<String> cityNames;

    private static Set<String> cityNames() {
        if (cityNames == null) {
            cityNames = new HashSet<>();
            for (City c : data().cities) cityNames.add(c.n);
        }
        return cityNames;
    }

    private int baseX;
    private int baseZ;

    /** Weltposition als ganze Pixel ab dem gemeinsamen Ursprung. */
    private int px(int worldX) {
        return baseX + Math.round(worldX * zoom);
    }

    private int pz(int worldZ) {
        return baseZ + Math.round(worldZ * zoom);
    }

    /** Ein Ort, ganz gleich aus welcher Quelle. */
    record Point(String layer, String name, String detail, int x, int y, int z, int level, Data.Spot spot) {}

    /**
     * Gezeichnetes Symbol: ein Ort, dazu alle derselben Art, die bei diesem Zoom darunter liegen (more). Bei einer Stadt
     * (city) sind es alle ihre Orte. near = andere Arten, deren Punkt ganz unter der Kachel läge (nur im Tooltip).
     */
    static final class Pin {
        final Point point;
        final List<Point> more = new ArrayList<>();
        final List<Point> near = new ArrayList<>();
        City city;
        /** Kleiner Punkt statt Kachel. */
        boolean dot;
        int size = PIN;
        /** Verschiebung in Pixeln, wenn neben einer Stadt ein Raid oder Dungeon liegt. */
        int dx;
        int dy;

        Pin(Point point) {
            this.point = point;
        }

        /** Kachelmitte in Pixeln ab Weltursprung. */
        int mx(float zoom) {
            return Math.round(point.x * zoom) + dx;
        }

        int mz(float zoom) {
            return Math.round(point.z * zoom) + dy;
        }

        MapIcons.Icon icon() {
            for (Point p : more) if (!p.name.equals(point.name)) return MapIcons.of(point.layer, "");
            return MapIcons.of(point.layer, point.name);
        }
    }

    private static Point point(Marker m) {
        if (m.k.equals("cave")) return new Point(m.k, m.n.equals("Cave") ? Lang.t("Unnamed cave", "Höhle ohne Namen") : m.n, cave(m), m.x, m.y, m.z, 0, null);
        return new Point(m.k, m.n, layerName(m.k), m.x, m.y, m.z, 0, null);
    }

    /** „Höhle · Lv 12 · kurz · leicht“, soweit bekannt. */
    private static String cave(Marker m) {
        StringBuilder out = new StringBuilder(Lang.t("Cave", "Höhle"));
        if (m.l > 0) out.append(" · Lv ").append(m.l);
        if (m.t != null) out.append(" · ").append(switch (m.t) {
            case "short" -> Lang.t("short", "kurz");
            case "long" -> Lang.t("long", "lang");
            default -> Lang.t("medium length", "mittellang");
        });
        if (m.d != null) out.append(" · ").append(switch (m.d) {
            case "easy" -> Lang.t("easy", "leicht");
            case "hard" -> Lang.t("hard", "schwer");
            default -> Lang.t("medium", "mittel");
        });
        if (m.q == 1) out.append(" · ").append(Lang.t("name assumed", "Name vermutet"));
        return out.toString();
    }

    /** Selbst gespeicherte Punkte aus Wynntils (Lesezeichen des Spielers). */
    private static List<com.wynntils.services.map.pois.CustomPoi> saved() {
        var feature = com.wynntils.core.components.Managers.Feature.getFeatureInstance(com.wynntils.features.map.MainMapFeature.class);
        return feature == null || feature.customPois.get() == null ? List.of() : feature.customPois.get();
    }

    private static List<Point> points(Set<String> opened) {
        List<Point> out = new ArrayList<>();
        Set<Marker> used = new HashSet<>();
        // Orte aufgeklappter Städte immer zeigen, auch wenn ihre Ebene ausgeblendet ist
        if (!opened.isEmpty()) {
            for (City c : data().cities) {
                if (opened.contains(c.n)) for (int i : c.m) used.add(data().markers.get(i));
            }
        }
        int level = Game.level();
        for (String[] layer : LAYERS) {
            String key = layer[0];
            if (key.equals("names") || key.equals("cities")) continue;
            if (key.equals("mark")) {
                if (!on(key)) continue;
                for (var poi : saved()) {
                    Data.Spot s = new Data.Spot();
                    s.kind = "map";
                    s.name = poi.getName();
                    s.x = poi.getLocation().getX();
                    s.y = poi.getLocation().getY().orElse(64);
                    s.z = poi.getLocation().getZ();
                    out.add(new Point(key, s.name, Lang.t("Saved in Wynntils", "In Wynntils gespeichert"), s.x, s.y, s.z, 0, s));
                }
                for (Marks.Pack pack : Store.state.packs) {
                    for (Marks.Point p : pack.points) {
                        if (!Marks.visible(pack, p)) continue;
                        Data.Spot s = MarkScreen.spot(p);
                        out.add(new Point(key, s.name(), pack.name + (p.group.isEmpty() ? "" : " · " + p.group), p.x, p.y, p.z, 0, s));
                    }
                }
                continue;
            }
            if (key.equals("own") || key.equals("altar") || key.equals("grind") || key.equals("hot")
                    || key.equals("mat")) {
                if (!on(key)) continue;
                for (Data.Spot s : Spots.of(key)) {
                    if (!Spots.isMarked(s) && !key.equals("own") && !Store.state.areasAllLevels && level > 0
                            && s.level > 0 && (s.level > level + 8 || (s.max > 0 ? s.max : s.level + 10) < level - 12)) {
                        continue;
                    }
                    String lv = s.level > 0 ? (s.exact ? "" : "~") + "Lv " + s.level + (s.max > 0 ? "-" + s.max : "")
                            : "";
                    out.add(new Point(key, s.name(), lv + (lv.isEmpty() ? "" : " · ") + s.why(), s.x, s.y,
                            s.z, s.level, s));
                }
            } else {
                for (Marker m : data().markers) {
                    if (m.k.equals(key) && (on(key) || used.contains(m))) out.add(point(m));
                }
            }
        }
        return out;
    }

    /** Ändert sich, sobald die Karte wieder aufgeht (init), damit geänderte Pakete neu gezeichnet werden. */
    private int marks;
    private List<Pin> pins = List.of();
    private String pinsFor = "";

    private static String state(float zoom) {
        return zoom + "|" + Store.state.mapHidden + "|" + Store.state.areasAllLevels + "|" + Game.level() + "|"
                + Store.state.marked + "|" + Store.state.spots.size() + "|" + saved().size() + "|" + Store.state.lang;
    }

    /** Kacheln nur neu ordnen, wenn sich Zoom oder Auswahl ändern, nie beim Verschieben. */
    private void layout() {
        String now = state(zoom) + "|" + marks + "|" + Store.state.mapMenu + open;
        if (now.equals(pinsFor)) return;
        pinsFor = now;
        Set<String> opened = Store.state.mapMenu ? open : Set.of();
        pins = arrange(points(opened), zoom, opened, false);
    }

    private static List<Pin> miniPins = List.of();
    private static String miniFor = "";
    private static long miniAt;

    /** Dieselben Orte für die kleine Karte: alles klein, Städte nicht zusammengefasst. */
    static List<Pin> mini(float zoom) {
        long now = System.currentTimeMillis();
        // Höchstens zweimal pro Sekunde nachsehen; Wegpunkt-Pakete spätestens alle zehn Sekunden neu
        if (now - miniAt < 500) return miniPins;
        miniAt = now;
        String state = state(zoom) + "|" + now / 10_000;
        if (state.equals(miniFor)) return miniPins;
        miniFor = state;
        miniPins = arrange(points(Set.of()), zoom, Set.of(), true);
        return miniPins;
    }

    /** Was in einer Stadt aufgeht, solange sie klein im Bild ist. Raids, Dungeons und Entdeckungen bleiben immer einzeln. */
    private static final Set<String> IN_CITY = Set.of("travel", "service", "merchant", "craft", "quest", "cave");
    /** Kleinkram: weit herausgezoomt nur ein Punkt. */
    private static final Set<String> SMALL = Set.of("cave", "mat", "craft", "merchant", "hot");
    private static final float SMALL_BELOW = 0.5f;
    /** Höhlen, Material und Mob-Hotspots gibt es überall: noch etwas länger nur ein Punkt. */
    private static final Set<String> COMMON = Set.of("cave", "mat", "hot");
    static final int DOT = 5;

    private static java.util.Map<String, City> cityOf;

    private static String id(String layer, String name, int x, int z) {
        return layer + "|" + name + "|" + x + "|" + z;
    }

    private static City cityOf(Point p) {
        if (cityOf == null) {
            cityOf = new java.util.HashMap<>();
            for (City c : data().cities) {
                for (int i : c.m) {
                    Marker m = data().markers.get(i);
                    if (IN_CITY.contains(m.k)) cityOf.put(id(m.k, m.n, m.x, m.z), c);
                }
            }
        }
        return p.spot != null ? null : cityOf.get(id(p.layer, p.name, p.x, p.z));
    }

    /** Hat die Stadt bei diesem Zoom zu wenig Platz für ihre n Orte? In der Liste aufgeklappte Städte öffnen früher. */
    private static boolean tooSmall(City c, int n, float zoom, boolean opened) {
        if (zoom >= 2 || opened && zoom >= SMALL_BELOW) return false;
        double cells = ((c.x2 - c.x1) * zoom / (PIN + 1) + 1) * ((c.z2 - c.z1) * zoom / (PIN + 1) + 1);
        return n > cells * 0.4;
    }

    /**
     * Ordnet die Symbole für einen Zoom: Städte werden zu einem Symbol, sonst wird nur Gleiches zusammengefasst, und was
     * neben Wichtigerem keinen Platz hat, wird ein kleiner Punkt. Hängt nur an Weltkoordinaten, nie am Ausschnitt.
     */
    static List<Pin> arrange(List<Point> points, float zoom, Set<String> opened, boolean mini) {
        java.util.Map<City, List<Point>> towns = new java.util.LinkedHashMap<>();
        java.util.Map<String, List<Point>> layers = new java.util.LinkedHashMap<>();
        for (Point p : points) {
            City c = cityOf(p);
            if (c != null) towns.computeIfAbsent(c, k -> new ArrayList<>()).add(p);
        }
        // Nur eine Art sichtbar (zum Beispiel nur Quests): dann ist die Art wichtiger als die Stadt
        towns.entrySet().removeIf(e -> mini || e.getValue().stream().map(Point::layer).distinct().count() < 2
                || !tooSmall(e.getKey(), e.getValue().size(), zoom, opened.contains(e.getKey().n)));
        for (Point p : points) {
            City c = cityOf(p);
            if (c == null || !towns.containsKey(c)) layers.computeIfAbsent(p.layer, k -> new ArrayList<>()).add(p);
        }
        List<Pin> first = new ArrayList<>();
        List<Pin> rest = new ArrayList<>();
        for (String[] layer : LAYERS) {
            List<Point> own = layers.get(layer[0]);
            if (own == null) continue;
            boolean dot = zoom < SMALL_BELOW && SMALL.contains(layer[0]) || zoom < 1 && COMMON.contains(layer[0]);
            int size = !mini && LARGE.contains(layer[0]) ? BIG : PIN;
            List<Pin> made = group(own, zoom, dot ? DOT + 2 : size + 1);
            for (Pin p : made) {
                p.dot = dot;
                p.size = size;
            }
            (Set.of("own", "mark", "raid", "dungeon", "altar").contains(layer[0]) ? first : rest).addAll(made);
        }
        List<Pin> cities = new ArrayList<>();
        towns.forEach((c, list) -> {
            Pin pin = new Pin(new Point("cities", c.n, "", (c.x1 + c.x2) / 2, list.get(0).y, (c.z1 + c.z2) / 2, 0, null));
            pin.city = c;
            pin.more.addAll(list);
            cities.add(pin);
        });
        cities.sort(java.util.Comparator.comparingInt((Pin p) -> -p.city.m.length));

        List<Pin> out = new ArrayList<>();
        Tiles tiles = new Tiles();
        for (List<Pin> group : List.of(first, cities, rest)) {
            for (Pin pin : group) {
                if (!pin.dot) {
                    int x = pin.mx(zoom);
                    int y = pin.mz(zoom);
                    if (pin.city != null && tiles.at(x, y, PIN / 2 + 1) != null) {
                        int s = (BIG + PIN) / 2 + 2;
                        for (int[] d : new int[][]{{0, s}, {s, 0}, {-s, 0}, {0, -s}, {s, s}, {-s, s}, {s, -s}, {-s, -s}}) {
                            if (tiles.at(x + d[0], y + d[1], PIN / 2 + 1) != null) continue;
                            pin.dx = d[0];
                            pin.dy = d[1];
                            break;
                        }
                    }
                    if (tiles.at(pin.mx(zoom), pin.mz(zoom), pin.size / 2 + 1) == null) {
                        tiles.add(pin, pin.mx(zoom), pin.mz(zoom));
                        out.add(pin);
                        continue;
                    }
                    pin.dot = true;
                }
                out.add(pin);
            }
        }
        // Punkte erst, wenn alle Kacheln liegen: was darunter verschwände, steht im Tooltip der Kachel
        List<Pin> shown = new ArrayList<>();
        for (Pin pin : out) {
            Pin tile = pin.dot ? tiles.at(pin.mx(zoom), pin.mz(zoom), 1) : null;
            if (tile == null) {
                shown.add(pin);
                continue;
            }
            if (pin.city == null) tile.near.add(pin.point);
            tile.near.addAll(pin.more);
        }
        return shown;
    }

    /** Schon gelegte Kacheln in einem Raster, damit die Suche nach Überdeckung schnell bleibt. */
    private static final class Tiles {
        private static final int CELL = 32;
        private final java.util.Map<Long, List<int[]>> grid = new java.util.HashMap<>();
        private final List<Pin> pins = new ArrayList<>();

        void add(Pin pin, int x, int y) {
            grid.computeIfAbsent(cell(Math.floorDiv(x, CELL), Math.floorDiv(y, CELL)), k -> new ArrayList<>())
                    .add(new int[]{x, y, pins.size()});
            pins.add(pin);
        }

        /** Eine Kachel, der ein Quadrat mit halber Breite half um diesen Punkt zu nahe käme, sonst null. */
        Pin at(int x, int y, int half) {
            int cx = Math.floorDiv(x, CELL);
            int cy = Math.floorDiv(y, CELL);
            for (int i = cx - 1; i <= cx + 1; i++) {
                for (int j = cy - 1; j <= cy + 1; j++) {
                    for (int[] q : grid.getOrDefault(cell(i, j), List.of())) {
                        int need = pins.get(q[2]).size / 2 + half;
                        if (Math.abs(q[0] - x) < need && Math.abs(q[1] - y) < need) return pins.get(q[2]);
                    }
                }
            }
            return null;
        }

        private static long cell(int x, int y) {
            return ((long) x << 32) ^ (y & 0xFFFFFFFFL);
        }
    }

    /** Fasst Orte einer Art zusammen, die bei diesem Zoom näher als size Pixel beieinander liegen. */
    static List<Pin> group(List<Point> points, float zoom, int size) {
        double need = size / zoom;
        List<Pin> out = new ArrayList<>();
        java.util.Map<Long, List<Pin>> grid = new java.util.HashMap<>();
        for (Point p : points) {
            long cx = (long) Math.floor(p.x / need);
            long cz = (long) Math.floor(p.z / need);
            Pin home = null;
            for (long i = cx - 1; i <= cx + 1 && home == null; i++) {
                for (long j = cz - 1; j <= cz + 1 && home == null; j++) {
                    for (Pin q : grid.getOrDefault((i << 32) ^ (j & 0xFFFFFFFFL), List.of())) {
                        if (Math.abs(q.point.x - p.x) < need && Math.abs(q.point.z - p.z) < need) {
                            home = q;
                            break;
                        }
                    }
                }
            }
            if (home != null) {
                home.more.add(p);
                continue;
            }
            Pin pin = new Pin(p);
            out.add(pin);
            grid.computeIfAbsent((cx << 32) ^ (cz & 0xFFFFFFFFL), k -> new ArrayList<>()).add(pin);
        }
        return out;
    }

    /**
     * Symbol eines Ortes: ein freies Item mit Kontur, ohne Kasten. Unter dem Mauszeiger wird es größer (hover).
     * bar = Farbe des Strichs darunter (Level eines Farm-Orts) oder 0.
     */
    static void symbol(GuiGraphicsExtractor g, MapIcons.Icon icon, int x, int y, int size, int bar, boolean hover) {
        float scale = size >= BIG ? 1f : small();
        if (hover) scale *= 1.25f;
        float edge = 16 * scale;
        MapIcons.draw(g, icon.image(), x + (size - edge) / 2, y + (size - edge) / 2, scale);
        if (bar == 0) return;
        g.fill(x + 3, y + size - 1, x + size - 3, y + size + 2, 0xFF000000);
        g.fill(x + 4, y + size, x + size - 4, y + size + 1, bar);
    }

    /** Kleiner runder Punkt mit dunklem Rand. */
    static void dot(GuiGraphicsExtractor g, int x, int y, int size, int color) {
        g.fill(x, y - 1, x + size, y + size + 1, 0xFF000000);
        g.fill(x - 1, y, x + size + 1, y + size, 0xFF000000);
        g.fill(x + 1, y, x + size - 1, y + size, color);
        g.fill(x, y + 1, x + size, y + size - 1, color);
    }

    /** Verkleinerung auf etwa drei Viertel, möglichst so, dass jeder Bildpunkt gleich groß bleibt. */
    private static float small() {
        int gui = McUtils.mc().getWindow().getGuiScale();
        int dots = Math.round(gui * 0.75f);
        return dots == gui ? 0.75f : (float) dots / gui;
    }

    private void drawMarkers(GuiGraphicsExtractor g, int l, int t, int r, int b) {
        Pin over = null;
        // Erst die Punkte, dann die Kacheln; rückwärts, damit wichtige Arten oben liegen
        for (int pass = 0; pass < 2; pass++) {
            for (int i = pins.size() - 1; i >= 0; i--) {
                Pin pin = pins.get(i);
                if (pin.dot != (pass == 0)) continue;
                int size = pin.dot ? DOT : pin.size;
                int x = baseX + pin.mx(zoom) - size / 2;
                int y = baseZ + pin.mz(zoom) - size / 2;
                if (x + size < l || x > r || y + size < t || y > b) continue;
                boolean hover = frame.mouseX >= l && frame.mouseX < r && frame.hover(x - 1, y - 1, size + 2, size + 2);
                if (hover) over = pin;
                Point p = pin.point;
                if (pin.dot) {
                    dot(g, x, y, size, hover ? 0xFFFFFFFF : MapIcons.dot(p.layer));
                } else {
                    symbol(g, pin.icon(), x, y, size, pin.city == null && p.level > 0 ? 0xFF000000 | levelColor(p.level) : 0, hover);
                    if (pin.city == null && !pin.more.isEmpty()) {
                        String n = String.valueOf(pin.more.size() + 1);
                        int w = font.width(n);
                        int nx = size >= BIG ? x + size - w : x + size - 2;
                        int ny = size >= BIG ? y + size - 6 : y + size - 4;
                        for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) g.text(font, n, nx + d[0], ny + d[1], 0xFF000000, false);
                        g.text(font, n, nx, ny, 0xFFFFE27A, false);
                    }
                }
                if (x + size / 2 < l || x + size / 2 >= r) continue;
                frame.click(x - 1, y - 1, size + 2, size + 2, () -> click(pin));
            }
        }
        if (over != null) frame.tooltip(font, tip(over));
    }

    /** Lässt sich das Symbol durch Hineinzoomen noch auflösen? */
    private boolean canOpen(Pin pin) {
        return pin.city != null || !pin.more.isEmpty() && zoom < MAX_ZOOM * 0.99f;
    }

    private void click(Pin pin) {
        if (pin.city != null) {
            show(pin.city, pin.more.size());
        } else if (canOpen(pin)) {
            center(pin.point.x, pin.point.z, zoom * 2f);
        } else {
            toggle(pin.point);
        }
    }

    /** Holt eine Stadt so ins Bild, dass sie ganz passt und ihre n Orte einzeln erscheinen. */
    private void show(City c, int n) {
        float fit = Math.min((mapRight() - mapLeft()) / (float) (c.x2 - c.x1 + 60),
                (mapBottom() - mapTop()) / (float) (c.z2 - c.z1 + 60));
        float to = Math.min(4f, fit);
        while (tooSmall(c, n, to, false)) to *= 1.1f;
        center((c.x1 + c.x2) / 2, (c.z1 + c.z2) / 2, to);
    }

    private List<String> tip(Pin pin) {
        Point p = pin.point;
        List<String> tip = new ArrayList<>();
        if (pin.city != null) {
            tip.add("§e" + p.name);
            tip.addAll(counts(pin.more));
        } else if (pin.more.isEmpty()) {
            tip.add("§e" + p.name);
            if (!p.detail.isEmpty()) tip.add("§7" + p.detail);
            tip.add("§8" + p.x + " " + p.y + " " + p.z);
        } else {
            tip.add("§e" + (pin.more.size() + 1) + "× " + layerName(p.layer));
            tip.add("§f" + p.name);
            for (int i = 0; i < pin.more.size() && i < 8; i++) tip.add("§f" + pin.more.get(i).name);
            if (pin.more.size() > 8) tip.add("§7+ " + (pin.more.size() - 8) + Lang.t(" more", " weitere"));
        }
        if (!pin.near.isEmpty()) {
            tip.add("§7" + Lang.t("Also here:", "Auch hier:"));
            tip.addAll(pin.near.size() <= 4 ? pin.near.stream().map(q -> "§f" + q.name).toList() : counts(pin.near));
        }
        tip.add(canOpen(pin) ? Lang.t("§aClick: zoom in", "§aKlick: hineinzoomen")
                : Spots.isMarked(spotOf(p)) ? Lang.t("§aClick: remove waypoint", "§aKlick: Wegpunkt entfernen")
                : Lang.t("§aClick: set waypoint", "§aKlick: als Wegpunkt setzen"));
        return tip;
    }

    /** „12× Händler“ je Art, in der Reihenfolge der Filter. */
    private static List<String> counts(List<Point> points) {
        List<String> out = new ArrayList<>();
        for (String[] layer : LAYERS) {
            long n = points.stream().filter(p -> p.layer.equals(layer[0])).count();
            if (n > 0) out.add("§f" + n + "× §7" + layerName(layer[0]));
        }
        return out;
    }

    private static void toggle(Point p) {
        Data.Spot s = spotOf(p);
        if (Spots.isMarked(s)) Spots.unmark();
        else Spots.mark(s);
    }

    /** Städtenamen über den Symbolen, auf dunklem Grund; bei wenig Platz gewinnen die größeren Städte. */
    private void drawCityNames(GuiGraphicsExtractor g, int l, int t, int r, int b) {
        List<int[]> taken = new ArrayList<>();
        for (City c : bySize()) {
            int w = font.width(c.n);
            Pin tile = tileOf(c);
            int x = (tile != null ? baseX + tile.mx(zoom) : px((c.x1 + c.x2) / 2)) - w / 2;
            int y = (tile != null ? baseZ + tile.mz(zoom) : pz(c.z1)) - PIN / 2 - (tile != null ? 12 : 15);
            boolean free = true;
            for (int[] q : taken) {
                if (x < q[0] + q[1] + 8 && q[0] < x + w + 8 && Math.abs(y - q[2]) < 14) free = false;
            }
            if (!free) continue;
            taken.add(new int[]{x, w, y});
            if (x + w < l || x > r || y + 12 < t || y > b) continue;
            g.fill(x - 4, y - 3, x + w + 4, y + 10, 0xC8000000);
            g.outline(x - 4, y - 3, w + 8, 13, 0xFFE8B830);
            g.text(font, c.n, x, y, 0xFFFFE27A, true);
        }
    }

    /** Das Stadtsymbol, wenn die Stadt gerade zusammengefasst ist. */
    private Pin tileOf(City c) {
        for (Pin p : pins) if (p.city == c && !p.dot) return p;
        return null;
    }

    private static List<City> bySize;

    private static List<City> bySize() {
        if (bySize == null) {
            bySize = new ArrayList<>(data().cities);
            bySize.sort(java.util.Comparator.comparingInt((City c) -> -c.m.length));
        }
        return bySize;
    }

    /** Ein Ziel mit pulsierendem Ring: Quest mit ihrem Symbol, Wegpunkt mit Wegstern; außerhalb des Bildes am Rand. */
    private void drawTarget(GuiGraphicsExtractor g, Goal s, int l, int t, int r, int b) {
        int size = Waypoint.SIZE * 2;
        int tx = Math.round(screenX(s.x()));
        int tz = Math.round(screenZ(s.z()));
        int half = size / 2 + 3;
        int x = Math.max(l + half, Math.min(r - half, tx));
        int y = Math.max(t + half, Math.min(b - half - 12, tz));
        boolean outside = x != tx || y != tz;
        double beat = System.currentTimeMillis() % 1200 / 1200.0;
        int ring = half - 4 + (int) (beat * 10);
        int fade = (int) (230 * (1 - beat)) << 24;
        for (int i = 0; i < 2; i++) g.outline(x - ring - i, y - ring - i, 2 * (ring + i), 2 * (ring + i), fade | 0xFFE27A);
        g.fill(x - half + 1, y - half + 1, x + half - 1, y + half - 1, 0xB0000000);
        g.outline(x - half + 1, y - half + 1, 2 * half - 2, 2 * half - 2, 0xFFFFE27A);
        if (s.quest()) MapIcons.draw(g, s.icon().image(), x - 16, y - 16, 2f);
        else Ui.sprite(g, Waypoint.TEXTURE, x - Waypoint.SIZE, y - Waypoint.SIZE, Waypoint.SIZE, 2f);
        String label = s.name() + (outside ? distance(s.x(), s.z()) : "");
        int w = font.width(label);
        int lx = Math.max(l + 4, Math.min(r - w - 4, x - w / 2));
        g.fill(lx - 3, y + half, lx + w + 3, y + half + 12, 0xD8000000);
        Ui.text(g, font, label, lx, y + half + 2, 0xFFFFE27A);
        frame.click(x - half, y - half, 2 * half, 2 * half, () -> {
            if (outside) center(s.x(), s.z(), zoom);
            else if (!s.quest()) Spots.unmark();
        });
        if (frame.hover(x - half, y - half, 2 * half, 2 * half)) {
            frame.tooltip(font, List.of("§e" + s.name(), "§8" + s.x() + " " + s.y() + " " + s.z(), outside
                    ? Lang.t("§aClick: show on the map", "§aKlick: auf der Karte zeigen")
                    : s.quest() ? Lang.t("§7You are tracking this", "§7Verfolgst du gerade")
                    : Lang.t("§aClick: remove waypoint", "§aKlick: Wegpunkt entfernen")));
        }
    }

    private static String distance(int x, int z) {
        if (McUtils.player() == null) return "";
        double d = Math.hypot(x - McUtils.player().getX(), z - McUtils.player().getZ());
        return " " + (d >= 1000 ? String.format(java.util.Locale.ROOT, "%.1f km", d / 1000) : Math.round(d) + " m");
    }

    private void center(int x, int z, float to) {
        centerX = x;
        centerZ = z;
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, to));
    }

    // ------------------------------------------------------------- Städteliste

    /** Aufgeklappte Städte, bleibt bis zum Spielende gemerkt. */
    private static final Set<String> open = new java.util.LinkedHashSet<>();
    private static int menuScroll;

    /** Reihenfolge der Abschnitte in einer Stadt. */
    private static final List<String> SECTIONS = List.of("travel", "service", "merchant", "craft", "quest", "dungeon",
            "raid", "discovery", "cave");

    /** Orte einer Stadt je Abschnitt, darin nach Namen. */
    static java.util.Map<String, List<Marker>> sections(City c) {
        java.util.Map<String, List<Marker>> out = new java.util.LinkedHashMap<>();
        for (String key : SECTIONS) {
            List<Marker> in = new ArrayList<>();
            for (int i : c.m) if (data().markers.get(i).k.equals(key)) in.add(data().markers.get(i));
            in.sort(java.util.Comparator.comparing((Marker m) -> m.n).thenComparingInt(m -> m.x));
            if (!in.isEmpty()) out.put(key, in);
        }
        return out;
    }

    private static final java.util.Map<City, java.util.Map<String, List<Marker>>> SORTED = new java.util.HashMap<>();

    private void drawCities(GuiGraphicsExtractor g, int t, int b) {
        int x = 6;
        Ui.panel(g, 2, t - 4, MENU + 2, b - t + 8);
        Ui.text(g, font, Lang.t("Cities", "Städte") + " (" + data().cities.size() + ")", x + 2, t + 2, Ui.GOLD);
        if (!open.isEmpty()) {
            String all = Lang.t("close all", "alle zu");
            int w = font.width(all);
            boolean hover = frame.hover(MENU - w - 2, t, w + 4, 12);
            Ui.text(g, font, all, MENU - w, t + 2, hover ? Ui.TEXT : Ui.MUTED);
            frame.click(MENU - w - 2, t, w + 4, 12, open::clear);
        }
        int top = t + 14;
        int w = MENU - 6;
        int y = top - menuScroll;
        frame.clip(top, b);
        g.enableScissor(4, top, MENU + 2, b);
        for (City c : data().cities) {
            boolean isOpen = open.contains(c.n);
            if (y + 16 > top && y < b) {
                boolean hover = frame.hover(x, y, w, 15);
                Ui.row(g, x, y, w, 15, Ui.GOLD, isOpen, hover);
                arrow(g, x + 7, y + 4, isOpen);
                String n = String.valueOf(c.m.length);
                Ui.text(g, font, Ui.cut(font, c.n, w - 26 - font.width(n)), x + 18, y + 4, isOpen ? Ui.ON_TEXT : Ui.TEXT);
                Ui.text(g, font, n, x + w - 4 - font.width(n), y + 4, Ui.MUTED);
                frame.click(x, y, w, 15, () -> {
                    if (open.remove(c.n)) return;
                    open.add(c.n);
                    show(c, 0);
                });
            }
            y += 17;
            if (!isOpen) continue;
            for (var section : SORTED.computeIfAbsent(c, MapScreen::sections).entrySet()) {
                if (y + 12 > top && y < b) {
                    Ui.text(g, font, Ui.cut(font, layerName(section.getKey()), w - 8), x + 6, y + 2, Ui.MUTED);
                }
                y += 12;
                for (Marker m : section.getValue()) {
                    if (y + 15 > top && y < b) drawPlace(g, m, x + 6, y, w - 6);
                    y += 15;
                }
            }
            y += 4;
        }
        g.disableScissor();
        frame.noClip();
        menuScroll = Math.max(0, Math.min(menuScroll, y + menuScroll - b));
    }

    /** Eine Zeile der Städteliste: Symbol, Name, Entfernung; Klick setzt den Wegpunkt. */
    private void drawPlace(GuiGraphicsExtractor g, Marker m, int x, int y, int w) {
        Point p = point(m);
        boolean marked = Spots.isMarked(spotOf(p));
        boolean hover = frame.hover(x, y, w, 14);
        if (marked) g.fill(x, y, x + w, y + 14, 0x5045D85A);
        else if (hover) g.fill(x, y, x + w, y + 14, Ui.ROW_HOVER);
        symbol(g, MapIcons.of(m.k, m.n), x + 2, y + 1, 12, 0, false);
        String far = marked ? "✔" : distance(m.x, m.z).trim();
        Ui.text(g, font, Ui.cut(font, m.n, w - 24 - font.width(far)), x + 18, y + 3, marked ? Ui.ON_TEXT : Ui.TEXT);
        Ui.text(g, font, far, x + w - 2 - font.width(far), y + 3, marked ? Ui.GREEN : Ui.MUTED);
        if (hover) {
            frame.tooltip(font, List.of("§e" + m.n, "§8" + m.x + " " + m.y + " " + m.z, marked
                    ? Lang.t("§aClick: remove waypoint", "§aKlick: Wegpunkt entfernen")
                    : Lang.t("§aClick: set waypoint", "§aKlick: als Wegpunkt setzen")));
        }
        frame.click(x, y, w, 14, () -> {
            toggle(p);
            if (Spots.isMarked(spotOf(p))) center(m.x, m.z, Math.max(zoom, 1.5f));
        });
    }

    /** Kleiner Pfeil: nach rechts zu, nach unten offen. */
    private static void arrow(GuiGraphicsExtractor g, int x, int y, boolean down) {
        for (int i = 0; i < 4; i++) {
            if (down) g.fill(x + i, y + 1 + i, x + 7 - i, y + 2 + i, 0xFFFFE27A);
            else g.fill(x + 1 + i, y + i, x + 2 + i, y + 7 - i, 0xFFFFE27A);
        }
    }

    private static String key(Point p) {
        return spotOf(p).key();
    }

    /** Ort als Ziel-Eintrag, damit „Wegpunkt setzen“ für alle Arten gleich funktioniert. */
    private static Data.Spot spotOf(Point p) {
        if (p.spot != null) return p.spot;
        Data.Spot s = new Data.Spot();
        s.kind = "map";
        s.name = p.name;
        s.x = p.x;
        s.y = p.y;
        s.z = p.z;
        return s;
    }

    private static final int[] LEVEL_COLORS = {0x45D85A, 0xF2D43D, 0xFF9632, 0xFF4F4F, 0xC668FF, 0x4FB4FF};

    private static int levelColor(int level) {
        return LEVEL_COLORS[Math.min(LEVEL_COLORS.length - 1, Math.max(0, (level - 1) / 20))];
    }

    private void drawPlayer(GuiGraphicsExtractor g) {
        if (McUtils.player() == null) return;
        MiniMap.me(g, screenX(McUtils.player().getX()), screenZ(McUtils.player().getZ()),
                (float) Math.toRadians(McUtils.player().getYRot() + 180));
    }

    /** Kopfleiste: Titel, Filter als Item-Plätze, Knöpfe. */
    private void drawHeader(GuiGraphicsExtractor g) {
        Ui.panel(g, 0, 0, width, HEAD);
        // Drei Striche: Städteliste auf und zu
        boolean menu = Store.state.mapMenu;
        Ui.slot(g, 5, 4, 20, menu ? Ui.ON_EDGE : frame.hover(5, 4, 20, 20) ? 0xFFFFFFFF : 0);
        for (int i = 0; i < 3; i++) g.fill(9, 9 + i * 4, 21, 11 + i * 4, menu ? Ui.ON_EDGE : Ui.TEXT);
        if (frame.hover(5, 4, 20, 20)) {
            frame.tooltip(font, List.of(Lang.t("City list: open a city and click a place to set the waypoint.",
                    "Städteliste: Stadt aufklappen und Ort anklicken, das setzt den Wegpunkt.")));
        }
        frame.click(5, 4, 20, 20, () -> {
            Store.state.mapMenu = !Store.state.mapMenu;
            Store.changed();
        });
        int x = 30;
        if (width >= 520) {
            Ui.big(g, font, Lang.t("Map", "Karte"), x, 8, 1.5f, Ui.GOLD);
            x += (int) (font.width(Lang.t("Map", "Karte")) * 1.5f) + 12;
        }
        // Knöpfe rechts
        int right = width - 6;
        String back = Lang.t("Back", "Zurück");
        right -= font.width(back) + 14;
        Ui.button(g, font, frame, back, right, 7, false, this::onClose);
        String packs = Lang.t("Packs", "Pakete");
        right -= font.width(packs) + 18;
        Ui.button(g, font, frame, packs, right, 7, false, () -> McUtils.setScreen(new MarkScreen(this)));
        if (frame.hover(right, 7, font.width(packs) + 14, 15)) {
            frame.tooltip(font, List.of("§e" + Lang.t("Waypoint packs", "Wegpunkt-Pakete"),
                    Lang.t("Own waypoints in categories, also visible in the world", "Eigene Wegpunkte in Kategorien, auch in der Welt sichtbar")));
        }
        // Filter
        int slot = 18;
        int room = right - 8 - x;
        int step = Math.max(slot + 1, Math.min(slot + 4, room / LAYERS.length));
        for (String[] layer : LAYERS) {
            if (x + slot > right - 6) break;
            boolean shown = on(layer[0]);
            Ui.slot(g, x, 5, slot, shown ? Ui.ON_EDGE : 0);
            MapIcons.draw(g, MapIcons.of(layer[0], "").image(), x + 2, 7, 14 / 16f);
            if (!shown) g.fill(x + 1, 6, x + slot - 1, 6 + slot - 2, 0xA0000000);
            if (frame.hover(x, 5, slot, slot)) {
                frame.tooltip(font, List.of(layerName(layer[0]), shown
                        ? Lang.t("§7Click: hide", "§7Klick: ausblenden") : Lang.t("§7Click: show", "§7Klick: zeigen")));
            }
            String key = layer[0];
            frame.click(x, 5, slot, slot, () -> {
                if (!Store.state.mapHidden.remove(key)) Store.state.mapHidden.add(key);
                Store.changed();
            });
            x += step;
        }
    }

    private void drawZoom(GuiGraphicsExtractor g, int r, int b) {
        // Unten rechts, damit oben alle Filter Platz haben
        int right = r - 28;
        String me = Lang.t("Me", "Ich");
        right -= font.width(me) + 14;
        Ui.button(g, font, frame, me, right, b - 24, false, this::centerOnPlayer);
        String lv = Store.state.areasAllLevels ? Lang.t("All levels", "Alle Level") : Lang.t("My level", "Mein Level");
        right -= font.width(lv) + 14 + 3;
        Ui.button(g, font, frame, lv, right, b - 24, false, () -> {
            Store.state.areasAllLevels = !Store.state.areasAllLevels;
            Store.changed();
        });
        String gu = Lang.t("Guilds", "Gilden");
        int gw = font.width(gu) + 14;
        right -= gw + 3;
        Ui.button(g, font, frame, gu, right, b - 24, guild, () -> guild = !guild);
        if (frame.hover(right, b - 24, gw, 15)) {
            frame.tooltip(font, List.of("§e" + Lang.t("Guild view", "Gilden-Ansicht"),
                    Lang.t("Who owns which territory, trade routes and attacks", "Wem welches Gebiet gehört, Handelswege und Angriffe")));
        }
        int x = r - 22;
        Ui.button(g, font, frame, "+", x, b - 44, false, () -> zoomAt(1.5f, (mapLeft() + mapRight()) / 2.0,
                (mapTop() + mapBottom()) / 2.0));
        Ui.button(g, font, frame, "-", x, b - 24, false, () -> zoomAt(1 / 1.5f, (mapLeft() + mapRight()) / 2.0,
                (mapTop() + mapBottom()) / 2.0));
    }

    private void centerOnPlayer() {
        if (McUtils.player() == null) return;
        centerX = (float) McUtils.player().getX();
        centerZ = (float) McUtils.player().getZ();
    }

    /** Zoomen, wobei der Punkt unter der Maus stehen bleibt. */
    private void zoomAt(float factor, double sx, double sy) {
        double wx = worldX(sx);
        double wz = worldZ(sy);
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * factor));
        centerX = (float) (wx - (sx - (mapLeft() + mapRight()) / 2.0) / zoom);
        centerZ = (float) (wz - (sy - (mapTop() + mapBottom()) / 2.0) / zoom);
    }

    // ------------------------------------------------------------- Eingaben

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse() && frame.press(event.x(), event.y())) return true;
        boolean inMap = event.x() >= mapLeft() && event.x() < mapRight() && event.y() >= mapTop()
                && event.y() < mapBottom();
        if (inMap && event.isLeftMouse()) {
            dragging = true;
            moved = false;
            dragStartX = event.x();
            dragStartY = event.y();
            return true;
        }
        if (inMap && event.button() == InputConstants.MOUSE_BUTTON_RIGHT && McUtils.player() != null) {
            // eigener Zielpunkt an der Stelle der Maus
            Data.Spot s = new Data.Spot();
            s.kind = "map";
            s.name = Lang.t("Map point", "Kartenpunkt");
            s.x = (int) Math.floor(worldX(event.x()));
            s.z = (int) Math.floor(worldZ(event.y()));
            s.y = McUtils.player().getBlockY();
            Spots.mark(s);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging) {
            if (Math.abs(event.x() - dragStartX) + Math.abs(event.y() - dragStartY) > 2) moved = true;
            centerX -= (float) (dx / zoom);
            centerZ -= (float) (dy / zoom);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (Store.state.mapMenu && x < mapLeft() - 4 && y > HEAD) {
            menuScroll = Math.max(0, menuScroll - (int) (dy * 30));
            return true;
        }
        if (dy != 0) zoomAt(dy > 0 ? 1.25f : 0.8f, x, y);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        float step = 60 / zoom;
        double cx = (mapLeft() + mapRight()) / 2.0;
        double cy = (mapTop() + mapBottom()) / 2.0;
        switch (key) {
            case InputConstants.KEY_EQUALS, InputConstants.KEY_ADD -> zoomAt(1.5f, cx, cy);
            case InputConstants.KEY_MINUS -> zoomAt(1 / 1.5f, cx, cy);
            case InputConstants.KEY_SPACE -> centerOnPlayer();
            case InputConstants.KEY_W, InputConstants.KEY_UP -> centerZ -= step;
            case InputConstants.KEY_S, InputConstants.KEY_DOWN -> centerZ += step;
            case InputConstants.KEY_A, InputConstants.KEY_LEFT -> centerX -= step;
            case InputConstants.KEY_D, InputConstants.KEY_RIGHT -> centerX += step;
            default -> {
                // Jede Taste führt zu ihrer Ansicht; noch einmal gedrückt schließt sie die Karte
                boolean toGuild = WynnPfadClient.isGuildKey(event);
                if (toGuild || WynnPfadClient.isMapKey(event)) {
                    if (guild == toGuild) onClose();
                    else guild = toGuild;
                    return true;
                }
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        McUtils.setScreen(parent);
    }

    /** Für Tests: Fehler in Kartendaten, Symbolen und Gruppierung, leer wenn alles stimmt. */
    public static String problems() {
        StringBuilder out = new StringBuilder();
        for (String image : MapIcons.images()) {
            if (!MapIcons.exists(image)) out.append("Symbol fehlt: ").append(image).append("; ");
        }
        List<Point> all = new ArrayList<>();
        for (Marker m : data().markers) {
            if (MapIcons.of(m.k, m.n) == null) out.append("ohne Symbol: ").append(m.n).append("; ");
            all.add(point(m));
        }
        if (data().cities.size() < 40) out.append("Städte: ").append(data().cities.size()).append("; ");
        for (City c : data().cities) {
            int n = sections(c).values().stream().mapToInt(List::size).sum();
            if (n != c.m.length) out.append(c.n).append(": ").append(n).append(" von ").append(c.m.length).append("; ");
        }
        for (float z = MIN_ZOOM; z <= MAX_ZOOM; z *= 1.25f) {
            List<Pin> pins = arrange(all, z, Set.of(), false);
            int n = 0;
            for (Pin p : pins) {
                n += (p.city == null ? 1 : 0) + p.more.size() + p.near.size();
                if (p.city != null && z >= 2) out.append("Zoom ").append(z).append(" Stadt zu: ").append(p.point.name).append("; ");
                if (p.city == null && p.more.stream().anyMatch(q -> !q.layer.equals(p.point.layer))) {
                    out.append("Zoom ").append(z).append(" gemischt: ").append(p.point.name).append("; ");
                }
                if (p.dot) continue;
                for (Pin q : pins) {
                    if (p == q) continue;
                    int need = q.dot ? p.size / 2 : (p.size + q.size) / 2;
                    if (Math.abs(p.mx(z) - q.mx(z)) < need && Math.abs(p.mz(z) - q.mz(z)) < need) {
                        out.append("Zoom ").append(z).append(" Überdeckung ").append(p.point.name).append("; ");
                    }
                }
            }
            if (n != all.size()) out.append("Zoom ").append(z).append(": ").append(n).append(" Orte; ");
        }
        return out.toString();
    }

    /** Für Vorschau und Tests: alle Symbole eines Zooms als Zeilen „Art|Name|Anzahl|x|y|Punkt|Bild|Farbe|Größe“ (Pixel ab Weltursprung). */
    public static List<String> layoutLines(float zoom, Set<String> hidden, boolean mini) {
        List<Point> all = new ArrayList<>();
        for (String[] layer : LAYERS) {
            for (Marker m : data().markers) if (m.k.equals(layer[0]) && !hidden.contains(m.k)) all.add(point(m));
        }
        List<String> out = new ArrayList<>();
        for (Pin p : arrange(all, zoom, Set.of(), mini)) {
            out.add(String.join("|", p.point.layer, p.point.name, String.valueOf(p.city != null ? p.more.size() : p.more.size() + 1),
                    String.valueOf(p.mx(zoom)), String.valueOf(p.mz(zoom)), p.dot ? "1" : "0", p.icon().image(),
                    Integer.toHexString(p.dot ? MapIcons.dot(p.point.layer) : p.icon().color()), String.valueOf(p.size)));
        }
        return out;
    }

    /** Für Tests: wie viele Gebiete und Orte geladen sind. */
    static String summary() {
        return data().territories.size() + " / " + data().markers.size();
    }

    /** Namen aller Quests, die in den Kartendaten einen Startpunkt haben. */
    /** Quests ohne Kartenpunkt (aus dem Wiki, tools/gen_quests.py). */
    private static final java.util.Set<String> MORE_QUESTS = moreQuests();

    private static java.util.Set<String> moreQuests() {
        try (var in = MapScreen.class.getResourceAsStream("/assets/wynnpath/quests.json")) {
            return java.util.Set.copyOf(com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,
                    java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("quests").keySet());
        } catch (java.io.IOException | RuntimeException e) {
            return java.util.Set.of();
        }
    }

    static java.util.Set<String> questNames() {
        java.util.Set<String> out = new java.util.TreeSet<>();
        for (Marker m : data().markers) if ("quest".equals(m.k)) out.add(m.n);
        out.addAll(MORE_QUESTS);
        return out;
    }
}
