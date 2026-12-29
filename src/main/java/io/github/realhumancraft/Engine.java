package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;

/** Chooses between Rust and the Java fallback. */
final class Engine {
    /** Floats per body; must match native/src/bodies.rs. */
    static final int INPUT = 5, OUTPUT = 3;

    /**
     * What Rust does for the game, in the order of Part in native/ffi/src/panics.rs. Each fails by itself: it rests for
     * a while with its fallback, and the others go on.
     */
    enum Part {
        BODIES, HITS, VITALS, SKIN, RAGDOLLS, CACHE, MOTION, BLOOD, BUDGET, GORE, MIND;

        private volatile long until = System.nanoTime();

        boolean ready() {
            return useRust && System.nanoTime() - until >= 0;
        }

        void failed(int result) {
            rest(REST);
            RealHumanCraft.LOG.error("Rust failed at {} ({}), its fallback takes over for {} seconds. {}", this, result, REST, result == PANICKED ? NativeEngine.lastPanic() : "");
            TROUBLE.add(this);
            PerfLog.failed(name().toLowerCase(Locale.ROOT), this, "Rust returned " + result + (result == PANICKED ? "\n" + NativeEngine.lastPanic() : ""), null);
        }

        void rest(int seconds) {
            until = System.nanoTime() + seconds * 1_000_000_000L;
        }

        Component title() {
            return Component.translatable("realhumancraft.part." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Seconds a part rests after an error, and the result that means Rust panicked. */
    static final int REST = 30, PANICKED = -2;
    private static final Queue<Part> TROUBLE = new ConcurrentLinkedQueue<>();

    private static volatile boolean loaded;
    private static volatile boolean useRust;
    /** Why Rust is unavailable; empty while it works. */
    private static volatile String error = "";

    static void init(Path gameDir) {
        try {
            NativeEngine.load(gameDir);
            loaded = useRust = true;
            RealHumanCraft.LOG.info("Rust engine loaded for {}", NativeEngine.PLATFORM);
            Device.log();
        } catch (Exception | LinkageError e) {
            fail(String.valueOf(e.getMessage()));
        }
    }

    static void step(ByteBuffer in, ByteBuffer out, int count) {
        if (Part.BODIES.ready()) {
            try {
                int result = NativeEngine.step(in, out, count);
                if (result == count) return;
                Part.BODIES.failed(result);
            } catch (LinkageError e) {
                fail(String.valueOf(e.getMessage()));
            }
        }
        JavaEngine.step(in, out, count);
    }

    static void hit(ByteBuffer in, int used, ByteBuffer out, int room) {
        if (Part.HITS.ready()) {
            try {
                int result = NativeEngine.bodyHit(in, used, out, room);
                if (result == room) return;
                // One odd blow is no reason to give up on Rust.
                if (result == PANICKED) Part.HITS.failed(result);
                else RealHumanCraft.LOG.warn("Rust refused a blow ({})", result);
            } catch (LinkageError e) {
                fail(String.valueOf(e.getMessage()));
            }
        }
        JavaEngine.hit(in, out, room);
    }

    static void live(ByteBuffer in, int used, ByteBuffer out, int room) {
        if (Part.VITALS.ready()) {
            try {
                int result = NativeEngine.bodiesLive(in, used, out, room);
                if (result == room) return;
                Part.VITALS.failed(result);
            } catch (LinkageError e) {
                fail(String.valueOf(e.getMessage()));
            }
        }
        JavaEngine.live(in, used, out);
    }

    /** Starts the same for bodies nobody is near. Returns a number to {@link #fetch} the result with, or 0 when it has to be done at once. */
    static int later(ByteBuffer in, int used, int room) {
        if (!Part.VITALS.ready()) return 0;
        int result = NativeEngine.bodiesLater(in, used, room);
        if (result <= 0) Part.VITALS.failed(result);
        return Math.max(0, result);
    }

    /** Returns {@code room} once the result is in {@code out}, 0 while it isn't, or less when it never will be. */
    static int fetch(int number, ByteBuffer out, int room) {
        if (!Part.VITALS.ready()) return -1;
        int result = NativeEngine.bodiesTake(number, out, room);
        if (result < 0) Part.VITALS.failed(result);
        return result;
    }

    /** Share of a treatment that has arrived after a share {@code time} of its time; without Rust it follows the clock. */
    static float workDone(int kind, float time) {
        int result = Part.MOTION.ready() ? NativeEngine.workDone(kind, time) : -1;
        if (result >= 0) return result / 1000f;
        if (Part.MOTION.ready()) Part.MOTION.failed(result);
        return kind < 2 ? (float) Math.floor(time) : time;
    }

    /** What a dose of general anaesthetic adds to the blood; see native/physiology/src/surgery.rs. */
    static float dose(float strength, float kilos, float blood) {
        int result = Part.VITALS.ready() ? NativeEngine.anaestheticDose(strength, kilos, blood) : -1;
        if (result >= 0) return result / 1000f;
        if (Part.VITALS.ready()) Part.VITALS.failed(result);
        return strength;
    }

    /** How an operation ends; without Rust the hands alone decide. */
    static Surgery surgery(float quality, int patient, boolean self, float light, boolean table, float clean, float pain, float blood, float roll) {
        int result = Part.VITALS.ready() ? NativeEngine.surgery(quality, patient, self, light, table, clean, pain, blood, roll) : -1;
        if (result >= 0 && result < Surgery.values().length) return Surgery.values()[result];
        if (Part.VITALS.ready()) Part.VITALS.failed(result);
        return quality >= Actions.FAIR ? Surgery.FULL : Surgery.FLAW;
    }

    /** A float that Rust sends as its bits; below 0 it is an error, and {@code plain} has to do. */
    private static float value(int result, float plain) {
        if (result >= 0) return Float.intBitsToFloat(result);
        if (Part.VITALS.ready()) Part.VITALS.failed(result);
        return plain;
    }

    /** What a limb for a donor is worth; see native/physiology/src/transplant.rs. Without Rust only its age counts. */
    static float donor(float age, float bone, float open, float ragged, float infection, float rot, boolean undead) {
        float plain = Math.clamp((1200 - age) / 900, 0, 1);
        return Part.VITALS.ready() ? value(NativeEngine.donor(age, bone, open, ragged, infection, rot, undead), plain) : plain;
    }

    /** How joining a limb ends; without Rust the hands alone decide. */
    static Surgery transplant(float quality, int patient, boolean self, float light, boolean table, float clean, float pain, float blood,
            float donor, boolean sterileLimb, boolean sterileTools, boolean makeshift, boolean own, float roll) {
        int result = Part.VITALS.ready() ? NativeEngine.transplant(quality, patient, self, light, table, clean, pain, blood, donor, sterileLimb, sterileTools, makeshift, own, roll) : -1;
        if (result >= 0 && result < Surgery.values().length) return Surgery.values()[result];
        if (Part.VITALS.ready()) Part.VITALS.failed(result);
        return quality >= Actions.FAIR ? Surgery.FULL : Surgery.FLAW;
    }

    static float graftWeak(float weak, boolean resting, boolean fed, float seconds) {
        float plain = Math.max(0, weak - seconds / 2400);
        return Part.VITALS.ready() ? value(NativeEngine.graftWeak(weak, resting, fed, seconds), plain) : plain;
    }

    static float graftReject(float reject, boolean foreign, boolean medicine, float seconds) {
        float plain = Math.clamp(reject + (foreign && !medicine ? seconds / 2400 : -seconds / 600), 0, 1);
        return Part.VITALS.ready() ? value(NativeEngine.graftReject(reject, foreign, medicine, seconds), plain) : plain;
    }

    /** Tells players once about every part that failed; client and server both ask. */
    static void report(Consumer<Component> tell) {
        for (Part part; (part = TROUBLE.poll()) != null; ) tell.accept(Component.translatable("realhumancraft.trouble", part.title(), REST));
    }

    /** Returns false when Rust was asked for but isn't available. */
    static boolean select(boolean rust) {
        useRust = rust && loaded;
        return useRust == rust;
    }

    /** Whether Rust can wound bodies and let them live right now; the fallback in Java knows no death of organs. */
    static boolean bodies() {
        return useRust && System.nanoTime() >= Part.HITS.until && System.nanoTime() >= Part.VITALS.until;
    }

    static boolean isRust() {
        return useRust;
    }

    static String error() {
        return error;
    }

    static ByteBuffer buffer(int floats) {
        return ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder());
    }

    private static void fail(String reason) {
        loaded = useRust = false;
        error = reason;
        RealHumanCraft.LOG.error("Rust engine unavailable, using the Java fallback: {}", reason);
        PerfLog.warn("Rust engine unavailable, the Java fallback runs on the CPU: " + reason);
    }

    private Engine() {}
}
