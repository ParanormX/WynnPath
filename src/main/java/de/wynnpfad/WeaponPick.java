package de.wynnpfad;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Welche eigene Waffe der Maßstab ist und ob die angesehene selbst die stärkste eigene ist. */
public final class WeaponPick {
    /** key = der Gegenstand selbst (Vergleich per ==), stats = seine gewürfelten Werte. */
    public record Bow(Object key, String name, Object stats, double damage) {}

    /** reference = wogegen verglichen wird (null: nichts Eigenes bekannt), strongest = Haken. */
    public record Pick(Bow reference, boolean strongest) {}

    private WeaponPick() {}

    private static boolean same(Bow a, Bow b) {
        return a.name().equals(b.name()) && a.stats().equals(b.stats());
    }

    /**
     * candidate: die angesehene Waffe, null bei Rüstung und Schmuck. carried: Hand und Schnellleiste.
     * seen: schon einmal getragene Waffen. buildWeapon: die Waffe des Builds, sie zählt auch aus der Bank.
     */
    public static Pick pick(Bow candidate, List<Bow> carried, Map<String, Bow> seen, String buildWeapon) {
        List<Bow> own = new ArrayList<>(carried);
        if (buildWeapon != null && carried.stream().noneMatch(b -> b.name().equals(buildWeapon))) {
            Bow away = seen.get(buildWeapon);
            if (away != null) own.add(away);
        }
        boolean owned = false;
        if (candidate != null) {
            boolean inHotbar = carried.stream().anyMatch(b -> b.key() == candidate.key());
            Bow before = seen.get(candidate.name());
            // Reroll oder Schmiede: dieselbe Waffe liegt in einem Fenster und hat neue Werte
            if (!inHotbar && before != null && !same(before, candidate)
                    && carried.stream().noneMatch(b -> b.name().equals(candidate.name()))) {
                return new Pick(before, false);
            }
            owned = inHotbar || own.stream().anyMatch(b -> same(b, candidate))
                    || (before != null && same(before, candidate));
            own.removeIf(b -> b.key() == candidate.key() || same(b, candidate));
        }
        Bow best = null;
        for (Bow bow : own) {
            if (best == null || bow.damage() > best.damage()) best = bow;
        }
        return new Pick(best, owned && (best == null || candidate.damage() >= best.damage()));
    }
}
