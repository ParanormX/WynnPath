package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.marker.type.MarkerInfo;
import com.wynntils.models.marker.type.MarkerProvider;
import com.wynntils.models.marker.type.StaticLocationSupplier;
import com.wynntils.models.territories.TerritoryAttackTimer;
import com.wynntils.models.territories.TerritoryInfo;
import com.wynntils.models.war.type.HistoricWarInfo;
import com.wynntils.models.war.type.WarBattleInfo;
import com.wynntils.services.map.pois.WaypointPoi;
import com.wynntils.utils.colors.CommonColors;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.mc.McUtils;
import com.wynntils.utils.mc.type.Location;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Gildenkrieg: Uhr für angekündigte Angriffe, Turm-Werte im laufenden Krieg, Kriege der letzten Tage und Schätzwerte je
 * Gebiet. Alles aus dem, was der Server dem Spieler zeigt (Anzeigetafel, Turm-Balken, Gebietskarte) oder die offizielle
 * API sagt; nichts wird gesendet oder angeklickt. Copyright (c) 2026 WynnPath.
 */
public final class War implements MarkerProvider<WaypointPoi> {
    static final long WEEK = 7 * 24 * 3_600_000L;
    /** Turm ohne Ausbau und voll ausgebaut (Wiki „Guild War“, siehe wissen/gildenkrieg.md). */
    private static final double[] LOW = {300_000, 0.10};
    private static final double[] HIGH = {2_820_000, 0.90};

    private War() {}

    static void register() {
        Models.Marker.registerMarkerProvider(new War());
    }

    static List<TerritoryAttackTimer> attacks() {
        try {
            return Models.GuildAttackTimer.getUpcomingTimers().sorted(Comparator.comparingInt(TerritoryAttackTimer::asSeconds)).toList();
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    static String clock(int seconds) {
        return String.format(Locale.ROOT, "%d:%02d", Math.max(0, seconds) / 60, Math.max(0, seconds) % 60);
    }

    static List<String> hudAttacks() {
        List<String> out = new ArrayList<>();
        TerritoryInfo here = McUtils.player() == null ? null : Models.Territory.getApiTerritoryInfoForPosition(McUtils.player().position());
        for (TerritoryAttackTimer t : attacks()) {
            if (out.size() == 6) break;
            boolean inside = here != null && t.territoryName().equals(here.getName());
            out.add((t.asSeconds() < 60 ? "§c" : "§e") + clock(t.asSeconds()) + (inside ? " §a" : " §f") + t.territoryName()
                    + t.defense().map(d -> " " + d.getDefenceColor() + d.getAsString()).orElse(""));
        }
        return out;
    }

    static List<String> hudWar() {
        WarBattleInfo war = Models.GuildWarTower.getWarBattleInfo().orElse(null);
        if (war == null) return List.of();
        List<String> out = new ArrayList<>();
        out.add("§6" + war.getTerritory() + " §7" + clock((int) war.getTotalLengthSeconds()));
        out.add(Lang.t("Tower EHP ", "Turm-EHP ") + "§b" + Ui.shortEmeralds(war.getTowerEffectiveHp()));
        out.add(Lang.t("Tower damage/s ", "Turm-Schaden/s ") + "§c" + Ui.shortEmeralds(war.getTowerDps().low()) + "-"
                + Ui.shortEmeralds(war.getTowerDps().high()));
        long dps = war.getDps(10);
        out.add(Lang.t("Team damage/s ", "Team-Schaden/s ") + "§e" + Ui.shortEmeralds(dps));
        out.add(Lang.t("Time left ", "Restzeit ") + (dps <= 0 ? "§7?" : "§a" + clock((int) Math.min(5999, war.getTowerEffectiveHp() / dps))));
        return out;
    }

    // ------------------------------------------------------------- Lichtsäule

    /** Mitte eines Gebiets auf Höhe des Spielers (die API nennt keine Höhe). */
    static Location center(String territory) {
        TerritoryInfo info = Models.Territory.getApiTerritoryInfo(territory);
        if (info == null || info.getCenterLocation() == null) return null;
        int y = McUtils.player() == null ? 70 : McUtils.player().getBlockY();
        return new Location(info.getCenterLocation().getX(), info.getCenterLocation().getY().orElse(y), info.getCenterLocation().getZ());
    }

    @Override
    public boolean isEnabled() {
        return Store.state.warBeam && Game.playing();
    }

    @Override
    public Stream<MarkerInfo> getMarkerInfos() {
        List<TerritoryAttackTimer> all = attacks();
        if (all.isEmpty()) return Stream.empty();
        TerritoryAttackTimer next = all.get(0);
        Location at = center(next.territoryName());
        if (at == null) return Stream.empty();
        return Stream.of(new MarkerInfo(next.territoryName(), new StaticLocationSupplier(at), Waypoint.PLACEHOLDER,
                CustomColor.fromInt(0x5CFF7A).withAlpha(255), CommonColors.WHITE, CommonColors.WHITE, next.territoryName() + " " + clock(next.asSeconds())));
    }

    @Override
    public Stream<WaypointPoi> getPois() {
        return Stream.empty();
    }

    // ------------------------------------------------------------- Verlauf

    static List<HistoricWarInfo> recent() {
        long since = System.currentTimeMillis() - WEEK;
        try {
            return Models.War.historicWars.get().stream().filter(w -> w.endedTimestamp() >= since)
                    .sorted(Comparator.comparingLong(HistoricWarInfo::endedTimestamp).reversed()).toList();
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    /** Turm bis null heruntergebracht? */
    static boolean won(HistoricWarInfo w) {
        return w.endTower() != null && w.endTower().health() <= 0;
    }

    // ------------------------------------------------------------- Schätzwerte

    /** Wirksame Lebenspunkte des Turms {ohne Ausbau, voll ausgebaut}: Leben × Verbindungs-Bonus / (1 − Abwehr). */
    public static long[] tower(int connections, boolean headquarters, int externals) {
        double boost = 1 + 0.3 * connections;
        // Hauptquartier: zusätzlich mindestens +50 %, je Gebiet im Umkreis von drei Verbindungen +25 %
        if (headquarters) boost += 0.5 + 0.25 * externals;
        return new long[]{Math.round(LOW[0] * boost / (1 - LOW[1])), Math.round(HIGH[0] * boost / (1 - HIGH[1]))};
    }

    /** Zeilen für ein Gebiet auf der Gildenkarte. */
    static List<String> estimate(TerritoryInfo info, java.util.function.Function<String, TerritoryInfo> byName) {
        List<String> out = new ArrayList<>();
        out.add("§e" + info.getName() + (info.getGuildPrefix() == null ? "" : " §7[" + info.getGuildPrefix() + "]"));
        int connections = 0;
        List<String> routes = info.getTradingRoutes();
        if (routes != null && info.getGuild() != null) {
            for (String route : routes) {
                TerritoryInfo o = byName.apply(route);
                if (o != null && info.getGuild().equals(o.getGuild())) connections++;
            }
        }
        if (routes != null) out.add("§7" + Lang.t("Own neighbours: ", "Eigene Nachbarn: ") + "§f" + connections + "/" + routes.size()
                + " §7(+" + 30 * connections + "%)");
        long[] ehp = tower(connections, info.isHeadquarters(), 0);
        out.add("§7" + Lang.t("Tower EHP: ", "Turm-EHP: ") + "§b" + Ui.shortEmeralds(ehp[0]) + " §7– §b" + Ui.shortEmeralds(ehp[1])
                + (info.isHeadquarters() ? "+" : ""));
        out.add("§8" + Lang.t("no upgrades – all at 11, estimate", "ohne Ausbau – alles auf 11, geschätzt"));
        if (info.isOnCooldown()) out.add("§c" + Lang.t("Captured in the last 10 minutes: not attackable", "In den letzten 10 Minuten erobert: nicht angreifbar"));
        return out;
    }
}
