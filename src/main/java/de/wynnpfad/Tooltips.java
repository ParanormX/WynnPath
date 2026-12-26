package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.mc.event.ItemTooltipRenderEvent;
import com.wynntils.mc.event.SlotRenderEvent;
import com.wynntils.models.trademarket.type.TradeMarketPriceInfo;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Preiszeile und Urteil unter jedem Item, dazu die grün/roten Pfeile auf den Plätzen. */
public final class Tooltips {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onTooltip(ItemTooltipRenderEvent event) {
        ItemStack stack = event.getItemStack();
        if (Shot.busy()) {
            event.setCanceled(true);
            return;
        }
        String legacy = Legacy.line(stack);
        Optional<Items.Info> found = Items.of(stack);
        if (found.isEmpty()) {
            List<Component> plain = Classic.apply(stack, event.getTooltips());
            if (legacy != null) {
                plain = new ArrayList<>(plain);
                plain.add(Component.literal(legacy));
            }
            List<String> more = extra(stack);
            if (!more.isEmpty()) {
                plain = new ArrayList<>(plain);
                for (String line : more) plain.add(Component.literal(Ui.tint(line)));
            }
            if (legacy != null || plain != event.getTooltips()) event.setTooltips(plain);
            Shot.see(stack, plain);
            return;
        }
        Items.Info info = found.get();

        // Nur das Angebot, auf das der Spieler gerade selbst zeigt
        if (Models.TradeMarket.inTradeMarket()) {
            TradeMarketPriceInfo price = Models.TradeMarket.calculateItemPriceInfo(stack);
            if (price != null && price != TradeMarketPriceInfo.EMPTY) Store.seePrice(info.key(), price.price());
        }
        InfoCard.hover(stack, info);

        List<Component> lines = new ArrayList<>(Classic.apply(stack, event.getTooltips()));
        if (legacy != null) lines.add(Component.literal(legacy));
        lines.add(Component.literal("§6⚖ §f" + Prices.line(info)));
        for (String line : extra(stack)) lines.add(Component.literal(Ui.tint(line)));
        boolean gearLike = info.kind() == Items.Kind.GEAR || info.kind() == Items.Kind.CRAFTED;
        boolean held = WynnPfadClient.compareHeld();
        // Mit der Karte daneben steht alles Weitere dort; der Tooltip bleibt schmal und kurz
        boolean card = Store.state.infoCard;
        Weigh.Score score = card || info.kind() != Items.Kind.GEAR ? null : Weigh.of(stack);
        if (score != null) {
            lines.add(rated(Weigh.headline(score), Weigh.color(score.total())));
            if (Store.state.rateParts) {
                for (Weigh.Part part : score.parts()) {
                    lines.add(Component.literal("§7" + part.label() + ": ").append(
                            rated(Weigh.detail(part), Weigh.color(part.percent()))));
                }
            }
        }
        if (gearLike && !held && !card) {
            // Der Vergleich mit dem Charakter ist teuer: nur rechnen, solange die Taste gehalten wird
            lines.add(Component.literal("§8" + Lang.t("Hold " + WynnPfadClient.compareKeyName() + ": compare",
                    WynnPfadClient.compareKeyName() + " halten: Vergleich")));
        }
        if (gearLike) {
            Compare.Result result = held ? Compare.of(stack) : null;
            if (result != null) {
                String color = switch (result.verdict()) {
                    case UPGRADE, WORN, BEST -> "§a";
                    case DOWNGRADE -> "§c";
                    case SIMILAR, LATER -> "§e";
                    case NOT_COMPARED -> "§7";
                };
                lines.add(Component.literal(Ui.tint(color + InfoCard.verdictText(result.verdict()))));
            }
            if (result != null && !card) {
                String summary = Compare.summary(result, 3);
                if (!summary.isEmpty()) lines.add(Component.literal("§7" + summary));
                if (result.change() != null && !result.note().isEmpty()) {
                    lines.add(Component.literal("§e" + result.note()));
                }
                if (!result.set().isEmpty()) {
                    for (String line : result.set().split("\n")) {
                        // Im Tooltip nur die Teilezahl, die Werte stehen auf der Karte
                        if (line.contains(":")) lines.add(Component.literal("§b" + line.split(":")[0]));
                    }
                }
                for (String line : Compare.fitLines(result, 2)) lines.add(Component.literal("§f" + line));
            }
            String powder = card ? "" : Planner.powderTip(Data.items.get(info.name()), Game.reference());
            if (!powder.isEmpty()) lines.add(Component.literal("§b" + Lang.t("Powder: ", "Pulver: ") + powder));
            if (result != null && (result.verdict() == Compare.Verdict.DOWNGRADE
                    || result.verdict() == Compare.Verdict.NOT_COMPARED) && Store.state.marks) {
                lines.add(Component.literal(lootLine(info.name())));
            }
            Data.Build build = Game.followed();
            if (build != null && java.util.Arrays.asList(
                    build.gear[Planner.bandIndex(Game.level())][Game.luxury() ? 1 : 0]).contains(info.name())) {
                lines.add(Component.literal(Ui.tint("§a✔ " + Lang.t("Part of your build", "Gehört zu deinem Build"))));
            }
        }
        event.setTooltips(lines);
        Shot.see(stack, lines);
        if (card) remember(event, lines);
    }

    /** Futterwert fürs Reittier, eigene Stufe und Bewertung eines Aspekts. */
    private static List<String> extra(ItemStack stack) {
        try {
            String aspect = CollectScreen.line(stack);
            List<String> old = Legacy.extra(stack);
            return aspect != null ? List.of(aspect) : old.isEmpty() ? Stable.tip(stack) : old;
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    private static Component rated(String text, int color) {
        return Component.literal(text).withColor(color & 0xFFFFFF);
    }

    /** Wo Minecraft den Tooltip hinsetzt (rechts neben die Maus, passt er nicht, links davon). */
    private static void remember(ItemTooltipRenderEvent event, List<Component> lines) {
        var font = McUtils.mc().font;
        int width = 0;
        for (Component line : lines) width = Math.max(width, font.width(line));
        // Rahmen und Wynntils' Zierrand: etwas Luft dazu
        width += 12;
        int screenW = McUtils.mc().getWindow().getGuiScaledWidth();
        int mouseX = event.getGuiGraphics().mouseX();
        int x = mouseX + 12;
        if (x + width > screenW) x = Math.max(mouseX - 24 - width, 4);
        InfoCard.tooltip(x - 4, width + 8);
    }

    /** Farbige Fläche unter dem Item. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onSlotBack(SlotRenderEvent.Pre event) {
        Backs.draw(event.getGuiGraphics(), event.getSlot().getItem(), event.itemX(), event.itemY());
        Legacy.back(event.getGuiGraphics(), event.getSlot().getItem(), event.itemX(), event.itemY());
    }

    @SubscribeEvent
    public void onSlot(SlotRenderEvent.Post event) {
        BankView.mark(event.getGuiGraphics(), event.getSlot().getItem(), event.itemX(), event.itemY());
        Legacy.mark(event.getGuiGraphics(), event.getSlot().getItem(), event.itemX(), event.itemY());
        if (!Store.state.marks) return;
        Compare.Result result = Compare.forSlot(event.getSlot().getItem());
        if (result == null) return;
        GuiGraphicsExtractor g = event.getGuiGraphics();
        int x = event.itemX();
        int y = event.itemY();
        switch (result.verdict()) {
            case UPGRADE -> arrow(g, x, y, Ui.GREEN, true);
            case LATER -> arrow(g, x, y, Ui.YELLOW, true);
            case DOWNGRADE -> arrow(g, x, y, Ui.RED, false);
            case BEST -> tick(g, x, y);
            default -> { }
        }
        // Loot-Ampel unten links: blau = ein WynnPath-Build (auch anderer Klassen) nutzt es, grau = Schrott-Kandidat
        if (result.verdict() == Compare.Verdict.DOWNGRADE || result.verdict() == Compare.Verdict.NOT_COMPARED) {
            String name = Compare.nameOf(event.getSlot().getItem());
            if (name != null) dot(g, x, y + 13, Data.classesUsing(name).isEmpty() ? 0xFF8A8A8A : 0xFF5CB8FF);
        }
    }

    /** Loot-Ampel-Zeile im Tooltip: behalten (für welche Klassen) oder Schrott-Kandidat. */
    static String lootLine(String item) {
        java.util.Set<String> classes = Data.classesUsing(item);
        if (classes.isEmpty()) {
            return "§8✕ " + Lang.t("No WynnPath build uses this: sell it (Blacksmith or trade market)",
                    "Kein WynnPath-Build nutzt das: verkaufen (Schmied oder Handelsmarkt)");
        }
        StringBuilder names = new StringBuilder();
        for (String c : classes) {
            if (names.length() > 0) names.append(", ");
            names.append(c.substring(0, 1).toUpperCase(java.util.Locale.ROOT)).append(c.substring(1));
        }
        return "§9◆ " + Lang.t("Keep or sell: builds for ", "Behalten oder verkaufen: Builds für ") + names;
    }

    /** Kleiner Punkt unten links im Platz. */
    private static void dot(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y, x + 3, y + 3, 0xCC000000);
        g.fill(x + 1, y + 1, x + 2, y + 2, color);
    }

    /** Haken oben rechts: deine stärkste Waffe. */
    private static void tick(GuiGraphicsExtractor g, int x, int y) {
        int[][] dots = {{9, 2}, {10, 3}, {11, 4}, {12, 3}, {13, 2}, {14, 1}, {15, 0}};
        for (int[] d : dots) g.fill(x + d[0] - 1, y + d[1] - 1, x + d[0] + 2, y + d[1] + 3, 0xCC000000);
        for (int[] d : dots) g.fill(x + d[0], y + d[1], x + d[0] + 1, y + d[1] + 2, Ui.GOLD);
    }

    /** Kleiner Pfeil oben rechts im Platz. */
    private static void arrow(GuiGraphicsExtractor g, int x, int y, int color, boolean up) {
        for (int i = 0; i < 4; i++) {
            int row = up ? y + i : y + 3 - i;
            g.fill(x + 12 - i - 1, row - 1, x + 13 + i + 1, row + 2, 0xCC000000);
        }
        for (int i = 0; i < 4; i++) {
            int row = up ? y + i : y + 3 - i;
            g.fill(x + 12 - i, row, x + 13 + i, row + 1, color);
        }
    }
}
