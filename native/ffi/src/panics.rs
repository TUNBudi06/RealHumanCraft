//! Keeps a panic inside this library: Java gets an error code and the story behind it.

use std::backtrace::Backtrace;
use std::panic::{catch_unwind, panic_any, set_hook, AssertUnwindSafe};
use std::sync::atomic::{AtomicU32, Ordering};
use std::sync::{Mutex, Once, PoisonError};

use jni::sys::jint;

/// What can fail by itself; the order matches Engine.Part in Java.
#[derive(Clone, Copy)]
pub enum Part {
    Bodies,
    Hits,
    Vitals,
    Skin,
    Ragdolls,
    Cache,
    Motion,
    Blood,
    Budget,
    Gore,
    Mind,
}

pub const BAD_BUFFER: jint = -1;
pub const PANICKED: jint = -2;

static LAST: Mutex<String> = Mutex::new(String::new());
/// One bit per part.
static ARMED: AtomicU32 = AtomicU32::new(0);

/// A panic must not cross into the JVM: it would take the game down.
pub fn guarded(part: Part, work: impl FnOnce() -> Option<jint>) -> jint {
    static HOOK: Once = Once::new();
    HOOK.call_once(|| {
        set_hook(Box::new(|info| {
            *LAST.lock().unwrap_or_else(PoisonError::into_inner) = format!("{info}\n{}", Backtrace::force_capture());
        }));
    });
    let work = || {
        if ARMED.fetch_and(!(1 << part as u32), Ordering::Relaxed) & 1 << part as u32 != 0 {
            panic_any("on purpose, from /bodysim panic");
        }
        work()
    };
    catch_unwind(AssertUnwindSafe(work)).map_or(PANICKED, |r| r.unwrap_or(BAD_BUFFER))
}

/// Makes the next call into one part panic, to test what happens then.
pub fn arm(part: jint) {
    ARMED.fetch_or(1u32.checked_shl(part as u32).unwrap_or(0), Ordering::Relaxed);
}

/// The latest panic with its stack.
pub fn last() -> String {
    LAST.lock().unwrap_or_else(PoisonError::into_inner).clone()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_panic_becomes_a_code_once_and_leaves_its_story() {
        assert_eq!(guarded(Part::Bodies, || None), BAD_BUFFER);
        arm(Part::Skin as jint);
        assert_eq!(guarded(Part::Bodies, || Some(3)), 3, "only the armed part fails");
        assert_eq!(guarded(Part::Skin, || Some(3)), PANICKED);
        assert!(last().contains("on purpose"), "{}", last());
        assert_eq!(guarded(Part::Skin, || Some(3)), 3, "and only once");
        let nothing: [i32; 0] = [];
        assert_eq!(guarded(Part::Vitals, || nothing.iter().map(|n| 1 / n).next().or(Some([1][nothing.len() + 1]))), PANICKED);
        assert!(last().contains("out of bounds"), "{}", last());
    }
}
