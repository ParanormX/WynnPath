package de.wynnpfad;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.wynntils.utils.mc.McUtils;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Befehl /wynnpath: öffnet die eigenen Fenster. Läuft nur im Client, nichts geht an den Server. Copyright (c) 2026 WynnPath. */
public final class Commands {
    private static final Map<String, Supplier<Screen>> SCREENS = new LinkedHashMap<>();
    /** Fenster erst im nächsten Tick öffnen, sonst schließt es das zugehende Chatfenster wieder. */
    private static Runnable next;

    private Commands() {}

    static void register() {
        SCREENS.put("map", () -> new MapScreen(null));
        SCREENS.put("hud", () -> new HudScreen(null));
        SCREENS.put("bank", () -> new VaultScreen(null));
        SCREENS.put("editor", () -> new EditorScreen(null));
        SCREENS.put("craft", () -> new CraftScreen(null, CraftScreen.RESULT));
        SCREENS.put("mounts", () -> new MountScreen(null, MountScreen.VALUES));
        SCREENS.put("collection", () -> new CollectScreen(null));
        SCREENS.put("achievements", () -> new FeatScreen(null));
        SCREENS.put("puzzle", () -> new PuzzleScreen(null));
        SCREENS.put("news", () -> News.screen(null));
        SCREENS.put("waypoints", () -> new MarkScreen(null));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> {
            var root = ClientCommandManager.literal("wynnpath").executes(c -> open(News::hub));
            SCREENS.forEach((name, screen) -> root.then(ClientCommandManager.literal(name).executes(c -> open(screen))));
            root.then(ClientCommandManager.literal("player").then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(c -> {
                String name = StringArgumentType.getString(c, "name");
                next = () -> HubScreen.openRecord(name);
                return 1;
            })));
            root.then(ClientCommandManager.literal("guild").then(ClientCommandManager.argument("name", StringArgumentType.greedyString()).executes(c -> {
                String name = StringArgumentType.getString(c, "name");
                next = () -> HubScreen.openGuild(name);
                return 1;
            })));
            root.then(ClientCommandManager.literal("item").executes(c -> {
                next = Commands::raw;
                return 1;
            }));
            root.then(ClientCommandManager.literal("help").executes(c -> {
                Game.say("/wynnpath [" + String.join(" | ", SCREENS.keySet()) + " | player <name> | guild <name> | item]");
                return 1;
            }));
            dispatcher.register(root);
        });
    }

    private static int open(Supplier<Screen> screen) {
        next = () -> McUtils.setScreen(screen.get());
        return 1;
    }

    static void tick() {
        if (next == null) return;
        Runnable run = next;
        next = null;
        run.run();
    }

    /** Alle Daten des Items in der Hand, wie der Server sie schickt. */
    private static void raw() {
        if (McUtils.player() == null) return;
        ItemStack stack = McUtils.player().getMainHandItem();
        if (stack.isEmpty()) {
            Game.say(Lang.t("Hold the item in your hand first.", "Nimm das Item zuerst in die Hand."));
            return;
        }
        Tag tag = ItemStack.CODEC.encodeStart(McUtils.mc().level.registryAccess().createSerializationContext(NbtOps.INSTANCE), stack)
                .result().orElse(null);
        String text = tag == null ? "" : tag.toString();
        McUtils.setScreen(new TextScreen(null, Lang.t("Item data", "Item-Daten"), lines(text), text));
    }

    /** Lange Daten an Kommas umbrechen, damit das Lesefenster sie zeigen kann. */
    public static List<String> lines(String text) {
        List<String> out = new ArrayList<>();
        int from = 0;
        for (int i = 0; i < text.length() && out.size() < 400; i++) {
            if (i - from > 160 && text.charAt(i) == ',' || i - from > 300) {
                out.add(text.substring(from, i + 1).replace('§', '&'));
                from = i + 1;
            }
        }
        out.add(text.substring(from, Math.min(text.length(), from + 2000)).replace('§', '&'));
        return out;
    }
}
