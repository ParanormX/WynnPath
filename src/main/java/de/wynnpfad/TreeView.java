package de.wynnpfad;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Der Ability-Baum als Bild im Block-Stil: gezeichnete Knoten und Linien, Anordnung wie im Spiel (offizielle
 * API). Für den Build-Editor und für Bäume anderer Spieler. Copyright (c) 2026 WynnPath.
 */
public final class TreeView {
    private static final int CELL = 18;
    static final int WIDTH = 9 * CELL;
    /** Knotenfarbe je Art: weiß, gelb, lila, blau, rot, Klassenzauber, Ultimate. */
    private static final int[] COLORS = {0xFFD8D4DE, 0xFFE9CD62, 0xFFB26CE0, 0xFF5C9CE8, 0xFFE0605A, 0xFF62D08B, 0xFF57E3E3};

    private TreeView() {}

    static int height(String cls) {
        int max = 1;
        for (int[] p : EditorData.get().trees.get(cls).nodes.values()) max = Math.max(max, p[1]);
        return max * CELL + 4;
    }

    /**
     * Zeichnet den Baum ab x/y (y schon um das Scrollen verschoben); nur was zwischen top und bottom liegt.
     * open = gerade freischaltbar, extra = weitere Tooltip-Zeile je Knoten, click = null zum bloßen Ansehen.
     */
    static void draw(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y, int top, int bottom, String cls,
                     Collection<String> have, Predicate<String> open, java.util.function.Function<String, String> extra,
                     Consumer<String> click) {
        EditorData.ClassTree tree = EditorData.get().trees.get(cls);
        for (EditorData.Line line : tree.lines) {
            int cx = x + (line.x - 1) * CELL + CELL / 2;
            int cy = y + (line.y - 1) * CELL + CELL / 2;
            if (cy < top - CELL || cy > bottom + CELL) continue;
            // Hell, sobald der Weg auf beiden Seiten genommen ist
            boolean lit = line.of.stream().filter(have::contains).count() >= 2;
            int color = lit ? Ui.GOLD : 0xFF4A4452;
            // zwei Pixel über die Zelle hinaus, damit die Linie den Knoten berührt
            int reach = CELL / 2 + 2;
            if ((line.b & 1) != 0) g.fill(cx - 1, cy - reach, cx + 1, cy + 1, color);
            if ((line.b & 4) != 0) g.fill(cx - 1, cy - 1, cx + 1, cy + reach, color);
            if ((line.b & 8) != 0) g.fill(cx - reach, cy - 1, cx + 1, cy + 1, color);
            if ((line.b & 2) != 0) g.fill(cx - 1, cy - 1, cx + reach, cy + 1, color);
        }
        for (var e : tree.nodes.entrySet()) {
            String name = e.getKey();
            int[] p = e.getValue();
            int nx = x + (p[0] - 1) * CELL + 2;
            int ny = y + (p[1] - 1) * CELL + 2;
            int size = CELL - 4;
            if (ny + size < top || ny > bottom) continue;
            boolean on = have.contains(name);
            boolean can = !on && open.test(name);
            node(g, nx, ny, size, COLORS[p[2]], on, can);
            if (frame.hover(nx, ny, size, size)) {
                g.outline(nx - 1, ny - 1, size + 2, size + 2, 0xFFFFFFFF);
                List<String> tip = new ArrayList<>();
                tip.add((on ? "§a✔ " : "§e") + name);
                tip.add("§f" + tree.text.getOrDefault(name, "").replaceAll("\\s*\\n\\s*", " ").strip());
                String more = extra == null ? null : extra.apply(name);
                if (more != null) tip.add(more);
                frame.tooltip(font, tip);
            }
            if (click != null) frame.click(nx, ny, size, size, () -> click.accept(name));
        }
    }

    /** Ein Knoten wie ein kleiner Block: Kante hell oben, dunkel unten; ohne Freischaltung abgedunkelt. */
    private static void node(GuiGraphicsExtractor g, int x, int y, int size, int color, boolean on, boolean can) {
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, on ? Ui.ON_EDGE : can ? 0xFFECEAF1 : 0xFF000000);
        g.fill(x, y, x + size, y + size, color);
        g.fill(x, y, x + size, y + 2, 0x60FFFFFF);
        g.fill(x, y + size - 2, x + size, y + size, 0x70000000);
        if (on) {
            g.fill(x + size / 2 - 2, y + size / 2 - 2, x + size / 2 + 2, y + size / 2 + 2, 0xFFFFFFFF);
        } else {
            g.fill(x, y, x + size, y + size, can ? 0x60100E14 : 0xB0100E14);
        }
    }
}
