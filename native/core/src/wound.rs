//! What can be wrong with one region of a body. Each channel goes from 0, healthy, to 1.

/// Bruise, cut, hole, burn, muscle, bone, bleeding, crooked bone, lost limb, bite, infection,
/// zombie rot, withered flesh, something stuck in it, and how good the bandage around it still is.
pub const CHANNELS: usize = 15;
pub const MUSCLE: usize = 4;
pub const BONE: usize = 5;
pub const BLEED: usize = 6;
pub const CROOKED: usize = 7;
pub const LOST: usize = 8;
pub const BITE: usize = 9;
pub const INFECTION: usize = 10;
pub const ROT: usize = 11;
pub const WITHER: usize = 12;
pub const STUCK: usize = 13;
pub const BANDAGE: usize = 14;
/// Channels that open the skin.
pub const OPEN: [usize; 4] = [1, 2, 3, BITE];
