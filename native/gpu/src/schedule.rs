//! Decides how much of the work each graphics card gets, from what the player chose and how fast the cards are.

/// Largest part for the card that draws the game while that is hard work already.
const BUSY_SHARE: f32 = 0.25;
/// No card gets less, or its speed would never be measured again.
const LEAST: f32 = 0.05;
/// Degrees from which a card gets less work, and none at all; laptops slow their cards down a little above that.
const WARM: f32 = 76.0;
const HOT: f32 = 84.0;
/// A card that others keep busy for more of the time than this has none left for us.
const FULL: f32 = 0.9;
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
#[derive(Clone, Copy, Default)]
pub struct Game {
    /// Frames already take long.
    pub busy: bool,
    /// The card that draws the picture, if we know it.
    pub drawing: Option<usize>,
}

impl Game {
    pub fn read(busy: f32, drawing: f32) -> Game {
        Game { busy: busy > 0.0, drawing: (drawing >= 0.0).then_some(drawing as usize) }
    }
}

/// From how much work "automatic" uses graphics cards at all, and from how much all of them.
#[derive(Clone, Copy)]
pub struct Worth {
    pub one: usize,
    pub all: usize,
}

/// One card, as far as it matters for dividing work.
#[derive(Clone, Copy, Debug)]
pub struct View {
    pub integrated: bool,
    /// The part of the work with which it takes as long as the others.
    pub speed: f32,
    /// Degrees, and the share of time others keep it busy; both may be unknown, which is not a number.
    pub heat: f32,
    pub busy: f32,
}

impl View {
    pub fn of(card: &crate::Card, speed: f32) -> View {
        View { integrated: card.integrated, speed, heat: card.heat(), busy: card.busy() }
    }

    /// 1 for a cool card, down to 0 for one that is about to slow itself down.
    fn cool(&self) -> f32 {
        if self.heat.is_nan() {
            1.0
        } else {
            ((HOT - self.heat) / (HOT - WARM)).clamp(0.0, 1.0)
        }
    }

    fn full(&self) -> bool {
        self.busy > FULL
    }
}

/// The part of the work for each card; all zero means the CPU.
pub fn shares(mode: Mode, game: Game, work: usize, worth: Worth, cards: &[View]) -> Vec<f32> {
    let nobody = vec![0.0; cards.len()];
    if work == 0 || cards.is_empty() {
        return nobody;
    }
    match mode {
        Mode::Cpu => nobody,
        Mode::Integrated => only(cards, fastest(cards, |i| cards[i].integrated).or_else(|| fastest(cards, |_| true))),
        Mode::Discrete => only(cards, fastest(cards, |i| !cards[i].integrated).or_else(|| fastest(cards, |_| true))),
        Mode::Split(discrete) => split(discrete, cards),
        Mode::Auto if work < worth.one => nobody,
        // A single card always draws the game too.
        Mode::Auto if work < worth.all || cards.len() == 1 => only(cards, calmest(game, cards)),
        Mode::Auto => everyone(game, cards),
    }
}

fn only(cards: &[View], chosen: Option<usize>) -> Vec<f32> {
    (0..cards.len()).map(|i| f32::from(Some(i) == chosen)).collect()
}

fn fastest(cards: &[View], fits: impl Fn(usize) -> bool) -> Option<usize> {
    // The first of equals, so that nothing jumps back and forth.
    (0..cards.len()).rev().filter(|&i| fits(i)).max_by(|&a, &b| cards[a].speed.total_cmp(&cards[b].speed))
}

/// One card for all the work: best one with nothing else to do, else the one that draws if it has time, else the CPU.
fn calmest(game: Game, cards: &[View]) -> Option<usize> {
    let draws = |i: usize| cards.len() == 1 || game.drawing == Some(i);
    let cool = |i: usize| cards[i].cool() > 0.0;
    fastest(cards, |i| !draws(i) && cool(i) && !cards[i].full())
        .or_else(|| fastest(cards, |i| draws(i) && cool(i) && !cards[i].full() && !game.busy))
        .or_else(|| fastest(cards, |i| !draws(i) && cool(i)))
}

/// All cards of each kind share its part of the work; a kind that is missing leaves its part to the other.
fn split(discrete: f32, cards: &[View]) -> Vec<f32> {
    let speed_of = |integrated: bool| cards.iter().filter(|c| c.integrated == integrated).map(|c| c.speed).sum::<f32>();
    let (integrated_all, discrete_all) = (speed_of(true), speed_of(false));
    let part = |card: &View| {
        let (all, others, part) =
            if card.integrated { (integrated_all, discrete_all, 1.0 - discrete) } else { (discrete_all, integrated_all, discrete) };
        card.speed / all * if others > 0.0 { part } else { 1.0 }
    };
    cards.iter().map(part).collect()
}

/// Work for every card, as fast, cool and free as each is.
fn everyone(game: Game, cards: &[View]) -> Vec<f32> {
    let weight = |c: &View| c.speed * c.cool() * if c.full() { BUSY_SHARE } else { 1.0 };
    let mut parts: Vec<f32> = cards.iter().map(weight).collect();
    let all: f32 = parts.iter().sum();
    if all <= 0.0 {
        return parts;
    }
    parts.iter_mut().for_each(|p| *p /= all);
    if let Some(part) = game.drawing.filter(|_| game.busy).and_then(|i| parts.get_mut(i)) {
        *part = part.min(BUSY_SHARE);
    }
    let all: f32 = parts.iter().sum();
    parts.iter().map(|p| p / all).collect()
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

    const fn card(integrated: bool, speed: f32) -> View {
        View { integrated, speed, heat: f32::NAN, busy: f32::NAN }
    }
    const EVEN: [f32; 2] = [0.5, 0.5];
    const BOTH: [View; 2] = [card(true, 0.5), card(false, 0.5)];
    const WORTH: Worth = Worth { one: 12, all: 600 };
    /// The discrete card draws.
    const CALM: Game = Game { busy: false, drawing: Some(1) };
    const BUSY: Game = Game { busy: true, ..CALM };

    #[test]
    fn work_goes_to_the_right_cards() {
        assert_eq!(shares(Mode::Auto, CALM, 5, WORTH, &BOTH), [0.0, 0.0], "too little work");
        assert_eq!(shares(Mode::Auto, CALM, WORTH.one, WORTH, &BOTH), [1.0, 0.0], "the discrete card draws");
        assert_eq!(shares(Mode::Auto, Game { drawing: Some(0), ..CALM }, WORTH.one, WORTH, &BOTH), [0.0, 1.0]);
        assert_eq!(shares(Mode::Auto, CALM, WORTH.all, WORTH, &[card(true, 0.2), card(false, 0.6)]), [0.25, 0.75], "as fast as they are");
        let parts = shares(Mode::Auto, BUSY, WORTH.all, WORTH, &BOTH);
        assert!(parts[0] > 0.65 && (parts[0] + parts[1] - 1.0).abs() < 1e-6, "{parts:?}");
        assert_eq!(shares(Mode::Integrated, CALM, 1, WORTH, &BOTH), [1.0, 0.0]);
        assert_eq!(shares(Mode::Discrete, BUSY, 1, WORTH, &BOTH), [0.0, 1.0]);
        assert_eq!(shares(Mode::Split(0.75), CALM, 1, WORTH, &BOTH), [0.25, 0.75]);
        assert_eq!(shares(Mode::Cpu, CALM, 999, WORTH, &BOTH), [0.0, 0.0]);
        let alone = [card(true, 1.0)];
        assert_eq!(shares(Mode::Auto, BUSY, WORTH.one, WORTH, &alone), [0.0], "the only card is busy");
        assert_eq!(shares(Mode::Discrete, CALM, 1, WORTH, &alone), [1.0], "takes what there is");
        assert_eq!(shares(Mode::Split(0.75), CALM, 1, WORTH, &alone), [1.0]);
        assert!(shares(Mode::Auto, CALM, 999, WORTH, &[]).is_empty());
    }

    #[test]
    fn three_cards_share_the_work_too() {
        let three = [card(true, 0.1), card(false, 0.3), card(false, 0.6)];
        assert_eq!(shares(Mode::Auto, CALM, WORTH.one, WORTH, &three), [0.0, 0.0, 1.0], "the fastest that doesn't draw");
        let near = |a: Vec<f32>, b: [f32; 3]| assert!(a.iter().zip(b).all(|(a, b)| (a - b).abs() < 1e-5), "{a:?} {b:?}");
        near(shares(Mode::Auto, CALM, WORTH.all, WORTH, &three), [0.1, 0.3, 0.6]);
        near(shares(Mode::Split(0.9), CALM, 1, WORTH, &three), [0.1, 0.3, 0.6]);
        near(shares(Mode::Split(0.9), CALM, 1, WORTH, &three[1..]).into_iter().chain([0.0]).collect(), [1.0 / 3.0, 2.0 / 3.0, 0.0]);
    }

    #[test]
    fn hot_and_busy_cards_are_spared() {
        let with = |heat: f32, busy: f32| [View { heat, busy, ..BOTH[0] }, BOTH[1]];
        let one = |cards: &[View], game| shares(Mode::Auto, game, WORTH.one, WORTH, cards);
        assert_eq!(one(&with(70.0, 0.2), CALM), [1.0, 0.0]);
        assert_eq!(one(&with(90.0, 0.2), CALM), [0.0, 1.0], "too hot: the card that draws has time");
        assert_eq!(one(&with(90.0, 0.2), BUSY), [0.0, 0.0], "or else the CPU");
        assert_eq!(one(&with(60.0, 0.97), CALM), [0.0, 1.0], "no card idles while the other is full");
        assert_eq!(one(&with(60.0, 0.97), BUSY), [1.0, 0.0]);
        let all = shares(Mode::Auto, CALM, WORTH.all, WORTH, &with(80.0, 0.2));
        assert!((all[0] - 1.0 / 3.0).abs() < 1e-5, "half as much for a warm card: {all:?}");
        let boiling = [View { heat: 95.0, ..BOTH[0] }, View { heat: 95.0, ..BOTH[1] }];
        assert_eq!(shares(Mode::Auto, CALM, WORTH.all, WORTH, &boiling), [0.0, 0.0]);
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
