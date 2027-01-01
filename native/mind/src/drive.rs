//! Walks every mob that Rust runs: searches its way on the workers, and each tick says where to head next. A search
//! started in one call is taken up in the next, in the order it was asked for, so the same game plays the same.

use std::collections::{BTreeMap, HashMap};
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::mpsc::{Receiver, TryRecvError};

use crate::nav::*;

/// The tick number and how many mobs.
pub const AI_HEAD: usize = 2;
/// Id, level, where (x y z), width, height, flags, whether it wants to go, where to (x y z).
pub const AI_IN: usize = 12;
/// State, where to head (x y z), jump, places the last search looked at.
pub const AI_OUT: usize = 6;

pub const WET: u32 = 1;
pub const BLOCKED: u32 = 2;
pub const BREAKS: u32 = 4;
pub const SWIMS: u32 = 8;
pub const CLIMBS: u32 = 16;
pub const DRY: u32 = 32;
/// Flies; swims through water and walks on land.
const FLIES: u32 = 64;
const DIVES: u32 = 128;
const LAVA_WALKS: u32 = 256;
/// Through water only.
const WATER_ONLY: u32 = 512;
/// Goes at iron doors too; see pursue.rs.
pub const BASHES: u32 = 1024;

/// Stand still; walk to the point; break the door at the point; there; something failed; as near as it can get.
pub const IDLE: f64 = 0.0;
pub const FOLLOW: f64 = 1.0;
pub const AT_DOOR: f64 = 2.0;
pub const ARRIVED: f64 = 3.0;
pub const FAILED: f64 = 4.0;
pub const NO_WAY: f64 = 5.0;

const MOST_MOBS: usize = 4096;
/// Places one search looks at, and all searches of one tick together: what is over waits for the next.
const PER_SEARCH: u32 = 1500;
const PER_TICK: u32 = 18_000;
/// Ticks between searches of one mob: as a rule, when the last found no way, and without progress before a new one.
const AGAIN: u64 = 10;
const NO_WAY_AGAIN: u64 = 40;
const STUCK: u64 = 40;
/// Ticks after which a mob nobody asked about is forgotten.
const FORGOTTEN: u64 = 200;
/// How many steps ahead it heads, and how close walkers come before they give way.
const AHEAD: usize = 4;
const ROOM: f64 = 0.7;

#[derive(Default)]
pub(crate) struct Mob {
    path: Vec<Node>,
    at: usize,
    goal: [f64; 3],
    reached: bool,
    blind: bool,
    dirty: bool,
    failed: bool,
    /// No search of it has come back yet.
    fresh: bool,
    /// The block whose middle it is making for, after being caught.
    centring: Option<Cell>,
    searched: Option<u64>,
    best: f64,
    moved: u64,
    seen: u64,
    looked: u32,
    wide: i32,
}

pub(crate) type Done = Vec<(i32, Option<Found>, [f64; 3])>;

#[derive(Default)]
pub struct Drive {
    pub world: World,
    pub(crate) mobs: BTreeMap<i32, Mob>,
    pub(crate) jobs: Option<Receiver<Done>>,
    pub(crate) levels: HashMap<i32, i32>,
    pub(crate) now: u64,
}

fn cell(at: [f64; 3]) -> Cell {
    // A hair up, so that feet on a slab count as in its cell and feet on a full block as above it.
    [at[0].floor() as i32, (at[1] + 0.01).floor() as i32, at[2].floor() as i32]
}

fn flat(a: [f64; 3], b: [f64; 3]) -> f64 {
    (a[0] - b[0]).hypot(a[2] - b[2])
}

fn middle(n: &Node, wide: i32) -> [f64; 3] {
    let half = f64::from(wide.max(1)) * 0.5;
    [f64::from(n.cell[0]) + half, n.floor, f64::from(n.cell[2]) + half]
}

/// The cell a body of that many blocks each way is filed under.
pub(crate) fn corner(at: [f64; 3], wide: i32) -> Cell {
    let shift = f64::from(wide - 1) * 0.5;
    cell([at[0] - shift, at[1], at[2] - shift])
}

/// The cell a body is in. A wide one that is off the middle may round into a wall: then the nearest cell it can be in.
pub(crate) fn home(ground: &Ground, at: [f64; 3], wide: i32) -> Cell {
    let first = corner(at, wide);
    if ground.floor(first).is_some() {
        return first;
    }
    // Feet on the low half of a stair are inside its cell; the way goes on from the top of it.
    let above = [first[0], first[1] + 1, first[2]];
    if matches!(ground.class(first) >> 4, SOLID | STAIR) && ground.floor(above).is_some() {
        return above;
    }
    if wide == 1 {
        return first;
    }
    let half = f64::from(wide) * 0.5;
    let low = corner([at[0] - 0.5, at[1], at[2] - 0.5], wide);
    [[0, 0], [1, 0], [0, 1], [1, 1]]
        .iter()
        .map(|[x, z]| [low[0] + x, first[1], low[2] + z])
        .filter(|&c| ground.floor(c).is_some())
        .min_by(|a, b| {
            let far = |c: &Cell| flat(at, [f64::from(c[0]) + half, 0.0, f64::from(c[2]) + half]);
            far(a).total_cmp(&far(b))
        })
        .unwrap_or(first)
}

pub(crate) fn wide(width: f64) -> i32 {
    (width.ceil() as i32).clamp(1, 4)
}

struct Ask {
    id: i32,
    level: i32,
    at: [f64; 3],
    width: f64,
    height: f64,
    flags: u32,
    goal: Option<[f64; 3]>,
}

fn read(row: &[f64]) -> Option<Ask> {
    let sane = |v: &[f64]| v.iter().all(|f| f.is_finite() && f.abs() < 3.2e7);
    let size = |f: f64| f > 0.0 && f <= 8.0;
    if !sane(row) || !size(row[5]) || !size(row[6]) {
        return None;
    }
    Some(Ask {
        id: row[0] as i32,
        level: row[1] as i32,
        at: [row[2], row[3], row[4]],
        width: row[5],
        height: row[6],
        flags: row[7] as u32,
        goal: (row[8] > 0.0).then(|| [row[9], row[10], row[11]]),
    })
}

fn walker(ask: &Ask) -> Walker {
    Walker { level: ask.level, height: ask.height, safe_fall: 3, swims: ask.flags & SWIMS != 0, breaks: ask.flags & BREAKS != 0, bashes: ask.flags & BASHES != 0, wide: wide(ask.width), climbs: ask.flags & CLIMBS != 0, dry: ask.flags & DRY != 0, flies: ask.flags & FLIES != 0, dives: ask.flags & DIVES != 0, lava: ask.flags & LAVA_WALKS != 0, water: ask.flags & WATER_ONLY != 0 }
}

impl Drive {
    pub fn clear(&mut self) {
        *self = Drive::default();
    }

    /// A block changed: whoever's way goes by it looks again, and so does whoever found none.
    pub fn changed(&mut self, level: i32, at: Cell, class: u8) {
        if !self.world.set(level, at, class) {
            return;
        }
        for (id, mob) in &mut self.mobs {
            let near = |n: &Node| (0..mob.wide.max(1)).contains(&(at[0] - n.cell[0])) && (0..mob.wide.max(1)).contains(&(at[2] - n.cell[2])) && (-1..=2).contains(&(at[1] - n.cell[1]));
            if self.levels.get(id) == Some(&level) && (!mob.reached || mob.path.iter().skip(mob.at).any(near)) {
                mob.dirty = true;
            }
        }
    }

    pub fn section(&mut self, key: Key, blocks: &[u8]) -> bool {
        let put = self.world.put(key, blocks);
        for mob in self.mobs.values_mut() {
            mob.dirty |= mob.blind;
        }
        put
    }

    /// The points of one mob's way that are still ahead.
    pub fn path(&self, id: i32) -> impl Iterator<Item = [f64; 3]> + '_ {
        self.mobs.get(&id).into_iter().flat_map(|m| m.path.iter().skip(m.at).map(|n| middle(n, m.wide)))
    }

    /// Takes up what the workers have found, if they are done; never waits for them.
    fn take(&mut self) {
        let Some(done) = self.jobs.as_ref().map(Receiver::try_recv) else { return };
        if matches!(done, Err(TryRecvError::Empty)) {
            return;
        }
        self.jobs = None;
        let Ok(done) = done else { return };
        for (id, found, goal) in done {
            let Some(mob) = self.mobs.get_mut(&id) else { continue };
            // It has stopped walking since it asked.
            if mob.searched.is_none() {
                continue;
            }
            let Some(found) = found else {
                mob.failed = true;
                continue;
            };
            mob.fresh = false;
            mob.failed = false;
            mob.path = found.way;
            mob.at = 0;
            mob.goal = goal;
            mob.reached = found.reached;
            mob.blind = found.blind;
            mob.looked = found.looked;
            mob.best = f64::MAX;
            mob.moved = self.now;
        }
    }

    /// `input` is AI_HEAD numbers and AI_IN per mob, nearest first. Writes AI_OUT per mob; returns how many numbers.
    pub fn tick(&mut self, input: &[f64], out: &mut [f64]) -> Option<usize> {
        let (head, rows) = input.split_at_checked(AI_HEAD)?;
        let count = head[1] as usize;
        if !head[0].is_finite() || count > MOST_MOBS {
            return None;
        }
        let rows = rows.get(..count * AI_IN)?;
        let out = out.get_mut(..count * AI_OUT)?;
        let asks: Vec<Ask> = rows.chunks_exact(AI_IN).map(read).collect::<Option<_>>()?;
        self.now = head[0] as u64;
        self.take();
        let now = self.now;

        let mut searches = Vec::new();
        for ask in &asks {
            let mob = self.mobs.entry(ask.id).or_default();
            self.levels.insert(ask.id, ask.level);
            mob.seen = now;
            mob.wide = wide(ask.width);
            let Some(goal) = ask.goal else {
                mob.path.clear();
                mob.searched = None;
                continue;
            };
            let moved = flat(goal, mob.goal).max((goal[1] - mob.goal[1]).abs()) > (flat(goal, ask.at) * 0.1).max(0.9);
            let stuck = !mob.path.is_empty() && now.saturating_sub(mob.moved) > STUCK;
            let wait = if mob.reached || mob.searched.is_none() { AGAIN } else { NO_WAY_AGAIN };
            // One batch at a time: while one is out, nobody new asks.
            let due = self.jobs.is_none() && mob.searched.is_none_or(|t| mob.dirty || now.saturating_sub(t) >= wait && (moved || stuck || !mob.reached));
            if due && (searches.len() as u32) < PER_TICK / PER_SEARCH {
                mob.fresh |= mob.searched.is_none();
                mob.searched = Some(now);
                mob.dirty = false;
                let who = walker(ask);
                searches.push((ask.id, who, home(&Ground::new(&self.world, who), ask.at, who.wide), goal));
            }
        }
        if !searches.is_empty() {
            let world = self.world.clone();
            self.jobs = Some(rhc_pace::crew::aside(move || {
                let mut jobs: Vec<_> = searches.into_iter().map(|s| (s, None)).collect();
                rhc_pace::crew::together(&mut jobs, 2, |((_, who, start, goal), found)| {
                    *found = catch_unwind(AssertUnwindSafe(|| find(&world, *who, *start, cell(*goal), PER_SEARCH))).ok();
                });
                jobs.into_iter().map(|((id, _, _, goal), found)| (id, found, goal)).collect()
            }));
        }

        // Where everyone stands, by the metre, to give way to each other.
        let mut crowd: HashMap<(i32, i64, i64), Vec<[f64; 3]>> = HashMap::new();
        for ask in &asks {
            crowd.entry((ask.level, ask.at[0].floor() as i64, ask.at[2].floor() as i64)).or_default().push(ask.at);
        }
        for (ask, out) in asks.iter().zip(out.chunks_exact_mut(AI_OUT)) {
            let Some(mob) = self.mobs.get_mut(&ask.id) else { continue };
            let ground = Ground::new(&self.world, walker(ask));
            let (state, mut aim, jump) = steer(mob, ask, &ground, now);
            if state == FOLLOW {
                aim = give_way(ask, aim, &crowd, &ground);
            }
            out.copy_from_slice(&[state, aim[0], aim[1], aim[2], jump, f64::from(mob.looked)]);
        }
        self.mobs.retain(|_, m| now.saturating_sub(m.seen) <= FORGOTTEN);
        let mobs = &self.mobs;
        self.levels.retain(|id, _| mobs.contains_key(id));
        Some(count * AI_OUT)
    }
}

fn steer(mob: &mut Mob, ask: &Ask, ground: &Ground, now: u64) -> (f64, [f64; 3], f64) {
    let stay = (IDLE, ask.at, 0.0);
    if mob.failed {
        return (FAILED, ask.at, 0.0);
    }
    let Some(goal) = ask.goal else { return stay };
    let wet = ask.flags & WET != 0;
    // Off the ground, height is steered like the rest.
    let deep = ask.flags & FLIES != 0 || ask.flags & DIVES != 0 && wet;
    // Past every node that is reached, or that the next one is nearer than.
    // A wide body has less to spare on either side.
    let near = if ask.width > 1.0 { 0.2 } else { (0.2 + ask.width * 0.25).min(0.45) };
    let wide = mob.wide;
    let climbs = ask.flags & CLIMBS != 0;
    // A body with hardly room to spare in a gap of one: it rounds a corner only where its whole width fits.
    let broad = wide == 1 && ask.width > 0.625;
    while let Some(node) = mob.path.get(mob.at) {
        let here = flat(ask.at, middle(node, wide));
        // Not the cave spider, which has room enough.
        let clear = !broad || ask.width <= 0.75 || mob.path.get(mob.at + 1).is_none_or(|next| straight(ground, ask, next));
        let passed = mob.path.get(mob.at + 1).is_some_and(|next| {
            next.floor == node.floor && flat(ask.at, middle(next, wide)) < flat(middle(node, wide), middle(next, wide)) - 0.25
        });
        let level = (ask.at[1] - node.floor).abs() < if wet || deep { 0.9 } else { 0.55 };
        if !(level && (here < 0.15 || clear && (here < near || passed))) {
            break;
        }
        mob.at += 1;
        mob.moved = now;
    }
    let Some(node) = mob.path.get(mob.at) else {
        // At the end of the way: the last bit straight to the goal itself, if that is what the way led to.
        let there = flat(ask.at, goal);
        return match () {
            () if mob.searched.is_none() || mob.fresh || mob.blind && mob.path.is_empty() => stay,
            () if !mob.reached => (NO_WAY, ask.at, 0.0),
            () if there < 0.35 => (ARRIVED, ask.at, 0.0),
            () if there < 2.0 && ground.floor(corner(goal, wide)).is_some() => (FOLLOW, goal, 0.0),
            () => (IDLE, ask.at, 0.0),
        };
    };
    let left = flat(ask.at, middle(node, wide)) + (node.floor - ask.at[1]).abs();
    if left < mob.best - 0.1 {
        mob.best = left;
        mob.moved = now;
    }
    // A shut door in the next step is broken first.
    let bashes = ask.flags & BASHES != 0;
    let door = [node.cell, [node.cell[0], node.cell[1] + 1, node.cell[2]]].into_iter().find(|&c| ground.class(c) >> 4 == DOOR || bashes && ground.class(c) >> 4 == LOCKED);
    if let Some([x, y, z]) = door {
        if flat(ask.at, middle(node, wide)) < 1.6 {
            mob.moved = now;
            return (AT_DOOR, [f64::from(x), f64::from(y), f64::from(z)], 0.0);
        }
    }
    if deep {
        let mut to = mob.at;
        while to + 1 < mob.path.len() && to + 1 < mob.at + AHEAD && clear_line(ground, ask, middle(&mob.path[to + 1], wide)) {
            to += 1;
        }
        return (FOLLOW, middle(&mob.path[to], wide), 0.0);
    }
    // Head for the farthest step that can be walked to in a straight line.
    let mut to = mob.at;
    while to + 1 < mob.path.len() && to + 1 < mob.at + AHEAD && straight(ground, ask, &mob.path[to + 1]) {
        to += 1;
    }
    let node = mob.path[to];
    let mut aim = middle(&node, wide);
    let rise = node.floor - ask.at[1];
    // The game jumps at anything higher than a step that it heads for; up stairs it should just walk. Come at a stair
    // from its side or its back, where it is a whole block high, it is stepped up on as on any block.
    let stairs = ground.class([node.cell[0], node.cell[1] - 1, node.cell[2]]) >> 4 == STAIR;
    if rise > STEP && stairs && ask.flags & BLOCKED == 0 {
        aim[1] = ask.at[1];
    }
    // Caught on a corner: to the middle of the block it is in first, and all the way there, or it would swing to and fro.
    let here = home(ground, ask.at, wide);
    // Up a ladder or vines, for who cannot climb walls: the game climbs what it is on while it pushes into the wall
    // behind it or jumps, so it does both; standing still under the next rung it would never go up.
    let rung = |c: Cell| ground.class(c) >> 4 == CLIMB;
    if !climbs && wide == 1 && node.floor - ask.at[1] > 0.3 && flat(ask.at, middle(&node, wide)) < 0.6 && (rung(here) || rung(node.cell)) {
        let solid = |c: Cell| matches!(ground.class(c) >> 4, SOLID | STAIR);
        let column = if rung(here) { here } else { node.cell };
        let mut aim = middle(&node, wide);
        if let Some([dx, dz]) = [[1, 0], [-1, 0], [0, 1], [0, -1]].into_iter().find(|[dx, dz]| solid([column[0] + dx, column[1], column[2] + dz])) {
            aim[0] += f64::from(dx) * 0.6;
            aim[2] += f64::from(dz) * 0.6;
        }
        return (FOLLOW, aim, 1.0);
    }
    let half = f64::from(wide) * 0.5;
    let mid = [f64::from(here[0]) + half, ask.at[1], f64::from(here[2]) + half];
    // Up a wall: push into it, and the game climbs.
    // A step of the way that is more than a walker takes, until it stands level with it.
    let rise = node.floor - ask.at[1];
    let below = mob.at.checked_sub(1).map_or(ask.at[1], |i| mob.path[i].floor);
    if climbs && rise > 0.01 {
        // Only a real wall is pushed into; a slab or a trapdoor's edge is simply walked up.
        let tall = rise > STEP || node.floor - below > STEP;
        // Minus one: climbing.
        let solid = |c: Cell| matches!(ground.class(c) >> 4, SOLID | STAIR);
        let y = cell(ask.at)[1];
        for [dx, dz] in [[1, 0], [-1, 0], [0, 1], [0, -1]].into_iter().filter(|_| tall) {
            if (0..wide).any(|i| {
                let side = |d: i32, i: i32| if d > 0 { wide } else if d < 0 { -1 } else { i };
                (y.min(node.cell[1])..=node.cell[1]).any(|y| solid([node.cell[0] + side(dx, i), y, node.cell[2] + side(dz, i)]))
            }) {
                aim[0] += f64::from(dx);
                aim[2] += f64::from(dz);
                break;
            }
        }
        return (FOLLOW, aim, -1.0);
    }
    let blocked = ask.flags & BLOCKED != 0;
    if mob.centring != Some(here) {
        mob.centring = (blocked && to == mob.at && !straight(ground, ask, &node)).then_some(here);
    }
    if mob.centring.is_some() && flat(ask.at, mid) > 0.08 {
        aim = mid;
    } else {
        mob.centring = None;
        // Against the edge of an open door, which the block classes do not show: line up with the way first.
        let door = |c: Cell| ground.class(c) >> 4 == OPEN;
        if (blocked || broad) && (door(here) || mob.path[mob.at..=to].iter().any(|n| door(n.cell))) {
            let (dx, dz) = ((aim[0] - ask.at[0]).abs(), (aim[2] - ask.at[2]).abs());
            if broad {
                // Too broad to go down the middle past a panel: a little to one side, then the other, as it is not told which.
                let across = if dx > dz { 2 } else { 0 };
                let along = 2 - across;
                // No farther than its body leaves in the gap.
                let spare = ((1.0 - ask.width) / 2.0 - 0.02).clamp(0.0, 0.12);
                aim[along] = ask.at[along] + (aim[along] - ask.at[along]).clamp(-0.4, 0.4);
                aim[across] = ask.at[across].floor() + 0.5 + if (now / 20) % 2 == 0 { spare } else { -spare };
            } else if dx.min(dz) > 0.01 {
                aim[if dx > dz { 0 } else { 2 }] = ask.at[if dx > dz { 0 } else { 2 }];
            }
        }
    }
    let jump = wet && (rise > 0.3 || ask.flags & BLOCKED != 0);
    (FOLLOW, aim, f64::from(u8::from(jump)))
}

/// Whether a body keeps to level ground all the way to a node.
fn straight(ground: &Ground, ask: &Ask, node: &Node) -> bool {
    if (node.floor - ask.at[1]).abs() > 0.05 {
        return false;
    }
    let to = middle(node, wide(ask.width));
    let half = ask.width / 2.0 + 0.05;
    let steps = (flat(ask.at, to) * 4.0).ceil() as usize;
    // The samples fall into few cells; each is looked at once.
    let mut good = [[i32::MIN; 3]; 8];
    let mut next = 0;
    (0..=steps).all(|i| {
        let t = i as f64 / steps.max(1) as f64;
        let (x, z) = (ask.at[0] + (to[0] - ask.at[0]) * t, ask.at[2] + (to[2] - ask.at[2]) * t);
        [-half, 0.0, half].iter().flat_map(|dx| [-half, 0.0, half].map(|dz| (dx, dz))).all(|(dx, dz)| {
            let at = cell([x + dx, ask.at[1], z + dz]);
            if good.contains(&at) {
                return true;
            }
            let fits = ground.stand(at).is_some_and(|f| (f - node.floor).abs() < 0.05) && !ground.deep(at);
            if fits {
                good[next % good.len()] = at;
                next += 1;
            }
            fits
        })
    })
}

/// Whether the body could go straight there through air or water.
fn clear_line(ground: &Ground, ask: &Ask, to: [f64; 3]) -> bool {
    let half = ask.width / 2.0;
    let d = [to[0] - ask.at[0], to[1] - ask.at[1], to[2] - ask.at[2]];
    let steps = ((d[0] * d[0] + d[1] * d[1] + d[2] * d[2]).sqrt() * 4.0).ceil() as usize;
    (1..=steps).all(|i| {
        let t = i as f64 / steps as f64;
        [-half, half].iter().all(|dx| {
            [-half, half].iter().all(|dz| ground.floor(cell([ask.at[0] + d[0] * t + dx * 0.95, ask.at[1] + d[1] * t, ask.at[2] + d[2] * t + dz * 0.95])).is_some())
        })
    })
}

/// Bends the aim away from those close by, but never over ground it could not stand on.
fn give_way(ask: &Ask, aim: [f64; 3], crowd: &HashMap<(i32, i64, i64), Vec<[f64; 3]>>, ground: &Ground) -> [f64; 3] {
    let (x, z) = (ask.at[0].floor() as i64, ask.at[2].floor() as i64);
    let (mut px, mut pz) = (0.0, 0.0);
    for dx in -1..=1 {
        for dz in -1..=1 {
            // A packed block holds no more than a few that matter.
            for other in crowd.get(&(ask.level, x + dx, z + dz)).into_iter().flatten().take(8) {
                let far = flat(ask.at, *other);
                if far > 0.01 && far < ROOM && (ask.at[1] - other[1]).abs() < 1.0 {
                    px += (ask.at[0] - other[0]) / far * (ROOM - far);
                    pz += (ask.at[2] - other[2]) / far * (ROOM - far);
                }
            }
        }
    }
    let most = 0.4 / f64::hypot(px, pz).max(0.4);
    let bent = [aim[0] + px * most, aim[1], aim[2] + pz * most];
    let safe = (px != 0.0 || pz != 0.0) && flat(ask.at, aim) > 0.6 && {
        let step = [ask.at[0] + (bent[0] - ask.at[0]) * 0.5, ask.at[1], ask.at[2] + (bent[2] - ask.at[2]) * 0.5];
        ground.stand(cell(step)).is_some_and(|f| (f - ask.at[1]).abs() < 0.05)
    };
    if safe {
        bent
    } else {
        aim
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::nav::tests::flat as ground;

    fn row(id: f64, x: f64, z: f64, goal: [f64; 3]) -> Vec<f64> {
        vec![id, 0.0, x, 0.0, z, 0.6, 1.95, 0.0, 1.0, goal[0], goal[1], goal[2]]
    }

    fn run(drive: &mut Drive, tick: u64, x: f64, z: f64, goal: [f64; 3]) -> [f64; AI_OUT] {
        let mut input = vec![tick as f64, 1.0];
        input.extend(row(7.0, x, z, goal));
        let mut out = [0.0; AI_OUT];
        assert_eq!(drive.tick(&input, &mut out), Some(AI_OUT));
        out
    }

    #[test]
    fn walks_there_a_tick_after_asking_and_looks_again_when_a_block_is_put_in_the_way() {
        let mut drive = Drive { world: ground(), ..Drive::default() };
        let goal = [8.5, 0.0, 0.5];
        assert_eq!(run(&mut drive, 1, 0.5, 0.5, goal)[0], IDLE);
        let (mut x, mut z) = (0.5, 0.5);
        for tick in 2..200 {
            // The search runs beside the ticks, which here would otherwise outrun it.
            std::thread::sleep(std::time::Duration::from_millis(1));
            let o = run(&mut drive, tick, x, z, goal);
            if o[0] == ARRIVED {
                return;
            }
            if tick == 5 {
                drive.changed(0, [4, 0, 0], SOLID << 4 | 8);
                drive.changed(0, [4, 1, 0], SOLID << 4 | 8);
            }
            if o[0] == FOLLOW {
                let far = (o[1] - x).hypot(o[3] - z);
                x += (o[1] - x) / far * far.min(0.2);
                z += (o[3] - z) / far * far.min(0.2);
            }
            assert!(tick < 7 || !(4.0..5.0).contains(&x) || !(0.0..1.0).contains(&z), "walked into it at {tick}");
        }
        panic!("never arrived, at {x} {z}");
    }

    /// Stairs as the game shapes them: the low half everywhere, the high half on the side it faces.
    struct Steps(Vec<(Cell, [i32; 2])>);

    impl Steps {
        /// How high the ground under one point is, from what is at or below `feet`.
        fn under(&self, x: f64, z: f64, feet: f64) -> f64 {
            let mut top: f64 = 0.0;
            for &([sx, sy, sz], [fx, fz]) in &self.0 {
                let (ix, iz) = (x - f64::from(sx), z - f64::from(sz));
                if !(0.0..1.0).contains(&ix) || !(0.0..1.0).contains(&iz) {
                    continue;
                }
                let high = [fx, fz] == [9, 9] || (fx > 0 && ix >= 0.5) || (fx < 0 && ix < 0.5) || (fz > 0 && iz >= 0.5) || (fz < 0 && iz < 0.5);
                let h = f64::from(sy) + if high { 1.0 } else { 0.5 };
                if h <= feet + 1.3 {
                    top = top.max(h);
                }
            }
            top
        }

        fn ground(&self, at: [f64; 3], half: f64) -> f64 {
            [-half, half].iter().flat_map(|dx| [-half, half].map(|dz| (dx, dz))).map(|(dx, dz)| self.under(at[0] + dx, at[2] + dz, at[1])).fold(0.0, f64::max)
        }
    }

    /// A walker pushed as the game's move control pushes it: steps up what is no higher than 0.6, jumps when told or
    /// when the aim is higher and close, and is blocked by the rest. Returns where it ended and how often it turned back.
    fn walk(steps: &Steps, start: [f64; 3], goal: [f64; 3], ticks: u64) -> ([f64; 3], u32, bool) {
        let mut drive = Drive { world: ground(), ..Drive::default() };
        for &(c, f) in &steps.0 {
            drive.changed(0, c, if f == [9, 9] { SOLID << 4 | 8 } else { STAIR << 4 | 8 });
        }
        let mut at = start;
        let (mut blocked, mut turns, mut last): (bool, u32, Option<[f64; 2]>) = (false, 0, None);
        let (mut rising, mut air) = (0.0, false);
        for tick in 1..ticks {
            std::thread::sleep(std::time::Duration::from_millis(1));
            let mut input = vec![tick as f64, 1.0];
            input.extend([7.0, 0.0, at[0], at[1], at[2], 0.6, 1.95, if blocked { BLOCKED as f64 } else { 0.0 }, 1.0, goal[0], goal[1], goal[2]]);
            let mut o = [0.0; AI_OUT];
            assert_eq!(drive.tick(&input, &mut o), Some(AI_OUT));
            if o[0] == ARRIVED || flat(at, goal) < 0.35 && (at[1] - goal[1]).abs() < 0.6 {
                return (at, turns, true);
            }
            blocked = false;
            if o[0] != FOLLOW {
                continue;
            }
            let (dx, dz) = (o[1] - at[0], o[3] - at[2]);
            let far = dx.hypot(dz);
            let floor = steps.ground(at, 0.3);
            if !air && (o[4] > 0.0 || o[2] - at[1] > 0.6 && far < 1.0) {
                (rising, air) = (1.25, true);
            }
            if far > 1e-3 {
                let way = [dx / far, dz / far];
                if let Some(l) = last {
                    if l[0] * way[0] + l[1] * way[1] < -0.5 {
                        turns += 1;
                    }
                }
                last = Some(way);
                let next = [at[0] + way[0] * far.min(0.2), at[1], at[2] + way[1] * far.min(0.2)];
                let h = steps.ground(next, 0.3);
                let reach = if air { floor + rising } else { at[1] + 0.6 };
                if h <= reach + 1e-9 {
                    at = [next[0], h.max(if air { at[1] } else { h }), next[2]];
                } else {
                    blocked = true;
                }
            }
            let h = steps.ground(at, 0.3);
            at[1] = if air { h.max(floor) } else { h };
            air = false;
        }
        (at, turns, false)
    }

    fn stairs_east(from: i32, count: i32) -> Steps {
        // A flight three wide, up towards east: the n-th at height n, with full blocks ([9, 9]) under each higher one.
        let mut all = Vec::new();
        for n in 0..count {
            for z in -1..=1 {
                all.push(([from + n, n, z], [1, 0]));
                for y in 0..n {
                    all.push(([from + n, y, z], [9, 9]));
                }
            }
        }
        // And a landing two long at the top.
        for x in from + count..from + count + 2 {
            for z in -1..=1 {
                for y in 0..count {
                    all.push(([x, y, z], [9, 9]));
                }
            }
        }
        Steps(all)
    }

    #[test]
    fn walks_up_and_down_a_flight_without_turning_about() {
        let steps = stairs_east(3, 4);
        // From the front, then from the side, then down again from the top.
        for (start, goal) in [([0.5, 0.0, 0.5], [7.5, 4.0, 0.5]), ([4.5, 0.0, -4.5], [6.5, 4.0, 0.5]), ([6.5, 4.0, 0.5], [0.5, 0.0, 0.5])] {
            let (end, turns, arrived) = walk(&steps, start, goal, 400);
            assert!(arrived && turns <= 1, "from {start:?} to {goal:?}: at {end:?}, turned back {turns} times");
        }
    }

    #[test]
    fn a_walker_standing_on_the_low_half_of_a_step_finds_its_way_on() {
        let steps = stairs_east(3, 4);
        let (end, turns, arrived) = walk(&steps, [4.2, 1.5, 0.5], [7.5, 4.0, 0.5], 300);
        assert!(arrived && turns <= 1, "at {end:?}, turned back {turns} times");
    }

    /// A flight one wide up towards +z between two walls, with a landing at the top: the way in is from the front only.
    fn walled_north(x: i32, from: i32, count: i32) -> Steps {
        let mut all = Vec::new();
        for n in 0..count {
            all.push(([x, n, from + n], [0, 1]));
            for y in 0..n {
                all.push(([x, y, from + n], [9, 9]));
            }
        }
        for z in from + count..from + count + 2 {
            for y in 0..count {
                all.push(([x, y, z], [9, 9]));
            }
        }
        for z in from..from + count + 2 {
            for y in 0..count + 3 {
                all.push(([x - 1, y, z], [9, 9]));
                all.push(([x + 1, y, z], [9, 9]));
            }
        }
        Steps(all)
    }

    #[test]
    fn goes_round_to_the_foot_of_a_walled_flight_and_up_it() {
        let steps = walled_north(6, 2, 4);
        for start in [[0.5, 0.0, 0.5], [0.5, 0.0, 9.5], [12.5, 0.0, 4.5]] {
            let (end, turns, arrived) = walk(&steps, start, [6.5, 4.0, 7.5], 600);
            assert!(arrived && turns <= 2, "from {start:?}: at {end:?}, turned back {turns} times");
        }
        // And down it again, to someone at its foot.
        let (end, turns, arrived) = walk(&steps, [6.5, 4.0, 7.5], [6.5, 0.0, 0.5], 600);
        assert!(arrived && turns <= 1, "down: at {end:?}, turned back {turns} times");
    }

    #[test]
    fn climbs_a_ladder_on_a_wall_and_steps_off_at_the_top() {
        let mut drive = Drive { world: ground(), ..Drive::default() };
        for y in 0..4 {
            for z in -16..16 {
                drive.changed(0, [5, y, z], SOLID << 4 | 8);
            }
            drive.changed(0, [4, y, 0], CLIMB << 4);
        }
        let goal = [5.5, 4.0, 0.5];
        let mut at = [1.5, 0.0, 0.5];
        for tick in 1..300 {
            std::thread::sleep(std::time::Duration::from_millis(1));
            let mut input = vec![tick as f64, 1.0];
            input.extend([7.0, 0.0, at[0], at[1], at[2], 0.6, 1.95, 0.0, 1.0, goal[0], goal[1], goal[2]]);
            let mut o = [0.0; AI_OUT];
            assert_eq!(drive.tick(&input, &mut o), Some(AI_OUT));
            if flat(at, goal) < 0.4 && (at[1] - goal[1]).abs() < 0.1 {
                return;
            }
            if o[0] != FOLLOW {
                continue;
            }
            let on = (4.0..5.0).contains(&at[0]) && at[1] < 4.0 && (0.0..1.0).contains(&at[2]);
            let (dx, dz) = (o[1] - at[0], o[3] - at[2]);
            let far = dx.hypot(dz);
            let mut next = at;
            if far > 1e-3 {
                next[0] += dx / far * far.min(0.2);
                next[2] += dz / far * far.min(0.2);
            }
            // The wall stops it below its top; on the rungs, pushing into it or jumping takes it up.
            let into = next[0] + 0.3 > 5.0 && at[1] < 4.0;
            if into {
                next[0] = at[0];
            }
            if on && (into || o[4] > 0.0) {
                next[1] = (at[1] + 0.2).min(4.0);
            }
            if next[0] + 0.3 > 5.0 && next[1] >= 4.0 {
                next[1] = 4.0;
            }
            at = next;
        }
        panic!("never got up, at {at:?}");
    }

    #[test]
    fn refuses_nonsense() {
        let mut drive = Drive::default();
        let mut out = [0.0; AI_OUT];
        assert_eq!(drive.tick(&[1.0, 5.0], &mut out), None);
        let mut input = vec![1.0, 1.0];
        input.extend(row(1.0, f64::NAN, 0.0, [0.0; 3]));
        assert_eq!(drive.tick(&input, &mut out), None);
        assert!(!drive.section((0, 0, 0, 0), &[0; 3]));
    }
}
