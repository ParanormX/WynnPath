# Klassen, Archetypen, Rollen und Fruma-Design

Stand: 21.12.2026

## Klassen und Archetypen [Sicher]
Quelle: offizielle API `https://api.wynncraft.com/v3/classes/<klasse>` (abgerufen 21.12.2026, Rohdaten in
`data/api-2026-12-21/classes/`), Archetyp-Texte aus `/v3/ability/tree/<klasse>` (`tree_<klasse>.json`).
Die API liefert je Klasse Lore und Gesamt-Schwierigkeit (1–3), je Archetyp Schwierigkeit, Schaden,
Verteidigung, Reichweite und Tempo (je 1–3). In der Mod: `classes.json` (Generator `tools/gen_classes.py`).

| Klasse (API-Name) | Waffe | Schwierigkeit | Archetypen (Schwierigkeit · Schaden/Vert./Reichw./Tempo) |
|---|---|---|---|
| Archer (Hunter) | Bogen | 1/3 | Boltslinger 1 · 3/1/2/3 · Sharpshooter 2 · 3/1/3/2 · Trapper 2 · 2/2/2/2 |
| Warrior (Knight) | Speer | 2/3 | Fallen 2 · 3/2/2/2 · Battle Monk 1 · 2/2/2/3 · Paladin 2 · 2/3/2/1 |
| Mage (Dark Wizard) | Zauberstab | 1/3 | Riftwalker 1 · 3/1/2/3 · Light Bender 2 · 2/2/3/2 · Arcanist 3 · 3/1/3/2 |
| Assassin (Ninja) | Dolch | 2/3 | Shadestepper 2 · 3/2/1/3 · Trickster 2 · 2/2/3/2 · Acrobat 3 · 2/2/2/3 |
| Shaman (Skyseer) | Relik | 3/3 | Summoner 1 · 3/2/2/2 · Ritualist 2 · 3/2/1/3 · Acolyte 3 · 3/1/2/3 |

API-Kurztexte (englisch, in `classes.json`, deutsch übersetzt): z. B. Paladin „Steadfast holy protector …
(Resistance, Buffs)“, Light Bender „support allies and become stronger as they heal (Support, Buffs)“,
Acolyte „use their own health to support others and deal damage (Support, Damage)“.

## Heilung je Klasse [Sicher für die genannten Knoten]
Quelle: Ability-Baum-Texte der API (21.12.2026).
- Shaman: `Regeneration` (Totem heilt alle Spieler im Radius) und `Sacrificial Shrine` (Acolyte: Totem zieht
  Leben in den Blood Pool, Aura heilt damit alle Verbündeten). Beide schließen sich gegenseitig aus.
- Warrior: Paladin (Buffs, Widerstand), Mage: Light Bender (Heal) – laut API-Archetyp-Texten.
- Archer und Assassin: kein Archetyp ist laut API auf Heilung/Support ausgelegt → WynnPfad zeigt dort keinen
  Heiler-Build (bewusst nicht erfunden).

## Rollen in WynnPfad [Sicher, eigene Einteilung]
Keine Spieldaten, sondern unsere Einteilung nach dem, worauf ein Build optimiert (Gewichte `W(...)` in
`tools/gen_builds.py`), berechnet in `Data.Role.of`: Heiler (heal ≥ 2), Tank (hp ≥ 2,2 oder def ≥ 0,9),
Zauber-Spam (mana ≥ 2 und cost ≥ 2), Normalangriff (main ≥ 2,5 oder Angriffstempo), Glaskanone
(weapon ≥ 4, hp ≤ 0,2), Farmen, Tempo, Allround (hp ≥ 1,5, spell ≥ 2, weapon ≥ 3), sonst Schaden.
Neu in 0.7.0: „Allround-<Klasse>“ je Klasse (auf dem laut API einfachsten Archetyp; beim Assassinen sind
Shadestepper und Trickster gleich schwer, wir nehmen Shadestepper) und „Blutheiler“ (Shaman, Acolyte).

## Fruma als Design-Vorbild [Wahrscheinlich]
Quellen (21.12.2026):
- MassivelyOP, „Wynncraft: Fruma …“ (https://massivelyop.com/?p=580798): Fruma ist die große Erweiterung,
  Endgame-Region.
- Forum Wynncraft, Spieler-Eindrücke (https://forums.wynncraft.com/posts/3716292/ und
  https://forums.wynncraft.com/threads/the-question-of-fruma-a-meandering-examination.324890/): Fruma wirkt
  „imperial“, mit asiatisch angehauchter Architektur; Thema Licht gegen Dunkel.
- Fan-Modpack „The Faded Court“ (https://www.modpackindex.com/modpack/155064/wynncraft-the-faded-court):
  Thema „closed walls and imperial elegance“.
- Kritik an zu „glatten“ Wynncraft-Oberflächen (Wynngineer's Vision, https://modrinth.com/resourcepack/wynngineers-vision):
  zu poliert wirkt billig/„corporate“ → WynnPfad bleibt bei dunklem Lack, Gold und Pixel-Ornamenten.
[Vermutung] Ein offizielles Fruma-Design-Dokument gibt es nicht; die Gestaltung ist unsere Interpretation:
dunkler Pflaumen-Lack, Goldrahmen mit Eckwinkeln und Rauten, Rosé als Zweitfarbe, treibender Goldstaub.
