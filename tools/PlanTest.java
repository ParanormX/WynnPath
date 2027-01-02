import de.wynnpfad.Combat;
import de.wynnpfad.Data;
import de.wynnpfad.EditorData;
import de.wynnpfad.Anni;
import de.wynnpfad.Chars;
import de.wynnpfad.Craft;
import de.wynnpfad.EditorData;
import de.wynnpfad.Feats;
import de.wynnpfad.Legacy;
import de.wynnpfad.Puzzle;
import de.wynnpfad.Title;
import de.wynnpfad.Chat;
import de.wynnpfad.ChatEdit;
import de.wynnpfad.ChatNames;
import de.wynnpfad.Commands;
import de.wynnpfad.Bombs;
import de.wynnpfad.Data;
import de.wynnpfad.Glide;
import de.wynnpfad.Sheet;
import de.wynnpfad.Skin;
import de.wynnpfad.Sounds;
import de.wynnpfad.Trades;
import de.wynnpfad.Suggest;
import de.wynnpfad.View;
import de.wynnpfad.Loot;
import de.wynnpfad.Marks;
import de.wynnpfad.Prices;
import de.wynnpfad.Mount;
import de.wynnpfad.Raids;
import de.wynnpfad.RaidText;
import de.wynnpfad.Season;
import de.wynnpfad.Stable;
import de.wynnpfad.Store;
import de.wynnpfad.War;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/** Tests ab 0.21.0: Reittier-Planer, Kampf-Uhren, Raid-Beute, Aspekte. */
public final class PlanTest {
    private static int problems;

    private static void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        System.out.println("FEHLER " + what);
    }

    public static void main(String[] args) {
        Data.load();
        mounts();
        combat();
        loot();
        aspects();
        marks();
        guild();
        chat();
        view();
        puzzles();
        rest();
        powders();
        trades();
        skin();
        prices();
        System.out.println("Fehler " + problems);
    }

    private static Stable.Own own(int level, int limit, int max) {
        Stable.Own o = new Stable.Own();
        o.name = "Horse Whistle";
        o.type = "HORSE";
        Arrays.fill(o.level, level);
        Arrays.fill(o.limit, limit);
        Arrays.fill(o.max, max);
        o.potential = max * 8;
        return o;
    }

    private static void mounts() {
        Stable.Table t = Stable.table();
        check(t.materials.size() == 112 && t.trials.size() == 19 && t.kibble.size() == 7, "Reittier-Daten vollständig");
        for (Stable.Food f : t.materials) {
            Data.Resource r = Data.resources.get(f.name);
            check(r != null && r.level == f.level && f.add.length == 8 && Stable.sum(f.add) > 11, "Material " + f.name);
            // Die Reihenfolge im Spieltext nennt den größten Wert zuerst
            String first = r.mount.split(",| and ")[0].trim();
            int best = 0;
            for (int i = 1; i < 8; i++) if (f.add[i] > f.add[best]) best = i;
            String name = Stable.STATS[best];
            check(first.startsWith(name) || best == 2 && first.contains("Altitude"), "Hauptwert " + f.name + ": " + first + " / " + name);
        }
        for (Stable.Trial tr : t.trials) {
            check(tr.ranks.length == 4 && tr.ranks[0] > tr.ranks[1] && tr.ranks[1] > tr.ranks[2] && tr.ranks[2] > tr.ranks[3], "Ränge " + tr.name);
            check(tr.rewards.size() == 3 && Stable.sum(tr.bonus) > 0 && Set.of("Horse", "Wyvern", "Adasaur").contains(tr.mount), "Zeitrennen " + tr.name);
        }
        // Neues Reittier: 1/10/30, erstes Futter nur Level 1
        Stable.Own fresh = own(1, 10, 30);
        Stable.Plan p = Stable.plan(fresh, Stable.ALL, 0);
        check(p.done(), "Plan kommt an");
        check(p.steps().get(0).food() == null && p.steps().get(0).count() == 10, "Erst reiten bis 10");
        System.out.println("Neues Reittier voll: " + p.feeds() + " Portionen, " + Mount.duration(p.minutes()) + ", " + Stable.shopping(p));
        Stable.Plan breed = Stable.plan(fresh, Stable.BREED, 0);
        check(breed.done() && breed.feeds() < p.feeds(), "Zucht-Ziel früher erreicht");
        System.out.println("Bis zur Zucht: " + breed.feeds() + " Portionen, " + Mount.duration(breed.minutes()));
        // Zufällige Reittiere: nachrechnen, dass jeder Schritt erlaubt ist und das Ziel stimmt
        Random random = new Random(21);
        for (int n = 0; n < 400; n++) {
            Stable.Own o = own(1, 10, 30);
            for (int i = 0; i < 8; i++) {
                o.max[i] = 30 + random.nextInt(150);
                o.limit[i] = 10 + random.nextInt(o.max[i] - 9);
                o.level[i] = 1 + random.nextInt(o.limit[i]);
            }
            if (n % 3 == 0) o.focus.add(random.nextInt(8));
            int kibble = n % 4;
            int goal = n % 5 == 0 ? Stable.BREED : Stable.ALL;
            Stable.Plan plan = Stable.plan(o, goal, kibble);
            int[] limit = o.limit.clone();
            int highest = o.highest();
            long minutes = 0;
            for (Stable.Step s : plan.steps()) {
                if (s.food() == null) {
                    check(Arrays.stream(limit).max().getAsInt() >= s.count(), "Ritt über das Limit");
                    highest = s.count();
                    continue;
                }
                check(s.food().level <= highest, "Futter zu hoch");
                check(s.food().add != null || s.food().limit <= kibble * 2, "Kibble-Stufe");
                for (int k = 0; k < s.count(); k++) {
                    minutes += Mount.minutes((Stable.sum(limit) + 7) / 8, s.food().add == null);
                    for (int i = 0; i < 8; i++) limit[i] = Math.min(o.max[i], limit[i] + s.food().plus(i));
                }
            }
            check(plan.done(), "Ziel erreichbar");
            check(minutes == plan.minutes(), "Futterzeit " + minutes + " / " + plan.minutes());
            if (goal == Stable.BREED) check(Stable.sum(limit) >= 160 || Arrays.equals(limit, o.max), "Zucht-Ziel");
            else for (int i = 0; i < 8; i++) check(limit[i] == o.max[i] || !o.focus.isEmpty() && !o.focus.contains(i), "Limit voll");
        }
        // Wiedererkennen
        List<Stable.Own> all = new ArrayList<>();
        Stable.Own a = Stable.remember(all, own(1, 10, 30), Set.of());
        Stable.Own later = own(1, 10, 30);
        later.limit[0] = 18;
        later.guess = true;
        Arrays.fill(later.max, 31);
        later.potential = 240;
        check(Stable.remember(all, later, Set.of()) == a && all.size() == 1 && a.limit[0] == 18 && a.max[0] == 30 && !a.guess, "Gleiches Reittier, genaue Maxima bleiben");
        check(Stable.remember(all, own(1, 10, 30), Set.of()) != a && all.size() == 2, "Kleinere Limits: anderes Reittier");
        Stable.Own two = own(1, 18, 30);
        check(Stable.remember(all, two, Set.of(a, all.get(1))) == two, "Zwei gleiche Sättel im Gehege");
        // Zeitrennen und Zucht
        Stable.Own h = own(5, 20, 30);
        Stable.Trial run = t.trials.get(0);
        check(Stable.worth(run, h, Stable.ALL) == 3, "Tagesbonus zählt");
        h.limit[0] = 29;
        check(Stable.worth(run, h, Stable.ALL) == 1, "Tagesbonus nur bis zum Maximum");
        h.type = "WYVERN";
        check(Stable.worth(run, h, Stable.ALL) == 0, "Falsche Reittier-Art");
        check(Stable.trials(own(5, 20, 30), Stable.ALL, "Horse").size() == 8, "Acht Pferde-Rennen");
        check(Stable.canBreed(own(1, 20, 30)) && !Stable.canBreed(own(1, 19, 30)), "Zucht ab 20");
        List<String> tip = Stable.tip(Stable.food("Cinnabar Ingot"), own(1, 10, 30));
        check(tip.get(0).contains("+31 Toughness, +11 Energy") && tip.get(1).contains("115"), "Futter-Tooltip " + tip);
        check(Stable.tip(Stable.food("Hearty Kibble III"), null).get(0).contains("+6"), "Kibble-Tooltip");
        check(Stable.gains(run.bonus, "HORSE").equals("+3 Speed"), "Bonus-Text");
    }

    private static void combat() {
        check(Combat.sorrow(100, 40, 100) && !Combat.sorrow(100, 40, 900) && !Combat.sorrow(100, 90, 0) && !Combat.sorrow(50, 0, 0) && !Combat.sorrow(100, -1, 0), "Blood Sorrow erkennen");
        check(Combat.cursed(1f, 0f, true) && !Combat.cursed(1f, 0f, false) && !Combat.cursed(0.9f, 0f, true) && !Combat.cursed(1f, 1f, true), "Curse erkennen");
        check(Combat.active(15, 15, 8) == 8 && Combat.active(15, 10, 8) == 3 && Combat.active(15, 5, 8) == 0, "Radiance-Restzeit");
        check(Combat.goesOn(5000, 60) && !Combat.goesOn(5000, 5) && !Combat.goesOn(500, 60), "Totem außer Sicht");
        int found = 0;
        for (EditorData.Aspect a : EditorData.get().aspects.get("warrior")) {
            double[] b = Combat.bonus(a, "Radiance");
            if (b == null) continue;
            found++;
            check(Arrays.equals(b, new double[]{1, 1.65, 2}), "Radiance-Aspekt " + Arrays.toString(b));
        }
        for (EditorData.Aspect a : EditorData.get().aspects.get("shaman")) {
            double[] b = Combat.bonus(a, "Blood Sorrow");
            if (b == null) continue;
            found++;
            check(Arrays.equals(b, new double[]{1, 1, 2}), "Blood-Sorrow-Aspekt " + Arrays.toString(b));
        }
        check(found == 2, "Zwei Aspekte verlängern");
    }

    private static Loot.Haul haul(String raid, long at, Map<String, Integer> items) {
        Loot.Haul h = new Loot.Haul();
        h.raid = raid;
        h.at = at;
        h.items = new TreeMap<>(items);
        return h;
    }

    private static void loot() {
        Store.state = new Store.State();
        List<Loot.Haul> all = new ArrayList<>();
        long t = 1_000_000_000L;
        Loot.keep(all, haul("Nest", t, Map.of("emerald||", 4096, "aspect|mythic|A", 1, "tome|fabled|T", 2)));
        Loot.keep(all, haul("Nest", t + 60_000, Map.of("tome|fabled|T", 1)));
        check(all.size() == 1 && all.get(0).items.size() == 3, "Rest derselben Kiste zählt nicht doppelt");
        Loot.keep(all, haul("Nest", t + 120_000, Map.of("tome|mythic|M", 1)));
        check(all.size() == 1 && all.get(0).items.containsKey("tome|mythic|M"), "Neu gewürfelt ersetzt");
        Raids.add("Nest", 300_000, t + 200_000, true);
        Loot.keep(all, haul("Nest", t + 210_000, Map.of("tome|mythic|M", 1)));
        check(all.size() == 2, "Neuer Lauf, neue Kiste");
        Loot.keep(all, haul("Canyon", t + 220_000, Map.of("emerald||", 64, "powder||Fire Powder IV", 3)));
        var sum = Loot.sum(all, "", 0);
        check(sum.get("tome").get("mythic|M") == 2 && sum.get("emerald").get("|") == 64 && !sum.containsKey("gear"), "Beute-Summe " + sum);
        check(Loot.count(all, "Nest", 0) == 2 && Loot.count(all, "", t + 215_000) == 1, "Kisten zählen");
        check(Loot.brief("tome", sum.get("tome")).contains("2 mythic"), "Beute kurz");
        check(RaidText.sum("").done() == 1 && RaidText.sum("Nest").best() == 300_000 && RaidText.sum("X").done() == 0, "Raid-Platzhalter");
        check(new RaidText.WynnpathRaidBestFunction().getName().equals("wynnpath_raid_best"), "Name des Platzhalters");
    }

    private static void aspects() {
        for (var e : EditorData.get().aspects.entrySet()) {
            for (EditorData.Aspect a : e.getValue()) {
                check(a.need.length == a.text.size() && a.need[0] == 1, "Aspekt-Stufen " + a.name + " " + Arrays.toString(a.need));
                for (int i = 1; i < a.need.length; i++) check(a.need[i] > a.need[i - 1], "Reihenfolge " + a.name);
            }
        }
    }

    private static void marks() {
        Marks.Pack p = Marks.trials();
        check(p.points.size() == 18 && p.groups.size() == 3, "Paket Zeitrennen " + p.points.size());
        p.points.get(0).through = false;
        p.points.get(0).on = false;
        p.groups.get(1).on = false;
        String text = Marks.toText(p);
        Marks.Pack q = Marks.fromText("  " + text + "\n");
        check(q != null && Marks.toText(q).equals(text), "Paket hin und zurück");
        check(!Marks.visible(q, q.points.get(0)), "Punkt aus");
        for (Marks.Point m : q.points) if (m.group.equals(q.groups.get(1).name)) check(!Marks.visible(q, m), "Kategorie aus");
        Marks.renameGroup(q, q.groups.get(1), q.groups.get(0).name);
        check(q.groups.get(1).name.equals("Wyvern"), "Doppelter Kategorie-Name");
        Marks.renameGroup(q, q.groups.get(1), "Flug");
        check(q.points.stream().anyMatch(m -> m.group.equals("Flug")) && q.points.stream().noneMatch(m -> m.group.equals("Wyvern")), "Kategorie umbenannt");
        Marks.removeGroup(q, q.groups.get(1));
        check(q.points.size() == 18 && q.points.stream().noneMatch(m -> m.group.equals("Flug")), "Kategorie gelöscht, Punkte bleiben");
        for (String bad : new String[]{null, "", "abc", "WynnPath-Marks:", "WynnPath-Marks:%%%", "WynnPath-Marks:AAAA", text.substring(0, text.length() / 2)}) {
            check(Marks.fromText(bad) == null, "Kaputter Text " + bad);
        }
        Marks.Pack odd = new Marks.Pack();
        odd.name = "§cA\nB" + "x".repeat(100);
        odd.points.add(new Marks.Point());
        odd.points.get(0).group = "gibt es nicht";
        Marks.Pack clean = Marks.fromText(Marks.toText(odd));
        check(clean.name.length() == 40 && !clean.name.contains("§") && !clean.name.contains("\n") && clean.points.get(0).group.isEmpty(), "Fremdes Paket bereinigt");
        check(Marks.freeName(List.of("A", "A 2"), "A").equals("A 3"), "Freier Name");
        check(!Store.state.warBeam && Store.state.markRange == 200, "Vorgaben");
    }

    private static void guild() {
        check(Season.rewards() == 31 && Season.reached(0) == 0 && Season.reached(1) == 1 && Season.reached(4_999_999) == 30 && Season.reached(9_000_000) == 31, "Saison-Belohnungen");
        for (int i = 0; i < 31; i++) check(!Season.reward(i).isBlank(), "Belohnung " + i);
        check(Season.hourly(1, 1) == 360 && Season.hourly(3, 1) == 720 && Math.abs(Season.hourly(5, 2) - 2 * 120 * 7.7) < 1e-6, "Saison je Stunde");
        check(Math.abs(Season.hourly(30, 1) - Season.hourly(29, 1) - 24) < 1e-6, "Ab Gebiet 22 nur 20 %");
        long[] t = War.tower(0, false, 0);
        check(t[0] == 333_333 && t[1] == 28_200_000, "Turm " + Arrays.toString(t));
        check(War.tower(2, false, 0)[0] == 533_333 && War.tower(0, true, 0)[1] == 42_300_000, "Turm mit Nachbarn und Hauptquartier");
        // Jede Muster-Bezeichnung der API muss es in Minecraft geben
        for (String n : ("CURLY_BORDER BORDER RHOMBUS_MIDDLE CIRCLE_MIDDLE GRADIENT TRIANGLES_BOTTOM CROSS FLOWER TRIANGLES_TOP STRAIGHT_CROSS "
                + "STRIPE_TOP STRIPE_SMALL SKULL TRIANGLE_TOP GRADIENT_UP STRIPE_BOTTOM TRIANGLE_BOTTOM CREEPER STRIPE_MIDDLE HALF_HORIZONTAL_MIRROR "
                + "STRIPE_CENTER MOJANG HALF_VERTICAL STRIPE_RIGHT BRICKS SQUARE_BOTTOM_RIGHT SQUARE_BOTTOM_LEFT STRIPE_DOWNLEFT STRIPE_LEFT "
                + "HALF_HORIZONTAL HALF_VERTICAL_MIRROR DIAGONAL_LEFT DIAGONAL_RIGHT DIAGONAL_LEFT_MIRROR DIAGONAL_RIGHT_MIRROR STRIPE_DOWNRIGHT "
                + "SQUARE_TOP_LEFT SQUARE_TOP_RIGHT GLOBE PIGLIN").split(" ")) {
            check(PlanTest.class.getResource("/data/minecraft/banner_pattern/" + Season.pattern(n) + ".json") != null, "Bannermuster " + n);
        }
        double[] at = Chars.progress("- Level: 105 (34.5%)");
        check(at != null && at[0] == 105 && at[1] == 34.5 && Chars.progress("- Class: Mage") == null, "Charakter-Zeile");
    }

    private static void chat() {
        // Links: normal, mit Satzzeichen, über zwei und drei Zeilen, kurzer Link vor neuer Zeile
        var one = ChatEdit.links("[Anna] schau https://wynncraft.com/map.");
        check(one.size() == 1 && one.get(0).url().equals("https://wynncraft.com/map"), "Link " + one);
        String wrapped = "https://forums.wynncraft.com/threads/abcdefghijklm\n\uE001 nopqrstuvwxyzabcdefghijklmnopqrstuvwxyz\n\uE001 12345 danke";
        var two = ChatEdit.links(wrapped);
        check(two.size() == 1 && two.get(0).url().equals("https://forums.wynncraft.com/threads/abcdefghijklmnopqrstuvwxyzabcdefghijklmnopqrstuvwxyz12345"), "Umbrochener Link " + two);
        check(wrapped.substring(two.get(0).end()).equals(" danke"), "Ende des Links");
        check(ChatEdit.links("https://a.de/x\nund weiter").get(0).url().equals("https://a.de/x"), "Kurzer Link bleibt");
        check(ChatEdit.links("Text davor https://forums.wynncraft.com/threads/abcdefghijklm\nweiter").get(0).url().endsWith("klm"), "Link mit Text davor bleibt");
        var spoil = net.minecraft.network.chat.Component.literal("Boss ist ||Bob|| und ||Eva Lang||!");
        var hidden = ChatEdit.change(spoil, true, true, true);
        check(hidden != null && hidden.getString().equals("Boss ist ▒▒▒ und ▒▒▒▒▒▒▒▒!"), "Spoiler " + (hidden == null ? null : hidden.getString()));
        check(ChatEdit.change(spoil, true, false, true) == null, "Spoiler aus");
        check(ChatEdit.change(net.minecraft.network.chat.Component.literal("a || b"), true, true, true) == null, "Einzelner Strich");
        var linked = ChatEdit.change(net.minecraft.network.chat.Component.literal("x https://wynncraft.com y"), true, true, true);
        check(linked != null && linked.getString().equals("x https://wynncraft.com y") && linked.getSiblings().size() == 3
                && linked.getSiblings().get(1).getStyle().getClickEvent() != null && linked.getSiblings().get(2).getStyle().getClickEvent() == null, "Link anklickbar");
        var hover = new net.minecraft.network.chat.HoverEvent.ShowText(net.minecraft.network.chat.Component.literal("Held's real name is Anna_01"));
        var nick = net.minecraft.network.chat.Component.empty().append(net.minecraft.network.chat.Component.literal("Held").withStyle(st -> st.withHoverEvent(hover)))
                .append(": hallo");
        check(ChatEdit.change(nick, true, true, true).getString().equals("Anna_01: hallo") && ChatEdit.change(nick, true, true, false) == null, "Spitzname");
        check("ABC".equals(ChatNames.guild("Anna [ABC] hi", 6)) && ChatNames.guild("Anna [ABC] hi", 2) == null && ChatNames.guild("[12] x", 1) == null, "Gilden-Kürzel");
        check(Chat.times("t1", 1000, 60_000) == 1 && Chat.times("t1", 2000, 60_000) == 2 && Chat.times("t2", 2000, 60_000) == 1
                && Chat.times("t1", 70_000, 60_000) == 1, "Zähler");
        check(Suggest.asks("Any bombs up?") && Suggest.asks("bomb on wc12?") && !Suggest.asks("bombs are up") && !Suggest.asks("bombastic?"), "Bomben-Frage");
        String share = Suggest.bombs(List.of(new Bombs.Bomb("Loot", "EU1", "A", 600_000), new Bombs.Bomb("Combat XP", "EU1", "B", 60_000),
                new Bombs.Bomb("Dungeon", "EU2", "B", 60_000)), 0);
        check(share.equals("Bombs EU1: Loot 10m, Combat XP 1m | EU2: Dungeon 1m") && Suggest.bombs(List.of(), 0).isEmpty(), "Bomben-Text " + share);
        // Kurzcode: alle Namen eindeutig, hin und zurück, mit Umbruch
        int longest = 0;
        for (Data.Build b : Data.builds) {
            Sheet s = Sheet.of(b, Data.bands.length - 1, false);
            if (s == null) continue;
            String code = s.fix().toCode();
            longest = Math.max(longest, code.length());
            Sheet back = Sheet.fromCode("Anna: " + code.substring(0, 40) + " " + code.substring(40) + " schau");
            check(back != null && Arrays.equals(back.gear, s.gear) && Arrays.equals(back.powders, s.powders) && back.cls.equals(s.cls)
                    && back.level == s.level, "Code " + b.id);
            if (code.length() < 236) check(back.tree.equals(s.tree), "Baum im Code " + b.id);
        }
        check(longest <= 240, "Code zu lang: " + longest);
        for (String bad : new String[]{null, "", "WPB1.!", "WPB1.9zz.aaaaaaaaaaaaaaaaaaaaaaaaa.b.c!", "WPB1.0a.x.y.z.zzzzzzzzzzzzzzzzzz!"}) check(Sheet.fromCode(bad) == null, "Kaputter Code " + bad);
        check(Commands.lines("a".repeat(1000)).size() == 4 && Commands.lines("").size() == 1, "Item-Daten umbrechen");
        check(Sounds.next(List.of("a.wav", "b.wav"), "a.wav").equals("b.wav") && Sounds.next(List.of("a.wav"), "x").equals("a.wav") && Sounds.next(List.of(), "x").isEmpty(), "Töne");
        byte[] wave = {0, 64, 0, (byte) 0xC0};
        Sounds.louder(wave, 4, 0.5f);
        check(wave[1] == 32 && wave[3] == (byte) 0xE0, "Lautstärke");
    }

    private static void view() {
        for (int i = 0; i < 12; i++) View.time(1000 + i * 20L, 1_000_000 + i * 1000L);
        check(Math.abs(View.tps() - 20) < 0.01, "TPS voll " + View.tps());
        for (int i = 0; i < 12; i++) View.time(2000 + i * 20L, 1_012_000 + i * 2000L);
        check(Math.abs(View.tps() - 10) < 0.01, "TPS halb " + View.tps());
        View.time(5, 1_040_000);
        check(View.tps() == -1, "TPS nach Weltwechsel");
        float at = 0;
        for (int i = 0; i < 60; i++) at = Glide.move(at, 100, Glide.share(16));
        check(at == 100 && Glide.share(0) == 0 && Glide.share(1000) == 1, "Weiches Scrollen " + at);
    }

    private static void puzzles() {
        java.util.Random random = new java.util.Random(7);
        boolean[] one = new boolean[25];
        Puzzle.press(one, 0);
        check(one[0] && one[1] && one[5] && !one[6] && !Puzzle.dark(one), "Runen Ecke");
        Puzzle.press(one, 0);
        check(Puzzle.dark(one), "Runen zurück");
        for (int i = 0; i < 50; i++) check(!Puzzle.dark(Puzzle.runes(random)), "Runen Start");
        for (int holes : new int[]{36, 44, 50}) {
            for (int run = 0; run < 4; run++) {
                int[][] made = Puzzle.numbers(holes, random);
                int open = 0;
                for (int i = 0; i < 81; i++) {
                    if (made[0][i] == 0) open++;
                    else check(made[0][i] == made[1][i], "Vorgabe passt zur Lösung");
                    int v = made[1][i];
                    made[1][i] = 0;
                    check((Puzzle.free(made[1], i) >> v & 1) == 1 && v >= 1 && v <= 9, "Lösung gültig");
                    made[1][i] = v;
                }
                check(Puzzle.solutions(made[0], 2) == 1, "Genau eine Lösung");
                check(open <= holes && open >= holes - 6, "Offene Felder " + open + "/" + holes);
            }
        }
    }

    private static void rest() {
        long d = 86_400_000L;
        // Schätzung: ohne Beobachtung keine, mit einer der Vorgabe-Abstand, Lücken zählen mehrfach
        check(Anni.guess(List.of(), d) == 0, "Schätzung ohne Daten");
        check(Anni.guess(List.of(10 * d), 10 * d + 1) == 10 * d + Anni.RHYTHM, "Schätzung ein Termin");
        check(Anni.guess(List.of(10 * d), 10 * d + Anni.RHYTHM + 1) == 10 * d + 2 * Anni.RHYTHM, "Schätzung zweiter Abstand");
        check(Anni.guess(List.of(10 * d), 40 * d) == 0, "Zu alt für eine Schätzung");
        long r = Anni.RHYTHM + 600_000;
        check(Anni.rhythm(List.of(0L, r, 3 * r)) == r, "Rhythmus mit Lücke");
        check(Anni.rhythm(List.of(0L, d)) == Anni.RHYTHM, "Unpassender Abstand zählt nicht");
        List<Long> seen = new java.util.ArrayList<>(List.of(5 * d));
        Anni.note(seen, 5 * d + 60_000);
        Anni.note(seen, 2 * d);
        check(seen.equals(List.of(2 * d, 5 * d + 60_000)), "Termin nur einmal gemerkt " + seen);
        check(Legacy.outside(5, 10, 20) == -1 && Legacy.outside(25, 20, 10) == 1 && Legacy.outside(10, 20, 10) == 0, "Außerhalb der Spanne");
        for (int c = 0; c < 8; c++) {
            for (float p = 0; p <= 1; p += 0.25f) check(Legacy.tint(c, true, p) >>> 24 == 0xFF, "Farbe deckend " + c);
        }
        check(Legacy.tint(5, true, 0) != Legacy.tint(5, true, 1) && Legacy.tint(1, true, 0) == Legacy.tint(1, true, 1), "Verlauf");
        check(Feats.rank(0, 5, 10) == 0 && Feats.rank(5, 5, 10) == 1 && Feats.rank(99, 5, 10) == 2, "Stufen");
        var data = com.google.gson.JsonParser.parseString("{\"wars\":3,\"raids\":{\"total\":7}}").getAsJsonObject();
        check(Feats.field(data, "wars") == 3 && Feats.field(data, "raids.total") == 7 && Feats.field(data, "dungeons.total") == -1, "API-Felder");
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13, 'I', 'H', 'D', 'R', 0, 0, 7, (byte) 0x80, 0, 0, 4, 0x38};
        check(Arrays.equals(Title.size(png), new int[]{1920, 1080}) && Title.size(new byte[30]) == null, "PNG-Größe");
        float[] wide = Title.part(4000, 1000, 1600, 800, 1);
        check(wide[0] == 2000 && wide[1] == 0 && wide[2] == 2000 && wide[3] == 1000, "Ausschnitt breit");
        float[] tall = Title.part(1000, 1000, 1600, 800, 0.5);
        check(tall[0] == 0 && tall[1] == 250 && tall[2] == 1000 && tall[3] == 500, "Ausschnitt hoch");
    }

    /** Preis-Felder (wissen/wynnventory.md) und Paket Parkour/Irrgarten (wissen/parkour-und-irrgarten.md). */
    private static void prices() {
        long[] full = Prices.read("{\"data\":{\"lowest_price\":2625,\"average_mid_80_percent_price\":25080.77,"
                + "\"p50_price\":30449.0,\"average_p50_ema_price\":15974.57,\"unidentified_p50_price\":60211}}");
        check(Arrays.equals(full, new long[]{2625, 30449, 0}), "Median " + Arrays.toString(full));
        long[] smooth = Prices.read("{\"data\":{\"lowest_price\":10,\"p50_price\":null,\"average_p50_ema_price\":15.6}}");
        check(Arrays.equals(smooth, new long[]{10, 16, 0}), "Median geglättet " + Arrays.toString(smooth));
        long[] average = Prices.read("{\"data\":{\"lowest_price\":10,\"average_mid_80_percent_price\":40}}");
        check(Arrays.equals(average, new long[]{10, 40, 1}), "ohne Median der Durchschnitt " + Arrays.toString(average));

        Marks.Pack pack = Marks.courses();
        check(pack.points.size() == 38 && pack.groups.size() == 2, "Parkour und Irrgarten " + pack.points.size());
        check(pack.points.stream().allMatch(p -> pack.groups.stream().anyMatch(g -> g.name.equals(p.group))), "Kategorien");
        check(pack.points.stream().filter(p -> p.group.equals(pack.groups.get(1).name)).count() == 6, "Irrgärten");
        check(pack.points.stream().anyMatch(p -> p.name.equals("Lily Pad Parkour Lv 55") && p.x == -1834 && p.z == -5172), "Ort");
        check(Marks.fromText(Marks.toText(pack)).points.size() == 38, "Paket als Text");
    }

    /** Pulver als Zutat (wissen/crafting-und-pulver.md). */
    private static void powders() {
        // Ablauf am Beispiel der Quelle: 434 neutral, Donner III, Feuer III, Donner III, Feuer III lassen 218 neutral
        // übrig, umgewandelt 95 Donner und 121 Feuer; dazu der heutige feste Schaden (je 8 und 7)
        List<int[]> four = List.of(new int[]{2, 3}, new int[]{4, 3}, new int[]{2, 3}, new int[]{4, 3});
        check(Arrays.equals(Craft.powdered(434, four, false), new int[]{218, 0, 95 + 16, 0, 121 + 14, 0}),
                "Pulver der Reihe nach " + Arrays.toString(Craft.powdered(434, four, false)));
        // Halb: Erde VI wandelt 23 % und legt 6 dazu
        check(Arrays.equals(Craft.powdered(100, List.of(new int[]{1, 6}), true), new int[]{77, 29, 0, 0, 0, 0}), "Halbes Pulver");
        check(EditorData.ingredients().values().stream().filter(i -> i.powder != null).count() == 35, "35 Pulver");

        Craft.Plan bow = new Craft.Plan();
        bow.type = "bow";
        bow.from = 100;
        Craft.Result plain = Craft.calc(bow.fix());
        check(!plain.powdered && plain.parts == null, "Ohne Pulver wie bisher");
        bow.grid[0] = "Earth Powder VI";
        bow.grid[1] = "Obelisk Core";
        Craft.Result one = Craft.calc(bow.fix());
        check(bow.grid[0] != null && one.powdered && one.strength[0] == 100, "Raster ändert Pulver nicht");
        check(one.need[0] == 36, "Mindestwert Stärke " + one.need[0]);
        int core = EditorData.ingredients().get("Obelisk Core").dura;
        check(one.life[0] == plain.life[0] - 147 + core, "Haltbarkeit " + one.life[0]);
        check(one.elements[1] > 0 && one.elements[0] < plain.elements[0] && one.elements[2] == 0, "Schaden wird zu Erde");
        for (int k = 0; k < 4; k++) {
            int n = k;
            check(Arrays.stream(one.parts).mapToInt(v -> v[n]).sum() == one.damage[k], "Summe der Elemente");
        }
        check(one.dps > plain.dps, "Pulver legt Schaden dazu");
        bow.speed = 2;
        check(Craft.calc(bow).dps > one.dps, "Schnelle Waffe hat mehr vom Pulver");
        check(Craft.Plan.parse(bow.toLine()).grid[0].equals("Earth Powder VI"), "Pulver im Rezept-Text");
        check(Arrays.equals(Craft.item(bow).el, Craft.calc(bow).elements), "Elemente im Build-Editor");

        Craft.Plan helmet = new Craft.Plan();
        helmet.type = "helmet";
        helmet.from = 100;
        int health = Craft.calc(helmet.fix()).health[0];
        helmet.grid[5] = "Water Powder VII";
        Craft.Result armour = Craft.calc(helmet);
        check(armour.health[0] == health + 37 && Arrays.equals(armour.defence, new int[]{0, -8, 20, 0, 0}),
                "Rüstung " + armour.health[0] + " " + Arrays.toString(armour.defence));
        Craft.Plan ring = new Craft.Plan();
        ring.type = "ring";
        ring.from = 100;
        ring.grid[0] = "Fire Powder III";
        Craft.Result jewel = Craft.calc(ring.fix());
        check(Arrays.equals(jewel.defence, new int[5]) && jewel.health[0] == 0 && jewel.need[3] == 10, "Schmuck: nur Haltbarkeit und Mindestwert");
        Craft.Plan potion = new Craft.Plan();
        potion.type = "potion";
        potion.from = 100;
        potion.grid[0] = "Fire Powder III";
        Craft.Result drink = Craft.calc(potion.fix());
        check(!drink.powdered && !drink.problems.isEmpty() && drink.need[3] == 0, "Kein Pulver in Tränken");
    }

    /** Meldungen des Handelsmarkts im Wortlaut der Spiel-Logs (wissen/handelsmarkt-meldungen.md). */
    private static void trades() {
        Store.state.deals.clear();
        long t = 1_000_000;
        check(Trades.feed("Finished selling Burial Talisman. Visit the Trade Market to claim your emeralds.", t), "Verkauf");
        check(!Trades.feed("Finished selling Burial Talisman.", t + 50), "Dieselbe Meldung zählt einmal");
        check(Trades.feed("Finished buying  Thunder Powder VI. Visit the Trade Market to claim your items.", t + 100), "Kauf");
        check(Trades.latest().get(0).item.equals("Thunder Powder VI") && Trades.open(false) == 1 && Trades.open(true) == 1, "Offen");
        check(!Trades.feed("Kynku: Finished selling Idol.", t + 9000), "Von einem Spieler geschrieben");
        check(!Trades.feed("Kynku shouts: 5 items were sold on the Trade Market", t + 9000), "Ruf");
        check(Trades.feed("Welcome to Wynncraft! play.wynncraft.com -/- wynncraft.com 3 items were sold on the Trade Market", t + 9000)
                && Store.state.soldAway == 3, "Während der Abwesenheit");
        Trades.visited();
        check(Trades.open(true) + Trades.open(false) + Store.state.soldAway == 0 && Trades.latest().size() == 2, "Fenster offen: erledigt");
        Store.state.deals.clear();
        Store.state.soldAwayAt = 0;
    }

    /** Jedes Bild aus skin.json gibt es, und jeder Name ist einer, nach dem Wynntils fragt. */
    private static void skin() {
        Skin.File file = Skin.read();
        var known = Arrays.stream(com.wynntils.utils.render.Texture.values()).map(Enum::name).collect(java.util.stream.Collectors.toSet());
        check(file.own.size() == 240 && file.items.size() == 122, "Bilder " + file.own.size() + " " + file.items.size());
        for (String name : file.own) {
            check(known.contains(name), "Unbekannt: " + name);
            try (var in = Skin.class.getResourceAsStream("/assets/wynnpath/textures/skin/" + name.toLowerCase() + ".png")) {
                check(in != null, "Bild fehlt: " + name);
                if (in == null || name.equals("BACKGROUND_SPLASH")) continue;
                var image = javax.imageio.ImageIO.read(in);
                var texture = com.wynntils.utils.render.Texture.valueOf(name);
                check(image.getWidth() == texture.width() && image.getHeight() == texture.height(), "Größe " + name + " "
                        + image.getWidth() + "x" + image.getHeight() + " statt " + texture.width() + "x" + texture.height());
            } catch (java.io.IOException e) {
                check(false, name + " " + e);
            }
        }
        for (String name : file.items.keySet()) check(known.contains(name), "Unbekannt: " + name);
        check(!file.icons.isEmpty(), "Icons-Liste leer");
        for (String name : file.icons) check(file.own.contains(name), "Icon nicht in own: " + name);
        boolean prevSkin = Store.state.ownSkin;
        boolean prevIcons = Store.state.ownIcons;
        try {
            Store.state.ownSkin = true;
            Store.state.ownIcons = false;
            check(Skin.of(com.wynntils.utils.render.Texture.WYNNCRAFT_ICON) == null, "Wynncraft-Icon aus");
            check(Skin.of(com.wynntils.utils.render.Texture.GEAR_ICONS) == null, "Gear-Icons aus");
            check(Skin.of(com.wynntils.utils.render.Texture.FAST_TRAVEL) == null, "Karten-Icon aus");
            check(Skin.of(com.wynntils.utils.render.Texture.BOSS_ALTAR) == null, "Boss-Altar-Icon aus");
            check(Skin.of(com.wynntils.utils.render.Texture.LEADERBOARD_BADGES) == null, "Abzeichen aus");
            check(Skin.of(com.wynntils.utils.render.Texture.CONFIG_BOOK_BACKGROUND) != null, "Fenster bleibt an");
            Store.state.ownSkin = false;
            Store.state.ownIcons = true;
            check(Skin.of(com.wynntils.utils.render.Texture.WYNNCRAFT_ICON) != null, "Wynncraft-Icon an");
            check(Skin.of(com.wynntils.utils.render.Texture.GEAR_ICONS) != null, "Gear-Icons an");
            check(Skin.of(com.wynntils.utils.render.Texture.FAST_TRAVEL) != null, "Karten-Icon an");
            check(Skin.of(com.wynntils.utils.render.Texture.CONFIG_BOOK_BACKGROUND) == null, "Fenster aus");
        } finally {
            Store.state.ownSkin = prevSkin;
            Store.state.ownIcons = prevIcons;
        }
        check(Skin.boxes(0, 100) == 0 && Skin.boxes(1, 100) == 1 && Skin.boxes(50, 100) == 3 && Skin.boxes(99, 100) == 5, "Kästchen");
    }
}
