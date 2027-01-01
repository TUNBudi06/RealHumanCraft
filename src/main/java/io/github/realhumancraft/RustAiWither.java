package io.github.realhumancraft;

import io.github.realhumancraft.RustAi.Brain;
import io.github.realhumancraft.mixin.WitherAccessor;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.phys.Vec3;

/**
 * The wither: whom it goes after, its three heads and its flight are decided in Rust (boss.rs). Two goals of ours stand
 * where the game's target and attack goals did, so that priorities stay as they were, and mixin/WitherMixin puts the
 * side heads and the flight in place. Its wandering and looking about stay the game's goals. The spawn charge, the
 * explosion, broken blocks, healing, the boss bar and its death are not touched.
 */
public final class RustAiWither {
    static final class Wither {
        /** As the goals they stand in for hold them. */
        private double seen, attack = -1, struck, unseen;
        private int stamp;
        private boolean logged;
        /** For the tests: so many of the next questions fail. */
        int failing;
    }

    private static double[] ask(Wither mind, int question, double... numbers) {
        if (mind.failing > 0) {
            mind.failing--;
            throw new IllegalStateException("made to fail by a test");
        }
        return RustAiBoss.ask(question, numbers);
    }

    /** It stays Rust's: what is held for it starts over, and Rust is asked again on a later tick. */
    private static void failed(Mob mob, Wither mind, RuntimeException e) {
        // Rust is only resting: everything waits as it is.
        if (e instanceof Engine.Waits) return;
        mind.seen = mind.struck = mind.unseen = 0;
        mind.attack = -1;
        if (mind.logged) return;
        mind.logged = true;
        RealHumanCraft.LOG.warn("Rust AI failed for {} at {}, it is asked again: {}", RustAi.id(mob.getType()), mob.blockPosition(), e.toString());
    }

    private static final TargetingConditions STRUCK = TargetingConditions.forCombat().ignoreLineOfSight().ignoreInvisibilityTesting();
    private static final java.util.function.Predicate<LivingEntity> PREY = e -> !e.getType().is(EntityTypeTags.WITHER_FRIENDS) && e.attackable();
    /** The side heads' own reach. */
    private static final TargetingConditions NEAR = TargetingConditions.forCombat().range(20).selector(PREY);

    /** A goal of ours, removed again when the game's come back. */
    private abstract static class Hand extends Goal {
        final WitherBoss mob;
        final Wither mind;

        Hand(WitherBoss mob, Wither mind, Flag... flags) {
            this.mob = mob;
            this.mind = mind;
            setFlags(flags.length == 1 ? EnumSet.of(flags[0]) : EnumSet.of(flags[0], flags[1]));
        }

        boolean idle() {
            return RustAi.restrained(mob);
        }
    }

    static void adopt(Mob z, Brain brain) {
        var mob = (WitherBoss) z;
        var mind = new Wither();
        brain.wither = mind;
        mind.stamp = z.getLastHurtByMobTimestamp();
        strip(z, brain);
        z.targetSelector.addGoal(1, new Targets(mob, mind));
        z.goalSelector.addGoal(2, new Shoots(mob, mind));
    }

    /** The goals taken over; those of other mods stay. Stopping a target goal forgets the target, so it is put back. */
    static void strip(Mob z, Brain brain) {
        var target = z.getTarget();
        boolean took = false;
        for (var selector : List.of(z.goalSelector, z.targetSelector)) {
            var taken = selector.getAvailableGoals().stream().filter(g -> ours(g.getGoal())).toList();
            if (taken.isEmpty()) continue;
            (selector == z.goalSelector ? brain.goals : brain.targets).addAll(taken);
            selector.removeAllGoals(RustAiWither::ours);
            took = true;
        }
        if (took) z.setTarget(target);
    }

    private static boolean ours(Goal g) {
        var c = g.getClass();
        return c == RangedAttackGoal.class || c == HurtByTargetGoal.class || c == NearestAttackableTargetGoal.class;
    }

    static void stop(Mob z) {
        z.goalSelector.removeAllGoals(g -> g instanceof Hand);
        z.targetSelector.removeAllGoals(g -> g instanceof Hand);
    }

    /** In HurtByTargetGoal's and NearestAttackableTargetGoal's place; it decides in canUse and so never runs. */
    private static final class Targets extends Hand {
        Targets(WitherBoss mob, Wither mind) {
            super(mob, mind, Flag.TARGET);
        }

        @Override
        public boolean canUse() {
            if (idle()) return false;
            try {
                choose();
            } catch (RuntimeException e) {
                failed(mob, mind, e);
            }
            return false;
        }

        private void choose() {
            var target = mob.getTarget();
            double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
            boolean valid = target != null && mob.canAttack(target) && target.level() == mob.level() && mob.distanceToSqr(target) <= range * range
                    && (mob.getTeam() == null || target.getTeam() != mob.getTeam());
            var by = mob.getLastHurtByMob();
            boolean fresh = mob.getLastHurtByMobTimestamp() != mind.stamp && by != null && STRUCK.test(mob, by);
            LivingEntity nearest = valid ? null : mob.level().getNearestEntity(
                    mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(range, 4, range)),
                    TargetingConditions.forCombat().range(range).selector(PREY), mob, mob.getX(), mob.getEyeY(), mob.getZ());
            var o = ask(mind, RustAiBoss.TARGET, mind.struck, mind.unseen, fresh ? 1 : 0, valid ? 1 : 0,
                    mind.struck != 0 && target != null && mob.getSensing().hasLineOfSight(target) ? 1 : 0, nearest != null ? 1 : 0);
            int choice = (int) o[0];
            mind.struck = o[1];
            mind.unseen = o[2];
            if (choice == 1) {
                mind.stamp = mob.getLastHurtByMobTimestamp();
                mob.setTarget(by);
            } else if (choice == 2) mob.setTarget(nearest);
            else if (choice == 3 && target != null) mob.setTarget(null);
        }
    }

    /** In RangedAttackGoal's place: the middle head's skulls, and closing in until they can be thrown. */
    private static final class Shoots extends Hand {
        private LivingEntity target;

        Shoots(WitherBoss mob, Wither mind) {
            super(mob, mind, Flag.MOVE, Flag.LOOK);
        }

        @Override
        public boolean canUse() {
            var who = mob.getTarget();
            if (idle() || who == null || !who.isAlive()) return false;
            target = who;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() || !idle() && target.isAlive() && !mob.getNavigation().isDone();
        }

        @Override
        public void stop() {
            target = null;
            mind.seen = 0;
            mind.attack = -1;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            try {
                double far = mob.distanceToSqr(target.getX(), target.getY(), target.getZ());
                var o = ask(mind, RustAiBoss.RANGED, far, mob.getSensing().hasLineOfSight(target) ? 1 : 0, mind.seen, mind.attack);
                mind.seen = o[0];
                mind.attack = o[1];
                if (o[2] != 0) mob.getNavigation().stop();
                else mob.getNavigation().moveTo(target, 1);
                mob.getLookControl().setLookAt(target, 30, 30);
                if (o[3] != 0) mob.performRangedAttack(target, 1);
            } catch (RuntimeException e) {
                failed(mob, mind, e);
            }
        }
    }

    private static Wither of(WitherBoss mob) {
        var brain = mob.level().isClientSide ? null : RustAi.BRAINS.get(mob);
        return brain == null ? null : brain.wither;
    }

    /** Whether the side heads are decided here; asked by the mixin. */
    public static boolean runs(WitherBoss mob) {
        return of(mob) != null;
    }

    /** The side heads' turn, with the game's own timers, so that a switch either way keeps them. */
    public static void heads(WitherBoss mob) {
        var mind = of(mob);
        if (mind == null) return;
        try {
            var hands = (WitherAccessor) mob;
            int[] next = hands.rhc$next(), idle = hands.rhc$idle();
            var random = mob.getRandom();
            var difficulty = mob.level().getDifficulty().getId();
            for (int side = 0; side < 2; side++) {
                if (mob.tickCount < next[side]) continue;
                int id = mob.getAlternativeTarget(side + 1);
                var who = id > 0 && mob.level().getEntity(id) instanceof LivingEntity e ? e : null;
                boolean shootable = who != null && mob.canAttack(who) && mob.distanceToSqr(who) <= 900 && mob.hasLineOfSight(who);
                var o = ask(mind, RustAiBoss.HEAD, mob.tickCount, idle[side], difficulty >= 2 ? 1 : 0, id > 0 ? 1 : 0, shootable ? 1 : 0, random.nextInt(10), random.nextInt(20));
                next[side] = (int) o[0];
                idle[side] = (int) o[1];
                if (o[2] != 0) {
                    hands.rhc$skull(side + 2, mob.getX() - 10 + random.nextDouble() * 20, mob.getY() - 5 + random.nextDouble() * 10, mob.getZ() - 10 + random.nextDouble() * 20, true);
                }
                if (o[3] != 0) hands.rhc$skullAt(side + 2, who);
                if (o[4] != 0) mob.setAlternativeTarget(side + 1, 0);
                if (o[5] != 0) {
                    var about = mob.level().getNearbyEntities(LivingEntity.class, NEAR, mob, mob.getBoundingBox().inflate(20, 8, 20));
                    if (!about.isEmpty()) mob.setAlternativeTarget(side + 1, about.get(random.nextInt(about.size())).getId());
                }
            }
        } catch (RuntimeException e) {
            failed(mob, mind, e);
        }
    }

    /** The velocity it flies at; the game's own unless Rust runs it and it has a target. */
    public static Vec3 flight(WitherBoss mob, Vec3 vanilla) {
        var mind = of(mob);
        if (mind == null) return vanilla;
        int id = mob.getAlternativeTarget(0);
        var who = id > 0 ? mob.level().getEntity(id) : null;
        if (who == null) return vanilla;
        try {
            var v = mob.getDeltaMovement();
            var o = ask(mind, RustAiBoss.FLIGHT, v.x, v.y, v.z, mob.getX(), mob.getY(), mob.getZ(), who.getX(), who.getY(), who.getZ(), mob.isPowered() ? 1 : 0);
            return new Vec3(o[0], o[1], o[2]);
        } catch (RuntimeException e) {
            failed(mob, mind, e);
            // Not the game's flight towards it: only the drag it has with nobody to fly to.
            return mob.getDeltaMovement().multiply(1, 0.6, 1);
        }
    }
}
