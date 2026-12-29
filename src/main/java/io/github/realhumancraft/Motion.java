package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
    static final int INPUT = 33, OUTPUT = 49;
    private static final int POSE = 43;
    /** How far from the middle of the body a hand finds a wall, and how high, in blocks. */
    private static final double WALL = 0.8, WALL_HIGH = 1.15;
    /** Nobody sees breathing from further away, in blocks. */
    private static final int FAR = 40;
    /** Middle of a foot beside the middle of the body, and the deepest step it feels for, in blocks. */
    private static final double FOOT = 0.12, DEEP = 0.55;
    /** From which of Rust's numbers on someone on the belly is described; see crawl() in native/motion/src/hobble.rs. */
    private static final int CRAWL = 31;
    /** How far ahead of the middle of the body the hands of someone on the belly find the ground, in blocks. */
    private static final double AHEAD = 0.75;
    private static final float HIP = 12;
    /** Where Minecraft puts the feet of a model, in blocks. */
    private static final float FEET = 1.501f;

    /** What Rust said for the last two ticks, to draw everything in between. */
    private record Moves(float[] before, float[] now, boolean left, float health) {
        float at(int i, float partial) {
            return Mth.lerp(partial, before[i], now[i]);
        }
    }

    private static Map<Integer, Moves> moves = new HashMap<>();
    private static ByteBuffer in = Engine.buffer(1024), out = Engine.buffer(1024);
    private static final FloatArrayList NUMBERS = new FloatArrayList();
    private static final ByteBuffer POSED = Engine.buffer(POSE);
    static double micros, poseMicros;
    /** Seconds of the world's own clock, which stands still in the pause menu and slows down with it. */
    static double clock;
    /** The moment of the picture that was drawn last. */
    private static double drawn;
    /** True between the first and the last part of a picture of the world; menus draw people as well. */
    static boolean drawingWorld;

    static void tick(Minecraft mc) {
        if (!Engine.Part.MOTION.ready() || !ClientConfig.MOTION.get()) {
            moves.clear();
            return;
        }
        clock += 0.05;
        long start = System.nanoTime();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        List<LivingEntity> bodies = new ArrayList<>();
        double far = Math.min(Cost.MOTION.pick(FAR, 28, 20, 12), Cost.POSES.pick(FAR, 28, 20, 12));
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof LivingEntity body && e.distanceToSqr(camera) < far * far && likePerson(mc, body)) bodies.add(body);
        }
        var input = NUMBERS;
        input.clear();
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
            Vapour.breathe(bodies.get(i), last == null ? 0 : last.now[0] - now[0]);
            float hand = input.getFloat(i * INPUT + 16);
            next.put(bodies.get(i).getId(), new Moves(last == null ? now : last.now, now, hand == 0 ? last != null && last.left : hand % 2 == 0, Health.condition(bodies.get(i)) * bodies.get(i).getMaxHealth()));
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
        boolean falls = Vitals.falling(body), upright = (body.isAlive() || falls) && stands(body) && !(player != null && Reactions.low(player));
        boolean aims = body instanceof Zombie || body instanceof Mob mob && mob.isAggressive() || body.isUsingItem() || !now.isEmpty() && !now.equals("arm_lost");
        boolean rightHand = body.getMainArm() == HumanoidArm.RIGHT == (body.swingingArm != InteractionHand.OFF_HAND);
        to.addAll(FloatArrayList.of(body.getId(), upright ? 1 : 0,
                (float) (-Math.sin(yaw) * dx + Math.cos(yaw) * dz), (float) (Math.cos(yaw) * dx + Math.sin(yaw) * dz), (float) (body.getY() - body.yo),
                (float) Math.toRadians(Mth.wrapDegrees(body.yBodyRot - body.yBodyRotO)), body.walkAnimation.position(), body.walkAnimation.speed(),
                Vitals.get(body, "vital.oxygen") * 2, Math.min(1, Math.max(Vitals.get(body, "vital.blood") * 2, Vitals.sick(body))),
                limp(body, "right"), limp(body, "left"), aims || body.swinging && rightHand ? 1 : 0, aims || body.swinging && !rightHand ? 1 : 0));
        boolean stands = upright && body.onGround() && !body.isBaby() && dx * dx + dz * dz < 1e-4;
        var gait = Gait.of(body);
        boolean crawls = gait.way().low() && body.isAlive() && !Vitals.down(body) && !body.isInWater() && !body.isPassenger() && !body.isSleeping();
        to.add(crawls ? ahead(body, yaw, -FOOT * 2) : stands ? ground(body, yaw, -FOOT) : 0);
        to.add(crawls ? ahead(body, yaw, FOOT * 2) : stands ? ground(body, yaw, FOOT) : 0);
        var hand = hand(body, player, yaw);
        if (hand == null) to.addAll(FloatArrayList.of(0, 0, 0, 0));
        else to.addAll(FloatArrayList.of(hand.which, hand.at.x + (hand.which % 2 == 0 ? -5 : 5), hand.at.y - 2, hand.at.z));
        to.add(body.onGround() ? 1 : 0);
        to.add(body.isCrouching() ? 1 : 0);
        to.add(falls ? (body.isAlive() ? 1 : 2) + 10 * Ragdolls.manner(body).ordinal() : Ragdolls.of(body) != null ? 3 : 0);
        to.add(body.isAlive() ? Vitals.get(body, "vital.weak") : 0);
        to.add(Works.strain(body));
        to.addAll(FloatArrayList.of(gait.way().low() && !crawls ? 0 : gait.way().ordinal(), gait.right(), gait.left(), Gait.crutch(body),
                Vitals.armLost(body, HumanoidArm.RIGHT) ? 1 : 0, Vitals.armLost(body, HumanoidArm.LEFT) ? 1 : 0));
        knock(body, player, to);
    }

    /**
     * How a blow that has just landed pushes: back and to the left. Players have their reactions for this; everyone
     * else gets the same push from Rust.
     */
    private static void knock(LivingEntity body, AbstractClientPlayer player, FloatArrayList to) {
        var source = player == null && body.hurtTime > 0 && body.hurtTime == body.hurtDuration - 1 ? body.getLastDamageSource() : null;
        var at = source == null ? null : source.getSourcePosition();
        if (at == null) {
            to.add(0);
            to.add(0);
            return;
        }
        var last = moves.get(body.getId());
        float lost = last == null ? 0 : last.health - Health.condition(body) * body.getMaxHealth();
        float from = Push.from(body.getX() - at.x, body.getZ() - at.z, body.yBodyRot);
        // The new health may not be here yet.
        float strength = lost > 0 ? Push.strength(lost, body.getMaxHealth()) : 0.6f;
        to.add(Mth.cos(from) * strength);
        to.add(Mth.sin(from) * strength);
    }

    /** On its own feet, dead or alive. */
    private static boolean stands(LivingEntity body) {
        boolean dying = body.getPose() == Pose.DYING && Vitals.falling(body);
        return (dying || body.getPose() == Pose.STANDING || body.getPose() == Pose.CROUCHING) && !body.isPassenger() && !body.isInWater() && Ragdolls.of(body) == null;
    }

    /** Whether this body can sink to its knees before it becomes a ragdoll. */
    static boolean canCollapse(LivingEntity body) {
        return Engine.Part.MOTION.ready() && moves.containsKey(body.getId()) && body.onGround() && (body.getPose() == Pose.DYING || stands(body)) && !body.isPassenger()
                && !body.isInWater() && !(body instanceof AbstractClientPlayer p && Reactions.low(p));
    }

    /** True once nothing holds it up any more. */
    static boolean collapsed(LivingEntity body) {
        var o = moves.get(body.getId());
        return o == null || o.now[29] > 0 || !Engine.Part.MOTION.ready();
    }

    /** Which hand has to be where: 1 right, 2 left, 3 and 4 the same on a wall; in the pixels of a model at rest. */
    private record Hand(int which, Vector3f at) {}

    private static Hand hand(LivingEntity body, AbstractClientPlayer player, double yaw) {
        String wound = Vitals.falling(body) || player != null && Reactions.posture(player).equals("hold_wound") && !Reactions.playing(player).equals("stagger") ? Bodies.worstBleeding(body) : null;
        if (wound != null) {
            var place = Bodies.place(wound);
            // An arm can't reach itself.
            boolean left = place.x > 0 != wound.contains("arm");
            if (Vitals.armLost(body, left ? HumanoidArm.LEFT : HumanoidArm.RIGHT)) left = !left;
            return new Hand(left ? 2 : 1, place);
        }
        if (player != null && Reactions.posture(player).equals("hold_stuck")) {
            var grip = Embedded.grip(player);
            return grip == null ? null : new Hand(Reactions.mirrored(player, "hold_stuck") ? 2 : 1, grip);
        }
        if (Vitals.get(body, "vital.weak") < 0.15f || !stands(body)) return null;
        for (int side : new int[] {-1, 1}) {
            var from = new Vec3(body.getX(), body.getY() + WALL_HIGH, body.getZ());
            var way = new Vec3(Math.cos(yaw) * side * WALL - Math.sin(yaw) * 0.2, 0, Math.sin(yaw) * side * WALL + Math.cos(yaw) * 0.2);
            var hit = body.level().clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
            if (hit.getType() == HitResult.Type.MISS || Vitals.armLost(body, side < 0 ? HumanoidArm.RIGHT : HumanoidArm.LEFT)) continue;
            float far = (float) from.distanceTo(hit.getLocation()) * 16 / 0.9375f;
            // The hand has some thickness itself.
            return new Hand(side < 0 ? 3 : 4, new Vector3f(side * (far - 1.5f), 4, -far * 0.25f));
        }
        return null;
    }

    /** 1 for an arm that nothing holds up any more. */
    static float limp(LivingEntity body, String side) {
        float broken = 0;
        for (String part : new String[] {"_upper_arm", "_forearm"}) {
            broken = Math.max(broken, Math.max(Vitals.get(body, side + part + ".bone"), Vitals.get(body, side + part + ".muscle")));
            broken = Math.max(broken, Vitals.get(body, side + part + ".dislocated"));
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

    /** The same for the hand of someone on the belly, which can also reach up a step. */
    private static float ahead(LivingEntity body, double yaw, double side) {
        double s = body.getScale(), x = (Math.cos(yaw) * side - Math.sin(yaw) * AHEAD) * s, z = (Math.sin(yaw) * side + Math.cos(yaw) * AHEAD) * s;
        var from = new Vec3(body.getX() + x, body.getY() + DEEP + 0.1, body.getZ() + z);
        var hit = body.level().clip(new ClipContext(from, from.subtract(0, 2 * DEEP + 0.1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? 0 : (float) (hit.getLocation().y - body.getY());
    }

    /** On the belly everything but the breath comes from Rust, whatever Minecraft makes of it. */
    private static void crawl(LivingEntity body, HumanoidModel<?> m, Moves o, PoseStack pose, float low, float partial) {
        // Players are laid down by Minecraft itself; everyone else has to be here, the same way.
        if (!(body instanceof AbstractClientPlayer)) {
            pose.translate(0, FEET, 0);
            pose.scale(-1, -1, 1);
            pose.mulPose(Axis.XP.rotationDegrees(-90 * low));
            pose.translate(0, -low, 0.3f * low);
            pose.scale(-1, -1, 1);
            pose.translate(0, -FEET, 0);
        }
        pose.mulPose(Axis.YP.rotation(low * o.at(CRAWL + 16, partial)));
        // Shoulders right beside the eyes would hide everything else.
        if (FirstPersonMode.isFirstPersonPass()) pose.translate(0, -0.1f * low, -0.16f * low);
        m.head.xRot = Mth.lerp(low, m.head.xRot, o.at(CRAWL + 15, partial) + 0.6f * (float) Math.toRadians(body.getXRot()));
        m.body.yRot = Mth.lerp(low, m.body.yRot, o.at(CRAWL + 17, partial));
        float strikes = Mth.sin(body.getAttackAnim(partial) * Mth.PI);
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? m.rightArm : m.leftArm;
            var leg = i == 0 ? m.rightLeg : m.leftLeg;
            int a = CRAWL + 1 + i * 4, l = CRAWL + 9 + i * 3;
            boolean works = body.getMainArm() == HumanoidArm.RIGHT == (i == 0);
            arm.xRot = Mth.lerp(low, arm.xRot, o.at(a, partial) - (works ? 0.7f * strikes : 0));
            arm.yRot = Mth.lerp(low, arm.yRot, o.at(a + 1, partial));
            arm.zRot = Mth.lerp(low, arm.zRot, o.at(a + 2, partial));
            PartPoser.bend(arm, Mth.lerp(low, PartPoser.bendOf(arm), -o.at(a + 3, partial)));
            leg.xRot = Mth.lerp(low, leg.xRot, o.at(l, partial));
            leg.yRot = Mth.lerp(low, leg.yRot, 0);
            leg.zRot = Mth.lerp(low, leg.zRot, o.at(l + 1, partial));
            PartPoser.bend(leg, Mth.lerp(low, PartPoser.bendOf(leg), o.at(l + 2, partial)));
        }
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
        var keyed = body instanceof AbstractClientPlayer p && !Reactions.playing(p).isEmpty() ? p : null;
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? m.rightArm : m.leftArm;
            arm.y += o.at(28, partial);
            arm.xRot = arm.xRot * (1 - o.at(13 + i, partial)) + o.at(7 + i * 3, partial);
            arm.zRot += o.at(8 + i * 3, partial);
            float elbow = o.at(9 + i * 3, partial), hold = o.left == (i == 1) ? o.at(20, partial) : 0;
            if (hold > 0) {
                arm.xRot = Mth.lerp(hold, arm.xRot, o.at(21, partial) + m.body.xRot);
                arm.yRot = Mth.lerp(hold, arm.yRot, 0);
                arm.zRot = Mth.lerp(hold, arm.zRot, o.at(22, partial) + m.body.zRot);
                elbow = Mth.lerp(hold, elbow, o.at(23, partial));
            }
            // Lying and getting up have knees and elbows of their own.
            if (keyed != null) elbow -= Reactions.bend(keyed, i == 0 ? "rightArm" : "leftArm", partial);
            PartPoser.bend(arm, -elbow);
            var leg = i == 0 ? m.rightLeg : m.leftLeg;
            leg.x -= HIP * tilt;
            leg.zRot -= tilt;
            leg.xRot += o.at(15 + i * 2, partial);
            PartPoser.bend(leg, o.at(16 + i * 2, partial) + (keyed == null ? 0 : Reactions.bend(keyed, i == 0 ? "rightLeg" : "leftLeg", partial)));
        }
        float low = o.at(CRAWL, partial);
        if (low > 0.005f) crawl(body, m, o, pose, low, partial);
        Works.arms(body, m, partial);
        Works.flinch(body, m);
        Works.move(body, pose);
        pose.translate(0, o.at(19, partial) / 16, 0);
        // Shoulders right under the eyes would hide what the hands do.
        float hands = Works.hides(body) ? 1 : o.at(20, partial);
        if (FirstPersonMode.isFirstPersonPass()) pose.translate(0, 0.05f * hands, 0.05f * hands);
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

    /** The moment of the picture that is being drawn. */
    static double now() {
        return drawn;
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
        Cost.POSES.since(start);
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

    /** First person: what falling or being weak does to the view: roll and pitch in radians, and how far it sinks in blocks. */
    static float[] sway(LivingEntity body, float partial) {
        var o = moves.get(body.getId());
        return o == null ? new float[3] : new float[] {o.at(27, partial), o.at(26, partial), -o.at(25, partial) / 17};
    }

    /** Where someone who sinks down leans: how the upper body goes on falling, in blocks per second one block up. */
    static Vec3 topple(LivingEntity body) {
        var o = moves.get(body.getId());
        if (o == null) return Vec3.ZERO;
        double yaw = Math.toRadians(body.yBodyRot);
        // Mostly over the side: straight ahead, one's own folded legs would hold the body up, sitting.
        double ahead = Math.signum(o.now[2]) * 0.5, side = o.now[3] < 0 ? -1 : 1;
        var way = new Vec3(-Math.sin(yaw) * ahead + Math.cos(yaw) * side, 0, Math.cos(yaw) * ahead + Math.sin(yaw) * side);
        return way.normalize().scale(3 + 0.8 * body.getRandom().nextFloat());
    }

    /** How fast the hips come down, in blocks per tick. */
    static float sinking(LivingEntity body) {
        var o = moves.get(body.getId());
        return o == null ? 0 : (o.now[19] - o.before[19]) / 17;
    }

    /** Where someone weak is pushed: below 0 to one side, above to the other. */
    static float stagger(LivingEntity body) {
        var o = moves.get(body.getId());
        return o == null ? 0 : o.now[30];
    }

    /** What Rust said about one body in the last tick, or null; for the self-test. */
    static float[] of(LivingEntity body) {
        var o = moves.get(body.getId());
        return o == null ? null : o.now;
    }

    private Motion() {}
}
