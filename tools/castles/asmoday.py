"""Asmoday's fortified hall, informed by French High Gothic cathedrals."""

from math import atan2, cos, hypot, pi, sin, sqrt


BASE = 'deepslate_bricks'
DARK = 'polished_blackstone_bricks'
FRAME = 'tuff_bricks'
RIB = 'polished_tuff'
ROOF = 'deepslate_tiles'
ROOF = 'polished_blackstone'
CARVED_TRIM = 'chiseled_polished_blackstone'
GLASS = ('purple_stained_glass', 'magenta_stained_glass', 'purple_stained_glass',
         'gray_stained_glass')


def masonry(b, x1, y1, z1, x2, y2, z2, block=BASE):
    b.fill(x1, y1, z1, x2, y2, z2, block)
    if block != BASE:
        return
    for y in range(y1, y2 + 1):
        for z in range(z1, z2 + 1):
            for x in range(x1, x2 + 1):
                grain = (x * 31 + y * 17 + z * 51 + (y ^ z) * 11) % 53
                if grain < 2:
                    b.set(x, y, z, 'cracked_deepslate_bricks')
                elif grain == 7:
                    b.set(x, y, z, 'polished_deepslate')


def point_width(y, spring, rise, radius):
    t = max(0, y - spring) / rise
    return round(radius * (sqrt(max(0, 4 - 3 * t * t)) - 1)) if t <= 1 else -1


def arch(b, axis, center, plane, sill, spring, rise, radius, material='air', trim=FRAME, depth=1):
    """A two-centered pointed arch cut through one or more wall courses."""
    for y in range(sill, spring + rise + 3):
        opening = point_width(y, spring, rise, radius)
        outline = point_width(y, spring + 1, rise + 1, radius + 1)
        for offset in range(-outline, outline + 1):
            for layer in range(depth):
                u, v = center + offset, plane + layer
                x, z = (u, v) if axis == 'z' else (v, u)
                block = material if abs(offset) <= opening else trim
                if material == 'glass' and abs(offset) <= opening:
                    block = RIB if offset == 0 and y < spring + rise - 1 else GLASS[
                        (abs(offset) + (y - sill) // 4) % len(GLASS)]
                b.set(x, y, z, block)


def rose(b, axis, center, plane, height, radius):
    for dy in range(-radius - 1, radius + 2):
        for du in range(-radius - 1, radius + 2):
            distance = hypot(du, dy)
            if distance > radius + 1.1:
                continue
            angle = atan2(dy, du)
            if distance > radius - 0.7 or (distance > 2.5 and abs(sin(4 * angle)) < 0.23):
                material = RIB
            elif distance < 1.65:
                material = 'light_gray_stained_glass'
            else:
                material = GLASS[(round(angle * 4 / pi) + (distance < radius * 0.58)) % len(GLASS)]
            u = center + du
            x, z = (u, plane) if axis == 'z' else (plane, u)
            b.set(x, height + dy, z, material)


def column(b, x, z, bottom, top):
    b.fill(x - 1, bottom, z - 1, x + 1, bottom, z + 1, DARK)
    b.fill(x, bottom + 1, z, x, top - 1, z, RIB)
    b.fill(x - 1, top, z - 1, x + 1, top, z + 1, FRAME)


def pinnacle(b, x, y, z, height):
    b.fill(x - 1, y, z - 1, x + 1, y, z + 1, FRAME)
    b.fill(x, y + 1, z, x, y + height - 2, z, DARK)
    b.set(x, y + height - 1, z, ROOF)
    b.set(x, y + height, z, 'lightning_rod')


def waxing(y, x, z):
    return ROOF if (x + 2 * z + y) % 6 else 'polished_deepslate'


def spire(b, x, z, start, sizes):
    for step, radius in enumerate(sizes):
        y = start + step
        for dx in range(-radius, radius + 1):
            for dz in range(-radius, radius + 1):
                if abs(dx) + abs(dz) <= radius + (radius + 1) // 2:
                    ridge = dx == 0 or dz == 0 or abs(dx) + abs(dz) == radius + (radius + 1) // 2
                    b.set(x + dx, y, z + dz, waxing(y, dx, dz) if ridge else ROOF)
    b.set(x, start + len(sizes), z, CARVED_TRIM)
    b.set(x, start + len(sizes) + 1, z, 'lightning_rod')


def parapet(b, x1, x2, y, z1, z2):
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if x in (x1, x2) or z in (z1, z2):
                b.set(x, y, z, RIB)
                if (x + z) % 3 != 0:
                    b.set(x, y + 1, z, FRAME)


def forecourt(b):
    b.fill(-31, -6, 0, 31, -1, 56, 'cobbled_deepslate')
    b.fill(-25, 0, 0, 25, 0, 56, 'polished_deepslate')
    b.clear(-23, 1, 0, 23, 9, 12)
    b.fill(-5, 0, 0, 5, 0, 15, FRAME)
    for x in (-7, 7):
        b.fill(x, 0, 0, x, 0, 12, CARVED_TRIM)
    for side in (-1, 1):
        for x in (7, 23):
            masonry(b, side * x - 2, 1, 3, side * x + 2, 8, 7)
            parapet(b, side * x - 2, side * x + 2, 8, 3, 7)
            pinnacle(b, side * x, 10, 5, 4)
        masonry(b, min(side * 9, side * 22), 1, 5, max(side * 9, side * 22), 5, 5)
        for x in (10, 14, 18, 22):
            b.fill(side * x, 6, 5, side * x, 7, 5, FRAME)
        b.fill(min(side * 10, side * 20), 0, 8, max(side * 10, side * 20), 0, 10, 'gray_concrete')
        for x in (11, 15, 19):
            b.set(side * x, 1, 9, 'potted_allium')
        b.lantern(side * 6, 2, 8)
        b.set(side * 6, 1, 8, 'tuff_brick_wall')
    b.sign(-7, 3, 2, 'north', 'Asmoday', 'Cathedral Keep')


def tower(b, center, height):
    left, right = center - 7, center + 7
    b.clear(left + 1, 1, 13, right - 1, height, 26)
    for x in (left, right):
        masonry(b, x, 1, 12, x, height, 27)
    for z in (12, 27):
        masonry(b, left, 1, z, right, height, z)
    for y in (9, 16, 25, 32, height):
        parapet(b, left - 1, right + 1, y, 11, 28)
    for x in (left + 1, right - 1):
        b.fill(x, 2, 11, x, height - 1, 11, FRAME)
        b.fill(x, 2, 28, x, height - 1, 28, FRAME)
        pinnacle(b, x, height + 1, 12, 8)
        pinnacle(b, x, height + 1, 27, 8)
    for z in (12, 27):
        arch(b, 'z', center, z, 1, 5, 5, 3)
        arch(b, 'z', center, z, 12, 16, 5, 3, 'glass')
        arch(b, 'z', center, z, 23, 27, 4, 2, 'glass')
        arch(b, 'z', center, z, 34, height - 7, 5, 4, 'air')
        for x in range(center - 4, center + 5):
            b.set(x, 34, z, 'polished_blackstone_brick_wall')
    for x in (left, right):
        arch(b, 'x', 20, x, 12, 16, 5, 3, 'glass')
        arch(b, 'x', 20, x, 23, 27, 4, 2, 'glass')
        arch(b, 'x', 20, x, 34, height - 7, 5, 4, 'air')
        for z in range(16, 25):
            b.set(x, 34, z, 'polished_blackstone_brick_wall')
    inner = right if center < 0 else left
    arch(b, 'x', 20, inner, 1, 5, 4, 3)
    b.clear(inner, 17, 19, inner, 20, 23)

    # Two switchbacks reach the choir gallery and the working belfry.
    for level in (0, 16):
        for i in range(8):
            b.fill(center - 4, level + i + 1, 15 + i, center - 2, level + i + 1, 15 + i,
                   'polished_blackstone_brick_stairs[facing=south]')
            b.fill(center + 1, level + i + 9, 22 - i, center + 3, level + i + 9, 22 - i,
                   'polished_blackstone_brick_stairs[facing=north]')
        b.fill(center - 4, level + 8, 23, center + 3, level + 8, 25, DARK)
        b.fill(left + 1, level + 16, 13, right - 1, level + 16, 14, DARK)
        b.lantern(center, level + 9, 24)
    gallery_edge = center + 5 if center < 0 else center - 5
    b.fill(gallery_edge - 1, 16, 14, gallery_edge + 1, 16, 23, DARK)
    b.fill(min(gallery_edge, inner), 16, 18, max(gallery_edge, inner), 16, 23, DARK)
    b.fill(left + 2, 32, 17, center, 32, 26, DARK)
    b.fill(center - 2, 37, 18, center + 2, 37, 22, 'dark_oak_log[axis=x]')
    b.set(center, 36, 20, 'bell[attachment=ceiling,facing=north]')
    b.lantern(center - 3, 33, 20)
    b.loot(center - 3, 33, 24, 'north', 'minecraft:chests/village/village_mason', block='barrel')
    b.fill(left, height, 12, right, height, 27, ROOF)
    spire(b, center, 20, height + 1, (6, 5, 5, 4, 4, 3, 3, 2, 2, 1, 1, 0))


def width_at(z):
    if z <= 67:
        return 13
    if z <= 72:
        return 80 - z
    return 7 - (z - 73) * 2 // 3


def nave(b):
    b.clear(-12, 1, 13, 12, 30, 67)
    for z in range(13, 77):
        width = width_at(z)
        b.fill(-width, 0, z, width, 0, z, 'polished_deepslate')
        if z > 67:
            b.clear(-width + 1, 1, z, width - 1, 28, z)
        if z >= 61:
            edge = width_at(z + 1) + 1 if z < 76 else 0
            for x in range(edge, width + 1):
                masonry(b, -x, 1, z, -x, 30, z)
                masonry(b, x, 1, z, x, 30, z)
    masonry(b, -10, 1, 13, 10, 31, 13)
    arch(b, 'z', 0, 13, 1, 6, 7, 5)
    for z in (12, 11):
        radius = 6 + (12 - z)
        for y in range(1, 16):
            span = point_width(y, 7, 8, radius)
            for x in (-span, span):
                b.set(x, y, z, FRAME if z == 12 else RIB)
    rose(b, 'z', 0, 13, 22, 6)
    for x in (-9, 9):
        pinnacle(b, x, 30, 13, 9)
        b.fill(x, 18, 12, x, 30, 12, FRAME)
    for side in (-1, 1):
        x = side * 13
        masonry(b, x, 13, 27, x, 30, 67)
        b.fill(x, 14, 27, x, 14, 67, RIB)
        for z in (27, 38, 53, 62, 67):
            column(b, side * 12, z, 1, 13)
            b.fill(x, 1, z, x, 16, z, FRAME)
        for z in (32, 57):
            arch(b, 'x', z, x, 16, 23, 5, 3, 'glass')
        for z in (32, 57, 64):
            arch(b, 'x', z, x, 1, 9, 5, 4)
        b.fill(x, 29, 27, x, 29, 68, FRAME)

    # Choir loft above the portals, reachable from both tower staircases.
    b.fill(-10, 16, 15, 10, 16, 23, 'dark_oak_planks')
    for x in range(-10, 11):
        b.set(x, 17, 23, 'dark_oak_fence[east=true,west=true]')
    for x in (-7, 7):
        b.set(x, 17, 17, 'lectern[facing=south]')
        b.lantern(x, 17, 21)
    for x in range(-2, 3):
        b.set(x, 17, 16, 'note_block')

    # Ribbed vaults read from below while the pitched roof protects them from above.
    for z1, z2 in ((24, 31), (32, 39), (40, 52), (53, 61), (62, 67), (68, 76)):
        midpoint = (z1 + z2) / 2
        reach = max(1, (z2 - z1) / 2)
        for z in range(z1, z2 + 1):
            width = width_at(z) - 1
            dz = abs(z - midpoint) / reach
            for x in range(-width, width + 1):
                dx = abs(x) / width
                height = 18 + round(11 * max(1 - dx * dx, 1 - dz * dz))
                rib = z in (z1, z2) or abs(dx - dz) < 0.12 or x == 0
                b.set(x, height, z, RIB if rib else FRAME)
                if rib and height > 20:
                    b.set(x, height - 1, z, 'chiseled_tuff' if x == 0 else RIB)
        z = round(midpoint)
        b.fill(0, 22, z, 0, 27, z, 'chain')
        b.lantern(0, 21, z, hanging=True)
    for z in range(13, 78):
        width = min(14, width_at(min(z, 76)) + 1)
        for x in range(-width, width + 1):
            if abs(x) >= 11 and z < 27:
                continue
            pitch = max(abs(x), (z - 63) * 0.84)
            y = 31 + max(0, 14 - round(pitch))
            material = waxing(y, x, z) if x == 0 or z in (13, 77) else ROOF
            b.set(x, y, z, material)
            if x == 0 or abs(x) == width:
                b.set(x, y - 1, z, FRAME)
    # The roof section grows from a true crossing, not a second isolated tower.
    b.fill(-6, 43, 40, 6, 47, 52, DARK)
    for x in (-5, 0, 5):
        b.fill(x, 45, 40, x, 47, 40, ROOF)
        b.fill(x, 45, 52, x, 47, 52, ROOF)
    spire(b, 0, 46, 48, (7, 6, 6, 5, 5, 5, 4, 4, 4, 3, 3, 3, 2, 2, 2, 1, 1, 1, 0))
    for x in (-6, 6):
        for z in (40, 52):
            pinnacle(b, x, 46, z, 8)


def aisles(b):
    for side in (-1, 1):
        for z1, z2 in ((28, 39), (53, 64)):
            lower, upper = sorted((side * 14, side * 22))
            b.fill(lower, -5, z1, upper, -1, z2, 'cobbled_deepslate')
            b.fill(lower, 0, z1, upper, 0, z2, FRAME)
            b.clear(lower, 1, z1, upper, 13, z2)
            masonry(b, side * 22, 1, z1, side * 22, 13, z2)
            for z in (z1, z2):
                masonry(b, lower, 1, z, upper, 13, z)
                arch(b, 'z', side * 18, z, 1, 3, 3, 2)
            arch(b, 'x', (z1 + z2) // 2, side * 22, 3, 7, 4, 3, 'glass')
            for x in range(lower, upper + 1):
                y = 13 + (22 - abs(x)) // 2
                b.fill(x, y, z1, x, y, z2, ROOF if abs(x) < 22 else ROOF)
            for z in (z1, z2):
                # Detach the flyers from the aisle roofs to expose the gap below them.
                pier = side * 27
                masonry(b, pier - 1, 0, z - 1, pier + 1, 16, z + 1)
                b.fill(pier, 1, z - 2, pier, 16, z - 2, FRAME)
                for i in range(15):
                    x = side * (27 - i)
                    y = 17 + round(11 * (i / 14) ** 0.68)
                    b.fill(x, y - 2, z - 1, x, y, z + 1, FRAME)
                    b.set(x, y + 1, z, RIB)
                pinnacle(b, pier, 19, z, 7)


def transepts(b):
    for side in (-1, 1):
        lower, upper = sorted((side * 12, side * 30))
        b.fill(lower, 0, 39, upper, 0, 53, 'polished_deepslate')
        b.clear(lower, 1, 40, upper, 24, 52)
        for z in (39, 53):
            wall_lower, wall_upper = sorted((side * 14, side * 30))
            masonry(b, wall_lower, 1, z, wall_upper, 26, z)
            arch(b, 'z', side * 18, z, 1, 4, 4, 2)
            arch(b, 'z', side * 25, z, 14, 19, 5, 3, 'glass')
        x = side * 30
        masonry(b, x, 1, 39, x, 25, 53)
        arch(b, 'x', 46, x, 4, 10, 5, 4, 'glass')
        rose(b, 'x', 46, x, 21, 4)
        for z in (39, 53):
            b.fill(x, 1, z, x, 28, z, RIB)
            pinnacle(b, x, 29, z, 8)
        for z in range(38, 55):
            pitch = 8 - abs(z - 46)
            roof_y = 27 + pitch
            for x in range(wall_lower, wall_upper + 1):
                b.set(x, roof_y, z, waxing(roof_y, x, z) if z == 46 else ROOF)
                if x == side * 30:
                    b.fill(x, 26, z, x, roof_y - 1, z, FRAME)
                if x % 5 == 0 or z == 46:
                    b.set(x, 23 + pitch // 2, z, RIB)
        b.fill(side * 23, 19, 46, side * 23, 26, 46, 'chain')
        b.lantern(side * 23, 18, 46, hanging=True)


def crypt(b):
    masonry(b, -12, -10, 60, 12, 0, 73, DARK)
    b.clear(-11, -8, 62, 11, -1, 72)
    b.fill(-11, -9, 62, 11, -9, 72, FRAME)
    for x in (-4, 4):
        for z in (64, 70):
            column(b, x, z, -8, -1)
            b.lantern(x - 1, -2, z, hanging=True, soul=True)
    for i in range(9):
        z, y = 58 + i, -i
        b.clear(-3, y + 1, z, -1, 3, z)
        b.fill(-3, y, z, -1, y, z, 'polished_blackstone_brick_stairs[facing=north]')
    b.fill(-4, 1, 58, -4, 1, 65, 'polished_blackstone_brick_wall')
    b.fill(0, 1, 58, 0, 1, 65, 'polished_blackstone_brick_wall')
    for x in (-8, 2, 8):
        b.fill(x - 1, -8, 68, x + 1, -8, 71, 'chiseled_deepslate')
        b.fill(x, -7, 68, x, -7, 70, 'polished_blackstone_brick_slab')
        b.set(x, -7, 71, 'soul_lantern')
    b.loot(-8, -8, 66, 'east', 'kingsrequiem:chests/asmoday_castle')
    b.sign(-4, 2, 59, 'east', 'Royal Crypt')


def bench(b, x, z, width, facing):
    b.fill(x, 1, z, x + width - 1, 1, z, f'dark_oak_stairs[facing={facing}]')


def chandelier(b, x, z, y):
    b.set(x, y, z, 'dark_oak_fence[north=true,south=true,east=true,west=true]')
    for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        b.set(x + dx, y, z + dz, 'dark_oak_slab[type=top]')
        b.set(x + dx, y + 1, z + dz, 'candle[candles=3,lit=true]')


def furnishings(b):
    # Royal approach and great hall.
    for z in range(14, 68):
        for x in range(-2, 3):
            if b.get(x, 1, z) == 'air' and (x > 0 or not 58 <= z <= 65):
                b.set(x, 1, z, 'purple_carpet')
    for x in (-7, 7):
        b.fill(x, 1, 26, x, 1, 36, 'dark_oak_planks')
        for z in (27, 31, 35):
            b.set(x, 2, z, 'candle[candles=3,lit=true]')
            b.set(x, 2, z + 1, 'flower_pot')
        for z in range(27, 36):
            for dx, face in ((-1, 'east'), (1, 'west')):
                b.furniture(x + dx, 1, z, f'handcrafted:dark_oak_chair[color=purple,facing={face}]',
                            f'dark_oak_stairs[facing={face}]')
    for z in (28, 36, 45, 56):
        chandelier(b, 0, z, 18)
        b.fill(0, 19, z, 0, 27, z, 'chain')
    for z in (27, 38, 53, 62):
        for side in (-1, 1):
            b.set(side * 11, 8, z, f'purple_wall_banner[facing={"east" if side < 0 else "west"}]')
            b.set(side * 10, 1, z, 'chiseled_tuff')
            b.lantern(side * 10, 2, z)

    # Archive and enchanting station to the west, forge and stores opposite.
    b.sign(-13, 3, 30, 'east', 'Royal Archive')
    b.sign(13, 3, 30, 'west', 'Armory')
    for z in (29, 30, 37, 38):
        b.fill(-21, 1, z, -21, 4, z, 'bookshelf')
    b.fill(-21, 1, 31, -21, 2, 36, 'bookshelf')
    b.fill(-20, 1, 35, -18, 2, 35, 'bookshelf')
    b.set(-19, 1, 33, 'enchanting_table')
    b.set(-17, 1, 30, 'lectern[facing=south]')
    b.furniture(-20, 1, 32, 'handcrafted:dark_oak_desk[color=gray,facing=east]', 'dark_oak_planks')
    b.furniture(-21, 3, 34, 'handcrafted:dark_oak_shelf[facing=east,shape=single,type=3]',
                'dark_oak_slab[type=top]')
    b.loot(-19, 1, 29, 'south', 'minecraft:chests/stronghold_library')
    b.lantern(-18, 3, 35)
    for block, z in (('anvil[facing=north]', 31), ('smithing_table', 33),
                     ('blast_furnace[facing=west]', 35), ('grindstone[facing=west]', 37)):
        b.set(21, 1, z, block)
    b.loot(20, 1, 29, 'west', 'minecraft:chests/village/village_weaponsmith', block='barrel')
    b.set(21, 2, 35, 'soul_lantern')
    b.set(21, 3, 30, 'purple_wall_banner[facing=west]')

    # Crossing chapels and living quarters.
    b.fill(-28, 1, 43, -27, 1, 49, CARVED_TRIM)
    b.fill(-28, 2, 44, -28, 2, 48, 'polished_tuff_slab')
    b.loot(-27, 2, 46, 'east', 'kingsrequiem:chests/asmoday_castle')
    for z in (42, 50):
        b.set(-28, 1, z, 'chiseled_tuff')
        b.set(-28, 2, z, 'purple_candle[candles=4,lit=true]')
    for z in (44, 48):
        bench(b, -23, z, 4, 'east')
    b.set(-26, 1, 48, 'lectern[facing=east]')
    b.sign(-29, 3, 48, 'east', 'Spear Reliquary')

    b.fill(26, 1, 42, 28, 1, 50, FRAME)
    b.fill(28, 2, 44, 28, 2, 48, 'polished_tuff_slab')
    b.set(28, 3, 46, 'amethyst_block')
    for z in (44, 48):
        b.set(28, 3, z, 'purple_candle[candles=4,lit=true]')
        for x in (18, 22):
            b.furniture(x, 1, z, 'handcrafted:dark_oak_bench[color=purple,facing=west]',
                        'dark_oak_stairs[facing=west]')
    b.set(26, 1, 46, 'lectern[facing=west]')
    b.sign(29, 3, 44, 'west', 'Votive Chapel')

    for x in (-21, -18):
        b.set(x, 1, 56, 'gray_bed[facing=north,part=head]')
        b.set(x, 1, 57, 'gray_bed[facing=north,part=foot]')
    b.set(-20, 1, 60, 'crafting_table')
    b.loot(-21, 1, 62, 'east', 'minecraft:chests/village/village_plains_house', block='barrel')
    b.lantern(-20, 2, 60)
    b.sign(-13, 3, 55, 'east', 'Watch Quarters')

    for block, z in (('smoker[facing=west]', 55), ('cauldron', 56),
                     ('crafting_table', 59), ('barrel[facing=west]', 60)):
        b.set(21, 1, z, block)
    b.loot(21, 1, 62, 'west', 'minecraft:chests/village/village_butcher', block='barrel')
    b.lantern(21, 2, 59)
    b.sign(13, 3, 55, 'west', 'Scullery')

    # A raised throne backed by a three-lancet apse.
    arch(b, 'z', 0, 76, 7, 21, 7, 2, 'glass')
    for x in (-7, 7):
        z = max(z for z in range(67, 77) if width_at(z) >= abs(x))
        arch(b, 'z', x, z, 8, 18, 6, 2, 'glass')
        column(b, x, 69, 1, 7)
        b.set(x, 8, 69, 'purple_candle[candles=4,lit=true]')
    for x in range(-5, 6):
        b.set(x, 1, 68, 'tuff_brick_stairs[facing=south]')
        b.set(x, 2, 69, 'tuff_brick_stairs[facing=south]')
    b.fill(-5, 1, 69, 5, 2, 72, FRAME)
    for x in range(-5, 6):
        b.set(x, 2, 69, 'tuff_brick_stairs[facing=south]')
    b.fill(-2, 3, 70, 2, 3, 72, DARK)
    b.set(0, 4, 72, 'polished_blackstone_brick_stairs[facing=south]')
    b.fill(-1, 4, 73, 1, 8, 73, DARK)
    b.fill(0, 5, 72, 0, 8, 72, CARVED_TRIM)
    b.set(0, 9, 73, 'chiseled_tuff')
    for x in (-3, 3):
        b.set(x, 3, 72, 'amethyst_block')
        b.set(x, 4, 72, 'purple_candle[candles=4,lit=true]')
    b.set(-1, 4, 71, DARK)
    b.set(1, 4, 71, DARK)
    b.sign(0, 7, 71, 'north', 'The Spear Throne')


def build(b):
    forecourt(b)
    nave(b)
    aisles(b)
    transepts(b)
    tower(b, -18, 46)
    tower(b, 18, 42)
    crypt(b)
    furnishings(b)
    b.route('Entrance', 0, 1, 0)
    b.route('Great Hall', 0, 1, 32)
    b.route('Royal Archive', -18, 1, 33)
    b.route('Armory', 18, 1, 33)
    b.route('Spear Reliquary', -26, 1, 46)
    b.route('Votive Chapel', 23, 1, 46)
    b.route('Watch Quarters', -18, 1, 59)
    b.route('Scullery', 18, 1, 59)
    b.route('Spear Throne', -4, 3, 71)
    b.route('Royal Crypt', -7, -8, 66)
    b.route('Choir Loft', 0, 17, 21)
    b.route('West Belfry', -16, 33, 14)
    b.route('East Belfry', 20, 33, 14)
