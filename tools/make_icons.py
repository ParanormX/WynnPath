"""Zeichnet die Pixel-Grafiken der Mod (Knopf im Inventar und Mod-Icon).

Aufruf: python make_icons.py <resources-Ordner> <Vorschau.png>   (braucht Pillow)
"""
import os
import sys

from PIL import Image

COLORS = {
    '.': (0, 0, 0, 0),
    'o': (74, 51, 46, 255),     # Umriss
    'w': (139, 98, 70, 255),    # Holz
    'W': (176, 130, 92, 255),   # Holz hell
    'p': (243, 228, 190, 255),  # Pergament
    'P': (222, 198, 152, 255),  # Pergament Schatten
    'r': (168, 50, 36, 255),    # roter Weg
    'g': (232, 184, 48, 255),   # Gold
    'G': (255, 224, 110, 255),  # Gold hell
    'k': (74, 51, 46, 255),     # Umriss im Motiv
}

# Holzkachel mit Pergament: darauf ein gestrichelter Weg zu einem goldenen Stern
BUTTON = [
    '..oooooooooooooooooooo..',
    '.oWWWWWWWWWWWWWWWWWWWWo.',
    'oWwwwwwwwwwwwwwwwwwwwwwo',
    'oWwooooooooooooooooooowo',
    'oWwoppppppppppppopppPowo',
    'oWwopppppppppppogoppPowo',
    'oWwopppppppppppoGoppPowo',
    'oWwoppppppppooogGgooPowo',
    'oWwopppppppoggGGGGGgoowo',
    'oWwoppppppppoogGGGgoPowo',
    'oWwopppppppppogGGGgoPowo',
    'oWwopppppprrpogooogoPowo',
    'oWwoppppprppppopppoPPowo',
    'oWwoppppprppppppppppPowo',
    'oWwopppppprrppppppppPowo',
    'oWwopppppppprrpppppPPowo',
    'oWwoppppppppprppppppPowo',
    'oWwoppprrrrprpppppppPowo',
    'oWwoprrppppppppppppPPowo',
    'oWworrppppppppppppPPPowo',
    'oWwoPPPPPPPPPPPPPPPPPowo',
    'oWwooooooooooooooooooowo',
    '.owwwwwwwwwwwwwwwwwwwwo.',
    '..oooooooooooooooooooo..',
]


def draw(rows, colors):
    assert len({len(r) for r in rows}) == 1, [len(r) for r in rows]
    img = Image.new('RGBA', (len(rows[0]), len(rows)))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            img.putpixel((x, y), colors[c])
    return img


def waystar(size=17):
    mid = size // 2
    reach = mid - 1
    inside = {(x, y) for x in range(size) for y in range(size)
              if abs(x - mid) ** 0.6 + abs(y - mid) ** 0.6 <= reach ** 0.6 + 0.35}
    edge = {(x + dx, y + dy) for x, y in inside for dx in (-1, 0, 1) for dy in (-1, 0, 1)} - inside
    img = Image.new('RGBA', (size, size))
    for x, y in edge:
        if 0 <= x < size and 0 <= y < size:
            img.putpixel((x, y), (40, 24, 16, 255))
    for x, y in inside:
        d = abs(x - mid) + abs(y - mid)
        if d <= 2:
            color = (255, 130, 100, 255) if (x < mid or y < mid) and d > 0 else (196, 48, 40, 255)
        else:
            color = COLORS['G'] if x + y < 2 * mid else COLORS['g']
        img.putpixel((x, y), color)
    return img


def main():
    res, preview = sys.argv[1], sys.argv[2]
    gui = os.path.join(res, 'assets', 'wynnpfad', 'textures', 'gui')
    os.makedirs(gui, exist_ok=True)
    rows = [''.join('k' if c == 'o' and 3 < x < 20 and 3 < y < 20 else c for x, c in enumerate(r))
            for y, r in enumerate(BUTTON)]
    button = draw(rows, COLORS)
    hover = draw(rows, dict(COLORS, o=(255, 240, 180, 255), w=(176, 130, 92, 255), W=(214, 170, 120, 255)))
    button.save(os.path.join(gui, 'button.png'))
    hover.save(os.path.join(gui, 'button_hover.png'))
    waystar().save(os.path.join(gui, 'waypoint.png'))
    button.resize((96, 96), Image.NEAREST).save(os.path.join(res, 'assets', 'wynnpfad', 'icon.png'))
    sheet = Image.new('RGBA', (460, 224), (110, 100, 90, 255))
    for i, im in enumerate((button, hover)):
        big = im.resize((192, 192), Image.NEAREST)
        sheet.paste(big, (24 + i * 220, 16), big)
    sheet.save(preview)


if __name__ == '__main__':
    main()
