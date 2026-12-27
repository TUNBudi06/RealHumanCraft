//! Food, water and sleep that a person uses up.

use crate::body::Body;
use crate::tuning::{STEP, TRAINED_SAVES};
use crate::vitals::*;

/// Seconds a full store lasts.
const LASTS: [(usize, f32); 4] = [(PROTEIN, 7200.0), (CARBS, 2400.0), (VITAMINS, 10800.0), (WATER, 1800.0)];

impl Body<'_> {
    pub(crate) fn use_up(&mut self) {
        let v = &mut *self.v;
        let work = (1.0 + 0.5 * self.now.effort)
            * (1.0 - TRAINED_SAVES * v[FITNESS] * f32::from(self.now.effort >= 2.0))
            * if v[ZOMBIE] > 0.0 { 1.6 } else { 1.0 };
        let slow = if self.now.rest > 0 { 0.5 } else { 1.0 };
        for (need, seconds) in LASTS {
            v[need] = (v[need] + STEP / seconds * work * slow).min(1.0);
        }
        v[SLEEP] = (v[SLEEP] + STEP * [1.0 / 3600.0, -1.0 / 1600.0, -1.0 / 400.0][self.now.rest.min(2) as usize]).clamp(0.0, 1.0);
    }
}
