//! Fever and blood poisoning, and the zombie infection and dead flesh that creep through the body.

use rhc_core::wound::{CHANNELS, INFECTION, LOST, ROT, WITHER};

use crate::body::{toward, Body, Care};
use crate::tuning::{ROT_SHOWS, ROT_WAITS, SEPSIS_CURED, SEPSIS_FADES, SEPSIS_FROM, SEPSIS_TAKES, STEP, WITHER_SPREADS};
use crate::vitals::*;

impl Body<'_> {
    pub(crate) fn sicken(&mut self, care: &Care, fever: f32) {
        // A wound left to go bad lets the germs into the blood (2503): sepsis, with a high fever and no strength.
        let worst = self.wounds.chunks_exact(CHANNELS).map(|own| own[INFECTION]).fold(0.0f32, f32::max);
        let v = &mut *self.v;
        let into = (worst - SEPSIS_FROM).max(0.0) / (1.0 - SEPSIS_FROM);
        v[SEPSIS] = if v[ANTIBIOTIC] > 0.0 {
            v[SEPSIS] - SEPSIS_CURED * STEP
        } else if into > 0.0 {
            v[SEPSIS] + into / SEPSIS_TAKES * STEP
        } else {
            v[SEPSIS] - SEPSIS_FADES * STEP
        }
        .clamp(0.0, 1.0);
        let fever = if v[SEPSIS] > 0.1 { fever.max(0.4 + 0.6 * v[SEPSIS]) } else { fever };
        v[WEAK] = v[WEAK].max(0.8 * v[SEPSIS]);
        let illness = v[ZOMBIE] * 0.8;
        toward(&mut v[FEVER], fever.max(illness).min(1.0), 0.02, 0.01);
        // Blood poisoning and strong venom wear the body out until nothing is left.
        let worn = 0.0025 * (v[FEVER] - 0.6).max(0.0) * f32::from(fever > 0.6) + 0.004 * (v[VENOM] - 0.7).max(0.0);
        v[TRAUMA] = if worn > 0.0 { (v[TRAUMA] + worn * STEP).min(1.0) } else { (v[TRAUMA] - 0.004 * care.heal).max(0.0) };
    }

    /// The zombie infection and dead flesh creep from region to region, towards the torso.
    pub(crate) fn spread(&mut self) {
        let v = &mut *self.v;
        let regions = self.inner.len();
        let next = |r: usize| usize::try_from(self.inner[r] as i32).ok().filter(|&n| n < regions);
        let mut torso = 0.0f32;
        let mut any = false;
        for r in 0..regions {
            let at = r * CHANNELS;
            let (rot, dead) = (self.wounds[at + ROT], self.wounds[at + WITHER]);
            any |= rot > 0.0;
            if next(r).is_none() {
                torso = torso.max(rot);
            }
            if rot > 0.0 && v[ZOMBIE] >= ROT_SHOWS {
                self.wounds[at + ROT] = (rot + 3.0 / self.now.rotting * STEP).min(1.0);
            }
            if dead > 0.0 {
                let rate = if dead >= WITHER_SPREADS { 0.002 } else { -0.001 };
                self.wounds[at + WITHER] = (dead + rate * STEP).clamp(0.0, 1.0);
            }
            if let Some(n) = next(r).filter(|n| self.wounds[n * CHANNELS + LOST] == 0.0) {
                let near = &mut self.wounds[n * CHANNELS..][..CHANNELS];
                if rot >= 0.5 && v[ZOMBIE] >= ROT_SHOWS {
                    near[ROT] = near[ROT].max(0.02);
                }
                if dead >= 0.6 {
                    near[WITHER] = near[WITHER].max(WITHER_SPREADS);
                }
            }
        }
        if v[ZOMBIE] > 0.0 {
            // With the last infected limb gone, so is the infection.
            let after = v[ZOMBIE] + STEP / self.now.rotting;
            v[ZOMBIE] = if !any {
                0.0
            } else if torso < 0.3 {
                after.min(ROT_WAITS)
            } else {
                after.min(1.0)
            };
            if !any {
                v[BITES] = 0.0;
            }
        }
    }
}
