//! Decides how much of the work each graphics card gets, from what the player chose and how fast the cards are.

/// Largest part for the card that draws the game while that is hard work already.
const BUSY_SHARE: f32 = 0.25;
/// No card gets less, or its speed would never be measured again.
const LEAST: f32 = 0.05;
/// How quickly the parts follow the measured times.
const ADAPT: f32 = 0.15;

/// The order matches ClientConfig.Compute.
#[derive(Clone, Copy, PartialEq, Debug)]
pub enum Mode {
    Auto,
    Integrated,
    Discrete,
    Cpu,
    /// The part of the work for the discrete card, from 0 to 1.
    Split(f32),
}

impl Mode {
    pub fn read(number: f32, percent: f32) -> Mode {
        match number as u32 {
            0 => Mode::Auto,
            1 => Mode::Integrated,
            2 => Mode::Discrete,
            4 => Mode::Split((percent / 100.0).clamp(0.0, 1.0)),
            _ => Mode::Cpu,
        }
    }
}

/// What the game itself does with the cards.
#[derive(Clone, Copy)]
pub struct Game {
    /// Frames already take long.
    pub busy: bool,
    /// The integrated card draws the picture, not the discrete one.
    pub on_integrated: bool,
}

/// From how much work "automatic" uses graphics cards at all, and from how much all of them.
#[derive(Clone, Copy)]
pub struct Worth {
    pub one: usize,
    pub all: usize,
}

/// The part of the work for each card; all zero means the CPU. `speeds` are the parts that took equally long.
pub fn shares(mode: Mode, game: Game, work: usize, worth: Worth, integrated: &[bool], speeds: &[f32]) -> Vec<f32> {
    let mut parts = vec![0.0; integrated.len()];
    if work == 0 || parts.is_empty() || mode == Mode::Cpu {
        return parts;
    }
    let only = |wanted: bool| {
        let chosen = integrated.iter().position(|&i| i == wanted).unwrap_or(0);
        (0..integrated.len()).map(|i| f32::from(i == chosen)).collect::<Vec<f32>>()
    };
    match mode {
        Mode::Integrated => only(true),
        Mode::Discrete => only(false),
        Mode::Split(discrete) => {
            let (d, i) = (only(false), only(true));
            d.iter().zip(&i).map(|(d, i)| d * discrete + i * (1.0 - discrete)).collect()
        }
        _ => {
            let drawing = |i: usize| integrated.len() == 1 || integrated[i] == game.on_integrated;
            if work < worth.one || game.busy && integrated.len() == 1 {
                return parts;
            }
            // The card that doesn't draw the game has nothing else to do.
            if work < worth.all || integrated.len() == 1 {
                return only(!game.on_integrated);
            }
            parts.copy_from_slice(speeds);
            let all: f32 = parts.iter().sum();
            for (i, part) in parts.iter_mut().enumerate() {
                *part /= all;
                if game.busy && drawing(i) {
                    *part = part.min(BUSY_SHARE);
                }
            }
            let all: f32 = parts.iter().sum();
            parts.iter().map(|p| p / all).collect()
        }
    }
}

/// Moves work from the card that took longest to the others, until all are done at the same time.
pub fn balance(speeds: &mut [f32], seconds: &[f32]) {
    let worked = seconds.iter().filter(|s| **s > 0.0).count();
    if worked < 2 {
        return;
    }
    let average = seconds.iter().sum::<f32>() / worked as f32;
    for (speed, seconds) in speeds.iter_mut().zip(seconds).filter(|(_, s)| **s > 0.0) {
        *speed *= 1.0 + ADAPT * ((average - seconds) / average).clamp(-1.0, 1.0);
    }
    let all: f32 = speeds.iter().sum();
    speeds.iter_mut().for_each(|s| *s = (*s / all).max(LEAST));
}

/// When heavy work may go through CUDA.
#[derive(Clone, Copy, PartialEq, Debug, Default)]
pub enum Cuda {
    /// Only after it has beaten the shader on this computer.
    #[default]
    Auto,
    Always,
    Never,
}

/// Lets the shader and CUDA take turns with real work until it is clear which one is faster.
#[derive(Default)]
pub struct Race {
    /// Seconds per ragdoll, and how often: the shader first, then CUDA.
    spent: [f32; 2],
    runs: [u32; 2],
}

impl Race {
    /// The first run of each only fills caches.
    const WARM_UP: u32 = 1;
    const RUNS: u32 = 9;
    /// It must win clearly, or its extra memory isn't worth it.
    const CLEARLY: f32 = 0.9;

    pub fn note(&mut self, cuda: bool, seconds_each: f32) {
        let k = usize::from(cuda);
        self.runs[k] += 1;
        if self.runs[k] > Self::WARM_UP && self.runs[k] <= Self::RUNS {
            self.spent[k] += seconds_each;
        }
    }

    /// True once both have run often enough.
    pub fn over(&self) -> bool {
        self.runs.iter().all(|r| *r >= Self::RUNS)
    }

    /// Who does the next piece of heavy work.
    pub fn cuda_next(&self) -> bool {
        if self.over() {
            self.spent[1] < self.spent[0] * Self::CLEARLY
        } else {
            self.runs[1] < self.runs[0]
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn cuda_must_win_the_race_clearly() {
        let wins = |shader: f32, cuda: f32| {
            let mut race = Race::default();
            for _ in 0..40 {
                let next = race.cuda_next();
                // The very first run is always slow.
                let slow = if race.runs[usize::from(next)] == 0 { 50.0 } else { 1.0 };
                race.note(next, slow * if next { cuda } else { shader });
            }
            race.cuda_next()
        };
        assert!(wins(1.0, 0.8));
        assert!(!wins(1.0, 0.95) && !wins(1.0, 1.3));
    }

    const BOTH: [bool; 2] = [true, false];
    const EVEN: [f32; 2] = [0.5, 0.5];
    const WORTH: Worth = Worth { one: 12, all: 600 };
    const CALM: Game = Game { busy: false, on_integrated: false };

    #[test]
    fn work_goes_to_the_right_cards() {
        let busy = Game { busy: true, ..CALM };
        assert_eq!(shares(Mode::Auto, CALM, 5, WORTH, &BOTH, &EVEN), [0.0, 0.0], "too little work");
        assert_eq!(shares(Mode::Auto, CALM, WORTH.one, WORTH, &BOTH, &EVEN), [1.0, 0.0], "the discrete card draws");
        assert_eq!(shares(Mode::Auto, Game { on_integrated: true, ..CALM }, WORTH.one, WORTH, &BOTH, &EVEN), [0.0, 1.0]);
        assert_eq!(shares(Mode::Auto, CALM, WORTH.all, WORTH, &BOTH, &[0.2, 0.6]), [0.25, 0.75], "as fast as they are");
        let parts = shares(Mode::Auto, busy, WORTH.all, WORTH, &BOTH, &[0.5, 0.5]);
        assert!(parts[0] > 0.65 && (parts[0] + parts[1] - 1.0).abs() < 1e-6, "{parts:?}");
        assert_eq!(shares(Mode::Integrated, CALM, 1, WORTH, &BOTH, &EVEN), [1.0, 0.0]);
        assert_eq!(shares(Mode::Discrete, busy, 1, WORTH, &BOTH, &EVEN), [0.0, 1.0]);
        assert_eq!(shares(Mode::Split(0.75), CALM, 1, WORTH, &BOTH, &EVEN), [0.25, 0.75]);
        assert_eq!(shares(Mode::Cpu, CALM, 999, WORTH, &BOTH, &EVEN), [0.0, 0.0]);
        assert_eq!(shares(Mode::Auto, busy, WORTH.one, WORTH, &[true], &[1.0]), [0.0], "the only card is busy");
        assert_eq!(shares(Mode::Discrete, CALM, 1, WORTH, &[true], &[1.0]), [1.0], "takes what there is");
        assert_eq!(shares(Mode::Split(0.75), CALM, 1, WORTH, &[true], &[1.0]), [1.0]);
        assert!(shares(Mode::Auto, CALM, 999, WORTH, &[], &[]).is_empty());
    }

    #[test]
    fn a_card_that_slows_down_gets_less() {
        let mut speeds = EVEN;
        // The second card is three times as fast: seconds are the part divided by the speed.
        for _ in 0..200 {
            let seconds = [speeds[0] / 1.0, speeds[1] / 3.0];
            balance(&mut speeds, &seconds);
        }
        assert!((speeds[1] - 0.75).abs() < 0.02, "{speeds:?}");
        for _ in 0..200 {
            let seconds = [speeds[0] / 1.0, speeds[1] / 0.01];
            balance(&mut speeds, &seconds);
        }
        assert!(speeds[1] <= 0.06 && speeds[1] >= LEAST, "{speeds:?}");
        let before = speeds;
        balance(&mut speeds, &[0.1, 0.0]);
        assert_eq!(speeds, before, "one alone says nothing about the other");
    }
}
