"""Post guards beside the main approaches and give maids stations inside each court."""

import json
from pathlib import Path

SKINS = (Path(__file__).resolve().parents[2]
         / 'src/main/resources/assets/kingsrequiem/textures/entity/fresh_moves')
IMPORTED_ROSTER = SKINS / 'namemc/roster.json'

GUARDS = {
    'asmoday': ('guarda_asmoday', [(-4, 1, 14), (4, 1, 14), (-4, 1, 24), (4, 1, 24), (18, 1, 33)]),
    'purson': ('guard_purson', [(31, 1, 7), (43, 1, 7), (11, 1, 12), (63, 1, 12), (57, 1, 17)]),
    'beleth': ('guard_beleth', [(-4, 1, 10), (4, 1, 10), (-4, 1, 14), (4, 1, 14), (2, 1, 60)]),
    'baal': ('guard_baal', [(-9, 5, 15), (9, 5, 15), (-3, 5, 19), (3, 5, 19), (-20, 5, 32)]),
    'gothic': ('guard_beleth', [(30, 1, 15), (42, 1, 15), (14, 1, 22), (58, 1, 22)]),
}

MAIDS = {
    'asmoday': [('maid', (17, 1, 58), 'laundry'), ('maid_masculino', (-18, 1, 33), 'cleaning'),
                ('maid', (-25, 1, 47), 'cleaning')],
    'purson': [('maid_female_purson', (16, 6, 35), 'cleaning'), ('maid_male_purson', (60, 6, 34), 'laundry'),
               ('maid_female_purson', (17, 1, 16), 'cleaning')],
    'beleth': [('maid_bethany_fem', (-14, 1, 60), 'bar'), ('maid_masc_beth', (7, 23, 58), 'bar'),
               ('maid_bethany_fem', (21, 1, 22), 'laundry')],
    'baal': [('maid_female_baal', (22, 11, 54), 'cleaning'), ('maid_male_baal', (19, 5, 32), 'cleaning'),
             ('maid_female_baal', (-22, 11, 55), 'laundry')],
    'gothic': [('maid', (17, 1, 16), 'cleaning'), ('maid_masculino', (55, 1, 16), 'laundry'),
               ('maid_bethany_fem', (39, 1, 17), 'cleaning')],
}


def populate(castle, name):
    def spawn(role, skin, pos, duty):
        x, y, z = pos
        for height in (y, y + 1):
            block = castle.get(x, height, z)
            if block not in (None, 'air'):
                raise ValueError(f'{name} {role} post {pos} is obstructed by {block}')
        if castle.get(x, y - 1, z) in (None, 'air'):
            raise ValueError(f'{name} {role} post {pos} has no floor')
        yaw = -90 if name == 'beleth' and duty == 'bar' and y == 1 else 180
        castle.entity(x + .5, y, z + .5, f'kingsrequiem:{role}', yaw=yaw,
                      PersistenceRequired=True, NpcDuty=duty,
                      NpcSkin=f'kingsrequiem:textures/entity/fresh_moves/{skin}.png')

    skin, posts = GUARDS[name]
    imported = json.loads(IMPORTED_ROSTER.read_text(encoding='utf-8')).get(name, []) if IMPORTED_ROSTER.is_file() else []
    for index, pos in enumerate(posts):
        guard_skin = skin
        if index:
            if index <= len(imported):
                guard_skin = imported[index - 1]['texture']
            elif name != 'gothic':
                guard_skin = f'demons/{name}_{index}'
        spawn('knight', guard_skin, pos, 'guard')
    for skin, pos, duty in MAIDS[name]:
        spawn('maid', skin, pos, duty)
