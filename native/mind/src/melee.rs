//! What armed mobs do in a fight, all of them in one think: who goes in, who waits at the sides, who gives way.

use std::f32::consts::PI;

/// One mob: x, z, its target's x and z, the target's yaw in radians (as Minecraft counts it), skill and courage of
/// 0 to 1, its condition of 0 to 1, a roll that stays the same for one blow of the target, what the target does (0
/// nothing, 1 winding up, 2 striking, 3 getting over a blow), ticks it has done that, what the mob itself does (0
/// free, 1 striking, 2 guarding), ticks since its last blow began, and which target it has.
pub const FIGHTER: usize = 14;
/// What it does and where it wants to be: act, x, z.
pub const FIGHTER_OUT: usize = 3;

/// Acts, as Clever.java counts them.
pub const ENGAGE: f32 = 0.0;
pub const GUARD: f32 = 1.0;
pub const BACK: f32 = 2.0;
pub const RING: f32 = 3.0;
pub const FLEE: f32 = 4.0;
pub const HOLD: f32 = 5.0;

/// How many go at one target at the same moment, and how far out the others wait.
const AT_ONCE: usize = 2;
const WAITS_AT: f32 = 3.3;
/// Where the others stand, in turns of a circle from the target's front: beside it and behind it.
const PLACES: [f32; 6] = [0.3, -0.3, 0.5, 0.18, -0.18, 0.4];

pub fn melee(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let count = input.len() / FIGHTER;
    let out = out.get_mut(..count * FIGHTER_OUT)?;
    if input.len() % FIGHTER != 0 || !input.iter().all(|x| x.is_finite()) {
        return None;
    }
    let mobs: Vec<&[f32]> = input.chunks_exact(FIGHTER).collect();
    let far = |m: &[f32]| (m[2] - m[0]).hypot(m[3] - m[1]);
    let flees = |m: &[f32]| m[7] < 0.2 + 0.35 * (1.0 - m[6]);
    // Who is in a blow keeps the place, then whoever is nearest.
    let mut order: Vec<usize> = (0..count).filter(|&i| !flees(mobs[i])).collect();
    let rank = |i: usize| (mobs[i][13] as i32, u8::from(mobs[i][11] != 1.0), far(mobs[i]));
    order.sort_by(|&a, &b| rank(a).partial_cmp(&rank(b)).unwrap_or(std::cmp::Ordering::Equal));
    let mut place = vec![0; count];
    let (mut target, mut n) = (i32::MIN, 0);
    for &i in &order {
        if mobs[i][13] as i32 != target {
            (target, n) = (mobs[i][13] as i32, 0);
        }
        place[i] = n;
        n += 1;
    }
    for (i, m) in mobs.iter().enumerate() {
        let &[x, z, tx, tz, yaw, skill, _, _, roll, does, ticks, busy, since, _] = <&[f32; FIGHTER]>::try_from(*m).ok()?;
        let d = far(m);
        // Straight away from the target.
        let (ax, az) = if d > 1e-3 { ((x - tx) / d, (z - tz) / d) } else { (1.0, 0.0) };
        let (act, gx, gz) = if flees(m) {
            (FLEE, x + ax * 8.0, z + az * 8.0)
        } else if d > 7.0 {
            (ENGAGE, tx, tz)
        } else if place[i] >= AT_ONCE {
            let angle = yaw + 2.0 * PI * PLACES[(place[i] - AT_ONCE) % PLACES.len()];
            (RING, tx - angle.sin() * WAITS_AT, tz + angle.cos() * WAITS_AT)
        } else if busy == 1.0 {
            (ENGAGE, tx, tz)
        } else if (does == 1.0 || does == 2.0) && d < 4.0 {
            // Slow ones see it late, and not every blow is read at all.
            if (does == 2.0 || ticks >= 1.0 + 5.0 * (1.0 - skill)) && roll < 0.15 + 0.6 * skill {
                // Part of the roll that was good enough picks how.
                if (roll * 97.0).fract() < 0.3 && does == 1.0 {
                    (BACK, x + ax * 1.5, z + az * 1.5)
                } else {
                    (GUARD, x, z)
                }
            } else {
                (HOLD, x, z)
            }
        } else if does == 3.0 {
            // Their miss is the gap.
            (ENGAGE, tx, tz)
        } else if since < 14.0 + 16.0 * (1.0 - skill) && d < 4.0 {
            // Between blows it goes around, not standing where it stood.
            let turn: f32 = if roll < 0.5 { 0.5 } else { -0.5 };
            let (sin, cos) = turn.sin_cos();
            let r = d.clamp(2.2, 3.0);
            (RING, tx + (ax * cos - az * sin) * r, tz + (ax * sin + az * cos) * r)
        } else {
            (ENGAGE, tx, tz)
        };
        out[i * FIGHTER_OUT..][..FIGHTER_OUT].copy_from_slice(&[act, gx, gz]);
    }
    Some(count * FIGHTER_OUT)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn mob(x: f32, z: f32, does: f32, roll: f32) -> [f32; FIGHTER] {
        [x, z, 0.0, 0.0, 0.0, 0.8, 0.8, 1.0, roll, does, 8.0, 0.0, 100.0, 1.0]
    }

    fn think(mobs: &[[f32; FIGHTER]]) -> Vec<[f32; 3]> {
        let input: Vec<f32> = mobs.concat();
        let mut out = vec![0.0; mobs.len() * FIGHTER_OUT];
        assert_eq!(melee(&input, &mut out), Some(out.len()));
        out.chunks_exact(3).map(|c| [c[0], c[1], c[2]]).collect()
    }

    #[test]
    fn two_go_in_and_the_others_stand_apart_at_the_sides_and_back() {
        let acts = think(&[mob(0.0, 2.0, 0.0, 0.5), mob(2.2, 0.0, 0.0, 0.5), mob(0.0, 4.0, 0.0, 0.5), mob(1.0, 4.0, 0.0, 0.5), mob(3.0, 3.0, 0.0, 0.5)]);
        assert_eq!(acts.iter().filter(|a| a[0] == ENGAGE).count(), 2);
        let ring: Vec<_> = acts.iter().filter(|a| a[0] == RING).collect();
        assert_eq!(ring.len(), 3);
        // The target looks along +z: nobody waits in front of it, and no two in one place.
        assert!(ring.iter().all(|a| a[2] < 1.0));
        assert!((ring[0][1] - ring[1][1]).hypot(ring[0][2] - ring[1][2]) > 2.0);
    }

    #[test]
    fn a_wind_up_is_guarded_or_given_way_to_but_not_always_and_the_hurt_flee() {
        let of = |m: [f32; FIGHTER]| think(&[m])[0][0];
        let rolls: Vec<f32> = (0..100).map(|i| of(mob(0.0, 2.0, 1.0, i as f32 / 100.0))).collect();
        assert!(rolls.contains(&GUARD) && rolls.contains(&BACK) && rolls.contains(&HOLD));
        assert_eq!(of(mob(0.0, 2.0, 3.0, 0.1)), ENGAGE);
        let mut hurt = mob(0.0, 2.0, 0.0, 0.5);
        hurt[7] = 0.1;
        assert_eq!(of(hurt), FLEE);
        assert_eq!(melee(&[0.0; 13], &mut [0.0; 3]), None);
    }
}
