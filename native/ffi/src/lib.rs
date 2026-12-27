//! The only entry points Java may call. See NativeEngine.java for what each buffer holds.

mod memory;
mod panics;

use jni::objects::{JByteBuffer, JClass, JString};
use jni::sys::{jint, jlong, jstring};
use jni::JNIEnv;
use panics::{guarded, Part, PANICKED};
use rhc_cache::Shelves;
use rhc_core::bodies;
use rhc_ragdoll::{gpu, world};
use rhc_wounds::{hit, skin};
use std::panic::catch_unwind;
use std::path::PathBuf;
use std::sync::{LazyLock, Mutex, MutexGuard, PoisonError};

static SHELVES: LazyLock<Mutex<Shelves>> = LazyLock::new(Mutex::default);
static WORLD: Mutex<world::World> = Mutex::new(world::World::new());

fn world() -> MutexGuard<'static, world::World> {
    WORLD.lock().unwrap_or_else(PoisonError::into_inner)
}

fn shelves() -> MutexGuard<'static, Shelves> {
    SHELVES.lock().unwrap_or_else(PoisonError::into_inner)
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

/// Writes a file of compiled data; see rhc_cache::write. Returns the number of pages.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_cacheWrite(
    mut env: JNIEnv,
    _: JClass,
    path: JString,
    input: JByteBuffer,
    used: jint,
) -> jint {
    let path = file(&mut env, &path);
    guarded(Part::Cache, || rhc_cache::write(&path?, bytes(&env, &input, used)?).ok()?.try_into().ok())
}

/// Opens such a file under a number. Returns the number of pages.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_cacheOpen(
    mut env: JNIEnv,
    _: JClass,
    shelf: jint,
    path: JString,
) -> jint {
    let path = file(&mut env, &path);
    guarded(Part::Cache, || shelves().open(shelf, &path?).ok()?.try_into().ok())
}

/// The names of all its pages, one per line.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_cacheNames(env: JNIEnv, _: JClass, shelf: jint) -> jstring {
    text(&env, catch_unwind(|| shelves().names(shelf)).unwrap_or_default())
}

/// Copies one page. Returns its length; nothing is copied when that is more than there is room for.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_cacheRead(
    mut env: JNIEnv,
    _: JClass,
    shelf: jint,
    name: JString,
    output: JByteBuffer,
    room: jint,
) -> jint {
    let name = env.get_string(&name).map(String::from);
    guarded(Part::Cache, || {
        let shelves = shelves();
        let page = shelves.page(shelf, &name.ok()?)?;
        if page.len() <= room.try_into().ok()? {
            let to = checked::<u8>(&env, &output, page.len())?;
            // SAFETY: the size was just checked, and a mapped file can't overlap a buffer of Java's.
            unsafe { to.copy_from_nonoverlapping(page.as_ptr(), page.len()) };
        }
        page.len().try_into().ok()
    })
}

/// Memory in bytes: 0 what Rust holds now, 1 the most it ever held, 2 compiled data on disk.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_memory(_: JNIEnv, _: JClass, what: jint) -> jlong {
    match what {
        0 => memory::now() as jlong,
        1 => memory::peak() as jlong,
        _ => catch_unwind(|| shelves().size() as jlong).unwrap_or(0),
    }
}

fn file(env: &mut JNIEnv, path: &JString) -> Option<PathBuf> {
    Some(PathBuf::from(String::from(env.get_string(path).ok()?)))
}

fn text(env: &JNIEnv, text: String) -> jstring {
    env.new_string(text).map_or(std::ptr::null_mut(), |s| s.into_raw())
}

fn checked<T>(env: &JNIEnv, buffer: &JByteBuffer, count: usize) -> Option<*mut T> {
    let ptr = env.get_direct_buffer_address(buffer).ok()?.cast::<T>();
    let fits = env.get_direct_buffer_capacity(buffer).ok()? >= count.checked_mul(size_of::<T>())?;
    (fits && ptr.is_aligned()).then_some(ptr)
}

fn bytes<'a>(env: &JNIEnv, buffer: &'a JByteBuffer, count: jint) -> Option<&'a [u8]> {
    let count = count.try_into().ok()?;
    // SAFETY: as below.
    checked(env, buffer, count).map(|p| unsafe { std::slice::from_raw_parts(p, count) })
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
