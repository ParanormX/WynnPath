package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.mc.extension.ItemStackExtension;
import com.wynntils.models.items.WynnItem;
import com.wynntils.models.items.items.game.AmplifierItem;
import com.wynntils.models.items.items.game.CraftedGearItem;
import com.wynntils.models.items.items.game.CharmItem;
import com.wynntils.models.items.items.game.DungeonKeyItem;
import com.wynntils.models.items.items.game.InsulatorItem;
import com.wynntils.models.items.items.game.RuneItem;
import com.wynntils.models.items.items.game.SimulatorItem;
import com.wynntils.models.items.items.game.TomeItem;
import com.wynntils.models.items.items.game.GearItem;
import com.wynntils.models.items.items.game.IngredientItem;
import com.wynntils.models.items.items.game.WardItem;
import com.wynntils.models.items.items.game.MountItem;
import com.wynntils.models.items.items.game.GatheringToolItem;
import com.wynntils.models.items.items.game.EmeraldPouchItem;
import com.wynntils.models.items.items.game.MaterialItem;
import com.wynntils.models.items.items.game.PowderItem;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** Was für ein Item liegt da, unter welchem Namen wird es gehandelt? */
public final class Items {
    public enum Kind { GEAR, CRAFTED, INGREDIENT, MATERIAL, TOME, OTHER }

    /** tier = Qualitäts- oder Pulverstufe für die Preisabfrage, 0 = ohne. */
    public record Info(String name, int tier, Kind kind) {
        public String key() {
            return tier > 0 ? name + " #" + tier : name;
        }
    }

    private Items() {}

    /**
     * Leer bei Menüknöpfen, Kompass, Content Book, Seitenpfeilen und allem, wo eine Info nichts bringt.
     * Die Namen sind genau die, unter denen die Preisdatenbank die Items führt.
     */
    public static Optional<Info> of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Optional.empty();
        Optional<WynnItem> found = Models.Item.getWynnItem(stack);
        if (found.isEmpty()) return Optional.empty();
        WynnItem item = found.get();
        Info info = switch (item) {
            case GearItem gear -> new Info(gear.getName(), 0, Kind.GEAR);
            case CraftedGearItem crafted -> new Info(crafted.getName(), 0, Kind.CRAFTED);
            case IngredientItem ingredient ->
                    new Info(ingredient.getName(), ingredient.getQualityTier(), Kind.INGREDIENT);
            case MaterialItem material ->
                    new Info(material.getMaterialInfo().name(), material.getQualityTier(), Kind.MATERIAL);
            case PowderItem powder ->
                    new Info(powder.getPowderProfile().element().getName() + " Powder", powder.getTier(), Kind.OTHER);
            case AmplifierItem amplifier ->
                    new Info(firstWords(original(stack), 2), amplifier.getTier(), Kind.OTHER);
            case EmeraldPouchItem pouch -> new Info("Emerald Pouch", pouch.getTier(), Kind.OTHER);
            case TomeItem tome -> new Info(tome.getName(), 0, Kind.TOME);
            case CharmItem ignored -> new Info(original(stack), 0, Kind.OTHER);
            case RuneItem ignored -> new Info(original(stack), 0, Kind.OTHER);
            case DungeonKeyItem ignored -> new Info(original(stack), 0, Kind.OTHER);
            case InsulatorItem ignored -> new Info(original(stack), 0, Kind.OTHER);
            case SimulatorItem ignored -> new Info(original(stack), 0, Kind.OTHER);
            case WardItem ignored -> new Info(original(stack), 0, Kind.OTHER);
            case GatheringToolItem ignored -> new Info(original(stack), 0, Kind.OTHER);
            case MountItem ignored -> new Info(original(stack), 1, Kind.OTHER);
            default -> null;
        };
        return info == null || info.name() == null || info.name().isEmpty() ? Optional.empty() : Optional.of(info);
    }

    /** Name ohne Farben und Symbole (auch für Items, die Wynntils nicht kennt). */
    static String plainName(ItemStack stack) {
        try {
            return original(stack);
        } catch (RuntimeException e) {
            return stack.getHoverName().getString().replaceAll("§.", "").replaceAll("[^\\x20-\\x7E]", "").trim();
        }
    }

    /** Der Name, wie ihn der Server schickt: ohne Farben, Symbole und Zusätze von Mods. */
    private static String original(ItemStack stack) {
        return ((ItemStackExtension) (Object) stack).getOriginalName().getNormalized().getStringWithoutFormatting()
                .replace('\u2019', '\'').replaceAll("[^\\x20-\\x7E]", "").trim();
    }

    private static String firstWords(String name, int words) {
        String[] parts = name.split(" ");
        return String.join(" ", java.util.Arrays.copyOf(parts, Math.min(words, parts.length)));
    }
}
