package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.profession.type.ProfessionType;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Crafting-Rechner: Rezept, Materialstufen und sechs Zutaten wählen, daneben Ergebnis mit Wurf-Verteilung, eigene
 * Rezepte und XP-Rechner. Rechnet nur, legt nichts am Tisch ein. Copyright (c) 2026 WynnPath.
 */
public final class CraftScreen extends Screen {
    static final int RESULT = 0;
    static final int PICK = 1;
    static final int MINE = 2;
    static final int XP = 3;
    private static final int TOP = 32;
    private static final int CELL_H = 22;
    private static final int[] POWDER_COLORS = {0xFF3FA03F, 0xFFF2E04A, 0xFF5CD6F0, 0xFFE8604A, 0xFFE8E8F0};

    private final Screen parent;
    private final Ui.Frame frame = new Ui.Frame();
    /** Das Rezept in Arbeit bleibt beim Schließen erhalten. */
    private static Craft.Plan plan = new Craft.Plan();
    private int page;
    private int cell;
    private int scroll;
    private int sideScroll;
    private String query = "";
    private int stars = -1;
    private String listKey = "";
    private List<String> found = List.of();
    private Craft.Result result;
    private static int times = 1;
    /** XP-Rechner: Start 0 = eigenes Level; Ziel 0 = eigenes Ziel bzw. fünf Level weiter. */
    private int fromLevel;
    private int toLevel;
    private static int factor = 1;
    private static boolean half;
    private static String price = "";
    private String notice = "";
    private long noticeAt;

    CraftScreen(Screen parent, int page) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        this.page = page;
    }

    /** Öffnet ein bestimmtes Rezept. */
    static CraftScreen of(Screen parent, Craft.Plan p) {
        plan = p.copy().fix();
        return new CraftScreen(parent, RESULT);
    }

    private int leftW() {
        return Math.max(170, Math.min(260, width * 9 / 20));
    }

    private int rightX() {
        return leftW() + 18;
    }

    private int rightW() {
        return width - rightX() - 12;
    }

    private int bottom() {
        return height - 10;
    }

    private void touch() {
        result = null;
        listKey = "";
    }

    private void go(int to) {
        page = to;
        scroll = 0;
        rebuildWidgets();
    }

    private void say(String text) {
        notice = text;
        noticeAt = System.currentTimeMillis();
    }

    @Override
    protected void init() {
        plan.fix();
        EditBox name = new EditBox(font, 30, 7, Math.max(70, Math.min(150, width / 4)), 14, Component.literal("name"));
        name.setMaxLength(40);
        name.setHint(Component.literal(Lang.t("Name of this recipe", "Name dieses Rezepts")));
        name.setValue(plan.name);
        name.setResponder(v -> plan.name = v.replace("|", "/"));
        addRenderableWidget(name);
        if (page == PICK) {
            EditBox box = new EditBox(font, rightX(), TOP + 22, rightW() - 60, 14, Component.literal("search"));
            box.setMaxLength(120);
            box.setHint(Component.literal(Lang.t("e.g. mana regen > 0", "z. B. mana regen > 0")));
            box.setValue(query);
            box.setResponder(v -> {
                query = v;
                scroll = 0;
            });
            addRenderableWidget(box);
        } else if (page == XP) {
            EditBox box = new EditBox(font, rightX() + rightW() - 64, TOP + 60, 60, 14, Component.literal("price"));
            box.setMaxLength(9);
            box.setValue(price);
            box.setResponder(v -> price = v);
            addRenderableWidget(box);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // eigener Hintergrund in extractRenderState
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        frame.start(mouseX, mouseY);
        g.fillGradient(0, 0, width, height, 0xF00D0C11, 0xF018151D);
        if (result == null) result = Craft.calc(plan);
        drawHead(g);
        Ui.panel(g, 6, TOP - 2, leftW(), bottom() - TOP + 6);
        drawRecipe(g, 12, leftW() - 12);
        Ui.panel(g, rightX() - 6, TOP - 2, rightW() + 12, bottom() - TOP + 6);
        String[] names = {Lang.t("Result", "Ergebnis"), Lang.t("Ingredients", "Zutaten"),
                Lang.t("My recipes", "Meine Rezepte"), "XP"};
        int x = rightX();
        for (int i = 0; i < names.length; i++) {
            int n = i;
            x += Ui.button(g, font, frame, Ui.cut(font, names[i], (rightW() - 12) / 4 - 14), x, TOP + 3, page == i, () -> go(n)) + 3;
        }
        switch (page) {
            case RESULT -> drawResult(g, rightX(), rightW());
            case PICK -> drawPick(g, rightX(), rightW());
            case MINE -> drawMine(g, rightX(), rightW());
            default -> drawXp(g, rightX(), rightW());
        }
        super.render(g, mouseX, mouseY, partialTick);
        frame.drawTooltip(g, font);
    }

    private void drawHead(GuiGraphics g) {
        Ui.panel(g, 0, 0, width, 27);
        Ui.slot(g, 5, 4, 20, 0);
        g.renderItem(Ui.icon("crafting_table"), 7, 6);
        int right = width - 6;
        int limit = 36 + Math.max(70, Math.min(150, width / 4));
        String[] labels = {Lang.t("Back", "Zurück"), Lang.t("Save", "Speichern"), Lang.t("Paste", "Einfügen"),
                Lang.t("Copy", "Kopieren"), Lang.t("Empty", "Leeren")};
        Runnable[] actions = {this::onClose, this::keep, this::paste, () -> {
            McUtils.mc().keyboardHandler.setClipboard(plan.toLine());
            say(Lang.t("Copied.", "Kopiert."));
        }, () -> {
            plan.grid = new String[6];
            plan.name = "";
            touch();
            rebuildWidgets();
        }};
        for (int i = 0; i < labels.length; i++) {
            int w = font.width(labels[i]) + 14;
            if (right - w < limit) break;
            right -= w;
            Ui.button(g, font, frame, labels[i], right, 6, false, actions[i]);
            right -= 4;
        }
        if (System.currentTimeMillis() - noticeAt < 4000 && right > limit + 20) {
            Ui.text(g, font, Ui.cut(font, notice, right - limit - 6), limit + 2, 10, Ui.GOLD);
        }
    }

    private void keep() {
        plan = Craft.save(plan).copy();
        Store.save();
        say(Lang.t("Saved: My recipes", "Gespeichert: Meine Rezepte"));
        rebuildWidgets();
    }

    private void paste() {
        String text = McUtils.mc().keyboardHandler.getClipboard();
        Craft.Plan p = null;
        for (String line : text == null ? new String[0] : text.split("\\r?\\n")) {
            p = Craft.Plan.parse(line);
            if (p != null) break;
        }
        if (p == null) {
            say(Lang.t("No recipe in the clipboard.", "Kein Rezept in der Zwischenablage."));
            return;
        }
        plan = p;
        touch();
        go(RESULT);
    }

    // ------------------------------------------------------------- Rezept (links)

    private void drawRecipe(GuiGraphics g, int x, int w) {
        Craft.Recipe r = plan.recipe();
        int per = Math.max(5, w / 20);
        for (int i = 0; i < Craft.TYPES.length; i++) {
            String type = Craft.TYPES[i];
            int sx = x + i % per * 20;
            int sy = TOP + 4 + i / per * 20;
            Ui.slot(g, sx, sy, 18, type.equals(plan.type) ? Ui.GOLD : 0);
            g.renderItem(Ui.slotIcon(type), sx + 1, sy + 1);
            if (frame.hover(sx, sy, 18, 18)) {
                frame.tooltip(font, List.of("§e" + Craft.typeName(type), "§7" + job(Craft.recipes().get(type).get(0).skill())));
            }
            frame.click(sx, sy, 18, 18, () -> {
                plan.type = type;
                plan.fix();
                touch();
            });
        }
        int y = TOP + 8 + (Craft.TYPES.length + per - 1) / per * 20;
        int bx = x + Ui.button(g, font, frame, "-", x, y, false, () -> level(-1)) + 4;
        String label = "Lv " + r.from() + "-" + r.to();
        Ui.text(g, font, label, bx, y + 4, Ui.GOLD);
        bx += font.width("Lv 000-000") + 4;
        bx += Ui.button(g, font, frame, "+", bx, y, false, () -> level(1)) + 6;
        if (Planner.isWeapon(plan.type)) {
            String[] speeds = {"Slow", "Normal", "Fast"};
            Ui.button(g, font, frame, speeds[plan.speed], bx, y, false, () -> {
                plan.speed = (plan.speed + 1) % 3;
                touch();
            });
            if (frame.hover(bx, y, font.width(speeds[plan.speed]) + 14, 15)) {
                frame.tooltip(font, List.of(result.powdered ? Lang.t("The game rolls the attack speed. Faster weapons gain more from powder.",
                        "Das Tempo würfelt das Spiel. Schnellere Waffen haben mehr vom Pulver.")
                        : Lang.t("The game rolls the attack speed. Damage per second stays the same.",
                        "Das Tempo würfelt das Spiel. Der Schaden pro Sekunde bleibt gleich.")));
            }
        }
        y += 19;
        material(g, x, y, w, r.first(), r.firstCount(), plan.tier1, () -> plan.tier1 = plan.tier1 % 3 + 1);
        material(g, x, y + 14, w, r.second(), r.secondCount(), plan.tier2, () -> plan.tier2 = plan.tier2 % 3 + 1);
        y += 32;
        int cw = (w - 4) / 2;
        for (int i = 0; i < 6; i++) {
            int n = i;
            int cx = x + i % 2 * (cw + 4);
            int cy = y + i / 2 * (CELL_H + 3);
            String name = plan.grid[i];
            boolean on = page == PICK && cell == i;
            boolean hover = frame.hover(cx, cy, cw, CELL_H);
            Ui.row(g, cx, cy, cw, CELL_H, name == null ? Ui.EDGE : starColor(name), on, hover);
            int strength = result.strength[i];
            if (name == null) {
                Ui.text(g, font, Ui.cut(font, Lang.t("+ ingredient", "+ Zutat"), cw - 12), cx + 6, cy + 3, Ui.MUTED);
            } else {
                Ui.text(g, font, Ui.cut(font, name, cw - 18), cx + 6, cy + 3, Ui.TEXT);
                Ui.text(g, font, "×", cx + cw - 9, cy + 3, frame.hover(cx + cw - 12, cy, 12, 11) ? Ui.RED : Ui.MUTED);
            }
            Ui.text(g, font, strength + "%", cx + 6, cy + 12, strength == 100 ? Ui.MUTED : strength > 100 ? Ui.GREEN : Ui.RED);
            if (hover) {
                List<String> tip = name == null ? new ArrayList<>(List.of(Lang.t("Click, then choose an ingredient on the right.",
                        "Klick, dann rechts eine Zutat wählen."))) : new ArrayList<>(Search.card(name, EditorData.ingredients().get(name)));
                if (strength != 100) tip.add("§7" + Lang.t("Strength in this place: ", "Wirkung auf diesem Platz: ") + "§f" + strength + "%");
                frame.tooltip(font, tip);
            }
            frame.click(cx, cy, cw, CELL_H, () -> {
                cell = n;
                go(PICK);
            });
            if (name != null) {
                frame.click(cx + cw - 12, cy, 12, 11, () -> {
                    plan.grid[n] = null;
                    touch();
                });
            }
        }
        y += 3 * (CELL_H + 3) + 2;
        // Einkaufsliste
        int bw = Ui.button(g, font, frame, "-", x, y, false, () -> times = Math.max(1, times - step()));
        String count = "×" + times;
        Ui.text(g, font, count, x + bw + 4, y + 4, Ui.GOLD);
        int plus = x + bw + 8 + font.width("×000");
        int next = plus + Ui.button(g, font, frame, "+", plus, y, false, () -> times = Math.min(999, times + step())) + 4;
        Ui.button(g, font, frame, Ui.cut(font, Lang.t("To the shopping list", "Auf die Einkaufsliste"), x + w - next - 14), next, y, false, () -> {
            toList(plan, times);
            say(Lang.t("Added to the shopping list.", "Steht auf der Einkaufsliste."));
        });
        y += 19;
        int end = bottom();
        if (y > end - 10) return;
        g.enableScissor(x - 2, y, x + w + 2, end);
        int cy = y - sideScroll;
        for (String p : result.problems) cy = Ui.paragraph(g, font, "⚠ " + p, x, cy, w, Ui.RED) + 1;
        for (String line : Craft.lines(plan, result)) {
            Ui.text(g, font, Ui.cut(font, line, w), x, cy, Ui.TEXT);
            cy += 10;
        }
        g.disableScissor();
        sideScroll = Math.max(0, Math.min(sideScroll, cy + sideScroll - end));
    }

    private static int step() {
        return McUtils.mc().hasShiftDown() ? 10 : 1;
    }

    private void level(int by) {
        List<Craft.Recipe> all = Craft.recipes().get(plan.type);
        int at = all.indexOf(plan.recipe());
        plan.from = all.get(Math.max(0, Math.min(all.size() - 1, at + by * (step() == 10 ? 8 : 1)))).from();
        touch();
    }

    private void material(GuiGraphics g, int x, int y, int w, String name, int count, int tier, Runnable next) {
        String stars = "§e" + "★".repeat(tier) + "§8" + "☆".repeat(3 - tier);
        int sw = font.width("★★★");
        boolean hover = frame.hover(x, y, w, 12);
        if (hover) {
            g.fill(x - 2, y - 1, x + w, y + 11, Ui.ROW_HOVER);
            List<String> tip = new ArrayList<>(List.of("§e" + name, "§7" + Lang.t("Click: material tier 1 to 3", "Klick: Materialstufe 1 bis 3")));
            if (Game.playing()) tip.add("§7" + Lang.t("You have: ", "Du hast: ") + "§f" + Storage.count(name, null));
            frame.tooltip(font, tip);
        }
        Ui.text(g, font, Ui.cut(font, count + "× " + name, w - sw - 6), x, y + 1, Ui.TEXT);
        Ui.text(g, font, stars, x + w - sw - 2, y + 1, Ui.TEXT);
        frame.click(x, y, w, 12, () -> {
            next.run();
            touch();
        });
    }

    static void toList(Craft.Plan p, int times) {
        Craft.Recipe r = p.recipe();
        want(r.first(), r.firstCount() * times);
        want(r.second(), r.secondCount() * times);
        Map<String, Integer> sum = new LinkedHashMap<>();
        for (String s : p.grid) if (s != null) sum.merge(s, times, Integer::sum);
        sum.forEach(CraftScreen::want);
    }

    static void want(String name, int count) {
        Wants.Want w = new Wants.Want();
        w.name = name;
        w.count = count;
        Wants.add(w);
    }

    private static int starColor(String name) {
        EditorData.Ingredient ing = EditorData.ingredients().get(name);
        if (ing.powder != null) return POWDER_COLORS[ing.powder[0] - 1];
        return switch (ing.tier) {
            case 1 -> 0xFFF7E85A;
            case 2 -> 0xFFFF70D8;
            case 3 -> 0xFF5CF4F4;
            default -> 0xFF9A96A5;
        };
    }

    private static String job(String skill) {
        ProfessionType t = Jobs.type(skill);
        return t == null ? skill : Jobs.name(t);
    }

    // ------------------------------------------------------------- Ergebnis

    private void drawResult(GuiGraphics g, int x, int w) {
        int top = TOP + 22;
        int end = bottom();
        int y = top - scroll;
        frame.clip(top, end);
        g.enableScissor(x - 4, top, x + w + 4, end);
        if (result.powdered) {
            y = Ui.paragraph(g, font, Lang.t("Powder counts half as an ingredient; its effect is on the left. Rounding can be off by 1, and "
                    + "the places next to it do not change it here (not confirmed).", "Pulver zählt als Zutat halb, seine Wirkung steht links. "
                    + "Beim Runden kann 1 Punkt fehlen, und Nachbarplätze ändern es hier nicht (nicht belegt)."), x, y + 2, w, Ui.MUTED) + 4;
        } else if (result.ids.isEmpty()) {
            y = Ui.paragraph(g, font, Lang.t("Without ingredients the item has no stats. Click one of the six places on the left.",
                    "Ohne Zutaten hat das Item keine Werte. Klick links auf einen der sechs Plätze."), x, y + 2, w, Ui.MUTED);
        }
        for (Map.Entry<String, int[]> e : result.ids.entrySet()) {
            boolean hover = frame.hover(x, y, w, 12);
            if (hover) {
                g.fill(x - 2, y - 1, x + w + 2, y + 11, Ui.ROW_HOVER);
                frame.tooltip(font, spread(e.getKey(), e.getValue()));
            }
            Ui.text(g, font, Ui.cut(font, Craft.idLine(e.getKey(), e.getValue()), w), x, y + 1, Ui.TEXT);
            y += 12;
        }
        y = Ui.paragraph(g, font, Lang.t("Point at a value to see how likely each roll is. Below half durability the values shrink.",
                "Zeig auf einen Wert: dann steht da, wie wahrscheinlich jeder Wurf ist. Unter halber Haltbarkeit sinken die Werte."),
                x, y + 6, w, Ui.MUTED);
        g.disableScissor();
        frame.noClip();
        scroll = Math.max(0, Math.min(scroll, y + scroll - end));
    }

    /** Wurf-Verteilung als Balken, höchstens zehn Zeilen. */
    private List<String> spread(String id, int[] range) {
        double[] p = Craft.chances(plan, id);
        List<String> out = new ArrayList<>();
        out.add("§e" + Search.label(id));
        double mean = 0;
        for (int i = 0; i < p.length; i++) mean += p[i] * (range[0] + i);
        out.add("§7" + Lang.t("On average ", "Im Schnitt ") + "§f" + String.format(Locale.ROOT, "%.1f", mean) + Search.unit(id));
        int rows = Math.min(10, p.length);
        double most = 0;
        double[] sum = new double[rows];
        for (int i = 0; i < p.length; i++) sum[i * rows / p.length] += p[i];
        for (double v : sum) most = Math.max(most, v);
        for (int i = 0; i < rows; i++) {
            int low = (i * p.length + rows - 1) / rows;
            int high = ((i + 1) * p.length + rows - 1) / rows - 1;
            String span = range[0] + low + (high > low ? ".." + (range[0] + high) : "");
            out.add("§b" + "|".repeat((int) Math.round(24 * sum[i] / most)) + " §f" + span + " §7"
                    + String.format(Locale.ROOT, "%.1f", sum[i] * 100) + "%");
        }
        return out;
    }

    // ------------------------------------------------------------- Zutaten wählen

    private void drawPick(GuiGraphics g, int x, int w) {
        Craft.Recipe r = plan.recipe();
        String filter = stars < 0 ? "0-3 ★" : stars == 4 ? Lang.t("Powder", "Pulver") : stars + " ★";
        Ui.button(g, font, frame, Ui.cut(font, filter, 42), x + w - 52, TOP + 21, stars >= 0, () -> {
            stars = stars >= 4 ? -1 : stars + 1;
            scroll = 0;
        });
        String key = query + "|" + r.skill() + "|" + stars + "|" + r.to();
        if (!key.equals(listKey)) {
            listKey = key;
            found = Search.ingredients(query, r.skill(), stars, r.to());
        }
        Ui.text(g, font, Ui.cut(font, found.size() + Lang.t(" found", " gefunden") + " · " + Lang.t("place ", "Platz ") + (cell + 1), w), x, TOP + 41, Ui.MUTED);
        int top = TOP + 52;
        int rows = Math.max(1, (bottom() - top) / 15);
        scroll = Math.max(0, Math.min(scroll, (found.size() - rows) * 15));
        for (int i = scroll / 15; i < found.size() && i < scroll / 15 + rows; i++) {
            String name = found.get(i);
            EditorData.Ingredient ing = EditorData.ingredients().get(name);
            int cy = top + (i - scroll / 15) * 15;
            boolean hover = frame.hover(x, cy, w, 14);
            Ui.row(g, x, cy, w, 14, starColor(name), Arrays.asList(plan.grid).contains(name), hover);
            String right = "Lv " + ing.level;
            Ui.text(g, font, right, x + w - 4 - font.width(right), cy + 3, Ui.MUTED);
            Ui.text(g, font, Ui.cut(font, name, w - 20 - font.width(right)), x + 6, cy + 3, Ui.TEXT);
            if (hover) frame.tooltip(font, Search.card(name, ing));
            frame.click(x, cy, w, 14, () -> {
                plan.grid[cell] = name;
                // Weiter zum nächsten freien Platz
                for (int k = 1; k < 6; k++) {
                    if (plan.grid[(cell + k) % 6] == null) {
                        cell = (cell + k) % 6;
                        break;
                    }
                }
                result = null;
            });
        }
    }

    // ------------------------------------------------------------- Eigene Rezepte

    private void drawMine(GuiGraphics g, int x, int w) {
        int top = TOP + 24;
        List<Craft.Plan> all = Store.state.crafts;
        if (all.isEmpty()) {
            Ui.paragraph(g, font, Lang.t("Nothing saved yet. Save keeps the recipe here, and gear also shows up in the build editor.",
                    "Noch nichts gespeichert. „Speichern“ legt das Rezept hier ab, Ausrüstung erscheint auch im Build-Editor."),
                    x, top, w, Ui.MUTED);
            return;
        }
        int rows = Math.max(1, (bottom() - top) / 21);
        scroll = Math.max(0, Math.min(scroll, (all.size() - rows) * 21));
        for (int i = scroll / 21; i < all.size() && i < scroll / 21 + rows; i++) {
            Craft.Plan p = all.get(i);
            int cy = top + (i - scroll / 21) * 21;
            boolean hover = frame.hover(x, cy, w, 20);
            Ui.row(g, x, cy, w, 20, Ui.tierColor("crafted"), p.name.equals(plan.name), hover);
            g.renderItem(Ui.slotIcon(p.type), x + 4, cy + 2);
            Ui.text(g, font, Ui.cut(font, p.name, w - 44), x + 24, cy + 2, Ui.TEXT);
            Ui.text(g, font, Ui.cut(font, p.recipe().label(), w - 44), x + 24, cy + 11, Ui.MUTED);
            boolean over = frame.hover(x + w - 16, cy, 16, 20);
            Ui.text(g, font, "×", x + w - 11, cy + 6, over ? Ui.RED : Ui.MUTED);
            if (over) frame.tooltip(font, List.of(Lang.t("Delete (hold Shift)", "Löschen (Umschalt halten)")));
            else if (hover) frame.tooltip(font, card(p));
            frame.click(x, cy, w, 20, () -> {
                plan = p.copy();
                touch();
                go(RESULT);
            });
            frame.click(x + w - 16, cy, 16, 20, () -> {
                if (!McUtils.mc().hasShiftDown()) {
                    say(Lang.t("Hold Shift to delete.", "Zum Löschen Umschalt halten."));
                    return;
                }
                all.remove(p);
                Craft.changed();
            });
        }
    }

    static List<String> card(Craft.Plan p) {
        Craft.Result r = Craft.calc(p);
        List<String> out = new ArrayList<>();
        out.add("§3" + p.label());
        out.addAll(Craft.lines(p, r));
        r.ids.forEach((k, v) -> out.add(Craft.idLine(k, v)));
        return out;
    }

    // ------------------------------------------------------------- XP-Rechner

    private void drawXp(GuiGraphics g, int x, int w) {
        ProfessionType job = Jobs.type(plan.recipe().skill());
        int own = Game.playing() ? Math.max(1, Models.Profession.getLevel(job)) : 1;
        int from = Math.max(1, Math.min(Jobs.MAX - 1, fromLevel == 0 ? own : fromLevel));
        int goal = Game.playing() ? Jobs.goal(job) : 0;
        int to = Math.max(from + 1, Math.min(Jobs.MAX, toLevel == 0 ? goal > from ? goal : from + 5 : toLevel));
        int y = TOP + 24;
        Ui.text(g, font, Ui.cut(font, Jobs.name(job) + " · " + Craft.typeName(plan.type), w), x, y, Ui.GOLD);
        y += 12;
        int bx = x;
        bx += Ui.button(g, font, frame, "-", bx, y, false, () -> fromLevel = Math.max(1, from - step())) + 3;
        Ui.text(g, font, String.valueOf(from), bx, y + 4, Ui.TEXT);
        bx += font.width("000") + 3;
        bx += Ui.button(g, font, frame, "+", bx, y, false, () -> fromLevel = Math.min(Jobs.MAX - 1, from + step())) + 6;
        Ui.text(g, font, "→", bx, y + 4, Ui.MUTED);
        bx += 12;
        bx += Ui.button(g, font, frame, "-", bx, y, false, () -> toLevel = Math.max(from + 1, to - step())) + 3;
        Ui.text(g, font, String.valueOf(to), bx, y + 4, Ui.TEXT);
        bx += font.width("000") + 3;
        bx += Ui.button(g, font, frame, "+", bx, y, false, () -> toLevel = Math.min(Jobs.MAX, to + step())) + 6;
        if (bx + 34 < x + w) {
            Ui.button(g, font, frame, "XP ×" + factor, bx, y, factor > 1, () -> factor = factor % 4 + 1);
            if (frame.hover(bx, y, 40, 15)) {
                frame.tooltip(font, List.of(Lang.t("Profession XP bombs and XP weekends multiply the XP. Choose the total factor.",
                        "Beruf-XP-Bomben und XP-Wochenenden vervielfachen die XP. Wähle den Gesamtfaktor.")));
            }
        }
        y += 19;
        Ui.button(g, font, frame, half ? Lang.t("Half materials: yes", "Halbe Materialien: ja")
                : Lang.t("Half materials: no", "Halbe Materialien: nein"), x, y, half, () -> half = !half);
        if (frame.hover(x, y, 120, 15)) {
            frame.tooltip(font, List.of(Lang.t("A profession speed bomb halves the materials per craft.",
                    "Eine Profession-Speed-Bombe halbiert die Materialien je Herstellung.")));
        }
        String cost = Lang.t("E each", "E je Stück");
        if (w > 260) Ui.text(g, font, cost, x + w - 70 - font.width(cost), TOP + 63, Ui.MUTED);
        if (frame.hover(x + w - 64, TOP + 60, 60, 14)) {
            frame.tooltip(font, List.of(Lang.t("Price of one material in emeralds, for the total cost.",
                    "Preis eines Materials in Emeralds, für die Gesamtkosten.")));
        }
        y += 22;
        int top = y;
        int end = bottom();
        y -= scroll;
        frame.clip(top, end);
        g.enableScissor(x - 4, top, x + w + 4, end);
        double done = Game.playing() && from == own ? Math.max(0, Math.min(1, Models.Profession.getProgress(job) / 100.0)) : 0;
        List<Jobs.Step> steps = Jobs.plan(plan.type, from, done, to, factor);
        Map<String, Long> need = new LinkedHashMap<>();
        long crafts = 0;
        for (Jobs.Step s : steps) {
            Craft.Recipe r = s.recipe();
            Ui.text(g, font, Ui.cut(font, s.count() + "× Lv " + r.from() + "-" + r.to(), w - 70), x, y, Ui.TEXT);
            String xp = EditorScreen.number(r.xp() * (double) factor) + " XP";
            Ui.text(g, font, xp, x + w - font.width(xp), y, Ui.MUTED);
            if (frame.hover(x, y - 1, w, 11)) {
                frame.tooltip(font, List.of("§e" + r.label(), "§f" + r.firstCount() + "× " + r.first(), "§f" + r.secondCount() + "× " + r.second(),
                        "§8" + Lang.t("Click: show this recipe", "Klick: dieses Rezept zeigen")));
            }
            frame.click(x, y - 1, w, 11, () -> {
                plan.from = r.from();
                touch();
            });
            crafts += s.count();
            need.merge(r.first(), s.count() * r.firstCount(), Long::sum);
            need.merge(r.second(), s.count() * r.secondCount(), Long::sum);
            y += 11;
        }
        if (half) need.replaceAll((k, v) -> (v + 1) / 2);
        y += 4;
        Ui.text(g, font, Lang.t("Crafts: ", "Herstellungen: ") + EditorScreen.number(crafts), x, y, Ui.GOLD);
        y += 12;
        long pieces = need.values().stream().mapToLong(Long::longValue).sum();
        for (Map.Entry<String, Long> e : need.entrySet()) {
            Ui.text(g, font, Ui.cut(font, EditorScreen.number(e.getValue()) + "× " + e.getKey(), w), x, y, Ui.TEXT);
            y += 10;
        }
        if (price.trim().matches("\\d{1,9}")) {
            y += 2;
            Ui.text(g, font, Lang.t("Cost: ", "Kosten: ") + Ui.emeralds(pieces * Long.parseLong(price.trim())), x, y, Ui.GREEN);
            y += 11;
        }
        double last = Jobs.lastGain(job);
        if (last > 0) {
            y += 2;
            y = Ui.paragraph(g, font, Lang.t("Your last craft gave ", "Deine letzte Herstellung gab ") + EditorScreen.number(last) + " XP.", x, y, w, Ui.CYAN);
        }
        y = Ui.paragraph(g, font, Lang.t("Base XP from the official recipe data. Ingredients and a small random part change it in game.",
                "Grund-XP aus den offiziellen Rezeptdaten. Zutaten und etwas Zufall ändern sie im Spiel."), x, y + 4, w, Ui.MUTED);
        g.disableScissor();
        frame.noClip();
        scroll = Math.max(0, Math.min(scroll, y + scroll - end));
    }

    // ------------------------------------------------------------- Eingaben

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        setFocused(null);
        return event.button() == 0 && frame.press(event.x(), event.y());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (x < rightX() - 6) sideScroll = Math.max(0, sideScroll + (int) (-dy * 20));
        else scroll = Math.max(0, scroll + (int) (-dy * (page == PICK ? 45 : page == MINE ? 42 : 24)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Store.save();
        McUtils.setScreen(parent);
    }
}
