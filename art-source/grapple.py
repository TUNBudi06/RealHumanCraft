#!/usr/bin/env python3
"""The tearing of a part off someone held: run from the app folder. Uses reactions.py to sample and write.

tear_pull, tear_twist, tear_brace: three ways of one pull by the one who holds, picked in turn so that no two pulls
look the same; tear_rip: the moment it gives, thrown back with the part in the hands; torn_strain: the one held, who
arches, throws the head back, flails and kicks. Poses as reactions.py writes them.
"""
import os, sys

sys.path.insert(0, os.path.dirname(__file__))
import reactions as R

Z = R.Z
ANIMS = {}

T = (0, .12, .26, .4, .56, .72, .9)
ANIMS['tear_brace'] = R.keys(T,
    body=[Z, (6, 0, 0), (-10, 0, 0), (-24, 0, 0), (-26, 0, 0), (-12, 0, 0), Z],
    head=[Z, (8, 0, 0), (-2, 0, 0), (-14, 0, 0), (-16, 0, 0), (-6, 0, 0), Z],
    right_arm=[Z, (-72, -6, 6), (-64, -6, 8), (-34, -4, 10), (-28, -4, 10), (-40, -4, 6), Z],
    left_arm=[Z, (-72, 6, -6), (-64, 6, -8), (-34, 4, -10), (-28, 4, -10), (-40, 4, -6), Z],
    right_arm_bend=[0, -24, -34, -50, -56, -30, 0],
    left_arm_bend=[0, -24, -34, -50, -56, -30, 0],
    # A foot up against the body for purchase.
    right_leg=[Z, (-20, 0, 2), (-44, 0, 3), (-48, 0, 3), (-46, 0, 3), (-22, 0, 2), Z],
    right_leg_bend=[0, 30, 52, 40, 36, 20, 0],
    left_leg=[Z, (2, 0, -1), (6, 0, -2), (10, 0, -2), (10, 0, -2), (5, 0, -1), Z],
    left_leg_bend=[0, 8, 14, 18, 18, 10, 0])

T = (0, .12, .24, .38, .52, .66, .8)
ANIMS['tear_twist'] = R.keys(T,
    body=[Z, (4, -10, 0), (6, -22, 0), (-6, 12, 0), (-12, 22, 0), (-6, 8, 0), Z],
    head=[Z, (6, -6, 0), (8, -12, 0), (-4, 8, 0), (-8, 12, 0), (-3, 4, 0), Z],
    right_arm=[Z, (-66, -10, 8), (-78, -24, 10), (-60, 18, 14), (-46, 26, 12), (-28, 10, 6), Z],
    left_arm=[Z, (-66, 10, -8), (-78, 24, -10), (-64, -10, -14), (-52, -16, -12), (-28, -6, -6), Z],
    right_arm_bend=[0, -30, -36, -20, -12, -10, 0],
    left_arm_bend=[0, -30, -36, -20, -12, -10, 0],
    right_leg=[Z, (0, 0, 2), (4, 0, 3), (-6, 0, 2), (-10, 0, 2), (-4, 0, 1), Z],
    left_leg=[Z, (0, 0, -2), (-4, 0, -3), (8, 0, -2), (12, 0, -2), (5, 0, -1), Z],
    right_leg_bend=[0, 6, 10, 14, 16, 8, 0],
    left_leg_bend=[0, 6, 8, 10, 12, 6, 0])

T = (0, .12, .22, .34, .5, .68)
ANIMS['tear_rip'] = R.keys(T,
    body=[Z, (-12, 0, 0), (-20, 0, 0), (-12, 0, 0), (-4, 0, 0), Z],
    head=[Z, (-10, 0, 0), (-14, 0, 0), (-6, 0, 0), (-2, 0, 0), Z],
    right_arm=[Z, (-58, -8, 14), (-106, -10, 22), (-96, -8, 18), (-50, -4, 8), Z],
    left_arm=[Z, (-58, 8, -14), (-100, 10, -22), (-90, 8, -18), (-46, 4, -8), Z],
    right_arm_bend=[0, -20, -30, -34, -18, 0],
    left_arm_bend=[0, -20, -30, -34, -18, 0],
    right_leg=[Z, (-8, 0, 2), (-16, 0, 3), (-10, 0, 2), (-4, 0, 1), Z],
    left_leg=[Z, (10, 0, -2), (18, 0, -3), (12, 0, -2), (4, 0, -1), Z],
    right_leg_bend=[0, 10, 18, 14, 6, 0],
    left_leg_bend=[0, 14, 24, 16, 6, 0],
    move=[Z, (0, 0, -.6), (0, 0, -1.4), (0, 0, -1.2), (0, 0, -.5), Z])

T = (0, .1, .2, .32, .46, .6, .74, .88)
ANIMS['torn_strain'] = R.keys(T,
    body=[Z, (-8, 6, 0), (-14, -6, 4), (-10, 8, -4), (-16, -4, 3), (-8, 4, -2), (-4, 0, 0), Z],
    head=[Z, (-18, 10, 6), (-30, -12, -8), (-24, 14, 8), (-32, -10, -6), (-14, 6, 2), (-6, 0, 0), Z],
    right_arm=[Z, (-30, 0, 30), (-70, -18, 52), (-40, 8, 22), (-90, -18, 46), (-50, 0, 28), (-20, 0, 10), Z],
    left_arm=[Z, (-34, 0, -26), (-22, 10, -60), (-80, -10, -38), (-32, 0, -56), (-56, 0, -20), (-20, 0, -8), Z],
    right_arm_bend=[0, -20, -56, -30, -66, -40, -16, 0],
    left_arm_bend=[0, -24, -30, -60, -34, -50, -14, 0],
    right_leg=[Z, (-14, 0, 4), (10, 0, 2), (-24, 0, 6), (8, 0, 2), (-10, 0, 2), (-4, 0, 0), Z],
    left_leg=[Z, (10, 0, -2), (-18, 0, -4), (6, 0, -2), (-20, 0, -4), (4, 0, -1), Z, Z],
    right_leg_bend=[0, 20, 6, 30, 10, 14, 4, 0],
    left_leg_bend=[0, 8, 26, 10, 28, 8, 2, 0])

if __name__ == '__main__':
    for name, anim in ANIMS.items():
        length, bones = R.sample(name, anim)
        R.export(name, length, bones)
        print(name, length)
