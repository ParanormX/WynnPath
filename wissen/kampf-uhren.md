# Kampf-Uhren (eigene Fähigkeiten)

Stand: 22.12.2026. In der Mod: `Combat.java`, HUD-Blöcke „fight“ und „hunted“, Totem-Block, Test `tools/PlanTest.java`.
Quellen: Fähigkeitentexte der offiziellen API (`editor.json`, siehe `datenquellen.md`), Wiki „Powders“
https://wynncraft.wiki.gg/wiki/Powders (Stand 22.11.2026), Wiki „Special Gamemodes“ (Stand 20.06.2026).

| Uhr | Dauer | Woran die Mod es erkennt | Sicherheit |
|---|---|---|---|
| Blood Sorrow (Schamane) | 5 s, mit Aspekt +1/+1/+2 s | eigener Blood-Pool-Balken fällt beim Schleichen auf einen Schlag um die Kosten | Dauer [Sicher], Erkennung [Wahrscheinlich] |
| Curse (Wasser-Pulver-Special) | 4 s, 8 Blöcke, 10–25 % mehr Schaden | eigene Pulver-Ladung springt von voll auf leer, Waffe bleibt gleich | Dauer [Sicher], Erkennung [Wahrscheinlich] |
| Provoke (Krieger) | 1,5 s, Sperre 4 s | Abklingzeit-Anzeige von Wynntils | [Sicher] |
| Radiance (Krieger) | 8 s, Sperre 15 s, mit Aspekt +1/+1,65/+2 s | Abklingzeit-Anzeige von Wynntils | [Sicher] |
| Totem außer Sicht | Rest der bekannten Laufzeit | Totem verschwindet, während man mehr als 24 Blöcke weg ist: Uhr läuft weiter | Grenze 24 Blöcke [Vermutung] |
| Gejagt-Modus | – | Spielmodus-Zeichen des eigenen Charakters | außerhalb der Städte PvP mit ±10 Level [Sicher] |

Die Uhren zeigen, dass man selbst ausgelöst hat. Ob ein Gegner getroffen wurde, weiß die Mod nicht und zeigt sie nicht.
Die API nennt die Stufen mancher Aspekte durcheinander; `EditorData` ordnet sie nach der nötigen Anzahl.
