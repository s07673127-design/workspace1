#!/usr/bin/env python3
"""Textures of the Memory Stone and the relic, and the mod logo."""
from pathlib import Path
import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources"
TEX = OUT / "assets/enderguardian/textures"
rng = np.random.default_rng(3)
STONE = [(24, 18, 34), (34, 26, 48), (46, 36, 64), (60, 48, 82)]
GLOW = [(128, 52, 170), (204, 118, 238), (245, 210, 255)]


def stone():
    noise = rng.random((16, 16))
    image = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            image[y, x] = (*STONE[int(noise[y, x] * 2.4) + (y < 2)], 255)
    return image


def draw(rows, colours):
    image = np.zeros((16, 16, 4), np.uint8)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c in colours:
                image[y, x] = (*colours[c], 255)
    return image


side = stone()
# a dragon eye with runes above and below
eye = ["................", "................", "................", "......1..1......", ".......11.......", "................", ".....111111.....",
       "....12233221....", "....12200221....", "....12233221....", ".....111111.....", "................", ".......11.......", "......1..1......"]
for y, row in enumerate(eye):
    for x, c in enumerate(row):
        if c != ".":
            side[y, x] = (*(GLOW[int(c) - 1] if c != "0" else (20, 4, 32)), 255)
top = stone()
top[3:13, 3:13, :3] = (top[3:13, 3:13, :3] * 1.25).clip(0, 255)
for i in range(16):
    top[0, i, :3] = top[15, i, :3] = top[i, 0, :3] = top[i, 15, :3] = STONE[0]
top[7:9, 7:9, :3] = GLOW[1]
relic = draw(["................", "......kkkk......", "....kkggggkk....", "...kgghhhhggk...", "..kghk....kghk..", "..kgk......kgk..", "..kgk......kgk..",
              "..kgk......kgk..", "..kggk....kggk..", "...kggkkkkggk...", "....kggvvggk....", ".....kvwwvk.....", ".....kvwvvk.....", "......kvvk......",
              ".......kk......."],
             {"k": (60, 36, 20), "g": (200, 148, 60), "h": (252, 226, 150), "v": (150, 64, 196), "w": (240, 190, 255)})
disc = draw(["................", "................", "................", "................", "................", ".....kkkkkk.....", "...kkddddddkk...",
             "..kddldddddddk..", "..kdlddvwvdddk..", "..kdddvwkwvddk..", "..kddddvwvdldk..", "..kdddddddlddk..", "...kkddddddkk...", ".....kkkkkk.....",
             "................", "................"],
            {"k": (18, 12, 26), "d": (38, 28, 54), "l": (74, 58, 100), "v": (150, 64, 196), "w": (240, 190, 255)})
for folder, name, image in (("block", "memory_stone", side), ("block", "memory_stone_top", top), ("item", "dragon_relic", relic), ("item", "music_disc_ender_song", disc)):
    (TEX / folder).mkdir(parents=True, exist_ok=True)
    Image.fromarray(image, "RGBA").save(TEX / folder / f"{name}.png")
big = np.zeros((128, 128, 4), np.uint8)
big[..., 3] = 255
yy, xx = np.mgrid[0:128, 0:128]
r = np.hypot((xx - 63.5) / 58, (yy - 63.5) / 34)
big[..., :3] = np.array(STONE[0])
iris = r < 1
big[iris, :3] = (np.array(GLOW[0]) * (1 - r[iris, None]) + np.array(GLOW[1]) * r[iris, None]).astype(np.uint8)
big[np.hypot((xx - 63.5) / 9, (yy - 63.5) / 32) < 1, :3] = (16, 4, 26)
Image.fromarray(big, "RGBA").resize((32, 32), Image.BOX).resize((128, 128), Image.NEAREST).save(OUT / "enderguardian_logo.png")
