//! What kills a body, and how close it is to that.

use rhc_core::wound::{BONE, CHANNELS, LOST, MUSCLE};

use crate::body::{Body, BONES, HARD, SLIME, UNDEAD};
use crate::organ::Organ;
use crate::tuning::{CHEST_GONE, CUT_SPINE, DEAD_BLOOD, DEAD_BONES, DEAD_BRAIN, DEAD_CORE, DEAD_OXYGEN, DEAD_SLIME, HEART_STOPS, ROT_WAITS};
use crate::vitals::*;

impl Body<'_> {
    /// 0 alive, 1 bled out, 2 a vital place gone, 3 no air, 4 blood poisoning, 5 zombie infection.
    pub(crate) fn death(&self) -> u32 {
        // Organs that sepsis wore out: it was the blood poisoning that killed.
        match self.cause() {
            2 | 3 if self.v[SEPSIS] > 0.6 => 4,
            other => other,
        }
    }

    fn cause(&self) -> u32 {
        if self.average(Organ::Brain) >= DEAD_BRAIN {
            return if self.v[OXYGEN] > 0.7 { 3 } else { 2 };
        }
        // Harm to the whole body: its organs give up.
        if self.v[TRAUMA] >= 1.0 {
            return if self.v[FEVER] > 0.3 { 4 } else { 2 };
        }
        if self.now.kind >= UNDEAD {
            return if self.spent() >= 1.0 { 2 } else { 0 };
        }
        if self.v[ZOMBIE] >= 1.0 {
            5
        // Nothing is left in the chest that could keep anyone alive.
        } else if self.average(Organ::Heart) >= CHEST_GONE && self.average(Organ::Lung) >= CHEST_GONE {
            2
        } else if self.v[BLOOD] >= DEAD_BLOOD {
            1
        } else if self.v[OXYGEN] >= DEAD_OXYGEN {
            if self.average(Organ::Heart) >= HEART_STOPS {
                2
            } else {
                3
            }
        } else {
            0
        }
    }

    /// How far the places that only this kind of body dies by are gone; 1 is death.
    fn spent(&self) -> f32 {
        let regions = (self.wounds.len() / CHANNELS) as f32;
        match self.now.kind {
            BONES => {
                let broken: f32 = self.wounds.chunks_exact(CHANNELS).map(|own| if own[LOST] > 0.0 { 1.0 } else { own[BONE] }).sum();
                (broken / regions / DEAD_BONES).max(self.average(Organ::NeckSpine) / CUT_SPINE)
            }
            // Nothing but the brain stops the dead.
            UNDEAD => 0.0,
            SLIME => {
                let torn: f32 = self.wounds.chunks_exact(CHANNELS).map(|own| own[MUSCLE]).sum();
                (torn / regions / DEAD_SLIME).max(self.average(Organ::Heart) / DEAD_CORE)
            }
            _ => self.average(Organ::Heart) / DEAD_CORE,
        }
    }

    /// How much of this body still works, 1 whole.
    pub(crate) fn condition(&self) -> f32 {
        let worst = (self.average(Organ::Brain) / DEAD_BRAIN).max(self.v[TRAUMA]);
        let worst = if HARD.contains(&self.now.kind) || self.now.kind >= UNDEAD {
            worst.max(self.spent())
        } else {
            worst
                .max(self.average(Organ::Heart) / HEART_STOPS)
                .max(self.v[BLOOD] / DEAD_BLOOD)
                .max(self.v[OXYGEN] / DEAD_OXYGEN)
                .max((self.v[ZOMBIE] - ROT_WAITS) / (1.0 - ROT_WAITS))
        };
        (1.0 - worst).clamp(0.0, 1.0)
    }
}
