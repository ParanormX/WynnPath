package de.wynnpfad;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Was beim Crafting herauskommen kann. Jede Item-Art braucht zwei Materialsorten; die Zuordnung steht so in den
 * offiziellen Materialbeschreibungen.
 */
public final class Crafting {
    private record Type(String en, String de, String profession, String professionDe, String first, String second) {}

    private static final Map<String, Type> TYPES = new LinkedHashMap<>();

    static {
        add("spear", "Spear", "Speer", "Weaponsmithing", "Waffenschmieden", "Ingot", "Plank");
        add("dagger", "Dagger", "Dolch", "Weaponsmithing", "Waffenschmieden", "Ingot", "Plank");
        add("bow", "Bow", "Bogen", "Woodworking", "Holzverarbeitung", "Plank", "String");
        add("wand", "Wand", "Zauberstab", "Woodworking", "Holzverarbeitung", "Plank", "String");
        add("relik", "Relik", "Relik", "Woodworking", "Holzverarbeitung", "Plank", "Oil");
        add("helmet", "Helmet", "Helm", "Armouring", "Rüstungsbau", "Ingot", "Paper");
        add("chestplate", "Chestplate", "Brustplatte", "Armouring", "Rüstungsbau", "Ingot", "Paper");
        add("leggings", "Leggings", "Hose", "Tailoring", "Schneidern", "Ingot", "String");
        add("boots", "Boots", "Schuhe", "Tailoring", "Schneidern", "Ingot", "String");
        add("ring", "Ring", "Ring", "Jeweling", "Juwelierkunst", "Gem", "Oil");
        add("bracelet", "Bracelet", "Armband", "Jeweling", "Juwelierkunst", "Gem", "Oil");
        add("necklace", "Necklace", "Kette", "Jeweling", "Juwelierkunst", "Gem", "Oil");
        add("food", "Food", "Essen", "Cooking", "Kochen", "Grains", "Meat");
        add("potion", "Potion", "Trank", "Alchemism", "Alchemie", "Grains", "Oil");
        add("scroll", "Scroll", "Schriftrolle", "Scribing", "Schreiben", "Paper", "Oil");
    }

    private Crafting() {}

    static String name(String key) {
        Type type = TYPES.get(key);
        return type == null ? key : Lang.t(type.en, type.de);
    }

    private static void add(String key, String en, String de, String profession, String professionDe, String first,
                            String second) {
        TYPES.put(key, new Type(en, de, profession, professionDe, first, second));
    }

    /**
     * Eine Zeile pro Beruf: "Woodworking: Bow, Wand (+ String)".
     * material = Sorte des vorliegenden Materials (Plank, Oil ...), bei Zutaten null.
     */
    public static List<String[]> results(List<String> makes, String material) {
        Map<String, List<Type>> byProfession = new LinkedHashMap<>();
        for (String key : makes) {
            Type type = TYPES.get(key);
            if (type == null) continue;
            byProfession.computeIfAbsent(Lang.t(type.profession, type.professionDe), k -> new ArrayList<>())
                    .add(type);
        }
        List<String[]> out = new ArrayList<>();
        byProfession.forEach((profession, types) -> {
            Map<String, List<String>> byPartner = new LinkedHashMap<>();
            for (Type type : types) {
                String partner = material == null ? "" : type.first.equals(material) ? type.second : type.first;
                byPartner.computeIfAbsent(partner, k -> new ArrayList<>()).add(Lang.t(type.en, type.de));
            }
            List<String> parts = new ArrayList<>();
            byPartner.forEach((partner, names) -> parts.add(String.join(", ", names)
                    + (partner.isEmpty() ? "" : " (+ " + partner + ")")));
            out.add(new String[]{profession, String.join(" · ", parts)});
        });
        return out;
    }
}
