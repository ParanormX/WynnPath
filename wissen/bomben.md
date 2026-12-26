# Bomben (XP-/Loot-Boosts) – Stand 21.12.2026

## Was es gibt (Wiki)
Quelle: https://wynncraft.wiki.gg/wiki/Bombs (zuletzt bearbeitet 17.01.2025, gelesen 21.12.2026).
Combat XP (doppelte Kampf-XP, 20 min), Profession XP (20 min), Profession Speed (10 min), Loot (20 min),
Dungeon (10 min), Item, Scroll Charge, Ingredient, Party, Shout. Wirkung: für alle, die gerade **auf dieser Welt**
sind.

## Offizielle API
Keine Schnittstelle für aktive Bomben je Welt (docs.wynncraft.com/llms.txt, gelesen 21.12.2026). [Sicher]
`/v3/player?server=WC1` liefert nur Spieler je Welt, `/v3/map/world-events` nur Welt-Events ohne Welt-Feld.

## Was im Chat ankommt (eigene Spiel-Logs, 43 Dateien, 35 431 Chat-Zeilen, geprüft 21.12.2026)
Nur Bomben **der eigenen Welt**, mehrzeilig (Wynncraft-Schriftzeichen entfernt):
```
Combat Experience Bomb
<Name> has thrown a
Combat XP Bomb and everyone gets
Double XP for the next 20 minutes!
Thank <Name>
```
Kurzform bei manchen Arten: `<Name> has thrown a Profession Speed Bomb.`
Ende: `<Name> Combat Experience Bomb has expired!`
Keine einzige Zeile nennt Bomben auf **anderen** Welten. [Sicher für diese Logs]

## Folgerung für WynnPath
- „Alle Server mit aktuellem XP-Boost“ geht nur mit Daten von Fremd-Servern (gesammelte Spielermeldungen).
  Das verbietet unsere Regel (externe Abfragen nur offizielle API und WynnVentory). → **nicht bauen**.
- Möglich: Bomben auf der eigenen Welt aus dem eigenen Chat erkennen, mit Restzeit anzeigen und merken, auf
  welcher Welt man sie gesehen hat (verfällt nach Ablauf). [Wahrscheinlich erlaubt, liest nur eigenen Chat]
