package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import net.minecraft.network.chat.Component;

/**
 * The way into Rust. Nothing in Java stands in for it: the game does not start without the library, and a part that
 * fails is reset and asked again, while what it drives stays as it was.
 */
final class Engine {
    /** Floats per body; must match native/src/bodies.rs. */
    static final int INPUT = 5, OUTPUT = 3;

    /** What Rust does for the game, in the order of Part in native/ffi/src/panics.rs. Each fails by itself. */
    enum Part {
        BODIES, HITS, VITALS, SKIN, RAGDOLLS, CACHE, MOTION, BLOOD, BUDGET, GORE, MIND;

        private volatile long until = System.nanoTime();
        /** Seconds of the last rest, 0 before the first error. */
        private int pause;

        boolean ready() {
            return System.nanoTime() - until >= 0;
        }

        /** Resets the part and lets it rest: a second, twice as long each time it fails again soon after. */
        synchronized void failed(int result) {
            long now = System.nanoTime();
            boolean again = pause > 0 && now - until < QUIET * 1_000_000_000L;
            pause = again ? Math.min(MOST, pause * 2) : 1;
            until = now + pause * 1_000_000_000L;
            // Once for a run of errors, never for every tick.
            if (!again) {
                String story = result == PANICKED ? NativeEngine.lastPanic() : "";
                RealHumanCraft.LOG.error("Rust failed at {} ({}), it is reset and asked again. {}", this, result, story);
                TROUBLE.add(this);
                PerfLog.failed(name().toLowerCase(Locale.ROOT), this, "Rust returned " + result + "\n" + story, null);
            }
            reset();
        }

        /** What Java holds about a part's state in Rust; Rust clears its own after a panic (native/ffi). */
        private void reset() {
            switch (this) {
                case VITALS -> Vitals.forget();
                case MIND -> RustAi.forget();
                default -> {}
            }
        }

        void rest(int seconds) {
            until = System.nanoTime() + seconds * 1_000_000_000L;
        }

        Component title() {
            return Component.translatable("realhumancraft.part." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** The result that means Rust panicked. */
    static final int PANICKED = -2;
    /** The longest rest, and the seconds without an error after which the next one starts over. */
    private static final int MOST = 30, QUIET = 60;
    private static final Queue<Part> TROUBLE = new ConcurrentLinkedQueue<>();

    /** No answer for now: whoever asked leaves everything as it was and asks again later. */
    static final class Waits extends RuntimeException {
        Waits() {
            super(null, null, false, false);
        }
    }

    /** Loads the library, or stops the game: there is no running without it. */
    static void init(Path gameDir) {
        try {
            NativeEngine.load(gameDir);
        } catch (Exception | LinkageError e) {
            throw new IllegalStateException(unloadable(NativeEngine.PLATFORM, String.valueOf(e.getMessage())), e);
        }
        RealHumanCraft.LOG.info("Rust engine loaded for {}", NativeEngine.PLATFORM);
        Device.log();
    }

    /** In both languages at once: the game shows this before it has read any language file. */
    static String unloadable(String platform, String reason) {
        return "Real Human Craft can't load its engine for " + platform + " and does not run without it: " + reason
                + "\nReal Human Craft tidak bisa memuat mesinnya untuk " + platform + " dan tidak berjalan tanpanya: " + reason;
    }

    /** False when nothing was computed: {@code out} then holds nothing to use. */
    static boolean step(ByteBuffer in, ByteBuffer out, int count) {
        if (!Part.BODIES.ready()) return false;
        int result = NativeEngine.step(in, out, count);
        if (result == count) return true;
        Part.BODIES.failed(result);
        return false;
    }

    /**
     * A blow is asked again at once after a panic. 1 with the answer in {@code out}; 0 to keep the blow and ask later;
     * -1 when Rust will not take it, which asking again would not change.
     */
    static int hit(ByteBuffer in, int used, ByteBuffer out, int room) {
        if (!Part.HITS.ready()) return 0;
        int result = NativeEngine.bodyHit(in, used, out, room);
        if (result == PANICKED) {
            Part.HITS.failed(result);
            result = NativeEngine.bodyHit(in, used, out, room);
        }
        if (result == room) return 1;
        if (result == PANICKED) {
            Part.HITS.failed(result);
            return 0;
        }
        RealHumanCraft.LOG.warn("Rust refused a blow ({})", result);
        return -1;
    }

    static boolean live(ByteBuffer in, int used, ByteBuffer out, int room) {
        if (!Part.VITALS.ready()) return false;
        int result = NativeEngine.bodiesLive(in, used, out, room);
        if (result == room) return true;
        Part.VITALS.failed(result);
        return false;
    }

    /** Starts the same for bodies nobody is near. Returns a number to {@link #fetch} the result with, or 0 when it wasn't started. */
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

    /** An answer of 0 or more, asked for only while the part is well. */
    private static int answer(Part part, IntSupplier call) {
        if (!part.ready()) throw new Waits();
        int result = call.getAsInt();
        if (result >= 0) return result;
        part.failed(result);
        throw new Waits();
    }

    /** Share of a treatment that has arrived after a share {@code time} of its time. */
    static float workDone(int kind, float time) {
        return answer(Part.MOTION, () -> NativeEngine.workDone(kind, time)) / 1000f;
    }

    /** What a dose of general anaesthetic adds to the blood; see native/physiology/src/surgery.rs. */
    static float dose(float strength, float kilos, float blood) {
        return answer(Part.VITALS, () -> NativeEngine.anaestheticDose(strength, kilos, blood)) / 1000f;
    }

    /** How an operation ends. */
    static Surgery surgery(float quality, int patient, boolean self, float light, boolean table, float clean, float pain, float blood, float roll) {
        return Surgery.values()[answer(Part.VITALS, () -> NativeEngine.surgery(quality, patient, self, light, table, clean, pain, blood, roll))];
    }

    /** A float that Rust sends as its bits. */
    private static float value(IntSupplier call) {
        return Float.intBitsToFloat(answer(Part.VITALS, call));
    }

    /** What a limb for a donor is worth; see native/physiology/src/transplant.rs. */
    static float donor(float age, float bone, float open, float ragged, float infection, float rot, boolean undead) {
        return value(() -> NativeEngine.donor(age, bone, open, ragged, infection, rot, undead));
    }

    /** How joining a limb ends. */
    static Surgery transplant(float quality, int patient, boolean self, float light, boolean table, float clean, float pain, float blood,
            float donor, boolean sterileLimb, boolean sterileTools, boolean makeshift, boolean own, float roll) {
        return Surgery.values()[answer(Part.VITALS,
                () -> NativeEngine.transplant(quality, patient, self, light, table, clean, pain, blood, donor, sterileLimb, sterileTools, makeshift, own, roll))];
    }

    /** As it was while Rust can't be asked. */
    static float graftWeak(float weak, boolean resting, boolean fed, float seconds) {
        try {
            return value(() -> NativeEngine.graftWeak(weak, resting, fed, seconds));
        } catch (Waits w) {
            return weak;
        }
    }

    static float graftReject(float reject, boolean foreign, boolean medicine, float seconds) {
        try {
            return value(() -> NativeEngine.graftReject(reject, foreign, medicine, seconds));
        } catch (Waits w) {
            return reject;
        }
    }

    /** Tells players once about every part that failed; client and server both ask. */
    static void report(Consumer<Component> tell) {
        for (Part part; (part = TROUBLE.poll()) != null; ) tell.accept(Component.translatable("realhumancraft.trouble", part.title()));
    }

    static ByteBuffer buffer(int floats) {
        return ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder());
    }

    private Engine() {}
}
