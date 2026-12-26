//! What wounds do over time: bleeding, breathing, pain, fainting, dying and healing.
//! Every number here is an estimate, tuned for play; docs/tahap-4.md lists the ones that matter.

use crate::anatomy::{BITE, BLEED, BONE, CHANNELS, CROOKED, INFECTION, LOST, MUSCLE, OPEN, ROT, STUCK, WITHER};
use rayon::prelude::*;

/// Floats in front of each body; must match Vitals.java.
const HEADER: usize = 17;
/// Seconds per step; longer times are cut up.
const STEP: f32 = 0.5;

// Values of a body besides its wounds, in the order of Anatomy.VITALS. 0 is healthy.
const BLOOD: usize = 0; // share lost
const OXYGEN: usize = 1; // share missing
const PAIN: usize = 2;
const TRAUMA: usize = 3; // harm without a wound, such as hunger or drowning
const PROTEIN: usize = 4; // the needs: 1 is empty
const CARBS: usize = 5;
const VITAMINS: usize = 6;
const WATER: usize = 7;
const SLEEP: usize = 8;
const OUT: usize = 9; // seconds left unconscious
const CONCUSSION: usize = 10; // brain damage already answered with fainting
const PULSE: usize = 11; // beats per minute
const PRESSURE: usize = 12; // mean, mmHg
const HURT: usize = 13; // health points missing after the last step, as a share
const FEVER: usize = 14;
const ZOMBIE: usize = 15; // how far the zombie infection has come
const VENOM: usize = 16; // poison in the blood
const FOOD: usize = 17; // bad food in the belly
const NAUSEA: usize = 18; // at 1 the body vomits and it starts again
const BITES: usize = 19; // zombie bites so far; Java counts them
const VITALS: usize = 20;

/// Germs multiply in an open wound, and a fed and rested body fights them.
const GERMS_GROW: f32 = 0.012;
const GERMS_FOUGHT: f32 = 0.004;
/// Dead flesh above this keeps spreading.
const WITHER_SPREADS: f32 = 0.15;
/// The zombie infection shows on the skin from here, and stops here until it reaches the torso.
const ROT_SHOWS: f32 = 0.2;
const ROT_WAITS: f32 = 0.6;

/// Blood lost: fainting and death.
const FAINT_BLOOD: f32 = 0.38;
const DEAD_BLOOD: f32 = 0.5;
const FAINT_OXYGEN: f32 = 0.6;
const DEAD_OXYGEN: f32 = 0.9;
const DEAD_BRAIN: f32 = 0.95;
const FAINT_PAIN: f32 = 0.8;

/// Share of all blood lost per second through a fully open wound, stump and artery.
const WOUND_LOSS: f32 = 0.0012;
const STUMP_LOSS: f32 = 0.006;
const ARTERY_LOSS: f32 = 0.008;
/// Wounds up to this size close by themselves; when pressed, all do.
const CLOSES: f32 = 0.75;
const CLOSES_PRESSED: f32 = 1.1;
const CLOT: f32 = 0.02;

#[derive(Clone, Copy, PartialEq)]
enum Organ {
    Other,
    Brain,
    Eye,
    Ear,
    NeckSpine,
    Spine,
    Heart,
    Lung,
    Filter, // liver, kidneys
    Gut,
    Artery,
}

impl Organ {
    /// The order matches Anatomy.ROLES.
    fn from(f: f32) -> Organ {
        use Organ::*;
        [Other, Brain, Eye, Ear, NeckSpine, Spine, Heart, Lung, Filter, Gut, Artery].get(f as usize).copied().unwrap_or(Other)
    }
    /// Blood lost inside, per second at full damage.
    fn loss(self) -> f32 {
        match self {
            Organ::Artery => ARTERY_LOSS,
            Organ::Heart => 0.004,
            Organ::Filter => 0.001,
            Organ::Lung | Organ::Gut => 0.0005,
            _ => 0.0,
        }
    }
    /// Damage that never heals once an organ was hurt this badly.
    fn lasting(self, damage: f32) -> f32 {
        match self {
            Organ::Artery => 0.0,
            _ if damage < 0.7 => 0.0,
            Organ::Eye | Organ::Ear | Organ::Spine | Organ::NeckSpine => damage,
            _ => damage - 0.4,
        }
    }
}

/// What a body does right now.
struct Now {
    /// 0 animal, 1 person, 2 undead.
    kind: u32,
    /// 0 still, 1 walking, 2 sprinting.
    effort: f32,
    /// 0 awake, 1 on the floor, 2 in bed.
    rest: u32,
    pressing: bool,
    speed: f32,
    no_air: bool,
    /// Seconds from the last bite to death by the zombie infection.
    rotting: f32,
}

struct Body<'a> {
    now: Now,
    organs: Vec<(Organ, usize)>,
    /// For each region the next one towards the torso, or -1.
    inner: &'a [f32],
    wounds: &'a mut [f32],
    damage: &'a mut [f32],
    lasting: &'a mut [f32],
    v: &'a mut [f32],
}

fn toward(value: &mut f32, target: f32, up: f32, down: f32) {
    let rate = if target > *value { up } else { down };
    *value += (target - *value) * (rate * STEP).min(1.0);
}

impl Body<'_> {
    /// Average damage of all organs of a kind; 0 when the body has none.
    fn average(&self, wanted: Organ) -> f32 {
        let (mut sum, mut count) = (0.0, 0.0);
        for ((organ, _), damage) in self.organs.iter().zip(self.damage.iter()) {
            if *organ == wanted {
                sum += damage;
                count += 1.0;
            }
        }
        if count > 0.0 {
            sum / count
        } else {
            0.0
        }
    }

    /// Magic and medicine from Minecraft: a little of everything.
    fn mend(&mut self, amount: f32) {
        self.v[TRAUMA] = (self.v[TRAUMA] - amount).max(0.0);
        self.v[BLOOD] = (self.v[BLOOD] - amount * 0.5).max(0.0);
        for own in self.wounds.chunks_exact_mut(CHANNELS) {
            for (channel, value) in own.iter_mut().enumerate().filter(|(c, _)| *c < CROOKED || *c == BITE) {
                *value = (*value - amount * if channel == BLEED { 2.0 } else { 1.0 }).max(0.0);
            }
        }
        for (damage, lasting) in self.damage.iter_mut().zip(self.lasting.iter()) {
            *damage = (*damage - amount).max(*lasting).max(0.0);
        }
    }

    fn step(&mut self) {
        let undead = self.now.kind == 2;
        let person = self.now.kind == 1;
        let brain = self.average(Organ::Brain);
        if undead {
            return;
        }

        // Food, water and sleep decide how fast a body mends.
        let v = &mut *self.v;
        let fed = (1.2 - 0.5 * v[PROTEIN] - 0.25 * v[CARBS] - 0.2 * v[VITAMINS]).max(0.3);
        let rested = match self.now.rest {
            0 => 1.0 - 0.5 * v[SLEEP],
            1 => 2.0,
            _ => 6.0,
        };
        let heal = self.now.speed * fed * rested * STEP;
        let pressed = if self.now.pressing { 0.5 } else { 1.0 };
        let closes = if self.now.pressing { CLOSES_PRESSED } else { CLOSES };

        self.spread();
        let v = &mut *self.v;
        let (mut loss, mut ache, mut fever) = (0.0, 0.6 * v[FOOD] + 0.3 * v[VENOM], 0.6 * v[VENOM]);
        for own in self.wounds.chunks_exact_mut(CHANNELS) {
            let lost = own[LOST] > 0.0;
            // Whatever sticks in a wound also plugs it.
            let plug = if own[STUCK] >= 1.0 { 0.3 } else { 1.0 };
            loss += own[BLEED] * pressed * plug * if lost { STUMP_LOSS } else { WOUND_LOSS };
            ache += own[BLEED] * if lost { 1.2 } else { 0.1 };
            if own[BLEED] > 0.0 {
                own[BLEED] = (own[BLEED] - CLOT * (closes - own[BLEED]).max(0.0) * STEP).max(0.0);
                if own[BLEED] < 0.01 {
                    own[BLEED] = 0.0;
                }
            }
            if lost {
                continue;
            }
            let open = OPEN.iter().map(|&c| own[c]).fold(0.0, f32::max);
            let germs = own[INFECTION];
            own[INFECTION] = (germs
                + germs * (GERMS_GROW * open.max(0.7 * own[STUCK]) - GERMS_FOUGHT * fed * rested.min(2.0)) * (1.0 - germs) * STEP)
                .clamp(0.0, 0.999);
            if own[INFECTION] < 0.005 {
                own[INFECTION] = 0.0;
            }
            fever = fever.max(own[INFECTION]).max(0.7 * own[WITHER]);
            own[MUSCLE] = own[MUSCLE].max(0.8 * own[ROT]).max(0.9 * own[WITHER]);
            ache += 0.5 * germs + 0.4 * own[ROT] + 0.5 * own[WITHER] + 0.4 * own[STUCK];
            ache += 0.08 * own[0]
                + 0.2 * own[1].max(own[2]).max(own[BITE])
                + 0.4 * own[3]
                + 0.2 * own[MUSCLE]
                + if own[BONE] >= 0.5 { 0.5 * own[BONE] } else { 0.0 };
            if own[BONE] >= 1.0 {
                // Without a splint a broken bone sets crooked.
                own[CROOKED] = own[CROOKED].max(0.5);
            }
            if own[BLEED] < 0.05 && own[STUCK] == 0.0 {
                let heal = heal * (1.0 - 2.0 * own[INFECTION]).max(0.0) * (1.0 - own[ROT].max(own[WITHER]));
                for (channel, rate) in [(0, 0.003), (1, 0.002), (2, 0.002), (3, 0.001), (BITE, 0.0015), (MUSCLE, 0.0015), (BONE, 0.0006)] {
                    own[channel] = (own[channel] - rate * heal).max(0.0);
                }
            }
        }
        for (i, (organ, region)) in self.organs.iter().enumerate() {
            if self.wounds[region * CHANNELS + LOST] > 0.0 {
                self.damage[i] = 0.0;
                continue;
            }
            let damage = &mut self.damage[i];
            // Poison wears out what filters the blood; dead flesh takes its organs along.
            if *organ == Organ::Filter {
                *damage = (*damage + 0.003 * self.v[VENOM] * STEP).min(1.0);
            }
            if self.wounds[region * CHANNELS + WITHER] > 0.8 {
                *damage = (*damage + 0.002 * STEP).min(1.0);
            }
            loss += *damage * organ.loss() * if *organ == Organ::Artery { pressed } else { 1.0 };
            ache += *damage * if *organ == Organ::Artery { 0.1 } else { 0.4 };
            self.lasting[i] = self.lasting[i].max(organ.lasting(*damage));
            // A torn artery needs help; a scratched one closes.
            let rate = match organ {
                Organ::Artery if *damage > 0.25 => 0.0,
                Organ::Artery => 0.003,
                _ => 0.0007,
            };
            *damage = (*damage - rate * heal).max(self.lasting[i]).max(0.0);
        }

        let v = &mut *self.v;
        v[BLOOD] = (v[BLOOD] + loss * (1.0 - v[BLOOD]) * STEP).min(1.0);
        if loss < 0.0002 {
            v[BLOOD] = (v[BLOOD] - 0.0006 * self.now.speed * fed * rested.sqrt() * (1.0 - 0.7 * v[WATER]) * STEP).max(0.0);
        }

        let heart = self.average(Organ::Heart);
        let lungs = self.average(Organ::Lung);
        let neck = self.average(Organ::NeckSpine);
        let filter = self.average(Organ::Filter);
        let v = &mut *self.v;
        let pressure = (1.0 - 1.5 * (v[BLOOD] - 0.08).max(0.0)).clamp(0.0, 1.0) * (1.0 - 0.95 * heart);
        let breath = if self.now.no_air { 0.0 } else { (1.0 - 0.95 * lungs) * if neck >= 0.7 { 0.5 } else { 1.0 } };
        let supply = breath * ((pressure - 0.1) * 2.0).clamp(0.0, 1.0);
        let at_rest = (1.0 - supply / 0.6).max(0.0);
        let effort = self.now.effort * 0.3 * (1.0 - supply);
        toward(&mut v[OXYGEN], at_rest.max(effort).min(1.0), 0.08, 0.15);

        let pain = 1.0 - (-ache).exp();
        let before = v[PAIN];
        toward(&mut v[PAIN], pain, 0.5, 0.05);
        let illness = v[ZOMBIE] * 0.8;
        toward(&mut v[FEVER], fever.max(illness).min(1.0), 0.02, 0.01);
        // Blood poisoning and strong venom wear the body out until nothing is left.
        let worn = 0.0025 * (v[FEVER] - 0.6).max(0.0) * f32::from(fever > 0.6) + 0.004 * (v[VENOM] - 0.7).max(0.0);
        v[TRAUMA] = if worn > 0.0 { (v[TRAUMA] + worn * STEP).min(1.0) } else { (v[TRAUMA] - 0.004 * heal).max(0.0) };

        if person {
            let work = (1.0 + 0.5 * self.now.effort) * if v[ZOMBIE] > 0.0 { 1.6 } else { 1.0 };
            let slow = if self.now.rest > 0 { 0.5 } else { 1.0 };
            for (need, seconds) in [(PROTEIN, 7200.0), (CARBS, 2400.0), (VITAMINS, 10800.0), (WATER, 1800.0)] {
                v[need] = (v[need] + STEP / seconds * work * slow).min(1.0);
            }
            v[SLEEP] = (v[SLEEP] + STEP * [1.0 / 3600.0, -1.0 / 1600.0, -1.0 / 400.0][self.now.rest.min(2) as usize]).clamp(0.0, 1.0);

            let cleans = (0.4 + 0.6 * (1.0 - v[WATER])) * if self.now.rest > 0 { 2.0 } else { 1.0 };
            v[WATER] = (v[WATER] + 0.001 * v[FOOD] * STEP).min(1.0);
            v[NAUSEA] = (v[NAUSEA] + (0.025 * v[VENOM] + 0.03 * v[FOOD] - 0.004) * STEP).max(0.0);
            v[VENOM] = (v[VENOM] - 0.0012 * cleans * (1.0 - 0.8 * filter) * STEP).max(0.0);
            v[FOOD] = (v[FOOD] - 0.0015 * cleans * STEP).max(0.0);
            if v[NAUSEA] >= 1.0 {
                v[NAUSEA] = 0.0;
                v[FOOD] = (v[FOOD] - 0.15).max(0.0);
                v[WATER] = (v[WATER] + 0.08).min(1.0);
                v[CARBS] = (v[CARBS] + 0.05).min(1.0);
            }
            if v[VENOM] >= 0.95 {
                v[OUT] = v[OUT].max(3.0);
            }

            v[OUT] = (v[OUT] - STEP).max(0.0);
            if v[BLOOD] >= FAINT_BLOOD || v[OXYGEN] >= FAINT_OXYGEN {
                v[OUT] = v[OUT].max(3.0);
            }
            if before < FAINT_PAIN && v[PAIN] >= FAINT_PAIN {
                v[OUT] = v[OUT].max(12.0);
            }
            if brain - v[CONCUSSION] > 0.2 {
                v[OUT] = v[OUT].max(40.0 * brain);
            }
            v[CONCUSSION] = brain;
        }
        v[PULSE] = 70.0
            * (1.0 + 1.6 * v[BLOOD] + 0.5 * v[PAIN] + 0.35 * self.now.effort + 0.3 * v[FEVER])
            * (1.0 - 0.6 * heart)
            * if self.now.rest > 0 { 0.85 } else { 1.0 };
        v[PRESSURE] = 93.0 * pressure;

        // A starving brain dies.
        if v[OXYGEN] > 0.7 {
            let harm = (v[OXYGEN] - 0.7) * 0.06 * STEP;
            for ((organ, _), damage) in self.organs.iter().zip(self.damage.iter_mut()) {
                if *organ == Organ::Brain {
                    *damage = (*damage + harm).min(1.0);
                }
            }
        }
    }

    /// The zombie infection and dead flesh creep from region to region, towards the torso.
    fn spread(&mut self) {
        let v = &mut *self.v;
        let regions = self.inner.len();
        let next = |r: usize| usize::try_from(self.inner[r] as i32).ok().filter(|&n| n < regions);
        let mut torso = 0.0f32;
        let mut any = false;
        for r in 0..regions {
            let at = r * CHANNELS;
            let (rot, dead) = (self.wounds[at + ROT], self.wounds[at + WITHER]);
            any |= rot > 0.0;
            if next(r).is_none() {
                torso = torso.max(rot);
            }
            if rot > 0.0 && v[ZOMBIE] >= ROT_SHOWS {
                self.wounds[at + ROT] = (rot + 3.0 / self.now.rotting * STEP).min(1.0);
            }
            if dead > 0.0 {
                let rate = if dead >= WITHER_SPREADS { 0.002 } else { -0.001 };
                self.wounds[at + WITHER] = (dead + rate * STEP).clamp(0.0, 1.0);
            }
            if let Some(n) = next(r).filter(|n| self.wounds[n * CHANNELS + LOST] == 0.0) {
                let near = &mut self.wounds[n * CHANNELS..][..CHANNELS];
                if rot >= 0.5 && v[ZOMBIE] >= ROT_SHOWS {
                    near[ROT] = near[ROT].max(0.02);
                }
                if dead >= 0.6 {
                    near[WITHER] = near[WITHER].max(WITHER_SPREADS);
                }
            }
        }
        if v[ZOMBIE] > 0.0 {
            // With the last infected limb gone, so is the infection.
            let after = v[ZOMBIE] + STEP / self.now.rotting;
            v[ZOMBIE] = if !any {
                0.0
            } else if torso < 0.3 {
                after.min(ROT_WAITS)
            } else {
                after.min(1.0)
            };
            if !any {
                v[BITES] = 0.0;
            }
        }
    }

    /// 0 alive, 1 bled out, 2 brain or heart gone, 3 no air, 4 blood poisoning, 5 zombie infection.
    fn death(&self) -> u32 {
        if self.average(Organ::Brain) >= DEAD_BRAIN {
            return if self.v[OXYGEN] > 0.7 { 3 } else { 2 };
        }
        if self.now.kind == 2 {
            return 0;
        }
        if self.v[ZOMBIE] >= 1.0 {
            5
        } else if self.v[TRAUMA] >= 1.0 {
            4
        } else if self.v[BLOOD] >= DEAD_BLOOD {
            1
        } else if self.v[OXYGEN] >= DEAD_OXYGEN {
            if self.average(Organ::Heart) > 0.5 {
                2
            } else {
                3
            }
        } else {
            0
        }
    }

    /// Health points this body has left, as a share.
    fn condition(&self) -> f32 {
        let worst = (self.average(Organ::Brain) / DEAD_BRAIN).max(self.v[TRAUMA]);
        let worst = if self.now.kind == 2 {
            worst
        } else {
            worst.max(self.v[BLOOD] / DEAD_BLOOD).max(self.v[OXYGEN] / DEAD_OXYGEN).max((self.v[ZOMBIE] - ROT_WAITS) / (1.0 - ROT_WAITS))
        };
        (1.0 - worst).clamp(0.0, 1.0)
    }
}

/// Input: per body: length of this record, seconds, kind (0 animal, 1 person, 2 undead), effort,
/// rest, pressing, healing speed, healed and harmed by others (shares of all health), no air,
/// protein, carbs, vitamins and water taken in, regions, organs, seconds the zombie infection
/// takes; then per organ its role and region; per region the next one towards the torso or -1; then the wounds, the organs' damage, their lasting damage and the vitals.
/// Output: per body the same values again, then the condition from 0 to 1 and the cause of death.
pub fn tick(input: &[f32], output: &mut [f32]) -> Option<usize> {
    let mut jobs = vec![];
    let (mut rest, mut room, mut written) = (input, output, 0);
    while !rest.is_empty() {
        let length = rest[0] as usize;
        let (record, more) = rest.split_at_checked(length)?;
        let (head, data) = record.split_at_checked(HEADER)?;
        let (regions, organs) = (head[14] as usize, head[15] as usize);
        let (roles, more_data) = data.split_at_checked(organs.checked_mul(2)?)?;
        let (inner, old) = more_data.split_at_checked(regions)?;
        let size = regions * CHANNELS + organs * 2 + VITALS;
        if old.len() != size
            || roles.chunks_exact(2).any(|r| r[1] as usize >= regions)
            || !head[1..14].iter().all(|f| f.is_finite())
            || head[16].is_nan()
            || head[16] <= 0.0
        {
            return None;
        }
        let (own, left) = std::mem::take(&mut room).split_at_mut_checked(size + 2)?;
        own[..size].copy_from_slice(old);
        jobs.push((head, roles, inner, own));
        (rest, room) = (more, left);
        written += size + 2;
    }
    let work = |(head, roles, inner, own): (&[f32], &[f32], &[f32], &mut [f32])| {
        let (regions, organs) = (head[14] as usize, head[15] as usize);
        let (state, result) = own.split_at_mut(own.len() - 2);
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
                no_air: head[9] > 0.0,
                rotting: head[16],
            },
            organs: roles.chunks_exact(2).map(|r| (Organ::from(r[0]), r[1] as usize)).collect(),
            inner,
            wounds,
            damage,
            lasting,
            v,
        };
        if head[7] > 0.0 {
            body.mend(head[7]);
        }
        // Never kills by itself: Minecraft's own damage does that.
        // Harm Minecraft took itself never kills here; sickness still may.
        let worn = body.v[TRAUMA];
        body.v[TRAUMA] = (worn + head[8].max(0.0)).min(worn.max(0.97));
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
        (result[0], result[1]) = (body.condition(), body.death() as f32);
    };
    // Below this, handing the work out costs more than doing it.
    if jobs.len() < 64 {
        jobs.into_iter().for_each(work)
    } else {
        jobs.into_par_iter().for_each(work)
    }
    Some(written)
}

#[cfg(test)]
mod tests {
    use super::*;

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
        condition: f32,
        death: u32,
    }

    impl Person {
        fn with(values: &[(usize, f32)]) -> Person {
            let mut state = vec![0.0; SIZE];
            values.iter().for_each(|(i, x)| state[*i] = *x);
            Person { state, rest: 0.0, pressing: 0.0, condition: 1.0, death: 0 }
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
            ];
            r.extend(ROLES);
            r.extend([-1.0, 0.0]);
            r.extend(&self.state);
            r[0] = r.len() as f32;
            r
        }
        fn live(&mut self, seconds: f32) -> &mut Person {
            let mut out = vec![0.0; SIZE + 2];
            assert_eq!(tick(&self.record(seconds), &mut out), Some(SIZE + 2));
            assert!(out.iter().all(|x| x.is_finite()));
            self.state.copy_from_slice(&out[..SIZE]);
            (self.condition, self.death) = (out[SIZE], out[SIZE + 1] as u32);
            self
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
    fn undead_do_not_bleed_and_bad_input_is_refused() {
        let mut record = Person::with(&[(ARTERY, 1.0), (BLEED, 1.0)]).record(600.0);
        record[2] = 2.0;
        let mut out = vec![0.0; SIZE + 2];
        tick(&record, &mut out).unwrap();
        assert_eq!((out[SIZE], out[SIZE + 1]), (1.0, 0.0));
        // Two bodies in one batch keep apart.
        let mut two = Person::with(&[(HEART, 1.0)]).record(60.0);
        two.extend(Person::with(&[]).record(60.0));
        let mut both = vec![0.0; (SIZE + 2) * 2];
        assert_eq!(tick(&two, &mut both), Some(both.len()));
        assert!(both[SIZE + 1] == 2.0 && both[2 * SIZE + 3] == 0.0);
        assert_eq!(tick(&two, &mut vec![0.0; SIZE]), None);
        two[0] = 5.0;
        assert_eq!(tick(&two, &mut both), None);
        two[0] = 0.0;
        assert_eq!(tick(&two, &mut both), None);
    }
}
