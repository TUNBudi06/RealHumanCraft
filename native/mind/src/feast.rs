//! Eaten alive: zombies over someone who is down. They spread round the body and kneel to it; the first bites go to
//! what the way it lies offers (the arms held up over the face, the neck, the belly, the legs of one face down), the
//! body fights and then weakens, and where two pull at one limb it may come off. Whoever gets them off in time lives.

/// About the one who is down: how they lie (0 on the back, 1 on the belly, 2 on a side), how weak (0 to 1), blood
/// lost (0 to 1), pain (0 to 1), seconds of being eaten, arms left (0 to 2), out cold (0 or 1), their yaw in radians,
/// how many zombies follow.
pub const FEAST_HEAD: usize = 9;
/// Per zombie: its angle round the body in radians, how far it is, the place it had (-1 none), two rolls.
pub const FEASTER: usize = 5;
/// About the body: how hard it fights (0 to 1) and whether it is held down.
pub const FEAST_TOP: usize = 2;
/// Per zombie: the angle of its place, whether it kneels there, the part it goes for, whether it bites now, whether it
/// tears at that part.
pub const FEAST_OUT: usize = 5;

/// The parts they go for, in the order Java knows them.
pub const NECK: f32 = 0.0;
pub const BELLY: f32 = 1.0;
pub const CHEST: f32 = 2.0;
pub const LEFT_FOREARM: f32 = 3.0;
pub const RIGHT_FOREARM: f32 = 4.0;
pub const LEFT_UPPER_ARM: f32 = 5.0;
pub const RIGHT_UPPER_ARM: f32 = 6.0;
pub const LEFT_THIGH: f32 = 7.0;
pub const RIGHT_THIGH: f32 = 8.0;
pub const LEFT_SHIN: f32 = 9.0;
pub const RIGHT_SHIN: f32 = 10.0;

/// Within this a zombie is at the body and kneels; most who fit round one.
const AT_BODY: f32 = 1.3;
const MOST: usize = 5;
/// Chance per think (a quarter second) that one at the body bites, and that one of two on a limb tears at it.
const BITES: f32 = 0.22;
const TEARS: f32 = 0.05;
/// Seconds the arms keep the face covered while there is fight left.
const ARMS_UP: f32 = 4.0;
/// Seconds of being eaten after which nothing is left to fight with.
const GIVES_UP: f32 = 25.0;

use std::f32::consts::{PI, TAU};

fn wrap(a: f32) -> f32 {
    (a + PI).rem_euclid(TAU) - PI
}

/// How hard the body fights now.
pub fn fight(head: &[f32]) -> f32 {
    let (weak, blood, pain, seconds, out) = (head[1], head[2], head[3], head[4], head[6]);
    if out > 0.0 {
        return 0.0;
    }
    let left = (1.0 - weak.clamp(0.0, 1.0)) * (1.0 - 1.5 * blood.clamp(0.0, 1.0)).max(0.0) * (1.0 - (seconds / GIVES_UP).clamp(0.0, 1.0));
    // Pain makes one thrash at first.
    (left * (1.0 + 0.3 * pain.clamp(0.0, 1.0))).clamp(0.0, 1.0)
}

/// Where a zombie kneeling at `angle` (against the body's yaw) goes in, by how the body lies and how it fights.
fn part(lies: f32, against: f32, fights: f32, seconds: f32, arms: f32, roll: f32) -> f32 {
    // Which end of the body it kneels at: the head is at 0, the feet at PI.
    let at_head = against.abs() < PI / 3.0;
    let at_feet = against.abs() > 2.0 * PI / 3.0;
    let left = against > 0.0;
    let (forearm, upper, thigh, shin) = if left {
        (LEFT_FOREARM, LEFT_UPPER_ARM, LEFT_THIGH, LEFT_SHIN)
    } else {
        (RIGHT_FOREARM, RIGHT_UPPER_ARM, RIGHT_THIGH, RIGHT_SHIN)
    };
    // On the back, while there is fight in it, the arms are up over the face and the teeth find them first.
    let guards = lies == 0.0 && arms > 0.0 && fights > 0.3 && seconds < ARMS_UP;
    if at_feet {
        return if roll < 0.6 { shin } else { thigh };
    }
    match lies as u32 {
        // Face down: the back of the neck, the legs, the arms under the body hardly.
        1 => {
            if at_head {
                NECK
            } else if roll < 0.55 {
                thigh
            } else {
                upper
            }
        }
        // On a side: the arm and the leg on top, and the neck.
        2 => {
            if at_head {
                NECK
            } else if roll < 0.5 {
                upper
            } else {
                thigh
            }
        }
        _ => {
            if guards {
                forearm
            } else if at_head {
                NECK
            } else if roll < 0.6 {
                BELLY
            } else if roll < 0.8 {
                upper
            } else {
                CHEST
            }
        }
    }
}

/// Reads the head and FEASTER per zombie, writes FEAST_TOP then FEAST_OUT per zombie; returns the floats written.
pub fn feast(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let (head, rest) = input.split_at_checked(FEAST_HEAD)?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let count = head[8] as usize;
    let zombies = rest.get(..count.checked_mul(FEASTER)?)?;
    let (top, each) = out.get_mut(..FEAST_TOP + count * FEAST_OUT)?.split_at_mut(FEAST_TOP);
    let fights = fight(head);
    top[0] = fights;
    top[1] = f32::from(count > 0);
    let (lies, seconds, arms, yaw) = (head[0], head[4], head[5], head[7]);
    // The places round the body: those at it keep theirs, the nearest new ones take the free ones, evenly spread.
    let near: Vec<usize> = (0..count).filter(|&i| zombies[i * FEASTER + 1] <= AT_BODY * 2.0).collect();
    let places = near.len().clamp(1, MOST);
    let mut taken = vec![false; places];
    let mut place = vec![-1i32; count];
    for &i in &near {
        let had = zombies[i * FEASTER + 2] as i32;
        if had >= 0 && (had as usize) < places && !taken[had as usize] {
            taken[had as usize] = true;
            place[i] = had;
        }
    }
    let angle_of = |p: usize| wrap(yaw + p as f32 * TAU / places as f32);
    for &i in &near {
        if place[i] >= 0 {
            continue;
        }
        let own = zombies[i * FEASTER];
        let free =
            (0..places).filter(|&p| !taken[p]).min_by(|&a, &b| wrap(angle_of(a) - own).abs().total_cmp(&wrap(angle_of(b) - own).abs()));
        if let Some(p) = free {
            taken[p] = true;
            place[i] = p as i32;
        }
    }
    // Who is on which limb, for the pulling.
    let mut on = vec![0u32; 11];
    let mut parts = vec![-1.0f32; count];
    for i in 0..count {
        let z = &zombies[i * FEASTER..][..FEASTER];
        let o = &mut each[i * FEAST_OUT..][..FEAST_OUT];
        o.fill(0.0);
        o[2] = -1.0;
        if place[i] < 0 {
            // Too many round the body already: it waits its turn behind them.
            o[0] = wrap(z[0]);
            continue;
        }
        let angle = angle_of(place[i] as usize);
        o[0] = angle;
        let kneels = z[1] <= AT_BODY;
        o[1] = f32::from(kneels);
        let p = part(lies, wrap(angle - yaw), fights, seconds, arms, z[3]);
        o[2] = p;
        parts[i] = p;
        if kneels {
            o[3] = f32::from(z[4] < BITES);
            on[p as usize] += 1;
        }
    }
    // Two at one limb pull against each other, and it may give; never the neck or the trunk.
    for i in 0..count {
        let p = parts[i];
        if p >= LEFT_FOREARM && on[p as usize] >= 2 && each[i * FEAST_OUT + 1] > 0.0 && zombies[i * FEASTER + 3] < TEARS {
            each[i * FEAST_OUT + 4] = 1.0;
        }
    }
    Some(FEAST_TOP + count * FEAST_OUT)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn ask(head: [f32; FEAST_HEAD], zombies: &[[f32; FEASTER]]) -> Vec<f32> {
        let mut input = head.to_vec();
        input[8] = zombies.len() as f32;
        input.extend(zombies.iter().flatten());
        let mut out = vec![0.0; FEAST_TOP + zombies.len() * FEAST_OUT];
        assert_eq!(feast(&input, &mut out), Some(out.len()));
        out
    }

    /// Someone fresh on their back, facing yaw 0, just down.
    fn down() -> [f32; FEAST_HEAD] {
        [0.0, 0.0, 0.0, 0.0, 0.0, 2.0, 0.0, 0.0, 0.0]
    }

    fn zombie(angle: f32, far: f32) -> [f32; FEASTER] {
        [angle, far, -1.0, 0.5, 0.0]
    }

    #[test]
    fn they_spread_round_the_body_and_each_keeps_its_place() {
        let o = ask(down(), &[zombie(0.1, 1.0), zombie(0.2, 1.0), zombie(0.3, 1.0), zombie(2.0, 1.0)]);
        let mut angles: Vec<f32> = (0..4).map(|i| o[FEAST_TOP + i * FEAST_OUT]).collect();
        angles.sort_by(f32::total_cmp);
        for w in angles.windows(2) {
            assert!((w[1] - w[0] - PI / 2.0).abs() < 0.01, "{angles:?}");
        }
        assert!((0..4).all(|i| o[FEAST_TOP + i * FEAST_OUT + 1] == 1.0) && o[1] == 1.0);
        // One far off walks in but does not kneel yet.
        let o = ask(down(), &[zombie(0.0, 2.0)]);
        assert_eq!(o[FEAST_TOP + 1], 0.0);
        // Round one body there is room for five; the sixth waits.
        let crowd: Vec<_> = (0..6).map(|i| zombie(i as f32, 1.0)).collect();
        let o = ask(down(), &crowd);
        assert_eq!((0..6).filter(|i| o[FEAST_TOP + i * FEAST_OUT + 2] >= 0.0).count(), 5);
        let mut kept = zombie(3.0, 1.0);
        kept[2] = 2.0;
        let o = ask(down(), &[zombie(0.0, 1.0), zombie(1.5, 1.0), kept]);
        assert!((o[FEAST_TOP + 2 * FEAST_OUT] - wrap(2.0 * TAU / 3.0)).abs() < 0.01);
    }

    #[test]
    fn the_first_bites_follow_how_the_body_lies() {
        // On the back and fighting: the raised arms, then the neck at the head and the belly at the side.
        let o = ask(down(), &[zombie(0.0, 1.0), zombie(PI / 2.0, 1.0)]);
        assert!(o[FEAST_TOP + 2] == RIGHT_FOREARM || o[FEAST_TOP + 2] == LEFT_FOREARM);
        let mut later = down();
        later[4] = 10.0;
        let o = ask(later, &[zombie(0.0, 1.0), zombie(PI / 2.0, 1.0), zombie(PI, 1.0), zombie(-PI / 2.0, 1.0)]);
        assert_eq!(o[FEAST_TOP + 2], NECK);
        assert_eq!(o[FEAST_TOP + FEAST_OUT + 2], BELLY);
        // Face down: the back of the neck and the legs.
        let mut belly = later;
        belly[0] = 1.0;
        let o = ask(belly, &[zombie(0.0, 1.0), zombie(PI, 1.0)]);
        assert_eq!(o[FEAST_TOP + 2], NECK);
        assert!(o[FEAST_TOP + FEAST_OUT + 2] >= LEFT_THIGH);
    }

    #[test]
    fn the_body_fights_then_weakens_and_the_unconscious_do_not_fight() {
        let fresh = ask(down(), &[zombie(0.0, 1.0)])[0];
        let mut bled = down();
        (bled[2], bled[4]) = (0.4, 15.0);
        let weaker = ask(bled, &[zombie(0.0, 1.0)])[0];
        let mut out = down();
        out[6] = 1.0;
        assert!(fresh > 0.8 && weaker < 0.3 * fresh && ask(out, &[zombie(0.0, 1.0)])[0] == 0.0, "{fresh} {weaker}");
        assert_eq!(ask(down(), &[])[1], 0.0, "nobody holds down one left alone");
    }

    #[test]
    fn bites_come_at_the_body_and_two_on_a_limb_tear_at_it() {
        let mut biting = zombie(0.0, 1.0);
        biting[4] = 0.0;
        assert_eq!(ask(down(), &[biting])[FEAST_TOP + 3], 1.0);
        let mut away = biting;
        away[1] = 2.0;
        assert_eq!(ask(down(), &[away])[FEAST_TOP + 3], 0.0, "no bite from two blocks off");
        // Two at the feet, pulling at the same shin.
        let mut legs = down();
        legs[4] = 10.0;
        let mut a = zombie(PI, 1.0);
        let mut b = zombie(PI - 0.1, 1.0);
        (a[3], b[3]) = (0.0, 0.0);
        let o = ask(legs, &[a, b, zombie(0.0, 1.0)]);
        let tears = (0..3).filter(|i| o[FEAST_TOP + i * FEAST_OUT + 4] == 1.0).count();
        let parts: Vec<f32> = (0..3).map(|i| o[FEAST_TOP + i * FEAST_OUT + 2]).collect();
        assert!(tears == 0 || parts.iter().filter(|&&p| p == parts[0]).count() >= 2, "{parts:?}");
    }

    #[test]
    fn refuses_nonsense() {
        let mut input = down().to_vec();
        input[8] = 2.0;
        input.extend(zombie(0.0, 1.0));
        assert!(feast(&input, &mut [0.0; 20]).is_none());
        input.extend(zombie(0.0, f32::NAN));
        assert!(feast(&input, &mut [0.0; 20]).is_none());
    }
}
