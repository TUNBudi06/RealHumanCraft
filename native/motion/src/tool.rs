//! A hand at work on a block: swinging a pick, an axe or a fist into it, scooping with a shovel, or reaching out to put
//! a block down. The hand is taken to the very spot that is worked on by the arm's two bones, so it lands where the
//! block is, high or low, near or far.
//!
//! Points are in pixels from the feet: x to the right, y up, z ahead, as the keys of strike.rs.

use crate::limbs::work_reach;
use rhc_core::math::{v, V3};

/// Kind (see below), how far the swing has got (0 to 1), the spot (x y z) and 1 for the right hand or -1.
pub const TOOL_IN: usize = 6;
/// The arm: x, y, z and the bend of the elbow; then how much of it shows (0 to 1).
pub const TOOL_OUT: usize = 5;

pub const MINE: i32 = 1;
pub const DIG: i32 = 2;
pub const PLACE: i32 = 3;

/// The shoulder, where the arm hangs, and how far a hand gets from the shoulder.
const SHOULDER: V3 = v(5.0, 22.0, 0.0);
const REST: V3 = v(5.5, 13.0, 2.0);
const REACHES: f32 = 8.6;

fn smooth(t: f32) -> f32 {
    let t = t.clamp(0.0, 1.0);
    t * t * (3.0 - 2.0 * t)
}

fn mix(a: V3, b: V3, t: f32) -> V3 {
    a + (b - a) * t
}

/// Writes TOOL_OUT; None for nonsense or no kind.
pub fn tool(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let [kind, t, x, y, z, side]: [f32; TOOL_IN] = input.get(..TOOL_IN)?.try_into().ok()?;
    let out = out.get_mut(..TOOL_OUT)?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let t = t.clamp(0.0, 1.0);
    let s = if side < 0.0 { -1.0 } else { 1.0 };
    // The other hand is the same with x turned round.
    let shoulder = v(SHOULDER.x * s, SHOULDER.y, SHOULDER.z);
    let rest = v(REST.x * s, REST.y, REST.z);
    let mut spot = v(x, y, z);
    let way = spot - shoulder;
    if way.len() > REACHES {
        spot = shoulder + way.unit_or(v(0.0, 0.0, 1.0)) * REACHES;
    }
    let hand = match kind as i32 {
        MINE => {
            // Up and back over the shoulder, then down hard through the spot, and back.
            let up = shoulder + (spot - shoulder) * 0.25 + v(1.0 * s, 7.0, -2.5);
            let up = shoulder + (up - shoulder).unit_or(v(0.0, 1.0, 0.0)) * (up - shoulder).len().min(REACHES);
            if t < 0.3 {
                mix(rest, up, smooth(t / 0.3))
            } else if t < 0.55 {
                let u = (t - 0.3) / 0.25;
                // Fast through the middle.
                mix(up, spot, u * u * (3.0 - 2.0 * u) * 0.5 + u * 0.5)
            } else {
                mix(spot, rest, smooth((t - 0.55) / 0.45))
            }
        }
        DIG => {
            // Low and ahead into the ground, a short push, and lifted out towards the body.
            let under = spot + v(0.0, -1.5, -2.0);
            let out_of = spot + v(-1.5 * s, 3.5, -3.0);
            if t < 0.35 {
                mix(rest, under, smooth(t / 0.35))
            } else if t < 0.6 {
                mix(under, spot, smooth((t - 0.35) / 0.25))
            } else if t < 0.8 {
                mix(spot, out_of, smooth((t - 0.6) / 0.2))
            } else {
                mix(out_of, rest, smooth((t - 0.8) / 0.2))
            }
        }
        PLACE => {
            // Out to the spot, set down, and back.
            let there = smooth(if t < 0.5 { t / 0.5 } else { (1.0 - t) / 0.5 });
            mix(rest, spot, there)
        }
        _ => return None,
    };
    let to = hand - shoulder;
    // From the keys into the arm's own space: x to the model's left, y down, z back.
    let [rx, ry, rz, elbow] = work_reach(v(-to.x, -to.y, -to.z), s);
    // In and out of it softly, from and back to whatever the arm was doing.
    let shows = smooth((t / 0.08).min((1.0 - t) / 0.12).min(1.0));
    out.copy_from_slice(&[rx, ry, rz, elbow, shows]);
    Some(TOOL_OUT)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::tuning::{FOREARM, UPPER_ARM};

    fn hand(o: &[f32]) -> V3 {
        let turn = |p: V3, [x, y, z]: [f32; 3]| {
            let p = v(p.x, p.y * x.cos() - p.z * x.sin(), p.y * x.sin() + p.z * x.cos());
            let p = v(p.x * y.cos() + p.z * y.sin(), p.y, p.z * y.cos() - p.x * y.sin());
            v(p.x * z.cos() - p.y * z.sin(), p.x * z.sin() + p.y * z.cos(), p.z)
        };
        let p = turn(v(0.0, UPPER_ARM + FOREARM * o[3].cos(), -FOREARM * o[3].sin()), [o[0], o[1], o[2]]);
        // Back into the keys.
        SHOULDER + v(-p.x, -p.y, -p.z)
    }

    fn at(kind: i32, t: f32, spot: V3) -> [f32; TOOL_OUT] {
        let mut out = [0.0; TOOL_OUT];
        assert_eq!(tool(&[kind as f32, t, spot.x, spot.y, spot.z, 1.0], &mut out), Some(TOOL_OUT));
        out
    }

    #[test]
    fn the_blow_lands_on_the_spot_high_or_low() {
        for spot in [v(2.0, 20.0, 8.0), v(3.0, 12.0, 7.0), v(1.0, 26.0, 6.0), v(4.0, 15.0, 30.0)] {
            let landed = (0..100).map(|i| (hand(&at(MINE, i as f32 / 100.0, spot)) - spot).len()).fold(f32::MAX, f32::min);
            let reachable = (spot - SHOULDER).len() <= REACHES;
            assert!(landed < 0.6 || !reachable && landed < (spot - SHOULDER).len() - REACHES + 0.6, "{spot:?}: {landed} px short");
            let up = at(MINE, 0.3, spot);
            assert!(hand(&up).y > hand(&at(MINE, 0.55, spot)).y, "{spot:?}: not raised before the blow");
        }
    }

    #[test]
    fn a_block_is_put_down_where_it_goes_and_every_swing_moves_smoothly() {
        let spot = v(3.0, 17.0, 6.0);
        assert!((hand(&at(PLACE, 0.5, spot)) - spot).len() < 0.6);
        for kind in [MINE, DIG, PLACE] {
            for i in 0..100 {
                let (a, b) = (hand(&at(kind, i as f32 / 100.0, spot)), hand(&at(kind, (i + 1) as f32 / 100.0, spot)));
                assert!((a - b).len() < 2.5, "kind {kind} jumps at {i}: {}", (a - b).len());
            }
            assert!(at(kind, 0.0, spot)[4] < 0.01 && at(kind, 1.0, spot)[4] < 0.01 && at(kind, 0.5, spot)[4] > 0.99);
        }
    }

    #[test]
    fn nonsense_is_refused() {
        let mut out = [0.0; TOOL_OUT];
        assert_eq!(tool(&[0.0; TOOL_IN], &mut out), None);
        assert_eq!(tool(&[1.0, f32::NAN, 0.0, 0.0, 0.0, 1.0], &mut out), None);
    }
}
