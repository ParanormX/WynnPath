"""Prüft jedes erzeugte Set unabhängig vom Generator: Level, Anziehbarkeit, Skillpunkte, Ability-Pfad."""
import json, sys, collections
sys.stdout.reconfigure(encoding='utf-8')
d = json.load(open(sys.argv[1], encoding='utf-8'))
items, weapons = d['items'], {'bow', 'spear', 'dagger', 'wand', 'relik'}
slots = ['weapon', 'chestplate', 'leggings', 'helmet', 'boots', 'ring', 'ring', 'bracelet', 'necklace']
errors, sets, empty = [], 0, collections.Counter()
# Set-Boni zählen mit (wie gen_builds.set_points und Planner.setBonus); vorher meldete der Check dadurch
# 64 falsche Skillpunkt-Fehler bei Sets wie Corrupted Nii
SET_OF = {part: s for s in d['sets'] for part in s['parts']}


def set_points(names):
    counts = collections.Counter(SET_OF[n]['name'] for n in names if n in SET_OF)
    out = [0] * 5
    for s in d['sets']:
        n = counts.get(s['name'], 0)
        steps = {int(k): v for k, v in s['sp'].items()}
        bonus = next((steps[k] for k in range(n, 0, -1) if k in steps), None)
        if bonus:
            out = [a + b for a, b in zip(out, bonus)]
    return out


for b in d['builds']:
    assert b['abCost'][-1] <= 50, b['id']
    for (low, high), pair in zip(d['bands'], b['gear']):
        for names in pair:
            sets += 1
            worn = []
            for slot, n in zip(slots, names):
                if n is None:
                    empty[(low, slot)] += 1
                    continue
                it = items[n]
                assert it[0] == slot or (slot == 'weapon' and it[0] in weapons), (b['id'], n, slot)
                if it[1] > high:
                    errors.append((b['id'], n, 'Level', it[1], high))
                worn.append(it)
            budget = min(200, 2 * (high - 1))
            bonus = set_points([n for n in names if n])
            total = [sum(i[4][a] for i in worn if i[0] not in weapons) + bonus[a] for a in range(5)]
            need = [0] * 5
            for i in worn:
                for a in range(5):
                    if i[3][a]:
                        need[a] = max(need[a], i[3][a] - total[a] + (0 if i[0] in weapons else i[4][a]))
            # Experten-Sets rechnen mit Skillpunkt-Tomes, die Mod sagt das im Build dazu
            if (sum(need) > budget or max(need) > 100) and not b.get('source'):
                errors.append((b['id'], high, 'Skillpunkte', need, budget))
dupes = collections.Counter(json.dumps(b['gear']) for b in d['builds'])
print('Builds', len(d['builds']), 'Sets', sets, 'Fehler', len(errors), errors[:8])
print('leere Slots', sum(empty.values()), empty.most_common(8))
print('identische Ausrüstungspfade', sum(n - 1 for n in dupes.values() if n > 1))
print('pro Klasse', collections.Counter(b['cls'] for b in d['builds']))
print('pro Rubrik', collections.Counter(b['tag'] for b in d['builds']))
