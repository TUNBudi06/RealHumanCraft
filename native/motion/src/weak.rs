//! Someone who has just come round: swaying, giving knees, steps to the side, and a hand that looks for a wall.

use crate::spring::Spring;
use crate::tuning::*;

#[derive(Default)]
pub struct Weak {
    time: f32,
    pub sway: [f32; 2],
    /// A step to the side that nobody meant to take.
    pub stagger: Spring,
    until_stagger: f32,
    until_hand: f32,
    /// Whether the hand would hold on to a wall right now.
    pub holds: bool,
}

impl Weak {
    /// One tick; returns how suddenly a knee gives way, in pixels per second.
    pub fn step(&mut self, weak: f32, walks: f32, mut random: impl FnMut((f32, f32)) -> f32) -> f32 {
        self.time += 1.0 / TICKS;
        let wave = |speed: f32, late: f32| (self.time * speed + late).sin();
        self.sway = [(0.6 * wave(1.3, 0.0) + 0.4 * wave(2.9, 1.0)) * weak, (0.6 * wave(0.9, 2.0) + 0.4 * wave(2.1, 0.0)) * weak];
        self.until_hand -= 1.0 / TICKS;
        if self.until_hand <= 0.0 {
            self.holds = !self.holds;
            self.until_hand = random(if self.holds { HOLDS_WALL } else { LETS_GO });
        }
        self.until_stagger -= 1.0 / TICKS;
        let mut gives = 0.0;
        if self.until_stagger <= 0.0 {
            self.until_stagger = random(STAGGERS);
            let side = if random((0.0, 1.0)) < 0.5 { -1.0 } else { 1.0 };
            self.stagger.speed += side * STAGGER * weak * (0.4 + 0.6 * walks);
            gives = KNEE_GIVES * weak;
        }
        self.stagger.step(0.0, (4.0, 0.8), 0.0);
        gives
    }
}
