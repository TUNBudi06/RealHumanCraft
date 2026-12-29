//! Where knees, hips and elbows have to be so that a foot or a hand ends where it should.

use crate::tuning::{ELBOWS, FOREARM, HOLD_ELBOWS, LEG, UPPER_ARM};
use rhc_core::math::{v, V3};
use std::f32::consts::PI;

/// Bends a standing leg so the foot is `lift` pixels higher, still under the hip: (hip, knee).
pub fn stand(lift: f32) -> (f32, f32) {
    let angle = (1.0 - lift.clamp(0.0, LEG * 0.85) / LEG).acos();
    (-angle, 2.0 * angle)
}

/// How far below the hip the foot is.
pub fn reach_down(hip: f32, knee: f32) -> f32 {
    (hip.cos() + (hip + knee).cos()) * LEG / 2.0
}

/// Turns an arm so its hand is at `to`, measured from the shoulder: (x, z, elbow). Too far away it points there.
pub fn reach(to: [f32; 3]) -> (f32, f32, f32) {
    let [x, y, z] = to;
    let far = (x * x + y * y + z * z).sqrt().max(1e-3);
    let d = far.clamp(FOREARM - UPPER_ARM + 0.5, FOREARM + UPPER_ARM - 0.01);
    let elbow = ((d * d - UPPER_ARM * UPPER_ARM - FOREARM * FOREARM) / (2.0 * UPPER_ARM * FOREARM)).clamp(-1.0, 1.0).acos();
    // The elbow stays behind the line from shoulder to hand.
    let behind = (FOREARM * elbow.sin()).atan2(UPPER_ARM + FOREARM * elbow.cos());
    ((z / far).clamp(-1.0, 1.0).asin() + behind, (-x).atan2(y), elbow)
}

/// The same for work anywhere around the body, with the elbow down, back and a little outward: (x, y, z, elbow).
/// `side` is 1 for the right arm and -1 for the left one.
pub fn work_reach(to: V3, side: f32) -> [f32; 4] {
    reach_with(to, side, ELBOWS)
}

/// For a hand that holds something up to be seen: (x, y, z, elbow).
pub fn hold_reach(to: V3, side: f32) -> [f32; 4] {
    reach_with(to, side, HOLD_ELBOWS)
}

/// The same with the elbow anywhere.
pub fn reach_with(to: V3, side: f32, elbows: [f32; 3]) -> [f32; 4] {
    let way = to.unit_or(v(0.0, 1.0, 0.0));
    let d = to.len().clamp(FOREARM - UPPER_ARM + 0.5, FOREARM + UPPER_ARM - 0.01);
    let elbow = ((d * d - UPPER_ARM * UPPER_ARM - FOREARM * FOREARM) / (2.0 * UPPER_ARM * FOREARM)).clamp(-1.0, 1.0).acos();
    let off = (FOREARM * elbow.sin()).atan2(UPPER_ARM + FOREARM * elbow.cos());
    let pole = v(elbows[0] * side, elbows[1], elbows[2]);
    let aside = (pole - way * pole.dot(way)).unit_or(v(0.0, 0.0, 1.0));
    // The upper arm leaves the line towards the elbow; the forearm bends to the arm's own front, back to the line.
    let down = way * off.cos() + aside * off.sin();
    let back = aside * off.cos() - way * off.sin();
    let right = down.cross(back);
    // Minecraft turns around x first, then y, then z.
    let turn = (-right.z).clamp(-1.0, 1.0).asin();
    let first = [down.z.atan2(back.z), turn, right.y.atan2(right.x)];
    let wrap = |a: f32| {
        if a > PI {
            a - 2.0 * PI
        } else if a <= -PI {
            a + 2.0 * PI
        } else {
            a
        }
    };
    // Every turn has two sets of angles; the calmer one blends better.
    let second = [wrap(first[0] + PI), wrap(PI - turn), wrap(first[2] + PI)];
    let size = |a: &[f32; 3]| a.iter().map(|x| x.abs()).sum::<f32>();
    let [x, y, z] = if size(&first) <= size(&second) { first } else { second };
    [x, y, z, elbow]
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_working_hand_arrives_and_its_elbow_stays_out_of_the_body() {
        let turn = |p: V3, [x, y, z]: [f32; 3]| {
            let p = v(p.x, p.y * x.cos() - p.z * x.sin(), p.y * x.sin() + p.z * x.cos());
            let p = v(p.x * y.cos() + p.z * y.sin(), p.y, p.z * y.cos() - p.x * y.sin());
            v(p.x * z.cos() - p.y * z.sin(), p.x * z.sin() + p.y * z.cos(), p.z)
        };
        for to in [v(4.0, 6.0, -3.0), v(6.0, 2.0, -4.0), v(-1.5, 7.5, -1.0), v(-1.5, -6.0, -3.6), v(3.0, -3.0, -6.0), v(7.0, 3.0, -4.0)] {
            let [x, y, z, elbow] = work_reach(to, 1.0);
            let hand = turn(v(0.0, UPPER_ARM + FOREARM * elbow.cos(), -FOREARM * elbow.sin()), [x, y, z]);
            assert!((hand - to).len() < 0.02 || to.len() > 9.0, "{to:?} {hand:?}");
            let joint = turn(v(0.0, UPPER_ARM, 0.0), [x, y, z]);
            assert!(joint.z >= to.z.min(0.0) - 0.1 && joint.x < to.x.max(0.0) + 0.5, "{to:?} elbow {joint:?}");
        }
    }

    /// The hand as Minecraft turns the arm: first the elbow, then around x, then around z.
    fn hand((x, z, elbow): (f32, f32, f32)) -> [f32; 3] {
        let (y1, z1) = (UPPER_ARM + FOREARM * elbow.cos(), -FOREARM * elbow.sin());
        let (y2, z2) = (y1 * x.cos() - z1 * x.sin(), y1 * x.sin() + z1 * x.cos());
        [-y2 * z.sin(), y2 * z.cos(), z2]
    }

    #[test]
    fn the_hand_arrives() {
        for to in [[4.0, 4.0, -3.0], [6.0, 2.0, -1.0], [-3.0, 6.0, 2.0], [0.5, 8.0, -1.0], [5.0, -4.0, -4.0]] {
            let at = hand(reach(to));
            let off: f32 = at.iter().zip(to).map(|(a, b)| (a - b).powi(2)).sum::<f32>().sqrt();
            assert!(off < 0.02, "{to:?} {at:?}");
        }
        let far = hand(reach([0.0, 30.0, 0.0]));
        assert!((far[1] - UPPER_ARM - FOREARM).abs() < 0.05, "points there: {far:?}");
    }

    #[test]
    fn a_raised_foot_stays_under_the_hip() {
        for lift in [0.0, 3.0, 8.5] {
            let (hip, knee) = stand(lift);
            assert!((reach_down(hip, knee) - (LEG - lift)).abs() < 0.01);
            assert!((hip.sin() + (hip + knee).sin()).abs() < 1e-4);
        }
    }
}
