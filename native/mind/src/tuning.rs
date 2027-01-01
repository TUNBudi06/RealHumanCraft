//! Every number that decides how zombies behave. Lengths in blocks.

/// How far a zombie sees someone who walks upright, and someone who sneaks.
pub const SEES: f32 = 24.0;
pub const SEES_SNEAKING: f32 = 9.0;
/// And someone flat on their belly.
pub const SEES_PRONE: f32 = 5.0;
/// How far it hears someone who runs or fights, and smells someone who bleeds hard.
pub const HEARS: f32 = 32.0;
pub const SMELLS: f32 = 24.0;
/// Arm's length, and thinks of the same hold before it bites.
pub const REACH: f32 = 1.3;
/// Of a sleeper, from the neck: the body in bed runs on 1.4 blocks, and whoever stands on its legs is already there.
pub const REACH_SLEEPER: f32 = 1.9;
pub const BITES_AFTER: u32 = 8;
/// Thinks spent leaning over someone asleep before the bite: long enough to be seen.
pub const BITES_SLEEPER: u32 = 3;
/// How near another must be to be followed.
pub const FOLLOWS: f32 = 10.0;
/// How near a scent must be to start eating.
pub const EATS: f32 = 1.6;
/// Block light from which a zombie hesitates, how much slower it gets, and how near prey makes it forget.
pub const BRIGHT: f32 = 10.0;
pub const HESITATES: f32 = 0.65;
pub const HUNGRY: f32 = 6.0;
/// Speeds as shares of a walking zombie's: with a scent, without legs, and in water.
pub const SNIFFING: f32 = 0.8;
pub const CRAWLS: f32 = 0.5;
pub const WADES: f32 = 0.6;
/// Chance that each of these draws a horde at one look, and how big it is.
pub const BLOOD_PULLS: f32 = 0.25;
pub const NOISE_PULLS: f32 = 0.2;
pub const DEAD_PULL: f32 = 0.1;
pub const HORDE: (u32, u32) = (5, 8);
/// Health below which and bleeding above which a mob changes its mind, and where even hunters run.
pub const HURT: f32 = 0.5;
pub const BLEEDS_BADLY: f32 = 0.6;
pub const NEARLY_DEAD: f32 = 0.2;
/// Blocks a walker climbs and drops in one step, and how many steps ahead it heads.
pub const CLIMBS: f32 = 1.0;
pub const DROPS: f32 = 3.0;
pub const LOOKS_AHEAD: usize = 2;
/// Half the width of a walker.
pub const HALF_WIDTH: f32 = 0.3;
