package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * Kleine Anzeige-Schalter: Anzeigetafel aus, eigener Maßstab in Fenstern, Frontansicht überspringen, eigenes
 * Namensschild, Server-Takt. Copyright (c) 2026 WynnPath.
 */
public final class View {
    private static final Deque<long[]> TIMES = new ArrayDeque<>();
    private static boolean scaling;

    private View() {}

    static void register() {
        // Wynntils liest die Tafel aus den Daten des Servers, nicht vom Bild: Funktionen darauf laufen weiter
        HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, old -> (g, tickCounter) -> {
            if (!Store.state.hideBoard || !Game.playing()) old.render(g, tickCounter);
        });
    }

    static void tick() {
        if (!Store.state.skipFront || McUtils.mc().level == null) return;
        var options = McUtils.mc().options;
        if (options.getCameraType() == CameraType.THIRD_PERSON_FRONT) options.setCameraType(CameraType.FIRST_PERSON);
    }

    /** Eigenes Namensschild? Nur in der Außenansicht und nicht in Menüs mit Spielerfigur. */
    public static boolean ownName(Object entity) {
        return Store.state.ownName && entity != null && entity == McUtils.player() && McUtils.screen() == null
                && !McUtils.mc().options.getCameraType().isFirstPerson();
    }

    // ------------------------------------------------------------- Maßstab

    /** Wahr, wenn das Fenster gerade neu aufgebaut wurde; dann ist die Einrichtung schon gelaufen. */
    static boolean scale(Screen screen) {
        int want = Store.state.screenScale;
        if (scaling || want == 0 || !(screen instanceof AbstractContainerScreen<?>
                || screen.getClass().getName().startsWith("de.wynnpfad."))) return false;
        var mc = McUtils.mc();
        var window = mc.getWindow();
        int use = Math.min(want, window.calculateScale(0, mc.isEnforceUnicode()));
        if (use == window.getGuiScale()) return false;
        scaling = true;
        try {
            window.setGuiScale(use);
            screen.resize(window.getGuiScaledWidth(), window.getGuiScaledHeight());
        } finally {
            scaling = false;
        }
        ScreenEvents.remove(screen).register(s -> window.setGuiScale(
                window.calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode())));
        return true;
    }

    // ------------------------------------------------------------- Server-Takt

    /** Der Server schickt regelmäßig seine Spielzeit; daraus folgt, wie viele Ticks er je Sekunde schafft. */
    public static void time(long gameTime) {
        time(gameTime, System.currentTimeMillis());
    }

    public static synchronized void time(long gameTime, long now) {
        long[] last = TIMES.peekLast();
        // Weltwechsel oder lange Pause: neu anfangen
        if (last != null && (gameTime < last[0] || now - last[1] > 15_000)) TIMES.clear();
        TIMES.addLast(new long[]{gameTime, now});
        while (TIMES.size() > 12) TIMES.removeFirst();
    }

    /** Ticks je Sekunde über die letzten Meldungen, -1 solange zu wenig bekannt ist. */
    public static synchronized double tps() {
        if (TIMES.size() < 3) return -1;
        long[] a = TIMES.peekFirst();
        long[] b = TIMES.peekLast();
        return b[1] - a[1] < 1500 ? -1 : Math.min(20, (b[0] - a[0]) * 1000.0 / (b[1] - a[1]));
    }

    static String tpsLine() {
        double t = tps();
        return t < 0 ? null : (t >= 18 ? "§a" : t >= 14 ? "§e" : "§c") + String.format(Locale.ROOT, "%.1f", t) + " §fTPS";
    }
}
