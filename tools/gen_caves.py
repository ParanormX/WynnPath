"""Holt Namen, Level, Länge und Schwierigkeit der Höhlen aus dem Wynncraft-Wiki nach data/wiki_caves.json.

Aufruf: python -X utf8 -I tools/gen_caves.py data
Die offizielle API nennt jede Höhle nur „Cave“. Übernommen werden nur Fakten (Name, Ort, Level), keine Texte.
Manche Koordinaten der Liste sind vertippt; dann zählt die Einzelseite der Höhle. gen_map.py ordnet die Namen zu.
Copyright (c) 2026 WynnPath.
"""
import json
import os
import re
import sys
import time
import urllib.parse
import urllib.request

API = 'https://wynncraft.wiki.gg/api.php'


def pages(titles):
    """Titel -> (Wikitext, Stand); folgt Weiterleitungen."""
    out = {}
    for i in range(0, len(titles), 50):
        query = {'action': 'query', 'prop': 'revisions', 'rvprop': 'content|timestamp', 'rvslots': 'main', 'redirects': 1,
                 'titles': '|'.join(titles[i:i + 50]), 'format': 'json'}
        request = urllib.request.Request(API, urllib.parse.urlencode(query).encode(), {'User-Agent': 'WynnPath-data/1.0'})
        with urllib.request.urlopen(request, timeout=30) as r:
            data = json.load(r)['query']
        back = {}
        for step in data.get('normalized', []) + data.get('redirects', []):
            back[step['to']] = back.get(step['from'], step['from'])
        for p in data['pages'].values():
            if 'revisions' in p:
                rev = p['revisions'][0]
                out[back.get(p['title'], p['title'])] = (rev['slots']['main']['*'], rev['timestamp'])
        time.sleep(0.5)
    return out


def clean(s):
    s = re.sub(r'\{\{c\|[^|{}]*\|([^{}]*)\}\}', r'\1', s)
    s = re.sub(r'\[\[(?:[^\]|]*\|)?([^\]]*)\]\]', r'\1', s)
    return re.sub(r"\s+", ' ', re.sub(r"<[^>]*>|'''|''", ' ', s).replace('&nbsp;', ' ')).strip()


def place(cell):
    m = re.search(r'x=\s*(-?\d+)\s*\|\s*y=\s*(-?\d+)\s*\|\s*z=\s*(-?\d+)', cell) or re.search(r'(-?\d+),\s*(-?\d+),\s*(-?\d+)', cell)
    return [int(v) for v in m.groups()] if m else None


def main(data):
    text, stand = pages(['Caves'])['Caves']
    rows, links = [], {}
    for block in re.split(r'\n\|-[^\n]*', text):
        cells = re.split(r'\n\| ?', block)[1:]
        if len(cells) < 5:
            continue
        name = clean(cells[0])
        link = re.search(r'\[\[([^\]|#]+)', cells[0])
        at = next((p for p in map(place, cells[1:4]) if p), None)
        grind = 'XP Grind' in cells[1]
        row = {'name': name, 'at': at, 'grind': grind}
        if not grind and len(cells) > 6:
            level = re.search(r'\d+', clean(cells[4]))
            length, hard = clean(cells[5]).split(' ')[0].lower(), clean(cells[6]).split(' ')[0].lower()
            row.update(level=int(level.group()) if level else 0, length=length if length in ('short', 'medium', 'long') else '',
                       difficulty=hard if hard in ('easy', 'medium', 'hard') else '')
        rows.append(row)
        if link:
            links[name] = link.group(1).strip()
    single = pages(sorted(set(links.values())))
    changed = []
    for row in rows:
        body = single.get(links.get(row['name']), ('',))[0]
        got = [re.search(r'\|\s*%scoordinate\s*=\s*(-?\d+)' % a, body) for a in 'xyz']
        if row['grind'] or not all(got):
            continue
        at = [int(m.group(1)) for m in got]
        if not row['at'] or max(abs(at[0] - row['at'][0]), abs(at[1] - row['at'][1]), abs(at[2] - row['at'][2])) > 30:
            changed.append((row['name'], row['at'], at))
            row['more'] = at
    rows = [r for r in rows if r['at']]
    # Ort nur auf der eigenen Seite, nicht in der Liste
    for title, (body, _) in pages(['Natural Sanctuary', 'Tributary Waterfall']).items():
        got = [int(re.search(r'\|\s*%scoordinate\s*=\s*(-?\d+)' % a, body).group(1)) for a in 'xyz']
        if title not in {r['name'] for r in rows}:
            rows.append({'name': title, 'at': got, 'grind': False, 'level': 0})
    json.dump({'source': 'https://wynncraft.wiki.gg/wiki/Caves und Einzelseiten (Stand ' + stand[:10] + ')', 'rows': rows},
              open(os.path.join(data, 'wiki_caves.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    print(len(rows), 'Höhlen;', len(single), 'Einzelseiten; anderer Ort auf der Einzelseite:', changed)


if __name__ == '__main__':
    main(sys.argv[1])
