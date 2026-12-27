//! One build for every processor: hot loops exist twice in it, once for the vector instructions every PC has and once
//! for AVX2, and the choice is made while the game runs. On ARM, NEON is always there and needs no second copy.

use std::sync::atomic::{AtomicBool, Ordering::Relaxed};

/// Makes `wide` do without the wider instructions, to see what they gain.
static NARROW: AtomicBool = AtomicBool::new(false);

pub fn set_narrow(narrow: bool) {
    NARROW.store(narrow, Relaxed);
}

/// Runs `work`, compiled for the widest instructions this processor has. Everything it calls must be small enough or
/// marked to be inlined; the results are the same bit for bit.
#[inline(always)]
pub fn wide<R>(work: impl FnOnce() -> R) -> R {
    #[cfg(target_arch = "x86_64")]
    {
        #[target_feature(enable = "avx2")]
        fn run<R>(work: impl FnOnce() -> R) -> R {
            work()
        }
        if !NARROW.load(Relaxed) && is_x86_feature_detected!("avx2") {
            // SAFETY: the processor was just asked whether it has them.
            return unsafe { run(work) };
        }
    }
    work()
}
