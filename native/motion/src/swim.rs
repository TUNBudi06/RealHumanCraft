//! In water and in the air: treading water, swimming a crawl, gliding on wings and hovering in flight. Each is a
//! rhythm of the arms and legs that follows speed and tiredness, with a beat of its own for each body, so no two
//! swimmers move together. Angles are those of Minecraft's model parts: around x, y and z, and the bend of elbow or knee.

use std::f32::consts::{FRAC_PI_2, PI};

/// Mode, ticks, blocks a tick of speed, pitch of the look (down is positive), seed, how tired (0 to 1).
pub const SWIM_IN: usize = 6;
/// Right arm, left arm, right leg, left leg (x, y, z, bend each), then the head's pitch.
pub const SWIM_OUT: usize = 17;

pub const TREAD: i32 = 1;
pub const CRAWL: i32 = 2;
pub const GLIDE: i32 = 3;
pub const HOVER: i32 = 4;
pub const FLY: i32 = 5;

#[derive(Clone, Copy, Default)]
struct Limb {
    x: f32,
    y: f32,
    z: f32,
    bend: f32,
}

fn limb(x: f32, y: f32, z: f32, bend: f32) -> Limb {
    Limb { x, y, z, bend }
}

/// Writes SWIM_OUT; None for nonsense or no mode.
pub fn swim(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let [mode, t, speed, pitch, seed, tired]: [f32; SWIM_IN] = input.get(..SWIM_IN)?.try_into().ok()?;
    let out = out.get_mut(..SWIM_OUT)?;
    if !input.iter().all(|x| x.is_finite()) {
        return None;
    }
    let (speed, tired, pitch) = (speed.clamp(0.0, 2.0), tired.clamp(0.0, 1.0), pitch.clamp(-FRAC_PI_2, FRAC_PI_2));
    // Everyone's own beat.
    let own = 0.9 + 0.2 * (seed * 91.7).sin().abs();
    let start = seed * 17.0;
    let (arms, legs, head) = match mode as i32 {
        TREAD => {
            // Sculling: hands sweep out and in just under the surface; the legs pedal under the body.
            let p = t * 0.22 * own * (1.0 + 0.5 * tired) + start;
            let sweep = p.sin();
            let arm = |s: f32| limb(-0.55 + 0.1 * sweep, 0.35 * s * sweep, s * (0.75 + 0.3 * sweep), 0.6 + 0.2 * sweep.abs());
            let pedal = |off: f32| {
                let q = (p * 1.3 + off).sin();
                limb(-0.35 + 0.45 * q, 0.0, 0.0, 0.55 + 0.55 * q.max(0.0))
            };
            ([arm(1.0), arm(-1.0)], [pedal(0.0), pedal(PI)], -0.25 - 0.15 * tired)
        }
        CRAWL => {
            // A front crawl: each arm reaches ahead, pulls under the body to the hip and comes back over the water,
            // the elbow high; the legs kick from the hips, three to a stroke.
            let pace = (0.16 + 0.55 * speed.min(0.4)) * own * (1.0 - 0.3 * tired);
            let p = t * pace + start;
            let arm = |off: f32, s: f32| {
                let q = p + off;
                let over = q.sin().max(0.0);
                limb(-FRAC_PI_2 - FRAC_PI_2 * q.cos(), 0.0, s * (0.15 + 0.35 * over), 0.25 + 1.1 * over)
            };
            let kick = |off: f32| {
                let q = (3.0 * p + off).sin();
                limb(0.3 * q, 0.0, 0.0, 0.2 + 0.25 * q.max(0.0))
            };
            // A breath to the side every other stroke: the face turns up out of the water.
            let breath = ((p * 0.5).sin() - 0.6).max(0.0) * 2.5;
            ([arm(0.0, 1.0), arm(PI, -1.0)], [kick(0.0), kick(PI)], -0.2 - 0.4 * breath)
        }
        GLIDE => {
            // Arms back and a little out like wings, drawn in on a dive; legs together, trembling in the wind.
            let dive = (pitch / 1.2).clamp(0.0, 1.0);
            let wind = 0.04 * (t * 1.7 + start).sin() * (0.4 + speed.min(2.0));
            let arm = |s: f32| limb(0.35 + 0.25 * dive, 0.0, s * (0.45 - 0.3 * dive) + wind * s, 0.15);
            let leg = |s: f32| limb(0.05 + wind, 0.0, s * 0.04, 0.05);
            ([arm(1.0), arm(-1.0)], [leg(1.0), leg(-1.0)], -0.5 * (1.0 - dive))
        }
        HOVER | FLY => {
            // Held up with nothing under the feet: the legs hang loose and sway, and trail back as it goes.
            let goes = if mode as i32 == FLY { (speed / 0.6).clamp(0.0, 1.0) } else { 0.0 };
            let sway = (t * 0.07 + start).sin();
            let arm = |s: f32| limb(0.05 + 0.35 * goes + 0.05 * sway, 0.0, s * (0.15 + 0.05 * sway), 0.25);
            let leg = |s: f32, off: f32| limb(0.1 + 0.35 * goes + 0.08 * (t * 0.07 + start + off).sin(), 0.0, s * 0.05, 0.35 + 0.15 * goes);
            ([arm(1.0), arm(-1.0)], [leg(1.0, 0.0), leg(-1.0, 1.3)], 0.0)
        }
        _ => return None,
    };
    for (i, l) in [arms[0], arms[1], legs[0], legs[1]].into_iter().enumerate() {
        out[i * 4..i * 4 + 4].copy_from_slice(&[l.x, l.y, l.z, l.bend]);
    }
    out[16] = head;
    Some(SWIM_OUT)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn at(mode: i32, t: f32, speed: f32, seed: f32) -> [f32; SWIM_OUT] {
        let mut out = [0.0; SWIM_OUT];
        assert_eq!(swim(&[mode as f32, t, speed, 0.3, seed, 0.0], &mut out), Some(SWIM_OUT));
        out
    }

    #[test]
    fn every_mode_moves_smoothly_and_never_the_same_for_two() {
        for mode in [TREAD, CRAWL, GLIDE, HOVER, FLY] {
            for t in 0..400 {
                let (a, b) = (at(mode, t as f32, 0.2, 0.3), at(mode, t as f32 + 1.0, 0.2, 0.3));
                for k in 0..SWIM_OUT {
                    assert!((a[k] - b[k]).abs() < 0.7, "mode {mode} part {k} jumps at {t}: {} {}", a[k], b[k]);
                }
            }
            assert!(at(mode, 50.0, 0.2, 0.3) != at(mode, 50.0, 0.2, 0.8), "mode {mode}: two bodies move as one");
        }
    }

    #[test]
    fn in_a_crawl_the_arms_take_turns_and_go_all_the_way_round() {
        let mut ahead = 0;
        for t in 0..200 {
            let o = at(CRAWL, t as f32, 0.2, 0.1);
            if o[0] < -2.5 && o[4] > -0.8 || o[4] < -2.5 && o[0] > -0.8 {
                ahead += 1;
            }
        }
        assert!(ahead > 20, "the arms never take turns: {ahead}");
        let span = (0..200).map(|t| at(CRAWL, t as f32, 0.2, 0.1)[0]).fold((f32::MAX, f32::MIN), |(lo, hi), x| (lo.min(x), hi.max(x)));
        assert!(span.0 < -3.0 && span.1 > -0.2, "a short stroke: {span:?}");
    }

    #[test]
    fn a_faster_swimmer_strokes_faster() {
        let strokes = |speed: f32| (1..400).filter(|&t| at(CRAWL, t as f32 - 1.0, speed, 0.2)[0] > -0.5 && at(CRAWL, t as f32, speed, 0.2)[0] <= -0.5).count();
        assert!(strokes(0.35) > strokes(0.02), "{} {}", strokes(0.35), strokes(0.02));
    }

    #[test]
    fn nonsense_is_refused() {
        let mut out = [0.0; SWIM_OUT];
        assert_eq!(swim(&[0.0; SWIM_IN], &mut out), None);
        assert_eq!(swim(&[1.0, f32::NAN, 0.0, 0.0, 0.0, 0.0], &mut out), None);
    }
}
