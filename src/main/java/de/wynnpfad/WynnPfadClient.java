package de.wynnpfad;

import com.mojang.blaze3d.platform.InputConstants;
import com.wynntils.core.WynntilsMod;
import com.wynntils.screens.maps.AbstractMapScreen;
import com.wynntils.utils.mc.McUtils;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import java.lang.reflect.Field;

public final class WynnPfadClient implements ClientModInitializer {
    private KeyMapping openKey;
    private static KeyMapping mapKey;
    private static KeyMapping compareKey;
    private static KeyMapping pinKey;

    /**
     * Wird die Vergleichs-Taste gerade gehalten? In Inventaren aktualisiert Minecraft die Tastenzustände nicht,
     * deshalb wird die Taste direkt abgefragt.
     */
    public static boolean compareHeld() {
        if (compareKey == null) return false;
        InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(compareKey);
        if (key == null || key.getType() != InputConstants.Type.KEYBOARD || key.getValue() < 0) return false;
        return InputConstants.isKeyDown(key.getValue());
    }

    /** Name der Taste für den Hinweis im Tooltip, z. B. "Left Shift". */
    public static String compareKeyName() {
        return compareKey == null ? "Shift" : compareKey.getTranslatedKeyMessage().getString();
    }
    /** Name der Merk-Taste für Hinweise, z. B. "N". */
    public static String pinKeyName() {
        return pinKey == null ? "N" : pinKey.getTranslatedKeyMessage().getString();
    }
    private boolean ready;
    private String seenCharacter = "";
    private int seenLevel;
    private int ticks;

    @Override
    public void onInitializeClient() {
        Data.load();
        Store.load(FabricLoader.getInstance().getConfigDir());
        Ui.colors(Store.state.colorBlind);
        if (Store.state.imported == null) Store.state.imported = new java.util.ArrayList<>();
        for (Data.Build b : Store.state.imported) Data.addBuild(b);
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.wynnpath.builds",
                InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC));
        // Gedrückt halten: Vergleich mit dem Charakter. Ohne Taste wird er gar nicht erst gerechnet.
        compareKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.wynnpath.compare",
                InputConstants.KEY_LSHIFT, KeyMapping.Category.MISC));
        // Item unter der Maus für den Vergleich merken (bis zu 3 Plätze, siehe Hub „Meine Ausrüstung“)
        pinKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.wynnpath.pin",
                InputConstants.KEY_N, KeyMapping.Category.MISC));
        // Eigene WynnPath-Karte: normal über die Kartentaste von Wynntils (MapKeyMixin), hier eine zusätzliche.
        // Neuer Name statt key.wynnpath.map, damit die alte Belegung J (dort liegt die Gildenkarte) nicht weitergilt.
        mapKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.wynnpath.mapscreen",
                InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC));

        View.register();
        Commands.register();
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (View.scale(screen)) return;
            if (screen instanceof AbstractContainerScreen<?>) {
                // Bank-Übersicht: eigene Flächen fangen Klicks, Mausrad und Tippen ab, das Lagerfenster bleibt normal
                ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !BankView.press(event) && !Station.press(event)
                        && !viewer(s, event));
                ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> !BankView.release(event));
                ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, dx, dy) -> !BankView.wheel(x, y, dy));
                ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> !BankView.key(event));
                ScreenKeyboardEvents.allowCharType(screen).register((s, event) -> !BankView.type(event));
                Panel panel = screen instanceof InventoryScreen ? new Panel() : null;
                ScreenEvents.afterForeground(screen).register((s, g) -> {
                    if (panel != null) {
                        int[] corner = corner(s);
                        panel.draw(g, client.font, s.width, corner[0], corner[1], g.mouseX(), g.mouseY());
                    }
                    int[] at = corner(s);
                    Chars.draw(g, client.font, s, at[0], at[1], g.mouseX(), g.mouseY());
                    WornStrip.draw(g, client.font, at[0], at[1], g.mouseX(), g.mouseY());
                    Station.draw(g, client.font, s, at[0], at[1], g.mouseX(), g.mouseY());
                    Stable.drawFeeder(g, client.font, s, at[0], at[1]);
                    Reveal.draw(g, client.font, s.width, at[0], at[1]);
                    BankView.draw(g, client.font, s, at[0], at[1]);
                    BankView.drawMarket(g, client.font, at[0], at[1]);
                    if (Game.playing()) InfoCard.draw(g, client.font, s.width, s.height, g.mouseX());
                    Shot.draw(g, client.font, s.width, s.height);
                });
                ScreenKeyboardEvents.afterKeyPress(screen).register((s, event) -> {
                    if (pinKey.matches(event)) pinHovered();
                    else if (event.isCopy()) Shot.take();
                });
                if (panel != null) {
                    ScreenMouseEvents.allowMouseClick(screen).register((s, event) ->
                            !(event.isLeftMouse() && panel.press(event.x(), event.y())));
                }
            } else if (screen instanceof ChatScreen) {
                ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !ChatNames.press(event));
            } else if (screen instanceof AbstractMapScreen map) {
                MapOverlay overlay = new MapOverlay();
                ScreenEvents.afterExtract(screen).register((s, g) ->
                        overlay.draw(g, client.font, map, g.mouseX(), g.mouseY()));
                ScreenMouseEvents.allowMouseClick(screen).register((s, event) ->
                        !(event.isLeftMouse() && overlay.press(event.x(), event.y())));
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
        Chat.register();
        registerHud();
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("wynnpath", "bombs"),
                g -> Bombs.hud(g, net.minecraft.client.Minecraft.getInstance().font, net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth(),
                        net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight()));
    }

    private static void registerHud() {
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("wynnpath", "lines"), g -> {
                    var mc = net.minecraft.client.Minecraft.getInstance();
                    Hud.draw(g, mc.font, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                });
    }

    /** Merkt das Item unter der Maus für den Vergleich oder nimmt es wieder heraus. */
    private static void pinHovered() {
        var stack = InfoCard.hovered();
        if (stack == null) return;
        var info = Items.of(stack);
        if (info.isEmpty()) return;
        String name = info.get().name();
        if (!Data.items.containsKey(name)) {
            Game.say(Lang.t("§7Only normal gear can be pinned.", "§7Merken geht nur bei normaler Ausrüstung."));
            return;
        }
        boolean added = Pins.toggle(name);
        Game.say(added
                ? Lang.t("§6📌 Pinned §f", "§6📌 Gemerkt: §f") + name + " §7(" + Pins.names().size() + "/" + Pins.MAX
                        + Lang.t(", compare in the hub under My Gear)", ", Vergleich im Hub unter Meine Ausrüstung)")
                : Lang.t("§7Unpinned §f", "§7Entfernt: §f") + name);
    }

    private static Field viewed;

    /** Werte-Knopf im Spielerfenster von Wynntils (oben links am Rand): öffnet die WynnPath-Akte statt der Webseite. */
    private static boolean viewer(Screen screen, net.minecraft.client.input.MouseButtonEvent event) {
        if (!Store.state.viewerRecord || !event.isLeftMouse()
                || !(screen instanceof com.wynntils.screens.playerviewer.PlayerViewerScreen)) return false;
        int[] at = corner(screen);
        int x = at[0] - 21;
        int y = at[1] + com.wynntils.utils.render.Texture.PLAYER_VIEWER_BACKGROUND.height() / 5 - 2;
        if (event.x() < x || event.x() >= x + 20 || event.y() < y || event.y() >= y + 18) return false;
        try {
            if (viewed == null) {
                viewed = com.wynntils.screens.playerviewer.PlayerViewerScreen.class.getDeclaredField("player");
                viewed.setAccessible(true);
            }
            if (!(viewed.get(screen) instanceof net.minecraft.world.entity.player.Player player)) return false;
            HubScreen.openRecord(player.getName().getString().replaceAll("§.", ""));
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** Wo das Inventarfenster wirklich liegt (das Rezeptbuch kann es verschieben). */
    private static Field leftPos;
    private static Field topPos;

    private static int[] corner(Screen screen) {
        try {
            // Einmal suchen, dann merken: das lief vorher bei jedem Bild
            if (leftPos == null || topPos == null) {
                Field left = AbstractContainerScreen.class.getDeclaredField("leftPos");
                Field top = AbstractContainerScreen.class.getDeclaredField("topPos");
                left.setAccessible(true);
                top.setAccessible(true);
                leftPos = left;
                topPos = top;
            }
            return new int[]{leftPos.getInt(screen), topPos.getInt(screen)};
        } catch (ReflectiveOperationException e) {
            return new int[]{(screen.width - 176) / 2, (screen.height - 166) / 2};
        }
    }

    private void tick() {
        // Wynntils ist erst nach dem Start vollständig da
        if (!ready) {
            if (McUtils.mc().level == null) return;
            WynntilsMod.registerEventListener(new Tooltips());
            WynntilsMod.registerEventListener(new Raids());
            WynntilsMod.registerEventListener(new Jobs.Listener());
            WynntilsMod.registerEventListener(new Chat());
            WynntilsMod.registerEventListener(new Marks());
            WynntilsMod.registerEventListener(new ChatEdit());
            War.register();
            RaidText.register();
            Raids.adopt();
            Spots.register();
            ready = true;
        }
        while (openKey.consumeClick()) McUtils.setScreen(News.hub());
        while (mapKey.consumeClick()) {
            if (McUtils.screen() == null) McUtils.setScreen(new MapScreen(null));
        }
        if (++ticks % 5 == 0) {
            Prices.readMarketScreen();
            Trades.check();
        }
        Combat.tick();
        View.tick();
        Commands.tick();
        if (ticks % 2 == 0) {
            Storage.read();
            Loot.read();
        }
        if (ticks % 10 == 0) {
            Warn.tick();
            Stable.read();
        }
        if (ticks % 20 == 0) {
            Theme.refresh();
            Compare.remember();
            Mount.tick();
            Combat.hint();
            Anni.tick();
            Anni.ring();
        }
        if (ticks % 100 != 0) return;
        Store.save();
        BankBook.save();
        Wear.tick();
        if (!Game.playing()) return;
        String character = Game.characterId();
        int level = Game.level();
        String label = Data.classes.containsKey(Game.cls()) ? Data.classes.get(Game.cls()).name() + " " + level : null;
        Store.Character own = Store.state.characters.computeIfAbsent(character, c -> new Store.Character());
        if (label != null && !label.equals(own.label)) {
            own.label = label;
            Store.changed();
        }
        if (!character.equals(seenCharacter)) {
            seenCharacter = character;
            seenLevel = level;
        } else if (level > seenLevel) {
            seenLevel = level;
            Data.Build build = Game.followed();
            if (Store.state.auto && build != null) {
                Actions.prepare(build);
            }
        }
    }

    /** Ist das die Kartentaste? (zum Schließen der Karte mit derselben Taste) */
    static boolean isMapKey(net.minecraft.client.input.KeyEvent event) {
        if (mapKey != null && mapKey.matches(event)) return true;
        if (!Store.state.ownMap) return false;
        var feature = com.wynntils.core.components.Managers.Feature.getFeatureInstance(
                com.wynntils.features.map.MainMapFeature.class);
        return feature != null && feature.openMapKeybind.getKeyMapping().matches(event);
    }

    /** Ist das die Taste der Gildenkarte? */
    static boolean isGuildKey(net.minecraft.client.input.KeyEvent event) {
        if (!Store.state.ownMap) return false;
        var feature = com.wynntils.core.components.Managers.Feature.getFeatureInstance(
                com.wynntils.features.map.GuildMapFeature.class);
        return feature != null && feature.openGuildMapKeybind.getKeyMapping().matches(event);
    }
}
