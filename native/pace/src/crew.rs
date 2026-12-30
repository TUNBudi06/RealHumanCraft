//! The threads that do the work. What is needed in this tick is shared between as many workers as this computer can
//! spare; what can wait goes to a single thread that steps back for everyone else.

use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::mpsc::{channel, Receiver, Sender};
use std::sync::{Arc, Mutex, OnceLock, PoisonError, RwLock};

use rayon::prelude::*;
use rayon::{ThreadPool, ThreadPoolBuilder};

use crate::machine;
use crate::tuning::*;

static CREW: RwLock<Option<Arc<ThreadPool>>> = RwLock::new(None);

/// How many workers suit a computer with so many physical cores.
pub fn suitable(cores: usize) -> usize {
    cores.saturating_sub(SPARE_CORES).clamp(1, MOST_WORKERS)
}

/// Sets the number of workers; 0 leaves it to us. Work already begun ends on the old ones.
pub fn resize(count: usize) {
    let count = if count == 0 { suitable(machine::cores().0) } else { count };
    if CREW.read().unwrap_or_else(PoisonError::into_inner).as_ref().is_some_and(|c| c.current_num_threads() == count) {
        return;
    }
    let fresh = ThreadPoolBuilder::new().num_threads(count).thread_name(|i| format!("rhc-worker-{i}")).build();
    *CREW.write().unwrap_or_else(PoisonError::into_inner) = fresh.ok().map(Arc::new);
}

fn crew() -> Option<Arc<ThreadPool>> {
    let now = || CREW.read().unwrap_or_else(PoisonError::into_inner).clone();
    now().or_else(|| {
        resize(0);
        now()
    })
}

pub fn workers() -> usize {
    crew().map_or(1, |c| c.current_num_threads())
}

/// Does `work` for every job before it returns. Fewer than `least` jobs, or a single worker, cost less right here.
pub fn together<T: Send>(jobs: &mut [T], least: usize, work: impl Fn(&mut T) + Sync + Send) {
    match crew().filter(|c| jobs.len() >= least && c.current_num_threads() > 1) {
        Some(crew) => crew.install(|| jobs.par_iter_mut().for_each(work)),
        None => jobs.iter_mut().for_each(work),
    }
}

/// Begins `work` on a worker and returns at once; the answer is taken from the channel when it is needed.
pub fn aside<T: Send + 'static>(work: impl FnOnce() -> T + Send + 'static) -> Receiver<T> {
    let (sender, answer) = channel();
    let run = move || {
        // Whoever waits learns of a panic from the closed channel.
        if let Ok(done) = catch_unwind(AssertUnwindSafe(work)) {
            drop(sender.send(done));
        }
    };
    match crew() {
        Some(crew) => crew.spawn(run),
        None => run(),
    }
    answer
}

type Job = Box<dyn FnOnce() + Send>;

/// Does `work` some time soon, one piece after the other, behind everything that is urgent.
pub fn later(work: impl FnOnce() + Send + 'static) {
    static QUEUE: OnceLock<Option<Mutex<Sender<Job>>>> = OnceLock::new();
    let start = || {
        let (sender, jobs) = channel::<Job>();
        let run = move || {
            step_back();
            // Whoever waits for a job that fails learns it from their own channel.
            jobs.into_iter().for_each(|job| drop(catch_unwind(AssertUnwindSafe(job))));
        };
        std::thread::Builder::new().name("rhc-later".into()).spawn(run).ok()?;
        Some(Mutex::new(sender))
    };
    match QUEUE.get_or_init(start) {
        Some(queue) => drop(queue.lock().unwrap_or_else(PoisonError::into_inner).send(Box::new(work))),
        // No thread to be had: then it has to be now.
        None => work(),
    }
}

/// On Linux a thread has its own priority; elsewhere it stays as it is.
fn step_back() {
    #[cfg(target_os = "linux")]
    {
        extern "C" {
            fn nice(by: i32) -> i32;
        }
        // SAFETY: a plain call of the C library that every Rust program on Linux is linked to.
        unsafe { nice(LATER_NICE) };
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn some_cores_stay_free_and_every_job_is_done_once() {
        assert_eq!([1, 2, 4, 8, 32].map(suitable), [1, 1, 2, 6, 8]);
        for count in [1, 3] {
            resize(count);
            assert_eq!(workers(), count);
            let mut jobs: Vec<u32> = (0..1000).collect();
            together(&mut jobs, 4, |j| *j += 1);
            assert!(jobs.iter().zip(1..).all(|(a, b)| *a == b));
        }
    }

    #[test]
    fn a_failure_later_stops_nobody() {
        let (sender, results) = channel();
        let lost = sender.clone();
        later(move || {
            let _hold = lost;
            panic!("on purpose");
        });
        later(move || sender.send(7).unwrap());
        assert_eq!(results.iter().collect::<Vec<i32>>(), [7]);
    }
}
