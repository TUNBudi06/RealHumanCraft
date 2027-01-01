//! An iron golem guarding its village: whom it goes for, and where it runs when a villager cries out. Those who hurt
//! villagers come first, and a cry it can't see the cause of still draws it, at a run.

/// Where the golem is (x y z), how many foes and how many cries follow.
pub const GUARD_HEAD: usize = 5;
/// Where (x y z), whether it is after a villager or a golem, whether the village holds it a villain, whether it is the
/// golem's target now.
pub const GUARD_FOE: usize = 6;
/// Where a villager was hurt (x y z), and how many ticks ago.
pub const GUARD_CRY: usize = 4;
/// The foe to go for (-1 none), whether to run somewhere (0 or 1), where (x y z), and how fast against its walk.
pub const GUARD_OUT: usize = 6;

/// How far it goes for an ordinary monster, for one after villagers, and hears a cry.
const MONSTERS: f32 = 16.0;
const DEFENDS: f32 = 32.0;
const HEARS: f32 = 48.0;
/// Ticks a cry still draws it.
const CRY_LASTS: f32 = 200.0;
/// Blocks it counts as nearer, for one after villagers, for a villain, and for what it is already after.
const AFTER_VILLAGERS: f32 = 16.0;
const VILLAIN: f32 = 6.0;
const KEEPS: f32 = 4.0;
/// Its pace when it fights or runs to a cry, and when it walks about.
pub const RUNS: f32 = 1.0;

fn far(a: &[f32], b: &[f32]) -> f32 {
    (0..3).map(|i| (a[i] - b[i]).powi(2)).sum::<f32>().sqrt()
}

/// Writes GUARD_OUT; returns the floats written.
pub fn guard(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let (head, rest) = input.split_at_checked(GUARD_HEAD)?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let (foes, rest) = rest.split_at_checked((head[3] as usize).checked_mul(GUARD_FOE)?)?;
    let cries = rest.get(..(head[4] as usize).checked_mul(GUARD_CRY)?)?;
    let out = out.get_mut(..GUARD_OUT)?;
    let me = &head[..3];
    let pick = foes
        .chunks_exact(GUARD_FOE)
        .enumerate()
        .filter(|(_, f)| far(me, f) <= if f[3] > 0.0 || f[4] > 0.0 || f[5] > 0.0 { DEFENDS } else { MONSTERS })
        .map(|(i, f)| (far(me, f) - AFTER_VILLAGERS * f[3].min(1.0) - VILLAIN * f[4].min(1.0) - KEEPS * f[5].min(1.0), i))
        .min_by(|a, b| a.0.total_cmp(&b.0));
    if let Some((_, i)) = pick {
        let f = &foes[i * GUARD_FOE..];
        out.copy_from_slice(&[i as f32, 0.0, f[0], f[1], f[2], RUNS]);
        return Some(GUARD_OUT);
    }
    let cry =
        cries.chunks_exact(GUARD_CRY).filter(|c| c[3] < CRY_LASTS && far(me, c) <= HEARS).min_by(|a, b| far(me, a).total_cmp(&far(me, b)));
    match cry {
        Some(c) => out.copy_from_slice(&[-1.0, 1.0, c[0], c[1], c[2], RUNS]),
        None => out.copy_from_slice(&[-1.0, 0.0, me[0], me[1], me[2], 0.6]),
    }
    Some(GUARD_OUT)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn ask(foes: &[[f32; GUARD_FOE]], cries: &[[f32; GUARD_CRY]]) -> [f32; GUARD_OUT] {
        let mut input = vec![0.0, 0.0, 0.0, foes.len() as f32, cries.len() as f32];
        input.extend(foes.iter().flatten().chain(cries.iter().flatten()));
        let mut out = [0.0; GUARD_OUT];
        assert_eq!(guard(&input, &mut out), Some(GUARD_OUT));
        out
    }

    #[test]
    fn it_goes_for_who_hurts_villagers_first_and_farther() {
        // A zombie at a villager twenty blocks off, past a spider nearer by.
        let o = ask(&[[6.0, 0.0, 0.0, 0.0, 0.0, 0.0], [20.0, 0.0, 0.0, 1.0, 0.0, 0.0]], &[]);
        assert_eq!((o[0], o[5]), (1.0, RUNS));
        // An ordinary monster that far is left alone.
        assert_eq!(ask(&[[20.0, 0.0, 0.0, 0.0, 0.0, 0.0]], &[])[0], -1.0);
        // It keeps to what it is after unless another is clearly nearer or worse.
        assert_eq!(ask(&[[8.0, 0.0, 0.0, 0.0, 0.0, 1.0], [6.0, 0.0, 0.0, 0.0, 0.0, 0.0]], &[])[0], 0.0);
        assert_eq!(ask(&[[8.0, 0.0, 0.0, 0.0, 0.0, 1.0], [2.0, 0.0, 0.0, 0.0, 0.0, 0.0]], &[])[0], 1.0);
    }

    #[test]
    fn a_cry_draws_it_at_a_run_while_it_is_fresh() {
        let o = ask(&[], &[[30.0, 1.0, 5.0, 20.0], [40.0, 0.0, 0.0, 10.0]]);
        assert_eq!((o[0], o[1], o[2], o[5]), (-1.0, 1.0, 30.0, RUNS));
        assert_eq!(ask(&[], &[[30.0, 1.0, 5.0, 400.0]])[1], 0.0);
        assert_eq!(ask(&[], &[[60.0, 0.0, 0.0, 5.0]])[1], 0.0);
        // A foe in reach comes before running off.
        assert_eq!(ask(&[[5.0, 0.0, 0.0, 0.0, 0.0, 0.0]], &[[30.0, 0.0, 0.0, 5.0]])[0], 0.0);
        assert!(guard(&[0.0, 0.0, 0.0, 2.0, 0.0], &mut [0.0; GUARD_OUT]).is_none());
    }
}
