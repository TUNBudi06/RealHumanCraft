package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * Every system of this mod by its name: what it costs, what it may cost, and how much detail there is time for. Rust
 * decides the detail once a second (native/pace). A new system gets a line in here, and the panel shows it.
 */
enum Cost {
    WEIGHT(Side.SERVER, 200), FALLEN(Side.SERVER, 1000), VITALS(Side.SERVER, 800), ACTIONS(Side.SERVER, 100), WATCHES(Side.SERVER, 100), NETWORK(Side.SERVER, 400),
    SEEN(Side.CLIENT, 200), RAGDOLLS(Side.CLIENT, 1500, true), MOTION(Side.CLIENT, 500), BLOOD(Side.CLIENT, 1000), SKIN(Side.CLIENT, 300, true), HINTS(Side.CLIENT, 100),
    // These draw, so they count per picture.
    POSES(Side.CLIENT, 1000), GORE(Side.CLIENT, 500), DRAW_BLOOD(Side.CLIENT, 1000), DRAW_RAGDOLLS(Side.CLIENT, 4000),
    MIND(Side.SERVER, 300), FIGHTING(Side.SERVER, 300);

    /** Both have their own clock; in a world of your own they run in one program. */
    enum Side {
        CLIENT, SERVER;

        /** 0 is every detail, 3 the least. */
        volatile int level;
        /** Pictures drawn since the last look. */
        int pictures;
        private int ticks;
        private long last = System.nanoTime() + SETTLING;
        private List<Cost> costs;
        private final ByteBuffer in = Engine.buffer(64), out = Engine.buffer(32);

        private List<Cost> costs() {
            if (costs == null) costs = Arrays.stream(Cost.values()).filter(c -> c.side == this).toList();
            return costs;
        }

        /** Everything back to full detail, and some seconds in which nothing counts: a new world always begins slowly. */
        void reset() {
            level = 0;
            last = System.nanoTime() + SETTLING;
            pictures = ticks = 0;
            for (var c : costs()) {
                c.level = 0;
                c.spent = 0;
                c.micros = 0;
            }
            NativeEngine.budgetReset(ordinal());
        }

        /**
         * Call at the end of every tick.
         *
         * @param wish pictures per second the player wants, or 0 on a server
         * @param limiter pictures per second something holds them at, or 0
         * @param work milliseconds one picture or tick takes, and the most it may take for a tick
         * @param floor the lowest level allowed right now
         */
        void tick(double wish, double limiter, double work, double most, int floor) {
            ticks++;
            double seconds = (System.nanoTime() - last) / 1e9;
            if (seconds < 1) return;
            last = System.nanoTime();
            look(seconds, wish, limiter, work, most, floor);
        }

        void look(double seconds, double wish, double limiter, double work, double most, int floor) {
            in.asFloatBuffer().put(new float[] {(float) seconds, (float) (pictures / seconds), (float) wish, (float) limiter, (float) work, (float) most, floor});
            int at = HEAD;
            for (var c : costs()) {
                c.micros = c.spent / 1000.0 / Math.max(1, c.name().startsWith("DRAW") || c == POSES ? pictures : ticks);
                c.spent = 0;
                in.putFloat(at++ * 4, (float) c.micros).putFloat(at++ * 4, c.most);
            }
            pictures = ticks = 0;
            int room = 1 + costs().size();
            int written = 0;
            if (DeviceConfig.ADAPTIVE.get()) {
                // Without an answer the detail stays as it is.
                if (!Engine.Part.BUDGET.ready()) return;
                written = NativeEngine.budgetTick(ordinal(), in, at, out, room);
                if (written < 0) {
                    Engine.Part.BUDGET.failed(written);
                    return;
                }
            }
            level = written == room ? (int) out.getFloat(0) : floor;
            for (int i = 0; i < room - 1; i++) {
                var c = costs().get(i);
                int now = written == room ? (int) out.getFloat(4 + i * 4) : floor;
                if (now > c.level && c.micros > c.most) RealHumanCraft.LOG.info("{} takes {} us of its {} us", c, (int) c.micros, c.most);
                c.level = now;
            }
        }
    }

    /** Numbers in front of the costs; must match HEAD in native/pace/src/budget.rs. */
    private static final int HEAD = 7;
    private static final long SETTLING = 10_000_000_000L;

    final Side side;
    /** Microseconds it may take of each tick or picture. */
    final int most;
    long spent;
    /** Never start again, for the performance log; each has one writer, its side's thread. */
    volatile long total, calls, worst;
    /** How many things it worked on last, or 0 where that says nothing. */
    volatile int batch;
    /** Whether it can run on a graphics card too; all others only run on the processor. */
    final boolean gpu;
    /** Its forced card is gone and the processor was not allowed to take over. */
    volatile boolean stopped;
    /** What it took on average in the last second. */
    volatile double micros;
    volatile int level;

    Cost(Side side, int most) {
        this(side, most, false);
    }

    Cost(Side side, int most, boolean gpu) {
        this.gpu = gpu;
        this.side = side;
        this.most = most;
    }

    /** These follow from the rules of the game, so they have no detail to lose. */
    private static final java.util.Set<Cost> FIXED = java.util.EnumSet.of(WEIGHT, ACTIONS, WATCHES, SEEN, HINTS);

    /** Counts the time since {@code start}, a System.nanoTime(). */
    void since(long start) {
        long took = System.nanoTime() - start;
        spent += took;
        total += took;
        calls++;
        if (took > worst) worst = took;
    }

    /** The value for the level of detail there is time for now, from the most to the least. */
    int pick(int... values) {
        return values[Math.min(level, values.length - 1)];
    }

    Component title() {
        return Component.translatable("realhumancraft.cost." + name().toLowerCase(Locale.ROOT));
    }

    static Component detail(int level) {
        return Component.translatable("realhumancraft.detail." + level);
    }

    Component line() {
        var line = Component.translatable("realhumancraft.cost", title(), BodySimCommand.num(micros / 1000), BodySimCommand.num(most / 1000.0), FIXED.contains(this) ? Component.translatable("realhumancraft.detail.fixed") : detail(level));
        return micros > most ? line.withColor(0xFF6060) : line;
    }
}
