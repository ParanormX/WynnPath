package de.wynnpfad;

/**
 * Futter-Erinnerung für das Reittier. Rechnet nur mit der Wiki-Tabelle (Zeit je Futter nach dem Durchschnitts-
 * Limit) und der Uhr; liest nichts aus dem Spiel und tut dort nichts. Gestartet wird sie per Klick, wenn der
 * Spieler den Futtertrog (Feeder) selbst befüllt hat. Quelle und offene Punkte: wissen/reittier-futter.md.
 */
public final class Mount {
    /** Durchschnitts-Limit 10, 11, …, 20+ → Minuten je Futter. 11 fehlt im Wiki: Wert von 12 (geschätzt). */
    private static final int[] MATERIAL = {1, 5, 5, 15, 30, 60, 120, 180, 240, 300, 360};
    private static final int[] KIBBLE = {1, 7, 7, 20, 40, 80, 160, 240, 320, 400, 480};
    public static final int MIN_AVG = 10;
    public static final int MAX_AVG = 20;
    public static final int MAX_QUEUE = 7;

    private Mount() {}

    /** Minuten für ein Futter bei diesem Durchschnitts-Limit. */
    public static int minutes(int avg, boolean kibble) {
        int i = Math.max(0, Math.min(MAX_AVG, avg) - MIN_AVG);
        return (kibble ? KIBBLE : MATERIAL)[i];
    }

    /** Liegt der Wert nur geschätzt vor (nicht in der Wiki-Tabelle)? */
    public static boolean estimated(int avg) {
        return avg == 11;
    }

    public static String duration(long minutes) {
        if (minutes < 60) return minutes + " min";
        long h = minutes / 60;
        long m = minutes % 60;
        return h + " h" + (m > 0 ? " " + m + " min" : "");
    }

    /** Kurz für enge Tabellen: 5m, 2h, 1h20. */
    public static String brief(long minutes) {
        if (minutes < 60) return minutes + "m";
        long m = minutes % 60;
        return minutes / 60 + "h" + (m > 0 ? String.format("%02d", m) : "");
    }

    /** Startet die Erinnerung: jetzt plus Futter im Trog mal Zeit je Futter. */
    public static void start() {
        Store.State s = Store.state;
        long total = (long) minutes(s.mountAvg, s.mountKibble) * Math.max(1, s.mountItems);
        s.mountDone = System.currentTimeMillis() + total * 60_000L;
        Store.changed();
        Game.say(Lang.t("Feeder reminder set: ", "Futter-Erinnerung gestellt: ") + "§e" + duration(total));
    }

    public static void stop() {
        Store.state.mountDone = 0;
        Store.changed();
    }

    /** Restzeit in Minuten (aufgerundet), oder -1 ohne laufende Erinnerung. */
    public static long remaining() {
        long done = Store.state.mountDone;
        if (done <= 0) return -1;
        long left = done - System.currentTimeMillis();
        return left <= 0 ? 0 : (left + 59_999) / 60_000;
    }

    /** Einmal je Sekunde aus dem Client-Tick: meldet einmalig, wenn der Trog leer gerechnet ist. */
    public static void tick() {
        long done = Store.state.mountDone;
        if (done <= 0 || System.currentTimeMillis() < done || !Game.playing()) return;
        Store.state.mountDone = 0;
        Store.changed();
        Game.say(Lang.t("§6Mount: §fyour feeder should be empty now. Refill it at the Enclosure (estimate).",
                "§6Reittier: §fdein Futtertrog sollte jetzt leer sein. Im Gehege nachfüllen (Schätzung)."));
    }
}
