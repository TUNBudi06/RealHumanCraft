"""Draws the 16 materials of a severed limb as an SVG for VectorCraft, where gore.vectorcraft and gore.png come from.

python3 art-source/gore.py build/gore.svg; open it in VectorCraft, save as art-source/gore.vectorcraft, and export at
scale 1 to textures/entity/gore.png. The order of the tiles is that of Look in native/gore/src/field.rs.
"""
import math
import random
import sys

SIZE = 32
rnd = random.Random(7)


def noise(scale, seed):
    """Smooth, and without a seam at the edges of a tile."""
    r = random.Random(seed)
    n = max(1, round(SIZE / scale))
    g = [[r.random() for _ in range(n)] for _ in range(n)]

    def at(x, y):
        x, y = x * n / SIZE, y * n / SIZE
        i, j = int(x), int(y)
        e = lambda t: t * t * (3 - 2 * t)
        s, t = e(x - i), e(y - j)
        a = g[j % n][i % n] * (1 - s) + g[j % n][(i + 1) % n] * s
        b = g[(j + 1) % n][i % n] * (1 - s) + g[(j + 1) % n][(i + 1) % n] * s
        return a * (1 - t) + b * t
    return at


def cells(count, seed):
    """Distance to the nearest of some points and how much farther the next one is, for lumps and bundles."""
    r = random.Random(seed)
    points = [(r.random() * SIZE, r.random() * SIZE) for _ in range(count)]

    def at(x, y):
        d = sorted(math.hypot(min(abs(x - a), SIZE - abs(x - a)), min(abs(y - b), SIZE - abs(y - b))) for a, b in points)
        return d[0], d[1] - d[0]
    return at


def mixed(colors, scale, seed, grain=0.35):
    """From the darkest to the brightest colour, in soft patches with some grain."""
    n = noise(scale, seed)
    return lambda x, y: colors[min(len(colors) - 1, int((n(x, y) * (1 - grain) + rnd.random() * grain) * len(colors)))]


def lumps(colors, gap, count, seed):
    c = cells(count, seed)

    def at(x, y):
        near, edge = c(x, y)
        if edge < 0.9:
            return gap
        return colors[max(0, min(len(colors) - 1, int(len(colors) - 1 - near * 0.7 + rnd.random() * 1.2)))]
    return at


def streaks(colors, seed, long=9):
    r = random.Random(seed)
    base = [r.random() for _ in range(SIZE)]
    n = noise(long, seed)

    def at(x, y):
        t = 0.55 * base[(x + round(2 * n(x, y))) % SIZE] + 0.25 * n((x * 5) % SIZE, y) + 0.2 * rnd.random()
        return colors[min(len(colors) - 1, int(t * len(colors)))]
    return at


def cracked(inner, crack, seed):
    c = cells(5, seed)
    return lambda x, y: crack if c(x, y)[1] < 0.55 and rnd.random() < 0.8 else inner(x, y)


def spotted(inner, spot, share):
    return lambda x, y: spot if rnd.random() < share else inner(x, y)


def weave(colors, seed, stain=None):
    n = noise(9, seed)

    def at(x, y):
        over = (x // 2 + y // 2) % 2
        c = colors[over + (rnd.random() < 0.25)]
        if x % 8 == 7 or y % 8 == 7:
            c = colors[-1] if over else colors[0]
        if stain:
            t = n(x, y) + 0.15 * rnd.random()
            return stain[over] if t > 0.36 else stain[2] if t > 0.28 else c
        return c
    return at


TILES = [
    # Rim, Fat, Muscle, Fibre
    mixed(['#7d2a24', '#9c463b', '#b8695a', '#c98876', '#d6a08c'], 6, 1),
    lumps(['#b8792f', '#cf9b45', '#dfb860', '#ecd08a', '#f3dfa8'], '#8a3f22', 14, 2),
    lumps(['#6b1412', '#841b17', '#9c2720', '#b13a2e', '#c4584a'], '#430b0a', 34, 3),
    streaks(['#5a100f', '#741815', '#8c211b', '#a43026', '#bb4a3b', '#cf7563'], 4),
    # Bone, Marrow, Clot, Artery
    cracked(mixed(['#c4b48c', '#d5c8a4', '#e3d9bd', '#eee7d2'], 7, 5), '#97845c', 5),
    spotted(lumps(['#6d2217', '#8b3826', '#a5553a', '#bb7650'], '#4b130d', 40, 6), '#d8a878', 0.06),
    mixed(['#220505', '#310807', '#430d0a', '#571510'], 5, 7),
    streaks(['#8a130f', '#a51d17', '#bf2f26', '#d64b3f'], 8),
    # Vein, Sinew, Scar, Seam
    streaks(['#2f1424', '#42203a', '#543050', '#694464'], 9),
    streaks(['#a57c68', '#c2a58f', '#d8c6b2', '#eadfd0', '#f6efe4'], 10),
    mixed(['#dfb6ae', '#edcbc3', '#f9e0d9', '#fff3ee'], 8, 11, 0.25),
    mixed(['#8d5a55', '#a6716a', '#bd8c84'], 4, 12),
    # Plain, Bandage, Soaked, Wet
    mixed(['#dedede', '#ececec', '#f8f8f8', '#ffffff'], 6, 13),
    weave(['#c9bfa8', '#e0d8c5', '#efe9da'], 14),
    weave(['#c9bfa8', '#e0d8c5', '#efe9da'], 15, ['#7c1511', '#93211a', '#b8695c']),
    spotted(mixed(['#5e0807', '#780d0b', '#90130f', '#a61b15'], 7, 16, 0.25), '#d5564a', 0.025),
]

picture = {}
for n, tile in enumerate(TILES):
    for y in range(SIZE):
        for x in range(SIZE):
            picture[n % 4 * SIZE + x, n // 4 * SIZE + y] = n, tile(x, y)

# One path for each colour of each tile, made of runs of pixels.
paths = {}
for y in range(4 * SIZE):
    x = 0
    while x < 4 * SIZE:
        start, what = x, picture[x, y]
        while x < 4 * SIZE and picture[x, y] == what:
            x += 1
        paths.setdefault(what, []).append(f'M{start} {y}h{x - start}v1h{start - x}z')
with open(sys.argv[1], 'w') as out:
    out.write('<svg xmlns="http://www.w3.org/2000/svg" width="128" height="128" viewBox="0 0 128 128" shape-rendering="crispEdges">\n')
    for (_, color), runs in sorted(paths.items()):
        out.write(f'<path fill="{color}" d="{"".join(runs)}"/>\n')
    out.write('</svg>\n')
