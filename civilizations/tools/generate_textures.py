#!/usr/bin/env python3
"""Draws all textures of Civilizations:  python3 tools/generate_textures.py  (numpy, Pillow)"""
from pathlib import Path

import numpy as np
from PIL import Image

RES = Path(__file__).resolve().parent.parent / "src/main/resources"
TEX = RES / "assets/civilizations/textures"
GOLD, GOLD_D, GOLD_L = (232, 179, 60), (166, 112, 28), (255, 232, 140)


class Art:
    def __init__(self, w, h, seed=0):
        self.a = np.zeros((h, w, 4), float)
        self.r = np.random.default_rng(seed)

    def rect(self, x, y, w, h, color, noise=0, alpha=255):
        if w <= 0 or h <= 0:
            return
        n = self.r.normal(0, noise, (h, w, 1)) if noise else 0
        self.a[y:y + h, x:x + w, :3] = np.clip(np.array(color, float) + n, 0, 255)
        self.a[y:y + h, x:x + w, 3] = alpha

    def dots(self, points, color):
        for x, y in points:
            self.a[y, x] = (*color, 255)

    def rows(self, x, y, rows, palette):
        for j, row in enumerate(rows):
            for i, c in enumerate(row):
                if c in palette:
                    self.a[y + j, x + i] = (*palette[c], 255)

    def save(self, name):
        path = TEX / f"{name}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(self.a.astype(np.uint8), "RGBA").save(path, optimize=True)


def shade(c, f):
    return tuple(max(0, min(255, v * f)) for v in c)


class Box:
    """The faces of a model box in its texture."""

    def __init__(self, art, u, v, w, h, d):
        self.art = art
        self.f = dict(top=(u + d, v, w, d), bottom=(u + d + w, v, w, d), right=(u, v + d, d, h), front=(u + d, v + d, w, h),
                      left=(u + d + w, v + d, d, h), back=(u + 2 * d + w, v + d, w, h))

    def face(self, name, color, x=0, y=0, w=None, h=None, noise=6):
        u, v, fw, fh = self.f[name]
        self.art.rect(u + x, v + y, min(w or fw, fw - x), min(h or fh, fh - y), color, noise)

    def around(self, color, y, h=1, noise=6):
        for name in ("right", "front", "left", "back"):
            self.face(name, color, 0, y, None, h, noise)

    def px(self, name, points, color):
        u, v, _, _ = self.f[name]
        self.art.dots([(u + x, v + y) for x, y in points], color)


# ---- Piglins ---------------------------------------------------------------------------------------------------------

def piglin(seed):
    a = Art(64, 64, seed)
    return a, dict(head=Box(a, 0, 0, 10, 8, 8), body=Box(a, 16, 16, 8, 12, 4), rarm=Box(a, 40, 16, 4, 12, 4),
                   larm=Box(a, 32, 48, 4, 12, 4), rleg=Box(a, 0, 16, 4, 12, 4), lleg=Box(a, 16, 48, 4, 12, 4),
                   lear=Box(a, 51, 6, 1, 5, 4), rear=Box(a, 39, 6, 1, 5, 4))


def arms(b):
    return b["rarm"], b["larm"]


def legs(b):
    return b["rleg"], b["lleg"]


def piglins():
    hair, hair_d = (92, 42, 26), (66, 28, 18)
    a, b = piglin(1)  # female: braided hair, earrings, a dress with golden seams
    h = b["head"]
    h.face("top", hair, noise=9)
    h.face("back", hair, 0, 0, 10, 6, 9)
    h.face("right", hair, 3, 0, 5, 3, 9)
    h.face("left", hair, 0, 0, 5, 3, 9)
    h.around(hair_d, 0)
    h.px("front", [(0, 1), (1, 1), (8, 1), (9, 1), (0, 2), (9, 2)], hair)
    h.px("back", [(2, y) for y in range(1, 8)] + [(7, y) for y in range(1, 8)], hair_d)
    h.px("back", [(2, 6), (7, 6)], GOLD)
    for ear in ("lear", "rear"):
        for face in ("left", "right"):
            b[ear].px(face, [(1, 4), (2, 4)], GOLD)
            b[ear].px(face, [(1, 3)], GOLD_L)
    body = b["body"]
    body.around((128, 38, 52), 6, 6)
    body.around(GOLD_D, 6)
    body.px("front", [(x, 7 + x % 2) for x in range(8)], GOLD)
    body.px("front", [(1, 0), (2, 1), (3, 2), (4, 2), (5, 1), (6, 0)], GOLD)
    body.px("front", [(3, 3), (4, 3)], (90, 220, 190))
    for leg in legs(b):
        leg.around((128, 38, 52), 0, 6)
        leg.around((104, 28, 42), 5)
        leg.around(GOLD_D, 6, 1, 3)
    for arm in arms(b):
        arm.around(GOLD, 9, 1, 8)
    a.save("entity/piglin/female")

    a, b = piglin(2)  # male: shoulder leather, belt, bristles and a scar
    h = b["head"]
    h.face("top", (58, 34, 24), 4, 0, 2, 8)
    h.face("back", (58, 34, 24), 4, 0, 2, 4)
    h.px("front", [(1, 2), (2, 1), (2, 2), (2, 5)], (150, 62, 44))
    h.px("front", [(1, 3), (2, 3), (7, 3), (8, 3)], (74, 38, 24))
    body = b["body"]
    body.around((60, 42, 30), 8, 2)
    body.px("front", [(3, 8), (4, 8), (3, 9), (4, 9)], GOLD)
    for i in range(8):
        body.px("front", [(i, min(7, i))], (78, 52, 34))
        body.px("back", [(7 - i, min(7, i))], (78, 52, 34))
    for arm in arms(b):
        arm.face("top", (86, 58, 38))
        arm.around((86, 58, 38), 0, 3)
        arm.around(GOLD_D, 3)
        arm.around((70, 48, 34), 8, 2)
    a.save("entity/piglin/male")

    a, b = piglin(3)  # warrior: war paint and spiked bracers
    b["head"].px("front", [(1, 4), (1, 5), (1, 6), (8, 4), (8, 5), (8, 6), (4, 0), (5, 0), (4, 1), (5, 1)], (176, 24, 24))
    b["body"].px("front", [(1, 2), (2, 3), (3, 4), (4, 4), (5, 3), (6, 2), (1, 5), (6, 5)], (176, 24, 24))
    for arm in arms(b):
        arm.around((44, 40, 44), 7, 3)
        arm.px("front", [(0, 7), (2, 8), (3, 9)], GOLD)
        arm.px("right", [(1, 8), (3, 7)], GOLD)
        arm.px("left", [(1, 8), (3, 7)], GOLD)
    a.save("entity/piglin/warrior")

    a, b = piglin(4)  # guard: blackstone tabard with a golden bar
    black = (46, 42, 52)
    b["body"].face("front", black, 1, 1, 6, 10)
    b["body"].face("back", black, 1, 1, 6, 10)
    b["body"].face("front", GOLD, 3, 2, 2, 7)
    b["body"].face("front", GOLD_L, 2, 4, 4, 1)
    for arm in arms(b):
        arm.face("top", GOLD_D)
        arm.around(black, 0, 4)
        arm.around(GOLD, 4)
    a.save("entity/piglin/guard")

    a, b = piglin(5)  # merchant: purple vest, coins, monocle chain
    vest = (86, 46, 112)
    for face in ("back", "right", "left"):
        b["body"].face(face, vest, 0, 0, None, 9)
    b["body"].face("front", vest, 0, 0, 3, 9)
    b["body"].face("front", vest, 5, 0, 3, 9)
    b["body"].px("front", [(2, 2), (2, 5), (5, 2), (5, 5)], GOLD_L)
    b["body"].px("left", [(0, 9), (1, 9), (0, 10), (1, 10)], (120, 84, 50))
    b["body"].px("left", [(1, 9)], GOLD)
    b["head"].around(GOLD_D, 0)
    for arm in arms(b):
        arm.around(vest, 0, 4)
        arm.around(GOLD, 4)
    a.save("entity/piglin/merchant")

    a, b = piglin(6)  # blacksmith: scorched apron and soot
    apron = (70, 56, 50)
    b["body"].face("front", apron, 1, 2, 6, 10, 9)
    b["body"].px("front", [(1, 0), (6, 0), (1, 1), (6, 1)], (48, 38, 34))
    b["body"].px("front", [(4, 6), (5, 6), (4, 7)], (160, 160, 168))
    b["body"].around((48, 38, 34), 6)
    for leg in legs(b):
        leg.face("front", apron, 0, 0, 4, 4, 9)
    b["head"].px("front", [(0, 6), (1, 7), (9, 5), (8, 7), (2, 1), (7, 2)], (62, 50, 48))
    for arm in arms(b):
        arm.around((58, 46, 42), 8, 4, 10)
    a.save("entity/piglin/blacksmith")

    a, b = piglin(7)  # miner: head band with a glowstone lamp, dusty vest
    dust = (112, 96, 88)
    b["head"].around((74, 58, 48), 0, 2)
    b["head"].px("front", [(4, 0), (5, 0), (4, 1), (5, 1)], (255, 224, 128))
    for face in ("front", "back", "right", "left"):
        b["body"].face(face, dust, 0, 0, None, 6, 10)
    b["body"].face("front", (222, 214, 206), 3, 1, 1, 1)
    b["body"].face("front", (74, 58, 48), 3, 2, 2, 4)
    for leg in legs(b):
        leg.around((90, 78, 74), 8, 2, 10)
    a.save("entity/piglin/miner")

    a, b = piglin(8)  # hunter: hoglin fur and warped green cloth
    fur, green = (190, 150, 112), (28, 104, 98)
    b["body"].around(fur, 0, 3, 18)
    b["body"].around(green, 3, 4)
    for arm in arms(b):
        arm.face("top", fur, noise=18)
        arm.around(fur, 0, 3, 18)
    b["head"].face("top", green)
    b["head"].face("back", green, 0, 0, 10, 5)
    b["head"].around(shade(green, 0.8), 0)
    b["body"].px("back", [(i, 3 + i // 2) for i in range(8)], (92, 62, 40))
    a.save("entity/piglin/hunter")

    a, b = piglin(9)  # elder: white beard, diadem, long robe
    white, robe = (226, 220, 210), (104, 30, 40)
    b["head"].around(GOLD, 1, 1)
    b["head"].px("front", [(4, 0), (5, 0), (4, 1), (5, 1)], (90, 220, 190))
    b["head"].px("front", [(1, 3), (2, 3), (7, 3), (8, 3)], white)
    b["head"].face("front", white, 0, 6, 3, 2, 8)
    b["head"].face("front", white, 7, 6, 3, 2, 8)
    b["head"].face("front", white, 3, 7, 4, 1, 8)
    for face in ("front", "back", "right", "left"):
        b["body"].face(face, robe, 0, 0, None, 12)
    b["body"].face("front", white, 1, 0, 6, 3, 8)
    b["body"].face("front", white, 2, 3, 4, 2, 8)
    b["body"].face("front", white, 3, 5, 2, 1, 8)
    b["body"].px("front", [(0, y) for y in range(12)] + [(7, y) for y in range(12)], GOLD_D)
    b["body"].around(GOLD, 8)
    for arm in arms(b):
        arm.face("top", robe)
        arm.around(robe, 0, 9)
        arm.around(GOLD, 9)
    for leg in legs(b):
        leg.around(robe, 0, 10)
        leg.around(GOLD_D, 9)
    a.save("entity/piglin/elder")

    a, b = piglin(9)  # elder woman: grey braids over the shoulders instead of a beard
    white, robe = (226, 220, 210), (104, 30, 40)
    b["head"].around(GOLD, 1, 1)
    b["head"].px("front", [(4, 0), (5, 0), (4, 1), (5, 1)], (90, 220, 190))
    b["head"].px("front", [(1, 3), (2, 3), (7, 3), (8, 3)], white)
    for face in ("front", "back", "right", "left"):
        b["body"].face(face, robe, 0, 0, None, 12)
    b["body"].px("front", [(0, y) for y in range(12)] + [(7, y) for y in range(12)], GOLD_D)
    b["body"].around(GOLD, 8)
    for y in range(9):
        for x in (1, 6):
            b["body"].px("front", [(x, y)], white if y % 3 else shade(white, 0.75))
    b["body"].px("front", [(1, 8), (6, 8)], GOLD)
    b["body"].px("front", [(3, 2), (4, 2), (3, 3), (4, 3)], (90, 220, 190))
    b["head"].face("top", white, noise=10)
    b["head"].face("back", white, 0, 0, 10, 7, 10)
    b["head"].face("right", white, 4, 0, 4, 5, 10)
    b["head"].face("left", white, 0, 0, 4, 5, 10)
    b["head"].around(GOLD, 1, 1)
    for arm in arms(b):
        arm.face("top", robe)
        arm.around(robe, 0, 9)
        arm.around(GOLD, 9)
    for leg in legs(b):
        leg.around(robe, 0, 10)
        leg.around(GOLD_D, 9)
    a.save("entity/piglin/elder_female")

    a, b = piglin(10)  # ropes of a captive
    rope = (196, 166, 108)
    for part in ("body", "rarm", "larm"):
        for y in (3, 4, 7, 8):
            b[part].around(rope if y % 2 else shade(rope, 0.72), y, 1, 12)
    for leg in legs(b):
        leg.around(rope, 8, 1, 12)
        leg.around(shade(rope, 0.72), 9, 1, 12)
    a.save("entity/piglin/ropes")


# ---- Endermen --------------------------------------------------------------------------------------------------------

def enderman(seed):
    a = Art(64, 32, seed)
    return a, Box(a, 0, 0, 8, 8, 8), Box(a, 32, 16, 8, 12, 4), Box(a, 56, 0, 2, 30, 2)


def mottle(a, x, y, w, h, color, tones):
    """Single pixels in a few shades."""
    for j in range(h):
        for i in range(w):
            a.rect(x + i, y + j, 1, 1, shade(color, tones[a.r.integers(len(tones))]))


HAIR = (150, 88, 212)


def strands(a, x, y, w, h, seed, ends=(), light=1.0, mirror=False):
    """Flat straight hair: every column is one strand. ends: how many pixels are missing at the bottom of each column."""
    r = np.random.default_rng(seed)
    tones = [(0.78, 0.92, 1.0, 1.1, 0.96)[k] for k in r.permutation(np.arange(w) % 5)]
    for i in range(w):
        for j in range(h - (ends[i % len(ends)] if ends else 0)):
            f = tones[i] * light * (1.12 - 0.34 * j / max(h, 14))
            a.rect(x + (w - 1 - i if mirror else i), y + j, 1, 1, shade(HAIR, f), 2)


def sheet(a, x, y, w, h, seed, ends=()):
    """A sheet without thickness, front and back."""
    strands(a, x, y, w, h, seed, ends)
    strands(a, x + w, y, w, h, seed, ends, 0.86, True)


def ender_hair():
    a = Art(64, 64, 9)
    cap = Box(a, 0, 0, 8, 8, 8)  # close to the head, the face stays free
    u, v, _, _ = cap.f["top"]
    strands(a, u, v, 8, 8, 1, light=1.1)
    a.rect(u + 1, v + 5, 6, 1, shade(HAIR, 1.42), 3)  # a shine across the top
    strands(a, *cap.f["back"], 2)
    for name, x in (("right", 0), ("left", 2)):
        u, v, _, _ = cap.f[name]
        strands(a, u + x, v, 6, 8, 3)
    for name, x in (("right", 6), ("left", 0)):
        u, v, _, _ = cap.f[name]
        strands(a, u + x, v, 2, 4, 4)
    # rows missing below: straight, combed to either side, parted in the middle. The eyes are below row 4.
    for i, ends in enumerate(((1, 1, 2, 1, 1, 2, 1, 1), (0, 1, 1, 1, 2, 2, 3, 2), (2, 3, 2, 2, 1, 1, 1, 0), (0, 1, 2, 4, 4, 2, 1, 0))):
        sheet(a, 16 * i, 16, 8, 5, 5 + i, ends)
    for i, h in enumerate((13, 17, 22)):
        sheet(a, 20 * i, 24, 10, h, 10 + i, (2, 1, 0, 1, 0, 0, 1, 0, 1, 2))
    strands(a, 0, 51, 5, 13, 20, (2, 1, 0, 1, 0))
    strands(a, 5, 51, 5, 13, 20, (2, 1, 0, 1, 0), 1, True)
    sheet(a, 12, 48, 2, 11, 21, (0, 1))
    sheet(a, 16, 48, 2, 11, 21, (1, 0))

    wool = (46, 43, 52)  # the beanie with the eyes of an enderman
    hat = Box(a, 32, 0, 8, 3, 8)
    hat.face("top", wool, noise=3)
    for y, f in ((0, 1.0), (1, 0.94), (2, 0.72)):
        hat.around(shade(wool, f), y, noise=3)
    for name in ("right", "front", "left", "back"):
        hat.px(name, [(x, 2) for x in range(1, 8, 2)], shade(wool, 0.9))
    for name in ("top", "right", "front", "left", "back"):
        Box(a, 32, 11, 3, 2, 3).face(name, shade(wool, 0.9), noise=3)
    for u in (44, 50):
        a.dots([(u, 11), (u + 2, 11)], (214, 60, 240))
        a.dots([(u + 1, 11)], (255, 196, 255))

    skirt = Box(a, 32, 48, 8, 4, 4)
    for name in ("right", "front", "left", "back"):
        u, v, w, h = skirt.f[name]
        for x in range(w):
            a.rect(u + x, v, 1, h, shade((50, 48, 56), 1.12 if x % 2 else 0.8), 2)
        a.rect(u, v + h - 1, w, 1, (30, 28, 34), 2)
    a.save("entity/enderman/hair")


def ender_woman(seed, skin, brows, eyes, mouth):
    """A complete skin: the head, and body and limbs in the colour of the skin."""
    a, head, body, limb = enderman(seed)
    for box in (head, body, limb):
        for side, (u, v, w, h) in box.f.items():
            mottle(a, u, v, w, h, shade(skin, {"front": 1.0, "back": 0.92, "top": 1.0, "bottom": 0.7}.get(side, 0.86)), (0.97, 1.0, 1.0, 1.03))
    for x in range(8):  # below the hair
        head.px("front", [(x, 0), (x, 1)], shade(HAIR, 0.8))
    for side in ("top", "back"):
        strands(a, *head.f[side], 30)
    for side, x in (("right", 0), ("left", 2)):
        u, v, _, _ = head.f[side]
        strands(a, u + x, v, 6, 8, 31)
    head.px("front", [(x, 3) for x in (0, 1, 2, 5, 6, 7)], brows)
    for i, c in enumerate(eyes):
        head.px("front", [(i, 4), (7 - i, 4)], c)
    head.px("front", [(3, 6), (4, 6)], mouth)
    return a, head, body, limb


def endermen():
    ender_hair()
    grey, line = (52, 50, 58), (84, 80, 94)

    # woman with a dress, a choker with an ender eye, and striped sleeves and stockings
    a, head, body, limb = ender_woman(1, (128, 90, 80), (82, 54, 58), ((120, 30, 150), (236, 110, 250), (120, 30, 150)), (104, 64, 62))
    for side in ("front", "back", "right", "left"):
        body.face(side, shade(grey, 1.0 if side == "front" else 0.86), 0, 3, None, 9, 3)
    body.px("front", [(1, 2), (6, 2)], grey)  # straps
    body.px("back", [(1, 2), (6, 2)], grey)
    body.px("front", [(x, 5) for x in range(8)], shade(grey, 0.7))
    for side, xs in (("front", (0, 7)), ("right", (0, 1, 2, 3)), ("left", (0, 1, 2, 3))):  # lighter panels at the waist
        body.px(side, [(x, y) for x in xs for y in (7, 8)], line)
    body.around((22, 20, 26), 0, 2, 1)  # choker; the chest begins with row 1
    body.px("front", [(3, 1), (4, 1)], (70, 220, 120))
    for y in range(11, 30):
        limb.around((40, 38, 46) if (y - 11) // 2 % 2 == 0 else (92, 84, 104), y, noise=2)
    limb.around((26, 24, 30), 11, noise=1)
    limb.face("bottom", (30, 28, 34))
    a.save("entity/enderman/female")

    # woman with a beanie, a turtleneck and a belt
    a, head, body, limb = ender_woman(2, (238, 230, 240), (150, 88, 212), ((206, 70, 226), (255, 170, 255), (206, 70, 226)), (200, 160, 188))
    for side in body.f:
        body.face(side, shade((42, 39, 48), 1.0 if side in ("front", "top") else 0.86), noise=3)
    body.around((66, 61, 75), 0, 2, 2)
    body.px("front", [(x, 5) for x in range(1, 7)], (28, 26, 32))
    body.around((122, 74, 38), 10, noise=4)
    body.px("front", [(3, 10), (4, 10)], (196, 194, 204))
    body.around((88, 84, 96), 11, noise=3)
    for side in limb.f:
        limb.face(side, (42, 39, 48), noise=3)
    limb.around((60, 56, 68), 26, noise=2)
    limb.around((24, 22, 28), 27, 3, 2)
    a.save("entity/enderman/female_hat")

    a, head, body, limb = enderman(2)  # male: shoulder plates and a belt of end stone
    stone, stone_d = (206, 204, 150), (150, 146, 104)
    head.px("front", [(0, 3), (1, 3), (6, 3), (7, 3)], (44, 44, 52))
    body.face("top", (52, 54, 66))
    body.around((52, 54, 66), 0, 2)
    body.around((34, 36, 46), 2)
    body.around(stone_d, 9)
    body.px("front", [(3, 9), (4, 9), (3, 10), (4, 10), (3, 8), (4, 8)], stone)
    limb.around((52, 54, 66), 20, 3)
    limb.around(stone_d, 23)
    a.save("entity/enderman/male")

    a, head, body, limb = enderman(3)  # wanderer: travelling cloak
    cloak = (32, 78, 88)
    body.face("back", cloak, noise=9)
    body.face("top", cloak)
    body.around(cloak, 0, 3, 9)
    body.face("right", cloak, 2, 0, 2, 12, 9)
    body.face("left", cloak, 0, 0, 2, 12, 9)
    body.px("front", [(3, 2), (4, 2)], (190, 230, 235))
    a.save("entity/enderman/wanderer")

    a, head, body, limb = enderman(4)  # sentinel: obsidian breastplate
    obsidian = (38, 24, 60)
    body.face("front", obsidian, 1, 2, 6, 6, 9)
    body.face("back", obsidian, 1, 2, 6, 6, 9)
    body.px("front", [(1, 2), (6, 2), (1, 7), (6, 7)], (110, 80, 160))
    body.px("front", [(3, 4), (4, 4), (3, 5), (4, 5)], (214, 130, 255))
    head.px("front", [(2, 0), (5, 0), (2, 1), (5, 1)], (110, 80, 160))
    limb.around(obsidian, 16, 6, 9)
    a.save("entity/enderman/sentinel")

    a, head, body, limb = enderman(5)  # builder: apron of end stone colour with a purpur pocket
    body.face("front", stone, 1, 3, 6, 9, 9)
    body.px("front", [(1, 1), (1, 2), (6, 1), (6, 2), (1, 0), (6, 0)], stone_d)
    body.face("front", (168, 122, 168), 2, 7, 4, 3, 6)
    limb.around(stone_d, 27, 2)
    a.save("entity/enderman/builder")

    a, head, body, limb = enderman(6)  # collector: strap, pouches and pearls
    strap = (110, 72, 96)
    for i in range(8):
        body.px("front", [(i, i), (i, i + 1)], strap)
        body.px("back", [(7 - i, i), (7 - i, i + 1)], strap)
    body.face("left", strap, 0, 7, 4, 4, 9)
    body.px("left", [(1, 8), (2, 8)], (60, 200, 170))
    body.px("front", [(2, 2), (4, 4), (6, 6)], (60, 200, 170))
    a.save("entity/enderman/collector")

    a, head, body, limb = enderman(7)  # scholar: scroll coloured stole with signs
    paper = (222, 210, 178)
    for x in (1, 5):
        body.face("front", paper, x, 0, 2, 10, 6)
        body.px("front", [(x, 2), (x + 1, 4), (x, 6), (x + 1, 8)], (112, 62, 150))
    body.face("back", paper, 1, 0, 6, 2, 6)
    body.face("top", paper, 1, 0, 6, 4, 6)
    head.around((112, 62, 150), 1)
    a.save("entity/enderman/scholar")

    a, head, body, limb = enderman(8)  # elder: robe, silver beard, diadem
    robe, silver = (62, 26, 92), (206, 202, 222)
    head.around(GOLD, 1)
    head.face("top", (30, 20, 44))
    head.px("front", [(3, 0), (4, 0), (3, 1), (4, 1)], (214, 130, 255))
    head.px("front", [(0, 3), (1, 3), (2, 3), (5, 3), (6, 3), (7, 3)], silver)
    head.face("front", silver, 0, 6, 8, 2, 10)
    head.face("right", silver, 6, 6, 2, 2, 10)
    head.face("left", silver, 0, 6, 2, 2, 10)
    for face in ("front", "back", "right", "left", "top"):
        body.face(face, robe, noise=7)
    body.face("front", silver, 1, 0, 6, 4, 10)
    body.face("front", silver, 2, 4, 4, 2, 10)
    body.face("front", silver, 3, 6, 2, 1, 10)
    body.px("front", [(0, y) for y in range(12)] + [(7, y) for y in range(12)], GOLD_D)
    body.around(GOLD, 8)
    limb.around(robe, 0, 24, 7)
    limb.around(GOLD, 24)
    a.save("entity/enderman/ender_elder")

    a, head, body, limb = enderman(8)  # elder woman: long hair instead of a beard
    robe = (62, 26, 92)
    head.around(GOLD, 1)
    head.face("top", (30, 20, 44))
    head.px("front", [(3, 0), (4, 0), (3, 1), (4, 1)], (214, 130, 255))
    for face in ("front", "back", "right", "left", "top"):
        body.face(face, robe, noise=7)
    body.px("front", [(0, y) for y in range(12)] + [(7, y) for y in range(12)], GOLD_D)
    body.around(GOLD, 8)
    head.face("top", HAIR, noise=8)
    head.face("back", HAIR, noise=12)
    head.face("right", HAIR, 3, 0, 5, 8, 8)
    head.face("left", HAIR, 0, 0, 5, 8, 12)
    head.around(GOLD, 1)
    body.face("back", HAIR, 1, 0, 6, 5, 12)
    body.face("front", HAIR, 1, 0, 1, 7, 12)
    body.face("front", HAIR, 6, 0, 1, 7, 12)
    body.px("front", [(3, 2), (4, 2), (3, 3), (4, 3)], (120, 240, 220))
    limb.around(robe, 0, 24, 7)
    limb.around(GOLD, 24)
    a.save("entity/enderman/ender_elder_female")

    a, head, body, limb = enderman(8)
    glow = (190, 110, 255)
    head.px("front", [(3, 0), (4, 0), (3, 1), (4, 1)], glow)
    body.px("back", [(3, 1), (4, 1), (2, 2), (5, 2), (2, 3), (5, 3), (3, 4), (4, 4), (3, 6), (4, 6), (3, 7), (4, 7)], shade(glow, 0.8))
    body.px("front", [(1, 9), (3, 10), (4, 10), (6, 9)], shade(glow, 0.8))
    limb.px("front", [(0, 6), (1, 9), (0, 12), (1, 15), (0, 18)], shade(glow, 0.7))
    a.save("entity/enderman/ender_elder_glow")


# ---- windows ---------------------------------------------------------------------------------------------------------

def gui(name, base, dark, light, trim, trim_d, trim_l, bar, emblem, seed):
    a = Art(256, 256, seed)
    # window: stone with a metal frame
    a.rect(0, 0, 64, 64, base, 4)
    for y in range(12, 52, 8):
        a.rect(12, y, 40, 1, shade(base, 0.86), 2)
        for x in range(12 + (y // 8 % 2) * 6, 52, 12):
            a.rect(x, y, 1, 8, shade(base, 0.86), 2)
    for i, c in enumerate([dark, trim_d, trim, trim_d, dark]):
        a.rect(i, i, 64 - 2 * i, 1, c)
        a.rect(i, 63 - i, 64 - 2 * i, 1, c)
        a.rect(i, i, 1, 64 - 2 * i, c)
        a.rect(63 - i, i, 1, 64 - 2 * i, c)
    for cx, cy in ((0, 0), (55, 0), (0, 55), (55, 55)):  # corner plates
        a.rect(cx, cy, 9, 9, dark)
        a.rect(cx + 1, cy + 1, 7, 7, trim)
        a.rect(cx + 1, cy + 1, 7, 1, trim_l)
        a.rect(cx + 1, cy + 1, 1, 7, trim_l)
        a.rect(cx + 2, cy + 7, 6, 1, trim_d)
        a.rect(cx + 7, cy + 2, 1, 6, trim_d)
        a.rect(cx + 3, cy + 3, 3, 3, trim_d)
        a.rect(cx + 4, cy + 4, 1, 1, trim_l)
    # sunken area
    a.rect(64, 0, 64, 64, shade(dark, 0.8), 2)
    a.rect(64, 0, 64, 1, shade(dark, 0.4))
    a.rect(64, 0, 1, 64, shade(dark, 0.4))
    a.rect(64, 63, 64, 1, light)
    a.rect(127, 0, 1, 64, light)
    # slot
    a.rect(128, 0, 18, 18, shade(dark, 0.9), 2)
    a.rect(128, 0, 18, 1, shade(dark, 0.4))
    a.rect(128, 0, 1, 18, shade(dark, 0.4))
    a.rect(128, 17, 18, 1, light)
    a.rect(145, 0, 1, 18, light)
    # buttons
    for i, (fill, edge) in enumerate(((shade(light, 0.8), trim_d), (light, trim_l), (shade(dark, 1.1), shade(light, 0.6)))):
        y = 64 + i * 20
        a.rect(0, y, 64, 20, shade(dark, 0.4))
        a.rect(1, y + 1, 62, 18, edge)
        a.rect(2, y + 2, 60, 16, fill, 3)
        a.rect(2, y + 2, 60, 1, shade(fill, 1.25))
        a.rect(2, y + 17, 60, 1, shade(fill, 0.7))
    # reputation bar
    a.rect(0, 128, 160, 8, shade(dark, 0.4))
    a.rect(1, 129, 158, 6, shade(dark, 0.9), 2)
    a.rect(0, 136, 160, 8, bar, 5)
    a.rect(0, 137, 160, 1, shade(bar, 1.35))
    a.rect(0, 142, 160, 1, shade(bar, 0.65))
    # divider
    for x in range(160):
        fade = min(1.0, min(x, 159 - x) / 30)
        a.a[146, x] = (*trim, 255 * fade)
        a.a[147, x] = (*shade(dark, 0.4), 160 * fade)
    a.rows(77, 144, ["..xx..", ".xllx.", "xllllx", ".xllx.", "..xx.."], {"x": trim_d, "l": trim_l})
    # icons
    a.rows(0, 160, emblem, {"g": trim, "l": trim_l, "d": trim_d, "k": dark, "b": light, "w": (240, 236, 244), "e": (214, 130, 255),
                            "p": (222, 150, 112), "q": (176, 98, 72), "o": (72, 36, 30)})
    a.rows(32, 160, ["................", ".....dddddd.....", "....dllllgdd....", "....dl....gd....", "....dl....gd....",
                     "....dl....gd....", "...kkkkkkkkkk...", "...kllllllllk...", "...klgggggggk...", "...klggkkgggk...",
                     "...klggkkgggk...", "...klgggkgggk...", "...klgggggggk...", "...kddddddddk...", "...kkkkkkkkkk...",
                     "................"], {"k": shade(dark, 0.4), "d": trim_d, "g": trim, "l": trim_l})
    arrow = ["............", "......x.....", "......xx....", "......xxx...", "xxxxxxxxxx..", "xxxxxxxxxxx.", "xxxxxxxxxx..",
             "......xxx...", "......xx....", "......x....."]
    a.rows(48, 160, arrow, {"x": trim_l})
    a.rows(60, 160, arrow, {"x": shade(light, 0.8)})
    a.rows(60, 160, ["r........r..", ".r......r...", "..r....r....", "...r..r.....", "....rr......", "....rr......", "...r..r.....",
                     "..r....r....", ".r......r...", "r........r.."], {"r": (220, 70, 60)})
    a.rows(72, 160, ["................................", "...........eeeeeeeeee...........", "........eee..........eee........",
                     "......ee......pppp......ee......", ".....e......ppppppp.......e.....", "...ee......pppwwppp........ee...",
                     "..e........ppwwkkpp..........e..", "..e........ppwkkkpp..........e..", "...ee......pppkkppp........ee...",
                     ".....e......ppppppp.......e.....", "......ee......pppp......ee......", "........eee..........eee........",
                     "...........eeeeeeeeee..........."], {"e": trim_l, "p": (190, 90, 240), "w": (255, 240, 255), "k": (28, 10, 40)})
    a.rows(104, 160, ["sw............ws", "wsw..........wsw", ".wsw........wsw.", "..wsw......wsw..", "...wsw....wsw...", "....wsw..wsw....",
                      ".....wswwsw.....", "......wssw......", "......wssw......", ".d...wswwsw...d.", "..d.wsw..wsw.d..", "..ddsw....wsdd..",
                      "...dd......dd...", "..bdd......ddb..", ".bb..d....d..bb.", "bb............bb"],
           {"s": (255, 246, 200), "w": trim, "d": trim_d, "b": (110, 70, 44)})
    a.save(f"gui/{name}")


PIGLIN_EMBLEM = [
    "................................", "................................", "......gg................gg......", ".....glg................glg.....",
    ".....glg......gggg......glg.....", ".....gllg..ggggllgggg..gllg.....", "......gllgglllllllllggllg.......", ".......gggggggggggggggggg.......",
    ".......oppppppppppppppppo.......", "....ooopppppppppppppppppooo.....", "...oqqoppppppppppppppppoqqo.....", "...oqqoppppppppppppppppoqqo.....",
    "...oqqoppkkkppppppkkkppoqqo.....", "...oqqoppwkkppppppkkwppoqqo.....", "...oqqoppppppppppppppppoqqo.....", "...oqqoppppqqqqqqqqppppoqqo.....",
    "....ooopppqqqqqqqqqqpppooo......", "......opppqqookkooqqpppo........", "......owwpqqookkooqqpwwo........", "......owwpqqqqqqqqqqpwwo........",
    "......owwppqqqqqqqqppwwo........", ".......oppppppppppppppo.........", "........ooooooooooooooo.........", ".......dgggggggggggggd..........",
    ".......dgllllllllllggd..........", ".......dggggggkkggggggd.........", "........dgggggkkgggggd..........", ".........dddddddddddd...........",
    "................................", "................................", "................................", "................................"]
ENDER_EMBLEM = [
    "................................", "...............ll...............", "..............lggl..............", "...........l..lggl..l...........",
    "..........lgl.lggl.lgl..........", "..........lgglggggglgl..........", "..........lggggeegggggl.........", "..........dgggeeeeggggd.........",
    "..........kkkkkkkkkkkkkk........", ".........kkkkkkkkkkkkkkkk.......", ".........kkkkkkkkkkkkkkkk.......", ".........kkkkkkkkkkkkkkkk.......",
    ".........kkkkkkkkkkkkkkkk.......", ".........kkkkkkkkkkkkkkkk.......", ".........keeweekkkkeeweek.......", ".........keeweekkkkeeweek.......",
    ".........kkkkkkkkkkkkkkkk.......", ".........kkkkkkkkkkkkkkkk.......", ".........kkkkkkkkkkkkkkkk.......", ".........kkkkkkkkkkkkkkkk.......",
    "..........kkkkkkkkkkkkkk........", "............kkkkkkkkkk..........", ".......ggggkkkkkkkkkkkkgggg.....", "......gllllgkkkkkkkkkkgllllg....",
    ".....glbbbblgkkkkkkkkglbbbblg...", ".....glbbbbblggkkkkgglbbbbblg...", ".....glbbbbbblleelllbbbbbbblg...", ".....dgggggggggeegggggggggggd...",
    "......dddddddddddddddddddddd....", "................................", "................................", "................................"]


# ---- items -----------------------------------------------------------------------------------------------------------

def item(name, rows, palette, folder="item"):
    a = Art(16, 16)
    a.rows(0, 0, rows, palette)
    a.save(f"{folder}/{name}")


def items():
    metal = {"k": (60, 34, 14), "g": GOLD, "l": GOLD_L, "d": GOLD_D, "b": (52, 46, 58), "c": (84, 76, 94), "r": (190, 40, 40),
             "h": (110, 70, 44), "w": (255, 250, 214)}
    item("gilded_war_blade", ["............kkkk", "...........kllwk", "..........kllglk", ".........kllgdkk", "........kllgbdk.", ".......kllgbdk..",
                              "......kllgbdk...", ".kk..kllgbdk....", ".kgkkllgbdk.....", ".kdgkkgbdk......", "..kdgrkdk.......", "...krgdk........",
                              "..kbkkdgk.......", ".kckk.kdgk......", "krbk...kkk......", "kkk............."], metal)
    item("gilded_pickaxe", ["....kkkkkkk.....", "...klllllgdk....", "...kkkkkkgldkk..", "........kgglbk..", ".........kkbcgk.", "........kbckglk.",
                            ".......kbck.kglk", "......kbck..kglk", ".....kbck...kglk", "....kbck....kglk", "...kbck.....kglk", "..kbck......kgk.",
                            ".kbck........k..", "kgck............", "kgk.............", ".k.............."], metal)
    item("bastion_crest", ["................", "..kk........kk..", ".kgdkkkkkkkkdgk.", ".klggllllllggdk.", ".klbbbbllbbbbdk.", ".klbccbllbccbdk.",
                           ".kllllrrrrlllgk.", ".kbbbbrwrrbbbbk.", ".kbccbrrrrbccbk.", ".kllllrrrrlllgk.", "..klbbbllbbbdk..", "..kgbccllccbdk..",
                           "...kgbbllbbdk...", "....kglllldk....", ".....kkggkk.....", ".......kk......."], metal)
    ender = {"k": (16, 28, 34), "g": (34, 116, 104), "l": (96, 224, 196), "d": (18, 70, 68), "p": (196, 110, 255), "w": (244, 226, 255), "v": (110, 50, 160)}
    item("memory_pearl", ["......kkkkk.....", "....kkgggggkk...", "...kgglllgggdk..", "..kggllgggggddk.", "..kgllggppggddk.", ".kgglggpvvpggddk",
                          ".kggggpvwwvpgddk", ".kggggpvwwvpgddk", ".kgggggpvvpggddk", ".kggggggppgggddk", "..kgggggggggddk.", "..kdggggggggddk.",
                          "...kddgggggddk..", "....kkdddddkk...", "......kkkkk.....", "................"], ender)
    relic = {"k": (40, 36, 28), "s": (214, 210, 158), "d": (160, 154, 108), "l": (240, 238, 200), "p": (196, 110, 255), "v": (110, 50, 160)}
    item("ancient_relic", ["................", "......kkkk......", "....kkllsskk....", "...klsskkssdk...", "...klskpvksdk...", "...klskvpksdk...",
                           "....kskkkksk....", "...kklsssddkk...", "..klskssssksdk..", "..kskpkssddpkd..", "..klskssssksdk..", "..ksssspvsssdk..",
                           "...kssspvsddk...", "....kksssdkk....", "......kkkk......", "................"], relic)
    star = {"k": (38, 24, 56), "v": (92, 56, 132), "l": (150, 104, 196), "w": (255, 250, 220), "y": (240, 214, 255), "e": (214, 150, 255), "g": GOLD}
    item("starlit_lantern", ["................", "......kkkk......", ".....kl..lk.....", "......kkkk......", ".....kvlvvk.....", "...kkvllvvvkk...",
                             "...kgggggggggk..", "...kyeyywyyeyk..", "...kyyewwwyeyk..", "...kyywwwwwyyk..", "...kyyewwweyyk..", "...kyeyywyyeyk..",
                             "...kgggggggggk..", "....kvvvvvvvk...", ".....kkkkkkk....", "................"], star)
    # block texture with the layout of the vanilla lantern model
    a = Art(16, 16)
    a.rows(0, 0, [".kllk.", ".vllv.", "gggggg", "yewwey", "ywwwwy", "wwwwww", "ywwwwy", "yewwey", "gggggg",
                  "kvvvvk", "vllllv", "vlvvlv", "vlvvlv", "vllllv", "kvvvvk"], star)
    a.rows(11, 1, ["kvk", "v.v", "v.v", "kvk", ".v.", "kvk", "v.v", "v.v", "kvk", "kvk", "v.v"], star)
    a.save("block/starlit_lantern")


def logo():
    a = Art(128, 64, 5)
    a.rect(0, 0, 64, 64, (58, 40, 40), 5)
    a.rect(64, 0, 64, 64, (38, 24, 56), 5)
    a.rect(0, 0, 128, 2, GOLD)
    a.rect(0, 62, 128, 2, GOLD)
    a.rect(63, 0, 2, 64, GOLD)
    for x, name in ((16, "piglin"), (80, "enderman")):
        src = np.array(Image.open(TEX / f"gui/{name}.png")).astype(float)[160:192, 0:32]
        mask = src[..., 3:] > 0
        a.a[16:48, x:x + 32] = np.where(mask, src, a.a[16:48, x:x + 32])
    img = Image.fromarray(a.a.astype(np.uint8), "RGBA").resize((512, 256), 0)
    img.save(RES / "civilizations_logo.png", optimize=True)


if __name__ == "__main__":
    piglins()
    endermen()
    gui("piglin", (58, 50, 58), (34, 28, 34), (92, 78, 84), GOLD, GOLD_D, GOLD_L, (228, 160, 44), PIGLIN_EMBLEM, 1)
    gui("enderman", (46, 32, 64), (24, 16, 36), (88, 66, 118), (190, 184, 132), (122, 116, 84), (236, 232, 184), (176, 92, 236),
        ENDER_EMBLEM, 2)
    items()
    logo()
