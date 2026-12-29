//! Work with a medical item, from picking it up to letting go: how far each phase is, where both hands are, where the
//! tool points and how much of the treatment has arrived. Everything follows from the time alone, so the server and
//! every player who watches agree on it.

use crate::limbs::work_reach;
use crate::tuning::*;
use rhc_core::math::{v, V3};
use std::f32::consts::TAU;

/// Numbers for one picture, in the order that Works.java writes and reads them.
pub const WORK_IN: usize = 24;
pub const WORK_OUT: usize = 24;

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
            Kind::Saw => [0.05, 0.12, 0.14, 0.92, 0.94, 0.97],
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

fn mix(a: V3, b: V3, t: f32) -> V3 {
    a * (1.0 - t) + b * t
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
        })
    }

    /// 0 at both ends of the work, 1 in between.
    fn presence(&self) -> f32 {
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
        let tool = mix(mix(chest, at_site, near), self.rub(), gone);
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
        let at = mix(chest, tip + self.lean() * DAB_GRIP + v(0.0, LIFT, 0.0), near);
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
        let at = mix(chest, tip + self.lean() * STITCH_GRIP + v(0.0, LIFT, 0.0), near);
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

    /// Long strokes across the limb that sink in as they go, while the other hand holds it.
    fn saw(&self) -> Plan {
        let t = self.t;
        let [_, _, begin, end, _, out] = self.kind.phases();
        let across = self.along.cross(self.out);
        let near = ease(t, 0.0, begin);
        let run = ease(t, begin, begin + 0.05) * (1.0 - ease(t, end - 0.05, end));
        let stroke = (self.seconds * TAU * SAW_STROKES).sin() * run;
        let sunk = SAW_SINKS * part(t, begin, end) * (1.0 - ease(t, end, out));
        let tip = self.site + across * (SAW_REACH * stroke) + self.out * (0.4 - sunk + 2.5 * (1.0 - near) + 2.5 * ease(t, end, out));
        let chest = self.before_chest();
        let at = mix(chest, tip + self.lean() * SAW_GRIP + v(0.0, LIFT, 0.0), near);
        let holds = self.site + self.along * 3.6 + self.out * 0.7;
        Plan {
            tool: Hand { at, much: 1.0 },
            other: Hand { at: mix(chest + v(2.5 * self.side, 0.0, 0.0), holds, near), much: self.helps.max(0.0) },
            tip,
            fixed: near * (1.0 - ease(t, end, out)),
            free: self.out * -1.0,
            strain: 0.35 * run,
            look: 1.0,
            shown: if t < out { 1.0 } else { 2.0 },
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
    for (i, hand) in hands.iter().enumerate() {
        let angles = work_reach(hand.at - scene.shoulders[i], if i == 0 { 1.0 } else { -1.0 });
        out[i * 5] = hand.much * presence;
        out[i * 5 + 1..i * 5 + 5].copy_from_slice(&angles);
    }
    out[10..13].copy_from_slice(&plan.tip.array());
    out[13] = plan.fixed;
    out[14..17].copy_from_slice(&plan.free.array());
    out[17..].copy_from_slice(&[
        plan.cap,
        plan.plunger,
        plan.slide,
        plan.strain,
        plan.look * presence,
        plan.shown,
        done(scene.kind, scene.t),
    ]);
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

    #[test]
    fn a_saw_goes_to_and_fro_across_the_limb() {
        // Where the blade is across the limb, over the middle of the work.
        let across: Vec<f32> = (120..360).map(|i| belly(Kind::Saw, i as f32 / 400.0)[10]).collect();
        let turns = across.windows(3).filter(|w| (w[1] - w[0]) * (w[2] - w[1]) < 0.0).count();
        assert!(turns >= 3, "{turns}");
        let reach = across.iter().fold(f32::MIN, |a, b| a.max(*b)) - across.iter().fold(f32::MAX, |a, b| a.min(*b));
        assert!(reach > 4.0, "{reach}");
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
