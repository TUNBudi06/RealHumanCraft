//! All ragdolls of one client, stepped together once per tick on the CPU, a graphics card or several.

use std::collections::HashSet;
use std::time::Instant;

use crate::forces::{self, Capsule, Limbs, Neighbour, Orders};
use crate::gpu::{self, Flight};
use crate::rig::{self, Rig, Role};
use crate::solver::{merge_boxes, step, Aabb, Body, Link, State, MAX_BODIES, ROUGH, TICK};
use rhc_core::math::{v, Quat, V3};
use rhc_gpu::schedule::{balance, shares, Cuda, Game, Mode, Race, View, Worth};
use rhc_gpu::{cards, known_cards, Card, Outcome};
use rhc_pace::{crew, wide::wide};

/// Awake ragdolls from which "automatic" uses a graphics card, and all of them. See docs/tahap-a.md.
const WORTH: Worth = Worth { one: 12, all: 600 };
/// Ticks a graphics card may be late before the CPU takes over, and for how long.
const LATE: u32 = 4;
const COOL_DOWN: u32 = 200;
const SLEEP_AFTER: u32 = 12;
/// Ticks in one place before a ragdoll is braked, the speed it keeps per tick from then on, and
/// the ticks until it is stopped altogether.
const CREEP: u32 = 15;
const STOP: u32 = 40;
const SETTLE: f32 = 0.5;
/// Steps per tick close to the player, further away and far away, and the blocks where each of the last two begins.
const STEPS: [u32; 3] = [8, 5, 3];
const FAR: [f32; 2] = [24.0, 48.0];
/// How much nearer the far away begins for each level of detail.
const DETAIL: [f32; 4] = [1.0, 0.7, 0.45, 0.25];
/// Ragdolls from which more than one core is worth waking.
const SHARED_FROM: usize = 4;
/// Floats per ragdoll in front of its places.
const REPORT: usize = 11;
/// Change of stiffness that is worth new joint limits.
const STIFFER: f32 = 0.05;

pub struct Ragdoll {
    pub id: u32,
    pub bodies: Vec<Body>,
    roles: Vec<Role>,
    /// Joint limits of a healthy, limp body.
    free: Vec<(V3, V3)>,
    pub states: Vec<State>,
    /// Room for the next tick, so that no tick needs new memory.
    next: Vec<State>,
    pub links: Vec<Link>,
    pub boxes: Vec<Aabb>,
    pub substeps: u32,
    pub water: f32,
    still: u32,
    /// Ticks in a row in which the body as a whole hardly moved.
    slow: u32,
    age: u32,
    orders: Orders,
    /// Stiffness and broken bones that the joint limits stand for now.
    tightened: (f32, u32),
    /// The hardest blow of the last tick in blocks per second, and the body that got it.
    impact: (f32, usize),
}

impl Ragdoll {
    fn new(id: u32, rig: Rig) -> Ragdoll {
        Ragdoll {
            id,
            free: rig.bodies.iter().map(|b| (b.lo, b.hi)).collect(),
            bodies: rig.bodies,
            roles: rig.roles,
            states: rig.states,
            next: vec![],
            links: rig.links,
            boxes: vec![],
            substeps: STEPS[0],
            water: -1e9,
            still: 0,
            slow: 0,
            age: 0,
            orders: Orders::default(),
            tightened: (0.0, 0),
            impact: (0.0, 0),
        }
    }

    fn wake(&mut self) {
        (self.still, self.slow) = (0, 0);
    }

    /// Muscles, hands, water and other people, before the solver moves anything.
    fn prepare(&mut self) {
        let wanted = (self.orders.stiff, self.orders.broken);
        if (wanted.0 - self.tightened.0).abs() > STIFFER || wanted.1 != self.tightened.1 {
            forces::tighten(&mut self.bodies, &self.free, &self.states, wanted.0, wanted.1);
            self.tightened = wanted;
        }
        let mut limbs = Limbs { bodies: &self.bodies, roles: &self.roles, states: &mut self.states, age: self.age, seed: self.id };
        if forces::apply(&mut limbs, &self.orders) {
            self.wake();
        }
        self.age += 1;
    }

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
        // What a joint or a block takes away from a body at once; gravity and muscles need longer.
        self.impact = self.states.iter().zip(states).enumerate().fold((0.0, 0), |worst, (i, (a, b))| {
            let lost = (a.vel - b.vel).len();
            if lost > worst.0 {
                (lost, i)
            } else {
                worst
            }
        });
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
        let mut next = std::mem::take(&mut self.next);
        next.clone_from(&self.states);
        wide(|| step(&self.bodies, &mut next, &self.links, &self.boxes, self.substeps, self.water));
        self.accept(&next);
        self.next = next;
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

/// One graphics card as the ragdolls see it.
struct Lane {
    flight: Option<Flight>,
    cool_down: u32,
    /// Its part when all cards should finish together.
    speed: f32,
    race: Race,
    /// It went through CUDA last time.
    cuda: bool,
    /// Its part of the last tick, and the seconds it needed for its last work.
    share: f32,
    seconds: f32,
}

impl Lane {
    fn new() -> Lane {
        Lane { flight: None, cool_down: 0, speed: 0.5, race: Race::default(), cuda: false, share: 0.0, seconds: 0.0 }
    }

    /// The card itself, or the same one through CUDA when the work is heavy enough and CUDA has earned it.
    fn way(&self, card: &'static Card, wish: Cuda, heavy: bool) -> &'static Card {
        if wish == Cuda::Never || !heavy {
            return card;
        }
        let twin = card.with_cuda(&gpu::PROGRAM);
        if wish == Cuda::Auto && self.race.over() && !self.race.cuda_next() {
            // Its memory is better used by the game.
            twin.into_iter().for_each(Card::close);
            return card;
        }
        match twin.filter(|c| c.ready()) {
            Some(twin) if wish == Cuda::Always || self.race.cuda_next() => twin,
            _ => card,
        }
    }
}

pub struct World {
    ragdolls: Vec<Ragdoll>,
    last_id: u32,
    /// In the order of the cards.
    lanes: Vec<Lane>,
    /// When to use CUDA, and from how many ragdolls on.
    pub cuda: (Cuda, usize),
}

impl Default for World {
    fn default() -> World {
        World::new()
    }
}

impl World {
    pub const fn new() -> World {
        World { ragdolls: vec![], last_id: 0, lanes: vec![], cuda: (Cuda::Auto, 50) }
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
        self.ragdolls.push(Ragdoll::new(self.last_id, rig));
        Some(self.last_id)
    }

    pub fn remove(&mut self, id: u32) {
        self.ragdolls.retain(|r| r.id != id);
    }

    /// Someone turns a body over: all of it half a turn about the line from one end to the other, so joints stay
    /// as they are, and no lower than it lay.
    pub fn roll(&mut self, id: u32) {
        // What a card is working on would undo it.
        self.lanes.iter_mut().for_each(|l| l.flight = None);
        let Some(r) = self.ragdolls.iter_mut().find(|r| r.id == id) else { return };
        let count = r.states.len() as f32;
        let middle = r.states.iter().fold(V3::default(), |sum, s| sum + s.pos) * (1.0 / count);
        let flat = |p: V3| v(p.x, 0.0, p.z);
        let far = r.states.iter().map(|s| flat(s.pos - middle)).fold(V3::default(), |a, b| if b.len() > a.len() { b } else { a });
        let turn = Quat { v: far.unit_or(v(0.0, 0.0, 1.0)), w: 0.0 };
        let low = |states: &[State]| states.iter().fold(f32::MAX, |low, s| low.min(s.pos.y));
        let before = low(&r.states);
        for s in &mut r.states {
            s.pos = middle + turn.turn(s.pos - middle);
            s.rot = turn * s.rot;
            (s.vel, s.spin) = (V3::default(), V3::default());
        }
        let lift = before - low(&r.states) + 0.05;
        r.states.iter_mut().for_each(|s| s.pos.y += lift);
        r.wake();
    }

    pub fn clear(&mut self) {
        self.ragdolls.clear();
        self.lanes.iter_mut().for_each(|l| l.flight = None);
    }

    /// Input: mode, percent for the discrete card, busy, the card that draws the game or -1, level of detail, then per
    /// ragdoll what `Orders::read` takes, ending with the box count (-1: unchanged), and the boxes with their
    /// roughness.
    /// Output: microseconds, cards that got work (one bit each), ragdolls, then per ragdoll: id, asleep, reach, the
    /// hardest blow and the body that got it, bodies, places. Returns the floats written.
    pub fn tick(&mut self, input: &[f32], out: &mut [f32]) -> Option<usize> {
        let start = Instant::now();
        let (head, rest) = input.split_at_checked(5)?;
        self.read(rest, DETAIL[(head[4] as usize).min(DETAIL.len() - 1)])?;
        self.collect();
        let used = self.hand_out(Mode::read(head[0], head[1]), Game::read(head[2], head[3]), known_cards());

        *out.get_mut(1)? = used as f32;
        *out.get_mut(2)? = self.ragdolls.len() as f32;
        let mut at = 3;
        for r in &self.ragdolls {
            let end = at + REPORT + r.states.len() * 7;
            let o = out.get_mut(at..end)?;
            let (lo, hi) = r.reach();
            o[0] = r.id as f32;
            o[1] = r.asleep() as u32 as f32;
            o[2..5].copy_from_slice(&lo.array());
            o[5..8].copy_from_slice(&hi.array());
            (o[8], o[9]) = if r.asleep() { (0.0, 0.0) } else { (r.impact.0, r.impact.1 as f32) };
            o[10] = r.states.len() as f32;
            write_places(&r.states, &mut o[REPORT..]);
            at = end;
        }
        out[0] = start.elapsed().as_secs_f32() * 1e6;
        Some(at)
    }

    /// Takes over whatever the cards have finished.
    fn collect(&mut self) {
        let mut seconds = vec![0.0; self.lanes.len()];
        for (lane, seconds) in self.lanes.iter_mut().zip(&mut seconds) {
            lane.cool_down = lane.cool_down.saturating_sub(1);
            let Some(flight) = &mut lane.flight else { continue };
            match flight.ticket.check() {
                Outcome::Done(bytes, spent) => {
                    let states: Vec<State> = rhc_gpu::numbers(&bytes);
                    let mut at = 0;
                    for &(id, n) in &flight.ids {
                        if let Some(r) = self.ragdolls.iter_mut().find(|r| r.id == id) {
                            r.accept(&states[at..at + n]);
                        }
                        at += n;
                    }
                    lane.race.note(flight.cuda, spent / flight.ids.len() as f32);
                    (lane.flight, lane.seconds, *seconds) = (None, spent, spent);
                }
                Outcome::Waiting if flight.late < LATE => flight.late += 1,
                _ => {
                    // So late that it can't win the race any more.
                    lane.race.note(flight.cuda, 1.0);
                    (lane.flight, lane.cool_down) = (None, COOL_DOWN);
                }
            }
        }
        let mut speeds: Vec<f32> = self.lanes.iter().map(|l| l.speed).collect();
        balance(&mut speeds, &seconds);
        self.lanes.iter_mut().zip(speeds).for_each(|(l, s)| l.speed = s);
    }

    /// Starts the next tick on the cards, and does the rest here. Returns the cards in use, one bit each.
    fn hand_out(&mut self, mode: Mode, game: Game, cards: &'static [Card]) -> u32 {
        self.lanes.resize_with(cards.len(), Lane::new);
        let away: HashSet<u32> = self.lanes.iter().filter_map(|l| l.flight.as_ref()).flat_map(|f| f.ids.iter().map(|i| i.0)).collect();
        for r in self.ragdolls.iter_mut().filter(|r| !away.contains(&r.id)) {
            r.prepare();
        }
        self.part(&away);
        let awake = self.ragdolls.iter().filter(|r| !r.asleep()).count();
        let views: Vec<View> = cards.iter().zip(&self.lanes).map(|(c, l)| View::of(c, l.speed)).collect();
        let mut parts = shares(mode, game, awake, WORTH, &views);
        for ((part, lane), card) in parts.iter_mut().zip(&self.lanes).zip(cards) {
            if *part > 0.0 && (lane.cool_down > 0 || !card.ready()) {
                *part = 0.0;
            }
        }
        // What a broken card should have done goes to the others.
        let all: f32 = parts.iter().sum();
        let here: Vec<&Ragdoll> = self.ragdolls.iter().filter(|r| !r.asleep() && !away.contains(&r.id)).collect();
        let (mut at, mut used, mut sent) = (0, 0, HashSet::new());
        for (i, lane) in self.lanes.iter_mut().enumerate() {
            lane.share = if all > 0.0 { parts[i] / all } else { 0.0 };
            if lane.flight.is_some() {
                used |= 1 << i;
                continue;
            }
            let last = parts[i + 1..].iter().all(|p| *p == 0.0);
            let count = if last && lane.share > 0.0 { here.len() } else { (lane.share * awake as f32).round() as usize };
            let mine = &here[at..(at + count).min(here.len())];
            if mine.is_empty() {
                continue;
            }
            let way = lane.way(&cards[i], self.cuda.0, mine.len() >= self.cuda.1);
            if let Some(mut flight) = gpu::start(way, mine) {
                lane.cuda = !std::ptr::eq(way, &cards[i]);
                flight.cuda = lane.cuda;
                sent.extend(mine.iter().map(|r| r.id));
                lane.flight = Some(flight);
                used |= 1 << i;
                at += mine.len();
            }
        }
        step_on_cpu(&mut self.ragdolls, |r| !away.contains(&r.id) && !sent.contains(&r.id));
        used
    }

    /// Ragdolls that touch push each other away. Those on a card can't be moved now, but others can lean on them.
    fn part(&mut self, away: &HashSet<u32>) {
        let reach: Vec<(V3, V3)> = self.ragdolls.iter().map(Ragdoll::reach).collect();
        let mut capsules: Vec<Vec<Capsule>> = vec![];
        capsules.resize_with(self.ragdolls.len(), Vec::new);
        let shape = |all: &mut Vec<Vec<Capsule>>, i: usize, r: &Ragdoll| {
            if all[i].is_empty() {
                forces::capsules(&r.bodies, &r.states, r.orders.place, &mut all[i]);
            }
        };
        for i in 1..self.ragdolls.len() {
            for k in 0..i {
                let (front, back) = self.ragdolls.split_at_mut(i);
                let (a, b) = (&mut front[k], &mut back[0]);
                let way = b.orders.place - a.orders.place;
                let ((lo, hi), (lo2, hi2)) = (reach[k], (reach[i].0 + way, reach[i].1 + way));
                let apart = lo.max(lo2) - hi.min(hi2);
                if a.asleep() && b.asleep() || apart.x > 0.0 || apart.y > 0.0 || apart.z > 0.0 {
                    continue;
                }
                shape(&mut capsules, k, a);
                shape(&mut capsules, i, b);
                let held = |r: &Ragdoll| r.asleep() || away.contains(&r.id);
                let (held, held2) = (held(a), held(b));
                let hard = forces::apart(
                    &mut Neighbour { bodies: &a.bodies, states: &mut a.states, capsules: &capsules[k], fixed: held, age: a.age },
                    &mut Neighbour { bodies: &b.bodies, states: &mut b.states, capsules: &capsules[i], fixed: held2, age: b.age },
                );
                if hard {
                    [a, b].into_iter().filter(|r| r.asleep()).for_each(Ragdoll::wake);
                }
            }
        }
    }

    /// For each card the part of the work it got last, the milliseconds its last work took, and 1 if that was CUDA.
    pub fn load(&self) -> impl Iterator<Item = [f32; 3]> + '_ {
        self.lanes.iter().map(|l| [l.share, l.seconds * 1000.0, f32::from(u8::from(l.cuda))])
    }

    fn read(&mut self, mut input: &[f32], detail: f32) -> Option<()> {
        while !input.is_empty() {
            let (id, orders, count, rest) = Orders::read(input)?;
            input = rest;
            let boxes = if count >= 0.0 {
                let (mine, rest) = input.split_at_checked(count as usize * 7)?;
                input = rest;
                Some(mine)
            } else {
                None
            };
            let Some(r) = self.ragdolls.iter_mut().find(|r| r.id == id) else { continue };
            // Far away nobody sees the difference.
            r.substeps = STEPS[FAR.iter().filter(|f| orders.distance >= **f * detail).count()];
            r.water = orders.water;
            r.orders = orders;
            if let Some(boxes) = boxes {
                let mut fresh: Vec<Aabb> =
                    boxes.chunks_exact(7).map(|b| Aabb { min: V3::from(b), rough: b[6], max: V3::from(&b[3..]), pad1: 0.0 }).collect();
                merge_boxes(&mut fresh);
                if fresh != r.boxes {
                    if r.asleep() {
                        r.wake();
                    }
                    r.boxes = fresh;
                }
            }
        }
        Some(())
    }
}

fn step_on_cpu(ragdolls: &mut [Ragdoll], mine: impl Fn(&Ragdoll) -> bool) {
    let mut awake: Vec<&mut Ragdoll> = Vec::with_capacity(ragdolls.len());
    awake.extend(ragdolls.iter_mut().filter(|r| !r.asleep() && mine(r)));
    crew::together(&mut awake, SHARED_FROM, |r| r.advance());
}

fn write_places(states: &[State], out: &mut [f32]) {
    for (s, o) in states.iter().zip(out.chunks_exact_mut(7)) {
        o[..3].copy_from_slice(&s.pos.array());
        o[3..6].copy_from_slice(&s.rot.v.array());
        o[6] = s.rot.w;
    }
}

pub const BENCH_COUNTS: [usize; 5] = [1, 10, 50, 200, 1000];

/// Per count: count, CPU ms, then for each card, for all together and for CUDA the ms they block the game and until
/// all is back; not a number where that can't be.
pub fn bench() -> Vec<f32> {
    const ROUNDS: usize = 20;
    let mut out = vec![];
    for count in BENCH_COUNTS {
        let crowd: Vec<Ragdoll> = (0..count).map(sample).collect();
        let mut tick = rehearse(count);
        tick();
        let start = Instant::now();
        (0..ROUNDS).for_each(|_| tick());
        out.push(count as f32);
        out.push(start.elapsed().as_secs_f32() * 1000.0 / ROUNDS as f32);
        let all: Vec<&Ragdoll> = crowd.iter().collect();
        let open: Vec<&'static Card> = cards().iter().filter(|c| c.open()).collect();
        for card in cards() {
            out.extend(time(&all, if card.open() { std::slice::from_ref(&card) } else { &[] }, ROUNDS));
        }
        out.extend(time(&all, if open.len() > 1 { &open } else { &[] }, ROUNDS));
        let cuda: Vec<_> = open.iter().filter_map(|c| c.with_cuda(&gpu::PROGRAM)).filter(|c| c.open()).take(1).collect();
        out.extend(time(&all, &cuda, ROUNDS));
    }
    out
}

/// Falling people on the CPU, to find out how fast it is: each call moves all of them by one tick.
pub fn rehearse(count: usize) -> impl FnMut() {
    let mut crowd: Vec<Ragdoll> = (0..count).map(sample).collect();
    move || {
        step_on_cpu(&mut crowd, |_| true);
        crowd.iter_mut().for_each(|r| (r.still, r.slow) = (0, 0));
    }
}

/// Milliseconds until a card has moved 1000 ragdolls by one tick; not a number when it can't.
pub fn speed(card: &'static Card) -> f32 {
    let crowd: Vec<Ragdoll> = (0..1000).map(sample).collect();
    time(&crowd.iter().collect::<Vec<_>>(), if card.open() { std::slice::from_ref(&card) } else { &[] }, 5)[1]
}

/// Average ms until everything was sent, and until everything was back.
fn time(crowd: &[&Ragdoll], cards: &[&'static Card], rounds: usize) -> [f32; 2] {
    let mut speeds = vec![1.0 / cards.len() as f32; cards.len()];
    let (mut blocked, mut back) = (0.0, 0.0);
    // The first rounds find out how fast each card is.
    for round in 0..rounds * 2 {
        let start = Instant::now();
        let mut at = 0;
        let mut flights = vec![];
        for (i, (card, speed)) in cards.iter().zip(&speeds).enumerate() {
            let end = if i + 1 == cards.len() { crowd.len() } else { (at + (speed * crowd.len() as f32) as usize).min(crowd.len()) };
            flights.push((i, (end > at).then(|| gpu::start(card, &crowd[at..end])).flatten()));
            at = end;
        }
        let sent = start.elapsed().as_secs_f32();
        let mut seconds = vec![0.0; cards.len()];
        for (i, flight) in flights {
            match flight.map(|f| f.ticket.wait()) {
                Some(Outcome::Done(_, spent)) => seconds[i] = spent,
                Some(_) => return [f32::NAN; 2],
                None => {}
            }
        }
        balance(&mut speeds, &seconds);
        if round >= rounds {
            blocked += sent * 1000.0 / rounds as f32;
            back += start.elapsed().as_secs_f32() * 1000.0 / rounds as f32;
        }
    }
    if cards.is_empty() {
        [f32::NAN; 2]
    } else {
        [blocked, back]
    }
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
        (v(0.0, 1.5, 0.0), 0.25, 0.75, 44.0, [0.0; 2], [-55.0, 15.0]),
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
        p[30] = [13.0, 21.0, 37.0, 29.0, 53.0, 45.0][k];
        p[31..37].copy_from_slice(&[x[0], -30.0, -30.0, x[1], 30.0, 30.0]);
        if k >= 1 {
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
            boxes.push(Aabb { min: v(x as f32, -1.0, z as f32), max: v(x as f32 + 1.0, 0.0, z as f32 + 1.0), rough: ROUGH, pad1: 0.0 });
        }
    }
    boxes.push(Aabb { min: v(1.0, 0.0, -1.0), max: v(2.0, 0.5, 0.0), rough: ROUGH, pad1: 0.0 });
    merge_boxes(&mut boxes);
    debug_assert!(rig.bodies.len() <= MAX_BODIES);
    let mut r = Ragdoll { boxes, ..Ragdoll::new(i as u32 + 1, rig) };
    // Far from the others.
    r.orders.place = v(20.0 * i as f32, 0.0, 0.0);
    r
}

#[cfg(test)]
mod tests {
    use super::*;

    /// A generous limit, and the best of several rounds: only a change that makes it far slower fails.
    #[test]
    fn a_crowd_of_ragdolls_stays_within_budget() {
        let mut tick = rehearse(200);
        let best = (0..10).map(|_| {
            let start = Instant::now();
            tick();
            start.elapsed()
        });
        let best = best.min().unwrap_or_default();
        println!("200 ragdolls on the CPU: {best:?} a tick");
        assert!(best.as_millis() < 120, "{best:?}");
    }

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

    /// A ragdoll's orders without anything special.
    fn orders(id: f32, distance: f32, boxes: f32) -> [f32; forces::ORDERS] {
        let mut o = [0.0; forces::ORDERS];
        (o[0], o[1], o[2], o[12], o[16]) = (id, distance, -1e9, -1.0, boxes);
        o
    }

    /// Moves a few ragdolls on their own thread, as a game tick does.
    fn run(w: &mut World, ticks: usize) {
        (0..ticks).for_each(|_| {
            w.hand_out(Mode::Cpu, Game::default(), &[]);
        });
    }

    fn block(min: V3, max: V3, rough: f32) -> Aabb {
        Aabb { min, max, rough, pad1: 0.0 }
    }

    /// The bend of a joint in degrees.
    fn bend(r: &Ragdoll, i: usize) -> V3 {
        let b = &r.bodies[i];
        (r.states[b.parent as usize].rot.conj() * r.states[i].rot * b.rest.conj()).log() * (180.0 / std::f32::consts::PI)
    }

    fn middle(r: &Ragdoll) -> V3 {
        r.states[0].pos
    }

    #[test]
    fn a_body_is_turned_over_whole() {
        let mut w = World { ragdolls: vec![sample(0)], ..World::new() };
        // Which way the torso faces.
        let face = |r: &Ragdoll| r.states[0].rot.turn(v(0.0, 0.0, 1.0));
        run(&mut w, 120);
        let low = |r: &Ragdoll| r.states.iter().fold(f32::MAX, |low, s| low.min(s.pos.y));
        let (before, gap, floor) = (face(&w.ragdolls[0]), widest_joint_gap(&w.ragdolls[0]), low(&w.ragdolls[0]));
        let id = w.ragdolls[0].id;
        w.roll(id);
        let now = widest_joint_gap(&w.ragdolls[0]);
        assert!((now - gap).abs() < 1e-3 && low(&w.ragdolls[0]) > floor, "{gap} {now}");
        let after = face(&w.ragdolls[0]);
        assert!((after.y + before.y).abs() < 0.01, "{before:?} {after:?}");
        w.roll(id + 1);
    }

    #[test]
    fn legs_hang_from_the_hips_and_arms_from_the_chest() {
        let r = sample(0);
        let parents: Vec<i32> = r.bodies.iter().map(|b| b.parent).collect();
        for (role, b) in r.roles.iter().zip(&r.bodies).filter(|(r, _)| !r.lower && r.limb != rig::Limb::Torso) {
            assert_eq!(b.parent, i32::from(role.limb == rig::Limb::Leg), "{role:?} in {parents:?}");
        }
    }

    #[test]
    fn strong_arms_are_held_out_and_weak_ones_are_not() {
        let arm = |strength: f32| {
            let mut w = World { ragdolls: vec![sample(0)], ..World::new() };
            w.ragdolls[0].orders = Orders::read(&{
                let mut o = orders(1.0, 0.0, -1.0);
                (o[10], o[11]) = (1.0, strength);
                o
            })
            .unwrap()
            .1;
            run(&mut w, 7);
            let r = &w.ragdolls[0];
            let i = r.roles.iter().position(|r| r.limb == rig::Limb::Arm).unwrap();
            assert!(widest_joint_gap(r) < 0.12);
            bend(r, i).x
        };
        assert!(arm(1.0) < -55.0, "{}", arm(1.0));
        assert!(arm(0.0) > -35.0, "{}", arm(0.0));
    }

    #[test]
    fn every_act_keeps_the_body_in_one_piece_and_lets_it_rest_afterwards() {
        for act in 1..8 {
            let mut w = World { ragdolls: vec![sample(act)], ..World::new() };
            let mut o = orders(1.0, 0.0, -1.0);
            (o[10], o[11], o[12]) = (act as f32, 1.0, 1.0);
            for tick in 0..100 {
                o[11] = 1.0 - tick as f32 / 100.0;
                w.ragdolls[0].orders = Orders::read(&o).unwrap().1;
                run(&mut w, 1);
                let r = &w.ragdolls[0];
                assert!(widest_joint_gap(r) < 0.2, "act {act} tears it apart: {}", widest_joint_gap(r));
                assert!(r.states.iter().all(|s| s.vel.len() < 12.0 && s.pos.len() < 5.0), "act {act} throws it around");
            }
            run(&mut w, 100);
            assert!(w.ragdolls[0].asleep(), "act {act}");
        }
    }

    #[test]
    fn ice_carries_further_than_mud() {
        let slide = |rough: f32| {
            let mut r = sample(0);
            r.boxes = vec![block(v(-9.0, -1.0, -60.0), v(9.0, 0.0, 60.0), rough)];
            r.states.iter_mut().for_each(|s| s.vel = v(0.0, 0.0, 7.0));
            (0..200).for_each(|_| r.advance());
            middle(&r).z
        };
        let (ice, stone, mud) = (slide(0.04), slide(ROUGH), slide(1.2));
        println!("ice {ice}, stone {stone}, mud {mud}");
        assert!(ice > 2.0 * stone && stone > mud * 1.05, "{ice} {stone} {mud}");
    }

    #[test]
    fn a_body_hangs_over_a_fence_and_rolls_down_stairs() {
        let mut hung = 0;
        for i in 0..20 {
            let mut r = sample(i);
            // Falls flat across a rail as high as a fence.
            let flat = Quat { v: v(0.5f32.sqrt(), 0.0, 0.0), w: 0.5f32.sqrt() };
            for s in &mut r.states {
                let across = flat.turn(s.pos - v(0.0, 1.3, 0.0)) + v(0.0, 2.0, i as f32 * 0.02);
                *s = State { pos: across, rot: flat * s.rot, ..State::default() };
            }
            r.boxes = vec![block(v(-5.0, -1.0, -5.0), v(5.0, 0.0, 5.0), ROUGH), block(v(-5.0, 0.0, -0.1), v(5.0, 1.3, 0.1), ROUGH)];
            (0..200).for_each(|_| r.advance());
            hung += usize::from(middle(&r).y > 0.8);
        }
        println!("{hung} hang");
        assert!(hung >= 3, "only {hung} of 20 stayed on the fence");
        let mut r = sample(0);
        r.boxes = (0..12)
            .flat_map(|i| [0.0, 0.5].map(|half| (i as f32 + half, -(i as f32) - half)))
            .map(|(z, y)| block(v(-3.0, y - 2.0, z), v(3.0, y - 0.0, z + 0.5), ROUGH))
            .collect();
        r.boxes.push(block(v(-3.0, -20.0, 12.0), v(3.0, -12.0, 30.0), ROUGH));
        r.states.iter_mut().for_each(|s| s.vel = v(0.0, 0.0, 3.5));
        let mut hardest = 0.0f32;
        for _ in 0..200 {
            r.advance();
            hardest = hardest.max(r.impact.0);
            assert!(widest_joint_gap(&r) < 0.2);
        }
        println!("down to {:?}, hardest blow {hardest}", middle(&r));
        assert!(middle(&r).y < -2.0, "stays at the top: {:?}", middle(&r));
        assert!(hardest > 3.0, "{hardest}");
    }

    #[test]
    fn bodies_pile_up_instead_of_sinking_into_each_other() {
        let mut w = World { ragdolls: (0..4).map(sample).collect(), ..World::new() };
        for (i, r) in w.ragdolls.iter_mut().enumerate() {
            // Each in its own coordinates, as Java gives them.
            r.orders.place = v(0.0, i as f32 * 1.9, 0.0);
            let floor = -(i as f32) * 1.9;
            r.boxes = vec![block(v(-9.0, floor - 1.0, -9.0), v(9.0, floor, 9.0), ROUGH)];
        }
        run(&mut w, 300);
        let mut deepest = 0.0f32;
        for i in 0..4 {
            for k in 0..i {
                let (a, b) = (&w.ragdolls[i], &w.ragdolls[k]);
                let gap = (a.states[0].pos + a.orders.place) - (b.states[0].pos + b.orders.place);
                deepest = deepest.max(0.2 - gap.len());
            }
        }
        let top = w.ragdolls.iter().map(|r| middle(r).y + r.orders.place.y).fold(0.0, f32::max);
        println!("overlap {deepest}, top {top}, asleep {}", w.ragdolls.iter().filter(|r| r.asleep()).count());
        assert!(deepest <= 0.0, "{deepest}");
        assert!(top > 0.3, "{top}");
        assert!(w.ragdolls.iter().all(Ragdoll::asleep), "someone trembles");
    }

    #[test]
    fn a_big_heap_comes_to_rest() {
        let mut w = World::new();
        for i in 0..24 {
            let mut r = sample(i);
            r.orders.place = v(0.13 * (i % 5) as f32, 0.0, 0.11 * (i % 7) as f32);
            r.boxes = vec![block(v(-20.0, -1.0, -20.0), v(20.0, 0.0, 20.0), ROUGH)];
            w.ragdolls.push(r);
            run(&mut w, 3);
        }
        let mut still = vec![];
        for _ in 0..8 {
            run(&mut w, 20);
            still.push(w.ragdolls.iter().filter(|r| r.asleep()).count());
        }
        println!("asleep every second: {still:?}");
        assert!(still[4] >= 20 && still[7] == 24, "{still:?}");
    }

    /// Not a check: prints what one tick of a heap costs, and what of it is pushing apart.
    #[test]
    #[ignore]
    fn print_heap() {
        for count in [5, 15, 30] {
            let mut w = World { ragdolls: (0..count).map(sample).collect(), ..World::new() };
            for (i, r) in w.ragdolls.iter_mut().enumerate() {
                r.orders.place = v(0.13 * (i % 5) as f32, 0.2 * i as f32, 0.11 * (i % 7) as f32);
                let floor = -r.orders.place.y;
                r.boxes = vec![block(v(-20.0, floor - 1.0, -20.0), v(20.0, floor, 20.0), ROUGH)];
            }
            run(&mut w, 20);
            let (mut all, mut apart) = (0.0, 0.0);
            for _ in 0..20 {
                let start = Instant::now();
                w.part(&HashSet::new());
                apart += start.elapsed().as_secs_f32();
                let start = Instant::now();
                run(&mut w, 1);
                all += start.elapsed().as_secs_f32();
            }
            println!("{count}: {:.0} us per tick, apart {:.0}", all * 5e4, apart * 5e4);
        }
    }

    #[test]
    fn a_grip_drags_a_body_along() {
        let mut w = World { ragdolls: vec![sample(0)], ..World::new() };
        w.ragdolls[0].boxes = vec![block(v(-9.0, -1.0, -9.0), v(9.0, 0.0, 90.0), ROUGH)];
        run(&mut w, 80);
        assert!(w.ragdolls[0].asleep());
        let mut input = orders(1.0, 0.0, -1.0).to_vec();
        input[14] = 1.0;
        for tick in 0..60 {
            input.truncate(forces::ORDERS);
            // As fast as someone who walks backwards, one hand under each arm.
            input.extend([0.0, 0.0, 0.7, tick as f32 * 0.1, 0.9]);
            w.tick(&[&[3.0, 0.0, 0.0, -1.0, 0.0][..], &input].concat(), &mut [0.0; 99]).unwrap();
            assert!(widest_joint_gap(&w.ragdolls[0]) < 0.2);
        }
        let r = &w.ragdolls[0];
        assert!((middle(r) - v(0.0, 0.7, 5.9)).len() < 0.6, "{:?}", middle(r));
        assert!(r.states.iter().all(|s| (s.pos - middle(r)).len() < 1.6), "legs stay behind");
    }

    #[test]
    fn walking_into_a_body_moves_it_and_standing_beside_it_does_not() {
        let mut w = World { ragdolls: vec![sample(0)], ..World::new() };
        run(&mut w, 80);
        let start = middle(&w.ragdolls[0]);
        let mut input = orders(1.0, 0.0, -1.0).to_vec();
        input[15] = 1.0;
        for tick in 0..60 {
            input.truncate(forces::ORDERS);
            input.extend([start.x - 2.0 + tick as f32 * 0.1, 0.0, start.z, 0.3, 1.8, 2.0, 0.0, 0.0]);
            w.tick(&[&[3.0, 0.0, 0.0, -1.0, 0.0][..], &input].concat(), &mut [0.0; 99]).unwrap();
        }
        let moved = middle(&w.ragdolls[0]).x - start.x;
        assert!(moved > 0.3 && moved < 5.0, "{moved}");
        assert!(w.ragdolls[0].states.iter().all(|s| s.pos.y < 1.5), "kicked into the air");
    }

    #[test]
    fn a_stiff_corpse_keeps_its_pose_and_broken_bones_bend_further() {
        let angles = |stiff: f32| {
            let mut w = World { ragdolls: vec![sample(0)], ..World::new() };
            run(&mut w, 60);
            let r = &w.ragdolls[0];
            let before: Vec<V3> = (1..r.bodies.len()).map(|i| bend(r, i)).collect();
            // Lifted by the chest.
            let up = middle(r) + v(0.0, 1.8, 0.0);
            let mut input = orders(1.0, 0.0, -1.0).to_vec();
            (input[9], input[14]) = (stiff, 1.0);
            input.extend([0.0, up.x, up.y, up.z, 0.8]);
            (0..40).for_each(|_| {
                w.tick(&[&[3.0, 0.0, 0.0, -1.0, 0.0][..], &input].concat(), &mut [0.0; 99]).unwrap();
            });
            let r = &w.ragdolls[0];
            (1..r.bodies.len()).map(|i| (bend(r, i) - before[i - 1]).len()).fold(0.0, f32::max)
        };
        assert!(angles(1.0) < 15.0, "{}", angles(1.0));
        assert!(angles(0.0) > 1.5 * angles(1.0), "{} {}", angles(0.0), angles(1.0));
        let mut r = sample(0);
        let healthy = r.bodies[4].hi.x;
        r.orders.broken = 1 << 4;
        r.prepare();
        assert!(r.bodies[4].hi.x > healthy + 1.0 && r.bodies[3].hi == r.free[3].1);
    }

    #[test]
    fn water_takes_a_body_along() {
        let mut w = World { ragdolls: vec![sample(0)], ..World::new() };
        let mut o = orders(1.0, 0.0, -1.0);
        (o[2], o[3]) = (2.0, 1.0);
        w.ragdolls[0].boxes = vec![block(v(-9.0, -1.0, -9.0), v(90.0, 0.0, 9.0), ROUGH)];
        w.ragdolls[0].orders = Orders::read(&o).unwrap().1;
        w.ragdolls[0].water = 2.0;
        run(&mut w, 200);
        let floating = middle(&w.ragdolls[0]);
        assert!(floating.x > 4.0 && floating.y > 1.2, "{floating:?}");
        o[5] = 3.0;
        w.ragdolls[0].orders = Orders::read(&o).unwrap().1;
        run(&mut w, 200);
        assert!(middle(&w.ragdolls[0]).y < 0.8, "full lungs sink: {:?}", middle(&w.ragdolls[0]));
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
            assert_eq!(r.bodies.len(), 11, "six parts, five of them bent");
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
            r.substeps = STEPS[i % 3];
            for b in &mut r.bodies[3..] {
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
        let mut r = Ragdoll { boxes: sample(0).boxes, ..Ragdoll::new(1, rig) };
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
        r.boxes = vec![Aabb { min: v(-3.0, -1.0, -3.0), max: v(3.0, 0.0, 3.0), rough: ROUGH, pad1: 0.0 }];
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
        assert!(w.tick(&[&[3.0, 0.0, 0.0, -1.0, 0.0][..], &orders(1.0, 0.0, 5.0)].concat(), &mut out).is_none(), "boxes missing");
        assert_eq!(w.tick(&[3.0, 0.0, 0.0, -1.0, 0.0], &mut out), Some(3));
    }

    #[test]
    fn floor_becomes_one_box() {
        assert_eq!(sample(0).boxes.len(), 2);
    }

    #[test]
    fn less_detail_begins_nearer() {
        let mut w = World { ragdolls: vec![sample(0)], ..World::new() };
        for (level, distance, steps) in [(0.0, 20.0, 8), (0.0, 30.0, 5), (0.0, 48.0, 3), (3.0, 5.0, 8), (3.0, 20.0, 3), (9.0, 20.0, 3)] {
            w.tick(&[&[3.0, 0.0, 0.0, -1.0, level][..], &orders(1.0, distance, -1.0)].concat(), &mut [0.0; 99]).unwrap();
            assert_eq!(w.ragdolls[0].substeps, steps, "level {level} at {distance}");
        }
    }

    fn every_way() -> Vec<&'static Card> {
        cards().iter().flat_map(|c| [Some(c), c.with_cuda(&gpu::PROGRAM).filter(|c| c.open())]).flatten().collect()
    }

    /// Not a check: prints the CPU, then ms until everything is back, with each card and with CUDA last.
    #[test]
    #[ignore]
    fn print_ways() {
        for count in [10, 50, 200, 600, 1000, 3000] {
            let mut crowd: Vec<Ragdoll> = (0..count).map(sample).collect();
            // On the floor and against each other's step, where most of the work is.
            for _ in 0..12 {
                step_on_cpu(&mut crowd, |_| true);
            }
            let all: Vec<&Ragdoll> = crowd.iter().collect();
            let ways: Vec<_> = every_way().iter().filter(|c| c.open()).map(|c| time(&all, std::slice::from_ref(c), 40)).collect();
            println!("{count}: {ways:.2?}");
        }
        for card in every_way() {
            println!("{}: {} KB", card.name, card.memory() / 1024);
        }
    }

    /// Not a check: microseconds for one ragdoll on the floor, with and without wide instructions.
    #[test]
    #[ignore]
    fn print_speed() {
        for narrow in [false, true, false, true] {
            rhc_pace::wide::set_narrow(narrow);
            let mut tick = rehearse(1);
            (0..200).for_each(|_| tick());
            let start = Instant::now();
            (0..5000).for_each(|_| tick());
            println!("narrow {narrow}: {:.1} us", start.elapsed().as_secs_f32() * 200.0);
        }
    }

    /// Not a check: `cargo test --release -- --ignored --nocapture` prints the numbers.
    #[test]
    #[ignore]
    fn print_benchmark() {
        println!("count, cpu ms, then blocked/back ms for {:?} and all together", cards().iter().map(|c| &c.name).collect::<Vec<_>>());
        for row in bench().chunks(6 + 2 * cards().len()) {
            println!("{row:.3?}");
        }
    }

    /// Passes without doing anything on a machine without a graphics card.
    #[test]
    fn graphics_cards_agree_with_the_cpu() {
        for card in every_way() {
            assert!(card.open(), "{} did not open", card.name);
            let mut crowd: Vec<Ragdoll> = (0..20).map(sample).collect();
            // While falling the two must match closely; after impacts rounding makes them drift apart.
            for _ in 0..4 {
                let flight = gpu::start(card, &crowd.iter().collect::<Vec<_>>()).unwrap();
                let Outcome::Done(bytes, _) = flight.ticket.wait() else { panic!("{} failed", card.name) };
                step_on_cpu(&mut crowd, |_| true);
                for (a, b) in crowd.iter().flat_map(|r| &r.states).zip(rhc_gpu::numbers::<State>(&bytes)) {
                    assert!((a.pos - b.pos).len() < 0.005, "{}: {:?} {:?}", card.name, a.pos, b.pos);
                }
            }
            println!("{} agrees", card.name);
        }
    }

    /// Heavy work alternates until one has won; light work never leaves the shader.
    #[test]
    fn cuda_gets_only_heavy_work() {
        let Some(at) = cards().iter().position(|c| c.open() && c.with_cuda(&gpu::PROGRAM).is_some_and(|t| t.open())) else { return };
        let game = Game { busy: false, drawing: cards().iter().position(|c| c.integrated) };
        for (wish, count, wanted) in [(Cuda::Auto, 80, 2), (Cuda::Always, 80, 1), (Cuda::Never, 80, 1), (Cuda::Auto, 40, 1)] {
            let mut w = World { ragdolls: (0..count).map(sample).collect(), cuda: (wish, 50), ..World::new() };
            let mut ways = HashSet::new();
            for _ in 0..6 {
                w.hand_out(Mode::Discrete, game, cards());
                ways.insert(w.lanes[at].cuda);
                while w.lanes[at].flight.is_some() {
                    std::thread::sleep(std::time::Duration::from_millis(1));
                    w.lanes[at].flight.iter_mut().for_each(|f| f.late = 0);
                    w.collect();
                }
            }
            assert_eq!(ways.len(), wanted, "{wish:?} with {count}: {ways:?}");
            assert!(wish == Cuda::Auto || ways.contains(&(wish == Cuda::Always)));
        }
    }

    /// Every ragdoll must move in every tick, whichever way the work is divided.
    #[test]
    fn cards_and_cpu_share_one_crowd() {
        let game = Game::default();
        cards().iter().for_each(|c| assert!(c.open(), "{} did not open", c.name));
        for mode in [Mode::Split(0.5), Mode::Split(0.0), Mode::Discrete, Mode::Integrated, Mode::Cpu] {
            let mut w = World { ragdolls: (0..50).map(sample).collect(), ..World::new() };
            let mut used = 0;
            // Later the first feet are on the floor.
            for _ in 0..3 {
                let before: Vec<f32> = w.ragdolls.iter().map(|r| r.states[0].pos.y).collect();
                used |= w.hand_out(mode, game, cards());
                while w.lanes.iter().any(|l| l.flight.is_some()) {
                    std::thread::sleep(std::time::Duration::from_millis(1));
                    w.lanes.iter_mut().filter_map(|l| l.flight.as_mut()).for_each(|f| f.late = 0);
                    w.collect();
                }
                assert!(w.ragdolls.iter().zip(before).all(|(r, y)| r.states[0].pos.y < y), "someone hangs in the air with {mode:?}");
            }
            let wanted = match mode {
                Mode::Cpu => 0,
                Mode::Split(s) if s > 0.0 => cards().len() as u32,
                _ => cards().len().min(1) as u32,
            };
            assert_eq!(used.count_ones(), wanted, "{mode:?}");
        }
    }
}
