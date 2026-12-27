//! An end that has been looked after: grown over with a scar, or under a bandage.

use crate::field::{Cell, Field, Look, Mesh};
use crate::tuning::{DOME, SEAM, WRAP, WRAP_TURN, WRAP_UP};
use crate::{Edge, Order};

/// Where the skin ends, just before the dome begins.
const EDGE: f32 = -0.6;

pub(crate) fn build(o: &Order, stage: u32, mesh: &mut Mesh) -> [Edge; 2] {
    if stage > 1 {
        wrap(o, stage > 2, mesh);
    } else {
        dome(o, mesh);
    }
    let flat = || Edge { high: vec![EDGE; 2 * (o.nx + o.nz)], wet: vec![0.0; 2 * (o.nx + o.nz)] };
    [flat(), flat()]
}

/// How high the end is at a place, 0 to 1 across it.
fn round(x: f32, z: f32) -> f32 {
    let (a, b) = (2.0 * x - 1.0, 2.0 * z - 1.0);
    (1.0 - a.powi(4)) * (1.0 - b.powi(4))
}

fn dome(o: &Order, mesh: &mut Mesh) {
    let noise = o.noise.fork(8);
    Field::new((0.0, 0.0), o.cell, o.nx, o.nz, |i, j| {
        let (x, z) = ((i as f32 + 0.5) / o.nx as f32, (j as f32 + 0.5) / o.nz as f32);
        let bump = (noise.smooth(i as f32 * 0.7, j as f32 * 0.7) - 0.5) * 0.18;
        let high = EDGE + DOME * round(x, z).sqrt() + bump;
        // The two halves of the skin were drawn together over the bone.
        let middle = 0.5 + (noise.smooth(i as f32 * 0.5, 3.0) - 0.5) * 0.25;
        let seam = (z - middle).abs() < 0.6 / o.nz as f32 && i > 0 && i + 1 < o.nx;
        let look = if o.bony { Look::Bone } else { Look::Scar };
        Some(if seam && !o.bony {
            Cell { high: high - SEAM, top: Look::Seam, side: Look::Scar }
        } else {
            Cell { high, top: look, side: look }
        })
    })
    .show(mesh, Some(EDGE));
}

/// Turns of cloth around the limb, each standing off a little differently, and a cap over the end.
fn wrap(o: &Order, bleeds: bool, mesh: &mut Mesh) {
    let turns = (WRAP_UP / WRAP_TURN) as i32;
    let noise = o.noise.fork(9);
    for n in 0..turns {
        let off = WRAP * (0.75 + 0.5 * noise.at(n, 0)) + if n == 0 { 0.06 } else { 0.0 };
        let (wide, deep) = (o.wide + 2.0 * off, o.deep + 2.0 * off);
        // One turn is a flat box; its top closes the step to the next one.
        let top = EDGE + 0.35 - n as f32 * WRAP_TURN;
        let cells = |i: usize, j: usize| {
            let edge = i == 0 || j == 0 || i == 3 || j == 3;
            (n == 0 || edge).then_some(Cell {
                high: top + 0.08 * noise.at(i as i32 + 4 * j as i32, n),
                top: Look::Bandage,
                side: Look::Bandage,
            })
        };
        Field::new((-off, -off), (wide / 4.0, deep / 4.0), 4, 4, cells).show(mesh, Some(top - WRAP_TURN - 0.05));
    }
    let inner = 0.4;
    let cell = ((o.wide - inner) / o.nx as f32, (o.deep - inner) / o.nz as f32);
    Field::new((inner / 2.0, inner / 2.0), cell, o.nx, o.nz, |i, j| {
        let (x, z) = ((i as f32 + 0.5) / o.nx as f32, (j as f32 + 0.5) / o.nz as f32);
        let high = EDGE + 0.3 + 0.85 * DOME * round(x, z).sqrt() + 0.1 * f32::from(u8::from((i + j) % 4 < 2));
        // Blood comes through where the bones are.
        let red = bleeds && (x - 0.5).hypot(z - 0.5) < 0.18 + 0.2 * noise.smooth(i as f32 * 0.8, j as f32 * 0.8);
        let look = if red { Look::Soaked } else { Look::Bandage };
        Some(Cell { high, top: look, side: look })
    })
    .show(mesh, Some(EDGE));
}
