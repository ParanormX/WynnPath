"""Erzeugt builds.json für die Mod aus den Wynncraft-API-Daten.

Aufruf: python -I gen_builds.py <data-Ordner> <resources-Ordner>
"""
import json
import os
import re
import sys
from multiprocessing import Pool

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import texts  # noqa: E402

SKILLS = ['strength', 'dexterity', 'intelligence', 'defence', 'agility']
RAW_SKILLS = ['rawStrength', 'rawDexterity', 'rawIntelligence', 'rawDefence', 'rawAgility']
ELEMENTS = ['earth', 'thunder', 'water', 'fire', 'air']
ELEMENT_DE = {'earth': 'Erd', 'thunder': 'Donner', 'water': 'Wasser', 'fire': 'Feuer', 'air': 'Luft'}
# Level, ab dem es den 1., 2., ... Ability Point gibt (aus Wynntils AbilityPointProgression)
AP_LEVELS = [1, 2, 4, 6, 8, 10, 12, 13, 15, 17, 18, 20, 22, 23, 24, 26, 28, 30, 32, 34, 37, 39,
             41, 44, 46, 48, 50, 52, 54, 56, 58, 60, 62, 64, 67, 70, 73, 76, 80, 84, 88, 92, 96,
             100, 104, 107, 110, 113, 116, 120]
BANDS = [(1, 10), (11, 20), (21, 30), (31, 40), (41, 50), (51, 60), (61, 70), (71, 80),
         (81, 90), (91, 100), (101, 110), (111, 120)]
SLOTS = ['weapon', 'chestplate', 'leggings', 'helmet', 'boots', 'ring', 'ring', 'bracelet', 'necklace']
WEAPON_OF = {'archer': 'bow', 'warrior': 'spear', 'assassin': 'dagger', 'mage': 'wand', 'shaman': 'relik'}
TIERS = ['normal', 'unique', 'set', 'rare', 'legendary', 'fabled', 'mythic']
EVENT_SETS = ('Wynnterfest', 'Hallowynn')
SET_OF, SET_SP = {}, {}  # Teil -> Set, Set -> {Anzahl: Skillpunkte}; gefüllt von load_items


def set_step(steps, count):
    """Der Bonus bei dieser Anzahl: die höchste Stufe bis dahin, sonst None."""
    return next((steps[n] for n in range(count, 0, -1) if n in steps), None)


def set_points(gear):
    """Skillpunkte, die die Teile als Set geben (wie Planner.setBonus in der Mod)."""
    counts = {}
    for it in gear:
        name = SET_OF.get(it['name'])
        if name in SET_SP:
            counts[name] = counts.get(name, 0) + 1
    out = [0] * 5
    for name, n in counts.items():
        bonus = set_step(SET_SP[name], n)
        if bonus:
            out = [a + b for a, b in zip(out, bonus)]
    return out


def clean(s):
    s = re.sub(r'<[^>]+>', '', str(s))
    s = re.sub(r'[\ue000-\uf8ff\U000f0000-\U0010ffff]', '', s)
    return re.sub(r'\s+', ' ', s).strip()


def skill_budget(level):
    return max(0, min(200, 2 * (level - 1)))


# ---------------------------------------------------------------- Items

def source_of(it):
    """Fundort als "art|name"; die Mod macht daraus Text in der gewählten Sprache."""
    meta = it.get('dropMeta') or {}
    t = meta.get('type')
    t = t[0] if isinstance(t, list) else t
    if t in ('quest', 'merchant', 'miniboss', 'challenge', 'altar', 'raid', 'dungeon', 'discovery'):
        return f"{t}|{meta.get('name', '')}"
    q = (it.get('requirements') or {}).get('quest')
    if q:
        return f'quest|{q}'
    kind = {'normal': 'drop', 'lootchest': 'lootchest', 'dungeon': 'dungeon'}.get(it.get('dropRestriction'), 'special')
    return f'{kind}|'


def ident(it, key):
    v = (it.get('identifications') or {}).get(key)
    if isinstance(v, dict):
        return v.get('raw', 0)
    return v or 0


def element_damage(it):
    """Mittlerer Grundschaden einer Waffe: neutral, Erde, Donner, Wasser, Feuer, Luft."""
    base = it.get('base')
    if it.get('type') != 'weapon' or not isinstance(base, dict):
        return None
    out = []
    for element in ('', 'Earth', 'Thunder', 'Water', 'Fire', 'Air'):
        v = base.get(f'base{element}Damage', 0)
        out.append((v['min'] + v['max']) / 2 if isinstance(v, dict) else v)
    return out


def data_file(data_dir, *names):
    """Erste vorhandene Datei: neuer API-Abzug (data/api-JJJJ-MM-TT) oder alte Namen in data/."""
    for name in names:
        path = os.path.join(data_dir, name)
        if os.path.exists(path):
            return path
    raise FileNotFoundError(f'{names} nicht in {data_dir}')


def load_items(data_dir):
    raw = json.load(open(data_file(data_dir, 'items_full.json', 'items.json'), encoding='utf-8'))
    raw = list(raw.values()) if isinstance(raw, dict) else raw
    sets = json.load(open(data_file(data_dir, 'sets.json', 'v3_item_sets.json'), encoding='utf-8'))
    set_of, set_bonus = {}, {}
    for name, s in sets.items():
        for piece in s.get('parts') or []:
            set_of[clean(piece)] = name
        set_bonus[name] = {int(n): b.get('minor') or {} for n, b in (s.get('bonuses') or {}).items()}
    SET_OF.clear()
    SET_OF.update(set_of)
    SET_SP.clear()
    for name, steps in set_bonus.items():
        sp = {n: [b.get(k, 0) for k in RAW_SKILLS] for n, b in steps.items()}
        if any(any(v) for v in sp.values()):
            SET_SP[name] = sp
    items = []
    for it in raw:
        if it.get('type') not in ('weapon', 'armour', 'accessory'):
            continue
        if it.get('restriction') == 'quest_item':
            continue
        name = it.get('displayName') or it.get('internalName')
        meta = it.get('dropMeta') or {}
        mtype = meta.get('type')
        mtypes = mtype if isinstance(mtype, list) else [mtype]
        obtainable = not (it.get('dropRestriction') == 'never' and not meta and name not in set_of) \
            and 'event' not in mtypes and not str(set_of.get(name, '')).startswith(EVENT_SETS)
        req = it.get('requirements') or {}
        tier = it.get('tier') or 'normal'
        majors = it.get('majorIds') or {}
        items.append({
            'name': name,
            'slot': it.get('subType'),
            'level': req.get('level', 0),
            'tier': tier,
            'req': [req.get(s, 0) for s in SKILLS],
            'sp': [int(ident(it, k)) for k in RAW_SKILLS],
            'ids': {k: ident(it, k) for k in (it.get('identifications') or {})},
            'hp': (it.get('base') or {}).get('baseHealth', 0) if isinstance(it.get('base'), dict) else 0,
            'dps': it.get('averageDps', 0),
            'el': element_damage(it),
            'powder': it.get('powderSlots') or 0,
            'majors': [[k, ' '.join(re.sub(r'<[^>]+>', '', str(v)).split())] for k, v in majors.items()],
            'elements': it.get('elements') or [],
            'major': clean(json.dumps(majors, ensure_ascii=False)) if majors else '',
            'set': set_of.get(name),
            'source': source_of(it),
            'obtainable': obtainable,
        })
    for it in items:
        if isinstance(it['hp'], dict):
            it['hp'] = it['hp'].get('raw', 0)
    return items, set_bonus


# ---------------------------------------------------------------- Bewertung

def item_score(it, w, elements, level):
    """Nutzwert eines Items für ein Gewichtsprofil auf einer Levelstufe."""
    lv = max(level, 5)
    s = 0.0
    g = w.get
    for key, v in it['ids'].items():
        if not v:
            continue
        low = key.lower()
        elem = next((e for e in ELEMENTS if e in low), None)
        if 'spellcost' in low:
            n = 1 if key[-len('1stSpellCost'):][0] == '1' or '1st' in key else 0
            gain = -v / 3.0 if key.startswith('raw') else -v / 30.0
            s += gain * g('cost', 0) * (g('c1', 1) if n else 1)
        elif key.endswith('Defence'):
            s += v / 100.0 * g('def', 0)
        elif 'damage' in low and key != 'criticalDamageBonus':
            val = v / (4.0 * lv + 20) if key.startswith('raw') else v / 100.0
            if 'spell' in low:
                m = g('spell', 0)
            elif 'mainattack' in low:
                m = g('main', 0)
            else:
                m = max(g('spell', 0), g('main', 0))
            if elem:
                m *= 1.0 if elem in elements else 0.15
            elif 'elemental' in low:
                m *= 0.9 if elements else 0.5
            s += val * m
        elif key == 'criticalDamageBonus':
            s += v / 100.0 * max(g('spell', 0), g('main', 0)) * 0.5
        elif key == 'rawHealth':
            s += v / (35.0 * lv + 100) * g('hp', 0)
        elif key == 'healthRegenRaw':
            # Ein Minus zieht dauernd Leben ab und wiegt darum dreifach
            s += v / (4.0 * lv + 10) * g('sustain', 0) * (0.6 if v > 0 else 1.8)
        elif key == 'healthRegen':
            s += v / 100.0 * g('sustain', 0) * 0.5
        elif key == 'lifeSteal':
            s += v / (6.0 * lv + 20) * g('sustain', 0)
        elif key == 'manaRegen':
            s += v / 10.0 * g('mana', 0)
        elif key == 'manaSteal':
            s += v / 10.0 * g('mana', 0) * (1.0 if g('main', 0) >= g('spell', 0) * 0.4 else 0.7)
        elif key == 'rawMaxMana':
            s += v / 30.0 * g('mana', 0) * 0.5
        elif key in ('walkSpeed', 'sprint'):
            s += v / 100.0 * g('speed', 0) * (1.0 if key == 'walkSpeed' else 0.3)
        elif key == 'sprintRegen':
            s += v / 100.0 * g('speed', 0) * 0.2
        elif key == 'jumpHeight':
            s += v / 2.0 * g('jump', 0)
        elif key == 'rawAttackSpeed':
            s += v / 3.0 * g('atkspd', 0)
        elif key == 'exploding':
            s += v / 100.0 * g('explode', 0)
        elif key == 'poison':
            s += v / (40.0 * lv + 100) * g('poison', 0)
        elif key in ('thorns', 'reflection'):
            s += v / 100.0 * g('thorns', 0)
        elif key in ('lootBonus', 'lootQuality', 'stealing'):
            s += v / 100.0 * g('loot', 0) * (1.0 if key == 'lootBonus' else 0.5)
        elif key == 'combatExperience':
            s += v / 100.0 * g('xp', 0)
        elif key == 'healingEfficiency':
            s += v / 100.0 * g('heal', 0)
        elif key in RAW_SKILLS:
            s += v / 25.0
    if it['hp']:
        s += it['hp'] / (35.0 * lv + 100) * g('hp', 0) * 0.6
    if it['slot'] in WEAPON_OF.values():
        dps = it['dps'] / (6.0 * lv + 20)
        match = 1.0
        if elements:
            match = 1.0 + 0.35 * len(set(it['elements']) & set(elements)) / len(elements)
        s += dps * match * g('weapon', 3.0)
    if it['major']:
        hits = sum(1 for k in w.get('majorwords', []) if k.lower() in it['major'].lower())
        s += 0.15 + 0.5 * hits
    for i, e in enumerate(['earth', 'thunder', 'water', 'fire', 'air']):
        if it['req'][i] and elements and e not in elements:
            s -= it['req'][i] / 250.0
    return s


# ---------------------------------------------------------------- Harte Grenzen gegen Nachteile

HP_FLOOR = 0.6        # [Vermutung] Mindestleben: Anteil vom üblichen Leben der Stufe (typical_health)
HP_FLOOR_GLASS = 0.4  # für Glaskanonen
SPEED_MIN = -15       # langsamer soll kein vorgeschlagener Build machen
_TYPICAL = {}


def typical_health(items, high):
    """Übliches Leben auf einer Stufe: Grundleben plus je Platz der Median aller erhältlichen Teile der letzten 20 Level."""
    if high not in _TYPICAL:
        total = 5 * high + 5
        for slot in ('helmet', 'chestplate', 'leggings', 'boots', 'ring', 'ring', 'bracelet', 'necklace'):
            values = sorted((it['hp'] or 0) + (it['ids'].get('rawHealth') or 0) for it in items
                            if it['slot'] == slot and high - 19 <= it['level'] <= high and it['obtainable'])
            total += values[len(values) // 2] if values else 0
        _TYPICAL[high] = total
    return _TYPICAL[high]


def limits(items, high, share=HP_FLOOR):
    typical = typical_health(items, high)
    return {'typical': typical, 'floor': share * typical, 'base': 5 * high + 5}


def drawbacks(it):
    """Werte, bei denen ein Minus dauerhaft schadet: Lebensregeneration, Lebensraub, Mana, Tempo; dazu das Leben."""
    ids = it['ids']
    return (ids.get('healthRegenRaw', 0), ids.get('lifeSteal', 0), ids.get('manaRegen', 0), ids.get('walkSpeed', 0),
            (it['hp'] or 0) + ids.get('rawHealth', 0), ids.get('healthRegen', 0))


def burden(gear, set_bonus, lim, full=True):
    """0 = alle Grenzen eingehalten, sonst wie weit darüber. Lebensregeneration tickt alle 4 Sekunden, ein Minus zieht
    dauernd Leben ab (Wiki „Identifications“); darum darf die Summe nie negativ sein, ebenso Lebensraub und Mana.
    full=False: noch nicht alle Plätze belegt, das Mindestleben zählt dann anteilig."""
    total, counts = [0] * 6, {}
    for it in gear:
        total = [a + b for a, b in zip(total, drawbacks(it))]
        if it['set']:
            counts[it['set']] = counts.get(it['set'], 0) + 1
    for name, n in counts.items():
        bonus = set_step(set_bonus.get(name) or {}, n)
        if bonus:
            ids = {k: v for k, v in bonus.items() if isinstance(v, int)}
            total = [a + b for a, b in zip(total, drawbacks({'ids': ids, 'hp': 0}))]
    regen, steal, mana, speed, hp, percent = total
    # Prozente wirken nur auf den festen Wert; unter -100 % kippt er ins Minus (vorsichtige Annahme, siehe wissen/)
    if regen > 0:
        regen *= 1 + percent / 100
    out = max(0, -regen) / (0.02 * lim['typical']) + max(0, -steal) / (0.05 * lim['typical']) \
        + max(0, -mana) / 5 + max(0, SPEED_MIN - speed) / 10
    floor = lim['floor'] - lim['base']
    if not full:
        floor *= sum(1 for it in gear if it['slot'] in ('helmet', 'chestplate', 'leggings', 'boots')) / 4 * 0.8
    return out + max(0, floor - hp) / (0.2 * lim['typical'])


def drains(it, high):
    """Zieht das Teil für sich allein spürbar Leben ab (je Tick mehr als 1 % eines üblichen Lebens, oder
    seine Prozente löschen die Regeneration ganz)? Solche Teile schlägt die
    Mod nie vor, auch nicht ausgeglichen: Fehlt dem Spieler ein anderes Teil, blutet er sonst aus. Wie Judge.drains."""
    return it['ids'].get('healthRegenRaw', 0) < -0.01 * (60 * high + 100) or it['ids'].get('healthRegen', 0) <= -100


def harmless(it):
    return min(drawbacks(it)) >= 0


# ---------------------------------------------------------------- Set zusammenstellen

def min_assigned(gear):
    """Kleinste Skillpunkt-Verteilung, mit der alle Teile getragen werden können, oder None.
    Waffenboni zählen nicht für andere Teile."""
    total = set_points(gear)
    for it in gear:
        if it['slot'] not in WEAPON_OF.values():
            for a in range(5):
                total[a] += it['sp'][a]
    need = [0] * 5
    for it in gear:
        weapon = it['slot'] in WEAPON_OF.values()
        for a in range(5):
            r = it['req'][a]
            if r:
                have = total[a] - (0 if weapon else it['sp'][a])
                if r - have > need[a]:
                    need[a] = r - have
    if max(need) > 100:
        return None
    # Anzieh-Reihenfolge prüfen
    order = sorted(gear, key=lambda i: (i['slot'] in WEAPON_OF.values(), sum(i['req'])))
    for _ in range(600):
        if max(need) > 100:
            return None
        rest, on, cur, missing = list(order), [], need[:], None
        while rest:
            for idx, it in enumerate(rest):
                if all(not it['req'][a] or cur[a] >= it['req'][a] for a in range(5)):
                    on.append(rest.pop(idx))
                    cur = [n + b for n, b in zip(need, set_points(on))]
                    for worn in on:
                        if worn['slot'] not in WEAPON_OF.values():
                            cur = [c + p for c, p in zip(cur, worn['sp'])]
                    break
            else:
                first = rest[0]
                missing = next(a for a in range(5) if first['req'][a] and cur[a] < first['req'][a])
                break
        if missing is None:
            return need
        need[missing] += 1
    return None


def set_value(gear, set_bonus, w, elements, level):
    counts = {}
    for it in gear:
        if it['set']:
            counts[it['set']] = counts.get(it['set'], 0) + 1
    total = 0.0
    for name, n in counts.items():
        bonus = set_step(set_bonus.get(name) or {}, n)
        if bonus:
            fake = {'ids': {k: v for k, v in bonus.items() if isinstance(v, int)},
                    'hp': 0, 'slot': 'x', 'major': '', 'req': [0] * 5}
            total += item_score(fake, w, elements, level)
    return total


def beam(cands, budget, set_bonus, w, elements, level, width, lim, forced=()):
    states = [((), 0.0, [0] * 5)]
    forced = list(forced)
    for slot in SLOTS:
        pool = cands.get(slot, [])
        take = next((f for f in forced if f[1]['slot'] == slot), None)
        if take:
            forced.remove(take)
            pool = [take]
        nxt = {}
        for gear, score, _ in states:
            for sc, it in pool:
                g = gear + (it,)
                need = min_assigned(g)
                if need is None or sum(need) > budget:
                    continue
                key = tuple(sorted(x['name'] for x in g))
                if key not in nxt:
                    nxt[key] = (g, score + sc, need)
        if nxt:
            load = {k: burden(s[0], set_bonus, lim, False) for k, s in nxt.items()}
            ranked = sorted(nxt, key=lambda k: (-(nxt[k][1] - 0.6 * sum(nxt[k][2]) / max(budget, 1) - min(3.0, load[k])), k))
            # Dazu die Zusammenstellungen mit den wenigsten Nachteilen, sonst geht am Ende keine mehr auf
            clean_ = sorted(ranked[width:], key=lambda k: load[k])[:width // 2]
            # und einige mit wenig Skillpunkten, damit für jeden Platz noch etwas anziehbar bleibt
            taken = set(ranked[:width] + clean_)
            cheap = sorted((k for k in ranked if k not in taken), key=lambda k: sum(nxt[k][2]))[:width // 4]
            states = [nxt[k] for k in ranked[:width] + clean_ + cheap]
        # Slot ohne passendes Item bleibt leer

    def final(s):
        return s[1] + set_value(s[0], set_bonus, w, elements, level) + 0.5 * (budget - sum(s[2])) / max(budget, 1)

    # Harte Grenzen: erst alle Plätze belegt, dann ohne Nachteile, erst danach zählt der Wert
    def rank(s):
        return len(s[0]), -round(burden(s[0], set_bonus, lim), 6), final(s)

    best = max(states, key=rank)
    return rank(best), best[0], best[2]


def best_set(items, set_bonus, cls, w, elements, low, high, luxury, forced=()):
    budget = skill_budget(high)
    lim = limits(items, high, HP_FLOOR_GLASS if w.get('hp', 0) <= 0.2 else HP_FLOOR)
    cands = {}
    in_range = []
    for it in items:
        if not it['obtainable'] or it['level'] > high or it['level'] < low - 30 or drains(it, high):
            continue
        slot = it['slot']
        if slot in WEAPON_OF.values():
            if slot != WEAPON_OF[cls]:
                continue
            slot = 'weapon'
        if not luxury and it['tier'] in ('fabled', 'mythic'):
            continue
        sc = item_score(it, w, elements, high)
        entry = dict(it, slot=it['slot'])
        in_range.append((sc, entry))
        cands.setdefault(slot, []).append((sc, entry))
    for slot, lst in cands.items():
        lst.sort(key=lambda p: -p[0])
        keep = lst[:18]
        easy = [p for p in lst[18:] if sum(p[1]['req']) <= budget * 0.15][:5]
        safe = [p for p in lst[18:] if p not in easy and harmless(p[1])][:8]
        cands[slot] = keep + easy + safe
    if 'weapon' in cands:
        cands[WEAPON_OF[cls]] = cands['weapon']
    slot_names = [WEAPON_OF[cls] if s == 'weapon' else s for s in SLOTS]

    def run(width, forced=()):
        global SLOTS
        saved = SLOTS
        SLOTS = slot_names
        try:
            return beam(cands, budget, set_bonus, w, elements, high, width, lim, forced)
        finally:
            SLOTS = saved

    if forced:
        return run(24, [(item_score(it, w, elements, high), it) for it in forced])
    best = run(24)
    by_set = {}
    for sc, it in in_range:
        if it['set'] and it['slot'] != WEAPON_OF[cls]:
            by_set.setdefault(it['set'], {}).setdefault(it['name'], (sc, it))
    ranked = []
    for name, pieces in by_set.items():
        if len(pieces) < 2:
            continue
        lst = list(pieces.values())
        val = sum(p[0] for p in lst) + set_value([p[1] for p in lst], set_bonus, w, elements, high)
        ranked.append((val / len(lst), name, lst))
    ranked.sort(key=lambda r: -r[0])
    for _, _, pieces in ranked[:3]:
        attempt = run(8, pieces)
        if attempt[0] > best[0]:
            best = attempt
    return best


def distribute(need, budget, prio):
    """Rest-Skillpunkte nach Priorität verteilen, höchstens 100 pro Attribut."""
    pts = need[:]
    rest = budget - sum(pts)
    while rest > 0:
        open_ = [a for a in range(5) if pts[a] < 100 and prio[a] > 0]
        if not open_:
            break
        a = max(open_, key=lambda i: prio[i] / (pts[i] + 8))
        pts[a] += 1
        rest -= 1
    return pts


# ---------------------------------------------------------------- Ability-Baum

def load_tree(data_dir, cls):
    tree = json.load(open(data_file(data_dir, f'tree_{cls}.json', f'v3_ability_tree_{cls}.json'), encoding='utf-8'))
    amap = json.load(open(data_file(data_dir, f'map_{cls}.json', f'v3_ability_map_{cls}.json'), encoding='utf-8'))
    nodes = {}
    for page, content in tree['pages'].items():
        for nid, v in content.items():
            desc = [clean(x) for x in v.get('description', [])]
            text = ' '.join(desc)
            arch = next((a for a in tree['archetypes']
                         if f"{clean(tree['archetypes'][a]['name'])}" .replace(' Archetype', '') + ' Archetype' in desc), None)
            req = v.get('requirements') or {}
            combo = re.search(r'Click Combo: ?(LEFT|RIGHT)-(LEFT|RIGHT)-(LEFT|RIGHT)', text)
            nodes[nid] = {
                'name': clean(v.get('name')), 'text': text, 'arch': arch,
                'cost': req.get('ABILITY_POINTS', 1), 'need': req.get('NODE') or [],
                'archreq': req.get('ARCHETYPE'), 'locks': v.get('locks') or [],
                'pos': (int(page), v['coordinates']['y'], v['coordinates']['x']),
                'combo': ''.join('L' if c == 'LEFT' else 'R' for c in combo.groups()) if combo else '',
            }
    # Sperren vereinheitlichen: die API schreibt manche IDs anders oder nennt Knoten, die es nicht gibt
    lower = {n.lower(): n for n in nodes}
    for node in nodes.values():
        node['locks'] = [lower[x.lower()] for x in node['locks'] if x.lower() in lower]
    adj = {n: set() for n in nodes}
    for page in amap.values():
        for e in page:
            if e.get('type') != 'connector':
                continue
            fam = [f for f in e.get('family', []) if f in nodes]
            for a in fam:
                adj[a].update(f for f in fam if f != a)
    root = min(nodes, key=lambda n: nodes[n]['pos'])
    names = {a: clean(v['name']).replace(' Archetype', '') for a, v in tree['archetypes'].items()}
    return {'nodes': nodes, 'adj': adj, 'root': root, 'arch_names': names}


def arch_key(tree, name):
    """Anforderungen nennen mal den Schlüssel (sniper), mal den Anzeigenamen (sharpshooter)."""
    wanted = str(name).lower().replace(' ', '')
    if name in tree['arch_names']:
        return name
    key = next((k for k, v in tree['arch_names'].items() if v.lower().replace(' ', '') == wanted), None)
    assert key, ('Unbekannter Archetyp', name)
    return key


def arch_ok(tree, have, nid):
    req = tree['nodes'][nid]['archreq']
    if not req:
        return True
    count = sum(1 for n in have if tree['nodes'][n]['arch'] and
                (tree['nodes'][n]['arch'] == req.get('name') or
                 tree['arch_names'][tree['nodes'][n]['arch']].lower().replace(' ', '') ==
                 str(req.get('name')).lower().replace(' ', '')))
    return count >= req.get('amount', 0)


def node_value(node, arch, elements, words, spellish):
    v = 0.3
    if node['arch'] == arch:
        v += 3.0
    elif node['arch']:
        v -= 0.2
    text = (node['name'] + ' ' + node['text']).lower()
    for e in elements:
        if f'{e} damage' in text:
            v += 0.8
    v += min(5.0, sum(2.0 for k in words if k in text))
    if 'cost' in node['name'].lower() or node['text'].startswith('Mana Cost:'):
        v += 1.5 * spellish
    if node['combo']:
        v += 4.0
    return v


def ability_order(tree, arch, elements, words, spellish, max_ap=50):
    nodes, adj = tree['nodes'], tree['adj']
    value = {n: node_value(nodes[n], arch, elements, words, spellish) for n in nodes}
    have, ap = [], 0

    def blocked(n, chosen):
        return any(l in chosen for l in nodes[n]['locks']) or any(n in nodes[c]['locks'] for c in chosen)

    while True:
        chosen = set(have)
        # kürzeste Wege vom freigeschalteten Teil aus
        paths = {}
        frontier = [(0, [tree['root']])] if not have else []
        for h in have:
            for m in sorted(adj[h]):
                if m not in chosen:
                    frontier.append((0, [m]))
        while frontier:
            # Gleichstand nach dem Pfad selbst brechen: sonst hing die Reihenfolge an Pythons Hash-Zufall
            frontier.sort(key=lambda p: (p[0], -sum(value[x] for x in p[1]), p[1]))
            cost, path = frontier.pop(0)
            n = path[-1]
            if n in paths:
                continue
            before = chosen | set(path[:-1])
            if blocked(n, before) or any(r not in before for r in nodes[n]['need']) or not arch_ok(tree, before, n):
                continue
            total = cost + nodes[n]['cost']
            if ap + total > max_ap:
                continue
            paths[n] = (total, path)
            for m in sorted(adj[n]):
                if m not in before and m not in paths:
                    frontier.append((total, path + [m]))
        if not paths:
            break
        best = max(paths, key=lambda n: (sum(value[x] for x in paths[n][1]) / paths[n][0]
                                         + 0.25 * value[n], -paths[n][0], n))
        for n in paths[best][1]:
            have.append(n)
            ap += nodes[n]['cost']
    return have


def check_order(tree, order):
    have, ap = set(), 0
    for n in order:
        node = tree['nodes'][n]
        assert not have or tree['adj'][n] & have, f'{n} nicht verbunden'
        assert all(r in have for r in node['need']), f'{n} Voraussetzung fehlt'
        assert arch_ok(tree, have, n), f'{n} Archetyp-Anzahl fehlt'
        assert not any(l in have for l in node['locks']), f'{n} gesperrt'
        have.add(n)
        ap += node['cost']
    assert ap <= 50
    return ap


# ---------------------------------------------------------------- Build-Definitionen

def W(**kw):
    base = dict(weapon=3.0, spell=0.0, main=0.0, hp=0.6, sustain=0.6, mana=0.8, cost=0.8, speed=0.4, jump=0.0,
                explode=0.0, poison=0.0, thorns=0.0, loot=0.0, xp=0.0, heal=0.0, atkspd=0.0, c1=1.0)
    base.update({'def': 0.2})
    base.update(kw)
    return base


ARCH = {'archer': ['boltslinger', 'sniper', 'trapper'], 'warrior': ['berserker', 'monk', 'tank'],
        'mage': ['priest', 'blitz', 'arcane'], 'assassin': ['shadestepper', 'trickster', 'acrobat'],
        'shaman': ['summoner', 'ritualist', 'bloodmagik']}
ARCH_DE = {'boltslinger': 'Boltslinger', 'sniper': 'Scharfschütze', 'trapper': 'Fallensteller',
           'berserker': 'Gefallener', 'monk': 'Kampfmönch', 'tank': 'Paladin',
           'priest': 'Lichtbieger', 'blitz': 'Rissläufer', 'arcane': 'Arkanist',
           'shadestepper': 'Schattengänger', 'trickster': 'Trickser', 'acrobat': 'Akrobat',
           'summoner': 'Beschwörer', 'ritualist': 'Ritualist', 'bloodmagik': 'Blutmagier'}
ARCH_ICON = {'boltslinger': 'crossbow', 'sniper': 'spyglass', 'trapper': 'cobweb', 'berserker': 'netherite_axe',
             'monk': 'feather', 'tank': 'shield', 'priest': 'glowstone', 'blitz': 'ender_eye',
             'arcane': 'amethyst_shard', 'shadestepper': 'black_dye', 'trickster': 'ender_pearl',
             'acrobat': 'rabbit_foot', 'summoner': 'zombie_head', 'ritualist': 'totem_of_undying',
             'bloodmagik': 'redstone'}
MOVE = {'archer': ['escape'], 'warrior': ['charge', 'leap'], 'mage': ['teleport'],
        'assassin': ['dash', 'leap'], 'shaman': ['haul']}


def themed(cls):
    """Spielstile, die es für jede Klasse gibt, plus eigene je Klasse.
    (Kürzel, Name, Icon, Rubrik, Beschreibung, Archetyp, Elemente, Gewichte, Stichwörter, Zauberlastigkeit)"""
    a1, a2, a3 = ARCH[cls]
    noun = {'archer': 'Schütze', 'warrior': 'Krieger', 'mage': 'Magier', 'assassin': 'Assassine',
            'shaman': 'Schamane'}[cls]
    move = MOVE[cls]
    common = [
        # Allrounder auf dem Archetyp, den Wynncraft (API /v3/classes) als den einfachsten der Klasse führt
        ('allround', f'Allround-{noun}', 'iron_axe', 'Sicher',
         'Solider Schaden und genug Leben: für Quests und die offene Welt.',
         {'archer': a1, 'warrior': a2, 'mage': a2, 'assassin': a1, 'shaman': a1}[cls], [],
         W(weapon=3.0, spell=2.0, hp=1.5, sustain=1.5, mana=1.5), ['damage', 'area', 'heal'], 1.2),
        ('start', f'Einsteiger-{noun}', 'wooden_sword', 'Einsteiger',
         'Verzeiht Fehler: viel Leben, Heilung und genug Mana. Damit fängst du an.',
         {'archer': a1, 'warrior': a3, 'mage': a1, 'assassin': a3, 'shaman': a3}[cls], [],
         W(spell=1.5, main=1.0, hp=1.5, sustain=1.5, mana=1.2), ['heal', 'life'], 1.0),
        ('tank', f'Unsterblicher {noun}', 'netherite_chestplate', 'Sicher',
         'Stehenbleiben und überleben. Gut für Bosse, die du sonst nicht schaffst.',
         {'archer': a3, 'warrior': a3, 'mage': a1, 'assassin': a2, 'shaman': a3}[cls], ['fire', 'earth'],
         W(weapon=2.0, spell=0.7, hp=2.5, sustain=2.0, **{'def': 1.0}),
         ['resistance', 'heal', 'shield', 'guard', 'defence', 'health'], 0.7),
        ('speed', f'Turbo-{noun}', 'sugar', 'Spaß',
         'Alles auf Tempo: du rennst an allem vorbei. Perfekt für Quests und Wege.',
         {'archer': a1, 'warrior': a2, 'mage': a2, 'assassin': a3, 'shaman': a2}[cls], ['air'],
         W(weapon=1.5, spell=0.8, speed=4.0), ['speed', 'sprint'] + move, 0.8),
        ('jump', f'Sprung-{noun}', 'rabbit_foot', 'Spaß',
         'Hoch hinaus: Sprunghöhe und Bewegungszauber, danach von oben draufhauen.',
         {'archer': a2, 'warrior': a1, 'mage': a2, 'assassin': a3, 'shaman': a2}[cls], ['air', 'fire'],
         W(weapon=2.0, spell=1.0, jump=4.0, explode=1.0, speed=0.8), ['jump', 'leap', 'smash', 'air'] + move, 0.8),
        ('boom', f'Sprengmeister-{noun}', 'tnt', 'Spaß',
         'Gegner explodieren und reißen die Gruppe mit.',
         {'archer': a3, 'warrior': a1, 'mage': a3, 'assassin': a2, 'shaman': a2}[cls], ['fire', 'earth'],
         W(spell=1.5, explode=3.5), ['explo', 'bomb', 'blast', 'area'], 1.0),
        ('gift', f'Gift-{noun}', 'spider_eye', 'Spaß',
         'Einmal treffen, weglaufen, zusehen wie das Gift arbeitet.',
         {'archer': a3, 'warrior': a1, 'mage': a3, 'assassin': a2, 'shaman': a1}[cls], ['earth'],
         W(weapon=1.5, spell=0.7, main=1.0, poison=3.5, speed=0.8), ['poison', 'trap', 'duration'], 0.6),
        ('dorn', f'Stachel-{noun}', 'cactus', 'Spaß',
         'Wer dich schlägt, tut sich selbst weh: Dornen und Reflexion.',
         {'archer': a3, 'warrior': a3, 'mage': a1, 'assassin': a2, 'shaman': a1}[cls], ['earth', 'fire'],
         W(weapon=1.5, spell=0.7, hp=1.5, sustain=1.5, thorns=3.0), ['reflect', 'resistance', 'shield'], 0.6),
        ('nahkampf', f'Dauerfeuer-{noun}', 'iron_sword', 'Stark',
         'Kaum Zauber, dafür Normalangriffe mit viel Schaden. Einfach zu spielen.',
         {'archer': a1, 'warrior': a2, 'mage': a3, 'assassin': a3, 'shaman': a2}[cls], ['thunder', 'earth'],
         W(main=3.0, atkspd=1.5, sustain=1.2), ['main attack', 'melee', 'attack speed', 'mastery'], 0.4),
        ('mana', f'Dauerzauber-{noun}', 'lapis_lazuli', 'Stark',
         'Mana geht nie aus: du zauberst ohne Pause.',
         {'archer': a1, 'warrior': a2, 'mage': a2, 'assassin': a1, 'shaman': a2}[cls], ['water', 'thunder'],
         W(spell=2.0, mana=3.0, cost=3.0), ['mana', 'cost'], 2.0),
        ('glas', f'Glaskanonen-{noun}', 'blaze_powder', 'Stark',
         'Maximaler Schaden, fast keine Verteidigung. Nur wer gut ausweicht.',
         {'archer': a2, 'warrior': a1, 'mage': a3, 'assassin': a1, 'shaman': a1}[cls], ['thunder', 'fire'],
         W(weapon=4.0, spell=3.0, main=1.0, hp=0.1, sustain=0.2), ['damage', 'critical', 'power'], 1.2),
        ('xp', f'XP-Raser-{noun}', 'experience_bottle', 'Farmen',
         'Schneller leveln: XP-Bonus und Tempo, um an Grind-Spots Runden zu drehen.',
         {'archer': a1, 'warrior': a2, 'mage': a2, 'assassin': a3, 'shaman': a1}[cls], [],
         W(spell=2.0, xp=4.0, speed=1.0, mana=1.2), ['area', 'damage', 'speed'], 1.2),
        ('loot', f'Schatzjäger-{noun}', 'chest', 'Farmen',
         'Mehr Beute und Emeralds aus Gegnern und Kisten.',
         {'archer': a1, 'warrior': a1, 'mage': a2, 'assassin': a1, 'shaman': a1}[cls], [],
         W(spell=1.2, loot=4.0, speed=1.0), ['loot', 'area', 'speed'], 1.0),
        ('regen', f'Regenbogen-{noun}', 'nether_star', 'Spaß',
         'Alle fünf Elemente gleichzeitig. Bunt, teuer an Skillpunkten, macht Laune.',
         {'archer': a1, 'warrior': a2, 'mage': a3, 'assassin': a3, 'shaman': a2}[cls], list(ELEMENTS),
         W(spell=2.0, main=1.0), ['element'], 1.0),
    ]
    own = {
        'archer': [
            ('flucht', 'Fluchtkünstler', 'elytra', 'Spaß',
             'Escape ohne Ende: nie erwischt werden und aus der Luft schießen.',
             a1, ['air'], W(spell=1.5, speed=2.5, jump=2.0, mana=2.0, cost=2.0, c1=1.0),
             ['escape', 'speed', 'jump', 'air'], 2.0),
            ('smash', 'Himmelsschmetterer', 'anvil', 'Spaß',
             'Hochspringen, Escape, Bombe nach unten: der Smash-Schütze.',
             a2, ['fire', 'air'], W(spell=2.0, jump=3.0, explode=2.0), ['bomb', 'escape', 'fire', 'jump'], 1.2),
            ('spezial', 'Spezial-Scharfschütze', 'target', 'Stark',
             'Weit weg bleiben, ein Schuss, ein Treffer. Für Bosse.',
             a2, ['thunder', 'earth'], W(weapon=4.0, spell=3.0, mana=1.2),
             ['focus', 'power shot', 'arrow bomb', 'critical', 'range'], 1.2),
        ],
        'warrior': [
            ('wirbel', 'Wirbelwind', 'wind_charge', 'Stark', 'Drehen, drehen, drehen: Gruppen wegfegen.',
             a2, ['air', 'thunder'], W(spell=2.5, mana=2.0, cost=2.0), ['spin', 'uppercut', 'air'], 1.8),
            ('sturm', 'Donnerkrieger', 'lightning_rod', 'Stark', 'Bash mit Blitz: kurze, harte Einschläge.',
             a1, ['thunder'], W(weapon=3.5, spell=2.5), ['bash', 'thunder', 'berserk'], 1.2),
            ('heiler', 'Schutzengel', 'golden_apple', 'Sicher', 'Heilt und schützt die Gruppe im Raid.',
             a3, ['water'], W(weapon=2.0, spell=1.0, heal=3.0, hp=1.8, sustain=2.0),
             ['heal', 'war scream', 'allies', 'guard'], 1.2),
        ],
        'mage': [
            ('meteor', 'Meteorwerfer', 'fire_charge', 'Stark', 'Ein Meteor, ein leerer Platz.',
             a3, ['fire', 'earth'], W(spell=3.0, mana=1.5, explode=1.0), ['meteor', 'fire', 'burn'], 1.4),
            ('heiler', 'Lebensquelle', 'golden_apple', 'Sicher', 'Heal ist deine Waffe und rettet Freunde.',
             a1, ['water'], W(weapon=2.0, spell=1.5, heal=4.0, mana=2.0, cost=2.0),
             ['heal', 'allies', 'orphion', 'light'], 2.0),
            ('frost', 'Frostmagier', 'snowball', 'Stark', 'Gegner einfrieren und in Ruhe erledigen.',
             a3, ['water'], W(spell=2.5, mana=2.0), ['ice snake', 'ice', 'freez', 'slow', 'water'], 1.6),
        ],
        'assassin': [
            ('oneshot', 'Einschlag-Attentäter', 'netherite_sword', 'Stark', 'Unsichtbar ran, ein Schlag, weg.',
             a1, ['thunder', 'earth'], W(weapon=4.0, spell=2.0, main=2.5), ['vanish', 'backstab', 'critical', 'marked'], 0.8),
            ('rauch', 'Nebelmeister', 'campfire', 'Spaß', 'Rauchbomben überall, Gegner sehen nichts.',
             a2, ['water', 'earth'], W(spell=2.5, mana=2.0), ['smoke', 'bomb', 'clone'], 1.6),
            ('wirbel', 'Kunstspringer', 'slime_ball', 'Spaß', 'Kombos aus Dash, Leap und Spin, nie am Boden.',
             a3, ['air'], W(spell=2.0, jump=2.0, speed=2.0, mana=1.8, cost=1.8),
             ['leap', 'dash', 'spin', 'air'], 1.8),
        ],
        'shaman': [
            ('totem', 'Totem-Festung', 'end_crystal', 'Sicher', 'Totem stellen, abschirmen, abwarten.',
             a1, ['earth', 'water'], W(spell=2.5, hp=1.5, sustain=1.5), ['totem', 'aura', 'heal'], 1.2),
            ('tanz', 'Maskentänzer', 'carved_pumpkin', 'Spaß', 'Masken wechseln wie im Ritual.',
             a2, ['thunder', 'air'], W(spell=2.0, speed=2.0, mana=1.8), ['mask', 'haul', 'aura'], 1.6),
            ('blut', 'Blutpakt', 'nether_wart', 'Stark', 'Leben gegen Schaden. Riskant und sehr stark.',
             a3, ['fire'], W(spell=2.8, hp=2.0, sustain=2.2), ['blood', 'sacrif', 'health'], 1.0),
            # Heilung laut Baum: Sacrificial Shrine (Aura heilt alle Verbündeten), Acolyte-Archetyp
            ('heiler', 'Blutheiler', 'golden_apple', 'Sicher',
             'Heilt die Gruppe mit Totem und Aura, bezahlt mit eigenem Leben.',
             a3, ['water'], W(weapon=2.0, spell=1.5, heal=3.0, hp=2.0, sustain=2.0, mana=1.5),
             ['heal', 'sacrificial', 'aura', 'allies', 'blood pool', 'totem'], 1.4),
        ],
    }
    return common + own[cls]


# Damit sich die Element-Builds je Archetyp auch in der Ausrüstung unterscheiden
ELEMENT_STYLE = {
    'boltslinger': {'main': 1.4, 'speed': 1.4, 'mana': 1.5}, 'sniper': {'weapon': 4.5, 'spell': 3.0, 'main': 0.2},
    'trapper': {'sustain': 1.6, 'hp': 1.4, 'poison': 1.0},
    'berserker': {'sustain': 2.0, 'spell': 3.0}, 'monk': {'mana': 2.4, 'cost': 2.2, 'speed': 1.0},
    'tank': {'hp': 2.2, 'def': 0.9, 'sustain': 1.4},
    'priest': {'heal': 2.5, 'hp': 1.4, 'mana': 2.0}, 'blitz': {'speed': 1.6, 'mana': 2.4, 'cost': 2.0},
    'arcane': {'weapon': 4.2, 'spell': 3.2},
    'shadestepper': {'weapon': 4.2, 'main': 2.2}, 'trickster': {'mana': 2.4, 'cost': 2.0, 'spell': 3.0},
    'acrobat': {'speed': 1.6, 'jump': 1.0, 'mana': 1.8},
    'summoner': {'hp': 1.6, 'sustain': 1.4}, 'ritualist': {'speed': 1.4, 'mana': 2.2, 'main': 1.4},
    'bloodmagik': {'hp': 2.4, 'sustain': 2.2},
}


def element_variants(cls):
    out = []
    noun = {'earth': 'Erdbeben', 'thunder': 'Blitz', 'water': 'Gezeiten', 'fire': 'Flammen', 'air': 'Orkan'}
    for arch in ARCH[cls]:
        for e in ELEMENTS:
            style = dict(ELEMENT_STYLE[arch])
            spell, main = style.pop('spell', 2.5), style.pop('main', 0.6)
            out.append((f'{arch}-{e}', f'{noun[e]}-{ARCH_DE[arch]}', ARCH_ICON[arch], 'Element',
                        f'{ARCH_DE[arch]} mit reinem {ELEMENT_DE[e]}schaden.', arch, [e],
                        W(spell=spell, main=main, **{'mana': 1.2, **style}), [e], 1.2))
    return out


def stat_priority(elements, spellish):
    prio = [0.6, 0.8, 0.5 + 0.8 * spellish, 0.4, 0.4]
    for i, e in enumerate(ELEMENTS):
        if e in elements:
            prio[i] += 3.0 / max(1, len(elements)) + 0.5
    return [round(p, 2) for p in prio]


_CTX = {}


def init_worker(data_dir, saves=None):
    _CTX['saves'] = saves
    items, set_bonus = load_items(data_dir)
    _CTX['items'] = items
    _CTX['sets'] = set_bonus
    _CTX['trees'] = {c: load_tree(data_dir, c) for c in ARCH}


def build_texts(cls, key, arch, elements):
    """Englischer Name und Kurztext plus die Spielstil-Erklärung in beiden Sprachen."""
    arch_en, arch_de = texts.ARCH_HOW[arch]
    if key == f'{arch}-{elements[0]}' if len(elements) == 1 else False:
        element, adjective, el_en, el_de = texts.ELEMENT_HOW[elements[0]]
        label = arch_en.split(':')[0]
        return (f'{adjective} {label}', f'{label} built on pure {element.lower()} damage.',
                f'{arch_en} {el_en}', f'{arch_de} {el_de}')
    spells = texts.SPELLS[cls]
    if f'{cls}-{key}' in texts.OWN:
        name, desc, how_en, how_de = texts.OWN[f'{cls}-{key}']
    else:
        name, desc, how_en, how_de = texts.COMMON[key]
        name = name.format(noun=texts.NOUN_EN[cls])
        how_en, how_de = how_en.format(**spells), how_de.format(**spells)
    return name, desc, f'{how_en} {arch_en}', f'{how_de} {arch_de}'


def saved_build(job):
    """make_build mit Zwischenstand: Nach einem Abbruch (z. B. Standby) geht es mit den fertigen Builds weiter. Der Ordner
    heißt nach dem Inhalt von Rechnung und Daten, ein alter Stand wird also nie mit neuen Regeln vermischt."""
    path = os.path.join(_CTX['saves'], f'{job[0]}-{job[1][0]}.json')
    if os.path.exists(path):
        with open(path, encoding='utf-8') as f:
            return json.load(f)
    build = json.loads(json.dumps(make_build(job)))
    with open(path + '.neu', 'w', encoding='utf-8') as f:
        json.dump(build, f)
    os.replace(path + '.neu', path)
    return build


def saves_dir(data_dir, out_dir):
    import hashlib
    h = hashlib.sha256()
    here = os.path.dirname(os.path.abspath(__file__))
    files = [os.path.join(here, n) for n in sorted(os.listdir(here)) if n.endswith('.py')]
    files += [os.path.join(data_dir, n) for n in sorted(os.listdir(data_dir))]
    for path in files:
        if os.path.isfile(path):
            with open(path, 'rb') as f:
                h.update(f.read())
    path = os.path.join(out_dir, 'zwischenstand-' + h.hexdigest()[:12])
    os.makedirs(path, exist_ok=True)
    return path


def make_build(job):
    cls, (key, name, icon, tag, desc, arch, elements, w, words, spellish) = job
    name_en, desc_en, how_en, how_de = build_texts(cls, key, arch, elements)
    items, set_bonus, tree = _CTX['items'], _CTX['sets'], _CTX['trees'][cls]
    els = elements if len(elements) < 5 else list(ELEMENTS)
    order = ability_order(tree, arch, els, words, spellish)
    check_order(tree, order)
    gear = []
    for low, high in BANDS:
        pair = []
        for luxury in (False, True):
            _, chosen, need = best_set(items, set_bonus, cls, w, els, low, high, luxury)
            assert min_assigned(chosen) is not None and sum(need) <= skill_budget(high)
            slots = [None] * 9
            for it in chosen:
                idx = next(i for i, s in enumerate(SLOTS)
                           if slots[i] is None and (it['slot'] == s or (s == 'weapon' and it['slot'] == WEAPON_OF[cls])))
                slots[idx] = it['name']
            pair.append(slots)
        gear.append(pair)
    cum, total = [], 0
    for n in order:
        total += tree['nodes'][n]['cost']
        cum.append(total)
    return {'id': f'{cls}-{key}', 'cls': cls, 'name': name_en, 'nameDe': name, 'icon': icon,
            'tag': texts.TAG_KEY[tag], 'desc': desc_en, 'descDe': desc, 'how': how_en, 'howDe': how_de,
            'arch': tree['arch_names'][arch], 'el': els, 'prio': stat_priority(els, spellish),
            'ab': [tree['nodes'][n]['name'] for n in order], 'abCost': cum, 'gear': gear,
            'w': {k: v for k, v in w.items() if isinstance(v, (int, float))}}


def own_build(builds, tree, known, plan):
    """Boltslinger mit festem Baum (Stand 18.12.2026) als auswählbarer Build.
    plan = {Stufen-Index: [Budget, Luxus]} aus tools/optimize.py (echte Judge-Formel, Morph nur wo vorne)."""
    base = next(b for b in builds if b['id'] == 'archer-boltslinger-thunder')
    wanted = ['Arrow Bomb', 'Bow Proficiency', 'Cheaper Arrow Bomb', 'Heart Shatter', 'Double Shots', 'Escape',
              'Cheaper Escape', 'Arrow Storm', 'Arrow Shield', 'Thunder Mastery', 'Air Mastery', 'Nimble String',
              'Triple Shots', 'Guardian Angels', 'Leap', 'Arsenal Synergy', 'Cheaper Arrow Storm', 'Fierce Stomp',
              'Windstorm', 'Divine Intervention', 'Cheaper Arrow Shield', 'Honed Shield', 'Recycling',
              "Courier's Edict", 'Parting Gift', 'Arrow Hurricane', 'Vigilant Sentinels', 'Cheaper Escape II']
    by_name = {v['name']: k for k, v in tree['nodes'].items()}
    ids = [by_name[n] for n in wanted if n in by_name]
    missing = [n for n in wanted if n not in by_name]
    # Immer den billigsten gültigen Weg zum nächsten genommenen Knoten (Zwischenknoten kommen mit)
    have, total, cum = [], 0, []
    while True:
        chosen = set(have)
        queue = [(0, [tree['root']])] if not have else \
            [(0, [m]) for h in have for m in tree['adj'][h] if m not in chosen]
        seen, found = set(), None
        while queue and not found:
            queue.sort(key=lambda p: p[0])
            cost, path = queue.pop(0)
            n = path[-1]
            before = chosen | set(path[:-1])
            node = tree['nodes'][n]
            if n in seen or any(r not in before for r in node['need']) or not arch_ok(tree, before, n) \
                    or any(l in before for l in node['locks']) or total + cost + node['cost'] > 50:
                continue
            seen.add(n)
            if n in ids:
                found = path
                break
            queue += [(cost + node['cost'], path + [m]) for m in tree['adj'][n] if m not in before]
        if not found:
            break
        for n in found:
            have.append(n)
            total += tree['nodes'][n]['cost']
            cum.append(total)
    planned = len(have)
    # Danach geht der Pfad weiter: erst wie beim Storm Boltslinger, dann alles, was noch in den Baum passt
    order = [by_name[n] for n in base['ab'] if n in by_name]
    order += [n for n in tree['nodes'] if n not in order]
    while True:
        chosen = set(have)
        for n in order:
            node = tree['nodes'][n]
            if n not in chosen and tree['adj'][n] & chosen and all(r in chosen for r in node['need']) \
                    and arch_ok(tree, chosen, n) and not any(l in chosen for l in node['locks']) \
                    and total + node['cost'] <= 50:
                have.append(n)
                total += node['cost']
                cum.append(total)
                break
        else:
            break
    extra = [tree['nodes'][n]['name'] for n in have[:planned] if n not in ids]
    print('Weiter nach deinen Fähigkeiten:', [tree['nodes'][n]['name'] for n in have[planned:]])
    print('Zwischenknoten', extra, 'nicht erreicht', [tree['nodes'][n]['name'] for n in ids if n not in have])
    check_order(tree, have)
    gear = json.loads(json.dumps(base['gear']))
    known_items = {n: {'name': n, 'slot': v[0]} for n, v in known.items()}
    for index, variants in sorted(plan.items()):
        gear[index] = [to_slots('archer', [known_items[n] for n in names]) if names else gear[index][i]
                       for i, names in enumerate(variants)]
    morph_until = max((BANDS[i][1] for i, v in plan.items() if v[0] and any(n.startswith('Morph-') for n in v[0])),
                      default=0)
    after = next((v[0][0] for i, v in sorted(plan.items()) if BANDS[i][0] > morph_until and v[0]), None)
    print('Eigener Build: Morph bis', morph_until, 'danach', after)
    print('Eigener Build: Fähigkeiten', len([n for n in have if n in ids]), 'von', len(wanted), 'AP', total, 'unbekannt', missing)
    plan_en = (f'Gear from level 61 is calculated for this tree (most damage, skill points and mana must work): '
               f'Morph up to level {morph_until}' + (f', then {after} with thunder gear.' if after else '.'))
    plan_de = (f'Ausrüstung ab Level 61 ist für diesen Baum gerechnet (meisten Schaden, Skillpunkte und Mana gehen auf): '
               f'Morph bis Level {morph_until}' + (f', danach {after} mit Donner-Teilen.' if after else '.'))
    return dict(base, id='archer-morph-boltslinger', name='Morph Boltslinger', nameDe='Morph-Boltslinger',
                tag='strong', el=['thunder', 'air'],
                desc='Thunder/Air set: Arrow Storm and Guardian Angels.',
                descDe='Donner/Luft-Set: Arrow Storm und Guardian Angels.',
                how='Keep Guardian Angels (Arrow Shield) active and spam Arrow Storm; reposition with Escape. '
                    + plan_en,
                howDe='Guardian Angels (Arrow Shield) aktiv halten und Arrow Storm spammen; mit Escape umstellen. '
                      + plan_de,
                ab=[tree['nodes'][n]['name'] for n in have], abCost=cum, gear=gear)


def to_slots(cls, chosen):
    slots = [None] * 9
    for it in chosen:
        idx = next(i for i, s in enumerate(SLOTS)
                   if slots[i] is None and (it['slot'] == s or (s == 'weapon' and it['slot'] == WEAPON_OF[cls])))
        slots[idx] = it['name']
    return slots


def morph_builds(builds, items, set_bonus):
    """Je Klasse ein Build um das volle Morph-Set: acht Teile füllen Rüstung und Schmuck, die Waffe bleibt frei."""
    pieces = sorted((i for i in items if i['name'].startswith('Morph-')), key=lambda i: i['level'])
    assert len(pieces) == 8, [i['name'] for i in pieces]
    out = []
    for cls in ARCH:
        mine = [b for b in builds if b['cls'] == cls]
        base = next((b for b in mine if b['id'] == f'{cls}-regen'), None) or next(b for b in mine if len(b['el']) == 5)
        gear = json.loads(json.dumps(base['gear']))
        for index, (low, high) in enumerate(BANDS):
            have = [p for p in pieces if p['level'] <= high]
            if not have:
                continue
            for luxury in (False, True):
                worn = list(have)
                while True:
                    _, chosen, need = best_set(items, set_bonus, cls, base['w'], list(ELEMENTS), low, high,
                                               luxury, tuple(worn))
                    names = {i['name'] for i in chosen}
                    if all(p['name'] in names for p in worn) or len(worn) == 1:
                        break
                    worn.pop()  # das höchste Teil passt noch nicht in die Skillpunkte
                gear[index][int(luxury)] = to_slots(cls, chosen)
        out.append(dict(base, id=f'{cls}-morph', name='Morph Set', nameDe='Morph-Set', tag='sets',
                        icon='nether_star', gear=gear, el=list(ELEMENTS),
                        desc='All eight Morph pieces: balanced, comfortable, very high skill points at full set.',
                        descDe='Alle acht Morph-Teile: ausgewogen, gemütlich, mit vollem Set sehr viele Skillpunkte.',
                        how='Collect the Morph pieces one by one; each comes at a higher level. With all eight the set '
                            'gives +21 to every skill, so almost any weapon becomes wearable. ' + base['how'],
                        howDe='Die Morph-Teile nacheinander sammeln, jedes gehört zu einem höheren Level. Mit allen acht '
                              'gibt das Set +21 auf jeden Skill, damit passt fast jede Waffe. ' + base['howDe']))
    return out


def skill_sets(data_dir):
    """Alle Sets: Teile, Skillpunkte (St, Ge, In, Ve, Ag) und übrige Werte je Anzahl getragener Teile."""
    with open(data_file(data_dir, 'sets.json', 'v3_item_sets.json'), encoding='utf-8') as f:
        raw = json.load(f)
    keys = ['rawStrength', 'rawDexterity', 'rawIntelligence', 'rawDefence', 'rawAgility']
    out = []
    for name, s in raw.items():
        bonuses = {n: b.get('minor') or {} for n, b in (s.get('bonuses') or {}).items()}
        sp = {n: [b.get(k, 0) for k in keys] for n, b in bonuses.items()}
        ids = {n: {k: v for k, v in b.items() if k not in keys and isinstance(v, int)} for n, b in bonuses.items()}
        if any(any(v) for v in sp.values()) or any(ids.values()):
            major = {n: [m.replace('_', ' ').title() for m in b['major']]
                     for n, b in (s.get('bonuses') or {}).items() if b.get('major')}
            out.append({'name': name[:1].upper() + name[1:], 'parts': s.get('parts') or [], 'sp': sp, 'ids': ids,
                        'major': major})
    return out


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    data_dir, out_dir = sys.argv[1], sys.argv[2]
    os.makedirs(out_dir, exist_ok=True)
    jobs = [(c, b) for c in ARCH for b in themed(c) + element_variants(c)]
    only = os.environ.get('ONLY')
    if only:
        jobs = [j for j in jobs if f'{j[0]}-{j[1][0]}' in only.split(',')]
    workers = int(os.environ.get('WORKERS') or max(1, (os.cpu_count() or 2) - 1))
    if os.name == 'nt':
        import ctypes
        kernel = ctypes.windll.kernel32
        kernel.GetCurrentProcess.restype = ctypes.c_void_p
        kernel.SetPriorityClass.argtypes = [ctypes.c_void_p, ctypes.c_uint32]
        kernel.SetPriorityClass(kernel.GetCurrentProcess(), 0x4000)  # unter normal, die Kinder erben das
    import optimize  # noqa: E402  (importiert gen_builds selbst, daher erst hier)
    with Pool(workers, initializer=init_worker, initargs=(data_dir, saves_dir(data_dir, out_dir))) as pool:
        builds = pool.map(saved_build, jobs, chunksize=1)
        own = optimize.own_plan(data_dir, pool=pool) if not only or 'archer-morph-boltslinger' in only else {}
    items, set_bonus = load_items(data_dir)
    trees = {c: load_tree(data_dir, c) for c in ARCH}
    table = {}
    for it in items:
        # 11: Zusatzwerte (mittlere Rolle, ohne Skillpunkte) für den Optimierer der Mod, 12: normal erhältlich
        table[it['name']] = [it['slot'], it['level'], it['tier'], it['req'], it['sp'], it['source'],
                             it['hp'], it['dps'], it['el'], it['powder'], it['majors'],
                             {k: v for k, v in it['ids'].items() if v and k not in RAW_SKILLS and isinstance(v, int)},
                             it['obtainable']]
    abilities, spells = {}, {}
    for cls, tree in trees.items():
        abilities[cls] = {n['name']: n['text'][:420] for n in tree['nodes'].values()}
        spells[cls] = [[n['combo'], n['name']] for n in sorted(tree['nodes'].values(), key=lambda n: n['pos'])
                       if n['combo']]
    extra = morph_builds(builds, items, set_bonus)
    if any(b['id'] == 'archer-boltslinger-thunder' for b in builds):
        builds.insert(0, own_build(builds, trees['archer'], table, own))
    builds += extra
    export = {}
    for cls, tree in trees.items():
        n = tree['nodes']
        export[cls] = {'root': n[tree['root']]['name'], 'nodes': {v['name']: {
            'cost': v['cost'], 'adj': sorted(n[a]['name'] for a in tree['adj'][i]),
            'need': [n[r]['name'] for r in v['need']], 'locks': [n[l]['name'] for l in v['locks']],
            'arch': v['arch'],
            'req': arch_key(tree, v['archreq']['name']) if v['archreq'] else None,
            'amount': v['archreq'].get('amount', 0) if v['archreq'] else 0,
        } for i, v in n.items()}}
    out = {'apLevels': AP_LEVELS, 'bands': BANDS, 'items': table, 'abilities': abilities,
           'spells': spells, 'builds': builds, 'sets': skill_sets(data_dir), 'trees': export,
           'mods': {cls: optimize.node_mods(tree, cls) for cls, tree in trees.items()}}
    with open(os.path.join(out_dir, 'builds.json'), 'w', encoding='utf-8') as f:
        json.dump(out, f, ensure_ascii=False, separators=(',', ':'))
    print('Builds', len(builds), 'Items', len(table),
          'Bytes', os.path.getsize(os.path.join(out_dir, 'builds.json')))


if __name__ == '__main__':
    main()
