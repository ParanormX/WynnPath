# WynnPath: Projektbeschreibung

Markierungen: [Sicher] belegt · [Wahrscheinlich] · [Vermutung] eigene Setzung.

## 1. Worum es geht
Wynncraft überfordert Neulinge: tausende Items, fünf Klassen mit je drei Richtungen, Skillpunkte, Ability-Bäume. WynnPath beantwortet im
Spiel drei Fragen: **Was ziehe ich an? Was skille ich? Wo gehe ich als Nächstes hin?**

| Eckdaten | |
|---|---|
| Version | 0.30.0, Entwicklungsstand |
| Technik | Fabric, reine Client-Mod, Minecraft 26.4, Java 25, braucht Fabric API und Wynntils |
| Umfang | 100 Klassen + 28 Mixins, rund 27.300 Zeilen Java, dazu Generatoren in Python |
| Sprachen | Englisch, Deutsch, Französisch, Spanisch, Italienisch |
| Reife | baut und besteht alle automatischen Tests; **fast nichts seit 0.12.1 ist im Spiel bestätigt** |

## 2. Was die Mod kann
| Bereich | Funktionen |
|---|---|
| 🧭 Hub | Startseite mit nächstem Schritt, Klassen-Seite, 167 selbst berechnete Builds mit Filtern |
| ⚔️ Builds | Beste Ausrüstung je Level-Stufe, Optimierer aus dem eigenen Ability-Baum, Editor mit Schaden, Pulver, Baum und Tomes, Kurzcodes zum Teilen, Einfügen einer kopierten Item-Liste |
| 🔍 Items | Vergleich mit Angelegtem und Build, Wurf-Bewertung, bis zu 3 Vergleichsplätze, Markierung alter Items, klassischer Tooltip |
| 💰 Preise | eigene Marktbesuche oder WynnVentory mit eigenem Schlüssel, nur für das angesehene Item |
| 🗺️ Karte | eigene große und kleine Karte, Städte, 156 benannte Höhlen, Farm-Orte, 15 Boss-Altäre, Wegpunkt-Pakete, verfolgte Quest von selbst sichtbar |
| 📖 Quests | eigenes Fenster fürs Inhaltsbuch mit Suche, Filter und Detail-Tafel |
| 🏦 Lager | durchsuchbares Lagerbuch und Übersicht aller selbst geöffneten Bankseiten, Einkaufsliste |
| 🛠️ Werkzeuge | Raids mit Zeiten und Beute, Berufe, Crafting-Rechner, Reittiere mit Futterplan, Handel, Gilde und Krieg, HUD, Chat |
| 👤 Akten | Spieler, Gilden, Bestenlisten aus der offiziellen API |
| 🎉 Extras | Erfolge, zwei Rätsel, Bomben- und Annihilation-Uhr, Item als Bild kopieren |
| 🎨 Aussehen | Block-Stil auch für Fenster und Anzeigen von Wynntils (abschaltbar), 8 Designs nach Level, Farbschwäche-Modus |

## 3. Regeln, die nie gebrochen werden
Ein Verstoß kann Spielern einen **Bann** einbringen. Grundlage: `wissen/regeln-wynncraft.md`.
- Nichts passiert automatisch. Skillpunkte und Baum nur nach Klick, über die Loadout-Funktion von Wynntils.
- Keine automatischen Klicks in Menüs, kein Sortieren, kein Auto-Looten, kein Trank-Trinker.
- Kein Radar für Mobs, Truhen oder Entities, keine Meldung bei Spawns oder Drops, keine Höhlen-Innenkarten.
- Marktdaten nur von Items, die der Spieler selbst ansieht.
- Abfragen nur an `api.wynncraft.com` und `wynnventory.com`. Schlüssel nie in Chat, Code oder Repo.
- Kein fremder Code, keine fremden Grafiken, keine Namen anderer Mods. Prinzip ja, Kopie nein.
- **Im Zweifel nicht bauen**, sondern in `TODO.md` als „beim Moderator nachfragen“ vermerken.

## 4. Aufbau des Quellcodes
| Ordner / Datei | Inhalt |
|---|---|
| `src/main/java/de/wynnpfad/` | Mod-Code (Paketname noch vom alten Namen „WynnPfad“) |
| `src/main/java/de/wynnpfad/mixin/` | Eingriffe in Minecraft und Wynntils |
| `src/main/resources/assets/wynnpath/` | Builds, Items, Orte, Karte, Texturen, Sprachen |
| `data/` | Rohdaten: Abzüge der offiziellen API und des Wikis |
| `tools/` | Generatoren, Tests, Installer |
| `wissen/` | Recherche mit Quelle und Datum, Start: `wissen/README.md` |
| `build.py` | baut die JAR ohne Gradle |
| `TODO.md`, `CHANGELOG.md`, `PRUEFLISTE.md` | offene Aufgaben, Verlauf, Spieltests |

### Klassen nach Aufgabe
| Aufgabe | Klassen |
|---|---|
| Start, Tasten, Takt | `WynnPfadClient`, `Commands` |
| Zeichnen und Texte | `Ui`, `Theme`, `Lang`, `Skin` |
| Hauptfenster | `HubScreen` (2.800 Zeilen), `ToolsPage`, `Options` |
| Schaden und Builds | `Judge`, `Planner`, `Optimizer`, `Compare`, `WeaponPick`, `Weigh` |
| Build-Editor | `EditorScreen`, `Sheet`, `Damage`, `Search`, `TreeView`, `EditorData` |
| Items und Tooltips | `Items`, `Tooltips`, `InfoCard`, `Panel`, `Pins`, `Classic`, `Legacy`, `Backs`, `Reveal` |
| Karte und Ziele | `MapScreen`, `MiniMap`, `MapIcons`, `Goal`, `Spots`, `Waypoint`, `Marks`, `GuildLayer` |
| Quests | `Journal` |
| Bildschirm-Anzeigen | `Hud`, `HudScreen`, `Plates`, `TopBar`, `WorldSigns`, `Beams`, `Warn`, `Notice` |
| Lager und Handel | `Storage`, `BankBook`, `BankView`, `VaultScreen`, `Wants`, `Trades`, `Prices` |
| Raid, Krieg, Reittier, Beruf | `Raids`, `Loot`, `War`, `Season`, `Combat`, `Stable`, `MountScreen`, `Jobs`, `Craft`, `CraftScreen`, `Station` |
| Daten und Einstellungen | `Data`, `Game`, `Store` (`config/wynnpath.json`), `Lookup` |

### So fließen die Daten
`data/` → Generator in `tools/` → `assets/wynnpath/*.json` → `Data` lädt beim Start → `Judge` und `Planner` rechnen → Fenster zeichnen nur.
Herkunft jeder Datei: `wissen/datenquellen.md`.

## 5. Wie Builds berechnet werden
1. `tools/gen_builds.py` sucht je Build und Level-Stufe die beste Ausrüstung mit einer Strahlensuche: Platz für Platz, nur die besten
   Zwischenstände bleiben, Skillpunkte müssen reichen. Ein voller Lauf dauert etwa 30 Minuten und setzt nach einem Abbruch fort.
2. `Judge` rechnet im Spiel den Schaden: Waffe → Elementumwandlung → Prozente → feste Werte → Stärke und Crit. Formeln und Quellen:
   `wissen/schaden-und-skillpunkte.md`.
3. Seit 0.29.0 gelten **harte Grenzen**: kein dauernder Verlust von Leben, höchstens 15 % langsamer, genug Leben für die Stufe. Vorher
   hatten 1.980 von 4.008 Ausrüstungen so einen Nachteil, jetzt keine mehr. Die Grenzwerte selbst sind unsere Setzung [Vermutung].

⚠️ Dieselbe Formel steht zweimal: in Java (`Judge`) und in Python (`tools/`). **Immer beide ändern.** Kein Test vergleicht
die Formeln direkt; der SmokeTest prüft nur, dass die fertigen Builds die Grenzen aus Punkt 3 einhalten.

## 6. Stolperfallen
- **Nichts Teures pro Bild.** Ergebnisse zwischenspeichern (`Compare.Context`, `Panel.Snapshot`). Das HUD rechnet 4-mal je Sekunde.
- **Mixins** haben alle `require = 0`: Ändert Wynntils etwas, fällt still nur diese Funktion aus. Nach jedem Wynntils-Update `MixinTest` starten.
- **Wynntils-Ereignisse:** `WynntilsMod.registerEventListener(obj)` mit `@SubscribeEvent`.
- **Klicks neben Lagerfenstern:** Drücken **und** Loslassen abfangen, sonst wirft der Spieler das Item an der Maus weg.
- **Lagerseiten** erst speichern, wenn zwei Lesungen gleich sind. Sonst speichert man halb geladene Seiten.
- **`getTrackedActivityLocation()`** von Wynntils wirft ohne verfolgte Quest einen Fehler. Stattdessen `Goal` benutzen.
- **Tests:** `run_test.py SmokeTest`, nicht `"SmokeTest 4"` in Anführungszeichen. Das passt auf keinen Test und sieht trotzdem grün aus.
- **Version** steht an zwei Stellen: `fabric.mod.json` und `build.py`.
- **Neuer Text** immer als `Lang.t("English", "Deutsch")`, dann `tools/i18n/extract.py`, `translations.txt` ergänzen, `tools/i18n/build_lang.py`.
- Unbekannte Wynntils- oder Minecraft-Klasse ansehen: `python -X utf8 tools/api.py <Klasse>`.
- Spiel-Log: `%APPDATA%\.minecraft\logs\latest.log`.

## 7. Bekannte Grenzen
- „Besser“ und „schlechter“ sind Schätzungen: Aspects und die Wirkung von Major-IDs fehlen.
- 11 Boss-Altäre ohne belegte Höhe, 7 Höhlen mit nur vermutetem Namen, Farm-Level teils geschätzt (`~`).
- Mana-Bedarf des Optimierers und eine Futterzeit (Durchschnitt 11) sind Annahmen.

## 8. Ablauf für eine Änderung
1. Regeln aus Abschnitt 3 prüfen. Fehlt Wissen über Wynncraft: nachlesen, mit Quelle in `wissen/` eintragen.
2. Version hochzählen, Code ändern, Texte übersetzen.
3. `python -I build.py`, dann `python -X utf8 tools/run_test.py`.
4. Im Spiel ansehen. Automatische Tests ersetzen das nicht.
5. `CHANGELOG.md` und `TODO.md` nachführen, committen.
