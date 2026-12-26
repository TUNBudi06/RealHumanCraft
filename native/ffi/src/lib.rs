//! The only entry points Java may call. See NativeEngine.java for what each buffer holds.

mod panics;

use jni::objects::{JByteBuffer, JClass};
use jni::sys::{jint, jstring};
use jni::JNIEnv;
use panics::{guarded, Part, PANICKED};
use rhc_core::bodies;
use rhc_ragdoll::{gpu, world};
use rhc_wounds::{hit, skin};
use std::panic::catch_unwind;
use std::sync::{Mutex, MutexGuard, PoisonError};

static WORLD: Mutex<world::World> = Mutex::new(world::World::new());

fn world() -> MutexGuard<'static, world::World> {
    WORLD.lock().unwrap_or_else(PoisonError::into_inner)
}

/// After a panic the ragdolls may be half moved, so they all go.
fn guarded_world(work: impl FnOnce(&mut world::World) -> Option<jint>) -> jint {
    let result = guarded(Part::Ragdolls, || work(&mut world()));
    if result == PANICKED {
        world().clear();
    }
    result
}

/// Makes the next call into a part panic; see Engine.Part.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_panicNext(_: JNIEnv, _: JClass, part: jint) {
    panics::arm(part);
}

/// The latest panic with its stack.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_lastPanic(env: JNIEnv, _: JClass) -> jstring {
    text(&env, panics::last())
}

/// Processes `count` bodies. Returns `count`, or a negative code that makes
/// Java switch to its fallback.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_step(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    output: JByteBuffer,
    count: jint,
) -> jint {
    guarded(Part::Bodies, || {
        let n = usize::try_from(count).ok()?;
        let input = floats(&env, &input, n.checked_mul(bodies::INPUT)?)?;
        let output = floats_mut(&env, &output, n.checked_mul(bodies::OUTPUT)?)?;
        bodies::step(input, output);
        Some(count)
    })
}

/// Works out the wounds of one blow. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bodyHit(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Hits, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        let output = floats_mut(&env, &output, room.try_into().ok()?)?;
        hit::hit(input, output)?.try_into().ok()
    })
}

/// Moves every living body in the batch ahead in time. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bodiesLive(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Vitals, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        let output = floats_mut(&env, &output, room.try_into().ok()?)?;
        rhc_physiology::tick(input, output)?.try_into().ok()
    })
}

/// Paints the wounds of one player over the skin. Returns the pixels written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_skinPaint(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Skin, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        let output = floats_mut(&env, &output, room.try_into().ok()?)?;
        // SAFETY: both are four bytes and any bits are a valid colour.
        let pixels = unsafe { std::slice::from_raw_parts_mut(output.as_mut_ptr().cast::<u32>(), output.len()) };
        skin::paint(input, pixels)?.try_into().ok()
    })
}

/// Adds a ragdoll. Returns its id.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_ragdollAdd(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded_world(|world| {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        let output = floats_mut(&env, &output, room.try_into().ok()?)?;
        world.add(input, output)?.try_into().ok()
    })
}

/// Moves every ragdoll one tick ahead. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_ragdollTick(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded_world(|world| {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        let output = floats_mut(&env, &output, room.try_into().ok()?)?;
        world.tick(input, output)?.try_into().ok()
    })
}

/// Removes one ragdoll, or all of them for a negative id.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_ragdollRemove(_: JNIEnv, _: JClass, id: jint) -> jint {
    guarded_world(|world| {
        match u32::try_from(id) {
            Ok(id) => world.remove(id),
            Err(_) => world.clear(),
        }
        Some(0)
    })
}

/// Looks for graphics cards, which takes a moment. Returns one per line, "i" or "d" before the name.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_graphicsCards(env: JNIEnv, _: JClass) -> jstring {
    let names = catch_unwind(|| {
        let line = |c: &gpu::Card| format!("{}{}", if c.integrated { 'i' } else { 'd' }, c.name);
        gpu::cards().iter().map(line).collect::<Vec<_>>().join("\n")
    });
    text(&env, names.unwrap_or_default())
}

/// Compares CPU and graphics cards; takes a few seconds. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_ragdollBench(
    env: JNIEnv,
    _: JClass,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Ragdolls, || {
        let results = world::bench();
        floats_mut(&env, &output, room.try_into().ok()?)?.get_mut(..results.len())?.copy_from_slice(&results);
        results.len().try_into().ok()
    })
}

fn text(env: &JNIEnv, text: String) -> jstring {
    env.new_string(text).map_or(std::ptr::null_mut(), |s| s.into_raw())
}

fn checked(env: &JNIEnv, buffer: &JByteBuffer, count: usize) -> Option<*mut f32> {
    let ptr = env.get_direct_buffer_address(buffer).ok()?.cast::<f32>();
    let fits = env.get_direct_buffer_capacity(buffer).ok()? >= count.checked_mul(size_of::<f32>())?;
    (fits && ptr.is_aligned()).then_some(ptr)
}

fn floats<'a>(env: &JNIEnv, buffer: &'a JByteBuffer, count: usize) -> Option<&'a [f32]> {
    // SAFETY: size and alignment are checked, and Java leaves its buffers alone during a call.
    checked(env, buffer, count).map(|p| unsafe { std::slice::from_raw_parts(p, count) })
}

#[allow(clippy::mut_from_ref)]
fn floats_mut<'a>(env: &JNIEnv, buffer: &'a JByteBuffer, count: usize) -> Option<&'a mut [f32]> {
    // SAFETY: as above, and Java always passes separate buffers for input and output.
    checked(env, buffer, count).map(|p| unsafe { std::slice::from_raw_parts_mut(p, count) })
}
