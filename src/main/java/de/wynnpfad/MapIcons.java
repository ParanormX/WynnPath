package de.wynnpfad;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Symbol und Farbe je Ort auf der WynnPath-Karte: freie Items ohne Kasten. Die Bilder sind flache Item-Bilder aus dem
 * Minecraft des Nutzers; mit „+“ davor eigene Zeichnungen (tools/make_mapicons.py). Copyright (c) 2026 WynnPath.
 */
final class MapIcons {
    /** Bild und Farbe (für Punkt, Lichtsäule und Kompass-Strich). „+name“ = eigenes Bild, „block/name“ = Block-Bild, sonst Item. */
    record Icon(String image, int color) {}

    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    static String path(String image) {
        return image.startsWith("+") ? "wynnpath:textures/map/" + image.substring(1) + ".png"
                : "minecraft:textures/" + (image.contains("/") ? "" : "item/") + image + ".png";
    }

    /** Gibt es das Bild? Für Tests. */
    static boolean exists(String image) {
        return MapIcons.class.getResource("/assets/" + path(image).replace(':', '/')) != null;
    }

    /** Freies Item mit feiner dunkler Kontur, damit es auf jedem Untergrund lesbar ist; Kantenlänge 16 mal scale. */
    static void draw(GuiGraphics g, String image, float x, float y, float scale) {
        Identifier id = TEXTURES.computeIfAbsent(image, k -> Identifier.parse(path(k)));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        for (int[] d : EDGES) g.blit(RenderPipelines.GUI_TEXTURED, id, d[0], d[1], 0f, 0f, 16, 16, 16, 16, 0xFF000000);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, 16, 16, 16, 16);
        g.pose().popMatrix();
    }

    private static final int[][] EDGES = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    private static final int TRAVEL = 0xFF1E9BD7;
    private static final int CRAFT = 0xFFE07B1F;
    private static final int SHOP = 0xFF2E9E4F;
    private static final int GEAR = 0xFFC9403A;
    private static final int MAGIC = 0xFF8E4FD0;
    private static final int GOLD = 0xFFD9A21B;

    /** Genaue Namen aus den Kartendaten. */
    private static final Map<String, Icon> NAMES = Map.ofEntries(
            Map.entry("Fast Travel", new Icon("ender_pearl", TRAVEL)),
            Map.entry("Seaskipper Fast Travel", new Icon("oak_boat", TRAVEL)),
            Map.entry("Housing Air Balloon", new Icon("+balloon", TRAVEL)),
            Map.entry("Blacksmith", new Icon("+anvil", 0xFF7C8BA1)),
            Map.entry("Item Identifier", new Icon("spyglass", MAGIC)),
            Map.entry("Trade Market", new Icon("+scales", 0xFF7A3FB0)),
            Map.entry("Guild Master", new Icon("bell", GOLD)),
            Map.entry("Key Forge Merchant", new Icon("trial_key", GOLD)),
            Map.entry("Emerald Merchant", new Icon("emerald", 0xFFE9F5EA)),
            Map.entry("Potion Merchant", new Icon("dragon_breath", 0xFFF2A7C6)),
            Map.entry("Scroll Merchant", new Icon("paper", 0xFF3E6FC4)),
            Map.entry("Dungeon Scroll Merchant", new Icon("skull_banner_pattern", 0xFF7A2E8E)),
            Map.entry("Tool Merchant", new Icon("iron_pickaxe", 0xFF8A5A34)),
            Map.entry("Armour Merchant", new Icon("iron_chestplate", GEAR)),
            Map.entry("Weapon Merchant", new Icon("iron_sword", GEAR)),
            Map.entry("Accessory Merchant", new Icon("+ring", GEAR)),
            Map.entry("Item Upgrader", new Icon("netherite_upgrade_smithing_template", MAGIC)),
            Map.entry("Mount Merchant", new Icon("saddle", 0xFFCFA56A)),
            Map.entry("Kibble Merchant", new Icon("wheat", 0xFF6B4A2A)),
            Map.entry("Ingredient Merchant", new Icon("blaze_powder", 0xFF4A3B7A)),
            Map.entry("Dungeon Merchant", new Icon("bone", 0xFF7A2E8E)),
            Map.entry("Transmutation Merchant", new Icon("amethyst_shard", 0xFF2B8C86)),
            Map.entry("Food Merchant", new Icon("bread", SHOP)),
            Map.entry("Potato Merchant", new Icon("potato", SHOP)),
            Map.entry("Cheese Merchant", new Icon("honeycomb", SHOP)),
            Map.entry("Melon? Merchant", new Icon("melon_slice", SHOP)),
            Map.entry("Mushroom Merchant", new Icon("block/red_mushroom", SHOP)),
            Map.entry("Fish Merchant", new Icon("cod", SHOP)),
            Map.entry("Golden Fish Merchant", new Icon("pufferfish", GOLD)),
            Map.entry("Water Merchant", new Icon("water_bucket", SHOP)),
            Map.entry("Bucket Merchant", new Icon("bucket", GEAR)),
            Map.entry("Book Merchant", new Icon("book", SHOP)),
            Map.entry("Feather Merchant", new Icon("feather", SHOP)),
            Map.entry("Fabrics Merchant", new Icon("string", SHOP)),
            Map.entry("Exchange Merchant", new Icon("+swap", SHOP)),
            Map.entry("Zhight Exchange Merchant", new Icon("+swap", SHOP)),
            Map.entry("Treasure Merchant", new Icon("+chest", GOLD)),
            Map.entry("Treasure Prize Merchant", new Icon("gold_ingot", GOLD)),
            Map.entry("Diamond Rewards Merchant", new Icon("diamond", SHOP)),
            Map.entry("Charmcrafter Merchant", new Icon("heart_of_the_sea", MAGIC)),
            Map.entry("Mysterious Merchant", new Icon("echo_shard", MAGIC)),
            Map.entry("Siegfried Fan Item Merchant", new Icon("painting", SHOP)),
            Map.entry("Siegfried Fan Merchant", new Icon("painting", SHOP)),
            Map.entry("Tea Merchant", new Icon("flower_pot", SHOP)),
            Map.entry("Alcohol Merchant", new Icon("honey_bottle", SHOP)),
            Map.entry("Souvenir T-Shirt Merchant", new Icon("leather_chestplate", SHOP)),
            Map.entry("King's Merchant", new Icon("golden_helmet", GOLD)),
            Map.entry("Confectionery Merchant", new Icon("cookie", SHOP)),
            Map.entry("Collector Merchant", new Icon("nautilus_shell", SHOP)),
            Map.entry("Artefact Merchant", new Icon("brush", SHOP)),
            Map.entry("Miner Pass Merchant", new Icon("minecart", SHOP)),
            Map.entry("Weaponsmithing Station", new Icon("iron_axe", CRAFT)),
            Map.entry("Woodworking Station", new Icon("bow", CRAFT)),
            Map.entry("Armouring Station", new Icon("diamond_chestplate", CRAFT)),
            Map.entry("Tailoring Station", new Icon("shears", 0xFFF3D27A)),
            Map.entry("Jeweling Station", new Icon("+necklace", CRAFT)),
            Map.entry("Cooking Station", new Icon("cooked_beef", 0xFFF3D27A)),
            Map.entry("Alchemism Station", new Icon("brewing_stand", CRAFT)),
            Map.entry("Scribing Station", new Icon("feather", CRAFT)),
            Map.entry("Galleon's Graveyard Dungeon", new Icon("trident", 0xFF7A2E8E)),
            Map.entry("Fallen Factory Dungeon", new Icon("repeater", 0xFF7A2E8E)),
            Map.entry("Eldritch Outlook Dungeon", new Icon("ender_eye", 0xFF7A2E8E)),
            Map.entry("Decrepit Sewers Dungeon", new Icon("slime_ball", 0xFF7A2E8E)),
            Map.entry("Infested Pit Dungeon", new Icon("spider_eye", 0xFF7A2E8E)),
            Map.entry("Timelost Sanctum Dungeon", new Icon("clock_00", 0xFF7A2E8E)),
            Map.entry("Underworld Crypt Dungeon", new Icon("soul_lantern", 0xFF7A2E8E)),
            Map.entry("Sand-Swept Tomb Dungeon", new Icon("+pyramid", 0xFF7A2E8E)),
            Map.entry("Ice Barrows Dungeon", new Icon("snowball", 0xFF7A2E8E)),
            Map.entry("Undergrowth Ruins Dungeon", new Icon("glow_berries", 0xFF7A2E8E)),
            Map.entry("Corrupted Dungeons", new Icon("fermented_spider_eye", 0xFFB02A4A)));

    private static final Map<String, Icon> LAYERS = Map.ofEntries(
            Map.entry("own", new Icon("+flag", 0xFF2FB7C4)),
            Map.entry("mark", new Icon("name_tag", 0xFFE8B830)),
            Map.entry("altar", new Icon("+altar", 0xFFB02A4A)),
            Map.entry("grind", new Icon("diamond_sword", 0xFFC9403A)),
            Map.entry("hot", new Icon("rotten_flesh", 0xFF5E8F3A)),
            Map.entry("raid", new Icon("nether_star", 0xFFB02A4A)),
            Map.entry("dungeon", new Icon("+skull", 0xFF7A2E8E)),
            Map.entry("discovery", new Icon("map", 0xFFEFE3B0)),
            Map.entry("travel", new Icon("ender_pearl", TRAVEL)),
            Map.entry("service", new Icon("+anvil", 0xFF7C8BA1)),
            Map.entry("cave", new Icon("+cave", 0xFF5A4636)),
            Map.entry("quest", new Icon("writable_book", 0xFFF2C230)),
            Map.entry("mat", new Icon("stone_pickaxe", 0xFF4C7A8C)),
            Map.entry("craft", new Icon("+hammer", CRAFT)),
            Map.entry("merchant", new Icon("bundle", SHOP)),
            Map.entry("cities", new Icon("+city", 0xFF6E5A2A)),
            Map.entry("names", new Icon("oak_sign", 0xFF7C8BA1)));

    private MapIcons() {}

    static Icon of(String layer, String name) {
        Icon exact = NAMES.get(name);
        if (exact != null) return exact;
        if (layer.equals("mat")) return material(name);
        if (layer.equals("quest") && name.startsWith("Mini-Quest")) return MINI_QUEST;
        return LAYERS.get(layer);
    }

    private static final Icon MINI_QUEST = new Icon("knowledge_book", 0xFFF2C230);
    private static final Map<String, Icon> MATERIALS = new HashMap<>();

    /** Material nach Beruf, zum Beispiel „Birch (Woodcutting)“: Setzling, Erz, Ähre oder Fisch. */
    private static Icon material(String name) {
        return MATERIALS.computeIfAbsent(name, k -> {
            int color = LAYERS.get("mat").color;
            String first = k.split(" ")[0].toLowerCase(java.util.Locale.ROOT);
            if (k.contains("Woodcutting")) {
                return new Icon("block/" + switch (first) {
                    case "birch", "acacia", "jungle", "spruce" -> first;
                    case "dark" -> "dark_oak";
                    default -> "oak";
                } + "_sapling", color);
            }
            if (k.contains("Mining")) {
                return new Icon(switch (first) {
                    case "copper", "gold" -> "raw_" + first;
                    case "diamond" -> first;
                    default -> "raw_iron";
                }, color);
            }
            if (k.contains("Farming")) return new Icon("wheat", color);
            if (k.contains("Fishing")) return new Icon(first.equals("salmon") ? first : "cod", color);
            return LAYERS.get("mat");
        });
    }

    /** Farbe des kleinen Punkts; Höhlen heller als ihr Symbol, sonst gehen sie im Gelände unter. */
    static int dot(String layer) {
        return layer.equals("cave") ? 0xFFC9A27A : LAYERS.get(layer).color;
    }

    /** Alle benutzten Bilder, für den Test gegen die Spieldateien. */
    static java.util.Set<String> images() {
        java.util.Set<String> out = new java.util.TreeSet<>();
        NAMES.values().forEach(i -> out.add(i.image));
        LAYERS.values().forEach(i -> out.add(i.image));
        out.add(MINI_QUEST.image);
        for (Data.Spot s : Spots.of("mat")) out.add(of("mat", s.name).image);
        return out;
    }
}
