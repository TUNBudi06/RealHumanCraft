//! One opened card: compiles programs when they are first used, and keeps their buffers for the next task.

use std::collections::HashMap;
use std::future::Future;
use std::sync::atomic::{AtomicBool, Ordering::Relaxed};
use std::sync::Arc;
use std::task::{Context, Poll, Wake, Waker};
use std::time::Duration;

use crate::card::Runs;
use crate::{Program, Task};

/// A card that needs longer than this has hung.
const PATIENCE: Duration = Duration::from_secs(3);

struct Kit {
    pipeline: wgpu::ComputePipeline,
    buffers: Vec<wgpu::Buffer>,
    /// Where the CPU can read the result.
    result: Option<wgpu::Buffer>,
}

pub(crate) struct Device {
    device: wgpu::Device,
    queue: wgpu::Queue,
    failed: Arc<AtomicBool>,
    kits: HashMap<&'static str, Kit>,
}

impl Device {
    pub(crate) fn open(adapter: &wgpu::Adapter) -> Option<Device> {
        let desc = wgpu::DeviceDescriptor { memory_hints: wgpu::MemoryHints::MemoryUsage, ..Default::default() };
        let (device, queue) = wait(adapter.request_device(&desc)).ok()?;
        let failed = Arc::new(AtomicBool::new(false));
        let flag = failed.clone();
        device.on_uncaptured_error(Arc::new(move |_| flag.store(true, Relaxed)));
        let flag = failed.clone();
        device.set_device_lost_callback(move |_, _| flag.store(true, Relaxed));
        Some(Device { device, queue, failed, kits: HashMap::new() })
    }

    fn compile(&self, program: &Program) -> Kit {
        let module = self.device.create_shader_module(wgpu::ShaderModuleDescriptor {
            label: Some(program.name),
            source: wgpu::ShaderSource::Wgsl(program.wgsl.into()),
        });
        let pipeline = self.device.create_compute_pipeline(&wgpu::ComputePipelineDescriptor {
            label: Some(program.name),
            layout: None,
            module: &module,
            entry_point: Some("main"),
            compilation_options: Default::default(),
            cache: None,
        });
        Kit { pipeline, buffers: vec![], result: None }
    }

    /// Copies the data over, into larger buffers only when it no longer fits.
    fn fill(&self, kit: &mut Kit, task: &Task) {
        use wgpu::BufferUsages as Use;
        for (i, data) in task.buffers.iter().chain(task.buffers.last().filter(|_| task.program.work)).enumerate() {
            let size = data.len() as u64;
            if kit.buffers.get(i).is_none_or(|b| b.size() < size) {
                let fresh = self.buffer(size, Use::STORAGE | Use::COPY_DST | Use::COPY_SRC);
                kit.buffers.truncate(i);
                kit.buffers.push(fresh);
            }
            if i < task.buffers.len() {
                self.queue.write_buffer(&kit.buffers[i], 0, data);
            }
        }
        let size = task.buffers.last().map_or(0, |b| b.len() as u64);
        if kit.result.as_ref().is_none_or(|b| b.size() < size) {
            kit.result = Some(self.buffer(size, Use::MAP_READ | Use::COPY_DST));
        }
    }

    fn buffer(&self, size: u64, usage: wgpu::BufferUsages) -> wgpu::Buffer {
        self.device.create_buffer(&wgpu::BufferDescriptor { label: None, size: size.next_power_of_two(), usage, mapped_at_creation: false })
    }
}

impl Runs for Device {
    fn memory(&self) -> u64 {
        self.kits.values().flat_map(|k| k.buffers.iter().chain(&k.result)).map(wgpu::Buffer::size).sum()
    }

    fn run(&mut self, task: &Task) -> Option<Vec<u8>> {
        let mut kit = self.kits.remove(task.program.name).unwrap_or_else(|| self.compile(task.program));
        self.fill(&mut kit, task);
        let size = task.buffers.last()?.len() as u64;
        let entries: Vec<_> = kit
            .buffers
            .iter()
            .zip(task.buffers.iter().chain(task.program.work.then_some(task.buffers.last()?)))
            .enumerate()
            .map(|(i, (buffer, data))| {
                let size = wgpu::BufferSize::new(data.len() as u64);
                wgpu::BindGroupEntry {
                    binding: i as u32,
                    resource: wgpu::BindingResource::Buffer(wgpu::BufferBinding { buffer, offset: 0, size }),
                }
            })
            .collect();
        let group = self.device.create_bind_group(&wgpu::BindGroupDescriptor {
            label: None,
            layout: &kit.pipeline.get_bind_group_layout(0),
            entries: &entries,
        });
        let mut encoder = self.device.create_command_encoder(&Default::default());
        {
            let mut pass = encoder.begin_compute_pass(&Default::default());
            pass.set_pipeline(&kit.pipeline);
            pass.set_bind_group(0, &group, &[]);
            pass.dispatch_workgroups(task.groups, 1, 1);
        }
        let result = kit.result.as_ref()?;
        encoder.copy_buffer_to_buffer(&kit.buffers[task.buffers.len() - 1], 0, result, 0, size);
        self.queue.submit([encoder.finish()]);
        result.map_async(wgpu::MapMode::Read, ..size, |_| {});
        self.device.poll(wgpu::PollType::Wait { submission_index: None, timeout: Some(PATIENCE) }).ok()?;
        if self.failed.load(Relaxed) {
            return None;
        }
        let bytes = result.get_mapped_range(..size).ok()?.to_vec();
        result.unmap();
        self.kits.insert(task.program.name, kit);
        Some(bytes)
    }
}

struct Unpark(std::thread::Thread);

impl Wake for Unpark {
    fn wake(self: Arc<Self>) {
        self.0.unpark();
    }
}

pub(crate) fn wait<T>(future: impl Future<Output = T>) -> T {
    let mut future = std::pin::pin!(future);
    let waker = Waker::from(Arc::new(Unpark(std::thread::current())));
    loop {
        if let Poll::Ready(value) = future.as_mut().poll(&mut Context::from_waker(&waker)) {
            return value;
        }
        std::thread::park();
    }
}
