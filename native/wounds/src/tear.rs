//! Tearing a part off someone held, by hand. A joint gives first, then the muscle and the skin tear; what is cut,
//! broken or rotten gives sooner, a struggling body holds out longer, and a head only comes off a neck already
//! ruined, or in very strong hands. Each pull is one call.

/// Numbers Java sends, in this order.
pub const TEAR_IN: usize = 14;
/// How far it is torn now (0 to 1), 1 if it comes off, how far the joint is out, bleeding and pain to add, 1 if it
/// kills.
pub const TEAR_OUT: usize = 6;

/// How the region comes off, as in sever.rs.
const LIMB: f32 = 1.0;
const HAND: f32 = 2.0;
const NECK: f32 = 3.0;
const HEAD: f32 = 5.0;

/// The pull of a grown person with both hands, in the units of a region's strength.
const PULL: f32 = 10.0;
/// With one hand only.
const ONE_HAND: f32 = 0.55;
/// Share of what holds a region together that a pull must beat before anything gives.
const FIRST: f32 = 0.35;
/// Of the rest, how much one pull tears.
const EACH: f32 = 0.9;
/// How much bone counts when the pull is at a joint, not through the bone.
const BONE: f32 = 0.6;
/// A neck holds the head on many times harder than a joint holds a limb.
const NECK_HOLDS: f32 = 4.5;
const HEAD_HOLDS: f32 = 5.0;
/// What makes it give sooner: cut, broken, out of joint, rotten.
const CUT: f32 = 0.6;
const BROKEN: f32 = 0.5;
const OUT: f32 = 0.4;
const ROT: f32 = 0.5;
/// A body that fights back holds out longer.
const FIGHTS: f32 = 0.3;
/// The joint comes out before the rest tears, and it bleeds once the skin goes.
const JOINT_FIRST: f32 = 1.4;
const SKIN_GOES: f32 = 0.45;
const BLEEDS: f32 = 0.35;

struct Ask<'a>(&'a [f32]);

impl Ask<'_> {
    fn comes(&self) -> f32 {
        self.0[0]
    }
    /// What holds the region together: skin, muscle, bone.
    fn holds(&self) -> f32 {
        let (skin, muscle, bone) = (self.0[1].max(0.0), self.0[2].max(0.0), self.0[3].max(0.0));
        skin + muscle + BONE * bone
    }
    fn share(&self, i: usize) -> f32 {
        self.0[i].clamp(0.0, 1.0)
    }
}

/// Reads TEAR_IN numbers and writes TEAR_OUT; returns the numbers written.
pub fn tear(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let input = input.get(..TEAR_IN)?;
    let out = out.get_mut(..TEAR_OUT)?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let ask = Ask(input);
    let (cut, broken, out_of_joint, so_far) = (ask.share(4), ask.share(5), ask.share(6), ask.share(7));
    let (strength, hands, fights, rot, roll) = (input[8].clamp(0.0, 3.0), input[9], ask.share(10), ask.share(12), ask.share(13));
    out.fill(0.0);
    out[0] = so_far;
    out[2] = out_of_joint;
    let comes = ask.comes();
    if ![LIMB, HAND, NECK, HEAD].contains(&comes) || hands < 1.0 {
        return Some(TEAR_OUT);
    }
    let mut holds = ask.holds() * input[11].clamp(0.2, 5.0);
    holds *= match comes {
        NECK => NECK_HOLDS,
        HEAD => HEAD_HOLDS,
        _ => 1.0,
    };
    holds *= (1.0 - CUT * cut) * (1.0 - BROKEN * broken) * (1.0 - OUT * out_of_joint) * (1.0 - ROT * rot);
    holds *= 1.0 + FIGHTS * fights;
    let pull = PULL * strength * if hands >= 2.0 { 1.0 } else { ONE_HAND } * (0.85 + 0.3 * roll);
    let gives = (pull - FIRST * holds).max(0.0) / ((1.0 - FIRST) * holds).max(0.1) * EACH;
    let now = (so_far + gives).min(1.0);
    out[0] = now;
    out[1] = f32::from(now >= 1.0);
    out[2] = out_of_joint.max((now * JOINT_FIRST).min(1.0));
    out[3] = if now > SKIN_GOES { BLEEDS * (now - so_far.max(SKIN_GOES)) / (1.0 - SKIN_GOES) } else { 0.0 };
    // Every pull hurts, the more the further it has gone.
    out[4] = if gives > 0.0 || pull > 0.0 { 0.15 + 0.5 * now } else { 0.0 };
    out[5] = f32::from(now >= 1.0 && (comes == NECK || comes == HEAD));
    Some(TEAR_OUT)
}

#[cfg(test)]
mod tests {
    use super::*;

    /// A grown person's region, pulled with both hands by someone as strong, with an even roll.
    fn part(comes: f32, skin: f32, muscle: f32, bone: f32) -> [f32; TEAR_IN] {
        let mut a = [0.0; TEAR_IN];
        (a[0], a[1], a[2], a[3], a[8], a[9], a[11], a[13]) = (comes, skin, muscle, bone, 1.0, 2.0, 1.0, 0.5);
        a
    }

    fn pulls(mut a: [f32; TEAR_IN]) -> (u32, [f32; TEAR_OUT]) {
        let mut out = [0.0; TEAR_OUT];
        for n in 1..=40 {
            assert_eq!(tear(&a, &mut out), Some(TEAR_OUT));
            (a[6], a[7]) = (out[2], out[0]);
            if out[1] > 0.0 {
                return (n, out);
            }
        }
        (99, out)
    }

    const FOREARM: (f32, f32, f32) = (2.0, 5.0, 6.0);
    const THIGH: (f32, f32, f32) = (2.5, 10.0, 12.0);
    const NECK_PARTS: (f32, f32, f32) = (1.5, 3.0, 5.0);

    #[test]
    fn a_forearm_takes_a_few_pulls_a_thigh_more_and_a_fresh_neck_never() {
        let (forearm, last) = pulls(part(HAND, FOREARM.0, FOREARM.1, FOREARM.2));
        let (thigh, _) = pulls(part(LIMB, THIGH.0, THIGH.1, THIGH.2));
        let (neck, _) = pulls(part(NECK, NECK_PARTS.0, NECK_PARTS.1, NECK_PARTS.2));
        assert!((2..=3).contains(&forearm) && thigh > forearm && thigh < 12 && neck == 99, "{forearm} {thigh} {neck}");
        assert!(last[3] > 0.0 && last[2] == 1.0 && last[5] == 0.0, "{last:?}");
    }

    #[test]
    fn the_joint_goes_first_and_bleeding_only_once_the_skin_tears() {
        let mut out = [0.0; TEAR_OUT];
        tear(&part(LIMB, THIGH.0, THIGH.1, THIGH.2), &mut out).unwrap();
        assert!(out[0] > 0.0 && out[0] < SKIN_GOES && out[2] > out[0] && out[3] == 0.0 && out[4] > 0.0, "{out:?}");
    }

    #[test]
    fn what_is_cut_broken_or_rotten_gives_sooner_and_a_fight_holds_out() {
        let (usual, _) = pulls(part(LIMB, THIGH.0, THIGH.1, THIGH.2));
        let mut weak = part(LIMB, THIGH.0, THIGH.1, THIGH.2);
        (weak[4], weak[5], weak[12]) = (0.6, 1.0, 0.5);
        let mut fights = part(LIMB, THIGH.0, THIGH.1, THIGH.2);
        fights[10] = 1.0;
        let mut one = part(HAND, FOREARM.0, FOREARM.1, FOREARM.2);
        one[9] = 1.0;
        assert!(pulls(weak).0 < usual && pulls(fights).0 > usual && pulls(one).0 > pulls(part(HAND, FOREARM.0, FOREARM.1, FOREARM.2)).0);
    }

    #[test]
    fn a_ruined_neck_or_very_strong_hands_take_the_head_and_that_kills() {
        let mut ruined = part(NECK, NECK_PARTS.0, NECK_PARTS.1, NECK_PARTS.2);
        (ruined[4], ruined[5], ruined[12]) = (1.0, 1.0, 1.0);
        let (n, out) = pulls(ruined);
        assert!(n < 20 && out[5] == 1.0, "{n} {out:?}");
        let mut strong = part(HEAD, NECK_PARTS.0, NECK_PARTS.1, NECK_PARTS.2);
        strong[8] = 3.0;
        assert_eq!(pulls(strong).1[5], 1.0);
        assert_eq!(pulls(part(HEAD, NECK_PARTS.0, NECK_PARTS.1, NECK_PARTS.2)).0, 99);
    }

    #[test]
    fn the_trunk_and_empty_hands_tear_nothing_and_nonsense_is_refused() {
        let mut out = [0.0; TEAR_OUT];
        tear(&part(0.0, 2.0, 5.0, 8.0), &mut out).unwrap();
        assert_eq!(out[0], 0.0);
        let mut none = part(HAND, FOREARM.0, FOREARM.1, FOREARM.2);
        none[9] = 0.0;
        tear(&none, &mut out).unwrap();
        assert_eq!(out[0], 0.0);
        none[1] = f32::NAN;
        assert!(tear(&none, &mut out).is_none() && tear(&none[..3], &mut out).is_none());
    }
}
