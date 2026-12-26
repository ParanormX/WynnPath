package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Stall: alle gesehenen Reittiere mit Werten, Futterplan, Zeitrennen und Zucht-Hinweisen. Rechnet und zeigt nur.
 * Copyright (c) 2026 WynnPath.
 */
public final class MountScreen extends Screen {
    static final int VALUES = 0;
    static final int PLAN = 1;
    static final int TRIALS = 2;
    static final int BREED = 3;
    static final int FOOD = 4;
    private static final int TOP = 32;

    private final Screen parent;
    private final Ui.Frame frame = new Ui.Frame();
    private static Stable.Own chosen;
    private static int page;
    private static boolean showHidden;
    private static String trialMount;
    private int scroll;
    private int listScroll;
    private Stable.Plan plan;
    private String planKey = "";
    private Object armed;
    private long armedAt;

    MountScreen(Screen parent, int page) {
        super(Component.literal("WynnPath"));
        this.parent = parent;
        MountScreen.page = page;
        if (chosen == null || !Store.state.mounts.contains(chosen)) chosen = Stable.main();
    }

    @Override
    public void onClose() {
        McUtils.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int leftW() {
        return Math.max(120, Math.min(190, width / 3));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        // eigener Hintergrund in extractRenderState
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        frame.start(g.mouseX(), g.mouseY());
        g.fillGradient(0, 0, width, height, 0xF00D0C11, 0xF018151D);
        Ui.panel(g, 0, 0, width, 27);
        Ui.slot(g, 5, 4, 20, 0);
        g.item(Ui.icon("saddle"), 7, 6);
        Ui.text(g, font, Lang.t("My mounts", "Meine Reittiere"), 31, 10, Ui.GOLD);
        String back = Lang.t("Back", "Zurück");
        Ui.button(g, font, frame, back, width - 20 - font.width(back), 6, false, this::onClose);

        int bottom = height - 10;
        Ui.panel(g, 6, TOP - 2, leftW(), bottom - TOP + 6);
        drawList(g, 12, TOP + 4, leftW() - 12, bottom);

        int x = leftW() + 18;
        int w = width - x - 12;
        Ui.panel(g, x - 6, TOP - 2, w + 12, bottom - TOP + 6);
        String[] names = {Lang.t("Values", "Werte"), Lang.t("Feeding plan", "Futterplan"),
                Lang.t("Time Trials", "Zeitrennen"), Lang.t("Breeding", "Zucht"), Lang.t("Food", "Futter")};
        int bx = x;
        for (int i = 0; i < names.length; i++) {
            int n = i;
            bx += Ui.button(g, font, frame, Ui.cut(font, names[i], (w - 12) / 5 - 14), bx, TOP + 3, page == i, () -> {
                page = n;
                scroll = 0;
            }) + 3;
        }
        int top = TOP + 24;
        g.enableScissor(x - 4, top, x + w + 4, bottom);
        frame.clip(top, bottom);
        int start = top + 2 - scroll;
        int end = switch (page) {
            case TRIALS -> drawTrials(g, x, start, w);
            case FOOD -> drawFood(g, x, start, w, top, bottom);
            default -> chosen == null ? empty(g, x, start, w)
                    : page == VALUES ? drawValues(g, x, start, w)
                    : page == PLAN ? drawPlan(g, x, start, w) : drawBreed(g, x, start, w);
        };
        frame.noClip();
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, end + scroll - bottom + 6));
        super.extractRenderState(g);
        frame.drawTooltip(g, font);
    }

    private int empty(GuiGraphicsExtractor g, int x, int y, int w) {
        return Ui.paragraph(g, font, Lang.t("No mount seen yet. Take the whistle, flute or ocarina into your inventory "
                        + "or open the Feeder in your Enclosure; WynnPath then reads the values from the tooltip.",
                "Noch kein Reittier gesehen. Nimm Pfeife, Flöte oder Okarina ins Inventar oder öffne den Feeder im "
                        + "Gehege; WynnPath liest die Werte dann aus dem Tooltip."), x, y, w, Ui.MUTED);
    }

    // ------------------------------------------------------------- Liste

    private void drawList(GuiGraphicsExtractor g, int x, int y, int w, int bottom) {
        List<Stable.Own> all = Stable.list(showHidden);
        int hidden = Store.state.mounts.size() - Stable.list(false).size();
        if (hidden > 0 || showHidden) {
            Ui.button(g, font, frame, showHidden ? Lang.t("Hide again", "Wieder ausblenden")
                    : Lang.t("Hidden: ", "Ausgeblendet: ") + hidden, x, bottom - 18, showHidden, () -> showHidden = !showHidden);
            bottom -= 21;
        }
        g.enableScissor(x - 2, y, x + w + 2, bottom);
        frame.clip(y, bottom);
        int cy = y - listScroll;
        for (Stable.Own o : all) {
            boolean hover = frame.hover(x, cy, w, 26);
            Ui.row(g, x, cy, w, 26, o.pinned ? Ui.GOLD : Ui.EDGE, o == chosen, hover);
            Ui.text(g, font, Ui.cut(font, (o.pinned ? "★ " : "") + o.name, w - 30), x + 6, cy + 4, o.hidden ? Ui.MUTED : Ui.TEXT);
            Ui.text(g, font, Ui.cut(font, o.animal() + " §7" + Stable.sum(o.limit) + "/" + o.potential, w - 30), x + 6, cy + 15, Ui.CYAN);
            frame.click(x, cy, w, 26, () -> {
                chosen = o;
                scroll = 0;
            });
            small(g, x + w - 22, cy + 3, "★", o.pinned ? Ui.GOLD : Ui.MUTED, Lang.t("Pin", "Anheften"), () -> o.pinned = !o.pinned);
            small(g, x + w - 11, cy + 3, o.hidden ? "+" : "–", Ui.MUTED, o.hidden ? Lang.t("Show again", "Wieder zeigen")
                    : Lang.t("Hide", "Ausblenden"), () -> o.hidden = !o.hidden);
            cy += 28;
        }
        frame.noClip();
        g.disableScissor();
        listScroll = Math.max(0, Math.min(listScroll, cy + listScroll - bottom));
    }

    private void small(GuiGraphicsExtractor g, int x, int y, String sign, int color, String tip, Runnable action) {
        boolean hover = frame.hover(x, y, 10, 10);
        Ui.text(g, font, sign, x + 1, y + 1, hover ? Ui.TEXT : color);
        if (hover) frame.tooltip(font, List.of(tip));
        frame.click(x, y, 10, 10, () -> {
            action.run();
            Store.changed();
        });
    }

    // ------------------------------------------------------------- Werte

    private int drawValues(GuiGraphicsExtractor g, int x, int y, int w) {
        Stable.Own o = chosen;
        Ui.text(g, font, Ui.cut(font, o.name + " §7" + o.animal() + " · " + o.colors, w), x, y, Ui.GOLD);
        y += 13;
        Ui.text(g, font, Ui.cut(font, Lang.t("Potential ", "Potenzial ") + "§e" + o.potential + "§r · " + Lang.t("average limit ",
                "Durchschnitts-Limit ") + "§e" + String.format("%.1f", Stable.sum(o.limit) / 8.0) + "§r · " + Lang.t("energy ",
                "Energie ") + "§a" + o.energy + "/" + o.energyMax, w), x, y, Ui.TEXT);
        y += 14;
        int nameW = 74;
        int numbers = font.width("000/000/000~") + 6;
        for (int i = 0; i < 8; i++) {
            int n = i;
            boolean focus = o.focus.contains(i);
            boolean hover = frame.hover(x - 2, y, w + 4, 13);
            Ui.row(g, x - 2, y, w + 4, 13, Stable.COLORS[i], focus, hover);
            Ui.text(g, font, Stable.statName(i, o.type), x + 5, y + 3, focus ? Ui.GOLD : Ui.TEXT);
            int bar = w - nameW - numbers - 4;
            int max = Math.max(1, o.max[i]);
            if (bar > 20) {
                int bx = x + nameW;
                g.fill(bx, y + 4, bx + bar, y + 9, 0xFF000000);
                g.fill(bx, y + 4, bx + bar * Math.min(max, o.limit[i]) / max, y + 9, Ui.alpha(Stable.COLORS[i], 90));
                g.fill(bx, y + 4, bx + bar * Math.min(max, o.level[i]) / max, y + 9, Stable.COLORS[i]);
            }
            String text = o.level[i] + "/" + o.limit[i] + "/" + o.max[i] + (o.guess ? "~" : "");
            Ui.text(g, font, text, x + w - font.width(text) - 2, y + 3, o.limit[i] >= o.max[i] ? Ui.GREEN : Ui.TEXT);
            if (hover) {
                frame.tooltip(font, List.of("§e" + Stable.statName(i, o.type), Lang.t("Current level / limit / maximum",
                        "Aktuell / Limit / Maximum"), "§7" + Lang.t("Click: focus for the plan", "Klick: Fokus für den Plan")));
            }
            frame.click(x - 2, y, w + 4, 13, () -> {
                if (!o.focus.remove(n)) o.focus.add(n);
                Store.changed();
            });
            y += 15;
        }
        y += 3;
        if (o.guess) {
            y = Ui.paragraph(g, font, Lang.t("~ The inventory tooltip hides the maximums; these are estimated. Open the Feeder once for the real ones.",
                    "~ Der Tooltip im Inventar verrät die Maxima nicht, sie sind geschätzt. Öffne einmal den Feeder für die echten."), x, y, w, Ui.YELLOW) + 4;
        }
        y = Ui.paragraph(g, font, Lang.t("Riding raises the level up to the limit, food raises the limit up to the maximum, "
                        + "breeding raises the maximum. Potential = all eight maximums added up.",
                "Reiten hebt den Wert bis zum Limit, Futter das Limit bis zum Maximum, Zucht das Maximum. "
                        + "Potenzial = alle acht Maxima zusammen."), x, y, w, Ui.MUTED) + 5;
        boolean sure = o.equals(armed) && System.currentTimeMillis() - armedAt < 4000;
        Ui.button(g, font, frame, sure ? Lang.t("Really?", "Wirklich?") : Lang.t("Forget this mount", "Reittier vergessen"), x, y, sure, () -> {
            if (sure) {
                Store.state.mounts.remove(o);
                Store.changed();
                chosen = Stable.main();
                armed = null;
            } else {
                armed = o;
                armedAt = System.currentTimeMillis();
            }
        });
        return y + 20;
    }

    // ------------------------------------------------------------- Plan

    private Stable.Plan plan() {
        Store.State s = Store.state;
        String key = System.identityHashCode(chosen) + "|" + chosen.seen + "|" + chosen.focus + "|" + s.mountGoal + "|" + s.mountTreat;
        if (!key.equals(planKey)) {
            planKey = key;
            plan = Stable.plan(chosen, s.mountGoal, s.mountTreat);
        }
        return plan;
    }

    private int drawPlan(GuiGraphicsExtractor g, int x, int y, int w) {
        Store.State s = Store.state;
        Stable.Own o = chosen;
        int bx = x + Ui.button(g, font, frame, s.mountGoal == Stable.BREED ? Lang.t("Goal: ready to breed", "Ziel: bereit zur Zucht")
                : o.focus.isEmpty() ? Lang.t("Goal: all limits full", "Ziel: alle Limits voll")
                : Lang.t("Goal: focus stats full", "Ziel: Fokus-Werte voll"), x, y, false, () -> {
            s.mountGoal = 1 - s.mountGoal;
            Store.changed();
        }) + 4;
        Ui.button(g, font, frame, "Hearty Kibble: " + new String[]{Lang.t("no", "nein"), "I", "I-II", "I-III"}[Math.floorMod(s.mountTreat, 4)],
                bx, y, s.mountTreat > 0, () -> {
                    s.mountTreat = (s.mountTreat + 1) % 4;
                    Store.changed();
                });
        y += 20;
        Stable.Plan p = plan();
        if (p.steps().isEmpty()) {
            return Ui.paragraph(g, font, p.done() ? Lang.t("Goal reached, nothing left to feed.", "Ziel erreicht, nichts mehr zu füttern.")
                    : Lang.t("No food helps here.", "Hier hilft kein Futter."), x, y, w, Ui.GREEN);
        }
        y = Ui.paragraph(g, font, p.feeds() + Lang.t(" feedings, about ", " Portionen, etwa ") + Mount.duration(p.minutes())
                + Lang.t(" of feeding time", " Futterzeit") + (p.done() ? "" : Lang.t(" (goal not reachable)", " (Ziel nicht erreichbar)")),
                x, y, w, Ui.CYAN) + 3;
        Ui.button(g, font, frame, Lang.t("Food to the shopping list", "Futter auf die Einkaufsliste"), x, y, false, () ->
                Stable.shopping(p).forEach(CraftScreen::want));
        y += 20;
        int n = 1;
        for (Stable.Step step : p.steps()) {
            if (step.food() == null) {
                y = Ui.paragraph(g, font, n++ + ". " + Lang.t("Ride until one stat reaches level ", "Reiten, bis ein Wert dieses Level erreicht: ")
                        + step.count(), x, y, w, Ui.YELLOW) + 2;
                continue;
            }
            int have = Game.playing() ? Storage.count(step.food().name, null) : 0;
            String right = Mount.duration(step.minutes());
            Ui.text(g, font, Ui.cut(font, n++ + ". " + step.count() + "× " + step.food().name, w - font.width(right) - 6), x, y,
                    have >= step.count() ? Ui.GREEN : Ui.TEXT);
            Ui.text(g, font, right, x + w - font.width(right), y, Ui.MUTED);
            if (frame.hover(x, y, w, 10)) {
                List<String> tip = new ArrayList<>(Stable.tip(step.food(), null));
                tip.add("§7" + Lang.t("You have: ", "Du hast: ") + "§f" + have);
                frame.tooltip(font, tip);
            }
            y += 10;
            y = Ui.paragraph(g, font, Stable.gains(step.gain(), o.type), x + 12, y, w - 12, Ui.MUTED) + 2;
        }
        y += 3;
        return Ui.paragraph(g, font, Lang.t("The plan always takes the food that gives the most per minute. A good way, but not proven "
                        + "to be the shortest. Time Trials and powerups come on top.",
                "Der Plan nimmt immer das Futter, das je Minute am meisten bringt. Ein guter Weg, aber nicht bewiesen der "
                        + "kürzeste. Zeitrennen und Powerups kommen obendrauf."), x, y, w, Ui.MUTED) + 4;
    }

    // ------------------------------------------------------------- Zeitrennen

    private int drawTrials(GuiGraphicsExtractor g, int x, int y, int w) {
        String mount = trialMount != null ? trialMount : chosen == null ? "" : chosen.animal();
        int bx = x;
        for (String m : new String[]{"", "Horse", "Wyvern", "Adasaur"}) {
            bx += Ui.button(g, font, frame, m.isEmpty() ? Lang.t("All", "Alle") : m, bx, y, m.equals(mount), () -> trialMount = m) + 3;
        }
        y += 20;
        Stable.Own own = chosen;
        for (Stable.Trial t : Stable.trials(own, Store.state.mountGoal, mount.isEmpty() ? null : mount)) {
            int worth = Stable.worth(t, own, Store.state.mountGoal);
            boolean done = own != null && Stable.doneToday(own, t);
            boolean hover = frame.hover(x - 2, y, w + 4, 26);
            Ui.row(g, x - 2, y, w + 4, 26, done ? Ui.MUTED : worth > 0 ? Ui.GREEN : Ui.EDGE, false, hover);
            String right = "S " + clock(t.ranks[2]);
            Ui.text(g, font, right, x + w - font.width(right) - 28, y + 4, Ui.GOLD);
            Ui.text(g, font, Ui.cut(font, t.name + " §7Lv " + t.level, w - font.width(right) - 40), x + 5, y + 4, done ? Ui.MUTED : Ui.TEXT);
            Ui.text(g, font, Ui.cut(font, Stable.gains(t.bonus, t.mount.toUpperCase(java.util.Locale.ROOT)) + " §7· " + t.place, w - 36), x + 5, y + 15,
                    worth > 0 && !done ? Ui.GREEN : Ui.MUTED);
            if (hover) frame.tooltip(font, card(t));
            if (t.pos != null) {
                frame.click(x - 2, y, w + 4, 26, () -> {
                    Data.Spot spot = new Data.Spot();
                    spot.kind = "trial";
                    spot.name = t.name;
                    spot.x = t.pos[0];
                    spot.y = t.pos[1];
                    spot.z = t.pos[2];
                    spot.level = t.level;
                    Spots.mark(spot);
                });
            }
            if (own != null && t.mount.equalsIgnoreCase(own.type)) {
                Ui.button(g, font, frame, done ? "✔" : "·", x + w - 20, y + 5, done, () -> {
                    if (done) own.trials.remove(t.name);
                    else own.trials.put(t.name, Stable.today());
                    Store.changed();
                });
                if (frame.hover(x + w - 20, y + 5, 18, 15)) {
                    frame.tooltip(font, List.of(Lang.t("Tick off today's bonus", "Bonus von heute abhaken")));
                }
            }
            y += 28;
        }
        return Ui.paragraph(g, font, Lang.t("Green: raises a limit you still need. The bonus counts once per mount and day from rank B on. "
                        + "Click marks the start. When the day resets is not documented; the ticks use your own date.",
                "Grün: hebt ein Limit, das dir noch fehlt. Der Bonus zählt einmal je Reittier und Tag ab Rang B. Klick markiert "
                        + "den Start. Wann der Tag umspringt, ist nicht belegt; die Haken richten sich nach deinem Datum."), x, y, w, Ui.MUTED) + 4;
    }

    private static String clock(int seconds) {
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    private static List<String> card(Stable.Trial t) {
        List<String> out = new ArrayList<>();
        out.add("§e" + t.name);
        out.add("§7" + t.mount + " · " + t.place + " · " + t.length + " · " + t.difficulty);
        if (t.quest != null) out.add("§c" + Lang.t("Needs: ", "Braucht: ") + t.quest);
        String[] rank = {"B", "A", "S", "S+"};
        for (int i = 0; i < rank.length; i++) {
            out.add("§6" + rank[i] + " §f" + clock(t.ranks[i]) + (i < t.rewards.size() ? " §7" + String.join(", ", t.rewards.get(i)) : ""));
        }
        out.add("§a" + Lang.t("Daily bonus: ", "Tagesbonus: ") + Stable.gains(t.bonus, t.mount.toUpperCase(java.util.Locale.ROOT)) + Lang.t(" limit", " Limit"));
        if (t.pos == null) out.add("§8" + Lang.t("No start position known", "Kein Startpunkt bekannt"));
        return out;
    }

    // ------------------------------------------------------------- Zucht

    private int drawBreed(GuiGraphicsExtractor g, int x, int y, int w) {
        Stable.Own o = chosen;
        int missing = Stable.BREED_SUM - Stable.sum(o.limit);
        y = Ui.paragraph(g, font, missing <= 0 ? "✔ " + o.name + Lang.t(" is ready to breed.", " ist bereit zur Zucht.")
                : o.name + Lang.t(" needs ", " fehlen noch ") + missing + Lang.t(" more limit points (average 20).",
                " Limit-Punkte (Durchschnitt 20)."), x, y, w, missing <= 0 ? Ui.GREEN : Ui.YELLOW) + 4;
        int open = Stable.sum(o.max) - Stable.sum(o.limit);
        if (missing <= 0 && open > 0) {
            y = Ui.paragraph(g, font, Lang.t("Better wait: ", "Besser noch warten: ") + open + Lang.t(
                    " limit points are still free. The foal's potential follows the limits, not the maximums.",
                    " Limit-Punkte sind noch frei. Das Potenzial des Jungtiers richtet sich nach den Limits, nicht nach den Maxima."), x, y, w, Ui.YELLOW) + 4;
        }
        Ui.text(g, font, Lang.t("Partners", "Partner"), x, y, Ui.GOLD);
        y += 12;
        List<Stable.Own> partners = Stable.partners(o);
        if (partners.isEmpty()) {
            y = Ui.paragraph(g, font, Lang.t("No second mount of this kind seen.", "Kein zweites Reittier dieser Art gesehen."), x, y, w, Ui.MUTED) + 3;
        }
        for (Stable.Own p : partners) {
            boolean ready = Stable.canBreed(p) || Stable.canBreed(o);
            Ui.row(g, x - 2, y, w + 4, 24, ready ? Ui.GREEN : Ui.EDGE, false, false);
            Ui.text(g, font, Ui.cut(font, p.name + " §7" + p.colors, w - 8), x + 5, y + 3, Ui.TEXT);
            Ui.text(g, font, Ui.cut(font, Lang.t("limits together Ø ", "Limits im Mittel ") + (Stable.sum(o.limit) + Stable.sum(p.limit)) / 2
                    + " §7· " + Lang.t("gap ", "Abstand ") + Stable.difference(o, p), w - 8), x + 5, y + 13, Ui.CYAN);
            y += 26;
        }
        y += 2;
        Ui.divider(g, x, y, w);
        y += 7;
        for (String line : new String[]{
                Lang.t("The first mount needs an average limit of at least 20 (not rounded). Breeding takes 6 hours and uses up both parents.",
                        "Das erste Reittier braucht ein Durchschnitts-Limit von mindestens 20 (nicht gerundet). Die Zucht dauert 6 Stunden und verbraucht beide Eltern."),
                Lang.t("Limit and potential of the foal: average of the parents' limits plus a bonus of unknown size. The parents' maximums do not count.",
                        "Limit und Potenzial des Jungtiers: Mittel der Eltern-Limits plus ein Bonus unbekannter Höhe. Die Maxima der Eltern zählen nicht."),
                Lang.t("So feed both to the maximum first and pair mounts whose limits are close together.",
                        "Also beide erst bis zum Maximum füttern und Tiere paaren, deren Limits nah beieinander liegen."),
                Lang.t("The current level comes from the better trained parent: training one of the two is enough.",
                        "Der aktuelle Wert kommt vom besser trainierten Elternteil: Es reicht, eins der beiden zu reiten."),
                Lang.t("Colours are mixed at random from both parents.", "Die Farben werden zufällig aus beiden Eltern gemischt.")}) {
            y = Ui.paragraph(g, font, "• " + line, x, y, w, Ui.TEXT) + 2;
        }
        return y + 2;
    }

    // ------------------------------------------------------------- Futter

    private int drawFood(GuiGraphicsExtractor g, int x, int y, int w, int top, int bottom) {
        Stable.Own o = chosen;
        List<Stable.Food> all = new ArrayList<>(Stable.table().kibble);
        List<Stable.Food> materials = new ArrayList<>(Stable.table().materials);
        java.util.Collections.reverse(materials);
        all.addAll(materials);
        for (Stable.Food f : all) {
            if (y + 24 >= top && y <= bottom) {
                boolean ok = o == null || f.level <= o.highest();
                boolean hover = frame.hover(x - 2, y, w + 4, 22);
                Ui.row(g, x - 2, y, w + 4, 22, f.add == null ? Ui.GOLD : Ui.EDGE, false, hover);
                int have = hover && Game.playing() ? Storage.count(f.name, null) : 0;
                Ui.text(g, font, Ui.cut(font, f.name + (f.level > 0 ? " §7Lv " + f.level : ""), w - 8), x + 5, y + 3, ok ? Ui.TEXT : Ui.RED);
                Ui.text(g, font, Ui.cut(font, f.add == null ? Stable.tip(f, null).get(0).replaceFirst("^§6[^§]*§f", "")
                        : Stable.gains(f.add, o == null ? null : o.type), w - 8), x + 5, y + 12, Ui.CYAN);
                if (hover) {
                    List<String> tip = new ArrayList<>(List.of("§e" + f.name));
                    tip.addAll(Stable.tip(f, o));
                    if (f.minutes > 0) tip.add("§7" + Lang.t("Feeding time: ", "Futterzeit: ") + Mount.duration(f.minutes));
                    tip.add("§7" + Lang.t("You have: ", "Du hast: ") + "§f" + have);
                    frame.tooltip(font, tip);
                }
            }
            y += 24;
        }
        return y;
    }

    // ------------------------------------------------------------- Eingaben

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        return event.isLeftMouse() && frame.press(event.x(), event.y()) || super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (x < leftW() + 8) listScroll = Math.max(0, listScroll - (int) (dy * 20));
        else scroll = Math.max(0, scroll - (int) (dy * 24));
        return true;
    }
}
