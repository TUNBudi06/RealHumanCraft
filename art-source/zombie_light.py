#!/usr/bin/env python3
"""A zombie against light: run from the app folder. Uses reactions.py to sample and write.

zombie_cover_face: a UV lamp or blue fire in its face, arms up over the eyes, head turned away, a step back.
zombie_grope: dazzled blind, the arms sweep ahead and the head turns, feeling for the way. Both are laid over the
zombie's own pose, arms held out.
"""
import os, sys

sys.path.insert(0, os.path.dirname(__file__))
import reactions as R

Z = R.Z
ANIMS = {}

T = (0, .15, .3, .5, .7, .85, 1.0)
ANIMS['zombie_cover_face'] = R.keys(T,
    body=[Z, (-4, 0, 0), (-10, 6, 0), (-12, 8, 0), (-10, 6, 0), (-5, 2, 0), Z],
    head=[Z, (8, 10, 0), (16, 22, 4), (18, 26, 4), (16, 22, 4), (8, 8, 0), Z],
    right_arm=[Z, (-40, 10, 0), (-70, 30, -10), (-78, 34, -12), (-74, 32, -10), (-36, 12, -4), Z],
    left_arm=[Z, (-40, -10, 0), (-64, -28, 10), (-72, -32, 12), (-68, -30, 10), (-34, -10, 4), Z],
    right_arm_bend=[0, -40, -80, -92, -86, -40, 0],
    left_arm_bend=[0, -36, -76, -88, -80, -36, 0],
    right_leg=[Z, (6, 0, 2), (12, 0, 2), (10, 0, 2), (8, 0, 2), (4, 0, 1), Z],
    left_leg=[Z, (-4, 0, -2), (-8, 0, -2), (-8, 0, -2), (-6, 0, -2), (-3, 0, -1), Z],
    right_leg_bend=[0, 8, 14, 12, 10, 6, 0],
    left_leg_bend=[0, 6, 10, 10, 8, 4, 0],
    move=[Z, (0, 0, -.3), (0, 0, -.8), (0, 0, -1.0), (0, 0, -.9), (0, 0, -.4), Z])

T = (0, .2, .4, .6, .8, 1.0, 1.2)
ANIMS['zombie_grope'] = R.keys(T,
    body=[Z, (4, -6, 0), (6, 4, 0), (4, 10, 0), (6, -2, 0), (4, -6, 0), Z],
    head=[Z, (-6, -24, 4), (-4, 6, -2), (-8, 28, -4), (-4, 0, 0), (-6, -16, 2), Z],
    right_arm=[Z, (-10, -22, 4), (-6, 8, 2), (-12, 24, 0), (-8, 0, 2), (-10, -16, 4), Z],
    left_arm=[Z, (-6, -18, 0), (-10, 10, -2), (-8, 26, -4), (-12, 2, -2), (-6, -14, 0), Z],
    right_arm_bend=[0, -14, -6, -18, -8, -12, 0],
    left_arm_bend=[0, -8, -16, -6, -14, -10, 0],
    right_leg=[Z, (-4, 0, 1), (2, 0, 1), (-2, 0, 1), (4, 0, 1), (-2, 0, 1), Z],
    left_leg=[Z, (2, 0, -1), (-4, 0, -1), (3, 0, -1), (-2, 0, -1), (2, 0, -1), Z],
    right_leg_bend=[0, 4, 8, 4, 6, 4, 0],
    left_leg_bend=[0, 6, 4, 8, 4, 6, 0])

if __name__ == '__main__':
    for name, anim in ANIMS.items():
        length, bones = R.sample(name, anim)
        R.export(name, length, bones)
        print(name, length)
