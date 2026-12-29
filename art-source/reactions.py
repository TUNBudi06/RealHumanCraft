#!/usr/bin/env python3
"""The reactions to hits and falls and the loops of someone hurt: run from the app folder.

Writes assets/realhumancraft/player_animations/<name>.json, sampled once a tick, and with --bbmodel also
art-source/player_reactions.bbmodel: player_stage6 with every part under the body, as the game moves it,
loaded into a running Blockbench (bridge on port 8797) to look at.

Poses are written as the files hold them: x+ leans forward (body), nods (head), swings back (arms);
legs are written as seen in the world, the lean of the body is taken off here; a knee bends at +, an elbow at -.
"""
import json, math, os, sys, urllib.request

OUT = 'src/main/resources/assets/realhumancraft/player_animations'
BONES = ('body', 'head', 'right_arm', 'left_arm', 'right_leg', 'left_leg', 'right_arm_bend', 'left_arm_bend', 'right_leg_bend', 'left_leg_bend')
TICK = 0.05


def keys(times, **tracks):
    """One row of values per time, per bone; None leaves that key out, so parts need not move together."""
    out = {}
    for bone, values in tracks.items():
        assert len(values) == len(times), bone
        out[bone] = [(t, (v, 0, 0) if isinstance(v, (int, float)) else v) for t, v in zip(times, values) if v is not None]
    return out


def mirror(anim):
    other = lambda b: b.replace('right_', '~').replace('left_', 'right_').replace('~', 'left_')
    flip = lambda b, v: v if b.endswith('_bend') else (-v[0], v[1], v[2]) if b == 'move' else (v[0], -v[1], -v[2])
    return {other(b): [(t, flip(b, v)) for t, v in ks] for b, ks in anim.items()}


Z = (0, 0, 0)

# --- Hits: the part that is struck leads, the trunk follows, head and hands come last. ------------------
T = (0, .07, .14, .22, .34, .46, .6)
ANIMS = {}
ANIMS['hit_head'] = keys(T,
    head=[Z, (-36, 20, 12), (-30, 18, 10), (-4, 8, 4), (16, -4, -3), (6, -2, 0), Z],
    body=[Z, (-4, -3, 0), (-13, -8, 3), (-11, -7, 2), (5, -2, 0), (3, 0, 0), Z],
    right_arm=[Z, (-6, 0, 14), (-52, -12, 24), (-102, -30, 8), (-92, -30, 6), (-38, -12, 6), Z],
    left_arm=[Z, (4, 0, -10), (2, 0, -34), (-46, 26, -18), (-70, 32, -6), (-28, 10, -4), Z],
    right_arm_bend=[0, -8, -40, -92, -86, -40, 0],
    left_arm_bend=[0, -6, -20, -64, -70, -34, 0],
    right_leg=[Z, Z, (-6, 0, 3), (-10, 0, 3), (-7, 0, 3), (-3, 0, 1), Z],
    left_leg=[Z, Z, (10, 0, -3), (20, 0, -5), (18, 0, -4), (8, 0, -2), Z],
    right_leg_bend=[0, 4, 16, 22, 16, 7, 0],
    left_leg_bend=[0, 6, 36, 16, 10, 5, 0])
ANIMS['hit_chest'] = keys(T,
    body=[Z, (-18, -9, 0), (-22, -11, 2), (-13, -6, 1), (8, 2, 0), (4, 1, 0), Z],
    head=[Z, (13, 0, 0), (6, 4, 0), (-20, 7, 4), (-2, 2, 0), (8, -2, 0), Z],
    right_arm=[Z, (6, 0, 12), (-24, -10, 30), (-58, -40, 8), (-54, -40, 4), (-26, -16, 2), Z],
    left_arm=[Z, (10, 0, -14), (-20, 0, -48), (-44, 10, -36), (-48, 36, -6), (-20, 14, -4), Z],
    right_arm_bend=[0, -10, -44, -88, -84, -42, 0],
    left_arm_bend=[0, -8, -30, -52, -66, -30, 0],
    right_leg=[Z, (4, 0, 2), (16, 0, 4), (26, 0, 5), (22, 0, 4), (10, 0, 2), Z],
    left_leg=[Z, (-6, 0, -2), (-12, 0, -3), (-13, 0, -3), (-8, 0, -2), (-3, 0, -1), Z],
    right_leg_bend=[0, 14, 40, 14, 10, 6, 0],
    left_leg_bend=[0, 10, 22, 28, 18, 8, 0],
    move=[Z, (0, 0, 1), (0, 0, 2), (0, 0, 2.2), (0, 0, 1.4), (0, 0, .5), Z])
T = (0, .08, .16, .26, .4, .53, .65)
ANIMS['hit_belly'] = keys(T,
    body=[Z, (22, 4, 0), (34, 6, 2), (30, 5, 2), (20, 2, 1), (8, 0, 0), Z],
    head=[Z, (-14, 0, 0), (6, 0, 0), (24, -6, 4), (14, -4, 2), (2, 0, 0), Z],
    right_arm=[Z, (-10, -8, 10), (-34, -28, 4), (-42, -40, 0), (-40, -38, 0), (-18, -18, 2), Z],
    left_arm=[Z, (-4, 8, -16), (-18, 16, -20), (-38, 40, 0), (-42, 40, 0), (-18, 18, -2), Z],
    right_arm_bend=[0, -30, -64, -84, -80, -38, 0],
    left_arm_bend=[0, -16, -44, -78, -82, -40, 0],
    right_leg=[Z, (-12, 0, 3), (-24, 0, 4), (-26, 0, 4), (-18, 0, 3), (-7, 0, 1), Z],
    left_leg=[Z, (-4, 0, -2), (4, 0, -4), (12, 0, -5), (10, 0, -4), (4, 0, -2), Z],
    right_leg_bend=[0, 24, 48, 52, 34, 14, 0],
    left_leg_bend=[0, 20, 46, 30, 20, 9, 0],
    move=[Z, (0, 0, 1.2), (0, 0, 2.4), (0, 0, 2.2), (0, 0, 1.4), (0, 0, .5), Z])
T = (0, .06, .13, .21, .32, .44, .58)
ANIMS['hit_left_arm'] = keys(T,
    left_arm=[Z, (36, 0, -38), (30, 0, -34), (8, 0, -18), (-6, 12, -8), (-3, 6, -4), Z],
    left_arm_bend=[0, -8, -24, -52, -58, -28, 0],
    body=[Z, (-3, -12, -3), (-7, -22, -7), (3, -17, -6), (11, -9, -3), (5, -3, -1), Z],
    head=[Z, (-6, 8, 0), (-8, -4, 4), (12, -26, 6), (20, -30, 5), (9, -13, 2), Z],
    right_arm=[Z, (4, 0, 14), (-28, -14, 26), (-58, -46, 4), (-62, -52, 0), (-30, -24, 2), Z],
    right_arm_bend=[0, -8, -34, -66, -62, -30, 0],
    left_leg=[Z, Z, (10, 0, -4), (17, 0, -5), (13, 0, -4), (6, 0, -2), Z],
    right_leg=[Z, Z, (-5, 0, 2), (-8, 0, 2), (-6, 0, 2), (-2, 0, 1), Z],
    left_leg_bend=[0, 3, 26, 14, 8, 4, 0],
    right_leg_bend=[0, 4, 14, 20, 13, 6, 0])
ANIMS['hit_right_arm'] = mirror(ANIMS['hit_left_arm'])
ANIMS['hit_left_leg'] = keys(T,
    left_leg=[Z, (26, 0, -6), (16, 0, -8), (-4, 0, -6), (-8, 0, -4), (-3, 0, -2), Z],
    left_leg_bend=[0, 42, 66, 48, 26, 10, 0],
    right_leg=[Z, (-4, 0, 2), (-20, 0, 5), (-30, 0, 6), (-18, 0, 4), (-7, 0, 2), Z],
    right_leg_bend=[0, 8, 36, 56, 32, 13, 0],
    body=[Z, (4, 2, 4), (15, 4, 12), (22, 3, 10), (14, 0, 4), (6, 0, 1), Z],
    head=[Z, (-10, 0, -4), (-8, -8, -6), (20, -16, -8), (18, -10, -3), (4, -3, 0), Z],
    right_arm=[Z, (-6, 0, 26), (-30, 0, 62), (-42, -10, 48), (-18, -8, 22), (-6, -3, 8), Z],
    left_arm=[Z, (2, 0, -18), (-8, 0, -50), (-24, 14, -10), (-26, 12, -4), (-10, 5, -2), Z],
    right_arm_bend=[0, -14, -34, -46, -30, -12, 0],
    left_arm_bend=[0, -10, -26, -32, -36, -16, 0])
ANIMS['hit_right_leg'] = mirror(ANIMS['hit_left_leg'])

# --- Stagger: thrown back, two steps to catch oneself, arms out, then forward and still. ----------------
T = (0, .1, .2, .34, .48, .64, .8, 1.0, 1.18, 1.35)
ANIMS['stagger'] = keys(T,
    body=[Z, (-20, 12, 6), (-27, 14, 9), (-18, 4, 2), (-10, -10, -7), (4, -8, -6), (20, -2, 0), (12, 3, 2), (2, 1, 0), Z],
    head=[Z, (16, -6, 0), (-12, 14, 0), (-24, 20, 4), (-4, -6, -4), (14, -18, -6), (6, -4, 4), (18, 8, 3), (6, 3, 0), Z],
    right_arm=[Z, (-30, 0, 34), (-84, 0, 58), (-52, 0, 66), (18, 0, 40), (-30, 0, 30), (-46, -10, 20), (-18, -6, 10), (-4, 0, 3), Z],
    left_arm=[Z, (-10, 0, -30), (-40, 0, -52), (-78, 0, -60), (-60, 0, -36), (14, 0, -42), (-24, 8, -22), (-22, 6, -10), (-6, 2, -3), Z],
    right_arm_bend=[0, -16, -26, -40, -56, -30, -44, -36, -12, 0],
    left_arm_bend=[0, -10, -34, -24, -30, -50, -38, -34, -12, 0],
    right_leg=[Z, (10, 0, 4), (34, 0, 6), (30, 0, 6), (6, 0, 5), (-16, 0, 5), (-6, 0, 4), (-2, 0, 3), Z, Z],
    left_leg=[Z, (-10, 0, -4), (-16, 0, -5), (-20, 0, -5), (8, 0, -8), (36, 0, -7), (24, 0, -6), (9, 0, -5), (3, 0, -2), Z],
    right_leg_bend=[0, 56, 30, 14, 22, 32, 28, 16, 6, 0],
    left_leg_bend=[0, 8, 24, 40, 62, 26, 28, 18, 6, 0],
    move=[Z, (0, 0, 2), (0, 0, 2.8), (0, 0, 2.6), (.6, 0, 2.2), (.4, 0, 1.6), (0, 0, .2), (0, 0, -.3), Z, Z])

# --- A hard landing: the knees take it, the hands reach the ground, then a push back up. ----------------
T = (0, .13, .28, .42, .58, .74, .92, 1.15, 1.35, 1.6)
ANIMS['hard_fall'] = keys(T,
    body=[Z, (22, 0, 3), (52, 0, 6), (58, 0, 5), (50, 0, 4), (48, 2, 3), (34, 0, 1), (6, 0, 0), (-6, 0, 0), Z],
    head=[Z, (-12, 0, 0), (16, 0, 0), (4, 6, 0), (-28, 8, 0), (-24, -6, 0), (-6, -4, 0), (12, 0, 0), (-8, 0, 0), Z],
    right_arm=[Z, (-34, 0, 40), (-70, 0, 16), (-64, 0, 12), (-58, 0, 14), (-50, 0, 14), (-14, 0, 16), (-4, 0, 12), (-2, 0, 5), Z],
    left_arm=[Z, (-44, 0, -38), (-58, 6, -16), (-72, 10, -10), (-66, 10, -10), (-60, 8, -10), (-52, 24, -4), (-10, 6, -10), (-2, 0, -5), Z],
    right_arm_bend=[0, -20, -18, -30, -16, -8, -24, -18, -8, 0],
    left_arm_bend=[0, -20, -24, -26, -14, -8, -44, -18, -8, 0],
    right_leg=[Z, (-30, 0, 8), (-28, 0, 9), (-22, 0, 9), (-22, 0, 9), (-20, 0, 8), (-20, 0, 7), (-10, 0, 4), (-3, 0, 2), Z],
    left_leg=[Z, (-56, 0, -8), (-82, 0, -9), (-88, 0, -9), (-86, 0, -9), (-80, 0, -8), (-62, 0, -6), (-20, 0, -4), (-4, 0, -2), Z],
    right_leg_bend=[0, 72, 112, 122, 118, 108, 76, 26, 6, 0],
    left_leg_bend=[0, 74, 112, 120, 116, 110, 86, 32, 8, 0])

# --- A limb comes off: jerk away, look, clutch, the knees give, a step, hunched and shaking. -----------
T = (0, .08, .18, .32, .5, .7, .9, 1.12, 1.4, 1.7)
ANIMS['limb_lost'] = keys(T,
    body=[Z, (-14, 14, 9), (-24, 18, 12), (-4, 6, 4), (28, -8, -6), (34, -6, -4), (27, -2, -2), (30, 2, 1), (14, 0, 0), Z],
    head=[Z, (-14, -10, 0), (-34, -18, 0), (-16, 12, 8), (26, 26, 12), (30, 24, 10), (6, 6, 4), (22, 14, 6), (10, 6, 2), Z],
    right_arm=[Z, (-30, 0, 46), (-66, 0, 62), (-46, -14, 30), (-56, -42, 0), (-62, -46, 0), (-58, -42, 0), (-60, -44, 0), (-24, -18, 2), Z],
    left_arm=[Z, (-36, 0, -44), (-74, 0, -58), (-62, 8, -28), (-44, 36, 0), (-50, 40, 0), (-46, 34, 0), (-48, 36, 0), (-20, 14, -2), Z],
    right_arm_bend=[0, -20, -24, -48, -76, -84, -78, -82, -34, 0],
    left_arm_bend=[0, -20, -20, -44, -68, -76, -72, -76, -30, 0],
    right_leg=[Z, (6, 0, 4), (28, 0, 6), (32, 0, 6), (8, 0, 6), (-4, 0, 6), (-8, 0, 5), (-8, 0, 5), (-3, 0, 2), Z],
    left_leg=[Z, (-8, 0, -4), (-14, 0, -5), (-22, 0, -6), (-38, 0, -7), (-42, 0, -7), (-32, 0, -6), (-34, 0, -6), (-14, 0, -3), Z],
    right_leg_bend=[0, 18, 34, 28, 58, 72, 54, 60, 22, 0],
    left_leg_bend=[0, 16, 24, 44, 66, 70, 52, 58, 22, 0],
    move=[Z, (0, 0, 1.4), (0, 0, 2.4), (0, 0, 2.2), (0, 0, 1), (0, 0, .6), (0, 0, .4), (0, 0, .4), (0, 0, .2), Z])

# --- Fainting: the hand to the head, the knees go, then over backwards. Ends lying, as before. ---------
T = (0, .25, .5, .75, 1.0, 1.22, 1.42, 1.56, 1.8)
ANIMS['faint'] = keys(T,
    body=[Z, (6, -4, -5), (12, 4, 7), (16, 6, 5), (-20, 9, 8), (-60, 8, 4), (-93, 4, 0), (-83, 3, 0), (-88, 0, 0)],
    head=[Z, (20, 6, 8), (30, -6, 12), (36, 0, 8), (-20, 0, -12), (-6, 0, -8), (-20, 6, 0), (4, 20, 0), (0, 26, 0)],
    right_arm=[Z, (-60, -20, 12), (-112, -28, 6), (-40, -10, 14), (-44, 0, 34), (-52, 0, 60), (-12, 0, 72), (-4, 0, 58), (0, 0, 52)],
    left_arm=[Z, (-4, 0, -14), (6, 0, -12), (-6, 0, -8), (-32, 0, -26), (-36, 0, -44), (-8, 0, -56), (-2, 0, -40), (0, 0, -34)],
    right_arm_bend=[0, -60, -96, -50, -30, -24, -14, -10, -8],
    left_arm_bend=[0, -10, -14, -20, -30, -24, -18, -14, -12],
    right_leg=[Z, (-2, 0, 3), (-18, 0, 4), (-48, 0, 6), (-58, 0, 7), (-70, 0, 8), (-90, 0, 8), (-84, 0, 9), (-88, 0, 9)],
    left_leg=[Z, (2, 0, -3), (-10, 0, -3), (-36, 0, -4), (-42, 0, -4), (-62, 0, -5), (-94, 0, -5), (-86, 0, -5), (-88, 0, -5)],
    right_leg_bend=[0, 6, 34, 86, 90, 48, 14, 8, 4],
    left_leg_bend=[0, 4, 20, 62, 100, 72, 30, 14, 10],
    move=[Z, (0, -.4, 0), (0, -1.6, 0), (0, -5, 0), (0, -8, 0), (0, -9.4, 0), (0, -9, 0), (0, -9, 0), (0, -9, 0)])

# --- Getting up: over onto the side, the elbow, hand and knee, one foot, stand, breathe. ---------------
T = (0, .3, .6, .92, 1.24, 1.56, 1.9, 2.22, 2.5, 2.8)
ANIMS['get_up'] = keys(T,
    body=[(-88, 0, 0), (-84, 4, 6), (-68, 18, 26), (-38, 24, 22), (12, 14, 8), (30, 4, 2), (34, 0, 0), (8, 0, 0), (-7, 0, 0), Z],
    head=[Z, (26, -10, 0), (30, -22, -6), (24, -16, -6), (6, -6, 0), (14, 6, 0), (-4, 4, 0), (10, 0, 0), (-12, 0, 0), Z],
    right_arm=[(0, 0, 40), (6, 0, 34), (40, 0, 30), (46, 0, 26), (-30, 0, 20), (-42, 0, 14), (-20, 0, 12), (-4, 0, 10), (4, 0, 8), Z],
    left_arm=[(0, 0, -30), (-22, 8, -24), (-64, 34, -6), (-52, 30, -8), (-48, 10, -12), (-60, 20, -4), (-44, 16, -4), (-8, 0, -10), (3, 0, -8), Z],
    right_arm_bend=[-4, -14, -92, -30, -10, -14, -20, -14, -8, 0],
    left_arm_bend=[-4, -30, -60, -50, -40, -36, -28, -14, -8, 0],
    right_leg=[(-88, 0, 6), (-88, 0, 6), (-70, 0, 8), (-56, 0, 8), (-4, 0, 7), (6, 0, 6), (-6, 0, 5), (-6, 0, 3), (-1, 0, 2), Z],
    left_leg=[(-88, 0, -5), (-104, 0, -6), (-112, 0, -8), (-108, 0, -8), (-92, 0, -8), (-84, 0, -8), (-46, 0, -6), (-10, 0, -4), (-1, 0, -2), Z],
    right_leg_bend=[4, 10, 40, 76, 94, 96, 46, 14, 3, 0],
    left_leg_bend=[8, 58, 92, 110, 100, 90, 58, 18, 4, 0],
    move=[(0, -9, 0), (0, -9, 0), (0, -9.2, 0), (0, -9.6, 0), None, None, None, None, None, None])

# --- What goes on for a while: uneven breaths and small shifts of weight, long enough not to be noticed. ---
T = (0, .55, 1.25, 1.8, 2.7, 3.2, 3.95, 4.5, 5.25, 5.85, 6.6)
ANIMS['kneel'] = keys(T,
    body=[(16, 0, 0), (10, 0, 1), (19, 1, 2), (13, 2, 3), (22, 2, 2), (18, 0, 0), (25, -1, -2), (12, -2, -3), (18, -1, -2), (13, 0, -1), (16, 0, 0)],
    head=[(20, 0, 0), (12, 2, 0), (24, 6, 2), (18, 9, 3), (30, 6, 2), (27, 0, 0), (32, -4, -2), (8, -8, -3), (22, -6, -2), (16, -2, 0), (20, 0, 0)],
    right_arm=[(-34, -32, 0), (-37, -33, 0), (-33, -32, 0), (-38, -34, 0), (-32, -32, 0), (-36, -33, 0), (-30, -30, 0), (-41, -35, 0), (-34, -32, 0), (-37, -33, 0), (-34, -32, 0)],
    left_arm=[(-8, 0, -10), (-6, 0, -13), (-10, 0, -10), (-9, 0, -12), (-14, 4, -9), (-13, 4, -9), (-18, 8, -8), (-10, 0, -15), (-10, 0, -11), (-7, 0, -11), (-8, 0, -10)],
    right_arm_bend=[-58, -62, -56, -64, -55, -60, -52, -66, -58, -62, -58],
    left_arm_bend=[-20, -24, -19, -23, -18, -20, -14, -28, -20, -24, -20],
    right_leg=[(-4, 0, 5)] * 11, left_leg=[(-6, 0, -5)] * 11,
    right_leg_bend=[94] * 11, left_leg_bend=[96] * 11)
T = (0, .7, 1.4, 2.3, 2.9, 3.8, 4.4, 5.2, 6.2)
ANIMS['hold_wound'] = keys(T,
    body=[(13, 0, 3), (9, 1, 3), (16, 1, 4), (11, 0, 2), (19, -2, 4), (17, -2, 5), (23, -1, 4), (9, 0, 2), (13, 0, 3)],
    head=[(12, -6, 0), (6, -8, 0), (17, -10, 1), (10, -4, 0), (22, -2, -2), (20, 4, -1), (30, 0, 0), (2, -6, 2), (12, -6, 0)],
    right_arm=[(-58, -38, 0), (-60, -38, 0), (-57, -39, 0), (-61, -40, 0), (-55, -38, 0), (-59, -39, 0), (-52, -37, 0), (-63, -40, 0), (-58, -38, 0)],
    left_arm=[(-50, 40, 0), (-52, 40, 0), (-49, 41, 0), (-53, 42, 0), (-47, 40, 0), (-51, 41, 0), (-45, 39, 0), (-55, 42, 0), (-50, 40, 0)],
    right_leg=[(-3, 0, 3), (-3, 0, 3), (-8, 0, 3), (-9, 0, 3), (-9, 0, 3), (-4, 0, 3), (-3, 0, 3), (-3, 0, 3), (-3, 0, 3)],
    left_leg=[(-6, 0, -3), (-6, 0, -3), (-2, 0, -3), (-2, 0, -3), (-2, 0, -3), (-6, 0, -3), (-10, 0, -3), (-7, 0, -3), (-6, 0, -3)],
    right_leg_bend=[8, 7, 20, 22, 21, 10, 14, 7, 8],
    left_leg_bend=[14, 13, 6, 6, 7, 14, 30, 15, 14])
T = (0, .45, 1.15, 1.55, 2.35, 2.85, 3.7, 4.05, 4.6, 5.4, 5.8)
ANIMS['breathless'] = keys(T,
    body=[(15, 0, 0), (7, 0, 0), (16, 1, 1), (8, 0, 1), (18, -1, 1), (6, -1, 0), (20, 0, -1), (14, 1, -2), (2, 2, -2), (19, 0, -1), (15, 0, 0)],
    head=[(8, 0, 0), (-14, 0, 0), (7, 3, 0), (-9, 4, 0), (12, 6, 2), (-13, 2, 0), (17, -3, -2), (16, -6, -2), (-24, -4, 0), (14, 0, 0), (8, 0, 0)],
    right_arm=[(-44, -34, 0), (-52, -32, 0), (-43, -34, 0), (-50, -33, 0), (-42, -34, 0), (-53, -32, 0), (-40, -33, 0), (-42, -34, 0), (-56, -30, 0), (-42, -34, 0), (-44, -34, 0)],
    left_arm=[(-6, 0, -5), (-10, 0, -15), (-5, 0, -5), (-9, 0, -13), (-6, 0, -4), (-11, 0, -16), (-18, 8, -4), (-18, 8, -5), (-6, 0, -21), (-5, 0, -5), (-6, 0, -5)],
    right_arm_bend=[-64, -74, -62, -70, -60, -76, -58, -60, -80, -60, -64],
    left_arm_bend=[-14, -20, -12, -18, -12, -22, -28, -28, -26, -13, -14],
    right_leg=[(-4, 0, 3), (-3, 0, 3), (-4, 0, 3), (-3, 0, 3), (-8, 0, 3), (-9, 0, 3), (-9, 0, 3), (-7, 0, 3), (-3, 0, 3), (-4, 0, 3), (-4, 0, 3)],
    left_leg=[(-6, 0, -3), (-5, 0, -3), (-6, 0, -3), (-5, 0, -3), (-2, 0, -3), (-1, 0, -3), (-2, 0, -3), (-3, 0, -3), (-5, 0, -3), (-6, 0, -3), (-6, 0, -3)],
    right_leg_bend=[10, 7, 11, 8, 22, 20, 24, 16, 7, 11, 10],
    left_leg_bend=[15, 11, 16, 12, 6, 5, 7, 9, 10, 16, 15])

LOOPS = {'kneel', 'hold_wound', 'breathless'}
HOLDS = {'faint'}


def spline(ks, t, loop):
    """Catmull-Rom through the keys: no stop at every pose, and it swings a little past on the way."""
    if len(ks) == 1 or t <= ks[0][0]:
        return ks[0][1]
    if t >= ks[-1][0]:
        return ks[-1][1]
    i = next(i for i in range(len(ks) - 1) if ks[i][0] <= t <= ks[i + 1][0])
    (t0, p0), (t1, p1) = ks[i], ks[i + 1]

    def slope(j):
        if 0 < j < len(ks) - 1:
            a, b = ks[j - 1], ks[j + 1]
            span, rise = b[0] - a[0], [y - x for x, y in zip(a[1], b[1])]
        elif loop:
            a, b = ks[-2], ks[1]
            span, rise = b[0] + ks[-1][0] - a[0], [y - x for x, y in zip(a[1], b[1])]
        else:
            return (0, 0, 0)
        return [r / span for r in rise]

    m0, m1, d = slope(i), slope(i + 1), t1 - t0
    u = (t - t0) / d
    h = (2 * u**3 - 3 * u**2 + 1, u**3 - 2 * u**2 + u, -2 * u**3 + 3 * u**2, u**3 - u**2)
    return tuple(h[0] * p0[k] + h[1] * d * m0[k] + h[2] * p1[k] + h[3] * d * m1[k] for k in range(3))


def sample(name, anim):
    """Every bone once a tick, legs as the file wants them and the body lowered so that a foot stays on the ground."""
    loop, length = name in LOOPS, max(ks[-1][0] for ks in anim.values())
    times = [round(i * TICK, 2) for i in range(round(length / TICK) + 1)]
    out = {}
    for t in times:
        at = {b: list(spline(ks, t, loop)) for b, ks in anim.items() if b != 'move'}
        body = at.get('body', [0, 0, 0])
        for side in ('right', 'left'):
            if at.get(side + '_leg_bend'):
                at[side + '_leg_bend'][0] = max(0, at[side + '_leg_bend'][0])
                at[side + '_arm_bend'] = [min(0, at.get(side + '_arm_bend', Z)[0]), 0, 0]
        # How far the straighter leg reaches down is how high the hips are.
        reach = max(6 * math.cos(math.radians(at[s + '_leg'][0])) + 6 * math.cos(math.radians(at[s + '_leg'][0] + at[s + '_leg_bend'][0])) for s in ('right', 'left'))
        for side in ('right', 'left'):
            leg = at[side + '_leg']
            # The game rolls the whole body the other way around z than one part of it.
            at[side + '_leg'] = [leg[0] - body[0], leg[1], leg[2] + body[2]]
        move = list(spline(anim['move'], t, loop)) if 'move' in anim else [0, 0, 0]
        ground = -max(0, 12 - reach)
        # Someone on the ground is placed by hand; the rest stands on its feet.
        given = [k for k in anim.get('move', []) if k[1][1] != 0]
        if not given:
            move[1] = ground
        elif name == 'get_up':
            w = min(1, max(0, (t - given[-1][0]) / .4))
            move[1] = move[1] * (1 - w) + ground * w
        at['move'] = move
        for b, v in at.items():
            out.setdefault(b, []).append((t, [round(x, 2) + 0 for x in v]))
    if loop:
        for ks in out.values():
            ks[-1] = (ks[-1][0], ks[0][1])
    return length, out


def export(name, length, bones):
    def track(ks):
        if all(v == ks[0][1] for _, v in ks):
            return {'0.0': ks[0][1]}
        return {str(t): v for t, v in ks}

    moved = {}
    for bone in BONES:
        if bone in bones and any(any(v) for _, v in bones[bone]):
            moved[bone] = {'rotation': track(bones[bone])}
    if any(any(v) for _, v in bones['move']):
        moved.setdefault('body', {})['position'] = track(bones['move'])
    data = {'animation_length': length, **({'loop': True} if name in LOOPS else {'loop': 'hold_on_last_frame'} if name in HOLDS else {}), 'bones': moved}
    with open(f'{OUT}/{name}.json', 'w') as f:
        json.dump({'format_version': '1.8.0', 'animations': {name: data}}, f)
        f.write('\n')


def bridge(action, **params):
    body = json.dumps({'id': action, 'action': action, 'params': params}).encode()
    request = urllib.request.Request('http://127.0.0.1:8797/command', body, {'content-type': 'application/json'})
    answer = json.load(urllib.request.urlopen(request, timeout=120))
    if not answer.get('ok'):
        raise RuntimeError(f"{action}: {answer.get('error')}")
    return answer.get('result')


def blockbench(sampled):
    """A copy of the player with every part under the body, opened, given the animations and saved."""
    path = os.path.abspath('art-source/player_reactions.bbmodel')
    with open('art-source/player_stage6.bbmodel') as f:
        model = json.load(f)
    body = next(g['uuid'] for g in model['groups'] if g['name'] == 'body')
    root = next(o for o in model['outliner'] if o['uuid'] == body)
    root['children'] += [o for o in model['outliner'] if o is not root]
    model['outliner'], model['animations'], model['name'] = [root], [], 'player_reactions'
    with open(path, 'w') as f:
        json.dump(model, f)
    if bridge('get_status')['has_project']:
        raise RuntimeError('Blockbench has a project open; not touching it')
    bridge('load_project', path=path)
    for name, (length, bones) in sampled.items():
        bridge('create_animation', name=name, length=length, loop='loop' if name in LOOPS else 'hold' if name in HOLDS else 'once')
        frames = []
        for bone, ks in bones.items():
            for t, v in ks:
                # Blockbench turns x and y the other way round than the files.
                if bone == 'move':
                    frames.append({'bone': 'body', 'channel': 'position', 'time': t, 'value': v, 'interpolation': 'linear'})
                else:
                    frames.append({'bone': bone, 'channel': 'rotation', 'time': t, 'value': [-v[0], -v[1], v[2]], 'interpolation': 'linear'})
        bridge('add_keyframes', animation=name, keyframes=frames, length=length)
    bridge('save_project', path=path)


if __name__ == '__main__':
    sampled = {name: sample(name, anim) for name, anim in ANIMS.items()}
    for name, (length, bones) in sampled.items():
        export(name, length, bones)
        print(name, length, len(bones['move']))
    if '--bbmodel' in sys.argv:
        blockbench(sampled)
