# WynnPath: Aufgabenliste

Stand 26.12.2026, Version 0.30.0. Reihenfolge = Empfehlung.

## 1. 🔴 Zuerst: im Spiel testen
Der größte offene Punkt. Seit 0.12.1 ist fast alles gebaut und automatisch getestet, aber **nicht im Spiel bestätigt**. Alle Punkte stehen in `PRUEFLISTE.md`, hier die wichtigsten:

- [ ] Spiel startet, `/wynnpath` öffnet den Hub, kein Absturz
- [ ] **Inhaltsbuch:** unser Fenster erscheint, Klick verfolgt eine Quest, Suche, Filter und Blättern gehen
- [ ] **Verfolgte Quest** steht ohne eigenen Wegpunkt auf großer und kleiner Karte, weit weg am Rand mit Entfernung
- [ ] **Builds:** kein eigener Build verliert dauernd Leben
- [ ] **Wynntils-Fenster** (Gildenprotokoll, Seefahrer, Filter, Einstellungen): Schrift lesbar, nichts lila-schwarz kariert
- [ ] **Bank:** jede Seite einmal öffnen. Mit einem **wertlosen** Item an der Maus auf die Übersicht klicken: Es darf nicht herunterfallen
- [ ] **Karte:** Städtenamen da, Ziehen ohne Flackern, M und J öffnen und schließen
- [ ] **Raid:** Räume, Zeit und Beute stimmen, ein Fehlschlag zählt nicht als geschafft
- [ ] **Crafting-Tisch:** Zutaten sitzen in den richtigen Plätzen der Vorschau

Am unsichersten: Strg+C auf ein Item (Bild), umbrochene Links im Chat, Raid-Kiste, Gildenbanner, GUI-Größe in Fenstern.

**Fehler melden mit:** was gemacht, was gesehen, Uhrzeit, Bild und `%APPDATA%\.minecraft\logs\latest.log`.

## 2. 🟠 Danach: Zahlen im Spiel messen
Hier fehlt eine Quelle, nur das Spiel weiß die Antwort. Ergebnis mit Datum in `wissen/` eintragen.

- [ ] **Mana:** Arrow Storm wirken, bis das Mana leer ist, dabei Mana, Zeit und Zahl der Zauber notieren. Der Optimierer rechnet bisher mit einer Annahme (`wissen/schaden-und-skillpunkte.md`)
- [ ] **Höhe von 11 Boss-Altären** nachtragen (dort steht „Height not listed“) (`altars.json`, `wissen/boss-altaere.md`)
- [ ] **7 Höhlen** mit „Name vermutet“ besuchen und bestätigen
- [ ] **Regeneration unter −100 %:** Verliert man wirklich Leben? (`wissen/schaden-und-skillpunkte.md`, „Dauer-Nachteile“)
- [ ] **Pulver als Crafting-Zutat:** billige Waffe herstellen, Schaden und Haltbarkeit mit dem Rechner vergleichen

## 3. 🟡 Unfertige Funktionen
| Aufgabe | Was fehlt | Wo |
|---|---|---|
| [ ] Einnahmen im Handelsmarkt | Summe. Braucht ein Bild vom Fenster „meine Angebote“ mit einem verkauften Angebot | `Trades` |
| [ ] Bestzeiten je Raid-Aufgabe | Welche Chat-Meldung kommt je Aufgabe? Log aus einem Raid sammeln | `Raids`, `RaidText` |
| [ ] Platz in der Warteschlange | genauer Text der Meldung | `Notice` |
| [ ] Parkour-Pakete für Raids und Dungeons | feste Koordinaten | `Marks`, `courses.json` |
| [ ] Karten in der Charakter-Auswahl | Spielzeit und Waffe erscheinen nur, wenn das Menü sie nennt | `Chars` |
| [ ] Optimierer: zweite Schadensquelle | Fähigkeiten wie Guardian Angels zählen noch nicht mit | `Optimizer`, `tools/optimize.py` |
| [ ] Aspects und Major-IDs im Urteil | werden nur angezeigt, nicht gerechnet | `Judge`, `Damage` |

## 4. ⛔ Erst nach Antwort der Moderatoren
**Nicht vorher bauen.** 14 Funktionen sind unklar, dazu Menü-Klicks per Taste (Schnell-Reparatur, erneut anstellen, Raid beitreten). Beispiele:
andere Spieler oder Zauber-Effekte ausblenden, Gebietsgrenzen als Linien, Weltwechsel per Knopf, Plan des Bossraums.

- [ ] Anfrage abschicken
- [ ] Antwort mit Datum in `wissen/regeln-wynncraft.md` eintragen, dann entscheiden
- [ ] Mitgefragt: Gesamtfreigabe der Mod und die Farm-Flächen auf der Karte

## 5. 🔵 Vorschläge zum Verbessern des Codes
Kein Auftrag, nur Ideen. Vorher kurz absprechen, damit nicht zwei Leute dasselbe umbauen.

- [ ] `HubScreen` (2.800 Zeilen) in eine Klasse je Seite aufteilen, wie es `ToolsPage` schon vormacht
- [ ] `MapScreen` (1.300 Zeilen): Zeichnen, Eingabe und Städteliste trennen
- [ ] Bauen auch mit anderen Launchern, unter Linux und macOS: Pfade in `build.py` einstellbar machen oder Gradle ergänzen
- [ ] Mit Minecraft 26.4.1 testen. Die Mod lässt es zu, geprüft ist nur 26.4
- [ ] Schadensformel nur noch an einer Stelle pflegen statt in Java und Python
- [ ] Französisch, Spanisch und Italienisch von Muttersprachlern gegenlesen lassen

## 6. ⚪ Vor einem fertigen Release
- [ ] Teile 1 und 4 erledigt
- [ ] Bei WynnVentory nach der Erlaubnis für eine öffentliche Mod fragen
- [ ] Bilder aus dem Spiel für README und Projektseite

## Zusammenarbeit
- Je Aufgabe ein eigener Zweig, je Version ein Eintrag im `CHANGELOG.md`.
- Erledigt ist etwas erst, wenn es **im Spiel** gesehen wurde.
