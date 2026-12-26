"""Zeichnet die Klassen-Icons (16x16) und Rollen-Icons (9x9) der Mod als Pixel-Grafik.

Eigene Motive (Bogen, Speer, Stab, Dolche, Relik), keine Wynncraft-Texturen.
Aufruf: python -I tools/make_class_icons.py src/main/resources [Vorschau.png]   (braucht Pillow)
"""
import os
import sys

from PIL import Image, ImageDraw

OUT = (24, 14, 22, 255)          # Umriss
GOLD = (232, 184, 72, 255)
GOLD_L = (255, 226, 140, 255)
WOOD = (122, 78, 48, 255)
WOOD_L = (170, 116, 70, 255)
STEEL = (196, 204, 216, 255)
STEEL_L = (244, 248, 255, 255)
STRING = (236, 226, 200, 255)
RED = (196, 52, 60, 255)
JADE = (92, 214, 160, 255)
AZURE = (110, 170, 255, 255)
VIOLET = (178, 120, 255, 255)
WHITE = (255, 255, 255, 255)
LEAF = (110, 200, 90, 255)


def canvas(size):
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    return img, ImageDraw.Draw(img)


def outline(img):
    """1 px dunkler Rand um alles Gezeichnete: liest sich auf jedem Hintergrund."""
    w, h = img.size
    src = img.copy()
    px = src.load()
    out = img.load()
    for y in range(h):
        for x in range(w):
            if px[x, y][3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and px[nx, ny][3] and px[nx, ny] != OUT:
                    out[x, y] = OUT
                    break
    return img


def archer():
    img, d = canvas(16)
    d.arc((3, 1, 13, 14), 90, 270, fill=WOOD_L)          # Bogen (linke Hälfte einer Ellipse)
    d.arc((4, 1, 14, 14), 100, 260, fill=WOOD)
    d.line((8, 2, 8, 13), fill=STRING)                   # Sehne
    d.line((3, 8, 12, 8), fill=STEEL)                    # Pfeil
    d.polygon([(12, 6), (14, 8), (12, 10)], fill=STEEL_L)
    d.point([(2, 7), (2, 9), (3, 7), (3, 9)], fill=RED)  # Federn
    d.point([(4, 2), (4, 13)], fill=GOLD)                # Spitzen
    return outline(img)


def warrior():
    img, d = canvas(16)
    d.line((2, 14, 10, 6), fill=WOOD)
    d.line((3, 14, 10, 7), fill=WOOD_L)
    d.polygon([(10, 4), (14, 1), (12, 6)], fill=STEEL)   # Spitze
    d.line((11, 4, 13, 2), fill=STEEL_L)
    d.line((9, 5, 11, 7), fill=GOLD)                     # Zwinge
    d.point([(8, 8), (7, 9), (8, 10)], fill=RED)         # Quaste
    return outline(img)


def mage():
    img, d = canvas(16)
    d.line((2, 14, 9, 7), fill=WOOD)
    d.line((3, 14, 9, 8), fill=WOOD_L)
    d.line((8, 6, 10, 8), fill=GOLD)
    d.ellipse((9, 2, 14, 7), fill=VIOLET)                # Kugel
    d.ellipse((10, 3, 13, 6), fill=AZURE)
    d.point([(11, 3), (11, 4)], fill=WHITE)
    d.point([(6, 3), (14, 10), (5, 1)], fill=GOLD_L)     # Funken
    return outline(img)


def assassin():
    img, d = canvas(16)
    for flip in (False, True):
        blade = [(3, 3), (9, 9)] if not flip else [(12, 3), (6, 9)]
        d.line(blade[0] + blade[1], fill=STEEL)
        d.line((blade[0][0] + (1 if not flip else -1), blade[0][1]) + (blade[1][0], blade[1][1] - 1), fill=STEEL_L)
        guard = (8, 10, 10, 8) if not flip else (7, 8, 5, 10)
        d.line(guard, fill=GOLD)
        grip = (10, 10, 12, 12) if not flip else (5, 10, 3, 12)
        d.line(grip, fill=WOOD)
        d.point([(13, 13) if not flip else (2, 13)], fill=RED)
    return outline(img)


def shaman():
    img, d = canvas(16)
    d.line((7, 6, 7, 14), fill=WOOD)
    d.line((8, 6, 8, 14), fill=WOOD_L)
    d.ellipse((4, 1, 11, 8), outline=GOLD)               # Ring
    d.ellipse((5, 2, 10, 7), outline=GOLD_L)
    d.rectangle((7, 4, 8, 5), fill=JADE)                 # Stein
    d.line((3, 6, 3, 10), fill=RED)                      # Federn
    d.line((12, 6, 12, 10), fill=LEAF)
    return outline(img)


def role(name):
    img, d = canvas(9)
    if name == 'tank':
        d.polygon([(1, 1), (7, 1), (7, 4), (4, 7), (1, 4)], fill=STEEL)
        d.line((4, 1, 4, 6), fill=GOLD)
    elif name == 'heal':
        d.rectangle((3, 1, 5, 7), fill=JADE)
        d.rectangle((1, 3, 7, 5), fill=JADE)
        d.point([(4, 2)], fill=WHITE)
    elif name == 'spam':
        d.line((4, 0, 4, 8), fill=AZURE)
        d.line((0, 4, 8, 4), fill=AZURE)
        d.line((2, 2, 6, 6), fill=VIOLET)
        d.line((2, 6, 6, 2), fill=VIOLET)
        d.point([(4, 4)], fill=WHITE)
    elif name == 'melee':
        d.line((1, 7, 7, 1), fill=STEEL)
        d.line((2, 4, 4, 6), fill=GOLD)
        d.point([(1, 7)], fill=WOOD)
    elif name == 'burst':
        d.polygon([(5, 0), (1, 5), (4, 5), (3, 8), (7, 3), (4, 3)], fill=GOLD_L)
    elif name == 'farm':
        d.ellipse((1, 1, 7, 7), fill=GOLD)
        d.ellipse((2, 2, 6, 6), fill=GOLD_L)
        d.line((4, 2, 4, 6), fill=GOLD)
    elif name == 'move':
        d.polygon([(1, 6), (4, 1), (8, 1), (5, 4), (7, 4), (2, 8)], fill=STRING)
    elif name == 'allround':
        d.polygon([(4, 0), (8, 4), (4, 8), (0, 4)], fill=GOLD)
        d.polygon([(4, 2), (6, 4), (4, 6), (2, 4)], fill=GOLD_L)
    else:  # dps
        d.ellipse((0, 0, 8, 8), outline=RED)
        d.ellipse((2, 2, 6, 6), outline=RED)
        d.point([(4, 4)], fill=WHITE)
    return outline(img)


CLASSES = {'archer': archer, 'warrior': warrior, 'mage': mage, 'assassin': assassin, 'shaman': shaman}
ROLES = ['tank', 'heal', 'spam', 'melee', 'burst', 'farm', 'move', 'allround', 'dps']


def main():
    res = sys.argv[1]
    folder = os.path.join(res, 'assets', 'wynnpfad', 'textures', 'gui')
    os.makedirs(folder, exist_ok=True)
    images = []
    for name, draw in CLASSES.items():
        img = draw()
        img.save(os.path.join(folder, f'class_{name}.png'))
        images.append(img)
    for name in ROLES:
        img = role(name)
        img.save(os.path.join(folder, f'role_{name}.png'))
        images.append(img)
    if len(sys.argv) > 2:
        scale = 8
        sheet = Image.new('RGBA', (len(images) * 18 * scale, 18 * scale), (30, 20, 36, 255))
        for i, img in enumerate(images):
            big = img.resize((img.width * scale, img.height * scale), Image.NEAREST)
            sheet.paste(big, (i * 18 * scale + scale, scale), big)
        sheet.save(sys.argv[2])
    print('Icons', len(images))


if __name__ == '__main__':
    main()
