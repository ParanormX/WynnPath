# Gildenkrieg und Gilden-Saison

Stand: 22.12.2026. In der Mod: `War.java`, `Season.java`, Werkzeuge › Gilde, Akte › Gilde › Saison.
Quellen: Wiki „Guild War“ https://wynncraft.wiki.gg/wiki/Guild_War (Stand 16.11.2026), Wiki „Guild Seasons“
https://wynncraft.wiki.gg/wiki/Guild_Seasons (Stand 17.12.2026), offizielle API `guild/{name}` (44 Gilden, 22.12.2026).

| Regel | Wert | Sicherheit |
|---|---|---|
| Turm ohne Ausbau | 300.000 Leben, 10 % Abwehr | [Sicher] |
| Turm voll ausgebaut (Stufe 11) | 2.820.000 Leben, 90 % Abwehr | [Sicher] |
| Verbundenes eigenes Gebiet | je +30 % Leben und Schaden | [Sicher] |
| Hauptquartier | zusätzlich mindestens +50 %, je Gebiet im Umkreis von drei Verbindungen +25 % | [Sicher] |
| Wirksames Leben (EHP) | Leben × Bonus / (1 − Abwehr) | [Wahrscheinlich] |
| Nach einer Eroberung | 10 Minuten nicht angreifbar | [Sicher] |
| Saison-Wertung je Stunde | 120 × Faktor je Gebiet, Anteile 3 / 2 / 1 / 0,9 / 0,8 / … ab dem 22. Gebiet 0,2 | [Sicher] |
| Eroberung | 40 × Faktor | [Sicher] |
| Saison-Faktor | meist 1,5 / 2 / 3 / 5 / 10, von Hand gesetzt | [Wahrscheinlich] |
| Belohnungen nach Wertung | 31 Stufen von 1 bis 5.000.000 SR, Liste in `Season.java` | [Sicher] |

Die Schätzung auf der Gildenkarte zeigt nur die Spanne „ohne Ausbau – alles auf 11“. Den wirklichen Ausbau eines
Gebiets nennt weder die Karte noch die API. Beim Hauptquartier sind die weiteren Gebiete im Umkreis nicht mitgezählt.

## Banner in der API
`banner` = `base` (Farbe), `tier`, `structure`, `layers` [{`colour`, `pattern`}]. Farb- und Musternamen sind ältere Namen
(„SILVER“ = Hellgrau, `RHOMBUS_MIDDLE` = heute `rhombus`). Umsetzung in `Season.pattern`; alle geprüften Namen gibt es in
Minecraft 26.4 [Sicher]. Diagonale Muster kamen in der Stichprobe nicht vor: Zuordnung [Vermutung].
