# Alte Items (nicht mehr erhältlich / entfernt)

Stand: 22.12.2026

## Fakten
| Punkt | Inhalt | Quelle | Sicherheit |
|---|---|---|---|
| Nicht mehr erhältlich | Wiki-Kategorie „Discontinued Items“: Items, die man nicht mehr bekommen kann, die aber im Spiel weiter funktionieren (vor allem Event-Belohnungen und Quest-Items umgebauter Quests); 40 Seiten | https://wynncraft.wiki.gg/wiki/Category:Discontinued_Items | [Sicher] |
| Entfernt | Wiki-Kategorie „Removed Content“ (385 Seiten: Items, Gegner, Händler, alte Quests) | https://wynncraft.wiki.gg/wiki/Category:Removed_Content | [Sicher] |
| Offizielle API | Item-Datenbank kennt kein Feld „legacy“ oder „entfernt“ | https://docs.wynncraft.com/modules/item-recipe/list-items.md | [Sicher] |
| Begriff „Legacy Items“ | eigene Wiki-Seite gibt es nicht (404) | https://wynncraft.wiki.gg/wiki/Legacy_Items | [Sicher] |

## Umsetzung in WynnPath (0.14.0)
- `tools/gen_legacy.py fetch data` holt beide Kategorien samt Wiki-Kategorien je Seite (`data/wiki_legacy.json`),
  `tools/gen_legacy.py data src/main/resources/assets/wynnpath` baut `legacy.json`.
- Aus „Removed Content“ nur Seiten, die das Wiki als Item einordnet (keine Gegner, Händler, Figuren); keine
  Seiten mit Versionszusatz „(1.14)“; keine Namen, die es heute in der offiziellen Item-Datenbank gibt.
- Ergebnis 22.12.2026: 65 Items (39 nicht mehr erhältlich, 26 entfernt).
- Anzeige: goldene Ecken im Platz, Zeile im Tooltip. Nur Anzeige, abschaltbar.
- Offen: Wynncraft-Items mit gleichem Namen wie ein altes Item, aber neuer Fassung (z. B. umgebaute Quest-Items)
  könnten falsch markiert werden. [Vermutung] Im Spiel prüfen.

## Umsetzung (0.24.0)
- Form und Farbe der Markierung wählbar (auch Verlauf und Regenbogen).
- Minecraft-Verzauberungen: gezeigt wird, was der Server im Item mitschickt; nichts wird ergänzt.
- „Vor einer Änderung gewürfelt“: Ein Wert liegt außerhalb der Spanne, die Wynntils heute für das Item kennt. Items mit
  festen Werten bleiben außen vor. [Wahrscheinlich] Ist die Item-Liste von Wynntils gerade veraltet, kann der Hinweis falsch sein.
