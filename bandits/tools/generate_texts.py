#!/usr/bin/env python3
"""Writes names, subtitles, pack.mcmeta and pack.png."""
import json
from pathlib import Path
import numpy as np
from PIL import Image
import generate_skins

PACK = generate_skins.PACK
NAMES = {"zombie": ("Bandit", "Бандит", "mutters", "бормочет"), "husk": ("Desert Bandit", "Пустынный бандит", "mutters", "бормочет"),
         "drowned": ("River Pirate", "Речной пират", "mutters", "бормочет"), "skeleton": ("Bandit Archer", "Бандит-лучник", "mutters", "бормочет"),
         "stray": ("Snow Bandit", "Снежный бандит", "mutters", "бормочет")}
en, ru = {}, {}
for mob, (e, r, em, rm) in NAMES.items():
    en[f"entity.minecraft.{mob}"], ru[f"entity.minecraft.{mob}"] = e, r
    en[f"item.minecraft.{mob}_spawn_egg"], ru[f"item.minecraft.{mob}_spawn_egg"] = f"{e} Spawn Egg", f"Яйцо призыва ({r.lower()})"
    for event, (ev, rv) in {"ambient": (em, rm), "ambient_water": (em, rm), "hurt": ("is hurt", "ранен"), "death": ("dies", "погибает")}.items():
        if event != "ambient_water" or mob == "drowned":
            en[f"subtitles.entity.{mob}.{event}"], ru[f"subtitles.entity.{mob}.{event}"] = f"{e} {ev}", f"{r} {rv}"
for code, texts in (("en_us", en), ("ru_ru", ru)):
    path = PACK / f"assets/minecraft/lang/{code}.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(texts, ensure_ascii=False, indent=1), "utf-8")
(PACK / "pack.mcmeta").write_text(json.dumps({"pack": {"pack_format": 15, "description": "§6Bandits§r\n§746 bandits instead of zombies and skeletons"}},
                                            ensure_ascii=False, indent=1), "utf-8")
icon = Image.new("RGBA", (128, 128), (58, 48, 40, 255))
for i, name in enumerate(("red_hood", "beige_scarf", "black_mask")):
    skin = generate_skins.Skin("x")
    skin.a = generate_skins.paint(name, generate_skins.RAIDERS[name])
    size = 72 if i == 1 else 56
    for part in ("head", "head+"):
        x, y, w, h = skin.face(part, "front")
        face = Image.fromarray(skin.a[y:y + h, x:x + w]).resize((size, size), 0)
        icon.alpha_composite(face, ((0, 28, 72)[i], (18, 48, 18)[i]))
icon.save(PACK / "pack.png")
