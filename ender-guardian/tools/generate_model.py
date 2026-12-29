#!/usr/bin/env python3
"""The dragon: one description of all boxes gives the Java mesh (DragonMesh) and both textures, so they always fit.

Units are 1/16 block at the size of the guardian. y points down, the feet stand at y = 0, the front is -z, right is -x.
"""
import random
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources/assets/enderguardian"
SIZE = 512
PARTS = {}          # name: (parent, pivot, rotation, boxes, mirrored)
CUBES = {}          # (size, material, seed): (u, v)


def part(name, parent, pivot, *boxes, rot=(0, 0, 0), mirror=False):
    """box: (x, y, z, w, h, d, material)"""
    PARTS[name] = (parent, pivot, rot, boxes, mirror)


def both(name, parent, pivot, *boxes, rot=(0, 0, 0)):
    """The same part on the right and, mirrored, on the left side."""
    for side, sign in (("right", 1), ("left", -1)):
        own = parent.replace("*", side)
        flipped = [(b[0] if sign > 0 else -b[0] - b[3], *b[1:]) for b in boxes]
        part(f"{side}_{name}", own, (pivot[0] * sign, *pivot[1:]), *flipped, rot=(rot[0], rot[1] * sign, rot[2] * sign),
             mirror=sign < 0)


# ---- torso -----------------------------------------------------------------------------------------------------------
part("chest", "root", (0, -32, 0), (-8, -8, -17, 16, 15, 17, "scale"), (-6, 5, -16, 12, 4, 16, "front"), (-6, -5, -18.5, 12, 11, 3, "front"),
     (-1, -12, -14, 2, 5, 5, "spike"), (-1, -11, -6, 2, 4, 5, "spike"),
     # shoulders
     (-9.5, -6, -15, 3, 11, 11, "scale"), (6.5, -6, -15, 3, 11, 11, "scale"))
part("hips", "chest", (0, 0, 0), (-7, -7, -1, 14, 13, 17, "scale"), (-5, 4.5, -1, 10, 3, 15, "front"),
     (-1, -10.5, 2, 2, 4, 5, "spike"), (-1, -10, 10, 2, 4, 4, "spike"))
# ---- regalia: a violet mantle with golden clasps
part("collar", "chest", (0, -2, -16), (-6.5, -7, -2.5, 13, 13, 3, "cloth"), (-2.5, 3.5, -4, 5, 5, 2, "clasp"))
both("mantle", "chest", (-7.5, -8.5, -13), (-1.5, 0, 0, 1, 13, 10, "cloth"), (-2, -1, 2.5, 2, 5, 5, "clasp"), rot=(0, 0, 0.08))
# ---- neck and head ---------------------------------------------------------------------------------------------------
widths = [10, 9, 8, 8, 7, 7]
for i, w in enumerate(widths):
    boxes = [(-w / 2, -w / 2, -7, w, w, 8, "scale"), (-w / 2 + 1.5, w / 2 - 1, -7, w - 3, 2, 7, "belly"), (-1, -w / 2 - 3, -5, 2, 3, 4, "spike")]
    part(f"neck{i + 1}", "chest" if i == 0 else f"neck{i}", (0, -3, -15) if i == 0 else (0, 0, -6.5), *boxes)
part("head", "neck6", (0, 0, -6), (-6, -6, -10, 12, 10, 11, "face"), (-4, -2.5, -19, 8, 5, 9, "snout"), (-3, -3.5, -17, 6, 1, 8, "scale"),
     (-3.5, 2.2, -18.5, 1, 2, 1, "claw"), (2.5, 2.2, -18.5, 1, 2, 1, "claw"), (-3.5, 2.2, -14, 1, 1, 1, "claw"), (2.5, 2.2, -14, 1, 1, 1, "claw"),
     (-1, -9, -7, 2, 3, 5, "spike"))
part("jaw", "head", (0, 2.4, -8), (-3.5, 0, -10, 7, 2, 10, "jaw"), (-4.5, 0, -1, 9, 2.5, 7, "jaw"), (-3, -1, -9.5, 1, 1, 1, "claw"), (2, -1, -9.5, 1, 1, 1, "claw"))
part("tongue", "jaw", (0, -0.2, -1), (-1.5, -0.4, -8, 3, 1, 8, "tongue"))
both("eye", "head", (-6, -1.8, -6.5), (-0.35, -2, -2.5, 1, 4, 5, "eye"))
both("lid", "head", (-6.1, -3.8, -6.5), (-0.7, -0.4, -3, 1.5, 1.4, 6, "lid"))
both("ear", "head", (-5.5, -2, -1), (-7, -2.5, 0, 7, 5, 1, "fin"), rot=(0, 0.5, 0.25))
both("cheek", "head", (-5, 2, 0), (-5, -1, 0, 5, 3, 1, "fin"), rot=(0, 0.6, -0.35))
both("horn", "head", (-3.8, -5, -2), (-2, -7, -2, 4, 8, 4, "horn"), rot=(-0.62, 0, -0.30))
both("horn_mid", "*_horn", (0, -6.5, 0), (-1.6, -7, -1.6, 3.2, 7, 3.2, "horn2"), rot=(-0.42, 0, 0.12))
both("horn_tip", "*_horn_mid", (0, -6.5, 0), (-1, -7, -1, 2, 7, 2, "horn3"), rot=(0.55, 0, 0.18))
both("small_horn", "head", (-5.4, -4, 0.5), (-1, -5, -1, 2, 6, 2, "horn3"), rot=(-1.0, 0, -0.75))
# ---- legs ------------------------------------------------------------------------------------------------------------
both("arm", "chest", (-7.5, 0, -11), (-4, -3, -4, 6, 18, 8, "scale"))
both("forearm", "*_arm", (-1, 14, 0), (-2.5, -1, -3, 5, 16, 6, "scale"), (-3, 9, -3.5, 6, 3, 7, "gold"), (-1, 1, 3, 2, 5, 2, "spike"))
both("hand", "*_forearm", (0, 15, 0), (-3, -1, -6, 6, 4, 9, "scale"), (-3, 0.6, -9, 1.5, 2.4, 3, "claw"), (-0.75, 0.6, -9.5, 1.5, 2.4, 3.5, "claw"),
     (1.5, 0.6, -9, 1.5, 2.4, 3, "claw"))
both("thigh", "hips", (-6, -1, 11), (-4, -4, -6, 7, 19, 12, "scale"))
both("shin", "*_thigh", (-0.5, 14, 2), (-3, -1, -3, 6, 17, 7, "scale"), (-1, 0, 4, 2, 5, 2, "spike"))
both("foot", "*_shin", (0, 16, 1), (-3.5, -1, -9, 7, 4, 12, "scale"), (-3.5, 0.6, -12, 2, 2.4, 3, "claw"), (-1, 0.6, -12.5, 2, 2.4, 3.5, "claw"),
     (1.5, 0.6, -12, 2, 2.4, 3, "claw"))
# ---- wings: upper arm, forearm and hand, each with its own skin
both("wing", "chest", (-6.5, -7, -9), (-27, -2.5, -2.5, 28, 5, 5, "bone"), (-26, 0, 2, 27, 0, 33, "skin1"))
both("wing_mid", "*_wing", (-26, 0, 0), (-30, -2, -2, 31, 4, 4, "bone"), (-2, -6, -2, 3, 5, 3, "claw"), (-30, 0, 1.5, 30, 0, 37, "skin2"),
     (-29, -0.8, 1.5, 1.6, 1.6, 33, "bone"))
both("wing_tip", "*_wing_mid", (-29, 0, 0), (-32, -1.3, -1.3, 33, 2.6, 2.6, "bone"), (-32, 0, 1, 32, 0, 36, "skin3"),
     (-15, -0.6, 1, 1.2, 1.2, 29, "bone"))
# ---- tail ------------------------------------------------------------------------------------------------------------
tail = [10, 9, 8, 8, 7, 6, 5, 5, 4, 3]
for i, w in enumerate(tail):
    boxes = [(-w / 2, -w / 2, -1, w, w, 9, "scale"), (-w / 2 + 1, w / 2 - 1, 0, w - 2, 1.6, 8, "belly"), (-1, -w / 2 - 2.6, 2, 2, 3, 4, "spike")]
    if i == 9:
        boxes += [(-7, 0, 1, 14, 0, 15, "blade"), (-1, -1, 7, 2, 2, 8, "horn3")]
    part(f"tail{i + 1}", "hips" if i == 0 else f"tail{i}", (0, -2, 15) if i == 0 else (0, 0, 8), *boxes)

# ---- atlas -----------------------------------------------------------------------------------------------------------
DARK = np.array([(17, 14, 24), (26, 22, 36), (36, 31, 49), (48, 42, 65), (63, 55, 86), (84, 72, 114)], float)
GREY = np.array([(74, 70, 86), (98, 94, 110), (122, 118, 134), (146, 142, 157), (170, 167, 180), (196, 193, 204)], float)
VIOLET = np.array([(62, 22, 88), (92, 34, 128), (128, 52, 170), (166, 78, 208), (204, 118, 238), (240, 190, 255)], float)
GOLD = np.array([(92, 62, 24), (140, 98, 38), (190, 142, 58), (226, 184, 90), (250, 224, 150), (255, 246, 208)], float)
MANTLE = np.array([(44, 24, 66), (62, 34, 92), (84, 48, 122), (106, 64, 150), (128, 82, 174), (152, 106, 198)], float)
PINK = np.array([(110, 36, 78), (140, 50, 98), (170, 70, 122), (196, 96, 146), (216, 126, 168), (232, 160, 190)], float)
rng = np.random.default_rng(11)
NOISE = rng.random((64, 64))


def shade(ramp, t):
    return ramp[int(np.clip(round(t), 0, 5))]


def paint(material, face, p, uv, size, seed):
    """Colour (r, g, b, a) and glow (r, g, b, a) of a pixel. p: position in the box from 0 to 1, uv: pixel in the face."""
    x, y, z = p
    w, h, d = size
    u, v = uv
    n = NOISE[(v * 7 + seed * 13) % 64, (u * 5 + seed * 29) % 64]
    light = {"up": 1.0, "north": 0.35, "west": 0.0, "east": 0.0, "south": 0.0, "down": -0.9}[face]
    glow = (0, 0, 0, 0)
    if material in ("scale", "face", "snout", "jaw", "lid"):
        # Rows of overlapping scales, a violet sheen on top and a few bright specks, like stars.
        row = v // 3
        edge = (u + row % 2 * 2) % 4 == 0 or v % 3 == 2
        t = 2.3 + light - 1.1 * y + (0.0 if edge else 0.75) + (n - 0.5) * 0.7
        c = shade(DARK, t)
        if n > 0.985 and material == "scale":
            c, glow = VIOLET[5], (*VIOLET[4], 150)
        if material == "face" and face in ("west", "east"):
            front = 1 - z
            if 0.32 < front < 0.98 and 0.12 < y < 0.72:
                c = shade(DARK, 0.4)
        if material in ("snout", "jaw") and face in ("west", "east") and (y > 0.82 if material == "snout" else y < 0.2):
            c = GREY[1]
        if material == "snout" and face == "north" and y < 0.45 and (x < 0.3 or x > 0.7):
            c = shade(DARK, 0)
        if material == "jaw" and face == "down":
            c = shade(GREY, 2.4 - (v % 4 == 0) + (n - 0.5))
        return (*c, 255), glow
    if material == "belly":
        along = z if d > h or face == "down" else y
        length = d if d > h or face == "down" else h
        plate = along * length % 4
        t = 3.4 + light * 0.8 - 1.2 * abs(x - 0.5) + (n - 0.5) * 0.6
        c = shade(GREY, t)
        if plate < 1:
            c = VIOLET[1] * 0.8
        elif plate > 3:
            c = shade(GREY, t + 0.9)
        return (*c, 255), glow
    if material == "front":
        # Chest and stomach: dark armour like the rest of her body, broad plates with a pale edge and a row of violet stars.
        along = z if face in ("up", "down", "west", "east") and d > h else y
        length = d if face in ("up", "down", "west", "east") and d > h else h
        pixel = int(along * length)
        middle = abs(x - 0.5) * w if face not in ("west", "east") else 99
        # Every plate is an arrow that points backwards.
        plate = (pixel + int(min(middle, 6) * 0.7)) % 5
        t = 2.7 + light * 0.5 - 0.16 * min(middle, 6) + (n - 0.5) * 0.7
        c = shade(DARK, t)
        if plate == 0:
            c = shade(DARK, 0.2)
        elif plate == 1:
            c = shade(DARK, t + 1.6) if middle > 1.5 else shade(GREY, 1.2 + (n - 0.5))
        elif plate == 3 and middle < 0.8:
            c, glow = VIOLET[4], (*VIOLET[3], 210)
        return (*c, 255), glow
    if material in ("spike", "claw"):
        t = (2.0 if material == "spike" else 3.4) + light - 1.4 * (y if material == "claw" else 1 - y) * -1 + (n - 0.5) * 0.5 - 0.7
        return (*shade(GREY, t), 255), glow
    if material.startswith("horn"):
        level = {"horn": 0, "horn2": 1, "horn3": 2}[material]
        t = 1.0 + level * 0.9 + 1.5 * (1 - y) + light * 0.3 + (0.6 if (u + v) % 5 == 0 else 0) + (n - 0.5) * 0.4
        ring = material != "horn3" and v in ((1, 2) if material == "horn" else (1,)) and face not in ("up", "down")
        if ring:
            return (*VIOLET[4], 255), (*VIOLET[4], 255)
        return (*shade(GREY, t), 255), glow
    if material == "bone":
        t = 2.3 + light * 1.2 + (n - 0.5) * 0.6 + 0.8 * (x > 0.94 or x < 0.03)
        return (*shade(GREY, t), 255), glow
    if material.startswith("skin") or material == "blade":
        # x runs from the tip (0) to the root (1), z from the bone (0) to the free edge (1), which hangs in curves.
        if material == "blade":
            limit = 1 - abs(x - 0.5) * 1.5
            if not 0.06 < z < limit + 0.02:
                return (0, 0, 0, 0), glow
            c = shade(VIOLET, 0.6 + 3.2 * z + (n - 0.5) * 0.7)
            return (*c, 255), ((*c, 90) if z > limit - 0.1 else glow)
        k = {"skin1": 1, "skin2": 2, "skin3": 2}[material]
        part_x = x * k % 1
        if material == "skin1":
            limit = 0.98 - 0.30 * x - 0.16 * np.sin(np.pi * x)
        elif material == "skin2":
            limit = 0.98 - 0.13 * np.sin(np.pi * part_x)
        else:
            limit = 0.10 + 0.88 * x ** 0.75 - 0.12 * np.sin(np.pi * part_x)
        if z > limit:
            return (0, 0, 0, 0), glow
        t = 0.2 + 3.0 * (z / max(limit, 0.05)) ** 1.7 + (n - 0.5) * 0.5
        vein = abs(np.sin((x * 9 + z * 2.2) * np.pi * 0.5)) < 0.07 and z > 0.08
        c = shade(VIOLET, t) * (0.70 if vein else 0.92)
        if t < 1.0:
            c = (c + DARK[2]) / 2
        if limit - z < 0.03:
            c = VIOLET[4]
            glow = (*VIOLET[3], 110)
        if n > 0.988:
            c, glow = VIOLET[5], (*VIOLET[5], 200)
        return (*c, 255), glow
    if material == "fin":
        t = 0.6 + 3.0 * (1 - x) + (n - 0.5) * 0.5
        c = shade(VIOLET, t) if (v % 2 or x > 0.8) else DARK[3]
        return (*c, 255), glow
    if material in ("gold", "clasp"):
        fw, fh = {"up": (w, d), "down": (w, d), "north": (w, h), "south": (w, h)}.get(face, (d, h))
        t = 2.6 + light + (n - 0.5) * 0.6 - y
        rim = u in (0, fw - 1) or v in (0, fh - 1)
        if material == "gold":
            t += 1.0 if v == 0 else -1.0 if v == fh - 1 else (0.8 if u % 3 == 0 else -0.6)
        elif not rim:
            if u == fw // 2 and v == fh // 2:
                return (*VIOLET[5], 255), (*VIOLET[4], 255)
            t -= 1.6
        return (*shade(GOLD, t), 255), glow
    if material == "cloth":
        fw, fh = {"up": (w, d), "down": (w, d), "north": (w, h), "south": (w, h)}.get(face, (d, h))
        t = 3.0 + light * 0.6 - 0.9 * y + 0.8 * np.sin(u * 1.3) * 0.6 + (n - 0.5) * 0.4
        c = shade(MANTLE, t)
        if v >= fh - 3 and h > 4:
            c = MANTLE[0] if (v == fh - 2) == ((u // 2) % 2 == 0) else MANTLE[4]
        if v == fh - 1 or v == 0:
            c = GOLD[2]
        return (*c, 255), glow
    if material == "tongue":
        return (*shade(PINK, 2.8 + light + (n - 0.5) * 0.6 - (abs(x - 0.5) < 0.2)), 255), glow
    if material == "eye":
        # z runs from the nose (0) to the ear (1): a tall slit in a glowing iris.
        if face not in ("west", "east"):
            c = VIOLET[3]
        elif abs(z - 0.5) < 0.12:
            c = np.array((22, 4, 34))
        elif v == 0 and z < 0.5:
            c = np.array((255, 240, 255))
        else:
            c = VIOLET[4] if v < h - 1 else VIOLET[3]
        return (*c, 255), (*c, 255)
    raise ValueError(material)


def dims(box):
    return tuple(int(np.ceil(value)) for value in box[3:6])


def atlas():
    """Shelf packing, largest first. Mirrored parts share the space of the right side."""
    wanted = {}
    for name, (_, _, _, boxes, _) in PARTS.items():
        for i, box in enumerate(boxes):
            wanted.setdefault((name.removeprefix("right_").removeprefix("left_"), i), (dims(box), box[6]))
    x = y = shelf = 0
    colour, glow = np.zeros((SIZE, SIZE, 4)), np.zeros((SIZE, SIZE, 4))
    for seed, (key, ((w, h, d), material)) in enumerate(sorted(wanted.items(), key=lambda e: -(e[1][0][1] + e[1][0][2]))):
        width, height = 2 * (w + d), h + d
        if x + width > SIZE:
            x, y, shelf = 0, y + shelf, 0
        assert y + height <= SIZE, "texture is full"
        shelf = max(shelf, height)
        CUBES[key] = (x, y)
        faces = {"up": (x + d, y, w, d), "down": (x + d + w, y, w, d), "west": (x, y + d, d, h), "north": (x + d, y + d, w, h),
                 "east": (x + d + w, y + d, d, h), "south": (x + 2 * d + w, y + d, w, h)}
        for face, (fx, fy, fw, fh) in faces.items():
            for v in range(fh):
                for u in range(fw):
                    a, b = (u + 0.5) / fw, (v + 0.5) / fh
                    p = {"up": (a, 0, 1 - b), "down": (a, 1, 1 - b), "north": (a, b, 0), "south": (1 - a, b, 1), "west": (0, b, 1 - a),
                         "east": (1, b, a)}[face]
                    colour[fy + v, fx + u], glow[fy + v, fx + u] = paint(material, face, p, (u, v), (w, h, d), seed)
        x += width
    print("atlas filled to", y + shelf)
    folder = RES / "textures/entity"
    folder.mkdir(parents=True, exist_ok=True)
    for name, image in (("dragon", colour), ("dragon_glow", glow)):
        Image.fromarray(np.clip(image, 0, 255).astype(np.uint8), "RGBA").save(folder / f"{name}.png", optimize=True)


def java():
    f = lambda value: f"{round(float(value), 4)}F"
    rows = []
    for name, (parent, pivot, rot, boxes, mirror) in PARTS.items():
        build = "CubeListBuilder.create()"
        for i, (bx, by, bz, w, h, d, _) in enumerate(boxes):
            u, v = CUBES[(name.removeprefix("right_").removeprefix("left_"), i)]
            iw, ih, idd = dims((0, 0, 0, w, h, d))
            # The texture is laid out for whole pixels, odd sizes shrink the box around its middle.
            grow = [(w - iw) / 2, (h - ih) / 2, (d - idd) / 2]
            build += (f"\n                .texOffs({u}, {v}){'.mirror()' if mirror else ''}.addBox({f(bx + grow[0])}, "
                      f"{f(by + grow[1])}, {f(bz + grow[2])}, {f(iw)}, {f(ih)}, {f(idd)}, "
                      f"new CubeDeformation({f(grow[0])}, {f(grow[1])}, {f(grow[2])}))")
        rows.append(f'        parts.put("{name}", parts.get("{parent}").addOrReplaceChild("{name}", {build},\n'
                    f"                PartPose.offsetAndRotation({', '.join(f(v) for v in (*pivot, *rot))})));")
    half = len(rows) // 2
    code = f'''package com.enderguardian.client.model;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

import java.util.HashMap;
import java.util.Map;

/** Generated by tools/generate_model.py together with the textures. Change the shape there. */
public final class DragonMesh {{
    private DragonMesh() {{
    }}

    public static LayerDefinition create() {{
        MeshDefinition mesh = new MeshDefinition();
        Map<String, PartDefinition> parts = new HashMap<>();
        parts.put("root", mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.ZERO));
        front(parts);
        back(parts);
        return LayerDefinition.create(mesh, {SIZE}, {SIZE});
    }}

    private static void front(Map<String, PartDefinition> parts) {{
{chr(10).join(rows[:half])}
    }}

    private static void back(Map<String, PartDefinition> parts) {{
{chr(10).join(rows[half:])}
    }}
}}
'''
    code = code.replace("addBox(-0.0F", "addBox(0.0F")
    path = ROOT / "src/main/java/com/enderguardian/client/model/DragonMesh.java"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(code)


atlas()
java()

TEXTURES = RES / "textures/entity"
# How she falls apart: every opaque pixel vanishes at its own time, transparent ones are gone from the beginning.
body = Image.open(TEXTURES / "dragon.png").convert("RGBA")
noise = random.Random(9)
dissolve = Image.new("RGBA", body.size)
for y in range(body.height):
    for x in range(body.width):
        if body.getpixel((x, y))[3] > 25:
            dissolve.putpixel((x, y), (255, 255, 255, noise.randint(8, 255)))
dissolve.save(TEXTURES / "dragon_dissolve.png")
