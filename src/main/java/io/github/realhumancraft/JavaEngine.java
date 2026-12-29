package io.github.realhumancraft;

import java.nio.ByteBuffer;

/** Emergency copy of native/src/bodies.rs, used only when the Rust library is unavailable. */
final class JavaEngine {
    /** Floats per region in a body's state, and in front of the state after a blow. */
    private static final int CHANNELS = Anatomy.CHANNELS.size(), RESULT = Hitboxes.RESULT;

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
        int shells = Hitboxes.HEADER + regions * 13 + organs * 10, state = shells + regions * (in.getFloat(2 * 4) == 5 ? 12 : 5);
        // A quarter off for every six points; the real thing knows more about it.
        float letIn = 1 - Math.min(0.8f, in.getFloat((shells + hit * 5) * 4) * 0.04f), energy = in.getFloat(4) * letIn;
        for (int i = RESULT; i < room; i++) out.putFloat(i * 4, in.getFloat((state + i - RESULT) * 4));
        // The middle of the front, straight in, and not out again.
        for (int i = 0; i < RESULT; i++) out.putFloat(i * 4, new float[] {hit, 0, 0.5f, 0.5f, 1, 0, 0, -1, -1, 0, 0, 0, letIn, 0, in.getFloat(5 * 4) * 0.6f, 0}[i]);
        if (in.getFloat(0) == 7) {
            out.putFloat((RESULT + hit * CHANNELS + 8) * 4, 1).putFloat((RESULT + hit * CHANNELS + 6) * 4, 1).putFloat((RESULT + hit * CHANNELS + 15) * 4, 0.5f);
            return;
        }
        // Bruise, cut, hole, hole, cut, burn, bruise and bite for the kinds in Injuries.Kind; channel 4 is muscle, 6 bleeding.
        // Skeletons and golems have nothing but the hard part.
        float hard = in.getFloat((Hitboxes.HEADER + hit * 13 + 8) * 4);
        if (hard > 0 && in.getFloat((Hitboxes.HEADER + hit * 13 + 6) * 4) == 0) {
            int at = (RESULT + hit * CHANNELS + 5) * 4;
            out.putFloat(at, Math.min(1, out.getFloat(at) + energy * 0.4f / hard));
            return;
        }
        int skin = new int[] {0, 1, 2, 2, 1, 3, 0, 1, 9}[(int) in.getFloat(0)];
        for (int channel : skin == 1 || skin == 2 || skin == 9 ? new int[] {skin, 4, 6} : new int[] {skin, 4}) {
            float strength = in.getFloat((Hitboxes.HEADER + hit * 13 + (channel == 4 ? 7 : 6)) * 4);
            int at = (RESULT + hit * CHANNELS + channel) * 4;
            if (strength > 0) out.putFloat(at, Math.min(1, out.getFloat(at) + energy * 0.4f / strength));
        }
    }

    /**
     * Much simpler than native/src/vitals.rs, with the same buffers: blood runs out, wounds close and heal, needs grow.
     * Organs neither fail nor heal, and nothing festers or spreads.
     */
    static void live(ByteBuffer in, int used, ByteBuffer out) {
        for (int at = 0, to = 0; at < used; ) {
            int length = (int) in.getFloat(at * 4), regions = (int) in.getFloat((at + 14) * 4), organs = (int) in.getFloat((at + 15) * 4);
            float seconds = in.getFloat((at + 1) * 4);
            boolean undead = in.getFloat((at + 2) * 4) >= 2;
            int state = at + 20 + organs * 2 + regions * 2, size = at + length - state, v = regions * CHANNELS + organs * 2;
            float[] s = new float[size];
            for (int i = 0; i < size; i++) s[i] = in.getFloat((state + i) * 4);
            float loss = 0;
            for (int r = 0; r < regions && !undead; r++) {
                int bleed = r * CHANNELS + 6;
                loss += s[bleed] * (s[bleed + 2] > 0 ? 0.006f : 0.0012f);
                if (s[bleed] < 0.75f) s[bleed] = Math.max(0, s[bleed] - 0.008f * seconds);
                for (int c = 0; c < 6 && s[bleed] == 0; c++) s[r * CHANNELS + c] = Math.max(0, s[r * CHANNELS + c] - 0.002f * seconds);
            }
            // Someone holds their hand; as COMPANY_STEADIES in Rust.
            if (in.getFloat((at + 19) * 4) > 0) loss *= 0.85f;
            s[v] = Math.clamp(s[v] + (loss > 0 ? loss : -0.0006f) * seconds, 0, 1);
            s[v + 3] = Math.clamp(s[v + 3] - in.getFloat((at + 7) * 4) + in.getFloat((at + 8) * 4) - 0.003f * seconds, 0, 0.97f);
            for (int n = 0; n < 4; n++) s[v + 4 + n] = Math.clamp(s[v + 4 + n] + seconds / 3000 - in.getFloat((at + 10 + n) * 4), 0, 1);
            s[v + 9] = Math.max(s[v + 9] - seconds, s[v] >= 0.38f ? 3 : 0);
            // Anaesthetics: all in at once, asleep from half a dose, and gone in the same time as in Rust.
            s[v + 34] = Math.max(0, s[v + 34] + s[v + 35] - seconds / 420);
            s[v + 35] = 0;
            if (s[v + 34] >= 0.5f) s[v + 9] = Math.max(s[v + 9], 3);
            for (int r = 0; r < regions; r++) s[r * CHANNELS + 27] = Math.max(0, s[r * CHANNELS + 27] - seconds / 300);
            s[v + 11] = 70 * (1 + s[v]);
            s[v + 12] = 93 * (1 - s[v]);
            // Venom and bad food wear off.
            for (int n = 16; n < 19; n++) s[v + n] = Math.max(0, s[v + n] - 0.001f * seconds);
            float condition = Math.clamp(1 - Math.max(s[v] * 2, s[v + 3]), 0, 1);
            s[v + 13] = 1 - condition;
            for (int i = 0; i < size; i++) out.putFloat((to + i) * 4, s[i]);
            out.putFloat((to + size) * 4, condition).putFloat((to + size + 1) * 4, s[v] >= 0.5f ? 1 : 0).putFloat((to + size + 2) * 4, 0);
            at += length;
            to += size + 3;
        }
    }

    private JavaEngine() {}
}
