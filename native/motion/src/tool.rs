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

/// Kind (below), ticks it has been held, pitch of the look (down is positive), 1 if the bow or shield is in the right
/// hand or -1.
pub const AIM_IN: usize = 4;
/// The arm that holds the bow or shield and the other one: x, y, z and the bend of the elbow each.
pub const AIM_OUT: usize = 8;

pub const BOW: i32 = 1;
pub const SHIELD: i32 = 2;
pub const EAT: i32 = 3;
pub const DRINK: i32 = 4;
/// `t` is the draw out of CRANKED ticks.
pub const CROSSBOW: i32 = 5;
pub const CRANKED: f32 = 25.0;

/// The mouth with the head level, and the neck the head turns on.
const MOUTH: V3 = v(0.0, 25.0, 4.0);
const NECK: V3 = v(0.0, 24.0, 0.0);

/// The string hand's place at full draw, against the cheek; the ticks to draw fully, and from when a full arm
/// trembles.
const CHEEK: V3 = v(-1.5, 25.5, 2.5);
const DRAWN: f32 = 20.0;
const TREMBLES: f32 = 40.0;

fn arm(hand: V3, shoulder: V3, side: f32) -> [f32; 4] {
    let to = hand - shoulder;
    work_reach(v(-to.x, -to.y, -to.z), side)
}

/// A bow drawn or a shield raised where one looks. Writes AIM_OUT.
pub fn aim(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let [kind, t, pitch, side]: [f32; AIM_IN] = input.get(..AIM_IN)?.try_into().ok()?;
    let out = out.get_mut(..AIM_OUT)?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let s = if side < 0.0 { -1.0 } else { 1.0 };
    let pitch = pitch.clamp(-1.3, 1.3);
    let look = v(0.0, -pitch.sin(), pitch.cos());
    // The shoulders of the hand that holds and of the other one.
    let (holds, other) = (v(SHOULDER.x * s, SHOULDER.y, 0.0), v(-SHOULDER.x * s, SHOULDER.y, 0.0));
    let eye = v(0.0, 27.6, 1.0);
    let (a, b) = match kind as i32 {
        BOW => {
            // The bow arm straight out to where one looks, the string hand from the bow back to the cheek; a full draw
            // held long trembles.
            let bow = eye + look * 9.0 + v(1.0 * s, -2.0, 0.0);
            let bow = holds + (bow - holds).unit_or(look) * (bow - holds).len().min(REACHES);
            let drawn = smooth(t / DRAWN);
            let shake = ((t - TREMBLES) / 60.0).clamp(0.0, 1.0) * 0.35;
            let tremble = v((t * 1.9).sin(), (t * 2.7).cos(), 0.0) * shake;
            let cheek = v(CHEEK.x * s, CHEEK.y, CHEEK.z) + look * 1.5;
            (arm(bow + tremble, holds, s), arm(mix(bow - look * 1.0, cheek, drawn) + tremble * 0.5, other, -s))
        }
        SHIELD => {
            // The shield before the chest and face, raised with the look; the other hand ready at the side.
            let up = smooth((t / 4.0).min(1.0));
            let front = v(1.5 * s, 21.0 - 4.0 * pitch, 7.0);
            let low = v(REST.x * s, REST.y, REST.z);
            (arm(mix(low, front, up), holds, s), arm(v(-5.0 * s, 16.5, 5.0), other, -s))
        }
        EAT | DRINK => {
            // The hand up to the mouth, which tips with the head. A bite every four ticks brings it in and lets it
            // back; a drink is tipped up and held there.
            let tip = |p: V3| {
                let p = p - NECK;
                NECK + v(p.x, p.y * pitch.cos() - p.z * pitch.sin(), p.y * pitch.sin() + p.z * pitch.cos())
            };
            let up = smooth((t / 5.0).min(1.0));
            let low = v(REST.x * s, REST.y, REST.z + 2.0);
            let at = if kind as i32 == EAT {
                let bite = 0.5 - 0.5 * (t * std::f32::consts::PI / 2.0).cos();
                tip(MOUTH + v(1.0 * s, -0.5, 2.5 - 1.5 * bite))
            } else {
                let sip = 0.3 * (t * 0.7).sin();
                tip(MOUTH + v(0.8 * s, 1.0 + sip, 2.0))
            };
            let at = holds + (at - holds).unit_or(look) * (at - holds).len().min(REACHES - 0.1);
            (arm(mix(low, at, up), holds, s), arm(v(-REST.x * s, REST.y, REST.z), other, -s))
        }
        CROSSBOW => {
            // Nose down with a foot in the stirrup: the holding hand keeps the stock low and ahead, the other pulls
            // the string up from it to the chest, slower as it gets harder.
            let down = smooth((t / 4.0).min(1.0));
            let stock = mix(v(REST.x * s, REST.y, REST.z), v(3.0 * s, 15.0, 4.0), down);
            let pulled = ((t - 4.0) / (CRANKED - 4.0)).clamp(0.0, 1.0).sqrt();
            let string = mix(v(-2.0 * s, 15.0, 4.5), v(-1.0 * s, 20.0, 5.0), pulled);
            let string = mix(v(-REST.x * s, REST.y, REST.z), string, down);
            (arm(stock, holds, s), arm(string, other, -s))
        }
        _ => return None,
    };
    out[..4].copy_from_slice(&a);
    out[4..].copy_from_slice(&b);
    Some(AIM_OUT)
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

    fn aimed(kind: i32, t: f32, pitch: f32) -> [f32; AIM_OUT] {
        let mut out = [0.0; AIM_OUT];
        assert_eq!(aim(&[kind as f32, t, pitch, 1.0], &mut out), Some(AIM_OUT));
        out
    }

    #[test]
    fn food_goes_to_the_mouth_and_follows_the_head() {
        for kind in [EAT, DRINK] {
            for pitch in [-0.6, 0.0, 0.8] {
                let p = NECK + {
                    let m = MOUTH - NECK;
                    v(m.x, m.y * f32::cos(pitch) - m.z * f32::sin(pitch), m.y * f32::sin(pitch) + m.z * f32::cos(pitch))
                };
                let near = (10..40).map(|t| (hand(&aimed(kind, t as f32, pitch)) - p).len()).fold(0.0, f32::max);
                assert!(near < 4.5, "kind {kind} pitch {pitch}: {near} px from the mouth");
            }
            assert!(hand(&aimed(kind, 0.0, 0.0)).y < 17.0, "it starts from the side");
            for t in 0..60 {
                let (a, b) = (hand(&aimed(kind, t as f32 * 0.5, 0.2)), hand(&aimed(kind, (t + 1) as f32 * 0.5, 0.2)));
                assert!((a - b).len() < 2.5, "kind {kind} jumps at {t}");
            }
        }
        // Each bite comes in closer than the hand waits.
        let bite = |t: f32| (hand(&aimed(EAT, t, 0.0)) - MOUTH).len();
        assert!(bite(10.0) + 0.8 < bite(8.0));
    }

    #[test]
    fn a_crossbow_is_spanned_with_the_string_pulled_up_to_the_chest() {
        let other = |o: &[f32; AIM_OUT]| {
            let mut a = [0.0; 4];
            a.copy_from_slice(&o[4..]);
            // The other arm is the mirror of a right one.
            let p = hand(&[a[0], -a[1], -a[2], a[3]]);
            v(-p.x, p.y, p.z)
        };
        let (start, end) = (other(&aimed(CROSSBOW, 4.0, 0.0)), other(&aimed(CROSSBOW, CRANKED, 0.0)));
        assert!(end.y > start.y + 4.0, "the string goes up: {start:?} to {end:?}");
        let stock = hand(&aimed(CROSSBOW, 10.0, 0.0));
        assert!(stock.y < 16.0, "the stock stays low: {stock:?}");
        for t in 0..60 {
            let (a, b) = (other(&aimed(CROSSBOW, t as f32 * 0.5, 0.0)), other(&aimed(CROSSBOW, (t + 1) as f32 * 0.5, 0.0)));
            assert!((a - b).len() < 2.5, "jumps at {t}");
        }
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
    fn the_string_comes_back_to_the_cheek_and_a_long_draw_trembles() {
        let run = |t: f32| {
            let mut out = [0.0; AIM_OUT];
            assert_eq!(aim(&[BOW as f32, t, 0.0, -1.0], &mut out), Some(AIM_OUT));
            out
        };
        // A left-handed bow: the string is drawn with the right hand, whose shoulder the test's hand() knows.
        let cheek = v(-CHEEK.x, CHEEK.y, CHEEK.z) + v(0.0, 0.0, 1.5);
        assert!((hand(&run(30.0)[4..]) - cheek).len() < 0.8, "not at the cheek: {:?}", hand(&run(30.0)[4..]));
        assert!((hand(&run(0.0)[4..]) - cheek).len() > 2.5, "drawn before it starts");
        let still = (hand(&run(30.0)[4..]) - hand(&run(31.0)[4..])).len();
        let shaking = (0..20).map(|i| (hand(&run(120.0 + i as f32)[4..]) - hand(&run(121.0 + i as f32)[4..])).len()).fold(0.0, f32::max);
        assert!(shaking > still + 0.1, "a long draw stays still: {still} {shaking}");
    }

    #[test]
    fn nonsense_is_refused() {
        let mut out = [0.0; TOOL_OUT];
        assert_eq!(tool(&[0.0; TOOL_IN], &mut out), None);
        assert_eq!(tool(&[1.0, f32::NAN, 0.0, 0.0, 0.0, 1.0], &mut out), None);
    }
}
