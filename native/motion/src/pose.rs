//! The last touch before a body is drawn: a new pose never replaces the old one at once, and head, arms and torso
//! follow what the animation asks for on springs, each at its own pace.

use crate::spring::Spring;
use crate::tuning::*;
use std::array::from_fn;

/// Numbers per part (x, y, z, three angles, knee or elbow), then how far the whole body is lowered.
const PART: usize = 7;
/// Head, body, right arm, left arm, right leg, left leg.
pub const POSE: usize = 6 * PART + 1;
/// The parts that hang on springs; legs stay where the ground is.
const FOLLOWS: [(f32, f32); 4] = [FOLLOW_HEAD, FOLLOW_TORSO, FOLLOW_ARM, FOLLOW_ARM];

type Numbers = [f32; POSE];

/// Angles are where a part turns; the rest is where it is.
fn is_angle(k: usize) -> bool {
    k < 6 * PART && (3..6).contains(&(k % PART))
}

pub struct Poser {
    /// Which pose Minecraft shows: standing, crouching, aiming and so on.
    key: i32,
    /// Seconds on the clock of the drawing; below 0 before the first picture.
    time: f64,
    asked: Numbers,
    /// Between the old pose and the new one: what is left of the old, and how fast it moved.
    left: Numbers,
    speed: Numbers,
    since: f32,
    lasts: f32,
    /// What the springs run after, and how fast that moved.
    goal: Numbers,
    drift: Numbers,
    springs: [Spring; FOLLOWS.len() * PART],
}

impl Default for Poser {
    fn default() -> Self {
        let none = [0.0; POSE];
        Poser {
            key: 0,
            time: -1.0,
            asked: none,
            left: none,
            speed: none,
            since: 0.0,
            lasts: 0.0,
            goal: none,
            drift: none,
            springs: from_fn(|_| Spring::default()),
        }
    }
}

impl Poser {
    /// Replaces the pose the animations ask for with the one to draw. The same `time` again gives the same picture.
    pub fn show(&mut self, key: i32, time: f64, random: f32, pose: &mut Numbers) {
        let dt = (time - self.time) as f32;
        if self.time < 0.0 || !(0.0..=FORGET).contains(&dt) {
            self.restart(key, time, pose);
            return;
        }
        self.unwind(pose);
        self.time = time;
        if key != self.key || self.jumps(pose, dt) {
            self.key = key;
            self.change(pose, random);
        }
        self.asked = *pose;
        self.since += dt;
        let goal = self.blended();
        self.follow(&goal, dt);
        for (k, p) in pose.iter_mut().enumerate() {
            *p = self.springs.get(k).map_or(goal[k], |s| s.at);
        }
    }

    fn restart(&mut self, key: i32, time: f64, pose: &Numbers) {
        *self = Poser { key, time, asked: *pose, goal: *pose, ..Poser::default() };
        for (s, &at) in self.springs.iter_mut().zip(pose) {
            s.at = at;
        }
    }

    /// Half a turn to the left is the same as half a turn to the right; the short way is the one to take.
    fn unwind(&self, pose: &mut Numbers) {
        for (k, p) in pose.iter_mut().enumerate().filter(|(k, _)| is_angle(*k)) {
            *p -= ((*p - self.asked[k]) / std::f32::consts::TAU).round() * std::f32::consts::TAU;
        }
    }

    /// Something moved further in one picture than any animation moves it.
    fn jumps(&self, pose: &Numbers, dt: f32) -> bool {
        let most = JUMP.max(JUMP_SPEED * dt);
        (0..POSE).any(|k| is_angle(k) && (pose[k] - self.asked[k]).abs() > most)
    }

    /// From what is on the screen now to `pose`, longer the further it is.
    fn change(&mut self, pose: &Numbers, random: f32) {
        self.left = from_fn(|k| self.goal[k] - pose[k]);
        self.speed = from_fn(|k| self.drift[k].clamp(-CARRY, CARRY));
        self.since = 0.0;
        let far = (0..POSE).filter(|&k| is_angle(k)).map(|k| self.left[k].abs()).fold(0.0, f32::max);
        self.lasts = (CHANGE.0 + far * CHANGE_FAR) * (0.9 + 0.3 * random);
        self.lasts = self.lasts.clamp(CHANGE.0, CHANGE.1);
    }

    /// The pose asked for, plus what is left of the one before.
    fn blended(&self) -> Numbers {
        if self.since >= self.lasts {
            return self.asked;
        }
        let u = self.since / self.lasts;
        // Slow at both ends; the old movement runs out on the way.
        let rest = 1.0 - u * u * u * (u * (u * 6.0 - 15.0) + 10.0);
        let carry = self.since * (1.0 - u).powi(3);
        from_fn(|k| self.asked[k] + self.left[k] * rest + self.speed[k] * carry)
    }

    fn follow(&mut self, goal: &Numbers, dt: f32) {
        if dt <= 0.0 {
            return;
        }
        let steps = (dt / FOLLOW_STEP).ceil();
        for (k, s) in self.springs.iter_mut().enumerate() {
            let (hertz, damping) = FOLLOWS[k / PART];
            let from = self.goal[k];
            for n in 1..=steps as usize {
                s.advance(from + (goal[k] - from) * n as f32 / steps, (hertz * std::f32::consts::TAU, damping), 0.0, dt / steps);
            }
        }
        for k in 0..POSE {
            self.drift[k] = (goal[k] - self.goal[k]) / dt;
        }
        self.goal = *goal;
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const HEAD_X: usize = 3;
    const ARM_X: usize = 2 * PART + 3;
    const LEG_X: usize = 4 * PART + 3;

    fn pose(all: f32) -> Numbers {
        from_fn(|k| if is_angle(k) { all } else { 0.0 })
    }

    /// A second of pictures at `fps`, starting from a still pose of 0.
    fn after(fps: f32, key: i32, goal: impl Fn(f32) -> Numbers) -> Vec<Numbers> {
        let mut p = Poser::default();
        for n in 0..10 {
            p.show(0, n as f64 * 0.01, 0.5, &mut pose(0.0));
        }
        (1..=fps as usize)
            .map(|n| {
                let t = n as f32 / fps;
                let mut at = goal(t);
                p.show(key, 0.09 + t as f64, 0.5, &mut at);
                at
            })
            .collect()
    }

    #[test]
    fn a_new_pose_comes_in_softly_and_arrives() {
        for key in [0, 1] {
            let all = after(100.0, key, |_| pose(-1.5));
            let mut last = pose(0.0);
            for at in &all {
                for k in [HEAD_X, ARM_X, LEG_X] {
                    assert!((at[k] - last[k]).abs() < 0.2, "a jump of {} at {k}", at[k] - last[k]);
                }
                last = *at;
            }
            assert!(all[7][LEG_X] > -0.6 && all[40][LEG_X] == -1.5, "within 150 to 400 ms: {} {}", all[7][LEG_X], all[40][LEG_X]);
            assert!((all[99][ARM_X] + 1.5).abs() < 0.01, "{}", all[99][ARM_X]);
        }
    }

    #[test]
    fn head_and_arms_are_late_and_swing_past_but_not_together() {
        // A quick turn of 0.15 s, too slow to count as a jump.
        let all = after(100.0, 0, |t| pose((t / 0.15).min(1.0)));
        let most = |k: usize| all.iter().map(|at| at[k]).fold(0.0, f32::max);
        assert!(all[10][ARM_X] < all[10][LEG_X] - 0.05, "late");
        assert!((1.01..1.25).contains(&most(ARM_X)) && (1.01..1.25).contains(&most(HEAD_X)), "{} {}", most(ARM_X), most(HEAD_X));
        assert!(all.iter().any(|at| (at[ARM_X] - at[HEAD_X]).abs() > 0.02));
        assert_eq!(most(LEG_X), 1.0, "feet stay on the ground");
    }

    #[test]
    fn slow_computers_see_the_same_movement() {
        let (fast, slow) = (after(200.0, 1, |_| pose(1.0)), after(25.0, 1, |_| pose(1.0)));
        for n in 1..=25 {
            let (a, b) = (fast[n * 8 - 1][ARM_X], slow[n - 1][ARM_X]);
            assert!((a - b).abs() < 0.12, "{n}: {a} {b}");
        }
    }

    #[test]
    fn the_same_moment_twice_is_the_same_picture_and_a_long_gap_starts_anew() {
        let mut p = Poser::default();
        for n in 0..5 {
            p.show(0, n as f64 * 0.02, 0.5, &mut pose(0.0));
        }
        let (mut a, mut b) = (pose(0.4), pose(0.4));
        p.show(1, 0.1, 0.5, &mut a);
        p.show(1, 0.1, 0.5, &mut b);
        assert_eq!(a, b);
        let mut later = pose(2.0);
        p.show(2, 5.0, 0.5, &mut later);
        assert_eq!(later, pose(2.0));
        let mut turned = pose(2.0 - std::f32::consts::TAU);
        p.show(2, 5.01, 0.5, &mut turned);
        assert!((turned[ARM_X] - 2.0).abs() < 1e-3, "the short way round: {}", turned[ARM_X]);
    }
}
