package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Sends every living entity to the engine in one call per tick. One instance per side. */
final class BodyBatch {
    record Reading(float mass, float speed, float momentum) {}

    static final BodyBatch SERVER = new BodyBatch(), CLIENT = new BodyBatch();

    private final List<Entity> bodies = new ArrayList<>();
    private ByteBuffer in = Engine.buffer(256 * Engine.INPUT), out = Engine.buffer(256 * Engine.OUTPUT);
    private ByteBuffer next = Engine.buffer(256 * Engine.OUTPUT);
    private final List<Entity> done = new ArrayList<>();
    private double micros;

    void begin() {
        bodies.clear();
    }

    void add(Iterable<? extends Entity> entities) {
        for (Entity e : entities) if (e instanceof LivingEntity && e.isAlive()) bodies.add(e);
    }

    void run() {
        long start = System.nanoTime();
        int n = bodies.size();
        if (in.capacity() < n * Engine.INPUT * 4) {
            in = Engine.buffer(n * 2 * Engine.INPUT);
            next = Engine.buffer(n * 2 * Engine.OUTPUT);
            var grown = Engine.buffer(n * 2 * Engine.OUTPUT);
            grown.put(0, out, 0, out.capacity());
            out = grown;
        }
        for (int b = 0; b < n; b++) {
            Entity e = bodies.get(b);
            // Not getDeltaMovement: it holds gravity while standing and has lost friction while walking.
            // A server player moves between ticks, by packet, so only its known movement is right.
            var v = e instanceof ServerPlayer p ? p.getKnownMovement() : e.position().subtract(e.xo, e.yo, e.zo);
            int i = b * Engine.INPUT * 4;
            in.putFloat(i, e.getBbWidth()).putFloat(i + 4, e.getBbHeight());
            in.putFloat(i + 8, (float) v.x).putFloat(i + 12, (float) v.y).putFloat(i + 16, (float) v.z);
        }
        // On an error the last answers stay, with the bodies they belong to.
        if (Engine.step(in, next, n)) {
            var spare = out;
            out = next;
            next = spare;
            done.clear();
            done.addAll(bodies);
        }
        micros += ((System.nanoTime() - start) / 1000.0 - micros) * 0.05;
    }

    int count() {
        return bodies.size();
    }

    /** Smoothed cost of one tick's batch, including filling the buffer. */
    double micros() {
        return micros;
    }

    /** The latest result for {@code entity}, or null if it wasn't in the batch. */
    Reading read(Entity entity) {
        int b = done.indexOf(entity);
        if (b < 0) return null;
        int o = b * Engine.OUTPUT * 4;
        return new Reading(out.getFloat(o), out.getFloat(o + 4), out.getFloat(o + 8));
    }
}
