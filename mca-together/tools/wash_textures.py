"""Pajamas, swimwear (both in the layout of a 64x64 skin) and the wooden bath. Usage: python3 wash_textures.py <textures folder>"""
import os
import random
import sys
from PIL import Image

OUT = sys.argv[1]
random.seed(5)
LIMBS = {"right_arm": (40, 16), "left_arm": (32, 48), "right_leg": (0, 16), "left_leg": (16, 48)}


def shade(color, by):
    return tuple(max(0, min(255, int(c * by))) for c in color[:3]) + (255,)


def save(image, name):
    path = os.path.join(OUT, name)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    image.save(path)


def paint(image, x0, y0, wide, high, pattern):
    for y in range(high):
        for x in range(wide):
            edge = 0.9 if y == high - 1 else 1
            image.putpixel((x0 + x, y0 + y), shade(pattern(x, y), edge * random.uniform(0.96, 1.03)))


def body(image, pattern):
    paint(image, 20, 16, 16, 4, pattern)
    paint(image, 16, 20, 24, 12, pattern)


def limb(image, name, pattern, rows):
    x, y = LIMBS[name]
    paint(image, x + 4, y, 4, 4, pattern)
    paint(image, x, y + 4, 16, rows, pattern)


def pajamas(name, cloth, second, kind):
    def pattern(x, y):
        if kind == "stripes":
            return second if x % 4 == 1 else cloth
        if kind == "dots":
            return second if (x % 4 == 1 and y % 4 == 1) or (x % 4 == 3 and y % 4 == 3) else cloth
        if kind == "checks":
            return second if (x // 2 + y // 2) % 2 else cloth
        return second if (x % 6, y % 5) in ((1, 1), (2, 1), (1, 2), (4, 3)) else cloth

    image = Image.new("RGBA", (64, 64))
    body(image, pattern)
    for arm in ("right_arm", "left_arm"):
        limb(image, arm, pattern, 11)
    for leg in ("right_leg", "left_leg"):
        limb(image, leg, pattern, 11)
        x, y = LIMBS[leg]
        for i in range(16):
            image.putpixel((x + i, y + 14), shade(second, 0.85))
    for arm in ("right_arm", "left_arm"):
        x, y = LIMBS[arm]
        for i in range(16):
            image.putpixel((x + i, y + 14), shade(second, 0.85))
    # Collar, buttons, a pocket and the hem of the shirt.
    for x in range(20, 28):
        image.putpixel((x, 20), shade(second, 0.85))
    for x in (22, 25):
        image.putpixel((x, 21), shade(second, 0.85))
    for y in (22, 24, 26, 28):
        image.putpixel((23, y), (250, 246, 232, 255))
    for x, y in ((25, 23), (26, 23), (25, 24), (26, 24)):
        image.putpixel((x, y), shade(second, 0.95))
    for x in range(16, 40):
        image.putpixel((x, 30), shade(cloth, 0.72))
    save(image, f"entity/wear/pajamas_{name}.png")


def swimwear(name, cloth, second, woman):
    """A shirt with short sleeves, and a skirt with shorts or shorts to the knees."""
    def shirt(x, y):
        return second if y in (4, 5) and not woman or woman and (x + 2 * (y % 4 // 2)) % 4 == 0 and y % 4 == 1 else cloth

    def shorts(x, y):
        return second if x % 8 == 0 and not woman or y == 6 and woman else shade(cloth, 0.8 if woman else 0.7)

    image = Image.new("RGBA", (64, 64))
    body(image, shirt)
    for arm in ("right_arm", "left_arm"):
        limb(image, arm, lambda x, y: second if y == 4 else cloth, 5)
    for leg in ("right_leg", "left_leg"):
        limb(image, leg, shorts, 7)
    for x in range(16, 40):
        image.putpixel((x, 29), shade(second, 0.9))
        image.putpixel((x, 30), shade(cloth, 0.75))
        image.putpixel((x, 31), shade(cloth, 0.7))
    for x in range(20, 28):
        image.putpixel((x, 20), shade(second, 0.95))
    save(image, f"entity/wear/swim_{'woman' if woman else 'man'}_{name}.png")


pajamas("0", (122, 158, 205), (226, 234, 244), "stripes")
pajamas("1", (226, 160, 176), (250, 232, 236), "dots")
pajamas("2", (126, 168, 128), (206, 224, 196), "checks")
pajamas("3", (72, 78, 130), (238, 218, 138), "stars")
swimwear("0", (36, 92, 150), (236, 240, 244), True)
swimwear("1", (176, 58, 74), (246, 226, 216), True)
swimwear("2", (40, 130, 118), (236, 220, 150), True)
swimwear("0", (38, 62, 112), (232, 150, 60), False)
swimwear("1", (52, 112, 84), (232, 232, 214), False)
swimwear("2", (98, 44, 52), (222, 196, 140), False)

# The tub: upright boards with two iron bands.
side = Image.new("RGBA", (16, 16))
for x in range(16):
    board = [0.95, 1.05, 0.9, 1.0][x // 4]
    for y in range(16):
        color = shade((150, 108, 66), board * (0.72 if x % 4 == 3 else 1) * random.uniform(0.93, 1.05))
        if y in (6, 7, 13, 14):
            color = shade((126, 130, 138), (1.12 if y in (6, 13) else 0.85) * random.uniform(0.96, 1.04))
        side.putpixel((x, y), color)
save(side, "block/bath_side.png")
inside = Image.new("RGBA", (16, 16))
for x in range(16):
    for y in range(16):
        inside.putpixel((x, y), shade((184, 142, 94), (0.8 if x % 4 == 3 else 1) * random.uniform(0.95, 1.04)))
save(inside, "block/bath_inside.png")
# Heaps of foam on the water.
foam = Image.new("RGBA", (16, 16))
for cx, cy, r in ((3, 4, 2.6), (6, 6, 2.2), (12, 3, 2.1), (11, 11, 3.2), (14, 9, 1.8), (4, 13, 2.0)):
    for x in range(16):
        for y in range(16):
            far = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if far < r + random.uniform(-0.5, 0.3):
                foam.putpixel((x, y), shade((246, 250, 255), random.uniform(0.92, 1.0)))
save(foam, "block/bath_foam.png")
