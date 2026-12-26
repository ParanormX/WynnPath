"""Quests, die auf der offiziellen Karte keinen Startpunkt haben, aus dem Wiki-Abzug (data/quests.csv).

Weggelassen: Seiten aus der Wiki-Kategorie „Removed Content“ und Event-Quests. Herkunft: wissen/datenquellen.md.

  python -X utf8 -I tools/gen_quests.py data src/main/resources/assets/wynnpath
"""
import csv
import json
import os
import sys

data, out = sys.argv[1:3]
on_map = {m['n'] for m in json.load(open(os.path.join(out, 'map.json'), encoding='utf8'))['markers'] if m.get('k') == 'quest'}
legacy = json.load(open(os.path.join(data, 'wiki_legacy.json'), encoding='utf8'))
gone = set(legacy['removed']) | set(legacy['discontinued'])
found = {}
for row in csv.DictReader(open(os.path.join(data, 'quests.csv'), encoding='utf8')):
    name = row['title'].replace(' (Quest)', '')
    if name in on_map or row['title'] in gone or name in gone or row['type'] == 'Event':
        continue
    found[name] = int(row['level']) if row['level'].isdigit() else 0
with open(os.path.join(out, 'quests.json'), 'w', encoding='utf8', newline='\n') as f:
    json.dump({'source': 'wynncraft.wiki.gg, Kategorie Quests', 'quests': found}, f, ensure_ascii=False, separators=(',', ':'))
print(len(found), 'Quests ohne Kartenpunkt')
