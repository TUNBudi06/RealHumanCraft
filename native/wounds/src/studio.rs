//! Paints the skins of all players away from the game's own thread, on a graphics card or on the CPU.

use std::collections::HashMap;
use std::sync::mpsc::{channel, Receiver, Sender};

use rhc_gpu::schedule::{shares, Game, Mode, View, Worth};
use rhc_gpu::{append, known_cards, numbers, Card, Outcome, Plain, Program, Task, Ticket};
use rhc_pace::crew;

use crate::skin::{paint, places, plan, Plan, Stroke, SIZE};

static PROGRAM: Program = Program { name: "skin", wgsl: include_str!("skin.wgsl"), ptx: None, work: false };
/// "Automatic" never sends pictures to a graphics card: bringing them back takes longer than painting them here, even
/// for 64 at once. See the numbers in docs/tahap-a.md. Whoever chooses a card still gets it.
const WORTH: Worth = Worth { one: usize::MAX, all: usize::MAX };
/// Pictures a card takes at once at most.
const BATCH: usize = 64;
const LATE: u32 = 4;

// SAFETY: a repr(C) struct of eight 4-byte numbers.
unsafe impl Plain for Stroke {}

struct Flight {
    ticket: Ticket,
    plans: Vec<(i32, Plan)>,
    late: u32,
}

#[derive(Default)]
pub struct Studio {
    waiting: Vec<(i32, Plan)>,
    away: Vec<Flight>,
    done: HashMap<i32, Vec<u32>>,
    cpu: Option<(Sender<Finished>, Receiver<Finished>)>,
    /// Pictures finished by a graphics card since the start.
    pub on_cards: usize,
}

type Finished = (i32, Vec<u32>);

impl Studio {
    /// Notes a picture for the next tick; a newer one replaces it.
    pub fn add(&mut self, id: i32, plan: Plan) {
        self.waiting.retain(|w| w.0 != id);
        self.waiting.push((id, plan));
    }

    /// Hands out what was noted, and takes in what is finished.
    pub fn tick(&mut self, mode: Mode, game: Game) {
        self.collect();
        while !self.waiting.is_empty() {
            let plans: Vec<_> = self.waiting.drain(..self.waiting.len().min(BATCH)).collect();
            self.hand_out(mode, game, plans);
        }
    }

    fn hand_out(&mut self, mode: Mode, game: Game, plans: Vec<(i32, Plan)>) {
        let cards = known_cards();
        let views: Vec<View> = cards.iter().map(|c| View::of(c, 1.0)).collect();
        let parts = shares(mode, game, plans.len(), WORTH, &views);
        let best = (0..cards.len()).filter(|&i| parts[i] > 0.0).max_by(|&a, &b| parts[a].total_cmp(&parts[b]));
        match best.filter(|&i| cards[i].ready()).and_then(|i| send(&cards[i], &plans)) {
            Some(ticket) => self.away.push(Flight { ticket, plans, late: 0 }),
            None => self.paint_here(plans),
        }
    }

    fn paint_here(&mut self, plans: Vec<(i32, Plan)>) {
        let sender = self.cpu.get_or_insert_with(channel).0.clone();
        crew::later(move || plans.into_iter().for_each(|(id, plan)| sender.send((id, paint(&plan))).unwrap_or_default()));
    }

    fn collect(&mut self) {
        if let Some((_, finished)) = &self.cpu {
            self.done.extend(finished.try_iter());
        }
        for mut flight in std::mem::take(&mut self.away) {
            match flight.ticket.check() {
                Outcome::Done(bytes, _) => {
                    let pixels: Vec<u32> = numbers(&bytes);
                    self.on_cards += flight.plans.len();
                    self.done.extend(flight.plans.iter().map(|p| p.0).zip(pixels.chunks_exact(SIZE * SIZE).map(<[u32]>::to_vec)));
                }
                Outcome::Waiting if flight.late < LATE => {
                    flight.late += 1;
                    self.away.push(flight);
                }
                _ => self.paint_here(flight.plans),
            }
        }
    }

    /// The finished picture, once.
    pub fn take(&mut self, id: i32) -> Option<Vec<u32>> {
        self.done.remove(&id)
    }
}

fn send(card: &'static Card, plans: &[(i32, Plan)]) -> Option<Ticket> {
    let (mut pictures, mut strokes, mut tables) = (vec![], vec![], vec![]);
    let mut count = 0;
    for (_, plan) in plans {
        append(&mut pictures, &[if plan.slim { (SIZE * SIZE) as u32 } else { 0 }, count]);
        for part in &plan.parts {
            count += part.len() as u32;
            append(&mut pictures, &[count]);
            append(&mut strokes, part);
        }
    }
    // An empty storage buffer is not allowed.
    append(&mut strokes, &[Stroke::default()]);
    append(&mut tables, &places(false));
    append(&mut tables, &places(true));
    let pixels = vec![0; plans.len() * SIZE * SIZE * 4];
    card.send(Task { program: &PROGRAM, buffers: vec![pictures, strokes, tables, pixels], groups: (plans.len() * SIZE * SIZE / 64) as u32 })
}

/// A player with some of everything.
fn wounded(i: usize) -> Plan {
    let mut input = vec![(i % 2) as f32, 0.7 * (i % 3) as f32 / 2.0, 200.0, 150.0, 120.0, 0.1, 0.0, 1.0, 0.0, 0.0];
    (0..6).for_each(|_| input.extend([0.2, -0.9, 0.1, 1.0]));
    input.push(3.0);
    for area in [
        [4.0, 1.0, 0.5, 0.3, 0.6, 0.0, 0.0, 0.0, 0.5],
        [2.0, 0.9, 0.1, 0.0, 0.0, 0.5, 0.0, 0.0, 0.0],
        [3.0, 0.6, 0.1, 0.0, 0.0, 0.0, 0.7, 0.5, 1.0],
    ] {
        input.extend(area);
        input.extend([0.0, 0.0]);
    }
    for m in 0..12 {
        let n = (m + i) as f32;
        input.extend([(m % 6) as f32, 0.1 + 0.07 * n % 0.9, 0.2 + 0.11 * n % 0.7, 1.0, (m % 5) as f32, 0.6]);
        input.extend([
            [1.0, 0.7, 0.3, 0.0][m % 4],
            [0.6, 0.0][m % 2],
            [0.0, 0.5, 0.0][m % 3],
            100.0 + n + if m % 2 == 0 { (1 << 21) as f32 } else { 0.0 },
            0.0,
        ]);
    }
    plan(&input).expect("the sample player is valid")
}

/// Paints one wounded player, to find out how fast this computer is.
pub fn rehearse() -> impl FnMut() {
    let plan = wounded(1);
    move || drop(std::hint::black_box(paint(&plan)))
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::Instant;

    /// Passes without doing anything on a machine without a graphics card.
    #[test]
    fn graphics_cards_paint_what_the_cpu_paints() {
        for card in rhc_gpu::cards() {
            assert!(card.open(), "{} did not open", card.name);
            let plans: Vec<_> = (0..6).map(|i| (i as i32, wounded(i))).collect();
            let Outcome::Done(bytes, _) = send(card, &plans).unwrap().wait() else { panic!("{} failed", card.name) };
            let theirs: Vec<u32> = numbers(&bytes);
            for ((id, plan), picture) in plans.iter().zip(theirs.chunks_exact(SIZE * SIZE)) {
                let ours = paint(plan);
                let painted = ours.iter().filter(|p| **p != 0).count();
                let off = |a: u32, b: u32| a.to_le_bytes().iter().zip(b.to_le_bytes()).any(|(a, b)| a.abs_diff(b) > 3);
                let wrong = ours.iter().zip(picture).filter(|(a, b)| off(**a, **b)).count();
                // Rounding may decide differently right at the edge of a patch.
                assert!(painted > 1000 && wrong * 200 < painted, "{}: {wrong} of {painted} pixels differ on player {id}", card.name);
            }
        }
    }

    #[test]
    fn every_picture_comes_back_wherever_it_is_painted() {
        rhc_gpu::cards().iter().for_each(|c| assert!(c.open()));
        let game = Game::default();
        for mode in [Mode::Cpu, Mode::Auto, Mode::Integrated, Mode::Discrete, Mode::Split(0.5)] {
            let mut studio = Studio::default();
            (0..70).for_each(|i| studio.add(i, wounded(i as usize)));
            studio.add(3, wounded(4));
            let start = Instant::now();
            let mut back = HashMap::new();
            while back.len() < 70 {
                assert!(start.elapsed().as_secs() < 20, "{mode:?}: only {} came back", back.len());
                studio.tick(mode, game);
                (0..70).for_each(|i| drop(studio.take(i).map(|p| back.insert(i, p))));
                std::thread::sleep(std::time::Duration::from_millis(20));
            }
            assert!(back[&3] == back[&4], "the newer plan replaces the older one");
            assert_eq!(studio.on_cards > 0, !matches!(mode, Mode::Cpu | Mode::Auto) && !known_cards().is_empty(), "{mode:?}");
        }
    }

    /// Not a check: `cargo test --release -- --ignored --nocapture` prints the numbers.
    #[test]
    #[ignore]
    fn print_benchmark() {
        for count in [1, 4, 8, 16, 32, 64] {
            let plans: Vec<_> = (0..count).map(|i| (i, wounded(i as usize))).collect();
            let start = Instant::now();
            (0..20).for_each(|_| plans.iter().for_each(|p| drop(std::hint::black_box(paint(&p.1)))));
            print!("{count} pictures: CPU {:.2} ms", start.elapsed().as_secs_f32() * 50.0);
            for card in rhc_gpu::cards().iter().filter(|c| c.open()) {
                (0..3).for_each(|_| drop(send(card, &plans).unwrap().wait()));
                let start = Instant::now();
                (0..20).for_each(|_| drop(send(card, &plans).unwrap().wait()));
                print!(", {} {:.2} ms", card.name, start.elapsed().as_secs_f32() * 50.0);
            }
            println!();
        }
    }
}
