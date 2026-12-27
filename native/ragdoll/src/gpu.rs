//! Packs ragdolls for ragdoll.wgsl, and reads what comes back.

use rhc_gpu::{append, Card, Plain, Program, Task, Ticket};

use crate::solver::{Aabb, Body, Link, State};
use crate::world::Ragdoll;

pub(crate) static PROGRAM: Program =
    Program { name: "ragdoll", wgsl: include_str!("ragdoll.wgsl"), ptx: Some(include_str!("ragdoll.ptx")), work: true };
/// Ragdolls per workgroup.
const GROUP: usize = 16;

#[repr(C)]
#[derive(Clone, Copy, Default)]
struct Head {
    body: u32,
    bodies: u32,
    boxes_at: u32,
    boxes: u32,
    link: u32,
    links: u32,
    substeps: u32,
    water: f32,
}

// SAFETY: all of them are repr(C) structs of 4-byte numbers, with the gaps the shader needs as fields.
unsafe impl Plain for Head {}
unsafe impl Plain for Body {}
unsafe impl Plain for Aabb {}
unsafe impl Plain for Link {}
unsafe impl Plain for State {}

/// A tick of work on its way.
pub(crate) struct Flight {
    pub(crate) ticket: Ticket,
    /// Ragdoll id and body count, in the order of the result.
    pub(crate) ids: Vec<(u32, usize)>,
    /// Ticks it has been waited for.
    pub(crate) late: u32,
    pub(crate) cuda: bool,
}

/// Sends one tick of work and returns at once; `None` when the card can't take it.
pub(crate) fn start(card: &'static Card, ragdolls: &[&Ragdoll]) -> Option<Flight> {
    let (mut heads, mut bodies, mut boxes, mut links, mut states) = (vec![], vec![], vec![], vec![], vec![]);
    let (mut body, mut boxes_at, mut link) = (0, 0, 0);
    for r in ragdolls {
        let head = Head {
            body,
            bodies: r.bodies.len() as u32,
            boxes_at,
            boxes: r.boxes.len() as u32,
            link,
            links: r.links.len() as u32,
            substeps: r.substeps,
            water: r.water,
        };
        append(&mut heads, &[head]);
        append(&mut bodies, &r.bodies);
        append(&mut boxes, &r.boxes);
        append(&mut links, &r.links);
        append(&mut states, &r.states);
        (body, boxes_at, link) = (body + head.bodies, boxes_at + head.boxes, link + head.links);
    }
    // Whole workgroups; the empty heads at the end do nothing.
    let groups = ragdolls.len().div_ceil(GROUP);
    heads.resize(groups * GROUP * size_of::<Head>(), 0);
    // An empty storage buffer is not allowed.
    append(&mut boxes, &[Aabb::default()]);
    append(&mut links, &[Link::default()]);
    let ticket = card.send(Task { program: &PROGRAM, buffers: vec![heads, bodies, boxes, links, states], groups: groups as u32 })?;
    Some(Flight { ticket, ids: ragdolls.iter().map(|r| (r.id, r.bodies.len())).collect(), late: 0, cuda: false })
}
