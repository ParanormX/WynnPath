package de.wynnpfad;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Alles, was die Mod sich merkt: Auswahl je Charakter, gesehene Preise, eigene Farm-Spots. */
public final class Store {
    /** Ein gespeicherter Ability-Baum. */
    public static final class SavedTree {
        public String name;
        public String cls;
        public List<String> nodes = new ArrayList<>();
    }

    public static final class Character {
        /** Werte der angelegten Tomes nach API-Namen, gelesen beim Öffnen des Tome-Menüs. */
        public java.util.Map<String, Integer> tomes;
        /** Namen der angelegten Tomes, ebenfalls aus dem Tome-Menü. */
        public List<String> tomeNames;
        /** Höchste schon erreichte Design-Stufe, -1 = noch keine gesehen. */
        public int look = -1;
        public String build;
        public boolean luxury;
        /** Klasse und Level zum Wiedererkennen, z. B. für die Lagerliste. */
        public String label;
    }

    public static final class Price {
        public long lowest;
        public long last;
        public int seen;
        public long time;
    }

    /** Ein Item auf einer gemerkten Lagerseite (siehe Storage). */
    public static final class Stored {
        public String name;
        public int count;
    }

    public static final class Page {
        public List<Stored> items = new ArrayList<>();
        public long time;
    }

    public static final class State {
        /** Optimierer: Mindestleben in Prozent vom jetzigen. */
        public int optHealth = 50;
        public boolean auto = true;
        public boolean panel = true;
        public boolean panelRight = false;
        public String lang = "en";
        /** Nur-Lese-Schlüssel der Preisdatenbank, den der Spieler selbst einträgt. */
        public String apiKey = "";
        public boolean infoCard = true;
        /** "auto" folgt dem Level, sonst die Kennung eines festen Designs. */
        public String theme = "fruma";
        /** Stand der Einstellungen, für einmalige Umstellungen beim Update. */
        public int version;
        public boolean marks = true;
        public boolean areas = true;
        public boolean areasAllLevels = false;
        /** Farm-Orte als Symbole auf der großen Karte. */
        public boolean mapSpots = true;
        public String marked = "";
        /** Futter-Erinnerung (siehe Mount): Durchschnitts-Limit, Kibble statt Material, Futter im Trog, Ende. */
        public int mountAvg = 15;
        public boolean mountKibble;
        public int mountItems = 5;
        public long mountDone;
        public Map<String, Character> characters = new HashMap<>();
        public Map<String, Price> prices = new HashMap<>();
        /** Lagerbuch: Seite (Lager|Besitzer|Seite) → Inhalt beim letzten Öffnen. */
        public Map<String, Page> storage = new HashMap<>();
        /** Bank-Übersicht neben dem offenen Lager: an/aus, Platzgröße in Pixeln, eigene Seitennamen. */
        public boolean bankView = true;
        public int bankCell = 12;
        public Map<String, String> pageNames = new HashMap<>();
        /** HUD-Zeilen, die an sind (siehe Hud), und ihre Lage in Promille des Bildschirms. */
        public List<String> hud = new ArrayList<>(List.of("raid", "wear", "jobs"));
        public int hudX = 8;
        public int hudY = 300;
        /** Eigene Plätze einzelner HUD-Blöcke: {Anker x, Anker y in Promille, 0 links / 1 rechts / 2 Mitte}. */
        public Map<String, int[]> hudPos = new HashMap<>();
        /** Bestzeiten eines Raids zählen erst ab hier (nach „Bestzeit zurücksetzen“). */
        public Map<String, Long> raidBestFrom = new HashMap<>();
        /** Bank-Übersicht: leere / nie geöffnete Seiten weglassen, offene Seite nicht mit durchsuchen. */
        public boolean bankHideEmpty;
        public boolean bankHideUnseen;
        public boolean bankSkipOpen;
        /** Einblendung in der Bildschirmmitte: bei Stichwort, Farbe, Bewegung und Ton (siehe Notice). */
        public boolean noticeWords = true;
        public int noticeColor;
        public int noticeMove;
        public int noticeSound = 1;
        /** Warnungen (siehe Warn): auslaufende Effekte und Totems mit Schwelle in Sekunden, Haltbarkeit laut. */
        public boolean warnEffects = true;
        public int warnEffectsAt = 10;
        public boolean warnTotem;
        public int warnTotemAt = 5;
        public boolean durabilityLoud = true;
        /** Effekte im HUD: Wörter zum Weglassen, kürzeste Restzeit zuerst. */
        public String effectHide = "";
        public boolean effectSort;
        /** Rechtsklick auf einen Spielernamen im Chat öffnet die Akte. */
        public boolean chatRecord = true;
        /** Blau und Orange statt Grün und Rot. */
        public boolean colorBlind;
        /** Stall (siehe Stable): gesehene Reittiere, Ziel (0 alles voll, 1 Zucht), Hearty Kibble bis Stufe, Tooltip-Zeile. */
        public List<Stable.Own> mounts = new ArrayList<>();
        public int mountGoal;
        public int mountTreat;
        public boolean mountTip = true;
        /** Beute aus selbst geöffneten Raid-Kisten und eigene Bewertung der Aspekte (1 bis 5 Sterne). */
        public List<Loot.Haul> raidLoot = new ArrayList<>();
        public Map<String, Integer> aspectStars = new HashMap<>();
        /** Wegpunkt-Pakete (siehe Marks) und ihre Sichtweite in Blöcken. */
        public List<Marks.Pack> packs = new ArrayList<>();
        public int markRange = 200;
        /** Bank-Übersicht: feste Zahl an Spalten und Zeilen (0 = so viele wie passen), weiches Scrollen. */
        public int bankCols;
        public int bankRows;
        public boolean smooth = true;
        /** Chatzeilen: gleiche stapeln (Fenster in Minuten), kopieren, Links, Spoiler, echte Namen. */
        public boolean chatStack;
        public int chatStackMin = 1;
        public boolean chatCopy = true;
        public boolean chatLinks = true;
        public boolean chatSpoiler = true;
        public boolean chatNick;
        /** Vorschläge zum Anklicken: Bomben teilen, neue Bombe holen. */
        public boolean bombAsk = true;
        public boolean bombAgain = true;
        /** Anzeige (siehe View). */
        public boolean hideBoard;
        public boolean skipFront;
        public boolean ownName;
        public int screenScale;
        /** Eigener Ton: Datei in config/wynnpath/sounds. */
        public String ownSound = "";
        /** Annihilation: Leiste oben, Ton so viele Minuten vorher (0 = aus), beobachtete Startzeiten. */
        public boolean anniBar = true;
        public int anniSound = 10;
        public List<Long> anniSeen = new ArrayList<>();
        /** Alte Items: Form und Farbe der Markierung, alte Verzauberungen, Würfe außerhalb der heutigen Spanne. */
        public int legacyShape;
        public int legacyColor;
        public boolean legacyMagic = true;
        public boolean legacyRolls = true;
        public boolean titleImage = true;
        public boolean viewerRecord = true;
        /** Erfolge: höchste bekannte Zahl und zuletzt gesehene Stufe; Rätsel. */
        public Map<String, Long> feats = new HashMap<>();
        public Map<String, Integer> featSeen = new HashMap<>();
        public int puzzles;
        public int runeBest;
        public String newsSeen = "";
        /** Karten neben der Charakter-Auswahl, dazu Zeilen aus dem Tooltip. */
        public boolean charCards = true;
        public int charLines = 2;
        /** Lichtsäule am nächsten angekündigten Angriff, Schätzwerte auf der Gildenkarte. */
        public boolean warBeam;
        public boolean warEstimate = true;
        /** Hinweis beim Einloggen mit einem Gejagt-Charakter (PvP außerhalb der Städte). */
        public boolean huntedHint = true;
        /** Raid-Buch, Einkaufsliste, Berufsziele (Charakter|Beruf → Level). */
        public List<Raids.Run> raids = new ArrayList<>();
        public List<Wants.Want> wants = new ArrayList<>();
        public Map<String, Integer> jobGoals = new HashMap<>();
        /** Chat-Werkzeuge: Ton bei Privatnachricht, Wörter ausblenden, Wiederholungen ausblenden. */
        public boolean chatPrivate = true;
        public String chatHide = "";
        public boolean chatRepeat = false;
        /** Haltbarkeits-Warnung an/aus und Schwelle in Prozent. */
        public boolean durability = true;
        public int durabilityAt = 10;
        /** Zuletzt in den Akten gesucht (Spieler / Gilde). */
        public String lookup = "";
        /** Chat-Ton: Klang beim eigenen Namen und bei diesen Stichworten (Komma-getrennt). */
        public boolean chatName = true;
        public String chatWords = "";
        /** Bomben-Uhr im HUD. */
        public boolean bombHud = true;
        /** Annihilation-Uhr im HUD und nächste Startzeit (ms, 0 = unbekannt). */
        public boolean anniHud = true;
        public long anniAt;
        /** Alte Items (nicht mehr erhältlich / entfernt) markieren; klassischer Tooltip ohne Symbole. */
        public boolean legacyMarks = true;
        public boolean classicTooltip = false;
        /** Vergleichsplätze (Item-Namen, höchstens 3). */
        public List<String> pins = new ArrayList<>();
        /** Würfe bewerten (siehe Weigh): 0 aus, 1 nur Mythic, 2 alles; Quelle, Einzelwerte, Bereich statt Prozent. */
        public int rate = 2;
        public int rateSource;
        public boolean rateParts = true;
        public boolean rateRange;
        /** Hintergrund hinter Items (siehe Backs): Form, Deckkraft in Prozent, Farbe des Reittiers. */
        public int rateBack;
        public int rateAlpha = 55;
        public boolean mountBack = true;
        /** Beim Identifizieren: Würfe nacheinander zeigen, nicht ganz ernster Rat. */
        public boolean reveal = true;
        public boolean rollTip;
        /** Getragene Ausrüstung neben dem Kompass-Menü. */
        public boolean wornStrip = true;
        /** Städteliste links auf der Karte aufgeklappt. */
        public boolean mapMenu = true;
        /** Die Kartentaste von Wynntils (Standard M) öffnet die WynnPath-Karte. */
        public boolean ownMap = true;
        /** Kleine Karte im WynnPath-Stil am Platz der Minimap von Wynntils. */
        public boolean miniMap = true;
        /** Kompass, Quest-Zeile, Ziele in der Welt und alle übrigen Anzeigen am Bildschirm im WynnPath-Stil. */
        public boolean ownHud = true;
        /** Fenster, Knöpfe, Balken und Item-Zeichen von Wynntils mit unseren Bildern (siehe Skin). */
        public boolean ownSkin = true;
        /** Symbole und Icons von Wynntils und anderen Mods überschreiben (siehe Skin, NameTagMixin, Waypoint). */
        public boolean ownIcons = true;
        /** Fertige Käufe und Verkäufe laut Chat (siehe Trades); während der Abwesenheit verkauft. */
        public List<Trades.Deal> deals = new ArrayList<>();
        public int soldAway;
        public long soldAwayAt;
        /** Ausgeblendete Ebenen der WynnPath-Karte (Standard: viele Händler und Stationen aus). */
        public List<String> mapHidden = new ArrayList<>(List.of("merchant", "craft", "cave", "quest"));
        public List<Data.Spot> spots = new ArrayList<>();
        /** Eigene Builds aus eingefügten Item-Listen (siehe BuildImport). */
        public List<Data.Build> imported = new ArrayList<>();
        /** Arbeitsflächen des Build-Editors und die gerade offene. */
        /** Berufs-XP nach dem Höchstlevel je Charakter und Beruf. */
        public Map<String, Double> jobOverflow = new HashMap<>();
        /** Neben dem Crafting-Tisch: Rezepte fürs Level, Vorschau, niedrigste zuerst. */
        public boolean stationHelp = true;
        public boolean stationLook = true;
        public boolean stationLow;
        /** Eigene Crafting-Rezepte. */
        public List<Craft.Plan> crafts = new ArrayList<>();
        public List<Sheet> sheets = new ArrayList<>();
        public int sheet;
        /** Selbst gespeicherte Ability-Bäume. */
        public List<SavedTree> trees = new ArrayList<>();

        /** Von Hand geänderte Dateien können null enthalten; das darf das HUD nicht bei jedem Bild umwerfen. */
        void fix() {
            if (hud == null) hud = new ArrayList<>();
            if (hudPos == null) hudPos = new HashMap<>();
            hudPos.values().removeIf(p -> p == null || p.length != 3);
            if (raidBestFrom == null) raidBestFrom = new HashMap<>();
            if (raids == null) raids = new ArrayList<>();
            raids.removeIf(r -> r == null || r.raid == null);
            if (wants == null) wants = new ArrayList<>();
            wants.removeIf(w -> w == null || w.name == null);
            if (effectHide == null) effectHide = "";
            if (jobOverflow == null) jobOverflow = new HashMap<>();
            jobOverflow.values().removeIf(v -> v == null);
            if (crafts == null) crafts = new ArrayList<>();
            crafts.removeIf(c -> c == null);
            crafts.forEach(Craft.Plan::fix);
            if (ownSound == null) ownSound = "";
            if (newsSeen == null) newsSeen = "";
            if (feats == null) feats = new HashMap<>();
            if (featSeen == null) featSeen = new HashMap<>();
            if (anniSeen == null) anniSeen = new ArrayList<>();
            anniSeen.removeIf(java.util.Objects::isNull);
            if (anniSeen.isEmpty() && anniAt > 0) anniSeen.add(anniAt);
            if (deals == null) deals = new ArrayList<>();
            deals.removeIf(d -> d == null || d.item == null);
            if (packs == null) packs = new ArrayList<>();
            packs.removeIf(p -> p == null || p.points == null || p.groups == null);
            if (sheets == null) sheets = new ArrayList<>();
            sheets.removeIf(s -> s == null);
            if (trees == null) trees = new ArrayList<>();
            trees.removeIf(t -> t == null || t.name == null || t.cls == null || t.nodes == null);
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path file;
    public static State state = new State();
    private static boolean dirty;

    private Store() {}

    public static void load(Path configDir) {
        file = configDir.resolve("wynnpath.json");
        // 0.8.0: aus WynnPfad wurde WynnPath; die alten Einstellungen einmal übernehmen
        Path old = configDir.resolve("wynnpfad.json");
        if (!Files.exists(file) && Files.exists(old)) {
            try {
                Files.copy(old, file);
            } catch (IOException ignored) {
                // dann eben frisch
            }
        }
        if (!Files.exists(file)) {
            state.version = 1;
            return;
        }
        try {
            State read = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), State.class);
            if (read != null) state = read;
            state.fix();
            // 0.7.0: Fruma ist das neue Standard-Design; wer nie etwas gewählt hat ("auto"), bekommt es einmal
            if (state.version < 1) {
                if ("auto".equals(state.theme)) state.theme = "fruma";
                state.version = 1;
                dirty = true;
            }
        } catch (IOException | RuntimeException e) {
            // Kaputte Datei nicht überschreiben, sondern beiseitelegen
            try {
                Files.move(file, file.resolveSibling("wynnpath.broken-" + System.currentTimeMillis() + ".json"));
            } catch (IOException ignored) {
                file = null;
            }
        }
    }

    public static Character character(String id) {
        return state.characters.computeIfAbsent(id, k -> new Character());
    }

    public static void changed() {
        dirty = true;
    }

    public static void save() {
        if (!dirty || file == null) return;
        try {
            Path tmp = file.resolveSibling("wynnpath.json.tmp");
            Files.writeString(tmp, GSON.toJson(state), StandardCharsets.UTF_8);
            Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            System.err.println("WynnPath: Speichern fehlgeschlagen: " + e);
        }
    }

    /** Preis eines Angebots merken, das der Spieler gerade selbst ansieht. */
    /** Preis-Check des Handelsmarkts: günstigstes Angebot, höchstes Kaufgesuch, Empfehlung. */
    public static void seeMarket(String item, long ask, long bid, long recommended) {
        long value = recommended > 0 ? recommended : ask > 0 ? ask : bid;
        if (value <= 0) return;
        Price p = state.prices.computeIfAbsent(item, k -> new Price());
        p.last = value;
        p.lowest = ask > 0 ? ask : value;
        p.seen++;
        p.time = System.currentTimeMillis();
        changed();
    }

    public static void seePrice(String item, long price) {
        if (price <= 0) return;
        long now = System.currentTimeMillis();
        Price p = state.prices.computeIfAbsent(item, k -> new Price());
        boolean stale = now - p.time > 7L * 24 * 3600 * 1000;
        if (p.last == price && now - p.time < 60_000) return;
        if (stale || p.seen == 0 || price < p.lowest) p.lowest = price;
        p.last = price;
        p.seen = stale ? 1 : p.seen + 1;
        p.time = now;
        changed();
    }
}
