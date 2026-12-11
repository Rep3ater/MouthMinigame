"""Rebuild the shipped structure templates with Python 3.11+ (no packages required)."""

import argparse
import gzip
import importlib
import json
import math
from pathlib import Path
from struct import pack

from voxel import Castle
from staff import populate


ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / 'src/main/resources/data/kingsrequiem'
CASTLES = {
    'asmoday': ('deepslate_bricks', ['dark_forest', 'forest', 'old_growth_pine_taiga', 'taiga', 'meadow']),
    'purson': ('gray_concrete', ['plains', 'sunflower_plains', 'meadow', 'savanna', 'windswept_forest']),
    'beleth': ('green_terracotta', ['flower_forest', 'birch_forest', 'old_growth_birch_forest', 'plains', 'cherry_grove']),
    'baal': ('sandstone', ['desert', 'badlands', 'wooded_badlands', 'savanna', 'savanna_plateau']),
    'gothic': ('deepslate_bricks', ['dark_forest', 'old_growth_birch_forest', 'old_growth_pine_taiga', 'taiga']),
    'renaissance': ('smooth_sandstone', ['plains', 'sunflower_plains', 'flower_forest', 'meadow', 'forest', 'birch_forest']),
}
STRUCTURE_IDS = {name: ('renaissance_palace' if name == 'renaissance' else f'{name}_castle') for name in CASTLES}


def nbt_string(value):
    # Java NBT uses modified UTF-8, including UTF-16 surrogate pairs for supplementary characters.
    utf16 = value.encode('utf-16-be')
    code_units = (int.from_bytes(utf16[i:i + 2], 'big') for i in range(0, len(utf16), 2))
    encoded = b''.join(chr(unit).encode('utf-8', errors='surrogatepass') if unit else b'\xc0\x80' for unit in code_units)
    return pack('>H', len(encoded)) + encoded


def nbt_tag(value, float_format='d'):
    if isinstance(value, bool):
        return 1, bytes([value])
    if isinstance(value, int):
        return 3, pack('>i', value)
    if isinstance(value, float):
        return 5 if float_format == 'f' else 6, pack('>' + float_format, value)
    if isinstance(value, str):
        return 8, nbt_string(value)
    if isinstance(value, list):
        items = [nbt_tag(item, float_format) for item in value]
        tag_id = items[0][0] if items else 0
        if any(kind != tag_id for kind, _ in items):
            raise ValueError(f'NBT lists must contain homogeneous types: {value!r}')
        return 9, pack('>Bi', tag_id, len(items)) + b''.join(payload for _, payload in items)
    if isinstance(value, dict):
        fields = []
        for name, item in value.items():
            tag_id, payload = nbt_tag(item, 'f' if name == 'Rotation' else 'd')
            fields.append(bytes([tag_id]) + nbt_string(name) + payload)
        return 10, b''.join(fields) + b'\0'
    raise TypeError(f'Cannot encode as NBT: {value!r}')


def block_state(block):
    name, bracket, properties = block.partition('[')
    state = {'Name': name if ':' in name else f'minecraft:{name}'}
    if bracket:
        if not properties.endswith(']'):
            raise ValueError(f'Unclosed block state: {block}')
        state['Properties'] = dict(pair.strip().split('=', 1) for pair in properties[:-1].split(','))
    return state


def attach_to_terrain(castle, foundation, depth=12):
    for (x, y, z), block in list(castle.blocks.items()):
        if y != 0 or block_state(block)['Name'] in ('minecraft:air', 'minecraft:water', 'minecraft:lava'):
            continue
        for lower_y in range(-depth, 0):
            castle.blocks.setdefault((x, lower_y, z), foundation)
        # Open courts and forecourts are sparse. Clear only their occupied columns at ground level.
        for height in range(1, 9):
            castle.blocks.setdefault((x, height, z), 'air')


def structure_nbt(castle, origin, end):
    def relative(point):
        return [value - offset for value, offset in zip(point, origin)]

    palette = sorted(set(castle.blocks.values()))
    states = {block: index for index, block in enumerate(palette)}
    blocks = []
    for pos, block in sorted(castle.blocks.items(), key=lambda entry: (entry[0][1], entry[0][0], entry[0][2])):
        info = {'pos': relative(pos), 'state': states[block]}
        if pos in castle.block_entities:
            info['nbt'] = castle.block_entities[pos]
        blocks.append(info)

    entities = []
    for pos, tag in castle.entities:
        entities.append({'pos': [float(value) for value in relative(pos)],
                         'blockPos': relative(tuple(map(math.floor, pos))), 'nbt': tag})

    _, nbt = nbt_tag({
        'DataVersion': 3955,
        'size': [stop - start + 1 for start, stop in zip(origin, end)],
        'palette': [block_state(block) for block in palette],
        'blocks': blocks,
        'entities': entities,
    })
    return gzip.compress(b'\x0a\0\0' + nbt, compresslevel=6, mtime=0)


def write_json(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(content, indent=2) + '\n', encoding='utf-8', newline='\n')


def build_castle(name):
    castle = Castle()
    importlib.import_module(name).build(castle)
    return castle


def generate(name, output):
    foundation, biomes = CASTLES[name]
    castle = build_castle(name)
    populate(castle, name)
    entrance = castle.routes['Entrance']
    origin, end = castle.bounds()
    depth = 4 if name == 'renaissance' else 12
    attach_to_terrain(castle, foundation, depth)
    structure_id = STRUCTURE_IDS[name]
    path = output / 'structure' / f'{structure_id}.nbt'
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(structure_nbt(castle, origin, end))
    write_json(output / 'worldgen' / 'structure' / f'{structure_id}.json', {
        'type': 'kingsrequiem:castle',
        'biomes': f'#kingsrequiem:has_structure/{structure_id}',
        'step': 'surface_structures',
        'spawn_overrides': {},
        'template': f'kingsrequiem:{structure_id}',
        'ground_offset': -origin[1],
        'entrance': [value - offset for value, offset in zip(entrance, origin)],
    })
    write_json(output / 'tags' / 'worldgen' / 'biome' / 'has_structure' / f'{structure_id}.json', {
        'replace': False,
        'values': [f'minecraft:{biome}' for biome in biomes],
    })
    print(f'{name}: {origin} to {end}, {len(castle.blocks):,} block positions, {path.stat().st_size:,} bytes')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('castles', nargs='*', metavar='CASTLE')
    parser.add_argument('--output', type=Path, default=DATA)
    args = parser.parse_args()
    for name in args.castles or CASTLES:
        if name not in CASTLES:
            parser.error(f'unknown castle: {name}')
        generate(name, args.output)
    legacy = [name for name in CASTLES if name != 'renaissance']
    write_json(args.output / 'worldgen' / 'structure_set' / 'royal_castles.json', {
        'structures': [{'structure': f'kingsrequiem:{STRUCTURE_IDS[name]}', 'weight': 1} for name in legacy],
        'placement': {'type': 'minecraft:random_spread', 'salt': 461214793, 'spacing': 34, 'separation': 15},
    })
    if (args.output / 'worldgen' / 'structure' / 'renaissance_palace.json').is_file():
        write_json(args.output / 'worldgen' / 'structure_set' / 'renaissance_palace.json', {
            'structures': [{'structure': 'kingsrequiem:renaissance_palace', 'weight': 1}],
            'placement': {'type': 'minecraft:random_spread', 'salt': 172345883, 'spacing': 48, 'separation': 20},
        })


if __name__ == '__main__':
    main()
