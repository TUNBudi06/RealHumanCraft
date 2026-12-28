//! Finds the cards and hands them work.

use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::atomic::{AtomicU32, AtomicU64, AtomicU8, Ordering::Relaxed};
use std::sync::mpsc::{channel, Receiver, RecvTimeoutError, Sender, TryRecvError};
use std::sync::{Mutex, OnceLock, PoisonError};
use std::time::{Duration, Instant};

use crate::device::{wait, Device};
use crate::health::{self, UNKNOWN};
use crate::{Program, Task};

pub const NEW: u8 = 0;
const OPENING: u8 = 1;
pub const READY: u8 = 2;
pub const FAILED: u8 = 3;
/// A card without work for so long is closed, which gives its memory back and lets it sleep.
const IDLE: Duration = Duration::from_secs(60);

/// Bytes our buffers may take on a card with its own memory.
static LIMIT: AtomicU64 = AtomicU64::new(2048 << 20);
static CARDS: OnceLock<Vec<Card>> = OnceLock::new();

pub fn set_limit(bytes: u64) {
    LIMIT.store(bytes, Relaxed);
}

type Order = (Task, Sender<Outcome>);

pub struct Card {
    pub name: String,
    pub integrated: bool,
    pub(crate) adapter: wgpu::Adapter,
    state: AtomicU8,
    /// Bytes of our buffers on it.
    memory: AtomicU64,
    /// Nanoseconds it has worked for us since the start.
    worked: AtomicU64,
    /// Degrees and the share of time others keep it busy, as the bits of an f32.
    heat: AtomicU32,
    busy: AtomicU32,
    watch: Mutex<Watch>,
    orders: Mutex<Option<Sender<Order>>>,
    /// Reached through CUDA instead of the adapter, for this program.
    cuda: Option<&'static Program>,
    /// The same card through CUDA, once somebody asked for it.
    twin: OnceLock<Option<Box<Card>>>,
}

/// The last look at the health of a card.
#[derive(Default)]
struct Watch {
    last: Option<Instant>,
    worked: Duration,
    idle: Option<f32>,
}

/// An opened card, however it is reached.
pub(crate) trait Runs {
    /// Runs one task to its end; `None` when the card failed.
    fn run(&mut self, task: &Task) -> Option<Vec<u8>>;
    /// Bytes of our buffers.
    fn memory(&self) -> u64;
}

pub enum Outcome {
    Waiting,
    /// The last buffer, and the seconds the card needed from getting the task to handing it back.
    Done(Vec<u8>, f32),
    Failed,
}

/// Belongs to a task on its way.
pub struct Ticket(Receiver<Outcome>);

impl Ticket {
    /// Never blocks.
    pub fn check(&self) -> Outcome {
        match self.0.try_recv() {
            Ok(outcome) => outcome,
            Err(TryRecvError::Empty) => Outcome::Waiting,
            Err(TryRecvError::Disconnected) => Outcome::Failed,
        }
    }

    pub fn wait(&self) -> Outcome {
        self.0.recv_timeout(Duration::from_secs(10)).unwrap_or(Outcome::Failed)
    }
}

/// The usable graphics cards. The first call takes a moment; make it off the game thread.
pub fn cards() -> &'static [Card] {
    CARDS.get_or_init(|| catch_unwind(find).unwrap_or_default())
}

/// The cards if they have been looked up already.
pub fn known_cards() -> &'static [Card] {
    CARDS.get().map_or(&[], Vec::as_slice)
}

fn find() -> Vec<Card> {
    let mut desc = wgpu::InstanceDescriptor::new_without_display_handle();
    desc.backends = wgpu::Backends::VULKAN | wgpu::Backends::METAL | wgpu::Backends::DX12;
    let instance = wgpu::Instance::new(desc);
    let mut found: Vec<Card> = vec![];
    for adapter in wait(instance.enumerate_adapters(wgpu::Backends::all())) {
        let info = adapter.get_info();
        let integrated = info.device_type == wgpu::DeviceType::IntegratedGpu;
        // Software adapters are slower than our own CPU path. On Windows a card shows up once per backend.
        let real = integrated || info.device_type == wgpu::DeviceType::DiscreteGpu;
        if real && !found.iter().any(|c| c.name == info.name) {
            found.push(Card::new(info.name, integrated, adapter));
        }
    }
    found
}

impl Card {
    fn new(name: String, integrated: bool, adapter: wgpu::Adapter) -> Card {
        Card {
            name,
            integrated,
            adapter,
            state: AtomicU8::new(NEW),
            memory: AtomicU64::new(0),
            worked: AtomicU64::new(0),
            heat: AtomicU32::new(UNKNOWN.heat.to_bits()),
            busy: AtomicU32::new(UNKNOWN.busy.to_bits()),
            watch: Mutex::default(),
            orders: Mutex::new(None),
            cuda: None,
            twin: OnceLock::new(),
        }
    }

    /// Asks the driver how the card is doing; can take milliseconds. Only for cards that are awake anyway, because we
    /// or the game (`drawing`) use them.
    pub fn check(&self, drawing: bool) {
        let mut watch = self.watch.lock().unwrap_or_else(PoisonError::into_inner);
        let (now, worked) = (Instant::now(), self.worked());
        let awake = drawing || self.state() == READY || self.twin().is_some_and(|t| t.state() == READY);
        let seconds = watch.last.map_or(1.0, |t| (now - t).as_secs_f32()).max(0.1);
        let mut look = if awake { health::look(&self.adapter.get_info().device_pci_bus_id, &mut watch.idle, seconds) } else { UNKNOWN };
        if !awake {
            watch.idle = None;
        }
        // Our own work must not drive our own work away.
        look.busy = (look.busy - (worked - watch.worked).as_secs_f32() / seconds).max(if look.busy.is_nan() { f32::NAN } else { 0.0 });
        (watch.last, watch.worked) = (Some(now), worked);
        self.heat.store(look.heat.to_bits(), Relaxed);
        self.busy.store(look.busy.to_bits(), Relaxed);
    }

    /// Degrees Celsius at the last check; not a number when the driver doesn't tell.
    pub fn heat(&self) -> f32 {
        f32::from_bits(self.heat.load(Relaxed))
    }

    /// Share of the time in which others kept it busy at the last check, or not a number.
    pub fn busy(&self) -> f32 {
        f32::from_bits(self.busy.load(Relaxed))
    }

    /// An NVIDIA card once more, but reached through CUDA. It only opens where the driver is new enough.
    pub fn with_cuda(&'static self, program: &'static Program) -> Option<&'static Card> {
        let twin = || {
            let can = cfg!(feature = "cuda") && self.name.starts_with("NVIDIA");
            can.then(|| Box::new(Card { cuda: Some(program), ..Card::new(self.name.clone(), false, self.adapter.clone()) }))
        };
        self.twin.get_or_init(twin).as_deref()
    }

    pub fn state(&self) -> u8 {
        self.state.load(Relaxed)
    }

    fn twin(&self) -> Option<&Card> {
        self.twin.get()?.as_deref()
    }

    pub fn memory(&self) -> u64 {
        self.memory.load(Relaxed) + self.twin().map_or(0, Card::memory)
    }

    pub fn worked(&self) -> Duration {
        Duration::from_nanos(self.worked.load(Relaxed)) + self.twin().map_or(Duration::ZERO, Card::worked)
    }

    /// True when it takes tasks. The first time it starts opening the card instead of waiting for it.
    pub fn ready(&'static self) -> bool {
        if self.state.compare_exchange(NEW, OPENING, Relaxed, Relaxed).is_ok() {
            let (sender, orders) = channel();
            *self.orders.lock().unwrap_or_else(PoisonError::into_inner) = Some(sender);
            std::thread::Builder::new().name("rhc-gpu".into()).spawn(move || self.work(orders)).is_err().then(|| self.fail());
        }
        self.state() == READY
    }

    /// Like `ready`, but waits for the card to open.
    pub fn open(&'static self) -> bool {
        while !self.ready() && self.state() == OPENING {
            std::thread::sleep(Duration::from_millis(2));
        }
        self.state() == READY
    }

    /// Lets go of the card and its memory; `ready` opens it again.
    pub fn close(&self) {
        *self.orders.lock().unwrap_or_else(PoisonError::into_inner) = None;
    }

    /// Hands over a task and returns at once; `None` when the card can't take it.
    pub fn send(&self, task: Task) -> Option<Ticket> {
        let size: usize = task.buffers.iter().map(Vec::len).sum();
        if self.state() != READY || !self.integrated && self.memory() + size as u64 > LIMIT.load(Relaxed) {
            return None;
        }
        let (reply, result) = channel();
        let orders = self.orders.lock().unwrap_or_else(PoisonError::into_inner);
        orders.as_ref()?.send((task, reply)).ok()?;
        Some(Ticket(result))
    }

    fn fail(&self) {
        self.state.store(FAILED, Relaxed);
        self.memory.store(0, Relaxed);
    }

    fn device(&self) -> Option<Box<dyn Runs>> {
        #[cfg(feature = "cuda")]
        if let Some(program) = self.cuda {
            return Some(Box::new(crate::cuda::Cuda::open(&self.name, program)?));
        }
        Some(Box::new(Device::open(&self.adapter)?))
    }

    /// The card's own thread: one task after the other until something breaks.
    fn work(&self, orders: Receiver<Order>) {
        // Whoever still waits for a result learns of a failure because the other end of the ticket is gone.
        let end = catch_unwind(AssertUnwindSafe(|| {
            let mut device = self.device()?;
            self.state.store(READY, Relaxed);
            loop {
                let (task, reply) = match orders.recv_timeout(IDLE) {
                    Ok(order) => order,
                    Err(RecvTimeoutError::Timeout) => {
                        // Orders that come in now find nobody and go elsewhere.
                        self.close();
                        return Some(());
                    }
                    Err(RecvTimeoutError::Disconnected) => return Some(()),
                };
                let start = Instant::now();
                let result = device.run(&task)?;
                let spent = start.elapsed();
                self.worked.fetch_add(spent.as_nanos() as u64, Relaxed);
                self.memory.store(device.memory(), Relaxed);
                // Nobody waits any more after a tidy-up.
                let _ = reply.send(Outcome::Done(result, spent.as_secs_f32()));
            }
        }));
        self.fail();
        if matches!(end, Ok(Some(()))) {
            self.state.store(NEW, Relaxed);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::{append, numbers};

    static DOUBLE: Program = Program {
        name: "double",
        ptx: None,
        work: false,
        wgsl: "@group(0) @binding(0) var<storage, read> by: array<f32>;
            @group(0) @binding(1) var<storage, read_write> data: array<f32>;
            @compute @workgroup_size(16) fn main(@builtin(global_invocation_id) id: vec3u) { data[id.x] *= by[0]; }",
    };

    fn double(count: usize, by: f32) -> Task {
        let (mut factor, mut data) = (vec![], vec![]);
        append(&mut factor, &[by]);
        append(&mut data, &(0..count).map(|i| i as f32).collect::<Vec<_>>());
        Task { program: &DOUBLE, buffers: vec![factor, data], groups: count as u32 / 16 }
    }

    /// Passes without doing anything on a machine without a graphics card.
    #[test]
    fn all_cards_work_at_the_same_time_and_reuse_their_buffers() {
        let open: Vec<&Card> = cards().iter().filter(|c| c.open()).collect();
        for count in [1600, 160, 3200] {
            let tickets: Vec<Ticket> = open.iter().map(|c| c.send(double(count, 2.0)).unwrap()).collect();
            for (card, ticket) in open.iter().zip(tickets) {
                let Outcome::Done(bytes, seconds) = ticket.wait() else { panic!("{} failed", card.name) };
                let result: Vec<f32> = numbers(&bytes);
                assert!(result.len() == count && result.iter().enumerate().all(|(i, x)| *x == 2.0 * i as f32), "{}", card.name);
                assert!(seconds > 0.0 && card.memory() < 200_000, "{}: {} bytes", card.name, card.memory());
            }
        }
    }

    #[test]
    fn a_closed_card_opens_again() {
        for found in cards() {
            let card: &'static Card = Box::leak(Box::new(Card::new(found.name.clone(), found.integrated, found.adapter.clone())));
            assert!(card.open());
            card.close();
            while card.state() != NEW {
                std::thread::yield_now();
            }
            assert!(card.open() && matches!(card.send(double(160, 3.0)).unwrap().wait(), Outcome::Done(..)));
        }
    }

    #[test]
    fn a_broken_card_reports_failure_and_the_others_go_on() {
        static WRONG: Program = Program { name: "wrong", ptx: None, work: false, wgsl: "this is no shader" };
        for found in cards() {
            // Not the shared one: the other tests need that.
            let card: &'static Card = Box::leak(Box::new(Card::new(found.name.clone(), found.integrated, found.adapter.clone())));
            if !card.open() {
                continue;
            }
            assert!(matches!(card.send(double(160, 3.0)).unwrap().wait(), Outcome::Done(..)));
            let broken = card.send(Task { program: &WRONG, ..double(160, 1.0) }).unwrap();
            assert!(matches!(broken.wait(), Outcome::Failed), "{}", card.name);
            while card.state() != FAILED {
                std::thread::yield_now();
            }
            assert!(card.send(double(160, 3.0)).is_none() && !card.ready(), "{} takes work after failing", card.name);
        }
    }
}
