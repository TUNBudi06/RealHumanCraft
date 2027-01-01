//! What wolves, cats, ocelots, parrots, foxes, rabbits, horses, llamas and farm animals do. Java tells what is around and carries out; the rules of the game's goals are
//! here, each written once with the kind's own numbers. Nothing is kept: chance comes from the tick and the mob's id, and
//! what it was doing, and since when, goes to and fro.

use crate::drive::{corner, wide, Drive};
use crate::nav::*;

/// Kind, id, level, where (x y z), width, height, flags; then a point each (see the flags for which are given): the
/// owner, whom it is after, whom it shies from, who tempts it, its mate, a creature to tag along with, the bed of its
/// sleeping owner, a bed and a seat; then a llama's strength, ticks since last asked, what it was doing and for how long,
/// and whom it may go for.
pub const LAND_IN: usize = 41;
/// What it is doing, how to move, where to (x y z), at what speed, what else to do, and whom to go for.
pub const LAND_OUT: usize = 8;

const WOLF: usize = 0;
const CAT: usize = 1;
const OCELOT: usize = 2;
const PARROT: usize = 3;
const FOX: usize = 4;
const RABBIT: usize = 5;
const HORSE: usize = 6;
const LLAMA: usize = 7;
/// A trader llama; and of a llama, the point of its own bed is whom it follows in the caravan.
const TRADER: usize = 8;
/// And the mooshroom.
const COW: usize = 9;
const PIG: usize = 10;
const SHEEP: usize = 11;
const CHICKEN: usize = 12;

const WET: u32 = 1;
const HURT: u32 = 2;
/// Tame; of an ocelot: trusting.
const TAME: u32 = 4;
const ORDERED: u32 = 8;
/// No player near for long: it starts nothing of its own.
const IDLE: u32 = 16;
const GOING: u32 = 32;
const GROUND: u32 = 64;
/// The owner is there and may be gone to.
const COMES: u32 = 128;
/// The owner has just been struck.
const ATTACKED: u32 = 256;
const SLEEPS: u32 = 512;
/// The sleeping owner has slept till dawn.
const DAWN: u32 = 1024;
/// Whoever tempts it moved or turned suddenly.
const STARTLED: u32 = 2048;
/// Lately tempted in vain.
const CALM: u32 = 4096;
const TOUCHING: u32 = 8192;
const PERCHABLE: u32 = 16384;
const LYING: u32 = 32768;
/// What some flags mean of a fox, which has no owner. Its friend is its parent, its own bed a thing to pick up, its bed
/// a shelter and its seat a berry bush.
const DEFENDING: u32 = COMES;
const SHELTERED: u32 = ATTACKED;
const ALERT: u32 = SLEEPS;
const BABY: u32 = DAWN;
/// Crouching or taking aim.
const CROUCHED: u32 = STARTLED;
const ASLEEP: u32 = LYING;
const STALKABLE: u32 = TOUCHING;
/// Nothing in the way of a pounce.
const CLEAR: u32 = PERCHABLE;
/// Of a sheep: grass to eat where it stands, or a mouthful not yet over.
const GRAZES: u32 = PERCHABLE;
/// Of a farm animal: sent somewhere (the point of the owner), and fleeing there for its wounds.
const SENT: u32 = ORDERED;
const FLEES: u32 = ATTACKED;
/// Which of the points are given, from here up in their order.
const OWNER: u32 = 1 << 16;
const FOE: u32 = 1 << 17;
const THREAT: u32 = 1 << 18;
const TEMPTER: u32 = 1 << 19;
const MATE: u32 = 1 << 20;
const FRIEND: u32 = 1 << 21;
const OWN_BED: u32 = 1 << 22;
const BED: u32 = 1 << 23;
const SEAT: u32 = 1 << 24;
const FIRE: u32 = 1 << 25;
/// A fox crouched all the way down.
const PRIMED: u32 = 1 << 26;

/// Whom it may go for: who struck its owner, whom the owner strikes, who struck it, a player it is angry at, prey, a baby
/// turtle on land and a skeleton.
const OWNERS_FOE: u32 = 1;
const OWNERS_PREY: u32 = 2;
const STRIKER: u32 = 4;
const HATED: u32 = 8;
const PREY: u32 = 16;
const TURTLE: u32 = 32;
const SKELETON: u32 = 64;

const KEEP: f64 = 0.0;
const GO: f64 = 1.0;
const HALT: f64 = 2.0;

const LEAP: u32 = 1;
const BITE: u32 = 2;
const TELEPORT: u32 = 4;
const SIT_DOWN: u32 = 8;
const BREED_NOW: u32 = 16;
const CURL: u32 = 32;
const LIE: u32 = 64;
const GIFT: u32 = 128;
const PERCH: u32 = 256;
const BEG: u32 = 512;
const CROUCH: u32 = 1024;
const SLEEP: u32 = 2048;
const PICK: u32 = 4096;
/// Off it goes: where to is then the velocity to leave with.
const SPRING: u32 = 8192;

#[derive(Clone, Copy, PartialEq, Debug)]
enum Doing {
    Nothing,
    Panic,
    Sit,
    Avoid,
    Leap,
    Melee,
    Owner,
    Breed,
    Stroll,
    Tempt,
    Relax,
    Bed,
    Seat,
    Pounce,
    Tag,
    Stalk,
    Shelter,
    Sleep,
    Parent,
    Berries,
    Search,
    Perch,
    Caravan,
    Spit,
    Crouch,
    Spring,
    Eat,
    Sent,
}

const ALL: [Doing; 28] = [Doing::Nothing, Doing::Panic, Doing::Sit, Doing::Avoid, Doing::Leap, Doing::Melee, Doing::Owner, Doing::Breed, Doing::Stroll, Doing::Tempt, Doing::Relax, Doing::Bed, Doing::Seat, Doing::Pounce, Doing::Tag, Doing::Stalk, Doing::Shelter, Doing::Sleep, Doing::Parent, Doing::Berries, Doing::Search, Doing::Perch, Doing::Caravan, Doing::Spit, Doing::Crouch, Doing::Spring, Doing::Eat, Doing::Sent];

/// A kind's goals, as the game ranks them: the rank, what, and how fast. A running one gives way only to a lower rank.
fn table(kind: usize) -> &'static [(u8, Doing, f64)] {
    use Doing::*;
    match kind {
        WOLF => &[(1, Panic, 1.5), (2, Sit, 0.0), (3, Avoid, 1.5), (4, Leap, 0.0), (5, Melee, 1.0), (6, Owner, 1.0), (7, Breed, 1.0), (8, Stroll, 1.0)],
        CAT => &[(1, Panic, 1.5), (2, Sit, 0.0), (3, Relax, 1.1), (4, Tempt, 0.6), (4, Avoid, 0.8), (5, Bed, 1.1), (6, Owner, 1.0), (7, Seat, 0.8), (8, Leap, 0.0), (9, Pounce, 0.8), (10, Breed, 0.8), (11, Stroll, 0.8)],
        OCELOT => &[(3, Tempt, 0.6), (4, Avoid, 0.8), (7, Leap, 0.0), (8, Pounce, 0.8), (9, Breed, 0.8), (10, Stroll, 0.8)],
        // Faceplanting, floating and the village walk are goals of the game's, which go first. Nothing breaks off a pounce in the air.
        FOX => &[(0, Spring, 0.0), (2, Panic, 2.2), (3, Breed, 1.0), (4, Avoid, 1.6), (5, Crouch, 0.0), (5, Stalk, 1.5), (6, Shelter, 1.25), (7, Melee, 1.2), (7, Sleep, 0.0), (8, Parent, 1.25), (10, Berries, 1.2), (10, Leap, 0.0), (11, Stroll, 1.0), (11, Search, 1.2), (13, Perch, 0.0)],
        // Raiding a garden, rearing and bucking a rider are goals of the game's, which go first.
        RABBIT => &[(1, Panic, 2.2), (2, Breed, 0.8), (3, Tempt, 1.0), (4, Avoid, 2.2), (4, Melee, 1.4), (6, Stroll, 0.6)],
        HORSE => &[(1, Panic, 1.2), (2, Breed, 1.0), (3, Tempt, 1.25), (4, Parent, 1.0), (6, Stroll, 0.7)],
        LLAMA => &[(2, Caravan, 2.1), (3, Spit, 1.25), (3, Panic, 1.2), (4, Breed, 1.0), (5, Tempt, 1.25), (6, Parent, 1.0), (7, Stroll, 0.7)],
        TRADER => &[(1, Panic, 2.0), (2, Caravan, 2.1), (3, Spit, 1.25), (4, Breed, 1.0), (5, Tempt, 1.25), (6, Parent, 1.0), (7, Stroll, 0.7)],
        COW => &[(0, Panic, 2.0), (1, Sent, 1.0), (2, Breed, 1.0), (3, Tempt, 1.25), (4, Parent, 1.25), (5, Stroll, 1.0)],
        PIG => &[(0, Panic, 1.25), (1, Sent, 1.0), (3, Breed, 1.0), (4, Tempt, 1.2), (5, Parent, 1.1), (6, Stroll, 1.0)],
        SHEEP => &[(0, Panic, 1.25), (1, Sent, 1.0), (2, Breed, 1.0), (3, Tempt, 1.1), (4, Parent, 1.1), (5, Eat, 0.0), (6, Stroll, 1.0)],
        CHICKEN => &[(0, Panic, 1.4), (1, Sent, 1.0), (2, Breed, 1.0), (3, Tempt, 1.0), (4, Parent, 1.1), (5, Stroll, 1.0)],
        _ => &[(0, Panic, 1.25), (2, Sit, 0.0), (2, Owner, 1.0), (2, Stroll, 1.0), (3, Tag, 1.0)],
    }
}

type P = [f64; 3];

fn dist2(a: P, b: P) -> f64 {
    (a[0] - b[0]).powi(2) + (a[1] - b[1]).powi(2) + (a[2] - b[2]).powi(2)
}

/// How a fox leaves the ground to come down `off` (blocks east, up, south) from here: its velocity, and the ticks in the air.
/// In the air the game moves a mob by its velocity, then takes 0.08 off the rise and keeps 0.98 of it, 0.91 of the rest.
fn arc(off: P) -> (P, u32) {
    let far = off[0].hypot(off[2]);
    // One to two blocks high, higher the farther, and over what it lands on.
    let high = (0.6 + 0.2 * far).clamp(1.0, 2.0).max(off[1] + 0.5);
    let peak = |mut rise: f64| {
        let mut y = 0.0;
        while rise > 0.0 {
            y += rise;
            rise = (rise - 0.08) * 0.98;
        }
        y
    };
    let (mut low, mut top) = (0.0, 2.0);
    for _ in 0..30 {
        let mid = (low + top) * 0.5;
        if peak(mid) < high { low = mid } else { top = mid }
    }
    let (mut y, mut rise, mut reach, mut step, mut ticks) = (0.0, top, 0.0, 1.0, 0);
    while ticks < 60 && (rise > 0.0 || y > off[1]) {
        y += rise;
        rise = (rise - 0.08) * 0.98;
        reach += step;
        step *= 0.91;
        ticks += 1;
    }
    ([off[0] / reach, top, off[2] / reach], ticks)
}

/// SplitMix64: the next number below one.
fn roll(state: &mut u64) -> f64 {
    *state = state.wrapping_add(0x9E37_79B9_7F4A_7C15);
    let mut z = *state;
    z = (z ^ (z >> 30)).wrapping_mul(0xBF58_476D_1CE4_E5B9);
    z = (z ^ (z >> 27)).wrapping_mul(0x94D0_49BB_1331_11EB);
    ((z ^ (z >> 31)) >> 11) as f64 / (1u64 << 53) as f64
}

/// A place within so many blocks where it can be, dry, that `fits`.
fn spot(ground: &Ground, at: P, wide: i32, (across, up): (f64, f64), seed: &mut u64, grazer: bool, fits: impl Fn(P) -> bool) -> Option<P> {
    // As the game's animals: of ten places, one on grass if there is any. Light is not weighed.
    let (mut other, mut seen) = (None, 0);
    (0..20).find_map(|_| {
        if seen == 10 {
            return None;
        }
        let mut off = |reach: f64| (roll(seed) * (2.0 * reach + 1.0)).floor() - reach;
        let p = [at[0] + off(across), at[1] + off(up), at[2] + off(across)];
        let cell = corner(p, wide);
        let half = f64::from(wide) * 0.5;
        let floor = ground.floor(cell).filter(|_| ground.class(cell) >> 4 != WATER)?;
        let to = [f64::from(cell[0]) + half, floor, f64::from(cell[2]) + half];
        if !fits(to) {
            return None;
        }
        if grazer && ground.class([cell[0], cell[1] - 1, cell[2]]) != GRASS {
            other.get_or_insert(to);
            seen += 1;
            return None;
        }
        Some(to)
    })
    .or(other)
}

/// The nearest water within 5 blocks, one up or down.
fn water(ground: &Ground, at: P) -> Option<P> {
    let home = corner(at, 1);
    (-5..=5)
        .flat_map(|x| (-5..=5).flat_map(move |z| (-1..=1).map(move |y| [x, y, z])))
        .map(|[x, y, z]| [home[0] + x, home[1] + y, home[2] + z])
        .filter(|&c| ground.class(c) >> 4 == WATER)
        .map(|c| [f64::from(c[0]) + 0.5, f64::from(c[1]), f64::from(c[2]) + 0.5])
        .min_by(|&a, &b| dist2(at, a).total_cmp(&dist2(at, b)))
}

fn one(drive: &Drive, now: u64, row: &[f64], out: &mut [f64]) {
    let (kind, id, at, width, height) = (row[0] as usize, row[1] as i64, [row[3], row[4], row[5]], row[6], row[7]);
    let flags = row[8] as u32;
    let has = |f: u32| flags & f != 0;
    let point = |i: usize| [row[9 + i * 3], row[10 + i * 3], row[11 + i * 3]];
    let (owner, foe, threat, tempter, mate, friend) = (point(0), point(1), point(2), point(3), point(4), point(5));
    let (own_bed, bed, seat) = (point(6), point(7), point(8));
    let (strength, steps, was, since, targets) = (row[36], row[37], ALL.get(row[38] as usize).copied().unwrap_or(Doing::Nothing), row[39], row[40] as u32);
    let wide = wide(width);
    let walker = Walker { level: row[2] as i32, height, safe_fall: 3, swims: true, breaks: false, bashes: false, wide, climbs: false, dry: false, flies: kind == PARROT, dives: false, water: false, lava: false };
    let ground = Ground::new(&drive.world, walker);
    let mut seed = now.wrapping_mul(0x1_0000_0001).wrapping_add(id as u64);
    let seed = &mut seed;
    // A chance per tick, over the ticks it has not been asked.
    let chance = |seed: &mut u64, per: f64| roll(seed) < steps / per;

    // Whom to go for. What happens to it or its owner comes first; the rest only with nobody in mind.
    let mut take = 0;
    for bit in [OWNERS_FOE, OWNERS_PREY, STRIKER, HATED, PREY, TURTLE, SKELETON] {
        let allowed = match bit {
            OWNERS_FOE if kind == FOX || kind == TRADER => true,
            OWNERS_FOE | OWNERS_PREY => has(TAME) && !has(ORDERED),
            STRIKER => true,
            PREY | TURTLE => !has(FOE) && (!has(TAME) || kind == OCELOT),
            _ => !has(FOE),
        };
        if targets & bit != 0 && allowed {
            take = bit;
            break;
        }
    }

    let from_owner = if has(OWNER) { dist2(at, owner) } else { f64::MAX };
    // When the owner is this near and wants it, and this far it no longer walks.
    let (start, stop): (f64, f64) = match kind {
        WOLF => (10.0, 2.0),
        CAT => (10.0, 5.0),
        _ => (5.0, 1.0),
    };
    let fox = kind == FOX;
    // A fox looks about for two to four times 90 ticks.
    let looks = f64::from(2 + (id.unsigned_abs() % 3) as u32) * 90.0;
    let sleeps = || has(SHELTERED) && !has(ALERT) && !has(FOE);
    let stalks = || has(FOE) && has(STALKABLE) && !has(CROUCHED) && !has(ASLEEP);
    let starts = |doing: Doing, seed: &mut u64| match doing {
        Doing::Panic => has(HURT) && !(fox && has(DEFENDING)),
        Doing::Sit => has(ORDERED) && has(TAME) && !has(WET) && has(GROUND) && !(from_owner < 144.0 && has(ATTACKED)),
        // A wolf shies only from a llama that is strong enough for it; a tempted cat from nobody.
        Doing::Avoid => has(THREAT) && !has(TAME) && (kind != WOLF || strength >= (roll(seed) * 5.0).floor()),
        Doing::Leap => has(FOE) && has(GROUND) && !(fox && has(CROUCHED)) && (4.0..=16.0).contains(&dist2(at, foe)) && chance(seed, 6.0),
        // Getting up from a crouch or a pounce it goes straight in, before its pose is undone.
        Doing::Melee => has(FOE) && !(fox && (has(ASLEEP) || has(CROUCHED) && !matches!(was, Doing::Crouch | Doing::Spring))),
        Doing::Crouch => was == Doing::Stalk && has(FOE) && has(STALKABLE) && has(CLEAR) && has(GROUND) && !has(ASLEEP) && (4.0..=36.0).contains(&dist2(at, foe)),
        Doing::Spring => was == Doing::Crouch && has(FOE) && has(PRIMED) && has(CLEAR) && has(GROUND) && (2.0..=7.0).contains(&(foe[0] - at[0]).hypot(foe[2] - at[2])),
        Doing::Pounce => has(FOE),
        Doing::Owner => has(COMES) && from_owner >= start * start,
        Doing::Breed => has(MATE),
        Doing::Stroll => !has(GOING) && !has(IDLE) && chance(seed, 120.0),
        Doing::Tempt => has(TEMPTER) && !has(CALM) && (kind == OCELOT || !has(TAME)),
        Doing::Relax => has(TAME) && !has(ORDERED) && has(SLEEPS) && has(OWN_BED) && from_owner <= 100.0,
        Doing::Bed => has(TAME) && !has(ORDERED) && !has(LYING) && has(BED),
        Doing::Seat => has(TAME) && !has(ORDERED) && has(SEAT),
        Doing::Tag => has(FRIEND),
        Doing::Stalk => stalks() && dist2(at, foe) > 36.0,
        Doing::Shelter => has(BED) && !has(FOE) && !has(ASLEEP),
        // The game counts down up to 140 ticks before it lies down.
        Doing::Sleep => sleeps() && (has(ASLEEP) || chance(seed, 70.0)),
        Doing::Parent => has(BABY) && has(FRIEND) && !has(DEFENDING) && dist2(at, friend) >= 9.0,
        Doing::Berries => has(SEAT) && !has(ASLEEP),
        Doing::Search => has(OWN_BED) && !has(FOE) && !has(ASLEEP) && chance(seed, 10.0),
        Doing::Perch => !has(FOE) && !has(ALERT) && !has(GOING) && !has(CROUCHED | ASLEEP) && chance(seed, 100.0),
        Doing::Caravan => has(OWN_BED),
        Doing::Spit => has(FOE),
        // The game draws one in 1000, a lamb one in 50, every other tick.
        Doing::Eat => has(GRAZES) && chance(seed, if has(BABY) { 100.0 } else { 2000.0 }),
        Doing::Sent => has(SENT),
        Doing::Nothing => false,
    };
    let goes_on = |doing: Doing| match doing {
        Doing::Panic | Doing::Avoid | Doing::Stroll => has(GOING),
        Doing::Sit => has(ORDERED),
        Doing::Leap => !has(GROUND),
        Doing::Melee => has(FOE) && !(fox && has(CROUCHED)),
        Doing::Pounce => has(FOE) && dist2(at, foe) <= 225.0,
        Doing::Owner => has(COMES) && from_owner > stop * stop && (has(GOING) || since < 20.0),
        Doing::Breed => has(MATE),
        Doing::Tempt => has(TEMPTER) && !has(STARTLED),
        Doing::Relax => has(TAME) && !has(ORDERED) && has(SLEEPS) && has(OWN_BED),
        // As the game's walks to a block: given up after a while.
        Doing::Bed => has(TAME) && !has(ORDERED) && has(BED) && since < 1200.0,
        Doing::Seat => has(TAME) && !has(ORDERED) && has(SEAT) && since < 1200.0,
        Doing::Tag => has(FRIEND) && (has(GOING) || since < 20.0),
        // Near its prey it crouches, or with the way blocked goes in.
        Doing::Stalk => stalks() && dist2(at, foe) > 36.0,
        // Not beside its prey, and not for ever.
        Doing::Crouch => has(FOE) && has(STALKABLE) && has(CLEAR) && since < 40.0 && (4.0..=49.0).contains(&dist2(at, foe)),
        // The takeoff is not seen at once.
        Doing::Spring => !has(GROUND) || since < 5.0,
        Doing::Shelter => has(GOING),
        Doing::Sleep => sleeps(),
        Doing::Parent => has(BABY) && has(FRIEND) && !has(DEFENDING) && (9.0..=256.0).contains(&dist2(at, friend)),
        Doing::Berries => has(SEAT) && since < 1200.0,
        Doing::Search => has(OWN_BED) && !has(FOE),
        Doing::Perch => !has(FOE) && since < looks,
        Doing::Caravan => has(OWN_BED),
        Doing::Spit => has(FOE),
        Doing::Eat => has(GRAZES),
        Doing::Sent => has(SENT),
        Doing::Nothing => false,
    };

    let rules = table(kind);
    let running = rules.iter().find(|r| r.1 == was && goes_on(was));
    let picked = rules
        .iter()
        .take_while(|r| running.is_none_or(|now| r.0 < now.0))
        .find(|r| starts(r.1, seed))
        .or(running);
    let (doing, mut speed) = picked.map_or((Doing::Nothing, 0.0), |r| (r.1, r.2));
    // Begun now, also when it is the same thing over again.
    let first = running.is_none_or(|r| r.1 != doing);

    let mut mode = KEEP;
    let mut to = at;
    let mut deed = 0;
    let mut go = |p: P| (mode, to) = (GO, p);
    let mut halt = false;
    match doing {
        Doing::Panic | Doing::Stroll => {
            // A parrot flies higher.
            let reach = match (doing, kind) {
                (Doing::Panic, _) => (5.0, 4.0),
                (_, PARROT) => (8.0, 7.0),
                // Wet, the game looks farther for dry land.
                (_, COW..) if has(WET) => (15.0, 7.0),
                _ => (10.0, 7.0),
            };
            if first {
                // Burning, it makes for the nearest water; else anywhere.
                let water = if doing == Doing::Panic && has(FIRE) { water(&ground, at) } else { None };
                if let Some(p) = water.or_else(|| spot(&ground, at, wide, reach, seed, doing == Doing::Stroll && kind >= COW, |_| true)) {
                    go(p);
                }
            }
            if doing == Doing::Panic && kind != OCELOT && has(TAME) && has(COMES) && from_owner >= 144.0 {
                deed |= TELEPORT;
            }
        }
        Doing::Avoid => {
            if fox {
                speed = if dist2(at, threat) < 49.0 { 1.4 } else { 1.6 };
            } else if kind == CAT || kind == OCELOT {
                speed = if dist2(at, threat) < 49.0 { 1.33 } else { 0.8 };
            }
            if first {
                let here = dist2(at, threat);
                if let Some(p) = spot(&ground, at, wide, (16.0, 7.0), seed, false, |p| dist2(p, threat) > here) {
                    go(p);
                }
            }
        }
        Doing::Sit => {
            halt = true;
            deed |= SIT_DOWN;
        }
        Doing::Leap => {
            if first {
                deed |= LEAP;
            }
        }
        Doing::Melee => {
            go(foe);
            deed |= BITE;
        }
        Doing::Pounce => {
            let (far, near) = (dist2(at, foe), (2.0 * width).powi(2));
            speed = if far > near && far < 16.0 { 1.33 } else if far < 225.0 { 0.6 } else { 0.8 };
            go(foe);
            if far <= near {
                deed |= BITE;
            }
        }
        Doing::Owner => {
            if from_owner >= 144.0 {
                deed |= TELEPORT;
            } else {
                go(owner);
            }
        }
        Doing::Breed => {
            go(mate);
            if since >= 60.0 && dist2(at, mate) < 9.0 {
                deed |= BREED_NOW;
            }
        }
        Doing::Tempt => {
            if dist2(at, tempter) > 6.25 {
                go(tempter);
            } else {
                halt = true;
            }
        }
        Doing::Relax => {
            go(own_bed);
            if from_owner < 2.5 {
                deed |= if since > 40.0 { LIE } else { CURL };
            }
        }
        Doing::Bed | Doing::Seat => {
            let on = if doing == Doing::Bed { bed } else { seat };
            if (at[0] - on[0]).hypot(at[2] - on[2]) < 0.8 && (at[1] - on[1]).abs() < 1.5 {
                halt = true;
                deed |= if doing == Doing::Bed { LIE } else { SIT_DOWN };
            } else {
                go(on);
            }
        }
        Doing::Tag => {
            let far = dist2(at, friend);
            if far > 9.0 {
                go(friend);
            } else if far <= 3.0 {
                go([2.0 * at[0] - friend[0], at[1], 2.0 * at[2] - friend[2]]);
            } else {
                halt = true;
            }
        }
        Doing::Stalk => go(foe),
        Doing::Crouch => {
            halt = true;
            deed |= CROUCH;
        }
        Doing::Spring => {
            if first {
                // For a fox the owner's point is how its prey moved last tick: it aims half that far ahead.
                let off = [foe[0] - at[0], foe[1] - at[1], foe[2] - at[2]];
                let half = 0.5 * f64::from(arc(off).1);
                let lead = |v: f64| v.clamp(-0.3, 0.3) * half;
                to = arc([off[0] + lead(owner[0]), off[1], off[2] + lead(owner[2])]).0;
                deed |= SPRING;
            }
            if has(FOE) && dist2(at, foe) <= 4.0 {
                deed |= BITE;
            }
        }
        Doing::Shelter => {
            if first {
                go(bed);
            }
        }
        Doing::Sleep => {
            halt = true;
            deed |= SLEEP;
        }
        Doing::Parent => go(friend),
        Doing::Berries => {
            if dist2(at, seat) < 4.0 {
                halt = true;
                deed |= PICK;
            } else {
                // No way leads into a berry bush: to just short of it.
                let (x, z) = (at[0] - seat[0], at[2] - seat[2]);
                let short = 1.1 / x.hypot(z).max(1.1);
                go([seat[0] + x * short, seat[1], seat[2] + z * short]);
            }
        }
        Doing::Search => go(own_bed),
        Doing::Perch => {
            halt = true;
            deed |= SIT_DOWN;
        }
        Doing::Caravan => {
            // Two blocks behind the one ahead.
            let (x, y, z) = (own_bed[0] - at[0], own_bed[1] - at[1], own_bed[2] - at[2]);
            let far = dist2(at, own_bed).sqrt();
            if far <= 2.0 {
                halt = true;
            } else {
                let part = (far - 2.0) / far;
                go([at[0] + x * part, at[1] + y * part, at[2] + z * part]);
            }
        }
        Doing::Spit => {
            if dist2(at, foe) > 400.0 {
                go(foe);
            } else {
                halt = true;
                deed |= BITE;
            }
        }
        Doing::Eat => halt = true,
        Doing::Sent => {
            if has(FLEES) {
                speed = 1.3;
            }
            go(owner);
        }
        Doing::Nothing => {}
    }
    if halt {
        mode = HALT;
    }
    // The morning's gift, as it gets up off the bed of an owner who has slept.
    if was == Doing::Relax && doing != Doing::Relax && has(DAWN) && roll(seed) < 0.7 {
        deed |= GIFT;
    }
    if kind == WOLF && has(TEMPTER) {
        deed |= BEG;
    }
    if kind == PARROT && has(PERCHABLE) && has(TOUCHING) && !has(ORDERED) {
        deed |= PERCH;
    }
    out.copy_from_slice(&[f64::from(doing as u8), mode, to[0], to[1], to[2], speed, f64::from(deed), f64::from(take)]);
}

impl Drive {
    /// `input` is the tick, how many, and LAND_IN numbers per mob. Writes LAND_OUT per mob; returns how many numbers.
    pub fn land(&self, input: &[f64], out: &mut [f64]) -> Option<usize> {
        let (head, rows) = input.split_at_checked(2)?;
        let count = head[1] as usize;
        if !head[0].is_finite() || head[0] < 0.0 || count > 4096 {
            return None;
        }
        let rows = rows.get(..count * LAND_IN)?;
        let out = out.get_mut(..count * LAND_OUT)?;
        // The flags are the one number that may be larger than a coordinate.
        if !rows.iter().enumerate().all(|(i, f)| f.is_finite() && f.abs() < if i % LAND_IN == 8 { 1.4e8 } else { 3.4e7 }) || rows.chunks_exact(LAND_IN).any(|r| !(r[6] > 0.0 && r[6] <= 8.0 && r[7] > 0.0 && r[7] <= 8.0)) {
            return None;
        }
        for (row, out) in rows.chunks_exact(LAND_IN).zip(out.chunks_exact_mut(LAND_OUT)) {
            one(self, head[0] as u64, row, out);
        }
        Some(count * LAND_OUT)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::nav::tests::flat as ground;

    /// One mob at the origin: every point given lies `off` blocks east.
    fn ask(kind: usize, flags: u32, off: f64, was: Doing, since: f64, targets: u32) -> [f64; LAND_OUT] {
        let drive = Drive { world: ground(), ..Drive::default() };
        let mut input = vec![100.0, 1.0, kind as f64, 5.0, 0.0, 0.5, 0.0, 0.5, 0.6, 0.85, f64::from(flags)];
        for _ in 0..9 {
            input.extend([0.5 + off, 0.0, 0.5]);
        }
        input.extend([5.0, 200.0, f64::from(was as u8), since, f64::from(targets)]);
        let mut out = [0.0; LAND_OUT];
        assert_eq!(drive.land(&input, &mut out), Some(LAND_OUT));
        out
    }

    fn does(out: &[f64; LAND_OUT]) -> (Doing, u32, u32) {
        (ALL[out[0] as usize], out[6] as u32, out[7] as u32)
    }

    #[test]
    fn a_higher_rank_takes_over_and_an_equal_one_waits() {
        let tame = TAME | OWNER | COMES | GROUND | GOING;
        // Far from its owner it is taken there; told to sit, it sits; hurt, it runs.
        assert_eq!(does(&ask(WOLF, tame, 14.0, Doing::Nothing, 0.0, 0)), (Doing::Owner, TELEPORT, 0));
        assert_eq!(does(&ask(WOLF, tame | ORDERED, 14.0, Doing::Owner, 5.0, 0)), (Doing::Sit, SIT_DOWN, 0));
        assert_eq!(does(&ask(WOLF, tame | ORDERED | HURT, 3.0, Doing::Sit, 5.0, 0)).0, Doing::Panic);
        // A parrot's wandering ranks with following: it is not broken off for the owner.
        assert_eq!(does(&ask(PARROT, tame, 8.0, Doing::Stroll, 5.0, 0)).0, Doing::Stroll);
    }

    #[test]
    fn hunting_and_taking_sides() {
        assert_eq!(does(&ask(WOLF, GROUND, 8.0, Doing::Nothing, 0.0, PREY)).2, PREY);
        assert_eq!(does(&ask(WOLF, TAME | GROUND, 8.0, Doing::Nothing, 0.0, PREY)).2, 0);
        assert_eq!(does(&ask(WOLF, TAME | FOE, 8.0, Doing::Melee, 5.0, OWNERS_FOE | PREY)).2, OWNERS_FOE);
        assert_eq!(does(&ask(OCELOT, FOE, 0.8, Doing::Nothing, 0.0, 0)), (Doing::Pounce, BITE, 0));
    }

    #[test]
    fn a_fox_stalks_crouches_pounces_and_sleeps_under_a_roof() {
        let hunt = FOE | STALKABLE | CLEAR | GROUND;
        assert_eq!(does(&ask(FOX, hunt, 8.0, Doing::Nothing, 0.0, 0)).0, Doing::Stalk);
        assert_eq!(does(&ask(FOX, hunt, 5.0, Doing::Stalk, 5.0, 0)), (Doing::Crouch, CROUCH, 0));
        assert_eq!(does(&ask(FOX, hunt | CROUCHED, 5.0, Doing::Crouch, 10.0, 0)).0, Doing::Crouch);
        assert_eq!(does(&ask(FOX, hunt | CROUCHED | PRIMED, 5.0, Doing::Crouch, 16.0, 0)), (Doing::Spring, SPRING, 0));
        // No small hop out of a crouch; beside its prey, or after too long, it gets up and goes in.
        for i in 0..20 {
            assert_ne!(does(&ask(FOX, hunt | CROUCHED, 3.0, Doing::Nothing, f64::from(i), 0)).0, Doing::Leap);
        }
        assert_eq!(does(&ask(FOX, hunt | CROUCHED, 1.5, Doing::Crouch, 10.0, 0)), (Doing::Melee, BITE, 0));
        assert_eq!(does(&ask(FOX, hunt | CROUCHED, 5.0, Doing::Crouch, 40.0, 0)), (Doing::Melee, BITE, 0));
        // In the air nothing breaks it off; on the ground it bites on.
        assert_eq!(does(&ask(FOX, FOE | HURT, 1.0, Doing::Spring, 8.0, 0)), (Doing::Spring, BITE, 0));
        assert_eq!(does(&ask(FOX, FOE | GROUND | CROUCHED, 1.0, Doing::Spring, 8.0, 0)).0, Doing::Melee);
        assert_eq!(does(&ask(FOX, SHELTERED | ASLEEP, 1.0, Doing::Sleep, 50.0, 0)), (Doing::Sleep, SLEEP, 0));
        assert_ne!(does(&ask(FOX, SHELTERED | ASLEEP | ALERT, 1.0, Doing::Sleep, 50.0, 0)).0, Doing::Sleep);
    }

    #[test]
    fn a_pounce_comes_down_on_its_prey() {
        for (far, up) in [(2.0, 0.0), (3.5, 0.0), (5.0, 0.0), (7.0, 0.0), (4.0, 1.0), (5.0, -2.0)] {
            let (v, ticks) = arc([far * 0.6, up, far * 0.8]);
            let (mut at, mut v, mut high) = ([0.0; 3], v, 0.0f64);
            for _ in 0..ticks {
                at = [at[0] + v[0], at[1] + v[1], at[2] + v[2]];
                v = [v[0] * 0.91, (v[1] - 0.08) * 0.98, v[2] * 0.91];
                high = high.max(at[1]);
            }
            assert!((at[0] - far * 0.6).hypot(at[2] - far * 0.8) < 1.0, "{far} {up}: {at:?}");
            assert!((at[1] - up).abs() < 1.0 && (0.9..=2.2).contains(&high), "{far} {up}: {at:?}, {high} high");
        }
    }

    #[test]
    fn a_llama_keeps_in_line_and_spits() {
        assert_eq!(does(&ask(LLAMA, OWN_BED, 6.0, Doing::Nothing, 0.0, 0)).0, Doing::Caravan);
        assert!((ask(LLAMA, OWN_BED, 6.0, Doing::Caravan, 5.0, 0)[2] - 4.5).abs() < 1e-9);
        assert_eq!(does(&ask(TRADER, FOE | HURT, 8.0, Doing::Nothing, 0.0, 0)).0, Doing::Panic);
        assert_eq!(does(&ask(LLAMA, FOE | HURT, 8.0, Doing::Nothing, 0.0, 0)), (Doing::Spit, BITE, 0));
        assert_eq!(does(&ask(RABBIT, THREAT, 5.0, Doing::Nothing, 0.0, 0)).0, Doing::Avoid);
    }

    #[test]
    fn farm_animals_panic_breed_follow_and_graze() {
        let drawn = |kind, flags, off| (0..400).map(|i| ask(kind, flags, off, Doing::Nothing, f64::from(i), 0)).collect::<Vec<_>>();
        assert_eq!(does(&ask(COW, HURT | TEMPTER | MATE, 5.0, Doing::Nothing, 0.0, 0)).0, Doing::Panic);
        assert_eq!(ask(CHICKEN, HURT, 5.0, Doing::Nothing, 0.0, 0)[5], 1.4);
        assert_eq!(does(&ask(PIG, TEMPTER | MATE, 5.0, Doing::Tempt, 5.0, 0)).0, Doing::Breed);
        assert_eq!(does(&ask(PIG, MATE, 2.0, Doing::Breed, 60.0, 0)), (Doing::Breed, BREED_NOW, 0));
        assert_eq!(ask(SHEEP, TEMPTER, 2.0, Doing::Nothing, 0.0, 0)[1], HALT);
        assert_eq!(does(&ask(COW, BABY | FRIEND, 5.0, Doing::Nothing, 0.0, 0)).0, Doing::Parent);
        assert_ne!(does(&ask(COW, BABY | FRIEND, 2.0, Doing::Parent, 5.0, 0)).0, Doing::Parent);
        // A mouthful is finished, and broken off for food in a hand. Only sheep graze.
        assert_eq!(does(&ask(SHEEP, GRAZES, 5.0, Doing::Eat, 5.0, 0)).0, Doing::Eat);
        assert_eq!(does(&ask(SHEEP, GRAZES | TEMPTER, 5.0, Doing::Eat, 5.0, 0)).0, Doing::Tempt);
        // `ask` stands for 5 ticks at one time of the world, so only the chance is the same for all of these.
        assert!(drawn(COW, GRAZES, 1.0).iter().all(|o| does(o).0 != Doing::Eat));
    }

    #[test]
    fn a_sent_farm_animal_lets_only_panic_in() {
        let sent = SENT | OWNER | TEMPTER | MATE | BABY | FRIEND;
        for (kind, was) in [(COW, Doing::Breed), (PIG, Doing::Tempt), (SHEEP, Doing::Parent), (CHICKEN, Doing::Nothing)] {
            assert_eq!(does(&ask(kind, sent, 5.0, was, 5.0, 0)).0, Doing::Sent);
            assert_eq!(does(&ask(kind, sent | HURT, 5.0, Doing::Sent, 5.0, 0)).0, Doing::Panic);
        }
        assert_eq!(ask(COW, sent | FLEES, 5.0, Doing::Sent, 5.0, 0)[5], 1.3);
    }

    #[test]
    fn a_stroll_makes_for_grass() {
        let mut world = ground();
        for x in 1..=10 {
            for z in -10..=10 {
                world.set(0, [x, -1, z], GRASS);
            }
        }
        let walker = Walker { level: 0, height: 0.85, safe_fall: 3, swims: true, breaks: false, bashes: false, wide: 1, climbs: false, dry: false, flies: false, dives: false, water: false, lava: false };
        let ground = Ground::new(&world, walker);
        let mut seed = 1;
        for _ in 0..50 {
            assert!(spot(&ground, [0.5, 0.0, 0.5], 1, (10.0, 0.0), &mut seed, true, |_| true).unwrap()[0] > 1.0);
        }
    }

    #[test]
    fn a_cat_curls_up_with_its_owner_and_now_and_then_brings_something() {
        let asleep = TAME | OWNER | SLEEPS | OWN_BED;
        assert_eq!(does(&ask(CAT, asleep, 1.0, Doing::Relax, 10.0, 0)), (Doing::Relax, CURL, 0));
        assert_eq!(does(&ask(CAT, asleep, 1.0, Doing::Relax, 50.0, 0)), (Doing::Relax, LIE, 0));
        assert!((0..20).any(|i| does(&ask(CAT, TAME | OWNER | DAWN, 3.0, Doing::Relax, f64::from(i), 0)).1 & GIFT != 0));
    }
}
