//! An NVIDIA card through CUDA, for programs that bring a PTX. The driver is looked for while running, so everything
//! still works without one.

use std::collections::HashMap;
use std::sync::Arc;

use cudarc::driver::{sys, CudaContext, CudaFunction, CudaSlice, CudaStream, LaunchConfig, PushKernelArg};
use cudarc::nvrtc::Ptx;

use crate::card::Runs;
use crate::{Program, Task};

/// Threads per block, as in the shaders.
const GROUP: u32 = 16;

struct Kit {
    run: CudaFunction,
    buffers: Vec<CudaSlice<u8>>,
}

pub(crate) struct Cuda {
    context: Arc<CudaContext>,
    stream: Arc<CudaStream>,
    kits: HashMap<&'static str, Kit>,
}

impl Cuda {
    /// Translates `program` for this card right away, because that can take a second.
    pub(crate) fn open(name: &str, program: &'static Program) -> Option<Cuda> {
        // SAFETY: only tries to load the driver's library.
        if !unsafe { sys::is_culib_present() } {
            return None;
        }
        let context = (0..CudaContext::device_count().ok()?)
            .filter_map(|i| CudaContext::new(i as usize).ok())
            .find(|c| c.name().is_ok_and(|n| n == name))?;
        // Lets the thread sleep while the card works, instead of keeping a processor core busy.
        context.set_blocking_synchronize().ok()?;
        let mut cuda = Cuda { stream: context.default_stream(), context, kits: HashMap::new() };
        let kit = cuda.load(program)?;
        cuda.kits.insert(program.name, kit);
        Some(cuda)
    }

    fn load(&self, program: &Program) -> Option<Kit> {
        let module = self.context.load_module(Ptx::from(program.ptx?)).ok()?;
        Some(Kit { run: module.load_function("run").ok()?, buffers: vec![] })
    }
}

impl Runs for Cuda {
    fn run(&mut self, task: &Task) -> Option<Vec<u8>> {
        let mut kit = match self.kits.remove(task.program.name) {
            Some(kit) => kit,
            None => self.load(task.program)?,
        };
        for (i, data) in task.buffers.iter().enumerate() {
            if kit.buffers.get(i).is_none_or(|b| b.len() < data.len()) {
                kit.buffers.truncate(i);
                // SAFETY: the program only reads what is written right below.
                kit.buffers.push(unsafe { self.stream.alloc(data.len().next_power_of_two()) }.ok()?);
            }
            self.stream.memcpy_htod(data, &mut kit.buffers[i]).ok()?;
        }
        let last = task.buffers.len();
        let size = kit.buffers[last - 1].len();
        if task.program.work && kit.buffers.get(last).is_none_or(|b| b.len() < size) {
            kit.buffers.truncate(last);
            // SAFETY: the kernel writes there before it reads.
            kit.buffers.push(unsafe { self.stream.alloc(size) }.ok()?);
        }
        let mut launch = self.stream.launch_builder(&kit.run);
        for buffer in &mut kit.buffers {
            launch.arg(buffer);
        }
        // SAFETY: the kernel takes one pointer for each buffer of the task, and one more if the program wants it.
        unsafe { launch.launch(LaunchConfig { grid_dim: (task.groups, 1, 1), block_dim: (GROUP, 1, 1), shared_mem_bytes: 0 }) }.ok()?;
        let mut result = vec![0; task.buffers.last()?.len()];
        self.stream.memcpy_dtoh(&kit.buffers[last - 1].slice(..result.len()), &mut result).ok()?;
        self.stream.synchronize().ok()?;
        self.kits.insert(task.program.name, kit);
        Some(result)
    }

    fn memory(&self) -> u64 {
        self.kits.values().flat_map(|k| &k.buffers).map(|b| b.len() as u64).sum()
    }
}
