package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.containers.containers.RaidRewardChestContainer;
import com.wynntils.models.gear.type.GearTier;
import com.wynntils.models.items.WynnItem;
import com.wynntils.models.items.items.game.AmplifierItem;
import com.wynntils.models.items.items.game.AspectItem;
import com.wynntils.models.items.items.game.EmeraldItem;
import com.wynntils.models.items.items.game.EmeraldPouchItem;
import com.wynntils.models.items.items.game.GameItem;
import com.wynntils.models.items.items.game.GearBoxItem;
import com.wynntils.models.items.items.game.GearItem;
import com.wynntils.models.items.items.game.PowderItem;
import com.wynntils.models.items.items.game.TomeItem;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Zählt mit, was in der selbst geöffneten Belohnungskiste eines Raids lag. Liest nur das offene Fenster, nimmt nichts
 * heraus und würfelt nichts neu. Copyright (c) 2026 WynnPath.
 */
public final class Loot {
    /** Inhalt einer Kiste: "art|seltenheit|name" → Anzahl; Smaragde als Wert in Smaragden. */
    public static final class Haul {
        public String raid = "";
        public long at;
        public Map<String, Integer> items = new TreeMap<>();
    }

    /** Art, Englisch, Deutsch – in der Reihenfolge der Anzeige. */
    static final String[][] KINDS = {
            {"emerald", "Emeralds", "Smaragde"}, {"aspect", "Aspects", "Aspekte"}, {"tome", "Tomes", "Tomes"},
            {"powder", "Powders", "Pulver"}, {"pouch", "Pouches", "Beutel"}, {"amp", "Amplifiers", "Verstärker"},
            {"gear", "Gear", "Ausrüstung"}, {"other", "Other", "Sonstiges"}};

    private static final int KEEP = 1000;
    /** Aspekte liegen in Reihe 2 (Plätze 11–15), alles andere ab Platz 27. */
    private static final int[] ASPECTS = {11, 15};
    private static final int REWARDS = 27;
    private static Map<String, Integer> pending;
    private static Haul open;

    private Loot() {}

    /** Aus dem Client-Tick (alle 2 Ticks). */
    static void read() {
        boolean chest = McUtils.screen() instanceof AbstractContainerScreen<?>
                && Models.Container.getCurrentContainer() instanceof RaidRewardChestContainer;
        if (!chest) {
            if (open != null) {
                keep(Store.state.raidLoot, open);
                Store.changed();
            }
            open = null;
            pending = null;
            return;
        }
        Map<String, Integer> now = new TreeMap<>();
        try {
            var slots = ((AbstractContainerScreen<?>) McUtils.screen()).getMenu().slots;
            int end = slots.size() - 36;
            for (int i = 0; i < end; i++) {
                if (i >= REWARDS || i >= ASPECTS[0] && i <= ASPECTS[1]) add(now, slots.get(i).getItem());
            }
        } catch (RuntimeException e) {
            return;
        }
        // Erst was zweimal hintereinander gleich war, sonst zählt halb Geladenes
        if (!now.equals(pending)) {
            pending = now;
            return;
        }
        if (now.isEmpty()) return;
        if (open == null) {
            open = new Haul();
            open.at = System.currentTimeMillis();
            open.raid = lastRaid(open.at);
            open.items = now;
        } else if (!within(now, open.items)) {
            // Mehr oder anderes als eben: aufgedeckt oder neu gewürfelt. Weniger = herausgenommen, zählt weiter
            open.items = now;
        }
    }

    /** Der zuletzt geschaffte Raid der letzten halben Stunde. */
    private static String lastRaid(long now) {
        List<Raids.Run> runs = Store.state.raids;
        for (int i = runs.size() - 1; i >= 0; i--) {
            Raids.Run r = runs.get(i);
            if (r.ok && now - r.at < 30 * 60_000L) return r.raid;
        }
        return "";
    }

    /** Steckt part vollständig in whole? */
    public static boolean within(Map<String, Integer> part, Map<String, Integer> whole) {
        for (var e : part.entrySet()) if (whole.getOrDefault(e.getKey(), 0) < e.getValue()) return false;
        return true;
    }

    /**
     * Merkt eine Kiste. Dieselbe Kiste noch einmal geöffnet (gleicher Raid, in zehn Minuten): Rest-Inhalt zählt nicht
     * doppelt, ein neu gewürfelter Inhalt ersetzt den alten.
     */
    public static void keep(List<Haul> all, Haul haul) {
        Haul last = all.isEmpty() ? null : all.get(all.size() - 1);
        if (last != null && last.raid.equals(haul.raid) && haul.at - last.at < 10 * 60_000L && !newRun(last.at, haul.at)) {
            if (!within(haul.items, last.items)) last.items = haul.items;
            return;
        }
        all.add(haul);
        while (all.size() > KEEP) all.remove(0);
    }

    private static boolean newRun(long from, long to) {
        for (Raids.Run r : Store.state.raids) if (r.ok && r.at > from && r.at <= to) return true;
        return false;
    }

    private static void add(Map<String, Integer> out, ItemStack stack) {
        if (stack.isEmpty()) return;
        WynnItem item = Models.Item.getWynnItem(stack).orElse(null);
        if (!(item instanceof GameItem)) return;
        if (item instanceof EmeraldItem emerald) {
            out.merge("emerald||", emerald.getEmeraldValue(), Integer::sum);
            return;
        }
        String key = switch (item) {
            case AspectItem a -> "aspect|" + tier(a.getGearTier()) + "|" + a.getName();
            case TomeItem t -> "tome|" + tier(t.getGearTier()) + "|" + t.getName();
            case PowderItem p -> "powder||" + p.getPowderProfile().element().getName() + " Powder " + roman(p.getTier());
            case EmeraldPouchItem p -> "pouch||Emerald Pouch " + roman(p.getTier());
            case AmplifierItem a -> "amp||Corkian Amplifier " + roman(a.getTier());
            case GearItem gear -> "gear|" + tier(gear.getGearTier()) + "|" + gear.getName();
            case GearBoxItem box -> "gear|" + tier(box.getGearTier()) + "|" + Items.plainName(stack);
            default -> "other||" + Items.plainName(stack);
        };
        out.merge(key, stack.getCount(), Integer::sum);
    }

    private static String tier(GearTier tier) {
        return tier == null ? "" : tier.getName().toLowerCase(Locale.ROOT);
    }

    private static String roman(int n) {
        String[] r = {"I", "II", "III", "IV", "V", "VI"};
        return n >= 1 && n <= r.length ? r[n - 1] : String.valueOf(n);
    }

    /** Alles zusammen: Art → (Seltenheit|Name → Anzahl); raid leer = alle Raids. */
    public static Map<String, Map<String, Integer>> sum(List<Haul> all, String raid, long since) {
        Map<String, Map<String, Integer>> out = new LinkedHashMap<>();
        for (String[] kind : KINDS) out.put(kind[0], new TreeMap<>());
        for (Haul h : all) {
            if (h.at < since || !raid.isEmpty() && !raid.equals(h.raid)) continue;
            h.items.forEach((key, n) -> {
                int cut = key.indexOf('|');
                out.computeIfAbsent(key.substring(0, cut), k -> new TreeMap<>()).merge(key.substring(cut + 1), n, Integer::sum);
            });
        }
        out.values().removeIf(Map::isEmpty);
        return out;
    }

    public static int count(List<Haul> all, String raid, long since) {
        return (int) all.stream().filter(h -> h.at >= since && (raid.isEmpty() || raid.equals(h.raid))).count();
    }

    /** "12 (1 mythisch, 3 fabled)" bzw. Smaragd-Wert. */
    public static String brief(String kind, Map<String, Integer> items) {
        int all = items.values().stream().mapToInt(Integer::intValue).sum();
        if (kind.equals("emerald")) return Ui.emeralds(all);
        Map<String, Integer> tiers = new LinkedHashMap<>();
        for (String t : new String[]{"mythic", "fabled", "legendary"}) {
            int n = items.entrySet().stream().filter(e -> e.getKey().startsWith(t + "|")).mapToInt(Map.Entry::getValue).sum();
            if (n > 0) tiers.put(t, n);
        }
        List<String> parts = new ArrayList<>();
        tiers.forEach((t, n) -> parts.add(n + " " + t));
        return all + (parts.isEmpty() ? "" : " §7(" + String.join(", ", parts) + ")");
    }

    static String name(String kind) {
        for (String[] k : KINDS) if (k[0].equals(kind)) return Lang.t(k[1], k[2]);
        return kind;
    }
}
