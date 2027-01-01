package io.github.realhumancraft;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.nio.ByteBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The ragdolls of one side in Rust (native/ragdoll): the client's are for the eyes, the server's decide where bodies are. */
final class RagdollWorld {
    static final RagdollWorld CLIENT = new RagdollWorld(false), SERVER = new RagdollWorld(true);
    /** Floats in front of all ragdolls in an answer, and in front of the places of each; must match world.rs. */
    static final int HEAD = 3, REPORT = 11;
    /** Blocks handed over per ragdoll and tick at most; a dragon needs a few thousand. */
    private static final int MAX_BOXES = 6000;
    /** No water anywhere near. */
    static final float DRY = -1e9f;

    final boolean server;
    private ByteBuffer in = Engine.buffer(4096), out = Engine.buffer(4096);
    private float[] spare = {};

    private RagdollWorld(boolean server) {
        this.server = server;
    }

    /** Sends one new ragdoll. Returns its id followed by what Rust wrote, or null. */
    float[] add(FloatArrayList input, int room) {
        send(input, room);
        int id = NativeEngine.ragdollAdd(server, in, input.size(), out, room);
        if (id < 0) {
            // One strange model is no reason to stop all the others.
            if (id == Engine.PANICKED) failed(id);
            else RealHumanCraft.LOG.warn("Rust refused a ragdoll ({})", id);
            return null;
        }
        float[] result = new float[room + 1];
        result[0] = id;
        out.asFloatBuffer().get(result, 1, room);
        return result;
    }

    /** Rust clears the whole world after a panic; its side makes its bodies again. */
    private void failed(int result) {
        Engine.Part.RAGDOLLS.failed(result);
        if (server) Fallen.lost();
        else Ragdolls.lost();
    }

    /** One tick for all of them; null when Rust gave up. The array is used again next time. */
    float[] tick(FloatArrayList input, int room) {
        send(input, room);
        int written = NativeEngine.ragdollTick(server, in, input.size(), out, room);
        if (written < 0) {
            failed(written);
            return null;
        }
        if (spare.length < written) spare = new float[written * 2];
        out.asFloatBuffer().get(spare, 0, written);
        return spare;
    }

    void roll(int id) {
        NativeEngine.ragdollRoll(server, id);
    }

    void remove(int id) {
        NativeEngine.ragdollRemove(server, id);
    }

    private void send(FloatArrayList input, int room) {
        if (in.capacity() < input.size() * 4) in = Engine.buffer(input.size() * 2);
        if (out.capacity() < room * 4) out = Engine.buffer(room * 2);
        in.asFloatBuffer().put(input.elements(), 0, input.size());
    }

    // --- The world around a ragdoll -----------------------------------------

    /** Writes the blocks in {@code reach}, seen from {@code origin}, and returns how many. */
    static int addBoxes(Level level, AABB reach, Vec3 origin, FloatArrayList input) {
        int count = 0;
        for (var shape : level.getBlockCollisions(null, reach)) {
            if (shape.isEmpty()) continue;
            float rough = rough(level, shape.bounds());
            for (AABB b : shape.move(-origin.x, -origin.y, -origin.z).toAabbs()) {
                if (++count > MAX_BOXES) return MAX_BOXES;
                input.addAll(FloatArrayList.of((float) b.minX, (float) b.minY, (float) b.minZ, (float) b.maxX, (float) b.maxY, (float) b.maxZ, rough));
            }
        }
        return count;
    }

    /** Ice lets a body slide, mud and honey hold it; 0.6 for most blocks, as in Minecraft. */
    private static float rough(Level level, AABB block) {
        var state = level.getBlockState(BlockPos.containing(block.getCenter()));
        float slippery = state.getFriction(level, BlockPos.containing(block.getCenter()), null);
        return state.getBlock().getSpeedFactor() < 0.9f ? 1.3f : Mth.clamp(0.6f + (0.6f - slippery) * 1.5f, 0.03f, 1.3f);
    }

    /** Height of the water or lava surface above {@code at}, seen from {@code origin}. */
    static float surface(Level level, Vec3 at, Vec3 origin) {
        var pos = BlockPos.containing(at).mutable();
        float top = DRY;
        for (int i = 0; i < 16; i++, pos.move(0, 1, 0)) {
            var fluid = level.getFluidState(pos);
            if (fluid.isEmpty()) break;
            top = (float) (pos.getY() + fluid.getHeight(level, pos) - origin.y);
        }
        return top;
    }

    /** Where flowing water carries a body, in blocks per second. */
    static Vec3 flow(Level level, Vec3 at) {
        var pos = BlockPos.containing(at);
        var fluid = level.getFluidState(pos);
        return fluid.isEmpty() ? Vec3.ZERO : fluid.getFlow(level, pos).multiply(1, 0, 1).scale(1.6);
    }
}
