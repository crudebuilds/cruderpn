#!/usr/bin/env python3
"""Draws the banner for Google Play: an oil field in the style of the icon of CrudeBuilds, with drums as the stack. Needs Pillow."""

from pathlib import Path

from PIL import Image

TO = Path(__file__).parent.parent / "fastlane/metadata/android/en-US/images/featureGraphic.png"

COLOURS = {
    "plum": (68, 34, 102), "violet": (119, 34, 102), "rose": (170, 51, 85), "red": (221, 68, 51), "orange": (238, 119, 34),
    "amber": (255, 170, 51), "yellow": (255, 221, 102), "cream": (255, 255, 204), "black": (17, 17, 17), "coal": (51, 34, 34),
    "brown": (102, 51, 17), "wood": (170, 102, 34), "sand": (187, 119, 51), "steel": (153, 170, 204), "dusk": (102, 34, 68),
    "blue": (48, 76, 220), "deep": (28, 42, 120),
}

# The field has dots of 8 pixels. The words are written over it in dots of 4.
WIDTH, HEIGHT = 128, 63
GROUND = 50
TOWER = 96

PLUME = """
......####.########.###.....
....####################....
..#####################.###.
.####.#################.####
####.##.##############.##.##
###..##..############..##..#
##..##....##########...##..#
##..#..#...########..#..#...
#...#.......######......#..#
#......#....#####....#......
...#........####........#..#
.#......#...####...#........
............####............
....#.......####......#....#
............####............
.#.........#####.......#....
............####............""".split()

LETTERS = {
    "C": ".###. #...# #.... #.... #.... #...# .###.", "R": "####. #...# #...# ####. #.#.. #..#. #...#",
    "P": "####. #...# #...# ####. #.... #.... #....", "N": "#...# ##..# ##..# #.#.# #..## #..## #...#",
    "T": "##### ..#.. ..#.. ..#.. ..#.. ..#.. ..#..", "a": "..... ..... .###. ....# .#### #...# .####",
    "c": "..... ..... .###. #.... #.... #...# .###.", "d": "....# ....# .##.# #..## #...# #...# .####",
    "e": "..... ..... .###. #...# ##### #.... .###.", "h": "#.... #.... #.##. ##..# #...# #...# #...#",
    "i": "..#.. ..... .##.. ..#.. ..#.. ..#.. .###.", "k": "#.... #.... #..#. #.#.. ##... #.#.. #..#.",
    "l": ".##.. ..#.. ..#.. ..#.. ..#.. ..#.. .###.", "o": "..... ..... .###. #...# #...# #...# .###.",
    "p": "..... ..... ####. #...# ####. #.... #....", "r": "..... ..... #.##. ##..# #.... #.... #....",
    "s": "..... ..... .#### #.... .###. ....# ####.", "t": ".#... .#... ###.. .#... .#... .#..# ..##.",
    "u": "..... ..... #...# #...# #...# #..## .##.#", "w": "..... ..... #...# #...# #.#.# #.#.# .#.#.",
    "2": ".###. #...# ....# ..##. .#... #.... #####", "3": "####. ....# ....# .###. ....# ....# ####.",
    "4": "...#. ..##. .#.#. #..#. ##### ...#. ...#.", "/": "....# ....# ...#. ..#.. .#... #.... #....",
    "√": "....### ....#.. ....#.. #..#... .#.#... .#.#... ..#....", " ": "..... " * 7,
}

field = Image.new("RGB", (WIDTH, HEIGHT))


def box(x0, y0, x1, y1, colour):
    field.paste(COLOURS[colour], (x0, y0, x1 + 1, y1 + 1))


def dot(x, y, colour):
    box(x, y, x, y, colour)


def sky():
    """Bands of colour, each with a row of dots where it meets the next, and the sun."""
    bands = [("plum", 0), ("violet", 9), ("rose", 18), ("red", 26), ("orange", 33), ("amber", 41), ("sand", GROUND), ("brown", 54), ("coal", 60)]
    for i, (colour, y) in enumerate(bands):
        box(0, y, WIDTH - 1, HEIGHT - 1, colour)
        for x in range(1, WIDTH, 2):
            if i and y != GROUND:
                dot(x, y, bands[i - 1][0])
    for y in range(GROUND):
        for x in range(WIDTH):
            far = ((x - TOWER + .5) ** 2 + (y - 41) ** 2) ** .5
            if far < 17 and y not in (44, 48):
                dot(x, y, "cream" if far < 11 else "yellow")


def horizon():
    for middle, top, wide in ((62, 36, 5), (121, 30, 5), (49, 41, 3)):
        for y in range(top, GROUND):
            half = 1 + wide * (y - top) / (GROUND - 1 - top)
            left, right = round(middle - half), round(middle + half)
            if (y - top) % 6 == 0:
                box(left, y, right, y, "dusk")
            dot(left, y, "dusk")
            dot(right, y, "dusk")
        box(middle - 2, top - 1, middle + 2, top - 1, "dusk")
    box(70, 46, 75, GROUND - 1, "dusk")
    box(72, 43, 72, 46, "dusk")
    box(109, 47, 113, GROUND - 1, "dusk")


def tower():
    left = TOWER - 32
    top, base = 20, 56

    def half(y):
        return 5 + 9 * (y - top) / (base - top)

    levels = [top, 30, 42, base]
    for a, b in zip(levels, levels[1:]):
        for y in range(a, b + 1):
            x = round(-half(a) + (half(a) + half(b)) * (y - a) / (b - a))
            box(left + 31 + x, y, left + 32 + x, y, "black")
            box(left + 31 - x, y, left + 32 - x, y, "black")
    for y in levels[1:-1]:
        box(left + round(31 - half(y)), y, left + round(32 + half(y)), y + 1, "black")
    for y in range(top, base + 1):
        x = round(31 - half(y))
        box(left + x - 1, y, left + x + 1, y, "black")
        box(left + 62 - x, y, left + 64 - x, y, "black")
        dot(left + x - 1, y, "wood")
    for x0, y0, x1, y1 in ((23, 17, 40, 20), (11, base, 52, 59)):
        box(left + x0, y0, left + x1, y1, "black")
        box(left + x0, y0, left + x1, y0, "wood")
    for y, row in enumerate(PLUME):
        for x, c in enumerate(row):
            if c == "#":
                dot(left + 18 + x, y, "black")
    for x, y in ((24, 0), (25, 0), (26, 0), (22, 1), (23, 1), (20, 2), (21, 2), (19, 3), (18, 4), (18, 5), (29, 0), (30, 0), (31, 0),
                 (38, 0), (39, 0), (42, 2), (43, 2), (44, 3), (29, 3), (28, 4)):
        dot(left + x, y, "steel")
    box(left + 30, 5, left + 30, 16, "steel")
    for x, y in ((14, 13), (16, 20), (12, 24), (48, 12), (46, 20), (51, 25), (20, 24)):
        box(left + x, y, left + x, y + 1, "black")


def drum(x, y):
    box(x, y, x + 19, y + 8, "blue")
    box(x + 17, y, x + 19, y + 8, "deep")
    box(x, y + 8, x + 19, y + 8, "deep")
    box(x, y, x, y + 7, "steel")
    box(x, y, x + 19, y, "steel")
    for edge in (y, y + 8):
        dot(x - 1, edge, "black")
        dot(x + 20, edge, "black")


def write(picture, text, x, y, size=1, bold=0, shade=None):
    for colour, off in ((shade, size // 2 + 1), ("cream", 0)):
        at = x
        for letter in text:
            rows = LETTERS[letter].split()
            for j, row in enumerate(rows):
                for i, c in enumerate(row):
                    if c == "#" and colour:
                        x0, y0 = at + i * size + off, y + j * size + off
                        picture.paste(COLOURS[colour], (x0, y0, x0 + size + bold, y0 + size))
            at += (len(rows[0]) + 1) * size + bold


sky()
horizon()
tower()
# The one on top is being swiped off the stack.
box(8, 60, 32, 60, "black")
drums = (("3/4", 22, 33), ("2√2", 9, 42), ("42", 9, 51))
for _, x, y in drums:
    drum(x, y)
for x0, x1, y in ((12, 19, 35), (8, 19, 37), (14, 19, 39)):
    box(x0, y, x1, y, "cream")

picture = field.resize((WIDTH * 2, HEIGHT * 2), Image.NEAREST).crop((0, 0, 256, 125))
for text, x, y in drums:
    width = sum(len(LETTERS[c].split()[0]) + 2 for c in text) - 1
    write(picture, text, 2 * x + 17 - width // 2, 2 * y + 5, bold=1)
write(picture, "CrudeRPN", 17, 11, size=3, shade="black")
write(picture, "The RPN calculator", 18, 39, bold=1, shade="black")
write(picture, "with stack swipe", 18, 50, bold=1, shade="black")
picture.resize((1024, 500), Image.NEAREST).save(TO)
