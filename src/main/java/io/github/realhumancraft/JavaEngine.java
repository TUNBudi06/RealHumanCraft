package io.github.realhumancraft;

import java.nio.ByteBuffer;

/** Emergency copy of native/src/bodies.rs, used only when the Rust library is unavailable. */
final class JavaEngine {
    static void step(ByteBuffer in, ByteBuffer out, int count) {
        for (int b = 0; b < count; b++) {
            int i = b * Engine.INPUT * 4;
            float w = in.getFloat(i), h = in.getFloat(i + 4);
            float x = in.getFloat(i + 8), y = in.getFloat(i + 12), z = in.getFloat(i + 16);
            float mass = w * w * h * 108f;
            float speed = (float) Math.sqrt(x * x + y * y + z * z) * 20f;
            int o = b * Engine.OUTPUT * 4;
            out.putFloat(o, mass).putFloat(o + 4, speed).putFloat(o + 8, mass * speed);
        }
    }

    /** Much simpler than native/src/anatomy.rs: wounds the skin and muscle of one part, never bones or organs. */
    static void hit(ByteBuffer in, ByteBuffer out, int room) {
        int regions = (int) in.getFloat(14 * 4), organs = (int) in.getFloat(15 * 4), aimed = (int) in.getFloat(7 * 4);
        int hit = aimed >= 0 ? aimed : Math.min(regions - 1, (int) (in.getFloat(6 * 4) * regions));
        int state = 16 + (regions + organs) * 10;
        for (int i = 2; i < room; i++) out.putFloat(i * 4, in.getFloat((state + i - 2) * 4));
        out.putFloat(0, hit).putFloat(4, 0);
        // Bruise, cut, hole, hole, cut, burn, bruise for the kinds in Injuries.Kind; channel 4 is muscle.
        int skin = new int[] {0, 1, 2, 2, 1, 3, 0}[(int) in.getFloat(0)];
        for (int channel : new int[] {skin, 4}) {
            float strength = in.getFloat((16 + hit * 10 + (channel == 4 ? 7 : 6)) * 4);
            int at = (2 + hit * 6 + channel) * 4;
            if (strength > 0) out.putFloat(at, Math.min(1, out.getFloat(at) + in.getFloat(4) * 0.4f / strength));
        }
    }

    private JavaEngine() {}
}
