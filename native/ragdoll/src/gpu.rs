//! Runs ragdoll.wgsl on any adapter wgpu finds. Every failure here just means "use the CPU".

use std::future::Future;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::atomic::{AtomicBool, AtomicU8, Ordering};
use std::sync::{Arc, OnceLock};
use std::task::{Context, Poll, Wake, Waker};

use crate::solver::{Aabb, Body, Link, State};
use crate::world::Ragdoll;

#[repr(C)]
#[derive(Clone, Copy, Default)]
struct Head {
    body: u32,
    bodies: u32,
    boxes_at: u32,
    boxes: u32,
    link: u32,
    links: u32,
    substeps: u32,
    water: f32,
}

pub struct Card {
    pub name: String,
    pub integrated: bool,
    adapter: wgpu::Adapter,
    gpu: OnceLock<Option<Arc<Gpu>>>,
    opening: AtomicBool,
}

pub struct Gpu {
    device: wgpu::Device,
    queue: wgpu::Queue,
    pipeline: wgpu::ComputePipeline,
    failed: Arc<AtomicBool>,
}

static CARDS: OnceLock<Vec<Card>> = OnceLock::new();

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
            found.push(Card { name: info.name, integrated, adapter, gpu: OnceLock::new(), opening: AtomicBool::new(false) });
        }
    }
    found
}

impl Card {
    /// The opened card, or `None` while it is opening or when it can't be used.
    pub fn ready(&'static self) -> Option<Arc<Gpu>> {
        if let Some(gpu) = self.gpu.get() {
            return gpu.clone().filter(|g| !g.failed.load(Ordering::Relaxed));
        }
        if !self.opening.swap(true, Ordering::Relaxed) {
            std::thread::spawn(|| self.open());
        }
        None
    }

    pub fn open(&self) -> Option<Arc<Gpu>> {
        self.gpu.get_or_init(|| catch_unwind(AssertUnwindSafe(|| Gpu::new(&self.adapter))).ok().flatten().map(Arc::new)).clone()
    }
}

impl Gpu {
    fn new(adapter: &wgpu::Adapter) -> Option<Gpu> {
        let (device, queue) =
            wait(adapter.request_device(&wgpu::DeviceDescriptor { memory_hints: wgpu::MemoryHints::MemoryUsage, ..Default::default() }))
                .ok()?;
        let failed = Arc::new(AtomicBool::new(false));
        let flag = failed.clone();
        device.on_uncaptured_error(Arc::new(move |_| flag.store(true, Ordering::Relaxed)));
        let flag = failed.clone();
        device.set_device_lost_callback(move |_, _| flag.store(true, Ordering::Relaxed));
        let module = device.create_shader_module(wgpu::ShaderModuleDescriptor {
            label: None,
            source: wgpu::ShaderSource::Wgsl(include_str!("ragdoll.wgsl").into()),
        });
        let pipeline = device.create_compute_pipeline(&wgpu::ComputePipelineDescriptor {
            label: None,
            layout: None,
            module: &module,
            entry_point: Some("main"),
            compilation_options: Default::default(),
            cache: None,
        });
        Some(Gpu { device, queue, pipeline, failed })
    }

    /// Sends one tick of work and returns at once.
    pub fn start<'a>(self: &Arc<Self>, ragdolls: impl Iterator<Item = &'a Ragdoll>) -> Job {
        let (mut heads, mut bodies, mut boxes, mut links, mut states) = (vec![], vec![], vec![], vec![], vec![]);
        let mut ids = vec![];
        for r in ragdolls {
            heads.push(Head {
                body: bodies.len() as u32,
                bodies: r.bodies.len() as u32,
                boxes_at: boxes.len() as u32,
                boxes: r.boxes.len() as u32,
                link: links.len() as u32,
                links: r.links.len() as u32,
                substeps: r.substeps,
                water: r.water,
            });
            ids.push((r.id, r.bodies.len()));
            bodies.extend_from_slice(&r.bodies);
            boxes.extend_from_slice(&r.boxes);
            links.extend_from_slice(&r.links);
            states.extend_from_slice(&r.states);
        }
        // Whole workgroups; the empty heads at the end do nothing.
        heads.resize(heads.len().next_multiple_of(16), Head::default());
        // An empty storage buffer is not allowed.
        boxes.push(Aabb::default());
        links.push(Link::default());

        let input = wgpu::BufferUsages::STORAGE | wgpu::BufferUsages::COPY_DST;
        let size = size_of_val(&states[..]) as u64;
        let work = self.upload(bytes(&states), input | wgpu::BufferUsages::COPY_SRC);
        let result = self.device.create_buffer(&wgpu::BufferDescriptor {
            label: None,
            size,
            usage: wgpu::BufferUsages::MAP_READ | wgpu::BufferUsages::COPY_DST,
            mapped_at_creation: false,
        });
        let buffers = [
            self.upload(bytes(&heads), input),
            self.upload(bytes::<Body>(&bodies), input),
            self.upload(bytes(&boxes), input),
            self.upload(bytes(&links), input),
            work,
        ];
        let entries: Vec<_> =
            buffers.iter().enumerate().map(|(i, b)| wgpu::BindGroupEntry { binding: i as u32, resource: b.as_entire_binding() }).collect();
        let group = self.device.create_bind_group(&wgpu::BindGroupDescriptor {
            label: None,
            layout: &self.pipeline.get_bind_group_layout(0),
            entries: &entries,
        });
        let mut encoder = self.device.create_command_encoder(&Default::default());
        {
            let mut pass = encoder.begin_compute_pass(&Default::default());
            pass.set_pipeline(&self.pipeline);
            pass.set_bind_group(0, &group, &[]);
            pass.dispatch_workgroups(heads.len() as u32 / 16, 1, 1);
        }
        encoder.copy_buffer_to_buffer(&buffers[4], 0, &result, 0, size);
        self.queue.submit([encoder.finish()]);

        let done = Arc::new(AtomicU8::new(WAITING));
        let flag = done.clone();
        result.map_async(wgpu::MapMode::Read, .., move |r| {
            flag.store(if r.is_ok() { READY } else { BROKEN }, Ordering::Release);
        });
        Job { gpu: self.clone(), result, done, ids }
    }

    fn upload(&self, data: &[u8], usage: wgpu::BufferUsages) -> wgpu::Buffer {
        let buffer =
            self.device.create_buffer(&wgpu::BufferDescriptor { label: None, size: data.len() as u64, usage, mapped_at_creation: false });
        self.queue.write_buffer(&buffer, 0, data);
        buffer
    }
}

const WAITING: u8 = 0;
const READY: u8 = 1;
const BROKEN: u8 = 2;

pub struct Job {
    gpu: Arc<Gpu>,
    result: wgpu::Buffer,
    done: Arc<AtomicU8>,
    /// Ragdoll id and body count, in the order of the result.
    pub ids: Vec<(u32, usize)>,
}

pub enum Outcome {
    Waiting,
    Done(Vec<State>),
    Failed,
}

impl Job {
    /// Never blocks unless `wait` is set.
    pub fn check(&self, wait: bool) -> Outcome {
        let poll = if wait { wgpu::PollType::wait_indefinitely() } else { wgpu::PollType::Poll };
        if self.gpu.device.poll(poll).is_err() && wait || self.gpu.failed.load(Ordering::Relaxed) {
            return Outcome::Failed;
        }
        match self.done.load(Ordering::Acquire) {
            WAITING => Outcome::Waiting,
            READY => match self.result.get_mapped_range(..) {
                Ok(view) => {
                    let n = view.len() / size_of::<State>();
                    let mut states = vec![State::default(); n];
                    // SAFETY: State is plain f32s, and the view holds n of them written by the shader.
                    unsafe { std::ptr::copy_nonoverlapping(view.as_ptr(), states.as_mut_ptr().cast(), n * size_of::<State>()) };
                    Outcome::Done(states)
                }
                Err(_) => Outcome::Failed,
            },
            _ => Outcome::Failed,
        }
    }
}

/// Views plain numbers as bytes.
fn bytes<T: Copy>(data: &[T]) -> &[u8] {
    // SAFETY: only called with the repr(C) structs above, which are 4-byte fields without gaps.
    unsafe { std::slice::from_raw_parts(data.as_ptr().cast(), size_of_val(data)) }
}

struct Unpark(std::thread::Thread);
impl Wake for Unpark {
    fn wake(self: Arc<Self>) {
        self.0.unpark();
    }
}

fn wait<T>(future: impl Future<Output = T>) -> T {
    let mut future = std::pin::pin!(future);
    let waker = Waker::from(Arc::new(Unpark(std::thread::current())));
    loop {
        if let Poll::Ready(value) = future.as_mut().poll(&mut Context::from_waker(&waker)) {
            return value;
        }
        std::thread::park();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_lost_card_reports_failure() {
        for card in cards() {
            // Not `open`: the other tests share that one.
            let Some(gpu) = Gpu::new(&card.adapter).map(Arc::new) else { continue };
            assert!(matches!(gpu.start(crate::world::samples(3).iter()).check(true), Outcome::Done(_)), "{}", card.name);
            gpu.device.destroy();
            assert!(matches!(gpu.start(crate::world::samples(3).iter()).check(true), Outcome::Failed), "{}", card.name);
        }
    }
}
