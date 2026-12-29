#!/usr/bin/env python3
"""Draws textures/gui/pieces.png: chess pieces in ivory and obsidian, cross, circle and stones. Needs pillow."""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/enderguardian/textures/gui/pieces.png"
# left halves, mirrored; the knight is drawn completely
PAWN = """
........ ........ ........ .......# ......## .....### .....### ......## .....### ......## ......## .....### ....#### ...##### ...##### ........"""
BISHOP = """
........ .......# .......# ......## .....### ....###o ....##oo ....###o .....### ......## .....### ......## .....### ...##### ..###### ........"""
ROOK = """
........ ........ ...##.## ...##.## ...##### ...##### ....#### .....### .....### .....### .....### ....#### ...##### ..###### ..###### ........"""
QUEEN = """
........ .......# .......# .#....## .##...## .##.#.## ..####.# ..###### ...##### ...##### ....#### ....#### ...##### ..###### ..###### ........"""
KING = """
.......# ......## .......# .......# ..##..## .####### .####### .####### ..###### ...##### ....#### ....#### ...##### ..###### ..###### ........"""
KNIGHT = """
................ ......#.#....... ......####...... .....######..... ....###o####.... ...##########... ..###########... ..####.######... ...#..#######...
.....#######.... ....#######..... ....######...... ....#######..... ...#########.... ..###########... ................"""
CROSS = """
................ .##..........##. .###........###. ..###......###.. ...###....###... ....###..###.... .....######..... ......####......
......####...... .....######..... ....###..###.... ...###....###... ..###......###.. .###........###. .##..........##. ................"""


def rows(art):
    lines = art.split()
    lines = [line + line[::-1] if len(line) == 8 else line for line in lines]
    assert len(lines) == 16 and all(len(line) == 16 for line in lines), art
    return lines


def tile(image, column, row, lines, light, middle, dark, edge):
    solid = lambda x, y: 0 <= x < 16 and 0 <= y < 16 and lines[y][x] != "."
    for y in range(16):
        for x in range(16):
            if lines[y][x] == "o":
                c = edge
            elif solid(x, y):
                c = light if not solid(x - 1, y) or not solid(x, y - 1) else dark if not solid(x + 1, y) or not solid(x, y + 1) else middle
            elif any(solid(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                c = edge
            else:
                continue
            image.putpixel((column * 16 + x, row * 16 + y), (*c, 255))


def disc(inner=0.0, radius=6.6):
    return ["".join("#" if inner <= ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5 <= radius else "." for x in range(16)) for y in range(16)]


image = Image.new("RGBA", (96, 48))
for i, art in enumerate((PAWN, KNIGHT, BISHOP, ROOK, QUEEN, KING)):
    tile(image, i, 0, rows(art), (255, 250, 232), (236, 220, 184), (190, 160, 116), (70, 46, 40))
    tile(image, i, 1, rows(art), (150, 104, 206), (58, 36, 86), (34, 20, 52), (12, 6, 20))
GOLD, VIOLET = ((255, 226, 140), (226, 184, 90), (160, 112, 44), (60, 36, 20)), ((222, 160, 255), (170, 90, 230), (104, 46, 160), (30, 12, 50))
tile(image, 0, 2, rows(CROSS), *GOLD)
tile(image, 1, 2, disc(4.2), *VIOLET)
tile(image, 2, 2, disc(), *GOLD)
tile(image, 3, 2, disc(), *VIOLET)
tile(image, 4, 2, disc(), (8, 4, 14), (14, 8, 24), (22, 12, 36), (30, 16, 46))
tile(image, 5, 2, disc(), (110, 90, 60), (92, 72, 44), (70, 52, 30), (40, 26, 20))
OUT.parent.mkdir(parents=True, exist_ok=True)
image.save(OUT, optimize=True)
