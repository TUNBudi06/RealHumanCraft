package io.github.realhumancraft;

import io.github.realhumancraft.RustAi.Brain;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.frog.Tadpole;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Water mobs: what they do is decided in Rust (water.rs), from what is gathered here, and their ways are Rust's through
 * their own navigation (mixin/NavigationMixin). The goals taken over are removed; the others stay and go first: a
 * pufferfish puffing, a guardian's beam, and a dolphin's breathing, treasure, playing, leaping and boats.
 */
final class RustAiSea {
    /** Must match native/mind/src/water.rs. */
    private static final int IN = 17, OUT = 6;
    private static final int WET = 1, HURT = 2, THREAT = 4, DRAWN = 8, GOING = 16, IDLE = 32, AWAY = 64;
    private static final int KEEP = 0, GO = 1, VECTOR = 2, HALT = 3;

    static final class Sea {
        /** What it was last doing, as Rust numbers it. */
        private double doing;
        /** When it was last asked, when it next looks for a school, and when it may bite again. */
        private long asked, schools, attacks;
    }

    private static ByteBuffer in = Engine.buffer(2 * 64 * IN), out = Engine.buffer(2 * 64 * OUT);

    static boolean is(EntityType<?> kind) {
        return kind == EntityType.COD || kind == EntityType.SALMON || kind == EntityType.PUFFERFISH || kind == EntityType.TROPICAL_FISH
                || kind == EntityType.TADPOLE || kind == EntityType.SQUID || kind == EntityType.GLOW_SQUID || kind == EntityType.DOLPHIN
                || kind == EntityType.GUARDIAN || kind == EntityType.ELDER_GUARDIAN;
    }

    /** The goals whose work Rust and this have taken over; those of other mods stay. */
    private static boolean ours(Mob z, Goal g) {
        var c = g.getClass();
        if (z instanceof AbstractFish) {
            return c == PanicGoal.class || c == FollowFlockLeaderGoal.class || c == AvoidEntityGoal.class || c.getSimpleName().equals("FishSwimGoal");
        }
        if (z instanceof Squid) return c.getDeclaringClass() == Squid.class || c.getSimpleName().startsWith("Squid");
        if (z instanceof Dolphin) return c == net.minecraft.world.entity.ai.goal.RandomSwimmingGoal.class || c == MeleeAttackGoal.class || c == AvoidEntityGoal.class;
        if (z instanceof Guardian) return c == RandomStrollGoal.class || c == MoveTowardsRestrictionGoal.class || c == NearestAttackableTargetGoal.class;
        return false;
    }

    static void strip(Mob z, Brain brain) {
        for (var selector : List.of(z.goalSelector, z.targetSelector)) {
            var taken = selector.getAvailableGoals().stream().filter(g -> ours(z, g.getGoal())).toList();
            if (taken.isEmpty()) continue;
            (selector == z.goalSelector ? brain.goals : brain.targets).addAll(taken);
            selector.removeAllGoals(g -> ours(z, g));
        }
    }

    static void stop(Mob z, Brain brain) {
        z.setAggressive(false);
    }

    /** Gathers, asks and carries out for those whose turn it is; false if Rust failed. */
    static boolean think(List<Mob> due, long now) {
        int room = 2 + due.size() * IN;
        if (in.capacity() < room * 8) {
            in = Engine.buffer(room * 4);
            out = Engine.buffer(due.size() * OUT * 4);
        }
        var f = in.asDoubleBuffer();
        f.put(now).put(due.size());
        for (var z : due) tell(z, RustAi.BRAINS.get(z), now, f);
        int written = NativeEngine.aiSea(in, room, out, due.size() * OUT);
        if (written != due.size() * OUT) {
            RustAi.broken(written);
            return false;
        }
        var o = out.asDoubleBuffer();
        for (int i = 0; i < due.size(); i++) {
            var z = due.get(i);
            var brain = RustAi.BRAINS.get(z);
            if (brain == null) continue;
            int at = i * OUT;
            try {
                act(z, brain, (int) o.get(at), new Vec3(o.get(at + 1), o.get(at + 2), o.get(at + 3)), o.get(at + 4), now);
                brain.sea.doing = o.get(at + 5);
            } catch (RuntimeException e) {
                RustAi.fail(z, e.toString());
            }
        }
        return true;
    }

    /** A goal of the game's that moves it is at work: nothing is to be decided over its head. */
    private static boolean busy(Mob z) {
        return z.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.isRunning() && g.getFlags().contains(Goal.Flag.MOVE));
    }

    private static void tell(Mob z, Brain brain, long now, java.nio.DoubleBuffer f) {
        var level = (ServerLevel) z.level();
        var sea = brain.sea;
        var from = Vec3.ZERO;
        var to = Vec3.ZERO;
        int flags = (z.isInWater() ? WET : 0) | (z.getNoActionTime() >= 100 ? IDLE : 0);
        var hurt = z.getLastDamageSource();
        if (hurt != null && hurt.is(DamageTypeTags.PANIC_CAUSES)) flags |= HURT;
        double kind = 0;
        if (z instanceof Squid squid) {
            kind = 2;
            if (squid.hasMovementVector()) flags |= GOING;
            var by = squid.getLastHurtByMob();
            if (by != null && squid.distanceToSqr(by) < 100) {
                flags |= THREAT;
                from = by.position();
            }
        } else if (!z.getNavigation().isDone()) flags |= GOING;
        // A tadpole is a fish to the game too, but not in what it does.
        if (z instanceof AbstractFish && !(z instanceof Tadpole)) {
            var player = level.getNearestPlayer(TargetingConditions.forCombat().range(8).selector(e -> EntitySelector.NO_SPECTATORS.test(e)), z, z.getX(), z.getY(), z.getZ());
            if (player != null) {
                flags |= THREAT;
                from = player.position();
            }
            if (z instanceof AbstractSchoolingFish fish && school(level, fish, sea, now)) {
                // Whom it follows is the fish's own to know; the way to the leader is all it offers.
                var leader = leader(fish);
                if (leader != null) {
                    flags |= DRAWN;
                    to = leader.position();
                } else fish.stopFollowing();
            }
        } else if (z instanceof Tadpole tadpole) {
            kind = 1;
            var tempter = tadpole.getBrain().getMemory(MemoryModuleType.TEMPTING_PLAYER).orElse(null);
            if (tempter != null) {
                flags |= DRAWN;
                to = tempter.position();
                z.getLookControl().setLookAt(tempter);
            }
        } else if (z instanceof Dolphin) {
            kind = 3;
            var target = target(z);
            if (target != null) {
                flags |= DRAWN;
                to = target.position();
                bite(z, target, sea, now);
            }
            var guardian = level.getEntitiesOfClass(Guardian.class, z.getBoundingBox().inflate(8, 3, 8)).stream().findFirst().orElse(null);
            if (guardian != null) {
                flags |= THREAT;
                from = guardian.position();
            }
        } else if (z instanceof Guardian guardian) {
            kind = z instanceof ElderGuardian ? 5 : 4;
            var target = target(z);
            if (target == null && z.getRandom().nextInt(10) < Math.max(1, now - sea.asked)) {
                double range = z.getAttributeValue(Attributes.FOLLOW_RANGE);
                var who = TargetingConditions.forCombat().range(range)
                        .selector(e -> (e instanceof Player || e instanceof Squid || e instanceof Axolotl) && e.distanceToSqr(guardian) > 9);
                target = level.getNearestEntity(level.getEntitiesOfClass(LivingEntity.class, z.getBoundingBox().inflate(range, 4, range)), who, z, z.getX(), z.getEyeY(), z.getZ());
                z.setTarget(target);
            }
            if (target != null) flags |= DRAWN;
            else if (!guardian.isWithinRestriction()) {
                flags |= AWAY;
                to = Vec3.atBottomCenterOf(guardian.getRestrictCenter());
            }
        }
        f.put(kind).put(z.getId()).put(RustAi.level(level)).put(z.getX()).put(z.getY()).put(z.getZ()).put(z.getBbWidth()).put(z.getBbHeight())
                .put(flags).put(from.x).put(from.y).put(from.z).put(to.x).put(to.y).put(to.z)
                .put(sea.asked == 0 ? 2 : Math.clamp(now - sea.asked, 1, 400)).put(sea.doing);
        sea.asked = now;
    }

    /** Its target while it may have one: alive, here and in reach. */
    private static LivingEntity target(Mob z) {
        var target = z.getTarget();
        double range = z.getAttributeValue(Attributes.FOLLOW_RANGE);
        if (target != null && (!target.isAlive() || !z.canAttack(target) || target.level() != z.level() || z.distanceToSqr(target) > range * range)) {
            z.setTarget(target = null);
        }
        return target;
    }

    private static void bite(Mob z, LivingEntity target, Sea sea, long now) {
        z.setAggressive(true);
        z.getLookControl().setLookAt(target, 30, 30);
        if (now < sea.attacks || !z.isWithinMeleeAttackRange(target) || !z.getSensing().hasLineOfSight(target)) return;
        sea.attacks = now + 20;
        z.swing(InteractionHand.MAIN_HAND);
        z.doHurtTarget(target);
    }

    /** As FollowFlockLeaderGoal's canUse: now and then the loose ones about gather under one; true while it follows. */
    private static boolean school(ServerLevel level, AbstractSchoolingFish fish, Sea sea, long now) {
        if (fish.hasFollowers()) return false;
        if (fish.isFollower()) return fish.inRangeOfLeader();
        if (now < sea.schools) return false;
        sea.schools = now + 200 + fish.getRandom().nextInt(20);
        var near = level.getEntitiesOfClass(fish.getClass(), fish.getBoundingBox().inflate(8), o -> o.canBeFollowed() || !o.isFollower());
        var lead = near.stream().filter(AbstractSchoolingFish::canBeFollowed).findAny().orElse(null);
        (lead != null ? lead : fish).addFollowers(near.stream().filter(o -> !o.isFollower()).map(o -> (AbstractSchoolingFish) o));
        return fish.isFollower();
    }

    private static AbstractSchoolingFish leader(AbstractSchoolingFish fish) {
        var leader = ((io.github.realhumancraft.mixin.SchoolAccessor) fish).rhc$leader();
        return leader != null && leader.isAlive() ? leader : null;
    }

    private static void act(Mob z, Brain brain, int mode, Vec3 to, double speed, long now) {
        if (z instanceof Squid squid) {
            if (mode == VECTOR) squid.setMovementVector((float) to.x, (float) to.y, (float) to.z);
            return;
        }
        if (busy(z)) return;
        var navigation = z.getNavigation();
        if (mode == GO) navigation.moveTo(to.x, to.y, to.z, speed);
        else if (mode == HALT) navigation.stop();
        else if (mode == KEEP && speed > 0) navigation.setSpeedModifier(speed);
    }
}
