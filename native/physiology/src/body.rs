//! One body while time passes: its state and the order in which everything happens.

use rhc_core::wound::{
    BANDAGE, BITE, BLEED, BONE, CAST, CHANNELS, CROOKED, DISLOCATED, HANG, LOOSE, LOST, MUSCLE, OPEN, SLACK, SPLINT, STUCK, TIGHT, TOURNIQUET,
};

use crate::organ::Organ;
use crate::tuning::{ANTIBIOTIC_KILLS, CAST_STIFF, CAST_WHOLE, COMPANY_STEADIES, NUMBED_LASTS, REVERSES_LOCAL, SLIME_GROWS, STEP};
use crate::vitals::*;

pub(crate) const UNDEAD: u32 = 2;
pub(crate) const BONES: u32 = 3;
pub(crate) const HARD: std::ops::RangeInclusive<u32> = BONES..=4;
pub(crate) const SLIME: u32 = 6;

/// What a body does right now.
pub(crate) struct Now {
    /// 0 animal, 1 person, 2 undead, 3 bone, 4 metal, 5 flame, 6 slime, 7 boss; from 2 on without blood that matters.
    pub(crate) kind: u32,
    /// 0 still, 1 walking, 2 sprinting.
    pub(crate) effort: f32,
    /// 0 awake, 1 on the floor, 2 in bed.
    pub(crate) rest: u32,
    pub(crate) pressing: bool,
    pub(crate) speed: f32,
    /// 1 with no air at all; less under a choke hold, which keeps the brain just short of dying.
    pub(crate) no_air: f32,
    /// Seconds from the last bite to death by the zombie infection.
    pub(crate) rotting: f32,
    /// Hurt a moment ago.
    pub(crate) danger: bool,
    /// Hits, digs or carries something heavy.
    pub(crate) works: bool,
    /// Someone holds their hand.
    pub(crate) company: bool,
}

impl Now {
    /// What company leaves of the bleeding and of the harm to a brain without air.
    pub(crate) fn steadied(&self) -> f32 {
        if self.company {
            COMPANY_STEADIES
        } else {
            1.0
        }
    }
}

pub(crate) struct Body<'a> {
    pub(crate) now: Now,
    /// Per organ its role and region, as Java sent them.
    pub(crate) roles: &'a [f32],
    /// For each region the next one towards the torso, or -1.
    pub(crate) inner: &'a [f32],
    /// For each region its share of the weight.
    pub(crate) loads: &'a [f32],
    pub(crate) wounds: &'a mut [f32],
    pub(crate) damage: &'a mut [f32],
    pub(crate) lasting: &'a mut [f32],
    pub(crate) v: &'a mut [f32],
}

pub(crate) fn toward(value: &mut f32, target: f32, up: f32, down: f32) {
    let rate = if target > *value { up } else { down };
    *value += (target - *value) * (rate * STEP).min(1.0);
}

/// How well a body can mend during this step.
pub(crate) struct Care {
    pub(crate) fed: f32,
    pub(crate) rested: f32,
    pub(crate) heal: f32,
    /// How much better than usual the body fights germs.
    pub(crate) boost: f32,
    /// Share of the bleeding that gets past a pressing hand.
    pub(crate) pressed: f32,
    /// Germs killed by antibiotic in each wound, and how strongly a reversal undoes local anaesthetic, per step.
    pub(crate) kills: f32,
    pub(crate) reverses: f32,
}

/// What all wounds and organs cost the body during this step.
pub(crate) struct Toll {
    pub(crate) loss: f32,
    pub(crate) ache: f32,
    pub(crate) fever: f32,
}

impl<'a> Body<'a> {
    /// A region and every region between it and the torso.
    fn chain(&self, region: usize) -> impl Iterator<Item = usize> + '_ {
        std::iter::successors(Some(region), |&r| usize::try_from(self.inner[r] as i32).ok().filter(|&next| next < self.inner.len()))
            .take(self.inner.len())
    }

    /// How long the tourniquet has been on that cuts this region off, and the share of the blood that still gets
    /// past it; none when there is no tourniquet on it or nearer to the torso.
    pub(crate) fn tied(&self, region: usize) -> Option<(f32, f32)> {
        self.chain(region).map(|r| &self.wounds[r * CHANNELS..][..CHANNELS]).filter(|own| own[TOURNIQUET] > 0.0).fold(None, |found, own| {
            Some(found.map_or((own[TOURNIQUET], own[SLACK]), |(on, slack): (f32, f32)| (on, slack.min(own[SLACK]))))
        })
    }

    /// How much too tight a bandage is on this region or nearer to the torso.
    pub(crate) fn strangled(&self, region: usize) -> f32 {
        self.chain(region)
            .map(|r| &self.wounds[r * CHANNELS..][..CHANNELS])
            .filter(|own| own[BANDAGE] > 0.0)
            .fold(0.0, |most, own| most.max(own[TIGHT]))
    }

    /// Every organ and the region it is in.
    pub(crate) fn organs(&self) -> impl Iterator<Item = (Organ, usize)> + 'a {
        self.roles.chunks_exact(2).map(|r| (Organ::from(r[0]), r[1] as usize))
    }

    /// Average damage of all organs of a kind; 0 when the body has none.
    pub(crate) fn average(&self, wanted: Organ) -> f32 {
        let (mut sum, mut count) = (0.0, 0.0);
        for ((organ, _), damage) in self.organs().zip(self.damage.iter()) {
            if organ == wanted {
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
    pub(crate) fn mend(&mut self, amount: f32) {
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

    pub(crate) fn step(&mut self) {
        if self.now.kind >= UNDEAD {
            if self.now.kind == SLIME {
                self.wounds.chunks_exact_mut(CHANNELS).for_each(|own| own[MUSCLE] = (own[MUSCLE] - SLIME_GROWS * STEP).max(0.0));
            }
            return;
        }
        let person = self.now.kind == 1;
        let brain = self.average(Organ::Brain);
        let care = self.care();
        self.spread();
        let mut toll = Toll { loss: 0.0, ache: 0.6 * self.v[FOOD] + 0.3 * self.v[VENOM], fever: 0.6 * self.v[VENOM] };
        self.live_with_wounds(&care, &mut toll);
        self.live_with_organs(&care, &mut toll);
        self.lose_blood(&care, toll.loss);
        self.drip();
        self.wear_off();
        if person {
            self.rush();
            self.get_used();
        }
        if person {
            self.stung();
        }
        let pressure = self.pressure();
        self.breathe(pressure);
        let pain_before = self.v[PAIN];
        self.sedate(person);
        self.feel(toll.ache);
        self.sicken(&care, toll.fever);
        if person {
            self.use_up();
            self.clean_blood();
            self.faint(pain_before, brain);
        }
        self.beat(pressure);
        self.starve_brain();
    }

    /// Share of its speed that hurt legs cost a body. Only what feels pain also spares a leg that still works.
    pub(crate) fn limp(&self) -> f32 {
        let weight: f32 = self.loads.iter().sum();
        let bad = |own: &[f32]| {
            let useless = if own[LOST] > 0.0 || own[HANG] > 0.0 {
                1.0
            } else {
                let held = if own[SPLINT] > 0.0 || own[CAST] > 0.0 { 0.6 } else { 1.0 };
                (0.8 * own[BONE] * f32::from(own[BONE] >= 0.5) * held)
                    .max(0.7 * own[MUSCLE] * f32::from(own[MUSCLE] >= 0.4))
                    .max(0.8 * own[DISLOCATED])
                    .max(0.4 * own[LOOSE] * held)
                    .max(CAST_STIFF * f32::from(own[CAST] > CAST_WHOLE))
            };
            let sore = OPEN.iter().map(|&c| own[c]).fold(own[STUCK], f32::max) * 0.35;
            useless.max(if self.now.kind < UNDEAD { sore } else { 0.0 })
        };
        let sum: f32 = self.wounds.chunks_exact(CHANNELS).zip(self.loads).map(|(own, load)| bad(own) * load).sum();
        if weight > 0.0 && self.now.kind != SLIME {
            // One bad leg already spoils most of the walk.
            (sum / weight).sqrt().min(1.0) * 0.85
        } else {
            0.0
        }
    }

    /// Food, water and sleep decide how fast a body mends.
    fn care(&self) -> Care {
        let v = &*self.v;
        let fed = (1.2 - 0.5 * v[PROTEIN] - 0.25 * v[CARBS] - 0.2 * v[VITAMINS]).max(0.3);
        let rested = match self.now.rest {
            0 => 1.0 - 0.5 * v[SLEEP],
            1 => 2.0,
            _ => 6.0,
        };
        Care {
            fed,
            rested,
            heal: self.now.speed * fed * rested * (1.0 + v[BOOST]) * STEP,
            boost: 1.0 + 2.0 * v[BOOST],
            pressed: if self.now.pressing { rhc_core::wound::PRESSED } else { 1.0 },
            kills: ANTIBIOTIC_KILLS * v[ANTIBIOTIC].min(1.0) * STEP,
            reverses: REVERSES_LOCAL * v[REVERSAL].min(1.0) * STEP / NUMBED_LASTS,
        }
    }
}
