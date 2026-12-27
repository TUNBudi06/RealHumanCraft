//! Fainting and dying on one's feet: a short start, then the knees give way, the body sways, and the ragdoll takes over.

use crate::spring::Spring;
use crate::tuning::*;

/// What Java says about a body.
pub const FAINTS: f32 = 1.0;
pub const LIES: f32 = 3.0;

/// How someone goes down; the numbers follow DeathPayload.Manner.
#[derive(Clone, Copy, PartialEq)]
pub enum Manner {
    Sink,
    /// On both knees, one hand on the ground and one on the wound, until the arm gives way.
    Kneel,
    /// A few steps back with a hand on the wound.
    Stagger,
    /// The legs are gone at once, the upper body still fights.
    Legs,
}

/// Java sends what happens plus ten times how.
pub fn read(input: f32) -> (f32, Manner) {
    let how = match (input / 10.0) as u32 {
        2 => Manner::Kneel,
        3 => Manner::Stagger,
        4 => Manner::Legs,
        _ => Manner::Sink,
    };
    (input % 10.0, how)
}

pub struct Fall {
    manner: Manner,
    /// The hand on the ground: 0 right, 1 left.
    prop: usize,
    time: f32,
    /// Seconds of the start, and until nothing holds the body up any more.
    start: f32,
    lasts: f32,
    /// Forward or backward, and how far.
    way: f32,
    /// Which way it sways, -1 to 1, and how strongly it starts.
    side: f32,
    force: f32,
    head: [Spring; 2],
    lean: [Spring; 2],
    shoulders: Spring,
    arms: [Spring; 2],
    elbows: [Spring; 2],
    /// What is left of it for the eyes once the ragdoll carries them.
    eyes: f32,
    sink: f32,
}

impl Fall {
    pub fn new(kind: f32, manner: Manner, mut random: impl FnMut((f32, f32)) -> f32) -> Self {
        let start = if manner == Manner::Legs { 0.0 } else { random(STARTLE) };
        let lasts = start
            + random(match manner {
                Manner::Kneel => KNEELING,
                Manner::Stagger => STAGGERING,
                Manner::Legs => LEGS_GO,
                Manner::Sink if kind == FAINTS => FAINTING,
                Manner::Sink => DYING,
            });
        let side = if random((0.0, 1.0)) < 0.5 { -1.0 } else { 1.0 };
        Fall {
            manner,
            prop: 0,
            time: 0.0,
            start,
            lasts,
            way: if random((0.0, 1.0)) < 0.65 { 0.24 } else { -0.2 },
            side: side * random((0.5, 1.0)),
            force: random((0.75, 1.2)),
            head: Default::default(),
            lean: Default::default(),
            shoulders: Spring::default(),
            arms: Default::default(),
            elbows: Default::default(),
            eyes: 1.0,
            sink: 0.0,
        }
    }

    /// The hands only reach for the wound while the start lasts.
    pub fn startled(&self) -> bool {
        self.time < self.start
    }

    /// As long as this, a hand stays on the wound.
    pub fn holds(&self) -> bool {
        self.startled() || matches!(self.manner, Manner::Kneel | Manner::Stagger) && self.time < 0.85 * self.lasts
    }

    /// From 0 to 1 between two shares of the time that is left after the start.
    fn part(&self, from: f32, to: f32) -> f32 {
        let gone = (self.time - 0.7 * self.start) / (self.lasts - 0.7 * self.start);
        let t = ((gone - from) / (to - from)).clamp(0.0, 1.0);
        t * t * (3.0 - 2.0 * t)
    }

    /// One tick later. `hurt` is the hand that goes to a wound: 0 none, 1 right, 2 left.
    pub fn step(&mut self, hurt: f32) {
        self.time += 1.0 / TICKS;
        let startled = self.startled();
        let spring = if startled { REFLEX } else { LIMP };
        let force = if startled { self.force } else { 0.0 };
        // The knees begin before the start is over.
        let gone = ((self.time - 0.7 * self.start) / (self.lasts - 0.7 * self.start)).clamp(0.0, 1.0);
        self.prop = usize::from(hurt == 1.0);
        match self.manner {
            Manner::Sink => {}
            Manner::Kneel => return self.kneel(spring, force),
            Manner::Stagger => return self.stagger(spring, force),
            Manner::Legs => return self.legs_go(),
        }
        self.sink = COLLAPSE * gone * gone;
        let sway = self.side * gone * (0.5 + 0.5 * (self.time * SWAY).sin());
        self.head[0].step(-0.6 * force + 0.55 * gone, spring, 0.0);
        self.head[1].step(0.35 * sway, LIMP, 0.0);
        self.lean[0].step(-0.16 * force + self.way * gone, spring, 0.0);
        self.lean[1].step(0.3 * sway, LIMP, 0.0);
        self.shoulders.step(-1.7 * force + 0.6 * gone, spring, 0.0);
        for side in 0..2 {
            // One hand to the wound, or both forward against what is coming; never quite the same.
            let forward = if hurt == 0.0 { 1.0 } else { 0.35 } * if side == 0 { 1.0 } else { 0.8 };
            self.arms[side].step(-0.95 * forward * force, spring, 0.0);
            self.elbows[side].step(1.2 * forward * force + 0.1 * gone, spring, 0.0);
        }
    }

    fn kneel(&mut self, spring: (f32, f32), force: f32) {
        let (down, over) = (self.part(0.0, 0.3), self.part(0.82, 1.0));
        self.sink = KNEEL * down + 2.0 * over;
        // The view swims while the arm holds the body up.
        let sway = self.side * (self.time * SWAY * 0.45).sin();
        self.head[0].step(-0.6 * force + 0.55 * down + 0.3 * over, spring, 0.0);
        self.head[1].step(0.12 * sway + 0.3 * self.side * over, LIMP, 0.0);
        self.lean[0].step(-0.16 * force + 0.95 * down + 0.03 * sway, spring, 0.0);
        self.lean[1].step(0.05 * sway * down + 0.7 * self.side * over, LIMP, 0.0);
        self.shoulders.step(-1.7 * force, spring, 0.0);
        for side in 0..2 {
            let on_ground = side == self.prop;
            let arm = if on_ground { -0.12 * down * (1.0 - over) } else { 0.1 * down };
            self.arms[side].step(-0.6 * force + arm, spring, 0.0);
            self.elbows[side].step(0.8 * force + if on_ground { 1.2 * over } else { 0.5 * down }, spring, 0.0);
        }
    }

    fn stagger(&mut self, spring: (f32, f32), force: f32) {
        let over = self.part(0.55, 1.0);
        self.sink = 1.0 + COLLAPSE * over;
        let sway = self.side * (self.time * STEPS_BACK * 0.5).sin();
        self.head[0].step(-0.4 * force + 0.5 * over, spring, 0.0);
        self.head[1].step(0.2 * sway, LIMP, 0.0);
        self.lean[0].step(-0.22 + 0.1 * over, spring, 0.0);
        self.lean[1].step(0.16 * sway + 0.3 * self.side * over, LIMP, 0.0);
        self.shoulders.step(-1.7 * force, spring, 0.0);
        for side in 0..2 {
            // The free arm rows for balance.
            let row = if side == self.prop { -0.7 - 0.5 * sway } else { -0.3 };
            self.arms[side].step((row - 0.4 * force) * (1.0 - over), spring, 0.0);
            self.elbows[side].step(0.5 + 0.6 * force, spring, 0.0);
        }
    }

    fn legs_go(&mut self) {
        let gone = self.part(0.0, 1.0);
        self.sink = COLLAPSE * 1.2 * gone;
        self.head[0].step(-0.3 * gone, REFLEX, 0.0);
        self.lean[0].step(0.12 * gone, REFLEX, 0.0);
        for side in 0..2 {
            self.arms[side].step(-1.1 * gone, REFLEX, 0.0);
            self.elbows[side].step(0.5 * gone, REFLEX, 0.0);
        }
    }

    /// For someone on both knees: how much, and the angle of hip and knee.
    pub fn knees_down(&self) -> (f32, f32, f32) {
        if self.manner != Manner::Kneel {
            return (0.0, 0.0, 0.0);
        }
        (self.part(0.0, 0.3), 0.0, 1.45)
    }

    /// Steps back: what a leg swings by.
    pub fn stride(&self, side: usize) -> f32 {
        if self.manner != Manner::Stagger {
            return 0.0;
        }
        let swing = (self.time * STEPS_BACK).sin() * if side == 0 { 1.0 } else { -1.0 };
        0.55 * swing * (1.0 - self.part(0.55, 0.9))
    }

    /// How far the hips have come down, in pixels.
    pub fn sink(&self) -> f32 {
        self.sink
    }

    /// One knee gives way before the other.
    pub fn knee(&self, side: usize) -> f32 {
        let first = usize::from(self.side > 0.0);
        self.sink * if side == first && self.manner != Manner::Kneel { 0.09 } else { 0.0 }
    }

    pub fn add_to(&self, out: &mut [f32]) {
        out[2] += self.lean[0].at;
        out[3] += self.lean[1].at;
        out[4] += self.head[0].at;
        out[6] += self.head[1].at;
        for side in 0..2 {
            out[7 + side * 3] += self.arms[side].at;
            out[9 + side * 3] += self.elbows[side].at;
            // A zombie no longer holds its arms out.
            out[13 + side] = out[13 + side].max(self.part(0.0, 0.2));
        }
    }

    /// What the eyes and shoulders get: sinking, pitch and roll of the view, shoulders, and whether it is over.
    /// Once the ragdoll lies there, all of it fades.
    pub fn show(&mut self, lies: bool, out: &mut [f32]) {
        if lies {
            self.eyes *= 0.8;
        }
        out[25] = self.sink * self.eyes;
        out[26] = (self.head[0].at + self.lean[0].at) * self.eyes;
        out[27] = (self.head[1].at + self.lean[1].at) * self.eyes;
        out[28] = self.shoulders.at * self.eyes;
        out[29] = f32::from(self.time >= self.lasts);
    }
}
