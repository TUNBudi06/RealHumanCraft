//! The only entry points Java may call. Everything here is stateless, so the
//! client and server threads can call in at the same time.

mod bodies;

use jni::objects::{JByteBuffer, JClass};
use jni::sys::jint;
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};

const BAD_BUFFER: jint = -1;
const PANICKED: jint = -2;

/// Processes `count` bodies. Returns `count`, or a negative code that makes
/// Java switch to its fallback.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_step(
    env: JNIEnv,
    _class: JClass,
    input: JByteBuffer,
    output: JByteBuffer,
    count: jint,
) -> jint {
    // A panic must not cross into the JVM: it would take the game down.
    catch_unwind(AssertUnwindSafe(|| {
        let Ok(n) = usize::try_from(count) else { return BAD_BUFFER };
        let (Some(i), Some(o)) = (
            floats(&env, &input, n, bodies::INPUT),
            floats(&env, &output, n, bodies::OUTPUT),
        ) else {
            return BAD_BUFFER;
        };
        // SAFETY: `floats` checked size and alignment; Java owns both direct buffers
        // for the whole call, never shares them between threads, and they are separate allocations.
        let (input, output) = unsafe {
            (
                std::slice::from_raw_parts(i, n * bodies::INPUT),
                std::slice::from_raw_parts_mut(o, n * bodies::OUTPUT),
            )
        };
        bodies::step(input, output);
        count
    }))
    .unwrap_or(PANICKED)
}

fn floats(env: &JNIEnv, buffer: &JByteBuffer, n: usize, stride: usize) -> Option<*mut f32> {
    let bytes = n.checked_mul(stride * size_of::<f32>())?;
    let ptr = env.get_direct_buffer_address(buffer).ok()?.cast::<f32>();
    let fits = env.get_direct_buffer_capacity(buffer).ok()? >= bytes;
    (fits && ptr.is_aligned()).then_some(ptr)
}
