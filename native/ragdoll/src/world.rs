//! All ragdolls of one client, stepped together once per tick on the CPU or a graphics card.

use std::time::Instant;

use rayon::prelude::*;

use crate::gpu::{self, Card, Job, Outcome};
use crate::rig;
use crate::solver::{merge_boxes, step, Aabb, Body, Link, State, MAX_BODIES, TICK};
use rhc_core::math::{v, V3};

/// Awake ragdolls from which "automatic" hands the work to a graphics card. See docs/tahap-2.md.
const GPU_FROM: usize = 30;
/// Ticks a graphics card may be late before the CPU takes over, and for how long.
const LATE: u32 = 4;
const COOL_DOWN: u32 = 200;
const SLEEP_AFTER: u32 = 12;
/// Ticks in one place before a ragdoll is braked, the speed it keeps per tick from then on, and
/// the ticks until it is stopped altogether.
const CREEP: u32 = 15;
const STOP: u32 = 40;
const SETTLE: f32 = 0.5;

pub struct Ragdoll {
    pub id: u32,
    pub bodies: Vec<Body>,
    pub states: Vec<State>,
    pub links: Vec<Link>,
    pub boxes: Vec<Aabb>,
    pub substeps: u32,
    pub water: f32,
    still: u32,
    /// Ticks in a row in which the body as a whole hardly moved.
    slow: u32,
}

impl Ragdoll {
    fn asleep(&self) -> bool {
        self.still >= SLEEP_AFTER
    }

    fn accept(&mut self, states: &[State]) {
        let sane =
            states.iter().all(|s| s.pos.len().is_finite() && s.rot.w.is_finite() && s.vel.len().is_finite() && s.spin.len().is_finite());
        if !sane {
            // Freeze in the last good pose.
            self.still = SLEEP_AFTER;
            return;
        }
        // Compares poses, not speeds: a resting stack always keeps a little solver speed.
        let moved =
            self.states.iter().zip(states).any(|(a, b)| (a.pos - b.pos).len() > 0.004 || (b.rot * a.rot.conj()).log().len() > 0.012);
        self.still = if moved { 0 } else { self.still + 1 };
        // The body as a whole: thin limbs can tremble long after it has landed.
        let (mut way, mut mass) = (V3::default(), 0.0);
        for ((a, b), body) in self.states.iter().zip(states).zip(&self.bodies) {
            way = way + (b.pos - a.pos) * (1.0 / body.inv_mass);
            mass += 1.0 / body.inv_mass;
        }
        // Even the first tick of a free fall is faster than this.
        self.slow = if way.len() > 0.02 * mass { 0 } else { self.slow + 1 };
        if self.slow > STOP {
            self.still = SLEEP_AFTER;
        }
        self.states.copy_from_slice(states);
        if self.slow > CREEP {
            // Otherwise limbs that press against the floor and their joints push it along for seconds.
            for s in &mut self.states {
                s.vel = s.vel * SETTLE;
                s.spin = s.spin * SETTLE;
            }
        }
    }

    fn advance(&mut self) {
        let mut next = self.states.clone();
        step(&self.bodies, &mut next, &self.links, &self.boxes, self.substeps, self.water);
        self.accept(&next);
    }

    /// The space whose blocks matter for the next tick.
    fn reach(&self) -> (V3, V3) {
        let (mut lo, mut hi) = (v(1e9, 1e9, 1e9), v(-1e9, -1e9, -1e9));
        for (b, s) in self.bodies.iter().zip(&self.states) {
            let r = v(b.radius, b.radius, b.radius) + v(0.1, 0.1, 0.1);
            let ahead = s.pos + s.vel * (2.0 * TICK);
            lo = lo.min(s.pos.min(ahead) - r);
            hi = hi.max(s.pos.max(ahead) + r);
        }
        (lo, hi)
    }
}

#[derive(Default)]
pub struct World {
    ragdolls: Vec<Ragdoll>,
    last_id: u32,
    job: Option<Job>,
    late: u32,
    cool_down: u32,
}

impl World {
    pub const fn new() -> World {
        World { ragdolls: vec![], last_id: 0, job: None, late: 0, cool_down: 0 }
    }

    /// Writes the body count, each part's body and each body's place. Returns the new id.
    pub fn add(&mut self, input: &[f32], out: &mut [f32]) -> Option<u32> {
        let rig = rig::build(input)?;
        let parts = rig.part_body.len();
        if out.len() < 1 + parts + rig.bodies.len() * 7 {
            return None;
        }
        out[0] = rig.bodies.len() as f32;
        for (o, b) in out[1..].iter_mut().zip(&rig.part_body) {
            *o = *b as f32;
        }
        write_places(&rig.states, &mut out[1 + parts..]);
        // Ids travel as floats, which are exact up to 2^24.
        self.last_id = self.last_id % 16_000_000 + 1;
        self.ragdolls.push(Ragdoll {
            id: self.last_id,
            bodies: rig.bodies,
            states: rig.states,
            links: rig.links,
            boxes: vec![],
            substeps: 8,
            water: -1e9,
            still: 0,
            slow: 0,
        });
        Some(self.last_id)
    }

    pub fn remove(&mut self, id: u32) {
        self.ragdolls.retain(|r| r.id != id);
    }

    pub fn clear(&mut self) {
        self.ragdolls.clear();
        self.job = None;
    }

    /// Input: mode, busy, then per ragdoll: id, distance, water, box count (-1: unchanged), boxes.
    /// Output: microseconds, card (-1: CPU), ragdolls, then per ragdoll: id, asleep, reach, bodies, places.
    /// Returns the floats written.
    pub fn tick(&mut self, input: &[f32], out: &mut [f32]) -> Option<usize> {
        let start = Instant::now();
        let (mode, busy) = (*input.first()? as u32, *input.get(1)? != 0.0);
        self.read(&input[2..])?;

        let card = self.choose(mode, busy);
        if let Some(job) = &self.job {
            match job.check(false) {
                Outcome::Done(states) => {
                    let mut at = 0;
                    for &(id, n) in &job.ids {
                        if let Some(r) = self.ragdolls.iter_mut().find(|r| r.id == id) {
                            r.accept(&states[at..at + n]);
                        }
                        at += n;
                    }
                    self.job = None;
                    self.late = 0;
                }
                Outcome::Waiting if self.late < LATE => self.late += 1,
                _ => {
                    self.job = None;
                    self.late = 0;
                    self.cool_down = COOL_DOWN;
                }
            }
        }
        let gpu = card.and_then(|(_, c)| c.ready()).filter(|_| self.cool_down == 0);
        self.cool_down = self.cool_down.saturating_sub(1);
        let on_card = gpu.is_some();
        if self.job.is_none() {
            match gpu {
                Some(gpu) => self.job = Some(gpu.start(self.ragdolls.iter().filter(|r| !r.asleep()))),
                None => step_on_cpu(&mut self.ragdolls),
            }
        }

        *out.get_mut(1)? = if on_card { card?.0 as f32 } else { -1.0 };
        *out.get_mut(2)? = self.ragdolls.len() as f32;
        let mut at = 3;
        for r in &self.ragdolls {
            let end = at + 9 + r.states.len() * 7;
            let o = out.get_mut(at..end)?;
            let (lo, hi) = r.reach();
            o[0] = r.id as f32;
            o[1] = r.asleep() as u32 as f32;
            o[2..5].copy_from_slice(&lo.array());
            o[5..8].copy_from_slice(&hi.array());
            o[8] = r.states.len() as f32;
            write_places(&r.states, &mut o[9..]);
            at = end;
        }
        out[0] = start.elapsed().as_secs_f32() * 1e6;
        Some(at)
    }

    fn read(&mut self, mut input: &[f32]) -> Option<()> {
        while !input.is_empty() {
            let (head, rest) = input.split_at_checked(4)?;
            input = rest;
            let count = head[3];
            let boxes = if count >= 0.0 {
                let (mine, rest) = input.split_at_checked(count as usize * 6)?;
                input = rest;
                Some(mine)
            } else {
                None
            };
            let Some(r) = self.ragdolls.iter_mut().find(|r| r.id == head[0] as u32) else { continue };
            // Far away nobody sees the difference.
            r.substeps = if head[1] < 24.0 {
                8
            } else if head[1] < 48.0 {
                5
            } else {
                3
            };
            r.water = head[2];
            if let Some(boxes) = boxes {
                let mut fresh: Vec<Aabb> =
                    boxes.chunks_exact(6).map(|b| Aabb { min: V3::from(b), max: V3::from(&b[3..]), ..Aabb::default() }).collect();
                merge_boxes(&mut fresh);
                if fresh != r.boxes {
                    if r.asleep() {
                        r.still = 0;
                        r.slow = 0;
                    }
                    r.boxes = fresh;
                }
            }
        }
        Some(())
    }

    fn choose(&self, mode: u32, busy: bool) -> Option<(usize, &'static Card)> {
        let awake = self.ragdolls.iter().filter(|r| !r.asleep()).count();
        choose(mode, busy, awake, gpu::known_cards().iter().map(|c| c.integrated)).map(|i| (i, &gpu::known_cards()[i]))
    }
}

/// Mode: 0 automatic, 1 integrated, 2 discrete, 3 CPU. Takes and returns positions in the card list.
fn choose(mode: u32, busy: bool, awake: usize, integrated: impl ExactSizeIterator<Item = bool> + Clone) -> Option<usize> {
    let cards = integrated.len();
    if awake == 0 || cards == 0 || mode == 3 || (mode == 0 && awake < GPU_FROM) {
        return None;
    }
    // A single busy card is already the bottleneck; more work would cost frames.
    if mode == 0 && busy && cards == 1 {
        return None;
    }
    let want_integrated = mode == 1 || (mode == 0 && busy);
    integrated.clone().position(|i| i == want_integrated).or(Some(0))
}

fn step_on_cpu(ragdolls: &mut [Ragdoll]) {
    let mut awake: Vec<&mut Ragdoll> = ragdolls.iter_mut().filter(|r| !r.asleep()).collect();
    if awake.len() < 4 {
        awake.iter_mut().for_each(|r| r.advance());
    } else {
        awake.par_iter_mut().for_each(|r| r.advance());
    }
}

fn write_places(states: &[State], out: &mut [f32]) {
    for (s, o) in states.iter().zip(out.chunks_exact_mut(7)) {
        o[..3].copy_from_slice(&s.pos.array());
        o[3..6].copy_from_slice(&s.rot.v.array());
        o[6] = s.rot.w;
    }
}

pub const BENCH_COUNTS: [usize; 5] = [1, 10, 50, 200, 1000];

/// Per count: count, CPU ms, then for each card the ms it blocks the game and the ms until its result is back.
pub fn bench() -> Vec<f32> {
    let mut out = vec![];
    for count in BENCH_COUNTS {
        let mut crowd: Vec<Ragdoll> = (0..count).map(sample).collect();
        let rounds = 20;
        step_on_cpu(&mut crowd);
        let start = Instant::now();
        for _ in 0..rounds {
            step_on_cpu(&mut crowd);
            crowd.iter_mut().for_each(|r| (r.still, r.slow) = (0, 0));
        }
        out.push(count as f32);
        out.push(start.elapsed().as_secs_f32() * 1000.0 / rounds as f32);
        for card in gpu::cards() {
            let (mut blocked, mut back) = (f32::NAN, f32::NAN);
            if let Some(gpu) = card.open() {
                gpu.start(crowd.iter()).check(true);
                (blocked, back) = (0.0, 0.0);
                for _ in 0..rounds {
                    let start = Instant::now();
                    let job = gpu.start(crowd.iter());
                    blocked += start.elapsed().as_secs_f32() * 1000.0 / rounds as f32;
                    if !matches!(job.check(true), Outcome::Done(_)) {
                        back = f32::NAN;
                    }
                    back += start.elapsed().as_secs_f32() * 1000.0 / rounds as f32;
                }
            }
            out.extend([blocked, back]);
        }
    }
    out
}

#[cfg(test)]
pub fn samples(count: usize) -> Vec<Ragdoll> {
    (0..count).map(sample).collect()
}

/// A falling person over a floor and a step, for the benchmark and the tests.
fn sample(i: usize) -> Ragdoll {
    let mut data = vec![0.0; rig::HEADER];
    data[..3].copy_from_slice(&[6.0, 0.6, 1.8]);
    data[3 + 1] = 0.05 * (i % 5) as f32;
    data[15] = 1.0;
    // Pivot, half width, length, percent of weight, x limits, bend limits.
    type Box = (V3, f32, f32, f32, [f32; 2], [f32; 2]);
    let parts: [Box; 6] = [
        (v(0.0, 1.5, 0.0), 0.25, -0.5, 8.0, [-40.0, 50.0], [0.0; 2]),
        (v(0.0, 1.5, 0.0), 0.25, 0.75, 44.0, [0.0; 2], [0.0; 2]),
        (v(0.31, 1.37, 0.0), 0.12, 0.75, 6.0, [-170.0, 50.0], [-140.0, 0.0]),
        (v(-0.31, 1.37, 0.0), 0.12, 0.75, 6.0, [-170.0, 50.0], [-140.0, 0.0]),
        (v(0.12, 0.75, 0.0), 0.12, 0.75, 18.0, [-110.0, 25.0], [0.0, 130.0]),
        (v(-0.12, 0.75, 0.0), 0.12, 0.75, 18.0, [-110.0, 25.0], [0.0, 130.0]),
    ];
    for (k, (pivot, wide, long, share, x, bend)) in parts.into_iter().enumerate() {
        let mut p = [0.0; rig::PART];
        // Model space: x and y point the other way.
        for m in [0, 12] {
            p[m] = -1.0;
            p[m + 4] = -1.0;
            p[m + 8] = 1.0;
        }
        p[9..12].copy_from_slice(&(pivot + v(0.0, 0.3, 0.0)).array());
        p[21..24].copy_from_slice(&[-wide, long.min(0.0), -0.12]);
        p[24..27].copy_from_slice(&[wide, long.max(0.0), 0.12]);
        p[27] = -1.0;
        p[28] = if k == 1 { -1.0 } else { 1.0 };
        p[29] = share;
        p[30] = 5.0;
        p[31..37].copy_from_slice(&[x[0], -30.0, -30.0, x[1], 30.0, 30.0]);
        if k >= 2 {
            p[37] = 0.5;
            p[38] = bend[0];
            p[41] = bend[1];
        }
        data.extend(p);
    }
    let rig = rig::build(&data).expect("the sample person is valid");
    let mut boxes = vec![];
    for x in -8..8 {
        for z in -8..8 {
            boxes.push(Aabb { min: v(x as f32, -1.0, z as f32), max: v(x as f32 + 1.0, 0.0, z as f32 + 1.0), ..Aabb::default() });
        }
    }
    boxes.push(Aabb { min: v(1.0, 0.0, -1.0), max: v(2.0, 0.5, 0.0), ..Aabb::default() });
    merge_boxes(&mut boxes);
    debug_assert!(rig.bodies.len() <= MAX_BODIES);
    Ragdoll {
        id: i as u32 + 1,
        bodies: rig.bodies,
        states: rig.states,
        links: rig.links,
        boxes,
        substeps: 8,
        water: -1e9,
        still: 0,
        slow: 0,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn widest_joint_gap(r: &Ragdoll) -> f32 {
        r.bodies.iter().enumerate().filter(|(_, b)| b.parent >= 0).fold(0.0, |worst, (i, b)| {
            let (p, s) = (&r.states[b.parent as usize], &r.states[i]);
            worst.max((p.pos + p.rot.turn(b.on_parent) - s.pos - s.rot.turn(b.on_self)).len())
        })
    }

    fn widest_bend(r: &Ragdoll) -> f32 {
        r.bodies.iter().enumerate().filter(|(_, b)| b.parent >= 0).fold(0.0, |worst, (i, b)| {
            let a = (r.states[b.parent as usize].rot.conj() * r.states[i].rot * b.rest.conj()).log();
            let over = (a - a.max(b.lo).min(b.hi)).array();
            over.iter().fold(worst, |w, o| w.max(o.abs()))
        })
    }

    #[test]
    fn people_fall_settle_and_stay_in_one_piece() {
        // Different speeds, so they land on their face, their side and over the step.
        for i in 0..40 {
            let mut r = sample(0);
            let angle = i as f32 * 0.9;
            for s in &mut r.states {
                s.vel = v(angle.cos(), 0.1, angle.sin()) * (0.5 + i as f32 * 0.15);
            }
            assert_eq!(r.bodies.len(), 10, "six parts, four of them bent");
            assert!((r.bodies.iter().map(|b| 1.0 / b.inv_mass).sum::<f32>() - 70.0).abs() < 0.5);
            let mut ticks = 0;
            while !r.asleep() && ticks < 400 {
                r.advance();
                ticks += 1;
                assert!(widest_joint_gap(&r) < 0.12, "{i}, tick {ticks}: gap {}", widest_joint_gap(&r));
            }
            let lowest = r.states.iter().map(|s| s.pos.y).fold(9.0, f32::min);
            let highest = r.states.iter().map(|s| s.pos.y).fold(0.0, f32::max);
            println!("{i}: {ticks} ticks, heights {lowest:.2}..{highest:.2}, over limit {:.2}", widest_bend(&r));
            assert!(r.asleep(), "{i}: still moving after 20 seconds");
            assert!(lowest > 0.05 && highest < 1.2, "{i}: {lowest}..{highest}");
            assert!(widest_bend(&r) < 0.3, "{i}: over the joint limit by {}", widest_bend(&r));
        }
    }

    #[test]
    fn thin_limbs_come_to_rest_lying_down() {
        let mut awake = 0;
        // The first ones die without any push, near and far from the player.
        for i in 0..90 {
            let mut r = sample(0);
            r.substeps = [8, 5, 3][i % 3];
            for b in &mut r.bodies[2..] {
                b.half = b.half.times(v(0.5, 1.0, 0.5));
                b.radius = b.half.len();
            }
            let angle = i as f32 * 0.9;
            for s in &mut r.states {
                s.vel = v(angle.cos(), 0.1, angle.sin()) * ((i / 3) as f32 * 0.2);
            }
            (0..100).for_each(|_| r.advance());
            awake += usize::from(!r.asleep());
            let highest = r.states.iter().map(|s| s.pos.y).fold(0.0, f32::max);
            assert!(highest < 1.2, "{i}: stopped standing, {highest} high");
        }
        assert!(awake <= 3, "{awake} of 90 still tremble after 5 seconds");
    }

    #[test]
    fn creeping_is_braked_but_falling_is_not() {
        let speed_after = |per_tick: f32, ticks: u32| {
            let mut r = sample(0);
            for _ in 0..ticks {
                let mut next = r.states.clone();
                for s in &mut next {
                    s.pos.x += per_tick;
                    s.vel = v(1.0, 0.0, 0.0);
                }
                r.accept(&next);
            }
            r.states[0].vel.x
        };
        assert_eq!(speed_after(0.01, CREEP), 1.0);
        assert_eq!(speed_after(0.01, CREEP + 1), SETTLE);
        // The first tick of a free fall with the fewest steps.
        let h = TICK / 3.0;
        assert_eq!(speed_after(18.0 * h * h * 6.0, 100), 1.0);
    }

    #[test]
    fn slime_wobbles_and_recovers_its_shape() {
        let mut data = vec![0.0; rig::HEADER];
        data[..4].copy_from_slice(&[1.0, 1.0, 1.0, 2.0]);
        data[15] = -1.0;
        let mut p = [0.0; rig::PART];
        for m in [0, 12] {
            (p[m], p[m + 4], p[m + 8]) = (1.0, 1.0, 1.0);
        }
        p[10] = 2.0;
        p[21..24].copy_from_slice(&[-0.5; 3]);
        p[24..27].copy_from_slice(&[0.5; 3]);
        (p[27], p[28]) = (-1.0, -1.0);
        data.extend(p);
        let rig = rig::build(&data).unwrap();
        let mut r = Ragdoll { bodies: rig.bodies, states: rig.states, links: rig.links, ..sample(0) };
        let height = |r: &Ragdoll| r.states[2].pos.y - r.states[0].pos.y;
        let (rest, mut flattest) = (height(&r), 9.0f32);
        for _ in 0..200 {
            r.advance();
            flattest = flattest.min(height(&r));
        }
        println!("rest {rest}, flattest {flattest}, final {}", height(&r));
        assert!(flattest < 0.85 * rest, "not soft: {flattest} of {rest}");
        assert!((height(&r) - rest).abs() < 0.15 * rest, "stays flat: {}", height(&r));
    }

    #[test]
    fn a_body_that_starts_in_the_floor_comes_up() {
        let mut r = sample(0);
        for s in &mut r.states {
            s.pos.y -= 0.8;
        }
        r.boxes = vec![Aabb { min: v(-3.0, -1.0, -3.0), max: v(3.0, 0.0, 3.0), ..Aabb::default() }];
        for _ in 0..60 {
            r.advance();
        }
        let lowest = r.states.iter().map(|s| s.pos.y).fold(9.0, f32::min);
        assert!(lowest > 0.0, "{lowest}");
    }

    #[test]
    fn bad_input_is_refused() {
        assert!(rig::build(&[]).is_none());
        let mut data = vec![0.0; rig::HEADER + rig::PART];
        data[0] = 2.0;
        assert!(rig::build(&data).is_none(), "fewer parts than announced");
        data[0] = 1.0;
        data[20] = f32::NAN;
        assert!(rig::build(&data).is_none(), "not a number");
        let mut w = World::new();
        let mut out = [0.0; 64];
        assert!(w.tick(&[3.0, 0.0, 1.0, 0.0, 0.0, 5.0], &mut out).is_none(), "boxes missing");
        assert_eq!(w.tick(&[3.0, 0.0], &mut out), Some(3));
    }

    #[test]
    fn work_goes_to_the_right_card() {
        let two = [false, true].into_iter();
        assert_eq!(choose(0, false, GPU_FROM, two.clone()), Some(0));
        assert_eq!(choose(0, true, GPU_FROM, two.clone()), Some(1), "shaders busy on the big card");
        assert_eq!(choose(0, false, 5, two.clone()), None, "too little work");
        assert_eq!(choose(1, false, 1, two.clone()), Some(1));
        assert_eq!(choose(2, true, 1, two.clone()), Some(0));
        assert_eq!(choose(3, false, 999, two), None);
        assert_eq!(choose(0, true, GPU_FROM, [true].into_iter()), None, "only card is busy");
        assert_eq!(choose(2, false, 1, [true].into_iter()), Some(0), "takes what there is");
        assert_eq!(choose(0, false, 999, [].into_iter()), None);
    }

    #[test]
    fn floor_becomes_one_box() {
        assert_eq!(sample(0).boxes.len(), 2);
    }

    /// Not a check: `cargo test --release -- --ignored --nocapture` prints the numbers.
    #[test]
    #[ignore]
    fn print_benchmark() {
        println!("count, cpu ms, then blocked/back ms for {:?}", gpu::cards().iter().map(|c| &c.name).collect::<Vec<_>>());
        for row in bench().chunks(2 + 2 * gpu::cards().len()) {
            println!("{row:.3?}");
        }
    }

    /// Passes without doing anything on a machine without a graphics card.
    #[test]
    fn graphics_cards_agree_with_the_cpu() {
        for card in gpu::cards() {
            let gpu = card.open().unwrap_or_else(|| panic!("{} did not open", card.name));
            let mut crowd: Vec<Ragdoll> = (0..20).map(sample).collect();
            // While falling the two must match closely; after impacts rounding makes them drift apart.
            for _ in 0..4 {
                let Outcome::Done(states) = gpu.start(crowd.iter()).check(true) else { panic!("{} failed", card.name) };
                step_on_cpu(&mut crowd);
                for (a, b) in crowd.iter().flat_map(|r| &r.states).zip(&states) {
                    assert!((a.pos - b.pos).len() < 0.005, "{}: {:?} {:?}", card.name, a.pos, b.pos);
                }
            }
            println!("{} agrees", card.name);
        }
    }
}
