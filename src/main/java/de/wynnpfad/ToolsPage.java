package de.wynnpfad;

import com.wynntils.core.components.Models;
import com.wynntils.models.profession.type.ProfessionType;
import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** Hub-Seite „Werkzeuge“: Raid-Buch, Berufe, Einkaufsliste, HUD und Warnungen, Chat. Copyright (c) 2026 WynnPath. */
final class ToolsPage {
    static final int RAIDS = 0;
    static final int JOBS = 1;
    static final int WANTS = 2;
    static final int HUD = 3;
    static final int CHAT = 4;
    static final int GUILD = 5;
    static final int ANNI = 6;
    static final int TRADE = 7;
    static int tab;
    /** Eingaben der Seite; die Felder selbst legt der Hub an. */
    static String wantText = "";
    static String chatQuery = "";
    static String raidQuery = "";
    /** Raid-Liste: Zeitraum (Tage, 0 = alle), Ergebnis (siehe Raids.list), aufgeklappter Lauf / Raid. */
    private static final int[] DAYS = {0, 1, 7, 30};
    private static int raidDays;
    private static int raidResult;
    private static Raids.Run openRun;
    private static String openRaid = "";
    /** Zweiter Klick innerhalb von vier Sekunden bestätigt (Löschen, Zurücksetzen). */
    private static Object armed;
    private static long armedAt;

    private ToolsPage() {}

    /** Zeichnet die Seite und gibt zurück, wie weit sie höchstens scrollen kann. */
    static int draw(GuiGraphicsExtractor g, Font font, Ui.Frame frame, HubScreen hub, int width, int height,
                    int scroll, Runnable reopen) {
        Ui.panel(g, 6, 38, width - 12, height - 50);
        String[] names = {Lang.t("Raids", "Raids"), Lang.t("Professions", "Berufe"),
                Lang.t("Shopping list", "Einkaufsliste"), "HUD", "Chat", Lang.t("Guild", "Gilde"), "Annihilation",
                Lang.t("Trades", "Handel")};
        int x = 14;
        for (int i = 0; i < names.length; i++) {
            int n = i;
            x += Ui.button(g, font, frame, names[i], x, 46, tab == i, () -> {
                tab = n;
                reopen.run();
            }) + 4;
        }
        int top = tab == JOBS || tab == GUILD || tab == ANNI || tab == TRADE ? 68 : 88;
        int bottom = height - 14;
        if (tab == RAIDS) raidFilter(g, font, frame, 16 + raidBox(width) + 8, 68);
        g.enableScissor(8, top, width - 8, bottom);
        frame.clip(top, bottom);
        int w = width - 32;
        int end = switch (tab) {
            case RAIDS -> raids(g, font, frame, 16, top + 2 - scroll, w, top, bottom);
            case JOBS -> jobs(g, font, frame, 16, top + 2 - scroll, w);
            case WANTS -> wants(g, font, frame, 16, top + 2 - scroll, w, reopen);
            case TRADE -> trades(g, font, frame, 16, top + 2 - scroll, w);
            case ANNI -> anni(g, font, frame, 16, top + 2 - scroll, w);
            case GUILD -> guild(g, font, frame, 16, top + 2 - scroll, w);
            case HUD -> hud(g, font, frame, hub, 16, top + 2 - scroll, w);
            default -> chat(g, font, frame, 16, top + 2 - scroll, w, top, bottom);
        };
        frame.noClip();
        g.disableScissor();
        return Math.max(0, end + scroll - bottom + 6);
    }

    // ------------------------------------------------------------- Raids

    // ------------------------------------------------------------- Handel

    private static int trades(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y, int w) {
        var s = Store.state;
        int sold = Trades.open(true);
        int bought = Trades.open(false);
        boolean waiting = sold + bought + s.soldAway > 0;
        Ui.text(g, font, waiting ? Lang.t("Waiting in the trade market", "Liegt im Handelsmarkt bereit") : Lang.t("Nothing to collect", "Nichts abzuholen"),
                x, y, Ui.GOLD);
        y += 13;
        if (sold > 0) y = tradeLine(g, font, "§a" + sold + " §f" + Lang.t("finished sales: collect the emeralds", "fertige Verkäufe: Smaragde abholen"), x, y, w);
        if (bought > 0) y = tradeLine(g, font, "§b" + bought + " §f" + Lang.t("finished purchases: collect the items", "fertige Käufe: Items abholen"), x, y, w);
        if (s.soldAway > 0) y = tradeLine(g, font, "§a" + s.soldAway + " §f" + Lang.t("items sold while you were away", "Items verkauft, während du weg warst"), x, y, w);
        y = Ui.paragraph(g, font, Lang.t("Read from your chat messages. Opening your trades in the trade market clears the marks. The chat does not name "
                + "the amount, so there is no sum here.", "Aus deinen Chat-Meldungen gelesen. Öffnest du im Handelsmarkt deine Angebote, sind die Zeichen "
                + "weg. Den Betrag nennt der Chat nicht, darum steht hier keine Summe."), x, y + 2, w, Ui.MUTED) + 4;
        Ui.divider(g, x, y, w);
        y += 9;
        var list = Trades.latest();
        Ui.text(g, font, Lang.t("History", "Verlauf") + " (" + list.size() + ")", x, y, Ui.GOLD);
        if (!list.isEmpty()) {
            Ui.button(g, font, frame, armed == s.deals ? Lang.t("Really clear?", "Wirklich leeren?") : Lang.t("Clear", "Leeren"), x + 120, y - 4, armed == s.deals, () -> {
                if (armed == s.deals && System.currentTimeMillis() - armedAt < 4000) {
                    s.deals.clear();
                    armed = null;
                    Store.changed();
                } else {
                    armed = s.deals;
                    armedAt = System.currentTimeMillis();
                }
            });
        }
        y += 14;
        for (Trades.Deal d : list) {
            Ui.row(g, x, y, w, 13, d.sold ? Ui.GREEN : Ui.CYAN, false, false);
            String left = (d.open ? "§e● " : "") + (d.sold ? "§a" + Lang.t("Sold", "Verkauft") : "§b" + Lang.t("Bought", "Gekauft")) + " §f" + d.item;
            String when = Ui.age(d.time);
            Ui.text(g, font, Ui.cut(font, left, w - font.width(when) - 18), x + 6, y + 3, Ui.TEXT);
            Ui.text(g, font, when, x + w - font.width(when) - 5, y + 3, Ui.MUTED);
            y += 15;
        }
        return y + 4;
    }

    private static int tradeLine(GuiGraphicsExtractor g, Font font, String text, int x, int y, int w) {
        Ui.text(g, font, Ui.cut(font, text, w), x, y, Ui.TEXT);
        return y + 11;
    }

    // ------------------------------------------------------------- Annihilation

    private static int anni(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y, int w) {
        var s = Store.state;
        long now = System.currentTimeMillis();
        long at = Anni.at(now);
        long guess = Anni.guess(s.anniSeen, now);
        String head = at != 0 ? Lang.t("Next: ", "Nächste: ") + when(at) + " (" + Anni.left(now) + ")"
                : guess != 0 ? Lang.t("Next, estimated: about ", "Nächste, geschätzt: etwa ") + when(guess)
                : Lang.t("Next date unknown", "Nächster Termin unbekannt");
        Ui.text(g, font, Ui.cut(font, head, w), x, y, Ui.GOLD);
        y = Ui.paragraph(g, font, Lang.t("Announced dates come from the chat and the official API. The estimate uses the gap between "
                + "earlier dates (about 3 days 7 hours) and can be wrong.", "Angekündigte Termine kommen aus dem Chat und der offiziellen "
                + "API. Die Schätzung nutzt den Abstand früherer Termine (etwa 3 Tage 7 Stunden) und kann falsch sein."),
                x, y + 13, w, Ui.MUTED) + 6;
        toggle(g, font, frame, Lang.t("Annihilation clock", "Annihilation-Uhr"), s.anniHud, x, y, () -> s.anniHud = !s.anniHud);
        y += 18;
        toggle(g, font, frame, Lang.t("Annihilation as a bar at the top", "Annihilation als Leiste oben"), s.anniBar, x, y, () -> s.anniBar = !s.anniBar);
        y += 18;
        int[] steps = {0, 1, 2, 5, 10, 15};
        int i = 0;
        while (i < steps.length - 1 && steps[i] < s.anniSound) i++;
        int next = steps[(i + 1) % steps.length];
        Ui.button(g, font, frame, Lang.t("Sound before: ", "Ton vorher: ") + (s.anniSound == 0 ? Lang.t("OFF", "AUS") : s.anniSound + " min"), x, y, s.anniSound > 0, () -> {
            s.anniSound = next;
            Store.changed();
        });
        y += 22;
        Ui.divider(g, x, y, w);
        y += 9;
        Ui.text(g, font, Lang.t("Meeting point: ", "Treffpunkt: ") + "§f" + Anni.MEET[0] + " " + Anni.MEET[1] + " " + Anni.MEET[2], x, y, Ui.GOLD);
        y += 13;
        int bx = x;
        bx += Ui.button(g, font, frame, "◎ " + Lang.t("Waypoint", "Wegpunkt"), bx, y, false, () -> Spots.mark(Anni.meeting())) + 4;
        Ui.button(g, font, frame, Lang.t("Show on the map", "Auf der Karte zeigen"), bx, y, false,
                () -> McUtils.setScreen(MapScreen.at(McUtils.screen(), Anni.CENTER[0], Anni.CENTER[2])));
        y += 18;
        bx = x;
        bx += Ui.button(g, font, frame, Lang.t("To the guild", "An die Gilde"), bx, y, false, () -> Suggest.compose(Suggest.channel(Anni.share(now), true))) + 4;
        bx += Ui.button(g, font, frame, Lang.t("To the party", "An die Party"), bx, y, false, () -> Suggest.compose(Suggest.channel(Anni.share(now), false))) + 4;
        Ui.button(g, font, frame, Lang.t("Copy", "Kopieren"), bx, y, false, () -> McUtils.mc().keyboardHandler.setClipboard(Anni.share(now)));
        return y + 22;
    }

    // ------------------------------------------------------------- Gilde

    private static String myGuild = "";
    private static int territories = 5;
    private static int scale;

    /** Angriffe, Kriege der letzten sieben Tage, Saison-Rechner und (nach Klick) die Saison der eigenen Gilde. */
    private static int guild(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y, int w) {
        var s = Store.state;
        toggle(g, font, frame, Lang.t("Announced attacks on screen", "Angekündigte Angriffe am Bildschirm"), Hud.on("attacks"), x, y, () -> Hud.toggle("attacks"));
        y += 18;
        toggle(g, font, frame, Lang.t("Tower and damage during a war", "Turm und Schaden im Krieg"), Hud.on("war"), x, y, () -> Hud.toggle("war"));
        y += 18;
        toggle(g, font, frame, Lang.t("Light beam at the next attack", "Lichtsäule am nächsten Angriff"), s.warBeam, x, y, () -> s.warBeam = !s.warBeam);
        y += 18;
        toggle(g, font, frame, Lang.t("Estimates on the guild map", "Schätzwerte auf der Gildenkarte"), s.warEstimate, x, y, () -> s.warEstimate = !s.warEstimate);
        y += 20;
        Ui.divider(g, x, y, w);
        y += 9;
        var attacks = Game.playing() ? War.attacks() : List.<com.wynntils.models.territories.TerritoryAttackTimer>of();
        Ui.text(g, font, Lang.t("Announced attacks", "Angekündigte Angriffe") + " (" + attacks.size() + ")", x, y, Ui.GOLD);
        y += 13;
        for (var t : attacks) {
            var at = War.center(t.territoryName());
            Ui.text(g, font, Ui.cut(font, "§e" + War.clock(t.asSeconds()) + " §f" + t.territoryName() + t.defense().map(d -> " "
                    + d.getDefenceColor() + d.getAsString()).orElse(""), w - 60), x, y + 4, Ui.TEXT);
            if (at != null) {
                String target = "◎ " + Lang.t("Target", "Ziel");
                Ui.button(g, font, frame, target, x + w - font.width(target) - 16, y, false, () -> {
                    Data.Spot spot = new Data.Spot();
                    spot.kind = "mark";
                    spot.name = t.territoryName();
                    spot.x = at.x();
                    spot.y = at.y();
                    spot.z = at.z();
                    Spots.mark(spot);
                });
            }
            y += 17;
        }
        y += 4;
        var wars = War.recent();
        long won = wars.stream().filter(War::won).count();
        Ui.text(g, font, Lang.t("My wars in 7 days: ", "Meine Kriege in 7 Tagen: ") + wars.size() + " §7(" + won
                + Lang.t(" towers destroyed)", " Türme zerstört)"), x, y, Ui.GOLD);
        y += 13;
        if (wars.isEmpty()) {
            y = Ui.paragraph(g, font, Lang.t("Wynntils keeps every war you take part in; they appear here.",
                    "Wynntils merkt sich jeden Krieg, an dem du teilnimmst; er steht dann hier."), x, y, w, Ui.MUTED);
        }
        for (var war : wars.subList(0, Math.min(40, wars.size()))) {
            String right = when(war.endedTimestamp());
            Ui.text(g, font, right, x + w - font.width(right) - 2, y, Ui.MUTED);
            Ui.text(g, font, Ui.cut(font, (War.won(war) ? "§a✔ §f" : "§c✖ §f") + war.territory() + " §7" + war.ownerGuild(),
                    w - font.width(right) - 10), x, y, Ui.TEXT);
            y += 11;
        }
        y += 6;
        Ui.divider(g, x, y, w);
        y += 9;
        Ui.text(g, font, Lang.t("Season rating per hour", "Saison-Wertung je Stunde"), x, y, Ui.GOLD);
        y += 12;
        int bx = x;
        Ui.text(g, font, Lang.t("Territories: ", "Gebiete: ") + territories, bx, y + 4, Ui.TEXT);
        bx += font.width(Lang.t("Territories: ", "Gebiete: ") + "000") + 6;
        for (int d : new int[]{-10, -1, 1, 10}) {
            bx += Ui.button(g, font, frame, (d > 0 ? "+" : "") + d, bx, y, false, () -> territories = Math.max(0, Math.min(400, territories + d))) + 2;
        }
        Ui.button(g, font, frame, Lang.t("Season factor ", "Saison-Faktor ") + "×" + Season.SCALES[scale], bx + 4, y, false,
                () -> scale = (scale + 1) % Season.SCALES.length);
        y += 18;
        Ui.text(g, font, "≈ " + Lookup.count(Math.round(Season.hourly(territories, Season.SCALES[scale]))) + " SR/h §7· "
                + Lang.t("capture ", "Eroberung ") + Math.round(40 * Season.SCALES[scale]) + " SR", x, y, Ui.GREEN);
        y += 12;
        y = Ui.paragraph(g, font, Lang.t("The factor rises during the season (usually 1.5, 2, 3, 5, 10); Wynncraft sets it by hand.",
                "Der Faktor steigt im Lauf der Saison (meist 1,5, 2, 3, 5, 10); Wynncraft setzt ihn von Hand."), x, y, w, Ui.MUTED) + 6;
        String mine = com.wynntils.core.components.Models.Guild.getGuildName();
        if (mine == null || mine.isEmpty()) {
            return Ui.paragraph(g, font, Lang.t("You are in no guild, or Wynntils does not know it yet.",
                    "Du bist in keiner Gilde, oder Wynntils kennt sie noch nicht."), x, y, w, Ui.MUTED) + 4;
        }
        if (!mine.equals(myGuild)) {
            Ui.button(g, font, frame, Lang.t("Load the season of ", "Saison laden: ") + mine, x, y, true, () -> myGuild = mine);
            return y + 20;
        }
        Lookup.Result r = Lookup.get(Lookup.Kind.GUILD, mine);
        if (r.data() == null && r.error() != null) return Ui.paragraph(g, font, r.error(), x, y, w, Ui.RED) + 4;
        if (r.data() == null) return Ui.paragraph(g, font, Lang.t("Loading from the Wynncraft API …", "Lade von der Wynncraft-API …"), x, y, w, Ui.MUTED) + 4;
        return Season.draw(g, font, r.data(), x, y, w);
    }

    static int raidBox(int width) {
        return Math.max(90, Math.min(220, width - 260));
    }

    /** Neben dem Suchfeld: Zeitraum und Ergebnis, je Klick eins weiter. */
    private static void raidFilter(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y) {
        String days = switch (DAYS[raidDays]) {
            case 0 -> Lang.t("All time", "Alle Tage");
            case 1 -> Lang.t("24 hours", "24 Stunden");
            default -> DAYS[raidDays] + Lang.t(" days", " Tage");
        };
        x += Ui.button(g, font, frame, days, x, y, raidDays != 0, () -> raidDays = (raidDays + 1) % DAYS.length) + 4;
        String result = raidResult == 0 ? Lang.t("Done and failed", "Alle Läufe")
                : raidResult == 1 ? Lang.t("Done", "Geschafft") : Lang.t("Failed", "Gescheitert");
        Ui.button(g, font, frame, result, x, y, raidResult != 0, () -> raidResult = (raidResult + 1) % 3);
    }

    private static boolean armed(Object what) {
        return what.equals(armed) && System.currentTimeMillis() - armedAt < 4000;
    }

    /** Knopf, der erst beim zweiten Klick wirkt; gibt die Breite zurück. */
    private static int confirmButton(GuiGraphicsExtractor g, Font font, Ui.Frame frame, String label, Object what, int x,
                                     int y, Runnable action) {
        boolean sure = armed(what);
        return Ui.button(g, font, frame, sure ? Lang.t("Really?", "Wirklich?") : label, x, y, sure, () -> {
            if (armed(what)) {
                armed = null;
                action.run();
            } else {
                armed = what;
                armedAt = System.currentTimeMillis();
            }
        });
    }

    private static final java.time.format.DateTimeFormatter WHEN =
            java.time.format.DateTimeFormatter.ofPattern("dd.MM.yy HH:mm");

    private static String when(long at) {
        return WHEN.format(java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()));
    }

    private static int raids(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y, int w, int top,
                             int bottom) {
        int bx = x + w - font.width(Lang.t("Start again", "Neu beginnen")) - 14;
        Ui.button(g, font, frame, Lang.t("Start again", "Neu beginnen"), bx, y, false, Raids::newSession);
        Ui.text(g, font, Ui.cut(font, Lang.t("This session: ", "Diese Sitzung: ") + Raids.sessionText(), bx - x - 6), x,
                y + 4, Ui.TEXT);
        y += 22;
        long since = DAYS[raidDays] == 0 ? 0 : System.currentTimeMillis() - DAYS[raidDays] * 86_400_000L;
        var all = Raids.summary(since);
        if (Store.state.raids.isEmpty()) {
            return Ui.paragraph(g, font, Lang.t("No raid counted yet. Finish one and it shows up here with time, "
                    + "average and best run.", "Noch kein Raid gezählt. Nach dem ersten stehen hier Zeit, Durchschnitt "
                    + "und bester Lauf."), x, y, w, Ui.MUTED);
        }
        String[] head = {Lang.t("Done", "Geschafft"), Lang.t("Failed", "Gescheitert"), Lang.t("Best", "Beste"), "Ø",
                Lang.t("Last", "Letzte")};
        int nameW = Math.min(170, w * 2 / 5);
        int col = (w - nameW) / head.length;
        Ui.text(g, font, Lang.t("Raid (click: rooms)", "Raid (Klick: Räume)"), x, y, Ui.GOLD);
        for (int i = 0; i < head.length; i++) {
            Ui.text(g, font, Ui.cut(font, head[i], col - 4), x + nameW + i * col, y, Ui.GOLD);
        }
        y += 12;
        for (Raids.Sum s : all.values()) {
            boolean open = s.raid().equals(openRaid);
            Ui.row(g, x - 4, y - 2, w + 8, 14, Ui.EDGE, open, frame.hover(x - 4, y - 2, w + 8, 14));
            Ui.text(g, font, Ui.cut(font, (open ? "▾ " : "▸ ") + s.raid(), nameW - 6), x + 2, y + 1, Ui.TEXT);
            String[] cells = {String.valueOf(s.done()), String.valueOf(s.failed()), Raids.time(s.best()),
                    Raids.time(s.average()), Raids.time(s.last())};
            for (int i = 0; i < cells.length; i++) {
                Ui.text(g, font, cells[i], x + nameW + i * col, y + 1, i == 1 && s.failed() > 0 ? Ui.RED
                        : i == 2 ? Ui.GREEN : Ui.TEXT);
            }
            frame.click(x - 4, y - 2, w + 8, 14, () -> openRaid = open ? "" : s.raid());
            y += 15;
            if (open) y = rooms(g, font, frame, s.raid(), x + 10, y + 2, w - 10);
        }
        Ui.divider(g, x, y, w);
        y += 9;
        try {
            Ui.text(g, font, Lang.t("Raids without a mythic aspect: ", "Raids ohne mythischen Aspekt: ")
                    + Models.Raid.getRaidsWithoutMythicAspect(), x, y, Ui.MUTED);
            y += 11;
            Ui.text(g, font, Lang.t("Raids without a mythic tome: ", "Raids ohne mythischen Tome: ")
                    + Models.Raid.getRaidsWithoutMythicTome(), x, y, Ui.MUTED);
            y += 13;
        } catch (RuntimeException ignored) {
            // ohne Zähler geht die Seite trotzdem
        }
        y = loot(g, font, frame, x, y, w, since);
        List<Raids.Run> runs = Raids.list(raidQuery, since, raidResult);
        Ui.text(g, font, Lang.t("Runs: ", "Läufe: ") + runs.size() + " §7" + Lang.t("(click opens one)",
                "(Klick klappt auf)"), x, y, Ui.GOLD);
        y += 13;
        for (Raids.Run r : runs) {
            boolean open = r == openRun;
            if (y + 14 >= top && y <= bottom) {
                Ui.row(g, x - 4, y, w + 8, 13, r.ok ? Ui.GREEN : Ui.RED, open, frame.hover(x - 4, y, w + 8, 13));
                String right = (r.ok ? "" : Lang.t("failed ", "gescheitert ")) + Raids.time(r.ms);
                Ui.text(g, font, Ui.cut(font, when(r.at) + " §7· §f" + r.raid, w - font.width(right) - 14), x + 2, y + 3,
                        Ui.TEXT);
                Ui.text(g, font, right, x + w - font.width(right), y + 3, r.ok ? Ui.GOLD : Ui.RED);
                frame.click(x - 4, y, w + 8, 13, () -> openRun = open ? null : r);
            }
            y += 14;
            if (open) y = run(g, font, frame, r, x + 10, y + 2, w - 10);
        }
        return y;
    }

    private static String openLoot = "";

    /** Beute aus selbst geöffneten Kisten, nach Art; Klick zeigt die einzelnen Dinge. Gilt für den aufgeklappten Raid. */
    private static int loot(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y, int w, long since) {
        int chests = Loot.count(Store.state.raidLoot, openRaid, since);
        Ui.text(g, font, Ui.cut(font, Lang.t("Loot from my chests: ", "Beute aus meinen Kisten: ") + chests
                + (openRaid.isEmpty() ? "" : " §7" + openRaid), w), x, y, Ui.GOLD);
        y += 13;
        if (chests == 0) {
            return Ui.paragraph(g, font, Lang.t("WynnPath counts what lies in a raid chest while you have it open.",
                    "WynnPath zählt mit, was in einer Raid-Kiste liegt, solange du sie offen hast."), x, y, w, Ui.MUTED) + 5;
        }
        for (var e : Loot.sum(Store.state.raidLoot, openRaid, since).entrySet()) {
            String kind = e.getKey();
            boolean list = !kind.equals("emerald");
            boolean open = list && kind.equals(openLoot);
            String text = Loot.brief(kind, e.getValue());
            Ui.row(g, x - 4, y, w + 8, 13, Ui.EDGE, open, list && frame.hover(x - 4, y, w + 8, 13));
            Ui.text(g, font, (open ? "▾ " : list ? "▸ " : "  ") + Loot.name(kind), x + 2, y + 3, Ui.TEXT);
            Ui.text(g, font, text, x + w - font.width(text), y + 3, Ui.GREEN);
            if (list) frame.click(x - 4, y, w + 8, 13, () -> openLoot = open ? "" : kind);
            y += 14;
            if (!open) continue;
            for (var item : e.getValue().entrySet()) {
                int cut = item.getKey().indexOf('|');
                String count = "×" + item.getValue();
                Ui.text(g, font, Ui.cut(font, item.getKey().substring(cut + 1), w - 20 - font.width(count)), x + 12, y,
                        cut > 0 ? Ui.tierColor(item.getKey().substring(0, cut)) : Ui.TEXT);
                Ui.text(g, font, count, x + w - font.width(count), y, Ui.TEXT);
                y += 11;
            }
            y += 3;
        }
        return y + 5;
    }

    /** Räume eines Raids mit Bestzeit und Durchschnitt. */
    private static int rooms(GuiGraphicsExtractor g, Font font, Ui.Frame frame, String raid, int x, int y, int w) {
        List<Raids.Room> rooms = Raids.rooms(raid);
        if (rooms.isEmpty()) {
            y = Ui.paragraph(g, font, Lang.t("Room times are remembered from the next run on.",
                    "Raumzeiten merkt sich WynnPath ab dem nächsten Lauf."), x, y, w, Ui.MUTED) + 2;
        }
        for (Raids.Room r : rooms) {
            String text = Lang.t("best ", "beste ") + Raids.time(r.best()) + " §7Ø " + Raids.time(r.average()) + " ×" + r.count();
            Ui.text(g, font, Ui.cut(font, r.name(), w - font.width(text) - 6), x, y, Ui.TEXT);
            Ui.text(g, font, text, x + w - font.width(text), y, Ui.GREEN);
            y += 11;
        }
        confirmButton(g, font, frame, Lang.t("Reset best times", "Bestzeiten zurücksetzen"), "best|" + raid, x, y + 2,
                () -> Raids.resetBest(raid, System.currentTimeMillis()));
        return y + 23;
    }

    /** Ein Lauf im Detail: Räume, Mitspieler, löschen. */
    private static int run(GuiGraphicsExtractor g, Font font, Ui.Frame frame, Raids.Run r, int x, int y, int w) {
        if (r.rooms == null || r.rooms.isEmpty()) {
            Ui.text(g, font, Lang.t("No room times for this run.", "Keine Raumzeiten zu diesem Lauf."), x, y, Ui.MUTED);
            y += 11;
        } else {
            for (var e : r.rooms.entrySet()) {
                String time = Raids.time(e.getValue() == null ? 0 : e.getValue());
                Ui.text(g, font, Ui.cut(font, e.getKey(), w - font.width(time) - 6), x, y, Ui.TEXT);
                Ui.text(g, font, time, x + w - font.width(time), y, Ui.GOLD);
                y += 11;
            }
        }
        y = Ui.paragraph(g, font, r.party == null ? Lang.t("Party unknown or alone.", "Mitspieler unbekannt oder allein.")
                : Lang.t("With: ", "Mit: ") + r.party, x, y, w, r.party == null ? Ui.MUTED : Ui.CYAN);
        confirmButton(g, font, frame, Lang.t("Delete this run", "Diesen Lauf löschen"), r, x, y + 2, () -> {
            Raids.remove(r);
            openRun = null;
        });
        return y + 23;
    }

    // ------------------------------------------------------------- Berufe

    private static int jobs(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y, int w) {
        if (!Game.playing()) {
            return Ui.paragraph(g, font, Lang.t("Join a character first.", "Wähle zuerst einen Charakter."), x, y, w,
                    Ui.MUTED);
        }
        int cols = w >= 400 ? 2 : 1;
        int cw = (w - (cols - 1) * 10) / cols;
        ProfessionType[] all = ProfessionType.values();
        for (int i = 0; i < all.length; i++) {
            ProfessionType job = all[i];
            int cx = x + i % cols * (cw + 10);
            int cy = y + i / cols * 34;
            int level = Models.Profession.getLevel(job);
            double part = Math.max(0, Math.min(100, Models.Profession.getProgress(job)));
            int goal = Jobs.goal(job);
            Ui.text(g, font, Jobs.name(job), cx, cy + 3, Ui.TEXT);
            int bx = cx + cw;
            bx -= 20;
            Ui.button(g, font, frame, "+", bx, cy, false, () -> Jobs.goal(job, 5));
            if (goal > 0) {
                bx -= 22;
                Ui.button(g, font, frame, "-", bx, cy, false, () -> Jobs.goal(job, -5));
            }
            String text = Lang.t("Lv ", "Lv ") + level + (goal > 0 ? " / " + goal : "");
            Ui.text(g, font, text, bx - 6 - font.width(text), cy + 3, goal > 0 ? Ui.GOLD : Ui.CYAN);
            g.fill(cx, cy + 19, cx + cw, cy + 24, 0xFF000000);
            g.fill(cx + 1, cy + 20, cx + 1 + (int) ((cw - 2) * part / 100), cy + 23, Ui.BAR);
            if (frame.hover(cx, cy, cw - 50, 26)) {
                List<String> tip = new ArrayList<>();
                tip.add("§e" + Jobs.name(job) + " §7Lv " + level + " · " + String.format("%.1f", part) + "%");
                String exact = Jobs.exact(job);
                if (exact != null) tip.add(exact);
                double rate = Jobs.perMinute(job);
                long left = Jobs.minutesLeft(job);
                if (rate > 0) tip.add("§a" + Math.round(rate) + Lang.t(" XP per minute", " XP pro Minute"));
                if (left > 0) tip.add("§7" + Lang.t("Next level in about ", "Nächstes Level in etwa ") + left + " min");
                tip.add(goal > 0 ? "§6" + Lang.t("Levels to your goal: ", "Level bis zum Ziel: ") + (goal - level)
                        : "§7" + Lang.t("+ sets a goal", "+ setzt ein Ziel"));
                frame.tooltip(font, tip);
            }
        }
        int end = y + (all.length + cols - 1) / cols * 34 + 2;
        Ui.button(g, font, frame, Lang.t("Crafting and XP calculator", "Crafting- und XP-Rechner"), x, end, false,
                () -> McUtils.setScreen(new CraftScreen(McUtils.screen(), CraftScreen.RESULT)));
        return end + 20;
    }

    // ------------------------------------------------------------- Einkaufsliste

    static void addWant(Runnable reopen) {
        Wants.Want w = Wants.parse(wantText);
        if (w == null) return;
        Wants.add(w);
        wantText = "";
        reopen.run();
    }

    private static int wants(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y, int w, Runnable reopen) {
        for (String s : Wants.suggest(wantText, 5)) {
            Ui.row(g, x - 4, y, w + 8, 13, Ui.CYAN, false, frame.hover(x - 4, y, w + 8, 13));
            Ui.text(g, font, s, x + 2, y + 3, Ui.CYAN);
            frame.click(x - 4, y, w + 8, 13, () -> {
                Wants.Want want = Wants.parse(wantText);
                if (want == null) return;
                want.name = s;
                Wants.add(want);
                wantText = "";
                reopen.run();
            });
            y += 14;
        }
        List<Wants.Want> list = Store.state.wants;
        List<Wants.Progress> counted = Wants.progress();
        if (list.isEmpty()) {
            y = Ui.paragraph(g, font, Lang.t("Write what you need, for example \"12 Aeolipile\". WynnPath counts what "
                    + "already lies in your storage and inventory.", "Schreib auf, was du brauchst, zum Beispiel "
                    + "„12 Aeolipile“. WynnPath zählt mit, was schon in Lager und Inventar liegt."), x, y + 2, w,
                    Ui.MUTED) + 4;
        }
        for (Wants.Progress p : counted) {
            Wants.Want want = p.want();
            int have = p.have();
            boolean done = p.done();
            boolean hover = frame.hover(x - 4, y, w - 70, 17);
            Ui.row(g, x - 4, y, w + 8, 17, done ? Ui.GREEN : Ui.YELLOW, false, hover);
            Ui.text(g, font, (done ? "✔ " : "") + Ui.cut(font, want.name, w - 150), x + 3, y + 5, done ? Ui.GREEN : Ui.TEXT);
            int bx = x + w - 18;
            Ui.button(g, font, frame, "×", bx, y + 1, false, () -> {
                list.remove(want);
                Store.changed();
            });
            bx -= 22;
            Ui.button(g, font, frame, "+", bx, y + 1, false, () -> {
                want.count++;
                Store.changed();
            });
            bx -= 22;
            Ui.button(g, font, frame, "-", bx, y + 1, false, () -> {
                want.count = Math.max(1, want.count - 1);
                Store.changed();
            });
            String n = have + "/" + want.count;
            Ui.text(g, font, n, bx - 6 - font.width(n), y + 5, done ? Ui.GREEN : Ui.GOLD);
            if (hover) {
                List<String> tip = new ArrayList<>(Ui.itemInfo(want.name));
                if (tip.isEmpty()) tip.add("§e" + want.name);
                for (String place : p.places()) tip.add("§b" + place);
                if (p.places().isEmpty()) tip.add("§7" + Lang.t("You have none of it yet.", "Davon hast du noch nichts."));
                frame.tooltip(font, tip);
            }
            y += 19;
        }
        y += 4;
        int bx = x;
        bx += Ui.button(g, font, frame, Lang.t("Add missing build parts", "Fehlende Build-Teile dazu"), bx, y,
                Game.followed() != null, () -> {
                    int added = Wants.addBuild();
                    Game.say(Game.followed() == null ? Lang.t("Follow a build first.", "Folge zuerst einem Build.")
                            : added + Lang.t(" parts added to the shopping list.", " Teile auf der Einkaufsliste."));
                }) + 4;
        if (!list.isEmpty()) {
            Ui.button(g, font, frame, Lang.t("Remove finished", "Fertige entfernen"), bx, y, false, () -> {
                list.removeIf(want -> Storage.count(want.name, null) >= want.count);
                Store.changed();
            });
        }
        return y + 20;
    }

    // ------------------------------------------------------------- HUD

    private static int toggle(GuiGraphicsExtractor g, Font font, Ui.Frame frame, String label, boolean on, int x, int y,
                              Runnable flip) {
        int bw = Ui.button(g, font, frame, on ? Lang.t("ON", "AN") : Lang.t("OFF", "AUS"), x, y, on, () -> {
            flip.run();
            Store.changed();
        });
        Ui.text(g, font, label, x + Math.max(34, bw) + 6, y + 4, Ui.TEXT);
        return x + Math.max(34, bw) + 12 + font.width(label);
    }

    private static void step(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y, Runnable less, Runnable more) {
        x += Ui.button(g, font, frame, "-", x, y, false, () -> {
            less.run();
            Store.changed();
        }) + 3;
        Ui.button(g, font, frame, "+", x, y, false, () -> {
            more.run();
            Store.changed();
        });
    }

    /** Knopf, der reihum durch eine Auswahl geht. */
    private static int cycle(GuiGraphicsExtractor g, Font font, Ui.Frame frame, String label, String[][] names, int at,
                             int x, int y, java.util.function.IntConsumer set) {
        String[] now = names[Math.floorMod(at, names.length)];
        return Ui.button(g, font, frame, label + Lang.t(now[0], now[1]), x, y, false, () -> {
            set.accept((Math.floorMod(at, names.length) + 1) % names.length);
            Store.changed();
        }) + 4;
    }

    private static int hud(GuiGraphicsExtractor g, Font font, Ui.Frame frame, HubScreen hub, int x, int y, int w) {
        var s = Store.state;
        Ui.text(g, font, Lang.t("Blocks on screen", "Blöcke am Bildschirm"), x, y + 4, Ui.GOLD);
        String move = Lang.t("Move the blocks", "Blöcke verschieben");
        Ui.button(g, font, frame, move, x + w - font.width(move) - 14, y, true, () -> McUtils.setScreen(new HudScreen(hub)));
        y += 20;
        for (String[] part : Hud.PARTS) {
            toggle(g, font, frame, Lang.t(part[1], part[2]), Hud.on(part[0]), x, y, () -> Hud.toggle(part[0]));
            y += 18;
        }
        toggle(g, font, frame, Lang.t("Effects: shortest time first", "Effekte: kürzeste Restzeit zuerst"), s.effectSort, x,
                y, () -> s.effectSort = !s.effectSort);
        y += 20;
        y = Ui.paragraph(g, font, Lang.t("Potions and totems are also shown by Wynntils, switch them on here only if you "
                + "turned that off there.", "Tränke und Totems zeigt auch Wynntils; schalte sie hier nur an, wenn du sie "
                + "dort ausgeschaltet hast."), x, y, w, Ui.MUTED) + 2;
        Ui.divider(g, x, y, w);
        y += 9;
        Ui.text(g, font, Lang.t("Warnings", "Warnungen"), x, y, Ui.GOLD);
        y += 12;
        int end = toggle(g, font, frame, Lang.t("Potion, scroll or food ends in ", "Trank, Schriftrolle oder Essen endet in ")
                + s.warnEffectsAt + " s", s.warnEffects, x, y, () -> s.warnEffects = !s.warnEffects);
        step(g, font, frame, end, y, () -> s.warnEffectsAt = Math.max(5, s.warnEffectsAt - 5),
                () -> s.warnEffectsAt = Math.min(60, s.warnEffectsAt + 5));
        y += 18;
        end = toggle(g, font, frame, Lang.t("My totem ends in ", "Mein Totem endet in ") + s.warnTotemAt + " s", s.warnTotem,
                x, y, () -> s.warnTotem = !s.warnTotem);
        step(g, font, frame, end, y, () -> s.warnTotemAt = Math.max(1, s.warnTotemAt - 1),
                () -> s.warnTotemAt = Math.min(20, s.warnTotemAt + 1));
        y += 18;
        end = toggle(g, font, frame, Lang.t("Durability below ", "Haltbarkeit unter ") + s.durabilityAt + "%", s.durability,
                x, y, () -> s.durability = !s.durability);
        step(g, font, frame, end, y, () -> s.durabilityAt = Math.max(5, s.durabilityAt - 5),
                () -> s.durabilityAt = Math.min(50, s.durabilityAt + 5));
        y += 18;
        toggle(g, font, frame, Lang.t("Durability also with sound and a big BROKEN notice",
                "Haltbarkeit auch mit Ton und großem „KAPUTT“"), s.durabilityLoud, x, y,
                () -> s.durabilityLoud = !s.durabilityLoud);
        y += 20;
        Ui.divider(g, x, y, w);
        y += 9;
        Ui.text(g, font, Lang.t("Keyword notice", "Stichwort-Einblendung"), x, y, Ui.GOLD);
        y += 12;
        toggle(g, font, frame, Lang.t("Show my name and my keywords big on screen", "Meinen Namen und meine Stichworte groß zeigen"),
                s.noticeWords, x, y, () -> s.noticeWords = !s.noticeWords);
        y += 18;
        int bx = x;
        bx += cycle(g, font, frame, Lang.t("Colour: ", "Farbe: "), Notice.COLORS, s.noticeColor, bx, y, v -> s.noticeColor = v);
        bx += cycle(g, font, frame, "", Notice.MOVES, s.noticeMove, bx, y, v -> s.noticeMove = v);
        cycle(g, font, frame, Lang.t("Sound: ", "Ton: "), Notice.SOUNDS, s.noticeSound, bx, y, v -> s.noticeSound = v);
        y += 18;
        if (s.noticeSound == 5) {
            Ui.button(g, font, frame, Lang.t("File: ", "Datei: ") + (s.ownSound.isEmpty() ? "-" : s.ownSound), x, y, false, () -> {
                s.ownSound = Sounds.next(Sounds.files(), s.ownSound);
                Store.changed();
                Sounds.play(s.ownSound);
            });
            y += 18;
            y = Ui.paragraph(g, font, Lang.t("Put your own .wav files into this folder: ", "Lege eigene .wav-Dateien in diesen Ordner: ")
                    + "config/wynnpath/sounds", x, y, w, Ui.MUTED) + 4;
        }
        Ui.button(g, font, frame, Lang.t("Try it", "Ausprobieren"), x, y, false, () -> {
            Notice.show(Lang.t("Keyword", "Stichwort"), Lang.t("This is how a hit looks.", "So sieht ein Treffer aus."),
                    Notice.chosenColor());
            Notice.sound(s.noticeSound);
        });
        y += 20;
        return Ui.paragraph(g, font, Lang.t("Your keywords are in the settings. \"raid=Raid starts!\" shows your own text "
                + "for the word raid.", "Deine Stichworte stehen in den Einstellungen. „raid=Raid geht los!“ zeigt beim Wort "
                + "raid deinen eigenen Text."), x, y, w, Ui.MUTED);
    }

    // ------------------------------------------------------------- Chat

    private static int chat(GuiGraphicsExtractor g, Font font, Ui.Frame frame, int x, int y, int w, int top,
                            int bottom) {
        int bw = Ui.button(g, font, frame, Store.state.chatPrivate ? Lang.t("ON", "AN") : Lang.t("OFF", "AUS"), x, y,
                Store.state.chatPrivate, () -> {
                    Store.state.chatPrivate = !Store.state.chatPrivate;
                    Store.changed();
                });
        Ui.text(g, font, Lang.t("Sound on private messages", "Ton bei Privatnachrichten"), x + Math.max(34, bw) + 6,
                y + 4, Ui.TEXT);
        y += 18;
        bw = Ui.button(g, font, frame, Store.state.chatRepeat ? Lang.t("ON", "AN") : Lang.t("OFF", "AUS"), x, y,
                Store.state.chatRepeat, () -> {
                    Store.state.chatRepeat = !Store.state.chatRepeat;
                    Store.changed();
                });
        Ui.text(g, font, Lang.t("Hide the same line within 30 seconds", "Gleiche Zeile innerhalb von 30 Sekunden ausblenden"),
                x + Math.max(34, bw) + 6, y + 4, Ui.TEXT);
        y += 18;
        toggle(g, font, frame, Lang.t("Right-click a player name in chat: open the record",
                "Rechtsklick auf einen Spielernamen im Chat: Akte öffnen"), Store.state.chatRecord, x, y,
                () -> Store.state.chatRecord = !Store.state.chatRecord);
        y += 20;
        long now = System.currentTimeMillis();
        String bombs = Suggest.bombs(Bombs.active(now), now);
        Ui.text(g, font, Ui.cut(font, bombs.isEmpty() ? Lang.t("No bomb known on your world.", "Keine Bombe auf deiner Welt bekannt.") : bombs, w), x, y, Ui.GOLD);
        y += 12;
        if (!bombs.isEmpty()) {
            int bx = x;
            bx += Ui.button(g, font, frame, Lang.t("To the guild", "An die Gilde"), bx, y, false, () -> Suggest.compose(Suggest.channel(bombs, true))) + 4;
            bx += Ui.button(g, font, frame, Lang.t("To the party", "An die Party"), bx, y, false, () -> Suggest.compose(Suggest.channel(bombs, false))) + 4;
            Ui.button(g, font, frame, Lang.t("Copy", "Kopieren"), bx, y, false, () -> McUtils.mc().keyboardHandler.setClipboard(bombs));
            y += 20;
        }
        y += 4;
        Ui.text(g, font, Lang.t("Chat history (click copies the line). Hidden so far: ",
                "Chat-Verlauf (Klick kopiert die Zeile). Bisher ausgeblendet: ") + Chat.hidden, x, y, Ui.GOLD);
        y += 13;
        List<Chat.Line> lines = Chat.log(chatQuery);
        if (lines.isEmpty()) {
            return Ui.paragraph(g, font, Lang.t("Nothing yet.", "Noch nichts."), x, y, w, Ui.MUTED);
        }
        for (Chat.Line line : lines) {
            if (y + 12 >= top && y <= bottom) {
                boolean hover = frame.hover(x - 4, y, w + 8, 12);
                if (hover) {
                    g.fill(x - 4, y, x + w + 4, y + 12, Ui.ROW_HOVER);
                    frame.tooltip(font, List.of("§f" + line.text(), "§7" + Ui.age(line.at())));
                }
                Ui.text(g, font, Ui.cut(font, line.text(), w), x, y + 2, switch (line.type()) {
                    case PRIVATE -> 0xFFFF9CF0;
                    case GUILD -> Ui.CYAN;
                    case PARTY -> Ui.YELLOW;
                    case SHOUT -> 0xFFD08CFF;
                    default -> Ui.TEXT;
                });
                frame.click(x - 4, y, w + 8, 12, () -> {
                    McUtils.mc().keyboardHandler.setClipboard(line.text());
                    Game.say(Lang.t("Line copied.", "Zeile kopiert."));
                });
            }
            y += 12;
        }
        return y;
    }
}
