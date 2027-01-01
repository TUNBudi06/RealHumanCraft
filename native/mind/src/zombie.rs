//! One think of every zombie: the nearest thing it notices wins, and those who notice nothing follow those who did.
//!
//! The sun does not burn them (unless the server asks for it) but dazzles them blind: in direct sunlight they see
//! nothing and only hear and smell, walk slowly, stumble and look for shade; their eyes come back slowly once out of
//! it. Blood is smelt further downwind, and a trail of drops is followed towards its fresh end.

use crate::tuning::*;

/// Zombies, targets, scents; the wind over the ground (x, z: its length is how strong, 0 to 1); 1 if the sun may burn;
/// 1 if it dazzles.
pub const HEAD: usize = 7;
/// Where (x y z), thinks it has held someone, which target it holds (-1 none), has lost its legs, is in water, block
/// light, light in its eyes now (direct sun 1), how dazzled it still was, a roll (0 to 1), whether shade is known and
/// where (x y z).
pub const ZOMBIE: usize = 15;
/// Where, how hard it bleeds, lies on the floor, how loud (0 to 1), sneaks (2 flat on the belly, 3 asleep in bed).
pub const TARGET: usize = 7;
/// Where, how far it reaches, 1 if it can be eaten, its age in seconds, 1 if it is a smell (0 a sound).
pub const SCENT: usize = 7;
/// Act, goal (x y z), speed, target or -1, how dazzled it is now, 1 if it stumbles, 1 if the sun may burn it.
pub const ZOMBIE_OUT: usize = 9;

#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Act {
    Wander,
    Chase,
    Grab,
    Bite,
    Sniff,
    Eat,
    /// Blind in the sun: off to the shade.
    Shelter,
}

fn far(a: &[f32], b: &[f32]) -> f32 {
    (0..3).map(|i| (a[i] - b[i]).powi(2)).sum::<f32>().sqrt()
}

/// How far a smell from `from` carries to `to` with this wind, as a share of its reach.
fn carried(from: &[f32], to: &[f32], wind: [f32; 2]) -> f32 {
    let strength = (wind[0] * wind[0] + wind[1] * wind[1]).sqrt().min(1.0);
    let (dx, dz) = (to[0] - from[0], to[2] - from[2]);
    let apart = (dx * dx + dz * dz).sqrt();
    if strength < 1e-3 || apart < 1e-3 {
        return 1.0;
    }
    let along = (dx * wind[0] + dz * wind[1]) / (apart * strength.max(1e-3)) * strength;
    1.0 + DOWNWIND * along.max(0.0) - UPWIND * (-along).max(0.0)
}

/// How dazzled a zombie is after this think: at once in light, slowly back out of it.
fn glare(z: &[f32]) -> f32 {
    if z[8] >= SUN_BLINDS {
        1.0
    } else {
        (z[9] - THINK_SECONDS / GLARE_FADES).clamp(0.0, 1.0)
    }
}

/// How strongly a zombie is drawn to someone: nearer is stronger, and nothing if it cannot notice them.
fn notices(z: &[f32], t: &[f32], dazzled: f32, wind: [f32; 2]) -> Option<f32> {
    let d = far(z, t);
    let sight = match t[6] as u8 {
        0 | 3 => SEES,
        1 => SEES_SNEAKING,
        _ => SEES_PRONE,
    };
    let sight = if dazzled > BLIND { 0.0 } else { sight * (1.0 - dazzled / BLIND) };
    let reach = sight.max(HEARS * t[5]).max(SMELLS * t[3] * carried(t, z, wind));
    (reach > 0.0 && d <= reach).then(|| d - 4.0 * t[3] - 4.0 * t[4])
}

/// Writes ZOMBIE_OUT per zombie; returns the floats written.
pub fn think(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let (head, rest) = input.split_at_checked(HEAD)?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let wind = [head[3], head[4]];
    let burns = if head[5] > 0.0 { 1.0 } else { 0.0 };
    let dazzles = head[6] > 0.0;
    let (zombies, rest) = rest.split_at_checked((head[0] as usize).checked_mul(ZOMBIE)?)?;
    let (targets, rest) = rest.split_at_checked((head[1] as usize).checked_mul(TARGET)?)?;
    let scents = rest.get(..(head[2] as usize).checked_mul(SCENT)?)?;
    let count = zombies.len() / ZOMBIE;
    let out = out.get_mut(..count * ZOMBIE_OUT)?;
    for (z, o) in zombies.chunks_exact(ZOMBIE).zip(out.chunks_exact_mut(ZOMBIE_OUT)) {
        let dazzled = if dazzles { glare(z) } else { 0.0 };
        let blind = dazzled > BLIND;
        let (mut act, mut goal, who) = decide(z, targets, scents, dazzled, wind);
        // Nothing to go for, and the sun in its eyes: it gropes its way into the shade.
        if act == Act::Wander && blind && z[11] > 0.0 && z[8] >= SUN_BLINDS {
            act = Act::Shelter;
            goal = [z[12], z[13], z[14]];
        }
        let mut speed = match act {
            Act::Sniff => SNIFFING,
            _ => 1.0,
        };
        let near = who >= 0.0 && far(z, &goal) < HUNGRY;
        if z[7] >= BRIGHT && !near {
            speed *= HESITATES;
        }
        if blind {
            speed *= BLIND_PACE;
        }
        if z[5] > 0.0 {
            speed *= CRAWLS;
        }
        if z[6] > 0.0 {
            speed *= WADES;
        }
        let holding = matches!(act, Act::Grab | Act::Bite | Act::Eat);
        let stumbles = if blind && !holding && z[10] < STUMBLES { 1.0 } else { 0.0 };
        o.copy_from_slice(&[act as u8 as f32, goal[0], goal[1], goal[2], speed, who, dazzled, stumbles, burns]);
    }
    // Who noticed nothing goes along with a neighbour who did: that makes a horde. One that is blind does not see who
    // to go along with.
    let drawn: Vec<[f32; 3]> = zombies
        .chunks_exact(ZOMBIE)
        .zip(out.chunks_exact(ZOMBIE_OUT))
        .filter(|(_, o)| o[0] != 0.0 && o[0] != Act::Shelter as u8 as f32)
        .map(|(z, _)| [z[0], z[1], z[2]])
        .collect();
    let goals: Vec<[f32; 3]> =
        out.chunks_exact(ZOMBIE_OUT).filter(|o| o[0] != 0.0 && o[0] != Act::Shelter as u8 as f32).map(|o| [o[1], o[2], o[3]]).collect();
    for (z, o) in zombies.chunks_exact(ZOMBIE).zip(out.chunks_exact_mut(ZOMBIE_OUT)) {
        if o[0] != 0.0 || o[6] > BLIND {
            continue;
        }
        let near = drawn.iter().zip(&goals).map(|(at, goal)| (far(z, at), goal)).filter(|(d, _)| *d < FOLLOWS);
        if let Some((_, goal)) = near.min_by(|a, b| a.0.total_cmp(&b.0)) {
            o[..4].copy_from_slice(&[Act::Sniff as u8 as f32, goal[0], goal[1], goal[2]]);
            o[4] = SNIFFING;
        }
    }
    Some(count * ZOMBIE_OUT)
}

fn decide(z: &[f32], targets: &[f32], scents: &[f32], dazzled: f32, wind: [f32; 2]) -> (Act, [f32; 3], f32) {
    let best = targets
        .chunks_exact(TARGET)
        .enumerate()
        .filter_map(|(i, t)| notices(z, t, dazzled, wind).map(|s| (s, i, t)))
        .min_by(|a, b| a.0.total_cmp(&b.0));
    let reach = |t: &[f32]| if t[6] as u8 == 3 { REACH_SLEEPER } else { REACH };
    // A hand that holds someone does not let go for a better smell.
    let held = (z[4] >= 0.0).then(|| targets.chunks_exact(TARGET).nth(z[4] as usize)).flatten().filter(|t| far(z, t) <= reach(t) * 1.5);
    let found = held.map(|t| (z[4] as usize, t)).or(best.map(|(_, i, t)| (i, t)));
    if let Some((i, t)) = found {
        let act = if far(z, t) > reach(t) && held.is_none() {
            Act::Chase
        } else if z[3] as u32 >= if t[6] as u8 == 3 { BITES_SLEEPER } else { BITES_AFTER } {
            Act::Bite
        } else {
            Act::Grab
        };
        return (act, [t[0], t[1], t[2]], i as f32);
    }
    // Of the smells and sounds in reach, the nearest and freshest; a drop already reached leads on to the next.
    let scent = scents
        .chunks_exact(SCENT)
        .map(|s| (far(z, s), s))
        .filter(|(d, s)| *d <= s[3] * if s[6] > 0.0 { carried(s, z, wind) } else { 1.0 } && (s[4] > 0.0 || *d > REACHED))
        .map(|(d, s)| (d + AGE_COST * s[5], d, s))
        .min_by(|a, b| a.0.total_cmp(&b.0));
    match scent {
        Some((_, d, s)) => (if d < EATS && s[4] > 0.0 { Act::Eat } else { Act::Sniff }, [s[0], s[1], s[2]], -1.0),
        None => (Act::Wander, [z[0], z[1], z[2]], -1.0),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn with(wind: [f32; 2], zombies: &[[f32; ZOMBIE]], targets: &[[f32; TARGET]], scents: &[[f32; SCENT]]) -> Vec<f32> {
        let mut input = vec![zombies.len() as f32, targets.len() as f32, scents.len() as f32, wind[0], wind[1], 0.0, 1.0];
        input.extend(zombies.iter().flatten().chain(targets.iter().flatten()).chain(scents.iter().flatten()));
        let mut out = vec![0.0; zombies.len() * ZOMBIE_OUT];
        think(&input, &mut out).unwrap();
        out
    }

    fn one(zombies: &[[f32; ZOMBIE]], targets: &[[f32; TARGET]], scents: &[[f32; SCENT]]) -> Vec<f32> {
        with([0.0, 0.0], zombies, targets, scents)
    }

    const AT: [f32; ZOMBIE] = [0.0, 0.0, 0.0, 0.0, -1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.5, 0.0, 0.0, 0.0, 0.0];

    fn someone(x: f32, bleeds: f32, noise: f32, sneaks: f32) -> [f32; TARGET] {
        [x, 0.0, 0.0, bleeds, 0.0, noise, sneaks]
    }

    fn smell(x: f32, reach: f32, eats: f32, age: f32) -> [f32; SCENT] {
        [x, 0.0, 0.0, reach, eats, age, 1.0]
    }

    fn in_sun() -> [f32; ZOMBIE] {
        let mut z = AT;
        z[8] = 1.0;
        z
    }

    #[test]
    fn a_sleeper_is_bitten_without_a_wrestle() {
        let mut z = AT;
        z[3] = BITES_SLEEPER as f32;
        assert_eq!(one(&[z], &[someone(1.0, 0.0, 0.0, 3.0)], &[])[0], Act::Bite as u8 as f32);
        assert_eq!(one(&[z], &[someone(1.0, 0.0, 0.0, 0.0)], &[])[0], Act::Grab as u8 as f32);
    }

    #[test]
    fn standing_on_the_legs_of_a_sleeper_is_near_enough() {
        assert_eq!(one(&[AT], &[someone(1.5, 0.0, 0.0, 3.0)], &[])[0], Act::Grab as u8 as f32);
        assert_eq!(one(&[AT], &[someone(1.5, 0.0, 0.0, 0.0)], &[])[0], Act::Chase as u8 as f32);
    }

    #[test]
    fn it_sees_hears_and_smells() {
        let act = |t: [f32; TARGET]| one(&[AT], &[t], &[])[0];
        assert_eq!(act(someone(15.0, 0.0, 0.0, 0.0)), Act::Chase as u8 as f32);
        assert_eq!(act(someone(15.0, 0.0, 0.0, 1.0)), Act::Wander as u8 as f32);
        assert_eq!(act(someone(30.0, 0.0, 1.0, 1.0)), Act::Chase as u8 as f32);
        // A soft step carries less far, and someone flat is only seen close by.
        assert_eq!(act(someone(12.0, 0.0, 0.05, 1.0)), Act::Wander as u8 as f32);
        assert_eq!(act(someone(12.0, 0.0, 0.45, 1.0)), Act::Chase as u8 as f32);
        assert_eq!(act(someone(7.0, 0.0, 0.0, 2.0)), Act::Wander as u8 as f32);
        assert_eq!(act(someone(4.0, 0.0, 0.0, 2.0)), Act::Chase as u8 as f32);
        assert_eq!(act(someone(20.0, 1.0, 0.0, 1.0)), Act::Chase as u8 as f32);
    }

    #[test]
    fn it_grabs_before_it_bites_and_eats_the_dead() {
        let mut z = AT;
        assert_eq!(one(&[z], &[someone(1.0, 0.0, 0.0, 0.0)], &[])[0], Act::Grab as u8 as f32);
        (z[3], z[4]) = (BITES_AFTER as f32, 0.0);
        assert_eq!(one(&[z], &[someone(1.0, 0.0, 0.0, 0.0)], &[])[0], Act::Bite as u8 as f32);
        assert_eq!(one(&[AT], &[], &[smell(1.0, 16.0, 1.0, 0.0)])[0], Act::Eat as u8 as f32);
        assert_eq!(one(&[AT], &[], &[smell(8.0, 16.0, 1.0, 0.0)])[0], Act::Sniff as u8 as f32);
    }

    #[test]
    fn a_horde_follows_the_one_that_smells_it_and_light_slows() {
        let mut behind = AT;
        behind[0] = -8.0;
        let out = one(&[AT, behind], &[], &[[12.0, 0.0, 0.0, 13.0, 0.0, 0.0, 0.0]]);
        assert_eq!((out[ZOMBIE_OUT], out[ZOMBIE_OUT + 1]), (Act::Sniff as u8 as f32, 12.0));
        let mut lit = AT;
        lit[7] = 14.0;
        assert!(one(&[lit], &[someone(12.0, 0.0, 0.0, 0.0)], &[])[4] < 1.0);
        assert!(think(&[1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0], &mut [0.0; ZOMBIE_OUT]).is_none());
    }

    #[test]
    fn in_the_sun_it_is_blind_but_hears_and_smells_and_never_burns() {
        let z = in_sun();
        // Seen in the shade, not in the sun.
        assert_eq!(one(&[AT], &[someone(10.0, 0.0, 0.0, 0.0)], &[])[0], Act::Chase as u8 as f32);
        let out = one(&[z], &[someone(10.0, 0.0, 0.0, 0.0)], &[]);
        assert_eq!(out[0], Act::Wander as u8 as f32);
        assert_eq!((out[6], out[8]), (1.0, 0.0), "dazzled, and the sun does not burn");
        // Heard and smelt all the same, and gone after slowly.
        let heard = one(&[z], &[someone(10.0, 0.0, 1.0, 0.0)], &[]);
        assert_eq!(heard[0], Act::Chase as u8 as f32);
        assert!(heard[4] <= BLIND_PACE);
        assert_eq!(one(&[z], &[someone(10.0, 0.8, 0.0, 0.0)], &[])[0], Act::Chase as u8 as f32);
        // Someone who hits it is still felt.
        assert_eq!(one(&[z], &[someone(1.0, 0.0, 0.0, 0.0)], &[])[0], Act::Wander as u8 as f32);
        let mut input = vec![1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0];
        input.extend(z);
        let mut out = [0.0; ZOMBIE_OUT];
        think(&input, &mut out).unwrap();
        assert_eq!(out[8], 1.0, "a server that wants them to burn gets it");
        assert_eq!(out[6], 0.0, "and one that wants no dazzling gets none");
    }

    #[test]
    fn out_of_the_sun_the_eyes_come_back_slowly() {
        let mut z = AT;
        z[9] = 1.0;
        let mut thinks = 0;
        loop {
            let out = one(&[z], &[someone(10.0, 0.0, 0.0, 0.0)], &[]);
            if out[0] == Act::Chase as u8 as f32 {
                break;
            }
            z[9] = out[6];
            thinks += 1;
            assert!(thinks < 100, "never sees again");
        }
        let seconds = thinks as f32 * THINK_SECONDS;
        assert!((1.5..=5.0).contains(&seconds), "{seconds} s");
        // In a dark house or a cave in the middle of the day it sees as at night.
        let mut cave = AT;
        cave[8] = 0.2;
        assert_eq!(one(&[cave], &[someone(10.0, 0.0, 0.0, 0.0)], &[])[0], Act::Chase as u8 as f32);
    }

    #[test]
    fn blind_it_stumbles_now_and_then_and_looks_for_shade() {
        let mut z = in_sun();
        (z[11], z[12], z[13], z[14]) = (1.0, 5.0, 0.0, 3.0);
        let out = one(&[z], &[], &[]);
        assert_eq!((out[0], out[1], out[3]), (Act::Shelter as u8 as f32, 5.0, 3.0));
        assert_eq!(out[7], 0.0);
        z[10] = 0.0;
        assert_eq!(one(&[z], &[], &[])[7], 1.0);
        // Blind, it does not follow a neighbour it cannot see.
        let mut seer = AT;
        seer[0] = 3.0;
        let mut blind = in_sun();
        blind[0] = -3.0;
        let out = one(&[seer, blind], &[someone(14.0, 0.0, 0.0, 0.0)], &[]);
        assert_eq!(out[0], Act::Chase as u8 as f32);
        assert_eq!(out[ZOMBIE_OUT], Act::Wander as u8 as f32);
    }

    #[test]
    fn blood_is_smelt_further_downwind_and_a_trail_is_followed_to_its_fresh_end() {
        let bleeder = someone(30.0, 1.0, 0.0, 1.0);
        assert_eq!(one(&[AT], &[bleeder], &[])[0], Act::Wander as u8 as f32);
        // Wind from the bleeder towards the zombie (blowing to -x) carries it; against it, not.
        assert_eq!(with([-1.0, 0.0], &[AT], &[bleeder], &[])[0], Act::Chase as u8 as f32);
        assert_eq!(with([1.0, 0.0], &[AT], &[someone(20.0, 1.0, 0.0, 1.0)], &[])[0], Act::Wander as u8 as f32);
        // Standing on a drop: the fresher one ahead, not the older one behind.
        let trail = [smell(0.5, 16.0, 0.0, 40.0), smell(-2.0, 16.0, 0.0, 44.0), smell(2.2, 16.0, 0.0, 36.0)];
        let out = one(&[AT], &[], &trail);
        assert_eq!((out[0], out[1]), (Act::Sniff as u8 as f32, 2.2));
        // An old trail far off is not worth more than a fresh one near.
        let out = one(&[AT], &[], &[smell(3.0, 16.0, 0.0, 200.0), smell(8.0, 16.0, 0.0, 1.0)]);
        assert_eq!(out[1], 8.0);
    }
}
