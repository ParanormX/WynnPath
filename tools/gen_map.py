"""Erzeugt assets/wynnpath/map.json für die WynnPath-Karte, nur aus der offiziellen Wynncraft-API.

Aufruf: python -I tools/gen_map.py data src/main/resources/assets/wynnpath
Quellen: data/v3_guild_list_territory.json (/v3/guild/list/territory, nur Name und Rechteck, keine Gilden)
         data/v3_map_locations_markers.json (/v3/map/locations/markers)
         data/wiki_caves.json (tools/gen_caves.py): Namen der Höhlen, denn die API nennt alle „Cave“
Städte: Ansammlungen von Händlern, Diensten und Stationen (Abstand höchstens 70 Blöcke, mindestens 7 Orte), benannt
nach dem Gebiet, in dem die meisten liegen. NAMES ersetzt Gebietsnamen durch den Ortsnamen im Wiki (22.12.2026).
Copyright (c) 2026 WynnPath.
"""
import collections
import json
import math
import os
import sys

# Offizielles Symbol -> eigene WynnPath-Art
KINDS = {
    'Content_Dungeon.png': 'dungeon', 'Content_CorruptedDungeon.png': 'dungeon',
    'Content_Raid.png': 'raid',
    'Content_Cave.png': 'cave',
    'Content_Quest.png': 'quest', 'Content_Miniquest.png': 'quest',
    'Content_UltimateDiscovery.png': 'discovery',
    'Special_FastTravel.png': 'travel', 'Special_SeaskipperFastTravel.png': 'travel',
    'Special_HousingAirBalloon.png': 'travel',
    'NPC_Blacksmith.png': 'service', 'NPC_ItemIdentifier.png': 'service', 'NPC_TradeMarket.png': 'service',
    'NPC_TradingMarket.png': 'service', 'NPC_GuildMaster.png': 'service', 'Merchant_KeyForge.png': 'service',
    'Merchant_Potion.png': 'merchant', 'Merchant_Scroll.png': 'merchant', 'Merchant_Emerald.png': 'merchant',
    'Merchant_Tool.png': 'merchant', 'Merchant_Armour.png': 'merchant', 'Merchant_Weapon.png': 'merchant',
    'Merchant_Accessory.png': 'merchant', 'Merchant_Horse.png': 'merchant', 'Merchant_Other.png': 'merchant',
}

TOWN_KINDS = {'travel', 'service', 'merchant', 'craft'}
NEAR_KINDS = {'quest', 'dungeon', 'raid', 'discovery', 'cave'}
JOIN = 70       # Blöcke zwischen zwei Orten derselben Stadt
LEAST = 7       # Orte, ab denen eine Ansammlung als Stadt gilt
CAVE = 47       # so weit darf der Eingang laut Wiki vom Kartenpunkt weg liegen
MAYBE = 105     # bis hierhin gilt ein noch freier Name als vermutet (im Tooltip gesagt)
NEAR = 100      # so weit um die Stadt herum zählen Quests, Dungeons und Höhlen dazu
NAMES = {'Upper Thanos': 'Thanos', 'Pirate Town': 'Pirate Cove', 'Outer Aldorei Town': 'Aldorei Town',
         'Dogun Ritual Site': "Dogun's Retreat", 'Entrance to Bucie': 'Bucie', 'Contested District': 'Aelumia Safe Zone'}
# Ansammlungen außerhalb der Gebiete, erkannt an einem Händler, den es nur dort gibt
BY_MERCHANT = {'Banished Merchant': 'Isle of Fiction'}


def find_cities(territories, markers):
    town = [i for i, m in enumerate(markers) if m['k'] in TOWN_KINDS]
    left, groups = set(town), []
    while left:
        group, queue = [], [left.pop()]
        while queue:
            a = queue.pop()
            group.append(a)
            near = {b for b in left if (markers[a]['x'] - markers[b]['x']) ** 2
                    + (markers[a]['z'] - markers[b]['z']) ** 2 < JOIN ** 2}
            left -= near
            queue += near
        if len(group) >= LEAST:
            groups.append(sorted(group))
    cities = []
    for group in groups:
        names = collections.Counter(t['n'] for i in group for t in territories
                                    if t['x1'] <= markers[i]['x'] <= t['x2'] and t['z1'] <= markers[i]['z'] <= t['z2'])
        xs, zs = [markers[i]['x'] for i in group], [markers[i]['z'] for i in group]
        name = names.most_common(1)[0][0] if names else ''
        for i in group:
            name = BY_MERCHANT.get(markers[i]['n'], name)
        assert name, (min(xs), min(zs))
        cities.append({'n': NAMES.get(name, name), 'x1': min(xs), 'z1': min(zs), 'x2': max(xs), 'z2': max(zs), 'm': group})
    for i, m in enumerate(markers):
        if m['k'] not in NEAR_KINDS:
            continue
        def gap(c):
            return max(c['x1'] - m['x'], m['x'] - c['x2'], c['z1'] - m['z'], m['z'] - c['z2'], 0)
        best = min(cities, key=gap)
        if gap(best) <= NEAR:
            best['m'].append(i)
    return sorted(cities, key=lambda c: c['n'])


def fill(marker, row):
    marker['n'] = row['name']
    for key, short in (('level', 'l'), ('length', 't'), ('difficulty', 'd')):
        if row.get(key):
            marker[short] = row[key]


def name_caves(markers, rows):
    """Gibt jeder Höhle den nächsten Namen aus dem Wiki, jeden Namen nur einmal; was zu weit weg liegt, bleibt ohne."""
    pairs = []
    for i, m in enumerate(markers):
        if m['k'] != 'cave':
            continue
        for j, r in enumerate(rows):
            for at in (r['at'], r.get('more')):
                if at:
                    far = math.dist((m['x'], m['z']), (at[0], at[2]))
                    if far <= CAVE and abs(m['y'] - at[1]) <= 45:
                        # Höhe zählt mit, denn manche Höhlen liegen übereinander
                        pairs.append((far + abs(m['y'] - at[1]) / 2 + (20 if r['grind'] else 0), i, j))
    used, names = set(), set()
    for _, i, j in sorted(pairs):
        if i in used or rows[j]['name'] in names:
            continue
        used.add(i)
        names.add(rows[j]['name'])
        fill(markers[i], rows[j])
    # Zweiter Eingang derselben Höhle
    for _, i, j in sorted(pairs):
        if i not in used and math.dist((markers[i]['x'], markers[i]['z']), (rows[j]['at'][0], rows[j]['at'][2])) <= 25:
            used.add(i)
            fill(markers[i], rows[j])
    # Kartenpunkt und Eingang weiter auseinander: nur, wenn der Name noch frei ist, und als Vermutung markiert
    for i, m in enumerate(markers):
        if m['k'] != 'cave' or i in used:
            continue
        free = [r for r in rows if r['name'] not in names and not r['grind'] and abs(m['y'] - r['at'][1]) <= 60]
        best = min(free, key=lambda r: math.dist((m['x'], m['z']), (r['at'][0], r['at'][2])))
        if math.dist((m['x'], m['z']), (best['at'][0], best['at'][2])) <= MAYBE:
            fill(m, best)
            m['q'] = 1
            names.add(best['name'])
            used.add(i)
    left = [m for m in markers if m['k'] == 'cave' and m['n'] == 'Cave']
    print('Höhlen mit Namen', len(used), 'ohne', [(m['x'], m['y'], m['z']) for m in left])


def main(data, out):
    terr = json.load(open(os.path.join(data, 'v3_guild_list_territory.json'), encoding='utf-8'))
    territories = []
    for name, t in sorted(terr.items()):
        (ax, az), (bx, bz) = t['location']['start'], t['location']['end']
        territories.append({'n': name, 'x1': min(ax, bx), 'z1': min(az, bz), 'x2': max(ax, bx), 'z2': max(az, bz)})
    markers = []
    for m in json.load(open(os.path.join(data, 'v3_map_locations_markers.json'), encoding='utf-8')):
        icon = m['icon']
        kind = KINDS.get(icon)
        if kind is None and icon.startswith('Profession_'):
            kind = 'craft'
        if kind is None:
            continue
        markers.append({'k': kind, 'n': m['name'], 'x': int(float(m['x'])), 'y': int(float(m['y'])),
                        'z': int(float(m['z']))})
    name_caves(markers, json.load(open(os.path.join(data, 'wiki_caves.json'), encoding='utf-8'))['rows'])
    cities = find_cities(territories, markers)
    json.dump({'source': 'Wynncraft API v3 (guild/list/territory, map/locations/markers); Höhlennamen: Wynncraft-Wiki',
               'territories': territories, 'markers': markers, 'cities': cities},
              open(os.path.join(out, 'map.json'), 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
    kinds = {}
    for m in markers:
        kinds[m['k']] = kinds.get(m['k'], 0) + 1
    print('Städte', [(c['n'], len(c['m'])) for c in cities])
    print('Gebiete', len(territories), 'Orte', len(markers), kinds)


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
