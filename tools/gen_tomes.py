"""Tomes aus der Item-Datenbank: python -I -X utf8 tools/gen_tomes.py ../data src/main/resources/assets/wynnpath"""
import json, os, re, sys

# Neuer Abzug (data/api-JJJJ-MM-TT/items_full.json) oder die alte Datei in data/
path = next(p for p in (os.path.join(sys.argv[1], n) for n in ('items_full.json', 'items.json')) if os.path.exists(p))
data = json.load(open(path, encoding='utf-8'))
entries = data if isinstance(data, list) else list(data.values())
out = {}


def label(key):
    raw = key.startswith('raw')
    words = re.sub(r'(?<!^)(?=[A-Z]|1st|2nd|3rd|4th)', ' ', key[3:] if raw else key).title()
    return words.replace('Raw', '').strip(), raw


for item in entries:
    if item.get('type') != 'tome':
        continue
    stats = []
    for key, value in (item.get('identifications') or {}).items():
        name, raw = label(key)
        unit = '' if raw or key in ('manaRegen', 'manaSteal', 'lifeSteal', 'poison') else '%'
        if isinstance(value, dict):
            text = f"{value.get('min')} - {value.get('max')}{unit}"
        else:
            text = f'{value}{unit}'
        stats.append([name, text])
    drop = item.get('dropMeta') or {}
    out[item.get('displayName') or item['internalName']] = {
        'sub': item.get('subType') or 'tome', 'level': (item.get('requirements') or {}).get('level', 0),
        'untradable': item.get('restriction') in ('untradable', 'soulbound', 'quest_item'),
        'stats': stats, 'from': drop.get('name', '') if isinstance(drop, dict) else ''}
with open(os.path.join(sys.argv[2], 'tomes.json'), 'w', encoding='utf-8') as f:
    json.dump(out, f, ensure_ascii=False, separators=(',', ':'))
print('Tomes', len(out), 'mit Werten', sum(1 for t in out.values() if t['stats']),
      'mit Herkunft', sum(1 for t in out.values() if t['from']))
