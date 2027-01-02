package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What is seen of a zombie's hold and bite, on both of them, and of someone getting up from lying. Client only. */
public final class Clutch {
    /** Ticks the hands take to close or let go, and a bite to snap and come back. */
    private static final float CLOSES = 6, SNAPS = 12;
    /** Ticks after the last word from the server before a hold is over. */
    private static final int STALE = 8;
    /** Ticks at the end of getting up that blend into standing, and in which one thrown out of bed gets to where it stands. */
    private static final float SETTLES = 10, MOVES = 10;

    private static final class Grip {
        int victim;
        long since, last, bite = -100;
    }

    private static final class Up {
        String animation;
        float pace, yaw;
        /** Laid over whatever the body does, as a player's reactions are, instead of taking its place. */
        boolean overlay;
        long since;
        Vec3 from = Vec3.ZERO;
    }

    private record Lay(Vec3 at, float yaw, long time) {}

    private static final Map<Integer, Grip> GRIPS = new HashMap<>();
    private static final Map<LivingEntity, Up> UPS = new WeakHashMap<>();
    private static final Map<LivingEntity, Lay> LAY = new WeakHashMap<>();

    static void seizes(Level level, Undead.Seizes told) {
        long now = level.getGameTime();
        var grip = GRIPS.get(told.zombie());
        if (grip == null || grip.victim != told.victim() || now - grip.last > STALE) {
            GRIPS.put(told.zombie(), grip = new Grip());
            grip.victim = told.victim();
            grip.since = now;
        }
        grip.last = now;
        if (told.bite()) grip.bite = now;
    }

    static void getUp(LivingEntity body, String animation, float pace, float yaw) {
        var up = new Up();
        up.animation = animation;
        up.pace = pace;
        up.yaw = yaw;
        up.since = body.level().getGameTime();
        if (LAY.get(body) instanceof Lay lay && up.since - lay.time < 5) {
            up.yaw = lay.yaw;
            up.from = lay.at;
        }
        UPS.put(body, up);
    }

    /** A reaction on a mob, laid over its own pose: a stumble, a struggle, hands against a light. */
    static void react(LivingEntity body, String animation, float pace) {
        // Getting up is a pose of its own, and is not cut short.
        if (UPS.get(body) instanceof Up old && !old.overlay) return;
        var up = new Up();
        up.animation = animation;
        up.pace = pace;
        up.yaw = body.yBodyRot;
        up.overlay = true;
        up.since = body.level().getGameTime();
        UPS.put(body, up);
    }

    private static KeyframeAnimationPlayer frame(LivingEntity body, float partial) {
        var up = UPS.get(body);
        if (up == null || !(PlayerAnimationRegistry.getAnimation(Injuries.id(up.animation)) instanceof KeyframeAnimation data)) return null;
        // The word may come before the pose has changed.
        if (body.isSleeping()) up.since = body.level().getGameTime();
        float tick = Math.max(0, (body.level().getGameTime() - up.since + partial) * up.pace);
        if (tick >= data.stopTick || !body.isAlive() || Vitals.down(body)) {
            UPS.remove(body);
            return null;
        }
        return new KeyframeAnimationPlayer(data, (int) tick);
    }

    private static float weight(KeyframeAnimationPlayer frame) {
        return ease((frame.getData().stopTick - frame.getTick()) / SETTLES);
    }

    /** Of a reaction laid over: in quickly, out over a few ticks. */
    private static float overlaid(KeyframeAnimationPlayer frame) {
        return Math.min(ease(frame.getTick() / 3f), ease((frame.getData().stopTick - frame.getTick()) / 6f));
    }

    /** The whole body of someone getting up: {@code stand} turns it the way it faces, here blended from how it lay. */
    static void rising(LivingEntity body, PoseStack pose, float yaw, float partial, Consumer<Float> stand) {
        if (body.isSleeping() && body.getBedOrientation() != null) {
            // Where the feet are drawn in bed, as LivingEntityRenderer places a sleeper.
            var bed = body.getBedOrientation();
            float far = body.getEyeHeight(net.minecraft.world.entity.Pose.STANDING) - 0.1f;
            LAY.put(body, new Lay(body.position().add(-bed.getStepX() * far, 0, -bed.getStepZ() * far), bed.getOpposite().toYRot(), body.level().getGameTime()));
        }
        var frame = frame(body, partial);
        var up = UPS.get(body);
        if (frame == null || body.isSleeping()) {
            stand.accept(yaw);
            return;
        }
        float w = up.overlay ? overlaid(frame) : weight(frame);
        if (up.overlay) {
            stand.accept(yaw);
            var at = frame.get3DTransform("body", TransformType.POSITION, partial, Vec3f.ZERO);
            var turn = frame.get3DTransform("body", TransformType.ROTATION, partial, Vec3f.ZERO);
            pose.translate(at.getX() * w, at.getY() * w + 0.7, at.getZ() * w);
            pose.mulPose(Axis.ZP.rotation(turn.getZ() * w));
            pose.mulPose(Axis.YP.rotation(turn.getY() * w));
            pose.mulPose(Axis.XP.rotation(turn.getX() * w));
            pose.translate(0, -0.7, 0);
            return;
        }
        if (up.from != Vec3.ZERO) {
            var off = up.from.subtract(body.getPosition(partial)).scale(1 - ease((frame.getTick() + partial) / MOVES));
            pose.translate(off.x, off.y, off.z);
        }
        stand.accept(Mth.rotLerp(w, yaw, up.yaw));
        var at = frame.get3DTransform("body", TransformType.POSITION, partial, Vec3f.ZERO);
        var turn = frame.get3DTransform("body", TransformType.ROTATION, partial, Vec3f.ZERO);
        // As player-animator turns a player: about a point at the hips.
        pose.translate(at.getX() * w, at.getY() * w + 0.7, at.getZ() * w);
        pose.mulPose(Axis.ZP.rotation(turn.getZ() * w));
        pose.mulPose(Axis.YP.rotation(turn.getY() * w));
        pose.mulPose(Axis.XP.rotation(turn.getX() * w));
        pose.translate(0, -0.7, 0);
    }

    /** After every other animation: the hands of the one who holds, the flinching of the one held. */
    public static void pose(LivingEntity body, EntityModel<?> model, float partial) {
        if (!(model instanceof HumanoidModel<?> m) || PartPoser.drawingRagdoll() || !body.isAlive() || Vitals.down(body)) return;
        float now = body.level().getGameTime() + partial;
        var frame = frame(body, partial);
        var up = UPS.get(body);
        if (frame != null && !body.isSleeping()) {
            if (up != null && up.overlay) added(frame, m, partial);
            else keyed(frame, m, partial);
        }
        var own = GRIPS.get(body.getId());
        if (own != null && body.level().getEntity(own.victim) instanceof LivingEntity victim) holds(body, victim, own, m, now);
        for (var grip : GRIPS.values()) if (grip.victim == body.getId()) held(body, grip, m, now);
        if (m instanceof PlayerModel<?> p) {
            p.hat.copyFrom(p.head);
            p.jacket.copyFrom(p.body);
            p.rightSleeve.copyFrom(p.rightArm);
            p.leftSleeve.copyFrom(p.leftArm);
            p.rightPants.copyFrom(p.rightLeg);
            p.leftPants.copyFrom(p.leftLeg);
        }
        GRIPS.values().removeIf(g -> now - g.last > STALE + CLOSES);
    }

    private static void keyed(KeyframeAnimationPlayer frame, HumanoidModel<?> m, float partial) {
        float w = weight(frame);
        var names = new String[] {"head", "torso", "rightArm", "leftArm", "rightLeg", "leftLeg"};
        var parts = new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        for (int i = 0; i < parts.length; i++) {
            var part = parts[i];
            var turn = frame.get3DTransform(names[i], TransformType.ROTATION, partial, new Vec3f(part.xRot, part.yRot, part.zRot));
            turn(part, w, turn.getX(), turn.getY(), turn.getZ());
            if (i > 1) PartPoser.bend(part, Mth.lerp(w, PartPoser.bendOf(part), frame.get3DTransform(names[i], TransformType.BEND, partial, Vec3f.ZERO).getY()));
        }
    }

    /** Each part turned further by as much as the reaction turns it, as a player's reactions are added on. */
    private static void added(KeyframeAnimationPlayer frame, HumanoidModel<?> m, float partial) {
        float w = overlaid(frame);
        var names = new String[] {"head", "torso", "rightArm", "leftArm", "rightLeg", "leftLeg"};
        var parts = new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        for (int i = 0; i < parts.length; i++) {
            var part = parts[i];
            var turn = frame.get3DTransform(names[i], TransformType.ROTATION, partial, Vec3f.ZERO);
            part.xRot += turn.getX() * w;
            part.yRot += turn.getY() * w;
            part.zRot += turn.getZ() * w;
            if (i > 1) PartPoser.bend(part, PartPoser.bendOf(part) + w * frame.get3DTransform(names[i], TransformType.BEND, partial, Vec3f.ZERO).getY());
        }
    }

    private static void holds(LivingEntity body, LivingEntity victim, Grip grip, HumanoidModel<?> m, float now) {
        float w = ease((now - grip.since) / CLOSES) * ease(1 - (now - grip.last - STALE) / CLOSES);
        if (w <= 0) return;
        float snap = snap(grip, now);
        // The neck as it is drawn, standing or in bed, and how far below the shoulders and away it is.
        var neck = Hitboxes.neck(victim);
        float drop = (float) (body.getY() + body.getBbHeight() * 0.72 - neck.y);
        float far = (float) Math.max(0.35, Math.hypot(neck.x - body.getX(), neck.z - body.getZ()));
        float lean = victim.isSleeping() ? w * Hitboxes.lean(body, neck) * (0.85f + 0.15f * snap) : w * (0.15f + 0.8f * Mth.clamp(drop, 0, 1.1f) + 0.35f * snap);
        // Head, chest and arms tip forward about the hips.
        for (var part : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm}) {
            float high = 12 - part.y, deep = part.z;
            part.y = 12 - (high * Mth.cos(lean) + deep * Mth.sin(lean));
            part.z = deep * Mth.cos(lean) - high * Mth.sin(lean);
        }
        m.body.xRot += lean;
        // From the shoulders, which the bend has brought forward and down.
        float reach = -Mth.HALF_PI + (float) Math.atan2(drop - 0.6f * (1 - Mth.cos(lean)), Math.max(0.1f, far - 0.6f * Mth.sin(lean)));
        turn(m.rightArm, w, reach, -0.22f, 0.05f);
        turn(m.leftArm, w, reach, 0.22f, -0.05f);
        PartPoser.bend(m.rightArm, Mth.lerp(w, PartPoser.bendOf(m.rightArm), -0.25f - 0.6f * snap));
        PartPoser.bend(m.leftArm, Mth.lerp(w, PartPoser.bendOf(m.leftArm), -0.25f - 0.6f * snap));
        turn(m.head, w, 0.2f + 0.5f * Mth.clamp(drop, 0, 1) + 0.7f * snap, m.head.yRot * 0.3f, 0.45f * snap);
    }

    private static void held(LivingEntity body, Grip grip, HumanoidModel<?> m, float now) {
        float snap = snap(grip, now), shake = Mth.sin(now * 1.7f);
        // Asleep, nothing moves until the teeth are in.
        float w = body.isSleeping() ? ease((now - grip.bite) / 3) * ease((grip.bite + 24 - now) / 6)
                : ease((now - grip.since) / CLOSES) * ease(1 - (now - grip.last - STALE) / CLOSES);
        if (w <= 0) return;
        turn(m.rightArm, w, -1.25f + 0.25f * shake, -0.35f, 0.15f);
        turn(m.leftArm, w, -1.05f - 0.25f * shake, 0.45f, -0.15f);
        PartPoser.bend(m.rightArm, Mth.lerp(w, PartPoser.bendOf(m.rightArm), -1.0f));
        PartPoser.bend(m.leftArm, Mth.lerp(w, PartPoser.bendOf(m.leftArm), -0.8f));
        turn(m.head, w, m.head.xRot - 0.3f * snap, 0.25f * shake, 0.5f * snap + 0.1f * shake);
        if (body.isSleeping()) {
            turn(m.rightLeg, w, -0.35f * Math.max(0, shake), 0, 0.05f);
            turn(m.leftLeg, w, -0.35f * Math.max(0, -shake), 0, -0.05f);
        }
    }

    /**
     * The view of one a zombie has hold of: dragged round towards it as the grip closes, and jerked on each bite
     * (the rest of tahap 5). Angles are yaw, pitch and roll in degrees, changed in place.
     */
    public static void pull(net.minecraft.world.entity.Entity entity, org.joml.Vector3f angles, float partial) {
        if (!(entity instanceof LivingEntity body) || GRIPS.isEmpty()) return;
        long now = body.level().getGameTime();
        for (var e : GRIPS.entrySet()) {
            var grip = e.getValue();
            if (grip.victim != body.getId() || now - grip.last > STALE || !(body.level().getEntity(e.getKey()) instanceof LivingEntity zombie)) continue;
            float much = ClientConfig.EFFECTS.get() / 100f, held = ease((now - grip.since + partial) / CLOSES);
            var to = zombie.getEyePosition(partial).subtract(body.getEyePosition(partial));
            float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90, pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
            // A fifth of the way round to it while it holds: enough to feel the pull, never taking the view away.
            angles.x += Mth.wrapDegrees(yaw - angles.x) * 0.2f * held * much;
            angles.y += (pitch - angles.y) * 0.15f * held * much;
            float bite = snap(grip, now + partial);
            angles.y += 6 * bite * much;
            angles.z += 5 * bite * much * Mth.sin((now + partial) * 2.3f);
            return;
        }
    }

    /** 0 to 1 and back over one bite. */
    private static float snap(Grip grip, float now) {
        float t = (now - grip.bite) / SNAPS;
        return t <= 0 || t >= 1 ? 0 : Mth.sin(t * Mth.PI);
    }

    private static void turn(ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.rotLerp(w, part.xRot * Mth.RAD_TO_DEG, x * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        part.yRot = Mth.lerp(w, part.yRot, y);
        part.zRot = Mth.lerp(w, part.zRot, z);
    }

    private static float ease(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    static void clear() {
        GRIPS.clear();
        UPS.clear();
        LAY.clear();
    }

    private Clutch() {}
}
