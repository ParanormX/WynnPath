"""Erzeugt classes.json: Klassen und Archetypen aus der offiziellen Wynncraft-API.

Quelle: https://api.wynncraft.com/v3/classes/<klasse> (Lore, Schwierigkeit, Werte je Archetyp 1-3) und
die Archetyp-Texte aus /v3/ability/tree/<klasse> (tree_<klasse>.json). Die deutschen Texte sind unsere
Übersetzung der englischen API-Texte, inhaltlich unverändert.

Aufruf: python -I tools/gen_classes.py data/api-2026-12-21 src/main/resources/assets/wynnpfad
"""
import json
import os
import re
import sys

ORDER = ['archer', 'warrior', 'mage', 'assassin', 'shaman']
WEAPON = {'archer': 'bow', 'warrior': 'spear', 'mage': 'wand', 'assassin': 'dagger', 'shaman': 'relik'}
WEAPON_DE = {'bow': 'Bogen', 'spear': 'Speer', 'wand': 'Zauberstab', 'dagger': 'Dolch', 'relik': 'Relik'}

# Übersetzung der API-Lore (sinngemäß, nichts hinzugefügt)
LORE_DE = {
    'archer': 'Präzision ist der Schlüssel zum Sieg. Der Bogenschütze bleibt auf Abstand und vernichtet seine '
              'Gegner mit starken Geschossen. Ausweichen ist das Wichtigste an dieser Klasse. Bogenschützen '
              'teilen riesigen Schaden aus, können sich aber schlecht verteidigen.',
    'warrior': 'Gute Verteidigung ist der beste Angriff. Krieger gehören zu den stärksten Klassen: sie stecken '
               'gewaltige Treffer ein und gehen ohne Kratzer davon. Viel Massenkontrolle und natürliche '
               'Verteidigung machen sie zu gefährlichen Gegnern.',
    'mage': 'Wissen ist Macht. Magier beherrschen die mystischen Künste: sie zerstören Gegner mit starken '
            'Zaubern, heilen Verbündete und beschützen ihre Freunde. Allein sind sie nicht die Stärksten, '
            'im Team aber sehr wertvoll.',
    'assassin': 'Der unsichtbare Feind ist der tödlichste. Der Assassine besiegt Gegner schnell mit '
                'Tarnzaubern und schlägt aus dem Schatten mehrmals zu, bevor das Ziel es merkt. Im Duell mit '
                'einem Assassinen sollte man auf seinen Rücken achten. Und auf seine Vorderseite.',
    'shaman': 'Der Schamane hat starke Buffs, Verschiebung und Massenkontrolle, dafür wenig Verteidigung. '
              'Mit Zauber-Kombinationen stürzt er sich in große Gruppen oder unterstützt sein Team von hinten.',
}
SHORT_DE = {
    'boltslinger': 'Burst-Schaden auf kurze Distanz', 'sniper': 'Gezielte, harte Schüsse',
    'trapper': 'Flächenschaden mit Fallen und Tieren',
    'berserker': 'Überwältigende rohe Kraft', 'monk': 'Schnelle Kombos', 'tank': 'Standhafter heiliger Beschützer',
    'blitz': 'Realität biegen, langsam stärker werden', 'priest': 'Wächst durch Heilen',
    'arcane': 'Unkontrollierbare chaotische Macht',
    'shadestepper': 'Verstecken und mit einem Schlag töten', 'trickster': 'Verwirren mit Klonen',
    'acrobat': 'Wendiger Kombo-Kämpfer',
    'summoner': 'Diener erschaffen und befehlen', 'ritualist': 'Vielseitiger Maskentänzer',
    'bloodmagik': 'Blut opfern für Macht und Heilung',
}
DESC_DE = {
    'boltslinger': 'Boltslinger treffen extrem oft und glänzen auf kurze Distanz. (Tempo, Schadensschübe)',
    'sniper': 'Sharpshooter zielen genau und landen brutale Treffer. (Reichweite, Power-Schüsse)',
    'trapper': 'Trapper fangen Gegner in Fallen und setzen Tiere ein. (Verzögerter Schaden, Kontrolle)',
    'berserker': 'Fallen teilen riesigen Schaden aus und werden stärker, wenn sie getroffen werden. '
                 '(Schaden, hohes Risiko)',
    'monk': 'Battle Monks sind schnelle heilige Krieger und stark im Nahkampf. (Kombos, Rückstoß)',
    'tank': 'Paladine halten riesige Treffer aus und unterstützen Verbündete. (Widerstand, Buffs)',
    'blitz': 'Riftwalker biegen Zeit und Raum und werden stärker, je länger der Kampf dauert. '
             '(Beweglichkeit, Stapel-Schaden)',
    'priest': 'Light Bender unterstützen Verbündete und werden beim Heilen stärker. (Support, Buffs)',
    'arcane': 'Arcanisten richten zerstörerischen Schaden und Chaos an. (Burst-Schaden, Mana)',
    'shadestepper': 'Shadestepper verstecken sich und schlagen im richtigen Moment vernichtend zu. '
                    '(Glaskanone, Burst-Schaden)',
    'trickster': 'Trickster beschwören Klone und verwirren Gegner mit Tricks. (Kontrolle, Tricks)',
    'acrobat': 'Acrobats sind wendige Kämpfer mit vielen Kombos. (Kombos, Tempo)',
    'summoner': 'Summoner überrennen Gegner mit Totems und Beschwörungen. (Beschwörungen, Schaden)',
    'ritualist': 'Ritualisten wirken Wunder durch Hymnen und Tänze und wechseln mit Masken jederzeit den '
                 'Zustand. (Buffs, Vielseitigkeit)',
    'bloodmagik': 'Acolytes nutzen ihr eigenes Leben, um andere zu stützen und Schaden zu machen. '
                  '(Support, Schaden)',
}
NAME_DE = {'archer': 'Bogenschütze (Jäger)', 'warrior': 'Krieger (Ritter)', 'mage': 'Magier (Dunkler Zauberer)',
           'assassin': 'Assassine (Ninja)', 'shaman': 'Schamane (Himmelsseher)'}


def plain(text):
    text = re.sub(r'<[^>]+>', '', text)
    text = re.sub(r'&.', '', text).replace('\u2026', '...')
    return re.sub(r'[^\x20-\x7e\u00c0-\u017f\u2019]', '', text).replace('\u2019', "'").strip()


def main():
    data_dir, out_dir = sys.argv[1], sys.argv[2]
    out = []
    for cls in ORDER:
        with open(os.path.join(data_dir, 'classes', cls + '.json'), encoding='utf-8') as f:
            api = json.load(f)
        with open(os.path.join(data_dir, f'tree_{cls}.json'), encoding='utf-8') as f:
            tree = json.load(f)['archetypes']
        arches = []
        for key, a in api['archetypes'].items():
            t = tree[key]
            arches.append({
                'key': key, 'name': plain(a['name']), 'difficulty': a['difficulty'],
                'damage': a['damage'], 'defence': a['defence'], 'range': a['range'], 'speed': a['speed'],
                'short': plain(t['shortDescription']), 'shortDe': SHORT_DE[key],
                'desc': plain(t['description']), 'descDe': DESC_DE[key],
            })
        out.append({'id': cls, 'name': plain(api['name']), 'nameDe': NAME_DE[cls],
                    'lore': plain(api['lore']), 'loreDe': LORE_DE[cls],
                    'difficulty': api['overallDifficulty'], 'max': api['overallMax'],
                    'weapon': WEAPON[cls], 'weaponDe': WEAPON_DE[WEAPON[cls]], 'archetypes': arches})
    path = os.path.join(out_dir, 'classes.json')
    with open(path, 'w', encoding='utf-8') as f:
        json.dump({'source': 'api.wynncraft.com/v3/classes, abgerufen 2026-12-21', 'classes': out}, f,
                  ensure_ascii=False, indent=1)
    print('Klassen', len(out), 'Bytes', os.path.getsize(path))


if __name__ == '__main__':
    main()
