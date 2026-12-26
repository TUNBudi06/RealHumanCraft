//! One body while time passes: its state and the order in which everything happens.

use rhc_core::wound::{BITE, BLEED, CHANNELS, CROOKED};

use crate::organ::Organ;
use crate::tuning::STEP;
use crate::vitals::*;

/// What a body does right now.
pub(crate) struct Now {
    /// 0 animal, 1 person, 2 undead.
    pub(crate) kind: u32,
    /// 0 still, 1 walking, 2 sprinting.
    pub(crate) effort: f32,
    /// 0 awake, 1 on the floor, 2 in bed.
    pub(crate) rest: u32,
    pub(crate) pressing: bool,
    pub(crate) speed: f32,
    pub(crate) no_air: bool,
    /// Seconds from the last bite to death by the zombie infection.
    pub(crate) rotting: f32,
}

pub(crate) struct Body<'a> {
    pub(crate) now: Now,
    pub(crate) organs: Vec<(Organ, usize)>,
    /// For each region the next one towards the torso, or -1.
    pub(crate) inner: &'a [f32],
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
    /// Share of the bleeding that gets past a pressing hand.
    pub(crate) pressed: f32,
}

/// What all wounds and organs cost the body during this step.
pub(crate) struct Toll {
    pub(crate) loss: f32,
    pub(crate) ache: f32,
    pub(crate) fever: f32,
}

impl Body<'_> {
    /// Average damage of all organs of a kind; 0 when the body has none.
    pub(crate) fn average(&self, wanted: Organ) -> f32 {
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
        if self.now.kind == 2 {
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
        let pressure = self.pressure();
        self.breathe(pressure);
        let pain_before = self.v[PAIN];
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

    /// Food, water and sleep decide how fast a body mends.
    fn care(&self) -> Care {
        let v = &*self.v;
        let fed = (1.2 - 0.5 * v[PROTEIN] - 0.25 * v[CARBS] - 0.2 * v[VITAMINS]).max(0.3);
        let rested = match self.now.rest {
            0 => 1.0 - 0.5 * v[SLEEP],
            1 => 2.0,
            _ => 6.0,
        };
        Care { fed, rested, heal: self.now.speed * fed * rested * STEP, pressed: if self.now.pressing { 0.5 } else { 1.0 } }
    }
}
