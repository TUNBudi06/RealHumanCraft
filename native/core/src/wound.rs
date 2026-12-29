//! What can be wrong with one region of a body. Each channel goes from 0, healthy, to 1.

/// Bruise, cut, hole, burn, muscle, bone, bleeding, crooked bone, lost limb, bite, infection,
/// zombie rot, withered flesh, something stuck in it, how good the bandage around it still is, the share of it that
/// stays where it came off, which fingers, toes or ears are gone, whether it only hangs by its skin, a splint on it,
/// how long a tourniquet has been on it, how much too tight its bandage is, the share that gets past a tourniquet
/// that was not turned far enough, how weak its stitches are, whether a joint is out of place (1 the big one of
/// the region, a half one finger), how loose a joint still is that was put back, a plaster cast (1 whole, half
/// cracked), how much burn salve is on it and how numb a local anaesthetic has made it.
pub const CHANNELS: usize = 28;
pub const MUSCLE: usize = 4;
pub const BONE: usize = 5;
pub const BLEED: usize = 6;
pub const CUT_SKIN: usize = 1;
pub const CROOKED: usize = 7;
pub const LOST: usize = 8;
pub const BITE: usize = 9;
pub const INFECTION: usize = 10;
pub const ROT: usize = 11;
pub const WITHER: usize = 12;
pub const STUCK: usize = 13;
pub const BANDAGE: usize = 14;
pub const AT: usize = 15;
/// One bit for each of five, as a share of 31.
pub const DIGITS: usize = 16;
pub const HANG: usize = 17;
pub const SPLINT: usize = 18;
pub const TOURNIQUET: usize = 19;
pub const TIGHT: usize = 20;
pub const SLACK: usize = 21;
pub const SEAM: usize = 22;
pub const DISLOCATED: usize = 23;
pub const LOOSE: usize = 24;
pub const CAST: usize = 25;
pub const SALVE: usize = 26;
pub const NUMBNESS: usize = 27;
/// Channels that open the skin.
pub const OPEN: [usize; 4] = [1, 2, 3, BITE];

/// Share of all blood lost per second through a fully open wound, stump and artery.
pub const WOUND_LOSS: f32 = 0.0012;
pub const STUMP_LOSS: f32 = 0.006;
pub const ARTERY_LOSS: f32 = 0.008;
/// Share that gets past a pressing hand, and past something that sticks in the wound.
pub const PRESSED: f32 = 0.5;
pub const PLUGGED: f32 = 0.3;
/// What a new bandage holds back.
const BANDAGE_HOLDS: f32 = 0.65;

/// Share of blood and germs that get past a bandage.
pub fn let_through(bandage: f32) -> f32 {
    1.0 - BANDAGE_HOLDS * bandage
}
