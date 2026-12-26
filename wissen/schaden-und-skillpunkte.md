# Schaden, Skillpunkte, Pulver, Mana

Quellen (gelesen 21.12.2026):
- Forum-Guide „How Damage is Calculated – Fruma Edition“ (euouae, Item Team, inoffiziell), Thread 320808,
  https://forums.wynncraft.com/goto/post?id=3687910 – Stand 10.03.2026
- Wiki Skill Points https://wynncraft.wiki.gg/wiki/Skill_Points (27.04.2026)
- Wiki Powders https://wynncraft.wiki.gg/wiki/Powders (22.11.2026)
- Wiki Identifications https://wynncraft.wiki.gg/wiki/Identifications (07.12.2026)
- Wiki Mana https://wynncraft.wiki.gg/wiki/Mana (18.10.2023, vermutlich veraltet)
- WynnBuilder `js/damage_calc.js` https://github.com/wynnbuilder/wynnbuilder.github.io
- Wiki-Seite „Damage“ existiert nicht mehr (404).

## Skillpunkte
- 2 Punkte je Level, max. 200 (ab Level 101). Verteilbar: 2 × (Level − 1), höchstens 200.
- Je Skill manuell max. 100, mit Items wirksam bis 150 (darüber wirkungslos).
- Kurve „Skala S“: 1 → 1,0 %, 10 → 9,5 %, 50 → 39,9 %, 100 → 65,0 %, 150 → 80,8 %.
| Skill | Wirkung | Maximum bei 150 |
|---|---|---|
| Stärke | Gesamtschaden (multiplikativ) + Erde-% | 80,8 % |
| Geschick | Crit-Chance (Crit = +100 % Schaden, addiert sich zur Stärke) + Donner-% | 80,8 % |
| Intelligenz | Max-Mana + Wasser-%; Zauberkosten −(S × 0,619) | 80,8 % / Kosten −50 % |
| Verteidigung | weniger erhaltener Schaden + Feuer-% (S × 0,867) | 70,0 % |
| Agilität | Ausweichen (−90 % Schaden) + Luft-% (S × 0,951) | 76,8 % |
- SP-Boni auf Waffen (und gecrafteten Items) zählen nicht für die Anforderungen anderer Teile.
  Für normale Rüstung/Schmuck widersprechen sich Wiki-Seiten leicht. Equip-Reihenfolge nirgends belegt.

## Schadensformel (pro Treffer, vereinfacht)
1. Basis: Melee = Grundschaden inkl. Pulver; Zauber = Grundschaden × Treffer/s der **Basis**-Angriffsgeschwindigkeit
   (Attack-Speed-IDs wirken nicht auf Zauber).
2. Umwandlungen (Neutral-Anteil skaliert, Element-Anteil wird umgewandelt).
3. Element-Zusätze (Mastery-Knoten, flach).
4. Additiv je Element: 1 + Skill-% + Item-% + Pulver-Specials + Mastery-%; dann Raw-IDs dazu.
5. Multiplikativ: Normal × (1 + Stärke-%); Crit × (1 + Stärke-% + 1 + CritDmg-%). Party-Buffs stapeln nicht.
6. Durchschnitt: (1 − c) · normal + c · crit, c = Geschick-%.

Treffer pro Sekunde: Super Fast 4,3 · Very Fast 3,1 · Fast 2,5 · Normal 2,05 · Slow 1,5 · Very Slow 0,83 · Super Slow 0,51.

## Pulver
- Mindest-Itemlevel je Stufe: I 1, II 5, III 15, IV 25, V 40, VI 55, VII 70.
- Umwandlung Neutral→Element je Stufe I–VII: Erde 17/21/25/31/38/46/52 · Donner 9/11/13/17/22/28/32 ·
  Wasser 13/15/17/21/26/32/38 · Feuer 14/16/19/24/30/37/44 · Luft 11/14/17/22/28/35/42 (%).
- Rüstung: Leben je Stufe 5/10/20/30/45/60/75, dazu eigene Element-Abwehr und Malus auf das nächste Element.
- Specials (Waffe, 2 Pulver ab IV gleichen Elements): Quake, Chain Lightning, Curse, Courage, Wind Prison.
  Rüstung: Rage, Kill Streak, Concentration, Endurance, Dodge.

## Mana
Basis 100, Max-Mana mit Intelligenz und Items, gedeckelt bei 400. Mana-/Life-Steal „/3s“, je Treffer
Anteil 1 / (3 × Treffer/s). Zauberkosten: Basis → Int-Rabatt → Raw-Kosten-IDs → %-Kosten-IDs, min. 1.

Nachgelesen 23.12.2026:
- Natürliche Regeneration: „5 units per second“ (https://wynncraft.wiki.gg/wiki/Mana, zuletzt bearbeitet 18.10.2023) [Vermutung,
  alt]. Ob sie mit Max-Mana oder Intelligenz steigt oder im Kampf anders ist, nennt keine gelesene Seite.
- Mana-Regeneration (/5s) auf Items: keine Skalierung beschrieben (https://wynncraft.wiki.gg/wiki/Identifications, 07.12.2026).
- Mana-Steal: der angegebene Wert über drei Sekunden durchgehendes Treffen; nicht bei friedlichen Mobs (dieselbe Seite).
- Derselbe Zauber mehrmals schnell hintereinander kostet jedes Mal mehr (dieselbe Seite). Höhe und Beginn stehen dort nicht.
- Folge: Die Mana-Bedingung im Optimierer („nicht schlechter als jetzt“) bleibt eine Annahme, bis jemand im Spiel misst.

## Abgleich mit WynnPfad (`Judge.java`)
| Punkt | Mod | Recherche | Urteil |
|---|---|---|---|
| Skillpunkt-Kurve | geometrisch, r = 0,9908, Deckel 150 → 80,8 % | 80,8 % bei 150 | [Sicher] passt |
| Crit | (1 + Str + Dex × (1 + CritDmg)) | gleiche Struktur (Guide/WynnBuilder) | [Sicher] passt |
| Feuer-/Luft-% aus Def/Agi | × 0,867 / × 0,951 (seit 0.26.0, vorher volle Kurve) | × 0,867 / × 0,951 | [Sicher] passt |
| SP-Budget | 2 × (Level − 1), max. 200 | gleich | [Sicher] passt |
| SP-Boni der Waffe für Anforderungen | ausgenommen | ausgenommen | [Sicher] passt |
| Leben/Mana/Erhalt | grobe Gewichte | Formeln oben | [Vermutung] reicht für ein Urteil, keine exakten Werte |

## Dauer-Nachteile (0.29.0, 24.12.2026)
Quelle: https://wynncraft.wiki.gg/wiki/Identifications (Stand der Seite 07.12.2026, gelesen 24.12.2026).
- [Sicher] „Raw Health Regen“ wirkt alle **4 Sekunden**. Ein Minus zieht dauernd Leben ab. Beispiel: der Bogen „Zero“ mit
  −210 kostet etwa 52 Leben pro Sekunde, mehrere solche Teile zusammen entsprechend mehr.
- [Sicher] „Life Steal“ kann beim Normalangriff Leben geben oder nehmen.
- [Sicher] „Percent Health Regen“ ändert nur den festen Wert, nicht die natürliche Regeneration.
- Nicht belegt: was unter −100 % passiert und ob die natürliche Regeneration ein Minus ausgleicht. Beim Speer „Apocalypse“
  (−87 bis −162 %) sagt der Item-Text, er ziehe seinem Träger langsam Leben ab
  (https://wynncraft.wiki.gg/wiki/Apocalypse, Stand 12.08.2026). [Vermutung] Unter −100 % kippt ein Plus ins Minus;
  die Mod rechnet vorsichtig so und zählt jedes Minus voll.

Grenzen für **selbst gerechnete** Builds (`tools/gen_builds.py` und `tools/optimize.py`, `burden`; im Spiel `Judge.burden`):
| Wert | Grenze | Urteil |
|---|---|---|
| Lebensregeneration, Lebensraub, Mana-Regeneration (Summe aller Teile) | nicht unter 0 (Mana nur in den Python-Rechnern) | [Sicher] Minus schadet dauernd |
| Einzelnes Teil | nie mehr als 1 % von (60 × Level + 100) Leben je Takt Abzug und nie −100 % Regeneration oder weniger, auch nicht ausgeglichen (`drains`) | [Vermutung] eigene Setzung: Fehlt ein anderes Teil, verliert der Spieler sonst Leben |
| Tempo | nicht unter −15 % | [Vermutung] eigene Setzung |
| Leben | mindestens 60 % des Üblichen der Stufe, Glaskanonen 40 % | [Vermutung] eigene Setzung |

„Üblich“ = Grundleben plus je Platz der Median der erhältlichen Teile der letzten 20 Level. `Judge.warnings` zeigt Nachteile
rot an.

## Ergänzung für den Build-Editor (`Damage.java`, 22.12.2026, derselbe Forum-Guide, Thread 320808)
- Flache Mastery-Zusätze gelten nur für Elemente, die im Treffer schon vorkommen.
- Raw-IDs werden mit der gesamten Umwandlung malgenommen; elementares und allgemeines Raw verteilt sich anteilig.
- Multiplikatoren werden einzeln malgenommen. Stärke-Boosts (Fortitude 40, Vengeful Spirit 20, Aerial Ace 35, Armour
  Breaker 30) und Schwächungen des Gegners stapeln nicht: nur der höchste zählt. Ausnahmen u. a. Noxious Gas,
  Emboldening Cry mit Pressure (10 % + 8 %), Judgement.
- Pulver desselben Elements werden zusammengefasst, Reihenfolge nach dem ersten Vorkommen.
- Geprüft: Rechenbeispiel „Botched Experiment“ des Guides stimmt überein (Erde 291,3 / Feuer 395,0) [Sicher].
- Nicht enthalten: Major-IDs, Aspekte, Elementabwehr der Gegner. Das steht so auch im Editor.
- Beschreibungen der Fähigkeiten: Der Schaden jedes Knotens passt zur Summe „Total Damage“ der API (`tools/gen_editor.py`).

## Wurf-Bewertung (`Weigh.java`, 22.12.2026)
Eigene Rechnung, keine fremde Skala. Jeder veränderliche Wert eines Teils wird einmal auf den schlechtesten und einmal auf
den besten Wurf gestellt (Bereiche: Wynntils aus der offiziellen API), der Rest auf Mitte. Je mehr sich Schaden, Leben,
Mana usw. des Builds dadurch ändern, desto größer das Gewicht; die Ziel-Achse des Builds zählt dreifach (wie in `Judge`,
wo das Ziel zuerst entscheidet). Gesamtwert = Summe aus Gewicht × Wurf-Prozent. [Vermutung]: Der Faktor 3 ist gesetzt,
nicht gemessen. Werte, die `Judge` nicht kennt (z. B. Dornen, Reflektieren, Major-IDs), haben Gewicht 0.
