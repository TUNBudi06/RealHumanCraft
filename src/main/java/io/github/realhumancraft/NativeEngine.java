package io.github.realhumancraft;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Locale;

/** Loads the Rust library that ships in the jar and calls into it. */
final class NativeEngine {
    static final String PLATFORM;
    private static final String FILE;

    static {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch");
        String cpu = arch.equals("aarch64") || arch.equals("arm64") ? "arm64"
                : arch.equals("amd64") || arch.equals("x86_64") ? "x64" : arch;
        if (os.contains("win")) {
            PLATFORM = "windows-" + cpu;
            FILE = "rhc_native.dll";
        } else if (os.contains("mac")) {
            PLATFORM = "macos-" + cpu;
            FILE = "librhc_native.dylib";
        } else {
            PLATFORM = "linux-" + cpu;
            FILE = "librhc_native.so";
        }
    }

    /** Extracts the library under {@code gameDir} and loads it. */
    static void load(Path gameDir) throws IOException {
        byte[] bytes;
        try (InputStream in = NativeEngine.class.getResourceAsStream("/natives/" + PLATFORM + "/" + FILE)) {
            if (in == null) throw new IOException("no library for " + PLATFORM + " in this jar");
            bytes = in.readAllBytes();
        }
        // The hash in the folder name keeps an update from overwriting a library another game has open.
        Path dir = gameDir.resolve("realhumancraft/natives/" + Integer.toHexString(Arrays.hashCode(bytes)));
        Path file = dir.resolve(FILE);
        if (!Files.exists(file) || !Arrays.equals(Files.readAllBytes(file), bytes)) {
            Files.createDirectories(dir);
            Path tmp = Files.createTempFile(dir, "rhc", ".tmp");
            Files.write(tmp, bytes);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
        System.load(file.toAbsolutePath().toString());
    }

    /** Returns {@code count}, or a negative error code. */
    static native int step(ByteBuffer input, ByteBuffer output, int count);

    /** One blow; the buffers are described at hit() in native/src/anatomy.rs. Returns the floats written. */
    static native int bodyHit(ByteBuffer input, int used, ByteBuffer output, int room);

    /** Where the box of every region is; see poses() in native/wounds/src/hit.rs. */
    static native int bodyPoses(ByteBuffer input, int used, ByteBuffer output, int room);

    /** Time passing for many bodies; the buffers are described at tick() in native/src/vitals.rs. Returns the floats written. */
    static native int bodiesLive(ByteBuffer input, int used, ByteBuffer output, int room);

    /** The same behind everything urgent. Returns a number above 0 to fetch the result with. */
    static native int bodiesLater(ByteBuffer input, int used, int room);

    /** Returns the floats written, or 0 while they are not ready. */
    static native int bodiesTake(int number, ByteBuffer output, int room);

    static native void bodiesForget();

    /** How much detail there is time for on one side; the numbers are described in native/pace/src/budget.rs. */
    static native int budgetTick(int side, ByteBuffer input, int used, ByteBuffer output, int room);

    static native void budgetReset(int side);

    /** Sets the number of worker threads; 0 leaves it to Rust. */
    static native void workers(int count);

    /** What this computer is made of; see {@link Device.Facts}. */
    static native int device(ByteBuffer output, int room);

    static native String vectors();

    /** Microseconds per system, with the widest vector instructions and without. Takes about a second. */
    static native int deviceBench(ByteBuffer output, int room);

    /** Notes the wounds of one player for painting; described at plan() in native/wounds/src/skin.rs. */
    static native int skinAdd(int id, ByteBuffer input, int used);

    /** Paints what was noted, away from this thread. */
    static native int skinTick(int mode, int percent, boolean busy, int drawing);

    /** Returns the pixels written, 0 while the picture is not ready. */
    static native int skinTake(int id, ByteBuffer output, int room);

    // Ragdolls; the buffers are described at the functions of the same purpose in native/src/world.rs.
    static native int ragdollAdd(boolean server, ByteBuffer input, int used, ByteBuffer output, int room);

    static native int ragdollTick(boolean server, ByteBuffer input, int used, ByteBuffer output, int room);

    static native int ragdollRemove(boolean server, int id);

    /** Turns one ragdoll over. */
    static native int ragdollRoll(boolean server, int id);

    static native String graphicsCards();

    /** Most bytes on a card with its own memory. */
    static native void graphicsLimit(long bytes, int cuda, int from);

    /** Milliseconds one card needs for a tick of 1000 ragdolls, or a negative code. Takes a moment. */
    static native float graphicsSpeed(int card);

    /** Eight floats for each card and one for all; described at graphicsLoad() in native/ffi/src/lib.rs. {@code drawing} is the card that draws the game, or -1. */
    static native int graphicsLoad(int drawing, ByteBuffer output, int room);

    static native int ragdollBench(ByteBuffer output, int room);

    // Compiled data files; see native/cache.
    static native int cacheWrite(String path, ByteBuffer pages, int used);

    static native int cacheOpen(int shelf, String path);

    static native String cacheNames(int shelf);

    /** Returns the length of the page; nothing is copied when that is more than {@code room}. */
    static native int cacheRead(int shelf, String name, ByteBuffer output, int room);

    /** Moves everyone in view one tick ahead; see Motion.describe and native/motion for the numbers. */
    static native int motionTick(ByteBuffer input, int used, ByteBuffer output, int room);

    /** Whether someone loses their hold on a ladder or their footing on stairs, in place: see native/motion/src/slip.rs. */
    static native int bodySlip(ByteBuffer buffer);

    /** How far one pull tears a part off someone held, in place: see native/wounds/src/tear.rs. */
    static native int bodyTear(ByteBuffer buffer);

    /** Drops and stains of blood, one tick ahead; the numbers are described in native/blood/src/lib.rs. Returns the floats written. */
    static native int bloodTick(ByteBuffer input, int used, ByteBuffer output, int room);

    static native void bloodClear();

    /** Smooths the pose in the buffer for the picture at {@code time} in seconds. Returns 1, or 0 when Rust doesn't know this body. */
    static native int motionPose(int id, int key, double time, ByteBuffer pose);

    /** How a body gets about with what it has left, in place; see Gait.java and native/motion/src/gait.rs. */
    static native int bodyGait(ByteBuffer buffer);

    /** Hands and tool of someone who treats a wound, in place; see Works.java and native/motion/src/work.rs. */
    static native int motionWork(ByteBuffer buffer);

    /** A blow or a stance, in place: see Fighting. */
    static native int motionStrike(ByteBuffer buffer);

    /** Arms and legs in water and in flight: see native/motion/src/swim.rs. Returns the floats written. */
    static native int motionSwim(ByteBuffer buffer);

    /** A hand at work on a block: see native/motion/src/tool.rs. Returns the floats written. */
    static native int motionTool(ByteBuffer buffer);

    /** A bow drawn or a shield raised: see native/motion/src/tool.rs. Returns the floats written. */
    static native int motionAim(ByteBuffer buffer);

    static native int motionPick(ByteBuffer buffer);

    /** Whether a blade stays in what it met; see Wedged.java. */
    static native int motionStick(ByteBuffer buffer);

    /** Turns an arm so that its hand is at x, y, z from the shoulder, side 1 for the right one: becomes x, y, z, elbow. */
    static native int armReach(ByteBuffer buffer);

    /** The pose on a ledge or a seat: kind, ticks, clock, weak, depth, moving become the twelve numbers of perch.rs. */
    static native int motionPerch(ByteBuffer buffer);

    /** The end of a severed limb; see native/gore/src/lib.rs. Returns the floats written. */
    static native int mindThink(ByteBuffer input, int used, ByteBuffer output, int room);

    static native int mindMelee(ByteBuffer input, int used, ByteBuffer output, int room);

    /** Zombies after someone unseen: see native/mind/src/pursue.rs for the rows. Returns the floats written. */
    static native int mindPursue(ByteBuffer input, int used, ByteBuffer output, int room);

    /** One iron golem: see native/mind/src/guard.rs. Returns the floats written. */
    static native int mindGuard(ByteBuffer input, int used, ByteBuffer output, int room);

    /** Guards of a village: see native/mind/src/patrol.rs. Writes guards, vigour and odds into output (3 floats). */
    static native int mindPatrolPlan(int adults, int golems, float raid, float target, float most, ByteBuffer output);

    /** One village guard on its round: see native/mind/src/patrol.rs. Returns the floats written. */
    static native int mindWatch(ByteBuffer input, int used, ByteBuffer output, int room);

    static native int mindSite(ByteBuffer input, int used, ByteBuffer output, int room);

    static native int mindHouse(ByteBuffer input, int used, ByteBuffer output, int room);

    static native int mindFolk(ByteBuffer input, int used, ByteBuffer output, int room);

    static native int mindNeeds(ByteBuffer input, int used, ByteBuffer output, int room);

    static native int mindChoose(ByteBuffer input, int used, ByteBuffer output, int room);

    /** Zombies over someone who is down: see native/mind/src/feast.rs. Returns the floats written. */
    static native int mindFeast(ByteBuffer input, int used, ByteBuffer output, int room);

    static native int mindStep(ByteBuffer floors, int side, int start, int goal, float x, float z);

    static native int mindHorde(float blood, float noises, float dead, boolean rare, float roll);

    static native int mindMood(float health, float bleeding, boolean hunter);

    static native int goreEnd(ByteBuffer input, ByteBuffer output, int room);

    static native int goreWound(ByteBuffer input, ByteBuffer output, int room);

    /** Share of a treatment that has arrived after a share of its time, in thousandths. */
    static native int workDone(int kind, float time);

    /** In thousandths. */
    static native int anaestheticDose(float strength, float kilos, float blood);

    static native int donor(float age, float bone, float open, float ragged, float infection, float rot, boolean undead);

    static native int transplant(float quality, int patient, boolean self, float light, boolean table, float clean, float pain, float blood,
            float donor, boolean sterileLimb, boolean sterileTools, boolean makeshift, boolean own, float roll);

    static native int graftWeak(float weak, boolean resting, boolean fed, float seconds);

    static native int graftReject(float reject, boolean foreign, boolean medicine, float seconds);

    static native int surgery(float quality, int patient, boolean self, float light, boolean table, float clean, float pain, float blood, float roll);

    /** Bytes: 0 held by Rust now, 1 the most ever, 2 compiled data on disk. */
    static native long memory(int what);

    /** Makes the next call into one part panic, by its place in Engine.Part. */
    static native void panicNext(int part);

    /** The latest panic, with its stack. */
    static native String lastPanic();

    static native int aiTick(java.nio.ByteBuffer in, int used, java.nio.ByteBuffer out, int room);

    static native int aiTactics(java.nio.ByteBuffer in, int used, java.nio.ByteBuffer out, int room);

    static native int aiSea(java.nio.ByteBuffer in, int used, java.nio.ByteBuffer out, int room);

    static native int aiLand(java.nio.ByteBuffer in, int used, java.nio.ByteBuffer out, int room);

    static native int aiBoss(java.nio.ByteBuffer in, int used, java.nio.ByteBuffer out, int room);

    static native int aiSection(int level, int x, int y, int z, java.nio.ByteBuffer blocks);

    static native int aiBlock(int level, int x, int y, int z, int blockClass);

    static native int aiForget(int level, int x, int y, int z);

    static native int aiPath(int id, java.nio.ByteBuffer out, int room);

    private NativeEngine() {}
}
