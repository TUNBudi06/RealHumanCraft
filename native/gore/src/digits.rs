//! A hand or foot some of whose fingers or toes are gone: what is left of it, with a stump for each.

use crate::field::{Cell, Field, Look, Mesh};
use crate::tuning::{FINGER, TOE, TOES_DEEP, WET};
use crate::{Edge, Order};

pub(crate) fn build(o: &Order, stage: u32, mesh: &mut Mesh) -> [Edge; 2] {
    let (gone, toes) = o.digits.unwrap_or_default();
    // Fingers follow each other from front to back, toes from side to side.
    let digit = |i: usize, j: usize| if toes { i * 5 / o.nx } else { j * 5 / o.nz };
    let is_gone = |i: usize, j: usize| gone >> digit(i, j) & 1 == 1 && !(toes && (j as f32 + 0.5) * o.cell.1 > TOES_DEEP);
    let field = Field::new((0.0, 0.0), o.cell, o.nx, o.nz, |i, j| {
        if !is_gone(i, j) {
            return Some(Cell { high: 0.0, top: Look::Plain, side: Look::Plain });
        }
        let long = if toes { TOE } else { FINGER };
        let high = -long * (0.92 + 0.16 * o.noise.fork(12).at(i as i32, j as i32));
        let bone = if toes { j == 1 } else { i == o.nx / 2 || i + 1 == o.nx / 2 };
        let top = match stage {
            0 if o.gore == 0 => Look::Plain,
            0 if bone || o.bony => Look::Bone,
            0 => Look::Muscle,
            1 => Look::Scar,
            _ => Look::Bandage,
        };
        Some(Cell { high, top, side: top })
    });
    field.show(mesh, None);
    let high: Vec<f32> = o.around().map(|(i, j)| field.get(i as i32, j as i32).map_or(0.0, |c| c.high)).collect();
    let bleeds = stage == 0 && !o.bony && o.gore > 0;
    let wet = o.around().enumerate().map(|(n, (i, j))| if bleeds && is_gone(i, j) { o.noise.fork(22).between(n as i32, WET) } else { 0.0 });
    let edge = Edge { wet: wet.collect(), high };
    [Edge { high: edge.high.clone(), wet: edge.wet.clone() }, edge]
}
