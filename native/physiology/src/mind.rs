//! Pain, and what makes a person lose consciousness.

use crate::body::{toward, Body};
use crate::tuning::{FAINT_BLOOD, FAINT_OXYGEN, FAINT_PAIN, STEP};
use crate::vitals::*;

impl Body<'_> {
    pub(crate) fn feel(&mut self, ache: f32) {
        toward(&mut self.v[PAIN], 1.0 - (-ache).exp(), 0.5, 0.05);
    }

    pub(crate) fn faint(&mut self, pain_before: f32, brain: f32) {
        let v = &mut *self.v;
        if v[VENOM] >= 0.95 {
            v[OUT] = v[OUT].max(3.0);
        }

        v[OUT] = (v[OUT] - STEP).max(0.0);
        if v[BLOOD] >= FAINT_BLOOD || v[OXYGEN] >= FAINT_OXYGEN {
            v[OUT] = v[OUT].max(3.0);
        }
        if pain_before < FAINT_PAIN && v[PAIN] >= FAINT_PAIN {
            v[OUT] = v[OUT].max(12.0);
        }
        if brain - v[CONCUSSION] > 0.2 {
            v[OUT] = v[OUT].max(40.0 * brain);
        }
        v[CONCUSSION] = brain;
    }
}
