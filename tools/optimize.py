"""Ausrüstung mit dem meisten Schaden je Level-Stufe, bewertet mit der Formel aus Judge.java.

Die Zielfunktion ist eine Python-Kopie von Judge.profile (Schaden und Mana), ergänzt um das, was der
Ability-Baum festlegt: Umwandlung des Hauptzaubers samt Verstärkungen (z. B. Windstorm, Nimble String)
und die Element-Masteries. Nebenbedingungen: Skillpunkte gehen auf (min_assigned, je Skill höchstens 100
von Hand), das Mana reicht (mindestens so gut wie das Bezugs-Set auf Level 80) und das Leben ist mindestens halb so
hoch wie dort (HEALTH_SHARE).

Aufruf (Vergleich je Level-Stufe): python -I tools/optimize.py data/api-2026-12-21
"""
import os
import re
import sys
from multiprocessing import Pool

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_builds as gb  # noqa: E402

MAIN_SPELL = {'archer': 'Arrow Storm', 'warrior': 'Bash', 'mage': 'Meteor', 'assassin': 'Spin Attack',
              'shaman': 'Totem'}
# Welcher Zauber (0 = erster) der Hauptzauber ist, wie in Judge.profile
MAIN_INDEX = {'mage': 2}
PART = re.compile(r'\(\W*(Damage|Earth|Thunder|Water|Fire|Air)(?: Damage)?:\s*([+-]?\d+)%\)')
MASTERY_FLAT = re.compile(r'(Earth|Thunder|Water|Fire|Air) Damage: \+(\d+)-(\d+)')
MASTERY_PCT = re.compile(r'(Earth|Thunder|Water|Fire|Air) Damage: \+(\d+)%')
COST = re.compile(r'Mana Cost: ([+-]?\d+)')
INDEX = {'Damage': 0, 'Earth': 1, 'Thunder': 2, 'Water': 3, 'Fire': 4, 'Air': 5}
RAW_SKILLS = set(gb.RAW_SKILLS)
WEAPONS = set(gb.WEAPON_OF.values())

# Fester Baum (Stand 18.12.2026, aus own_build) und sein Set auf Level 80 als Mana-Bezug
BASE_TREE = ['Arrow Bomb', 'Bow Proficiency', 'Cheaper Arrow Bomb', 'Heart Shatter', 'Double Shots', 'Escape',
               'Cheaper Escape', 'Arrow Storm', 'Arrow Shield', 'Thunder Mastery', 'Air Mastery', 'Nimble String',
               'Triple Shots', 'Guardian Angels', 'Leap', 'Arsenal Synergy', 'Cheaper Arrow Storm', 'Fierce Stomp',
               'Windstorm', 'Divine Intervention', 'Cheaper Arrow Shield', 'Honed Shield', 'Recycling',
               "Courier's Edict", 'Parting Gift', 'Arrow Hurricane', 'Vigilant Sentinels', 'Cheaper Escape II']
BASE_GEAR_80 = ['Maelstrom', 'Morph-Steel', 'Morph-Iron', 'Illuminite', 'Morph-Gold', 'Morph-Topaz',
                  'Morph-Emerald', 'Neon', 'Morph-Ruby']
BOWS = ['Maelstrom', 'Spiritshock', 'Sourscratch', 'Aersectra', 'Thunderlock', 'Thundering Wind', 'Cluster',
        'Divzer', 'Epoch']


# Anteil der Kurve als Element-%: Verteidigung/Feuer und Agilität/Luft sind schwächer (wie Judge.SKILL_FACTOR)
SKILL_FACTOR = (1, 1, 1, 0.867, 0.951)


def skill_percent(points):
    """Wie Judge.skillPercent: geometrische Kurve, ab 150 gedeckelt."""
    if points <= 0:
        return 0.0
    r = 0.9908
    return r / (1 - r) * (1 - r ** min(points, 150)) / 100


# ---------------------------------------------------------------- Build aus dem Baum

def node_mods(tree, cls):
    """Je Knoten, was er an der Ausrüstungs-Rechnung ändert: Umwandlung und Manakosten des Hauptzaubers
    (der Zauber selbst und Knoten mit "Required Ability: <Zauber>"), Element-Masteries flach und in %.
    Diese Tabelle geht auch an die Mod (builds.json "mods"), damit beide gleich rechnen."""
    spell = MAIN_SPELL[cls]
    out = {}
    for node in tree['nodes'].values():
        name, text = node['name'], node['text']
        conv, flat, pct, cost = [0.0] * 6, [0.0] * 6, [0.0] * 6, 0
        if name == spell:
            seen = set()
            for kind, value in PART.findall(text):
                if kind not in seen:  # wie Judge: je Element der erste Wert
                    conv[INDEX[kind]] = float(value)
                    seen.add(kind)
            m = COST.search(text)
            cost = int(m.group(1)) if m else 0
        elif f'Required Ability: {spell}' in text:
            part = text.split('Total Damage')[1] if 'Total Damage' in text else ''
            m = COST.search(text)
            cost = int(m.group(1)) if m else 0
            parts = PART.findall(part)
            # Verstärkungen nennen Änderungen mit Vorzeichen (Windstorm "-12%"). Werte ohne Vorzeichen sind ein
            # eigener Effekt (Bryophyte Roots, Barbed Barrage) oder, mit eigenen Manakosten, ein Ersatz des
            # Zaubers (Phantom Ray). "(of your DPS, for Guardian Angels, ...)" gilt einem anderen Zauber.
            signed = parts and all(v[:1] in '+-' for _, v in parts)
            if part and ' for ' not in part.split(')')[0]:
                if signed:
                    for kind, value in parts:
                        conv[INDEX[kind]] += float(value)
                elif parts and m:
                    replace = [0.0] * 6
                    for kind, value in parts:
                        replace[INDEX[kind]] = float(value)
                    out[name] = {'base': False, 'replace': replace, 'conv': conv, 'flat': flat, 'pct': pct,
                                 'cost': cost}
                    continue
        if name.endswith('Mastery'):
            for kind, lo, hi in MASTERY_FLAT.findall(text):
                flat[INDEX[kind]] += (int(lo) + int(hi)) / 2
            for kind, value in MASTERY_PCT.findall(text):
                pct[INDEX[kind]] += float(value)
        if any(conv) or any(flat) or any(pct) or cost:
            out[name] = {'base': name == spell, 'conv': conv, 'flat': flat, 'pct': pct, 'cost': cost}
    return out


def model_from(mods, cls, unlocked):
    """Das Zauber-Modell eines Baums: Summe der Knoten, die freigeschaltet sind (wie Judge.TreeModel)."""
    conv, flat, pct, cost, used = [0.0] * 6, [0.0] * 6, [0.0] * 6, 0, []
    has_spell = any(mods.get(n, {}).get('base') for n in unlocked)
    replaced = next((mods[n]['replace'] for n in unlocked if mods.get(n, {}).get('replace')), None)
    for name in unlocked:
        m = mods.get(name)
        if not m or (not has_spell and (m['base'] or m.get('replace') or any(m['conv']) or m['cost'])):
            continue
        # Ersetzt ein Knoten den Zauber (Phantom Ray), gilt dessen Umwandlung statt der des Zaubers
        conv = [a + b for a, b in zip(conv, m.get('replace') or (m['conv'] if not (m['base'] and replaced) else [0.0] * 6))]
        flat = [a + b for a, b in zip(flat, m['flat'])]
        pct = [a + b for a, b in zip(pct, m['pct'])]
        cost += m['cost']
        used.append(name)
    conv = [max(0.0, c) for c in conv]
    return {'cls': cls, 'conv': conv if sum(conv) > 0 else None, 'flat': flat, 'pct': pct,
            'cost': max(1, cost), 'nodes': used, 'main': MAIN_INDEX.get(cls, 0)}


def spell_model(tree, cls, unlocked):
    return model_from(node_mods(tree, cls), cls, unlocked)


def elements_of(model):
    """Elemente des Builds aus der Umwandlung und den Masteries (für die Vorauswahl)."""
    out = []
    for i, e in enumerate(gb.ELEMENTS):
        if (model['conv'] and model['conv'][i + 1] > 0) or model['pct'][i + 1] > 0:
            out.append(e)
    return out


# ---------------------------------------------------------------- Judge.profile in Python

def aggregate(gear, model, sets):
    """Alles, was nicht von den eigenen Skillpunkten abhängt (einmal je Set rechnen)."""
    sp = gb.set_points(gear)
    dps, weapon, plain = 0.0, None, 0.0
    pct, pct_all, raw = [0.0] * 6, 0.0, [0.0] * 7
    mana_in, cost, crit = 25.0, 0.0, 0.0
    counts = {}
    stats = []
    for it in gear:
        sp = [a + b for a, b in zip(sp, it['sp'])]
        if it['slot'] in WEAPONS:
            dps = it['dps']
            weapon = list(it['el'] or [0] * 6)
            plain = sum(weapon)
        if it['set']:
            counts[it['set']] = counts.get(it['set'], 0) + 1
        stats.append({k: v for k, v in it['ids'].items() if k not in RAW_SKILLS})
    for name, n in counts.items():
        bonus = gb.set_step(sets.get(name) or {}, n)
        if bonus:
            stats.append({k: v for k, v in bonus.items() if isinstance(v, int) and k not in RAW_SKILLS})
    for i in range(6):
        pct[i] += model['pct'][i]
    if weapon is not None and plain > 0 and any(model['flat']):
        # Masteries legen Grundschaden drauf: DPS wächst im selben Verhältnis
        weapon = [w + f for w, f in zip(weapon, model['flat'])]
        dps *= sum(weapon) / plain
    for st in stats:
        for key, v in st.items():
            if not v:
                continue
            low = key.lower()
            if 'spellcost' in low:
                spell = 0 if '1st' in low else 1 if '2nd' in low else 2 if '3rd' in low else 3
                weight = 0.7 if spell == model['main'] else 0.1
                cost += weight * (v / 35 if key.startswith('raw') else v / 100)
            elif 'damage' in low and key != 'criticalDamageBonus':
                if 'mainattack' in low:
                    continue
                element = next((i for i, e in enumerate(['neutral'] + gb.ELEMENTS) if e in low), -1)
                if key.startswith('raw'):
                    raw[6 if element < 0 else element] += v
                elif element >= 0:
                    pct[element] += v
                elif 'elemental' in low:
                    for i in range(1, 6):
                        pct[i] += v
                else:
                    pct_all += v
            elif key == 'criticalDamageBonus':
                crit += v / 100
            elif key == 'manaRegen':
                mana_in += v
            elif key == 'manaSteal':
                mana_in += 0.8 * v
    share = [0.0] * 6
    total = sum(weapon) if weapon else 0
    if total > 0:
        share = [w / total for w in weapon]
    else:
        share[0] = 1.0
    if model['conv']:
        conv = model['conv']
        t = sum(conv)
        share = [(conv[0] * share[i] + (conv[i] if i else 0)) / t for i in range(6)]
    flat = raw[6] + sum(raw[i] for i in range(6) if share[i] > 0)
    return {'sp': sp, 'dps': dps, 'share': share, 'pct': pct, 'pct_all': pct_all, 'flat': flat, 'crit': crit,
            'mana_in': mana_in, 'cost': cost}


def damage(agg, assigned):
    sp = [a + b for a, b in zip(assigned, agg['sp'])]
    mix = 0.0
    for i in range(6):
        skill = skill_percent(sp[i - 1]) * SKILL_FACTOR[i - 1] if i else 0.0
        mix += agg['share'][i] * max(0.0, 1 + (agg['pct_all'] + agg['pct'][i]) / 100 + skill)
    return (max(agg['dps'], 1) * max(0.2, mix) + max(0.0, agg['flat'])) \
        * (1 + skill_percent(sp[0]) + skill_percent(sp[1]) * (1 + agg['crit']))


def health(gear, sets, level):
    """Leben wie in Judge.profile (ohne den Faktor aus Verteidigung/Agilität)."""
    hp = 5 * level + 5
    counts = {}
    for it in gear:
        hp += (it['hp'] or 0) + (it['ids'].get('rawHealth') or 0)
        if it['set']:
            counts[it['set']] = counts.get(it['set'], 0) + 1
    for name, n in counts.items():
        bonus = gb.set_step(sets.get(name) or {}, n)
        if bonus:
            hp += bonus.get('rawHealth', 0)
    return hp


def mana(agg, assigned):
    sp_int = assigned[2] + agg['sp'][2]
    return max(1.0, agg['mana_in']) * (1 + 0.5 * skill_percent(sp_int)) / max(0.5, 1 + agg['cost'])


def allocate(agg, need, budget, mana_min=0.0, step=5):
    """Freie Skillpunkte verteilen: erst Intelligenz, bis das Mana reicht, dann nach dem größten
    Schadensgewinn. Höchstens 100 je Skill von Hand. None, wenn das Mana nicht erreichbar ist."""
    pts = list(need)
    rest = budget - sum(pts)
    while mana(agg, pts) < mana_min:
        if rest <= 0 or pts[2] >= 100:
            return None
        add = min(step, rest, 100 - pts[2])
        pts[2] += add
        rest -= add
    while rest > 0:
        best, gain = None, 0.0
        now = damage(agg, pts)
        for a in (0, 1, 3, 4):
            if pts[a] >= 100:
                continue
            trial = pts[:]
            trial[a] += min(step, rest, 100 - pts[a])
            g = damage(agg, trial) - now
            if g > gain:
                best, gain = a, g
        if best is None:
            break
        add = min(step, rest, 100 - pts[best])
        pts[best] += add
        rest -= add
    return pts


# ---------------------------------------------------------------- Suche

_NEED = {}


def need_of(gear):
    key = tuple(sorted(it['name'] for it in gear))
    if key not in _NEED:
        _NEED[key] = gb.min_assigned(gear)
    return _NEED[key]


def evaluate(gear, model, sets, budget, mana_min):
    need = need_of(gear)
    if need is None or sum(need) > budget:
        return None
    agg = aggregate(gear, model, sets)
    pts = allocate(agg, need, budget, mana_min)
    if pts is None:
        return None
    return damage(agg, pts), mana(agg, pts), pts, need


def candidates(items, cls, model, sets, low, high, luxury, exclude=(), per_slot=28):
    """Vorauswahl je Slot: Schaden mit einer Bezugswaffe, Mana-Werte und der alte Gewichts-Score."""
    els = elements_of(model)
    w = gb.W(spell=2.5, main=0.6, mana=1.5, cost=1.5, speed=0.6)
    ref_weapon = max((it for it in items if it['slot'] == gb.WEAPON_OF[cls] and it['level'] <= high
                      and it['obtainable'] and it['tier'] not in ('fabled', 'mythic')),
                     key=lambda it: it['dps'])
    base_agg = aggregate([ref_weapon], model, sets)
    base_dmg = damage(base_agg, [0] * 5)
    pools = {}
    for it in items:
        if not it['obtainable'] or it['level'] > high or it['level'] < low - 30 or it['name'] in exclude \
                or gb.drains(it, high):
            continue
        if not luxury and it['tier'] in ('fabled', 'mythic'):
            continue
        slot = it['slot']
        if slot in WEAPONS:
            if slot != gb.WEAPON_OF[cls]:
                continue
            slot = 'weapon'
        pools.setdefault(slot, []).append(it)
    out = {}
    for slot, pool in pools.items():
        if slot == 'weapon':
            pool.sort(key=lambda it: -damage(aggregate([it], model, sets), [0] * 5))
            out[slot] = pool[:per_slot]
            continue
        dmg = sorted(pool, key=lambda it: -(damage(aggregate([ref_weapon, it], model, sets), [0] * 5) - base_dmg))
        mn = sorted(pool, key=lambda it: -(mana(aggregate([it], model, sets), [0] * 5)))
        old = sorted(pool, key=lambda it: -gb.item_score(it, w, els, high))
        pick = {}
        safe = [it for it in dmg[per_slot:] if gb.harmless(it)]
        for lst, n in ((dmg, per_slot), (mn, 8), (old, 8), (safe, 8)):
            for it in lst[:n]:
                pick.setdefault(it['name'], it)
        for it in pool:
            if it['name'].startswith('Morph-'):
                pick.setdefault(it['name'], it)
        out[slot] = list(pick.values())
    return out


HP_SHARE_TYPICAL = 0.5  # [Vermutung] und mindestens die Hälfte des üblichen Lebens der Stufe (gb.typical_health)
HEALTH_SHARE = 0.5  # [Vermutung] Mindestleben: die Hälfte des Bezugs-Sets, sonst gewinnen Glaskanonen
HP_MIN = {'value': 0.0}  # wird von reference() gesetzt (wie Optimizer.hpMin in der Mod)


def bearable(items, gear, sets, high):
    """Mindestleben und keine Dauer-Nachteile (Lebensabzug, Mana-Minus, stark gebremst), siehe gen_builds.burden."""
    return health(gear, sets, high) >= HP_MIN['value'] \
        and gb.burden(gear, sets, gb.limits(items, high, HP_SHARE_TYPICAL)) <= 1e-9


def search(items, cls, model, sets, low, high, mana_min, luxury=False, forced=(), exclude=(), width=40):
    """Beam-Suche über die Slots, bewertet mit der Judge-Formel. forced = Teile, die drin sein müssen."""
    budget = gb.skill_budget(high)
    cands = candidates(items, cls, model, sets, low, high, luxury, exclude)
    forced = list(forced)
    states = [((), 0.0)]
    lim = gb.limits(items, high, HP_SHARE_TYPICAL)
    for slot in gb.SLOTS:
        pool = cands.get(slot, [])
        take = next((f for f in forced if (f['slot'] == slot or (slot == 'weapon' and f['slot'] in WEAPONS))), None)
        if take:
            forced.remove(take)
            pool = [take]
        nxt = {}
        for gear, _ in states:
            for it in pool:
                if it['set'] and any(g['name'] == it['name'] for g in gear):
                    continue  # ein Set-Teil zählt nur einmal
                g = gear + (it,)
                key = tuple(sorted(x['name'] for x in g))
                if key in nxt:
                    continue
                # Mana erst am Ende hart prüfen, unterwegs zählt nur der Schaden
                res = evaluate(g, model, sets, budget, 0.0)
                if res:
                    nxt[key] = (g, res[0])
        if not nxt and take:
            return None  # ein Pflichtteil passt nicht in die Skillpunkte
        if nxt:
            # Gleichstände nach Namen brechen, damit jeder Lauf dasselbe liefert
            states = sorted(nxt.values(), key=lambda s: (-round(s[1], 6), sorted(x['name'] for x in s[0])))[:width * 3]
            # Mana-Kandidaten nicht verlieren: die besten nach Mana bleiben zusätzlich
            states = states[:width] + sorted(states[width:], key=lambda s: (-round(mana(
                aggregate(s[0], model, sets), need_of(s[0]) or [0] * 5), 6), sorted(x['name'] for x in s[0])))[:width // 2]
            # Ebenso die mit den wenigsten Nachteilen (Lebensabzug, wenig Leben, langsam)
            keep = {id(s[0]) for s in states}
            states += sorted((s for s in nxt.values() if id(s[0]) not in keep), key=lambda s: (
                round(gb.burden(s[0], sets, lim, False), 6), -round(s[1], 6), sorted(x['name'] for x in s[0])))[:width // 2]
    best = None
    for gear, _ in states:
        res = evaluate(gear, model, sets, budget, mana_min)
        if res and bearable(items, gear, sets, high) and (best is None or res[0] > best[1][0]):
            best = (gear, res)
    return best


# ---------------------------------------------------------------- Plan je Level-Stufe

def morph_pieces(items, high):
    return [it for it in items if it['name'].startswith('Morph-') and it['level'] <= high]


def best_for_band(items, sets, cls, model, low, high, mana_min, luxury, sets_first=('Morph',)):
    """Bestes Set einer Stufe: frei gesucht, mit vollem Set und mit je einem Set-Teil weniger.
    So bleibt ein Set nur, wo es rechnerisch vorne liegt. Rückgabe {'free', 'set', 'noset'}."""
    out = {}
    for prefix in sets_first:
        pieces = [it for it in items if it['set'] and it['set'].lower() == prefix.lower() and it['level'] <= high]
        full = search(items, cls, model, sets, low, high, mana_min, luxury, forced=pieces) if pieces else None
        best = full
        for drop in pieces:
            res = search(items, cls, model, sets, low, high, mana_min, luxury,
                         forced=[p for p in pieces if p is not drop])
            if res and (best is None or res[1][0] > best[1][0]):
                best = res
        out['set'] = full
        out['partial'] = best
        out['noset'] = search(items, cls, model, sets, low, high, mana_min, luxury,
                              exclude={it['name'] for it in pieces})
    free = search(items, cls, model, sets, low, high, mana_min, luxury)
    out['free'] = max((r for r in (free, out.get('partial'), out.get('noset')) if r),
                      key=lambda r: r[1][0], default=None)
    return out


def carry_forward(results, items_by_name, sets, model, mana_min, key='free'):
    """Ein Set einer niedrigeren Stufe ist auch eine Lösung für die höhere (Beam-Suche ist nicht perfekt)."""
    for i, r in enumerate(results):
        lo, hi = r['band']
        for prev in results[:i]:
            if not prev.get(key):
                continue
            gear = tuple(items_by_name[it['name']] for it in prev[key][0])
            res = evaluate(gear, model, sets, gb.skill_budget(hi), mana_min)
            if res and bearable(list(items_by_name.values()), gear, sets, hi) and (not r.get(key) or res[0] > r[key][1][0]):
                r[key] = (gear, res)
    return results


# ---------------------------------------------------------------- Für gen_builds: der feste Boltslinger

def own_band(job):
    """Eine Stufe für "Mein Morph-Boltslinger": beste Lösung (Morph nur, wo es vorne liegt)."""
    data_dir, index, luxury, mana_min = job
    reference(data_dir)  # setzt das Mindestleben auch in diesem Prozess
    low, high = gb.BANDS[index]
    items, sets = gb.load_items(data_dir)
    model = spell_model(gb.load_tree(data_dir, 'archer'), 'archer', BASE_TREE)
    best = best_for_band(items, sets, 'archer', model, low, high, mana_min, luxury)['free']
    return index, luxury, [it['name'] for it in best[0]] if best else None


def own_plan(data_dir, jobs_from=61, pool=None):
    """{Stufen-Index: [Budget-Namen, Luxus-Namen]} ab Level jobs_from, mit Übernahme aus tieferen Stufen."""
    _, ref = reference(data_dir)
    mana_min = ref[1]
    jobs = [(data_dir, i, lux, mana_min) for i, (lo, _) in enumerate(gb.BANDS) if lo >= jobs_from
            for lux in (False, True)]
    done = pool.map(own_band, jobs, chunksize=1) if pool else [own_band(j) for j in jobs]
    items, sets = gb.load_items(data_dir)
    by_name = {it['name']: it for it in items}
    model = spell_model(gb.load_tree(data_dir, 'archer'), 'archer', BASE_TREE)
    plan = {}
    for lux in (False, True):
        results = []
        for index, luxury, names in sorted(done):
            if luxury != lux:
                continue
            lo, hi = gb.BANDS[index]
            gear = tuple(by_name[n] for n in names) if names else None
            res = evaluate(gear, model, sets, gb.skill_budget(hi), mana_min) if gear else None
            results.append({'band': (lo, hi), 'index': index, 'free': (gear, res) if res else None})
        carry_forward(results, by_name, sets, model, mana_min)
        for r in results:
            if r['free']:
                plan.setdefault(r['index'], [None, None])[int(lux)] = [it['name'] for it in r['free'][0]]
    return plan


# ---------------------------------------------------------------- Vergleich Morph gegen Rest

def run_band(job):
    data_dir, low, high, mana_min, luxury = job
    reference(data_dir)
    items, sets = gb.load_items(data_dir)
    tree = gb.load_tree(data_dir, 'archer')
    model = spell_model(tree, 'archer', BASE_TREE)
    out = best_for_band(items, sets, 'archer', model, low, high, mana_min, luxury)
    out['band'] = (low, high)
    return out


def run_bow(job):
    data_dir, low, high, mana_min, bow, morph_on = job
    reference(data_dir)
    items, sets = gb.load_items(data_dir)
    tree = gb.load_tree(data_dir, 'archer')
    model = spell_model(tree, 'archer', BASE_TREE)
    weapon = next((it for it in items if it['name'] == bow), None)
    if weapon is None or weapon['level'] > high:
        return (low, high, bow, morph_on, None)
    forced = [weapon] + (morph_pieces(items, high) if morph_on else [])
    exclude = set() if morph_on else {it['name'] for it in items if it['name'].startswith('Morph-')}
    res = search(items, 'archer', model, sets, low, high, mana_min, True, forced=forced, exclude=exclude)
    return (low, high, bow, morph_on, res)


def reference(data_dir):
    """das Bezugs-Set auf Level 80: Schaden und Mana als Maßstab."""
    items, sets = gb.load_items(data_dir)
    tree = gb.load_tree(data_dir, 'archer')
    model = spell_model(tree, 'archer', BASE_TREE)
    known = {it['name']: it for it in items}
    gear = tuple(known[n] for n in BASE_GEAR_80)
    res = evaluate(gear, model, sets, gb.skill_budget(80), 0.0)
    HP_MIN['value'] = HEALTH_SHARE * health(gear, sets, 80)
    return model, res


def names(gear):
    order = {s: i for i, s in enumerate(['bow', 'helmet', 'chestplate', 'leggings', 'boots', 'ring', 'bracelet',
                                          'necklace'])}
    return ', '.join(it['name'] for it in sorted(gear, key=lambda it: order.get(it['slot'], 9)))


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    data_dir = sys.argv[1]
    model, ref = reference(data_dir)
    print('Zauber-Modell:', model)
    print('Bezug Lv80:', 'Schaden %.0f Mana %.1f SP %s' % (ref[0], ref[1], ref[2]))
    share = float(os.environ.get('MANA_SHARE', '1.0'))
    mana_min = ref[1] * share
    bands = [b for b in gb.BANDS if b[0] >= 61]
    workers = int(os.environ.get('WORKERS') or max(1, (os.cpu_count() or 2) - 1))
    jobs = [(data_dir, lo, hi, mana_min, False) for lo, hi in bands]
    bow_jobs = [(data_dir, lo, hi, mana_min, bow, m) for lo, hi in bands if lo >= 71 for bow in BOWS
                for m in (True, False)]
    with Pool(workers) as pool:
        results = pool.map(run_band, jobs, chunksize=1)
        bows = pool.map(run_bow, bow_jobs, chunksize=1)
    items, sets = gb.load_items(data_dir)
    by_name = {it['name']: it for it in items}
    for key in ('free', 'noset'):
        carry_forward(results, by_name, sets, model, mana_min, key)
    print('\n## Je Level-Stufe (ohne Fabled/Mythic), Mana mindestens %.0f %% von Lv80-Set' % (100 * share))
    for r in results:
        lo, hi = r['band']
        print(f'\n### {lo}-{hi}')
        base = r['set'][1][0] if r['set'] else None
        for key, label in (('set', 'Voll-Morph'), ('partial', 'Morph -1 Teil'), ('free', 'Beste'),
                           ('noset', 'Ohne Morph')):
            res = r[key]
            if not res:
                print(f'{label}: keine machbare Lösung')
                continue
            gear, (dmg, mn, pts, need) = res
            rel = f'{100 * (dmg / base - 1):+.1f} %' if base else ''
            morphs = sum(1 for it in gear if it['name'].startswith('Morph-'))
            hp = health(gear, sets, hi)
            print(f'{label}: Schaden {dmg:.0f} {rel} | Mana {mn:.1f} | Leben {hp} | Morph {morphs} | SP {pts} (Pflicht {need})')
            print('   ', names(gear))
    print('\n## Bögen (Fabled/Mythic erlaubt)')
    for lo, hi, bow, m, res in bows:
        if res is None:
            print(f'{lo}-{hi} {bow} {"Morph" if m else "ohne"}: -')
            continue
        gear, (dmg, mn, pts, need) = res
        print(f'{lo}-{hi} {bow} {"Morph" if m else "ohne"}: Schaden {dmg:.0f} Mana {mn:.1f} SP {pts} | {names(gear)}')


if __name__ == '__main__':
    main()
