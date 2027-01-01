//! A zombie after someone it can no longer see: whether it still knows they are there, whether it keeps on, and how
//! hard it goes at the doors in its way. Whoever shuts a door is not forgotten the moment it shuts; only a long
//! silence, with nothing heard or smelled, makes the zombie give up.

use crate::tuning::*;

/// Ticks since it saw them (0: sees them now), ticks since it last saw, heard or smelled them, how far they are,
/// how loud they are (0 to 1), how hard they bleed (0 to 1), how they lie (0 up, 1 sneaking, 2 flat, 3 asleep),
/// the door it went at last tick (0 none, 1 wood, 2 iron), how many others go at the same door,
/// the difficulty (0 peaceful to 3 hard), and whether mobs may break blocks (0 or 1).
pub const PURSUER: usize = 10;
/// Whether it keeps after them, whether it senses them now, which doors it breaks (0 none, 1 wood, 2 iron too),
/// the share of a door one tick of its blows breaks, and how near other prey must be to take their place.
pub const PURSUE_OUT: usize = 5;

/// A door between muffles what comes through it.
const MUFFLED: f32 = 0.6;
/// Within this a zombie smells living flesh through a door, however quiet.
const NOSE: f32 = 3.0;
/// Ticks without seeing, hearing or smelling them before it gives up.
const PATIENCE: f32 = 1200.0;
/// Ticks of blows a wooden door stands on hard, normal and easy; an iron one stands this many times longer.
const WOOD: [f32; 3] = [240.0, 360.0, 480.0];
const IRON: f32 = 5.0;
/// Each other zombie at the same door adds this much, up to so many of them.
const SHOVE: f32 = 0.5;
const CROWD: f32 = 4.0;
/// Other prey closer than this may take its place while it goes after someone unseen.
const SWITCH: f32 = 3.0;

/// Writes PURSUE_OUT per row; returns the floats written.
pub fn pursue(input: &[f32], out: &mut [f32]) -> Option<usize> {
    if input.len() % PURSUER != 0 || !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let count = input.len() / PURSUER;
    let out = out.get_mut(..count * PURSUE_OUT)?;
    for (z, o) in input.chunks_exact(PURSUER).zip(out.chunks_exact_mut(PURSUE_OUT)) {
        o.copy_from_slice(&one(z));
    }
    Some(count * PURSUE_OUT)
}

fn one(z: &[f32]) -> [f32; PURSUE_OUT] {
    let (unseen, unsensed, far, loud, bleeds) = (z[0].max(0.0), z[1].max(0.0), z[2].max(0.0), z[3].clamp(0.0, 1.0), z[4].clamp(0.0, 1.0));
    let sees = unseen == 0.0;
    let muffle = if sees { 1.0 } else { MUFFLED };
    // Asleep, one snores; flat or sneaking, the steps are soft, which `loud` already says.
    let snores = if z[5] as u8 == 3 { 0.3 } else { 0.0 };
    let hears = far <= HEARS * loud.max(snores) * muffle;
    let smells = far <= SMELLS * bleeds || far <= NOSE;
    let senses = sees || hears || smells;
    let keep = senses || unsensed < PATIENCE;
    let difficulty = z[8] as i32;
    let griefs = z[9] > 0.0 && difficulty > 0;
    // Wood when it is after someone; iron only when it knows they are right there.
    let breaks = match () {
        () if !keep || !griefs => 0.0,
        () if senses && !sees => 2.0,
        () => 1.0,
    };
    let door = z[6] as i32;
    let rate = if breaks == 0.0 || door == 0 || door == 2 && breaks < 2.0 {
        0.0
    } else {
        let wood = WOOD[(3 - difficulty.clamp(1, 3)) as usize];
        let ticks = if door == 2 { wood * IRON } else { wood };
        (1.0 + SHOVE * z[7].clamp(0.0, CROWD)) / ticks
    };
    [f32::from(u8::from(keep)), f32::from(u8::from(senses)), breaks, rate, if sees { f32::MAX } else { SWITCH }]
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Unseen for so long, last sensed so long ago, this far, this loud, this bloody.
    fn row(unseen: f32, unsensed: f32, far: f32, loud: f32, bleeds: f32) -> [f32; PURSUER] {
        [unseen, unsensed, far, loud, bleeds, 0.0, 0.0, 0.0, 2.0, 1.0]
    }

    fn ask(rows: &[[f32; PURSUER]]) -> Vec<f32> {
        let input: Vec<f32> = rows.iter().flatten().copied().collect();
        let mut out = vec![0.0; rows.len() * PURSUE_OUT];
        assert_eq!(pursue(&input, &mut out), Some(out.len()));
        out
    }

    #[test]
    fn a_shut_door_is_not_forgotten_at_once() {
        // Just shut, and quiet behind it at eight blocks: it keeps on, as it saw them a moment ago.
        let o = ask(&[row(5.0, 5.0, 8.0, 0.0, 0.0)]);
        assert_eq!((o[0], o[1]), (1.0, 0.0));
        // Right behind the door it smells them however quiet they are, and goes at the door.
        let o = ask(&[row(600.0, 600.0, 2.0, 0.0, 0.0)]);
        assert_eq!((o[0], o[1], o[2]), (1.0, 1.0, 2.0));
        // Someone who runs about in there is heard through it.
        assert_eq!(ask(&[row(600.0, 600.0, 15.0, 1.0, 0.0)])[1], 1.0);
        // But not a soft step far off, through a door.
        assert_eq!(ask(&[row(600.0, 600.0, 15.0, 0.1, 0.0)])[1], 0.0);
        // Blood carries.
        assert_eq!(ask(&[row(600.0, 600.0, 18.0, 0.0, 1.0)])[1], 1.0);
    }

    #[test]
    fn a_long_silence_makes_it_give_up() {
        assert_eq!(ask(&[row(1100.0, 1100.0, 10.0, 0.0, 0.0)])[0], 1.0);
        assert_eq!(ask(&[row(1300.0, 1300.0, 10.0, 0.0, 0.0)])[0], 0.0);
        // Seen again, it is after them whatever came before.
        assert_eq!(ask(&[row(0.0, 0.0, 30.0, 0.0, 0.0)])[0], 1.0);
    }

    #[test]
    fn doors_give_way_slower_in_iron_on_easy_and_faster_to_many() {
        let at = |door: f32, helpers: f32, difficulty: f32| {
            let mut r = row(40.0, 0.0, 2.0, 0.0, 0.0);
            (r[6], r[7], r[8]) = (door, helpers, difficulty);
            ask(&[r])[3]
        };
        let wood = at(1.0, 0.0, 3.0);
        assert!((wood - 1.0 / 240.0).abs() < 1e-6);
        assert!(at(2.0, 0.0, 3.0) < wood / 4.0 && at(2.0, 0.0, 3.0) > 0.0);
        assert!(at(1.0, 0.0, 1.0) < at(1.0, 0.0, 2.0) && at(1.0, 0.0, 2.0) < wood);
        assert!(at(1.0, 3.0, 3.0) > wood * 2.0);
        // Beyond a crowd, more bodies don't help.
        assert_eq!(at(1.0, 9.0, 3.0), at(1.0, 4.0, 3.0));
        // Peaceful, or with griefing off, it breaks nothing.
        assert_eq!(at(1.0, 0.0, 0.0), 0.0);
        let mut off = row(40.0, 0.0, 2.0, 0.0, 0.0);
        (off[6], off[9]) = (1.0, 0.0);
        assert_eq!(ask(&[off])[2], 0.0);
    }

    #[test]
    fn while_it_cannot_see_its_prey_only_someone_close_takes_its_place() {
        assert_eq!(ask(&[row(40.0, 0.0, 5.0, 0.0, 0.0)])[4], SWITCH);
        assert_eq!(ask(&[row(0.0, 0.0, 5.0, 0.0, 0.0)])[4], f32::MAX);
        assert!(pursue(&[1.0; PURSUER - 1], &mut [0.0; PURSUE_OUT]).is_none());
        assert!(pursue(&[f32::NAN; PURSUER], &mut [0.0; PURSUE_OUT]).is_none());
    }
}
