//! A* over a square of columns: which way the next steps go towards a place.

use std::cmp::Reverse;
use std::collections::BinaryHeap;

use crate::tuning::{CLIMBS, DROPS, HALF_WIDTH, LOOKS_AHEAD};

/// `floors` holds the standing height of each column of a `side` by `side` square, NaN where none can stand.
/// Returns the column to walk to next from `start` on the way to `goal`, or to the nearest place to it that
/// can be reached; None when already as near as it gets. `off` is where the walker stands from the middle of
/// `start`; if going straight from there would brush something, the answer is `start`: to its middle first.
pub fn step(floors: &[f32], side: usize, start: usize, goal: usize, off: [f32; 2]) -> Option<usize> {
    if side == 0 || floors.len() != side * side || start >= floors.len() || goal >= floors.len() {
        return None;
    }
    // Ten a straight step and fourteen a slanted one.
    let far = |a: usize| {
        let (x, z) = ((a % side).abs_diff(goal % side), (a / side).abs_diff(goal / side));
        (10 * x.max(z) + 4 * x.min(z)) as u32
    };
    let walks = |from: usize, x: isize, z: isize| {
        let (x, z) = ((from % side) as isize + x, (from / side) as isize + z);
        let inside = x >= 0 && z >= 0 && x < side as isize && z < side as isize;
        let to = inside.then(|| z as usize * side + x as usize)?;
        let rise = floors[to] - floors[from];
        (-DROPS..=CLIMBS).contains(&rise).then_some(to)
    };
    let mut cost = vec![u32::MAX; floors.len()];
    let mut came = vec![start; floors.len()];
    let mut open = BinaryHeap::from([Reverse((far(start), 0, start))]);
    let mut nearest = start;
    cost[start] = 0;
    while let Some(Reverse((_, paid, at))) = open.pop() {
        if paid > cost[at] {
            continue;
        }
        if far(at) < far(nearest) {
            nearest = at;
        }
        if at == goal {
            break;
        }
        for (x, z) in [(1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)] {
            // No cutting of corners.
            let slanted = x != 0 && z != 0;
            if slanted && (walks(at, x, 0).is_none() || walks(at, 0, z).is_none()) {
                continue;
            }
            let Some(to) = walks(at, x, z) else { continue };
            let next = paid + if slanted { 14 } else { 10 };
            if next < cost[to] {
                cost[to] = next;
                came[to] = at;
                open.push(Reverse((next + far(to), next, to)));
            }
        }
    }
    if nearest == start {
        return None;
    }
    let mut way = vec![nearest];
    while came[*way.last()?] != start {
        way.push(came[*way.last()?]);
    }
    // Only as far as the way runs straight and level: past a turn it would cut the corner, and it only jumps
    // at a step it is heading for.
    let mut at = way.len() - 1;
    let straight = way[at] as isize - start as isize;
    for _ in 1..LOOKS_AHEAD {
        let level = |c: usize| floors[c] == floors[start];
        if at == 0 || way[at - 1] as isize - way[at] as isize != straight || !level(way[at]) || !level(way[at - 1]) {
            break;
        }
        at -= 1;
    }
    let to = way[at];
    Some(if clear(floors, side, start, to, off) { to } else { start })
}

/// Whether a body keeps to ground it can walk on all the way from `off` in `start` to the middle of `to`.
fn clear(floors: &[f32], side: usize, start: usize, to: usize, off: [f32; 2]) -> bool {
    let (sx, sz) = ((start % side) as f32, (start / side) as f32);
    let (dx, dz) = ((to % side) as f32 - sx, (to / side) as f32 - sz);
    (0..=16).all(|i| {
        let t = i as f32 / 16.0;
        let (x, z) = (sx + off[0] * (1.0 - t) + dx * t, sz + off[1] * (1.0 - t) + dz * t);
        [[-1.0, -1.0], [-1.0, 1.0], [1.0, -1.0], [1.0, 1.0]].iter().all(|c| {
            let (x, z) = ((x + c[0] * HALF_WIDTH).round(), (z + c[1] * HALF_WIDTH).round());
            x >= 0.0
                && z >= 0.0
                && (x as usize) < side
                && (z as usize) < side
                && (-DROPS..=CLIMBS).contains(&(floors[z as usize * side + x as usize] - floors[start]))
        })
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn it_goes_round_a_wall_and_never_up_one() {
        let mut floors = [0.0; 25];
        // A wall down the middle column, open in the last row.
        for row in 0..4 {
            floors[row * 5 + 2] = 3.0;
        }
        let mut at = 0;
        for _ in 0..10 {
            let Some(next) = step(&floors, 5, at, 4, [0.0; 2]) else { break };
            assert!(floors[next] == 0.0);
            at = next;
        }
        assert_eq!(at, 4);
        floors[22] = f32::NAN;
        assert!(step(&floors, 5, 0, 4, [0.0; 2]).is_some_and(|c| c % 5 < 2));
        assert_eq!(step(&floors, 5, 3, 3, [0.0; 2]), None);
        assert_eq!(step(&floors, 5, 30, 3, [0.0; 2]), None);
        // Level ground is taken two at a time, a step up is headed for on its own.
        assert_eq!(step(&[0.0; 25], 5, 0, 4, [0.0; 2]), Some(2));
        let mut stair = [0.0; 25];
        stair[1] = 1.0;
        stair[2] = 1.0;
        assert_eq!(step(&stair, 5, 0, 2, [0.0; 2]), Some(1));
        // Off the middle and beside something in the way, it goes to the middle before it turns past it.
        let mut fire = [0.0; 25];
        fire[1] = f32::NAN;
        assert_eq!(step(&fire, 5, 0, 10, [0.0; 2]), Some(10));
        assert_eq!(step(&fire, 5, 0, 10, [0.4, 0.0]), Some(0));
    }
}
