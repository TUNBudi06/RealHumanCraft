//! Picking something up off the ground, with the whole body: the hips go down and back, the knees bend with the
//! feet kept where they stand, one foot a little ahead, the back bows, the head looks at the thing, and the hand is
//! taken to it by the arm's two bones. It is lifted to the hip and the body rises again. The other hand steadies
//! itself on its knee.
//!
//! Points are in pixels from the feet: x to the right, y up, z ahead, as in strike.rs.

use crate::limbs::work_reach;
use crate::tuning::LEG;
use rhc_core::math::{v, V3};

/// How far it has got (0 to 1), the spot (x y z) and 1 for the right hand or -1.
pub const PICK_IN: usize = 5;
/// Hips down and back (model pixels, back is positive), the lean of the back and the pitch the head turns to (radians,
/// forward and down are positive); thigh and knee of the right leg and of the left; the hand that picks and the other one: x,
/// y, z and the bend of the elbow each; then how much of it shows (0 to 1).
pub const PICK_OUT: usize = 17;

const HIP: f32 = 12.0;
const BACK: f32 = 10.0;
const NECK: f32 = 12.0;
const SHOULDER: f32 = 5.0;
const HIPS_APART: f32 = 2.0;
const REACHES: f32 = 8.4;
/// Where the hand was and goes back to, and where the thing is held on the way up.
const REST: V3 = v(5.5, 13.0, 2.0);
const POCKET: V3 = v(5.0, 14.0, 2.5);
/// Of the whole move: the hand is at the thing from here until there.
const GRABS: (f32, f32) = (0.42, 0.55);

fn smooth(t: f32) -> f32 {
    let t = t.clamp(0.0, 1.0);
    t * t * (3.0 - 2.0 * t)
}

fn mix(a: V3, b: V3, t: f32) -> V3 {
    a + (b - a) * t
}

/// Thigh and knee for a hip at `hip` and a foot at `foot`, both in the legs' own plane (y up, z ahead).
fn leg(hip: [f32; 2], foot: [f32; 2]) -> (f32, f32) {
    let (dy, dz) = (foot[0] - hip[0], foot[1] - hip[1]);
    let d = (dy * dy + dz * dz).sqrt().clamp(1.0, LEG - 0.01);
    let knee = 2.0 * (d / LEG).clamp(-1.0, 1.0).acos();
    // Minecraft's thigh turns the foot back for a larger angle; the knee comes forward of the line.
    let line = (-dz).atan2(-dy);
    (line - knee / 2.0, knee)
}

/// The body at the lowest point: how far the hips go down, back and how far the back bows, for the hand to reach the
/// spot, and the least of each that does.
fn stoop(spot: V3, side: f32) -> (f32, f32, f32) {
    let mut best = (f32::MAX, 0.0, 0.0, 0.0);
    for d in 0..=18 {
        let drop = d as f32 * 0.5;
        // The lower, the further back the hips, to keep the weight over the feet.
        let back = drop * 0.45;
        for l in 0..=26 {
            let lean = l as f32 * 0.05;
            let hips = v(0.0, HIP - drop, -back);
            let shoulder = hips + v(SHOULDER * side, BACK * lean.cos(), BACK * lean.sin());
            let short = ((spot - shoulder).len() - REACHES * 0.92).max(0.0);
            // Legs that cannot bend that far, a back bowed more than a squat would need.
            let cost = 12.0 * short + 0.22 * drop + 1.6 * lean * lean + if HIP - drop < 3.5 { 50.0 } else { 0.0 };
            if cost < best.0 {
                best = (cost, drop, back, lean);
            }
        }
    }
    (best.1, best.2, best.3)
}

fn arm(hand: V3, shoulder: V3, side: f32) -> [f32; 4] {
    let to = hand - shoulder;
    work_reach(v(-to.x, -to.y, -to.z), side)
}

/// Writes PICK_OUT; None for nonsense.
pub fn pick(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let [t, x, y, z, side]: [f32; PICK_IN] = input.get(..PICK_IN)?.try_into().ok()?;
    let out = out.get_mut(..PICK_OUT)?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let t = t.clamp(0.0, 1.0);
    let s = if side < 0.0 { -1.0 } else { 1.0 };
    // Nothing is picked up from above the knees or far away: it is reached for as far as the body goes.
    let spot = v(x.clamp(-12.0, 12.0), y.clamp(-2.0, 10.0), z.clamp(-4.0, 20.0));
    let (low, back_low, lean_low) = stoop(spot, s);
    // Down, held at the thing, and up again.
    let down = if t < GRABS.0 { smooth(t / GRABS.0) } else if t < GRABS.1 { 1.0 } else { 1.0 - smooth((t - GRABS.1) / (1.0 - GRABS.1)) };
    let (drop, back, lean) = (low * down, back_low * down, lean_low * down);
    let hips = v(0.0, HIP - drop, -back);
    let shoulder = |side: f32| hips + v(SHOULDER * side, BACK * lean.cos(), BACK * lean.sin());
    let neck = hips + v(0.0, NECK * lean.cos(), NECK * lean.sin());
    // The head looks from the eyes down at the thing: its own pitch, as Minecraft's head has it.
    let eye = neck + v(0.0, 4.0 * lean.cos(), 4.0 * lean.sin() + 1.0);
    let seen = spot - eye;
    let look = (-seen.y).atan2(seen.z.max(0.5)).clamp(-0.4, 1.3);

    // The foot on the side of the hand half a step ahead; both stay where they are put.
    let lead = 3.0 * down;
    let mut legs = [0.0; 4];
    for (i, foot_ahead) in [(0, if s > 0.0 { lead } else { -lead * 0.5 }), (1, if s < 0.0 { lead } else { -lead * 0.5 })] {
        let (thigh, knee) = leg([HIP - drop, -back], [0.0, foot_ahead]);
        legs[i * 2] = thigh;
        legs[i * 2 + 1] = knee;
    }

    // The hand: from rest to the thing, there while the body is low, to the hip on the way up, and back.
    let (at, rest) = (shoulder(s), v(REST.x * s, REST.y, REST.z));
    let spot_in_reach = at + (spot - at).unit_or(v(0.0, -1.0, 0.0)) * (spot - at).len().min(REACHES);
    let hand = if t < 0.12 {
        rest
    } else if t < GRABS.0 {
        mix(rest, spot_in_reach, smooth((t - 0.12) / (GRABS.0 - 0.12)))
    } else if t < GRABS.1 {
        spot_in_reach
    } else if t < 0.85 {
        mix(spot_in_reach, v(POCKET.x * s, POCKET.y, POCKET.z), smooth((t - GRABS.1) / (0.85 - GRABS.1)))
    } else {
        mix(v(POCKET.x * s, POCKET.y, POCKET.z), rest, smooth((t - 0.85) / 0.15))
    };
    // The other hand on its knee while low.
    let knee_of = |i: usize, side: f32| {
        let (thigh, _) = (legs[i * 2], legs[i * 2 + 1]);
        v(HIPS_APART * side, HIP - drop - LEG / 2.0 * thigh.cos(), -back - LEG / 2.0 * thigh.sin())
    };
    let other_side = -s;
    let other_knee = knee_of(if other_side > 0.0 { 0 } else { 1 }, other_side) + v(0.5 * other_side, 1.5, 1.0);
    let other_at = shoulder(other_side);
    let other_rest = v(REST.x * other_side, REST.y, REST.z);
    let other_knee = other_at + (other_knee - other_at).unit_or(v(0.0, -1.0, 0.0)) * (other_knee - other_at).len().min(REACHES);
    let other = mix(other_rest, other_knee, smooth((down - 0.3) / 0.6));

    let a = arm(hand, at, s);
    let b = arm(other, other_at, other_side);
    let shows = smooth((t / 0.06).min((1.0 - t) / 0.1).min(1.0));
    out[..4].copy_from_slice(&[drop, back, lean, look]);
    out[4..8].copy_from_slice(&legs);
    out[8..12].copy_from_slice(&a);
    out[12..16].copy_from_slice(&b);
    out[16] = shows;
    Some(PICK_OUT)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn at(t: f32, spot: [f32; 3], side: f32) -> [f32; PICK_OUT] {
        let mut out = [0.0; PICK_OUT];
        assert_eq!(pick(&[t, spot[0], spot[1], spot[2], side], &mut out), Some(PICK_OUT));
        out
    }

    /// Where the foot of a leg ends, from its hip, in the legs' plane: (y, z).
    fn foot(hip: [f32; 2], thigh: f32, knee: f32) -> [f32; 2] {
        let half = LEG / 2.0;
        [hip[0] - half * (thigh.cos() + (thigh + knee).cos()), hip[1] - half * (thigh.sin() + (thigh + knee).sin())]
    }

    #[test]
    fn the_feet_stay_on_the_ground_while_the_hips_go_down() {
        for t in [0.2, 0.42, 0.5, 0.7] {
            let o = at(t, [3.0, 0.5, 8.0], 1.0);
            let (drop, back) = (o[0], o[1]);
            for i in 0..2 {
                let [y, _] = foot([HIP - drop, -back], o[4 + i * 2], o[5 + i * 2]);
                assert!(y.abs() < 0.3, "t {t} leg {i}: foot at {y}");
            }
        }
        let low = at(0.5, [3.0, 0.5, 8.0], 1.0);
        assert!(low[0] > 3.0 && low[2] > 0.2, "not down: {low:?}");
    }

    #[test]
    fn the_hand_gets_to_the_thing_on_the_ground() {
        for (spot, side) in [([4.0, 0.5, 7.0], 1.0), ([-3.0, 1.0, 10.0], -1.0), ([0.0, 0.0, 5.0], 1.0)] {
            let o = at(0.5, spot, side);
            let (drop, back, lean) = (o[0], o[1], o[2]);
            let shoulder = v(SHOULDER * side, HIP - drop + BACK * lean.cos(), -back + BACK * lean.sin());
            let hand = v(spot[0], spot[1], spot[2]);
            assert!((hand - shoulder).len() < REACHES + 0.3, "{spot:?}: shoulder {shoulder:?} too far");
        }
    }

    #[test]
    fn it_starts_and_ends_standing_and_never_jumps() {
        let (first, last) = (at(0.0, [3.0, 0.5, 8.0], 1.0), at(1.0, [3.0, 0.5, 8.0], 1.0));
        assert!(first[16] < 0.01 && last[16] < 0.01 && first[0].abs() < 0.01 && last[0].abs() < 0.01);
        let mut before = at(0.0, [3.0, 0.5, 8.0], 1.0);
        for i in 1..=100 {
            let now = at(i as f32 / 100.0, [3.0, 0.5, 8.0], 1.0);
            assert!((now[0] - before[0]).abs() < 0.6 && (now[2] - before[2]).abs() < 0.12, "jumps at {i}");
            before = now;
        }
        let mut out = [0.0; PICK_OUT];
        assert_eq!(pick(&[f32::NAN, 0.0, 0.0, 0.0, 1.0], &mut out), None);
    }
}
