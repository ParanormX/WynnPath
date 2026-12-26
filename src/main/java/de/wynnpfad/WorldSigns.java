package de.wynnpfad;

import com.mojang.blaze3d.platform.Window;
import com.wynntils.models.activities.type.ActivityType;
import com.wynntils.models.lootrun.type.LootrunTaskType;
import com.wynntils.models.marker.type.MarkerInfo;
import com.wynntils.utils.render.Texture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Ziele in der Welt: freies Symbol, darunter Name und Entfernung. Wo ein Ziel auf dem Bildschirm liegt, hat Wynntils
 * schon berechnet. Copyright (c) 2026 WynnPath.
 */
public final class WorldSigns {
    /** Symbol und Farbe je Art der verfolgten Aktivität. */
    static MapIcons.Icon icon(ActivityType type) {
        return switch (type) {
            case CAVE -> MapIcons.of("cave", "");
            case DUNGEON -> MapIcons.of("dungeon", "");
            case RAID -> MapIcons.of("raid", "");
            case BOSS_ALTAR -> MapIcons.of("altar", "");
            case SECRET_DISCOVERY, WORLD_DISCOVERY, TERRITORIAL_DISCOVERY -> MapIcons.of("discovery", "");
            case WORLD_EVENT -> new MapIcons.Icon("firework_rocket", 0xFF2B8C86);
            case LOOTRUN_CAMP -> new MapIcons.Icon("+chest", 0xFF2E9E4F);
            case MOUNT_ENCLOSURE -> new MapIcons.Icon("saddle", 0xFFCFA56A);
            case TIME_TRIAL -> new MapIcons.Icon("clock_00", 0xFF3E6FC4);
            case RECOMMENDED -> new MapIcons.Icon("compass_00", 0xFF7C8BA1);
            default -> MapIcons.of("quest", "");
        };
    }

    private static Map<Texture, MapIcons.Icon> icons;

    /** Unser Symbol zum Wynntils-Symbol eines Ziels; null = kein bekanntes, dann der Wegstern. */
    static MapIcons.Icon icon(Texture texture) {
        if (icons == null) {
            icons = new HashMap<>();
            for (ActivityType type : ActivityType.values()) icons.putIfAbsent(type.getTexture(), icon(type));
        }
        return icons.get(texture);
    }

    /** Item je Lootrun-Aufgabe; das Schild behält die Farbe des Leuchtfeuers. */
    private static String item(LootrunTaskType task) {
        return switch (task) {
            case LOOT -> "+chest";
            case SLAY -> "iron_sword";
            case TARGET -> "+target";
            case DESTROY -> "iron_pickaxe";
            case DEFEND -> "+shield";
            default -> "nether_star";
        };
    }

    static List<String> taskItems() {
        return Arrays.stream(LootrunTaskType.values()).map(WorldSigns::item).toList();
    }

    private static Map<Texture, String> tasks;

    private static String task(Texture texture) {
        if (tasks == null) {
            tasks = new HashMap<>();
            for (LootrunTaskType task : LootrunTaskType.values()) tasks.putIfAbsent(task.getTexture(), item(task));
        }
        return tasks.get(texture);
    }

    static MapIcons.Icon tracked(ActivityType type) {
        return type == null ? MapIcons.of("quest", "") : icon(type);
    }

    /** Die Werte eines Eintrags; die Klasse ist in Wynntils nicht öffentlich, daher einmal per Reflection aufgelöst. */
    private static Method info;
    private static Method screen;
    private static Method distance;
    private static Method label;
    private static boolean broken;

    private WorldSigns() {}

    public static boolean on() {
        return Store.state.ownHud && !broken;
    }

    public static void draw(GuiGraphicsExtractor g, Object marker, Window window, int maxDistance, float scale,
                            Function<Vec3, Vec2> edge) {
        MarkerInfo m;
        Vec3 at;
        double d;
        String name;
        try {
            if (info == null) {
                info = method(marker, "markerInfo");
                screen = method(marker, "screenCoordinates");
                distance = method(marker, "distance");
                label = method(marker, "additionalText");
            }
            m = (MarkerInfo) info.invoke(marker);
            at = (Vec3) screen.invoke(marker);
            d = (double) distance.invoke(marker);
            name = (String) label.invoke(marker);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // Wynntils hat sich geändert: ab jetzt zeichnet es wieder selbst
            broken = true;
            LoggerFactory.getLogger("wynnpath").warn("WynnPath: Ziel-Schilder abgeschaltet", e);
            return;
        }
        if (maxDistance != 0 && maxDistance < d) return;
        Vec2 side = edge.apply(at);
        float x = side == null ? (float) at.x : side.x;
        float y = side == null ? (float) at.y : side.y;
        g.pose().pushMatrix();
        g.pose().translate(Math.round(x), Math.round(y));
        g.pose().scale(scale, scale);
        if (side != null) {
            pointer(g, (float) Math.atan2(y - window.getGuiScaledHeight() / 2f, x - window.getGuiScaledWidth() / 2f));
        }
        sign(g, Minecraft.getInstance().font, m, side == null ? name : null, far(d));
        g.pose().popMatrix();
    }

    private static Method method(Object marker, String name) throws NoSuchMethodException {
        Method out = marker.getClass().getDeclaredMethod(name);
        out.setAccessible(true);
        return out;
    }

    static String far(double d) {
        return d >= 1000 ? String.format(Locale.ROOT, "%.1f km", d / 1000) : Math.round(d) + " m";
    }

    /** Symbol um den Ursprung, darunter das Schild. */
    private static void sign(GuiGraphicsExtractor g, Font font, MarkerInfo m, String name, String far) {
        int half = MapScreen.BIG / 2;
        MapIcons.Icon icon = icon(m.texture());
        int color = Beams.color(m);
        if (icon == null && task(m.texture()) != null) icon = new MapIcons.Icon(task(m.texture()), color);
        if (icon != null) {
            MapScreen.symbol(g, icon, -half, -half, MapScreen.BIG, 0, false);
        } else {
            Ui.sprite(g, Waypoint.TEXTURE, -Waypoint.SIZE / 2, -Waypoint.SIZE / 2, Waypoint.SIZE, 1f);
        }
        boolean named = name != null && !name.isBlank();
        int w = Math.max(named ? font.width(name) : 0, font.width(far)) + 8;
        int y = half + 3;
        int h = named ? 22 : 12;
        g.fill(-w / 2, y, w - w / 2, y + h, 0xB0100E14);
        g.fill(-w / 2, y + h, w - w / 2, y + h + 1, color);
        if (named) g.text(font, name, -font.width(name) / 2, y + 2, 0xFFFFE27A, true);
        g.text(font, far, -font.width(far) / 2, y + h - 10, 0xFFE8E4F0, true);
    }

    /** Pfeilspitze neben der Kachel, wenn das Ziel außerhalb des Bildes liegt. */
    private static void pointer(GuiGraphicsExtractor g, float angle) {
        g.pose().pushMatrix();
        g.pose().rotate(angle);
        for (int i = 0; i < 6; i++) g.fill(16 + i, i - 7, 18 + i, 7 - i, 0xFF000000);
        for (int i = 0; i < 5; i++) g.fill(16 + i, i - 5, 17 + i, 5 - i, 0xFFFFE27A);
        g.pose().popMatrix();
    }
}
