#!/usr/bin/env python3
"""Writes models, trades, quests and languages of Civilizations:  python3 tools/generate_data.py"""
import json
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "src/main/resources"
A, D = RES / "assets/civilizations", RES / "data/civilizations"
EN, RU = {}, {}


def put(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def t(key, en, ru):
    assert key not in EN, key
    EN[key], RU[key] = en, ru


def rid(name):
    return name if ":" in name else "minecraft:" + name


def stack(text):
    """'3 iron_ingot', 'c:item' for this mod, optional '#enchantment=level,...' or '#potion=name'"""
    text, _, extra = text.partition("#")
    count, _, name = text.strip().rpartition(" ")
    out = {"item": rid(name.replace("c:", "civilizations:")), "count": int(count or 1)}
    if extra.startswith("potion="):
        out["nbt"] = '{Potion:"minecraft:%s"}' % extra[7:]
    elif extra:
        ench = [e.split("=") for e in extra.split(",")]
        key = "StoredEnchantments" if name == "enchanted_book" else "Enchantments"
        out["nbt"] = "{%s:[%s]}" % (key, ",".join('{id:"minecraft:%s",lvl:%ss}' % (n, l) for n, l in ench))
    return out


# ---- models, tags, spawning, loot --------------------------------------------------------------------------------------
for name in ("bastion_crest", "memory_pearl", "ancient_relic", "starlit_lantern"):
    put(A / f"models/item/{name}.json", {"parent": "item/generated", "textures": {"layer0": f"civilizations:item/{name}"}})
for name in ("gilded_war_blade", "gilded_pickaxe"):
    put(A / f"models/item/{name}.json", {"parent": "item/handheld", "textures": {"layer0": f"civilizations:item/{name}"}})
put(A / "models/item/enderman_elder_spawn_egg.json", {"parent": "item/template_spawn_egg"})
for hanging, suffix in ((False, ""), (True, "_hanging")):
    put(A / f"models/block/starlit_lantern{suffix}.json",
        {"parent": "block/template_hanging_lantern" if hanging else "block/template_lantern", "render_type": "minecraft:cutout",
         "textures": {"lantern": "civilizations:block/starlit_lantern"}})
put(A / "blockstates/starlit_lantern.json", {"variants": {"hanging=false": {"model": "civilizations:block/starlit_lantern"},
                                                          "hanging=true": {"model": "civilizations:block/starlit_lantern_hanging"}}})
put(D / "loot_tables/blocks/starlit_lantern.json", {"type": "minecraft:block", "pools": [
    {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "civilizations:starlit_lantern"}],
     "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
put(D / "loot_tables/entities/enderman_elder.json", {"type": "minecraft:entity", "pools": [
    {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:ender_pearl", "functions": [
        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}]}]}]})
put(RES / "data/minecraft/tags/blocks/mineable/pickaxe.json", {"values": ["civilizations:starlit_lantern"]})
put(RES / "data/minecraft/tags/items/swords.json", {"values": ["civilizations:gilded_war_blade"]})
put(RES / "data/minecraft/tags/items/pickaxes.json", {"values": ["civilizations:gilded_pickaxe"]})
put(RES / "data/minecraft/tags/items/piglin_loved.json",
    {"values": ["civilizations:gilded_war_blade", "civilizations:gilded_pickaxe", "civilizations:bastion_crest"]})
put(D / "forge/biome_modifier/enderman_elder.json", {"type": "forge:add_spawns",
    "biomes": ["minecraft:end_highlands", "minecraft:end_midlands"],
    "spawners": {"type": "civilizations:enderman_elder", "weight": 1, "minCount": 1, "maxCount": 1}})
relics = {"end_city": ("chests/end_city_treasure", 0.35), "stronghold": ("chests/stronghold_library", 0.5),
          "ancient_city": ("chests/ancient_city", 0.15), "bastion": ("chests/bastion_treasure", 0.3)}
for name, (table, chance) in relics.items():
    put(D / f"loot_modifiers/relic_{name}.json", {"type": "civilizations:add_item", "item": "civilizations:ancient_relic", "conditions": [
        {"condition": "forge:loot_table_id", "loot_table_id": "minecraft:" + table},
        {"condition": "minecraft:random_chance", "chance": chance}]})
put(RES / "data/forge/loot_modifiers/global_loot_modifiers.json",
    {"replace": False, "entries": [f"civilizations:relic_{name}" for name in relics]})

# ---- trades ------------------------------------------------------------------------------------------------------------
# name: (cost, second cost, result, reputation, professions, gender, uses)
PIGLIN = {
    # Stranger: simple barter
    "blackstone": ("1 gold_ingot", "", "24 blackstone", 20, "", "", 12), "gravel": ("1 gold_ingot", "", "24 gravel", 20, "", "", 12),
    "soul_sand": ("2 gold_ingot", "", "12 soul_sand", 20, "", "", 10), "nether_brick": ("1 gold_ingot", "", "12 nether_brick", 20, "", "", 12),
    "arrows": ("2 gold_ingot", "", "12 arrow", 20, "warrior guard hunter", "male", 8),
    "gold_sword": ("4 gold_ingot", "", "golden_sword#sharpness=2", 20, "warrior blacksmith", "male", 3),
    "quartz": ("2 gold_ingot", "", "10 quartz", 20, "miner merchant", "male", 10),
    "leather": ("2 gold_ingot", "", "6 leather", 20, "hunter merchant", "female", 8),
    "porkchop": ("2 gold_ingot", "", "6 cooked_porkchop", 20, "hunter merchant elder", "female", 8),
    "string": ("1 gold_ingot", "", "8 string", 20, "merchant blacksmith", "female", 10),
    "mushrooms": ("1 gold_ingot", "", "8 crimson_fungus", 20, "miner guard", "female", 8),
    # Acquaintance: better resources
    "magma_cream": ("3 gold_ingot", "", "4 magma_cream", 40, "", "", 8), "glowstone": ("3 gold_ingot", "", "12 glowstone_dust", 40, "", "", 10),
    "obsidian": ("4 gold_ingot", "", "6 obsidian", 40, "miner guard", "", 8), "spectral": ("4 gold_ingot", "", "16 spectral_arrow", 40, "hunter guard warrior", "male", 6),
    "iron": ("3 gold_ingot", "", "8 iron_ingot", 40, "blacksmith miner", "male", 8),
    "gold_chest": ("8 gold_ingot", "", "golden_chestplate#protection=3,unbreaking=3", 40, "blacksmith guard warrior", "male", 2),
    "crying": ("4 gold_ingot", "", "4 crying_obsidian", 40, "merchant elder blacksmith", "female", 8),
    "gilded": ("5 gold_ingot", "", "6 gilded_blackstone", 40, "merchant guard", "female", 6),
    "wart": ("3 gold_ingot", "", "8 nether_wart", 40, "hunter merchant elder", "female", 8),
    "golden_carrot": ("4 gold_ingot", "", "6 golden_carrot", 40, "hunter miner", "female", 6),
    # Friend: rare materials and equipment
    "blaze_rod": ("8 gold_ingot", "", "3 blaze_rod", 60, "", "", 5), "fire_resistance": ("7 gold_ingot", "", "potion#potion=long_fire_resistance", 60, "", "", 4),
    "crossbow": ("14 gold_ingot", "", "crossbow#quick_charge=2,piercing=2", 60, "hunter warrior", "male", 2),
    "iron_sword": ("16 gold_ingot", "", "iron_sword#sharpness=4,unbreaking=3", 60, "warrior guard blacksmith", "male", 2),
    "iron_pick": ("16 gold_ingot", "", "iron_pickaxe#efficiency=4,unbreaking=3", 60, "miner blacksmith", "male", 2),
    "golden_apple": ("10 gold_ingot", "", "golden_apple", 60, "hunter merchant elder", "female", 4),
    "ghast_tear": ("9 gold_ingot", "", "2 ghast_tear", 60, "merchant elder hunter", "female", 5),
    "soul_speed": ("18 gold_ingot", "1 book", "enchanted_book#soul_speed=2", 60, "merchant elder", "female", 2),
    "shroomlight": ("4 gold_ingot", "", "8 shroomlight", 60, "miner guard blacksmith", "female", 8),
    # Ally: exclusive goods
    "scrap": ("6 gold_block", "", "netherite_scrap", 80, "", "", 2), "wither_skull": ("8 gold_block", "", "wither_skeleton_skull", 80, "warrior hunter elder", "male", 1),
    "gilded_pickaxe": ("6 gold_block", "4 diamond", "c:gilded_pickaxe", 80, "miner blacksmith", "", 1),
    "gilded_war_blade": ("6 gold_block", "4 diamond", "c:gilded_war_blade", 80, "warrior guard blacksmith", "", 1),
    "debris": ("9 gold_block", "", "2 ancient_debris", 80, "miner merchant", "male", 2),
    "enchanted_blade_book": ("5 gold_block", "1 book", "enchanted_book#fire_aspect=2,looting=3", 80, "merchant elder hunter", "female", 1),
    "snout_banner": ("3 gold_block", "", "piglin_banner_pattern", 80, "merchant elder guard", "female", 1),
    "lodestone": ("4 gold_block", "", "lodestone", 80, "miner merchant blacksmith", "female", 2),
    # Legendary Hero
    "crest": ("16 gold_block", "2 netherite_scrap", "c:bastion_crest", 95, "", "", 1),
    "upgrade": ("10 gold_block", "", "netherite_upgrade_smithing_template", 95, "blacksmith elder warrior", "", 1),
    "notch": ("20 gold_block", "", "enchanted_golden_apple", 95, "merchant elder hunter", "female", 1),
    "hero_blade": ("16 gold_block", "1 netherite_ingot", "c:gilded_war_blade#sharpness=5,looting=3,unbreaking=3,fire_aspect=2", 95, "warrior guard blacksmith", "male", 1),
    "hero_pickaxe": ("16 gold_block", "1 netherite_ingot", "c:gilded_pickaxe#efficiency=5,fortune=3,unbreaking=3", 95, "miner blacksmith", "", 1),
    "snout_trim": ("8 gold_block", "", "snout_armor_trim_smithing_template", 95, "merchant guard miner hunter", "female", 1),
}
ENDER = {
    # Hostile to Unknown: only reachable if the configured requirement is lowered
    "end_stone": ("2 ender_pearl", "", "24 end_stone", 20, "", "", 10), "pearls_for_book": ("2 book", "", "3 ender_pearl", 20, "", "", 8),
    # Recognized
    "chorus": ("3 ender_pearl", "", "8 chorus_fruit", 40, "", "", 8), "pearls": ("3 emerald", "", "2 ender_pearl", 40, "", "", 10),
    "bricks": ("2 ender_pearl", "", "16 end_stone_bricks", 40, "builder wanderer sentinel", "male", 10),
    "rods": ("4 ender_pearl", "", "4 end_rod", 40, "builder scholar sentinel", "male", 8),
    "eye": ("3 ender_pearl", "2 blaze_powder", "3 ender_eye", 40, "wanderer sentinel ender_elder", "male", 6),
    "flower": ("4 ender_pearl", "", "2 chorus_flower", 40, "collector wanderer", "female", 6),
    "purple_dye": ("1 ender_pearl", "", "8 purple_dye", 40, "collector scholar builder", "female", 8),
    "glow_ink": ("2 ender_pearl", "", "6 glow_ink_sac", 40, "scholar collector ender_elder", "female", 6),
    # Trusted
    "purpur": ("3 ender_pearl", "", "16 purpur_block", 60, "", "", 8), "experience": ("6 ender_pearl", "", "6 experience_bottle", 60, "", "", 6),
    "slow_falling": ("5 ender_pearl", "", "potion#potion=long_slow_falling", 60, "wanderer sentinel", "male", 4),
    "ender_chest": ("8 ender_pearl", "8 obsidian", "ender_chest", 60, "builder sentinel ender_elder", "male", 2),
    "feather_boots": ("12 ender_pearl", "", "iron_boots#feather_falling=4,unbreaking=3", 60, "sentinel wanderer builder", "male", 2),
    "lantern": ("4 ender_pearl", "1 end_rod", "2 c:starlit_lantern", 60, "collector scholar builder", "female", 6),
    "amethyst": ("3 ender_pearl", "", "12 amethyst_shard", 60, "collector scholar", "female", 6),
    "explorer": ("6 ender_pearl", "", "spyglass", 60, "wanderer ender_elder", "female", 2),
    "mending": ("20 ender_pearl", "1 book", "enchanted_book#mending=1", 60, "scholar ender_elder", "female", 1),
    # Respected
    "shell": ("16 ender_pearl", "", "shulker_shell", 80, "", "", 2), "breath": ("10 ender_pearl", "4 glass_bottle", "4 dragon_breath", 80, "", "", 3),
    "ender_blade": ("24 ender_pearl", "4 diamond", "diamond_sword#sharpness=4,sweeping=3", 80, "sentinel wanderer", "male", 1),
    "crystal": ("12 ender_pearl", "1 ghast_tear", "2 end_crystal", 80, "sentinel builder ender_elder", "male", 2),
    "relic": ("16 ender_pearl", "", "c:ancient_relic", 80, "collector wanderer ender_elder", "female", 2),
    "protection": ("24 ender_pearl", "1 book", "enchanted_book#protection=4,thorns=2", 80, "scholar collector", "female", 1),
    # Honored
    "memory_pearl": ("32 ender_pearl", "2 c:ancient_relic", "c:memory_pearl", 95, "", "", 1),
    "elytra": ("64 ender_pearl", "4 c:ancient_relic", "elytra", 95, "ender_elder", "", 1),
    "spire_trim": ("24 ender_pearl", "4 diamond", "spire_armor_trim_smithing_template", 95, "builder sentinel wanderer", "male", 1),
    "dragon_head": ("32 ender_pearl", "1 c:ancient_relic", "dragon_head", 95, "collector ender_elder scholar", "female", 1),
}
for civ, table in (("piglin", PIGLIN), ("enderman", ENDER)):
    offers = {}
    for name, (cost, second, result, reputation, jobs, gender, uses) in table.items():
        offer = {"cost": stack(cost), "result": stack(result), "reputation": reputation, "uses": uses}
        if second:
            offer["second_cost"] = stack(second)
        if jobs:
            offer["professions"] = ["civilizations:" + job for job in jobs.split()]
        if gender:
            offer["gender"] = gender
        offers[name] = offer
    put(D / f"civilization_trades/{civ}.json", {"civilization": f"civilizations:{civ}", "offers": offers})


# ---- quests ------------------------------------------------------------------------------------------------------------
def quest(civ, name, required, reputation, experience, objectives, rewards, en, ru, repeat=0, requires=(), gender=None):
    key = {"deliver": "item", "find_block": "block", "explore": "structure", "kill": "entity", "visit": "profession"}
    listed = []
    for kind, what, count in objectives:
        entry = {"type": "civilizations:" + kind, "count": count}
        if kind in key:
            entry[key[kind]] = rid(what.replace("c:", "civilizations:"))
        listed.append(entry)
    data = {"civilization": "civilizations:" + civ, "giver": "civilizations:" + ("elder" if civ == "piglin" else "ender_elder"),
            "required_reputation": required, "objectives": listed, "rewards": [stack(r) for r in rewards], "experience": experience,
            "reputation": reputation, "repeatable": repeat > 0}
    if repeat:
        data["cooldown_minutes"] = repeat
    if requires:
        data["requires"] = [f"civilizations:{civ}/{r}" for r in requires]
    if gender:
        data["gender"] = gender
    put(D / f"civilization_quests/{civ}/{name}.json", data)
    t(f"quest.civilizations.{civ}.{name}.title", en[0], ru[0])
    t(f"quest.civilizations.{civ}.{name}.description", en[1], ru[1])


quest("enderman", "pearls", 0, 6, 40, [("deliver", "ender_pearl", 8)], ["4 end_rod"],
      ("Scattered Pearls", "Pearls hold the memory of our steps. Bring back those that were scattered across the worlds."),
      ("Рассеянный жемчуг", "Жемчуг хранит память о наших шагах. Верни то, что рассеяно по мирам."), repeat=60)
quest("enderman", "chorus", 0, 5, 30, [("deliver", "chorus_fruit", 16)], ["4 ender_pearl"],
      ("A Quiet Harvest", "The chorus sings when it is picked with patience. Bring me its fruit."),
      ("Тихий урожай", "Хорус поёт, когда его собирают терпеливо. Принеси мне его плоды."), repeat=60)
quest("enderman", "flowers", 0, 6, 50, [("find_block", "chorus_flower", 4)], ["2 chorus_flower", "3 ender_pearl"],
      ("Flowers in the Void", "Find four living chorus flowers and look at them closely. Touch them, do not break them."),
      ("Цветы в пустоте", "Найди четыре живых цветка хоруса и рассмотри их. Коснись, но не ломай."), gender="female")
quest("enderman", "first_city", 0, 8, 80, [("explore", "end_city", 1)], ["8 ender_pearl", "2 diamond"],
      ("The Silent Towers", "Our ancestors left towers of purpur. Enter one, and remember that nothing in it is yours."),
      ("Безмолвные башни", "Предки оставили башни из пурпура. Войди в одну и помни: ничто в ней не твоё."))
quest("enderman", "vermin", 0, 5, 50, [("kill", "endermite", 3)], ["6 ender_pearl"],
      ("Torn Threads", "Endermites gnaw at the paths we walk. Remove three of them."),
      ("Порванные нити", "Эндермиты грызут тропы, по которым мы ходим. Избавь нас от трёх."), repeat=60, gender="male")
quest("enderman", "relic", 0, 8, 100, [("deliver", "c:ancient_relic", 1)], ["6 experience_bottle", "3 diamond"],
      ("A Forgotten Object", "Old relics sleep in End Cities, stronghold libraries and other buried places. Bring me one."),
      ("Забытый предмет", "Древние реликвии спят в городах Края, библиотеках крепостей и других забытых местах. Принеси одну."))
quest("enderman", "two_elders", 0, 6, 60, [("visit", "c:ender_elder", 2)], ["4 ender_eye"],
      ("Two Voices", "One Elder knows one truth. Speak with two others of us, then return."),
      ("Два голоса", "Один старейшина знает одну правду. Поговори с двумя другими и вернись."))
quest("enderman", "watchers", 40, 7, 100, [("kill", "shulker", 5)], ["2 shulker_shell"],
      ("Mad Watchers", "The guardians of the towers have forgotten whom they protect. Give five of them rest."),
      ("Безумные стражи", "Стражи башен забыли, кого защищают. Даруй покой пятерым."), requires=("first_city",), gender="male")
quest("enderman", "far_cities", 40, 10, 200, [("explore", "end_city", 3)], ["16 ender_pearl", "3 diamond"],
      ("Beyond the Horizon", "Three more cities, each in its own silence. Tell me that they still stand."),
      ("За горизонтом", "Ещё три города, каждый в своей тишине. Скажи мне, что они стоят."), requires=("first_city",))
quest("enderman", "dragon_mark", 40, 9, 150, [("find_block", "dragon_wall_head", 1)], ["2 c:starlit_lantern", "4 diamond"],
      ("Sign of the Dragon", "The ships of the cities carry the head of a dragon. Find one and touch it."),
      ("Знак дракона", "Корабли городов несут голову дракона. Найди её и коснись."), requires=("first_city",))
quest("enderman", "breath", 60, 7, 120, [("deliver", "dragon_breath", 4)], ["1 end_crystal", "8 experience_bottle"],
      ("The Last Breath", "In the breath of the dragon the End is still young. Bring four bottles."),
      ("Последнее дыхание", "В дыхании дракона Край ещё молод. Принеси четыре бутылки."), repeat=120)
quest("enderman", "old_library", 60, 9, 200, [("explore", "stronghold", 1), ("deliver", "c:ancient_relic", 2)],
      ["enchanted_book#mending=1", "8 experience_bottle"],
      ("Library of the Builders", "Those who built the gate also wrote about it. Enter a stronghold and bring two relics."),
      ("Библиотека строителей", "Те, кто построил врата, писали о них. Войди в крепость и принеси две реликвии."), requires=("relic",))
quest("enderman", "last_trial", 80, 12, 400, [("deliver", "nether_star", 1), ("deliver", "c:ancient_relic", 3)],
      ["c:memory_pearl", "5 diamond"],
      ("A Star for the Void", "Bring light into the oldest darkness: a star and three relics."),
      ("Звезда для пустоты", "Принеси свет в древнейшую тьму: звезду и три реликвии."), requires=("old_library",))

quest("piglin", "tribute", 0, 6, 30, [("deliver", "gold_ingot", 24)], ["8 quartz", "4 magma_cream"],
      ("Tribute of Gold", "Words are wind. Gold is weight. Put some on the scales, stranger."),
      ("Золотая дань", "Слова — ветер. Золото — вес. Положи его на весы, чужак."), repeat=60)
quest("piglin", "hoglins", 0, 5, 50, [("kill", "hoglin", 4)], ["8 cooked_porkchop", "6 gold_ingot"],
      ("The Great Hunt", "Our cauldrons are empty. Hunt four hoglins, as we do."),
      ("Большая охота", "Наши котлы пусты. Добудь четырёх хоглинов, как это делаем мы."), repeat=60)
quest("piglin", "duel", 0, 6, 80, [("win_duels", "", 1)], ["golden_apple", "8 gold_ingot"],
      ("Test of the Arena", "Challenge a Warrior and win. What you do with the defeated tells me who you are."),
      ("Испытание арены", "Вызови воина и победи. То, как ты поступишь с побеждённым, скажет мне, кто ты."))
quest("piglin", "captive", 0, 7, 70, [("free_captives", "", 1)], ["12 gold_ingot"],
      ("Cut the Ropes", "Some of ours were tied up and left to die. Find one and cut the ropes."),
      ("Разрежь верёвки", "Некоторых из наших связали и бросили умирать. Найди и освободи хоть одного."))
quest("piglin", "quartz", 0, 5, 40, [("deliver", "quartz", 32)], ["10 gold_ingot"],
      ("White Stone", "Our builders need quartz, a lot of it."), ("Белый камень", "Нашим строителям нужен кварц, и много."),
      repeat=60, gender="male")
quest("piglin", "cloth", 0, 5, 40, [("deliver", "leather", 12), ("deliver", "string", 12)], ["10 gold_ingot"],
      ("Clothes for the Young", "The little ones freeze in the soul valleys. Bring leather and string."),
      ("Одежда для малышей", "Малыши мёрзнут в долинах душ. Принеси кожу и нити."), repeat=60, gender="female")
quest("piglin", "fortress", 40, 8, 120, [("explore", "fortress", 1), ("kill", "wither_skeleton", 5)], ["4 blaze_rod", "16 gold_ingot"],
      ("The Black Bones", "In the fortress walk those who once drove us out. Go in and break five of them."),
      ("Чёрные кости", "В крепости ходят те, кто когда-то изгнал нас. Войди и сокруши пятерых."))
quest("piglin", "debris", 40, 8, 120, [("find_block", "ancient_debris", 2)], ["2 netherite_scrap"],
      ("What the Ancients Buried", "Find ancient debris in two places and lay your hand on it. You may keep it."),
      ("Что зарыли древние", "Найди древние обломки в двух местах и коснись их. Можешь оставить их себе."))
quest("piglin", "bastion", 40, 7, 100, [("explore", "bastion_remnant", 2)], ["3 golden_apple"],
      ("Halls of the Fathers", "Visit two of our bastions as a guest, not as a thief."),
      ("Залы отцов", "Посети два наших бастиона как гость, а не как вор."))
quest("piglin", "champion", 60, 10, 250, [("win_duels", "", 3)], ["c:gilded_war_blade"],
      ("Champion", "Three Warriors, three victories. Then nobody will call you a stranger."),
      ("Чемпион", "Три воина, три победы. Тогда никто не назовёт тебя чужаком."), requires=("duel",))
quest("piglin", "netherite", 80, 12, 400, [("deliver", "netherite_ingot", 1)], ["c:bastion_crest", "4 gold_block"],
      ("The King's Metal", "One ingot of netherite for the forge of the bastion. It will be remembered as long as the walls stand."),
      ("Металл королей", "Один слиток незерита для кузни бастиона. Его будут помнить, пока стоят стены."), requires=("fortress",))

# ---- names -------------------------------------------------------------------------------------------------------------
t("itemGroup.civilizations", "Civilizations", "Цивилизации")
t("key.categories.civilizations", "Civilizations", "Цивилизации")
t("key.civilizations.reputation", "Reputation and quests", "Репутация и задания")
t("entity.civilizations.enderman_elder", "Enderman Elder", "Старейшина эндерменов")
for name, en, ru in (("gilded_war_blade", "Gilded War Blade", "Позолоченный боевой клинок"),
                     ("gilded_pickaxe", "Gilded Pickaxe", "Позолоченная кирка"), ("bastion_crest", "Bastion Crest", "Герб бастиона"),
                     ("memory_pearl", "Memory Pearl", "Жемчужина памяти"), ("ancient_relic", "Ancient Relic", "Древняя реликвия"),
                     ("enderman_elder_spawn_egg", "Enderman Elder Spawn Egg", "Яйцо призыва старейшины эндерменов")):
    t("item.civilizations." + name, en, ru)
t("block.civilizations.starlit_lantern", "Starlit Lantern", "Звёздный фонарь")
t("item.civilizations.bastion_crest.lore", "Only heroes of the Piglins carry it", "Его носят лишь герои пиглинов")
t("item.civilizations.ancient_relic.lore", "Enderman Elders are looking for it", "Его ищут старейшины эндерменов")
t("tooltip.civilizations.memory_pearl", "Sneak and use to remember a place", "Присядь и используй, чтобы запомнить место")
t("tooltip.civilizations.memory_pearl.bound", "Remembers %s", "Помнит место %s")

t("civilization.civilizations.piglin", "Piglins", "Пиглины")
t("civilization.civilizations.enderman", "Endermen", "Эндермены")
for i, (en, ru) in enumerate((("Enemy", "Враг"), ("Stranger", "Чужак"), ("Acquaintance", "Знакомый"), ("Friend", "Друг"), ("Ally", "Союзник"),
                              ("Legendary Hero", "Легендарный герой"))):
    t(f"level.civilizations.piglin.{i}", en, ru)
for i, (en, ru) in enumerate((("Hostile", "Враждебность"), ("Unknown", "Неизвестный"), ("Recognized", "Узнанный"), ("Trusted", "Доверенный"),
                              ("Respected", "Уважаемый"), ("Honored", "Почитаемый"))):
    t(f"level.civilizations.enderman.{i}", en, ru)
for name, en, ru in (("warrior", "Warrior", "Воин"), ("guard", "Guard", "Страж"), ("merchant", "Merchant", "Торговля"),
                     ("blacksmith", "Blacksmith", "Кузнечное дело"), ("miner", "Miner", "Горное дело"), ("hunter", "Hunter", "Охота"),
                     ("elder", "Elder", "Старейшина"), ("ender_elder", "Enderman Elder", "Старейшина эндерменов"),
                     ("wanderer", "Wanderer", "Странствия"), ("sentinel", "Sentinel", "Дозор"), ("builder", "Builder", "Строительство"),
                     ("collector", "Collector", "Собирательство"), ("scholar", "Scholar", "Учёность")):
    t("profession.civilizations." + name, en, ru)
t("gender.civilizations.male", "%s, male", "%s, мужчина")
t("gender.civilizations.female", "%s, female", "%s, женщина")
for name, en, ru in (("end_city", "End City", "Город Края"), ("fortress", "Nether Fortress", "Адская крепость"),
                     ("bastion_remnant", "Bastion Remnant", "Руины бастиона"), ("stronghold", "Stronghold", "Крепость с порталом")):
    t("structure.minecraft." + name, en, ru)
for name, en, ru in (("north", "north", "север"), ("south", "south", "юг"), ("east", "east", "восток"), ("west", "west", "запад"),
                     ("up", "above", "вверх"), ("down", "below", "вниз")):
    t("direction.civilizations." + name, en, ru)
for name, en, ru in (("deliver", "Bring: %s", "Принести: %s"), ("find_block", "Examine: %s", "Осмотреть: %s"),
                     ("explore", "Enter: %s", "Посетить: %s"), ("kill", "Defeat: %s", "Победить: %s"),
                     ("visit", "Speak with: %s", "Поговорить: %s"), ("win_duels", "Win duels", "Выиграть дуэли"),
                     ("free_captives", "Free captive Piglins", "Освободить пленников")):
    t("objective.civilizations." + name, en, ru)

# ---- windows and messages ----------------------------------------------------------------------------------------------
for name, en, ru in (
        ("trade", "Trade", "Торговать"), ("eye_trade", "How do we trade?", "Как торговать?"), ("quests", "Quests", "Задания"),
        ("duel", "Challenge to a duel", "Вызвать на дуэль"), ("duel_accept", "Accept the duel", "Принять дуэль"),
        ("duel_refuse", "Refuse", "Отказаться"), ("release", "Release the Piglin", "Отпустить пиглина"),
        ("execute", "Kill the Piglin", "Убить пиглина"), ("free", "Cut the ropes", "Разрезать верёвки"),
        ("repair", "Repair item (%s gold)", "Починить (%s зол.)"), ("ore", "Is there ore nearby?", "Есть ли рядом руда?"),
        ("gift", "Give %1$s × %2$s", "Дать %1$s × %2$s"), ("chat", "Talk", "Поговорить"), ("bye", "Farewell", "Попрощаться"),
        ("back", "Close", "Закрыть"), ("quest_accept", "Accept", "Принять"), ("quest_complete", "Hand in", "Сдать"),
        ("quest_abandon", "Abandon", "Отменить")):
    t("option.civilizations." + name, en, ru)
for name, en, ru in (
        ("reputation", "Needs reputation %s (%s)", "Нужна репутация %s (%s)"),
        ("duel_done", "This Warrior already owes you their life, or somebody is fighting", "Этот воин уже обязан тебе жизнью или идёт бой"),
        ("repair", "Repairs the item in your main hand completely", "Полностью чинит предмет в основной руке"),
        ("repair_none", "Hold a damaged item in your main hand", "Возьми повреждённый предмет в основную руку"),
        ("gift", "A small gift improves your reputation", "Небольшой подарок улучшает репутацию"),
        ("gift_done", "Already received a gift", "Подарок уже получен")):
    t("hint.civilizations." + name, en, ru)
for name, en, ru in (
        ("duel", "Challenge", "Вызов на дуэль"), ("decision", "The Warrior is defeated", "Воин побеждён"),
        ("duel.health", "Health: %s hearts", "Здоровье: %s сердец"), ("duel_accept", "Nobody dies in a duel", "В дуэли никто не умирает"),
        ("duel_refuse", "Go on talking", "Продолжить разговор"), ("release", "This will be remembered", "Это не забудут"),
        ("execute", "Others are watching", "На тебя смотрят другие"), ("quests", "Quests of %s", "Задания: %s"),
        ("quests.none", "There is nothing left to do here. Look for another Elder.", "Здесь больше нет заданий. Поищи другого старейшину."),
        ("quests.reward", "+%s rep., %s XP", "+%s реп., %s оп."),
        ("trade.eye", "It has understood your look. Choose an offer. Shift trades all.", "Твой взгляд понят. Выбери товар. Shift — обменять всё."),
        ("trade.hint", "Click an offer to trade. Shift trades all.", "Нажми на товар для обмена. Shift — обменять всё."),
        ("trade.locked", "Needs %s: %s", "Нужно %s: %s"), ("trade.left", "Left: %s", "Осталось: %s"),
        ("trade.sold_out", "Sold out, comes back later", "Распродано, появится позже"),
        ("reputation", "Civilizations", "Цивилизации"), ("reputation.no_memories", "They know nothing about you yet.", "Они ещё ничего о тебе не знают."),
        ("reputation.quests", "Active quests", "Активные задания"),
        ("reputation.no_quests", "None. Elders in the Nether and in the End have some.", "Нет. Их дают старейшины в Незере и в Крае.")):
    t("screen.civilizations." + name, en, ru)
for name, en, ru in (("ready", "Ready to hand in", "Можно сдать"), ("active", "In progress", "Выполняется"), ("available", "Available", "Доступно"),
                     ("locked", "Needs reputation %s", "Нужна репутация %s"), ("waiting", "Available again later", "Снова доступно позже")):
    t("quest_state.civilizations." + name, en, ru)
for name, en, ru in (
        ("released_warrior", "Warriors released: %s", "Отпущено воинов: %s"), ("executed_warrior", "Warriors executed: %s", "Казнено воинов: %s"),
        ("freed_captive", "Captives freed: %s", "Освобождено: %s"), ("completed_quest", "Quests completed: %s", "Выполнено заданий: %s"),
        ("traded", "Trades: %s", "Сделок: %s"), ("attacked", "Attacks: %s", "Нападений: %s"), ("killed", "Killed: %s", "Убито: %s"),
        ("stole", "Thefts: %s", "Краж: %s")):
    t("memory.civilizations." + name, en, ru)
for name, en, ru in (
        ("reputation", "%s reputation: %s (%s)", "%s к репутации: %s (%s)"), ("level", "%s now see you as: %s", "%s теперь видят в тебе: %s"),
        ("theft", "%s saw a theft from their settlement", "%s: замечена кража из поселения"),
        ("refuses", "%s does not want to talk to you", "%s не хочет с тобой говорить"),
        ("busy", "Already talking to somebody else", "Идёт разговор с другим игроком"), ("no_offers", "Nothing to trade", "Нечего предложить"),
        ("duel.impossible", "Duels need survival mode and at least easy difficulty", "Дуэль возможна только в выживании и не на мирной сложности"),
        ("duel.start", "The duel with %s begins!", "Дуэль начинается! Противник: %s"),
        ("duel.lost", "%s has won the duel and spares you", "Дуэль проиграна. %s оставляет тебе жизнь"),
        ("duel.ended", "The duel with %s has ended without a decision", "Дуэль прервана. Противник: %s"),
        ("duel.released", "You have released %s", "Ты даруешь жизнь: %s"), ("duel.executed", "You have killed %s", "Убит побеждённый: %s"),
        ("quest.limit", "You have too many active quests", "Слишком много активных заданий"),
        ("quest.accepted", "Quest accepted: %s", "Задание принято: %s"), ("quest.completed", "Quest completed: %s", "Задание выполнено: %s"),
        ("quest.progress", "%s: %s/%s", "%s: %s/%s"), ("quest.ready", "%s is done. Return to an Elder.", "«%s» готово. Вернись к старейшине."),
        ("pearl.bound", "The pearl remembers this place", "Жемчужина запомнила это место"),
        ("pearl.empty", "The pearl remembers no place. Sneak and use it", "Жемчужина ничего не помнит. Присядь и используй её"),
        ("pearl.wrong_world", "That place is in another dimension", "Это место в другом измерении"),
        ("pearl.blocked", "Something stands in that place", "То место чем-то занято")):
    t("message.civilizations." + name, en, ru)
t("command.civilizations.unknown", "Unknown civilization", "Неизвестная цивилизация")
t("command.civilizations.reputation", "%s, %s: %s (%s)", "%s, %s: %s (%s)")


# ---- dialogues ---------------------------------------------------------------------------------------------------------
def lines(civ, table):
    for key, texts in table.items():
        numbered = len(texts) > 1
        for i, (en, ru) in enumerate(texts):
            t(f"dialogue.civilizations.{civ}.{key}" + (f".{i}" if numbered else ""), en, ru)


lines("piglin", {
    "greeting.0": [("You dare to show your snout here, %s?", "Ты смеешь показывать здесь своё рыло, %s?"),
                   ("Blood of ours is on your hands. Speak fast.", "На твоих руках наша кровь. Говори быстро.")],
    "greeting.1": [("Hrm. A stranger. Keep your hands where I can see them.", "Хрм. Чужак. Держи руки на виду."),
                   ("No gold, no talk. Do you have gold?", "Нет золота — нет разговора. Золото есть?")],
    "greeting.2": [("You again, %s. You smell less strange than before.", "Снова ты, %s. Пахнешь уже не так чуждо."),
                   ("I have seen you around. What do you need?", "Тебя здесь уже видели. Что нужно?")],
    "greeting.3": [("%s! Come to the fire, friend.", "%s! Подходи к огню, друг."), ("Good to see you. The best is not for everybody, but for you...", "Рады тебя видеть. Лучшее не для всех, но для тебя...")],
    "greeting.4": [("Our gates are open for you, %s.", "Наши ворота открыты для тебя, %s."), ("Ally! Who do we fight today?", "Союзник! С кем бьёмся сегодня?")],
    "greeting.5": [("The bastions sing about you, %s!", "Бастионы поют о тебе, %s!"), ("Hero! My children will not believe that I spoke with you.", "Герой! Мои дети не поверят, что мы говорили.")],
    "captive": [("Mmph! ...cut these ropes... they left me here to rot...", "Мпф! ...разрежь верёвки... меня бросили здесь гнить...")],
    "freed": [("Free! By all the gold of the Nether, I will never forget this.", "Свобода! Клянусь всем золотом Незера, я этого не забуду.")],
    "duel_offer": [("You want to measure your strength? Until one of us kneels. No helpers.", "Хочешь помериться силой? До тех пор, пока один не упадёт на колени. Без помощников."),
                   ("Ha! Draw your weapon and show what you are worth.", "Ха! Доставай оружие и покажи, чего стоишь.")],
    "duel_refused": [("Wise. Or cowardly. Come back when you are ready.", "Мудро. Или трусливо. Возвращайся, когда будешь готов к бою.")],
    "duel_defeated": [("I... yield. You have won. My life is in your hands. Decide.", "Я... сдаюсь. Победа за тобой. Моя жизнь в твоих руках. Решай.")],
    "memory_own.released_warrior": [("I still breathe because you let me live. I pay my debts.", "Я дышу, потому что ты даруешь жизнь побеждённым. Я плачу долги.")],
    "memory_own.freed_captive": [("You cut my ropes. I will not forget it.", "Ты разрезал мои верёвки. Я не забуду.")],
    "memory.released_warrior": [("I know how you spared a defeated Warrior. That is honour.", "Я помню, как ты пощадил побеждённого воина. Это честь.")],
    "memory.freed_captive": [("You freed one of us.", "Ты освободил одного из нас.")],
    "memory.executed_warrior": [("I know how you killed a kneeling Warrior. I remember it.", "Я помню, как ты убил воина, стоявшего на коленях.")],
    "memory.killed": [("I saw you kill one of ours. Do not think I forgot.", "Ты убил одного из наших у меня на глазах. Я не забываю.")],
    "memory.attacked": [("The bruises you gave me still hurt.", "Синяки от твоих ударов ещё болят.")],
    "memory.stole": [("Count your fingers after greeting this one, they say. Thief.", "Про тебя говорят: после приветствия пересчитай пальцы. Вор.")],
    "memory.completed_quest": [("You kept your word to me. That has weight.", "Ты сдержал данное мне слово. Это имеет вес.")],
    "memory.traded": [("Your gold was good last time.", "В прошлый раз твоё золото было хорошим.")],
    "rumour.killed": [("They say that Piglins died by your hand.", "Говорят, от твоей руки погибали пиглины.")],
    "rumour.executed_warrior": [("They say that you show no mercy to the defeated.", "Говорят, ты не щадишь побеждённых.")],
    "rumour.released_warrior": [("They tell of a stranger who lets Warriors live. Is it you?", "Рассказывают о чужаке, который дарит воинам жизнь. Это ты?")],
    "rumour.completed_quest": [("The Elders speak well of your deeds.", "Старейшины хорошо отзываются о твоих делах.")],
    "profession.warrior": [("A scar is a story. I have many stories.", "Шрам — это история. У меня много историй."), ("Win against me, and we will talk differently.", "Победи меня, и мы поговорим иначе.")],
    "profession.guard": [("Do not touch the chests. I see everything.", "Не трогай сундуки. Я вижу всё."), ("While I stand here, nobody enters with a drawn sword.", "Пока я тут стою, никто не войдёт с обнажённым мечом.")],
    "profession.merchant": [("Everything has a price. Even silence.", "Всё имеет цену. Даже молчание."), ("I once sold gravel for a diamond. Good times.", "Однажды мне удалось продать гравий за алмаз. Славное время.")],
    "profession.blacksmith": [("Gold is soft, but in the right fire it learns to bite.", "Золото мягкое, но в правильном огне оно учится кусать."), ("Show me your blade. If it is broken, I will fix it.", "Покажи клинок. Если сломан — починю.")],
    "profession.miner": [("Where lava whispers, there is gold.", "Где шепчет лава, там золото."), ("Ask me about ore. I smell it through the rock.", "Спроси меня о руде. Я чую её сквозь камень.")],
    "profession.hunter": [("A hoglin hears you before you see it. Tread softly.", "Хоглин слышит тебя раньше, чем ты видишь его. Ступай тихо."), ("Warped fungus scares hoglins. Remember it, it saves lives.", "Искажённый гриб отпугивает хоглинов. Запомни, это спасает жизни.")],
    "profession.elder": [("I remember the time when the bastions still had roofs.", "Я помню время, когда у бастионов ещё были крыши."), ("Strength opens a door. Respect keeps it open.", "Сила открывает дверь. Уважение не даёт ей закрыться.")],
    "gender.male": [("My father carried this belt before me, and his father before him.", "Этот пояс носил мой отец, а до него его отец."), ("Let us see who lifts more gold blocks. No? Pity.", "Давай проверим, кто поднимет больше золотых блоков. Нет? Жаль.")],
    "gender.female": [("My mother taught me: weigh the gold twice, the words three times.", "Мать учила меня: золото взвешивай дважды, слова — трижды."), ("These earrings? Won from a Brute in a game of bones.", "Эти серьги? Выиграны у брута в кости.")],
    "relation.good": [("%s trust you? Those who never blink? Strange friends you have.", "%s тебе доверяют? Те, что никогда не моргают? Странные у тебя друзья.")],
    "relation.neutral": [("%s? Tall, silent, no gold. What should one talk about with them?", "%s? Высокие, молчаливые, без золота. О чём с ними говорить?")],
    "relation.bad": [("I hear that %s hunt you. Do not lead them here.", "Слышно, что %s на тебя охотятся. Не приведи их сюда.")],
    "gift_thanks": [("Gold! For nothing in return? You are learning our manners.", "Золото! Просто так? Ты учишься нашим манерам.")],
    "repaired": [("Done. It cuts like new.", "Готово. Как новое.")], "repair_poor": [("Without gold the fire stays cold.", "Без золота горн не разгорится.")],
    "ore_none": [("The rock is silent here. Try elsewhere.", "Камень здесь молчит. Поищи в другом месте.")],
    "ore_found": [("I smell it: %s, to the %s, %s blocks away, at height %s.", "Чую: %s. Направление: %s, блоков: %s, высота: %s.")],
})
lines("enderman", {
    "greeting.0": [("...You carry the smell of our dead, %s.", "...На тебе запах наших мёртвых, %s."), ("Few of us would still speak to you. I will. Once.", "Немногие из нас ещё станут говорить с тобой. Я стану. Один раз.")],
    "greeting.1": [("...You speak. Most only scream or look away.", "...Ты говоришь. Большинство кричит или отводит взгляд."), ("Lower your eyes, unknown one, and we can talk.", "Опусти глаза, неизвестный, и мы поговорим.")],
    "greeting.2": [("I recognise your steps, %s.", "Я узнаю твои шаги, %s."), ("You may look at me. I will not misunderstand it.", "Можешь смотреть на меня. Я не пойму это неверно.")],
    "greeting.3": [("The silence is lighter when you are here, %s.", "Тишина легче, когда ты рядом, %s."), ("Trust grows slowly, like chorus. Yours has bloomed.", "Доверие растёт медленно, как хорус. Твоё расцвело.")],
    "greeting.4": [("We make way for you, %s.", "Мы уступаем тебе дорогу, %s."), ("Your name is spoken in the towers.", "Твоё имя произносят в башнях.")],
    "greeting.5": [("The End itself knows you, %s.", "Сам Край знает тебя, %s."), ("There is no honour we could add to yours.", "Нет такой чести, что мы могли бы добавить к твоей.")],
    "eye_trade": [("Words are for quests. For a trade, step back, look directly into my eyes and hold my gaze.", "Слова — для разговоров. Для обмена отойди на шаг, посмотри мне прямо в глаза и удержи взгляд.")],
    "memory.killed": [("I watched you end one of us. The void remembers.", "Ты оборвал одного из нас у меня на глазах. Пустота помнит.")],
    "memory.attacked": [("You raised your hand against me. Why should I forget?", "Ты поднял на меня руку. Почему мне это забывать?")],
    "memory.stole": [("You took what was not yours.", "Ты взял то, что тебе не принадлежит.")],
    "memory.completed_quest": [("You have finished what I asked of you. I remember.", "Моё поручение исполнено тобой. Я помню.")],
    "memory.traded": [("Our eyes have already met in trade.", "Наши взгляды уже встречались ради обмена.")],
    "rumour.killed": [("Some of our kind do not return, and your name is spoken.", "Некоторые из нас не возвращаются, и звучит твоё имя.")],
    "rumour.completed_quest": [("Other Elders have told me about your deeds.", "Другие старейшины рассказывали мне о твоих делах.")],
    "profession.ender_elder": [("I have forgotten more worlds than you have seen.", "Забытых мною миров больше, чем виденных тобой."), ("Patience. The question matters more than the answer.", "Терпение. Вопрос важнее ответа.")],
    "profession.wanderer": [("One step, and the world is another one.", "Один шаг — и мир уже другой."), ("I carry blocks to remember where I have been.", "Я ношу блоки, чтобы помнить свой путь.")],
    "profession.sentinel": [("I guard the edge. Nothing comes from there. Until now.", "Я охраняю край. Оттуда никто не приходит. Пока."), ("Whoever strikes first has already lost the silence.", "Тот, кто бьёт первым, уже потерял тишину.")],
    "profession.builder": [("Purpur must be listened to before it is laid.", "Пурпур нужно выслушать, прежде чем класть."), ("I take one block, I place one block. The world stays whole.", "Беру один блок, ставлю один блок. Мир остаётся целым.")],
    "profession.collector": [("Every thing wants to be remembered by somebody.", "Каждая вещь хочет, чтобы её кто-то помнил."), ("In the End Cities sleep relics older than the dragon.", "В городах Края спят реликвии старше дракона.")],
    "profession.scholar": [("The dragon is not our queen. She is our question.", "Дракон — не наша королева. Она наш вопрос."), ("We were many voices once. Now we are many silences.", "Когда-то мы были множеством голосов. Теперь — множеством тишин.")],
    "gender.male": [("My brothers walk through walls. I walk through hours.", "Мои братья ходят сквозь стены. Я хожу сквозь часы."), ("Rain is the only enemy that I respect.", "Дождь — единственный враг, которого я уважаю.")],
    "gender.female": [("My sisters weave light out of end rods. It takes a century.", "Мои сёстры плетут свет из стержней Края. На это уходит век."), ("I collect the colours of your world. We have so few.", "Я собираю цвета твоего мира. У нас их так мало.")],
    "relation.good": [("%s call you a friend? They are loud, but they do not lie.", "%s зовут тебя другом? Они шумные, но не лгут.")],
    "relation.neutral": [("%s love what glitters. We love what stays silent.", "%s любят то, что блестит. Мы любим то, что молчит.")],
    "relation.bad": [("%s curse your name. We hear it even here.", "%s проклинают твоё имя. Это слышно даже здесь.")],
    "gift_thanks": [("A step returned to us. Thank you.", "Один шаг вернулся к нам. Спасибо.")],
})

put(A / "lang/en_us.json", EN)
put(A / "lang/ru_ru.json", RU)
print(len(EN), "texts,", len(PIGLIN) + len(ENDER), "trades")
