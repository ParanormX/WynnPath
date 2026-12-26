package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.core.text.StyledText;
import com.wynntils.models.gear.type.GearTier;
import com.wynntils.models.items.items.game.CrafterBagItem;
import com.wynntils.models.raid.raids.RaidKind;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.regex.Pattern;

/** Erkennt Crafter-Taschen aus Raids und ihre Stufe, auch auf gemerkten Bankseiten. Copyright (c) 2026 WynnPath. */
public final class Bags {
    /** „… Crafter Bag [1/3]“, so heißt das Item im Spiel. */
    private static final Pattern NAME = Pattern.compile(".*Crafter Bag \\[\\d+/\\d+].*");

    private Bags() {}

    /** "NOG · Rare" oder null, wenn es keine Tasche ist. */
    static String of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        try {
            CrafterBagItem bag = Models.Item.asWynnItem(stack, CrafterBagItem.class).orElse(null);
            if (bag != null) return label(bag.getRaidKind(), bag.getGearTier());
            // Aus der Datei geladene Items kennt Wynntils nicht: Stufe aus der Namensfarbe, Raid aus der ersten Zeile
            if (!isBag(stack.getHoverName().getString())) return null;
            GearTier tier = GearTier.fromStyledText(StyledText.fromComponent(stack.getHoverName()));
            ItemLore lore = stack.get(DataComponents.LORE);
            RaidKind raid = lore == null || lore.lines().isEmpty() ? null : Models.Raid.getRaidFromColor(
                    StyledText.fromComponent(lore.lines().get(0)).getFirstPart().getPartStyle().getColor());
            return label(raid, tier);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static boolean isBag(String name) {
        return NAME.matcher(name).matches();
    }

    private static String label(RaidKind raid, GearTier tier) {
        return (raid == null ? "Raid ?" : raid.getAbbreviation()) + " · " + (tier == null ? "?" : tier.getName());
    }
}
