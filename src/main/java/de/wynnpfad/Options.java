package de.wynnpfad;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Alle Schalter der Mod in einer Liste mit Suche. Jeder Eintrag gehört zu einem Feld in {@link Store.State}; die
 * Standardwerte kommen aus einem frischen State. Copyright (c) 2026 WynnPath.
 */
public final class Options {
    /**
     * steps: null = an/aus; sonst die Werte des Zahlenfelds, names dazu die Beschriftung {Englisch, Deutsch}
     * (null = die Zahl selbst mit unit).
     */
    private record Option(String field, String en, String de, int[] steps, String[][] names, String unit) {}

    private record Group(String en, String de, List<Option> options) {}

    static String query = "";
    private static final List<Group> GROUPS = new ArrayList<>();
    private static final java.util.Map<String, Field> FIELDS = new java.util.HashMap<>();

    static {
        group("Items", "Items",
                on("infoCard", "Price and compare card next to items", "Preis- und Vergleichskarte neben Items"),
                on("marks", "Green / red arrows on gear", "Grüne / rote Pfeile auf Ausrüstung"),
                pick("rate", "Rate rolls", "Würfe bewerten",
                        new String[][]{{"off", "aus"}, {"mythic only", "nur Mythic"}, {"all gear", "alles"}}),
                pick("rateSource", "Weight of the rolls comes from", "Gewicht der Würfe nach", Weigh.SOURCES),
                on("rateParts", "Show the weight of each roll", "Gewicht je Einzelwert zeigen"),
                on("rateRange", "Show possible range instead of percent", "Möglichen Bereich statt Prozent zeigen"),
                pick("rateBack", "Item background by roll rating", "Item-Hintergrund nach Wurf-Güte", Backs.SHAPES),
                steps("rateAlpha", "Strength of that background", "Deckkraft dieses Hintergrunds", "%", 25, 40, 55, 70, 85, 100),
                on("mountBack", "Mount colour as item background", "Farbe des Reittiers als Item-Hintergrund"),
                on("reveal", "Reveal rolls one by one at the identifier", "Würfe beim Identifizieren nacheinander zeigen"),
                on("rollTip", "Not so serious advice at the identifier", "Nicht ganz ernster Rat beim Identifizierer"),
                on("mountTip", "Mount food values in the tooltip", "Futterwert fürs Reittier im Tooltip"),
                on("legacyMarks", "Mark legacy items", "Alte Items markieren"),
                on("classicTooltip", "Classic tooltip without symbols", "Klassischer Tooltip ohne Symbole"),
                on("wornStrip", "Worn gear next to the compass menu", "Getragene Ausrüstung neben dem Kompass-Menü"),
                pick("legacyShape", "Legacy items: shape of the mark", "Alte Items: Form der Markierung", Legacy.SHAPES),
                pick("legacyColor", "Legacy items: colour of the mark", "Alte Items: Farbe der Markierung", Legacy.COLORS),
                on("legacyMagic", "Legacy items: show their Minecraft enchantments", "Alte Items: Minecraft-Verzauberungen zeigen"),
                on("legacyRolls", "Hint when a roll is outside today's range", "Hinweis, wenn ein Wurf außerhalb der heutigen Spanne liegt"));
        group("Build", "Build",
                on("auto", "Prepare points and tree on level up", "Punkte und Baum beim Level-up vorbereiten"),
                on("panel", "Overview in the inventory", "Übersicht im Inventar"),
                on("panelRight", "Overview on the right side", "Übersicht auf der rechten Seite"));
        group("Map", "Karte",
                on("ownMap", "Map keys (M and J) open the WynnPath map", "Kartentasten (M und J) öffnen die WynnPath-Karte"),
                on("miniMap", "Small map in WynnPath style", "Kleine Karte im WynnPath-Stil"),
                on("ownHud", "All on-screen displays in WynnPath style", "Alle Bildschirm-Anzeigen im WynnPath-Stil"),
                on("ownSkin", "Wynntils windows, buttons and item marks in WynnPath style", "Wynntils-Fenster, Knöpfe und Item-Zeichen im WynnPath-Stil"),
                on("ownIcons", "Override Wynntils and other mods' icons", "Symbole von Wynntils und anderen Mods überschreiben"),
                steps("markRange", "Waypoint packs: visible up to", "Wegpunkt-Pakete: sichtbar bis", " m", 50, 100, 200, 400, 1000),
                on("mapSpots", "Farm spots as symbols on the map", "Farm-Orte als Symbole auf der Karte"),
                on("areas", "Coloured farm areas on the Wynntils map", "Bunte Farm-Flächen auf der Wynntils-Karte"),
                on("areasAllLevels", "Farm areas of all levels", "Farm-Flächen aller Level"));
        group("Storage", "Lager",
                on("bankView", "Overview of all bank pages", "Übersicht aller Bank-Seiten"),
                on("bankHideEmpty", "Hide empty pages", "Leere Seiten ausblenden"),
                on("bankHideUnseen", "Hide pages never opened", "Nie geöffnete Seiten ausblenden"),
                steps("bankCols", "Pages next to each other (0 = as many as fit)", "Seiten nebeneinander (0 = so viele wie passen)", "", 0, 1, 2, 3, 4, 5, 6),
                steps("bankRows", "Rows of pages (0 = full height)", "Seitenreihen (0 = ganze Höhe)", "", 0, 1, 2, 3, 4),
                on("smooth", "Smooth scrolling", "Weiches Scrollen"),
                on("bankSkipOpen", "Leave the open page out of the search", "Offene Seite nicht durchsuchen"));
        group("Crafting", "Crafting",
                on("stationHelp", "Recipes for your level next to the crafting table", "Rezepte fürs eigene Level neben dem Crafting-Tisch"),
                on("stationLow", "Lowest recipes first", "Niedrigste Rezepte zuerst"),
                on("stationLook", "Preview of what the ingredients in the table give", "Vorschau, was die Zutaten im Tisch ergeben"));
        group("Warnings", "Warnungen",
                on("durability", "Warn when gear is about to break", "Warnen, bevor Ausrüstung kaputtgeht"),
                steps("durabilityAt", "Warn below", "Warnen unter", "%", 5, 10, 15, 20, 30, 50),
                on("durabilityLoud", "Large banner and sound when broken", "Großes Banner und Ton, wenn etwas kaputt ist"),
                on("warnEffects", "Warn before potions and food end", "Warnen, bevor Tränke und Essen enden"),
                steps("warnEffectsAt", "Warn this long before", "So lange vorher warnen", " s", 5, 10, 15, 20, 30, 60),
                on("warnTotem", "Warn before your totem ends", "Warnen, bevor dein Totem endet"),
                steps("warnTotemAt", "Totem: warn before", "Totem: vorher warnen", " s", 3, 5, 8, 10),
                on("huntedHint", "Hint when you join with a hunted character", "Hinweis beim Einloggen mit einem Gejagt-Charakter"),
                on("bombHud", "Bomb clock (own world)", "Bomben-Uhr (eigene Welt)"),
                on("anniHud", "Annihilation clock", "Annihilation-Uhr"),
                on("anniBar", "Annihilation as a bar at the top", "Annihilation als Leiste oben"),
                steps("anniSound", "Annihilation: sound before (0 = off)", "Annihilation: Ton vorher (0 = aus)", " min", 0, 1, 2, 5, 10, 15));
        group("Chat", "Chat",
                on("chatName", "Sound when someone writes your name", "Ton, wenn jemand deinen Namen schreibt"),
                on("chatPrivate", "Sound for private messages", "Ton bei Privatnachrichten"),
                on("chatRepeat", "Hide repeated lines", "Wiederholte Zeilen ausblenden"),
                on("chatStack", "Stack repeated lines with a counter", "Wiederholte Zeilen stapeln, mit Zähler"),
                steps("chatStackMin", "Stack: at most this far apart", "Stapeln: höchstens so weit auseinander", " min", 1, 2, 5, 10),
                on("chatRecord", "Right-click a player or guild opens the record", "Rechtsklick auf Spieler oder Gilde öffnet die Akte"),
                on("chatCopy", "Right-click a message copies it", "Rechtsklick auf eine Nachricht kopiert sie"),
                on("chatLinks", "Make links clickable, also broken ones", "Links anklickbar machen, auch umgebrochene"),
                on("chatSpoiler", "Cover ||spoilers|| in guild chat", "||Spoiler|| im Gildenchat verdecken"),
                on("chatNick", "Show real names instead of nicknames", "Echte Namen statt Spitznamen zeigen"),
                on("bombAsk", "Offer to share bombs when someone asks", "Bomben zum Teilen anbieten, wenn jemand fragt"),
                on("bombAgain", "Offer the shop when your bomb ends", "Shop anbieten, wenn deine Bombe abläuft"),
                on("noticeWords", "Large notice for keywords", "Große Einblendung bei Stichworten"),
                pick("noticeColor", "Colour of the notice", "Farbe der Einblendung", Notice.COLORS),
                pick("noticeMove", "Movement of the notice", "Bewegung der Einblendung", Notice.MOVES),
                pick("noticeSound", "Sound of the notice", "Ton der Einblendung", Notice.SOUNDS));
        group("General", "Allgemein",
                on("titleImage", "Own background in the main menu (config/wynnpath/title.png)", "Eigenes Hintergrundbild im Hauptmenü (config/wynnpath/title.png)"),
                on("viewerRecord", "Stats button of the Wynntils player window opens the WynnPath record", "Werte-Knopf im Wynntils-Spielerfenster öffnet die WynnPath-Akte"),
                on("hideBoard", "Hide the scoreboard on the right", "Anzeigetafel rechts ausblenden"),
                steps("screenScale", "GUI scale in windows (0 = like the game)", "GUI-Größe in Fenstern (0 = wie im Spiel)", "", 0, 1, 2, 3, 4, 5, 6),
                on("skipFront", "Skip the front view when switching the camera", "Frontansicht beim Kamerawechsel überspringen"),
                on("ownName", "Show my own name tag in third person", "Eigenes Namensschild in der Außenansicht zeigen"),
                on("charCards", "Cards next to the character selection", "Karten neben der Charakter-Auswahl"),
                steps("charLines", "Cards: extra lines from the tooltip", "Karten: weitere Zeilen aus dem Tooltip", "", 0, 1, 2, 3, 4),
                on("warBeam", "Light beam at the next guild attack", "Lichtsäule am nächsten Gilden-Angriff"),
                on("warEstimate", "Estimates on the guild map", "Schätzwerte auf der Gildenkarte"),
                on("colorBlind", "Colour-blind mode (blue and orange)", "Farbschwäche-Modus (Blau und Orange)"));
    }

    private Options() {}

    private static void group(String en, String de, Option... options) {
        GROUPS.add(new Group(en, de, List.of(options)));
    }

    private static Option on(String field, String en, String de) {
        return new Option(field, en, de, null, null, "");
    }

    private static Option pick(String field, String en, String de, String[][] names) {
        int[] steps = new int[names.length];
        for (int i = 0; i < steps.length; i++) steps[i] = i;
        return new Option(field, en, de, steps, names, "");
    }

    private static Option steps(String field, String en, String de, String unit, int... steps) {
        return new Option(field, en, de, steps, null, unit);
    }

    private static Object read(Option o, Store.State state) {
        try {
            Field f = FIELDS.get(o.field());
            if (f == null) FIELDS.put(o.field(), f = Store.State.class.getField(o.field()));
            return f.get(state);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(o.field(), e);
        }
    }

    private static void write(Option o, Object value) {
        read(o, Store.state);
        try {
            FIELDS.get(o.field()).set(Store.state, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(o.field(), e);
        }
        if (o.field().equals("colorBlind")) Ui.colors(Store.state.colorBlind);
        Store.changed();
        Legacy.forget();
    }

    /** Nächster Wert der Reihe; steht dort etwas anderes (von Hand geändert), geht es beim nächstgrößeren weiter. */
    public static int next(int[] steps, int value) {
        for (int step : steps) if (step > value) return step;
        return steps[0];
    }

    private static void click(Option o) {
        Object now = read(o, Store.state);
        write(o, o.steps() == null ? (Object) !(Boolean) now : (Object) next(o.steps(), (Integer) now));
    }

    private static String label(Option o) {
        Object now = read(o, Store.state);
        if (o.steps() == null) return (Boolean) now ? Lang.t("ON", "AN") : Lang.t("OFF", "AUS");
        int value = (Integer) now;
        if (o.names() == null) return value + o.unit();
        String[] name = o.names()[Math.floorMod(value, o.names().length)];
        return Lang.t(name[0], name[1]);
    }

    private static boolean fits(Group group, Option o) {
        String q = query.strip().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return true;
        String text = (Lang.t(o.en(), o.de()) + " " + o.en() + " " + Lang.t(group.en(), group.de())).toLowerCase(Locale.ROOT);
        for (String word : q.split("\\s+")) if (!text.contains(word)) return false;
        return true;
    }

    /** Alles, was die Suche gerade zeigt, auf Standard oder aus. */
    static void all(boolean off) {
        Store.State fresh = new Store.State();
        for (Group group : GROUPS) {
            for (Option o : group.options()) {
                if (!fits(group, o)) continue;
                if (!off) write(o, read(o, fresh));
                else if (o.steps() == null) write(o, false);
                else if (o.names() != null && o.names()[0][0].equals("off")) write(o, 0);
            }
        }
    }

    /** Zeichnet die Liste ab y und gibt die Höhe zurück. */
    static int draw(GuiGraphics g, Font font, Ui.Frame frame, int x, int y, int w) {
        int start = y;
        for (Group group : GROUPS) {
            boolean head = false;
            for (Option o : group.options()) {
                if (!fits(group, o)) continue;
                if (!head) {
                    if (y > start) y += 6;
                    Ui.text(g, font, Lang.t(group.en(), group.de()), x, y, Ui.GOLD);
                    y += 12;
                    head = true;
                }
                Object now = read(o, Store.state);
                boolean active = o.steps() == null ? (Boolean) now : o.names() == null || (Integer) now != 0
                        || !o.names()[0][0].equals("off");
                int bw = Ui.button(g, font, frame, label(o), x, y, active, () -> click(o));
                Ui.text(g, font, Ui.cut(font, Lang.t(o.en(), o.de()), w - Math.max(bw, 78) - 8), x + Math.max(bw, 78) + 6,
                        y + 4, Ui.TEXT);
                y += 17;
            }
        }
        if (y == start) {
            Ui.text(g, font, Lang.t("Nothing found.", "Nichts gefunden."), x, y, Ui.MUTED);
            y += 12;
        }
        return y - start;
    }

    /** Für den Test: fehlende Felder, falsche Typen, doppelte Einträge; leer = alles in Ordnung. */
    public static String problems() {
        StringBuilder out = new StringBuilder();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Group group : GROUPS) {
            for (Option o : group.options()) {
                if (!seen.add(o.field())) out.append("doppelt ").append(o.field()).append("; ");
                try {
                    Class<?> type = Store.State.class.getField(o.field()).getType();
                    if (type != (o.steps() == null ? boolean.class : int.class)) out.append("Typ ").append(o.field()).append("; ");
                } catch (NoSuchFieldException e) {
                    out.append("fehlt ").append(o.field()).append("; ");
                }
            }
        }
        return out.toString();
    }
}
