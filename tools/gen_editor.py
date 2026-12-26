"""Daten für den Build-Editor: assets/wynnpath/editor.json.

Aufruf: python -X utf8 -I tools/gen_editor.py
Quellen: offizielle API (Ability-Bäume und -Karten, Aspekte), Boost-Werte aus dem Forum-Guide
(wissen/schaden-und-skillpunkte.md). Angriffe je Fähigkeit werden aus den offiziellen Texten gelesen.
"""
import html
import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
API = os.path.join(ROOT, 'data', 'api-2026-12-21')
NEW = os.path.join(ROOT, 'data', 'api-2026-12-22')
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'wynnpath')
CLASSES = ['archer', 'warrior', 'mage', 'assassin', 'shaman']
INDEX = {'Damage': 0, 'Earth': 1, 'Thunder': 2, 'Water': 3, 'Fire': 4, 'Air': 5}
PART = re.compile(r'\(\W*(Damage|Earth|Thunder|Water|Fire|Air)(?: Damage)?:\s*([+-]?\d+)%\)')
COLORS = {'White': 0, 'Yellow': 1, 'Purple': 2, 'Blue': 3, 'Red': 4}

# Boosts, die nicht auf Items stehen: (Klasse oder '', Fähigkeit oder '', Name EN, Name DE, Art, Wert in %, nur für)
# Art: strength = kommt zur Stärke, nur der höchste zählt; mult = malnehmen; vuln = Gegner nimmt mehr Schaden,
# nur der höchste zählt. Werte bei vollem Aufbau. Quelle: Forum-Guide, „Index of Master/Defense Modifiers“.
BOOSTS = [
    ('', '', 'Courage VII (powder special)', 'Courage VII (Pulver-Special)', 'mult', 25, ''),
    ('', '', 'Curse VII (powder special)', 'Curse VII (Pulver-Special)', 'mult', 25, ''),
    ('', '', 'Wind Prison VII (next hit)', 'Wind Prison VII (nächster Treffer)', 'mult', 250, ''),
    ('', '', 'Party: Fortitude', 'Gruppe: Fortitude', 'strength', 40, ''),
    ('', '', 'Party: Vengeful Spirit', 'Gruppe: Vengeful Spirit', 'strength', 20, ''),
    ('', '', 'Party: Judgement', 'Gruppe: Judgement', 'mult', 20, ''),
    ('', '', 'Party: Emboldening Cry', 'Gruppe: Emboldening Cry', 'mult', 8, ''),
    ('archer', 'Focus', 'Focus (3)', 'Focus (3)', 'mult', 45, ''),
    ('archer', 'Initiator', 'Initiator (next hit)', 'Initiator (nächster Treffer)', 'mult', 60, ''),
    ('archer', 'Decimator', 'Decimator (full)', 'Decimator (voll)', 'mult', 90, 'Phantom Ray'),
    ('archer', 'Patient Hunter', 'Patient Hunter (full)', 'Patient Hunter (voll)', 'mult', 100, 'Basaltic Trap'),
    ('archer', 'Coursing Restraints', 'Coursing Restraints', 'Coursing Restraints', 'vuln', 15, ''),
    ('warrior', 'Enraged Blow', 'Enraged Blow (full)', 'Enraged Blow (voll)', 'mult', 55, ''),
    ('warrior', 'Armour Breaker', 'Armour Breaker', 'Armour Breaker', 'strength', 30, ''),
    ('warrior', 'Emboldening Cry', 'Emboldening Cry', 'Emboldening Cry', 'mult', 8, ''),
    ('warrior', 'Judgement', 'Judgement', 'Judgement', 'mult', 20, ''),
    ('warrior', 'Luster Purge', 'Luster Purge', 'Luster Purge', 'mult', 40, 'main'),
    ('mage', 'Fortitude', 'Fortitude', 'Fortitude', 'strength', 40, ''),
    ('assassin', 'Backstab', 'Backstab from behind', 'Backstab von hinten', 'mult', 100, 'Backstab'),
    ('assassin', 'Surprise Strike', 'Surprise Strike (next hit)', 'Surprise Strike (nächster Treffer)', 'mult', 80, ''),
    ('assassin', 'Ambush', 'Ambush', 'Ambush', 'mult', 40, ''),
    ('assassin', 'Aerial Ace', 'Aerial Ace', 'Aerial Ace', 'strength', 35, ''),
    ('assassin', 'Satsujin', 'Satsujin', 'Satsujin', 'mult', 200, 'Backstab'),
    ('assassin', 'Petal Storm', 'Petal Storm', 'Petal Storm', 'mult', 200, 'Swan Dive'),
    ('shaman', 'Vengeful Spirit', 'Vengeful Spirit', 'Vengeful Spirit', 'strength', 20, ''),
    ('shaman', 'Mystic Masks', 'Mask of the Lunatic', 'Maske des Lunatic', 'mult', 15, ''),
    ('shaman', 'Rupture', 'Rupture', 'Rupture', 'mult', 15, ''),
    ('shaman', 'Eldritch Call', 'Eldritch Call', 'Eldritch Call', 'vuln', 15, ''),
    ('shaman', 'Haunting Memory', 'Haunting Memory', 'Haunting Memory', 'vuln', 15, ''),
    ('shaman', 'Double Totem', 'Double Totem', 'Double Totem', 'mult', -40, 'Totem|Aura'),
]


def plain(parts):
    """API-Text ohne HTML; Zeilenwechsel bleiben als \\n."""
    if isinstance(parts, list):
        parts = '\n'.join('' if p == '</br>' else p for p in parts)
    text = html.unescape(re.sub(r'<[^>]+>', '', parts))
    text = ''.join(c for c in text if ord(c) < 0xE000 or 0xF900 <= ord(c) < 0xF0000)
    return re.sub(r'\n{3,}', '\n\n', re.sub(r'[ \t]+', ' ', text)).strip()


def target_of(name, text, unit, names):
    """Welchen Angriff ein „+x %“ verstärkt: „for Arrow Shield“, „to Tempest“, sonst die nötige Fähigkeit."""
    m = re.search(r'(?:for|to) ([A-Z][^,)]+)', unit)
    if m and m.group(1).strip() in names:
        return [m.group(1).strip()]
    m = re.search(r'Required Ability: ([^\n]+)', text)
    if m and m.group(1).strip() in names:
        return [m.group(1).strip()]
    # Sonst: im Satz genannte Angriffe, der längste Name zuerst (Frost Dragon's Breath vor Ice Snake)
    body = text.split('Total Damage')[0]
    hits = []
    for n in sorted(names, key=len, reverse=True):
        if n != name and n in body:
            hits.append(n)
            body = body.replace(n, '')
    return hits


# Zeilen, bei denen der Text allein nicht reicht: (Fähigkeit, laufende Nummer der Zeile) -> Ziele oder 'own'.
# Grund steht im offiziellen Text der Fähigkeit.
FIX = {
    ('Shrieking Arrows', 1): ['Phantom Ray'],                 # „per ray“
    ('Nimble String', 0): ['Arrow Storm', 'Phantom Ray'],     # „per arrow/ray“
    ('Fireworks', 0): 'own', ('Comet', 0): 'own',             # eigene Explosion nach Uppercut
    ('Bloodletting', 0): ['Twisted Tether'],                  # „Increase Twisted Tether's damage“, ohne Vorzeichen
    ('Effuse', 0): ['Uproot'],                                # Flaming Tongue = umgebauter Uproot
    ('Doom', 0): ['Eye of the Storm'],                        # „Increase Eye of the Storm's damage“
    ("Frost Dragon's Breath", 0): 'own',                      # nur, wenn Chaos Explosion Ice Snake wirkt
    ('The Twilight Zone', 1): 'own', ('The Twilight Zone', 3): 'own',  # Zuschlag je Twilight-Stapel
    ('Pressure', 0): ['Uppercut'],                            # „Uppercut deals additional damage“
}


def attacks(nodes):
    """Je Fähigkeit: eigener Angriff (Werte ohne Vorzeichen) oder Verstärkung (mit Vorzeichen)."""
    own, plus, raw = [], [], []
    for name, text in nodes.items():
        for nr, seg in enumerate(re.split(r'Total Damage:', text)[1:]):
            seg = ' '.join(seg.split())
            head = re.match(r'\s*([+-]?\d+)% ?(\([^)]*\))?', seg)
            unit = (head.group(2) or '').strip('()')
            parts, pos = [], head.end()
            while m := re.compile(r'\s*' + PART.pattern).match(seg, pos):
                parts.append((m.group(1), m.group(2)))
                pos = m.end()
            assert parts, (name, seg[:80])
            conv, seen = [0] * 6, False
            for kind, value in parts:
                if kind == 'Damage' and seen:  # Zeile mit allen fünf Element-Zeichen (Pressure)
                    for i in range(1, 6):
                        conv[i] += int(value)
                    continue
                seen = seen or kind == 'Damage'
                conv[INDEX[kind]] += int(value)
            if sum(conv) != int(head.group(1)):
                print('  Summe passt nicht:', name, head.group(1), conv)
            raw.append((name, nr, text, unit, conv, all(v[0] in '+-' for _, v in parts)))
    names = {r[0] for r in raw if not r[5] or FIX.get((r[0], r[1])) == 'own'}
    count = {}
    for name, nr, text, unit, conv, signed in raw:
        fix = FIX.get((name, nr))
        note = re.sub(r'^(of your DPS|Main Attack Damage)(, )?', '', unit)
        named = re.search(r'(?:for|to) ([A-Z][^,)]+)', unit)
        if fix is None and not signed and named and named.group(1).strip() in names - {name}:
            signed = True  # Pyrotechnics: „80 % … for Arrow Bomb“ gehört zum genannten Angriff
        if fix != 'own' and (signed or fix):
            goals = fix or target_of(name, text, unit, names)
            if not goals:
                print('  ohne Ziel:', name, nr, unit, conv)
                continue
            for t in goals:
                # Thunderclap: +120 % allein, mit Quadruple Bash stattdessen +30 %
                extra = {'with' if nr else 'without': 'Quadruple Bash'} if name == 'Thunderclap' else {}
                plus.append({'node': name, 'on': t, 'conv': conv} | extra)
        else:
            count[name] = count.get(name, 0) + 1
            own.append({'node': name, 'name': name if count[name] == 1 else f'{name} ({note or count[name]})',
                        'conv': conv, 'melee': 'Main Attack' in unit, 'per': note})
    return own, plus


def mid(v):
    return v if isinstance(v, int) else round((v['min'] + v['max']) / 2)


def ingredients(items):
    """Zutaten mit Werten, Rasterwirkung und Anforderungen für Nachschlagen und Crafting."""
    out = {}
    for name, v in items.items():
        if v.get('type') != 'ingredient':
            continue
        only, eat = v.get('itemOnlyIDs') or {}, v.get('consumableOnlyIDs') or {}
        e = {'tier': int(v['tier'][-1]), 'level': v['requirements']['level'],
             'skills': v['requirements'].get('skills', []),
             'ids': {k: ([x, x] if isinstance(x, int) else [x['min'], x['max']])
                     for k, x in (v.get('identifications') or {}).items()}}
        pos = {k: x for k, x in (v.get('ingredientPositionModifiers') or {}).items() if x}
        need = [only.get(k + 'Requirement', 0) for k in ('strength', 'dexterity', 'intelligence', 'defence', 'agility')]
        if pos:
            e['pos'] = pos
        if any(need):
            e['need'] = need
        if only.get('durabilityModifier'):
            e['dura'] = round(only['durabilityModifier'] / 1000)
        if eat.get('duration'):
            e['time'] = eat['duration']
        if eat.get('charges'):
            e['charges'] = eat['charges']
        mobs = [d['name'] for d in v.get('droppedBy') or []]
        if mobs:
            e['mobs'] = mobs
        out[name] = e
    return out


def recipes():
    """Rezepte kurz: Art -> [von, bis, Beruf, Material 1, Menge, Material 2, Menge, Wert min/max, Haltbarkeit oder
    Dauer min/max, Dauer ohne Zutaten, XP]; dazu die XP je Berufs-Level (Wiki „Professions“, XP Chart)."""
    out = {}
    for r in json.load(open(os.path.join(NEW, 'recipes.json'), encoding='utf-8')):
        a, b = r['materials']
        name = lambda m: m['item'].replace('Refined ', '').replace(' Wood', ' Plank')
        v = r['healthOrDamage'] or {'minimum': 0, 'maximum': 0}
        d = r.get('durability') or r['duration']
        div = 1000 if 'durability' in r else 1
        out.setdefault(r['type'], []).append([
            r['level']['minimum'], r['level']['maximum'], r['skill'], name(a), a['amount'], name(b), b['amount'],
            min(v.values()), max(v.values()), d['minimum'] // div, d['maximum'] // div,
            r.get('basicDuration', {}).get('minimum', 0), r['xp']])
    for rows in out.values():
        rows.sort()
    need = [int(x.replace(',', '')) for x in open(os.path.join(ROOT, 'data', 'beruf-xp.txt'), encoding='utf-8').read().split()]
    return {'recipes': out, 'levelXp': need}


def main():
    path = os.path.join(OUT, 'recipes.json')
    json.dump(recipes(), open(path, 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
    print('Rezepte', os.path.getsize(path), 'Bytes')
    out = {'trees': {}, 'aspects': {}, 'boosts': []}
    builds = json.load(open(os.path.join(OUT, 'builds.json'), encoding='utf-8'))
    for cls in CLASSES:
        tree = json.load(open(os.path.join(API, f'tree_{cls}.json'), encoding='utf-8'))
        amap = json.load(open(os.path.join(API, f'map_{cls}.json'), encoding='utf-8'))
        ids, texts, places, melee = {}, {}, {}, {}
        for page in tree['pages'].values():
            for key, node in page.items():
                name = plain(node['name'])
                ids[key] = name
                texts[name] = plain(node['description'])
                m = re.search(r'Main Attack Damage: ([+-]\d+)%', texts[name])
                if m and ('Proficiency' in name or name in ('Double Shots', 'Triple Shots')):
                    melee[name] = int(m.group(1))
        lines = []
        for page in amap.values():
            for e in page:
                x, y = e['coordinates']['x'], e['coordinates']['y']
                if e['type'] == 'ability':
                    kind = e['meta']['icon']['value']['name'].split('.')[1]
                    color = next((v for k, v in COLORS.items() if k in kind), 6 if 'ultimate' in kind else 5)
                    places[ids[e['meta']['id']]] = [x, y, color]
                else:
                    d = e['meta']['icon']
                    bits = sum(b for k, b in (('up', 1), ('right', 2), ('down', 4), ('left', 8)) if k in d.split('_'))
                    lines.append({'x': x, 'y': y, 'b': bits, 'of': sorted({ids[i] for i in e['family'] if i in ids})})
        known = set(builds['trees'][cls]['nodes'])
        assert set(places) == known, (cls, set(places) ^ known)
        own, plus = attacks(texts)
        cost = {}
        for name, text in texts.items():
            m = re.search(r'Mana Cost: ([+-]?\d+)', text)
            if not m:
                continue
            need = re.search(r'Required Ability: ([^\n]+)', text)
            if m.group(1)[0] in '+-':
                on = name.replace('Cheaper ', '').replace(' II', '') if name.startswith('Cheaper ') \
                    else need.group(1).strip() if need else None
                if on in texts:
                    cost[name] = {'on': on, 'v': int(m.group(1))}
            else:
                cost[name] = {'on': name, 'v': int(m.group(1))}
        out['trees'][cls] = {'nodes': places, 'lines': lines, 'own': own, 'plus': plus, 'cost': cost, 'melee': melee,
                             'text': texts, 'ids': ids}
        rows = json.load(open(os.path.join(NEW, f'aspects_{cls}.json'), encoding='utf-8'))
        out['aspects'][cls] = [{'name': a['name'], 'rarity': a['rarity'],
                                'need': [t['threshold'] for t in a['tiers'].values()],
                                'text': [plain(t['description']) for t in a['tiers'].values()]} for a in rows]
        for b in BOOSTS:
            if b[0] == cls:
                assert b[1] in known, b
                for t in b[6].split('|'):
                    assert t in ('', 'main') or any(o['node'] == t for o in own), b
        print(cls, 'Knoten', len(places), 'Angriffe', len(own), 'Verstärkungen', len(plus), 'Aspekte', len(rows))
    out['boosts'] = [dict(zip(('cls', 'node', 'name', 'nameDe', 'kind', 'value', 'on'), b)) for b in BOOSTS]
    items = json.load(open(os.path.join(API, 'items_full.json'), encoding='utf-8'))
    if isinstance(items, list):
        items = {v['internalName']: v for v in items}
    out['tomes'] = {n: {k: mid(x) for k, x in (v.get('identifications') or {}).items()}
                    for n, v in items.items() if v.get('type') == 'tome'}
    ing = ingredients(items)
    path = os.path.join(OUT, 'ingredients.json')
    json.dump(ing, open(path, 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
    print('Zutaten', len(ing), os.path.getsize(path), 'Bytes')
    path = os.path.join(OUT, 'editor.json')
    json.dump(out, open(path, 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
    print(os.path.getsize(path), 'Bytes')


if __name__ == '__main__':
    main()
