package io.github.realhumancraft;

import java.util.Random;
import net.minecraft.util.Mth;

/**
 * How the movement of a reaction is turned to the blow behind it. The files are all made for a push from the front;
 * {@code back} and {@code left} say where this one throws the body, each -1 to 1.
 */
record Push(float back, float left, float strength, float flip) {
    static final Push NONE = new Push(1, 0, 1, 1);
    /** The strongest that two hits on top of each other may become, and what is always left of the second. */
    static final float BOTH = 1.7f, LEAST = 0.3f;

    /** Which way a push along (dx, dz) throws a body facing {@code yaw}: 0 is backwards, half a turn forwards. */
    static float from(double dx, double dz, float yaw) {
        if (dx * dx + dz * dz < 1e-8) return 0;
        double turn = Math.toRadians(yaw), sin = Math.sin(turn), cos = Math.cos(turn);
        return (float) Math.atan2(dx * cos + dz * sin, dx * sin - dz * cos);
    }

    /** A scratch only makes one flinch, a heavy blow folds. */
    static float strength(float damage, float maxHealth) {
        return Mth.clamp(0.35f + damage * 20 / maxHealth * 0.125f, 0.35f, 1.35f);
    }

    /** The same seed gives everyone who watches the same small differences. */
    static Push of(float from, float strength, int seed) {
        var random = new Random(seed * 0x9E3779B97F4A7C15L);
        float flip = random.nextBoolean() ? 1 : -1;
        return new Push(Mth.cos(from), Mth.sin(from), strength * (0.9f + 0.2f * random.nextFloat()), flip);
    }

    /** A second hit adds to what is left of the first, within limits. */
    Push after(float first) {
        return new Push(back, left, Math.min(strength, Math.max(LEAST, BOTH - first)), flip);
    }

    /** One angle triple of the head (0), the trunk (1), an arm (2) or a leg (3), in place. */
    void turn(int part, float[] r) {
        float x = r[0];
        if (part == 2) {
            // Thrown forward, the hands don't come to the chest as far.
            r[0] *= back < 0 ? 1 + 0.6f * back : 1;
        } else {
            r[0] = x * back;
            // The game rolls the whole body the other way around z than one part of it.
            r[2] = r[2] * (part == 0 ? flip : 1) + (part == 1 ? x : -x) * left;
            if (part < 2) r[1] *= flip;
        }
        for (int i = 0; i < 3; i++) r[i] *= strength;
    }

    /** Where the trunk is moved, in place. */
    void shift(float[] p) {
        p[0] += p[2] * left;
        p[2] *= back;
        for (int i = 0; i < 3; i++) p[i] *= strength;
    }
}
