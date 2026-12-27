//! All numbers that decide how careful the mod is with this computer.

/// Physical cores left alone: one each for the server, the picture and everything else that runs.
pub const SPARE_CORES: usize = 2;
/// More workers than this only wait for each other.
pub const MOST_WORKERS: usize = 8;
/// How far the thread for unimportant work steps back on Linux; 19 is the furthest.
pub const LATER_NICE: i32 = 10;

/// Levels of detail: 0 is everything, this one the least.
pub const LEAST_DETAIL: u8 = 3;
/// Seconds over the limit before a level goes, and seconds with time to spare before it comes back.
pub const DROP_AFTER: f32 = 2.0;
pub const RETURN_AFTER: f32 = 8.0;
/// Part of the limit below which there is time to spare.
pub const EASY: f32 = 0.7;
/// A level that was given back too early makes the next wait twice as long, up to this many seconds.
pub const TOO_EARLY: f32 = 20.0;
pub const LONGEST_WAIT: f32 = 160.0;
/// Seconds without any change after which the wait is short again.
pub const FORGIVEN: f32 = 300.0;
/// Frames per second below this part of the wish are too slow; above, a limiter may be holding them there.
pub const SLOW: f32 = 0.9;
pub const HELD: f32 = 1.05;
/// Megabytes of free memory below which everything goes down to the second lowest level.
pub const TIGHT_MEMORY: f32 = 768.0;
