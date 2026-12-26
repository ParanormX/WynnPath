# Chat und Befehle

Stand: 22.12.2026. In der Mod: `Chat.java`, `ChatEdit.java`, `ChatNames.java`, `Suggest.java`, `Commands.java`.

| Punkt | Inhalt | Quelle | Sicherheit |
|---|---|---|---|
| Gildenchat | `/g <Nachricht>` | https://wynncraft.wiki.gg/wiki/Commands (Stand 17.04.2026) | [Sicher] |
| Partychat | `/p <Nachricht>` | ebenda | [Sicher] |
| Shop (Bomben) | `/use`, auch `store`, `buy`, `shop` | ebenda | [Sicher] |
| Spitzname | der Server nennt beim Zeigen „…'s real name is <Name>“ | eigene Beobachtung (0.16.0) | [Wahrscheinlich] |
| Lange Links | der Server bricht Nachrichten selbst um; ein Link, der länger als eine Zeile ist, wird mitten im Wort getrennt | Aufbau der Nachrichten | [Vermutung], im Spiel prüfen |
| Warteschlange | in 45 eigenen Spiel-Logs steht keine Meldung mit dem Platz; das Wiki hat keine Seite dazu | eigene Logs, Wiki | [Sicher], dass kein Beleg da ist |

## Umsetzung
- Bomben-Texte und `/use` legt WynnPath nur ins Chatfeld. Abschicken muss der Spieler mit Enter.
- Links werden nur anklickbar gemacht. Vor dem Öffnen fragt Minecraft wie immer nach und zeigt die ganze Adresse.
- Der kurze Build-Code (`WPB1.…!`, höchstens 240 Zeichen) enthält feste Kurznamen aus einer Prüfsumme der Item-Namen.
  Er enthält keine Tabellen anderer Build-Webseiten.
- TPS: Der Server schickt seine Spielzeit; Ticks je echter Sekunde über die letzten zwölf Meldungen.
