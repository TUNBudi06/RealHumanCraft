//! Taking parts off: where a body comes apart, and which blows do it.

use rhc_core::math::V3;
use rhc_core::wound::*;

use crate::blade::joint;
use crate::hit::Body;
use crate::kinds::*;

/// How a region comes off; the numbers are those of `comes` in Anatomy.java.
#[derive(Clone, Copy, PartialEq, Debug)]
pub(crate) enum Comes {
    Never,
    Limb,
    /// The end of a limb that has fingers or toes.
    Hand,
    Neck,
    Waist,
    /// Has ears, and comes off at the neck.
    Head,
}

impl Comes {
    pub(crate) fn read(number: f32) -> Comes {
        use Comes::*;
        [Never, Limb, Hand, Neck, Waist, Head].get(number as usize).copied().unwrap_or(Never)
    }
}

/// Where a region comes off: down to which share from its top a blow belongs to that place, and how much of it stays.
type Place = (f32, f32);
/// Shoulder and the middle of the upper arm; below that it is the elbow, which belongs to the next region. Legs alike.
const UPPER: [Place; 2] = [(0.35, 0.17), (0.8, 0.6)];
/// Elbow, forearm and wrist.
const LOWER: [Place; 3] = [(0.25, 0.0), (0.6, 0.42), (1.0, 0.75)];
/// A limb that is a single region.
const WHOLE: [Place; 3] = [(0.3, 0.1), (0.7, 0.45), (1.0, 0.8)];
/// Neck and waist in their middle; and every limb when few places are wanted.
const MIDDLE: f32 = 0.5;

/// Share from the bottom of a hand or foot that is fingers or toes, and the most of them that go at once.
const DIGITS_FROM: f32 = 0.27;
pub(crate) const FIVE: f32 = 31.0;
/// Shares across and up a head between which its ears are.
const EAR_OUT: f32 = 0.1;
const EAR_HIGH: std::ops::Range<f32> = 0.25..0.7;
/// Under this share of a head a blade finds the neck.
const JAW: f32 = 0.2;
/// Muscle and bone of a grown thigh; thicker limbs take more, thinner ones less.
const THICK: f32 = 11.0;
/// How much easier a blade parts a joint than the middle of a bone.
const AT_JOINT: f32 = 2.0;
/// Bone (or, without bone, muscle) cut this far through, a smaller blow finishes it; the share of a whole cut it then needs.
const CUT_THROUGH: f32 = 0.85;
const FINISHES: f32 = 0.35;

impl Body<'_> {
    /// Everything that goes when `r` does, itself first.
    fn beyond(&self, r: usize) -> Vec<usize> {
        let all = 0..self.regions.len();
        match self.regions[r].comes {
            Comes::Never => vec![],
            Comes::Neck => std::iter::once(r).chain(all.filter(|&i| self.regions[i].comes == Comes::Head)).collect(),
            Comes::Waist => std::iter::once(r).chain(all.filter(|&i| self.regions[i].leg)).collect(),
            Comes::Head => all.filter(|&i| self.regions[i].comes == Comes::Neck).flat_map(|n| self.beyond(n)).collect(),
            Comes::Limb | Comes::Hand => std::iter::successors(Some(r), |&i| self.regions[i].beyond).collect(),
        }
    }

    /// Takes a part off, with everything further out. The end that stays bleeds. What a bite would be tells how badly it
    /// is torn, and `at` how much of the region stays.
    pub(crate) fn sever(&mut self, r: usize, rough: f32, at: f32) {
        let gone: Vec<usize> = self.beyond(r).into_iter().filter(|&i| !self.lost(i)).collect();
        let Some(&first) = gone.first() else { return };
        let dry = self.regions[r].dry();
        for i in gone {
            let own = &mut self.state[i * CHANNELS..][..CHANNELS];
            own.fill(0.0);
            own[LOST] = 1.0;
            own[BITE] = rough;
            own[BLEED] = f32::from(i == first && !dry);
            own[AT] = if i == first { at } else { 0.0 };
            for (k, _) in self.organs.iter().enumerate().filter(|(_, o)| o.region == i) {
                self.state[self.regions.len() * CHANNELS + k] = 0.0;
            }
        }
    }

    /// The nearest place where a limb comes off, for a blow at a share from the top of a region.
    pub(crate) fn place(&self, r: usize, from_top: f32) -> (usize, f32) {
        let of = |places: &[Place]| places.iter().find(|p| from_top <= p.0).map(|p| p.1);
        let own = &self.regions[r];
        if !matches!(own.comes, Comes::Limb | Comes::Hand) || !self.all_places {
            return (r, MIDDLE);
        }
        if let Some(next) = own.beyond {
            return of(&UPPER).map_or((next, 0.0), |at| (r, at));
        }
        let lower = self.regions.iter().any(|other| other.beyond == Some(r));
        (r, of(if lower { &LOWER } else { &WHOLE }).unwrap_or(MIDDLE))
    }

    /// What a blow takes off after it has done its damage.
    pub(crate) fn take_off(&mut self, kind: usize, r: usize, spot: V3, energy: f32, was_broken: bool) {
        let comes = self.regions[r].comes;
        let own: [f32; CHANNELS] = self.state[r * CHANNELS..][..CHANNELS].try_into().expect("one region");
        let original = r;
        let (r, at) = self.place(r, 1.0 - spot.y);
        let limb = matches!(comes, Comes::Limb | Comes::Hand);
        // Nothing but the joint holds a bare bone, so once broken the next blow takes it off.
        if self.state[r * CHANNELS + HANG] > 0.0 && energy >= TEARS_OFF {
            return self.sever(r, 1.0, self.state[r * CHANNELS + AT]);
        }
        if limb && self.regions[r].dry() && was_broken && energy >= KNOCKS_OFF {
            return self.sever(r, BROKEN_OFF, at);
        }
        let sharp = kind == CUT;
        if (sharp || kind == BITES) && energy >= DIGITS_OFF && self.small_parts(comes, r, spot, energy) {
            return;
        }
        if sharp && self.blade.known() && self.parts(original, 1.0 - spot.y, &own, energy) {
            return self.sever(r, CLEAN, at);
        }
        if comes == Comes::Head {
            if sharp && spot.y < JAW && energy >= BEHEADS {
                self.sever(r, CLEAN, MIDDLE);
            }
            return;
        }
        let needs = match comes {
            Comes::Limb | Comes::Hand => CUTS_OFF,
            Comes::Neck => BEHEADS,
            Comes::Waist => HALVES,
            _ => return,
        };
        if sharp && energy >= needs && (own[BONE] >= 0.5 || self.regions[r].layers[2] == 0.0) {
            self.sever(r, CLEAN, at);
        } else if limb && own[BONE] >= 1.0 && own[MUSCLE] >= HANGS_FROM && energy >= if sharp { needs * 0.5 } else { needs } {
            // Skin and a few sinews still hold it.
            let own = &mut self.state[r * CHANNELS..][..CHANNELS];
            (own[HANG], own[AT], own[BLEED]) = (1.0, at.max(0.05), own[BLEED].max(0.8));
        }
    }

    /// Whether a known blade takes a limb or the neck off here: in one stroke when it lands on a joint with enough behind
    /// it, or once earlier strokes have cut most of the way through. A keen, heavy, square edge needs less; a thick
    /// limb needs more. `own` is the region after this blow.
    fn parts(&self, r: usize, from_top: f32, own: &[f32; CHANNELS], energy: f32) -> bool {
        let region = &self.regions[r];
        let lower = self.regions.iter().any(|other| other.beyond == Some(r));
        let (joints, needs): (&[f32], f32) = match region.comes {
            Comes::Limb | Comes::Hand if region.beyond.is_some() => (&[0.0, 1.0], CUTS_OFF),
            Comes::Limb | Comes::Hand if lower => (&[0.0, 0.8], CUTS_OFF),
            Comes::Limb | Comes::Hand => (&[0.0, 0.5, 0.85], CUTS_OFF),
            Comes::Neck => (&[0.5], BEHEADS),
            _ => return false,
        };
        let thick = ((region.layers[1] + region.layers[2]) / THICK).clamp(0.4, 2.5);
        let cuts = energy * self.blade.bite(self.deep) * (1.0 + AT_JOINT * joint(from_top, joints)) / thick;
        let through = if region.layers[2] > 0.0 { own[BONE].min(own[MUSCLE]) } else { own[MUSCLE] };
        cuts >= needs || through >= CUT_THROUGH && cuts >= needs * FINISHES
    }

    /// Fingers, toes and ears. False if the blow was somewhere else.
    fn small_parts(&mut self, comes: Comes, r: usize, spot: V3, energy: f32) -> bool {
        let bits = match comes {
            Comes::Hand if spot.y < DIGITS_FROM => {
                let middle = (spot.z.clamp(0.0, 0.99) * 5.0) as i32;
                // From the middle outwards, one more for every few points.
                (0..=(energy / DIGITS_OFF) as i32 - 1)
                    .map(|n| middle + if n % 2 == 0 { n / 2 } else { -(n + 1) / 2 })
                    .filter(|f| (0..5).contains(f))
                    .fold(0, |bits, f| bits | 1 << f)
            }
            Comes::Head if EAR_HIGH.contains(&spot.y) && spot.x < EAR_OUT => 2,
            Comes::Head if EAR_HIGH.contains(&spot.y) && spot.x > 1.0 - EAR_OUT => 1,
            _ => return false,
        };
        self.take_small(r, bits)
    }

    /// Takes off the small parts whose bits are set. False if there were none.
    pub(crate) fn take_small(&mut self, r: usize, bits: u32) -> bool {
        let dry = self.regions[r].dry();
        let own = &mut self.state[r * CHANNELS..][..CHANNELS];
        let before = (own[DIGITS] * FIVE).round() as u32;
        let new = (bits & !before).count_ones() as f32;
        own[DIGITS] = (before | bits) as f32 / FIVE;
        own[BLEED] = (own[BLEED] + if dry { 0.0 } else { 0.2 * new }).min(1.0);
        new > 0.0
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::hit::{hit, RESULT};

    /// Neck with a head on it, waist, a thigh with a shin.
    #[rustfmt::skip]
    const REGIONS: [[f32; 13]; 5] = [
        [-0.4, 0.8, -0.4, 0.4, 1.0, 0.4,   1.5, 1.0, 7.0, 0.0, -1.0, -1.0, 5.0],
        [-0.2, 0.75, -0.2, 0.2, 0.8, 0.2,  1.5, 3.0, 5.0, 0.0, -1.0, -1.0, 3.0],
        [-0.4, 0.4, -0.2, 0.4, 0.75, 0.2,  2.0, 6.0, 0.0, 0.0, 0.0, -1.0, 4.0],
        [0.0, 0.2, -0.2, 0.4, 0.4, 0.2,    2.5, 5.0, 6.0, 0.6, 4.0, 4.0, 1.0],
        [0.0, 0.0, -0.2, 0.4, 0.2, 0.2,    2.0, 5.0, 6.0, 1.0, 4.0, -1.0, 2.0],
    ];
    const HEAD: usize = 0;
    const NECK: usize = 1;
    const WAIST: usize = 2;
    const THIGH: usize = 3;
    const SHIN: usize = 4;

    /// A blow from the front at a height, or on a region wherever it is.
    fn blow(kind: usize, damage: f32, aimed: i32, high: f32, state: &[f32]) -> Vec<f32> {
        with(kind, damage, aimed, high, state, [0.0, 0.0, 0.0, 0.0, -1.0])
    }

    /// The same with a known blade: kind, material and wear, then the place that kills and its organ.
    fn with(kind: usize, damage: f32, aimed: i32, high: f32, state: &[f32], blade: [f32; 5]) -> Vec<f32> {
        let from = if aimed < 0 { [0.12, high, 5.0] } else { [f32::NAN, 0.0, 0.0] };
        let mut input = vec![kind as f32, damage, 0.0, 0.0, 0.6, 1.8, 7.0, aimed as f32];
        input.extend(from);
        input.extend([0.0, 0.0, if aimed < 0 { -1.0 } else { 0.0 }, 5.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0]);
        input.extend(blade);
        input.extend(REGIONS.concat());
        input.extend([0.0; 25]);
        input.extend(state);
        let mut out = vec![0.0; RESULT + state.len()];
        hit(&input, &mut out).unwrap();
        out.split_off(RESULT)
    }

    fn of(state: &[f32], r: usize, channel: usize) -> f32 {
        state[r * CHANNELS + channel]
    }

    const WHOLE_BODY: [f32; 5 * CHANNELS] = [0.0; 5 * CHANNELS];

    #[test]
    fn a_part_takes_along_what_hangs_on_it() {
        let gone = |r: usize| {
            let state = blow(SEVER, MIDDLE, r as i32, 0.0, &WHOLE_BODY);
            (0..5).filter(|&i| of(&state, i, LOST) > 0.0).collect::<Vec<_>>()
        };
        assert_eq!(gone(HEAD), [HEAD, NECK]);
        assert_eq!(gone(NECK), [HEAD, NECK]);
        assert_eq!(gone(WAIST), [WAIST, THIGH, SHIN]);
        assert_eq!(gone(THIGH), [THIGH, SHIN]);
        assert_eq!(gone(SHIN), [SHIN]);
    }

    #[test]
    fn it_comes_off_where_the_blade_lands() {
        // From just under the hip down to just above the ankle.
        let place = |high: f32| {
            let state = blow(CUT, 30.0, -1, high, &WHOLE_BODY);
            let r = (0..5).find(|&i| of(&state, i, LOST) > 0.0).unwrap();
            (r, of(&state, r, AT))
        };
        assert_eq!(place(0.7), (THIGH, 0.17));
        assert_eq!(place(0.52), (THIGH, 0.6));
        assert_eq!(place(0.38), (SHIN, 0.0));
        assert_eq!(place(0.33), (SHIN, 0.0));
        assert_eq!(place(0.2), (SHIN, 0.42));
        assert_eq!(place(0.11), (SHIN, 0.75));
    }

    #[test]
    fn toes_go_one_by_one() {
        let first = blow(CUT, 4.0, -1, 0.04, &WHOLE_BODY);
        let toes = |s: &[f32]| ((of(s, SHIN, DIGITS) * FIVE).round() as u32).count_ones();
        assert_eq!((toes(&first), of(&first, SHIN, LOST)), (1, 0.0));
        assert!(toes(&blow(CUT, 11.0, -1, 0.04, &WHOLE_BODY)) >= 2);
        assert!(of(&first, SHIN, BLEED) > 0.1);
    }

    #[test]
    fn a_smaller_blow_leaves_it_hanging_until_the_next() {
        let mut state = WHOLE_BODY.to_vec();
        (state[SHIN * CHANNELS + BONE], state[SHIN * CHANNELS + MUSCLE]) = (1.0, 0.8);
        let hangs = blow(CUT, 8.0, -1, 0.2, &state);
        assert_eq!((of(&hangs, SHIN, HANG), of(&hangs, SHIN, LOST), of(&hangs, SHIN, AT)), (1.0, 0.0, 0.42));
        let off = blow(0, 3.0, -1, 0.3, &hangs);
        assert_eq!((of(&off, SHIN, LOST), of(&off, SHIN, BITE), of(&off, SHIN, AT)), (1.0, 1.0, 0.42));
    }

    #[test]
    fn a_knife_on_the_knee_takes_the_shin_off_in_one_stroke_but_not_in_the_middle() {
        let knife = [1.0, 3.0, 0.0, 0.0, -1.0];
        let shin = |s: &[f32]| of(s, SHIN, LOST) > 0.0 && of(s, THIGH, LOST) == 0.0;
        // The knee, the top of the shin, is 0.36 blocks up, the hip 0.72.
        assert!(shin(&with(CUT, 10.0, -1, 0.355, &WHOLE_BODY, knife)), "on the knee");
        assert!(!shin(&with(CUT, 10.0, -1, 0.18, &WHOLE_BODY, knife)), "through the middle of the bone in one stroke");
        assert!(of(&with(CUT, 10.0, -1, 0.715, &WHOLE_BODY, knife), THIGH, LOST) > 0.0, "on the hip");
        assert!(!shin(&blow(CUT, 10.0, -1, 0.355, &WHOLE_BODY)), "a blade nobody knows goes on as before");
        assert!(!shin(&with(CUT, 3.0, -1, 0.355, &WHOLE_BODY, knife)), "too little behind it");
        // A worn wooden one needs more than a new netherite one.
        let wood = [2.0, 1.0, 1.0, 0.0, -1.0];
        let netherite = [2.0, 6.0, 0.0, 0.0, -1.0];
        assert!(!shin(&with(CUT, 7.0, -1, 0.355, &WHOLE_BODY, wood)) && shin(&with(CUT, 7.0, -1, 0.355, &WHOLE_BODY, netherite)));
    }

    #[test]
    fn stroke_after_stroke_a_limb_comes_off_in_the_end() {
        // An iron sword through the middle of the thigh: never at once, but cut after cut.
        let sword = [2.0, 3.0, 0.0, 0.0, -1.0];
        assert_eq!(of(&with(CUT, 8.0, -1, 0.54, &WHOLE_BODY, sword), THIGH, LOST), 0.0);
        let mut state = WHOLE_BODY.to_vec();
        let mut strokes = 0;
        while of(&state, THIGH, LOST) == 0.0 && strokes < 40 {
            state = with(CUT, 8.0, -1, 0.54, &state, sword);
            strokes += 1;
        }
        assert!((2..40).contains(&strokes), "{strokes}");
        assert!(of(&state, THIGH, BLEED) > 0.0);
    }

    #[test]
    fn heads_need_more_than_arms_and_waists_most() {
        let neck = |damage| of(&blow(CUT, damage, NECK as i32, 0.0, &WHOLE_BODY), HEAD, LOST);
        assert_eq!((neck(CUTS_OFF), neck(30.0)), (0.0, 1.0));
        let waist = |damage| of(&blow(CUT, damage, WAIST as i32, 0.0, &WHOLE_BODY), THIGH, LOST);
        assert_eq!((waist(BEHEADS), waist(HALVES + 1.0)), (0.0, 1.0));
    }
}
