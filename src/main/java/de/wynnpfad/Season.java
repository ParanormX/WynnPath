package de.wynnpfad;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.banner.BannerFlagModel;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Gilden-Saison: Wertung, erreichte und nächste Belohnungen, Rechner; dazu das Gildenbanner. Copyright (c) 2026 WynnPath. */
public final class Season {
    /** Wertung → Belohnung {Anzahl, Schlüssel}; Quelle: wissen/gildenkrieg.md. */
    private static final long[] AT = {1, 200, 800, 2000, 4000, 7000, 10000, 15000, 20000, 30000, 45000, 70000, 100000, 140000,
            200000, 260000, 330000, 430000, 540000, 650000, 760000, 880000, 1000000, 1200000, 1500000, 2000000, 2500000,
            3000000, 3500000, 4000000, 5000000};
    private static final String[] WHAT = {"Contender", "2048e", "2p", "Bronze", "cape", "2p", "Silver", "2p", "1t", "2048e", "1v", "2t",
            "Gold", "4096e", "2p", "3t", "2v", "6144e", "2p", "5t", "Platinum", "10240e", "10t", "2p", "20480e", "2v", "15t", "2p", "2v",
            "30720e", "Diamond"};
    /** Anteil je weiterem Gebiet: das 1. zählt dreifach, das 2. doppelt, ab dem 22. nur 20 %. */
    private static final double[] SHARE = {3, 2, 1, 0.9, 0.8, 0.75, 0.75, 0.7, 0.7, 0.65, 0.65, 0.6, 0.6, 0.55, 0.55, 0.5, 0.45, 0.4,
            0.35, 0.3, 0.25, 0.2};
    static final double[] SCALES = {1, 1.5, 2, 3, 5, 10};

    private Season() {}

    public static int rewards() {
        return AT.length == WHAT.length ? AT.length : -1;
    }

    public static String reward(int i) {
        String w = WHAT[i];
        if (w.equals("cape")) return Lang.t("Guild cape until the season ends", "Gilden-Umhang bis Saisonende");
        if (!Character.isDigit(w.charAt(0))) return Lang.t("Badge: ", "Abzeichen: ") + w;
        String n = w.substring(0, w.length() - 1);
        return n + switch (w.charAt(w.length() - 1)) {
            case 'e' -> Lang.t(" emeralds", " Smaragde");
            case 'p' -> Lang.t(" public guild bank slots", " öffentliche Gildenbank-Plätze");
            case 'v' -> Lang.t(" private guild bank slots", " private Gildenbank-Plätze");
            default -> Lang.t(" guild tomes", " Gilden-Tomes");
        };
    }

    /** Wie viele Belohnungen diese Wertung erreicht. */
    public static int reached(long rating) {
        int n = 0;
        while (n < AT.length && AT[n] <= rating) n++;
        return n;
    }

    /** Wertung je Stunde bei so vielen Gebieten und diesem Saison-Faktor (120 je Stunde als Grundwert). */
    public static double hourly(int territories, double scale) {
        double sum = 0;
        for (int i = 0; i < territories; i++) sum += SHARE[Math.min(i, SHARE.length - 1)];
        return 120 * scale * sum;
    }

    /** Saison-Teil der Gilden-Akte; gibt die Unterkante zurück. */
    static int draw(GuiGraphicsExtractor g, Font font, JsonObject guild, int x, int y, int w) {
        JsonObject ranks = Lookup.obj(guild, "seasonRanks");
        List<Map.Entry<Integer, JsonObject>> all = new ArrayList<>();
        if (ranks != null) {
            for (var e : ranks.entrySet()) {
                if (e.getKey().matches("\\d{1,4}") && e.getValue().isJsonObject()) all.add(Map.entry(Integer.parseInt(e.getKey()), e.getValue().getAsJsonObject()));
            }
        }
        all.sort(Comparator.comparingInt((Map.Entry<Integer, JsonObject> e) -> -e.getKey()));
        if (all.isEmpty()) return Ui.paragraph(g, font, Lang.t("No season rating for this guild.", "Keine Saison-Wertung für diese Gilde."), x, y, w, Ui.MUTED);
        long rating = Lookup.num(all.get(0).getValue(), "rating");
        int have = reached(rating);
        Ui.text(g, font, Lang.t("Season ", "Saison ") + all.get(0).getKey() + ": §f" + Lookup.count(rating) + " SR", x, y, Ui.GOLD);
        y += 13;
        if (have < AT.length) {
            long from = have == 0 ? 0 : AT[have - 1];
            int bar = Math.max(40, w - 4);
            g.fill(x, y, x + bar, y + 6, 0xFF2A2732);
            g.fill(x, y, x + (int) (bar * Math.min(1, (rating - from) / (double) (AT[have] - from))), y + 6, Ui.GREEN);
            y += 9;
            y = Ui.paragraph(g, font, Lang.t("Next: ", "Als Nächstes: ") + reward(have) + " (" + Lookup.count(AT[have]) + " SR, "
                    + Lang.t("missing ", "es fehlen ") + Lookup.count(AT[have] - rating) + ")", x, y, w, Ui.TEXT) + 3;
        }
        for (int i = 0; i < AT.length; i++) {
            String need = Lookup.count(AT[i]);
            Ui.text(g, font, (i < have ? "§a✔ " : "§8• ") + (i < have ? "§f" : "§7") + Ui.cut(font, reward(i), w - 80), x, y, Ui.TEXT);
            Ui.text(g, font, need, x + w - font.width(need) - 4, y, i < have ? Ui.GREEN : Ui.MUTED);
            y += 11;
        }
        y = Ui.paragraph(g, font, Lang.t("By place at the end: top 200, 25, 15 and 5 give 10% guild XP each for the next season; top 100, 10, 3, 2 and 1 a "
                        + "badge; top 80 and 50 a seasonal badge; top 20 the banner structure; top 1 the crown.",
                "Nach Platz am Ende: Top 200, 25, 15 und 5 geben je 10 % Gilden-XP für die nächste Saison; Top 100, 10, 3, 2 und 1 "
                        + "ein Abzeichen; Top 80 und 50 ein Saison-Abzeichen; Top 20 die Bannerform; Platz 1 die Krone."), x, y + 3, w, Ui.MUTED) + 5;
        Ui.text(g, font, Lang.t("Earlier seasons", "Frühere Saisons"), x, y, Ui.GOLD);
        y += 12;
        for (var e : all.subList(1, all.size())) {
            String right = Lookup.count(Lookup.num(e.getValue(), "rating")) + " SR";
            Ui.text(g, font, Lang.t("Season ", "Saison ") + e.getKey() + " §7" + Lookup.count(Lookup.num(e.getValue(), "finalTerritories"))
                    + Lang.t(" territories at the end", " Gebiete am Ende"), x, y, Ui.TEXT);
            Ui.text(g, font, right, x + w - font.width(right) - 4, y, Ui.CYAN);
            y += 11;
        }
        return y + 4;
    }

    // ------------------------------------------------------------- Banner

    private static BannerFlagModel flag;
    private static JsonObject bannerOf;
    private static BannerPatternLayers layers;
    private static DyeColor base;

    /** Zeichnet das Banner der Gilde (offizielle API); false, wenn es keins gibt. */
    static boolean banner(GuiGraphicsExtractor g, JsonObject guild, int x, int y, int h) {
        JsonObject banner = Lookup.obj(guild, "banner");
        if (banner == null || McUtils.mc().level == null) return false;
        try {
            if (bannerOf != banner) {
                bannerOf = banner;
                base = dye(Lookup.str(banner, "base"));
                var getter = McUtils.mc().level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
                BannerPatternLayers.Builder builder = new BannerPatternLayers.Builder();
                JsonElement list = banner.get("layers");
                if (list instanceof JsonArray array) {
                    for (JsonElement e : array) {
                        if (!e.isJsonObject()) continue;
                        String id = pattern(Lookup.str(e.getAsJsonObject(), "pattern"));
                        builder.addIfRegistered(getter, ResourceKey.create(Registries.BANNER_PATTERN, Identifier.withDefaultNamespace(id)),
                                dye(Lookup.str(e.getAsJsonObject(), "colour")));
                    }
                }
                layers = builder.build();
            }
            if (flag == null) flag = new BannerFlagModel(McUtils.mc().getEntityModels().bakeLayer(ModelLayers.STANDING_BANNER_FLAG));
            g.bannerPattern(flag, base, layers, x, y, x + h / 2, y + h);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Farbnamen der API; „SILVER“ ist das heutige Hellgrau. */
    static DyeColor dye(String name) {
        if (name == null) return DyeColor.WHITE;
        if (name.equals("SILVER")) return DyeColor.LIGHT_GRAY;
        try {
            return DyeColor.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return DyeColor.WHITE;
        }
    }

    /** Ältere Muster-Namen der API → heutige Kennung in Minecraft. */
    public static String pattern(String name) {
        if (name == null) return "";
        return switch (name) {
            case "STRIPE_SMALL" -> "small_stripes";
            case "CIRCLE_MIDDLE" -> "circle";
            case "RHOMBUS_MIDDLE" -> "rhombus";
            case "HALF_VERTICAL_MIRROR" -> "half_vertical_right";
            case "HALF_HORIZONTAL_MIRROR" -> "half_horizontal_bottom";
            case "DIAGONAL_LEFT_MIRROR" -> "diagonal_up_left";
            case "DIAGONAL_RIGHT" -> "diagonal_up_right";
            case "DIAGONAL_RIGHT_MIRROR" -> "diagonal_right";
            default -> name.toLowerCase(Locale.ROOT);
        };
    }
}
