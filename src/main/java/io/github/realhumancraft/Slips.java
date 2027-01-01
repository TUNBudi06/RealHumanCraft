package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;

/**
 * Losing one's hold on a ladder and one's footing on stairs, for everyone who has a body: people hang by one hand
 * first, cows and slimes can't hold on to rungs at all. Rust decides (native/motion/src/slip.rs); this only says what
 * the body is and where, and carries the answer out.
 */
final class Slips {
    /** Must match native/motion/src/slip.rs. */
    private static final int IN = 18, OUT = 4;
    private static final float ON_LADDER = 1, ON_STAIRS = 2;
    private static final int PERSON = 0, FOUR_LEGS = 1, CLIMBER = 2, LIMBLESS = 3, FLIER = 4;
    private static final int NOTHING = 0, HANGS = 1, HOLDS_AGAIN = 2, FALLS = 3, TRIPS = 4;
    /** Ticks between looks at someone who climbs or walks stairs, and after a fall before the next. */
    private static final int EVERY = 5, AFTER = 60;
    /** Key in the state that tells everyone's clients about the hand that holds: 1 right, -1 left. */
    static final String HANG = "vital.hang";
    /** Deepest drop under the feet worth counting. */
    private static final int DEEPEST = 8;

    private static final ByteBuffer NUMBERS = Engine.buffer(IN);
    /** When each hanging body began to hang, and when each fell last. */
    private static final Map<LivingEntity, Integer> HUNG = new WeakHashMap<>(), FELL = new WeakHashMap<>();
    /** The tests make every roll of their own bodies come out as this, from 0 to 1. */
    static final Map<LivingEntity, Float> ROLLS = new WeakHashMap<>();

    static void tick(MinecraftServer server) {
        if (!ServerConfig.TUMBLES.get() || !Engine.Part.BODIES.ready()) return;
        for (var level : server.getAllLevels()) {
            for (var body : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(LivingEntity.class), Slips::may)) {
                boolean hangs = HUNG.containsKey(body);
                if (!hangs && (server.getTickCount() + body.getId()) % EVERY != 0) continue;
                look(body, hangs ? 1f / 20 : EVERY / 20f);
            }
        }
        HUNG.keySet().removeIf(body -> {
            if (body.isAlive() && body.onClimbable() && !body.isRemoved()) return false;
            letGo(body);
            return true;
        });
    }

    private static boolean may(LivingEntity body) {
        return body.isAlive() && !body.isSpectator() && !body.isPassenger() && !(body instanceof Player p && p.getAbilities().flying)
                && (body.onClimbable() || body.onGround() && stairs(body) != null) && Anatomy.of(body) != null && !Vitals.limp(body);
    }

    /** The stair block under the feet, if they are on its low half. */
    private static Direction stairs(LivingEntity body) {
        var state = body.level().getBlockState(BlockPos.containing(body.getX(), body.getY() - 0.01, body.getZ()));
        return state.getBlock() instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM ? state.getValue(StairBlock.FACING) : null;
    }

    private static int shape(LivingEntity body) {
        if (body instanceof Player || body instanceof AbstractVillager || Gait.likePerson(body)) return PERSON;
        if (body instanceof Spider) return CLIMBER;
        if (body instanceof FlyingMob || body instanceof FlyingAnimal || body instanceof Vex || body instanceof WitherBoss) return FLIER;
        var made = Bodies.of(body);
        return made == Bodies.Kind.SLIME || made == Bodies.Kind.FLAME ? LIMBLESS : FOUR_LEGS;
    }

    private static float grip(LivingEntity body, HumanoidArm arm) {
        return Vitals.armLost(body, arm) ? 0 : 1 - Vitals.limp(body, arm == HumanoidArm.RIGHT ? "right" : "left");
    }

    /** Blocks of air under the feet, up to DEEPEST. */
    private static int drop(LivingEntity body) {
        var level = body.level();
        var at = body.blockPosition();
        for (int down = 0; down < DEEPEST; down++) {
            var below = at.below(down + 1);
            var state = level.getBlockState(below);
            // The rungs below are no floor.
            if (!state.is(net.minecraft.tags.BlockTags.CLIMBABLE) && !state.getCollisionShape(level, below).isEmpty()) return down;
        }
        return DEEPEST;
    }

    private static void look(LivingEntity body, float seconds) {
        boolean ladder = body.onClimbable();
        Direction up = ladder ? null : stairs(body);
        if (FELL.containsKey(body) && body.tickCount - FELL.get(body) < AFTER && body.tickCount >= FELL.get(body)) return;
        var random = body.getRandom();
        Float roll = ROLLS.get(body);
        Vec3 v = Orders.speed(body).scale(0.05);
        float way = 0;
        if (up != null) {
            double along = v.x * up.getStepX() + v.z * up.getStepZ();
            way = along < -0.01 ? 1 : along > 0.01 ? -1 : 0;
        }
        var gait = Gait.of(body);
        Integer since = HUNG.get(body);
        float hang = Vitals.get(body, HANG);
        float hanging = since == null ? 0 : Math.signum(hang == 0 ? 1 : hang) * Math.max(0.05f, (body.tickCount - since) / 20f);
        boolean fresh = body.hurtTime > 0 && body.hurtTime == body.hurtDuration - 1;
        var f = NUMBERS.asFloatBuffer();
        f.put(ladder ? ON_LADDER : ON_STAIRS).put(shape(body)).put((float) v.y).put((float) v.horizontalDistance()).put(way)
                .put(grip(body, HumanoidArm.RIGHT)).put(grip(body, HumanoidArm.LEFT))
                .put(gait == null ? 0 : Math.max(gait.right(), gait.left())).put(Math.min(1, Vitals.get(body, "vital.weak") + Vitals.get(body, "vital.oxygen")))
                .put(body instanceof Zombie || Bodies.of(body) == Bodies.Kind.UNDEAD ? 1 : 0).put(body.isInWaterRainOrBubble() ? 1 : 0)
                .put(fresh ? 0.5f : 0).put(ladder ? drop(body) : 0).put(body.level().getMaxLocalRawBrightness(body.blockPosition()) < 6 ? 1 : 0)
                .put(hanging).put(roll != null ? roll : random.nextFloat()).put(seconds).put(roll != null ? roll : random.nextFloat());
        int written = NativeEngine.bodySlip(NUMBERS);
        if (written != OUT) {
            Engine.Part.BODIES.failed(written);
            return;
        }
        var o = NUMBERS.asFloatBuffer();
        int answer = (int) o.get(0);
        switch (answer) {
            case HANGS -> hang(body, o.get(1));
            case HOLDS_AGAIN -> {
                if (HUNG.remove(body) != null) letGo(body);
            }
            case FALLS -> off(body, o.get(2));
            case TRIPS -> trip(body, up, o.get(3));
            default -> {}
        }
    }

    private static void hang(LivingEntity body, float hand) {
        HUNG.put(body, body.tickCount);
        mark(body, hand >= 0 ? 1 : -1);
        Vitals.react(body, hand >= 0 ? "hit_left_arm" : "hit_right_arm");
    }

    /** Both hands are on the rungs again, or the ladder is left. */
    private static void letGo(LivingEntity body) {
        mark(body, 0);
    }

    private static void mark(LivingEntity body, float hand) {
        var state = Injuries.of(body);
        if ((hand == 0) == !state.containsKey(HANG)) return;
        var after = Injuries.copy(state);
        if (hand == 0) after.remove(HANG);
        else after.put(HANG, hand);
        body.setData(Injuries.STATE, after);
        Net.now(body);
    }

    /** Away from the wall, clear of the rungs, and down. */
    private static void off(LivingEntity body, float push) {
        HUNG.remove(body);
        letGo(body);
        FELL.put(body, body.tickCount);
        var state = body.level().getBlockState(body.blockPosition());
        Direction away = state.getBlock() instanceof LadderBlock ? state.getValue(LadderBlock.FACING) : Direction.fromYRot(body.getYRot() + 180);
        var out = Vec3.atBottomCenterOf(body.blockPosition()).add(away.getStepX() * 0.75, 0, away.getStepZ() * 0.75);
        var level = body.level();
        var to = BlockPos.containing(out);
        if (level.getBlockState(to).getCollisionShape(level, to).isEmpty() && level.getBlockState(to.above()).getCollisionShape(level, to.above()).isEmpty()) {
            body.setPos(out.x, body.getY(), out.z);
        }
        var speed = new Vec3(away.getStepX() * push, -0.05, away.getStepZ() * push);
        body.setDeltaMovement(speed);
        body.hurtMarked = true;
        Tumbles.fall(body, DeathPayload.Manner.LIMP, speed, Orders.Act.FLAIL, "");
    }

    /** Headlong down the stairs, or onto the steps in front when going up. */
    private static void trip(LivingEntity body, Direction up, float along) {
        if (up == null) return;
        FELL.put(body, body.tickCount);
        var v = Orders.speed(body);
        double ahead = v.x * up.getStepX() + v.z * up.getStepZ();
        Direction way = ahead < 0 ? up.getOpposite() : up;
        var speed = new Vec3(way.getStepX() * along, 0.05, way.getStepZ() * along);
        Tumbles.fall(body, DeathPayload.Manner.TRIP, speed, Orders.Act.GUARD, "");
    }

    static boolean hangs(LivingEntity body) {
        return HUNG.containsKey(body);
    }

    static void clear() {
        HUNG.clear();
        FELL.clear();
    }

    private Slips() {}
}
