//! Breathing, and what a brain without air suffers.

use crate::body::{toward, Body};
use crate::organ::Organ;
use crate::tuning::*;
use crate::vitals::*;

impl Body<'_> {
    pub(crate) fn breathe(&mut self, pressure: f32) {
        let lungs = self.average(Organ::Lung);
        let neck = self.average(Organ::NeckSpine);
        let breath = if self.now.no_air >= 1.0 { 0.0 } else { (1.0 - 0.95 * lungs) * if neck >= 0.7 { 0.5 } else { 1.0 } };
        // Too much painkiller makes the body forget to breathe.
        let breath = breath * (1.0 - 0.7 * (self.v[NUMB] - 1.0).clamp(0.0, 1.0));
        let deep = (self.v[ANAESTHESIA] - BREATH_SLOWS) / (BREATH_STOPS - BREATH_SLOWS);
        let breath = breath * (1.0 - deep.clamp(0.0, 1.0));
        let venom = VENOM_CHOKES.1 * (self.v[VENOM] - VENOM_CHOKES.0).max(0.0);
        let breath = breath * (1.0 - venom).max(0.0) * (1.0 - ALLERGY_BREATH * self.v[ANAPHYLAXIS]);
        let supply = breath * ((pressure - 0.1) * 2.0).clamp(0.0, 1.0);
        let swollen = (THROAT_CHOKES * self.v[THROAT]).max(ALLERGY_CHOKES * self.v[ANAPHYLAXIS]);
        let at_rest = (1.0 - supply / 0.6).max(swollen).max(self.now.no_air);
        let effort = self.now.effort * 0.3 * (1.0 - supply);
        toward(&mut self.v[OXYGEN], at_rest.max(effort).min(1.0), 0.08, 0.15);
    }

    pub(crate) fn starve_brain(&mut self) {
        let steadied = self.now.steadied();
        let v = &mut *self.v;
        if v[OXYGEN] > 0.7 {
            let harm = (v[OXYGEN] - 0.7) * 0.06 * STEP * steadied;
            for ((organ, _), damage) in self.organs().zip(self.damage.iter_mut()) {
                if organ == Organ::Brain {
                    *damage = (*damage + harm).min(1.0);
                }
            }
        }
    }
}
