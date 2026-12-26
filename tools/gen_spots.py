"""Erzeugt spots.json: Farm-Orte mit Begründung, nur aus offiziellen Daten (Wynncraft-API v3, Wiki, eigene Quellen).

Aufruf: python -I gen_spots.py <data-Ordner> <resources/assets/wynnpath>

Vier Arten:
  grind  offizielle Grind-Spots der Wynncraft-Karte
  hot    dichteste Ansammlungen bekannter Gegner-Spawnpunkte
  ing    bester Ort je Crafting-Zutat
  mat    dichtester Ort je Sammel-Rohstoff
"""
import json
import math
import os
import re
import sys
from collections import Counter, defaultdict

SKILL_EN = {'woodcutting': 'Woodcutting', 'mining': 'Mining', 'farming': 'Farming', 'fishing': 'Fishing'}
SKILL_DE = {'woodcutting': 'Holzfällen', 'mining': 'Bergbau', 'farming': 'Ackerbau', 'fishing': 'Fischen'}
SUFFIX_SKILL = {'Paper': 'woodcutting', 'Plank': 'woodcutting', 'Ingot': 'mining', 'Gem': 'mining',
                'Grains': 'farming', 'String': 'farming', 'Meat': 'fishing', 'Oil': 'fishing'}


NEW_NAMES = {'items.json': 'items_full.json', 'v3_map_locations_markers.json': 'markers.json',
             'v3_map_gathering_nodes.json': 'gathering.json'}


def load(path):
    # Liegt die Datei nicht im Abzug (data/api-JJJJ-MM-TT), gilt der neue Name dort, sonst der Ordner darüber (Wiki-Daten)
    folder, name = os.path.split(path)
    options = [path, os.path.join(folder, NEW_NAMES.get(name, name)), os.path.join(folder, '..', name)]
    path = next((p for p in options if os.path.exists(p)), path)
    with open(path, encoding='utf-8') as f:
        return json.load(f)


def median(values):
    s = sorted(values)
    return int(s[len(s) // 2])


class Grid:
    """Punkte in Zellen, damit die Suche nach Nachbarn schnell bleibt."""

    def __init__(self, points, cell):
        self.cell = cell
        self.cells = defaultdict(list)
        for p in points:
            self.cells[(int(p[0] // cell), int(p[2] // cell))].append(p)

    def near(self, x, z, radius):
        cx, cz = int(x // self.cell), int(z // self.cell)
        span = int(radius // self.cell) + 1
        for i in range(cx - span, cx + span + 1):
            for j in range(cz - span, cz + span + 1):
                for p in self.cells.get((i, j), ()):
                    if (p[0] - x) ** 2 + (p[2] - z) ** 2 <= radius * radius:
                        yield p


def densest(points, radius):
    """(Anzahl, Nachbarn) der dichtesten Stelle."""
    grid = Grid(points, radius)
    best = []
    for p in points:
        near = list(grid.near(p[0], p[2], radius))
        if len(near) > len(best):
            best = near
    return len(best), best


def centre(points):
    return median(p[0] for p in points), median(p[1] for p in points), median(p[2] for p in points)


def spot(kind, name, name_de, x, y, z, level, exact, why, why_de, search):
    return {'kind': kind, 'name': name, 'nameDe': name_de, 'x': x, 'y': y, 'z': z, 'level': level,
            'exact': exact, 'why': why, 'whyDe': why_de, 'search': search.lower()}


def coords_of(drop):
    """coords ist entweder [x,y,z,r] oder eine Liste davon."""
    c = drop.get('coords')
    if not c:
        return []
    if isinstance(c[0], (int, float)):
        c = [c]
    return [(p[0], p[1], p[2]) for p in c if isinstance(p, list) and len(p) >= 3]


def grind_spots(data_dir, mobs, levels):
    """Grind-Spots aus den offiziellen Kartenmarkierungen (API v3 /map/locations/markers)."""
    markers = load(os.path.join(data_dir, 'v3_map_locations_markers.json'))
    wiki = {}
    path = os.path.join(data_dir, 'wiki_grindspots.json')
    if any(os.path.exists(os.path.join(data_dir, *up, 'wiki_grindspots.json')) for up in ((), ('..',))):
        wiki = load(path)
    # Level-Schätzung: Spawnpunkte von Gegnern mit bekanntem Level (aus den Drops der offiziellen Item-Daten)
    refs = [(x, z, levels[name]) for name, ps in mobs.items() if levels.get(name) for x, _, z in ps]

    def estimate(x, z):
        near = sorted((math.hypot(rx - x, rz - z), lv) for rx, rz, lv in refs)[:3]
        near = sorted(lv for d, lv in near if d < 450)
        return near[len(near) // 2] if near else 0

    out = []
    # Namen und Level aus der Wiki-Liste „Grind Caves“, wenn sie höchstens 60 Blöcke neben dem Marker liegt
    caves = load(os.path.join(data_dir, 'wiki_grind_caves.json'))['rows']
    named = [(m['name'], int(float(m['x'])), int(float(m['z']))) for m in markers
             if m.get('icon') in ('Content_Cave.png', 'Content_Dungeon.png', 'Content_BossAltar.png',
                                  'Content_Raid.png', 'Content_UltimateDiscovery.png')
             and m['name'] not in ('Cave', 'Dungeon', 'Boss Altar', 'Raid', 'Ultimate Discovery')]
    for m in markers:
        if m.get('icon') != 'Content_GrindSpot.png':
            continue
        x, y, z = int(float(m['x'])), int(float(m['y'])), int(float(m['z']))
        cave = min(caves, key=lambda c: math.hypot(c['x'] - x, c['z'] - z))
        top = 0
        if math.hypot(cave['x'] - x, cave['z'] - z) <= 60:
            name, level, top, exact = cave['name'], cave['min'], cave['max'], True
        else:
            near = min(named, key=lambda c: math.hypot(c[1] - x, c[2] - z), default=None)
            if near and math.hypot(near[1] - x, near[2] - z) <= 400:
                name = 'Grind Spot near ' + near[0]
            else:
                name = 'Grind Spot'
            level, exact = wiki.get(name), True
            if level is None:
                level, exact = estimate(x, z), False
        out.append(spot(
            'grind', name, name.replace('Grind Spot near ', 'Grind-Spot bei '), x, y, z, level, exact,
            'Official grind spot on the Wynncraft map: enemies keep coming back here, so you can fight '
            'without walking far. Good for combat XP around this level.',
            'Offizieller Grind-Spot auf der Wynncraft-Karte: hier kommen Gegner immer wieder, du kämpfst '
            'ohne lange Wege. Gut für Kampf-XP auf diesem Level.', name + ' xp grind'))
        if top:
            out[-1]['max'] = top
    return out, estimate


def mob_points(items):
    """Alle bekannten Spawnpunkte je Gegner."""
    mobs = defaultdict(set)
    for it in items:
        for drop in it.get('droppedBy') or []:
            mobs[drop['name']].update(coords_of(drop))
    return mobs


def hotspots(mobs, estimate, count=40, radius=40):
    points = [(x, y, z, name) for name, ps in mobs.items() for x, y, z in ps]
    grid = Grid(points, radius)
    ranked = sorted(((sum(1 for _ in grid.near(p[0], p[2], radius)), p) for p in points),
                    key=lambda r: (-r[0], r[1][3], r[1][0]))
    taken, out = [], []
    for _, p in ranked:
        if any(math.hypot(p[0] - x, p[2] - z) < 150 for x, z in taken):
            continue
        near = list(grid.near(p[0], p[2], radius))
        x, y, z = centre(near)
        taken.append((p[0], p[2]))
        names = [n for n, _ in Counter(q[3] for q in near).most_common(3)]
        listed = ', '.join(names)
        level = estimate(x, z)
        out.append(spot(
            'hot', f'{names[0]} hotspot', f'{names[0]}-Hotspot', x, y, z, level, False,
            f'{len(near)} known spawn points within {radius} blocks ({listed}). One of the densest places in '
            'the official drop data, so kills and drops come quickly.',
            f'{len(near)} bekannte Spawnpunkte im Umkreis von {radius} Blöcken ({listed}). Eine der dichtesten '
            'Stellen in den offiziellen Drop-Daten, Kills und Drops kommen schnell.',
            listed + ' spawn hotspot'))
        if len(out) >= count:
            break
    return out


def ingredient_spots(items, mobs, radius=60):
    out = []
    for it in items:
        if it.get('type') != 'ingredient':
            continue
        points, names = [], []
        for drop in it.get('droppedBy') or []:
            ps = coords_of(drop) or sorted(mobs.get(drop['name'], ()))
            if ps:
                names.append(drop['name'])
                points += [(x, y, z, drop['name']) for x, y, z in ps]
        if not points:
            continue
        n, near = densest(points, radius)
        x, y, z = centre(near)
        mob = Counter(p[3] for p in near).most_common(1)[0][0]
        req = it.get('requirements') or {}
        stars = '★' * int(str(it.get('tier') or '0').rsplit('_', 1)[-1]) if 'TIER_' in str(it.get('tier')) else ''
        skills = ', '.join(s.capitalize() for s in req.get('skills') or [])
        level = req.get('level', 0)
        name = it.get('displayName') or it['internalName']
        use_en = f' Used for {skills} (crafting level {level}).' if skills else ''
        use_de = f' Gebraucht für {skills} (Handwerks-Level {level}).' if skills else ''
        dense_en = f'{n} known spawn points within {radius} blocks, so it respawns often.' if n > 2 \
            else 'Only few known spawn points here, expect to wait between kills.'
        dense_de = f'{n} bekannte Spawnpunkte im Umkreis von {radius} Blöcken, also häufiger Nachschub.' if n > 2 \
            else 'Nur wenige bekannte Spawnpunkte, rechne mit Wartezeit zwischen den Kills.'
        label = f'{name} {stars}'.strip()
        out.append(spot('ing', label, label, x, y, z, level, True,
                        f'{mob} drops {name}. {dense_en}{use_en}',
                        f'{mob} droppt {name}. {dense_de}{use_de}',
                        ' '.join([name, mob, skills, 'ingredient zutat'])))
    out.sort(key=lambda s: (s['level'], s['name']))
    return out


def clusters(points, step=25):
    """Zusammenhängende Gruppen von Abbaupunkten."""
    left = list(points)
    out = []
    while left:
        group = [left.pop()]
        for p in group:
            near = [q for q in left if abs(q[0] - p[0]) <= step and abs(q[2] - p[2]) <= step]
            for q in near:
                left.remove(q)
            group.extend(near)
        out.append(group)
    return sorted(out, key=lambda g: (-len(g), g[0][0], g[0][2]))


# Manche Namen (Molten, Dernic) gibt es in mehreren Berufen, die Knotendaten nennen aber keinen Beruf.
# Nur Bergbau hat Wand- und Eck-Knoten. Für die übrigen: Fundorte, soweit belegt.
REPORTED = {('DERNIC', 'fishing'): (776, -983)}  # Spielerangabe im Wynncraft-Forum, dort liegen auch Knoten


def material_spots(data_dir, materials, radius=40):
    """Sammelstellen aus der offiziellen API v3 /map/gathering-nodes."""
    nodes = load(os.path.join(data_dir, 'v3_map_gathering_nodes.json'))
    groups = defaultdict(list)
    for n in nodes:
        groups[n['resource']].append((n['x'], n['y'], n['z'], n['level'], n['type']))
    out = []
    for resource, points in groups.items():
        by_skill = defaultdict(list)
        for m in sorted(materials):
            if m.split()[0].upper() == resource and m.split()[-1] in SUFFIX_SKILL:
                by_skill[SUFFIX_SKILL[m.split()[-1]]].append(m)
        title = resource.title()
        shared = len(by_skill) > 1
        if shared:
            parts = clusters(points)
            mined = [p for g in parts if any(q[4] != 'NODE' for q in g) for p in g]
            unclaimed = [g for g in parts if all(q[4] == 'NODE' for q in g)]
        for skill, gives in sorted(by_skill.items(), key=lambda kv: (kv[0] != 'mining', (resource, kv[0]) not in REPORTED)):
            drops = ' / '.join(gives)
            note_en = note_de = ''
            sure = True
            if not shared:
                count, near = densest(points, radius)
            elif skill == 'mining':
                count, near = densest(mined, radius)
            else:
                anchor = REPORTED.get((resource, skill))
                if anchor:
                    group = min(unclaimed, key=lambda g: (g[0][0] - anchor[0]) ** 2 + (g[0][2] - anchor[1]) ** 2)
                    note_en, note_de = ' Location reported by players.', ' Fundort laut Spielerangabe.'
                elif len(by_skill) == 2:
                    group = unclaimed[0]  # nur noch ein Beruf übrig
                    note_en, note_de = ' Profession derived from the node layout.', ' Beruf aus der Knotenart abgeleitet.'
                else:
                    group, sure = unclaimed[0], False
                    note_en = ' Unconfirmed: the data does not say which profession this place is for.'
                    note_de = ' Nicht gesichert: die Daten sagen nicht, für welchen Beruf diese Stelle ist.'
                unclaimed.remove(group)
                count, near = densest(group, radius)
            x, y, z = centre(near)
            level = median(p[3] for p in near)
            mark = '' if sure else '?'
            out.append(spot(
                'mat', f'{title} ({SKILL_EN[skill]}{mark})', f'{title} ({SKILL_DE[skill]}{mark})', x, y, z, level, True,
                f'{count} {title} nodes within {radius} blocks. Needs {SKILL_EN[skill]} level {level}. '
                f'Gives {drops}.{note_en}',
                f'{count} {title}-Abbaupunkte im Umkreis von {radius} Blöcken. Braucht {SKILL_DE[skill]} Level '
                f'{level}. Gibt {drops}.{note_de}',
                ' '.join([title, drops, SKILL_EN[skill], SKILL_DE[skill], 'material'])))
    out.sort(key=lambda s: (s['level'], s['name']))
    return out


def community_spots(mobs, grid_radius=60):
    """Bekannte Orte aus Spieler-Guides, gegen die Spawnpunkte der offiziellen Daten geprüft."""
    points = [(x, y, z) for ps in mobs.values() for x, y, z in ps]
    grid = Grid(points, grid_radius)
    out = []
    for c in load(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'community_spots.json')):
        near = sum(1 for _ in grid.near(c['x'], c['z'], grid_radius))
        check_en = f' Official drop data lists {near} spawn points nearby.' if near else ' Not confirmed by official data.'
        check_de = f' Die offiziellen Drop-Daten kennen {near} Spawnpunkte in der Nähe.' if near \
            else ' Nicht durch offizielle Daten bestätigt.'
        item = spot('grind', c['name'], c['name'], c['x'], c['y'], c['z'], c['min'], True,
                    f"Known grind spot from a player guide ({c['year']}), levels {c['min']}-{c['max']}.{check_en}",
                    f"Bekannter Grind-Spot aus einem Spieler-Guide ({c['year']}), Level {c['min']}-{c['max']}.{check_de}",
                    c['name'] + ' xp grind community')
        item['max'] = c['max']
        out.append(item)
    return out


def mob_levels(items):
    """Ungefähres Gegner-Level: Median der Handwerks-Level seiner Drops."""
    levels = defaultdict(list)
    for it in items:
        if it.get('type') == 'ingredient':
            for drop in it.get('droppedBy') or []:
                levels[drop['name']].append((it.get('requirements') or {}).get('level', 0))
    return {name: median(v) for name, v in levels.items()}


def hull(points):
    pts = sorted(set(points))
    if len(pts) <= 2:
        return pts

    def cross(o, a, b):
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])

    lower, upper = [], []
    for seq, part in ((pts, lower), (reversed(pts), upper)):
        for p in seq:
            while len(part) >= 2 and cross(part[-2], part[-1], p) <= 0:
                part.pop()
            part.append(p)
    return lower[:-1] + upper[:-1]


def ring(x, z, r):
    return [(int(x + r * math.cos(math.pi * i / 4)), int(z + r * math.sin(math.pi * i / 4))) for i in range(8)]


def farm_areas(mobs, levels, known, cell=32, minimum=4, pad=14, limit=5):
    """Flächen mit vielen bekannten Spawnpunkten, auch an unbenannten Orten."""
    cells = defaultdict(list)
    for name, ps in mobs.items():
        for x, _, z in ps:
            cells[(int(x // cell), int(z // cell))].append((int(x), int(z), name))
    dense = {k for k, v in cells.items() if len(v) >= minimum}
    areas, seen = [], set()
    for start in sorted(dense):
        if start in seen:
            continue
        group, todo = [], [start]
        seen.add(start)
        while todo and len(group) < limit:
            c = todo.pop(0)
            group.append(c)
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    n = (c[0] + dx, c[1] + dz)
                    if n in dense and n not in seen:
                        seen.add(n)
                        todo.append(n)
        for left in todo:
            seen.discard(left)
        points = [p for c in group for p in cells[c]]
        corners = [(x + dx, z + dz) for x, z, _ in points for dx in (-pad, pad) for dz in (-pad, pad)]
        level = median([levels[p[2]] for p in points if levels.get(p[2])] or [0])
        mob = Counter(p[2] for p in points).most_common(1)[0][0]
        areas.append({'level': level, 'label': mob, 'count': len(points), 'exact': False,
                      'points': hull(corners)})
    # Bekannte Grind-Spots bekommen immer eine eigene Fläche
    for k in known:
        areas.append({'level': k['level'], 'label': k['name'], 'count': 0, 'exact': k['exact'],
                      'points': ring(k['x'], k['z'], 40)})
    return areas


def pretty(key):
    words = re.sub(r'([a-z])([A-Z0-9])', r'\1 \2', key).split()
    raw = words and words[0].lower() == 'raw'
    words = words[1:] if raw else words
    return ' '.join(w.capitalize() for w in words), raw


def effects_of(it):
    out = []
    for key, value in (it.get('identifications') or {}).items():
        label, raw = pretty(key)
        if isinstance(value, dict):
            lo, hi = value.get('min', 0), value.get('max', 0)
        else:
            lo = hi = value
        percent = not raw and not key.endswith(('Regen', 'Steal'))
        unit = '%' if percent else ''
        text = f'{lo:+}{unit}' if lo == hi else f'{lo:+} to {hi:+}{unit}'
        out.append(f'{text} {label}')
    only = it.get('itemOnlyIDs') or {}
    if only.get('durabilityModifier'):
        out.append(f"{only['durabilityModifier'] // 1000:+} Durability")
    for key, value in only.items():
        if key.endswith('Requirement') and value:
            out.append(f"{value:+} {key[:-11].capitalize()} required")
    use = it.get('consumableOnlyIDs') or {}
    if use.get('duration'):
        out.append(f"{use['duration']:+}s Duration (consumables)")
    if use.get('charges'):
        out.append(f"{use['charges']:+} Charges (consumables)")
    for key, value in (it.get('ingredientPositionModifiers') or {}).items():
        if value:
            out.append(f"{value:+}% strength of ingredients {pretty(key)[0].lower()}")
    return out


# Welche Item-Arten ein Beruf herstellt
PROFESSION_TYPES = {'weaponsmithing': ['spear', 'dagger'], 'woodworking': ['bow', 'wand', 'relik'],
                    'armouring': ['helmet', 'chestplate'], 'tailoring': ['leggings', 'boots'],
                    'jeweling': ['ring', 'bracelet', 'necklace'], 'cooking': ['food'],
                    'alchemism': ['potion'], 'scribing': ['scroll']}
LORE_TYPES = {'Spears': 'spear', 'Daggers': 'dagger', 'Bows': 'bow', 'Wands': 'wand', 'Reliks': 'relik',
              'Helmets': 'helmet', 'Chestplates': 'chestplate', 'Leggings': 'leggings', 'Boots': 'boots',
              'Rings': 'ring', 'Bracelets': 'bracelet', 'Necklaces': 'necklace', 'Food': 'food',
              'Potions': 'potion', 'Scrolls': 'scroll'}


def resources(items, materials, ing_spots, mat_spots):
    """Was ist das, wofür braucht man es, woher kommt es, ab welchem Level."""
    where = {}
    for s in ing_spots:
        where[s['name'].rstrip('★ ')] = [s['x'], s['y'], s['z']]
    out = {}
    for it in items:
        if it.get('type') != 'ingredient':
            continue
        req = it.get('requirements') or {}
        name = it.get('displayName') or it['internalName']
        out[name] = {'type': 'ing', 'level': req.get('level', 0),
                     'skills': [x.capitalize() for x in req.get('skills') or []],
                     'mobs': sorted({d['name'] for d in it.get('droppedBy') or []})[:4],
                     'effects': effects_of(it), 'pos': where.get(name),
                     'makes': [t for x in req.get('skills') or [] for t in PROFESSION_TYPES[x.lower()]]}
    for name, m in materials.items():
        resource, kind = name.split()[0], name.split()[-1]
        skill = SUFFIX_SKILL.get(kind)
        if not skill:
            continue
        spot_ = next((s for s in mat_spots if s['name'] == f'{resource} ({SKILL_EN[skill]})'), None)
        lore = re.sub(r'<[^>]+>|[\ue000-\uf8ff\U000f0000-\U0010ffff]', '', m.get('lore', ''))
        lore = re.sub(r'\s+', ' ', lore).strip()
        craft = lore.split('to craft', 1)[-1] if 'to craft' in lore else ''
        makes = [LORE_TYPES[w] for w in re.findall(r'[A-Za-z]+', craft) if w in LORE_TYPES]
        mount = re.search(r'upgrade its (.*?)(?: Can be used|$)', lore)
        out[name] = {'type': 'mat', 'level': (m.get('requirements') or {}).get('level', 0),
                     'skills': [SKILL_EN[skill]], 'mobs': [], 'effects': [],
                     'mount': mount.group(1) if mount else '', 'makes': makes,
                     'pos': [spot_['x'], spot_['y'], spot_['z']] if spot_ else None}
    return out


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    data_dir, out_dir = sys.argv[1:3]
    items = load(os.path.join(data_dir, 'items.json'))
    items = list(items.values()) if isinstance(items, dict) else items
    # Materialien aus der offiziellen Item-Datenbank (Typ material)
    materials = {it['displayName']: it for it in items if it.get('type') == 'material'}
    mobs = mob_points(items)
    grind, estimate = grind_spots(data_dir, mobs, mob_levels(items))
    grind.sort(key=lambda s: s['level'])
    hot = sorted(hotspots(mobs, estimate), key=lambda s: s['level'])
    ing = ingredient_spots(items, mobs)
    mat = material_spots(data_dir, materials)
    levels = mob_levels(items)
    community = community_spots(mobs)
    grind = sorted(grind + community, key=lambda s: s['level'])
    spots = grind + hot + ing + mat
    for name, data in (('areas.json', farm_areas(mobs, levels, grind)),
                       ('resources.json', resources(items, materials, ing, mat))):
        with open(os.path.join(out_dir, name), 'w', encoding='utf-8') as f:
            json.dump(data, f, ensure_ascii=False, separators=(',', ':'))
        print(name, len(data))
    # Wie gut trifft die Level-Schätzung die bekannten Orte?
    points = [(x, y, z, n) for n, ps in mobs.items() for x, y, z in ps]
    grid = Grid(points, 60)
    errors = []
    for c in community:
        near = [levels[p[3]] for p in grid.near(c['x'], c['z'], 60) if levels.get(p[3])]
        if near:
            errors.append(abs(median(near) - (c['level'] + c['max']) // 2))
    print('Level-Schätzung: verglichen', len(errors), 'mittlerer Fehler', median(errors) if errors else None)
    with open(os.path.join(out_dir, 'spots.json'), 'w', encoding='utf-8') as f:
        json.dump(spots, f, ensure_ascii=False, separators=(',', ':'))
    print(Counter(s['kind'] for s in spots))
    for s in (grind[0], hot[0], ing[0], mat[0]):
        print(s['kind'], s['name'], s['x'], s['y'], s['z'], '|', s['why'])


if __name__ == '__main__':
    main()
