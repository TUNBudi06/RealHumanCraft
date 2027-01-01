package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Arms and legs in water and in the air, from native/motion/src/swim.rs: treading water in the deep, a front crawl
 * when swimming, wings spread on an elytra, and legs that hang and trail in creative flight. It blends in and out over a
 * few ticks, over whatever else the body was doing.
 */
final class SwimView {
    static final int NONE = 0, TREAD = 1, CRAWL = 2, GLIDE = 3, HOVER = 4, FLY = 5;
    private static final int IN = 6, OUT = 17;
    /** Ticks to change from one to another. */
    private static final float CHANGES = 6;
    private static final ThreadLocal<ByteBuffer> BUFFER = ThreadLocal.withInitial(() -> Engine.buffer(OUT));

    private static final class State {
        int mode, before;
        float changed = -100;
    }

    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();

    static int mode(LivingEntity body) {
        if (!body.isAlive() || body.isSleeping() || body.isPassenger() || body.onClimbable()) return NONE;
        if (body.isFallFlying()) return GLIDE;
        if (body.isInWater() && body.isVisuallySwimming()) return CRAWL;
        if (body.isInWater() && !body.onGround() && body.getFluidHeight(FluidTags.WATER) > body.getBbHeight() * 0.55) return TREAD;
        if (body instanceof Player p && p.getAbilities().flying && !p.onGround()) return Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) > 0.08 ? FLY : HOVER;
        return NONE;
    }

    static void pose(LivingEntity body, HumanoidModel<?> m, float partial) {
        if (!Engine.Part.MOTION.ready()) return;
        float now = body.tickCount + partial;
        int mode = mode(body);
        var state = STATES.computeIfAbsent(body, b -> new State());
        if (mode != state.mode) {
            state.before = state.mode;
            state.mode = mode;
            state.changed = now;
        }
        float u = Mth.clamp((now - state.changed) / CHANGES, 0, 1);
        u = u * u * (3 - 2 * u);
        if (u < 1 && state.before != NONE) put(body, m, state.before, now, state.mode == NONE ? 1 - u : 1);
        if (state.mode != NONE) put(body, m, state.mode, now, u);
    }

    private static void put(LivingEntity body, HumanoidModel<?> m, int mode, float now, float w) {
        if (w <= 0) return;
        var buffer = BUFFER.get();
        float tired = Mth.clamp(1 - Vitals.get(body, "vital.oxygen") * 2, 0, 1);
        buffer.asFloatBuffer().put(new float[] {mode, now, (float) Math.hypot(body.getX() - body.xo, body.getZ() - body.zo), (float) Math.toRadians(body.getXRot()),
                (body.getId() * 0.6180339f) % 1, tired}, 0, IN);
        int written = NativeEngine.motionSwim(buffer);
        if (written != OUT) {
            Engine.Part.MOTION.failed(written);
            return;
        }
        var o = new float[OUT];
        buffer.asFloatBuffer().get(o);
        var parts = new ModelPart[] {m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        for (int i = 0; i < 4; i++) {
            var part = parts[i];
            part.xRot = Mth.lerp(w, part.xRot, o[i * 4]);
            part.yRot = Mth.lerp(w, part.yRot, o[i * 4 + 1]);
            part.zRot = Mth.lerp(w, part.zRot, o[i * 4 + 2]);
            // Elbows bend one way and knees the other.
            float bend = i < 2 ? -o[i * 4 + 3] : o[i * 4 + 3];
            PartPoser.bend(part, Mth.lerp(w, PartPoser.bendOf(part), bend));
        }
        m.head.xRot += w * o[16];
    }

    private SwimView() {}
}
