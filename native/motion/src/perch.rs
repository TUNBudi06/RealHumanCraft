//! Up a ledge, hanging from it, and on a seat. Java moves the body; here is only how it holds itself on the way.
//! Down and back are in pixels, angles in radians, legs forward and arms forward are negative.

/// Hips down, hips back, lean forward, hip and knee right then left, how much the hands hold the rim, both arms
/// forward, their elbows, out to the side, and the head.
pub const PERCH_OUT: usize = 12;
const CLIMB: u8 = 1;
const HANG: u8 = 2;
const SIT: u8 = 4;

/// What Java hands over.
pub struct Body {
    pub kind: u8,
    /// Ticks into it: of a fresh climb (0 to 40), since taking hold, or since starting down or up.
    pub ticks: f32,
    /// Seconds, for breath and small movements.
    pub clock: f32,
    pub weak: f32,
    /// Blocks the ground drops ahead of a seat.
    pub depth: f32,
    /// Whether the hands are going along the rim.
    pub moving: bool,
}

/// Ticks down onto a seat, and how much longer for the weak; as Perch.java.
const SITS: f32 = 16.0;
const WEAKLY: f32 = 14.0;

/// Time, then the first nine outputs: the foot finds a hold, pushes, the other one, belly over, knee up, stand.
const CLIMBING: [[f32; 9]; 10] = [
    [0.0, 0.0, 0.0, 0.0, -0.1, 0.3, -0.1, 0.3, 0.0],
    [4.0, 1.5, 0.5, 0.12, -0.5, 1.0, -0.2, 0.7, 1.0],
    [9.0, 0.5, 1.2, 0.12, -0.8, 1.6, 0.05, 0.25, 1.0],
    [14.0, 4.0, 1.0, 0.35, -0.1, 0.35, -0.8, 1.6, 1.0],
    [20.0, 9.5, 1.0, 0.95, -0.3, 0.9, -0.2, 0.7, 1.0],
    [25.0, 10.0, 0.5, 1.25, 0.3, 0.5, 0.15, 0.9, 1.0],
    [30.0, 7.5, 0.0, 0.9, -1.6, 2.1, 0.35, 0.6, 0.9],
    [35.0, 4.0, 0.5, 0.45, -0.8, 1.3, -0.15, 0.7, 0.3],
    [38.0, 1.0, 0.2, 0.15, -0.2, 0.4, -0.05, 0.25, 0.0],
    [40.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
];

fn smooth(t: f32) -> f32 {
    let t = t.clamp(0.0, 1.0);
    t * t * (3.0 - 2.0 * t)
}

/// Through the keys without stopping at each.
fn keyed(t: f32) -> [f32; 8] {
    let t = t.clamp(0.0, 40.0);
    let i = CLIMBING.iter().rposition(|k| k[0] <= t).unwrap_or(0).min(CLIMBING.len() - 2);
    let (a, b) = (&CLIMBING[i], &CLIMBING[i + 1]);
    let before = &CLIMBING[i.saturating_sub(1)];
    let after = &CLIMBING[(i + 2).min(CLIMBING.len() - 1)];
    let span = b[0] - a[0];
    let s = (t - a[0]) / span;
    std::array::from_fn(|n| {
        let n = n + 1;
        let slope = |x: &[f32; 9], y: &[f32; 9]| (y[n] - x[n]) / (y[0] - x[0]).max(1.0) * span;
        let (m0, m1) = (slope(before, b), slope(a, after));
        let (s2, s3) = (s * s, s * s * s);
        (2.0 * s3 - 3.0 * s2 + 1.0) * a[n] + (s3 - 2.0 * s2 + s) * m0 + (-2.0 * s3 + 3.0 * s2) * b[n] + (s3 - s2) * m1
    })
}

fn mix(a: f32, b: f32, t: f32) -> f32 {
    a + (b - a) * t
}

pub fn perch(b: &Body) -> [f32; PERCH_OUT] {
    let mut o = [0.0; PERCH_OUT];
    let breath = (b.clock * 1.9).sin();
    match b.kind {
        CLIMB => {
            o[..8].copy_from_slice(&keyed(b.ticks));
            o[11] = -0.3 * o[2].min(1.0);
        }
        HANG => {
            // The body swings in under the hands and comes to rest, never quite still.
            let swing = (-b.ticks / 22.0).exp() * (b.ticks / 4.0).sin();
            let step = if b.moving { (b.clock * 7.0).sin() } else { 0.0 };
            let idle = (b.clock * 0.9).sin();
            o = [
                0.3 * breath,
                0.8 - 1.2 * swing,
                0.04 + 0.12 * swing + 0.015 * breath,
                -0.25 + 0.45 * swing + 0.05 * idle - 0.3 * step.max(0.0),
                0.55 + 0.2 * swing + 0.4 * step.max(0.0) + 0.08 * b.weak * breath,
                -0.05 + 0.35 * swing - 0.04 * idle - 0.3 * (-step).max(0.0),
                0.25 + 0.15 * swing + 0.4 * (-step).max(0.0),
                1.0,
                -2.9,
                0.0,
                0.0,
                0.05 + 0.25 * b.weak + 0.03 * breath,
            ];
        }
        _ => {
            let takes = SITS + WEAKLY * b.weak;
            let t = b.ticks / takes;
            let p = if b.kind == SIT { t.min(1.0) } else { (1.0 - t).max(0.0) };
            let down = smooth(p);
            // Weight goes forward over the feet first, and the body settles once it is down.
            let over = (p.clamp(0.0, 1.0) * std::f32::consts::PI).sin();
            let settled = if b.kind == SIT { (b.ticks - takes).max(0.0) } else { 0.0 };
            let bounce = if settled > 0.0 { (-settled / 5.0).exp() * (settled / 2.5).sin() } else { 0.0 };
            let shift = (b.clock * 0.45).sin();
            // Hips, knees, arms, elbows, out, lean: on the floor, with feet a step below, and legs hanging.
            let (hr, kr, hl, kl, arm, elbow, out, lean) = if b.depth < 0.25 {
                (-1.55, 0.15, -2.1, 1.8, 0.5, -0.05, 0.12, -0.2)
            } else if b.depth < 0.75 {
                (-1.2, 1.15, -1.3, 1.3, -0.3, -0.45, 0.0, 0.12)
            } else {
                let swing = (b.clock * 1.7).sin();
                (-1.5, 1.45 + 0.22 * swing, -1.5, 1.45 - 0.22 * swing, 0.25, -0.05, 0.2, 0.05)
            };
            o = [
                10.0 * down + 0.7 * bounce,
                0.0,
                lean * down + (0.45 + 0.35 * b.weak) * over + 0.02 * breath * down + 0.035 * shift * down,
                mix(0.0, hr, down) - 0.25 * over,
                mix(0.0, kr, down) + 0.5 * over,
                mix(0.0, hl, down) - 0.15 * over,
                mix(0.0, kl, down) + 0.6 * over,
                0.0,
                // Anyone weak puts their hands down behind to let themselves onto it, and to push off again.
                mix(arm * down - 0.35 * over, 0.9, over * b.weak),
                elbow * down * (1.0 - over * b.weak),
                out * down + 0.15 * over * b.weak,
                -0.15 * over + 0.04 * breath * down + 0.05 * (b.clock * 0.23).sin() * down,
            ];
        }
    }
    o
}

#[cfg(test)]
mod tests {
    use super::*;

    fn at(kind: u8, ticks: f32, weak: f32, depth: f32) -> [f32; PERCH_OUT] {
        perch(&Body { kind, ticks, clock: ticks / 20.0, weak, depth, moving: false })
    }

    #[test]
    fn a_climb_holds_the_rim_and_ends_standing_without_a_jerk() {
        assert!(at(CLIMB, 12.0, 0.0, 0.0)[7] > 0.95, "no hands on the rim");
        assert!(at(CLIMB, 40.0, 0.0, 0.0)[..8].iter().all(|x| x.abs() < 0.01), "not standing at the end");
        let mut last = at(CLIMB, 0.0, 0.0, 0.0);
        for i in 1..=160 {
            let now = at(CLIMB, i as f32 / 4.0, 0.0, 0.0);
            for n in 0..PERCH_OUT {
                assert!((now[n] - last[n]).abs() < if n < 2 { 1.0 } else { 0.2 }, "jerk at {i} in {n}");
            }
            last = now;
        }
    }

    #[test]
    fn sitting_comes_down_slower_for_the_weak_and_never_freezes() {
        assert!((at(SIT, SITS + 40.0, 0.0, 0.0)[0] - 10.0).abs() < 0.1);
        assert!(at(SIT, SITS, 1.0, 0.0)[0] < 8.0, "the weak got down as fast");
        assert!(at(SIT, 100.0, 0.0, 1.0) != at(SIT, 110.0, 0.0, 1.0));
        assert!(at(5, SITS + 1.0, 0.0, 1.0)[0].abs() < 0.01, "still down after getting up");
        assert!(at(HANG, 200.0, 0.0, 0.0) != at(HANG, 210.0, 0.0, 0.0));
    }
}
