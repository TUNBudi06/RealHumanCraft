//! Where knees, hips and elbows have to be so that a foot or a hand ends where it should.

use crate::tuning::{FOREARM, LEG, UPPER_ARM};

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

#[cfg(test)]
mod tests {
    use super::*;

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
