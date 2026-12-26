package de.wynnpfad;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Die Karte neben dem Inventar: Preis, Vergleich mit dem Angelegten oder wofür eine Ressource gut ist. */
public final class InfoCard {
    private static ItemStack stack;
    private static Items.Info info;
    private static long hoveredAt;
    private static long shownSince;
    /** Wo der Tooltip zuletzt stand (geschätzt wie Minecraft ihn setzt), damit die Karte ausweicht. */
    private static int tipX;
    private static int tipW;
    private static long tipAt;

    private InfoCard() {}

    /** Das Item unter der Maus, wenn es gerade (vor höchstens 250 ms) einen Tooltip hatte. */
    static ItemStack hovered() {
        return System.currentTimeMillis() - hoveredAt < 250 ? stack : null;
    }

    static void hover(ItemStack hovered, Items.Info item) {
        long now = System.currentTimeMillis();
        if (hovered != stack || now - hoveredAt > 200) shownSince = now;
        stack = hovered;
        info = item;
        hoveredAt = now;
    }

    /** Waagrechte Lage des Tooltips in diesem Bild; die Karte nutzt sie im nächsten Bild. */
    static void tooltip(int x, int w) {
        tipX = x;
        tipW = w;
        tipAt = System.currentTimeMillis();
    }

    /**
     * Platz für die Karte am Bildschirmrand: auf ihrer Seite, sonst auf der anderen, jeweils ohne den Tooltip
     * zu verdecken. Rückgabe {Breite, links?}. Passt nirgends die volle Breite, wird sie schmaler (Text bricht um).
     */
    private static int[] place(int screenW, int w, boolean left) {
        boolean fresh = System.currentTimeMillis() - tipAt < 150;
        if (!fresh) return new int[]{w, left ? 1 : 0};
        int leftSpace = tipX - 8;
        int rightSpace = screenW - (tipX + tipW) - 8;
        int own = left ? leftSpace : rightSpace;
        int other = left ? rightSpace : leftSpace;
        boolean side = left;
        int space = own;
        if (own < w && other > own) {
            side = !left;
            space = other;
        }
        int width = Math.max(MIN_W, Math.min(w, space));
        return new int[]{width, side ? 1 : 0};
    }

    private static final int MIN_W = 110;
    private static final int[] DEFAULT = {1000, 250, 1};

    /** Muster der Karte zum Verschieben; gibt {x, y, Breite, Höhe} zurück. */
    static int[] sample(GuiGraphicsExtractor g, Font font, int screenW, int screenH) {
        int w = Math.max(140, Math.min(200, (screenW - 176) / 2 - 8));
        int h = 100;
        int[] at = Hud.place("card", w, h, screenW, screenH, new int[]{onLeft() ? 8 : 992, 300, onLeft() ? 0 : 1});
        Ui.panel(g, at[0], at[1], w, h);
        Ui.text(g, font, Lang.t("Price and compare card", "Preis- und Vergleichskarte"), at[0] + 7, at[1] + 8, Ui.GOLD);
        Ui.paragraph(g, font, Lang.t("Without its own place it moves out of the way of the tooltip.",
                "Ohne eigenen Platz weicht sie dem Tooltip aus."), at[0] + 7, at[1] + 22, w - 14, Ui.MUTED);
        return new int[]{at[0], at[1], w, h};
    }

    private static void rateLines(List<Line> lines, Weigh.Score score) {
        if (score == null) return;
        lines.add(rule());
        lines.add(plain(Weigh.headline(score), Weigh.color(score.total())));
        if (!Store.state.rateParts) return;
        for (Weigh.Part part : score.parts()) {
            lines.add(pair(part.label(), Weigh.detail(part), Ui.TEXT, Weigh.color(part.percent())));
        }
    }

    public static boolean visible() {
        return Store.state.infoCard && info != null && System.currentTimeMillis() - hoveredAt < 150;
    }

    /** Die Karte hat einen festen Platz: gegenüber der Inventar-Übersicht, egal wo die Maus ist. */
    public static boolean onLeft() {
        return Store.state.panelRight || BankView.active();
    }

    public static void draw(GuiGraphicsExtractor g, Font font, int screenW, int screenH, int mouseX) {
        if (!visible() || BankView.hoveringTile()) return;
        int full = Math.max(140, Math.min(200, (screenW - 176) / 2 - 8));
        double p = Math.min(1, (System.currentTimeMillis() - shownSince) / 160.0);
        int slide = (int) Math.round((1 - p * (2 - p)) * 14);
        // Nicht unter den Tooltip: daneben, notfalls auf der anderen Seite oder schmaler
        int[] spot = place(screenW, full, onLeft());
        int w = spot[0];
        boolean left = spot[1] == 1;
        int x;

        boolean gearLike = info.kind() == Items.Kind.GEAR || info.kind() == Items.Kind.CRAFTED;
        // Der Vergleich mit dem Charakter nur, solange die Vergleichs-Taste gehalten wird (sonst ruckelt das Zeigen)
        boolean held = WynnPfadClient.compareHeld();
        Compare.Result compare = gearLike && held ? Compare.of(stack) : null;
        Data.Resource resource = info.kind() == Items.Kind.INGREDIENT || info.kind() == Items.Kind.MATERIAL
                ? Data.resources.get(info.name()) : null;

        List<Line> lines = new ArrayList<>();
        if (info.kind() == Items.Kind.GEAR) rateLines(lines, Weigh.of(stack));
        if (compare != null) compareLines(lines, compare);
        if (gearLike && !held) {
            lines.add(rule());
            lines.add(wrap(Lang.t("Hold " + WynnPfadClient.compareKeyName() + " to compare with your character.",
                    WynnPfadClient.compareKeyName() + " halten: Vergleich mit deinem Charakter."), Ui.MUTED));
        }
        if (resource != null) resourceLines(lines, resource, info.name());
        Data.Tome tome = info.kind() == Items.Kind.TOME ? Data.tomes.get(info.name()) : null;
        if (tome != null) tomeLines(lines, tome);

        int textW = w - 14;
        int rows = 0;
        for (Line line : lines) rows += line.height(font, textW);
        // Preis vorab holen: die Median-Zeile braucht Platz
        Prices.Quote quote = info.kind() == Items.Kind.CRAFTED ? null : Prices.get(info);
        boolean known = quote != null && (quote.status() == Prices.Status.DATABASE
                || quote.status() == Prices.Status.SEEN);
        boolean median = known && quote.typical() > 0 && (quote.odd() || quote.typical() != quote.value());
        String powder = Planner.powderTip(Data.items.get(info.name()), Game.reference());
        int h = 46 + rows + (median ? 10 : 0) + (powder.isEmpty() ? 0 : 10);
        float scale = Math.min(1f, (screenH - 8f) / h);
        int y = Math.max(4, (screenH - Math.round(h * scale)) / 2);
        boolean fresh = System.currentTimeMillis() - tipAt < 150;
        // Ist neben dem Tooltip weniger Platz als die schmalste Karte, wird sie kleiner gezeichnet
        int room = !fresh ? Integer.MAX_VALUE : left ? tipX - 8 : screenW - (tipX + tipW) - 8;
        if (room < Math.round(w * scale) && room > 40) scale = Math.max(0.5f, (float) room / w);
        int drawn = Math.round(w * scale);
        x = left ? 5 - slide : screenW - drawn - 5 + slide;
        if (Store.state.hudPos.containsKey("card")) {
            // Vom Spieler festgelegter Platz (Werkzeuge › HUD › verschieben)
            int[] at = Hud.place("card", drawn, Math.round(h * scale), screenW, screenH, DEFAULT);
            x = at[0];
            y = at[1];
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        Ui.panel(g, 0, 0, w, h);

        int cx = 7;
        int cy = 7;
        g.item(stack, cx, cy);
        Data.Item gear = Data.items.get(info.name());
        Ui.text(g, font, Ui.cut(font, info.name(), w - 34), cx + 20, cy + 4,
                gear == null ? Ui.TEXT : Ui.tierColor(gear.tier));
        cy += 20;

        // Preis groß
        Ui.text(g, font, Prices.line(info), cx, cy, known ? Ui.GREEN : Ui.YELLOW);
        cy += 10;
        if (median) {
            String what = quote.status() == Prices.Status.SEEN ? Lang.t("Recommended ", "Empfohlen ")
                    : quote.average() ? Lang.t("Average offer ", "Schnitt-Angebot ")
                    : Lang.t("Median offer ", "Median-Angebot ");
            String second = quote.odd()
                    ? Lang.t("Offer for " + Ui.emeralds(quote.value()) + " looks wrong",
                            "Angebot für " + Ui.emeralds(quote.value()) + " wirkt falsch")
                    : what + Ui.shortEmeralds(quote.typical());
            Ui.text(g, font, Ui.cut(font, second, textW), cx, cy, Ui.TEXT);
            cy += 10;
        }
        String source = "";
        if (known) {
            source = (quote.status() == Prices.Status.DATABASE ? Lang.t("Database", "Datenbank")
                    : Lang.t("Seen by you", "Selbst gesehen"))
                    + " · " + Ui.age(quote.time());
        } else if (quote != null && !Prices.hasKey()) {
            source = Lang.t("Add a price key in Settings", "Preis-Schlüssel in Einstellungen");
        } else if (Prices.keyRejected()) {
            source = Lang.t("Price key was rejected", "Preis-Schlüssel abgelehnt");
        }
        Ui.text(g, font, Ui.cut(font, source, textW), cx, cy, Ui.MUTED);
        if (!powder.isEmpty()) {
            cy += 10;
            Ui.text(g, font, Ui.cut(font, Lang.t("Powder: ", "Pulver: ") + powder, textW), cx, cy, Ui.CYAN);
        }
        cy += 12;

        for (Line line : lines) cy = line.draw(g, font, cx, cy, textW);
        g.pose().popMatrix();
    }

    /** Eine Zeile oder ein Absatz der Karte. */
    private record Line(String left, String right, int color, int rightColor, boolean wrap, boolean rule) {
        int height(Font font, int w) {
            if (rule) return 8;
            return wrap ? Ui.split(font, left, w).size() * 10 : 10;
        }

        int draw(GuiGraphicsExtractor g, Font font, int x, int y, int w) {
            if (rule) {
                Ui.divider(g, x, y + 1, w);
                return y + 8;
            }
            if (wrap) return Ui.paragraph(g, font, left, x, y, w, color);
            int rightW = right == null ? 0 : font.width(right);
            Ui.text(g, font, Ui.cut(font, left, w - rightW - 4), x, y, color);
            if (right != null) Ui.text(g, font, right, x + w - rightW, y, rightColor);
            return y + 10;
        }
    }

    private static Line rule() {
        return new Line("", null, 0, 0, false, true);
    }

    private static Line plain(String text, int color) {
        return new Line(text, null, color, 0, false, false);
    }

    private static Line wrap(String text, int color) {
        return new Line(text, null, color, 0, true, false);
    }

    private static Line pair(String left, String right, int color, int rightColor) {
        return new Line(left, right, color, rightColor, false, false);
    }

    public static String verdictText(Compare.Verdict verdict) {
        return switch (verdict) {
            case UPGRADE -> Lang.t("▲ UPGRADE", "▲ BESSER");
            case DOWNGRADE -> Lang.t("▼ DOWNGRADE", "▼ SCHLECHTER");
            case SIMILAR -> Lang.t("≈ ABOUT EQUAL", "≈ ETWA GLEICH");
            case LATER -> Lang.t("▲ UPGRADE LATER", "▲ SPÄTER BESSER");
            case WORN -> Lang.t("✔ EQUIPPED", "✔ ANGELEGT");
            case BEST -> Lang.t("✔ YOUR STRONGEST WEAPON", "✔ DEINE STÄRKSTE WAFFE");
            case NOT_COMPARED -> Lang.t("– not compared", "– kein Vergleich");
        };
    }

    public static int verdictColor(Compare.Verdict verdict) {
        return switch (verdict) {
            case UPGRADE, WORN, BEST -> Ui.GREEN;
            case DOWNGRADE -> Ui.RED;
            case SIMILAR, LATER -> Ui.YELLOW;
            case NOT_COMPARED -> Ui.MUTED;
        };
    }

    private static void compareLines(List<Line> lines, Compare.Result result) {
        lines.add(rule());
        lines.add(plain(verdictText(result.verdict()), verdictColor(result.verdict())));
        Data.Build build = Game.reference();
        if (build != null) {
            lines.add(wrap((Game.followed() != null ? Lang.t("For: ", "Für: ")
                    : Lang.t("For (detected): ", "Für (erkannt): ")) + build.name(), Ui.MUTED));
        }
        if (!result.note().isEmpty()) lines.add(wrap(result.note(), Ui.YELLOW));
        if (!result.set().isEmpty()) {
            for (String line : result.set().split("\n")) lines.add(wrap(line, Ui.CYAN));
        }
        for (String line : Compare.fitLines(result, 3)) lines.add(wrap(line, Ui.TEXT));
        if (result.change() == null) return;
        lines.add(plain("vs. " + (result.other() == null ? Lang.t("empty slot", "leerer Platz") : result.other()),
                Ui.CYAN));
        lines.add(rule());
        lines.add(plain(Lang.t("Your character (estimate)", "Dein Charakter (geschätzt)"), Ui.GOLD));
        lines.add(wrap(Lang.t("Judged by: ", "Entscheidend: ") + Judge.name(Judge.goal(build)), Ui.MUTED));
        for (Judge.Axis axis : Judge.Axis.values()) {
            double change = result.change()[axis.ordinal()];
            if (Math.abs(change) < (axis == Judge.goal(build) ? 0.005 : 0.02) || Judge.weight(build, axis) < 0.1) continue;
            lines.add(pair(Judge.name(axis), Compare.percent(change), Ui.TEXT, change > 0 ? Ui.GREEN : Ui.RED));
        }
        lines.add(rule());
        lines.add(plain(Lang.t("Item change", "Änderung am Teil"), Ui.GOLD));
        for (Compare.Row row : result.rows()) {
            int diff = row.after() - row.before();
            if (diff == 0) continue;
            String sign = diff > 0 ? "+" + diff : String.valueOf(diff);
            lines.add(pair(row.label(), sign + row.unit(), Ui.TEXT, row.better() ? Ui.GREEN : Ui.RED));
        }
        if (result.pointsBefore() >= 0 && result.pointsAfter() >= 0) {
            lines.add(pair(Lang.t("Skill points needed", "Skillpunkte nötig"),
                    result.pointsBefore() + " → " + result.pointsAfter(), Ui.TEXT,
                    result.pointsAfter() <= result.pointsBefore() ? Ui.GREEN : Ui.YELLOW));
        }
    }

    private static void tomeLines(List<Line> lines, Data.Tome tome) {
        lines.add(rule());
        lines.add(plain(tome.kind(), Ui.GOLD));
        lines.add(wrap(Lang.t("Goes into a tome slot of your Character Info. Needs level ",
                "Kommt in einen Tome-Platz im Charakter-Menü. Ab Level ") + tome.level + ".", Ui.TEXT));
        if (!tome.stats.isEmpty()) {
            lines.add(rule());
            lines.add(plain(Lang.t("Possible values", "Mögliche Werte"), Ui.GOLD));
            for (String[] stat : tome.stats) lines.add(pair(stat[0], stat[1], Ui.TEXT, Ui.CYAN));
        }
        if (tome.from != null && !tome.from.isEmpty()) {
            lines.add(rule());
            lines.add(wrap(Lang.t("Comes from: ", "Woher: ") + tome.from, Ui.GREEN));
        }
    }

    private static void resourceLines(List<Line> lines, Data.Resource res, String name) {
        boolean ingredient = res.type.equals("ing");
        lines.add(rule());
        lines.add(plain(ingredient ? Lang.t("Crafting ingredient", "Crafting-Zutat")
                : Lang.t("Crafting material", "Crafting-Material"), Ui.GOLD));
        // Wofür: alles, was am Ende herauskommen kann
        lines.add(rule());
        lines.add(plain(Lang.t("Can become", "Daraus kann entstehen"), Ui.GOLD));
        String material = ingredient ? null : name.substring(name.lastIndexOf(' ') + 1);
        for (String[] result : Crafting.results(res.makes, material)) {
            lines.add(wrap("§e" + result[0] + ": §f" + result[1], Ui.TEXT));
        }
        if (ingredient) {
            lines.add(wrap(Lang.t("Recipes above level " + res.level + " (your profession must be that high).",
                    "Rezepte über Level " + res.level + " (dein Beruf muss so hoch sein)."), Ui.MUTED));
            if (!res.effects.isEmpty()) {
                lines.add(rule());
                lines.add(plain(Lang.t("Adds to the crafted item", "Gibt dem Ergebnis"), Ui.GOLD));
                for (String effect : res.effects) lines.add(wrap(effect, Ui.CYAN));
            }
            if (!res.mobs.isEmpty()) {
                lines.add(rule());
                lines.add(wrap(Lang.t("Dropped by: ", "Droppt von: ") + String.join(", ", res.mobs), Ui.TEXT));
            }
        } else {
            lines.add(wrap(Lang.t("Item level about " + res.level + "-" + (res.level + 9)
                    + ". Extra stats come from the ingredients you add.", "Item-Level etwa " + res.level + "-"
                    + (res.level + 9) + ". Zusatzwerte kommen von den Zutaten."), Ui.MUTED));
            if (res.mount != null && !res.mount.isEmpty()) {
                lines.add(wrap(Lang.t("Also: feed your mount (" + res.mount + ") or buy housing blocks.",
                        "Außerdem: Reittier füttern (" + res.mount + ") oder Housing-Blöcke kaufen."), Ui.MUTED));
            }
            lines.add(rule());
            lines.add(wrap(Lang.t("Gathered with ", "Gesammelt mit ") + String.join(", ", res.skills)
                    + Lang.t(", level ", ", Level ") + res.level, Ui.TEXT));
        }
        if (res.pos != null) {
            lines.add(wrap(Lang.t("Best spot: ", "Bester Ort: ")
                    + String.join(" ", Arrays.stream(res.pos).mapToObj(String::valueOf).toList())
                    + Lang.t(" (mark it in the Hub under Farming)", " (im Hub unter Farmen markieren)"), Ui.GREEN));
        }
    }
}
