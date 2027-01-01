#!/usr/bin/env python3
"""Paints all bandit skins and writes textures, random variants and models of the resource pack.  Needs numpy and pillow."""
import colorsys, json, shutil, zlib
from pathlib import Path
import numpy as np
from PIL import Image

PACK = Path(__file__).resolve().parent.parent / "src/main/resources/bandit_pack"
MC = PACK / "assets/minecraft"
# region name -> (u, v, width, height, depth) of the usual 64x64 player layout; "+" is the outer layer
BOX = {"head": (0, 0, 8, 8, 8), "head+": (32, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "body+": (16, 32, 8, 12, 4),
       "rarm": (40, 16, 4, 12, 4), "rarm+": (40, 32, 4, 12, 4), "larm": (32, 48, 4, 12, 4), "larm+": (48, 48, 4, 12, 4),
       "rleg": (0, 16, 4, 12, 4), "rleg+": (0, 32, 4, 12, 4), "lleg": (16, 48, 4, 12, 4), "lleg+": (0, 48, 4, 12, 4)}
SKIN = {"pale": 0xE2B08E, "fair": 0xD49C78, "tan": 0xB97F58, "brown": 0x8C5A3C, "dark": 0x5E3B28}


def rgb(c):
    return np.array([(c >> 16) & 255, (c >> 8) & 255, c & 255], float) if isinstance(c, int) else np.array(c, float)


def tone(c, step):
    """Shadows turn a little cooler and more saturated, lights warmer."""
    h, s, v = colorsys.rgb_to_hsv(*(rgb(c) / 255))
    v = min(1, max(0.02, v * (1 + 0.135 * step)))
    s = min(1, max(0, s * (1 - 0.05 * step)))
    r = np.array(colorsys.hsv_to_rgb(h, s, v)) * 255
    return r + np.array([1.5, 0.3, -1.5]) * step


class Skin:
    def __init__(self, seed):
        self.a = np.zeros((64, 64, 4), np.uint8)
        self.r = np.random.default_rng(zlib.crc32(seed.encode()))

    def face(self, part, side):
        u, v, w, h, d = BOX[part]
        return {"right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h),
                "back": (u + 2 * d + w, v + d, w, h), "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d)}[side]

    def px(self, part, side, x, y, c, step=0.0):
        fx, fy, w, h = self.face(part, side)
        if 0 <= x < w and 0 <= y < h:
            self.a[fy + y, fx + x] = (*np.clip(tone(c, step), 0, 255), 255)

    def clear(self, part, side, x, y):
        fx, fy, w, h = self.face(part, side)
        if 0 <= x < w and 0 <= y < h:
            self.a[fy + y, fx + x] = 0

    def fill(self, part, c, y0=0, y1=99, sides=("right", "front", "left", "back"), x0=0, x1=99, cloth="cloth", caps=""):
        """cloth: folds; leather: soft blotches; fur: vertical strands; mail: rings; knit: rows."""
        for side in (*sides, *caps.split()):
            fx, fy, w, h = self.face(part, side)
            for y in range(max(0, y0) if side not in ("top", "bottom") else 0, min(h, y1) if side not in ("top", "bottom") else h):
                for x in range(max(0, x0), min(w, x1)):
                    s = self.r.normal(0, 0.55)
                    if side in ("front", "back"):
                        s += 0.45 - 0.9 * abs(x - (w - 1) / 2) / w * 1.4
                    elif side in ("left", "right"):
                        s -= 0.45
                    elif side == "bottom":
                        s -= 1.6
                    else:
                        s += 0.7
                    s -= 0.06 * (y - y0) if h > 8 else 0
                    if cloth == "fur":
                        s += [0.9, -1.0, 0.2, -0.5][(x * 3 + y // 3 + self.r.integers(0, 2)) % 4]
                    elif cloth == "mail":
                        s += 1.0 if (x + y) % 2 else -0.9
                    elif cloth == "knit":
                        s += 0.7 if y % 2 else -0.6
                    elif cloth == "leather":
                        s = s * 0.7 + (0.5 if (x // 2 + y // 3) % 2 else -0.3)
                    elif (x + y // 2) % 4 == 0:
                        s -= 0.7
                    self.px(part, side, x, y, c, np.clip(s, -3, 2.4))

    def ring(self, part, y, c, step=0.0):
        for side in ("right", "front", "left", "back"):
            for x in range(self.face(part, side)[2]):
                self.px(part, side, x, y, c, step + self.r.normal(0, 0.3))


def limbs(kind, layer=""):
    return (f"r{kind}{layer}", f"l{kind}{layer}")


def paint(name, o):
    s = Skin(name)
    skin = SKIN[o.get("skin", "fair")]
    hair = o.get("hair", 0x3A2718)
    # ---- skin -------------------------------------------------------------------------------------------------------
    s.fill("head", skin, cloth="plain", caps="top bottom")
    for arm in limbs("arm"):
        s.fill(arm, skin, cloth="plain", caps="top bottom")
    # ---- face -------------------------------------------------------------------------------------------------------
    eye = o.get("eyes", 0x4A331E)
    brow = tone(hair, -0.5)
    for x, white, iris in ((1, 1, 2), (5, 6, 5)):
        s.px("head", "front", x, 3, brow)
        s.px("head", "front", x + 1, 3, brow, -0.4)
        s.px("head", "front", white, 4, 0xF2EEE8)
        s.px("head", "front", iris, 4, eye)
    for x in (3, 4):
        s.px("head", "front", x, 5, skin, -1.0)
        s.px("head", "front", x, 6, skin, -2.3)
    beard = o.get("beard")
    if beard:
        for x in range(8):
            for y in range(5, 8):
                full = y == 7 or x in (0, 7) or (y == 6 and x not in (3, 4)) or (y == 5 and x in (2, 5))
                if beard == "full" and full:
                    s.px("head", "front", x, y, hair, s.r.normal(0.2, 0.5))
                elif beard == "stubble" and full and y > 5:
                    s.px("head", "front", x, y, (rgb(skin) * 0.62 + rgb(hair) * 0.38), s.r.normal(0, 0.4))
                elif beard == "moustache" and y == 6 and 2 <= x <= 5 or beard == "goatee" and (y == 7 and 2 <= x <= 5 or y == 6 and x in (2, 5)):
                    s.px("head", "front", x, y, hair, s.r.normal(0.1, 0.3))
        if beard == "full":
            for side, xs in (("right", range(5, 8)), ("left", range(0, 3))):
                for x in xs:
                    for y in range(4, 8):
                        s.px("head", side, x, y, hair, s.r.normal(-0.3, 0.5))
            for x in range(8):
                for y in range(5, 8):
                    s.px("head", "bottom", x, y, hair, -1.2)
    style = o.get("style", "short")
    if style != "bald":
        low = {"short": 4, "messy": 5, "long": 8, "shaved": 3, "mohawk": 3, "topknot": 3}[style]
        s.fill("head", hair, 0, 1, cloth="fur", caps="top")
        s.fill("head", hair, 0, low + 2 if style != "long" else 8, ("back",), cloth="fur")
        for side, front in (("right", lambda x: x), ("left", lambda x: 7 - x)):
            for x in range(8):
                end = low if front(x) < 5 else low - 2 if front(x) < 7 else 2
                for y in range(end):
                    s.px("head", side, x, y, hair, s.r.normal(-0.3, 0.8) - (0.8 if style in ("shaved", "mohawk", "topknot") else 0))
        fringe = {"short": [2, 1, 1, 2, 1, 1, 1, 2], "messy": [3, 2, 1, 2, 3, 2, 2, 4], "long": [4, 2, 1, 1, 1, 1, 2, 4], "shaved": [1] * 8, "mohawk": [0, 0, 0, 2, 2, 0, 0, 0], "topknot": [1] * 8}[style]
        for x, depth in enumerate(fringe):
            for y in range(depth):
                s.px("head", "front", x, y, hair, s.r.normal(0.1, 0.7))
        if style in ("messy", "long"):
            s.fill("head+", hair, cloth="fur", y1=1, caps="top")
            for side in ("right", "left", "back"):
                for x in range(8):
                    for y in range(s.r.integers(2, 5) + (3 if style == "long" and side == "back" else 0)):
                        s.px("head+", side, x, y, hair, s.r.normal(0.2, 0.8))
        if style == "mohawk":
            for x in (3, 4):
                for side, end in (("top", 8), ("back", 6), ("front", 2)):
                    for y in range(end):
                        s.px("head+", side, x, y, hair, s.r.normal(0.8, 0.8))
            for side in ("right", "left"):
                for x in range(8):
                    for y in range(3):
                        s.px("head", side, x, y, (rgb(skin) * 0.7 + rgb(hair) * 0.3), s.r.normal(-0.3, 0.3))
        if style == "topknot":
            for x in range(2, 6):
                for y in range(3, 7):
                    s.px("head+", "top", x, y, hair, s.r.normal(0.9, 0.6))
            for x in (3, 4):
                for y in range(5):
                    s.px("head+", "back", x, y, 0x7A2A22 if y == 1 else hair, s.r.normal(0.5, 0.5))
    if "paint" in o:
        # war paint: a band over the eyes, two stripes under them, or half of the face
        c, kind = o["paint"]
        spots = {"band": [(x, y) for x in range(8) for y in (3, 5)] + [(0, 4), (3, 4), (4, 4), (7, 4)], "stripes": [(1, 5), (1, 6), (6, 5), (6, 6), (3, 7), (4, 7)],
                 "half": [(x, y) for x in range(4, 8) for y in range(2, 8) if (x, y) not in ((5, 4), (6, 4))]}[kind]
        for x, y in spots:
            s.px("head", "front", x, y, c, s.r.normal(0, 0.4))
    if o.get("scar"):
        for x, y in ((5, 2), (5, 3), (6, 5), (6, 6)):
            s.px("head", "front", x, y, 0x9C4A3E, 0.5)
    if o.get("patch"):
        for x in range(8):
            s.px("head", "front", x, 2 + (x > 3), 0x1C1614)
        for x, y in ((5, 4), (6, 4), (5, 5), (6, 5), (5, 3), (6, 3)):
            s.px("head", "front", x, y, 0x1C1614, s.r.normal(0.6, 0.4))
        for side in ("left", "right", "back"):
            for x in range(8):
                s.px("head", side, x, 3 if side != "right" else 2, 0x1C1614)
    # ---- mask and headgear ------------------------------------------------------------------------------------------
    if "mask" in o:
        c = o["mask"]
        s.fill("head", c, 5, 8, caps="bottom")
        s.fill("head+", c, 5, 8, ("front",))
        for side in ("right", "left"):
            s.fill("head+", c, 5, 8, (side,))
        for x in range(1, 7, 2):
            s.px("head+", "front", x, 6, c, -1.4)
    gear, c = o.get("gear", (None, 0))
    if gear == "hood":
        s.fill("head", c, caps="top", sides=("right", "left", "back"))
        s.fill("head+", c, caps="top", sides=("right", "left", "back"))
        for x in range(8):
            for y in range(8):
                edge = y == 0 or x in (0, 7) or y == 1 and x in (1, 6)
                if edge:
                    s.px("head+", "front", x, y, c, s.r.normal(0.5, 0.4))
                    s.px("head", "front", x, y, c, -2.0)
                elif y == 1 or x in (1, 6) and y == 2:
                    s.px("head", "front", x, y, hair if style != "bald" else skin, -2.4)
    elif gear == "bandana":
        for part in ("head", "head+"):
            s.fill(part, c, 0, 3, caps="top")
        for x in range(8):
            s.px("head+", "front", x, 2, c, -1.3)
        for x, y in ((3, 3), (4, 3), (3, 4), (4, 4), (4, 5), (3, 6)):
            s.px("head+", "back", x, y, c, s.r.normal(0.4, 0.5))
    elif gear == "cap":
        s.fill("head+", c, 0, 3, caps="top", cloth="leather")
        s.fill("head", c, 0, 3, caps="top", cloth="leather")
        s.ring("head+", 2, tone(c, -2))
        for side in ("right", "left"):
            for x in range(2, 6):
                for y in range(3, 7):
                    s.px("head+", side, x, y, c, s.r.normal(-0.4, 0.4))
        for x in (0, 3, 4, 7):
            s.px("head+", "front", x, 2, 0xA98A4B)
    elif gear == "wrap":
        for part in ("head", "head+"):
            s.fill(part, c, 0, 3, cloth="knit", caps="top")
            s.fill(part, c, 0, 8, ("back",), cloth="knit")
            for side in ("right", "left"):
                s.fill(part, c, 0, 8, (side,), cloth="knit")
            s.fill(part, c, 5, 8, ("front",), cloth="knit")
    elif gear == "helmet":
        s.fill("head+", c, 0, 3, caps="top", cloth="plain")
        s.fill("head", c, 0, 3, caps="top", cloth="plain")
        s.fill("head+", c, 0, 5, ("right", "left", "back"), cloth="plain")
        s.ring("head+", 2, tone(c, -1.8))
        for y in (3, 4, 5):
            for x in (3, 4):
                if y < 5 or o.get("nasal"):
                    s.px("head+", "front", x, y, c, 0.9 - x % 2)
        s.px("head+", "front", 0, 1, 0x6A3A22)
        s.px("head+", "left", 4, 1, 0x6A3A22)
    elif gear == "fur":
        s.fill("head+", c, 0, 3, caps="top", cloth="fur")
        s.fill("head", c, 0, 2, caps="top", cloth="fur")
        s.fill("head+", c, 0, 7, ("right", "left", "back"), cloth="fur")
        for x in range(8):
            s.px("head+", "front", x, 2, c, 1.8 + s.r.normal(0, 0.4))
    # ---- torso ------------------------------------------------------------------------------------------------------
    shirt, weave = o["shirt"], o.get("weave", "cloth")
    s.fill("body", shirt, cloth=weave, caps="top bottom")
    sleeves = o.get("sleeves", shirt)
    cut = o.get("cut", 12)
    for arm in limbs("arm"):
        s.fill(arm, sleeves, 0, cut, caps="top", cloth=o.get("sleeve_weave", weave if weave != "mail" else "cloth"))
        if cut < 9:
            s.ring(arm, cut - 1, tone(sleeves, -1.8))
    if o.get("neck"):
        for x, y in ((3, 0), (4, 0), (3, 1), (4, 1), (3, 2)):
            s.px("body", "front", x, y, skin, -0.6)
    leather = o.get("leather", 0x5A3822)
    if "stripes" in o:
        for y in range(1, 12, 3):
            s.ring("body", y, o["stripes"])
            for arm in limbs("arm"):
                if y < cut - 1:
                    s.ring(arm, y, o["stripes"])
    if "vest" in o:
        c, w = o["vest"], o.get("vest_weave", "leather")
        for layer in ("body", "body+"):
            s.fill(layer, c, 0, 9, ("right", "left", "back"), cloth=w)
            s.fill(layer, c, 0, 9, ("front",), 0, 3, cloth=w)
            s.fill(layer, c, 0, 9, ("front",), 5, 8, cloth=w)
        for y in (3, 5, 7):
            s.px("body+", "front", 3, y, tone(leather, 1.5))
            s.px("body+", "front", 4, y, tone(leather, 1.0))
    if "coat" in o:
        c, w = o["coat"], o.get("coat_weave", "cloth")
        for layer in ("body", "body+"):
            s.fill(layer, c, cloth=w, sides=("right", "left", "back"))
            s.fill(layer, c, 0, 12, ("front",), 0, 2, cloth=w)
            s.fill(layer, c, 0, 12, ("front",), 6, 8, cloth=w)
            s.fill(layer, c, 0, 3, ("front",), 2, 3, cloth=w)
            s.fill(layer, c, 0, 3, ("front",), 5, 6, cloth=w)
        s.fill("body+", c, sides=(), caps="top", cloth=w)
        for arm in limbs("arm"):
            s.fill(arm, c, 0, cut, caps="top", cloth=w)
            s.fill(arm + "+", c, 0, min(cut, 9), caps="top", cloth=w)
        tails = o.get("tails", 5)
        for leg, inner in zip(limbs("leg", "+"), ("left", "right")):
            for side in ("right", "left", "back"):
                if side != inner:
                    s.fill(leg, c, 0, tails, (side,), cloth=w)
                    for x in range(4):
                        if s.r.random() < 0.5:
                            s.clear(leg, side, x, tails - 1)
            s.fill(leg, c, 0, tails, ("front",), 0 if inner == "left" else 2, 2 if inner == "left" else 4, cloth=w)
    if "plate" in o:
        c = o["plate"]
        s.fill("body+", c, 1, 6, ("front", "back"), cloth="plain")
        for x in range(8):
            s.px("body+", "front", x, 5, c, -1.8)
            s.px("body+", "front", x, 1, c, 1.6)
        for x, y in ((0, 2), (7, 2), (0, 4), (7, 4)):
            s.px("body+", "front", x, y, c, 2.6)
    if o.get("rig"):
        # Leather chest harness with pouches, as in the first picture.
        s.fill("body+", leather, 3, 8, cloth="leather", x0=0)
        for y in range(3):
            for x in (1, 6):
                s.px("body+", "front", x, y, leather, -0.6)
                s.px("body+", "back", x, y, leather, -0.6)
        for x in range(8):
            s.px("body+", "front", x, 3, leather, -1.9)
            s.px("body+", "front", x, 7, leather, -1.9)
        for x0 in (1, 5):
            for x in (x0, x0 + 1):
                for y in (4, 5, 6):
                    s.px("body+", "front", x, y, leather, 1.6 - 0.8 * (y - 4))
        for y in (4, 5):
            s.px("body+", "front", 3, y, 0xC9A45A, 0.6 - y % 2)
    if o.get("strap"):
        for i in range(10):
            for x in (7 - i * 7 // 9, 8 - i * 7 // 9):
                s.px("body+", "front", x, i, leather, s.r.normal(0.3, 0.4))
                s.px("body+", "back", 7 - x, i, leather, s.r.normal(0.1, 0.4))
        s.px("body+", "front", 4, 4, 0xB9B4A8, 0.6)
    if "belt" in o:
        s.ring("body", 9, o["belt"], -0.3)
        s.ring("body", 10, o["belt"], -1.2)
        s.ring("body+", 9, o["belt"], 0.3)
        for x, y in ((3, 9), (4, 9), (3, 10), (4, 10)):
            s.px("body+", "front", x, y, o.get("buckle", 0xD2A53C), 0.8 - (y == 10) * 1.2)
        if o.get("pouch", True):
            for x in (6, 7):
                for y in (10, 11):
                    s.px("body+", "front", x, y, leather, 1.0 - y % 2)
    if "pads" in o:
        for arm in limbs("arm", "+"):
            s.fill(arm, o["pads"], 0, 3, caps="top", cloth=o.get("pads_weave", "leather"))
            s.ring(arm, 2, tone(o["pads"], -1.6))
    if "scarf" in o:
        c = o["scarf"]
        s.fill("body", c, 0, 2, caps="top", cloth="knit")
        s.fill("body+", c, 0, 2, caps="top", cloth="knit")
        for x in range(1, 7):
            s.px("body+", "front", x, 2, c, s.r.normal(0.1, 0.5) - (x % 3 == 0))
            s.px("body+", "back", x, 2, c, s.r.normal(-0.2, 0.5))
        for y in range(3, 7):
            for x in (5, 6):
                s.px("body+", "front", x, y, c, s.r.normal(0, 0.6) - (y == 6) * 1.2)
        s.fill("head+", c, 7, 8, cloth="knit")
        s.fill("head", c, 7, 8, cloth="knit", caps="bottom")
        for arm in limbs("arm", "+"):
            s.fill(arm, c, 0, 1, caps="top", cloth="knit")
    if "sash" in o:
        s.ring("body", 8, o["sash"], 0.4)
        for y in (8, 9, 10):
            s.ring("body+", y, o["sash"], 0.7 - 0.7 * (y - 8))
        for y in range(6):
            for x in (0, 1):
                s.px("lleg+", "front", x, y, o["sash"], s.r.normal(0.3, 0.5) - (y == 5))
    if "poncho" in o:
        c, trim = o["poncho"]
        for side in ("right", "front", "left", "back"):
            s.fill("body+", c, 0, 9, (side,), caps="top")
        for arm in limbs("arm", "+"):
            s.fill(arm, c, 0, 6, caps="top")
            s.ring(arm, 4, trim)
        s.ring("body+", 6, trim)
        s.ring("body+", 8, trim, -0.8)
        for x, y in ((3, 0), (4, 0), (3, 1), (4, 1)):
            s.px("body+", "front", x, y, trim, -1.5)
    # ---- hands ------------------------------------------------------------------------------------------------------
    if "bracers" in o:
        for arm in limbs("arm", "+"):
            s.fill(arm, o["bracers"], 6, 10, cloth="leather")
            s.ring(arm, 7, tone(o["bracers"], -1.7))
            s.ring(arm, 9, tone(o["bracers"], -1.7))
    if "gloves" in o:
        for arm in limbs("arm"):
            s.fill(arm, o["gloves"], 9, 12, caps="bottom", cloth="leather")
        for arm in limbs("arm", "+"):
            s.fill(arm, o["gloves"], 9, 11, cloth="leather")
    if "bandage" in o:
        arm = "larm+"
        s.fill(arm, 0xE4DDCB, 4, 8, cloth="knit")
        s.px(arm, "left", 1, 6, 0x7A2A22, 0.4)
        s.px(arm, "left", 2, 6, 0x7A2A22, 0.0)
        s.px(arm, "front", 1, 5, 0x7A2A22, 0.4)
    # ---- legs -------------------------------------------------------------------------------------------------------
    pants, boots, high = o["pants"], o.get("boots", 0x241B16), o.get("high", 4)
    for leg in limbs("leg"):
        s.fill(leg, pants, caps="top", cloth=o.get("pants_weave", "cloth"))
        s.fill(leg, boots, 12 - high, 12, caps="bottom", cloth="leather")
        s.fill(leg + "+", boots, 12 - high, 14 - high, cloth="leather")
    if o.get("knees"):
        for leg in limbs("leg", "+"):
            for x in range(4):
                for y in (4, 5):
                    s.px(leg, "front", x, y, leather, 0.8 - (y - 4) * 1.4)
    if o.get("patches"):
        for x, y in ((1, 3), (2, 3), (1, 4), (2, 4)):
            s.px("rleg", "front", x, y, tone(pants, 0), 2.0 - (x + y) % 2)
        s.px("body", "back", 5, 5, shirt, 2.2)
        s.px("body", "back", 6, 5, shirt, 1.6)
    if o.get("wet"):
        green = rgb(0x4E7A4A)
        r = s.r.random((64, 64))
        spots = (r < 0.075) & (s.a[..., 3] > 0)
        spots[8:16, 8:16] = False
        s.a[spots, :3] = green * 0.6 + s.a[spots, :3] * 0.4
    if o.get("frost"):
        for part in ("head+", "rarm+", "larm+", "body+", "rarm", "larm"):
            fx, fy, w, h = s.face(part, "top")
            m = (s.r.random((h, w)) < 0.55) & (s.a[fy:fy + h, fx:fx + w, 3] > 0)
            s.a[fy:fy + h, fx:fx + w][m] = (232, 240, 246, 255)
    return s.a


# The first three follow the three pictures of the request.
RAIDERS = {
    "beige_scarf": dict(skin="fair", hair=0x4B2E1C, style="messy", eyes=0x5A3A22, shirt=0x23242A, scarf=0xB9A88A, rig=True, leather=0x5E3722, bandage=1,
                        gloves=0x1B1B1F, belt=0x2C2320, pants=0x4A3A2D, boots=0x1D1C1F, high=5, knees=True),
    "red_scarf": dict(skin="fair", hair=0x15151A, style="messy", eyes=0x2F62C8, shirt=0xB4B0A4, coat=0x211F20, tails=3, scarf=0x5A2228, gloves=0x54402E,
                      belt=0x3C2B1E, buckle=0x8E8E8E, pants=0x2C2C33, boots=0x4C3828, high=4, leather=0x4C3828),
    "fur_coat": dict(skin="fair", hair=0x33231A, style="short", beard="full", eyes=0x3C6FC4, scar=True, shirt=0x4A4E56, weave="mail", coat=0x43301F,
                     coat_weave="fur", tails=8, cut=7, belt=0x2B2119, pants=0x43496A, boots=0x17161A, high=4),
    "red_hood": dict(skin="tan", hair=0x20160F, gear=("hood", 0x6E2320), mask=0x2A2222, shirt=0x3A322B, vest=0x4C3524, strap=True, gloves=0x33251B,
                     belt=0x2A1D14, pants=0x37332E, high=5),
    "eyepatch": dict(skin="tan", hair=0x5B2E17, beard="full", patch=True, gear=("bandana", 0x8A2F27), shirt=0xC2B596, vest=0x37251A, neck=True, cut=5,
                     bracers=0x5B3A22, belt=0x7C2D28, pants=0x3B3F33, high=5, patches=True),
    "iron_brute": dict(skin="pale", hair=0x7A4A22, style="bald", beard="full", scar=True, gear=("helmet", 0x7C8086), nasal=True, shirt=0x5A5E64, weave="mail",
                       sleeves=0x4E3A2A, plate=0x6E7278, pads=0x6E7278, pads_weave="plain", bracers=0x4A3220, belt=0x33241A, pants=0x3A3028, high=5, knees=True),
    "green_hood": dict(skin="fair", hair=0x6B4A28, beard="stubble", eyes=0x4E7A3A, gear=("hood", 0x3A4A2C), shirt=0x5A4A34, strap=True, bracers=0x4C3422,
                       belt=0x33241A, pants=0x4B4030, high=5, leather=0x4A3020),
    "smuggler": dict(skin="brown", hair=0x120D0B, style="shaved", beard="goatee", gear=("bandana", 0x2D4A6A), shirt=0xD0C6AE, neck=True, coat=0x2A3040,
                     tails=6, belt=0x5A3A20, pants=0x3C3228, high=6),
    "black_mask": dict(skin="pale", hair=0x101014, style="short", eyes=0x7A7F86, mask=0x17171B, gear=("hood", 0x1B1B21), shirt=0x26262C, rig=True,
                       leather=0x33261E, gloves=0x121215, belt=0x1C1613, pants=0x222228, boots=0x121215, high=6),
    "old_wolf": dict(skin="fair", hair=0xA9A49A, style="long", beard="full", eyes=0x6C8AA0, scar=True, shirt=0x5C4B3A, vest=0x6D6152, vest_weave="fur",
                     pads=0x7B7062, pads_weave="fur", bracers=0x3F2C1E, belt=0x33241A, pants=0x4A4238, high=5),
    "deserter": dict(skin="fair", hair=0x8A6A3A, style="short", beard="moustache", gear=("cap", 0x5B4028), shirt=0x6E2A2A, sleeves=0x6E2A2A, plate=0x4F3A29,
                     strap=True, gloves=0x4B3524, belt=0x2B2018, pants=0xA59A84, high=6, patches=True),
    "cutthroat": dict(skin="dark", hair=0x0E0B0A, style="bald", eyes=0x2A1A10, scar=True, mask=0x6A5A3A, shirt=0x59442F, vest=0x2E2620, cut=4,
                      bracers=0x2E2620, belt=0x8A6A2A, pants=0x2F2A28, high=5, knees=True),
    "poacher": dict(skin="tan", hair=0x3A2414, style="messy", beard="stubble", gear=("fur", 0x7A5A3A), shirt=0x4E5638, coat=0x5E4630, tails=5,
                    gloves=0x3E2B1C, belt=0x2B1E14, pants=0x4A4632, high=5),
    "redbeard": dict(skin="pale", hair=0x9A3E1A, style="long", beard="full", eyes=0x4A8A5A, shirt=0x3F4A3A, strap=True, pads=0x4B3322, bracers=0x4B3322,
                     belt=0x4B3322, pants=0x52443A, high=4, cut=6),
    "wanderer": dict(skin="brown", hair=0x1C1310, gear=("wrap", 0x8A7A5A), shirt=0x7A6A4C, scarf=0x6E3B22, rig=True, leather=0x46301F, gloves=0x3A2A1C,
                     belt=0x2B1E14, pants=0x5A4C38, high=5),
    "gold_tooth": dict(skin="tan", hair=0x191414, style="long", beard="goatee", patch=True, shirt=0x4B2244, vest=0x201A20, neck=True, belt=0xB08A34,
                       buckle=0xF0D060, gloves=0x241C18, pants=0x26222A, high=7),
    "war_paint": dict(skin="tan", hair=0x1A1210, style="mohawk", scar=True, paint=(0x8E2A22, "band"), shirt=0x5A4632, cut=2, strap=True, pads=0x3E2C1E,
                      bracers=0x3E2C1E, belt=0x3E2C1E, pants=0x3A342C, high=5, knees=True),
    "striped_shirt": dict(skin="fair", hair=0x6A3A1C, style="messy", beard="stubble", gear=("bandana", 0x22262E), shirt=0xD6CCB4, stripes=0x7A2420, sash=0x22262E,
                          pants=0x4A4030, high=4, cut=8),
    "desperado": dict(skin="tan", hair=0x1C1412, style="long", beard="moustache", shirt=0x6A5A44, poncho=(0x7A4A2A, 0xC8A45A), gloves=0x2E2018, belt=0x2B1E14,
                      pants=0x3E362C, high=5),
    "topknot": dict(skin="pale", hair=0x14120F, style="topknot", beard="goatee", scar=True, shirt=0x2E3A46, vest=0x5B2A22, sash=0x8A6A2A, bracers=0x2B2018,
                    pants=0x2A2A30, high=6),
    "blue_face": dict(skin="fair", hair=0xA05A24, style="messy", beard="full", eyes=0x3F70B0, paint=(0x2F5C8E, "half"), shirt=0x4A3C2C, cut=3, vest=0x6D5A44,
                      vest_weave="fur", bracers=0x4C3422, belt=0x4C3422, pants=0x4A5038, high=4),
    "plague_mask": dict(skin="pale", hair=0x1A1A1E, gear=("hood", 0x2C2A26), mask=0xB09A72, shirt=0x33302A, coat=0x2C2A26, tails=9, gloves=0x1E1A16, belt=0x5A3A20,
                        pants=0x26241F, high=6),
    "butcher": dict(skin="pale", hair=0x3A2A20, style="bald", beard="moustache", shirt=0x8C8474, cut=5, plate=0x5E3A28, bracers=0x5E3A28, belt=0x3A2418, pants=0x3C3A38,
                    high=5, patches=True),
    "noble_thief": dict(skin="fair", hair=0xC09A54, style="long", eyes=0x3E7A6A, shirt=0xD8D2C4, coat=0x5A1E2C, tails=7, sash=0xB08A34, gloves=0x2A1C16, pants=0x2C262A,
                        high=7),
    "green_poncho": dict(skin="brown", hair=0x120D0B, beard="stubble", gear=("bandana", 0xA0702A), shirt=0x8A7A5A, poncho=(0x3E4E32, 0xA08A4A), belt=0x3A281A,
                         pants=0x5A4C38, high=5),
    "sailor": dict(skin="tan", hair=0xB0482A, style="short", beard="full", shirt=0xD0D0C8, stripes=0x2A3E5E, sash=0x8A2F27, cut=7, pants=0x2E3440, high=3, patches=True),
    "shadow": dict(skin="dark", hair=0x0E0B0A, gear=("hood", 0x22302E), mask=0x182220, paint=(0xC8C0B0, "band"), shirt=0x26322F, rig=True, leather=0x2E241C,
                   gloves=0x141A18, sash=0x4A1E1E, pants=0x1E2624, high=6),
    "old_soldier": dict(skin="fair", hair=0xB8B4AC, style="short", beard="moustache", patch=True, shirt=0x5A5E64, weave="mail", sleeves=0x3A4258, plate=0x3A4258,
                        pads=0x7C8086, pads_weave="plain", gloves=0x3E2B1C, belt=0x3E2B1C, pants=0x6A6250, high=6),
}
ARCHERS = {
    "forest_hood": dict(skin="fair", hair=0x50341E, eyes=0x3E6A34, gear=("hood", 0x2E3E24), mask=0x3E3426, shirt=0x4B5334, strap=True, bracers=0x4C3422,
                        gloves=0x2B2018, belt=0x33241A, pants=0x40392A, high=6),
    "crow": dict(skin="pale", hair=0x101014, eyes=0x8A8F96, gear=("hood", 0x1D1D24), mask=0x141418, shirt=0x2A2A32, scarf=0x24242C, strap=True,
                 leather=0x3A2A20, bracers=0x2A1F18, belt=0x211813, pants=0x26262C, high=6),
    "blond_hunter": dict(skin="fair", hair=0xB98E4A, style="messy", beard="stubble", eyes=0x3F70B0, shirt=0x6A5438, vest=0x3B4A2C, strap=True,
                         bracers=0x4C3422, belt=0x33241A, pants=0x4B4030, high=5),
    "rust_scarf": dict(skin="tan", hair=0x2A1A10, style="short", mask=0x8A4A22, shirt=0x3B3A3A, scarf=0x8A4A22, rig=True, gloves=0x2B211B, belt=0x2B1E14,
                       pants=0x3E362E, high=5),
    "blue_bandana": dict(skin="brown", hair=0x120D0B, beard="goatee", gear=("bandana", 0x2B4F7A), shirt=0xB5AA90, neck=True, strap=True, cut=5,
                         bracers=0x5B3A22, belt=0x5B3A22, pants=0x4A3E30, high=5),
    "grey_ranger": dict(skin="fair", hair=0x8F8B84, style="long", beard="full", eyes=0x5C7C94, gear=("hood", 0x55585C), shirt=0x3F444A, coat=0x4A4D52,
                        tails=7, strap=True, belt=0x2B211A, pants=0x33363A, high=5),
    "trapper": dict(skin="tan", hair=0x4A2E18, beard="full", gear=("fur", 0x5E4630), shirt=0x59442F, vest=0x7A6244, vest_weave="fur", strap=True,
                    gloves=0x3E2B1C, belt=0x2B1E14, pants=0x46402E, high=5),
    "scarred": dict(skin="pale", hair=0x6A2A16, style="shaved", scar=True, eyes=0x4A6A4A, shirt=0x4A2A26, plate=0x4F3A29, strap=True, bracers=0x33241A,
                    belt=0x33241A, pants=0x35302C, high=6, knees=True),
    "dune_wrap": dict(skin="brown", hair=0x120D0B, gear=("wrap", 0x9A8A6A), shirt=0x8A7A5C, strap=True, leather=0x46301F, gloves=0x46301F, belt=0x6A2E22,
                      pants=0x5C503C, high=5),
    "leather_cap": dict(skin="fair", hair=0x33231A, style="short", beard="moustache", gear=("cap", 0x4A3322), shirt=0x7A7260, vest=0x5B4028, strap=True,
                        bracers=0x3B2A1C, belt=0x2B1E14, pants=0x3B4450, high=5),
    "one_eye": dict(skin="tan", hair=0x15110F, style="messy", patch=True, beard="stubble", shirt=0x39453A, coat=0x2C2723, tails=5, strap=True,
                    gloves=0x211A16, belt=0x4B3322, pants=0x33302C, high=5),
    "night_thief": dict(skin="dark", hair=0x0E0B0A, gear=("hood", 0x3A2A44), mask=0x241A2C, shirt=0x2C2434, rig=True, leather=0x3A2A20, gloves=0x1B1520,
                        belt=0x1F1814, pants=0x25202A, high=6),
    "painted_scout": dict(skin="tan", hair=0x1A1210, style="mohawk", paint=(0x3A5A2A, "stripes"), shirt=0x5A5234, cut=3, strap=True, bracers=0x3E2C1E, belt=0x3E2C1E,
                          pants=0x46402E, high=5, knees=True),
    "poncho_archer": dict(skin="brown", hair=0x1C1412, style="long", beard="stubble", shirt=0x5E5240, poncho=(0x5A3040, 0xB09058), gloves=0x2E2018, belt=0x2B1E14,
                          pants=0x3A3430, high=5),
    "knot_archer": dict(skin="pale", hair=0x16130F, style="topknot", mask=0x4A1E22, shirt=0x33363E, strap=True, sash=0x4A1E22, bracers=0x211813, pants=0x26282E, high=6),
    "striped_archer": dict(skin="fair", hair=0x8A5A2A, style="messy", shirt=0xC8BE9E, stripes=0x3E5A3A, strap=True, sash=0x5B3A22, bracers=0x5B3A22, pants=0x4A4232, high=5),
    "white_paint": dict(skin="dark", hair=0x0E0B0A, style="shaved", paint=(0xD8D0C0, "half"), shirt=0x4A3A2A, vest=0x2C221A, neck=True, cut=4, strap=True, bracers=0x5B3A22,
                        belt=0x7A2A22, pants=0x3A322A, high=5),
    "red_cloak": dict(skin="fair", hair=0x2A1C14, beard="goatee", gear=("hood", 0x7A2822), shirt=0x3A3634, poncho=(0x7A2822, 0x3A1614), gloves=0x211A16, belt=0x2B1E14,
                      pants=0x302C2A, high=6),
    "silver_fox": dict(skin="fair", hair=0xB8B4AC, style="topknot", beard="full", eyes=0x5C7C94, shirt=0x4A5058, vest=0x6D6152, vest_weave="fur", strap=True,
                       bracers=0x33261C, belt=0x33261C, pants=0x3E424A, high=5),
    "marsh_hunter": dict(skin="tan", hair=0x4A2E18, beard="stubble", gear=("cap", 0x4A5638), mask=0x5A5A3A, shirt=0x6A6844, rig=True, gloves=0x33261C, belt=0x2B1E14,
                         pants=0x4E4A34, high=6, patches=True),
}
# Husks, drowned and strays: the same trade in the desert, on the water and in the snow.
DESERT = {
    "sand_wrap": dict(skin="brown", hair=0x120D0B, gear=("wrap", 0xC2AC7E), shirt=0xAE966A, strap=True, belt=0x8A2F27, pants=0x8A7650, high=4),
    "white_robe": dict(skin="tan", hair=0x20160F, gear=("wrap", 0xD8D0BC), shirt=0x7A5A3A, coat=0xD0C6AE, tails=9, belt=0x5B3A22, pants=0x9A8A6A, high=4),
    "red_nomad": dict(skin="brown", hair=0x120D0B, beard="full", gear=("bandana", 0x9A3A24), shirt=0xC8B68C, vest=0x6E3422, neck=True, cut=6, bracers=0x5B3A22,
                      belt=0xB08A34, pants=0x7A6444, high=4),
    "black_nomad": dict(skin="dark", hair=0x0E0B0A, gear=("wrap", 0x26262E), shirt=0x2C2C34, rig=True, belt=0xB08A34, pants=0x3A342E, high=5, gloves=0x33261C),
    "tomb_robber": dict(skin="tan", hair=0x3A2414, beard="stubble", gear=("hood", 0xA68A56), shirt=0x8E7A54, scarf=0x5A6A6A, rig=True, belt=0x3A281A,
                        pants=0x6A5A40, high=5),
    "sun_brute": dict(skin="tan", hair=0x191414, style="bald", beard="full", scar=True, shirt=0x9A7A4E, cut=3, plate=0x8A6A34, bracers=0x6A4A2A,
                      belt=0x3A281A, pants=0x8C7A58, high=4),
    "sand_poncho": dict(skin="tan", hair=0x20160F, gear=("wrap", 0xB08A5A), shirt=0x9A8258, poncho=(0xC8B080, 0x8A3A24), belt=0x5B3A22, pants=0x8A7650, high=4),
    "gold_paint": dict(skin="brown", hair=0x120D0B, style="mohawk", paint=(0xC89A3A, "stripes"), shirt=0x8E6A3E, cut=2, strap=True, bracers=0x6A4A2A, sash=0x9A3A24,
                       pants=0x7A6444, high=4),
    "striped_nomad": dict(skin="dark", hair=0x0E0B0A, beard="goatee", gear=("bandana", 0xD8D0BC), shirt=0xD0BE94, stripes=0x7A4A2A, sash=0x2E5A6A, pants=0x9A8A6A, high=3),
    "blue_nomad": dict(skin="brown", hair=0x120D0B, gear=("wrap", 0x2E4470), shirt=0x34466A, coat=0x2A3A60, tails=9, belt=0xB08A34, pants=0xA89A78, high=4),
}
RIVER = {
    "river_pirate": dict(skin="fair", hair=0x33231A, beard="full", patch=True, gear=("bandana", 0x2E5A5A), shirt=0x9AA08C, vest=0x33413E, neck=True, cut=6,
                         belt=0x6A2E22, pants=0x34424A, high=5, wet=1),
    "wrecker": dict(skin="pale", hair=0x5A6A5A, style="long", beard="full", eyes=0x3E8A8A, shirt=0x2F4A4E, coat=0x27343A, tails=7, belt=0x3A281A,
                    pants=0x2E3438, high=6, wet=1),
    "oar_man": dict(skin="tan", hair=0x20160F, style="shaved", scar=True, shirt=0x5A6E6A, cut=4, strap=True, bracers=0x3A4A3A, belt=0x3A3A2A, pants=0x4A4E42,
                    high=3, wet=1, patches=True),
    "fog_hood": dict(skin="pale", hair=0x20262A, eyes=0x7FB0B0, gear=("hood", 0x3A5050), mask=0x24302F, shirt=0x33413E, rig=True, leather=0x3A3426,
                     gloves=0x26302C, belt=0x26201A, pants=0x2A3436, high=6, wet=1),
    "fisher": dict(skin="fair", hair=0x8A5A2A, style="messy", beard="stubble", shirt=0xB0A884, scarf=0x2E5A6A, belt=0x4A3A24, pants=0x4A5A5A, high=5, wet=1),
    "deep_diver": dict(skin="brown", hair=0x120D0B, gear=("cap", 0x3E4A3A), mask=0x2E4A44, shirt=0x3A4A44, plate=0x4A5A50, belt=0x8A7A3A, pants=0x2C3A38,
                       high=5, wet=1),
    "striped_pirate": dict(skin="tan", hair=0x20160F, beard="stubble", gear=("bandana", 0x7A2A2A), shirt=0xB8BCA8, stripes=0x2E4A5A, sash=0x7A2A2A, cut=7, pants=0x34424A,
                           high=3, wet=1),
    "kelp_poncho": dict(skin="pale", hair=0x3A4A3A, style="long", shirt=0x3A4A44, poncho=(0x3E5638, 0x8A8A5A), belt=0x3A3426, pants=0x2E3A38, high=5, wet=1),
    "tide_paint": dict(skin="fair", hair=0x22302E, style="topknot", paint=(0x2E7A80, "band"), shirt=0x4A5A54, cut=3, strap=True, bracers=0x33413E, sash=0x2E5A5A,
                       pants=0x2C3A40, high=4, wet=1),
    "captain": dict(skin="tan", hair=0x1A1614, style="long", beard="full", patch=True, shirt=0xC0BCA4, coat=0x4A2428, tails=8, sash=0x9A7A34, pants=0x2A3034, high=7, wet=1),
}
SNOW = {
    "snow_hood": dict(skin="pale", hair=0x3A2A20, eyes=0x5A8AB0, gear=("hood", 0xB8C0C6), mask=0x6A747C, shirt=0x8A949C, strap=True, gloves=0x4A3A2E,
                      belt=0x33261C, pants=0x5C646C, high=6, frost=1),
    "ice_wolf": dict(skin="pale", hair=0xC8C4BC, style="long", beard="full", eyes=0x5A9AC8, shirt=0x4A5058, vest=0xA8A8A4, vest_weave="fur", pads=0xB4B4B0,
                     pads_weave="fur", strap=True, bracers=0x4A3A2E, belt=0x33261C, pants=0x4A4E54, high=6, frost=1),
    "fur_archer": dict(skin="fair", hair=0x5A3A22, beard="full", gear=("fur", 0xC0B8AA), shirt=0x6A5A4A, coat=0x7A6A58, coat_weave="fur", tails=6,
                       strap=True, gloves=0x3A2A20, belt=0x2B1E16, pants=0x4A443E, high=6, frost=1),
    "blue_scarf": dict(skin="fair", hair=0x22181A, style="messy", mask=0x35608A, shirt=0x2E3844, scarf=0x35608A, rig=True, gloves=0x262A30, belt=0x26201C,
                       pants=0x343C46, high=6, frost=1),
    "exile": dict(skin="fair", hair=0x7A3A1C, style="long", beard="full", scar=True, shirt=0x5A5E64, weave="mail", sleeves=0x4A5058, pads=0x8A8A88,
                  pads_weave="fur", strap=True, belt=0x4B3322, pants=0x3E424A, high=6, frost=1),
    "white_mask": dict(skin="pale", hair=0x20202A, gear=("wrap", 0xD0D6DA), shirt=0xA4AEB6, coat=0xC4CCD2, tails=8, strap=True, belt=0x4A4E54, pants=0x7A848C,
                       high=6, frost=1),
    "frost_paint": dict(skin="pale", hair=0xA8A49C, style="mohawk", beard="full", paint=(0x3A6A9A, "stripes"), shirt=0x4A4E54, pads=0x9A9A98, pads_weave="fur", strap=True,
                        bracers=0x3A2E26, belt=0x3A2E26, pants=0x3E424A, high=6, frost=1),
    "grey_poncho": dict(skin="fair", hair=0x33261C, beard="stubble", gear=("fur", 0x8A8278), shirt=0x5A6068, poncho=(0x7A838C, 0x35608A), gloves=0x33261C, belt=0x33261C,
                        pants=0x4A5058, high=6, frost=1),
    "red_mask": dict(skin="pale", hair=0x20202A, gear=("hood", 0x9AA4AC), mask=0x7A2A2A, shirt=0x4A5058, scarf=0x7A2A2A, rig=True, gloves=0x26201C, belt=0x26201C,
                     pants=0x3A4048, high=6, frost=1),
    "black_bear": dict(skin="tan", hair=0x1A1412, style="topknot", beard="full", scar=True, shirt=0x4A4038, coat=0x2A2420, coat_weave="fur", tails=7, strap=True,
                       gloves=0x1E1814, belt=0x4B3322, pants=0x33302E, high=6, frost=1),
}
WITHER = {
    "black_guard": dict(skin="pale", hair=0x0E0D10, eyes=0xB02A1E, gear=("helmet", 0x2B2B31), nasal=True, mask=0x121215, shirt=0x1D1D22, weave="mail", plate=0x34343C,
                        pads=0x34343C, bracers=0x26262C, belt=0x3A1512, pants=0x17171B, high=6, gloves=0x101013),
    "soot_hood": dict(skin="dark", hair=0x0E0B0A, eyes=0xC8501E, gear=("hood", 0x1A1A1F), mask=0x0F0F12, shirt=0x202026, coat=0x17171C, tails=9, strap=True, belt=0x4A1A14,
                      pants=0x141418, high=6, gloves=0x0E0E10),
    "ember_brute": dict(skin="dark", hair=0x0E0B0A, style="mohawk", beard="full", eyes=0xC8501E, paint=(0x7A1E16, "half"), shirt=0x1B1B1F, vest=0x24242A, pads=0x2C2C33,
                        bracers=0x26262C, belt=0x5A1E16, pants=0x1A1A1E, high=5, cut=4),
    "ash_raider": dict(skin="pale", hair=0x15141A, style="long", beard="stubble", eyes=0x9A2A1E, scar=True, shirt=0x2A2A30, coat=0x1A1A1F, coat_weave="fur", tails=8,
                       belt=0x3A1512, pants=0x17171B, high=6, gloves=0x0E0E10),
    "black_wrap": dict(skin="dark", hair=0x0E0B0A, gear=("wrap", 0x1C1C21), shirt=0x17171B, scarf=0x5A1A14, rig=True, leather=0x2A1C18, belt=0x3A1512, pants=0x141418, high=6,
                       gloves=0x0E0E10),
    "coal_knight": dict(skin="tan", hair=0x15141A, beard="full", gear=("helmet", 0x222227), shirt=0x26262C, weave="mail", coat=0x1E1E23, scarf=0x4A1612, strap=True,
                        belt=0x2A2A30, pants=0x17171B, high=7, gloves=0x1A1A1E),
}
GROUPS = {"wither_skeleton": ("skeleton/wither_skeleton", WITHER), "zombie": ("zombie/zombie", RAIDERS), "husk": ("zombie/husk", DESERT), "drowned": ("zombie/drowned", RIVER),
          "skeleton": ("skeleton/skeleton", ARCHERS), "stray": ("skeleton/stray", SNOW)}


def merged(a):
    """Without a model mod only the inner layer is drawn, so it gets everything except the headgear."""
    out = a.copy()
    for name, (u, v, w, h, d) in BOX.items():
        if not name.endswith("+") and name != "head":
            pu, pv = BOX[name + "+"][:2]
            part, over = out[v:v + d + h, u:u + 2 * (w + d)], a[pv:pv + d + h, pu:pu + 2 * (w + d)]
            m = over[..., 3] > 0
            part[m] = over[m]
    return out


def thin(a):
    """The 64x32 layout of the vanilla skeleton. Its narrow limbs read a part of the usual limbs, including the empty corners."""
    out = merged(a)[:32].copy()
    for u in (0, 40):
        for corner in (out[16:20, u:u + 4], out[16:20, u + 12:u + 16]):
            corner[:] = out[20:21, u + 4:u + 8]
    return out


def save(image, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(image).save(path, optimize=True)


def box(part, layer=False):
    """Boxes of the player model in the format of OptiFine and EMF."""
    limb = {"head": ([-4, 24, -4], [0, -24, 0], "head"), "body": ([-4, 12, -2], [0, -24, 0], "body"), "right_arm": ([-8, 12, -2], [5, -22, 0], "rarm"),
            "left_arm": ([4, 12, -2], [-5, -22, 0], "larm"), "right_leg": ([-3.9, 0, -2], [1.9, -12, 0], "rleg"), "left_leg": ([-0.1, 0, -2], [-1.9, -12, 0], "lleg")}
    at, move, region = limb[part]
    u, v, w, h, d = BOX[region]
    boxes = [{"coordinates": [*at, w, h, d], "textureOffset": [u, v]}]
    if part != "head":
        u, v = BOX[region + "+"][:2]
        boxes.append({"coordinates": [*at, w, h, d], "textureOffset": [u, v], "sizeAdd": 0.27})
    return {"part": part, "id": part, "invertAxis": "xy", "translate": move, "boxes": boxes}


def model(name, texture=None, arms=False):
    parts = [box(p) for p in ("head", "body", "right_arm", "left_arm", "right_leg", "left_leg")]
    parts.append({"part": "headwear", "id": "headwear", "invertAxis": "xy", "translate": [0, -24, 0],
                  "boxes": [{"coordinates": [-4, 24, -4, 8, 8, 8], "textureOffset": [32, 0], "sizeAdd": 0.5}]})
    if arms:
        # Zombies hold both arms forward. In exactly this pose, and in no other, bandits lower them; everything that comes from
        # Better Combat, Better Mob Combat or a swimming or throwing drowned has another angle and stays as it is.
        animation = {}
        for arm, sign, phase in (("right_arm", -1, "+pi"), ("left_arm", 1, "")):
            zombie = f"abs({arm}.ry-({sign * 0.1}))<0.004&&{arm}.rx<-1.2"
            swing = f"cos(limb_swing*0.6662{phase})*limb_speed*0.7+sin(age*0.067)*0.04"
            animation[f"{arm}.rx"] = f"if({zombie},if({arm}.rx<-1.8,-0.75,{swing}),{arm}.rx)"
        parts[0]["animations"] = [animation]
    data = {"credit": "Bandits resource pack", "textureSize": [64, 64], "models": parts}
    if texture:
        data["texture"] = texture
    path = MC / f"optifine/cem/{name}.jem"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1))


def main():
    for old in (MC / "textures/entity", MC / "optifine"):
        shutil.rmtree(old, ignore_errors=True)
    sheet = []
    for mob, (path, skins) in GROUPS.items():
        folder, file = path.split("/")
        slim = mob in ("skeleton", "stray", "wither_skeleton")
        # Children of a zombie are grown-up bandits of small height; the bearded ones stay out.
        young = [i for i, o in enumerate(skins.values(), 1) if o.get("beard") in (None, "stubble")]
        for i, (name, options) in enumerate(skins.items(), 1):
            image = paint(name, options)
            sheet.append((mob, name, image))
            number = "" if i == 1 else str(i)
            base = MC / "textures/entity" if i == 1 else MC / "optifine/random/entity"
            save(thin(image) if slim else merged(image), base / folder / f"{file}{number}.png")
            if slim:
                save(image, base / folder / f"bandit_{file}{number}.png")
        rules = f"skins.1=1-{len(skins)}\n"
        if mob in ("zombie", "husk", "drowned"):
            rules = f"skins.1={' '.join(map(str, young))}\nbaby.1=true\nskins.2=1-{len(skins)}\n"
        for f in ([file, f"bandit_{file}"] if slim else [file]):
            (MC / f"optifine/random/entity/{folder}/{f}.properties").write_text(rules)
        model(mob, f"textures/entity/{folder}/bandit_{file}.png" if slim else None, arms=not slim)
    empty = np.zeros((64, 64, 4), np.uint8)
    save(empty, MC / "textures/entity/zombie/drowned_outer_layer.png")
    save(empty[:32], MC / "textures/entity/skeleton/stray_overlay.png")
    return sheet


def preview(sheet, path, scale=6):
    """Front and back view of every skin."""
    cols = 8
    cell = 36
    out = Image.new("RGBA", (cols * cell * scale, (len(sheet) + cols - 1) // cols * 36 * scale), (92, 104, 118, 255))
    for n, (_, _, a) in enumerate(sheet):
        s = Skin("x")
        s.a = a
        for side, dx in (("front", 1), ("back", 19)):
            for layer in ("", "+"):
                flip = side == "back"
                for part, x, y in (("head", 4, 0), ("body", 4, 8), ("larm" if flip else "rarm", 0, 8), ("rarm" if flip else "larm", 12, 8),
                                   ("lleg" if flip else "rleg", 4, 20), ("rleg" if flip else "lleg", 8, 20)):
                    fx, fy, w, h = s.face(part + layer, side)
                    piece = Image.fromarray(a[fy:fy + h, fx:fx + w]).resize((w * scale, h * scale), 0)
                    out.alpha_composite(piece, ((n % cols * cell + dx + x) * scale, (n // cols * 36 + 2 + y) * scale))
    out.save(path)


if __name__ == "__main__":
    import sys
    skins = main()
    if len(sys.argv) > 1:
        preview(skins, sys.argv[1])
    print(len(skins), "skins")
