# Crafting und Pulver

Quellen (gelesen 22.12.2026): Wiki Crafting https://wynncraft.wiki.gg/wiki/Crafting, Ingredients
https://wynncraft.wiki.gg/wiki/Ingredients, Professions https://wynncraft.wiki.gg/wiki/Professions, Powders
https://wynncraft.wiki.gg/wiki/Powders; Rezepte und Zutaten: offizielle API (`data/api-2026-12-22/recipes.json`,
`data/api-2026-12-21/items_full.json`).

## Crafting
| Regel | Wert | Sicherheit |
|---|---|---|
| Zutaten je Item | bis zu 6, Level der Zutat höchstens Level des Rezepts | [Sicher] |
| Gecraftete Waffen | Tempo Slow, Normal oder Fast bei gleichem Schaden pro Sekunde | [Sicher] |
| Pulverplätze | 1 (Lv 1–30), 2 (31–70), 3 (71–105) | [Sicher] |
| Materialstufe | T2 = +25 %, T3 = +40 %, nach Materialmenge gewichtet | [Sicher] |
| Haltbarkeit | unter 50 % sinken die Werte, bei 0 bleiben 10 % | [Sicher] |
| Verlust an Haltbarkeit | je 1 Punkt: Slow 15 Angriffe / 9 Zauber, Normal 20 / 12, Fast 25 / 15 | [Sicher] |
| Verbrauchsgüter | gleiche Art überschreibt die vorige | [Sicher] |
| XP je Herstellung | Grund-XP je Rezept stehen im API-Feld `xp`; laut Wiki „slightly random“, Zutaten geben Bonus, Formel dafür nicht belegt | [Sicher] / – |
| Erfolg beim Sammeln | 70 % + 2 % je Level über der Anforderung, höchstens 90 % | [Sicher] |
| Raffinieren | Stufe 1 89 %, Stufe 2 10 %, Stufe 3 1 % | [Sicher] |

## Pulver als Zutat
Quellen: Wiki „Powders“ (Stand 22.11.2026, Spalte „Additional Effects When Crafting“), Wiki „Version 2.1“ (Stand 09.11.2026),
Community-Dokument „A complete guide to damage calculation in Wynncraft“ (Stand 30.04.2021, Abschnitte 3.2 und 6.2)
https://hppeng-wynn.github.io/wynnfo/pdfs/Damage_calculation.pdf. Alle gelesen am 22.12.2026.

| Regel | Wert | Sicherheit |
|---|---|---|
| Wofür | Waffen, Rüstung, Schmuck; nicht für Essen, Tränke, Schriftrollen | [Sicher] |
| Wirkung | seit 2.1 halb („half as effective“); im Wiki steht an der Zeile mit Schaden **und** Umwandlung „Normal Effects are halved“ | halbiert [Sicher], auch die Umwandlung [Wahrscheinlich] |
| Haltbarkeit | −49/−67/−84/−105/−126/−147/−168 (Stufe I–VII), nicht halbiert | [Sicher] |
| Mindestwert im Skill | ab Stufe III +10/20/28/36/44, nicht halbiert | [Sicher] |
| Schmuck | nur Haltbarkeit und Mindestwert, keine Abwehr | [Sicher]; dass auch kein Leben dazukommt: [Wahrscheinlich] |
| Waffe, Ablauf | Platz für Platz (links nach rechts, oben nach unten): Anteil des **noch übrigen** neutralen Schadens wandern, abgerundet; dann mittlerer Pulverschaden dazu; am Ende je Element × 0,9 und × 1,1, abgerundet | [Wahrscheinlich]: 2021 an einer echten Waffe geprüft, seitdem halbiert |
| Tempo | Rezeptwurf × Material (abgerundet), dann × 2,05/2,5 (Fast) bzw. × 2,05/1,5 (Slow), abgerundet; Pulver danach. Schnelle Waffen haben darum mehr vom Pulver | [Wahrscheinlich] |
| Rüstung | halbes Leben, halbe Abwehr, halber Abzug beim vorigen Element | [Sicher], Runden siehe unten |
| Runden der halben Werte | gerechnet: je Pulver abgerundet, wie bei anderen Zutaten. Kann je Pulver etwa 1 Punkt daneben liegen | [Vermutung] |
| Verstärkung durch das Raster | gerechnet: keine. Der belegte Ablauf nennt keinen solchen Faktor | [Vermutung] |
| Mindestlevel je Stufe | gilt laut Wiki fürs Aufbringen; ob auch als Zutat, steht nirgends. Der Rechner sperrt nichts | – |

Pulver in den Plätzen einer gecrafteten Waffe rechnet der Build-Editor wie bei normalen Waffen; das Dokument von 2021 beschreibt
dafür einen anderen Ablauf (erst die aufgebrachten, dann die Zutaten-Pulver). Ob das noch gilt, ist nicht belegt.

## Pulver-Specials (Stufen I = 4+4 bis VII = 7+7)
Quake 240–480 %, Chain Lightning 200–350 %, Curse und Courage 10–25 % (4 s), Courage-Treffer 110–200 %,
Wind Prison 100–250 %.

## Zutaten-Raster und Wurf (`Craft.java`, gelesen 22.12.2026)
Quellen: Wiki „Meta-Ingredients“ https://wynncraft.wiki.gg/wiki/Meta-Ingredients (Stand 30.06.2026), Vorlage
„EffectivenessGrid“, „Weaponsmithing“, „Alchemism“, „Cooking“, „Scribing“, „Professions“ (XP Chart), Bild
https://wynncraft.wiki.gg/wiki/File:Crafting_Interface.PNG (von 2019).

| Regel | Wert | Sicherheit |
|---|---|---|
| Raster | 2 Spalten × 3 Zeilen; Wirkungen left/right/above/under/touching/notTouching zählen zusammen | [Sicher] |
| above/under | gilt für alle Plätze in der Spalte, nicht nur den direkten Nachbarn; schräg zählt als „not touching“ | [Sicher] |
| Was verstärkt wird | Werte und Skill-Mindestwerte; nicht Haltbarkeit, Dauer oder die Raster-Wirkung anderer Zutaten | [Sicher] |
| Unter 0 % | Wirkung kehrt sich um | [Sicher] |
| Runden | immer nach unten (+1 bei 150 % bleibt +1, −1 wird −2) | [Sicher] |
| Waffenschaden | je Wurf 0,9- bis 1,1-fach des Rezeptwerts, abgerundet; 79 von 80 Speer-/Dolch-Zeilen im Wiki treffen genau, die 80. weicht nur bei der Haltbarkeit ab | [Sicher] |
| Rezeptwert gilt für | Tempo Normal (2,05 Schläge/s): DPS passt damit zum Mittel echter Items auf Lv 53 | [Wahrscheinlich] |
| Verbrauchsgut ohne Zutaten | 3 Ladungen, heilt, Dauer 3 s (Essen 60 s) | [Sicher] |
| Verbrauchsgut mit Zutaten | keine Heilung, Ladungen 1/2/3 (Lv 1–30/31–70/71–105) plus Zutaten | [Sicher] |
| Materialfaktor vor den Zutaten auf Haltbarkeit/Dauer | gerechnet: Grundwert × Faktor, dann Zutaten dazu | [Wahrscheinlich] |
| Verteilung der Würfe | gerechnet: jede Zutat würfelt einzeln, jeder Wert ihres Bereichs gleich wahrscheinlich | [Vermutung] |
| Fenster am Crafting-Tisch | Material in Spalte 1 (Zeile 1 und 2), Zutaten in Spalte 3 und 4 (Zeile 1 bis 3); aus dem Bild gemessen | [Wahrscheinlich] |
| XP je Berufs-Level | 131 Stufen, `data/beruf-xp.txt` | [Sicher] |

Drei Zutaten (Giant Teratoma, Angel's Blessing, Rusty Spurs) haben in der API vertauschte Grenzen; der Rechner dreht sie um.
