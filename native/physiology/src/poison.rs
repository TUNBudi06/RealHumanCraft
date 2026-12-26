//! Venom and bad food: the body cleans them out, or vomits.

use crate::body::Body;
use crate::organ::Organ;
use crate::tuning::STEP;
use crate::vitals::*;

impl Body<'_> {
    pub(crate) fn clean_blood(&mut self) {
        let filter = self.average(Organ::Filter);
        let v = &mut *self.v;
        let cleans = (0.4 + 0.6 * (1.0 - v[WATER])) * if self.now.rest > 0 { 2.0 } else { 1.0 };
        v[WATER] = (v[WATER] + 0.001 * v[FOOD] * STEP).min(1.0);
        v[NAUSEA] = (v[NAUSEA] + (0.025 * v[VENOM] + 0.03 * v[FOOD] - 0.004) * STEP).max(0.0);
        v[VENOM] = (v[VENOM] - 0.0012 * cleans * (1.0 - 0.8 * filter) * STEP).max(0.0);
        v[FOOD] = (v[FOOD] - 0.0015 * cleans * STEP).max(0.0);
        if v[NAUSEA] >= 1.0 {
            v[NAUSEA] = 0.0;
            v[FOOD] = (v[FOOD] - 0.15).max(0.0);
            v[WATER] = (v[WATER] + 0.08).min(1.0);
            v[CARBS] = (v[CARBS] + 0.05).min(1.0);
        }
    }
}
