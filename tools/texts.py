"""Englische Namen und die Spielstil-Erklärungen (Englisch und Deutsch) für alle Builds."""

# Platzhalter in den Erklärungen: Zauber je Klasse
SPELLS = {
    'archer': dict(move='Escape', aoe='Arrow Bomb', main='Arrow Storm', guard='Arrow Shield'),
    'warrior': dict(move='Charge', aoe='Uppercut', main='Bash', guard='War Scream'),
    'mage': dict(move='Teleport', aoe='Meteor', main='Ice Snake', guard='Heal'),
    'assassin': dict(move='Dash', aoe='Spin Attack', main='Multihit', guard='Smoke Bomb'),
    'shaman': dict(move='Haul', aoe='Uproot', main='Totem', guard='Aura'),
}

NOUN_EN = {'archer': 'Archer', 'warrior': 'Warrior', 'mage': 'Mage', 'assassin': 'Assassin', 'shaman': 'Shaman'}

# Kürzel: (Name EN, Kurzbeschreibung EN, So spielt es sich EN, So spielt es sich DE)
COMMON = {
    'allround': ('All-round {noun}', 'Solid damage and enough health: for quests and the open world.',
                 'Lead with {main}, clear groups with {aoe}, keep {move} ready for emergencies. '
                 'No extreme strengths, no real weaknesses.',
                 'Mit {main} eröffnen, Gruppen mit {aoe} räumen, {move} für Notfälle bereithalten. '
                 'Keine extremen Stärken, keine echten Schwächen.'),
    'start': ('Beginner {noun}', 'Forgiving: lots of health, healing and mana. Start here.',
              'Open with {main}, throw {aoe} into groups and use {move} to get out when your health drops. '
              'You can afford mistakes, so learn the click combos in peace.',
              'Starte mit {main}, wirf {aoe} in Gruppen und nutze {move}, wenn dein Leben sinkt. '
              'Fehler sind erlaubt, lerne in Ruhe die Klick-Kombos.'),
    'tank': ('Immortal {noun}', 'Stand your ground and survive. For bosses you cannot beat otherwise.',
             'Stay in the fight, keep {guard} up and let your health regeneration work. '
             'Damage is modest: you win because you do not die.',
             'Bleib im Kampf, halte {guard} aktiv und lass deine Regeneration arbeiten. '
             'Der Schaden ist mäßig: du gewinnst, weil du nicht stirbst.'),
    'speed': ('Turbo {noun}', 'Everything on speed: run past it all. Great for quests and travel.',
              'Chain {move} with sprinting, hit whatever is in the way with {aoe} and keep moving. '
              'Fragile when you stand still.',
              'Verkette {move} mit Sprinten, räum im Vorbeilaufen mit {aoe} auf und bleib in Bewegung. '
              'Wer stehen bleibt, fällt schnell.'),
    'jump': ('Jumping {noun}', 'High up: jump height and movement spells, then strike from above.',
             'Jump, use {move} in mid-air and drop {aoe} on the enemies below. '
             'Fun for open areas with ledges, weak in tight caves.',
             'Springen, {move} in der Luft und {aoe} von oben auf die Gegner. '
             'Macht in offenem Gelände Spaß, in engen Höhlen weniger.'),
    'boom': ('Demolition {noun}', 'Enemies explode and take the group with them.',
             'Pull enemies close together, then hit them with {aoe}. One kill sets off the next. '
             'Best against packs, average against single bosses.',
             'Zieh die Gegner zusammen und triff sie mit {aoe}. Ein Kill löst den nächsten aus. '
             'Stark gegen Gruppen, mittelmäßig gegen einzelne Bosse.'),
    'gift': ('Poison {noun}', 'Hit once, run away, watch the poison work.',
             'Touch every enemy once, then avoid damage with {move} while the poison ticks. '
             'Slow but safe, and it keeps working while you dodge.',
             'Triff jeden Gegner einmal und weiche dann mit {move} aus, während das Gift tickt. '
             'Langsam, aber sicher: es wirkt, während du ausweichst.'),
    'dorn': ('Thorn {noun}', 'Whoever hits you hurts themselves: thorns and reflection.',
             'Gather enemies around you, keep {guard} up and let them damage themselves. '
             'Relaxed to play, weak against ranged enemies.',
             'Sammle Gegner um dich, halte {guard} aktiv und lass sie sich selbst verletzen. '
             'Entspannt zu spielen, schwach gegen Fernkämpfer.'),
    'nahkampf': ('Rapid-Fire {noun}', 'Barely any spells, just hard-hitting normal attacks. Easy to play.',
                 'Hold the attack button and keep your target in range; use {move} to stay on it. '
                 'No combo stress, very little mana needed.',
                 'Halte die Angriffstaste, bleib am Ziel und nutze {move}, um dranzubleiben. '
                 'Kein Kombo-Stress, kaum Mana nötig.'),
    'mana': ('Spellstorm {noun}', 'Mana never runs out: cast without a break.',
             'Cast {main} and {aoe} back to back; mana regeneration and lower spell costs carry you. '
             'You barely need normal attacks.',
             'Wirke {main} und {aoe} ohne Pause; Manaregeneration und günstige Zauber tragen dich. '
             'Normalangriffe brauchst du kaum.'),
    'glas': ('Glass Cannon {noun}', 'Maximum damage, almost no defence. Only if you dodge well.',
             'Strike first with {main}, finish with {aoe}, then leave with {move} before anything answers. '
             'A few hits kill you.',
             'Schlag zuerst mit {main} zu, beende mit {aoe} und verschwinde mit {move}, bevor etwas '
             'zurückschlägt. Wenige Treffer töten dich.'),
    'xp': ('XP Rusher {noun}', 'Level faster: XP bonus and speed to run circles at grind spots.',
           'Run a loop through a grind spot, tag groups with {aoe}, move on with {move} and repeat.',
           'Lauf Runden durch einen Grind-Spot, triff Gruppen mit {aoe}, weiter mit {move}, wiederholen.'),
    'loot': ('Treasure Hunter {noun}', 'More drops and emeralds from enemies and chests.',
             'Clear packs quickly with {aoe} and open every chest on the way. Damage is a bit lower, '
             'your bags are fuller.',
             'Räum Gruppen mit {aoe} weg und öffne jede Kiste am Weg. Etwas weniger Schaden, '
             'dafür vollere Taschen.'),
    'regen': ('Rainbow {noun}', 'All five elements at once. Colourful, skill-point hungry, fun.',
              'Spread skill points over all elements and use every spell you have. '
              'A style build, not the strongest one.',
              'Verteile Skillpunkte auf alle Elemente und nutze alle Zauber. '
              'Ein Stil-Build, nicht der stärkste.'),
}

OWN = {
    'archer-flucht': ('Escape Artist', 'Endless Escape: never get caught and shoot from the air.',
                      'Escape, shoot while airborne, escape again. Refill mana on the ground, never stay put.',
                      'Escape, aus der Luft schießen, wieder Escape. Am Boden Mana holen, nie stehen bleiben.'),
    'archer-smash': ('Sky Smasher', 'Jump high, Escape, bomb downwards: the smash archer.',
                     'Jump, Escape upwards, then fire Arrow Bomb straight down into the group.',
                     'Springen, mit Escape nach oben und dann Arrow Bomb senkrecht in die Gruppe.'),
    'archer-spezial': ('Special Marksman', 'Stay far away, one shot, one hit. For bosses.',
                       'Keep maximum distance, aim calmly and save mana for Arrow Bomb on the weak moment.',
                       'Maximaler Abstand, ruhig zielen und Mana für Arrow Bomb im richtigen Moment sparen.'),
    'warrior-wirbel': ('Whirlwind', 'Spin, spin, spin: sweep away groups.',
                       'Charge into the middle, chain Uppercut and Bash and keep turning with the pack.',
                       'Mit Charge in die Mitte, Uppercut und Bash verketten und mit der Gruppe drehen.'),
    'warrior-sturm': ('Thunder Warrior', 'Bash with lightning: short, heavy impacts.',
                      'Close in with Charge, spam Bash and step back before your health gets low.',
                      'Mit Charge ran, Bash spammen und zurückweichen, bevor das Leben knapp wird.'),
    'warrior-heiler': ('Guardian Angel', 'Heals and protects the group in raids.',
                       'Stay next to your team, use War Scream on cooldown and soak hits for them.',
                       'Bleib beim Team, nutze War Scream durchgehend und fang Schläge für die anderen ab.'),
    'mage-meteor': ('Meteor Thrower', 'One meteor, one empty room.',
                    'Keep distance, teleport to a clear angle and drop Meteor where enemies bunch up.',
                    'Abstand halten, in gute Position teleportieren und Meteor in die Ballung werfen.'),
    'mage-heiler': ('Fountain of Life', 'Heal is your weapon and saves your friends.',
                    'Heal often: it keeps everyone alive and hurts enemies. Ice Snake to slow what gets close.',
                    'Heile oft: das hält alle am Leben und schadet Gegnern. Ice Snake bremst, was nah kommt.'),
    'mage-frost': ('Frost Mage', 'Freeze enemies and finish them in peace.',
                   'Open with Ice Snake, step away with Teleport while they are slowed and repeat.',
                   'Mit Ice Snake beginnen, während sie langsam sind wegteleportieren, wiederholen.'),
    'assassin-oneshot': ('Strike Assassin', 'Sneak in unseen, one hit, gone.',
                         'Vanish, Dash behind the target, land your big hit and get out again.',
                         'Unsichtbar werden, mit Dash hinter das Ziel, großer Treffer, wieder weg.'),
    'assassin-rauch': ('Mist Master', 'Smoke bombs everywhere, enemies see nothing.',
                       'Cover the ground with Smoke Bomb and fight from inside the cloud.',
                       'Den Boden mit Smoke Bomb eindecken und aus der Wolke heraus kämpfen.'),
    'assassin-wirbel': ('Acrobat Diver', 'Combos of Dash, Leap and Spin, never on the ground.',
                        'Dash in, Spin Attack, jump out and come back from another side.',
                        'Mit Dash rein, Spin Attack, abspringen und von der anderen Seite wiederkommen.'),
    'shaman-totem': ('Totem Fortress', 'Place your totem, shield up, wait it out.',
                     'Set the Totem, fight around it and trigger Aura whenever it is ready.',
                     'Totem stellen, um es herum kämpfen und Aura zünden, sobald sie bereit ist.'),
    'shaman-tanz': ('Mask Dancer', 'Switch masks like in a ritual.',
                    'Haul between positions and switch masks to match the moment: attack, speed or safety.',
                    'Mit Haul die Position wechseln und die Maske zum Moment wählen: Angriff, Tempo, Schutz.'),
    'shaman-blut': ('Blood Pact', 'Health for damage. Risky and very strong.',
                    'Spend health for big hits and get it back through your Totem. Watch the red bar.',
                    'Leben für große Treffer ausgeben und über das Totem zurückholen. Behalte die rote Leiste im Blick.'),
    'shaman-heiler': ('Blood Healer', 'Heals the group with Totem and Aura, paid for with your own health.',
                      'Keep the Totem next to your team: Sacrificial Shrine turns your health into a Blood Pool '
                      'and Aura spends it to heal all allies. Stay behind the front line.',
                      'Totem beim Team halten: Sacrificial Shrine macht dein Leben zum Blood Pool, Aura gibt ihn '
                      'als Heilung an alle Verbündeten. Hinter der ersten Reihe bleiben.'),
}

# Archetyp: (So funktioniert er EN, DE)
ARCH_HOW = {
    'boltslinger': ('Boltslinger: huge numbers of arrows at close to mid range, damage comes in bursts.',
                    'Boltslinger: sehr viele Pfeile auf kurze bis mittlere Distanz, Schaden in Schüben.'),
    'sniper': ('Sharpshooter: long range and aimed power shots that hit very hard.',
               'Sharpshooter: große Reichweite und gezielte Schüsse, die sehr hart treffen.'),
    'trapper': ('Trapper: traps and beasts deal delayed damage and control the crowd.',
                'Trapper: Fallen und Bestien machen verzögerten Schaden und halten Gegner fest.'),
    'berserker': ('Fallen: the more danger you take, the harder you hit. High risk, high damage.',
                  'Fallen: je mehr Gefahr, desto härter schlägst du. Hohes Risiko, hoher Schaden.'),
    'monk': ('Battle Monk: fast close combat with combos and knockback.',
             'Battle Monk: schneller Nahkampf mit Kombos und Rückstoß.'),
    'tank': ('Paladin: takes huge hits and buffs allies with resistance.',
             'Paladin: steckt viel ein und stärkt Verbündete mit Widerstand.'),
    'priest': ('Light Bender: supports allies and grows stronger while healing.',
               'Light Bender: unterstützt Verbündete und wird beim Heilen stärker.'),
    'blitz': ('Riftwalker: very mobile, damage builds up the longer the fight lasts.',
              'Riftwalker: sehr beweglich, der Schaden wächst, je länger der Kampf dauert.'),
    'arcane': ('Arcanist: destructive burst damage, everything revolves around your mana.',
               'Arcanist: zerstörerischer Burst, alles dreht sich um dein Mana.'),
    'shadestepper': ('Shadestepper: hide, then strike at the right moment. Glass cannon.',
                     'Shadestepper: verstecken, im richtigen Moment zuschlagen. Glaskanone.'),
    'trickster': ('Trickster: clones and tricks confuse and control enemies.',
                  'Trickster: Klone und Tricks verwirren und kontrollieren Gegner.'),
    'acrobat': ('Acrobat: agile, combo-heavy and fast.',
                'Acrobat: wendig, kombolastig und schnell.'),
    'summoner': ('Summoner: totems and summons overwhelm enemies for you.',
                 'Summoner: Totems und Beschwörungen überrennen die Gegner für dich.'),
    'ritualist': ('Ritualist: switch states with masks and buff yourself and allies.',
                  'Ritualist: mit Masken den Zustand wechseln und dich und andere stärken.'),
    'bloodmagik': ('Acolyte: uses your own health to deal damage and support others.',
                   'Acolyte: setzt dein eigenes Leben ein, um Schaden zu machen und zu helfen.'),
}

ELEMENT_HOW = {
    'earth': ('Earth', 'Quake', 'Earth gear asks for Strength: hard critical-style hits and sturdiness.',
              'Erd-Ausrüstung braucht Stärke: wuchtige Treffer und Standfestigkeit.'),
    'thunder': ('Thunder', 'Storm', 'Thunder gear asks for Dexterity: more critical hits, very swingy damage.',
                'Donner-Ausrüstung braucht Geschick: mehr kritische Treffer, stark schwankender Schaden.'),
    'water': ('Water', 'Tide', 'Water gear asks for Intelligence: cheaper spells and steady mana.',
              'Wasser-Ausrüstung braucht Intelligenz: günstigere Zauber und stabiles Mana.'),
    'fire': ('Fire', 'Flame', 'Fire gear asks for Defence: you survive more and still deal solid damage.',
             'Feuer-Ausrüstung braucht Verteidigung: du hältst mehr aus und triffst solide.'),
    'air': ('Air', 'Gale', 'Air gear asks for Agility: speed, dodging and mobility.',
            'Luft-Ausrüstung braucht Agilität: Tempo, Ausweichen und Beweglichkeit.'),
}

TAG_KEY = {'Einsteiger': 'beginner', 'Stark': 'strong', 'Sicher': 'safe', 'Spaß': 'fun',
           'Farmen': 'farming', 'Element': 'element'}
