"""Baal's Bull Gate, a citadel of terraces and columned courts."""


STONE = 'cut_sandstone'
TRIM = 'smooth_sandstone'
DARK = 'polished_blackstone_bricks'
BLUE = 'blue_terracotta'
GOLD = 'raw_gold_block'
WOOD = 'dark_oak_planks'


def rim(b, x1, z1, x2, z2, y1, y2, material):
    b.fill(x1, y1, z1, x2, y2, z1, material)
    b.fill(x1, y1, z2, x2, y2, z2, material)
    b.fill(x1, y1, z1, x1, y2, z2, material)
    b.fill(x2, y1, z1, x2, y2, z2, material)


def bull(b, x, y, z, material):
    b.fill(x-2,y,z-1,x+2,y,z+4,DARK)
    for dx in (-1,1):
        for dz in (0,3):
            b.fill(x+dx,y+1,z+dz,x+dx,y+3,z+dz,material)
    b.fill(x-1,y+4,z,x+1,y+5,z+4,material)
    b.fill(x-1,y+4,z-2,x+1,y+6,z,material)
    b.set(x,y+4,z-3,material)
    for side in (-1,1):
        b.set(x+side,y+5,z-2,DARK)
        b.fill(x+side,y+7,z-1,x+2*side,y+7,z-1,TRIM)
        b.set(x+2*side,y+8,z-1,TRIM)
        for feather in range(4):
            b.fill(x+2*side,y+4,z+1+feather,x+2*side,y+8-feather,z+1+feather,material)


def lintel(b, x, z, y, top):
    for sx in (-1, 1):
        b.fill(x+sx*4,y,z-1,x+sx*7,top,z+2,STONE)
        b.fill(x+sx*5,y+1,z-2,x+sx*6,top-2,z-2,BLUE)
        b.set(x+sx*5,top-3,z-3,'ochre_froglight')
    b.fill(x-7,top-1,z-2,x+7,top+1,z+3,BLUE)
    for layer in range(3):
        b.fill(x-9+layer,top+2+layer,z-3+layer,x+9-layer,top+2+layer,z+4-layer,TRIM)
    for tx in range(x-6,x+7,2):
        b.set(tx,top,z-2,GOLD)


def column(b, x, z, y, top):
    b.fill(x-1,y,z-1,x+1,y+1,z+1,TRIM)
    b.fill(x,y+2,z,x,top-3,z,'quartz_pillar')
    for px in (x-1,x+1):
        b.fill(px,y+2,z,px,top-4,z,'sandstone_wall')
    b.fill(x-1,top-3,z-1,x+1,top-2,z+1,BLUE)
    b.fill(x-2,top-1,z,x+2,top,z,TRIM)
    for px in (x-2,x+2):
        b.set(px,top-1,z-1,'ochre_froglight')


def build(b):
    # Lower approach and split stairs arrive at a gate above the flat apron.
    b.fill(-24,0,0,24,0,12,TRIM)
    b.fill(-37,0,10,37,4,78,STONE)
    for z in range(10,15):
        for center in (-9,9):
            b.clear(center-3,z-9,z,center+3,7,z)
            b.fill(center-3,z-10,z,center+3,z-10,z,'smooth_sandstone_stairs[facing=south]')
    b.fill(-37,3,10,37,3,10,BLUE)
    for center in (-9,9):
        b.clear(center-3,1,10,center+3,4,10)
        b.set(center,0,10,'smooth_sandstone_stairs[facing=south]')
    b.fill(-4,0,0,4,0,9,'polished_blackstone')
    for x in (-16,16):
        bull(b,x,1,5,TRIM)
    lintel(b,0,17,5,17)
    for level in (5,8,11):
        rim(b,-37,16,37,78,level,level+1,BLUE if level==11 else STONE)
    rim(b,-37,16,37,78,5,12,STONE)
    b.clear(-15,5,16,15,13,18)
    lintel(b,0,17,5,17)
    rim(b,-38,15,38,79,12,12,TRIM)
    b.clear(-8,12,15,8,12,15)
    for x in (-32,32):
        for z, high in ((20,24),(73,27)):
            for layer in range(4):
                radius=6-layer
                bottom=5 if layer==0 else high-8+layer*2
                top=high-8+layer*2+1
                rim(b,x-radius,z-radius,x+radius,z+radius,bottom,top,STONE)
                rim(b,x-radius-1,z-radius-1,x+radius+1,z+radius+1,top,top,BLUE if layer==0 else TRIM)
            b.fill(x-3,high,z-3,x+3,high,z+3,TRIM)
            for dx in (-3,3):
                b.set(x+dx,high+1,z,'shroomlight')
    # The parade court leads to a raised audience terrace.
    b.fill(-10,4,20,10,4,49,TRIM)
    b.fill(-2,4,19,2,4,43,'yellow_terracotta')
    for x in (-9,9):
        for z in range(23,48,8):
            b.fill(x-1,5,z-1,x+1,5,z+1,BLUE)
            b.set(x,6,z,'copper_bulb[lit=true]')
    for x, label in ((-20,'Training Yard'),(20,'Tribute Garden')):
        b.fill(x-8,4,25,x+8,4,43,'packed_mud' if x<0 else TRIM)
        b.fill(x-8,5,25,x+8,5,25,'sandstone_wall')
        b.clear(x-2,5,25,x+2,5,25)
        b.fill(x-7,5,27,x-7,5,40,STONE)
        b.sign(x-6,6,25,'north',label,wood='birch')
        b.route(label,x,5,32)
    for z in (30,36,40):
        b.set(-26,6,z,'target')
        b.set(-26,5,z,'dark_oak_fence')
    b.loot(-16,5,40,'north','kingsrequiem:chests/baal_castle',block='barrel')
    for x in (15,25):
        b.fill(x-2,4,29,x+2,4,39,BLUE)
        b.fill(x-1,4,30,x+1,4,38,'water')
        for z in (29,39):
            b.set(x,5,z,'flowering_azalea')
    for i in range(6):
        b.fill(-11,5+i,44+i,11,5+i,44+i,'smooth_sandstone_stairs[facing=south]')
        if i:
            b.fill(-11,5,44+i,11,4+i,44+i,STONE)
    b.fill(-29,5,50,29,10,74,STONE)
    b.fill(-26,10,50,26,10,74,TRIM)
    # Side service rooms share the same skirting and blue friezes as the throne hall.
    for x, label in ((-22,'Armory'),(22,'Treasury')):
        b.fill(x-6,11,51,x+6,20,69,STONE)
        b.clear(x-5,11,52,x+5,18,68)
        b.clear(x-2,11,51,x+2,15,52)
        b.fill(x-7,19,50,x+7,19,70,BLUE)
        b.fill(x-8,20,49,x+8,20,71,TRIM)
        b.sign(x-3,13,50,'north',label,wood='birch')
        for z in range(54,68,3):
            b.set(x-4,11,z,'smithing_table' if x<0 else 'decorated_pot')
            b.furniture(x+4,11,z,'refurbished_furniture:oak_crate[open=false]','barrel[facing=west]')
            b.lantern(x-1,18,z,hanging=True)
        b.loot(x,11,67,'north','kingsrequiem:chests/baal_castle')
        b.route(label,x,11,55)
    b.fill(-29,10,47,-12,10,52,TRIM)
    b.fill(12,10,47,29,10,52,TRIM)
    for z in range(53,69,5):
        for x in (-12,-7,7,12):
            column(b,x,z,11,24)
        b.fill(-14,25,z,14,25,z,WOOD)
    b.fill(-16,26,51,16,26,72,WOOD)
    for i in range(6):
        b.fill(-18+i,27+i,50+i//2,18-i,27+i,73-i//2,TRIM if i%2==0 else STONE)
    for x in range(-17,18,2):
        b.set(x,27,49,BLUE)
        b.set(x,28,50,GOLD)
    for i in range(4):
        b.fill(-8+i,33+i,57+i,8-i,33+i,68-i,BLUE if i==3 else STONE)
    for x in (-3,3):
        bull(b,x,37,63,TRIM)
    for x in (-14,14):
        b.fill(x,11,64,x,24,72,STONE)
        b.fill(x,15,66,x,17,68,'blue_stained_glass')
    for x in (-10,10):
        for z in (59,64):
            b.furniture(x,11,z,'handcrafted:oak_bench[color=blue,facing=north]',
                        'oak_stairs[facing=north]')
    b.fill(-14,11,72,14,24,72,STONE)
    b.fill(-11,11,71,11,12,71,BLUE)
    b.fill(-4,11,67,4,11,70,DARK)
    b.fill(-3,12,68,3,12,70,DARK)
    b.fill(-2,13,69,2,14,70,GOLD)
    b.fill(-2,15,70,2,19,70,BLUE)
    b.set(0,12,67,'polished_blackstone_brick_stairs[facing=south]')
    b.set(0,13,68,BLUE)
    b.set(-1,14,68,GOLD)
    b.set(1,14,68,GOLD)
    b.entity(.5,14,68.5,'kingsrequiem:baal',yaw=180,PersistenceRequired=True,NpcDuty='throne')
    b.fill(-2,11,52,2,11,65,'red_carpet')
    b.loot(8,11,70,'north','kingsrequiem:chests/baal_castle')
    b.route('Entrance',0,1,1)
    b.route('Bull Gate',0,5,18)
    b.route('Columned Audience Hall',0,11,54)
    b.route('Throne Dais',3,12,67)
