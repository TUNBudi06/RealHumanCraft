//! How an operation ends, and how strong one breath of anaesthetic is for a body.

use crate::tuning::{ADULT_KG, BY_WEIGHT};

/// How the patient bears it: awake, the place numbed, or asleep.
pub const AWAKE: u32 = 0;
pub const NUMBED: u32 = 1;
pub const SLEEPING: u32 = 2;

/// The numbers are what Java reads.
#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Outcome {
    Full = 0,
    /// Part of the damage stays, and the scar is bigger.
    Flaw = 1,
    /// Repaired, but dirt got in.
    Infected = 2,
    /// More bleeding and nothing repaired.
    Failed = 3,
}

pub struct Operation {
    /// Of the work of the hands, 0 to 1.
    pub quality: f32,
    pub patient: u32,
    pub on_self: bool,
    /// At the place, 0 dark to 1 bright.
    pub light: f32,
    pub on_table: bool,
    /// Antiseptic on the place, 0 to 1.
    pub clean: f32,
    pub pain: f32,
    /// Share of all blood lost.
    pub blood: f32,
}

/// `roll` is a random number from 0 to 1: the higher, the luckier.
pub fn surgery(o: &Operation, roll: f32) -> Outcome {
    let bears = match o.patient {
        SLEEPING => 0.2,
        NUMBED => 0.1,
        _ => -0.15,
    };
    let chance = (0.25 + 0.6 * o.quality.clamp(0.0, 1.0) + bears - if o.on_self { 0.15 } else { 0.0 } - 0.3 * (1.0 - o.light.clamp(0.0, 1.0))
        + if o.on_table { 0.1 } else { 0.0 }
        - 0.2 * o.pain.clamp(0.0, 1.0)
        - 0.4 * o.blood.clamp(0.0, 1.0))
    .clamp(0.02, 0.98);
    let failed = (0.7 - chance).max(0.0);
    let infected = 0.2 * (1.0 - o.clean.clamp(0.0, 1.0));
    let flawed = (1.0 - failed - infected) * 0.6 * (1.0 - chance);
    if roll < failed {
        Outcome::Failed
    } else if roll < failed + infected {
        Outcome::Infected
    } else if roll < failed + infected + flawed {
        Outcome::Flaw
    } else {
        Outcome::Full
    }
}

/// How much a dose of this strength adds to the anaesthetic in the blood: more in a light body and in one that has
/// less blood to take it up.
pub fn dose(strength: f32, kilos: f32, blood_lost: f32) -> f32 {
    strength.clamp(0.0, 2.0) * (ADULT_KG / kilos.max(1.0)).powf(BY_WEIGHT) / (1.0 - blood_lost).clamp(0.4, 1.0)
}
