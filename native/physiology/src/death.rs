//! What kills a body, and how close it is to that.

use crate::body::Body;
use crate::organ::Organ;
use crate::tuning::{DEAD_BLOOD, DEAD_BRAIN, DEAD_OXYGEN, ROT_WAITS};
use crate::vitals::*;

impl Body<'_> {
    /// 0 alive, 1 bled out, 2 brain or heart gone, 3 no air, 4 blood poisoning, 5 zombie infection.
    pub(crate) fn death(&self) -> u32 {
        if self.average(Organ::Brain) >= DEAD_BRAIN {
            return if self.v[OXYGEN] > 0.7 { 3 } else { 2 };
        }
        if self.now.kind == 2 {
            return 0;
        }
        if self.v[ZOMBIE] >= 1.0 {
            5
        } else if self.v[TRAUMA] >= 1.0 {
            4
        } else if self.v[BLOOD] >= DEAD_BLOOD {
            1
        } else if self.v[OXYGEN] >= DEAD_OXYGEN {
            if self.average(Organ::Heart) > 0.5 {
                2
            } else {
                3
            }
        } else {
            0
        }
    }

    /// Health points this body has left, as a share.
    pub(crate) fn condition(&self) -> f32 {
        let worst = (self.average(Organ::Brain) / DEAD_BRAIN).max(self.v[TRAUMA]);
        let worst = if self.now.kind == 2 {
            worst
        } else {
            worst.max(self.v[BLOOD] / DEAD_BLOOD).max(self.v[OXYGEN] / DEAD_OXYGEN).max((self.v[ZOMBIE] - ROT_WAITS) / (1.0 - ROT_WAITS))
        };
        (1.0 - worst).clamp(0.0, 1.0)
    }
}
