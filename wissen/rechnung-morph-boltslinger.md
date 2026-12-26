# Rechnung: Morph-Set gegen die beste Alternative (Boltslinger Donner/Luft)

Eigene Rechnung, 21.12.2026, keine externe Quelle. Werkzeug: `tools/optimize.py` (Aufruf
`python -I tools/optimize.py data/api-2026-12-21`). Daten: API v3.7.3, Abzug `data/api-2026-12-21/`.

## Annahmen
- Baum: fester Boltslinger-Baum (Stand 18.12.2026, Liste `BASE_TREE`). Daraus abgeleitet [Sicher, aus API-Text]:
  Arrow Storm 40 % neutral + 5 % Donner je Pfeil, Windstorm −12 % neutral, −3 % Donner, +2 % Luft,
  Nimble String −10 % neutral → je Pfeil **18 % neutral, 2 % Donner, 2 % Luft**. Thunder Mastery +1–8 / +10 %,
  Air Mastery +3–4 / +15 %. Kosten Arrow Storm 35 − 5 = 30.
- Schaden: Formel aus `Judge.profile` (Skillpunkt-Kurve, Crit über Geschick, Element-% auf den Elementanteil,
  Raw-Spell-Damage flach). Guardian Angels zählt nicht mit (nur der Hauptzauber). Keine Pulver.
- Skillpunkte: `min_assigned` (Anzieh-Reihenfolge, Waffen-SP zählen nicht), höchstens 100 je Skill von Hand.
  Rest nach größtem Schadensgewinn verteilt.
- Mana [Vermutung]: Mana-Wert aus `Judge.profile` (25 + Mana Regen + 0,8 × Mana Steal, Int-Bonus, Kostenrabatt)
  muss mindestens so hoch sein wie beim Bezugs-Set auf Level 80 (Maelstrom, Morph-Steel/-Iron/-Gold/-Topaz/
  -Emerald/-Ruby, Illuminite, Neon) = 59,8. Ob das im Spiel reicht, ist nicht belegt.
- Leben [Vermutung]: mindestens die Hälfte des Bezugs-Sets auf Level 80 (5730 → 2865), sonst gewinnen
  Glaskanonen (z. B. Overclocker-Set mit 775 Leben). Die Tabelle je Stufe ändert sich dadurch nicht.
- Stufe = oberes Level der Stufe (z. B. 81–90 rechnet mit Level 90 und 178 Skillpunkten). Ohne Fabled/Mythic.

## Ergebnis je Stufe (Schaden relativ zu „alle verfügbaren Morph-Teile“)
| Stufe | Voll-Morph | Morph −1 Teil | Beste Lösung | Morph-Teile | Leben (Voll-Morph → Beste) | Bogen der besten |
|---|---|---|---|---|---|---|
| 61–70 | 0 % (5 Teile) | +4,7 % | +4,7 % | 4 | 4555 → 3415 | Maelstrom |
| 71–80 | 0 % (6 Teile) | +14,2 % | +14,2 % | 5 | 5725 → 3405 | Maelstrom |
| 81–90 | 0 % (7 Teile) | +6,8 % | **+71,5 %** | 0 | 7255 → 6925 | Spiritshock |
| 91–100 | 0 % (8 Teile) | +17,9 % | **+94,7 %** | 0 | 11565 → 3605 | Cluster |
| 101–110 | 0 % (8 Teile) | +18,1 % | **+94,4 %** | 0 | 11615 → 3655 | Cluster |
| 111–120 | 0 % (8 Teile) | +7,9 % | **+102,3 %** | 0 | 11665 → 8405 | Spiritshock |

Ohne Morph gibt es bis Level 80 keine Lösung, die das Mana hält. Mit nur 80 % Mana-Bedingung liegt ohne Morph
schon auf 71–80 vorne (+54 %, Overclocker + Thunder Sanctuary), dann aber mit nur 775 Leben.

## Bögen ab 81 (Rest der Ausrüstung jeweils bestmöglich)
| Bogen | mit 7 Morph-Teilen (81–90) | ohne Morph (81–90) | ohne Morph (111–120) |
|---|---|---|---|
| Maelstrom (Lv 70) | 3088 | keine Lösung (Mana) | keine Lösung |
| Spiritshock (Lv 81) | 3495 | **7064** | **8771** |
| Sourscratch (Lv 82) | 3095 | 6677 | 8391 |
| Aersectra (Lv 83) | 2799 | 5113 | 6867 |
| Thunderlock (Lv 86) | 2096 | 3991 | 5665 |
| Cluster (Lv 99) | – | – | 8615 |
| Epoch (Mythic, Lv 102) | – | – | – (zu wenig Leben; ohne Lebensgrenze 8590) |

## Deutung
- [Wahrscheinlich] Morph lohnt sich bis Level 80 vor allem wegen des Manas. Danach gewinnen Donner-Teile mit
  viel Donner-% (Thunder Sanctuary +90 %, Tesla, Diamond Static) plus Spiritshock deutlich.
- [Sicher, innerhalb dieser Rechnung] Spiritshock schlägt Maelstrom ab 81: +13 % mit Morph; ohne Morph hält
  Maelstrom das Mana gar nicht. Wer bei vollem Morph bleibt, fährt mit Zero (Lv 87) am besten (4028).
- [Vermutung] Der Abstand ab 81 ist in Wirklichkeit kleiner: Guardian Angels (35 % neutral + 15 % Luft) fehlt,
  Morph gibt viel mehr Leben, und die Mana-Formel ist grob.
