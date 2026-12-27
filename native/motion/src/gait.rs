//! How someone gets about with the arms and legs they have left: which way, how fast, how high and with how much
//! strength. The server moves people by it, and `hobble` shows it.

use crate::tuning::*;

/// Floats of a question and of its answer; must match Gait.java.
pub const GAIT_IN: usize = 23;
pub const GAIT_OUT: usize = 8;

/// The numbers are those of Gait.Way in Java.
#[derive(Clone, Copy, PartialEq, Eq, PartialOrd, Debug, Default)]
pub enum Way {
    /// On both legs, limping as much as they hurt.
    #[default]
    Walk,
    /// On the only leg that is left.
    Hop,
    /// The same with a crutch.
    Crutch,
    /// On the belly, pulled by the arms.
    Crawl,
    /// On the belly without arms: the body pushes itself.
    Push,
    /// Nothing is left to move with.
    Still,
}

impl Way {
    pub fn read(x: f32) -> Way {
        [Way::Walk, Way::Hop, Way::Crutch, Way::Crawl, Way::Push, Way::Still][(x as usize).min(5)]
    }
}

/// One leg: whether thigh and shin are gone, then bone, muscle and the worst of what only hurts.
struct Leg<'a>(&'a [f32]);

impl Leg<'_> {
    fn gone(&self) -> bool {
        self.0[0] > 0.0 || self.0[1] > 0.0
    }
    /// 0 for a sound leg, 1 for one that carries nobody.
    fn bad(&self, feels: f32) -> f32 {
        let bone = if self.0[2] >= BROKEN { 0.6 + 0.4 * self.0[2] } else { 0.5 * self.0[2] };
        if self.gone() {
            1.0
        } else {
            bone.max(TORN * self.0[3]).max(SORE * self.0[4] * feels).clamp(0.0, 1.0)
        }
    }
}

/// One arm: upper arm gone, forearm gone, and how badly the rest is hurt.
struct Arm<'a>(&'a [f32]);

impl Arm<'_> {
    fn works(&self) -> bool {
        self.0[0] == 0.0 && self.0[1] == 0.0
    }
    fn strength(&self) -> f32 {
        if self.works() {
            1.0 - 0.6 * self.0[2].clamp(0.0, 1.0)
        } else {
            0.0
        }
    }
}

/// Right leg (5), left leg (5), right arm (3), left arm (3), then: spine cut below the arms, spine cut at the neck, the
/// hand with a crutch (0 none, 1 right, 2 left), how much pain gets through, whether pain means nothing to it, the hand
/// that is used to work (0 right, 1 left) and how far the other one has learnt it. The answer is written in front:
/// way, right leg, left leg, speed, jump and how strong and how sure the working hand is.
pub fn gait(b: &mut [f32]) -> Option<usize> {
    let input: [f32; GAIT_IN] = b.get(..GAIT_IN)?.try_into().ok()?;
    let answer = answer(&input);
    b.get_mut(..GAIT_OUT)?.copy_from_slice(&answer);
    Some(GAIT_OUT)
}

fn answer(b: &[f32; GAIT_IN]) -> [f32; GAIT_OUT] {
    let (legs, arms) = ([Leg(&b[..5]), Leg(&b[5..10])], [Arm(&b[10..13]), Arm(&b[13..16])]);
    let (dead, neck, undead) = (b[16] > 0.0, b[17] > 0.0, b[20] > 0.0);
    let feels = if undead { 0.0 } else { b[19].clamp(0.0, 1.0) };
    let bad: [f32; 2] = std::array::from_fn(|i| if dead || neck { 1.0 } else { legs[i].bad(feels) });
    let crutch = b[18] as usize;
    let supported = crutch > 0 && arms[crutch.min(2) - 1].works();
    let way = way(&legs, bad, arms.iter().any(Arm::works), dead, neck, undead, supported);
    let (worst, other) = (bad[0].max(bad[1]), bad[0].min(bad[1]));
    let limps = 1.0 - LIMPS * worst - LIMPS_TOO * other;
    let (speed, jump) = match way {
        Way::Walk => (limps, 1.0 - LIMP_JUMPS * worst),
        Way::Hop => (HOPS, HOP_JUMPS),
        Way::Crutch => (CRUTCHES.max(limps), HOP_JUMPS),
        Way::Crawl if arms.iter().all(Arm::works) => (CRAWLS, 0.0),
        Way::Crawl => (CRAWLS * ONE_ARMED, 0.0),
        Way::Push => (PUSHES, 0.0),
        Way::Still => (0.0, 0.0),
    };
    let (strength, sure) = hands(&arms, b[21] as usize, b[22].clamp(0.0, 1.0));
    [way as u32 as f32, bad[0], bad[1], speed, jump, strength, sure, f32::from(way >= Way::Crawl)]
}

fn way(legs: &[Leg; 2], bad: [f32; 2], arm: bool, dead: bool, neck: bool, undead: bool, supported: bool) -> Way {
    let useless = bad.map(|b| b >= USELESS);
    if neck || dead && !arm {
        return Way::Still;
    }
    if dead || useless[0] && useless[1] {
        return if arm {
            Way::Crawl
        } else if legs.iter().all(|l| l.0[0] > 0.0) {
            Way::Still
        } else {
            Way::Push
        };
    }
    let gone = legs[0].gone() || legs[1].gone();
    if gone && undead {
        // The dead don't learn to hop.
        return if arm { Way::Crawl } else { Way::Push };
    }
    if supported && bad[0].max(bad[1]) > 0.3 {
        Way::Crutch
    } else if gone {
        Way::Hop
    } else {
        Way::Walk
    }
}

/// How strong a blow of the working hand is, and how steady. When the usual one is gone the other takes over, badly at first.
fn hands(arms: &[Arm; 2], usual: usize, learnt: f32) -> (f32, f32) {
    let (own, other) = (arms[usual.min(1)].strength(), arms[1 - usual.min(1)].strength());
    if own > 0.0 {
        // The other arm helps to balance and to hold.
        (own * (0.75 + 0.25 * other), own)
    } else {
        let skill = OTHER_HAND + (1.0 - OTHER_HAND) * learnt;
        (other * skill * 0.75, other * skill)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn ask(change: &[(usize, f32)]) -> (Way, [f32; GAIT_OUT]) {
        let mut b = [0.0; GAIT_IN];
        b[19] = 1.0;
        change.iter().for_each(|(i, x)| b[*i] = *x);
        gait(&mut b).unwrap();
        (Way::read(b[0]), b[..GAIT_OUT].try_into().unwrap())
    }

    #[test]
    fn everyone_gets_about_with_what_is_left() {
        let (way, sound) = ask(&[]);
        assert!(way == Way::Walk && sound[3] == 1.0 && sound[4] == 1.0 && sound[5] == 1.0);
        let sore = ask(&[(4, 0.8)]).1;
        let broken = ask(&[(2, 0.9)]).1;
        assert!(sore[3] < 0.9 && broken[3] < sore[3] && broken[3] > 0.2 && broken[1] > 0.8 && broken[2] == 0.0);
        assert!(ask(&[(4, 0.8), (19, 0.1)]).1[3] > sore[3], "a painkiller helps");
        assert!(ask(&[(4, 0.8), (20, 1.0)]).1[3] == 1.0, "the dead feel nothing");
        assert_eq!(ask(&[(1, 1.0)]).0, Way::Hop);
        assert_eq!(ask(&[(1, 1.0), (18, 2.0)]).0, Way::Crutch);
        assert_eq!(ask(&[(1, 1.0), (18, 2.0), (14, 1.0)]).0, Way::Hop, "a crutch needs a hand");
        assert_eq!(ask(&[(1, 1.0), (20, 1.0)]).0, Way::Crawl);
        assert_eq!(ask(&[(0, 1.0), (5, 1.0)]).0, Way::Crawl);
        assert_eq!(ask(&[(2, 1.0), (7, 1.0)]).0, Way::Crawl);
        assert_eq!(ask(&[(16, 1.0)]).0, Way::Crawl);
        assert_eq!(ask(&[(1, 1.0), (6, 1.0), (10, 1.0), (13, 1.0)]).0, Way::Push);
        assert_eq!(ask(&[(0, 1.0), (5, 1.0), (10, 1.0), (13, 1.0)]).0, Way::Still);
        assert_eq!(ask(&[(17, 1.0)]).0, Way::Still);
        assert!(ask(&[(1, 1.0), (18, 2.0)]).1[3] > ask(&[(1, 1.0)]).1[3]);
    }

    #[test]
    fn losing_the_usual_hand_costs_more_until_the_other_has_learnt() {
        let (own, other) = (ask(&[(11, 1.0)]).1, ask(&[(14, 1.0)]).1);
        assert!(own[5] < other[5] && own[6] < other[6]);
        let learnt = ask(&[(11, 1.0), (22, 1.0)]).1;
        assert!(learnt[5] > own[5] && (learnt[5] - other[5]).abs() < 0.01);
        assert_eq!(ask(&[(11, 1.0), (14, 1.0)]).1[5], 0.0);
        assert!(ask(&[(14, 1.0), (21, 1.0)]).1[5] < ask(&[(11, 1.0), (21, 1.0)]).1[5], "left-handed people are the other way round");
    }
}
