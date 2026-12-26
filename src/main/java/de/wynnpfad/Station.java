package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.containers.containers.CraftingStationContainer;
import com.wynntils.models.items.items.game.MaterialItem;
import com.wynntils.models.items.items.game.PowderItem;
import com.wynntils.models.profession.type.ProfessionType;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Neben dem Crafting-Tisch: Rezepte fürs eigene Berufs-Level und Vorschau auf das, was gerade in den Plätzen
 * liegt. Liest nur; einlegen und herstellen macht der Spieler selbst. Copyright (c) 2026 WynnPath.
 */
final class Station {
    /** Plätze im Fenster laut Bild im Wiki („Crafting Stations“): Material links, Zutaten im 2×3-Raster daneben. */
    private static final int[] MATERIALS = {0, 9};
    private static final int[] GRID = {2, 3, 11, 12, 20, 21};

    private record Row(Craft.Recipe recipe, int possible) {}

    private record Look(List<Craft.Plan> plans, boolean odd) {}

    private static final Ui.Frame FRAME = new Ui.Frame();
    private static final int[] AREA = new int[4];
    private static List<Row> rows = List.of();
    private static Look look = new Look(List.of(), false);
    private static List<List<String>> cards = List.of();
    private static long readAt;
    private static long drawnAt;

    private Station() {}

    private static ProfessionType open() {
        return Models.Container.getCurrentContainer() instanceof CraftingStationContainer c ? c.getProfessionType() : null;
    }

    static void draw(GuiGraphicsExtractor g, Font font, net.minecraft.client.gui.screens.Screen screen, int left, int top,
                     int mouseX, int mouseY) {
        if (!Game.playing() || !(Store.state.stationHelp || Store.state.stationLook)
                || !(screen instanceof AbstractContainerScreen<?> menu)) return;
        ProfessionType job = open();
        if (job == null) return;
        int w = Math.min(left - 14, 190);
        if (w < 90) return;
        long now = System.currentTimeMillis();
        if (now - readAt > 500) {
            readAt = now;
            rows = Store.state.stationHelp ? best(job) : List.of();
            look = Store.state.stationLook ? look(job, menu.getMenu().slots) : new Look(List.of(), false);
            cards = look.plans().stream().map(CraftScreen::card).toList();
        }
        drawnAt = now;
        int x = left - 8 - w;
        int lines = cards.stream().mapToInt(c -> Math.min(14, c.size()) * 10 + 4).sum() + (look.odd() ? 22 : 0);
        int h = (rows.isEmpty() ? 0 : 14 + rows.size() * 13) + lines + 10;
        if (h <= 10) return;
        int y = Math.max(4, Math.min(top, screen.height - h - 4));
        AREA[0] = x;
        AREA[1] = y;
        AREA[2] = w;
        AREA[3] = h;
        FRAME.start(mouseX, mouseY);
        Ui.panel(g, x, y, w, h);
        int cy = y + 6;
        if (!rows.isEmpty()) {
            Ui.text(g, font, Ui.cut(font, Lang.t("Recipes for level ", "Rezepte für Level ") + Models.Profession.getLevel(job), w - 12), x + 6, cy, Ui.GOLD);
            cy += 12;
            for (Row r : rows) {
                boolean hover = FRAME.hover(x + 4, cy, w - 8, 12);
                Ui.row(g, x + 4, cy, w - 8, 12, r.possible() > 0 ? Ui.GREEN : Ui.EDGE, false, hover);
                String right = r.possible() > 0 ? r.possible() + "×" : "–";
                Ui.text(g, font, right, x + w - 8 - font.width(right), cy + 2, r.possible() > 0 ? Ui.GREEN : Ui.MUTED);
                Ui.text(g, font, Ui.cut(font, r.recipe().label(), w - 26 - font.width(right)), x + 10, cy + 2, Ui.TEXT);
                if (hover) FRAME.tooltip(font, tip(r));
                FRAME.click(x + 4, cy, w - 8, 12, () -> {
                    CraftScreen.want(r.recipe().first(), r.recipe().firstCount());
                    CraftScreen.want(r.recipe().second(), r.recipe().secondCount());
                    Game.say(r.recipe().label() + Lang.t(": materials are on the shopping list.", ": Materialien stehen auf der Einkaufsliste."));
                });
                cy += 13;
            }
            cy += 2;
        }
        if (look.odd()) {
            Ui.paragraph(g, font, Lang.t("Places not recognised, no preview.", "Plätze nicht erkannt, keine Vorschau."), x + 6, cy, w - 12, Ui.MUTED);
            cy += 22;
        }
        for (List<String> card : cards) {
            for (int i = 0; i < Math.min(14, card.size()); i++) {
                Ui.text(g, font, Ui.cut(font, card.get(i), w - 12), x + 6, cy, Ui.TEXT);
                cy += 10;
            }
            cy += 4;
        }
        FRAME.drawTooltip(g, font);
    }

    private static List<String> tip(Row r) {
        Craft.Recipe c = r.recipe();
        List<String> out = new ArrayList<>();
        out.add("§e" + c.label());
        out.add("§f" + c.firstCount() + "× " + c.first() + " §7(" + Storage.count(c.first(), null) + ")");
        out.add("§f" + c.secondCount() + "× " + c.second() + " §7(" + Storage.count(c.second(), null) + ")");
        out.add("§a" + c.xp() + " XP §7" + Lang.t("without ingredients", "ohne Zutaten"));
        out.add("§8" + Lang.t("Click: put the materials on the shopping list", "Klick: Materialien auf die Einkaufsliste"));
        return out;
    }

    /** Je Item-Art die zwei höchsten Rezepte, die das Berufs-Level erlaubt; dazu, wie oft das Material reicht. */
    private static List<Row> best(ProfessionType job) {
        int level = Models.Profession.getLevel(job);
        List<Row> out = new ArrayList<>();
        for (List<Craft.Recipe> all : Craft.recipes().values()) {
            if (!all.get(0).skill().equals(job.name().toLowerCase(Locale.ROOT))) continue;
            List<Craft.Recipe> fit = all.stream().filter(r -> r.from() <= level).toList();
            for (int i = fit.size() - 1; i >= 0 && i >= fit.size() - 2; i--) {
                Craft.Recipe r = fit.get(i);
                out.add(new Row(r, Math.min(Storage.count(r.first(), null) / r.firstCount(),
                        Storage.count(r.second(), null) / r.secondCount())));
            }
        }
        out.sort((a, b) -> b.recipe().xp() != a.recipe().xp() ? b.recipe().xp() - a.recipe().xp() : b.recipe().from() - a.recipe().from());
        if (Store.state.stationLow) Collections.reverse(out);
        return out;
    }

    /** Was gerade in den Plätzen liegt, als Rezepte; leer, solange Material fehlt. */
    private static Look look(ProfessionType job, List<Slot> slots) {
        int own = slots.size() - 36;
        if (own < 27) return new Look(List.of(), false);
        String[] names = new String[2];
        int[] tiers = new int[2];
        int[] counts = new int[2];
        for (int i = 0; i < 2; i++) {
            ItemStack stack = slots.get(MATERIALS[i]).getItem();
            Optional<MaterialItem> m = Models.Item.asWynnItem(stack, MaterialItem.class);
            if (m.isEmpty()) continue;
            names[i] = m.get().getMaterialInfo().name();
            tiers[i] = m.get().getQualityTier();
            counts[i] = stack.getCount();
        }
        String[] grid = new String[6];
        int seen = 0;
        for (int i = 0; i < 6; i++) {
            grid[i] = ingredient(slots.get(GRID[i]).getItem());
            if (grid[i] != null) seen++;
        }
        int all = 0;
        for (int i = 0; i < own; i++) if (ingredient(slots.get(i).getItem()) != null) all++;
        // Zutaten außerhalb des erwarteten Rasters: das Fenster ist anders aufgebaut als gedacht
        if (all > seen) return new Look(List.of(), true);
        if (names[0] == null || names[1] == null) return new Look(List.of(), false);
        return new Look(match(job.name().toLowerCase(Locale.ROOT), Models.Profession.getLevel(job), names, tiers, counts, grid), false);
    }

    private static String ingredient(ItemStack stack) {
        Optional<PowderItem> powder = Models.Item.asWynnItem(stack, PowderItem.class);
        if (powder.isPresent()) {
            return Craft.powderName(powder.get().getPowderProfile().element().ordinal() + 1, powder.get().getTier());
        }
        return Items.of(stack).filter(i -> i.kind() == Items.Kind.INGREDIENT).map(Items.Info::name)
                .filter(EditorData.ingredients()::containsKey).orElse(null);
    }

    /** Je Item-Art das höchste Rezept, für das Sorte, Menge und Level reichen. */
    static List<Craft.Plan> match(String skill, int level, String[] names, int[] tiers, int[] counts, String[] grid) {
        List<Craft.Plan> out = new ArrayList<>();
        for (List<Craft.Recipe> all : Craft.recipes().values()) {
            Craft.Plan best = null;
            for (Craft.Recipe r : all) {
                if (!r.skill().equals(skill) || r.from() > level) continue;
                int a = r.first().equals(names[0]) ? 0 : 1;
                if (!r.first().equals(names[a]) || !r.second().equals(names[1 - a]) || counts[a] < r.firstCount()
                        || counts[1 - a] < r.secondCount()) continue;
                best = new Craft.Plan();
                best.type = r.type();
                best.from = r.from();
                best.tier1 = Math.max(1, tiers[a]);
                best.tier2 = Math.max(1, tiers[1 - a]);
                best.grid = grid.clone();
            }
            if (best != null) out.add(best.fix());
        }
        return out;
    }

    static boolean press(MouseButtonEvent event) {
        if (System.currentTimeMillis() - drawnAt > 250 || event.x() < AREA[0] || event.y() < AREA[1]
                || event.x() >= AREA[0] + AREA[2] || event.y() >= AREA[1] + AREA[3]) return false;
        if (event.isLeftMouse()) FRAME.press(event.x(), event.y());
        return true;
    }
}
