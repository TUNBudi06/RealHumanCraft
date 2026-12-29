package io.github.realhumancraft;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.nio.ByteBuffer;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A box for every region of a body, where it is right now. This tells Rust how the body stands; Rust does the rest. */
final class Hitboxes {
    /** Must match hit.rs. */
    static final int HEADER = 22, RESULT = 16;
    /** Postures in native/wounds/src/stance.rs. */
    private static final int UPRIGHT = 0, PRONE = 1, SUPINE = 2, CROUCHED = 3, SEATED = 4, LIMP = 5;

    /** Floats for each region's box in bodyPoses: corners, turn and place from the feet. */
    static final int BOX = 13;
    private static final double REACH = 5;
    private static ByteBuffer in = Engine.buffer(4096), out = Engine.buffer(1024);

    /** Where every region's box is now, or null. Both the server and the picture thread ask. */
    static synchronized float[] boxes(LivingEntity body, Anatomy anatomy) {
        if (!Engine.Part.HITS.ready()) return null;
        var input = describe(body, anatomy, new Injuries.Blow(Injuries.Kind.BLUNT, 0, null, null, null), 0, false);
        int used = input.size() + anatomy.keys().size(), room = anatomy.regions().size() * BOX;
        if (in.capacity() < used * 4) in = Engine.buffer(used * 2);
        if (out.capacity() < room * 4) out = Engine.buffer(room * 2);
        in.asFloatBuffer().put(input.elements(), 0, input.size()).put(new float[anatomy.keys().size()]);
        if (NativeEngine.bodyPoses(in, used, out, room) != room) return null;
        float[] result = new float[room];
        out.asFloatBuffer().get(result);
        return result;
    }

    /** The region of {@code body} that {@code who} looks at, or null. */
    static String aimed(LivingEntity body, LivingEntity who) {
        var anatomy = Anatomy.of(body);
        float[] all = anatomy == null ? null : boxes(body, anatomy);
        if (all == null) return null;
        Vec3 eyes = who.getEyePosition().subtract(body.position()), look = who.getLookAngle();
        String nearest = null;
        double best = REACH;
        for (int r = 0; r < anatomy.regions().size(); r++) {
            if (Vitals.get(body, anatomy.regions().get(r) + ".lost") > 0) continue;
            double near = entry(all, r, eyes, look, best, 0);
            if (near < 0) continue;
            best = near;
            nearest = anatomy.regions().get(r);
        }
        return nearest;
    }

    /**
     * Where the line from {@code start} along {@code along} enters the box of a region grown by {@code thick}, in lengths
     * of {@code along} up to {@code most}, or -1. {@code start} is from the feet of the body.
     */
    static double entry(float[] all, int region, Vec3 start, Vec3 along, double most, float thick) {
        int at = region * BOX;
        var back = new Quaternionf(all[at + 6], all[at + 7], all[at + 8], all[at + 9]).invert();
        var from = back.transform(new Vector3f((float) start.x - all[at + 10], (float) start.y - all[at + 11], (float) start.z - all[at + 12]));
        var way = back.transform(along.toVector3f());
        double near = 0, far = most;
        for (int axis = 0; axis < 3; axis++) {
            double a = (all[at + axis] - thick - from.get(axis)) / way.get(axis), b = (all[at + 3 + axis] + thick - from.get(axis)) / way.get(axis);
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        return near > far ? -1 : near;
    }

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
                Mth.wrapDegrees(body.getYHeadRot() - body.yBodyRot), body.getXRot(), body instanceof Zombie || body instanceof AbstractSkeleton s && s.isAggressive() ? 1 : 0, ServerConfig.CUT_PLACES.get() ? 1 : 0, blow.deep());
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
