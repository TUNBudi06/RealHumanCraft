//! A damped spring: what hangs on the body arrives late and swings past.

use crate::tuning::{STEPS, TICKS};

#[derive(Clone, Copy, Default)]
pub struct Spring {
    pub at: f32,
    pub speed: f32,
}

impl Spring {
    /// One tick towards `target`; `push` is an extra acceleration.
    pub fn step(&mut self, target: f32, (stiffness, damping): (f32, f32), push: f32) -> f32 {
        let dt = 1.0 / (TICKS * STEPS as f32);
        for _ in 0..STEPS {
            self.advance(target, (stiffness, damping), push, dt);
        }
        self.at
    }

    /// `dt` seconds towards `target`; much shorter than one swing, or it becomes unstable.
    pub fn advance(&mut self, target: f32, (stiffness, damping): (f32, f32), push: f32, dt: f32) {
        let pull = stiffness * stiffness * (target - self.at) - 2.0 * damping * stiffness * self.speed;
        self.speed += (pull + push) * dt;
        self.at += self.speed * dt;
    }

    /// Stops it at a limit, so a blow can't turn a limb inside out.
    pub fn within(&mut self, most: f32) -> f32 {
        if self.at.abs() > most {
            self.at = self.at.clamp(-most, most);
            self.speed = 0.0;
        }
        self.at
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn swings_past_and_comes_to_rest() {
        let mut loose = Spring::default();
        let peak = (0..200).map(|_| loose.step(1.0, (5.5, 0.1), 0.0)).fold(0.0, f32::max);
        assert!(peak > 1.5 && (loose.at - 1.0).abs() < 0.01, "{peak} {}", loose.at);
        let mut stiff = Spring::default();
        let peak = (0..100).map(|_| stiff.step(1.0, (14.0, 1.0), 0.0)).fold(0.0, f32::max);
        assert!(peak < 1.01 && (stiff.at - 1.0).abs() < 0.001, "{peak} {}", stiff.at);
    }
}
