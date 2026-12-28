//! A wound with depth, lying on the skin: a raised torn edge around layers that go down to the bone, and whatever
//! comes out of it. x runs across the face of the limb, z along it, y out of the skin; pixels, around the middle.

use crate::field::{Cell, Field, Look, Mesh, QUAD};
use crate::noise::Noise;
use crate::tuning::*;
use std::f32::consts::TAU;

/// Kind (bruise, cut, hole, burn, bite), size, depth of the damage, what is left of it (0 is a scar), flags
/// (1 torn way out, 2 claws, 4 stitched), seed, how much gore, whether the bone sticks out, what shows inside (1 ribs,
/// 2 bowels, 3 cracked skull).
pub const WOUND_INPUT: usize = 9;

struct Wound {
    kind: u32,
    size: f32,
    depth: f32,
    left: f32,
    torn: bool,
    claws: bool,
    sewn: bool,
    noise: Noise,
}

/// Writes the number of quads and the quads; returns the floats written.
pub fn wound(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let &[kind, size, depth, left, flags, seed, gore, bone, inside] = input.get(..WOUND_INPUT)? else { return None };
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let w = Wound {
        kind: kind as u32,
        size: size.clamp(0.0, 1.0),
        depth: depth.clamp(0.0, 1.0),
        left: left.clamp(0.0, 1.0),
        torn: flags as u32 & 1 != 0,
        claws: flags as u32 & 2 != 0,
        sewn: flags as u32 & 4 != 0,
        noise: Noise(seed as u32).fork(100),
    };
    let mut mesh = Mesh { plain: gore <= 0.0, ..Mesh::default() };
    if w.claws {
        claws(&w, &mut mesh);
    }
    match w.kind {
        0 => swelling(&w, &mut mesh),
        1 => cut(&w, &mut mesh),
        2 => hole(&w, &mut mesh),
        3 => burn(&w, &mut mesh),
        _ => bite(&w, &mut mesh),
    }
    // Bone and innards only with all the gore on.
    if gore > 1.0 && w.left > 0.0 {
        if bone > 0.0 {
            sticks_out(&w, &mut mesh);
        }
        match inside as u32 {
            1 => ribs(&w, &mut mesh),
            2 => bowels(&w, &mut mesh),
            3 => crack(&w, &mut mesh),
            _ => {}
        }
        if w.depth > 0.6 && (w.kind == 1 || w.kind == 4) {
            fibres(&w, &mut mesh);
        }
    }
    let count = mesh.out.len() / QUAD;
    out.get_mut(1..=mesh.out.len())?.copy_from_slice(&mesh.out);
    out[0] = count as f32;
    Some(1 + mesh.out.len())
}

/// Columns over a square of `half` pixels each way; `of` gets the place from the middle and the column.
fn patch(mesh: &mut Mesh, half: (f32, f32), of: impl Fn(f32, f32, i32, i32) -> Option<Cell>) {
    let (nx, nz) = ((2.0 * half.0 / WOUND_CELL).ceil() as usize, (2.0 * half.1 / WOUND_CELL).ceil() as usize);
    let at = (-half.0, -half.1);
    Field::new(at, (WOUND_CELL, WOUND_CELL), nx, nz, |i, j| {
        let x = at.0 + (i as f32 + 0.5) * WOUND_CELL;
        let z = at.1 + (j as f32 + 0.5) * WOUND_CELL;
        of(x, z, i as i32, j as i32)
    })
    .show(mesh, Some(0.0));
}

fn cell(high: f32, look: Look) -> Option<Cell> {
    Some(Cell { high, top: look, side: look })
}

/// What is seen at `near` of the way from the middle (1 at the edge) of an open wound.
fn inside_of(w: &Wound, near: f32, i: i32, j: i32) -> Option<Cell> {
    let lump = w.noise.at(i, j);
    if near > 1.0 {
        return None;
    }
    // A scab or a clot, lumpy and no longer deep.
    if w.left < CLOTTED {
        return cell(0.06 + 0.16 * lump * w.left, Look::Clot);
    }
    if near > 0.68 {
        let high = RIM * (0.5 + 0.5 * w.size) * (0.6 + 0.8 * lump);
        return Some(Cell { high, top: Look::Rim, side: if w.depth > 0.25 { Look::Fat } else { Look::Rim } });
    }
    let look = if w.depth < 0.3 {
        Look::Rim
    } else if w.depth > 0.7 && near < 0.25 {
        Look::Bone
    } else if near < 0.4 && lump < 0.5 {
        Look::Clot
    } else {
        Look::Muscle
    };
    Some(Cell { high: 0.03 + 0.07 * lump, top: look, side: Look::Fibre })
}

/// Blunt blows swell; the worst leave a dent in the middle.
fn swelling(w: &Wound, mesh: &mut Mesh) {
    if w.size < SWELLS || w.left <= 0.0 {
        return;
    }
    let half = 1.0 + 1.4 * w.size;
    let dent = w.size > DENTS;
    patch(mesh, (half, half), |x, z, i, j| {
        let near = x.hypot(z) / half + 0.12 * (w.noise.at(i, j) - 0.5);
        if near > 1.0 {
            return None;
        }
        let dome = SWELL * w.size * w.left * (1.0 - near * near);
        let sunk = if dent && near < 0.5 { SWELL * 0.8 * w.left * (1.0 - near * 2.0) } else { 0.0 };
        cell((dome - sunk).max(0.02), Look::Seam)
    });
}

/// A long slit, pointed at both ends, at a slant of its own.
fn cut(w: &Wound, mesh: &mut Mesh) {
    let long = 1.0 + 2.2 * w.size;
    let turn = (w.noise.at(7, 7) - 0.5) * 2.4;
    let (s, c) = turn.sin_cos();
    let half = (long * c.abs() + 1.0, long * s.abs() + 1.0);
    let wide = 0.3 + 0.55 * w.depth * w.size.sqrt();
    if w.sewn && w.left > 0.0 {
        stitches(mesh, long, (s, c));
        return;
    }
    patch(mesh, half, |x, z, i, j| {
        let (along, across) = (x * c + z * s, z * c - x * s);
        if along.abs() > long {
            return None;
        }
        // A healed one is a thin raised line.
        if w.left <= 0.0 {
            return if across.abs() < 0.17 { cell(0.08, Look::Scar) } else { None };
        }
        let thick = wide * (1.0 - (along / long).powi(2)).sqrt().max(0.25) * (0.4 + 0.6 * w.left.max(0.3));
        inside_of(w, across.abs() / thick + 0.2 * (w.noise.at(i, j) - 0.5), i, j)
    });
}

/// The cut drawn shut, with dark threads across it and their knots to one side.
fn stitches(mesh: &mut Mesh, long: f32, (s, c): (f32, f32)) {
    // From along and across the cut to the face of the limb.
    let at = |along: f32, across: f32, high: f32| [along * c - across * s, high, along * s + across * c];
    let mut bar = |from: (f32, f32), to: (f32, f32), wide: f32, high: f32, look: Look, light: f32| {
        let (dx, dz) = (to.0 - from.0, to.1 - from.1);
        let n = wide / 2.0 / dx.hypot(dz).max(1e-3);
        let (ox, oz) = (-dz * n, dx * n);
        let corners = [(from.0 + ox, from.1 + oz), (to.0 + ox, to.1 + oz), (to.0 - ox, to.1 - oz), (from.0 - ox, from.1 - oz)]
            .map(|(a, b)| at(a, b, high));
        mesh.quad(corners, [[4.0, 4.0], [28.0, 4.0], [28.0, 12.0], [4.0, 12.0]], look, light, at(from.0, from.1, -1.0));
    };
    // The puffed, red edges and the dark line between them.
    bar((-long, 0.0), (long, 0.0), 0.9, 0.05, Look::Rim, 1.0);
    bar((-long, 0.0), (long, 0.0), 0.22, 0.08, Look::Clot, 0.6);
    let count = (2.0 * long / STITCH_APART).floor().max(2.0) as i32;
    for n in 0..count {
        let along = -long + 2.0 * long * (n as f32 + 0.5) / count as f32;
        bar((along, -STITCH_REACH), (along + 0.15, STITCH_REACH), STITCH_THICK, 0.14, Look::Clot, 0.15);
        bar((along + 0.15, STITCH_REACH - 0.1), (along + 0.6, STITCH_REACH + 0.25), STITCH_THICK * 0.7, 0.15, Look::Clot, 0.15);
    }
}

/// A round hole; the way out is torn like a star.
fn hole(w: &Wound, mesh: &mut Mesh) {
    if w.left <= 0.0 {
        return;
    }
    let radius = (0.45 + 0.75 * w.size) * if w.torn { 1.6 } else { 1.0 };
    let reach = radius * 1.5;
    patch(mesh, (reach, reach), |x, z, i, j| {
        let ray = if w.torn { 0.42 * (z.atan2(x) * 5.0 + w.noise.at(2, 2) * TAU).sin() } else { 0.0 };
        let near = x.hypot(z) / (radius * (1.0 + ray)) + 0.18 * (w.noise.at(i, j) - 0.5);
        // Down the middle there is nothing but dark.
        if near < 0.32 && w.left >= CLOTTED {
            return cell(0.02, Look::Clot);
        }
        inside_of(w, near, i, j)
    });
    // Splinters of bone at the way out.
    if w.torn && w.depth > 0.7 {
        for n in 0..4 {
            let a = w.noise.at(n, 3) * TAU;
            let far = radius * w.noise.at(n, 4);
            let tip = [a.cos() * (far + 0.5), 0.3 + 0.5 * w.noise.at(n, 5), a.sin() * (far + 0.5)];
            mesh.thread(&[[a.cos() * far, 0.0, a.sin() * far], tip], (0.18, 0.18), Look::Bone);
        }
    }
}

/// Red skin is painted; from the second degree blisters stand on it, and the third is charred and cracked.
fn burn(w: &Wound, mesh: &mut Mesh) {
    if w.left <= 0.0 || w.size < BLISTERS {
        return;
    }
    let half = 1.0 + 1.6 * w.size;
    let charred = w.size >= CHARS;
    patch(mesh, (half, half), |x, z, i, j| {
        let near = x.hypot(z) / half + 0.5 * (w.noise.smooth(x * 1.7, z * 1.7) - 0.5);
        if near > 1.0 {
            return None;
        }
        let blister = w.noise.smooth(x * 2.6 + 9.0, z * 2.6);
        if charred && near < 0.6 {
            // Cracks show the raw flesh under the char; the middle of a deep one is peeled off.
            if blister < 0.3 || near < 0.2 && w.depth > 0.5 {
                return cell(0.03, Look::Muscle);
            }
            return cell(0.14 + 0.2 * w.noise.at(i, j) * w.left, Look::Clot);
        }
        if blister > 0.62 {
            cell(0.45 * (blister - 0.4) * w.left, Look::Fat)
        } else if charred && near < 0.85 {
            // Skin that curls off around the char.
            cell(0.2 * w.noise.at(i, j), Look::Seam)
        } else {
            None
        }
    });
}

/// Two arcs of tooth marks, torn between them when it went deep.
fn bite(w: &Wound, mesh: &mut Mesh) {
    if w.left <= 0.0 {
        return;
    }
    let radius = 1.1 + 0.9 * w.size;
    let reach = radius + 0.8;
    let teeth: Vec<(f32, f32)> = (0..12)
        .filter(|n| n % 6 != 5)
        .map(|n| {
            let a = n as f32 / 12.0 * TAU + w.noise.at(1, 2) * TAU;
            (a.cos() * radius, a.sin() * radius * 0.8)
        })
        .collect();
    patch(mesh, (reach, reach), |x, z, i, j| {
        let near = teeth.iter().map(|t| (x - t.0).hypot(z - t.1)).fold(f32::MAX, f32::min) / 0.55;
        let ragged = w.depth > 0.5 && x.hypot(z) < radius * 0.7 * w.noise.smooth(x * 2.0, z * 2.0) * 1.5;
        if ragged {
            return inside_of(w, 0.5, i, j);
        }
        inside_of(w, near, i, j)
    });
}

/// Three or four scratches side by side, the way the paw went.
fn claws(w: &Wound, mesh: &mut Mesh) {
    let lines = 3 + (w.noise.at(5, 5) > 0.5) as i32;
    let turn = (w.noise.at(6, 6) - 0.5) * 1.4;
    let (s, c) = turn.sin_cos();
    let long = 1.4 + 1.6 * w.size;
    let spread = (lines - 1) as f32 * CLAW_APART / 2.0;
    patch(mesh, (long * s.abs() + spread + 0.8, long * c.abs() + spread + 0.8), |x, z, i, j| {
        // Along the paw is down the limb.
        let (along, across) = (z * c + x * s, x * c - z * s);
        if along.abs() > long * (0.8 + 0.2 * w.noise.at(((across + 9.0) / CLAW_APART) as i32, 8)) || across.abs() > spread + 0.3 {
            return None;
        }
        let off = (across + spread) % CLAW_APART;
        if off.min(CLAW_APART - off) > 0.17 {
            return None;
        }
        cell(0.05 + 0.12 * w.noise.at(i, j), if w.left > CLOTTED { Look::Muscle } else { Look::Clot })
    });
}

/// The end of a broken bone, out through the skin at a slant.
fn sticks_out(w: &Wound, mesh: &mut Mesh) {
    let lean = [(w.noise.at(11, 1) - 0.5) * 1.6, (w.noise.at(11, 2) - 0.5) * 2.4];
    let long = 1.1 + 1.3 * w.noise.at(11, 3);
    let tip = [lean[0], long, lean[1]];
    mesh.tube(&[[0.0, 0.0, 0.0], [lean[0] * 0.5, long * 0.55, lean[1] * 0.5], tip], 0.55, Look::Bone);
    for n in 0..3 {
        let a = w.noise.at(n, 12) * TAU;
        let end = [tip[0] + 0.28 * a.cos(), tip[1] + 0.3 + 0.4 * w.noise.at(n, 13), tip[2] + 0.28 * a.sin()];
        mesh.thread(&[tip, end], (0.2, 0.2), Look::Bone);
    }
}

fn ribs(w: &Wound, mesh: &mut Mesh) {
    patch(mesh, (2.2, 1.9), |x, z, i, j| {
        if (x / 2.2).hypot(z / 1.9) > 1.0 {
            return None;
        }
        // Bars of bone with the dark of the chest between them.
        let bar = (z + 9.0 + 0.2 * x * x * 0.3) % 1.1;
        if bar < 0.5 {
            cell(0.22 + 0.04 * w.noise.at(i, j), Look::Bone)
        } else {
            cell(0.04, Look::Clot)
        }
    });
}

fn bowels(w: &Wound, mesh: &mut Mesh) {
    for n in 0..5 {
        let of = |k: u32| w.noise.fork(k).at(n, 0) - 0.5;
        let (x, z) = (of(1) * 2.4, of(2) * 1.2);
        let points: Vec<[f32; 3]> = (0..=6)
            .map(|k| {
                let t = k as f32 / 6.0;
                let out = (t * std::f32::consts::PI).sin();
                // Out, down under its own weight, and back.
                [x + of(3) * 2.0 * t, 0.1 + (0.8 + of(4)) * out, z + of(5) * t + (1.2 + 1.5 * of(6).abs()) * out]
            })
            .collect();
        mesh.tube(&points, 0.5, Look::Rim);
    }
}

fn crack(w: &Wound, mesh: &mut Mesh) {
    for n in 0..3 {
        let mut a = w.noise.at(n, 20) * TAU;
        let mut p = [0.0, 0.12, 0.0];
        let mut points = vec![p];
        for k in 0..4 {
            a += (w.noise.at(n, 21 + k) - 0.5) * 1.6;
            p = [p[0] + 0.6 * a.cos(), 0.1, p[2] + 0.6 * a.sin()];
            points.push(p);
        }
        mesh.thread(&points, (0.2, 0.08), Look::Clot);
    }
}

/// Torn fibres of muscle that hang from a deep wound.
fn fibres(w: &Wound, mesh: &mut Mesh) {
    for n in 0..5 {
        let of = |k: u32| w.noise.fork(k).at(n, 30) - 0.5;
        let start = [of(1) * 1.4, 0.05, of(2) * 1.4];
        let end = [start[0] + of(3), 0.15 + 0.3 * of(4).abs(), start[2] + 0.5 + of(5).abs() * 1.8];
        mesh.thread(&[start, end], (0.14, 0.14), Look::Fibre);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn made(input: [f32; WOUND_INPUT]) -> Vec<f32> {
        let mut out = vec![0.0; 60_000];
        let n = wound(&input, &mut out).expect("a wound");
        out.truncate(n);
        out
    }

    #[test]
    fn every_wound_is_whole_and_stays_on_the_limb() {
        for kind in 0..5 {
            for size in [0.1, 0.5, 1.0] {
                for left in [0.0, 0.3, 1.0] {
                    for (flags, bone, inside) in [(0.0, 0.0, 0.0), (1.0, 1.0, 1.0), (2.0, 0.0, 2.0), (3.0, 1.0, 3.0)] {
                        let order = [kind as f32, size, size, left, flags, 77.0, 2.0, bone, inside];
                        let all = made(order);
                        assert_eq!(all, made(order));
                        assert_eq!(all[0] as usize, (all.len() - 1) / QUAD);
                        assert!(all[0] < 1900.0, "{order:?} has {} quads", all[0]);
                        for q in all[1..].chunks_exact(QUAD) {
                            for c in q[..20].chunks_exact(5) {
                                assert!(
                                    c.iter().all(|f| f.is_finite()) && c[0].abs() < 6.0 && c[2].abs() < 6.0 && c[1] < 4.0,
                                    "{order:?} {c:?}"
                                );
                                assert!(c[1] > -0.5, "under the skin: {order:?} {c:?}");
                            }
                        }
                    }
                }
            }
        }
    }

    #[test]
    fn without_gore_nothing_is_red_and_small_bruises_stay_flat() {
        let plain = made([1.0, 0.8, 0.8, 1.0, 0.0, 3.0, 0.0, 1.0, 1.0]);
        assert!(plain[0] > 0.0 && plain[1..].chunks_exact(QUAD).all(|q| q[24] == 1.0));
        assert_eq!(made([0.0, 0.2, 0.0, 1.0, 0.0, 3.0, 2.0, 0.0, 0.0])[0], 0.0);
        assert!(wound(&[0.0; 3], &mut [0.0; 10]).is_none());
    }
}
