//! One blow against one body: which layers and organs it reaches, and how badly.
//!
//! Body space: x to the creature's left, y up from the feet, z to its front, in blocks.

use rhc_core::math::{v, Quat, V3};
use rhc_core::wound::*;
use rhc_physiology::{FINGER, SLIPS_FROM, SLIPS_MOST, SLIPS_PER};

use crate::armor::{Shell, SHELL};
use crate::blade::{Blade, Weak};
use crate::bounds::Bounds;
use crate::kinds::*;
use crate::sever::{Comes, FIVE};
use crate::stance::{self, Pose, Stance};

/// Floats per section of the buffers; must match Anatomy.java.
const HEADER: usize = 28;
const REGION: usize = 13;
const ORGAN: usize = 10;
/// Floats in front of the state in the output of a blow.
pub const RESULT: usize = 17;
/// Share of what each layer holds back that a full, deep blow of an edge or point gets past, and of the muscle a graze spares.
const DEEP: f32 = 0.5;
const GRAZE: f32 = 0.5;
/// Floats of a pose: a quaternion xyzw and a place.
const POSE: usize = 7;

/// Every part of the body gets this share of a burn.
const BURN_SHARE: f32 = 0.25;
/// Share of its strength that an organ takes out of a blow passing through.
const ORGAN_COST: f32 = 0.3;
/// Fall damage the back can take before it suffers.
const BACK_LIMIT: f32 = 3.0;
/// Share of a dull blow through armour that costs health.
const DULL: f32 = 0.5;
/// A dull blow harms what is inside no further than its share of this, unless it lands on a broken skull: a body
/// does not die of the number of blows.
const DULL_FULL: f32 = 16.0;
/// A skull is broken from here; it mends a little between two blows.
const SKULL_BROKEN: f32 = 0.9;
/// A fall from which the sudden stop itself harms every organ, and how fast that grows.
const STOPS: (f32, f32) = (12.0, 16.0);
/// A dull blow on the head from this may open a vessel inside the skull; the chance for each point more, and the most.
const BLEEDS_INSIDE: (f32, f32, f32) = (4.0, 0.03, 0.5);

pub(crate) struct Region {
    bounds: Bounds,
    /// Strength of skin, muscle and bone; 0 when it has none.
    pub(crate) layers: [f32; 3],
    /// Share of a fall it carries.
    load: f32,
    pub(crate) comes: Comes,
    pub(crate) leg: bool,
    arm: bool,
    shell: Shell,
    pose: Pose,
    /// The region that comes off together with this one.
    pub(crate) beyond: Option<usize>,
}

impl Region {
    /// Bare bone or metal: nothing in it can bleed.
    pub(crate) fn dry(&self) -> bool {
        self.layers[0] == 0.0 && self.layers[1] == 0.0
    }
    /// Its middle in the space of the body as it stands now.
    fn middle(&self) -> V3 {
        self.pose.out(self.bounds.center())
    }
}

pub(crate) struct Organ {
    pub(crate) region: usize,
    bounds: Bounds,
    strength: f32,
    /// In front of the bone.
    shallow: bool,
    load: f32,
}

impl Organ {
    /// A vessel inside the skull: no blow reaches it by its way, only by the shaking. Java marks it with a load below 0.
    fn within(&self) -> bool {
        self.load < 0.0
    }
}

pub(crate) struct Body<'a> {
    pub(crate) regions: Vec<Region>,
    pub(crate) organs: Vec<Organ>,
    /// CHANNELS per region, then one per organ; 0 is healthy, 1 is destroyed.
    pub(crate) state: &'a mut [f32],
    width: f32,
    /// Limbs come off wherever they were hit, instead of only in the middle.
    pub(crate) all_places: bool,
    /// How squarely an edge or point met, -1 the very tip grazing, 0 as usual, 1 the middle of the blade at speed.
    pub(crate) deep: f32,
    /// What struck, if it was an edge Java knows.
    pub(crate) blade: Blade,
    /// For each organ: whether the way of the blow went through it, and whether anything of the blow was left there.
    crossed: Vec<bool>,
    reached: Vec<bool>,
}

fn add(value: &mut f32, amount: f32) {
    *value = (*value + amount.max(0.0)).clamp(0.0, 1.0);
}

impl Body<'_> {
    /// Sends a blow of `energy` through one region. Returns what is left behind it.
    fn wound(&mut self, kind: &Kind, r: usize, mut energy: f32, ray: Option<(V3, V3)>) -> f32 {
        let layers = self.regions[r].layers;
        // A body that is one piece has no skull to protect what is vital in it.
        let skull = self.regions.len() == 1 || self.regions[r].comes == Comes::Head && self.state[r * CHANNELS + BONE] >= SKULL_BROKEN;
        // Only blunt blows and falls do nothing but bruise.
        let most = if kind.skin[0] == 1.0 && !skull { energy / DULL_FULL } else { 1.0 };
        let (wounds, organs) = self.state.split_at_mut(self.regions.len() * CHANNELS);
        let own = &mut wounds[r * CHANNELS..][..CHANNELS];
        // What goes in deep is held back less by each layer; a graze stays in the skin and what is just under it.
        let edge = if kind.skin[0] == 1.0 || kind.skin[3] > 0.0 { 0.0 } else { self.deep };
        let (held, flesh) = (1.0 - DEEP * edge, 1.0 + GRAZE * edge.min(0.0));

        // Open skin and torn muscle no longer hold a blow back.
        if layers[0] > 0.0 {
            let whole = OPEN.map(|c| own[c]);
            let open = whole.into_iter().fold(0.0, f32::max);
            for (channel, share) in [0, 1, 2, 3, BITE].into_iter().zip(kind.skin) {
                add(&mut own[channel], energy * share * kind.tears[0] / layers[0]);
            }
            let fresh = [0, 1, 2, 3].map(|i| own[OPEN[i]] - whole[i]);
            // A second blow on an open wound tears it further.
            add(
                &mut own[BLEED],
                0.8 * fresh[0]
                    + 0.5 * fresh[1]
                    + 0.1 * fresh[2]
                    + 0.6 * fresh[3]
                    + 0.03 * energy * open * (kind.skin[1] + kind.skin[2] + kind.skin[4]),
            );
            add(&mut own[INFECTION], kind.dirt * fresh.iter().sum::<f32>());
            energy = (energy - kind.costs[0] * held * layers[0] * (1.0 - open)).max(0.0);
        }
        if layers[1] > 0.0 {
            let torn = own[MUSCLE];
            add(&mut own[MUSCLE], energy * flesh * kind.tears[1] / layers[1]);
            energy = (energy - kind.costs[1] * held * layers[1] * (1.0 - torn)).max(0.0);
        }
        let mut reached: Vec<(f32, usize)> = self
            .organs
            .iter()
            .enumerate()
            .filter(|(_, o)| o.region == r && !o.within())
            .filter_map(|(i, o)| match ray {
                Some((from, dir)) => o.bounds.entry(from, dir, kind.reach * self.width).map(|t| (t, i)),
                None => Some((0.0, i)),
            })
            .collect();
        reached.sort_by(|a, b| a.0.total_cmp(&b.0));
        for shallow in [true, false] {
            if !shallow && layers[2] > 0.0 {
                let broken = own[BONE];
                add(&mut own[BONE], energy * kind.tears[2] / layers[2]);
                energy = (energy - kind.costs[2] * held * layers[2] * (1.0 - broken)).max(0.0);
            }
            for &(_, i) in reached.iter().filter(|(_, i)| self.organs[*i].shallow == shallow) {
                self.crossed[i] |= ray.is_some();
                self.reached[i] |= energy > 0.0;
                let strength = self.organs[i].strength;
                let more = (energy * kind.tears[3] / strength).min(most - organs[i]);
                add(&mut organs[i], more);
                energy = (energy - ORGAN_COST * strength).max(0.0);
            }
        }
        energy
    }

    /// A blunt blow or a fall that reaches a shoulder, elbow or knee may put it out of place, and a forearm may
    /// lose a finger's joint instead. A broken limb breaks, so it does not slip.
    fn slips(&mut self, r: usize, energy: f32, dice: &mut Dice) {
        let region = &self.regions[r];
        let end = region.beyond.is_none();
        // Of the four that can: upper arms have something beyond them, forearms and shins nothing. Thighs never.
        if !(region.arm || region.leg && end) || self.lost(r) {
            return;
        }
        let finger = region.arm && end;
        let chance = ((energy - SLIPS_FROM) * SLIPS_PER).clamp(0.0, SLIPS_MOST);
        let own = &mut self.state[r * CHANNELS..][..CHANNELS];
        if own[BONE] < 1.0 && dice.next() < chance {
            let out = if finger && dice.next() < 0.5 { FINGER } else { 1.0 };
            own[DISLOCATED] = own[DISLOCATED].max(out);
        }
    }

    /// The skull is shaken hard: a vessel inside may open, and what bleeds there kills much later.
    fn shaken(&mut self, r: usize, energy: f32, dice: &mut Dice) {
        let (from, each, most) = BLEEDS_INSIDE;
        if dice.next() < ((energy - from) * each).clamp(0.0, most) {
            let at = self.regions.len() * CHANNELS;
            for (i, _) in self.organs.iter().enumerate().filter(|(_, o)| o.region == r && o.within()) {
                self.state[at + i] = 1.0;
            }
        }
    }

    /// A blow against the armour of a region first. Returns what is left behind both, and the share that got through the armour.
    fn strike(&mut self, kind_id: usize, r: usize, energy: f32, ray: Option<(V3, V3)>) -> (f32, f32) {
        let (sharp, dull) = self.regions[r].shell.stop(kind_id, energy);
        if dull > 0.0 {
            self.wound(&KINDS[0], r, dull, None);
        }
        let share = if energy > 0.0 { (sharp + DULL * dull) / energy } else { 1.0 };
        (self.wound(&KINDS[if kind_id == BITES { SEVER } else { kind_id }], r, sharp, ray), share)
    }

    pub(crate) fn lost(&self, r: usize) -> bool {
        self.state[r * CHANNELS + LOST] > 0.0
    }
}

/// Small pseudo-random numbers from 0 to 1; the same seed gives the same wound.
struct Dice(u32);

impl Dice {
    fn next(&mut self) -> f32 {
        self.0 ^= self.0 << 13;
        self.0 ^= self.0 >> 17;
        self.0 ^= self.0 << 5;
        (self.0 >> 8) as f32 / (1 << 24) as f32
    }
}

/// The frame of the whole body against the world.
struct Frame {
    turn: Quat,
    shift: V3,
}

impl Frame {
    fn new(posture: i32, yaw: f32, width: f32, height: f32) -> Frame {
        let (sin, cos) = yaw.to_radians().sin_cos();
        let (left, up, front) = (v(cos, 0.0, sin), v(0.0, 1.0, 0.0), v(-sin, 0.0, cos));
        // Where the body's own axes point in the world. Lying down, its middle is where the feet would be.
        match posture {
            stance::PRONE => Frame { turn: Quat::from_axes(left, front, -up), shift: front * (-height / 2.0) + up * (width / 2.0) },
            stance::SUPINE => Frame { turn: Quat::from_axes(-left, front, up), shift: front * (-height / 2.0) + up * (width / 2.0) },
            // The body is where the head end of the bed is, its feet a sleeper's length back; must match Hitboxes.java.
            stance::BED => Frame { turn: Quat::from_axes(-left, front, up), shift: front * -(height * 0.8).min(1.52) },
            _ => Frame { turn: Quat::from_axes(left, up, front), shift: V3::default() },
        }
    }
    fn inside(&self, p: V3) -> V3 {
        self.turn.conj().turn(p - self.shift)
    }
    fn way(&self, way: V3) -> V3 {
        self.turn.conj().turn(way)
    }
    fn outside(&self, p: V3) -> V3 {
        self.turn.turn(p) + self.shift
    }
}

/// The input of `hit` and `poses`, cut into its sections.
struct Input<'a> {
    head: &'a [f32],
    regions: Vec<Region>,
    organs: Vec<Organ>,
    state: &'a [f32],
    frame: Frame,
}

impl Input<'_> {
    fn read(input: &[f32]) -> Option<Input<'_>> {
        let (head, rest) = input.split_at_checked(HEADER)?;
        if !head[1].is_finite() || !(head[4] > 0.0 && head[5] > 0.0) {
            return None;
        }
        let (posture, width, height) = (head[2] as i32, head[4], head[5]);
        let (regions, organs) = (head[14] as usize, head[15] as usize);
        let (region_data, rest) = rest.split_at_checked(regions.checked_mul(REGION)?)?;
        let (organ_data, rest) = rest.split_at_checked(organs.checked_mul(ORGAN)?)?;
        let (shells, rest) = rest.split_at_checked(regions.checked_mul(SHELL)?)?;
        // A fallen body brings where each part lies; one that got up meanwhile brings none, and stands as it is.
        let given = if posture == stance::LIMP && rest.len() != regions * CHANNELS + 2 * organs { regions * POSE } else { 0 };
        let (given, state) = rest.split_at_checked(given)?;
        if regions == 0 || state.len() != regions * CHANNELS + 2 * organs {
            return None;
        }
        let bounds: Vec<Bounds> = region_data.chunks_exact(REGION).map(|f| Bounds::read(f, width, height)).collect();
        let roles: Vec<i32> = region_data.chunks_exact(REGION).map(|f| f[10] as i32).collect();
        let stance = Stance { posture, walked: head[16], pace: head[17], yaw: head[18], pitch: head[19], reach: head[20] };
        let poses = if given.is_empty() {
            stance::poses(&roles, &bounds, &stance, height)
        } else {
            given.chunks_exact(POSE).map(Pose::read).collect()
        };
        let regions: Vec<Region> = region_data
            .chunks_exact(REGION)
            .enumerate()
            .map(|(i, f)| Region {
                bounds: bounds[i],
                layers: [f[6], f[7], f[8]],
                load: f[9],
                comes: Comes::read(f[12]),
                leg: matches!(roles[i], stance::LEFT_LEG | stance::RIGHT_LEG),
                arm: matches!(roles[i], stance::LEFT_ARM | stance::RIGHT_ARM),
                shell: Shell::read(&shells[i * SHELL..]),
                pose: poses[i],
                // Only outwards, so a file can't make a circle.
                beyond: usize::try_from(f[11] as i32).ok().filter(|&b| b < bounds.len()),
            })
            .collect();
        let organs: Vec<Organ> = organ_data
            .chunks_exact(ORGAN)
            .map(|f| Organ {
                region: f[0] as usize,
                bounds: Bounds::read(&f[1..], width, height),
                strength: f[7].max(0.01),
                shallow: f[8] != 0.0,
                load: f[9],
            })
            .collect();
        if organs.iter().any(|o| o.region >= regions.len()) {
            return None;
        }
        // A ragdoll's poses are already against the world.
        let yaw = if posture == stance::LIMP { 0.0 } else { head[3] };
        Some(Input { head, regions, organs, state, frame: Frame::new(posture, yaw, width, height) })
    }
}

/// Where every region is, for the picture of the hitboxes: its box from the feet of the body at rest (6),
/// then the quaternion xyzw and the place that carry it to the world around the feet. Same input as `hit`.
pub fn poses(input: &[f32], output: &mut [f32]) -> Option<usize> {
    let all = Input::read(input)?;
    let count = all.regions.len() * (6 + POSE);
    for (r, out) in all.regions.iter().zip(output.get_mut(..count)?.chunks_exact_mut(6 + POSE)) {
        let turn = all.frame.turn * r.pose.turn;
        out[..3].copy_from_slice(&r.bounds.lo.array());
        out[3..6].copy_from_slice(&r.bounds.hi.array());
        out[6..9].copy_from_slice(&turn.v.array());
        out[9] = turn.w;
        out[10..13].copy_from_slice(&all.frame.outside(r.pose.at).array());
    }
    Some(count)
}

/// Input: kind, damage, posture (see stance.rs; 0 is upright), yaw in degrees, width, height,
/// seed, aimed region or -1, origin xyz and direction xyz relative to the feet, regions, organs,
/// how far it walked, how wide its steps are, yaw and pitch of the head against the body, how far
/// the arms are held out, whether limbs come off anywhere, how squarely an edge met, the kind of blade (see blade.rs),
/// what it is made of and how worn it is, which place kills this body at once and the organ that is. Then per region: box as fractions of the standing body (6),
/// skin, muscle, bone, load, role, region beyond or -1, how it comes off (see sever.rs). Then per organ: region, box (6), strength,
/// shallow, load. Then the armour over each region. For a limp body then a pose per region.
/// Then the state: CHANNELS per region, the organs' damage and their lasting damage.
///
/// An origin of NaN means unknown, a direction of zero means that only the origin is known.
/// Output: the region that was hit first, 1 if the blow came out the other side, where it went in
/// as fractions of that region's box, its direction in that region's own space, the region it came
/// out of or -1, where it came out, the share that armour let through, where it went in against the
/// feet in the world, 1 if the blow killed at once, then the new state.
/// Blocks from which a blow's origin tells nothing any more; also false for an unknown one, which is not a number.
const FAR: f32 = 1000.0;

pub fn hit(input: &[f32], output: &mut [f32]) -> Option<usize> {
    let Input { head, regions: parts, organs, state: old, frame } = Input::read(input)?;
    let (kind_id, energy, width) = (head[0] as usize, head[1].max(0.0), head[4]);
    if kind_id > BITES {
        return None;
    }
    let regions = parts.len();
    let state = output.get_mut(RESULT..RESULT + old.len())?;
    state.copy_from_slice(old);
    let count = organs.len();
    let blade = Blade::read(head[23], head[24], head[25]);
    let (weak, weak_organ) = (Weak::read(head[26]), usize::try_from(head[27] as i32).ok().filter(|&o| o < count));
    let mut body = Body {
        regions: parts,
        organs,
        state,
        width,
        all_places: head[21] > 0.0,
        deep: head[22].clamp(-1.0, 1.0),
        blade,
        crossed: vec![false; count],
        reached: vec![false; count],
    };

    let aimed = usize::try_from(head[7] as i32).ok().filter(|&i| i < regions);
    let mut dice = Dice(head[6].to_bits().wrapping_mul(0x9e37_79b9) | 1);
    dice.next();
    let left: Vec<usize> = (0..regions).filter(|&r| !body.lost(r)).collect();
    let any = *left.get((dice.next() * left.len() as f32) as usize)?;
    // What is gone can't be hit again.
    let aimed = aimed.map(|a| if body.lost(a) { any } else { a });
    if kind_id == SEVER {
        // Where it comes off instead of how hard the blow was; below zero the fingers, toes or ears that go.
        if head[1] < 0.0 {
            body.take_small(aimed?, (-head[1] * FIVE).round() as u32);
        } else {
            body.sever(aimed?, CLEAN, head[1].min(0.9));
        }
        let place = frame.outside(body.regions[aimed?].middle());
        output[..RESULT].fill(0.0);
        output[0] = aimed? as f32;
        output[8] = -1.0;
        output[12] = 1.0;
        output[13..16].copy_from_slice(&place.array());
        return Some(RESULT + old.len());
    }
    let kind = &KINDS[if kind_id == BITES { SEVER } else { kind_id }];

    let was_broken: Vec<bool> = (0..regions).map(|r| body.state[r * CHANNELS + BONE] >= 1.0).collect();
    let mut first = aimed.unwrap_or(any);
    let (mut through, mut let_in) = (false, 1.0);
    // Where it went in and out, and its way; without a path that is somewhere on the front.
    let mut spot = v(0.2 + 0.6 * dice.next(), 0.2 + 0.6 * dice.next(), 1.0);
    let (mut way, mut exit) = (v(0.0, 0.0, -1.0), None);
    match kind_id {
        BLAST | BURN | FALL => {
            let known = head[8].is_finite();
            let origin = if known { frame.inside(V3::from(&head[8..11])) } else { body.regions[any].middle() };
            let far = |r: &Region| (r.middle() - origin).len();
            let nearest = body.regions.iter().map(far).fold(f32::MAX, f32::min);
            let (mut worst, mut sum, mut got) = (0.0, 0.0, 0.0);
            for i in left {
                let share = match kind_id {
                    _ if aimed.is_some() => f32::from(aimed == Some(i)),
                    BLAST => ((nearest + 0.4) / (far(&body.regions[i]) + 0.4)).powi(2),
                    BURN => BURN_SHARE,
                    _ => body.regions[i].load,
                };
                if share > worst {
                    worst = share;
                    first = i;
                }
                if share > 0.0 {
                    let (_, passed) = body.strike(kind_id, i, energy * share, None);
                    if kind_id == FALL {
                        body.slips(i, energy * share * passed, &mut dice);
                    }
                    sum += share;
                    got += share * passed;
                    if kind_id == BLAST && energy * share * passed >= BLOWS_OFF && body.state[i * CHANNELS + BONE] >= 1.0 {
                        let (off, at) = body.place(i, dice.next());
                        body.sever(off, 1.0, at);
                    }
                }
            }
            let_in = if sum > 0.0 { got / sum } else { 1.0 };
            if kind_id == FALL && aimed.is_none() {
                let organs = &mut body.state[regions * CHANNELS..];
                for (o, state) in body.organs.iter().zip(organs) {
                    add(state, (energy * o.load - BACK_LIMIT) / o.strength);
                    if !o.within() {
                        add(state, (energy - STOPS.0) / STOPS.1);
                    }
                }
            }
        }
        _ => {
            let bounds = body.regions[first].bounds;
            let mut target = || bounds.at(0.2 + 0.6 * dice.next(), 0.2 + 0.6 * dice.next(), 0.2 + 0.6 * dice.next());
            let point = body.regions[first].pose.out(target());
            let given = V3::from(&head[11..14]);
            // From very far off the sums are too coarse to meet a body, so such a blow comes from nowhere in particular.
            let from = if aimed.is_none() && V3::from(&head[8..11]).len() < FAR {
                frame.inside(V3::from(&head[8..11]))
            } else {
                // Aimed blows come from the front.
                let angle = if aimed.is_some() { 0.0 } else { dice.next() * std::f32::consts::TAU };
                point + v(angle.sin(), 0.0, angle.cos()) * (2.0 * width)
            };
            let mut dir = (point - from).unit_or(v(0.0, 0.0, -1.0));
            if aimed.is_none() && given.len() > 1e-6 {
                dir = frame.way(given).unit_or(dir);
            }
            let crossed = |body: &Body, dir: V3| {
                let mut hits: Vec<(f32, usize)> = body
                    .regions
                    .iter()
                    .enumerate()
                    .filter(|(i, _)| !body.lost(*i))
                    .filter_map(|(i, r)| r.bounds.entry(r.pose.back(from), r.pose.back_way(dir), 0.0).map(|t| (t, i)))
                    .collect();
                hits.sort_by(|a, b| a.0.total_cmp(&b.0));
                hits
            };
            let mut path = crossed(&body, dir);
            if path.is_empty() {
                // The hitbox is wider than the body, so a hit that passes beside it takes the closest part.
                let miss = |r: &Region| (r.middle() - from).cross(dir).len();
                let closest =
                    body.regions.iter().map(miss).enumerate().filter(|(i, _)| !body.lost(*i)).min_by(|a, b| a.1.total_cmp(&b.1))?.0;
                dir = (body.regions[closest].middle() - from).unit_or(dir);
                path = crossed(&body, dir);
            }
            if let Some(aimed) = aimed {
                match path.iter().position(|p| p.1 == aimed) {
                    Some(at) => path = path.split_off(at),
                    None => {
                        // The way it came does not cross the part it was aimed at, as when that part is low and the
                        // blow high: it goes in at that part all the same, straight at its middle.
                        dir = (body.regions[aimed].middle() - from).unit_or(dir);
                        path = crossed(&body, dir);
                        path = match path.iter().position(|p| p.1 == aimed) {
                            Some(at) => path.split_off(at),
                            None => vec![(0.0, aimed)],
                        };
                    }
                }
            }
            // Nothing met on the way at all: the nearest part that is left takes it.
            if path.is_empty() {
                path = vec![(0.0, any)];
            }
            first = path[0].1;
            let own = body.regions[first].pose;
            way = own.back_way(dir);
            spot = body.regions[first].bounds.share(own.back(from) + way * path[0].0);
            let mut left = energy;
            for (i, (_, r)) in path.into_iter().enumerate() {
                let pose = body.regions[r].pose;
                let (from, dir) = (pose.back(from), pose.back_way(dir));
                let (behind, passed) = body.strike(kind_id, r, left, Some((from, dir)));
                if kind_id == 0 {
                    body.slips(r, left * passed, &mut dice);
                }
                if i == 0 {
                    let_in = passed;
                }
                left = behind;
                // Backwards from far behind, the first point met is the way out.
                let far = from + dir * 100.0;
                exit = body.regions[r].bounds.entry(far, -dir, 0.0).map(|t| (r, body.regions[r].bounds.share(far - dir * t)));
                if !kind.through || left <= 0.0 {
                    break;
                }
            }
            through = kind.through && left > 0.0;
            if kind_id == 0 && body.regions[first].comes == Comes::Head {
                body.shaken(first, energy * let_in, &mut dice);
            }
            body.take_off(kind_id, first, spot, energy * let_in, was_broken[first]);
        }
    }
    // A blow into the one place that ends this body at once.
    let killed = weak_organ.is_some_and(|o| weak.kills(kind_id, &body.blade, body.deep, body.crossed[o], body.reached[o]));
    if let (true, Some(o)) = (killed, weak_organ) {
        body.state[regions * CHANNELS + o] = 1.0;
    }
    let (out, leaves) = exit.filter(|_| through).map_or((-1.0, V3::default()), |(r, p)| (r as f32, p));
    let hit = &body.regions[first];
    let place = frame.outside(hit.pose.out(hit.bounds.at(spot.x, spot.y, spot.z)));
    output[..2].copy_from_slice(&[first as f32, f32::from(through)]);
    output[2..5].copy_from_slice(&spot.array());
    output[5..8].copy_from_slice(&way.array());
    output[8] = out;
    output[9..12].copy_from_slice(&leaves.array());
    output[12] = let_in.clamp(0.0, 1.0);
    output[13..16].copy_from_slice(&place.array());
    output[16] = f32::from(killed);
    Some(RESULT + old.len())
}

#[cfg(test)]
mod tests {
    use super::*;

    const HEAD: usize = 0;
    const CHEST: usize = 1;
    const LEFT_ARM: usize = 2;
    const LEFT_SHIN: usize = 3;
    /// A small person: head with brain, chest with heart and spine, left arm, left shin.
    #[rustfmt::skip]
    const REGIONS: [f32; 4 * REGION] = [
        -0.4, 0.8, -0.4, 0.4, 1.0, 0.4,   1.5, 1.0, 7.0, 0.0, 0.0, -1.0, 0.0,
        -0.4, 0.4, -0.2, 0.4, 0.8, 0.2,   2.0, 5.0, 8.0, 0.0, 0.0, -1.0, 0.0,
         0.4, 0.4, -0.2, 0.8, 0.8, 0.2,   2.0, 5.0, 6.0, 0.0, 2.0, -1.0, 1.0,
         0.0, 0.0, -0.2, 0.4, 0.4, 0.2,   2.0, 5.0, 9.0, 1.0, 4.0, -1.0, 1.0,
    ];
    #[rustfmt::skip]
    const ORGANS: [f32; 3 * ORGAN] = [
        0.0, -0.3, 0.85, -0.3, 0.3, 0.95, 0.3,     3.0, 0.0, 0.0,
        1.0, -0.3, 0.42, -0.05, 0.3, 0.78, 0.15,   4.0, 0.0, 0.0,
        1.0, -0.1, 0.4, -0.2, 0.1, 0.8, -0.1,      5.0, 0.0, 0.4,
    ];
    const NONE: V3 = v(0.0, 0.0, 0.0);
    const UNKNOWN: V3 = v(f32::NAN, 0.0, 0.0);

    struct Blow {
        kind: usize,
        damage: f32,
        aimed: i32,
        yaw: f32,
        posture: f32,
        from: V3,
        dir: V3,
        stance: [f32; 5],
        /// The region under iron.
        armor: i32,
        deep: f32,
        /// Kind of blade, material and wear; the place that kills and its organ.
        blade: [f32; 3],
        weak: [f32; 2],
    }

    impl Default for Blow {
        fn default() -> Blow {
            Blow {
                kind: 0,
                damage: 6.0,
                aimed: -1,
                yaw: 0.0,
                posture: 0.0,
                from: UNKNOWN,
                dir: NONE,
                stance: [0.0; 5],
                armor: -1,
                deep: 0.0,
                blade: [0.0; 3],
                weak: [0.0, -1.0],
            }
        }
    }

    impl Blow {
        fn on(&self, state: &[f32]) -> Vec<f32> {
            self.with(state, 7.0)
        }
        fn with(&self, state: &[f32], seed: f32) -> Vec<f32> {
            let input = self.input(state, seed);
            let mut out = vec![0.0; RESULT + state.len()];
            assert_eq!(hit(&input, &mut out), Some(out.len()));
            assert!(out.iter().all(|x| x.is_finite()));
            assert!(out[RESULT..].iter().zip(state).all(|(new, old)| new >= old && *new <= 1.0), "wounds only grow, up to 1");
            out
        }
        fn input(&self, state: &[f32], seed: f32) -> Vec<f32> {
            let mut input = vec![self.kind as f32, self.damage, self.posture, self.yaw, 0.6, 1.8, seed, self.aimed as f32];
            input.extend(self.from.array());
            input.extend(self.dir.array());
            input.extend([4.0, 3.0]);
            input.extend(self.stance);
            input.push(1.0);
            input.push(self.deep);
            input.extend(self.blade);
            input.extend(self.weak);
            input.extend(REGIONS);
            input.extend(ORGANS);
            (0..4).for_each(|r| input.extend(if self.armor == r { [15.0, 0.0, 0.0, 1.0, 1.0] } else { [0.0; 5] }));
            input.extend(state);
            input
        }
        fn seeded(&self, seed: f32) -> Vec<f32> {
            self.with(&[0.0; 4 * CHANNELS + 6], seed)
        }
        fn once(&self) -> Vec<f32> {
            self.on(&[0.0; 4 * CHANNELS + 6])
        }
    }

    fn of(out: &[f32], region: usize, channel: usize) -> f32 {
        out[RESULT + region * CHANNELS + channel]
    }
    fn organ(out: &[f32], i: usize) -> f32 {
        out[RESULT + 4 * CHANNELS + i]
    }

    #[test]
    fn a_point_in_the_core_of_a_slime_ends_it_and_a_netherite_sword_the_heart_of_a_warden() {
        let through = |kind: usize, blade: [f32; 3], weak: f32, from: V3| {
            Blow { kind, damage: 4.0, from, dir: v(0.0, 0.0, -1.0), blade, weak: [weak, 1.0], ..Default::default() }.once()
        };
        let front = v(0.0, 1.1, 5.0);
        let core = through(PIERCE, [0.0; 3], 1.0, front);
        assert!(core[16] == 1.0 && organ(&core, 1) == 1.0, "{:?}", &core[..RESULT]);
        assert_eq!(through(PIERCE, [0.0; 3], 0.0, front)[16], 0.0, "anyone else only gets a wound");
        assert_eq!(through(0, [0.0; 3], 1.0, front)[16], 0.0, "a dull blow only shakes the jelly");
        // Beside the core, on the arm, it is only a wound.
        assert_eq!(through(PIERCE, [0.0; 3], 1.0, v(0.36, 1.1, 5.0))[16], 0.0);
        let netherite = through(PIERCE, [2.0, 6.0, 0.0], 2.0, front);
        assert!(netherite[16] == 1.0 && organ(&netherite, 1) == 1.0);
        assert_eq!(through(PIERCE, [2.0, 5.0, 0.0], 2.0, front)[16], 0.0, "diamond is not enough");
        assert_eq!(through(CUT, [2.0, 6.0, 0.0], 2.0, front)[16], 0.0, "it has to be driven in");
        assert_eq!(through(PIERCE, [3.0, 6.0, 0.0], 2.0, front)[16], 0.0, "with a sword");
    }

    #[test]
    fn a_blow_aimed_at_a_part_it_would_not_cross_still_lands_there() {
        // From over the head, aimed at the shin.
        let low = Blow { damage: 4.0, aimed: LEFT_SHIN as i32, from: v(0.0, 1.3, 5.0), dir: v(0.0, 0.0, -1.0), ..Default::default() }.once();
        assert_eq!(low[0] as usize, LEFT_SHIN, "{:?}", &low[..RESULT]);
        // Going past everything, with nothing aimed at.
        let past = Blow { damage: 4.0, from: v(3.0, 3.0, 5.0), dir: v(0.0, 1.0, 0.0), ..Default::default() }.once();
        assert!((past[0] as usize) < 4);
    }

    #[test]
    fn dull_blows_never_reach_the_heart_however_many() {
        let mut state = vec![0.0; 4 * CHANNELS + 6];
        for seed in 0..200 {
            let blow = Blow { damage: 3.0, aimed: CHEST as i32, ..Default::default() };
            let out = blow.with(&state, seed as f32);
            state.copy_from_slice(&out[RESULT..]);
        }
        assert!(state[CHEST * CHANNELS + BONE] >= 1.0, "ribs still whole");
        assert!(state[4 * CHANNELS + 1] <= 3.0 / DULL_FULL, "{}", state[4 * CHANNELS + 1]);
    }

    #[test]
    fn a_hard_blow_on_the_head_now_and_then_bleeds_inside() {
        // The head of the test body with a vessel in it, the last of the organs.
        let inside = (0..400)
            .filter(|seed| {
                let mut input = Blow { damage: 9.0, aimed: HEAD as i32, ..Default::default() }.input(&[0.0; 4 * CHANNELS + 6], *seed as f32);
                let input_len = input.len();
                input[input_len - (4 * CHANNELS + 6) - 4 * 5 - ORGAN + 9] = -1.0;
                input[input_len - (4 * CHANNELS + 6) - 4 * 5 - ORGAN] = HEAD as f32;
                // It comes off as a head does.
                input[HEADER + 12] = 5.0;
                let mut out = vec![0.0; RESULT + 4 * CHANNELS + 6];
                hit(&input, &mut out).unwrap();
                out[RESULT + 4 * CHANNELS + 2] > 0.0
            })
            .count();
        assert!((20..120).contains(&inside), "{inside}");
    }

    #[test]
    fn hard_blows_put_joints_out_but_not_the_thigh_or_a_soft_one() {
        // Many dice, on the left arm (nothing beyond it: a forearm) and the shin.
        let tries = |damage: f32, region: usize| {
            (0..400)
                .map(|seed| {
                    let blow = Blow { damage, aimed: region as i32, ..Default::default() };
                    of(&blow.seeded(seed as f32), region, DISLOCATED)
                })
                .collect::<Vec<f32>>()
        };
        let soft = tries(3.0, LEFT_ARM);
        assert!(soft.iter().all(|&d| d == 0.0));
        let hard = tries(8.0, LEFT_ARM);
        let (elbows, fingers) = (hard.iter().filter(|&&d| d == 1.0).count(), hard.iter().filter(|&&d| d == FINGER).count());
        assert!(elbows > 10 && fingers > 10 && elbows + fingers < 200, "{elbows} {fingers}");
        assert!(tries(8.0, LEFT_SHIN).iter().any(|&d| d == 1.0));
        assert!(tries(8.0, CHEST).iter().all(|&d| d == 0.0));
    }

    #[test]
    fn each_kind_leaves_its_own_wound() {
        let chest = |kind| Blow { kind, aimed: CHEST as i32, ..Default::default() }.once();
        let (blunt, cut, pierce, burn) = (chest(0), chest(1), chest(2), chest(BURN));
        assert!(of(&blunt, CHEST, 0) > 0.3 && of(&blunt, CHEST, 1) == 0.0 && of(&blunt, CHEST, 2) == 0.0);
        assert!(of(&cut, CHEST, 1) > 0.9 && organ(&cut, 1) == 0.0, "a cut stops at the ribs");
        assert!(of(&pierce, CHEST, 2) > 0.9 && organ(&pierce, 1) > 0.1, "a stab reaches the heart");
        assert!(of(&burn, CHEST, 3) > 0.9 && of(&burn, CHEST, BONE) == 0.0);
        assert!(of(&pierce, CHEST, MUSCLE) < of(&cut, CHEST, MUSCLE), "a stab is narrow");
    }

    #[test]
    fn a_strong_shot_goes_through_the_arm_into_the_chest() {
        let from_the_left = |damage| Blow { kind: 3, damage, from: v(5.0, 1.1, 0.0), dir: v(-1.0, 0.0, 0.0), ..Default::default() }.once();
        let strong = from_the_left(12.0);
        assert_eq!(strong[0] as usize, LEFT_ARM);
        assert!(of(&strong, CHEST, 2) > 0.0 && organ(&strong, 1) > 0.0);
        let weak = from_the_left(1.5);
        assert!(weak[0] as usize == LEFT_ARM && of(&weak, CHEST, 2) == 0.0 && weak[1] == 0.0);
    }

    #[test]
    fn a_full_blade_goes_deeper_than_its_tip() {
        let state = [0.0; 4 * CHANNELS + 6];
        let [graze, usual, full] = [-1.0, 0.0, 1.0].map(|deep| Blow { kind: CUT, aimed: CHEST as i32, deep, ..Blow::default() }.on(&state));
        let (muscle, heart) = (CHEST * CHANNELS + MUSCLE, 4 * CHANNELS + 1);
        let at = |out: &[f32], i: usize| out[RESULT + i];
        assert!(at(&graze, muscle) < at(&usual, muscle) && at(&usual, muscle) <= at(&full, muscle));
        assert!(at(&graze, heart) == 0.0 && at(&full, heart) >= at(&usual, heart));
    }

    #[test]
    fn a_blow_tells_where_it_went_in_and_out() {
        let shot = Blow { kind: 3, damage: 40.0, from: v(0.0, 1.1, 5.0), dir: v(0.0, 0.0, -1.0), ..Default::default() }.once();
        assert_eq!((shot[0] as usize, shot[1], shot[8] as usize), (CHEST, 1.0, CHEST));
        assert!(
            (shot[2] - 0.5).abs() < 0.01 && shot[4] > 0.99 && shot[7] < -0.99 && shot[11] < 0.01,
            "in the front, out the back: {:?}",
            &shot[..RESULT]
        );
        let bite = Blow { kind: BITES, damage: 3.0, aimed: LEFT_ARM as i32, ..Default::default() }.once();
        assert!(
            of(&bite, LEFT_ARM, BITE) > 0.5 && of(&bite, LEFT_ARM, 1) == 0.0 && of(&bite, LEFT_ARM, INFECTION) > 0.05 && bite[8] == -1.0
        );
    }

    #[test]
    fn the_side_follows_the_way_the_body_faces() {
        // Facing west, the left hand is to the south.
        let out = Blow { yaw: 90.0, from: v(0.0, 1.1, 5.0), dir: v(0.0, 0.0, -1.0), ..Default::default() }.once();
        assert_eq!(out[0] as usize, LEFT_ARM);
        // Swimming south, the head is in the south.
        let out = Blow { posture: 1.0, from: v(0.0, 3.0, 0.75), dir: v(0.0, -1.0, 0.0), ..Default::default() }.once();
        assert_eq!(out[0] as usize, HEAD);
        // Seen from above a swimmer shows the back, a sleeper the chest.
        let shot =
            |posture| Blow { kind: 1, damage: 30.0, posture, from: v(0.0, 3.0, 0.2), dir: v(0.0, -1.0, 0.0), ..Default::default() }.once();
        assert!(organ(&shot(1.0), 2) > 0.0 && organ(&shot(2.0), 2) > 0.0);
    }

    #[test]
    fn falls_break_legs_and_then_the_back() {
        let fall = |damage| Blow { kind: FALL, damage, ..Default::default() }.once();
        assert!(of(&fall(2.0), LEFT_SHIN, BONE) < 0.3);
        assert!(of(&fall(10.0), LEFT_SHIN, BONE) >= 1.0);
        assert!(organ(&fall(6.0), 2) == 0.0 && organ(&fall(18.0), 2) > 0.3);
        assert_eq!(of(&fall(18.0), HEAD, BONE), 0.0);
    }

    #[test]
    fn a_blast_wounds_everything_but_the_near_side_most() {
        let out = Blow { kind: BLAST, damage: 10.0, from: v(0.0, 0.0, 1.0), ..Default::default() }.once();
        assert_eq!(out[0] as usize, LEFT_SHIN);
        for region in 0..4 {
            assert!(of(&out, region, 1) > 0.0 && of(&out, region, 3) > 0.0);
        }
        assert!(of(&out, LEFT_SHIN, MUSCLE) > of(&out, LEFT_ARM, MUSCLE));
    }

    #[test]
    fn heavy_blows_take_limbs_off_but_not_the_chest() {
        let arm = Blow { kind: CUT, damage: 25.0, aimed: LEFT_ARM as i32, ..Default::default() }.once();
        assert!(of(&arm, LEFT_ARM, LOST) == 1.0 && of(&arm, LEFT_ARM, BLEED) == 1.0);
        let chest = Blow { kind: CUT, damage: 25.0, aimed: CHEST as i32, ..Default::default() }.once();
        assert_eq!(of(&chest, CHEST, LOST), 0.0);
        let sword = Blow { kind: CUT, damage: 6.0, aimed: LEFT_ARM as i32, ..Default::default() }.once();
        assert!(of(&sword, LEFT_ARM, LOST) == 0.0 && of(&sword, LEFT_ARM, BLEED) > 0.5);
        // The next shot from the left finds the chest, because the arm is gone.
        let input = Blow { kind: 3, damage: 6.0, from: v(5.0, 1.1, 0.0), dir: v(-1.0, 0.0, 0.0), ..Default::default() }.on(&arm[RESULT..]);
        assert_eq!(input[0] as usize, CHEST);
        let severed = Blow { kind: SEVER, aimed: LEFT_SHIN as i32, ..Default::default() }.once();
        assert_eq!(of(&severed, LEFT_SHIN, LOST), 1.0);
    }

    #[test]
    fn bare_bones_crack_and_come_off_without_blood() {
        let bones: Vec<f32> = REGIONS.chunks(REGION).flat_map(|r| [&r[..6], &[0.0, 0.0], &r[8..]].concat()).collect();
        let mut state = vec![0.0; 4 * CHANNELS];
        let mut blows = 0;
        while state[LEFT_ARM * CHANNELS + LOST] == 0.0 {
            let mut input = vec![0.0, 5.0, 0.0, 0.0, 0.6, 1.8, 7.0, LEFT_ARM as f32, f32::NAN, 0.0, 0.0, 0.0, 0.0, 0.0, 4.0, 0.0];
            input.extend([0.0; 7]);
            input.extend([0.0, 0.0, 0.0, 0.0, -1.0]);
            input.extend(&bones);
            input.extend([0.0; 4 * SHELL]);
            input.extend(&state);
            let mut out = vec![0.0; RESULT + state.len()];
            hit(&input, &mut out).unwrap();
            state.copy_from_slice(&out[RESULT..]);
            blows += 1;
            assert!(blows < 20 && state.chunks(CHANNELS).all(|own| own[BLEED] == 0.0 && own[0] == 0.0 && own[MUSCLE] == 0.0));
        }
        assert!(blows > 2, "{blows}");
    }

    #[test]
    fn repeated_blows_get_deeper() {
        let stab = Blow { kind: 2, damage: 3.0, aimed: CHEST as i32, ..Default::default() };
        let first = stab.once();
        let second = stab.on(&first[RESULT..]);
        assert!(organ(&second, 1) - organ(&first, 1) > organ(&first, 1), "an open wound lets more through");
    }

    #[test]
    fn a_blow_beside_the_body_still_lands_and_bad_input_is_refused() {
        let out = Blow { from: v(-0.29, 0.3, 5.0), dir: v(0.0, 0.0, -1.0), ..Default::default() }.once();
        assert!(out[RESULT..].iter().any(|x| *x > 0.0));
        let far = Blow { from: v(-1.0e7, 0.6, -2.5e6), dir: v(0.0, 0.0, 1.0), ..Default::default() }.once();
        assert!(far[RESULT..].iter().any(|x| *x > 0.0));
        let mut out = [0.0; 64];
        assert_eq!(hit(&[0.0; 8], &mut out), None);
        let mut input = vec![0.0; HEADER];
        input[1] = f32::NAN;
        assert_eq!(hit(&input, &mut out), None);
    }

    #[test]
    fn a_hand_in_front_is_hit_where_it_is() {
        let shot = |stance, from| Blow { kind: 3, from, dir: v(0.0, -1.0, 0.0), stance, ..Default::default() }.once();
        // Held out in front, the arm lies half a block before the body.
        let out = shot([0.0, 0.0, 0.0, 0.0, 1.0], v(0.36, 3.0, 0.5));
        assert_eq!(out[0] as usize, LEFT_ARM);
        assert!((V3::from(&out[13..]) - v(0.36, 1.45, 0.5)).len() < 0.1, "{:?}", &out[..RESULT]);
        // While walking, the left leg is in front of the body.
        let out =
            Blow { kind: 1, from: v(0.12, 0.2, 3.0), dir: v(0.0, 0.0, -1.0), stance: [0.0, 1.0, 0.0, 0.0, 0.0], ..Default::default() }
                .once();
        assert!(out[0] as usize == LEFT_SHIN && out[15] > 0.4, "{:?}", &out[..RESULT]);
    }

    #[test]
    fn armour_protects_only_what_it_covers() {
        let cut = |aimed: usize| Blow { kind: 1, aimed: aimed as i32, armor: CHEST as i32, ..Default::default() }.once();
        let (chest, arm) = (cut(CHEST), cut(LEFT_ARM));
        assert!(chest[12] < 0.75 && arm[12] == 1.0);
        assert!(of(&chest, CHEST, 0) > 0.05 && of(&chest, CHEST, MUSCLE) < of(&arm, LEFT_ARM, MUSCLE), "bruised instead of cut");
    }

    #[test]
    fn poses_of_a_limp_body_come_from_its_ragdoll() {
        // The whole body lies on its back with the head to the north, one block up.
        let lying = Pose { turn: Quat::from_axes(v(1.0, 0.0, 0.0), v(0.0, 0.0, -1.0), v(0.0, 1.0, 0.0)), at: v(0.0, 1.0, 0.0) };
        let mut input =
            vec![1.0, 6.0, 5.0, 77.0, 0.6, 1.8, 7.0, -1.0, 0.0, 3.0, -1.6, 0.0, -1.0, 0.0, 4.0, 3.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0];
        input.extend([0.0, 0.0, 0.0, 0.0, -1.0]);
        input.extend(REGIONS);
        input.extend(ORGANS);
        input.extend([0.0; 4 * SHELL]);
        (0..4).for_each(|_| input.extend([lying.turn.v.x, lying.turn.v.y, lying.turn.v.z, lying.turn.w, 0.0, 1.0, 0.0]));
        input.extend([0.0; 4 * CHANNELS + 6]);
        let mut out = vec![0.0; RESULT + 4 * CHANNELS + 6];
        hit(&input, &mut out).unwrap();
        assert!(out[0] as usize == HEAD && (out[14] - 1.24).abs() < 0.01, "{:?}", &out[..RESULT]);
        let mut shown = [0.0; 4 * (6 + POSE)];
        assert_eq!(poses(&input, &mut shown), Some(shown.len()));
        assert!((shown[11] - 1.0).abs() < 1e-5);
    }
}
