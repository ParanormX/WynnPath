package de.wynnpfad;

import com.wynntils.utils.mc.McUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Der Hub: Builds, "Meine Ausrüstung", Farmen und Einstellungen auf einer Bühne. */
public final class HubScreen extends Screen {
    private static final String[] CLASSES = {"archer", "warrior", "mage", "assassin", "shaman"};
    /** Eigene Farbe je Klasse für Kachel und Klassen-Seite (Gestaltung, keine Spieldaten). */
    private static final int[] CLASS_COLORS = {0xFF7BD88F, 0xFFE0645A, 0xFF8FA8FF, 0xFFB68CFF, 0xFFE8B04A};
    private static final String[][] TAGS = {{"all", "All", "Alle"}, {"beginner", "Beginner", "Einsteiger"},
            {"strong", "Strong", "Stark"}, {"safe", "Safe", "Sicher"}, {"fun", "Fun", "Spaß"},
            {"farming", "Farming", "Farmen"}, {"element", "Element", "Element"}, {"sets", "Sets", "Sets"},
            {"mine", "Mine", "Eigene"}};
    private static final String[][] KINDS = {{"grind", "XP grind", "XP-Grind"}, {"hot", "Hotspots", "Hotspots"},
            {"ing", "Ingredients", "Zutaten"}, {"mat", "Materials", "Material"}, {"altar", "Boss altars", "Boss-Altäre"},
            {"mount", "Mount feeder", "Reittier-Futter"}, {"own", "My spots", "Eigene"}};
    // Stärke, Geschick, Intelligenz, Verteidigung, Agilität
    private static final int[] SKILL_COLORS = {0xFF55C45A, 0xFFF2D04A, 0xFF5AC8F5, 0xFFFF6A5A, 0xFFDADAE8};
    private static final String KEY_PAGE = "https://www.wynnventory.com/developer/api-key";

    /** 6 = Start (Übersicht); die übrigen Nummern bleiben wie bisher. */
    private static int page = 6;
    private static String cls = "archer";
    /** Rechte Seite zeigt die Klasse statt eines Builds (nach Klick auf ein Klassen-Icon). */
    private static boolean classView;
    /** Rollen-Filter, null = alle. */
    private static Data.Role role;
    private static int tag;
    private static int tab;
    private static int kind;
    private static boolean nearLevel = true;
    private static String selected;
    private static String query = "";
    private static String spotQuery = "";
    private static String storeQuery = "";
    /** Akten: Spieler (false) oder Gilde (true), und ob die Gilde über das Kürzel gesucht wird. */
    private static boolean lookupGuild;
    /** Akten im Bestenlisten-Modus; board = gewählte Liste, openChar = aufgeklappter Charakter (UUID). */
    private static boolean lookupBoards;
    private static int board;
    private static String openChar = "";
    /** Bestenlisten der offiziellen API (/leaderboards/types), Auswahl mit lesbaren Namen. */
    private static final String[][] BOARDS = {
            {"combatGlobalLevel", "Combat level", "Kampflevel"},
            {"totalGlobalLevel", "Total level", "Gesamtlevel"},
            {"professionsGlobalLevel", "Professions", "Berufe"},
            {"playerContent", "Content done", "Inhalte erledigt"},
            {"combatSoloLevel", "Best character", "Bester Charakter"},
            {"grootslangCompletion", "Raid: Grootslangs", "Raid: Grootslangs"},
            {"orphionCompletion", "Raid: Orphion", "Raid: Orphion"},
            {"colossusCompletion", "Raid: Colossus", "Raid: Koloss"},
            {"namelessCompletion", "Raid: Nameless Anomaly", "Raid: Namenlose Anomalie"},
            {"frumaCompletion", "Raid: Fruma", "Raid: Fruma"},
            {"guildSeason", "Guilds: season", "Gilden: Saison"},
            {"guildLevel", "Guilds: level", "Gilden: Level"},
            {"guildTerritories", "Guilds: territories", "Gilden: Gebiete"},
            {"guildWars", "Guilds: wars", "Gilden: Kriege"},
            {"guildTotalRaids", "Guilds: raids", "Gilden: Raids"},
            {"woodcuttingLevel", "Woodcutting", "Holzfällen"},
            {"miningLevel", "Mining", "Bergbau"},
            {"fishingLevel", "Fishing", "Fischen"},
            {"farmingLevel", "Farming", "Landwirtschaft"},
            {"alchemismLevel", "Alchemism", "Alchemie"},
            {"armouringLevel", "Armouring", "Rüstungsbau"},
            {"cookingLevel", "Cooking", "Kochen"},
            {"jewelingLevel", "Jeweling", "Juwelierkunst"},
            {"scribingLevel", "Scribing", "Schreibkunst"},
            {"tailoringLevel", "Tailoring", "Schneiderei"},
            {"weaponsmithingLevel", "Weaponsmithing", "Waffenschmiede"},
            {"woodworkingLevel", "Woodworking", "Holzbearbeitung"},
            {"professionsSoloLevel", "Best character: professions", "Bester Charakter: Berufe"},
            {"totalSoloLevel", "Best character: total", "Bester Charakter: gesamt"},
            {"globalPlayerContent", "Content, all characters", "Inhalte, alle Charaktere"},
            {"warsCompletion", "Wars", "Kriege"},
            {"grootslangSrPlayers", "Raid rating: Grootslangs", "Raid-Wertung: Grootslangs"},
            {"orphionSrPlayers", "Raid rating: Orphion", "Raid-Wertung: Orphion"},
            {"colossusSrPlayers", "Raid rating: Colossus", "Raid-Wertung: Koloss"},
            {"namelessSrPlayers", "Raid rating: Nameless", "Raid-Wertung: Namenlose"},
            {"frumaSrPlayers", "Raid rating: Fruma", "Raid-Wertung: Fruma"},
            {"grootslangSrGuilds", "Guild rating: Grootslangs", "Gilden-Wertung: Grootslangs"},
            {"orphionSrGuilds", "Guild rating: Orphion", "Gilden-Wertung: Orphion"},
            {"colossusSrGuilds", "Guild rating: Colossus", "Gilden-Wertung: Koloss"},
            {"namelessSrGuilds", "Guild rating: Nameless", "Gilden-Wertung: Namenlose"},
            {"frumaSrGuilds", "Guild rating: Fruma", "Gilden-Wertung: Fruma"},
            {"ironmanContent", "Mode: Ironman", "Modus: Ironman"},
            {"ultimateIronmanContent", "Mode: Ultimate Ironman", "Modus: Ultimate Ironman"},
            {"hardcoreContent", "Mode: Hardcore", "Modus: Hardcore"},
            {"huntedContent", "Mode: Hunted", "Modus: Hunted"},
            {"craftsmanContent", "Mode: Craftsman", "Modus: Craftsman"},
            {"hicContent", "Mode: HIC", "Modus: HIC"},
            {"hichContent", "Mode: HICH", "Modus: HICH"},
            {"huicContent", "Mode: HUIC", "Modus: HUIC"},
            {"huichContent", "Mode: HUICH", "Modus: HUICH"}};
    /** Gewählte Gilden-Saison, 0 = die neueste. */
    private static int season;
    /** Aufgeklappte Abschnitte der Akten und Sortierung der Gildenmitglieder. */
    private static final java.util.Set<String> SECTIONS = new java.util.HashSet<>();
    private static final String[][] MEMBER_SORT = {{"Rank", "Rang"}, {"Contribution", "Beitrag"}, {"Raids", "Raids"},
            {"World", "Welt"}, {"Season", "Saison"}};
    private static int memberSort;
    private static String lookupShown = "";

    private final Ui.Frame frame = new Ui.Frame();
    private final long opened = System.currentTimeMillis();
    private Data.Spot spot;
    private int band = -1;
    private boolean luxury;
    private List<Planner.Match> matchCache;
    private List<String> matchOwned = List.of();
    private List<String> matchUnlocked = List.of();
    private Judge.Spell matchSpell;
    private boolean matchLuxury;
    private long matchAt;
    private int listScroll;
    private int scroll;
    private int leftW;
    private final java.util.Map<String, Object[]> memo = new java.util.HashMap<>();

    public HubScreen() {
        super(Component.literal("WynnPath"));
    }

    /** Öffnet den Hub mit der Akte eines Spielers (Rechtsklick auf einen Namen im Chat). */
    static void openRecord(String player) {
        page = 5;
        lookupGuild = false;
        lookupBoards = false;
        HubScreen hub = new HubScreen();
        hub.lookUp(player, false);
        McUtils.setScreen(hub);
    }

    /** Akte einer Gilde nach Name oder Kürzel. */
    static void openGuild(String guild) {
        page = 5;
        lookupGuild = true;
        lookupBoards = false;
        HubScreen hub = new HubScreen();
        hub.lookUp(guild, true);
        McUtils.setScreen(hub);
    }

    /** Breite der Seitenleiste; die Seiten zeichnen rechts davon mit verkleinerter Breite. */
    private int side;

    private int sideFor(int fullWidth) {
        return fullWidth >= 470 ? 98 : 26;
    }

    @Override
    protected void init() {
        int full = width;
        side = sideFor(full);
        width = full - side;
        try {
            initPage();
        } finally {
            width = full;
        }
        for (var child : children()) {
            if (child instanceof EditBox box) box.setX(box.getX() + side);
        }
    }

    private void initPage() {
        keyBox = null;
        chatBox = null;
        if (Game.playing()) {
            if (band < 0) {
                cls = Game.cls();
                Data.Build followed = Game.followed();
                if (selected == null && followed != null) selected = followed.id;
                luxury = Game.luxury();
                band = Planner.bandIndex(Game.level());
            }
        }
        if (band < 0) band = 0;
        leftW = Math.min(196, Math.max(128, width / 3));
        if (page == 0) {
            box(10, 103, leftW - 14, query, Lang.t("Search builds...", "Build suchen..."), s -> {
                query = s;
                listScroll = 0;
            });
            Data.Build own = renaming == null ? null
                    : Store.state.imported.stream().filter(b -> b.id.equals(renaming)).findFirst().orElse(null);
            if (own != null) {
                box(leftW + 54, 44, Math.max(80, width - leftW - 14 - 170), own.name, Lang.t("Name of this build",
                        "Name dieses Builds"), v -> {
                    if (v.isBlank()) return;
                    own.name = v.strip();
                    own.nameDe = own.name;
                    Store.changed();
                });
            }
        } else if (page == 2 && !KINDS[kind][0].equals("mount")) {
            box(10, 67, leftW - 14, spotQuery, Lang.t("Search item, mob, place...", "Item, Mob, Ort suchen..."), s -> {
                spotQuery = s;
                listScroll = 0;
            });
        } else if (page == 4) {
            box(10, 67, leftW - 14, storeQuery, Lang.t("Search your storage...", "Lager durchsuchen..."), s -> {
                storeQuery = s;
                listScroll = 0;
            });
        } else if (page == 5 && !lookupBoards) {
            EditBox name = new EditBox(font, 10, 67, leftW - 14, 14, Component.literal("name"));
            name.setMaxLength(40);
            name.setHint(Component.literal(lookupGuild ? Lang.t("Guild name or tag...", "Gildenname oder Kürzel...")
                    : Lang.t("Player name...", "Spielername...")));
            name.setValue(Store.state.lookup);
            name.setResponder(v -> Store.state.lookup = v);
            addRenderableWidget(name);
        }
        if (page == 8 && ToolsPage.tab == ToolsPage.WANTS) {
            box(16, 68, Math.min(260, width - 80), ToolsPage.wantText, Lang.t("e.g. 12 Aeolipile, then Enter",
                    "z. B. 12 Aeolipile, dann Enter"), s -> ToolsPage.wantText = s);
        } else if (page == 8 && ToolsPage.tab == ToolsPage.CHAT) {
            int half = (width - 38) / 2;
            box(16, 68, half, ToolsPage.chatQuery, Lang.t("Search the history", "Verlauf durchsuchen"),
                    s -> ToolsPage.chatQuery = s);
            EditBox hide = new EditBox(font, 22 + half, 68, half, 14, Component.literal("hide"));
            hide.setMaxLength(200);
            hide.setHint(Component.literal(Lang.t("Hide lines with these words", "Zeilen mit diesen Wörtern ausblenden")));
            hide.setValue(Store.state.chatHide);
            hide.setResponder(v -> {
                Store.state.chatHide = v;
                Store.changed();
            });
            addRenderableWidget(hide);
        }
        if (page == 8 && ToolsPage.tab == ToolsPage.RAIDS) {
            box(16, 68, ToolsPage.raidBox(width), ToolsPage.raidQuery, Lang.t("Search raid or party member",
                    "Raid oder Mitspieler suchen"), v -> ToolsPage.raidQuery = v);
        } else if (page == 8 && ToolsPage.tab == ToolsPage.HUD) {
            EditBox hide = new EditBox(font, 16, 68, Math.min(320, width - 40), 14, Component.literal("effects"));
            hide.setMaxLength(200);
            hide.setHint(Component.literal(Lang.t("Leave out effects with these words", "Effekte mit diesen Wörtern weglassen")));
            hide.setValue(Store.state.effectHide);
            hide.setResponder(v -> {
                Store.state.effectHide = v;
                Store.changed();
            });
            addRenderableWidget(hide);
        }
        if (page == 3 && setList) {
            box(24, 64, Math.max(90, Math.min(200, width - 48 - 190)), Options.query,
                    Lang.t("Search settings...", "Einstellung suchen..."), v -> {
                Options.query = v;
                setScroll = 0;
            });
        }
        if (page == 3 && !setList) {
            EditBox words = new EditBox(font, 24, keyY() + 120, Math.min(260, width - 44), 14,
                    Component.literal("words"));
            words.setMaxLength(200);
            words.setHint(Component.literal(Lang.t("Keywords, comma separated", "Stichworte, mit Komma getrennt")));
            words.setValue(Store.state.chatWords);
            words.setResponder(v -> {
                Store.state.chatWords = v;
                Store.changed();
            });
            addRenderableWidget(words);
            chatBox = words;
        }
        if (page == 3 && !setList && !Prices.hasKey()) {
            EditBox key = new EditBox(font, keyX(), keyY(), Math.min(260, width - keyX() - 20), 14,
                    Component.literal("key"));
            key.setMaxLength(200);
            key.setHint(Component.literal(Lang.t("Paste your key here", "Schlüssel hier einfügen")));
            key.setResponder(s -> {
                Store.state.apiKey = s.trim();
                Store.changed();
                Prices.reset();
            });
            addRenderableWidget(key);
            keyBox = key;
        }
    }

    /**
     * Ergebnis höchstens ttl Millisekunden alt: Inventar lesen, Pfade und Skillpunkte rechnen lief vorher bei
     * jedem Bild. Der Schlüssel enthält alles, wovon das Ergebnis abhängt.
     */
    @SuppressWarnings("unchecked")
    private <T> T memo(String key, long ttl, java.util.function.Supplier<T> make) {
        long now = System.currentTimeMillis();
        Object[] hit = memo.get(key);
        if (hit != null && now - (long) hit[0] < ttl) return (T) hit[1];
        if (memo.size() > 300) memo.clear();
        T value = make.get();
        memo.put(key, new Object[]{now, value});
        return value;
    }

    private void box(int x, int y, int w, String value, String hint, java.util.function.Consumer<String> change) {
        EditBox box = new EditBox(font, x, y, w, 14, Component.literal(hint));
        box.setHint(Component.literal(hint));
        box.setValue(value);
        box.setResponder(change);
        addRenderableWidget(box);
    }

    private int keyX() {
        return 24;
    }

    private int keyY() {
        return 220 - setScroll;
    }

    /** Einstellungen scrollen, wenn das Fenster niedrig ist (große GUI-Skalierung). */
    private int setScroll;
    /** Optionen: durchsuchbare Liste oder die Seite mit Preis-Schlüssel, Design und Chat-Wörtern. */
    private static boolean setList = true;
    private long offAskedAt;

    /** Die zwei Reiter der Optionen und bei der Liste die Knöpfe daneben. */
    private void drawSettingsTabs(GuiGraphicsExtractor g) {
        int bx = 24;
        bx += Ui.button(g, font, frame, Lang.t("All options", "Alle Optionen"), bx, 45, setList, () -> settingsPage(true)) + 4;
        Ui.button(g, font, frame, Lang.t("Prices, design, chat words", "Preise, Design, Chat-Wörter"), bx, 45, !setList,
                () -> settingsPage(false));
        if (!setList) return;
        boolean ask = System.currentTimeMillis() - offAskedAt < 4000;
        String off = ask ? Lang.t("Really all off?", "Wirklich alles aus?") : Lang.t("All off", "Alles aus");
        String reset = Lang.t("Reset", "Zurücksetzen");
        int x = 24 + Math.max(90, Math.min(200, width - 48 - 190)) + 6;
        x += Ui.button(g, font, frame, reset, x, 63, false, () -> Options.all(false)) + 4;
        Ui.button(g, font, frame, off, x, 63, ask, () -> {
            if (ask) Options.all(true);
            offAskedAt = ask ? 0 : System.currentTimeMillis();
        });
        if (frame.hover(24, 63, width - 48, 15) && !Options.query.isBlank()) {
            frame.tooltip(font, List.of("§f" + Lang.t("Both buttons only change what the search shows.",
                    "Beide Knöpfe ändern nur, was die Suche gerade zeigt.")));
        }
    }

    private void settingsPage(boolean list) {
        setList = list;
        setScroll = 0;
        rebuildWidgets();
    }
    private EditBox keyBox;
    private EditBox chatBox;

    private void go(int newPage) {
        if (newPage == 7) {
            McUtils.setScreen(new MapScreen(this));
            return;
        }
        page = newPage;
        listScroll = 0;
        scroll = 0;
        rebuildWidgets();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        frame.start(g.mouseX(), g.mouseY());
        // Kino: Bild dunkelt ab, die Karten schieben sich herein
        double t = Math.min(1, (System.currentTimeMillis() - opened) / 320.0);
        double ease = 1 - Math.pow(1 - t, 3);
        int alpha = (int) (0xE8 * ease);
        backdrop(g, alpha);
        int rise = (int) Math.round((1 - ease) * 18);

        g.pose().pushMatrix();
        g.pose().translate(0, rise);
        drawHeader(g);
        drawSide(g);
        int full = width;
        side = sideFor(full);
        g.pose().pushMatrix();
        g.pose().translate(side, 0);
        frame.offset(side);
        width = full - side;
        try {
            switch (page) {
                case 0 -> drawBuilds(g);
                case 1 -> drawMatch(g);
                case 2 -> drawFarming(g);
                case 4 -> drawStorage(g);
                case 5 -> drawLookup(g);
                case 6 -> drawStart(g);
                case 8 -> {
                    scroll = Math.max(0, scroll);
                    int most = ToolsPage.draw(g, font, frame, this, width, height, scroll, this::toolsAgain);
                    scroll = Math.min(scroll, most);
                }
                default -> drawSettings(g);
            }
        } finally {
            width = full;
            frame.offset(0);
            frame.noClip();
            g.pose().popMatrix();
        }
        g.pose().popMatrix();
        super.extractRenderState(g);
        frame.drawTooltip(g, font);
    }

    /** Dunkler Lack mit Vignette und langsam treibendem Goldstaub (wenige Rechtecke, kostet fast nichts). */
    private void backdrop(GuiGraphicsExtractor g, int alpha) {
        g.fillGradient(0, 0, width, height, alpha << 24 | 0x0D0C11, alpha << 24 | 0x18151D);
        int edge = alpha * 2 / 3;
        g.fillGradient(0, height - 60, width, height, 0, edge << 24);
        g.fillGradient(0, 0, width, 50, edge << 24, 0);
        long time = System.currentTimeMillis();
        for (int i = 0; i < 22; i++) {
            float t = ((time / 60 + i * 173L) % 1000) / 1000f;
            int px = (int) ((i * 97L + (long) (Math.sin(t * 6.28 + i) * 12)) % Math.max(1, width));
            int py = height - Math.round(t * (height + 20));
            int a = Math.round((float) Math.sin(t * Math.PI) * (i % 3 == 0 ? 120 : 60) * alpha / 0xE8);
            g.fill(px, py, px + 1 + i % 2, py + 1 + i % 2, Ui.alpha(i % 4 == 0 ? 0xFFFFF0C0 : Ui.GOLD, a));
        }
    }

    /** Kopfleiste: Zeichen, Charakter mit XP-Balken, Sprachen. */
    private void drawHeader(GuiGraphicsExtractor g) {
        Ui.panel(g, 0, 0, width, 30);
        Ui.slot(g, 5, 5, 20, 0);
        g.item(Ui.icon("compass"), 7, 7);
        int x = 30;
        if (width >= 470) {
            Ui.big(g, font, "WynnPath", x, 6, 1.5f, Ui.GOLD);
            g.text(font, Lang.t("pathfinder for Wynncraft", "Wegweiser für Wynncraft"), x + 1, 19,
                    Ui.alpha(Ui.MUTED, 0xFF), false);
            x += (int) (font.width("WynnPath") * 1.5f) + 18;
        }
        // Sprachen rechts
        int right = width - 6;
        if (width - x >= 5 * (font.width("DE") + 16) + 150) {
            for (int i = Lang.CODES.length - 1; i >= 0; i--) {
                String code = Lang.CODES[i];
                String label = code.toUpperCase(Locale.ROOT);
                right -= font.width(label) + 14;
                Ui.button(g, font, frame, label, right, 8, Store.state.lang.equals(code), () -> setLang(code));
                right -= 3;
            }
        } else {
            String label = Store.state.lang.toUpperCase(Locale.ROOT) + " ↻";
            right -= font.width(label) + 14;
            Ui.button(g, font, frame, label, right, 8, false, () -> {
                int at = java.util.Arrays.asList(Lang.CODES).indexOf(Store.state.lang);
                setLang(Lang.CODES[(at + 1) % Lang.CODES.length]);
            });
            right -= 3;
        }
        // Charakter mit XP-Balken in Segmenten, wie die Erfahrungsleiste
        int barW = Math.min(220, right - x - 10);
        if (barW < 60) return;
        if (!Game.playing()) {
            Ui.text(g, font, Lang.t("Not on a character", "Kein Charakter gewählt"), x, 11, Ui.MUTED);
            return;
        }
        String cls = Game.cls();
        String who = (cls == null || cls.isEmpty() ? "?" : cls.substring(0, 1).toUpperCase(Locale.ROOT)
                + cls.substring(1).toLowerCase(Locale.ROOT)) + " · Level " + Game.level();
        Ui.text(g, font, Ui.cut(font, who, barW - 30), x, 6, Ui.CYAN);
        int percent = xpPercent();
        String pc = percent + "%";
        Ui.text(g, font, pc, x + barW - font.width(pc), 6, Ui.MUTED);
        int segs = 10;
        int seg = (barW - (segs - 1) * 2) / segs;
        int filled = percent * segs * 100 / 100;
        for (int i = 0; i < segs; i++) {
            int sx = x + i * (seg + 2);
            g.fill(sx - 1, 17, sx + seg + 1, 24, 0xFF000000);
            int part = Math.max(0, Math.min(100, filled - i * 100)); // Prozent dieses Segments
            g.fill(sx, 18, sx + seg, 23, 0xFF22301A);
            if (part > 0) {
                g.fill(sx, 18, sx + seg * part / 100, 23, Ui.BAR);
                g.fill(sx, 18, sx + seg * part / 100, 19, 0xFFC8FF90);
            }
        }
        drawBombs(g, x + barW + 12, right - 6);
    }

    /** Bomben-Uhr im Kopf: laufende Bomben deiner Welt mit Restzeit (nur aus deinem eigenen Chat). */
    private void drawBombs(GuiGraphicsExtractor g, int from, int to) {
        long now = System.currentTimeMillis();
        List<Bombs.Bomb> list = Bombs.active(now);
        if (to - from < 70) return;
        Ui.slot(g, from, 5, 20, list.isEmpty() ? 0 : Ui.BAR);
        g.item(Ui.icon("tnt"), from + 2, 7);
        int tx = from + 24;
        if (list.isEmpty()) {
            Ui.text(g, font, Ui.cut(font, Lang.t("No bomb on your world", "Keine Bombe auf deiner Welt"), to - tx),
                    tx, 11, Ui.MUTED);
        } else {
            Bombs.Bomb top = list.get(0);
            Ui.text(g, font, Ui.cut(font, top.type() + " · " + top.minutesLeft(now) + " min", to - tx), tx, 6,
                    Ui.GREEN);
            String more = top.world() + (list.size() > 1 ? Lang.t(" · +{} more", " · +{} weitere")
                    .replace("{}", String.valueOf(list.size() - 1)) : "");
            Ui.text(g, font, Ui.cut(font, more, to - tx), tx, 17, Ui.MUTED);
        }
        List<String> tip = new java.util.ArrayList<>();
        tip.add(Lang.t("Bomb clock", "Bomben-Uhr"));
        for (Bombs.Bomb b : list) tip.add("§a" + b.type() + "§7 · " + b.world() + " · " + b.minutesLeft(now)
                + " min · " + b.thrower());
        tip.add("§7" + Lang.t("Only bombs announced in your own chat.", "Nur Bomben, die dein eigener Chat meldet."));
        if (frame.hover(from, 5, to - from, 20)) frame.tooltip(font, tip);
    }

    private static int xpPercent() {
        try {
            return Math.max(0, Math.min(100, com.wynntils.core.components.Models.CombatXp.getXp().getPercentageInt()));
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** Seitenleiste: jeder Bereich ein Item-Platz mit echtem Minecraft-Item, gewählt grün. */
    private static final int[] SIDE_ORDER = {6, 0, 1, 2, 7, 4, 8, 5, 3};
    private static final String[] SIDE_ICONS = {"diamond_sword", "iron_chestplate", "iron_pickaxe", "comparator",
            "chest", "writable_book", "compass", "filled_map", "crafting_table"};

    private void drawSide(GuiGraphicsExtractor g) {
        int w = sideFor(width);
        Ui.panel(g, 0, 32, w - 2, height - 38);
        String[] names = {"Builds", Lang.t("My Gear", "Ausrüstung"), Lang.t("Farming", "Farmen"),
                Lang.t("Settings", "Optionen"), Lang.t("Storage", "Lager"), Lang.t("Records", "Akten"),
                Lang.t("Start", "Start"), Lang.t("Map", "Karte"), Lang.t("Tools", "Werkzeuge")};
        int y = 38;
        int step = Math.max(22, Math.min(28, (height - 48) / SIDE_ORDER.length));
        for (int i = 0; i < SIDE_ORDER.length; i++) {
            int n = SIDE_ORDER[i];
            // Optionen unten absetzen
            if (n == 3) y = Math.max(y, height - 10 - step);
            boolean on = page == n;
            boolean hover = frame.hover(3, y - 1, w - 8, step - 2);
            if (on || hover) g.fill(3, y - 1, w - 5, y + 21, on ? Ui.ON_FACE : 0xFF2A2531);
            if (on) g.fill(3, y - 1, 5, y + 21, Ui.ON_EDGE);
            Ui.slot(g, 6, y, 20, on ? Ui.ON_EDGE : 0);
            g.item(Ui.icon(SIDE_ICONS[n]), 8, y + 2);
            if (w > 40) Ui.text(g, font, Ui.cut(font, names[n], w - 38), 31, y + 6, on ? Ui.ON_TEXT : Ui.TEXT);
            else if (hover) frame.tooltip(font, List.of(names[n]));
            frame.click(3, y - 1, w - 8, 22, () -> go(n));
            y += step;
        }
    }

    /** Werkzeuge: anderer Reiter oder geleertes Feld, die Eingabefelder neu anlegen. */
    private void toolsAgain() {
        scroll = 0;
        rebuildWidgets();
    }

    /** Enter im Feld der Einkaufsliste nimmt den Eintrag auf. */
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (page == 8 && ToolsPage.tab == ToolsPage.WANTS && !ToolsPage.wantText.isBlank()
                && (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN
                || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER)) {
            ToolsPage.addWant(this::toolsAgain);
            return true;
        }
        return super.keyPressed(event);
    }

    private void setLang(String code) {
        Store.state.lang = code;
        Store.changed();
        memo.clear();
        rebuildWidgets();
    }

    // ------------------------------------------------------------- Builds

    private List<Data.Build> visible() {
        String q = query.toLowerCase(Locale.ROOT);
        return memo("list|" + cls + "|" + tag + "|" + role + "|" + q + "|" + Store.state.lang, 60_000, () -> {
            List<Data.Build> out = new ArrayList<>();
            for (Data.Build b : Data.builds) {
                if (!b.cls.equals(cls)) continue;
                if (tag > 0 && !b.tag.equals(TAGS[tag][0])) continue;
                if (role != null && b.role != role) continue;
                if (!q.isEmpty() && !(b.name() + " " + b.desc() + " " + b.how() + " " + b.arch + " "
                        + b.role.label()).toLowerCase(Locale.ROOT).contains(q)) continue;
                out.add(b);
            }
            return out;
        });
    }

    private Data.Build current(List<Data.Build> list) {
        Data.Build b = Data.build(selected);
        if (b != null && b.cls.equals(cls) && list.contains(b)) return b;
        return list.isEmpty() ? null : list.get(0);
    }

    private static int classColor(String id) {
        for (int i = 0; i < CLASSES.length; i++) {
            if (CLASSES[i].equals(id)) return CLASS_COLORS[i];
        }
        return Ui.GOLD;
    }

    /** Klassen-Kacheln mit eigenem Icon; Klick zeigt die Klassen-Seite. */
    private void drawClasses(GuiGraphicsExtractor g, int y) {
        int size = Math.min(22, (leftW - 20) / 5 - 2);
        int x = 10;
        for (int i = 0; i < CLASSES.length; i++) {
            String id = CLASSES[i];
            int color = CLASS_COLORS[i];
            boolean active = id.equals(cls);
            boolean hover = frame.hover(x, y, size, size);
            g.fillGradient(x, y, x + size, y + size, active ? Ui.alpha(color, 0x70) : hover ? Ui.alpha(color, 0x38)
                    : 0x30000000, active ? Ui.alpha(color, 0x18) : 0x50000000);
            g.outline(x, y, size, size, active ? color : hover ? Ui.alpha(color, 0xC0) : Ui.alpha(color, 0x50));
            if (active) g.fill(x + 2, y + size - 2, x + size - 2, y + size - 1, color);
            int off = (size - 16) / 2;
            Ui.sprite(g, Ui.texture("class_" + id), x + off, y + off, 16, 1f);
            Data.ClassInfo info = Data.classes.get(id);
            if (hover && info != null) {
                frame.tooltip(font, List.of("§e" + info.name(), "§7" + Lang.t("Weapon: ", "Waffe: ")
                                + Lang.t(capital(info.weapon), info.weaponDe) + " · "
                                + Lang.t("difficulty ", "Schwierigkeit ") + info.difficulty + "/" + info.max,
                        "§8" + Lang.t("Click: class overview", "Klick: Klassen-Übersicht")));
            }
            frame.click(x, y, size, size, () -> {
                if (!cls.equals(id)) {
                    selected = null;
                    listScroll = 0;
                }
                cls = id;
                classView = true;
                scroll = 0;
            });
            x += size + 2;
        }
    }

    /** Wie viele Builds der gewählten Klasse jede Rolle hat. */
    private int[] roleCounts() {
        return memo("roles|" + cls, 60_000, () -> {
            int[] n = new int[Data.Role.values().length];
            for (Data.Build b : Data.builds) if (b.cls.equals(cls)) n[b.role.ordinal()]++;
            return n;
        });
    }

    private static String capital(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Rollen-Leiste: Alle, dann jede Rolle mit eigenem Icon. Rollen ohne Build der Klasse sind blass. */
    private void drawRoles(GuiGraphicsExtractor g, int y) {
        Data.Role[] roles = Data.Role.values();
        int cell = Math.min(13, (leftW - 14) / (roles.length + 1));
        int x = 10;
        for (int i = -1; i < roles.length; i++) {
            Data.Role r = i < 0 ? null : roles[i];
            boolean active = role == r;
            boolean hover = frame.hover(x, y, cell, 13);
            int count = r == null ? 1 : roleCounts()[r.ordinal()];
            g.fill(x, y, x + cell - 1, y + 13, active ? Ui.ACTIVE : hover ? Ui.ROW_HOVER : Ui.ROW);
            if (active) g.outline(x, y, cell - 1, 13, Ui.GOLD);
            if (r == null) {
                Ui.text(g, font, "∗", x + (cell - 1 - font.width("∗")) / 2, y + 3, active ? Ui.GOLD : Ui.TEXT);
            } else {
                Ui.sprite(g, Ui.texture("role_" + r.id), x + (cell - 10) / 2, y + 2, 9, 1f);
                if (count == 0) g.fill(x, y, x + cell - 1, y + 13, 0xA0100810);
            }
            if (hover) {
                frame.tooltip(font, r == null ? List.of("§e" + Lang.t("All roles", "Alle Rollen"))
                        : List.of("§e" + r.label() + " §7(" + count + ")", "§f" + r.hint(), count == 0
                        ? "§8" + Lang.t("No build of this role for this class.", "Kein Build dieser Rolle für die Klasse.")
                        : "§8" + Lang.t("Click to filter", "Klick zum Filtern")));
            }
            frame.click(x, y, cell - 1, 13, () -> {
                role = role == r ? null : r;
                listScroll = 0;
                classView = false;
            });
            x += cell;
        }
    }

    private void drawBuilds(GuiGraphicsExtractor g) {
        Ui.panel(g, 6, 38, leftW - 6, height - 50);
        drawClasses(g, 44);
        Ui.button(g, font, frame, "◀", 10, 69, false, () -> setTag(tag - 1));
        Ui.button(g, font, frame, "▶", leftW - 21, 69, false, () -> setTag(tag + 1));
        String tagName = Lang.t(TAGS[tag][1], TAGS[tag][2]);
        Ui.text(g, font, tagName, 6 + (leftW - 6 - font.width(tagName)) / 2, 73, Ui.GOLD);
        drawRoles(g, 87);

        List<Data.Build> list = visible();
        Data.Build current = current(list);
        if (renaming != null && (classView || current == null || !current.id.equals(renaming))) {
            renaming = null;
            rebuildWidgets();
        }
        Data.Build followed = Game.followed();
        int y0 = 122;
        int rows = Math.max(1, (height - 16 - y0) / 20);
        listScroll = Math.max(0, Math.min(listScroll, list.size() - rows));
        if (list.isEmpty()) {
            Ui.paragraph(g, font, Lang.t("No build matches. Change the filter or the search.",
                    "Kein Build passt. Filter oder Suche ändern."), 12, y0 + 2, leftW - 18, Ui.MUTED);
        }
        for (int i = listScroll; i < list.size() && i < listScroll + rows; i++) {
            Data.Build b = list.get(i);
            int y = y0 + (i - listScroll) * 20;
            boolean active = !classView && current != null && b.id.equals(current.id);
            Ui.row(g, 10, y, leftW - 14, 19, tagColor(b.tag), active, frame.hover(10, y, leftW - 14, 19));
            g.item(Ui.icon(b.icon), 14, y + 1);
            String name = (followed != null && b.id.equals(followed.id) ? "★ " : "") + b.name();
            Ui.text(g, font, Ui.cut(font, name, leftW - 58), 34, y + 6, Ui.TEXT);
            Ui.sprite(g, Ui.texture("role_" + b.role.id), leftW - 17, y + 5, 9, 1f);
            frame.click(10, y, leftW - 14, 19, () -> {
                selected = b.id;
                classView = false;
                scroll = 0;
            });
        }
        if (list.size() > rows) {
            // Rollbalken, damit man sieht, dass mehr da ist
            int track = rows * 20 - 2;
            int knob = Math.max(10, track * rows / list.size());
            int pos = (track - knob) * listScroll / Math.max(1, list.size() - rows);
            g.fill(leftW - 3, y0, leftW - 2, y0 + track, 0x30FFFFFF);
            g.fill(leftW - 4, y0 + pos, leftW - 1, y0 + pos + knob, Ui.alpha(Ui.GOLD, 0xC0));
        }
        if (classView || current == null) drawClassPage(g, leftW + 8, 38, width - leftW - 14);
        else drawBuild(g, current, leftW + 8, 38, width - leftW - 14);
    }

    // ------------------------------------------------------------- Klassen-Seite

    private void drawClassPage(GuiGraphicsExtractor g, int x, int y, int w) {
        int h = height - 12 - y;
        Ui.panel(g, x, y, w, h);
        Data.ClassInfo info = Data.classes.get(cls);
        if (info == null) return;
        int color = classColor(cls);
        int cx = x + 10;
        int cw = w - 20;
        int top = y + 6;
        int bottom = y + h - 4;
        g.enableScissor(x + 2, top, x + w - 2, bottom);
        int cy = top + 4 - scroll;

        g.fillGradient(cx - 2, cy - 2, cx + 38, cy + 38, Ui.alpha(color, 0x50), Ui.alpha(color, 0x10));
        g.outline(cx - 2, cy - 2, 40, 40, Ui.alpha(color, 0xC0));
        Ui.sprite(g, Ui.texture("class_" + cls), cx + 2, cy + 2, 16, 2f);
        Ui.big(g, font, Ui.cut(font, info.name(), (int) ((cw - 48) / 1.4f)), cx + 46, cy + 1, 1.4f, color);
        int px = cx + 46;
        String weapon = Lang.t("Weapon: ", "Waffe: ") + Lang.t(capital(info.weapon), info.weaponDe);
        Ui.text(g, font, weapon, px, cy + 17, Ui.TEXT);
        px += font.width(weapon) + 10;
        Ui.text(g, font, Lang.t("Difficulty", "Schwierigkeit"), px, cy + 17, Ui.MUTED);
        px += font.width(Lang.t("Difficulty", "Schwierigkeit")) + 4;
        Ui.pips(g, px, cy + 18, info.difficulty, info.max, Ui.GOLD);
        long count = memo("count|" + cls, 60_000, () -> Data.builds.stream().filter(b -> b.cls.equals(cls)).count());
        Ui.text(g, font, count + Lang.t(" builds in WynnPath", " Builds in WynnPath"), cx + 46, cy + 28, Ui.MUTED);
        drawImportButton(g, x + w - 10, y + 8);
        cy += 44;
        cy = Ui.paragraph(g, font, "„" + info.lore() + "“", cx, cy, cw, 0xFFD9D2E6) + 4;
        Ui.divider(g, cx, cy, cw);
        cy += 10;

        Ui.text(g, font, Lang.t("Archetypes", "Archetypen"), cx, cy, Ui.GOLD);
        Ui.text(g, font, Lang.t("1 to 3, official ratings", "1 bis 3, offizielle Wertung"),
                cx + cw - font.width(Lang.t("1 to 3, official ratings", "1 bis 3, offizielle Wertung")), cy, Ui.MUTED);
        cy += 13;
        String[] stats = {Lang.t("Damage", "Schaden"), Lang.t("Defence", "Verteidigung"),
                Lang.t("Range", "Reichweite"), Lang.t("Speed", "Tempo"), Lang.t("Difficulty", "Schwierigkeit")};
        int labelW = 0;
        for (String st : stats) labelW = Math.max(labelW, font.width(st));
        boolean wide = cw >= 300;
        for (Data.Archetype a : info.archetypes) {
            int[] values = {a.damage, a.defence, a.range, a.speed, a.difficulty};
            List<net.minecraft.util.FormattedCharSequence> text = Ui.split(font, Lang.t(a.desc, a.descDe),
                    wide ? cw - labelW - 40 - 12 : cw - 10);
            int statsH = 5 * 9;
            int cardH = 16 + Math.max(wide ? statsH : 0, text.size() * 10) + (wide ? 0 : statsH + 4) + 18;
            boolean hover = frame.hover(cx, cy, cw, cardH) && frame.mouseY >= top && frame.mouseY < bottom;
            Ui.row(g, cx, cy, cw, cardH, color, false, hover);
            Ui.text(g, font, a.name, cx + 7, cy + 5, color);
            String shortText = "– " + Lang.t(a.shortText, a.shortDe);
            Ui.text(g, font, Ui.cut(font, shortText, cw - font.width(a.name) - 20), cx + 12 + font.width(a.name),
                    cy + 5, Ui.MUTED);
            int ty = cy + 17;
            int sx = wide ? cx + cw - labelW - 40 : cx + 7;
            int sy = wide ? ty : ty + text.size() * 10 + 2;
            for (var line : text) {
                g.text(font, line, cx + 7, ty, Ui.TEXT, true);
                ty += 10;
            }
            for (int i = 0; i < 5; i++) {
                Ui.text(g, font, stats[i], sx, sy + i * 9, i == 4 ? Ui.MUTED : 0xFFBFB8CC);
                Ui.pips(g, sx + labelW + 6, sy + i * 9 + 1, values[i], 3, i == 4 ? Ui.GOLD : color);
            }
            long n = memo("arch|" + cls + "|" + a.name, 60_000,
                    () -> Data.builds.stream().filter(b -> b.cls.equals(cls) && b.arch.equals(a.name)).count());
            int by = cy + cardH - 17;
            if (by >= top && by + 15 <= bottom) {
                Ui.button(g, font, frame, Lang.t("Show " + n + " builds ▶", n + " Builds zeigen ▶"), cx + 6, by, false,
                        () -> {
                            query = a.name;
                            role = null;
                            tag = 0;
                            classView = false;
                            selected = null;
                            go(0);
                        });
            }
            cy += cardH + 4;
        }

        cy += 4;
        Ui.text(g, font, Lang.t("Roles for this class", "Rollen dieser Klasse"), cx, cy, Ui.GOLD);
        cy += 13;
        int[] counts = roleCounts();
        int rx = cx;
        for (Data.Role r : Data.Role.values()) {
            int n = counts[r.ordinal()];
            String label = r.label() + " " + n;
            int bw = font.width(label) + 18;
            if (rx + bw > cx + cw) {
                rx = cx;
                cy += 16;
            }
            boolean hover = frame.hover(rx, cy, bw, 14) && frame.mouseY >= top && frame.mouseY < bottom;
            g.fill(rx, cy, rx + bw, cy + 14, n == 0 ? 0x20FFFFFF : hover ? Ui.ROW_HOVER : Ui.ROW);
            g.outline(rx, cy, bw, 14, n == 0 ? 0x30FFFFFF : Ui.alpha(Ui.GOLD, hover ? 0xC0 : 0x50));
            Ui.sprite(g, Ui.texture("role_" + r.id), rx + 3, cy + 2, 9, 1f);
            Ui.text(g, font, label, rx + 14, cy + 3, n == 0 ? Ui.MUTED : Ui.TEXT);
            if (hover) {
                frame.tooltip(font, List.of("§e" + r.label(), "§f" + r.hint(), n == 0
                        ? "§8" + Lang.t("None for this class: none of its archetypes is built for it.",
                        "Keiner für diese Klasse: kein Archetyp ist darauf ausgelegt.")
                        : "§8" + Lang.t("Click to show them", "Klick zeigt sie")));
            }
            if (n > 0) {
                frame.click(rx, cy, bw, 14, () -> {
                    role = r;
                    tag = 0;
                    query = "";
                    classView = false;
                    selected = null;
                    go(0);
                });
            }
            rx += bw + 3;
        }
        cy += 22;
        cy = Ui.paragraph(g, font, Lang.t("Source: official Wynncraft API (classes and ability trees), 21 Dec 2026. "
                + "Roles come from what each WynnPath build optimises for.", "Quelle: offizielle Wynncraft-API "
                + "(Klassen und Ability-Bäume), 21.12.2026. Die Rollen ergeben sich aus dem, worauf ein WynnPath-Build "
                + "optimiert."), cx, cy, cw, Ui.MUTED);
        g.disableScissor();
        int content = cy + scroll - top;
        scroll = Math.max(0, Math.min(scroll, content - (bottom - top) + 8));
    }

    /** Knopf „Build einfügen“, rechtsbündig an (right, y): liest die kopierte Item-Liste (BuildImport). */
    /** Eigener Build, dessen Name gerade geändert wird. */
    private String renaming;

    /** Knopf zum freien Build-Editor; gibt seine linke Kante zurück. */
    private int drawEditorButton(GuiGraphicsExtractor g, int right, int y) {
        String text = Lang.t("Editor", "Editor");
        int bx = right - font.width(text) - 14;
        Ui.button(g, font, frame, text, bx, y, false, () -> McUtils.setScreen(new EditorScreen(this)));
        if (frame.hover(bx, y, font.width(text) + 14, 15)) {
            frame.tooltip(font, List.of("§e" + Lang.t("Build editor", "Build-Editor"), "§f" + Lang.t(
                    "Choose every item, powder, ability, tome and boost yourself and see the damage at once. "
                            + "Also a look-up for all items and ingredients.", "Jedes Item, Pulver, jede Fähigkeit, Tomes "
                            + "und Boosts selbst wählen und den Schaden sofort sehen. Auch Nachschlagewerk für alle "
                            + "Items und Zutaten.")));
        }
        return bx;
    }

    private void drawImportButton(GuiGraphicsExtractor g, int right, int y) {
        String text = "+ " + Lang.t("Paste build", "Build einfügen");
        int bx = right - font.width(text) - 14;
        Ui.button(g, font, frame, text, bx, y, false, () -> {
            Data.Build b = BuildImport.fromClipboard();
            if (b == null) return;
            memo.clear();
            cls = b.cls;
            tag = TAGS.length - 1;
            role = null;
            query = "";
            classView = false;
            selected = b.id;
            band = Planner.bandIndex(Game.playing() ? Game.level() : 1);
            scroll = 0;
            listScroll = 0;
        });
        if (frame.hover(bx, y, font.width(text) + 14, 15)) {
            frame.tooltip(font, List.of("§e" + Lang.t("Paste build", "Build einfügen"),
                    "§f" + Lang.t("Copy a build's item list (one item per line, e.g. on a build planner page: "
                            + "copy for sharing), then click here.", "Kopiere die Item-Liste eines Builds (ein Item je "
                            + "Zeile, z. B. auf einer Build-Planer-Seite: zum Teilen kopieren) und klicke dann hier."),
                    "§8" + Lang.t("Read on your computer only, nothing is sent.",
                            "Wird nur auf deinem Rechner gelesen, nichts wird gesendet.")));
        }
    }

    private static int tagColor(String tag) {
        return switch (tag) {
            case "beginner" -> Ui.GREEN;
            case "strong" -> Ui.RED;
            case "safe" -> Ui.CYAN;
            case "fun" -> 0xFFFF7AD9;
            case "farming" -> Ui.YELLOW;
            case "sets" -> Ui.GREEN;
            case "mine" -> 0xFF7FE0C0;
            default -> 0xFFB58CFF;
        };
    }

    private void setTag(int value) {
        tag = Math.floorMod(value, TAGS.length);
        listScroll = 0;
        selected = null;
    }

    private void drawBuild(GuiGraphicsExtractor g, Data.Build build, int x, int y, int w) {
        int h = height - 12 - y;
        Ui.panel(g, x, y, w, h);
        int cx = x + 8;
        int cw = w - 16;
        Ui.bigItem(g, Ui.icon(build.icon), cx, y + 7, 2f);
        if (!build.id.equals(renaming)) {
            Ui.big(g, font, Ui.cut(font, build.name(), (int) ((cw - 40 - 110) / 1.4f)), cx + 38, y + 8, 1.4f, Ui.GOLD);
        }
        String meta = build.arch + " · " + tagLabel(build.tag);
        Ui.text(g, font, meta, cx + 38, y + 24, tagColor(build.tag));
        int rx = cx + 38 + font.width(meta) + 8;
        Ui.sprite(g, Ui.texture("role_" + build.role.id), rx, y + 23, 9, 1f);
        Ui.text(g, font, build.role.label(), rx + 12, y + 24, Ui.TEXT);
        if (frame.hover(rx, y + 22, font.width(build.role.label()) + 12, 11)) {
            frame.tooltip(font, List.of("§e" + build.role.label(), "§f" + build.role.hint()));
        }
        int cy = Ui.paragraph(g, font, build.desc(), cx, y + 43, cw, Ui.TEXT);
        cy += 3;

        int[] range = Data.bands[band];
        int bx = cx;
        bx += Ui.button(g, font, frame, "◀", bx, cy, false, () -> band = Math.max(0, band - 1)) + 4;
        String label = "Level " + range[0] + "-" + range[1];
        Ui.text(g, font, label, bx, cy + 4, Ui.TEXT);
        bx += font.width(label) + 4;
        bx += Ui.button(g, font, frame, "▶", bx, cy, false,
                () -> band = Math.min(Data.bands.length - 1, band + 1)) + 8;
        bx += Ui.button(g, font, frame, Lang.t("Budget", "Günstig"), bx, cy, !luxury, () -> setLuxury(false)) + 2;
        bx += Ui.button(g, font, frame, Lang.t("Luxury", "Luxus"), bx, cy, luxury, () -> setLuxury(true)) + 8;
        if (Game.playing() && build.cls.equals(Game.cls())) {
            boolean mine = Game.followed() == build;
            String text = mine ? Lang.t("✖ Stop following", "✖ Nicht mehr folgen")
                    : Lang.t("★ Follow this build", "★ Diesem Build folgen");
            if (bx + font.width(text) + 14 > x + w - 4) {
                cy += 18;
                bx = cx;
            }
            bx += Ui.button(g, font, frame, text, bx, cy, !mine, () -> {
                if (mine) Game.unfollow();
                else follow(build);
            }) + 4;
        }
        if ("mine".equals(build.tag)) {
            String text = Lang.t("✖ Remove", "✖ Entfernen");
            Ui.button(g, font, frame, text, x + w - font.width(text) - 24, y + 8, false, () -> {
                if (Game.followed() == build) Game.unfollow();
                BuildImport.remove(build);
                memo.clear();
                selected = null;
                renaming = null;
                rebuildWidgets();
            });
            boolean on = build.id.equals(renaming);
            String name = on ? Lang.t("Done", "Fertig") : Lang.t("Rename", "Umbenennen");
            Ui.button(g, font, frame, name, x + w - font.width(name) - 24, y + 25, on, () -> {
                renaming = on ? null : build.id;
                rebuildWidgets();
            });
        } else {
            drawImportButton(g, x + w - 10, y + 8);
            String collection = Lang.t("Collection", "Sammlung");
            int left = drawEditorButton(g, x + w - 10, y + 25) - 4 - font.width(collection) - 14;
            Ui.button(g, font, frame, collection, left, y + 25, false, () -> McUtils.setScreen(new CollectScreen(this)));
            if (frame.hover(left, y + 25, font.width(collection) + 14, 15)) {
                frame.tooltip(font, List.of(Lang.t("Your aspects and tomes", "Deine Aspekte und Tomes")));
            }
        }
        String edit = Lang.t("✎ Open in editor", "✎ Im Editor öffnen");
        if (bx + font.width(edit) + 14 > x + w - 4) {
            cy += 18;
            bx = cx;
        }
        Ui.button(g, font, frame, edit, bx, cy, false, () -> {
            if (EditorScreen.add(Sheet.of(build, band, luxury))) McUtils.setScreen(new EditorScreen(this));
            else {
                Game.say(Lang.t("All editor tabs are in use. Close one first.",
                        "Alle Reiter im Editor sind belegt. Schließe erst einen."));
                McUtils.setScreen(new EditorScreen(this));
            }
        });
        cy += 19;
        String[] tabs = {Lang.t("Gear", "Anziehen"), Lang.t("How to play", "Spielweise"),
                Lang.t("Points & spells", "Punkte & Zauber"), Lang.t("Your path", "Dein Weg")};
        bx = cx;
        for (int i = 0; i < tabs.length; i++) {
            int n = i;
            if (bx + font.width(tabs[i]) + 14 > x + w - 4) {
                cy += 17;
                bx = cx;
            }
            bx += Ui.button(g, font, frame, tabs[i], bx, cy, tab == i, () -> {
                tab = n;
                scroll = 0;
            }) + 3;
        }
        cy += 18;
        Ui.divider(g, cx, cy, cw);
        cy += 8;

        int bottom = y + h - 4;
        g.enableScissor(x + 2, cy, x + w - 2, bottom);
        int content = switch (tab) {
            case 0 -> drawGear(g, build, cx, cy - scroll, cw, cy, bottom);
            case 1 -> drawHow(g, build, cx, cy - scroll, cw);
            case 2 -> drawPoints(g, build, cx, cy - scroll, cw);
            default -> drawPath(g, build, cx, cy - scroll, cw, cy, bottom);
        };
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, content - (bottom - cy)));
    }

    private static String tagLabel(String tag) {
        for (String[] t : TAGS) {
            if (t[0].equals(tag)) return Lang.t(t[1], t[2]);
        }
        return tag;
    }

    private void setLuxury(boolean value) {
        luxury = value;
        if (Game.playing()) {
            Store.character(Game.characterId()).luxury = value;
            Store.changed();
        }
    }

    private void follow(Data.Build build) {
        Store.Character c = Store.character(Game.characterId());
        c.build = build.id;
        c.luxury = luxury;
        selected = build.id;
        Store.changed();
        Game.say(Lang.t("You now follow §e" + build.name() + "§f. Open your inventory to see what comes next.",
                "Du folgst jetzt §e" + build.name() + "§f. Öffne dein Inventar, dort steht, was als Nächstes kommt."));
    }

    private int drawGear(GuiGraphicsExtractor g, Data.Build build, int x, int y, int w, int top, int bottom) {
        String[] gear = build.gear[band][luxury ? 1 : 0];
        List<String> worn = new ArrayList<>(memo("worn", 1000, () -> Game.playing() ? Game.wornGear() : List.<String>of()));
        int cy = y;
        for (String name : gear) {
            if (name == null) continue;
            Data.Item item = Data.items.get(name);
            boolean has = worn.remove(name);
            boolean hover = frame.hover(x, cy, w, 21) && frame.mouseY >= top && frame.mouseY < bottom;
            Ui.row(g, x, cy, w, 20, Ui.tierColor(item.tier), false, hover);
            g.item(Game.gearIcon(name), x + 5, cy + 2);
            Ui.text(g, font, Ui.cut(font, name, w - 150), x + 26, cy + 2, Ui.tierColor(item.tier));
            Ui.text(g, font, Ui.slotName(item.slot), x + 26, cy + 11, Ui.MUTED);
            String price = Store.state.prices.containsKey(name)
                    ? Ui.emeralds(Store.state.prices.get(name).last) : "";
            if (hover) price = Prices.line(new Items.Info(name, 0, Items.Kind.GEAR));
            Ui.text(g, font, price, x + w - 36 - font.width(price), cy + 6, Ui.GREEN);
            Ui.text(g, font, has ? "✔" : "Lv " + item.level, x + w - 30, cy + 6, has ? Ui.GREEN : Ui.MUTED);
            if (hover) frame.tooltip(font, Ui.itemInfo(name));
            cy += 22;
        }
        String[] shown = gear;
        for (String warning : memo("warn|" + build.id + "|" + band + "|" + luxury, 60_000, () -> Judge.warnings(
                java.util.Arrays.stream(shown).filter(java.util.Objects::nonNull).map(Data.items::get).toList(), Data.bands[band][1]))) {
            Ui.text(g, font, "⚠ " + warning, x, cy + 2, Ui.RED);
            cy += 11;
        }
        Ui.text(g, font, Lang.t("Hover a piece: where it comes from and its price.",
                "Zeig auf ein Teil: woher es kommt und was es kostet."), x, cy + 3, Ui.MUTED);
        return cy + 16 - y;
    }

    private int drawHow(GuiGraphicsExtractor g, Data.Build build, int x, int y, int w) {
        int cy = Ui.paragraph(g, font, build.how(), x, y, w, Ui.TEXT) + 6;
        if (build.source != null) {
            cy = Ui.paragraph(g, font, Lang.t("Source: ", "Quelle: ") + build.source, x, cy, w, Ui.CYAN) + 6;
        }
        Ui.text(g, font, Lang.t("Your spells in this build", "Deine Zauber in diesem Build"), x, cy, Ui.GOLD);
        cy += 12;
        for (List<String> spell : Data.spells.get(build.cls)) {
            if (!build.ab.contains(spell.get(1))) continue;
            Ui.text(g, font, String.join(" ", spell.get(0).split("")), x, cy, Ui.CYAN);
            Ui.text(g, font, spell.get(1), x + 44, cy, Ui.TEXT);
            cy = Ui.paragraph(g, font, Data.abilities.get(build.cls).getOrDefault(spell.get(1), ""), x + 44, cy + 10,
                    w - 44, Ui.MUTED) + 4;
        }
        Ui.text(g, font, Lang.t("L = left click, R = right click", "L = Linksklick, R = Rechtsklick"), x, cy, Ui.MUTED);
        return cy + 12 - y;
    }

    private int drawPoints(GuiGraphicsExtractor g, Data.Build build, int x, int y, int w) {
        int level = Game.playing() && Planner.bandIndex(Game.level()) == band ? Game.level() : Data.bands[band][1];
        List<String> gear = new ArrayList<>();
        for (String name : build.gear[band][luxury ? 1 : 0]) {
            if (name != null) gear.add(name);
        }
        int[] points = memo("sp|" + build.id + "|" + band + "|" + luxury + "|" + level, 5000,
                () -> Planner.skillPoints(build, gear, level));
        int cy = y;
        Ui.text(g, font, Lang.t("Skill points at level ", "Skillpunkte auf Level ") + level, x, cy, Ui.GOLD);
        cy += 12;
        if (points == null) {
            Ui.text(g, font, Lang.t("The full gear fits a bit later.", "Die komplette Ausrüstung geht erst etwas später."),
                    x, cy, Ui.MUTED);
            cy += 12;
        } else {
            int bar = Math.max(40, w - 130);
            String[] names = Lang.de() ? Planner.SKILLS_DE : Planner.SKILLS;
            for (int a = 0; a < 5; a++) {
                Ui.text(g, font, names[a], x, cy, Ui.TEXT);
                g.fill(x + 80, cy, x + 80 + bar, cy + 8, Ui.ROW);
                g.fill(x + 80, cy, x + 80 + bar * points[a] / 100, cy + 8, SKILL_COLORS[a]);
                Ui.text(g, font, String.valueOf(points[a]), x + 86 + bar, cy, Ui.TEXT);
                cy += 11;
            }
        }
        cy += 6;
        Ui.text(g, font, Lang.t("All spells of this class", "Alle Zauber dieser Klasse"), x, cy, Ui.GOLD);
        cy += 12;
        for (List<String> spell : Data.spells.get(build.cls)) {
            Ui.text(g, font, String.join(" ", spell.get(0).split("")), x, cy, Ui.CYAN);
            Ui.text(g, font, spell.get(1), x + 44, cy, Ui.TEXT);
            if (frame.hover(x, cy, w, 10)) {
                frame.tooltip(font, List.of("§e" + spell.get(1),
                        Data.abilities.get(build.cls).getOrDefault(spell.get(1), "")));
            }
            cy += 11;
        }
        return cy + 4 - y;
    }

    private int drawPath(GuiGraphicsExtractor g, Data.Build build, int x, int y, int w, int top, int bottom) {
        // Eigener Stand zählt nur, wenn man gerade die passende Klasse spielt
        boolean mine = Game.playing() && build.cls.equals(Game.cls());
        List<String> unlocked = mine ? memo("unlocked", 1000, Game::unlockedAbilities) : List.of();
        int level = mine ? Game.level() : 0;
        List<String> owned = mine ? memo("owned", 1000, Game::ownedGear) : List.of();
        List<String> worn = mine ? memo("worn", 1000, Game::wornGear) : List.of();
        int cy = y;

        Ui.text(g, font, mine ? Lang.t("Your gear, from level " + level + " on", "Deine Ausrüstung ab Level " + level)
                : Lang.t("Gear by level", "Ausrüstung nach Level"), x + 2, cy, Ui.GOLD);
        cy += 13;
        int now = mine ? Planner.bandIndex(level) : 0;
        // Was je Stufe fehlt, hängt vom Besitz ab: einmal pro Sekunde rechnen, nicht je Bild
        List<List<String>> wanted = memo("want|" + build.id + "|" + luxury + "|" + now + "|" + mine, 1000, () -> {
            List<List<String>> out = new ArrayList<>();
            List<String> have = new ArrayList<>(owned);
            for (int b = now; b < build.gear.length; b++) {
                List<String> get = Planner.wanted(build, b, luxury, have);
                out.add(get);
                have.addAll(get);
            }
            return out;
        });
        for (int b = now; b < build.gear.length; b++) {
            List<String> get = wanted.get(b - now);
            if (get.isEmpty()) {
                if (mine && b == now) {
                    Ui.text(g, font, "✔ " + Lang.t("You have everything for your level", "Für dein Level hast du alles"),
                            x + 2, cy, Ui.GREEN);
                    cy += 12;
                }
                continue;
            }
            Ui.text(g, font, mine && b == now ? Lang.t("Now", "Jetzt") : "Lv " + Data.bands[b][0], x + 2, cy,
                    mine && b == now ? Ui.GOLD : Ui.MUTED);
            for (String name : get) {
                Data.Item item = Data.items.get(name);
                String old = worn.stream().filter(n -> Data.items.containsKey(n)
                        && Data.items.get(n).slot.equals(item.slot) && !n.equals(name)).findFirst().orElse(null);
                String line = Ui.slotName(item.slot) + ": " + name
                        + (b == now && old != null ? Lang.t("  (you wear ", "  (du trägst ") + old + ")" : "");
                if (frame.hover(x, cy, w, 11) && frame.mouseY >= top && frame.mouseY < bottom) {
                    g.fill(x, cy - 1, x + w, cy + 10, Ui.ROW_HOVER);
                    frame.tooltip(font, Ui.itemInfo(name));
                }
                Ui.text(g, font, Ui.cut(font, line, w - 44), x + 40, cy,
                        item.level <= Math.max(level, 1) ? Ui.tierColor(item.tier) : Ui.MUTED);
                cy += 12;
            }
        }

        cy += 6;
        Planner.Path path = memo("path|" + build.id + "|" + mine, 1000, () -> Planner.path(build, unlocked));
        Ui.text(g, font, unlocked.isEmpty() ? Lang.t("Abilities, in order", "Fähigkeiten der Reihe nach")
                : Lang.t("Abilities, continuing from your tree", "Fähigkeiten, weiter ab deinem Baum"), x + 2, cy, Ui.GOLD);
        cy += 13;
        List<String> done = unlocked.stream().filter(build.ab::contains).toList();
        for (String name : done) cy = abilityRow(g, build, name, "✔ ", "", Ui.GREEN, x, cy, w, top, bottom);
        int points = Planner.abilityPoints(level);
        for (int i = 0; i < path.add().size(); i++) {
            int cost = path.cost().get(i);
            int from = Data.apLevels[Math.min(cost, Data.apLevels.length) - 1];
            cy = abilityRow(g, build, path.add().get(i), "", "Lv " + from,
                    cost <= points ? Ui.TEXT : Ui.MUTED, x, cy, w, top, bottom);
        }
        if (!path.extra().isEmpty()) {
            cy += 4;
            Ui.text(g, font, Lang.t("Unlocked, but not part of this build:", "Freigeschaltet, aber nicht Teil des Builds:"),
                    x + 2, cy, Ui.YELLOW);
            cy += 12;
            for (String name : path.extra()) cy = abilityRow(g, build, name, "", "", Ui.YELLOW, x, cy, w, top, bottom);
        }
        if (!unlocked.isEmpty() && !path.blocked().isEmpty()) {
            cy += 4;
            Ui.text(g, font, Lang.t("Only after a tree reset:", "Erst nach einem Baum-Reset:"), x + 2, cy, Ui.RED);
            cy += 12;
            for (String name : path.blocked()) cy = abilityRow(g, build, name, "", "", Ui.RED, x, cy, w, top, bottom);
        }
        return cy - y;
    }

    private int abilityRow(GuiGraphicsExtractor g, Data.Build build, String name, String mark, String level, int color,
                           int x, int cy, int w, int top, int bottom) {
        if (frame.hover(x, cy, w, 11) && frame.mouseY >= top && frame.mouseY < bottom) {
            g.fill(x, cy - 1, x + w, cy + 10, Ui.ROW_HOVER);
            frame.tooltip(font, List.of("§e" + name, Data.abilities.get(build.cls).getOrDefault(name, "")));
        }
        Ui.text(g, font, level, x + 2, cy, color == Ui.MUTED ? Ui.MUTED : Ui.GOLD);
        Ui.text(g, font, mark + name, x + 40, cy, color);
        return cy + 12;
    }

    // ------------------------------------------------------------- Meine Ausrüstung

    private void drawMatch(GuiGraphicsExtractor g) {
        Ui.panel(g, 6, 38, width - 12, height - 50);
        int x = 14;
        int w = width - 28;
        if (!Game.playing()) {
            Ui.text(g, font, Lang.t("Join a character to compare your gear.",
                    "Wähle auf Wynncraft einen Charakter, dann vergleiche ich deine Ausrüstung."), x, 48, Ui.TEXT);
            return;
        }
        int level = Game.level();
        // Einmal pro Sekunde neu, nicht bei jedem Bild: Inventar auslesen und alle Builds bewerten ist teuer
        long now = System.currentTimeMillis();
        if (matchCache == null || matchLuxury != luxury || now - matchAt > 1000) {
            matchAt = now;
            matchLuxury = luxury;
            matchOwned = Game.ownedGear();
            matchUnlocked = Game.unlockedAbilities();
            matchSpell = Judge.Spell.of(Game.cls(), matchUnlocked);
            matchCache = Planner.matches(Game.cls(), matchOwned, matchUnlocked, level, luxury);
        }
        List<String> owned = matchOwned;
        List<String> unlocked = matchUnlocked;
        Ui.text(g, font, Lang.t("Builds that fit what you already have", "Builds, die zu deinem Stand passen"),
                x, 45, Ui.GOLD);
        Ui.text(g, font, Ui.cut(font, Lang.t(owned.size() + " gear pieces found, " + unlocked.size()
                        + " abilities read", owned.size() + " Ausrüstungsteile gefunden, " + unlocked.size()
                        + " Fähigkeiten gelesen")
                + (unlocked.isEmpty() ? Lang.t(" (open your ability tree once)", " (öffne einmal den Ability-Baum)")
                : ""), w), x, 56, Ui.MUTED);
        List<Planner.Match> matches = matchCache;
        int top = 70;
        int bottom = height - 16;
        g.enableScissor(8, top, width - 8, bottom);
        frame.clip(top, bottom);
        int cy = drawPins(g, x, top - scroll, w);
        cy = drawOptimizer(g, x, cy, w, top, bottom, unlocked, level);
        int rank = 1;
        for (Planner.Match match : matches.subList(0, Math.min(6, matches.size()))) {
            Data.Build build = match.build();
            Ui.row(g, x, cy, w, 86, tagColor(build.tag), Game.followed() == build, false);
            Ui.bigItem(g, Ui.icon(build.icon), x + 7, cy + 6, 1.5f);
            Ui.text(g, font, rank++ + ". " + build.name(), x + 36, cy + 6, Ui.GOLD);
            int bar = Math.min(160, w / 3);
            g.fill(x + 36, cy + 18, x + 36 + bar, cy + 24, 0x88000000);
            int color = match.percent() >= 60 ? Ui.GREEN : match.percent() >= 30 ? Ui.YELLOW : Ui.RED;
            g.fill(x + 36, cy + 18, x + 36 + bar * match.percent() / 100, cy + 24, color);
            Ui.text(g, font, match.percent() + "% " + Lang.t("fit", "Passung"), x + 42 + bar, cy + 17, color);
            String parts = (match.ability() >= 0 ? Lang.t("Abilities ", "Fähigkeiten ") + match.ability() + "%  " : "")
                    + (match.gear() >= 0 ? Lang.t("Gear ", "Ausrüstung ") + match.gear() + "%  " : "")
                    + (match.style() >= 0 ? Lang.t("Element style ", "Element-Stil ") + match.style() + "%" : "");
            Ui.text(g, font, Ui.cut(font, parts, w - 44), x + 36, cy + 29, Ui.MUTED);
            Ui.text(g, font, Ui.cut(font, Lang.t("Keep: ", "Behalten: ")
                            + (match.keep().isEmpty() ? "-" : String.join(", ", match.keep())), w - 14),
                    x + 7, cy + 42, Ui.GREEN);
            Ui.text(g, font, Ui.cut(font, Lang.t("Get next: ", "Als Nächstes: ")
                            + String.join(", ", match.next().stream().limit(4).toList()), w - 14),
                    x + 7, cy + 53, Ui.TEXT);
            if (frame.hover(x, cy + 40, w, 24) && frame.mouseY >= top && frame.mouseY < bottom) {
                List<String> lines = new ArrayList<>();
                lines.add("§e" + Lang.t("Get next", "Als Nächstes holen"));
                for (String name : match.next()) {
                    Data.Item item = Data.items.get(name);
                    lines.add("§f" + name + " §7Lv " + item.level + " · " + Ui.source(item.source));
                }
                frame.tooltip(font, lines);
            }
            boolean mine = Game.followed() == build;
            if (cy + 66 >= top && cy + 81 <= bottom) {
                int bx = x + 7;
                bx += Ui.button(g, font, frame, mine ? Lang.t("✖ Stop following", "✖ Nicht mehr folgen")
                        : Lang.t("★ Follow", "★ Folgen"), bx, cy + 66, !mine, () -> {
                    if (mine) Game.unfollow();
                    else follow(build);
                }) + 4;
                Ui.button(g, font, frame, Lang.t("Details", "Details"), bx, cy + 66, false, () -> {
                    selected = build.id;
                    cls = build.cls;
                    tab = 1;
                    go(0);
                });
            }
            cy += 92;
        }
        frame.noClip();
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, cy + scroll - top - (bottom - top)));
    }

    /** Karte "Für deinen Baum": erkannter Build und auf Klick die beste Ausrüstung je Stufe. */
    // ------------------------------------------------------------- Start: das Wichtigste auf einen Blick

    private void drawStart(GuiGraphicsExtractor g) {
        int x = 6;
        int w = width - 12;
        if (!Game.playing()) {
            Ui.panel(g, x, 38, w, 60);
            Ui.big(g, font, Lang.t("Welcome to WynnPath", "Willkommen bei WynnPath"), x + 10, 48, 1.3f, Ui.GOLD);
            Ui.paragraph(g, font, Lang.t("Join a character on Wynncraft. Then this page shows your next build step, "
                    + "a farm spot for your level and your saved comparisons.", "Wähle auf Wynncraft einen Charakter. "
                    + "Dann zeigt diese Seite deinen nächsten Build-Schritt, einen Farm-Ort für dein Level und deine "
                    + "gemerkten Vergleiche."), x + 10, 64, w - 20, Ui.TEXT);
            return;
        }
        int gap = 6;
        int leftCard = (w - gap) * 3 / 5;
        int rightCard = w - gap - leftCard;
        int top = 38;
        int h1 = 86;
        drawNextStep(g, x, top, leftCard, h1);
        drawFarmTip(g, x + leftCard + gap, top, rightCard, h1);
        int top2 = top + h1 + gap;
        int h2 = Math.max(70, Math.min(96, height - 12 - top2));
        drawPinCard(g, x, top2, leftCard, h2);
        int small = (h2 - 2 * 4) / 3;
        drawMini(g, x + leftCard + gap, top2, rightCard, small, "chest", Lang.t("Storage book", "Lagerbuch"),
                Storage.pages() + Lang.t(" pages", " Seiten"), Ui.TEXT, () -> go(4));
        long left = Mount.remaining();
        drawMini(g, x + leftCard + gap, top2 + small + 4, rightCard, small, "saddle",
                Lang.t("Mount feed", "Reittier-Futter"), left < 0 ? Lang.t("no timer", "keine Uhr")
                        : left == 0 ? Lang.t("trough empty", "Trog leer") : Lang.t("left ", "noch ") + Mount.brief(left),
                left == 0 ? Ui.RED : left > 0 ? Ui.GREEN : Ui.MUTED, () -> {
                    for (int k = 0; k < KINDS.length; k++) if (KINDS[k][0].equals("mount")) kind = k;
                    go(2);
                });
        Wear.Worn worst = Wear.seen().stream().min(Comparator.comparingInt(Wear.Worn::percent)).orElse(null);
        drawMini(g, x + leftCard + gap, top2 + 2 * (small + 4), rightCard, small, "anvil",
                Lang.t("Durability", "Haltbarkeit"), worst == null ? "–" : worst.name() + " " + worst.percent() + "%",
                worst != null && worst.percent() <= Store.state.durabilityAt ? Ui.RED : Ui.TEXT, () -> go(4));
        int y = top2 + h2 + gap;
        if (y + 24 > height - 8) return;
        Ui.panel(g, x, y, w, 24);
        int bx = x + 8;
        bx += Ui.button(g, font, frame, Lang.t("My achievements", "Meine Erfolge"), bx, y + 5, false, () -> McUtils.setScreen(new FeatScreen(this))) + 4;
        bx += Ui.button(g, font, frame, Lang.t("Puzzles", "Rätsel"), bx, y + 5, false, () -> McUtils.setScreen(new PuzzleScreen(this))) + 4;
        Ui.button(g, font, frame, Lang.t("What is new", "Was ist neu"), bx, y + 5, false, () -> McUtils.setScreen(News.screen(this)));
    }

    /** Karte „Dein nächster Schritt“: gefolgter Build, seine Teile als Plätze, fehlende rot umrandet. */
    private void drawNextStep(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        Ui.panel(g, x, y, w, h);
        Ui.text(g, font, Lang.t("Your next step", "Dein nächster Schritt"), x + 8, y + 7, Ui.MUTED);
        Data.Build build = Game.followed();
        if (build == null) {
            Ui.paragraph(g, font, Lang.t("You follow no build yet. Pick one that fits your class and level.",
                    "Du folgst noch keinem Build. Such dir einen aus, der zu Klasse und Level passt."),
                    x + 8, y + 22, w - 16, Ui.TEXT);
            Ui.button(g, font, frame, Lang.t("Choose a build", "Build aussuchen"), x + 8, y + h - 22, true, () -> go(0));
            return;
        }
        int band = Planner.bandIndex(Game.level());
        int[] range = Data.bands[band];
        Ui.text(g, font, Ui.cut(font, build.name() + " · Level " + range[0] + "–" + range[1], w - 16), x + 8, y + 19,
                Ui.GOLD);
        List<String> owned = memo("owned", 1000, Game::ownedGear);
        String[] parts = build.gear[band][Game.luxury() ? 1 : 0];
        int size = 20;
        int per = Math.max(1, (w - 16) / (size + 2));
        int missing = 0;
        for (int i = 0; i < parts.length && i < per; i++) {
            String name = parts[i];
            if (name == null || name.isEmpty()) continue;
            boolean have = owned.contains(name);
            if (!have) missing++;
            int sx = x + 8 + i * (size + 2);
            Ui.slot(g, sx, y + 32, size, have ? 0 : Ui.RED);
            g.item(Game.gearIcon(name), sx + 2, y + 34);
            if (frame.hover(sx, y + 32, size, size)) frame.tooltip(font, Ui.itemInfo(name));
        }
        Ui.text(g, font, Ui.cut(font, missing == 0 ? Lang.t("You have every part for this level.",
                "Du hast alle Teile für dieses Level.") : missing + Lang.t(" parts missing (red).",
                " Teile fehlen (rot)."), w - 16), x + 8, y + 56, missing == 0 ? Ui.GREEN : Ui.TEXT);
        Ui.button(g, font, frame, Lang.t("Open build", "Build öffnen"), x + 8, y + h - 20, true, () -> {
            selected = build.id;
            go(0);
        });
    }

    /** Karte „Farm-Tipp“: nächster Grind-Ort, der zum Level passt; ein Klick setzt ihn als Ziel. */
    private void drawFarmTip(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        Ui.panel(g, x, y, w, h);
        Ui.text(g, font, Lang.t("Farm tip for you", "Farm-Tipp für dich"), x + 8, y + 7, Ui.MUTED);
        int level = Game.level();
        Data.Spot spot = memo("tip|" + level, 3000, () -> farmTip(level));
        if (spot == null) {
            Ui.paragraph(g, font, Lang.t("No grind spot known for your level.", "Kein Grind-Ort für dein Level bekannt."),
                    x + 8, y + 22, w - 16, Ui.TEXT);
            return;
        }
        Ui.text(g, font, Ui.cut(font, spot.name(), w - 16), x + 8, y + 20, Ui.GOLD);
        String lv = "Lv " + spot.level + (spot.max > 0 ? "–" + spot.max : "") + (spot.exact ? "" : " ~");
        var p = McUtils.player().position();
        int dist = (int) Math.hypot(p.x - spot.x, p.z - spot.z);
        Ui.text(g, font, Ui.cut(font, lv + " · " + dist + Lang.t(" blocks", " Blöcke"), w - 16), x + 8, y + 32, Ui.TEXT);
        boolean marked = Spots.isMarked(spot);
        Ui.button(g, font, frame, marked ? Lang.t("✔ Marked", "✔ Markiert") : Lang.t("Set waypoint", "Ziel setzen"),
                x + 8, y + h - 20, !marked, () -> {
                    if (marked) Spots.unmark();
                    else Spots.mark(spot);
                });
    }

    /** Grind-Orte, deren Levelbereich passt; davon der nächste zum Spieler. */
    private static Data.Spot farmTip(int level) {
        var p = McUtils.player().position();
        Data.Spot best = null;
        double bestDist = Double.MAX_VALUE;
        for (Data.Spot s : Data.spots) {
            if (!s.kind.equals("grind")) continue;
            int top = s.max > 0 ? s.max : s.level + 8;
            if (level < s.level - 2 || level > top + 3) continue;
            double d = Math.hypot(p.x - s.x, p.z - s.z);
            if (d < bestDist) {
                bestDist = d;
                best = s;
            }
        }
        return best;
    }

    /** Karte „Vergleich“: die gemerkten Items mit den ersten Zeilen der Tabelle. */
    private void drawPinCard(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        Ui.panel(g, x, y, w, h);
        String key = WynnPfadClient.pinKeyName();
        Ui.text(g, font, Lang.t("Compare", "Vergleich") + " (" + key + ")", x + 8, y + 7, Ui.MUTED);
        List<String> pins = Pins.names();
        if (pins.isEmpty()) {
            Ui.paragraph(g, font, Lang.t("Compare up to 3 items: hover an item and press " + key + ".",
                    "Bis zu 3 Items vergleichen: Maus auf ein Item, dann " + key + " drücken."), x + 8, y + 22, w - 16,
                    Ui.TEXT);
            return;
        }
        int labelW = Math.min(90, (w - 16) / 3);
        int colW = (w - 16 - labelW) / Pins.MAX;
        for (int i = 0; i < pins.size(); i++) {
            Data.Item item = Data.items.get(pins.get(i));
            Ui.text(g, font, Ui.cut(font, pins.get(i), colW - 4), x + 8 + labelW + i * colW, y + 20,
                    Ui.tierColor(item.tier));
        }
        int ly = y + 32;
        for (Pins.Line line : Pins.table()) {
            if (ly + 9 > y + h - 22) break;
            Ui.text(g, font, Ui.cut(font, line.label(), labelW - 4), x + 8, ly, Ui.MUTED);
            int best = line.best();
            for (int i = 0; i < line.values().length; i++) {
                int v = line.values()[i];
                Ui.text(g, font, v == 0 ? "–" : (v > 0 && line.signed() ? "+" : "") + v, x + 8 + labelW + i * colW, ly,
                        i == best ? Ui.GREEN : Ui.TEXT);
            }
            ly += 10;
        }
        Ui.button(g, font, frame, Lang.t("Full comparison", "Ganzer Vergleich"), x + 8, y + h - 20, false, () -> go(1));
    }

    /** Kleine Karte mit Item-Platz, Überschrift und einem Wert; ein Klick öffnet die passende Seite. */
    private void drawMini(GuiGraphicsExtractor g, int x, int y, int w, int h, String icon, String title, String value,
                          int color, Runnable action) {
        Ui.panel(g, x, y, w, h);
        boolean hover = frame.hover(x, y, w, h);
        if (hover) g.outline(x, y, w, h, 0xFFE6E0F0);
        int size = Math.min(20, h - 6);
        int sy = y + (h - size) / 2;
        Ui.slot(g, x + 5, sy, size, 0);
        g.item(Ui.icon(icon), x + 5 + (size - 16) / 2, sy + (size - 16) / 2);
        Ui.text(g, font, Ui.cut(font, title, w - size - 16), x + size + 10, y + h / 2 - 9, Ui.MUTED);
        Ui.text(g, font, Ui.cut(font, value, w - size - 16), x + size + 10, y + h / 2 + 1, color);
        frame.click(x, y, w, h, action);
    }

    /** Vergleichsplätze: bis zu 3 gemerkte Items nebeneinander, bester Wert je Zeile grün. */
    private int drawPins(GuiGraphicsExtractor g, int x, int y, int w) {
        List<String> pins = Pins.names();
        String key = WynnPfadClient.pinKeyName();
        if (pins.isEmpty()) {
            Ui.row(g, x, y, w, 18, Ui.CYAN, false, false);
            Ui.text(g, font, Ui.cut(font, "📌 " + Lang.t("Compare up to 3 items: hover an item and press " + key + ".",
                    "Bis zu 3 Items vergleichen: Maus auf ein Item, dann " + key + " drücken."), w - 12), x + 6, y + 5,
                    Ui.MUTED);
            return y + 24;
        }
        List<Pins.Line> lines = Pins.table();
        int labelW = Math.min(150, w / 3);
        int colW = (w - labelW - 12) / Pins.MAX;
        int h = 34 + lines.size() * 11 + 6;
        Ui.row(g, x, y, w, h, Ui.CYAN, false, false);
        Ui.text(g, font, "📌 " + Lang.t("Pinned items", "Gemerkte Items"), x + 6, y + 6, Ui.GOLD);
        Ui.button(g, font, frame, Lang.t("Clear", "Leeren"), x + w - 6 - font.width(Lang.t("Clear", "Leeren")) - 14,
                y + 3, false, Pins::clear);
        for (int i = 0; i < pins.size(); i++) {
            String name = pins.get(i);
            Data.Item item = Data.items.get(name);
            int cx = x + 6 + labelW + i * colW;
            Ui.text(g, font, Ui.cut(font, name, colW - 16), cx, y + 21, Ui.tierColor(item.tier));
            int bx = cx + Math.min(colW - 12, font.width(Ui.cut(font, name, colW - 16)) + 3);
            boolean hover = frame.hover(bx, y + 20, 9, 10);
            Ui.text(g, font, "×", bx, y + 21, hover ? Ui.RED : Ui.MUTED);
            frame.click(bx, y + 20, 9, 10, () -> Pins.remove(name));
            if (frame.hover(cx, y + 20, colW - 14, 10)) frame.tooltip(font, Ui.itemInfo(name));
        }
        int ly = y + 34;
        for (Pins.Line line : lines) {
            Ui.text(g, font, Ui.cut(font, line.label(), labelW - 4), x + 6, ly, Ui.MUTED);
            int best = line.best();
            for (int i = 0; i < line.values().length; i++) {
                int v = line.values()[i];
                int cx = x + 6 + labelW + i * colW;
                String text = v == 0 ? "–" : (v > 0 && line.signed() ? "+" : "") + v;
                Ui.text(g, font, text, cx, ly, i == best ? Ui.GREEN : v < 0 ? Ui.RED : Ui.TEXT);
            }
            ly += 11;
        }
        if (pins.size() < Pins.MAX) {
            Ui.text(g, font, Ui.cut(font, Lang.t("Press " + key + " over another item to add it.",
                    key + " über einem weiteren Item fügt es hinzu."), colW - 4),
                    x + 6 + labelW + pins.size() * colW, y + 21, Ui.MUTED);
        }
        return y + h + 6;
    }

    private int drawOptimizer(GuiGraphicsExtractor g, int x, int cy, int w, int top, int bottom, List<String> unlocked,
                              int level) {
        Judge.Spell spell = matchSpell;
        Optimizer.Plan plan = Optimizer.last();
        int rows = plan == null || Optimizer.busy() ? 0 : plan.bands().size();
        int h = 58 + rows * 24;
        Ui.row(g, x, cy, w, h, Ui.GOLD, false, false);
        Ui.text(g, font, Lang.t("For your ability tree: most damage per level range",
                "Für deinen Baum: meisten Schaden je Stufe"), x + 7, cy + 6, Ui.GOLD);
        String found;
        if (spell == null) {
            found = Lang.t("Open your ability tree once so I can read it.",
                    "Öffne einmal den Ability-Baum, damit ich ihn lesen kann.");
        } else {
            List<String> els = spell.elements().stream().map(e -> Ui.elementName(e)).toList();
            found = Lang.t("Detected: ", "Erkannt: ") + String.join(", ", spell.nodes())
                    + (els.isEmpty() ? "" : " · " + String.join(" + ", els));
        }
        Ui.text(g, font, Ui.cut(font, found, w - 14), x + 7, cy + 18, Ui.MUTED);
        if (spell != null && cy + 30 >= top && cy + 45 <= bottom) {
            String label = Optimizer.busy() ? Lang.t("Calculating… ", "Rechne… ") + Optimizer.progress()
                    : plan == null ? Lang.t("▶ Find best gear per level range", "▶ Beste Ausrüstung je Stufe berechnen")
                    : Lang.t("↻ Recalculate", "↻ Neu berechnen");
            int bx = x + 7;
            bx += Ui.button(g, font, frame, label, bx, cy + 30, !Optimizer.busy(), () -> {
                if (!Optimizer.busy()) {
                    Optimizer.start(Game.cls(), unlocked, level, Game.wornGear(), luxury, Store.state.optHealth);
                }
            }) + 6;
            int hx = bx;
            String life = Lang.t("Health ≥ ", "Leben ≥ ") + Store.state.optHealth + "%";
            bx += Ui.button(g, font, frame, life, bx, cy + 30, false, () -> {
                int i = java.util.Arrays.binarySearch(Optimizer.HEALTH, Store.state.optHealth);
                Store.state.optHealth = Optimizer.HEALTH[(Math.max(i, 0) + 1) % Optimizer.HEALTH.length];
                Store.save();
            }) + 6;
            if (frame.hover(hx, cy + 30, bx - hx - 6, 15)) {
                frame.tooltip(font, List.of(Lang.t("Minimum health compared to your gear now. Click to change, then recalculate.",
                        "Mindestleben im Vergleich zu deiner jetzigen Ausrüstung. Klicken zum Ändern, dann neu berechnen.")));
            }
            if (!Optimizer.busy() && !Optimizer.progress().isEmpty()) {
                Ui.text(g, font, Ui.cut(font, Optimizer.progress(), w - bx + x - 10), bx, cy + 33, Ui.RED);
            }
        }
        if (rows > 0) {
            int ry = cy + 50;
            for (Optimizer.Result r : plan.bands()) {
                String set = plan.focus();
                int pieces = r.pieces(set);
                String gain = plan.now() > 0 ? String.format(Locale.ROOT, "%+.0f%%", 100 * (r.damage() / plan.now() - 1)) : "";
                String head = "Lv " + r.low() + "–" + Data.bands[r.band()][1] + "  " + gain + " "
                        + Lang.t("damage", "Schaden") + "  · Mana " + Math.round(r.mana())
                        + (plan.manaNow() > 0 ? "/" + Math.round(plan.manaNow()) : "")
                        + Lang.t("  · Health ", "  · Leben ") + r.hp()
                        + (set == null ? "" : "  · " + set + " " + pieces);
                Ui.text(g, font, Ui.cut(font, head, w - 14), x + 7, ry, pieces > 0 || set == null ? Ui.TEXT : Ui.GREEN);
                List<String> names = new ArrayList<>();
                for (Data.Item item : r.slots()) {
                    if (item != null) names.add(item.name);
                }
                Ui.text(g, font, Ui.cut(font, String.join(", ", names), w - 14), x + 7, ry + 10, Ui.MUTED);
                if (frame.hover(x, ry, w, 22) && frame.mouseY >= top && frame.mouseY < bottom) {
                    List<String> lines = new ArrayList<>();
                    lines.add("§eLv " + r.low() + "–" + Data.bands[r.band()][1]);
                    for (Data.Item item : r.slots()) {
                        if (item != null) lines.add("§f" + item.name + " §7Lv " + item.level + " · " + Ui.source(item.source));
                    }
                    StringBuilder sp = new StringBuilder();
                    for (int a = 0; a < 5; a++) {
                        sp.append(a == 0 ? "" : " / ").append(Lang.t(Planner.SKILLS[a], Planner.SKILLS_DE[a]), 0, 3)
                                .append(' ').append(r.points()[a]);
                    }
                    lines.add("§b" + Lang.t("Skill points: ", "Skillpunkte: ") + sp);
                    if (r.powder() > 0) {
                        lines.add("§d" + Lang.t("Weapon powder: ", "Pulver in der Waffe: ") + r.slots()[0].powder + "× "
                                + Ui.elementName(Planner.ELEMENTS[r.powder() - 1]) + " IV §7("
                                + String.format(Locale.ROOT, "%+.0f%%", 100 * (r.powdered() / r.damage() - 1)) + " "
                                + Lang.t("damage", "Schaden") + ")");
                    }
                    lines.add("§7" + Lang.t("Estimate with the WynnPath formula; mana at least as now.",
                            "Schätzung mit der WynnPath-Formel; Mana mindestens wie jetzt."));
                    frame.tooltip(font, lines);
                }
                ry += 24;
            }
        }
        return cy + h + 6;
    }

    // ------------------------------------------------------------- Farmen

    private List<Data.Spot> spotList() {
        String q = spotQuery.toLowerCase(Locale.ROOT);
        int level = Game.level();
        String k = KINDS[kind][0];
        List<Data.Spot> out = new ArrayList<>();
        for (Data.Spot s : Spots.of(k)) {
            if (!q.isEmpty()) {
                if (!(s.name() + " " + (s.search == null ? "" : s.search)).toLowerCase(Locale.ROOT).contains(q)) continue;
            } else if (nearLevel && level > 0 && !k.equals("own")) {
                // Zutaten und Material: alles bis zum eigenen Level; Grind-Orte: was zum Level passt
                boolean fits = k.equals("altar") ? s.level <= level + 5 && s.level >= level - 30
                        : k.equals("grind") || k.equals("hot")
                        ? s.level == 0 || (level >= s.level - 8 && level <= Math.max(s.max, s.level) + 10)
                        : s.level <= level;
                if (!fits) continue;
            }
            out.add(s);
        }
        return out;
    }

    private void drawFarming(GuiGraphicsExtractor g) {
        Ui.panel(g, 6, 38, leftW - 6, height - 50);
        Ui.button(g, font, frame, "◀", 10, 48, false, () -> setKind(kind - 1));
        Ui.button(g, font, frame, "▶", leftW - 21, 48, false, () -> setKind(kind + 1));
        String kindName = Lang.t(KINDS[kind][1], KINDS[kind][2]);
        Ui.text(g, font, kindName, 6 + (leftW - 6 - font.width(kindName)) / 2, 52, Ui.GOLD);
        if (KINDS[kind][0].equals("mount")) {
            drawMount(g);
            return;
        }
        Ui.button(g, font, frame, nearLevel ? Lang.t("Fits my level", "Passt zum Level")
                : Lang.t("All levels", "Alle Level"), 10, 85, nearLevel, () -> {
            nearLevel = !nearLevel;
            listScroll = 0;
        });

        List<Data.Spot> list = spotList();
        if (KINDS[kind][0].equals("grind") || KINDS[kind][0].equals("hot") || KINDS[kind][0].equals("altar")) {
            list = new ArrayList<>(list);
            list.sort(Comparator.comparingInt((Data.Spot s) -> s.level));
        }
        if (spot == null || !list.contains(spot)) spot = list.isEmpty() ? null : list.get(0);
        int y0 = 105;
        int rows = Math.max(1, (height - 16 - y0) / 14);
        listScroll = Math.max(0, Math.min(listScroll, list.size() - rows));
        for (int i = listScroll; i < list.size() && i < listScroll + rows; i++) {
            Data.Spot s = list.get(i);
            int y = y0 + (i - listScroll) * 14;
            Ui.row(g, 10, y, leftW - 14, 13, Spots.isMarked(s) ? Ui.GREEN : Ui.EDGE, s == spot,
                    frame.hover(10, y, leftW - 14, 13));
            String level = s.level > 0 ? (s.exact ? "" : "~") + s.level : "?";
            Ui.text(g, font, level, 15, y + 3, Ui.GOLD);
            Ui.text(g, font, Ui.cut(font, s.name(), leftW - 52), 38, y + 3, Ui.TEXT);
            frame.click(10, y, leftW - 14, 13, () -> spot = s);
        }

        int x = leftW + 8;
        int w = width - leftW - 14;
        Ui.panel(g, x, 38, w, height - 50);
        int cx = x + 8;
        int cw = w - 16;
        int cy = 46;
        if (spot == null) {
            cy = Ui.paragraph(g, font, Lang.t("Nothing here for your level. Switch to \"All levels\" or search.",
                    "Hier passt nichts zu deinem Level. Stell auf \"Alle Level\" oder such."), cx, cy, cw, Ui.MUTED);
        } else {
            Data.Spot s = spot;
            Ui.big(g, font, Ui.cut(font, s.name(), (int) (cw / 1.4f)), cx, cy, 1.4f, Ui.GOLD);
            cy += 17;
            String meta = (s.level > 0 ? (s.exact ? "" : "~") + "Level " + s.level + (s.max > 0 ? "-" + s.max : "")
                    : Lang.t("Level unknown", "Level unbekannt")) + " · " + s.x + " " + s.y + " " + s.z;
            if (Game.playing()) {
                int distance = (int) Math.hypot(McUtils.player().getX() - s.x, McUtils.player().getZ() - s.z);
                meta += " · " + distance + Lang.t(" blocks away", " Blöcke entfernt");
            }
            cy = Ui.paragraph(g, font, meta, cx, cy, cw, Ui.CYAN) + 3;
            Ui.divider(g, cx, cy, cw);
            cy += 9;
            Ui.text(g, font, Lang.t("Why farm here", "Warum hier farmen"), cx, cy, Ui.GOLD);
            cy = Ui.paragraph(g, font, s.why(), cx, cy + 12, cw, Ui.TEXT) + 8;
            if (Game.playing()) {
                boolean marked = Spots.isMarked(s);
                int bx = cx;
                bx += Ui.button(g, font, frame, marked ? Lang.t("✔ Marked", "✔ Markiert")
                        : Lang.t("◎ Mark target", "◎ Als Ziel markieren"), bx, cy, !marked, () -> Spots.mark(s)) + 4;
                if (marked) bx += Ui.button(g, font, frame, Lang.t("Remove mark", "Markierung weg"), bx, cy, false,
                        Spots::unmark) + 4;
                if (s.kind.equals("own")) Ui.button(g, font, frame, Lang.t("Delete", "Löschen"), bx, cy, false, () -> {
                    Spots.remove(s);
                    spot = null;
                });
                cy += 20;
            }
        }
        String packs = Lang.t("Waypoint packs", "Wegpunkt-Pakete");
        Ui.button(g, font, frame, packs, width - 24 - font.width(packs), height - 34, false, () -> McUtils.setScreen(new MarkScreen(this)));
        if (Game.playing()) {
            Ui.button(g, font, frame, Lang.t("+ Save where I stand", "+ Hier als Spot merken"), cx, height - 34, false,
                    () -> {
                        Spots.addHere();
                        kind = KINDS.length - 1;
                        listScroll = 0;
                    });
        }
    }

    /** Futter-Erinnerung fürs Reittier: links die Wiki-Tabelle, rechts Rechner und Erinnerung. */
    private void drawMount(GuiGraphicsExtractor g) {
        Store.State st = Store.state;
        int y0 = 70;
        Ui.text(g, font, Lang.t("Avg limit", "Ø-Limit"), 14, y0, Ui.MUTED);
        Ui.text(g, font, Lang.t("Mat.", "Mat."), leftW - 82, y0, Ui.MUTED);
        Ui.text(g, font, "Kibble", leftW - 44, y0, Ui.MUTED);
        y0 += 13;
        for (int avg = Mount.MIN_AVG; avg <= Mount.MAX_AVG && y0 + 13 < height - 14; avg++, y0 += 14) {
            int a = avg;
            boolean chosen = st.mountAvg == avg;
            Ui.row(g, 10, y0, leftW - 14, 13, Ui.EDGE, chosen, frame.hover(10, y0, leftW - 14, 13));
            String label = (avg == Mount.MAX_AVG ? "20+" : String.valueOf(avg)) + (Mount.estimated(avg) ? " ~" : "");
            Ui.text(g, font, label, 15, y0 + 3, Ui.GOLD);
            Ui.text(g, font, Mount.brief(Mount.minutes(avg, false)), leftW - 82, y0 + 3, Ui.TEXT);
            Ui.text(g, font, Mount.brief(Mount.minutes(avg, true)), leftW - 44, y0 + 3, Ui.TEXT);
            frame.click(10, y0, leftW - 14, 13, () -> {
                st.mountAvg = a;
                Store.changed();
            });
        }

        int x = leftW + 8;
        int w = width - leftW - 14;
        Ui.panel(g, x, 38, w, height - 50);
        int cx = x + 8;
        int cw = w - 16;
        int cy = 46;
        Ui.big(g, font, Lang.t("Mount feeder", "Reittier-Futter"), cx, cy, 1.4f, Ui.GOLD);
        cy += 17;
        int mx = cx + Ui.button(g, font, frame, Lang.t("My mounts and feeding plan", "Meine Reittiere und Futterplan"), cx, cy, true,
                () -> McUtils.setScreen(new MountScreen(this, MountScreen.VALUES))) + 4;
        Ui.button(g, font, frame, Lang.t("Time Trials", "Zeitrennen"), mx, cy, false,
                () -> McUtils.setScreen(new MountScreen(this, MountScreen.TRIALS)));
        cy += 21;
        cy = Ui.paragraph(g, font, Lang.t("Fill the Feeder in your Enclosure, then start the reminder here. "
                        + "WynnPath tells you in chat when the feeder should be empty. It only counts time and "
                        + "touches nothing in the game.",
                "Füll den Futtertrog (Feeder) im Gehege, dann starte hier die Erinnerung. WynnPath sagt dir im "
                        + "Chat, wann der Trog leer sein sollte. Es zählt nur die Zeit und fasst im Spiel nichts an."),
                cx, cy, cw, Ui.TEXT) + 6;
        Ui.divider(g, cx, cy, cw);
        cy += 8;

        int bx = cx;
        Ui.text(g, font, Lang.t("Average limit: ", "Durchschnitts-Limit: "), bx, cy + 4, Ui.MUTED);
        bx += font.width(Lang.t("Average limit: ", "Durchschnitts-Limit: ")) + 2;
        bx += Ui.button(g, font, frame, "◀", bx, cy, false, () -> {
            st.mountAvg = Math.max(Mount.MIN_AVG, st.mountAvg - 1);
            Store.changed();
        }) + 3;
        String avgText = st.mountAvg >= Mount.MAX_AVG ? "20+" : String.valueOf(st.mountAvg);
        Ui.text(g, font, avgText, bx + 2, cy + 4, Ui.GOLD);
        bx += font.width("20+") + 6;
        Ui.button(g, font, frame, "▶", bx, cy, false, () -> {
            st.mountAvg = Math.min(Mount.MAX_AVG, st.mountAvg + 1);
            Store.changed();
        });
        Stable.Own own = Stable.main();
        if (own != null) {
            int real = Math.max(Mount.MIN_AVG, Math.min(Mount.MAX_AVG, own.average()));
            Ui.button(g, font, frame, Ui.cut(font, own.name + ": " + real, cw / 2), bx + 24, cy, st.mountAvg == real, () -> {
                st.mountAvg = real;
                Store.changed();
            });
        }
        cy += 18;

        bx = cx;
        Ui.text(g, font, Lang.t("Food: ", "Futter: "), bx, cy + 4, Ui.MUTED);
        bx += font.width(Lang.t("Food: ", "Futter: ")) + 2;
        bx += Ui.button(g, font, frame, Lang.t("Material", "Material"), bx, cy, !st.mountKibble, () -> {
            st.mountKibble = false;
            Store.changed();
        }) + 3;
        Ui.button(g, font, frame, "Hearty Kibble", bx, cy, st.mountKibble, () -> {
            st.mountKibble = true;
            Store.changed();
        });
        cy += 18;

        bx = cx;
        Ui.text(g, font, Lang.t("Food in the feeder: ", "Futter im Trog: "), bx, cy + 4, Ui.MUTED);
        bx += font.width(Lang.t("Food in the feeder: ", "Futter im Trog: ")) + 2;
        bx += Ui.button(g, font, frame, "◀", bx, cy, false, () -> {
            st.mountItems = Math.max(1, st.mountItems - 1);
            Store.changed();
        }) + 3;
        Ui.text(g, font, String.valueOf(st.mountItems), bx + 2, cy + 4, Ui.GOLD);
        bx += font.width("7") + 6;
        Ui.button(g, font, frame, "▶", bx, cy, false, () -> {
            st.mountItems = Math.min(Mount.MAX_QUEUE, st.mountItems + 1);
            Store.changed();
        });
        cy += 20;

        int each = Mount.minutes(st.mountAvg, st.mountKibble);
        String sum = Lang.t("Per food: ", "Je Futter: ") + Mount.duration(each) + " · "
                + Lang.t("Total: ", "Gesamt: ") + Mount.duration((long) each * st.mountItems)
                + (Mount.estimated(st.mountAvg) ? Lang.t(" (estimated)", " (geschätzt)") : "");
        cy = Ui.paragraph(g, font, sum, cx, cy, cw, Ui.CYAN) + 6;

        long left = Mount.remaining();
        if (left >= 0) {
            Ui.text(g, font, Lang.t("Reminder in: ", "Erinnerung in: ") + Mount.duration(left), cx, cy + 4, Ui.GREEN);
            Ui.button(g, font, frame, Lang.t("Stop", "Stoppen"),
                    cx + font.width(Lang.t("Reminder in: ", "Erinnerung in: ") + Mount.duration(left)) + 8, cy, false,
                    Mount::stop);
        } else {
            Ui.button(g, font, frame, Lang.t("▶ Start reminder (feeder just filled)",
                    "▶ Erinnerung starten (Trog gerade gefüllt)"), cx, cy, true, Mount::start);
        }
        cy += 24;
        Ui.divider(g, cx, cy, cw);
        cy += 8;
        Ui.text(g, font, Lang.t("Good to know", "Gut zu wissen"), cx, cy, Ui.GOLD);
        cy = Ui.paragraph(g, font, Lang.t("Average limit = the 8 stat limits added up, divided by 8, rounded up "
                        + "(saddle tooltip in the Enclosure). Increased Appetite powerups shorten each feeding by "
                        + "5/10/15 min; that is not counted here. Energy drains while riding; at 0 the mount is a bit "
                        + "slower and cannot level from powerups. Feeding restores Energy. Whether the feeder keeps "
                        + "going while you are offline is not confirmed; WynnPath counts real time. Source: Wynncraft "
                        + "Wiki, Dec 2026.",
                "Durchschnitts-Limit = die 8 Werte-Limits zusammengezählt, durch 8, aufgerundet (Sattel-Tooltip im "
                        + "Gehege). Increased-Appetite-Powerups kürzen jedes Futter um 5/10/15 min; das ist hier nicht "
                        + "eingerechnet. Energie sinkt beim Reiten; bei 0 ist das Reittier etwas langsamer und levelt "
                        + "nicht mehr über Powerups. Füttern füllt Energie auf. Ob der Trog offline weiterläuft, ist "
                        + "nicht belegt; WynnPath zählt die echte Zeit. Quelle: Wynncraft-Wiki, Dez. 2026."),
                cx, cy + 12, cw, Ui.MUTED);
    }

    private void setKind(int value) {
        kind = Math.floorMod(value, KINDS.length);
        listScroll = 0;
        spot = null;
        rebuildWidgets();
    }

    // ------------------------------------------------------------- Einstellungen

    // ------------------------------------------------------------- Lager (Lagerbuch + Haltbarkeit)

    private void drawStorage(GuiGraphicsExtractor g) {
        Ui.panel(g, 6, 38, leftW - 6, height - 50);
        Ui.text(g, font, Lang.t("Storage book", "Lagerbuch"), 12, 48, Ui.GOLD);
        Ui.text(g, font, Lang.t("Pages remembered: ", "Gemerkte Seiten: ") + Storage.pages(), 12, 86, Ui.MUTED);
        List<Storage.Hit> hits = memo("store|" + storeQuery + "|" + Store.state.storage.size(), 500,
                () -> Storage.search(storeQuery));
        int y0 = 100;
        int rows = Math.max(1, (height - 16 - y0) / 14);
        listScroll = Math.max(0, Math.min(listScroll, hits.size() - rows));
        for (int i = listScroll; i < hits.size() && i < listScroll + rows; i++) {
            Storage.Hit h = hits.get(i);
            int y = y0 + (i - listScroll) * 14;
            Ui.row(g, 10, y, leftW - 14, 13, Ui.EDGE, false, frame.hover(10, y, leftW - 14, 13));
            Ui.text(g, font, Ui.cut(font, h.name(), leftW - 50), 14, y + 3, Ui.TEXT);
            String n = "×" + h.count();
            Ui.text(g, font, n, leftW - 8 - font.width(n), y + 3, Ui.GOLD);
            if (frame.hover(10, y, leftW - 14, 13)) {
                frame.tooltip(font, List.of("§e" + h.name() + " §7×" + h.count(), "§b" + h.place(),
                        "§7" + Lang.t("seen ", "gesehen ") + Ui.age(h.seen())));
            }
        }
        if (!storeQuery.isBlank() && hits.isEmpty()) {
            Ui.paragraph(g, font, Lang.t("Not found. Open the storage pages once so WynnPath can remember them.",
                    "Nicht gefunden. Öffne die Lagerseiten einmal, dann merkt WynnPath sie sich."), 12, y0, leftW - 20,
                    Ui.MUTED);
        }

        int x = leftW + 8;
        int w = width - leftW - 14;
        Ui.panel(g, x, 38, w, height - 50);
        int cx = x + 8;
        int cw = w - 16;
        int cy = 46;
        Ui.big(g, font, Lang.t("Where is my item?", "Wo liegt mein Item?"), cx, cy, 1.4f, Ui.GOLD);
        cy += 17;
        cy = Ui.paragraph(g, font, Lang.t("Every bank, block bank, bookshelf and misc bucket page you open is "
                        + "remembered. Search on the left: you see the page an item is on. WynnPath only reads the page "
                        + "you have open; it never clicks or turns pages for you.",
                "Jede Seite von Bank, Block-Bank, Bücherregal und Sammelbeutel, die du öffnest, wird gemerkt. Links "
                        + "suchen: du siehst, auf welcher Seite ein Item liegt. WynnPath liest nur die Seite, die du "
                        + "offen hast; es klickt und blättert nie für dich."), cx, cy, cw, Ui.TEXT) + 6;
        toggleAt(g, cx, cy, Lang.t("Bank overview next to the open bank", "Bank-Übersicht neben der offenen Bank"),
                Store.state.bankView, () -> Store.state.bankView = !Store.state.bankView);
        cy += 20;
        int vault = Ui.button(g, font, frame, Lang.t("Look at all pages", "Alle Seiten ansehen"), cx, cy, true, () -> McUtils.setScreen(new VaultScreen(this))) + 4;
        Ui.button(g, font, frame, Lang.t("Forget all pages", "Alle Seiten vergessen"), cx + vault, cy, false, () -> {
            Storage.forget();
            memo.clear();
        });
        cy += 22;
        Ui.divider(g, cx, cy, cw);
        cy += 9;
        Ui.text(g, font, Lang.t("Durability", "Haltbarkeit"), cx, cy, Ui.GOLD);
        cy += 13;
        List<Wear.Worn> worn = Wear.seen();
        if (worn.isEmpty()) {
            cy = Ui.paragraph(g, font, Lang.t("Nothing you wear or hold shows durability right now.",
                    "Gerade zeigt nichts, was du trägst oder hältst, eine Haltbarkeit."), cx, cy, cw, Ui.MUTED) + 4;
        }
        for (Wear.Worn item : worn) {
            int color = item.percent() <= Store.state.durabilityAt ? Ui.RED : item.percent() <= 30 ? Ui.YELLOW : Ui.GREEN;
            Ui.text(g, font, Ui.cut(font, item.name(), cw - 90), cx, cy, Ui.TEXT);
            int bar = 60;
            int bx = cx + cw - bar;
            g.fill(bx, cy + 2, bx + bar, cy + 6, 0x40FFFFFF);
            g.fill(bx, cy + 2, bx + bar * Math.max(0, Math.min(100, item.percent())) / 100, cy + 6, color);
            Ui.text(g, font, item.percent() + "%", bx - 4 - font.width(item.percent() + "%"), cy, color);
            cy += 12;
        }
        cy += 4;
        toggleAt(g, cx, cy, Lang.t("Warn in chat below ", "Im Chat warnen unter ") + Store.state.durabilityAt + "%",
                Store.state.durability, () -> Store.state.durability = !Store.state.durability);
        int bx = cx + 40 + font.width(Lang.t("Warn in chat below ", "Im Chat warnen unter ") + "100%") + 8;
        bx += Ui.button(g, font, frame, "-", bx, cy, false, () -> {
            Store.state.durabilityAt = Math.max(5, Store.state.durabilityAt - 5);
            Store.changed();
        }) + 3;
        Ui.button(g, font, frame, "+", bx, cy, false, () -> {
            Store.state.durabilityAt = Math.min(50, Store.state.durabilityAt + 5);
            Store.changed();
        });
    }

    private void toggleAt(GuiGraphicsExtractor g, int x, int y, String label, boolean value, Runnable action) {
        int w = Ui.button(g, font, frame, value ? Lang.t("ON", "AN") : Lang.t("OFF", "AUS"), x, y, value, () -> {
            action.run();
            Store.changed();
        });
        Ui.text(g, font, label, x + Math.max(w, 34) + 6, y + 4, Ui.TEXT);
    }

    // ------------------------------------------------------------- Akten (offizielle Wynncraft-API)

    private void drawLookup(GuiGraphicsExtractor g) {
        scroll = Math.max(0, scroll);
        Ui.panel(g, 6, 38, leftW - 6, height - 50);
        int bx = 10;
        bx += Ui.button(g, font, frame, Lang.t("Player", "Spieler"), bx, 46, !lookupGuild && !lookupBoards,
                () -> mode(false, false)) + 3;
        bx += Ui.button(g, font, frame, Lang.t("Guild", "Gilde"), bx, 46, lookupGuild && !lookupBoards,
                () -> mode(true, false)) + 3;
        Ui.button(g, font, frame, Lang.t("Top", "Bestenliste"), bx, 46, lookupBoards, () -> mode(lookupGuild, true));
        int x = leftW + 8;
        int w = width - leftW - 14;
        if (lookupBoards) {
            drawBoardList(g);
            Ui.panel(g, x, 38, w, height - 50);
            g.enableScissor(x + 1, 39, x + w - 1, height - 13);
            frame.clip(39, height - 13);
            drawBoard(g, x + 8, 46 - scroll, w - 16);
            frame.noClip();
            g.disableScissor();
            return;
        }
        int by = 86;
        Ui.button(g, font, frame, Lang.t("◎ Look up", "◎ Nachschlagen"), 10, by, true,
                () -> lookUp(Store.state.lookup.trim(), lookupGuild));
        if (Game.playing() && !lookupGuild) {
            Ui.button(g, font, frame, Lang.t("Me", "Ich"), leftW - 30, by, false, () -> {
                Store.state.lookup = McUtils.player().getName().getString();
                rebuildWidgets();
            });
        }
        Ui.paragraph(g, font, Lang.t("Data from the official Wynncraft API. Only the name you type is sent. "
                        + "Players can hide parts of their stats.",
                "Daten aus der offiziellen Wynncraft-API. Gesendet wird nur der eingegebene Name. Spieler können "
                        + "Teile ihrer Werte verbergen."), 12, by + 22, leftW - 22, Ui.MUTED);

        Ui.panel(g, x, 38, w, height - 50);
        int cx = x + 8;
        int cw = w - 16;
        int cy = 46;
        if (lookupShown.isEmpty()) {
            Ui.big(g, font, Lang.t("Records", "Akten"), cx, cy, 1.4f, Ui.GOLD);
            Ui.paragraph(g, font, Lang.t("Type a player or guild on the left and press Look up.",
                    "Links Spieler oder Gilde eintippen und Nachschlagen drücken."), cx, cy + 18, cw, Ui.TEXT);
            return;
        }
        g.enableScissor(x + 1, 39, x + w - 1, height - 13);
        frame.clip(39, height - 13);
        int end = lookupGuild ? drawGuild(g, cx, cy - scroll, cw) : drawPlayer(g, cx, cy - scroll, cw);
        scroll = Math.max(0, Math.min(scroll, end + scroll - (height - 20)));
        frame.noClip();
        g.disableScissor();
    }

    private void mode(boolean guild, boolean boards) {
        lookupGuild = guild;
        lookupBoards = boards;
        scroll = 0;
        listScroll = 0;
        rebuildWidgets();
    }

    /** Spieler oder Gilde nachschlagen (auch aus einer Bestenliste heraus). */
    private void lookUp(String name, boolean guild) {
        if (name.isEmpty()) return;
        Store.state.lookup = name;
        Store.changed();
        lookupShown = name;
        openChar = "";
        scroll = 0;
        if (guild) {
            Lookup.get(name.length() <= 4 ? Lookup.Kind.GUILD_PREFIX : Lookup.Kind.GUILD, name);
        } else {
            Lookup.get(Lookup.Kind.PLAYER, name);
            Lookup.get(Lookup.Kind.CHARACTERS, name);
        }
        if (lookupBoards || lookupGuild != guild) mode(guild, false);
    }

    /** Linke Spalte im Bestenlisten-Modus: Auswahl der Liste. */
    private void drawBoardList(GuiGraphicsExtractor g) {
        int y0 = 66;
        int rows = Math.max(1, (height - 16 - y0) / 14);
        listScroll = Math.max(0, Math.min(listScroll, BOARDS.length - rows));
        for (int i = listScroll; i < BOARDS.length && i < listScroll + rows; i++) {
            int y = y0 + (i - listScroll) * 14;
            int index = i;
            boolean hover = frame.hover(10, y, leftW - 14, 13);
            Ui.row(g, 10, y, leftW - 14, 13, Ui.EDGE, board == i, hover);
            Ui.text(g, font, Ui.cut(font, Lang.t(BOARDS[i][1], BOARDS[i][2]), leftW - 24), 14, y + 3,
                    board == i ? Ui.GOLD : Ui.TEXT);
            frame.click(10, y, leftW - 14, 13, () -> {
                board = index;
                scroll = 0;
            });
        }
    }

    /** Rechte Seite: die ersten 50 Plätze der gewählten Liste. Klick auf einen Namen öffnet seine Akte. */
    private void drawBoard(GuiGraphicsExtractor g, int cx, int cy, int cw) {
        boolean seasons = BOARDS[board][0].equals("guildSeason");
        boolean guilds = BOARDS[board][0].startsWith("guild") || BOARDS[board][0].endsWith("SrGuilds");
        Lookup.Result types = seasons ? Lookup.get(Lookup.Kind.BOARD_TYPES, "types") : null;
        int newest = seasons ? Lookup.newestSeason(types.data()) : 0;
        int shownSeason = season > 0 && season <= newest ? season : newest;
        String type = BOARDS[board][0] + (seasons ? String.valueOf(shownSeason) : "");
        Ui.big(g, font, Lang.t(BOARDS[board][1], BOARDS[board][2]) + (seasons && newest > 0 ? " " + shownSeason : ""), cx, cy,
                1.4f, Ui.GOLD);
        if (seasons && newest > 0) {
            Ui.button(g, font, frame, "+", cx + cw - 20, cy, false, () -> pickSeason(Math.min(newest, shownSeason + 1)));
            Ui.button(g, font, frame, "-", cx + cw - 42, cy, false, () -> pickSeason(Math.max(1, shownSeason - 1)));
        }
        Ui.text(g, font, Lang.t("Official Wynncraft API · updates every 10 minutes",
                "Offizielle Wynncraft-API · alle 10 Minuten neu"), cx, cy + 16, Ui.MUTED);
        cy += 30;
        if (seasons && newest == 0) {
            if (status(g, types, cx, cy, cw)) Ui.text(g, font, Lang.t("No season found.", "Keine Saison gefunden."), cx, cy, Ui.MUTED);
            return;
        }
        Lookup.Result r = Lookup.get(Lookup.Kind.BOARD, type);
        if (!status(g, r, cx, cy, cw)) return;
        List<java.util.Map.Entry<Integer, com.google.gson.JsonObject>> rows = new ArrayList<>();
        r.data().entrySet().forEach(e -> {
            if (e.getValue().isJsonObject()) {
                try {
                    rows.add(java.util.Map.entry(Integer.parseInt(e.getKey()), e.getValue().getAsJsonObject()));
                } catch (NumberFormatException ignored) {
                    // kein Platz
                }
            }
        });
        rows.sort(java.util.Map.Entry.comparingByKey());
        scroll = Math.max(0, Math.min(scroll, 30 + rows.size() * 14 + 8 - (height - 13 - 46)));
        String self = Game.playing() ? McUtils.player().getName().getString() : "";
        for (var row : rows) {
            int place = row.getKey();
            com.google.gson.JsonObject e = row.getValue();
            String name = Lookup.str(e, "name");
            boolean hidden = Lookup.bool(e, "restricted") || name == null;
            String shownName = hidden ? Lang.t("(hidden)", "(versteckt)") : name;
            String prefix = Lookup.str(e, "prefix");
            if (guilds && prefix != null) shownName += " [" + prefix + "]";
            long score = Lookup.num(e, "score");
            if (score < 0) score = Lookup.num(e, type.equals("guildTerritories") ? "territories"
                    : type.equals("guildWars") ? "wars" : "level");
            boolean me = !hidden && name.equalsIgnoreCase(self);
            boolean hover = !hidden && frame.hover(cx, cy, cw, 13);
            Ui.row(g, cx, cy, cw, 13, place <= 3 ? Ui.GOLD : Ui.EDGE, me, hover);
            Ui.text(g, font, String.valueOf(place), cx + 4, cy + 3, place <= 3 ? Ui.GOLD : Ui.MUTED);
            String cls = Lookup.str(e, "characterType");
            String label = shownName + (cls != null ? " · " + cls.charAt(0) + cls.substring(1).toLowerCase(Locale.ROOT) : "");
            Ui.text(g, font, Ui.cut(font, label, cw - 110), cx + 26, cy + 3, hidden ? Ui.MUTED : Ui.TEXT);
            String value = Lookup.count(score);
            long before = Lookup.num(e, "previousRanking");
            String move = before <= 0 || before == place ? "" : before > place ? " ▲" + (before - place) : " ▼" + (place - before);
            Ui.text(g, font, value, cx + cw - 40 - font.width(value), cy + 3, Ui.GOLD);
            if (!move.isEmpty()) Ui.text(g, font, move, cx + cw - 36, cy + 3, before > place ? Ui.GREEN : Ui.RED);
            if (!hidden) {
                String target = name;
                frame.click(cx, cy, cw, 13, () -> lookUp(target, guilds));
            }
            cy += 14;
        }
    }

    private void pickSeason(int number) {
        season = number;
        scroll = 0;
    }

    /** Lesbarer Name einer Bestenliste; unbekannte bleiben, wie die API sie nennt. */
    private static String boardName(String type) {
        for (String[] b : BOARDS) if (b[0].equals(type)) return Lang.t(b[1], b[2]);
        if (type.endsWith("SrGPlayers")) {
            String solo = boardName(type.replace("SrGPlayers", "SrPlayers"));
            return solo + Lang.t(" (guild raids)", " (Gilden-Raids)");
        }
        return type;
    }

    /** Aufklappbare Überschrift; wahr = offen. */
    private boolean section(GuiGraphicsExtractor g, String key, String title, String value, int x, int y, int w) {
        boolean open = SECTIONS.contains(key);
        Ui.row(g, x, y, w, 13, Ui.GOLD, false, frame.hover(x, y, w, 13));
        Ui.text(g, font, (open ? "▾ " : "▸ ") + title, x + 5, y + 3, Ui.GOLD);
        Ui.text(g, font, value, x + w - 4 - font.width(value), y + 3, Ui.TEXT);
        frame.click(x, y, w, 13, () -> {
            if (!SECTIONS.remove(key)) SECTIONS.add(key);
        });
        return open;
    }

    /** Namen mit Zahl in zwei Spalten, lange Namen gekürzt. */
    private int counts(GuiGraphicsExtractor g, List<Map.Entry<String, Long>> list, int x, int y, int w) {
        int col = w / 2;
        for (int i = 0; i < list.size(); i++) {
            String n = Lookup.count(list.get(i).getValue());
            int rx = x + i % 2 * col;
            int ry = y + i / 2 * 11;
            Ui.text(g, font, Ui.cut(font, list.get(i).getKey(), col - 14 - font.width(n)), rx, ry, Ui.MUTED);
            Ui.text(g, font, n, rx + col - 8 - font.width(n), ry, Ui.TEXT);
        }
        return y + (list.size() + 1) / 2 * 11;
    }

    /** Dungeons einzeln: normale, darunter die verdorbenen mit eigener Summe. */
    private int dungeons(GuiGraphicsExtractor g, com.google.gson.JsonObject dungeons, int x, int y, int w) {
        y = counts(g, Lookup.list(dungeons, false), x, y, w);
        List<Map.Entry<String, Long>> dark = Lookup.list(dungeons, true);
        if (dark.isEmpty()) return y;
        long sum = dark.stream().mapToLong(Map.Entry::getValue).sum();
        Ui.text(g, font, Lang.t("Corrupted: ", "Verdorben: ") + Lookup.count(sum), x, y + 2, 0xFFD08CFF);
        List<Map.Entry<String, Long>> names = dark.stream()
                .map(e -> Map.entry(e.getKey().substring("Corrupted ".length()), e.getValue())).toList();
        return counts(g, names, x, y + 13, w);
    }

    /** Knopf zur offiziellen Statistik-Seite; Minecraft fragt vor dem Öffnen nach. */
    private void webButton(GuiGraphicsExtractor g, String kind, String name, int right, int y) {
        String label = Lang.t("In browser", "Im Browser");
        Ui.button(g, font, frame, label, right - font.width(label) - 14, y, false, () -> ConfirmLinkScreen.confirmLinkNow(this,
                URI.create("https://wynncraft.com/stats/" + kind + "/" + java.net.URLEncoder.encode(name,
                        java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20"))));
    }

    private Lookup.Result shown(Lookup.Kind kind) {
        return Lookup.peek(kind, lookupShown);
    }

    /** Kopf-Zeile „Wert: Zahl“ in zwei Spalten. */
    private int stats(GuiGraphicsExtractor g, int x, int y, int w, String[][] rows) {
        int col = w / 2;
        for (int i = 0; i < rows.length; i++) {
            int rx = x + (i % 2) * col;
            int ry = y + (i / 2) * 12;
            Ui.text(g, font, rows[i][0], rx, ry, Ui.MUTED);
            Ui.text(g, font, rows[i][1], rx + col - 8 - font.width(rows[i][1]), ry, Ui.TEXT);
        }
        return y + (rows.length + 1) / 2 * 12;
    }

    private boolean status(GuiGraphicsExtractor g, Lookup.Result r, int x, int y, int w) {
        if (r == null || r.loading()) {
            Ui.text(g, font, Lang.t("Loading...", "Lädt..."), x, y, Ui.MUTED);
            return false;
        }
        if (r.error() != null) {
            Ui.paragraph(g, font, r.error(), x, y, w, Ui.RED);
            return false;
        }
        return true;
    }

    /** Zeichnet die Akte und gibt zurück, wo sie unten endet. */
    /**
     * Figur von vorn aus dem Skin, 32×64. Nur bei Spielern, deren Skin das Spiel gerade ohnehin geladen hat (man selbst
     * und Spieler auf derselben Welt); für andere fragt WynnPath keinen Skin-Dienst ab.
     */
    private boolean drawFigure(GuiGraphicsExtractor g, String name, int x, int y) {
        var online = McUtils.mc().getConnection();
        if (online == null) return false;
        var info = online.getPlayerInfoIgnoreCase(name);
        if (info == null) return false;
        var skin = info.getSkin();
        var id = skin.body().texturePath();
        int arm = skin.model() == net.minecraft.world.entity.player.PlayerModelType.SLIM ? 3 : 4;
        // je Teil: Ziel x, y, Breite, Höhe, Stelle im Skin; danach dieselbe Stelle der äußeren Schicht
        int[][] parts = {{4, 0, 8, 8, 8, 8, 40, 8}, {4, 8, 8, 12, 20, 20, 20, 36}, {4 - arm, 8, arm, 12, 44, 20, 44, 36},
                {12, 8, arm, 12, 36, 52, 52, 52}, {4, 20, 4, 12, 4, 20, 4, 36}, {8, 20, 4, 12, 20, 52, 4, 52}};
        for (int layer = 0; layer < 2; layer++) {
            for (int[] p : parts) {
                g.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, id, x + p[0] * 2, y + p[1] * 2, p[4 + layer * 2], p[5 + layer * 2],
                        p[2] * 2, p[3] * 2, p[2], p[3], 64, 64);
            }
        }
        return true;
    }

    private int drawPlayer(GuiGraphicsExtractor g, int cx, int cy, int cw) {
        Lookup.Result r = shown(Lookup.Kind.PLAYER);
        if (!status(g, r, cx, cy, cw)) return cy + 12;
        com.google.gson.JsonObject p = r.data();
        String name = Lookup.str(p, "username");
        int figure = cy;
        int left = cx;
        int whole = cw;
        boolean seen = drawFigure(g, name == null ? lookupShown : name, cx, cy);
        if (seen) {
            cx += 42;
            cw -= 42;
        }
        Ui.big(g, font, name == null ? lookupShown : name, cx, cy, 1.5f, Ui.GOLD);
        String rank = Lookup.str(p, "supportRank");
        if (rank == null) rank = Lookup.str(p, "rank");
        if (rank != null) {
            String label = rank.toUpperCase(Locale.ROOT);
            Ui.text(g, font, label, cx + cw - font.width(label), cy + 3, Ui.CYAN);
        }
        cy += 20;
        boolean online = Lookup.bool(p, "online");
        String server = Lookup.str(p, "server");
        webButton(g, "player", name == null ? lookupShown : name, cx + cw, cy);
        Ui.text(g, font, online ? "● " + Lang.t("Online", "Online") + (server != null ? " · " + server : "")
                : "○ " + Lang.t("Offline", "Offline"), cx, cy, online ? Ui.GREEN : Ui.MUTED);
        cy += 12;
        com.google.gson.JsonObject guild = Lookup.obj(p, "guild");
        if (guild != null) {
            String gr = Lookup.str(guild, "rank");
            Ui.text(g, font, Lang.t("Guild: ", "Gilde: ") + Lookup.str(guild, "name") + " [" + Lookup.str(guild, "prefix")
                    + "]" + (gr != null ? " · " + gr.toLowerCase(Locale.ROOT) : ""), cx, cy, Ui.TEXT);
            cy += 12;
        }
        if (seen) cy = Math.max(cy, figure + 66);
        cx = left;
        cw = whole;
        cy += 4;
        Ui.divider(g, cx, cy, cw);
        cy += 8;
        com.google.gson.JsonObject d = Lookup.obj(p, "globalData");
        long hours = Lookup.num(p, "playtime");
        com.google.gson.JsonObject pvp = Lookup.obj(d, "pvp");
        com.google.gson.JsonObject dungeons = Lookup.obj(d, "dungeons");
        com.google.gson.JsonObject raids = Lookup.obj(d, "raids");
        cy = stats(g, cx, cy, cw, new String[][]{
                {Lang.t("First join", "Erster Login"), Lookup.date(Lookup.str(p, "firstJoin"))},
                {Lang.t("Last seen", "Zuletzt da"), Lookup.date(Lookup.str(p, "lastJoin"))},
                {Lang.t("Playtime", "Spielzeit"), hours < 0 ? Lang.t("hidden", "versteckt") : Lookup.count(hours) + " h"},
                {Lang.t("Total level", "Gesamtlevel"), Lookup.count(Lookup.num(d, "totalLevel"))},
                {Lang.t("Quests", "Quests"), Lookup.count(Lookup.num(d, "completedQuests"))},
                {Lang.t("Mobs killed", "Mobs besiegt"), Lookup.count(Lookup.num(d, "mobsKilled"))},
                {Lang.t("Chests found", "Truhen gefunden"), Lookup.count(Lookup.num(d, "chestsFound"))},
                {Lang.t("Dungeons", "Dungeons"), Lookup.count(Lookup.num(dungeons, "total"))},
                {"Raids", Lookup.count(Lookup.num(raids, "total"))},
                {Lang.t("Lootruns", "Lootruns"), Lookup.count(Lookup.num(d, "lootruns"))},
                {Lang.t("World events", "Welt-Events"), Lookup.count(Lookup.num(d, "worldEvents"))},
                {Lang.t("Wars", "Kriege"), Lookup.count(Lookup.num(d, "wars"))},
                {"PvP", pvp == null ? Lang.t("hidden", "versteckt")
                        : Lookup.count(Lookup.num(pvp, "kills")) + " / " + Lookup.count(Lookup.num(pvp, "deaths"))},
                {Lang.t("Caves", "Höhlen"), Lookup.count(Lookup.num(d, "caves"))}});
        cy += 6;
        if (Lookup.obj(raids, "list") != null) {
            boolean open = section(g, "raids", Lang.t("Raids one by one", "Raids einzeln"), Lookup.count(Lookup.num(raids, "total")),
                    cx, cy, cw);
            cy += 15;
            if (open) {
                cy = counts(g, Lookup.list(raids, null), cx + 6, cy, cw - 6);
                com.google.gson.JsonObject own = Lookup.obj(d, "guildRaids");
                Ui.text(g, font, Lang.t("Guild raids: ", "Gilden-Raids: ") + Lookup.count(Lookup.num(own, "total")),
                        cx + 6, cy + 2, Ui.CYAN);
                cy = counts(g, Lookup.list(own, null), cx + 6, cy + 13, cw - 6) + 4;
            }
        }
        if (Lookup.obj(dungeons, "list") != null) {
            boolean open = section(g, "dungeons", Lang.t("Dungeons one by one", "Dungeons einzeln"),
                    Lookup.count(Lookup.num(dungeons, "total")), cx, cy, cw);
            cy += 15;
            if (open) cy = dungeons(g, dungeons, cx + 6, cy, cw - 6) + 4;
        }
        com.google.gson.JsonObject places = Lookup.obj(p, "ranking");
        if (places != null && places.size() > 0) {
            boolean open = section(g, "ranking", Lang.t("Places in the leaderboards", "Plätze in den Bestenlisten"),
                    String.valueOf(places.size()), cx, cy, cw);
            cy += 15;
            if (open) cy = places(g, places, Lookup.obj(p, "previousRanking"), cx + 6, cy, cw - 6) + 4;
        }
        Ui.divider(g, cx, cy, cw);
        cy += 8;
        Ui.text(g, font, Lang.t("Characters", "Charaktere"), cx, cy, Ui.GOLD);
        cy += 13;
        Lookup.Result chars = shown(Lookup.Kind.CHARACTERS);
        if (!status(g, chars, cx, cy, cw)) return cy + 12;
        List<java.util.Map.Entry<String, com.google.gson.JsonObject>> list = new ArrayList<>();
        chars.data().entrySet().forEach(e -> {
            if (e.getValue().isJsonObject()) list.add(java.util.Map.entry(e.getKey(), e.getValue().getAsJsonObject()));
        });
        list.sort(Comparator.comparingLong(e -> -Lookup.num(e.getValue(), "level")));
        for (var entry : list) {
            com.google.gson.JsonObject c = entry.getValue();
            String id = entry.getKey();
            String type = Lookup.str(c, "type");
            String cls = type == null ? "?" : type.charAt(0) + type.substring(1).toLowerCase(Locale.ROOT);
            String nick = Lookup.str(c, "nickname");
            boolean open = id.equals(openChar);
            Ui.row(g, cx, cy, cw, 13, Ui.EDGE, open, frame.hover(cx, cy, cw, 13));
            Ui.text(g, font, (open ? "▾ " : "▸ ") + cls + (nick != null ? " „" + nick + "“" : ""), cx + 4, cy + 3,
                    Ui.TEXT);
            String lv = "Lv " + Lookup.num(c, "level") + " · " + Lang.t("total ", "gesamt ") + Lookup.num(c, "totalLevel");
            Ui.text(g, font, lv, cx + cw - 4 - font.width(lv), cy + 3, Ui.GOLD);
            frame.click(cx, cy, cw, 13, () -> {
                openChar = open ? "" : id;
                if (!open) Lookup.get(Lookup.Kind.CHARACTER, lookupShown + "/" + id);
            });
            cy += 14;
            if (open) cy = drawCharacter(g, cx + 6, cy + 2, cw - 6, Lookup.peek(Lookup.Kind.CHARACTER,
                    lookupShown + "/" + id)) + 4;
        }
        return cy;
    }

    /** Plätze in den Bestenlisten, der beste zuerst, mit Veränderung zum letzten Stand. */
    private int places(GuiGraphicsExtractor g, com.google.gson.JsonObject now, com.google.gson.JsonObject before, int x, int y,
                       int w) {
        List<String> types = new ArrayList<>(now.keySet());
        types.sort(Comparator.comparingLong(t -> Lookup.num(now, t)));
        for (String type : types) {
            long place = Lookup.num(now, type);
            long old = Lookup.num(before, type);
            String move = old <= 0 || old == place ? "" : old > place ? "▲" + (old - place) : "▼" + (place - old);
            String text = "#" + Lookup.count(place);
            Ui.text(g, font, Ui.cut(font, boardName(type), w - 110), x, y, Ui.MUTED);
            Ui.text(g, font, text, x + w - 44 - font.width(text), y, place <= 100 ? Ui.GOLD : Ui.TEXT);
            if (!move.isEmpty()) Ui.text(g, font, move, x + w - 38, y, old > place ? Ui.GREEN : Ui.RED);
            y += 11;
        }
        return y;
    }

    /** Ein Charakter im Detail: Berufe, Skillpunkte, Dungeons, Raids, Quests (offizielle API). */
    private int drawCharacter(GuiGraphicsExtractor g, int cx, int cy, int cw, Lookup.Result r) {
        if (!status(g, r, cx, cy, cw)) return cy + 12;
        com.google.gson.JsonObject c = r.data();
        // Die API nennt verborgene Werte in removedStat; was trotzdem kommt, wird gezeigt
        if (c.has("removedStat") && c.get("removedStat").isJsonArray() && !c.getAsJsonArray("removedStat").isEmpty()) {
            Ui.text(g, font, Lang.t("Some details are private.", "Manche Details sind privat."), cx, cy, Ui.MUTED);
            cy += 12;
        }
        com.google.gson.JsonObject dungeons = Lookup.obj(c, "dungeons");
        com.google.gson.JsonObject raids = Lookup.obj(c, "raids");
        int quests = c.has("quests") && c.get("quests").isJsonArray() ? c.getAsJsonArray("quests").size() : -1;
        double hours = c.has("playtime") && c.get("playtime").isJsonPrimitive() ? c.get("playtime").getAsDouble() : -1;
        cy = stats(g, cx, cy, cw, new String[][]{
                {Lang.t("Playtime", "Spielzeit"), hours < 0 ? Lang.t("hidden", "versteckt") : Lookup.count(Math.round(hours)) + " h"},
                {Lang.t("Quests", "Quests"), quests < 0 ? Lang.t("hidden", "versteckt") : String.valueOf(quests)},
                {Lang.t("Dungeons", "Dungeons"), Lookup.count(Lookup.num(dungeons, "total"))},
                {"Raids", Lookup.count(Lookup.num(raids, "total"))},
                {Lang.t("Deaths", "Tode"), Lookup.count(Lookup.num(c, "deaths"))},
                {Lang.t("Mobs killed", "Mobs besiegt"), Lookup.count(Lookup.num(c, "mobsKilled"))}});
        com.google.gson.JsonObject sp = Lookup.obj(c, "skillPoints");
        if (sp != null) {
            StringBuilder b = new StringBuilder(Lang.t("Skill points: ", "Skillpunkte: "));
            String[] keys = {"strength", "dexterity", "intelligence", "defence", "agility"};
            String[] names = Lang.de() ? Planner.SKILLS_DE : Planner.SKILLS;
            for (int i = 0; i < 5; i++) {
                long v = Lookup.num(sp, keys[i]);
                b.append(i > 0 ? " · " : "").append(names[i]).append(' ').append(v < 0 ? 0 : v);
            }
            Ui.text(g, font, Ui.cut(font, b.toString(), cw), cx, cy, Ui.CYAN);
            cy += 12;
        }
        String type = Lookup.str(c, "type");
        if (type != null && openChar != null && !openChar.isEmpty() && Data.trees.containsKey(Lookup.cls(type))) {
            String uuid = openChar;
            Ui.button(g, font, frame, Lang.t("Ability tree", "Ability-Baum"), cx, cy + 2, false,
                    () -> McUtils.setScreen(new TreeScreen(this, lookupShown, uuid, Lookup.cls(type),
                            (int) Math.max(1, Lookup.num(c, "level")))));
            cy += 21;
        }
        com.google.gson.JsonObject prof = Lookup.obj(c, "professions");
        if (prof != null) {
            Ui.text(g, font, Lang.t("Professions", "Berufe"), cx, cy, Ui.GOLD);
            cy += 11;
            List<String[]> rows = new ArrayList<>();
            for (var e : prof.entrySet()) {
                if (!e.getValue().isJsonObject()) continue;
                long lv = Lookup.num(e.getValue().getAsJsonObject(), "level");
                long part = Lookup.num(e.getValue().getAsJsonObject(), "xpPercent");
                String n = e.getKey();
                rows.add(new String[]{n.substring(0, 1).toUpperCase(Locale.ROOT) + n.substring(1),
                        lv < 0 ? "?" : lv + (part > 0 ? " §7+" + part + "%" : ""), String.valueOf(lv * 100 + Math.max(0, part))});
            }
            rows.sort(Comparator.comparing((String[] a) -> -parse(a[2])).thenComparing(a -> a[0]));
            cy = stats(g, cx, cy, cw, rows.toArray(new String[0][]));
        }
        if (Lookup.obj(raids, "list") != null) {
            Ui.text(g, font, "Raids", cx, cy + 2, Ui.GOLD);
            cy = counts(g, Lookup.list(raids, null), cx, cy + 13, cw);
        }
        if (Lookup.obj(dungeons, "list") != null) {
            Ui.text(g, font, "Dungeons", cx, cy + 2, Ui.GOLD);
            cy = dungeons(g, dungeons, cx, cy + 13, cw);
        }
        if (quests >= 0) {
            java.util.Set<String> done = new java.util.TreeSet<>();
            c.getAsJsonArray("quests").forEach(q -> {
                if (q.isJsonPrimitive()) done.add(q.getAsString());
            });
            java.util.Set<String> open = new java.util.TreeSet<>(MapScreen.questNames());
            open.removeAll(done);
            cy += 4;
            boolean show = section(g, "questsDone", Lang.t("Quests done", "Fertige Quests"), String.valueOf(done.size()), cx, cy, cw);
            cy += 15;
            if (show) cy = names(g, done, cx + 6, cy, cw - 6) + 4;
            show = section(g, "questsOpen", Lang.t("Still open", "Noch offen"), String.valueOf(open.size()), cx, cy, cw);
            cy += 15;
            if (show) {
                cy = Ui.paragraph(g, font, Lang.t("From the official map and the wiki; very new or removed quests can be wrong here.",
                        "Aus der offiziellen Karte und dem Wiki; ganz neue oder entfernte Quests können hier falsch stehen."), cx + 6, cy, cw - 6, Ui.MUTED);
                cy = names(g, open, cx + 6, cy + 2, cw - 6) + 4;
            }
        }
        return cy;
    }

    private int names(GuiGraphicsExtractor g, java.util.Collection<String> names, int x, int y, int w) {
        int col = w / 2;
        int i = 0;
        for (String n : names) {
            int ry = y + i / 2 * 11;
            // Lange Listen: nur zeichnen, was im Fenster liegt
            if (ry > 28 && ry < height) Ui.text(g, font, Ui.cut(font, n, col - 8), x + i % 2 * col, ry, Ui.TEXT);
            i++;
        }
        return y + (names.size() + 1) / 2 * 11;
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Zeichnet die Gilden-Akte und gibt zurück, wo sie unten endet. */
    private int drawGuild(GuiGraphicsExtractor g, int cx, int cy, int cw) {
        Lookup.Result r = shown(lookupShown.length() <= 4 ? Lookup.Kind.GUILD_PREFIX : Lookup.Kind.GUILD);
        if (!status(g, r, cx, cy, cw)) return cy + 12;
        com.google.gson.JsonObject guild = r.data();
        Ui.big(g, font, Lookup.str(guild, "name") + " [" + Lookup.str(guild, "prefix") + "]", cx, cy, 1.5f, Ui.GOLD);
        if (cw > 240 && Season.banner(g, guild, cx + cw - 34, cy, 64)) cw -= 40;
        cy += 20;
        com.google.gson.JsonObject members = Lookup.obj(guild, "members");
        cy = stats(g, cx, cy, cw, new String[][]{
                {"Level", Lookup.num(guild, "level") + " (" + Lookup.num(guild, "xpPercent") + "%)"},
                {Lang.t("Founded", "Gegründet"), Lookup.date(Lookup.str(guild, "created"))},
                {Lang.t("Members", "Mitglieder"), Lookup.count(Lookup.num(members, "total"))},
                {Lang.t("Online now", "Jetzt online"), Lookup.count(Lookup.num(guild, "online"))},
                {Lang.t("Territories", "Gebiete"), Lookup.count(Lookup.num(guild, "territories"))},
                {Lang.t("Wars", "Kriege"), Lookup.count(Lookup.num(guild, "wars"))},
                {"Raids", Lookup.count(Lookup.num(guild, "raids"))}});
        cy += 4;
        int bx = cx;
        for (int i = 0; i < MEMBER_SORT.length; i++) {
            int n = i;
            bx += Ui.button(g, font, frame, Lang.t(MEMBER_SORT[i][0], MEMBER_SORT[i][1]), bx, cy, memberSort == i,
                    () -> memberSort = n) + 3;
        }
        String full = Lookup.str(guild, "name");
        if (full != null) webButton(g, "guild", full, cx + cw, cy);
        cy += 20;
        if (memberSort == 4) return Season.draw(g, font, guild, cx, cy, cw);
        if (memberSort > 0) return members(g, members, cx, cy, cw);
        String[][] ranks = {{"owner", "Owner"}, {"chief", "Chief"}, {"strategist", "Strategist"},
                {"captain", "Captain"}, {"recruiter", "Recruiter"}, {"recruit", "Recruit"}};
        for (String[] rank : ranks) {
            com.google.gson.JsonObject group = Lookup.obj(members, rank[0]);
            if (group == null || group.size() == 0) continue;
            Ui.divider(g, cx, cy, cw);
            cy += 7;
            Ui.text(g, font, rank[1] + " (" + group.size() + ")", cx, cy, Ui.GOLD);
            cy += 12;
            List<Map.Entry<String, com.google.gson.JsonElement>> list = new ArrayList<>(group.entrySet());
            list.sort(Comparator.comparingLong(e -> -Lookup.num(e.getValue().isJsonObject()
                    ? e.getValue().getAsJsonObject() : null, "contributed")));
            int col = Math.max(1, cw / 150);
            int i = 0;
            for (Map.Entry<String, com.google.gson.JsonElement> m : list) {
                com.google.gson.JsonObject info = m.getValue().isJsonObject() ? m.getValue().getAsJsonObject() : null;
                String who = Lookup.str(info, "username");
                if (who == null) who = m.getKey();
                boolean on = Lookup.bool(info, "online");
                int mx = cx + (i % col) * (cw / col);
                int my = cy + (i / col) * 11;
                Ui.text(g, font, (on ? "● " : "○ ") + Ui.cut(font, who, cw / col - 14), mx, my, on ? Ui.GREEN : Ui.MUTED);
                memberHit(info, who, mx, my, cw / col - 2);
                i++;
            }
            cy += (i + col - 1) / col * 11 + 4;
        }
        return cy;
    }

    private static long guildRaids(com.google.gson.JsonObject member) {
        com.google.gson.JsonObject all = Lookup.obj(member, "globalData");
        com.google.gson.JsonObject here = Lookup.obj(all, "currentGuildRaids");
        return Lookup.num(here != null ? here : Lookup.obj(all, "guildRaids"), "total");
    }

    /** Zeigen: Beitrag, Beitritt, Welt. Klick: Akte des Mitglieds. */
    private void memberHit(com.google.gson.JsonObject info, String who, int x, int y, int w) {
        if (frame.hover(x, y - 1, w, 11)) {
            List<String> tip = new ArrayList<>(List.of("§e" + who));
            long place = Lookup.num(info, "contributionRank");
            tip.add("§7" + Lang.t("Contributed XP: ", "Beigetragene XP: ") + "§f" + Lookup.count(Lookup.num(info, "contributed"))
                    + (place > 0 ? " §7(#" + place + ")" : ""));
            tip.add("§7" + Lang.t("Guild raids: ", "Gilden-Raids: ") + "§f" + Lookup.count(guildRaids(info)));
            tip.add("§7" + Lang.t("In the guild since: ", "In der Gilde seit: ") + "§f" + Lookup.date(Lookup.str(info, "joined")));
            String server = Lookup.str(info, "server");
            tip.add(Lookup.bool(info, "online") ? "§a" + Lang.t("Online", "Online") + (server == null ? "" : " · " + server)
                    : "§7" + Lang.t("Last seen: ", "Zuletzt da: ") + "§f" + Lookup.date(Lookup.str(info, "lastJoin")));
            tip.add("§8" + Lang.t("Click: open the record", "Klick: Akte öffnen"));
            frame.tooltip(font, tip);
        }
        frame.click(x, y - 1, w, 11, () -> lookUp(who, false));
    }

    /** Alle Mitglieder in einer Liste: nach Beitrag, Gilden-Raids oder Welt (nur wer online ist). */
    private int members(GuiGraphicsExtractor g, com.google.gson.JsonObject members, int cx, int cy, int cw) {
        record Member(String name, com.google.gson.JsonObject info) {}
        List<Member> all = new ArrayList<>();
        if (members != null) {
            for (var rank : members.entrySet()) {
                if (!rank.getValue().isJsonObject()) continue;
                for (var m : rank.getValue().getAsJsonObject().entrySet()) {
                    if (!m.getValue().isJsonObject()) continue;
                    com.google.gson.JsonObject info = m.getValue().getAsJsonObject();
                    String who = Lookup.str(info, "username");
                    all.add(new Member(who == null ? m.getKey() : who, info));
                }
            }
        }
        java.util.function.Function<Member, String> world = m -> {
            String server = Lookup.str(m.info(), "server");
            return server == null ? "?" : server;
        };
        if (memberSort == 3) {
            all.removeIf(m -> !Lookup.bool(m.info(), "online"));
            all.sort(Comparator.comparing(world).thenComparing(Member::name, String.CASE_INSENSITIVE_ORDER));
            if (all.isEmpty()) Ui.text(g, font, Lang.t("Nobody is online right now.", "Gerade ist niemand online."), cx, cy, Ui.MUTED);
        } else {
            all.sort(Comparator.comparingLong(m -> -(memberSort == 1 ? Lookup.num(m.info(), "contributed") : guildRaids(m.info()))));
        }
        int place = 0;
        for (Member m : all) {
            place++;
            boolean on = Lookup.bool(m.info(), "online");
            String value = memberSort == 3 ? world.apply(m)
                    : Lookup.count(memberSort == 1 ? Lookup.num(m.info(), "contributed") : guildRaids(m.info()));
            if (cy > 28 && cy < height) {
                String label = (memberSort == 3 ? "" : place + ". ") + m.name();
                Ui.row(g, cx, cy, cw, 12, on ? Ui.GREEN : Ui.EDGE, false, frame.hover(cx, cy, cw, 12));
                Ui.text(g, font, Ui.cut(font, label, cw - font.width(value) - 16), cx + 5, cy + 2, on ? Ui.GREEN : Ui.TEXT);
                Ui.text(g, font, value, cx + cw - 4 - font.width(value), cy + 2, Ui.GOLD);
                memberHit(m.info(), m.name(), cx, cy + 1, cw);
            }
            cy += 13;
        }
        return cy + 12;
    }

    private void toggle(GuiGraphicsExtractor g, int y, String label, boolean value, Runnable action) {
        Ui.button(g, font, frame, value ? Lang.t("ON", "AN") : Lang.t("OFF", "AUS"), 24, y, value, () -> {
            action.run();
            Store.changed();
        });
        Ui.text(g, font, label, 62, y + 4, Ui.TEXT);
    }

    /** Auto, dann jedes Design einmal zum Ansehen. */
    private void nextTheme() {
        int next = 0;
        for (int i = 0; i < Theme.LOOKS.size(); i++) {
            if (Theme.LOOKS.get(i).id().equals(Store.state.theme)) next = i + 1;
        }
        Store.state.theme = next < Theme.LOOKS.size() ? Theme.LOOKS.get(next).id() : "auto";
        Theme.refresh();
        Store.changed();
    }

    private void drawSettings(GuiGraphicsExtractor g) {
        if (setList) {
            Ui.panel(g, 6, 38, width - 12, height - 50);
            drawSettingsTabs(g);
            g.enableScissor(6, 82, width - 6, height - 13);
            frame.clip(82, height - 13);
            setScroll = Math.max(0, setScroll);
            int tall = Options.draw(g, font, frame, 24, 86 - setScroll, width - 48);
            frame.noClip();
            g.disableScissor();
            setScroll = Math.max(0, Math.min(setScroll, tall - (height - 105)));
            return;
        }
        int bottom = 220 + 286;
        setScroll = Math.max(0, Math.min(setScroll, bottom - (height - 14)));
        if (keyBox != null) keyBox.setY(keyY());
        if (chatBox != null) chatBox.setY(keyY() + 120);
        int o = 20 - setScroll;
        Ui.panel(g, 6, 38, width - 12, height - 50);
        drawSettingsTabs(g);
        g.enableScissor(6, 62, width - 6, height - 13);
        toggle(g, 46 + o, Lang.t("Prepare skill points and tree on level up (you still click to apply)",
                        "Beim Level-up Punkte und Baum vorbereiten (angewendet wird erst per Klick)"),
                Store.state.auto, () -> Store.state.auto = !Store.state.auto);
        toggle(g, 62 + o, Lang.t("Price and compare card when hovering items", "Preis- und Vergleichskarte beim Zeigen"),
                Store.state.infoCard, () -> Store.state.infoCard = !Store.state.infoCard);
        toggle(g, 78 + o, Lang.t("Green / red arrows on gear", "Grüne / rote Pfeile auf Ausrüstung"),
                Store.state.marks, () -> Store.state.marks = !Store.state.marks);
        toggle(g, 94 + o, Lang.t("Coloured farm areas on the Wynntils map", "Bunte Farm-Flächen auf der Wynntils-Karte"),
                Store.state.areas, () -> Store.state.areas = !Store.state.areas);
        toggle(g, 110 + o, Lang.t("Inventory overview on the right side", "Inventar-Übersicht auf der rechten Seite"),
                Store.state.panelRight, () -> Store.state.panelRight = !Store.state.panelRight);
        boolean auto = Store.state.theme.equals("auto");
        String look = auto ? Lang.t("Auto: ", "Auto: ") + Theme.current().title() : Theme.current().title();
        int tx = 24 + Ui.button(g, font, frame, look, 24, 126 + o, auto, this::nextTheme) + 6;
        Ui.text(g, font, Lang.t("Design (click to preview; Auto follows your level)",
                "Design (Klick zum Ansehen; Auto folgt deinem Level)"), tx, 130 + o, Ui.TEXT);
        Ui.divider(g, 24, 143 + o, width - 48);
        Ui.text(g, font, Lang.t("Market prices for every item", "Marktpreise für jedes Item"), 24, 151 + o, Ui.GOLD);
        Ui.paragraph(g, font, Lang.t("Needs a free read-only key from the WynnVentory database. Create it on their "
                + "page and paste it below. It is stored only on this PC.", "Braucht einen kostenlosen Nur-Lese-"
                + "Schlüssel der WynnVentory-Datenbank. Auf deren Seite erstellen und unten einfügen. Er bleibt nur "
                + "auf diesem PC."), 24, 163 + o, width - 48, Ui.TEXT);
        String status = !Prices.hasKey() ? Lang.t("No key: prices show \"not known\" unless you saw them yourself.",
                "Kein Schlüssel: \"nicht bekannt\", außer du hast den Preis selbst gesehen.")
                : Prices.keyRejected() ? Lang.t("The key was rejected. Remove it and paste it again.",
                "Der Schlüssel wurde abgelehnt. Entfernen und neu einfügen.")
                : Lang.t("Key saved. Hover any item to get its price.", "Schlüssel gespeichert. Zeig auf ein Item.");
        Ui.text(g, font, status, 24, keyY() + 20, Prices.keyRejected() ? Ui.RED : Ui.MUTED);
        Ui.text(g, font, Lang.t("Prices you have seen yourself in the trade market: ",
                "Selbst im Handelsmarkt gesehene Preise: ") + Store.state.prices.size(), 24, keyY() + 56, Ui.TEXT);
        int bx = 24;
        bx += Ui.button(g, font, frame, Lang.t("Open key page", "Schlüssel-Seite öffnen"), bx, keyY() + 34,
                !Prices.hasKey(), () -> ConfirmLinkScreen.confirmLinkNow(this, URI.create(KEY_PAGE))) + 4;
        if (Prices.hasKey()) {
            Ui.text(g, font, "••••••••••••", keyX(), keyY() + 3, Ui.GREEN);
            Ui.button(g, font, frame, Lang.t("Remove key", "Schlüssel entfernen"), bx, keyY() + 34, false, () -> {
                Store.state.apiKey = "";
                Store.changed();
                Prices.reset();
                rebuildWidgets();
            });
        }
        Ui.divider(g, 24, keyY() + 72, width - 48);
        Ui.text(g, font, Lang.t("Chat sound", "Chat-Ton"), 24, keyY() + 79, Ui.GOLD);
        toggle(g, keyY() + 89, Lang.t("Sound when someone writes my name", "Ton, wenn jemand meinen Namen schreibt"),
                Store.state.chatName, () -> Store.state.chatName = !Store.state.chatName);
        Ui.text(g, font, Lang.t("Also on these words (only chat you receive anyway):",
                "Auch bei diesen Wörtern (nur Chat, den du sowieso bekommst):"), 24, keyY() + 108, Ui.MUTED);
        toggle(g, keyY() + 142, Lang.t("Bomb clock on screen (bombs on your world)",
                "Bomben-Uhr am Bildschirm (Bomben auf deiner Welt)"), Store.state.bombHud,
                () -> Store.state.bombHud = !Store.state.bombHud);
        toggle(g, keyY() + 162, Lang.t("Annihilation clock on screen (chat notice and official API)",
                "Annihilation-Uhr am Bildschirm (Chat-Ansage und offizielle API)"), Store.state.anniHud,
                () -> Store.state.anniHud = !Store.state.anniHud);
        toggle(g, keyY() + 182, Lang.t("Mark legacy items (no longer obtainable, gold corners)",
                "Alte Items markieren (nicht mehr erhältlich, goldene Ecken)"), Store.state.legacyMarks,
                () -> Store.state.legacyMarks = !Store.state.legacyMarks);
        toggle(g, keyY() + 202, Lang.t("Classic tooltip (plain text, no symbols)",
                "Klassischer Tooltip (schlichter Text, ohne Symbole)"), Store.state.classicTooltip,
                () -> Store.state.classicTooltip = !Store.state.classicTooltip);
        toggle(g, keyY() + 222, Lang.t("Colour-blind mode (blue and orange instead of green and red)",
                "Farbschwäche-Modus (Blau und Orange statt Grün und Rot)"), Store.state.colorBlind, () -> {
                    Store.state.colorBlind = !Store.state.colorBlind;
                    Ui.colors(Store.state.colorBlind);
                });
        toggle(g, keyY() + 262, Lang.t("Worn gear next to the compass menu", "Getragene Ausrüstung neben dem Kompass-Menü"),
                Store.state.wornStrip, () -> Store.state.wornStrip = !Store.state.wornStrip);
        toggle(g, keyY() + 242, Lang.t("Map keys (M and J) open the WynnPath map",
                "Kartentasten (M und J) öffnen die WynnPath-Karte"), Store.state.ownMap,
                () -> Store.state.ownMap = !Store.state.ownMap);
        g.disableScissor();
    }

    // ------------------------------------------------------------- Eingaben

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.isLeftMouse() && frame.press(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (page == 3) setScroll -= (int) Math.signum(dy) * 20;
        else if ((page == 0 || page == 2 || page == 4 || page == 5) && x - side < leftW) listScroll -= (int) Math.signum(dy) * 2;
        else scroll -= (int) Math.signum(dy) * 24;
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Store.save();
        McUtils.setScreen(null);
    }
}
