package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.raid.event.RaidEndedEvent;
import com.wynntils.models.raid.type.HistoricRaidInfo;
import com.wynntils.models.raid.type.RaidInfo;
import com.wynntils.models.raid.type.RaidRoomInfo;
import com.wynntils.utils.mc.McUtils;
import net.neoforged.bus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Raid-Buch: zählt eigene Raids, Zeiten je Raum, Mitspieler und Fehlschläge und zeigt im Raid die laufende Zeit.
 * Grundlage sind die Raid-Meldungen von Wynntils; WynnPath liest nichts Zusätzliches aus der Spielwelt.
 * Copyright (c) 2026 WynnPath.
 */
public final class Raids {
    /** Ein gelaufener Raid. ms = 0, wenn die Dauer unbekannt ist. */
    public static final class Run {
        public String raid;
        public long ms;
        public long at;
        public boolean ok;
        /** Raum → Millisekunden, in Reihenfolge; null bei Läufen vor 0.16.0. */
        public Map<String, Long> rooms;
        /** Mitspieler mit Komma getrennt, ohne den eigenen Namen; null = unbekannt oder allein. */
        public String party;
    }

    /** Zusammenfassung je Raid. */
    public record Sum(String raid, int done, int failed, long best, long average, long last) {}

    /** Ein Raum über alle Läufe. */
    public record Room(String name, int count, long best, long average) {}

    /** Beginn der Sitzung für „Raids pro Stunde“; der Spieler kann sie neu starten. */
    private static long session = System.currentTimeMillis();
    private static final int KEEP = 1000;

    @SubscribeEvent
    public void onDone(RaidEndedEvent.Completed event) {
        end(event.getRaid(), true);
    }

    @SubscribeEvent
    public void onFail(RaidEndedEvent.Failed event) {
        end(event.getRaid(), false);
    }

    private static void end(RaidInfo raid, boolean ok) {
        if (raid == null) return;
        String name = raid.getRaidKind().getRaidName();
        Sum before = summary(0).get(name);
        add(name, raid.getTimeInRaid(), System.currentTimeMillis(), ok, rooms(raid.getChallenges()), party());
        if (!ok) return;
        Sum s = summary(0).get(name);
        boolean record = before != null && before.best() > 0 && s != null && s.best() < before.best();
        Game.say("§e" + name + " §f" + time(raid.getTimeInRaid())
                + (s == null ? "" : " §7(#" + s.done() + ", Ø " + time(s.average()) + ")")
                + (record ? " §a" + Lang.t("New best time!", "Neue Bestzeit!") : ""));
    }

    /** Beendete Räume in ihrer Reihenfolge; ein abgebrochener Raum hat kein Ende und zählt nicht. */
    private static Map<String, Long> rooms(Map<Integer, RaidRoomInfo> challenges) {
        Map<String, Long> out = new LinkedHashMap<>();
        if (challenges == null) return out;
        new TreeMap<>(challenges).values().forEach(r -> {
            if (r == null || r.getRoomName() == null || r.getRoomEndTime() <= 0) return;
            long ms = r.getRoomTotalTime();
            if (ms > 0) out.put(r.getRoomName(), ms);
        });
        return out;
    }

    private static String party() {
        try {
            if (!Models.Party.isInParty()) return null;
            String self = McUtils.player().getName().getString();
            List<String> names = new ArrayList<>(Models.Party.getPartyMembers());
            names.removeIf(n -> n.equalsIgnoreCase(self));
            names.sort(String.CASE_INSENSITIVE_ORDER);
            return names.isEmpty() ? null : String.join(", ", names);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static void add(String name, long ms, long at, boolean ok) {
        add(name, ms, at, ok, null, null);
    }

    public static void add(String name, long ms, long at, boolean ok, Map<String, Long> rooms, String party) {
        List<Run> list = Store.state.raids;
        // Dieselbe Meldung zweimal (z. B. Übernahme aus dem Wynntils-Verlauf): nur einmal zählen, Räume nachtragen
        for (Run r : list) {
            if (!r.raid.equals(name) || Math.abs(r.at - at) >= 30_000) continue;
            if (r.rooms == null && rooms != null && !rooms.isEmpty()) {
                r.rooms = rooms;
                Store.changed();
            }
            return;
        }
        Run run = new Run();
        run.raid = name;
        run.ms = Math.max(0, ms);
        run.at = at;
        run.ok = ok;
        run.rooms = rooms;
        run.party = party;
        list.add(run);
        while (list.size() > KEEP) list.remove(0);
        Store.changed();
    }

    static void remove(Run run) {
        if (Store.state.raids.remove(run)) Store.changed();
    }

    /** Früher gelaufene Raids, die Wynntils noch kennt, einmal übernehmen. */
    static void adopt() {
        try {
            for (HistoricRaidInfo h : Models.Raid.historicRaids.get()) {
                long start = h.challenges().values().stream().mapToLong(RaidRoomInfo::getRoomStartTime)
                        .filter(t -> t > 0).min().orElse(0);
                // Der Verlauf enthält auch gescheiterte Raids: dort fehlt dem letzten Raum das Ende
                boolean ok = h.challenges().values().stream().noneMatch(r -> r.getRoomEndTime() <= 0);
                add(h.name(), start == 0 ? 0 : h.endedTimestamp() - start, h.endedTimestamp(), ok,
                        rooms(h.challenges()), null);
            }
            Store.state.raids.sort((a, b) -> Long.compare(a.at, b.at));
        } catch (RuntimeException e) {
            System.err.println("WynnPath: Raid-Verlauf nicht lesbar: " + e);
        }
    }

    private static long bestFrom(String raid) {
        Long from = Store.state.raidBestFrom.get(raid);
        return from == null ? 0 : from;
    }

    /** Bestzeiten (Raid und Räume) zählen ab jetzt neu; die Läufe selbst bleiben erhalten. */
    public static void resetBest(String raid, long now) {
        Store.state.raidBestFrom.put(raid, now);
        Store.changed();
    }

    /** Je Raid gezählt, nur Läufe ab since (Millisekunden, 0 = alle). */
    public static Map<String, Sum> summary(long since) {
        Map<String, List<Run>> by = new LinkedHashMap<>();
        for (Run r : Store.state.raids) if (r.at >= since) by.computeIfAbsent(r.raid, k -> new ArrayList<>()).add(r);
        Map<String, Sum> out = new LinkedHashMap<>();
        by.forEach((name, runs) -> {
            int done = 0;
            int failed = 0;
            int timed = 0;
            long best = 0;
            long sum = 0;
            long last = 0;
            long from = bestFrom(name);
            for (Run r : runs) {
                if (!r.ok) {
                    failed++;
                    continue;
                }
                done++;
                if (r.ms <= 0) continue;
                timed++;
                sum += r.ms;
                last = r.ms;
                if (r.at >= from && (best == 0 || r.ms < best)) best = r.ms;
            }
            out.put(name, new Sum(name, done, failed, best, timed == 0 ? 0 : sum / timed, last));
        });
        return out;
    }

    /** Alle Räume eines Raids mit Bestzeit und Durchschnitt (auch aus gescheiterten Läufen, wenn der Raum fertig war). */
    public static List<Room> rooms(String raid) {
        Map<String, long[]> by = new LinkedHashMap<>();
        long from = bestFrom(raid);
        for (Run r : Store.state.raids) {
            if (!r.raid.equals(raid) || r.rooms == null) continue;
            r.rooms.forEach((name, ms) -> {
                if (ms == null || ms <= 0) return;
                long[] v = by.computeIfAbsent(name, k -> new long[3]);
                v[0]++;
                v[1] += ms;
                if (r.at >= from && (v[2] == 0 || ms < v[2])) v[2] = ms;
            });
        }
        List<Room> out = new ArrayList<>();
        by.forEach((name, v) -> out.add(new Room(name, (int) v[0], v[2], v[1] / v[0])));
        return out;
    }

    /** Läufe, neueste zuerst. query sucht in Raid und Mitspielern; result: 0 alle, 1 geschafft, 2 gescheitert. */
    public static List<Run> list(String query, long since, int result) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Run> out = new ArrayList<>();
        for (int i = Store.state.raids.size() - 1; i >= 0; i--) {
            Run r = Store.state.raids.get(i);
            if (r.at < since || result == 1 && !r.ok || result == 2 && r.ok) continue;
            if (!q.isEmpty() && !r.raid.toLowerCase(Locale.ROOT).contains(q)
                    && (r.party == null || !r.party.toLowerCase(Locale.ROOT).contains(q))) continue;
            out.add(r);
        }
        return out;
    }

    // ------------------------------------------------------------- Sitzung

    static void newSession() {
        session = System.currentTimeMillis();
    }

    /** Geschaffte Raids seit from. */
    public static int doneSince(long from) {
        int n = 0;
        for (Run r : Store.state.raids) if (r.ok && r.at >= from) n++;
        return n;
    }

    /** "4 · 3.1 pro Stunde"; die Rate erst nach drei Minuten, vorher ist sie Zufall. */
    static String sessionText() {
        int done = doneSince(session);
        double hours = (System.currentTimeMillis() - session) / 3_600_000.0;
        return done + (done > 0 && hours > 0.05
                ? " · " + String.format(Locale.ROOT, "%.1f", done / hours) + Lang.t(" per hour", " pro Stunde") : "");
    }

    static int sessionDone() {
        return doneSince(session);
    }

    static String sessionRate() {
        double hours = (System.currentTimeMillis() - session) / 3_600_000.0;
        return hours > 0.05 ? String.format(Locale.ROOT, "%.1f", doneSince(session) / hours) : "0.0";
    }

    static List<String> sessionHud() {
        return doneSince(session) == 0 ? List.of() : List.of("§eRaids §f" + sessionText());
    }

    /** "5:19" bzw. "1:05:19", unbekannt = "–". */
    public static String time(long ms) {
        if (ms <= 0) return "–";
        long s = ms / 1000;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format("%d:%02d", s / 60, s % 60);
    }

    /** Zeilen für das HUD, leer außerhalb eines Raids. */
    static List<String> hud() {
        RaidInfo raid = Models.Raid.getCurrentRaid();
        if (raid == null) return List.of();
        List<String> out = new ArrayList<>();
        String name = raid.getRaidKind().getRaidName();
        Sum sum = summary(0).get(name);
        long best = sum == null ? 0 : sum.best();
        out.add("§e" + raid.getRaidKind().getAbbreviation() + " §f" + time(Models.Raid.currentRaidTime())
                + (best > 0 ? " §7/ " + time(best) : ""));
        String room = Models.Raid.getCurrentRoomName();
        if (room != null && !room.isBlank()) {
            long roomBest = 0;
            for (Room r : rooms(name)) if (r.name().equals(room)) roomBest = r.best();
            out.add("§7" + room + " §f" + time(Models.Raid.currentRoomTime())
                    + (roomBest > 0 ? " §7/ " + time(roomBest) : ""));
        }
        return out;
    }
}
