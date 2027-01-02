"""Zeichnet das WynnPath-Aussehen für die Fenster, Knöpfe, Balken und Symbole, die Wynntils anzeigt.

Alles hier ist selbst gezeichnet: Rechtecke, Linien und eigene Pixel-Zeichen. Es wird kein fremdes Bild gelesen. Bekannt
sein müssen nur Maße und Aufteilung (wo liegt die Textfläche), sonst säßen Texte und Knöpfe daneben.
Einzelne Symbole kommen aus Minecraft selbst: Dafür steht nur der Name des Item-Bildes in skin.json, keine Kopie.

Aufruf: python -X utf8 tools/make_skin.py [Vorschau.png]   (braucht Pillow)
"""
import json
import os
import random
import sys
import zipfile

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'wynnpath')
OUT = os.path.join(ASSETS, 'textures', 'skin')

BLACK = (0, 0, 0)
STONE = (0x2B, 0x27, 0x30)
LIGHT = (0x4A, 0x44, 0x52)
DARK = (0x12, 0x0F, 0x15)
SLOT = (0x17, 0x14, 0x1B)
FACE = (0x85, 0x7F, 0x8C)       # Arbeitsfläche: weiße und schwarze Schrift sind darauf lesbar
PAPER = (0xDA, 0xD2, 0xC2)      # Seiten mit schwarzer Schrift
PAPER_DARK = (0xC6, 0xBB, 0xA7)
GOLD = (0xE6, 0xB9, 0x55)
GREEN = (0x6C, 0xBF, 0x4F)
RED = (0xD8, 0x55, 0x4F)
BLUE = (0x5C, 0x9C, 0xE0)
CYAN = (0x86, 0xCF, 0xE8)
PURPLE = (0xA8, 0x7B, 0xE0)
WHITE = (0xEC, 0xEA, 0xF1)
GRAY = (0x97, 0x93, 0x9F)
ORANGE = (0xE8, 0x92, 0x46)

GLYPHS = {
    'plus': '.../.../...###.../...###.../.#######./.#######./.#######./...###.../...###...',
    'cross': '##.....##/###...###/.###.###./..#####../...###.../..#####../.###.###./###...###/##.....##',
    'check': '.......##/......###/.....###./....###../##.###.../#####..../.###...../..#....../.........',
    'right': '....#..../....##.../....###../########./#########/########./....###../....##.../....#....',
    'up': '....#..../...###.../..#####../.#######./...###.../...###.../...###.../...###.../...###...',
    'star': '....#..../....#..../...###.../#########/.#######./..#####../..#####../.###.###./.#.....#.',
    'lock': '..#####../.##...##./.##...##./#########/#########/####.####/####.####/#########/#########',
    'ask': '..#####../.##...##./......##./.....##../....##.../....##.../........./....##.../....##...',
    'info': '...##..../...##..../........./..###..../...##..../...##..../...##..../..####.../.........',
    'warn': '....#..../....#..../...#.#.../...#.#.../..##.##../..##.##../.#######./.###.###./#########',
    'reload': '..####.#./.##..###./##....##./##...###./##......./##.....##/.##...##./..#####../.........',
    'search': '.####..../##..##.../#....#.../#....#.../##..##.../.######../....####./.....####/......##.',
    'gear': '...#.#.../.#######./.##...##./##..#..##/.#.###.#./##..#..##/.##...##./.#######./...#.#...',
    'pen': '......##./.....####/....####./...####../..####.../.####..../###....../##......./#........',
    'list': '#.#######/........./#.#######/........./#.#######/........./#.#######/........./#.#######',
    'chevron': '.###...../..###..../...###.../....###../.....###./....###../...###.../..###..../.###.....',
    'share': '.....#.../.....##../..######./.#######./##...##../##...#.../##......./##......./.........',
    'open': '...######/.....####/....#####/...###.##/..###..##/.###...../###....../##......./.........',
    'target': '...###.../.##...##./.#.....#./#...#...#/#..###..#/#...#...#/.#.....#./.##...##./...###...',
    'letters': '.##...##./#..#..#.#/####..##./#..#..#.#/#..#..##./........./#########/........./.#######.',
    'grid': '####.####/####.####/####.####/####.####/........./####.####/####.####/####.####/####.####',
    'person': '...###.../..#####../..#####../...###.../........./..#####../.#######./.#######./.#######.',
    'people': '..##.##../.#######./.#######./..##.##../........./.###.###./#########/#########/#########',
    'chat': '.#######./#########/#.#.#.#.#/#########/.#######./...##..../..##...../..#....../.........',
    'chart': '........#/......#.#/......#.#/...#..#.#/...#..#.#/.#.#..#.#/.#.#..#.#/.#.#..#.#/#########',
    'trade': '......#../......##./########./......##./..#...#../.##....../.########/.##....../..#......',
    'map': '##..##..#/###.##.##/###.##.##/###.##.##/###.##.##/###.##.##/###.##.##/#.#..#.##/#..##..##',
    'book': '####.####/#########/#########/#########/#########/#########/#########/####.####/....#....',
    'route': '......##./.....####/......##./.....#.../..###..../.#......./.##....../####...../.##......',
    'layers': '....#..../..#####../#########/..#####../#...#...#/.##...##./#..###..#/.##.#.##./...###...',
    'crown': '........./#...#...#/##.###.##/#########/#########/#########/........./#########/.........',
    'swords': '#.......#/##.....##/.##...##./..##.##../...###.../#.##.##.#/.###.###./.##...##./#..#.#..#',
    'sword': '.......##/......###/.....###./....###../#..###.../.####..../..##...../.#.##..../#........',
    'axe': '..##...../.#####.../.######../.#####.../..##.##../...#.##../......##./.......##/........#',
    'pick': '.#####.../....####./.....###./....####./...##.##./..##...##/.##....##/##......#/#........',
    'fish': '........./..####..#/.######.#/########./#.######./########./.######.#/..####..#/.........',
    'wheat': '......#.#/....#.##./...##.#.#/..#.###../..####.#./.#.##..../.###...../.##....../#........',
    'potion': '...###.../....#..../...###.../..#...#../.#.....#./#########/#########/.#######./..#####..',
    'helmet': '..#####../.#######./#########/#########/###...###/##.....##/##.....##/........./.........',
    'chest': '##.....##/#########/#########/#########/.#######./.#######./.#######./.#######./.........',
    'legs': '.#######./.#######./.#######./.###.###./.###.###./.##...##./.##...##./.##...##./.........',
    'boots': '........./.##...##./.##...##./.##...##./.##...##./###...###/###...###/........./.........',
    'ring': '....#..../...###.../....#..../..#####../.##...##./.#.....#./.#.....#./.##...##./..#####..',
    'bracelet': '..#####../.#######./##.....##/##.....##/##.....##/###...###/.###.###./..#...#../.........',
    'necklace': '#.......#/#.......#/.#.....#./.#.....#./..#...#../...###.../..#####../...###.../....#....',
    'bow': '.####..../...###.../.....##../......#.#/#########/......#.#/.....##../...###.../.####....',
    'wand': '......##./.....####/.....####/......##./....##.../...##..../..##...../.##....../##.......',
    'dagger': '.......#./......##./.....##../....##.../#..##..../.##....../..##...../.#.#...../#........',
    'spear': '......###/.....####/......###/.....#.#./....#..../...#...../..#....../.#......./#........',
    'relik': '....#..../...###.../..##.##../.##...##./##..#..##/.##...##./..##.##../...###.../....#....',
    'gem': '........./..#####../.#######./#########/.#######./..#####../...###.../....#..../.........',
    'meat': '..####.../.######../########./########./.#######./..#####../.....##../......###/......##.',
    'scroll': '.#######./###...###/.##...##./.##...##./.##...##./.##...##./.##...##./###...###/.#######.',
    'needle': '......##./.....#.#./.....###./....##.../...##..../..##...../.##....../##......./#........',
    'hammer': '.#######./.#######./.#######./....#..../....#..../....#..../....#..../....#..../....#....',
    'skull': '.#######./#########/#..###..#/#..###..#/#########/.###.###./.#######./..#.#.#../.........',
    'shield': '#########/#########/#########/#########/#########/.#######./..#####../...###.../....#....',
    'flag': '##......./########./########./########./##......./##......./##......./##......./##.......',
    'key': '.###...../##.##..../#...#..../##.######/.###..#.#/......#.#/........./........./.........',
    'house': '....#..../...###.../..#####../.#######./#########/.##...##./.##...##./.##...##./.........',
    'pin': '..#####../.#######./.##...##./.##...##./.#######./..#####../...###.../....#..../....#....',
    'pointer': '....#..../....#..../...###.../...###.../..#####../..#####../.#######./.###.###./##.....##',
    'arrowhead': '........./........./....#..../...###.../..#####../.#######./#########/........./.........',
    'diamond': '....#..../...###.../..#####../.#######./#########/.#######./..#####../...###.../....#....',
    'dot': '........./...###.../..#####../.#######./.#######./.#######./..#####../...###.../.........',
    'minus': '........./........./........./.#######./.#######./.#######./........./........./.........',
    'box': '#########/#.......#/#.......#/#.......#/#.......#/#.......#/#.......#/#.......#/#########',
    'heart': '.##...##./####.####/#########/#########/.#######./..#####../...###.../....#..../.........',
    'orb': '........./...###.../..#####../.#######./.#######./.#######./..#####../...###.../.........',
    'burst': '#...#...#/.#..#..#./..#####../..#####../#########/..#####../..#####../.#..#..#./#...#...#',
    'left': '....#..../...##..../..###..../.########/#########/.########/..###..../...##..../....#....',
}
GLYPHS['plus'] = '...###.../...###.../...###.../#########/#########/#########/...###.../...###.../...###...'

FONT = {
    'A': '.#./#.#/###/#.#/#.#', 'C': '.##/#../#../#../.##', 'D': '##./#.#/#.#/#.#/##.', 'G': '.##/#../#.#/#.#/.##',
    'H': '#.#/#.#/###/#.#/#.#', 'I': '###/.#./.#./.#./###', 'L': '#../#../#../#../###', 'U': '#.#/#.#/#.#/#.#/###',
    'W': '#.#/#.#/#.#/###/#.#', 'N': '##./#.#/#.#/#.#/#.#', 'T': '###/.#./.#./.#./.#.', 'K': '#.#/##./#../##./#.#',
    '1': '.#./##./.#./.#./###', '2': '##./..#/.#./#../###',
}

MADE = {}


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


class Sheet:
    def __init__(self, w, h):
        self.im = Image.new('RGBA', (w, h))
        self.d = ImageDraw.Draw(self.im)
        self.w, self.h = w, h

    def fill(self, x, y, w, h, c, a=255):
        if w > 0 and h > 0:
            self.d.rectangle((x, y, x + w - 1, y + h - 1), fill=tuple(c[:3]) + (a,))

    def line(self, x, y, w, h, c, a=255):
        """Rahmen von einem Pixel."""
        self.fill(x, y, w, 1, c, a)
        self.fill(x, y + h - 1, w, 1, c, a)
        self.fill(x, y, 1, h, c, a)
        self.fill(x + w - 1, y, 1, h, c, a)

    def block(self, x, y, w, h, face=STONE, light=None, dark=None, edge=2, outline=BLACK):
        """Kachel im Block-Stil: Umriss, Fläche, helle Kante oben/links, dunkle unten/rechts."""
        light = light or mix(face, WHITE, 0.2)
        dark = dark or mix(face, BLACK, 0.5)
        self.fill(x, y, w, h, outline)
        x, y, w, h = x + 1, y + 1, w - 2, h - 2
        self.fill(x, y, w, h, face)
        self.fill(x, y, w, edge, light)
        self.fill(x, y, edge, h, light)
        self.fill(x, y + h - edge, w, edge, dark)
        self.fill(x + w - edge, y + edge, edge, h - edge, dark)

    def well(self, x, y, w, h, face):
        """Eingelassene Fläche mit feiner Steinkörnung."""
        self.fill(x - 1, y - 1, w + 2, h + 2, BLACK)
        self.fill(x, y, w, h, face)
        grain = random.Random(w * 1000 + h)
        for _ in range(w * h // 90):
            px, py = x + grain.randrange(w), y + grain.randrange(h)
            self.fill(px, py, min(2, x + w - px), 1, mix(face, BLACK if grain.random() < 0.5 else WHITE, 0.06))
        self.fill(x, y, w, 1, mix(face, BLACK, 0.35))
        self.fill(x, y, 1, h, mix(face, BLACK, 0.35))
        self.fill(x, y + h - 1, w, 1, mix(face, WHITE, 0.25))
        self.fill(x + w - 1, y, 1, h, mix(face, WHITE, 0.25))

    def corners(self, x, y, w, h, c=GOLD, size=5):
        for cx, sx in ((x, 1), (x + w - 1, -1)):
            for cy, sy in ((y, 1), (y + h - 1, -1)):
                for i in range(size):
                    self.fill(cx + i * sx, cy, 1, 1, c)
                    self.fill(cx, cy + i * sy, 1, 1, c)

    def glyph(self, name, x, y, w, h, c=WHITE, outline=True, flip='', back=BLACK):
        """Ein Zeichen mittig in das Feld w×h, so groß wie es glatt hineinpasst."""
        rows = [r for r in GLYPHS[name].split('/')]
        assert len(rows) == 9 and {len(r) for r in rows} == {9}, name
        if 'x' in flip:
            rows = [r[::-1] for r in rows]
        if 'y' in flip:
            rows = rows[::-1]
        room = min(w, h) - (2 if outline else 0)
        size = room // 9 * 9 if room >= 9 else room
        ox, oy = x + (w - size) // 2, y + (h - size) // 2
        on = {(px, py) for py in range(size) for px in range(size)
              if rows[py * 9 // size][px * 9 // size] == '#'}
        if outline:
            for px, py in on:
                for ax, ay in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if (px + ax, py + ay) not in on:
                        self.fill(ox + px + ax, oy + py + ay, 1, 1, back)
        for px, py in on:
            shade = mix(c, WHITE, 0.25) if (px, py - 1) not in on else mix(c, BLACK, 0.25) if (px, py + 1) not in on else c
            self.fill(ox + px, oy + py, 1, 1, shade)

    def text(self, text, x, y, c):
        for ch in text:
            for ry, row in enumerate(FONT[ch].split('/')):
                for rx, bit in enumerate(row):
                    if bit == '#':
                        self.fill(x + rx, y + ry, 1, 1, c)
            x += 4


def new(name, w, h):
    assert name not in MADE, name
    MADE[name] = Sheet(w, h)
    return MADE[name]


def window(name, w, h, wells, face=FACE, track=None):
    """Fenster: Steinrahmen mit goldenen Ecken und eingelassenen Flächen; track = Schiene für den Rollbalken."""
    s = new(name, w, h)
    s.block(0, 0, w, h)
    s.corners(4, 4, w - 8, h - 8)
    for x, y, ww, hh in wells:
        s.well(x, y, ww, hh, face)
    if track:
        x, y, ww, hh = track
        s.fill(x, y, ww, hh, DARK)
        s.fill(x + ww - 1, y, 1, hh, LIGHT)
    return s


def states(name, w, h, draw, faces, across=False):
    """Mehrere Zustände in einem Bild, untereinander oder nebeneinander."""
    n = len(faces)
    s = new(name, w, h)
    for i, face in enumerate(faces):
        if across:
            draw(s, i * w // n, 0, w // n, h, face)
        else:
            draw(s, 0, i * h // n, w, h // n, face)
    return s


def key(s, x, y, w, h, face):
    s.block(x, y, w, h, face, edge=1)


def windows():
    for name, w, left, right in (('CONFIG_BOOK_BACKGROUND', 400, (6, 5, 192, 209), (202, 5, 192, 209)),
                                 ('CONTENT_BOOK_BACKGROUND', 339, (6, 5, 160, 209), (172, 5, 161, 209))):
        s = window(name, w, 220, (left, right), PAPER)
        for x, y, ww, hh in (left, right):
            s.line(x + 3, y + 3, ww - 6, hh - 6, PAPER_DARK)
            s.corners(x + 3, y + 3, ww - 6, hh - 6, (0xA8, 0x86, 0x3C), 7)
    s = window('CUSTOM_CONTENT_BOOK_BACKGROUND', 432, 263, ((8, 6, 416, 250),), FACE)
    s.well(17, 34, 400, 108, mix(FACE, BLACK, 0.28))
    s.well(20, 180, 396, 50, mix(FACE, BLACK, 0.28))
    s.fill(17, 156, 400, 1, mix(FACE, BLACK, 0.4))
    s.fill(17, 157, 400, 1, mix(FACE, WHITE, 0.25))
    for name, w, h, wells, track in (
            ('GUILD_LOG_BACKGROUND', 410, 164, ((8, 16, 92, 139), (107, 16, 278, 139)), (393, 16, 9, 139)),
            ('TERRITORY_MANAGEMENT_BACKGROUND', 256, 136, ((8, 15, 223, 112),), (239, 15, 9, 112)),
            ('ITEM_FILTER_BACKGROUND', 358, 206, ((5, 28, 124, 170), (144, 28, 204, 149)), (133, 28, 7, 170)),
            ('OVERLAY_SELECTION_GUI', 358, 206, ((5, 28, 124, 170), (144, 28, 196, 170)), (133, 28, 7, 170)),
            ('OVERLAY_ORDERING_BACKGROUND', 234, 206, ((9, 15, 200, 181),), (216, 15, 9, 181)),
            ('WAYPOINT_MANAGER_BACKGROUND', 358, 206, ((9, 15, 324, 181),), (340, 15, 9, 181)),
            ('SECRETS_BACKGROUND', 350, 150, ((8, 8, 324, 134),), (337, 8, 7, 134)),
            ('CONFIG_PROFILE_BACKGROUND', 160, 200, ((8, 8, 144, 184),), None),
            ('ITEM_SHARING_BACKGROUND', 250, 100, ((8, 8, 234, 84),), None),
            ('SETTINGS_WARNING_BACKGROUND', 153, 106, ((6, 15, 141, 85),), None),
            ('EMOTE_CONFIG_GUI', 149, 215, ((8, 37, 124, 170),), (137, 37, 7, 170)),
            ('SCROLL_BACKGROUND', 294, 198, ((36, 10, 250, 178),), None),
            ('BULK_BUY_PANEL', 160, 120, ((17, 16, 137, 88),), None)):
        window(name, w, h, wells, track=track)
    s = window('PLAYER_VIEWER_BACKGROUND', 126, 88, ((8, 8, 110, 72),))
    for i, (a, b) in enumerate((('ring', 'helmet'), ('ring', 'chest'), ('bracelet', 'legs'), ('necklace', 'boots'))):
        s.glyph(a, 11, 11 + 18 * i, 13, 13, mix(FACE, BLACK, 0.3), False)
        s.glyph(b, 29, 11 + 18 * i, 13, 13, mix(FACE, BLACK, 0.3), False)
    s.glyph('sword', 101, 64, 13, 13, mix(FACE, BLACK, 0.3), False)
    s = window('COLOR_PICKER_BACKGROUND', 442, 208, ((8, 8, 426, 192),))
    squares = [(106 + 24 * i, 160 + 20 * j, 14, 14) for i in range(10) for j in range(2)]
    for x, y, w, h in [(10, 14, 84, 68), (108, 14, 324, 84), (10, 104, 422, 22), (10, 132, 422, 22)] + squares:
        s.fill(x, y, w, h, BLACK)
        for py in range(y + 1, y + h - 1):
            for px in range(x + 1, x + w - 1):
                s.fill(px, py, 1, 1, WHITE if (px // 2 + py // 2) % 2 else GRAY)
    s = new('BUILD_LOADOUTS_BACKGROUND', 576, 320)
    s.block(0, 6, 576, 314)
    for x in (11, 291):
        s.well(x, 14, 274, 292, PAPER)
        s.line(x + 3, 17, 268, 286, PAPER_DARK)
        s.corners(x + 3, 17, 268, 286, (0xA8, 0x86, 0x3C), 9)
    s = new('ITEM_RECORD', 171, 167)
    s.block(0, 0, 171, 167)
    s.corners(4, 4, 163, 159)
    s.well(37, 10, 97, 8, SLOT)
    s.well(21, 22, 131, 131, STONE)
    for i in range(7):
        for j in range(7):
            s.fill(22 + 18 * i, 23 + 18 * j, 18, 18, SLOT)
            s.fill(22 + 18 * i, 40 + 18 * j, 18, 1, LIGHT)
            s.fill(39 + 18 * i, 23 + 18 * j, 1, 18, LIGHT)
    s.fill(157, 22, 7, 131, DARK)
    s = new('PLAYER_LIST_OVERLAY', 531, 248)
    s.fill(28, 6, 475, 236, BLACK)
    s.fill(29, 7, 473, 234, STONE)
    s.fill(34, 7, 463, 14, DARK)
    for i, c in enumerate((RED, GREEN, GOLD, BLUE)):
        s.well(43 + 114 * i, 26, 103, 208, (0x3A, 0x35, 0x40))
        s.fill(43 + 114 * i, 21, 103, 2, c)
    for x in (12, 503):
        s.block(x, 1, 16, 246, face=(0x3A, 0x35, 0x40))
        s.fill(x + 6, 8, 4, 232, GOLD)
        s.fill(x + 6, 8, 1, 232, mix(GOLD, WHITE, 0.4))
    s = new('FULLSCREEN_MAP_BORDER', 510, 254)
    s.block(0, 0, 510, 254)
    s.corners(3, 3, 504, 248)
    s.line(7, 7, 496, 240, BLACK)
    s.d.rectangle((8, 8, 501, 245), fill=(0, 0, 0, 0))
    s = window('DESTINATION_LIST', 151, 226, ((5, 5, 132, 216),), track=(141, 5, 7, 216))
    s = new('BACKGROUND_SPLASH', 480, 252)
    for y in range(252):
        s.fill(0, y, 480, 1, mix((0x24, 0x1B, 0x33), (0x0C, 0x09, 0x12), y / 251))
    grain = random.Random(7)
    for layer, (base, top) in enumerate((((0x33, 0x27, 0x47), 120), ((0x22, 0x1A, 0x30), 165), ((0x14, 0x0F, 0x1C), 205))):
        level = top
        for x in range(0, 480, 12):
            level = max(top - 24, min(top + 24, level + grain.choice((-12, 0, 0, 12))))
            s.fill(x, level, 12, 252 - level, base)
            s.fill(x, level, 12, 2, mix(base, WHITE, 0.12))
    for _ in range(90):
        s.fill(grain.randrange(480), grain.randrange(110), 1, 1, mix((0x24, 0x1B, 0x33), WHITE, grain.random()))


def parts():
    """Knöpfe, Felder, Schilder, Rollbalken."""
    def ribbon(s, x, y, w, h, c):
        s.block(x, y, w, h, c, edge=1)
        s.fill(x + 3, y + 3, 2, h - 6, GOLD)

    s = new('CONTENT_BOOK_TAG', 99, 66)
    for i in range(3):
        ribbon(s, i, 1 + 22 * i, 96, 17, (0x3A, 0x35, 0x40))
    ribbon(new('CONTENT_BOOK_TITLE', 168, 33), 0, 0, 168, 27, (0x3A, 0x35, 0x40))
    s = new('CONTENT_BOOK_SEARCH', 250, 20)
    s.block(0, 0, 250, 20, edge=1)
    s.well(3, 3, 244, 14, mix(FACE, BLACK, 0.2))
    s.glyph('search', 4, 4, 12, 12, WHITE)
    s = new('TAG_SEARCH', 140, 30)
    s.block(0, 11, 140, 19, edge=1)
    s.well(28, 15, 108, 12, SLOT)
    s.glyph('search', 9, 14, 13, 13, GOLD)
    for x in (14, 118):
        s.fill(x, 0, 6, 11, BLACK)
        s.fill(x + 1, 0, 4, 11, GOLD)
    s = new('LIST_SEARCH', 133, 23)
    s.block(0, 0, 133, 23, edge=1)
    s.well(18, 4, 111, 15, SLOT)
    s.glyph('search', 4, 5, 13, 13, GOLD)
    for name, c in (('TAG_BLUE', BLUE), ('TAG_GREEN', GREEN)):
        s = new(name, 44, 22)
        s.block(0, 0, 47, 22, mix(c, BLACK, 0.45), edge=1)
        s.fill(1, 1, 3, 20, c)
    for name, c in (('TAG_RED', STONE), ('TAG_RED_SELECTED', mix(GREEN, BLACK, 0.55))):
        s = new(name, 22, 44)
        s.block(0, 0, 22, 47, c, edge=1)
        s.fill(1, 1, 20, 3, GOLD if name == 'TAG_RED' else GREEN)
    for tone, c in (('', STONE), ('_LIGHT', mix(PAPER, PAPER_DARK, 0.4)), ('_RED', (0x8E, 0x32, 0x30)),
                    ('_GREEN', (0x4F, 0x95, 0x3B)), ('_DARKGREEN', (0x2F, 0x62, 0x25)), ('_BLUE', (0x3D, 0x73, 0xAE)),
                    ('_GOLD', (0xC9, 0x9B, 0x3A))):
        new('BUILD_LOADOUTS_WIDGET_BACKGROUND' + tone, 34, 19).block(0, 0, 34, 19, c, edge=1)
    new('BUILD_LOADOUTS_TEXT_INPUT_BOX', 50, 20).block(0, 0, 50, 20, PAPER, mix(PAPER, BLACK, 0.3), WHITE, 1)
    for name, c in (('INFO', BLUE), ('WARNING', RED)):
        s = new('BUILD_LOADOUTS_%s_WIDGET_BOX' % name, 50, 20)
        s.block(0, 0, 50, 20, PAPER, edge=1)
        s.line(1, 1, 48, 18, c)
        s = new('BUILD_LOADOUTS_%s_ICON' % name, 20, 20 if name == 'INFO' else 19)
        s.block(0, 0, 20, s.h, mix(c, BLACK, 0.4), edge=1)
        s.glyph('info' if name == 'INFO' else 'warn', 4, 4, 11, 11)
    s = new('BUILD_LOADOUTS_SCROLL_SIDE_BAR', 9, 61)
    s.fill(2, 1, 5, 59, BLACK)
    s.fill(3, 2, 3, 57, STONE)
    for y in (0, 55):
        s.block(0, y, 9, 6, GOLD, edge=1)
    ribbon(new('BUILD_LOADOUTS_MENU_RIBBON', 104, 17), 0, 0, 104, 17, (0x3A, 0x35, 0x40))
    ribbon(new('BUILD_LOADOUTS_FLAG', 197, 45), 36, 1, 161, 22, (0x3A, 0x35, 0x40))
    key(new('BUILD_LOADOUTS_SCROLL_LIST_TOP_BUTTON', 40, 18), 0, 0, 40, 18, PAPER)
    key(new('BUILD_LOADOUTS_SCROLL_LIST_TOP_BUTTON_BLUE', 40, 18), 0, 0, 40, 18, (0x3D, 0x73, 0xAE))
    new('BUILD_LOADOUTS_WIDGET_SELECT_TAB', 6, 5).fill(0, 0, 6, 5, GOLD)
    s = new('BUILD_LOADOUTS_ABILITY_TREE_LOADOUTS_ICON', 50, 24)
    for x, y in ((19, 1), (6, 13), (19, 13), (32, 13)):
        s.block(x, y, 11, 10, GOLD if y == 1 else BLUE, edge=1)
    s.fill(11, 11, 28, 1, BLACK)
    s = new('BUILD_LOADOUTS_BUILD_LOADOUTS_ICON', 31, 28)
    s.glyph('chest', 1, 0, 28, 28, CYAN)
    MADE['BUILD_LOADOUTS_PLUS_ICON'] = symbol(9, 9, 'plus', WHITE, False)
    MADE['BUILD_LOADOUTS_SEARCH_ICON'] = symbol(8, 8, 'search', DARK, False)
    MADE['BUILD_LOADOUTS_RENAME_ICON'] = symbol(23, 20, 'pen', GOLD)
    MADE['BUILD_LOADOUTS_RENAME_ICON_WITH_INKWELL'] = symbol(23, 20, 'pen', GREEN)
    MADE['BUILD_LOADOUTS_STAR_ICON'] = symbol(12, 12, 'star', GOLD)
    MADE['BUILD_LOADOUTS_STAR_ICON_OUTLINE'] = symbol(12, 12, 'star', LIGHT)

    for name, w, h in (('CONFIG_BOOK_SCROLL_BUTTON', 5, 18),):
        states(name, w, h, key, (GOLD, mix(GOLD, WHITE, 0.4)))
    for name, w, h in (('SCROLL_BUTTON', 7, 17), ('SCROLLBAR_BUTTON', 12, 15), ('BUILD_LOADOUTS_SCOLL_BAR_BUTTON', 7, 21),
                       ('ITEM_RECORD_SCROLL', 7, 8)):
        s = new(name, w, h)
        key(s, 0, 0, w, h, GOLD)
        for y in range(h // 2 - 2, h // 2 + 3, 2):
            s.fill(2, y, w - 4, 1, mix(GOLD, BLACK, 0.5))
    states('EMOTE_CONFIG_BUTTON', 58, 58, key, (STONE, FACE))
    states('BUTTON_TOP', 128, 60, key, (STONE, FACE))
    states('BUTTON_BOTTOM', 64, 60, key, (STONE, FACE))
    states('BUTTON_LEFT', 48, 56, key, (STONE, FACE))
    states('BUTTON_RIGHT', 48, 56, key, (STONE, FACE))
    states('LOG_BUTTON', 90, 22, key, (STONE,))
    states('DESTINATION_BUTTON', 135, 40, key, (FACE, mix(FACE, GREEN, 0.45)))
    s = states('TRAVEL_BUTTON', 151, 60, key, ((0x3C, 0x85, 0x27), STONE))
    for y, c in ((0, WHITE), (30, GRAY)):
        s.glyph('right', 66, y + 5, 20, 20, c)
    states('QUICK_JUMP_BUTTON', 16, 32, key, (STONE, mix(FACE, GOLD, 0.3)))
    s = states('EXIT_FLAG', 73, 62, lambda q, x, y, w, h, c: key(q, x, y, w, h - 3, c), ((0x8E, 0x32, 0x30), (0xB8, 0x45, 0x41)))
    for y in (0, 31):
        s.glyph('cross', 40, y + 4, 20, 20)
    for name, c in (('GUIDE_WIDGET_BACKGROUND', STONE), ('GUIDE_WIDGET_BACKGROUND_HOVERED', FACE)):
        key(new(name, 16, 16), 0, 0, 16, 16, c)
    for name, c in (('EMOTE_WHEEL_STYLE_BUTTON', STONE), ('EMOTE_WHEEL_STYLE_BUTTON_HOVERED', mix(STONE, GREEN, 0.35))):
        new(name, 32, 32).block(0, 0, 32, 32, c)
    for name, c in (('EMOTE_WHEEL_STYLE_TOOLTIP', LIGHT), ('EMOTE_WHEEL_STYLE_TOOLTIP_HOVERED', GOLD)):
        s = new(name, 64, 64)
        s.block(0, 0, 64, 64)
        s.line(1, 1, 62, 62, c)
    s = new('GUIDE_BACKGROUND', 176, 78)
    s.block(0, 0, 176, 81)
    s.corners(4, 4, 168, 90)
    s.well(4, 14, 161, 67, SLOT)
    s.fill(168, 14, 5, 64, DARK)
    ribbon(new('GUIDE_TITLE', 160, 32), 0, 0, 160, 17, (0x3A, 0x35, 0x40))
    s = new('LOG_DATE_ENTRY', 276, 20)
    s.block(0, 0, 276, 20, edge=1)
    s.fill(1, 1, 3, 18, GOLD)
    s = new('LOG_ENTRY_TOP', 276, 4)
    s.block(0, 0, 276, 12, edge=1)
    s = new('LOG_ENTRY_MIDDLE', 276, 9)
    s.block(0, -6, 276, 22, edge=1)
    s = new('LOG_ENTRY_BOTTOM', 276, 4)
    s.block(0, -8, 276, 12, edge=1)
    for name in ('ITEM_RECORD_BUTTON_LEFT', 'ITEM_RECORD_BUTTON_RIGHT'):
        states(name, 11, 20, key, (STONE, FACE))
    for name, sign, c in (('ADD', 'plus', GREEN), ('CONFIRM', 'check', GREEN), ('DELETE', 'cross', RED), ('HELP', 'ask', GOLD)):
        s = states('ITEM_RECORD_' + name, 9, 18, key, (STONE, FACE))
        for y in (0, 9):
            s.glyph(sign, 2, y + 2, 5, 5, c, False)
    states('MAP_BUTTONS_BACKGROUND_MIDDLE', 20, 26, lambda q, x, y, w, h, c: (q.fill(x, y, w, h, BLACK), q.fill(x, y + 1, w, h - 2, c),
           q.fill(x, y + 1, w, 2, LIGHT), q.fill(x, y + h - 3, w, 2, DARK), q.well(x + 2, y + 5, 16, 16, SLOT)), (STONE,))
    for name in ('MAP_BUTTONS_BACKGROUND_LEFT', 'MAP_BUTTONS_BACKGROUND_RIGHT'):
        s = new(name, 2, 26)
        s.fill(0, 0, 2, 26, BLACK)
        s.fill(1 if name.endswith('LEFT') else 0, 1, 1, 24, LIGHT if name.endswith('LEFT') else DARK)
    s = new('MAP_INFO_NAME_BOX', 200, 20)
    s.block(0, 0, 200, 20)
    s.fill(3, 4, 2, 12, GOLD)
    s = new('MAP_INFO_TOOLTIP_TOP', 200, 10)
    s.block(0, 0, 200, 20)
    s = new('MAP_INFO_TOOLTIP_CENTER', 200, 5)
    s.block(0, -8, 200, 21)
    s = new('ZOOM_BAR', 4, 10)
    s.fill(0, 0, 4, 10, BLACK)
    s.fill(1, 0, 2, 10, FACE)
    key(new('ZOOM_HANDLE', 12, 5), 0, 0, 12, 5, GOLD)
    s = new('BANK_PANEL', 100, 117)
    s.block(0, 0, 100, 117)
    s.corners(4, 4, 92, 109)
    for name in ('CONTAINER_SIDEBAR', 'SCROLLBAR_BACKGROUND'):
        s = window(name, 25, 136, ((5, 7, 15, 122),))
    window('TERRITORY_SIDEBAR', 20, 136, ())
    s = new('EMERALD_COUNT_BACKGROUND', 24, 24)
    s.block(0, 0, 24, 24)
    s.well(3, 3, 18, 18, SLOT)
    new('WIDGET_BACKGROUND_LONG', 198, 20).block(0, 0, 198, 20, edge=1)
    s = new('WOOD_STRIP', 198, 20)
    s.block(0, 0, 198, 20, edge=1)
    s.fill(2, 2, 2, 16, GOLD)


def symbol(w, h, name, c, outline=True, flip=''):
    s = Sheet(w, h)
    s.glyph(name, 0, 0, w, h, c, outline, flip)
    return s


def symbols():
    """Eigene Zeichen für alles, was kein passendes Item-Bild hat oder mehrere Zustände braucht."""
    one = {
        'LOG_BACK': (14, 12, 'left', GOLD), 'WYNNCRAFT_ICON': (64, 64, 'pin', GOLD),
        'ACTIVITY_CAN_START': (11, 7, 'right', GOLD), 'ACTIVITY_CANNOT_START': (7, 7, 'cross', RED),
        'ACTIVITY_FINISHED': (11, 7, 'check', GREEN), 'ACTIVITY_STARTED': (7, 7, 'pen', CYAN),
        'CAVE_AVAILABLE_ICON': (7, 7, 'house', GRAY), 'DIALOGUE_ICON': (14, 11, 'chat', GREEN),
        'APPLY_SETTINGS_ICON': (16, 16, 'check', GREEN), 'DISCARD_SETTINGS_ICON': (16, 16, 'cross', RED),
        'EXPORT_SETTINGS_ICON': (16, 16, 'open', GOLD), 'IMPORT_SETTINGS_ICON': (16, 16, 'open', CYAN),
        'SETTINGS_TYPE_ICON': (16, 16, 'list', WHITE), 'SETTINGS_PROFILES_ICON': (16, 16, 'gear', WHITE),
        'ENABLED_SETTINGS_ICON': (16, 16, 'check', GREEN), 'DISABLED_SETTINGS_ICON': (16, 16, 'box', WHITE),
        'NEUTRAL_SETTINGS_ICON': (16, 16, 'minus', WHITE), 'ALL_CONFIG_ICON': (16, 16, 'grid', GOLD),
        'WYNNTILS_CONFIG_ICON': (16, 16, 'shield', GOLD), 'UNCATEGORIZED_CONFIG_ICON': (16, 16, 'ask', WHITE),
        'REDIRECTS_CONFIG_ICON': (16, 16, 'share', CYAN), 'OVERLAYS_CONFIG_ICON': (16, 16, 'layers', WHITE),
        'UTILITIES_CONFIG_ICON': (16, 16, 'hammer', WHITE), 'PLAYERS_CONFIG_ICON': (16, 16, 'people', WHITE),
        'SORT': (16, 16, 'reload', GOLD), 'ADD_ICON': (14, 14, 'plus', GREEN), 'SMALL_ADD_ICON': (16, 16, 'plus', GREEN),
        'ARROW_LEFT_ICON': (16, 16, 'left', GOLD), 'NEXT': (16, 16, 'right', WHITE), 'PREVIOUS': (16, 16, 'left', WHITE),
        'CHECKMARK_GRAY': (16, 16, 'check', GRAY), 'CHECKMARK_GREEN': (16, 16, 'check', GREEN),
        'CHECKMARK_YELLOW': (16, 16, 'check', GOLD), 'DEFENSE_FILTER_ICON': (16, 16, 'shield', BLUE),
        'UP_COLORED_ICON': (16, 16, 'up', GOLD), 'FAVORITE_ICON': (18, 18, 'star', GOLD), 'STAR': (18, 18, 'star', GOLD),
        'EDIT_ICON': (6, 16, 'pen', GOLD), 'EDIT_NAME_ICON': (16, 16, 'pen', GOLD), 'HELP_ICON': (10, 16, 'ask', GOLD),
        'INFO': (25, 25, 'info', CYAN), 'ITEM_LOCK': (16, 16, 'lock', GOLD), 'QUESTION_MARK': (4, 7, 'ask', GOLD),
        'OVERLAY_EXTRA_ICON': (16, 16, 'layers', GOLD), 'SHARE_ICON': (16, 14, 'share', CYAN),
        'CHALLENGES_ICON': (9, 14, 'crown', GOLD), 'WAYPOINT_FOCUS_ICON': (12, 16, 'target', RED),
        'WAYPOINT_MANAGER_ICON': (12, 16, 'pin', RED), 'WAYPOINT': (14, 18, 'pin', GOLD), 'BOSS_ALTAR': (18, 13, 'crown', RED),
        'FLAG': (16, 16, 'flag', WHITE), 'GUILD_HEADQUARTERS': (16, 13, 'crown', GOLD), 'WALL': (12, 16, 'shield', GRAY),
        'HOUSING_BALLOON': (13, 23, 'house', ORANGE), 'ITEM_UPGRADER': (16, 17, 'up', BLUE), 'POINTER': (10, 8, 'arrowhead', RED),
        'PLAYER_HEAD': (24, 24, 'person', WHITE), 'DUEL_ICON': (14, 14, 'swords', WHITE), 'MESSAGE_ICON': (14, 14, 'chat', WHITE),
        'STATS_ICON': (14, 14, 'chart', WHITE), 'TRADE_ICON': (14, 14, 'trade', WHITE),
        'PARTY_INVITE_ICON': (14, 14, 'people', GREEN), 'PARTY_KICK_ICON': (14, 14, 'people', RED),
        'FRIEND_ADD_ICON': (14, 14, 'person', GREEN), 'FRIEND_REMOVE_ICON': (14, 14, 'person', RED),
        'KEY_ICON': (16, 16, 'key', GOLD), 'QUESTION_MARK_ICON': (16, 16, 'ask', GOLD), 'STAR_ICON': (16, 16, 'star', GOLD),
        'RING_ICON': (16, 16, 'ring', GOLD), 'RING_FILTER_ICON': (16, 16, 'ring', GOLD),
        'BRACELET_FILTER_ICON': (16, 16, 'bracelet', PURPLE), 'NECKLACE_FILTER_ICON': (16, 16, 'necklace', CYAN),
        'LOOTRUN_LINE': (16, 16, 'chevron', WHITE), 'DEFEND': (20, 23, 'shield', BLUE), 'DESTROY': (12, 12, 'burst', RED),
        'SLAY': (20, 20, 'swords', WHITE), 'TARGET': (15, 15, 'target', RED), 'TERRITORY_LIST_MODE': (16, 15, 'list', WHITE),
        'GRIND_SPOT': (12, 12, 'swords', GREEN), 'TREASURY': (16, 14, 'crown', GREEN),
        'NORMAL_FILTER_ICON': (16, 16, 'diamond', WHITE), 'UNIQUE_FILTER_ICON': (16, 16, 'diamond', (0xFF, 0xF0, 0x5A)),
        'RARE_FILTER_ICON': (16, 16, 'diamond', (0xF0, 0x6A, 0xF0)), 'LEGENDARY_FILTER_ICON': (16, 16, 'diamond', (0x5A, 0xF0, 0xF0)),
        'FABLED_FILTER_ICON': (16, 16, 'diamond', (0xF0, 0x5A, 0x5A)), 'MYTHIC_FILTER_ICON': (16, 16, 'diamond', (0xA0, 0x3A, 0xB4)),
        'DISCOVERED_SECRET_ICON': (5, 7, 'key', GOLD), 'DISCOVERED_TERRITORY_ICON': (8, 7, 'flag', GREEN),
        'DISCOVERED_WORLD_ICON': (5, 7, 'dot', GREEN), 'UNDISCOVERED_SECRET_ICON': (11, 7, 'key', GRAY),
        'UNDISCOVERED_TERRITORY_ICON': (6, 7, 'flag', GRAY), 'UNDISCOVERED_WORLD_ICON': (11, 7, 'dot', GRAY),
    }
    for name, (w, h, sign, c) in one.items():
        MADE[name] = symbol(w, h, sign, c, min(w, h) >= 9)
    MADE['DOWN_COLORED_ICON'] = symbol(16, 16, 'up', GOLD, flip='y')
    for i, c in enumerate((GRAY, GOLD, (0xF0, 0x7A, 0xF0), CYAN)):
        s = new('TIER_%d_FILTER_ICON' % i, 16, 16)
        for x, y in ((4, 4),) if i < 2 else ((0, 0), (8, 8)) if i == 2 else ((4, 0), (0, 8), (8, 8)):
            s.glyph('star', x, y, 8, 8, c, False)
    down = {  # oben normal, unten beim Zeigen
        'DISCOVERIES_ICON': (16, 32, 'burst', GOLD), 'GUIDES_ICON': (18, 34, 'book', GREEN), 'LOOTRUN_ICON': (16, 28, 'route', ORANGE),
        'MAP_ICON': (21, 38, 'map', CYAN), 'OVERLAYS_ICON': (19, 38, 'layers', PURPLE), 'QUEST_BOOK_ICON': (24, 34, 'scroll', GOLD),
        'SECRET_DISCOVERIES_ICON': (16, 26, 'key', CYAN), 'SETTINGS_ICON': (17, 34, 'gear', GRAY),
        'DISCOVERED_SECRET': (19, 36, 'key', GOLD), 'DISCOVERED_TERRITORY': (17, 40, 'flag', GREEN),
        'DISCOVERED_WORLD': (18, 34, 'dot', GREEN), 'UNDISCOVERED_SECRET': (17, 32, 'key', GRAY),
        'UNDISCOVERED_TERRITORY': (21, 38, 'flag', GRAY), 'UNDISCOVERED_WORLD': (21, 34, 'dot', GRAY),
        'ADD_ICON_OFFSET': (14, 28, 'plus', GREEN), 'REMOVE_ICON_OFFSET': (14, 28, 'cross', RED),
        'OPEN_EXTERNAL_OFFSET': (10, 20, 'open', GOLD), 'SHARE_ICON_OFFSET': (16, 28, 'share', CYAN),
        'SORT_ALPHABETICALLY_OFFSET': (23, 46, 'letters', GOLD), 'SORT_DISTANCE_OFFSET': (23, 46, 'target', GOLD),
        'SORT_LEVEL_OFFSET': (23, 46, 'chart', GOLD),
    }
    for name, (w, h, sign, c) in down.items():
        s = new(name, w, h)
        s.glyph(sign, 0, 0, w, h // 2, c)
        s.glyph(sign, 0, h // 2, w, h // 2, mix(c, WHITE, 0.5), back=GOLD)
    for name, w, h, sign in (('BACK_ARROW_OFFSET', 32, 9, 'left'), ('BACKWARD_ARROW_OFFSET', 36, 10, 'left'),
                             ('FORWARD_ARROW_OFFSET', 36, 10, 'right'), ('RELOAD_ICON_OFFSET', 40, 20, 'reload')):
        s = new(name, w, h)
        for i, c in enumerate((GOLD, mix(GOLD, WHITE, 0.6))):
            s.glyph(sign, i * w // 2, 0, w // 2, h, c)
    s = new('MAP_POINTERS', 256, 256)
    for sign, w, h, y in (('up', 10, 8, 0), ('dot', 8, 7, 8), ('pointer', 8, 8, 15), ('dot', 8, 8, 23), ('up', 6, 8, 31),
                          ('arrowhead', 8, 6, 39)):
        s.glyph(sign, 0, y, w, h, WHITE, False)
    # Unbekannte Items: drei Stile zu je 4×4 Feldern
    order = ('helmet', 'chest', 'legs', 'boots', 'wand', 'spear', 'dagger', 'bow', 'relik', 'ring', 'bracelet', 'necklace',
             'book', 'gem')
    s = new('GEAR_ICONS', 64, 192)
    for style in range(3):
        for i, sign in enumerate(order):
            s.glyph(sign, i % 4 * 16, style * 64 + i // 4 * 16, 16, 16, (WHITE, GRAY, GOLD)[style], style != 1)


def badges():
    """Bestenlisten-Abzeichen: je Liste eine Spalte, je Platzgruppe eine Zeile (Gold, Silber, Bronze)."""
    jobs = 'axe pick fish wheat potion helmet meat ring scroll needle sword bow'.split()
    plates = [(j, None) for j in jobs]
    plates += [(g, n) for g in ('hammer', 'swords', 'star', 'book') for n in ('2', '1')]
    plates += [(c, tint) for c in 'GLCAW' for tint in (GOLD, CYAN, GREEN)]
    plates += [('I', GRAY), ('U', GRAY), ('H', RED), ('C', ORANGE), ('D', PURPLE), ('HU', RED), ('UH', PURPLE), ('HI', ORANGE),
               ('IC', CYAN), ('flag', None)]
    assert len(plates) == 45, len(plates)
    s = new('LEADERBOARD_BADGES', 855, 54)
    for row, metal in enumerate((GOLD, (0xC4, 0xC9, 0xD4), (0xC0, 0x7A, 0x46))):
        for col, (sign, extra) in enumerate(plates):
            x, y = col * 19, row * 18
            s.block(x + 1, y + 1, 17, 16, metal, edge=1)
            s.fill(x + 3, y + 3, 13, 12, STONE)
            if sign in GLYPHS:
                s.glyph(sign, x + 5, y + 4, 9, 9, WHITE, False)
                if extra:
                    for i in range(int(extra)):
                        s.fill(x + 8 + 3 * i, y + 14, 2, 1, metal)
            else:
                wide = 4 * len(sign) - 1
                s.text(sign, x + 9 - wide // 2, y + 6, extra)
                s.fill(x + 5, y + 13, 9, 1, extra)


def bars():
    def pair(s, y1, y2, w, high, c, empty, cut, cap):
        half = (y2 - y1) // 2
        for full, y in ((False, y1), (True, y1 + half + (y2 - y1) % 2)):
            s.fill(0, y, w, high, BLACK)
            s.fill(1, y + 1, w - 2, high - 2, c if full else empty)
            s.fill(1, y + 1, w - 2, 1, mix(c, WHITE, 0.4) if full else mix(empty, BLACK, 0.4))
            if high > 5:
                s.fill(1, y + high - 2, w - 2, 1, mix(c, BLACK, 0.35) if full else mix(empty, WHITE, 0.1))
            for i in range(1, cut):
                s.fill(round(i * w / cut), y + 1, 1, high - 2, BLACK)
            if cap:
                for x in (0, w - 2):
                    s.fill(x, y, 2, high, cap)

    looks = [(0, None), (10, None), (5, None), (0, GOLD), (10, GOLD), (5, GOLD), (20, None), (0, LIGHT), (10, LIGHT), (4, GOLD),
             (4, None)]
    health = [(0, 17), (18, 33), (34, 51), (52, 67), (68, 83), (84, 99), (100, 115), (116, 131), (132, 147), (148, 163)]
    mana = [(0, 17), (18, 33), (34, 51), (52, 67), (68, 82), (83, 99), (100, 115), (116, 131), (132, 147), (148, 163), (164, 179)]
    many = [(0, 16), (16, 32), (32, 48), (48, 66), (66, 84), (84, 100), (100, 116), (116, 132), (132, 150), (150, 168), (168, 184),
            (184, 198), (198, 214), (214, 230), (230, 246), (246, 262), (262, 278)]
    for name, h, rows, c in (('HEALTH_BAR', 164, health, (0xD8, 0x3A, 0x3A)), ('HEALTH_BAR_OVERFLOW', 164, health, ORANGE),
                             ('MANA_BAR', 180, mana, (0x3A, 0x9B, 0xE8)), ('MANA_BAR_OVERFLOW', 180, mana, PURPLE)):
        s = new(name, 81, h)
        for i, (a, b) in enumerate(rows):
            pair(s, a, b, 81, (b - a) // 2, c, mix(c, BLACK, 0.8), *looks[i])
    s = new('UNIVERSAL_BAR', 81, 338)
    for i, (a, b) in enumerate(many):
        pair(s, a, b, 81, (b - a) // 2, (0xDC, 0xDC, 0xDC), SLOT, *looks[i % 11])
    for i in range(6):
        pair(s, 278 + 10 * i, 288 + 10 * i, 81, 5, (0xDC, 0xDC, 0xDC), SLOT, *looks[i])
    for name, c in (('EXPERIENCE_BAR', (0x80, 0xE0, 0x30)), ('BUBBLE_BAR', (0x4A, 0x9E, 0xF0))):
        s = new(name, 182, 60)
        for i in range(6):
            pair(s, 10 * i, 10 * i + 10, 182, 5, c, SLOT, *looks[i])
    s = new('MOUNT_JUMP_BAR', 179, 24)
    for x in (0, 101):
        for y in range(4):
            s.fill(x, y * 6, 77, 5, BLACK)
            s.fill(x + 1, y * 6 + 1, 75, 3, mix(GOLD, BLACK, 0.15 * y))
            for i in range(1, 7):
                s.fill(x + 11 * i, y * 6 + 1, 1, 3, BLACK)


# Bilder, die jedes Minecraft schon hat: Name bei Wynntils → Item-Bild
ITEMS = {
    'ECONOMY_LOG_ICON': 'emerald', 'GENERAL_LOG_ICON': 'book', 'HR_BANK_LOG_ICON': 'gold_ingot', 'OBJECTIVES_LOG_ICON': 'writable_book',
    'PUBLIC_BANK_LOG_ICON': 'iron_ingot', 'WARS_LOG_ICON': 'iron_sword', 'DISCOVERY_ICON': 'ender_eye', 'MINI_QUEST_ICON': 'paper',
    'QUEST_ICON': 'writable_book', 'STORYLINE_QUEST_ICON': 'enchanted_book', 'TIME_TRIAL': 'clock_00', 'WORLD_EVENT_ICON': 'nether_star',
    'CHAT_CONFIG_ICON': 'writable_book', 'COMBAT_CONFIG_ICON': 'iron_sword', 'COMMANDS_CONFIG_ICON': 'command_block_minecart',
    'DEBUG_CONFIG_ICON': 'redstone', 'EMBELLISHMENTS_CONFIG_ICON': 'nether_star', 'INVENTORY_CONFIG_ICON': 'bundle',
    'MAP_CONFIG_ICON': 'filled_map', 'TOOLTIPS_CONFIG_ICON': 'name_tag', 'TRADE_MARKET_CONFIG_ICON': 'emerald', 'UI_CONFIG_ICON': 'painting',
    'ACCESS_REWARD': 'trial_key', 'EMERALD_REWARD': 'emerald', 'ITEM_REWARD': 'diamond', 'XP_REWARD': 'experience_bottle',
    'ALCHEMISM_FILTER_ICON': 'potion', 'ARMOR_TOME_FILTER_ICON': 'enchanted_book', 'ARMOURING_FILTER_ICON': 'iron_helmet',
    'BOOTS_FILTER_ICON': 'iron_boots', 'BOW_FILTER_ICON': 'bow', 'CHESTPLATE_FILTER_ICON': 'iron_chestplate', 'COOKING_FILTER_ICON': 'cooked_beef',
    'DAGGER_FILTER_ICON': 'shears', 'EXPERTISE_TOME_FILTER_ICON': 'knowledge_book', 'FARMING_FILTER_ICON': 'wheat', 'FISHING_FILTER_ICON': 'cod',
    'GUILD_TOME_FILTER_ICON': 'written_book', 'HELMET_FILTER_ICON': 'iron_helmet', 'JEWELING_FILTER_ICON': 'gold_nugget',
    'LEGGINGS_FILTER_ICON': 'iron_leggings', 'LOOTRUN_TOME_FILTER_ICON': 'book', 'MARATHON_TOME_FILTER_ICON': 'book',
    'MINING_FILTER_ICON': 'iron_pickaxe', 'MYSTICISM_TOME_FILTER_ICON': 'enchanted_book', 'RELIK_FILTER_ICON': 'totem_of_undying',
    'SCRIBING_FILTER_ICON': 'paper', 'SPEAR_FILTER_ICON': 'iron_spear', 'TAILORING_FILTER_ICON': 'string', 'WAND_FILTER_ICON': 'stick',
    'WEAPONSMITHING_FILTER_ICON': 'iron_sword', 'WEAPON_TOME_FILTER_ICON': 'enchanted_book', 'WOODCUTTING_FILTER_ICON': 'iron_axe',
    'WOODWORKING_FILTER_ICON': 'bow', 'PRESET': 'paper', 'SAVED_PRESET': 'writable_book', 'BOAT_ICON': 'oak_boat', 'MAP': 'filled_map',
    'QUESTS_SCROLL_ICON': 'paper', 'SIGN_ICON': 'oak_sign', 'SIGN': 'oak_sign', 'TOOL': 'iron_axe', 'ALCHEMIST_STATION': 'brewing_stand',
    'ARMORING_STATION': 'diamond_chestplate', 'ARMOR_MERCHANT': 'iron_chestplate', 'BLACKSMITH': 'iron_axe', 'BOOTH_SHOP': 'chest_minecart',
    'CAVE': 'coal', 'CHEST_T1': 'iron_nugget', 'CHEST_T2': 'copper_ingot', 'CHEST_T3': 'gold_ingot', 'CHEST_T4': 'diamond',
    'COOKING_STATION': 'campfire', 'DIAMOND': 'diamond', 'DUNGEON_ENTRANCE': 'trial_key', 'DUNGEON_MERCHANT': 'bone',
    'DUNGEON_SCROLL_MERCHANT': 'map', 'EMERALD_MERCHANT': 'emerald', 'EXCHANGE_MERCHANT': 'amethyst_shard', 'FARMING': 'wheat',
    'FAST_TRAVEL': 'ender_pearl', 'FIREBALL': 'fire_charge', 'FISHING': 'cod', 'ITEM_IDENTIFIER': 'spyglass', 'JEWELING_STATION': 'diamond',
    'LIQUID_MERCHANT': 'glass_bottle', 'LOOTRUN_CAMP': 'campfire', 'MINING': 'iron_pickaxe', 'MOUNT_ENCLOSURE': 'saddle', 'MOUNT_MERCHANT': 'saddle',
    'PARTY_FINDER': 'spyglass', 'POTION_MERCHANT': 'potion', 'RAID_ENTRANCE': 'nether_star', 'SCRIBING_STATION': 'feather', 'SCROLL_MERCHANT': 'paper',
    'SEASKIPPER': 'oak_boat', 'SHRINE': 'echo_shard', 'TAILORING_STATION': 'leather_chestplate', 'TOOL_MERCHANT': 'iron_pickaxe',
    'TRADE_MARKET': 'gold_ingot', 'WEAPONSMITHING_STATION': 'iron_sword', 'WEAPON_MERCHANT': 'iron_sword', 'WOODCUTTING': 'iron_axe',
    'WOODWORKING_STATION': 'bow', 'LIQUID_EMERALD_ICON': 'experience_bottle', 'EMERALD_ICON': 'emerald', 'POTION_ICON': 'potion',
    'POWDER_ICON': 'blaze_powder', 'TOME_ICON': 'enchanted_book', 'SCROLL_ICON': 'paper', 'GEM_ICON': 'amethyst_shard', 'SWORD_ICON': 'iron_sword',
    'HELMET_ICON': 'iron_helmet', 'CHESTPLATE_ICON': 'iron_chestplate', 'LEGGINGS_ICON': 'iron_leggings', 'BOOTS_ICON': 'iron_boots',
    'SPELUNK': 'chest_minecart', 'TERRITORY_ITEM': 'filled_map', 'TERRITORY_ITEM_HQ': 'nether_star', 'TERRITORY_ITEM_ALERT': 'redstone',
    'TERRITORY_LOADOUT': 'writable_book', 'TERRITORY_MAP_MODE': 'filled_map',
}


def main():
    windows()
    parts()
    icons = {k for k in MADE if '_ICON' in k}
    before_symbols = set(MADE)
    symbols()
    badges()
    icons |= set(MADE) - before_symbols
    bars()
    double = set(MADE) & set(ITEMS)
    assert not double, double
    jar = os.path.join(os.environ['APPDATA'], '.minecraft', 'versions', '26.4', '26.4.jar')
    have = set(zipfile.ZipFile(jar).namelist())
    missing = sorted({v for v in ITEMS.values() if 'assets/minecraft/textures/item/%s.png' % v not in have})
    assert not missing, missing
    os.makedirs(OUT, exist_ok=True)
    for old in os.listdir(OUT):
        if old.endswith('.png') and old[:-4].upper() not in MADE:
            os.remove(os.path.join(OUT, old))
    for name, sheet in MADE.items():
        sheet.im.save(os.path.join(OUT, name.lower() + '.png'), optimize=True)
    with open(os.path.join(ASSETS, 'skin.json'), 'w', encoding='utf8', newline='\n') as f:
        json.dump({'own': sorted(MADE), 'icons': sorted(icons), 'items': dict(sorted(ITEMS.items()))}, f, indent=0)
        f.write('\n')
    print(len(MADE), 'eigene Bilder (', len(icons), 'Symbole),', len(ITEMS), 'Item-Bilder')
    if len(sys.argv) > 1:
        preview(sys.argv[1])


def preview(path):
    big = [(n, s.im) for n, s in MADE.items() if s.w * s.h > 3500 and n != 'BACKGROUND_SPLASH']
    small = [(n, s.im) for n, s in MADE.items() if s.w * s.h <= 3500]
    page = Image.new('RGB', (1680, 1900), (96, 116, 92))
    d = ImageDraw.Draw(page)
    y0 = 0
    for items, cw, ch, cols in ((big, 240, 172, 7), (small, 84, 62, 20)):
        for i, (n, im) in enumerate(items):
            x, y = i % cols * cw, y0 + i // cols * ch
            k = min((cw - 6) / im.width, (ch - 14) / im.height, 3)
            im = im.resize((max(1, int(im.width * k)), max(1, int(im.height * k))), Image.NEAREST)
            page.paste(im, (x + 2, y + 11), im)
            d.text((x + 2, y), n.lower()[:cw // 6], fill='white')
        y0 += -(-len(items) // cols) * ch
    page.crop((0, 0, 1680, y0)).save(path)


if __name__ == '__main__':
    main()
