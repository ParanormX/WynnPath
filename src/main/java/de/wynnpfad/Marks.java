package de.wynnpfad;

import com.google.gson.Gson;
import com.wynntils.mc.event.RenderLevelEvent;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Eigene Wegpunkte in Paketen und Kategorien: in der Welt als Würfel-Umriss, Name und Entfernung, auf der Karte als
 * Punkt. Nur Orte, die der Spieler selbst setzt oder als Text einfügt; nichts wird erkannt. Gezeichnet wird auf dem
 * HUD aus der Kamera-Matrix des letzten Bildes. Copyright (c) 2026 WynnPath.
 */
public final class Marks {
    /** Ein Paket mit gemeinsamem Schalter. */
    public static final class Pack {
        public String name = "";
        public String note = "";
        public boolean on = true;
        public List<Group> groups = new ArrayList<>();
        public List<Point> points = new ArrayList<>();
    }

    /** Kategorie: Farbe und Sichtbarkeit für ihre Punkte. */
    public static final class Group {
        public String name = "";
        public int color = COLORS[0];
        public boolean on = true;
    }

    /** Ein Wegpunkt; group = Name der Kategorie, leer = ohne. */
    public static final class Point {
        public String name = "";
        public int x;
        public int y;
        public int z;
        public String group = "";
        public boolean on = true;
        public boolean block = true;
        public boolean text = true;
        public boolean distance = true;
        /** Auch durch Wände sichtbar. */
        public boolean through = true;
    }

    public static final int[] COLORS = {0xFFE27A, 0xFF5C5C, 0x5CFF7A, 0x5CB8FF, 0xD57BFF, 0xFF9A3C, 0x5CFFF0, 0xFFFFFF};
    /** Weiter reicht kein Umriss, und mehr als so viele Punkte zeichnet ein Bild nicht. */
    private static final int MOST = 80;
    private static final int LIMIT = 2000;
    private static final String PREFIX = "WynnPath-Marks:";

    private static Matrix4f view;
    private static Vec3 eye = Vec3.ZERO;
    /** Vorschau des Welt-Editors. */
    static Point preview;
    private static List<Seen> near = List.of();
    private static long nearAt;

    private record Seen(Point point, int color, boolean clear, double distance) {}

    public Marks() {}

    // ------------------------------------------------------------- Pakete

    static Pack create(String name) {
        Pack p = new Pack();
        p.name = name;
        Store.state.packs.add(p);
        Store.changed();
        return p;
    }

    public static int color(Pack pack, Point p) {
        for (Group g : pack.groups) if (g.name.equals(p.group)) return g.color;
        return COLORS[0];
    }

    public static boolean visible(Pack pack, Point p) {
        if (!pack.on || !p.on) return false;
        for (Group g : pack.groups) if (g.name.equals(p.group)) return g.on;
        return true;
    }

    /** Löscht eine Kategorie; ihre Punkte bleiben ohne Kategorie. */
    public static void removeGroup(Pack pack, Group group) {
        pack.groups.remove(group);
        for (Point p : pack.points) if (p.group.equals(group.name)) p.group = "";
    }

    /** Benennt um und zieht die Punkte mit; ein leerer oder vergebener Name ändert nichts. */
    public static void renameGroup(Pack pack, Group group, String name) {
        String to = name.strip();
        if (to.isEmpty()) return;
        for (Group g : pack.groups) if (g != group && g.name.equals(to)) return;
        for (Point p : pack.points) if (p.group.equals(group.name)) p.group = to;
        group.name = to;
    }

    public static String freeName(List<String> used, String base) {
        String name = base;
        for (int i = 2; used.contains(name); i++) name = base + " " + i;
        return name;
    }

    public static Pack copy(Pack pack) {
        return fromText(toText(pack));
    }

    public static String toText(Pack pack) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
                zip.write(new Gson().toJson(pack).getBytes(StandardCharsets.UTF_8));
            }
            return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
        } catch (java.io.IOException e) {
            return "";
        }
    }

    /** Liest ein geteiltes Paket; null, wenn der Text keins ist. Fremder Text: Längen und Mengen begrenzt. */
    public static Pack fromText(String text) {
        if (text == null) return null;
        String t = text.strip();
        if (!t.startsWith(PREFIX) || t.length() > 400_000) return null;
        try (GZIPInputStream zip = new GZIPInputStream(new ByteArrayInputStream(
                Base64.getUrlDecoder().decode(t.substring(PREFIX.length()))))) {
            byte[] raw = zip.readNBytes(1_500_000);
            if (zip.read() >= 0) return null;
            Pack in = new Gson().fromJson(new String(raw, StandardCharsets.UTF_8), Pack.class);
            if (in == null || in.points == null) return null;
            Pack out = new Pack();
            out.name = clean(in.name, 40);
            if (out.name.isEmpty()) out.name = "WynnPath";
            out.note = clean(in.note, 200);
            if (in.groups != null) {
                for (Group g : in.groups) {
                    if (g == null || out.groups.size() >= 50 || clean(g.name, 30).isEmpty()) continue;
                    Group n = new Group();
                    n.name = clean(g.name, 30);
                    n.color = g.color & 0xFFFFFF;
                    n.on = g.on;
                    if (out.groups.stream().noneMatch(o -> o.name.equals(n.name))) out.groups.add(n);
                }
            }
            for (Point p : in.points) {
                if (p == null || out.points.size() >= LIMIT) continue;
                p.name = clean(p.name, 40);
                String group = clean(p.group, 30);
                p.group = out.groups.stream().anyMatch(g -> g.name.equals(group)) ? group : "";
                out.points.add(p);
            }
            return out;
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    private static String clean(String s, int max) {
        if (s == null) return "";
        String t = s.replaceAll("[\\p{Cntrl}§]", "").strip();
        return t.length() > max ? t.substring(0, max) : t;
    }

    /** Fertiges Paket: Startpunkte der Zeitrennen (Quelle: wissen/reittier-futter.md). */
    public static Pack trials() {
        Pack pack = new Pack();
        pack.name = Lang.t("Time Trial starts", "Starts der Zeitrennen");
        String[] kinds = {"Horse", "Wyvern", "Adasaur"};
        for (int i = 0; i < kinds.length; i++) {
            Group g = new Group();
            g.name = kinds[i];
            g.color = COLORS[i];
            pack.groups.add(g);
        }
        for (Stable.Trial t : Stable.table().trials) {
            if (t.pos == null) continue;
            Point p = new Point();
            p.name = t.name;
            p.x = t.pos[0];
            p.y = t.pos[1];
            p.z = t.pos[2];
            p.group = t.mount;
            pack.points.add(p);
        }
        return pack;
    }

    /** Ein Ort aus courses.json: Name, Art (parkour/maze), Position, Level. */
    private static final class Course {
        String n;
        String k;
        int[] p;
        int l;
    }

    /** Fertiges Paket: Eingänge der Höhlen mit Parkour oder Irrgarten (Quelle: wissen/parkour-und-irrgarten.md). */
    public static Pack courses() {
        Pack pack = new Pack();
        pack.name = Lang.t("Parkour and mazes", "Parkour und Irrgärten");
        pack.note = Lang.t("Cave entrances from the Wynncraft Wiki", "Höhleneingänge aus dem Wynncraft-Wiki");
        String[] kinds = {"parkour", "maze"};
        String[] names = {"Parkour", Lang.t("Maze", "Irrgarten")};
        for (int i = 0; i < 2; i++) {
            Group g = new Group();
            g.name = names[i];
            g.color = COLORS[i + 2];
            pack.groups.add(g);
        }
        Course[] all = EditorData.read("courses.json", Course[].class);
        for (Course c : all) {
            Point p = new Point();
            p.name = c.n + (c.l > 0 ? " Lv " + c.l : "");
            p.x = c.p[0];
            p.y = c.p[1];
            p.z = c.p[2];
            p.group = names[kinds[1].equals(c.k) ? 1 : 0];
            pack.points.add(p);
        }
        return pack;
    }

    // ------------------------------------------------------------- Welt

    @SubscribeEvent
    public void onRender(RenderLevelEvent.Post event) {
        if (Store.state.packs.isEmpty() && preview == null) return;
        var camera = event.getCameraRenderState();
        eye = camera.pos;
        view = new Matrix4f(event.getProjectionMatrix())
                .rotateX((float) Math.toRadians(camera.xRot))
                .rotateY((float) Math.toRadians(camera.yRot + 180));
    }

    /** Weltpunkt → Bildschirm {x, y}; null hinter der Kamera. */
    private static float[] project(double x, double y, double z, int w, int h) {
        Vector4f v = new Vector4f((float) (x - eye.x), (float) (y - eye.y), (float) (z - eye.z), 1);
        view.transform(v);
        if (v.w <= 0.05f) return null;
        return new float[]{(v.x / v.w + 1) / 2 * w, (1 - v.y / v.w) / 2 * h};
    }

    /** Viermal je Sekunde: welche Punkte in Reichweite sind und ob eine Wand davor steht. */
    private static void look() {
        long now = System.currentTimeMillis();
        if (now - nearAt < 250) return;
        nearAt = now;
        List<Seen> out = new ArrayList<>();
        var player = McUtils.player();
        double range = Store.state.markRange;
        for (Pack pack : Store.state.packs) {
            if (!pack.on) continue;
            for (Point p : pack.points) {
                if (!visible(pack, p)) continue;
                Vec3 mid = new Vec3(p.x + 0.5, p.y + 0.5, p.z + 0.5);
                double d = mid.distanceTo(player.getEyePosition());
                if (d <= range) out.add(new Seen(p, color(pack, p), true, d));
            }
        }
        out.sort(java.util.Comparator.comparingDouble(Seen::distance));
        if (out.size() > MOST) out = new ArrayList<>(out.subList(0, MOST));
        out.replaceAll(s -> s.point().through ? s : new Seen(s.point(), s.color(), clear(s.point()), s.distance()));
        near = out;
    }

    private static boolean clear(Point p) {
        var player = McUtils.player();
        Vec3 mid = new Vec3(p.x + 0.5, p.y + 0.5, p.z + 0.5);
        var hit = player.level().clip(new ClipContext(player.getEyePosition(), mid, ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(mid) < 1.8;
    }

    static void draw(GuiGraphicsExtractor g, Font font, int w, int h) {
        if (view == null || McUtils.player() == null || Store.state.packs.isEmpty() && preview == null) return;
        look();
        for (int i = near.size() - 1; i >= 0; i--) {
            Seen s = near.get(i);
            if (s.clear()) point(g, font, s.point(), s.color(), w, h, 0xC0);
        }
        if (preview != null) point(g, font, preview, 0xFFFFFF, w, h, 0xFF);
    }

    private static final int[][] EDGES = {{0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    private static void point(GuiGraphicsExtractor g, Font font, Point p, int color, int w, int h, int alpha) {
        if (p.block) {
            float[][] c = new float[8][];
            for (int i = 0; i < 8; i++) c[i] = project(p.x + (i & 1), p.y + (i >> 2), p.z + (i >> 1 & 1), w, h);
            for (int[] e : EDGES) if (c[e[0]] != null && c[e[1]] != null) line(g, c[e[0]], c[e[1]], alpha << 24 | color, w, h);
        }
        if (!p.text && !p.distance) return;
        float[] at = project(p.x + 0.5, p.y + 1.4, p.z + 0.5, w, h);
        if (at == null || at[0] < -60 || at[0] > w + 60 || at[1] < -10 || at[1] > h + 10) return;
        double d = Math.sqrt(McUtils.player().distanceToSqr(p.x + 0.5, p.y + 0.5, p.z + 0.5));
        String text = (p.text ? p.name : "") + (p.distance ? (p.text && !p.name.isEmpty() ? " " : "") + (int) d + "m" : "");
        if (text.isEmpty()) return;
        int tw = font.width(text);
        int x = Math.round(at[0]) - tw / 2;
        int y = Math.round(at[1]) - 9;
        g.fill(x - 2, y - 1, x + tw + 2, y + 9, 0x80000000);
        g.text(font, text, x, y, 0xFF000000 | color, false);
    }

    /** Dünne Linie als gedrehtes Rechteck; außerhalb des Bildes gekürzt. */
    private static void line(GuiGraphicsExtractor g, float[] a, float[] b, int color, int w, int h) {
        float dx = b[0] - a[0];
        float dy = b[1] - a[1];
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 0.5f || length > 4f * (w + h) || Math.max(a[0], b[0]) < 0 || Math.min(a[0], b[0]) > w
                || Math.max(a[1], b[1]) < 0 || Math.min(a[1], b[1]) > h) return;
        g.pose().pushMatrix();
        g.pose().translate(a[0], a[1]);
        g.pose().rotate((float) Math.atan2(dy, dx));
        g.fill(0, 0, Math.max(1, Math.round(length)), 1, color);
        g.pose().popMatrix();
    }

    static String place(Point p) {
        return String.format(Locale.ROOT, "%d %d %d", p.x, p.y, p.z);
    }
}
