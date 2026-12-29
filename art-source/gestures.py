#!/usr/bin/env python3
"""Writes the animations of keeping company and of the gestures against bees. Run from the app folder."""
import json
from math import sin, pi

TO = 'src/main/resources/assets/realhumancraft/player_animations/'


def write(name, length, loop, bones):
    """bones: name -> function of the time giving the rotation, and for the body a height."""
    step = 0.05
    times = [round(i * step, 2) for i in range(round(length / step) + 1)]
    out = {}
    for bone, of in bones.items():
        channel = 'position' if bone == 'body_down' else 'rotation'
        out.setdefault(bone.replace('_down', ''), {})[channel] = {str(t): [round(v, 2) for v in of(t)] for t in times}
    with open(TO + name + '.json', 'w') as file:
        json.dump({'format_version': '1.8.0', 'animations': {name: {'animation_length': length, 'loop': loop, 'bones': out}}}, file)


def still(*rotation):
    return lambda t: rotation


# Kneeling, both hands around theirs, breathing slowly.
def breath(t):
    return sin(2 * pi * t / 4)


write('company', 4, True, {
    'body': lambda t: (14 + breath(t), 0, 0), 'body_down': still(0, -6, 0),
    'head': lambda t: (24 + 2 * breath(t), 0, 4),
    'right_arm': still(-42, -16, 0), 'left_arm': still(-38, 16, 0),
    'right_arm_bend': still(-18, 0, 0), 'left_arm_bend': still(-18, 0, 0),
    'right_leg': still(-40, 0, 6), 'left_leg': still(-40, 0, -6),
    'right_leg_bend': still(90, 0, 0), 'left_leg_bend': still(90, 0, 0),
})


# In and out again over the whole length.
def swell(t, length, ramp=0.25):
    return min(1, t / ramp, (length - t) / ramp)


# A hand beating the air in front of the face, the head pulled back and away.
write('swat', 1.2, False, {
    'head': lambda t: (-8 * swell(t, 1.2), 14 * swell(t, 1.2), -6 * swell(t, 1.2)),
    'right_arm': lambda t: (-112 * swell(t, 1.2), (-10 + 38 * sin(2 * pi * t * 2.5)) * swell(t, 1.2), 0),
    'right_arm_bend': lambda t: (-45 * swell(t, 1.2), 0, 0),
    'left_arm': lambda t: (-25 * swell(t, 1.2), 10 * swell(t, 1.2), 0),
})

# The other forearm held up, short strokes of the right hand on it.
write('scratch', 2.2, False, {
    'head': lambda t: (16 * swell(t, 2.2, 0.4), 12 * swell(t, 2.2, 0.4), 0),
    'left_arm': lambda t: (-48 * swell(t, 2.2, 0.4), 36 * swell(t, 2.2, 0.4), 0),
    'left_arm_bend': lambda t: (-55 * swell(t, 2.2, 0.4), 0, 0),
    'right_arm': lambda t: ((-52 + 7 * sin(2 * pi * t * 4)) * swell(t, 2.2, 0.4), -36 * swell(t, 2.2, 0.4), 0),
    'right_arm_bend': lambda t: ((-50 - 8 * sin(2 * pi * t * 4)) * swell(t, 2.2, 0.4), 0, 0),
})
