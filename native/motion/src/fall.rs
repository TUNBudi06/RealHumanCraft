//! Fainting and dying on one's feet: a short start, then the knees give way, the body sways, and the ragdoll takes over.

use crate::spring::Spring;
use crate::tuning::*;

/// What Java says about a body.
pub const FAINTS: f32 = 1.0;
pub const LIES: f32 = 3.0;

pub struct Fall {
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
    pub fn new(kind: f32, mut random: impl FnMut((f32, f32)) -> f32) -> Self {
        let start = random(STARTLE);
        let lasts = start + random(if kind == FAINTS { FAINTING } else { DYING });
        let side = if random((0.0, 1.0)) < 0.5 { -1.0 } else { 1.0 };
        Fall {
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

    /// One tick later. `hurt` is the hand that goes to a wound: 0 none, 1 right, 2 left.
    pub fn step(&mut self, hurt: f32) {
        self.time += 1.0 / TICKS;
        let startled = self.startled();
        let spring = if startled { REFLEX } else { LIMP };
        let force = if startled { self.force } else { 0.0 };
        // The knees begin before the start is over.
        let gone = ((self.time - 0.7 * self.start) / (self.lasts - 0.7 * self.start)).clamp(0.0, 1.0);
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

    /// How far the hips have come down, in pixels.
    pub fn sink(&self) -> f32 {
        self.sink
    }

    /// One knee gives way before the other.
    pub fn knee(&self, side: usize) -> f32 {
        let first = usize::from(self.side > 0.0);
        self.sink * if side == first { 0.09 } else { 0.0 }
    }

    pub fn add_to(&self, out: &mut [f32]) {
        out[2] += self.lean[0].at;
        out[3] += self.lean[1].at;
        out[4] += self.head[0].at;
        out[6] += self.head[1].at;
        for side in 0..2 {
            out[7 + side * 3] += self.arms[side].at;
            out[9 + side * 3] += self.elbows[side].at;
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
