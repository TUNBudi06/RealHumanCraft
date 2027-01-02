//! What wounds do over time: bleeding, breathing, pain, fainting, dying and healing.
//! `body` holds the order of one step, and every other file one thing a body does in it.

mod blood;
mod body;
mod death;
mod habit;
mod infection;
mod mind;
mod needs;
mod organ;
mod oxygen;
mod poison;
mod surgery;
mod transplant;
mod tuning;
mod vitals;
mod wounds;

pub use surgery::{dose, surgery, Operation, Outcome, AWAKE, NUMBED, SLEEPING};
pub use transplant::{donor, reject, transplant, weak, Donor, Limb};
pub use tuning::{FINGER, SLIPS_FROM, SLIPS_MOST, SLIPS_PER};

use body::{Body, Now};
use rhc_core::wound::CHANNELS;
use rhc_pace::crew;
use tuning::STEP;
use vitals::*;

/// Floats in front of each body; must match Vitals.java.
const HEADER: usize = 20;
/// Floats behind the state of each body in the output.
const RESULT: usize = 3;
/// Bodies from which handing the work out costs less than doing it alone.
const SHARED_FROM: usize = 64;

/// One body's head, roles, inner, loads and own state in the output.
type Job<'a> = (&'a [f32], &'a [f32], &'a [f32], &'a [f32], &'a mut [f32]);

/// Input: per body: length of this record, seconds, kind (see `Now`), effort,
/// rest, pressing, healing speed, healed and harmed by others (shares of all health), no air,
/// protein, carbs, vitamins and water taken in, regions, organs, seconds the zombie infection
/// takes, danger, hard work, company; then per organ its role and region; per region the next one towards the torso or -1; per region its share of the weight; then the wounds, the organs' damage, their lasting damage and the vitals.
/// Output: per body the same values again, then the condition from 0 to 1, the cause of death and how much slower it walks.
pub fn tick(input: &[f32], output: &mut [f32]) -> Option<usize> {
    let mut jobs: Vec<Job> = vec![];
    let (mut rest, mut room, mut written) = (input, output, 0);
    while !rest.is_empty() {
        let length = rest[0] as usize;
        let (record, more) = rest.split_at_checked(length)?;
        let (head, data) = record.split_at_checked(HEADER)?;
        let (regions, organs) = (head[14] as usize, head[15] as usize);
        let (roles, more_data) = data.split_at_checked(organs.checked_mul(2)?)?;
        let (inner, old) = more_data.split_at_checked(regions)?;
        let (loads, old) = old.split_at_checked(regions)?;
        let size = regions * CHANNELS + organs * 2 + VITALS;
        if old.len() != size
            || roles.chunks_exact(2).any(|r| r[1] as usize >= regions)
            || !head[1..14].iter().all(|f| f.is_finite())
            || head[16].is_nan()
            || head[16] <= 0.0
            || !head[17..].iter().all(|f| f.is_finite())
        {
            return None;
        }
        let (own, left) = std::mem::take(&mut room).split_at_mut_checked(size + RESULT)?;
        own[..size].copy_from_slice(old);
        jobs.push((head, roles, inner, loads, own));
        (rest, room) = (more, left);
        written += size + RESULT;
    }
    crew::together(&mut jobs, SHARED_FROM, live);
    Some(written)
}

/// Lets time pass for one body.
fn live((head, roles, inner, loads, own): &mut Job) {
    let (regions, organs) = (head[14] as usize, head[15] as usize);
    let (state, result) = own.split_at_mut(own.len() - RESULT);
    let (wounds, more) = state.split_at_mut(regions * CHANNELS);
    let (damage, more) = more.split_at_mut(organs);
    let (lasting, v) = more.split_at_mut(organs);
    let mut body = Body {
        now: Now {
            kind: head[2] as u32,
            effort: head[3],
            rest: head[4] as u32,
            pressing: head[5] > 0.0,
            speed: head[6].max(0.0),
            no_air: head[9].clamp(0.0, 1.0),
            rotting: head[16],
            danger: head[17] > 0.0,
            works: head[18] > 0.0,
                company: head[19] > 0.0,
        },
        roles,
        inner,
        loads,
        wounds,
        damage,
        lasting,
        v,
    };
    if head[7] > 0.0 {
        body.mend(head[7]);
    }
    // Harm without a wound, to the whole body.
    body.v[TRAUMA] = (body.v[TRAUMA] + head[8].max(0.0)).min(1.0);
    for (need, eaten) in [PROTEIN, CARBS, VITAMINS, WATER].into_iter().zip(&head[10..14]) {
        body.v[need] = (body.v[need] - eaten.max(0.0)).max(0.0);
    }
    let steps = (head[1] / STEP).round().clamp(0.0, 100_000.0) as u32;
    for _ in 0..steps {
        body.step();
        if body.death() > 0 {
            break;
        }
    }
    body.v[HURT] = 1.0 - body.condition();
    result.copy_from_slice(&[body.condition(), body.death() as f32, body.limp()]);
}

/// Wounded people, to find out how fast this computer is: each call lets half a second pass for all of them.
pub fn rehearse(count: usize) -> impl FnMut() {
    const REGIONS: usize = 14;
    const ORGANS: usize = 20;
    let mut record = vec![0.0; HEADER];
    (record[1], record[2], record[6]) = (STEP, 1.0, 1.0);
    (record[14], record[15], record[16]) = (REGIONS as f32, ORGANS as f32, 2400.0);
    (0..ORGANS).for_each(|i| record.extend([(1 + i % 10) as f32, (i % REGIONS) as f32]));
    (0..REGIONS).for_each(|i| record.push(i as f32 - 1.0));
    record.extend([1.0 / REGIONS as f32; REGIONS]);
    let size = REGIONS * CHANNELS + ORGANS * 2 + VITALS;
    record.extend((0..size).map(|i| if i % 7 == 0 { 0.2 } else { 0.0 }));
    record[0] = record.len() as f32;
    let input = record.repeat(count);
    let mut output = vec![0.0; count * (size + RESULT)];
    move || {
        std::hint::black_box(tick(&input, &mut output));
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use rhc_core::wound::*;
    use tuning::FAINT_OXYGEN;

    /// Chest, left thigh. Brain, heart, both lungs, eye, liver, thigh artery.
    const ROLES: [f32; 14] = [1.0, 0.0, 6.0, 0.0, 7.0, 0.0, 7.0, 0.0, 2.0, 0.0, 8.0, 0.0, 10.0, 1.0];
    const REGIONS: usize = 2;
    const ORGANS: usize = 7;
    const DAMAGE: usize = REGIONS * CHANNELS;
    const V: usize = DAMAGE + ORGANS * 2;
    const SIZE: usize = V + VITALS;

    #[derive(Clone)]
    struct Person {
        state: Vec<f32>,
        rest: f32,
        pressing: f32,
        danger: f32,
        works: f32,
        company: f32,
        condition: f32,
        death: u32,
    }

    impl Person {
        fn with(values: &[(usize, f32)]) -> Person {
            let mut state = vec![0.0; SIZE];
            values.iter().for_each(|(i, x)| state[*i] = *x);
            Person { state, rest: 0.0, pressing: 0.0, danger: 0.0, works: 0.0, company: 0.0, condition: 1.0, death: 0 }
        }
        fn record(&self, seconds: f32) -> Vec<f32> {
            let mut r = vec![
                0.0,
                seconds,
                1.0,
                0.0,
                self.rest,
                self.pressing,
                1.0,
                0.0,
                0.0,
                0.0,
                0.0,
                0.0,
                0.0,
                0.0,
                REGIONS as f32,
                ORGANS as f32,
                2400.0,
                self.danger,
                self.works,
                self.company,
            ];
            r.extend(ROLES);
            r.extend([-1.0, 0.0]);
            r.extend([0.0, 1.0]);
            r.extend(&self.state);
            r[0] = r.len() as f32;
            r
        }
        fn live(&mut self, seconds: f32) -> &mut Person {
            let mut out = vec![0.0; SIZE + RESULT];
            assert_eq!(tick(&self.record(seconds), &mut out), Some(SIZE + RESULT));
            assert!(out.iter().all(|x| x.is_finite()));
            self.state.copy_from_slice(&out[..SIZE]);
            (self.condition, self.death) = (out[SIZE], out[SIZE + 1] as u32);
            self
        }
        fn run_until_faint(&mut self) -> u32 {
            for s in 0..200 {
                let mut out = vec![0.0; SIZE + RESULT];
                let mut record = self.record(1.0);
                record[3] = 2.0;
                tick(&record, &mut out).unwrap();
                self.state.copy_from_slice(&out[..SIZE]);
                if self.state[V + OUT] > 0.0 {
                    return s;
                }
            }
            200
        }
        /// Seconds until `done`, or 9999.
        fn until(&mut self, done: impl Fn(&Person) -> bool) -> u32 {
            for s in 0..9999 {
                if done(self) {
                    return s;
                }
                self.live(1.0);
            }
            9999
        }
    }

    const ARTERY: usize = DAMAGE + 6;
    const HEART: usize = DAMAGE + 1;
    const LIVER: usize = DAMAGE + 5;
    const EYE: usize = DAMAGE + 4;

    #[test]
    fn a_numb_place_hurts_less_until_it_wears_off() {
        let cut = [(CUT_SKIN, 0.6), (MUSCLE, 0.5), (BONE, 1.0)];
        let mut bare = Person::with(&cut);
        bare.live(20.0);
        let mut numbed = Person::with(&[cut[0], cut[1], cut[2], (NUMBNESS, 1.0)]);
        numbed.live(20.0);
        assert!(numbed.state[V + PAIN] < 0.3 * bare.state[V + PAIN], "{} {}", numbed.state[V + PAIN], bare.state[V + PAIN]);
        numbed.live(130.0);
        assert!((0.3..0.55).contains(&numbed.state[NUMBNESS]));
        numbed.live(200.0);
        assert!(numbed.state[NUMBNESS] == 0.0);
    }

    #[test]
    fn a_dose_follows_weight_and_blood() {
        assert!((dose(1.0, 70.0, 0.0) - 1.0).abs() < 0.01);
        assert!(dose(1.0, 12.0, 0.0) > 1.5 && dose(1.0, 120.0, 0.0) < 0.9);
        assert!(dose(1.0, 70.0, 0.3) > 1.3);
    }

    #[test]
    fn a_dose_puts_to_sleep_for_a_few_minutes_and_one_wakes_unsteady() {
        let mut p = Person::with(&[(V + INHALED, dose(1.0, 70.0, 0.0)), (CUT_SKIN, 0.6)]);
        p.live(1.0);
        assert!(p.state[V + OUT] == 0.0, "at once");
        let falls = 1 + p.until(|p| p.state[V + OUT] > 0.0);
        let mut awake = 0;
        for _ in 0..300 {
            p.live(1.0);
            if p.state[V + OUT] == 0.0 {
                break;
            }
            assert!(p.state[V + OXYGEN] < 0.05 && p.state[V + PAIN] < 0.3);
            awake += 1;
        }
        println!("anaesthesia: asleep after {falls} s for {awake} s");
        assert!((2..10).contains(&falls) && (180..260).contains(&awake) && p.state[V + PAIN] < 0.2);
        p.live(20.0);
        assert!(p.state[V + WEAK] > 0.3, "{}", p.state[V + WEAK]);
        p.live(90.0);
        assert!(p.state[V + WEAK] < 0.05 && p.state[V + ANAESTHESIA] == 0.0 && p.death == 0);
    }

    #[test]
    fn a_reversal_wakes_the_sleeper_soon_and_too_much_with_a_jolt() {
        let asleep = || {
            let mut p = Person::with(&[(V + INHALED, dose(1.0, 70.0, 0.0)), (CUT_SKIN, 0.6)]);
            p.until(|p| p.state[V + OUT] > 0.0);
            p.live(20.0);
            p
        };
        let mut left = asleep();
        let slept = left.until(|p| p.state[V + OUT] == 0.0);
        let mut woken = asleep();
        woken.state[V + REVERSAL] = 1.0;
        let soon = woken.until(|p| p.state[V + OUT] == 0.0);
        assert!(soon * 3 < slept && woken.state[V + ADRENALINE] < 0.3, "{soon} s against {slept} s");
        let mut jolted = asleep();
        jolted.state[V + REVERSAL] = 1.8;
        jolted.until(|p| p.state[V + OUT] == 0.0);
        assert!(jolted.state[V + ADRENALINE] > 0.3, "{}", jolted.state[V + ADRENALINE]);
    }

    #[test]
    fn a_reversal_brings_back_the_breath_of_one_who_had_too_much() {
        let deep = || Person::with(&[(V + INHALED, dose(1.67, 12.0, 0.0))]);
        let mut helped = deep();
        helped.live(20.0);
        // A dose every half minute, as long as the breath is slow.
        for _ in 0..8 {
            helped.state[V + REVERSAL] = 1.0;
            helped.live(30.0);
        }
        helped.live(120.0);
        assert!(helped.death == 0 && helped.state[V + ANAESTHESIA] < 0.5, "died {}, anaesthesia {}", helped.death, helped.state[V + ANAESTHESIA]);
    }

    #[test]
    fn a_reversal_ends_a_local_anaesthetic_and_antibiotic_clears_germs() {
        let mut numbed = Person::with(&[(NUMBNESS, 1.0), (V + REVERSAL, 1.0)]);
        numbed.live(30.0);
        let mut plain = Person::with(&[(NUMBNESS, 1.0)]);
        plain.live(30.0);
        assert!(numbed.state[NUMBNESS] < 0.5 && plain.state[NUMBNESS] > 0.85, "{} {}", numbed.state[NUMBNESS], plain.state[NUMBNESS]);
        let germs = |antibiotic: f32| {
            let mut p = Person::with(&[(CUT_SKIN, 0.5), (INFECTION, 0.3), (V + ANTIBIOTIC, antibiotic)]);
            p.live(120.0);
            p.state[INFECTION]
        };
        assert!(germs(1.0) < 0.5 * germs(0.0), "{} {}", germs(1.0), germs(0.0));
    }

    #[test]
    fn too_much_stops_the_breath() {
        let mut deep = Person::with(&[(V + INHALED, dose(1.67, 70.0, 0.0))]);
        deep.live(40.0);
        assert!((0.15..0.6).contains(&deep.state[V + OXYGEN]) && deep.death == 0, "{}", deep.state[V + OXYGEN]);
        let mut small = Person::with(&[(V + INHALED, dose(1.67, 12.0, 0.0))]);
        small.live(400.0);
        assert!(small.death > 0);
    }

    #[test]
    fn an_operation_can_end_four_ways() {
        let good = Operation { quality: 1.0, patient: SLEEPING, on_self: false, light: 1.0, on_table: false, clean: 1.0, pain: 0.0, blood: 0.0 };
        assert_eq!(surgery(&good, 0.5), Outcome::Full);
        assert_eq!(surgery(&good, 0.0), Outcome::Flaw);
        let dirty = Operation { clean: 0.0, ..good };
        assert_eq!(surgery(&dirty, 0.05), Outcome::Infected);
        let bad = Operation { quality: 0.0, patient: AWAKE, on_self: true, light: 0.0, on_table: false, clean: 0.0, pain: 1.0, blood: 0.4 };
        assert_eq!(surgery(&bad, 0.1), Outcome::Failed);
        assert_eq!(surgery(&bad, 0.999), Outcome::Full);
        // Every help counts.
        let full = |o: &Operation| (0..1000).filter(|i| surgery(o, *i as f32 / 1000.0) == Outcome::Full).count();
        let base = Operation { quality: 0.6, patient: AWAKE, on_self: false, light: 1.0, on_table: false, clean: 0.0, pain: 0.3, blood: 0.0 };
        for better in [
            Operation { patient: NUMBED, ..base },
            Operation { patient: SLEEPING, ..base },
            Operation { on_table: true, ..base },
            Operation { clean: 1.0, ..base },
            Operation { pain: 0.0, ..base },
        ] {
            assert!(full(&better) > full(&base));
        }
        for worse in [Operation { on_self: true, ..base }, Operation { light: 0.0, ..base }, Operation { blood: 0.3, ..base }] {
            assert!(full(&worse) < full(&base));
        }
    }

    #[test]
    fn one_sting_is_harmless_and_a_swarm_is_not() {
        let sting = |n: f32| Person::with(&[(V + VENOM, 0.045 * n), (V + STINGER, 0.045 * n)]);
        let mut one = sting(1.0);
        one.live(20.0);
        assert!(one.state[V + VENOM] > 0.03 && one.state[V + OXYGEN] < 0.01);
        one.live(280.0);
        assert!(one.state[V + STINGER] == 0.0 && one.state[V + OXYGEN] < 0.01 && one.death == 0);
        let mut swarm = sting(12.0);
        swarm.live(90.0);
        assert!(swarm.state[V + OXYGEN] > 0.4, "{}", swarm.state[V + OXYGEN]);
    }

    #[test]
    fn a_full_allergy_kills_in_minutes_and_adrenaline_stops_it() {
        let mut full = Person::with(&[(V + ALLERGY, 1.0)]);
        let faint = full.until(|p| p.state[V + OUT] > 0.0);
        let dead = faint + full.until(|p| p.death > 0);
        println!("allergy: faint after {faint} s, dead after {dead} s");
        assert!((60..150).contains(&faint) && (120..420).contains(&dead));
        let mut treated = Person::with(&[(V + ALLERGY, 1.0)]);
        treated.live(60.0);
        treated.state[V + ADRENALINE] = 1.0;
        treated.live(120.0);
        assert!(treated.state[V + ANAPHYLAXIS] == 0.0 && treated.state[V + OXYGEN] < 0.05 && treated.death == 0);
        let mut mild = Person::with(&[(V + ALLERGY, 0.5)]);
        mild.live(90.0);
        assert!(mild.state[V + OXYGEN] > 0.15 && mild.state[V + OUT] == 0.0);
        mild.live(600.0);
        assert!(mild.state[V + ANAPHYLAXIS] == 0.0 && mild.death == 0);
    }

    #[test]
    fn a_torn_artery_kills_slowly_and_faints_first() {
        let mut p = Person::with(&[(ARTERY, 1.0)]);
        let faint = p.until(|p| p.state[V + OUT] > 0.0);
        let dead = p.until(|p| p.death == 1) + faint;
        println!("artery: faint after {faint} s, dead after {dead} s");
        assert!((40..90).contains(&faint) && (faint + 10..150).contains(&dead));
        let mut pressed = Person { pressing: 1.0, ..Person::with(&[(ARTERY, 1.0)]) };
        assert!(pressed.until(|p| p.death == 1) > dead * 3 / 2);
    }

    #[test]
    fn small_wounds_close_and_big_ones_need_pressing() {
        let mut small = Person::with(&[(BLEED, 0.5), (1, 0.6)]);
        let closed = small.until(|p| p.state[BLEED] == 0.0);
        assert!(closed < 120 && small.state[V + BLOOD] < 0.05, "{closed}");
        let healed = small.until(|p| p.state.iter().take(V).all(|x| *x == 0.0));
        println!("small cut: closed after {closed} s, healed after {healed} s");
        assert!((120..1200).contains(&healed));

        let big = Person::with(&[(BLEED, 1.0), (1, 1.0)]);
        assert!((240..1200).contains(&big.clone().until(|p| p.death == 1)));
        let mut pressed = Person { pressing: 1.0, ..big };
        pressed.live(1200.0);
        assert!(pressed.death == 0 && pressed.state[BLEED] == 0.0);
    }

    #[test]
    fn the_heart_kills_fast_and_the_liver_slowly() {
        let heart = Person::with(&[(HEART, 1.0)]).until(|p| p.death == 2);
        assert!((5..60).contains(&heart), "{heart}");
        let mut lungs = Person::with(&[(DAMAGE + 2, 1.0)]);
        lungs.live(60.0);
        assert!(lungs.death == 0 && lungs.state[V + OXYGEN] > 0.05 && lungs.state[V + OXYGEN] < FAINT_OXYGEN);
        let mut liver = Person::with(&[(LIVER, 0.6)]);
        liver.live(120.0);
        assert!(liver.state[V + BLOOD] > 0.02 && liver.death == 0);
    }

    #[test]
    fn bad_damage_lasts_and_bones_set_crooked() {
        let mut p = Person::with(&[(EYE, 1.0), (HEART, 0.3), (BONE, 1.0)]);
        p.rest = 2.0;
        p.live(2000.0);
        assert_eq!(p.death, 0);
        assert!(p.state[EYE] >= 0.99, "a lost eye stays lost");
        assert!(p.state[HEART] == 0.0 && p.state[BONE] == 0.0, "the rest heals");
        assert!(p.state[CROOKED] >= 0.5);
    }

    #[test]
    fn food_and_sleep_speed_up_healing() {
        let hurt = [(MUSCLE, 0.8), (V + BLOOD, 0.2)];
        let after = |needs: f32, rest: f32| {
            let mut p = Person::with(&hurt);
            (PROTEIN..=WATER).for_each(|n| p.state[V + n] = needs);
            p.rest = rest;
            p.live(100.0);
            (p.state[MUSCLE], p.state[V + BLOOD])
        };
        let (fed, hungry, floor, bed) = (after(0.0, 0.0), after(1.0, 0.0), after(0.0, 1.0), after(0.0, 2.0));
        assert!(hungry.0 > fed.0 && hungry.1 > fed.1);
        assert!(floor.0 < fed.0 && bed.0 < floor.0);
        assert!((0.8 - bed.0) > 4.0 * (0.8 - fed.0));
    }

    const THIGH: usize = CHANNELS;

    #[test]
    fn an_infection_left_alone_goes_into_the_blood_and_takes_the_organs_one_by_one() {
        let mut bad = Person::with(&[(1, 1.0), (INFECTION, 1.0), (V + PROTEIN, 1.0), (V + VITAMINS, 1.0)]);
        let septic = bad.until(|p| p.state[V + SEPSIS] > 0.2);
        assert!(septic > 60 && bad.state[V + FEVER] > 0.5, "sepsis after {septic} s, fever {}", bad.state[V + FEVER]);
        assert!(bad.state[V + WEAK] >= 0.1, "not weak: {}", bad.state[V + WEAK]);
        // Antibiotics push it back.
        let mut treated = Person::with(&[(1, 1.0), (INFECTION, 1.0)]);
        treated.state[V + SEPSIS] = 0.5;
        treated.state[V + ANTIBIOTIC] = 1.0;
        treated.live(60.0);
        assert!(treated.state[V + SEPSIS] < 0.45, "antibiotics do nothing: {}", treated.state[V + SEPSIS]);
    }

    #[test]
    fn dirty_wounds_fester_unless_they_heal() {
        let mut bad = Person::with(&[(1, 1.0), (INFECTION, 0.1), (V + PROTEIN, 1.0), (V + VITAMINS, 1.0)]);
        let ill = bad.until(|p| p.state[V + FEVER] > 0.5);
        let dead = ill + bad.until(|p| p.death > 0);
        println!("infection: fever after {ill} s, dead after {dead} s");
        assert!((120..1800).contains(&ill) && bad.death == 4 && dead > ill + 300);
        let mut small = Person::with(&[(1, 0.4), (INFECTION, 0.05)]);
        small.rest = 2.0;
        small.live(900.0);
        assert!(small.state[INFECTION] == 0.0 && small.state[1] == 0.0 && small.condition > 0.99);
        // Nothing heals around an arrow.
        let mut stuck = Person::with(&[(2, 0.5), (STUCK, 1.0)]);
        stuck.live(300.0);
        assert!(stuck.state[2] == 0.5 && stuck.state[V + PAIN] > 0.2);
    }

    #[test]
    fn the_zombie_infection_climbs_to_the_torso_and_kills() {
        let bitten = Person::with(&[(THIGH + ROT, 0.01), (V + ZOMBIE, 0.01), (V + BITES, 3.0)]);
        let mut p = bitten.clone();
        let shows = p.until(|p| p.state[THIGH + ROT] > 0.1);
        let torso = shows + p.until(|p| p.state[ROT] > 0.1);
        let dead = torso + p.until(|p| p.death > 0);
        println!("zombie: shows after {shows} s, torso after {torso} s, dead after {dead} s");
        assert!(p.death == 5 && shows > 300 && torso > shows + 200 && (2000..4500).contains(&dead));
        let mut cut = bitten;
        cut.live(600.0);
        cut.state[THIGH..THIGH + CHANNELS].fill(0.0);
        cut.state[THIGH + LOST] = 1.0;
        cut.live(1.0);
        assert!(cut.state[V + ZOMBIE] == 0.0 && cut.state[V + BITES] == 0.0);
    }

    #[test]
    fn poison_hurts_the_liver_and_makes_sick() {
        let mut p = Person::with(&[(V + VENOM, 0.8)]);
        let mut vomits = 0;
        for _ in 0..600 {
            let before = p.state[V + NAUSEA];
            p.live(1.0);
            vomits += u32::from(p.state[V + NAUSEA] < before - 0.5);
        }
        assert!(p.death == 0 && vomits > 1 && p.state[LIVER] > 0.1 && p.state[V + VENOM] < 0.5, "{vomits} {}", p.state[LIVER]);
        let mut wither = Person::with(&[(THIGH + WITHER, 0.2)]);
        let up = wither.until(|p| p.state[WITHER] > 0.0);
        assert!(up < 600 && wither.until(|p| p.death > 0) < 3000);
        let mut scratch = Person::with(&[(THIGH + WITHER, 0.1)]);
        scratch.live(200.0);
        assert_eq!(scratch.state[THIGH + WITHER], 0.0);
    }

    #[test]
    fn each_kind_of_body_limps_and_mends_in_its_own_way() {
        let after = |kind: f32, wounds: &[(usize, f32)]| {
            let mut record = Person::with(wounds).record(60.0);
            record[2] = kind;
            let mut out = vec![0.0; SIZE + RESULT];
            tick(&record, &mut out).unwrap();
            out
        };
        let limp = |kind, wounds: &[(usize, f32)]| after(kind, wounds)[SIZE + 2];
        let (cut, broken) = ([(THIGH + 1, 0.8), (THIGH + BLEED, 0.8)], [(THIGH + BONE, 1.0)]);
        assert!(limp(0.0, &cut) > 0.1 && limp(2.0, &cut) == 0.0, "the undead feel no cut");
        for kind in [0.0, 2.0, 3.0, 4.0] {
            assert!(limp(kind, &broken) > 0.5, "a broken leg carries nobody");
        }
        assert_eq!(limp(3.0, &[(BONE, 1.0)]), 0.0);
        assert_eq!(after(4.0, &broken)[THIGH + BONE], 1.0, "metal does not heal");
        assert!(after(3.0, &[(BONE, 1.0), (THIGH + BONE, 1.0)])[SIZE] < 0.3, "a shattered skeleton is nearly gone");
        let slime = after(6.0, &[(MUSCLE, 0.8)]);
        assert!(slime[MUSCLE] < 0.7, "slime grows back");
    }

    #[test]
    fn whoever_comes_round_is_weak_as_long_as_their_blood_says() {
        let weak = |blood: f32| {
            let mut p = Person::with(&[(V + OUT, 1.0), (V + BLOOD, blood)]);
            p.until(|p| p.state[V + OUT] == 0.0);
            let start = p.state[V + WEAK];
            (start, p.until(|p| p.state[V + WEAK] <= 0.351), p)
        };
        let ((little, short, healthy), (much, long, mut pale)) = (weak(0.0), weak(0.36));
        assert!(little < much && short < long && (1..12).contains(&short) && (25..70).contains(&long), "{little} {short}, {much} {long}");
        assert!(healthy.clone().until(|p| p.state[V + WEAK] == 0.0) < 12);
        // Forced to run, they fall again.
        let again = pale.run_until_faint();
        assert!((3..20).contains(&again), "{again}");
    }

    #[test]
    fn a_tourniquet_stops_it_and_starves_and_a_splint_sets_a_bone() {
        let torn = [(CHANNELS + BLEED, 1.0), (ARTERY, 0.8)];
        let mut open = Person::with(&torn);
        let mut tied = Person::with(&[&torn[..], &[(CHANNELS + TOURNIQUET, 0.01)]].concat());
        open.live(60.0);
        tied.live(60.0);
        assert!(open.state[V + BLOOD] > 0.1 && tied.state[V + BLOOD] < 0.01, "{}", tied.state[V + BLOOD]);
        assert!(tied.state[CHANNELS + MUSCLE] == 0.0);
        tied.live(600.0);
        assert!(tied.state[CHANNELS + TOURNIQUET] == 1.0 && tied.state[CHANNELS + MUSCLE] > 0.5);

        let mut bare = Person::with(&[(BONE, 1.0)]);
        let mut splinted = Person::with(&[(BONE, 1.0), (SPLINT, 1.0)]);
        bare.live(300.0);
        splinted.live(300.0);
        assert!(bare.state[CROOKED] > 0.0 && splinted.state[CROOKED] == 0.0);
        assert!(splinted.state[BONE] < bare.state[BONE]);
    }

    #[test]
    fn a_cast_beats_a_splint_and_salve_closes_a_burn_sooner() {
        use rhc_core::wound::{CAST, SALVE};
        let bone = |held: usize, how: f32| {
            let mut p = Person::with(&[(BONE, 1.0), (held, how)]);
            p.live(300.0);
            (p.state[BONE], p.state[CROOKED], p.state[V + PAIN])
        };
        let (splint, whole, cracked) = (bone(SPLINT, 1.0), bone(CAST, 1.0), bone(CAST, 0.5));
        assert!(whole.0 < splint.0 && whole.1 == 0.0 && whole.2 < splint.2, "{whole:?} {splint:?}");
        assert!(cracked.0 == splint.0 && cracked.1 == 0.0, "{cracked:?} {splint:?}");
        let burn = |salve: f32| {
            let mut p = Person::with(&[(3, 0.8), (SALVE, salve)]);
            p.live(100.0);
            (p.state[3], p.state[SALVE], p.state[V + PAIN])
        };
        let (bare, salved) = (burn(0.0), burn(1.0));
        assert!((0.8 - salved.0) > 1.8 * (0.8 - bare.0) && salved.2 < bare.2, "{bare:?} {salved:?}");
        assert!(salved.1 > 0.7 && salved.1 < 0.9, "{}", salved.1);
    }

    #[test]
    fn a_badly_done_step_shows() {
        // A bandage of few layers lets more seep through than a full one.
        let seeps = |bandage: f32| Person::with(&[(BLEED, 0.7), (BANDAGE, bandage)]).live(30.0).state[V + BLOOD];
        assert!(seeps(0.3) > 1.3 * seeps(1.0), "{} {}", seeps(0.3), seeps(1.0));

        // A tourniquet on the thigh that is not turned far enough still lets blood out of it and its artery.
        let torn = [(CHANNELS + BLEED, 1.0), (ARTERY, 0.8), (CHANNELS + TOURNIQUET, 0.01)];
        let slack = Person::with(&[&torn[..], &[(CHANNELS + SLACK, 0.5)]].concat()).live(60.0).state[V + BLOOD];
        assert!(slack > 0.05 && Person::with(&torn).live(60.0).state[V + BLOOD] < 0.01, "{slack}");

        // Far too tight round the chest region 0: region 1, which hangs from it, suffers slowly, until it is loosened.
        let mut tight = Person::with(&[(BANDAGE, 1.0), (TIGHT, 1.0)]);
        tight.live(60.0);
        let (near, end) = (tight.state[MUSCLE], tight.state[CHANNELS + MUSCLE]);
        assert!((0.05..0.4).contains(&near) && (0.05..0.4).contains(&end), "{near} {end}");
        tight.live(600.0);
        assert!(tight.state[CHANNELS + MUSCLE] <= tuning::STRANGLED_MOST + 0.001);
        tight.state[BANDAGE] = 0.0;
        tight.live(60.0);
        assert!(tight.state[TIGHT] == 0.0 && tight.state[CHANNELS + MUSCLE] < tuning::STRANGLED_MOST);

        // Weak stitches hold at rest and give way on the run; good ones hold.
        let run = |seam: f32, effort: f32| {
            let mut p = Person::with(&[(CUT_SKIN, 0.1), (SEAM, seam)]);
            let mut record = p.record(20.0);
            record[3] = effort;
            let mut out = vec![0.0; SIZE + RESULT];
            tick(&record, &mut out).unwrap();
            p.state.copy_from_slice(&out[..SIZE]);
            p.state[CUT_SKIN]
        };
        assert!(run(0.8, 0.0) <= 0.1 && run(0.0, 2.0) <= 0.1 && run(0.8, 2.0) > 0.4, "{} {}", run(0.8, 0.0), run(0.8, 2.0));
    }

    #[test]
    fn a_joint_hurts_while_out_and_holds_again_with_rest_or_a_splint() {
        let pain = |channel: usize| Person::with(&[(channel, 1.0)]).live(30.0).state[V + PAIN];
        assert!(pain(DISLOCATED) > 0.2 && pain(DISLOCATED) > 2.0 * pain(LOOSE), "{} {}", pain(DISLOCATED), pain(LOOSE));
        let after = |wounds: &[(usize, f32)], effort: f32| {
            let mut p = Person::with(wounds);
            let mut record = p.record(600.0);
            record[3] = effort;
            let mut out = vec![0.0; SIZE + RESULT];
            tick(&record, &mut out).unwrap();
            p.state.copy_from_slice(&out[..SIZE]);
            (p.state[LOOSE], p.state[SPLINT])
        };
        let (rest, _) = after(&[(LOOSE, 1.0)], 0.0);
        let (splinted, splint) = after(&[(LOOSE, 1.0), (SPLINT, 1.0)], 0.0);
        let (run, _) = after(&[(LOOSE, 1.0)], 2.0);
        assert!(rest < 0.95 && splinted < rest && splint == 1.0 && run == 1.0, "{rest} {splinted} {splint} {run}");
        // Out of place, it never mends by itself.
        assert_eq!(Person::with(&[(DISLOCATED, 1.0)]).live(600.0).state[DISLOCATED], 1.0);
    }

    #[test]
    fn bandages_and_medicine_help_and_too_much_harms() {
        let bleeding = [(BLEED, 1.0), (1, 1.0), (INFECTION, 0.1)];
        let mut open = Person::with(&bleeding);
        let mut wrapped = Person::with(&[&bleeding[..], &[(BANDAGE, 1.0)]].concat());
        open.live(120.0);
        wrapped.live(120.0);
        assert!(wrapped.state[V + BLOOD] < 0.5 * open.state[V + BLOOD] && wrapped.state[INFECTION] < open.state[INFECTION]);
        assert!(wrapped.state[BANDAGE] < 0.95 && wrapped.state[BANDAGE] > 0.0, "it soaks: {}", wrapped.state[BANDAGE]);

        let broken = |numb: f32| Person::with(&[(BONE, 1.0), (MUSCLE, 1.0), (V + NUMB, numb)]).live(30.0).clone();
        assert!(broken(1.0).state[V + PAIN] < 0.4 * broken(0.0).state[V + PAIN]);
        assert!(broken(2.0).state[V + OXYGEN] > 0.2 && broken(1.0).state[V + OXYGEN] < 0.05);

        let mut out = Person::with(&[(V + OUT, 40.0), (V + ADRENALINE, 1.0)]);
        assert!(out.until(|p| p.state[V + OUT] == 0.0) < 8 && out.state[V + PULSE] > 90.0);

        let after = |bag: usize| Person::with(&[(V + BLOOD, 0.35), (V + bag, 0.3)]).live(100.0).state[V + BLOOD];
        assert!(after(TRANSFUSED) < 0.05 && (0.08..0.13).contains(&after(SALINE)), "{} {}", after(TRANSFUSED), after(SALINE));
    }

    #[test]
    fn pain_waits_for_the_end_of_the_danger_and_adrenaline_runs_out() {
        let hurt = [(BONE, 1.0), (MUSCLE, 1.0)];
        let calm = Person::with(&hurt).live(20.0).state[V + PAIN];
        let mut p = Person { danger: 1.0, ..Person::with(&hurt) };
        p.live(20.0);
        assert!(p.state[V + PAIN] < 0.5 * calm && p.state[V + RUSH] > 0.5, "{} {calm}", p.state[V + PAIN]);
        p.danger = 0.0;
        p.live(30.0);
        assert!(p.state[V + PAIN] > 0.8 * calm && p.state[V + RUSH] == 0.0, "{}", p.state[V + PAIN]);
        // A fight that never ends uses it up.
        p.danger = 1.0;
        p.live(150.0);
        assert!(p.state[V + RUSH] < 0.15 && p.state[V + SPENT] > 0.8, "{} {}", p.state[V + RUSH], p.state[V + SPENT]);
        p.danger = 0.0;
        p.live(700.0);
        assert_eq!(p.state[V + SPENT], 0.0);
        assert_eq!(Person::with(&[]).live(60.0).state[V + RUSH], 0.0);
    }

    #[test]
    fn company_slows_dying_a_little_and_heals_nothing() {
        let wounds = [(ARTERY, 1.0), (BLEED, 1.0)];
        let mut alone = Person::with(&wounds);
        let mut held = Person { company: 1.0, ..Person::with(&wounds) };
        alone.live(60.0);
        held.live(60.0);
        let (a, h) = (alone.state[V + BLOOD], held.state[V + BLOOD]);
        assert!(h < a && h > 0.6 * a, "{a} {h}");
        assert_eq!(held.state[BLEED], alone.state[BLEED]);
    }

    #[test]
    fn a_body_gets_used_to_what_it_does() {
        let mut p = Person { works: 1.0, ..Person::with(&[]) };
        p.live(1800.0);
        let strong = p.state[V + STRENGTH];
        assert!((0.5..0.8).contains(&strong) && p.state[V + FITNESS] == 0.0, "{strong}");
        p.works = 0.0;
        p.live(1800.0);
        assert!(p.state[V + STRENGTH] < strong && p.state[V + STRENGTH] > 0.7 * strong);
        let mut runs = Person::with(&[]).record(600.0);
        runs[3] = 2.0;
        let mut out = vec![0.0; SIZE + RESULT];
        tick(&runs, &mut out).unwrap();
        assert!(out[V + FITNESS] > 0.2 && out[V + STRENGTH] == 0.0);
    }

    #[test]
    fn undead_do_not_bleed_and_bad_input_is_refused() {
        let mut record = Person::with(&[(ARTERY, 1.0), (BLEED, 1.0)]).record(600.0);
        record[2] = 2.0;
        let mut out = vec![0.0; SIZE + RESULT];
        tick(&record, &mut out).unwrap();
        assert_eq!((out[SIZE], out[SIZE + 1], out[SIZE + 2]), (1.0, 0.0, 0.0));
        // Two bodies in one batch keep apart.
        let mut two = Person::with(&[(HEART, 1.0)]).record(60.0);
        two.extend(Person::with(&[]).record(60.0));
        let mut both = vec![0.0; (SIZE + RESULT) * 2];
        assert_eq!(tick(&two, &mut both), Some(both.len()));
        assert!(both[SIZE + 1] == 2.0 && both[2 * SIZE + RESULT + 1] == 0.0);
        assert_eq!(tick(&two, &mut vec![0.0; SIZE]), None);
        two[0] = 5.0;
        assert_eq!(tick(&two, &mut both), None);
        two[0] = 0.0;
        assert_eq!(tick(&two, &mut both), None);
    }

    #[test]
    fn each_kind_of_body_dies_of_its_own_cause() {
        // Seconds no time: what one look at the body says.
        let dies = |kind: f32, values: &[(usize, f32)]| {
            let mut record = Person::with(values).record(0.0);
            record[2] = kind;
            let mut out = vec![0.0; SIZE + RESULT];
            tick(&record, &mut out).unwrap();
            out[SIZE + 1] > 0.0
        };
        let heart = [(HEART, 1.0)];
        assert!(!dies(2.0, &heart) && !dies(3.0, &heart), "the dead need no heart");
        assert!(dies(4.0, &heart) && dies(5.0, &heart) && dies(6.0, &heart) && dies(7.0, &heart), "a core");
        let bones = [(BONE, 1.0), (CHANNELS + BONE, 0.5)];
        assert!(dies(3.0, &bones) && !dies(2.0, &bones) && !dies(1.0, &bones));
        let torn = [(MUSCLE, 1.0), (CHANNELS + MUSCLE, 0.9)];
        assert!(dies(6.0, &torn) && !dies(5.0, &torn), "too little slime left");
        assert!(dies(0.0, &[(V + TRAUMA, 1.0)]) && dies(2.0, &[(V + TRAUMA, 1.0)]), "organs fail");
    }

    #[test]
    fn a_vessel_in_the_skull_kills_in_about_ten_minutes() {
        // The eye of the test body made into the vessel.
        let mut person = Person::with(&[(EYE, 1.0)]);
        let mut seconds = 0;
        while person.death == 0 && seconds < 1800 {
            let mut record = person.record(1.0);
            record[HEADER + 8] = 11.0;
            let mut out = vec![0.0; SIZE + RESULT];
            tick(&record, &mut out).unwrap();
            person.state.copy_from_slice(&out[..SIZE]);
            person.death = out[SIZE + 1] as u32;
            seconds += 1;
        }
        assert!((300..1200).contains(&seconds) && person.death > 0, "{seconds}");
    }
}

