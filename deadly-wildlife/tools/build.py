"""Writes models, textures, texts and data for all animals into src/main/resources. The sounds have their own script."""
import json, os, zlib
from concurrent.futures import ProcessPoolExecutor
from species import SPECIES
from shapes import BUILDERS
from paint import paint

ID = 'deadlywildlife'
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
A, D = f'{R}/assets/{ID}', f'{R}/data/{ID}'

HABITATS = {
    'jungle': ['#minecraft:is_jungle', '#forge:is_jungle?'],
    'swamp': ['minecraft:swamp', 'minecraft:mangrove_swamp', '#forge:is_swamp?'],
    'savanna': ['#minecraft:is_savanna', '#forge:is_savanna?'],
    'desert': ['minecraft:desert', '#forge:is_desert?'],
    'badlands': ['#minecraft:is_badlands'],
    'plains': ['minecraft:plains', 'minecraft:sunflower_plains', 'minecraft:meadow'],
    'plains_warm': ['minecraft:plains', 'minecraft:sunflower_plains', '#minecraft:is_savanna'],
    'forest': ['minecraft:forest', 'minecraft:flower_forest', 'minecraft:birch_forest', 'minecraft:old_growth_birch_forest', 'minecraft:dark_forest'],
    'forest_warm': ['minecraft:dark_forest', 'minecraft:flower_forest', 'minecraft:sparse_jungle', 'minecraft:wooded_badlands', 'minecraft:forest'],
    'taiga': ['#minecraft:is_taiga', '#forge:is_coniferous?'],
    'snow': ['minecraft:snowy_plains', 'minecraft:snowy_taiga', 'minecraft:grove', 'minecraft:snowy_slopes'],
    'mountain': ['minecraft:windswept_hills', 'minecraft:windswept_forest', 'minecraft:windswept_gravelly_hills', 'minecraft:stony_peaks', 'minecraft:meadow'],
    'mountain_warm': ['minecraft:windswept_savanna', 'minecraft:stony_peaks', 'minecraft:savanna_plateau'],
    'river': ['minecraft:river'], 'river_warm': ['minecraft:river'],
    'beach': ['minecraft:beach'], 'beach_warm': ['minecraft:beach'],
    'ocean': ['minecraft:ocean', 'minecraft:deep_ocean', 'minecraft:lukewarm_ocean', 'minecraft:deep_lukewarm_ocean'],
    'ocean_warm': ['minecraft:warm_ocean', 'minecraft:lukewarm_ocean', 'minecraft:deep_lukewarm_ocean'],
    'ocean_cold': ['minecraft:cold_ocean', 'minecraft:deep_cold_ocean', 'minecraft:frozen_ocean', 'minecraft:deep_frozen_ocean'],
}
DROPS = {'reptile': [('leather', 0, 1)], 'reptile_big': [('leather', 2, 4)], 'spider': [('string', 0, 2), ('spider_eye', 0, 1)], 'insect': [('spider_eye', 0, 1)],
         'fur': [('leather', 0, 2)], 'fur_meat': [('leather', 1, 2), ('bone', 0, 2)], 'beef': [('beef', 2, 5), ('leather', 1, 3)], 'feather': [('feather', 1, 4)],
         'ink': [('ink_sac', 1, 3)], 'fish': [('cod', 1, 3)], 'shell': [('nautilus_shell', 0, 1)], 'none': []}
EFFECTS = {'neurotoxin': ('Neurotoxin', 'Нейротоксин'), 'hemotoxin': ('Hemotoxin', 'Гемотоксин'), 'cytotoxin': ('Cytotoxin', 'Цитотоксин'),
           'cardiotoxin': ('Cardiotoxin', 'Кардиотоксин'), 'agony': ('Agony', 'Нестерпимая боль')}
EVENTS = {'ambient': ('call', 'голос'), 'warn': ('threatens', 'угрожает'), 'attack': ('attacks', 'нападает'), 'hurt': ('hurts', 'ранение'), 'death': ('dies', 'гибель')}


def put(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: json.dump(data, f, ensure_ascii=False, indent=1); f.write('\n')


def model(s):
    m = BUILDERS[s['shape']](**s['args']); img, W, H = paint(m, s['skin'], zlib.crc32(s['id'].encode()) % 9999)
    p = f"{A}/textures/entity/{s['id']}.png"; os.makedirs(os.path.dirname(p), exist_ok=True); img.save(p)
    r3 = lambda v: [round(float(q), 4) for q in v]
    put(f"{A}/models/entity/{s['id']}.json", dict(texture=[W, H], parts=[dict(name=p['name'], parent=p['parent'] or '', pivot=r3(p['pivot']), rotation=r3(p['rot']),
        cubes=[dict(origin=r3(c['o']), size=r3(c['s']), uv=list(c['uv']), grow=round(c['g'], 3)) for c in p['cubes']]) for p in m.parts]))


def main():
    with ProcessPoolExecutor() as e: list(e.map(model, SPECIES))
    en, ru = {'itemGroup.deadlywildlife': 'Deadly Wildlife'}, {'itemGroup.deadlywildlife': 'Смертельно опасные животные'}
    sounds = {}
    for k, (a, b) in EFFECTS.items(): en[f'effect.{ID}.{k}'], ru[f'effect.{ID}.{k}'] = a, b
    en['death.attack.deadlywildlife.venom'], ru['death.attack.deadlywildlife.venom'] = '%1$s was killed by venom', '%1$s умирает от яда'
    en['death.attack.deadlywildlife.venom.player'], ru['death.attack.deadlywildlife.venom.player'] = '%1$s was killed by the venom of %2$s', '%1$s умирает от яда: %2$s'
    en['death.attack.deadlywildlife.shock'], ru['death.attack.deadlywildlife.shock'] = '%1$s was electrocuted by %2$s', '%1$s погибает от удара током: %2$s'
    out = []
    for s in SPECIES:
        i = s['id']
        en[f'entity.{ID}.{i}'], ru[f'entity.{ID}.{i}'] = s['en'], s['ru']
        en[f'item.{ID}.{i}_spawn_egg'], ru[f'item.{ID}.{i}_spawn_egg'] = s['en'] + ' Spawn Egg', 'Яйцо призыва: ' + s['ru']
        for ev, (a, b) in EVENTS.items():
            sounds[f'{i}.{ev}'] = dict(subtitle=f'subtitles.{ID}.{i}.{ev}', sounds=[f'{ID}:{i}/{ev}'])
            en[f'subtitles.{ID}.{i}.{ev}'], ru[f'subtitles.{ID}.{i}.{ev}'] = f"{s['en']}: {a}", f"{s['ru']}: {b}"
        put(f'{A}/models/item/{i}_spawn_egg.json', {'parent': 'minecraft:item/template_spawn_egg'})
        places = []
        for w in s['where']:
            for q in HABITATS[w]:
                v = {'id': q[:-1], 'required': False} if q.endswith('?') else q
                if v not in places: places.append(v)
        put(f'{D}/tags/worldgen/biome/lives_in/{i}.json', {'replace': False, 'values': places})
        put(f'{D}/forge/biome_modifier/{i}.json', {'type': 'forge:add_spawns', 'biomes': f'#{ID}:lives_in/{i}',
            'spawners': {'type': f'{ID}:{i}', 'weight': s['weight'], 'minCount': s['group'][0], 'maxCount': s['group'][1]}})
        put(f'{D}/loot_tables/entities/{i}.json', {'type': 'minecraft:entity', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'minecraft:' + n, 'functions': [
            {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': a, 'max': b}},
            {'function': 'minecraft:looting_enchant', 'count': {'min': 0, 'max': 1}}]}]} for n, a, b in DROPS[s['drops']]]})
        col = lambda k: int(s['skin'][k], 16)
        a, b = col('base'), int(s['skin'].get('colors', [s['skin']['belly']])[0], 16)
        out.append(dict(id=i, shape=s['shape'], scale=s['scale'], width=s['box'][0], height=s['box'][1], health=s['hp'], damage=s['dmg'], armor=s['armor'], speed=s['speed'],
                        move=s['move'], attitude=s['attitude'][0], radius=s['attitude'][1], warning=s['attitude'][2], traits=s['traits'], attackEvery=s['attack_every'],
                        venom=[dict(effect={'neuro': 'neurotoxin', 'hemo': 'hemotoxin', 'cyto': 'cytotoxin', 'cardio': 'cardiotoxin'}.get(k, k), seconds=t, level=l) for k, t, l in s['venom']],
                        voice=s['voice'][0], egg=[a, b if b != a else col('alt')], clear=s['shape'] in ('insect', 'man_o_war')))
    put(f'{R}/{ID}/species.json', out)
    put(f'{A}/lang/en_us.json', en); put(f'{A}/lang/ru_ru.json', ru); put(f'{A}/sounds.json', sounds)
    put(f'{D}/damage_type/venom.json', dict(message_id=f'{ID}.venom', exhaustion=0.0, scaling='never'))
    put(f'{D}/damage_type/shock.json', dict(message_id=f'{ID}.shock', exhaustion=0.1, scaling='when_caused_by_living_non_player'))
    for t in ('bypasses_armor',): put(f'{R}/data/minecraft/tags/damage_type/{t}.json', {'replace': False, 'values': [f'{ID}:venom', f'{ID}:shock']})
    put(f'{R}/data/minecraft/tags/damage_type/no_impact.json', {'replace': False, 'values': [f'{ID}:venom']})
    opt = lambda *x: [{'id': q, 'required': False} for q in x]
    T = f'{D}/tags/entity_types'
    put(f'{T}/small_prey.json', {'replace': False, 'values': ['minecraft:chicken', 'minecraft:rabbit', 'minecraft:frog', 'minecraft:bat', 'minecraft:parrot', 'minecraft:silverfish'] + opt('naturalist:rat', 'naturalist:lizard', 'naturalist:bird', 'naturalist:duck', 'alexsmobs:cockroach', 'alexsmobs:jerboa', 'alexsmobs:capuchin_monkey')})
    put(f'{T}/prey.json', {'replace': False, 'values': [f'#{ID}:small_prey', 'minecraft:sheep', 'minecraft:pig', 'minecraft:cow', 'minecraft:goat'] + opt('naturalist:deer', 'naturalist:boar', 'naturalist:zebra', 'alexsmobs:gazelle')})
    put(f'{T}/sea_prey.json', {'replace': False, 'values': ['minecraft:cod', 'minecraft:salmon', 'minecraft:tropical_fish', 'minecraft:squid', 'minecraft:turtle'] + opt('alexsmobs:flying_fish', 'naturalist:bass')})
    put(f'{T}/animals.json', {'replace': False, 'values': [f"{ID}:{s['id']}" for s in SPECIES]})
    put(f'{T}/snakes.json', {'replace': False, 'values': [f"{ID}:{s['id']}" for s in SPECIES if s['shape'] == 'snake' and s['drops'] == 'reptile'] + opt('alexsmobs:rattlesnake', 'naturalist:snake', 'naturalist:coral_snake', 'naturalist:rattlesnake')})


main()
