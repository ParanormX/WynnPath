package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.items.properties.DurableItemProperty;
import com.wynntils.utils.mc.McUtils;
import com.wynntils.utils.type.CappedValue;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Haltbarkeits-Wächter: sieht alle paar Sekunden auf getragene Teile und das Werkzeug/die Waffe in der Hand und
 * meldet einmal im Chat (auf Wunsch mit Ton), wenn eins unter die Schwelle fällt; ist es kaputt, groß im Bild.
 * Nur Anzeige, keine Aktion im Spiel.
 * Copyright (c) 2026 WynnPath.
 */
public final class Wear {
    public record Worn(String name, int percent, int current, int max) {}

    private static final String BROKEN = "|0";
    private static final Set<String> warned = new HashSet<>();
    private static List<Worn> last = List.of();

    private Wear() {}

    /** Aus dem Client-Tick, alle 5 Sekunden. */
    public static void tick() {
        if (!Game.playing()) return;
        List<ItemStack> stacks = new ArrayList<>(Models.Inventory.getEquippedItems());
        stacks.add(McUtils.player().getMainHandItem());
        List<Worn> found = new ArrayList<>();
        Set<String> low = new HashSet<>();
        for (ItemStack stack : stacks) {
            var item = Models.Item.getWynnItem(stack).orElse(null);
            if (!(item instanceof DurableItemProperty durable)) continue;
            CappedValue value = durable.getDurability();
            if (value == null || value.max() <= 0) continue;
            String name = Storage.name(stack);
            if (name == null) continue;
            int percent = value.getPercentageInt();
            found.add(new Worn(name, percent, value.current(), value.max()));
            if (Store.state.durability && percent <= Store.state.durabilityAt) {
                low.add(name);
                boolean broken = value.current() <= 0;
                // „kaputt“ ist eine eigene Meldung: sie kommt auch, wenn vorher schon gewarnt wurde
                if (broken) low.add(name + BROKEN);
                if (broken && warned.add(name + BROKEN) && Store.state.durabilityLoud) {
                    Notice.show(Lang.t("BROKEN", "KAPUTT"), name + Lang.t(" has no durability left.",
                            " hat keine Haltbarkeit mehr."), Ui.RED);
                    Notice.sound(4);
                }
                if (warned.add(name)) {
                    if (Store.state.durabilityLoud && !broken) Notice.sound(4);
                    Game.say(Lang.t("§cLow durability: §f", "§cHaltbarkeit niedrig: §f") + name + " §7(" + value.current()
                            + "/" + value.max() + ", " + percent + "%)");
                }
            }
        }
        warned.retainAll(low);
        last = found;
    }

    /** Zuletzt gesehene Haltbarkeiten (für den Hub). */
    public static List<Worn> seen() {
        return last;
    }
}
