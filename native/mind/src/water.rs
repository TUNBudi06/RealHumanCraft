//! What water mobs do: fish, tadpoles, squid, dolphins and guardians. Java tells what is around; the rules of the game's
//! goals are here. Nothing is kept: chance comes from the tick and the mob's id, and what it was doing goes to and fro.

use crate::drive::{corner, wide, Drive};
use crate::nav::*;

/// Kind, id, level, where (x y z), width, height, flags, what it flees or who hurt it (x y z), where it is drawn to: a
/// leader, a tempter, its foe or its home (x y z), ticks since last asked, and what it was doing.
pub const SEA_IN: usize = 17;
/// Mode, a point or a movement (x y z), speed (0: as before), and what it is doing.
pub const SEA_OUT: usize = 6;

const FISH: f64 = 0.0;
const TADPOLE: f64 = 1.0;
const SQUID: f64 = 2.0;
const DOLPHIN: f64 = 3.0;
const GUARDIAN: f64 = 4.0;
const ELDER: f64 = 5.0;

const WET: u32 = 1;
/// Lately hurt by something a mob panics at.
const HURT: u32 = 2;
const THREAT: u32 = 4;
const DRAWN: u32 = 8;
/// On a walk, or for a squid, it has a movement.
const GOING: u32 = 16;
/// No player near for long: it starts nothing of its own.
const IDLE: u32 = 32;
/// Of a guardian: it has left its home.
const AWAY: u32 = 64;

const KEEP: f64 = 0.0;
const GO: f64 = 1.0;
const VECTOR: f64 = 2.0;
const HALT: f64 = 3.0;

const NOTHING: f64 = 0.0;
const PANIC: f64 = 1.0;
const AVOID: f64 = 2.0;
const FOLLOW: f64 = 3.0;
const WANDER: f64 = 4.0;

type P = [f64; 3];

fn dist2(a: P, b: P) -> f64 {
    (a[0] - b[0]).powi(2) + (a[1] - b[1]).powi(2) + (a[2] - b[2]).powi(2)
}

/// SplitMix64: the next number below one.
fn roll(state: &mut u64) -> f64 {
    *state = state.wrapping_add(0x9E37_79B9_7F4A_7C15);
    let mut z = *state;
    z = (z ^ (z >> 30)).wrapping_mul(0xBF58_476D_1CE4_E5B9);
    z = (z ^ (z >> 27)).wrapping_mul(0x94D0_49BB_1331_11EB);
    ((z ^ (z >> 31)) >> 11) as f64 / (1u64 << 53) as f64
}

/// Open water within so many blocks, that `fits`.
fn water(ground: &Ground, at: P, wide: i32, (across, up): (f64, f64), seed: &mut u64, fits: impl Fn(P) -> bool) -> Option<P> {
    // More draws than the game's ten: in a small pool most of them land outside it.
    (0..40).find_map(|_| {
        let mut off = |reach: f64| (roll(seed) * (2.0 * reach + 1.0)).floor() - reach;
        let p = [at[0] + off(across), at[1] + off(up), at[2] + off(across)];
        let cell = corner(p, wide);
        let half = f64::from(wide) * 0.5;
        let to = [f64::from(cell[0]) + half, f64::from(cell[1]), f64::from(cell[2]) + half];
        (ground.floor(cell).is_some() && fits(to)).then_some(to)
    })
}

/// A squid's jet away from who hurt it, as the game's goal has it.
fn flee(ground: &Ground, at: P, from: P) -> Option<P> {
    let mut v = [at[0] - from[0], at[1] - from[1], at[2] - from[2]];
    let ahead = [(at[0] + v[0]).floor() as i32, (at[1] + v[1]).floor() as i32, (at[2] + v[2]).floor() as i32];
    let kind = ground.class(ahead) >> 4;
    if kind != WATER && kind != PASS {
        return None;
    }
    let far = dist2(at, from).sqrt();
    let scale = 3.0 - if far > 5.0 { (far - 5.0) / 5.0 } else { 0.0 };
    if far > 0.0 && scale > 0.0 {
        v = v.map(|c| c * scale);
    }
    if kind == PASS {
        v[1] = 0.0;
    }
    Some(v.map(|c| c / 20.0))
}

fn one(drive: &Drive, now: u64, row: &[f64], out: &mut [f64]) {
    let (kind, id, at, width, height) = (row[0], row[1] as i64, [row[3], row[4], row[5]], row[6], row[7]);
    let flags = row[8] as u32;
    let has = |f: u32| flags & f != 0;
    let (from, to) = ([row[9], row[10], row[11]], [row[12], row[13], row[14]]);
    let (steps, was) = (row[15], row[16]);
    let wide = wide(width);
    let walker = Walker { level: row[2] as i32, height, safe_fall: 3, swims: true, breaks: false, bashes: false, wide, climbs: false, dry: false, flies: false, dives: true, water: true, lava: false };
    let ground = Ground::new(&drive.world, walker);
    let mut seed = now.wrapping_mul(0x1_0000_0001).wrapping_add(id as u64);
    let seed = &mut seed;
    // A chance per tick, over the ticks it has not been asked.
    let chance = |seed: &mut u64, per: f64| roll(seed) < steps / per;
    let going = has(GOING);
    let mut set = |mode: f64, p: P, speed: f64, doing: f64| out.copy_from_slice(&[mode, p[0], p[1], p[2], speed, doing]);
    let go = |p: Option<P>, speed: f64, doing: f64, set: &mut dyn FnMut(f64, P, f64, f64)| match p {
        Some(p) => set(GO, p, speed, doing),
        None => set(KEEP, at, 0.0, was),
    };
    let set: &mut dyn FnMut(f64, P, f64, f64) = &mut set;

    if kind == SQUID {
        if has(THREAT) && has(WET) {
            return match flee(&ground, at, from) {
                Some(v) => set(VECTOR, v, 0.0, AVOID),
                None => set(KEEP, at, 0.0, AVOID),
            };
        }
        if has(IDLE) {
            return set(VECTOR, [0.0; 3], 0.0, NOTHING);
        }
        if chance(seed, 50.0) || !has(WET) || !going {
            let turn = roll(seed) * std::f64::consts::TAU;
            let rise = -0.1 + roll(seed) * 0.2;
            return set(VECTOR, [turn.cos() * 0.2, rise, turn.sin() * 0.2], 0.0, WANDER);
        }
        return set(KEEP, at, 0.0, was);
    }
    // Out of water it flops about; that is its own.
    if !has(WET) {
        return set(KEEP, at, 0.0, NOTHING);
    }
    if (kind == FISH || kind == TADPOLE) && has(HURT) {
        // One run for one fright: a new one only when that one is over.
        if was == PANIC && going {
            return set(KEEP, at, 0.0, PANIC);
        }
        let speed = if kind == TADPOLE { 2.0 } else { 1.25 };
        return go(water(&ground, at, wide, (5.0, 4.0), seed, |_| true), speed, PANIC, set);
    }
    match kind {
        FISH => {
            if has(THREAT) {
                let speed = if dist2(at, from) < 49.0 { 1.6 } else { 1.4 };
                if was == AVOID && going {
                    return set(KEEP, at, speed, AVOID);
                }
                let here = dist2(at, from);
                return go(water(&ground, at, wide, (16.0, 7.0), seed, |p| dist2(p, from) > here), speed, AVOID, set);
            }
            if has(DRAWN) {
                return set(GO, to, 1.0, FOLLOW);
            }
            if !going && !has(IDLE) && chance(seed, 40.0) {
                return go(water(&ground, at, wide, (10.0, 7.0), seed, |_| true), 1.0, WANDER, set);
            }
        }
        TADPOLE => {
            if has(DRAWN) {
                return if dist2(at, to) > 6.25 { set(GO, to, 1.25, FOLLOW) } else { set(HALT, at, 0.0, FOLLOW) };
            }
            if !going {
                return go(water(&ground, at, wide, (10.0, 7.0), seed, |_| true), 0.5, WANDER, set);
            }
        }
        DOLPHIN => {
            if has(DRAWN) {
                // As in the game, where swimming about ranks above biting: now and then it breaks off for a while.
                if was == WANDER && going {
                    return set(KEEP, at, 0.0, WANDER);
                }
                if !has(IDLE) && chance(seed, 10.0) {
                    return go(water(&ground, at, wide, (10.0, 7.0), seed, |_| true), 1.0, WANDER, set);
                }
                return set(GO, to, 1.2, FOLLOW);
            }
            if has(THREAT) {
                if was == AVOID && going {
                    return set(KEEP, at, 0.0, AVOID);
                }
                let here = dist2(at, from);
                return go(water(&ground, at, wide, (16.0, 7.0), seed, |p| dist2(p, from) > here), 1.0, AVOID, set);
            }
            if !going && !has(IDLE) && chance(seed, 10.0) {
                return go(water(&ground, at, wide, (10.0, 7.0), seed, |_| true), 1.0, WANDER, set);
            }
        }
        GUARDIAN | ELDER => {
            // After someone: the beam's goal holds it still.
            if has(DRAWN) {
                return set(KEEP, at, 0.0, NOTHING);
            }
            if has(AWAY) {
                if going {
                    return set(KEEP, at, 0.0, was);
                }
                let here = dist2(at, to);
                return go(water(&ground, at, wide, (16.0, 7.0), seed, |p| dist2(p, to) < here), 1.0, WANDER, set);
            }
            if !going && !has(IDLE) && chance(seed, if kind == ELDER { 400.0 } else { 80.0 }) {
                return go(water(&ground, at, wide, (10.0, 7.0), seed, |_| true), 1.0, WANDER, set);
            }
        }
        _ => {}
    }
    set(KEEP, at, 0.0, if going { was } else { NOTHING });
}

impl Drive {
    /// `input` is the tick, how many, and SEA_IN numbers per mob. Writes SEA_OUT per mob; returns how many numbers.
    pub fn sea(&self, input: &[f64], out: &mut [f64]) -> Option<usize> {
        let (head, rows) = input.split_at_checked(2)?;
        let count = head[1] as usize;
        if !head[0].is_finite() || head[0] < 0.0 || count > 4096 {
            return None;
        }
        let rows = rows.get(..count * SEA_IN)?;
        let out = out.get_mut(..count * SEA_OUT)?;
        if !rows.iter().all(|f| f.is_finite() && f.abs() < 3.2e7) || rows.chunks_exact(SEA_IN).any(|r| !(r[6] > 0.0 && r[6] <= 8.0 && r[7] > 0.0 && r[7] <= 8.0)) {
            return None;
        }
        for (row, out) in rows.chunks_exact(SEA_IN).zip(out.chunks_exact_mut(SEA_OUT)) {
            one(self, head[0] as u64, row, out);
        }
        Some(count * SEA_OUT)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::nav::tests::flat as ground;

    fn ask(drive: &Drive, kind: f64, at: P, flags: u32, from: P, was: f64) -> [f64; SEA_OUT] {
        let mut input = vec![100.0, 1.0, kind, 5.0, 0.0, at[0], at[1], at[2], 0.5, 0.4, f64::from(flags)];
        input.extend(from);
        input.extend([0.0, 0.0, 0.0, 1000.0, was]);
        let mut out = [0.0; SEA_OUT];
        assert_eq!(drive.sea(&input, &mut out), Some(SEA_OUT));
        out
    }

    #[test]
    fn fish_swim_in_water_only_and_away_from_who_comes() {
        let mut drive = Drive::default();
        drive.world = ground();
        for x in -12..=12 {
            for z in -12..=12 {
                for y in 0..4 {
                    drive.world.set(0, [x, y, z], WATER << 4);
                }
            }
        }
        let at = [0.5, 1.0, 0.5];
        let out = ask(&drive, FISH, at, WET | THREAT, [-3.0, 1.0, 0.5], NOTHING);
        assert_eq!((out[0], out[4], out[5]), (GO, 1.6, AVOID));
        assert!((0.0..4.0).contains(&out[2]) && dist2([out[1], out[2], out[3]], [-3.0, 1.0, 0.5]) > 12.25, "{out:?}");
        // Dry, it decides nothing; a squid hurt from the west jets east.
        assert_eq!(ask(&drive, FISH, at, THREAT, [-3.0, 1.0, 0.5], NOTHING)[0], KEEP);
        let jet = ask(&drive, SQUID, at, WET | THREAT, [-3.0, 1.0, 0.5], NOTHING);
        assert!(jet[0] == VECTOR && jet[1] > 0.0, "{jet:?}");
    }
}
