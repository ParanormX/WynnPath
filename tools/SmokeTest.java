import de.wynnpfad.WeaponPick;
import de.wynnpfad.Crafting;
import de.wynnpfad.Data;
import de.wynnpfad.Judge;
import de.wynnpfad.Lang;
import de.wynnpfad.Mount;
import de.wynnpfad.Pins;
import de.wynnpfad.Chat;
import de.wynnpfad.Planner;
import de.wynnpfad.Store;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Lädt die Daten wie die Mod und rechnet jeden Build auf jedem Level einmal durch. */
public class SmokeTest {
    static int problems;

    static void checkPath(Data.Build b, java.util.List<String> have, Planner.Path path) {
        Data.Tree tree = Data.trees.get(b.cls);
        java.util.Set<String> open = new java.util.HashSet<>(have);
        int spent = have.stream().mapToInt(a -> tree.nodes.get(a).cost).sum();
        for (int i = 0; i < path.add().size(); i++) {
            String name = path.add().get(i);
            Data.Node node = tree.nodes.get(name);
            boolean connected = name.equals(tree.root) || node.adj.stream().anyMatch(open::contains);
            boolean free = open.stream().noneMatch(o -> node.locks.contains(o) || tree.nodes.get(o).locks.contains(name));
            spent += node.cost;
            check(connected && free && open.containsAll(node.need) && !open.contains(name) && spent <= 50
                    && path.cost().get(i) == spent, "Ungültiger Schritt " + b.id + " " + name);
            open.add(name);
        }
    }

    /** Baum lesen und Ausrüstung je Stufe suchen, wie der Knopf im Hub ("Meine Ausrüstung"). */
    static void optimizer() {
        Data.Build mine = Data.build("archer-morph-boltslinger");
        de.wynnpfad.Judge.Spell spell = de.wynnpfad.Judge.Spell.of("archer", mine.ab);
        System.out.println("Baum erkannt: " + spell.nodes() + " Umwandlung " + Arrays.toString(spell.conv())
                + " Elemente " + spell.elements() + " Kosten " + spell.cost());
        check(spell.conv() != null && spell.elements().containsAll(List.of("thunder", "air")), "Baum Donner/Luft");
        check(de.wynnpfad.Judge.Spell.of("archer", List.of("Arrow Bomb")) == null
                || de.wynnpfad.Judge.Spell.of("archer", List.of("Arrow Bomb")).conv() == null, "ohne Arrow Storm keine Umwandlung");
        List<String> worn = List.of("Maelstrom", "Morph-Steel", "Morph-Iron", "Illuminite", "Morph-Gold", "Morph-Topaz",
                "Morph-Emerald", "Neon", "Morph-Ruby");
        // Sprachen: Nachschlagen über den englischen Text, Vorlagen mit eingesetzten Werten
        String before = Store.state.lang;
        Store.state.lang = "fr";
        // 0.9.0: Boss-Altäre und Futter-Tabelle (Wiki)
        long altars = Data.spots.stream().filter(sp -> sp.kind.equals("altar")).count();
        check(altars == 15, "Boss-Altäre: " + altars);
        // Karte: Gebiete und Orte aus der offiziellen API
        try (var in = new java.io.InputStreamReader(SmokeTest.class.getResourceAsStream("/assets/wynnpath/map.json"),
                java.nio.charset.StandardCharsets.UTF_8)) {
            var map = com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
            int terr = map.getAsJsonArray("territories").size();
            int marks = map.getAsJsonArray("markers").size();
            check(terr > 300 && marks > 1000, "Karte: Gebiete " + terr + ", Orte " + marks);
            System.out.println("Karte: Gebiete " + terr + ", Orte " + marks);
        } catch (java.io.IOException e) {
            check(false, "Karte: " + e);
        }
        // Bomben-Uhr: echte Zeilen aus dem Spiel-Log (mehrzeilig und Kurzform), Ende per "expired"
        long t0 = 1_000_000L;
        for (String l : new String[]{"Combat Experience Bomb", "elmage has thrown a", "Combat XP Bomb and everyone gets",
                "Double XP for the next 20 minutes!", "", "Thank elmage"}) de.wynnpfad.Bombs.feed(l, t0, "WC12");
        de.wynnpfad.Bombs.feed("Nne has thrown a Profession Speed Bomb.", t0, "WC12");
        var bombs = de.wynnpfad.Bombs.active(t0 + 60_000);
        check(bombs.size() == 2 && bombs.stream().anyMatch(b -> b.type().equals("Combat XP") && b.minutesLeft(t0 + 60_000) == 19)
                && bombs.stream().anyMatch(b -> b.type().equals("Profession Speed") && b.minutesLeft(t0 + 60_000) == 9),
                "Bomben erkannt: " + bombs);
        de.wynnpfad.Bombs.feed("elmage Combat Experience Bomb has expired!", t0 + 120_000, "WC12");
        check(de.wynnpfad.Bombs.active(t0 + 120_000).size() == 1, "Bombe abgelaufen");
        check(de.wynnpfad.Bombs.active(t0 + 11 * 60_000).isEmpty(), "Bomben-Zeit vorbei");

        // Annihilation-Ansage (echte Zeile aus dem Spiel-Log, Zeilen mit Leerzeichen verbunden)
        check(de.wynnpfad.Anni.feed("Prepare to defend the province at the Corruption Portal in 3h 59m!", t0),
                "Anni-Ansage erkannt");
        check(de.wynnpfad.Anni.at(t0) == t0 + (3 * 60 + 59) * 60_000L, "Anni-Zeit 3h 59m");
        check("3h 59m".equals(de.wynnpfad.Anni.left(t0)), "Anni-Text, ist " + de.wynnpfad.Anni.left(t0));
        de.wynnpfad.Anni.feed("Prepare to defend the province at the Corruption Portal in 9m 59s!", t0);
        check("10m".equals(de.wynnpfad.Anni.left(t0)), "Anni 9m 59s → 10m");
        check(!de.wynnpfad.Anni.feed("Testament shouts: we do raids, annihilation, and more!", t0), "Anni: Werbung ignoriert");
        check(de.wynnpfad.Anni.at(t0 + 31 * 60_000L) == 0, "Anni vorbei");

        // Alte Items (Wiki-Liste)
        check(de.wynnpfad.Legacy.byName("Gert Mask") == de.wynnpfad.Legacy.Kind.DISCONTINUED, "Legacy: Gert Mask");
        check(de.wynnpfad.Legacy.byName("old black armour") == de.wynnpfad.Legacy.Kind.REMOVED, "Legacy: Old Black Armour");
        check(de.wynnpfad.Legacy.byName("Warp") == null, "Legacy: Warp ist kein altes Item");

        // Build-Import: kopierte Item-Liste (Format „> Name“, Pulver in Klammern)
        var parsed = de.wynnpfad.BuildImport.parse("https://example.org/#abc\n> Build:\n> Polyglot\n> Libra\n"
                + "> Omniverse\n> Conviction\n> Lumino Blossom\n> Lumino Blossom\n> Prowess\n"
                + "> Diamond Fusion Necklace\n> Warp [a7a7a7]\n> (Has Tomes and Aspects)");
        check(parsed.problem() == null, "Import gelesen");
        check("mage".equals(parsed.cls()), "Import Klasse mage, ist " + parsed.cls());
        check(java.util.Arrays.stream(parsed.gear()).allMatch(java.util.Objects::nonNull), "Import alle 9 Plätze");
        var own = de.wynnpfad.BuildImport.create(parsed);
        check(own.gear.length == Data.bands.length && own.ab != null && !own.ab.isEmpty(), "Import-Build vollständig");
        check("Warp".equals(own.gear[Data.bands.length - 1][1][0]), "Import Waffe oben");
        System.out.println("Import: Level " + parsed.level() + ", Vorlage-Pfad " + own.desc);
        check(de.wynnpfad.BuildImport.parse("https://example.org/#abc").problem() != null, "Nur-Link erkannt");
        check(Mount.minutes(10, false) == 1 && Mount.minutes(15, false) == 60 && Mount.minutes(20, false) == 360
                && Mount.minutes(25, true) == 480 && Mount.minutes(16, true) == 160, "Futter-Tabelle");
        check(Mount.estimated(11) && !Mount.estimated(12), "Futter: 11 geschätzt");
        check("1h20".equals(Mount.brief(80)) && "6h".equals(Mount.brief(360)) && "5m".equals(Mount.brief(5)),
                "Futter: Kurzform " + Mount.brief(80));
        // Vergleichsplätze: drei echte Items, eine Zeile je Wert, bester Wert markiert
        java.util.List<String> three = Data.items.values().stream().filter(it -> "helmet".equals(it.slot))
                .map(it -> it.name).sorted().limit(3).toList();
        java.util.List<Pins.Line> table = Pins.tableOf(three);
        check(three.size() == 3 && table.size() >= 5 && table.stream().allMatch(l -> l.values().length == 3),
                "Vergleich: Tabelle " + table.size());
        Pins.Line lv = table.get(0);
        int best = lv.best();
        check(best < 0 || java.util.Arrays.stream(lv.values()).allMatch(v -> v >= lv.values()[best]),
                "Vergleich: kleinstes Level gewinnt");
        check("Raw Spell Damage".equals(Pins.pretty("rawSpellDamage")), "Vergleich: Namen " + Pins.pretty("rawSpellDamage"));
        // Chat-Ton: eigener Name im Text ja, in der eigenen Zeile nein, Stichworte, Farbcodes weg
        check("Alex".equals(Chat.match("Bob: hi alex!", "Alex", true, java.util.List.of())), "Chat: Name");
        check(Chat.match("[Alex] Alex: hallo", "Alex", true, java.util.List.of()) == null, "Chat: eigene Zeile");
        check(Chat.match("Bob: hi alex", "Alex", false, java.util.List.of()) == null, "Chat: Name aus");
        check("raid".equals(Chat.match("Bob: wer kommt raid?", "Alex", true, java.util.List.of("raid"))), "Chat: Stichwort");
        check("Bob: hi".equals(Chat.clean("§aBob§f: hi\uE001")), "Chat: säubern");
        check("Niveau 42 requis".equals(Lang.t("Needs level 42", "Braucht Level 42")), "FR Vorlage: " + Lang.t("Needs level 42", ""));
        check("Paramètres".equals(Lang.t("Settings", "Einstellungen")), "FR genau");
        Store.state.lang = "es";
        check("hace 3 días".equals(Lang.t("3 days ago", "vor 3 Tagen")), "ES Vorlage");
        Store.state.lang = "it";
        check("Ora segui §eX§f. Apri l'inventario per vedere cosa viene dopo.".equals(
                Lang.t("You now follow §eX§f. Open your inventory to see what comes next.", "")), "IT Vorlage Mitte");
        check("unbekannt xyz".equals(Lang.t("unbekannt xyz", "-")), "IT Rückfall Englisch");
        Store.state.lang = "de";
        check("Einstellungen".equals(Lang.t("Settings", "Einstellungen")), "DE");
        Store.state.lang = before;
        long t = System.currentTimeMillis();
        de.wynnpfad.Optimizer.Plan plan = de.wynnpfad.Optimizer.plan("archer", mine.ab, 80, worn, false, 50);
        System.out.println("Optimierer: " + (System.currentTimeMillis() - t) + " ms, jetzt Schaden "
                + Math.round(plan.now()) + " Mana " + Math.round(plan.manaNow()) + " Set " + plan.focus());
        check(plan.bands().size() == Data.bands.length - Planner.bandIndex(80), "Optimierer: alle Stufen ab 80");
        for (de.wynnpfad.Optimizer.Result r : plan.bands()) {
            List<String> names = Arrays.stream(r.slots()).filter(java.util.Objects::nonNull).map(i -> i.name).toList();
            System.out.println("  " + r.low() + "-" + Data.bands[r.band()][1] + ": " + Math.round(r.damage())
                    + String.format(java.util.Locale.ROOT, " (%+.0f%%)", 100 * (r.damage() / plan.now() - 1))
                    + " Mana " + Math.round(r.mana()) + " Leben " + r.hp() + " Morph " + r.pieces(plan.focus())
                    + " SP " + Arrays.toString(r.points()) + " " + names);
            check(Arrays.stream(r.points()).sum() <= Planner.skillBudget(r.high())
                    && Arrays.stream(r.points()).max().getAsInt() <= 100, "Optimierer SP " + r.low());
            check(r.mana() >= plan.manaNow() - 1e-6, "Optimierer Mana " + r.low());
            check(Judge.warnings(Arrays.asList(r.slots()), r.high()).isEmpty(), "Optimierer Nachteil " + r.low() + " "
                    + Judge.warnings(Arrays.asList(r.slots()), r.high()));
            check(r.powdered() >= r.damage() && (r.powder() > 0) == (r.powdered() > r.damage()), "Optimierer Pulver " + r.low());
            System.out.println("    Pulver " + r.powder() + String.format(java.util.Locale.ROOT, " %+.1f%%",
                    100 * (r.powdered() / r.damage() - 1)));
            check(r.damage() >= plan.now() * 0.999, "Optimierer nicht schlechter als jetzt " + r.low());
            check(Arrays.stream(r.slots()).allMatch(i -> i == null || i.level <= r.high()), "Optimierer Level " + r.low());
        }
    }

    /** Kein selbst gerechneter Build darf dauernd Leben abziehen, stark bremsen oder fast kein Leben haben. */
    static void drawbacks() {
        int bad = 0;
        int all = 0;
        for (Data.Build b : Data.builds) {
            for (int i = 0; i < b.gear.length; i++) {
                for (int v = 0; v < 2; v++) {
                    all++;
                    List<Data.Item> items = Arrays.stream(b.gear[i][v]).filter(java.util.Objects::nonNull).map(Data.items::get).toList();
                    List<String> w = Judge.warnings(items, Data.bands[i][1]);
                    if (Arrays.stream(b.gear[i][v]).anyMatch(n -> n == null || n.isEmpty())) check(false, "leerer Platz " + b.id + " " + Data.bands[i][0]);
                    int high = Data.bands[i][1];
                    if (items.stream().anyMatch(it -> it.ids.getOrDefault("healthRegenRaw", 0) < -0.01 * (60 * high + 100))) check(false, "Blut-Teil in " + b.id + " " + high);
                    if (!w.isEmpty() && bad++ < 15) System.out.println("  Nachteil " + b.id + " " + Data.bands[i][0] + " " + v + " " + w);
                }
            }
        }
        System.out.println("Builds mit Dauer-Nachteil: " + bad + " von " + all);
        check(bad == 0, "Builds mit Dauer-Nachteil: " + bad);
        check(!Judge.warnings(List.of(Data.items.get("Zero")), 90).isEmpty(), "Zero muss gewarnt werden");
    }

    /** Der Fall aus dem Spiel: mehr DPS, weniger Spell Damage, Tempo und Skillpunkte beim Zauber-Build. */
    static void judge() {
        Data.Build morph = Data.build("archer-morph-boltslinger");
        check(Judge.goal(morph) == Judge.Axis.DAMAGE, "Ziel des Morph-Builds ist Schaden");
        Judge.Gear dreamer = new Judge.Gear(java.util.Map.of("spellDamage", 21, "walkSpeed", 16),
                Data.items.get("The Dreamer"));
        Judge.Gear sling = new Judge.Gear(java.util.Map.of("combatExperience", 5), Data.items.get("Spectral Slingshot"));
        Judge.Gear rest = new Judge.Gear(java.util.Map.of("spellDamage", 46, "walkSpeed", 10), null);
        int[] assigned = {16, 72, 19, 11, 16};
        Judge.Verdict v = Judge.compare(java.util.List.of(dreamer, rest), java.util.List.of(sling, rest), assigned, morph, 68);
        System.out.println("Slingshot statt Dreamer: " + v.outcome() + " Schaden "
                + Math.round(100 * v.change()[0]) + "% Tempo " + Math.round(100 * v.change()[Judge.Axis.SPEED.ordinal()]) + "%");
        Judge.Gear low = new Judge.Gear(java.util.Map.of("spellDamage", 10), null);
        Judge.Gear high = new Judge.Gear(java.util.Map.of("spellDamage", 30, "walkSpeed", -30, "rawHealth", -500), null);
        Judge.Verdict up = Judge.compare(java.util.List.of(dreamer, low), java.util.List.of(dreamer, high), assigned, morph, 68);
        check(up.outcome() == Judge.Outcome.UPGRADE, "Mehr Spell Damage muss besser sein");
        Judge.Verdict down = Judge.compare(java.util.List.of(dreamer, high), java.util.List.of(dreamer, low), assigned, morph, 68);
        check(down.outcome() == Judge.Outcome.DOWNGRADE, "Weniger Spell Damage muss schlechter sein");
    }

    /** Der Fall aus dem Spiel: Elementboni dürfen nur auf den Elementanteil der Waffe zählen. */
    static void chest() {
        Data.Build morph = Data.build("archer-morph-boltslinger");
        Judge.Gear twilight = new Judge.Gear(java.util.Map.of("airDamage", 16, "thunderDamage", 22),
                Data.items.get("Twilight"));
        Judge.Gear dravarden = new Judge.Gear(java.util.Map.of("airDamage", -47, "earthDamage", -30,
                "spellDamage", 19, "manaRegen", 5), Data.items.get("Dravarden"));
        int[] assigned = {16, 50, 24, 24, 46};
        for (String bow : new String[]{"The Dreamer", "Infinity"}) {
            Judge.Gear weapon = new Judge.Gear(java.util.Map.of(), Data.items.get(bow));
            Judge.Verdict v = Judge.compare(java.util.List.of(weapon, twilight), java.util.List.of(weapon, dravarden),
                    assigned, morph, 68);
            System.out.println("Dravarden statt Twilight mit " + bow + ": " + v.outcome() + " Schaden "
                    + Math.round(1000 * v.change()[0]) / 10.0 + "%");
            check(Math.abs(v.change()[0]) < 0.10, "Rüstungstausch mit " + bow + " weit unter 10 % Schaden");
        }
    }

    /** Fall aus dem Spiel: Dreamer mit zwei Donnerpulvern gegen Maelstrom. */
    static void bows() {
        Data.Build morph = Data.build("archer-morph-boltslinger");
        Judge.Gear rest = new Judge.Gear(java.util.Map.of("spellDamage", 25, "thunderDamage", 29, "airDamage", 31,
                "waterDamage", 25, "earthDamage", 21, "fireDamage", 15), null);
        Judge.Gear maelstrom = new Judge.Gear(java.util.Map.of("damage", 20, "waterDamage", 7, "airDamage", 17,
                "thunderDamage", 12), Data.items.get("Maelstrom"));
        int[] assigned = {24, 46, 24, 24, 42};
        for (boolean powdered : new boolean[]{false, true}) {
            Data.Item base = Data.items.get("The Dreamer");
            Judge.Gear dreamer = new Judge.Gear(java.util.Map.of("spellDamage", 21), base,
                    powdered ? new double[]{33, 0, 104, 0, 0, 45} : base.el);
            Judge.Verdict v = Judge.compare(java.util.List.of(dreamer, rest), java.util.List.of(maelstrom, rest),
                    assigned, morph, 70);
            System.out.println("Maelstrom statt Dreamer " + (powdered ? "mit" : "ohne") + " Pulver: Schaden "
                    + Math.round(100 * v.change()[0]) + "% Leben " + Math.round(100 * v.change()[1]) + "%");
        }
    }

    /** Fall aus dem Spiel: Az (80 Geschick) gegen Maelstrom, und ein Mythic-Angebot für 2 E. */
    static void az() {
        Data.Build morph = Data.build("archer-morph-boltslinger");
        check(Planner.oddOffer("Az", 2, 907166), "2 E für ein Mythic muss als falsch gelten");
        check(!Planner.oddOffer("Stretched Rawhide", 315, 48545), "Billiges Material bleibt ein Preis");
        java.util.List<String> other = java.util.List.of("Twilight", "Morph-Iron", "Illuminite", "Morph-Gold",
                "Morph-Topaz", "Morph-Emerald", "Bamboo Cuff", "Morph-Ruby");
        java.util.Map<String, java.util.Map<String, Integer>> ids = java.util.Map.of(
                "Twilight", java.util.Map.of("airDamage", 16, "thunderDamage", 22, "1stSpellCost", -12),
                "Morph-Iron", java.util.Map.of("airDamage", 15, "fireDamage", 15, "earthDamage", 15, "waterDamage", 15,
                        "thunderDamage", 15),
                "Illuminite", java.util.Map.of("spellDamage", 15, "waterDamage", 10, "thunderDamage", 8),
                "Morph-Gold", java.util.Map.of("spellDamage", 10, "manaRegen", 6),
                "Bamboo Cuff", java.util.Map.of("thunderDamage", 6, "earthDamage", 6));
        java.util.List<Judge.Gear> now = new java.util.ArrayList<>(), next = new java.util.ArrayList<>();
        for (String name : other) {
            Judge.Gear g = new Judge.Gear(ids.getOrDefault(name, java.util.Map.of()), Data.items.get(name));
            now.add(g);
            next.add(g);
        }
        now.add(new Judge.Gear(java.util.Map.of("damage", 20, "waterDamage", 7, "airDamage", 17, "thunderDamage", 12),
                Data.items.get("Maelstrom")));
        next.add(new Judge.Gear(java.util.Map.of("fireDamage", 44, "waterDamage", 50, "1stSpellCost", -23),
                Data.items.get("Az")));
        java.util.List<String> a = new java.util.ArrayList<>(other), b = new java.util.ArrayList<>(other);
        a.add("Maelstrom");
        b.add("Az");
        int points = java.util.Arrays.stream(Planner.minimum(b.stream().map(Data.items::get).toList())).sum();
        int level = Math.max(74, (points + 1) / 2 + 1);
        Judge.Verdict v = Judge.compare(now, next, Planner.skillPoints(morph, a, level),
                Planner.skillPoints(morph, b, level), morph, level);
        System.out.println("Az statt Maelstrom: Punkte " + points + ", ab Level " + level + ", Schaden "
                + Math.round(100 * v.change()[0]) + "% Leben " + Math.round(100 * v.change()[1]) + "% Mana "
                + Math.round(100 * v.change()[2]) + "%");
    }

    /** Fälle aus dem Spiel: Helm und zwei Bögen gegen den Maelstrom, dazu die Pulver-Tipps. */
    static void more() {
        Data.Build morph = Data.build("archer-morph-boltslinger");
        Judge.Gear chest = new Judge.Gear(java.util.Map.of("airDamage", 16, "thunderDamage", 22), Data.items.get("Twilight"));
        Judge.Gear rest = new Judge.Gear(java.util.Map.of("spellDamage", 10, "thunderDamage", 21, "airDamage", 15,
                "waterDamage", 15, "earthDamage", 21, "fireDamage", 15), null);
        Judge.Gear helm = new Judge.Gear(java.util.Map.of("spellDamage", 14, "thunderDamage", 6, "waterDamage", 9),
                Data.items.get("Illuminite"));
        Judge.Gear helio = new Judge.Gear(java.util.Map.of("rawSpellDamage", 70, "thunderDamage", -16),
                Data.items.get("Heliophobia"));
        Judge.Gear maelstrom = new Judge.Gear(java.util.Map.of("damage", 20, "waterDamage", 16, "airDamage", 18,
                "thunderDamage", 8), Data.items.get("Maelstrom"));
        int[] assigned = {24, 52, 24, 24, 46};
        for (Judge.Gear bow : java.util.List.of(maelstrom,
                new Judge.Gear(java.util.Map.of(), Data.items.get("Tornado Shot")))) {
            Judge.Verdict v = Judge.compare(java.util.List.of(bow, chest, rest, helm),
                    java.util.List.of(bow, chest, rest, helio), assigned, morph, 70);
            System.out.println("Heliophobia statt Illuminite mit " + bow.base().name + ": Schaden "
                    + Math.round(100 * v.change()[0]) + "%");
        }
        Judge.Gear over = new Judge.Gear(java.util.Map.of("spellDamage", 23), Data.items.get("Overclocker"));
        Judge.Gear infinity = new Judge.Gear(java.util.Map.of(), Data.items.get("Infinity"),
                new double[]{8, 13, 34, 13, 13, 13});
        for (Judge.Gear bow : java.util.List.of(over, infinity)) {
            Judge.Verdict v = Judge.compare(java.util.List.of(maelstrom, chest, rest, helm),
                    java.util.List.of(bow, chest, rest, helm), assigned, morph, 70);
            System.out.println(bow.base().name + " statt Maelstrom: Schaden " + Math.round(100 * v.change()[0])
                    + "% Mana " + Math.round(100 * v.change()[2]) + "%");
        }
        for (String name : new String[]{"Maelstrom", "Illuminite", "Twilight", "Morph-Iron", "Morph-Gold", "Heliophobia"}) {
            System.out.println("Pulver " + name + ": " + Planner.powderTip(Data.items.get(name), morph));
        }
        check(Planner.powderTip(Data.items.get("Morph-Gold"), morph).contains("Earth"), "Stiefel gleichen Erde aus");
    }

    /** Build-Eignung: verwendete Builds zuerst, sonst die mit Gewinn. */
    static void fits() {
        Data.Build morph = Data.build("archer-morph-boltslinger");
        for (String item : new String[]{"Bamboo Cuff", "Neon", "Anarchy", "Maelstrom"}) {
            Planner.Fit fit = Planner.fit("archer", item, morph, b -> b == morph ? 0.05 : null);
            System.out.println("Eignung " + item + ": " + fit.better() + "/" + fit.total()
                    + (fit.listed() ? " verwendet in " : " Gewinn in ")
                    + fit.names().stream().limit(3).map(Data.Build::name).toList() + " von " + fit.names().size());
            check(fit.total() > 0 && fit.better() == 1 && !fit.names().isEmpty(), "Eignung " + item);
            check(!fit.listed() || fit.names().stream().allMatch(b -> Planner.uses(b, item)), "verwendet " + item);
        }
    }

    /** Morph-Steel statt Twilight mit den Morph-Teilen aus dem Build. */
    static void morphSet() {
        Data.Build morph = Data.build("archer-morph-boltslinger");
        java.util.List<Judge.Gear> rest = new java.util.ArrayList<>();
        rest.add(new Judge.Gear(java.util.Map.of("damage", 20, "waterDamage", 16, "airDamage", 18, "thunderDamage", 8),
                Data.items.get("Maelstrom")));
        rest.add(new Judge.Gear(java.util.Map.of("spellDamage", 14, "thunderDamage", 6, "waterDamage", 9),
                Data.items.get("Illuminite")));
        rest.add(new Judge.Gear(java.util.Map.of("airDamage", 15, "fireDamage", 15, "earthDamage", 15,
                "waterDamage", 15, "thunderDamage", 15), Data.items.get("Morph-Iron")));
        rest.add(new Judge.Gear(java.util.Map.of("manaRegen", 6, "walkSpeed", 10, "healthRegen", 15, "spellDamage", 10,
                "mainAttackDamage", 10), Data.items.get("Morph-Gold")));
        rest.add(new Judge.Gear(java.util.Map.of("thunderDamage", 3, "earthDamage", 5, "rawMainAttackDamage", 15),
                Data.items.get("Bamboo Cuff")));
        java.util.List<String> accessories = java.util.List.of("Morph-Topaz", "Morph-Emerald", "Morph-Ruby");
        for (int worn : new int[]{3, 0}) {
            java.util.List<Judge.Gear> base = new java.util.ArrayList<>(rest);
            for (String name : accessories.subList(0, worn)) {
                base.add(new Judge.Gear(java.util.Map.of(), Data.items.get(name)));
            }
            java.util.List<Judge.Gear> now = new java.util.ArrayList<>(base);
            now.add(new Judge.Gear(java.util.Map.of("airDamage", 16, "thunderDamage", 22), Data.items.get("Twilight")));
            java.util.List<Judge.Gear> next = new java.util.ArrayList<>(base);
            next.add(new Judge.Gear(java.util.Map.of("earthDefence", 18, "thunderDefence", 19, "waterDefence", 18,
                    "fireDefence", 18, "airDefence", 11), Data.items.get("Morph-Steel")));
            java.util.List<String> a = new java.util.ArrayList<>();
            java.util.List<String> b = new java.util.ArrayList<>();
            now.forEach(g -> a.add(g.base().name));
            next.forEach(g -> b.add(g.base().name));
            int[] before = Planner.skillPoints(morph, a, 75);
            int[] after = Planner.skillPoints(morph, b, 75);
            Judge.Verdict v = Judge.compare(now, next, before, after, morph, 75);
            System.out.println("Morph-Steel statt Twilight, " + worn + " Morph-Accessoires, Level 75: " + v.outcome()
                    + " Schaden " + Math.round(1000 * v.change()[0]) / 10.0 + "% Leben "
                    + Math.round(100 * v.change()[1]) + "% Mana " + Math.round(100 * v.change()[2]) + "%");
            System.out.println("  " + Judge.setChanges(now, next));
        }
    }

    /** Zauber-Umwandlung, Major-IDs und Tomes. */
    static void rest() {
        for (String id : new String[]{"archer", "warrior", "mage", "assassin", "shaman"}) {
            Data.Build b = Data.builds.stream().filter(x -> x.cls.equals(id)).findFirst().orElseThrow();
            double[] c = Judge.conversion(b);
            System.out.println("Umwandlung " + id + ": " + Arrays.toString(c));
            check(c != null && c[0] > 0, "Umwandlung " + id);
        }
        java.util.List<Judge.Gear> none = java.util.List.of();
        java.util.List<Judge.Gear> infinity =
                java.util.List.of(new Judge.Gear(java.util.Map.of(), Data.items.get("Infinity")));
        System.out.println("  " + Judge.majorChanges(none, infinity));
        check(Judge.majorChanges(none, infinity).contains("neu"), "Major-ID");
        check(Data.sets.stream().anyMatch(s -> s.major != null), "Set-Major-IDs");
        // Tome-Punkte senken, was man selbst verteilen muss
        java.util.List<Data.Item> steel = java.util.List.of(Data.items.get("Morph-Steel"));
        int before = Arrays.stream(Planner.minimum(steel)).sum();
        Planner.tomePoints = new int[]{3, 3, 3, 3, 3};
        int after = Arrays.stream(Planner.minimum(steel)).sum();
        Planner.tomePoints = new int[5];
        check(after == before - 15, "Tome-Punkte " + before + " " + after);
    }

    /** Der Haken an der eigenen Waffe in allen Lagen, die im Spiel vorkamen. */
    static void weapons() {
        Object inBar = new Object(), bank = new Object(), dreamerSlot = new Object(), market = new Object();
        WeaponPick.Bow mael = new WeaponPick.Bow(inBar, "Maelstrom", "a", 100);
        WeaponPick.Bow dreamer = new WeaponPick.Bow(dreamerSlot, "The Dreamer", "d", 77);
        WeaponPick.Bow maelBank = new WeaponPick.Bow(bank, "Maelstrom", "a", 100);
        java.util.Map<String, WeaponPick.Bow> seen = java.util.Map.of("Maelstrom", mael, "The Dreamer", dreamer);
        java.util.List<WeaponPick.Bow> none = java.util.List.of();

        WeaponPick.Pick p = WeaponPick.pick(mael, java.util.List.of(mael), java.util.Map.of(), "Maelstrom");
        check(p.strongest() && p.reference() == null, "Haken: einziger Bogen");
        p = WeaponPick.pick(mael, java.util.List.of(dreamer, mael), seen, "Maelstrom");
        check(p.strongest() && p.reference() == dreamer, "Haken: mit zweitem Bogen");
        p = WeaponPick.pick(maelBank, java.util.List.of(dreamer), seen, "Maelstrom");
        check(p.strongest() && p.reference() == dreamer, "Haken: in der Bank");
        p = WeaponPick.pick(maelBank, java.util.List.of(dreamer), seen, null);
        check(p.strongest(), "Haken: in der Bank ohne Build");
        p = WeaponPick.pick(maelBank, none, seen, "Maelstrom");
        check(p.strongest(), "Haken: in der Bank, Leiste leer");
        p = WeaponPick.pick(dreamer, java.util.List.of(dreamer), seen, "Maelstrom");
        check(!p.strongest() && p.reference() == mael, "Dreamer gegen Maelstrom aus der Bank");
        p = WeaponPick.pick(new WeaponPick.Bow(market, "Maelstrom", "neu", 110), none, seen, "Maelstrom");
        check(!p.strongest() && p.reference() == mael, "Reroll gegen den alten Stand");
        p = WeaponPick.pick(new WeaponPick.Bow(market, "Az", "z", 130), java.util.List.of(mael), seen, "Maelstrom");
        check(!p.strongest() && p.reference() == mael, "Markt-Bogen bekommt keinen Haken");
        p = WeaponPick.pick(null, none, seen, "Maelstrom");
        check(p.reference() == mael && !p.strongest(), "Rüstung: Maßstab aus der Bank");
    }

    static void check(boolean ok, String what) {
        if (!ok && problems++ < 10) System.out.println("FEHLER " + what);
    }

    /** Ohne Angabe läuft alles; mit 1 bis 4 nur ein Teil, damit run_test.py die Teile nebeneinander starten kann. */
    public static void main(String[] args) {
        String part = args.length == 0 ? "1234" : args[0];
        Data.load();
        if (part.contains("1")) levels();
        if (part.contains("2")) paths();
        if (part.contains("3")) {
            base();
            judge();
            chest();
            bows();
            az();
            more();
            fits();
            morphSet();
            rest();
            weapons();
        }
        if (part.contains("4")) {
            optimizer();
            tools015();
            tools016();
            tools017();
            map017();
            rate019();
            craft020();
        }
        System.out.println("Teil " + part + ", Fehler " + problems);
    }

    private static void levels() {
        int checked = 0, fits = 0;
        for (Data.Build build : Data.builds) {
            check(build.w != null && !build.w.isEmpty(), "Gewichte " + build.id);
            check(build.how != null && build.howDe != null && build.nameDe != null, "Texte " + build.id);
            for (int level = 1; level <= 120; level++) {
                List<String> gear = new ArrayList<>();
                for (String name : build.gear[Planner.bandIndex(level)][0]) {
                    if (name != null && Data.items.get(name).level <= level) gear.add(name);
                }
                int[] points = Planner.skillPoints(build, gear, level);
                checked++;
                if (points != null) {
                    fits++;
                    check(Arrays.stream(points).sum() <= Planner.skillBudget(level)
                            && Arrays.stream(points).max().getAsInt() <= 100, "Skillpunkte " + build.id);
                }
                List<String> abilities = Planner.abilities(build, level);
                check(!abilities.isEmpty() && abilities.size() <= Planner.abilityPoints(level), "Baum " + build.id);
            }
        }
        System.out.println("Level-Stände " + checked + " (sofort tragbar " + fits + "), Fehler " + problems);
    }

    private static void base() {
        // Klassen aus der API: jede Klasse da, Archetyp-Namen = die Namen in den Builds, Werte 1-3
        check(Data.classes.size() == 5, "Klassen");
        for (Data.ClassInfo c : Data.classes.values()) {
            check(c.archetypes.size() == 3 && c.lore != null && c.loreDe != null, "Klasse " + c.id);
            for (Data.Archetype a : c.archetypes) {
                check(a.shortText != null && a.descDe != null, "Archetyp-Text " + a.name);
                for (int v : new int[]{a.damage, a.defence, a.range, a.speed, a.difficulty}) {
                    check(v >= 1 && v <= 3, "Archetyp-Wert " + a.name);
                }
                check(Data.builds.stream().anyMatch(b -> b.cls.equals(c.id) && b.arch.equals(a.name)),
                        "Builds für " + a.name);
            }
            for (Data.Build b : Data.builds) {
                if (b.cls.equals(c.id)) {
                    check(c.archetypes.stream().anyMatch(a -> a.name.equals(b.arch)), "Archetyp von " + b.id);
                }
            }
        }
        // Standard-Rollen: jede Klasse hat Tank, Zauber-Spam und Allround; Heiler, wo ein Archetyp heilt
        for (String c : new String[]{"archer", "warrior", "mage", "assassin", "shaman"}) {
            for (Data.Role r : new Data.Role[]{Data.Role.TANK, Data.Role.SPAM, Data.Role.ALLROUND}) {
                check(Data.builds.stream().anyMatch(b -> b.cls.equals(c) && b.role == r), r + " für " + c);
            }
        }
        for (String c : new String[]{"warrior", "mage", "shaman"}) {
            check(Data.builds.stream().anyMatch(b -> b.cls.equals(c) && b.role == Data.Role.HEAL), "Heiler für " + c);
        }
        for (Data.Spot s : Data.spots) {
            check(s.why != null && s.whyDe != null && s.name != null && s.kind != null, "Spot " + s.name);
        }
        for (Data.Area a : Data.areas) check(a.points.length >= 3, "Fläche " + a.label);
        for (Map.Entry<String, Data.Resource> e : Data.resources.entrySet()) {
            String name = e.getKey();
            Data.Resource r = e.getValue();
            String material = r.type.equals("mat") ? name.substring(name.lastIndexOf(' ') + 1) : null;
            check(!Crafting.results(r.makes, material).isEmpty(), "Crafting " + name);
        }
        for (String lang : new String[]{"en", "de"}) {
            Store.state.lang = lang;
            System.out.println("Oak Plank (" + lang + "): " + Crafting.results(Data.resources.get("Oak Plank").makes, "Plank")
                    .stream().map(p -> p[0] + ": " + p[1]).toList());
        }
        // Passung: wer das Morph-Set trägt, soll den eigenen Build ganz oben sehen
        Data.Build mine = Data.build("archer-morph-boltslinger");
        List<String> worn = Arrays.asList(mine.gear[Planner.bandIndex(67)][0]);
        List<Planner.Match> top = Planner.matches("archer", worn, mine.ab.subList(0, 20), 67, true);
        System.out.println("Passung: " + top.stream().limit(3).map(m -> m.build().name + " " + m.percent()).toList());
        check(top.get(0).percent() >= 90, "Passung");
        // Set-Bonus: das Morph-Outfit muss auf Level 68 tragbar sein
        int[] morph = Planner.skillPoints(mine, worn, 68);
        System.out.println("Morph-Outfit Lv 68: " + Arrays.toString(morph) + " von " + Planner.skillBudget(68));
        check(morph != null, "Set-Bonus");
        System.out.println("Sets: " + Data.sets.size());
        // Jedes Set im Spiel: mit allen Teilen muss gezählt werden und der Bonus gelten
        for (Data.SkillSet set : Data.sets) {
            if (set.parts.isEmpty()) {
                System.out.println("  ohne Teile in den Daten: " + set.name);
                continue;
            }
            java.util.List<Data.Item> all = set.parts.stream().map(Data.items::get).toList();
            check(all.stream().allMatch(java.util.Objects::nonNull), "Set-Teile fehlen " + set.name);
            check(Integer.valueOf(all.size()).equals(Planner.setCounts(all).get(set)), "Set-Zählung " + set.name);
            if (Planner.setStep(set.ids, all.size()) == null) {
                System.out.println("  " + set.name + ": " + all.size() + " Teile bekannt, Bonus erst ab "
                        + set.ids.keySet());
            }
        }
        Data.Item lens = Data.items.get("Stargazing Lens");
        check(Planner.setCounts(java.util.List.of(lens, lens)).containsValue(2), "zwei gleiche Ringe");
        System.out.println("Dein Pfad: " + mine.ab.size() + " Fähigkeiten, " + mine.abCost[mine.abCost.length - 1] + " AP");
        // Bewertung: mehr vom Richtigen ist mehr wert
        int[] none = new int[5];
        check(Planner.score(Map.of("spellDamage", 30), null, none, mine, 67)
                > Planner.score(Map.of("spellDamage", 10), null, none, mine, 67), "mehr Zauberschaden");
        check(Planner.score(Map.of("raw3rdSpellCost", -7), null, none, mine, 67) > 0, "billigere Zauber");
        check(Planner.score(Map.of("raw3rdSpellCost", 7), null, none, mine, 67) < 0, "teurere Zauber");
        System.out.println("Builds " + Data.builds.size() + ", Items " + Data.items.size() + ", Spots "
                + Data.spots.size() + ", Flächen " + Data.areas.size() + ", Ressourcen " + Data.resources.size());
    }

    private static void paths() {
        for (Data.Build b : Data.builds) check(b.abCost[b.abCost.length - 1] >= 48, "Pfad endet früh " + b.id);
        for (Data.Build b : Data.builds) {
            Planner.Path full = Planner.path(b, java.util.List.of());
            check(full.blocked().isEmpty() && full.extra().isEmpty(), "Pfad ab null unvollständig " + b.id);
            checkPath(b, java.util.List.of(), full);
        }
        // Weiterskillen: von den ersten 5, 12, 25 Schritten jedes anderen Builds derselben Klasse aus
        int continued = 0;
        for (Data.Build from : Data.builds) {
            for (Data.Build to : Data.builds) {
                if (!from.cls.equals(to.cls)) continue;
                for (int n : new int[]{5, 12, 25}) {
                    java.util.List<String> have = from.ab.subList(0, Math.min(n, from.ab.size()));
                    checkPath(to, have, Planner.path(to, have));
                    continued++;
                }
            }
        }
        System.out.println("Weiterführungen geprüft: " + continued);
    }

    /** 0.15.0: Einkaufsliste, Chat-Werkzeuge, Raid-Buch, Bomben als eine Zeile. */
    private static void tools015() {
        check(de.wynnpfad.Wants.parse("  ") == null, "Einkauf leer");
        check(de.wynnpfad.Wants.parse("12 aeolipile").count == 12, "Einkauf Menge vorn");
        check(de.wynnpfad.Wants.parse("12 aeolipile").name.equals("Aeolipile"), "Einkauf Schreibweise");
        check(de.wynnpfad.Wants.parse("Warp x2").count == 2 && de.wynnpfad.Wants.parse("Warp x2").name.equals("Warp"),
                "Einkauf Menge hinten");
        check(de.wynnpfad.Wants.parse("Warp").count == 1, "Einkauf ohne Menge");
        check(de.wynnpfad.Wants.suggest("aeoli", 3).contains("Aeolipile"), "Einkauf Vorschlag");

        var hide = de.wynnpfad.Chat.words("Discord.gg, wts ,x");
        check(hide.size() == 2, "Chat Wörter");
        check(de.wynnpfad.Chat.hides("[X] Bob: WTS Warp", hide), "Chat ausblenden");
        check(!de.wynnpfad.Chat.hides("[X] Bob: hallo", hide), "Chat behalten");
        check(de.wynnpfad.Chat.own("[Alex -> Bob] hi", "Alex"), "Eigene Privatnachricht");
        check(!de.wynnpfad.Chat.own("[Bob -> Alex] hi", "Alex"), "Fremde Privatnachricht");
        check(!de.wynnpfad.Chat.repeated("zeile", 1000), "Wiederholung 1");
        check(de.wynnpfad.Chat.repeated("zeile", 5000), "Wiederholung 2");
        check(!de.wynnpfad.Chat.repeated("zeile", 60_000), "Wiederholung alt");

        de.wynnpfad.Bombs.feed("Bob has thrown a Combat Experience Bomb and everyone gets double XP for the next 15 minutes!",
                1_000_000, "EU1");
        var bombs = de.wynnpfad.Bombs.active(1_000_000);
        check(bombs.stream().anyMatch(b -> b.type().equals("Combat XP") && b.minutesLeft(1_000_000) == 15),
                "Bombe in einer Zeile " + bombs);

        de.wynnpfad.Store.state.raids.clear();
        de.wynnpfad.Raids.add("Nest", 300_000, 1_000_000, true);
        de.wynnpfad.Raids.add("Nest", 300_000, 1_005_000, true); // dieselbe Meldung
        de.wynnpfad.Raids.add("Nest", 400_000, 2_000_000, true);
        de.wynnpfad.Raids.add("Nest", 90_000, 3_000_000, false);
        var sum = de.wynnpfad.Raids.summary(0).get("Nest");
        check(sum.done() == 2 && sum.failed() == 1 && sum.best() == 300_000 && sum.average() == 350_000
                && sum.last() == 400_000, "Raid-Summe " + sum);
        check(de.wynnpfad.Raids.time(319_440).equals("5:19") && de.wynnpfad.Raids.time(3_919_000).equals("1:05:19"),
                "Raid-Zeit");
        de.wynnpfad.Store.state.raids.clear();
        check(de.wynnpfad.BankBook.searchText("Warp").contains("wand") && de.wynnpfad.BankBook.searchText("Warp")
                .contains("mythic"), "Banksuche Art/Seltenheit " + de.wynnpfad.BankBook.searchText("Warp"));
    }

    /** 0.16.0: Raid-Räume und -Filter, HUD-Plätze, Warnungen, Chat-Namen, Bankfilter, Akten, Farben. */
    /** 0.17.0: Build-Editor, Schaden je Angriff, Baum-Regeln, Text-Format. */
    /** Karte: Symbole vorhanden, Städte vollständig, Kacheln überdecken sich bei keinem Zoom; Ziel der Kartentaste da. */
    private static void map017() {
        String problems = de.wynnpfad.MapScreen.problems();
        check(problems.isEmpty(), "Karte: " + problems);
        try {
            com.wynntils.features.map.MainMapFeature.class.getDeclaredMethod("openMainMap");
        } catch (NoSuchMethodException e) {
            check(false, "Kartentaste: openMainMap fehlt in Wynntils");
        }
        try {
            com.wynntils.features.map.GuildMapFeature.class.getDeclaredMethod("openGuildMap");
            var mini = com.wynntils.overlays.minimap.MinimapOverlay.class;
            mini.getDeclaredMethod("render", net.minecraft.client.gui.GuiGraphicsExtractor.class, com.mojang.blaze3d.platform.Window.class);
            for (String f : new String[]{"zoomLevel", "followPlayerRotation"}) {
                check(mini.getDeclaredField(f).getType() == com.wynntils.core.persisted.config.Config.class, "Kleine Karte: " + f);
            }
        } catch (ReflectiveOperationException e) {
            check(false, "Gildenkarte/kleine Karte: " + e);
        }
        check(de.wynnpfad.Plates.problems().isEmpty(), "Anzeigen: " + de.wynnpfad.Plates.problems());
        check(de.wynnpfad.Journal.problems().isEmpty(), "Abenteuerbuch: " + de.wynnpfad.Journal.problems());
        check(de.wynnpfad.Goal.problems().isEmpty(), "Ziele: " + de.wynnpfad.Goal.problems());
        check(de.wynnpfad.Journal.works(), "Abenteuerbuch: Felder von Wynntils fehlen");
        drawbacks();
        check(de.wynnpfad.TopBar.problems().isEmpty(), "Kompass: " + de.wynnpfad.TopBar.problems());
        try {
            var g = net.minecraft.client.gui.GuiGraphicsExtractor.class;
            var win = com.mojang.blaze3d.platform.Window.class;
            com.wynntils.overlays.minimap.CoordinatesOverlay.class.getDeclaredMethod("render", g, win);
            com.wynntils.overlays.ContentTrackerOverlay.class.getDeclaredMethod("render", g, win);
            com.wynntils.core.consumers.overlays.TextOverlay.class.getDeclaredMethod("render", g, win);
            var signs = com.wynntils.features.map.WorldWaypointDistanceFeature.class;
            signs.getDeclaredMethod("onRenderGuiPost", com.wynntils.mc.event.RenderEvent.Pre.class);
            signs.getDeclaredMethod("getBoundingIntersectPoint", net.minecraft.world.phys.Vec3.class, win);
            for (String f : new String[]{"renderedMarkers", "maxWaypointTextDistance", "scale"}) signs.getDeclaredField(f);
            Class<?> entry = Class.forName(signs.getName() + "$RenderedMarkerInfo");
            for (String m : new String[]{"markerInfo", "screenCoordinates", "distance", "additionalText"}) entry.getDeclaredMethod(m);
        } catch (ReflectiveOperationException e) {
            check(false, "Kompass/Quest-Zeile/Ziele: " + e);
        }
    }

    private static void tools017() {
        // Rechenbeispiel aus dem Forum-Guide: Botched Experiment, zwei Erd-Pulver IV
        de.wynnpfad.Sheet g = new de.wynnpfad.Sheet();
        g.put(0, "Botched Experiment");
        g.level = 105;
        g.addPowder(0, 1, 4);
        g.addPowder(0, 1, 4);
        g.skills = new int[]{37, 0, 0, 29, 23};
        var r = de.wynnpfad.Damage.calc(g, null);
        var main = r.rows().get(0);
        System.out.println("Botched Experiment " + g.cls + " " + Arrays.toString(main.parts()) + " normal " + main.normal()
                + " Punkte " + Arrays.toString(r.total()) + " " + r.ids());
        check(g.cls.equals("mage"), "Waffe setzt die Klasse");
        // Jeder WynnPath-Build im Editor: Baum gültig, Zahlen endlich, Text hin und zurück gleich
        int n = 0;
        for (Data.Build b : Data.builds) {
            for (int band : new int[]{2, Data.bands.length - 1}) {
                de.wynnpfad.Sheet s = de.wynnpfad.Sheet.of(b, band, true);
                var res = de.wynnpfad.Damage.calc(s, null);
                for (var row : res.rows()) {
                    check(Double.isFinite(row.average()) && row.crit() >= 0 && row.normal() >= 0,
                            "Zeile " + b.id + " " + row.name());
                }
                check(s.spent() <= Planner.abilityPoints(s.level), "Baum zu groß " + b.id);
                check(Arrays.stream(res.assigned()).sum() <= Math.max(res.budget(), res.need() == null ? 0
                        : Arrays.stream(res.need()).sum()), "Punkte " + b.id);
                de.wynnpfad.Sheet back = de.wynnpfad.Sheet.fromText(s.toText());
                check(back != null && back.toText().equals(s.toText()), "Text hin und zurück " + b.id);
                n++;
            }
        }
        System.out.println("Editor-Arbeitsflächen gerechnet: " + n);
        de.wynnpfad.Sheet a = de.wynnpfad.Sheet.of(Data.build("archer-morph-boltslinger"), Data.bands.length - 1, true);
        for (var row : de.wynnpfad.Damage.calc(a, "Arrow Storm").rows()) {
            System.out.printf("  %-28s %8.0f %8.0f %8.0f %s%n", row.name(), row.normal(), row.crit(), row.average(),
                    Arrays.toString(row.conv()));
        }
        var before = de.wynnpfad.Damage.calc(a, null);
        // Wurzel weg = Baum leer; ohne Wurzel nichts frei
        String root = Data.trees.get("archer").root;
        a.toggle(root);
        check(a.tree.isEmpty() && a.blocked(root) == null && a.blocked("Arrow Storm") != null, "Baum-Regeln");
        check(before.rows().size() > de.wynnpfad.Damage.calc(a, null).rows().size(), "ohne Baum keine Zauber");
        // Pulver: Stufe höchstens passend zum Item-Level, nicht mehr als Plätze
        de.wynnpfad.Sheet p = de.wynnpfad.Sheet.fromText("Maelstrom [t7t7t7]");
        check(p != null && p.level == 70 && "t7".equals(p.powders[0]), "Pulver " + (p == null ? null : p.powders[0]));
        check(de.wynnpfad.Sheet.fromText("https://example.org/x") == null, "Link ist kein Build");
        check(de.wynnpfad.EditorData.ingredients().size() == 973 + 35, "Zutaten und Pulver");
    }

    private static void tools016() {
        // Raid-Buch: Räume, Bestzeit zurücksetzen, Filter
        var raids = de.wynnpfad.Store.state.raids;
        raids.clear();
        var one = new java.util.LinkedHashMap<String, Long>(Map.of("Raum A", 60_000L));
        var two = new java.util.LinkedHashMap<String, Long>(Map.of("Raum A", 50_000L));
        de.wynnpfad.Raids.add("Nest", 300_000, 1_000_000, true, one, "Bob, Eva");
        de.wynnpfad.Raids.add("Nest", 290_000, 2_000_000, true, two, null);
        de.wynnpfad.Raids.add("Nexus", 100_000, 3_000_000, false, null, "Bob");
        var room = de.wynnpfad.Raids.rooms("Nest").get(0);
        check(room.best() == 50_000 && room.average() == 55_000 && room.count() == 2, "Raumzeit " + room);
        check(de.wynnpfad.Raids.list("", 0, 0).size() == 3 && de.wynnpfad.Raids.list("", 0, 0).get(0).at == 3_000_000,
                "Raid-Liste neueste zuerst");
        check(de.wynnpfad.Raids.list("bob", 0, 0).size() == 2, "Raid-Filter Mitspieler");
        check(de.wynnpfad.Raids.list("nest", 1_500_000, 1).size() == 1, "Raid-Filter Datum");
        check(de.wynnpfad.Raids.list("", 0, 2).size() == 1, "Raid-Filter gescheitert");
        check(de.wynnpfad.Raids.doneSince(1_500_000) == 1, "Raids der Sitzung");
        de.wynnpfad.Raids.resetBest("Nest", 1_500_000);
        check(de.wynnpfad.Raids.summary(0).get("Nest").best() == 290_000, "Bestzeit ab Zurücksetzen");
        de.wynnpfad.Raids.resetBest("Nest", 2_500_000);
        check(de.wynnpfad.Raids.summary(0).get("Nest").best() == 0 && de.wynnpfad.Raids.rooms("Nest").get(0).best() == 0,
                "Bestzeit zurückgesetzt");
        check(de.wynnpfad.Raids.summary(0).get("Nest").done() == 2, "Läufe bleiben nach dem Zurücksetzen");
        // Alter Lauf ohne Räume bekommt sie nachgetragen, doppelt zählt er nicht
        de.wynnpfad.Raids.add("Alt", 10_000, 9_000_000, true);
        de.wynnpfad.Raids.add("Alt", 10_000, 9_001_000, true, one, null);
        check(raids.size() == 4 && raids.get(3).rooms == one, "Räume nachgetragen");
        raids.clear();
        de.wynnpfad.Store.state.raidBestFrom.clear();

        // HUD: Ecke → Anker → Ecke, Rand, Wachsen nach innen
        for (int[] c : new int[][]{{10, 20}, {500, 300}, {250, 100}, {3, 3}}) {
            for (boolean center : new boolean[]{false, true}) {
                int[] back = de.wynnpfad.Hud.corner(de.wynnpfad.Hud.anchor(c[0], c[1], 80, 640, 360, center), 80, 22, 640, 360);
                check(Math.abs(back[0] - c[0]) <= 1 && Math.abs(back[1] - c[1]) <= 1, "HUD-Platz " + c[0] + " " + back[0]);
            }
        }
        int[] rightSide = de.wynnpfad.Hud.anchor(500, 50, 80, 640, 360, false);
        check(Math.abs(de.wynnpfad.Hud.corner(rightSide, 120, 11, 640, 360)[0] - 460) <= 1, "HUD wächst nach innen");
        int[] small = de.wynnpfad.Hud.corner(new int[]{1000, 1000, 0}, 80, 22, 320, 180);
        check(small[0] + 80 <= 320 && small[1] + 22 <= 180, "HUD bleibt im Bild");

        // Warnungen: einmal je Durchgang, kurze Effekte nie
        var seen = new java.util.HashMap<String, de.wynnpfad.Warn.Seen>();
        check(!de.wynnpfad.Warn.due(seen, "Trank", 120, 10, 60), "Warnung zu früh");
        check(de.wynnpfad.Warn.due(seen, "Trank", 9, 10, 60), "Warnung fällig");
        check(!de.wynnpfad.Warn.due(seen, "Trank", 8, 10, 60), "Warnung nur einmal");
        check(!de.wynnpfad.Warn.due(seen, "Trank", 180, 10, 60) && de.wynnpfad.Warn.due(seen, "Trank", 10, 10, 60),
                "Warnung nach neuem Trank");
        check(!de.wynnpfad.Warn.due(seen, "Kurz", 8, 10, 60), "Kurzer Effekt");
        check(!de.wynnpfad.Warn.due(seen, "Ohne Zeit", -1, 10, 0), "Effekt ohne Zeit");
        var clock = new java.util.HashMap<Integer, long[]>();
        check(de.wynnpfad.Warn.left(clock, 1, 20, 0) == 20 && de.wynnpfad.Warn.left(clock, 1, 20, 5000) == 15
                && de.wynnpfad.Warn.left(clock, 1, 14, 6000) == 14 && de.wynnpfad.Warn.left(clock, 1, 14, 60_000) == 0,
                "Totem-Uhr läuft weiter");

        // Einblendung und Stichworte mit eigenem Text
        check(de.wynnpfad.Notice.strength(-1, 3500, 0) == 0 && de.wynnpfad.Notice.strength(3500, 3500, 2) == 0
                && de.wynnpfad.Notice.strength(1000, 3500, 0) == 1, "Einblendung Deckkraft");
        String words = "raid=Raid geht los!, Warp";
        check(de.wynnpfad.Chat.keys(words).equals(java.util.List.of("raid", "warp")), "Stichworte " + de.wynnpfad.Chat.keys(words));
        check(de.wynnpfad.Chat.label(words, "raid").equals("Raid geht los!") && de.wynnpfad.Chat.label(words, "warp").equals("warp"),
                "Stichwort-Text");
        check("raid".equals(de.wynnpfad.Chat.match("Bob: raid?", "Alex", true, de.wynnpfad.Chat.keys(words))), "Stichwort-Treffer");

        // Namen im Chat
        var nobody = java.util.List.<String>of();
        check("Bob_1".equals(de.wynnpfad.ChatNames.at("\uE040\uE041 Bob_1: hallo du", 5, nobody)), "Chat-Name");
        check(de.wynnpfad.ChatNames.at("Bob_1: hallo du", 8, nobody) == null, "Chat-Text ist kein Name");
        check("Bob_1".equals(de.wynnpfad.ChatNames.at("Eva: hallo bob_1", 12, java.util.List.of("Bob_1"))), "Party-Name im Text");
        check("Bob_1".equals(de.wynnpfad.ChatNames.at("Bob_1 shouts: hi", 0, nobody))
                && de.wynnpfad.ChatNames.at("Bob_1 shouts: hi", 8, nobody) == null, "Chat-Ruf");
        check(de.wynnpfad.ChatNames.at("Bob_1 [EU12]: hi", 8, nobody) == null, "Welt ist kein Name");
        check(de.wynnpfad.ChatNames.at("You found a chest", 5, nobody) == null, "Systemzeile");
        check("Echt_1".equals(de.wynnpfad.ChatNames.realName("§fOld Man§7's real username is §fEcht_1")), "Spitzname");

        // Bank: was die Übersicht zeigt
        check(de.wynnpfad.BankView.shows(true, true, 0, false, 0, true, true, true), "Offene Seite bleibt");
        check(!de.wynnpfad.BankView.shows(false, true, 0, false, 0, true, false, false), "Leere Seite weg");
        check(!de.wynnpfad.BankView.shows(false, false, 0, false, 0, false, true, false)
                && de.wynnpfad.BankView.shows(false, false, 0, false, 0, true, false, false), "Nie geöffnete Seite");
        check(!de.wynnpfad.BankView.shows(true, true, 5, true, 2, false, false, true)
                && de.wynnpfad.BankView.shows(false, true, 5, true, 2, false, false, true), "Suche ohne offene Seite");
        check(de.wynnpfad.Bags.isBag("Rare Crafter Bag [1/3]") && !de.wynnpfad.Bags.isBag("Crafter Bag"), "Crafter-Tasche");

        // Einkaufsliste als HUD
        var want = de.wynnpfad.Wants.parse("12 Aeolipile");
        var open = new de.wynnpfad.Wants.Progress(want, 3, nobody);
        var full = new de.wynnpfad.Wants.Progress(want, 12, nobody);
        check(de.wynnpfad.Wants.lines(java.util.List.of(full), 5).isEmpty(), "Einkauf fertig");
        check(de.wynnpfad.Wants.lines(java.util.List.of(open, full, open, open), 2).size() == 4, "Einkauf gekürzt");

        // Akten: Dungeons trennen, neueste Saison
        var dungeons = com.google.gson.JsonParser.parseString("{\"total\":9,\"list\":{\"Ice Barrows\":2,"
                + "\"Corrupted Ice Barrows\":4,\"Infested Pit\":3}}").getAsJsonObject();
        check(de.wynnpfad.Lookup.list(dungeons, false).get(0).getKey().equals("Infested Pit")
                && de.wynnpfad.Lookup.list(dungeons, false).size() == 2 && de.wynnpfad.Lookup.list(dungeons, true).size() == 1
                && de.wynnpfad.Lookup.list(null, null).isEmpty(), "Dungeons getrennt");
        var types = com.google.gson.JsonParser.parseString("{\"list\":[\"guildSeason9\",\"guildSeason34\",\"guildLevel\"]}")
                .getAsJsonObject();
        check(de.wynnpfad.Lookup.newestSeason(types) == 34 && de.wynnpfad.Lookup.newestSeason(null) == 0, "Neueste Saison");

        // Farbschwäche: Farben und Farbcodes tauschen und zurück
        int green = de.wynnpfad.Ui.GREEN;
        check(de.wynnpfad.Ui.tint("§agut §cschlecht").equals("§agut §cschlecht"), "Farben normal");
        de.wynnpfad.Ui.colors(true);
        check(de.wynnpfad.Ui.GREEN != green && de.wynnpfad.Ui.tint("§agut §cschlecht").equals("§bgut §6schlecht"), "Farbschwäche an");
        de.wynnpfad.Ui.colors(false);
        check(de.wynnpfad.Ui.GREEN == green, "Farbschwäche aus");

        // Alte Einstellungsdatei ohne die neuen Felder: Standardwerte bleiben, ein alter Raid-Lauf ist lesbar
        var old = new com.google.gson.Gson().fromJson("{\"hud\":[\"raid\"],\"raids\":[{\"raid\":\"Nest\",\"ms\":5,\"at\":7,"
                + "\"ok\":true}]}", de.wynnpfad.Store.State.class);
        check(old.hudPos != null && old.warnEffects && old.effectHide.isEmpty() && old.raids.get(0).rooms == null
                && old.raidBestFrom.isEmpty(), "Alte Einstellungen");
        var placed = new com.google.gson.Gson().fromJson("{\"hudPos\":{\"raid\":[1,2,0]}}", de.wynnpfad.Store.State.class);
        check(placed.hudPos.get("raid")[1] == 2, "HUD-Platz gespeichert");
    }

    /** 0.19.0: Gewichte der Würfe, Farben, Optionsliste. */
    private static void rate019() {
        check(de.wynnpfad.Options.problems().isEmpty(), "Optionen: " + de.wynnpfad.Options.problems());
        check(de.wynnpfad.Options.next(new int[]{5, 10, 20}, 10) == 20 && de.wynnpfad.Options.next(new int[]{5, 10, 20}, 20) == 5
                && de.wynnpfad.Options.next(new int[]{5, 10, 20}, 7) == 10, "Optionen: nächster Wert");
        long start = System.nanoTime();
        int count = 0;
        for (Data.Item item : Data.items.values()) {
            if (item.ids.isEmpty() || !"mythic".equalsIgnoreCase(item.tier) && count % 7 != 0) {
                count++;
                continue;
            }
            count++;
            List<String> keys = new ArrayList<>(item.ids.keySet());
            double[] low = new double[keys.size()];
            double[] high = new double[keys.size()];
            for (int i = 0; i < low.length; i++) {
                int v = item.ids.get(keys.get(i));
                low[i] = v * 0.4;
                high[i] = v * 1.6;
            }
            for (int source = 0; source < 5; source++) {
                double[] w = de.wynnpfad.Weigh.weights(item, keys, low, high, null, false, source);
                double sum = 0;
                boolean ok = true;
                for (double v : w) {
                    sum += v;
                    ok &= v >= 0 && !Double.isNaN(v);
                }
                check(ok && Math.abs(sum - 1) < 1e-6, "Gewichte " + item.name + " Quelle " + source + ": " + sum);
                double[] full = new double[w.length];
                Arrays.fill(full, 100);
                check(Math.abs(de.wynnpfad.Weigh.total(w, full) - 100) < 1e-6, "Bestwurf = 100 % " + item.name);
            }
        }
        System.out.println("Gewichte: " + (System.nanoTime() - start) / 1_000_000 + " ms");
        // Ein Schadensbuild gewichtet Zauberschaden höher als Tempo; „nur Mana“ zählt nur Mana
        Data.Build mine = Data.build("archer-morph-boltslinger");
        Data.Item ring = Data.items.values().stream().filter(i -> i.slot.equals("ring") && i.level > 80).findFirst().orElseThrow();
        double[] w = de.wynnpfad.Weigh.weights(ring, List.of("spellDamage", "walkSpeed", "manaRegen"), new double[]{3, 3, 3},
                new double[]{13, 13, 13}, mine, false, 0);
        check(w[0] > w[1], "Schaden vor Tempo: " + Arrays.toString(w));
        double[] mana = de.wynnpfad.Weigh.weights(ring, List.of("spellDamage", "walkSpeed", "manaRegen"), new double[]{3, 3, 3},
                new double[]{13, 13, 13}, mine, false, 4);
        check(mana[2] > 0.999, "Nur Mana: " + Arrays.toString(mana));
        check(de.wynnpfad.Weigh.color(0) == de.wynnpfad.Ui.RED && de.wynnpfad.Weigh.color(100) == de.wynnpfad.Ui.CYAN, "Farben");
        check(de.wynnpfad.Backs.mountColor("Crimson") != 0 && de.wynnpfad.Backs.mountColor("neu") == 0, "Reittier-Farbe");
        check(de.wynnpfad.Reveal.fill(0, 0) == 0 && de.wynnpfad.Reveal.fill(5000, 3) == 1
                && de.wynnpfad.Reveal.fill(100, 2) == 0, "Balken");
    }

    /** Crafting-Rechner gegen die Beispiele und Tabellen aus dem Wiki (wissen/crafting-und-pulver.md). */
    static void craft020() {
        de.wynnpfad.Craft.Plan p = new de.wynnpfad.Craft.Plan();
        p.type = "bow";
        p.from = 117;
        p.grid = new String[]{"Foul Fairy Dust", "Obelisk Core", null, null, null, null};
        de.wynnpfad.Craft.Result r = de.wynnpfad.Craft.calc(p.fix());
        check(r.strength[0] == -100 && r.strength[1] == 100, "Obelisk Core dreht um: " + Arrays.toString(r.strength));
        check(Arrays.equals(r.ids.get("manaRegen"), new int[]{7, 8}), "Umgedrehtes Mana: " + Arrays.toString(r.ids.get("manaRegen")));
        check(Arrays.equals(r.ids.get("spellDamage"), new int[]{-16, -12}), "Umgedrehter Zauberschaden");
        check(r.need[2] == -30 && r.life[0] == 571 - 96 - 131, "Mindestwert und Haltbarkeit: " + r.need[2] + " " + r.life[0]);
        // Runden immer nach unten: +1 bei 150 % bleibt 1, -1 wird -2
        p.grid = new String[]{"Bob's Tear", null, null, null, null, null};
        check(Arrays.equals(de.wynnpfad.Craft.strength(p.grid), new int[]{100, 100, 125, 100, 125, 100}), "Bob's Tear wirkt nach unten");
        p.grid = new String[]{"Decaying Heart", null, null, null, null, null};
        check(Arrays.equals(de.wynnpfad.Craft.strength(p.grid), new int[]{100, 0, 0, 160, 160, 160}), "Decaying Heart: "
                + Arrays.toString(de.wynnpfad.Craft.strength(p.grid)));
        // Trank-Tabelle im Wiki: Körner Stufe 3, Öl Stufe 1 = +26,66 %
        de.wynnpfad.Craft.Plan potion = new de.wynnpfad.Craft.Plan();
        potion.type = "potion";
        potion.from = 10;
        de.wynnpfad.Craft.Result plain = de.wynnpfad.Craft.calc(potion.fix());
        check(plain.health[0] == 60 && plain.charges == 3 && plain.life[0] == 3, "Trank ohne Zutaten");
        potion.tier2 = 3;
        check(de.wynnpfad.Craft.calc(potion).health[0] == 75 || de.wynnpfad.Craft.calc(potion).health[0] == 76, "Körner Stufe 3");
        // Speer Lv 10-13 im Wiki: 12-15 bis 15-18, Haltbarkeit 207-217
        de.wynnpfad.Craft.Plan spear = new de.wynnpfad.Craft.Plan();
        spear.from = 10;
        de.wynnpfad.Craft.Result sp = de.wynnpfad.Craft.calc(spear.fix());
        check(Arrays.equals(sp.damage, new int[]{12, 15, 15, 18}) && sp.life[0] == 207 && sp.life[1] == 217, "Speer: "
                + Arrays.toString(sp.damage));
        // Verteilung: Summe 1, Länge wie der Bereich, für jede Zutat auf jedem Platz
        int n = 0;
        for (String name : de.wynnpfad.EditorData.ingredients().keySet()) {
            var ing = de.wynnpfad.EditorData.ingredients().get(name);
            for (String type : de.wynnpfad.Craft.TYPES) {
                if (!ing.skills.contains(de.wynnpfad.Craft.recipes().get(type).get(0).skill())) continue;
                de.wynnpfad.Craft.Plan one = new de.wynnpfad.Craft.Plan();
                one.type = type;
                one.from = 117;
                Arrays.fill(one.grid, name);
                de.wynnpfad.Craft.Result res = de.wynnpfad.Craft.calc(one.fix());
                for (var e : res.ids.entrySet()) {
                    double[] chance = de.wynnpfad.Craft.chances(one, e.getKey());
                    check(chance.length == e.getValue()[1] - e.getValue()[0] + 1 && Math.abs(Arrays.stream(chance).sum() - 1) < 1e-9,
                            "Verteilung " + name + " " + e.getKey());
                    n++;
                }
                de.wynnpfad.Craft.Plan back = de.wynnpfad.Craft.Plan.parse(one.toLine());
                check(back != null && back.toLine().equals(one.toLine()), "Rezept als Text " + name);
                break;
            }
        }
        System.out.println("Crafting-Verteilungen: " + n);
        check(de.wynnpfad.Craft.Plan.parse("WynnPath craft: x | bow | 9") == null, "Kaputter Text");
        // Gecraftetes Teil im Editor, auch über Kopieren und Einfügen
        p.name = "Testbogen";
        p.grid = new String[]{"Foul Fairy Dust", null, null, null, null, null};
        de.wynnpfad.Craft.save(p);
        de.wynnpfad.Sheet s = new de.wynnpfad.Sheet();
        s.level = 119;
        s.put(0, "✎ Testbogen");
        s.fix();
        check(s.gear[0] != null, "Gecraftete Waffe im Editor");
        check(!de.wynnpfad.Damage.calc(s, null).rows().isEmpty() && de.wynnpfad.Damage.calc(s, null).rows().get(0).average() > 100, "Schaden mit gecrafteter Waffe");
        String text = s.toText();
        de.wynnpfad.Store.state.crafts.clear();
        de.wynnpfad.Craft.Plan other = p.copy();
        other.tier1 = 3;
        de.wynnpfad.Craft.save(other);
        de.wynnpfad.Sheet again = de.wynnpfad.Sheet.fromText(text);
        check(again != null && "✎ Testbogen (2)".equals(again.gear[0]) && de.wynnpfad.Store.state.crafts.size() == 2,
                "Einfügen überschreibt kein eigenes Rezept: " + (again == null ? null : again.gear[0]));
        check(de.wynnpfad.Search.items("testbogen", "", "", 999, false).size() == 2, "Gecraftetes in der Suche");
        check(s.toBuild().gear.length > 0, "Build ohne gecraftete Teile");
        de.wynnpfad.Store.state.crafts.clear();
        // XP-Weg: genug XP, und der letzte Schritt ist nicht zu groß
        for (int from = 1; from < 131; from += 7) {
            for (int f = 1; f <= 4; f++) {
                long need = 0;
                for (int l = from; l < 132; l++) need += de.wynnpfad.Craft.levelXp(l);
                double sum = 0;
                for (de.wynnpfad.Jobs.Step st : de.wynnpfad.Jobs.plan("bow", from, 0, 132, f)) sum += st.count() * (double) st.recipe().xp() * f;
                check(sum >= need && sum - need < 7100.0 * f, "XP-Weg ab " + from + " ×" + f + ": " + (sum - need));
            }
        }
        check(de.wynnpfad.Craft.levelXp(1) == 30 && de.wynnpfad.Craft.levelXp(131) == 66287449L && de.wynnpfad.Craft.levelXp(132) == 0, "XP-Tabelle");
    }
}
