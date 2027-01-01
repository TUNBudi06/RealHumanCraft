//! What makes a body look alive between its recorded animations: breath, weight, swing, feet on uneven ground and a
//! hand that finds its target. Only for the eye; the server never sees any of it.

mod climb;
pub use climb::CLIMB_OUT;
mod crouch;
mod fall;
mod gait;
mod hobble;
mod limbs;
pub use limbs::hold_reach;
mod mover;
mod perch;
mod pick;
pub use perch::{perch, Body as Perching, PERCH_OUT};
mod pose;
mod slip;
pub use slip::{slip, SLIP_IN, SLIP_OUT};
mod spring;
mod strike;
mod swim;
mod tool;
pub use pick::{pick, PICK_IN, PICK_OUT};
pub use tool::{aim, tool, AIM_IN, AIM_OUT, TOOL_IN, TOOL_OUT};
pub use swim::{swim, SWIM_IN, SWIM_OUT};
mod tuning;
mod weak;
mod work;

pub use gait::{gait, GAIT_IN, GAIT_OUT};
use mover::Mover;
pub use pose::POSE;
pub use strike::{stick, strike, STRIKE_IN, STRIKE_OUT};
use rhc_pace::wide::wide;
use std::collections::HashMap;
pub use work::{done, work, Kind, WORK_IN, WORK_OUT};

/// See Motion.java for the order of the numbers.
pub const INPUT: usize = 42;
pub const OUTPUT: usize = CLIMB + CLIMB_OUT;
/// Where the numbers on climbing begin; see native/motion/src/climb.rs.
pub const CLIMB: usize = hobble::CRAWL + hobble::CRAWL_OUT + crouch::CROUCH_OUT;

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
        wide(|| {
            for (i, o) in input.chunks_exact(INPUT).zip(output.chunks_exact_mut(OUTPUT)) {
                let id = i[0] as i32;
                self.movers.entry(id).or_insert_with(|| Mover::new(id)).tick(i, o);
            }
        });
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

/// People who walk, to find out how fast this computer is: each call moves all of them by one tick.
pub fn rehearse(count: usize) -> impl FnMut() {
    let mut crowd = Crowd::default();
    let mut input = vec![0.0; count * INPUT];
    let mut output = vec![0.0; count * OUTPUT];
    move || {
        for (id, body) in input.chunks_exact_mut(INPUT).enumerate() {
            (body[0], body[1], body[2], body[20]) = (id as f32, 1.0, 0.2, 1.0);
            (body[6], body[7]) = ((body[6] + 0.6) % 100.0, 0.8);
        }
        std::hint::black_box(crowd.tick(&input, &mut output));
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
    fn on_a_ladder_the_hands_take_the_rungs_and_let_go_at_the_top() {
        let mut crowd = Crowd::default();
        let mut climbs = body(4.0);
        (climbs[4], climbs[20], climbs[34], climbs[35]) = (0.12, 0.0, 1.0, 0.4);
        let all = run(&mut crowd, &climbs, 60);
        let last = all.last().unwrap();
        assert!(last[CLIMB] > 0.9 && (last[CLIMB + 17] - 0.4).abs() < 1e-6, "turns to the wall");
        let reach = all[20..].iter().map(|o| o[CLIMB + 4]).fold(0.0, f32::min);
        assert!(reach < -2.0, "a hand goes over the head: {reach}");
        let off = run(&mut crowd, &body(4.0), 40);
        assert!(off.last().unwrap()[CLIMB] < 0.02);
    }

    fn stop_after_a_run(slick: f32) -> (Vec<[f32; OUTPUT]>, Vec<[f32; OUTPUT]>) {
        let mut crowd = Crowd::default();
        let mut runs = body(7.0);
        (runs[2], runs[6], runs[7], runs[40]) = (0.28, 0.0, 1.0, slick);
        let mut before = Vec::new();
        for t in 0..60 {
            runs[6] = t as f32 * 0.9;
            before.extend(run(&mut crowd, &runs, 1));
        }
        let mut stands = body(7.0);
        stands[40] = slick;
        (before, run(&mut crowd, &stands, 60))
    }

    #[test]
    fn stopping_from_a_run_throws_the_trunk_forward_and_back_upright() {
        let (before, after) = stop_after_a_run(0.0);
        let running = before.last().unwrap()[2];
        let most = after[..15].iter().map(|o| o[2]).fold(f32::MIN, f32::max);
        assert!(most > running + 0.03, "no lean forward on stopping: {running} then {most}");
        assert!(after.last().unwrap()[2].abs() < 0.03, "stays leaning: {}", after.last().unwrap()[2]);
        assert!(after[..15].iter().all(|o| o[15] > -0.3), "no skid on dry ground");
    }

    #[test]
    fn on_ice_the_feet_skid_and_the_trunk_leans_back() {
        let (_, dry) = stop_after_a_run(0.0);
        let (_, ice) = stop_after_a_run(1.0);
        let hip = |all: &[[f32; OUTPUT]]| all[..15].iter().map(|o| o[15]).fold(f32::MAX, f32::min);
        assert!(hip(&ice) < hip(&dry) - 0.2, "the leading leg stays put: {} {}", hip(&ice), hip(&dry));
        let back = |all: &[[f32; OUTPUT]]| all[3..20].iter().map(|o| o[2]).fold(f32::MAX, f32::min);
        assert!(back(&ice) < back(&dry), "no lean back on the slide");
        assert!(ice.last().unwrap()[15].abs() < 0.1, "the skid never ends");
    }

    /// In the air `ticks` ticks after leaving the ground at `ahead` blocks a tick, then on the way down at `down`.
    fn jump(ahead: f32, down: f32, ticks: usize) -> Vec<[f32; OUTPUT]> {
        let mut crowd = Crowd::default();
        let mut b = body(9.0);
        (b[2], b[7]) = (ahead, if ahead > 0.0 { 1.0 } else { 0.0 });
        for t in 0..20 {
            b[6] = t as f32 * 0.9;
            run(&mut crowd, &b, 1);
        }
        (b[20], b[4]) = (0.0, 0.42);
        let mut all = run(&mut crowd, &b, 3);
        b[4] = down;
        all.extend(run(&mut crowd, &b, ticks));
        all
    }

    #[test]
    fn a_running_jump_splits_the_legs_and_a_standing_one_does_not() {
        let apart = |all: &[[f32; OUTPUT]]| all.iter().map(|o| (o[15] - o[17]).abs()).fold(0.0, f32::max);
        let running = jump(0.26, -0.1, 8);
        let standing = jump(0.0, -0.1, 8);
        assert!(apart(&running) > 0.8, "no split: {}", apart(&running));
        assert!(apart(&standing) < 0.5, "a standing jump splits: {}", apart(&standing));
    }

    #[test]
    fn a_long_fall_wheels_the_arms() {
        let span = |all: &[[f32; OUTPUT]]| {
            let p: Vec<f32> = all[10..].iter().map(|o| o[7]).collect();
            p.iter().cloned().fold(f32::MIN, f32::max) - p.iter().cloned().fold(f32::MAX, f32::min)
        };
        let far = jump(0.0, -1.2, 40);
        let short = jump(0.0, -0.3, 40);
        assert!(span(&far) > 0.6, "the arms hang still: {}", span(&far));
        assert!(span(&short) < 0.3, "a hop flails: {}", span(&short));
    }

    #[test]
    fn the_old_stoop() {
        let mut old = body(3.0);
        old[41] = 1.0;
        let bent = run(&mut Crowd::default(), &old, 200);
        let young = run(&mut Crowd::default(), &body(3.0), 200);
        assert!(bent.last().unwrap()[2] > young.last().unwrap()[2] + 0.12, "{} {}", bent.last().unwrap()[2], young.last().unwrap()[2]);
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

    #[test]
    fn a_fall_starts_with_a_jerk_and_ends_on_giving_knees() {
        for (kind, most) in [(fall::FAINTS, 24), (2.0, 14)] {
            let mut crowd = Crowd::default();
            let mut b = body(9.0);
            run(&mut crowd, &b, 20);
            b[22] = kind;
            let all = run(&mut crowd, &b, 30);
            let end = all.iter().position(|o| o[29] > 0.0).unwrap();
            assert!((6..=most).contains(&end), "{kind}: over after {end} ticks");
            let back = all[..5].iter().map(|o| o[4]).fold(0.0, f32::min);
            assert!(back < -0.3 && all[..5].iter().any(|o| o[7] < -0.4 && o[28] < -0.8), "head back {back}, hands up, shoulders up");
            assert!(all[2][19] < 1.0 && all[end][19] > 6.0 && all[end][16] > 1.2 && all[end][18] > 1.2, "no straight fall: {:?}", all[end]);
            assert!((all[end][16] - all[end][18]).abs() > 0.3, "one knee first");
            assert!(all.windows(2).all(|w| w[1][19] >= w[0][19] - 0.3), "never up again");
            b[22] = fall::LIES;
            assert!(run(&mut crowd, &b, 25)[24][25].abs() < 0.05, "the view lets go");
        }
    }

    #[test]
    fn everyone_goes_down_in_a_way_of_their_own() {
        let fall = |manner: f32| {
            let mut crowd = Crowd::default();
            let mut b = body(9.0);
            run(&mut crowd, &b, 20);
            // A hand on the chest.
            (b[16], b[17], b[18], b[19]) = (1.0, 5.0, 4.0, -4.0);
            b[22] = 2.0 + 10.0 * manner;
            let all = run(&mut crowd, &b, 60);
            let end = all.iter().position(|o| o[29] > 0.0).unwrap();
            all[..=end].to_vec()
        };
        let kneels = fall(2.0);
        let middle = kneels[kneels.len() / 2];
        assert!((36..50).contains(&kneels.len()), "{}", kneels.len());
        assert!((middle[19] - tuning::KNEEL).abs() < 0.7 && middle[15].abs() < 0.2 && middle[18] > 1.2, "on both knees {middle:?}");
        assert!(middle[2] > 0.7 && middle[20] > 0.8 && middle[10].abs() < 0.4, "bent over, one hand on the wound, one on the ground");
        let staggers = fall(3.0);
        assert!((18..32).contains(&staggers.len()), "{}", staggers.len());
        let steps = staggers.windows(2).filter(|w| w[0][15].signum() != w[1][15].signum()).count();
        assert!(steps >= 2 && staggers[10][19] < 3.5 && staggers.last().unwrap()[19] > 6.0, "{steps} steps");
        assert!(fall(4.0).len() < 9 && fall(1.0).len() < 15);
    }

    #[test]
    fn a_blow_throws_the_body_the_way_it_pushes_and_as_hard() {
        // Ticks of one blow from a standing start, then another one right on top.
        let hit = |back: f32, left: f32, again: bool| {
            let mut crowd = Crowd::default();
            let mut b = body(12.0);
            run(&mut crowd, &b, 20);
            (b[31], b[32]) = (back, left);
            let mut all = run(&mut crowd, &b, 1);
            if again {
                all.extend(run(&mut crowd, &b, 1));
            }
            (b[31], b[32]) = (0.0, 0.0);
            all.extend(run(&mut crowd, &b, 30));
            all
        };
        let calm = hit(0.0, 0.0, false);
        let moved = |all: &[[f32; OUTPUT]], k: usize| {
            all.iter().zip(&calm).map(|(a, c)| a[k] - c[k]).fold(0.0, |m: f32, d| if d.abs() > m.abs() { d } else { m })
        };
        let (hard, light) = (hit(1.0, 0.0, false), hit(0.3, 0.0, false));
        assert!(moved(&hard, 2) < -0.1 && moved(&hard, 4) < -0.2, "lean {} head {}", moved(&hard, 2), moved(&hard, 4));
        assert!(moved(&hard, 2) < 2.0 * moved(&light, 2));
        assert!(moved(&hit(-1.0, 0.0, false), 2) > 0.1, "from behind it goes forward");
        assert!(moved(&hit(0.0, 1.0, false), 3) > 0.1 && moved(&hit(0.0, -1.0, false), 3) < -0.1);
        assert_eq!(hard, hit(1.0, 0.0, false));
        for o in hit(1.35, 1.35, true) {
            assert!(o[2].abs() < 0.6 && o[3].abs() < 0.6 && o[4].abs() < 0.8 && o[7].abs() <= 1.3, "{o:?}");
        }
        for (a, b) in hard.windows(2).map(|w| (w[0], w[1])) {
            assert!((b[2] - a[2]).abs() < 0.25 && (b[4] - a[4]).abs() < 0.4, "no jump");
        }
    }

    #[test]
    fn weakness_sways_and_staggers_as_much_as_there_is_of_it() {
        let most = |weak: f32, k: usize| {
            let mut b = body(10.0);
            (b[23], b[7]) = (weak, 0.5);
            run(&mut Crowd::default(), &b, 400).iter().map(|o| o[k].abs()).fold(0.0, f32::max)
        };
        assert!(most(1.0, 30) > 2.0 * most(0.3, 30) && most(0.0, 30) == 0.0);
        assert!(most(1.0, 27) > 0.05 && most(1.0, 27) < 0.4, "{}", most(1.0, 27));
        // A wall is only used now and then.
        let mut b = body(11.0);
        (b[16], b[17], b[23]) = (3.0, -7.0, 0.8);
        let held = run(&mut Crowd::default(), &b, 600).iter().filter(|o| o[20] > 0.5).count();
        assert!((120..560).contains(&held), "{held}");
    }
}
