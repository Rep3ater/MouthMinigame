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
    'baal': ('baal_knight', [(-9, 5, 15), (9, 5, 15), (-3, 5, 19), (3, 5, 19), (-20, 5, 32)]),
    'gothic': ('guard_beleth', [(30, 1, 15), (42, 1, 15), (14, 1, 22), (58, 1, 22)]),
    'renaissance': ('baal_knight', [(-6, 1, 11), (6, 1, 11), (-32, 1, 42), (32, 1, 42),
                                  (-8, 11, 59), (8, 11, 59)]),
}

MAIDS = {
    'asmoday': [('maid', (17, 1, 58), 'laundry'), ('maid_masculino', (-18, 1, 33), 'archive'),
                ('maid', (-25, 1, 47), 'cleaning')],
    'purson': [('maid_female_purson', (16, 6, 35), 'archive'), ('maid_male_purson', (60, 6, 34), 'laundry'),
               ('maid_female_purson', (17, 1, 16), 'cleaning'), ('maid_female_purson', (34, 6, 58), 'cleaning'),
               ('maid_male_purson', (40, 6, 58), 'cleaning')],
    'beleth': [('maid_bethany_fem', (-14, 1, 60), 'bar'), ('maid_masc_beth', (7, 23, 58), 'bar'),
               ('maid_bethany_fem', (21, 1, 22), 'laundry')],
    'baal': [('baal_maid', (22, 11, 54), 'archive'), ('baal_maid', (19, 5, 32), 'garden'),
             ('baal_maid', (-22, 11, 55), 'laundry')],
    'gothic': [('maid', (17, 1, 16), 'cleaning'), ('maid_masculino', (55, 1, 16), 'laundry'),
               ('maid_bethany_fem', (39, 1, 17), 'cleaning')],
    'renaissance': [('baal_maid', (-33, 1, 21), 'cleaning'),
                    ('baal_maid', (34, 1, 59), 'laundry'),
                    ('baal_maid', (22, 1, 39), 'garden'),
                    ('baal_maid', (-16, 11, 59), 'archive'),
                    ('baal_maid', (33, 11, 53), 'cleaning')],
}

BAAL_CITIZEN_SKINS = ('baal_citizen', 'baal_citizen2', 'baal_citizen3', 'baal_citizen4', 'baal_citizen5')

PURSON_BEGGARS = [
    ('beggar_1', (18, 1, 3), 180, 0, False),
    ('beggar_2', (22, 1, 3), 145, 1, False),
    ('beggar_3', (20, 1, 6), 180, 2, False),
    ('beggar_1', (54, 1, 3), 180, 3, False),
    ('beggar_2', (50, 1, 3), -145, 4, False),
    ('beggar_3', (52, 1, 6), 180, 5, False),
    ('beggar_1', (11, 1, 8), 180, 0, False),
    ('beggar_2', (62, 1, 9), 180, 2, False),
    ('beggar_3', (15, 1, 16), 90, 1, False),
    ('beggar_1', (26, 6, 18), 90, 4, False),
    ('beggar_2', (47, 6, 18), -90, 3, False),
    ('beggar_3', (31, 6, 44), 180, 5, False),
    ('beggar_robber', (26, 1, 6), 90, 0, True),
    ('beggar_robber', (48, 1, 6), -90, 0, True),
]


def spawn(castle, role, skin, pos, yaw=180, **data):
    x, y, z = pos
    for height in (y, y + 1):
        block = castle.get(x, height, z)
        if block not in (None, 'air'):
            raise ValueError(f'{role} post {pos} is obstructed by {block}')
    if castle.get(x, y - 1, z) in (None, 'air'):
        raise ValueError(f'{role} post {pos} has no floor')
    castle.entity(x + .5, y, z + .5, f'kingsrequiem:{role}', yaw=yaw,
                  PersistenceRequired=True, NpcSkin=f'kingsrequiem:textures/entity/fresh_moves/{skin}.png', **data)


def populate(castle, name):
    skin, posts = GUARDS[name]
    imported = (json.loads(IMPORTED_ROSTER.read_text(encoding='utf-8')).get(name, [])
                if name != 'baal' and IMPORTED_ROSTER.is_file() else [])
    for index, pos in enumerate(posts):
        guard_skin = skin
        if index == len(posts) - 1 and imported:
            guard_skin = imported[0]['texture']
        spawn(castle, 'knight', guard_skin, pos, NpcDuty='guard')
    for skin, pos, duty in MAIDS[name]:
        yaw = -90 if name == 'beleth' and duty == 'bar' and pos[1] == 1 else 180
        spawn(castle, 'maid', skin, pos, yaw, NpcDuty=duty)

    if name == 'asmoday':
        # The castle king is seated in the audience hall, separate from the finale summon.
        castle.entity(0.5, 4, 71.5, 'kingsrequiem:asmoday', yaw=180,
                      PersistenceRequired=True, ThroneSeated=True)
    if name == 'purson':
        occupied = {tuple(map(int, pos)) for pos, _ in castle.entities}
        for index, (skin, pos, yaw, style, robber) in enumerate(PURSON_BEGGARS):
            female = index % 2 == 1
            if female and not robber:
                skin = f'beggar_female_{index % 2 + (index // 2) % 2}'
            spawn(castle, 'beggar', skin, pos, yaw=yaw, BeggarStyle=style, BeggarRobber=robber,
                  NpcFemale=female and not robber)
            occupied.add(pos)
        extra = 0
        for quota, y, x1, x2, z1, z2 in (
            (32, 1, 9, 66, 2, 15), (48, 6, 10, 64, 24, 43), (48, 6, 24, 51, 70, 73)
        ):
            for z in range(z1, z2 + 1, 2):
                for x in range(x1, x2 + 1, 3):
                    pos = x, y, z
                    if extra >= quota or pos in occupied or 33 <= x <= 41:
                        continue
                    if castle.get(x, y - 1, z) in (None, 'air') or any(
                        castle.get(x, h, z) not in (None, 'air') for h in (y, y + 1)
                    ):
                        continue
                    female = extra % 2 == 1
                    skin = f'beggar_female_{1 + extra // 2 % 2}' if female else f'beggar_{1 + extra % 3}'
                    spawn(castle, 'beggar', skin, pos, BeggarStyle=extra % 6, NpcFemale=female)
                    occupied.add(pos)
                    extra += 1
        if extra != 48:
            raise ValueError(f'Expected 48 more Purson recruits, found {extra}')


def populate_baal_citizens(castle, posts):
    for index, (pos, job) in enumerate(posts):
        spawn(castle, 'baal_citizen', BAAL_CITIZEN_SKINS[index % len(BAAL_CITIZEN_SKINS)],
              pos, yaw=(index % 4)*90, WorkshopJob=job)
