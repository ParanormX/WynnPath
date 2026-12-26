"""Compares two WynnPath JARs file by file, for example a downloaded one with the one you built yourself.

Usage: python -I tools/compare_jar.py downloaded.jar wynnpath-0.30.0.jar
Ignores only what may differ for the same source: time stamps in the archive and Windows/Unix line endings in text files.
Nothing from the JARs is executed. Exit code 0 = same content, 1 = different.
"""
import sys
import zipfile

TEXT = ('.json', '.txt', '.md', '.mcmeta')


def content(path):
    with zipfile.ZipFile(path) as z:
        names = [n for n in z.namelist() if not n.endswith('/')]
        if len(names) != len(set(names)):
            sys.exit(f'{path}: contains the same file name twice')
        return {n: z.read(n).replace(b'\r\n', b'\n') if n.endswith(TEXT) else z.read(n) for n in names}


if len(sys.argv) != 3:
    sys.exit(__doc__)
a, b = content(sys.argv[1]), content(sys.argv[2])
bad = [f'only in first:  {n}' for n in sorted(a.keys() - b.keys())]
bad += [f'only in second: {n}' for n in sorted(b.keys() - a.keys())]
bad += [f'different:      {n}' for n in sorted(a.keys() & b.keys()) if a[n] != b[n]]
print('\n'.join(bad) or f'SAME CONTENT: all {len(a)} files match')
sys.exit(1 if bad else 0)
