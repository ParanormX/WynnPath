"""Neuer Datenabzug aus der offiziellen Wynncraft-API v3 nach data/api-JJJJ-MM-TT. Copyright (c) 2026 WynnPath.

Aufruf: python -I tools/fetch_api.py data [Teil des Dateinamens, z. B. tree]
Hält das Guest-Limit ein (50 Abfragen je Minute und Bereich, wissen/api-wynncraft.md): höchstens 40 je Minute und
Pause nach der Antwort RateLimit-Reset. Danach die Generatoren mit dem neuen Ordner starten.
"""
import datetime
import json
import os
import sys
import time
import urllib.error
import urllib.request

BASE = 'https://api.wynncraft.com/v3/'
CLASSES = ('archer', 'warrior', 'mage', 'assassin', 'shaman')
FILES = {'sets.json': 'item/sets', 'markers.json': 'map/locations/markers', 'gathering.json': 'map/gathering-nodes',
         'territories.json': 'guild/list/territory', 'classes/classes.json': 'classes'}
for c in CLASSES:
    FILES.update({f'tree_{c}.json': f'ability/tree/{c}', f'map_{c}.json': f'ability/map/{c}',
                  f'aspects_{c}.json': f'aspects/{c}', f'classes/{c}.json': f'classes/{c}'})
PAUSE = 1.5


def get(path):
    """Eine Abfrage; bei 429 so lange warten, wie die API sagt."""
    for _ in range(4):
        time.sleep(PAUSE)
        request = urllib.request.Request(BASE + path, headers={'User-Agent': 'WynnPath'})
        try:
            with urllib.request.urlopen(request, timeout=60) as answer:
                return json.load(answer)
        except urllib.error.HTTPError as error:
            if error.code != 429:
                raise
            wait = min(90, int(error.headers.get('RateLimit-Reset') or 60)) + 1
            print('Limit erreicht, warte', wait, 's')
            time.sleep(wait)
    raise RuntimeError('Limit bleibt erreicht: ' + path)


def items():
    """Alle Items auf einmal (Flag fullResult), als Liste."""
    data = get('item/database?fullResult')
    data = data.get('results', data) if isinstance(data, dict) else data
    return list(data.values()) if isinstance(data, dict) else data


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    only = sys.argv[2] if len(sys.argv) > 2 else ''
    folder = os.path.join(sys.argv[1], 'api-' + datetime.date.today().isoformat())
    jobs = {name: (lambda p=path: get(p)) for name, path in FILES.items()}
    jobs['items_full.json'] = items
    for name, job in jobs.items():
        if only not in name:
            continue
        data = job()
        path = os.path.join(folder, name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        # Erst fertig schreiben, dann umbenennen: ein Abbruch lässt keine halbe Datei zurück
        with open(path + '.neu', 'w', encoding='utf-8') as f:
            json.dump(data, f, ensure_ascii=False)
        os.replace(path + '.neu', path)
        print(name, len(data))


if __name__ == '__main__':
    main()
