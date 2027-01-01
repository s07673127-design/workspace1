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
         "stray": ("Snow Bandit", "Снежный бандит", "mutters", "бормочет"),
         "wither_skeleton": ("Wither Bandit", "Бандит-иссушитель", "mutters", "бормочет")}
en, ru = {}, {}
for mob, (e, r, em, rm) in NAMES.items():
    en[f"entity.minecraft.{mob}"], ru[f"entity.minecraft.{mob}"] = e, r
    en[f"item.minecraft.{mob}_spawn_egg"], ru[f"item.minecraft.{mob}_spawn_egg"] = f"{e} Spawn Egg", f"Яйцо призыва ({r.lower()})"
    for event, (ev, rv) in {"ambient": (em, rm), "ambient_water": (em, rm), "hurt": ("is hurt", "ранен"), "death": ("dies", "погибает")}.items():
        if event != "ambient_water" or mob == "drowned":
            en[f"subtitles.entity.{mob}.{event}"], ru[f"subtitles.entity.{mob}.{event}"] = f"{e} {ev}", f"{r} {rv}"
for block, (e, r) in {"zombie_head": ("Bandit Head", "Голова бандита"), "zombie_wall_head": ("Bandit Head", "Голова бандита"), "skeleton_skull": ("Bandit Archer Head", "Голова лучника"),
                      "skeleton_wall_skull": ("Bandit Archer Head", "Голова лучника"), "wither_skeleton_skull": ("Wither Bandit Head", "Голова бандита-иссушителя"),
                      "wither_skeleton_wall_skull": ("Wither Bandit Head", "Голова бандита-иссушителя")}.items():
    en[f"block.minecraft.{block}"], ru[f"block.minecraft.{block}"] = e, r
for code, texts in (("en_us", en), ("ru_ru", ru)):
    path = PACK / f"assets/minecraft/lang/{code}.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(texts, ensure_ascii=False, indent=1), "utf-8")


def write(namespace, texts):
    for code, n in (("en_us", 0), ("ru_ru", 1)):
        path = PACK / f"assets/{namespace}/lang/{code}.json"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps({k: v[n] for k, v in texts.items()}, ensure_ascii=False, indent=1), "utf-8")


def mobs(namespace, names):
    out = {}
    for mob, (e, r) in names.items():
        out[f"entity.{namespace}.{mob}"] = (e, r)
        out[f"item.{namespace}.{mob}_spawn_egg"] = (f"{e} Spawn Egg", f"Яйцо призыва ({r.lower()})")
    return out


dwarfs = {"villager": ("Dwarf Bandit", "Гном-бандит"), "guard": ("Dwarf Bandit Guard", "Гном-бандит: страж"), "blacksmith": ("Dwarf Bandit Hammerer", "Гном-бандит: молотобоец"),
          "innkeeper": ("Dwarf Bandit Bomber", "Гном-бандит: подрывник"), "jeweler": ("Dwarf Bandit Looter", "Гном-бандит: мародёр"), "king": ("Dwarf Bandit King", "Король гномов-бандитов")}
hunts = {"blacksmith": ("Kill %s dwarf bandit hammerers.", "Убей гномов-молотобойцев: %s."), "guard": ("Kill %s dwarf bandit guards.", "Убей стражей гномов-бандитов: %s."),
         "innkeeper": ("Kill %s dwarf bandit bombers before they detonate.", "Убей гномов-подрывников, пока они не взорвались: %s."),
         "king": ("Defeat a dwarf bandit king and end its command.", "Победи короля гномов-бандитов."), "villager": ("Kill %s dwarf bandits.", "Убей гномов-бандитов: %s.")}
write("dwarfs_tyranny", {**mobs("dwarfs_tyranny", {f"skeleton_dwarf_{k}": v for k, v in dwarfs.items()}),
                         **{f"quest.dwarfs_tyranny.skeleton_dwarf_{k}_hunt.description": v for k, v in hunts.items()},
                         "quest.dwarfs_tyranny.skeleton_hunt.title": ("Archer Hunt", "Охота на лучников"),
                         "quest.dwarfs_tyranny.skeleton_hunt.description": ("Kill %s bandit archers roaming near the dwarf roads", "Убей бандитов-лучников у дорог гномов: %s"),
                         "quest.dwarfs_tyranny.wither_skeleton_hunt.description": ("Kill %s wither bandits in a Nether fortress.", "Убей бандитов-иссушителей в крепости Незера: %s."),
                         "quest.dwarfs_tyranny.heart_of_the_stone.description": (
                             "Defeat %s dwarf bandit kings to honor the ancient clans, then return to the king to receive the music disc Heart of the Stone.",
                             "Победи королей гномов-бандитов (%s) в честь древних кланов и вернись к королю за пластинкой «Heart of the Stone».")})
write("galosphere", mobs("galosphere", {"preserved": ("Cave Cannibal", "Пещерный каннибал"), "berserker": ("Cannibal Chief", "Вождь каннибалов")}))
write("betternether", mobs("betternether", {"jungle_skeleton": ("Jungle Bandit", "Бандит джунглей")}))
hyw = {"skeleton": ("Bandit Soldier", "Солдат-бандит"), "skeleton_archer": ("Bandit Archer", "Бандит-лучник"), "skeleton_light_cavalry": ("Bandit Light Cavalry", "Лёгкая конница бандитов"),
       "skeleton_mounted_archer": ("Bandit Mounted Archer", "Конный лучник бандитов"), "wither_skeleton": ("Wither Bandit", "Бандит-иссушитель"), "skeleton_mage": ("Bandit Mage", "Маг бандитов"),
       "wither_skeleton_mage": ("Wither Bandit Mage", "Маг-иссушитель"), "skeleton_siege_engineer": ("Bandit Siege Engineer", "Осадный инженер бандитов")}
write("hundred_years_war", {f"entity.hundred_years_war.hyw_{k}": v for k, v in hyw.items()})
write("spartanweaponry", {"block.spartanweaponry.drowned_head": ("River Pirate Head", "Голова речного пирата"), "block.spartanweaponry.husk_head": ("Desert Bandit Head", "Голова пустынного бандита"),
                          "block.spartanweaponry.stray_skull": ("Snow Bandit Head", "Голова снежного бандита")})
write("bandits", {"subtitles.bandits.dwarf.ambient": ("Dwarf bandit mutters", "Гном-бандит ворчит"), "subtitles.bandits.dwarf.hurt": ("Dwarf bandit is hurt", "Гном-бандит ранен"),
                  "subtitles.bandits.dwarf.death": ("Dwarf bandit dies", "Гном-бандит погибает"), "subtitles.bandits.dwarf.shout": ("Dwarf bandit shouts", "Гном-бандит кричит"),
                  "subtitles.bandits.cannibal.ambient": ("Cannibal whispers", "Каннибал шепчет"), "subtitles.bandits.cannibal.hurt": ("Cannibal is hurt", "Каннибал ранен"),
                  "subtitles.bandits.cannibal.death": ("Cannibal dies", "Каннибал погибает"), "subtitles.bandits.cannibal.chief_ambient": ("Cannibal chief growls", "Вождь каннибалов рычит"),
                  "subtitles.bandits.cannibal.chief_hurt": ("Cannibal chief is hurt", "Вождь каннибалов ранен"), "subtitles.bandits.cannibal.chief_death": ("Cannibal chief dies", "Вождь каннибалов погибает"),
                  "subtitles.bandits.cannibal.chief_roar": ("Cannibal chief roars", "Вождь каннибалов ревёт")})
(PACK / "pack.mcmeta").write_text(json.dumps({"pack": {"pack_format": 15, "description": "§6Bandits§r\n§7Part of the mod, always on"}},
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
