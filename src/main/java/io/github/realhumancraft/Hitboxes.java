package io.github.realhumancraft;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;

/** A box for every region of a body, where it is right now. This tells Rust how the body stands; Rust does the rest. */
final class Hitboxes {
    /** Must match hit.rs. */
    static final int HEADER = 22, RESULT = 16;
    /** Postures in native/wounds/src/stance.rs. */
    private static final int UPRIGHT = 0, PRONE = 1, SUPINE = 2, CROUCHED = 3, SEATED = 4, LIMP = 5;

    /** Everything about a blow but the state of the body, as hit() in native/wounds/src/hit.rs reads it. */
    static FloatArrayList describe(LivingEntity body, Anatomy anatomy, Injuries.Blow blow, float seed, boolean armor) {
        // As it stands, however small Minecraft makes it now: the poses are Rust's.
        var size = body.getDimensions(Pose.STANDING);
        float[] limp = Fallen.of(body) instanceof Fallen f ? f.poses(anatomy) : null;
        int posture = limp != null ? LIMP : posture(body);
        Vec3 from = blow.origin() == null ? new Vec3(Double.NaN, 0, 0) : blow.origin().subtract(body.position()), way = blow.direction() == null ? Vec3.ZERO : blow.direction();
        float pace = Math.min(1, body.walkAnimation.speed()), walked = body.walkAnimation.position();
        // A server never sees the legs of a player move, only how fast they go.
        if (body instanceof ServerPlayer && BodyBatch.SERVER.read(body) instanceof BodyBatch.Reading b) {
            pace = Math.min(1, b.speed() / 5);
            walked = body.tickCount * pace;
        }
        var input = FloatArrayList.of(blow.kind().ordinal(), blow.damage() * 20 / body.getMaxHealth(), posture, yaw(body, posture), size.width(), size.height(),
                seed, blow.aimed() == null ? -1 : anatomy.regions().indexOf(blow.aimed()), (float) from.x, (float) from.y, (float) from.z,
                (float) way.x, (float) way.y, (float) way.z, anatomy.regions().size(), anatomy.organs(), walked, pace,
                Mth.wrapDegrees(body.getYHeadRot() - body.yBodyRot), body.getXRot(), body instanceof Zombie || body instanceof AbstractSkeleton s && s.isAggressive() ? 1 : 0, ServerConfig.CUT_PLACES.get() ? 1 : 0);
        input.addElements(input.size(), anatomy.shape());
        if (armor) Armor.shells(body, anatomy, input);
        else input.addElements(input.size(), new float[anatomy.regions().size() * Armor.SHELL]);
        if (limp != null) input.addElements(input.size(), limp);
        return input;
    }

    private static int posture(LivingEntity body) {
        if (body.getPose() == Pose.SLEEPING || Vitals.get(body, Vitals.REST) > 0) return SUPINE;
        if (body.isVisuallySwimming() || body.getPose() == Pose.FALL_FLYING || Vitals.crawls(body)) return PRONE;
        if (body.isPassenger()) return SEATED;
        return body.isCrouching() ? CROUCHED : UPRIGHT;
    }

    private static float yaw(LivingEntity body, int posture) {
        if (posture != SUPINE) return body.yBodyRot;
        // On the floor someone lies down backwards.
        return body.getPose() == Pose.SLEEPING && body.getBedOrientation() instanceof Direction bed ? bed.toYRot() : body.yBodyRot + 180;
    }

    private Hitboxes() {}
}
