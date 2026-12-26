//! One blow against one body: which layers and organs it reaches, and how badly.
//!
//! Body space: x to the creature's left, y up from the feet, z to its front, in blocks.

use crate::math::{v, V3};

/// Floats per section of the buffers; must match Anatomy.java.
const HEADER: usize = 16;
const REGION: usize = 10;
const ORGAN: usize = 10;
/// Bruise, cut, hole, burn, muscle, bone.
const CHANNELS: usize = 6;
const MUSCLE: usize = 4;
const BONE: usize = 5;

/// How one kind of blow treats the layers. `tears` is damage done per point of damage, `costs`
/// is how much of the blow each layer absorbs per point of its strength.
struct Kind {
    /// Share of the skin damage that shows as bruise, cut, hole and burn.
    skin: [f32; 4],
    /// Skin, muscle, bone, organ.
    tears: [f32; 4],
    /// Skin, muscle, bone.
    costs: [f32; 3],
    /// Goes on into whatever is behind the first body part.
    through: bool,
    /// Half the width of the wound, for a creature one block wide.
    reach: f32,
}

// The order matches Injuries.Kind in Java. All numbers are estimates.
const KINDS: [Kind; 7] = [
    // Blunt: bruises, and what bone does not absorb shakes the organs.
    Kind { skin: [1.0, 0.0, 0.0, 0.0], tears: [0.3, 0.5, 0.6, 0.3], costs: [0.0, 0.15, 0.35], through: false, reach: 0.25 },
    // Cut: long and shallow.
    Kind { skin: [0.0, 1.0, 0.0, 0.0], tears: [1.0, 0.7, 0.35, 0.5], costs: [0.3, 0.6, 0.9], through: false, reach: 0.2 },
    // Pierce: narrow and deep.
    Kind { skin: [0.0, 0.0, 1.0, 0.0], tears: [0.5, 0.35, 0.3, 0.7], costs: [0.2, 0.25, 0.2], through: true, reach: 0.06 },
    // Projectile: deeper still.
    Kind { skin: [0.0, 0.0, 1.0, 0.0], tears: [0.5, 0.35, 0.45, 0.9], costs: [0.1, 0.15, 0.2], through: true, reach: 0.06 },
    // Blast: torn, burnt and shaken at once.
    Kind { skin: [0.6, 1.0, 0.0, 0.5], tears: [0.6, 0.4, 0.4, 0.3], costs: [0.1, 0.25, 0.2], through: false, reach: 9.0 },
    // Burn: skin first, muscle once the skin is gone.
    Kind { skin: [0.0, 0.0, 0.0, 1.0], tears: [1.0, 0.25, 0.0, 0.0], costs: [0.7, 1.0, 1.0], through: false, reach: 0.0 },
    // Fall: the load goes through the bones.
    Kind { skin: [1.0, 0.0, 0.0, 0.0], tears: [0.2, 0.1, 1.0, 0.0], costs: [0.0, 0.05, 1.0], through: false, reach: 0.0 },
];
const BLAST: usize = 4;
const BURN: usize = 5;
const FALL: usize = 6;

/// Every part of the body gets this share of a burn.
const BURN_SHARE: f32 = 0.25;
/// Share of its strength that an organ takes out of a blow passing through.
const ORGAN_COST: f32 = 0.3;
/// Fall damage the back can take before it suffers.
const BACK_LIMIT: f32 = 3.0;

#[derive(Clone, Copy)]
struct Bounds {
    lo: V3,
    hi: V3,
}

impl Bounds {
    /// From fractions of the hitbox.
    fn read(f: &[f32], w: f32, h: f32) -> Bounds {
        let scale = v(w, h, w);
        Bounds { lo: V3::from(f).times(scale), hi: V3::from(&f[3..]).times(scale) }
    }
    fn center(self) -> V3 {
        (self.lo + self.hi) * 0.5
    }
    fn at(self, x: f32, y: f32, z: f32) -> V3 {
        self.lo + (self.hi - self.lo).times(v(x, y, z))
    }
    /// How far along the ray it enters this box when the box is `by` larger on every side.
    fn entry(self, from: V3, dir: V3, by: f32) -> Option<f32> {
        let (mut near, mut far) = (0.0f32, f32::MAX);
        let (lo, hi) = ((self.lo - from).array(), (self.hi - from).array());
        for (axis, d) in dir.array().into_iter().enumerate() {
            let (lo, hi) = (lo[axis] - by, hi[axis] + by);
            if d.abs() < 1e-6 {
                if lo > 0.0 || hi < 0.0 {
                    return None;
                }
                continue;
            }
            let (a, b) = (lo / d, hi / d);
            near = near.max(a.min(b));
            far = far.min(a.max(b));
        }
        (near <= far).then_some(near)
    }
}

struct Region {
    bounds: Bounds,
    /// Strength of skin, muscle and bone; 0 when it has none.
    layers: [f32; 3],
    /// Share of a fall it carries.
    load: f32,
}

struct Organ {
    region: usize,
    bounds: Bounds,
    strength: f32,
    /// In front of the bone.
    shallow: bool,
    load: f32,
}

struct Body<'a> {
    regions: Vec<Region>,
    organs: Vec<Organ>,
    /// CHANNELS per region, then one per organ; 0 is healthy, 1 is destroyed.
    state: &'a mut [f32],
    width: f32,
}

fn add(value: &mut f32, amount: f32) {
    *value = (*value + amount.max(0.0)).clamp(0.0, 1.0);
}

impl Body<'_> {
    /// Sends a blow of `energy` through one region. Returns what is left behind it.
    fn wound(&mut self, kind: &Kind, r: usize, mut energy: f32, ray: Option<(V3, V3)>) -> f32 {
        let layers = self.regions[r].layers;
        let (wounds, organs) = self.state.split_at_mut(self.regions.len() * CHANNELS);
        let own = &mut wounds[r * CHANNELS..][..CHANNELS];

        // Open skin and torn muscle no longer hold a blow back.
        if layers[0] > 0.0 {
            let open = own[1].max(own[2]).max(own[3]);
            for (channel, share) in kind.skin.iter().enumerate() {
                add(&mut own[channel], energy * share * kind.tears[0] / layers[0]);
            }
            energy = (energy - kind.costs[0] * layers[0] * (1.0 - open)).max(0.0);
        }
        if layers[1] > 0.0 {
            let torn = own[MUSCLE];
            add(&mut own[MUSCLE], energy * kind.tears[1] / layers[1]);
            energy = (energy - kind.costs[1] * layers[1] * (1.0 - torn)).max(0.0);
        }
        let mut reached: Vec<(f32, usize)> = self.organs.iter().enumerate()
            .filter(|(_, o)| o.region == r)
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
                energy = (energy - kind.costs[2] * layers[2] * (1.0 - broken)).max(0.0);
            }
            for &(_, i) in reached.iter().filter(|(_, i)| self.organs[*i].shallow == shallow) {
                let strength = self.organs[i].strength;
                add(&mut organs[i], energy * kind.tears[3] / strength);
                energy = (energy - ORGAN_COST * strength).max(0.0);
            }
        }
        energy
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

/// Input: kind, damage, posture (0 upright, 1 face down, 2 face up), yaw in degrees, width,
/// height, seed, aimed region or -1, origin xyz and direction xyz relative to the feet, regions,
/// organs. Then per region: box as fractions of the hitbox (6), skin, muscle, bone, load. Then
/// per organ: region, box (6), strength, shallow, load. Then the state.
///
/// An origin of NaN means unknown, a direction of zero means that only the origin is known.
/// Output: the region that was hit first, 1 if the blow came out the other side, the new state.
pub fn hit(input: &[f32], output: &mut [f32]) -> Option<usize> {
    let (head, rest) = input.split_at_checked(HEADER)?;
    if !head[1].is_finite() || !(head[4] > 0.0 && head[5] > 0.0) {
        return None;
    }
    let (kind_id, energy, posture) = (head[0] as usize, head[1].max(0.0), head[2]);
    let kind = KINDS.get(kind_id)?;
    let (width, height) = (head[4], head[5]);
    let (regions, organs) = (head[14] as usize, head[15] as usize);
    let (region_data, rest) = rest.split_at_checked(regions.checked_mul(REGION)?)?;
    let (organ_data, old) = rest.split_at_checked(organs.checked_mul(ORGAN)?)?;
    let state = output.get_mut(2..2 + old.len())?;
    if regions == 0 || old.len() != regions * CHANNELS + organs {
        return None;
    }
    state.copy_from_slice(old);

    let mut body = Body {
        regions: region_data.chunks_exact(REGION).map(|f| Region {
            bounds: Bounds::read(f, width, height),
            layers: [f[6], f[7], f[8]],
            load: f[9],
        }).collect(),
        organs: organ_data.chunks_exact(ORGAN).map(|f| Organ {
            region: f[0] as usize,
            bounds: Bounds::read(&f[1..], width, height),
            strength: f[7].max(0.01),
            shallow: f[8] != 0.0,
            load: f[9],
        }).collect(),
        state,
        width,
    };
    if body.organs.iter().any(|o| o.region >= regions) {
        return None;
    }

    let (sin, cos) = head[3].to_radians().sin_cos();
    let turn = |p: V3| {
        let (left, front) = (p.x * cos + p.z * sin, p.z * cos - p.x * sin);
        match posture as i32 {
            1 => v(left, front, -p.y),
            2 => v(left, front, p.y),
            _ => v(left, p.y, front),
        }
    };
    // Lying down, the middle of the body is where the feet would be.
    let shift = match posture as i32 {
        1 => v(0.0, height / 2.0, width / 2.0),
        2 => v(0.0, height / 2.0, -width / 2.0),
        _ => V3::default(),
    };
    let aimed = usize::try_from(head[7] as i32).ok().filter(|&i| i < regions);
    let mut dice = Dice(head[6].to_bits().wrapping_mul(0x9e37_79b9) | 1);
    dice.next();
    let any = ((dice.next() * regions as f32) as usize).min(regions - 1);

    let mut first = aimed.unwrap_or(any);
    let mut through = false;
    match kind_id {
        BLAST | BURN | FALL => {
            let known = head[8].is_finite();
            let origin = if known { turn(V3::from(&head[8..11])) + shift } else { body.regions[any].bounds.center() };
            let far = |r: &Region| (r.bounds.center() - origin).len();
            let nearest = body.regions.iter().map(far).fold(f32::MAX, f32::min);
            let mut worst = 0.0;
            for i in 0..regions {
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
                    body.wound(kind, i, energy * share, None);
                }
            }
            if kind_id == FALL && aimed.is_none() {
                let organs = &mut body.state[regions * CHANNELS..];
                for (o, state) in body.organs.iter().zip(organs) {
                    add(state, (energy * o.load - BACK_LIMIT) / o.strength);
                }
            }
        }
        _ => {
            let bounds = body.regions[first].bounds;
            let mut target = || bounds.at(0.2 + 0.6 * dice.next(), 0.2 + 0.6 * dice.next(), 0.2 + 0.6 * dice.next());
            let point = target();
            let given = V3::from(&head[11..14]);
            let from = if aimed.is_none() && head[8].is_finite() {
                turn(V3::from(&head[8..11])) + shift
            } else {
                // Aimed blows come from the front.
                let angle = if aimed.is_some() { 0.0 } else { dice.next() * std::f32::consts::TAU };
                v(point.x, point.y, point.z) + v(angle.sin(), 0.0, angle.cos()) * (2.0 * width)
            };
            let mut dir = (point - from).unit_or(v(0.0, 0.0, -1.0));
            if aimed.is_none() && given.len() > 1e-6 {
                dir = turn(given).unit_or(dir);
            }
            let crossed = |body: &Body, dir: V3| {
                let mut hits: Vec<(f32, usize)> = body.regions.iter().enumerate()
                    .filter_map(|(i, r)| r.bounds.entry(from, dir, 0.0).map(|t| (t, i)))
                    .collect();
                hits.sort_by(|a, b| a.0.total_cmp(&b.0));
                hits
            };
            let mut path = crossed(&body, dir);
            if path.is_empty() {
                // The hitbox is wider than the body, so a hit that passes beside it takes the closest part.
                let miss = |r: &Region| (r.bounds.center() - from).cross(dir).len();
                let closest = body.regions.iter().map(miss).enumerate().min_by(|a, b| a.1.total_cmp(&b.1))?.0;
                dir = (body.regions[closest].bounds.center() - from).unit_or(dir);
                path = crossed(&body, dir);
            }
            if let Some(aimed) = aimed {
                path = path.split_off(path.iter().position(|p| p.1 == aimed)?);
            }
            first = path.first()?.1;
            let mut left = energy;
            for (_, r) in path {
                left = body.wound(kind, r, left, Some((from, dir)));
                if !kind.through || left <= 0.0 {
                    break;
                }
            }
            through = kind.through && left > 0.0;
        }
    }
    output[0] = first as f32;
    output[1] = f32::from(through);
    Some(2 + old.len())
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
        -0.4, 0.8, -0.4, 0.4, 1.0, 0.4,   1.5, 1.0, 7.0, 0.0,
        -0.4, 0.4, -0.2, 0.4, 0.8, 0.2,   2.0, 5.0, 8.0, 0.0,
         0.4, 0.4, -0.2, 0.8, 0.8, 0.2,   2.0, 5.0, 6.0, 0.0,
         0.0, 0.0, -0.2, 0.4, 0.4, 0.2,   2.0, 5.0, 9.0, 1.0,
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
    }

    impl Default for Blow {
        fn default() -> Blow {
            Blow { kind: 0, damage: 6.0, aimed: -1, yaw: 0.0, posture: 0.0, from: UNKNOWN, dir: NONE }
        }
    }

    impl Blow {
        fn on(&self, state: &[f32]) -> Vec<f32> {
            let mut input = vec![self.kind as f32, self.damage, self.posture, self.yaw, 0.6, 1.8, 7.0, self.aimed as f32];
            input.extend(self.from.array());
            input.extend(self.dir.array());
            input.extend([4.0, 3.0]);
            input.extend(REGIONS);
            input.extend(ORGANS);
            input.extend(state);
            let mut out = vec![0.0; 2 + state.len()];
            assert_eq!(hit(&input, &mut out), Some(out.len()));
            assert!(out.iter().all(|x| x.is_finite()));
            assert!(out[2..].iter().zip(state).all(|(new, old)| new >= old && *new <= 1.0), "wounds only grow, up to 1");
            out
        }
        fn once(&self) -> Vec<f32> {
            self.on(&[0.0; 4 * CHANNELS + 3])
        }
    }

    fn of(out: &[f32], region: usize, channel: usize) -> f32 {
        out[2 + region * CHANNELS + channel]
    }
    fn organ(out: &[f32], i: usize) -> f32 {
        out[2 + 4 * CHANNELS + i]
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
    fn the_side_follows_the_way_the_body_faces() {
        // Facing west, the left hand is to the south.
        let out = Blow { yaw: 90.0, from: v(0.0, 1.1, 5.0), dir: v(0.0, 0.0, -1.0), ..Default::default() }.once();
        assert_eq!(out[0] as usize, LEFT_ARM);
        // Swimming south, the head is in the south.
        let out = Blow { posture: 1.0, from: v(0.0, 3.0, 0.75), dir: v(0.0, -1.0, 0.0), ..Default::default() }.once();
        assert_eq!(out[0] as usize, HEAD);
        // Seen from above a swimmer shows the back, a sleeper the chest.
        let shot = |posture| Blow { kind: 1, damage: 30.0, posture, from: v(0.0, 3.0, 0.2), dir: v(0.0, -1.0, 0.0), ..Default::default() }.once();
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
    fn repeated_blows_get_deeper() {
        let stab = Blow { kind: 2, damage: 3.0, aimed: CHEST as i32, ..Default::default() };
        let first = stab.once();
        let second = stab.on(&first[2..]);
        assert!(organ(&second, 1) - organ(&first, 1) > organ(&first, 1), "an open wound lets more through");
    }

    #[test]
    fn a_blow_beside_the_body_still_lands_and_bad_input_is_refused() {
        let out = Blow { from: v(-0.29, 0.3, 5.0), dir: v(0.0, 0.0, -1.0), ..Default::default() }.once();
        assert!(out[2..].iter().any(|x| *x > 0.0));
        let mut out = [0.0; 64];
        assert_eq!(hit(&[0.0; 8], &mut out), None);
        let mut input = vec![0.0; HEADER];
        input[1] = f32::NAN;
        assert_eq!(hit(&input, &mut out), None);
    }
}
