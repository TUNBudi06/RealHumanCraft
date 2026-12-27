//! Decides how much detail there is time for. Every system has a share of each tick or frame; whoever needs more loses
//! detail step by step, and all of them do when the game as a whole gets too slow. Detail returns when it is calm.

use crate::tuning::*;

/// Numbers in front of the systems: seconds since the last look, frames per second (0 on a server), the wish, the
/// limiter (0 for none), milliseconds of work in a frame or tick, most of them for a tick, lowest level allowed.
pub const HEAD: usize = 7;
/// Per system: what it cost and what it may cost, in the same unit.
pub const SYSTEM: usize = 2;

#[derive(Clone, Copy)]
struct Gauge {
    level: u8,
    hot: f32,
    calm: f32,
    /// Seconds of calm it wants before detail returns.
    wait: f32,
    /// Seconds since detail last returned, and since anything changed.
    returned: f32,
    settled: f32,
}

impl Default for Gauge {
    fn default() -> Gauge {
        Gauge { level: 0, hot: 0.0, calm: 0.0, wait: RETURN_AFTER, returned: f32::MAX, settled: 0.0 }
    }
}

impl Gauge {
    /// `pressure` is 1 right at the limit.
    fn feel(&mut self, pressure: f32, seconds: f32) -> u8 {
        self.returned += seconds;
        self.settled += seconds;
        if self.settled > FORGIVEN {
            self.wait = RETURN_AFTER;
        }
        self.hot = if pressure > 1.0 { self.hot + seconds } else { 0.0 };
        self.calm = if pressure < EASY { self.calm + seconds } else { 0.0 };
        if self.hot >= DROP_AFTER && self.level < LEAST_DETAIL {
            if self.returned < TOO_EARLY {
                self.wait = (self.wait * 2.0).min(LONGEST_WAIT);
            }
            (self.level, self.hot, self.settled) = (self.level + 1, 0.0, 0.0);
        } else if self.calm >= self.wait && self.level > 0 {
            (self.level, self.calm, self.settled, self.returned) = (self.level - 1, 0.0, 0.0, 0.0);
        }
        self.level
    }
}

/// One side of the game: the client or the server.
#[derive(Default)]
pub struct Governor {
    game: Gauge,
    systems: Vec<Gauge>,
}

impl Governor {
    pub const fn new() -> Governor {
        Governor { game: Gauge { level: 0, hot: 0.0, calm: 0.0, wait: RETURN_AFTER, returned: f32::MAX, settled: 0.0 }, systems: vec![] }
    }

    /// Writes the level of the game as a whole and then of each system. Returns the floats written.
    pub fn tick(&mut self, input: &[f32], free_memory: Option<f32>, out: &mut [f32]) -> Option<usize> {
        let (head, costs) = input.split_at_checked(HEAD)?;
        if !input.iter().all(|f| f.is_finite()) {
            return None;
        }
        let seconds = head[0].clamp(0.0, 5.0);
        let count = costs.len() / SYSTEM;
        let out = out.get_mut(..1 + count)?;
        let tight = if free_memory.is_some_and(|m| m < TIGHT_MEMORY) { LEAST_DETAIL - 1 } else { 0 };
        let least = (head[6].max(0.0) as u8).min(LEAST_DETAIL).max(tight);
        let game = self.game.feel(pressure(head), seconds).max(least);
        self.systems.resize(count, Gauge::default());
        out[0] = f32::from(game);
        for ((gauge, cost), level) in self.systems.iter_mut().zip(costs.chunks_exact(SYSTEM)).zip(&mut out[1..]) {
            let own = gauge.feel(cost[0] / cost[1].max(1e-3), seconds);
            *level = f32::from(own.max(game));
        }
        Some(1 + count)
    }
}

/// How close the whole game is to its limit.
fn pressure(head: &[f32]) -> f32 {
    let [_, frames, wish, limiter, work, most, _] = head else { return 0.0 };
    if *most > 0.0 {
        return work / most;
    }
    let wish = if *limiter > 0.0 { wish.min(*limiter) } else { *wish };
    if *frames <= 0.0 {
        0.0
    } else if *frames < SLOW * wish || *frames > HELD * wish {
        wish / frames
    } else {
        // Right at the wish something may be holding the game back, so only the work itself tells.
        (work * wish / 1000.0).min(0.99)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn look(g: &mut Governor, head: [f32; HEAD], cost: f32, seconds: u32) -> (u8, u8) {
        let mut out = [0.0; 2];
        for _ in 0..seconds {
            let input: Vec<f32> = head.into_iter().chain([cost, 100.0]).collect();
            assert_eq!(g.tick(&input, None, &mut out), Some(2));
        }
        (out[0] as u8, out[1] as u8)
    }
    const SLOW_GAME: [f32; HEAD] = [1.0, 40.0, 60.0, 0.0, 25.0, 0.0, 0.0];
    const FAST_GAME: [f32; HEAD] = [1.0, 200.0, 60.0, 0.0, 4.0, 0.0, 0.0];

    #[test]
    fn a_slow_game_loses_detail_and_gets_it_back() {
        let mut g = Governor::new();
        assert_eq!(look(&mut g, SLOW_GAME, 1.0, 1), (0, 0), "one slow second is nothing");
        assert_eq!(look(&mut g, SLOW_GAME, 1.0, 1), (1, 1));
        assert_eq!(look(&mut g, SLOW_GAME, 1.0, 60), (3, 3), "never below the least");
        assert_eq!(look(&mut g, FAST_GAME, 1.0, 7), (3, 3), "not at once");
        assert_eq!(look(&mut g, FAST_GAME, 1.0, 20), (0, 0));
    }

    #[test]
    fn only_the_system_that_takes_too_long_pays() {
        let mut g = Governor::new();
        assert_eq!(look(&mut g, FAST_GAME, 250.0, 4), (0, 2));
        assert_eq!(look(&mut g, FAST_GAME, 80.0, 60), (0, 2), "near its limit it stays as it is");
        assert_eq!(look(&mut g, FAST_GAME, 20.0, 16), (0, 0));
    }

    #[test]
    fn detail_does_not_flicker() {
        let mut g = Governor::new();
        // Whenever detail is back the game is too slow again.
        let (mut changes, mut last) = (0, 0);
        for _ in 0..600 {
            let now = look(&mut g, if last == 0 { SLOW_GAME } else { FAST_GAME }, 0.0, 1).0;
            changes += u32::from(now != last);
            last = now;
        }
        assert!(changes <= 16, "{changes} changes in ten minutes");
    }

    #[test]
    fn limiters_servers_and_little_memory_are_understood() {
        let mut g = Governor::new();
        let held = [1.0, 60.0, 60.0, 60.0, 5.0, 0.0, 0.0];
        assert_eq!(look(&mut g, held, 0.0, 30).0, 0, "a limiter is not a slow game");
        look(&mut g, SLOW_GAME, 0.0, 2);
        assert_eq!(look(&mut g, held, 0.0, 9).0, 0, "and detail returns behind it");
        assert_eq!(look(&mut g, [1.0, 30.0, 60.0, 30.0, 5.0, 0.0, 0.0], 0.0, 9).0, 0, "whoever wants 30 gets 30");
        let mut server = Governor::new();
        assert_eq!(look(&mut server, [1.0, 0.0, 0.0, 0.0, 20.0, 40.0, 0.0], 0.0, 9).0, 0);
        assert_eq!(look(&mut server, [1.0, 0.0, 0.0, 0.0, 48.0, 40.0, 0.0], 0.0, 2).0, 1);
        let mut out = [0.0; 1];
        assert_eq!(Governor::new().tick(&FAST_GAME, Some(300.0), &mut out), Some(1));
        assert_eq!(out[0], 2.0, "memory runs out");
        assert_eq!(Governor::new().tick(&[1.0, 200.0, 60.0, 0.0, 4.0, 0.0, 3.0], None, &mut out), Some(1));
        assert_eq!(out[0], 3.0, "someone else asked for the least");
        assert_eq!(Governor::new().tick(&[f32::NAN; HEAD], None, &mut out), None);
    }
}
