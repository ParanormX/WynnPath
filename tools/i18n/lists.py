"""Texte aus Listen, die extract.py nicht findet (Optionen, Auswahlwerte): fehlende Übersetzungen anzeigen.

Aufruf: python -X utf8 -I tools/i18n/lists.py
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
STR = r'"((?:[^"\\]|\\.)*)"'
known = {l.split('¦')[0] for l in open(os.path.join(ROOT, 'tools/i18n/translations.txt'), encoding='utf-8')}
missing = []
for path in glob.glob(os.path.join(ROOT, 'src/main/java/de/wynnpfad/*.java')):
    text = open(path, encoding='utf-8').read()
    # Dreier {"kennung", "Englisch", "Deutsch"}: HUD-Blöcke, Kartenebenen, Bestenlisten
    found = [m[1] for m in re.findall(r'\{\s*"(\w*)",\s*' + STR + r',\s*' + STR + r'\s*\}', text)]
    # Diese beiden führen interne Kennungen als Paare, keine Anzeigetexte
    pairs = not path.endswith(('HubScreen.java', 'MapOverlay.java'))
    if path.endswith('Options.java'):
        found += re.findall(r'\b(?:on|pick|steps)\("\w+",\s*' + STR, text)
        found += re.findall(r'\bgroup\(' + STR, text)
    # Paare {"Englisch", "Deutsch"} in Feldern, die als Paare gekennzeichnet sind (String[][] NAME = {{...}})
    for block in re.findall(r'String\[\]\[\](?: \w+ =|)\s*\{\s*(\{.*?\})\s*\}', text, re.S) if pairs else []:
        for pair in re.findall(r'\{\s*' + STR + r',\s*' + STR + r'\s*\}', block):
            found.append(pair[0])
    for en in found:
        en = en.replace('\\"', '"')
        if en not in known and en not in missing and re.search('[a-zA-Z]{2}', en):
            missing.append(en)
            print(os.path.basename(path), '|', en)
print('fehlend', len(missing))
sys.exit(1 if missing else 0)
