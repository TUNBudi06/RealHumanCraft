//! Turns the model parts Java found, plus the skeleton file's wishes, into a ragdoll.

use crate::solver::{ease, turned, Body, Link, State, MAX_BODIES};
use rhc_core::math::{v, Quat, V3};

/// Floats before the parts; must match Ragdoll.java.
pub const HEADER: usize = 19;
/// The fastest, in blocks per second, that whatever is no blast sends a body up and along.
const THROWN_UP: f32 = 1.0;
const THROWN_AWAY: f32 = 3.5;
/// Floats per part.
pub const PART: usize = 44;

const LOOSE: u32 = 1;
const SOFT: u32 = 2;
const LISTED: u32 = 1;
const RIGID: u32 = 2;
const LIMITED: u32 = 4;
/// The bits above say which limb a part is: 1 head, 2 torso, 3 and 4 right and left arm, 5 and 6 right and left leg.
const ROLE_AT: u32 = 3;
/// The model draws the lower half of a limb as a part of its own.
const LOWER: u32 = 64;

/// Joint range, in radians, for parts no skeleton file describes.
const DEFAULT_LIMIT: f32 = 0.7;
/// Unlisted parts smaller than this share of the whole body stay stuck to their neighbour.
const TINY: f32 = 0.015;

#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub enum Limb {
    #[default]
    Other,
    Head,
    Torso,
    Arm,
    Leg,
}

/// Which part of a creature a body is, so that muscles know what to do with it.
#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Role {
    pub limb: Limb,
    pub left: bool,
    pub lower: bool,
}

impl Role {
    fn read(flags: u32) -> Role {
        let which = flags >> ROLE_AT & 7;
        let limb = match which {
            1 => Limb::Head,
            2 => Limb::Torso,
            3 | 4 => Limb::Arm,
            5 | 6 => Limb::Leg,
            _ => Limb::Other,
        };
        Role { limb, left: which == 4 || which == 6, lower: flags & LOWER != 0 }
    }
}

pub struct Rig {
    pub bodies: Vec<Body>,
    /// Parallel to the bodies.
    pub roles: Vec<Role>,
    pub states: Vec<State>,
    pub links: Vec<Link>,
    /// The body each part follows. A bent part's lower half is the next body.
    pub part_body: Vec<usize>,
}

#[derive(Clone)]
struct Part {
    pos: V3,
    rot: Quat,
    neutral: Quat,
    half: V3,
    pivot: V3,
    /// Direction of the part's own y axis and where its cubes start and end along it.
    down: V3,
    columns: [V3; 4],
    ancestor: usize,
    parent: usize,
    share: f32,
    flags: u32,
    lo: V3,
    hi: V3,
    bend: f32,
    bend_lo: V3,
    bend_hi: V3,
    /// The part this one is glued to, itself if it is a body.
    host: usize,
}

const NONE: usize = usize::MAX;

fn index(f: f32) -> usize {
    if f >= 0.0 {
        f as usize
    } else {
        NONE
    }
}

/// Splits a possibly mirrored, skewed or scaled matrix into a rotation and its column lengths.
fn frame(x: V3, y: V3, z: V3) -> (Quat, V3) {
    let size = v(x.len(), y.len(), z.len());
    let y1 = y.unit_or(v(0.0, 1.0, 0.0));
    let x1 = (x - y1 * x.dot(y1)).unit_or(if y1.x.abs() < 0.9 {
        (v(1.0, 0.0, 0.0) - y1 * y1.x).unit_or(y1)
    } else {
        (v(0.0, 0.0, 1.0) - y1 * y1.z).unit_or(y1)
    });
    // Boxes are symmetric, so a mirrored part can use the unmirrored frame.
    (Quat::from_axes(x1, y1, x1.cross(y1)), size)
}

fn read(p: &[f32]) -> Part {
    let c = [V3::from(&p[0..]), V3::from(&p[3..]), V3::from(&p[6..]), V3::from(&p[9..])];
    let (min, max) = (V3::from(&p[21..]), V3::from(&p[24..]));
    let mid = (min + max) * 0.5;
    let (rot, size) = frame(c[0], c[1], c[2]);
    let (neutral, _) = frame(V3::from(&p[12..]), V3::from(&p[15..]), V3::from(&p[18..]));
    let rad = std::f32::consts::PI / 180.0;
    Part {
        pos: c[3] + c[0] * mid.x + c[1] * mid.y + c[2] * mid.z,
        rot,
        neutral,
        half: ((max - min) * 0.5).times(size).max(v(0.01, 0.01, 0.01)),
        pivot: c[3],
        down: c[1].unit_or(v(0.0, -1.0, 0.0)),
        columns: c,
        ancestor: index(p[27]),
        parent: index(p[28]),
        share: p[29].max(0.0),
        flags: p[30] as u32,
        lo: V3::from(&p[31..]) * rad,
        hi: V3::from(&p[34..]) * rad,
        bend: p[37],
        bend_lo: V3::from(&p[38..]) * rad,
        bend_hi: V3::from(&p[41..]) * rad,
        host: 0,
    }
}

impl Part {
    fn volume(&self) -> f32 {
        self.half.x * self.half.y * self.half.z * 8.0
    }
    /// The point of this box closest to `p`.
    fn closest(&self, p: V3) -> V3 {
        let local = self.rot.conj().turn(p - self.pos);
        self.pos + self.rot.turn(local.max(-self.half).min(self.half))
    }
    fn same_place(&self, o: &Part) -> bool {
        self.columns.iter().zip(&o.columns).all(|(a, b)| (*a - *b).len() < 1e-3)
            && (self.pos - o.pos).len() < 0.5 * self.half.len().min(o.half.len())
    }
}

/// The speed a body goes down with. Minecraft's knockback is a hop upwards, which carries a limp body through the
/// air: a blow only pushes a person back a step or two or drops them, and only a blast (kind 2) throws.
fn thrown(mut velocity: V3, kind: u32) -> V3 {
    if kind != 2 {
        velocity.y = velocity.y.min(THROWN_UP);
        let flat = velocity.x.hypot(velocity.z);
        if flat > THROWN_AWAY {
            velocity.x *= THROWN_AWAY / flat;
            velocity.z *= THROWN_AWAY / flat;
        }
    }
    velocity
}

/// Returns `None` for input that describes no usable body.
pub fn build(data: &[f32]) -> Option<Rig> {
    if data.len() < HEADER || data.iter().any(|f| !f.is_finite()) {
        return None;
    }
    let count = data[0] as usize;
    if count == 0 || data.len() < HEADER + count * PART {
        return None;
    }
    let flags = data[3] as u32;
    let mut parts: Vec<Part> = data[HEADER..].chunks_exact(PART).take(count).map(read).collect();
    let mass = rhc_core::bodies::mass(data[1], data[2]).clamp(0.3, 200_000.0);
    let velocity = thrown(V3::from(&data[4..]) * 20.0, data[7] as u32);

    let biggest = (0..count).max_by(|&a, &b| parts[a].volume().total_cmp(&parts[b].volume()))?;
    let mut rig = if flags & SOFT != 0 {
        soft(&around(&parts, biggest), mass, count)
    } else {
        let root = match index(data[15]) {
            r if r < count => r,
            _ => biggest,
        };
        glue(&mut parts, root);
        jointed(&parts, root, mass, flags & LOOSE != 0)
    };
    for s in &mut rig.states {
        s.vel = velocity;
    }
    if flags & LOOSE != 0 {
        let middle = rig.states[0].pos;
        for s in &mut rig.states {
            s.vel = s.vel + (s.pos - middle).shorten(1.0) * 1.5;
        }
    }
    // Someone whose knees gave way goes on tipping over: the higher a part, the faster.
    let topple = V3::from(&data[16..]);
    for s in &mut rig.states {
        s.vel = s.vel + topple * s.pos.y.clamp(0.0, 3.0);
    }
    hit(&mut rig, mass, data);
    Some(rig)
}

/// Decides which parts are bodies of their own and which just ride along.
fn glue(parts: &mut [Part], root: usize) {
    let n = parts.len();
    let total: f32 = parts.iter().map(Part::volume).sum();
    for i in 0..n {
        parts[i].host = i;
        if i == root {
            continue;
        }
        // An overlay such as a hat or sleeve lies exactly over the part it covers.
        if let Some(under) = (0..n).find(|&j| (j < i || j == root) && parts[j].host == j && parts[i].same_place(&parts[j])) {
            parts[i].host = under;
            continue;
        }
        let p = &parts[i];
        if p.flags & RIGID != 0 || (p.flags & LISTED == 0 && p.volume() < TINY * total) {
            parts[i].host = NONE;
        }
    }
    let mut own: Vec<usize> = (0..n).filter(|&i| parts[i].host == i).collect();
    let slots = |parts: &[Part], own: &[usize]| own.iter().map(|&i| 1 + (parts[i].bend > 0.0) as usize).sum::<usize>();
    while slots(parts, &own) > MAX_BODIES {
        let Some(k) = (0..own.len()).filter(|&k| own[k] != root).min_by(|&a, &b| parts[own[a]].volume().total_cmp(&parts[own[b]].volume()))
        else {
            break;
        };
        parts[own[k]].host = NONE;
        own.remove(k);
    }
    for i in 0..n {
        if parts[i].host == NONE {
            parts[i].host = neighbour(parts, i, &own);
        }
    }
    // An overlay may cover a part that was glued to something else afterwards.
    for i in 0..n {
        parts[i].host = parts[parts[i].host].host;
    }
}

/// The body among `candidates` that part `i` hangs from.
fn neighbour(parts: &[Part], i: usize, candidates: &[usize]) -> usize {
    let mut up = if parts[i].parent < parts.len() { parts[i].parent } else { parts[i].ancestor };
    for _ in 0..parts.len() {
        if up >= parts.len() {
            break;
        }
        if up != i && candidates.contains(&up) {
            return up;
        }
        up = parts[up].ancestor;
    }
    let far = |j: usize| (parts[j].closest(parts[i].pivot) - parts[i].pivot).len();
    candidates.iter().copied().filter(|&j| j != i).min_by(|&a, &b| far(a).total_cmp(&far(b))).unwrap_or(candidates[0])
}

fn jointed(parts: &[Part], root: usize, mass: f32, loose: bool) -> Rig {
    let own: Vec<usize> = (0..parts.len()).filter(|&i| parts[i].host == i).collect();

    // Listed shares are percent of the whole; the rest is split by volume.
    let listed: f32 = own.iter().map(|&i| parts[i].share).sum();
    let unlisted: f32 = own.iter().filter(|&&i| parts[i].share == 0.0).map(|&i| parts[i].volume()).sum();
    let left = if unlisted > 0.0 { (100.0 - listed).max(10.0) } else { 0.0 };
    let weight = |i: usize| {
        let share = if parts[i].share > 0.0 { parts[i].share } else { left * parts[i].volume() / unlisted };
        // A very light limb on a heavy body makes joints jittery.
        mass * (share / (listed + left)).max(0.01)
    };

    let mut rig = Rig { bodies: vec![], roles: vec![], states: vec![], links: vec![], part_body: vec![0; parts.len()] };
    let mut slot = vec![NONE; parts.len()];
    let mut placed: Vec<usize> = vec![];
    let mut waiting: Vec<usize> = own.iter().copied().filter(|&i| i != root).collect();
    let mut next = (root, NONE);
    loop {
        let (i, parent) = next;
        slot[i] = rig.bodies.len();
        place(&mut rig, &parts[i], weight(i), (parent != NONE).then(|| (&parts[parent], slot[parent])));
        placed.push(i);

        // Grow outwards from the root, nearest part first, so necks and tails become chains.
        let mut best = f32::MAX;
        let mut pick = NONE;
        for (k, &w) in waiting.iter().enumerate() {
            let wish = parts[w].parent;
            if wish < parts.len()
                && wish != w
                && slot[parts[wish].host] == NONE
                && waiting.contains(&parts[wish].host)
                && parts[wish].host != w
            {
                continue;
            }
            let p = neighbour(parts, w, &placed);
            let far = (parts[p].closest(parts[w].pivot) - parts[w].pivot).len();
            if far < best {
                best = far;
                pick = k;
                next = (w, if loose { NONE } else { p });
            }
        }
        if pick == NONE {
            // Two parts that name each other as parent: hang the first one from the root.
            if waiting.is_empty() {
                break;
            }
            pick = 0;
            next = (waiting[0], if loose { NONE } else { root });
        }
        waiting.remove(pick);
    }
    for i in 0..parts.len() {
        rig.part_body[i] = slot[parts[i].host];
    }
    rig
}

/// How far a joint goes when no skeleton file says so, as the server's own bodies have none. In radians.
fn natural(role: Role) -> (V3, V3) {
    let (lo, hi) = match (role.limb, role.lower) {
        (Limb::Other, _) => {
            let any = v(DEFAULT_LIMIT, DEFAULT_LIMIT, DEFAULT_LIMIT);
            return (-any, any);
        }
        (Limb::Head, _) => (v(-30.0, -50.0, -25.0), v(35.0, 50.0, 25.0)),
        (Limb::Torso, _) => (v(-55.0, -20.0, -15.0), v(15.0, 20.0, 15.0)),
        (Limb::Arm, false) => (v(-160.0, -50.0, -20.0), v(60.0, 50.0, 110.0)),
        (Limb::Arm, true) => (v(-140.0, 0.0, 0.0), v(0.0, 0.0, 0.0)),
        (Limb::Leg, false) => (v(-110.0, -25.0, -10.0), v(30.0, 25.0, 45.0)),
        (Limb::Leg, true) => (v(0.0, 0.0, 0.0), v(130.0, 0.0, 0.0)),
    };
    let rad = std::f32::consts::PI / 180.0;
    if role.left {
        (v(lo.x, -hi.y, -hi.z) * rad, v(hi.x, -lo.y, -lo.z) * rad)
    } else {
        (lo * rad, hi * rad)
    }
}

fn place(rig: &mut Rig, p: &Part, mass: f32, parent: Option<(&Part, usize)>) {
    let mut half = p.half;
    let mut pos = p.pos;
    let bent = p.bend > 0.0 && p.bend < 1.0;
    if bent {
        half.y *= p.bend;
        pos = p.pos - p.down * (p.half.y - half.y);
    }
    let mut body =
        Body { half, inv_mass: 1.0 / (if bent { mass * p.bend } else { mass }), parent: -1, radius: half.len(), ..Body::default() };
    if let Some((pp, mut slot)) = parent {
        // What hangs from a part that bends belongs to its nearer half: legs to the hips, arms to the chest.
        let far = |k: usize| {
            let (b, s) = (&rig.bodies[k], &rig.states[k]);
            let local = s.rot.conj().turn(p.pivot - s.pos);
            (local - local.max(-b.half).min(b.half)).len()
        };
        if pp.bend > 0.0 && pp.bend < 1.0 && far(slot + 1) < far(slot) - 1e-4 {
            slot += 1;
        }
        let whole = Part { pos, half, ..p.clone() };
        // Some models rotate a part about a point outside it; the joint belongs on the part.
        let near = whole.closest(p.pivot);
        let at = if (near - p.pivot).len() < 0.3 * half.len() { p.pivot } else { whole.closest(pp.pos) };
        let ps = &rig.states[slot];
        body.parent = slot as i32;
        body.on_parent = ps.rot.conj().turn(at - ps.pos);
        body.on_self = p.rot.conj().turn(at - pos);
        body.rest = pp.neutral.conj() * p.neutral;
        (body.lo, body.hi) = if p.flags & LIMITED != 0 { (p.lo, p.hi) } else { natural(Role::read(p.flags)) };
        // A pose the living creature was in must not snap back at the moment of death.
        let start = (ps.rot.conj() * p.rot * body.rest.conj()).log();
        (body.lo, body.hi) = (body.lo.min(start), body.hi.max(start));
    }
    let role = Role::read(p.flags);
    rig.bodies.push(body);
    rig.roles.push(role);
    rig.states.push(State { pos, rot: p.rot, ..State::default() });

    if bent {
        let lower = v(p.half.x, p.half.y - half.y, p.half.z);
        rig.bodies.push(Body {
            half: lower,
            inv_mass: 1.0 / (mass * (1.0 - p.bend)),
            on_parent: v(0.0, half.y, 0.0),
            parent: rig.bodies.len() as i32 - 1,
            on_self: v(0.0, -lower.y, 0.0),
            radius: lower.len(),
            lo: p.bend_lo,
            hi: p.bend_hi,
            ..Body::default()
        });
        rig.roles.push(Role { lower: true, ..role });
        rig.states.push(State { pos: pos + p.down * (half.y + lower.y), rot: p.rot, ..State::default() });
    }
}

/// Part `i` grown to hold every other part: a magma cube is a stack of slabs.
fn around(parts: &[Part], i: usize) -> Part {
    let mut whole = parts[i].clone();
    let (mut lo, mut hi) = (-whole.half, whole.half);
    for p in parts {
        for k in 0..8 {
            let sign = |bit: usize| if k & bit != 0 { 1.0 } else { -1.0 };
            let corner = p.pos + p.rot.turn(v(p.half.x * sign(1), p.half.y * sign(2), p.half.z * sign(4)));
            let local = parts[i].rot.conj().turn(corner - parts[i].pos);
            (lo, hi) = (lo.min(local), hi.max(local));
        }
    }
    whole.half = (hi - lo) * 0.5;
    whole.pos = whole.pos + whole.rot.turn((lo + hi) * 0.5);
    whole
}

/// Eight weights at the corners, sprung against each other.
fn soft(p: &Part, mass: f32, parts: usize) -> Rig {
    let size = p.half.x.min(p.half.y).min(p.half.z) * 0.12;
    let m = mass / 8.0;
    let mut rig = Rig { bodies: vec![], roles: vec![], states: vec![], links: vec![], part_body: vec![0; parts] };
    for k in 0..8 {
        let sign = |bit: usize| if k & bit != 0 { 1.0 } else { -1.0 };
        let half = v(size, size, size);
        let inner = p.half - half;
        rig.bodies.push(Body { half, inv_mass: 1.0 / m, parent: -1, radius: half.len(), ..Body::default() });
        rig.roles.push(Role::default());
        rig.states.push(State {
            pos: p.pos + p.rot.turn(v(inner.x * sign(1), inner.y * sign(2), inner.z * sign(4))),
            rot: p.rot,
            ..State::default()
        });
    }
    for a in 0..8u32 {
        for b in a + 1..8 {
            let rest = (rig.states[a as usize].pos - rig.states[b as usize].pos).len();
            // About two wobbles a second, whatever the creature weighs.
            rig.links.push(Link { a, b, rest, compliance: 1.0 / (m * 160.0) });
        }
    }
    rig
}

/// Applies the killing blow.
fn hit(rig: &mut Rig, mass: f32, data: &[f32]) {
    let (origin, dir, damage) = (V3::from(&data[8..]), V3::from(&data[11..]), data[14].clamp(0.0, 100.0));
    match data[7] as u32 {
        1 => {
            let dir = dir.unit_or(v(0.0, 0.0, 1.0));
            // The body whose centre passes closest to the line of the blow, relative to its size.
            let miss = |i: usize| {
                let to = rig.states[i].pos - origin;
                (to - dir * to.dot(dir)).len() / rig.bodies[i].radius
            };
            let Some(i) = (0..rig.bodies.len()).min_by(|&a, &b| miss(a).total_cmp(&miss(b))) else { return };
            let to = rig.states[i].pos - origin;
            let r = (origin + dir * to.dot(dir) - rig.states[i].pos).shorten(rig.bodies[i].radius);
            let force = dir * (9.0 * damage).min(6.0 * mass);
            // Half goes into the part that was hit, half through it into the rest.
            let b = &rig.bodies[i];
            let s = &mut rig.states[i];
            s.vel = s.vel + (force * (0.5 * b.inv_mass)).shorten(9.0);
            s.spin = s.spin + turned(ease(b), s.rot, r.cross(force * 0.5)).shorten(12.0);
            for s in &mut rig.states {
                s.vel = s.vel + force * (0.5 / mass);
            }
        }
        2 => {
            for s in &mut rig.states {
                let away = s.pos - origin;
                let speed = (damage * 0.6 / (1.0 + away.len())).min(14.0);
                s.vel = s.vel + (away.unit_or(v(0.0, 1.0, 0.0)) + v(0.0, 0.4, 0.0)) * speed;
            }
        }
        _ => {}
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_blow_never_flings_and_a_blast_does() {
        let hit = v(6.0, 8.0, 8.0);
        let blow = thrown(hit, 1);
        assert!(blow.y <= THROWN_UP && blow.x.hypot(blow.z) <= THROWN_AWAY + 1e-4);
        assert_eq!(thrown(hit, 2).y, 8.0);
        // Falling stays as fast as it was.
        assert_eq!(thrown(v(0.0, -20.0, 0.0), 0).y, -20.0);
    }
}
