"""Builds the cloth shop of every kind of village. Usage: cloth_shop.py <folder with nbt.py> """
import os
import sys

sys.path.insert(0, sys.argv[1])
from nbt import wr

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/data/mcatogether/structures/')
STYLES = {
    'plains': dict(log='oak_log', planks='oak_planks', stairs='oak_stairs', slab='oak_slab', door='oak_door', base='cobblestone', wall='white_terracotta', fence='oak_fence', bed='red_bed', type='plains'),
    'desert': dict(log='stripped_birch_log', planks='birch_planks', stairs='sandstone_stairs', slab='sandstone_slab', door='birch_door', base='cut_sandstone', wall='smooth_sandstone', fence='birch_fence', bed='orange_bed', type='desert'),
    'savanna': dict(log='acacia_log', planks='acacia_planks', stairs='acacia_stairs', slab='acacia_slab', door='acacia_door', base='cobblestone', wall='yellow_terracotta', fence='acacia_fence', bed='yellow_bed', type='savanna'),
    'snowy': dict(log='stripped_spruce_log', planks='spruce_planks', stairs='spruce_stairs', slab='spruce_slab', door='spruce_door', base='stone_bricks', wall='white_terracotta', fence='spruce_fence', bed='blue_bed', type='snow'),
    'taiga': dict(log='spruce_log', planks='spruce_planks', stairs='spruce_stairs', slab='spruce_slab', door='spruce_door', base='mossy_cobblestone', wall='stripped_spruce_wood', fence='spruce_fence', bed='green_bed', type='taiga'),
}
STYLES['snowy_old'] = STYLES['snowy']


def build(name, s):
    cells, entities = {}, []

    def put(x, y, z, block, nbt=None, **properties):
        cells[x, y, z] = ('minecraft:' + block if ':' not in block else block, tuple(sorted(properties.items())), nbt)

    sx, sz = 11, 9
    for x in range(1, sx):
        for z in range(sz):
            put(x, 0, z, s['planks'] if 1 < x < sx - 1 and 0 < z < sz - 1 else s['base'])
            for y in range(1, 9):
                put(x, y, z, 'air')
            edge_x, edge_z = x in (1, sx - 1), z in (0, sz - 1)
            if edge_x or edge_z:
                for y in range(1, 4):
                    post = edge_x and edge_z or edge_z and x in (4, 7) or edge_x and z == 4 and x != 1
                    put(x, y, z, *(('minecraft:' + s['log'],) if post else (s['base'] if y == 1 else s['wall'],)), **({'axis': 'y'} if post or 'wood' in s['wall'] and y > 1 else {}))
    for x in range(1, sx):  # roof with the ridge along x
        for i in range(4):
            put(x, 4 + i, i, s['stairs'], facing='south', half='bottom', shape='straight', waterlogged='false')
            put(x, 4 + i, sz - 1 - i, s['stairs'], facing='north', half='bottom', shape='straight', waterlogged='false')
            if x in (1, sx - 1):
                for z in range(i + 1, sz - 1 - i):
                    put(x, 4 + i, z, s['wall'] if 'wood' not in s['wall'] else s['planks'])
        put(x, 8, 4, s['slab'], type='bottom', waterlogged='false')
        put(x, 7, 4, s['planks'])
    for x in range(2, sx - 1):  # beams
        if x in (4, 7):
            for z in range(1, sz - 1):
                put(x, 4, z, s['log'], axis='z')
    pane = dict(waterlogged='false')
    for z in (2, 6):
        put(1, 2, z, 'glass_pane', north='true', south='true', east='false', west='false', **pane)
    for x in (5, 6, 8, 9, 2, 3):
        for z in (0, sz - 1):
            if x in (5, 6, 8):
                put(x, 2, z, 'glass_pane', north='false', south='false', east='true', west='true', **pane)
    put(1, 1, 4, s['door'], facing='east', half='lower', hinge='left', open='false', powered='false')
    put(1, 2, 4, s['door'], facing='east', half='upper', hinge='left', open='false', powered='false')
    put(1, 3, 4, s['log'], axis='z')
    # an awning of cloth over the front
    for z in range(1, 8):
        put(0, 3, z, ('red' if z % 2 else 'white') + '_wool')
    for z in (1, 7):
        put(0, 1, z, s['fence'], north='false', south='false', east='false', west='false', waterlogged='false')
        put(0, 2, z, s['fence'], north='false', south='false', east='false', west='false', waterlogged='false')
    # inside: the counter with the goods, shelves of cloth, two figures with clothes, the corner of the seller
    put(5, 1, 3, 'mcatogether:cloth_counter')
    put(5, 1, 4, s['slab'], type='top', waterlogged='false')
    put(5, 1, 5, 'loom', facing='west')
    colors = ['red', 'blue', 'yellow', 'green', 'purple', 'orange', 'white', 'brown', 'light_blue', 'pink']
    for i, x in enumerate((2, 3, 5, 6)):
        put(x, 1, 7, colors[i] + '_wool')
        if i % 2:
            put(x, 2, 7, colors[i + 4] + '_carpet')
    for i, x in enumerate((5, 6, 8)):
        put(x, 1, 1, colors[i + 5] + '_wool')
        put(x, 3, 1, s['slab'], type='top', waterlogged='false')
    put(9, 1, 2, s['bed'], facing='north', part='foot', occupied='false', nbt={'id': 'minecraft:bed'})
    put(9, 1, 1, s['bed'], facing='north', part='head', occupied='false', nbt={'id': 'minecraft:bed'})
    put(9, 1, 7, 'barrel', facing='up', open='false', nbt={'id': 'minecraft:barrel'})
    put(8, 1, 7, 'crafting_table')
    for x in (2, 3, 4):
        for z in (3, 4, 5):
            put(x, 1, z, 'red_carpet' if z == 4 else 'white_carpet')
    for x in (3, 8):
        put(x, 6, 4, 'chain', axis='y', waterlogged='false')
        put(x, 5, 4, 'lantern', hanging='true', waterlogged='false')
    entrance = 'minecraft:buidling_entrance' if name == 'snowy_old' else 'minecraft:building_entrance'
    put(0, 1, 4, 'jigsaw', orientation='west_up', nbt={'id': 'minecraft:jigsaw', 'joint': 'aligned', 'final_state': 'minecraft:air', 'name': entrance,
                                                       'pool': 'minecraft:empty', 'target': entrance})

    def entity(x, y, z, **nbt):
        entities.append({'pos': [float(x), float(y), float(z)], 'blockPos': [int(x), int(y), int(z)], 'nbt': nbt})

    def leather(piece, color):
        return {'id': 'minecraft:leather_' + piece, 'Count': True, 'tag': {'display': {'color': color}}}

    entity(2.5, 1.06, 2.5, id='minecraft:armor_stand', ShowArms=True, Rotation=F([180.0, 0.0]),
           ArmorItems=[leather('boots', 0x4A3220), leather('leggings', 0x6B4A2E), leather('chestplate', 0xA83232), {}])
    entity(2.5, 1.06, 6.5, id='minecraft:armor_stand', ShowArms=True, Rotation=F([0.0, 0.0]),
           ArmorItems=[leather('boots', 0x2E2E36), leather('leggings', 0x2F4A78), leather('chestplate', 0xE6DCC0), {}])
    entity(6.5, 1.0, 4.5, id='minecraft:villager', PersistenceRequired=True, Xp=12,
           VillagerData={'profession': 'mcatogether:cloth_seller', 'level': 2, 'type': 'minecraft:' + s['type']})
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
    os.makedirs(OUT, exist_ok=True)
    wr({'DataVersion': 3465, 'size': [sx, 9, sz], 'palette': palette, 'blocks': blocks, 'entities': entities}, OUT + f'cloth_shop_{name}.nbt')


class F(list):
    """a list of floats instead of doubles"""


for name, style in STYLES.items():
    build(name, style)
