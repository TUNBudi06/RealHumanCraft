"""Turns what Blockbench exports into the files the game reads. Run from the app folder, after exporting
  player_*.bbmodel as Bedrock animation to build/stage5.json and build/stageA.json, and
  the items as Java block models to build/items/<name>.json.
The parts of a medical item go to models/item/work, one file for each group in Blockbench.
playerAnimator can't draw Blockbench's smooth curves, so each curve is written out tick by tick."""
import glob, json, os

OUT = 'src/main/resources/assets/realhumancraft/'

def smooth(keys, t, loop, length):
    """Catmull-Rom through [(time, value)], the way Blockbench draws it; loops go on from their start."""
    i = max((k for k, (at, _) in enumerate(keys) if at <= t), default=0)
    if i + 1 >= len(keys): return keys[-1][1]
    wrap = loop and keys[0][0] == 0 and keys[-1][0] == length and len(keys) > 2
    a, b = keys[i][1], keys[i + 1][1]
    before = keys[i - 1][1] if i else keys[-2][1] if wrap else a
    after = keys[i + 2][1] if i + 2 < len(keys) else keys[1][1] if wrap else b
    s = (t - keys[i][0]) / (keys[i + 1][0] - keys[i][0])
    return tuple(.5 * (2 * q + (r - p) * s + (2 * p - 5 * q + 4 * r - u) * s * s + (3 * q - p - 3 * r + u) * s ** 3)
                 for p, q, r, u in zip(before, a, b, after))

def bake(animation):
    length, loop = animation['animation_length'], bool(animation.get('loop'))
    out = {'animation_length': length, **({'loop': True} if loop else {}), 'bones': {}}
    for bone, channels in animation['bones'].items():
        for channel, keys in channels.items():
            raw = lambda v: tuple(float(x) for x in (v['post'] if isinstance(v, dict) else v))
            keys = sorted((float(t), raw(v)) for t, v in keys.items()) if isinstance(keys, dict) else [(0, raw(keys))]
            out['bones'].setdefault(bone, {})[channel] = {
                str(round(n * .05, 2)): [round(x, 2) + 0 for x in smooth(keys, round(n * .05, 2), loop, length)] for n in range(round(length * 20) + 1)}
    return out

def mirrored(animation):
    side = lambda n: n.replace('right', '#').replace('left', 'right').replace('#', 'left')
    turn = {'rotation': (1, -1, -1), 'position': (-1, 1, 1)}
    return {**animation, 'bones': {side(b): {c: {t: [x * s + 0 for x, s in zip(v, turn[c])] for t, v in k.items()} for c, k in cs.items()}
                                   for b, cs in animation['bones'].items()}}

def write(path, data):
    with open(OUT + path, 'w') as f: f.write(json.dumps(data) + '\n')

assert smooth([(0, (0,)), (1, (2,)), (2, (4,)), (3, (6,))], 1.5, False, 3) == (3,), 'a straight line stays straight'
fastest = {}
for name, animation in [a for path in sorted(glob.glob('build/stage?.json')) for a in json.load(open(path))['animations'].items()]:
    baked = bake(animation)
    files = {name: baked, **({name.replace('right', 'left'): mirrored(baked)} if '_right_' in name else {})}
    for n, a in files.items(): write('player_animations/%s.json' % n, {'format_version': '1.8.0', 'animations': {n: a}})
    fastest[name] = max((max(abs(p - q) for p, q in zip(x, y)), b) for b, c in baked['bones'].items() for x, y in zip(list(c['rotation'].values()), list(c['rotation'].values())[1:]))
# One drawing for two items: only the colour of what is inside differs, as a move on the palette.
SAME = {'syringe': {'painkiller': None, 'booster': ((12, 8), (12, 12))}, 'drip_bag': {'saline': None, 'blood_bag': ((8, 12), (12, 4))}}
def tinted(elements, move):
    if not move: return elements
    (u, v), (u2, v2) = move
    inside = lambda x: u <= x[0] < u + 4 and v <= x[1] < v + 4
    shift = lambda x: [x[0] + u2 - u, x[1] + v2 - v, x[2] + u2 - u, x[3] + v2 - v] if inside(x) else x
    return [{**e, 'faces': {n: {**f, 'uv': shift(f['uv'])} for n, f in e['faces'].items()}} for e in elements]

for path in glob.glob('build/items/*.json'):
    model, drawing = json.load(open(path)), os.path.basename(path).replace('.json', '')
    picture = 'watches' if 'watch' in path else 'medical'
    model['textures'] = dict.fromkeys([*model['textures'], 'particle'], 'realhumancraft:item/' + picture)
    groups = [g for g in model.pop('groups', []) if isinstance(g, dict)]
    # How it sits in the hand is copied as it is, so a change there needs no new export.
    display = json.load(open('art-source/%s.bbmodel' % drawing))['display']
    for item, move in SAME.get(drawing, {drawing: None}).items():
        elements = tinted(model['elements'], move)
        # While it is used, its parts move by themselves.
        for g in groups: write('models/item/work/%s_%s.json' % (item, g['name']), {**model, 'elements': [elements[i] for i in g['children']]})
        loose = [i for g in groups if g['name'] == 'needle' and len(groups) > 1 for i in g['children']]
        write('models/item/%s.json' % item, {**model, 'elements': [e for i, e in enumerate(elements) if i not in loose], 'display': display})
print('fastest turn in degrees per tick:', fastest)
