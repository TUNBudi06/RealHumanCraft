//! The only entry points Java may call. See NativeEngine.java for what each buffer holds.

mod bench;
mod later;
mod memory;
mod panics;

use jni::objects::{JByteBuffer, JClass, JString};
use jni::sys::{jboolean, jdouble, jfloat, jint, jlong, jstring};
use jni::JNIEnv;
use later::{Answer, Batches};
use panics::{guarded, Part, PANICKED};
use rhc_cache::Shelves;
use rhc_core::bodies;
use rhc_gpu::schedule::{Cuda, Game, Mode};
use rhc_pace::{budget::Governor, crew, machine};
use rhc_ragdoll::world;
use rhc_wounds::{hit, skin, studio::Studio};
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::PathBuf;
use std::sync::{LazyLock, Mutex, MutexGuard, PoisonError};

static SHELVES: LazyLock<Mutex<Shelves>> = LazyLock::new(Mutex::default);
static STUDIO: LazyLock<Mutex<Studio>> = LazyLock::new(Mutex::default);
static BLOOD: Mutex<rhc_blood::Blood> = Mutex::new(rhc_blood::Blood::new());
static CROWD: LazyLock<Mutex<rhc_motion::Crowd>> = LazyLock::new(Mutex::default);
static BATCHES: LazyLock<Mutex<Batches>> = LazyLock::new(Mutex::default);
/// The client's and the server's.
static GOVERNORS: [Mutex<Governor>; 2] = [const { Mutex::new(Governor::new()) }; 2];
/// Ragdolls that the client shows, and those by which the server decides where bodies are.
static WORLDS: [Mutex<world::World>; 2] = [const { Mutex::new(world::World::new()) }; 2];

fn world(server: bool) -> MutexGuard<'static, world::World> {
    WORLDS[usize::from(server)].lock().unwrap_or_else(PoisonError::into_inner)
}

fn studio() -> MutexGuard<'static, Studio> {
    STUDIO.lock().unwrap_or_else(PoisonError::into_inner)
}

fn batches() -> MutexGuard<'static, Batches> {
    BATCHES.lock().unwrap_or_else(PoisonError::into_inner)
}

fn shelves() -> MutexGuard<'static, Shelves> {
    SHELVES.lock().unwrap_or_else(PoisonError::into_inner)
}

/// After a panic the ragdolls may be half moved, so they all go.
fn guarded_world(server: bool, work: impl FnOnce(&mut world::World) -> Option<jint>) -> jint {
    let result = guarded(Part::Ragdolls, || work(&mut world(server)));
    if result == PANICKED {
        world(server).clear();
    }
    result
}

/// After a panic the pictures under way may be half painted, so they are begun again.
fn guarded_studio(work: impl FnOnce() -> Option<jint>) -> jint {
    let result = guarded(Part::Skin, work);
    if result == PANICKED {
        *studio() = Studio::default();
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

/// Processes `count` bodies. Returns `count`, or a negative code.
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

/// Where the box of every region of one body is. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bodyPoses(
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
        hit::poses(input, output)?.try_into().ok()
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

/// The same for bodies nobody is near, behind everything urgent. Returns a number to fetch the result with.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bodiesLater(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    room: jint,
) -> jint {
    guarded(Part::Vitals, || {
        let input = floats(&env, &input, used.try_into().ok()?)?.to_vec();
        Some(batches().start(input, room.try_into().ok()?))
    })
}

/// Returns the floats written, 0 while they are not ready.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bodiesTake(
    env: JNIEnv,
    _: JClass,
    number: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Vitals, || match batches().take(number)? {
        Answer::NotYet => Some(0),
        Answer::Done(code, result) => {
            if code > 0 {
                floats_mut(&env, &output, room.try_into().ok()?)?.get_mut(..result.len())?.copy_from_slice(&result);
            }
            Some(code)
        }
    })
}

/// The world is closed: nobody will ask for its bodies any more.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bodiesForget(_: JNIEnv, _: JClass) {
    batches().clear();
}

/// How much detail there is time for on one side, 0 the client and 1 the server; see rhc_pace::budget for the
/// numbers. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_budgetTick(
    env: JNIEnv,
    _: JClass,
    side: jint,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Budget, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        let output = floats_mut(&env, &output, room.try_into().ok()?)?;
        let mut governor = GOVERNORS.get(usize::try_from(side).ok()?)?.lock().unwrap_or_else(PoisonError::into_inner);
        governor.tick(input, machine::memory().map(|m| m.1), output)?.try_into().ok()
    })
}

/// A new world begins with all its detail.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_budgetReset(_: JNIEnv, _: JClass, side: jint) {
    if let Some(governor) = usize::try_from(side).ok().and_then(|i| GOVERNORS.get(i)) {
        *governor.lock().unwrap_or_else(PoisonError::into_inner) = Governor::new();
    }
}

/// Sets the number of worker threads; 0 leaves it to Rust.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_workers(_: JNIEnv, _: JClass, count: jint) {
    let _ = catch_unwind(|| crew::resize(count.max(0) as usize));
}

/// What the computer is made of: cores, threads, our workers, megabytes of memory in all and free, degrees of the
/// processor (not a number where nobody tells) and how often Rust asked for memory. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_device(env: JNIEnv, _: JClass, output: JByteBuffer, room: jint) -> jint {
    guarded(Part::Budget, || {
        let ((cores, threads), (all, free)) = (machine::cores(), machine::memory().unwrap_or((f32::NAN, f32::NAN)));
        let heat = machine::heat().unwrap_or(f32::NAN);
        // Only differences of this one matter, so it may start over.
        let asked = (memory::count() % (1 << 24)) as f32;
        let facts = [cores as f32, threads as f32, crew::workers() as f32, all, free, heat, asked];
        floats_mut(&env, &output, room.try_into().ok()?)?.get_mut(..facts.len())?.copy_from_slice(&facts);
        facts.len().try_into().ok()
    })
}

/// The name of the widest vector instructions of the processor.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_vectors(env: JNIEnv, _: JClass) -> jstring {
    text(&env, machine::vectors().into())
}

/// Measures every system for about a second; see bench::all. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_deviceBench(
    env: JNIEnv,
    _: JClass,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Budget, || {
        let results = bench::all();
        floats_mut(&env, &output, room.try_into().ok()?)?.get_mut(..results.len())?.copy_from_slice(&results);
        results.len().try_into().ok()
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

/// The body during a blow or in a fighting stance, in place: rhc_motion::strike. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_motionStrike(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Motion, || {
        let input = floats(&env, &buffer, rhc_motion::STRIKE_IN)?.to_vec();
        rhc_motion::strike(&input, floats_mut(&env, &buffer, rhc_motion::STRIKE_OUT)?)?.try_into().ok()
    })
}

/// Arms and legs in water and in flight, in place: rhc_motion::swim. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_motionSwim(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Motion, || {
        let input = floats(&env, &buffer, rhc_motion::SWIM_IN)?.to_vec();
        rhc_motion::swim(&input, floats_mut(&env, &buffer, rhc_motion::SWIM_OUT)?)?.try_into().ok()
    })
}

/// A hand at work on a block, in place: rhc_motion::tool. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_motionTool(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Motion, || {
        let input = floats(&env, &buffer, rhc_motion::TOOL_IN)?.to_vec();
        rhc_motion::tool(&input, floats_mut(&env, &buffer, rhc_motion::TOOL_OUT)?)?.try_into().ok()
    })
}

/// Something picked up off the ground with the whole body, in place: rhc_motion::pick. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_motionPick(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Motion, || {
        let input = floats(&env, &buffer, rhc_motion::PICK_IN)?.to_vec();
        rhc_motion::pick(&input, floats_mut(&env, &buffer, rhc_motion::PICK_OUT)?)?.try_into().ok()
    })
}

/// A bow drawn or a shield raised, in place: rhc_motion::aim. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_motionAim(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Motion, || {
        let input = floats(&env, &buffer, rhc_motion::AIM_IN)?.to_vec();
        rhc_motion::aim(&input, floats_mut(&env, &buffer, rhc_motion::AIM_OUT)?)?.try_into().ok()
    })
}

/// Whether a blade stays in what it met: rhc_motion::stick. Returns 1 and writes the depth in blocks, or -1 for no.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_motionStick(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Motion, || {
        let [depth] = [rhc_motion::stick(floats(&env, &buffer, 8)?).unwrap_or(-1.0)];
        floats_mut(&env, &buffer, 1)?[0] = depth;
        Some(1)
    })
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

/// An arm that reaches for a place, in place: x, y, z from the shoulder and the side, to x, y, z, elbow.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_armReach(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Motion, || {
        let [x, y, z, side] = floats(&env, &buffer, 4)?.try_into().ok()?;
        floats_mut(&env, &buffer, 4)?.copy_from_slice(&rhc_motion::hold_reach(rhc_core::math::v(x, y, z), side));
        Some(4)
    })
}

/// The pose on a ledge or a seat, in place: kind, ticks, clock, weak, depth, moving.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_motionPerch(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Motion, || {
        let [kind, ticks, clock, weak, depth, moving] = floats(&env, &buffer, 6)?.try_into().ok()?;
        let body = rhc_motion::Perching { kind: kind as u8, ticks, clock, weak, depth, moving: moving > 0.0 };
        floats_mut(&env, &buffer, rhc_motion::PERCH_OUT)?.copy_from_slice(&rhc_motion::perch(&body));
        rhc_motion::PERCH_OUT.try_into().ok()
    })
}

/// How far one pull tears a part off someone held, in place: rhc_wounds::tear. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bodyTear(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Hits, || {
        let input: [f32; rhc_wounds::TEAR_IN] = floats(&env, &buffer, rhc_wounds::TEAR_IN)?.try_into().ok()?;
        rhc_wounds::tear(&input, floats_mut(&env, &buffer, rhc_wounds::TEAR_IN)?)?.try_into().ok()
    })
}

/// Whether someone loses their hold on a ladder or their footing on stairs, in place: rhc_motion::slip. Returns the
/// floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bodySlip(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Bodies, || {
        let input: [f32; rhc_motion::SLIP_IN] = floats(&env, &buffer, rhc_motion::SLIP_IN)?.try_into().ok()?;
        rhc_motion::slip(&input, floats_mut(&env, &buffer, rhc_motion::SLIP_IN)?)?.try_into().ok()
    })
}

/// How a body gets about with what it has left, in place: rhc_motion::gait. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_bodyGait(env: JNIEnv, _: JClass, buffer: JByteBuffer) -> jint {
    guarded(Part::Bodies, || rhc_motion::gait(floats_mut(&env, &buffer, rhc_motion::GAIT_IN)?)?.try_into().ok())
}

static DRIVE: Mutex<Option<rhc_mind::Drive>> = Mutex::new(None);

fn drive(work: impl FnOnce(&mut rhc_mind::Drive) -> Option<jint>) -> jint {
    let mut held = DRIVE.lock().unwrap_or_else(PoisonError::into_inner);
    let result = guarded(Part::Mind, || work(held.get_or_insert_with(Default::default)));
    // After a panic what it holds may be half written: Java sends it all again.
    if result == PANICKED {
        *held = None;
    }
    result
}

/// One tick of the mobs Rust runs: rhc_mind::Drive::tick. Returns the numbers written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_aiTick(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    drive(|d| {
        let input = doubles(&env, &input, used.try_into().ok()?)?;
        d.tick(input, doubles_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// What the mobs of one tick that fight with more than walking are about: rhc_mind::Drive::tactics. Returns the numbers written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_aiTactics(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    drive(|d| {
        let input = doubles(&env, &input, used.try_into().ok()?)?;
        d.tactics(input, doubles_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// What the water mobs of one tick decide: rhc_mind::Drive::sea. Returns the numbers written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_aiSea(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    drive(|d| {
        let input = doubles(&env, &input, used.try_into().ok()?)?;
        d.sea(input, doubles_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// What the pets and hunters of one tick decide: rhc_mind::Drive::land. Returns the numbers written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_aiLand(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    drive(|d| {
        let input = doubles(&env, &input, used.try_into().ok()?)?;
        d.land(input, doubles_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// One question about a wither or the dragon: rhc_mind::boss. Returns the numbers written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_aiBoss(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Mind, || {
        let input = doubles(&env, &input, used.try_into().ok()?)?;
        rhc_mind::boss(input, doubles_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// The block classes of one chunk section, 4096 bytes.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_aiSection(
    env: JNIEnv,
    _: JClass,
    level: jint,
    x: jint,
    y: jint,
    z: jint,
    blocks: JByteBuffer,
) -> jint {
    drive(|d| d.section((level, x, y, z), bytes(&env, &blocks, rhc_mind::nav::SECTION.try_into().ok()?)?).then_some(0))
}

#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_aiBlock(
    _: JNIEnv,
    _: JClass,
    level: jint,
    x: jint,
    y: jint,
    z: jint,
    class: jint,
) -> jint {
    drive(|d| {
        d.changed(level, [x, y, z], class.try_into().ok()?);
        Some(0)
    })
}

/// Drops one section, or everything when the level is below zero.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_aiForget(_: JNIEnv, _: JClass, level: jint, x: jint, y: jint, z: jint) -> jint {
    drive(|d| {
        if level < 0 {
            d.clear();
        } else {
            d.world.forget((level, x, y, z));
        }
        Some(0)
    })
}

/// The way still ahead of one mob, three numbers a point. Returns the numbers written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_aiPath(env: JNIEnv, _: JClass, id: jint, output: JByteBuffer, room: jint) -> jint {
    drive(|d| {
        let out = doubles_mut(&env, &output, room.try_into().ok()?)?;
        let mut written = 0;
        for (point, out) in d.path(id).zip(out.chunks_exact_mut(3)) {
            out.copy_from_slice(&point);
            written += 3;
        }
        Some(written)
    })
}

/// One think of every zombie: rhc_mind::think. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindThink(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::think(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// One think of every armed mob in a fight: rhc_mind::melee. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindMelee(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::melee(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// Whether zombies after someone unseen keep on, and how they go at doors: rhc_mind::pursue. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindPursue(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::pursue(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// Zombies over someone who is down: rhc_mind::feast. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindFeast(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::feast(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// Whom an iron golem goes for and where it runs: rhc_mind::guard. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindGuard(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::guard(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// The next column on the way somewhere: rhc_mind::step. The number of columns when there is none.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindStep(
    env: JNIEnv,
    _: JClass,
    floors: JByteBuffer,
    side: jint,
    start: jint,
    goal: jint,
    x: jfloat,
    z: jfloat,
) -> jint {
    guarded(Part::Mind, || {
        let side = usize::try_from(side).ok()?;
        let cells = side.checked_mul(side)?;
        let floors = floats(&env, &floors, cells)?;
        rhc_mind::step(floors, side, start.try_into().ok()?, goal.try_into().ok()?, [x, z]).unwrap_or(cells).try_into().ok()
    })
}

/// How many guards a village keeps and how hard they train: rhc_mind::plan. Writes guards, vigour and odds.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindPatrolPlan(
    env: JNIEnv,
    _: JClass,
    adults: jint,
    golems: jint,
    raid: jfloat,
    target: jfloat,
    most: jfloat,
    output: JByteBuffer,
) -> jint {
    guarded(Part::Mind, || {
        let out = floats_mut(&env, &output, 3)?;
        let p = rhc_mind::plan(adults.max(0) as u32, golems.max(0) as u32, raid, target, most);
        out.copy_from_slice(&[p.guards as f32, p.vigour, p.odds]);
        Some(3)
    })
}

/// What one village guard does: rhc_mind::watch. Returns the floats written.
/// Where a village's next house goes: rhc_mind::site. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindSite(env: JNIEnv, _: JClass, input: JByteBuffer, used: jint, output: JByteBuffer, room: jint) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::site(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// The blocks of a house in the order they go up: rhc_mind::house. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindHouse(env: JNIEnv, _: JClass, input: JByteBuffer, used: jint, output: JByteBuffer, room: jint) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::house(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// Who a villager is: rhc_mind::folk. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindFolk(env: JNIEnv, _: JClass, input: JByteBuffer, used: jint, output: JByteBuffer, room: jint) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::folk(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// A villager's needs after a while: rhc_mind::needs. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindNeeds(env: JNIEnv, _: JClass, input: JByteBuffer, used: jint, output: JByteBuffer, room: jint) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::needs(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// What a villager would do now: rhc_mind::choose. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindChoose(env: JNIEnv, _: JClass, input: JByteBuffer, used: jint, output: JByteBuffer, room: jint) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::choose(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindWatch(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Mind, || {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        rhc_mind::watch(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// How many zombies gather now: rhc_mind::horde.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindHorde(
    _: JNIEnv,
    _: JClass,
    blood: jfloat,
    noises: jfloat,
    dead: jfloat,
    rare: jboolean,
    roll: jfloat,
) -> jint {
    guarded(Part::Mind, || Some(rhc_mind::horde(blood, noises, dead, rare != 0, roll) as jint))
}

/// What a hurt mob does: 0 carry on, 1 run, 2 rage.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_mindMood(
    _: JNIEnv,
    _: JClass,
    health: jfloat,
    bleeding: jfloat,
    hunter: jboolean,
) -> jint {
    guarded(Part::Mind, || Some(rhc_mind::mood(health, bleeding, hunter != 0) as jint))
}

/// The end of a severed limb: rhc_gore::end. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_goreEnd(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Gore, || {
        let input = floats(&env, &input, rhc_gore::INPUT)?;
        rhc_gore::end(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// A wound with depth: rhc_gore::wound. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_goreWound(
    env: JNIEnv,
    _: JClass,
    input: JByteBuffer,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Gore, || {
        let input = floats(&env, &input, rhc_gore::WOUND_INPUT)?;
        rhc_gore::wound(input, floats_mut(&env, &output, room.try_into().ok()?)?)?.try_into().ok()
    })
}

/// Share of a treatment that has arrived, in thousandths, after a share of its time.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_workDone(_: JNIEnv, _: JClass, kind: jint, time: jfloat) -> jint {
    guarded(Part::Motion, || Some((rhc_motion::done(rhc_motion::Kind::of(kind as f32)?, time) * 1000.0) as jint))
}

/// What a dose of general anaesthetic adds to the blood, in thousandths: rhc_physiology::dose.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_anaestheticDose(_: JNIEnv, _: JClass, strength: jfloat, kilos: jfloat, blood: jfloat) -> jint {
    guarded(Part::Vitals, || Some((rhc_physiology::dose(strength, kilos, blood) * 1000.0) as jint))
}

/// How an operation ends: rhc_physiology::surgery. Returns the number of its outcome.
#[no_mangle]
#[allow(clippy::too_many_arguments)]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_surgery(
    _: JNIEnv,
    _: JClass,
    quality: jfloat,
    patient: jint,
    on_self: jboolean,
    light: jfloat,
    on_table: jboolean,
    clean: jfloat,
    pain: jfloat,
    blood: jfloat,
    roll: jfloat,
) -> jint {
    let operation = rhc_physiology::Operation {
        quality,
        patient: patient as u32,
        on_self: on_self != 0,
        light,
        on_table: on_table != 0,
        clean,
        pain,
        blood,
    };
    guarded(Part::Vitals, || Some(rhc_physiology::surgery(&operation, roll) as jint))
}

/// What a limb for a donor is worth, as the bits of a float: rhc_physiology::donor.
#[no_mangle]
#[allow(clippy::too_many_arguments)]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_donor(
    _: JNIEnv,
    _: JClass,
    age: jfloat,
    bone: jfloat,
    open: jfloat,
    ragged: jfloat,
    infection: jfloat,
    rot: jfloat,
    undead: jboolean,
) -> jint {
    let limb = rhc_physiology::Limb { age, bone, open, ragged, infection, rot, undead: undead != 0 };
    guarded(Part::Vitals, || Some(rhc_physiology::donor(&limb).to_bits() as jint))
}

/// How joining a limb ends: rhc_physiology::transplant. Returns the number of its outcome.
#[no_mangle]
#[allow(clippy::too_many_arguments)]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_transplant(
    _: JNIEnv,
    _: JClass,
    quality: jfloat,
    patient: jint,
    on_self: jboolean,
    light: jfloat,
    on_table: jboolean,
    clean: jfloat,
    pain: jfloat,
    blood: jfloat,
    donor: jfloat,
    sterile_limb: jboolean,
    sterile_tools: jboolean,
    makeshift: jboolean,
    own: jboolean,
    roll: jfloat,
) -> jint {
    let operation = rhc_physiology::Operation { quality, patient: patient as u32, on_self: on_self != 0, light, on_table: on_table != 0, clean, pain, blood };
    let limb = rhc_physiology::Donor { quality: donor, sterile_limb: sterile_limb != 0, sterile_tools: sterile_tools != 0, makeshift: makeshift != 0, own: own != 0 };
    guarded(Part::Vitals, || Some(rhc_physiology::transplant(&operation, &limb, roll) as jint))
}

/// The weakness of a new limb later on, as the bits of a float: rhc_physiology::weak.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_graftWeak(_: JNIEnv, _: JClass, weak: jfloat, resting: jboolean, fed: jboolean, seconds: jfloat) -> jint {
    guarded(Part::Vitals, || Some(rhc_physiology::weak(weak, resting != 0, fed != 0, seconds).to_bits() as jint))
}

/// How far a limb is rejected later on, as the bits of a float: rhc_physiology::reject.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_graftReject(_: JNIEnv, _: JClass, reject: jfloat, foreign: jboolean, medicine: jboolean, seconds: jfloat) -> jint {
    guarded(Part::Vitals, || Some(rhc_physiology::reject(reject, foreign != 0, medicine != 0, seconds).to_bits() as jint))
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
    guarded_studio(|| {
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
    drawing: jint,
) -> jint {
    let game = Game::read(f32::from(busy), drawing as f32);
    guarded_studio(|| {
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
    guarded_studio(|| {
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
    server: jboolean,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded_world(server != 0, |world| {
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
    server: jboolean,
    input: JByteBuffer,
    used: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded_world(server != 0, |world| {
        let input = floats(&env, &input, used.try_into().ok()?)?;
        let output = floats_mut(&env, &output, room.try_into().ok()?)?;
        world.tick(input, output)?.try_into().ok()
    })
}

/// Removes one ragdoll, or all of them for a negative id.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_ragdollRemove(_: JNIEnv, _: JClass, server: jboolean, id: jint) -> jint {
    guarded_world(server != 0, |world| {
        match u32::try_from(id) {
            Ok(id) => world.remove(id),
            Err(_) => world.clear(),
        }
        Some(0)
    })
}

/// Turns one ragdoll over.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_ragdollRoll(_: JNIEnv, _: JClass, server: jboolean, id: jint) -> jint {
    guarded_world(server != 0, |world| {
        world.roll(u32::try_from(id).ok()?);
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
    world(false).cuda = (wish, from.max(1) as usize);
}

/// Milliseconds one card needs for a tick of 1000 ragdolls. Takes a moment.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_graphicsSpeed(_: JNIEnv, _: JClass, card: jint) -> jfloat {
    let card = usize::try_from(card).ok().and_then(|i| rhc_gpu::known_cards().get(i));
    card.and_then(|c| catch_unwind(AssertUnwindSafe(|| world::speed(c))).ok()).unwrap_or(f32::NAN)
}

/// For each card: its state (0 unused, 1 opening, 2 ready, 3 failed), its part of the ragdolls from 0 to 1, the
/// milliseconds of its last work, bytes in use on it, the seconds it has worked in all, 1 if it last worked through
/// CUDA, degrees, and the share of time others keep it busy; then the pictures cards painted. The last two are looked up
/// for the next call. `drawing` is the card that draws the game, or -1. Returns the floats written.
#[no_mangle]
pub extern "system" fn Java_io_github_realhumancraft_NativeEngine_graphicsLoad(
    env: JNIEnv,
    _: JClass,
    drawing: jint,
    output: JByteBuffer,
    room: jint,
) -> jint {
    guarded(Part::Ragdolls, || {
        crew::later(move || rhc_gpu::known_cards().iter().enumerate().for_each(|(i, card)| card.check(i as jint == drawing)));
        let loads: Vec<[f32; 3]> = world(false).load().collect();
        let mut all = vec![];
        for (i, card) in rhc_gpu::known_cards().iter().enumerate() {
            let [share, millis, cuda] = loads.get(i).copied().unwrap_or_default();
            all.extend([
                f32::from(card.state()),
                share,
                millis,
                card.memory() as f32,
                card.worked().as_secs_f32(),
                cuda,
                card.heat(),
                card.busy(),
            ]);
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

fn doubles<'a>(env: &JNIEnv, buffer: &'a JByteBuffer, count: usize) -> Option<&'a [f64]> {
    // SAFETY: as above.
    checked(env, buffer, count).map(|p| unsafe { std::slice::from_raw_parts(p, count) })
}

#[allow(clippy::mut_from_ref)]
fn doubles_mut<'a>(env: &JNIEnv, buffer: &'a JByteBuffer, count: usize) -> Option<&'a mut [f64]> {
    // SAFETY: as above, and Java always passes separate buffers for input and output.
    checked(env, buffer, count).map(|p| unsafe { std::slice::from_raw_parts_mut(p, count) })
}

#[allow(clippy::mut_from_ref)]
fn floats_mut<'a>(env: &JNIEnv, buffer: &'a JByteBuffer, count: usize) -> Option<&'a mut [f32]> {
    // SAFETY: as above, and Java always passes separate buffers for input and output.
    checked(env, buffer, count).map(|p| unsafe { std::slice::from_raw_parts_mut(p, count) })
}
