//! Up and down ladders, vines, scaffolding and stairs. On a ladder hands and feet take the rungs one after another and
//! hold on while the body rises past them; on stairs the feet find the steps, and the hips rise and sink with the weight.
//! Nobody climbs like the next one, and nobody climbs twice the same way in a row.

use crate::crouch::foot;
use crate::spring::Spring;
use crate::tuning::*;
use std::f32::consts::{PI, TAU};

/// Weight; lean, lift and hips back; right arm and left arm (pitch, roll, elbow); right leg and left leg (hip, knee);
/// head pitch and yaw; roll of the body; turn towards the wall; how far the eye sinks in first person; the way
/// of climbing; how far it slides; how much the arms follow.
pub const CLIMB_OUT: usize = 22;

/// What Java says someone is on.
pub const LADDER: f32 = 1.0;
pub const VINE: f32 = 2.0;
pub const SCAFFOLD: f32 = 3.0;
pub const STAIRS: f32 = 4.0;

/// Everything about one body this needs to know.
pub struct Body {
    pub kind: f32,
    /// On a ladder: how far the body has to turn to face the wall, in radians.
    pub wall: f32,
    /// On stairs: where along the way up of the stair block the body is, 0 to 1, how high within its block, 0 to
    /// 1, and which way it goes: 1 up, -1 down, 0 neither.
    pub along: f32,
    pub height: f32,
    pub way: f32,
    /// Blocks per tick up, and forward.
    pub rise: f32,
    pub speed: f32,
    /// How bad each leg is, and whether each arm is there.
    pub bad: [f32; 2],
    pub arms: [bool; 2],
    pub tired: f32,
    /// The dead climb as if their limbs were borrowed.
    pub clumsy: bool,
    /// Sneaking on a ladder: it holds on where it is.
    pub holds: bool,
    pub upright: bool,
    /// Hanging by one hand after a slip (see slip.rs): 1 the right one holds, -1 the left, 0 both are on the rungs.
    pub hang: f32,
}

/// Right hand, left hand, right foot, left foot.
const RH: usize = 0;
const LH: usize = 1;
const RF: usize = 2;
const LF: usize = 3;

/// Ways up and down a ladder.
#[derive(Clone, Copy, PartialEq, Eq, Hash, Debug)]
pub enum Rungs {
    /// Right hand with left foot, then the other two: how most climb.
    Crossed,
    /// Hand and foot of the same side together.
    SameSide,
    /// One limb at a time, three always holding.
    Careful,
    /// Long reaches, quick moves, head up.
    Eager,
    /// Hips away from the ladder, head down, the arms straight between pulls.
    Tired,
    /// The bad leg only follows; the arms pull.
    Sparing,
    /// The dead: late, too hard on the rung, now and then a foot slips.
    Clumsy,
    /// Down with the feet on the rails and the hands loose.
    Slide,
}

impl Rungs {
    const ALL: [Rungs; 8] =
        [Rungs::Crossed, Rungs::SameSide, Rungs::Careful, Rungs::Eager, Rungs::Tired, Rungs::Sparing, Rungs::Clumsy, Rungs::Slide];

    /// For each limb where in the cycle its move starts, and how long the move takes.
    fn moves(self) -> ([f32; 4], f32) {
        match self {
            Rungs::Crossed | Rungs::Sparing => ([0.0, 0.5, 0.5, 0.0], 0.42),
            Rungs::SameSide => ([0.0, 0.5, 0.0, 0.5], 0.42),
            Rungs::Careful => ([0.0, 0.5, 0.75, 0.25], 0.22),
            Rungs::Eager => ([0.0, 0.5, 0.5, 0.0], 0.36),
            Rungs::Tired => ([0.0, 0.5, 0.5, 0.0], 0.48),
            Rungs::Clumsy => ([0.05, 0.5, 0.55, 0.0], 0.4),
            Rungs::Slide => ([0.0; 4], 1.0),
        }
    }
}

/// Ways up and down stairs.
#[derive(Clone, Copy, PartialEq, Eq, Hash, Debug)]
pub enum Steps {
    /// Each step with the other foot first.
    Turns,
    /// Always the right foot first, the left one joins it.
    Right,
    /// Always the left foot first.
    Left,
    /// Quick, leaning into it, little time with both feet down.
    Hurried,
    /// Eyes on the steps, slow hips.
    Watchful,
    /// A hand pushes on the leading knee.
    Heavy,
    /// The good leg up first and the bad one down first.
    Spared,
    /// The dead: stiff, late and unsteady.
    Stumbling,
}

impl Steps {
    const ALL: [Steps; 8] =
        [Steps::Turns, Steps::Right, Steps::Left, Steps::Hurried, Steps::Watchful, Steps::Heavy, Steps::Spared, Steps::Stumbling];
}

/// What someone on a ladder does while holding still; each for a few seconds.
#[derive(Clone, Copy, PartialEq, Eq, Hash, Debug)]
enum Rest {
    LookLeft,
    LookRight,
    LookDown,
    LookUp,
    RegripRight,
    RegripLeft,
    Lean,
    ShakeRight,
    ShakeLeft,
    Foot,
}

const RESTS: [Rest; 10] = [
    Rest::LookLeft,
    Rest::LookRight,
    Rest::LookDown,
    Rest::LookUp,
    Rest::RegripRight,
    Rest::RegripLeft,
    Rest::Lean,
    Rest::ShakeRight,
    Rest::ShakeLeft,
    Rest::Foot,
];

/// Pixels a hand or a foot moves up the rungs in one reach, at most.
const REACH: f32 = 7.0;
/// How far in front of the shoulder the rungs are, and of the hip, in pixels.
const HAND_AHEAD: f32 = 4.5;
const FOOT_AHEAD: f32 = 3.2;
/// The lowest hand above the shoulder, and the highest foot below the hip.
const HAND_LOW: f32 = 0.5;
const FOOT_LOW: f32 = 10.8;
/// How far a hand comes off the rung on its way, in pixels.
const OFF: f32 = 1.6;
/// Slower than this a ladder is held, in blocks per tick.
const STILL: f32 = 0.006;
/// Slipping down faster than someone climbs: the feet go to the rails.
const SLIDES: f32 = 0.2;
/// How quickly climbing begins and ends, and how quickly a stair walk does.
const TAKE: (f32, f32) = (11.0, 1.0);
const STAIR_TAKE: (f32, f32) = (9.0, 1.0);
/// How quickly a slip takes over the pose: a hand is gone at once.
const HANG_TAKE: (f32, f32) = (16.0, 1.0);
/// Seconds of one tick.
const TICK: f32 = 1.0 / TICKS;
/// How much the legs on stairs stay bent, in pixels.
const SAG: f32 = 0.8;

/// A small private die, so that every climber is different but always the same one.
#[derive(Default)]
struct Dice(u32);

impl Dice {
    fn roll(&mut self) -> f32 {
        self.0 ^= self.0 << 13;
        self.0 ^= self.0 >> 17;
        self.0 ^= self.0 << 5;
        (self.0 >> 8) as f32 / (1 << 24) as f32
    }

    fn between(&mut self, (from, to): (f32, f32)) -> f32 {
        from + (to - from) * self.roll()
    }

    /// One of the choices by their weights, never `last` again if anything else may be taken.
    fn pick(&mut self, weights: &[f32], last: Option<usize>) -> usize {
        let allowed = |i: usize| weights[i] > 0.0 && (Some(i) != last || weights.iter().enumerate().all(|(k, w)| k == i || *w <= 0.0));
        let total: f32 = (0..weights.len()).filter(|&i| allowed(i)).map(|i| weights[i]).sum();
        if total <= 0.0 {
            return last.unwrap_or(0);
        }
        let mut left = self.roll() * total;
        for i in (0..weights.len()).filter(|&i| allowed(i)) {
            left -= weights[i];
            if left <= 0.0 {
                return i;
            }
        }
        (0..weights.len()).rev().find(|&i| allowed(i)).unwrap_or(0)
    }
}

#[derive(Default)]
pub struct Climb {
    dice: Dice,
    weight: Spring,
    stairs: Spring,
    /// Where in the cycle of four moves, in cycles; grows on the way up.
    cycle: f32,
    rungs: Option<Rungs>,
    /// Cycles left before another way is chosen.
    keeps: f32,
    /// This cycle's own size and timing, a little off the plan.
    size: f32,
    late: [f32; 4],
    /// The cycle a jitter belongs to.
    jittered: i32,
    rest: Option<Rest>,
    resting: f32,
    rest_for: f32,
    /// A foot that slipped off a rung, pixels down.
    slip: Spring,
    wobble: Spring,
    look: [Spring; 2],
    lean: Spring,
    back: Spring,
    slide: Spring,
    /// Stairs: the way, the step it is on, which foot goes first on it and the size of this step.
    steps: Option<Steps>,
    step: i32,
    lead: usize,
    stride: f32,
    taken: u32,
    last: [f32; CLIMB_OUT],
    /// The last ways taken, also after getting off.
    was: Option<Rungs>,
    walked: Option<Steps>,
    /// How far into hanging by one hand, and for how long it has hung, in seconds.
    hanging: Spring,
    hung: f32,
}

fn smooth(t: f32) -> f32 {
    let t = t.clamp(0.0, 1.0);
    t * t * (3.0 - 2.0 * t)
}

/// Pitch and elbow of an arm whose hand is `up` pixels above the shoulder and `ahead` pixels in front of it.
pub fn arm_to(up: f32, ahead: f32) -> (f32, f32) {
    let (y, z) = (-up, -ahead);
    let far = y.hypot(z).clamp(FOREARM - UPPER_ARM + 0.5, FOREARM + UPPER_ARM - 0.05);
    let elbow = ((far * far - UPPER_ARM * UPPER_ARM - FOREARM * FOREARM) / (2.0 * UPPER_ARM * FOREARM)).clamp(-1.0, 1.0).acos();
    let behind = (FOREARM * elbow.sin()).atan2(UPPER_ARM + FOREARM * elbow.cos());
    (z.atan2(y) + behind, elbow)
}

impl Climb {
    pub fn new(id: i32) -> Self {
        Climb { dice: Dice((id as u32).wrapping_mul(747_796_405) | 1), size: 1.0, stride: 1.0, ..Default::default() }
    }

    /// The way chosen on the ladder at the moment, if any.
    #[cfg(test)]
    pub fn rungs(&self) -> Option<Rungs> {
        self.rungs
    }

    #[cfg(test)]
    pub fn steps(&self) -> Option<Steps> {
        self.steps
    }

    pub fn tick(&mut self, b: &Body, out: &mut [f32]) {
        out.fill(0.0);
        let on_ladder = b.upright && (LADDER..=SCAFFOLD).contains(&b.kind);
        let on_stairs = b.upright && b.kind == STAIRS && b.way != 0.0 && b.speed.abs() > 0.004;
        let w = self.weight.step(f32::from(on_ladder), TAKE, 0.0).clamp(0.0, 1.0);
        let s = self.stairs.step(f32::from(on_stairs && !on_ladder), STAIR_TAKE, 0.0).clamp(0.0, 1.0);
        if on_ladder {
            self.ladder(b, out);
            self.steps = None;
        } else if on_stairs {
            self.stair(b, out);
            self.rungs = None;
            self.rest = None;
        } else {
            // Off it: the last pose fades out with the weight.
            out.copy_from_slice(&self.last[..out.len()]);
            self.rungs = None;
            self.rest = None;
            self.steps = None;
        }
        self.last[..out.len()].copy_from_slice(out);
        let weight = w.max(s);
        out[0] = weight;
        out[21] *= weight;
    }

    /// A hand has slipped off: the other holds the whole body from a straight arm, the free one flails for the rung,
    /// the feet kick for a hold, and the body swings under the hand that holds and turns towards it.
    fn hang(&mut self, b: &Body, out: &mut [f32]) {
        let hangs = b.hang != 0.0 && b.arms.iter().any(|a| *a);
        let h = self.hanging.step(f32::from(hangs), HANG_TAKE, 0.0).clamp(0.0, 1.0);
        self.hung = if hangs { self.hung + TICK } else { 0.0 };
        if h <= 0.0 {
            return;
        }
        // The hand that holds; a missing arm can't be the one.
        let mut hand = if b.hang >= 0.0 { 0 } else { 1 };
        if !b.arms[hand] {
            hand = 1 - hand;
        }
        let side = if hand == 0 { 1.0 } else { -1.0 };
        let t = self.hung;
        // Panic early, then the kicking tires.
        let fight = 1.0 - 0.5 * (t / 2.5).min(1.0) * (0.5 + 0.5 * b.tired.clamp(0.0, 1.0));
        let mix = |value: &mut f32, to: f32| *value += (to - *value) * h;
        let (hp, he) = arm_to(HAND_LOW + 7.5, HAND_AHEAD);
        let free = 1 - hand;
        let fs = -side;
        let reach = (t * 8.3 + self.size * 3.0).sin();
        mix(&mut out[4 + hand * 3], hp);
        mix(&mut out[5 + hand * 3], -0.08 * side);
        mix(&mut out[6 + hand * 3], he * 0.4);
        if b.arms[free] {
            // Reaching up and out for the rung it lost, again and again.
            mix(&mut out[4 + free * 3], -2.2 + 0.7 * reach * fight);
            mix(&mut out[5 + free * 3], 0.35 * fs + 0.25 * (t * 6.1).cos() * fight * fs);
            mix(&mut out[6 + free * 3], 0.5 + 0.4 * reach.max(0.0));
        }
        for leg in 0..2 {
            let phase = t * 6.7 + leg as f32 * PI;
            let kick = phase.sin() * fight;
            mix(&mut out[10 + leg * 2], 0.05 - 0.45 * kick.max(0.0) + 0.15 * kick.min(0.0));
            mix(&mut out[11 + leg * 2], 0.2 + 0.8 * kick.max(0.0));
        }
        // Swinging under the hand, turned a little towards it.
        let swing = 0.12 * (t * 3.4).sin() * fight;
        mix(&mut out[16], 0.22 * side + swing);
        mix(&mut out[14], -0.7);
        mix(&mut out[15], 0.35 * side);
        mix(&mut out[1], 0.0);
        mix(&mut out[3], 2.8);
        mix(&mut out[18], 1.6 + 0.6 * (t * 3.4).sin());
        mix(&mut out[20], 0.0);
    }

    fn choose_rungs(&mut self, b: &Body) -> Rungs {
        let down = b.rise < -STILL;
        let worst = b.bad[0].max(b.bad[1]);
        let mut weights = [0.0; 8];
        if b.clumsy {
            weights[Rungs::Clumsy as usize] = 1.0;
        } else if worst > 0.3 {
            weights[Rungs::Sparing as usize] = 1.0;
            weights[Rungs::Careful as usize] = 0.4;
        } else {
            let tired = b.tired.clamp(0.0, 1.0);
            weights[Rungs::Crossed as usize] = 3.0;
            weights[Rungs::SameSide as usize] = 1.2;
            weights[Rungs::Careful as usize] = if down { 1.6 } else { 0.9 };
            weights[Rungs::Eager as usize] = if down { 0.0 } else { 1.2 * (1.0 - tired) };
            weights[Rungs::Tired as usize] = 0.2 + 3.0 * tired;
            // Vines and scaffolding give no even rungs: each hold is looked for.
            if b.kind == VINE || b.kind == SCAFFOLD {
                weights[Rungs::Careful as usize] += 2.0;
                weights[Rungs::Eager as usize] *= 0.3;
            }
            weights[Rungs::Slide as usize] = if down && b.kind == LADDER {
                if b.rise < -SLIDES {
                    6.0
                } else {
                    0.6 * (1.0 - tired)
                }
            } else {
                0.0
            };
        }
        let last = self.rungs.or(self.was).map(|r| r as usize);
        let way = Rungs::ALL[self.dice.pick(&weights, last)];
        self.was = Some(way);
        way
    }

    fn ladder(&mut self, b: &Body, out: &mut [f32]) {
        let moving = b.rise.abs() > STILL && !b.holds;
        if self.rungs.is_none() || self.keeps <= 0.0 && moving {
            // A new way at the start of every climb and every few cycles, never the same twice in a row.
            let chosen = self.choose_rungs(b);
            self.rungs = Some(chosen);
            self.keeps = self.dice.between((1.5, 3.5));
        }
        let mut way = self.rungs.unwrap_or(Rungs::Crossed);
        // Slipping down fast leaves no choice; going up one cannot slide.
        if b.rise < -SLIDES && b.kind == LADDER && !b.clumsy {
            way = Rungs::Slide;
            self.rungs = Some(way);
        } else if way == Rungs::Slide && b.rise > -STILL {
            way = Rungs::Crossed;
            self.rungs = Some(way);
        }
        let slide = self.slide.step(f32::from(way == Rungs::Slide), TAKE, 0.0).clamp(0.0, 1.0);
        let (starts, moves) = way.moves();
        let holds = 1.0 - moves;
        let reach = REACH * if way == Rungs::Eager { 1.15 } else { 1.0 };
        // While one limb moves the body rises the share of a cycle that the others hold.
        let cycle_px = reach / holds.max(0.25);
        if moving && way != Rungs::Slide {
            let before = self.cycle;
            self.cycle += b.rise * PIXELS / cycle_px;
            self.keeps -= (self.cycle - before).abs();
        }
        let turn = self.cycle.floor() as i32;
        if turn != self.jittered {
            // Every cycle a little different: how far, and how late each limb is.
            self.jittered = turn;
            let loose = if way == Rungs::Clumsy { 0.12 } else { 0.04 };
            self.size = self.dice.between((0.9, 1.1));
            for late in &mut self.late {
                *late = self.dice.between((-loose, loose));
            }
            if way == Rungs::Clumsy && self.dice.roll() < 0.3 {
                self.slip.speed -= 90.0;
            }
        }
        self.slip.step(0.0, (9.0, 0.5), 0.0);
        self.slip.at = self.slip.at.clamp(-4.0, 0.0);

        let worst_leg = if b.bad[0] >= b.bad[1] { 0 } else { 1 };
        let worst = b.bad[worst_leg].clamp(0.0, 1.0);
        let mut heights = [0.0; 4];
        let mut off = [0.0; 4];
        for limb in 0..4 {
            let q = (self.cycle - starts[limb] - self.late[limb]).rem_euclid(1.0);
            let (rel, lift) = if q < moves {
                let g = smooth(q / moves);
                (g, (g * PI).sin())
            } else {
                (1.0 - (q - moves) / holds, 0.0)
            };
            let mut size = reach * self.size;
            // A bad leg moves less and is pulled after.
            if limb >= RF && limb - RF == worst_leg {
                size *= 1.0 - if way == Rungs::Sparing { 0.6 } else { 0.4 } * worst;
            }
            heights[limb] = rel * size;
            off[limb] = lift;
        }

        // Hands.
        let tired = way == Rungs::Tired;
        let back = if tired { 2.4 } else { 0.8 } + if way == Rungs::Clumsy { -0.6 } else { 0.0 };
        let lean = if tired { 0.14 } else { 0.06 } + if b.arms.iter().all(|a| !a) { 0.18 } else { 0.0 };
        self.lean.step(lean, TORSO, 0.0);
        self.back.step(back, TORSO, 0.0);
        for (side, hand) in [RH, LH].into_iter().enumerate() {
            let sign = if side == 0 { 1.0 } else { -1.0 };
            let (mut pitch, mut elbow) = if b.arms[side] {
                let slap = if way == Rungs::Clumsy { -0.8 } else { 1.0 };
                arm_to(HAND_LOW + heights[hand], HAND_AHEAD + self.back.at - OFF * off[hand] * slap)
            } else {
                (0.08, 0.15)
            };
            let mut roll = -0.12 * sign;
            // On the rails, sliding: hands at the chest, loose.
            let (sp, se) = arm_to(1.5, HAND_AHEAD + self.back.at);
            pitch += (sp - pitch) * slide;
            elbow += (se - elbow) * slide;
            roll += 0.25 * sign * slide;
            out[4 + side * 3] = pitch;
            out[5 + side * 3] = roll;
            out[6 + side * 3] = elbow;
        }
        // Feet.
        for (side, limb) in [RF, LF].into_iter().enumerate() {
            let slipped = if side == worst_leg { self.slip.at } else { 0.0 };
            let down = FOOT_LOW - heights[limb] - slipped + 1.2 * off[limb];
            let (mut hip, mut knee) = foot(down, -(FOOT_AHEAD + self.back.at * 0.5) + 0.8 * off[limb]);
            let (sh, sk) = foot(9.5, -FOOT_AHEAD);
            hip += (sh - hip) * slide;
            knee += (sk - knee) * slide;
            out[10 + side * 2] = hip;
            out[11 + side * 2] = knee;
        }

        // Head, sway and the eye.
        let down = b.rise < -STILL;
        let (mut pitch, mut yaw) = if tired {
            (0.35, 0.0)
        } else if down {
            // Now and then a look down past the feet for the next rung.
            (0.15 + 0.45 * smooth(((self.cycle * TAU).sin() - 0.3) / 0.7), 0.0)
        } else if way == Rungs::Eager {
            (-0.45, 0.0)
        } else {
            (-0.25, 0.0)
        };
        let mut lean_more = 0.0;
        if !moving {
            let (p, y, l) = self.rest(b, out);
            pitch = p.unwrap_or(pitch);
            yaw = y;
            lean_more = l;
        } else {
            self.rest = None;
        }
        out[14] = self.look[0].step(pitch, HEAD, 0.0);
        out[15] = self.look[1].step(yaw, HEAD, 0.0);
        let shaky = worst * 0.6 + if way == Rungs::Clumsy { 0.5 } else { 0.0 } + b.tired.clamp(0.0, 1.0) * 0.3;
        let push = (self.dice.roll() - 0.5) * 60.0 * shaky;
        self.wobble.step(0.0, (6.0, 0.25), push);
        self.wobble.within(0.2);
        // The weight goes over to the side whose hand holds.
        let weight = 0.05 * (self.cycle * TAU).sin() * if moving { 1.0 } else { 0.0 };
        let one_armed = match b.arms {
            [true, false] => 0.08,
            [false, true] => -0.08,
            _ => 0.0,
        };
        out[16] = weight + self.wobble.at + one_armed;
        out[1] = self.lean.at + lean_more;
        out[2] = 0.0;
        out[3] = self.back.at;
        out[17] = b.wall;
        out[18] = if moving { 0.5 * (self.cycle * TAU * 2.0).sin() } else { 0.0 } + self.slip.at * 0.3;
        out[19] = way as u32 as f32;
        out[20] = slide;
        self.hang(b, out);
        out[21] = 1.0;
    }

    /// Holding still on a ladder: something small to do every few seconds. Returns head pitch if it takes over, head
    /// yaw, and how much more it leans in.
    fn rest(&mut self, b: &Body, out: &mut [f32]) -> (Option<f32>, f32, f32) {
        self.resting += 1.0 / TICKS;
        if self.rest.is_none() || self.resting > self.rest_for {
            let mut weights = [1.0; 10];
            for (i, r) in RESTS.iter().enumerate() {
                let arm = match r {
                    Rest::RegripRight | Rest::ShakeRight => Some(0),
                    Rest::RegripLeft | Rest::ShakeLeft => Some(1),
                    _ => None,
                };
                // Letting go needs the other hand on the rung.
                if arm.is_some_and(|a| !b.arms[a] || !b.arms[1 - a]) {
                    weights[i] = 0.0;
                }
                if matches!(r, Rest::ShakeLeft | Rest::ShakeRight | Rest::Lean) {
                    weights[i] *= 0.5 + 2.0 * b.tired.clamp(0.0, 1.0);
                }
            }
            let last = self.rest.map(|r| RESTS.iter().position(|x| *x == r).unwrap_or(0));
            self.rest = Some(RESTS[self.dice.pick(&weights, last)]);
            self.resting = 0.0;
            self.rest_for = self.dice.between((1.8, 4.2));
        }
        let t = (self.resting / self.rest_for).clamp(0.0, 1.0);
        // In, held, and out again.
        let on = smooth(t / 0.2) * (1.0 - smooth((t - 0.75) / 0.25));
        match self.rest.unwrap_or(Rest::LookUp) {
            Rest::LookLeft => (None, -0.9 * on, 0.0),
            Rest::LookRight => (None, 0.9 * on, 0.0),
            Rest::LookDown => (Some(0.6 * on), 0.25 * on, 0.0),
            Rest::LookUp => (Some(-0.55 * on), 0.0, 0.0),
            Rest::Lean => (Some(0.3 * on), 0.0, 0.12 * on),
            Rest::Foot => {
                let lift = (t * PI * 2.0).sin().max(0.0) * 3.0;
                let (hip, knee) = foot(FOOT_LOW - 2.0 - lift, -FOOT_AHEAD);
                out[10] += (hip - out[10]) * on;
                out[11] += (knee - out[11]) * on;
                (None, 0.0, 0.0)
            }
            regrip @ (Rest::RegripRight | Rest::RegripLeft) => {
                let side = usize::from(regrip == Rest::RegripLeft);
                let away = (t * PI).sin();
                let (pitch, elbow) = arm_to(HAND_LOW + 3.0 + 2.0 * away, HAND_AHEAD + 0.8 - 2.0 * away);
                out[4 + side * 3] += (pitch - out[4 + side * 3]) * on;
                out[6 + side * 3] += (elbow - out[6 + side * 3]) * on;
                (None, if side == 0 { 0.3 } else { -0.3 } * on, 0.0)
            }
            shake @ (Rest::ShakeRight | Rest::ShakeLeft) => {
                let side = usize::from(shake == Rest::ShakeLeft);
                let sign = if side == 0 { 1.0 } else { -1.0 };
                let wag = (self.resting * TAU * 3.5).sin();
                out[4 + side * 3] += (0.1 * wag - out[4 + side * 3]) * on;
                out[5 + side * 3] += (sign * (0.15 + 0.1 * wag) - out[5 + side * 3]) * on;
                out[6 + side * 3] += (0.2 - out[6 + side * 3]) * on;
                (Some(0.2 * on), if side == 0 { 0.2 } else { -0.2 } * on, -0.04 * on)
            }
        }
    }

    fn choose_steps(&mut self, b: &Body) -> Steps {
        let worst = b.bad[0].max(b.bad[1]);
        let mut weights = [0.0; 8];
        if b.clumsy {
            weights[Steps::Stumbling as usize] = 1.0;
        } else if worst > 0.3 {
            weights[Steps::Spared as usize] = 1.0;
            weights[Steps::Watchful as usize] = 0.3;
        } else {
            let tired = b.tired.clamp(0.0, 1.0);
            let fast = ((b.speed.abs() - 0.15) / 0.1).clamp(0.0, 1.0);
            weights[Steps::Turns as usize] = 3.0;
            weights[Steps::Right as usize] = 0.8;
            weights[Steps::Left as usize] = 0.8;
            weights[Steps::Hurried as usize] = 0.3 + 3.0 * fast;
            weights[Steps::Watchful as usize] = if b.way < 0.0 { 1.4 } else { 0.6 };
            weights[Steps::Heavy as usize] = if b.way > 0.0 { 0.1 + 3.0 * tired } else { 0.0 };
        }
        let last = self.steps.or(self.walked).map(|s| s as usize);
        let way = Steps::ALL[self.dice.pick(&weights, last)];
        self.walked = Some(way);
        way
    }

    /// Up or down one stair after another; the hips and the feet move by the place along the stairs, not by the clock.
    fn stair(&mut self, b: &Body, out: &mut [f32]) {
        let up = b.way > 0.0;
        let sign = if up { 1.0 } else { -1.0 };
        // Along the way it goes, steps are half a block, with their middle at a quarter of a block.
        let travel = sign * b.along;
        let at = 2.0 * travel - 0.5;
        let step = at.floor() as i32;
        let u = at - at.floor();
        if self.steps.is_none() || step != self.step {
            if self.steps.is_none() || self.taken >= 4 {
                self.steps = Some(self.choose_steps(b));
                self.taken = 0;
            }
            self.taken += 1;
            self.step = step;
            self.stride = self.dice.between((0.92, 1.08));
            let worse = if b.bad[0] >= b.bad[1] { 0 } else { 1 };
            let hurt = b.bad[worse].clamp(0.0, 1.0) > 0.3;
            self.lead = match self.steps.unwrap_or(Steps::Turns) {
                // Up with the good leg, down with the bad one, whatever else.
                _ if hurt => {
                    if up {
                        1 - worse
                    } else {
                        worse
                    }
                }
                Steps::Right => 0,
                Steps::Left => 1,
                Steps::Watchful | Steps::Heavy => self.lead,
                _ => step.rem_euclid(2) as usize,
            };
        }
        let way = self.steps.unwrap_or(Steps::Turns);
        let quick = way == Steps::Hurried;
        let slow = matches!(way, Steps::Watchful | Steps::Heavy | Steps::Spared);
        // When in the step each foot moves, and how the hips follow: up late, pushed by the leading leg; down early,
        // lowered on the bent back leg.
        let (lead_at, trail_at) = match (up, quick) {
            (true, false) => ((0.05, 0.45), (0.55, 0.93)),
            (true, true) => ((0.0, 0.42), (0.45, 0.88)),
            (false, false) => ((0.0, 0.42), (0.5, 0.9)),
            (false, true) => ((0.0, 0.38), (0.4, 0.82)),
        };
        let hips =
            if up { 0.5 * smooth((u - if slow { 0.3 } else { 0.2 }) / 0.65) } else { 0.5 * smooth(u / if slow { 0.7 } else { 0.55 }) };
        let rise = 0.5;
        let hip_at = 0.5 * u;
        let place = |(from, to): (f32, f32)| smooth((u - from) / (to - from));
        // The top of the step it is on, within the block, and where the hips want to be.
        let center = sign * (travel - hip_at);
        let surface = center + 0.25 + sign * hips;
        for (which, window) in [(self.lead, lead_at), (1 - self.lead, trail_at)] {
            let g = place(window);
            let clear = (g * PI).sin() * if up { 0.13 } else { 0.05 } * self.stride;
            let ahead = 0.5 * g - hip_at;
            let high = sign * rise * g + clear;
            let down = (sign * hips - high) * PIXELS + LEG - SAG;
            let mut down = down;
            if way == Steps::Stumbling {
                down -= 0.8 * (u * TAU * 2.0).sin().max(0.0);
            }
            let (hip, knee) = foot(down, -ahead * PIXELS);
            out[10 + which * 2] = hip;
            out[11 + which * 2] = knee;
        }
        // Whatever Minecraft did with the height, the hips are where the legs put them.
        let mut lift = surface - b.height;
        lift -= lift.round();
        out[2] = lift * PIXELS;
        let tired = b.tired.clamp(0.0, 1.0);
        out[1] = self.stride
            * if up {
                0.2 + 0.12 * f32::from(quick) + 0.18 * f32::from(way == Steps::Heavy) + 0.1 * tired
            } else {
                -0.04 - 0.05 * f32::from(slow)
            };
        if way == Steps::Stumbling {
            out[1] += 0.12;
        }
        out[14] = if up { 0.1 } else { 0.32 } + 0.15 * f32::from(way == Steps::Watchful);
        out[16] = 0.06 * if self.lead == 0 { -1.0 } else { 1.0 } * (u * PI).sin() * if way == Steps::Stumbling { 2.0 } else { 1.0 };
        // Arms: a hand on the knee that leads, out for balance on the way down, or left to the walk.
        match way {
            Steps::Heavy if b.arms[self.lead] => {
                let s = self.lead;
                out[4 + s * 3] = -0.55;
                out[5 + s * 3] = if s == 0 { -0.1 } else { 0.1 };
                out[6 + s * 3] = 0.7;
                let other = 1 - s;
                out[4 + other * 3] = 0.15;
                out[6 + other * 3] = 0.25;
                out[21] = 1.0;
            }
            Steps::Watchful if !up => {
                for side in 0..2 {
                    out[4 + side * 3] = -0.25;
                    out[5 + side * 3] = if side == 0 { 0.3 } else { -0.3 };
                    out[6 + side * 3] = 0.35;
                }
                out[21] = 0.8;
            }
            _ => {}
        }
        out[18] = (0.35 * (u * TAU).sin()).abs() * if up { 0.6 } else { 1.0 };
        out[19] = way as u32 as f32;
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn hanging_by_one_hand_reaches_up_straight_and_kicks() {
        let mut climb = Climb::new(3);
        let mut body = Body {
            kind: LADDER,
            wall: 0.0,
            along: 0.0,
            height: 0.0,
            way: 0.0,
            rise: 0.0,
            speed: 0.0,
            bad: [0.0; 2],
            arms: [true; 2],
            tired: 0.0,
            clumsy: false,
            holds: false,
            upright: true,
            hang: 0.0,
        };
        let mut out = [0.0; CLIMB_OUT];
        for _ in 0..20 {
            climb.tick(&body, &mut out);
        }
        let holding = out;
        body.hang = -1.0;
        let mut legs = Vec::new();
        for _ in 0..30 {
            climb.tick(&body, &mut out);
            legs.push(out[10]);
        }
        // The left hand holds from a straighter arm, the right one is off the rung, and the legs kick.
        assert!(out[7] < holding[7] - 0.3 && out[9] < holding[9], "{:?} {:?}", &out[4..10], &holding[4..10]);
        assert!((out[4] - holding[4]).abs() > 0.3);
        let (low, high) = legs.iter().fold((f32::MAX, f32::MIN), |(l, h), &x| (l.min(x), h.max(x)));
        assert!(high - low > 0.2 && out[16] < 0.0, "legs {low}..{high}, roll {}", out[16]);
        // Back on the rungs, the pose comes back.
        body.hang = 0.0;
        for _ in 0..40 {
            climb.tick(&body, &mut out);
        }
        assert!(climb.hanging.at < 0.05, "still hangs: {}", climb.hanging.at);
    }

    fn ladder(rise: f32) -> Body {
        Body {
            kind: LADDER,
            wall: 0.0,
            along: 0.0,
            height: 0.0,
            way: 0.0,
            rise,
            speed: 0.0,
            bad: [0.0; 2],
            arms: [true; 2],
            tired: 0.0,
            clumsy: false,
            holds: false,
            upright: true,
            hang: 0.0,
        }
    }

    fn run(c: &mut Climb, b: &Body, ticks: usize) -> Vec<[f32; CLIMB_OUT]> {
        (0..ticks)
            .map(|_| {
                let mut out = [0.0; CLIMB_OUT];
                c.tick(b, &mut out);
                assert!(out.iter().all(|x| x.is_finite()), "{out:?}");
                out
            })
            .collect()
    }

    fn span(all: &[[f32; CLIMB_OUT]], k: usize) -> f32 {
        let (lo, hi) = all.iter().fold((f32::MAX, f32::MIN), |(lo, hi), o| (lo.min(o[k]), hi.max(o[k])));
        hi - lo
    }

    #[test]
    fn an_arm_reaches_where_it_is_told() {
        let (pitch, elbow) = arm_to(0.0, UPPER_ARM + FOREARM - 0.05);
        assert!((pitch + PI / 2.0).abs() < 0.2 && elbow < 0.25, "{pitch} {elbow}");
        let (pitch, elbow) = arm_to(8.0, 3.0);
        assert!(pitch < -2.0 && elbow > 0.2, "an arm over the head {pitch} {elbow}");
        let (pitch, _) = arm_to(-8.9, 0.0);
        assert!(pitch.abs() < 0.2, "hanging down {pitch}");
    }

    #[test]
    fn hands_and_feet_take_turns_on_the_rungs_going_up() {
        let mut c = Climb::new(3);
        let b = ladder(0.12);
        let all = run(&mut c, &b, 80);
        let last = &all[20..];
        assert!(last.iter().all(|o| o[0] > 0.9));
        assert!(span(last, 4) > 0.3 && span(last, 7) > 0.3, "both arms move");
        assert!(span(last, 11) > 0.3 && span(last, 13) > 0.3, "both knees move");
        // The two hands are never at the same height for long: one holds while the other reaches.
        let apart = last.iter().filter(|o| (o[4] - o[7]).abs() > 0.15).count();
        assert!(apart > last.len() / 2, "{apart}");
        // Arms go up over the shoulders to the rungs, the knees bend.
        let mean = last.iter().map(|o| o[4] + o[7]).sum::<f32>() / (2 * last.len()) as f32;
        assert!(mean < -0.8 && last.iter().any(|o| o[4] < -2.0) && last.iter().any(|o| o[7] < -2.0), "{mean}");
        assert!(last.iter().any(|o| o[11] > 1.0));
        assert!(last.iter().all(|o| o[14] <= 0.05), "the eyes go up");
    }

    #[test]
    fn going_down_looks_down_and_fast_means_sliding() {
        let mut c = Climb::new(5);
        let all = run(&mut c, &ladder(-0.12), 120);
        assert!(all[20..].iter().any(|o| o[14] > 0.3) || c.rungs() == Some(Rungs::Slide), "looks for the next rung");
        let mut c = Climb::new(5);
        let all = run(&mut c, &ladder(-0.3), 40);
        assert_eq!(c.rungs(), Some(Rungs::Slide));
        assert!(all.last().unwrap()[20] > 0.9);
        assert!(span(&all[30..], 7) < 0.05, "hands stay on the rails");
    }

    #[test]
    fn nobody_climbs_the_same_way_twice_in_a_row() {
        let mut seen = std::collections::HashSet::new();
        for id in 0..40 {
            let mut c = Climb::new(id);
            let mut last = None;
            for _ in 0..12 {
                // Off the ladder and on again: a new climb.
                run(&mut c, &Body { kind: 0.0, ..ladder(0.0) }, 30);
                run(&mut c, &ladder(0.12), 5);
                let now = c.rungs().unwrap();
                assert_ne!(Some(now), last, "{id}");
                seen.insert(now);
                last = Some(now);
            }
        }
        for way in [Rungs::Crossed, Rungs::SameSide, Rungs::Careful, Rungs::Eager] {
            assert!(seen.contains(&way), "{way:?} never came");
        }
    }

    #[test]
    fn a_long_climb_changes_its_way_and_no_two_cycles_are_alike() {
        let mut c = Climb::new(11);
        let mut ways = std::collections::HashSet::new();
        let mut sizes = vec![];
        for _ in 0..600 {
            run(&mut c, &ladder(0.12), 1);
            ways.insert(c.rungs().unwrap());
            sizes.push(c.size);
        }
        assert!(ways.len() >= 3, "{ways:?}");
        sizes.dedup();
        assert!(sizes.len() > 10);
    }

    #[test]
    fn a_bad_leg_is_spared_and_shakes() {
        let mut c = Climb::new(2);
        let b = Body { bad: [0.9, 0.0], ..ladder(0.12) };
        let all = run(&mut c, &b, 120);
        assert!(matches!(c.rungs(), Some(Rungs::Sparing | Rungs::Careful)));
        assert!(span(&all[30..], 11) < span(&all[30..], 13), "the bad right knee moves less");
        assert!(span(&all[30..], 16) > 0.05, "it wobbles");
    }

    #[test]
    fn one_arm_holds_while_the_lost_one_hangs() {
        let mut c = Climb::new(9);
        let b = Body { arms: [true, false], ..ladder(0.12) };
        let all = run(&mut c, &b, 100);
        assert!(span(&all[30..], 7) < 0.05 && all[99][7] > -0.2, "the lost arm hangs");
        assert!(span(&all[30..], 4) > 0.3);
    }

    #[test]
    fn holding_still_does_something_small_now_and_then() {
        let mut seen = std::collections::HashSet::new();
        for id in 0..30 {
            let mut c = Climb::new(id);
            run(&mut c, &ladder(0.12), 20);
            let mut last = None;
            for _ in 0..600 {
                run(&mut c, &ladder(0.0), 1);
                if c.rest != last {
                    assert!(c.rest.is_some());
                    if let (Some(a), Some(b)) = (c.rest, last) {
                        assert_ne!(a, b);
                    }
                    last = c.rest;
                    seen.insert(c.rest.unwrap());
                }
            }
        }
        assert_eq!(seen.len(), 10, "{seen:?}");
    }

    #[test]
    fn the_dead_climb_badly() {
        let mut c = Climb::new(4);
        let b = Body { clumsy: true, ..ladder(0.12) };
        let all = run(&mut c, &b, 200);
        assert_eq!(c.rungs(), Some(Rungs::Clumsy));
        assert!(span(&all[30..], 16) > 0.08, "unsteady");
    }

    fn stairs(along: f32, height: f32, way: f32) -> Body {
        Body {
            kind: STAIRS,
            wall: 0.0,
            along,
            height,
            way,
            rise: 0.0,
            speed: 0.18,
            bad: [0.0; 2],
            arms: [true; 2],
            tired: 0.0,
            clumsy: false,
            holds: false,
            upright: true,
            hang: 0.0,
        }
    }

    /// Walks up (or down) a straight flight at a steady pace, Minecraft's height jumping half a block at each step.
    fn walk(c: &mut Climb, way: f32, ticks: usize, b: impl Fn(Body) -> Body) -> Vec<[f32; CLIMB_OUT]> {
        (0..ticks)
            .map(|i| {
                let along = (0.05 + way * 0.04 * i as f32).rem_euclid(1.0);
                // The height of the half it stands on: the low half is half a block up.
                let height = if along < 0.5 { 0.5 } else { 0.0 };
                let mut out = [0.0; CLIMB_OUT];
                c.tick(&b(stairs(along, height, way)), &mut out);
                assert!(out.iter().all(|x| x.is_finite()));
                out
            })
            .collect()
    }

    #[test]
    fn up_stairs_the_knees_come_high_and_the_body_leans_in() {
        let mut c = Climb::new(1);
        let all = walk(&mut c, 1.0, 120, |b| b);
        let last = &all[20..];
        assert!(last.iter().all(|o| o[0] > 0.9));
        assert!(last.iter().any(|o| o[11] > 1.2) && last.iter().any(|o| o[13] > 1.2), "each knee lifts high");
        assert!(last.iter().all(|o| o[1] > 0.15), "leans into the stairs");
        // The hips move smoothly: the lift undoes Minecraft's jumps.
        let jumps = last.windows(2).map(|w| ((w[1][2] / PIXELS + 0.0) - (w[0][2] / PIXELS)).abs()).fold(0.0, f32::max);
        assert!(span(last, 2) > 2.0 && jumps < 0.5, "{jumps}");
    }

    #[test]
    fn down_stairs_the_eyes_are_on_the_steps() {
        let mut c = Climb::new(1);
        let all = walk(&mut c, -1.0, 120, |b| b);
        let last = &all[20..];
        assert!(last.iter().all(|o| o[14] > 0.25 && o[1] < 0.0));
        assert!(span(last, 10) > 0.3 && span(last, 12) > 0.3);
    }

    #[test]
    fn a_hurt_leg_goes_last_up_and_first_down() {
        for (way, first) in [(1.0, 1), (-1.0, 0)] {
            let mut c = Climb::new(7);
            walk(&mut c, way, 60, |b| Body { bad: [0.8, 0.0], ..b });
            assert!(matches!(c.steps(), Some(Steps::Spared | Steps::Watchful)));
            assert_eq!(c.lead, first, "{way}");
        }
    }

    #[test]
    fn stair_walks_vary_and_a_tired_one_pushes_on_the_knee() {
        let mut seen = std::collections::HashSet::new();
        for id in 0..30 {
            let mut c = Climb::new(id);
            walk(&mut c, 1.0, 300, |b| b);
            seen.insert(c.steps().unwrap());
            let mut c = Climb::new(id);
            walk(&mut c, -1.0, 300, |b| b);
            seen.insert(c.steps().unwrap());
        }
        assert!(seen.len() >= 4, "{seen:?}");
        let mut pushed = false;
        for id in 0..20 {
            let mut c = Climb::new(id);
            let all = walk(&mut c, 1.0, 200, |b| Body { tired: 1.0, ..b });
            pushed |= all.iter().any(|o| o[21] > 0.5);
        }
        assert!(pushed);
    }

    #[test]
    fn standing_on_stairs_or_off_them_lets_go() {
        let mut c = Climb::new(1);
        walk(&mut c, 1.0, 40, |b| b);
        let all = run(&mut c, &Body { speed: 0.0, ..stairs(0.3, 0.5, 0.0) }, 40);
        assert!(all.last().unwrap()[0] < 0.02);
        let all = run(&mut c, &Body { kind: 0.0, ..ladder(0.0) }, 40);
        assert!(all.last().unwrap()[0] < 0.02);
    }
}
