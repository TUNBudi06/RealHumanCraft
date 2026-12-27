//! The open end: skin, fat, muscle, vessels and bone, each torn at a height of its own.

use crate::field::{Cell, Field, Look, Mesh};
use crate::noise::{range, Noise};
use crate::tuning::*;
use crate::{Edge, Order};
use std::f32::consts::TAU;

pub(crate) fn build(o: &Order, mesh: &mut Mesh) -> [Edge; 2] {
    let skin = if o.bony { snapped(o) } else { flesh(o) };
    skin.show(mesh, o.site.stands.then_some(NECK));
    if !o.bony && o.gore > 0 {
        for (n, bone) in o.site.bones.iter().enumerate() {
            broken_bone(o, n, *bone, mesh);
        }
        vessel(o, 0, o.site.artery, VESSEL_CELL, Look::Artery, mesh);
        vessel(o, 1, o.site.vein, VESSEL_CELL, Look::Vein, mesh);
        if let Some(pipe) = o.site.pipe {
            vessel(o, 2, pipe, PIPE.0 * 2.0 / 3.0, Look::Sinew, mesh);
        }
        if o.site.bowels {
            bowels(o, BOWELS, mesh);
        }
        if o.site.stands && o.rough >= SPINE_FROM {
            spine(o, mesh);
        }
        if o.gore > 1 {
            strands(o, mesh);
            flaps(o, &skin, mesh);
        }
    }
    let high = o.around().map(|(i, j)| skin.get(i as i32, j as i32).map_or(0.0, |c| c.high)).collect();
    let worn = cloth(o);
    [Edge { wet: wet(o, 20), high }, Edge { wet: wet(o, 21), high: worn }]
}

fn within(range: (f32, f32), t: f32) -> f32 {
    range.0 + (range.1 - range.0) * t
}

/// Skin tears along a wavy line; every column adds a little of its own.
fn skin(o: &Order, i: usize, j: usize) -> f32 {
    let noise = o.noise.fork(2);
    let wave = noise.smooth(i as f32 * o.cell.0 * 0.9, j as f32 * o.cell.1 * 0.9);
    within(range(SKIN, o.rough), 0.72 * wave + 0.28 * noise.at(i as i32, j as i32))
}

fn flesh(o: &Order) -> Field {
    let thick = o.nx.min(o.nz) >= ROOM_FOR_FAT;
    let bundles: Vec<(f32, f32)> = o
        .site
        .muscles
        .iter()
        .enumerate()
        .map(|(n, m)| {
            let shift = |k: u32| (o.noise.fork(30 + k).at(n as i32, 0) - 0.5) * 0.5;
            (m.0 * o.wide + shift(0), m.1 * o.deep + shift(1))
        })
        .collect();
    Field::new((0.0, 0.0), o.cell, o.nx, o.nz, |i, j| {
        let ring = i.min(j).min(o.nx - 1 - i).min(o.nz - 1 - j);
        if ring == 0 {
            let side = if o.site.stands { Look::Plain } else { Look::Rim };
            return Some(Cell { high: skin(o, i, j), top: Look::Rim, side });
        }
        let lumps = o.noise.fork(3);
        if ring == 1 && thick && lumps.smooth(i as f32 * 0.8, j as f32 * 0.8) < FATTY {
            let high = within(range(FAT, o.rough), lumps.at(i as i32, j as i32));
            return Some(Cell { high, top: Look::Fat, side: Look::Fat });
        }
        let at = ((i as f32 + 0.5) * o.cell.0, (j as f32 + 0.5) * o.cell.1);
        Some(muscle(o, &bundles, at, (i, j)))
    })
}

fn muscle(o: &Order, bundles: &[(f32, f32)], at: (f32, f32), (i, j): (usize, usize)) -> Cell {
    let far = |b: &(f32, f32)| (b.0 - at.0).hypot(b.1 - at.1);
    let (mut nearest, mut first, mut second) = (0, f32::MAX, f32::MAX);
    for (n, d) in bundles.iter().map(far).enumerate() {
        if d < first {
            (nearest, second, first) = (n, first, d);
        } else {
            second = second.min(d);
        }
    }
    let grain = GRAIN.0 + (GRAIN.1 - GRAIN.0) * o.rough;
    let long =
        within(range(MUSCLE, o.rough), o.noise.fork(4).at(nearest as i32, 0)) + (o.noise.fork(5).at(i as i32, j as i32) - 0.5) * grain;
    // Around a bone nothing holds the muscle, so it draws back furthest there.
    let by_bone = o.site.bones.iter().any(|(b, r)| far(&(b.0 * o.wide, b.1 * o.deep)) < r + 0.2);
    if by_bone || second - first < GAP_WIDE {
        return Cell { high: long.min(0.0) - GAP * (0.6 + 0.6 * o.rough), top: Look::Clot, side: Look::Fibre };
    }
    Cell { high: long, top: Look::Muscle, side: Look::Fibre }
}

/// A hollow shaft with marrow in it, sawn off flat or snapped at a slant.
fn broken_bone(o: &Order, n: usize, ((x, z), radius): ((f32, f32), f32), mesh: &mut Mesh) {
    let size = (2.0 * radius / BONE_CELL).ceil() as usize;
    let half = size as f32 * BONE_CELL / 2.0;
    let noise = o.noise.fork(50 + n as u32);
    let turn = noise.at(1, 1) * TAU;
    let long = noise.between(2, range(BONE, o.rough));
    let field = Field::new((x * o.wide - half, z * o.deep - half), (BONE_CELL, BONE_CELL), size, size, |i, j| {
        let at = ((i as f32 + 0.5) * BONE_CELL - half, (j as f32 + 0.5) * BONE_CELL - half);
        let out = at.0.hypot(at.1);
        if out > radius {
            return None;
        }
        let slant = (at.0 * turn.cos() + at.1 * turn.sin()) * SLANT * o.rough;
        if out < radius - CORTEX {
            return Some(Cell { high: long + slant - MARROW * (0.5 + 0.5 * o.rough), top: Look::Marrow, side: Look::Marrow });
        }
        let splinter = (noise.at(i as i32, j as i32) - 0.35) * SPLINTER * o.rough;
        Some(Cell { high: long + slant + splinter, top: Look::Bone, side: Look::Bone })
    });
    field.show(mesh, Some(range(MUSCLE, o.rough).0 - 2.0 * GAP));
}

/// A small tube that sticks out a little, open at its end.
fn vessel(o: &Order, n: i32, (x, z): (f32, f32), cell: f32, look: Look, mesh: &mut Mesh) {
    let long = o.noise.fork(60).between(n, range(VESSEL, o.rough));
    let half = 1.5 * cell;
    let field = Field::new((x * o.wide - half, z * o.deep - half), (cell, cell), 3, 3, |i, j| {
        let (high, look) = if (i, j) == (1, 1) { (long - 0.35, Look::Clot) } else { (long - 0.08 * ((i + 2 * j) % 3) as f32, look) };
        Some(Cell { high, top: look, side: look })
    });
    field.show(mesh, Some(range(MUSCLE, o.rough).0 - 2.0 * GAP));
}

/// Loops of bowel that fall out of the belly, the further the worse it is torn.
fn bowels(o: &Order, count: i32, mesh: &mut Mesh) {
    let noise = o.noise.fork(90);
    for n in 0..count {
        let of = |k: u32| noise.fork(k).at(n, 0);
        let (x, z) = (o.wide * (0.16 + 0.68 * (n as f32 + of(1)) / count as f32), o.deep * (0.25 + 0.35 * of(2)));
        let long = within(BOWEL_LONG, of(3) * (0.35 + 0.65 * o.rough));
        // Up, over and back in again a little further on.
        let points: Vec<[f32; 3]> = (0..=6)
            .map(|k| {
                let t = k as f32 / 6.0;
                [x + (of(4) - 0.5) * 2.6 * t, -1.0 + (long + 1.0) * (t * std::f32::consts::PI).sin(), z + (of(5) - 0.5) * 1.8 * t]
            })
            .collect();
        mesh.tube(&points, BOWEL_THICK * (0.8 + 0.4 * of(6)), Look::Rim);
    }
}

/// Vertebrae that came along: each a body with a spike behind and one at each side, and a disc under it.
fn spine(o: &Order, mesh: &mut Mesh) {
    let ((x, z), _) = o.site.bones[0];
    let (x, z) = (x * o.wide, z * o.deep);
    for n in 0..VERTEBRAE {
        let (t, y) = (n as f32 / VERTEBRAE as f32, 0.55 + 0.95 * n as f32);
        // The chain bends as it hangs, and gets thinner.
        let (wide, back) = (1.25 - 0.45 * t, z + 0.5 * t * t);
        mesh.block([x, y, back], [wide, 0.62, wide], Look::Bone);
        mesh.block([x, y + 0.42, back], [wide * 0.8, 0.24, wide * 0.8], Look::Sinew);
        mesh.block([x, y - 0.1, back + wide * 0.85], [0.3, 0.3, 0.8], Look::Bone);
        mesh.block([x, y, back + 0.1], [wide + 0.9, 0.24, 0.34], Look::Bone);
    }
    let end = 0.55 + 0.95 * VERTEBRAE as f32;
    mesh.thread(&[[x, end - 0.6, z + 0.5], [x + 0.2, end + 0.5, z + 0.7], [x - 0.1, end + 1.3, z + 0.6]], (0.24, 0.24), Look::Sinew);
}

/// Threads of sinew and muscle that hang out of a tear.
fn strands(o: &Order, mesh: &mut Mesh) {
    let noise = o.noise.fork(70);
    for n in 0..(STRANDS * o.rough).round() as i32 {
        let of = |k: u32| noise.fork(k).at(n, 0);
        let (x, z) = (o.wide * (0.2 + 0.6 * of(1)), o.deep * (0.2 + 0.6 * of(2)));
        let long = STRAND_LONG.0 + (STRAND_LONG.1 - STRAND_LONG.0) * of(3) * o.rough;
        let thick = STRAND_THICK.0 + (STRAND_THICK.1 - STRAND_THICK.0) * of(4);
        let points: Vec<[f32; 3]> = (0..4)
            .map(|k| {
                let t = k as f32 / 3.0;
                let bow = (t * TAU * 0.6 + of(5) * TAU).sin() * 0.35 * t;
                [x + (of(6) - 0.5) * 1.6 * t * t + bow, -0.8 + (long + 0.8) * t, z + (of(7) - 0.5) * 1.6 * t * t + bow * 0.6]
            })
            .collect();
        mesh.thread(&points, (thick, thick), if n % 3 == 0 { Look::Sinew } else { Look::Fibre });
    }
}

/// Pieces of skin that curl away from the edge.
fn flaps(o: &Order, skin: &Field, mesh: &mut Mesh) {
    let noise = o.noise.fork(80);
    for n in 0..(FLAPS * o.rough).round() as i32 {
        let of = |k: u32| noise.fork(k).at(n, 0);
        let long = FLAP_LONG.0 + (FLAP_LONG.1 - FLAP_LONG.0) * of(1);
        let along = 0.15 + 0.7 * of(2);
        // Which side it hangs from, and the way out of there.
        let (x, z, out) = match n % 4 {
            0 => (along * o.wide, 0.1, (0.0, -1.0)),
            1 => (o.wide - 0.1, along * o.deep, (1.0, 0.0)),
            2 => (along * o.wide, o.deep - 0.1, (0.0, 1.0)),
            _ => (0.1, along * o.deep, (-1.0, 0.0)),
        };
        let high = skin.get((x / o.cell.0) as i32, (z / o.cell.1) as i32).map_or(0.0, |c| c.high);
        let points: Vec<[f32; 3]> = (0..4)
            .map(|k| {
                let t = k as f32 / 3.0;
                let curl = long * 0.7 * t * t;
                [x + out.0 * curl, high - 0.2 + long * (t - 0.35 * t * t), z + out.1 * curl]
            })
            .collect();
        let size = if out.0 == 0.0 { (0.9, 0.14) } else { (0.14, 0.9) };
        mesh.thread(&points, size, Look::Rim);
    }
}

/// A body of nothing but bone: it snaps at a slant, and is hollow.
fn snapped(o: &Order) -> Field {
    let turn = o.noise.at(3, 3) * TAU;
    let half = (o.wide / 2.0, o.deep / 2.0);
    Field::new((0.0, 0.0), o.cell, o.nx, o.nz, |i, j| {
        let at = ((i as f32 + 0.5) * o.cell.0 - half.0, (j as f32 + 0.5) * o.cell.1 - half.1);
        let slant = (at.0 * turn.cos() + at.1 * turn.sin()) * 0.6 * o.rough;
        let splinter = (o.noise.fork(6).at(i as i32, j as i32) - 0.5) * (0.1 + SPLINTER * o.rough);
        let inner = i > 0 && j > 0 && i + 1 < o.nx && j + 1 < o.nz;
        Some(if inner {
            Cell { high: slant - 0.9, top: Look::Marrow, side: Look::Bone }
        } else {
            Cell { high: slant + splinter, top: Look::Bone, side: Look::Bone }
        })
    })
}

/// A sleeve tears elsewhere than the skin, and in tatters.
fn cloth(o: &Order) -> Vec<f32> {
    let noise = o.noise.fork(7);
    let along = |n: usize| noise.smooth(n as f32 * 0.45, 0.5) * 0.65 + noise.at(n as i32, 1) * 0.35;
    (0..2 * (o.nx + o.nz)).map(|n| within(range(CLOTH, o.rough), along(n))).collect()
}

fn wet(o: &Order, what: u32) -> Vec<f32> {
    let noise: Noise = o.noise.fork(what);
    let count = 2 * (o.nx + o.nz);
    if o.bony || o.gore == 0 {
        return vec![0.0; count];
    }
    let of = |n: usize| if noise.at(n as i32, 2) < RUN_CHANCE { RUNS } else { WET };
    (0..count).map(|n| noise.between(n as i32, of(n))).collect()
}
