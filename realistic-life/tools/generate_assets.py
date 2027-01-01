#!/usr/bin/env python3
"""Generates textures, models and data files of Realistic Life:  python3 tools/generate_assets.py  (numpy, Pillow)"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

RES = Path(__file__).resolve().parent.parent / "src/main/resources"
A, D = RES / "assets/realisticlife", RES / "data/realisticlife"
LINEN, LINEN_D, HEM = (203, 189, 158), (170, 153, 120), (128, 108, 78)
WOOL, WOOL_D, LEATHER = (92, 98, 118), (70, 75, 94), (62, 42, 28)
TUNIC, TUNIC_D, TRIM = (96, 112, 72), (72, 86, 54), (196, 168, 96)


def put(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def save(name, img):
    path = A / f"textures/{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(img.astype(np.uint8), "RGBA").save(path, optimize=True)


def canvas(h, w=None):
    return np.zeros((h, w or h, 4), float)


def fill(img, x, y, w, h, color, seed=0, grain=7):
    """Woven fabric: a checker of two tones and a little noise."""
    r = np.random.default_rng(seed + x * 71 + y * 13)
    yy, xx = np.mgrid[y:y + h, x:x + w]
    tone = ((xx + yy) % 2 * 2 - 1) * grain * 0.4 + r.normal(0, grain * 0.5, (h, w))
    img[y:y + h, x:x + w, :3] = np.clip(np.array(color)[None, None] + tone[..., None], 0, 255)
    img[y:y + h, x:x + w, 3] = 255


def dirt(img, stage, seed):
    """Stages 2 to 5 cover more and more of the same garment with earthy stains; its cut never changes."""
    if stage == 1:
        return img
    out = img.copy()
    h, w = img.shape[:2]
    r = np.random.default_rng(seed)
    n = sum(np.kron(r.random((-(-h // s), -(-w // s))), np.ones((s, s)))[:h, :w] * k for s, k in ((4, .2), (2, .4), (1, .4)))
    solid = img[..., 3] > 0
    rank = np.ones((h, w))
    rank[solid] = np.argsort(np.argsort(n[solid])) / solid.sum()
    cover, strength = {2: (.15, .45), 3: (.36, .55), 4: (.62, .64), 5: (.92, .74)}[stage]
    mask = rank < cover
    tint = np.array([112, 88, 40])[None, None] * (0.75 + 0.4 * r.random((h, w, 1)))
    # Dark seams and outlines take less dirt and light cloth keeps its shading, so the cut stays readable.
    light = img[..., :3].mean(-1, keepdims=True)
    strength = strength * np.clip(light / 58, 0.3, 1)
    tint = tint * (0.8 + light / 420)
    out[..., :3] = np.where(mask[..., None], img[..., :3] * (1 - strength) + tint * strength, img[..., :3])
    return out


# Boxes of the 64x64 player skin: (u, v, width, height, depth) of the basic parts.
LEGS, ARMS, BODY = [(0, 16, 4, 12, 4), (16, 48, 4, 12, 4)], [(40, 16, 4, 12, 4), (32, 48, 4, 12, 4)], (16, 16, 8, 12, 4)


def ring(img, box, top, bottom, color, seed=0):
    """All four sides of a box between two heights."""
    u, v, w, h, d = box
    fill(img, u, v + d + top, 2 * (w + d), bottom - top, color, seed)


def cap(img, box, color, lower=False):
    u, v, w, h, d = box
    fill(img, u + d + (w if lower else 0), v, w, d, color)


# Second, wider layer of the player skin. It makes vests, belts, cuffs and boots stand out from the body.
OLEGS, OARMS, OBODY = [(0, 32, 4, 12, 4), (0, 48, 4, 12, 4)], [(40, 32, 4, 12, 4), (48, 48, 4, 12, 4)], (16, 32, 8, 12, 4)
FLAX = [(122, 103, 76), (168, 150, 116), (203, 187, 151), (227, 214, 182), (243, 235, 212)]
HIDE = [(58, 33, 20), (88, 53, 31), (119, 75, 43), (149, 99, 58), (180, 127, 78)]
MOSS = [(34, 49, 24), (53, 74, 35), (73, 100, 46), (96, 127, 59), (124, 155, 79)]
SLATE = [(28, 34, 53), (41, 51, 77), (55, 70, 102), (71, 89, 126), (95, 115, 153)]
COAL = [(22, 19, 28), (36, 32, 45), (52, 47, 63), (71, 65, 84), (94, 87, 109)]
WINE = [(58, 14, 26), (92, 24, 38), (128, 36, 50), (162, 52, 62), (194, 78, 82)]
BRASS = [(104, 72, 26), (150, 108, 42), (196, 150, 66), (226, 186, 98), (246, 220, 146)]


def cloth(img, box, top, bottom, ramp, seed=0, faces="rfbl", tone=2.2, folds=0.4):
    """Paints the sides of a box between two heights: light in the middle of a face, dark at its edges, with folds."""
    u, v, w, h, d = box
    r = np.random.default_rng(seed + u * 7 + v * 31 + top)
    for name, x0, fw in (("r", u, d), ("f", u + d, w), ("l", u + d + w, d), ("b", u + 2 * d + w, w)):
        if name not in faces:
            continue
        fold = r.normal(0, folds, fw)
        for y in range(top, bottom):
            for x in range(fw):
                edge = min(x, fw - 1 - x)
                t = tone + min(edge, 2) * 0.35 + fold[x] * (0.5 + 0.5 * y / h) + r.normal(0, 0.08) - 0.05 * (y - top)
                t -= 0.5 if y == bottom - 1 else 0
                img[v + d + y, x0 + x] = (*ramp[int(np.clip(round(t), 0, len(ramp) - 1))], 255)


def lid(img, box, ramp, seed=0, lower=False, tone=2.6):
    u, v, w, h, d = box
    r = np.random.default_rng(seed + u + v)
    for y in range(d):
        for x in range(w):
            img[v + y, u + d + (w if lower else 0) + x] = (*ramp[int(np.clip(round(tone + r.normal(0, 0.15)), 0, 4))], 255)


def front(img, box, points, color):
    u, v, w, h, d = box
    for x, y in points:
        img[v + d + y, u + d + x] = (*color, 255)


def contour(img, box):
    """Shading of the female figure. MCA draws rows 1 to 3 of the front on its upper
    side, which the game lights strongly, and rows 4 to 6 below it."""
    u, v, w, h, d = box
    for row, light in {1: 0.95, 2: 0.84, 3: 0.78, 4: 0.98, 5: 0.9, 6: 0.86}.items():
        for x in range(w):
            middle = 0.86 if x in (3, 4) and row < 6 else 1.0
            outside = 0.93 if x in (0, w - 1) else 1.0
            pixel = img[v + d + row, u + d + x]
            pixel[:3] = np.clip(pixel[:3] * light * middle * outside, 0, 255)
    return img


def undergarment():
    """What every character starts with: a sleeveless linen top and short breeches. Arms, shins and feet are bare."""
    s = canvas(64)
    lid(s, BODY, FLAX), lid(s, BODY, FLAX, 1, True)
    cloth(s, BODY, 0, 12, FLAX, 1, tone=2.0)
    ring(s, BODY, 9, 10, FLAX[1], 2)
    front(s, BODY, [(3, 0), (4, 0)], FLAX[1])
    front(s, BODY, [(3, 1), (4, 2), (3, 3)], HIDE[2])
    for box in LEGS:
        lid(s, box, FLAX)
        cloth(s, box, 0, 6, FLAX, 5, tone=1.7)
        ring(s, box, 5, 6, FLAX[1], 6)
    return s


def shirt():
    """Linen shirt under an open leather vest with moss green shoulders, strap and belt."""
    s = canvas(64)
    lid(s, BODY, FLAX), lid(s, BODY, FLAX, 1, True)
    cloth(s, BODY, 0, 12, FLAX, 1, tone=2.7)
    front(s, BODY, [(3, 0), (4, 0), (4, 1)], FLAX[0])
    front(s, BODY, [(3, 1), (4, 2), (3, 3), (4, 4)], HIDE[1])
    for box in ARMS:
        lid(s, box, FLAX), lid(s, box, FLAX, 1, True)
        cloth(s, box, 0, 11, FLAX, 3, tone=2.9)
    # vest
    lid(s, OBODY, MOSS, tone=2.4)
    cloth(s, OBODY, 0, 12, HIDE, 5, tone=2.1)
    cloth(s, OBODY, 0, 3, MOSS, 6, tone=2.3)
    u, v, w, h, d = OBODY
    s[v + d:v + d + 7, u + d + 3:u + d + 5] = 0                    # open in front
    front(s, OBODY, [(2, y) for y in range(7)] + [(5, y) for y in range(7)], HIDE[0])
    front(s, OBODY, [(3, 4), (4, 4)], HIDE[4])
    ring(s, OBODY, 8, 9, HIDE[0], 7)
    front(s, OBODY, [(3, 8), (4, 8)], BRASS[3])
    front(s, OBODY, [(3, 9), (4, 7)], BRASS[1])
    front(s, OBODY, [(i, i) for i in range(3)] + [(6, 9), (6, 10), (7, 9), (7, 10)], HIDE[4])
    for i in range(8):                                             # strap across the back
        s[v + d + i, u + 2 * d + w + 7 - i] = (*HIDE[4], 255)
    for box in OARMS:                                              # shoulders and leather cuffs
        lid(s, box, MOSS, tone=2.4)
        cloth(s, box, 0, 3, MOSS, 8, tone=2.4)
        ring(s, box, 2, 3, HIDE[1], 9)
        cloth(s, box, 7, 10, HIDE, 9, tone=2.4)
        front(s, box, [(1, 8), (2, 8)], BRASS[3])
    return s


def shirt_female():
    """The same outfit as a closed, laced bodice with a waist."""
    s = shirt()
    lid(s, BODY, FLAX)
    cloth(s, BODY, 0, 12, FLAX, 1, tone=2.7)
    u, v, w, h, d = OBODY
    cloth(s, OBODY, 0, 12, HIDE, 5, tone=2.3, folds=0.15)
    cloth(s, OBODY, 0, 1, MOSS, 6, tone=2.6)
    front(s, OBODY, [(x, 1) for x in (0, 1, 6, 7)], MOSS[2])
    front(s, OBODY, [(x, 6) for x in range(8)], HIDE[1])
    ring(s, OBODY, 8, 9, HIDE[0], 7)
    for x in (0, 7):                                               # taken in at the waist
        front(s, OBODY, [(x, 7), (x, 9)], HIDE[1])
    front(s, OBODY, [(3, 7), (4, 9), (3, 10)], FLAX[3])            # lacing below
    front(s, OBODY, [(3, 8), (4, 8)], BRASS[3])
    for i in range(8):
        s[v + d + i, u + 2 * d + w + 7 - i] = (*HIDE[4], 255)
    contour(s, BODY)
    return contour(s, OBODY)


def trousers():
    """Dark wool with patches, laced up in boots with a turned-down shaft."""
    s = canvas(64)
    cloth(s, BODY, 9, 12, SLATE, 1, tone=2.0)
    ring(s, BODY, 9, 10, HIDE[1], 2)
    front(s, BODY, [(3, 9), (4, 9)], BRASS[3])
    for i, box in enumerate(LEGS):
        lid(s, box, SLATE), lid(s, box, HIDE, 1, True, 0.6)
        cloth(s, box, 0, 12, SLATE, 3 + i, tone=2.2, folds=0.8)
        front(s, box, [(x, y) for x in (1, 2) for y in (4, 5)], SLATE[4] if i else SLATE[1])
        front(s, box, [(0, 4), (3, 5)], HIDE[3])
    for i, box in enumerate(OLEGS):
        lid(s, box, HIDE, 2, True, 0.6)
        cloth(s, box, 7, 12, HIDE, 5 + i, tone=2.0)
        ring(s, box, 7, 8, HIDE[4], 7)
        ring(s, box, 11, 12, HIDE[0], 8)
        front(s, box, [(1, 8), (2, 9), (1, 10)], FLAX[3])
    return s


def underpants():
    """Black knee-long braies with a drawstring."""
    s = canvas(64)
    cloth(s, BODY, 9, 12, COAL, 11, tone=1.6, folds=0.15)
    ring(s, BODY, 9, 10, COAL[0], 12)
    front(s, BODY, [(3, 10), (4, 10), (3, 11)], COAL[4])
    for box in LEGS:
        lid(s, box, COAL, tone=1.4)
        cloth(s, box, 0, 7, COAL, 13, tone=1.6, folds=0.15)
        ring(s, box, 6, 7, COAL[0], 14)
    return s


def underpants_female():
    """Black, with a jagged upper edge and short legs. Closed all around the hips."""
    s = canvas(64)
    cloth(s, BODY, 9, 12, COAL, 11, tone=1.6, folds=0.15)
    u, v, w, h, d = BODY
    for x in range(2 * (w + d)):                                   # points of the upper edge
        if x % 4 in (1, 2):
            s[v + d + 9, u + x] = 0
        else:
            s[v + d + 9, u + x] = (*COAL[0], 255)
    lid(s, BODY, COAL, 1, True, 1.4)
    for box in LEGS:
        lid(s, box, COAL, tone=1.4)
        cloth(s, box, 0, 3, COAL, 13, tone=1.6, folds=0.15)
        ring(s, box, 2, 3, COAL[0], 14)
    return s


def bra():
    """A closed black top that ends above the belly in points, held by a collar with a golden pendant."""
    s = canvas(64)
    cloth(s, BODY, 1, 8, COAL, 21, tone=1.7, folds=0.12)
    u, v, w, h, d = BODY
    front(s, BODY, [(x, 1) for x in range(8)], COAL[2])
    for x in range(2 * (w + d)):                                   # points of the lower edge
        if x % 4 in (1, 2):
            s[v + d + 7, u + x] = 0
            s[v + d + 6, u + x, :3] = COAL[0]
        else:
            s[v + d + 7, u + x, :3] = COAL[0]
    s[v + 1:v + d, u + d + 2] = s[v + 1:v + d, u + d + 5] = (*COAL[1], 255)  # collar on the shoulders
    front(s, BODY, [(2, 0), (5, 0)], COAL[1])
    front(s, BODY, [(3, 0), (4, 0)], COAL[0])
    s = contour(s, BODY)
    front(s, BODY, [(3, 1)], BRASS[4])
    front(s, BODY, [(4, 1)], BRASS[3])
    for x in (2, 5):
        s[v + d, u + 2 * d + w + x] = (*COAL[1], 255)
    return s


def bikini_top():
    """A broad wine red band with straps and a golden hem, worn over the linen."""
    s = canvas(64)
    cloth(s, BODY, 2, 7, WINE, 31, tone=2.5, folds=0.15)
    ring(s, BODY, 6, 7, BRASS[1], 32)
    u, v, w, h, d = BODY
    for x in (1, 6):
        s[v:v + d, u + d + x] = (*WINE[2], 255)
        for y in (0, 1):
            s[v + d + y, u + d + x] = s[v + d + y, u + 2 * d + w + x] = (*WINE[2], 255)
    front(s, BODY, [(3, 5), (4, 5)], BRASS[3])
    return contour(s, BODY)


def bikini_bottom():
    """High-waisted, with short legs and a tied golden cord."""
    s = canvas(64)
    cloth(s, BODY, 8, 12, WINE, 33, tone=2.5, folds=0.15)
    ring(s, BODY, 8, 9, BRASS[1], 34)
    front(s, BODY, [(1, 9), (1, 10)], BRASS[3])
    for box in LEGS:
        lid(s, box, WINE)
        cloth(s, box, 0, 3, WINE, 35, tone=2.3, folds=0.15)
        ring(s, box, 2, 3, WINE[1], 36)
    return s


def icon(rows, palette):
    s = canvas(16)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".":
                s[y, x, :3] = palette[c]
                s[y, x, 3] = 255
    return s


PAL = {**{c: FLAX[i] for i, c in enumerate("01234")}, **{c: HIDE[i] for i, c in enumerate("ABCDE")},
       **{c: MOSS[i] for i, c in enumerate("MNOPQ")}, **{c: SLATE[i] for i, c in enumerate("STUVW")}, **{c: COAL[i] for i, c in enumerate("56789")},
       **{c: WINE[i] for i, c in enumerate("FGHIJ")}, "o": (30, 22, 18), "y": BRASS[3], "Y": BRASS[1], "b": (112, 74, 42), "B": (84, 54, 30), "n": (142, 100, 58)}
ICONS = {
    "medieval_shirt": [
        "................",
        "...MMM....MMM...",
        "..MPQPA44APPOM..",
        ".MPQPDA43ADOPOM.",
        "MPPPDDCA3ACDOPOM",
        "MOOADDC4ACCCAOOM",
        "043ADDDA3CCCA320",
        "043ADDC4ACCCA320",
        "043ADDDCCCCBA320",
        "ADCAAAAYyAAAABBA",
        "AyBADDCABCCBAByA",
        "AAAADDCABCCBAAAA",
        "...ADDCABCCBA...",
        "...ACCBABBBBA...",
        "...AAAAAAAAAA...",
        "................",
    ],
    "medieval_trousers": [
        "................",
        "..AAAAAAAAAAAA..",
        "..ADDCCyyCCBBA..",
        "..SWWVVUUUUUTS..",
        "..SWWVVUUUUUTS..",
        "..SWVVUSSVUUTS..",
        "..SWVUS..SVUTS..",
        "..SWDDS..SVUTS..",
        "..SVDCS..SVUTS..",
        "..SVVUS..SUUTS..",
        "..AEDDA..ADDCA..",
        "..AD4CA..AC3BA..",
        "..ADC4A..ACB3A..",
        "..ADCBA..ACBBA..",
        "..ABBBA..ABBBA..",
        "..AAAAA..AAAAA..",
    ],
    "medieval_underpants": [
        "................",
        "................",
        "................",
        "..55..5555..55..",
        "..555555555555..",
        "..587777766665..",
        "..588777766665..",
        "..587776666655..",
        "..587765566655..",
        "..57765..56655..",
        "..57765..56655..",
        "..56665..55555..",
        "..55555..55555..",
        "................",
        "................",
        "................",
    ],
    "medieval_bra": [
        "................",
        "................",
        ".....555555.....",
        ".....5.yy.5.....",
        "....55.YY.55....",
        "..555555555555..",
        "..587776667765..",
        "..588777667765..",
        "..587776666665..",
        "..577766666655..",
        "..566666666555..",
        "..555555555555..",
        "..55..5555..55..",
        "................",
        "................",
        "................",
    ],
    "bikini_top": [
        "................",
        "................",
        "................",
        "...FFF....FFF...",
        "...FJF....FHF...",
        "...FJIF..FHGF...",
        "..FFJIIFFHHGFF..",
        "..FJJIIHHHHHGF..",
        "..FJIIIHHHHGGF..",
        "..FIIIHyyHHGGF..",
        "..FYYYYYYYYYYF..",
        "..FFFFFFFFFFFF..",
        "................",
        "................",
        "................",
        "................",
    ],
    "bikini_bottom": [
        "................",
        "................",
        "................",
        "................",
        "..FFFFFFFFFFFF..",
        "..FYYYYYYYYYYF..",
        "..FJyIIHHHHHGF..",
        "..FJyIIHHHHGGF..",
        "..FJIIHHHHHGGF..",
        "..FJIIHFFHHGGF..",
        "..FIIHFFFFHGGF..",
        "..FGGGF..FGGGF..",
        "..FFFFF..FFFFF..",
        "................",
        "................",
        "................",
    ],
    "waste": ["................", "................", "........oo......", "......oonbo.....", ".....onbbBo.....", ".....obbBBo.....",
              "....oonnbboo....", "...onnbbbbbBo...", "...obbbbbbBBo...", "...oBbbbBBBAo...", "..oonnnbbbbboo..", ".onnnbbbbbbbbBo.",
              ".onbbbbbbbbBBBo.", ".oBbbbbbbBBBBAo.", "..oBBBBBBBBAAo..", "...oooooooooo..."],
}
ICONS = {k: [row[:16].ljust(16, ".") for row in v] for k, v in ICONS.items()}


def bucket():
    s = canvas(16)
    metal, dark, inside = (190, 190, 196), (92, 92, 100), (232, 204, 66)
    for y in range(5, 15):
        inset = 2 + (y - 5) // 3
        s[y, inset:16 - inset] = (*metal, 255)
        s[y, inset] = s[y, 15 - inset] = (*dark, 255)
        s[y, 13 - inset:15 - inset, :3] = (150, 150, 158)
    s[14, 5:11] = (*dark, 255)
    s[4, 3:13] = (*dark, 255)
    s[5:7, 3:13] = (*inside, 255)
    s[5, 5:9, :3] = (250, 230, 120)
    return s


def textures():
    worn = {"shirt": shirt(), "trousers": trousers(), "underwear": underpants(), "bra": bra(), "shirt_female": shirt_female(),
            "bikini_top": bikini_top(), "bikini_bottom": bikini_bottom(), "underwear_female": underpants_female()}
    items = {"shirt": "medieval_shirt", "trousers": "medieval_trousers", "underwear": "medieval_underpants", "bra": "medieval_bra"}
    save("clothing/undergarment", undergarment())
    linen = contour(undergarment(), BODY)
    save("clothing/undergarment_female", linen)
    top, bottom = linen.copy(), linen.copy()
    top[20 + 10:32, 16:40] = 0                                      # belt and below
    top[16:20, 28:36] = 0
    for u, v, w, h, d in LEGS:
        top[v:v + d + h, u:u + 2 * (w + d)] = 0
    bottom[20:20 + 9, 16:40] = 0                                   # above the belt
    bottom[16:20, 20:28] = 0
    save("clothing/undergarment_female_top", top)
    save("clothing/undergarment_female_bottom", bottom)
    for i, (kind, img) in enumerate(worn.items()):
        for stage in range(1, 6):
            save(f"clothing/{kind}_{stage}", dirt(img, stage, 10 + i))
        name = kind if kind in ICONS else items.get(kind)
        if name is None:
            continue
        small = icon(ICONS[name], PAL)
        for stage in range(1, 6):
            save(f"item/{name}_{stage}", dirt(small, stage, 20 + i))
    save("item/waste", icon(ICONS["waste"], PAL))
    save("item/urine_bucket", bucket())
    s = canvas(16)
    for y in range(16):
        for x in range(16):
            shine = 1.0 if x < 5 else 0.9 if x < 11 else 0.76
            s[y, x] = (*(np.array((246, 214, 92)) * shine * (1.0 if (y + x // 5) % 8 < 5 else 0.9)), 235)
    save("entity/stream", s)

    s = canvas(16)
    # Upper half: sides with a lit upper edge, lower half: tops with a soft swirl.
    r = np.random.default_rng(5)
    tones = np.array([(70, 44, 25), (88, 57, 32), (108, 72, 41), (130, 90, 53), (152, 110, 68)], float)
    for y in range(16):
        for x in range(16):
            tone = (3.4 - y % 4 * 0.8 if y < 8 else 2.4 + 0.9 * np.sin(np.hypot(x - 7.5, (y - 11.5) * 1.9) * 1.5)) + r.normal(0, 0.35)
            s[y, x] = (*tones[int(np.clip(round(tone), 0, 4))], 255)
    save("block/waste", s)
    yy, xx = np.mgrid[0:16, 0:16] - 7.5
    a = np.arctan2(yy, xx)
    s = canvas(16)
    s[np.hypot(xx, yy) < 5.6 + np.sin(a * 3 + 1) + 0.6 * np.cos(a * 5)] = (222, 200, 84, 150)
    save("block/puddle", s)
    s = canvas(16)
    fill(s, 0, 0, 16, 16, (134, 100, 62), 6, 9)
    s[:, ::4, :3] *= 0.72
    save("block/tub_side", s.copy())
    for y in (2, 12):
        fill(s, 0, y, 16, 2, (96, 96, 102))
    save("block/tub_band", s)

    # HUD: columns empty, full, half; one row per need.
    shapes = [["....o....", "...o#o...", "...o#o...", "..o###o..", ".o#####o.", ".o#####o.", ".o#####o.", "..o###o..", "...ooo..."],
              [".........", "....o....", "...o#o...", "..o###o..", "..o###o..", ".o#####o.", ".o#####o.", "o#######o", ".ooooooo."]]
    hud = canvas(32)
    for row, (shape, light, base) in enumerate(zip(shapes, ((255, 240, 150), (190, 134, 80)), ((230, 196, 48), (128, 82, 42)))):
        for y, line in enumerate(shape):
            for x, c in enumerate(line):
                if c == ".":
                    continue
                for column in range(3):
                    color = (24, 18, 14) if c == "o" else (70, 62, 56) if column == 0 else light if x + y < 7 else base
                    if column == 2 and (x < 4 or c == "o"):
                        continue
                    if column == 1 and c == "o":
                        continue
                    hud[row * 9 + y, column * 9 + x] = (*color, 255)
    save("gui/icons", hud)

    # Screen background in vanilla's look, slot frame and ghost icons on the right.
    g = canvas(256)
    g[0:166, 0:176] = (198, 198, 198, 255)
    g[0:166, 0:2] = g[0:2, 0:176] = (255, 255, 255, 255)
    g[0:166, 174:176] = g[164:166, 0:176] = (85, 85, 85, 255)

    def slot(x, y, w=18, h=18):
        g[y:y + h, x:x + w] = (139, 139, 139, 255)
        g[y:y + h, x] = g[y, x:x + w] = (55, 55, 55, 255)
        g[y:y + h, x + w - 1] = g[y + h - 1, x:x + w] = (255, 255, 255, 255)
    for r in range(3):
        for c in range(9):
            slot(7 + c * 18, 83 + r * 18)
    for c in range(9):
        slot(7 + c * 18, 141)
    slot(25, 7, 51, 72)
    g[8:78, 26:75] = (0, 0, 0, 255)
    slot(176, 0)
    for i, kind in enumerate(items.values()):
        ghost = icon(ICONS[kind], PAL)
        grey = ghost[..., :3].mean(-1, keepdims=True) * 0.35 + 70
        area = g[18 + i * 16:34 + i * 16, 176:192]
        area[...] = np.where(ghost[..., 3:] > 0, np.concatenate([np.repeat(grey, 3, 2), ghost[..., 3:] * 0.7], -1), 0)
    save("gui/clothing", g)

    n = 128
    logo = canvas(n)
    fill(logo, 0, 0, n, n, (58, 44, 32), 1, 6)
    big = np.kron(icon(ICONS["medieval_shirt"], PAL), np.ones((7, 7, 1)))
    part = logo[8:120, 8:120]
    part[...] = np.where(big[..., 3:] > 0, big, part)
    Image.fromarray(logo.astype(np.uint8), "RGBA").save(RES / "realisticlife_logo.png", optimize=True)


def cube(a, b, tex, faces="north south east west up down", **extra):
    return {"from": a, "to": b, "faces": {f: {"texture": tex, **extra} for f in faces.split()}}


def models():
    for item in ("medieval_shirt", "medieval_trousers", "medieval_underpants", "medieval_bra", "bikini_top", "bikini_bottom"):
        for stage in range(1, 6):
            data = {"parent": "item/generated", "textures": {"layer0": f"realisticlife:item/{item}_{stage}"}}
            if stage == 1:
                data["overrides"] = [{"predicate": {"realisticlife:stage": s / 5 - 0.05}, "model": f"realisticlife:item/{item}_{s}"} for s in range(2, 6)]
            put(A / f"models/item/{item}{'' if stage == 1 else f'_{stage}'}.json", data)
    for item in ("waste", "urine_bucket"):
        put(A / f"models/item/{item}.json", {"parent": "item/generated", "textures": {"layer0": f"realisticlife:item/{item}"}})
    # Every layer is an octagon of four crossed boxes with a narrower one on top, which rounds the edge.
    # Higher layers are smaller and lie a little off centre.
    rings = [(8, 8, 5.5, 2.4), (8.4, 7.7, 4.6, 2.2), (7.7, 8.2, 3.6, 2.1), (8.2, 8.1, 2.5, 2.0), (7.9, 7.8, 1.3, 2.2)]
    parts, ground = [], 0.0
    for i, (x, z, radius, height) in enumerate(rings):
        layer = []
        for tier, (size, low, high) in enumerate(((radius * 0.92, 0, 0.35), (radius, 0.2, 0.72), (radius * 0.8, 0.6, 1.0))):
            for k in range(4):
                a, c = (size, size * 0.414) if k % 2 == 0 else (size * 0.414, size)
                gap = k * 0.012                                    # no two faces in the same plane
                shift = 4 * (i % 2)
                side = lambda half: {"uv": [round(8 - half, 2), shift + (0 if tier else 2), round(8 + half, 2), shift + (2 if tier else 3)], "texture": "#all"}
                flat = {"uv": [round(8 - a, 2), round(12 - c * 0.7, 2), round(8 + a, 2), round(12 + c * 0.7, 2)], "texture": "#all"}
                layer.append({"from": [round(x - a, 3), round(max(0, ground + height * low), 3), round(z - c, 3)],
                              "to": [round(x + a, 3), round(ground + height * high - gap, 3), round(z + c, 3)],
                              "rotation": {"origin": [x, 8, z], "axis": "y", "angle": 45 if k > 1 else 0},
                              "faces": {"north": side(a), "south": side(a), "east": side(c), "west": side(c), "up": flat,
                                        **({"down": flat} if i == 0 and tier == 0 else {})}})
        parts.append(layer)
        ground += height * 0.86
    # On top of the older layers lies the fresh heap, lump by lump as in ToiletEffects.LUMPS:
    # place in pixels, row, direction in degrees, length and radius in blocks.
    lumps = [
        (-2.0, -1.6, 0, 22.5, 0.25, 0.052),
        (1.9, 0.8, 0, 112.5, 0.17, 0.058),
        (-1.4, 2.4, 0, 67.5, 0.2, 0.05),
        (1.3, -2.6, 0, 157.5, 0.15, 0.055),
        (-0.5, 0.2, 1, 45, 0.22, 0.054),
        (0.9, 1.1, 1, 135, 0.13, 0.048),
        (0.1, 0.1, 2, 90, 0.16, 0.046),
    ]
    heights = [0.0, 2.4, 4.264, 6.056, 7.762]
    for n in range(1, 6):
        heap = []
        for i, (x, z, row, yaw, length, radius) in enumerate(lumps):
            x, z, half, r = 8 + x, 8 + z, length * 8, radius * 16
            y = heights[n - 1] + r + row * 0.085 * 16
            turn = (yaw + 45) % 180 - 45                          # -45..45 along x, the rest along z
            along_x = turn <= 45
            turn = turn if along_x else turn - 90
            for k, (long, high, wide) in enumerate(((1.0, 0.5, 0.5), (0.86, 0.94, 0.66), (0.84, 0.66, 0.94))):
                a, c = (half * long, r * wide) if along_x else (r * wide, half * long)
                h = r * high - 0.004 * i
                v = 2 * i % 14
                sides = lambda w: {"uv": [round(8 - w, 2), v, round(8 + w, 2), v + 1.5], "texture": "#all"}
                flat = {"uv": [round(8 - a, 2), round(8 - c, 2), round(8 + a, 2), round(8 + c, 2)], "texture": "#all"}
                heap.append({"from": [round(x - a, 3), round(y - h, 3), round(z - c, 3)], "to": [round(x + a, 3), round(y + h, 3), round(z + c, 3)],
                             "rotation": {"origin": [x, 8, z], "axis": "y", "angle": turn},
                             "faces": {"north": sides(a), "south": sides(a), "east": sides(c), "west": sides(c), "up": flat, "down": flat}})
        put(A / f"models/block/waste_{n}.json", {"parent": "block/block", "textures": {"all": "realisticlife:block/waste", "particle": "realisticlife:block/waste"},
            "elements": [element for layer in parts[:n - 1] for element in layer] + heap})
    # The pile can lie in nine places of the block, 5 pixels apart (WasteBlock.X and Z).
    variants = {}
    for n in range(1, 6):
        model = json.loads((A / f"models/block/waste_{n}.json").read_text())
        for x in range(3):
            for z in range(3):
                if (x, z) != (1, 1):
                    moved = json.loads(json.dumps(model))
                    for e in moved["elements"]:
                        for end in [e["from"], e["to"]] + ([e["rotation"]["origin"]] if "rotation" in e else []):
                            end[0], end[2] = round(end[0] + 5 * (x - 1), 3), round(end[2] + 5 * (z - 1), 3)
                    put(A / f"models/block/waste_{n}_{x}{z}.json", moved)
                variants[f"layers={n},x={x},z={z}"] = {"model": f"realisticlife:block/waste_{n}" + ("" if (x, z) == (1, 1) else f"_{x}{z}")}
    put(A / "blockstates/waste.json", {"variants": variants})
    put(A / "models/block/puddle.json", {"render_type": "minecraft:translucent", "textures": {"all": "realisticlife:block/puddle", "particle": "realisticlife:block/puddle"},
        "elements": [cube([0, 0.3, 0], [16, 0.3, 16], "#all", "up")]})
    put(A / "blockstates/puddle.json", {"variants": {"": [{"model": "realisticlife:block/puddle", "y": y} for y in (0, 90, 180, 270)]}})
    put(A / "models/block/urine.json", {"textures": {"particle": "minecraft:block/water_still"}})
    put(A / "blockstates/urine.json", {"variants": {"": {"model": "realisticlife:block/urine"}}})
    tub = [cube([1, 0, 1], [15, 2, 15], "#wood"), cube([0, 0, 0], [16, 10, 2], "#band"), cube([0, 0, 14], [16, 10, 16], "#band"),
           cube([0, 0, 2], [2, 10, 14], "#band"), cube([14, 0, 2], [16, 10, 14], "#band")]
    tex = {"wood": "realisticlife:block/tub_side", "band": "realisticlife:block/tub_band", "particle": "realisticlife:block/tub_side"}
    put(A / "models/block/washing_tub.json", {"parent": "block/block", "textures": tex, "elements": tub})
    put(A / "models/block/washing_tub_filled.json", {"parent": "block/block", "render_type": "minecraft:translucent", "textures": {**tex, "water": "minecraft:block/water_still"},
        "elements": tub + [cube([2, 8, 2], [14, 8, 14], "#water", "up", tintindex=0)]})
    put(A / "blockstates/washing_tub.json", {"variants": {"filled=false": {"model": "realisticlife:block/washing_tub"}, "filled=true": {"model": "realisticlife:block/washing_tub_filled"}}})
    seat = [cube([1, 0, 1], [15, 6, 15], "#wood"), cube([1, 6, 1], [15, 8, 5], "#wood"), cube([1, 6, 11], [15, 8, 15], "#wood"),
            cube([1, 6, 5], [5, 8, 11], "#wood"), cube([11, 6, 5], [15, 8, 11], "#wood"), cube([5, 6.02, 5], [11, 6.02, 11], "#hole", "up")]
    put(A / "models/block/privy.json", {"parent": "block/block", "textures": {"wood": "minecraft:block/spruce_planks", "hole": "minecraft:block/black_concrete", "particle": "minecraft:block/spruce_planks"}, "elements": seat})
    put(A / "blockstates/privy.json", {"variants": {"": {"model": "realisticlife:block/privy"}}})
    for block in ("washing_tub", "privy"):
        put(A / f"models/item/{block}.json", {"parent": f"realisticlife:block/{block}"})


def data():
    simple = lambda item, count=None: {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": item, **({"functions": count} if count else {})}],
                                       "conditions": [] if count else [{"condition": "minecraft:survives_explosion"}]}]}
    for block in ("washing_tub", "privy"):
        put(D / f"loot_tables/blocks/{block}.json", simple(f"realisticlife:{block}"))
    put(D / "loot_tables/blocks/waste.json", simple("realisticlife:waste", [{"function": "minecraft:set_count", "count": n, "conditions": [
        {"condition": "minecraft:block_state_property", "block": "realisticlife:waste", "properties": {"layers": str(n)}}]} for n in range(1, 6)]))

    def shaped(name, pattern, **key):
        put(D / f"recipes/{name}.json", {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": pattern,
            "key": {k: ({"tag": v[1:]} if v[0] == "#" else {"item": v}) for k, v in key.items()}, "result": {"item": f"realisticlife:{name}"}})
    shaped("medieval_shirt", ["WSW", "WLW", "WWW"], W="#minecraft:wool", S="minecraft:string", L="minecraft:leather")
    shaped("medieval_trousers", ["WLW", "W W", "W W"], W="#minecraft:wool", L="minecraft:leather")
    shaped("medieval_underpants", ["SSS", "W W"], W="#minecraft:wool", S="minecraft:string")
    shaped("medieval_bra", ["S S", "WSW"], W="#minecraft:wool", S="minecraft:string")
    shaped("bikini_top", ["S S", "WDW"], W="#minecraft:wool", S="minecraft:string", D="minecraft:red_dye")
    shaped("bikini_bottom", ["SDS", "W W"], W="#minecraft:wool", S="minecraft:string", D="minecraft:red_dye")
    shaped("washing_tub", ["P P", "PIP"], P="#minecraft:planks", I="minecraft:iron_ingot")
    shaped("privy", ["SSS", "P P", "PPP"], P="#minecraft:planks", S="#minecraft:wooden_slabs")
    put(D / "tags/blocks/toilets.json", {"replace": False, "values": ["realisticlife:privy"]})
    put(RES / "data/minecraft/tags/blocks/mineable/axe.json", {"replace": False, "values": ["realisticlife:privy", "realisticlife:washing_tub"]})
    put(RES / "data/minecraft/tags/blocks/mineable/shovel.json", {"replace": False, "values": ["realisticlife:waste"]})


LANG = {
    "itemGroup.realisticlife": ("Realistic Life", "Realistic Life"),
    "item.realisticlife.medieval_shirt": ("Medieval Shirt", "Средневековая рубаха"),
    "item.realisticlife.medieval_trousers": ("Medieval Trousers", "Средневековые штаны"),
    "item.realisticlife.medieval_underpants": ("Medieval Underpants", "Средневековые подштанники"),
    "item.realisticlife.medieval_bra": ("Medieval Bra", "Средневековый лиф"),
    "item.realisticlife.bikini_top": ("Bikini Top", "Верх бикини"),
    "item.realisticlife.bikini_bottom": ("Bikini Bottom", "Низ бикини"),
    "item.realisticlife.waste": ("Waste", "Отходы"),
    "item.realisticlife.urine_bucket": ("Urine Bucket", "Ведро мочи"),
    "block.realisticlife.waste": ("Waste", "Отходы"),
    "block.realisticlife.puddle": ("Puddle", "Лужа"),
    "block.realisticlife.urine": ("Urine", "Моча"),
    "fluid_type.realisticlife.urine": ("Urine", "Моча"),
    "block.realisticlife.washing_tub": ("Washing Tub", "Корыто для стирки"),
    "block.realisticlife.privy": ("Privy", "Деревянный туалет"),
    "key.categories.realisticlife": ("Realistic Life", "Realistic Life"),
    "key.realisticlife.toilet": ("Toilet Menu / Cancel", "Меню туалета / отмена"),
    "key.realisticlife.camera": ("Toilet Camera", "Камера туалета"),
    "message.realisticlife.controls": ("Mouse: aim, %s: camera, %s: stop", "Мышь: прицел, %s: камера, %s: стоп"),
    "key.realisticlife.clothing": ("Clothing", "Одежда"),
    "container.realisticlife.clothing": ("Clothing", "Одежда"),
    "screen.realisticlife.toilet": ("Choose a position", "Выберите позу"),
    "screen.realisticlife.urination": ("Urinate (need: %s%%)", "По-маленькому (потребность: %s%%)"),
    "screen.realisticlife.defecation": ("Defecate (need: %s%%)", "По-большому (потребность: %s%%)"),
    "pose.realisticlife.standing": ("Standing", "Стоя"),
    "pose.realisticlife.sitting": ("Sitting", "Сидя"),
    "pose.realisticlife.squatting": ("Squatting", "На корточках"),
    "need.realisticlife.urination": ("Urination", "Малая"),
    "need.realisticlife.defecation": ("Defecation", "Большая"),
    "message.realisticlife.urination.1": ("You need to urinate", "Вам нужно по-маленькому"),
    "message.realisticlife.urination.2": ("You urgently need to urinate!", "Вам срочно нужно по-маленькому!"),
    "message.realisticlife.defecation.1": ("You need to defecate", "Вам нужно по-большому"),
    "message.realisticlife.defecation.2": ("You urgently need to defecate!", "Вам срочно нужно по-большому!"),
    "message.realisticlife.no_need": ("You do not need to right now", "Сейчас вам не нужно"),
    "message.realisticlife.cancelled": ("Cancelled", "Отменено"),
    "message.realisticlife.too_dirty": ("Too dirty to wear. Wash it first.", "Слишком грязно. Сначала постирайте."),
    "message.realisticlife.removed": ("%s is completely dirty and fell off", "%s: полностью грязное и упало на землю"),
    "tooltip.realisticlife.stage.1": ("Clean", "Чистое"),
    "tooltip.realisticlife.stage.2": ("Slightly dirty", "Слегка грязное"),
    "tooltip.realisticlife.stage.3": ("Moderately dirty", "Умеренно грязное"),
    "tooltip.realisticlife.stage.4": ("Very dirty", "Очень грязное"),
    "tooltip.realisticlife.stage.5": ("Completely dirty", "Полностью грязное"),
    "tooltip.realisticlife.urination": ("Urination: %s / %s", "Малая нужда: %s / %s"),
    "tooltip.realisticlife.defecation": ("Defecation: %s / %s", "Большая нужда: %s / %s"),
    "tooltip.realisticlife.wash": ("Wash in water, a cauldron or a washing tub", "Постирайте в воде, котле или корыте"),
}

if __name__ == "__main__":
    textures()
    models()
    data()
    put(A / "lang/en_us.json", {k: v[0] for k, v in LANG.items()})
    put(A / "lang/ru_ru.json", {k: v[1] for k, v in LANG.items()})
