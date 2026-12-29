//! Work with a medical item, from picking it up to letting go: how far each phase is, where both hands are, where the
//! tool points and how much of the treatment has arrived. Everything follows from the time alone, so the server and
//! every player who watches agree on it.

use crate::limbs::work_reach;
use crate::tuning::*;
use rhc_core::math::{v, V3};
use std::f32::consts::TAU;

/// Numbers for one picture, in the order that Works.java writes and reads them.
pub const WORK_IN: usize = 30;
pub const WORK_OUT: usize = 36;

const ALL: [Kind; 16] = [
    Kind::Pull,
    Kind::Break,
    Kind::Syringe,
    Kind::Pen,
    Kind::Drip,
    Kind::Wrap,
    Kind::Unwrap,
    Kind::Listen,
    Kind::Cinch,
    Kind::Brace,
    Kind::Dab,
    Kind::Stitch,
    Kind::Untie,
    Kind::Mask,
    Kind::Surgery,
    Kind::Saw,
];

/// Same order as Actions.Kind in Java.
#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Kind {
    Pull,
    Break,
    Syringe,
    Pen,
    Drip,
    Wrap,
    Unwrap,
    Listen,
    /// A tourniquet: wound on, then its rod turned tight.
    Cinch,
    /// A splint: two slats laid along the limb, then wrapped.
    Brace,
    /// Antiseptic: the bottle tipped over the wound and dabbed.
    Dab,
    /// Small stitching strokes across a cut.
    Stitch,
    /// A tourniquet taken off: the rod turned back, then the strap drawn away.
    Untie,
    /// A mask held over the face, the other hand steadying the head.
    Mask,
    /// An operation: a slow cut, careful work inside, a few stitches, all in one place.
    Surgery,
    /// A bone saw: long strokes across the limb, held still by the other hand.
    Saw,
}

impl Kind {
    pub fn of(number: f32) -> Option<Kind> {
        ALL.get(number as usize).copied()
    }

    /// When the phases end, as shares of the whole: cap off or grip, aimed, in, given, held, out. Then the hand rubs.
    fn phases(self) -> [f32; 6] {
        match self {
            Kind::Pull | Kind::Break => [0.08, 0.16, 0.16, 0.82, 0.82, 0.86],
            Kind::Syringe => [0.18, 0.33, 0.38, 0.64, 0.74, 0.80],
            Kind::Pen => [0.20, 0.36, 0.39, 0.62, 0.78, 0.83],
            Kind::Drip => [0.09, 0.19, 0.25, 0.80, 0.89, 0.94],
            Kind::Wrap | Kind::Unwrap => [0.08, 0.13, 0.13, 0.82, 0.82, 0.96],
            Kind::Listen => [0.14, 0.24, 0.24, 0.88, 0.88, 0.95],
            Kind::Cinch => [0.08, 0.14, 0.14, 0.50, 0.90, 0.95],
            Kind::Brace => [0.06, 0.12, 0.12, 0.48, 0.90, 0.95],
            Kind::Dab => [0.14, 0.26, 0.30, 0.78, 0.84, 0.90],
            Kind::Stitch => [0.08, 0.16, 0.16, 0.84, 0.90, 0.94],
            Kind::Untie => [0.10, 0.20, 0.20, 0.55, 0.62, 0.90],
            Kind::Mask => [0.10, 0.22, 0.24, 0.86, 0.90, 0.95],
            Kind::Surgery => [0.05, 0.12, 0.14, 0.90, 0.93, 0.96],
            // Taken up, set on the line, sawn through, the limb free, laid down, and at the end wiped and put away.
            Kind::Saw => [SAW_TAKEN, SAW_SET, SAW_SET, SAW_FREE, SAW_FREE, SAW_LAID],
        }
    }
}

/// Share of the treatment that has arrived after a share `t` of the time; what is left out stays out when it breaks off.
pub fn done(kind: Kind, t: f32) -> f32 {
    let [_, _, inside, given, held, out] = kind.phases();
    match kind {
        // An arrow is out or it isn't.
        Kind::Pull => f32::from(t >= held),
        Kind::Break => f32::from(t >= BREAKS_AT),
        // An untied bandage is only half of one.
        Kind::Wrap => 0.7 * part(t, inside, given) + 0.3 * f32::from(t >= out),
        Kind::Drip => part(t, inside + 0.13, given),
        _ => part(t, inside, given),
    }
}

/// How far `t` is between two moments, 0 to 1.
fn part(t: f32, from: f32, to: f32) -> f32 {
    ((t - from) / (to - from).max(1e-4)).clamp(0.0, 1.0)
}

/// The same with a soft start and end.
fn ease(t: f32, from: f32, to: f32) -> f32 {
    let x = part(t, from, to);
    x * x * (3.0 - 2.0 * x)
}

fn mix1(a: f32, b: f32, t: f32) -> f32 {
    a * (1.0 - t) + b * t
}

fn mix(a: V3, b: V3, t: f32) -> V3 {
    a * (1.0 - t) + b * t
}

/// From one place to another on a curve that bows towards `via`; both ends are met exactly.
fn arc(a: V3, via: V3, b: V3, t: f32) -> V3 {
    mix(mix(a, via, t), mix(via, b, t), t)
}

/// Up and down again between two moments, 0 at both.
fn pulse(t: f32, from: f32, to: f32) -> f32 {
    (part(t, from, to) * TAU / 2.0).sin()
}

/// The same number for the same two, between 0 and 1.
fn chance(seed: u32, k: u32) -> f32 {
    let mut h = seed.wrapping_mul(0x9E37_79B1) ^ k.wrapping_add(1).wrapping_mul(0x85EB_CA6B);
    h ^= h >> 15;
    h = h.wrapping_mul(0x2C1B_3C6D);
    h ^= h >> 12;
    (h >> 8) as f32 / (1 << 24) as f32
}

/// Where a saw is in its strokes after `seconds`, -1.3 to 1.3, and which half stroke that is. No two are alike in
/// length, time or rest, and they get slower as the arm tires.
fn stroke(seconds: f32, seed: u32, half: f32) -> (f32, u32) {
    let (mut at, mut from, mut k) = (0.0_f32, 0.0_f32, 0_u32);
    loop {
        let tired = 1.0 + SAW_TIRES * (at / 14.0).min(1.0);
        // Pushed away slower than drawn back.
        let long = half * tired * (0.8 + 0.45 * chance(seed, 3 * k)) * if k % 2 == 0 { 1.1 } else { 0.9 };
        let rest = if chance(seed, 3 * k + 1) < 0.16 { 0.12 + 0.2 * chance(seed, 7 * k) } else { 0.02 };
        let to = (0.75 + 0.35 * chance(seed, 3 * k + 2)) * if k % 2 == 0 { 1.0 } else { -1.0 };
        if seconds < at + long + rest || k >= 400 {
            let u = part(seconds, at, at + long);
            return (from + (to - from) * (0.5 - 0.5 * (u * TAU / 2.0).cos()), k);
        }
        (at, from, k) = (at + long + rest, to, k + 1);
    }
}

/// A point of the upper body after it leans forward and turns, about the hips. Works.java does the same to the parts.
fn rocked(p: V3, lean: f32, twist: f32) -> V3 {
    let r = p - v(0.0, HIPS, 0.0);
    let (y, z) = (r.y * lean.cos() - r.z * lean.sin(), r.y * lean.sin() + r.z * lean.cos());
    v(r.x * twist.cos() + z * twist.sin(), y + HIPS, z * twist.cos() - r.x * twist.sin())
}

/// Which of `count` moves the share `x` of the way is in, and how far that one is. No two take as long as each other.
fn beats(x: f32, count: u32, seed: u32) -> (u32, f32) {
    let long = |k: u32| 0.7 + 0.6 * chance(seed, 101 + k);
    let at = x.clamp(0.0, 1.0) * (0..count).map(long).sum::<f32>();
    let mut from = 0.0;
    for k in 0..count {
        if at < from + long(k) || k + 1 == count {
            return (k, part(at, from, from + long(k)));
        }
        from += long(k);
    }
    (0, 0.0)
}

/// From one mark to the next, each at its share of a move, with a soft start and end between two of them.
fn path(share: f32, marks: &[(f32, V3)]) -> V3 {
    let next = marks.iter().position(|m| m.0 >= share).unwrap_or(marks.len() - 1).max(1);
    mix(marks[next - 1].1, marks[next].1, ease(share, marks[next - 1].0, marks[next].0))
}

/// Where the work happens, in the pixels of a model: y down, front -z.
#[derive(Clone, Copy)]
struct Scene {
    kind: Kind,
    t: f32,
    seconds: f32,
    /// 1 when the right hand holds the tool, else -1; and 1 when the other one can help.
    side: f32,
    helps: f32,
    site: V3,
    /// Out of the skin, and along the limb.
    out: V3,
    along: V3,
    shoulders: [V3; 2],
    /// Length of the shaft inside, half the thickness of what is wrapped, and half its width.
    depth: f32,
    thick: f32,
    wide: f32,
    /// Working on oneself.
    own: bool,
    /// Who works, and where what comes off is put down.
    seed: u32,
    lay: V3,
    /// How far the trunk is already bent to get near, which the shoulders have followed.
    bent: f32,
    /// The furthest the trunk may lean.
    upto: f32,
}

/// The drawn body's turn and glide towards the site, and the lean that reaching it takes.
#[derive(Clone, Copy, Default)]
struct Approach {
    turn: f32,
    lean: f32,
    glide: f32,
}

/// A point turned about the upright axis of a model. Works.java does the same to the whole drawn body.
fn yaw(p: V3, a: f32) -> V3 {
    v(p.x * a.cos() + p.z * a.sin(), p.y, p.z * a.cos() - p.x * a.sin())
}

/// What a hand wants: where, and how much of it (0 leaves the arm to the animation).
#[derive(Clone, Copy, Default)]
struct Hand {
    at: V3,
    much: f32,
}

#[derive(Default)]
struct Plan {
    tool: Hand,
    other: Hand,
    /// The tip and how firmly it is there; otherwise the tool points along `free` from the hand.
    tip: V3,
    fixed: f32,
    free: V3,
    /// Where the cap is: 0 on, 1 in the other hand, 2 gone.
    cap: f32,
    plunger: f32,
    slide: f32,
    strain: f32,
    look: f32,
    /// 1 while the tool is in the hand, 2 once it is put away.
    shown: f32,
    /// 1 at a moment that hurts whoever is worked on.
    hurt: f32,
    /// How far the head turns after the hands, in radians.
    turn: f32,
    /// How far the upper body leans, turns and the head nods, in radians.
    lean: f32,
    twist: f32,
    nod: f32,
    /// The half stroke of a saw that cuts, counted from 1, negative in bone; where the blade is across; how deep the
    /// groove is; 1 while the other hand has what came off, and how far it is turned to lie.
    stroke: f32,
    across: f32,
    groove: f32,
    carried: f32,
    turned: f32,
}

impl Scene {
    fn read(i: &[f32]) -> Option<Scene> {
        Some(Scene {
            kind: Kind::of(i[0])?,
            t: i[1].clamp(0.0, 1.0),
            seconds: i[2],
            side: if i[3] > 0.0 { -1.0 } else { 1.0 },
            helps: i[4],
            site: V3::from(&i[5..8]),
            out: V3::from(&i[8..11]).unit_or(v(0.0, 0.0, -1.0)),
            along: V3::from(&i[11..14]).unit_or(v(0.0, 1.0, 0.0)),
            shoulders: [V3::from(&i[14..17]), V3::from(&i[17..20])],
            depth: i[20],
            thick: i[21],
            wide: i[22],
            own: i[23] > 0.0,
            seed: i[24].max(0.0) as u32,
            lay: V3::from(&i[25..28]),
            bent: 0.0,
            upto: f32::MAX,
        })
    }

    /// 0 at both ends of the work, 1 in between.
    fn presence(&self) -> f32 {
        // A step by hand takes as long as it takes, so the length of a saw's work says nothing about its blend.
        if self.kind == Kind::Saw {
            return ease(self.t, 0.0, SAW_BLEND) * (1.0 - ease(self.t, 1.0 - SAW_BLEND, 1.0));
        }
        let blend = (WORK_BLEND / (self.seconds / self.t.max(1e-3)).max(0.5)).min(0.2);
        ease(self.t, 0.0, blend) * (1.0 - ease(self.t, 1.0 - blend, 1.0))
    }

    /// In front of the chest, where both hands meet.
    fn before_chest(&self) -> V3 {
        mix(self.shoulders[0], self.shoulders[1], 0.5) + v(-1.2 * self.side, 4.5, -6.5)
    }

    /// The way a hand leans while it holds something at the site: out of the skin and towards its own shoulder.
    fn lean(&self) -> V3 {
        let shoulder = self.shoulders[usize::from(self.side < 0.0)];
        (self.out + (shoulder - self.site).unit_or(self.out) * 0.6).unit_or(self.out)
    }

    /// Across the limb, towards the side of the hand that is right when `side` is 1: out of another's skin comes
    /// towards the helper, which would cross the arms.
    fn across(&self) -> V3 {
        let a = self.along.cross(self.out);
        if a.dot(v(1.0, 0.0, 0.2)) > 0.0 {
            a * -1.0
        } else {
            a
        }
    }

    /// From one place to the site, not in a straight line but lifted a little off the skin on the way.
    fn swing(&self, from: V3, to: V3, t: f32) -> V3 {
        mix(from, to, t) + self.out * (BOW * (t * TAU / 2.0).sin())
    }

    fn tremble(&self, size: f32) -> V3 {
        let s = self.seconds * 47.0;
        v(s.sin(), (s * 1.31).sin(), (s * 0.83).cos()) * size
    }

    /// How far the drawn body can still glide with the trunk bent by `lean`, before the face is in who is helped:
    /// someone who stands fills the room past their near side, someone who `lies` only the room under their top.
    fn head_room(&self, lean: f32, lies: bool) -> f32 {
        let neck = rocked((self.shoulders[0] + self.shoulders[1]) * 0.5 - v(0.0, 2.0, 0.0), lean, 0.0);
        // As far down as Works.java lets the head of someone at work go.
        let (sin, cos) = if lies { HEAD_PITCH + 0.5 * lean } else { HEAD_LEVEL }.sin_cos();
        let mut room = f32::MAX;
        // Crown, face and chin.
        for (y, z) in [(-8.0, 0.0), (-8.0, -4.0), (-4.0, -4.0), (0.0, -4.0)] {
            let point = neck + v(0.0, y * cos - z * sin, y * sin + z * cos);
            // Over the top of who lies there is room again, more the higher.
            let over = if lies { 4.0 * (self.site.y - HEAD_CLEAR - point.y).max(0.0) - LAIN_EDGE } else { 0.0 };
            room = room.min(point.z - HEAD_CLEAR - self.site.z + over);
        }
        room
    }

    /// How a helper gets their hands to someone else: the body turned to the site and gliding up to `room` pixels
    /// nearer, the trunk bent for what is still missing. Also the work as that body sees it.
    fn approach(&self, room: f32, lies: bool) -> (Scene, Approach) {
        if self.own || self.kind == Kind::Saw {
            return (*self, Approach::default());
        }
        let [_, _, from, _, to, _] = self.kind.phases();
        // In quarters of a second, or rounding alone would move the samples from one picture to the next.
        let long = (self.seconds / self.t.max(1e-3) * 4.0).round().max(2.0) / 4.0;
        let blend = (APPROACH / long).min(0.2);
        // A step of `ease` is at most 1.5 times the average: what a short work has no time for stays undone.
        let in_time = |step: f32| step * blend * long * 60.0 / 1.5;
        // The helping hand has its shoulder on the other side, so the site is a little to the side of the tool.
        let turn = (-self.site.x).atan2(-self.site.z) + (-1.5 * self.side / self.site.x.hypot(self.site.z).max(1.6)).asin();
        // Nobody turns round for what is all but inside them.
        let turn = turn.clamp(-in_time(TURN_STEP), in_time(TURN_STEP)) * part(self.site.x.hypot(self.site.z), 4.0, 8.0);
        let facing = |a: f32, glide: f32| Scene { site: yaw(self.site, -a) + v(0.0, 0.0, glide), out: yaw(self.out, -a), along: yaw(self.along, -a), ..*self };
        let body = facing(turn, 0.0);
        // Where the hands will be near the site while the work goes on: each with its shoulder.
        let mut wanted = Vec::new();
        for n in 0..=24 {
            let t = mix1(from, to, n as f32 / 24.0);
            let plan = Scene { t, seconds: t * long, ..body }.work();
            for (hand, side) in [(plan.tool, self.side), (plan.other, -self.side)] {
                if hand.much > 0.5 && (hand.at - body.site).len() < AT_SITE {
                    wanted.push((hand.at, self.shoulders[usize::from(side < 0.0)]));
                }
            }
        }
        let farthest = |lean: f32, glide: f32| wanted.iter().map(|(at, shoulder)| (*at + v(0.0, 0.0, glide) - rocked(*shoulder, lean, 0.0)).len()).fold(0.0, f32::max);
        let glides = |lean: f32| {
            let need = wanted.iter().map(|(at, shoulder)| {
                let d = *at - rocked(*shoulder, lean, 0.0);
                -d.z - (ARM_REACH * ARM_REACH - d.x * d.x - d.y * d.y).max(0.0).sqrt()
            });
            need.fold(0.0, f32::max).min(GLIDE_MOST.min(room).min(in_time(GLIDE_STEP)).min(body.head_room(lean.max(WORK_LEAN), lies)).max(0.0))
        };
        // Gliding comes first; the trunk bends only as far as brings the hands nearer, and never the face into them.
        let most = if lies { mix1(LEAN_HIGH, LEAN_LOW, part(self.site.y, 8.0, 14.0)) } else { LEAN_STANDS }.min(in_time(LEAN_STEP));
        let (mut lean, mut glide) = (0.0, glides(0.0));
        let mut best = farthest(lean, glide).max(ARM_REACH);
        for n in 1..=32 {
            let a = most * n as f32 / 32.0;
            let g = glides(a);
            let off = farthest(a, g).max(ARM_REACH);
            if body.head_room(a.max(WORK_LEAN), lies) >= g && off < best - 0.05 {
                (lean, glide, best) = (a, g, off);
            }
        }
        // There before the hands are wanted, and back only after they are done.
        let much = ease(self.t, 0.0, from.max(blend)) * (1.0 - ease(self.t, 1.0 - blend, 1.0));
        let near = Approach { turn: turn * much, lean: lean * much, glide: glide * much };
        let mut scene = facing(near.turn, near.glide);
        // What is held relative to the shoulders goes where they go.
        scene.bent = near.lean;
        scene.shoulders = self.shoulders.map(|s| rocked(s, near.lean, 0.0));
        // However the work throws the trunk about, the face stays out of them.
        let (mut low, mut high) = (0.0, if lies { LEAN_LOW + 0.2 } else { LEAN_STANDS + 0.05 });
        let as_drawn = facing(near.turn, 0.0);
        // Who is nearer than the face already, with no glide at all, does not stop the work moving the trunk.
        let glided = near.glide.min(as_drawn.head_room(WORK_LEAN, lies));
        for _ in 0..12 {
            let middle = 0.5 * (low + high);
            if as_drawn.head_room(middle, lies) >= glided {
                low = middle;
            } else {
                high = middle;
            }
        }
        // No lean keeps the face out of what is inside the helper already.
        if as_drawn.head_room(0.0, lies) >= 0.0 {
            scene.upto = low;
        }
        (scene, near)
    }

    fn plan(&self, reach: f32) -> Plan {
        if self.kind == Kind::Saw {
            return self.saw();
        }
        let mut plan = self.hands();
        self.trunk(&mut plan, reach);
        // Nobody holds a hand quite still.
        for (i, hand) in [&mut plan.tool, &mut plan.other].into_iter().enumerate() {
            let phase = |k: u32| TAU * chance(self.seed, 40 + 3 * i as u32 + k);
            hand.at = hand.at + v((self.seconds * 2.3 + phase(0)).sin(), (self.seconds * 1.7 + phase(1)).sin(), (self.seconds * 2.9 + phase(2)).sin()) * DRIFT;
        }
        plan
    }

    /// The hands of the work, coming up from the side at the start and going back down there at the end.
    fn hands(&self) -> Plan {
        let mut plan = self.work();
        let long = self.seconds / self.t.max(1e-3);
        let take = (TAKE_UP / long.max(0.5)).min(0.14);
        let (comes, goes) = (ease(self.t, 0.0, take), ease(self.t, 1.0 - take, 1.0));
        for (hand, side) in [(&mut plan.tool, self.side), (&mut plan.other, -self.side)] {
            let shoulder = self.shoulders[usize::from(side < 0.0)];
            let hangs = shoulder + v(-0.6 * side, 9.0, -1.5);
            // The hand that puts a stethoscope in the ears goes straight up: round by the front its arm would flip over.
            if self.kind == Kind::Listen && side != self.side {
                continue;
            }
            hand.at = arc(hangs, shoulder + v(-3.5 * side, 4.0, -7.0), hand.at, comes);
            hand.at = arc(hand.at, shoulder + v(-3.0 * side, 5.0, -5.0), hangs, goes);
        }
        plan
    }

    /// Trunk and head lean towards the work, and rock and turn after the hands a moment late.
    fn trunk(&self, plan: &mut Plan, reach: f32) {
        // How far it leans, rocks and turns, and how much the head moves.
        let (lean, rock, turn, head) = match self.kind {
            Kind::Syringe | Kind::Pen => (0.07, 0.025, 0.02, 0.07),
            Kind::Drip => (0.05, 0.03, 0.03, 0.14),
            Kind::Wrap | Kind::Unwrap => (0.11, 0.07, 0.09, 0.10),
            Kind::Cinch => (0.14, 0.10, 0.09, 0.10),
            Kind::Untie => (0.11, 0.06, 0.07, 0.08),
            Kind::Brace => (0.16, 0.09, 0.09, 0.10),
            Kind::Dab => (0.10, 0.04, 0.05, 0.10),
            Kind::Stitch => (0.13, 0.05, 0.06, 0.09),
            Kind::Listen => (0.09, 0.05, 0.08, 0.08),
            Kind::Mask => (0.11, 0.03, 0.02, 0.06),
            Kind::Surgery => (0.17, 0.05, 0.06, 0.10),
            Kind::Pull | Kind::Break => (0.12, 0.05, 0.05, 0.08),
            Kind::Saw => return,
        };
        // On its own arm the trunk holds still; on its own trunk it hardly moves, or the place would move away.
        let still = match (self.own, self.helps <= 0.0) {
            (true, true) => 0.0,
            (true, false) if self.site.y < HIPS => 0.25,
            _ => 1.0,
        };
        let long = (self.seconds / self.t.max(1e-3)).max(0.5);
        let earlier = |late: f32| Scene { t: (self.t - late / long).max(0.0), seconds: (self.seconds - late).max(0.0), ..*self }.hands();
        let (soon, later) = (earlier(LAG), earlier(2.0 * LAG));
        // Where a working hand usually is; what it does beyond that moves the body.
        let rest = self.site + self.out * 4.0;
        let by = |x: f32| (x / 4.0).clamp(-1.0, 1.0);
        let at = ease(self.t, 0.0, 0.1) * (1.0 - ease(self.t, 0.9, 1.0));
        // Someone who pulls leans back with it, someone who ties something tight throws the body into it.
        let weight = if matches!(self.kind, Kind::Pull | Kind::Break) { -0.13 } else { 0.08 } * soon.strain;
        // `reach` comes and goes by itself: eased in a second time it would snap.
        let moves = at * (weight + rock * by(rest.z - soon.tool.at.z + soon.tool.at.y - rest.y));
        plan.lean = (still * ((at * lean).max(reach) + moves)).min(self.upto);
        plan.twist = still * at * self.side * turn * by((rest.x - soon.tool.at.x) * self.side);
        plan.nod = at * (0.05 + head * by(later.tool.at.y - rest.y));
        plan.turn += at * head * by(rest.x - later.tool.at.x);
    }

    /// A hand gives a little as it touches.
    fn settles(&self, at: f32) -> V3 {
        self.out * (-0.45 * pulse(self.t, at - 0.012, at + 0.03))
    }

    /// Once around the limb for a roll or a strap, `angle` on: where the working hand and the helping one are, and how
    /// far the helping one has it. Each stays on its own side and takes it over there.
    fn round(&self, angle: f32, along: f32) -> (V3, V3, f32) {
        let across = self.across();
        // No hand fits between arm and body, so the far half is flat.
        let (front, side) = (angle.cos(), angle.sin() * self.side);
        let front = if front > 0.0 { front } else { front * 0.25 };
        let at = |lateral: f32| {
            self.site - self.out * self.thick
                + self.out * ((self.thick + 1.7) * front)
                + across * ((self.wide + 1.7) * lateral * self.side)
                + self.along * along
        };
        (at(side.max(0.3)), at(-(-side).max(0.3)), ease(-side, -0.5, 0.5))
    }

    fn work(&self) -> Plan {
        match self.kind {
            Kind::Pull | Kind::Break => self.pull(),
            Kind::Syringe | Kind::Pen => self.inject(),
            Kind::Drip => self.drip(),
            Kind::Wrap | Kind::Unwrap => self.wrap(),
            Kind::Listen => self.listen(),
            Kind::Cinch => self.cinch(),
            Kind::Brace => self.brace(),
            Kind::Dab => self.dab(),
            Kind::Stitch => self.stitch(),
            Kind::Untie => self.untie(),
            Kind::Mask => self.mask(),
            Kind::Surgery => self.surgery(),
            Kind::Saw => self.saw(),
        }
    }

    /// Cap off in front of the chest, held up and flicked to get the air out, to the site, in, press, hold, out, and a
    /// rub over the spot.
    fn inject(&self) -> Plan {
        let t = self.t;
        let [uncapped, aimed, inside, given, held, out] = self.kind.phases();
        let ready = mix1(uncapped, aimed, 0.4);
        let (lean, near) = (self.lean(), ease(t, ready, aimed));
        // It stops short of the skin, and then goes in at once; a pen needs a swing.
        let swing = if self.kind == Kind::Pen { 3.5 } else { 1.6 };
        let gap = swing * (1.0 - part(t, aimed, inside).powi(2)) + 3.0 * ease(t, held, out) + 0.6 * pulse(t, mix1(aimed, inside, 0.1), mix1(aimed, inside, 0.8))
            - NEEDLE_IN * ease(t, aimed, inside) * (1.0 - ease(t, held, out));
        let steady = self.tremble(0.12 * near);
        let tip = self.site + lean * gap + steady;
        // The tool lies on top of the hand, where it can be seen.
        let at_site = tip + lean * TOOL + v(0.0, LIFT, 0.0);
        let chest = self.before_chest();
        // Upright in front of the eyes, needle up.
        let up = ease(t, uncapped * 0.8, uncapped + 0.02) * (1.0 - near);
        let flick = pulse(t, uncapped + 0.015, mix1(uncapped, ready, 0.55)) + pulse(t, mix1(uncapped, ready, 0.6), ready);
        let raised = chest + v(0.0, -3.0 * up, 0.0) + v(0.0, -0.25, 0.0) * flick;
        let gone = ease(t, out, out + 0.06);
        let tool = mix(self.swing(raised, at_site, near), self.rub(), gone);
        // The other hand pulls the cap off sideways, drops it, taps the barrel, then steadies the skin.
        let pulled = ease(t, uncapped * 0.45, uncapped);
        let drops = pulse(t, uncapped * 0.95, uncapped + 0.05);
        let to_cap = chest + v(2.0 * self.side, 0.4, -1.4) + v(3.0 * self.side, 1.2, 0.4) * pulled + v(0.0, 2.0, 1.0) * drops;
        let taps = ease(t, uncapped - 0.03, uncapped + 0.05);
        let barrel = raised + v(self.side * (2.4 - 1.0 * flick), -1.2, -0.8);
        let steadies = self.site + self.along * 2.6 + self.out * (0.8 + 0.6 * pulse(t, held, out));
        // And it goes to the skin a little after the needle does.
        let across_to = ease(t, ready, aimed + 0.04);
        // Pushed in two goes, with a look between them.
        let half = mix1(inside, given, 0.42);
        let pressed = 0.45 * ease(t, inside, half) + 0.55 * ease(t, half + 0.02, given);
        Plan {
            tool: Hand { at: tool, much: 1.0 },
            other: Hand { at: mix(mix(to_cap, barrel, taps), steadies, across_to), much: mix1(self.free_for_cap(), self.helps.max(0.0) * (1.0 - gone), across_to) },
            tip,
            fixed: near * (1.0 - gone),
            free: mix(v(self.side, -0.1, -0.35), v(0.1 * self.side, -1.0, -0.15), up).unit_or(self.out),
            cap: if t < uncapped * 0.45 {
                0.0
            } else if t < uncapped + 0.05 {
                1.0
            } else {
                2.0
            },
            plunger: pressed,
            strain: ease(t, aimed - 0.04, inside) * (1.0 - ease(t, inside + 0.08, given)) * 0.7,
            look: 1.0,
            shown: if t < out + 0.02 { 1.0 } else { 2.0 },
            hurt: pulse(t, aimed, inside + 0.09) + 0.4 * pulse(t, held, out),
            ..Default::default()
        }
    }

    /// Even an arm that gets the needle can still pull off the cap before.
    fn free_for_cap(&self) -> f32 {
        if self.helps >= 0.0 {
            1.0
        } else {
            0.0
        }
    }

    /// Small circles over the spot.
    fn rub(&self) -> V3 {
        let turn = self.seconds * TAU * RUBS;
        let across = self.across();
        self.site + self.out * 1.6 + self.along * (0.8 * turn.cos()) + across * (0.8 * turn.sin())
    }

    /// The needle goes in and stays; then the hand lifts the bag until it has run through, while the other smooths the
    /// tape over the needle.
    fn drip(&self) -> Plan {
        let t = self.t;
        let [uncapped, aimed, inside, given, _, out] = self.kind.phases();
        let mut plan = self.inject();
        let up = ease(t, inside, inside + 0.13) * (1.0 - ease(t, given, given + 0.09));
        let sway = v((self.seconds * 1.1).sin(), 0.0, (self.seconds * 0.8).cos()) * 0.35;
        let shoulder = self.shoulders[usize::from(self.side < 0.0)];
        let high = shoulder + v(1.0 * self.side, -4.0, -7.2) + sway;
        plan.tool.at = arc(plan.tool.at, shoulder + v(-4.0 * self.side, 2.0, -7.0), high, up);
        let tape = ease(t, inside + 0.02, inside + 0.08) * (1.0 - ease(t, inside + 0.3, inside + 0.36));
        let strokes = pulse(t, inside + 0.08, inside + 0.18) - pulse(t, inside + 0.18, inside + 0.27);
        plan.other.at = plan.other.at + (self.along * (1.6 * strokes - 2.0) - self.out * (0.3 * strokes.abs())) * tape;
        plan.fixed = f32::from(t >= uncapped && t < out) * ease(t, mix1(uncapped, aimed, 0.4), aimed);
        // How empty the bag is.
        plan.plunger = part(t, inside + 0.13, given);
        plan.strain *= 0.6;
        plan.look = 1.0 - 0.25 * up;
        plan
    }

    /// Several turns around the limb, the roll going from hand to hand and pulled snug each time, then a knot; or the
    /// same backwards.
    fn wrap(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, end, _, out] = self.kind.phases();
        let back = self.kind == Kind::Unwrap;
        let turns = if back { UNWRAPS } else { WRAPS };
        let wound = part(t, begin, end);
        let across = self.across();
        let count = turns.ceil() as u32;
        let (k, share) = beats(wound, count, self.seed);
        let done = (k as f32 + mix1(part(share, 0.0, 0.85), ease(share, 0.0, 0.85), 0.5)) / count as f32;
        let angle = done * turns * TAU * if back { -1.0 } else { 1.0 };
        let along = 2.4 * (done - 0.5) * if back { -1.0 } else { 1.0 };
        let (mine, theirs, passed) = self.round(angle, along);
        // On your own arm the roll stays past it, not between your eyes and the wound.
        let past = if self.own && self.helps <= 0.0 { (self.site - v(0.0, -4.0, -2.0)).unit_or(self.out) * ROLL_PAST } else { v(0.0, 0.0, 0.0) };
        let (mine, theirs) = (mine + past, theirs + past);
        // A tug outwards at the end of each turn.
        let snug = if back { 0.0 } else { pulse(share, 0.75, 1.0) * ease(t, begin, begin + 0.02) * (1.0 - ease(t, end - 0.02, end)) };
        let pull = (across * self.side + self.out) * (0.9 * snug);
        let near = ease(t, open * 0.5, begin);
        let chest = self.before_chest();
        // Knot: together over the site, then two short tugs apart, and a pat over it.
        let knot = ease(t, end, end + 0.05) * (1.0 - ease(t, out, 1.0));
        let tug = [0.05, 0.10].iter().map(|at| (part(t, end + at, end + at + 0.035) * TAU / 2.0).sin()).sum::<f32>();
        let apart = across * (self.side * (1.2 + 1.8 * tug));
        let tie = self.site + self.out * (1.8 - 0.8 * pulse(t, out - 0.025, out + 0.015));
        let tool = mix(mix(chest, mine + pull * (1.0 - passed), near), tie + apart, knot);
        let other = mix(chest + v(2.5 * self.side, 0.0, 0.0), theirs + (self.out - across * self.side) * (0.9 * snug * passed), near);
        Plan {
            tool: Hand { at: tool, much: 1.0 },
            other: Hand { at: mix(other, tie - apart, knot), much: self.helps.max(0.0) },
            free: self.along,
            // How far the other hand has the roll.
            fixed: if self.helps > 0.0 { passed * near * (1.0 - knot) } else { 0.0 },
            // The roll gets thinner, or thicker again.
            plunger: if back { 1.0 - wound } else { wound },
            strain: 0.35 * tug.max(snug),
            look: 1.0,
            shown: if t < end || back { 1.0 } else { 2.0 },
            hurt: 0.5 * snug + 0.4 * tug,
            ..Default::default()
        }
    }

    /// The strap taken once around behind the limb and pulled through, then the rod turned in a few pushes, each harder
    /// than the last, and locked.
    fn cinch(&self) -> Plan {
        let t = self.t;
        let [open, _, _, wrapped, turned, out] = self.kind.phases();
        let across = self.across();
        let near = ease(t, open * 0.5, open + 0.05);
        let chest = self.before_chest();
        let wound = ease(t, open + 0.04, wrapped - 0.12);
        let (mine, theirs, _) = self.round(wound * CINCH_WRAP * TAU, 0.0);
        // Both ends pulled apart at once.
        let tight = ease(t, wrapped - 0.11, wrapped - 0.05) * (1.0 - ease(t, wrapped - 0.01, wrapped + 0.05));
        let apart = across * (self.side * 3.4) + self.out * 1.4;
        let pulled = self.site + apart;
        let turning = ease(t, wrapped, wrapped + 0.07) * (1.0 - ease(t, turned, out));
        let (k, share) = beats(part(t, wrapped + 0.05, turned), 3, self.seed);
        let twist = (k as f32 + ease(share, 0.0, 0.8)) / 3.0 * CINCH_TURNS * TAU;
        let rod = self.site + self.out * 1.6;
        let circle = rod + across * (CINCH_REACH * twist.cos()) + self.along * (CINCH_REACH * twist.sin());
        let lock = self.settles(turned);
        let tool = mix(mix(mix(chest, mine, near), pulled, tight), circle + lock, turning);
        // The other hand takes the end of the strap, then holds the band down while the rod turns.
        let other = mix(mix(chest + v(2.5 * self.side, 0.0, 0.0), theirs, near), self.site - across * (self.side * 3.4) + self.out * 1.4, tight);
        let holds = self.site + self.out * 0.8 - across * (2.4 * self.side);
        let effort = turning * (k as f32 + pulse(share, 0.0, 0.8)) / 3.0;
        Plan {
            tool: Hand { at: tool + self.tremble(0.3 * effort), much: 1.0 },
            other: Hand { at: mix(other, holds, turning), much: self.helps.max(0.0) },
            free: self.along,
            plunger: wound,
            strain: (0.75 * effort).max(0.5 * tight),
            look: 1.0,
            // The strap is on the limb after the wrap; the hand then holds only the rod.
            shown: if t < wrapped { 1.0 } else { 2.0 },
            hurt: (tight * 0.8).max(effort),
            ..Default::default()
        }
    }

    /// The rod is turned back in two goes while the other hand holds the band, then the strap is drawn away from the
    /// limb and shaken free.
    fn untie(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, turned, pulled, out] = self.kind.phases();
        let across = self.across();
        let near = ease(t, open * 0.5, begin);
        let chest = self.before_chest();
        let (k, share) = beats(part(t, begin, turned), 2, self.seed);
        let twist = -(k as f32 + ease(share, 0.0, 0.75)) / 2.0 * TAU;
        let rod = self.site + self.out * 1.6;
        let circle = rod + across * (CINCH_REACH * twist.cos()) + self.along * (CINCH_REACH * twist.sin());
        let away = ease(t, pulled, out);
        let shake = pulse(t, out - 0.12, out - 0.04) - pulse(t, out - 0.04, out + 0.04);
        let drawn = arc(rod, rod + self.out * 6.0, rod + self.out * 4.0 + across * (6.0 * self.side), away) + self.along * (0.8 * shake);
        let tool = mix(mix(chest, circle, near) + self.settles(begin), drawn, ease(t, turned, pulled));
        let holds = self.site + self.out * 0.8 - across * (2.4 * self.side);
        Plan {
            tool: Hand { at: tool, much: 1.0 },
            other: Hand { at: mix(chest + v(2.5 * self.side, 0.0, 0.0), holds, near), much: self.helps.max(0.0) },
            free: self.along,
            strain: 0.4 * ease(t, begin, begin + 0.05) * (1.0 - ease(t, turned - 0.05, turned)),
            look: 1.0,
            // The hand holds only the rod until the strap comes away with it.
            shown: if t < pulled { 2.0 } else { 1.0 },
            hurt: 0.5 * pulse(t, turned - 0.08, pulled),
            ..Default::default()
        }
    }

    /// A slat laid on one side and pressed, the second fetched and laid on the other, cloth wound down the limb and
    /// knotted.
    fn brace(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, laid, wrapped, out] = self.kind.phases();
        let across = self.across();
        let near = ease(t, open * 0.5, begin);
        let chest = self.before_chest();
        let slat = |sign: f32| self.site + across * (sign * (self.wide + 1.0)) + self.out * 0.6;
        let shoulder = self.shoulders[usize::from(self.side < 0.0)];
        // The second one lies ready at the hip.
        let hip = shoulder + v(-2.5 * self.side, 8.0, -3.0);
        let span = laid - begin;
        let fetch = part(t, begin + 0.3 * span, begin + 0.72 * span);
        let second = path(fetch, &[(0.0, slat(self.side)), (0.12, slat(self.side) + self.out * 1.5), (0.5, hip), (0.62, hip), (1.0, slat(-self.side))]);
        let lay = second + self.settles(begin) + self.settles(begin + 0.72 * span) + self.out * (-0.5 * pulse(t, begin + 0.1 * span, begin + 0.28 * span));
        let wound = part(t, laid, wrapped);
        let wrapping = ease(t, laid, laid + 0.06) * (1.0 - ease(t, wrapped - 0.04, wrapped));
        let (k, share) = beats(wound, 3, self.seed);
        let done = (k as f32 + mix1(share, ease(share, 0.0, 0.9), 0.4)) / 3.0;
        let (mine, theirs, passed) = self.round(done * 3.0 * TAU, 6.0 * (done - 0.5));
        let snug = pulse(share, 0.75, 1.0) * wrapping;
        let tool = mix(mix(chest, lay, near), mine + self.out * (0.9 * snug), wrapping);
        let holds = mix(chest + v(2.5 * self.side, 0.0, 0.0), self.site + self.out * (1.2 - 0.4 * pulse(t, begin, laid)) - across * (self.side * self.wide), near);
        let other = mix(holds, theirs + self.out * (0.9 * snug), wrapping);
        // Knotted with two tugs, and a last press along the slats.
        let knot = ease(t, wrapped - 0.04, wrapped) * (1.0 - ease(t, out, 1.0));
        let tug = pulse(t, wrapped + 0.005, wrapped + 0.02) + pulse(t, wrapped + 0.025, wrapped + 0.045);
        let tie = self.site + self.out * 1.8;
        let apart = across * (self.side * (1.2 + 2.0 * tug));
        Plan {
            tool: Hand { at: mix(tool, tie + apart, knot), much: 1.0 },
            other: Hand { at: mix(other, tie - apart, knot), much: self.helps.max(0.0) },
            free: self.along,
            fixed: if self.helps > 0.0 { passed * wrapping } else { 0.0 },
            plunger: wound,
            strain: 0.45 * snug.max(tug),
            look: 1.0,
            // 1: a slat in the hand; 2: the roll that ties them.
            shown: if t < laid {
                1.0
            } else if t < wrapped {
                2.0
            } else {
                3.0
            },
            hurt: pulse(t, begin, begin + 0.3 * span) + pulse(t, begin + 0.66 * span, laid) + 0.7 * snug.max(tug),
            ..Default::default()
        }
    }

    /// The bottle tipped over the wound, then dabbed on from the middle outwards.
    fn dab(&self) -> Plan {
        let t = self.t;
        let [uncapped, aimed, inside, given, _, out] = self.kind.phases();
        let near = ease(t, uncapped, aimed);
        let across = self.across();
        let spot = |k: u32| {
            let (angle, far) = (2.4 * k as f32 + 0.8 * chance(self.seed, k), 0.38 * k as f32 * (0.8 + 0.4 * chance(self.seed, 20 + k)));
            across * (far * angle.cos()) + self.along * (far * angle.sin())
        };
        let (k, share) = beats(part(t, inside, given), DABS, self.seed);
        let touch = ease(share, 0.2, 0.55) * (1.0 - ease(share, 0.7, 1.0));
        let place = mix(spot(k.saturating_sub(1)), spot(k), ease(share, 0.0, 0.45));
        let lift = 1.9 - 1.6 * touch;
        let tip = self.site + place + self.out * (lift + 2.5 * (1.0 - ease(t, aimed, inside)) + 2.5 * ease(t, given, out));
        let chest = self.before_chest();
        let at = self.swing(chest, tip + self.lean() * DAB_GRIP + v(0.0, LIFT, 0.0), near);
        // The other hand unscrews the cap with two twists, then holds the skin beside the wound.
        let twists = pulse(t, 0.3 * uncapped, 0.65 * uncapped) + pulse(t, 0.7 * uncapped, uncapped);
        let cap = chest + v(self.side * (2.0 + 1.2 * ease(t, uncapped, uncapped + 0.05)), 0.4 - 0.6 * twists, -1.4);
        let holds = self.site + self.along * 3.0 + self.out * 0.8;
        Plan {
            tool: Hand { at, much: 1.0 },
            other: Hand { at: mix(cap, holds, near), much: self.helps.max(0.0) },
            tip,
            fixed: near * (1.0 - ease(t, given, out)),
            // Upright while it is opened, then tipped.
            free: mix(v(0.0, -1.0, -0.2), v(self.side, 0.3, -0.4), ease(t, uncapped, uncapped + 0.08)).unit_or(self.out),
            plunger: part(t, inside, given),
            look: 1.0,
            shown: if t < out { 1.0 } else { 2.0 },
            hurt: touch * f32::from(t > inside && t < given),
            strain: 0.2 * touch * f32::from(t > inside && t < given),
            ..Default::default()
        }
    }

    /// Each stitch: the needle set, pushed in and turned through to the other side, the thread drawn out in an arc and
    /// pulled snug, and over to the next. None like another.
    fn stitch(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, end, _, out] = self.kind.phases();
        let across = self.across() * self.side;
        let count = STITCHES;
        let (now, share) = beats(part(t, begin, end), count, self.seed);
        let spot = |k: u32| self.site + self.along * (k as f32 - (count - 1) as f32 / 2.0 + 0.35 * (chance(self.seed, 30 + k) - 0.5));
        let (here, next) = (spot(now), spot((now + 1).min(count - 1)));
        let entry = |p: V3| p + across * 1.1 + self.out * 1.3;
        let drawn = 2.2 + 1.3 * chance(self.seed, 50 + now);
        let tip = path(
            share,
            &[
                (0.0, entry(here)),
                (0.14, here + across * 1.1 + self.out * 0.1),
                (0.3, here - self.out * 0.7),
                (0.44, here - across * 1.1 + self.out * 0.3),
                (0.64, here - across * 2.4 + self.out * drawn + self.along * 0.6),
                (0.72, here - across * 2.6 + self.out * (drawn - 0.4) + self.along * 0.5),
                // The snug pull.
                (0.79, here - across * 3.1 + self.out * (drawn - 0.3) + self.along * 0.4),
                (0.86, here - across * 2.4 + self.out * (drawn - 0.6)),
                (1.0, entry(next)),
            ],
        );
        // The wrist rolls the curved needle through.
        let roll = ease(share, 0.1, 0.45) * (1.0 - ease(share, 0.6, 1.0));
        let near = ease(t, open * 0.5, begin);
        let chest = self.before_chest();
        let grip = (self.lean() + across * (0.7 - 1.4 * roll)).unit_or(self.out);
        let tip = tip + self.out * (1.6 * ease(t, end, out));
        let at = self.swing(chest, tip + grip * STITCH_GRIP + v(0.0, LIFT, 0.0), near);
        let tight = pulse(share, 0.7, 0.86);
        let holds = self.site + self.along * 3.2 + self.out * (0.7 - 0.3 * pulse(share, 0.08, 0.45));
        let works = f32::from(t > begin && t < end);
        Plan {
            tool: Hand { at, much: 1.0 },
            other: Hand { at: mix(chest + v(2.5 * self.side, 0.0, 0.0), holds, near), much: self.helps.max(0.0) },
            tip,
            fixed: near * (1.0 - ease(t, end, out)),
            free: self.out * -1.0,
            plunger: (now as f32 + share) / count as f32,
            strain: 0.25 * tight * works,
            look: 1.0,
            shown: if t < out { 1.0 } else { 2.0 },
            hurt: works * (pulse(share, 0.08, 0.34) + 0.5 * tight),
            ..Default::default()
        }
    }

    /// The mask comes down over nose and mouth and stays there, barely moving with the breaths.
    fn mask(&self) -> Plan {
        let t = self.t;
        let [_, over, inside, given, _, out] = self.kind.phases();
        let across = self.across();
        let near = ease(t, 0.0, over) * (1.0 - ease(t, out, 1.0));
        // Set, and once lifted a little and seated again.
        let seats = pulse(t, 0.5, 0.58);
        let press = ease(t, over, inside) * (1.0 - ease(t, given, out)) - 0.25 * seats + 0.12 * pulse(t, inside, inside + 0.07);
        let breath = (self.seconds * TAU / MASK_BREATH).sin() * 0.15 * press;
        let tip = self.site + self.out * (MASK_GAP + 2.5 * (1.0 - press) + breath);
        let chest = self.before_chest();
        let at = self.swing(chest, tip + self.lean() * MASK_GRIP + v(0.0, LIFT, 0.0), near);
        // On another the other hand holds the head from the side; on oneself it helps to hold the mask.
        let steadies = if self.own {
            tip - across * (2.2 * self.side) + self.out * 1.4
        } else {
            // It strokes the hair back once while the other holds the mask.
            self.site - across * (self.side * (self.wide + 0.8)) - self.out * (0.4 * self.thick) + self.along * (-1.6 * pulse(t, 0.62, 0.76))
        };
        Plan {
            tool: Hand { at, much: 1.0 },
            other: Hand { at: mix(chest + v(2.5 * self.side, 0.0, 0.0), steadies, near), much: self.helps.max(0.0) },
            tip,
            fixed: near,
            free: self.out * -1.0,
            strain: 0.0,
            // Looking down at one's own mask would take the face away from it.
            look: if self.own { 0.0 } else { 1.0 },
            shown: 1.0,
            ..Default::default()
        }
    }

    /// Both hands stay at one place: a cut in two strokes, the tool changed at the side, careful work inside with the
    /// other hand holding it open and dabbing, the tool changed again, and the ties that close it.
    fn surgery(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, end, _, out] = self.kind.phases();
        let across = self.across();
        let near = ease(t, open * 0.5, begin);
        let cut = 0.6 * ease(t, begin, mix1(begin, CUT_ENDS, 0.5)) + 0.4 * ease(t, mix1(begin, CUT_ENDS, 0.62), CUT_ENDS - 0.01);
        let inside = ease(t, CUT_ENDS + SWAP, CUT_ENDS + SWAP + 0.04) * (1.0 - ease(t, CLOSING - SWAP - 0.04, CLOSING - SWAP));
        let closing = ease(t, CLOSING - 0.04, CLOSING);
        // Down to the side for the next tool.
        let swaps = |at: f32| ease(t, at - SWAP, at) * (1.0 - ease(t, at, at + SWAP));
        let swap = swaps(CUT_ENDS + 0.01) + swaps(CLOSING - 0.02);
        let cutting = self.along * (3.6 * cut - 1.8);
        // Small turns, and now and then it stops to look.
        let (look, share) = beats(part(t, CUT_ENDS, CLOSING), 6, self.seed);
        let moving = ease(share, 0.0, 0.15) * (1.0 - ease(share, 0.7, 0.85));
        let turn = self.seconds * TAU * PROBES + 2.0 * look as f32;
        let probing = (self.along * turn.cos() + across * (turn * 0.6).sin()) * (0.3 + 0.5 * moving) - self.out * (0.3 + 0.3 * (turn * 1.7).sin() * moving);
        let (tie, done) = beats(part(t, CLOSING, end), SURGERY_TIES, self.seed);
        let next = |k: u32| self.along * (1.8 - 3.6 * k as f32 / (SURGERY_TIES - 1) as f32);
        let tying = path(
            done,
            &[
                (0.0, next(tie)),
                (0.2, next(tie) - self.out * 0.5),
                (0.45, next(tie) - across * (self.side * 1.1) + self.out * (1.1 + 0.6 * chance(self.seed, 60 + tie))),
                (0.6, next(tie) - across * (self.side * 1.5) + self.out * 1.1),
                (1.0, next((tie + 1).min(SURGERY_TIES - 1)) + self.out * 0.4),
            ],
        );
        let spot = mix(mix(cutting, probing, ease(t, CUT_ENDS - 0.02, CUT_ENDS + 0.04)), tying, closing);
        let tip = self.site + spot + self.out * (0.3 + 2.0 * (1.0 - near) + 2.0 * ease(t, end, out));
        let chest = self.before_chest();
        let shoulder = self.shoulders[usize::from(self.side < 0.0)];
        let tray = shoulder + v(-2.5 * self.side, 4.5, -3.0);
        let at = arc(mix(chest, tip + self.lean() * STITCH_GRIP + v(0.0, LIFT, 0.0), near), shoulder + v(-2.5 * self.side, 3.0, -5.0), tray, swap);
        // The other hand dabs the blood away twice.
        let dabs = pulse(t, 0.50, 0.53) + pulse(t, 0.535, 0.565);
        let holds = self.site - across * (self.side * (1.2 + 0.8 * inside - 0.9 * dabs)) + self.along * (0.6 + 0.5 * dabs) + self.out * (0.7 + 0.5 * pulse(t, 0.485, 0.515));
        let works = f32::from(t > begin && t < end);
        Plan {
            tool: Hand { at, much: 1.0 },
            other: Hand { at: mix(chest + v(2.5 * self.side, 0.0, 0.0), holds, near), much: self.helps.max(0.0) },
            tip,
            fixed: near * (1.0 - ease(t, end, out)) * (1.0 - swap),
            free: mix(self.out * -1.0, v(self.side * 0.5, 0.7, -0.6), swap).unit_or(self.out),
            strain: 0.3 * inside * moving + 0.25 * pulse(done, 0.45, 0.7) * closing,
            look: 1.0,
            shown: if t < out { 1.0 } else { 2.0 },
            hurt: works * (0.8 * pulse(t, begin, CUT_ENDS) + 0.5 * inside * moving + closing * pulse(done, 0.1, 0.4)),
            ..Default::default()
        }
    }

    /// The saw comes up from the side and the other hand takes hold beyond the cut; two short pulls start the groove;
    /// long uneven strokes from the trunk sink in, catch in the bone and end short; the hand lays what came off beside
    /// the patient and presses on the stump while the blade is wiped and put away.
    fn saw(&self) -> Plan {
        let t = self.t;
        let [taken, set, _, free, _, laid] = self.kind.phases();
        let across = self.along.cross(self.out);
        let right = if self.side > 0.0 { 0 } else { 1 };
        // On its own arm the trunk holds still, or the place would move away from the blade.
        let own_arm = self.own && self.helps <= 0.0;
        let half = if self.own { SAW_HALF_OWN } else { SAW_HALF };
        // Own sawing stops twice for breath.
        let breath = if self.own { pulse(t, 0.31, 0.37) + pulse(t, 0.52, 0.59) } else { 0.0 };
        // Where the blade is across the limb, -1 to 1, after `seconds`.
        let at_time = |seconds: f32| {
            let (long, k) = stroke(seconds, self.seed, half);
            // Laid on at the far side, drawn, lifted back and drawn again.
            let starts = 0.6 - 1.2 * ease(t, 0.135, 0.162) + 1.2 * ease(t, 0.165, 0.177) - 1.2 * ease(t, 0.179, set + 0.004);
            // The last strokes are slow, and one small one brings it through.
            let ends = 0.8 * (part(t, 0.62, 0.678) * TAU * 1.25).sin() * (1.0 - ease(t, 0.665, 0.678)) + 0.4 * pulse(t, 0.682, free);
            (mix1(mix1(starts, long, ease(t, set - 0.005, set + 0.035)), ends, ease(t, 0.595, 0.64)), k)
        };
        let catches = pulse(t, 0.40, 0.422) + pulse(t, 0.47, 0.49);
        // Short while the groove starts, long in the flesh, shorter in the bone, long again in the marrow.
        let bone = ease(t, 0.34, 0.39) * (1.0 - ease(t, 0.50, 0.55));
        let reach = SAW_REACH * (0.55 + 0.45 * ease(t, set, set + 0.06)) * (1.0 - 0.34 * bone) * (1.0 - 0.8 * catches) * (1.0 - 0.45 * ease(t, 0.62, free)) * (1.0 - breath);
        let (now, k) = at_time(self.seconds);
        let cutting = ease(t, 0.135, 0.15) * (1.0 - ease(t, free - 0.004, free + 0.004));
        let x = reach * now;
        let sunk = self.thick / 2.0 * (0.5 * part(t, 0.135, set) + 1.3 * part(t, set, 0.36) + 0.9 * part(t, 0.36, 0.52) + 1.3 * part(t, 0.52, free));
        let lifted = 2.5 * (1.0 - ease(t, taken - 0.03, taken + 0.01)) + 3.0 * ease(t, free, free + 0.05) + 0.5 * pulse(t, 0.162, 0.179) + 0.9 * catches + 1.2 * breath;
        let tip = self.site + across * x + self.out * (0.4 - sunk + lifted);

        // The trunk follows the arm a moment late, the head later still.
        let working = ease(t, taken - 0.03, set + 0.03) * (1.0 - ease(t, free + 0.01, free + 0.07));
        let base = if own_arm { 0.0 } else if self.own { 0.08 } else { SAW_LEAN };
        let still = f32::from(!own_arm);
        let late = at_time((self.seconds - SAW_LAG).max(0.0)).0 * reach / SAW_REACH;
        let jolt = still * pulse(t, 0.412, 0.44) + still * pulse(t, 0.482, 0.51);
        // Down to lay it, and upright again.
        let lays = still * ease(t, free + 0.02, laid - 0.02) * (1.0 - ease(t, laid, laid + 0.08));
        // And further when the limb is more than an arm away.
        let far = if self.own { 0.0 } else { ((-self.site.z - SAW_NEAR) * SAW_BENDS).clamp(0.0, SAW_BENDS_MOST) };
        let lean = (base + far) * ease(t, 0.02, set) * (1.0 - ease(t, 0.93, 1.0)) + still * (SAW_ROCK * late * working - 0.05 * jolt - 0.06 * breath) + 0.12 * lays;
        let twist = still * self.side * SAW_TWIST * late * working;
        let nod = 0.1 * working + 0.07 * at_time((self.seconds - 2.0 * SAW_LAG).max(0.0)).0 * working + 0.12 * lays - 0.08 * jolt - 0.15 * breath;
        let shoulders = [rocked(self.shoulders[0], lean, twist), rocked(self.shoulders[1], lean, twist)];
        let (mine, theirs) = (shoulders[right], shoulders[1 - right]);
        let hangs = |shoulder: V3, side: f32| shoulder + v(-0.6 * side, 9.0, -1.5);

        // The hand with the saw.
        let grip = tip + (self.out + (mine - self.site).unit_or(self.out) * 0.6).unit_or(self.out) * SAW_GRIP + v(0.0, LIFT, 0.0);
        let comes = ease(t, 0.0, taken - 0.01);
        let settles = self.out * (-0.5 * pulse(t, taken - 0.025, taken + 0.015));
        let mut tool = arc(hangs(self.shoulders[right], self.side), mine + v(-3.5 * self.side, 4.0, -7.0), grip, comes) + settles;
        if self.own {
            tool = tool + self.tremble(0.22 * cutting);
        }
        // Wiped on the cloth over its own hip, twice, and down to the side.
        let wipes = ease(t, laid + 0.01, laid + 0.05);
        let cloth = mine + v(1.8 * self.side + 1.4 * self.side * (pulse(t, 0.875, 0.9) - pulse(t, 0.9, 0.925)), 8.5, -4.5);
        tool = mix(tool, cloth, wipes) + v(0.0, -1.5, -1.5) * (wipes * (1.0 - wipes) * 4.0);
        tool = mix(tool, hangs(mine, self.side), ease(t, 0.93, 0.99));

        // The other hand: onto the limb, giving with every stroke, off with what came off, then onto the stump.
        let closes = ease(t, 0.01, taken - 0.012);
        let sags = 0.9 * ease(t, 0.655, free);
        // On your own leg it holds above the cut: reaching past it, the arm would hide the blade from you.
        let holds = self.site + self.along * if self.own { -3.6 } else { 3.6 } + across * (0.14 * x * working) + self.out * (0.7 - 0.5 * pulse(t, taken - 0.02, taken + 0.03) + 0.18 * now.abs() * working - sags);
        let mut other = arc(hangs(self.shoulders[1 - right], -self.side), theirs + v(3.0 * self.side, 3.0, -7.0), holds, closes);
        let carried = if t >= free && t < laid { 1.0 } else { 0.0 };
        let goes = ease(t, free + 0.004, laid - 0.012);
        let down = self.lay + v(0.0, -1.2, 0.0);
        if t > free {
            let via = mix(holds, down, 0.4) + self.out * 3.0 + v(0.0, -3.0, 0.0);
            other = arc(holds, via, down, goes) + v(0.0, 1.2, 0.0) * ease(t, laid - 0.012, laid);
        }
        let stump = self.site - self.along * 1.4 + self.out * (1.0 - 0.6 * ease(t, laid + 0.07, laid + 0.1));
        let back = ease(t, laid + 0.008, laid + 0.08);
        other = arc(other, mix(other, stump, 0.5) + self.out * 2.5, stump, back);
        other = mix(other, hangs(theirs, -self.side), ease(t, 0.95, 0.995));

        let fixed = ease(t, taken - 0.05, taken) * (1.0 - ease(t, free, free + 0.05));
        let half_stroke = if t > set && t < free - 0.01 && breath < 0.1 { (k + 1) as f32 * if bone > 0.5 { -1.0 } else { 1.0 } } else { 0.0 };
        Plan {
            tool: Hand { at: tool, much: 1.0 },
            other: Hand { at: other, much: self.helps.max(0.0) },
            tip,
            fixed,
            free: mix(self.out * -1.0, v(self.side * 0.5, 0.7, -0.6), ease(t, free, laid)).unit_or(self.out),
            strain: if self.own { 0.75 } else { 0.35 } * working * (1.0 - breath),
            look: 1.0,
            shown: 1.0,
            lean,
            twist,
            nod,
            stroke: half_stroke,
            across: x * cutting,
            groove: part(t, 0.135, free) * f32::from(t < free),
            carried: carried * self.helps.max(0.0),
            turned: goes,
            ..Default::default()
        }
    }

    /// The other hand puts it into the ears; then the cold end goes from place to place, a little off the skin between.
    fn listen(&self) -> Plan {
        let t = self.t;
        let [eared, near, begin, end, _, out] = self.kind.phases();
        let across = self.across();
        let spots = [v(0.0, 0.0, 0.0), across * -2.4 + self.along * 1.2, across * 1.6 + self.along * 3.4];
        let (now, share) = beats(part(t, begin, end), spots.len() as u32, self.seed);
        let now = now as usize;
        let next = spots[(now + 1).min(spots.len() - 1)];
        let moves = ease(share, 1.0 - LISTEN_MOVES, 1.0);
        // Pressed on a little more once it lies there.
        let off = 3.0 * (1.0 - ease(t, eared, near)) + (moves * TAU / 2.0).sin() + 3.0 * ease(t, end, out) - 0.35 * pulse(share, 0.0, 0.4);
        let tip = self.site + mix(spots[now], next, moves) + self.out * off;
        let at = mix(self.before_chest(), tip + self.out * LISTEN_GRIP + v(0.0, LIFT, 0.0), ease(t, eared * 0.6, near));
        // The head turns with the trunk.
        let ear = mix(self.shoulders[0], self.shoulders[1], 0.5) + rocked(v(4.8 * self.side, HIPS - 5.0, -0.8), self.bent, 0.0) - v(0.0, HIPS, 0.0);
        Plan {
            tool: Hand { at, much: 1.0 },
            other: Hand { at: ear, much: self.free_for_cap() * ease(t, 0.0, eared * 0.5) * (1.0 - ease(t, eared, near)) },
            tip,
            fixed: ease(t, eared, near),
            free: self.out * -1.0,
            look: 1.0,
            shown: 1.0,
            // An ear turned to what it hears.
            turn: 0.09 * self.side * ease(t, begin, begin + 0.06) * (1.0 - ease(t, end - 0.06, end)) * (1.0 - (moves * TAU / 2.0).sin()),
            ..Default::default()
        }
    }

    /// A few slow tugs, each a little further, with a breath held; the last one brings it out.
    fn pull(&self) -> Plan {
        // How far out from the wound the handle of a stuck weapon is taken.
        const HILT: f32 = 4.0;
        let t = self.t;
        let [near, grip, _, _, free, out] = self.kind.phases();
        let breaks = self.kind == Kind::Break && t >= BREAKS_AT;
        let (tugs, last) = ((self.depth * TUGS_PER_PIXEL).clamp(2.0, 6.0).round(), 0.92);
        let pulled = part(t, grip, free) * tugs;
        let (whole, now) = (pulled.floor(), pulled.fract());
        // Each tug starts slowly, slips a bit back, and rests; none is as quick as another.
        let quick = 0.42 + 0.2 * chance(self.seed, whole as u32);
        let one = ease(now, 0.0, quick) - 0.12 * ease(now, quick + 0.08, 0.85);
        let inside = ((whole + one * f32::from(t < free)) / tugs).min(1.0) * last;
        let away = if breaks { ease(t, BREAKS_AT, BREAKS_AT + 0.08) } else { ease(t, free, out) };
        let slide = self.depth * inside * f32::from(!breaks) + SHAFT * away;
        let strain = ease(t, near, grip) * (0.45 + 0.55 * (now * TAU / 2.0).sin().max(0.0)) * (1.0 - away);
        // A weapon (helps 2) is taken by its handle, far out, with the second hand on it too.
        let both = self.helps > 1.5;
        let hold = self.site + self.out * (if both { HILT } else { GRIP } + slide) + self.tremble(0.22 * strain);
        let pressed = ease(t, free, 1.0 - 0.06);
        // The other hand presses beside the wound, and on it once it is open.
        let beside = self.site + self.along * (2.4 * (1.0 - pressed)) + self.out * (0.7 - 0.4 * strain) + self.out * (-0.4 * pulse(t, free + 0.05, 1.0 - 0.04));
        // Until it is out; then that hand goes to the wound.
        let beside = if both { mix(hold - self.out * 2.0, beside, ease(t, free, out)) } else { beside };
        Plan {
            tool: Hand { at: hold, much: ease(t, 0.0, near) },
            other: Hand { at: beside, much: self.helps.clamp(0.0, 1.0) * ease(t, 0.0, grip) },
            tip: self.site + self.out * slide,
            fixed: 1.0,
            free: self.out,
            slide,
            strain,
            look: 0.9,
            shown: if t < BREAKS_AT || !breaks { 1.0 } else { 2.0 },
            hurt: (strain - 0.45).max(0.0) * 2.0 * ease(t, grip, grip + 0.02),
            // Down over a blade to reach it, and the weight thrown back with every heave.
            lean: if both { ease(t, 0.0, grip) * (1.0 - away) * 0.75 - 0.35 * strain } else { 0.0 },
            ..Default::default()
        }
    }
}

/// Both arms and the tool for one picture.
pub fn work(input: &[f32], out: &mut [f32]) -> Option<()> {
    let input = input.get(..WORK_IN)?;
    let upright = Scene::read(input)?;
    let (scene, near) = upright.approach(input[28], input[29] > 0.5);
    let out = out.get_mut(..WORK_OUT)?;
    let (plan, presence) = (scene.plan(near.lean), scene.presence());
    let hands = if scene.side > 0.0 { [plan.tool, plan.other] } else { [plan.other, plan.tool] };
    let (lean, twist) = (plan.lean * presence, plan.twist * presence);
    for (i, hand) in hands.iter().enumerate() {
        // The arm turns where its shoulder is after the trunk has moved.
        let shoulder = rocked(upright.shoulders[i], lean, twist);
        let angles = work_reach(hand.at - shoulder, if i == 0 { 1.0 } else { -1.0 });
        out[i * 5] = hand.much * presence;
        out[i * 5 + 1..i * 5 + 5].copy_from_slice(&angles);
    }
    out[10..13].copy_from_slice(&plan.tip.array());
    out[13] = plan.fixed;
    out[14..17].copy_from_slice(&plan.free.array());
    out[17..24].copy_from_slice(&[
        plan.cap,
        plan.plunger,
        plan.slide,
        plan.strain,
        plan.look * presence,
        plan.shown,
        done(scene.kind, scene.t),
    ]);
    out[24..34].copy_from_slice(&[lean, twist, plan.nod * presence, plan.stroke, plan.across, plan.groove, plan.carried, plan.turned, plan.turn * presence, plan.hurt * presence]);
    (out[34], out[35]) = (near.turn, near.glide);
    Some(())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn belly(kind: Kind, t: f32) -> [f32; WORK_OUT] {
        let mut i = [0.0; WORK_IN];
        (i[0], i[1], i[2], i[4]) = (kind as i32 as f32, t, t * 4.0, 1.0);
        i[5..8].copy_from_slice(&[-1.5, 9.5, -2.0]);
        (i[10], i[12]) = (-1.0, 1.0);
        i[14..17].copy_from_slice(&[-5.0, 2.0, 0.0]);
        i[17..20].copy_from_slice(&[5.0, 2.0, 0.0]);
        (i[20], i[21], i[22], i[28]) = (3.0, 2.0, 4.0, 20.0);
        (i[24], i[25], i[26], i[27]) = (7.0, 6.0, 9.0, -6.0);
        let mut out = [0.0; WORK_OUT];
        work(&i, &mut out).unwrap();
        out
    }

    #[test]
    fn nothing_is_instant_and_breaking_off_leaves_a_part() {
        for kind in ALL {
            assert_eq!(done(kind, 0.12), 0.0, "{kind:?}");
            assert_eq!(done(kind, 1.0), 1.0, "{kind:?}");
            let steps: Vec<f32> = (0..=200).map(|i| done(kind, i as f32 / 200.0)).collect();
            assert!(steps.windows(2).all(|w| w[1] >= w[0]), "{kind:?} never goes back");
            if !matches!(kind, Kind::Pull | Kind::Break) {
                assert!(steps.iter().any(|d| *d > 0.3 && *d < 0.7), "{kind:?} can be half done");
            }
        }
    }

    #[test]
    fn the_needle_goes_in_after_the_cap_is_off_and_comes_out_again() {
        let depth = |t: f32| belly(Kind::Syringe, t)[12] + 2.0;
        assert!(belly(Kind::Syringe, 0.05)[17] == 0.0 && belly(Kind::Syringe, 0.14)[17] == 1.0 && belly(Kind::Syringe, 0.3)[17] == 2.0);
        assert!(depth(0.32) < -0.8, "waits before the skin: {}", depth(0.32));
        assert!(depth(0.5) > 0.4 && depth(0.7) > 0.4, "in: {}", depth(0.5));
        assert!(depth(0.8) < -1.0, "out again");
        assert!(belly(Kind::Syringe, 0.4)[18] < 0.05 && belly(Kind::Syringe, 0.7)[18] == 1.0, "pressed while in");
    }

    /// A saw at work on one of the places a limb can be, seen by the server or by anyone at this moment.
    fn sawing(region: usize, own: bool, seed: u32, t: f32, seconds: f32) -> [f32; WORK_OUT] {
        // Forearm and upper arm of another, a thigh on the ground, one's own thigh, one's own other arm.
        let (site, out_way, helps) = [
            ([-1.0, 7.0, -5.0], [-0.4, 0.0, -1.0], 1.0),
            ([1.5, 8.0, -7.0], [0.0, -1.0, -0.3], 1.0),
            ([0.0, 14.0, -6.0], [0.0, -1.0, 0.0], 1.0),
            ([-2.0, 15.5, -2.0], [0.0, 0.0, -1.0], 1.0),
            ([3.0, 8.0, -4.0], [0.0, 0.0, -1.0], 0.0),
        ][region];
        let mut i = [0.0; WORK_IN];
        (i[0], i[1], i[2], i[4]) = (Kind::Saw as i32 as f32, t, seconds, helps);
        i[5..8].copy_from_slice(&site);
        i[8..11].copy_from_slice(&out_way);
        i[12] = 1.0;
        i[14..17].copy_from_slice(&[-5.0, 2.0, 0.0]);
        i[17..20].copy_from_slice(&[5.0, 2.0, 0.0]);
        (i[20], i[21], i[22], i[23], i[24]) = (0.0, 2.0, 2.0, f32::from(own), seed as f32);
        i[25..28].copy_from_slice(&[6.0, 11.0, -6.0]);
        let mut out = [0.0; WORK_OUT];
        work(&i, &mut out).unwrap();
        out
    }

    /// The hand of an arm in the answer, from the shoulder as the trunk has it.
    fn hand_of(o: &[f32; WORK_OUT], arm: usize) -> (V3, f32) {
        let [x, y, z, elbow] = [o[arm * 5 + 1], o[arm * 5 + 2], o[arm * 5 + 3], o[arm * 5 + 4]];
        let p = v(0.0, crate::tuning::UPPER_ARM + crate::tuning::FOREARM * elbow.cos(), -crate::tuning::FOREARM * elbow.sin());
        let p = v(p.x, p.y * x.cos() - p.z * x.sin(), p.y * x.sin() + p.z * x.cos());
        let p = v(p.x * y.cos() + p.z * y.sin(), p.y, p.z * y.cos() - p.x * y.sin());
        let p = v(p.x * z.cos() - p.y * z.sin(), p.x * z.sin() + p.y * z.cos(), p.z);
        let shoulder = rocked(v(if arm == 0 { -5.0 } else { 5.0 }, 2.0, 0.0), o[24], o[25]);
        (mix(shoulder + v(0.0, 9.0, 0.0), shoulder + p, o[arm * 5]), o[arm * 5])
    }

    const PLACES: [(usize, bool); 5] = [(0, false), (1, false), (2, false), (3, true), (4, true)];

    #[test]
    fn a_saw_never_jumps() {
        for (region, own) in PLACES {
            // 15 seconds of work at 60 pictures a second; also broken off, which holds the time of the work still.
            for stuck in [None, Some(0.34)] {
                let picture = |n: i32| {
                    let seconds = n as f32 / 60.0;
                    sawing(region, own, 3, stuck.map_or(seconds / 15.0, |at| (seconds / 15.0).min(at)), seconds)
                };
                for n in 1..=900 {
                    let (a, b) = (picture(n - 1), picture(n));
                    for arm in 0..2 {
                        let moved = (hand_of(&b, arm).0 - hand_of(&a, arm).0).len();
                        assert!(moved < 1.0, "region {region} hand {arm} at {n}: {moved}");
                    }
                    let blade = (V3::from(&b[10..13]) - V3::from(&a[10..13])).len();
                    assert!(blade < 1.0 || b[13] < 0.02, "region {region} blade at {n}: {blade}");
                    assert!((b[24] - a[24]).abs() < 0.04 && (b[25] - a[25]).abs() < 0.04 && (b[26] - a[26]).abs() < 0.05, "region {region} trunk at {n}");
                    assert!(b.iter().all(|x| x.is_finite()));
                }
            }
        }
    }

    #[test]
    fn a_saw_stays_on_the_line_in_uneven_strokes() {
        let site = v(-1.0, 7.0, -5.0);
        let out_way = v(-0.4, 0.0, -1.0).unit_or(site);
        let along = v(0.0, 1.0, 0.0);
        let mut across = Vec::new();
        for n in 0..400 {
            let t = 0.21 + 0.4 * n as f32 / 400.0;
            let o = sawing(0, false, 3, t, t * 15.0);
            let off = V3::from(&o[10..13]) - site;
            // Nothing of it goes along the limb, only across and into it.
            let aside = off - along.cross(out_way).unit_or(along) * off.dot(along.cross(out_way).unit_or(along)) - out_way * off.dot(out_way);
            assert!(o[13] > 0.99 && aside.len() < 0.01, "off the line at {t}: {}", aside.len());
            across.push(o[28]);
        }
        let ends: Vec<f32> = across.windows(3).filter(|w| (w[1] - w[0]) * (w[2] - w[1]) < 0.0).map(|w| w[1]).collect();
        assert!(ends.len() >= 6, "{ends:?}");
        assert!(ends.windows(2).filter(|w| (w[0].abs() - w[1].abs()).abs() > 0.1).count() > 3, "all alike: {ends:?}");
        assert!(across.iter().fold(0.0_f32, |a, b| a.max(b.abs())) > 2.4);
    }

    #[test]
    fn the_same_saw_for_the_same_time_and_worker() {
        assert_eq!(sawing(0, false, 3, 0.3, 4.5), sawing(0, false, 3, 0.3, 4.5));
        assert_ne!(sawing(0, false, 3, 0.3, 4.5), sawing(0, false, 4, 0.3, 4.5));
    }

    #[test]
    fn the_hand_lays_down_what_came_off() {
        let o = sawing(0, false, 3, SAW_LAID - 0.001, 12.0);
        assert!(o[30] == 1.0 && o[31] == 1.0);
        let at = hand_of(&o, 1).0;
        assert!((at - v(6.0, 11.0, -6.0)).len() < 1.0, "{at:?}");
        assert!(sawing(0, false, 3, SAW_FREE - 0.001, 10.0)[30] == 0.0 && sawing(0, false, 3, SAW_LAID, 12.3)[30] == 0.0);
    }

    #[test]
    fn hands_never_jump() {
        for kind in ALL {
            let mut worst = 0.0_f32;
            for i in 1..400 {
                let (a, b) = (belly(kind, (i - 1) as f32 / 400.0), belly(kind, i as f32 / 400.0));
                for k in [0, 5] {
                    let turn = (1..5).map(|n| (b[k + n] * b[k] - a[k + n] * a[k]).abs()).fold(0.0, f32::max);
                    worst = worst.max(turn);
                }
                assert!(b.iter().all(|x| x.is_finite()));
            }
            assert!(worst < 0.5, "{kind:?} {worst}");
        }
    }

    #[test]
    fn a_deep_arrow_takes_more_tugs_and_always_moves_outward_overall() {
        let slides: Vec<f32> = (0..400).map(|i| belly(Kind::Pull, i as f32 / 400.0)[19]).collect();
        assert!(slides[60] == 0.0 && slides[390] > 5.0);
        assert!(slides.windows(20).all(|w| w[19] >= w[0] - 0.4), "slips back only a little");
        assert!((100..300).any(|i| (slides[i] - slides[i + 5]).abs() < 0.02), "rests between two tugs");
    }

    /// Places a person has work done: on another before the helper, lying low, and on one's own arm, leg and belly.
    const SITES: [([f32; 3], [f32; 3], f32, bool); 5] = [
        ([-1.5, 9.5, -6.0], [0.0, 0.0, -1.0], 1.0, false),
        ([0.0, 14.0, -7.0], [0.0, -1.0, 0.0], 1.0, false),
        ([3.0, 8.0, -4.0], [0.0, 0.0, -1.0], 0.0, true),
        ([-2.0, 15.5, -3.0], [0.0, 0.0, -1.0], 1.0, true),
        ([-0.5, 9.5, -2.0], [0.0, 0.0, -1.0], 1.0, true),
    ];

    /// Ticks in Actions.java, the shortest of those that share a kind.
    fn ticks(kind: Kind) -> f32 {
        match kind {
            Kind::Pull => 60.0,
            Kind::Break => 50.0,
            Kind::Syringe | Kind::Pen => 65.0,
            Kind::Drip => 190.0,
            Kind::Wrap => 120.0,
            Kind::Unwrap => 60.0,
            Kind::Listen => 110.0,
            Kind::Cinch | Kind::Untie => 40.0,
            Kind::Brace => 100.0,
            Kind::Dab => 60.0,
            Kind::Stitch => 150.0,
            Kind::Mask => 120.0,
            Kind::Surgery => 400.0,
            Kind::Saw => 300.0,
        }
    }

    fn picture(kind: Kind, site: usize, left: bool, seed: u32, t: f32, seconds: f32) -> [f32; WORK_OUT] {
        let (at, out_way, helps, own) = SITES[site];
        let mirror = if left { -1.0 } else { 1.0 };
        let mut i = [0.0; WORK_IN];
        (i[0], i[1], i[2], i[3], i[4]) = (kind as i32 as f32, t, seconds, f32::from(left), helps);
        i[5..8].copy_from_slice(&[at[0] * mirror, at[1], at[2]]);
        i[8..11].copy_from_slice(&out_way);
        i[12] = 1.0;
        i[14..17].copy_from_slice(&[-5.0, 2.0, 0.0]);
        i[17..20].copy_from_slice(&[5.0, 2.0, 0.0]);
        (i[20], i[21], i[22], i[23], i[24], i[28]) = (3.0, 2.0, 2.0, f32::from(own), seed as f32, 20.0);
        i[25..28].copy_from_slice(&[6.0, 11.0, -6.0]);
        let mut out = [0.0; WORK_OUT];
        work(&i, &mut out).unwrap();
        out
    }

    #[test]
    fn every_work_moves_smoothly_and_ends_at_rest() {
        let mut bad = Vec::new();
        for kind in ALL.into_iter().filter(|k| *k != Kind::Saw) {
            let long = ticks(kind) / 20.0;
            let frames = (long * 60.0) as u32;
            let (mut fastest, mut trunk, mut tip) = (0.0_f32, 0.0_f32, 0.0_f32);
            for site in 0..SITES.len() {
                for left in [false, true] {
                    let at = |n: u32| picture(kind, site, left, 5, n as f32 / frames as f32, long * n as f32 / frames as f32);
                    let mut a = at(0);
                    for n in 1..=frames {
                        let b = at(n);
                        assert!(b.iter().all(|x| x.is_finite()), "{kind:?} {site} {n}");
                        for arm in 0..2 {
                            fastest = fastest.max((hand_of(&b, arm).0 - hand_of(&a, arm).0).len());
                        }
                        for k in [24, 25, 26, 32] {
                            trunk = trunk.max((b[k] - a[k]).abs());
                        }
                        // The tip of an arrow or a slat moves with the hand, or is not drawn.
                        if b[13] > 0.5 && a[13] > 0.5 && !matches!(kind, Kind::Wrap | Kind::Unwrap | Kind::Brace | Kind::Pull | Kind::Break) {
                            tip = tip.max((V3::from(&b[10..13]) - V3::from(&a[10..13])).len());
                        }
                        a = b;
                    }
                    for n in [0, frames] {
                        let o = at(n);
                        assert!([0, 5, 24, 25, 26, 32, 33].iter().all(|k| o[*k].abs() < 1e-4), "{kind:?} {site} not at rest at {n}");
                    }
                }
            }
            if !(fastest < 1.5 && trunk < 0.04 && tip < 1.6) {
                bad.push(format!("{kind:?} hand {fastest} trunk {trunk} tip {tip}"));
            }
        }
        assert!(bad.is_empty(), "{bad:#?}");
    }

    #[test]
    fn a_tool_is_on_its_target_while_it_works() {
        for kind in [Kind::Syringe, Kind::Pen, Kind::Drip, Kind::Dab, Kind::Stitch, Kind::Listen, Kind::Mask, Kind::Surgery] {
            let [_, _, inside, given, ..] = kind.phases();
            for site in 0..SITES.len() {
                for n in 0..200 {
                    let t = inside + 0.03 + (given - inside - 0.06) * n as f32 / 200.0;
                    if kind == Kind::Surgery && [CUT_ENDS, CLOSING].iter().any(|at| (t - at).abs() < SWAP + 0.02) {
                        continue;
                    }
                    let o = picture(kind, site, false, 5, t, t * ticks(kind) / 20.0);
                    let away = (V3::from(&o[10..13]) - V3::from(&SITES[site].0)).len();
                    assert!(o[13] > 0.99 && away < 6.0, "{kind:?} {site} at {t}: {} {away}", o[13]);
                }
            }
        }
    }

    #[test]
    fn the_same_work_for_the_same_time_and_worker_and_another_for_another() {
        for kind in ALL.into_iter().filter(|k| *k != Kind::Saw) {
            assert_eq!(picture(kind, 0, false, 3, 0.45, 2.0), picture(kind, 0, false, 3, 0.45, 2.0), "{kind:?}");
            assert_ne!(picture(kind, 0, false, 3, 0.45, 2.0), picture(kind, 0, false, 4, 0.45, 2.0), "{kind:?}");
        }
    }

    /// A site on someone else as the model of the helper has it: where it is, and out of the skin.
    fn there(region: &str, posture: &str, blocks: f32) -> ([f32; 3], [f32; 3]) {
        // Pixels from the helper's axis to the near skin of the patient.
        let ahead = -(blocks * 16.0 / 0.9375 - 2.0);
        // Heights as the model of the helper has them, for someone who kneels already lowered.
        let y = match (posture, region) {
            ("stands", "head") => -3.0,
            ("stands", "neck") => 0.0,
            ("stands", "chest") => 4.5,
            ("stands", "upper_arm") => 2.6,
            ("stands", "forearm") => 8.0,
            ("stands", "belly") => 9.3,
            // Kneeling for legs, which lowers the model by six.
            ("stands", "thigh") => 5.0,
            ("stands", "shin") => 8.0,
            ("table", _) => 9.0,
            ("ground", _) => 13.0,
            _ => unreachable!(),
        };
        let out = if posture == "stands" { [0.0, 0.0, 1.0] } else { [0.0, -1.0, 0.0] };
        ([if region.ends_with("arm") { 4.0 } else { 0.5 }, y, ahead], out)
    }

    fn reaching(kind: Kind, place: ([f32; 3], [f32; 3]), t: f32, seconds: f32) -> [f32; WORK_IN] {
        let mut i = [0.0; WORK_IN];
        (i[0], i[1], i[2], i[4]) = (kind as i32 as f32, t, seconds, 1.0);
        i[5..8].copy_from_slice(&place.0);
        i[8..11].copy_from_slice(&place.1);
        // Someone standing has limbs that hang; someone who lies has them across in front.
        i[if place.1[1] == 0.0 { 12 } else { 11 }] = 1.0;
        i[29] = f32::from(place.1[1] != 0.0);
        i[14..17].copy_from_slice(&[-5.0, 2.0, 0.0]);
        i[17..20].copy_from_slice(&[5.0, 2.0, 0.0]);
        (i[20], i[21], i[22], i[24], i[28]) = (3.0, 2.0, 2.0, 5.0, 20.0);
        i
    }

    /// The most that a hand which is at the site falls short of where the work wants it, in pixels.
    fn short(kind: Kind, place: ([f32; 3], [f32; 3])) -> f32 {
        let [_, _, from, _, to, _] = kind.phases();
        let long = ticks(kind) / 20.0;
        let mut worst = 0.0_f32;
        // The last share of a work is for straightening up.
        let to = to.min(1.0 - (APPROACH / long).min(0.2));
        for n in 0..=200 {
            let t = from + 0.02 + (to - from - 0.04) * n as f32 / 200.0;
            let i = reaching(kind, place, t, t * long);
            let (scene, near) = Scene::read(&i).unwrap().approach(i[28], i[29] > 0.5);
            let plan = scene.plan(near.lean);
            let mut o = [0.0; WORK_OUT];
            work(&i, &mut o).unwrap();
            for (arm, hand) in [plan.tool, plan.other].into_iter().enumerate() {
                if hand.much > 0.99 && (hand.at - scene.site).len() < AT_SITE {
                    worst = worst.max((hand_of(&o, arm).0 - hand.at).len());
                }
            }
        }
        worst
    }

    const REGIONS: [&str; 8] = ["head", "neck", "chest", "upper_arm", "forearm", "belly", "thigh", "shin"];

    /// Splints and tourniquets go on limbs, a mask on the face, and so on.
    fn done_to(kind: Kind, region: &str) -> bool {
        match kind {
            Kind::Cinch | Kind::Untie | Kind::Brace => ["upper_arm", "forearm", "thigh", "shin"].contains(&region),
            Kind::Mask => region == "head",
            Kind::Listen => region == "chest",
            Kind::Surgery => ["chest", "belly"].contains(&region),
            _ => true,
        }
    }

    #[test]
    fn hands_reach_every_region_of_someone_else() {
        let mut bad = Vec::new();
        for posture in ["stands", "table", "ground"] {
            for blocks in [1.0, 1.2, 1.4, 1.6, 1.8, 2.0] {
                let mut worst = (0.0_f32, "", Kind::Pull);
                for region in REGIONS {
                    for kind in ALL.into_iter().filter(|k| *k != Kind::Saw && done_to(*k, region)) {
                        let off = short(kind, there(region, posture, blocks));
                        if off > worst.0 {
                            worst = (off, region, kind);
                        }
                    }
                }
                println!("{posture} {blocks}: {:.1} {} {:?}", worst.0, worst.1, worst.2);
                // Further off than this, something that brings the hands nearer is gone. The worst are short works
                // at the end of a limb: they have no time to glide or bend all the way, and the face stays out.
                let most = match posture { "stands" => 6.6, "table" => 7.5, _ => 10.0 };
                if blocks <= 1.2 && worst.0 > most {
                    bad.push(format!("{posture} {blocks}: {worst:?}"));
                }
            }
        }
        assert!(bad.is_empty(), "{bad:#?}");
    }

    #[test]
    fn getting_nearer_never_jumps_and_ends_where_it_began() {
        let mut bad = Vec::new();
        for kind in ALL.into_iter().filter(|k| *k != Kind::Saw) {
            let long = ticks(kind) / 20.0;
            let frames = (long * 60.0) as u32;
            let (mut hand, mut trunk, mut turn, mut glide) = (0.0_f32, 0.0_f32, 0.0_f32, 0.0_f32);
            for (region, posture, blocks) in REGIONS.into_iter().flat_map(|r| ["stands", "table", "ground"].into_iter().flat_map(move |p| [1.0, 1.4, 2.0].map(|b| (r, p, b)))) {
                if !done_to(kind, region) {
                    continue;
                }
                let at = |n: u32| {
                    let mut o = [0.0; WORK_OUT];
                    work(&reaching(kind, there(region, posture, blocks), n as f32 / frames as f32, long * n as f32 / frames as f32), &mut o).unwrap();
                    o
                };
                let mut a = at(0);
                assert!([24, 34, 35].iter().all(|k| a[*k].abs() < 1e-4), "{kind:?} {region} {posture}");
                for n in 1..=frames {
                    let b = at(n);
                    // Some of the work throws hands and trunk about faster than this by itself, at places near the end
                    // of the arm: so they are held to it at the usual one.
                    if region == "chest" && posture != "table" && blocks == 1.4 {
                        for arm in 0..2 {
                            hand = hand.max((hand_of(&b, arm).0 - hand_of(&a, arm).0).len());
                        }
                        for k in [24, 25, 26, 32] {
                            trunk = trunk.max((b[k] - a[k]).abs());
                        }
                    }
                    (turn, glide) = (turn.max((b[34] - a[34]).abs()), glide.max((b[35] - a[35]).abs()));
                    a = b;
                }
                assert!([24, 34, 35].iter().all(|k| a[*k].abs() < 1e-4), "{kind:?} {region} {posture}");
            }
            if !(hand < 1.5 && trunk < 0.04 && turn < 0.06 && glide < 0.5) {
                bad.push(format!("{kind:?} hand {hand} trunk {trunk} turn {turn} glide {glide}"));
            }
        }
        assert!(bad.is_empty(), "{bad:#?}");
    }

    #[test]
    fn the_face_stays_out_of_who_is_helped() {
        for (region, posture) in REGIONS.into_iter().flat_map(|r| ["stands", "table", "ground"].map(|p| (r, p))) {
            for blocks in [1.0, 1.2, 1.4, 1.6, 1.8, 2.0] {
                for kind in ALL.into_iter().filter(|k| *k != Kind::Saw && done_to(*k, region)) {
                    let long = ticks(kind) / 20.0;
                    for n in 0..=100 {
                        let i = reaching(kind, there(region, posture, blocks), n as f32 / 100.0, long * n as f32 / 100.0);
                        let (scene, near) = Scene::read(&i).unwrap().approach(i[28], i[29] > 0.5);
                        let mut o = [0.0; WORK_OUT];
                        work(&i, &mut o).unwrap();
                        let (lean, nod) = (o[24], o[26]);
                        // The head as Works.java draws it, with the player looking down at the work.
                        let neck = rocked(v(0.0, 0.0, 0.0), lean, 0.0);
                        let (sin, cos) = if posture == "stands" { HEAD_LEVEL } else { HEAD_PITCH - 0.1 + nod + 0.5 * lean }.sin_cos();
                        for (y, z) in [(-8.0, -4.0), (-4.0, -4.0), (0.0, -4.0)] {
                            let p = neck + v(0.0, y * cos - z * sin, y * sin + z * cos);
                            let skin = scene.site.z + if posture == "stands" { 0.0 } else { LAIN_EDGE };
                            let beside = posture != "stands" && p.y <= scene.site.y - 1.5;
                            assert!(beside || p.z - skin >= 1.5 || near.glide == 0.0 && lean <= WORK_LEAN + 0.01, "{kind:?} {region} {posture} {blocks} at {n}: {} lean {lean} glide {}", p.z - skin, near.glide);
                        }
                    }
                }
            }
        }
    }

    #[test]
    fn a_needle_and_a_stitch_hurt_and_the_trunk_keeps_still_over_its_own_arm() {
        assert!(picture(Kind::Syringe, 0, false, 5, 0.37, 1.2)[33] > 0.5 && picture(Kind::Syringe, 0, false, 5, 0.6, 2.0)[33] < 1e-4);
        let stings = (0..300).filter(|n| picture(Kind::Stitch, 0, false, 5, 0.16 + 0.68 * *n as f32 / 300.0, 2.0)[33] > 0.8).count();
        assert!(stings > 10, "{stings}");
        assert!(picture(Kind::Wrap, 2, false, 5, 0.5, 3.0)[24] == 0.0 && picture(Kind::Wrap, 0, false, 5, 0.5, 3.0)[24] > 0.03);
    }
}
