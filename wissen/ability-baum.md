# Ability-Baum automatisch setzen: was dabei passiert

Stand: 22.12.2026. Copyright (c) 2026 WynnPath.

| Punkt | Beleg | Sicherheit |
|---|---|---|
| Ability Shards: 3 Stück öffnen den Baum zum Ändern oder setzen ihn zurück | Wiki „Ability Shards“ (Stand 30.05.2026), „Ability Tree“ (Stand 28.04.2026) | [Sicher] |
| Quellen für Shards: Quest „Recover the Past“ (6, einmalig), tägliche Belohnung (2), tägliche Aufgaben (1 je Klasse), wöchentliche (3), Raids (1–3), Handelsmarkt | Wiki „Ability Shards“ | [Sicher] |
| Wynntils 5.0.0-beta.4 vergleicht freie mit allen Ability-Punkten. Ist einer vergeben, setzt es den Baum **ganz zurück** und klickt alles neu | Bytecode von `AbilityTreeContainerQueries.applyAbilityTreeLoadout`, Menütext „Available Points: x/y“ | [Sicher] |
| Läuft der Effekt „Tree Manipulation“, ist das Zurücksetzen gratis (Shift-Klick) | derselbe Code; Spiel-Log 21.12.2026, 22:09: „Has Tree Manipulation resetting tree via shift click“, danach 13 Fähigkeiten gesetzt | [Sicher] |
| Ohne den Effekt nimmt Wynntils 3 Shards aus dem Inventar, ohne Rückfrage; hat man weniger, bricht es ab | derselbe Code; Spiel-Log 21.12.2026, 23:46: „insufficient ability shards (need 3)“ | [Sicher] |
| Neue Fähigkeiten mit freien Punkten im Menü selbst anklicken braucht keine Shards | Folgt aus dem Wiki: Shards braucht nur Ändern und Zurücksetzen | [Wahrscheinlich] |

## Folge für WynnPath (0.26.0)
- Auto-Skillen sagt vorher, dass 3 Shards verbraucht werden, und wartet auf einen zweiten Klick.
- Ohne Shards bleibt der Baum unberührt; WynnPath nennt die Fähigkeiten zum Selbstklicken.

## Skillpunkte
Mit Wynntils beta.3 brach das Laden am 19.12.2026 mit „Unexpected container opened“ ab. Mit beta.4 lief es am 21.12.2026
mehrfach durch: Der Ability-Baum startet nur, wenn die Skillpunkte vorher fertig sind, und er startete. [Sicher]
Der Dateiname im Mods-Ordner sagt noch „beta.3“, in der Datei und im Spiel-Log steht 5.0.0-beta.4.
