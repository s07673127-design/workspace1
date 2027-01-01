#!/usr/bin/env python3
"""Paints what the player layout of generate_skins.py does not cover: dwarf bandits, cannibals, the jungle bandit, heads of Spartan Weaponry and the
dead bandits that replace the skeleton decorations of Realm RPG. The boxes here are the ones in Meshes.java. Run it after generate_skins.py."""
import sys
import zlib
import numpy as np
from PIL import Image
import generate_skins as g
from generate_skins import Skin, paint, rgb, save, merged, thin, tone

ASSETS = g.PACK / "assets"
DWARF = {"torso": (0, 0, 10, 12, 8), "torso+": (36, 0, 10, 12, 8), "head": (0, 20, 8, 7, 8), "head+": (32, 20, 8, 7, 8), "beard": (64, 20, 8, 7, 2),
         "nose": (84, 20, 2, 2, 2), "arm": (0, 36, 4, 12, 5), "arm+": (18, 36, 4, 12, 5), "leg": (36, 36, 5, 9, 5), "boot": (56, 36, 5, 5, 5),
         "horn": (76, 36, 2, 4, 2), "hammer": (72, 0, 6, 6, 10), "handle": (104, 0, 1, 14, 1), "pack": (0, 56, 10, 9, 6), "barrel": (32, 56, 10, 11, 10),
         "crown": (72, 56, 8, 3, 8), "cape": (72, 68, 12, 16, 1), "king": (0, 80, 14, 16, 8), "king+": (44, 80, 14, 16, 8)}
BRUTE = {"body": (0, 0, 20, 14, 22), "head": (84, 0, 8, 8, 8), "jaw": (84, 16, 8, 2, 5), "arm": (0, 36, 8, 24, 8), "leg": (32, 36, 8, 15, 6),
         "shoulder": (60, 36, 10, 7, 10), "stake": (0, 68, 2, 18, 2), "skull": (8, 68, 6, 6, 6), "hair": (32, 68, 8, 10, 2), "cloth": (52, 68, 12, 9, 1),
         "bone": (80, 68, 2, 12, 2)}


class Part(Skin):
    """A skin with boxes of its own on 128x128 pixels."""
    def __init__(self, seed, boxes):
        super().__init__(seed)
        self.a = np.zeros((128, 128, 4), np.uint8)
        self.boxes = boxes

    def face(self, part, side):
        u, v, w, h, d = self.boxes[part]
        return {"right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h),
                "back": (u + 2 * d + w, v + d, w, h), "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d)}[side]


def dwarf(name, o):
    s = Part("dwarf " + name, DWARF)
    skin, hair = g.SKIN[o.get("skin", "fair")], o.get("hair", 0x5B2E17)
    leather = o.get("leather", 0x4C3422)
    all_sides = "top bottom"
    for part in ("head", "arm", "nose"):
        s.fill(part, skin, cloth="plain", caps=all_sides)
    for side in ("front", "left", "right"):          # a red nose
        for x in range(2):
            s.px("nose", side, x, 1, skin, -0.9)
    # face: deep eyes under heavy brows
    for x in (1, 2, 5, 6):
        s.px("head", "front", x, 2, hair, -0.3)
        s.px("head", "front", x, 1, skin, -0.6)
    for white, iris in ((1, 2), (6, 5)):
        s.px("head", "front", white, 3, 0xF2EEE8)
        s.px("head", "front", iris, 3, o.get("eyes", 0x3C6FC4))
    for x in (0, 7, 1, 6):
        s.px("head", "front", x, 4, skin, -0.7)
    # hair and the sides of the beard
    s.fill("head", hair, 0, 7, ("back",), cloth="fur", caps="top")
    for side, front in (("right", lambda x: 7 - x), ("left", lambda x: x)):
        for x in range(8):
            for y in range(7):
                if front(x) > 2 or y > 3 or y < 1:
                    s.px("head", side, x, y, hair, s.r.normal(-0.3, 0.8))
    for x in range(8):
        for y in range(5, 7):
            s.px("head", "front", x, y, hair, s.r.normal(-0.3, 0.5))
    s.px("head", "front", 3, 5, 0x5A2A22)
    s.px("head", "front", 4, 5, 0x5A2A22)
    # the beard, in braids with rings or ragged
    s.fill("beard", hair, cloth="fur", caps=all_sides)
    for x in range(8):
        s.px("beard", "front", x, 0, hair, 1.1 + s.r.normal(0, 0.4))
    gone = {"braids": [(0, 4), (7, 4), (0, 5), (7, 5), (0, 6), (7, 6), (3, 5), (4, 5), (3, 6), (4, 6)], "ragged": [(0, 5), (0, 6), (2, 6), (5, 6), (7, 4), (7, 5), (7, 6)],
            "fork": [(3, 4), (4, 4), (3, 5), (4, 5), (2, 6), (3, 6), (4, 6), (5, 6), (0, 6), (7, 6)]}[o.get("beard", "ragged")]
    for side in ("front", "back"):
        for x, y in gone:
            s.clear("beard", side, x, y)
    for side in ("left", "right"):
        for x in range(2):
            for y in range(4, 7):
                s.clear("beard", side, x, y)
    for x in range(8):
        for y in range(2):
            s.clear("beard", "bottom", x, y)
    if o.get("beard") in ("braids", "fork"):
        for x in (1, 2, 5, 6):
            s.px("beard", "front", x, 4, 0xB08A34, 0.6 - x % 2)
    if o.get("scar"):
        for x, y in ((5, 1), (5, 2), (6, 4)):
            s.px("head", "front", x, y, 0x9C4A3E, 0.4)
    if o.get("patch"):
        for x in range(8):
            s.px("head", "front", x, 1 + (x > 3), 0x1C1614)
        for x, y in ((5, 3), (6, 3), (5, 4), (6, 4)):
            s.px("head", "front", x, y, 0x1C1614, 0.4)
    # headgear on the outer layer
    gear, c = o.get("gear", (None, 0))
    if gear == "hood":
        s.fill("head+", c, caps="top", sides=("right", "left", "back"))
        for x in range(8):
            s.px("head+", "front", x, 0, c, 0.5)
            s.px("head", "front", x, 0, c, -2.2)
        for y in range(7):
            for x in (0, 7):
                s.px("head+", "front", x, y, c, s.r.normal(0.3, 0.4))
    elif gear == "helmet":
        s.fill("head+", c, 0, 2, caps="top", cloth="plain")
        s.fill("head+", c, 2, 5, ("right", "left", "back"), cloth="mail")
        s.ring("head+", 1, tone(c, -1.8))
        for y in (2, 3):
            s.px("head+", "front", 3, y, c, 0.8)
            s.px("head+", "front", 4, y, c, -0.4)
        for side in ("right", "left", "front", "back"):
            for x in range(1, 8, 3):
                s.px("head+", side, x, 1, c, 1.8)
        s.fill("horn", 0xD8CDB4, cloth="plain", caps=all_sides)
        s.ring("horn", 3, 0x8A7A5A)
    elif gear == "bandana":
        s.fill("head+", c, 0, 2, caps="top")
        for x, y in ((3, 2), (4, 2), (3, 3), (4, 4)):
            s.px("head+", "back", x, y, c, 0.4)
    elif gear == "cap":
        s.fill("head+", c, 0, 2, caps="top", cloth="leather")
        s.fill("head+", c, 2, 5, ("right", "left"), 2, 6, cloth="fur")
        s.ring("head+", 1, tone(c, -1.6))
    if "crown" in o:
        s.fill("crown", o["crown"], cloth="plain", caps="top")
        for side in ("front", "back", "left", "right"):
            for x in range(8):
                if x % 2:
                    s.clear("crown", side, x, 0)
                if x % 3 == 1:
                    s.px("crown", side, x, 1, 0x9A2420, 1)
        for x in range(8):
            for y in range(8):
                s.clear("crown", "top", x, y)
    # clothes
    shirt, weave = o["shirt"], o.get("weave", "cloth")
    for torso in ("torso", "king"):
        w, h = s.boxes[torso][2:4]
        s.fill(torso, shirt, cloth=weave, caps=all_sides)
        coat, kind = o.get("coat", leather), o.get("coat_weave", "leather")
        s.fill(torso + "+", coat, 0, h - 2, ("right", "left", "back"), cloth=kind)
        s.fill(torso + "+", coat, 0, h - 2, ("front",), 0, w // 2 - 2, cloth=kind)
        s.fill(torso + "+", coat, 0, h - 2, ("front",), w // 2 + 2, w, cloth=kind)
        for side in ("right", "left", "back"):
            for x in range(s.face(torso + "+", side)[2]):
                if s.r.random() < 0.4:
                    s.clear(torso + "+", side, x, h - 3)
        belt = o.get("belt", 0x2A1D14)
        s.ring(torso, h - 3, belt, 0.3)
        s.ring(torso, h - 2, belt, -0.6)
        for x in (w // 2 - 1, w // 2):
            for y in (h - 3, h - 2):
                s.px(torso, "front", x, y, 0xB08A34, 1 - (x + y) % 2)
        if o.get("strap"):
            for i in range(h - 3):
                x = w - 2 - int(i * (w - 3) / (h - 3))
                for layer in (torso, torso + "+"):
                    for dx in (0, 1):
                        s.px(layer, "front", x + dx, i, leather, 0.8 - dx * 1.4)
                        s.px(layer, "back", w - 1 - x - dx, i, leather, 0.8 - dx * 1.4)
    s.fill("arm", o.get("sleeves", shirt), 0, o.get("cut", 9), caps="top", cloth=weave if weave != "mail" else "cloth")
    s.fill("arm+", o.get("pads", o.get("coat", leather)), 0, 4, caps="top", cloth=o.get("pads_weave", "leather"))
    s.fill("arm+", leather, 7, 10, cloth="leather")
    s.ring("arm+", 8, tone(leather, 1.2))
    if "gloves" in o:
        s.fill("arm", o["gloves"], 9, 12, caps="bottom", cloth="leather")
    s.fill("leg", o.get("pants", 0x3A3228), caps=all_sides)
    s.fill("boot", o.get("boots", 0x241A14), caps=all_sides, cloth="leather")
    s.ring("boot", 0, o.get("fur", 0x8A7A62), 0.4)
    s.ring("boot", 4, 0x15100D)
    # things they carry
    s.fill("hammer", 0x5A5C62, cloth="plain", caps=all_sides)
    for side in ("front", "back", "left", "right"):
        w, h = s.face("hammer", side)[2:]
        for x in range(w):
            s.px("hammer", side, x, 0, 0x5A5C62, 1.6)
            s.px("hammer", side, x, h - 1, 0x5A5C62, -1.8)
    for x in (4, 5):
        for side in ("left", "right"):
            for y in range(6):
                s.px("hammer", side, x, y, 0x6A4A2A, s.r.normal(0, 0.5))
    s.fill("handle", 0x6A4A2A, cloth="plain", caps=all_sides)
    s.fill("pack", 0x7A6242, cloth="knit", caps=all_sides)
    for side in ("front", "back"):
        for y in range(9):
            for x in (2, 7):
                s.px("pack", side, x, y, 0x3A281A, 0.5)
    for x, c in ((4, 0xE0B83A), (5, 0x4AA88A), (6, 0xE0B83A), (3, 0xB8BCC4)):
        s.px("pack", "top", x, 2 + x % 2, c, 1)
    s.fill("barrel", 0x7A5632, cloth="plain", caps=all_sides)
    for side in ("front", "back", "left", "right"):
        for x in range(0, 10, 3):
            for y in range(11):
                s.px("barrel", side, x, y, 0x7A5632, -1.6)
    for y in (1, 9):
        s.ring("barrel", y, 0x4A4C52, 0.6)
    for x, y in ((4, 4), (5, 4), (3, 5), (4, 5), (5, 5), (6, 5), (4, 6), (5, 6)):     # a skull warns: powder
        s.px("barrel", "front", x, y, 0xE4DCC8 if (x, y) not in ((4, 5), (5, 5)) else 0x1A1410)
    c = o.get("cape", 0x5A1E1C)
    s.fill("cape", c, caps=all_sides)
    s.ring("cape", 0, 0xC8BEA8, 0.6)
    s.ring("cape", 1, 0xC8BEA8, -0.4)
    for side in ("front", "back"):
        for x in range(12):
            for y in range(13, 16):
                if s.r.random() < 0.25 * (y - 12):
                    s.clear("cape", side, x, y)
    return s.a


DWARFS = {
    "villager": [dict(hair=0x8A3A1C, beard="ragged", gear=("bandana", 0x7A2A22), shirt=0x8A7A5C, coat=0x4A3826, strap=True),
                 dict(skin="tan", hair=0x2A1C14, beard="fork", gear=("hood", 0x35402A), shirt=0x5A4A34, coat=0x3A4228, coat_weave="cloth", patch=True),
                 dict(hair=0xB98E4A, beard="braids", shirt=0x6A3A2A, coat=0x54402A, coat_weave="fur", scar=True)],
    "guard": [dict(hair=0xA8501E, beard="braids", gear=("helmet", 0x6A6E76), shirt=0x50545C, weave="mail", coat=0x3A2A20, pads=0x6A6E76, pads_weave="plain", gloves=0x2A1F18),
              dict(skin="pale", hair=0x8A8884, beard="fork", gear=("helmet", 0x54504A), shirt=0x45484E, weave="mail", coat=0x43301F, coat_weave="fur", pads=0x54504A,
                   pads_weave="plain", scar=True, gloves=0x2A1F18),
              dict(skin="tan", hair=0x1C1512, beard="ragged", gear=("helmet", 0x7A5A34), shirt=0x3E4046, weave="mail", coat=0x5A2420, coat_weave="cloth", pads=0x7A5A34,
                   pads_weave="plain", patch=True, gloves=0x2A1F18)],
    "blacksmith": [dict(skin="tan", hair=0x241A16, beard="ragged", gear=("bandana", 0x33261C), shirt=0xA89A80, cut=3, coat=0x33241A, gloves=0x2A1C14),
                   dict(hair=0x9A4420, beard="fork", shirt=0x6A5A48, cut=4, coat=0x43301F, gloves=0x1E1612, scar=True)],
    "innkeeper": [dict(hair=0xB98E4A, beard="ragged", gear=("cap", 0x5A4630), shirt=0x9A8A6A, coat=0x3A2C22, strap=True),
                  dict(skin="tan", hair=0x3A2216, beard="braids", gear=("hood", 0x3A2A2A), shirt=0x5A3A2A, coat=0x2C2422, gloves=0x1E1612)],
    "jeweler": [dict(skin="pale", hair=0x8A8884, beard="braids", gear=("cap", 0x5A2A3A), shirt=0x7A6A4A, coat=0x4A2C3A, coat_weave="cloth", strap=True),
                dict(hair=0x6A2E16, beard="fork", gear=("hood", 0x2C3A44), shirt=0x8A7A5C, coat=0x2C3A44, coat_weave="cloth", patch=True)],
    "king": [dict(hair=0x8A3A1C, beard="braids", crown=0xC49A34, shirt=0x3E4046, weave="mail", coat=0x43301F, coat_weave="fur", pads=0x8A7A62, pads_weave="fur", scar=True,
                  gloves=0x2A1F18, cape=0x6A1E1C)]}

BONE, BLOOD = 0xDCD2B8, 0x6E1A14


def blood(s, parts, amount):
    for part in parts:
        for side in ("front", "left", "right", "back"):
            w, h = s.face(part, side)[2:]
            for _ in range(int(w * h * amount)):
                x, y = s.r.integers(0, w), s.r.integers(0, h)
                for i in range(s.r.integers(1, 4)):
                    s.px(part, side, x, y + i, BLOOD, s.r.normal(-0.2, 0.6))


def cannibal(name, o):
    a = paint(name, o)
    s = Skin("cannibal " + name)
    s.a = a
    # a mouth full of filed teeth, smeared with blood, and dark holes around pale eyes
    for x in range(1, 7):
        s.px("head", "front", x, 6, 0xE8E0CC if x % 2 else 0x3A0F0C)
    for x in range(8):
        if x in (1, 2, 5, 6) or s.r.random() < 0.6:
            s.px("head", "front", x, 7, BLOOD, s.r.normal(0, 0.5))
    for x in (1, 2, 5, 6):
        s.px("head", "front", x, 3, 0x241814)
        s.px("head", "front", x, 5, 0x3A2622)
    for x in (1, 6):
        s.px("head", "front", x, 4, 0xE6E2B8)
    for x in (2, 5):
        s.px("head", "front", x, 4, 0x14100E)
    # a necklace of finger bones
    for x in range(8):
        s.px("body+", "front", x, 1 + (1 < x < 6), 0x2A1C14)
        if x % 2 == 0:
            s.px("body+", "front", x, 2 + (1 < x < 6), BONE, 1)
            s.px("body+", "front", x, 3 + (1 < x < 6), BONE)
    blood(s, ("rarm", "larm"), 0.05)
    for arm in ("rarm", "larm"):
        for side in ("front", "left", "right", "back"):
            for x in range(4):
                s.px(arm, side, x, 11, BLOOD, s.r.normal(-0.2, 0.5))
        s.ring(arm, 7, BONE if name != "chalk_face" else 0x3A2A1C, 0.2)
    return s.a


CANNIBALS = {
    "chalk_face": dict(skin="pale", hair=0x1A1412, style="messy", shirt=0x6A5238, weave="fur", cut=2, paint=(0xD8D4C8, "band"), belt=0x3A281A, pants=0x54402C, high=0, knees=False),
    "bone_eater": dict(skin="fair", hair=0x3A2A1E, style="long", shirt=0x4A3A2A, weave="fur", cut=1, paint=(0x7A1E16, "stripes"), belt=0x2A1C14, pants=0x3E3022, high=0),
    "cave_mohawk": dict(skin="brown", hair=0x120D0B, style="mohawk", shirt=0x5A4630, weave="fur", cut=1, paint=(0xC8C4B4, "half"), belt=0x3A281A, pants=0x4A3A28, high=0),
    "bald_gnawer": dict(skin="pale", hair=0x2A2018, style="bald", scar=True, shirt=0x3E3226, weave="fur", cut=2, paint=(0x26201A, "stripes"), belt=0x2A1C14, pants=0x4A3C2C, high=0),
    "grey_hermit": dict(skin="pale", hair=0x8A867E, style="long", beard="stubble", shirt=0x54483A, weave="fur", cut=1, belt=0x3A281A, pants=0x46382A, high=0)}


def brute(seed, wounds=0.0, dusty=False):
    s = Part("brute", BRUTE)
    skin = 0xB98C6C if not dusty else 0x8E867C
    hide, hair = (0x5A4630, 0x1A1412) if not dusty else (0x6A6258, 0x5A544C)
    for part in ("body", "head", "jaw", "arm", "leg"):
        s.fill(part, skin, cloth="plain", caps="top bottom")
    # the hide over back and hips
    s.fill("body", hide, cloth="fur", sides=(), caps="top")
    for side in ("right", "left", "back"):
        w, h = s.face("body", side)[2:]
        for x in range(w):
            for y in range(s.r.integers(4, 8)):
                s.px("body", side, x, y, hide, s.r.normal(0, 0.8))
    # chest, belly and war paint
    for y in range(3, 12):
        s.px("body", "front", 9, y, skin, -1.3)
        s.px("body", "front", 10, y, skin, -1.0)
    for x in range(3, 17):
        s.px("body", "front", x, 6 if 5 < x < 14 else 5, skin, -1.2)
    paintc = 0xD8D4C8 if not dusty else 0xA8A298
    for x in (2, 3, 16, 17):
        for y in range(1, 12, 2):
            s.px("body", "front", x, y, paintc, s.r.normal(0, 0.4))
    # face
    s.fill("head", hair, cloth="fur", sides=("back",), caps="top")
    for side in ("left", "right"):
        for x in range(8):
            for y in range(3):
                s.px("head", side, x, y, hair, s.r.normal(0, 0.7))
    for x in range(8):
        s.px("head", "front", x, 0, hair, s.r.normal(0, 0.5))
        s.px("head", "front", x, 2, paintc, s.r.normal(0, 0.4))
    for x in (1, 2, 5, 6):
        s.px("head", "front", x, 3, 0x1A1210)
        s.px("head", "front", x, 4, 0x3A2622)
    for x in (2, 5):
        s.px("head", "front", x, 3, 0xE8C83A if not dusty else 0x4A443C)
    for x in range(1, 7):
        s.px("head", "front", x, 6, 0x3A0F0C)
        s.px("head", "front", x, 7, BONE if x % 2 else 0x3A0F0C)
        s.px("jaw", "front", x, 0, BONE if x % 2 == 0 else 0x3A0F0C)
    for x in (0, 7):
        s.px("head", "front", x, 6, BLOOD)
    # arms: bone rings and bloody fists
    for y in (9, 10):
        s.ring("arm", y, 0x3A281A)
    for side in ("front", "back", "left", "right"):
        for x in range(0, 8, 2):
            s.px("arm", side, x, 11, BONE, 0.8)
            s.px("arm", side, x, 12, BONE)
        for x in range(8):
            for y in range(20, 24):
                if s.r.random() < (y - 18) * 0.17:
                    s.px("arm", side, x, y, BLOOD if not dusty else skin, s.r.normal(-0.3, 0.6))
    s.fill("leg", hide, 0, 6, cloth="fur", caps="top")
    s.fill("shoulder", hide, cloth="fur", caps="top bottom")
    for side in ("front", "back", "left", "right"):
        for x in range(10):
            for y in range(4, 7):
                if s.r.random() < 0.3 * (y - 3):
                    s.clear("shoulder", side, x, y)
    for x in range(10):
        for y in range(10):
            s.clear("shoulder", "bottom", x, y)
    s.fill("stake", 0x5A4028, cloth="plain", caps="top bottom")
    s.fill("bone", BONE, cloth="plain", caps="top bottom")
    s.fill("skull", BONE, cloth="plain", caps="top bottom")
    for x in (1, 4):
        for y in (2, 3):
            s.px("skull", "front", x, y, 0x1A1410)
    s.px("skull", "front", 2, 4, 0x3A3026)
    for x in range(1, 5):
        s.px("skull", "front", x, 5, BONE if x % 2 else 0x3A3026, -0.5)
    s.fill("hair", hair, cloth="fur", caps="top bottom")
    s.fill("cloth", hide, cloth="fur", caps="top bottom")
    for side in ("front", "back"):
        for x in range(12):
            for y in range(6, 9):
                if s.r.random() < 0.3 * (y - 5):
                    s.clear("cloth", side, x, y)
    if wounds:
        blood(s, ("body", "arm", "head", "leg"), wounds)
    return s.a


JUNGLE = {"vine_hood": dict(skin="tan", hair=0x20160F, gear=("hood", 0x1F5A3C), mask=0x2A3A22, shirt=0x3A5A32, vest=0x2E4A2A, vest_weave="fur", strap=True, bracers=0x4C3422, belt=0x33241A,
                            pants=0x3A3A26, high=5),
          "leaf_scout": dict(skin="brown", hair=0x120D0B, paint=(0x2E6A3A, "stripes"), gear=("bandana", 0x2E7A4A), shirt=0x5A6A3A, coat=0x24503A, coat_weave="fur", tails=6, belt=0x3A281A,
                             pants=0x3E3A28, high=5),
          "moss_archer": dict(skin="fair", hair=0x50341E, style="messy", beard="stubble", shirt=0x6A6240, scarf=0x1F6A4A, rig=True, belt=0x3A281A, pants=0x3A4230, high=6)}


def head_block(a):
    """Head and hat of a skin in the 32x32 layout of the heads of Spartan Weaponry."""
    out = np.zeros((32, 32, 4), np.uint8)
    out[:16] = a[:16, :32]
    out[16:] = a[:16, 32:]
    return out


def dead(name, o):
    """Somebody who has been lying there for a while: pale, eyes closed."""
    a = paint(name, o)
    s = Skin("dead " + name)
    s.a = a
    skin = tone(g.SKIN[o.get("skin", "fair")], -0.4) * 0.75 + rgb(0x8A9088) * 0.25
    if "mask" not in o:
        for x in (3, 4):
            s.px("head", "front", x, 6, 0x5A3A34)
    for x in (1, 2, 5, 6):
        s.px("head", "front", x, 4, skin, -1.6)
    return s.a


def bust(a):
    """A 16x16 picture of head and shoulders."""
    a = merged(a)
    out = np.zeros((16, 16, 4), np.uint8)
    out[4:12, 4:12] = a[8:16, 8:16]
    out[12:16, 4:12] = a[20:24, 20:28]
    out[12:16, 2:4] = a[20:24, 44:46]
    out[12:16, 12:14] = a[20:24, 46:48]
    return out


def main():
    shown = []
    for kind, skins in DWARFS.items():
        for i, o in enumerate(skins, 1):
            image = dwarf(f"{kind}{i}", o)
            shown.append((f"{kind}{i}", image))
            save(image, ASSETS / f"bandits/textures/entity/dwarf/{kind}{i}.png")
    for i, (name, o) in enumerate(CANNIBALS.items(), 1):
        image = cannibal(name, o)
        shown.append((name, image))
        save(image, ASSETS / f"bandits/textures/entity/cannibal/cannibal{i}.png")
    for name, options in (("berserker", {}), ("half_damaged_berserker", {"wounds": 0.012}), ("high_damaged_berserker", {"wounds": 0.035}), ("stationary_berserker", {"dusty": True})):
        image = brute(name, **options)
        shown.append((name, image))
        save(image, ASSETS / f"galosphere/textures/entity/berserker/{name}.png")
    for i, (name, o) in enumerate(JUNGLE.items(), 1):
        save(paint(name, o), ASSETS / f"bandits/textures/entity/jungle/jungle{i}.png")
    save(head_block(paint("river_pirate", g.RIVER["river_pirate"])), ASSETS / "spartanweaponry/textures/entity/skull/drowned_head.png")
    save(head_block(paint("snow_hood", g.SNOW["snow_hood"])), ASSETS / "spartanweaponry/textures/entity/skull/stray_skull.png")
    # the mod lays these over the textures of Realm RPG, so bows, cacti and arrows of the decorations stay
    for kind, name, group in (("common1", "forest_hood", g.ARCHERS), ("common2", "blond_hunter", g.ARCHERS), ("common3", "red_scarf", g.RAIDERS), ("desert", "red_nomad", g.DESERT),
                              ("river", "fisher", g.RIVER), ("snow", "fur_archer", g.SNOW), ("dark", "ash_raider", g.WITHER)):
        save(thin(dead(name, group[name])), ASSETS / f"bandits/textures/dead/{kind}.png")
    for base, name, group in (("adventurer", "forest_hood", g.ARCHERS), ("stray", "fur_archer", g.SNOW), ("wither", "ash_raider", g.WITHER)):
        save(bust(paint(name, group[name])), ASSETS / f"realmrpg_skeletons/textures/block/{base}_skeleton_base.png")
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (6 * 330, (len(shown) + 5) // 6 * 330), (90, 90, 140, 255))
        for n, (_, a) in enumerate(shown):
            im = Image.fromarray(a)
            k = 320 // im.width
            im = im.resize((im.width * k, im.height * k), 0)
            sheet.alpha_composite(im, (n % 6 * 330, n // 6 * 330))
        sheet.save(sys.argv[1])
    print(len(shown), "more")


if __name__ == "__main__":
    main()
