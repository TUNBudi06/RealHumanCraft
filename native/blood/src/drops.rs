//! Drops in the air: where they come from, and how they fall.

use crate::tuning::*;
use rhc_core::math::{v, V3};
use rhc_core::wound::{let_through, ARTERY_LOSS, PLUGGED, PRESSED, STUMP_LOSS, WOUND_LOSS};
use std::collections::BTreeMap;
use std::f32::consts::TAU;

/// Number, where, out of the skin, speed of the body, bleeding, artery, stump, stuck, bandage, pressed, share of all
/// blood lost, pulse, alive, colour.
pub(crate) const WOUND: usize = 20;
/// Where, which way (its length is the speed), volume, colour.
pub(crate) const SPLASH: usize = 8;

pub(crate) struct Drop {
    pub(crate) at: V3,
    pub(crate) speed: V3,
    pub(crate) volume: f32,
    pub(crate) color: f32,
    age: f32,
}

pub(crate) struct Wound {
    id: u32,
    at: V3,
    out: V3,
    speed: V3,
    /// Millilitres per second out of small vessels, and out of an artery.
    vein: f32,
    artery: f32,
    pressure: f32,
    pulse: f32,
    alive: bool,
    color: f32,
}

impl Wound {
    pub(crate) fn read(i: &[f32]) -> Option<Wound> {
        let [bleed, artery, stump, stuck, bandage, pressed, lost, pulse] = i.get(10..18)?.try_into().ok()?;
        let held = let_through(bandage) * if pressed > 0.0 { PRESSED } else { 1.0 } * if stuck >= 1.0 { PLUGGED } else { 1.0 };
        let all = BODY * held * (1.0 - lost).max(0.0);
        let bleed = if bleed < LEAST_BLEED { 0.0 } else { bleed };
        Some(Wound {
            id: i[0] as u32,
            at: V3::from(&i[1..]),
            out: V3::from(&i[4..]).unit_or(v(0.0, 0.0, 1.0)),
            speed: V3::from(&i[7..]),
            vein: if stump > 0.0 { 0.0 } else { all * bleed * WOUND_LOSS },
            // The end of a limb has its own arteries.
            artery: all * (artery * ARTERY_LOSS + if stump > 0.0 { bleed * STUMP_LOSS } else { 0.0 }),
            pressure: (1.0 - 1.5 * (lost - 0.08).max(0.0)).clamp(0.0, 1.0),
            pulse: if pulse > 0.0 { pulse } else { HEART * (1.0 + 1.6 * lost) },
            alive: i[18] > 0.0,
            color: i[19],
        })
    }
}

pub(crate) struct Splash {
    at: V3,
    way: V3,
    volume: f32,
    color: f32,
}

impl Splash {
    pub(crate) fn read(i: &[f32]) -> Splash {
        Splash { at: V3::from(i), way: V3::from(&i[3..]), volume: i[6].clamp(0.0, 60.0), color: i[7] }
    }
}

/// What one wound still has to let go.
#[derive(Default)]
struct Emitter {
    owed: f32,
    beat: f32,
    dead: f32,
    seen: bool,
}

#[derive(Default)]
pub(crate) struct Drops {
    all: Vec<Drop>,
    from: BTreeMap<u32, Emitter>,
    dice: u32,
}

impl Drops {
    pub(crate) const fn new() -> Drops {
        Drops { all: vec![], from: BTreeMap::new(), dice: 1 }
    }

    pub(crate) fn all(&self) -> &[Drop] {
        &self.all
    }

    pub(crate) fn get(&self, i: usize) -> Option<&Drop> {
        self.all.get(i)
    }

    pub(crate) fn remove(&mut self, landed: &[usize]) {
        let mut i = 0;
        self.all.retain(|_| {
            i += 1;
            !landed.contains(&(i - 1))
        });
    }

    pub(crate) fn fall(&mut self) {
        for d in &mut self.all {
            d.speed = d.speed * (1.0 - AIR * TICK) + v(0.0, -GRAVITY * TICK, 0.0);
            d.at = d.at + d.speed * TICK;
            d.age += TICK;
        }
        self.all.retain(|d| d.age < FALLS);
    }

    /// From -1 to 1.
    fn roll(&mut self) -> f32 {
        self.dice ^= self.dice << 13;
        self.dice ^= self.dice >> 17;
        self.dice ^= self.dice << 5;
        self.dice as f32 / u32::MAX as f32 * 2.0 - 1.0
    }

    fn scatter(&mut self) -> V3 {
        v(self.roll(), self.roll(), self.roll())
    }

    fn push(&mut self, at: V3, speed: V3, volume: f32, color: f32) {
        if self.all.len() < DROPS {
            self.all.push(Drop { at, speed, volume, color, age: 0.0 });
        }
    }

    pub(crate) fn bleed(&mut self, wounds: impl Iterator<Item = Wound>, intensity: f32) {
        for w in wounds {
            let e = self.from.entry(w.id).or_default();
            e.seen = true;
            e.beat = (e.beat + w.pulse / 60.0 * TICK).fract();
            e.dead = if w.alive { 0.0 } else { e.dead + TICK };
            // Pressure rises fast with each beat and falls slowly.
            let wave = 1.0 + PULSATES * (e.beat * TAU).sin();
            let (vein, artery, push) = if w.alive {
                (w.vein, w.artery * wave * w.pressure, SPURT * w.pressure * wave / (1.0 + PULSATES))
            } else {
                let left = DEAD_FLOW * (-e.dead / DEAD_FLOWS).exp();
                (w.vein * left, w.artery * left * 0.2, 0.0)
            };
            let flow = (vein + artery) * intensity * TICK;
            e.owed += flow;
            let count = (e.owed / DROP).floor().min(DROPS_AT_ONCE);
            if count < 1.0 {
                continue;
            }
            let volume = e.owed / count;
            e.owed = 0.0;
            let spurts = artery / (vein + artery).max(1e-6);
            for _ in 0..count as usize {
                let hard = SEEPS + (push - SEEPS).max(0.0) * spurts;
                let way = (w.out + self.scatter() * 0.16).unit_or(w.out);
                let (hard, near) = (hard * (1.0 + 0.15 * self.roll()), self.scatter() * 0.02);
                self.push(w.at + w.out * 0.02 + near, w.speed + way * hard, volume, w.color);
            }
        }
        self.from.retain(|_, e| std::mem::take(&mut e.seen));
    }

    /// Everything a blow throws out at once.
    pub(crate) fn splash(&mut self, s: &Splash, intensity: f32) {
        let volume = s.volume * intensity;
        let count = (volume / DROP).ceil().min(14.0);
        for _ in 0..count as usize {
            let spread = self.scatter() * (0.25 + 0.35 * s.way.len());
            let hard = 0.6 + 0.4 * self.roll();
            self.push(s.at, s.way * hard + spread, volume / count, s.color);
        }
    }
}
