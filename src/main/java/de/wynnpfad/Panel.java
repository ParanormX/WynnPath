package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** Die kleine Übersicht in der Ecke des Inventars: nur das, was man als Nächstes tun muss. */
public final class Panel {
    private final Ui.Frame frame = new Ui.Frame();
    private List<Planner.Match> matches = List.of();
    private long matchedAt;

    private Planner.Match bestMatch() {
        if (System.currentTimeMillis() - matchedAt > 1000) {
            matchedAt = System.currentTimeMillis();
            List<String> owned = Game.ownedGear();
            matches = owned.isEmpty() ? List.of()
                    : Planner.matches(Game.cls(), owned, Game.unlockedAbilities(), Game.level(), Game.luxury());
        }
        return matches.isEmpty() ? null : matches.get(0);
    }

    /** Was die Übersicht zeigt. Wird höchstens zweimal pro Sekunde neu gerechnet, nicht bei jedem Bild. */
    private record Snapshot(Data.Build build, List<String[]> missing, int soonBand, List<String> soon, int[] points,
                            String next) {}

    private Snapshot snapshot;
    private long snapshotAt;

    private Snapshot snapshot(Data.Build build) {
        long now = System.currentTimeMillis();
        if (snapshot != null && snapshot.build() == build && now - snapshotAt < 500) return snapshot;
        snapshotAt = now;
        List<String[]> missing = missing(build);
        int soonBand = -1;
        List<String> soon = List.of();
        if (missing.isEmpty()) {
            List<String> owned = Game.ownedGear();
            for (int b = Planner.bandIndex(Game.level()) + 1; b < build.gear.length; b++) {
                List<String> wanted = Planner.wanted(build, b, Game.luxury(), owned);
                if (wanted.isEmpty()) continue;
                soonBand = b;
                soon = wanted;
                break;
            }
        }
        int[] points = Planner.skillPoints(build, Game.wornGear(), Game.level());
        String next = Planner.path(build, Game.unlockedAbilities()).add().stream().findFirst().orElse(null);
        snapshot = new Snapshot(build, missing, soonBand, soon, points, next);
        return snapshot;
    }

    private int percentOf(Data.Build build) {
        return matches.stream().filter(m -> m.build() == build).mapToInt(Planner.Match::percent).findFirst().orElse(0);
    }

    public boolean press(double x, double y) {
        return frame.press(x, y);
    }

    /** left/top = linke obere Ecke des Inventarfensters. */
    public void draw(GuiGraphicsExtractor g, Font font, int screenW, int left, int top, int mouseX, int mouseY) {
        frame.start(mouseX, mouseY);
        if (!Game.playing()) return;
        int w = Math.min(160, left - 12);
        boolean right = Store.state.panelRight;
        // Solange die Vergleichskarte auf derselben Seite steht, macht die Übersicht Platz
        boolean covered = InfoCard.visible() && InfoCard.onLeft() != right;

        // Der Knopf sitzt immer links neben dem Inventar, auf Höhe der Taschen
        int buttonX = Math.max(2, left - Ui.ICON_SIZE - 6);
        int buttonY = top + 132;
        if (!covered) {
            Ui.iconButton(g, frame, buttonX, buttonY, () -> {
                if (w < 100) {
                    McUtils.setScreen(new HubScreen());
                } else {
                    Store.state.panel = !Store.state.panel;
                    Store.changed();
                }
            });
            if (frame.hover(buttonX, buttonY, Ui.ICON_SIZE, Ui.ICON_SIZE)) {
                frame.tooltip(font, List.of("§6WynnPath", Store.state.panel
                        ? Lang.t("Click: close overview", "Klick: Übersicht schließen")
                        : Lang.t("Click: open overview", "Klick: Übersicht öffnen")));
            }
        }
        if (w < 100 || !Store.state.panel || covered) {
            frame.drawTooltip(g, font);
            return;
        }
        int x = right ? screenW - w - 5 : 5;
        int y = 5;
        Data.Build build = Game.followed();
        Snapshot snap = build == null ? null : snapshot(build);
        List<String[]> missing = snap == null ? List.of() : snap.missing();
        Planner.Match best = bestMatch();
        // Vorschlag nur, wenn er deutlich besser zum Getragenen passt als das Ziel
        boolean suggest = best != null && (build == null
                || (best.build() != build && best.percent() >= percentOf(build) + 15));
        int extra = suggest ? 39 : 0;
        int h = build == null ? 78 + extra : 133 + Math.max(1, Math.min(4, missing.size())) * 11 + extra;
        Ui.panel(g, x, y, w, h);
        int cx = x + 7;
        int cy = y + 7;
        Ui.text(g, font, "WYNNPATH", cx, cy, Ui.GOLD);
        Ui.button(g, font, frame, "x", x + w - 21, y + 4, false, () -> {
            Store.state.panel = false;
            Store.changed();
        });
        cy += 12;
        String cls = Game.cls();
        Ui.text(g, font, Ui.cut(font, Character.toUpperCase(cls.charAt(0)) + cls.substring(1) + " · Level "
                + Game.level(), w - 14), cx, cy, Ui.MUTED);
        cy += 10;
        Ui.divider(g, cx, cy, w - 14);
        cy += 9;
        if (suggest) {
            Ui.text(g, font, Lang.t("Your gear fits best:", "Zu deinem Stand passt:"), cx, cy, Ui.CYAN);
            cy += 11;
            Ui.text(g, font, Ui.cut(font, best.build().name() + " " + best.percent() + "%", w - 14), cx, cy, Ui.TEXT);
            if (frame.hover(cx, cy, w - 14, 10)) {
                frame.tooltip(font, List.of("§e" + best.build().name(), best.build().how()));
            }
            cy += 11;
            Ui.button(g, font, frame, Lang.t("★ Follow this", "★ Diesem folgen"), cx, cy, true, () -> {
                Store.Character c = Store.character(Game.characterId());
                c.build = best.build().id;
                Store.changed();
            });
            cy += 17;
        }
        if (build == null) {
            Ui.text(g, font, Lang.t("You follow no build.", "Du folgst keinem Build."), cx, cy, Ui.TEXT);
            cy += 13;
            Ui.button(g, font, frame, Lang.t("Browse builds", "Builds ansehen"), cx, cy, false,
                    () -> McUtils.setScreen(new HubScreen()));
            frame.drawTooltip(g, font);
            return;
        }
        Ui.text(g, font, Lang.t("Target build (your goal):", "Ziel-Build (dein Ziel):"), cx, cy, Ui.MUTED);
        cy += 11;
        g.item(Ui.icon(build.icon), cx - 1, cy - 2);
        Ui.text(g, font, Ui.cut(font, build.name(), w - 46), cx + 18, cy + 2, Ui.TEXT);
        if (frame.hover(cx, cy - 2, w - 34, 16)) frame.tooltip(font, List.of("§e" + build.name(), build.how()));
        Ui.button(g, font, frame, "✖", x + w - 23, cy - 2, false, Game::unfollow);
        if (frame.hover(x + w - 23, cy - 2, 16, 15)) {
            frame.tooltip(font, List.of(Lang.t("Stop following this build", "Diesem Build nicht mehr folgen")));
        }
        cy += 18;

        Ui.text(g, font, missing.isEmpty() ? Lang.t("✔ Gear complete", "✔ Ausrüstung komplett")
                : Lang.t("Still missing for it:", "Dafür fehlt dir noch:"), cx, cy, missing.isEmpty() ? Ui.GREEN : Ui.GOLD);
        cy += 11;
        for (int i = 0; i < Math.min(4, missing.size()); i++) {
            String[] m = missing.get(i);
            Data.Item item = Data.items.get(m[1]);
            boolean later = item.level > Game.level();
            String line = m[0] + ": " + m[1] + (later ? " (Lv " + item.level + ")" : "");
            Ui.text(g, font, Ui.cut(font, line, w - 14), cx, cy, later ? Ui.MUTED : Ui.tierColor(item.tier));
            if (frame.hover(cx, cy, w - 14, 10)) frame.tooltip(font, Ui.itemInfo(m[1]));
            cy += 11;
        }
        if (missing.isEmpty()) {
            // Alles da: zeigen, was als Nächstes kommt
            int b = snap.soonBand();
            if (b >= 0) {
                List<String> soon = snap.soon();
                Ui.text(g, font, Ui.cut(font, "Lv " + Data.bands[b][0] + ": " + String.join(", ", soon), w - 14),
                        cx, cy, Ui.MUTED);
                if (frame.hover(cx, cy, w - 14, 10)) {
                    List<String> lines = new ArrayList<>();
                    lines.add("§e" + Lang.t("Next from level ", "Als Nächstes ab Level ") + Data.bands[b][0]);
                    soon.forEach(n -> lines.add("§f" + n));
                    frame.tooltip(font, lines);
                }
            }
            cy += 11;
        }
        cy += 2;

        int[] points = snap.points();
        String[] shortNames = Lang.de() ? new String[]{"St", "Ge", "In", "Ve", "Ag"}
                : new String[]{"Str", "Dex", "Int", "Def", "Agi"};
        int step = (w - 14) / 5;
        for (int a = 0; a < 5; a++) {
            Ui.text(g, font, shortNames[a], cx + a * step, cy, Ui.MUTED);
            Ui.text(g, font, points == null ? "-" : String.valueOf(points[a]), cx + a * step, cy + 10, Ui.TEXT);
        }
        if (frame.hover(cx, cy, w - 14, 20)) {
            frame.tooltip(font, List.of("§e" + Lang.t("Your skill points", "So gehören deine Skillpunkte"),
                    Lang.t("Fitted to the gear you wear now.", "Passend zu dem, was du gerade trägst.")));
        }
        cy += 22;

        String next = snap.next();
        Ui.text(g, font, Ui.cut(font, next == null ? Lang.t("✔ Abilities up to date", "✔ Fähigkeiten aktuell")
                : Lang.t("Next: ", "Fähigkeit: ") + next, w - 14), cx, cy, next == null ? Ui.GREEN : Ui.TEXT);
        if (next != null && frame.hover(cx, cy, w - 14, 10)) {
            frame.tooltip(font, List.of("§e" + next, Data.abilities.get(build.cls).getOrDefault(next, "")));
        }
        cy += 13;

        int bx = cx;
        bx += Ui.button(g, font, frame, "Hub", bx, cy, false, () -> McUtils.setScreen(new HubScreen())) + 3;
        String auto = Lang.t("Auto-skill", "Auto-Skillen");
        Ui.button(g, font, frame, auto, bx, cy, true, () -> Actions.apply(true, true));
        if (frame.hover(bx, cy, font.width(auto) + 14, 15)) {
            frame.tooltip(font, List.of(Lang.t("One click: skill points and ability tree for this build.",
                    "Ein Klick: Skillpunkte und Ability-Baum für diesen Build.")));
        }
        frame.drawTooltip(g, font);
    }

    /** Teile der aktuellen Levelstufe, die noch nicht getragen werden: {Platz, Name}. */
    static List<String[]> missing(Data.Build build) {
        String[] target = build.gear[Planner.bandIndex(Game.level())][Game.luxury() ? 1 : 0];
        List<String> worn = new ArrayList<>(Game.wornGear());
        List<String> owned = Game.ownedGear();
        List<String[]> out = new ArrayList<>();
        for (String name : target) {
            if (name == null || worn.remove(name)) continue;
            if (Planner.isWeapon(Data.items.get(name).slot) && owned.contains(name)) continue;
            out.add(new String[]{Ui.slotName(Data.items.get(name).slot), name});
        }
        // Was man schon anziehen darf, zuerst
        out.sort((a, b) -> Boolean.compare(Data.items.get(a[1]).level > Game.level(),
                Data.items.get(b[1]).level > Game.level()));
        return out;
    }
}
