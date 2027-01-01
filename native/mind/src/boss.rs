//! The wither's decisions and flight, and the dragon's way round its ring of nodes. Each is the game's own, step by step
//! (WitherBoss, RangedAttackGoal, HurtByTargetGoal, EnderDragon.findPath); Java gathers, rolls the dice and carries out.

/// One question, its first number saying which; returns how many numbers of the answer were written.
pub fn ask(input: &[f64], out: &mut [f64]) -> Option<usize> {
    let (&op, f) = input.split_first()?;
    let answer = match op as u8 {
        TARGET => target(f.try_into().ok()?).to_vec(),
        RANGED => ranged(f.try_into().ok()?).to_vec(),
        HEAD => head(f.try_into().ok()?).to_vec(),
        FLIGHT => flight(f.try_into().ok()?).to_vec(),
        ROUTE => route(f)?,
        _ => return None,
    };
    out.get_mut(..answer.len())?.copy_from_slice(&answer);
    Some(answer.len())
}

const TARGET: u8 = 0;
const RANGED: u8 = 1;
const HEAD: u8 = 2;
const FLIGHT: u8 = 3;
const ROUTE: u8 = 4;

/// Whom to go after: [choice, struck back, times unseen]. Choice 0 keeps, 1 takes who hurt it, 2 the nearest, 3 nobody.
/// Being struck comes before the nearest and holds until that one is gone or 150 looks (300 ticks) without seeing it.
fn target([struck_back, unseen, fresh, valid, sees, nearest]: [f64; 6]) -> [f64; 3] {
    if struck_back == 0.0 && fresh != 0.0 {
        return [1.0, 1.0, 0.0];
    }
    let mut unseen = if sees != 0.0 { 0.0 } else { unseen + 1.0 };
    if valid != 0.0 && (struck_back == 0.0 || unseen <= 150.0) {
        return [0.0, struck_back, unseen];
    }
    unseen = 0.0;
    [if nearest != 0.0 { 2.0 } else { 3.0 }, 0.0, unseen]
}

/// One tick of the middle head's attack: [ticks seen, ticks to the next shot, stand, shoot]. Every 40 ticks, within 20.
fn ranged([dist_sqr, sees, seen, time]: [f64; 4]) -> [f64; 4] {
    let seen = if sees != 0.0 { seen + 1.0 } else { 0.0 };
    let stand = dist_sqr <= 400.0 && seen >= 5.0;
    let mut time = time - 1.0;
    let mut shoot = false;
    if time == 0.0 {
        if sees != 0.0 {
            shoot = true;
            time = 40.0;
        }
    } else if time < 0.0 {
        time = 40.0;
    }
    [seen, time, stand as u8 as f64, shoot as u8 as f64]
}

/// A side head whose turn has come: [next turn, idle turns, skull anywhere, shoot its target, drop it, pick one].
/// `wait` is 0..10 and `rest` 0..20, rolled by Java; `hard` is normal or hard difficulty.
fn head([tick, idle, hard, has, shootable, wait, rest]: [f64; 7]) -> [f64; 6] {
    let mut next = tick + 10.0 + wait;
    let mut idle = idle;
    let mut anywhere = false;
    if hard != 0.0 {
        anywhere = idle > 15.0;
        idle = if anywhere { 0.0 } else { idle + 1.0 };
    }
    let (has, shootable) = (has != 0.0, shootable != 0.0);
    if has && shootable {
        next = tick + 40.0 + rest;
        idle = 0.0;
    }
    let flag = |b: bool| b as u8 as f64;
    [next, idle, flag(anywhere), flag(has && shootable), flag(has && !shootable), flag(!has)]
}

/// The velocity of a wither with a target: up to 5 above it (level with it once powered) and to within 3 of it.
fn flight([vx, vy, vz, x, y, z, tx, ty, tz, powered]: [f64; 10]) -> [f64; 3] {
    let (mut vx, mut vy, mut vz) = (vx, vy * 0.6, vz);
    if y < ty || powered == 0.0 && y < ty + 5.0 {
        vy = vy.max(0.0);
        vy += 0.3 - vy * 0.6f32 as f64;
    }
    let (dx, dz) = (tx - x, tz - z);
    if dx * dx + dz * dz > 9.0 {
        let long = (dx * dx + dz * dz).sqrt();
        vx += dx / long * 0.3 - vx * 0.6;
        vz += dz / long * 0.3 - vz * 0.6;
    }
    [vx, vy, vz]
}

const NODES: usize = 24;

/// EnderDragon.findPath over its 24 nodes. Takes [start, finish, first usable node, 24 x (x, y, z), 24 x neighbour bits];
/// answers [how: 0 none, 1 reached, 2 as near as it got; then the nodes from the start on].
fn route(f: &[f64]) -> Option<Vec<f64>> {
    if f.len() != 3 + NODES * 4 {
        return None;
    }
    let (start, finish, first) = (f[0] as usize, f[1] as usize, f[2] as usize);
    if start >= NODES || finish >= NODES {
        return None;
    }
    let at: [[i32; 3]; NODES] = std::array::from_fn(|i| std::array::from_fn(|a| f[3 + i * 3 + a] as i32));
    let near: [u32; NODES] = std::array::from_fn(|i| f[3 + NODES * 3 + i] as u32);
    // As Node.distanceTo: in floats.
    let dist = |a: usize, b: usize| {
        let d: [f32; 3] = std::array::from_fn(|k| (at[b][k] - at[a][k]) as f32);
        (d[0] * d[0] + d[1] * d[1] + d[2] * d[2]).sqrt()
    };
    // As Node.equals: the same place.
    let same = |a: usize, b: usize| at[a] == at[b];
    let mut open = Heap::default();
    let mut g = [0.0f32; NODES];
    let mut from: [Option<usize>; NODES] = [None; NODES];
    let mut closed = [false; NODES];
    open.cost[start] = dist(start, finish);
    open.insert(start);
    let mut best = start;
    let mut end = None;
    while !open.nodes.is_empty() {
        let node = open.pop();
        if same(node, finish) {
            end = Some((1.0, finish));
            break;
        }
        if dist(node, finish) < dist(best, finish) {
            best = node;
        }
        closed[node] = true;
        let k = (0..NODES).find(|&l| l == node).unwrap_or(0);
        for next in first..NODES {
            if near[k] & 1 << next == 0 || closed[next] {
                continue;
            }
            let cost = g[node] + dist(node, next);
            let waiting = open.nodes.contains(&next);
            if !waiting || cost < g[next] {
                from[next] = Some(node);
                g[next] = cost;
                let total = cost + dist(next, finish);
                if waiting {
                    open.change(next, total);
                } else {
                    open.cost[next] = total;
                    open.insert(next);
                }
            }
        }
    }
    let Some((how, mut node)) = end.or((best != start).then_some((2.0, best))) else {
        return Some(vec![0.0]);
    };
    let mut way = vec![node as f64];
    while let Some(before) = from[node] {
        way.push(before as f64);
        node = before;
    }
    way.push(how);
    way.reverse();
    Some(way)
}

/// The game's BinaryHeap, so that equal costs come out in the same order.
#[derive(Default)]
struct Heap {
    nodes: Vec<usize>,
    cost: [f32; NODES],
}

impl Heap {
    fn insert(&mut self, node: usize) {
        self.nodes.push(node);
        self.up(self.nodes.len() - 1);
    }

    fn pop(&mut self) -> usize {
        let first = self.nodes.swap_remove(0);
        if !self.nodes.is_empty() {
            self.down(0);
        }
        first
    }

    fn change(&mut self, node: usize, cost: f32) {
        let was = std::mem::replace(&mut self.cost[node], cost);
        let Some(i) = self.nodes.iter().position(|&n| n == node) else { return };
        if cost < was {
            self.up(i);
        } else {
            self.down(i);
        }
    }

    fn up(&mut self, mut i: usize) {
        while i > 0 && self.cost[self.nodes[i]] < self.cost[self.nodes[(i - 1) / 2]] {
            self.nodes.swap(i, (i - 1) / 2);
            i = (i - 1) / 2;
        }
    }

    fn down(&mut self, mut i: usize) {
        loop {
            let (left, right) = (2 * i + 1, 2 * i + 2);
            if left >= self.nodes.len() {
                return;
            }
            let cost = |n: usize| self.nodes.get(n).map_or(f32::INFINITY, |&n| self.cost[n]);
            let low = if cost(left) < cost(right) { left } else { right };
            if !(cost(low) < cost(i)) {
                return;
            }
            self.nodes.swap(i, low);
            i = low;
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn shoots_every_forty_ticks_once_seen() {
        let (mut seen, mut time, mut shots) = (0.0, -1.0, Vec::new());
        for tick in 0..130 {
            let [s, t, _, shoot] = ranged([100.0, 1.0, seen, time]);
            (seen, time) = (s, t);
            if shoot != 0.0 {
                shots.push(tick);
            }
        }
        assert_eq!(shots, [40, 80, 120]);
    }

    #[test]
    fn routes_along_the_ring() {
        let mut f = vec![0.0, 2.0, 0.0];
        f.extend((0..NODES).flat_map(|i| [i as f64 * 10.0, 0.0, 0.0]));
        f.extend((0..NODES).map(|i| (1u32 << (i + 1) % NODES) as f64));
        assert_eq!(route(&f), Some(vec![1.0, 0.0, 1.0, 2.0]));
    }
}
