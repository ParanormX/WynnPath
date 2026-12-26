# Offizielle Wynncraft-API (v3)

Quelle: https://docs.wynncraft.com/ (gelesen 21.12.2026). Neueste Version: **v3.7.3 vom 14.12.2026**
(https://docs.wynncraft.com/changelog). Index aller Seiten: https://docs.wynncraft.com/llms.txt
Entwickler-Discord für Ankündigungen: https://discord.gg/nUFD9xX. V1/V2 sind veraltet.

## Grundlagen
- Basis: `https://api.wynncraft.com/v3`
- Auth optional. Ohne Token = Guest. Mit Token: `Authorization: Bearer <token>`.
  Token im Account-Dashboard (`wynncraft.com/account/dashboard?section=dev`), max. 3, Wert nur einmal sichtbar.
  Für öffentliche Programme wird ein „Public-Mode-Token“ empfohlen. Tokens nie weitergeben.
- Rate-Limits je Bucket (SHARED, PLAYER, GUILD, ITEMS, LEADERBOARDS, MAP):
  **Guest 50/min, mit Token 120/min**. Header `RateLimit-Limit/-Remaining/-Reset/-Bucket`.
  Überschritten → 429 `TooManyRequest`; Wartezeit aus `RateLimit-Reset`.
- Fehlerformat: `{"error": "...", "detail": "...", "code": 400}`.

## Für WynnPfad wichtige Endpunkte
| Endpunkt | Cache | Nutzen |
|---|---|---|
| `GET /item/database?page=N` (`&fullResult` als Flag ohne Wert) | 1 h | Alle Items: Anforderungen, IDs (min/raw/max), Grundschaden, Angriffstempo, Pulverplätze, Major IDs, Set |
| `POST /item/search` (Body: query, type, tier, attackSpeed, levelRange, identifications, majorIds) | 1 h | Gezielte Suche |
| `GET /item/search/{query}` | 1 h | Schnellsuche, Liste, 404 wenn leer |
| `GET /item/metadata` | 3 min | Gültige Filterwerte |
| `GET /item/sets` | 2 min | Set-Boni je Teilezahl (`bonuses`, `parts`) |
| `GET /item/recipe/database` (`?full_result`) | 1 h | Crafting-Rezepte |
| `GET /ability/tree/{klasse}` und `/ability/map/{klasse}` | 1 h | Ability-Baum (Knoten, Kosten, Links, Locks, Archetypen) |
| `GET /aspects/{klasse}` | 1 h | Aspects mit Stufen |
| `GET /classes`, `/classes/{name}` | 1 h | Klassen und Archetypen |
| `GET /player/{name}/characters/{uuid}` | 2 min | Charakterdaten (nur wenn der Spieler sie freigibt) |
| `GET /leaderboards/types` | 10 min | Liste der Bestenlisten (21.12.2026: 90 Namen, u. a. `combatGlobalLevel`, `totalGlobalLevel`, `professionsGlobalLevel`, `playerContent`, `combatSoloLevel`, `<beruf>Level`, `grootslangCompletion`, `orphionCompletion`, `colossusCompletion`, `namelessCompletion`, `frumaCompletion`, `guildLevel`, `guildTerritories`, `guildWars`, `guildTotalRaids`, `guildSeason0…34`) |
| `GET /leaderboards/{typ}?resultLimit=N` | 10 min | Plätze als Objekt mit Platz-Nummer als Schlüssel (`"1"`…); Standard 100 |
| `GET /map/locations/markers` | – | Kartenmarker `{name, icon, x, y, z}` (x/y/z als Text); Symbole u. a. `Content_GrindSpot.png` (29), `Content_BossAltar.png` (15), `Content_Cave.png` (160), `Content_Dungeon.png` |
| `GET /map/gathering-nodes` | – | Sammelstellen `{x, y, z, angle, level, type (NODE/WALL/CORNER), resource}`, 16 787 Einträge (21.12.2026) |

Bestenlisten-Eintrag Spieler: `name, uuid, score, metadata, restricted, previousRanking`, optional `prefix,
characterType, characterUuid, characterData`. Verborgene Spieler: `restricted: true`, `name`/`uuid` = „redacted“
(geprüft 21.12.2026). Gilden (Legacy, z. B. `guildLevel`): `name, prefix, level, xp, territories, wars, created,
banner`, kein `score`. Quellen: docs.wynncraft.com/modules/leaderboards/*.md, gelesen 21.12.2026.

Charakter im Detail (geprüft 21.12.2026): `type, nickname, level, totalLevel, playtime, quests (Liste),
dungeons {total, list}, raids {total, list: Raidname→Anzahl}, professions {beruf: {level, xpPercent}},
skillPoints {strength, dexterity, intelligence, defence, agility}, deaths, mobsKilled, restrictions,
removedStat`. Achtung: `restrictions.characterDataAccess: false` heißt **nicht**, dass alles fehlt; maßgeblich ist
`removedStat` (Liste der weggelassenen Felder).

Für die Akten geprüft (22.12.2026, live):
- `player/{name}`: `ranking` und `previousRanking` {Bestenliste: Platz}; `globalData` mit `raids`, `guildRaids`, `dungeons`
  (je `{total, list}`; verdorbene Dungeons heißen „Corrupted <Name>“).
- `guild/…`: `raids`, `seasonRanks` {Nr.: {rating, finalTerritories}}; je Mitglied `online, server, lastJoin, contributed,
  contributionRank, joined, globalData` (`currentGuildRaids`, `guildRaids`).
- `leaderboards/types` ist ein JSON-**Array**. Weitere Typen: `<raid>SrPlayers`, `<raid>SrGuilds`, `<raid>SrGPlayers`,
  `professionsSoloLevel`, `totalSoloLevel`, `globalPlayerContent`, `warsCompletion` und je Spielmodus `<modus>Content`.
- Statistik-Seiten: `wynncraft.com/stats/player/<Name>` und `/stats/guild/<Name>` antworten mit 200, auch bei erfundenen
  Namen [Wahrscheinlich richtige Adresse].
- `map.json` kennt 153 Quest-Startpunkte, aber nicht alle Quests → „offene Quests“ sind dort nur ein Teil.

Item-Felder: Pflicht `displayName, internalName, type, subType, icon, tier`; optional `attackSpeed, averageDps,
restriction, dropRestriction, set, requirements (level, classRequirement, strength…, quest), majorIds,
powderSlots, identifications, base`. IDs sind entweder fester Wert oder `{min, raw, max}`.
Kein Feld für Fundort/Droprate (nur `droppedBy` bei Zutaten laut Changelog).

## Änderungen, die WynnPfad betreffen
- v3.7.3 (14.12.2026): Quest-Namen sind jetzt Anzeigenamen („Realm of Light II - Taproot“ → „Taproot“).
  Betrifft `requirements.quest`. Unsere Daten in `data/` stammen von vorher → beim nächsten Abzug prüfen.
- v3.5 (23.07.2025): Token-System, Zugriffsregeln für Spielerdaten (`characterBuildAccess`).
- v3.6 (04.04.2026): „Fruma Expansion“.

## Regeln
Bots außerhalb des Spiels über die öffentliche API sind laut Game Rule 20 erlaubt. Daten speichern ist
erlaubt, aber nicht, um Zugriffsregeln von Spielern zu umgehen.
