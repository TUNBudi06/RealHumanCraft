//! Who a villager is: seven traits, an age and what it likes, drawn once from the number it was born with. The same
//! number always gives the same person, so a world made before this knew them gets them as they would have been.

/// The number, 1 for a woman, 1 for a child, how many names and how many likes there are to pick from.
pub const FOLK_IN: usize = 5;
/// Seven traits from 0 to 100 (brave, kind, diligent, sociable, curious, calm, honest), the age in years, the name
/// and the like picked.
pub const FOLK_OUT: usize = 10;

/// Hours of game time passed, what it is doing (below), then flags, then the seven needs as they were: hunger, thirst,
/// tiredness, dirt, loneliness, fear and how unwell it is, each from 0 (fine) to 1 (it can think of nothing else).
pub const NEEDS_IN: usize = 10;
pub const NEEDS: usize = 7;

pub const IDLE: f32 = 0.0;
pub const WORK: f32 = 1.0;
pub const SLEEP: f32 = 2.0;
pub const PANIC: f32 = 3.0;

/// Others are near to talk to.
pub const COMPANY: u32 = 1;
/// In the rain or in water: it drinks and is washed.
pub const WET: u32 = 2;
/// A danger is near.
pub const DANGER: u32 = 4;

/// What a day does to each need, per game hour: hunger, thirst, tiredness awake and at work, rest when asleep, dirt
/// at work, loneliness alone, how fast company and calm take it back.
const HUNGERS: f32 = 0.05;
const THIRSTS: f32 = 0.07;
const TIRES: f32 = 0.04;
const WORK_TIRES: f32 = 0.08;
const RESTS: f32 = 0.16;
const DIRTIES: f32 = 0.05;
const LONELY: f32 = 0.04;
const TALKED: f32 = 0.3;
const CALMS: f32 = 0.35;

/// The needs after so long. Writes NEEDS; how unwell it is comes straight from the body (the last input).
pub fn needs(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let input: [f32; NEEDS_IN] = input.get(..NEEDS_IN)?.try_into().ok()?;
    let out = out.get_mut(..NEEDS)?;
    if !input.iter().all(|f| f.is_finite()) || !(0.0..=48.0).contains(&input[0]) {
        return None;
    }
    let (hours, doing, flags) = (input[0], input[1], input[2] as u32);
    let was = &input[3..];
    let wet = flags & WET != 0;
    let working = doing == WORK;
    let asleep = doing == SLEEP;
    let hunger = was[0] + HUNGERS * hours * if asleep { 0.5 } else { 1.0 };
    let thirst = if wet { 0.0 } else { was[1] + THIRSTS * hours * if asleep { 0.5 } else { 1.0 } };
    let tired = if asleep { was[2] - RESTS * hours } else { was[2] + hours * if working { WORK_TIRES } else { TIRES } };
    let dirt = if wet { was[3] - 2.0 * hours } else { was[3] + if working { DIRTIES * hours } else { 0.0 } };
    let lonely = if flags & COMPANY != 0 { was[4] - TALKED * hours } else if asleep { was[4] } else { was[4] + LONELY * hours };
    let fear = if flags & DANGER != 0 || doing == PANIC { 1.0 } else { was[5] - CALMS * hours };
    for (o, v) in out.iter_mut().zip([hunger, thirst, tired, dirt, lonely, fear, was[6]]) {
        *o = v.clamp(0.0, 1.0);
    }
    Some(NEEDS)
}

/// A number from 0 to `count - 1` that stays the same for this seed and question.
fn pick(seed: i64, which: i64, count: i64) -> i64 {
    let mut x = (seed as u64) ^ (which as u64).wrapping_mul(0x9E37_79B9_7F4A_7C15);
    x ^= x >> 33;
    x = x.wrapping_mul(0xff51_afd7_ed55_8ccd);
    x ^= x >> 33;
    x = x.wrapping_mul(0xc4ce_b9fe_1a85_ec53);
    x ^= x >> 33;
    (x % count.max(1) as u64) as i64
}

/// Writes FOLK_OUT; None for nonsense.
pub fn folk(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let [seed, woman, child, names, likes]: [f32; FOLK_IN] = input.get(..FOLK_IN)?.try_into().ok()?;
    let out = out.get_mut(..FOLK_OUT)?;
    if !input.iter().all(|f| f.is_finite()) || names < 1.0 || likes < 1.0 {
        return None;
    }
    let seed = seed as i64 * 2 + i64::from(woman > 0.5);
    for (i, trait_) in out[..7].iter_mut().enumerate() {
        // Most people are somewhere in the middle: the mean of three draws.
        let sum: i64 = (0..3).map(|k| pick(seed, 10 + i as i64 * 3 + k, 101)).sum();
        *trait_ = (sum / 3) as f32;
    }
    out[7] = if child > 0.5 {
        (4 + pick(seed, 40, 9)) as f32
    } else {
        // Fewer of the old than of the young, none over 80.
        let a = pick(seed, 41, 63);
        let b = pick(seed, 42, 63);
        (18 + a.min(b)) as f32
    };
    out[8] = pick(seed, 43, names as i64) as f32;
    out[9] = pick(seed, 44, likes as i64) as f32;
    Some(FOLK_OUT)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn who(seed: f32, woman: f32, child: f32) -> [f32; FOLK_OUT] {
        let mut out = [0.0; FOLK_OUT];
        assert_eq!(folk(&[seed, woman, child, 40.0, 12.0], &mut out), Some(FOLK_OUT));
        out
    }

    fn after(hours: f32, doing: f32, flags: u32, was: [f32; 7]) -> [f32; NEEDS] {
        let mut input = vec![hours, doing, flags as f32];
        input.extend(was);
        let mut out = [0.0; NEEDS];
        assert_eq!(needs(&input, &mut out), Some(NEEDS));
        out
    }

    #[test]
    fn a_day_makes_them_hungry_and_tired_and_a_night_rests_them() {
        let fresh = [0.0; 7];
        let evening = after(14.0, WORK, COMPANY, fresh);
        assert!(evening[0] > 0.6 && evening[1] > 0.9 && evening[2] > 0.9 && evening[3] > 0.6, "{evening:?}");
        assert_eq!(evening[4], 0.0, "they worked among others");
        let morning = after(10.0, SLEEP, 0, evening);
        assert!(morning[2] == 0.0 && morning[0] > evening[0], "{morning:?}");
        let rained = after(0.5, IDLE, WET, evening);
        assert!(rained[1] == 0.0 && rained[3] < 0.1, "{rained:?}");
        let alone = after(12.0, IDLE, 0, fresh);
        assert!(alone[4] > 0.4, "{alone:?}");
        let scared = after(0.02, IDLE, DANGER, fresh);
        assert_eq!(scared[5], 1.0);
        assert!(after(3.0, IDLE, 0, scared)[5] == 0.0, "calm again");
        assert_eq!(after(1.0, IDLE, 0, [0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.7])[6], 0.7, "unwell as the body says");
        assert!(needs(&[99.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0], &mut [0.0; NEEDS]).is_none());
    }

    #[test]
    fn the_same_number_is_the_same_person_and_people_differ() {
        assert_eq!(who(12345.0, 1.0, 0.0), who(12345.0, 1.0, 0.0));
        let people: Vec<_> = (0..500).map(|s| who(s as f32 * 7919.0, (s % 2) as f32, 0.0)).collect();
        for t in 0..7 {
            let (lo, hi) = people.iter().fold((100.0f32, 0.0f32), |(lo, hi), p| (lo.min(p[t]), hi.max(p[t])));
            assert!(lo < 25.0 && hi > 75.0, "trait {t} from {lo} to {hi}");
            let mean = people.iter().map(|p| p[t]).sum::<f32>() / 500.0;
            assert!((mean - 50.0).abs() < 6.0, "trait {t} averages {mean}");
        }
        let ages: Vec<f32> = people.iter().map(|p| p[7]).collect();
        assert!(ages.iter().all(|a| (18.0..=80.0).contains(a)));
        let old = ages.iter().filter(|a| **a >= 60.0).count();
        let young = ages.iter().filter(|a| **a < 40.0).count();
        assert!(old > 5 && old < young, "{old} old, {young} young");
        assert!(people.iter().all(|p| p[8] < 40.0 && p[9] < 12.0));
        let names: std::collections::HashSet<i32> = people.iter().map(|p| p[8] as i32).collect();
        assert!(names.len() > 30, "only {} names used", names.len());
        assert!((0..100).all(|s| (4.0..=12.0).contains(&who(s as f32, 0.0, 1.0)[7])), "a child is a child");
        assert!(folk(&[1.0, 0.0, 0.0, 0.0, 3.0], &mut [0.0; FOLK_OUT]).is_none());
    }
}
