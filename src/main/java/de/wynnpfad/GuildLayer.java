package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.territories.TerritoryInfo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * Gilden-Ansicht der WynnPath-Karte: Gebiete in der Farbe ihrer Gilde, Handelswege, Hauptquartiere und angesagte
 * Angriffe. Die Daten hat Wynntils bereits (offizielle API). Copyright (c) 2026 WynnPath.
 */
final class GuildLayer {
    /** Ein Gebiet mit fertig berechneter Farbe. */
    private record Area(TerritoryInfo info, int x1, int z1, int x2, int z2, int color, String prefix) {}

    private Map<String, Area> areas = Map.of();
    private Map<String, Integer> attacks = Map.of();
    private long readAt;

    private void read() {
        long now = System.currentTimeMillis();
        if (now - readAt < 1000) return;
        readAt = now;
        Map<String, Area> all = new HashMap<>();
        for (var poi : Models.Territory.getTerritoryPois()) {
            TerritoryInfo i = poi.getTerritoryInfo();
            if (i == null) continue;
            boolean free = i.getGuild() == null || i.getGuild().isEmpty();
            int color = free ? 0x9A93A6 : Models.Guild.getColor(i.getGuild()).asInt() & 0xFFFFFF;
            all.put(i.getName(), new Area(i, Math.min(i.getStartX(), i.getEndX()), Math.min(i.getStartZ(), i.getEndZ()),
                    Math.max(i.getStartX(), i.getEndX()), Math.max(i.getStartZ(), i.getEndZ()), color,
                    i.getGuildPrefix() == null ? "" : i.getGuildPrefix()));
        }
        areas = all;
        Map<String, Integer> soon = new HashMap<>();
        for (var a : War.attacks()) soon.put(a.territoryName(), a.asSeconds());
        attacks = soon;
    }

    void draw(GuiGraphicsExtractor g, Font font, Ui.Frame frame, IntUnaryOperator px, IntUnaryOperator pz, float zoom,
              int l, int t, int r, int b) {
        read();
        if (areas.isEmpty()) {
            String msg = Lang.t("Guild data is still loading…", "Gilden-Daten laden noch …");
            Ui.text(g, font, msg, (l + r - font.width(msg)) / 2, t + 12, Ui.TEXT);
            return;
        }
        Area over = null;
        for (Area a : areas.values()) {
            int x1 = px.applyAsInt(a.x1);
            int y1 = pz.applyAsInt(a.z1);
            int x2 = px.applyAsInt(a.x2);
            int y2 = pz.applyAsInt(a.z2);
            if (x2 < l || x1 > r || y2 < t || y1 > b) continue;
            boolean hover = frame.mouseX >= l && frame.mouseX < r && frame.hover(x1, y1, x2 - x1, y2 - y1);
            if (hover) over = a;
            g.fill(x1, y1, x2, y2, (hover ? 0x90 : 0x58) << 24 | a.color);
            g.outline(x1, y1, x2 - x1, y2 - y1, 0xFF000000 | a.color);
        }
        // Handelswege über den Flächen: alle dünn, die des Gebiets unter der Maus hell
        for (Area a : areas.values()) {
            List<String> routes = a.info.getTradingRoutes();
            if (routes == null) continue;
            for (String name : routes) {
                Area to = areas.get(name);
                boolean mine = a == over || to == over && to != null;
                // Jeder Weg steht bei beiden Gebieten: nur einmal zeichnen
                if (to == null || name.compareTo(a.info.getName()) < 0 && to.info.getTradingRoutes() != null
                        && to.info.getTradingRoutes().contains(a.info.getName())) continue;
                line(g, px.applyAsInt((a.x1 + a.x2) / 2), pz.applyAsInt((a.z1 + a.z2) / 2), px.applyAsInt((to.x1 + to.x2) / 2),
                        pz.applyAsInt((to.z1 + to.z2) / 2), mine ? 0xFFFFE27A : 0x70FFFFFF, l, t, r, b);
            }
        }
        for (Area a : areas.values()) {
            int x1 = px.applyAsInt(a.x1);
            int y1 = pz.applyAsInt(a.z1);
            int x2 = px.applyAsInt(a.x2);
            int y2 = pz.applyAsInt(a.z2);
            if (x2 < l || x1 > r || y2 < t || y1 > b) continue;
            Integer attack = attacks.get(a.info.getName());
            if (attack != null && System.currentTimeMillis() / 400 % 2 == 0) {
                g.outline(x1 - 1, y1 - 1, x2 - x1 + 2, y2 - y1 + 2, 0xFFFF4040);
                g.outline(x1, y1, x2 - x1, y2 - y1, 0xFFFF4040);
            }
            List<String> lines = new ArrayList<>();
            lines.add((a.info.isHeadquarters() ? "§6★ §f" : "") + a.prefix);
            if (attack != null) lines.add("§c" + War.clock(attack));
            if (font.width(a.info.getName()) + 4 < x2 - x1 && y2 - y1 > 34) lines.add("§7" + a.info.getName());
            int y = (y1 + y2) / 2 - lines.size() * 5;
            for (String line : lines) {
                int w = font.width(line);
                if (w <= x2 - x1 + 8 || attack != null || a.info.isHeadquarters()) g.text(font, line, (x1 + x2 - w) / 2, y, 0xFFFFFFFF, true);
                y += 10;
            }
        }
        if (over != null) frame.tooltip(font, tip(over));
    }

    private List<String> tip(Area a) {
        TerritoryInfo i = a.info;
        List<String> out = new ArrayList<>();
        if (Store.state.warEstimate) {
            out.addAll(War.estimate(i, name -> areas.containsKey(name) ? areas.get(name).info : null));
        } else {
            out.add("§e" + i.getName() + (a.prefix.isEmpty() ? "" : " §7[" + a.prefix + "]"));
        }
        out.add(1, "§f" + (i.getGuild() == null || i.getGuild().isEmpty() ? Lang.t("No guild", "Keine Gilde") : i.getGuild())
                + (i.getAcquired() == null ? "" : " §7· " + Lang.t("held for ", "gehalten seit ") + i.getReadableRelativeTimeAcquired()));
        if (i.getDefences() != null && i.getTreasury() != null) {
            out.add("§7" + Lang.t("Defence: ", "Verteidigung: ") + i.getDefences().getDefenceColor() + i.getDefences().getAsString()
                    + " §7" + Lang.t("Treasury: ", "Schatzkammer: ") + i.getTreasury().getTreasuryColor() + i.getTreasury().getAsString());
        }
        i.getGenerators().forEach((what, n) -> out.add("§7+" + n + " " + what.getName() + Lang.t(" per hour", " pro Stunde")));
        Integer attack = attacks.get(i.getName());
        if (attack != null) out.add("§c" + Lang.t("Attack in ", "Angriff in ") + War.clock(attack));
        return out;
    }

    /** Gerade Linie, ein Punkt dick. */
    private static void line(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int color, int l, int t, int r, int b) {
        if (Math.max(x1, x2) < l || Math.min(x1, x2) > r || Math.max(y1, y2) < t || Math.min(y1, y2) > b) return;
        g.pose().pushMatrix();
        g.pose().translate(x1, y1);
        g.pose().rotate((float) Math.atan2(y2 - y1, x2 - x1));
        g.fill(0, 0, (int) Math.round(Math.hypot(x2 - x1, y2 - y1)), 1, color);
        g.pose().popMatrix();
    }
}
