//! Work with a medical item, from picking it up to letting go: how far each phase is, where both hands are, where the
//! tool points and how much of the treatment has arrived. Everything follows from the time alone, so the server and
//! every player who watches agree on it.

use crate::limbs::work_reach;
use crate::tuning::*;
use rhc_core::math::{v, V3};
use std::f32::consts::TAU;

/// Numbers for one picture, in the order that Works.java writes and reads them.
pub const WORK_IN: usize = 28;
pub const WORK_OUT: usize = 32;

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

/// Where the work happens, in the pixels of a model: y down, front -z.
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

    /// From one place to the site, not in a straight line but lifted a little off the skin on the way.
    fn swing(&self, from: V3, to: V3, t: f32) -> V3 {
        mix(from, to, t) + self.out * (BOW * (t * TAU / 2.0).sin())
    }

    fn tremble(&self, size: f32) -> V3 {
        let s = self.seconds * 47.0;
        v(s.sin(), (s * 1.31).sin(), (s * 0.83).cos()) * size
    }

    fn plan(&self) -> Plan {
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

    /// Cap off in front of the chest, to the site, in, press, hold, out, and a rub over the spot.
    fn inject(&self) -> Plan {
        let t = self.t;
        let [uncapped, aimed, inside, given, held, out] = self.kind.phases();
        let (lean, near) = (self.lean(), ease(t, uncapped, aimed));
        // It stops short of the skin, and then goes in at once; a pen needs a swing.
        let swing = if self.kind == Kind::Pen { 3.5 } else { 1.6 };
        let gap = swing * (1.0 - part(t, aimed, inside).powi(2)) + 3.0 * ease(t, held, out)
            - NEEDLE_IN * ease(t, aimed, inside) * (1.0 - ease(t, held, out));
        let steady = self.tremble(0.12 * near);
        let tip = self.site + lean * gap + steady;
        // The tool lies on top of the hand, where it can be seen.
        let at_site = tip + lean * TOOL + v(0.0, LIFT, 0.0);
        let chest = self.before_chest();
        let gone = ease(t, out, out + 0.06);
        let tool = mix(self.swing(chest, at_site, near), self.rub(), gone);
        // The other hand pulls the cap off sideways and drops it, then steadies the skin.
        let pulled = ease(t, uncapped * 0.45, uncapped);
        let to_cap = chest + v(2.0 * self.side, 0.4, -1.4) + v(3.0 * self.side, 1.2, 0.4) * pulled;
        let steadies = self.site + self.along * 2.6 + self.out * 0.8;
        let holds = self.helps * near * (1.0 - gone);
        let caps = self.free_for_cap() * (1.0 - near);
        Plan {
            tool: Hand { at: tool, much: 1.0 },
            other: Hand { at: mix(to_cap, steadies, near), much: caps.max(holds) },
            tip,
            fixed: near * (1.0 - gone),
            free: v(self.side, -0.1, -0.35).unit_or(self.out),
            cap: if t < uncapped * 0.45 {
                0.0
            } else if t < uncapped + 0.05 {
                1.0
            } else {
                2.0
            },
            plunger: ease(t, inside, given),
            strain: ease(t, aimed - 0.04, inside) * (1.0 - ease(t, inside + 0.08, given)) * 0.7,
            look: 1.0,
            shown: if t < out + 0.02 { 1.0 } else { 2.0 },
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
        let across = self.along.cross(self.out);
        self.site + self.out * 1.6 + self.along * (0.8 * turn.cos()) + across * (0.8 * turn.sin())
    }

    /// The needle goes in and stays; then the hand lifts the bag until it has run through.
    fn drip(&self) -> Plan {
        let t = self.t;
        let [uncapped, aimed, inside, given, _, out] = self.kind.phases();
        let mut plan = self.inject();
        let up = ease(t, inside, inside + 0.13) * (1.0 - ease(t, given, given + 0.09));
        let sway = v((self.seconds * 1.1).sin(), 0.0, (self.seconds * 0.8).cos()) * 0.35;
        let high = self.shoulders[usize::from(self.side < 0.0)] + v(1.0 * self.side, -4.0, -7.2) + sway;
        plan.tool.at = mix(plan.tool.at, high, up);
        plan.fixed = f32::from(t >= uncapped && t < out) * ease(t, uncapped, aimed);
        // How empty the bag is.
        plan.plunger = part(t, inside + 0.13, given);
        plan.strain *= 0.6;
        plan.look = 1.0 - 0.25 * up;
        plan
    }

    /// Several turns around the limb, then a knot; or the same backwards.
    fn wrap(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, end, _, out] = self.kind.phases();
        let back = self.kind == Kind::Unwrap;
        let turns = if back { UNWRAPS } else { WRAPS };
        let wound = part(t, begin, end);
        let across = self.along.cross(self.out);
        let ring = |angle: f32, along: f32| self.ring(angle, along);
        let angle = wound * turns * TAU * if back { -1.0 } else { 1.0 };
        let along = 2.4 * (wound - 0.5) * if back { -1.0 } else { 1.0 };
        let near = ease(t, open * 0.5, begin);
        let chest = self.before_chest();
        // Knot: together over the site, then two short tugs apart.
        let knot = ease(t, end, end + 0.05) * (1.0 - ease(t, out, 1.0));
        let tug = [0.05, 0.10].iter().map(|at| (part(t, end + at, end + at + 0.035) * TAU / 2.0).sin()).sum::<f32>();
        let apart = across * (1.2 + 1.8 * tug);
        let tie = self.site + self.out * 1.8;
        let tool = mix(mix(chest, ring(angle, along), near), tie + apart, knot);
        let other = mix(chest + v(2.5 * self.side, 0.0, 0.0), ring(angle + TAU / 2.0, along), near);
        Plan {
            tool: Hand { at: tool, much: 1.0 },
            other: Hand { at: mix(other, tie - apart, knot), much: self.helps.max(0.0) },
            free: self.along,
            // The roll gets thinner, or thicker again.
            plunger: if back { 1.0 - wound } else { wound },
            strain: 0.35 * tug,
            look: 1.0,
            shown: if t < end || back { 1.0 } else { 2.0 },
            ..Default::default()
        }
    }

    /// A place on a turn around the limb.
    fn ring(&self, angle: f32, along: f32) -> V3 {
        let across = self.along.cross(self.out);
        // No hand fits between arm and body, so the far half is flat: there the hands pass it on.
        let (front, side) = (angle.cos(), angle.sin());
        let front = if front > 0.0 { front } else { front * 0.25 };
        self.site - self.out * self.thick
            + self.out * ((self.thick + 1.7) * front)
            + across * ((self.wide + 1.7) * side)
            + self.along * along
    }

    /// Once around with the strap, then the rod above the wound is turned until it is tight.
    fn cinch(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, wrapped, turned, out] = self.kind.phases();
        let across = self.along.cross(self.out);
        let near = ease(t, open * 0.5, begin);
        let chest = self.before_chest();
        let wound = part(t, begin, wrapped);
        let turning = ease(t, wrapped, wrapped + 0.06) * (1.0 - ease(t, turned, out));
        let twist = part(t, wrapped + 0.04, turned) * CINCH_TURNS * TAU;
        let rod = self.site + self.out * 1.6;
        let circle = rod + across * (CINCH_REACH * twist.cos()) + self.along * (CINCH_REACH * twist.sin());
        let tool = mix(mix(chest, self.ring(wound * CINCH_WRAP * TAU, 0.0), near), circle, turning);
        // The other hand takes the end of the strap, then holds the band down while the rod turns.
        let other = mix(chest + v(2.5 * self.side, 0.0, 0.0), self.ring(wound * CINCH_WRAP * TAU + TAU / 2.0, 0.0), near);
        let holds = self.site + self.out * 0.8 - across * (2.4 * self.side);
        let effort = turning * part(t, wrapped, turned);
        Plan {
            tool: Hand { at: tool + self.tremble(0.2 * effort), much: 1.0 },
            other: Hand { at: mix(other, holds, turning), much: self.helps.max(0.0) },
            free: self.along,
            plunger: wound,
            strain: 0.6 * effort,
            look: 1.0,
            // The strap is on the limb after the wrap; the hand then holds only the rod.
            shown: if t < wrapped { 1.0 } else { 2.0 },
            ..Default::default()
        }
    }

    /// The rod is turned back while the other hand holds the band, then the strap is pulled away from the limb.
    fn untie(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, turned, pulled, out] = self.kind.phases();
        let across = self.along.cross(self.out);
        let near = ease(t, open * 0.5, begin);
        let chest = self.before_chest();
        let twist = -part(t, begin, turned) * TAU;
        let rod = self.site + self.out * 1.6;
        let circle = rod + across * (CINCH_REACH * twist.cos()) + self.along * (CINCH_REACH * twist.sin());
        let away = ease(t, pulled, out);
        let drawn = rod + self.out * (6.0 * away) + across * (5.0 * self.side * away);
        let tool = mix(mix(chest, circle, near), drawn, ease(t, turned, pulled));
        let holds = self.site + self.out * 0.8 - across * (2.4 * self.side);
        Plan {
            tool: Hand { at: tool, much: 1.0 },
            other: Hand { at: mix(chest + v(2.5 * self.side, 0.0, 0.0), holds, near), much: self.helps.max(0.0) },
            free: self.along,
            strain: 0.4 * ease(t, begin, begin + 0.05) * (1.0 - ease(t, turned - 0.05, turned)),
            look: 1.0,
            // The hand holds only the rod until the strap comes away with it.
            shown: if t < pulled { 2.0 } else { 1.0 },
            ..Default::default()
        }
    }

    /// A slat on each side, held by the other hand, then three turns of cloth down the limb.
    fn brace(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, laid, wrapped, out] = self.kind.phases();
        let across = self.along.cross(self.out);
        let near = ease(t, open * 0.5, begin);
        let chest = self.before_chest();
        let slat = |sign: f32| self.site + across * (sign * (self.wide + 1.0)) + self.out * 0.6;
        // Down one side, over to the other.
        let second = ease(t, (begin + laid) / 2.0 - 0.03, (begin + laid) / 2.0 + 0.05);
        let lay = mix(slat(self.side), slat(-self.side), second) + self.out * (2.0 * (second * TAU / 2.0).sin());
        let wound = part(t, laid, wrapped);
        let wrapping = ease(t, laid, laid + 0.06) * (1.0 - ease(t, wrapped, out));
        let angle = wound * 3.0 * TAU;
        let along = 3.0 * (wound - 0.5) * 2.0;
        let tool = mix(mix(chest, lay, near), self.ring(angle, along), wrapping);
        let holds = mix(chest + v(2.5 * self.side, 0.0, 0.0), self.site + self.out * 1.2 - across * (self.side * self.wide), near);
        let other = mix(holds, self.ring(angle + TAU / 2.0, along), wrapping);
        Plan {
            tool: Hand { at: tool, much: 1.0 },
            other: Hand { at: other, much: self.helps.max(0.0) },
            free: self.along,
            plunger: wound,
            strain: 0.0,
            look: 1.0,
            // 1: a slat in the hand; 2: the roll that ties them.
            shown: if t < laid {
                1.0
            } else if t < wrapped {
                2.0
            } else {
                3.0
            },
            ..Default::default()
        }
    }

    /// The bottle tipped over the wound, then three quick dabs with its mouth.
    fn dab(&self) -> Plan {
        let t = self.t;
        let [uncapped, aimed, inside, given, _, out] = self.kind.phases();
        let near = ease(t, uncapped, aimed);
        let across = self.along.cross(self.out);
        let dabs = part(t, inside, given) * DABS;
        let lift = 0.3 + 1.6 * (dabs * TAU / 2.0).sin().abs() * f32::from(t > inside && t < given);
        let tip = self.site
            + self.out * (lift + 2.5 * (1.0 - ease(t, aimed, inside)) + 2.5 * ease(t, given, out))
            + across * (0.6 * (dabs * 2.4).sin())
            + self.along * (0.5 * (dabs * 1.7).cos());
        let chest = self.before_chest();
        let at = self.swing(chest, tip + self.lean() * DAB_GRIP + v(0.0, LIFT, 0.0), near);
        // The other hand unscrews the cap, then holds the skin beside the wound.
        let cap = chest + v(2.0 * self.side, 0.4, -1.4);
        let holds = self.site + self.along * 3.0 + self.out * 0.8;
        Plan {
            tool: Hand { at, much: 1.0 },
            other: Hand { at: mix(cap, holds, near), much: self.helps.max(0.0) },
            tip,
            fixed: near * (1.0 - ease(t, given, out)),
            free: v(self.side, -0.6, -0.4).unit_or(self.out),
            plunger: part(t, inside, given),
            look: 1.0,
            shown: if t < out { 1.0 } else { 2.0 },
            ..Default::default()
        }
    }

    /// Down on one side of the cut, up on the other, pulled snug, and a step along.
    fn stitch(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, end, _, out] = self.kind.phases();
        let across = self.along.cross(self.out);
        let sewn = part(t, begin, end) * STITCHES;
        let (now, share) = (sewn.floor().min(STITCHES - 1.0), if sewn >= STITCHES { 1.0 } else { sewn.fract() });
        let spot = self.site + self.along * (1.0 * (now - (STITCHES - 1.0) / 2.0));
        // In, through and out: across the cut in the first half, then the hand draws the thread away.
        let through = ease(share, 0.0, 0.5);
        let drawn = ease(share, 0.5, 0.75) * (1.0 - ease(share, 0.85, 1.0));
        let tip = spot
            + across * (self.side * (1.1 - 2.2 * through))
            + self.out * (0.2 + 1.4 * (through * TAU / 2.0).sin() * (1.0 - share) + 2.2 * drawn)
            - across * (self.side * 1.5 * drawn);
        let near = ease(t, open * 0.5, begin);
        let chest = self.before_chest();
        let at = self.swing(chest, tip + self.lean() * STITCH_GRIP + v(0.0, LIFT, 0.0), near);
        let holds = self.site + self.along * 3.2 + self.out * 0.7;
        Plan {
            tool: Hand { at, much: 1.0 },
            other: Hand { at: mix(chest + v(2.5 * self.side, 0.0, 0.0), holds, near), much: self.helps.max(0.0) },
            tip,
            fixed: near * (1.0 - ease(t, end, out)),
            free: self.out * -1.0,
            plunger: sewn / STITCHES,
            strain: 0.25 * drawn,
            look: 1.0,
            shown: if t < out { 1.0 } else { 2.0 },
            ..Default::default()
        }
    }

    /// The mask comes down over nose and mouth and stays there, barely moving with the breaths.
    fn mask(&self) -> Plan {
        let t = self.t;
        let [_, over, inside, given, _, out] = self.kind.phases();
        let across = self.along.cross(self.out);
        let near = ease(t, 0.0, over) * (1.0 - ease(t, out, 1.0));
        let press = ease(t, over, inside) * (1.0 - ease(t, given, out));
        let breath = (self.seconds * TAU / MASK_BREATH).sin() * 0.15 * press;
        let tip = self.site + self.out * (MASK_GAP + 2.5 * (1.0 - press) + breath);
        let chest = self.before_chest();
        let at = mix(chest, tip + self.lean() * MASK_GRIP + v(0.0, LIFT, 0.0), near);
        // On another the other hand holds the head from the side; on oneself it helps to hold the mask.
        let steadies = if self.own {
            tip - across * (2.2 * self.side) + self.out * 1.4
        } else {
            self.site - across * (self.side * (self.wide + 0.8)) - self.out * (0.4 * self.thick)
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

    /// Both hands stay at one place: one slow cut, small careful turns inside while the other holds the wound open,
    /// and short ties to close it.
    fn surgery(&self) -> Plan {
        let t = self.t;
        let [open, _, begin, end, _, out] = self.kind.phases();
        let across = self.along.cross(self.out);
        let near = ease(t, open * 0.5, begin);
        let cut = ease(t, begin, CUT_ENDS);
        let inside = ease(t, CUT_ENDS, CUT_ENDS + 0.04) * (1.0 - ease(t, CLOSING - 0.04, CLOSING));
        let close = part(t, CLOSING, end);
        let turn = self.seconds * TAU * PROBES;
        let cutting = self.along * (3.6 * cut - 1.8);
        let probing = (self.along * turn.cos() + across * (turn * 0.6).sin()) * 0.7 - self.out * (0.3 + 0.25 * (turn * 1.7).sin());
        let tying = self.along * (1.8 - 3.6 * close) + across * (0.7 * (close * SURGERY_TIES * TAU).sin()) + self.out * (0.8 * (close * SURGERY_TIES * TAU / 2.0).sin().abs());
        let spot = mix(mix(cutting, probing, inside), tying, ease(t, CLOSING - 0.04, CLOSING));
        let tip = self.site + spot + self.out * (0.3 + 2.0 * (1.0 - near) + 2.0 * ease(t, end, out));
        let chest = self.before_chest();
        let at = mix(chest, tip + self.lean() * STITCH_GRIP + v(0.0, LIFT, 0.0), near);
        let holds = self.site - across * (self.side * (1.2 + 0.8 * inside)) + self.along * 0.6 + self.out * 0.7;
        Plan {
            tool: Hand { at, much: 1.0 },
            other: Hand { at: mix(chest + v(2.5 * self.side, 0.0, 0.0), holds, near), much: self.helps.max(0.0) },
            tip,
            fixed: near * (1.0 - ease(t, end, out)),
            free: self.out * -1.0,
            strain: 0.3 * inside,
            look: 1.0,
            shown: if t < out { 1.0 } else { 2.0 },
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
        let across = self.along.cross(self.out);
        let spots = [v(0.0, 0.0, 0.0), across * -2.4 + self.along * 1.2, across * 1.6 + self.along * 3.4];
        let heard = part(t, begin, end) * spots.len() as f32;
        let (now, share) = ((heard as usize).min(spots.len() - 1), heard.fract());
        let next = spots[(now + 1).min(spots.len() - 1)];
        let moves = ease(share, 1.0 - LISTEN_MOVES, 1.0);
        let off = 3.0 * (1.0 - ease(t, eared, near)) + (moves * TAU / 2.0).sin() + 3.0 * ease(t, end, out);
        let tip = self.site + mix(spots[now], next, moves) + self.out * off;
        let at = mix(self.before_chest(), tip + self.out * LISTEN_GRIP + v(0.0, LIFT, 0.0), ease(t, eared * 0.6, near));
        let ear = mix(self.shoulders[0], self.shoulders[1], 0.5) + v(4.8 * self.side, -5.0, -0.8);
        Plan {
            tool: Hand { at, much: 1.0 },
            other: Hand { at: ear, much: self.free_for_cap() * ease(t, 0.0, eared * 0.5) * (1.0 - ease(t, eared, near)) },
            tip,
            fixed: ease(t, eared, near),
            free: self.out * -1.0,
            look: 1.0,
            shown: 1.0,
            ..Default::default()
        }
    }

    /// A few slow tugs, each a little further, with a breath held; the last one brings it out.
    fn pull(&self) -> Plan {
        let t = self.t;
        let [near, grip, _, _, free, out] = self.kind.phases();
        let breaks = self.kind == Kind::Break && t >= BREAKS_AT;
        let (tugs, last) = ((self.depth * TUGS_PER_PIXEL).clamp(2.0, 6.0).round(), 0.92);
        let pulled = part(t, grip, free) * tugs;
        let (whole, now) = (pulled.floor(), pulled.fract());
        // Each tug starts slowly, slips a bit back, and rests.
        let one = ease(now, 0.0, 0.5) - 0.12 * ease(now, 0.55, 0.8);
        let inside = ((whole + one * f32::from(t < free)) / tugs).min(1.0) * last;
        let away = if breaks { ease(t, BREAKS_AT, BREAKS_AT + 0.08) } else { ease(t, free, out) };
        let slide = self.depth * inside * f32::from(!breaks) + SHAFT * away;
        let strain = if away > 0.0 { 0.0 } else { ease(t, near, grip) * (0.45 + 0.55 * (now * TAU / 2.0).sin().max(0.0)) };
        let hold = self.site + self.out * (GRIP + slide) + self.tremble(0.22 * strain);
        let pressed = ease(t, free, 1.0 - 0.06);
        // The other hand presses beside the wound, and on it once it is open.
        let beside = self.site + self.along * (2.4 * (1.0 - pressed)) + self.out * 0.7;
        Plan {
            tool: Hand { at: hold, much: ease(t, 0.0, near) },
            other: Hand { at: beside, much: self.helps.max(0.0) * ease(t, 0.0, grip) },
            tip: self.site + self.out * slide,
            fixed: 1.0,
            free: self.out,
            slide,
            strain,
            look: 0.9,
            shown: if t < BREAKS_AT || !breaks { 1.0 } else { 2.0 },
            ..Default::default()
        }
    }
}

/// Both arms and the tool for one picture.
pub fn work(input: &[f32], out: &mut [f32]) -> Option<()> {
    let scene = Scene::read(input.get(..WORK_IN)?)?;
    let out = out.get_mut(..WORK_OUT)?;
    let (plan, presence) = (scene.plan(), scene.presence());
    let hands = if scene.side > 0.0 { [plan.tool, plan.other] } else { [plan.other, plan.tool] };
    let (lean, twist) = (plan.lean * presence, plan.twist * presence);
    for (i, hand) in hands.iter().enumerate() {
        // The arm turns where its shoulder is after the trunk has moved.
        let shoulder = if scene.kind == Kind::Saw { rocked(scene.shoulders[i], lean, twist) } else { scene.shoulders[i] };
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
    out[24..].copy_from_slice(&[lean, twist, plan.nod * presence, plan.stroke, plan.across, plan.groove, plan.carried, plan.turned]);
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
        (i[20], i[21], i[22]) = (3.0, 2.0, 4.0);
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
}
