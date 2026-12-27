//! What makes a body look alive between its recorded animations: breath, weight, swing, feet on uneven ground and a
//! hand that finds its target. Only for the eye; the server never sees any of it.

mod limbs;
mod mover;
mod pose;
mod spring;
mod tuning;

use mover::Mover;
pub use pose::POSE;
use std::collections::HashMap;

/// See Motion.java for the order of the numbers.
pub const INPUT: usize = 22;
pub const OUTPUT: usize = 25;

/// Everyone in view, by the number of their entity.
#[derive(Default)]
pub struct Crowd {
    movers: HashMap<i32, Mover>,
}

impl Crowd {
    /// Moves everyone in the batch one tick ahead and forgets everyone else. Returns the floats written.
    pub fn tick(&mut self, input: &[f32], output: &mut [f32]) -> Option<usize> {
        let count = input.len() / INPUT;
        let output = output.get_mut(..count * OUTPUT)?;
        for (i, o) in input.chunks_exact(INPUT).zip(output.chunks_exact_mut(OUTPUT)) {
            let id = i[0] as i32;
            self.movers.entry(id).or_insert_with(|| Mover::new(id)).tick(i, o);
        }
        self.movers.retain(|_, m| std::mem::take(&mut m.seen));
        Some(output.len())
    }

    /// Smooths the pose of one body for the picture at `time` in seconds; false for someone `tick` doesn't know.
    pub fn show(&mut self, id: i32, key: i32, time: f64, pose: &mut [f32]) -> Option<bool> {
        let pose = pose.try_into().ok()?;
        let Some(m) = self.movers.get_mut(&id) else { return Some(false) };
        let random = m.between((0.0, 1.0));
        m.pose.show(key, time, random, pose);
        Some(true)
    }

    pub fn clear(&mut self) {
        self.movers.clear();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn body(id: f32) -> [f32; INPUT] {
        let mut b = [0.0; INPUT];
        (b[0], b[1], b[20]) = (id, 1.0, 1.0);
        b
    }

    fn run(crowd: &mut Crowd, body: &[f32; INPUT], ticks: usize) -> Vec<[f32; OUTPUT]> {
        (0..ticks)
            .map(|_| {
                let mut out = [0.0; OUTPUT];
                assert_eq!(crowd.tick(body, &mut out), Some(OUTPUT));
                assert!(out.iter().all(|x| x.is_finite()));
                out
            })
            .collect()
    }

    #[test]
    fn someone_standing_breathes_and_shifts_but_never_like_the_next_one() {
        let a = run(&mut Crowd::default(), &body(1.0), 600);
        let b = run(&mut Crowd::default(), &body(2.0), 600);
        let span = |all: &[[f32; OUTPUT]], k: usize| {
            all.iter().map(|o| o[k]).fold(f32::MIN, f32::max) - all.iter().map(|o| o[k]).fold(f32::MAX, f32::min)
        };
        assert!(span(&a, 0) > 0.01, "breathes");
        assert!(span(&a, 1) > 0.02 && span(&a, 1) < 0.15, "shifts weight {}", span(&a, 1));
        let differs = a.iter().zip(&b).filter(|(a, b)| (a[0] - b[0]).abs() > 0.003).count();
        assert!(differs > 200, "{differs}");
    }

    #[test]
    fn a_foot_on_the_lower_step_lowers_the_body_and_bends_the_other_knee() {
        let mut stairs = body(3.0);
        stairs[14] = -0.5;
        let o = run(&mut Crowd::default(), &stairs, 60)[59];
        assert!((o[19] - 0.5 * tuning::PIXELS).abs() < 0.3, "drop {}", o[19]);
        assert!(o[18] > 1.5 && o[16] < 0.4, "left knee {} right knee {}", o[18], o[16]);
    }

    #[test]
    fn a_walking_foot_stays_near_the_ground() {
        let mut crowd = Crowd::default();
        let mut b = body(8.0);
        (b[2], b[7]) = (0.216, 0.86);
        let mut gap = (f32::MAX, f32::MIN);
        for tick in 0..80 {
            b[6] = tick as f32 * 0.86;
            let o = run(&mut crowd, &b, 1)[0];
            let swing = (b[6] * tuning::GAIT).cos() * tuning::SWING * b[7];
            let foot = |sign: f32, k: usize| limbs::reach_down(sign * swing + o[k], o[k + 1]) + o[19] - tuning::LEG;
            let lowest = foot(1.0, 15).max(foot(-1.0, 17));
            if tick > 30 {
                gap = (gap.0.min(lowest), gap.1.max(lowest));
            }
        }
        assert!(gap.0 > -2.5 && gap.1 < 1.0, "{gap:?}");
        let knee = run(&mut crowd, &b, 1)[0][16];
        assert!(knee < 1.4, "{knee}");
    }

    #[test]
    fn a_landing_bends_both_knees_and_a_limp_arm_swings_longer() {
        let mut crowd = Crowd::default();
        let mut b = body(4.0);
        (b[4], b[20], b[10]) = (-0.6, 0.0, 1.0);
        run(&mut crowd, &b, 10);
        (b[4], b[20]) = (0.0, 1.0);
        let after = run(&mut crowd, &b, 40);
        assert!(after[..8].iter().any(|o| o[16] > 0.6 && o[18] > 0.6), "knees give way");
        assert!(after[39][16] < 0.4, "and straighten");
        let mut b = body(5.0);
        b[10] = 1.0;
        run(&mut crowd, &b, 10);
        b[2] = 0.25;
        let swing = run(&mut crowd, &b, 40);
        let late = |k: usize| swing[15..].iter().map(|o| o[k].abs()).fold(0.0, f32::max);
        assert!(late(7) > 2.0 * late(10), "limp {} sound {}", late(7), late(10));
    }

    #[test]
    fn a_pose_ends_softly_and_a_missing_body_is_forgotten() {
        let mut crowd = Crowd::default();
        let mut b = body(6.0);
        b[14] = -0.5;
        run(&mut crowd, &b, 40);
        b[1] = 0.0;
        let out = run(&mut crowd, &b, 30);
        assert!(out[0][19] > 5.0, "no jump: {}", out[0][19]);
        assert!(out[29].iter().take(20).all(|x| x.abs() < 0.05), "{:?}", out[29]);
        run(&mut crowd, &body(7.0), 1);
        assert_eq!(crowd.movers.len(), 1);
    }
}
