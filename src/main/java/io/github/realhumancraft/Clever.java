package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.phys.Vec3;

/**
 * Armed skeletons, piglins and illagers that fight with their wits. native/mind/src/melee.rs decides for all of them at
 * once; this tells it what goes on, moves them as it says and keeps their blows back while it isn't their turn.
 */
final class Clever {
    /** Numbers per mob in and out, and the acts; must match native/mind/src/melee.rs. */
    private static final int IN = 14, OUT = 3, ENGAGE = 0, GUARD = 1, RING = 3, FLEE = 4;
    private static final int EVERY = 2;
    private static final double NEAR = 16;

    static final class Plan {
        int act = ENGAGE;
        Vec3 goal = Vec3.ZERO;
        long struck = -100;
    }

    private static final Map<Mob, Plan> PLANS = new WeakHashMap<>();
    private static ByteBuffer in = Engine.buffer(IN * 64), out = Engine.buffer(OUT * 64);
    /** What the last think took, for the tests. */
    static long nanos;

    static void clear() {
        PLANS.clear();
    }

    /** Fights up close and can learn how. */
    private static boolean kind(Mob mob) {
        return mob instanceof AbstractSkeleton || mob instanceof AbstractPiglin || mob instanceof AbstractIllager && !(mob instanceof SpellcasterIllager);
    }

    /** Called for every entity that joins a level on the server. */
    static void join(net.minecraft.world.entity.Entity e) {
        if (e instanceof PathfinderMob mob && kind(mob)) {
            var plan = new Plan();
            PLANS.put(mob, plan);
            mob.goalSelector.addGoal(0, new Steer(mob, plan));
        }
    }

    private static boolean thinks(Mob mob) {
        return ServerConfig.CLEVER.get() && Fighting.enabled() && !mob.isNoAi() && mob.isAlive() && !mob.isBaby() && !mob.isPassenger()
                && !Vitals.down(mob) && !Vitals.out(mob) && Fighting.Arm.of(mob.getMainHandItem()) != Fighting.Arm.BOW;
    }

    /** The goal added here, which stays with a mob that Rust runs. */
    static boolean ours(Goal goal) {
        return goal instanceof Steer;
    }

    /** Whether it holds its blow back now. */
    static boolean waits(Mob mob) {
        var plan = PLANS.get(mob);
        return plan != null && plan.act != ENGAGE && thinks(mob);
    }

    /** How good someone is at it, 0 to 1: their own, from who they are, on top of what their kind knows. */
    private static float own(Mob mob, int which, float kind) {
        long mixed = (mob.getUUID().getLeastSignificantBits() ^ mob.getUUID().getMostSignificantBits() >>> which * 7) * 0x9E3779B97F4A7C15L;
        return Math.clamp(kind + (mixed >>> 40) / (float) (1 << 24) * 0.4f - 0.2f, 0, 1);
    }

    /** Who flees or gives up sooner; see melee.rs. */
    static float courage(Mob mob) {
        return own(mob, 2, mob instanceof PiglinBrute ? 1 : mob instanceof Vindicator ? 0.8f : 0.55f);
    }

    static float skill(Mob mob) {
        float kind = mob instanceof PiglinBrute ? 0.85f : mob instanceof Vindicator ? 0.7f : mob instanceof AbstractSkeleton ? 0.45f : 0.55f;
        var difficulty = mob.level().getDifficulty();
        return own(mob, 1, kind) * (difficulty == Difficulty.HARD ? 1 : difficulty == Difficulty.NORMAL ? 0.8f : 0.55f);
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % EVERY == 0) think(PLANS.keySet());
    }

    /** One think of all of them. */
    static void think(Iterable<Mob> mobs) {
        long start = System.nanoTime();
        List<Mob> fighting = new ArrayList<>();
        for (var mob : mobs) {
            if (mob == null) continue;
            var target = mob.getTarget();
            var plan = PLANS.get(mob);
            if (plan == null) continue;
            if (target != null && target.isAlive() && !mob.isRemoved() && target.level() == mob.level() && mob.distanceToSqr(target) < NEAR * NEAR && thinks(mob)) fighting.add(mob);
            else act(mob, plan, ENGAGE, Vec3.ZERO);
        }
        if (fighting.isEmpty()) return;
        if (in.capacity() < fighting.size() * IN * 4) {
            in = Engine.buffer(fighting.size() * IN * 2);
            out = Engine.buffer(fighting.size() * OUT * 2);
        }
        var f = in.asFloatBuffer();
        for (var mob : fighting) {
            var target = mob.getTarget();
            var plan = PLANS.get(mob);
            var theirs = Fighting.of(target);
            float does = 0, ticks = 0, seed = 0;
            if (theirs != null) {
                int move = (int) theirs.numbers[Fighting.MOVE];
                ticks = theirs.time();
                seed = theirs.numbers[Fighting.SEED];
                var l = theirs.lengths();
                if (move == Fighting.RECOIL) does = 3;
                else if (move < Fighting.GUARD || move == Fighting.RIPOSTE) does = ticks < l[0] ? 1 : ticks < l[0] + l[1] ? 2 : 3;
            }
            var mine = Fighting.of(mob);
            float busy = mine == null ? 0 : mine.numbers[Fighting.MOVE] == Fighting.GUARD ? 2 : 1;
            long now = mob.level().getGameTime();
            if (busy == 1) plan.struck = now;
            float roll = (float) ((own(mob, 3, 0.5f) * 7.31 + seed * 13.7) % 1);
            f.put((float) mob.getX()).put((float) mob.getZ()).put((float) target.getX()).put((float) target.getZ()).put((float) Math.toRadians(target.yHeadRot))
                    .put(skill(mob)).put(courage(mob)).put(Health.condition(mob))
                    .put(roll).put(does).put(ticks).put(busy).put(Math.min(100, now - plan.struck)).put(target.getId());
        }
        int written = NativeEngine.mindMelee(in, fighting.size() * IN, out, fighting.size() * OUT);
        if (written != fighting.size() * OUT) {
            Engine.Part.MIND.failed(written);
            return;
        }
        var o = out.asFloatBuffer();
        for (int i = 0; i < fighting.size(); i++) {
            var mob = fighting.get(i);
            act(mob, PLANS.get(mob), (int) o.get(i * OUT), new Vec3(o.get(i * OUT + 1), mob.getY(), o.get(i * OUT + 2)));
        }
        nanos = System.nanoTime() - start;
    }

    private static void act(Mob mob, Plan plan, int act, Vec3 goal) {
        if (act == GUARD && Fighting.of(mob) == null) {
            // Only the best of them time it as a parry; the rest hold it there.
            Fighting.block(mob, skill(mob) > 0.65f && mob.getRandom().nextFloat() < 0.2f);
        } else if (act != GUARD && plan.act == GUARD) {
            Fighting.lower(mob);
        }
        plan.act = act;
        plan.goal = goal;
    }

    /** Over the game's own attack goal while this mob is not to go in: facing its foe, never over an edge or into lava. */
    private static final class Steer extends Goal {
        private final PathfinderMob mob;
        private final Plan plan;

        Steer(PathfinderMob mob, Plan plan) {
            this.mob = mob;
            this.plan = plan;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return plan.act != ENGAGE && mob.getTarget() != null && thinks(mob);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            mob.getNavigation().stop();
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
            mob.getMoveControl().strafe(0, 0);
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;
            if (!Engine.Part.MIND.ready()) {
                mob.getNavigation().stop();
                mob.getMoveControl().strafe(0, 0);
                return;
            }
            // Piglins walk by their brain.
            mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            if (plan.act == FLEE) {
                if (mob.getNavigation().isDone() && hiding(target) instanceof Vec3 to) mob.getNavigation().moveTo(to.x, to.y, to.z, 1.1);
                return;
            }
            float yaw = (float) Math.toDegrees(Math.atan2(-(target.getX() - mob.getX()), target.getZ() - mob.getZ()));
            mob.setYRot(yaw);
            mob.yBodyRot = mob.yHeadRot = yaw;
            mob.getLookControl().setLookAt(target);
            var to = plan.goal.subtract(mob.position()).multiply(1, 0, 1);
            if (to.lengthSqr() < 0.1) {
                mob.getMoveControl().strafe(0, 0);
                return;
            }
            to = to.normalize();
            double sin = Math.sin(Math.toRadians(yaw)), cos = Math.cos(Math.toRadians(yaw));
            // The game refuses a sidestep to where there is nothing to stand on.
            mob.getMoveControl().strafe((float) (-sin * to.x + cos * to.z), (float) (cos * to.x + sin * to.z));
        }

        /** A spot away from the foe, out of their sight if there is one. */
        private Vec3 hiding(LivingEntity target) {
            Vec3 some = null;
            for (int i = 0; i < 6; i++) {
                var spot = LandRandomPos.getPosAway(mob, 12, 5, target.position());
                if (spot == null) continue;
                some = spot;
                var sight = mob.level().clip(new net.minecraft.world.level.ClipContext(target.getEyePosition(), spot.add(0, 1.5, 0),
                        net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, target));
                if (sight.getType() != net.minecraft.world.phys.HitResult.Type.MISS) return spot;
            }
            return some;
        }
    }

    private Clever() {}
}
