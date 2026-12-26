package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Sammlung: eigene Aspekte je Klasse mit Stufe, Lieblingen und eigener Bewertung, dazu die eigenen Tomes. Grundlage
 * sind Menüs und Lagerseiten, die der Spieler selbst geöffnet hat. Copyright (c) 2026 WynnPath.
 */
public final class CollectScreen extends Screen {
    private static final String[] CLASSES = {"warrior", "mage", "archer", "assassin", "shaman"};
    private static final int TOP = 32;
    /** Nur alles / eigene / fehlende / nicht volle / Lieblinge. */
    private static final String[][] FILTERS = {{"All", "Alle"}, {"Owned", "Eigene"}, {"Missing", "Fehlende"},
            {"Not maxed", "Nicht voll"}, {"Rated", "Bewertete"}};

    private final Screen parent;
    private final Ui.Frame frame = new Ui.Frame();
    private static boolean tomes;
    private static String cls = "";
    private static int filter;
    private static String query = "";
    private int scroll;

    CollectScreen(Screen parent) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        if (cls.isEmpty()) cls = Arrays.asList(CLASSES).contains(Game.cls()) ? Game.cls() : CLASSES[0];
    }

    @Override
    protected void init() {
        EditBox box = new EditBox(font, 12, TOP + 4, Math.max(80, Math.min(160, width / 4)), 14, Component.literal("search"));
        box.setMaxLength(60);
        box.setHint(Component.literal(Lang.t("Search", "Suchen")));
        box.setValue(query);
        box.setResponder(v -> {
            query = v;
            scroll = 0;
        });
        addRenderableWidget(box);
    }

    @Override
    public void onClose() {
        McUtils.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // eigener Hintergrund in extractRenderState
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        frame.start(mouseX, mouseY);
        g.fillGradient(0, 0, width, height, 0xF00D0C11, 0xF018151D);
        Ui.panel(g, 0, 0, width, 27);
        Ui.text(g, font, Lang.t("Collection", "Sammlung"), 10, 10, Ui.GOLD);
        int bx = 16 + font.width(Lang.t("Collection", "Sammlung")) + 6;
        bx += Ui.button(g, font, frame, Lang.t("Aspects", "Aspekte"), bx, 6, !tomes, () -> flip(false)) + 4;
        Ui.button(g, font, frame, "Tomes", bx, 6, tomes, () -> flip(true));
        String back = Lang.t("Back", "Zurück");
        Ui.button(g, font, frame, back, width - 20 - font.width(back), 6, false, this::onClose);

        int bottom = height - 10;
        Ui.panel(g, 6, TOP - 2, width - 12, bottom - TOP + 6);
        int x = 12;
        int w = width - 24;
        int cx = x + Math.max(80, Math.min(160, width / 4)) + 6;
        int top = TOP + 24;
        if (!tomes) {
            Ui.button(g, font, frame, Lang.t(FILTERS[filter][0], FILTERS[filter][1]), cx, TOP + 3, filter != 0, () -> {
                filter = (filter + 1) % FILTERS.length;
                scroll = 0;
            });
            top = drawClasses(g, x, top, w);
        }
        g.enableScissor(x - 4, top, x + w + 4, bottom);
        frame.clip(top, bottom);
        int end = tomes ? drawTomes(g, x, top + 2 - scroll, w) : drawAspects(g, x, top + 2 - scroll, w, top, bottom);
        frame.noClip();
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, end + scroll - bottom + 6));
        super.render(g, mouseX, mouseY, partialTick);
        frame.drawTooltip(g, font);
    }

    private void flip(boolean to) {
        tomes = to;
        scroll = 0;
    }

    // ------------------------------------------------------------- Aspekte

    /** Eigene Stufe laut Wynntils (aus dem Aspekt-Menü), 0 = nicht im Besitz. */
    static int tier(String aspect) {
        try {
            return Models.Aspect.getAspectTierByName(aspect).orElse(0);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    static int stars(String aspect) {
        return Store.state.aspectStars.getOrDefault(aspect, 0);
    }

    /** "★★★☆☆" oder leer. */
    static String starText(int n) {
        return n <= 0 ? "" : "★".repeat(n) + "☆".repeat(5 - n);
    }

    private static String label(String cls) {
        Data.ClassInfo c = Data.classes.get(cls);
        return c == null ? cls : c.name();
    }

    /** Je Klasse ein Knopf mit Fortschritt; gibt die Unterkante zurück. */
    private int drawClasses(GuiGraphics g, int x, int y, int w) {
        int cw = (w - 16) / 5;
        for (int i = 0; i < CLASSES.length; i++) {
            String c = CLASSES[i];
            int cx = x + i * (cw + 4);
            List<EditorData.Aspect> all = EditorData.get().aspects.getOrDefault(c, List.of());
            int own = 0;
            int steps = 0;
            int max = 0;
            for (EditorData.Aspect a : all) {
                int t = tier(a.name);
                if (t > 0) own++;
                steps += Math.min(t, a.text.size());
                max += a.text.size();
            }
            Ui.row(g, cx, y, cw, 24, Ui.EDGE, c.equals(cls), frame.hover(cx, y, cw, 24));
            Ui.text(g, font, Ui.cut(font, label(c), cw - 8), cx + 5, y + 4, c.equals(cls) ? Ui.GOLD : Ui.TEXT);
            Ui.text(g, font, Ui.cut(font, own + "/" + all.size(), cw - 8), cx + 5, y + 14, Ui.CYAN);
            if (max > 0) g.fill(cx + 2, y + 23, cx + 2 + (cw - 4) * steps / max, y + 24, Ui.GREEN);
            if (frame.hover(cx, y, cw, 24)) {
                frame.tooltip(font, List.of("§e" + label(c), own + "/" + all.size() + Lang.t(" aspects owned", " Aspekte im Besitz"),
                        steps + "/" + max + Lang.t(" tiers reached", " Stufen erreicht")));
            }
            frame.click(cx, y, cw, 24, () -> {
                cls = c;
                scroll = 0;
            });
        }
        return y + 27;
    }

    private boolean shows(EditorData.Aspect a, int tier) {
        String q = query.strip().toLowerCase(Locale.ROOT);
        if (!q.isEmpty() && !(a.name + " " + a.rarity + " " + String.join(" ", a.text)).toLowerCase(Locale.ROOT).contains(q)) return false;
        return switch (filter) {
            case 1 -> tier > 0;
            case 2 -> tier == 0;
            case 3 -> tier < a.text.size();
            case 4 -> stars(a.name) > 0;
            default -> true;
        };
    }

    private static int rank(String rarity) {
        return switch (rarity) {
            case "mythic" -> 0;
            case "fabled" -> 1;
            default -> 2;
        };
    }

    private int drawAspects(GuiGraphics g, int x, int y, int w, int top, int bottom) {
        List<EditorData.Aspect> all = new ArrayList<>(EditorData.get().aspects.getOrDefault(cls, List.of()));
        all.sort(Comparator.comparingInt((EditorData.Aspect a) -> -stars(a.name)).thenComparingInt(a -> rank(a.rarity)).thenComparing(a -> a.name));
        if (all.stream().allMatch(a -> tier(a.name) == 0)) {
            y = Ui.paragraph(g, font, Lang.t("No own aspects known. Open your aspect menu once and page through it; Wynntils remembers the tiers.",
                    "Keine eigenen Aspekte bekannt. Öffne einmal dein Aspekt-Menü und blättere es durch; Wynntils merkt sich die Stufen."),
                    x, y, w, Ui.YELLOW) + 4;
        }
        int found = 0;
        for (EditorData.Aspect a : all) {
            int tier = tier(a.name);
            if (!shows(a, tier)) continue;
            found++;
            if (y + 26 >= top && y <= bottom) {
                int color = Ui.tierColor(a.rarity);
                boolean hover = frame.hover(x - 2, y, w + 4, 24);
                Ui.row(g, x - 2, y, w + 4, 24, color, tier >= a.text.size(), hover);
                int starX = x + w - 5 * 9 - 2;
                Ui.text(g, font, Ui.cut(font, a.name, starX - x - 12), x + 5, y + 3, tier > 0 ? color : Ui.MUTED);
                String state = tier == 0 ? Lang.t("not owned", "nicht im Besitz")
                        : tier >= a.text.size() ? Lang.t("maxed", "voll") : Lang.t("tier ", "Stufe ") + tier + "/" + a.text.size()
                        + " §7· " + Lang.t("next tier needs ", "nächste Stufe braucht ") + (a.need[tier] - a.need[tier - 1]) + "×";
                Ui.text(g, font, Ui.cut(font, state, starX - x - 12), x + 5, y + 13, tier >= a.text.size() ? Ui.GREEN : Ui.TEXT);
                if (hover) {
                    List<String> tip = new ArrayList<>(List.of("§e" + a.name));
                    for (int i = 0; i < a.text.size(); i++) {
                        tip.add((i + 1 == tier ? "§a" : "§7") + Lang.t("Tier ", "Stufe ") + (i + 1) + " (" + a.need[i] + "×)");
                        for (String line : a.text.get(i).split("\n")) if (!line.isBlank()) tip.add((i + 1 == tier ? "§f" : "§8") + line);
                    }
                    frame.tooltip(font, tip);
                }
                int mine = stars(a.name);
                for (int i = 1; i <= 5; i++) {
                    int n = i;
                    int sx = starX + (i - 1) * 9;
                    Ui.text(g, font, i <= mine ? "★" : "☆", sx, y + 8, i <= mine ? Ui.GOLD : Ui.MUTED);
                    frame.click(sx, y + 4, 9, 16, () -> {
                        if (mine == n) Store.state.aspectStars.remove(a.name);
                        else Store.state.aspectStars.put(a.name, n);
                        Store.changed();
                    });
                }
            }
            y += 26;
        }
        if (found == 0) y = Ui.paragraph(g, font, Lang.t("Nothing found.", "Nichts gefunden."), x, y, w, Ui.MUTED);
        return Ui.paragraph(g, font, Lang.t("Stars are your own rating (click the same star again to remove it). They also show in the tooltip of an aspect.",
                "Sterne sind deine eigene Bewertung (gleicher Stern noch einmal entfernt sie). Sie stehen auch im Tooltip des Aspekts."),
                x, y + 2, w, Ui.MUTED) + 4;
    }

    /** Zeile unter einem Aspekt: eigene Stufe und Bewertung; null ohne beides. */
    static String line(net.minecraft.world.item.ItemStack stack) {
        var item = Models.Item.asWynnItem(stack, com.wynntils.models.items.items.game.AspectItem.class).orElse(null);
        if (item == null) return null;
        int tier = tier(item.getName());
        int stars = stars(item.getName());
        String own = tier > 0 ? "§7" + Lang.t("Yours: tier ", "Deiner: Stufe ") + tier : "§a" + Lang.t("New for your collection", "Neu für deine Sammlung");
        return own + (stars > 0 ? " §e" + starText(stars) : "");
    }

    // ------------------------------------------------------------- Tomes

    private int drawTomes(GuiGraphics g, int x, int y, int w) {
        Store.Character c = Store.state.characters.get(Game.characterId());
        List<String> worn = c == null || c.tomeNames == null ? List.of() : c.tomeNames;
        String q = query.strip().toLowerCase(Locale.ROOT);
        String kind = null;
        List<Map.Entry<String, Data.Tome>> all = new ArrayList<>(Data.tomes.entrySet());
        all.sort(Comparator.comparing((Map.Entry<String, Data.Tome> e) -> e.getValue().sub).thenComparing(e -> -e.getValue().level).thenComparing(Map.Entry::getKey));
        if (tomeCount == null || System.currentTimeMillis() - tomeAt > 2000) {
            tomeAt = System.currentTimeMillis();
            tomeCount = new java.util.HashMap<>();
            for (var e : all) {
                int n = Game.playing() ? Storage.count(e.getKey(), null) : 0;
                if (n > 0) tomeCount.put(e.getKey(), n);
            }
        }
        if (worn.isEmpty()) {
            y = Ui.paragraph(g, font, Lang.t("Open your tome menu once to see what you wear. Bank and bookshelf count once their pages were open.",
                    "Öffne einmal dein Tome-Menü, dann stehen hier die angelegten. Bank und Bücherregal zählen, sobald ihre Seiten offen waren."),
                    x, y, w, Ui.YELLOW) + 4;
        }
        for (var e : all) {
            Data.Tome t = e.getValue();
            String name = e.getKey();
            if (!q.isEmpty() && !(name + " " + t.kind()).toLowerCase(Locale.ROOT).contains(q)) continue;
            if (!t.sub.equals(kind)) {
                kind = t.sub;
                String sub = kind;
                long have = all.stream().filter(o -> o.getValue().sub.equals(sub) && (tomeCount.containsKey(o.getKey()) || worn.contains(o.getKey()))).count();
                long total = all.stream().filter(o -> o.getValue().sub.equals(sub)).count();
                Ui.text(g, font, t.kind() + " §7" + have + "/" + total, x, y + 3, Ui.GOLD);
                y += 15;
            }
            int on = java.util.Collections.frequency(worn, name);
            int bag = tomeCount.getOrDefault(name, 0);
            boolean hover = frame.hover(x - 2, y, w + 4, 13);
            Ui.row(g, x - 2, y, w + 4, 13, on > 0 ? Ui.GREEN : bag > 0 ? Ui.CYAN : Ui.EDGE, false, hover);
            String right = (on > 0 ? Lang.t("worn", "angelegt") + (on > 1 ? " ×" + on : "") + " " : "") + (bag > 0 ? "×" + bag : "");
            Ui.text(g, font, right, x + w - font.width(right) - 2, y + 3, on > 0 ? Ui.GREEN : Ui.CYAN);
            Ui.text(g, font, Ui.cut(font, name + " §7Lv " + t.level, w - font.width(right) - 14), x + 5, y + 3, on + bag > 0 ? Ui.TEXT : Ui.MUTED);
            if (hover) {
                List<String> tip = new ArrayList<>(List.of("§e" + name));
                for (String[] s : t.stats) tip.add("§7" + s[0] + " §f" + s[1]);
                if (bag > 0) for (Storage.Hit hit : Storage.search(name)) tip.add("§b" + hit.place() + " ×" + hit.count());
                frame.tooltip(font, tip);
            }
            y += 14;
        }
        return y + 4;
    }

    private Map<String, Integer> tomeCount;
    private long tomeAt;

    // ------------------------------------------------------------- Eingaben

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (super.mouseClicked(event, doubled)) return true;
        setFocused(null);
        return event.button() == 0 && frame.press(event.x(), event.y());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        scroll = Math.max(0, scroll - (int) (dy * 26));
        return true;
    }
}
