//! What a body with bad or missing legs looks like on its way: limping, dragging a leg, hopping, on a crutch, and on the
//! belly with hands that stay where they took hold of the ground.

use crate::gait::Way;
use crate::limbs::reach_with;
use crate::spring::Spring;
use crate::tuning::*;
use rhc_core::math::v;
use std::f32::consts::{PI, TAU};

/// Where the numbers of someone on the belly begin in the output, and how many there are.
pub const CRAWL: usize = 31;
pub const CRAWL_OUT: usize = 21;

/// What Java says about it, the last numbers of a body.
pub struct Legs {
    way: Way,
    bad: [f32; 2],
    /// 0 for none, 1 right, 2 left.
    crutch: usize,
    arms: [bool; 2],
}

impl Legs {
    pub fn read(n: &[f32]) -> Legs {
        Legs { way: Way::read(n[0]), bad: [n[1], n[2]], crutch: n[3] as usize, arms: [n[4] == 0.0, n[5] == 0.0] }
    }
    /// The side whose leg is worse: 1 right, -1 left; and how bad it is.
    pub fn worse(&self) -> (f32, f32) {
        if self.bad[0] >= self.bad[1] {
            (1.0, self.bad[0])
        } else {
            (-1.0, self.bad[1])
        }
    }
}

/// One step of a walk: where in it the legs are, how wide it is, and where Minecraft itself has put the right leg.
pub struct Step {
    pub phase: f32,
    pub amount: f32,
    pub on_ground: bool,
}

#[derive(Default)]
pub struct Hobble {
    hop: f32,
    /// Shares of hopping, walking on a crutch and lying on the belly.
    hops: Spring,
    crutch: Spring,
    belly: Spring,
    stroke: f32,
    /// How much someone on elbows and knees is on the way.
    going: Spring,
    /// The legs of someone who drags them follow every turn late.
    trail: Spring,
}

impl Hobble {
    /// Changes what the healthy walk has written: legs, sinking, lean and arms.
    pub fn walk(&mut self, legs: &Legs, step: &Step, out: &mut [f32]) {
        let up = |w: Way| f32::from(legs.way == w);
        let (hops, crutch) =
            (self.hops.step(up(Way::Hop), BLEND, 0.0).clamp(0.0, 1.0), self.crutch.step(up(Way::Crutch), BLEND, 0.0).clamp(0.0, 1.0));
        let (side, worst) = legs.worse();
        if worst > 0.0 && hops + crutch < 0.99 {
            for (i, bad) in legs.bad.into_iter().enumerate() {
                limp(i, bad * (1.0 - hops - crutch).max(0.0), step, out);
            }
        }
        if hops > 0.01 {
            self.hop_along(side, hops, step, out);
        }
        if crutch > 0.01 {
            on_crutch(legs, side, worst * crutch, crutch, step, out);
        }
    }

    /// The lost leg is on `side`; everything happens on the other one.
    fn hop_along(&mut self, side: f32, w: f32, step: &Step, out: &mut [f32]) {
        let moving = step.amount > 0.05 && step.on_ground;
        if moving || self.hop > 0.0 {
            self.hop += HOP / TICKS;
            if self.hop >= 1.0 {
                self.hop = if moving { self.hop - 1.0 } else { 0.0 };
            }
        }
        let air = ((self.hop - (1.0 - HOP_AIR)) / HOP_AIR).max(0.0);
        let land = (self.hop / (1.0 - HOP_AIR)).min(1.0);
        let lift = (air * PI).sin() * HOP_HIGH;
        // Down into the knee after landing, and out of it again.
        let knee = if air > 0.0 { 0.35 + 0.5 * (air * PI).sin() } else { 0.25 + 0.75 * (land * PI).sin() * f32::from(self.hop > 0.0) };
        let sweep = if self.hop == 0.0 {
            0.0
        } else if air > 0.0 {
            0.25 - 0.6 * air
        } else {
            -0.35 + 0.6 * land
        };
        let (good, lost) = if side > 0.0 { (1, 0) } else { (0, 1) };
        set_leg(out, good, step, w, sweep - knee * 0.5, knee);
        set_leg(out, lost, step, w, -0.35 - 0.2 * (air * PI).sin() + 0.1 * sweep, 0.9);
        out[19] += w * (knee * knee * 1.6 - lift);
        out[24] -= w * lift * 0.6;
        out[2] += w * 0.07;
        // The weight belongs over the foot.
        out[3] += w * 0.09 * side;
        out[1] += w * 0.05 * side;
        for (i, sign) in [(0, 1.0), (1, -1.0)] {
            out[13 + i] = out[13 + i].max(w * 0.8);
            out[7 + i * 3] -= w * (0.15 + 0.35 * (air * PI).sin());
            out[8 + i * 3] += w * sign * (0.32 + 0.3 * (air * PI).sin());
            out[9 + i * 3] += w * 0.5;
        }
    }

    /// Chest propped on the forearms, elbows under the shoulders. One knee is drawn up beside the hip while the other
    /// side's forearm reaches ahead, then both push and the sides swap; what is planted moves back as far as the body
    /// moves on.
    fn elbows(&mut self, velocity: f32, breath: f32, out: &mut [f32]) {
        let going = self.going.step(f32::from(velocity.abs() > 0.004), BLEND, 0.0).clamp(0.0, 1.0);
        let reach = ELBOW_SWING.sin();
        // Half a stroke carries the body as far as a planted elbow swings.
        self.stroke = (self.stroke + velocity.clamp(-0.2, 0.2) * PIXELS / (4.0 * UPPER_ARM * reach)).rem_euclid(1.0);
        for i in 0..2 {
            let sign = if i == 0 { 1.0 } else { -1.0 };
            let s = (self.stroke + 0.5 * i as f32).fract();
            let (ahead, lift) = if s < 0.5 {
                (1.0 - 4.0 * s, 0.0)
            } else {
                let u = (s - 0.5) * 2.0;
                (-1.0 + 2.0 * u * u * (3.0 - 2.0 * u), (u * PI).sin())
            };
            let swing = (ahead * reach).asin() * going;
            let lift = lift * going;
            let arm = [-PI / 2.0 - swing, 0.45 * lift * sign, 0.35 * (1.0 - 0.6 * going) * sign, PI / 2.0 - swing - 0.25 * lift];
            out[1 + i * 4..5 + i * 4].copy_from_slice(&arm);
            // The knee goes with the other side's elbow.
            let s = (self.stroke + 0.5 * (1 - i) as f32).fract();
            let drawn = if s < 0.5 {
                1.0 - 2.0 * s
            } else {
                let u = (s - 0.5) * 2.0;
                u * u * (3.0 - 2.0 * u)
            };
            let rest = if i == 0 { 0.35 } else { 0.0 };
            let drawn = rest + (drawn - rest) * going;
            // Linear in how far forward the knee is, so that it does not slide.
            let thigh = (1.0 - drawn * (1.0 - KNEE_DRAWN.cos())).acos();
            let sway = 0.1 * (self.stroke * TAU).sin() * going;
            out[9 + i * 3..12 + i * 3].copy_from_slice(&[0.0, (0.12 + thigh) * sign + sway, 0.08 + 1.3 * drawn]);
            // Toes out; a knee out to the side bends along the floor.
            out[18 + i] = (0.5 + (PI / 2.0 - 0.5) * drawn) * sign;
        }
        let wave = (self.stroke * TAU).sin() * going;
        out[15] = -1.05;
        out[16] = 0.09 * wave;
        out[17] = 0.12 * wave;
        out[20] = PROPPED + breath * 1.2;
    }

    /// Someone on the belly. Everything here is a whole pose, not a change: see Motion.crawl for the order.
    pub fn crawl(&mut self, legs: &Legs, velocity: f32, turn: f32, ground: [f32; 2], breath: f32, out: &mut [f32]) {
        let lies = legs.way >= Way::Crawl;
        let w = self.belly.step(f32::from(lies), BLEND, 0.0).clamp(0.0, 1.0);
        let out = &mut out[CRAWL..CRAWL + CRAWL_OUT];
        out.fill(0.0);
        out[0] = w;
        if w < 0.005 {
            return;
        }
        let both = legs.arms[0] && legs.arms[1];
        // Whoever went down of their own will has all four limbs to go on.
        if both && legs.bad[0] < USELESS && legs.bad[1] < USELESS {
            self.elbows(velocity, breath, out);
            return;
        }
        let planted = if both { PLANTED.0 } else { PLANTED.1 };
        // A hand on the ground stays there while the body goes past it.
        let cycle = (STROKE.0 - STROKE.1) / planted;
        self.stroke = (self.stroke + velocity.clamp(-0.2, 0.2) * PIXELS / cycle).rem_euclid(1.0);
        self.trail.step(-(turn * 5.0).clamp(-0.7, 0.7), SHIFT, 0.0);
        let effort = (velocity.abs() * 20.0).min(1.0);
        for i in 0..2 {
            let sign = if i == 0 { 1.0 } else { -1.0 };
            let at = (self.stroke + if both && i == 1 { 0.5 } else { 0.0 }).fract();
            let arm = if legs.arms[i] { hand(at, planted, ground[i], sign, breath) } else { [2.9, 0.0, 0.15 * sign, 0.4] };
            out[1 + i * 4..5 + i * 4].copy_from_slice(&arm);
            let leg = if legs.bad[i] >= USELESS || !legs.arms.contains(&true) {
                // Dragged along, or what is left of it kicks a little.
                [0.05 + 0.08 * (self.stroke * TAU + i as f32 * PI).sin() * effort, self.trail.at + 0.06 * sign, 0.12]
            } else {
                // A leg that still works pushes like a frog's.
                let push = 0.5 - 0.5 * ((at + 0.5).fract() * TAU).cos();
                [-0.9 * push * effort, 0.7 * push * effort * sign, 1.5 * push * effort]
            };
            out[9 + i * 3..12 + i * 3].copy_from_slice(&leg);
        }
        let wave = (self.stroke * TAU).sin();
        out[15] = -1.05 - if legs.way == Way::Push { 0.1 * wave } else { 0.0 };
        // Shoulders turn with the reaching arm; without arms the whole body throws itself from side to side.
        out[16] = if legs.way == Way::Push { 0.55 * wave * effort } else { 0.10 * wave * effort };
        out[17] = if legs.way == Way::Push { 0.2 * (self.stroke * TAU * 2.0).sin() * effort } else { 0.07 * wave * effort };
    }
}

/// Puts one leg where it should be, instead of where Minecraft and the healthy walk have put it.
fn set_leg(out: &mut [f32], i: usize, step: &Step, w: f32, hip: f32, knee: f32) {
    let sign = if i == 0 { 1.0 } else { -1.0 };
    let vanilla = sign * step.phase.cos() * SWING * step.amount;
    let (h, k) = (15 + i * 2, 16 + i * 2);
    out[h] += (hip - vanilla - out[h]) * w;
    out[k] += (knee - out[k]) * w;
}

/// The bad leg takes a short stiff step and carries the body for as short a time as it can; a useless one is dragged.
fn limp(i: usize, bad: f32, step: &Step, out: &mut [f32]) {
    if bad <= 0.0 {
        return;
    }
    let sign = if i == 0 { 1.0 } else { -1.0 };
    let (wave, amount) = (sign * step.phase.cos(), step.amount);
    let drag = ((bad - 0.55) / 0.3).clamp(0.0, 1.0);
    let carries = (-sign * step.phase.sin()).max(0.0) * amount.sqrt();
    let (h, k) = (15 + i * 2, 16 + i * 2);
    out[h] -= wave * SWING * CALM * amount * bad * 0.6;
    out[h] += drag * 0.32 * amount.sqrt();
    out[k] *= 1.0 - 0.75 * bad;
    out[k] += drag * 0.18;
    // Over the bad side and down for a moment; the body heaves itself on.
    out[3] -= sign * bad * 0.17 * carries;
    out[1] -= sign * bad * 0.03 * carries;
    out[2] += bad * 0.06 * amount.sqrt() + bad * 0.05 * carries;
    out[19] += bad * 1.3 * carries;
    out[24] += bad * 1.1 * carries;
    // The arm on that side balances.
    out[8 + i * 3] += sign * bad * 0.22 * carries;
}

/// Crutch and bad leg go forward together, then the good one follows while the crutch carries.
fn on_crutch(legs: &Legs, side: f32, bad: f32, w: f32, step: &Step, out: &mut [f32]) {
    let hand = if legs.crutch == 2 { 1 } else { 0 };
    let out_side = if hand == 0 { 1.0 } else { -1.0 };
    let lame = if side > 0.0 { 0 } else { 1 };
    let forward = side * step.phase.cos() * step.amount.sqrt();
    let carries = (-side * step.phase.sin()).max(0.0) * step.amount.sqrt();
    set_leg(out, lame, step, bad, forward * 0.35 - 0.25, 0.7);
    // It never leaves the hand, so the arm moves like a leg.
    out[13 + hand] = out[13 + hand].max(w);
    out[7 + hand * 3] = out[7 + hand * 3] * (1.0 - w) + w * forward * 0.42;
    out[8 + hand * 3] = out[8 + hand * 3] * (1.0 - w) + w * 0.10 * out_side;
    out[9 + hand * 3] *= 1.0 - w;
    out[3] -= w * out_side * (0.04 + 0.08 * carries);
    out[2] += w * 0.05;
    out[19] -= w * 0.7 * carries;
    out[24] -= w * 0.7 * carries;
}

/// The arm whose hand is at `at` of its stroke. Seen from the shoulder of someone prone: forward is up along the body.
fn hand(at: f32, planted: f32, ground: f32, sign: f32, breath: f32) -> [f32; 4] {
    let (from, to) = STROKE;
    let (ahead, lift) = if at < planted {
        (from + (to - from) * at / planted, 0.0)
    } else {
        let back = (at - planted) / (1.0 - planted);
        let soft = back * back * (3.0 - 2.0 * back);
        (to + (from - to) * soft, (back * PI).sin())
    };
    let down = (BELLY - 0.8 - ground * PIXELS - lift * HAND_LIFT + breath * 6.0).clamp(-7.0, 9.0);
    reach_with(v(-sign * (2.2 + 2.0 * lift), -ahead, -down), sign, CRAWL_ELBOWS)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn legs(way: Way, bad: [f32; 2]) -> Legs {
        Legs { way, bad, crutch: usize::from(way == Way::Crutch), arms: [true; 2] }
    }

    /// The hand seen from the shoulder, as in limbs.rs.
    fn place(a: &[f32]) -> [f32; 3] {
        let (x, y, z, e) = (a[0], a[1], a[2], a[3]);
        let p = (0.0_f32, UPPER_ARM + FOREARM * e.cos(), -FOREARM * e.sin());
        let p = (p.0, p.1 * x.cos() - p.2 * x.sin(), p.1 * x.sin() + p.2 * x.cos());
        let p = (p.0 * y.cos() + p.2 * y.sin(), p.1, p.2 * y.cos() - p.0 * y.sin());
        [p.0 * z.cos() - p.1 * z.sin(), p.0 * z.sin() + p.1 * z.cos(), p.2]
    }

    #[test]
    fn a_planted_hand_stays_on_the_ground_where_it_is() {
        let mut h = Hobble::default();
        let mut out = [0.0; CRAWL + CRAWL_OUT];
        let (mut slips, mut held, mut body) = (0.0_f32, 0, 0.0);
        let mut last: Option<f32> = None;
        for tick in 0..200 {
            h.crawl(&legs(Way::Crawl, [1.0; 2]), 0.03, 0.0, [0.0; 2], 0.0, &mut out);
            body += 0.03 * PIXELS;
            let at = place(&out[CRAWL + 1..]);
            let on_ground = h.stroke > 0.02 && h.stroke < PLANTED.0 - 0.02;
            if tick > 40 && on_ground {
                assert!((at[2] + BELLY - 0.8).abs() < 0.3, "height {}", at[2]);
                let world = body - at[1];
                slips = slips.max(last.map_or(0.0, |l| (world - l).abs()));
                last = Some(world);
                held += 1;
            } else {
                last = None;
            }
        }
        assert!(held > 60 && slips < 0.25, "held {held} slips {slips}");
        assert!(out[CRAWL] > 0.99);
    }

    #[test]
    fn elbows_and_knees_take_turns_and_stay_where_they_are_planted() {
        let mut h = Hobble::default();
        let mut out = [0.0; CRAWL + CRAWL_OUT];
        let (mut slips, mut held, mut body, mut last) = (0.0_f32, 0, 0.0, None::<f32>);
        for tick in 0..200 {
            h.crawl(&legs(Way::Crawl, [0.0; 2]), 0.03, 0.0, [0.0; 2], 0.0, &mut out);
            body += 0.03 * PIXELS;
            if tick > 60 && h.stroke > 0.02 && h.stroke < 0.48 {
                // Forward is up along the body: how far the right elbow is ahead of its shoulder.
                let world = body - UPPER_ARM * out[CRAWL + 1].cos();
                slips = slips.max(last.map_or(0.0, |l| (world - l).abs()));
                (last, held) = (Some(world), held + 1);
            } else {
                last = None;
            }
        }
        assert!(held > 40 && slips < 0.25, "held {held} slips {slips}");
        // The other side's knee is up when the right elbow reaches.
        h.stroke = 0.999;
        h.crawl(&legs(Way::Crawl, [0.0; 2]), 0.03, 0.0, [0.0; 2], 0.0, &mut out);
        assert!(out[CRAWL + 14] > 1.2 && out[CRAWL + 11] < 0.2, "{:?}", &out[CRAWL + 9..CRAWL + 15]);
    }

    #[test]
    fn a_step_up_is_climbed_and_a_missing_arm_reaches_for_nothing() {
        let mut h = Hobble::default();
        let mut out = [0.0; CRAWL + CRAWL_OUT];
        let mut l = legs(Way::Crawl, [1.0; 2]);
        l.arms[1] = false;
        for _ in 0..40 {
            h.crawl(&l, 0.0, 0.0, [0.4, 0.4], 0.0, &mut out);
        }
        assert!(place(&out[CRAWL + 1..])[2] > 1.5, "hand on the step {:?}", place(&out[CRAWL + 1..]));
        assert_eq!(out[CRAWL + 5], 2.9);
    }

    #[test]
    fn a_limp_differs_from_left_to_right_and_a_hop_leaves_the_ground() {
        let mut h = Hobble::default();
        let (mut lean, mut high) = (0.0_f32, 0.0_f32);
        for tick in 0..80 {
            let step = Step { phase: tick as f32 * 0.4, amount: 0.6, on_ground: true };
            let mut out = [0.0; CRAWL];
            h.walk(&legs(Way::Walk, [0.8, 0.0]), &step, &mut out);
            lean = lean.min(out[3]);
            assert!(out[3] <= 0.0 && out.iter().all(|x| x.is_finite()));
        }
        assert!(lean < -0.08, "{lean}");
        for tick in 0..80 {
            let step = Step { phase: tick as f32 * 0.4, amount: 0.4, on_ground: true };
            let mut out = [0.0; CRAWL];
            h.walk(&legs(Way::Hop, [0.0, 1.0]), &step, &mut out);
            high = high.min(out[19]);
        }
        assert!(high < -2.0, "{high}");
        // Standing still, nobody hops.
        for _ in 0..30 {
            h.walk(&legs(Way::Hop, [0.0, 1.0]), &Step { phase: 0.0, amount: 0.0, on_ground: true }, &mut [0.0; CRAWL]);
        }
        assert_eq!(h.hop, 0.0);
    }
}
