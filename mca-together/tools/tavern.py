"""Builds the tavern of every kind of village, with chairs and tables of MrCrayfish's Furniture Mod. Usage: tavern.py <folder with nbt.py> """
import os
import sys

sys.path.insert(0, sys.argv[1])
from nbt import wr

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/data/mcatogether/structures/')
STYLES = {
    'plains': dict(log='oak_log', planks='oak_planks', stairs='oak_stairs', slab='oak_slab', door='oak_door', base='cobblestone', wall='white_terracotta', fence='oak_fence', bed='red_bed', type='plains', wood='spruce'),
    'desert': dict(log='stripped_birch_log', planks='birch_planks', stairs='sandstone_stairs', slab='sandstone_slab', door='birch_door', base='cut_sandstone', wall='smooth_sandstone', fence='birch_fence', bed='orange_bed', type='desert', wood='oak'),
    'savanna': dict(log='acacia_log', planks='acacia_planks', stairs='acacia_stairs', slab='acacia_slab', door='acacia_door', base='cobblestone', wall='yellow_terracotta', fence='acacia_fence', bed='yellow_bed', type='savanna', wood='dark_oak'),
    'snowy': dict(log='stripped_spruce_log', planks='spruce_planks', stairs='spruce_stairs', slab='spruce_slab', door='spruce_door', base='stone_bricks', wall='white_terracotta', fence='spruce_fence', bed='blue_bed', type='snow', wood='stripped_spruce'),
    'taiga': dict(log='spruce_log', planks='spruce_planks', stairs='spruce_stairs', slab='spruce_slab', door='spruce_door', base='mossy_cobblestone', wall='stripped_spruce_wood', fence='spruce_fence', bed='green_bed', type='taiga', wood='oak'),
}
STYLES['snowy_old'] = STYLES['snowy']


def build(name, s):
    cells = {}

    def put(x, y, z, block, nbt=None, **properties):
        cells[x - 1, y, z + 1] = ('minecraft:' + block if ':' not in block else block, tuple(sorted(properties.items())), nbt)

    sx, sz, middle = 14, 9, 4
    dry = dict(waterlogged='false')
    for x in range(1, sx):
        for z in range(sz):
            put(x, 0, z, s['planks'] if 1 < x < sx - 1 and 0 < z < sz - 1 else s['base'])
            for y in range(1, 11):
                put(x, y, z, 'air')
            edge_x, edge_z = x in (1, sx - 1), z in (0, sz - 1)
            if edge_x or edge_z:
                for y in range(1, 4):
                    post = edge_x and edge_z or edge_z and x in (5, 7, 10) or edge_x and z == middle
                    wood = post or 'wood' in s['wall'] and y > 1
                    put(x, y, z, s['log'] if post else s['base'] if y == 1 else s['wall'], **({'axis': 'y'} if wood else {}))
    for x in range(1, sx):  # roof with the ridge along x
        for i in range(middle):
            put(x, 4 + i, i, s['stairs'], facing='south', half='bottom', shape='straight', **dry)
            put(x, 4 + i, sz - 1 - i, s['stairs'], facing='north', half='bottom', shape='straight', **dry)
            if x in (1, sx - 1):
                for z in range(i + 1, sz - 1 - i):
                    put(x, 4 + i, z, s['wall'] if 'wood' not in s['wall'] else s['planks'])
        put(x, 7, middle, s['planks'])
        put(x, 8, middle, s['slab'], type='bottom', **dry)
    for x in (6, 10):  # beams
        for z in range(1, sz - 1):
            put(x, 4, z, s['log'], axis='z')
    for x in (3, 9, 12, 2, 8):
        for z in (0, sz - 1):
            put(x, 2, z, 'glass_pane', north='false', south='false', east='true', west='true', **dry)
    for z in (2, 3, 5, 6):
        for x in (1,):
            put(x, 2, z, 'glass_pane', north='true', south='true', east='false', west='false', **dry)
    for x in (1, sx - 1):
        put(x, 5, middle, 'glass_pane', north='true', south='true', east='false', west='false', **dry)
    door = 6
    put(door, 1, 0, s['door'], facing='south', half='lower', hinge='left', open='false', powered='false')
    put(door, 2, 0, s['door'], facing='south', half='upper', hinge='left', open='false', powered='false')
    put(door, 3, 0, s['log'], axis='x')
    # the sign over the door and two lamps beside it
    text = {'color': 'yellow', 'has_glowing_text': True, 'messages': ['{"text":""}', '{"translate":"block.mcatogether.tavern","bold":true}', '{"text":""}', '{"text":""}']}
    put(door, 3, -1, ('spruce' if name != 'savanna' else 'dark_oak') + '_wall_sign', facing='north', nbt={'id': 'minecraft:sign', 'is_waxed': True, 'front_text': text,
        'back_text': dict(text, messages=['{"text":""}'] * 4)}, **dry)
    for x in (4, 8):
        put(x, 3, -1, s['fence'], north='false', south='true', east='false', west='false', **dry)
        put(x, 2, -1, 'lantern', hanging='true', **dry)
    put(2, 1, -1, 'barrel', facing='up', open='false', nbt={'id': 'minecraft:barrel'})
    put(10, 1, -1, 'barrel', facing='north', open='false', nbt={'id': 'minecraft:barrel'})

    # tables for two; the back of a chair is on the side that it faces
    def table(x, z, wide=1):
        put(x - 1, 1, z, 'cfm:' + s['wood'] + '_chair', facing='west', **dry)
        for i in range(wide):
            put(x + i, 1, z, 'cfm:' + s['wood'] + '_table', north='false', south='false', west='true' if i > 0 else 'false', east='true' if i < wide - 1 else 'false', **dry)
        put(x + wide, 1, z, 'cfm:' + s['wood'] + '_chair', facing='east', **dry)

    table(3, 1)
    table(9, 1)
    table(4, 7, 2)
    table(9, 7)
    # the bar, and behind it the kitchen with the chimney
    for z in range(3, 7):
        put(10, 1, z, s['log'] if z in (3, 6) else s['planks'], **({'axis': 'y'} if z in (3, 6) else {}))
    put(10, 2, 3, 'lantern', hanging='false', **dry)
    put(10, 2, 5, 'potted_poppy')
    put(12, 1, middle, 'smoker', facing='west', lit='false', nbt={'id': 'minecraft:smoker'})
    for y in range(2, 10):
        put(12, y, middle, 'bricks')
    put(12, 10, middle, 'campfire', facing='west', lit='true', signal_fire='false', nbt={'id': 'minecraft:campfire'}, **dry)
    put(12, 1, 3, 'crafting_table')
    put(12, 1, 5, 'water_cauldron', level='3')
    put(12, 2, 2, 'mcatogether:tavern_menu', facing='west')
    for z in (1, 7):
        put(12, 1, z, 'barrel', facing='up', open='false', nbt={'id': 'minecraft:barrel'})
    put(12, 2, 7, 'barrel', facing='west', open='false', nbt={'id': 'minecraft:barrel'})
    put(12, 1, 6, 'hay_block', axis='y')
    for x in (4, 9):
        for y in (6,):
            put(x, y, middle, 'chain', axis='y', **dry)
        put(x, 5, middle, 'lantern', hanging='true', **dry)
    entrance = 'minecraft:buidling_entrance' if name == 'snowy_old' else 'minecraft:building_entrance'
    put(door, 1, -1, 'jigsaw', orientation='north_up', nbt={'id': 'minecraft:jigsaw', 'joint': 'aligned', 'final_state': 'minecraft:air', 'name': entrance,
                                                            'pool': 'minecraft:empty', 'target': entrance})
    palette, blocks = [], []
    for (x, y, z), (block, properties, nbt) in sorted(cells.items(), key=lambda c: (c[0][1], c[0][2], c[0][0])):
        state = {'Name': block}
        if properties:
            state['Properties'] = dict(properties)
        if state not in palette:
            palette.append(state)
        one = {'pos': [x, y, z], 'state': palette.index(state)}
        if nbt:
            one['nbt'] = nbt
        blocks.append(one)
    wr({'DataVersion': 3465, 'size': [sx - 1, 11, sz + 1], 'palette': palette, 'blocks': blocks, 'entities': []}, OUT + f'tavern_{name}.nbt')


for name, style in STYLES.items():
    build(name, style)
