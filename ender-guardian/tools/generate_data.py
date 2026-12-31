#!/usr/bin/env python3
"""Writes the translations, sounds.json, the voice line index, all dialogues, quests and the small world files.

Texts are kept in both languages next to the thing they belong to. Run it after changing this file, voice_lines.txt or a recording.
"""
import json
from pathlib import Path

from generate_voice import ENVELOPES, lines

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/enderguardian"
DATA = ROOT / "src/main/resources/data/enderguardian"
EN, RU = {}, {}


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", "utf-8")


def text(key, en, ru):
    assert key not in EN, key
    EN[key], RU[key] = en, ru
    return key


# ---- voice -----------------------------------------------------------------------------------------------------------
envelopes = json.loads(ENVELOPES.read_text())
sounds, index = {}, {}
for name, topic, mood, en, ru in lines():
    text(f"voice.enderguardian.{name}", en, ru)
    sounds[f"voice.{name}"] = {"category": "voice", "subtitle": "subtitles.enderguardian.voice",
                               "sounds": [{"name": f"enderguardian:voice/{name}", "attenuation_distance": 48}]}
    index.setdefault(topic, []).append({"mood": mood, "ticks": len(envelopes[name])})
sounds["ender_song"] = {"sounds": [{"name": "enderguardian:records/ender_song", "stream": True}]}
write(ASSETS / "sounds.json", sounds)
write(DATA / "voice/lines.json", index)

# ---- dialogue --------------------------------------------------------------------------------------------------------
nodes = {}


def node(name, voice, *options):
    """option: (id, en, ru, next, conditions, actions); options with the same id share their text."""
    out = []
    for key, en, ru, following, conditions, actions in options:
        full = f"option.enderguardian.{key}"
        if en and full not in EN:
            text(full, en, ru)
        entry = {"text": full}
        if following:
            entry["next"] = following
        if conditions:
            entry["if"] = conditions.split()
        if actions:
            entry["do"] = actions.split()
        out.append(entry)
    nodes[name] = {"voice": voice, "options": out} if voice else {"options": out}


BYE = ("bye", "Farewell.", "Прощай.", None, "", "bye")
BACK = ("back", "Let us talk about something else.", "Поговорим о другом.", "menu", "", "")
SLAY = ("slay", "I am here to slay you.", "Я хочу тебя убить.", None, "", "war")
PEACE = ("peace", "I come in peace.", "Я здесь с миром.", "peace", "", "peace")
ASK_END = ("ask_end", "What is this place?", "Что это за место?", "lore_0", "", "")

for name in ("first_meeting", "first_again", "first_return"):
    node(name, name, SLAY, PEACE)
node("peace", "peace_accept", ASK_END,
     ("work", "How can I prove it?", "Как мне это доказать?", "quests", "", ""), BYE)
node("peace_return", "peace_return", ("work", "", "", "quests", "", ""), BYE)
node("menu", None,
     ("quests", "Is there something I can do for you?", "Могу я чем-нибудь помочь?", "quests", "", ""),
     ("heal", "Will you lick me better?", "Полечишь меня?", None, "", "heal"),
     ("lore", "Tell me about the End.", "Расскажи мне о Крае.", "lore", "", ""),
     ("trust", "What do you think of me?", "Что ты обо мне думаешь?", "trust", "", ""),
     ("sky", "You look as if you had a question.", "Кажется, тебе хочется о чём-то спросить.", "ask_sky", "level>=1 !flag:sky", ""),
     ("sky", "", "", "ask_sea", "level>=2 flag:sky !flag:sea", ""),
     ("sky", "", "", "ask_home", "level>=3 flag:sea !flag:home", ""),
     ("song", "Do you know any songs?", "Ты знаешь какие-нибудь песни?", "song", "level>=1 !flag:song", "song"),
     ("together", "Let us do something together.", "Давай займёмся чем-нибудь вместе.", "together", "level>=1", ""),
     ("feed", "I have something to eat for you.", "У меня есть для тебя угощение.", None, "", "feed"),
     ("sit", "Sit down, please.", "Сядь, пожалуйста.", None, "level>=1 !flag:seated", "sit"),
     ("sit_off", "You can get up now.", "Можешь вставать.", None, "flag:seated", "sit"),
     ("fight", "Our peace is over.", "Нашему миру конец.", "war_confirm", "", ""), BYE)
node("song", "song_gift", BACK, BYE)
node("together", None,
     ("ride", "Let me ride on your back.", "Дай мне полетать на твоей спине.", None, "level>=4", "ride"),
     ("games", "Let us play a game.", "Давай во что-нибудь поиграем.", "games", "level>=1", ""),
     ("hug", "Can I have a hug?", "Обнимешь меня?", None, "level>=2", "hug"),
     ("rest", "Let us rest for a while.", "Давай немного отдохнём.", None, "level>=4", "rest"),
     ("cuddle", "Hold me while we sleep.", "Обними меня, пока мы спим.", None, "level>=4", "cuddle"),
     ("escort", "Fly with me for a while.", "Лети со мной.", None, "level>=3 !flag:escort", "escort"),
     ("escort_off", "You do not have to follow me any longer.", "Можешь больше меня не сопровождать.", None, "flag:escort", "escort"),
     ("stay", "Wait here for me.", "Подожди меня здесь.", None, "level>=2 !flag:stay", "stay"),
     ("stay_off", "You can move again.", "Можешь больше не ждать.", None, "flag:stay", "stay"),
     ("sleep", "You look tired. Get some sleep.", "Ты выглядишь устало. Поспи.", None, "level>=1", "sleep"), BACK)
node("games", None,
     ("chess", "Chess.", "Шахматы.", None, "", "game:chess"),
     ("four", "Four in a row.", "Четыре в ряд.", None, "", "game:four"),
     ("three", "Tic-tac-toe.", "Крестики-нолики.", None, "", "game:tic_tac_toe"),
     ("hands", "Rock, paper, scissors.", "Камень, ножницы, бумага.", None, "", "hands"),
     ("doll", "I will be your doll.", "Я буду твоей куклой.", None, "level>=2", "doll"),
     ("play", "Lift me up and surprise me.", "Подними меня и удиви.", None, "level>=2", "play"),
     ("back", "", "", "menu", "", ""))
node("war_confirm", "war_confirm", ("fight_yes", "Draw your claws, dragon.", "Выпускай когти, дракон.", None, "", "war"),
     ("fight_no", "Forgive me. I did not mean it.", "Прости. Это было не всерьёз.", "menu", "", ""))
node("lore", None, ASK_END,
     ("pillars", "What are these pillars?", "Что это за столбы?", "lore_0b", "", ""),
     ("endermen", "Who are the Endermen?", "Кто такие эндермены?", "lore_1", "level>=1", ""),
     ("advice", "Any advice for a traveller?", "Есть совет для путника?", "lore_2", "level>=2", ""),
     ("alone", "Why do people call you a monster?", "Почему люди зовут тебя чудовищем?", "lore_3", "level>=3", ""),
     ("after", "What happens when you are gone?", "Что будет, когда тебя не станет?", "lore_4", "level>=4", ""),
     ("back", "", "", "menu", "", ""))
for name in ("lore_0", "lore_0b", "lore_1", "lore_2", "lore_3", "lore_4"):
    node(name, name, ("more", "Tell me more.", "Расскажи ещё.", "lore", "", ""), ("back", "", "", "menu", "", ""), BYE)
node("trust", "trust_{level}", BACK, BYE)
node("ask_sky", "ask_sky", ("sky_warm", "Warm. It wakes the whole world.", "Тепло. Оно будит весь мир.", "ask_sky_warm", "", "flag:sky flag:sky_warm trust:2"),
     ("sky_burn", "It burns the dead every morning.", "Каждое утро оно сжигает мертвецов.", "ask_sky_burn", "", "flag:sky flag:sky_burn trust:2"))
node("ask_sea", "ask_sea", ("sea_life", "It is full of life, even in the dark.", "В нём полно жизни, даже в темноте.", "ask_sea_life", "", "flag:sea trust:2"),
     ("sea_joke", "It leaked. Nobody fixed it.", "Оно протекло. Никто не починил.", "ask_sea_joke", "", "flag:sea trust:2"))
node("ask_home", "ask_home", ("home_you", "Because you are here.", "Потому что здесь ты.", "ask_home_you", "", "flag:home flag:home_you trust:2"),
     ("home_adventure", "Because of the adventure.", "Ради приключений.", "ask_home_adventure", "", "flag:home trust:2"))
for name in ("ask_sky_warm", "ask_sky_burn", "ask_sea_life", "ask_sea_joke", "ask_home_you", "ask_home_adventure"):
    node(name, name, BACK, BYE)
write(DATA / "dialogue/veyra.json", nodes)

# ---- quests ----------------------------------------------------------------------------------------------------------


def quest(name, level, trust, kind, objective, rewards, title, goal, xp=0, **extra):
    text(f"quest.enderguardian.{name}", *title)
    text(f"quest.enderguardian.{name}.goal", *goal)
    write(DATA / f"enderguardian_quests/{name}.json", {"level": level, "trust": trust, "category": kind, "objective": objective,
                                         "rewards": {"experience": xp, "items": rewards}, **extra})


def item(name, count=1, nbt=None):
    out = {"item": name if ":" in name else f"minecraft:{name}", "count": count}
    if nbt:
        out["nbt"] = nbt
    return out


def gift(name, item_id, en, ru, enchantments=""):
    """A named reward. The name is a translation, so every player reads it in the own language."""
    key = text(f"item.enderguardian.gift.{name}", en, ru)
    nbt = "{display:{Name:'{\"translate\":\"%s\",\"italic\":false,\"color\":\"light_purple\"}'}%s}" % (
        key, f",Enchantments:[{enchantments}]" if enchantments else "")
    return item(item_id, 1, nbt)


def ench(name, level):
    return f'{{id:"minecraft:{name}",lvl:{level}s}}'


def waves(*groups):
    return {"type": "defend", "waves": [[dict(zip(("entity", "count"), (f"minecraft:{e}", n)), **more) for e, n, more in group]
                                        for group in groups]}


w = lambda e, n, **more: (e, n, more)

# Stranger
quest("heart", 0, 6, "exploration", {"type": "heart"}, [item("ender_pearl", 4)], ("The Heart of the Island", "Сердце острова"),
      ("Walk to the fountain in the middle of the main island", "Дойдите до фонтана в центре главного острова"), 20)
quest("eyes", 0, 6, "special", {"type": "calm", "count": 60}, [item("golden_apple", 1)], ("Lowered Eyes", "Опущенные глаза"),
      ("Spend 60 seconds near Endermen without angering them", "Проведите 60 секунд рядом с эндерменами, не разозлив их"), 20)
quest("gate", 0, 6, "exploration", {"type": "travel", "distance": 900}, [item("ender_pearl", 8)], ("Beyond the Gate", "За вратами"),
      ("Reach the outer islands through a gateway", "Доберитесь до дальних островов через врата"), 40)
# Acquaintance
quest("chorus", 1, 5, "collection", {"type": "deliver", "item": "minecraft:chorus_fruit", "count": 12},
      [item("golden_carrot", 8)], ("Sour and Elsewhere", "Кисло и не здесь"), ("Bring 12 chorus fruit", "Принесите 12 плодов коруса"), 30)
quest("flower", 1, 5, "collection", {"type": "deliver", "tag": "minecraft:flowers", "count": 5},
      [item("chorus_flower", 2), item("bone_meal", 16)], ("Something Pretty", "Нечто красивое"),
      ("Bring 5 flowers of any kind from the Overworld", "Принесите 5 любых цветов из верхнего мира"), 30)
quest("guests", 1, 7, "combat", waves([w("endermite", 5)], [w("endermite", 5), w("phantom", 1)]),
      [item("arrow", 32), item("golden_apple", 2)], ("Uninvited Guests", "Незваные гости"),
      ("Defeat 2 waves of vermin", "Отбейте 2 волны нечисти"), 50)
quest("city", 1, 8, "exploration", {"type": "structure", "structure": "minecraft:end_city"},
      [item("diamond", 3), item("ender_chest", 1)], ("Lights in the Distance", "Огни вдалеке"),
      ("Enter an End City", "Войдите в город Края"), 60)
quest("patrol", 1, 2, "combat", waves([w("endermite", 4)], [w("silverfish", 3), w("endermite", 3)]),
      [item("ender_pearl", 3), item("experience_bottle", 4)], ("Border Watch", "Стража границ"),
      ("Defeat 2 waves of vermin (repeatable)", "Отбейте 2 волны нечисти (можно повторять)"), 20, repeatable=True)
# Trusted
quest("shell", 2, 6, "collection", {"type": "deliver", "item": "minecraft:shulker_shell", "count": 4},
      [item("diamond", 4), gift("echo", "music_disc_5", "Echo of the Lost Sea", "Эхо утраченного моря")], ("Echoes", "Эхо"),
      ("Bring 4 shulker shells", "Принесите 4 панциря шалкера"), 60)
quest("shrine", 2, 8, "special", {"type": "memory", "count": 1}, [item("dragon_breath", 6), item("amethyst_shard", 16)],
      ("The Forgotten Shrine", "Забытое святилище"),
      ("Find a dragon shrine on the outer islands and touch its Memory Stone",
       "Найдите святилище драконов на дальних островах и коснитесь камня памяти"), 80)
quest("sweet", 2, 5, "collection", {"type": "deliver", "item": "minecraft:cake", "count": 1},
      [gift("feather", "feather", "A Curious Feather", "Любопытное перо", ench("knockback", 2)), item("emerald", 6)],
      ("An Overworld Custom", "Обычай верхнего мира"), ("Bring a cake", "Принесите торт"), 40)
quest("line", 2, 8, "combat", waves([w("endermite", 6)], [w("endermite", 4), w("skeleton", 3)], [w("skeleton", 4), w("phantom", 2)]),
      [gift("bow", "bow", "Starfall", "Звездопад", ",".join([ench("power", 4), ench("flame", 1), ench("unbreaking", 3)]))],
      ("Hold the Line", "Держать рубеж"), ("Defeat 3 waves", "Отбейте 3 волны"), 100)
quest("song", 2, 5, "collection", {"type": "deliver", "tag": "minecraft:music_discs", "count": 1}, [item("diamond", 5), item("amethyst_block", 8)],
      ("A Song in a Circle", "Песня в круге"), ("Bring any music disc", "Принесите любую пластинку"), 40)
# Ally
quest("clear", 3, 7, "combat", {"type": "kill", "entity": "minecraft:shulker", "count": 8},
      [gift("sword", "diamond_sword", "Veyra's Claw", "Коготь Вейры", ",".join([ench("sharpness", 5), ench("looting", 3), ench("unbreaking", 3)]))],
      ("The Hungry City", "Голодный город"), ("Defeat 8 shulkers", "Победите 8 шалкеров"), 120)
quest("three", 3, 8, "special", {"type": "memory", "count": 3}, [item("enchanted_golden_apple", 1), item("dragon_breath", 8)],
      ("Splinters", "Осколки"), ("Wake 3 Memory Stones in all", "Пробудите всего 3 камня памяти"), 150, requires=["shrine"])
quest("relic", 3, 7, "collection", {"type": "deliver", "item": "enderguardian:dragon_relic", "count": 2},
      [gift("helmet", "diamond_helmet", "Horned Crown", "Рогатый венец",
            ",".join([ench("protection", 4), ench("respiration", 3), ench("unbreaking", 3)]))],
      ("Grandmother's Jewels", "Бабушкины украшения"), ("Bring 2 dragon relics from the chests of the shrines",
                                                         "Принесите 2 реликвии драконов из сундуков святилищ"), 120)
quest("light", 3, 6, "collection", {"type": "deliver", "item": "minecraft:end_crystal", "count": 2}, [item("netherite_scrap", 2), item("beacon", 1)],
      ("New Light", "Новый свет"), ("Bring 2 end crystals", "Принесите 2 кристалла Края"), 120)
quest("far", 3, 6, "exploration", {"type": "travel", "distance": 3000},
      [gift("boots", "diamond_boots", "Horizon Walkers", "Идущие к горизонту",
            ",".join([ench("feather_falling", 4), ench("protection", 4), ench("unbreaking", 3)]))],
      ("The Farthest Shore", "Самый дальний берег"),
      ("Travel 3000 blocks away from the main island", "Удалитесь от главного острова на 3000 блоков"), 150)
quest("wings", 3, 8, "combat", waves([w("phantom", 4)], [w("phantom", 5), w("endermite", 4)], [w("phantom", 6, size=3)]),
      [gift("elytra", "elytra", "Wings of an Ally", "Крылья союзника", ",".join([ench("unbreaking", 3), ench("mending", 1)]))],
      ("Dark Wings", "Тёмные крылья"), ("Defeat 3 flying waves", "Отбейте 3 летучие волны"), 200)
# Guardian
quest("last", 4, 4, "special", {"type": "memory", "count": 5},
      [gift("song", "music_disc_otherside", "The Song of Her Mother", "Песня её матери"), item("netherite_ingot", 2)],
      ("The Oldest Memory", "Древнейшее воспоминание"), ("Wake 5 Memory Stones in all", "Пробудите всего 5 камней памяти"), 300, requires=["three"])
text("entity.enderguardian.nameless", "The Nameless", "Безымянный")
quest("deep", 4, 6, "combat", waves([w("phantom", 4, size=2), w("endermite", 5)],
                                    [w("phantom", 1, size=14, health=180, name="entity.enderguardian.nameless"), w("wither_skeleton", 3)]),
      [gift("chest", "netherite_chestplate", "Scales of the Guardian", "Чешуя хранительницы",
            ",".join([ench("protection", 5), ench("unbreaking", 3), ench("mending", 1)])), item("nether_star", 1)],
      ("Something Old", "Что-то древнее"), ("Defeat the Nameless together with the dragon", "Победите Безымянного вместе с драконом"), 500)

# ---- interface -------------------------------------------------------------------------------------------------------
for key, en, ru in [
    ("itemGroup.enderguardian", "Guardian of the End", "Хранительница Края"),
    ("entity.enderguardian.guardian_dragon", "Ender Dragon", "Дракон Края"),
    ("name.enderguardian.veyra", "Veyra", "Вейра"),
    ("block.enderguardian.memory_stone", "Memory Stone", "Камень памяти"),
    ("item.enderguardian.dragon_relic", "Dragon Relic", "Реликвия драконов"),
    ("subtitles.enderguardian.voice", "The dragon speaks", "Дракон говорит"),
    ("key.categories.enderguardian", "Guardian of the End", "Хранительница Края"),
    ("key.enderguardian.talk", "Talk to or call the dragon", "Поговорить с драконом или позвать"),
    ("key.enderguardian.journal", "Dragon journal", "Журнал дракона"),
    ("level.enderguardian.0", "Stranger", "Чужак"), ("level.enderguardian.1", "Acquaintance", "Знакомство"),
    ("level.enderguardian.2", "Trusted", "Доверие"), ("level.enderguardian.3", "Ally", "Союз"),
    ("level.enderguardian.4", "Guardian", "Хранитель"),
    ("level.enderguardian.0.info", "She watches you from a distance.", "Она наблюдает за вами издали."),
    ("level.enderguardian.1.info", "She gives you simple tasks and speaks to you now and then.",
     "Она даёт простые поручения и иногда заговаривает с вами."),
    ("level.enderguardian.2.info", "She knows you, tells you her name and warns you of danger.",
     "Она узнаёт вас, называет своё имя и предупреждает об опасности."),
    ("level.enderguardian.3.info", "She attacks creatures that hunt you and flies with you.",
     "Она нападает на тех, кто охотится на вас, и летает рядом."),
    ("level.enderguardian.4.info", "She shields you with her wings and catches you when you fall into the void.",
     "Она закрывает вас крыльями и ловит при падении в пустоту."),
    ("category.enderguardian.exploration", "Exploration", "Исследование"), ("category.enderguardian.collection", "Collection", "Сбор"),
    ("category.enderguardian.combat", "Combat", "Бой"), ("category.enderguardian.special", "Secret", "Тайна"),
    ("gui.enderguardian.accept", "I will do it.", "Я берусь."), ("gui.enderguardian.not_now", "Not now.", "Не сейчас."),
    ("gui.enderguardian.turn_in", "It is done: %s", "Сделано: %s"), ("gui.enderguardian.abandon", "I cannot finish this: %s", "Мне это не закончить: %s"),
    ("gui.enderguardian.quest_option", "[%1$s] %2$s", "[%1$s] %2$s"), ("gui.enderguardian.goal", "Goal: %s", "Цель: %s"),
    ("gui.enderguardian.reward", "Reward: %s", "Награда: %s"), ("gui.enderguardian.reward_trust", "+%s trust", "+%s доверия"),
    ("gui.enderguardian.trust", "Trust %s / 100", "Доверие %s / 100"), ("gui.enderguardian.next", "Next level at %s", "Следующий уровень: %s"),
    ("gui.enderguardian.tab.bond", "Bond", "Связь"), ("gui.enderguardian.tab.quests", "Quests", "Задания"),
    ("gui.enderguardian.tab.memories", "Memories", "Воспоминания"),
    ("gui.enderguardian.no_quests", "No active quests. Ask the dragon if she has something for you.",
     "Активных заданий нет. Спросите у дракона, нет ли для вас дела."),
    ("gui.enderguardian.ready", "Done. Return to the dragon.", "Выполнено. Вернитесь к дракону."),
    ("gui.enderguardian.completed", "Completed: %s", "Выполнено: %s"),
    ("gui.enderguardian.memory_unknown", "A memory that is still asleep.", "Воспоминание, которое ещё спит."),
    ("gui.enderguardian.memories", "Woken Memory Stones: %s", "Пробуждено камней памяти: %s"),
    ("gui.enderguardian.mode.undecided", "You have not decided yet what she is to you.", "Вы ещё не решили, кто она для вас."),
    ("gui.enderguardian.mode.war", "You are at war with the dragon.", "Вы воюете с драконом."),
    ("gui.enderguardian.mode.slain", "The dragon is dead. Four end crystals could bring her back.",
     "Дракон мёртв. Четыре кристалла Края могли бы её вернуть."),
    ("gui.enderguardian.stranger", "You have not met yet.", "Вы ещё не встречались."),
    ("message.enderguardian.trust_up", "Trust +%1$s (%2$s)", "Доверие +%1$s (%2$s)"),
    ("message.enderguardian.trust_down", "Trust %1$s (%2$s)", "Доверие %1$s (%2$s)"),
    ("message.enderguardian.quest_progress", "%1$s: %2$s / %3$s", "%1$s: %2$s / %3$s"),
    ("message.enderguardian.quest_ready", "%s: done! Return to the dragon.", "%s: выполнено! Вернитесь к дракону."),
    ("message.enderguardian.quest_accepted", "New quest: %s", "Новое задание: %s"),
    ("message.enderguardian.too_many", "You already have three quests.", "У вас уже три задания."),
    ("message.enderguardian.far", "The dragon is too far away.", "Дракон слишком далеко."),
    ("message.enderguardian.not_here", "She can only hear you in the End.", "Она слышит вас только в Крае."),
    ("message.enderguardian.stone_silent", "The stone is silent. It does not know you.", "Камень молчит. Он вас не знает."),
    ("message.enderguardian.stone_known", "You have already woken this stone.", "Этот камень уже пробуждён вами."),
    ("message.enderguardian.wave", "Wave %1$s of %2$s", "Волна %1$s из %2$s"),
    ("option.enderguardian.rest_yes", "All right. Let us rest.", "Хорошо. Давай отдохнём."),
    ("option.enderguardian.rest_no", "No, I am not tired.", "Нет, я не хочу спать."),
    ("option.enderguardian.put_down", "Put me down, please.", "Опусти меня, пожалуйста."),
    ("gui.enderguardian.hand.rock", "Rock", "Камень"), ("gui.enderguardian.hand.paper", "Paper", "Бумага"),
    ("gui.enderguardian.hand.scissors", "Scissors", "Ножницы"),
    ("gui.enderguardian.her_hand", "Her claws show: %s", "Её когти показывают: %s"),
    ("message.enderguardian.ride", "Look and move to steer, jump to rise, sneak to land", "Управление: взгляд и движение, прыжок — вверх, присесть — посадка"),
    ("message.enderguardian.rest", "Sneak to get down", "Присядьте, чтобы слезть"),
    ("message.enderguardian.get_down", "Sneak to get down", "Присядьте, чтобы слезть"),
    ("message.enderguardian.get_up", "Sneak to get up", "Присядьте, чтобы встать"),
    ("message.enderguardian.home", "She is exhausted and carries you home", "Она выбилась из сил и несёт вас домой"),
    ("item.enderguardian.music_disc_ender_song", "Music Disc", "Пластинка"),
    ("item.enderguardian.music_disc_ender_song.desc", "Veyra - Ender Song", "Вейра — Ender Song"),
    ("command.enderguardian.trust", "Trust of %1$s: %2$s", "Доверие %1$s: %2$s"),
    ("message.enderguardian.warning", "Warning %1$s of %2$s: do not hit the dragon!", "Предупреждение %1$s из %2$s: не бейте дракона!"),
    ("message.enderguardian.feed", "Hold food in your hand and right-click the dragon", "Возьмите еду в руку и нажмите правой кнопкой на дракона"),
    ("command.enderguardian.mood", "Her mood: %s", "Её настроение: %s"),
    ("command.enderguardian.no_mood", "Unknown mood, or there is no dragon here.", "Неизвестное настроение, или дракона здесь нет."),
    ("mood.enderguardian.neutral", "calm", "спокойна"), ("mood.enderguardian.happy", "happy", "счастлива"), ("mood.enderguardian.bored", "bored", "скучает"),
    ("mood.enderguardian.curious", "curious", "любопытна"), ("mood.enderguardian.annoyed", "annoyed", "раздражена"),
    ("mood.enderguardian.tired", "tired", "устала"), ("mood.enderguardian.excited", "excited", "в восторге"), ("mood.enderguardian.angry", "angry", "сердита"),
    ("gui.enderguardian.game.tic_tac_toe", "Tic-tac-toe", "Крестики-нолики"), ("gui.enderguardian.game.four", "Four in a row", "Четыре в ряд"),
    ("gui.enderguardian.game.chess", "Chess", "Шахматы"), ("gui.enderguardian.game.leave", "Stop playing", "Закончить игру"),
    ("gui.enderguardian.game.again", "Play again", "Ещё раз"), ("gui.enderguardian.game.score", "You %1$s : %2$s Dragon", "Вы %1$s : %2$s Дракон"),
    ("gui.enderguardian.game.status.your_turn", "Your turn", "Ваш ход"), ("gui.enderguardian.game.status.check", "Check! Save your king", "Шах! Спасайте короля"),
    ("gui.enderguardian.game.status.thinking", "She is thinking...", "Она думает..."), ("gui.enderguardian.game.status.won", "You won!", "Вы победили!"),
    ("gui.enderguardian.game.status.lost", "She won", "Она победила"), ("gui.enderguardian.game.status.draw", "Draw", "Ничья"),
    ("command.enderguardian.mode", "World state: %s", "Состояние мира: %s"),
]:
    text(key, en, ru)
assert all(EN.values()) and all(RU.values())
assert all(option["text"] in EN for entry in nodes.values() for option in entry["options"])
write(ASSETS / "lang/en_us.json", EN)
write(ASSETS / "lang/ru_ru.json", RU)

# ---- block, item and world -------------------------------------------------------------------------------------------
faces = lambda side, end: {d: {"texture": end if d in ("up", "down") else side} for d in ("north", "south", "east", "west", "up", "down")}
write(ASSETS / "models/block/memory_stone.json", {
    "parent": "block/block", "textures": {"side": "enderguardian:block/memory_stone", "end": "enderguardian:block/memory_stone_top",
                                          "particle": "enderguardian:block/memory_stone"},
    "elements": [{"from": [1, 0, 1], "to": [15, 3, 15], "faces": faces("#end", "#end")},
                 {"from": [3, 3, 3], "to": [13, 14, 13], "faces": faces("#side", "#end")},
                 {"from": [5, 14, 5], "to": [11, 16, 11], "faces": faces("#end", "#end")}]})
write(ASSETS / "blockstates/memory_stone.json", {"variants": {"": {"model": "enderguardian:block/memory_stone"}}})
write(ASSETS / "models/item/memory_stone.json", {"parent": "enderguardian:block/memory_stone"})
write(ASSETS / "models/item/dragon_relic.json", {"parent": "item/generated", "textures": {"layer0": "enderguardian:item/dragon_relic"}})
write(ASSETS / "models/item/music_disc_ender_song.json", {"parent": "item/template_music_disc",
                                                          "textures": {"layer0": "enderguardian:item/music_disc_ender_song"}})
write(DATA.parent / "minecraft/tags/items/music_discs.json", {"values": ["enderguardian:music_disc_ender_song"]})
write(DATA / "recipes/music_disc_ender_song.json", {
    "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["PCP", "CDC", "PCP"],
    "key": {"P": {"item": "minecraft:popped_chorus_fruit"}, "C": {"item": "minecraft:chorus_fruit"}, "D": {"tag": "minecraft:music_discs"}},
    "result": {"item": "enderguardian:music_disc_ender_song"}})
write(DATA / "tags/worldgen/biome/has_structure/dragon_shrine.json", {"values": ["minecraft:end_highlands", "minecraft:end_midlands"]})
write(DATA / "worldgen/structure/dragon_shrine.json", {
    "type": "enderguardian:dragon_shrine", "biomes": "#enderguardian:has_structure/dragon_shrine", "spawn_overrides": {},
    "step": "surface_structures", "terrain_adaptation": "none"})
write(DATA / "worldgen/structure_set/dragon_shrines.json", {
    "structures": [{"structure": "enderguardian:dragon_shrine", "weight": 1}],
    "placement": {"type": "minecraft:random_spread", "spacing": 16, "separation": 7, "salt": 730145926}})
pool = lambda rolls, *entries: {"rolls": rolls, "entries": [
    {"type": "minecraft:item", "name": n if ":" in n else f"minecraft:{n}", "weight": weight,
     "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}]}
    for n, weight, low, high in entries]}
write(DATA / "loot_tables/chests/dragon_shrine.json", {"type": "minecraft:chest", "pools": [
    pool(1, ("enderguardian:dragon_relic", 1, 1, 1)),
    pool({"type": "minecraft:uniform", "min": 4, "max": 7}, ("amethyst_shard", 10, 2, 8), ("gold_ingot", 10, 2, 7), ("ender_pearl", 8, 1, 4),
         ("diamond", 5, 1, 4), ("dragon_breath", 5, 1, 3), ("experience_bottle", 6, 2, 6), ("golden_apple", 3, 1, 1), ("obsidian", 6, 2, 6))]})
topics = set(index)
for name, entry in nodes.items():
    voice = entry.get("voice", "").replace("{level}", "0")
    assert not voice or voice in topics, name
    for option in entry["options"]:
        assert option.get("next", "quests") in {*nodes, "quests"}, option
for path in (DATA / "enderguardian_quests").glob("*.json"):
    assert {f"q_{path.stem}_give", f"q_{path.stem}_done"} <= topics, path.stem
print(len(EN), "texts,", len(nodes), "dialogue nodes,", len(list((DATA / "enderguardian_quests").glob("*.json"))), "quests")
