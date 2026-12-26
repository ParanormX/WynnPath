"""Baut wynnpath.jar ohne Gradle, nur mit dem, was der Minecraft-Launcher schon mitgebracht hat.

Aufruf: python -I build.py
"""
import glob
import json
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile

ROOT = os.path.dirname(os.path.abspath(__file__))
MC = os.path.join(os.environ['APPDATA'], '.minecraft')
VERSION = '26.4'


def java_bin(tool):
    patterns = [
        os.path.join(os.environ['LOCALAPPDATA'], 'Packages', 'Microsoft.4297127D64EC6_8wekyb3d8bbwe',
                     'LocalCache', 'Local', 'runtime', 'java-runtime-epsilon', '*', '*', 'bin', tool + '.exe'),
        os.path.join(MC, 'runtime', 'java-runtime-epsilon', '*', '*', 'bin', tool + '.exe'),
    ]
    for p in patterns:
        hits = glob.glob(p)
        if hits:
            return hits[0]
    sys.exit('Java 25 nicht gefunden. Starte Minecraft 26.4 einmal über den Launcher.')


def classpath(tmp):
    jars = [os.path.join(MC, 'versions', VERSION, VERSION + '.jar')]
    info = json.load(open(os.path.join(MC, 'versions', VERSION, VERSION + '.json'), encoding='utf-8'))
    for lib in info.get('libraries', []):
        art = (lib.get('downloads') or {}).get('artifact')
        if art:
            path = os.path.join(MC, 'libraries', *art['path'].split('/'))
            if os.path.exists(path):
                jars.append(path)
    jars += glob.glob(os.path.join(MC, 'libraries', 'net', 'fabricmc', '**', '*.jar'), recursive=True)
    mods = os.path.join(MC, 'mods')
    for pattern in ('wynntils-*.jar', 'fabric-api-*.jar'):
        hits = sorted(glob.glob(os.path.join(mods, pattern)))
        if not hits:
            sys.exit('Im mods-Ordner fehlt ' + pattern)
        jar = hits[-1]
        jars.append(jar)
        with zipfile.ZipFile(jar) as z:
            for name in z.namelist():
                if name.startswith('META-INF/jars/') and name.endswith('.jar'):
                    target = os.path.join(tmp, os.path.basename(name))
                    with z.open(name) as src, open(target, 'wb') as dst:
                        shutil.copyfileobj(src, dst)
                    jars.append(target)
    return jars


def main():
    with tempfile.TemporaryDirectory() as tmp:
        classes = os.path.join(tmp, 'classes')
        sources = glob.glob(os.path.join(ROOT, 'src', 'main', 'java', '**', '*.java'), recursive=True)
        args = os.path.join(tmp, 'args.txt')
        with open(args, 'w', encoding='utf-8') as f:
            cp = os.pathsep.join(classpath(tmp)).replace('\\', '/')
            f.write(f'-encoding utf-8\n--release 25\n-Xlint:deprecation\n-proc:none\n-d "{classes.replace(os.sep, "/")}"\n')
            f.write(f'-cp "{cp}"\n')
            for s in sources:
                f.write('"' + s.replace('\\', '/') + '"\n')
        result = subprocess.run([java_bin('javac'), '-J-Dfile.encoding=UTF-8', '@' + args])
        if result.returncode:
            sys.exit(result.returncode)
        out = os.path.join(ROOT, 'wynnpath-0.30.0.jar')
        with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as jar:
            for base in (classes, os.path.join(ROOT, 'src', 'main', 'resources')):
                for folder, _, files in os.walk(base):
                    for name in files:
                        path = os.path.join(folder, name)
                        jar.write(path, os.path.relpath(path, base).replace('\\', '/'))
        print('Gebaut:', out, os.path.getsize(out), 'Bytes')


if __name__ == '__main__':
    main()
