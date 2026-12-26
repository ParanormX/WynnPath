package de.wynnpfad;

/** Weiches Scrollen: die gezeigte Stelle läuft dem Ziel nach. Copyright (c) 2026 WynnPath. */
public final class Glide {
    private static long at;
    private static float share = 1;

    private Glide() {}

    /** Neue gezeigte Stelle; ohne die Option springt sie sofort. */
    static float step(float shown, float target) {
        long now = System.currentTimeMillis();
        if (now != at) {
            share = share(now - at);
            at = now;
        }
        return Store.state.smooth ? move(shown, target, share) : target;
    }

    /** Anteil des Wegs nach so vielen Millisekunden, unabhängig von der Bildrate. */
    public static float share(long ms) {
        return ms > 500 ? 1 : 1 - (float) Math.exp(-ms / 60.0);
    }

    public static float move(float shown, float target, float share) {
        float next = shown + (target - shown) * share;
        return Math.abs(target - next) < 0.6f ? target : next;
    }
}
