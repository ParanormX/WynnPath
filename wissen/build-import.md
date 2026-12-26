# Build-Import aus kopierten Item-Listen

Stand: 22.12.2026

## Fakten
| Punkt | Inhalt | Quelle | Sicherheit |
|---|---|---|---|
| Link-Inhalt | Der Link eines Build-Planers im Netz (WynnBuilder) speichert nur eigene Nummern der Seite (Item-, Tome-, Aspect-IDs, Binärformat in Base64), keine Namen | https://github.com/wynnbuilder/wynnbuilder.github.io/blob/master/ENCODING.md | [Sicher] |
| Lizenz der Seite | GPL-3.0 (Code und ID-Tabellen) | GitHub-API `repos/wynnbuilder/wynnbuilder.github.io` | [Sicher] |
| Teilen-Text | Knopf „Copy for sharing“ kopiert den Link plus eine Zeile je Item: `> Name`, Pulver in Klammern, Reihenfolge Helm, Brust, Hose, Schuhe, Ring, Ring, Armband, Kette, Waffe | eigener Test im Browser, 22.12.2026 | [Sicher] |

## Entscheidung
- Den Link selbst entschlüsseln hieße, die ID-Tabellen der Seite (GPL-3.0) mitzuliefern: nicht gemacht.
- WynnPath liest stattdessen die kopierte Item-Liste (nur Namen = Fakten) und gleicht sie mit der offiziellen
  Item-Datenbank ab. Nichts geht ins Netz.
- Skillpunkte rechnet WynnPath selbst; Ability-Pfad, Elemente und Gewichte kommen vom ähnlichsten WynnPath-Build
  derselben Klasse (meiste gleiche Items in den hohen Stufen). Unterhalb des höchsten Item-Levels gilt dessen Weg.
- Test (SmokeTest): Mage-Liste mit Warp, Polyglot, Libra … → Klasse Mage, Level 117, Vorlage „Singularity Riftwalker“.
