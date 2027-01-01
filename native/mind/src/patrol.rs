//! A village's guards: how many it needs, how hard they train, and what each one does on its round. The village keeps
//! just enough guards that an ordinary zombie raid is beaten about as often as the server wants (76 times in 100 by
//! default), so that it lives on but still has its dead and its losses. A bigger horde than the usual can beat it.
//!
//! The odds come from a small fight between the two sides, played many times over with fixed seeds, with the numbers
//! the game itself uses for a villager with an iron sword, an iron golem and a zombie.

/// One kind of fighter: health, damage of a blow, chance that a blow lands, share of damage its clothes take, and
/// the share of its health below which it leaves the fight to be treated.
#[derive(Clone, Copy, Debug)]
pub struct Fighter {
    pub health: f32,
    pub damage: f32,
    pub lands: f32,
    pub armour: f32,
    pub leaves: f32,
}

/// A zombie of normal difficulty.
pub const ZOMBIE: Fighter = Fighter { health: 20.0, damage: 3.0, lands: 0.6, armour: 0.08, leaves: 0.0 };
/// A villager guard from the village's store, at full training: an iron sword, a shield and a chain shirt.
pub const GUARD: Fighter = Fighter { health: 20.0, damage: 6.0, lands: 0.8, armour: 0.4, leaves: 0.3 };
/// An iron golem.
pub const GOLEM: Fighter = Fighter { health: 100.0, damage: 11.5, lands: 0.8, armour: 0.0, leaves: 0.0 };

/// Zombies in an ordinary raid when the village has seen none yet: the middle of an ordinary horde.
pub const RAID: f32 = 6.5;
/// Chance each second that a badly hurt guard gets out of reach.
const GETS_AWAY: f32 = 0.4;
/// Zombies that can get at one defender at a time; the rest crowd behind.
const CROWD: usize = 2;
/// Fights played for one chance; seconds one fight may last.
const TRIES: u32 = 400;
const LONGEST: u32 = 240;
/// The least training a guard has: a share of what its blows do at full training.
pub const LEAST_VIGOUR: f32 = 0.45;

struct Rng(u64);

impl Rng {
    fn next(&mut self) -> f32 {
        // xorshift64*
        self.0 ^= self.0 >> 12;
        self.0 ^= self.0 << 25;
        self.0 ^= self.0 >> 27;
        ((self.0.wrapping_mul(0x2545_F491_4F6C_DD1D) >> 40) as f32) / (1u64 << 24) as f32
    }

    fn pick(&mut self, n: usize) -> usize {
        ((self.next() * n as f32) as usize).min(n - 1)
    }
}

/// How one fight ended: whether the village won, and how many guards died in it.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Outcome {
    pub won: bool,
    pub guards_dead: u32,
}

/// One fight of `guards` guards (their blows times `vigour`) and `golems` golems against `zombies` zombies, second by
/// second. Each one strikes someone of the other side who still fights, at random. Guards who are badly hurt leave.
pub fn skirmish(guards: u32, golems: u32, zombies: u32, vigour: f32, seed: u64) -> Outcome {
    let mut rng = Rng(seed.wrapping_mul(0x9E37_79B9_7F4A_7C15) | 1);
    let guard = Fighter { damage: GUARD.damage * vigour, ..GUARD };
    // Health of each defender (guards first), whether it is still in the fight, and each zombie's health.
    let mut ours: Vec<(f32, Fighter)> = (0..guards).map(|_| (guard.health, guard)).chain((0..golems).map(|_| (GOLEM.health, GOLEM))).collect();
    let mut out = vec![false; ours.len()];
    let mut theirs: Vec<f32> = vec![ZOMBIE.health; zombies as usize];
    for _ in 0..LONGEST {
        // Whoever is badly hurt tries to get away, and may not yet.
        let mut leaving = Vec::new();
        for i in 0..ours.len() {
            let (h, f) = ours[i];
            if out[i] || h <= 0.0 || h > f.health * f.leaves {
                continue;
            }
            if rng.next() < GETS_AWAY {
                out[i] = true;
            } else {
                leaving.push(i);
            }
        }
        let standing: Vec<usize> = (0..ours.len()).filter(|&i| !out[i] && ours[i].0 > ours[i].1.health * ours[i].1.leaves).collect();
        let left: Vec<usize> = (0..theirs.len()).filter(|&i| theirs[i] > 0.0).collect();
        if left.is_empty() || standing.is_empty() {
            break;
        }
        let mut hurt_theirs = vec![0.0; theirs.len()];
        for &i in &standing {
            if rng.next() < ours[i].1.lands {
                hurt_theirs[left[rng.pick(left.len())]] += ours[i].1.damage * (1.0 - ZOMBIE.armour) * blow(&mut rng);
            }
        }
        // Only so many get at the defenders, and at those getting away; the others push from behind.
        let reachable: Vec<usize> = standing.iter().chain(&leaving).copied().collect();
        for _ in 0..left.len().min(CROWD * reachable.len()) {
            if rng.next() < ZOMBIE.lands {
                let at = reachable[rng.pick(reachable.len())];
                ours[at].0 -= ZOMBIE.damage * (1.0 - ours[at].1.armour) * blow(&mut rng);
            }
        }
        for (h, d) in theirs.iter_mut().zip(hurt_theirs) {
            *h -= d;
        }
    }
    let won = theirs.iter().all(|&h| h <= 0.0) && (0..ours.len()).any(|i| !out[i] && ours[i].0 > 0.0);
    Outcome { won, guards_dead: ours[..guards as usize].iter().filter(|(h, _)| *h <= 0.0).count() as u32 }
}

/// How hard one blow lands against an even one.
fn blow(rng: &mut Rng) -> f32 {
    0.6 + 0.8 * rng.next()
}

/// The share of fights the village wins.
pub fn odds(guards: u32, golems: u32, zombies: u32, vigour: f32) -> f32 {
    if zombies == 0 {
        return 1.0;
    }
    (0..TRIES).filter(|&s| skirmish(guards, golems, zombies, vigour, s as u64 + 1).won).count() as f32 / TRIES as f32
}

/// What a village should keep: how many guards, how hard they train, and its odds then.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Plan {
    pub guards: u32,
    pub vigour: f32,
    pub odds: f32,
}

/// For a village of `adults` grown villagers and `golems` golems, whose ordinary raid has been `raid` zombies (0 for
/// none seen yet): the fewest guards at which it wins at least `target` of its fights, and the training that brings
/// the odds down to about `target`. It never takes more than `most` of its adults. If even then it loses more often,
/// it keeps that many at full training.
pub fn plan(adults: u32, golems: u32, raid: f32, target: f32, most: f32) -> Plan {
    let zombies = (if raid >= 1.0 { raid } else { RAID }).ceil() as u32;
    let target = target.clamp(0.05, 0.99);
    let room = ((adults as f32 * most.clamp(0.0, 1.0)).floor() as u32).min(adults.saturating_sub(1)).max(u32::from(adults > 0));
    let Some(guards) = (0..=room).find(|&n| odds(n, golems, zombies, 1.0) >= target) else {
        return Plan { guards: room, vigour: 1.0, odds: odds(room, golems, zombies, 1.0) };
    };
    if guards == 0 {
        // The golems are enough, or there is nothing to fear.
        return Plan { guards, vigour: 1.0, odds: odds(0, golems, zombies, 1.0) };
    }
    // Training lowers the odds evenly, so halving finds where it meets the target.
    let (mut weak, mut strong) = (LEAST_VIGOUR, 1.0f32);
    if odds(guards, golems, zombies, weak) >= target {
        strong = weak;
    }
    for _ in 0..12 {
        let mid = (weak + strong) / 2.0;
        if odds(guards, golems, zombies, mid) >= target {
            strong = mid;
        } else {
            weak = mid;
        }
    }
    Plan { guards, vigour: strong, odds: odds(guards, golems, zombies, strong) }
}

// --- One guard on its round --------------------------------------------------------

/// Where the guard is (x y z), its health share, how hard it bleeds, its watch (0 off, 1 on, 2 the bell has rung),
/// the point of its round it walks to, how many points and foes follow, and where the village meets (x y z).
pub const WATCH_HEAD: usize = 12;
/// A point of the round (x y z).
pub const WATCH_POINT: usize = 3;
/// A foe (x y z), its health share, and whether it is after a villager.
pub const WATCH_FOE: usize = 5;
/// What it does (see [Duty]), where it goes (x y z), the foe it fights (-1 none), its pace, the next point of its
/// round, and whether it rings the bell.
pub const WATCH_OUT: usize = 8;

#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Duty {
    /// Off watch: a villager like any other.
    Off = 0,
    Rounds = 1,
    Fights = 2,
    /// Badly hurt: back to the middle of the village to be treated, while another takes its place.
    Treated = 3,
}

/// Blocks from which a guard sees a zombie coming, and counts a point of its round as reached.
const SPOTS: f32 = 24.0;
const REACHED: f32 = 2.5;
/// Blocks nearer it counts one that is after a villager.
const PROTECTS: f32 = 10.0;
/// Paces against its walk: on its round, and in a fight or hurt.
pub const WALKS: f32 = 0.6;
pub const RUNS: f32 = 0.9;
const BLEEDS: f32 = 0.6;

fn far(a: &[f32], b: &[f32]) -> f32 {
    (0..3).map(|i| (a[i] - b[i]).powi(2)).sum::<f32>().sqrt()
}

/// Writes WATCH_OUT; returns the floats written.
pub fn watch(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let (head, rest) = input.split_at_checked(WATCH_HEAD)?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let points = head[7].max(0.0) as usize;
    let (route, rest) = rest.split_at_checked(points.checked_mul(WATCH_POINT)?)?;
    let foes = rest.get(..(head[8].max(0.0) as usize).checked_mul(WATCH_FOE)?)?;
    let out = out.get_mut(..WATCH_OUT)?;
    let (me, home) = (&head[..3], &head[9..12]);
    let next = head[6].max(0.0) as usize;
    // 0 off watch, 1 on watch, 2 the bell has rung: everyone is out.
    let (watching, rung) = (head[5] >= 1.0, head[5] >= 2.0);
    if head[3] < GUARD.leaves || head[4] > BLEEDS {
        out.copy_from_slice(&[Duty::Treated as i32 as f32, home[0], home[1], home[2], -1.0, RUNS, next as f32, 0.0]);
        return Some(WATCH_OUT);
    }
    let pick = foes
        .chunks_exact(WATCH_FOE)
        .enumerate()
        .filter(|(_, f)| f[3] > 0.0 && far(me, f) <= SPOTS)
        .map(|(i, f)| (far(me, f) - PROTECTS * f[4].min(1.0), i))
        .min_by(|a, b| a.0.total_cmp(&b.0));
    if let Some((_, i)) = pick {
        // Whoever sees them first, on watch or not, takes up arms and rings the bell.
        let f = &foes[i * WATCH_FOE..];
        out.copy_from_slice(&[Duty::Fights as i32 as f32, f[0], f[1], f[2], i as f32, RUNS, next as f32, if rung { 0.0 } else { 1.0 }]);
        return Some(WATCH_OUT);
    }
    if !watching {
        out.copy_from_slice(&[Duty::Off as i32 as f32, me[0], me[1], me[2], -1.0, 0.0, next as f32, 0.0]);
        return Some(WATCH_OUT);
    }
    if points == 0 {
        out.copy_from_slice(&[Duty::Rounds as i32 as f32, home[0], home[1], home[2], -1.0, WALKS, 0.0, 0.0]);
        return Some(WATCH_OUT);
    }
    let mut at = next % points;
    if far(me, &route[at * WATCH_POINT..]) < REACHED {
        at = (at + 1) % points;
    }
    let p = &route[at * WATCH_POINT..];
    out.copy_from_slice(&[Duty::Rounds as i32 as f32, p[0], p[1], p[2], -1.0, WALKS, at as f32, 0.0]);
    Some(WATCH_OUT)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn an_ordinary_raid_is_won_about_as_often_as_asked() {
        for target in [0.6f32, 0.76, 0.9] {
            for (adults, golems) in [(10, 0), (14, 0), (24, 1)] {
                let p = plan(adults, golems, 0.0, target, 0.5);
                assert!(p.guards >= 1 || golems > 0, "{adults} {golems}: {p:?}");
                // Other fights than the ones it was planned with.
                let zombies = RAID.ceil() as u32;
                let won = (0..2000).filter(|&s| skirmish(p.guards, golems, zombies, p.vigour, 10_000 + s).won).count() as f32 / 2000.0;
                if p.guards > 0 {
                    assert!((won - target).abs() < 0.06, "target {target}, {adults} adults {golems} golems: {p:?} won {won}");
                }
            }
        }
    }

    #[test]
    fn a_village_wins_but_not_without_losses() {
        let p = plan(10, 0, 0.0, 0.76, 0.5);
        let dead: u32 = (0..1000).map(|s| skirmish(p.guards, 0, 7, p.vigour, s + 1).guards_dead).sum();
        assert!(dead > 0, "nobody ever dies: {p:?}");
        assert!(p.guards <= 5 && (p.odds - 0.76).abs() < 0.03, "{p:?}");
    }

    #[test]
    fn a_great_horde_beats_the_village() {
        let p = plan(10, 0, 0.0, 0.76, 0.5);
        assert!(odds(p.guards, 0, 30, p.vigour) < 0.1, "{p:?}");
        // And a village that has seen bigger raids keeps more guards.
        assert!(plan(20, 0, 12.0, 0.76, 0.5).guards > p.guards);
    }

    #[test]
    fn a_small_village_does_what_it_can() {
        let p = plan(2, 0, 20.0, 0.76, 0.5);
        assert_eq!(p.guards, 1);
        assert_eq!(p.vigour, 1.0);
        assert!(p.odds < 0.76);
        assert_eq!(plan(0, 0, 0.0, 0.76, 0.5).guards, 0);
        // A golem alone beats an ordinary raid.
        assert_eq!(plan(6, 1, 0.0, 0.76, 0.5).guards, 0);
    }

    fn head(me: [f32; 3], health: f32, duty: f32, next: f32, points: usize, foes: usize) -> Vec<f32> {
        vec![me[0], me[1], me[2], health, 0.0, duty, next, points as f32, foes as f32, 0.0, 64.0, 0.0]
    }

    fn run(input: &[f32]) -> [f32; WATCH_OUT] {
        let mut out = [0.0; WATCH_OUT];
        assert_eq!(watch(input, &mut out), Some(WATCH_OUT));
        out
    }

    #[test]
    fn a_guard_walks_its_round_and_fights_what_comes() {
        let mut input = head([10.0, 64.0, 0.0], 1.0, 1.0, 0.0, 2, 0);
        input.extend([10.0, 64.0, 1.0, -10.0, 64.0, 0.0]);
        let out = run(&input);
        assert_eq!(out[0], Duty::Rounds as i32 as f32);
        assert_eq!(out[6], 1.0, "the first point is reached, on to the next");
        assert_eq!(&out[1..4], &[-10.0, 64.0, 0.0]);

        let mut input = head([10.0, 64.0, 0.0], 1.0, 1.0, 0.0, 0, 2);
        input.extend([30.0, 64.0, 0.0, 1.0, 0.0, 20.0, 64.0, 10.0, 1.0, 1.0]);
        let out = run(&input);
        assert_eq!(out[0], Duty::Fights as i32 as f32);
        assert_eq!(out[4], 1.0, "the one after a villager comes first");
        assert_eq!(out[7], 1.0, "and the bell rings");
        input[5] = 2.0;
        assert_eq!(run(&input)[7], 0.0, "once");
    }

    #[test]
    fn off_watch_a_guard_still_takes_up_arms_and_the_hurt_go_back() {
        let mut input = head([0.0, 64.0, 0.0], 1.0, 0.0, 0.0, 0, 0);
        assert_eq!(run(&input)[0], Duty::Off as i32 as f32);
        input[8] = 1.0;
        input.extend([5.0, 64.0, 0.0, 1.0, 0.0]);
        assert_eq!(run(&input)[0], Duty::Fights as i32 as f32);
        input[3] = 0.2;
        let out = run(&input);
        assert_eq!(out[0], Duty::Treated as i32 as f32);
        assert_eq!(&out[1..4], &[0.0, 64.0, 0.0]);
    }

    #[test]
    fn nonsense_is_refused() {
        let mut out = [0.0; WATCH_OUT];
        assert_eq!(watch(&[0.0; 3], &mut out), None);
        let mut input = head([0.0, 64.0, 0.0], 1.0, 1.0, 0.0, 5, 0);
        assert_eq!(watch(&input, &mut out), None, "points missing");
        input[7] = 0.0;
        input[0] = f32::NAN;
        assert_eq!(watch(&input, &mut out), None);
    }
}
