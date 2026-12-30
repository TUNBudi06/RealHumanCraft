//! Low on the legs: creeping, the half crouch of a fight, kneeling on the way down onto the belly, and the roll
//! after a hard landing. Feet stay on the ground under them by two bones.

use crate::spring::Spring;
use crate::tuning::*;
use std::f32::consts::{PI, TAU};

/// Weight, hips down, lean, hips back, roll angle, lean to the side, hip and knee right then left, arms
/// reaching, arms out.
pub const CROUCH_OUT: usize = 12;

/// What Java asks for: nothing, creeping, the half crouch of a fight, or kneeling between standing and lying.
pub const CREEP: f32 = 1.0;
pub const HALF: f32 = 2.0;
pub const KNEEL: f32 = 3.0;

/// Everything about one body this needs to know.
pub struct Body {
    pub kind: f32,
    pub upright: bool,
    /// Blocks per tick forward, so that a planted foot stays where it is.
    pub speed: f32,
    /// How deep under each foot the ground is, in blocks, 0 or less.
    pub ground: [f32; 2],
    /// How bad each leg is.
    pub bad: [f32; 2],
    pub tired: f32,
}

#[derive(Default)]
pub struct Crouch {
    weight: Spring,
    drop: Spring,
    lean: Spring,
    back: Spring,
    arms: Spring,
    /// How far through a roll, 0 when not in one.
    roll: f32,
    /// The same for a hard landing, and the seconds it takes.
    landing: f32,
    takes: f32,
    /// Where in a creeping step, and how much it is walking.
    step: f32,
    going: Spring,
}

/// Hip and knee that put the foot `down` pixels below the hip and `behind` pixels back, the knee forward.
pub fn foot(down: f32, behind: f32) -> (f32, f32) {
    let far = down.hypot(behind).clamp(3.0, LEG - 0.01);
    let knee = 2.0 * (far / LEG).acos();
    (behind.atan2(down) - knee / 2.0, knee)
}

impl Crouch {
    /// A landing that hurts, `hard` from 0 to 1.
    pub fn land(&mut self, hard: f32) {
        self.landing = 1e-3;
        self.takes = TAKES.0 + (TAKES.1 - TAKES.0) * hard.clamp(0.0, 1.0);
    }

    pub fn roll(&mut self) {
        self.roll = self.roll.max(1e-3);
    }

    pub fn tick(&mut self, b: &Body, out: &mut [f32]) {
        let kind = if b.upright { b.kind } else { 0.0 };
        let (mut drop, mut lean, mut back, arms) = match kind {
            CREEP => (CROUCHED.0, CROUCHED.1, CROUCHED.2, 0.0),
            HALF => (HALF_CROUCHED.0, HALF_CROUCHED.1, HALF_CROUCHED.2, 0.0),
            KNEEL => (LOWERING.0, LOWERING.1, LOWERING.2, 1.0),
            _ => (0.0, 0.0, 0.0, 0.0),
        };
        let side = if b.bad[0] >= b.bad[1] { 0 } else { 1 };
        let worst = b.bad[side].clamp(0.0, 1.0);
        // A broken leg or knee does not let anyone all the way down.
        let depth = if worst >= 0.55 { 0.45 } else { 1.0 - 0.3 * worst };
        drop *= depth;
        back *= depth;
        lean += 0.15 * (1.0 - depth) * f32::from(drop > 0.0);
        // Getting up again is slow work when worn out.
        let rises = drop < self.drop.at;
        let slow = if rises { 1.0 - 0.6 * b.tired.clamp(0.0, 1.0) } else { 1.0 };
        let spring = (CROUCH.0 * slow, CROUCH.1);
        let w = self.weight.step(f32::from(kind > 0.0), spring, 0.0).clamp(0.0, 1.0);
        self.drop.step(drop, spring, 0.0);
        self.lean.step(lean, spring, 0.0);
        self.back.step(back, spring, 0.0);
        self.arms.step(arms, CROUCH, 0.0);

        let mut tuck: f32 = 0.0;
        let mut angle = 0.0;
        if self.roll > 0.0 {
            self.roll += 1.0 / (ROLLS * TICKS);
            if self.roll >= 1.0 || !b.upright {
                self.roll = 0.0;
            } else {
                tuck = ((self.roll * PI).sin() * 1.7).min(1.0);
                angle = TAU * (self.roll + smooth(self.roll)) / 2.0;
            }
        }
        // Down at once, held there a moment, and up unevenly with one foot set out for balance.
        let (mut hurt, mut rises) = (0.0, 0.0);
        if self.landing > 0.0 {
            self.landing += 1.0 / (self.takes * TICKS);
            if self.landing >= 1.0 || !b.upright {
                self.landing = 0.0;
            } else {
                let up = ((self.landing - 0.42) / 0.58).max(0.0);
                hurt = if self.landing < 0.12 { smooth(self.landing / 0.12) } else { (1.0 - smooth(up) - 0.1 * (up * TAU).sin()).clamp(0.0, 1.0) };
                rises = (up * PI).sin();
            }
        }
        let going = self.going.step(f32::from(b.speed.abs() > 0.008 && kind == CREEP), CROUCH, 0.0).clamp(0.0, 1.0);
        self.step = (self.step + b.speed * PIXELS / (4.0 * CREEP_STEP.0)).rem_euclid(1.0);
        let w = w.max(tuck).max((hurt * 3.0).min(1.0));
        out.fill(0.0);
        out[0] = w;
        out[1] = self.drop.at.max(0.0).max(7.5 * hurt).max(7.5 * tuck);
        out[2] = (self.lean.at + 0.75 * hurt).max(1.3 * tuck);
        out[3] = self.back.at.max(2.5 * hurt).max(2.0 * tuck);
        out[4] = angle;
        // Over the leg that holds; creeping, over the one that is on the ground.
        let leans = if side == 0 { 1.0 } else { -1.0 } * worst * 0.22 * w;
        out[5] = leans - 0.09 * (self.step * TAU).sin() * going + 0.1 * rises;
        for i in 0..2 {
            let s = (self.step + 0.5 * i as f32).fract();
            let (step, lift) = if s < 0.5 {
                (CREEP_STEP.0 * (4.0 * s - 1.0), 0.0)
            } else {
                let u = (s - 0.5) * 2.0;
                (CREEP_STEP.0 * (1.0 - 2.0 * smooth(u)), (u * PI).sin() * CREEP_STEP.1)
            };
            // The bad one is put out ahead, where it has less to carry.
            let spare = if i == side { -3.0 * worst } else { 0.0 } + if i == 0 { -4.0 * rises } else { 1.5 * hurt };
            let deep = -b.ground[i].min(0.0) * PIXELS;
            let high = lift * going + if i == 0 { 1.5 * rises } else { 0.0 };
            let (mut hip, mut knee) = foot(LEG - out[1] - high + deep, step * going + spare - out[3]);
            // One knee to the floor on the way down.
            let kneels = self.arms.at.clamp(0.0, 1.0);
            if i == 0 {
                hip += (0.1 - hip) * kneels;
                knee += (1.5 - knee) * kneels;
            }
            hip += (-2.2 - hip) * tuck;
            knee += (2.4 - knee) * tuck;
            (out[6 + i * 2], out[7 + i * 2]) = (hip, knee);
        }
        out[10] = self.arms.at.max(tuck).max(hurt);
        out[11] = 0.3 * going + 0.45 * rises;
    }
}

fn smooth(t: f32) -> f32 {
    let t = t.clamp(0.0, 1.0);
    t * t * (3.0 - 2.0 * t)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn body(kind: f32) -> Body {
        Body { kind, upright: true, speed: 0.0, ground: [0.0; 2], bad: [0.0; 2], tired: 0.0 }
    }

    fn after(c: &mut Crouch, b: &Body, ticks: usize) -> [f32; CROUCH_OUT] {
        let mut out = [0.0; CROUCH_OUT];
        for _ in 0..ticks {
            c.tick(b, &mut out);
        }
        out
    }

    /// How far below the hip and behind it a foot ends up.
    fn at(hip: f32, knee: f32) -> (f32, f32) {
        let half = LEG / 2.0;
        (half * (hip.cos() + (hip + knee).cos()), half * (hip.sin() + (hip + knee).sin()))
    }

    #[test]
    fn the_feet_stay_on_the_ground_also_a_step_lower() {
        let mut b = body(CREEP);
        b.ground = [0.0, -0.25];
        let o = after(&mut Crouch::default(), &b, 60);
        assert!((o[1] - CROUCHED.0).abs() < 0.1 && o[0] > 0.99);
        for i in 0..2 {
            let (down, behind) = at(o[6 + i * 2], o[7 + i * 2]);
            let want = LEG - o[1] - b.ground[i] * PIXELS;
            assert!((down - want.min(LEG)).abs() < 0.2 && (behind + o[3]).abs() < 0.6, "{i}: {down} {behind}");
            assert!(o[7 + i * 2] >= 0.0);
        }
    }

    #[test]
    fn a_broken_leg_stays_higher_and_tiredness_rises_slower() {
        let mut b = body(CREEP);
        b.bad = [0.8, 0.0];
        let o = after(&mut Crouch::default(), &b, 60);
        assert!(o[1] < CROUCHED.0 * 0.6 && o[5] > 0.1, "{o:?}");
        let rise = |tired| {
            let mut c = Crouch::default();
            after(&mut c, &body(CREEP), 60);
            let mut b = body(0.0);
            b.tired = tired;
            after(&mut c, &b, 6)[1]
        };
        assert!(rise(1.0) > rise(0.0) + 0.5);
    }

    #[test]
    fn a_planted_foot_stays_put_while_creeping() {
        let mut c = Crouch::default();
        let mut b = body(CREEP);
        after(&mut c, &b, 60);
        b.speed = 0.06;
        after(&mut c, &b, 60);
        let (mut slips, mut held, mut gone, mut last) = (0.0_f32, 0, 0.0, None::<f32>);
        for _ in 0..80 {
            let o = after(&mut c, &b, 1);
            gone += b.speed * PIXELS;
            if c.step > 0.05 && c.step < 0.45 {
                let world = gone - at(o[6], o[7]).1;
                slips = slips.max(last.map_or(0.0, |l| (world - l).abs()));
                (last, held) = (Some(world), held + 1);
            } else {
                last = None;
            }
        }
        assert!(held > 20 && slips < 0.2, "held {held} slips {slips}");
    }

    #[test]
    fn a_hard_landing_is_held_and_takes_about_a_second_longer_the_higher() {
        let down = |hard| {
            let mut c = Crouch::default();
            c.land(hard);
            let drops: Vec<f32> = (0..40).map(|_| after(&mut c, &body(0.0), 1)[1]).collect();
            (drops.iter().filter(|d| **d > 7.0).count(), drops.iter().filter(|d| **d > 0.2).count())
        };
        let (held, low) = down(0.0);
        assert!(held >= 5 && (15..=20).contains(&low), "{held} {low}");
        assert!(down(1.0).1 > low + 3);
    }

    #[test]
    fn a_roll_goes_once_around_and_ends() {
        let mut c = Crouch::default();
        c.roll();
        let mut last = 0.0;
        let mut out = [0.0; CROUCH_OUT];
        for _ in 0..(ROLLS * TICKS) as usize - 1 {
            c.tick(&body(0.0), &mut out);
            assert!(out[4] > last);
            last = out[4];
        }
        assert!(last > 5.5);
        assert_eq!(after(&mut c, &body(0.0), 3)[4], 0.0);
    }
}
