"""A palace built around doors, stairways, and a royal dance floor."""

from math import atan2, pi


GREEN = "green_concrete"
STONE = "red_nether_bricks"
RED = "red_concrete"
TERRACOTTA = "red_terracotta"
PATINA = "waxed_oxidized_cut_copper"
INK = "polished_blackstone_bricks"
GLASS = "lime_stained_glass"
GLOW = "ochre_froglight"
LOOT = "kingsrequiem:chests/beleth_castle"


def oval(x, z, rx, rz):
    return {
        (x + dx, z + dz)
        for dz in range(-rz, rz + 1)
        for dx in range(-rx, rx + 1)
        if dx * dx * rz * rz + dz * dz * rx * rx <= rx * rx * rz * rz
    }


def lozenge(x, z, rx, rz):
    return {
        (x + dx, z + dz)
        for dz in range(-rz, rz + 1)
        for dx in range(-rx, rx + 1)
        if abs(dx) * rz + abs(dz) * rx <= rx * rz
    }


def rim(plan):
    return {
        (x, z)
        for x, z in plan
        if any((x + dx, z + dz) not in plan for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
    }


def layer(b, plan, y, block):
    for x, z in plan:
        b.set(x, y, z, block)


def foundation(b, plan, y, material, trim):
    for x, z in plan:
        b.fill(x, y - 5, z, x, y - 1, z, "green_terracotta")
        b.set(x, y, z, material)
    layer(b, rim(plan), y, trim)


def horizontal_arch(b, x, y, z, width, jamb):
    """Recessed, stepped opening cut through a facade facing north."""
    for index in range(width + 1):
        rise = 0 if index == 0 else (index + 1) // 2
        b.clear(x - width + index, y + jamb + rise, z, x + width - index, y + jamb + rise, z + 2)
    b.clear(x - width, y, z, x + width, y + jamb, z + 2)


def forecourt(b):
    foundation(b, oval(0, 10, 23, 10), 0, "green_concrete", INK)
    b.fill(-4, -4, 0, 4, 0, 16, INK)
    for z in range(16):
        for x in range(-4, 5):
            b.set(x, 0, z, PATINA if abs(x) == 4 else (GREEN if (x + z) % 2 == 0 else INK))
    for side in (-1, 1):
        center = side * 12
        basin = lozenge(center, 9, 6, 5)
        layer(b, basin, 0, "water")
        layer(b, rim(basin), 0, PATINA)
        layer(b, lozenge(center, 9, 2, 2), 0, "green_stained_glass")
        b.set(center, 1, 9, "emerald_block")
        b.set(center, 2, 9, GLOW)
        for x in (side * 7, side * 18):
            b.fill(x, 1, 13, x, 3, 13, "polished_blackstone_wall")
            b.set(x, 4, 13, GLOW)
            b.set(x, 5, 13, "waxed_exposed_cut_copper_slab[type=bottom]")
    for z in range(12, 15):
        b.fill(-10, 1, z, 10, 9, z, STONE)
        b.fill(-7, 1, z, 7, 7, z, TERRACOTTA)
    horizontal_arch(b, 0, 1, 12, 4, 2)
    for side in (-1, 1):
        b.fill(side * 6, 1, 11, side * 7, 9, 11, GREEN)
        b.set(side * 6, 1, 10, PATINA)
        b.lantern(side * 6, 2, 10)
        for index in range(7):
            b.set(side * (6 - index), 10 + index, 12, PATINA)
            b.set(side * (7 - index), 10 + index, 13, INK)
    b.set(0, 16, 12, GLOW)
    b.sign(7, 2, 10, "north", "Beleth's Palace", "Hall of the Last", "Dance", wood="dark_oak")


def lower_court(b):
    b.fill(-16, -5, 13, 16, -1, 50, "green_terracotta")
    b.fill(-16, 0, 13, 16, 0, 50, GREEN)
    b.clear(-16, 1, 15, 16, 34, 49)
    for z in range(14, 50):
        for x in range(-16, 17):
            if abs(x) <= 3 or (x + z) % 7 == 0:
                b.set(x, 0, z, INK if abs(x) == 3 else TERRACOTTA)
            if abs(x) == 4 and z % 4 == 1:
                b.set(x, 0, z, GLOW)

    for side in (-1, 1):
        for z in (16, 20, 31, 40, 46):
            b.fill(side * 15, 1, z, side * 16, 13, z + 1, STONE)
            b.fill(side * 15, 10, z, side * 16, 11, z + 1, PATINA)
            b.fill(side * 15, 13, z - 1, side * 15, 13, z + 2, GREEN)
        b.fill(side * 15, 14, 16, side * 15, 14, 46, INK)
        for z in (17, 34, 41, 45):
            b.set(side * 14, 1, z, "smooth_quartz_slab[type=double]")
            b.lantern(side * 14, 2, z)
    b.fill(-5, 9, 14, 5, 9, 16, STONE)
    b.fill(-2, 10, 15, 2, 11, 15, GLASS)
    b.fill(-6, 12, 15, 6, 12, 15, PATINA)


def wall_ring(b, plan, low, high, cx, cz):
    for x, z in rim(plan):
        for y in range(low, high + 1):
            if y in (low, high):
                material = INK if y == low else PATINA
            elif (abs(x - cx) + abs(z - cz)) % 5 in (1, 2) and low + 2 <= y <= high - 2:
                material = GLASS
            else:
                material = TERRACOTTA if (x + z) % 5 == 0 else STONE
            b.set(x, y, z, material)


def western_goblet(b):
    base = oval(-23, 24, 11, 14)
    foundation(b, base, 0, TERRACOTTA, PATINA)
    for y in range(1, 10):
        layer(b, base, y, "air")
    wall_ring(b, base, 1, 9, -23, 24)
    for y, rx, rz in ((10, 11, 14), (11, 9, 11), (12, 7, 8), (13, 5, 6)):
        layer(b, oval(-23, 24, rx, rz), y, GREEN if y % 2 else INK)

    # A usable service ladder rises through the stem to the open-air tasting terrace.
    stem = oval(-23, 24, 4, 4)
    for y in range(14, 27):
        layer(b, stem, y, "air")
        layer(b, rim(stem), y, PATINA if y in (15, 24, 26) else (GREEN if y % 4 else TERRACOTTA))
    for y, radius in enumerate((4, 5, 6, 7, 8, 9, 10, 11, 11, 11, 10, 10, 11), start=27):
        bowl = oval(-23, 24, radius, radius + 1)
        if y <= 34:
            layer(b, bowl, y, PATINA if y in (27, 32, 34) else RED)
        for x, z in rim(bowl):
            if y in (33, 38, 39):
                material = PATINA
            elif (x - z) % 7 in (0, 1):
                material = STONE
            else:
                material = GLASS if y > 34 else TERRACOTTA
            b.set(x, y, z, material)
    b.clear(-24, 1, 24, -22, 36, 26)
    b.fill(-23, 1, 26, -23, 35, 26, INK)
    b.fill(-23, 1, 25, -23, 35, 25, "ladder[facing=north]")
    b.fill(-25, 35, 24, -25, 35, 27, "dark_oak_fence")
    b.fill(-21, 35, 24, -21, 35, 27, "dark_oak_fence")
    b.fill(-24, 35, 27, -22, 35, 27, "dark_oak_fence")

    for x, z in ((-29, 20), (-16, 20), (-27, 29), (-19, 29)):
        b.set(x, 34, z, GLOW)
        b.set(x, 35, z, "flower_pot")
    for x in (-28, -18):
        b.fill(x - 1, 35, 19, x + 1, 35, 19, "dark_oak_stairs[facing=north]")
    b.loot(-28, 35, 28, "east", LOOT, block="barrel")
    b.sign(-23, 36, 25, "north", "Tasting terrace", "Take in the view", wood="dark_oak")

    b.clear(-20, 1, 21, -12, 5, 22)
    b.clear(-19, 1, 30, -12, 5, 31)
    b.fill(-27, 1, 23, -25, 6, 23, STONE)
    b.fill(-21, 1, 23, -19, 6, 23, STONE)
    b.fill(-24, 5, 23, -22, 6, 23, PATINA)
    for x in range(-27, -19):
        b.set(x, 1, 17, "barrel[facing=south]" if x % 2 else "smoker[facing=south]")
    b.set(-26, 1, 18, "water_cauldron[level=3]")
    b.fill(-26, 1, 20, -22, 1, 20, "dark_oak_slab[type=top]")
    b.set(-25, 2, 20, "cake")
    b.set(-23, 2, 20, "kingsrequiem:vodka_shot")
    for x in range(-28, -24):
        b.fill(x, 1, 28, x, 1, 31, "barrel[facing=east]" if x % 2 else "dark_oak_planks")
    b.fill(-23, 1, 31, -20, 1, 31, "dark_oak_stairs[facing=south]")
    b.lantern(-24, 2, 17)
    b.lantern(-28, 2, 29)
    b.sign(-15, 2, 20, "north", "Pantry", wood="dark_oak")
    b.set(-14, 2, 29, STONE)
    b.sign(-14, 2, 30, "south", "Bottle room", "Tasting terrace", wood="dark_oak")


def eastern_clock(b):
    base = oval(22, 25, 12, 14)
    foundation(b, base, 0, TERRACOTTA, PATINA)
    for y in range(1, 12):
        layer(b, base, y, "air")
    wall_ring(b, base, 1, 11, 22, 25)
    layer(b, oval(23, 26, 12, 13), 12, INK)
    for y in range(13, 40):
        width = 11 - abs(y - 24) // 3
        cx, cz = 22 + (y - 13) // 5, 26 + (y - 13) // 8
        shape = lozenge(cx, cz, width, width + 2)
        for x, z in rim(shape):
            material = PATINA if y % 7 in (0, 1) else (GREEN if (x - z) % 4 else TERRACOTTA)
            b.set(x, y, z, material)
        if y % 7 == 0:
            layer(b, rim(lozenge(cx, cz, width - 1, width + 1)), y, INK)
    for y in range(43, 55):
        radius = 6 - abs(y - 48)
        if radius == 0:
            b.set(27, y, 29, GLOW)
            continue
        jewel = lozenge(27, 29, radius, radius)
        layer(b, jewel, y, RED if y not in (47, 48, 49) else GLASS)
        layer(b, rim(jewel), y, PATINA if y in (47, 49) else TERRACOTTA)

    b.clear(11, 1, 29, 17, 5, 31)
    b.clear(10, 1, 20, 17, 5, 22)
    b.fill(18, 1, 24, 29, 6, 24, STONE)
    b.clear(22, 1, 24, 25, 4, 24)
    b.fill(18, 1, 32, 26, 1, 35, PATINA)
    b.fill(18, 1, 31, 26, 1, 31, "waxed_oxidized_cut_copper_stairs[facing=south]")
    for x, material in zip(range(19, 26, 2), ("gold_block", "clay", "bone_block", "packed_ice")):
        b.set(x, 1, 34, material)
        b.set(x, 2, 34, "note_block")
    b.set(26, 2, 35, "jukebox")
    b.set(18, 2, 35, "emerald_block")
    for x in (19, 25):
        b.fill(x, 1, 28, x + 2, 1, 28, "dark_oak_stairs[facing=north]")
    b.fill(21, 1, 18, 27, 1, 18, "barrel[facing=south]")
    b.fill(23, 1, 19, 24, 1, 19, "dark_oak_planks")
    b.set(23, 2, 19, "candle[candles=3,lit=true]")
    b.set(25, 1, 20, "loom[facing=south]")
    b.lantern(22, 2, 18)
    b.lantern(27, 2, 18)
    b.lantern(19, 2, 35)
    b.lantern(25, 2, 35)
    b.set(15, 2, 32, STONE)
    b.sign(15, 2, 31, "north", "Rehearsal", wood="dark_oak")
    b.set(15, 2, 19, STONE)
    b.sign(15, 2, 20, "south", "Dressing room", wood="dark_oak")


def stair_toasts(b):
    # Three navigable flights bracket the gallery. The unsupported stair high above
    # the south arch is a ceiling installation, repeated as small wall motifs below.
    for z in range(21, 32):
        y = z - 20
        b.fill(-12, y - 1, z, -9, y, z, GREEN)
        b.fill(-11, y, z, -10, y, z, "smooth_quartz_stairs[facing=south]")
        for x in (-12, -9):
            b.set(x, y + 1, z, "polished_blackstone_wall")
            if z % 4 == 1:
                b.set(x, y, z, GLOW)
    for x in range(22, 11, -1):
        y = 23 - x
        b.clear(x, y + 1, 25, x, y + 3, 28)
        b.fill(x, y - 1, 25, x, y, 28, TERRACOTTA)
        b.fill(x, y, 26, x, y, 27, "smooth_quartz_stairs[facing=west]")
        for z in (25, 28):
            b.set(x, y + 1, z, "polished_blackstone_wall")

    b.fill(-12, 10, 32, 17, 11, 36, INK)
    b.fill(-12, 11, 33, 17, 11, 35, TERRACOTTA)
    b.fill(10, 11, 25, 12, 11, 32, GREEN)
    b.fill(9, 12, 25, 9, 12, 32, "polished_blackstone_wall")
    b.fill(13, 12, 29, 13, 12, 32, "polished_blackstone_wall")
    b.fill(-13, 12, 32, -13, 12, 36, "polished_blackstone_wall")
    b.fill(-8, 12, 32, 8, 12, 32, "polished_blackstone_wall")
    b.fill(14, 12, 32, 17, 12, 32, "polished_blackstone_wall")
    b.fill(-13, 12, 36, 12, 12, 36, "polished_blackstone_wall")
    for x in range(-8, 13, 4):
        b.set(x, 11, 34, GLOW)

    for z in range(37, 48):
        y = z - 25
        b.fill(13, y - 1, z, 17, y, z, INK)
        b.fill(14, y, z, 16, y, z, "smooth_quartz_stairs[facing=south]")
        for x in (13, 17):
            b.set(x, y + 1, z, "polished_blackstone_wall")
            if z % 4 == 1:
                b.set(x, y, z, GLOW)
    b.fill(13, 22, 48, 17, 22, 52, TERRACOTTA)
    b.fill(13, 23, 48, 13, 23, 50, "polished_blackstone_wall")
    b.fill(17, 23, 48, 17, 23, 50, "polished_blackstone_wall")

    for x in range(-13, 16):
        y = 27 + (x + 13) // 2
        for z in (37, 38, 39):
            b.set(x, y, z, PATINA if z in (37, 39) else "quartz_stairs[facing=west,half=top]")
        b.set(x, y + 1, 37, GLASS)
    for x in (-13, 15):
        y = 27 + (x + 13) // 2
        b.fill(x, y - 6, 38, x, y + 2, 38, PATINA)
        b.fill(x, y - 6, 35, x, y - 6, 41, PATINA)
        b.fill(x, y - 3, 36, x, y - 3, 40, GLASS)
    b.set(-5, 12, 36, STONE)
    b.sign(-5, 12, 35, "north", "Up to the", "royal salon →", wood="dark_oak")


def banquet(b):
    footprint = oval(2, 61, 25, 13)
    foundation(b, footprint, 0, TERRACOTTA, PATINA)
    for y in range(1, 20):
        layer(b, footprint, y, "air")
    wall_ring(b, footprint, 1, 20, 2, 61)
    for y in (6, 16, 20):
        layer(b, rim(footprint), y, PATINA if y != 16 else INK)
    for z in range(47, 54):
        b.fill(-4, 0, z, 4, 0, z, INK)
        b.clear(-4, 1, z, 4, 7, z)
    for x in range(-11, 15):
        for z in range(53, 67):
            if abs(x - 2) + abs(z - 60) <= 16:
                b.set(x, 0, z, GREEN if (x // 2 + z // 2) % 2 else INK)
            if abs(x - 2) + abs(z - 60) == 12:
                b.set(x, 0, z, GLOW)

    banquet_bar(b)
    for z in (57, 63):
        for x in range(16, 21):
            b.furniture(x, 1, z, f"refurbished_furniture:dark_oak_table[east={str(x < 20).lower()},west={str(x > 16).lower()}]",
                        "dark_oak_slab[type=top]")
        b.set(17, 2, z, "kingsrequiem:vodka_shot")
        b.set(19, 2, z, "kingsrequiem:vodka_shot[empty=true,drinking=false]")
        b.set(18, 2, z, "cake")
        for side, facing in ((-2, "south"), (2, "north")):
            for x in range(16, 21, 2):
                b.furniture(x, 1, z + side, f"handcrafted:dark_oak_chair[color=green,facing={facing}]",
                            f"dark_oak_stairs[facing={facing}]")
    b.fill(-7, 1, 68, 11, 1, 71, TERRACOTTA)
    b.fill(-7, 1, 67, 11, 1, 67, "polished_blackstone_brick_stairs[facing=south]")
    b.fill(-6, 2, 70, 10, 2, 70, "note_block")
    for x, z in ((-8, 53), (-18, 66), (14, 53), (22, 59), (22, 66)):
        b.fill(x, 1, z, x, 2, z, "polished_blackstone_wall")
        b.set(x, 3, z, GLOW)
    b.loot(-10, 1, 67, "north", LOOT)
    b.set(-5, 2, 51, STONE)
    b.sign(-5, 2, 50, "north", "Banquet", "Dance floor", wood="dark_oak")

    # A second table is pinned to the ceiling. Its enormous goblets point down.
    b.fill(-6, 19, 55, 8, 20, 64, GREEN)
    b.fill(-7, 18, 54, 9, 18, 65, INK)
    b.fill(-6, 17, 55, 8, 17, 64, RED)
    for x in (-3, 5):
        for y, radius in ((16, 2), (15, 1), (14, 1), (13, 2), (12, 3), (11, 3)):
            glass = oval(x, 60, radius, radius)
            layer(b, glass if y >= 14 else rim(glass), y, PATINA if y in (16, 11) else GLASS)
        b.set(x, 12, 60, GLOW)
        b.set(x, 13, 60, "chain")
    for x, z in ((-7, 54), (9, 54), (-7, 65), (9, 65)):
        b.fill(x, 15, z, x, 18, z, GREEN)
        b.set(x, 14, z, PATINA)


def banquet_bar(b):
    # The long bar faces the dance floor. The service aisle stays open behind it.
    b.fill(-17, 0, 55, -11, 0, 64, "polished_blackstone")
    b.fill(-10, 0, 55, -10, 0, 64, PATINA)
    for z in range(55, 65):
        b.furniture(-11, 1, z,
                    "refurbished_furniture:red_kitchen_cabinetry[facing=west,shape=default]", RED)
        b.furniture(-17, 1, z,
                    "refurbished_furniture:green_kitchen_storage_cabinet[facing=east,hinge=left]",
                    "barrel[facing=east]")
        b.set(-18, 1, z, STONE)
        b.set(-18, 4, z, STONE)
        for y in (2, 3):
            b.set(-18, y, z, GLOW if z in (56, 59, 62) and y == 3 else GLASS)
    for z in (55, 58, 61, 64):
        b.furniture(-9, 1, z, "refurbished_furniture:red_stool", "crimson_stairs[facing=east]")
        b.set(-11, 2, z, "kingsrequiem:vodka_shot")
    for z in (56, 60, 63):
        b.furniture(-11, 2, z, "handcrafted:white_cup[facing=east,pieces=2]", "red_candle[candles=2]")
    for z in (56, 59, 62):
        b.furniture(-17, 2, z, "handcrafted:dark_oak_shelf[facing=east,shape=single,type=1]",
                    "dark_oak_slab[type=top]")
        b.set(-17, 3, z, "kingsrequiem:vodka_shot")
    b.furniture(-17, 1, 59, "refurbished_furniture:green_kitchen_sink[facing=east]",
                "water_cauldron[level=3]")
    b.set(-11, 1, 65, STONE)
    b.sign(-11, 2, 65, "east", "The Crooked Glass", wood="dark_oak")
    b.set(-12, 2, 65, PATINA)
    for z in (55, 64):
        b.set(-18, 5, z, PATINA)
        b.fill(-17, 5, z, -11, 5, z, "dark_oak_slab[type=top]")
        b.lantern(-12, 4, z, hanging=True)


def royal_salon(b):
    floor = oval(4, 60, 23, 14)
    layer(b, floor, 21, INK)
    layer(b, floor, 22, GREEN)
    for y in range(23, 30):
        layer(b, floor, y, "air")
    wall_ring(b, floor, 23, 29, 4, 60)
    b.fill(13, 22, 48, 17, 22, 53, TERRACOTTA)
    b.clear(14, 23, 48, 16, 27, 52)
    b.fill(13, 23, 48, 13, 23, 50, "polished_blackstone_wall")
    b.fill(17, 23, 48, 17, 23, 50, "polished_blackstone_wall")
    for x, z in lozenge(5, 59, 13, 6):
        b.set(x, 22, z, TERRACOTTA if (x, z) not in ((0, 59), (10, 59)) else GLOW)
        if (abs(x - 5) + 2 * abs(z - 59)) % 5 == 0:
            b.set(x, 22, z, PATINA)

    b.fill(2, 23, 63, 10, 23, 68, "red_carpet")
    b.fill(2, 23, 62, 10, 23, 62, "smooth_quartz_stairs[facing=south]")
    b.fill(-1, 24, 66, 12, 25, 69, INK)
    b.fill(1, 26, 65, 11, 26, 69, PATINA)
    b.fill(2, 27, 66, 10, 33, 69, RED)
    b.fill(2, 28, 66, 2, 33, 69, GREEN)
    b.fill(10, 28, 66, 10, 33, 69, GREEN)
    b.fill(3, 33, 66, 9, 33, 69, STONE)
    b.fill(4, 34, 67, 8, 34, 69, TERRACOTTA)
    b.fill(5, 35, 68, 7, 35, 69, PATINA)
    for x in (0, 12):
        b.fill(x, 24, 65, x + 1, 29, 66, TERRACOTTA)
        b.fill(x, 30, 65, x + 1, 30, 68, PATINA)
    for x in (3, 9):
        b.set(x, 23, 61, GLOW)
        b.set(x, 24, 61, "candle[candles=3,lit=true]")
    b.set(6, 23, 65, RED)
    b.fill(5, 24, 66, 7, 27, 66, GREEN)
    b.set(5, 24, 65, PATINA)
    b.set(7, 24, 65, PATINA)
    b.entity(6.5, 24, 65.5, "kingsrequiem:beleth", yaw=180, PersistenceRequired=True, NpcDuty="throne")

    for x in (-10, 17):
        for sx in range(-2, 3):
            shape = "left" if sx == -2 else "right" if sx == 2 else "middle"
            b.furniture(x + sx, 23, 56, f"refurbished_furniture:green_sofa[facing=south,shape={shape}]",
                        "dark_oak_stairs[facing=north]")
            b.furniture(x + sx, 23, 60,
                        f"refurbished_furniture:dark_oak_table[east={str(sx < 2).lower()},west={str(sx > -2).lower()}]",
                        "dark_oak_slab[type=top]")
        b.set(x, 24, 60, "kingsrequiem:vodka_shot")
        b.set(x + 1, 24, 60, "candle[candles=4,lit=true]")
        for sx in (-1, 1):
            b.furniture(x + sx, 23, 62, "refurbished_furniture:red_stool", "dark_oak_stairs[facing=south]")
    for x in range(-12, -8):
        b.furniture(x, 23, 64, "refurbished_furniture:red_kitchen_cabinetry[facing=north,shape=default]",
                    "barrel[facing=north]")
    b.set(-10, 24, 64, "kingsrequiem:vodka_shot")
    b.lantern(-11, 24, 64)
    b.lantern(18, 24, 60)


def canopy(b):
    previous = set()
    for y in range(30, 50):
        parabola = ((y - 30) / 20) ** 2
        rx = max(1, round(24 - 23 * parabola))
        rz = max(1, round(15 - 14 * parabola))
        cx = 4 - (y - 30) // 4
        cz = 60 + (y - 30) // 7
        ring = oval(cx, cz, rx, rz)
        band = rim(ring) | (previous - ring)
        for x, z in band:
            angle = atan2((z - cz) / rz, (x - cx) / rx)
            rib = abs(angle / (pi / 6) - round(angle / (pi / 6))) < 0.11
            if y in (30, 36, 44, 49):
                material = PATINA
            elif rib:
                material = GREEN
            elif y >= 34 and (-2.6 < angle < -0.5 or 0.5 < angle < 2.6):
                material = GLASS
            else:
                material = TERRACOTTA
            b.set(x, y, z, material)
        previous = ring
    b.fill(-1, 50, 62, 1, 51, 64, PATINA)
    b.fill(0, 52, 63, 0, 55, 63, "end_rod")
    b.set(0, 56, 63, GLOW)

    for x in (-4, 12):
        b.fill(x, 35, 58, x, 44, 58, "chain")
        layer(b, rim(oval(x, 58, 3, 3)), 34, PATINA)
        for dx, dz in ((0, 3), (0, -3), (3, 0), (-3, 0)):
            b.lantern(x + dx, 33, 58 + dz, hanging=True)
        b.set(x, 34, 58, GLOW)


def build(b):
    lower_court(b)
    forecourt(b)
    western_goblet(b)
    eastern_clock(b)
    banquet(b)
    stair_toasts(b)
    royal_salon(b)
    canopy(b)
    b.route("Entrance", 0, 1, 2)
    b.route("Pantry", -22, 1, 21)
    b.route("Bottle room", -20, 1, 30)
    b.route("Rehearsal", 22, 2, 33)
    b.route("Dressing room", 21, 1, 21)
    b.route("Dance floor", 2, 1, 60)
    b.route("Crooked Glass bar", -8, 1, 59)
    b.route("Bar service aisle", -14, 1, 60)
    b.route("Bridge of toasts", 0, 12, 33)
    b.route("Royal salon", 5, 23, 59)
    b.route("Beleth's stage", 6, 24, 63)
