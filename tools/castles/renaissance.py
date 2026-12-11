"""Baal's Imperial Palace, a two-storey civic quadrangle with four belvederes."""

from itertools import product

from staff import populate_baal_citizens


OCHRE = 'yellow_terracotta'
PLINTH = 'cut_sandstone'
CREAM = 'smooth_sandstone'
IVORY = 'quartz_block'
ARCH = 'smooth_quartz'
WOOD = 'dark_oak_planks'
SLATE = 'deepslate_tiles'
IRON = 'iron_bars'
BURGUNDY = 'red_terracotta'
TILE = 'polished_andesite'
PAVILIONS = [(x, z) for x, z in product((-41, 41), (14, 66))]


def rectangle(x1, z1, x2, z2):
    return set(product(range(x1, x2 + 1), range(z1, z2 + 1)))


PAVILION_PLAN = set().union(*(rectangle(x-8, z-8, x+8, z+8) for x, z in PAVILIONS))
COURT = rectangle(-29, 26, 29, 54)
PLAN = (rectangle(-47, 8, 47, 72) | PAVILION_PLAN) - COURT


def edge(plan, x, z):
    return any((x+dx, z+dz) not in plan for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def column(b, x, z, base, height):
    b.fill(x, base, z, x, base+height-1, z, 'quartz_pillar')
    b.set(x, base, z, IVORY)
    b.set(x, base+1, z, 'chiseled_quartz_block')
    b.set(x, base+height-1, z, 'chiseled_quartz_block')
    b.set(x, base+height, z, ARCH)


def arch(b, axis, line, center, base, width, spring, infill='air'):
    """Carve a stepped round arch and give its voussoirs a contrasting surround."""
    def put(offset, y, material):
        coords = (center+offset, y, line) if axis == 'x' else (line, y, center+offset)
        b.set(*coords, material)

    spans = [width] * spring + list(range(width, -1, -1))
    for row, span in enumerate(spans):
        for offset in range(-span, span+1):
            put(offset, base+row, infill)
        for side in (-1, 1):
            put(side*(span+1), base+row, ARCH)
    put(0, base+len(spans), 'chiseled_quartz_block')


def window(b, axis, surface, center, base, upper):
    arch(b, axis, surface, center, base, 1, 4 if upper else 3, 'light_gray_stained_glass')
    for offset in (-2, -1, 0, 1, 2):
        x, z = (center+offset, surface) if axis == 'x' else (surface, center+offset)
        b.set(x, base-1, z, PLINTH)


def cornice(b, plan, height):
    for x, z in plan:
        if not edge(plan, x, z):
            continue
        b.set(x, height-1, z, PLINTH)
        b.set(x, height, z, IVORY)
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (x+dx, z+dz) not in plan:
                if height == 21 and (x+dx, z+dz) in COURT:
                    continue
                b.set(x+dx, height, z+dz, CREAM)
                b.set(x+dx, height+1, z+dz, 'quartz_slab[type=bottom]')
                if (x if dz else z) % 2 == 0:
                    b.set(x+dx, height-1, z+dz, 'smooth_sandstone_slab[type=top]')


def shell(b):
    for x, z in sorted(PLAN):
        b.set(x, 0, z, TILE)
        b.clear(x, 1, z, x, 20, z)
        if not (-10 <= x <= 10 and 9 <= z <= 19):
            b.set(x, 10, z, 'spruce_planks')
        b.set(x, 21, z, CREAM)
        if edge(PLAN, x, z):
            b.fill(x, 1, z, x, 20, z, OCHRE)
            for height in (1, 9, 10, 11, 20):
                b.set(x, height, z, PLINTH if height in (1, 11) else IVORY)
            if (3*x+5*z) % 17 == 0:
                b.set(x, 2, z, 'terracotta')

    for surface in (8, 72):
        direction = -1 if surface == 8 else 1
        for center in (-28, -21, -14, -7, 0, 7, 14, 21, 28):
            if center or surface == 72:
                window(b, 'x', surface, center, 3, False)
            window(b, 'x', surface, center, 13, True)
        for x in (-31, -25, -18, -11, -4, 4, 11, 18, 25, 31):
            for base in (1, 11):
                column(b, x, surface+direction, base, 8 if base == 1 else 9)
    for side in (-1, 1):
        for z in range(26, 56, 7):
            window(b, 'z', side*47, z, 3, False)
            window(b, 'z', side*47, z, 13, True)
        for z in range(23, 58, 7):
            for base in (1, 11):
                column(b, side*48, z, base, 8 if base == 1 else 9)
    for x, z in PAVILIONS:
        face_z = 6 if z == 14 else 74
        side_x = -49 if x < 0 else 49
        for center in (x-5, x, x+5):
            for base in (3, 13):
                window(b, 'x', face_z, center, base, base == 13)
        for center in (z-5, z, z+5):
            for base in (3, 13):
                window(b, 'z', side_x, center, base, base == 13)
        for base in (3, 13):
            for px in (x-8, x+8):
                column(b, px, face_z, base-2, 8 if base == 3 else 9)
            for pz in (z-8, z+8):
                column(b, side_x, pz, base-2, 8 if base == 3 else 9)
    cornice(b, PLAN, 21)


def galleries(b):
    for axis, faces, centers in (
        ('x', (25, 55), tuple(range(-24, 25, 8))),
        ('z', (-30, 30), (28, 36, 44, 52)),
    ):
        for line in faces:
            for center in centers:
                arch(b, axis, line, center, 1, 2, 4)
                arch(b, axis, line, center, 11, 2, 5)
                for offset in range(-2, 3):
                    x, z = (center+offset, line) if axis == 'x' else (line, center+offset)
                    b.set(x, 11, z, IRON)
    for edge_z, step in ((25, 1), (55, -1)):
        for x in range(-26, 27):
            b.set(x, 10, edge_z+step, CREAM)
            b.set(x, 11, edge_z+step, IRON)
    for edge_x, step in ((-30, 1), (30, -1)):
        for z in range(27, 54):
            b.set(edge_x+step, 10, z, CREAM)
            b.set(edge_x+step, 11, z, IRON)
    for y in (1, 11):
        for x in range(-24, 25, 8):
            for z in (22, 58):
                chandelier(b, x+3, y+8 if y == 1 else y+9, z, reach=1)
        for x in (-33, 33):
            for z in (28, 40, 52):
                chandelier(b, x, y+8 if y == 1 else y+9, z, reach=1)


def balustrade(b, x1, z1, x2, z2, y):
    for x, z in sorted(rectangle(x1, z1, x2, z2)):
        b.set(x, y, z, IVORY)
        b.set(x, y+1, z, 'sandstone_wall' if (x+z) % 3 else 'chiseled_quartz_block')
        b.set(x, y+2, z, 'smooth_quartz_slab[type=bottom]')


def roof(b):
    rises = {}
    for x1, z1, x2, z2 in ((-46, 9, 46, 24), (-46, 56, 46, 71),
                           (-46, 23, -31, 57), (31, 23, 46, 57)):
        for x, z in rectangle(x1, z1, x2, z2) - PAVILION_PLAN:
            rise = min(x-x1, x2-x, z-z1, z2-z)
            rises[x, z] = max(rise, rises.get((x, z), 0))
    for (x, z), rise in rises.items():
        top = 22 + rise//2
        b.fill(x, 22, z, x, top, z, SLATE)
        if rise % 2 == 0:
            b.set(x, top+1, z, 'deepslate_tile_slab[type=bottom]')
    for z in (8, 72):
        balustrade(b, -32, z, 32, z, 22)
    for x in (-47, 47):
        balustrade(b, x, 23, x, 57, 22)
    for z in (25, 55):
        balustrade(b, -29, z, 29, z, 22)
    for x in (-30, 30):
        balustrade(b, x, 26, x, 54, 22)

    for x, z in PAVILIONS:
        plan = rectangle(x-8, z-8, x+8, z+8)
        for px, pz in plan:
            b.clear(px, 22, pz, px, 27, pz)
            if edge(plan, px, pz):
                b.fill(px, 22, pz, px, 27, pz, OCHRE)
        for direction in (-1, 1):
            for offset in (-4, 4):
                window(b, 'x', z+direction*8, x+offset, 23, False)
                window(b, 'z', x+direction*8, z+offset, 23, False)
            for px, pz in ((x-8, z+direction*8), (x+8, z+direction*8)):
                column(b, px, pz, 22, 6)
        cornice(b, plan, 28)
        for px, pz in rectangle(x-8, z-8, x+8, z+8):
            rise = 8-max(abs(px-x), abs(pz-z))
            b.fill(px, 29, pz, px, 29+min(rise, 5), pz, SLATE)
        b.fill(x-2, 35, z-2, x+2, 35, z+2, 'polished_deepslate')
        b.fill(x-1, 36, z-1, x+1, 36, z+1, 'deepslate_tile_slab[type=bottom]')
        b.set(x, 37, z, 'lightning_rod')
        chandelier(b, x, 28, z, reach=2)
        for px in (x-5, x+5):
            b.set(px, 22, z, 'dark_oak_stairs[facing=north]')
            b.set(px, 22, z+3, 'decorated_pot')


def doors(b, x, z, y, facing):
    for offset, hinge in ((-1, 'left'), (0, 'right')):
        px, pz = (x+offset, z) if facing == 'north' else (x, z-offset)
        for dy, half in ((0, 'lower'), (1, 'upper')):
            b.set(px, y+dy, pz, f'dark_oak_door[facing={facing},half={half},hinge={hinge}]')


def entrance(b):
    b.fill(-18, 0, 0, 18, 0, 7, PLINTH)
    b.fill(-10, 0, 0, 10, 0, 8, CREAM)
    for x in (-14, 14):
        pedestal(b, x, 1, 3)
    for x in (-10, -5, 5, 10):
        b.fill(x-1, 1, 0, x+1, 1, 2, PLINTH)
        column(b, x, 1, 2, 9)
    b.fill(-11, 11, 1, 11, 11, 2, CREAM)
    b.fill(-11, 11, 3, 11, 11, 8, CREAM)
    b.fill(-12, 12, 1, 12, 12, 8, IVORY)
    for row in range(5):
        half = 12-2*row
        b.fill(-half, 13+row, 3, half, 13+row, 6, PLINTH)
        b.fill(-half, 13+row, 2, -half+1, 13+row, 2, IVORY)
        b.fill(half-1, 13+row, 2, half, 13+row, 2, IVORY)
    b.fill(-3, 14, 2, 3, 14, 2, IVORY)
    b.set(0, 15, 2, 'chiseled_quartz_block')
    arch(b, 'x', 8, 0, 1, 3, 5)
    b.fill(-3, 1, 8, -2, 5, 8, WOOD)
    b.fill(1, 1, 8, 3, 5, 8, WOOD)
    b.fill(-1, 3, 8, 0, 5, 8, WOOD)
    b.fill(-1, 6, 8, 0, 7, 8, 'light_gray_stained_glass')
    doors(b, 0, 8, 1, 'north')
    b.sign(6, 4, 7, 'north', 'BAAL', 'IMPERIAL PALACE')
    b.set(6, 4, 8, PLINTH)
    for z in (10, 21):
        chandelier(b, 0, 20, z, reach=2)
    for z in range(10, 25):
        b.fill(-2, 1, z, 2, 1, z, 'red_carpet')
    for x in (-9, 9):
        for z in (11, 17):
            column(b, x, z, 1, 18)
            b.set(x-1 if x < 0 else x+1, 1, z+2, 'dark_oak_stairs[facing=north]')
    for x in range(-10, 11):
        b.set(x, 11, 20, IRON)
    b.route('Entrance', 0, 1, 5)
    b.route('Grand Reception Hall', 0, 1, 15)


def chandelier(b, x, ceiling, z, reach):
    b.fill(x, ceiling-2, z, x, ceiling, z, 'chain')
    b.set(x, ceiling-3, z, 'polished_blackstone_wall')
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        for arm in range(1, reach+1):
            b.set(x+dx*arm, ceiling-3, z+dz*arm, 'dark_oak_trapdoor[half=top]')
        b.lantern(x+dx*reach, ceiling-2, z+dz*reach)
    b.lantern(x, ceiling-4, z, hanging=True)


def pedestal(b, x, y, z):
    b.fill(x-1, y, z-1, x+1, y, z+1, PLINTH)
    b.set(x, y+1, z, 'chiseled_quartz_block')
    b.set(x, y+2, z, 'quartz_pillar')
    b.fill(x-1, y+3, z, x+1, y+3, z, 'smooth_quartz_stairs[facing=north]')
    b.set(x, y+3, z, IVORY)
    b.set(x, y+4, z, 'end_rod')


def courtyard(b):
    for x, z in COURT:
        b.set(x, 0, z, CREAM if abs(x) <= 2 or abs(z-40) <= 2 else PLINTH)
        b.clear(x, 1, z, x, 9, z)
        if abs(x) in (3, 27) or abs(z-40) in (3, 12):
            b.set(x, 0, z, TILE)
    for x, z in product((-16, 16), (32, 48)):
        b.fill(x-6, 0, z-3, x+6, 0, z+3, 'moss_block')
        for px, pz in rectangle(x-6, z-3, x+6, z+3):
            if abs(px-x) == 6 or abs(pz-z) == 3:
                b.set(px, 1, pz, 'azalea_leaves[persistent=true]')
        b.fill(x-4, 1, z, x+4, 1, z, 'flowering_azalea_leaves[persistent=true]')
        for px in (x-4, x+4):
            b.fill(px, 1, z, px, 4, z, 'flowering_azalea_leaves[persistent=true]')
            b.set(px, 2, z-2, 'rose_bush[half=upper]')
            b.set(px, 1, z-2, 'rose_bush[half=lower]')
    for x in (-25, 25):
        for z in (28, 52):
            pedestal(b, x, 1, z)
        for z in (37, 43):
            b.set(x, 1, z, 'polished_blackstone_wall')
            b.set(x, 2, z, 'polished_blackstone_wall')
            b.lantern(x, 3, z)
    for x in range(-6, 7):
        for dz in range(-6, 7):
            if abs(x)+abs(dz) <= 9:
                b.set(x, 0, 40+dz, 'prismarine' if (x+dz) % 3 else 'prismarine_bricks')
                b.set(x, 1, 40+dz, CREAM if max(abs(x), abs(dz)) == 6 or abs(x)+abs(dz) == 9 else 'water')
    b.fill(-1, 1, 39, 1, 3, 41, 'chiseled_quartz_block')
    b.fill(-2, 4, 39, 2, 4, 41, 'quartz_slab[type=top]')
    b.set(0, 5, 40, 'chiseled_quartz_block')
    b.set(0, 6, 40, 'end_rod')
    for x, z in ((-8, 40), (8, 40), (0, 32), (0, 48)):
        b.set(x, 0, z, 'sea_lantern')
    b.route('Grand Courtyard', 0, 1, 30)


def table(b, x1, z1, x2, z2, y):
    for x, z in rectangle(x1, z1, x2, z2):
        b.set(x, y, z, 'dark_oak_slab[type=top]')
        if x in (x1, x2) and z in (z1, z2):
            b.set(x, y-1, z, WOOD)
    for x in range(x1, x2+1, 2):
        b.set(x, y, z1-1, 'dark_oak_stairs[facing=north]')
        b.set(x, y, z2+1, 'dark_oak_stairs[facing=south]')


def partition(b, x1, z1, x2, z2, y):
    height = 9 if y == 1 else 10
    b.fill(x1, y, z1, x2, y+height-1, z2, 'white_terracotta')
    b.fill(x1, y, z1, x2, y, z2, PLINTH)
    b.fill(x1, y+height-1, z1, x2, y+height-1, z2, CREAM)


def room_entry(b, x, z, y, facing, label):
    if facing == 'north':
        b.fill(x-2, y+2, z, x+1, y+3, z, IVORY)
        sign_x, sign_z = x+2, z-1
    else:
        b.fill(x, y+2, z-1, x, y+3, z+2, IVORY)
        sign_x, sign_z = x-1, z+3
    doors(b, x, z, y, facing)
    words = label.split()
    split = len(words)//2
    b.sign(sign_x, y+2, sign_z, facing, ' '.join(words[:split]), ' '.join(words[split:]))


def wing_room(b, x1, x2, z1, z2, y, label, use):
    x, z = (x1+x2)//2, (z1+z2)//2
    b.fill(x1, y-1, z1, x2, y-1, z2, 'stripped_spruce_wood')
    b.fill(x1+1, y-1, z1+1, x2-1, y-1, z2-1, 'dark_oak_planks')
    for px, pz in rectangle(x1+2, z1+2, x2-2, z2-2):
        material = 'birch_planks' if (px//2+pz//2) % 2 else 'spruce_planks'
        b.set(px, y-1, pz, material)
    ceiling = 9 if y == 1 else 20
    chandelier(b, x, ceiling, z, reach=2)
    if x2-x1 >= 22:
        for offset in (-8, 8):
            chandelier(b, x+offset, ceiling, z, reach=2)
    if use in ('council', 'dining'):
        table(b, x1+3, z-1, x2-3, z+1, y)
        for px in range(x1+4, x2-2, 3):
            b.set(px, y+1, z, 'candle[candles=3,lit=true]')
        if use == 'council':
            b.set(x2-2, y, z, 'dark_oak_stairs[facing=east]')
    elif use in ('ballroom', 'ceremony'):
        for px in range(x1+3, x2-2):
            for pz in range(z1+2, z2-1):
                if abs(px-x)+abs(pz-z) in (3, 7):
                    b.set(px, y-1, pz, 'polished_diorite')
        if use == 'ceremony':
            b.fill(x-4, y, z2-2, x+4, y, z2, BURGUNDY)
            b.fill(x-3, y, z2-3, x+3, y, z2-3, 'smooth_quartz_stairs[facing=south]')
            b.set(x, y+1, z2-1, 'lectern[facing=north]')
            for px in (x-3, x+3):
                pedestal(b, px, y+1, z2-1)
        for px in (x1+1, x2-1):
            for pz in range(z1+3, z2-2, 2):
                b.set(px, y, pz, f'dark_oak_stairs[facing={"west" if px == x1+1 else "east"}]')
    elif use in ('library', 'offices'):
        for px in range(x1+2, x2-1):
            if use == 'library' or px % 3:
                b.fill(px, y, z2-1, px, y+(3 if use == 'library' else 1), z2-1,
                       'bookshelf' if use == 'library' else 'barrel[facing=north]')
        for px in range(x1+3, x2-3, 6):
            table(b, px, z, px+2, z, y)
            b.set(px+1, y+1, z, 'lantern')
            if use == 'library':
                b.set(px, y+1, z, 'flower_pot')
    elif use in ('guest', 'servant'):
        for px in range(x1+2, x2-1, 4):
            color = 'red' if use == 'guest' else 'brown'
            b.set(px, y, z2-1, f'{color}_bed[facing=south,part=head]')
            b.set(px, y, z2-2, f'{color}_bed[facing=south,part=foot]')
            b.set(px+1, y, z2-1, 'barrel[facing=up]')
            b.lantern(px+1, y+1, z2-1)
        b.fill(x1+2, y, z, x2-2, y, z, 'red_carpet' if use == 'guest' else 'brown_carpet')
    else:
        for px in range(x1+2, x2-1, 2):
            b.set(px, y, z2-1, 'smithing_table' if use == 'maintenance' and px % 3 else 'barrel[facing=north]')
            b.set(px, y, z1+1, 'dark_oak_stairs[facing=north]')
        if use == 'guard':
            for px in (x1+2, x2-2):
                b.entity(px+.5, y, z+.5, 'minecraft:armor_stand', ShowArms=True, NoGravity=True)
    b.route(label, x, y, z1)


def rooms(b):
    # The rooms open onto the upper and lower cloisters, with the reception hall on axis.
    for y in (1, 11):
        for x in (-32, -11, 11, 32):
            partition(b, x, 9, x, 20, y)
        for low, high in ((-48, -33), (-31, -12), (12, 31), (33, 48)):
            partition(b, low, 20, high, 20, y)
        front = (
            (('West Guard Room', 'guard'), ('Chancery Offices', 'offices'),
             ('Records Offices', 'offices'), ('East Guard Room', 'guard')) if y == 1 else
            (('West Guest Suite', 'guest'), ('Royal Library', 'library'),
             ('Private Dining Hall', 'dining'), ('East Guest Suite', 'guest'))
        )
        for (low, high), (label, use) in zip(((-47, -33), (-31, -12), (12, 31), (33, 47)), front):
            wing_room(b, low, high, 9, 19, y, label, use)
            room_entry(b, (low+high)//2+1, 20, y, 'north', label)

        partition(b, -48, 60, 48, 60, y)
        dividers = (-33, -12, 12, 33) if y == 1 else (-33, -20, 20, 33)
        for x in dividers:
            partition(b, x, 60, x, 71, y)
        back = (
            (('Servants Quarters West', 'servant'), ('Imperial Archives', 'library'),
             ('Ceremonial Chamber', 'ceremony'), ('Administrative Offices', 'offices'),
             ('Servants Quarters East', 'servant')) if y == 1 else
            (('West Guest Rooms', 'guest'), ('Royal Council Chamber', 'council'),
             ('Ballroom', 'ballroom'), ('State Dining Room', 'dining'),
             ('East Guest Rooms', 'guest'))
        )
        bounds = (-49, *dividers, 49)
        for low, high, (label, use) in zip(bounds, bounds[1:], back):
            wing_room(b, low+1, high-1, 61, 71, y, label, use)
            room_entry(b, (low+high)//2+1, 60, y, 'north', label)

        for side, name in ((-1, 'West'), (1, 'East')):
            outer, inner = sorted((side*46, side*37))
            for z in (23, 45, 57):
                partition(b, outer, z, inner, z, y)
            partition(b, side*36, 24, side*36, 56, y)
            arch(b, 'z', side*36, 39, y, 2, 3)
            label, use = (('Maintenance', 'maintenance') if side < 0 else ('Palace Stores', 'storage')) if y == 1 else (
                ('Clerks Offices', 'offices') if side < 0 else ('Household Stores', 'storage'))
            wing_room(b, outer, inner, 46, 56, y, label, use)
            if side > 0:
                room_entry(b, 36, 50, y, 'west', label)
            else:
                doors(b, -36, 50, y, 'west')
                b.sign(-35, y+2, 53, 'east', label)
            b.route(f'{name} Stair Gallery {y}', side*34, y, 39)


def stairs(b, columns, y, start, count):
    x1, x2 = sorted(columns)
    for step in range(count):
        z = start+step
        if step:
            b.fill(x1, y, z, x2, y+step-1, z, PLINTH)
        b.clear(x1, y+step+1, z, x2, y+step+3, z)
        b.fill(x1, y+step, z, x2, y+step, z, 'smooth_sandstone_stairs[facing=south]')
        for x in (x1-1, x2+1):
            b.fill(x, y, z, x, y+step, z, CREAM)
            b.set(x, y+step+1, z, IRON)


def circulation(b):
    for side in (-1, 1):
        x1, x2 = sorted((side*38, side*41))
        b.clear(x1, 10, 29, x2, 10, 37)
        stairs(b, (x1, x2), 1, 28, 10)
        for y in (1, 11):
            # Leave a clear aisle along the outer windows and an approach at each end.
            b.clear(side*42, y, 24, side*46, y+2, 44)
            chandelier(b, side*44, 9 if y == 1 else 20, 38, reach=1)
        for z in (14, 66):
            start = z-4 if z == 14 else z-6
            x1, x2 = sorted((side*43, side*45))
            # Bypass the front and rear room partitions along the stair flight.
            b.clear(x1, 21, start+1, x2, 21, start+10)
            stairs(b, (x1, x2), 11, start, 11)
            for x in range(x1, x2+1):
                b.set(x, 22, start, IRON)
            b.route(f'Pavilion {side} {z}', side*41, 22, z)


def stocked_barrel(b, x, z, facing, item):
    b.set(x, 1, z, f'barrel[facing={facing}]')
    b.block_entities[x, 1, z] = {
        'id': 'minecraft:barrel', 'Items': [{'Slot': 0, 'id': f'minecraft:{item}', 'count': 24}],
    }


def workshops(b):
    posts = []
    for side, name in ((-1, 'Palace Mint'), (1, 'Engineering Dispatch')):
        left, right = sorted((side*55, side*75))
        plan = rectangle(left, 24, right, 56)
        b.fill(left, 0, 24, right, 0, 56, TILE)
        b.clear(left, 1, 24, right, 12, 56)
        for x, z in plan:
            if edge(plan, x, z):
                b.fill(x, 1, z, x, 10, z, OCHRE)
                b.set(x, 1, z, PLINTH)
            rise = min(4, min(x-left, right-x, z-24, 56-z)//2)
            b.fill(x, 11, z, x, 11+rise, z, SLATE)
        cornice(b, plan, 10)
        for face in (24, 56):
            for x in (side*60, side*65, side*70):
                window(b, 'x', face, x, 3, False)
        for face in (left, right):
            for z in (28, 35, 40, 45, 52):
                if face == side*55 and z in (35, 40, 45):
                    continue
                window(b, 'z', face, z, 3, False)
        for z in (27, 34, 46, 53):
            for x in (left, right):
                column(b, x, z, 1, 8)
            for x in (left+5, right-5):
                chandelier(b, x, 10, z, reach=1)

        # Paved passages link the workshops to the courtyard galleries.
        b.fill(side*47, 0, 37, side*55, 0, 43, PLINTH)
        b.fill(side*47, 0, 39, side*55, 0, 41, CREAM)
        arch(b, 'z', side*55, 40, 1, 2, 4)
        arch(b, 'z', side*47, 40, 1, 2, 4)
        b.set(side*55, 3, 44, PLINTH)
        b.sign(side*54, 3, 44, 'west' if side > 0 else 'east', *name.split())
        b.route(name, side*56, 1, 40)

    for z in (30, 40, 50):
        # A hand crank drives a press mounted two blocks above its depot.
        b.furniture(-71, 3, z, 'create:hand_crank[facing=west]', 'polished_blackstone_wall')
        for x in range(-70, -67):
            b.furniture(x, 3, z, 'create:shaft[axis=x]', 'chain[axis=x]')
        b.furniture(-67, 3, z, 'create:mechanical_press[facing=east]', 'polished_andesite')
        b.furniture(-67, 1, z, 'create:depot', 'smithing_table')
        stocked_barrel(b, -67, z-2, 'south', 'copper_ingot')
        b.set(-67, 1, z+2, 'barrel[facing=south]')
        for x in (-70, -68):
            b.furniture(x, 1, z, 'create:andesite_casing', 'cut_copper')
        b.furniture(-69, 1, z-1, 'create:copper_casing', 'cut_copper')
        posts.extend((((-72, 1, z+1), 'press_operator'), ((-65, 1, z+1), 'press_feeder')))

        # Native IE conveyors deliver supplies into the connected receiving crate.
        stocked_barrel(b, 58, z, 'east', 'iron_ingot')
        for x in range(60, 67):
            b.furniture(x, 1, z, 'immersiveengineering:conveyor_basic[facing=east]', 'polished_blackstone_slab')
            b.furniture(x, 0, z, 'immersiveengineering:steel_scaffolding_standard', 'polished_andesite')
        b.furniture(67, 1, z, 'immersiveengineering:crate', 'barrel')
        b.furniture(69, 1, z-2, 'immersiveengineering:steel_scaffolding_standard', 'polished_andesite')
        b.furniture(70, 1, z-2, 'immersiveengineering:metal_barrel', 'barrel')
        b.furniture(71, 1, z-2, 'immersiveengineering:treated_wood_horizontal', 'dark_oak_planks')
        posts.append(((59, 1, z+1), 'dispatcher'))

    # Residents start in small groups throughout the campus so the entrances stay clear.
    courtyard_posts = [(x, 1, z) for x, z in (
        (-11, 5), (11, 6), (-4, 5), (3, 5), (-6, 28), (7, 28), (-9, 40), (10, 40),
        (-24, 39), (25, 41), (-24, 46), (23, 51), (-9, 52), (7, 51), (-6, 21), (6, 22),
        (-17, 23), (17, 21), (-30, 23), (31, 56), (-13, 57), (14, 58),
        (-34, 37), (33, 33), (-52, 38), (51, 42),
    )]
    upstairs = [(x, 11, z) for x, z in (
        (-23, 22), (24, 23), (-34, 29), (34, 31), (-33, 47), (34, 48),
        (-25, 57), (0, 57), (25, 57), (-5, 67), (6, 68),
    )]
    workshops_posts = [(x, 1, z) for x, z in (
        (-58, 35), (-60, 46), (-73, 45), (-63, 36), (57, 45), (62, 37), (70, 44), (72, 49),
    )]
    posts.extend((pos, 'citizen') for pos in courtyard_posts + upstairs + workshops_posts)
    populate_baal_citizens(b, posts)


def build(b):
    courtyard(b)
    shell(b)
    roof(b)
    galleries(b)
    entrance(b)
    rooms(b)
    circulation(b)
    workshops(b)
