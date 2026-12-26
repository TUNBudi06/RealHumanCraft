package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;

/** Chooses between Rust and the Java fallback. */
final class Engine {
    /** Floats per body; must match native/src/bodies.rs. */
    static final int INPUT = 5, OUTPUT = 3;

    private static volatile boolean loaded;
    private static volatile boolean useRust;
    /** Why Rust is unavailable; empty while it works. */
    private static volatile String error = "";

    static void init(Path gameDir) {
        try {
            NativeEngine.load(gameDir);
            loaded = useRust = true;
            RealHumanCraft.LOG.info("Rust engine loaded for {}", NativeEngine.PLATFORM);
        } catch (Exception | LinkageError e) {
            fail(String.valueOf(e.getMessage()));
        }
    }

    static void step(ByteBuffer in, ByteBuffer out, int count) {
        if (useRust) {
            try {
                int result = NativeEngine.step(in, out, count);
                if (result == count) return;
                fail("Rust error " + result);
            } catch (LinkageError e) {
                fail(String.valueOf(e.getMessage()));
            }
        }
        JavaEngine.step(in, out, count);
    }

    static void hit(ByteBuffer in, int used, ByteBuffer out, int room) {
        if (useRust) {
            try {
                int result = NativeEngine.bodyHit(in, used, out, room);
                if (result == room) return;
                // One odd blow is no reason to give up on Rust.
                RealHumanCraft.LOG.warn("Rust refused a blow ({})", result);
            } catch (LinkageError e) {
                fail(String.valueOf(e.getMessage()));
            }
        }
        JavaEngine.hit(in, out, room);
    }

    static void live(ByteBuffer in, int used, ByteBuffer out, int room) {
        if (useRust) {
            try {
                int result = NativeEngine.bodiesLive(in, used, out, room);
                if (result == room) return;
                fail("Rust error " + result);
            } catch (LinkageError e) {
                fail(String.valueOf(e.getMessage()));
            }
        }
        JavaEngine.live(in, used, out);
    }

    /** Returns false when Rust was asked for but isn't available. */
    static boolean select(boolean rust) {
        useRust = rust && loaded;
        return useRust == rust;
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
    }

    private Engine() {}
}
