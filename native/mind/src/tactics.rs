//! How skeletons, creepers, spiders, illagers, witches, the drowned, snow golems and the fliers go about a fight: where to stand, when to draw, swell or leap. What a mob has to
//! remember goes to Java and comes back with the next call, so nothing is kept here.

use crate::drive::{corner, wide, Drive};
use crate::nav::*;

/// Kind, id, level, where (x y z), width, height, the foe's feet (x y z), where the foe faces (degrees), flags, what it
/// keeps away from (x y z), ticks drawn (-1 none), ticks between shots, and five numbers of memory.
pub const TAC_IN: usize = 23;
/// Mode, a point or a direction (x y z), speed, deed, and the memory.
pub const TAC_OUT: usize = 11;

const ARCHER: f64 = 0.0;
const CREEPER: f64 = 1.0;
const SPIDER: f64 = 2.0;
const PILLAGER: f64 = 3.0;
const VINDICATOR: f64 = 4.0;
const WITCH: f64 = 5.0;
const THROWER: f64 = 6.0;
const PHANTOM: f64 = 7.0;
const BLAZE: f64 = 8.0;
const GHAST: f64 = 9.0;
const VEX: f64 = 10.0;
const EVOKER: f64 = 11.0;
const SNOWMAN: f64 = 12.0;
/// For a bear `interval` is the ticks until its paw may come down again.
const BEAR: f64 = 13.0;

const TARGET: u32 = 1;
const SEES: u32 = 2;
const BOW: u32 = 4;
const FRIEND: u32 = 8;
const BURNS: u32 = 16;
const THREAT: u32 = 32;
const SWELLING: u32 = 64;
/// An evoker's, in the same place: it is at a spell and stands.
const CASTING: u32 = SWELLING;
const GROUND: u32 = 128;
const HURT_ARM: u32 = 256;
const LOADED: u32 = 512;
/// A friend right beside it; `threat` is then where that one stands.
const CROWDED: u32 = 1024;
/// Friends already have the foe from where it faces.
const ENGAGED: u32 = 2048;

/// Nothing to say: it goes where it would anyway.
const PASSIVE: f64 = 0.0;
const WALK: f64 = 1.0;
const STEP_TO: f64 = 2.0;
const STAND: f64 = 3.0;
/// To a point through the air, without a way.
const FLY: f64 = 4.0;

const DRAW: f64 = 1.0;
const SHOOT: f64 = 2.0;
const LOWER: f64 = 3.0;
const SWELL: f64 = 4.0;
const SHRINK: f64 = 5.0;
const LEAP: f64 = 6.0;
const CHARGE: f64 = 7.0;
/// A bear up on its hind legs.
const REAR: f64 = 8.0;

/// Closer than this an archer backs off, farther than the other it comes on.
const TOO_NEAR: f64 = 6.0;
const TOO_FAR: f64 = 15.0;
/// Ticks of a full draw.
const DRAWN: f64 = 20.0;

type P = [f64; 3];

fn flat(a: P, b: P) -> f64 {
    (a[0] - b[0]).hypot(a[2] - b[2])
}

struct Who<'a> {
    ground: Ground<'a>,
    at: P,
    wide: i32,
}

impl Who<'_> {
    /// Where it would stand at this point, a block up or down at most; never in water over its head.
    fn footing(&self, at: P) -> Option<f64> {
        let c = corner(at, self.wide);
        [0, -1, 1].iter().find_map(|dy| {
            let c = [c[0], c[1] + dy, c[2]];
            self.ground.floor(c).filter(|f| (f - at[1]).abs() <= 1.05 && !self.ground.deep(c))
        })
    }

    /// Whether going that way for a few steps is not over an edge, into a wall or into anything that hurts.
    fn safe(&self, [dx, dz]: [f64; 2]) -> bool {
        let mut y = self.at[1];
        [0.5, 1.0, 1.6].iter().all(|far| {
            let next = self.footing([self.at[0] + dx * far, y, self.at[2] + dz * far]);
            y = next.unwrap_or(y);
            next.is_some()
        })
    }

    /// The first safe direction of these, turned from `toward` by so many degrees.
    fn step(&self, toward: [f64; 2], turns: &[f64]) -> Option<P> {
        turns.iter().find_map(|turn| {
            let (sin, cos) = turn.to_radians().sin_cos();
            let d = [toward[0] * cos - toward[1] * sin, toward[0] * sin + toward[1] * cos];
            self.safe(d).then_some([d[0], 0.0, d[1]])
        })
    }

    /// The nearest place to itself within so many blocks that will do.
    fn find(&self, radius: i32, up: i32, fits: impl Fn(P) -> bool) -> Option<P> {
        let here = corner(self.at, self.wide);
        let half = f64::from(self.wide) * 0.5;
        let mut best: Option<(f64, P)> = None;
        for dx in -radius..=radius {
            for dz in -radius..=radius {
                for dy in -2..=up {
                    let c = [here[0] + dx, here[1] + dy, here[2] + dz];
                    let Some(floor) = self.ground.floor(c) else { continue };
                    let p = [f64::from(c[0]) + half, floor, f64::from(c[2]) + half];
                    let far = flat(p, self.at) + (p[1] - self.at[1]).abs();
                    if best.is_none_or(|b| far < b.0) && !self.ground.deep(c) && fits(p) {
                        best = Some((far, p));
                    }
                }
            }
        }
        best.map(|b| b.1)
    }

    /// Whether blocks stand between the two points.
    fn hidden(&self, from: P, to: P) -> bool {
        let d = [to[0] - from[0], to[1] - from[1], to[2] - from[2]];
        let steps = ((d[0] * d[0] + d[1] * d[1] + d[2] * d[2]).sqrt() * 5.0).min(200.0) as usize;
        (1..steps).any(|i| {
            let t = i as f64 / steps as f64;
            let p = [from[0] + d[0] * t, from[1] + d[1] * t, from[2] + d[2] * t];
            let class = self.ground.class([p[0].floor() as i32, p[1].floor() as i32, p[2].floor() as i32]);
            matches!(class >> 4, SOLID | STAIR | DOOR | LOCKED | TALL) && p[1] - p[1].floor() <= f64::from(class & 15) / 8.0
        })
    }

    fn shaded(&self, p: P) -> bool {
        let [x, y, z] = [p[0].floor() as i32, p[1].floor() as i32, p[2].floor() as i32];
        (y + 1..y + 9).any(|y| self.ground.class([x, y, z]) >> 4 == SOLID)
    }
}

/// Where a foe's eyes are.
fn eyes(foe: P) -> P {
    [foe[0], foe[1] + 1.6, foe[2]]
}

fn one(drive: &Drive, now: f64, row: &[f64], out: &mut [f64]) {
    let (kind, id, at, width, height) = (row[0], row[1] as i64, [row[3], row[4], row[5]], row[6], row[7]);
    let (foe, yaw, flags) = ([row[8], row[9], row[10]], row[11].to_radians(), row[12] as u32);
    let (threat, draw, interval, memory) = ([row[13], row[14], row[15]], row[16], row[17], &row[18..23]);
    out.copy_from_slice(&[PASSIVE, at[0], at[1], at[2], 1.0, 0.0, memory[0], memory[1], memory[2], memory[3], memory[4]]);
    let walker = Walker { level: row[2] as i32, height, safe_fall: 3, swims: false, breaks: false, bashes: false, wide: wide(width), climbs: false, lava: false, dry: false, flies: false, dives: false, water: false };
    let who = Who { ground: Ground::new(&drive.world, walker), at, wide: walker.wide };
    let set = |out: &mut [f64], mode: f64, p: P, speed: f64| out[..5].copy_from_slice(&[mode, p[0], p[1], p[2], speed]);
    let dist = (at[0] - foe[0]).hypot(at[2] - foe[2]).hypot(at[1] - foe[1]);
    let away = |from: P| {
        let far = flat(at, from).max(0.01);
        [(at[0] - from[0]) / far, (at[2] - from[2]) / far]
    };
    // How squarely the foe faces it: 1 straight on, -1 its back.
    let faced = {
        let [x, z] = away(foe);
        -yaw.sin() * x + yaw.cos() * z
    };

    // A number that differs from mob to mob and tick to tick, the same on every run.
    let chance = |n: i64| ((now as i64).wrapping_mul(31).wrapping_add(id.wrapping_mul(7919)).wrapping_mul(2_654_435_761) >> 16).rem_euclid(n);
    let sees = flags & SEES != 0;
    let toward = {
        let [x, z] = away(foe);
        [-x, -z]
    };
    match kind {
        PHANTOM => {
            // Memory: 1 while it swoops, how far round it is, when it swoops next. `threat` is what it circles.
            let (mut swoop, mut angle, mut next) = (memory[0], memory[1], memory[2]);
            if next == 0.0 {
                next = now + 200.0;
            }
            if flags & TARGET == 0 || flags & THREAT != 0 {
                swoop = 0.0;
            } else if swoop == 0.0 && now >= next {
                swoop = 1.0;
                next = now + (8 + chance(4)) as f64 * 20.0;
            }
            let radius = 5.0 + ((id + now as i64 / 400) % 11) as f64;
            let height = -4.0 + ((id + now as i64 / 600) % 9) as f64 - 4.0;
            let turn = if id % 2 == 0 { 1.0 } else { -1.0 };
            let round = |angle: f64| [threat[0] + radius * angle.cos(), threat[1] + height, threat[2] + radius * angle.sin()];
            if swoop == 0.0 && (at[0] - round(angle)[0]).hypot(at[1] - round(angle)[1]).hypot(at[2] - round(angle)[2]) < 2.0 {
                angle += turn * 15.0_f64.to_radians();
            }
            let to = if swoop == 0.0 { round(angle) } else { [foe[0], foe[1] + 0.9, foe[2]] };
            set(out, FLY, to, 1.0);
            out[6..9].copy_from_slice(&[swoop, angle, next]);
            return;
        }
        VEX => {
            // Memory: 1 while it charges, where it drifts to, when it does either next. `threat` is where it was called to.
            let charging = flags & TARGET != 0 && (memory[0] > 0.0 || now >= memory[4] && chance(7) == 0 && dist > 2.0);
            let mut spot = [memory[1], memory[2], memory[3]];
            if charging {
                out[6] = 1.0;
                set(out, FLY, eyes(foe), 1.0);
                return;
            }
            out[6] = 0.0;
            if spot == [0.0; 3] || chance(20) == 0 {
                spot = [threat[0] + (chance(15) - 7) as f64, threat[1] + (chance(11) - 5) as f64, threat[2] + (chance(13) - 6) as f64];
            }
            out[7..10].copy_from_slice(&spot);
            set(out, FLY, spot, 0.25);
            return;
        }
        GHAST => {
            // Memory: its charge; the game's counting: a cry at 10, a fireball at 20, then a rest.
            let mut charge = memory[0];
            if flags & TARGET != 0 && sees && dist < 64.0 {
                charge += 1.0;
                if charge == 10.0 {
                    out[5] = CHARGE;
                } else if charge >= 20.0 {
                    out[5] = SHOOT;
                    charge = -40.0;
                }
            } else if charge > 0.0 {
                charge -= 1.0;
            }
            out[6] = charge;
            return;
        }
        BLAZE => {
            // Memory: when the next thing happens and how far into the volley it is.
            if flags & TARGET == 0 {
                out[5] = SHRINK;
                out[7] = 0.0;
                return;
            }
            if dist < 2.0 {
                set(out, WALK, foe, 1.0);
                return;
            }
            if !sees || dist > interval {
                set(out, WALK, foe, 1.0);
                return;
            }
            match who.step(away(foe), &[0.0, 45.0, -45.0]).filter(|_| dist < TOO_NEAR) {
                Some(d) => set(out, STEP_TO, d, 0.8),
                None => set(out, STAND, at, 1.0),
            }
            if now >= memory[0] {
                let step = memory[1] + 1.0;
                let (wait, deed, step) = match step as i32 {
                    1 => (60.0, CHARGE, step),
                    2..=4 => (6.0, SHOOT, step),
                    _ => (100.0, SHRINK, 0.0),
                };
                out[5] = deed;
                out[6] = now + wait;
                out[7] = step;
            }
            return;
        }
        THROWER => {
            if flags & TARGET == 0 || flags & BOW == 0 {
                if draw >= 0.0 {
                    out[5] = LOWER;
                }
                return;
            }
            if draw >= DRAWN / 2.0 && sees {
                out[5] = SHOOT;
                out[6] = now + 30.0;
            } else if draw < 0.0 && now >= memory[0] && sees && dist <= 10.0 {
                out[5] = DRAW;
            }
            if !sees || dist > 10.0 {
                set(out, WALK, foe, 1.0);
            } else if let Some(d) = who.step(away(foe), &[0.0, 45.0, -45.0]).filter(|_| dist < 5.0) {
                set(out, STEP_TO, d, 1.0);
            } else {
                set(out, STAND, at, 1.0);
            }
            return;
        }
        SNOWMAN => {
            // Within ten blocks and in sight it stands and throws, once a second; otherwise it comes on, a little
            // quicker than it strolls. Memory: when it may throw next.
            if flags & TARGET == 0 {
                return;
            }
            if sees && dist <= 10.0 {
                set(out, STAND, at, 1.0);
                if now >= memory[0] {
                    out[5] = SHOOT;
                    out[6] = now + 20.0;
                }
            } else {
                set(out, WALK, foe, 1.25);
            }
            return;
        }
        BEAR => {
            // It comes on, and rears up on its hind legs when close, just before its paw may come down.
            if flags & TARGET == 0 {
                return;
            }
            set(out, WALK, foe, 1.25);
            if interval <= 10.0 && dist < 3.6 {
                out[5] = REAR;
            }
            return;
        }
        EVOKER => {
            // It never comes on: it stands to cast, and gets away from a player who is near.
            let flee = (flags & THREAT != 0).then(|| who.step(away(threat), &[0.0, 45.0, -45.0, 90.0, -90.0])).flatten();
            if flags & CASTING != 0 {
                set(out, STAND, at, 1.0);
            } else if let Some(d) = flee {
                let speed = if flat(at, threat) < 7.0 { 1.0 } else { 0.6 };
                set(out, WALK, [at[0] + d[0] * 4.0, at[1], at[2] + d[2] * 4.0], speed);
            } else if flags & TARGET != 0 {
                set(out, STAND, at, 1.0);
            }
            return;
        }
        _ => {}
    }

    if flags & THREAT != 0 {
        if let Some(d) = who.step(away(threat), &[0.0, 45.0, -45.0, 90.0, -90.0]) {
            set(out, WALK, [at[0] + d[0] * 4.0, at[1], at[2] + d[2] * 4.0], 1.2);
        }
        if kind == CREEPER {
            out[5] = SHRINK;
        } else if draw >= 0.0 {
            out[5] = LOWER;
        }
        return;
    }
    if flags & BURNS != 0 && !who.shaded(at) {
        if let Some(p) = who.find(8, 1, |p| who.shaded(p)) {
            set(out, WALK, p, 1.0);
            return;
        }
    }
    if flags & TARGET == 0 {
        if kind == CREEPER {
            out[5] = SHRINK;
        } else if draw >= 0.0 {
            out[5] = LOWER;
        }
        return;
    }
    match kind {
        ARCHER => {
            if flags & (BOW | HURT_ARM) != BOW {
                if draw >= 0.0 {
                    out[5] = LOWER;
                }
                return;
            }
            let ready = now >= memory[0];
            let clear = sees && flags & FRIEND == 0;
            if draw >= DRAWN && clear {
                out[5] = SHOOT;
                out[6] = now + interval;
                // Out of sight until the next one, if there is such a place close by.
                let spot = who.find(5, 1, |p| flat(p, foe) >= TOO_NEAR && who.hidden(eyes(foe), [p[0], p[1] + height * 0.85, p[2]]));
                out[7] = f64::from(u8::from(spot.is_some()));
                if let Some(p) = spot {
                    out[8..11].copy_from_slice(&p);
                }
            } else if draw < 0.0 && ready && clear && dist <= TOO_FAR {
                out[5] = DRAW;
            }
            let side = if ((now as i64) / 40 + id) % 2 == 0 { 90.0 } else { -90.0 };
            if dist < TOO_NEAR && sees {
                match who.step(away(foe), &[0.0, 45.0, -45.0, 90.0, -90.0]) {
                    Some(d) => set(out, STEP_TO, d, 1.0),
                    None => set(out, STAND, at, 1.0),
                }
            } else if !ready && memory[1] > 0.0 && draw < 0.0 {
                set(out, WALK, [memory[2], memory[3], memory[4]], 1.0);
            } else if !sees || dist > TOO_FAR {
                set(out, WALK, foe, 1.0);
            } else {
                match who.step(toward, &[side, -side]) {
                    Some(d) => set(out, STEP_TO, d, 1.0),
                    None => set(out, STAND, at, 1.0),
                }
            }
        }
        CREEPER => {
            let swelling = flags & SWELLING != 0;
            if sees && (dist < 3.0 || swelling && dist <= 7.0) {
                out[5] = SWELL;
                set(out, STAND, at, 1.0);
                return;
            }
            out[5] = SHRINK;
            let speed = if faced < 0.3 && dist < 8.0 { 0.75 } else { 1.0 };
            out[4] = speed;
            if faced > 0.2 {
                // Round to its back, the nearer way first, and not so near that the straight line there sets it off.
                let [x, z] = away(foe);
                let angle = z.atan2(x);
                let back = (-yaw.cos()).atan2(yaw.sin());
                let near = (back - angle).sin().signum();
                let radius = (dist * 0.8).clamp(3.9, 6.0);
                // Nearer in where there is no room to go wide.
                let point = [(radius, near), (radius, -near), (3.5, near), (3.5, -near)].iter().find_map(|&(radius, sign)| {
                    let a = angle + sign * 1.0;
                    let p = [foe[0] + a.cos() * radius, foe[1], foe[2] + a.sin() * radius];
                    who.footing(p).map(|y| [p[0], y, p[2]])
                });
                if let Some(p) = point {
                    set(out, WALK, p, speed);
                }
            }
        }
        SPIDER => {
            let level = flat(at, foe);
            let above = at[1] - foe[1];
            let pounce = above >= 2.0 && level < 4.5;
            let hop = (2.0..4.0).contains(&level) && above.abs() <= 1.5 && (now as i64 + id) % 5 == 0;
            if sees && flags & GROUND != 0 && (pounce || hop) {
                out[5] = LEAP;
                out[7] = 0.0;
                return;
            }
            if level <= 4.5 || level > 14.0 || faced > 0.3 {
                out[7] = 0.0;
                return;
            }
            // Unseen: up onto something beside the foe, and wait there.
            let fits = |p: P| p[1] >= foe[1] + 2.0 && flat(p, foe) <= 4.0;
            let mut spot = (memory[1] > 0.0).then(|| [memory[2], memory[3], memory[4]]).filter(|p| fits(*p));
            if spot.is_none() && (now as i64 + id) % 10 == 0 {
                spot = who.find(8, 4, fits);
            }
            out[7] = f64::from(u8::from(spot.is_some()));
            if let Some(p) = spot {
                out[8..11].copy_from_slice(&p);
                let mode = if flat(at, p) < 0.6 && (at[1] - p[1]).abs() < 0.6 { STAND } else { WALK };
                set(out, mode, p, 1.0);
            }
        }
        PILLAGER | WITCH => {
            let witch = kind == WITCH;
            if !witch && flags & (BOW | HURT_ARM) != BOW {
                if draw >= 0.0 {
                    out[5] = LOWER;
                }
                return;
            }
            // A witch is busy while she drinks, a pillager until the crossbow is wound.
            let loaded = if witch { draw < 0.0 } else { flags & LOADED != 0 };
            let ready = now >= memory[0];
            let clear = sees && flags & FRIEND == 0;
            let reach = if witch { 9.5 } else { TOO_FAR };
            if loaded && ready && clear && dist <= reach {
                out[5] = SHOOT;
                out[6] = now + interval;
            } else if !witch && !loaded && draw < 0.0 {
                out[5] = DRAW;
            }
            let busy = !loaded || !ready;
            if dist < TOO_NEAR && sees {
                match who.step(away(foe), &[0.0, 45.0, -45.0, 90.0, -90.0]) {
                    Some(d) => set(out, STEP_TO, d, 1.0),
                    None => set(out, STAND, at, 1.0),
                }
                return;
            }
            if busy {
                let fits = |p: P| flat(p, foe) >= TOO_NEAR && who.hidden(eyes(foe), [p[0], p[1] + height * 0.85, p[2]]);
                let mut spot = (memory[1] > 0.0).then(|| [memory[2], memory[3], memory[4]]).filter(|p| fits(*p));
                if spot.is_none() && (now as i64 + id) % 5 == 0 {
                    spot = who.find(5, 1, fits);
                }
                out[7] = f64::from(u8::from(spot.is_some()));
                if let Some(p) = spot {
                    out[8..11].copy_from_slice(&p);
                    set(out, WALK, p, 1.0);
                    return;
                }
            }
            if !sees && !busy || dist > reach {
                set(out, WALK, foe, 1.0);
                return;
            }
            // Apart from the friend beside it, so the group stands in a line across the foe's way.
            let apart = (flags & CROWDED != 0).then(|| {
                let [x, z] = away(foe);
                let side = if (at[0] - threat[0]) * -z + (at[2] - threat[2]) * x >= 0.0 { 1.0 } else { -1.0 };
                who.step([-z * side, x * side], &[0.0])
            });
            match apart.flatten() {
                Some(d) => set(out, STEP_TO, d, 1.0),
                None => set(out, STAND, at, 1.0),
            }
        }
        VINDICATOR => {
            let [x, z] = away(foe);
            let angle = z.atan2(x);
            let front = (yaw.cos()).atan2(-yaw.sin());
            let off = if (angle - front).sin() >= 0.0 { 1.0 } else { -1.0 };
            let beside = |a: f64, radius: f64| {
                let p = [foe[0] + a.cos() * radius, foe[1], foe[2] + a.sin() * radius];
                who.footing(p).map(|y| [p[0], y, p[2]])
            };
            if flags & ENGAGED != 0 && faced > 0.3 && (2.2..10.0).contains(&dist) {
                // The front is taken: round to the side it is already nearer.
                if let Some(p) = beside(front + off * 1.6, 2.0) {
                    set(out, WALK, p, 1.0);
                }
            } else if flags & CROWDED != 0 && dist > 4.0 {
                let side = if (at[0] - threat[0]) * -z + (at[2] - threat[2]) * x >= 0.0 { 1.0 } else { -1.0 };
                let near = flat(at, foe) - 2.0;
                let p = [at[0] - x * near.min(3.0) - z * side * 2.0, at[1], at[2] - z * near.min(3.0) + x * side * 2.0];
                if let Some(y) = who.footing(p) {
                    set(out, WALK, [p[0], y, p[2]], 1.0);
                }
            }
        }
        _ => {}
    }
}

impl Drive {
    /// `input` is the tick, how many, and TAC_IN numbers per mob. Writes TAC_OUT per mob; returns how many numbers.
    pub fn tactics(&self, input: &[f64], out: &mut [f64]) -> Option<usize> {
        let (head, rows) = input.split_at_checked(2)?;
        let count = head[1] as usize;
        if !head[0].is_finite() || count > 4096 {
            return None;
        }
        let rows = rows.get(..count * TAC_IN)?;
        let out = out.get_mut(..count * TAC_OUT)?;
        if !rows.iter().all(|f| f.is_finite() && f.abs() < 3.2e7) || rows.chunks_exact(TAC_IN).any(|r| !(r[6] > 0.0 && r[6] <= 8.0 && r[7] > 0.0 && r[7] <= 8.0)) {
            return None;
        }
        for (row, out) in rows.chunks_exact(TAC_IN).zip(out.chunks_exact_mut(TAC_OUT)) {
            one(self, head[0], row, out);
        }
        Some(count * TAC_OUT)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::nav::tests::flat as ground;

    const STONE: u8 = SOLID << 4 | 8;

    fn ask(drive: &Drive, kind: f64, at: P, foe: P, yaw: f64, flags: u32, draw: f64) -> [f64; TAC_OUT] {
        let mut input = vec![100.0, 1.0, kind, 5.0, 0.0, at[0], at[1], at[2], 0.6, 1.95, foe[0], foe[1], foe[2], yaw, f64::from(flags), 0.0, 0.0, 0.0, draw, 40.0];
        input.extend([0.0; 5]);
        let mut out = [0.0; TAC_OUT];
        assert_eq!(drive.tactics(&input, &mut out), Some(TAC_OUT));
        out
    }

    #[test]
    fn a_snow_golem_stands_to_throw_once_a_second_and_comes_on_otherwise() {
        let drive = Drive { world: ground(), ..Drive::default() };
        let near = ask(&drive, SNOWMAN, [0.5, 0.0, 0.5], [6.5, 0.0, 0.5], 90.0, TARGET | SEES, -1.0);
        assert!(near[0] == STAND && near[5] == SHOOT && near[6] == 120.0, "{near:?}");
        let far = ask(&drive, SNOWMAN, [0.5, 0.0, 0.5], [14.5, 0.0, 0.5], 90.0, TARGET | SEES, -1.0);
        assert!(far[0] == WALK && far[1] == 14.5 && far[4] == 1.25 && far[5] == 0.0, "{far:?}");
        let hidden = ask(&drive, SNOWMAN, [0.5, 0.0, 0.5], [6.5, 0.0, 0.5], 90.0, TARGET, -1.0);
        assert!(hidden[0] == WALK && hidden[5] == 0.0, "{hidden:?}");
        assert_eq!(ask(&drive, SNOWMAN, [0.5, 0.0, 0.5], [6.5, 0.0, 0.5], 90.0, 0, -1.0)[0], PASSIVE);
    }

    #[test]
    fn a_bear_rears_up_only_when_close_and_about_to_strike() {
        let drive = Drive { world: ground(), ..Drive::default() };
        let input = |foe: f64, wait: f64| {
            let mut row = vec![100.0, 1.0, BEAR, 5.0, 0.0, 0.5, 0.0, 0.5, 1.4, 1.4, foe, 0.0, 0.5, 90.0, f64::from(TARGET | SEES), 0.0, 0.0, 0.0, -1.0, wait];
            row.extend([0.0; 5]);
            let mut out = [0.0; TAC_OUT];
            assert_eq!(drive.tactics(&row, &mut out), Some(TAC_OUT));
            out
        };
        assert!(input(2.5, 5.0)[5] == REAR && input(2.5, 5.0)[0] == WALK);
        assert_eq!(input(2.5, 30.0)[5], 0.0, "not yet");
        assert_eq!(input(8.5, 5.0)[5], 0.0, "too far");
    }

    #[test]
    fn an_archer_backs_off_but_not_over_an_edge() {
        let mut drive = Drive { world: ground(), ..Drive::default() };
        let flags = TARGET | SEES | BOW;
        let out = ask(&drive, ARCHER, [0.5, 0.0, 0.5], [3.5, 0.0, 0.5], 90.0, flags, -1.0);
        assert!(out[0] == STEP_TO && out[1] < -0.9 && out[5] == DRAW, "{out:?}");
        // Nothing behind it.
        for x in -3..0 {
            for z in -8..8 {
                (-6..0).for_each(|y| {
                    drive.world.set(0, [x, y, z], 0);
                });
            }
        }
        let out = ask(&drive, ARCHER, [0.5, 0.0, 0.5], [3.5, 0.0, 0.5], 90.0, flags, -1.0);
        assert!(out[0] == STEP_TO && out[1].abs() < 0.1, "{out:?}");
        assert!(ask(&drive, ARCHER, [0.5, 0.0, 0.5], [9.5, 0.0, 0.5], 90.0, flags | FRIEND, 25.0)[5] != SHOOT);
        assert!(ask(&drive, ARCHER, [0.5, 0.0, 0.5], [9.5, 0.0, 0.5], 90.0, flags | HURT_ARM, -1.0)[5] != DRAW);
    }

    #[test]
    fn after_a_shot_it_goes_behind_a_wall() {
        let mut drive = Drive { world: ground(), ..Drive::default() };
        for y in 0..2 {
            for z in 2..5 {
                drive.world.set(0, [2, y, z], STONE);
            }
        }
        let out = ask(&drive, ARCHER, [0.5, 0.0, 0.5], [9.5, 0.0, 0.5], 90.0, TARGET | SEES | BOW, 20.0);
        assert!(out[5] == SHOOT && out[7] == 1.0 && out[8] < 2.0 && out[10] > 1.0, "{out:?}");
    }

    #[test]
    fn a_creeper_goes_round_to_the_back_and_swells_only_close() {
        let drive = Drive { world: ground(), ..Drive::default() };
        // The foe at x 8 faces west (yaw 90), straight at it.
        let out = ask(&drive, CREEPER, [0.5, 0.0, 0.5], [8.5, 0.0, 0.5], 90.0, TARGET | SEES, -1.0);
        assert!(out[0] == WALK && (out[3] - 0.5).abs() > 2.0 && out[5] == SHRINK, "{out:?}");
        assert_eq!(ask(&drive, CREEPER, [6.5, 0.0, 0.5], [8.5, 0.0, 0.5], 90.0, TARGET | SEES, -1.0)[5], SWELL);
        assert_eq!(ask(&drive, CREEPER, [0.5, 0.0, 0.5], [8.5, 0.0, 0.5], 90.0, TARGET | SEES | SWELLING, -1.0)[5], SHRINK);
    }

    #[test]
    fn a_pillager_winds_behind_cover_and_holds_fire_for_friends() {
        let mut drive = Drive { world: ground(), ..Drive::default() };
        let flags = TARGET | SEES | BOW;
        let out = ask(&drive, PILLAGER, [0.5, 0.0, 0.5], [9.5, 0.0, 0.5], 90.0, flags | LOADED, -1.0);
        assert!(out[5] == SHOOT && out[0] == STAND, "{out:?}");
        assert!(ask(&drive, PILLAGER, [0.5, 0.0, 0.5], [9.5, 0.0, 0.5], 90.0, flags | LOADED | FRIEND, -1.0)[5] != SHOOT);
        let out = ask(&drive, PILLAGER, [0.5, 0.0, 0.5], [3.5, 0.0, 0.5], 90.0, flags, -1.0);
        assert!(out[5] == DRAW && out[0] == STEP_TO && out[1] < -0.9, "{out:?}");
        for y in 0..2 {
            for z in 2..5 {
                drive.world.set(0, [2, y, z], STONE);
            }
        }
        // Whoever asks looks for cover every fifth tick, this one among them.
        let out = ask(&drive, PILLAGER, [0.5, 0.0, 0.5], [9.5, 0.0, 0.5], 90.0, flags, 5.0);
        assert!(out[0] == WALK && out[7] == 1.0 && out[1] < 2.0, "{out:?}");
    }

    #[test]
    fn a_vindicator_goes_to_the_side_when_the_front_is_taken() {
        let drive = Drive { world: ground(), ..Drive::default() };
        let out = ask(&drive, VINDICATOR, [0.5, 0.0, 0.5], [6.5, 0.0, 0.5], 90.0, TARGET | SEES | ENGAGED, -1.0);
        assert!(out[0] == WALK && (out[3] - 0.5).abs() > 1.0, "{out:?}");
        assert_eq!(ask(&drive, VINDICATOR, [0.5, 0.0, 0.5], [6.5, 0.0, 0.5], 90.0, TARGET | SEES, -1.0)[0], PASSIVE);
    }

    #[test]
    fn an_evoker_stands_to_cast_and_gets_away_from_who_is_near() {
        let drive = Drive { world: ground(), ..Drive::default() };
        assert_eq!(ask(&drive, EVOKER, [0.5, 0.0, 0.5], [9.5, 0.0, 0.5], 90.0, TARGET | SEES, -1.0)[0], STAND);
        // `ask` puts what it keeps away from at the origin, just to one side of it.
        let out = ask(&drive, EVOKER, [2.5, 0.0, 0.5], [9.5, 0.0, 0.5], 90.0, TARGET | SEES | THREAT, -1.0);
        assert!(out[0] == WALK && out[1] > 4.0, "{out:?}");
        assert_eq!(ask(&drive, EVOKER, [2.5, 0.0, 0.5], [9.5, 0.0, 0.5], 90.0, TARGET | THREAT | CASTING, -1.0)[0], STAND);
    }

    #[test]
    fn refuses_nonsense() {
        let drive = Drive::default();
        let mut out = [0.0; TAC_OUT];
        assert_eq!(drive.tactics(&[1.0, 4.0], &mut out), None);
        assert_eq!(drive.tactics(&[f64::NAN, 0.0], &mut out), None);
    }
}
