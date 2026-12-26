"""Erzeugt assets/wynnpath/i18n/{fr,es,it}.json aus tools/i18n/translations.txt und prüft die Abdeckung.

Aufruf: python -I tools/i18n/build_lang.py
Jede Zeile: Englisch¦Französisch¦Spanisch¦Italienisch, {} = eingesetzter Wert (Anzahl muss gleich sein).
"""
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
HERE = os.path.join(ROOT, 'tools', 'i18n')
CODES = ['fr', 'es', 'it']


def main():
    table = {c: {} for c in CODES}
    errors = 0
    for n, line in enumerate(open(os.path.join(HERE, 'translations.txt'), encoding='utf-8'), 1):
        line = line.rstrip('\n')
        if not line or line.startswith('#'):
            continue
        parts = line.split('¦')
        if len(parts) != 4:
            print(f'Zeile {n}: {len(parts)} Teile statt 4'); errors += 1; continue
        en = parts[0].replace('\\n', '\n')
        for code, text in zip(CODES, parts[1:]):
            if text.count('{}') != en.count('{}'):
                print(f'Zeile {n} ({code}): Platzhalter passen nicht'); errors += 1
            table[code][en] = text.replace('\\n', '\n')
    templates = [t.rstrip('\n').replace('\\n', '\n') for t in open(os.path.join(HERE, 'templates.txt'), encoding='utf-8')]
    missing = [t for t in templates if t not in table['fr']]
    for t in missing:
        print('Fehlt:', repr(t))
    out = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'wynnpath', 'i18n')
    os.makedirs(out, exist_ok=True)
    for code in CODES:
        with open(os.path.join(out, code + '.json'), 'w', encoding='utf-8') as f:
            json.dump(table[code], f, ensure_ascii=False, indent=0, sort_keys=True)
    print('Einträge', len(table['fr']), 'Vorlagen', len(templates), 'fehlend', len(missing), 'Fehler', errors)
    sys.exit(1 if errors or missing else 0)


if __name__ == '__main__':
    main()
