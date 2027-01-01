package io.github.realhumancraft;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/** Questions to boss.rs, and the dragon's way round its nodes, which is all of the dragon that is Rust's. */
public final class RustAiBoss {
    /** Must match native/mind/src/boss.rs. */
    static final int TARGET = 0, RANGED = 1, HEAD = 2, FLIGHT = 3, ROUTE = 4;

    /** Server thread only. */
    private static final java.nio.ByteBuffer IN = Engine.buffer(128 * 8), OUT = Engine.buffer(32 * 8);
    private static final java.util.Set<EnderDragon> LOGGED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** For the tests: so many of the next routes fail. */
    static int failing;

    static double[] ask(int question, double... numbers) {
        if (!Engine.Part.MIND.ready()) throw new Engine.Waits();
        var in = IN.asDoubleBuffer();
        in.put(question).put(numbers);
        int written = NativeEngine.aiBoss(IN, 1 + numbers.length, OUT, 32);
        if (written <= 0) {
            if (written == Engine.PANICKED) Engine.Part.MIND.failed(written);
            throw new IllegalStateException("boss question " + question + " gave " + written);
        }
        var o = new double[written];
        OUT.asDoubleBuffer().get(o);
        return o;
    }

    /** Whether the dragon's ways are Rust's; it has no goals, so no brain either. */
    public static boolean routes(EnderDragon dragon) {
        return !dragon.level().isClientSide && ServerConfig.RUST_AI.get() && ServerConfig.ZOMBIE_AI.get()
                && !ServerConfig.RUST_AI_VANILLA.get().contains(RustAi.id(dragon.getType()));
    }

    /**
     * EnderDragon.findPath. Should Rust fail, there is no way this time, which its phases take as the game's own null,
     * and Rust is asked again at the next one.
     */
    public static Path route(EnderDragon dragon, Node[] nodes, int[] neighbours, int first, int start, int finish, Node then) {
        var q = new double[3 + 24 * 4];
        q[0] = start;
        q[1] = finish;
        q[2] = first;
        for (int i = 0; i < 24; i++) {
            q[3 + i * 3] = nodes[i].x;
            q[4 + i * 3] = nodes[i].y;
            q[5 + i * 3] = nodes[i].z;
            q[3 + 72 + i] = neighbours[i];
        }
        double[] o;
        try {
            if (failing > 0) {
                failing--;
                throw new IllegalStateException("made to fail by a test");
            }
            o = ask(ROUTE, q);
        } catch (RuntimeException e) {
            if (!(e instanceof Engine.Waits) && LOGGED.add(dragon)) RealHumanCraft.LOG.warn("Rust AI failed for the ender dragon, it is asked again: {}", e.toString());
            return null;
        }
        if (o[0] == 0) return null;
        var way = new ArrayList<Node>();
        for (int i = 1; i < o.length; i++) way.add(nodes[(int) o[i]]);
        if (then != null) {
            then.cameFrom = way.get(way.size() - 1);
            way.add(then);
        }
        var last = way.get(way.size() - 1);
        return new Path(way, new BlockPos(last.x, last.y, last.z), true);
    }
}
