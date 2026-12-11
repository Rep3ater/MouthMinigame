"""A fully furnished gothic keep with a great throne hall and four spired towers."""

STONE = "deepslate_bricks"
TILE = "deepslate_tiles"
CRACKED = "cracked_deepslate_bricks"
BLACK = "polished_blackstone_bricks"
TRIM = "chiseled_deepslate"
DARK = "polished_basalt[axis=y]"
FLOOR = "polished_blackstone"
RED = "red_carpet"
WOOD = "dark_oak_planks"
WOOD_STAIRS = "dark_oak_stairs"


def ring(b, cx, cz, radius, y, block):
    b.fill(cx - radius, y, cz - radius, cx + radius, y, cz - radius, block)
    b.fill(cx - radius, y, cz + radius, cx + radius, y, cz + radius, block)
    b.fill(cx - radius, y, cz - radius, cx - radius, y, cz + radius, block)
    b.fill(cx + radius, y, cz - radius, cx + radius, y, cz + radius, block)


def spired_tower(b, cx, cz, radius=4, wall_top=25, spire=7, accent=STONE):
    x1, x2 = cx - radius, cx + radius
    z1, z2 = cz - radius, cz + radius
    b.fill(x1, 0, z1, x2, 0, z2, FLOOR)
    b.fill(x1, 1, z1, x2, wall_top, z2, accent)
    b.clear(x1 + 1, 1, z1 + 1, x2 - 1, wall_top - 1, z2 - 1)
    for y in range(5, wall_top, 6):
        ring(b, cx, cz, radius - 1, y, BLACK)
    for x in (x1 + 1, x2 - 1):
        for z in (z1 + 1, z2 - 1):
            b.fill(x, 1, z, x, wall_top + 1, z, TRIM)
    slit_x = (cx - 1, cx, cx + 1)
    for y in (6, 12, 18):
        for x in slit_x:
            b.set(x, y, z1, "purple_stained_glass")
            b.set(x, y, z2, "purple_stained_glass")
        for z in slit_x:
            b.set(x1, y, z, "purple_stained_glass")
            b.set(x2, y, z, "purple_stained_glass")
    for y in range(wall_top + 1, wall_top + spire + 1):
        radius_now = max(1, radius - 1 - (y - wall_top - 1) // 2)
        ring(b, cx, cz, radius_now, y, TILE if y % 2 else BLACK)
        if radius_now > 1:
            b.fill(cx - radius_now + 1, y, cz - radius_now + 1,
                   cx + radius_now - 1, y, cz + radius_now - 1, "air")
    b.fill(cx - 1, wall_top + spire + 1, cz - 1,
           cx + 1, wall_top + spire + 1, cz + 1, BLACK)
    b.set(cx, wall_top + spire + 2, cz, "end_rod")
    for x in (x1, x2):
        for z in (z1, z2):
            b.fill(x, wall_top + 1, z, x, wall_top + 3, z, TRIM)


def curtain_wall(b):
    b.fill(6, 0, 7, 66, 0, 66, FLOOR)
    b.fill(6, 1, 7, 66, 10, 7, STONE)
    b.fill(6, 1, 66, 66, 10, 66, STONE)
    b.fill(6, 1, 8, 6, 10, 65, STONE)
    b.fill(66, 1, 8, 66, 10, 65, STONE)
    for x in range(8, 66, 4):
        b.fill(x, 11, 7, x + 1, 12, 7, TRIM)
        b.fill(x, 11, 66, x + 1, 12, 66, TRIM)
    for z in range(11, 66, 4):
        b.fill(6, 11, z, 6, 12, z + 1, TRIM)
        b.fill(66, 11, z, 66, 12, z + 1, TRIM)
    for x in range(12, 64, 6):
        b.set(x, 6, 7, "iron_bars")
        b.set(x, 6, 66, "iron_bars")
    for z in range(14, 64, 6):
        b.set(6, 6, z, "iron_bars")
        b.set(66, 6, z, "iron_bars")
    # Open the northern curtain wall for the gate.
    b.clear(31, 1, 7, 41, 7, 7)
    b.fill(30, 8, 7, 42, 10, 7, BLACK)


def gatehouse(b):
    spired_tower(b, 30, 8, radius=3, wall_top=22, spire=6)
    spired_tower(b, 42, 8, radius=3, wall_top=22, spire=6)
    b.fill(33, 0, 1, 39, 0, 15, FLOOR)
    b.fill(32, 1, 1, 40, 14, 15, STONE)
    b.clear(33, 1, 2, 39, 11, 14)
    b.clear(34, 1, 1, 38, 7, 15)
    for z in (2, 7, 12, 15):
        b.fill(33, 8, z, 39, 8, z, BLACK)
        b.fill(33, 9, z, 33, 11, z, TRIM)
        b.fill(39, 9, z, 39, 11, z, TRIM)
    for x in (32, 40):
        b.fill(x, 1, 1, x, 13, 15, BLACK)
    # Lowered iron grille at the entry: lift/remove it while customizing.
    b.clear(34, 1, 7, 38, 6, 8)
    b.fill(34, 1, 7, 38, 1, 8, BLACK)
    b.fill(34, 7, 7, 38, 7, 8, BLACK)
    b.fill(34, 2, 7, 38, 6, 7, "iron_bars")
    b.fill(34, 2, 8, 38, 6, 8, "iron_bars")
    b.fill(32, 14, 0, 40, 14, 16, TILE)
    for x in (33, 39):
        b.fill(x, 15, 3, x, 17, 5, TRIM)
        b.fill(x, 15, 11, x, 17, 13, TRIM)
    b.lantern(36, 10, 5, hanging=True, soul=True)
    b.set(35, 2, 2, "polished_blackstone_pressure_plate")
    b.set(37, 2, 2, "polished_blackstone_pressure_plate")


def small_hall(b, x1, z1, x2, z2, height, *, floor=WOOD, wall=STONE, roof=TILE):
    b.fill(x1, 0, z1, x2, 0, z2, floor)
    b.fill(x1, 1, z1, x2, height, z2, wall)
    b.clear(x1 + 1, 1, z1 + 1, x2 - 1, height - 1, z2 - 1)
    b.fill(x1, height, z1, x2, height, z2, roof)
    b.clear(x1 + 1, height, z1 + 1, x2 - 1, height, z2 - 1)
    for x in range(x1 + 2, x2 - 1, 4):
        b.fill(x, 1, z1, x, height - 1, z1, BLACK)
        b.fill(x, 1, z2, x, height - 1, z2, BLACK)


def barracks(b):
    small_hall(b, 9, 28, 17, 43, 8, floor=WOOD, wall=STONE, roof=TILE)
    for inset in range(1, 4):
        y = 8 + inset
        b.fill(9 + inset, y, 27, 17 - inset, y, 44, BLACK if inset == 1 else TILE)
    for z in (31, 35, 39):
        b.set(10, 2, z, "red_bed[facing=east,part=foot,occupied=false]")
        b.set(11, 2, z, "red_bed[facing=east,part=head,occupied=false]")
        b.set(15, 2, z, "barrel[facing=up]")
        b.lantern(13, 6, z, hanging=True)
    b.fill(12, 2, 30, 14, 2, 30, "dark_oak_slab[type=top]")
    b.set(13, 3, 30, "lectern[facing=south,has_book=false]")
    b.clear(12, 1, 28, 14, 3, 28)
    b.fill(12, 1, 28, 14, 1, 28, BLACK)
    b.set(12, 3, 28, "iron_door[facing=south,half=lower,hinge=left,open=false,powered=false]")
    b.set(12, 4, 28, "iron_door[facing=south,half=upper,hinge=left,open=false,powered=false]")
    b.set(13, 3, 28, "iron_door[facing=south,half=lower,hinge=right,open=false,powered=false]")
    b.set(13, 4, 28, "iron_door[facing=south,half=upper,hinge=right,open=false,powered=false]")


def stable(b):
    small_hall(b, 55, 28, 63, 43, 7, floor="coarse_dirt", wall=STONE, roof=TILE)
    for z in (31, 35, 39):
        b.fill(56, 1, z, 62, 1, z, WOOD)
        b.fill(57, 2, z, 57, 4, z, "dark_oak_fence")
        b.fill(61, 2, z, 61, 4, z, "dark_oak_fence")
        b.set(59, 2, z + 2, "hay_block")
        b.set(58, 2, z + 1, "cauldron")
    b.clear(58, 1, 28, 60, 4, 28)
    b.fill(58, 1, 28, 60, 1, 28, BLACK)
    b.lantern(59, 6, 35, hanging=True)


def chapel(b):
    small_hall(b, 7, 44, 16, 58, 12, floor="polished_andesite", wall=STONE, roof=BLACK)
    b.fill(9, 13, 46, 14, 13, 57, TILE)
    for inset in range(1, 4):
        b.fill(7 + inset, 12 + inset, 43, 16 - inset, 12 + inset, 59, BLACK if inset == 1 else TILE)
    b.fill(9, 14, 46, 9, 21, 57, STONE)
    b.fill(14, 14, 46, 14, 21, 57, STONE)
    for z in (48, 52, 56):
        b.set(9, 17, z, "purple_stained_glass")
        b.set(9, 18, z, "purple_stained_glass")
        b.set(14, 17, z, "purple_stained_glass")
        b.set(14, 18, z, "purple_stained_glass")
    b.fill(9, 22, 46, 14, 22, 57, BLACK)
    for z in (48, 52, 56):
        b.fill(10, 2, z, 13, 2, z, "dark_oak_slab[type=top]")
        b.set(11, 3, z, "dark_oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]")
    b.fill(10, 1, 56, 13, 1, 57, BLACK)
    b.fill(10, 2, 56, 13, 2, 56, "quartz_block")
    b.set(11, 3, 56, "amethyst_block")
    b.set(10, 3, 56, "candle[lit=true]")
    b.set(13, 3, 56, "soul_lantern")
    for x in range(10, 14):
        b.set(x, 7, 44, "purple_stained_glass_pane")
    b.fill(10, 8, 44, 13, 10, 44, "purple_stained_glass")
    b.lantern(11, 10, 51, hanging=True, soul=True)
    b.sign(11, 2, 58, "south", "The Chapel", "of the Hollow Crown")


def garden(b):
    for x1, x2, z1, z2 in ((57, 64, 44, 46), (57, 64, 56, 58),
                           (57, 58, 46, 56), (63, 64, 46, 56)):
        b.fill(x1, 1, z1, x2, 2, z2, "moss_block")
    b.fill(59, 0, 49, 62, 0, 53, "polished_andesite")
    b.fill(60, 1, 50, 61, 1, 52, "water")
    b.fill(60, 2, 51, 61, 4, 51, BLACK)
    b.fill(59, 5, 50, 62, 5, 52, TILE)
    b.set(60, 6, 51, "water")
    for x, z in ((59, 47), (62, 47), (59, 55), (62, 55)):
        b.fill(x, 1, z, x, 4, z, TRIM)
        b.lantern(x, 5, z, soul=True)
    for x in range(59, 63):
        b.set(x, 1, 48, "wither_rose" if x % 2 else "red_tulip")
        b.set(x, 1, 55, "red_tulip" if x % 2 else "wither_rose")
    b.furniture(61, 1, 54, "refurbished_furniture:gray_sofa[facing=west,shape=middle]",
                "dark_oak_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]")


def great_hall(b):
    b.fill(16, 0, 18, 56, 0, 56, FLOOR)
    b.fill(16, 1, 18, 56, 18, 56, STONE)
    b.clear(18, 1, 20, 54, 17, 54)
    b.fill(18, 0, 20, 54, 0, 54, FLOOR)
    # Left and right wings are designed for a library and an armory.
    b.fill(18, 1, 24, 23, 10, 51, WOOD)
    b.clear(19, 1, 25, 22, 9, 50)
    b.fill(18, 0, 24, 23, 0, 51, WOOD)
    b.fill(49, 1, 24, 54, 10, 51, WOOD)
    b.clear(50, 1, 25, 53, 9, 50)
    b.fill(49, 0, 24, 54, 0, 51, WOOD)
    b.fill(24, 1, 22, 48, 25, 53, STONE)
    b.clear(25, 1, 23, 47, 24, 52)
    b.fill(25, 0, 23, 47, 0, 52, FLOOR)
    b.fill(25, 25, 23, 47, 25, 52, BLACK)
    b.clear(34, 1, 22, 39, 5, 22)
    b.fill(34, 1, 22, 39, 1, 22, BLACK)
    b.fill(34, 1, 23, 39, 4, 23, "air")
    b.set(35, 1, 22, "dark_oak_door[facing=south,half=lower,hinge=left,open=false,powered=false]")
    b.set(35, 2, 22, "dark_oak_door[facing=south,half=upper,hinge=left,open=false,powered=false]")
    b.set(36, 1, 22, "dark_oak_door[facing=south,half=lower,hinge=right,open=false,powered=false]")
    b.set(36, 2, 22, "dark_oak_door[facing=south,half=upper,hinge=right,open=false,powered=false]")
    b.clear(24, 1, 34, 24, 4, 39)
    b.clear(48, 1, 34, 48, 4, 39)
    for z in (28, 34, 40, 46):
        for y in range(5, 15):
            b.set(24, y, z, "purple_stained_glass")
            b.set(48, y, z, "purple_stained_glass")
        b.set(24, 15, z, BLACK)
        b.set(48, 15, z, BLACK)
    for x in (29, 35, 41):
        for y in range(6, 16):
            b.set(x, y, 53, "purple_stained_glass")
    for x in (26, 30, 42, 46):
        for z in (24, 32, 40, 50):
            b.fill(x, 1, z, x, 20, z, TRIM)
            b.fill(x - 1, 4, z - 1, x + 1, 4, z + 1, BLACK)
            b.fill(x - 1, 16, z - 1, x + 1, 16, z + 1, BLACK)
    for z in (25, 31, 37, 43, 49, 52):
        b.fill(25, 21, z, 47, 21, z, BLACK)
        b.fill(25, 22, z, 25, 24, z, TRIM)
        b.fill(47, 22, z, 47, 24, z, TRIM)
    for x in (27, 33, 39, 45):
        b.fill(x, 24, 24, x, 24, 52, TRIM)
    b.fill(27, 11, 27, 30, 11, 49, WOOD)
    b.fill(42, 11, 27, 45, 11, 49, WOOD)
    b.clear(28, 11, 28, 29, 11, 48)
    b.clear(43, 11, 28, 44, 11, 48)
    for z in range(28, 49, 2):
        b.set(31, 12, z, "dark_oak_fence")
        b.set(41, 12, z, "dark_oak_fence")
    b.fill(35, 1, 24, 38, 1, 46, RED)
    for z in (31, 36, 41):
        for x in (29, 30, 31, 42, 43, 44):
            b.set(x, 1, z, "dark_oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]")
            if x in (29, 44):
                b.set(x, 2, z, "dark_oak_fence")
        b.furniture(32, 1, z, "refurbished_furniture:gray_sofa[facing=south,shape=left]",
                    "dark_oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]")
        b.furniture(41, 1, z, "refurbished_furniture:gray_sofa[facing=south,shape=right]",
                    "dark_oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]")
    b.fill(29, 1, 46, 43, 1, 51, BLACK)
    b.fill(31, 2, 47, 41, 2, 51, "smooth_stone")
    b.fill(33, 3, 48, 39, 3, 51, TILE)
    b.fill(34, 4, 49, 38, 4, 50, RED)
    b.fill(34, 5, 50, 38, 9, 50, BLACK)
    b.fill(35, 6, 51, 37, 8, 51, "red_wool")
    b.fill(35, 5, 49, 37, 5, 49, "dark_oak_slab[type=top]")
    b.set(36, 6, 49, "dark_oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]")
    for x in (34, 38):
        b.fill(x, 5, 48, x, 7, 49, TRIM)
        b.set(x, 8, 49, "soul_lantern")
    b.fill(32, 10, 49, 40, 10, 51, BLACK)
    b.fill(33, 11, 50, 39, 11, 50, "red_wool")
    for x in (27, 45):
        b.fill(x, 8, 26, x, 14, 26, "dark_oak_fence")
        b.set(x, 15, 26, "red_banner")
    for x, z in ((28, 27), (44, 27), (28, 49), (44, 49)):
        b.fill(x, 1, z, x, 2, z, BLACK)
        b.set(x, 3, z, "soul_campfire[lit=true,signal_fire=false,waterlogged=false]")
    b.fill(35, 18, 36, 37, 18, 38, "chain")
    b.lantern(36, 17, 37, hanging=True, soul=True)
    for x, z in ((32, 33), (40, 33), (32, 43), (40, 43)):
        b.set(x, 17, z, "chain")
        b.lantern(x, 16, z, hanging=True)
    # Library: bookshelves, lecterns, candles, a sofa and a named sign.
    for z in (27, 31, 35, 39, 43, 47):
        b.fill(19, 1, z, 19, 7, z, "bookshelf")
        b.set(20, 1, z, "lectern[facing=east,has_book=false]")
    b.fill(20, 1, 27, 22, 1, 27, WOOD)
    b.set(21, 2, 27, "candle[lit=true]")
    b.furniture(21, 1, 30, "refurbished_furniture:gray_sofa[facing=south,shape=middle]",
                "dark_oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]")
    b.lantern(21, 8, 37, hanging=True)
    b.sign(21, 2, 49, "west", "Royal Library", "Restricted archives")
    # Armory: storage racks, anvils, smithing block and loot chest.
    for z in (27, 31, 35, 39, 43, 47):
        b.fill(53, 1, z, 53, 6, z, "barrel[facing=up]")
        b.set(50, 2, z, "grindstone[face=wall,facing=east]")
    b.fill(50, 1, 27, 52, 1, 27, BLACK)
    b.set(51, 2, 27, "anvil[facing=south]")
    b.set(52, 2, 27, "smithing_table")
    b.loot(50, 1, 47, "north", "minecraft:chests/stronghold_corridor")
    b.sign(51, 2, 49, "east", "Royal Armory", "Weapons and plate")


def roofline(b):
    for x in range(24, 49):
        b.set(x, 26, 23, BLACK)
        b.set(x, 26, 52, BLACK)
    for z in range(24, 53):
        b.set(24, 26, z, BLACK)
        b.set(48, 26, z, BLACK)
    for x in range(27, 47, 3):
        b.fill(x, 26, 24, x, 28, 24, TRIM)
        b.fill(x, 26, 51, x, 28, 51, TRIM)
    for z in (27, 33, 39, 45, 51):
        b.fill(25, 26, z, 25, 28, z, TRIM)
        b.fill(47, 26, z, 47, 28, z, TRIM)
    for cx, cz in ((27, 24), (45, 24), (27, 51), (45, 51)):
        b.fill(cx - 1, 26, cz - 1, cx + 1, 26, cz + 1, BLACK)
        for level in range(1, 5):
            r = max(0, 2 - level // 2)
            b.fill(cx - r, 26 + level, cz - r, cx + r, 26 + level, cz + r,
                   TILE if level % 2 else BLACK)
        b.set(cx, 31, cz, "end_rod")


def build(b):
    curtain_wall(b)
    gatehouse(b)
    for cx, cz in ((9, 10), (63, 10), (9, 63), (63, 63)):
        spired_tower(b, cx, cz, radius=3, wall_top=17, spire=5)
    barracks(b)
    stable(b)
    chapel(b)
    garden(b)
    great_hall(b)
    for cx, cz in ((20, 22), (52, 22), (20, 52), (52, 52)):
        spired_tower(b, cx, cz, radius=3, wall_top=30, spire=8)
    roofline(b)
    b.fill(33, 0, 0, 39, 0, 21, "polished_andesite")
    b.fill(30, 0, 15, 42, 0, 20, "deepslate_tile_slab[type=top]")
    b.fill(35, 1, 14, 37, 1, 17, RED)
    for x, z in ((26, 14), (46, 14), (26, 19), (46, 19)):
        b.fill(x - 1, 0, z - 1, x + 1, 0, z + 1, BLACK)
        b.set(x, 1, z, "soul_lantern")
    for x in (27, 45):
        b.fill(x, 1, 17, x, 3, 17, TRIM)
        b.set(x, 4, 17, "polished_blackstone_wall")
        b.set(x, 5, 17, "red_banner")
    b.route("Entrance", 36, 1, 0)
