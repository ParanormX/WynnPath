# Reittier füttern (Futtertrog / Feeder)

Stand: 21.12.2026. Hauptquelle: Wynncraft-Wiki „Mounts“ https://wynncraft.wiki.gg/wiki/Mounts (zuletzt
bearbeitet 18.12.2026, oldid 174096). Ergänzend Forum (Spieleraussagen, nicht offiziell):
https://forums.wynncraft.com/threads/mount-questions.324105 (April 2026),
https://forums.wynncraft.com/threads/what-materials-to-use-for-leveling-your-mounts.325192/ (Juli 2026).
In der Mod: `Mount.java`, Hub › Farmen › „Reittier-Futter“.

## Belegt (Wiki)
- Gefüttert wird im Gehege-Menü (Enclosure): Feeder rechtsklicken, Handwerks-Material in die Plätze neben dem
  Sattel legen. 5 Plätze, 7 mit Silverbull-Abo. Gefressen wird immer das linke Material der Schlange.
- Material darf getauscht werden, ohne dass der Timer neu startet, solange eins drin bleibt. Alles raus = Timer neu.
- Material, dessen Sammel-Level über dem höchsten Einzelwert des Reittiers liegt, geht nicht.
- Zeit je Futter hängt vom **Durchschnitts-Limit** ab (Summe der 8 Limits / 8, aufgerundet):

| Ø-Limit | Material | Hearty Kibble |
|---|---|---|
| 10 | 1 min | 1 min |
| 12 | 5 min | 7 min |
| 13 | 15 min | 20 min |
| 14 | 30 min | 40 min |
| 15 | 1 h | 1 h 20 min |
| 16 | 2 h | 2 h 40 min |
| 17 | 3 h | 4 h |
| 18 | 4 h | 5 h 20 min |
| 19 | 5 h | 6 h 40 min |
| 20+ | 6 h | 8 h |

- Powerups „Increased Appetite I/II/III“ verkürzen die Zeit bis zum nächsten Füttern um 5/10/15 min.
- Energie sinkt beim Reiten. Bei 0: etwas langsamer, kein Leveln über Powerups mehr. Füttern füllt Energie auf
  (Menge nicht angegeben). Energie steht im Tooltip und als grüner Balken links am Bildschirm.
- Züchten: Ø-Limit mindestens 20 (nicht gerundet), dauert 6 Stunden.

## Nicht belegt
- Ø-Limit 11 fehlt in der Tabelle → Mod nimmt den Wert von 12 und schreibt „geschätzt“ [Vermutung].
- Wann der Tag für den Zeitrennen-Bonus wechselt. Die Haken in der Mod richten sich nach dem eigenen Datum.
- Höhe des Zucht-Bonus auf Limit und Potenzial.

## Regel-Prüfung
Uhr per Klick gestartet, eine Chat-Zeile lokal beim Ablauf. Seit 0.21.0 liest die Mod zusätzlich den Tooltip der eigenen
Reittier-Items (Inventar, selbst geöffneter Feeder). Kein Klick im Menü, nichts wird eingelegt → erlaubt nach
`regeln-wynncraft.md` [Wahrscheinlich].

## Futterwerte, Limits, Zeitrennen, Zucht (0.21.0, `Stable.java`, `MountScreen.java`)
Quellen, gelesen 22.12.2026: Wiki „Mounts“ (18.12.2026), „Time Trials“ (13.12.2026), „Hearty Kibble“, „Sugarcrunch
Kibble“, „Nosweat Nuggets“, „Golden Blend“ (13.12.2026). Daten: `tools/gen_mounts.py` → `mounts.json`
(112 Materialien, 7 Sorten Kibble, 19 Zeitrennen).

| Regel | Sicherheit |
|---|---|
| Neues Reittier: Level 1, Limit 10, Maximum 30 je Wert, Potenzial 240 = Summe der acht Maxima | [Sicher] |
| Reiten hebt das Level bis zum Limit, Futter das Limit bis zum Maximum, Zucht das Maximum | [Sicher] |
| Zucht: Ø-Limit des ersten Reittiers ≥ 20, 6 h, beide Eltern weg; es zählen die Limits der Eltern, nicht die Maxima | [Sicher] |
| Zeitrennen: Tagesbonus ab Rang B, einmal je Reittier und Tag | [Sicher] |
| Trog läuft offline weiter: Begrüßung „… finished eating while you were offline“ im eigenen Spiel-Log | [Sicher] |
| Futterplan: immer das Futter mit dem größten Nutzen je Minute; gut, aber nicht als kürzester Weg bewiesen | [Vermutung] |
| „Stygian Sprint“: keine Startposition im Wiki | – |
