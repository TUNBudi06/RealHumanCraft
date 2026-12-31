package io.github.realhumancraft;

import io.github.realhumancraft.RustAi.Brain;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.phys.Vec3;

/**
 * Zoglins, hoglins and piglin brutes have a brain: its senses and its memories go on (mixin/BrainMixin keeps its
 * behaviours still), and Rust's side decides from them. Also the game's goals that serve as hands for spells and lids.
 */
final class RustAiBrutes {
    static boolean is(Mob z) {
        return z instanceof Zoglin || z instanceof Hoglin || z instanceof PiglinBrute;
    }

    /** What its brain was in the middle of is broken off. */
    @SuppressWarnings("unchecked")
    static void hush(Mob z) {
        ((net.minecraft.world.entity.ai.Brain<Mob>) z.getBrain()).stopAll((ServerLevel) z.level(), z);
        z.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
    }

    /** Where it wants to go, and whom it is after, by the rules of the kind's own behaviours. */
    static Vec3 decide(ServerLevel level, Mob z, Brain brain, long now) {
        var mind = z.getBrain();
        var target = z.getTarget();
        if (target != null && (!target.isAlive() || target.level() != level || !z.canAttack(target))) RustAi.aim(z, target = null);
        brain.speed = 1;
        if (z instanceof PiglinBrute brute) {
            var angry = BehaviorUtils.getLivingEntityFromUUIDMemory(brute, MemoryModuleType.ANGRY_AT);
            if (angry.isPresent() && !angry.get().isAlive()) mind.eraseMemory(MemoryModuleType.ANGRY_AT);
            var best = angry.filter(a -> Sensor.isEntityAttackableIgnoringLineOfSight(brute, a))
                    .or(() -> mind.getMemory(MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER).filter(p -> p.closerThan(brute, 12)).map(p -> (LivingEntity) p))
                    .or(() -> mind.getMemory(MemoryModuleType.NEAREST_VISIBLE_NEMESIS).map(n -> (LivingEntity) n)).orElse(null);
            if (best != target) RustAi.aim(z, target = best);
            if (target != null) return chase(brain, target);
            brain.speed = 0.6;
            if (brain.order == null && z.getRandom().nextInt(60) == 0) wander(level, brute, brain, now);
        } else if (z instanceof Zoglin zoglin) {
            if (target == null) {
                target = mind.getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES).orElse(NearestVisibleLivingEntities.empty())
                        .findClosest(e -> !(e instanceof Zoglin) && !(e instanceof net.minecraft.world.entity.monster.Creeper) && Sensor.isEntityAttackable(zoglin, e)).orElse(null);
                if (target != null) RustAi.aim(z, target);
            }
            if (target != null) return chase(brain, target);
            brain.speed = 0.4;
            if (brain.order == null && z.getRandom().nextInt(120) == 0) stroll(zoglin, brain, now);
        } else return hoglin(level, (Hoglin) z, brain, target, now);
        return current(brain, now);
    }

    private static Vec3 chase(Brain brain, LivingEntity target) {
        brain.order = null;
        return target.position();
    }

    private static Vec3 current(Brain brain, long now) {
        if (now >= brain.orderUntil) brain.order = null;
        return brain.order;
    }

    private static void send(Brain brain, Vec3 to, long now) {
        if (to == null) return;
        brain.order = to;
        brain.orderUntil = now + 200;
    }

    private static void stroll(net.minecraft.world.entity.PathfinderMob z, Brain brain, long now) {
        send(brain, LandRandomPos.getPos(z, 10, 7), now);
    }

    /** A brute keeps to its home, and now and then goes to one of its own kind. */
    private static void wander(ServerLevel level, PiglinBrute z, Brain brain, long now) {
        var home = z.getBrain().getMemory(MemoryModuleType.HOME).filter(h -> h.dimension() == level.dimension() && h.pos().closerThan(z.blockPosition(), 100));
        var friend = z.getBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_ADULT_PIGLINS).filter(l -> !l.isEmpty()).map(java.util.List::getFirst);
        var random = z.getRandom();
        if (friend.isPresent() && random.nextInt(3) == 0 && friend.get().distanceToSqr(z) > 4) send(brain, friend.get().position(), now);
        else if (home.isPresent()) send(brain, Vec3.atBottomCenterOf(home.get().pos().offset(random.nextInt(11) - 5, 0, random.nextInt(11) - 5)), now);
        else stroll(z, brain, now);
    }

    private static Vec3 hoglin(ServerLevel level, Hoglin z, Brain brain, LivingEntity target, long now) {
        var mind = z.getBrain();
        var repellent = mind.getMemory(MemoryModuleType.NEAREST_REPELLENT);
        if (repellent.isPresent()) {
            mind.setMemoryWithExpiry(MemoryModuleType.PACIFIED, true, 200);
            if (target != null) RustAi.aim(z, target = null);
        }
        var avoid = mind.getMemory(MemoryModuleType.AVOID_TARGET);
        if (avoid.isPresent()) {
            boolean outnumbered = !z.isBaby() && mind.getMemory(MemoryModuleType.VISIBLE_ADULT_PIGLIN_COUNT).orElse(0) > mind.getMemory(MemoryModuleType.VISIBLE_ADULT_HOGLIN_COUNT).orElse(0) + 1;
            if (z.isAdult() && !outnumbered) mind.eraseMemory(MemoryModuleType.AVOID_TARGET);
            else {
                brain.speed = 1.3;
                if (z.distanceToSqr(avoid.get()) < 15 * 15) away(z, brain, avoid.get().position(), now);
                return current(brain, now);
            }
        }
        if (z.isInLove()) {
            var mate = mind.getMemory(MemoryModuleType.BREED_TARGET).filter(m -> m.isAlive() && m instanceof Hoglin h && z.canMate(h)).map(Hoglin.class::cast).orElse(null);
            if (mate == null) {
                mate = mind.getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES).orElse(NearestVisibleLivingEntities.empty())
                        .findClosest(e -> e instanceof Hoglin h && z.canMate(h)).map(Hoglin.class::cast).orElse(null);
                if (mate != null) {
                    brain.breeds = now + 60 + z.getRandom().nextInt(50);
                    mind.setMemory(MemoryModuleType.BREED_TARGET, mate);
                    mate.getBrain().setMemory(MemoryModuleType.BREED_TARGET, z);
                    var other = RustAi.BRAINS.get(mate);
                    if (other != null) other.breeds = brain.breeds;
                }
            }
            if (mate != null) {
                if (target != null) RustAi.aim(z, null);
                if (now >= brain.breeds && z.closerThan(mate, 3)) {
                    z.spawnChildFromBreeding(level, mate);
                    mind.eraseMemory(MemoryModuleType.BREED_TARGET);
                    mate.getBrain().eraseMemory(MemoryModuleType.BREED_TARGET);
                }
                brain.speed = 0.6;
                brain.order = null;
                return mate.position();
            }
        } else mind.eraseMemory(MemoryModuleType.BREED_TARGET);
        if (repellent.isPresent() && repellent.get().closerThan(z.blockPosition(), 8)) {
            away(z, brain, Vec3.atBottomCenterOf(repellent.get()), now);
            return current(brain, now);
        }
        if (target == null && !mind.hasMemoryValue(MemoryModuleType.PACIFIED)) {
            target = mind.getMemory(MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER).orElse(null);
            if (target != null) RustAi.aim(z, target);
        }
        if (target != null) return chase(brain, target);
        var piglin = mind.getMemory(MemoryModuleType.NEAREST_VISIBLE_ADULT_PIGLIN);
        var adult = mind.getMemory(MemoryModuleType.NEAREST_VISIBLE_ADULT);
        brain.speed = 0.4;
        if (z.isAdult() && piglin.isPresent() && z.closerThan(piglin.get(), 8)) away(z, brain, piglin.get().position(), now);
        else if (z.isBaby() && adult.isPresent() && !z.closerThan(adult.get(), 5) && z.closerThan(adult.get(), 16)) {
            brain.speed = 0.6;
            send(brain, adult.get().position(), now);
        } else if (brain.order == null && z.getRandom().nextInt(120) == 0) stroll(z, brain, now);
        return current(brain, now);
    }

    private static void away(Hoglin z, Brain brain, Vec3 from, long now) {
        // An older walk that passes the threat is dropped, as the game drops it when a retreat starts, or it gets cornered.
        if (brain.order != null && brain.order.subtract(z.position()).dot(from.subtract(z.position())) >= 0) brain.order = null;
        // Keeps the place it is already making for, so it does not turn about each tick.
        // Or the last one could not be reached, and it has got as near to it as it can.
        if (brain.order != null && !(brain.state == RustAi.NO_WAY && z.getRandom().nextInt(10) == 0)) return;
        // Ten tries, as the game's own: in close quarters most spots are no good.
        for (int i = 0; i < 10; i++) {
            var to = DefaultRandomPos.getPosAway(z, 16, 7, from);
            if (to == null) continue;
            send(brain, to, now);
            return;
        }
    }

    /**
     * The game's own goals for an evoker's spells and a shulker's lid and bullets, run as its hands: they neither walk
     * nor choose targets. Ticked as the goal selector ticks: asked every other tick.
     */
    static void hands(Mob z, Brain brain) {
        boolean even = (z.tickCount + z.getId()) % 2 == 0;
        for (var kept : brain.goals) {
            var goal = kept.getGoal();
            if (goal.getClass().getEnclosingClass() != z.getClass()) continue;
            if (brain.doing.contains(goal)) {
                if (!even && !goal.requiresUpdateEveryTick()) continue;
                if (goal.canContinueToUse()) goal.tick();
                else {
                    goal.stop();
                    brain.doing.remove(goal);
                }
            } else if (even && goal.canUse()) {
                goal.start();
                brain.doing.add(goal);
                goal.tick();
            }
        }
    }

    private RustAiBrutes() {}
}
