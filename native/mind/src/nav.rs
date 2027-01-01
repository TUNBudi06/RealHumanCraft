//! Ways through blocks: what Java told of each chunk section, one byte a block, and A* over it.

use std::cmp::Reverse;
use std::collections::{BinaryHeap, HashMap};
use std::hash::{BuildHasherDefault, Hasher};
use std::sync::Arc;

/// Kinds, in the upper half of a class byte; the lower half is the collision height in eighths.
pub const PASS: u8 = 0;
pub const SOLID: u8 = 1;
/// Fences, walls and shut gates: one and a half high, never jumped.
pub const TALL: u8 = 2;
/// A wooden door that is shut, and one only a key or redstone opens.
pub const DOOR: u8 = 3;
pub const LOCKED: u8 = 4;
/// Open doors, gates and trapdoors.
pub const OPEN: u8 = 5;
pub const CLIMB: u8 = 6;
pub const WATER: u8 = 7;
pub const LAVA: u8 = 8;
/// Fire, magma, cactus, berries, campfires, powder snow.
pub const HURT: u8 = 9;
pub const STAIR: u8 = 10;
/// Nothing was told of it.
pub const UNKNOWN: u8 = 15;
/// A full block like any other, marked for the animals that would rather stand on it.
pub const GRASS: u8 = SOLID << 4 | 9;

pub const SECTION: usize = 4096;
/// More than Java ever keeps, so that a mistake there cannot eat all memory.
const MOST_SECTIONS: usize = 8192;

/// Highest step without a jump, highest jump.
pub const STEP: f64 = 0.6;
pub const JUMP: f64 = 1.25;

/// Level and section position.
pub type Key = (i32, i32, i32, i32);
type Sections = HashMap<Key, Arc<[u8; SECTION]>, Quick>;
type Quick = BuildHasherDefault<Mix>;

/// A search asks for blocks and places by the million; the standard hash, made to withstand attackers, is slow for it.
#[derive(Default)]
pub struct Mix(u64);

impl Hasher for Mix {
    fn finish(&self) -> u64 {
        self.0
    }
    fn write(&mut self, bytes: &[u8]) {
        for &b in bytes {
            self.write_u32(u32::from(b));
        }
    }
    fn write_u32(&mut self, v: u32) {
        self.0 = (self.0.rotate_left(5) ^ u64::from(v)).wrapping_mul(0x517c_c1b7_2722_0a95);
    }
    fn write_i32(&mut self, v: i32) {
        self.write_u32(v as u32);
    }
}
pub type Cell = [i32; 3];

fn place(level: i32, at: Cell) -> (Key, usize) {
    let [x, y, z] = at;
    ((level, x >> 4, y >> 4, z >> 4), ((y & 15) << 8 | (z & 15) << 4 | (x & 15)) as usize)
}

/// Cheap to copy: a search keeps the picture it began with.
#[derive(Clone, Default)]
pub struct World(Arc<Sections>);

impl World {
    pub fn put(&mut self, key: Key, blocks: &[u8]) -> bool {
        let Ok(blocks) = <[u8; SECTION]>::try_from(blocks) else { return false };
        if self.0.len() >= MOST_SECTIONS && !self.0.contains_key(&key) {
            return false;
        }
        Arc::make_mut(&mut self.0).insert(key, Arc::new(blocks));
        true
    }

    pub fn forget(&mut self, key: Key) {
        if self.0.contains_key(&key) {
            Arc::make_mut(&mut self.0).remove(&key);
        }
    }

    pub fn clear(&mut self) {
        self.0 = Arc::default();
    }

    /// Whether this changed anything; a section never sent stays unknown.
    pub fn set(&mut self, level: i32, at: Cell, class: u8) -> bool {
        let (key, i) = place(level, at);
        if self.0.get(&key).is_none_or(|s| s[i] == class) {
            return false;
        }
        if let Some(section) = Arc::make_mut(&mut self.0).get_mut(&key) {
            Arc::make_mut(section)[i] = class;
        }
        true
    }

    fn section(&self, key: Key) -> Option<&[u8; SECTION]> {
        self.0.get(&key).map(|s| &**s)
    }

    pub fn get(&self, level: i32, at: Cell) -> u8 {
        let (key, i) = place(level, at);
        self.0.get(&key).map_or(UNKNOWN << 4, |s| s[i])
    }
}

/// What a walker can do.
#[derive(Clone, Copy)]
pub struct Walker {
    pub level: i32,
    pub height: f64,
    pub safe_fall: i32,
    pub swims: bool,
    pub breaks: bool,
    /// Also goes at a door only a key or redstone opens, as one that knows who is behind it.
    pub bashes: bool,
    /// Blocks its body covers each way; a cell is then the low corner of that square.
    pub wide: i32,
    /// Goes up and down walls.
    pub climbs: bool,
    /// Water hurts it, however shallow.
    pub dry: bool,
    /// Goes through any free air, in every direction.
    pub flies: bool,
    /// Swims through water in every direction, and walks on land.
    pub dives: bool,
    /// Walks on lava as on a floor.
    pub lava: bool,
    /// Goes through water only.
    pub water: bool,
}

#[derive(Clone, Copy, PartialEq, Debug)]
pub struct Node {
    pub cell: Cell,
    /// The height the feet stand at.
    pub floor: f64,
}

#[derive(Default)]
pub struct Found {
    /// From the first step to the last; empty when no nearer place than the start can be reached.
    pub way: Vec<Node>,
    pub reached: bool,
    /// It looked into sections that were not sent.
    pub blind: bool,
    pub looked: u32,
}

pub struct Ground<'a> {
    world: &'a World,
    who: Walker,
    pub blind: std::cell::Cell<bool>,
    /// The section looked at last: most looks fall into the same one.
    last: std::cell::Cell<Option<(Key, &'a [u8; SECTION])>>,
}

fn kind(class: u8) -> u8 {
    class >> 4
}

fn top(class: u8) -> f64 {
    f64::from((class & 15).min(8)) / 8.0
}

fn up([x, y, z]: Cell, by: i32) -> Cell {
    [x, y + by, z]
}

impl<'a> Ground<'a> {
    pub fn new(world: &'a World, who: Walker) -> Self {
        Ground { world, who, blind: false.into(), last: None.into() }
    }

    pub fn class(&self, at: Cell) -> u8 {
        let (key, i) = place(self.who.level, at);
        let section = match self.last.get() {
            Some((k, section)) if k == key => Some(section),
            _ => self.world.section(key).inspect(|section| self.last.set(Some((key, section)))),
        };
        let class = section.map_or(UNKNOWN << 4, |s| s[i]);
        if kind(class) == UNKNOWN {
            self.blind.set(true);
        }
        if self.who.dry && kind(class) == WATER {
            return HURT << 4;
        }
        if self.who.lava && kind(class) == LAVA {
            return SOLID << 4 | 8;
        }
        class
    }

    fn free(&self, at: Cell) -> bool {
        match kind(self.class(at)) {
            PASS | OPEN | CLIMB | WATER => true,
            DOOR => self.who.breaks,
            LOCKED => self.who.bashes,
            _ => false,
        }
    }

    /// Whether the body's columns are free from the cell holding `from` up to the one holding `to`.
    fn clear(&self, at: Cell, from: i32, to: f64) -> bool {
        self.columns(at).all(|[x, _, z]| (from..=(to - 0.001).floor() as i32).all(|y| self.free([x, y, z])))
    }

    fn columns(&self, [x, y, z]: Cell) -> impl Iterator<Item = Cell> {
        let n = self.who.wide;
        (0..n * n).map(move |i| [x + i % n, y, z + i / n])
    }

    /// A full block right beside, to hold on to.
    fn wall(&self, at: Cell) -> bool {
        let n = self.who.wide;
        (0..n).any(|i| {
            [[-1, i], [n, i], [i, -1], [i, n]].iter().any(|[x, z]| {
                let class = self.class([at[0] + x, at[1], at[2] + z]);
                matches!(kind(class), SOLID | STAIR) && top(class) > 0.5
            })
        })
    }

    pub fn deep(&self, at: Cell) -> bool {
        kind(self.class(at)) == WATER && kind(self.class(up(at, 1))) == WATER
    }

    /// Whether who lets go here comes down on something that does not hurt, not into lava or out of the world.
    fn grounded(&self, at: Cell) -> bool {
        (1..24).map(|d| kind(self.class(up(at, -d)))).find(|&k| k != PASS && k != OPEN).is_some_and(|k| !matches!(k, LAVA | HURT | UNKNOWN))
    }

    /// Where the feet stand when they are in this cell, if they can be there at all.
    pub fn floor(&self, at: Cell) -> Option<f64> {
        if self.who.flies {
            return self.open(at, |k| matches!(k, PASS | OPEN | CLIMB)).then_some(f64::from(at[1]));
        }
        if self.who.dives && self.open(at, |k| k == WATER) {
            return Some(f64::from(at[1]));
        }
        if self.who.water {
            return None;
        }
        self.footing(at).or_else(|| {
            let hangs = self.who.climbs && self.wall(at) && self.columns(at).all(|c| self.grounded(c));
            let y = f64::from(at[1]);
            (hangs && self.clear(at, at[1], y + self.who.height)).then_some(y)
        })
    }

    /// Whether the feet are in a cell of such a kind and nothing is in the way of the body above.
    fn open(&self, at: Cell, feet: impl Fn(u8) -> bool) -> bool {
        let head = (f64::from(at[1]) + self.who.height - 0.001).floor() as i32;
        self.columns(at).all(|[x, _, z]| feet(kind(self.class([x, at[1], z]))) && (at[1]..=head).all(|y| self.free([x, y, z])))
    }

    /// The steps of who flies or swims: to the sides, slanting only between two that are free, and straight up and down.
    fn through(&self, from: Node, fits: impl Fn(Cell) -> bool, out: &mut Vec<(Node, u32)>) {
        let [x, y, z] = from.cell;
        for (dx, dy, dz) in [(1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, 1, 0), (0, -1, 0), (1, 0, 1), (1, 0, -1), (-1, 0, 1), (-1, 0, -1)] {
            if dx != 0 && dz != 0 && !(fits([x + dx, y, z]) && fits([x, y, z + dz])) {
                continue;
            }
            let cell = [x + dx, y + dy, z + dz];
            if fits(cell) && out.iter().all(|(n, _)| n.cell != cell) {
                out.push((Node { cell, floor: f64::from(cell[1]) }, if dx != 0 && dz != 0 { 14 } else { 10 }));
            }
        }
    }

    fn footing(&self, at: Cell) -> Option<f64> {
        if self.who.wide == 1 {
            return self.stand(at);
        }
        // Something under any part of it holds a wide body; the rest may hang over.
        let floor = self.columns(at).filter_map(|c| self.stand(c)).fold(None, |a: Option<f64>, f| Some(a.map_or(f, |a| a.max(f))))?;
        self.clear(at, floor.floor() as i32, floor + self.who.height).then_some(floor)
    }

    /// The same for one column alone.
    pub fn stand(&self, at: Cell) -> Option<f64> {
        let here = self.class(at);
        let y = f64::from(at[1]);
        let (floor, from) = if matches!(kind(here), SOLID | STAIR) && top(here) <= 0.5 {
            // A slab, snow or a carpet: stood on, inside its own cell.
            (y + top(here), at[1] + 1)
        } else if self.free(at) {
            let under = self.class(up(at, -1));
            match kind(under) {
                SOLID | STAIR if top(under) > 0.5 => (y - 1.0 + top(under), at[1]),
                _ if kind(here) == CLIMB || kind(under) == CLIMB => (y, at[1]),
                _ if kind(here) == WATER && self.who.swims => (y, at[1]),
                _ => return None,
            }
        } else {
            return None;
        };
        (from..=(floor + self.who.height - 0.001).floor() as i32).all(|y| self.free([at[0], y, at[2]])).then_some(floor)
    }

    /// Something that hurts right beside, which a body that is pushed or cuts it close would touch.
    fn beside_danger(&self, at: Cell) -> bool {
        self.columns(at).any(|c| {
            [[1, 0], [-1, 0], [0, 1], [0, -1]].iter().any(|[x, z]| {
                let side = [c[0] + x, c[1], c[2] + z];
                matches!(kind(self.class(side)), LAVA | HURT) || kind(self.class(up(side, -1))) == LAVA
            })
        })
    }

    /// The place reached by one step from `from` into the column at `x`, `z`.
    fn into(&self, from: Node, x: i32, z: i32) -> Option<Node> {
        let y = from.cell[1];
        for dy in (-self.who.safe_fall..=1).rev() {
            let cell = [x, y + dy, z];
            // Nobody walks sideways into thin air, climbers neither: they hang only on the way up and down.
            // A diver also goes into water, however far below the bank its floor is.
            let stand = if self.who.dives && kind(self.class(from.cell)) != WATER { self.floor(cell) } else { self.footing(cell) };
            let Some(floor) = stand else { continue };
            let rise = floor - from.floor;
            if rise > JUMP || rise < -f64::from(self.who.safe_fall) {
                continue;
            }
            // Room to jump up from here, or to walk out over the edge before falling.
            let fits = if rise > STEP {
                self.clear(from.cell, y + 1, floor + self.who.height)
            } else {
                rise >= -STEP || self.clear([x, y, z], cell[1] + 1, from.floor + self.who.height)
            };
            if fits {
                return Some(Node { cell, floor });
            }
        }
        None
    }

    /// Every step from a node, with what it costs; ten is a straight step over plain ground.
    fn steps(&self, from: Node, wet: bool, out: &mut Vec<(Node, u32)>) {
        out.clear();
        let [x, y, z] = from.cell;
        if self.who.flies {
            self.through(from, |c| self.floor(c).is_some(), out);
            self.keep_off(out);
            return;
        }
        if self.who.water {
            self.through(from, |c| self.open(c, |k| k == WATER), out);
            self.keep_off(out);
            return;
        }
        if self.who.dives && kind(self.class(from.cell)) == WATER {
            self.through(from, |c| self.open(c, |k| k == WATER), out);
        }
        for (dx, dz) in [(1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)] {
            let slanted = dx != 0 && dz != 0;
            let level = |n: &Node| (n.floor - from.floor).abs() <= STEP;
            // No cutting of corners, and no slanting over an edge.
            if slanted && ![(x + dx, z), (x, z + dz)].iter().all(|&(x, z)| self.into(from, x, z).is_some_and(|n| level(&n))) {
                continue;
            }
            let Some(to) = self.into(from, x + dx, z + dz) else { continue };
            if slanted && !level(&to) {
                continue;
            }
            let rise = to.floor - from.floor;
            let mut cost = if slanted { 14 } else { 10 };
            if rise > STEP && kind(self.class(up(to.cell, -1))) != STAIR {
                cost += 10;
            }
            if rise < -STEP {
                cost += (-rise * 6.0) as u32;
            }
            out.push((to, cost));
        }
        if kind(self.class(from.cell)) == CLIMB || kind(self.class(from.cell)) == WATER || self.who.climbs && self.wall(from.cell) {
            for dy in [1, -1] {
                let cell = [x, y + dy, z];
                if let Some(floor) = self.floor(cell) {
                    out.push((Node { cell, floor }, 14));
                }
            }
        }
        // Who cannot swim goes into deep water only to get out of it.
        out.retain(|(to, _)| self.who.swims || self.who.dives || wet || !self.deep(to.cell));
        for (to, cost) in out.iter_mut() {
            let here = kind(self.class(to.cell));
            if here == WATER && !self.who.dives {
                *cost += if self.deep(to.cell) { 30 } else { 10 };
            }
            if here == DOOR || kind(self.class(up(to.cell, 1))) == DOOR {
                *cost += 80;
            }
            // Iron takes so long to beat down that any other way round is better.
            if here == LOCKED || kind(self.class(up(to.cell, 1))) == LOCKED {
                *cost += 300;
            }
            // Hanging on a wall is slower going than walking.
            if self.who.climbs && !matches!(kind(self.class(up(to.cell, -1))), SOLID | STAIR | TALL) {
                *cost += 10;
            }
        }
        self.keep_off(out);
    }

    fn keep_off(&self, out: &mut [(Node, u32)]) {
        for (to, cost) in out {
            if self.beside_danger(to.cell) {
                *cost += 30;
            }
        }
    }
}

fn guess(a: Cell, goal: Cell) -> u32 {
    let (x, y, z) = (a[0].abs_diff(goal[0]), a[1].abs_diff(goal[1]), a[2].abs_diff(goal[2]));
    10 * x.max(z) + 4 * x.min(z) + 10 * y
}

/// A* from `start` to `goal`, looking at no more than `limit` places. When the goal is out of reach, the way goes to
/// the nearest place to it that was found.
pub fn find(world: &World, who: Walker, start: Cell, goal: Cell, limit: u32) -> Found {
    let ground = Ground::new(world, who);
    let wet = ground.deep(start);
    let first = Node { cell: start, floor: ground.floor(start).unwrap_or(f64::from(start[1])) };
    // Every node seen: the place, the paid cost and whom it came from.
    let mut nodes = vec![(first, 0u32, 0usize)];
    let mut seen = HashMap::<Cell, usize, Quick>::default();
    seen.insert(start, 0);
    let mut open = BinaryHeap::from([Reverse((guess(start, goal), guess(start, goal), 0usize, 0u32))]);
    let (mut nearest, mut best, mut reached, mut looked) = (0, guess(start, goal), false, 0);
    let mut around = Vec::with_capacity(12);
    while let Some(Reverse((_, left, at, paid))) = open.pop() {
        let (node, cost, _) = nodes[at];
        if paid > cost {
            continue;
        }
        if left < best {
            (nearest, best) = (at, left);
        }
        if (0..who.wide).contains(&(goal[0] - node.cell[0])) && (0..who.wide).contains(&(goal[2] - node.cell[2])) && node.cell[1].abs_diff(goal[1]) <= 1 {
            (nearest, reached) = (at, true);
            break;
        }
        looked += 1;
        if looked >= limit {
            break;
        }
        ground.steps(node, wet, &mut around);
        for &(to, step) in &around {
            let next = paid + step;
            let i = *seen.entry(to.cell).or_insert(nodes.len());
            if i == nodes.len() {
                nodes.push((to, u32::MAX, 0));
            }
            if next < nodes[i].1 {
                nodes[i] = (to, next, at);
                let left = guess(to.cell, goal);
                open.push(Reverse((next + left, left, i, next)));
            }
        }
    }
    let mut way = Vec::new();
    let mut at = nearest;
    while at != 0 {
        way.push(nodes[at].0);
        at = nodes[at].2;
    }
    way.reverse();
    Found { way, reached, blind: ground.blind.get(), looked }
}

#[cfg(test)]
pub(crate) mod tests {
    use super::*;

    const STONE: u8 = SOLID << 4 | 8;

    /// A floor of stone at y -1 and air above, 32 by 32 from -16.
    pub(crate) fn flat() -> World {
        let mut world = World::default();
        for x in -1..1 {
            for z in -1..1 {
                assert!(world.put((0, x, -1, z), &[STONE; SECTION]));
                assert!(world.put((0, x, 0, z), &[0; SECTION]));
            }
        }
        world
    }

    fn walker() -> Walker {
        Walker { level: 0, height: 1.95, safe_fall: 3, swims: false, breaks: false, bashes: false, wide: 1, climbs: false, dry: false, flies: false, dives: false, lava: false, water: false }
    }

    fn line(world: &mut World, x: i32, y: i32, z: std::ops::RangeInclusive<i32>, class: u8) {
        for z in z {
            world.set(0, [x, y, z], class);
        }
    }

    fn go(world: &World, who: Walker) -> Found {
        find(world, who, [0, 0, 0], [8, 0, 0], 2000)
    }

    #[test]
    fn fliers_go_through_a_gap_and_round_a_wall_in_the_air() {
        let mut world = flat();
        assert!(world.put((0, 0, 1, 0), &[0; SECTION]));
        let flyer = Walker { flies: true, height: 0.9, ..walker() };
        let wall = |world: &mut World| (0..16).for_each(|y| line(world, 4, y, -16..=15, STONE));
        wall(&mut world);
        assert!(!find(&world, flyer, [0, 3, 0], [8, 3, 0], 1500).reached);
        world.set(0, [4, 6, 2], 0);
        let found = find(&world, flyer, [0, 3, 0], [8, 3, 0], 1500);
        assert!(found.reached && found.way.iter().any(|n| n.cell == [4, 6, 2]), "{:?}", found.way);
        // A body two wide does not fit that hole.
        assert!(!find(&world, Walker { wide: 2, ..flyer }, [0, 3, 0], [8, 3, 0], 1500).reached);
        for y in 0..16 {
            line(&mut world, 4, y, 5..=15, 0);
        }
        assert!(find(&world, Walker { wide: 2, ..flyer }, [0, 3, 0], [8, 3, 0], 3000).reached);
    }

    #[test]
    fn swimmers_keep_to_water_and_come_out_onto_land() {
        let mut world = flat();
        for x in -2..=3 {
            for y in -4..0 {
                line(&mut world, x, y, -3..=3, WATER << 4);
            }
        }
        assert!(world.put((0, 0, -1, 0), &{
            let mut s = [STONE; SECTION];
            for x in 0..4 {
                for y in 12..16 {
                    for z in 0..4 {
                        s[y << 8 | z << 4 | x] = WATER << 4;
                    }
                }
            }
            s
        }));
        let diver = Walker { dives: true, swims: true, ..walker() };
        // Up from the bottom of the pool and onto the bank.
        let found = find(&world, diver, [1, -4, 1], [8, 0, 1], 1500);
        assert!(found.reached, "{:?}", found.way);
    }

    #[test]
    fn walks_straight_and_around_what_hurts_or_is_tall() {
        let mut world = flat();
        assert!(go(&world, walker()).reached);
        // Lava is a floor to who walks on it, and to nobody else.
        let mut pool = flat();
        line(&mut pool, 0, 0, 0..=0, LAVA << 4);
        let at = |lava| Ground::new(&pool, Walker { lava, ..walker() }).class([0, 0, 0]) >> 4;
        assert_eq!((at(true), at(false)), (SOLID, LAVA));
        for class in [TALL << 4 | 12, LAVA << 4, HURT << 4, LOCKED << 4 | 8] {
            line(&mut world, 4, 0, -5..=2, class);
            let found = go(&world, walker());
            assert!(found.reached && found.way.iter().all(|n| n.cell[0] != 4 || n.cell[2] > 2), "{class}: {:?}", found.way);
        }
    }

    #[test]
    fn a_wooden_door_stops_those_who_cannot_break_it() {
        let mut world = flat();
        line(&mut world, 4, 0, -16..=15, DOOR << 4);
        line(&mut world, 4, 1, -16..=15, DOOR << 4);
        let shut = go(&world, walker());
        assert!(!shut.reached && shut.way.last().is_some_and(|n| n.cell[0] == 3), "{:?}", shut.way);
        assert!(go(&world, Walker { breaks: true, ..walker() }).reached);
        // Iron only gives way to who bashes, and only when there is no other way round.
        line(&mut world, 4, 0, -16..=15, LOCKED << 4 | 8);
        line(&mut world, 4, 1, -16..=15, LOCKED << 4 | 8);
        assert!(!go(&world, Walker { breaks: true, ..walker() }).reached);
        assert!(go(&world, Walker { breaks: true, bashes: true, ..walker() }).reached);
        world.set(0, [4, 0, 3], 0);
        world.set(0, [4, 1, 3], 0);
        let round = go(&world, Walker { breaks: true, bashes: true, ..walker() });
        assert!(round.reached && round.way.iter().all(|n| n.cell[0] != 4 || n.cell[2] == 3), "{:?}", round.way);
    }

    #[test]
    fn jumps_one_block_but_not_two_and_stops_at_a_cliff() {
        let mut world = flat();
        line(&mut world, 4, 0, -16..=15, STONE);
        assert!(go(&world, walker()).reached);
        line(&mut world, 4, 1, -16..=15, STONE);
        assert!(!go(&world, walker()).reached);
        // Nothing to stand on for four blocks down.
        let mut world = flat();
        for x in 3..=5 {
            for y in -4..0 {
                line(&mut world, x, y, -16..=15, 0);
            }
        }
        let found = go(&world, walker());
        assert!(!found.reached && found.way.last().is_some_and(|n| n.cell[0] == 2), "{:?}", found.way);
    }

    #[test]
    fn deep_water_is_for_swimmers() {
        let mut world = flat();
        for x in 3..=5 {
            for (y, z) in [(-1, -16..=15), (0, -16..=15)] {
                line(&mut world, x, y, z, WATER << 4);
            }
        }
        assert!(!go(&world, walker()).reached);
        assert!(go(&world, Walker { swims: true, ..walker() }).reached);
    }

    #[test]
    fn slabs_are_stood_on_and_the_unsent_is_shut() {
        let mut world = flat();
        world.set(0, [2, 0, 0], SOLID << 4 | 4);
        let found = go(&world, walker());
        assert!(found.way.iter().any(|n| n.floor == 0.5), "{:?}", found.way);
        let far = find(&world, walker(), [0, 0, 0], [40, 0, 0], 4000);
        assert!(!far.reached && far.blind);
    }

    #[test]
    fn a_search_gives_up_at_its_limit() {
        let found = find(&flat(), walker(), [0, 0, 0], [15, 0, 15], 5);
        assert!(!found.reached && found.looked == 5 && !found.way.is_empty());
    }

    #[test]
    fn a_wide_body_wants_a_wide_gap_and_a_climber_goes_over_a_wall() {
        let spider = Walker { wide: 2, height: 0.9, ..walker() };
        for (gap, wide_fits) in [(1, false), (2, true)] {
            let mut world = flat();
            line(&mut world, 4, 0, -16..=15, STONE);
            line(&mut world, 4, 1, -16..=15, STONE);
            line(&mut world, 4, 0, 0..=gap - 1, 0);
            line(&mut world, 4, 1, 0..=gap - 1, 0);
            assert_eq!(go(&world, spider).reached, wide_fits, "gap {gap}");
            assert!(go(&world, walker()).reached);
        }
        let mut world = flat();
        for y in 0..3 {
            line(&mut world, 4, y, -16..=15, STONE);
        }
        for wide in [1, 2] {
            let climber = Walker { wide, climbs: true, height: 0.9, ..walker() };
            let found = go(&world, climber);
            assert!(found.reached && found.way.iter().any(|n| n.floor == 3.0), "{wide}: {:?}", found.way);
        }
    }
}
