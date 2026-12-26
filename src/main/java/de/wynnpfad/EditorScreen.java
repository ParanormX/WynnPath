package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Der freie Build-Editor: jedes Teil, Pulver, Skillpunkte, Ability-Baum, Tomes, Aspekte und Boosts selbst
 * wählen; rechts stehen sofort Schaden, Leben und Kosten. Dazu das Nachschlagewerk für Items und Zutaten.
 * Rechnet nur, ändert nichts im Spiel. Copyright (c) 2026 WynnPath.
 */
public final class EditorScreen extends Screen {
    static final int GEAR = 0;
    static final int TREE = 1;
    static final int POINTS = 2;
    static final int BOOKS = 3;
    static final int BOOSTS = 4;
    static final int ITEMS = 5;
    static final int INGREDIENTS = 6;
    private static final int TOP = 70;
    private static final int MAX_SHEETS = 12;
    private static final String LETTERS = "ETWFA";
    private static final int[] ELEMENT_COLORS = {0xFF3FAF46, 0xFFF0D94B, 0xFF58C7F0, 0xFFF06A4F, 0xFFE8E8F0};
    private static final String[] SLOT_FILTER = {"", "weapon", "helmet", "chestplate", "leggings", "boots", "ring",
            "bracelet", "necklace"};
    private static final String[] TIERS = {"", "normal", "unique", "rare", "legendary", "fabled", "mythic", "set", "crafted"};
    private static final String[] JOBS = {"", "weaponsmithing", "woodworking", "armouring", "tailoring", "jeweling",
            "cooking", "alchemism", "scribing"};

    private final Screen parent;
    private final Ui.Frame frame = new Ui.Frame();
    private int page = GEAR;
    private int scroll;
    private int sideScroll;
    /** Platz, für den gerade ein Item gesucht wird, sonst -1. */
    private int pick = -1;
    /** Tome-Platz, für den gerade gewählt wird, sonst -1. */
    private int pickTome = -1;
    private int powderElement = 1;
    private int powderTier = 7;
    /** Angriff, für den freie Skillpunkte verteilt werden. */
    private String focus;

    private String query = "";
    private String slotFilter = "";
    private String tierFilter = "";
    private boolean myLevel = true;
    private boolean majorOnly;
    private String jobFilter = "";
    private int stars = -1;
    private String listKey = "";
    private List<Data.Item> items = List.of();
    private List<String> ingredients = List.of();

    private Damage.Result result;
    private String notice = "";
    private long noticeAt;

    public EditorScreen(Screen parent) {
        this(parent, GEAR);
    }

    EditorScreen(Screen parent, int page) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        this.page = page;
    }

    // ------------------------------------------------------------- Arbeitsflächen

    static Sheet sheet() {
        List<Sheet> all = Store.state.sheets;
        if (all.isEmpty()) {
            Sheet s = new Sheet();
            if (Game.playing()) {
                s.level = Math.max(1, Math.min(Sheet.maxLevel(), Game.level()));
                s.cls = Data.trees.containsKey(Game.cls()) ? Game.cls() : s.cls;
            }
            all.add(s);
        }
        Store.state.sheet = Math.max(0, Math.min(all.size() - 1, Store.state.sheet));
        return all.get(Store.state.sheet).fix();
    }

    /** Neue Arbeitsfläche anlegen und öffnen; false, wenn schon alle belegt sind. */
    static boolean add(Sheet s) {
        List<Sheet> all = Store.state.sheets;
        // Eine unberührte leere Fläche wird ersetzt statt liegen gelassen
        if (all.size() == 1 && all.get(0).name.isBlank() && Arrays.stream(all.get(0).gear).allMatch(java.util.Objects::isNull) && all.get(0).tree.isEmpty()) all.clear();
        if (all.size() >= MAX_SHEETS) return false;
        all.add(s.fix());
        Store.state.sheet = all.size() - 1;
        Store.changed();
        return true;
    }

    private void open(Sheet s) {
        if (!add(s)) {
            say(Lang.t("All " + MAX_SHEETS + " tabs are in use. Close one first.",
                    "Alle " + MAX_SHEETS + " Reiter sind belegt. Schließe erst einen."));
            return;
        }
        switched();
    }

    private void switched() {
        result = null;
        focus = null;
        pick = -1;
        pickTome = -1;
        scroll = 0;
        Store.changed();
        rebuildWidgets();
    }

    private void touch() {
        result = null;
        Store.changed();
    }

    private void go(int to) {
        page = to;
        scroll = 0;
        pickTome = -1;
        if (to != ITEMS) pick = -1;
        rebuildWidgets();
    }

    private void say(String text) {
        notice = text;
        noticeAt = System.currentTimeMillis();
    }

    // ------------------------------------------------------------- Aufbau

    private int sideW() {
        return Math.max(150, Math.min(230, width * 2 / 5));
    }

    private int left() {
        return 12;
    }

    private int contentW() {
        return width - sideW() - 30;
    }

    private int bottom() {
        return height - 10;
    }

    @Override
    protected void init() {
        int nameX = 30;
        EditBox name = new EditBox(font, nameX, 7, Math.max(70, Math.min(150, width / 4)), 14, Component.literal("name"));
        name.setMaxLength(40);
        name.setHint(Component.literal(Lang.t("Name of this build", "Name dieses Builds")));
        name.setValue(sheet().name);
        name.setResponder(v -> {
            sheet().name = v;
            Store.changed();
        });
        addRenderableWidget(name);
        if (page == ITEMS || page == INGREDIENTS) {
            EditBox box = new EditBox(font, left(), TOP + 4, contentW() - 4, 14, Component.literal("search"));
            box.setMaxLength(120);
            box.setHint(Component.literal(Lang.t("e.g. mana regen > 5, thunder damage",
                    "z. B. mana regen > 5, thunder damage")));
            box.setValue(query);
            box.setResponder(v -> {
                query = v;
                scroll = 0;
            });
            addRenderableWidget(box);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        // eigener Hintergrund in extractRenderState
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        frame.start(g.mouseX(), g.mouseY());
        g.fillGradient(0, 0, width, height, 0xF00D0C11, 0xF018151D);
        Sheet s = sheet();
        if (result == null) result = Damage.calc(s, focus);
        drawHead(g, s);
        drawTabs(g, s);
        int x = left();
        int w = contentW();
        Ui.panel(g, 6, TOP - 2, w + 12, bottom() - TOP + 6);
        switch (page) {
            case GEAR -> drawGear(g, s, x, w);
            case TREE -> drawTree(g, s, x, w);
            case POINTS -> drawPoints(g, s, x, w);
            case BOOKS -> drawBooks(g, s, x, w);
            case BOOSTS -> drawBoosts(g, s, x, w);
            case ITEMS -> drawItems(g, s, x, w);
            default -> drawIngredients(g, s, x, w);
        }
        drawResult(g, s, width - sideW() - 6, TOP - 2, sideW());
        super.extractRenderState(g);
        frame.drawTooltip(g, font);
    }

    private void drawHead(GuiGraphicsExtractor g, Sheet s) {
        Ui.panel(g, 0, 0, width, 27);
        Ui.slot(g, 5, 4, 20, 0);
        g.item(Ui.icon("anvil"), 7, 6);
        int right = width - 6;
        String[] labels = {Lang.t("Back", "Zurück"), Lang.t("Save to my builds", "Zu meinen Builds"),
                Lang.t("Paste", "Einfügen"), Lang.t("Copy", "Kopieren"), "Chat"};
        String[] tips = {null, Lang.t("Adds it to the build list, where you can follow it.",
                "Legt ihn in die Build-Liste, dort kannst du ihm folgen."),
                Lang.t("Opens a build from copied text: a WynnPath build or an item list, one item per line.",
                        "Öffnet einen Build aus kopiertem Text: einen WynnPath-Build oder eine Item-Liste, ein Item je Zeile."),
                Lang.t("Copies this build as text, to share or keep.",
                        "Kopiert diesen Build als Text, zum Teilen oder Aufheben."),
                Lang.t("Copies a short code for the chat. Others with WynnPath right-click it to open the build.",
                        "Kopiert einen kurzen Code für den Chat. Andere mit WynnPath öffnen den Build per Rechtsklick darauf.")};
        Runnable[] actions = {this::onClose, () -> toBuilds(s), this::paste, () -> {
            McUtils.mc().keyboardHandler.setClipboard(s.toText());
            say(Lang.t("Copied.", "Kopiert."));
        }, () -> {
            McUtils.mc().keyboardHandler.setClipboard(s.toCode());
            say(Lang.t("Copied.", "Kopiert."));
        }};
        int limit = 36 + Math.max(70, Math.min(150, width / 4));
        for (int i = 0; i < labels.length; i++) {
            int w = font.width(labels[i]) + 14;
            if (right - w < limit) break;
            right -= w;
            Ui.button(g, font, frame, labels[i], right, 6, false, actions[i]);
            if (tips[i] != null && frame.hover(right, 6, w, 15)) frame.tooltip(font, List.of(tips[i]));
            right -= 4;
        }
        if (System.currentTimeMillis() - noticeAt < 4000 && right > limit + 20) {
            Ui.text(g, font, Ui.cut(font, notice, right - limit - 6), limit + 2, 10, Ui.GOLD);
        }
    }

    private void toBuilds(Sheet s) {
        if (s.gear[0] == null) {
            say(Lang.t("Pick a weapon first.", "Wähle zuerst eine Waffe."));
            return;
        }
        if (Craft.item(s.gear[0]) != null) {
            say(Lang.t("The build list needs a normal weapon.", "Die Build-Liste braucht eine normale Waffe."));
            return;
        }
        Data.Build b = s.toBuild();
        Store.state.imported.add(b);
        Data.addBuild(b);
        Store.changed();
        Store.save();
        say(Arrays.stream(s.gear).anyMatch(n -> Craft.item(n) != null)
                ? Lang.t("Saved without the crafted pieces", "Gespeichert, ohne die gecrafteten Teile")
                : Lang.t("Saved: Builds, filter Mine", "Gespeichert: Builds, Filter Eigene"));
    }

    private void paste() {
        String text = McUtils.mc().keyboardHandler.getClipboard();
        Sheet s = Sheet.fromCode(text);
        if (s == null) s = Sheet.fromText(text);
        if (s == null) say(Lang.t("No build in the clipboard.", "Kein Build in der Zwischenablage."));
        else open(s);
    }

    /** Zwei Zeilen: Arbeitsflächen, dann Seiten mit Level und Klasse. */
    private void drawTabs(GuiGraphicsExtractor g, Sheet s) {
        List<Sheet> all = Store.state.sheets;
        int x = 6;
        int plus = font.width("+") + 14;
        String mine = Lang.t("+ My character", "+ Mein Charakter");
        int limit = width - 12 - plus - (Game.playing() ? font.width(mine) + 18 : 0);
        int each = Math.max(34, Math.min(110, (limit - x) / Math.max(1, all.size()) - 3));
        for (int i = 0; i < all.size(); i++) {
            boolean on = i == Store.state.sheet;
            int n = i;
            boolean hover = frame.hover(x, 31, each, 14);
            Ui.row(g, x, 31, each, 14, Ui.EDGE, on, hover);
            Ui.text(g, font, Ui.cut(font, all.get(i).label(), each - (on ? 18 : 8)), x + 5, 34, on ? Ui.ON_TEXT : Ui.TEXT);
            if (hover) frame.tooltip(font, List.of(all.get(i).label()));
            frame.click(x, 31, each, 14, () -> {
                Store.state.sheet = n;
                switched();
            });
            if (on) {
                Ui.text(g, font, "×", x + each - 10, 34, frame.hover(x + each - 12, 31, 12, 14) ? Ui.RED : Ui.MUTED);
                frame.click(x + each - 12, 31, 12, 14, () -> close(n));
            }
            x += each + 3;
        }
        x += 2 + Ui.button(g, font, frame, "+", x, 31, false, () -> {
            Sheet fresh = new Sheet();
            fresh.cls = s.cls;
            fresh.level = s.level;
            open(fresh);
        });
        if (Game.playing()) Ui.button(g, font, frame, mine, x + 3, 31, false, () -> open(mine()));

        String[] pages = {Lang.t("Gear", "Ausrüstung"), Lang.t("Tree", "Baum"), Lang.t("Points", "Punkte"),
                Lang.t("Tomes & aspects", "Tomes & Aspekte"), "Boosts", Lang.t("Find items", "Items suchen"),
                Lang.t("Ingredients", "Zutaten"), "Crafting"};
        x = 6;
        for (int i = 0; i < pages.length; i++) {
            int n = i;
            // Zu schmal für alle: Namen kürzen statt aus dem Bild laufen
            int room = (width - 118) / pages.length - 17;
            String label = font.width(String.join("", pages)) + pages.length * 17 > width - 118
                    ? Ui.cut(font, pages[i], room) : pages[i];
            int w = Ui.button(g, font, frame, label, x, 49, page == i, () -> {
                if (n > INGREDIENTS) McUtils.setScreen(new CraftScreen(this, CraftScreen.RESULT));
                else go(n);
            });
            if (!label.equals(pages[i]) && frame.hover(x, 49, w, 15)) frame.tooltip(font, List.of(pages[i]));
            x += w + 3;
        }
        // Level
        int lx = width - 6;
        lx -= 21;
        Ui.button(g, font, frame, "+", lx, 49, false, () -> level(s, step()));
        String lv = "Lv " + s.level;
        lx -= font.width("Lv 000") + 6;
        Ui.text(g, font, lv, lx + (font.width("Lv 000") + 4 - font.width(lv)) / 2, 53, Ui.GOLD);
        lx -= font.width("-") + 16;
        Ui.button(g, font, frame, "-", lx, 49, false, () -> level(s, -step()));
        if (frame.hover(lx, 49, width - 6 - lx, 15)) {
            frame.tooltip(font, List.of(Lang.t("Level of this build. Hold Shift for steps of 10.",
                    "Level dieses Builds. Mit Umschalt in Zehnerschritten.")));
        }
    }

    private static int step() {
        return McUtils.mc().hasShiftDown() ? 10 : 1;
    }

    private void level(Sheet s, int by) {
        s.level = Math.max(1, Math.min(Sheet.maxLevel(), s.level + by));
        touch();
    }

    private void close(int n) {
        Store.state.sheets.remove(n);
        if (Store.state.sheet >= n) Store.state.sheet = Math.max(0, Store.state.sheet - 1);
        switched();
    }

    /** Eigener Charakter: getragene Teile, Level und gelesener Ability-Baum. */
    private static Sheet mine() {
        Sheet s = new Sheet();
        s.name = Lang.t("My character", "Mein Charakter");
        s.cls = Data.trees.containsKey(Game.cls()) ? Game.cls() : s.cls;
        s.level = Game.level();
        for (String name : Game.wornGear()) {
            Data.Item item = Data.item(name);
            int slot = item == null ? -1 : s.freeSlot(item);
            if (slot >= 0) s.put(slot, name);
        }
        s.tree = new ArrayList<>(Game.unlockedAbilities());
        return s;
    }

    // ------------------------------------------------------------- Ausrüstung

    private void drawGear(GuiGraphicsExtractor g, Sheet s, int x, int w) {
        int top = TOP + 4;
        int bar = bottom() - 20;
        int cy = top - scroll;
        frame.clip(top, bar);
        g.enableScissor(6, top, x + w + 6, bar);
        for (int i = 0; i < s.gear.length; i++) {
            int slot = i;
            String name = s.gear[i];
            Data.Item item = name == null ? null : Data.item(name);
            boolean hover = frame.hover(x, cy, w, 23);
            Ui.row(g, x, cy, w, 23, item == null ? Ui.EDGE : Ui.tierColor(item.tier), false, hover);
            g.item(item == null ? Ui.slotIcon(i == 0 ? weaponOf(s.cls) : Optimizer.SLOTS[i]) : Game.gearIcon(name), x + 5, cy + 3);
            String kind = i == 0 ? Lang.t("Weapon", "Waffe") : Ui.slotName(Optimizer.SLOTS[i]);
            int powderW = item == null ? 0 : item.powder * 13;
            int textW = w - 50 - powderW;
            if (item == null) {
                Ui.text(g, font, kind, x + 26, cy + 3, Ui.MUTED);
                Ui.text(g, font, Ui.cut(font, Lang.t("Click to choose", "Klick zum Auswählen"), textW), x + 26, cy + 12, Ui.MUTED);
            } else {
                Ui.text(g, font, Ui.cut(font, name, textW), x + 26, cy + 3, Ui.tierColor(item.tier));
                Ui.text(g, font, Ui.cut(font, kind + " · Lv " + item.level, textW), x + 26, cy + 12,
                        item.level > s.level ? Ui.RED : Ui.MUTED);
                if (hover) frame.tooltip(font, Search.card(item));
            }
            frame.click(x, cy, w, 23, () -> {
                pick = slot;
                query = "";
                slotFilter = slot == 0 ? "weapon" : Optimizer.SLOTS[slot];
                page = ITEMS;
                scroll = 0;
                rebuildWidgets();
            });
            if (item != null) {
                List<int[]> on = Sheet.powderList(s.powders[i]);
                int px = x + w - 20 - powderW;
                for (int k = 0; k < item.powder; k++) {
                    int index = k;
                    boolean full = k < on.size();
                    Ui.slot(g, px, cy + 5, 12, 0);
                    if (full) {
                        int[] p = on.get(k);
                        g.fill(px + 1, cy + 6, px + 11, cy + 16, ELEMENT_COLORS[p[0] - 1]);
                        String t = String.valueOf(p[1]);
                        g.text(font, t, px + 6 - font.width(t) / 2, cy + 7, 0xFF000000, false);
                    }
                    if (frame.hover(px, cy + 5, 12, 12)) {
                        frame.tooltip(font, List.of(full
                                ? Lang.t("Powder: ", "Pulver: ") + Ui.elementName(Planner.ELEMENTS[on.get(k)[0] - 1]) + " "
                                + on.get(k)[1] + Lang.t(" (click: remove)", " (Klick: entfernen)")
                                : Lang.t("Empty powder slot. Click: use the powder chosen below.",
                                "Leerer Pulverplatz. Klick: unten gewähltes Pulver einsetzen.")));
                    }
                    frame.click(px, cy + 5, 12, 12, () -> {
                        if (full) s.removePowder(slot, index);
                        else s.addPowder(slot, powderElement, powderTier);
                        touch();
                    });
                    px += 13;
                }
                Ui.text(g, font, "×", x + w - 12, cy + 7, frame.hover(x + w - 16, cy, 16, 23) ? Ui.RED : Ui.MUTED);
                frame.click(x + w - 16, cy, 16, 23, () -> {
                    s.put(slot, null);
                    touch();
                });
            }
            cy += 25;
        }
        g.disableScissor();
        frame.noClip();
        limitScroll(cy + scroll - top, bar - top);

        // Pulver-Auswahl
        int bx = x;
        Ui.text(g, font, Lang.t("Powder", "Pulver"), bx, bar + 6, Ui.MUTED);
        bx += font.width(Lang.t("Powder", "Pulver")) + 6;
        for (int e = 1; e <= 5; e++) {
            int element = e;
            boolean on = powderElement == e;
            Ui.slot(g, bx, bar + 3, 14, on ? 0xFFFFFFFF : 0);
            g.fill(bx + 1, bar + 4, bx + 13, bar + 16, Ui.alpha(ELEMENT_COLORS[e - 1], on ? 0xFF : 0x70));
            String t = LETTERS.substring(e - 1, e);
            g.text(font, t, bx + 7 - font.width(t) / 2, bar + 6, 0xFF000000, false);
            if (frame.hover(bx, bar + 3, 14, 14)) frame.tooltip(font, List.of(Ui.elementName(Planner.ELEMENTS[e - 1])));
            frame.click(bx, bar + 3, 14, 14, () -> powderElement = element);
            bx += 16;
        }
        bx += 4;
        bx += Ui.button(g, font, frame, "-", bx, bar + 2, false, () -> powderTier = Math.max(1, powderTier - 1)) + 4;
        Ui.text(g, font, String.valueOf(powderTier), bx, bar + 6, Ui.GOLD);
        bx += 10;
        Ui.button(g, font, frame, "+", bx, bar + 2, false, () -> powderTier = Math.min(7, powderTier + 1));
    }

    private static String weaponOf(String cls) {
        return switch (cls) {
            case "warrior" -> "spear";
            case "mage" -> "wand";
            case "assassin" -> "dagger";
            case "shaman" -> "relik";
            default -> "bow";
        };
    }

    private void limitScroll(int content, int view) {
        scroll = Math.max(0, Math.min(scroll, content - view));
    }

    // ------------------------------------------------------------- Ability-Baum

    /** Reiht Knöpfe auf und bricht um; gibt {x, y} der nächsten freien Stelle zurück. */
    private int[] flow(GuiGraphicsExtractor g, int[] at, int x, int w, String label, boolean active, Runnable action) {
        int need = font.width(label) + 14;
        if (at[0] > x && at[0] + need > x + w) {
            at[0] = x;
            at[1] += 18;
        }
        Ui.button(g, font, frame, label, at[0], at[1], active, action);
        at[0] += need + 4;
        return at;
    }

    private void drawTree(GuiGraphicsExtractor g, Sheet s, int x, int w) {
        int[] at = {x, TOP + 4};
        if (s.gear[0] == null) {
            for (String c : List.of("archer", "warrior", "mage", "assassin", "shaman")) {
                flow(g, at, x, w, Data.classes.get(c).name(), s.cls.equals(c), () -> {
                    s.setClass(c);
                    touch();
                });
            }
            at[0] = x;
            at[1] += 18;
        }
        String points = s.spent() + " / " + Planner.abilityPoints(s.level) + " AP";
        Ui.text(g, font, points, at[0], at[1] + 4, s.spent() > Planner.abilityPoints(s.level) ? Ui.RED : Ui.GOLD);
        at[0] += font.width(points) + 8;
        if (Game.playing() && s.cls.equals(Game.cls())) {
            flow(g, at, x, w, Lang.t("My tree", "Mein Baum"), false, () -> {
                s.tree = Sheet.valid(s.cls, Game.unlockedAbilities());
                touch();
            });
        }
        flow(g, at, x, w, Lang.t("Save tree", "Baum speichern"), false, () -> saveTree(s.cls, s.tree, s.label()));
        flow(g, at, x, w, Lang.t("Clear", "Leeren"), false, () -> {
            s.tree.clear();
            touch();
        });
        List<Store.SavedTree> saved = Store.state.trees;
        for (int i = 0; i < saved.size(); i++) {
            Store.SavedTree t = saved.get(i);
            if (!t.cls.equals(s.cls)) continue;
            String label = Ui.cut(font, t.name, 90) + "  ×";
            int need = font.width(label) + 14;
            flow(g, at, x, w, label, false, () -> {
                s.tree = Sheet.valid(s.cls, t.nodes);
                touch();
            });
            int bx = at[0] - 4 - need;
            if (frame.hover(bx, at[1], need, 15)) {
                frame.tooltip(font, List.of("§e" + t.name, Lang.t("Click: use this tree. ×: delete it.",
                        "Klick: diesen Baum nehmen. ×: löschen.")));
            }
            frame.click(at[0] - 4 - 14, at[1], 14, 15, () -> {
                saved.remove(t);
                Store.changed();
            });
        }
        int top = at[1] + 20;
        int bottom = bottom();
        frame.clip(top, bottom);
        g.enableScissor(6, top, x + w + 6, bottom);
        TreeView.draw(g, font, frame, x + Math.max(0, (w - TreeView.WIDTH) / 2), top + 2 - scroll, top, bottom, s.cls,
                s.tree, n -> s.blocked(n) == null, n -> {
                    if (s.tree.contains(n)) return Lang.t("§7Click: take it back", "§7Klick: zurücknehmen");
                    String why = s.blocked(n);
                    return why == null ? Lang.t("§aClick: unlock", "§aKlick: freischalten") : "§c" + why;
                }, n -> {
                    if (s.toggle(n)) touch();
                });
        g.disableScissor();
        frame.noClip();
        limitScroll(TreeView.height(s.cls), bottom - top);
    }

    /** Einen Baum unter einem Namen merken; gleicher Name derselben Klasse wird ersetzt. */
    static void saveTree(String cls, List<String> nodes, String name) {
        if (nodes.isEmpty()) return;
        Store.state.trees.removeIf(t -> t.cls.equals(cls) && t.name.equals(name));
        Store.SavedTree t = new Store.SavedTree();
        t.cls = cls;
        t.name = name;
        t.nodes = new ArrayList<>(nodes);
        Store.state.trees.add(t);
        Store.changed();
        Store.save();
    }

    // ------------------------------------------------------------- Skillpunkte

    private void drawPoints(GuiGraphicsExtractor g, Sheet s, int x, int w) {
        int cy = TOP + 6;
        int used = Arrays.stream(result.assigned()).sum();
        Ui.text(g, font, used + " / " + result.budget() + Lang.t(" points", " Punkte"), x, cy + 4,
                used > result.budget() ? Ui.RED : Ui.GOLD);
        String auto = Lang.t("Distribute for me", "Selbst verteilen lassen");
        int bw = font.width(auto) + 14;
        Ui.button(g, font, frame, auto, x + w - bw, cy, s.skills == null, () -> {
            s.skills = s.skills == null ? result.assigned().clone() : null;
            touch();
        });
        cy += 22;
        String[] names = Lang.de() ? Planner.SKILLS_DE : Planner.SKILLS;
        for (int a = 0; a < 5; a++) {
            int skill = a;
            int now = result.assigned()[a];
            Ui.row(g, x, cy, w, 26, ELEMENT_COLORS[a], false, false);
            Ui.text(g, font, Ui.cut(font, names[a], w - 120), x + 8, cy + 4, Ui.TEXT);
            String sum = Lang.t("total ", "gesamt ") + result.total()[a] + " · "
                    + Math.round(100 * Judge.skillPercent(result.total()[a])) + "%";
            Ui.text(g, font, Ui.cut(font, sum, w - 120), x + 8, cy + 14, Ui.MUTED);
            int bx = x + w - 108;
            bx += Ui.button(g, font, frame, "-", bx, cy + 5, false, () -> skill(s, skill, -step())) + 4;
            String text = String.valueOf(now);
            boolean low = result.need() != null && now < result.need()[a];
            Ui.text(g, font, text, bx + 12 - font.width(text) / 2, cy + 9, low ? Ui.RED : Ui.GOLD);
            bx += 28;
            Ui.button(g, font, frame, "+", bx, cy + 5, false, () -> skill(s, skill, step()));
            if (result.need() != null) {
                Ui.text(g, font, "≥" + result.need()[a], bx + 24, cy + 9, Ui.MUTED);
            }
            cy += 29;
        }
        cy += 2;
        String hint = s.skills == null
                ? Lang.t("First what your gear needs, then where the attack marked on the right gains most. "
                        + "Click an attack to change the target.", "Erst was die Teile brauchen, dann dorthin, wo der rechts "
                        + "markierte Angriff am meisten gewinnt. Klick auf einen Angriff ändert das Ziel.")
                : Lang.t("Set by hand. Hold Shift for steps of 10. ≥ is what your gear needs.",
                "Von Hand gesetzt. Mit Umschalt in Zehnerschritten. ≥ brauchen deine Teile.");
        Ui.paragraph(g, font, hint, x, cy, w, Ui.MUTED);
    }

    private void skill(Sheet s, int a, int by) {
        if (s.skills == null) s.skills = result.assigned().clone();
        s.skills[a] = Math.max(0, Math.min(100, s.skills[a] + by));
        touch();
    }

    // ------------------------------------------------------------- Tomes und Aspekte

    private void drawBooks(GuiGraphicsExtractor g, Sheet s, int x, int w) {
        int top = TOP + 4;
        int bottom = bottom();
        int cy = top - scroll;
        frame.clip(top, bottom);
        g.enableScissor(6, top, x + w + 6, bottom);
        if (pickTome >= 0) {
            String sub = Sheet.TOME_SLOTS[pickTome];
            Ui.button(g, font, frame, "◀ " + Lang.t("Back", "Zurück"), x, cy, false, () -> {
                pickTome = -1;
                scroll = 0;
            });
            cy += 20;
            for (var e : tomes(sub)) {
                String name = e.getKey();
                int color = e.getValue().level > s.level ? Ui.MUTED : Ui.TEXT;
                boolean hover = frame.hover(x, cy, w, 14);
                Ui.row(g, x, cy, w, 14, Ui.EDGE, name.equals(s.tomes[pickTome]), hover);
                String lv = "Lv " + e.getValue().level;
                Ui.text(g, font, Ui.cut(font, name, w - 20 - font.width(lv)), x + 6, cy + 3, color);
                Ui.text(g, font, lv, x + w - 4 - font.width(lv), cy + 3, color);
                if (hover) frame.tooltip(font, tomeLines(name));
                frame.click(x, cy, w, 14, () -> {
                    s.tomes[pickTome] = name;
                    pickTome = -1;
                    scroll = 0;
                    touch();
                });
                cy += 16;
            }
        } else {
            Ui.text(g, font, "Tomes", x, cy, Ui.GOLD);
            cy += 12;
            for (int i = 0; i < Sheet.TOME_SLOTS.length; i++) {
                int slot = i;
                Data.Tome shape = new Data.Tome();
                shape.sub = Sheet.TOME_SLOTS[i];
                boolean hover = frame.hover(x, cy, w, 14);
                Ui.row(g, x, cy, w, 14, Ui.EDGE, false, hover);
                String text = s.tomes[i] == null ? shape.kind() : s.tomes[i];
                Ui.text(g, font, Ui.cut(font, text, w - 24), x + 6, cy + 3, s.tomes[i] == null ? Ui.MUTED : Ui.CYAN);
                if (hover && s.tomes[i] != null) frame.tooltip(font, tomeLines(s.tomes[i]));
                frame.click(x, cy, w, 14, () -> {
                    pickTome = slot;
                    scroll = 0;
                });
                if (s.tomes[i] != null) {
                    Ui.text(g, font, "×", x + w - 12, cy + 3, Ui.MUTED);
                    frame.click(x + w - 16, cy, 16, 14, () -> {
                        s.tomes[slot] = null;
                        touch();
                    });
                }
                cy += 16;
            }
            cy += 6;
            Ui.text(g, font, Lang.t("Aspects", "Aspekte") + " " + s.aspects.size() + " / " + s.aspectSlots(), x, cy, Ui.GOLD);
            cy += 12;
            cy = Ui.paragraph(g, font, Lang.t("Click: next tier, then off. Aspects are shown, but not part of the damage "
                    + "numbers.", "Klick: nächste Stufe, danach aus. Aspekte werden gezeigt, zählen aber nicht in die "
                    + "Schadenszahlen."), x, cy, w, Ui.MUTED) + 4;
            for (EditorData.Aspect a : EditorData.get().aspects.get(s.cls)) {
                Integer tier = s.aspects.get(a.name);
                boolean hover = frame.hover(x, cy, w, 14);
                Ui.row(g, x, cy, w, 14, Ui.tierColor(a.rarity), tier != null, hover);
                String right = tier == null ? "" : Lang.t("Tier ", "Stufe ") + tier + "/" + a.need.length;
                Ui.text(g, font, Ui.cut(font, a.name, w - 20 - font.width(right)), x + 6, cy + 3, Ui.tierColor(a.rarity));
                Ui.text(g, font, right, x + w - 4 - font.width(right), cy + 3, Ui.ON_TEXT);
                if (hover) {
                    List<String> tip = new ArrayList<>();
                    tip.add("§e" + a.name);
                    for (int i = 0; i < a.text.size(); i++) {
                        boolean on = tier != null && tier == i + 1;
                        tip.add((on ? "§a" : "§7") + Lang.t("Tier ", "Stufe ") + (i + 1) + " (" + a.need[i] + "): "
                                + (on ? "§f" : "§7") + a.text.get(i).replaceAll("\\s+", " "));
                    }
                    frame.tooltip(font, tip);
                }
                frame.click(x, cy, w, 14, () -> {
                    String why = s.cycleAspect(a.name);
                    if (why != null) say(why);
                    touch();
                });
                cy += 16;
            }
        }
        g.disableScissor();
        frame.noClip();
        limitScroll(cy + scroll - top, bottom - top);
    }

    private static final Map<String, List<Map.Entry<String, Data.Tome>>> TOMES = new java.util.HashMap<>();

    private static List<Map.Entry<String, Data.Tome>> tomes(String sub) {
        return TOMES.computeIfAbsent(sub, k -> Data.tomes.entrySet().stream().filter(e -> e.getValue().sub.equals(k))
                .sorted(java.util.Comparator.<Map.Entry<String, Data.Tome>>comparingInt(e -> -e.getValue().level)
                        .thenComparing(Map.Entry::getKey)).toList());
    }

    private static List<String> tomeLines(String name) {
        List<String> out = new ArrayList<>();
        out.add("§e" + name);
        out.add("§7Lv " + Data.tomes.get(name).level + Lang.t(" · average roll", " · mittlerer Wurf"));
        EditorData.get().tomeIds.getOrDefault(name, Map.of()).forEach((k, v) -> out.add(Search.line(k, v)));
        return out;
    }

    // ------------------------------------------------------------- Boosts

    private void drawBoosts(GuiGraphicsExtractor g, Sheet s, int x, int w) {
        int top = TOP + 4;
        int bottom = bottom();
        int cy = top - scroll;
        frame.clip(top, bottom);
        g.enableScissor(6, top, x + w + 6, bottom);
        cy = Ui.paragraph(g, font, Lang.t("Switch on what is active in the fight. Strength boosts do not add up, the "
                + "highest counts.", "Schalte ein, was im Kampf aktiv ist. Stärke-Boosts addieren sich nicht, der höchste "
                + "zählt."), x, cy, w, Ui.MUTED) + 4;
        for (EditorData.Boost b : Damage.boosts(s)) {
            boolean on = s.boosts.contains(b.name);
            boolean hover = frame.hover(x, cy, w, 15);
            Ui.row(g, x, cy, w, 15, Ui.EDGE, on, hover);
            String value = (b.value > 0 ? "+" : "") + b.value + "%";
            Ui.text(g, font, Ui.cut(font, (on ? "✔ " : "") + b.label(), w - 16 - font.width(value)), x + 6, cy + 4,
                    on ? Ui.ON_TEXT : Ui.TEXT);
            Ui.text(g, font, value, x + w - 4 - font.width(value), cy + 4, Ui.GOLD);
            if (hover) {
                String what = switch (b.kind) {
                    case "strength" -> Lang.t("Adds to your Strength bonus.", "Kommt zum Stärke-Bonus dazu.");
                    case "vuln" -> Lang.t("The enemy takes more damage.", "Der Gegner nimmt mehr Schaden.");
                    default -> Lang.t("Multiplies the damage.", "Wird mit dem Schaden malgenommen.");
                };
                List<String> tip = new ArrayList<>(List.of("§e" + b.label(), "§f" + what));
                if (!b.on.isEmpty()) {
                    tip.add("§7" + Lang.t("Only for: ", "Nur für: ") + (b.on.equals("main")
                            ? Lang.t("Main attack", "Normalangriff") : b.on.replace("|", ", ")));
                }
                frame.tooltip(font, tip);
            }
            frame.click(x, cy, w, 15, () -> {
                if (!s.boosts.remove(b.name)) s.boosts.add(b.name);
                touch();
            });
            cy += 17;
        }
        g.disableScissor();
        frame.noClip();
        limitScroll(cy + scroll - top, bottom - top);
    }

    // ------------------------------------------------------------- Nachschlagewerk

    private static String next(String[] all, String now) {
        return all[(Arrays.asList(all).indexOf(now) + 1) % all.length];
    }

    private void drawItems(GuiGraphicsExtractor g, Sheet s, int x, int w) {
        int[] at = {x, TOP + 22};
        if (pick < 0) {
            flow(g, at, x, w, slotFilter.isEmpty() ? Lang.t("All types", "Alle Arten") : slotFilter.equals("weapon")
                    ? Lang.t("Weapon", "Waffe") : Ui.slotName(slotFilter), !slotFilter.isEmpty(), () -> {
                slotFilter = next(SLOT_FILTER, slotFilter);
                scroll = 0;
            });
        }
        flow(g, at, x, w, tierFilter.isEmpty() ? Lang.t("All rarities", "Alle Seltenheiten") : tierFilter,
                !tierFilter.isEmpty(), () -> {
                    tierFilter = next(TIERS, tierFilter);
                    scroll = 0;
                });
        flow(g, at, x, w, Lang.t("Up to Lv ", "Bis Lv ") + s.level, myLevel, () -> {
            myLevel = !myLevel;
            scroll = 0;
        });
        flow(g, at, x, w, "Major-ID", majorOnly, () -> {
            majorOnly = !majorOnly;
            scroll = 0;
        });
        String key = "i|" + Store.state.crafts.size() + "|" + query + "|" + slotFilter + "|" + tierFilter + "|" + (myLevel ? s.level : 0) + "|" + majorOnly + "|"
                + (pick == 0 ? s.cls + s.tree.isEmpty() : "");
        if (!key.equals(listKey)) {
            listKey = key;
            // Mit gewähltem Baum nur Waffen der Klasse, sonst wäre der Baum weg
            String slot = pick == 0 && !s.tree.isEmpty() ? weaponOf(s.cls) : slotFilter;
            items = Search.items(query, slot, tierFilter, myLevel ? s.level : 999, majorOnly);
        }
        int top = listHead(g, x, w, at[1] + 19, items.size());
        int rows = Math.max(1, (bottom() - top) / 15);
        scroll = Math.max(0, Math.min(scroll, (items.size() - rows) * 15));
        for (int i = scroll / 15; i < items.size() && i < scroll / 15 + rows; i++) {
            Data.Item item = items.get(i);
            int cy = top + (i - scroll / 15) * 15;
            boolean hover = frame.hover(x, cy, w, 14);
            Ui.row(g, x, cy, w, 14, Ui.tierColor(item.tier), Arrays.asList(s.gear).contains(item.name), hover);
            String right = "Lv " + item.level;
            Ui.text(g, font, right, x + w - 4 - font.width(right), cy + 3, Ui.MUTED);
            Ui.text(g, font, Ui.cut(font, item.name, w - 20 - font.width(right)), x + 6, cy + 3, Ui.tierColor(item.tier));
            if (hover) {
                List<String> tip = new ArrayList<>(Search.card(item));
                tip.add(Lang.t("§8Click: put it into the build", "§8Klick: in den Build einsetzen"));
                frame.tooltip(font, tip);
            }
            frame.click(x, cy, w, 14, () -> use(s, item));
        }
    }

    /** Trefferzahl und Suchhilfe; gibt das y der ersten Listenzeile zurück. */
    private int listHead(GuiGraphicsExtractor g, int x, int w, int y, int count) {
        String text = count + Lang.t(" found", " gefunden") + (pick >= 0 ? Lang.t(" · for: ", " · für: ")
                + (pick == 0 ? Lang.t("Weapon", "Waffe") : Ui.slotName(Optimizer.SLOTS[pick])) : "");
        Ui.text(g, font, Ui.cut(font, text, w - 20), x, y, Ui.MUTED);
        Ui.text(g, font, "?", x + w - 10, y, Ui.CYAN);
        if (frame.hover(x + w - 16, y - 2, 16, 12)) {
            frame.tooltip(font, List.of("§e" + Lang.t("Search terms, separated by commas", "Suchbegriffe, mit Komma getrennt"),
                    Lang.t("§fName, major ID, set or mob", "§fName, Major-ID, Set oder Mob"),
                    Lang.t("§fA stat in English: §7mana regen", "§fEin Wert auf Englisch: §7mana regen"),
                    Lang.t("§fWith a limit: §7thunder damage > 20, 3rd spell cost < 0",
                            "§fMit Grenze: §7thunder damage > 20, 3rd spell cost < 0"),
                    Lang.t("§fLevel range: §780-100", "§fLevelbereich: §780-100"),
                    Lang.t("§8The list is sorted by the first stat you name.",
                            "§8Sortiert wird nach dem ersten genannten Wert.")));
        }
        return y + 12;
    }

    private void use(Sheet s, Data.Item item) {
        int slot = pick >= 0 && Sheet.fits(pick, item) ? pick : s.freeSlot(item);
        if (slot < 0) {
            for (int i = 0; i < s.gear.length && slot < 0; i++) if (Sheet.fits(i, item)) slot = i;
        }
        if (slot < 0) return;
        if (slot == 0 && !s.tree.isEmpty() && !s.cls.equals(BuildImport.classOf(item.slot))) {
            say(Lang.t("Another class: open a new tab for it.", "Andere Klasse: öffne dafür einen neuen Reiter."));
            return;
        }
        s.put(slot, item.name);
        touch();
        if (pick >= 0) go(GEAR);
        else say(Lang.t("Added: ", "Eingesetzt: ") + item.name);
    }

    private void drawIngredients(GuiGraphicsExtractor g, Sheet s, int x, int w) {
        int[] at = {x, TOP + 22};
        flow(g, at, x, w, jobFilter.isEmpty() ? Lang.t("All professions", "Alle Berufe")
                : Character.toUpperCase(jobFilter.charAt(0)) + jobFilter.substring(1), !jobFilter.isEmpty(), () -> {
            jobFilter = next(JOBS, jobFilter);
            scroll = 0;
        });
        flow(g, at, x, w, stars < 0 ? Lang.t("All stars", "Alle Sterne") : stars == 4 ? Lang.t("Powder", "Pulver") : stars + " ★", stars >= 0, () -> {
            stars = stars >= 4 ? -1 : stars + 1;
            scroll = 0;
        });
        flow(g, at, x, w, Lang.t("Up to Lv ", "Bis Lv ") + s.level, myLevel, () -> {
            myLevel = !myLevel;
            scroll = 0;
        });
        String key = "z|" + query + "|" + jobFilter + "|" + stars + "|" + (myLevel ? s.level : 0);
        if (!key.equals(listKey)) {
            listKey = key;
            ingredients = Search.ingredients(query, jobFilter, stars, myLevel ? s.level : 999);
        }
        int top = listHead(g, x, w, at[1] + 19, ingredients.size());
        int rows = Math.max(1, (bottom() - top) / 15);
        scroll = Math.max(0, Math.min(scroll, (ingredients.size() - rows) * 15));
        for (int i = scroll / 15; i < ingredients.size() && i < scroll / 15 + rows; i++) {
            String name = ingredients.get(i);
            EditorData.Ingredient ing = EditorData.ingredients().get(name);
            int cy = top + (i - scroll / 15) * 15;
            boolean hover = frame.hover(x, cy, w, 14);
            Ui.row(g, x, cy, w, 14, Ui.EDGE, false, hover);
            String right = "★".repeat(ing.tier) + "  Lv " + ing.level;
            Ui.text(g, font, right, x + w - 4 - font.width(right), cy + 3, Ui.GOLD);
            Ui.text(g, font, Ui.cut(font, name, w - 20 - font.width(right)), x + 6, cy + 3, Ui.TEXT);
            if (hover) frame.tooltip(font, Search.card(name, ing));
        }
    }

    // ------------------------------------------------------------- Ergebnis

    private void drawResult(GuiGraphicsExtractor g, Sheet s, int x, int y, int w) {
        int h = bottom() - y + 4;
        Ui.panel(g, x, y, w, h);
        int cx = x + 6;
        int cw = w - 12;
        int top = y + 5;
        int bottom = y + h - 4;
        int cy = top - sideScroll;
        frame.clip(top, bottom);
        g.enableScissor(x + 2, top, x + w - 2, bottom);
        for (String p : result.problems()) cy = Ui.paragraph(g, font, "⚠ " + p, cx, cy, cw, Ui.RED) + 2;
        cy = pair(g, Lang.t("Health", "Leben"), number(result.health()), cx, cy, cw, Ui.TEXT);
        cy = pair(g, Lang.t("Effective health", "Wirksames Leben"), number(result.effective()), cx, cy, cw, Ui.TEXT);
        cy = pair(g, Lang.t("Crit chance", "Crit-Chance"), Math.round(100 * result.critChance()) + "%", cx, cy, cw, Ui.TEXT);
        cy = pair(g, "Mana Regen", (int) result.manaRegen() + "/5s", cx, cy, cw, Ui.TEXT);
        if (!result.spells().isEmpty()) {
            cy += 4;
            Ui.text(g, font, Lang.t("Mana costs", "Manakosten"), cx, cy, Ui.GOLD);
            cy += 11;
            for (Damage.Spell sp : result.spells()) cy = pair(g, sp.name(), String.valueOf(sp.cost()), cx, cy, cw, Ui.CYAN);
        }
        cy += 4;
        Ui.text(g, font, Lang.t("Damage per hit", "Schaden je Treffer"), cx, cy, Ui.GOLD);
        cy += 11;
        if (result.rows().isEmpty()) {
            cy = Ui.paragraph(g, font, Lang.t("Pick a weapon to see damage.", "Wähle eine Waffe, dann steht hier der Schaden."),
                    cx, cy, cw, Ui.MUTED);
        }
        String target = focus;
        if (target == null) {
            target = result.rows().stream().filter(r -> !r.melee()).map(Damage.Row::name).findFirst()
                    .orElse(result.rows().isEmpty() ? null : result.rows().get(0).name());
        }
        for (Damage.Row r : result.rows()) {
            boolean on = r.name().equals(target);
            boolean hover = frame.hover(cx, cy, cw, 11);
            if (hover) {
                g.fill(cx - 2, cy - 1, cx + cw + 2, cy + 10, Ui.ROW_HOVER);
                frame.tooltip(font, rowLines(r));
            }
            String value = number(r.average());
            Ui.text(g, font, Ui.cut(font, (on ? "◆ " : "") + r.name(), cw - font.width(value) - 6), cx, cy, on ? Ui.GOLD : Ui.TEXT);
            Ui.text(g, font, value, cx + cw - font.width(value), cy, on ? Ui.GOLD : Ui.TEXT);
            frame.click(cx, cy - 1, cw, 11, () -> {
                focus = r.name();
                result = null;
            });
            cy += 11;
        }
        cy = Ui.paragraph(g, font, Lang.t("Average rolls. Major IDs, aspects and enemy defences are not included.",
                "Mittlere Würfe. Ohne Major-IDs, Aspekte und Abwehr der Gegner."), cx, cy + 4, cw, Ui.MUTED);
        g.disableScissor();
        frame.noClip();
        sideScroll = Math.max(0, Math.min(sideScroll, cy + sideScroll - bottom + 2));
    }

    private int pair(GuiGraphicsExtractor g, String label, String value, int x, int y, int w, int color) {
        Ui.text(g, font, Ui.cut(font, label, w - font.width(value) - 6), x, y, Ui.MUTED);
        Ui.text(g, font, value, x + w - font.width(value), y, color);
        return y + 11;
    }

    private List<String> rowLines(Damage.Row r) {
        List<String> out = new ArrayList<>();
        out.add("§e" + r.name() + (r.per().isEmpty() ? "" : " §7(" + r.per() + ")"));
        out.add("§7" + Lang.t("Normal: ", "Normal: ") + "§f" + number(r.normal()));
        out.add("§7" + Lang.t("Critical: ", "Kritisch: ") + "§f" + number(r.crit()));
        out.add("§7" + Lang.t("Average: ", "Schnitt: ") + "§f" + number(r.average()));
        if (r.node().equals("main")) {
            out.add("§7" + Lang.t("Per second: ", "Je Sekunde: ") + "§f" + number(r.average() * result.hits()));
        }
        String[] codes = {"§6", "§2", "§e", "§b", "§c", "§f"};
        for (int i = 0; i < 6; i++) {
            if (r.parts()[i] < 1) continue;
            out.add(codes[i] + (i == 0 ? Lang.t("Neutral", "Neutral") : Ui.elementName(Planner.ELEMENTS[i - 1])) + " §7"
                    + number(r.parts()[i]));
        }
        out.add("§8" + Lang.t("Click: distribute skill points for this attack", "Klick: Skillpunkte für diesen Angriff verteilen"));
        return out;
    }

    static String number(double v) {
        return String.format(Lang.de() ? java.util.Locale.GERMANY : java.util.Locale.US, "%,d", Math.round(v));
    }

    // ------------------------------------------------------------- Eingaben

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        setFocused(null);
        return event.isLeftMouse() && frame.press(event.x(), event.y());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        int by = (int) (-dy * (page == ITEMS || page == INGREDIENTS ? 45 : 24));
        if (x >= width - sideW() - 6) sideScroll = Math.max(0, sideScroll + by);
        else scroll = Math.max(0, scroll + by);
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
