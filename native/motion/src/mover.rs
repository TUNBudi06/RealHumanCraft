//! One body that stands, walks, lands and gets tired.

use crate::climb::{self, Climb, CLIMB_OUT};
use crate::crouch::{Body, Crouch, CROUCH_OUT};
use crate::fall::{self, Fall, LIES};
use crate::hobble::{Hobble, Legs, Step, CRAWL, CRAWL_OUT};
use crate::limbs::{reach, reach_down, stand};
use crate::pose::Poser;
use crate::spring::Spring;
use crate::tuning::*;
use crate::weak::Weak;
use std::f32::consts::TAU;

/// The numbers Java sends for one body.
struct Now<'a>(&'a [f32]);

impl Now<'_> {
    fn velocity(&self) -> [f32; 3] {
        [self.0[2], self.0[3], self.0[4]]
    }
    fn gait(&self) -> (f32, f32) {
        (self.0[6] * GAIT, self.0[7].clamp(0.0, 1.0))
    }
    /// 1 while someone stands, 0 while they walk.
    fn still(&self) -> f32 {
        1.0 - (self.0[7] * 5.0).clamp(0.0, 1.0)
    }
    fn on_ground(&self) -> bool {
        self.0[20] > 0.0
    }
    fn crouches(&self) -> bool {
        self.0[21] > 0.0
    }
    fn falls(&self) -> f32 {
        fall::read(self.0[22]).0
    }
    fn weak(&self) -> f32 {
        self.0[23].clamp(0.0, 1.0)
    }
    fn strain(&self) -> f32 {
        self.0[24].clamp(0.0, 1.0)
    }
    fn crouch(&self) -> Body {
        let v = self.velocity();
        let worse = [self.0[26], self.0[27]];
        let ground = [self.0[14], self.0[15]];
        Body { kind: self.0[33], upright: self.0[1] > 0.0, speed: v[0].hypot(v[1]).min(0.2) * if v[0] < -0.01 { -1.0 } else { 1.0 }, ground, bad: worse, tired: (self.weak() + self.0[8]).min(1.0) }
    }
    /// Ladder, vines, scaffolding or stairs, if any.
    fn climb(&self) -> climb::Body {
        let (v, i) = (self.velocity(), self.0);
        climb::Body {
            kind: i[34],
            wall: i[35],
            along: i[35],
            height: i[36],
            way: i[37],
            rise: v[2],
            speed: v[0].hypot(v[1]),
            bad: [i[26], i[27]],
            arms: [i[29] == 0.0, i[30] == 0.0],
            tired: (self.weak() + i[8]).min(1.0),
            clumsy: i[38] > 0.0,
            holds: self.crouches(),
            upright: i[1] > 0.0,
            hang: i[39],
        }
    }
    fn hobbles(&self) -> Legs {
        Legs::read(&self.0[25..])
    }
    /// How slippery the ground is: ice 1, snow and mud about half.
    fn slick(&self) -> f32 {
        self.0[40].clamp(0.0, 1.0)
    }
    /// How old and bent the body is, 0 to 1.
    fn old(&self) -> f32 {
        self.0[41].clamp(0.0, 1.0)
    }
}

#[derive(Default)]
struct Arm {
    pitch: Spring,
    roll: Spring,
    elbow: Spring,
}

#[derive(Default)]
pub struct Mover {
    pub seen: bool,
    pub pose: Poser,
    random: u32,
    /// Everyone breathes and moves a little differently.
    pace: f32,
    breath: f32,
    exertion: f32,
    until_shift: f32,
    tilt: f32,
    look: f32,
    last: [f32; 3],
    strength: Spring,
    shift: Spring,
    lean: [Spring; 2],
    head: [Spring; 3],
    arms: [Arm; 2],
    dip: Spring,
    /// The fastest it fell since it left the ground.
    fell: f32,
    feet: [Spring; 2],
    hold: Spring,
    target: [f32; 3],
    fall: Option<Fall>,
    weak: Weak,
    /// How much of a held breath is in the chest.
    held: Spring,
    hobble: Hobble,
    crouch: Crouch,
    climb: Climb,
    in_air: bool,
    /// Ticks lived, for what repeats; the leg that led the last jump (0 right, 1 left); how far a run carries the jump;
    /// and how hard someone flails who falls far.
    ticks: f32,
    lead: usize,
    split: Spring,
    flail: Spring,
    /// Ticks left of a skid, and how hard it was.
    skid: f32,
    skidding: Spring,
}

impl Mover {
    pub fn new(id: i32) -> Self {
        let mut m = Mover { random: (id as u32).wrapping_mul(2_654_435_761) | 1, climb: Climb::new(id), ..Default::default() };
        m.pace = m.between((0.88, 1.12));
        m.breath = m.between((0.0, 1.0));
        m
    }

    pub fn between(&mut self, (from, to): (f32, f32)) -> f32 {
        self.random ^= self.random << 13;
        self.random ^= self.random >> 17;
        self.random ^= self.random << 5;
        from + (to - from) * (self.random >> 8) as f32 / (1 << 24) as f32
    }

    pub fn tick(&mut self, input: &[f32], out: &mut [f32]) {
        self.seen = true;
        self.ticks += 1.0;
        let now = Now(input);
        let v = now.velocity();
        // Someone who was teleported didn't really move that fast.
        let change: [f32; 3] = std::array::from_fn(|k| (v[k] - self.last[k]).clamp(-0.6, 0.6));
        let strength = self.strength.step(input[1], BLEND, 0.0).clamp(0.0, 1.0);

        let breath = self.breathe(input[8], v[0]);
        let breath = self.hold_breath(&now, breath);
        self.collapse(&now);
        self.stagger(&now);
        self.shift_weight(&now);
        self.brake(&now, change);
        self.lean(&now, change);
        self.swing_head(&now, change, breath);
        self.swing_arms(&now, change, breath);
        self.knock(&now);
        self.land(&now);

        out[0] = breath;
        out[1] = self.shift.at;
        (out[2], out[3]) = (self.lean[0].at, self.lean[1].at);
        for k in 0..3 {
            out[4 + k] = self.head[k].at;
        }
        for (side, arm) in self.arms.iter().enumerate() {
            (out[7 + side * 3], out[8 + side * 3], out[9 + side * 3]) = (arm.pitch.at, arm.roll.at, arm.elbow.at);
            out[13 + side] = input[10 + side];
        }
        self.legs(&now, out);
        out[24] = self.dip.at * strength;
        self.sway(&now, out);
        let (phase, amount) = now.gait();
        let hobbles = now.hobbles();
        self.hobble.walk(&hobbles, &Step { phase, amount, on_ground: now.on_ground() }, out);
        if now.strain() > 0.0 {
            self.strain(&now, out);
        }
        out[..20].iter_mut().for_each(|x| *x *= strength);
        self.reach(&now, strength, breath, out);
        self.hobble.crawl(&hobbles, v[0], input[5], [input[14], input[15]], breath, out);
        self.crouch.tick(&now.crouch(), &mut out[CRAWL + CRAWL_OUT..CRAWL + CRAWL_OUT + CROUCH_OUT]);
        self.climb.tick(&now.climb(), &mut out[crate::CLIMB..crate::CLIMB + CLIMB_OUT]);
        self.last = v;
    }

    /// Whoever strains stops breathing, chest full, and is short of breath after it.
    fn hold_breath(&mut self, now: &Now, breath: f32) -> f32 {
        let holds = now.strain() > STRAINS;
        if holds {
            self.exertion = (self.exertion + 0.35 / TICKS).min(0.7);
            self.breath = 0.4;
        }
        let held = self.held.step(f32::from(holds), BLEND, 0.0).clamp(0.0, 1.0);
        breath + (CHEST.1 * 0.7 - breath) * held
    }

    /// The whole body is tense: it trembles a little and leans away from the pull.
    fn strain(&mut self, now: &Now, out: &mut [f32]) {
        let much = now.strain();
        for (k, size) in [(3, 0.012), (4, 0.03), (6, 0.025), (8, 0.02), (11, 0.02)] {
            out[k] += much * self.between((-size, size));
        }
        out[2] -= 0.05 * much;
        out[4] += 0.10 * much;
        out[28] -= 0.5 * much;
    }

    fn collapse(&mut self, now: &Now) {
        if now.falls() == 0.0 {
            self.fall = None;
        } else if now.falls() != LIES {
            if self.fall.is_none() {
                self.fall = Some(Fall::new(now.falls(), fall::read(now.0[22]).1, |range| self.between(range)));
            }
            if let Some(fall) = &mut self.fall {
                fall.step(now.0[16]);
            }
        }
    }

    fn stagger(&mut self, now: &Now) {
        let mut weak = std::mem::take(&mut self.weak);
        self.dip.speed += weak.step(now.weak(), 1.0 - now.still(), |range| self.between(range));
        self.weak = weak;
    }

    /// Weakness and collapse, on top of everything else.
    fn sway(&mut self, now: &Now, out: &mut [f32]) {
        let ([forth, side], weak) = (self.weak.sway, now.weak());
        out[1] += 0.05 * side;
        out[2] += 0.07 * forth + 0.05 * weak;
        out[3] += 0.09 * side + 0.05 * self.weak.stagger.at;
        out[4] += 0.12 * weak + 0.08 * forth;
        out[6] -= 0.08 * side;
        out[25..31].fill(0.0);
        if let Some(fall) = &mut self.fall {
            fall.add_to(out);
            fall.show(now.falls() == LIES, out);
        }
        out[26] += 0.07 * forth;
        out[27] += 0.11 * side + 0.06 * self.weak.stagger.at;
        out[30] = 0.5 * side + self.weak.stagger.at;
    }

    /// How much wider the chest is than after breathing out.
    fn breathe(&mut self, lack: f32, speed: f32) -> f32 {
        let running = ((speed - RUNNING.0) / (RUNNING.1 - RUNNING.0)).clamp(0.0, 1.0);
        let seconds = if running > self.exertion { TIRING } else { RESTING };
        self.exertion += (running - self.exertion) / (seconds * TICKS) * 2.0;
        let effort = self.exertion.max(lack).clamp(0.0, 1.0);
        self.breath = (self.breath + (BREATHS.0 + (BREATHS.1 - BREATHS.0) * effort) * self.pace / TICKS).fract();
        // In is faster than out, with a short rest at the end.
        let part = if self.breath < 0.4 { self.breath / 0.8 } else { 0.5 + (self.breath - 0.4) / 0.9 };
        let depth = CHEST.0 + (CHEST.1 - CHEST.0) * effort;
        depth * (0.5 - 0.5 * (part.min(1.0) * TAU).cos())
    }

    /// Nobody stands on both legs for long.
    fn shift_weight(&mut self, now: &Now) {
        let weak = now.0[9].clamp(0.0, 1.0);
        self.until_shift -= 1.0 / TICKS;
        if self.until_shift <= 0.0 {
            self.until_shift = self.between(SHIFT_EVERY) / (1.0 + weak);
            let side = if self.tilt > 0.0 { -1.0 } else { 1.0 };
            self.tilt = side * self.between(SHIFT_TILT) * (1.0 + weak);
            // Never for long on a leg that hurts.
            let (worse, bad) = now.hobbles().worse();
            if bad > 0.2 {
                self.tilt = -worse * self.tilt.abs();
            }
            self.look = self.between((-0.06, 0.06));
        }
        let stands = if now.on_ground() && !now.crouches() { now.still() } else { 0.0 };
        self.shift.step(self.tilt * stands, SHIFT, 0.0);
    }

    /// Stopping from a run: the feet stop, the trunk goes on forward and comes back upright, the arms swing ahead and
    /// the knees give. On slippery ground the feet skid: the leading leg is thrown ahead and the trunk leans back.
    fn brake(&mut self, now: &Now, change: [f32; 3]) {
        let was = self.last[0];
        let lost = -change[0];
        if now.on_ground() && was > RUNNING.0 && lost > BRAKES * RUNNING.0 {
            let much = (lost / RUNNING.1).min(1.0);
            self.lean[0].speed += much * STOP_PITCH;
            self.head[0].speed -= much * STOP_PITCH * 0.5;
            for arm in &mut self.arms {
                arm.pitch.speed -= much * STOP_ARMS;
            }
            self.dip.speed += much * STOP_DIP;
            if now.slick() > 0.2 {
                self.skid = SKID_TICKS * (0.5 + 0.5 * now.slick());
            }
        }
        self.skid = (self.skid - 1.0).max(0.0);
        let on = if self.skid > 0.0 && now.on_ground() { (self.skid / SKID_TICKS).min(1.0) } else { 0.0 };
        self.skidding.step(on, REFLEX, 0.0);
        self.skidding.at = self.skidding.at.clamp(0.0, 1.0);
    }

    /// Into the run and into the curve. Slowing down, the trunk is not pulled back: see [Self::brake]. The old stoop.
    fn lean(&mut self, now: &Now, change: [f32; 3]) {
        let v = now.velocity();
        let slows = if now.on_ground() { change[0].max(0.0) } else { change[0] };
        let forward = v[0] * LEAN_SPEED + slows * LEAN_CHANGE + STOOP * now.old() - SKID_LEAN * self.skidding.at;
        let side = change[1] * LEAN_CHANGE - v[0] * now.0[5].clamp(-0.4, 0.4) * LEAN_TURN;
        let most = LEAN_MOST + STOOP * now.old();
        self.lean[0].step(forward.clamp(-most - SKID_LEAN, most), TORSO, 0.0);
        self.lean[1].step(side.clamp(-LEAN_MOST, LEAN_MOST), TORSO, 0.0);
        for lean in &mut self.lean {
            lean.within(KNOCK_MOST);
        }
    }

    fn swing_head(&mut self, now: &Now, change: [f32; 3], breath: f32) {
        let weak = now.0[9].clamp(0.0, 1.0);
        let landing = if now.on_ground() { change[2].max(0.0) } else { 0.0 };
        // The eyes stay on their target while the body leans.
        let level = -0.5 * self.lean[0].at - breath * 0.7;
        self.head[0].step(level + 0.22 * weak, HEAD, (landing * 1.5 - change[0]) * HEAD_LAG);
        self.head[1].step(self.look * now.still(), SHIFT, 0.0);
        self.head[2].step(-0.5 * self.lean[1].at - 0.4 * self.shift.at, HEAD, -change[1] * HEAD_LAG);
        for (k, most) in [0.5, 0.2, 0.3].into_iter().enumerate() {
            self.head[k].within(most);
        }
    }

    /// Right arm first. Outward is +z for the right arm and -z for the left one.
    fn swing_arms(&mut self, now: &Now, change: [f32; 3], breath: f32) {
        let (phase, amount) = now.gait();
        let spin = now.0[5].clamp(-0.5, 0.5).abs();
        let run = ((now.0[2] - RUNNING.0) / (RUNNING.1 - RUNNING.0)).clamp(0.0, 1.0);
        let skid = self.skidding.at;
        let (flail, ticks) = (self.flail.at, self.ticks);
        for (side, arm) in self.arms.iter_mut().enumerate() {
            let out = if side == 0 { 1.0 } else { -1.0 };
            let (limp, busy) = (now.0[10 + side].clamp(0.0, 1.0), now.0[12 + side].clamp(0.0, 1.0));
            let free = 1.0 - busy;
            let spring = (ARM.0 + (LIMP_ARM.0 - ARM.0) * limp, ARM.1 + (LIMP_ARM.1 - ARM.1) * limp);
            let loose = (0.35 + 0.65 * limp) * free;
            // Every step gives a limp arm another push.
            let step = limp * amount * (phase * 2.0).sin() * 6.0;
            // In the air they swing forward and up, and out for balance on the way down.
            let air = if now.on_ground() { 0.0 } else { free * (1.0 - limp) };
            let (up, wide) = if now.0[4] > 0.0 { (-0.8, 0.15) } else { (-0.35, 0.6) };
            // Skidding, the arms go out for balance; falling far, they wheel.
            let balance = skid * free;
            let wheel = flail * free * FLAIL_ARMS * (ticks * FLAIL_PACE + side as f32 * 2.2).sin();
            arm.pitch.step(up * air - 0.3 * balance + wheel - 0.6 * flail * free, spring, (change[0] - 0.4 * change[2]) * ARM_LAG * loose + step);
            arm.roll.step(out * (breath * 0.8 + wide * air + 0.5 * balance + 0.5 * flail * free), spring, (change[1] * ARM_LAG + out * spin * 8.0) * loose);
            arm.pitch.within(1.2);
            arm.roll.within(0.8);
            let forward = out * phase.cos();
            let amount = amount * (1.0 - (1.0 - OLD_SWING) * now.old());
            let bent = ELBOW_REST + amount * (ELBOW_RUN * (0.4 + run) + 0.25 * forward);

            arm.elbow.step(bent * free * (1.0 - 0.7 * limp), ARM, 0.0);
        }
    }

    /// A blow: the trunk is thrown the way it was pushed, head and arms stay behind.
    fn knock(&mut self, now: &Now) {
        let (back, left) = (now.0[31], now.0[32]);
        if back == 0.0 && left == 0.0 {
            return;
        }
        self.lean[0].speed -= back * KNOCK_TRUNK;
        self.lean[1].speed += left * KNOCK_TRUNK;
        self.head[0].speed -= back * KNOCK_HEAD;
        self.head[2].speed -= left * KNOCK_HEAD;
        for arm in &mut self.arms {
            arm.pitch.speed -= back * KNOCK_ARM;
        }
        self.dip.speed += back.hypot(left) * KNOCK_DIP;
    }

    fn land(&mut self, now: &Now) {
        let was = std::mem::replace(&mut self.in_air, !now.on_ground());
        if !now.on_ground() {
            let up = now.velocity()[2];
            // Minecraft has already left the ground: the gathering is blended into the take-off.
            if !was && up > 0.2 {
                // The leg that was behind pushes off; the other leads.
                let (phase, _) = now.gait();
                self.lead = usize::from(phase.sin() < 0.0);
                self.dip.speed += JUMP_DIP;
                for arm in &mut self.arms {
                    arm.pitch.speed += JUMP_ARMS;
                }
                self.lean[0].speed += now.velocity()[0].max(0.0) * 4.0;
            }
            self.fell = self.fell.max(-up);
        } else {
            let fell = std::mem::take(&mut self.fell);
            let fell = fell.min(1.5);
            let runs = now.velocity()[0] > ROLL_FROM.1 && now.hobbles().worse().1 < 0.2;
            if fell > ROLL_FROM.0 && runs {
                self.crouch.roll();
            } else if fell > ROLL_FROM.0 {
                // Hard on the feet: all the way down, and a stagger to one side.
                self.crouch.land((fell - ROLL_FROM.0) / 0.6);
                self.lean[1].speed += self.between((1.0, 2.0)) * if self.tilt > 0.0 { -1.0 } else { 1.0 };
            } else if fell > 0.2 {
                self.dip.speed += fell * LANDING;
                self.lean[0].speed += fell * 3.0;
                for arm in &mut self.arms {
                    arm.pitch.speed -= fell * 7.0;
                }
            }
        }
        let air = !now.on_ground();
        let runs = ((now.velocity()[0] - SPLITS) / SPLITS).clamp(0.0, 1.0);
        self.split.step(if air && now.velocity()[2] > -FLAILS { runs } else { 0.0 }, BLEND, 0.0);
        self.split.at = self.split.at.clamp(0.0, 1.0);
        let wild = if air { ((-now.velocity()[2] - FLAILS) / 0.6).clamp(0.0, 1.0) } else { 0.0 };
        self.flail.step(wild, BLEND, 0.0);
        self.flail.at = self.flail.at.clamp(0.0, 1.0);
        self.dip.step(0.0, DIP, 0.0);
        self.dip.at = self.dip.at.clamp(0.0, DEEPEST);
    }

    /// Hip and knee of both legs, and how far the whole body sinks.
    fn legs(&mut self, now: &Now, out: &mut [f32]) {
        let (phase, amount) = now.gait();
        let amount = amount * (1.0 - 0.35 * now.old());
        let stands = if now.on_ground() && !now.crouches() { now.still() } else { 0.0 };
        for side in 0..2 {
            self.feet[side].step(now.0[14 + side].clamp(-STEP, 0.0) * stands, FOOT, 0.0);
        }
        let low = self.feet[0].at.min(self.feet[1].at);
        let sink = self.dip.at + self.fall.as_ref().map_or(0.0, Fall::sink);
        // A wide step brings the hips down; the leg that passes under them bends, so nobody floats or bounces.
        let step = if now.on_ground() { STRIDE * amount * (0.25 + 0.75 * phase.cos().powi(2)) } else { 0.0 };
        for side in 0..2 {
            let swing = if side == 0 { 1.0 } else { -1.0 };
            // The leg without weight on it is a little loose.
            let rest = (self.shift.at * -swing).max(0.0) * 4.0;
            // Tucked on the way up, reaching for the ground on the way down.
            let tuck = if now.0[4] > 0.0 { 1.5 } else { 0.7 };
            let air = if now.on_ground() { 0.0 } else { KNEE_AIR * tuck * (1.0 - 0.4 * swing) };
            let walk = amount * (0.12 + KNEE_SWING * (phase.sin() * swing).max(0.0));
            let extra = walk.max(air).max(rest) + self.fall.as_ref().map_or(0.0, |f| f.knee(side));
            let stride = swing * phase.cos() * SWING * amount;
            let reach = reach_down(stride * CALM - extra * 0.35, extra);
            let (hip, knee) = stand(sink + (self.feet[side].at - low) * PIXELS + (reach + step - LEG).max(0.0));
            let (kneels, thigh, shin) = self.fall.as_ref().map_or((0.0, 0.0, 0.0), Fall::knees_down);
            let back = self.fall.as_ref().map_or(0.0, |f| f.stride(side));
            let hip = hip - extra * 0.35 - stride * (1.0 - CALM) + back;
            out[15 + side * 2] = hip + (thigh - hip) * kneels;
            out[16 + side * 2] = knee + extra + (shin - knee - extra) * kneels;
        }
        out[19] = sink - low * PIXELS + step;
        // A running jump splits the legs; a long fall kicks them.
        let (split, flail) = (self.split.at, self.flail.at);
        for side in 0..2 {
            let leads = side == self.lead;
            out[15 + side * 2] += split * if leads { -SPLIT_LEAD } else { SPLIT_TRAIL };
            out[16 + side * 2] += split * if leads { SPLIT_KNEE - 0.4 } else { 0.2 };
            let kick = (self.ticks * FLAIL_PACE * 1.3 + side as f32 * 3.1).sin();
            out[15 + side * 2] += flail * FLAIL_LEGS * kick;
            out[16 + side * 2] += flail * FLAIL_LEGS * (0.6 + 0.6 * kick.max(0.0));
        }
        // A skid: the leading leg straight out ahead on the slide, the other knee bent under the weight.
        let skid = self.skidding.at;
        if skid > 0.0 {
            out[15] -= SKID_LEG * skid;
            out[16] *= 1.0 - 0.8 * skid;
            out[17] += 0.15 * skid;
            out[18] += SKID_KNEE * skid;
            out[19] += 1.5 * skid;
        }
    }

    /// A hand goes to where it is needed, and lets go softly.
    fn reach(&mut self, now: &Now, strength: f32, breath: f32, out: &mut [f32]) {
        let (startled, holds) = self.fall.as_ref().map_or((false, false), |f| (f.startled(), f.holds()));
        // 3 and 4 are a wall within reach, for whoever needs one; someone who falls lets go of everything.
        let hand = match now.0[16] {
            wall if wall > 2.0 && !self.weak.holds => 0.0,
            _ if self.fall.is_some() && !holds => 0.0,
            hand => hand,
        };
        let hold = self.hold.step(if hand == 0.0 { 0.0 } else { 1.0 }, if startled { REFLEX } else { BLEND }, 0.0).clamp(0.0, 1.0);
        if hand != 0.0 {
            // A hand that already holds on moves over; a free one goes straight there.
            let share = if hold > 0.3 { 0.25 } else { 1.0 };
            for (at, to) in self.target.iter_mut().zip(&now.0[17..20]) {
                *at += (to - *at) * share;
            }
        }
        let [x, y, z] = self.target;
        // It rises and falls with the chest under it.
        (out[21], out[22], out[23]) = reach([x, y - breath * 4.0, z - breath * 10.0]);
        out[20] = hold * strength;
    }
}
