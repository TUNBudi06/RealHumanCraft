//! Rigid boxes held together by joints, solved with small-step XPBD.
//! ragdoll.wgsl is the same solver for the GPU: change both together. A test compares them.

use rhc_core::math::{v, Quat, V3};

/// The GPU version keeps this many bodies in fixed-size arrays.
pub const MAX_BODIES: usize = 48;
pub const TICK: f32 = 0.05;
/// Between real (9.8) and Minecraft's own (32), so bodies fall believably next to other mobs.
const GRAVITY: f32 = 18.0;
const FRICTION: f32 = 0.6;
const BOUNCE: f32 = 0.15;
const MAX_SPEED: f32 = 60.0;
const MAX_SPIN: f32 = 25.0;

#[repr(C)]
#[derive(Clone, Copy, Debug, Default)]
pub struct Body {
    pub half: V3,
    pub inv_mass: f32,
    /// Where the joint sits, seen from the parent and from this body.
    pub on_parent: V3,
    /// Negative for a body without a joint.
    pub parent: i32,
    pub on_self: V3,
    pub radius: f32,
    /// Rotation relative to the parent at which the joint reads zero.
    pub rest: Quat,
    /// Joint limits around the parent's x, y and z axes, in radians.
    pub lo: V3,
    pub pad0: f32,
    pub hi: V3,
    pub pad1: f32,
}

#[repr(C)]
#[derive(Clone, Copy, Debug, Default)]
pub struct State {
    pub pos: V3,
    pub pad0: f32,
    pub rot: Quat,
    pub vel: V3,
    pub pad1: f32,
    pub spin: V3,
    pub pad2: f32,
}

#[repr(C)]
#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Aabb {
    pub min: V3,
    pub pad0: f32,
    pub max: V3,
    pub pad1: f32,
}

/// A spring between two bodies, for soft creatures.
#[repr(C)]
#[derive(Clone, Copy, Debug, Default)]
pub struct Link {
    pub a: u32,
    pub b: u32,
    pub rest: f32,
    pub compliance: f32,
}

/// Advances one ragdoll by one tick. `water` is the height of the water surface.
pub fn step(bodies: &[Body], s: &mut [State], links: &[Link], boxes: &[Aabb], substeps: u32, water: f32) {
    let n = bodies.len();
    let h = TICK / substeps as f32;
    let mut prev = [State::default(); MAX_BODIES];
    // Direction of the hardest contact and the speed into it before the contact.
    let mut contact = [(V3::default(), 0.0f32); MAX_BODIES];

    for _ in 0..substeps {
        for i in 0..n {
            let b = &mut s[i];
            prev[i] = *b;
            let half = bodies[i].half.y.max(0.05);
            let wet = ((water - b.pos.y + half) / (2.0 * half)).clamp(0.0, 1.0);
            b.vel.y -= GRAVITY * h * (1.0 - 1.05 * wet);
            b.vel = b.vel * (1.0 - 3.0 * wet * h);
            b.spin = b.spin * (1.0 - 3.0 * wet * h);
            b.pos = b.pos + b.vel * h;
            b.rot = b.rot.nudge(b.spin * h);
        }
        for l in links {
            let (a, b) = (l.a as usize, l.b as usize);
            let d = s[b].pos - s[a].pos;
            let len = d.len().max(1e-6);
            let (wa, wb) = (bodies[a].inv_mass, bodies[b].inv_mass);
            let push = d * ((len - l.rest) / (len * (wa + wb + l.compliance / (h * h))));
            s[a].pos = s[a].pos + push * wa;
            s[b].pos = s[b].pos - push * wb;
        }
        for i in 0..n {
            if bodies[i].parent >= 0 {
                limit(bodies, s, i, h);
                joint(bodies, s, i);
            }
        }
        for i in 0..n {
            contact[i] = collide(&bodies[i], &mut s[i], &prev[i], boxes);
        }
        for i in 0..n {
            let b = &mut s[i];
            b.vel = (b.pos - prev[i].pos) * (1.0 / h);
            let turned = b.rot * prev[i].rot.conj();
            let way = if turned.w < 0.0 { -1.0 } else { 1.0 };
            b.spin = turned.v * (2.0 * way / h);
            let (normal, into) = contact[i];
            if into >= 0.0 {
                // Keeps the push out of a block from becoming a jump.
                let away = b.vel.dot(normal);
                b.vel = b.vel - normal * (away - (into * BOUNCE).max(0.25)).max(0.0);
            }
            b.vel = (b.vel * (1.0 - 0.2 * h)).shorten(MAX_SPEED);
            b.spin = (b.spin * (1.0 - 1.5 * h)).shorten(MAX_SPIN);
        }
        for i in 0..n {
            if bodies[i].parent >= 0 {
                // Limp muscles still resist a little.
                let p = bodies[i].parent as usize;
                let (wp, wi) = (bodies[p].inv_mass, bodies[i].inv_mass);
                let rel = (s[i].spin - s[p].spin) * (6.0 * h / (wp + wi));
                s[i].spin = s[i].spin - rel * wi;
                s[p].spin = s[p].spin + rel * wp;
            }
        }
        for l in links {
            let (a, b) = (l.a as usize, l.b as usize);
            let axis = (s[b].pos - s[a].pos).unit_or(v(0.0, 1.0, 0.0));
            let pull = axis * ((s[b].vel - s[a].vel).dot(axis) * h);
            s[a].vel = s[a].vel + pull;
            s[b].vel = s[b].vel - pull;
        }
    }
}

/// Inverse inertia of a solid box applied to a world-space vector.
/// Counts thin boxes as 0.2 wide: lighter ones tremble between the floor and their joint.
pub fn inv_inertia(b: &Body, rot: Quat, r: V3) -> V3 {
    let half = b.half.max(v(0.1, 0.1, 0.1));
    let sq = half.times(half);
    let k = 3.0 * b.inv_mass;
    let i = v(k / (sq.y + sq.z), k / (sq.x + sq.z), k / (sq.x + sq.y));
    rot.turn(rot.conj().turn(r).times(i))
}

fn shove(b: &Body, s: &mut State, r: V3, p: V3) {
    s.pos = s.pos + p * b.inv_mass;
    s.rot = s.rot.nudge(inv_inertia(b, s.rot, r.cross(p)));
}

/// How easily the point `r` of a body moves along `n`.
fn give(b: &Body, rot: Quat, r: V3, n: V3) -> f32 {
    let arm = r.cross(n);
    b.inv_mass + arm.dot(inv_inertia(b, rot, arm))
}

fn joint(bodies: &[Body], s: &mut [State], i: usize) {
    let (b, p) = (&bodies[i], bodies[i].parent as usize);
    let rp = s[p].rot.turn(b.on_parent);
    let ri = s[i].rot.turn(b.on_self);
    let gap = (s[p].pos + rp) - (s[i].pos + ri);
    let len = gap.len();
    if len < 1e-6 {
        return;
    }
    let n = gap * (1.0 / len);
    let force = n * (len / (give(&bodies[p], s[p].rot, rp, n) + give(b, s[i].rot, ri, n)));
    shove(b, &mut s[i], ri, force);
    shove(&bodies[p], &mut s[p], rp, -force);
}

fn limit(bodies: &[Body], s: &mut [State], i: usize, h: f32) {
    let (b, p) = (&bodies[i], bodies[i].parent as usize);
    let angles = (s[p].rot.conj() * s[i].rot * b.rest.conj()).log();
    let fix = (angles.max(b.lo).min(b.hi) - angles).shorten(60.0 * h);
    let len = fix.len();
    if len < 1e-6 {
        return;
    }
    let n = s[p].rot.turn(fix * (1.0 / len));
    let (ip, ii) = (inv_inertia(&bodies[p], s[p].rot, n), inv_inertia(b, s[i].rot, n));
    let k = len / (n.dot(ip) + n.dot(ii));
    s[i].rot = s[i].rot.nudge(ii * k);
    s[p].rot = s[p].rot.nudge(-ip * k);
}

/// Corner `k` of a box; 8 to 11 are the middles of its long edges.
fn sample(half: V3, k: usize) -> V3 {
    let sign = |bit: usize| if k & bit != 0 { 1.0 } else { -1.0 };
    if k < 8 {
        v(half.x * sign(1), half.y * sign(2), half.z * sign(4))
    } else if half.x >= half.y && half.x >= half.z {
        v(0.0, half.y * sign(1), half.z * sign(2))
    } else if half.y >= half.z {
        v(half.x * sign(1), 0.0, half.z * sign(2))
    } else {
        v(half.x * sign(1), half.y * sign(2), 0.0)
    }
}

fn collide(b: &Body, s: &mut State, prev: &State, boxes: &[Aabb]) -> (V3, f32) {
    let mut contact = (V3::default(), -1.0);
    for a in boxes {
        let near = s.pos.max(a.min).min(a.max) - s.pos;
        if near.dot(near) > b.radius * b.radius {
            continue;
        }
        for k in 0..12 {
            let local = sample(b.half, k);
            let r = s.rot.turn(local);
            let p = s.pos + r;
            let (low, high) = (p - a.min, a.max - p);
            let inside = low.min(high);
            if inside.x <= 0.0 || inside.y <= 0.0 || inside.z <= 0.0 {
                continue;
            }
            let before = prev.pos + prev.rot.turn(local);
            let (n, depth) = way_out(low, high, before - a.min, a.max - before);
            let force = n * (depth.min(0.05) / give(b, s.rot, r, n));
            shove(b, s, r, force);

            let slid = s.pos + s.rot.turn(local) - before;
            let slid = slid - n * slid.dot(n);
            let far = slid.len();
            if far > 1e-6 {
                let t = slid * (-1.0 / far);
                let r = s.rot.turn(local);
                let hold = t * (far.min(FRICTION * depth) / give(b, s.rot, r, t));
                shove(b, s, r, hold);
            }
            let into = (-prev.vel.dot(n)).max(0.0);
            if into > contact.1 {
                contact = (n, into);
            }
        }
    }
    contact
}

/// The face to leave a block through: the one the point came in by, or else the nearest.
/// Limbs that start inside the floor, like a ghast's tentacles, must come up and not fall through.
fn way_out(low: V3, high: V3, low_before: V3, high_before: V3) -> (V3, f32) {
    let faces = [
        (v(0.0, 1.0, 0.0), high.y, high_before.y),
        (v(0.0, -1.0, 0.0), low.y, low_before.y),
        (v(1.0, 0.0, 0.0), high.x, high_before.x),
        (v(-1.0, 0.0, 0.0), low.x, low_before.x),
        (v(0.0, 0.0, 1.0), high.z, high_before.z),
        (v(0.0, 0.0, -1.0), low.z, low_before.z),
    ];
    let mut best = (faces[0].0, faces[0].1);
    let mut best_score = f32::MAX;
    for (n, depth, before) in faces {
        let score = if before <= 0.0 {
            depth - 1000.0
        } else if n.y > 0.0 {
            depth * 0.5
        } else if n.y < 0.0 {
            depth + 1000.0
        } else {
            depth
        };
        if score < best_score {
            best_score = score;
            best = (n, depth);
        }
    }
    best
}

/// Joins neighbouring block boxes, so bodies don't catch on the seams of a flat floor.
pub fn merge_boxes(boxes: &mut Vec<Aabb>) {
    for axis in 0..3 {
        let (u, w) = ((axis + 1) % 3, (axis + 2) % 3);
        let key = |a: &Aabb| {
            let (lo, hi) = (a.min.array(), a.max.array());
            [lo[u], hi[u], lo[w], hi[w], lo[axis]]
        };
        boxes.sort_by(|a, b| key(a).partial_cmp(&key(b)).unwrap_or(std::cmp::Ordering::Equal));
        let mut joined: Vec<Aabb> = Vec::with_capacity(boxes.len());
        for b in boxes.drain(..) {
            if let Some(last) = joined.last_mut() {
                if key(last)[..4] == key(&b)[..4] && b.min.array()[axis] <= last.max.array()[axis] + 1e-4 {
                    last.max = last.max.max(b.max);
                    continue;
                }
            }
            joined.push(b);
        }
        *boxes = joined;
    }
}
