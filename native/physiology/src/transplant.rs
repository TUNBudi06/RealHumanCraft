//! A limb from someone else: what it is worth, how joining it ends, and how the body then takes it.

use crate::surgery::{Operation, Outcome, NUMBED, SLEEPING};
use crate::tuning::{CALMS, DONOR_FRESH, DONOR_GONE, FED_HEALS, GRAFT_HEALS, REJECTS, RESTED_HEALS};

/// What is wrong with a limb that could be given to someone; wounds from 0 to 1.
#[derive(Default)]
pub struct Limb {
    /// Seconds since it was alive; more for one that lay warm, less for one kept cold.
    pub age: f32,
    pub bone: f32,
    /// The worst cut, hole, burn or bite.
    pub open: f32,
    /// How ragged the end is, as after a blast.
    pub ragged: f32,
    pub infection: f32,
    pub rot: f32,
    pub undead: bool,
}

/// 1 for a fresh and whole one, 0 for one that is no use.
pub fn donor(limb: &Limb) -> f32 {
    let fresh = 1.0 - ((limb.age - DONOR_FRESH) / (DONOR_GONE - DONOR_FRESH)).clamp(0.0, 1.0);
    let sound = |wound: f32, costs: f32| 1.0 - costs * wound.clamp(0.0, 1.0);
    fresh * sound(limb.bone, 0.5) * sound(limb.open, 0.5) * sound(limb.ragged, 0.3) * sound(limb.infection, 0.7) * sound(limb.rot, 0.9)
        * if limb.undead { 0.7 } else { 1.0 }
}

/// What the limb and the tools add to the circumstances of any operation.
pub struct Donor {
    /// From [`donor`].
    pub quality: f32,
    pub sterile_limb: bool,
    pub sterile_tools: bool,
    /// Kitchen blades and string instead of a surgical kit.
    pub makeshift: bool,
    /// Their own limb back.
    pub own: bool,
}

/// `Full` it is back, `Flaw` back but weaker for good, `Infected` back with germs, `Failed` it is lost and the stump
/// bleeds. `roll` as in [`crate::surgery`].
pub fn transplant(o: &Operation, d: &Donor, roll: f32) -> Outcome {
    let bears = match o.patient {
        SLEEPING => 0.2,
        NUMBED => 0.1,
        _ => -0.15,
    };
    let chance = (0.25 + 0.55 * o.quality.clamp(0.0, 1.0) + bears - if o.on_self { 0.15 } else { 0.0 }
        - 0.25 * (1.0 - o.light.clamp(0.0, 1.0))
        + if o.on_table { 0.1 } else { 0.0 }
        - 0.2 * o.pain.clamp(0.0, 1.0)
        - 0.4 * o.blood.clamp(0.0, 1.0)
        - if d.makeshift { 0.2 } else { 0.0 }
        - 0.35 * (1.0 - d.quality.clamp(0.0, 1.0))
        + if d.own { 0.15 } else { 0.0 })
    .clamp(0.02, 0.98);
    let failed = (0.7 - chance).max(0.0);
    let dirt = 0.12 * (1.0 - o.clean.clamp(0.0, 1.0)) + if d.sterile_limb { 0.0 } else { 0.2 } + if d.sterile_tools { 0.0 } else { 0.05 };
    let infected = dirt.min(1.0 - failed);
    let flawed = (1.0 - failed - infected) * 0.7 * (1.0 - chance);
    if roll < failed {
        Outcome::Failed
    } else if roll < failed + infected {
        Outcome::Infected
    } else if roll < failed + infected + flawed {
        Outcome::Flaw
    } else {
        Outcome::Full
    }
}

/// How weak a new limb still is, 1 just sewn on, `seconds` later.
pub fn weak(weak: f32, resting: bool, fed: bool, seconds: f32) -> f32 {
    let pace = if resting { RESTED_HEALS } else { 1.0 } * if fed { FED_HEALS } else { 1.0 };
    (weak - pace * seconds / GRAFT_HEALS).clamp(0.0, 1.0)
}

/// How far the body has turned against a limb, `seconds` later: rising for a foreign one without medicine.
pub fn reject(reject: f32, foreign: bool, medicine: bool, seconds: f32) -> f32 {
    let step = if foreign && !medicine { seconds / REJECTS } else { -seconds / CALMS };
    (reject + step).clamp(0.0, 1.0)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn best() -> (Operation, Donor) {
        let o = Operation { quality: 1.0, patient: SLEEPING, on_self: false, light: 1.0, on_table: true, clean: 1.0, pain: 0.0, blood: 0.0 };
        (o, Donor { quality: 1.0, sterile_limb: true, sterile_tools: true, makeshift: false, own: false })
    }

    #[test]
    fn a_limb_goes_off_and_wounds_spoil_it() {
        let worth = |limb: Limb| donor(&limb);
        assert_eq!(worth(Limb::default()), 1.0);
        assert!(worth(Limb { age: 600.0, ..Limb::default() }) < 1.0);
        assert_eq!(worth(Limb { age: DONOR_GONE, ..Limb::default() }), 0.0);
        for limb in [
            Limb { bone: 1.0, ..Limb::default() },
            Limb { open: 1.0, ..Limb::default() },
            Limb { ragged: 1.0, ..Limb::default() },
            Limb { infection: 1.0, ..Limb::default() },
            Limb { rot: 1.0, ..Limb::default() },
            Limb { undead: true, ..Limb::default() },
        ] {
            assert!(donor(&limb) < 0.95);
        }
    }

    #[test]
    fn every_outcome_of_joining_a_limb() {
        let (o, d) = best();
        assert_eq!(transplant(&o, &d, 0.99), Outcome::Full);
        assert_eq!(transplant(&o, &d, 0.0), Outcome::Flaw);
        let dirty = Donor { sterile_limb: false, ..d };
        assert_eq!(transplant(&o, &dirty, 0.05), Outcome::Infected);
        let bad = Operation { quality: 0.0, patient: 0, light: 0.0, on_table: false, ..o };
        assert_eq!(transplant(&bad, &dirty, 0.1), Outcome::Failed);
        assert_eq!(transplant(&bad, &dirty, 0.999), Outcome::Full);
    }

    #[test]
    fn every_help_counts() {
        let count = |o: &Operation, d: &Donor| (0..1000).filter(|i| transplant(o, d, *i as f32 / 1000.0) == Outcome::Full).count();
        let start = || {
            let (mut o, mut d) = best();
            (o.quality, o.patient, o.pain) = (0.6, NUMBED, 0.0);
            d.quality = 0.8;
            (o, d)
        };
        let base = {
            let (o, d) = start();
            count(&o, &d)
        };
        let without: [fn(&mut Operation, &mut Donor); 12] = [
            |o, _| o.quality = 0.3,
            |o, _| o.patient = 0,
            |o, _| o.on_self = true,
            |o, _| o.light = 0.3,
            |o, _| o.on_table = false,
            |o, _| o.clean = 0.0,
            |o, _| o.pain = 0.6,
            |o, _| o.blood = 0.4,
            |_, d| d.quality = 0.2,
            |_, d| d.sterile_limb = false,
            |_, d| d.sterile_tools = false,
            |_, d| d.makeshift = true,
        ];
        for (i, lose) in without.iter().enumerate() {
            let (mut o, mut d) = start();
            lose(&mut o, &mut d);
            assert!(count(&o, &d) < base, "help {i} does not count");
        }
        let (o, mut d) = start();
        d.own = true;
        assert!(count(&o, &d) > base);
    }

    #[test]
    fn a_foreign_limb_is_rejected_without_medicine_and_weakness_passes() {
        let mut r = 0.0;
        for _ in 0..100 {
            r = reject(r, true, false, 10.0);
        }
        assert!(r > 0.4, "{r}");
        assert!(reject(r, true, true, 100.0) < r);
        assert_eq!(reject(0.0, false, false, 1000.0), 0.0);
        let plain = weak(1.0, false, false, 600.0);
        assert!(plain < 1.0 && weak(1.0, true, false, 600.0) < plain && weak(1.0, false, true, 600.0) < plain);
        assert_eq!(weak(1.0, false, false, GRAFT_HEALS), 0.0);
    }
}
