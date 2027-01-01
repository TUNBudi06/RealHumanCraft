//! What each wound does during one step: it bleeds, festers, hurts and closes.

use rhc_core::wound::{
    let_through, BANDAGE, BITE, BLEED, BONE, CAST, CHANNELS, CROOKED, CUT_SKIN, DISLOCATED, INFECTION, LOOSE, LOST, MUSCLE, NUMBNESS, OPEN, PLUGGED, ROT,
    SALVE, SEAM, SLACK, SPLINT, STUCK, STUMP_LOSS, TIGHT, TOURNIQUET, WITHER, WOUND_LOSS,
};

use crate::body::{Body, Care, Toll};
use crate::tuning::{
    BANDAGE_AGES, BANDAGE_HEALS, BANDAGE_OLD, BANDAGE_SOAKS, BONE_MENDS, CAST_MENDS, CAST_SOOTHES, CAST_WHOLE, CLOSES, CLOSES_PRESSED, CLOT, DISLOCATED_ACHES, GERMS_FOUGHT,
    GERMS_GROW, LOOSE_ACHES, LOOSE_MENDS,
    NUMBED_LASTS, NUMBED_SOOTHES,
    REOPENED_BLEED, REOPENED_CUT, SALVE_LASTS, SALVE_SOOTHES, SEAM_STRAINS, SPLINT_MENDS, SPLINT_OFF, STARVES, STEP, STRANGLED_MOST, STRANGLES, TOURNIQUET_HARMS,
    TOURNIQUET_HOLDS,
};

/// How fast each layer heals; a bruise changes its colour for days.
const HEALS: [(usize, f32); 7] = [(0, 0.0004), (1, 0.002), (2, 0.002), (3, 0.001), (BITE, 0.0015), (MUSCLE, 0.0015), (BONE, BONE_MENDS)];
/// The same for the end of a limb.
const STUMP_HEALS: f32 = 0.0006;

impl Body<'_> {
    pub(crate) fn live_with_wounds(&mut self, care: &Care, toll: &mut Toll) {
        for region in 0..self.inner.len() {
            let tied = self.tied(region);
            let strangled = self.strangled(region);
            let strains = self.now.effort >= 2.0 || self.now.works;
            let own = &mut self.wounds[region * CHANNELS..][..CHANNELS];
            if own[TOURNIQUET] > 0.0 {
                own[TOURNIQUET] = (own[TOURNIQUET] + STEP / TOURNIQUET_HOLDS).min(1.0);
            }
            if tied.is_some_and(|(on, _)| on > TOURNIQUET_HARMS) && own[LOST] == 0.0 {
                own[MUSCLE] = (own[MUSCLE] + STARVES * STEP).min(1.0);
            }
            if own[TOURNIQUET] == 0.0 {
                own[SLACK] = 0.0;
            }
            if own[BANDAGE] == 0.0 {
                own[TIGHT] = 0.0;
            }
            if strangled > 0.0 && own[LOST] == 0.0 {
                own[MUSCLE] = own[MUSCLE].max((own[MUSCLE] + STRANGLES * strangled * STEP).min(STRANGLED_MOST));
                toll.ache += 0.3 * strangled * (1.0 - NUMBED_SOOTHES * own[NUMBNESS]);
            }
            strain(own, strains);
            if own[BONE] < SPLINT_OFF && own[LOOSE] == 0.0 {
                own[SPLINT] = 0.0;
                own[CAST] = 0.0;
            }
            // How much faster a held bone mends than a bare one would need: none without a splint or a cast.
            let holds = if own[CAST] > CAST_WHOLE {
                CAST_MENDS
            } else if own[SPLINT] > 0.0 || own[CAST] > 0.0 {
                SPLINT_MENDS
            } else {
                0.0
            };
            if own[SALVE] > 0.0 {
                own[SALVE] = (own[SALVE] - STEP / SALVE_LASTS).max(0.0);
                if own[SALVE] < 0.01 || own[3] == 0.0 {
                    own[SALVE] = 0.0;
                }
            }
            let closes = if self.now.pressing || own[BANDAGE] > BANDAGE_OLD { CLOSES_PRESSED } else { CLOSES };
            // Nothing gets past a tourniquet that is tight enough.
            let past = tied.map_or(care.pressed * let_through(own[BANDAGE]), |(_, slack)| slack);
            own[NUMBNESS] = (own[NUMBNESS] - STEP / NUMBED_LASTS - care.reverses).max(0.0);
            // All that this place hurts from here on is dulled by what was injected into it.
            let felt = 1.0 - NUMBED_SOOTHES * own[NUMBNESS];
            let before = toll.ache;
            bleed(own, past, closes, toll);
            wear_out(own);
            // A joint that was put back holds again with rest or in a splint; hard use without one stops that.
            if own[LOOSE] > 0.0 && (holds > 0.0 || !strains) {
                let held = holds.max(1.0);
                own[LOOSE] = (own[LOOSE] - LOOSE_MENDS * held * care.heal).max(0.0);
            }
            toll.ache += DISLOCATED_ACHES * own[DISLOCATED] + LOOSE_ACHES * own[LOOSE];
            if own[LOST] > 0.0 {
                toll.ache = before + (toll.ache - before) * felt;
                own[DISLOCATED] = 0.0;
                own[LOOSE] = 0.0;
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
                + 0.4 * own[3] * (1.0 - SALVE_SOOTHES * own[SALVE])
                + 0.2 * own[MUSCLE]
                + if own[BONE] >= 0.5 { 0.5 * own[BONE] * if own[CAST] > CAST_WHOLE { CAST_SOOTHES } else { 1.0 } } else { 0.0 };
            toll.ache = before + (toll.ache - before) * felt;
            if own[BONE] >= 1.0 && holds == 0.0 {
                // Without a splint a broken bone sets crooked.
                own[CROOKED] = own[CROOKED].max(0.5);
            }
            if own[BLEED] < 0.05 && own[STUCK] == 0.0 {
                close(own, care.heal * (1.0 + BANDAGE_HEALS * own[BANDAGE]));
                own[BONE] = (own[BONE] - BONE_MENDS * holds * care.heal).max(0.0);
            }
        }
    }
}

/// Weak stitches give way bit by bit under strain, and once the cut has closed they no longer matter.
fn strain(own: &mut [f32], strains: bool) {
    if own[CUT_SKIN] == 0.0 {
        own[SEAM] = 0.0;
    } else if own[SEAM] > 0.0 && strains {
        own[SEAM] += SEAM_STRAINS * STEP;
        if own[SEAM] >= 1.0 {
            own[SEAM] = 0.0;
            own[CUT_SKIN] = own[CUT_SKIN].max(REOPENED_CUT);
            own[BLEED] = own[BLEED].max(REOPENED_BLEED);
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
    if germs > 0.0 {
        own[INFECTION] = (own[INFECTION] - care.kills).max(0.0);
    }
    if own[INFECTION] < 0.005 {
        own[INFECTION] = 0.0;
    }
}

fn close(own: &mut [f32], heal: f32) {
    let heal = heal * (1.0 - 2.0 * own[INFECTION]).max(0.0) * (1.0 - own[ROT].max(own[WITHER]));
    for (channel, rate) in HEALS {
        // Salve doubles how fast a burn closes; as it wears thin, less.
        let salved = if channel == 3 { 1.0 + (2.0 * own[SALVE]).min(1.0) } else { 1.0 };
        own[channel] = (own[channel] - rate * salved * heal).max(0.0);
    }
}
