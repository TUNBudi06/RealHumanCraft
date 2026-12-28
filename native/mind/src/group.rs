//! What a whole neighbourhood does: whether a horde gathers, and whether a hurt mob runs or rages.

use crate::tuning::*;

/// How many zombies gather now, 0 for none. `blood` is how hard someone bleeds, `rare` a dark night of the few,
/// `roll` from 0 to 1.
pub fn horde(blood: f32, noises: f32, dead: f32, rare: bool, roll: f32) -> u32 {
    let pull = BLOOD_PULLS * blood.min(1.0) + NOISE_PULLS * noises.min(3.0) + DEAD_PULL * dead.min(3.0) + if rare { 1.0 } else { 0.0 };
    if roll >= pull.min(1.0) {
        return 0;
    }
    let (least, most) = HORDE;
    least + ((roll * 997.0).fract() * (most - least + 1) as f32) as u32
}

#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Mood {
    Calm,
    Flee,
    Rage,
}

/// What a mob that is not a zombie does with `health` left (0 to 1) and `bleeding`.
pub fn mood(health: f32, bleeding: f32, hunter: bool) -> Mood {
    if health > HURT && bleeding < BLEEDS_BADLY {
        Mood::Calm
    } else if hunter && health > NEARLY_DEAD {
        Mood::Rage
    } else {
        Mood::Flee
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn blood_draws_a_horde_and_nothing_draws_none() {
        assert_eq!(horde(0.0, 0.0, 0.0, false, 0.0), 0);
        for i in 0..100 {
            let n = horde(1.0, 3.0, 3.0, true, i as f32 / 100.0);
            assert!((HORDE.0..=HORDE.1).contains(&n), "{n}");
        }
    }

    #[test]
    fn the_hurt_run_but_hunters_rage_first() {
        assert_eq!(mood(1.0, 0.0, false), Mood::Calm);
        assert_eq!(mood(0.4, 0.0, false), Mood::Flee);
        assert_eq!(mood(0.4, 0.0, true), Mood::Rage);
        assert_eq!(mood(0.1, 0.0, true), Mood::Flee);
    }
}
