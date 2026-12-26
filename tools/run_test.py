"""Kompiliert die Mod einmal samt aller Tests aus tools/ und führt sie nebeneinander aus (Klassenpfad wie build.py).

Aufruf: python -X utf8 tools/run_test.py            alle Teile (SmokeTest 1-4, BankTest, PlanTest, MixinTest)
        python -X utf8 tools/run_test.py PlanTest   nur diese
Je Teil eine Zeile mit Ausgang und Zahl der FEHLER-Zeilen; Ausgabe jedes Teils mit -v. Endet mit 1 bei Fehlern.
"""
import glob
import os
import subprocess
import sys
import tempfile
import time
from concurrent.futures import ThreadPoolExecutor

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, ROOT)
import build  # noqa: E402

PARTS = [['SmokeTest', '1'], ['SmokeTest', '2'], ['SmokeTest', '3'], ['SmokeTest', '4'], ['BankTest'], ['PlanTest'], ['MixinTest']]
wanted = [a for a in sys.argv[1:] if not a.startswith('-')]
parts = [p for p in PARTS if not wanted or p[0] in wanted]

with tempfile.TemporaryDirectory() as tmp:
    classes = os.path.join(tmp, 'classes')
    sources = glob.glob(os.path.join(ROOT, 'src', 'main', 'java', '**', '*.java'), recursive=True)
    sources += [os.path.join(ROOT, 'tools', n + '.java') for n in sorted({p[0] for p in parts})]
    cp = os.pathsep.join(build.classpath(tmp))
    args = os.path.join(tmp, 'args.txt')
    with open(args, 'w', encoding='utf-8') as f:
        f.write(f'-encoding utf-8\n--release 25\n-proc:none\n-d "{classes.replace(os.sep, "/")}"\n')
        f.write(f'-cp "{cp.replace(os.sep, "/")}"\n')
        for s in sources:
            f.write('"' + s.replace('\\', '/') + '"\n')
    if subprocess.run([build.java_bin('javac'), '-J-Dfile.encoding=UTF-8', '@' + args]).returncode:
        sys.exit(1)
    run_cp = os.pathsep.join([classes, os.path.join(ROOT, 'src', 'main', 'resources'), cp])

    def run(part):
        start = time.time()
        folder = os.path.join(tmp, '_'.join(part))
        os.makedirs(folder)
        r = subprocess.run([build.java_bin('java'), '-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8',
                            '-Dstderr.encoding=UTF-8', '-cp', run_cp] + part, cwd=folder, capture_output=True,
                           text=True, encoding='utf8', errors='replace')
        return part, r, time.time() - start

    bad = False
    with ThreadPoolExecutor(min(4, os.cpu_count() or 2)) as pool:
        for part, r, took in pool.map(run, parts):
            wrong = [x for x in (r.stdout + r.stderr).splitlines() if 'FEHLER' in x]
            bad |= bool(wrong) or r.returncode != 0
            print(' '.join(part), 'Exit', r.returncode, 'FEHLER', len(wrong), f'{took:.0f} s')
            if '-v' in sys.argv:
                print(r.stdout)
            for line in wrong[:15]:
                print('  ', line)
            if r.returncode:
                print(r.stderr[-2500:])
    sys.exit(1 if bad else 0)
