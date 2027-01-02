package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Lets everyone built like a person breathe, lean, swing and find the ground, on top of every other animation. Rust
 * works out how (native/motion); this collects what it needs and moves the model.
 */
public final class Motion {
    static final int INPUT = 42, OUTPUT = 86;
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
    /** From which of Rust's numbers on someone low on the legs is described; see native/motion/src/crouch.rs. */
    private static final int CROUCH = 52;
    /** From which of Rust's numbers on someone on a ladder or on stairs is described; see native/motion/src/climb.rs. */
    private static final int CLIMB = 64;
    /** What someone climbs: nothing, a ladder, vines and the like, scaffolding, or the low half of stairs. */
    private static final int LADDER = 1, VINE = 2, SCAFFOLD = 3, STAIRS = 4;
    /** Where Minecraft puts the feet of a model, in blocks. */
    private static final float FEET = 1.501f;

    /** What Rust said for the last two ticks, to draw everything in between. */
    private record Moves(float[] before, float[] now, boolean left, float health) {
        float at(int i, float partial) {
            return Mth.lerp(partial, before[i], now[i]);
        }

        /** The angle of a roll goes on forward into the 0 that ends it. */
        float rolled(float partial) {
            float from = before[CROUCH + 4];
            return from + (float) Math.IEEEremainder(now[CROUCH + 4] - from, Math.PI * 2) * partial;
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
        // Each by its own size: with one check for both, 17 people no longer fitted the answer.
        if (in.capacity() < input.size() * 4) in = Engine.buffer(input.size() * 2);
        if (out.capacity() < bodies.size() * OUTPUT * 4) out = Engine.buffer(bodies.size() * OUTPUT * 2);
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
                Vitals.limp(body, "right"), Vitals.limp(body, "left"), aims || body.swinging && rightHand ? 1 : 0, aims || body.swinging && !rightHand ? 1 : 0));
        boolean stands = upright && body.onGround() && !body.isBaby() && dx * dx + dz * dz < 1e-4;
        var gait = Gait.of(body);
        var way = Prone.flat(body) && body.getPose() == Pose.SWIMMING ? Gait.Way.CRAWL : gait.way();
        boolean crawls = way.low() && body.isAlive() && !Vitals.down(body) && !body.isInWater() && !body.isPassenger() && !body.isSleeping();
        boolean feels = stands || upright && body.onGround() && body.isCrouching();
        to.add(crawls ? ahead(body, yaw, -FOOT * 2) : feels ? ground(body, yaw, -FOOT) : 0);
        to.add(crawls ? ahead(body, yaw, FOOT * 2) : feels ? ground(body, yaw, FOOT) : 0);
        var hand = hand(body, player, yaw);
        if (hand == null) to.addAll(FloatArrayList.of(0, 0, 0, 0));
        else to.addAll(FloatArrayList.of(hand.which, hand.at.x + (hand.which % 2 == 0 ? -5 : 5), hand.at.y - 2, hand.at.z));
        to.add(body.onGround() ? 1 : 0);
        to.add(body.isCrouching() ? 1 : 0);
        to.add(falls ? (body.isAlive() ? 1 : 2) + 10 * Ragdolls.manner(body).ordinal() : Ragdolls.of(body) != null ? 3 : 0);
        to.add(body.isAlive() ? Vitals.get(body, "vital.weak") : 0);
        to.add(Works.strain(body));
        to.addAll(FloatArrayList.of(way.low() && !crawls ? 0 : way.ordinal(), gait.right(), gait.left(), Gait.crutch(body),
                Vitals.armLost(body, HumanoidArm.RIGHT) ? 1 : 0, Vitals.armLost(body, HumanoidArm.LEFT) ? 1 : 0));
        knock(body, player, to);
        // Creeping, half down with a weapon up, or on the knees on the way to the belly.
        to.add(Prone.kneeling(body) ? 3 : player == null || !body.isCrouching() ? 0 : FightingView.weight(body) > 0.5f ? 2 : 1);
        climbs(body, dx, dz, to);
        to.add(body instanceof Zombie ? 1 : 0);
        // Hanging by one hand after a slip, see Slips.
        to.add(Math.signum(Vitals.get(body, Slips.HANG)));
        to.add(slick(body));
        to.add(Folk.is(body) && Folk.look(body).old() ? 1 : 0);
    }

    /** How slippery the ground under the feet is: ice 1, snow and mud about half. */
    static float slick(LivingEntity body) {
        if (!body.onGround()) return 0;
        var level = body.level();
        var at = BlockPos.containing(body.getX(), body.getY() - 0.2, body.getZ());
        var under = level.getBlockState(at);
        float ice = Mth.clamp((under.getFriction(level, at, body) - 0.6f) / 0.38f, 0, 1);
        var feet = level.getBlockState(body.blockPosition());
        boolean soft = under.is(net.minecraft.world.level.block.Blocks.MUD) || under.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK)
                || under.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW) || feet.is(net.minecraft.world.level.block.Blocks.SNOW);
        return Math.max(Math.max(ice, soft ? 0.5f : 0), Night.dew(body));
    }

    /**
     * What is under or around the feet to climb: the kind, then on a ladder how far the body has to turn to face the
     * wall; on stairs where it is along their way up, how high in its block, and whether it goes up or down.
     */
    private static void climbs(LivingEntity body, double dx, double dz, FloatArrayList to) {
        var level = body.level();
        if (body.onClimbable()) {
            var state = level.getBlockState(body.blockPosition());
            Direction wall = null;
            int kind = VINE;
            if (state.getBlock() instanceof LadderBlock) {
                kind = LADDER;
                wall = state.getValue(LadderBlock.FACING).getOpposite();
            } else if (state.getBlock() instanceof ScaffoldingBlock) {
                kind = SCAFFOLD;
            } else if (state.getBlock() instanceof VineBlock) {
                for (var side : Direction.Plane.HORIZONTAL) {
                    var grows = VineBlock.PROPERTY_BY_DIRECTION.get(side);
                    if (grows != null && state.getValue(grows)) wall = side;
                }
            }
            float turn = wall == null ? 0 : (float) Math.toRadians(Mth.wrapDegrees(wall.toYRot() - body.yBodyRot));
            to.addAll(FloatArrayList.of(kind, turn, 0, 0));
            return;
        }
        var state = level.getBlockState(BlockPos.containing(body.getX(), body.getY() - 0.01, body.getZ()));
        if (!body.onGround() || !(state.getBlock() instanceof StairBlock) || state.getValue(StairBlock.HALF) != Half.BOTTOM) {
            to.addAll(FloatArrayList.of(0, 0, 0, 0));
            return;
        }
        var up = state.getValue(StairBlock.FACING);
        double along = body.getX() * up.getStepX() + body.getZ() * up.getStepZ(), moves = dx * up.getStepX() + dz * up.getStepZ();
        to.addAll(FloatArrayList.of(STAIRS, (float) (along - Math.floor(along)), (float) (body.getY() - Math.floor(body.getY())), moves > 0.01 ? 1 : moves < -0.01 ? -1 : 0));
    }

    /**
     * How a blow that has just landed pushes: back and to the left. Players have their reactions for this; everyone
     * else gets the same push from Rust.
     */
    private static void knock(LivingEntity body, AbstractClientPlayer player, FloatArrayList to) {
        // One who lies in bed cannot be pushed back: the trunk would tip into the mattress and leave the legs behind.
        var source = player == null && !body.isSleeping() && body.hurtTime > 0 && body.hurtTime == body.hurtDuration - 1 ? body.getLastDamageSource() : null;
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
        float rolls = 0;
        var prone = body.getExistingData(Prone.TYPE).orElse(null);
        if (prone != null && prone.rolled() > 0) {
            float t = (body.level().getGameTime() - prone.rolled() + partial) / Prone.ROLLS;
            if (t > 0 && t < 1) rolls = prone.side() * Mth.TWO_PI * t * t * (3 - 2 * t);
        }
        // A body on its side is wider than one on its belly is thick.
        pose.translate(0, 0, 0.12f * Math.abs(Mth.sin(rolls)));
        pose.mulPose(Axis.YP.rotation(low * o.at(CRAWL + 16, partial) + rolls));
        m.head.xRot = Mth.lerp(low, m.head.xRot, o.at(CRAWL + 15, partial) + 0.6f * (float) Math.toRadians(body.getXRot()));
        m.body.yRot = Mth.lerp(low, m.body.yRot, o.at(CRAWL + 17, partial));
        // Propped on the forearms: the chest comes up off the hips, and head and shoulders with it.
        float up = o.at(CRAWL + 20, partial) * (1 - Math.abs(Mth.sin(rolls / 2)));
        if (up > 0.001f) {
            float neck = HIP * (1 - Mth.cos(up)), back = HIP * Mth.sin(up);
            m.head.y = m.body.y = Mth.lerp(low, m.body.y, neck);
            m.head.z = m.body.z = Mth.lerp(low, m.body.z, back);
            m.body.xRot = Mth.lerp(low, m.body.xRot, -up);
            for (var arm : new ModelPart[] {m.rightArm, m.leftArm}) {
                arm.y = Mth.lerp(low, arm.y, neck + 2 * Mth.cos(up));
                arm.z = Mth.lerp(low, arm.z, back - 2 * Mth.sin(up));
            }
        }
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
            leg.yRot = Mth.lerp(low, leg.yRot, o.at(CRAWL + 18 + i, partial));
            leg.zRot = Mth.lerp(low, leg.zRot, o.at(l + 1, partial));
            PartPoser.bend(leg, Mth.lerp(low, PartPoser.bendOf(leg), o.at(l + 2, partial)));
        }
        if (rolls != 0) {
            // Arms over the head, legs together.
            for (var arm : new ModelPart[] {m.rightArm, m.leftArm}) {
                arm.xRot = -2.9f;
                arm.yRot = arm.zRot = 0;
                PartPoser.bend(arm, -0.2f);
            }
            for (var leg : new ModelPart[] {m.rightLeg, m.leftLeg}) {
                leg.xRot = leg.yRot = leg.zRot = 0;
                PartPoser.bend(leg, 0);
            }
        } else if (body.isUsingItem()) {
            aim(body, m, low);
        }
    }

    /**
     * On the elbows with something in use. A bow or the like is held straight ahead where one looks, rolled on its side
     * to clear the ground, and the other hand draws to the cheek; anything else comes to the mouth.
     */
    private static void aim(LivingEntity body, HumanoidModel<?> m, float low) {
        boolean right = body.getMainArm() == HumanoidArm.RIGHT == (body.getUsedItemHand() == InteractionHand.MAIN_HAND);
        var use = body.getUseItem().getUseAnimation();
        boolean shoots = use == UseAnim.BOW || use == UseAnim.CROSSBOW || use == UseAnim.SPEAR;
        var holds = right ? m.rightArm : m.leftArm;
        var draws = right ? m.leftArm : m.rightArm;
        float side = right ? 1 : -1, look = Mth.clamp((float) Math.toRadians(body.getXRot()), -1.2f, 0.1f);
        var hand = shoots ? draws : holds;
        float inward = shoots ? -0.7f * side : 0.7f * side;
        hand.xRot = Mth.lerp(low, hand.xRot, -1.77f);
        hand.yRot = Mth.lerp(low, hand.yRot, 0);
        hand.zRot = Mth.lerp(low, hand.zRot, inward);
        PartPoser.bend(hand, Mth.lerp(low, PartPoser.bendOf(hand), -2.3f));
        if (!shoots) return;
        holds.xRot = Mth.lerp(low, holds.xRot, look - Mth.PI);
        holds.yRot = Mth.lerp(low, holds.yRot, 1.3f * side);
        holds.zRot = Mth.lerp(low, holds.zRot, 0);
        PartPoser.bend(holds, Mth.lerp(low, PartPoser.bendOf(holds), 0));
    }

    /** After every other animation: the last touch before the model is drawn. */
    public static void apply(LivingEntity body, EntityModel<?> model, PoseStack pose, float partial) {
        if (!(model instanceof HumanoidModel<?> m)) return;
        var o = moves.get(body.getId());
        if (o == null || PartPoser.drawingRagdoll()) return;
        float breath = o.at(0, partial), tilt = o.at(1, partial), lean = o.at(2, partial), side = o.at(3, partial) + tilt * 0.5f;
        m.body.zScale = 1 + breath;
        boolean sneaks = m.crouching && body instanceof AbstractClientPlayer;
        if (sneaks) stoodUp(m);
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
        // How far Minecraft has turned a player onto the belly, out of water.
        float turns = body instanceof AbstractClientPlayer && !body.isInWater() && !body.isFallFlying() ? body.getSwimAmount(partial) : 0;
        crouch(body, m, o, pose, sneaks ? 2 : 0, 1 - turns, partial);
        climb(body, m, o, pose, partial);
        float low = o.at(CRAWL, partial);
        if (low > 0.005f) crawl(body, m, o, pose, low, partial);
        if (turns > 0) overKnees(m, turns);
        Works.arms(body, m, partial);
        Works.flinch(body, m);
        Works.move(body, pose);
        pose.translate(0, o.at(19, partial) / 16, 0);
        smooth(body, m, pose, partial);
        PerchView.pose(body, m, partial);
        SwimView.pose(body, m, partial);
        ToolView.pose(body, m, partial);
        ToolView.aim(body, m, partial);
        PickView.pose(body, m, partial);
        SleepView.pose(body, m, partial);
        m.hat.copyFrom(m.head);
        if (m instanceof PlayerModel<?> p) {
            p.jacket.copyFrom(p.body);
            p.rightSleeve.copyFrom(p.rightArm);
            p.leftSleeve.copyFrom(p.leftArm);
            p.rightPants.copyFrom(p.rightLeg);
            p.leftPants.copyFrom(p.leftLeg);
        }
    }

    /**
     * On a ladder or on stairs: hands on the rungs, feet on the rungs or the steps, the hips where the legs put them.
     * The body turns to face a ladder, except for the one whose eyes are the camera, whose view must not turn.
     */
    private static void climb(LivingEntity body, HumanoidModel<?> m, Moves o, PoseStack pose, float partial) {
        float w = o.at(CLIMB, partial);
        if (w <= 0.001f) return;
        float lean = o.at(CLIMB + 1, partial) * w, lift = o.at(CLIMB + 2, partial) * w, back = o.at(CLIMB + 3, partial) * w, roll = o.at(CLIMB + 16, partial) * w;
        float arms = o.at(CLIMB + 21, partial), turn = o.now[CLIMB + 17] * w;
        var mc = Minecraft.getInstance();
        boolean eyes = body == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        pose.translate(0, -lift / 16, 0);
        if (!eyes && Math.abs(turn) > 0.001f) {
            pose.mulPose(Axis.YP.rotation(turn));
            // The head still looks where it looked.
            m.head.yRot -= turn;
        }
        for (var part : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm}) {
            around(part, lean, roll, 0);
            part.z += back;
        }
        m.body.xRot += lean;
        m.body.zRot += roll;
        m.head.zRot += roll * 0.4f;
        // A player's head follows the mouse; everyone else looks for the next rung or step.
        if (!(body instanceof AbstractClientPlayer)) {
            m.head.xRot = Mth.lerp(w, m.head.xRot, lean + o.at(CLIMB + 14, partial));
            m.head.yRot += o.at(CLIMB + 15, partial) * w;
        }
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? m.rightArm : m.leftArm;
            float a = w * arms;
            if (a > 0.001f) {
                arm.xRot = Mth.lerp(a, arm.xRot, o.at(CLIMB + 4 + i * 3, partial) + m.body.xRot);
                arm.yRot = Mth.lerp(a, arm.yRot, 0);
                arm.zRot = Mth.lerp(a, arm.zRot, o.at(CLIMB + 5 + i * 3, partial) + m.body.zRot);
                PartPoser.bend(arm, Mth.lerp(a, PartPoser.bendOf(arm), -o.at(CLIMB + 6 + i * 3, partial)));
            }
            var leg = i == 0 ? m.rightLeg : m.leftLeg;
            leg.z += back;
            leg.xRot = Mth.lerp(w, leg.xRot, o.at(CLIMB + 10 + i * 2, partial));
            leg.yRot *= 1 - w;
            leg.zRot *= 1 - w;
            PartPoser.bend(leg, Mth.lerp(w, PartPoser.bendOf(leg), o.at(CLIMB + 11 + i * 2, partial)));
        }
    }

    /** First person: how far the eyes sink with each pull up a ladder or step onto a stair, in blocks. */
    private static float climbBob(Moves o, float partial) {
        return o.at(CLIMB, partial) * o.at(CLIMB + 18, partial) / 16;
    }

    /** Takes Minecraft's own sneaking off again, so that there is only one. */
    private static void stoodUp(HumanoidModel<?> m) {
        m.body.xRot -= 0.5f;
        m.head.y -= 4.2f;
        m.body.y -= 3.2f;
        m.rightArm.y -= 3.2f;
        m.leftArm.y -= 3.2f;
        for (var leg : new ModelPart[] {m.rightLeg, m.leftLeg}) {
            leg.y -= 0.2f;
            leg.z -= 4;
        }
    }

    /** On the way between the knees and the belly, over hands and knees. */
    private static void overKnees(HumanoidModel<?> m, float turns) {
        float bent = 4 * turns * (1 - turns);
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? m.rightArm : m.leftArm;
            arm.xRot = Mth.lerp(bent, arm.xRot, -1.7f);
            PartPoser.bend(arm, Mth.lerp(bent, PartPoser.bendOf(arm), -0.6f));
            var leg = i == 0 ? m.rightLeg : m.leftLeg;
            leg.xRot = Mth.lerp(bent, leg.xRot, -0.6f);
            PartPoser.bend(leg, Mth.lerp(bent, PartPoser.bendOf(leg), 1.5f));
        }
    }

    /**
     * Low on the legs. Minecraft draws whoever sneaks {@code sunk} pixels further down, so that much less is done here
     * and the feet stay on the ground.
     */
    private static void crouch(LivingEntity body, HumanoidModel<?> m, Moves o, PoseStack pose, float sunk, float keeps, float partial) {
        float w = o.at(CROUCH, partial) * keeps, drop = o.at(CROUCH + 1, partial) * keeps;
        if (w <= 0.001f && sunk == 0) return;
        float lean = o.at(CROUCH + 2, partial) * keeps, back = o.at(CROUCH + 3, partial) * keeps, tilt = o.at(CROUCH + 5, partial), reach = o.at(CROUCH + 10, partial) * keeps, out = o.at(CROUCH + 11, partial);
        m.head.xRot += 0.45f * reach;
        for (var part : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm}) {
            around(part, lean, tilt, 0);
            part.y += drop - sunk;
            part.z += back;
        }
        m.body.xRot += lean;
        m.body.zRot += tilt;
        m.head.zRot += tilt * 0.4f;
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? m.rightArm : m.leftArm;
            arm.xRot = Mth.lerp(reach, arm.xRot, -0.45f);
            arm.zRot += (i == 0 ? out : -out) * keeps;
            PartPoser.bend(arm, Mth.lerp(reach, PartPoser.bendOf(arm), -0.5f));
            var leg = i == 0 ? m.rightLeg : m.leftLeg;
            leg.y = HIP + drop - sunk;
            leg.z = back;
            leg.xRot = Mth.lerp(w, leg.xRot, o.at(CROUCH + 6 + i * 2, partial));
            leg.yRot *= 1 - w;
            PartPoser.bend(leg, Mth.lerp(w, PartPoser.bendOf(leg), o.at(CROUCH + 7 + i * 2, partial)));
        }
        float angle = o.rolled(partial);
        var mc = Minecraft.getInstance();
        if (angle != 0 && !(body == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson())) tumble(m, pose, angle, sunk);
    }

    /**
     * Once around, forward and a little over one shoulder, about the middle of the tucked body, which goes up and down
     * just so much that its lowest point stays on the ground.
     */
    private static void tumble(HumanoidModel<?> m, PoseStack pose, float angle, float sunk) {
        var leg = m.rightLeg;
        float thigh = leg.xRot, shin = thigh + PartPoser.bendOf(leg), knee = leg.y + HIP / 2 * Mth.cos(thigh), ahead = leg.z + HIP / 2 * Mth.sin(thigh);
        // Head, neck, hips, knees and feet: down, back, and how thick the body is there.
        float[][] points = {
                {m.head.y - 4 * Mth.cos(m.head.xRot), m.head.z - 4 * Mth.sin(m.head.xRot), 4.5f}, {m.head.y, m.head.z, 2},
                {leg.y, leg.z, 2.5f}, {knee, ahead, 2}, {knee + HIP / 2 * Mth.cos(shin), ahead + HIP / 2 * Mth.sin(shin), 0}};
        float down = 0, back = 0, lowest = -100;
        for (var p : points) {
            down += p[0] / points.length;
            back += p[1] / points.length;
        }
        for (var p : points) lowest = Math.max(lowest, down + (p[0] - down) * Mth.cos(angle) - (p[1] - back) * Mth.sin(angle) + p[2]);
        pose.mulPose(Axis.YP.rotation(0.35f * Mth.sin(angle / 2)));
        pose.translate(0, (down - (lowest - (24 - sunk))) / 16, back / 16);
        pose.mulPose(Axis.XP.rotation(angle));
        pose.translate(0, -down / 16, -back / 16);
    }

    /** How far around someone is in a roll after a hard landing, in radians, 0 outside one. */
    static float rolled(LivingEntity body, float partial) {
        var o = moves.get(body.getId());
        return o == null ? 0 : o.rolled(partial);
    }

    /** How far down the head of someone crouching has come, in pixels, and how far back, for what is drawn over it. */
    static float[] crouched(LivingEntity body) {
        var o = moves.get(body.getId());
        if (o == null) return new float[] {3, 0};
        float lean = o.now[CROUCH + 2];
        return new float[] {o.now[CROUCH + 1] + HIP * (1 - Mth.cos(lean)) - 2, o.now[CROUCH + 3] - HIP * Mth.sin(lean)};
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

    static void around(ModelPart part, float lean, float side, float shift) {
        float y = part.y - HIP, up = y * Mth.cos(lean) - part.z * Mth.sin(lean);
        part.z = y * Mth.sin(lean) + part.z * Mth.cos(lean);
        part.y = part.x * Mth.sin(side) + up * Mth.cos(side) + HIP;
        part.x = part.x * Mth.cos(side) - up * Mth.sin(side) + shift;
    }

    /** How far a body is down on its belly, 0 to 1. */
    static float crawling(LivingEntity body, float partial) {
        var o = moves.get(body.getId());
        return o == null ? 0 : o.at(CRAWL, partial);
    }

    /** How far a hand is at a wound or a wall, 0 to 1. */
    static float holding(LivingEntity body, float partial) {
        var o = moves.get(body.getId());
        return o == null ? 0 : o.at(20, partial);
    }

    /** First person: how the head tilts, in radians, and sinks after a landing, in blocks. Never up or down: the cross-hair must stay true. */
    static float[] head(LivingEntity body, float partial) {
        var o = moves.get(body.getId());
        return o == null ? new float[2] : new float[] {o.at(3, partial) + o.at(6, partial), -o.at(24, partial) / 16 - climbBob(o, partial)};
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
