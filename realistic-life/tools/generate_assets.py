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
    n = sum(np.kron(r.random((-(-h // s), -(-w // s))), np.ones((s, s)))[:h, :w] * k for s, k in ((4, .5), (2, .3), (1, .2)))
    solid = img[..., 3] > 0
    rank = np.ones((h, w))
    rank[solid] = np.argsort(np.argsort(n[solid])) / solid.sum()
    cover, strength = {2: (.15, .45), 3: (.36, .55), 4: (.62, .64), 5: (.92, .74)}[stage]
    mask = rank < cover
    tint = np.array([112, 88, 40])[None, None] * (0.75 + 0.4 * r.random((h, w, 1)))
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


def undergarment():
    s = canvas(64)
    for box in LEGS + ARMS + [BODY]:
        cap(s, box, LINEN_D), cap(s, box, LINEN_D, True)
        ring(s, box, 0, box[3], (150, 142, 126))
    # Hands and feet stay visible.
    for box in ARMS:
        u, v, w, h, d = box
        s[v + d + 10:v + d + 12, u:u + 16] = 0
        s[v:v + d, u + d + w:u + d + 2 * w] = 0
    return s


def shirt():
    s = canvas(64)
    cap(s, BODY, TUNIC)
    ring(s, BODY, 0, 12, TUNIC)
    ring(s, BODY, 11, 12, TRIM)
    ring(s, BODY, 8, 9, LEATHER)
    fill(s, 23, 20, 2, 5, LINEN)                       # open neckline with lacing
    s[21:25:2, 23:25, :3] = LEATHER
    fill(s, 20, 20, 8, 1, TRIM), fill(s, 23, 28, 2, 1, TRIM)
    for box in ARMS:
        cap(s, box, TUNIC)
        ring(s, box, 0, 9, TUNIC), ring(s, box, 8, 9, TRIM), ring(s, box, 9, 10, LINEN)
    return s


def trousers():
    s = canvas(64)
    ring(s, BODY, 9, 12, WOOL), ring(s, BODY, 9, 10, LEATHER)
    for box in LEGS:
        cap(s, box, WOOL)
        ring(s, box, 0, 12, WOOL)
        ring(s, box, 7, 8, WOOL_D), ring(s, box, 9, 10, LEATHER), ring(s, box, 11, 12, LEATHER)
    fill(s, 5, 24, 2, 2, WOOL_D), fill(s, 21, 57, 2, 2, WOOL_D)     # knee patches
    return s


def underpants():
    s = canvas(64)
    ring(s, BODY, 9, 12, LINEN), ring(s, BODY, 9, 10, HEM)
    for box in LEGS:
        cap(s, box, LINEN)
        ring(s, box, 0, 6, LINEN), ring(s, box, 5, 6, HEM)
    return s


def bra():
    s = canvas(64)
    ring(s, BODY, 2, 7, LINEN), ring(s, BODY, 2, 3, HEM), ring(s, BODY, 6, 7, HEM)
    for x in (21, 26, 33, 38):                          # shoulder straps
        fill(s, x, 20, 1, 2, HEM)
    for x in (21, 26):
        fill(s, x, 16, 1, 4, HEM)
    s[23:26, 23:25, :3] = np.array(LINEN_D)
    return s


def icon(rows, palette):
    s = canvas(16)
    r = np.random.default_rng(3)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".":
                s[y, x, :3] = np.clip(np.array(palette[c]) + ((x + y) % 2 * 2 - 1) * 3 + r.normal(0, 3), 0, 255)
                s[y, x, 3] = 255
    return s


PAL = {"g": TUNIC, "G": TUNIC_D, "t": TRIM, "l": LINEN, "L": LINEN_D, "h": HEM, "w": WOOL, "W": WOOL_D, "k": LEATHER,
       "o": (44, 34, 24), "b": (112, 74, 42), "B": (84, 54, 30), "n": (134, 92, 54)}
ICONS = {
    "medieval_shirt": ["................", "...oo......oo...", "..oggottttoggo..", ".oggggglLggggGo.", "ogggggglkggggGGo", "ogggggglLgggggGo",
                       "ottoggglkgggotto", "ollogggggggGollo", ".oo.oggggggGo.oo", "....oggggggGo...", "....okkttkko....", "....oggggGGo....",
                       "....oggggGGo....", "....ottttttto...", "....oooooooo....", "................"],
    "medieval_trousers": ["................", "...oooooooooo...", "...okkkkkkkko...", "...owwwwwwWWo...", "...owwwwwwWWo...", "...owwwoowwWo...",
                          "...owwwoowwWo...", "...owwWoowwWo...", "...oWWWooWWWo...", "...owwwoowwWo...", "...okkkookkko...", "...owwwoowwWo...",
                          "...owwwoowwWo...", "...okkkookkko...", "...ooooooooo....", "................"],
    "medieval_underpants": ["................", "................", "................", "...oooooooooo...", "...ohhhhhhhho...", "...ollhllllLo...",
                            "...olllhlllLo...", "...olllllllLo...", "...ollllllLLo...", "...ollloollLo...", "...ollloollLo...", "...ohhhoohhho...",
                            "....ooo..ooo....", "................", "................", "................"],
    "medieval_bra": ["................", "................", "...oo......oo...", "...oho....oho...", "...oho....oho...", "..oohooooooohoo.",
                     "..ohhhhhhhhhhho.", "..olllllLllllLo.", "..olllllLllllLo.", "..ollllLLlllLLo.", "..ohhhhhhhhhhho.", "...ooooooooooo..",
                     "................", "................", "................", "................"],
    "waste": ["................", "................", "................", "................", "................", "......oo........",
              ".....obno.......", "....obbbBo......", "....oBBBBo......", "...obnbbbBo.....", "..obbbbbbbBo....", "..oBBBBBBBBo....",
              ".obnbbbbbbbBo...", ".oBBBBBBBBBBo...", "..oooooooooo....", "................"],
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
    worn = {"shirt": shirt(), "trousers": trousers(), "underwear": underpants(), "bra": bra()}
    items = {"shirt": "medieval_shirt", "trousers": "medieval_trousers", "underwear": "medieval_underpants", "bra": "medieval_bra"}
    save("clothing/undergarment", undergarment())
    for i, (kind, img) in enumerate(worn.items()):
        small = icon(ICONS[items[kind]], PAL)
        for stage in range(1, 6):
            save(f"clothing/{kind}_{stage}", dirt(img, stage, 10 + i))
            save(f"item/{items[kind]}_{stage}", dirt(small, stage, 20 + i))
    save("item/waste", icon(ICONS["waste"], PAL))
    save("item/urine_bucket", bucket())

    s = canvas(16)
    fill(s, 0, 0, 16, 16, (104, 70, 40), 5, 14)
    s[1::4, :, :3] *= 0.85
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
    for item in ("medieval_shirt", "medieval_trousers", "medieval_underpants", "medieval_bra"):
        for stage in range(1, 6):
            data = {"parent": "item/generated", "textures": {"layer0": f"realisticlife:item/{item}_{stage}"}}
            if stage == 1:
                data["overrides"] = [{"predicate": {"realisticlife:stage": s / 5 - 0.05}, "model": f"realisticlife:item/{item}_{s}"} for s in range(2, 6)]
            put(A / f"models/item/{item}{'' if stage == 1 else f'_{stage}'}.json", data)
    for item in ("waste", "urine_bucket"):
        put(A / f"models/item/{item}.json", {"parent": "item/generated", "textures": {"layer0": f"realisticlife:item/{item}"}})
    layers = [((3, 3), (13, 13)), ((4, 3.5), (12.5, 12)), ((4.5, 5), (11.5, 12)), ((6, 5.5), (11, 10.5)), ((7, 7), (9.5, 9.5))]
    for n in range(1, 6):
        put(A / f"models/block/waste_{n}.json", {"textures": {"all": "realisticlife:block/waste", "particle": "realisticlife:block/waste"},
            "elements": [cube([a[0], i * 2, a[1]], [b[0], i * 2 + 2, b[1]], "#all") for i, (a, b) in enumerate(layers[:n])]})
    put(A / "blockstates/waste.json", {"variants": {f"layers={n}": {"model": f"realisticlife:block/waste_{n}"} for n in range(1, 6)}})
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
