//! A village that needs a house plans it here: where it goes, around the bell, and the order the blocks go up in,
//! floor first, then the walls course by course from the corner posts, the roof, and last the door, the bed and the
//! lamp. Java only walks the builder to each block in turn and puts it there when the wood for it has been cut.

/// Radius of the ground looked at, width and depth of the house, blocks from the bell it had best be.
pub const SITE_HEAD: usize = 4;
/// Per cell of the (2r+1)^2 ground around the bell, row by row in z then x: the top's height over the bell's,
/// and what is there (WATER, TAKEN, TREE).
pub const SITE_CELL: usize = 2;
/// Corner of the house from the bell (x, z), the height of its floor over the bell's, and how good the place is
/// (lower is better).
pub const SITE_OUT: usize = 4;
pub const WATER: u32 = 1;
pub const TAKEN: u32 = 2;
pub const TREE: u32 = 4;

/// Width, depth and how many blocks high the walls stand.
pub const PLAN_IN: usize = 3;
/// Per block: x, y, z from the corner (y 0 is the floor's own level) and its kind.
pub const PIECE: usize = 4;
pub const FLOOR: u32 = 1;
pub const POST: u32 = 2;
pub const WALL: u32 = 3;
pub const ROOF: u32 = 4;
pub const DOOR: u32 = 5;
pub const BED: u32 = 6;
pub const LAMP: u32 = 7;

/// Keep this far from the bell at least, and from the edge of what was looked at.
const NEAR: f32 = 6.0;

/// The best place for a house of the size asked for; None where there is none.
pub fn site(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let (head, cells) = input.split_at_checked(SITE_HEAD)?;
    let out = out.get_mut(..SITE_OUT)?;
    let (r, w, d, best_far) = (head[0] as i32, head[1] as i32, head[2] as i32, head[3]);
    let side = 2 * r + 1;
    if r < 4 || w < 3 || d < 3 || cells.len() != (side * side) as usize * SITE_CELL || !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let cell = |x: i32, z: i32| {
        let i = ((z + r) * side + (x + r)) as usize * SITE_CELL;
        (cells[i], cells[i + 1] as u32)
    };
    let mut best: Option<(f32, i32, i32, f32)> = None;
    // With a block of room all round, for the path and the roof's overhang.
    for x0 in -r + 1..=r - w - 1 {
        for z0 in -r + 1..=r - d - 1 {
            let (mut low, mut high, mut trees, mut bad) = (f32::MAX, f32::MIN, 0, false);
            for x in x0 - 1..=x0 + w {
                for z in z0 - 1..=z0 + d {
                    let (h, what) = cell(x, z);
                    let inside = x >= x0 && x < x0 + w && z >= z0 && z < z0 + d;
                    if what & (WATER | TAKEN) != 0 {
                        bad = true;
                    }
                    if what & TREE != 0 {
                        trees += 1;
                    }
                    if inside {
                        low = low.min(h);
                        high = high.max(h);
                    }
                }
            }
            let (cx, cz) = (x0 as f32 + w as f32 / 2.0, z0 as f32 + d as f32 / 2.0);
            let far = (cx * cx + cz * cz).sqrt();
            // Too steep to level, or right by the bell.
            if bad || high - low > 2.0 || far < NEAR {
                continue;
            }
            let score = (high - low) * 4.0 + trees as f32 * 1.5 + (far - best_far).abs() * 0.5;
            if best.map_or(true, |b| score < b.0) {
                best = Some((score, x0, z0, high));
            }
        }
    }
    let (score, x0, z0, floor) = best?;
    out.copy_from_slice(&[x0 as f32, z0 as f32, floor, score]);
    Some(SITE_OUT)
}

/// Every block of the house in the order it goes up; writes PIECE floats each and returns how many floats.
pub fn house(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let [w, d, high]: [f32; PLAN_IN] = input.get(..PLAN_IN)?.try_into().ok()?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let (w, d, high) = (w as i32, d as i32, high as i32);
    if !(3..=12).contains(&w) || !(3..=12).contains(&d) || !(2..=5).contains(&high) {
        return None;
    }
    let mut pieces: Vec<[i32; 4]> = Vec::new();
    // The floor, row by row from the front.
    for z in 0..d {
        for x in 0..w {
            pieces.push([x, -1, z, FLOOR as i32]);
        }
    }
    let door = (w / 2, 0);
    // A window in the middle of each side, at eye height, where it is long enough to have one.
    let window = |x: i32, z: i32, y: i32| {
        y == 1 && ((z == 0 || z == d - 1) && x == w / 2 && d > 2 && (z != 0) || (x == 0 || x == w - 1) && z == d / 2 && d >= 5)
    };
    for y in 0..high {
        // The posts at the corners first, then the wall between them, round the house.
        for (x, z) in [(0, 0), (w - 1, 0), (w - 1, d - 1), (0, d - 1)] {
            pieces.push([x, y, z, POST as i32]);
        }
        let mut ring = Vec::new();
        for x in 1..w - 1 {
            ring.push((x, 0));
        }
        for z in 1..d - 1 {
            ring.push((w - 1, z));
        }
        for x in (1..w - 1).rev() {
            ring.push((x, d - 1));
        }
        for z in (1..d - 1).rev() {
            ring.push((0, z));
        }
        for (x, z) in ring {
            let doorway = (x, z) == door && y < 2;
            if doorway || window(x, z, y) {
                continue;
            }
            pieces.push([x, y, z, WALL as i32]);
        }
    }
    // The roof over the walls, with a block of overhang all round, from the front.
    for z in -1..=d {
        for x in -1..=w {
            pieces.push([x, high, z, ROOF as i32]);
        }
    }
    pieces.push([door.0, 0, door.1, DOOR as i32]);
    // The bed along the back wall, its head at the wall; the lamp on the wall beside the door.
    pieces.push([1, 0, d - 2, BED as i32]);
    pieces.push([(door.0 + 1).min(w - 2), 1, 1, LAMP as i32]);
    let out = out.get_mut(..pieces.len() * PIECE)?;
    for (i, p) in pieces.iter().enumerate() {
        for k in 0..PIECE {
            out[i * PIECE + k] = p[k] as f32;
        }
    }
    Some(out.len())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn ground(r: i32, f: impl Fn(i32, i32) -> (f32, u32)) -> Vec<f32> {
        let mut v = Vec::new();
        for z in -r..=r {
            for x in -r..=r {
                let (h, what) = f(x, z);
                v.extend([h, what as f32]);
            }
        }
        v
    }

    #[test]
    fn a_house_goes_on_flat_dry_ground_away_from_the_bell() {
        let r = 16;
        // A river along x = 5, rough hills where x < -4.
        let cells = ground(r, |x, z| (if x < -4 { ((x * 7 + z * 3) % 5) as f32 } else { 0.0 }, if x == 5 { WATER } else if z.abs() < 2 && x.abs() < 2 { TAKEN } else { 0 }));
        let mut input = vec![r as f32, 5.0, 5.0, 11.0];
        input.extend(cells);
        let mut out = [0.0; SITE_OUT];
        assert_eq!(site(&input, &mut out), Some(SITE_OUT));
        let (x0, z0, floor) = (out[0] as i32, out[1] as i32, out[2]);
        assert!(!(x0 - 1..=x0 + 5).contains(&5), "in the river at {x0}");
        assert!(x0 >= -4 && floor == 0.0, "on the hill at {x0}");
        let (cx, cz) = (x0 as f32 + 2.5, z0 as f32 + 2.5);
        assert!((cx * cx + cz * cz).sqrt() >= NEAR);
    }

    #[test]
    fn nowhere_to_build_is_said_so() {
        let r = 8;
        let mut input = vec![r as f32, 5.0, 5.0, 6.0];
        input.extend(ground(r, |_, _| (0.0, WATER)));
        assert_eq!(site(&input, &mut [0.0; SITE_OUT]), None);
    }

    #[test]
    fn a_house_rises_from_the_floor_with_a_door_a_roof_a_bed_and_a_lamp() {
        let mut out = vec![0.0; 2000];
        let n = house(&[5.0, 5.0, 3.0], &mut out).unwrap() / PIECE;
        let pieces: Vec<[i32; 4]> = (0..n).map(|i| [0, 1, 2, 3].map(|k| out[i * PIECE + k] as i32)).collect();
        // Nothing is put up on what is not there yet: each block stands on the floor or on one put before it.
        let mut placed = std::collections::HashSet::new();
        for p in &pieces {
            let kind = p[3] as u32;
            if kind == WALL || kind == POST {
                // Over a door or a window a block rests on the ones beside it.
                let beside = [(1, 0), (-1, 0), (0, 1), (0, -1)].iter().any(|(dx, dz)| placed.contains(&(p[0] + dx, p[1], p[2] + dz)));
                assert!(p[1] == 0 || placed.contains(&(p[0], p[1] - 1, p[2])) || beside, "{p:?} floats");
            }
            placed.insert((p[0], p[1], p[2]));
        }
        let count = |k: u32| pieces.iter().filter(|p| p[3] as u32 == k).count();
        assert_eq!(count(FLOOR), 25);
        assert_eq!(count(ROOF), 49);
        assert_eq!((count(DOOR), count(BED), count(LAMP)), (1, 1, 1));
        // The doorway is open, two blocks high.
        assert!(!pieces.iter().any(|p| p[3] as u32 == WALL && (p[0], p[2]) == (2, 0) && p[1] < 2));
        assert!(pieces.iter().position(|p| p[3] as u32 == ROOF).unwrap() > pieces.iter().rposition(|p| p[3] as u32 == WALL).unwrap());
        assert_eq!(house(&[50.0, 5.0, 3.0], &mut out), None);
    }
}
