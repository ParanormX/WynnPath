"""Liste alter Items (nicht mehr erhältlich / entfernt) aus dem Wynncraft-Wiki.

Quelle: wynncraft.wiki.gg, Kategorien „Discontinued Items“ und „Removed Content“ (nur Seiten, die das Wiki
als Item einordnet). Herkunft und Regeln: wissen/legacy-items.md.

  python -I tools/gen_legacy.py fetch data                 # Wiki-Abzug nach data/wiki_legacy.json
  python -I tools/gen_legacy.py data src/main/resources/assets/wynnpath   # legacy.json erzeugen
"""
import datetime
import json
import os
import sys
import time
import urllib.parse
import urllib.request

API = 'https://wynncraft.wiki.gg/api.php'
AGENT = 'WynnPath-data/1.0 (data generator)'
# Kategorien, an denen das Wiki ein Item erkennen lässt (Teilwörter, klein)
ITEM_CATS = ('item', 'armour', 'armor', 'weapon', 'helmet', 'chestplate', 'leggings', 'boots', 'ring',
             'bracelet', 'necklace', 'accessor', 'wand', 'bow', 'spear', 'dagger', 'relik', 'ingredient',
             'material', 'tome', 'charm', 'cosmetic', 'potion', 'scroll', 'key', 'pet')


def call(params):
    params = dict(params, format='json')
    url = API + '?' + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, headers={'User-Agent': AGENT})
    with urllib.request.urlopen(req, timeout=30) as r:
        data = json.load(r)
    time.sleep(0.5)
    return data


def members(category):
    out, cont = [], {}
    while True:
        d = call(dict({'action': 'query', 'list': 'categorymembers', 'cmtitle': 'Category:' + category,
                       'cmlimit': 500, 'cmtype': 'page'}, **cont))
        out += [m['title'] for m in d['query']['categorymembers']]
        if 'continue' not in d:
            return out
        cont = d['continue']


def categories(titles):
    cats = {}
    for i in range(0, len(titles), 50):
        chunk = titles[i:i + 50]
        cont = {}
        while True:
            d = call(dict({'action': 'query', 'prop': 'categories', 'titles': '|'.join(chunk), 'cllimit': 500},
                          **cont))
            for page in d['query']['pages'].values():
                cats.setdefault(page['title'], []).extend(c['title'][9:] for c in page.get('categories', []))
            if 'continue' not in d:
                break
            cont = d['continue']
    return cats


def fetch(data_dir):
    disc = members('Discontinued_Items')
    removed = [t for t in members('Removed_Content') if '/' not in t]
    raw = {
        'source': 'https://wynncraft.wiki.gg (Category:Discontinued_Items, Category:Removed_Content)',
        'fetched': datetime.date.today().isoformat(),
        'discontinued': disc,
        'removed': removed,
        'categories': categories(sorted(set(disc + removed))),
    }
    path = os.path.join(data_dir, 'wiki_legacy.json')
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(raw, f, ensure_ascii=False, indent=1)
    print('Wiki:', len(disc), 'nicht mehr erhältlich,', len(removed), 'entfernte Seiten ->', path)


def is_item(cats):
    low = [c.lower() for c in cats]
    if any(w in c for c in low for w in ('mobs', 'merchants', 'npcs', 'ingredient drops')):
        return False  # Gegner, Händler, Figuren: keine Items
    return any(any(k in c for k in ITEM_CATS) for c in low)


def generate(data_dir, out_dir):
    with open(os.path.join(data_dir, 'wiki_legacy.json'), encoding='utf-8') as f:
        raw = json.load(f)
    # Namen, die es heute in der offiziellen Item-Datenbank gibt, nie markieren
    with open(os.path.join(out_dir, 'builds.json'), encoding='utf-8') as f:
        current = {n.lower() for n in json.load(f)['items']}
    cats = raw['categories']
    out = {}
    for kind, titles in (('removed', raw['removed']), ('discontinued', raw['discontinued'])):
        for t in titles:
            if '(' in t:
                continue  # Fassungen alter Versionen: zu leicht mit der heutigen verwechselt
            if kind == 'removed' and t.lower() in current:
                continue  # entfernt, aber ein heutiges Item heißt gleich
            if kind == 'removed' and not is_item(cats.get(t, [])):
                continue
            out[t] = kind
    items = [{'n': n, 'k': k} for n, k in sorted(out.items())]
    result = {'source': raw['source'], 'fetched': raw['fetched'], 'items': items}
    path = os.path.join(out_dir, 'legacy.json')
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(result, f, ensure_ascii=False, separators=(',', ':'))
    n_disc = sum(1 for i in items if i['k'] == 'discontinued')
    print('legacy.json:', len(items), 'Items (nicht mehr erhältlich', n_disc, ', entfernt', len(items) - n_disc, ')')


if __name__ == '__main__':
    if len(sys.argv) == 3 and sys.argv[1] == 'fetch':
        fetch(sys.argv[2])
    elif len(sys.argv) == 3:
        generate(sys.argv[1], sys.argv[2])
    else:
        print(__doc__)
        sys.exit(1)
