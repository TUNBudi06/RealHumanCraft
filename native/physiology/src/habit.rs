//! What the body does by itself when it is in danger, and what it gets used to over days.

use crate::body::Body;
use crate::tuning::*;
use crate::vitals::*;

impl Body<'_> {
    /// Danger raises adrenaline as far as there is any left; it holds back the pain and is gone soon after.
    pub(crate) fn rush(&mut self) {
        let v = &mut *self.v;
        if self.now.danger && v[OUT] == 0.0 {
            v[RUSH] = (v[RUSH] + STEP).min(1.0 - v[SPENT]);
        } else {
            v[RUSH] = (v[RUSH] - STEP / RUSH_FADES).max(0.0);
        }
        if v[RUSH] > 0.0 {
            v[SPENT] = (v[SPENT] + v[RUSH] * STEP / RUSH_HOLDS).min(1.0);
        } else {
            v[SPENT] = (v[SPENT] - STEP / RUSH_RETURNS).max(0.0);
        }
    }

    /// Running trains the wind and work the muscles, less and less the more there is; both go slowly without.
    pub(crate) fn get_used(&mut self) {
        for (habit, busy) in [(FITNESS, self.now.effort >= 2.0), (STRENGTH, self.now.works)] {
            let now = &mut self.v[habit];
            *now = if busy { *now + (1.0 - *now) * STEP / TRAINS } else { (*now - STEP / UNTRAINS).max(0.0) };
        }
    }
}
