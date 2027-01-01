#!/usr/bin/env python3
"""The tearing of a part off someone held: run from the app folder. Uses reactions.py to sample and write.

The pulls themselves are not keyframes: hold.rs locks the hands on the part and moves both bodies by IK. Only
tear_rip is, the moment it gives: thrown back a little with the part in the hands. Poses as reactions.py writes them.
"""
import os, sys

sys.path.insert(0, os.path.dirname(__file__))
import reactions as R

Z = R.Z
ANIMS = {}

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

if __name__ == '__main__':
    for name, anim in ANIMS.items():
        length, bones = R.sample(name, anim)
        R.export(name, length, bones)
        print(name, length)
