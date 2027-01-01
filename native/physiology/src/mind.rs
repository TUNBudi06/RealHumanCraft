//! Pain, and what makes a person lose consciousness.

use crate::body::{toward, Body};
use crate::organ::Organ;
use crate::tuning::*;
use crate::vitals::*;

impl Body<'_> {
    pub(crate) fn feel(&mut self, ache: f32) {
        let dull = (1.0 - NUMBS * self.v[NUMB].min(1.0)) * (1.0 - RUSH_HIDES * self.v[RUSH]);
        // Nothing is felt under anaesthetic.
        let dull = if self.v[ANAESTHESIA] >= ASLEEP { 0.0 } else { dull };
        toward(&mut self.v[PAIN], (1.0 - (-ache).exp()) * dull, 0.5, if dull < 0.9 { 0.15 } else { 0.05 });
    }

    /// General anaesthetic goes from the lungs into the blood, puts to sleep and wears off again.
    pub(crate) fn sedate(&mut self, person: bool) {
        let v = &mut *self.v;
        // A reversal takes the anaesthetic out of the blood far faster, also what is still on its way from the lungs.
        if v[REVERSAL] > 0.0 {
            let takes = REVERSES * v[REVERSAL].min(1.0) * STEP;
            let was = v[ANAESTHESIA];
            v[INHALED] = (v[INHALED] - takes).max(0.0);
            v[ANAESTHESIA] = (v[ANAESTHESIA] - takes).max(0.0);
            // Too much at once: out of the sleep with a jolt, in the middle of whatever is being done.
            if v[REVERSAL] > REVERSAL_JOLTS && was >= ASLEEP && v[ANAESTHESIA] < ASLEEP {
                v[ADRENALINE] = v[ADRENALINE].max(0.6);
                v[OUT] = v[OUT].min(1.0);
            }
            // The sleep it kept ahead ends with it.
            if was >= ASLEEP && v[ANAESTHESIA] < ASLEEP {
                v[OUT] = v[OUT].min(SLEEPS_ON);
            }
        }
        let flows = v[INHALED].min(UPTAKE * STEP);
        v[INHALED] -= flows;
        v[ANAESTHESIA] += flows;
        if v[ANAESTHESIA] == 0.0 {
            return;
        }
        // Only people faint by themselves, so the sleep of others is counted down here.
        if !person {
            v[OUT] = (v[OUT] - STEP).max(0.0);
        }
        if v[ANAESTHESIA] >= ASLEEP {
            v[OUT] = v[OUT].max(SLEEPS_ON);
        } else if person && v[ANAESTHESIA] >= GROGGY && v[OUT] == 0.0 {
            v[WEAK] = v[WEAK].max(GROGGY_WEAK);
        }
        let faster = if v[ANAESTHESIA] < GROGGY { CLEARS_FASTER } else { 1.0 };
        v[ANAESTHESIA] = (v[ANAESTHESIA] - STEP / ANAESTHETIC_LASTS * faster).max(0.0);
    }

    pub(crate) fn faint(&mut self, pain_before: f32, brain: f32) {
        // A heart that no longer pumps or lungs that are gone drop someone long before the air runs out.
        let gone = self.average(Organ::Heart) >= HEART_STOPS || self.average(Organ::Lung) >= LUNGS_FAIL;
        let v = &mut *self.v;
        let was_out = v[OUT] > 0.0;
        // Adrenaline wakes whoever has enough blood and air left.
        let awake = v[ADRENALINE] > 0.3;
        if v[VENOM] >= 0.95 {
            v[OUT] = v[OUT].max(3.0);
        }

        v[OUT] = (v[OUT] - if awake { 8.0 * STEP } else { STEP }).max(0.0);
        if v[BLOOD] >= FAINT_BLOOD + if awake { 0.05 } else { 0.0 } || v[OXYGEN] >= FAINT_OXYGEN {
            v[OUT] = v[OUT].max(3.0);
        }
        if gone {
            v[OUT] = v[OUT].max(3.0);
        }
        if pain_before < FAINT_PAIN && v[PAIN] >= FAINT_PAIN {
            v[OUT] = v[OUT].max(12.0);
        }
        if brain - v[CONCUSSION] > 0.2 {
            v[OUT] = v[OUT].max(40.0 * brain);
        }
        v[CONCUSSION] = brain;
        self.weaken(was_out);
    }

    /// Whoever comes round is weak for a while, longer with little blood or air; running makes it worse.
    fn weaken(&mut self, was_out: bool) {
        let v = &mut *self.v;
        let strain = ((v[BLOOD] - 0.12) / 0.26).max((v[OXYGEN] - 0.15) / 0.45).clamp(0.0, 1.0);
        let start = 0.45 + 0.45 * strain;
        if was_out && v[OUT] == 0.0 {
            v[WEAK] = v[WEAK].max(start + 0.1 * v[PAIN]);
        }
        // Beaten too often, or too weak to stay up.
        if v[WEAK] >= 1.0 {
            v[WEAK] = 0.95;
            v[OUT] = v[OUT].max(8.0);
        }
        let least = 0.35 * strain;
        let lasts = WEAK_LASTS.0 + (WEAK_LASTS.1 - WEAK_LASTS.0) * strain;
        if self.now.effort >= 2.0 && v[WEAK] > 0.1 {
            v[WEAK] = (v[WEAK] + WEAK_RUNS * STEP).min(1.0);
        } else if v[WEAK] > least {
            let faster = if v[ADRENALINE] > 0.3 { 3.0 } else { 1.0 };
            v[WEAK] = (v[WEAK] - start / lasts * faster * STEP).max(least);
        } else {
            v[WEAK] = (v[WEAK] + 0.05 * STEP).min(least);
        }
    }

    /// Medicine wears off.
    pub(crate) fn wear_off(&mut self) {
        for (medicine, lasts) in [(NUMB, NUMB_LASTS), (ADRENALINE, ADRENALINE_LASTS), (BOOST, BOOST_LASTS), (REVERSAL, REVERSAL_LASTS), (ANTIBIOTIC, ANTIBIOTIC_LASTS)] {
            self.v[medicine] = (self.v[medicine] - STEP / lasts).max(0.0);
        }
    }
}
