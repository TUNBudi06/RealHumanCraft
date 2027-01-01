//! One think of every zombie: the nearest thing it notices wins, and those who notice nothing follow those who did.

use crate::tuning::*;

/// Zombies, targets, scents.
pub const HEAD: usize = 3;
/// Where (x y z), thinks it has held someone, which target it holds (-1 none), has lost its legs, is in water, block light.
pub const ZOMBIE: usize = 8;
/// Where, how hard it bleeds, lies on the floor, how loud (0 to 1), sneaks (2 flat on the belly, 3 asleep in bed).
pub const TARGET: usize = 7;
/// Where, how far it reaches, 1 if it can be eaten.
pub const SCENT: usize = 5;
/// Act, goal (x y z), speed, target or -1.
pub const ZOMBIE_OUT: usize = 6;

#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Act {
    Wander,
    Chase,
    Grab,
    Bite,
    Sniff,
    Eat,
}

fn far(a: &[f32], b: &[f32]) -> f32 {
    (0..3).map(|i| (a[i] - b[i]).powi(2)).sum::<f32>().sqrt()
}

/// How strongly a zombie is drawn to someone: nearer is stronger, and nothing if it cannot notice them.
fn notices(z: &[f32], t: &[f32]) -> Option<f32> {
    let d = far(z, t);
    let sight = match t[6] as u8 {
        0 | 3 => SEES,
        1 => SEES_SNEAKING,
        _ => SEES_PRONE,
    };
    let reach = sight.max(HEARS * t[5]).max(SMELLS * t[3]);
    (d <= reach).then(|| d - 4.0 * t[3] - 4.0 * t[4])
}

/// Writes ZOMBIE_OUT per zombie; returns the floats written.
pub fn think(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let (head, rest) = input.split_at_checked(HEAD)?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let (zombies, rest) = rest.split_at_checked((head[0] as usize).checked_mul(ZOMBIE)?)?;
    let (targets, rest) = rest.split_at_checked((head[1] as usize).checked_mul(TARGET)?)?;
    let scents = rest.get(..(head[2] as usize).checked_mul(SCENT)?)?;
    let count = zombies.len() / ZOMBIE;
    let out = out.get_mut(..count * ZOMBIE_OUT)?;
    for (z, o) in zombies.chunks_exact(ZOMBIE).zip(out.chunks_exact_mut(ZOMBIE_OUT)) {
        let (act, goal, who) = decide(z, targets, scents);
        let mut speed = match act {
            Act::Sniff => SNIFFING,
            _ => 1.0,
        };
        let near = who >= 0.0 && far(z, &goal) < HUNGRY;
        if z[7] >= BRIGHT && !near {
            speed *= HESITATES;
        }
        if z[5] > 0.0 {
            speed *= CRAWLS;
        }
        if z[6] > 0.0 {
            speed *= WADES;
        }
        o.copy_from_slice(&[act as u8 as f32, goal[0], goal[1], goal[2], speed, who]);
    }
    // Who noticed nothing goes along with a neighbour who did: that makes a horde.
    let drawn: Vec<[f32; 3]> = zombies
        .chunks_exact(ZOMBIE)
        .zip(out.chunks_exact(ZOMBIE_OUT))
        .filter(|(_, o)| o[0] != 0.0)
        .map(|(z, _)| [z[0], z[1], z[2]])
        .collect();
    let goals: Vec<[f32; 3]> = out.chunks_exact(ZOMBIE_OUT).filter(|o| o[0] != 0.0).map(|o| [o[1], o[2], o[3]]).collect();
    for (z, o) in zombies.chunks_exact(ZOMBIE).zip(out.chunks_exact_mut(ZOMBIE_OUT)) {
        if o[0] != 0.0 {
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

fn decide(z: &[f32], targets: &[f32], scents: &[f32]) -> (Act, [f32; 3], f32) {
    let best =
        targets.chunks_exact(TARGET).enumerate().filter_map(|(i, t)| notices(z, t).map(|s| (s, i, t))).min_by(|a, b| a.0.total_cmp(&b.0));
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
    let scent = scents.chunks_exact(SCENT).map(|s| (far(z, s), s)).filter(|(d, s)| *d <= s[3]).min_by(|a, b| a.0.total_cmp(&b.0));
    match scent {
        Some((d, s)) => (if d < EATS && s[4] > 0.0 { Act::Eat } else { Act::Sniff }, [s[0], s[1], s[2]], -1.0),
        None => (Act::Wander, [z[0], z[1], z[2]], -1.0),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn one(zombies: &[[f32; ZOMBIE]], targets: &[[f32; TARGET]], scents: &[[f32; SCENT]]) -> Vec<f32> {
        let mut input = vec![zombies.len() as f32, targets.len() as f32, scents.len() as f32];
        input.extend(zombies.iter().flatten().chain(targets.iter().flatten()).chain(scents.iter().flatten()));
        let mut out = vec![0.0; zombies.len() * ZOMBIE_OUT];
        think(&input, &mut out).unwrap();
        out
    }

    const AT: [f32; ZOMBIE] = [0.0, 0.0, 0.0, 0.0, -1.0, 0.0, 0.0, 0.0];

    fn someone(x: f32, bleeds: f32, noise: f32, sneaks: f32) -> [f32; TARGET] {
        [x, 0.0, 0.0, bleeds, 0.0, noise, sneaks]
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
        assert_eq!(one(&[AT], &[], &[[1.0, 0.0, 0.0, 16.0, 1.0]])[0], Act::Eat as u8 as f32);
        assert_eq!(one(&[AT], &[], &[[8.0, 0.0, 0.0, 16.0, 1.0]])[0], Act::Sniff as u8 as f32);
    }

    #[test]
    fn a_horde_follows_the_one_that_smells_it_and_light_slows() {
        let mut behind = AT;
        behind[0] = -8.0;
        let out = one(&[AT, behind], &[], &[[12.0, 0.0, 0.0, 13.0, 0.0]]);
        assert_eq!((out[ZOMBIE_OUT], out[ZOMBIE_OUT + 1]), (Act::Sniff as u8 as f32, 12.0));
        let mut lit = AT;
        lit[7] = 14.0;
        assert!(one(&[lit], &[someone(12.0, 0.0, 0.0, 0.0)], &[])[4] < 1.0);
        assert!(think(&[1.0, 0.0, 0.0], &mut [0.0; 6]).is_none());
    }
}
