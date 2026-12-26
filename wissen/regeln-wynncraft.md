# Wynncraft-Regeln zu Mods

Quelle: offizielle Game Rules, https://forums.wynncraft.com/threads/game-forum-rules.111874/
Gelesen: 21.12.2026. Kopf „Last update“ 16.12.2025; Abschnitt 6 „Modifications“ zuletzt 20.05.2026.
Wichtig: Die Listen dort sind ausdrücklich **keine vollständigen Listen**. Was nicht genannt ist, ist nicht
automatisch erlaubt. Bei Unsicherheit: Moderator fragen (steht so in den Regeln).

## Kernregeln
| Regel | Inhalt (sinngemäß) |
|---|---|
| 1 Hacking | Jeder modifizierte Client mit Spielvorteil gilt als Hacking. Sodium und OptiFine erlaubt. Schon das Verbinden mit einem Hacked Client ist verboten. |
| 2 Makros | Ein Makro darf genau einen 3-Klick-Zauber auslösen oder Chat automatisieren. Keine Schleifen über mehrere Zauber, kein Auto-AFK. Melee beim Gedrückthalten erlaubt. |
| 13 Alts | Gleiche Strafe für Alt-Accounts. |
| 17 Minimaps | Minimaps und Wegpunkte erlaubt. Kein Entity-Radar (Mobs/Truhen), Spieler-Radar nur Freunde/Party/Gilde, keine Höhlenkarten. |
| 19 AFK | Belohnungen nur mit eigenen Eingaben, nicht durch Software. |
| 20 Bots | Ein Account, der ohne Eingabe handelt oder Infos sammelt, ist ein Bot. Bots außerhalb des Spiels über die öffentliche API sind erlaubt. |

## Beispiele aus Abschnitt 6
**Verboten:** Hacked Clients; Namen/Beams gedropter Items; Benachrichtigungen bei Drops oder Mob-Spawns;
Minimaps mit Höhlen/Off-Map; Entity-Radar und Tracer; X-Ray, Freecam, CaveFinder; Blindness/Darkness
entfernen; Barrier-Blöcke sichtbar; Auto-Looten von Truhen; automatische Inventar-Sortierer (Item Scroller);
Inventar-Interaktion außerhalb des Inventarmenüs (Auto-Hotbar-Filler); automatisches Sammeln von
Marktdaten, die man nicht aktiv ansieht (Salt Road); automatischer Trank-Trinker.

**Erlaubt (mit Bedingungen):** Autoclicker nach Regel 2; größere Anzeige gedropter Items;
**Speichern und automatisches Wiederanwenden eines Skillpunkt-/Ability-Tree-Loadouts (22.05.2025)**;
Litematica (nur eigener Bauplan); Replaymod; leichte Kameraverschiebung; Inventory-HUDs (nur ansehen);
Mouse Tweaks; Proximity Voice Chat; Discord-Chat-Bridge; World Event Tracker;
**Wynnventory (03.05.2025): nur Items, die der Spieler selbst ansieht.**

## Strafen
Meist Verwarnung, in schweren Fällen Bann; Ermessen der Moderatoren. Dupes ausnutzen = Bann.

## Bewertung der WynnPfad-Funktionen
| Funktion | Einschätzung | Begründung |
|---|---|---|
| Builds, Übersicht, Pfeile, Vergleichskarte (nur Anzeige) | [Wahrscheinlich] erlaubt | Reine Info aus dem eigenen Inventar, wie Inventory-HUDs. Kein Eingriff ins Spiel. |
| Auto-Skillen (Klick → Wynntils-Loadout) | [Sicher] erlaubt | Loadouts speichern/wiederanwenden ist ausdrücklich erlaubt; läuft nur nach Klick. |
| Preis des angesehenen Items bei WynnVentory | [Sicher] erlaubt | Entspricht der WynnVentory-Freigabe (nur manuell angesehene Items). |
| Preis-Check im offenen Handelsmarkt-Fenster mitlesen | [Wahrscheinlich] erlaubt | Nur was im geöffneten Fenster steht, das der Spieler selbst öffnet. Kein Durchsuchen des Markts. |
| Wegpunkte / eigenes Wegpunkt-Symbol | [Sicher] erlaubt | Regel 17. |
| Farm-Flächen auf der Wynntils-Karte | [Vermutung] erlaubt | Statische Zonen aus Daten, keine Mobs/Entities, keine Spawn-Meldung. Nicht ausdrücklich geregelt → beim Moderator bestätigen lassen. |
| Farm-Spots mit Koordinaten | [Wahrscheinlich] erlaubt | Statische Orte wie in Guides/Wiki; kein Radar. |

Offene Frage an die Moderatoren (siehe `TODO.md`): Gesamtfreigabe der Mod, besonders Farm-Flächen.

## Prüfung je Funktionsprinzip (Stand 21.12.2026)
| Prinzip | Entscheidung | Grund |
|---|---|---|
| Menü-Klicks nach einem Tastendruck (Schnell-Reparatur, Requeue, Raid-Beitritt, Einlegen beim Crafting, Powder kombinieren, Handelsmarkt-Suche) | **nicht bauen** | unsere Regel „keine Klicks automatisieren“, Abschnitt 6 |
| Cutscenes/Dialoge automatisch überspringen | **nicht bauen** | drückt selbstständig Tasten |
| Chat-Befehle per Knopf (z. B. /stream) | erlaubt, wenn der Spieler klickt | Regel 2 erlaubt Chat-Automatik [Wahrscheinlich] |
| Inhalt offener Lagerseiten lesen und merken, durchsuchen | erlaubt (Lagerbuch) | liest nur, was offen ist; kein Klick, kein Blättern |
| Bank-Übersicht neben dem offenen Lager | erlaubt | nur Anzeige selbst geöffneter Seiten wie ein Inventory-HUD; kein Klick, kein Blättern, kein Sortieren [Wahrscheinlich] |
| Raid-Buch, Berufsziele, Einkaufsliste, eigenes HUD | erlaubt | reine Anzeige aus Daten, die Wynntils dem Spieler ohnehin zeigt [Wahrscheinlich] |
| Warnung vor Ablauf eigener Tränke/Totems, Haltbarkeit mit Ton und Einblendung | erlaubt | zeigt nur eigene Restzeiten, die das Spiel ohnehin anzeigt; WynnPath trinkt, zaubert und repariert nichts [Wahrscheinlich] |
| Stichwort-Einblendung aus dem Chat | erlaubt | wie der Chat-Ton; nur eigener Name und selbst gewählte Wörter [Wahrscheinlich] |
| Rechtsklick auf Spielernamen im Chat → Akte | erlaubt | eigener Klick, Abfrage nur an die offizielle API, nichts wird im Spiel gesendet [Wahrscheinlich] |
| Einkaufsliste neben dem Handelsmarkt | erlaubt | nur Anzeige der eigenen Liste; keine Suche, kein Klick, keine Marktdaten [Wahrscheinlich] |
| Chat-Zeilen ausblenden, Verlauf | erlaubt | nur eigene Anzeige, nichts wird gesendet [Wahrscheinlich] |
| Wurf-Bewertung, Item-Hintergründe, Identifizier-Balken | erlaubt | nur Anzeige von Werten, die im eigenen Item stehen; keine Klicks [Wahrscheinlich] |
| Rezepte und Vorschau neben dem Crafting-Tisch | erlaubt | liest nur die Plätze, legt nichts ein und startet nichts [Wahrscheinlich] |
| Reittier-Werte aus dem Tooltip, Futterplan neben dem Feeder | erlaubt | nur eigene Items, nur Anzeige [Wahrscheinlich] |
| Inhalt der selbst geöffneten Raid-Kiste zählen | erlaubt | nur im offenen Fenster, nach dem Raid; nimmt nichts, würfelt nichts neu, keine Drop-Meldung [Wahrscheinlich] |
| Uhren für eigene Fähigkeiten | erlaubt | nur eigene Anzeigen (Blood Pool, Pulver-Ladung, Abklingzeit, Totems); keine Gegner oder Mitspieler (`kampf-uhren.md`) [Wahrscheinlich] |
| Wegpunkt-Pakete in der Welt und als Text teilen | erlaubt | nur selbst gesetzte oder eingefügte Orte; nichts wird erkannt [Wahrscheinlich] |
| Karten neben der Charakter-Auswahl | erlaubt | nur Anzeige; gewählt wird mit dem eigenen Klick im Menü [Wahrscheinlich] |
| Angriffs-Uhr, Turm-Werte, Lichtsäule am nächsten Kriegsgebiet | erlaubt | aus Anzeigetafel und Turm-Balken, die der Server schickt; fester Ort, kein Radar [Wahrscheinlich] |
| Chatzeilen in der eigenen Anzeige ändern (stapeln, Links, Spoiler, echte Namen) | erlaubt | ändert nur die Anzeige, sendet nichts [Wahrscheinlich] |
| Bomben teilen, Shop anbieten | erlaubt | nur Text im Chatfeld; der Spieler schickt selbst ab [Wahrscheinlich] |
| Anzeigetafel ausblenden, eigenes Namensschild, GUI-Größe, Kamera ohne Frontansicht, TPS | erlaubt | reine Anzeige [Wahrscheinlich] |
| Erfolge, Rätsel, eigenes Bild im Hauptmenü, Item als Bild kopieren | erlaubt | läuft nur im eigenen Client [Wahrscheinlich] |
| Rand des Annihilation-Gebiets auf der eigenen Karte | erlaubt | fester Ort aus der offiziellen API; keine Linien in der Spielwelt [Wahrscheinlich] |
| Skillpunkt-/Baum-Loadouts nach Klick | erlaubt | ausdrücklich erlaubt (22.05.2025) [Sicher] |
| Daten von Fremd-Servern, Anmeldung mit Minecraft-Sitzung | **nicht bauen** | externe Abfragen nur WynnVentory und offizielle API |
| Items per Taste merken und nebeneinander vergleichen | erlaubt (Vergleichsplätze) | reine Anzeige aus Item-Daten, kein Eingriff [Wahrscheinlich] |
| Ton bei eigenem Namen/Stichwort im Chat | erlaubt (Chat-Ton) | liest nur Chat, der ohnehin ankommt, wie eine Chat-Bridge; keine Entity-/Drop-Erkennung [Wahrscheinlich] |
| Bomben-Uhr (eigene Welt) | erlaubt | liest nur Chat-Meldungen, die ohnehin ankommen; keine Fremd-Server, keine Liste anderer Welten (`bomben.md`) [Wahrscheinlich] |
| Eigene Karte (feste Orte, Städteliste, Gebiete, Wegpunkt per Klick; Taste M) | erlaubt | nur feste Orte aus der offiziellen API, kein Mob-/Spieler-/Truhen-Radar, keine Höhlen-Innenkarten [Wahrscheinlich] |
| Annihilation-Uhr | erlaubt | Chat-Ansage, die ohnehin ankommt, plus offizielle API `/v3/map/world-events` (für Anzeige gedacht); kein Mob-Radar, keine Fremd-Server (`annihilation.md`) [Wahrscheinlich] |
| Alte Items markieren | erlaubt | nur Anzeige im eigenen Inventar nach einer Namensliste aus dem Wiki (`legacy-items.md`) [Sicher] |
| Klassischer Tooltip | erlaubt | ändert nur die eigene Anzeige von Text, den der Server schon schickt [Sicher] |
| Build aus Item-Liste | erlaubt | liest die Zwischenablage nur auf Klick, kein Netz, kein Eingriff ins Spiel (`build-import.md`) [Sicher] |
| Bestenlisten anzeigen | erlaubt | offizielle API, Game Rule 20 [Sicher] |
