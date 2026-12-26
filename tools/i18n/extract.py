"""Sammelt die englischen Texte aller Lang.t(en, de)-Aufrufe als Vorlagen ({} = eingesetzter Wert).

Aufruf: python -I tools/i18n/extract.py  -> schreibt tools/i18n/templates.txt (eine Vorlage je Zeile)
"""
import glob
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def first_arg(s, i):
    """Text des ersten Arguments ab Index i (nach 'Lang.t(') bis zum Komma auf oberster Ebene."""
    depth, j, out = 0, i, []
    while j < len(s):
        c = s[j]
        if c == '"':
            k = j + 1
            while s[k] != '"':
                k += 2 if s[k] == '\\' else 1
            out.append(s[j:k + 1])
            j = k + 1
            continue
        if c in '([{':
            depth += 1
        elif c in ')]}':
            if depth == 0:
                break
            depth -= 1
        elif c == ',' and depth == 0:
            break
        out.append(c)
        j += 1
    return ''.join(out)


def template(expr):
    """"a" + x + "b" -> a{}b ; Teile ohne Anführungszeichen werden zu {}."""
    parts, rest = [], expr
    tokens = re.split(r'("(?:[^"\\]|\\.)*")', expr)
    for t in tokens:
        if t.startswith('"'):
            parts.append(bytes(t[1:-1], 'utf-8').decode('unicode_escape').encode('latin-1').decode('utf-8')
                         if '\\u' in t else t[1:-1].replace('\\"', '"').replace('\\n', '\n'))
        elif re.sub(r'[\s+]', '', t):
            parts.append('{}')
    text = ''.join(parts)
    return re.sub(r'(\{\})+', '{}', text)


def main():
    found = []
    for p in sorted(glob.glob(os.path.join(ROOT, 'src', 'main', 'java', '**', '*.java'), recursive=True)):
        s = open(p, encoding='utf-8').read()
        for m in re.finditer(r'Lang\.t\(', s):
            t = template(first_arg(s, m.end()))
            if t.strip('{} ') and t not in found:
                found.append(t)
    out = os.path.join(ROOT, 'tools', 'i18n', 'templates.txt')
    with open(out, 'w', encoding='utf-8') as f:
        for t in found:
            f.write(t.replace('\n', '\\n') + '\n')
    print('Vorlagen', len(found))


if __name__ == '__main__':
    main()
