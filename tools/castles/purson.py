"""Purson's monochrome concrete citadel, market, cistern and listening hall."""

import json


CONCRETE = "light_gray_concrete"
AGGREGATE = "light_gray_concrete"
BOARD_LINES = "polished_andesite"
SHADOW = "gray_concrete"
PAVERS = "white_concrete"
FOUNDATION = "gray_concrete"
DARK_BAND = "black_concrete"
PALE_TRIM = "light_gray_concrete"
SCREEN = "gray_stained_glass"
STAIR = "polished_andesite_stairs"
CONCRETE_SLAB = "polished_andesite_slab"
CISTERN = "black_stained_glass"
LIGHT = "light[level=13]"


def illuminated_panel(b, x, y, z, dx=0, dy=-1, dz=0):
    b.set(x, y, z, "white_stained_glass")
    position = (x + dx, y + dy, z + dz)
    if b.get(*position) in (None, "air"):
        b.set(*position, LIGHT)


def plaque(b, x, y, z, face, title):
    dx, dz, yaw = {"north": (0, -1, 180), "east": (1, 0, -90), "west": (-1, 0, 90)}[face]
    b.entity(x + 0.5 - 0.46 * dx, y + 0.35, z + 0.5 - 0.46 * dz,
             "minecraft:text_display", yaw=yaw, billboard="fixed", alignment="center",
             text=json.dumps({"text": title, "color": "white"}), background=0)


def build(b):
    approach_and_market(b)
    court_and_wings(b)
    listening_hall(b)
    terraces_and_towers(b)

    b.route("Entrance", 37, 1, 2)
    b.route("Market loggia", 17, 1, 16)
    b.route("Guard and smithing room", 57, 1, 17)
    b.route("Cistern causeway", 37, 6, 34)
    b.route("Public archive", 16, 6, 36)
    b.route("Pump room", 60, 6, 35)
    b.route("Listening hall", 37, 6, 55)
    b.route("Purson's dais", 37, 8, 63)
    b.route("Cistern highwalk", 37, 14, 35)
    b.route("Map room", 15, 14, 51)
    b.route("Signal workroom", 59, 14, 55)
    b.route("Fly-tower sky court", 37, 21, 55)
    b.route("Signal overlook", 60, 30, 55)
    b.route("Bell tower", 15, 38, 51)


def walls(b, x1, z1, x2, z2, bottom, top):
    """Leave a usable interior and bring the horizontal casting joints around corners."""
    b.clear(x1 + 1, bottom, z1 + 1, x2 - 1, top, z2 - 1)
    for y in range(bottom, top + 1):
        material = BOARD_LINES if y % 5 == 0 else CONCRETE
        b.fill(x1, y, z1, x2, y, z1, material)
        b.fill(x1, y, z2, x2, y, z2, material)
        b.fill(x1, y, z1 + 1, x1, y, z2 - 1, material)
        b.fill(x2, y, z1 + 1, x2, y, z2 - 1, material)


def steps(b, x1, x2, z, y, rise, south=True):
    direction = 1 if south else -1
    facing = "south" if south else "north"
    for i in range(rise):
        row = z + i * direction
        if i:
            b.fill(x1, y, row, x2, y + i - 1, row, SHADOW)
        b.fill(x1, y + i, row, x2, y + i, row, f"{STAIR}[facing={facing}]")


def ceiling_lights(b, xs, y, zs):
    for x in xs:
        for z in zs:
            illuminated_panel(b, x, y, z)


def approach_and_market(b):
    b.fill(7, -2, 8, 67, -1, 70, FOUNDATION)
    b.fill(7, 0, 8, 67, 0, 70, PAVERS)
    b.fill(16, -1, 0, 58, 0, 8, BOARD_LINES)
    b.fill(30, 0, 0, 44, 0, 8, PAVERS)
    b.fill(7, 0, 7, 67, 0, 12, AGGREGATE)
    b.clear(29, 1, 0, 45, 8, 14)

    # Broad approach climbs through the flanking concrete screens to the open civic podium.
    steps(b, 31, 43, 9, 1, 5)
    b.fill(28, 0, 6, 29, 5, 14, CONCRETE)
    b.fill(45, 0, 6, 46, 5, 14, CONCRETE)
    for x1, x2 in ((27, 29), (45, 47)):
        b.fill(x1, 6, 8, x2, 8, 13, CONCRETE)
        b.fill(x1, 9, 10, x2, 9, 13, AGGREGATE)
        b.fill(x1, 3, 5, x2, 3, 7, SHADOW)
        illuminated_panel(b, x1 + 1, 3, 5, dy=0, dz=-1)
        b.fill(x1, 0, 0, x2, 0, 5, DARK_BAND)

    for x1, x2, title in ((8, 25, "Market"), (49, 66, "Guard & forge")):
        walls(b, x1, 11, x2, 25, 1, 4)
        b.fill(x1 - 3, 5, 9, x2 + 2, 5, 27, CONCRETE)
        b.fill(x1 - 2, 4, 10, x2 + 1, 4, 10, SHADOW)
        b.fill(x1 + 6, 0, 9, x1 + 10, 0, 25, DARK_BAND)
        b.clear(x1 + 6, 1, 11, x1 + 10, 3, 11)
        b.fill(x1 + 3, 2, 11, x1 + 4, 3, 11, SCREEN)
        b.fill(x2 - 4, 2, 11, x2 - 3, 3, 11, SCREEN)
        plaque(b, x1 + 5, 2, 10, "north", title)
        for x in (x1 - 2, x2 + 1):
            b.fill(x, 1, 10, x, 4, 11, AGGREGATE)
        ceiling_lights(b, (x1 + 3, x1 + 8, x2 - 3), 4, (12, 17, 22))
        b.set(x1 + 2, 1, 15, "heavy_weighted_pressure_plate")

    for z in (14, 19):
        b.fill(10, 1, z, 12, 1, z, "gray_concrete")
        b.fill(10, 2, z, 12, 2, z, "gray_carpet")
        b.fill(21, 1, z, 23, 1, z, "gray_concrete")
        b.fill(21, 2, z, 23, 2, z, "white_carpet")
        b.set(10, 1, z + 1, "dropper[facing=east]")
        b.set(23, 1, z + 1, "dropper[facing=west]")
        for x in (10, 11, 12, 21, 22, 23):
            b.furniture(x, 1, z, "refurbished_furniture:black_kitchen_cabinetry[facing=north,shape=default]",
                        "gray_concrete")
            b.clear(x, 2, z, x, 2, z)
    b.fill(11, 1, 23, 13, 2, 24, "chiseled_tuff")
    b.set(20, 1, 23, "stonecutter[facing=north]")
    b.set(22, 1, 23, "cauldron")

    for x, station in ((51, "blast_furnace[facing=north]"), (53, "blast_furnace[facing=north]"), (61, "anvil"),
                       (63, "grindstone[face=floor,facing=north]")):
        b.set(x, 1, 23, station)
        b.set(x, 1, 22, "light_gray_carpet")
    b.fill(51, 1, 14, 51, 2, 20, "dropper[facing=east]")
    b.fill(64, 1, 14, 64, 1, 20, "polished_andesite_stairs[facing=west]")
    b.fill(54, 0, 19, 59, 0, 21, SHADOW)


def court_and_wings(b):
    b.fill(7, 5, 14, 67, 5, 51, PAVERS)
    b.clear(26, 6, 15, 48, 20, 44)
    b.fill(23, 0, 26, 51, 4, 45, FOUNDATION)
    b.fill(26, 3, 26, 48, 3, 44, PALE_TRIM)
    for x1, x2 in ((28, 34), (40, 46)):
        b.fill(x1, 4, 27, x2, 4, 42, CISTERN)
        b.clear(x1, 5, 27, x2, 9, 42)
        for z in (29, 34, 39):
            illuminated_panel(b, (x1 + x2) // 2, 4, z, dy=1)
    for x in (27, 35, 39, 47):
        b.fill(x, 5, 26, x, 5, 43, PALE_TRIM)
    b.fill(27, 5, 26, 47, 5, 26, PALE_TRIM)
    b.fill(27, 5, 43, 47, 5, 43, PALE_TRIM)
    b.fill(36, 5, 17, 38, 5, 44, DARK_BAND)
    for x in (27, 35, 39, 47):
        for z in (27, 33, 39, 42):
            b.set(x, 6, z, "polished_andesite_wall")
    b.fill(10, 5, 14, 24, 5, 14, SHADOW)
    b.fill(50, 5, 14, 64, 5, 14, SHADOW)
    for x in (10, 24, 50, 64):
        b.fill(x, 6, 14, x, 6, 20, CONCRETE_SLAB)

    for x1, x2, doorway, name in ((8, 22, 22, "Public archive"), (52, 66, 52, "Pump room")):
        walls(b, x1, 25, x2, 49, 6, 12)
        b.fill(x1 - 3, 13, 23, x2 + 2, 13, 51, CONCRETE)
        b.fill(x1 - 4, 12, 24, x2 + 3, 12, 50, CONCRETE)
        b.fill(x1 - 3, 11, 24, x1 - 2, 11, 50, SHADOW)
        b.fill(x2 + 2, 11, 24, x2 + 2, 11, 50, SHADOW)
        b.clear(doorway, 6, 31, doorway, 9, 36)
        sign_x = doorway + 1 if doorway == x2 else doorway - 1
        plaque(b, sign_x, 8, 30, "east" if doorway == x2 else "west", name)
        for x in (x1, x2):
            for z in (*range(27, 30), *range(38, 42), *range(44, 48)):
                b.fill(x, 8, z, x, 9, z, SCREEN)
            for z in (26, 30, 37, 42, 48):
                outward = -1 if x == x1 else 1
                b.fill(x + outward, 6, z, x + outward, 11, z, AGGREGATE)
        for x in (x1 + 2, x2 - 2):
            b.fill(x, 11, 26, x, 11, 48, SHADOW)
        ceiling_lights(b, (x1 + 2, x2 - 2), 11, (28, 34, 40, 46))

    # The archive has open-access shelves, a catalog desk and a secure cabinet.
    for z in (28, 39, 44):
        b.fill(10, 6, z, 17, 8, z, "chiseled_tuff_bricks")
        b.fill(10, 9, z, 17, 9, z, "polished_andesite_slab")
        for x in (10, 17):
            b.fill(x, 6, z, x, 9, z, "gray_concrete")
    b.fill(12, 5, 32, 17, 5, 37, DARK_BAND)
    b.fill(12, 6, 33, 15, 6, 33, "polished_andesite_slab[type=top]")
    b.set(13, 6, 35, "chiseled_tuff")
    b.set(18, 6, 46, "smooth_stone")
    b.loot(18, 6, 47, "north", "kingsrequiem:chests/purson_castle", block="dropper")
    for x in (11, 13, 15):
        b.furniture(x, 6, 34, "refurbished_furniture:light_gray_stool", "polished_andesite_stairs[facing=north]")

    # The cistern's pump gallery shows its plumbing and offers utility workstations.
    for z in (29, 38, 44):
        b.fill(62, 6, z, 62, 9, z, PALE_TRIM)
        b.fill(62, 9, z, 64, 9, z, PALE_TRIM)
        b.set(61, 7, z, "lever[face=wall,facing=west]")
        b.set(62, 6, z + 1, "cauldron")
    b.fill(63, 9, 28, 64, 9, 46, PALE_TRIM)
    b.fill(55, 5, 39, 60, 5, 46, SHADOW)
    b.fill(56, 6, 40, 59, 6, 45, "iron_bars")
    b.fill(55, 4, 39, 60, 4, 46, CISTERN)
    b.fill(56, 5, 40, 59, 5, 45, "air")
    b.set(55, 6, 47, "stonecutter[facing=north]")
    b.set(56, 6, 47, "dropper[facing=north]")
    b.set(57, 6, 47, "stonecutter[facing=north]")


def listening_hall(b):
    b.fill(22, 5, 45, 52, 5, 69, BOARD_LINES)
    walls(b, 22, 45, 52, 69, 6, 19)
    for x1, x2 in ((24, 28), (34, 40), (46, 50)):
        b.clear(x1, 6, 45, x2, 10, 45)
        b.fill(x1, 5, 44, x2, 5, 48, DARK_BAND)
        b.fill(x1, 13, 45, x2, 16, 45, SCREEN)
    plaque(b, 32, 8, 44, "north", "Listening hall")
    b.fill(18, 12, 42, 56, 13, 46, CONCRETE)
    b.fill(20, 11, 43, 54, 11, 46, SHADOW)
    b.fill(20, 14, 43, 54, 14, 44, BOARD_LINES)
    ceiling_lights(b, (26, 32, 37, 42, 48), 11, (43,))
    for x in (23, 30, 44, 51):
        b.fill(x, 6, 44, x, 18, 44, AGGREGATE)
        b.fill(x, 14, 43, x, 16, 43, AGGREGATE)
    b.fill(21, 17, 44, 53, 17, 45, CONCRETE)
    b.fill(19, 18, 43, 55, 19, 69, CONCRETE)
    b.fill(17, 20, 46, 57, 20, 70, PAVERS)

    # Tapered stalls and an elevated apron keep clear sightlines to Purson from the door.
    b.fill(35, 5, 48, 39, 5, 62, DARK_BAND)
    for z, inset in ((50, 0), (53, 1), (56, 2)):
        for x1, x2 in ((25 + inset, 33), (41, 49 - inset)):
            b.fill(x1, 5, z - 1, x2, 5, z + 1, "gray_concrete")
            for x in range(x1, x2 + 1):
                shape = "left" if x == x1 else "right" if x == x2 else "middle"
                b.furniture(x, 6, z, f"refurbished_furniture:gray_sofa[facing=north,shape={shape}]",
                            "polished_andesite_stairs[facing=south]")
    b.fill(29, 6, 62, 45, 6, 68, SHADOW)
    b.fill(30, 7, 63, 44, 7, 67, DARK_BAND)
    b.fill(32, 6, 61, 42, 6, 61, f"{STAIR}[facing=south]")
    b.fill(33, 7, 62, 41, 7, 62, f"{STAIR}[facing=south]")
    b.fill(34, 8, 67, 40, 8, 67, "polished_andesite_slab[type=top]")
    b.set(37, 8, 66, "polished_andesite_stairs[facing=north]")
    for x in (31, 43):
        illuminated_panel(b, x, 8, 66, dy=1)
    for x1, x2 in ((25, 30), (44, 49)):
        b.fill(x1, 6, 59, x2, 6, 59, "polished_andesite_slab[type=top]")
        for x in range(x1, x2 + 1, 2):
            b.set(x, 7, 59, "polished_basalt[axis=y]")
    b.set(37, 8, 65, SHADOW)
    b.fill(36, 8, 66, 38, 11, 66, DARK_BAND)
    b.set(36, 9, 65, PAVERS)
    b.set(38, 9, 65, PAVERS)
    b.entity(37.5, 9, 65.5, "kingsrequiem:purson", yaw=180, PersistenceRequired=True, NpcDuty="throne")

    # Sunken joints and recessed light in the cast coffered ceiling.
    for x in (26, 32, 37, 42, 48):
        b.fill(x, 16, 46, x, 16, 68, AGGREGATE)
    for z in (49, 54, 59, 64, 68):
        b.fill(23, 16, z, 51, 16, z, AGGREGATE)
    ceiling_lights(b, (27, 33, 40, 46), 17, (49, 54, 59, 64, 67))
    for x in (25, 31, 37, 43, 49):
        b.fill(x, 8, 68, x, 15, 68, PALE_TRIM)
        b.fill(x + 1, 10, 68, x + 1, 14, 68, SHADOW)
        illuminated_panel(b, x + 1, 11, 68, dy=0, dz=-1)


def terraces_and_towers(b):
    # Two side flights connect the market podium to a bridge over the cistern.
    for x1, x2 in ((14, 18), (57, 61)):
        steps(b, x1, x2, 16, 6, 8)
        for x in (x1 - 1, x2 + 1):
            for z in range(16, 24):
                b.fill(x, 6, z, x, z - 9, z, CONCRETE)
                b.set(x, z - 8, z, CONCRETE_SLAB)

    b.fill(9, 13, 24, 23, 13, 51, PAVERS)
    b.fill(51, 13, 24, 65, 13, 51, PAVERS)
    b.fill(9, 13, 33, 65, 13, 37, PAVERS)
    b.fill(22, 12, 32, 52, 12, 38, SHADOW)
    b.fill(22, 13, 32, 52, 13, 32, BOARD_LINES)
    b.fill(22, 13, 38, 52, 13, 38, BOARD_LINES)
    for z in (32, 38):
        b.fill(24, 14, z, 50, 14, z, "iron_bars")
        for x in range(25, 51, 5):
            b.set(x, 14, z, AGGREGATE)
    for x in (25, 31, 37, 43, 49):
        illuminated_panel(b, x, 12, 35)
    for x in (9, 65):
        b.fill(x, 14, 24, x, 14, 48, CONCRETE)
    for x1, x2 in ((9, 13), (19, 23), (51, 56), (62, 65)):
        b.fill(x1, 14, 24, x2, 14, 24, CONCRETE)
    b.fill(23, 14, 24, 23, 14, 31, CONCRETE)
    b.fill(23, 14, 39, 23, 14, 44, CONCRETE)
    b.fill(51, 14, 24, 51, 14, 31, CONCRETE)
    b.fill(51, 14, 39, 51, 14, 48, CONCRETE)
    for x1, x2 in ((11, 19), (55, 63)):
        b.fill(x1, 14, 27, x2, 14, 29, CONCRETE)
        b.fill(x1 + 1, 14, 28, x2 - 1, 14, 28, "gravel")
        b.fill(x1 + 1, 15, 28, x2 - 1, 15, 28, "polished_basalt[axis=y]")
        for x in range(x1 + 1, x2):
            shape = "left" if x == x1 + 1 else "right" if x == x2 - 1 else "middle"
            b.furniture(x, 14, 30, f"refurbished_furniture:light_gray_sofa[facing=north,shape={shape}]",
                        "polished_andesite_stairs[facing=south]")

    tower(b, 6, 9, 24, 46, 50, 68, (13, 20, 28, 37), east=False)
    tower(b, 50, 54, 69, 48, 54, 68, (13, 20, 29), east=True)

    # A second bridge uses the roof of the auditorium as a guarded sky court.
    b.fill(24, 20, 49, 50, 20, 68, PAVERS)
    b.fill(25, 21, 48, 49, 21, 48, CONCRETE)
    b.fill(25, 21, 69, 49, 21, 69, CONCRETE)
    for x in (27, 46):
        b.fill(x, 21, 51, x + 2, 21, 65, SHADOW)
        b.fill(x + 1, 21, 52, x + 1, 21, 64, "gravel")
        b.fill(x + 1, 22, 52, x + 1, 22, 64, "chiseled_tuff")
    b.fill(34, 20, 49, 40, 20, 52, "light_gray_stained_glass")
    b.fill(34, 18, 49, 40, 19, 52, "air")
    for x in (32, 42):
        b.fill(x, 20, 54, x, 20, 66, PALE_TRIM)
        for z in (54, 59, 64):
            illuminated_panel(b, x, 20, z, dy=1)


def tower(b, x1, inside_x, x2, z1, front, z2, floors, *, east):
    base, roof = floors[0], floors[-1]
    b.fill(x1, 6, z1, x2, base, z2, FOUNDATION)
    walls(b, x1, z1, x2, z2, base + 1, roof + 1)
    b.fill(x1, base + 1, z1, x2, base + 3, front - 1, CONCRETE)

    for y in floors[1:]:
        b.fill(x1, y, z1, x2, y, z2, PAVERS)
        b.fill(x1 - 2, y - 1, z1 - 3, x2 + 2, y - 1, z1, SHADOW)
        b.fill(x1 - 3, y, z1 - 4, x2 + 2, y, z1, CONCRETE)
        b.fill(x1 - 1, y + 1, z1 - 3, x2 + 1, y + 1, z1 - 1, BOARD_LINES)
    for x in (x1 + 1, x1 + 4, x2 - 2):
        b.fill(x, base + 1, z1 - 1, x + 1, roof + 2, z1 - 1, AGGREGATE)
        b.fill(x, base + 1, z1 - 2, x, roof + 2, z1 - 2, CONCRETE)
    for y in floors[1:-1]:
        b.fill(x1 + 2, y + 3, z1, x2 - 3, y + 4, z1, SCREEN)
        b.fill(x1 + 2, y + 3, z2, x2 - 3, y + 4, z2, SCREEN)
    for z in (front, front + 5, z2 - 2):
        x = x2 + 1 if east else x1 - 1
        b.fill(x, base + 1, z, x, roof + 2, z + 1, AGGREGATE)

    # Upper floors are open to the return flight, with a guarded edge at the stairwell.
    for lower, upper in zip(floors, floors[1:]):
        rise = upper - lower
        split = rise // 2
        end = 59 + split
        stairs_x = inside_x + 6
        b.clear(stairs_x, upper, 60, stairs_x + 2, upper, end + 1)
        for i in range(split):
            b.fill(inside_x, lower + i + 1, 59 + i, inside_x + 2, lower + i + 1, 59 + i,
                   f"{STAIR}[facing=south]")
        b.fill(inside_x, lower + split, end, stairs_x + 2, lower + split, end + 1, PAVERS)
        for i in range(rise - split):
            row = 59 + rise - split - 1 - i
            b.fill(stairs_x, lower + split + i + 1, row, stairs_x + 2, lower + split + i + 1, row,
                   f"{STAIR}[facing=north]")
        b.fill(stairs_x - 1, upper + 1, 60, stairs_x - 1, upper + 1, end + 1, "iron_bars")
        b.fill(stairs_x + 3, upper + 1, 60, stairs_x + 3, upper + 1, end + 1, "iron_bars")
        b.fill(stairs_x, upper + 1, end + 2, stairs_x + 2, upper + 1, end + 2, "iron_bars")
        b.fill(inside_x + 1, lower, 56, stairs_x + 1, lower, 57, DARK_BAND)
        ceiling_lights(b, (inside_x + 1, stairs_x + 1), lower, (front + 1, 58))

    entry_x = 55 if east else 11
    sign_x = 58 if east else 14
    title = "Signal workroom" if east else "Map room"
    b.clear(entry_x, 14, z1, entry_x + 2, 17, front - 1)
    plaque(b, sign_x, 16, z1 - 1, "north", title)
    sky_x = x1 if east else x2
    b.clear(sky_x, 21, 54, sky_x, 24, 58)
    for x in (inside_x, inside_x + 5):
        b.fill(x, 14, front, x + 3, 14, front, "polished_andesite_slab[type=top]")
    b.set(inside_x + 1, 14, front + 2, "blast_furnace[facing=north]" if east else "smooth_stone")
    b.set(inside_x + 8, 14, front + 2, "stonecutter[facing=north]" if east else "chiseled_tuff")
    b.fill(inside_x + 4, 21, front, inside_x + 7, 22, front, "dropper[facing=south]")
    b.fill(x1 + 1, roof + 2, z1, x2 - 1, roof + 2, z1, CONCRETE)
    b.fill(x1 + 1, roof + 2, z2, x2 - 1, roof + 2, z2, CONCRETE)
    for x in (x1, x2):
        b.fill(x, roof + 2, z1, x, roof + 2, z2, CONCRETE)
        b.fill(x, roof + 1, front + 1, x, roof + 1, front + 6, "iron_bars")
    if east:
        for x in (x1 + 2, x2 - 3):
            b.fill(x, roof + 1, front, x + 1, roof + 4, front + 2, CONCRETE)
            illuminated_panel(b, x, roof + 4, front + 1, dy=1)
    else:
        b.fill(10, 29, 51, 15, 29, 53, DARK_BAND)
        b.fill(10, 29, 51, 10, 31, 53, "chiseled_tuff_bricks")
        b.set(14, 29, 52, "chiseled_tuff")
        b.fill(10, roof + 1, 49, 11, roof + 5, 57, AGGREGATE)
        b.fill(19, roof + 1, 49, 20, roof + 5, 57, AGGREGATE)
        b.fill(8, roof + 5, 47, 22, roof + 6, 59, CONCRETE)
        b.fill(11, roof + 7, 49, 19, roof + 7, 57, BOARD_LINES)
        b.fill(15, roof + 1, 52, 15, roof + 1, 52, DARK_BAND)
        b.set(15, roof + 4, 53, "heavy_core")
        illuminated_panel(b, 12, roof + 5, 53)
        illuminated_panel(b, 18, roof + 5, 53)
