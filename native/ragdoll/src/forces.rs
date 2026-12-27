//! What acts on a ragdoll besides gravity and blocks: its own dying muscles, hands that hold it, water that carries it,
//! people who walk into it, other ragdolls. All of it changes speeds and joint limits before a tick, so the solver and
//! its two versions for graphics cards need to know nothing about it.

use crate::rig::Role;
use crate::solver::{ease, turned, Body, State, TICK};
use crate::tuning::*;
use rhc_core::math::{v, V3};

/// Floats per ragdoll before its grips, shoves and boxes; per grip; per shove. Must match Orders.java.
pub const ORDERS: usize = 17;
pub const GRIP: usize = 5;
pub const SHOVE: usize = 8;

/// What the muscles try to do. The numbers must match Ragdoll.Act.
#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub enum Act {
    #[default]
    None,
    /// Arms forward against the fall, chin on the chest. Legs stay limp, so it suits a cut spine too.
    Guard,
    /// A hand on the part that hurts.
    Clutch,
    /// Rolled up around the belly.
    Curl,
    /// All muscles jerk against each other.
    Seize,
    /// Thrashing about in water.
    Flail,
    /// Slowly moving in pain.
    Writhe,
    /// Stretched out, as someone on a shoulder or a stretcher is held.
    Hang,
}

impl Act {
    fn read(f: f32) -> Act {
        use Act::*;
        [None, Guard, Clutch, Curl, Seize, Flail, Writhe, Hang].get(f as usize).copied().unwrap_or_default()
    }
}

/// A hand on one body that pulls it to a place.
#[derive(Clone, Copy)]
pub struct Grip {
    body: usize,
    to: V3,
    strength: f32,
}

/// Someone upright, or a fist, that moves through the place where the ragdoll is.
#[derive(Clone, Copy)]
pub struct Shove {
    feet: V3,
    radius: f32,
    height: f32,
    speed: V3,
}

/// Everything Java says about one ragdoll for the next tick.
#[derive(Default)]
pub struct Orders {
    pub distance: f32,
    pub water: f32,
    /// How fast the water flows, and how fast full lungs and clothes pull the body down.
    flow: V3,
    sink: f32,
    /// Its origin, seen from the point all ragdolls share.
    pub place: V3,
    pub stiff: f32,
    act: Act,
    strength: f32,
    /// The body that hurts.
    wound: Option<usize>,
    /// One bit for each body whose bone is broken.
    pub broken: u32,
    grips: Vec<Grip>,
    shoves: Vec<Shove>,
}

impl Orders {
    /// Reads one ragdoll's numbers; returns its id, the orders, the number of boxes and what follows.
    pub fn read(input: &[f32]) -> Option<(u32, Orders, f32, &[f32])> {
        let (o, rest) = input.split_at_checked(ORDERS)?;
        let (grips, rest) = rest.split_at_checked(o[14] as usize * GRIP)?;
        let (shoves, rest) = rest.split_at_checked(o[15] as usize * SHOVE)?;
        let orders = Orders {
            distance: o[1],
            water: o[2],
            flow: v(o[3], 0.0, o[4]),
            sink: o[5],
            place: V3::from(&o[6..]),
            stiff: o[9].clamp(0.0, 1.0),
            act: Act::read(o[10]),
            strength: o[11].clamp(0.0, 1.0),
            wound: (o[12] >= 0.0).then_some(o[12] as usize),
            broken: o[13] as u32,
            grips: grips.chunks_exact(GRIP).map(|g| Grip { body: g[0] as usize, to: V3::from(&g[1..]), strength: g[4] }).collect(),
            shoves: shoves
                .chunks_exact(SHOVE)
                .map(|s| Shove { feet: V3::from(s), radius: s[3], height: s[4], speed: V3::from(&s[5..]) })
                .collect(),
        };
        Some((o[0] as u32, orders, o[16], rest))
    }
}

/// The bodies of one ragdoll, for the functions below.
pub struct Limbs<'a> {
    pub bodies: &'a [Body],
    pub roles: &'a [Role],
    pub states: &'a mut [State],
    /// Ticks since it fell, and a number that makes each one move differently.
    pub age: u32,
    pub seed: u32,
}

/// Applies all orders to the speeds. Returns true when the ragdoll may not sleep because of them.
pub fn apply(limbs: &mut Limbs, orders: &Orders) -> bool {
    if orders.stiff > 0.0 {
        // The limits alone give way a little under the weight of a lifted body.
        (0..limbs.bodies.len()).filter(|i| limbs.bodies[*i].parent >= 0).for_each(|i| {
            let middle = (limbs.bodies[i].lo + limbs.bodies[i].hi) * 0.5;
            flex(limbs, i, middle, orders.stiff);
        });
    }
    let mut busy = muscles(limbs, orders);
    busy |= water(limbs, orders);
    for shove in &orders.shoves {
        busy |= shoved(limbs, shove);
    }
    for grip in &orders.grips {
        busy |= gripped(limbs, grip);
    }
    busy
}

fn muscles(limbs: &mut Limbs, orders: &Orders) -> bool {
    if orders.act == Act::None || orders.strength < LIMP {
        return false;
    }
    let time = limbs.age as f32 * TICK + limbs.seed as f32 * 1.7;
    for i in 0..limbs.bodies.len() {
        if limbs.bodies[i].parent < 0 {
            continue;
        }
        if let Some(degrees) = wish(orders.act, limbs.roles[i], time) {
            flex(limbs, i, degrees * (std::f32::consts::PI / 180.0), orders.strength);
        }
    }
    if orders.act == Act::Clutch {
        if let Some(wound) = orders.wound.filter(|w| *w < limbs.bodies.len()) {
            clutch(limbs, wound, orders.strength);
        }
    }
    true
}

/// The angles of a joint that an act wants, for the right side; `None` leaves the joint limp.
fn wish(act: Act, role: Role, time: f32) -> Option<V3> {
    let Role { limb, left, lower } = role;
    // Left and right take turns.
    let phase = time + if left { 1.9 } else { 0.0 } + if lower { 0.6 } else { 0.0 };
    let wave = |speed: f32| (phase * speed).sin();
    use crate::rig::Limb::*;
    let angles = match (act, limb, lower) {
        (Act::None, ..) | (_, Other, _) => return None,
        (Act::Guard, Arm, false) => v(-85.0, 0.0, 18.0),
        (Act::Guard, Arm, true) => v(-35.0, 0.0, 0.0),
        (Act::Guard, Head, _) => v(28.0, 0.0, 0.0),
        (Act::Clutch, Head, _) => v(30.0, 0.0, 0.0),
        (Act::Clutch, Torso, true) => v(-25.0, 0.0, 0.0),
        (Act::Clutch, Leg, false) => v(-30.0 + 12.0 * wave(2.0), 0.0, 4.0),
        (Act::Clutch, Leg, true) => v(40.0, 0.0, 0.0),
        (Act::Curl, Head, _) => v(40.0, 0.0, 0.0),
        (Act::Curl, Torso, _) => v(-45.0, 0.0, 0.0),
        (Act::Curl, Arm, false) => v(-45.0 + 5.0 * wave(5.0), 0.0, -15.0),
        (Act::Curl, Arm, true) => v(-110.0, 0.0, 0.0),
        (Act::Curl, Leg, false) => v(-90.0 + 6.0 * wave(4.0), 0.0, 5.0),
        (Act::Curl, Leg, true) => v(105.0, 0.0, 0.0),
        (Act::Seize, Head, _) => v(-28.0 + 14.0 * wave(31.0), 9.0 * wave(27.0), 0.0),
        (Act::Seize, Torso, _) => v(10.0 + 9.0 * wave(29.0), 0.0, 0.0),
        (Act::Seize, Arm, false) => v(-30.0 + 24.0 * wave(33.0), 0.0, 14.0),
        (Act::Seize, Arm, true) => v(-85.0 + 30.0 * wave(35.0), 0.0, 0.0),
        (Act::Seize, Leg, false) => v(-8.0 + 16.0 * wave(30.0), 0.0, 6.0),
        (Act::Seize, Leg, true) => v(16.0 + 16.0 * wave(32.0), 0.0, 0.0),
        (Act::Flail, Head, _) => v(-35.0, 12.0 * wave(3.0), 0.0),
        (Act::Flail, Torso, _) => v(6.0 * wave(5.0), 0.0, 8.0 * wave(3.0)),
        (Act::Flail, Arm, false) => v(-105.0 + 50.0 * wave(9.0), 0.0, 45.0 + 25.0 * wave(7.0)),
        (Act::Flail, Arm, true) => v(-40.0 + 30.0 * wave(9.0), 0.0, 0.0),
        (Act::Flail, Leg, false) => v(-20.0 + 32.0 * wave(8.0), 0.0, 8.0),
        (Act::Flail, Leg, true) => v(38.0 + 30.0 * wave(8.0), 0.0, 0.0),
        (Act::Writhe, Head, _) => v(8.0 + 14.0 * wave(1.6), 25.0 * wave(1.1), 0.0),
        (Act::Writhe, Torso, _) => v(-16.0 + 12.0 * wave(1.3), 0.0, 6.0 * wave(0.9)),
        (Act::Writhe, Arm, false) => v(-35.0 + 22.0 * wave(1.7), 0.0, 8.0),
        (Act::Writhe, Arm, true) => v(-75.0 + 25.0 * wave(1.9), 0.0, 0.0),
        (Act::Writhe, Leg, false) => v(-35.0 + 25.0 * wave(1.4), 0.0, 5.0),
        (Act::Writhe, Leg, true) => v(50.0 + 30.0 * wave(1.5), 0.0, 0.0),
        (Act::Hang, Torso, _) => v(-40.0, 0.0, 0.0),
        _ => return None,
    };
    Some(if left { v(angles.x, -angles.y, -angles.z) } else { angles })
}

/// Turns one joint towards the wanted angles; what one side gains the other loses.
fn flex(limbs: &mut Limbs, i: usize, wanted: V3, strength: f32) {
    let b = &limbs.bodies[i];
    let p = b.parent as usize;
    let (own, other) = (limbs.states[i], limbs.states[p]);
    let angles = (other.rot.conj() * own.rot * b.rest.conj()).log();
    let wanted = wanted.max(b.lo).min(b.hi);
    let turn = other.rot.turn((wanted - angles) * MUSCLE_RATE).shorten(MUSCLE_FASTEST);
    let (wi, wp) = (b.inv_mass, limbs.bodies[p].inv_mass);
    let gain = (turn - (own.spin - other.spin)) * (strength / (wi + wp));
    limbs.states[i].spin = own.spin + gain * wi;
    limbs.states[p].spin = other.spin - gain * wp;
}

/// The nearest hand reaches for the wound and stays there.
fn clutch(limbs: &mut Limbs, wound: usize, strength: f32) {
    let hurt = limbs.roles[wound];
    // The front of the part, where a hand can lie.
    let at = &limbs.states[wound];
    let target = at.pos + at.rot.turn(v(0.0, 0.0, -limbs.bodies[wound].half.z));
    let hand = |i: usize| limbs.states[i].pos + limbs.states[i].rot.turn(v(0.0, limbs.bodies[i].half.y, 0.0));
    let is_hand = |i: usize| {
        let r = limbs.roles[i];
        let last = !limbs.bodies.iter().enumerate().any(|(k, b)| b.parent == i as i32 && limbs.roles[k].limb == crate::rig::Limb::Arm);
        r.limb == crate::rig::Limb::Arm && last && (hurt.limb != crate::rig::Limb::Arm || r.left != hurt.left)
    };
    let away = |i: usize| (hand(i) - target).len();
    let Some(i) = (0..limbs.bodies.len()).filter(|i| is_hand(*i)).min_by(|a, b| away(*a).total_cmp(&away(*b))) else { return };
    let r = hand(i) - limbs.states[i].pos;
    let s = limbs.states[i];
    let wanted = ((target - hand(i)) * HAND_RATE).shorten(HAND_FASTEST) + limbs.states[wound].vel;
    let change = (wanted - (s.vel + s.spin.cross(r))) * (0.6 * strength);
    let b = &limbs.bodies[i];
    let mass = 1.0 / b.inv_mass;
    limbs.states[i].vel = s.vel + change;
    limbs.states[i].spin = s.spin + turned(ease(b), s.rot, r.cross(change * mass)).shorten(6.0);
    // The shoulder pushes back.
    limbs.states[0].vel = limbs.states[0].vel - change * (mass * limbs.bodies[0].inv_mass).min(0.5);
}

fn water(limbs: &mut Limbs, orders: &Orders) -> bool {
    let mut wet = 0.0f32;
    for (s, b) in limbs.states.iter_mut().zip(limbs.bodies) {
        let half = b.half.y.max(0.05);
        let deep = ((orders.water - s.pos.y + half) / (2.0 * half)).clamp(0.0, 1.0);
        let along = v(orders.flow.x - s.vel.x, 0.0, orders.flow.z - s.vel.z);
        if orders.flow != V3::default() {
            s.vel = s.vel + along * (FLOW * deep);
        }
        s.vel.y -= orders.sink * deep * TICK;
        wet = wet.max(deep);
    }
    wet > 0.0 && orders.flow.len() > FLOW_WAKES
}

fn gripped(limbs: &mut Limbs, grip: &Grip) -> bool {
    let Some(s) = limbs.states.get_mut(grip.body) else { return false };
    let wanted = ((grip.to - s.pos) * GRIP_RATE).shorten(GRIP_FASTEST);
    s.vel = s.vel + (wanted - s.vel) * grip.strength.clamp(0.0, 1.0);
    // A hand that holds still doesn't keep the body from resting.
    wanted.len() > 1.0
}

/// A body as a line with a thickness.
fn capsule(b: &Body, s: &State) -> (V3, V3, f32) {
    let h = b.half;
    let (axis, long, thick) = if h.y >= h.x && h.y >= h.z {
        (v(0.0, 1.0, 0.0), h.y, (h.x + h.z) * 0.5)
    } else if h.x >= h.z {
        (v(1.0, 0.0, 0.0), h.x, (h.y + h.z) * 0.5)
    } else {
        (v(0.0, 0.0, 1.0), h.z, (h.x + h.y) * 0.5)
    };
    let along = s.rot.turn(axis) * (long - thick).max(0.0);
    (s.pos - along, s.pos + along, thick)
}

/// The points of two lines where they are nearest to each other.
fn nearest(a: (V3, V3), b: (V3, V3)) -> (V3, V3) {
    let (d1, d2, r) = (a.1 - a.0, b.1 - b.0, a.0 - b.0);
    let (l1, l2, f) = (d1.dot(d1), d2.dot(d2), d2.dot(r));
    let (c, m) = (d1.dot(r), d1.dot(d2));
    let slope = l1 * l2 - m * m;
    let mut x = if slope > 1e-6 { ((m * f - c * l2) / slope).clamp(0.0, 1.0) } else { 0.5 };
    let y = if l2 > 1e-6 { ((m * x + f) / l2).clamp(0.0, 1.0) } else { 0.0 };
    x = if l1 > 1e-6 { ((m * y - c) / l1).clamp(0.0, 1.0) } else { 0.0 };
    (a.0 + d1 * x, b.0 + d2 * y)
}

fn shoved(limbs: &mut Limbs, shove: &Shove) -> bool {
    let up = v(0.0, 1.0, 0.0);
    let line = (shove.feet + up * shove.radius, shove.feet + up * (shove.height - shove.radius).max(shove.radius));
    let mass: f32 = limbs.bodies.iter().map(|b| 1.0 / b.inv_mass).sum();
    let force = (SHOVED_MASS / mass).min(1.0).sqrt();
    let mut touched = false;
    for (s, b) in limbs.states.iter_mut().zip(limbs.bodies) {
        let (from, to, thick) = capsule(b, s);
        let (own, theirs) = nearest((from, to), line);
        let gap = own - theirs;
        let depth = shove.radius + thick - gap.len();
        if depth <= 0.0 {
            continue;
        }
        let aside = v(gap.x, 0.0, gap.z).unit_or(shove.speed.unit_or(v(1.0, 0.0, 0.0)));
        // Standing on someone moves nobody; walking into them does. A fist or foot (a ball) always takes along what it meets.
        let along = if shove.height <= shove.radius * 2.0 { 1.0 } else { shove.speed.dot(aside).max(0.0) / shove.speed.len().max(0.1) };
        let change = aside * (depth * SHOVE_RATE).min(2.0) * force + shove.speed * (SHOVE_SHARE * force * along);
        if change.len() > 0.4 {
            s.vel = s.vel + change;
            touched = true;
        }
    }
    touched
}

/// A body as a line with a thickness, and the ball around it.
pub struct Capsule {
    line: (V3, V3),
    thick: f32,
    middle: V3,
    reach: f32,
}

pub fn capsules(bodies: &[Body], states: &[State], place: V3, out: &mut Vec<Capsule>) {
    out.clear();
    out.extend(bodies.iter().zip(states).map(|(b, s)| {
        let (from, to, thick) = capsule(b, s);
        Capsule { line: (from + place, to + place), thick, middle: s.pos + place, reach: (to - from).len() * 0.5 + thick }
    }));
}

/// One ragdoll among others.
pub struct Neighbour<'a> {
    pub bodies: &'a [Body],
    pub states: &'a mut [State],
    /// Its capsules, all moved to the place that all ragdolls share.
    pub capsules: &'a [Capsule],
    /// Asleep, or on its way to a graphics card.
    pub fixed: bool,
    /// Ticks since it fell.
    pub age: u32,
}

/// Keeps two ragdolls from sinking into each other. Returns true when it was hard enough to wake a sleeper.
pub fn apart(a: &mut Neighbour, b: &mut Neighbour) -> bool {
    let old = (a.age.min(b.age) as f32 - HEAP[0]) / HEAP[1];
    let fastest = APART_FASTEST * (1.0 - old).clamp(HEAP[2], 1.0);
    let mut hard = false;
    for (i, one) in a.capsules.iter().enumerate() {
        for (k, two) in b.capsules.iter().enumerate() {
            let (between, reach) = (two.middle - one.middle, one.reach + two.reach);
            if between.dot(between) > reach * reach {
                continue;
            }
            let (p, q) = nearest(one.line, two.line);
            let gap = q - p;
            let depth = one.thick + two.thick - gap.len();
            if depth <= 0.0 {
                continue;
            }
            let n = gap.unit_or(v(0.0, 1.0, 0.0));
            let speed = b.states[k].vel - a.states[i].vel;
            // The next tick's gravity counts already, or they would sink together slowly.
            let wanted = (depth * APART_RATE).min(fastest);
            let missing = wanted - speed.dot(n);
            if missing <= 0.0 {
                continue;
            }
            hard |= speed.dot(n) < -WAKES;
            let (wa, wb) = (if a.fixed { 0.0 } else { a.bodies[i].inv_mass }, if b.fixed { 0.0 } else { b.bodies[k].inv_mass });
            if wa + wb == 0.0 {
                continue;
            }
            let rub = (speed - n * speed.dot(n)) * -RUB;
            let push = (n * missing + rub) * (1.0 / (wa + wb));
            a.states[i].vel = a.states[i].vel - push * wa;
            b.states[k].vel = b.states[k].vel + push * wb;
        }
    }
    hard
}

/// Joint limits of a body that grows stiff and has broken bones; `free` are those of a healthy, limp one.
pub fn tighten(bodies: &mut [Body], free: &[(V3, V3)], states: &[State], stiff: f32, broken: u32) {
    for i in 0..bodies.len() {
        if bodies[i].parent < 0 {
            continue;
        }
        let (mut lo, mut hi) = free[i];
        if i < 32 && broken >> i & 1 == 1 {
            let more = v(BROKEN_PLAY, BROKEN_PLAY, BROKEN_PLAY);
            (lo, hi) = (lo - more, hi + more);
        }
        if stiff > 0.0 {
            let angles = (states[bodies[i].parent as usize].rot.conj() * states[i].rot * bodies[i].rest.conj()).log();
            let play = v(STIFF_PLAY, STIFF_PLAY, STIFF_PLAY);
            lo = lo + (angles - play - lo) * stiff;
            hi = hi + (angles + play - hi) * stiff;
        }
        (bodies[i].lo, bodies[i].hi) = (lo, hi);
    }
}
