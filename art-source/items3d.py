"""Draws the 3D models and textures of Minecraft's weapons, tools, food, vessels and materials into the built-in resource pack.
Run from the app folder: python3 art-source/items3d.py

Each model lies where Minecraft's flat picture lay (grip, length, plane), so how it is held, swung, thrown
and stuck is unchanged. Shapes are written as (u, v): u up the picture's diagonal from the middle, towards
the tip; v across it, towards the picture's upper left. One unit is one pixel of the picture."""
import json, math, os, random, shutil, struct, zlib

PACK = 'src/main/resources/resourcepacks/item_models/'
TEX = 'realhumancraft:item/gear/'

# ---------------------------------------------------------------- textures: 64x64, columns of 16 pixels

def png(path, pixels):
    deep = len(pixels[0][0])
    def chunk(kind, data): return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    raw = b''.join(b'\0' + bytes(c for p in row for c in p) for row in pixels)
    with open(path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>2I5B', len(pixels[0]), len(pixels), 8, 6 if deep == 4 else 2, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))

def shade(c, k): return tuple(max(0, min(255, round(x * k))) for x in c)

def tile(kind, base, w, h, rnd):
    """How much lighter or darker each pixel is."""
    column = [rnd.uniform(-1, 1) for _ in range(w)]
    blot = [[rnd.uniform(-1, 1) for _ in range(w // 4 + 2)] for _ in range(h // 4 + 2)]
    def pixel(x, y):
        n = rnd.uniform(-1, 1)
        if kind == 'grain':  # wood: lines along the length, a few dark ones
            k = 1 + .13 * column[(x + (y // 11)) % w] + .04 * n + .06 * math.sin(y * .35 + 5 * column[x])
            if (x * 7 + y // 6) % 23 == 0: k -= .22
        elif kind == 'stone':
            k = 1 + .14 * blot[y // 4][x // 4] + .1 * n
            if rnd.random() < .04: k -= .25
        elif kind == 'brushed':  # forged metal: fine strokes along the length
            k = 1 + .06 * column[x] + .03 * n + .05 * math.sin((y + 9 * column[x]) * .21)
        elif kind == 'facet':  # cut crystal: flat triangles
            a, b = (x + y) // 7, (x - y) // 9
            k = 1 + (.17, -.08, .04, -.14, .09)[(a * 3 + b * 5) % 5] + .03 * n
            if (x + y) % 7 == 0: k += .12
        elif kind == 'veined':  # netherite: dark, mottled, with darker seams
            k = 1 + .2 * blot[y // 4][x // 4] + .06 * n
            if abs((x + 3 * math.sin(y * .4)) % 11 - 5) < .6: k -= .3
        elif kind == 'wrap':  # a strap wound round
            k = 1.05 + .06 * n - (.4 if (y + x // 3) % 5 == 0 else 0) + (.15 if (y + x // 3) % 5 == 1 else 0)
        elif kind == 'cord': k = 1 + (.1 if (x + y) % 3 == 0 else -.05) + .03 * n
        elif kind == 'feather': k = 1 + .08 * n - (.25 if (y - x) % 4 == 0 else 0)
        elif kind == 'flame': k = 1 + .12 * n + .2 * blot[y // 4][x // 4]
        else: k = 1 + .06 * n
        return shade(base, k)
    return [[pixel(x, y) for x in range(w)] for y in range(h)]

def sheet(name, tiles, height):
    rnd = random.Random(name)
    rows = []
    for start in range(0, len(tiles), 4):
        drawn = [tile(kind, base, 16, height, rnd) for kind, base in tiles[start:start + 4]]
        drawn += [[[(0, 0, 0)] * 16] * height] * (4 - len(drawn))
        rows += [sum((d[y] for d in drawn), []) for y in range(height)]
    png(PACK + 'assets/realhumancraft/textures/item/gear/%s.png' % name, rows)

# A material: flat, edge, spine.
MATERIALS = {'wooden': ('grain', (158, 118, 66)), 'stone': ('stone', (128, 126, 122)), 'iron': ('brushed', (184, 188, 192)),
             'golden': ('brushed', (236, 196, 62)), 'diamond': ('facet', (76, 204, 196)), 'netherite': ('veined', (74, 62, 66)),
             'trident': ('veined', (66, 138, 122))}
# What the materials share; four in a row.
PARTS = ['haft', 'leather', 'string', 'dark', 'flint', 'feather', 'flame', 'red']
PART_TILES = [('grain', (112, 80, 44)), ('wrap', (88, 52, 36)), ('cord', (214, 210, 200)), ('brushed', (92, 94, 100)),
              ('stone', (58, 58, 62)), ('feather', (226, 224, 218)), ('flame', (255, 176, 44)), ('wrap', (172, 44, 36))]

# ---------------------------------------------------------------- shapes

def glob_xy(u, v):
    r = math.sqrt(.5)
    return 8 + (u - v) * r, 8 + (u + v) * r

def make(part, cx, cy, w, h, t, angle, z=8, glow=False):
    return {'part': part, 'c': [cx, cy], 'lo': [cx - w / 2, cy - h / 2, z - t / 2], 'hi': [cx + w / 2, cy + h / 2, z + t / 2], 'a': angle, 'glow': glow}

def bar(part, a, b, width, t, z=8, glow=False, extra=0):
    """From one (u, v) point to another; the direction is brought to the nearest 22.5 degrees."""
    (x0, y0), (x1, y1) = glob_xy(*a), glob_xy(*b)
    length = math.hypot(x1 - x0, y1 - y0) + extra
    turn = round(math.degrees(math.atan2(y1 - y0, x1 - x0)) / 22.5) * 22.5 - 90  # of a box that stands on y
    turn, w, h = (turn + 90) % 180 - 90, width, length
    if turn > 45: turn, w, h = turn - 90, h, w
    elif turn < -45: turn, w, h = turn + 90, h, w
    return make(part, (x0 + x1) / 2, (y0 + y1) / 2, w, h, t, turn, z, glow)

def box(part, u0, u1, v0, v1, t, z=8):
    """Square to the diagonal."""
    return bar(part, (u0, (v0 + v1) / 2), (u1, (v0 + v1) / 2), v1 - v0, t, z)

def up(part, x0, x1, y0, y1, t, z=8, glow=False, angle=0):
    """Square to the picture itself."""
    return make(part, (x0 + x1) / 2, (y0 + y1) / 2, x1 - x0, y1 - y0, t, angle, z, glow)

def path(part, points, width, t, z=8):
    return [bar(part, a, b, width, t - .03 * (i % 2), z, extra=width * .45) for i, (a, b) in enumerate(zip(points, points[1:]))]

def haft(u0, u1, r=.65, part='haft'):
    """Roughly round: two boxes crossed."""
    return [box(part, u0, u1, -r, r, r * 1.45), box(part, u0 + .03, u1 - .03, -r * .72, r * .72, r * 2)]

def sword():
    out = haft(-9, -3.9, .6, 'leather')
    out += [box('leather', u, u + .35, -.72, .72, 1.3) for u in (-8.5, -7, -5.5)]
    out += [box('spine', -10.6, -8.8, -.95, .95, 1.3), box('spine', -10.3, -9.1, -1.25, 1.25, .9), box('flat', -11, -10.5, -.45, .45, .7)]
    out += [box('spine', -4.1, -2.8, -3.3, 3.3, 1.3), box('flat', -4.35, -2.55, -1.2, 1.2, 1.75),
            bar('spine', (-3.45, 3.1), (-2.3, 4.55), 1.05, 1.1), bar('spine', (-3.45, -3.1), (-2.3, -4.55), 1.05, 1.1)]
    # The blade: a ridge, the flats beside it and the thin edge, stepping in to the point.
    out += [box('edge', -2.9, 7.3, -1.65, 1.65, .22), box('flat', -2.9, 7.6, -1.15, 1.15, .55), box('spine', -2.9, 6.6, -.28, .28, .8),
            box('edge', 7.2, 8.8, -1.3, 1.3, .2), box('flat', 7.4, 9.2, -.75, .75, .45),
            box('edge', 8.7, 10.1, -.85, .85, .18), box('flat', 9, 10.4, -.35, .35, .32), box('edge', 10, 11.2, -.4, .4, .16)]
    return out

def axe():
    out = haft(-10, 6.6) + [box('leather', -9.6, -6.4, -.78, .78, 1.55), box('haft', -10.6, -9.9, -.85, .85, 1.5)]
    return out + [box('spine', 3, 6.2, -1.2, 1.1, 2.1), box('spine', 3.4, 5.8, -2.6, -1.1, 1.5),        # eye and poll
                  box('flat', 3.1, 6.3, 1, 2.3, 1.4), box('flat', 2.4, 6.7, 2.2, 3.3, .9),            # cheek, widening
                  box('flat', 1.7, 7, 3.2, 4.1, .6), box('edge', 1.2, 7.3, 4, 4.8, .25)]              # bit

def pickaxe():
    out = haft(-10, 6) + [box('leather', -9.6, -6.6, -.78, .78, 1.55), box('spine', 4.5, 7.3, -1.1, 1.1, 1.9)]
    for side in (1, -1):
        p = [(u, v * side) for u, v in ((6.3, .6), (5.9, 2.8), (4.8, 4.6), (3.3, 6), (1.8, 6.6))]
        out += [bar('flat', p[0], p[1], 1.6, 1.35, extra=.5), bar('flat', p[1], p[2], 1.3, 1.05, extra=.5),
                bar('flat', p[2], p[3], .95, .8, extra=.4), bar('edge', p[3], p[4], .55, .5, extra=.3)]
    return out

def shovel():
    out = haft(-10, 2.6) + [box('leather', -9.6, -6.6, -.78, .78, 1.55), box('haft', -10.7, -9.9, -1.3, 1.3, 1.1)]
    out += [box('spine', 1.4, 3.8, -.85, .85, 1.7)]  # socket
    # Cupped: the sides stand out to the front of the middle.
    out += [box('flat', 3.2, 8.8, -1.5, 1.5, .4, 7.8), box('spine', 3.3, 7.4, -.3, .3, .5, 7.55)]
    for s in (1, -1):
        out += [box('flat', 3.4, 8.6, *sorted((1.3 * s, 2.2 * s)), .4, 8.1), box('edge', 4, 8.2, *sorted((2.05 * s, 2.7 * s)), .35, 8.4),
                box('spine', 3.0, 3.8, *sorted((.8 * s, 2.0 * s)), .7, 8)]
    return out + [box('edge', 8.6, 9.8, -1.8, 1.8, .3, 7.95), box('edge', 9.6, 10.6, -1.0, 1.0, .25, 8)]

def hoe():
    out = haft(-10, 7) + [box('leather', -9.6, -6.6, -.78, .78, 1.55), box('spine', 4.6, 7.4, -1, 1, 1.8)]
    out += [box('spine', 5.5, 6.9, -2, -.8, 1.1), box('flat', 5.5, 6.9, .8, 3.2, .9), box('flat', 5, 6.8, 3, 4.3, .75),
            box('flat', 3.6, 5.2, 3.3, 4.5, .55), box('edge', 2.6, 3.8, 3.35, 4.55, .22), box('edge', 2.8, 6.6, 4.35, 4.9, .25)]
    return out

def mace():
    out = haft(-9.6, 2.5, .7, 'dark') + [box('leather', -8.8, -4.6, -.85, .85, 1.7), box('spine', -11, -9.4, -1.1, 1.1, 1.6), box('spine', -4.7, -4, -1.1, 1.1, 1.9),
                                       box('spine', .9, 2.2, -1.2, 1.2, 2.2)]
    out += [box('flat', 2, 8, -2, 2, 3.6), box('flat', 2.6, 7.4, -2.5, 2.5, 3), box('spine', 7.8, 9, -1.3, 1.3, 2.4), box('edge', 8.8, 10.4, -.45, .45, .9)]
    for s in (1, -1):  # flanges, to the sides and to front and back
        out += [box('spine', 2.8, 7.2, *sorted((2.3 * s, 3.5 * s)), 1), box('edge', 3.6, 6.4, *sorted((3.3 * s, 4.2 * s)), .55),
                box('spine', 2.9, 7.1, -.55, .55, 1.1, 8 + 2.1 * s), box('edge', 3.7, 6.3, -.3, .3, .8, 8 + 2.9 * s)]
    return out

def trident():
    out = haft(-10.5, 3.4, .6, 'flat') + [box('spine', -11.2, -10, -1, 1, 1.5), box('leather', -7.6, -3.8, -.75, .75, 1.5), box('spine', .2, 1, -.9, .9, 1.7)]
    out += [box('spine', 2.6, 4, -3.4, 3.4, 1.3), box('flat', 2.2, 4.4, -1.1, 1.1, 1.7),
            box('flat', 3.8, 9.4, -.55, .55, .9), box('edge', 9, 10.2, -1.05, 1.05, .35), box('edge', 10.1, 11.2, -.55, .55, .3)]
    for s in (1, -1):
        out += [bar('flat', (3.4, 3 * s), (8.4, 3 * s), .9, .8), bar('edge', (8, 3 * s), (9.8, 3 * s), .5, .35),
                bar('edge', (7.4, 2.8 * s), (6.2, 1.8 * s), .5, .5)]
    return out

def arrow_parts(u_or_v, tail, head, z=8):
    """An arrow from tail to head; u_or_v says which way it lies."""
    at = (lambda s, o=0: (s, o)) if u_or_v == 'u' else (lambda s, o=0: (o, s))
    d = 1 if head > tail else -1
    out = [bar('haft', at(tail), at(head - 1.6 * d), .45, .45, z),
           bar('dark', at(head - 2 * d), at(head - .9 * d), 1.6, .3, z), bar('dark', at(head - 1.1 * d), at(head - .2 * d), .9, .26, z),
           bar('flint', at(head - .4 * d), at(head + .3 * d), .35, .22, z), bar('dark', at(tail - .5 * d), at(tail + .1 * d), .65, .65, z)]
    for s in (1, -1):
        out += [bar('feather', at(tail + .5 * d, .5 * s), at(tail + 3.3 * d, .5 * s), .75, .12, z),
                bar('feather', at(tail + .3 * d, 1.05 * s), at(tail + 2.1 * d, 1.05 * s), .55, .1, z)]
    out += [bar('red', at(tail + .5 * d), at(tail + 3 * d), .12, 1.6, z)]  # the third feather, to the front
    return out

def arrow():
    return arrow_parts('u', -8.2, 8.4)

def bow(stage):
    """0 at rest, 1 to 3 as it is drawn."""
    bend, depth = (0, .5, 1.1, 1.7)[stage], (0, 1.6, 2.6, 3.5)[stage]
    out = []
    for s in (1, -1):
        limb = [(s * u, v) for u, v in ((1.6, 4.3), (4.2, 3.6 - bend * .2), (6.4, 2.2 - bend * .55), (8.1, .3 - bend))]
        out += [bar('haft', limb[0], limb[1], 1.25, 1.2, extra=.5), bar('haft', limb[1], limb[2], 1, .95, extra=.5),
                bar('haft', limb[2], limb[3], .75, .7, extra=.4), bar('dark', limb[3], (s * 9.3, .2 - bend), .55, .8, extra=.2)]
        tip = -bend + .1
        if stage == 0: out += [bar('string', (0, .1), (s * 8.5, .1), .22, .2)]
        else:
            turn = depth / math.tan(math.radians(22.5))  # the slanting stretch from the nock
            turn = min(turn, 8.4)
            nock = tip - turn * math.tan(math.radians(22.5))
            out += [bar('string', (0, nock), (s * turn, tip), .22, .2, extra=.1)]
            if turn < 8.3: out += [bar('string', (s * turn, tip), (s * 8.5, tip), .22, .18, extra=.1)]
    out += [box('leather', -2, 2, 3.65, 5.15, 1.7)]
    if stage:
        nock = -bend + .1 - min(depth / math.tan(math.radians(22.5)), 8.4) * math.tan(math.radians(22.5))
        out += arrow_parts('v', nock, nock + 12.6, 8.0)
    return out

def crossbow(string, load=None):
    """string: how far back it sits; load: None, 'arrow' or 'rocket'."""
    out = [box('haft', -.9, .9, -6.2, 4.4, 1.6, 7.3), box('haft', -1.25, 1.25, -10.6, -6, 2.1, 6.9),
           box('dark', -1.45, 1.45, -11.3, -10.4, 2.3, 6.85), box('dark', -1.15, 1.15, 2.4, 4.9, 2, 7.3),
           box('dark', -.3, .3, -4.2, -3.2, .7, 8.25), box('dark', -.25, .25, -3.6, -.4, .5, 6.35), box('leather', -1, 1, -5.6, -3.9, 1.9, 7.2),
           bar('dark', (0, 4.8), (0, 6.4), .5, .5, 7.3), bar('dark', (-1.6, 6.3), (1.6, 6.3), .5, .6, 7.3)]  # stirrup
    bend = string * .22
    for s in (1, -1):
        limb = [(s * u, v) for u, v in ((.8, 3.9), (3.6, 3.6 - bend * .2), (6, 2.5 - bend * .6), (8, .4 - bend))]
        out += [bar('dark', limb[0], limb[1], 1.2, 1.2, 7.4, extra=.5), bar('dark', limb[1], limb[2], .95, 1, 7.4, extra=.5),
                bar('dark', limb[2], limb[3], .75, .8, 7.4, extra=.4)]
        tip = .4 - bend
        if string < .5: out += [bar('string', (0, tip), (s * 8, tip), .25, .22, 8.2)]
        else:
            turn = min((tip + string) / math.tan(math.radians(22.5)), 8)
            out += [bar('string', (0, tip - turn * math.tan(math.radians(22.5))), (s * turn, tip), .25, .22, 8.2, extra=.1)]
            if turn < 7.9: out += [bar('string', (s * turn, tip), (s * 8, tip), .25, .2, 8.2, extra=.1)]
    if load == 'arrow': out += arrow_parts('v', -4, 6.8, 8.5)[:5]
    if load == 'rocket': out += [bar('red', (0, -2.6), (0, 3.2), 1.6, 1.6, 9), bar('string', (0, -.4), (0, .9), 1.75, 1.75, 9),
                                 bar('flint', (0, 3.1), (0, 4.4), 1.1, 1.1, 9), bar('flint', (0, 4.2), (0, 5.3), .5, .5, 9), bar('haft', (0, -5), (0, -2.4), .35, .35, 9)]
    return out

def shears():
    out = []
    # Two blades with their tangs cross at the screw; each tang ends in a loop for the fingers.
    for s, z in ((1, 8.3), (-1, 7.7)):
        out += [bar('flat', (1, 0), (4.8, 1.5 * s), 1.5, .5, z, extra=.3), bar('edge', (4.4, 1.35 * s), (7.6, 1.35 * s), .8, .4, z),
                bar('edge', (7.4, 1.25 * s), (8.6, 1.1 * s), .4, .3, z), bar('spine', (1.4, .1 * s), (-2.6, -1.6 * s), 1, .55, z, extra=.3),
                bar('leather', (-2.2, -1.5 * s), (-3.6, -3.4 * s), .9, .8, z, extra=.4), bar('leather', (-3.6, -3.4 * s), (-6.8, -3.4 * s), .9, .77, z, extra=.4),
                bar('leather', (-6.8, -3.4 * s), (-6.8, -1 * s), .9, .74, z, extra=.4), bar('leather', (-6.8, -1 * s), (-2.4, -1.3 * s), .8, .71, z, extra=.4)]
    return out + [box('dark', .5, 1.6, -.55, .55, 1.6)]

def flint_and_steel():
    # A striker bent into a C at the upper left, the flint at the lower right, as in the picture.
    out = [up('dark', 3, 4.6, 7.6, 12.8, 1.2), up('dark', 3.8, 5.6, 12.4, 14.2, 1.1), up('dark', 5.2, 8.8, 13.4, 15, 1.2), up('dark', 8.4, 10, 12, 14.2, 1.1),
           up('dark', 3.8, 5.6, 6.2, 8, 1.1), up('flat', 5.2, 8.2, 5.8, 7.2, 1.3), up('edge', 3.2, 3.9, 8, 12.4, 1.45)]
    # The flint rests against the striker's lower end.
    stone = [(9, 14, 2, 6.4, 2.2), (10, 13, 6, 8.2, 1.7), (11, 12.4, 8, 9.4, 1), (8, 9.4, 2.8, 5, 1.5), (10, 13.4, 1, 2.2, 1.6), (13.6, 15, 2.8, 5, 1.2)]
    return out + [up('flint', x0 - 1.1, x1 - 1.1, y0 + 1, y1 + 1, t) for x0, x1, y0, y1, t in stone]

def fishing_rod(cast):
    out = haft(-9.6, -2, .55) + [box('leather', -9.2, -5.2, -.72, .72, 1.45), box('haft', -10.3, -9.4, -.8, .8, 1.4), box('haft', -2.2, 3.8, -.4, .4, .75),
                                 box('haft', 3.6, 10.2, -.25, .25, .45), box('dark', -4.4, -2.8, -1.9, -.4, 1.3), box('flat', -3.9, -3.3, -2.3, -1.5, .7),
                                 box('dark', 3.4, 4, -.9, -.2, .3), box('dark', 9.7, 10.4, -.8, .2, .35)]
    if not cast:  # the line hangs from the tip to the float
        x, y = glob_xy(10, -.6)
        out += [up('string', x - .1, x + .1, 3.4, y, .16), up('red', x - .75, x + .75, 2.2, 3.6, 1.5), up('feather', x - .65, x + .65, 1.1, 2.25, 1.3), up('dark', x - .12, x + .12, .2, 1.2, .2)]
    return out

def torch():
    return [up('haft', 7.1, 8.9, 0, 8, 1.8), up('leather', 6.95, 9.05, 5.6, 7.3, 2.1), up('flint', 6.9, 9.1, 7.8, 9.2, 2.2),
            up('flame', 7, 9, 9, 10.6, 2, glow=True), up('flame', 7.4, 8.6, 10.4, 11.8, 1.2, glow=True), up('flame', 7.7, 8.3, 11.6, 12.8, .6, glow=True),
            up('flame', 6.6, 7.4, 9.4, 10.5, .8, glow=True), up('flame', 8.6, 9.3, 9.8, 11.1, .7, glow=True)]

# ---------------------------------------------------------------- food, books, vessels and materials

# Four by four tiles of 16x16 to a sheet; a part's name is its tile.
GOODS = {
    'apple': ('skin', (196, 36, 32)), 'leaf': ('skin', (74, 142, 52)), 'gold': ('brushed', (240, 198, 56)), 'crust': ('skin', (172, 112, 50)),
    'crumb': ('skin', (222, 180, 108)), 'carrot': ('skin', (232, 126, 30)), 'potato': ('skin', (196, 158, 88)), 'baked': ('skin', (176, 118, 52)),
    'mash': ('skin', (246, 214, 112)), 'beet': ('skin', (142, 34, 54)), 'melon': ('skin', (222, 56, 46)), 'rind': ('skin', (58, 124, 44)),
    'pith': ('skin', (214, 228, 170)), 'seed': ('skin', (44, 26, 22)), 'dough': ('skin', (198, 138, 68)), 'choc': ('skin', (86, 50, 30)),

    'beef': ('meat', (182, 46, 48)), 'fat': ('meat', (232, 208, 190)), 'seared': ('meat', (122, 68, 36)), 'char': ('meat', (62, 36, 24)),
    'pork': ('meat', (228, 128, 128)), 'poultry': ('meat', (232, 190, 160)), 'roast': ('meat', (184, 112, 44)), 'mutton': ('meat', (190, 62, 66)),
    'bone': ('skin', (228, 222, 202)), 'cod': ('scale', (170, 142, 108)), 'codmeat': ('meat', (206, 192, 164)), 'salmon': ('scale', (170, 62, 56)),
    'pink': ('meat', (226, 112, 82)), 'rot': ('meat', (150, 92, 58)), 'mould': ('meat', (104, 118, 60)), 'berry': ('skin', (168, 20, 44)),

    'cover': ('cover', (128, 70, 34)), 'page': ('page', (232, 226, 206)), 'ribbon': ('skin', (172, 40, 40)), 'violet': ('cover', (104, 50, 130)),
    'ink': ('skin', (36, 34, 42)), 'sheet': ('page', (238, 236, 224)), 'metal': ('brushed', (176, 180, 186)), 'rim': ('brushed', (116, 120, 128)),
    'water': ('flame', (52, 96, 208)), 'lava': ('flame', (236, 112, 20)), 'milk': ('skin', (240, 240, 234)), 'snow': ('skin', (232, 242, 250)),
    'cork': ('skin', (158, 112, 66)), 'bowlwood': ('grain', (132, 94, 54)), 'stew': ('meat', (168, 126, 88)), 'borscht': ('meat', (158, 28, 40)),

    'glass': ('glass', (198, 226, 236, 80)), 'liquid': ('skin', (232, 232, 232)), 'iron': ('brushed', (206, 208, 212)), 'ingold': ('brushed', (240, 200, 52)),
    'copper': ('brushed', (204, 110, 74)), 'diamondg': ('facet', (86, 214, 206)), 'emerald': ('facet', (40, 186, 90)), 'coal': ('coal', (44, 44, 48)),
    'charcoal': ('coal', (66, 52, 40)), 'cord': ('cord', (222, 220, 212)), 'hemp': ('cord', (172, 136, 86)), 'stickwood': ('grain', (138, 102, 56)),
    'mushroom': ('skin', (214, 190, 160)),
}
GOOD = list(GOODS)

def goods_sheets():
    rnd = random.Random('goods')
    for n in range(0, len(GOOD), 16):
        rows = []
        for start in range(n, n + 16, 4):
            drawn = []
            for name in GOOD[start:start + 4]:
                kind, base = GOODS[name]
                if kind == 'glass':  # thin, with a bright streak
                    drawn.append([[(240, 250, 255, 170) if x in (3, 4) else base for x in range(16)] for y in range(16)])
                    continue
                t = tile(kind if kind in ('grain', 'brushed', 'facet', 'cord', 'flame') else 'plain', base, 16, 16, rnd)
                blot = [[rnd.uniform(-1, 1) for _ in range(6)] for _ in range(6)]
                for y in range(16):
                    for x in range(16):
                        k = 1
                        if kind == 'skin': k = 1 + .09 * blot[y // 3][x // 3] - (.14 if rnd.random() < .04 else 0)
                        elif kind == 'meat': k = 1 + .14 * blot[y // 3][x // 3] + (.22 if (x + 2 * y + int(3 * blot[y // 4][x // 4])) % 11 == 0 else 0)
                        elif kind == 'scale': k = 1 + .08 * blot[y // 3][x // 3] + (.18 if (x + y) % 4 == 0 else 0) - (.14 if (x - y) % 4 == 0 else 0)
                        elif kind == 'cover': k = 1 + .08 * blot[y // 3][x // 3] + (.3 if x in (2, 13) or y in (2, 13) else 0)
                        elif kind == 'page': k = 1 - (.13 if y % 3 == 0 else 0)
                        elif kind == 'coal': k = 1 + .45 * blot[y // 3][x // 3] + (.5 if rnd.random() < .05 else 0)
                        t[y][x] = shade(t[y][x], k)
                drawn.append([[(tuple(p) + (255,))[:4] for p in row] for row in t])
            drawn += [[[(0, 0, 0, 0)] * 16] * 16] * (4 - len(drawn))
            rows += [sum((d[y] for d in drawn), []) for y in range(16)]
        png(PACK + 'assets/realhumancraft/textures/item/gear/goods%d.png' % (n // 16), rows)

def lathe(part, cx, slices, z=8, squash=1):
    """A turned shape about an upright axis: (y0, y1, radius) slices, each two boxes crossed."""
    out = []
    for y0, y1, r in slices:
        out += [up(part, cx - r, cx + r, y0, y1, r * 1.4 * squash, z), up(part, cx - r * .7, cx + r * .7, y0 + .03, y1 - .03, r * 2 * squash, z)]
    return out

def apple(skin='apple'):
    return lathe(skin, 8, [(2.6, 4, 2.4), (4, 6, 3.7), (6, 8.6, 4.1), (8.6, 10.2, 3.6), (10.2, 11, 2.2)]) + [
        up('stickwood', 7.6, 8.4, 10.6, 13.4, .8), up('leaf', 8.2, 11.2, 12, 13.6, .5)]

def bread():
    out = [bar('crust', (-6.2, 0), (6.2, 0), 5, 3.4), bar('crust', (-7.2, 0), (7.2, 0), 3.4, 2.6), bar('crumb', (-5.4, 0), (5.4, 0), 3.2, 4.2)]
    return out + [bar('crust', (u - .9, -1.9), (u + .9, 1.9), .8, 4.7) for u in (-3, 0, 3)]

def carrot():
    out = [bar('carrot', (a, 0), (b, 0), w, w * .9, extra=.3) for a, b, w in ((-7.6, -5, 1), (-5.2, -2, 2), (-2.2, 1.2, 3), (1, 4, 3.8), (3.8, 5.2, 2.9))]
    return out + [bar('leaf', (4.8, 0), (7.8, v), .9, .8 - .1 * i, extra=.3) for i, v in enumerate((-2.2, 0, 2.2))]

def potato(skin='potato', split=False):
    out = [bar(skin, (-4.6, .2), (4.4, -.2), 4.4, 3.6), bar(skin, (-5.6, 0), (5.6, 0), 2.8, 2.6), bar(skin, (-3.2, .5), (3, .3), 5.6, 2.8), bar(skin, (-3.6, -.4), (2.6, 0), 3.6, 4.4)]
    if split: out += [bar('mash', (-3, 0), (3, 0), 2, 4.9), bar('mash', (-2, 1.1), (1.6, -1), 1, 5.1), bar('char', (-4.6, -1.4), (-3, -1.8), .9, 4.6)]
    else: out += [bar('baked', (u, v), (u + .7, v), .6, 4.7) for u, v in ((-2.6, 1), (1, -1.1), (2.4, .9))]
    return out

def beetroot():
    out = lathe('beet', 7.6, [(3, 4, 1.4), (4, 5.4, 2.9), (5.4, 8, 3.5), (8, 9.4, 2.6)])
    return out + [up('beet', 7.2, 7.9, 1.2, 3.2, .7), up('leaf', 7.2, 8, 9, 12.6, .6), up('leaf', 5.4, 7.4, 11.4, 14, .45, 8.3),
                  up('leaf', 7.8, 10.2, 10.6, 13.4, .45, 7.7), up('beet', 8, 8.6, 9.2, 11.2, .5, 7.8)]

def melon_slice():
    out = [up('rind', 3.2, 12.8, 3, 4.2, 2.6), up('rind', 2, 14, 4, 5, 2.8), up('pith', 2.3, 13.7, 4.9, 5.7, 2.5)]
    for i, half in enumerate((5.4, 4.5, 3.6, 2.7, 1.8, .9)): out.append(up('melon', 8 - half, 8 + half, 5.6 + i * 1.1, 6.75 + i * 1.1, 2.2))
    return out + [up('seed', x, x + .6, y, y + .9, 2.45) for x, y in ((4.6, 6), (7, 6.8), (10.4, 6.2), (6.4, 9), (8.8, 8.6), (7.8, 10.6))]

def cookie():
    out = lathe_flat('dough', 8, 8, 5.2, 1.6)
    return out + [up('choc', x, x + 1.3, y, y + 1.2, 2.1) for x, y in ((5, 8.8), (8.4, 10.4), (9.4, 6.8), (6.4, 4.8), (7.6, 7.6))]

def lathe_flat(part, cx, cy, r, t, z=8):
    """A disc facing front."""
    return [up(part, cx - r, cx + r, cy - r * .48, cy + r * .48, t, z), up(part, cx - r * .48, cx + r * .48, cy - r, cy + r, t - .06, z),
            up(part, cx - r * .76, cx + r * .76, cy - r * .76, cy + r * .76, t - .12, z)]

def steak(meat, edge):
    out = [up(meat, 3, 11.6, 4, 10.4, 1.7), up(meat, 4.4, 13, 6, 12, 1.62), up(meat, 2.2, 8, 3, 8, 1.54)]
    out += [up(edge, 4.2, 12.4, 11.6, 13, 1.75), up(edge, 12.6, 13.8, 6.8, 11.8, 1.7), up(edge, 2.4, 9.6, 2.4, 3.4, 1.4)]
    return out + [bar(edge, (-2.4, .3), (1.8, -.6), .55, 1.9)]

def porkchop(meat, edge):
    out = [up(meat, 3.4, 11, 5, 11.6, 1.8), up(meat, 5, 12.6, 6.6, 13, 1.72), up(meat, 3, 8, 3.4, 8, 1.64)]
    return out + [up(edge, 2.2, 3.6, 4, 11, 1.9), up(edge, 3, 10.6, 11.4, 13, 1.85), bar('bone', (-1, -3), (-6.4, -1.4), 1.2, 1.3), up('bone', 2, 3.8, 2, 3.8, 1.5)]

def chicken(meat):
    out = lathe(meat, 8, [(4, 5.2, 2.8), (5.2, 8.6, 4.2), (8.6, 10.4, 3.4), (10.4, 11.4, 2)], squash=.8)
    for s in (1, -1):
        out += [bar(meat, (-2.6, 2.4 * s), (-5.4, 4 * s), 2, 2.2), bar('bone', (-4.8, 3.6 * s), (-7, 4.9 * s), .8, .8, extra=.4),
                up(meat, *sorted((8 + 3.6 * s, 8 + 5.2 * s)), 6, 9.6, 2)]
    return out

def mutton(meat, edge):
    out = [bar(meat, (-2, 0), (6, 0), 5.4, 3.2), bar(meat, (0, 0), (7, 0), 4, 4), bar(edge, (5.8, 0), (7.6, 0), 3, 2.6)]
    return out + [bar('bone', (-7, 0), (-1.6, 0), 1.3, 1.3), bar('bone', (-7.6, .2), (-6.4, 1.1), 1.2, 1.4), bar('bone', (-7.6, -.2), (-6.4, -1.1), 1.2, 1.36)]

def rabbit(meat):
    out = [bar(meat, (-3.6, 0), (4, 0), 3.8, 2.8), bar(meat, (-5.4, 0), (-2.4, 0), 4.8, 3.2), bar(meat, (3.4, 0), (6.2, 0), 2.4, 2.2)]
    for s in (1, -1):
        out += [bar(meat, (-3.6, 2 * s), (-1.2, 4.6 * s), 1.6, 1.4), bar(meat, (2.6, 1.4 * s), (4.4, 3.8 * s), 1.1, 1.1),
                bar('bone', (-1.6, 4.2 * s), (-.8, 5.2 * s), .7, .7, extra=.3)]
    return out

def fish(skin, flesh):
    out = [bar(skin, (-3.6, 0), (3.6, 0), 4.2, 2), bar(skin, (-5.4, 0), (-3, 0), 2.4, 1.3), bar(skin, (3.2, 0), (6, 0), 3.2, 1.7), bar(skin, (5.6, 0), (7.4, 0), 1.6, 1.1),
           bar(flesh, (-3.6, -1.2), (3.8, -1.2), 1.7, 2.2), bar(skin, (-1.6, 2.4), (2, 2.1), 1.1, .4)]
    out += [bar(skin, (-5, .2), (-7.8, 2.2), 1.3, .5), bar(skin, (-5, -.2), (-7.8, -2.2), 1.3, .5)]
    return out + [bar('ink', (4.9, .7), (5.6, .7), .7, 2), bar(flesh, (3, -1.6), (3, 1.5), .4, 2.3)]

def rotten_flesh():
    out = [up('rot', 3, 10, 5, 11, 1.6), up('rot', 6, 13, 3, 8.4, 1.2), up('rot', 8, 12.4, 8, 12.6, 1.4), up('rot', 4, 7, 10.4, 13.6, .9),
           up('rot', 2.2, 5, 2.6, 6, 1)]
    return out + [up('mould', x0, x1, y0, y1, t) for x0, x1, y0, y1, t in ((3.6, 6.4, 6, 8.4, 2), (9.4, 12, 4, 6.2, 1.7), (8.6, 11, 9.6, 11.6, 1.8))] + [up('bone', 6.6, 9, 7.4, 8.4, 2.1)]

def sweet_berries():
    out = [bar('stickwood', (-6, -1), (2, 0), .7, .6), bar('stickwood', (1, 0), (5, 2.6), .6, .55), bar('stickwood', (0, 0), (4.4, -2.4), .6, .5)]
    for cx, cy in ((10.4, 12.4), (12, 7.6), (7.2, 9.4)):
        out += lathe('berry', cx, [(cy - 2, cy - 1.2, 1), (cy - 1.2, cy + 1, 1.7), (cy + 1, cy + 1.6, 1)])
    return out + [bar('leaf', (-2.4, .4), (.4, 3), 2.2, .45), bar('leaf', (-3.6, -.8), (-1.6, -3.6), 1.9, .4)]

def book(cover='cover', extra=()):
    out = [up(cover, 3, 12.6, 2.4, 13.6, .7, 9.4), up(cover, 3, 12.6, 2.4, 13.6, .7, 6.6), up(cover, 2.6, 4, 2.4, 13.6, 3.5), up('page', 3.9, 12, 2.9, 13.1, 2.2),
           up('gold', 6, 10.6, 9.6, 11.2, .3, 9.8), up('gold', 6, 10.6, 9.6, 11.2, .3, 6.2)]
    return out + list(extra)

def writable_book():
    return book(extra=[bar('bone', (-3, .5), (6.6, -1.8), .5, .4, 9.9), bar('sheet', (1.6, -.7), (8, -2.2), 1.9, .25, 9.9), bar('ink', (-4.2, .8), (-2.8, .45), .4, .4, 9.9)])

def written_book():
    return book(extra=[up('ribbon', 9.4, 10.6, .8, 3, .5), up('sheet', 5.4, 10.4, 8.6, 11.4, .3, 9.8), up('ink', 6, 9.8, 9.5, 10.3, .2, 9.95)])

def enchanted_book():
    return book('violet', [up('gold', 2.4, 4.2, y, y + 1, 3.7) for y in (3.4, 11.6)] + [up('gold', 6.4, 9.4, 5.4, 8.2, .4, 9.8), up('ribbon', 9.4, 10.6, .8, 3, .5)])

def paper():
    return [up('sheet', 3.4, 12.6, 2, 13, .2), up('sheet', 4, 13, 2.8, 14, .2, 8.25), up('sheet', 3.8, 12, 1.6, 12.4, .2, 7.75)]

def empty_map():
    out = [up('sheet', 2.6, 13.4, 2.6, 13.4, .35), up('mushroom', 2.4, 13.6, 7.8, 8.2, .45), up('mushroom', 7.8, 8.2, 2.4, 13.6, .5)]
    return out + [up('rind', 3.6, 6, 9.4, 11.6, .55), up('water', 9.4, 12, 4, 6.4, .55), up('ribbon', 10, 11, 10, 11, .55)]

def bucket(fill=None):
    out = [up('metal', 4.4, 11.6, 2, 2.8, 7)]  # bottom
    for y0, y1, r in ((2.7, 5, 3.6), (5, 8, 4.1), (8, 10.6, 4.6)):
        out += [up('metal', 8 - r, 8 - r + .7, y0, y1, r * 2), up('metal', 8 + r - .7, 8 + r, y0, y1, r * 2),
                up('metal', 8 - r + .65, 8 + r - .65, y0, y1, .7, 8 + r - .35), up('metal', 8 - r + .65, 8 + r - .65, y0, y1, .7, 8 - r + .35)]
    out += [up('rim', 2.9, 4.3, 10.4, 11.3, 10.2), up('rim', 11.7, 13.1, 10.4, 11.3, 10.2), up('rim', 4.2, 11.8, 10.4, 11.3, 1.2, 12.5), up('rim', 4.2, 11.8, 10.4, 11.3, 1.2, 3.5)]
    out += [up('rim', 2.9, 3.5, 11, 14, .6), up('rim', 12.5, 13.1, 11, 14, .6), up('rim', 3.3, 12.7, 13.6, 14.3, .7)]  # handle
    if fill: out += [up(fill, 4, 12, 9.8, 11.7, 8), up(fill, 6.6, 8.2, 8.2, 10.6, .4, 12.75), up(fill, 7, 7.8, 7, 8.4, .35, 12.6)]
    else: out.append(up('rim', 4.4, 11.6, 2.75, 3.1, 6.4))
    return out

def bottle(liquid=True, neck='cork'):
    out = []
    if liquid: out += lathe('liquid', 8, [(2.9, 4, 2.6), (4, 7, 3.1), (7, 7.8, 2.5)])
    out += lathe('glass', 8, [(2, 3, 2.6), (3, 4, 3.3), (4, 7.6, 3.8), (7.6, 9, 3), (9, 9.8, 1.9), (9.8, 11.8, 1.3), (11.8, 12.6, 1.8)])
    return out + lathe(neck, 8, [(12, 14.2, 1.05)])

def splash():
    return bottle(neck='rim') + [up('rim', 5.6, 10.4, 12.5, 13, 1.2)]

def lingering():
    return bottle(neck='violet') + [up('violet', 6, 10, 9.4, 10, 4.4)]

def bowl(fill=None, bits=()):
    out = [up('bowlwood', 4.6, 11.4, 4, 5, 6.8)]
    for y0, y1, r in ((4.9, 6.6, 4), (6.55, 8.6, 5.1)):
        out += [up('bowlwood', 8 - r, 8 - r + 1.4, y0, y1, r * 2), up('bowlwood', 8 + r - 1.4, 8 + r, y0, y1, r * 2),
                up('bowlwood', 9.3 - r, 6.7 + r, y0, y1, 1.4, 8 + r - .7), up('bowlwood', 9.3 - r, 6.7 + r, y0, y1, 1.4, 8 - r + .7)]
    if fill:
        out.append(up(fill, 3.6, 12.4, 6.8, 7.8, 8.8))
        out += [up(part, x, x + 1.6, 7.6, 8.4, 1.6, z) for part, x, z in bits]
    return out

def stick():
    return [bar('stickwood', (-9, .2), (1, 0), 1.3, 1.3), bar('stickwood', (0, 0), (9, -.2), 1.15, 1.1), bar('stickwood', (2.4, .3), (3.8, 1.7), .6, .6, extra=.3)]

def bone():
    out = [bar('bone', (-5.6, 0), (5.6, 0), 1.6, 1.5)]
    for s in (1, -1):
        out += [bar('bone', (5 * s, .9), (7.2 * s, 1.5), 1.8, 1.8), bar('bone', (5 * s, -.9), (7.2 * s, -1.5), 1.8, 1.7), bar('bone', (4.4 * s, 0), (6 * s, 0), 2.4, 1.6)]
    return out

def coil(part, cx, cy, r, w, z=8):
    """A ring of cord."""
    k = r * .41
    points = [(cx - k, cy + r), (cx + k, cy + r), (cx + r, cy + k), (cx + r, cy - k), (cx + k, cy - r), (cx - k, cy - r), (cx - r, cy - k), (cx - r, cy + k)]
    uv = lambda p: ((p[0] - 8 + p[1] - 8) * math.sqrt(.5), (p[1] - 8 - p[0] + 8) * math.sqrt(.5))
    return [bar(part, uv(a), uv(points[(i + 1) % 8]), w, w - .03 * (i % 3), z, extra=w * .5) for i, a in enumerate(points)]

def string():
    return coil('cord', 7.6, 8.2, 4.4, .5) + coil('cord', 8.4, 7.8, 3.1, .45, 8.3) + [bar('cord', (-7.8, -1), (-3.6, .3), .45, .4, 8.15), bar('cord', (3.4, 0), (7.6, 1.4), .45, .4, 8.15)]

def lead():
    return coil('hemp', 7, 9, 4.6, 1) + coil('hemp', 7.6, 8.4, 3.2, .9, 8.6) + [up('hemp', 9.6, 11.8, 4.4, 6.6, 2), up('rim', 10.6, 13.4, 3.6, 4.5, .8), bar('hemp', (-1.4, -3.4), (-4.4, -5.4), .9, .85)]

def ingot(metal):
    return [bar(metal, (-5.6, 0), (5.6, 0), 5.6, 2), bar(metal, (-5, 0), (5, 0), 4.4, 3.4), bar(metal, (-4.4, 0), (4.4, 0), 2.8, 4.2)]

def gem(part, tall):
    rows = [(3, 2), (4.4, 3.6), (5.8, 5), (8, 4), (9.4, 2.6), (10.8, 1.2)] if not tall else [(2, 1.8), (3.6, 3.2), (5.4, 4), (10.4, 3.2), (12.2, 1.8), (14, .1)]
    return [p for (y0, r), (y1, _) in zip(rows, rows[1:]) for p in [up(part, 8 - r, 8 + r, y0, y1, r), up(part, 8 - r * .6, 8 + r * .6, y0 + .03, y1 - .03, r * 1.5)]]

def lump(part):
    out = [up(part, 4, 11, 4, 11, 4), up(part, 6, 13, 5.6, 12, 3.2), up(part, 3, 9, 6.6, 13, 2.8), up(part, 5.4, 10.4, 2.8, 9, 5), up(part, 7, 11.6, 8, 13.2, 4.4)]
    return out + [up(part, 2.6, 5, 4.6, 7.4, 2), up(part, 11, 13.6, 4, 7, 2.2)]

def goods(model_of):
    """Every one of them: model name, its boxes, and how Minecraft's own flat one sits in the hand."""
    soup = [('mushroom', 5.4, 9.4), ('mushroom', 8.6, 6.4)]
    for name, parts in (
            ('apple', apple()), ('golden_apple', apple('gold')), ('enchanted_golden_apple', apple('gold')), ('bread', bread()), ('carrot', carrot()), ('potato', potato()),
            ('baked_potato', potato('baked', True)), ('beetroot', beetroot()), ('melon_slice', melon_slice()), ('cookie', cookie()),
            ('beef', steak('beef', 'fat')), ('cooked_beef', steak('seared', 'char')), ('porkchop', porkchop('pork', 'fat')), ('cooked_porkchop', porkchop('roast', 'crumb')),
            ('chicken', chicken('poultry')), ('cooked_chicken', chicken('roast')), ('mutton', mutton('mutton', 'fat')), ('cooked_mutton', mutton('seared', 'char')),
            ('rabbit', rabbit('pink')), ('cooked_rabbit', rabbit('roast')), ('cod', fish('cod', 'codmeat')), ('cooked_cod', fish('crumb', 'sheet')),
            ('salmon', fish('salmon', 'pink')), ('cooked_salmon', fish('roast', 'pink')), ('rotten_flesh', rotten_flesh()), ('sweet_berries', sweet_berries()),
            ('book', book()), ('writable_book', writable_book()), ('written_book', written_book()), ('enchanted_book', enchanted_book()), ('paper', paper()), ('map', empty_map()),
            ('bucket', bucket()), ('water_bucket', bucket('water')), ('lava_bucket', bucket('lava')), ('milk_bucket', bucket('milk')), ('powder_snow_bucket', bucket('snow')),
            ('glass_bottle', bottle(False)), ('potion', bottle()), ('splash_potion', splash()), ('lingering_potion', lingering()),
            ('bowl', bowl()), ('mushroom_stew', bowl('stew', [(p, x, z) for p, x, z in soup])), ('suspicious_stew', bowl('stew', [('mushroom', 5.6, 7.2), ('leaf', 9, 9)])),
            ('rabbit_stew', bowl('stew', [('carrot', 5, 9), ('potato', 8.8, 6.6), ('roast', 7.4, 9.8)])), ('beetroot_soup', bowl('borscht', [('beet', 6, 8.4)])),
            ('string', string()), ('lead', lead()), ('iron_ingot', ingot('iron')), ('gold_ingot', ingot('ingold')), ('copper_ingot', ingot('copper')),
            ('diamond', gem('diamondg', False)), ('emerald', gem('emerald', True)), ('coal', lump('coal')), ('charcoal', lump('charcoal'))):
        model_of(name, parts, GENERATED)
    model_of('stick', stick(), HANDHELD)
    model_of('bone', bone(), HANDHELD)

# ---------------------------------------------------------------- tidying

def overlap(a0, a1, b0, b1): return min(a1, b1) - max(a0, b0)

def corners(e):
    (x0, y0, _), (x1, y1, _), (cx, cy) = e['lo'], e['hi'], e['c']
    c, s = math.cos(math.radians(e['a'])), math.sin(math.radians(e['a']))
    return [(cx + (x - cx) * c - (y - cy) * s, cy + (x - cx) * s + (y - cy) * c) for x, y in ((x0, y0), (x1, y0), (x1, y1), (x0, y1))]

def touch(a, b, slack=.01):
    """Whether two boxes meet; -slack asks for a real overlap."""
    if overlap(a['lo'][2], a['hi'][2], b['lo'][2], b['hi'][2]) < -slack: return False
    p, q = corners(a), corners(b)
    for e in (a, b):
        for turn in (e['a'], e['a'] + 90):
            x, y = math.cos(math.radians(turn)), math.sin(math.radians(turn))
            m, n = [i * x + j * y for i, j in p], [i * x + j * y for i, j in q]
            if overlap(min(m), max(m), min(n), max(n)) < -slack: return False
    return True

def frame(e):
    """The box in coordinates turned back by its own angle, about the middle of the model: comparable between equals."""
    c, s = math.cos(math.radians(-e['a'])), math.sin(math.radians(-e['a']))
    cx, cy = e['c']
    x, y = 8 + (cx - 8) * c - (cy - 8) * s, 8 + (cx - 8) * s + (cy - 8) * c
    return [e['lo'][0] + x - cx, e['lo'][1] + y - cy, e['lo'][2]], [e['hi'][0] + x - cx, e['hi'][1] + y - cy, e['hi'][2]]

FACES = {'west': (0, 0), 'east': (0, 1), 'down': (1, 0), 'up': (1, 1), 'north': (2, 0), 'south': (2, 1)}

def fighting(parts, i, j, axis, end):
    """Two faces that look the same way from the same plane, so that they would flicker."""
    a, b = parts[i], parts[j]
    if axis == 2:
        return abs((a['hi'] if end else a['lo'])[2] - (b['hi'] if end else b['lo'])[2]) < .015 and touch(a, b, -.02)
    if abs(a['a'] - b['a']) > .1: return False
    fa, fb = frame(a), frame(b)
    return abs(fa[end][axis] - fb[end][axis]) < .015 and all(overlap(fa[0][k], fa[1][k], fb[0][k], fb[1][k]) > .02 for k in range(3) if k != axis)

def tidy(parts):
    for _ in range(12):
        moved = False
        for j in range(len(parts)):
            for axis, end in FACES.values():
                if any(fighting(parts, i, j, axis, end) for i in range(j)):
                    parts[j]['hi' if end else 'lo'][axis] += -.03 if end else .03
                    moved = True
        if not moved: return parts
    raise AssertionError('faces still flicker')

def hidden(parts, e, axis, end):
    """A face wholly inside another box of the same angle is never seen."""
    mine = frame(e)
    for o in parts:
        if o is e or o['part'] == 'glass' != e['part'] or abs(o['a'] - e['a']) > .1: continue
        other = frame(o)
        at = mine[end][axis] + (.001 if end else -.001)
        if other[0][axis] < at < other[1][axis] and all(other[0][k] <= mine[0][k] + 1e-6 and other[1][k] >= mine[1][k] - 1e-6 for k in range(3) if k != axis):
            return True
    return False

def coarse(parts, count):
    """The biggest boxes that still hang together: enough for a thing seen on the ground, among hundreds."""
    area = lambda i: (parts[i]['hi'][0] - parts[i]['lo'][0]) * (parts[i]['hi'][1] - parts[i]['lo'][1])
    kept = [max(range(len(parts)), key=area)]
    while len(kept) < count:
        near = [j for j in range(len(parts)) if j not in kept and any(touch(parts[i], parts[j], .06) for i in kept)]
        if not near: break
        kept.append(max(near, key=area))
    return [parts[i] for i in sorted(kept)]

def connected(parts):
    seen, todo = {0}, [0]
    while todo:
        i = todo.pop()
        for j in range(len(parts)):
            if j not in seen and touch(parts[i], parts[j], .06): seen.add(j); todo.append(j)
    return [parts[j]['part'] + str(parts[j]['c']) for j in range(len(parts)) if j not in seen]

# ---------------------------------------------------------------- writing

def element(parts, e, material):
    r2 = lambda v: [round(x, 3) for x in v]
    size = [e['hi'][k] - e['lo'][k] for k in range(3)]
    if e['part'] in PARTS:
        i = PARTS.index(e['part'])
        texture, column, top, room = '#c', i % 4, i // 4 * 8, 8
    elif e['part'] in ('flat', 'edge', 'spine'):
        texture, column, top, room = '#m', ('flat', 'edge', 'spine').index(e['part']), 0, 16
    else:
        i = GOOD.index(e['part'])
        texture, column, top, room = '#g%d' % (i // 16), i % 4, i // 4 % 4 * 4, 4
    faces = {}
    for name, (axis, end) in FACES.items():
        if hidden(parts, e, axis, end): continue
        w, h = size[0] if axis != 0 else size[2], size[1] if axis != 1 else size[2]
        turned = axis == 2 and w > h * 1.5  # the grain goes along the length
        if turned: w, h = h, w
        w, h = min(max(w, .5), 4), min(max(h, .5), room)
        # Each box starts somewhere else in its tile, so that neighbours do not repeat.
        u = column * 4 + round((e['c'][0] * 1.7) % max(4 - w, .001), 2)
        v = top + round((e['c'][1] * 2.3) % max(room - h, .001), 2)
        faces[name] = {'uv': r2([u, v, u + w, v + h]), 'texture': texture}
        if turned: faces[name]['rotation'] = 90
        if e['part'] == 'liquid': faces[name]['tintindex'] = 0
        if e['glow']: faces[name]['neoforge_data'] = {'block_light': 15, 'sky_light': 15}
    out = {'from': r2(e['lo']), 'to': r2(e['hi']), 'faces': faces}
    if e['a']: out['rotation'] = {'angle': e['a'], 'axis': 'z', 'origin': r2(e['c'] + [8])}
    if e['glow']: out['shade'] = False
    return out

def pose(r, t, s): return {'rotation': r, 'translation': t, 'scale': [s] * 3}

# How Minecraft's own model of each kind sits in the hand; copied as numbers so that nothing changes there.
GENERATED = {'ground': pose([0, 0, 0], [0, 2, 0], .5), 'head': pose([0, 180, 0], [0, 13, 7], 1), 'fixed': pose([0, 180, 0], [0, 0, 0], 1),
             'thirdperson_righthand': pose([0, 0, 0], [0, 3, 1], .55), 'firstperson_righthand': pose([0, -90, 25], [1.13, 2.6, 1.13], .46)}
def held(third, third_left, first, first_left, t3, t1, s3):
    return {**GENERATED, 'thirdperson_righthand': pose(third, t3, s3), 'thirdperson_lefthand': pose(third_left, t3, s3),
            'firstperson_righthand': pose(first, t1, .68), 'firstperson_lefthand': pose(first_left, t1, .68)}
HANDHELD = held([0, -90, 55], [0, 90, -55], [0, -90, 25], [0, 90, -25], [0, 4, .5], [1.13, 3.2, 1.13], .85)
ROD = held([0, 90, 55], [0, -90, -55], [0, 90, 25], [0, -90, -25], [0, 4, 2.5], [0, 1.6, .8], .85)
BOW = held([-80, 260, -40], [-80, -280, 40], [0, -90, 25], [0, 90, -25], [-1, -2, 2.5], [1.13, 3.2, 1.13], .9)
CROSSBOW = held([-90, 0, -60], [-90, 0, 30], [-90, 0, -55], [-90, 0, 35], [2, .1, -3], [1.13, 3.2, 1.13], .9)

def model(name, parts, display, material='iron', icon=None, overrides=None, low=7):
    parts = tidy(parts)
    assert len(parts) <= 48 or name.startswith(('bow_pulling', 'crossbow')), '%s: %d elements' % (name, len(parts))
    assert not connected(parts), '%s: floating %s' % (name, connected(parts))
    icon = icon or 'minecraft:item/' + name.removeprefix('enchanted_') if name == 'enchanted_golden_apple' else icon or 'minecraft:item/' + name
    # A potion's icon is the tinted liquid and the bottle over it, as Minecraft's own.
    layers = ['minecraft:item/potion_overlay', icon] if name.endswith('potion') else [icon]
    flat = [{'from': [0, 0, 8], 'to': [16, 16, 8], 'faces': {side: {'uv': uv, 'texture': '#i%d' % n, **({'tintindex': 0} if len(layers) > n + 1 else {})}
             for side, uv in (('south', [0, 0, 16, 16]), ('north', [16, 0, 0, 16]))}} for n in range(len(layers))]
    used = {GOOD.index(e['part']) // 16 for e in parts if e['part'] in GOOD}
    base = {'textures': {**({'m': TEX + material, 'c': TEX + 'parts'} if not used else {}), **{'g%d' % i: TEX + 'goods%d' % i for i in sorted(used)}, 'particle': icon}, 'elements': [element(parts, e, material) for e in parts], 'display': display}
    data = {'loader': 'neoforge:separate_transforms', 'gui_light': 'front', 'base': base,
            'perspectives': {'gui': {'textures': {**{'i%d' % n: t for n, t in enumerate(layers)}, 'particle': icon}, 'elements': flat},
                             'ground': {'textures': base['textures'], 'elements': [element(far, e, material) for far in [coarse(parts, low)] for e in far], 'display': {'ground': display['ground']}}}}
    if overrides: data['overrides'] = [{'predicate': p, 'model': 'minecraft:item/' + m} for p, m in overrides]
    with open(PACK + 'assets/minecraft/models/item/%s.json' % name, 'w') as f: f.write(json.dumps(data, separators=(',', ':')) + '\n')
    return len(parts), sum(len(e['faces']) for e in base['elements']), sum(len(e['faces']) for e in data['perspectives']['ground']['elements'])

def main():
    shutil.rmtree(PACK, ignore_errors=True)
    os.makedirs(PACK + 'assets/minecraft/models/item')
    os.makedirs(PACK + 'assets/realhumancraft/textures/item/gear')
    with open(PACK + 'pack.mcmeta', 'w') as f:
        f.write(json.dumps({'pack': {'pack_format': 34, 'description': 'Items in 3D (RealHumanCraft)'}}) + '\n')
    for name, (kind, base) in MATERIALS.items():
        sheet(name, [(kind, base), (kind, shade(base, 1.28)), (kind, shade(base, .68))], 64)
    sheet('parts', PART_TILES, 32)
    goods_sheets()
    counts = {}
    for material in ('wooden', 'stone', 'iron', 'golden', 'diamond', 'netherite'):
        for kind, shape in (('sword', sword), ('axe', axe), ('pickaxe', pickaxe), ('shovel', shovel), ('hoe', hoe)):
            counts[material + '_' + kind] = model(material + '_' + kind, shape(), HANDHELD, material)
    counts['mace'] = model('mace', mace(), HANDHELD, 'netherite')
    # In the hand Minecraft draws its own 3D trident; this is the one on the ground, in frames and stuck.
    counts['trident'] = model('trident', trident(), GENERATED, 'trident')
    counts['bow'] = model('bow', bow(0), BOW, low=12, overrides=[({'pulling': 1}, 'bow_pulling_0'), ({'pulling': 1, 'pull': .65}, 'bow_pulling_1'), ({'pulling': 1, 'pull': .9}, 'bow_pulling_2')])
    for i in range(3): counts['bow_pulling_%d' % i] = model('bow_pulling_%d' % i, bow(i + 1), BOW)
    counts['crossbow'] = model('crossbow', crossbow(0), CROSSBOW, icon='minecraft:item/crossbow_standby', low=12, overrides=[
        ({'pulling': 1}, 'crossbow_pulling_0'), ({'pulling': 1, 'pull': .58}, 'crossbow_pulling_1'), ({'pulling': 1, 'pull': 1.0}, 'crossbow_pulling_2'),
        ({'charged': 1}, 'crossbow_arrow'), ({'charged': 1, 'firework': 1}, 'crossbow_firework')])
    for i, back in enumerate((1, 2.2, 3.4)): counts['crossbow_pulling_%d' % i] = model('crossbow_pulling_%d' % i, crossbow(back), CROSSBOW)
    counts['crossbow_arrow'] = model('crossbow_arrow', crossbow(3.4, 'arrow'), CROSSBOW)
    counts['crossbow_firework'] = model('crossbow_firework', crossbow(3.4, 'rocket'), CROSSBOW)
    counts['arrow'] = model('arrow', arrow(), GENERATED)
    counts['shears'] = model('shears', shears(), GENERATED)
    counts['flint_and_steel'] = model('flint_and_steel', flint_and_steel(), GENERATED)
    counts['fishing_rod'] = model('fishing_rod', fishing_rod(False), ROD, overrides=[({'cast': 1}, 'fishing_rod_cast')])
    counts['fishing_rod_cast'] = model('fishing_rod_cast', fishing_rod(True), ROD)
    counts['torch'] = model('torch', torch(), GENERATED, icon='minecraft:block/torch')
    def one(name, parts, display): counts[name] = model(name, parts, display, low=6)
    goods(one)
    print(len(counts), 'models; elements, faces, faces on the ground:', {k: v for k, v in counts.items() if not k.startswith(('wooden', 'stone', 'golden', 'diamond', 'netherite'))})

if __name__ == '__main__':
    main()
