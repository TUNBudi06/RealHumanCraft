package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Lets everyone built like a person breathe, lean, swing and find the ground, on top of every other animation. Rust
 * works out how (native/motion); this collects what it needs and moves the model.
 */
public final class Motion {
    private static final int INPUT = 22, OUTPUT = 25, POSE = 43;
    /** Nobody sees breathing from further away, in blocks. */
    private static final double FAR = 40;
    /** Middle of a foot beside the middle of the body, and the deepest step it feels for, in blocks. */
    private static final double FOOT = 0.12, DEEP = 0.55;
    private static final float HIP = 12;

    /** What Rust said for the last two ticks, to draw everything in between. */
    private record Moves(float[] before, float[] now, boolean left) {
        float at(int i, float partial) {
            return Mth.lerp(partial, before[i], now[i]);
        }
    }

    private static Map<Integer, Moves> moves = new HashMap<>();
    private static ByteBuffer in = Engine.buffer(1024), out = Engine.buffer(1024);
    private static final ByteBuffer POSED = Engine.buffer(POSE);
    static double micros, poseMicros;
    /** Seconds of the world's own clock, which stands still in the pause menu and slows down with it. */
    static double clock;
    /** The moment of the picture that was drawn last. */
    private static double drawn;
    /** True between the first and the last part of a picture of the world; menus draw people as well. */
    static boolean drawingWorld;

    static void tick(Minecraft mc) {
        if (!Engine.Part.MOTION.ready()) {
            moves.clear();
            return;
        }
        clock += 0.05;
        long start = System.nanoTime();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        List<LivingEntity> bodies = new ArrayList<>();
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof LivingEntity body && e.distanceToSqr(camera) < FAR * FAR && likePerson(mc, body)) bodies.add(body);
        }
        var input = new FloatArrayList(bodies.size() * INPUT);
        for (var body : bodies) describe(body, input);
        if (in.capacity() < input.size() * 4) {
            in = Engine.buffer(input.size() * 2);
            out = Engine.buffer(input.size() * 2 * OUTPUT / INPUT);
        }
        in.asFloatBuffer().put(input.elements(), 0, input.size());
        int room = bodies.size() * OUTPUT, written = NativeEngine.motionTick(in, input.size(), out, room);
        if (written != room) {
            Engine.Part.MOTION.failed(written);
            return;
        }
        Map<Integer, Moves> next = new HashMap<>();
        for (int i = 0; i < bodies.size(); i++) {
            float[] now = new float[OUTPUT];
            out.asFloatBuffer().get(i * OUTPUT, now);
            var last = moves.get(bodies.get(i).getId());
            float hand = input.getFloat(i * INPUT + 16);
            next.put(bodies.get(i).getId(), new Moves(last == null ? now : last.now, now, hand == 0 ? last != null && last.left : hand > 1));
        }
        moves = next;
        micros += ((System.nanoTime() - start) / 1000.0 - micros) * 0.1;
    }

    /** Only models of the usual proportions: an enderman's knees are somewhere else. */
    private static boolean likePerson(Minecraft mc, LivingEntity body) {
        return !(body instanceof ArmorStand) && mc.getEntityRenderDispatcher().getRenderer(body) instanceof LivingEntityRenderer<?, ?> r
                && r.getModel() instanceof HumanoidModel<?> m && m.rightLeg.getInitialPose().y == HIP;
    }

    /** One body in the order that native/motion reads. */
    private static void describe(LivingEntity body, FloatArrayList to) {
        double yaw = Math.toRadians(body.yBodyRot), dx = body.getX() - body.xo, dz = body.getZ() - body.zo;
        var player = body instanceof AbstractClientPlayer p ? p : null;
        String now = player == null ? "" : Reactions.playing(player);
        boolean upright = body.isAlive() && (body.getPose() == Pose.STANDING || body.getPose() == Pose.CROUCHING) && !body.isPassenger()
                && !body.isInWater() && Ragdolls.of(body) == null && !(player != null && Reactions.low(player));
        boolean aims = body instanceof Zombie || body instanceof Mob mob && mob.isAggressive() || body.isUsingItem() || !now.isEmpty() && !now.equals("arm_lost");
        boolean rightHand = body.getMainArm() == HumanoidArm.RIGHT == (body.swingingArm != InteractionHand.OFF_HAND);
        to.addAll(FloatArrayList.of(body.getId(), upright ? 1 : 0,
                (float) (-Math.sin(yaw) * dx + Math.cos(yaw) * dz), (float) (Math.cos(yaw) * dx + Math.sin(yaw) * dz), (float) (body.getY() - body.yo),
                (float) Math.toRadians(Mth.wrapDegrees(body.yBodyRot - body.yBodyRotO)), body.walkAnimation.position(), body.walkAnimation.speed(),
                Vitals.get(body, "vital.oxygen") * 2, Math.min(1, Math.max(Vitals.get(body, "vital.blood") * 2, Vitals.sick(body))),
                limp(body, "right"), limp(body, "left"), aims || body.swinging && rightHand ? 1 : 0, aims || body.swinging && !rightHand ? 1 : 0));
        boolean stands = upright && body.onGround() && !body.isBaby() && dx * dx + dz * dz < 1e-4;
        to.add(stands ? ground(body, yaw, -FOOT) : 0);
        to.add(stands ? ground(body, yaw, FOOT) : 0);
        Vector3f grip = player != null && Reactions.posture(player).equals("hold_stuck") ? Embedded.grip(player) : null;
        boolean left = grip != null && Reactions.mirrored(player, "hold_stuck");
        if (grip == null) to.addAll(FloatArrayList.of(0, 0, 0, 0));
        else to.addAll(FloatArrayList.of(left ? 2 : 1, grip.x + (left ? -5 : 5), grip.y - 2, grip.z));
        to.add(body.onGround() ? 1 : 0);
        to.add(body.isCrouching() ? 1 : 0);
    }

    /** 1 for an arm that nothing holds up any more. */
    private static float limp(LivingEntity body, String side) {
        float broken = 0;
        for (String part : new String[] {"_upper_arm", "_forearm"}) {
            broken = Math.max(broken, Math.max(Vitals.get(body, side + part + ".bone"), Vitals.get(body, side + part + ".muscle")));
        }
        return Mth.clamp(broken * 2 - 0.5f, 0, 1);
    }

    /** How far under the body one foot finds something to stand on; 0 over an abyss, where it can only hang. */
    private static float ground(LivingEntity body, double yaw, double side) {
        double reach = side * body.getScale();
        var from = new Vec3(body.getX() + Math.cos(yaw) * reach, body.getY() + 0.05, body.getZ() + Math.sin(yaw) * reach);
        var hit = body.level().clip(new ClipContext(from, from.subtract(0, DEEP + 0.05, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
        return hit.getType() == HitResult.Type.MISS ? 0 : (float) Math.min(0, hit.getLocation().y - body.getY());
    }

    /** After every other animation: the last touch before the model is drawn. */
    public static void apply(LivingEntity body, EntityModel<?> model, PoseStack pose, float partial) {
        if (!(model instanceof HumanoidModel<?> m)) return;
        var o = moves.get(body.getId());
        if (o == null || PartPoser.drawingRagdoll()) return;
        float breath = o.at(0, partial), tilt = o.at(1, partial), lean = o.at(2, partial), side = o.at(3, partial) + tilt * 0.5f;
        m.body.zScale = 1 + breath;
        m.body.xScale = 1 + breath * 0.4f;
        // All of the upper body turns around the hips, which move over the leg that carries it.
        for (var part : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm}) around(part, lean, side, -HIP * tilt);
        m.body.xRot += lean;
        m.body.zRot += side;
        m.head.xRot += lean + o.at(4, partial);
        m.head.yRot += o.at(5, partial);
        m.head.zRot += side + o.at(6, partial);
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? m.rightArm : m.leftArm;
            arm.xRot = arm.xRot * (1 - o.at(13 + i, partial)) + o.at(7 + i * 3, partial);
            arm.zRot += o.at(8 + i * 3, partial);
            float elbow = o.at(9 + i * 3, partial), hold = o.left == (i == 1) ? o.at(20, partial) : 0;
            if (hold > 0) {
                arm.xRot = Mth.lerp(hold, arm.xRot, o.at(21, partial) + m.body.xRot);
                arm.yRot = Mth.lerp(hold, arm.yRot, 0);
                arm.zRot = Mth.lerp(hold, arm.zRot, o.at(22, partial) + m.body.zRot);
                elbow = Mth.lerp(hold, elbow, o.at(23, partial));
            }
            PartPoser.bend(arm, -elbow);
            var leg = i == 0 ? m.rightLeg : m.leftLeg;
            leg.x -= HIP * tilt;
            leg.zRot -= tilt;
            leg.xRot += o.at(15 + i * 2, partial);
            PartPoser.bend(leg, o.at(16 + i * 2, partial));
        }
        pose.translate(0, o.at(19, partial) / 16, 0);
        // Shoulders right under the eyes would hide what the hands do.
        if (FirstPersonMode.isFirstPersonPass()) pose.translate(0, 0.05f * o.at(20, partial), 0.05f * o.at(20, partial));
        smooth(body, m, pose, partial);
        m.hat.copyFrom(m.head);
        if (m instanceof PlayerModel<?> p) {
            p.jacket.copyFrom(p.body);
            p.rightSleeve.copyFrom(p.rightArm);
            p.leftSleeve.copyFrom(p.leftArm);
            p.rightPants.copyFrom(p.rightLeg);
            p.leftPants.copyFrom(p.leftLeg);
        }
    }

    /** A new picture of the world begins. */
    static void picture(float partial) {
        drawingWorld = true;
        drawn = clock + 0.05 * partial;
    }

    /** No pose ever replaces another at once, and head, arms and torso swing a little after what they were told. */
    private static void smooth(LivingEntity body, HumanoidModel<?> m, PoseStack pose, float partial) {
        // Menus have a clock of their own; whoever only asks where the parts are gets the last picture again.
        if (!drawingWorld && !PartPoser.busy() || !Engine.Part.MOTION.ready()) return;
        long start = System.nanoTime();
        var parts = new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        var at = POSED.asFloatBuffer();
        for (var part : parts) at.put(part.x).put(part.y).put(part.z).put(part.xRot).put(part.yRot).put(part.zRot).put(PartPoser.bendOf(part));
        // Minecraft lowers players who crouch by this much.
        float low = m.crouching && body instanceof AbstractClientPlayer ? 2 : 0;
        at.put(low);
        int key = Objects.hash(body.getPose(), m.crouching, body.isPassenger(), m.rightArmPose, m.leftArmPose, body.isUsingItem(), body instanceof Mob mob && mob.isAggressive());
        int known = NativeEngine.motionPose(body.getId(), key, drawn, POSED);
        if (known < 0) Engine.Part.MOTION.failed(known);
        if (known != 1) return;
        at.flip();
        for (var part : parts) {
            part.setPos(at.get(), at.get(), at.get());
            part.setRotation(at.get(), at.get(), at.get());
            PartPoser.bend(part, at.get());
        }
        pose.translate(0, (at.get() - low) / 16, 0);
        poseMicros += ((System.nanoTime() - start) / 1000.0 - poseMicros) * 0.01;
    }

    /** Everyone shares one model, and Minecraft resets only what it moves itself. */
    public static void straighten(HumanoidModel<?> m) {
        for (var part : new ModelPart[] {m.head, m.body, m.rightLeg, m.leftLeg}) {
            part.x = part.getInitialPose().x;
            part.z = part.getInitialPose().z;
            part.zRot = 0;
        }
        for (var limb : new ModelPart[] {m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) PartPoser.bend(limb, 0);
        if (m instanceof PlayerModel<?> p) for (var cloth : new ModelPart[] {p.rightSleeve, p.leftSleeve, p.rightPants, p.leftPants}) PartPoser.bend(cloth, 0);
        m.body.xScale = m.body.zScale = 1;
    }

    private static void around(ModelPart part, float lean, float side, float shift) {
        float y = part.y - HIP, up = y * Mth.cos(lean) - part.z * Mth.sin(lean);
        part.z = y * Mth.sin(lean) + part.z * Mth.cos(lean);
        part.y = part.x * Mth.sin(side) + up * Mth.cos(side) + HIP;
        part.x = part.x * Mth.cos(side) - up * Mth.sin(side) + shift;
    }

    /** First person: how the own arm swings, as x and z in radians. */
    static float[] arm(LivingEntity body, boolean right, float partial) {
        var o = moves.get(body.getId());
        int i = right ? 7 : 10;
        return o == null ? new float[2] : new float[] {o.at(i, partial) + o.at(0, partial), o.at(i + 1, partial)};
    }

    /** First person: how the head tilts, in radians, and sinks after a landing, in blocks. Never up or down: the cross-hair must stay true. */
    static float[] head(LivingEntity body, float partial) {
        var o = moves.get(body.getId());
        return o == null ? new float[2] : new float[] {o.at(3, partial) + o.at(6, partial), -o.at(24, partial) / 16};
    }

    /** What Rust said about one body in the last tick, or null; for the self-test. */
    static float[] of(LivingEntity body) {
        var o = moves.get(body.getId());
        return o == null ? null : o.now;
    }

    private Motion() {}
}
