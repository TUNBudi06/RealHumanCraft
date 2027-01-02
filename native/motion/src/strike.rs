//! One blow as a path through four phases: wind-up, strike, follow-through and recovery. The server sweeps the blade
//! of this path through bodies and the client draws the same numbers, so only a few of them are ever sent.
//!
//! Keys are written from the body: right, up from the feet and ahead, in pixels of a model. The output is in the
//! model's own space: x to its left, y down from the neck, z backwards.

use crate::limbs::{reach_with, stand, work_reach};
use rhc_core::math::{v, Quat, V3};
use std::f32::consts::{FRAC_PI_2, PI};

/// See Fighting.java for the order of both.
pub const STRIKE_IN: usize = 13;
pub const STRIKE_OUT: usize = 52;

/// Classes, in the order of Fighting.Arm.
const AXE: usize = 1;
const KNIFE: usize = 2;
const SPEAR: usize = 3;
const MACE: usize = 4;
const GREAT: usize = 5;
const SHIELD: usize = 6;
const HANDS: usize = 7;
const IMPROVISED: usize = 8;
const BOW: usize = 9;
const CLASSES: usize = 10;

/// Moves: the four directions of the mouse, then running, jumping and crouched; below 0 is the stance.
#[cfg(test)]
const RIGHT: i32 = 0;
#[cfg(test)]
const LEFT: i32 = 1;
#[cfg(test)]
const OVER: i32 = 2;
#[cfg(test)]
const THRUST: i32 = 3;
const RUN: i32 = 4;
const JUMP: i32 = 5;
const LOW: i32 = 6;
/// Bringing the weapon out.
const DRAW: i32 = 7;
/// An elbow, for what is too close for a fist.
const ELBOW: i32 = 8;

/// Not blows: the weapon held across the body, thrown back off a parry, the answer to one, and getting out of the way.
const GUARD: i32 = 9;
const RECOIL: i32 = 10;
const RIPOSTE: i32 = 11;
const DODGE_BACK: i32 = 12;
const DODGE_LEFT: i32 = 13;
const DODGE_RIGHT: i32 = 14;
/// Hauling something out that is stuck: the hand takes hold at the mark and tugs.
const HEAVE: i32 = 15;
/// Tugs of one haul.
const TUGS: f32 = 3.0;
/// The head itself, driven into a face.
const HEADBUTT: i32 = 16;
/// From here on a posture that lasts, built in hold.rs.
const AIM: i32 = 17;
/// A weapon for both hands carried about while nothing threatens: below 0 like the stance.
const CARRY: i32 = -2;
/// Putting the weapon away: from the guard back to the hip, or over the shoulder, the draw the other way round.
const SHEATHE: i32 = -3;

#[path = "hold.rs"]
mod hold;

/// What a move does with the body.
#[derive(Clone, Copy, PartialEq)]
enum Shape {
    SlashRight,
    SlashLeft,
    Over,
    Thrust,
    LowSweep,
    Straight,
    Hook,
    Uppercut,
    Kick,
    Knee,
    Shove,
    Bash,
    Elbow,
    Guard,
    Recoil,
    Riposte,
    DodgeBack,
    DodgeLeft,
    DodgeRight,
    Heave,
    Butt,
}

/// The whole body at one moment.
#[derive(Clone, Copy, Default)]
struct Key {
    hand: V3,
    /// Where the blade points.
    blade: V3,
    other: V3,
    /// Of the trunk: the right shoulder back, and forward.
    twist: f32,
    lean: f32,
    /// Hips down, and the upper body ahead.
    drop: f32,
    lunge: f32,
    /// How far each foot stands ahead.
    feet: [f32; 2],
    /// The right leg raised, and its knee bent, in radians.
    leg: f32,
    knee: f32,
    /// Both knees on the ground, 0 to 1.
    kneel: f32,
    /// The thighs set apart, to kneel astride someone, in radians.
    spread: f32,
    /// The head of its own: chin down is positive, and it moves aside from the trunk.
    nod: f32,
    head: V3,
    /// Where each elbow points, x outward; nothing for the usual.
    pole: [V3; 2],
    /// The shoulders drawn back.
    back: f32,
    /// Pixels the other hand holds further along the haft than usual, for a weapon held in both hands.
    slide: f32,
}

impl Key {
    fn mix(a: &Key, b: &Key, t: f32) -> Key {
        let f = |a: f32, b: f32| a + (b - a) * t;
        let p = |a: V3, b: V3| a + (b - a) * t;
        Key {
            hand: p(a.hand, b.hand),
            blade: turned(a.blade, b.blade, t),
            other: p(a.other, b.other),
            twist: f(a.twist, b.twist),
            lean: f(a.lean, b.lean),
            drop: f(a.drop, b.drop),
            lunge: f(a.lunge, b.lunge),
            feet: [f(a.feet[0], b.feet[0]), f(a.feet[1], b.feet[1])],
            leg: f(a.leg, b.leg),
            knee: f(a.knee, b.knee),
            kneel: f(a.kneel, b.kneel),
            spread: f(a.spread, b.spread),
            nod: f(a.nod, b.nod),
            head: p(a.head, b.head),
            pole: [p(a.pole[0], b.pole[0]), p(a.pole[1], b.pole[1])],
            back: f(a.back, b.back),
            slide: f(a.slide, b.slide),
        }
    }

    /// Smooth through `h` from `a` to `b`, at rest at both ends; `t` from 0 to 1.
    fn through(a: &Key, h: &Key, b: &Key, t: f32) -> Key {
        let (from, to, u, first) = if t < 0.5 { (a, h, t * 2.0, true) } else { (h, b, t * 2.0 - 1.0, false) };
        let (u2, u3) = (u * u, u * u * u);
        let (p0, p1) = (2.0 * u3 - 3.0 * u2 + 1.0, -2.0 * u3 + 3.0 * u2);
        // The speed in the middle points from the start to the end.
        let m = if first { u3 - u2 } else { u3 - 2.0 * u2 + u };
        // Feet and hips lead: most of their turn is done before the arm arrives.
        let lead = if first { u * (2.0 - u) } else { smooth(u) };
        let f = |x0: f32, x1: f32| x0 + (x1 - x0) * lead;
        let p = |x0: V3, x1: V3, a: V3, b: V3| x0 * p0 + x1 * p1 + (b - a) * (m * 0.5);
        Key {
            hand: p(from.hand, to.hand, a.hand, b.hand),
            blade: turned(from.blade, to.blade, u),
            other: p(from.other, to.other, a.other, b.other),
            twist: f(from.twist, to.twist),
            lean: f(from.lean, to.lean),
            drop: f(from.drop, to.drop),
            lunge: f(from.lunge, to.lunge),
            feet: [f(from.feet[0], to.feet[0]), f(from.feet[1], to.feet[1])],
            // A leg is what strikes in a kick, so it goes through like a hand.
            leg: p0 * from.leg + p1 * to.leg + m * (b.leg - a.leg) * 0.5,
            knee: p0 * from.knee + p1 * to.knee + m * (b.knee - a.knee) * 0.5,
            kneel: f(from.kneel, to.kneel),
            spread: f(from.spread, to.spread),
            nod: f(from.nod, to.nod),
            head: p(from.head, to.head, a.head, b.head),
            pole: [p(from.pole[0], to.pole[0], a.pole[0], b.pole[0]), p(from.pole[1], to.pole[1], a.pole[1], b.pole[1])],
            back: f(from.back, to.back),
            slide: f(from.slide, to.slide),
        }
    }
}

/// A direction a share of the way round to another.
fn turned(a: V3, b: V3, t: f32) -> V3 {
    let (a, b) = (a.unit_or(v(0.0, 0.0, 1.0)), b.unit_or(v(0.0, 0.0, 1.0)));
    let angle = a.dot(b).clamp(-1.0, 1.0).acos();
    if angle < 0.01 {
        return b;
    }
    // Straight opposite there are many ways round; over the top is the one a blade takes.
    let axis = a.cross(b).unit_or(a.cross(v(0.0, 1.0, 0.0)).unit_or(v(1.0, 0.0, 0.0)));
    about(axis, angle * t).turn(a)
}

fn about(axis: V3, angle: f32) -> Quat {
    let (sin, cos) = (angle / 2.0).sin_cos();
    Quat { v: axis * sin, w: cos }
}

fn smooth(t: f32) -> f32 {
    let t = t.clamp(0.0, 1.0);
    t * t * (3.0 - 2.0 * t)
}

/// Pixels of blade beyond the grip: what hits.
fn blade(class: usize) -> f32 {
    [14.0, 12.0, 8.0, 22.0, 12.0, 19.0, 6.0, 2.0, 12.0, 10.0][class]
}

/// Where the other hand holds a weapon that takes both, in pixels along the haft from the first (towards the point is
/// positive), or None for one hand.
fn haft(class: usize) -> Option<f32> {
    match class {
        AXE => Some(-3.5),
        GREAT => Some(-4.0),
        SPEAR => Some(6.0),
        _ => None,
    }
}

/// Whether both hands are on the haft in this move: not while flung off a parry, hauling, or striking with the elbow
/// or the head, and not in the postures, which place both hands themselves.
fn grips(class: usize, m: i32) -> bool {
    haft(class).is_some()
        && m < AIM
        && m != DRAW
        && (m < 0 || !matches!(shape(class, m), Shape::Recoil | Shape::Heave | Shape::Elbow | Shape::Butt))
}

/// Ticks one way of carrying lasts before the next, and ticks to change from one to the next.
const CARRIES: f32 = 240.0;
const CHANGES: f32 = 30.0;

/// Ways to carry a weapon that takes both hands: right hand, where the haft points, twist, lean, nod, slide. The first
/// five also do for walking; the others only for standing about.
#[rustfmt::skip]
const HEAVY: [(V3, V3, f32, f32, f32, f32); 10] = [
    // Low, the head up on the left.
    (v(3.5, 13.5, 3.0), v(-0.75, 0.35, 0.55), 0.10, 0.02, 0.00, 0.0),
    // Across the chest.
    (v(2.0, 16.0, 5.0), v(-0.60, 0.80, 0.10), 0.15, 0.04, 0.05, 0.0),
    // High across the chest, the head by the left shoulder.
    (v(1.5, 17.5, 5.5), v(-0.50, 0.85, 0.20), 0.20, 0.03, 0.00, 0.5),
    // Low across the thighs.
    (v(3.0, 13.0, 3.5), v(-0.90, 0.10, 0.40), 0.05, 0.00, 0.08, -0.5),
    // Angled ahead, ready.
    (v(3.0, 15.0, 6.0), v(-0.30, 0.55, 0.78), 0.25, 0.08, 0.05, 0.0),
    // The head on the ground, both hands on the end of the haft.
    (v(2.0, 12.5, 5.0), v(0.05, -0.90, 0.45), 0.00, 0.06, 0.20, 0.0),
    // Leaning on it.
    (v(1.0, 12.0, 6.0), v(0.00, -0.95, 0.30), -0.05, 0.15, 0.12, 0.5),
    // Looking over the edge.
    (v(2.0, 17.5, 7.0), v(-0.20, 0.60, 0.77), 0.15, 0.05, 0.35, 0.0),
    // Low and loose, the weight on one leg.
    (v(3.8, 13.0, 2.5), v(-0.70, 0.30, 0.60), -0.10, 0.00, 0.05, -1.0),
    // Across the chest, the head down on the left.
    (v(2.5, 17.0, 5.0), v(-0.70, -0.50, 0.50), 0.10, 0.02, 0.10, 0.0),
];
#[rustfmt::skip]
const LONG: [(V3, V3, f32, f32, f32, f32); 10] = [
    // Across the body, the point up on the left.
    (v(3.5, 15.5, 4.5), v(-0.60, 0.75, 0.25), 0.25, 0.03, 0.00, 0.0),
    // Low and ready, the point ahead.
    (v(4.0, 14.5, 3.5), v(-0.45, 0.40, 0.80), 0.35, 0.06, 0.05, -1.0),
    // Upright in front of the chest.
    (v(2.5, 15.5, 5.0), v(-0.25, 0.95, 0.15), 0.20, 0.02, 0.00, 0.0),
    // Low along the right side, the point ahead and down.
    (v(4.0, 14.0, 4.0), v(-0.30, 0.05, 0.95), 0.40, 0.05, 0.10, -1.5),
    // High, the point up and ahead.
    (v(3.0, 16.5, 5.0), v(-0.40, 0.70, 0.60), 0.30, 0.04, -0.05, 0.0),
    // The butt on the ground, the haft upright.
    (v(2.0, 12.5, 4.5), v(-0.10, 0.99, 0.10), 0.05, 0.02, 0.00, 0.5),
    // Leaning on it.
    (v(1.5, 13.0, 5.0), v(-0.20, 0.97, 0.15), -0.05, 0.12, 0.10, 0.0),
    // Looking up at the point.
    (v(2.5, 15.0, 5.0), v(-0.30, 0.90, 0.30), 0.15, 0.00, -0.25, 0.0),
    // Across the body, low and loose.
    (v(3.8, 14.0, 3.5), v(-0.75, 0.50, 0.40), 0.15, 0.00, 0.05, -0.5),
    // Upright at the side, the weight on one leg.
    (v(3.5, 13.5, 4.0), v(-0.05, 0.98, 0.20), -0.10, 0.00, 0.00, 0.0),
];

/// Carried about: one way after another, chosen by `seed`, changing every CARRIES ticks; walking (0 to 1) only the
/// ways that do for it, with the step in the arms. Each way has its own breathing and weight from foot to foot.
fn carry(class: usize, t: f32, seed: f32, walking: f32) -> Key {
    let ways = if class == SPEAR { &LONG } else { &HEAVY };
    let count = if walking > 0.3 { 5 } else { ways.len() };
    let pick = |n: f32| {
        let h = ((seed * 7919.0 + n * 104.729).sin() * 43758.545).fract().abs();
        (h * count as f32) as usize % count
    };
    let epoch = (t / CARRIES).floor();
    let key = |i: usize| {
        let (hand, blade, twist, lean, nod, slide) = ways[i];
        Key { hand, blade, twist, lean, nod, slide, drop: 0.6, feet: [-1.0, 1.0], ..Key::default() }
    };
    let (now, before) = (key(pick(epoch)), key(pick(epoch - 1.0)));
    let mut k = Key::mix(&before, &now, smooth((t - epoch * CARRIES) / CHANGES));
    let breath = (t * 0.09 + seed * 5.0).sin();
    k.hand.y += 0.3 * breath;
    k.lean += 0.015 * breath;
    k.twist += 0.04 * (t * 0.03 + seed).sin() * (1.0 - walking);
    // The step: the weapon bobs and swings a little with each foot.
    let step = (t * 0.65).sin() * walking;
    k.hand = k.hand + v(0.3 * step, 0.5 * step.abs(), 0.0);
    k.twist += 0.05 * step;
    // Now and then the other hand lets go a little and takes hold again.
    let regrip = ((t - epoch * CARRIES - 120.0) / 18.0).clamp(0.0, 1.0);
    k.slide += 1.5 * (regrip * PI).sin() * (1.0 - walking);
    k
}

/// Moves the hands of a two-handed hold, together along the haft, until both arms reach: the hand of the first
/// (in the space of the parts) and the way from it to the other.
fn fit(hand: &mut V3, to_other: V3, shoulders: [V3; 2]) {
    const REACHES: f32 = 8.6;
    for _ in 0..6 {
        let first = *hand - shoulders[0];
        if first.len() > REACHES {
            *hand = *hand - first.unit_or(v(0.0, 1.0, 0.0)) * (first.len() - REACHES);
        }
        let second = *hand + to_other - shoulders[1];
        if second.len() > REACHES {
            *hand = *hand - second.unit_or(v(0.0, 1.0, 0.0)) * (second.len() - REACHES);
        }
    }
}

/// How a weapon is held while nothing happens.
fn guard(class: usize) -> Key {
    let mut k = Key {
        hand: v(5.0, 17.0, 8.0),
        blade: v(0.1, 0.65, 0.75),
        other: v(-4.5, 17.0, 5.0),
        twist: 0.2,
        lean: 0.1,
        drop: 0.9,
        lunge: 0.0,
        feet: [-2.0, 2.5],
        leg: 0.0,
        knee: 0.0,
        ..Key::default()
    };
    match class {
        AXE => (k.hand, k.blade, k.other) = (v(5.0, 16.0, 8.0), v(-0.15, 0.85, 0.45), v(0.0, 15.0, 8.0)),
        KNIFE => (k.hand, k.blade, k.lean, k.drop) = (v(5.0, 16.0, 8.0), v(-0.2, 0.25, 1.0), 0.2, 1.4),
        SPEAR => (k.hand, k.blade, k.other, k.twist, k.feet) = (v(5.0, 17.0, 3.0), v(-0.15, 0.15, 1.0), v(0.0, 18.0, 10.0), 0.5, [-3.0, 3.5]),
        MACE => (k.hand, k.blade) = (v(6.0, 16.0, 6.0), v(0.1, 1.0, 0.2)),
        GREAT => (k.hand, k.blade, k.other, k.drop) = (v(3.0, 16.0, 8.0), v(-0.35, 0.8, 0.5), v(0.5, 15.0, 8.0), 1.3),
        SHIELD => (k.hand, k.blade, k.twist) = (v(3.0, 17.0, 8.0), v(0.0, 1.0, 0.2), -0.1),
        HANDS => (k.hand, k.blade, k.other) = (v(3.5, 22.0, 8.0), v(0.0, 0.2, 1.0), v(-3.0, 22.0, 9.0)),
        IMPROVISED => k.blade = v(0.0, 0.8, 0.6),
        BOW => (k.hand, k.blade) = (v(5.0, 14.0, 7.0), v(0.0, 1.0, 0.3)),
        _ => {}
    }
    k
}

/// Which body shape a class answers a move with.
fn shape(class: usize, m: i32) -> Shape {
    use Shape::*;
    match m {
        ELBOW => return Elbow,
        GUARD => return Guard,
        RECOIL => return Recoil,
        RIPOSTE => return Riposte,
        DODGE_BACK => return DodgeBack,
        DODGE_LEFT => return DodgeLeft,
        DODGE_RIGHT => return DodgeRight,
        HEAVE => return Heave,
        HEADBUTT => return Butt,
        _ => {}
    }
    let six = match class {
        KNIFE => [SlashRight, SlashLeft, Over, Thrust, Thrust, Over, Thrust],
        SPEAR => [SlashRight, SlashLeft, Over, Thrust, Thrust, Over, Thrust],
        SHIELD => [Bash, Bash, Over, Shove, Shove, Over, Shove],
        HANDS => [Hook, Hook, Uppercut, Straight, Shove, Kick, Knee],
        BOW => [SlashRight, SlashLeft, Over, Thrust, SlashRight, Over, LowSweep],
        AXE | MACE | GREAT => [SlashRight, SlashLeft, Over, Thrust, SlashRight, Over, LowSweep],
        _ => [SlashRight, SlashLeft, Over, Thrust, Thrust, Over, LowSweep],
    };
    six[m.clamp(0, LOW) as usize]
}

/// Wound back, the moment of contact, and where it ends up.
fn keys(class: usize, m: i32) -> [Key; 3] {
    let g = guard(class);
    let two = matches!(class, AXE | SPEAR | GREAT);
    let key = |hand: V3, blade: V3, twist: f32, lean: f32, drop: f32, lunge: f32, feet: [f32; 2]| Key {
        hand,
        blade,
        other: if class == HANDS { g.other } else { v(-6.0, 14.0, 3.0) },
        twist,
        lean,
        drop,
        lunge,
        feet,
        leg: 0.0,
        knee: 0.0,
        ..Key::default()
    };
    // High and far enough forward that your own eyes see each of them, and the arm is straight at contact.
    let mut all = match shape(class, m) {
        Shape::SlashRight => [
            key(v(8.0, 24.0, 7.0), v(0.75, 0.65, -0.1), 0.7, -0.05, 0.8, -1.0, [0.0, 0.0]),
            key(v(2.0, 23.0, 14.5), v(0.0, 0.0, 1.0), -0.3, 0.2, 1.4, 2.5, [0.0, 3.0]),
            key(v(-7.0, 20.0, 11.5), v(-1.0, -0.15, 0.4), -0.65, 0.28, 1.8, 3.0, [0.0, 3.0]),
        ],
        Shape::SlashLeft => [
            key(v(-5.0, 24.0, 9.0), v(-0.3, 0.9, -0.2), -0.6, 0.0, 0.8, -0.5, [0.0, 0.0]),
            key(v(2.0, 24.0, 15.0), v(0.0, 0.0, 1.0), 0.15, 0.2, 1.4, 2.5, [0.0, 3.0]),
            key(v(8.0, 21.5, 11.5), v(1.0, -0.15, 0.4), 0.6, 0.22, 1.6, 2.0, [0.0, 3.0]),
        ],
        Shape::Over => [
            key(v(6.5, 29.0, 6.5), v(0.1, 0.7, -0.7), 0.4, -0.2, 0.0, -1.5, [0.0, 0.0]),
            key(v(3.0, 24.0, 14.5), v(0.0, 0.0, 1.0), -0.2, 0.25, 1.6, 2.5, [0.0, 3.0]),
            key(v(2.0, 19.0, 13.0), v(0.0, -0.55, 0.85), -0.3, 0.48, 2.8, 3.0, [0.0, 3.0]),
        ],
        Shape::Thrust => [
            key(v(7.0, 23.0, 6.5), v(-0.1, 0.05, 1.0), 0.75, -0.02, 1.0, -1.5, [0.0, 0.0]),
            key(v(2.5, 23.0, 15.5), v(0.0, 0.0, 1.0), -0.45, 0.24, 2.0, 3.5, [0.0, 3.5]),
            key(v(2.5, 22.5, 15.5), v(0.0, 0.0, 1.0), -0.5, 0.26, 2.2, 3.5, [0.0, 3.5]),
        ],
        Shape::LowSweep => [
            key(v(10.0, 17.0, 4.0), v(0.9, 0.1, -0.4), 0.65, 0.2, 3.0, -0.5, [0.0, 0.0]),
            key(v(2.0, 16.0, 13.5), v(0.0, 0.0, 1.0), -0.15, 0.4, 3.5, 2.0, [0.0, 3.0]),
            key(v(-6.0, 15.0, 10.0), v(-1.0, -0.1, 0.1), -0.6, 0.4, 3.5, 2.0, [0.0, 3.0]),
        ],
        Shape::Straight => [
            key(v(5.5, 24.0, 7.0), v(0.0, 0.0, 1.0), 0.5, 0.05, 0.8, -1.0, [0.0, 0.0]),
            key(v(1.5, 25.0, 15.5), v(0.0, 0.0, 1.0), -0.55, 0.22, 1.4, 3.0, [0.0, 3.0]),
            key(v(3.0, 23.0, 12.0), v(0.0, 0.0, 1.0), -0.3, 0.16, 1.2, 2.0, [0.0, 3.0]),
        ],
        Shape::Hook => [
            key(v(8.0, 23.5, 7.5), v(0.3, 0.0, 1.0), 0.7, 0.05, 1.0, -0.5, [0.0, 0.0]),
            key(v(2.0, 24.5, 14.0), v(-1.0, 0.0, 0.3), -0.35, 0.2, 1.5, 2.5, [0.0, 2.0]),
            key(v(-5.0, 23.5, 11.0), v(-1.0, 0.0, -0.2), -0.7, 0.18, 1.4, 1.5, [0.0, 2.0]),
        ],
        Shape::Uppercut => [
            key(v(5.5, 19.0, 8.0), v(0.0, 0.7, 0.7), 0.5, 0.25, 3.0, -0.5, [0.0, 0.0]),
            key(v(2.5, 23.0, 13.5), v(0.0, 1.0, 0.2), -0.25, 0.14, 1.2, 2.0, [0.0, 2.0]),
            key(v(1.0, 28.0, 10.0), v(0.0, 1.0, -0.2), -0.45, -0.05, 0.2, 1.5, [0.0, 2.0]),
        ],
        Shape::Kick | Shape::Knee => {
            // The hips go after the foot.
            // Chamber, extension, return: the weight stays back over the standing leg, out of the way of your eyes.
            // The arms swing out low for balance, and leave the view to the foot.
            // The hips turn over into the kick and the far arm swings back against it.
            let k = |leg: f32, knee: f32, lean: f32, lunge: f32, twist: f32, swing: f32| Key {
                leg,
                knee,
                other: v(-9.0, 16.0 + swing, 2.0 - 4.0 * swing),
                ..key(v(9.0, 16.0, 2.0 + 2.0 * swing), g.blade, twist, lean, 0.8, lunge, [0.0, -g.feet[1]])
            };
            if shape(class, m) == Shape::Kick {
                // Chambered first, snapped out, and folded back before the foot comes down.
                [k(1.35, 2.2, -0.05, -1.0, 0.2, 0.0), k(1.75, 0.05, -0.35, 1.5, -0.45, 1.0), k(1.45, 1.75, -0.2, 0.5, -0.2, 0.4)]
            } else {
                [k(0.3, 1.2, 0.1, 0.0, 0.1, 0.0), k(1.75, 2.2, 0.05, 2.0, -0.2, 0.6), k(0.9, 1.6, 0.1, 0.0, -0.05, 0.2)]
            }
        }
        // Across the body with the forearm folded.
        Shape::Elbow => [
            key(v(8.0, 23.0, 3.0), v(0.0, 0.0, 1.0), 0.6, 0.05, 1.0, 0.0, [0.0, 0.0]),
            key(v(-2.0, 24.0, 7.0), v(-1.0, 0.0, 0.3), -0.45, 0.22, 1.6, 3.0, [0.0, 2.0]),
            key(v(-5.0, 23.0, 5.0), v(-1.0, 0.0, -0.3), -0.7, 0.2, 1.4, 2.0, [0.0, 2.0]),
        ],
        Shape::Shove => [
            key(v(4.5, 21.0, 4.0), v(0.0, 1.0, 0.2), 0.2, -0.1, 1.0, -2.0, [0.0, 0.0]),
            key(v(3.0, 23.0, 13.0), v(0.0, 0.6, 0.8), -0.15, 0.3, 1.8, 3.5, [0.0, 3.5]),
            key(v(3.0, 22.0, 12.0), v(0.0, 0.6, 0.8), -0.1, 0.28, 1.6, 3.0, [0.0, 3.5]),
        ],
        // The weapon across the face of whoever comes, the point over to the other side.
        Shape::Guard => {
            // Below the eyes, so the other's arm is still seen over it.
            let mut k = key(v(6.5, 19.5, 11.0), v(-0.9, 0.3, 0.2), 0.15, 0.08, 1.6, -0.5, [0.0, 0.0]);
            k.other = if class == HANDS { v(-2.5, 25.0, 9.0) } else { v(-5.0, 17.0, 8.0) };
            if class == HANDS {
                (k.hand, k.blade) = (v(2.5, 25.0, 9.0), v(0.0, 1.0, 0.3));
            }
            [k; 3]
        }
        // Thrown back off the other's steel: the arm flies out and the weight goes to the back foot.
        Shape::Recoil => {
            let mut k = key(v(11.0, 26.0, 2.0), v(0.5, 0.6, -0.6), 0.55, -0.3, 1.4, -3.0, [-2.0, 0.0]);
            k.other = v(-10.0, 20.0, 1.0);
            [k; 3]
        }
        // From the parry straight in under their arm with the whole body behind it.
        Shape::Riposte => [
            key(v(8.0, 20.0, 4.0), v(-0.2, 0.2, 1.0), 0.9, 0.05, 2.4, -1.5, [0.0, 0.0]),
            key(v(1.5, 22.0, 16.0), v(0.0, 0.0, 1.0), -0.6, 0.35, 3.0, 4.5, [0.0, 4.5]),
            key(v(1.0, 22.0, 16.0), v(0.0, 0.1, 1.0), -0.65, 0.36, 3.0, 4.5, [0.0, 4.5]),
        ],
        Shape::DodgeBack | Shape::DodgeLeft | Shape::DodgeRight => {
            let (twist, lean, drop, lunge, feet) = match shape(class, m) {
                Shape::DodgeBack => (0.1, -0.3, 2.0, -4.0, [-4.0, -1.0]),
                Shape::DodgeLeft => (-0.6, 0.25, 3.0, 0.0, [1.0, -3.0]),
                _ => (0.7, 0.25, 3.0, 0.0, [-3.0, 1.0]),
            };
            let k = Key { twist, lean, drop, lunge, feet, ..g };
            [Key { feet: [feet[0] - g.feet[0], feet[1] - g.feet[1]], ..k }; 3]
        }
        // The chin goes back, then the forehead goes in with the trunk behind it; the hands pull them onto it.
        Shape::Butt => {
            let k = |lean: f32, nod: f32, lunge: f32, ahead: f32| Key {
                nod,
                other: v(-4.0, 21.0, ahead),
                ..key(v(4.0, 21.0, ahead), v(0.0, 0.0, 1.0), 0.0, lean, 1.0, lunge, [0.0, 2.0])
            };
            [k(-0.35, -0.35, -1.0, 9.0), k(0.55, 0.4, 3.5, 7.0), k(0.35, 0.25, 2.0, 7.0)]
        }
        // Written in Plan::new, where it is known how far the handle is.
        Shape::Heave => [g; 3],
        Shape::Bash => [
            key(v(8.0, 22.0, 7.0), v(0.3, 1.0, 0.0), 0.6, 0.0, 1.0, -1.0, [0.0, 0.0]),
            key(v(1.0, 23.0, 12.0), v(0.0, 0.4, 1.0), -0.35, 0.25, 1.5, 3.0, [0.0, 3.0]),
            key(v(-4.0, 21.0, 9.0), v(-0.6, 0.5, 0.6), -0.55, 0.22, 1.5, 2.0, [0.0, 3.0]),
        ],
    };
    let thrusts = shape(class, m) == Shape::Thrust;
    for (i, k) in all.iter_mut().enumerate() {
        // Feet are written as steps from the stance: what does not step stays where it stands.
        k.feet = [g.feet[0] + k.feet[0], g.feet[1] + k.feet[1]];
        match class {
            // Short and close to the body.
            KNIFE if !thrusts => k.hand = k.hand + (g.hand - k.hand) * 0.3,
            // Heavy: the whole body goes into it, and on past the mark.
            GREAT | MACE => {
                k.twist *= 1.25;
                k.lean *= 1.2;
                k.drop *= 1.25;
            }
            _ => {}
        }
        if m == JUMP && i > 0 {
            k.lean += 0.12;
        }
        if m == RUN {
            k.lunge += [0.0, 1.5, 1.5][i];
        }
    }
    // Flung and dodging arms keep where they were put.
    if two && !matches!(shape(class, m), Shape::Recoil) {
        for k in all.iter_mut() {
            k.other = k.hand - k.blade.unit_or(v(0.0, 0.0, 1.0)) * if class == SPEAR { -8.0 } else { 3.0 } + v(-1.0, 0.0, 0.0);
        }
    }
    all
}

/// Lengths of the four phases in ticks for a weapon of this attack speed.
fn lengths(speed: f32, clumsy: f32, charge: f32) -> [f32; 4] {
    let speed = if speed.is_finite() { speed.max(0.1) } else { 4.0 };
    let total = (20.0 / speed).clamp(10.0, 32.0) * (1.0 + 0.5 * clumsy);
    let wind = (total * 0.36).max(5.0);
    let strike = (total * 0.28).max(4.0);
    let follow = total * 0.13;
    let rest = (total - wind - strike - follow).max(6.0) * (1.0 + 0.6 * charge);
    [wind, strike, follow, rest]
}

/// One move as it is meant for this moment's aim.
struct Plan {
    class: usize,
    keys: [Key; 3],
    guard: Key,
    lengths: [f32; 4],
    heaves: bool,
}

/// Where the eyes are, as the keys count.
const EYE: V3 = v(0.0, 27.6, 1.0);
/// The middle of the shoulders, around which the look tips the whole swing.
const NECK: V3 = v(0.0, 22.0, 0.0);

impl Plan {
    fn new(class: usize, m: i32, speed: f32, clumsy: f32, charge: f32, pitch: f32, dist: f32, seed: f32) -> Plan {
        let g = guard(class);
        let mut keys = keys(class, m);
        if shape(class, m) == Shape::Heave {
            // The hand goes to the handle, as far as the arm gets, and comes back with it; the weight goes back.
            let way = v(0.0, -pitch.sin(), pitch.cos());
            let mark = EYE + way * dist.min(20.0);
            let low = pitch.max(0.0);
            let hold = Key { hand: mark, blade: way, other: mark + v(-4.0, -1.0, -1.0), twist: -0.2, lean: 0.15 + 0.3 * low, drop: 1.2 + 3.0 * low, lunge: 2.5, feet: [g.feet[0], g.feet[1] + 2.0], ..g };
            let out = Key { hand: mark + v(3.0, 2.0, -7.0), other: mark + v(-4.0, -3.0, -3.0), twist: 0.5, lean: -0.3 + 0.3 * low, lunge: -2.5, drop: hold.drop + 1.8, ..hold };
            // The speed is the ticks the haul takes.
            return Plan { class, keys: [hold, hold, out], guard: g, lengths: [6.0, speed.clamp(8.0, 200.0), 5.0, 7.0], heaves: true };
        }
        // What is no blow is aimed at nothing and takes its own time, whatever is held.
        let posed = match shape(class, m) {
            Shape::Guard => Some([3.0, 0.5, 0.5, 4.0]),
            Shape::Recoil => Some([2.0, 5.0, 2.0, 7.0 * (1.0 + 0.8 * charge)]),
            Shape::DodgeBack | Shape::DodgeLeft | Shape::DodgeRight => Some([2.0, 3.0, 1.0, 5.0]),
            _ => None,
        };
        if let Some(lengths) = posed {
            return Plan { class, keys, guard: g, lengths, heaves: false };
        }
        // No two blows are quite the same, and a bad hand makes them wide.
        let wobble = |n: f32| v((seed * 37.0 + n).sin(), (seed * 71.0 + n).sin(), (seed * 53.0 + n).sin()) * (0.7 + 2.0 * clumsy);
        for (i, k) in keys.iter_mut().enumerate() {
            if i != 1 {
                // A charged or clumsy blow goes further back and further past.
                let more = 0.25 * clumsy + if i == 0 { 0.35 * charge } else { 0.15 * charge };
                k.hand = k.hand + (k.hand - g.hand) * more + wobble(i as f32);
                k.twist *= 1.0 + more;
                k.lean += if i == 0 { -0.1 * charge } else { 0.12 * charge };
            }
            let tip = about(v(1.0, 0.0, 0.0), pitch * if i == 1 { 1.0 } else { 0.7 });
            k.hand = NECK + tip.turn(k.hand - NECK);
            k.other = NECK + tip.turn(k.other - NECK);
            k.blade = tip.turn(k.blade);
        }
        // The blade goes through what is looked at, as far as the arm gets there.
        let mark = EYE + v(0.0, -pitch.sin(), pitch.cos()) * dist + wobble(9.0) * (2.0 * clumsy);
        let hit = &mut keys[1];
        let shape = shape(class, m);
        if shape == Shape::Kick {
            let to = mark - v(2.0, 12.0, 0.0);
            // To the belly at the least, or the foot is under your own chin and inside the other's legs.
            hit.leg = (to.z.max(1.0).atan2(-to.y) + 0.3).clamp(1.7, 2.2);
        } else {
            let way = mark - hit.hand;
            hit.hand = hit.hand + way.unit_or(v(0.0, 0.0, 1.0)) * (way.len() - blade(class)).clamp(-3.0, 4.0);
            // A shield and a shove keep their face to the front.
            if !matches!(shape, Shape::Shove | Shape::Bash | Shape::Hook | Shape::Uppercut | Shape::Elbow | Shape::Butt) {
                hit.blade = (mark - hit.hand).unit_or(v(0.0, 0.0, 1.0));
                // The fist does not end up quite where it was sent: aim again from where it is.
                for i in 0..4 {
                    let mut out = [0.0; STRIKE_OUT];
                    pose(class, m, hit, 1.0, &mut out);
                    let grip = v(-out[41], 24.0 - out[42], -out[43]);
                    let way = mark - grip;
                    // The last look only points the blade.
                    if i < 3 {
                        hit.hand = hit.hand + way.unit_or(v(0.0, 0.0, 1.0)) * (way.len() - blade(class)).clamp(-2.0, 2.0);
                    }
                    hit.blade = way.unit_or(v(0.0, 0.0, 1.0));
                }
                if matches!(shape, Shape::Thrust | Shape::Riposte) {
                    keys[2].blade = keys[1].blade;
                    keys[2].hand = keys[1].hand + keys[1].blade * 0.7;
                    keys[0].blade = turned(keys[0].blade, keys[1].blade, 0.8);
                }
            }
        }
        // A leg is not as quick as a fist.
        let slow = if matches!(shape, Shape::Kick | Shape::Knee) { 1.6 } else { 1.0 };
        // An answer to a parry comes quicker than any blow of your own.
        let slow = if shape == Shape::Riposte { 0.75 } else { slow };
        Plan { class, keys, guard: g, lengths: lengths(speed, clumsy, charge).map(|t| t * slow), heaves: false }
    }

    /// The body `t` ticks after the move began, starting at `from`.
    fn at(&self, from: &Key, t: f32) -> Key {
        let [w, s, f, r] = self.lengths;
        let [wound, hit, past] = &self.keys;
        // It gives a little with each tug and comes free at the end.
        if self.heaves && t >= w && t < w + s + f {
            // The hands stay near the handle until it comes free; it is the weight that goes back.
            let held = |a: V3, b: V3| a + (b - a) * 0.2;
            let tug = Key { hand: held(wound.hand, past.hand), other: held(wound.other, past.other), ..*past };
            let part = |u: f32| Key::mix(wound, &tug, u);
            return if t < w + s {
                let u = (t - w) / s;
                part(0.3 * u + 0.8 * (u * TUGS * PI).sin().abs() * (1.0 - 0.4 * u))
            } else {
                Key::mix(&part(0.3), past, smooth((t - w - s) / f))
            };
        }
        if t < w {
            Key::mix(from, wound, smooth(t / w))
        } else if t < w + s {
            Key::through(wound, hit, past, smooth((t - w) / s))
        } else if t < w + s + f {
            let u = (t - w - s) / f;
            let mut k = *past;
            let on = (PI * u).sin() * 0.1;
            k.hand = k.hand + (past.hand - hit.hand) * on;
            k.twist += (past.twist - hit.twist) * on;
            k
        } else {
            Key::mix(past, &self.guard, smooth((t - w - s - f) / r))
        }
    }
}

/// Everything about one blow at one moment. Input: class, move (below 0 for the stance), attack speed, how clumsy,
/// pitch of the look in radians (down is positive), distance of the mark from the eyes, 1 for the right hand or -1,
/// seed, charge, ticks since the start, ticks at which it was stopped or -1, the move before or -1 and how far that
/// one had got. None for what is not a number or no class.
pub fn strike(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let input: &[f32; STRIKE_IN] = input.get(..STRIKE_IN)?.try_into().ok()?;
    let out = out.get_mut(..STRIKE_OUT)?;
    if !input.iter().all(|x| x.is_finite()) {
        return None;
    }
    let [class, m, speed, clumsy, pitch, dist, side, seed, charge, t, stop, before, was] = *input;
    let (class, m, clumsy, charge) = (class as usize, m as i32, clumsy.clamp(0.0, 1.0), charge.clamp(0.0, 1.0));
    if class >= CLASSES {
        return None;
    }
    let pitch = pitch.clamp(-FRAC_PI_2, FRAC_PI_2);
    if m >= AIM {
        let key = hold::key(class, m, clumsy, charge, t, dist, was, before as i32, stop, seed)?;
        pose(class, m, &key, if side < 0.0 { -1.0 } else { 1.0 }, out);
        out[47..51].fill(0.0);
        return Some(STRIKE_OUT);
    }
    let plan = Plan::new(class, if m >= ELBOW { m.min(HEADBUTT) } else { m.clamp(0, LOW) }, speed, clumsy, charge, pitch, dist.clamp(4.0, 90.0), seed);
    let mut key = if m == CARRY {
        carry(plan.class, t, seed, charge)
    } else if m == SHEATHE {
        let mut sheath = plan.guard;
        let back = matches!(class, AXE | SPEAR | GREAT | MACE);
        sheath.hand = if back { v(5.0, 25.0, -5.0) } else { v(-4.0, 13.0, 1.0) };
        sheath.blade = if back { v(-0.3, -0.8, -0.3) } else { v(-0.2, -0.6, -0.8) };
        sheath.twist = if back { 0.45 } else { -0.45 };
        let [w, s, f, r] = plan.lengths;
        Key::mix(&plan.guard, &sheath, smooth(t / ((w + s + f + r) * 0.6)))
    } else if m < 0 {
        let mut g = plan.guard;
        // Weight goes from foot to foot, and the point is never quite still.
        let breath = (t * 0.09).sin();
        g.hand.y += 0.35 * breath;
        g.other.y += 0.3 * (t * 0.09 - 0.6).sin();
        g.drop += 0.2 * (t * 0.05).sin();
        g
    } else if m == DRAW {
        // Out from the hip, or over the shoulder for what is long.
        let mut sheath = plan.guard;
        let back = matches!(class, AXE | SPEAR | GREAT | MACE);
        sheath.hand = if back { v(5.0, 25.0, -5.0) } else { v(-4.0, 13.0, 1.0) };
        sheath.blade = if back { v(-0.3, -0.8, -0.3) } else { v(-0.2, -0.6, -0.8) };
        sheath.twist = if back { 0.45 } else { -0.45 };
        let [w, s, f, r] = plan.lengths;
        Key::mix(&sheath, &plan.guard, smooth(t / ((w + s + f + r) * 0.6)))
    } else {
        let from = if before >= 0.0 {
            let last = Plan::new(class, before as i32, speed, clumsy, 0.0, pitch, dist, seed);
            last.at(&last.guard, was)
        } else {
            plan.guard
        };
        match stop >= 0.0 && t > stop {
            // Stopped by a wall or the like: back from there.
            true => Key::mix(&plan.at(&from, stop), &plan.guard, smooth((t - stop) / plan.lengths[3])),
            false => plan.at(&from, t),
        }
    };
    key.lean = key.lean.clamp(-0.4, 0.7);
    pose(plan.class, m, &key, if side < 0.0 { -1.0 } else { 1.0 }, out);
    out[47..51].copy_from_slice(&plan.lengths);
    Some(STRIKE_OUT)
}

/// What a blade can stay in.
const BONE: i32 = 1;
const SHIELD_WOOD: i32 = 2;
const WOOD: i32 = 3;

/// Whether an edge or point stays in what it met, and then how far in, in blocks. Input: what it met (flesh, bone,
/// shield, wood), 1 for a stab, 1 for an axe's head, how deep it met (-1 to 1), the sharpness level, the share of its
/// wear, the charge and a roll of 0 to 1.
pub fn stick(input: &[f32]) -> Option<f32> {
    let [met, stabs, axe, deep, sharp, wear, charge, roll]: [f32; 8] = input.get(..8)?.try_into().ok()?;
    if !input.iter().all(|x| x.is_finite()) {
        return None;
    }
    let (met, stabs, deep, charge) = (met as i32, stabs > 0.5, deep.clamp(0.0, 1.0), charge.clamp(0.0, 1.0));
    // A dull edge drags and stays; a keen one slides out again.
    let dull = (1.0 - 0.1 * sharp + 0.5 * wear).clamp(0.4, 1.5);
    let head = if axe > 0.5 { 1.4 } else { 1.0 };
    let heavy = ((charge - 0.35) / 0.65).max(0.0);
    let chance = match met {
        SHIELD_WOOD => 0.45 * heavy * head,
        WOOD if deep > 0.3 => (0.12 + 0.4 * charge) * head,
        WOOD => 0.0,
        // A light cut hardly ever.
        _ if stabs => 0.4 * (deep - 0.6).max(0.0) + 0.35 * charge * deep,
        BONE => 0.4 * heavy * deep * head + 0.004,
        _ => 0.004,
    };
    (roll < chance * dull).then(|| 0.1 + 0.16 * deep + 0.08 * charge)
}

/// From the model's right-up-ahead keys to the space of its parts.
fn model(p: V3) -> V3 {
    v(-p.x, 24.0 - p.y, -p.z)
}

/// A turn as Minecraft makes one of a part: around x, then y, then z.
fn part(rot: V3) -> Quat {
    about(v(0.0, 0.0, 1.0), rot.z) * about(v(0.0, 1.0, 0.0), rot.y) * about(v(1.0, 0.0, 0.0), rot.x)
}

/// Where the left palm is in its arm, against the shoulder.
const PALM: V3 = v(1.0, 10.0, -2.0);

/// The direction an item in a right arm points, as Minecraft holds it, against the arm.
const HELD: V3 = v(0.0, 0.1736, -0.9848);

fn pose(class: usize, m: i32, k: &Key, side: f32, out: &mut [f32]) {
    out.fill(0.0);
    let trunk = about(v(0.0, 1.0, 0.0), k.twist) * about(v(1.0, 0.0, 0.0), k.lean);
    let hip = v(0.0, 12.0, 0.0);
    let moved = |p: V3| hip + trunk.turn(p - hip) + v(0.0, k.drop, -k.lunge);
    let put = |out: &mut [f32], at: usize, p: V3| out[at..at + 3].copy_from_slice(&p.array());
    put(out, 0, moved(V3::default()) + v(-k.head.x, -k.head.y, -k.head.z));
    put(out, 3, moved(V3::default()));
    put(out, 6, v(k.lean, k.twist, 0.0));
    out[51] = k.nod;

    // Arms: the right one holds. A weapon that takes both hands has the other hand on its haft wherever the first one
    // takes it, as far as both arms reach.
    let both = grips(class, m).then(|| haft(class).unwrap_or(0.0) + k.slide);
    let mut first = model(k.hand);
    if let Some(along) = both {
        let way = model(k.hand + k.blade.unit_or(v(0.0, 0.0, 1.0))) - model(k.hand);
        fit(&mut first, way * along, [moved(v(-5.0, 2.0, k.back)), moved(v(5.0, 2.0, k.back))]);
    }
    let mut haft_at = None;
    for (i, hand) in [k.hand, k.other].into_iter().enumerate() {
        let s = if i == 0 { 1.0 } else { -1.0 };
        let shoulder = moved(v(-5.0 * s, 2.0, k.back));
        // Tied, hand and elbow go with the trunk, or a bend or a sway would put the arm into it.
        let tied = m == hold::TIED;
        let to = match (i, haft_at) {
            (1, Some(at)) => at,
            (0, _) if both.is_some() => first,
            _ if tied => moved(model(hand)),
            _ => model(hand),
        } - shoulder;
        let mut pole = k.pole[i];
        if tied {
            let p = trunk.turn(v(-pole.x * s, -pole.y, -pole.z));
            pole = v(-p.x * s, -p.y, -p.z);
        }
        let solve = |to: V3| if pole.len() < 0.1 { work_reach(to, s) } else { reach_with(to, s, [-pole.x, -pole.y, -pole.z]) };
        let mut to = to;
        let mut turned = solve(to);
        if let (1, Some(at)) = (i, haft_at) {
            // The palm, not the end of the arm, goes round the haft.
            for _ in 0..3 {
                let [x, y, z, elbow] = turned;
                let joint = v(0.0, 4.0, 0.0);
                let palm = shoulder + part(v(x, y, z)).turn(joint + about(v(1.0, 0.0, 0.0), -elbow).turn(PALM - joint));
                to = to + (at - palm);
                turned = solve(to);
            }
        }
        let [x, y, z, elbow] = turned;
        let at = 9 + i * 7;
        put(out, at, shoulder);
        put(out, at + 3, v(x, y, z));
        out[at + 6] = elbow;
        if i == 0 {
            let arm = part(v(x, y, z));
            let fore = about(v(1.0, 0.0, 0.0), -elbow);
            let joint = v(0.0, 4.0, 0.0);
            let grip = shoulder + arm.turn(joint + fore.turn(v(-1.0, 10.0, -2.0) - joint));
            let want = model(k.hand + k.blade.unit_or(v(0.0, 0.0, 1.0))) - model(k.hand);
            let local = (arm * fore).conj().turn(want);
            let cos = HELD.dot(local).clamp(-1.0, 1.0);
            // Turned a little about its own length, or from behind the eye only the thin edge is seen.
            let mut wrist = about(local.unit_or(HELD), 0.7) * about(HELD.cross(local).unit_or(v(1.0, 0.0, 0.0)), cos.acos());
            // Where that still leaves the edge to the eye mid-swing, the flat turns towards it, as much as it must.
            let along = want.unit_or(HELD);
            let across = |p: V3| (p - along * p.dot(along)).unit_or(v(1.0, 0.0, 0.0));
            let seen = across(model(EYE) - (grip + along * (blade(class) * 0.5)));
            let flat = across((arm * fore * wrist).turn(v(1.0, 0.0, 0.0)));
            let turn = along.dot(seen.cross(flat)).atan2(seen.dot(flat));
            // The angle from the eye at which the flat is left: the same from either side, so it never flips over.
            let goal = 0.7f32;
            let short = (goal - turn + PI).rem_euclid(2.0 * PI) - PI;
            let much = smooth((0.6 - turn.cos().abs()) / 0.35);
            wrist = about((arm * fore).conj().turn(along), short * much) * wrist;
            put(out, 37, wrist.v);
            out[40] = wrist.w;
            put(out, 41, grip);
            put(out, 44, grip + want * blade(class));
            haft_at = both.map(|along| grip + want.unit_or(HELD) * along);
        }
    }
    // Legs: the hips sink with bent knees, and each foot keeps to its place.
    let (hips, knee) = stand(k.drop);
    for i in 0..2 {
        let s = if i == 0 { 1.0 } else { -1.0 };
        let at = 23 + i * 7;
        // Kneeling, the thighs stand under the hips and the shins lie back on the floor.
        // The hips go with the weight and the feet stay.
        let pivot = v(-1.9 * s, 12.0 + k.drop, -k.lunge);
        let mut rot = v(hips - ((k.feet[i] - k.lunge) / 12.0).clamp(-0.9, 0.9).asin(), 0.0, 0.07 * s);
        let mut bent = knee;
        rot = rot * (1.0 - k.kneel);
        rot.z += k.spread * s;
        bent += (FRAC_PI_2 - bent) * k.kneel;
        if i == 0 && k.leg > 0.02 {
            rot = v(-k.leg, 0.0, 0.0);
            bent = k.knee;
        }
        put(out, at, pivot);
        put(out, at + 3, rot);
        out[at + 6] = bent;
        if i == 0 {
            let joint = v(0.0, 6.0, 0.0);
            let at = |y: f32| pivot + part(rot).turn(joint + about(v(1.0, 0.0, 0.0), bent).turn(v(0.0, y, 0.0) - joint));
            // A kick lands with the foot, a knee with the knee.
            let shape = (m >= 0 && m != DRAW && m < AIM).then(|| shape(class, m));
            if shape == Some(Shape::Kick) {
                put(out, 41, at(8.0));
                put(out, 44, at(12.0) + v(0.0, 0.0, -2.0));
            } else if shape == Some(Shape::Knee) {
                let knee = pivot + part(rot).turn(joint);
                put(out, 41, knee);
                put(out, 44, knee + v(0.0, 0.0, -3.0));
            } else if shape == Some(Shape::Butt) {
                let face = V3::from(&out[0..3]) + trunk.turn(v(0.0, -4.0, -3.0));
                put(out, 41, face);
                put(out, 44, face + v(0.0, 0.0, -2.0));
            } else if shape == Some(Shape::Elbow) {
                let arm = part(v(out[12], out[13], out[14]));
                let elbow = v(out[9], out[10], out[11]) + arm.turn(v(-1.0, 4.0, 0.0));
                put(out, 41, elbow);
                put(out, 44, elbow + v(0.0, 0.0, -3.0));
            }
        }
    }
    if side < 0.0 {
        mirror(out);
    }
}

/// The same blow with the other hand and foot.
fn mirror(out: &mut [f32]) {
    for at in [0, 3, 41, 44] {
        out[at] = -out[at];
    }
    out[7] = -out[7];
    out[8] = -out[8];
    for limb in [9, 23] {
        for i in 0..7 {
            out.swap(limb + i, limb + 7 + i);
        }
        for half in [limb, limb + 7] {
            for i in [0, 4, 5] {
                out[half + i] = -out[half + i];
            }
        }
    }
    out[38] = -out[38];
    out[39] = -out[39];
}

#[cfg(test)]
mod tests {
    use super::*;

    fn input(class: usize, m: i32, t: f32) -> [f32; STRIKE_IN] {
        [class as f32, m as f32, 1.6, 0.0, 0.1, 40.0, 1.0, 0.3, 0.0, t, -1.0, -1.0, 0.0]
    }

    fn run(input: &[f32; STRIKE_IN]) -> [f32; STRIKE_OUT] {
        let mut out = [0.0; STRIKE_OUT];
        assert_eq!(strike(input, &mut out), Some(STRIKE_OUT));
        out
    }

    fn at(out: &[f32], i: usize) -> V3 {
        V3::from(&out[i..i + 3])
    }

    /// The left palm, as Minecraft turns the arm.
    fn left_hand(out: &[f32]) -> V3 {
        let joint = v(0.0, 4.0, 0.0);
        at(out, 16) + part(at(out, 19)).turn(joint + about(v(1.0, 0.0, 0.0), -out[22]).turn(PALM - joint))
    }

    /// How far the left hand is from the haft's line, and where along it from the grip.
    fn off_haft(out: &[f32]) -> (f32, f32) {
        let (grip, way) = (at(out, 41), (at(out, 44) - at(out, 41)).unit_or(v(0.0, 0.0, 1.0)));
        let rel = left_hand(out) - grip;
        let along = rel.dot(way);
        ((rel - way * along).len(), along)
    }

    #[test]
    fn both_hands_stay_on_the_haft_through_every_move_and_carry() {
        for class in [AXE, SPEAR, GREAT] {
            let mut moves = vec![CARRY, -1, GUARD, RIPOSTE, DODGE_BACK, DODGE_LEFT, DODGE_RIGHT];
            moves.extend(0..=LOW);
            for m in moves {
                for seed in [0.1f32, 0.5, 0.9] {
                    for walk in [0.0f32, 1.0] {
                        let mut t = 0.0;
                        while t < if m < 0 { 800.0 } else { 40.0 } {
                            let mut i = input(class, m, t);
                            i[7] = seed;
                            i[8] = if m == CARRY { walk } else { 0.0 };
                            let out = run(&i);
                            let (off, along) = off_haft(&out);
                            assert!(off < 1.0, "class {class} move {m} seed {seed} at {t}: {off} px off the haft");
                            let want = haft(class).unwrap();
                            assert!((along - want).abs() < 3.5, "class {class} move {m} at {t}: at {along} along, not {want}");
                            t += if m < 0 { 7.0 } else { 0.5 };
                        }
                    }
                }
            }
        }
    }

    #[test]
    fn hands_tied_in_front_are_before_the_belly_and_bound_feet_stand_together() {
        let tied = |act: f32| {
            let mut i = input(7, hold::TIED, 30.0);
            (i[11], i[12]) = (act, 0.0);
            run(&i)
        };
        // Hands: the grip of the right, and the left palm; z is backwards in the model.
        let (behind, front) = (tied(0.0), tied(1.0));
        assert!(at(&behind, 41).z > 0.0 && left_hand(&behind).z > 0.0, "tied behind, hands in front");
        assert!(at(&front, 41).z < -2.0 && left_hand(&front).z < -2.0, "tied in front, hands behind: {:?} {:?}", at(&front, 41), left_hand(&front));
        let apart = |o: &[f32; STRIKE_OUT]| (at(o, 23) - at(o, 30)).len();
        assert!(apart(&tied(2.0)) <= apart(&tied(0.0)) + 0.01);
    }

    #[test]
    fn a_carry_changes_now_and_then_and_never_jumps() {
        for class in [AXE, SPEAR] {
            let mut last: Option<[f32; STRIKE_OUT]> = None;
            let mut seen = std::collections::HashSet::new();
            let mut t = 0.0;
            while t < 6000.0 {
                let mut i = input(class, CARRY, t);
                i[8] = 0.0;
                let out = run(&i);
                seen.insert((at(&out, 44) - at(&out, 41)).array().map(|x| (x * 2.0).round() as i32));
                if let Some(before) = last {
                    for (now, then, what) in [(at(&out, 41), at(&before, 41), "grip"), (left_hand(&out), left_hand(&before), "other hand")] {
                        let moved = (now - then).len();
                        assert!(moved < 1.5, "class {class} at {t}: the {what} moves {moved} px in a tick");
                    }
                }
                last = Some(out);
                t += 1.0;
            }
            assert!(seen.len() >= 10, "class {class}: only {} ways", seen.len());
        }
    }

    #[test]
    fn a_light_cut_hardly_sticks_and_a_heavy_one_into_bone_often() {
        let often = |met: f32, stabs: f32, charge: f32| (0..1000).filter(|&i| stick(&[met, stabs, 0.0, 1.0, 0.0, 0.0, charge, i as f32 / 1000.0]).is_some()).count();
        assert!(often(0.0, 0.0, 0.0) < 10 && often(1.0, 0.0, 0.0) < 10);
        assert!(often(1.0, 0.0, 1.0) > 300 && often(0.0, 1.0, 1.0) > 300 && often(0.0, 1.0, 0.0) < 250);
        assert!(often(2.0, 0.0, 0.0) == 0 && often(2.0, 0.0, 1.0) > 300 && often(3.0, 0.0, 1.0) > 300);
        assert_eq!(stick(&[0.0, f32::NAN, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0]), None);
    }

    #[test]
    fn every_class_and_move_is_finite_in_every_condition() {
        for class in 0..CLASSES {
            for m in -1..=HEAVE {
                for (clumsy, charge, pitch, side) in [(0.0, 0.0, 0.0, 1.0), (1.0, 1.0, 1.5, -1.0), (0.5, 0.0, -1.5, 1.0)] {
                    for t in 0..80 {
                        let mut i = input(class, m, t as f32 * 0.7);
                        (i[3], i[8], i[4], i[6]) = (clumsy, charge, pitch, side);
                        assert!(run(&i).iter().all(|x| x.is_finite()), "{class} {m} {t}");
                    }
                }
            }
        }
        let mut bad = input(0, 0, 0.0);
        bad[9] = f32::NAN;
        assert_eq!(strike(&bad, &mut [0.0; STRIKE_OUT]), None);
    }

    #[test]
    fn hands_never_jump_outside_the_strike_and_the_same_gives_the_same() {
        // A frame at 60 per second is a third of a tick.
        for class in 0..CLASSES {
            for m in 0..=LOW {
                let [w, s, f, r] = [47, 48, 49, 50].map(|i| run(&input(class, m, 0.0))[i]);
                let mut last: Option<V3> = None;
                let mut t = 0.0;
                while t < w + s + f + r {
                    let out = run(&input(class, m, t));
                    assert_eq!(out, run(&input(class, m, t)));
                    let grip = at(&out, 41);
                    let kicks = matches!(shape(class, m), Shape::Kick | Shape::Knee);
                    if let Some(last) = last.filter(|_| !kicks && !(t > w && t < w + s + 1.0 / 3.0)) {
                        assert!((grip - last).len() <= 3.0, "class {class} move {m} at {t} of {w} {s} {f} {r}: {}", (grip - last).len());
                    }
                    last = Some(grip);
                    t += 1.0 / 3.0;
                }
            }
        }
    }

    #[test]
    fn a_combo_goes_on_from_where_the_last_blow_was() {
        for class in 0..CLASSES {
            let [w, s, f] = [47, 48, 49].map(|i| run(&input(class, RIGHT, 0.0))[i]);
            for later in [0.0, 3.0] {
                let was = w + s + f + later;
                let end = run(&input(class, RIGHT, was));
                let mut next = input(class, LEFT, 0.0);
                (next[11], next[12]) = (RIGHT as f32, was);
                let start = run(&next);
                assert!(at(&end, 41).array().iter().zip(at(&start, 41).array()).all(|(a, b)| (a - b).abs() < 0.05), "{class}");
            }
        }
    }

    #[test]
    fn the_blade_is_fast_and_passes_through_the_mark() {
        for class in 0..CLASSES {
            for m in [RIGHT, LEFT, OVER, THRUST] {
                let [w, s] = [47, 48].map(|i| run(&input(class, m, 0.0))[i]);
                let tip = |t: f32| at(&run(&input(class, m, t)), 44);
                let mut fastest = 0.0f32;
                let mut nearest = f32::MAX;
                // A knife is used from closer by.
                let far = if class == KNIFE { 18.0 } else { 24.0 };
                let mark = model(EYE + v(0.0, -(0.1f32.sin()), 0.1f32.cos()) * far);
                for i in 0..48 {
                    let (a, b) = (w + s * i as f32 / 48.0, w + s * (i + 1) as f32 / 48.0);
                    // Pixels per tick into blocks per second.
                    fastest = fastest.max((tip(b) - tip(a)).len() / (b - a) * 20.0 * 0.9375 / 16.0);
                    let mut aimed = input(class, m, b);
                    aimed[5] = far;
                    let out = run(&aimed);
                    let (from, to) = (at(&out, 41), at(&out, 44));
                    let along = ((mark - from).dot(to - from) / (to - from).dot(to - from)).clamp(0.0, 1.0);
                    nearest = nearest.min((from + (to - from) * along - mark).len());
                }
                assert!((2.0..70.0).contains(&fastest), "class {class} move {m}: {fastest} m/s");
                let reaches = blade(class) >= 8.0;
                assert!(!reaches || nearest < 2.5, "class {class} move {m} misses its mark by {nearest}");
            }
        }
    }

    #[test]
    fn a_slow_weapon_takes_longer_and_the_left_hand_mirrors() {
        let time = |speed: f32| lengths(speed, 0.0, 0.0).iter().sum::<f32>();
        assert!(time(0.9) > time(1.6) && time(1.6) > time(3.0));
        let mut left = input(0, RIGHT, 4.0);
        left[6] = -1.0;
        let (a, b) = (run(&input(0, RIGHT, 4.0)), run(&left));
        assert!((a[41] + b[41]).abs() < 1e-4 && (a[42] - b[42]).abs() < 1e-4);
    }
}
