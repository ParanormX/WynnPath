# Datenquellen der Mod (Herkunft jeder Datei)

Stand: 21.12.2026. Regel: nur offizielle Daten (Wynncraft-API v3, Wynncraft-Wiki) oder eigene Arbeit. Keine
Datensammlungen anderer Mods (Datenbankrecht, Urheberrecht). Copyright (c) 2026 WynnPath.

| Datei (`src/main/resources/assets/wynnpath/`) | Quelle | Erzeugt mit |
|---|---|---|
| `builds.json` | eigene Rechnung (Optimierer) auf den Item-Daten der offiziellen API `/item/database` | `tools/gen_builds.py`, `tools/optimize.py` |
| `classes.json` | offizielle API `/classes`, `/ability/tree`, `/ability/map` | `tools/gen_classes.py` |
| `tomes.json` | offizielle API `/item/database` (Typ tome) | `tools/gen_tomes.py` |
| `spots.json` – Grind-Spots | Positionen: offizielle API `/map/locations/markers` (Symbol `Content_GrindSpot.png`); Namen und Level: Wiki-Seite „Caves“, Abschnitt Grind Caves (`data/wiki_grind_caves.json`), nur wenn ≤ 60 Blöcke vom offiziellen Marker | `tools/gen_spots.py` |
| `spots.json` – Material-Stellen | offizielle API `/map/gathering-nodes` und Material-Items aus `/item/database` | `tools/gen_spots.py` |
| `spots.json` – Hotspots, Zutaten | Spawnpunkte `droppedBy` der Zutaten aus `/item/database` | `tools/gen_spots.py` |
| `spots.json` – weitere Grind-Orte | Spieler-Guides mit Quelle je Eintrag (`tools/community_spots.json`), nur Ortsangaben (Fakten) | `tools/gen_spots.py` |
| `areas.json`, `resources.json` | aus denselben offiziellen Daten abgeleitet | `tools/gen_spots.py` |
| `altars.json` | Wynncraft-Wiki (`wissen/boss-altaere.md`); die API kennt 15 Marker `Content_BossAltar.png` | von Hand |
| `editor.json` | offizielle API `/ability/tree`, `/ability/map`, `/aspects`, `/item/database` (Abzug 21./22.12.2026); Sonderfälle in `FIX` von Hand aus den Beschreibungen | `tools/gen_editor.py` |
| `ingredients.json` | offizielle API `/item/database` (Zutaten) | `tools/gen_editor.py` |
| `legacy.json` | Wynncraft-Wiki, Kategorien „Discontinued Items“ und „Removed Content“ (`data/wiki_legacy.json`, 22.12.2026), nur Namen (`wissen/legacy-items.md`) | `tools/gen_legacy.py` |
| `courses.json` | Wynncraft-Wiki, Infobox der 38 Höhlen-Seiten (`data/wiki_courses.json`, 22.12.2026), nur Name, Eingang, Level (`wissen/parkour-und-irrgarten.md`) | von Hand ausgelesen |
| Texturen | eigene Pixel-Grafik | `tools/make_icons.py`, `tools/make_class_icons.py` |

## Wechsel am 21.12.2026
Bis 0.10.0 kamen Grind-Spot-Namen/-Level und die Material-Stellen aus dem Daten-Zwischenspeicher einer
Abhängigkeit (MIT-Lizenz, Namensnennung nötig). Seitdem direkt aus der offiziellen API und dem Wiki. Ergebnis:
Material-Stellen identisch (56), Grind-Spots gleiche Positionen; 9 Marker ohne Wiki-Namen heißen „Grind Spot“
bzw. „Grind Spot near <Ort>“, ihr Level ist geschätzt (~, mittlerer Fehler der Schätzung: 4 Level).

## Neuer Abzug (0.26.0)
`python -I tools/fetch_api.py data` holt alles nach `data/api-JJJJ-MM-TT` (Kennung nur „WynnPath“, höchstens 40 Abfragen je
Minute). Geprüft am 22.12.2026: Items, Sets und der Archer-Baum inhaltlich gleich wie im Abzug vom 21.12.2026.

## Offen
- Wiki-Liste Grind Caves: 23 von 32 Zeilen nur aus einer Zusammenfassung gelesen, nicht wörtlich; doppelte
  Koordinaten bei Mushroom Plain/Haunted Pirate Landing und Skittering Cave/Blackstring Clearing (Wiki-Fehler?).
  Weil nur Treffer ≤ 60 Blöcke neben einem offiziellen Marker zählen, wirken falsche Zeilen nicht.

## Karte (0.13.0, 21.12.2026)
| Datei | Herkunft |
|---|---|
| `assets/wynnpath/map.json` | `tools/gen_map.py` aus `data/v3_guild_list_territory.json` (`/v3/guild/list/territory`, nur Name + Rechteck, keine Gilden) und `data/v3_map_locations_markers.json` (`/v3/map/locations/markers`) |
| `map.json` – Städte (0.17.0) | `tools/gen_map.py`: Ansammlungen von mindestens 7 Händlern, Diensten und Stationen (Abstand ≤ 70 Blöcke) aus denselben Markern, benannt nach dem Gebiet. Abweichende Namen aus dem Wiki (22.12.2026): Thanos, Pirate Cove, Aldorei Town [Wahrscheinlich], Dogun's Retreat, Bucie, Aelumia Safe Zone (Seiten „Aelumia Safe Zone“, „Territories“), Isle of Fiction (Seite „Banished Merchant“) |
| `map.json` – Höhlen (0.28.1) | Positionen: offizielle Marker, dort heißen alle nur „Cave“. Name, Level, Länge, Schwierigkeit: Wiki https://wynncraft.wiki.gg/wiki/Caves samt Einzelseiten (Seitenstand 08.12.2026, gelesen 24.12.2026), geholt mit `tools/gen_caves.py` nach `data/wiki_caves.json`, zugeordnet in `tools/gen_map.py`: bis 47 Blöcke sicher, bis 105 Blöcke als „Name vermutet“ (7 Stück). 156 von 160 haben einen Namen. Die Wiki-Liste hat einzelne Zahlendreher, darum zählt auch der Ort der Einzelseite. Weitere rund 60 Wiki-Höhlen ohne offiziellen Marker zeigen wir nicht (keine Höhlen-Karten laut Regeln) |
| Kartensymbole | normale Minecraft-Bilder aus dem Spiel des Nutzers, nicht in der JAR; dazu 16 eigene Zeichnungen (`tools/make_mapicons.py`, `textures/map/`). Zuordnung und Farben von uns (`MapIcons`). Das Server-Paket von Wynncraft ersetzt einige der Item-Bilder |
| Geländebild | **nicht** in der JAR: zur Laufzeit aus dem Kartendienst von Wynntils (`Services.Map`), den Wynntils ohnehin lädt. Die offizielle API bietet keine Kartenbilder (docs.wynncraft.com/llms.txt, 21.12.2026); map.wynncraft.com hat keine dokumentierte Schnittstelle. [Sicher] |

Offen: ob es eine offizielle Quelle für Kartenbilder gibt, die wir direkt nutzen dürfen (beim Moderator fragen).

## quests.json (0.24.0)
49 Quests, die auf der offiziellen Karte keinen Startpunkt haben. Quelle: Wiki-Kategorie „Quests“ (`data/quests.csv`), ohne
Seiten aus „Removed Content“ und ohne Event-Quests. Erzeugt mit `tools/gen_quests.py`. [Wahrscheinlich]: Das Wiki
markiert entfernte Quests nicht immer sofort.

## Öffentliche Fassung (0.30.0)
Volltexte aus dem Wiki und Builds aus Spieler-Guides sind nicht enthalten. Aus dem Wiki stammen nur Fakten (Namen, Koordinaten,
Level, Listen), Quelle: Wynncraft Wiki, https://wynncraft.wiki.gg. Alle 167 Builds sind selbst berechnet.
