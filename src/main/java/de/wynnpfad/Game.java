package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.character.type.ClassType;
import com.wynntils.models.items.items.game.GearItem;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;

/** Alles, was wir von Wynntils über den laufenden Charakter erfahren, an einer Stelle. */
public final class Game {
    private static final Map<String, ItemStack> GEAR_ICONS = new HashMap<>();

    private Game() {}

    public static boolean playing() {
        return McUtils.player() != null && Models.WorldState.onWorld() && Models.Character.hasCharacter()
                && Models.Character.getClassType() != ClassType.NONE;
    }

    /** "archer", "warrior", ... oder "" außerhalb von Wynncraft. */
    public static String cls() {
        return playing() ? Models.Character.getClassType().name().toLowerCase(Locale.ROOT) : "";
    }

    public static int level() {
        return playing() ? Models.CombatXp.getCombatLevel().current() : 0;
    }

    public static String characterId() {
        String id = Models.Character.getId();
        return id == null || id.isEmpty() ? "standard" : id;
    }

    /** Die Auswahl des aktuellen Charakters, nur wenn sie zu seiner Klasse passt. */
    public static Data.Build followed() {
        if (!playing()) return null;
        Store.Character c = Store.state.characters.get(characterId());
        if (c == null || c.build == null) return null;
        Data.Build build = Data.build(c.build);
        return build != null && build.cls.equals(cls()) ? build : null;
    }

    public static boolean luxury() {
        Store.Character c = Store.state.characters.get(characterId());
        return c != null && c.luxury;
    }

    /** Name eines Wynncraft-Ausrüstungsteils, leer bei allem anderen. */
    public static Optional<String> gearName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Optional.empty();
        return Models.Item.asWynnItem(stack, GearItem.class).map(GearItem::getName);
    }

    /** Rüstung, Schmuck und Waffe, die gerade getragen werden. */
    public static void unfollow() {
        if (!playing()) return;
        Store.character(characterId()).build = null;
        Store.changed();
        say(Lang.t("You no longer follow a build.", "Du folgst jetzt keinem Build mehr."));
    }

    public static List<ItemStack> wornStacks() {
        List<ItemStack> stacks = new ArrayList<>(Models.Inventory.getEquippedItems());
        ItemStack held = McUtils.player().getMainHandItem();
        // Eine Waffe zählt nur, wenn man sie schon führen darf
        boolean weapon = gearName(held).map(n -> Data.items.get(n))
                .map(i -> Planner.isWeapon(i.slot) && i.level <= level()).orElse(false);
        if (weapon && !stacks.contains(held)) stacks.add(held);
        return stacks;
    }

    public static List<String> wornGear() {
        List<String> names = new ArrayList<>();
        for (ItemStack stack : wornStacks()) {
            gearName(stack).ifPresent(names::add);
        }
        return names;
    }

    private static String referenceFor;
    private static long referenceAt;
    private static Data.Build reference;

    private static List<String> treeFor = List.of();
    private static String treeCls = "";
    private static long treeAt;

    /** Den gelesenen Ability-Baum für {@link Judge} übernehmen: höchstens einmal je Sekunde nachsehen. */
    public static void refreshTree() {
        long now = System.currentTimeMillis();
        if (now - treeAt < 1000 || !playing()) return;
        treeAt = now;
        List<String> unlocked = unlockedAbilities();
        String c = cls();
        if (unlocked.equals(treeFor) && c.equals(treeCls)) return;
        treeFor = List.copyOf(unlocked);
        treeCls = c;
        Judge.tree = Judge.Spell.of(c, treeFor);
    }

    /** Der Build, nach dem bewertet wird: der gefolgte, sonst der zum Stand passendste. */
    public static Data.Build reference() {
        refreshTree();
        Data.Build followed = followed();
        if (followed != null) return followed;
        if (!playing()) return null;
        String key = characterId() + "|" + level() + "|" + luxury();
        if (!key.equals(referenceFor) || System.currentTimeMillis() - referenceAt > 5000) {
            referenceFor = key;
            referenceAt = System.currentTimeMillis();
            var matches = Planner.matches(cls(), ownedGear(), unlockedAbilities(), level(), luxury());
            reference = matches.isEmpty() ? null : matches.get(0).build();
        }
        return reference;
    }

    public static List<String> unlockedAbilities() {
        List<String> list = Models.AbilityTree.getUnlockedAbilities();
        return list == null ? List.of() : list;
    }

    public static void say(String text) {
        McUtils.sendMessageToClient(Component.literal("§6[WynnPath] §f" + Ui.tint(text)));
    }

    /** Alle Ausrüstungsteile, die der Spieler trägt oder im Inventar hat. */
    public static List<String> ownedGear() {
        List<String> names = new ArrayList<>(wornGear());
        var inventory = McUtils.player().getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            gearName(inventory.getItem(i)).filter(Data.items::containsKey).ifPresent(n -> {
                if (!names.contains(n)) names.add(n);
            });
        }
        return names;
    }

    /** Das echte Wynncraft-Aussehen eines Teils, solange Wynntils es kennt. */
    public static ItemStack gearIcon(String name) {
        ItemStack cached = GEAR_ICONS.get(name);
        if (cached != null) return cached;
        try {
            var info = Models.Gear.getGearInfoFromDisplayName(name);
            if (info != null) {
                ItemStack stack = info.metaInfo().material().itemStack();
                GEAR_ICONS.put(name, stack);
                return stack;
            }
        } catch (RuntimeException ignored) {
            // Wynntils hat die Daten noch nicht geladen
        }
        Data.Item item = Data.item(name);
        return item == null ? Ui.icon("paper") : Ui.slotIcon(item.slot);
    }
}
