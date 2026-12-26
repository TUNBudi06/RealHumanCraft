//! Where each value of a body sits among its vitals, in the order of Anatomy.VITALS. 0 is healthy.

pub(crate) const BLOOD: usize = 0; // share lost
pub(crate) const OXYGEN: usize = 1; // share missing
pub(crate) const PAIN: usize = 2;
pub(crate) const TRAUMA: usize = 3; // harm without a wound, such as hunger or drowning
pub(crate) const PROTEIN: usize = 4; // the needs: 1 is empty
pub(crate) const CARBS: usize = 5;
pub(crate) const VITAMINS: usize = 6;
pub(crate) const WATER: usize = 7;
pub(crate) const SLEEP: usize = 8;
pub(crate) const OUT: usize = 9; // seconds left unconscious
pub(crate) const CONCUSSION: usize = 10; // brain damage already answered with fainting
pub(crate) const PULSE: usize = 11; // beats per minute
pub(crate) const PRESSURE: usize = 12; // mean, mmHg
pub(crate) const HURT: usize = 13; // health points missing after the last step, as a share
pub(crate) const FEVER: usize = 14;
pub(crate) const ZOMBIE: usize = 15; // how far the zombie infection has come
pub(crate) const VENOM: usize = 16; // poison in the blood
pub(crate) const FOOD: usize = 17; // bad food in the belly
pub(crate) const NAUSEA: usize = 18; // at 1 the body vomits and it starts again
pub(crate) const BITES: usize = 19; // zombie bites so far; Java counts them
pub(crate) const VITALS: usize = 20;
