//! Organs that bleed inside, the blood that is left, and the pulse that drives it.

use rhc_core::wound::{let_through, BANDAGE, CHANNELS, LOST, NUMBNESS, WITHER};

use crate::body::{Body, Care, Toll};
use crate::organ::Organ;
use crate::tuning::{ALLERGY_PRESSURE, DRIPS, HEART_STOPS, NUMBED_SOOTHES, PRESSES, SALINE_LEAVES, SEPSIS_HARMS, SEPSIS_ORGANS, STEP};
use crate::vitals::*;

impl Body<'_> {
    pub(crate) fn live_with_organs(&mut self, care: &Care, toll: &mut Toll) {
        let inside = self.average(Organ::Inside);
        for (i, (organ, region)) in self.organs().enumerate() {
            let tied = self.tied(region);
            if self.wounds[region * CHANNELS + LOST] > 0.0 {
                self.damage[i] = 0.0;
                continue;
            }
            let damage = &mut self.damage[i];
            // Poison wears out what filters the blood; dead flesh takes its organs along.
            if organ == Organ::Filter {
                *damage = (*damage + 0.003 * self.v[VENOM] * STEP).min(1.0);
            }
            // Sepsis takes the organs one after the other as it gets worse.
            let order = [Organ::Filter, Organ::Lung, Organ::Heart, Organ::Brain].iter().position(|&o| o == organ);
            if order.is_some_and(|k| self.v[SEPSIS] >= SEPSIS_ORGANS[k]) {
                *damage = (*damage + SEPSIS_HARMS * STEP).min(1.0);
            }
            if self.wounds[region * CHANNELS + WITHER] > 0.8 {
                *damage = (*damage + 0.002 * STEP).min(1.0);
            }
            let own = &self.wounds[region * CHANNELS..][..CHANNELS];
            let past = match organ {
                Organ::Artery => tied.map_or(care.pressed * let_through(own[BANDAGE]), |(_, slack)| slack),
                _ => 1.0,
            };
            toll.loss += *damage * organ.loss() * past;
            toll.ache += *damage * if organ == Organ::Artery { 0.1 } else { 0.4 } * (1.0 - NUMBED_SOOTHES * own[NUMBNESS]);
            self.lasting[i] = self.lasting[i].max(organ.lasting(*damage));
            // A torn artery needs help; a scratched one closes.
            let rate = match organ {
                Organ::Artery if *damage > 0.25 => 0.0,
                Organ::Artery => 0.003,
                Organ::Inside if *damage > 0.25 => 0.0,
                // Nothing heals under the pressure.
                Organ::Brain if inside > 0.0 => 0.0,
                _ => 0.0007,
            };
            *damage = (*damage - rate * care.heal).max(self.lasting[i]).max(0.0);
            if organ == Organ::Brain {
                *damage = (*damage + PRESSES * inside * STEP).min(1.0);
            }
        }
    }

    pub(crate) fn lose_blood(&mut self, care: &Care, loss: f32) {
        let loss = loss * self.now.steadied();
        let v = &mut *self.v;
        v[BLOOD] = (v[BLOOD] + loss * (1.0 - v[BLOOD]) * STEP).min(1.0);
        if loss < 0.0002 {
            v[BLOOD] = (v[BLOOD] - 0.0006 * self.now.speed * care.fed * care.rested.sqrt() * (1.0 - 0.7 * v[WATER]) * STEP).max(0.0);
        }
    }

    /// What hangs beside the bed runs into the arm.
    pub(crate) fn drip(&mut self) {
        let v = &mut *self.v;
        for (bag, least) in [(SALINE, SALINE_LEAVES), (TRANSFUSED, 0.0)] {
            let flows = v[bag].min(DRIPS * STEP);
            v[bag] -= flows;
            if v[BLOOD] > least {
                v[BLOOD] = (v[BLOOD] - flows).max(least);
            }
        }
    }

    /// 1 is normal.
    pub(crate) fn pressure(&self) -> f32 {
        (1.0 - 1.5 * (self.v[BLOOD] - 0.08).max(0.0)).clamp(0.0, 1.0)
            * if self.average(Organ::Heart) >= HEART_STOPS { 0.0 } else { 1.0 - 0.95 * self.average(Organ::Heart) }
            * (1.0 + 0.25 * self.v[ADRENALINE])
            * (1.0 - ALLERGY_PRESSURE * self.v[ANAPHYLAXIS])
    }

    pub(crate) fn beat(&mut self, pressure: f32) {
        let heart = self.average(Organ::Heart);
        let v = &mut *self.v;
        v[PULSE] = 70.0
            * (1.0 + 1.6 * v[BLOOD] + 0.5 * v[PAIN] + 0.35 * self.now.effort + 0.3 * v[FEVER] + 0.6 * v[ADRENALINE].max(v[RUSH]))
            * (1.0 - 0.6 * heart)
            * if self.now.rest > 0 { 0.85 } else { 1.0 };
        v[PRESSURE] = 93.0 * pressure;
    }
}
