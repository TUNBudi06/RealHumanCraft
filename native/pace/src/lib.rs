//! Keeps this mod within what the computer can do. `machine` finds out what that is, `crew` shares work between its
//! cores, `wide` uses the widest vector instructions it has, and `budget` decides how much detail there is time for.

pub mod budget;
pub mod crew;
pub mod machine;
pub mod tuning;
pub mod wide;
