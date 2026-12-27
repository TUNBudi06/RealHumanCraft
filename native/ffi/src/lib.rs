//! The only entry points Java may call. See NativeEngine.java for what each buffer holds.

mod memory;
mod panics;

use jni::objects::{JByteBuffer, JClass, JString};
use jni::sys::{jboolean, jdouble, jfloat, jint, jlong, jstring};
use jni::JNIEnv;
use panics::{guarded, Part, PANICKED};
use rhc_cache::Shelves;
use rhc_core::bodies;
use rhc_gpu::schedule::{Cuda, Game, Mode};
use rhc_ragdoll::world;
use rhc_wounds::{hit, skin, studio::Studio};
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::PathBuf;
use std::sync::{LazyLock, Mutex, MutexGuard, PoisonError};

static SHELVES: LazyLock<Mutex<Shelves>> = LazyLock::new(Mutex::default);
static STUDIO: LazyLock<Mutex<Studio>> = LazyLock::new(Mutex::default);
static BLOOD: Mutex<rhc_blood::Blood> = Mutex::new(rhc_blood::Blood::new());
static CROWD: LazyLock<Mutex<rhc_motion::Crowd>> = LazyLock::new(Mutex::default);
static WORLD: Mutex<world::World> = Mutex::new(world::World::new());

fn world() -> MutexGuard<'static, world::World> {
    WORLD.lock().unwrap_or_else(PoisonError::into_inner)
}

fn studio() -> MutexGuard<'static, Studio> {
    STUDIO.lock().unwrap_or_else(PoisonError::into_inner)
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

/// Moves everyone in view one tick ahead. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_motionTick(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    let crowd = || CROWD.lock().unwrap_or_else(PoisonError::into_inner);
    let result = guarded(Part::Motion, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        let output = floats_mut(&env, &output, room.try_into().ok()?)?;
        crowd().tick(input, output)?.try_into().ok()
    });
    if result == PANICKED {
        crowd().clear();
    }
    result
}

/// Everything that happens to blood outside of bodies in one tick; see native/blood. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bloodTick(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    let blood = || BLOOD.lock().unwrap_or_else(PoisonError::into_inner);
    let result = guarded(Part::Blood, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        let output = floats_mut(&env, &output, room.try_into().ok()?)?;
        blood().tick(input, output)?.try_into().ok()
    });
    if result == PANICKED {
        blood().clear();
    }
    result
}

/// Another world: no drops and no stains.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bloodClear(_: JNIEnv, _: JClass) {
    BLOOD.lock().unwrap_or_else(PoisonError::into_inner).clear();
}

/// Smooths one pose for the picture that is being drawn, in place. Returns 1, or 0 when nobody knows this body.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_motionPose(
    env: JNIEnv,
    _: JClass,
    id: jint,
    key: jint,
    time: jdouble,
    pose: JByteBuffer,
) -> jint {
    let crowd = || CROWD.lock().unwrap_or_else(PoisonError::into_inner);
    let result = guarded(Part::Motion, || {
        let pose = floats_mut(&env, &pose, rhc_motion::POSE)?;
        crowd().show(id, key, time, pose).map(jint::from)
    });
    if result == PANICKED {
        crowd().clear();
    }
    result
}

/// Where hands and tools are during a piece of medical work, in place: rhc_motion::work. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_motionWork(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Motion, || {
        let input = floats(&env, &buffer, rhc_motion::WORK_IN)?.to_vec();
        rhc_motion::work(&input, floats_mut(&env, &buffer, rhc_motion::WORK_OUT)?)?;
        rhc_motion::WORK_OUT.try_into().ok()
    })
}

/// Share of a treatment that has arrived, in thousandths, after a share of its time.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_workDone(_: JNIEnv, _: JClass, kind: jint, time: jfloat) -> jint {
    guarded(Part::Motion, || Some((rhc_motion::done(rhc_motion::Kind::of(kind as f32)?, time) * 1000.0) as jint))
}

/// Notes the wounds of one player for painting; see rhc_wounds::skin::plan.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_skinAdd(
    env: JNIEnv,
    _: JClass,
    id: jint,
    input: JByteBuffer,
    used: jint,
) -> jint {
    guarded(Part::Skin, || {
        let plan = skin::plan(floats(&env, &input, used.try_into().ok()?)?)?;
        studio().add(id, plan);
        Some(0)
    })
}

/// Starts what was noted. The numbers are those in front of a ragdoll tick.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_skinTick(
    _: JNIEnv,
    _: JClass,
    mode: jint,
    percent: jint,
    busy: jboolean,
    on_integrated: jboolean,
) -> jint {
    let game = Game { busy: busy != 0, on_integrated: on_integrated != 0 };
    guarded(Part::Skin, || {
        studio().tick(Mode::read(mode as f32, percent as f32), game);
        Some(0)
    })
}

/// Fetches a finished picture. Returns the pixels written, 0 while it is not ready.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_skinTake(
    env: JNIEnv,
    _: JClass,
    id: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Skin, || {
        let Some(pixels) = studio().take(id) else { return Some(0) };
        let to = checked::<u32>(&env, &output, room.try_into().ok()?).filter(|_| pixels.len() <= room as usize)?;
        // SAFETY: the size was just checked, and our own memory can't overlap a buffer of Java's.
        unsafe { to.copy_from_nonoverlapping(pixels.as_ptr(), pixels.len()) };
        pixels.len().try_into().ok()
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
        let line = |c: &rhc_gpu::Card| format!("{}{}", if c.integrated { 'i' } else { 'd' }, c.name);
        rhc_gpu::cards().iter().map(line).collect::<Vec<_>>().join("\n")
    });
    text(&env, names.unwrap_or_default())
}

/// Most bytes our buffers may take on a card with its own memory.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_graphicsLimit(
    _: JNIEnv,
    _: JClass,
    bytes: jlong,
    cuda: jint,
    from: jint,
) {
    rhc_gpu::set_limit(bytes.max(0) as u64);
    let wish = [Cuda::Auto, Cuda::Always, Cuda::Never].get(cuda as usize).copied().unwrap_or_default();
    world().cuda = (wish, from.max(1) as usize);
}

/// Milliseconds one card needs for a tick of 1000 ragdolls. Takes a moment.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_graphicsSpeed(_: JNIEnv, _: JClass, card: jint) -> jfloat {
    let card = usize::try_from(card).ok().and_then(|i| rhc_gpu::known_cards().get(i));
    card.and_then(|c| catch_unwind(AssertUnwindSafe(|| world::speed(c))).ok()).unwrap_or(f32::NAN)
}

/// For each card: its state (0 unused, 1 opening, 2 ready, 3 failed), its part of the ragdolls from 0 to 1, the
/// milliseconds of its last work, bytes in use on it, the seconds it has worked in all and 1 if it last worked through
/// CUDA; then the pictures cards painted. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_graphicsLoad(
    env: JNIEnv,
    _: JClass,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Ragdolls, || {
        let loads: Vec<[f32; 3]> = world().load().collect();
        let mut all = vec![];
        for (i, card) in rhc_gpu::known_cards().iter().enumerate() {
            let [share, millis, cuda] = loads.get(i).copied().unwrap_or_default();
            all.extend([f32::from(card.state()), share, millis, card.memory() as f32, card.worked().as_secs_f32(), cuda]);
        }
        all.push(studio().on_cards as f32);
        floats_mut(&env, &output, room.try_into().ok()?)?.get_mut(..all.len())?.copy_from_slice(&all);
        all.len().try_into().ok()
    })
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
