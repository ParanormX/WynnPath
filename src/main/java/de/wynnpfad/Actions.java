package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.core.components.Services;
import com.wynntils.models.abilitytree.type.SavableAbilityTree;
import com.wynntils.models.items.items.game.AbilityShardItem;
import com.wynntils.models.items.items.game.CraftedGearItem;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Skillpunkte und Ability-Baum anwenden. Wir rechnen nur aus, was rein soll, und übergeben das an die
 * Loadout-Funktion von Wynntils. Geklickt wird ausschließlich, nachdem der Spieler selbst ausgelöst hat.
 */
public final class Actions {
    private static final String LOADOUT = "WynnPath";

    private Actions() {}

    /** Skillpunkte für den aktuellen Stand, oder null mit Erklärung im Chat. */
    private static int[] targetSkillPoints(Data.Build build, boolean explain) {
        for (ItemStack stack : Game.wornStacks()) {
            boolean crafted = Models.Item.asWynnItem(stack, CraftedGearItem.class).isPresent();
            boolean unknown = Game.gearName(stack).map(n -> !Data.items.containsKey(n)).orElse(false);
            if (crafted || unknown) {
                if (explain) {
                    Game.say(Lang.t("You wear a crafted or unknown item. I do not know its requirements, so I leave your skill points alone.",
                            "Du trägst ein gecraftetes oder unbekanntes Teil. Dessen Anforderungen kenne ich nicht, deshalb lasse ich deine Skillpunkte in Ruhe."));
                }
                return null;
            }
        }
        int[] points = Planner.skillPoints(build, Game.wornGear(), Game.level());
        if (points == null && explain) {
            Game.say(Lang.t("Your skill points are not enough to wear all of this gear.",
                            "Mit deinen Skillpunkten lässt sich diese Ausrüstung nicht komplett tragen."));
        }
        return points;
    }

    private static boolean saveSkills(Data.Build build, boolean explain) {
        int[] points = targetSkillPoints(build, explain);
        if (points == null) return false;
        Models.SkillPoint.saveSkillPoints(LOADOUT, points);
        return true;
    }

    private static boolean saveAbilities(Data.Build build, boolean explain) {
        List<String> unlocked = Game.unlockedAbilities();
        Planner.Path path = Planner.path(build, unlocked);
        List<String> ready = path.ready(Planner.abilityPoints(Game.level()));
        if (ready.isEmpty()) {
            if (explain) {
                Game.say(Lang.t("No ability to unlock right now: no free ability points for this build.",
                        "Gerade nichts freizuschalten: keine freien Ability-Punkte für diesen Build."));
            }
            return false;
        }
        // Wynntils setzt den Baum zurück, sobald Punkte vergeben sind, und baut ihn aus dieser Liste neu auf:
        // darum steht das schon Freigeschaltete vorn mit drin (wissen/ability-baum.md)
        List<String> target = new ArrayList<>(unlocked);
        target.addAll(ready);
        Services.loadout.saveAbilityTreeLoadout(LOADOUT,
                new SavableAbilityTree(new ArrayList<>(target), Models.Character.getClassType()));
        return true;
    }

    /** Auto-Modus: nur vorbereiten und Bescheid sagen, noch nichts im Spiel anklicken. */
    public static void prepare(Data.Build build) {
        boolean skills = saveSkills(build, false);
        boolean abilities = saveAbilities(build, false);
        if (skills || abilities) {
            Game.say(Lang.t("Level " + Game.level() + ": your new points for §e" + build.name()
                    + "§f are ready. Open your inventory and click §aAuto-skill§f.",
                    "Level " + Game.level() + ": deine neuen Punkte für §e" + build.name()
                    + "§f sind vorbereitet. Öffne dein Inventar und klick auf §aAuto-Skillen§f."));
        }
    }

    /** Preis fürs Zurücksetzen des Baums, wenn der Effekt „Tree Manipulation“ nicht läuft. */
    private static final int SHARDS = 3;
    private static String warnedFor;
    private static long warnedAt;

    /** Kostenlos zurücksetzen geht nur, solange dieser Effekt läuft. */
    private static boolean freeReset() {
        return Models.StatusEffect.searchStatusEffectByName("Tree Manipulation") != null;
    }

    private static int shards() {
        var inventory = McUtils.player().getInventory();
        int count = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getItem(i);
            if (Models.Item.asWynnItem(stack, AbilityShardItem.class).isPresent()) count += stack.getCount();
        }
        return count;
    }

    /**
     * Bevor der Baum angefasst wird: Fähigkeiten außerhalb des Builds nennen und sagen, dass das Neusetzen Ability
     * Shards kostet. Weiter geht es erst beim zweiten Klick innerhalb einer Minute, ohne genug Shards gar nicht.
     */
    private static boolean confirmed(Data.Build build) {
        List<String> unlocked = Game.unlockedAbilities();
        Planner.Path path = Planner.path(build, unlocked);
        List<String> ready = path.ready(Planner.abilityPoints(Game.level()));
        // Ohne neue Punkte fasst saveAbilities den Baum nicht an
        if (ready.isEmpty()) return true;
        boolean free = freeReset();
        int have = free ? 0 : shards();
        if (!free && !unlocked.isEmpty() && have < SHARDS) {
            Game.say(Lang.t("Setting your tree automatically costs 3 Ability Shards, you carry " + have
                            + ". Free by hand: open the tree and click §a" + names(ready) + "§f.",
                    "Den Baum automatisch zu setzen kostet 3 Ability Shards, du hast " + have
                            + " dabei. Kostenlos von Hand: Baum öffnen und §a" + names(ready) + "§f anklicken."));
            return false;
        }
        List<String> extra = path.extra();
        boolean pays = !free && have >= SHARDS;
        if (extra.isEmpty() && !pays) return true;
        String key = Game.characterId() + "|" + build.id + "|" + pays;
        if (key.equals(warnedFor) && System.currentTimeMillis() - warnedAt < 60_000) {
            warnedFor = null;
            return true;
        }
        warnedFor = key;
        warnedAt = System.currentTimeMillis();
        if (!extra.isEmpty()) {
            Game.say(Lang.t("Unlocked, but not part of this build: " + names(extra) + ". They stay unlocked.",
                    "Freigeschaltet, aber nicht Teil des Builds: " + names(extra) + ". Das bleibt so."));
        }
        if (pays) {
            Game.say(Lang.t("If points are already spent, the tree is reset and rebuilt. That uses §e3 Ability Shards§f. Free by hand: §a"
                            + names(ready) + "§f.",
                    "Sind schon Punkte vergeben, wird der Baum zurückgesetzt und neu aufgebaut. Das kostet §e3 Ability Shards§f. Kostenlos von Hand: §a"
                            + names(ready) + "§f."));
        }
        Game.say(Lang.t("Click again within a minute to go on.", "Klick innerhalb einer Minute nochmal, um weiterzumachen."));
        return false;
    }

    private static String names(List<String> list) {
        return String.join(", ", list.stream().limit(5).toList()) + (list.size() > 5 ? " ..." : "");
    }

    /** Meldungen von Wynntils verständlich weitergeben. */
    static void tell(String message) {
        if (message.contains("insufficient ability shards")) {
            Game.say(Lang.t("The tree was not changed: you need 3 Ability Shards in your inventory.",
                    "Der Baum ist unverändert: Du brauchst 3 Ability Shards im Inventar."));
        } else if (message.contains("quest requirement")) {
            Game.say(Lang.t("The tree was not changed: a quest for the Ability Shards is still missing.",
                    "Der Baum ist unverändert: Für die Ability Shards fehlt dir noch eine Quest."));
        } else if (message.contains("applied successfully")) {
            Game.say(Lang.t("Ability tree is set.", "Der Ability-Baum ist gesetzt."));
        } else {
            Game.say(message);
        }
    }

    /** Skillpunkte, danach den Ability-Baum. */
    public static void apply(boolean withSkills, boolean withAbilities) {
        Data.Build build = Game.followed();
        if (build == null) {
            Game.say(Lang.t("Pick a build first.", "Wähle zuerst einen Build aus."));
            return;
        }
        if (withAbilities && !confirmed(build)) withAbilities = false;
        if (!withSkills && !withAbilities) {
            McUtils.setScreen(null);
            return;
        }
        boolean unlock = withAbilities;
        McUtils.setScreen(null);
        Runnable abilities = () -> {
            if (unlock && saveAbilities(build, true)) {
                Models.AbilityTree.loadAbilityTree(LOADOUT, Actions::tell, Actions::tell, Actions::tell);
            }
        };
        if (withSkills && saveSkills(build, true)) {
            Models.SkillPoint.loadLoadout(LOADOUT, Game::say, abilities);
        } else {
            abilities.run();
        }
    }
}
