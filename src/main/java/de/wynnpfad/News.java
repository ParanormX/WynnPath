package de.wynnpfad;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;

/** „Was ist neu“: einmal nach einem Update, beim ersten Öffnen des Hubs. Copyright (c) 2026 WynnPath. */
final class News {
    private News() {}

    static String version() {
        return FabricLoader.getInstance().getModContainer("wynnpath").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    /** Der Hub, beim ersten Mal nach einem Update mit dem Neuigkeiten-Fenster davor. */
    static Screen hub() {
        HubScreen hub = new HubScreen();
        String now = version();
        if (now.isEmpty() || now.equals(Store.state.newsSeen)) return hub;
        boolean firstEver = Store.state.newsSeen.isEmpty() && Store.state.characters.isEmpty();
        Store.state.newsSeen = now;
        Store.changed();
        return firstEver ? hub : screen(hub);
    }

    static TextScreen screen(Screen parent) {
        List<String> l = new ArrayList<>();
        l.add("# " + Lang.t("Map and waypoints", "Karte und Wegpunkte"));
        l.add("§7• §f" + Lang.t("Own map on M with a town menu on the left; one click sets a waypoint.",
                "Eigene Karte auf M mit Städte-Menü links; ein Klick setzt den Wegpunkt."));
        l.add("§7• §f" + Lang.t("Waypoint packs: make your own, share them, visible in the world.",
                "Wegpunkt-Pakete: selbst anlegen, teilen, in der Welt sichtbar."));
        l.add("§7• §f" + Lang.t("Displays, windows and item marks share one look. Switch it off under Settings, Map.",
                "Anzeigen, Fenster und Item-Zeichen haben ein Aussehen. Abschaltbar unter Optionen, Karte."));
        l.add("# " + Lang.t("Builds and items", "Builds und Items"));
        l.add("§7• §f" + Lang.t("Build editor with damage, powders, abilities, tomes and a short code for the chat.",
                "Build-Editor mit Schaden, Pulvern, Fähigkeiten, Tomes und kurzem Code für den Chat."));
        l.add("§7• §f" + Lang.t("Item rolls are rated by what your build needs. Ctrl+C copies the item under the mouse as a picture.",
                "Würfe werden danach bewertet, was dein Build braucht. Strg+C kopiert das Item unter der Maus als Bild."));
        l.add("# " + Lang.t("Raids, professions, mounts", "Raids, Berufe, Reittiere"));
        l.add("§7• §f" + Lang.t("Crafting calculator, feeding plan for mounts, raid loot, aspect collection.",
                "Crafting-Rechner, Futterplan fürs Reittier, Raid-Beute, Aspekt-Sammlung."));
        l.add("# " + Lang.t("Guild and events", "Gilde und Ereignisse"));
        l.add("§7• §f" + Lang.t("War timers, season calculator, Annihilation bar with sound and estimated next date.",
                "Kriegs-Uhren, Saison-Rechner, Annihilation-Leiste mit Ton und geschätztem nächsten Termin."));
        l.add("# " + Lang.t("Around the game", "Drumherum"));
        l.add("§7• §f" + Lang.t("All storages in one window, chat tools, achievements, two puzzles for waiting times.",
                "Alle Lager in einem Fenster, Chat-Werkzeuge, Erfolge, zwei Rätsel für Wartezeiten."));
        l.add("§7• §f" + Lang.t("The command /wynnpath opens everything. Switches are in the hub under Settings.",
                "Der Befehl /wynnpath öffnet alles. Schalter stehen im Hub unter Optionen."));
        return new TextScreen(parent, Lang.t("New in WynnPath ", "Neu in WynnPath ") + version(), l, null);
    }
}
