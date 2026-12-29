"""Draws the two pictures and the models of the first aid and surgery items.

python3 art-source/firstaid.py, from the app folder. textures/item/firstaid.png is for the items, textures/entity/wear.png
for what is put on a body (io.github.realhumancraft.Wear); both have the same tiles of 8 pixels, four to a row.
"""
import json, os, random, struct, zlib

OUT = 'src/main/resources/assets/realhumancraft/'
TILE, SIZE = 8, 32
rnd = random.Random(6)


def rgb(c, shade=1.0, a=255):
    return tuple(max(0, min(255, round(int(c[i:i + 2], 16) * shade))) for i in (0, 2, 4)) + (a,)


def grain(c, much=0.07):
    return rgb(c, 1 + rnd.uniform(-much, much))


def strap(x, y):
    # Woven webbing with a red line, so that it reads as a strap also on dark clothes.
    if y in (0, 7): return grain('6a6a72')
    if y == 3: return grain('b0302a') if x % 3 else grain('d0ccc0')
    return grain('1c1c22' if (x + y) % 2 else '2c2c34')


def rod(x, y): return grain(['c8ccd4', 'aab0ba', '7c828c', '565b64'][min(3, y // 2)], 0.04)
def clip(x, y): return grain('c62f28' if 0 < x < 7 and 0 < y < 7 else '7e1712')
def wood(x, y): return grain(['c99a58', 'b4854a', 'd4a866', 'a67740', 'c99a58', 'ba8c4e', 'd0a260', '8e6232'][x], 0.06)
def cloth(x, y): return grain('ece6d8' if y not in (0, 4) else 'b9b09c', 0.04)
def iodine(x, y):
    # Ragged and full of holes, so that the skin shows through: a faint stain.
    far = ((x - 3.5) ** 2 + (y - 3.5) ** 2) ** 0.5
    return grain('a4560c' if (x + y) % 3 else 'c47814') if (x + y) % 2 == 0 and far < 3 + rnd.random() and rnd.random() < 0.75 else (0, 0, 0, 0)
def amber(x, y): return grain('e09a34' if x in (1, 2) else '8a4a12' if x in (0, 7) else 'b86a1c', 0.04)
def label(x, y): return rgb('2e8b4e') if (x in (3, 4) and 1 <= y <= 6) or (y in (3, 4) and 1 <= x <= 6) else grain('f0eee6', 0.02)
def steel(x, y): return grain('e2e7ee' if x + y in (3, 4, 10) else 'a6aeb9' if 0 < x < 7 and 0 < y < 7 else '707884', 0.03)
def thread(x, y): return grain('2a2624' if (x + y // 2) % 2 else '0e0c0c')
def cap(x, y): return grain('f4f2ec' if x % 2 else 'cfccc2', 0.02)
def white(x, y): return (255, 255, 255, 255)
def cross(x, y): return rgb('c22a24') if (x in (3, 4) and 1 <= y <= 6) or (y in (3, 4) and 1 <= x <= 6) else grain('e8e6de', 0.02)


def rubber(x, y): return grain('2f5d5a' if 0 < x < 7 and 0 < y < 7 else '1d3f3d', 0.04)
def ether(x, y): return grain('cfe8f4' if x in (1, 2) else '7fa9c4' if x in (0, 7) else 'a9d0e6', 0.03)


TILES = [strap, rod, clip, wood, cloth, iodine, amber, label, steel, thread, cap, white, cross, rubber, ether]
STRAP, ROD, CLIP, WOOD, CLOTH, IODINE, AMBER, LABEL, STEEL, THREAD, CAP, WHITE, CROSS, RUBBER, ETHER = range(15)


def png(path):
    rnd.seed(6)
    rows = [bytearray([0] * (SIZE * 4)) for _ in range(SIZE)]
    for n, tile in enumerate(TILES):
        for y in range(TILE):
            for x in range(TILE):
                rows[n // 4 * TILE + y][(n % 4 * TILE + x) * 4:(n % 4 * TILE + x) * 4 + 4] = bytes(tile(x, y))
    chunk = lambda kind, data: struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    with open(OUT + path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', SIZE, SIZE, 8, 6, 0, 0, 0))
                + chunk(b'IDAT', zlib.compress(b''.join(b'\0' + bytes(r) for r in rows), 9)) + chunk(b'IEND', b''))


def box(x0, y0, z0, x1, y1, z1, tile, turn=None):
    """One element; every face shows the whole tile. turn: (axis, degrees) about its middle."""
    u, v = tile % 4 * 4, tile // 4 * 4
    e = {'from': [x0, y0, z0], 'to': [x1, y1, z1],
         'faces': {f: {'uv': [u, v, u + 4, v + 4], 'texture': '#0'} for f in ('north', 'east', 'south', 'west', 'up', 'down')}}
    if turn:
        e['rotation'] = {'axis': turn[0], 'angle': turn[1], 'origin': [round((x0 + x1) / 2, 3), round((y0 + y1) / 2, 3), round((z0 + z1) / 2, 3)]}
    return e


def view(gui, size, hand=0.55, turn=(0, 0, 0)):
    both = lambda name, v: {name + '_righthand': v, name + '_lefthand': v}
    return {'gui': {'rotation': gui, 'scale': [size] * 3}, 'ground': {'translation': [0, 3, 0], 'scale': [0.5] * 3},
            'fixed': {'rotation': [-90, 0, 0] if gui[0] > 45 else [0, 0, 0], 'scale': [size] * 3},
            **both('thirdperson', {'rotation': list(turn), 'translation': [0, 3, 1], 'scale': [hand] * 3}),
            **both('firstperson', {'rotation': [0, 30, 0], 'translation': [1, 3, 1], 'scale': [0.55] * 3})}


def model(path, elements, display=None):
    data = {'credit': 'art-source/firstaid.py', 'textures': {'0': 'realhumancraft:item/firstaid', 'particle': 'realhumancraft:item/firstaid'}, 'elements': elements}
    if display: data['display'] = display
    with open(OUT + 'models/item/' + path + '.json', 'w') as f: f.write(json.dumps(data) + '\n')


def loop(y0, y1, half, thick):
    """The strap closed into a ring, seen lying flat."""
    a, b = 8 - half, 8 + half
    return [box(a + thick, y0, a, b - thick, y1, a + thick, STRAP), box(a + thick, y0, b - thick, b - thick, y1, b, STRAP),
            box(a, y0, a + thick, a + thick, y1, b - thick, STRAP), box(b - thick, y0, a + thick, b, y1, b - thick, STRAP)]


# Tourniquet: the closed strap, its rod across the front with a red end on each side, and the buckle.
model('tourniquet', loop(6, 9.5, 5.5, 1.3) + [
    box(6.6, 5.6, 13.2, 9.4, 9.9, 14.2, CLIP),
    box(2.5, 7, 14.2, 13.5, 8.5, 15.7, ROD),
    box(1.2, 6.6, 14, 3, 8.9, 15.9, CLIP), box(13, 6.6, 14, 14.8, 8.9, 15.9, CLIP),
    box(12.9, 5.8, 4.5, 14, 9.7, 7.5, STEEL)], view([35, -30, 0], 0.95, turn=(75, 45, 0)))
# Splint: two slats side by side under three wrappings.
model('splint', [box(4.6, 0, 7, 7.2, 16, 9, WOOD), box(8.8, 0, 7, 11.4, 16, 9, WOOD)]
      + [box(4, y, 6.5, 12, y + 2, 9.5, CLOTH) for y in (2, 7, 12)], view([0, 20, -45], 0.95, 0.65))
# Antiseptic: a brown iodine bottle with a white cap and a label with a cross.
model('antiseptic', [box(5, 0, 5, 11, 9, 11, AMBER), box(4.9, 2, 4.9, 11.1, 7, 11.1, LABEL), box(6, 9, 6, 10, 10.5, 10, AMBER),
                     box(6.8, 10.5, 6.8, 9.2, 11.5, 9.2, AMBER), box(6.2, 11.5, 6.2, 9.8, 14.5, 9.8, CAP)], view([20, -30, 0], 0.95))
# Plaster cast: a fat white roll of plaster bandage with its loose end.
model('cast', [box(4, 3, 4, 12, 13, 12, CAP), box(5, 2, 5, 11, 14, 11, CLOTH), box(11, 3, 4, 14.5, 13, 5, CAP)], view([25, -35, 0], 0.95))
# Burn salve: a low jar of amber glass with a white lid and a label with a cross.
model('burn_salve', [box(4, 0, 4, 12, 5, 12, AMBER), box(3.9, 1, 3.9, 12.1, 4, 12.1, LABEL), box(3.6, 5, 3.6, 12.4, 7.5, 12.4, CAP)], view([35, -30, 0], 0.95))
# First aid kit: a white case with a handle and a green cross on its front and lid.
model('first_aid_kit', [box(2, 0, 5, 14, 9, 11, CAP), box(5, 2, 11, 11, 7.5, 11.2, LABEL), box(5, 9, 5.5, 11, 9.2, 10.5, LABEL),
                        box(5.5, 9, 7.5, 6.5, 11, 8.5, STEEL), box(9.5, 9, 7.5, 10.5, 11, 8.5, STEEL), box(5.5, 11, 7.5, 10.5, 12, 8.5, STEEL)],
      view([25, -30, 0], 0.95))
# Local anaesthetic: a small clear vial with a label, and a syringe lying by it.
model('local_anaesthetic', [box(3, 0, 6, 8, 7, 11, ETHER), box(2.9, 1.5, 5.9, 8.1, 5, 11.1, LABEL), box(4, 7, 7, 7, 8, 10, STEEL), box(4.3, 8, 7.3, 6.7, 9, 9.7, CLIP),
                            box(10, 2, 7.5, 12.4, 11, 9.9, ETHER), box(10.9, 0, 8.4, 11.5, 2, 9, STEEL), box(9.2, 11, 7.9, 13.2, 12, 9.5, CAP),
                            box(10.7, 12, 8.2, 11.7, 14, 9.2, STEEL), box(9.8, 14, 7.9, 12.6, 15, 9.5, CAP)], view([20, -30, 0], 0.95))
# Anaesthetic mask: a green rubber cushion, the clear dome over it, and the bag that hangs from the side.
model('anaesthetic_mask', [box(3, 0, 3, 13, 2, 13, RUBBER), box(4, 2, 4, 12, 5, 12, ETHER), box(5.5, 5, 5.5, 10.5, 7, 10.5, ETHER),
                           box(6.5, 7, 6.5, 9.5, 9, 9.5, CAP), box(9.5, 7.3, 7.3, 13, 8.7, 8.7, STRAP), box(12, 2.5, 6, 15.5, 8, 10, RUBBER)], view([30, -35, 0], 0.95))


def needle(x, y, z):
    """Half a ring of steel with its point to the right."""
    return [box(x, y, z + 2, x + 1, y + 0.8, z + 4.5, STEEL), box(x + 0.6, y, z + 0.8, x + 1.8, y + 0.8, z + 2.4, STEEL),
            box(x + 1.5, y, z, x + 4.5, y + 0.8, z + 1, STEEL), box(x + 4.2, y, z + 0.8, x + 5.4, y + 0.8, z + 2.4, STEEL),
            box(x + 5, y, z + 2, x + 6, y + 0.8, z + 3.5, STEEL)]


# Suture kit: an open tray with its lid standing, a needle and a reel of black thread in it.
model('suture_kit', [
    box(1.5, 4, 4, 14.5, 4.8, 13, CAP),
    box(1.5, 4.8, 4, 14.5, 6, 4.8, STEEL), box(1.5, 4.8, 12.2, 14.5, 6, 13, STEEL),
    box(1.5, 4.8, 4.8, 2.3, 6, 12.2, STEEL), box(13.7, 4.8, 4.8, 14.5, 6, 12.2, STEEL),
    box(1.5, 4.8, 3.2, 14.5, 12.5, 4, STEEL), box(4.5, 5.5, 4, 11.5, 12, 4.2, CROSS),
    box(9, 4.8, 6, 13, 5.6, 7, WOOD), box(9, 4.8, 10, 13, 5.6, 11, WOOD), box(9.6, 4.8, 7, 12.4, 6.8, 10, THREAD),
    box(4.5, 4.8, 11.2, 10, 5.1, 11.5, THREAD)] + needle(2.8, 4.8, 6), view([40, -20, 0], 0.95, turn=(30, 0, 0)))

# Surgical kit: a rolled-out green cloth with a scalpel, two clamps and a needle holder in its loops.
model('surgical_kit', [box(1, 0, 3, 15, 0.8, 13, RUBBER), box(1, 0.8, 7.2, 15, 1.2, 8.8, STRAP),
                       box(2.5, 1.2, 4, 3.7, 2, 9, STEEL), box(2.7, 1.2, 9, 3.5, 2, 12, STEEL), box(2.7, 1.2, 12, 3.1, 2, 13, CAP),
                       box(6, 1.2, 4, 6.8, 2, 12, STEEL), box(8, 1.2, 4, 8.8, 2, 12, STEEL), box(5.6, 1.2, 12, 9.2, 2, 13, ROD),
                       box(11, 1.2, 4, 11.8, 2, 11, STEEL), box(12.6, 1.2, 4, 13.4, 2, 11, STEEL), box(10.6, 1.2, 11, 13.8, 2, 12.6, ROD)],
      view([50, -20, 0], 0.95, turn=(30, 0, 0)))

# In the hand while it is used: from the end that touches the body at 0 upwards, around the middle.
model('work/tourniquet_body', [box(6.2, 0, 6.8, 9.8, 1.2, 9.2, STRAP), box(6.2, 3, 6.8, 9.8, 4.2, 9.2, STRAP),
                               box(6.2, 1.2, 6.8, 7.4, 3, 9.2, STRAP), box(8.6, 1.2, 6.8, 9.8, 3, 9.2, STRAP), box(5, 3.6, 9.2, 11, 4.4, 10, ROD)])
model('work/splint_body', [box(6.8, 0, 7.5, 9.2, 11, 8.5, WOOD)])
model('work/antiseptic_body', [box(7.3, 0, 7.3, 8.7, 1, 8.7, CAP), box(7, 1, 7, 9, 2, 9, AMBER), box(5.8, 2, 5.8, 10.2, 7, 10.2, AMBER),
                               box(5.7, 3, 5.7, 10.3, 6, 10.3, LABEL)])
model('work/cast_body', [box(6, 0, 6, 10, 5, 10, CAP), box(6.6, -0.4, 6.6, 9.4, 5.4, 9.4, CLOTH)])
model('work/salve_body', [box(7.4, 0, 7.4, 8.6, 2, 8.6, WHITE), box(6, 2, 6, 10, 5, 10, AMBER), box(5.9, 2.8, 5.9, 10.1, 4.2, 10.1, LABEL)])
model('work/suture_kit_body', [box(7.3, 0, 7.3, 8.7, 2, 8.7, STEEL), box(7.3, 1.6, 7.3, 10.6, 3, 8.7, STEEL), box(9.4, 2.8, 7.3, 10.8, 4.8, 8.7, STEEL),
                               box(6.8, 4, 7, 9, 9, 9, ROD), box(9.2, 4.4, 7, 11.4, 8, 9, ROD)])

model('work/anaesthetic_mask_body', [box(6.2, 0, 6.2, 9.8, 0.8, 9.8, RUBBER), box(6.7, 0.8, 6.7, 9.3, 2, 9.3, ETHER), box(7.3, 2, 7.3, 8.7, 2.8, 8.7, CAP),
                                     box(8.7, 2.1, 7.6, 10.4, 2.7, 8.4, STRAP), box(9.8, 0.6, 7.2, 11.2, 2.6, 8.8, RUBBER)])
model('work/surgical_kit_body', [box(7.8, 0, 7.7, 8.2, 2, 8.3, STEEL), box(7.6, 2, 7.6, 8.4, 3, 8.4, STEEL), box(7.3, 3, 7.3, 8.7, 8, 8.7, ROD)])

# Bone saw: a steel frame with a toothed blade under it and a wooden grip.
def saw(x, y, z):
    """Lying along x: the grip at its left end, the teeth below."""
    return [box(x, y, z, x + 3, y + 4, z + 1.6, WOOD), box(x + 3, y + 3, z + 0.4, x + 14, y + 4, z + 1.2, STEEL),
            box(x + 13, y + 1, z + 0.4, x + 14, y + 3, z + 1.2, STEEL), box(x + 3, y + 0.6, z + 0.6, x + 14, y + 1.6, z + 1, ROD)] + [
            box(x + 3.5 + i * 1.5, y, z + 0.6, x + 4.3 + i * 1.5, y + 0.6, z + 1, STEEL) for i in range(7)]


model('bone_saw', saw(1, 6, 7.2), view([0, 0, -30], 0.95, 0.75, turn=(0, 90, 0)))
# Tweezers: two thin arms joined at the top, their tips almost closed.
model('tweezers', [box(7, 13, 7.4, 9, 15, 8.6, STEEL), box(6.2, 7, 7.5, 7.2, 13, 8.5, STEEL), box(8.8, 7, 7.5, 9.8, 13, 8.5, STEEL),
                   box(6.8, 3, 7.6, 7.6, 7, 8.4, ROD), box(8.4, 3, 7.6, 9.2, 7, 8.4, ROD), box(7.3, 1, 7.7, 7.9, 3, 8.3, STEEL), box(8.1, 1, 7.7, 8.7, 3, 8.3, STEEL)],
      view([0, 0, -45], 0.95, 0.5))
# A bow saw seen across: the blade at 0, where it touches the bone, and the grip above its back.
model('work/bone_saw_body', [box(1, 0, 7.7, 15, 0.9, 8.3, STEEL), box(1, 0.9, 7.6, 2, 4, 8.4, ROD), box(14, 0.9, 7.6, 15, 4, 8.4, ROD),
                             box(1, 4, 7.6, 15, 5, 8.4, ROD), box(6.2, 5, 7, 9.8, 7, 9, WOOD)])


# The operating table, a block of two: legs, a steel frame and a padded top. The head is towards north.
def table(head):
    end = 1 if head else 13
    parts = [box(1.5, 0, end, 3.5, 8, end + 2, STEEL), box(12.5, 0, end, 14.5, 8, end + 2, STEEL),
             box(2, 3, 0, 3, 4, 16, ROD), box(13, 3, 0, 14, 4, 16, ROD),
             box(0.5, 8, 0, 15.5, 10, 16, STEEL), box(1.5, 10, 0, 14.5, 13, 16, RUBBER)]
    if head: parts.append(box(3, 12.8, 1, 13, 13.6, 6, CAP))
    return parts


for name, head in (('operating_table_head', True), ('operating_table_foot', False)):
    data = {'credit': 'art-source/firstaid.py', 'textures': {'0': 'realhumancraft:item/firstaid', 'particle': 'realhumancraft:item/firstaid'}, 'elements': table(head)}
    os.makedirs(OUT + 'models/block', exist_ok=True)
    with open(OUT + 'models/block/' + name + '.json', 'w') as f: f.write(json.dumps(data) + '\n')
# In the inventory the two halves side by side, at half the size.
def half(e, z):
    e = dict(e)
    e['from'] = [4 + e['from'][0] / 2, 4 + e['from'][1] / 2, z + e['from'][2] / 2]
    e['to'] = [4 + e['to'][0] / 2, 4 + e['to'][1] / 2, z + e['to'][2] / 2]
    return e


model('operating_table', [half(e, 0) for e in table(True)] + [half(e, 8) for e in table(False)], view([30, 45, 0], 1.1, 0.5))

# Sterilizer: a small steel spray can with a blue band and a nozzle.
model('sterilizer', [box(5.5, 0, 5.5, 10.5, 10, 10.5, STEEL), box(5.4, 3, 5.4, 10.6, 7, 10.6, ETHER), box(6.5, 10, 6.5, 9.5, 11.5, 9.5, ROD),
                     box(7, 11.5, 7, 9, 13, 9, CLIP), box(9, 11.8, 7.5, 11, 12.6, 8.5, CLIP)], view([20, -30, 0], 0.95))
# Immunosuppressant: a white bottle with a red cap and a label with a cross.
model('immunosuppressant', [box(5, 0, 5, 11, 9, 11, CAP), box(4.9, 2, 4.9, 11.1, 7, 11.1, CROSS), box(6, 9, 6, 10, 10.5, 10, CAP),
                            box(6.2, 10.5, 6.2, 9.8, 13, 9.8, CLIP)], view([20, -30, 0], 0.95))


def block(name, elements):
    data = {'credit': 'art-source/firstaid.py', 'textures': {'0': 'realhumancraft:item/firstaid', 'particle': 'realhumancraft:item/firstaid'}, 'elements': elements}
    with open(OUT + 'models/block/' + name + '.json', 'w') as f: f.write(json.dumps(data) + '\n')


def hollow(tile, top):
    """A box open at the top."""
    return [box(1, 0, 1, 15, 2, 15, tile), box(1, 2, 1, 15, top, 3, tile), box(1, 2, 13, 15, top, 15, tile),
            box(1, 2, 3, 3, top, 13, tile), box(13, 2, 3, 15, top, 13, tile)]


# Autoclave: a steel pot with a dial; its lid stands open, lies closed, or shows a red lamp while it boils.
dial = [box(5, 4, 0.6, 11, 8, 1, CAP), box(7.4, 5, 0.4, 8.6, 7, 0.6, THREAD)]
lid = [box(0.5, 12, 0.5, 15.5, 14, 15.5, ROD), box(6, 14, 7, 10, 15.5, 9, CLIP)]
open_lid = [box(0.5, 12, 14, 15.5, 16, 15.5, ROD)]
block('autoclave_open', hollow(STEEL, 12) + dial + open_lid)
block('autoclave_closed', hollow(STEEL, 12) + dial + lid)
block('autoclave_lit', hollow(STEEL, 12) + dial + lid + [box(12, 9, 0.5, 14, 11, 1, AMBER)])
# Cooler: a white chest with a green cross; blue ice at the rim while it is cold.
cross_front = [box(4, 2, 0.7, 12, 9, 1, LABEL)]
shut = [box(0.8, 10, 0.8, 15.2, 12.5, 15.2, CAP), box(6, 12.5, 7, 10, 13.5, 9, STRAP)]
up = [box(1, 10, 14, 15, 16, 15.5, CAP)]
ice = [box(3, 7, 3, 7, 9.5, 8, ETHER), box(8, 6, 6, 13, 9, 11, ETHER), box(4, 5, 9, 8, 8.5, 13, ETHER)]
frost = [box(0.7, 9.4, 0.7, 15.3, 10, 15.3, ETHER)]
block('cooler_open', hollow(CAP, 10) + cross_front + up)
block('cooler_closed', hollow(CAP, 10) + cross_front + shut)
block('cooler_open_cold', hollow(CAP, 10) + cross_front + up + ice)
block('cooler_closed_cold', hollow(CAP, 10) + cross_front + shut + frost)
model('autoclave', hollow(STEEL, 12) + dial + lid, view([30, 225, 0], 0.625, 0.375, turn=(75, 45, 0)))
model('medical_cooler', hollow(CAP, 10) + cross_front + shut, view([30, 225, 0], 0.625, 0.375, turn=(75, 45, 0)))

png('textures/item/firstaid.png')
png('textures/entity/wear.png')

# Prosthetics: the peg leg and the jointed one, the hook and the iron hand, standing as they are worn.
model('wooden_prosthetic_leg', [box(5, 12, 5, 11, 16, 11, WOOD), box(4.8, 13, 4.8, 11.2, 14.5, 11.2, STRAP), box(6, 7, 6, 10, 12, 10, WOOD), box(6.8, 1.5, 6.8, 9.2, 7, 9.2, WOOD),
                                box(6.4, 0, 6.4, 9.6, 1.5, 9.6, THREAD)], view([10, -30, -25], 0.95, 0.65))
model('iron_prosthetic_leg', [box(5, 12, 5, 11, 16, 11, STEEL), box(4.8, 13, 4.8, 11.2, 14.5, 11.2, STRAP), box(5.4, 8, 7.2, 6.8, 12, 8.8, STEEL), box(9.2, 8, 7.2, 10.6, 12, 8.8, STEEL),
                              box(4.8, 6.4, 6.6, 11.2, 8.2, 9.4, ROD), box(7, 1.5, 7, 9, 6.4, 9, ROD), box(5.6, 0, 3.5, 10.4, 1.5, 10, STEEL)], view([10, -30, -25], 0.95, 0.65))
model('wooden_prosthetic_arm', [box(5.2, 12, 5.2, 10.8, 16, 10.8, WOOD), box(5, 13, 5, 11, 14.5, 11, STRAP), box(6.6, 6, 6.6, 9.4, 12, 9.4, WOOD), box(6.2, 5, 6.2, 9.8, 6, 9.8, CLIP),
                                box(7.4, 1, 7.4, 8.6, 5, 8.6, STEEL), box(7.4, 0, 4, 8.6, 1.2, 8.6, STEEL), box(7.4, 1.2, 4, 8.6, 3.5, 5.2, STEEL)], view([10, 60, -25], 0.95, 0.65))
model('iron_prosthetic_arm', [box(5.2, 12, 5.2, 10.8, 16, 10.8, STEEL), box(5, 13, 5, 11, 14.5, 11, STRAP), box(6, 6, 7.3, 7.2, 12, 8.7, STEEL), box(8.8, 6, 7.3, 10, 12, 8.7, STEEL),
                              box(5.8, 5, 6.4, 10.2, 6, 9.6, ROD), box(5.4, 2.5, 6.8, 10.6, 5, 9.2, STEEL), box(5.6, 0, 6.8, 6.8, 2.5, 8, ROD), box(7.4, 0, 6.8, 8.6, 2.5, 8, ROD),
                              box(9.2, 0, 6.8, 10.4, 2.5, 8, ROD), box(10.8, 2, 7, 12, 4.5, 8.4, ROD)], view([10, -30, -25], 0.95, 0.65))

# Wheelchairs: two big wheels, two small ones ahead, seat, back and handles.
def chair(frame, seat):
    big = lambda x: [box(x, 1, 7, x + 1, 9, 13, frame), box(x, 2, 6, x + 1, 8, 14, frame), box(x - 0.2, 4.2, 9.2, x + 1.2, 5.8, 10.8, THREAD)]
    return big(2) + big(13) + [box(3.5, 6, 4, 12.5, 7, 12, seat), box(3.5, 7, 11, 12.5, 15, 12, seat), box(3.5, 13, 12, 4.5, 14, 14.5, THREAD), box(11.5, 13, 12, 12.5, 14, 14.5, THREAD),
                               box(3.5, 8.5, 4, 4.5, 9.5, 11, frame), box(11.5, 8.5, 4, 12.5, 9.5, 11, frame), box(4, 0, 2, 5, 2.5, 4.5, THREAD), box(11, 0, 2, 12, 2.5, 4.5, THREAD),
                               box(4.2, 2.5, 2.8, 4.8, 6, 3.6, frame), box(11.2, 2.5, 2.8, 11.8, 6, 3.6, frame), box(4, 1.5, 1, 12, 2, 3, frame)]


model('wooden_wheelchair', chair(WOOD, CLOTH), view([25, 45, 0], 0.9, 0.5))
model('iron_wheelchair', chair(STEEL, STRAP), view([25, 45, 0], 0.9, 0.5))


# The stretcher folded up, and the medical bags.
model('stretcher', [box(3, 0, 6, 4.4, 16, 7.4, ROD), box(11.6, 0, 6, 13, 16, 7.4, ROD), box(4.4, 2, 6.4, 11.6, 14, 8.4, RUBBER),
                    box(4.2, 4, 6.2, 11.8, 5.6, 8.6, STRAP), box(4.2, 10.4, 6.2, 11.8, 12, 8.6, STRAP)], view([30, 45, 0], 0.9, 0.55))


def bag(tile, half, top, extra=()):
    return [box(8 - half, 1, 5, 8 + half, top, 11, tile), box(7.6 - half, top - 3, 4.8, 8.4 + half, top + 0.4, 11.2, tile),
            box(7.2, top - 4, 4.5, 8.8, top - 2, 4.8, STRAP), box(5.4, top + 0.4, 7.4, 6.4, top + 2.4, 8.6, STRAP),
            box(9.6, top + 0.4, 7.4, 10.6, top + 2.4, 8.6, STRAP), box(5.4, top + 1.8, 7.4, 10.6, top + 2.8, 8.6, STRAP)] + list(extra)


model('medical_bag', bag(CLOTH, 4, 9, [box(6, 3, 4.7, 10, 6, 5, CROSS)]), view([20, 200, 0], 1.1, 0.6))
model('leather_medical_bag', bag(AMBER, 5, 10, [box(6, 3, 4.7, 10, 6, 5, CROSS)]), view([20, 200, 0], 1.0, 0.55))
model('paramedic_bag', bag(CLIP, 6, 11, [box(7, 2, 4.6, 9, 8, 5, WHITE), box(5, 4, 4.6, 11, 6, 5, WHITE)]), view([20, 200, 0], 0.95, 0.55))
