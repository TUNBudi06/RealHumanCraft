//! Who a villager is: seven traits, an age and what it likes, drawn once from the number it was born with. The same
//! number always gives the same person, so a world made before this knew them gets them as they would have been.

/// The number, 1 for a woman, 1 for a child, how many names and how many likes there are to pick from.
pub const FOLK_IN: usize = 5;
/// Seven traits from 0 to 100 (brave, kind, diligent, sociable, curious, calm, honest), the age in years, the name
/// and the like picked.
pub const FOLK_OUT: usize = 10;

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
