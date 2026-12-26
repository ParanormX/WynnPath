"""Daten für Reittier-Planer und Zeitrennen: assets/wynnpath/mounts.json.

Aufruf: python -X utf8 -I tools/gen_mounts.py <Ordner>
Der Ordner enthält den Wikitext der Seiten „Mounts“ (w_Mounts.txt) und „Time Trials“ (w_Time_Trials.txt) sowie
trials.json (Seitenname → Wikitext jedes Zeitrennens). Quelle und Stand: wissen/reittier-futter.md.
Reihenfolge der acht Werte: Speed, Acceleration, Jump Height/Altitude, Energy, Handling, Toughness, Boost, Training.
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'wynnpath', 'mounts.json')
STATS = ['Speed', 'Acceleration', 'Altitude', 'Energy', 'Handling', 'Toughness', 'Boost', 'Training']

# Wiki-Seiten Hearty Kibble, Sugarcrunch Kibble, Nosweat Nuggets, Golden Blend (Stand 13.12.2026)
KIBBLE = [
    {'name': 'Hearty Kibble', 'minutes': 480, 'limit': 2, 'energy': 80},
    {'name': 'Hearty Kibble II', 'level': 50, 'minutes': 480, 'limit': 4, 'energy': 80},
    {'name': 'Hearty Kibble III', 'level': 100, 'minutes': 480, 'limit': 6, 'energy': 80},
    {'name': 'Nosweat Nuggets', 'level': 10, 'minutes': 360, 'levels': 3},
    {'name': 'Sugarcrunch Kibble', 'minutes': 3, 'energy': 40},
    {'name': 'Sugarcrunch Kibble II', 'level': 100, 'minutes': 3, 'energy': 100},
    {'name': 'Golden Blend', 'level': 100, 'minutes': 1440, 'max': 1},
]


def plain(text):
    text = re.sub(r'<!--.*?-->|<ref.*?/>|<ref.*?</ref>', '', text, flags=re.S)
    text = re.sub(r'\{\{[^{}]*\}\}', '', text)
    text = re.sub(r'\[\[(?:[^\]|]*\|)?([^\]]*)\]\]', r'\1', text)
    return text


def materials(wiki):
    out = []
    table = wiki[wiki.index('Table of Materials'):]
    for level, part in re.findall(r'(?:\|-\|)?Level (\d+)=\n(.*?)(?=\|-\|Level|</tabber>)', table, re.S):
        for row in part.split('|-')[1:]:
            m = re.search(r'\[https\S+ ([^\]]+)\]\s*(.*)', row, re.S)
            if not m:
                continue
            cells = [int(re.sub(r'\D', '', c) or 0) for c in m.group(2).split('||')[1:]]
            out.append({'name': m.group(1), 'level': int(level), 'add': (cells + [0] * 8)[:8]})
    return out


def seconds(text):
    m, s = text.split(':')
    return int(int(m) * 60 + float(s))


def trials(wiki, pages):
    out = []
    table = wiki[wiki.index('! Daily Bonus'):wiki.index('=== Daily Bonuses')]
    for row in table.split('\n|-\n')[1:]:
        cells = [c.strip() for c in re.split(r'\n\| ', '\n' + row.strip())[1:]]
        name = plain(cells[0]).strip()
        need = plain(cells[2])
        page = pages.get(name, '')
        pos = [re.search(axis + r'coordinate\s*=\s*(-?\d+)', page) for axis in 'xyz']
        bonus = [0] * 8
        for amount, stat in re.findall(r'\+(\d+) ([A-Za-z ]+?) Limit', cells[8]):
            bonus[STATS.index('Altitude' if stat == 'Jump Height' else stat)] = int(amount)
        rewards = []
        for part in re.split(r'<hr>', cells[7]):
            items = [re.sub(r'\s+', ' ', plain(p)).strip() for p in re.split(r'<br\s*/?>', part)]
            rewards.append([p for p in items if p])
        entry = {'name': name, 'level': int(cells[1]), 'mount': need.split(',')[0].strip(),
                 'place': plain(cells[3]).strip(), 'length': re.sub(r'.*\((.*)\).*', r'\1', plain(re.sub(r'\{\{c\|[^|]*\|([^}]*)\}\}', r'\1', cells[4])), flags=re.S),
                 'difficulty': re.sub(r'\{\{c\|.*\|([^}|]*)\}\}', r'\1', cells[5]).strip(),
                 'ranks': [seconds(t) for t in re.findall(r'(\d+:\d+\.\d+)', cells[6])], 'rewards': rewards, 'bonus': bonus}
        quest = [q.strip() for q in need.replace('\n', ' ').replace('<br>', '').split(',')[1:] if q.strip()]
        if quest:
            entry['quest'] = ', '.join(quest)
        if all(pos):
            entry['pos'] = [int(p.group(1)) for p in pos]
        out.append(entry)
    return out


def main():
    folder = sys.argv[1]
    read = lambda n: open(os.path.join(folder, n), encoding='utf8').read()
    data = {'materials': materials(read('w_Mounts.txt')), 'kibble': KIBBLE,
            'trials': trials(read('w_Time_Trials.txt'), json.loads(read('trials.json')))}
    with open(OUT, 'w', encoding='utf8', newline='\n') as f:
        json.dump(data, f, ensure_ascii=False, separators=(',', ':'))
    print(len(data['materials']), 'Materialien,', len(data['trials']), 'Zeitrennen')


main()
