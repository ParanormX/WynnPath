# Annihilation (großes Weltereignis)

Stand: 22.12.2026

## Fakten
| Punkt | Inhalt | Quelle | Sicherheit |
|---|---|---|---|
| Was | großes Weltereignis am Corruption Portal (Roots of Corruption), ab Kampflevel 30, Gruppen bis 10 | https://wynncraft.wiki.gg/wiki/Annihilation | [Sicher] |
| Wie oft | etwa alle 3 Tage, alle Welten gleichzeitig | Wiki: Annihilation, Prelude to Annihilation | [Wahrscheinlich] |
| Dauer | „Long (20m)“ | https://wynncraft.wiki.gg/wiki/World_Events | [Wahrscheinlich] |
| Offizielle API | `GET https://api.wynncraft.com/v3/map/world-events`, Eintrag „Prelude to Annihilation“ (Level 105, LONG); Feld `schedule` = nächster Start, aber nur innerhalb eines 15-Minuten-Fensters, sonst `null` | https://docs.wynncraft.com/modules/map/list-world-events.md, Abruf 22.12.2026 (70 Ereignisse) | [Sicher] |
| Chat-Ansage | zwei Nachrichten: „Hateful echoes erupt from the Portal. Wynn faces Annihilation.“ und „Prepare to defend the province at the Corruption Portal in 3h 59m!“ | eigene Spiel-Logs (43 Dateien), Wiki „Prelude to Annihilation“ | [Sicher] |
| Ansage-Zeitpunkte | 3h 59m, 1h 59m, 59m 59s, 29m 59s, 19m 59s, 9m 59s vorher (Logs) | eigene Spiel-Logs | [Sicher] |
| Ort | Mitte 315 / 31 / −1291, Radius 48; Treffpunkt 350 / 29 / −1291; Belohnung 348 / 29 / −1292 | offizielle API `/v3/map/world-events`, Abruf 22.12.2026 | [Sicher] |
| Abstand | zwei eigene Termine aus Ansagen: 17.12.2026 18:59 und 21.12.2026 02:25, also 3 Tage 7 h 26 min; passt zu „around once every 3 days“ im Wiki | eigene Spiel-Logs, Wiki | [Vermutung], nur ein Abstand gemessen |

## Umsetzung in WynnPath (0.14.0)
- `Anni.java`: Startzeit aus der Chat-Ansage (Zeilen zusammengefügt), dazu alle 5 Minuten die offizielle API
  (nur im Spiel und nur bei eingeschalteter Uhr; Guest-Limit 50/min wird weit unterschritten).
- HUD-Zeile über der Bomben-Uhr ab 4 Stunden vorher, rot unter 10 Minuten, „jetzt“ bis 20 Minuten nach Start.
- Werbung im Chat („we do raids, annihilation …“) wird nicht als Ansage gelesen (Muster braucht
  „Corruption Portal in …!“).
- Nicht gebaut: Zusagen, Gruppen-Abstimmung oder Zonen über Fremd-Server.

## Umsetzung (0.24.0)
- Leiste oben, Ton vor dem Start, Rand des Gebiets auf der WynnPath-Karte, Treffpunkt als Wegpunkt, Text für Gilde oder Party
  (landet nur im Chatfeld).
- Schätzung: letzter bekannter Termin plus mittlerer Abstand der eigenen Beobachtungen (ohne genug Daten 3 Tage 7 h 26 min).
  Sie heißt überall „geschätzt“ und entfällt, wenn der letzte Termin mehr als drei Abstände her ist.
