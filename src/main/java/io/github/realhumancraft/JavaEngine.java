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

    private JavaEngine() {}
}
