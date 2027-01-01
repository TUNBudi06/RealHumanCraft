//! Postures that last: aiming a throw, two bodies that have hold of each other, kneeling, tied, and finishers. Each
//! one is a `Key` of strike.rs made from the time, so the same numbers draw it for everyone.
//!
//! Who stands where against whom is fixed here and in Grapple.java: whoever is locked from behind stands 4 pixels
//! ahead and 2.5 to the left of who holds, face the same way; whoever is held by the collar stands 14 ahead, facing back.
//! Wrestling, one lies on their back (posed as if upright, the renderer lays the body down) and the other kneels over
//! their hips, 3 toward their head, facing it.

use super::{blade, guard, smooth, Key, CLASSES};
use rhc_core::math::{v, V3};
use std::f32::consts::PI;

const AIM: i32 = 17;
const HURL: i32 = 18;
const CLINCH: i32 = 19;
const CLINCHED: i32 = 20;
const LOCK: i32 = 21;
const LOCKED: i32 = 22;
const KNEEL: i32 = 23;
pub(super) const TIED: i32 = 24;
const TYING: i32 = 25;
const FINISH_DOWN: i32 = 26;
const FINISH_SLASH: i32 = 27;
const FINISH_SMASH: i32 = 28;
const ASTRIDE: i32 = 29;
const PINNED: i32 = 30;

/// Acts inside a hold, as Grapple.java counts them.
const KNEED: i32 = 1;
const BUTTED: i32 = 2;
const ELBOWED: i32 = 3;
const STAMPED: i32 = 4;
const BUTTED_BACK: i32 = 5;
const PUNCHED: i32 = 6;
const BUCKED: i32 = 7;
const STRUCK: i32 = 8;
/// A pull at a part of whoever is held, to tear it off: `dist` is the part (1 left arm, 2 right arm, 3 left leg, 4
/// right leg, 5 head) plus how far it has torn, 0 to 1, as the fraction.
/// Pulls follow one another every PULL ticks for as long as the act lasts; the end of them lets go over a few ticks.
const TORE: i32 = 9;
const TORE_END: i32 = 10;
/// Ticks of one pull, as Grapple.PULLS, and of taking hold and letting go.
const PULL: f32 = 14.0;
const TAKES: f32 = 6.0;

/// Up and down again between two times, 0 outside.
fn pulse(t: f32, from: f32, to: f32) -> f32 {
    ((t - from) / (to - from)).clamp(0.0, 1.0).mul_add(PI, 0.0).sin().max(0.0)
}

fn ramp(t: f32, from: f32, to: f32) -> f32 {
    smooth((t - from) / (to - from))
}

/// The blade's grip for a point that is to be at `tip` while the blade points along `way`.
fn grip(class: usize, tip: V3, way: V3) -> V3 {
    tip - way.unit_or(v(0.0, -1.0, 0.0)) * blade(class)
}

/// `dist` and `height` are where the mark is for finishers and the one tied, in pixels ahead and above the feet.
#[allow(clippy::too_many_arguments)]
pub fn key(class: usize, m: i32, weak: f32, charge: f32, t: f32, dist: f32, height: f32, act: i32, act_t: f32, seed: f32) -> Option<Key> {
    if class >= CLASSES {
        return None;
    }
    let g = guard(class);
    let out = v(1.0, -0.6, -0.2);
    let still = |hand: V3, other: V3| Key { hand, other, blade: v(0.0, 0.0, 1.0), twist: 0.0, lean: 0.05, drop: 1.0, lunge: 0.0, feet: [-2.0, 2.0], pole: [out, out], ..Key::default() };
    let breath = (t * 0.11 + seed * 6.0).sin();
    // A shake with no rhythm to it, for muscles that fight.
    let shake = |n: f32| (t * 1.31 + n).sin() * 0.6 + (t * 2.17 + 2.0 * n).sin() * 0.4;
    let acting = if act_t >= 0.0 { t - act_t } else { -1.0 };
    let mut k = match m {
        AIM => {
            // Wound up over 20 ticks; a full arm trembles the more the longer it is held.
            let c = smooth(t.min(20.0) / 20.0);
            let tired = 0.25 + weak + ((t - 20.0) / 60.0).clamp(0.0, 1.0);
            let tremble = v(shake(1.0), shake(2.0), shake(3.0) * 0.4) * (0.35 * c * tired);
            let at = |hand: V3, way: V3| (g.hand + (hand - g.hand) * c, super::turned(g.blade, way, c));
            // The arm goes back round the outside, or the weapon passes through the thrower's own face.
            let round = v(6.0, -5.0, 2.0) * (c * PI).sin();
            let (hand, way) = match class {
                2 | 7 => at(v(6.0, 29.0, -3.5), v(0.0, 0.5, 1.0)),
                3 => at(v(6.5, 28.0, -3.0), v(-0.05, 0.05, 1.0)),
                1 | 5 => at(v(5.5, 30.0, -2.0), v(0.0, 0.35, -1.0)),
                _ => at(v(6.5, 28.0, -4.0), v(0.0, 1.0, -0.3)),
            };
            let mut k = still(hand + round + tremble, g.other + (v(-2.0, 22.0, 10.0) - g.other) * c);
            k.blade = way;
            (k.twist, k.lean, k.lunge) = (0.75 * c, -0.18 * c, -2.0 * c);
            (k.drop, k.feet) = (1.0 + 0.8 * c, [-2.0 - 1.5 * c, 2.0 + 2.0 * c]);
            k.pole = [v(1.0, -0.2, -0.5), v(0.6, -1.0, 0.0)];
            k.nod = 0.05 * c;
            k
        }
        HURL => {
            // Over the shoulder, let go out in front, and on down across the body: hips and trunk lead the arm.
            let top = key(class, AIM, weak, 1.0, 20.0, dist, height, 0, -1.0, seed)?;
            let mut release = still(v(4.0, 26.5, 12.5), v(-7.0, 17.0, 2.0));
            (release.twist, release.lean, release.lunge, release.drop, release.feet) = (-0.35, 0.3, 3.0, 1.8, [-3.5, 4.5]);
            release.blade = v(0.0, -0.1, 1.0);
            let mut past = still(v(-3.0, 15.0, 10.0), v(-8.0, 16.0, -1.0));
            (past.twist, past.lean, past.lunge, past.drop, past.feet) = (-0.7, 0.48, 3.5, 2.6, [-3.5, 4.5]);
            past.blade = v(-0.4, -0.7, 0.6);
            if t < 4.0 {
                Key::mix(&top, &release, (t / 4.0) * (t / 4.0))
            } else if t < 8.0 {
                Key::mix(&release, &past, smooth((t - 4.0) / 4.0))
            } else {
                Key::mix(&past, &g, smooth((t - 8.0) / 7.0))
            }
        }
        CLINCH => {
            let pull = breath * 0.4;
            let mut k = still(v(2.5, 19.0, 10.5 - pull), v(-2.5, 19.0, 10.5 + pull));
            (k.lean, k.drop, k.feet, k.nod) = (0.05, 1.4, [-3.5, 3.5], 0.15);
            k.pole = [v(1.0, -0.7, 0.0); 2];
            if act == KNEED && (0.0..14.0).contains(&acting) {
                // The hands drag them down onto the knee that comes up.
                let up = ramp(acting, 0.0, 5.0) * (1.0 - ramp(acting, 8.0, 14.0));
                (k.leg, k.knee) = (1.75 * up, 2.1 * up);
                k.lean -= 0.2 * up;
                k.hand = k.hand + v(0.0, -3.0, -1.0) * up;
                k.other = k.other + v(0.0, -3.0, -1.0) * up;
                k.lunge = 1.5 * up;
            }
            if act == BUTTED && (0.0..14.0).contains(&acting) {
                let back = pulse(acting, 0.0, 8.0) * (1.0 - ramp(acting, 3.0, 5.0));
                let in_ = ramp(acting, 4.0, 7.0) * (1.0 - ramp(acting, 9.0, 14.0));
                k.lean += 0.45 * in_ - 0.35 * back;
                k.nod += 0.4 * in_ - 0.35 * back;
                k.lunge = 2.5 * in_ - 1.0 * back;
            }
            k
        }
        CLINCHED => {
            // Both hands on the wrists that hold the collar, pushing off.
            let push = shake(4.0) * 0.5 * (1.0 - weak);
            // Dragged by the collar: bent at the waist, the knees giving, the head up to see.
            let mut k = still(v(3.0, 19.0, 8.5 + push), v(-3.0, 19.0, 8.5 - push));
            (k.lean, k.nod, k.drop, k.feet) = (0.2 - 0.1 * weak, -0.15, 3.8, [-2.0, 3.0]);
            k.twist = 0.08 * shake(7.0) * (1.0 - weak);
            k.pole = [v(1.0, -0.8, 0.0); 2];
            if act == KNEED && (4.0..16.0).contains(&acting) {
                let hit = ramp(acting, 4.0, 6.0) * (1.0 - ramp(acting, 9.0, 16.0));
                (k.nod, k.drop) = (k.nod + 0.2 * hit, k.drop + 4.0 * hit);
                k.hand = k.hand + v(-2.0, -8.0, -2.0) * hit;
                k.other = k.other + v(2.0, -8.0, -2.0) * hit;
            }
            if act == BUTTED && (6.0..16.0).contains(&acting) {
                let hit = ramp(acting, 6.0, 8.0) * (1.0 - ramp(acting, 10.0, 16.0));
                (k.lean, k.nod) = (k.lean - 0.3 * hit, k.nod - 0.7 * hit);
            }
            k
        }
        LOCK => {
            // The right forearm across the throat, the left hand behind the head, the head beside theirs.
            let squeeze = charge;
            // Hauling in again and again, and swaying with whoever fights it.
            let haul = squeeze * (0.5 + 0.5 * (t * 0.45).sin());
            let sway = squeeze * (t * 0.21).sin();
            let tight = v(0.0, 0.0, -1.0) * (squeeze + 0.8 * haul) + v(shake(2.0), shake(5.0), 0.0) * (0.25 * squeeze);
            let mut k = still(v(-3.5, 24.0, 7.5) + tight, v(-1.0, 26.0, 1.5) + tight * 0.5);
            (k.twist, k.lean, k.drop) = (-0.15 + 0.3 * sway, -0.06 - 0.1 * squeeze - 0.18 * haul, 1.4 + 0.6 * squeeze + 1.6 * haul);
            k.feet = [-3.0 - 3.0 * sway.max(0.0), 3.0 + 3.0 * (-sway).max(0.0)];
            // The head well out beside theirs, or the eyes would be inside it.
            (k.head, k.nod) = (v(5.5, 0.0, -1.0), 0.15);
            k.pole = [v(0.6, -0.35, 1.0), v(1.0, -0.6, 0.2)];
            if act == ELBOWED && (4.0..16.0).contains(&acting) {
                let hit = ramp(acting, 4.0, 6.0) * (1.0 - ramp(acting, 9.0, 16.0));
                (k.lean, k.nod, k.drop) = (k.lean + 0.3 * hit, k.nod + 0.25 * hit, k.drop + 1.2 * hit);
            }
            if act == BUTTED_BACK && (4.0..16.0).contains(&acting) {
                let hit = ramp(acting, 4.0, 6.0) * (1.0 - ramp(acting, 9.0, 16.0));
                (k.lean, k.nod) = (k.lean - 0.25 * hit, k.nod - 0.6 * hit);
            }
            k
        }
        LOCKED => {
            // Both hands pull at the forearm, weaker as the air goes; the legs scrabble.
            let fight = (1.0 - weak).clamp(0.0, 1.0) * (0.4 + 0.6 * charge);
            let jerk = v(shake(1.0), shake(2.0), 0.0) * (0.6 * fight);
            // One hand claws as the other pulls.
            let claw = v(0.3, 1.0, 0.7) * (3.0 * fight * (t * 0.6).sin());
            let mut k = still(v(2.0, 22.8, 6.0) + jerk + claw, v(-2.5, 22.3, 6.0) - jerk - claw);
            (k.lean, k.nod, k.drop) = (-0.04 - 0.06 * weak, -0.08 - 0.1 * charge, 0.6 + 1.2 * weak + 1.6 * fight * shake(3.0).abs());
            k.twist = 0.5 * shake(6.0) * fight;
            k.lean += 0.16 * shake(10.0) * fight;
            k.feet = [-1.0 + 5.0 * shake(8.0) * fight, 3.0 - 5.0 * shake(9.0) * fight];
            k.pole = [v(1.0, -1.0, 0.0); 2];
            // Arms that have no air left drop.
            let gone = ramp(weak, 0.75, 1.0);
            k.hand = k.hand + (v(5.0, 12.0, 1.0) - k.hand) * gone;
            k.other = k.other + (v(-5.0, 12.0, 1.0) - k.other) * gone;
            if act == ELBOWED && (0.0..14.0).contains(&acting) {
                let up = ramp(acting, 0.0, 4.0) * (1.0 - ramp(acting, 7.0, 14.0));
                let back = ramp(acting, 3.0, 6.0) * (1.0 - ramp(acting, 8.0, 14.0));
                k.hand = k.hand + (v(6.0, 19.0, 7.0) - k.hand) * up * (1.0 - back) + (v(3.0, 17.0, -6.0) - k.hand) * back;
                k.pole[0] = v(0.5, -0.2, -1.0);
                k.twist += 0.5 * back - 0.3 * up * (1.0 - back);
            }
            if act == STAMPED && (0.0..14.0).contains(&acting) {
                // The knee comes high and the heel goes down and back onto the foot behind.
                let up = ramp(acting, 0.0, 5.0) * (1.0 - ramp(acting, 5.0, 7.0));
                (k.leg, k.knee) = (0.05 + 1.1 * up, 1.9 * up);
                k.drop += 1.0 * pulse(acting, 5.0, 11.0);
            }
            if act == BUTTED_BACK && (0.0..14.0).contains(&acting) {
                let fore = ramp(acting, 0.0, 3.0) * (1.0 - ramp(acting, 3.0, 5.0));
                let back = ramp(acting, 3.0, 6.0) * (1.0 - ramp(acting, 9.0, 14.0));
                k.nod += 0.6 * fore - 0.55 * back;
                k.lean += 0.3 * fore - 0.3 * back;
            }
            k
        }
        KNEEL => {
            // Both knees down, the hands open beside the head.
            let shake = shake(2.0) * 0.25;
            let mut k = still(v(7.5, 24.0 + shake, 1.5), v(-7.5, 24.0 - shake, 1.5));
            (k.kneel, k.drop, k.lean, k.nod) = (1.0, 6.0, 0.08 + 0.02 * breath, 0.3);
            k.pole = [v(1.0, -1.0, 0.0); 2];
            k
        }
        TIED => {
            // Arms turned behind the back, forearms crossed; `charge` of 1 keeps them on their knees. `dist` is how
            // far into a stride, `height` how much they walk, `weak` is 1 for a thick body. Hands and elbows are
            // measured on the trunk (see pose in strike.rs), so no bend or sway puts an arm through it.
            // `act` says how: hands in front (1), the feet too (2), still fighting whoever ties them (4).
            let (deep, walks, down) = (weak, height.clamp(0.0, 1.0), charge);
            let (front, feet, fighting) = (act & 1 != 0, act & 2 != 0, act & 4 != 0);
            // Now and then they fight the rope; while it goes on, all the time and hard.
            let every = (t + seed * 90.0) % 110.0;
            let fight = if fighting { 1.0 } else { pulse(every, 70.0, 105.0) };
            let hard = if fighting { 2.2 } else { 1.0 };
            let pull = v(0.35, 0.5, 0.2) * (shake(3.0) * fight * hard) + v(0.0, 0.8, -0.4) * fight;
            let (right, left) = if front {
                // Wrists together before the belly.
                (v(0.9 + 0.4 * deep, 13.5, 5.0 + 0.8 * deep) + v(pull.x, pull.y, -pull.z), v(-0.9 - 0.4 * deep, 13.8, 5.2 + 0.8 * deep) + v(-pull.x, pull.y, -pull.z))
            } else {
                (v(0.35 + 0.75 * deep, 17.4, -4.9 - 0.8 * deep) + pull, v(-0.35 - 0.75 * deep, 18.2, -5.2 - 0.8 * deep) + v(-pull.x, pull.y, pull.z))
            };
            let mut k = still(right, left);
            // Feet bound together take no strides.
            let stride = if feet { 0.2 } else { 1.0 };
            (k.kneel, k.drop) = (down, 0.4 + 5.6 * down + 0.5 * walks * stride * dist.sin().abs());
            (k.lean, k.nod, k.back) = (0.14 + 0.02 * breath + 0.05 * walks + 0.05 * fight * hard, 0.2 + 0.15 * walks, if front { 0.0 } else { 1.5 });
            // Arms that cannot swing: the shoulders do; fighting, the whole trunk wrenches.
            k.twist = 0.13 * walks * stride * dist.sin() + 0.1 * shake(1.0) * fight * hard;
            k.feet = if feet { [0.0, 0.0] } else { [-1.0, 1.0] };
            k.pole = if front { [v(1.0, -1.0, 0.2); 2] } else { [v(1.2 + 0.8 * deep, 0.4 + 0.4 * deep, -0.5 - deep); 2] };
            k
        }
        TYING => {
            // Round and round the wrists, then both hands draw the knot tight.
            let wrists = v(0.0, height.clamp(4.0, 16.0), dist.clamp(4.0, 12.0));
            let turn = t * 0.55;
            let round = v(turn.cos() * 2.0, turn.sin() * 1.8, -0.5);
            let knot = ramp(t, 44.0, 52.0);
            let tug = pulse(t, 52.0, 60.0);
            let right = wrists + round * (1.0 - knot) + v(1.0 + 3.0 * tug, 0.0, -0.5 - tug) * knot;
            let left = wrists + v(-1.5, 0.0, 0.0) + v(-3.0 * tug, 0.0, -tug) * knot;
            let low = 1.0 - ((height - 6.0) / 7.0).clamp(0.0, 1.0);
            let mut k = still(right, left);
            (k.kneel, k.drop, k.lean, k.nod) = (low, 2.5 + 3.5 * low, 0.2 - 0.15 * tug, 0.2);
            k.lunge = 0.5;
            k.pole = [v(1.0, -0.6, -0.3); 2];
            k
        }
        ASTRIDE => {
            // Knees either side, weight forward, one hand in the collar and the other fist cocked.
            let writhe = shake(3.0) * 0.5;
            let mut k = still(v(6.0, 17.0 + 0.4 * breath, 6.0), v(-1.5 + writhe, 7.0, 11.5));
            (k.kneel, k.drop, k.lean, k.nod, k.spread) = (1.0, 6.0, 0.34 + 0.05 * breath, 0.35, 0.5);
            k.twist = 0.1 * (t * 0.19).sin();
            k.pole = [v(1.0, -0.2, -0.6), v(1.0, -0.3, 0.0)];
            if act == PUNCHED && (0.0..14.0).contains(&acting) {
                let back = ramp(acting, 0.0, 3.0) * (1.0 - ramp(acting, 3.0, 5.0));
                let down = ramp(acting, 3.0, 5.0) * (1.0 - ramp(acting, 8.0, 14.0));
                k.hand = k.hand + (v(7.0, 23.0, -1.0) - k.hand) * back + (v(0.0, 7.0, 14.0) - k.hand) * down;
                k.lean += 0.45 * down - 0.15 * back;
                k.twist += 0.45 * back - 0.3 * down;
            }
            if act == STRUCK && (0.0..12.0).contains(&acting) {
                let hit = pulse(acting, 0.0, 12.0);
                (k.lean, k.nod) = (k.lean - 0.3 * hit, k.nod - 0.7 * hit);
                k.head = v(2.5, 0.0, 0.0) * hit;
            }
            if act == BUCKED && (0.0..14.0).contains(&acting) {
                // Thrown up off them, catching the weight again.
                let up = pulse(acting, 0.0, 10.0);
                (k.drop, k.lean, k.twist) = (k.drop - 3.0 * up, k.lean - 0.25 * up, k.twist + 0.45 * (acting * 0.6).sin() * up);
                k.hand = k.hand + v(3.0, -6.0, 3.0) * up;
            }
            k
        }
        PINNED => {
            // Seen lying: `y` is toward the head, `z` is up. Both hands on the wrists above, knees drawn up.
            let fight = v(shake(1.0), shake(2.0), shake(4.0) * 0.5) * 0.7;
            let mut k = still(v(2.5, 21.0, 7.0) + fight, v(-2.5, 21.0, 7.0) - fight);
            (k.drop, k.lean, k.nod) = (2.5, 0.0, 0.3);
            k.twist = 0.2 * shake(6.0);
            k.feet = [3.0 + 2.5 * shake(8.0), 2.0 - 2.5 * shake(9.0)];
            k.pole = [v(1.0, -0.6, -0.4); 2];
            if act == PUNCHED && (0.0..14.0).contains(&acting) {
                let back = ramp(acting, 0.0, 3.0) * (1.0 - ramp(acting, 3.0, 5.0));
                let jab = ramp(acting, 3.0, 5.0) * (1.0 - ramp(acting, 7.0, 13.0));
                k.hand = k.hand + (v(8.0, 18.0, 2.0) - k.hand) * back + (v(0.5, 25.0, 13.0) - k.hand) * jab;
                k.twist += 0.35 * back - 0.45 * jab;
            }
            if act == STRUCK && (4.0..16.0).contains(&acting) {
                let hit = ramp(acting, 4.0, 6.0) * (1.0 - ramp(acting, 8.0, 16.0));
                (k.nod, k.head) = (k.nod - 0.5 * hit, v(3.0, 0.0, 0.0) * hit);
                k.hand = k.hand + v(4.0, -4.0, -3.0) * hit;
            }
            if act == BUCKED && (0.0..14.0).contains(&acting) {
                let up = pulse(acting, 0.0, 12.0);
                (k.lean, k.twist, k.drop) = (-0.4 * up, k.twist + 0.6 * (acting * 0.6).sin() * up, k.drop + 2.0 * up);
            }
            k
        }
        FINISH_DOWN | FINISH_SLASH | FINISH_SMASH => {
            // The mark is where the throat, chest or head is.
            let mark = v(0.0, height.clamp(1.0, 30.0), dist.clamp(5.0, 18.0));
            let low = 1.0 - ((mark.y - 6.0) / 12.0).clamp(0.0, 1.0);
            let mut hold = still(g.hand, g.other);
            hold.blade = g.blade;
            (hold.kneel, hold.drop, hold.lean, hold.feet) = (low, 1.0 + 5.0 * low, 0.1 + 0.2 * low, [-3.0, 3.0]);
            let (mut high, mut down) = (hold, hold);
            let mut drawn;
            match m {
                FINISH_DOWN => {
                    // Both hands on the grip, the point straight down over the mark, then all the weight behind it.
                    let way = v(0.0, -1.0, 0.12);
                    high.blade = way;
                    high.hand = v(1.0, (grip(class, mark, way).y + 11.0).min(31.0), mark.z - 2.0);
                    high.other = high.hand + v(-2.0, 2.0, -0.5);
                    (high.lean, high.nod, high.drop) = (hold.lean - 0.2, 0.35, hold.drop - 0.5);
                    down.blade = way;
                    down.hand = grip(class, mark, way) + v(0.5, -2.0, 0.0);
                    down.other = down.hand + v(-1.5, 2.0, 0.0);
                    (down.lean, down.nod, down.drop, down.lunge) = (hold.lean + 0.3, 0.45, hold.drop + 1.0, 1.5);
                    drawn = high;
                    drawn.hand = v(2.0, 17.0, 7.0);
                    drawn.other = v(-4.0, 16.0, 6.0);
                }
                FINISH_SLASH => {
                    // The left hand takes the face, the right draws the edge back and across under it.
                    let left = mark + v(-2.5, 3.0, -6.0);
                    high.hand = v(10.0, mark.y + 1.0, 1.0);
                    high.blade = v(0.75, 0.1, 0.65);
                    high.other = left;
                    (high.twist, high.lean, high.nod, high.lunge) = (0.6, hold.lean - 0.15, 0.15, -0.5);
                    down = high;
                    down.hand = v(3.0, mark.y - 0.5, mark.z - 9.5);
                    down.blade = v(-0.3, 0.0, 1.0);
                    (down.twist, down.lean, down.nod, down.lunge) = (-0.1, hold.lean + 0.02, 0.2, 1.5);
                    drawn = down;
                    drawn.hand = v(-6.0, mark.y - 4.0, mark.z - 9.0);
                    drawn.blade = v(-1.0, -0.2, 0.25);
                    drawn.other = left + v(-1.0, 1.0, -1.0);
                    (drawn.twist, drawn.lunge) = (-0.65, 1.0);
                }
                _ => {
                    // Up over the back of the head with both hands, down through them and on.
                    high.hand = v(2.0, 31.0, -3.0);
                    high.blade = v(0.0, 0.2, -1.0);
                    high.other = v(0.0, 30.0, -2.5);
                    (high.lean, high.drop, high.nod) = (-0.3, hold.drop - 0.8, 0.2);
                    let way = v(0.0, -0.45, 0.9);
                    down.blade = way;
                    down.hand = grip(class, mark, way);
                    down.other = down.hand - way * 2.5 + v(-1.0, 0.0, 0.0);
                    (down.lean, down.nod, down.drop, down.lunge) = (0.28, 0.3, hold.drop + 1.5, 1.5);
                    drawn = down;
                    drawn.hand = v(1.0, (mark.y - 10.0).max(4.0), 9.0);
                    drawn.blade = v(0.0, -0.85, 0.5);
                    drawn.other = drawn.hand - drawn.blade * 2.5 + v(-1.0, 0.0, 0.0);
                    (drawn.lean, drawn.drop) = (0.45, hold.drop + 2.8);
                }
            }
            if m == FINISH_SLASH {
                // Drawn back, held a breath, across through the throat, the arm carried on past, back to guard.
                if t < 16.0 {
                    Key::mix(&g, &high, smooth(t / 12.0))
                } else if t < 21.0 {
                    let u = (t - 16.0) / 5.0;
                    Key::mix(&high, &down, u * u)
                } else if t < 26.0 {
                    let u = (t - 21.0) / 5.0;
                    Key::mix(&down, &drawn, u * (2.0 - u))
                } else {
                    Key::mix(&drawn, &g, smooth((t - 29.0) / 7.0))
                }
            // Ready by 10, a held breath, the blow at 20, then it stays a moment and comes back.
            } else if t < 14.0 {
                Key::mix(&g, &high, smooth(t / 12.0))
            } else if t < 20.0 {
                let u = (t - 14.0) / 6.0;
                Key::mix(&high, &down, u * u)
            } else if t < 28.0 {
                Key::mix(&down, &drawn, smooth((t - 22.0) / 6.0))
            } else {
                Key::mix(&drawn, &g, smooth((t - 28.0) / 8.0))
            }
        }
        _ => return None,
    };
    if (act == TORE || act == TORE_END) && acting >= 0.0 && matches!(m, CLINCH | CLINCHED | LOCK | LOCKED) {
        // The hands take hold, then pull after pull runs on by itself; at the end they let go.
        let mut pulled = k.clone();
        let (phase, w) = if act == TORE { (acting % PULL, ramp(acting, 0.0, TAKES)) } else { (PULL - 0.01, 1.0 - ramp(acting, 0.0, TAKES)) };
        tear(&mut pulled, m, dist, phase, (acting / PULL).floor(), shake(11.0), shake(13.0));
        if w > 0.0 {
            k = Key::mix(&k, &pulled, w);
        }
    }
    k.drop = k.drop.max(0.0);
    Some(k)
}

/// Where the part being torn is, in the frame of whoever pulls: the one held by the collar faces them 14 ahead, the
/// one locked from behind stands 4 ahead and 2.5 to the left, facing away. `out` is how far it is drawn out already.
fn torn_part(part: i32, facing: bool, out: f32) -> V3 {
    let (cx, cz) = if facing { (0.0, 14.0) } else { (-2.5, 4.0) };
    // Their left is our right when they face us.
    let left = part == 1 || part == 3;
    let side = if left == facing { 1.0 } else { -1.0 };
    let at = match part {
        1 | 2 => v(cx + side * 6.0, 15.0, cz - 1.5),
        3 | 4 => v(cx + side * 2.5, 7.5, cz - 1.5),
        _ => v(cx, 27.0, cz - 2.5),
    };
    // Drawn out of its place towards the one who pulls, and a little out to the side.
    at + v(side * 1.5 * out * if part == 5 { 0.0 } else { 1.0 }, 0.0, -3.5 * out)
}

/// One pull, as the hands, arms, trunk and legs of both must go for it: whoever pulls has both hands locked on the
/// part wherever it is and hauls back with the whole body, in one of three ways; whoever is pulled at has that limb
/// drawn out towards them and fights the rest of the body against it. The hands are targets the arm solver reaches.
fn tear(k: &mut Key, m: i32, dist: f32, acting: f32, pull: f32, s1: f32, s2: f32) {
    let part = (dist.floor() as i32).clamp(1, 5);
    let torn = dist.fract().clamp(0.0, 1.0);
    // Set, haul, and ease off, over one pull.
    let set = ramp(acting, 0.0, 4.0) * (1.0 - ramp(acting, 4.0, 6.0));
    let haul = ramp(acting, 4.0, 8.0) * (1.0 - ramp(acting, 10.0, PULL));
    let out = (0.6 * torn + 0.4 * haul * (0.5 + torn)).min(1.0);
    // Each pull one of three ways, in turn.
    let way = (pull as i32).rem_euclid(3);
    let low = part == 3 || part == 4;
    match m {
        CLINCH | LOCK => {
            let grip = torn_part(part, m == CLINCH, out);
            // Both hands on it a hand's width apart, along the limb, or either side of the head; they shake with the strain.
            let apart = if part == 5 { v(2.2, 0.0, 0.0) } else { v(0.0, 1.3, 0.0) };
            let strain = v(s1, s2, 0.0) * (0.35 * haul);
            k.hand = grip + apart + strain;
            k.other = grip - apart - strain;
            k.pole = [v(1.0, -0.8, -0.2), v(-1.0, -0.8, -0.2)];
            // Leaning in to take hold, then back with the whole weight; down low for a leg.
            k.lean = k.lean + 0.12 * set - 0.38 * haul + if low { 0.45 } else { 0.0 };
            k.lunge = 1.0 * set - 2.5 * haul;
            k.drop = k.drop + 1.0 * set + 1.8 * haul + if low { 5.0 } else { 0.0 };
            k.nod = k.nod + 0.15 * set - 0.2 * haul + if low { 0.35 } else { 0.0 };
            k.feet = [-3.5 - 1.5 * haul, 4.0 + 1.0 * haul];
            match way {
                // A twist of the trunk to wrench it round.
                1 => k.twist = k.twist + 0.35 * haul * if part == 1 || part == 3 { 1.0 } else { -1.0 },
                // A foot up against their body for purchase.
                2 if !low => (k.leg, k.knee) = (1.3 * haul, 1.6 * haul),
                _ => {}
            }
        }
        _ => {
            // Their own frame: whoever pulls is ahead of them (by the collar) or behind (locked).
            let ahead = if m == CLINCHED { 1.0 } else { -1.0 };
            let fight = haul + 0.3 * set;
            match part {
                1 | 2 => {
                    // The limb drawn out straight towards the pull; the other hand pushes and claws at them.
                    let side = if part == 1 { -1.0 } else { 1.0 };
                    let drawn = v(side * (6.0 + 1.5 * out), 16.0 + s1 * 0.6 * haul, ahead * (6.0 + 5.0 * out));
                    if part == 2 {
                        k.hand = drawn;
                        k.other = k.other + v(s2, s1, ahead * 1.5) * (1.2 * fight);
                    } else {
                        k.other = drawn;
                        k.hand = k.hand + v(s2, s1, ahead * 1.5) * (1.2 * fight);
                    }
                    k.twist = k.twist + 0.3 * side * ahead * fight;
                }
                3 | 4 => {
                    // The leg hauled up and out; both hands go down to it, or back to the ground.
                    (k.leg, k.knee) = (0.5 + 0.6 * out, 0.3 * (1.0 - out));
                    k.hand = k.hand + v(0.0, -4.0, 0.0) * fight;
                    k.other = k.other + v(0.0, -4.0, 0.0) * fight;
                    k.drop = k.drop + 2.0 * fight;
                }
                _ => {
                    // The head hauled over by the neck; both hands go up to the hands that hold it.
                    k.hand = v(2.5, 25.0, ahead * 4.0) + v(s1, s2, 0.0) * 0.6 * fight;
                    k.other = v(-2.5, 25.0, ahead * 4.0) - v(s1, s2, 0.0) * 0.6 * fight;
                    k.nod = k.nod + ahead * 0.35 * out;
                }
            }
            // The back arches and the body jerks against it.
            k.lean = k.lean + ahead * 0.22 * out - 0.12 * fight * s2.abs();
            k.twist = k.twist + 0.15 * s1 * fight;
            k.feet = [k.feet[0] - 2.0 * fight * s1, k.feet[1] + 2.0 * fight * s2];
        }
    }
}

#[cfg(test)]
mod tests {
    use super::super::{strike, STRIKE_IN, STRIKE_OUT};
    use super::*;

    fn run(m: i32, t: f32, charge: f32, height: f32, dist: f32, act: f32, act_t: f32) -> [f32; STRIKE_OUT] {
        let input: [f32; STRIKE_IN] = [7.0, m as f32, 4.0, 0.0, 0.0, dist, 1.0, 0.3, charge, t, act_t, act, height];
        let mut out = [0.0; STRIKE_OUT];
        assert_eq!(strike(&input, &mut out), Some(STRIKE_OUT));
        out
    }

    #[test]
    fn a_pull_locks_both_hands_on_the_part_and_hauls_it_out() {
        // Half torn, the right arm of one held by the collar: at the height of the haul.
        let before = run(CLINCH, 100.0, 0.0, 0.0, 2.5, TORE as f32, 94.0);
        let later = run(CLINCH, 100.0, 0.0, 0.0, 2.9, TORE as f32, 94.0);
        let grip = torn_part(2, true, 0.6 * 0.5 + 0.4 * 0.5 * 1.0);
        for out in [before, later] {
            assert!(out.iter().all(|f| f.is_finite()));
        }
        // Further torn, the part and the hands on it are nearer; both hands are on it.
        let k = |dist: f32| key(7, CLINCH, 0.0, 0.0, 100.0, dist, 0.0, TORE, 94.0, 0.3).unwrap();
        let (half, most) = (k(2.5), k(2.9));
        assert!(most.hand.z < half.hand.z, "{} {}", most.hand.z, half.hand.z);
        assert!((half.hand - grip).len() < 3.0 && (half.other - grip).len() < 3.0, "{:?} {:?} {grip:?}", half.hand, half.other);
        assert!(half.lean < k(2.5).lean + 0.01 && half.lean < 0.0, "hauls back: {}", half.lean);
        assert!(grip.z < 14.0 && grip.x < 0.0, "their right is our left when they face us: {grip:?}");
        // The one pulled at has that arm drawn out towards us.
        let held = run(CLINCHED, 100.0, 0.0, 0.0, 2.9, TORE as f32, 94.0);
        assert!(held.iter().all(|f| f.is_finite()));
        // Let go, no change once the hands are back.
        assert_eq!(run(CLINCH, 125.0, 0.0, 0.0, 2.5, TORE_END as f32, 110.0), run(CLINCH, 125.0, 0.0, 0.0, 2.5, 0.0, -1.0));
    }

    #[test]
    fn every_pull_moves_without_a_jump() {
        for m in [CLINCH, CLINCHED, LOCK, LOCKED] {
            for part in 1..=5 {
                for start in [0.0, 14.0, 28.0] {
                    // Three pulls, then letting go as the last one ends.
                    let end = start + 3.0 * PULL;
                    let at = |t: f32| if t < end { run(m, t, 0.0, 0.0, part as f32 + 0.4, TORE as f32, start) } else { run(m, t, 0.0, 0.0, part as f32 + 0.4, TORE_END as f32, end) };
                    let mut last = at(start);
                    let mut t = start;
                    while t < end + TAKES + 2.0 {
                        t += 1.0;
                        let now = at(t);
                        let jump = now.iter().zip(last.iter()).map(|(a, b)| (a - b).abs()).fold(0.0, f32::max);
                        assert!(jump < 6.0, "move {m} part {part} jumps {jump} at {t}");
                        last = now;
                    }
                }
            }
        }
    }

    #[test]
    fn every_posture_is_finite_and_moves_without_a_jump() {
        for m in AIM..=PINNED {
            for act in 0..=STRUCK {
                let mut was: Option<[f32; STRIKE_OUT]> = None;
                for i in 0..320 {
                    let out = run(m, i as f32 * 0.25, 1.0, 14.0, 10.0, act as f32, 20.0);
                    assert!(out.iter().all(|x| x.is_finite()), "move {m}");
                    // Arm positions: a shoulder may not leap between two quarter ticks.
                    if let Some(was) = was {
                        for at in [9, 16, 0] {
                            assert!((V3::from(&out[at..at + 3]) - V3::from(&was[at..at + 3])).len() < 3.0, "move {m} act {act} at {i}");
                        }
                    }
                    was = Some(out);
                }
            }
        }
    }

    #[test]
    fn the_lock_goes_across_the_throat_of_who_stands_in_it() {
        let k = key(7, LOCK, 0.0, 1.0, 5.0, 10.0, 0.0, 0, -1.0, 0.0).unwrap();
        // The throat of the one locked, seen from who holds: 2.5 left, 23.5 up, the front of their neck at 4 + 2.
        assert!(k.hand.x < -2.0 && k.hand.z > 5.0 && (k.hand.y - 23.0).abs() < 1.5);
        // The head goes beside theirs, far enough for the eyes to be out of it: theirs ends 4 right of their middle.
        assert!(k.head.x >= -2.5 + 4.0 + 3.0);
    }

    #[test]
    fn a_tied_body_has_its_wrists_together_behind_and_its_arms_outside_the_trunk() {
        for (deep, walks) in [(0.0, 0.0), (1.0, 0.0), (0.0, 1.0)] {
            let mut was: Option<[f32; STRIKE_OUT]> = None;
            for i in 0..900 {
                let t = i as f32 * 0.25;
                let input: [f32; STRIKE_IN] = [7.0, TIED as f32, 4.0, deep, 0.0, t * 0.6, 1.0, 0.3, 0.0, t, -1.0, 0.0, walks];
                let mut out = [0.0; STRIKE_OUT];
                assert_eq!(strike(&input, &mut out), Some(STRIKE_OUT));
                // Back into the trunk's own frame.
                let [lean, twist] = [out[6], out[7]];
                let trunk = super::super::about(v(0.0, 1.0, 0.0), twist) * super::super::about(v(1.0, 0.0, 0.0), lean);
                let base = V3::from(&out[3..6]);
                let inside = |p: V3| trunk.conj().turn(p - base);
                let mut wrists = [V3::default(); 2];
                for (side, wrist) in wrists.iter_mut().enumerate() {
                    let at = 9 + side * 7;
                    let s = if side == 0 { -1.0 } else { 1.0 };
                    let arm = super::super::part(V3::from(&out[at + 3..at + 6]));
                    let bend = super::super::about(v(1.0, 0.0, 0.0), -out[at + 6]);
                    let joint = v(0.0, 4.0, 0.0);
                    let point = |y: f32| inside(V3::from(&out[at..at + 3]) + arm.turn(joint + bend.turn(v(s, y, 0.0) - joint)));
                    *wrist = point(8.5);
                    // The middle of the forearm and the wrist stay behind the back, clear of the trunk.
                    for y in [6.0, 7.0, 8.5] {
                        assert!(point(y).z > 2.0 + deep + 0.8, "arm {side} through the trunk at {t}: {:?}", point(y));
                    }
                    assert!(point(4.0).x * s > 3.5, "elbow {side} not out at {t}: {:?}", point(4.0));
                }
                assert!((wrists[0] - wrists[1]).len() < 5.5, "wrists apart at {t}: {wrists:?}");
                if let Some(was) = was {
                    for at in [9, 12, 16, 19] {
                        assert!((V3::from(&out[at..at + 3]) - V3::from(&was[at..at + 3])).len() < 0.6, "jumps at {t}");
                    }
                }
                was = Some(out);
            }
        }
        assert!(run(KNEEL, 5.0, 0.0, 0.0, 0.0, 0.0, -1.0)[29] > 1.4);
    }
}
