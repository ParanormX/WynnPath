# Prüfliste fürs Spiel (Stand 0.30.0)

Alles hier ist gebaut und ohne Spiel getestet, aber **noch nie im Spiel gelaufen**. Geht etwas nicht: kurz
aufschreiben, was zu sehen war, am besten mit Bild. Bei Absturz reicht „abgestürzt um hh:mm“.

## 1. Zuerst (5 Minuten)
- [ ] Spiel startet, Hauptmenü erscheint, Beitritt klappt, kein Absturz
- [ ] Hub öffnet; einmalig kommt vorher „Neu in WynnPath 0.30.0“
- [ ] Wynntils-Menü öffnen: Buch mit dunklem Rahmen und goldenen Ecken, **jede Schrift gut lesbar**, Knöpfe sitzen richtig
- [ ] Inhaltsbuch öffnen: unser Abenteuerbuch mit zwei Spalten links und Detail-Tafel rechts; Klick verfolgt eine Quest, Mitte öffnet
      unsere Karte, Rechtsklick das Wiki; Suche, Filter, Sortieren und Blättern gehen; kein „Wynntils Menu“ am Rand
- [ ] Quest verfolgen **ohne** Wegpunkt zu setzen: Symbol mit goldenem Ring auf der großen und der kleinen Karte, weit weg am Rand
- [ ] Hub, eigener Build: kein Build verliert dauernd Leben
- [ ] Gildenprotokoll, Seefahrer, Item-Filter und Einstellungen je einmal öffnen: nichts lila-schwarz kariert, nichts versetzt
- [ ] Inventar: Items mit getönter Kachel, Stufen auf dunklem Schildchen, Haltbarkeit als Kästchen
- [ ] Leben- und Mana-Balken von Wynntils füllen und leeren sich richtig
- [ ] Hub › Werkzeuge › Handel: nach einem Verkauf steht er dort; „meine Angebote“ öffnen löscht die Markierungen
- [ ] Karte (M): Symbole ohne Kasten, scharf und auf jedem Untergrund erkennbar; kein lila-schwarzes Bild; unter der Maus größer
- [ ] Karte: Höhle östlich von Ragni (-622 71 -1567) heißt „Pigman Barbeque“ und zeigt Level, Länge, Schwierigkeit
- [ ] Karte (M): Städtenamen sind da, auch wenn die Gebiete (Namensschild) ausgeblendet sind; Glocke schaltet nur Städte
- [ ] Karte: von weitem hat jede Stadt ein Symbol mit Namen; Klick darauf zoomt hinein, die Orte stehen einzeln
- [ ] Kleine Karte oben links: Steinrahmen, dreht sich mit, N/O/S/W richtig, Pfeil zeigt nach oben, Zoom-Tasten gehen
- [ ] Kleine Karte: Wegpunkt weit weg setzen, Stern sitzt in der richtigen Richtung am Rand mit Entfernung
- [ ] **J** öffnet dieselbe Karte mit Gilden-Farben, **M** schaltet zurück, dieselbe Taste noch einmal schließt
- [ ] Lichtsäule am Ziel: schmal, Pfeile laufen nach oben, Farbe wie die Kachel; verschwindet kurz vor dem Ziel
- [ ] Fähigkeit benutzen: Kachel mit Item und Restzeit über der Leiste, Abdeckung sinkt
- [ ] Bomben-Liste rechts und Meldungen unten rechts auf dunklen Schildern, nichts doppelt, nichts überdeckt
- [ ] Reittier: zwei stehende Balken links; Zeitrennen: Schild mit Zeit und Punkten
- [ ] Lootrun: Leuchtfeuer, Missionen, Prüfungen und nächste Aufgaben lesbar und ohne Überlappung
- [ ] Quest verfolgen: Kachel mit Buch in der Welt, Name und Entfernung darunter; wegdrehen: goldener Pfeil am Bildrand
- [ ] Kompass oben rechts: Band läuft beim Drehen mit, N/O/S/W stimmen, Quest als gelber Strich; Quest-Zeile steht darunter
- [ ] Gebietsname als Steinschild unter der kleinen Karte
- [ ] `/wynnpath` und `/wynnpath help` funktionieren
- [ ] **M** öffnet unsere Karte, noch einmal M schließt sie; Ziehen ohne Flackern
- [ ] Links eine Stadt aufklappen, Ort anklicken: Wegpunkt mit Lichtsäule
- [ ] Bank: jede Seite einmal öffnen, Übersicht füllt sich, Scrollen ist weich
- [ ] Mit einem **wertlosen** Item an der Maus auf die Übersicht klicken: Es darf nicht herunterfallen

## 2. Items und Builds
- [ ] Wurf-Bewertung steht am Item; mit Shift links erscheint der Vergleich
- [ ] **Strg+C** auf ein Item im Inventar, dann in Discord oder Paint einfügen: Bild des Items
- [ ] Alte Items: Farbe und Form unter Optionen ändern; Hinweis „Vor einer Änderung gewürfelt“ nur bei alten Items
- [ ] Item identifizieren: Balken stimmen mit dem Ergebnis überein
- [ ] Auto-Skillen: Bei schon vergebenen Punkten kommt vorher der Hinweis auf 3 Ability Shards; ohne Shards bleibt der Baum unberührt
- [ ] Preis-Karte an einem Item: zweite Zeile heißt jetzt „Median-Angebot“
- [ ] Hub › Meine Ausrüstung: „Leben ≥ 50%“ umstellen, neu berechnen; beim Zeigen steht das Pulver für die Waffe
- [ ] Build-Editor: Teil, Pulver, Baum und Tome ändern, Schaden ändert sich
- [ ] Editor-Knopf „Chat“, Code in den Party-Chat, Rechtsklick darauf öffnet denselben Build

## 3. Chat
- [ ] Rechtsklick auf Spielernamen, auf ein Gilden-Kürzel `[ABC]` und auf normalen Text (kopiert)
- [ ] Optionen: „Wiederholte Zeilen stapeln“ an, dieselbe Zeile zweimal: „(×2)“
- [ ] Langer Link über zwei Zeilen ist ganz anklickbar
- [ ] `||Text||` im Gildenchat ist verdeckt und beim Zeigen lesbar
- [ ] Werkzeuge › Chat: Bomben an die Party. Der Text steht nur im Chatfeld, nichts geht von allein raus

## 4. Raid, Berufe, Reittier
- [ ] Raid: Räume, Zeit und Mitspieler stimmen; ein Fehlschlag zählt nicht als geschafft
- [ ] Raid-Kiste öffnen: Beute steht danach unter Werkzeuge › Raids
- [ ] Crafting-Tisch: Rezepte und Vorschau links; die Zutaten sitzen in den richtigen Plätzen
- [ ] Crafting-Rechner: Knopf „0-3 ★“ mehrmals klicken bis „Pulver“; Schaden je Element erscheint links
- [ ] Wer mag: billige Waffe mit einem Pulver herstellen. Stimmen Schaden und Haltbarkeit mit dem Rechner überein?
- [ ] Reittier-Fenster und Futtertrog: Werte und Plan passen
- [ ] Trank läuft ab: genau eine Warnung; Shaman-Uhren und Totem-Zeit stimmen

## 5. Gilde, Charakter, Ereignisse
- [ ] Charakter-Auswahl: Karten neben dem Menü, richtige Klassen und Level
- [ ] Wegpunkt-Paket „Parkour und Irrgärten“ hinzufügen und einen Eingang ansteuern: Stimmt der Ort?
- [ ] Eigener Wegpunkt aus einem Paket: Würfel sitzt genau auf dem Block, auch beim Laufen
- [ ] Werkzeuge › Gilde: Angriffe, Saison; im Krieg Turm-Werte und Lichtsäule
- [ ] Gildenbanner in der Akte sieht aus wie im Spiel
- [ ] Akte eines Spielers auf derselben Welt: Figur mit Skin; Knopf in Wynntils' Spielerfenster öffnet unsere Akte
- [ ] Nächste Annihilation-Ansage: Leiste oben, Ton 10 Minuten vorher, Kreis auf der Karte

## 6. Drumherum
- [ ] HUD: Werkzeuge › HUD › „Blöcke verschieben“, danach Fenstergröße ändern
- [ ] Erfolge: „Zahlen holen“ füllt die Karten; beide Rätsel lassen sich spielen
- [ ] Optionen: Anzeigetafel aus, GUI-Größe in Fenstern (danach wieder normal?), eigenes Namensschild
- [ ] Eigenes Bild `config/wynnpath/title.png` erscheint im Hauptmenü

## Hier bin ich am unsichersten
Strg+C-Bild, umbrochene Links, Plätze am Crafting-Tisch, Raid-Kiste, Gildenbanner mit schrägen Mustern, GUI-Größe in Fenstern.
