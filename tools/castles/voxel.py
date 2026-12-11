"""Block coordinates are inclusive, with ground floor at Y=0 and north at low Z."""

import json


class Castle:
    def __init__(self):
        self.blocks = {}
        self.block_entities = {}
        self.entities = []
        self.routes = {}

    def set(self, x, y, z, block):
        pos = (x, y, z)
        self.blocks[pos] = block
        self.block_entities.pop(pos, None)

    def fill(self, x1, y1, z1, x2, y2, z2, block):
        x1, x2 = sorted((x1, x2))
        y1, y2 = sorted((y1, y2))
        z1, z2 = sorted((z1, z2))
        for x in range(x1, x2 + 1):
            for y in range(y1, y2 + 1):
                for z in range(z1, z2 + 1):
                    self.set(x, y, z, block)

    def clear(self, x1, y1, z1, x2, y2, z2):
        self.fill(x1, y1, z1, x2, y2, z2, 'air')

    def get(self, x, y, z):
        return self.blocks.get((x, y, z))

    def sign(self, x, y, z, facing, *lines, wood='spruce'):
        if len(lines) > 4:
            raise ValueError('Signs can have at most four lines')
        self.set(x, y, z, f'{wood}_wall_sign[facing={facing}]')
        messages = [json.dumps(line, ensure_ascii=False) for line in (*lines, *('',) * (4 - len(lines)))]
        self.block_entities[x, y, z] = {
            'id': 'minecraft:sign',
            'front_text': {'messages': messages},
        }

    def loot(self, x, y, z, facing, table, block='chest'):
        self.set(x, y, z, f'{block}[facing={facing}]')
        self.block_entities[x, y, z] = {'id': f'minecraft:{block}', 'LootTable': table}

    def lantern(self, x, y, z, hanging=False, soul=False):
        name = 'soul_lantern' if soul else 'lantern'
        self.set(x, y, z, f'{name}[hanging={str(hanging).lower()}]')

    def furniture(self, x, y, z, modded, fallback):
        self.set(x, y, z, fallback)
        self.block_entities[x, y, z] = {'KingsRequiemFurniture': modded}

    def entity(self, x, y, z, entity_id, yaw=180, **nbt):
        self.entities.append(((x, y, z), {'id': entity_id, 'Rotation': [float(yaw), 0.0], **nbt}))

    def route(self, name, x, y, z):
        if name in self.routes:
            raise ValueError(f'Duplicate route destination: {name}')
        self.routes[name] = (x, y, z)

    def bounds(self):
        axes = tuple(zip(*self.blocks))
        return tuple(map(min, axes)), tuple(map(max, axes))
