//! What each wound does during one step: it bleeds, festers, hurts and closes.

use rhc_core::wound::{
    let_through, BANDAGE, BITE, BLEED, BONE, CHANNELS, CROOKED, INFECTION, LOST, MUSCLE, OPEN, PLUGGED, ROT, SPLINT, STUCK, STUMP_LOSS,
    TOURNIQUET, WITHER, WOUND_LOSS,
};

use crate::body::{Body, Care, Toll};
use crate::tuning::{
    BANDAGE_AGES, BANDAGE_HEALS, BANDAGE_OLD, BANDAGE_SOAKS, BONE_MENDS, CLOSES, CLOSES_PRESSED, CLOT, GERMS_FOUGHT, GERMS_GROW,
    SPLINT_MENDS, SPLINT_OFF, STARVES, STEP, TOURNIQUET_HARMS, TOURNIQUET_HOLDS,
};

/// How fast each layer heals; a bruise changes its colour for days.
const HEALS: [(usize, f32); 7] = [(0, 0.0004), (1, 0.002), (2, 0.002), (3, 0.001), (BITE, 0.0015), (MUSCLE, 0.0015), (BONE, BONE_MENDS)];
/// The same for the end of a limb.
const STUMP_HEALS: f32 = 0.0006;

impl Body<'_> {
    pub(crate) fn live_with_wounds(&mut self, care: &Care, toll: &mut Toll) {
        for region in 0..self.inner.len() {
            let tied = self.tied(region);
            let own = &mut self.wounds[region * CHANNELS..][..CHANNELS];
            if own[TOURNIQUET] > 0.0 {
                own[TOURNIQUET] = (own[TOURNIQUET] + STEP / TOURNIQUET_HOLDS).min(1.0);
            }
            if tied > TOURNIQUET_HARMS && own[LOST] == 0.0 {
                own[MUSCLE] = (own[MUSCLE] + STARVES * STEP).min(1.0);
            }
            if own[SPLINT] > 0.0 && own[BONE] < SPLINT_OFF {
                own[SPLINT] = 0.0;
            }
            let closes = if self.now.pressing || own[BANDAGE] > BANDAGE_OLD { CLOSES_PRESSED } else { CLOSES };
            // Nothing gets past a tourniquet.
            let past = if tied > 0.0 { 0.0 } else { care.pressed * let_through(own[BANDAGE]) };
            bleed(own, past, closes, toll);
            wear_out(own);
            if own[LOST] > 0.0 {
                if own[BLEED] == 0.0 {
                    // At half the stump has grown over; what is gone stays gone.
                    own[LOST] = (own[LOST] - STUMP_HEALS * care.heal).max(0.5);
                }
                continue;
            }
            let germs = own[INFECTION];
            fester(own, care);
            toll.fever = toll.fever.max(own[INFECTION]).max(0.7 * own[WITHER]);
            own[MUSCLE] = own[MUSCLE].max(0.8 * own[ROT]).max(0.9 * own[WITHER]);
            toll.ache += 0.5 * germs + 0.4 * own[ROT] + 0.5 * own[WITHER] + 0.4 * own[STUCK];
            toll.ache += 0.08 * own[0]
                + 0.2 * own[1].max(own[2]).max(own[BITE])
                + 0.4 * own[3]
                + 0.2 * own[MUSCLE]
                + if own[BONE] >= 0.5 { 0.5 * own[BONE] } else { 0.0 };
            if own[BONE] >= 1.0 && own[SPLINT] == 0.0 {
                // Without a splint a broken bone sets crooked.
                own[CROOKED] = own[CROOKED].max(0.5);
            }
            if own[BLEED] < 0.05 && own[STUCK] == 0.0 {
                close(own, care.heal * (1.0 + BANDAGE_HEALS * own[BANDAGE]));
                if own[SPLINT] > 0.0 {
                    own[BONE] = (own[BONE] - BONE_MENDS * SPLINT_MENDS * care.heal).max(0.0);
                }
            }
        }
    }
}

fn wear_out(own: &mut [f32]) {
    if own[BANDAGE] > 0.0 {
        own[BANDAGE] = (own[BANDAGE] - (BANDAGE_SOAKS * own[BLEED] + BANDAGE_AGES) * STEP).max(0.01);
    }
}

fn bleed(own: &mut [f32], pressed: f32, closes: f32, toll: &mut Toll) {
    let lost = own[LOST] > 0.0;
    // Whatever sticks in a wound also plugs it.
    let plug = if own[STUCK] >= 1.0 { PLUGGED } else { 1.0 };
    toll.loss += own[BLEED] * pressed * plug * if lost { STUMP_LOSS } else { WOUND_LOSS };
    toll.ache += own[BLEED] * if lost { 1.2 } else { 0.1 };
    if own[BLEED] > 0.0 {
        own[BLEED] = (own[BLEED] - CLOT * (closes - own[BLEED]).max(0.0) * STEP).max(0.0);
        if own[BLEED] < 0.01 {
            own[BLEED] = 0.0;
        }
    }
}

fn fester(own: &mut [f32], care: &Care) {
    let open = OPEN.iter().map(|&c| own[c]).fold(0.0, f32::max);
    let germs = own[INFECTION];
    own[INFECTION] = (germs
        + germs
            * (GERMS_GROW * if own[BANDAGE] > BANDAGE_OLD { let_through(own[BANDAGE]) } else { 1.0 } * open.max(0.7 * own[STUCK])
                - GERMS_FOUGHT * care.fed * care.rested.min(2.0) * care.boost)
            * (1.0 - germs)
            * STEP)
        .clamp(0.0, 0.999);
    if own[INFECTION] < 0.005 {
        own[INFECTION] = 0.0;
    }
}

fn close(own: &mut [f32], heal: f32) {
    let heal = heal * (1.0 - 2.0 * own[INFECTION]).max(0.0) * (1.0 - own[ROT].max(own[WITHER]));
    for (channel, rate) in HEALS {
        own[channel] = (own[channel] - rate * heal).max(0.0);
    }
}
