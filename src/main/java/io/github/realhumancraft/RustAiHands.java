package io.github.realhumancraft;

import io.github.realhumancraft.RustAi.Brain;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.LookAtTargetSink;
import net.minecraft.world.entity.ai.behavior.MeleeAttack;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.behavior.Swim;
import net.minecraft.world.entity.ai.behavior.warden.Digging;
import net.minecraft.world.entity.ai.behavior.warden.Emerging;
import net.minecraft.world.entity.ai.behavior.warden.ForceUnmount;
import net.minecraft.world.entity.ai.behavior.warden.Roar;
import net.minecraft.world.entity.ai.behavior.warden.Sniffing;
import net.minecraft.world.entity.ai.behavior.warden.SonicBoom;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.breeze.LongJump;
import net.minecraft.world.entity.monster.breeze.Shoot;
import net.minecraft.world.entity.monster.breeze.ShootWhenStuck;
import net.minecraft.world.entity.monster.breeze.Slide;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.schedule.Activity;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/**
 * Piglins, goats, camels, armadillos, sniffers and allays run every behaviour of theirs but the one that walks (MoveToTargetSink): bartering, anger, hunting, fleeing,
 * dancing, ramming, jumping, digging and fetching stay the game's own. The warden and the breeze. Their senses, memories and activities go on as the game's. Their timed poses and attacks
 * are the game's own behaviour objects, taken from their brain and run as hands, so their timings are its own and a
 * switch breaks nothing off. Whom to go for and where to walk is decided here, by the rules of the behaviours this
 * replaces, and the walk target is walked by Rust.
 */
public final class RustAiHands {
    /** None of these walks a path or chooses whom to fight. */
    private static final Set<Class<?>> HANDS = Set.of(Swim.class, LookAtTargetSink.class, Emerging.class, ForceUnmount.class, Digging.class,
            Roar.class, Sniffing.class, SonicBoom.class, Shoot.class, ShootWhenStuck.class, LongJump.class, Slide.class);

    public static boolean is(Mob z) {
        return z instanceof Warden || z instanceof Breeze || whole(z);
    }

    /** Whose whole brain but the walking goes on as hands. */
    static boolean whole(Mob z) {
        return z instanceof Piglin || z instanceof Goat || z instanceof Camel || z instanceof Armadillo || z instanceof Sniffer || z instanceof Allay;
    }

    /** Where it walks to: its walk target, or else where another part of this mod sent it. */
    static net.minecraft.world.phys.Vec3 goal(Mob z, Brain brain, long now) {
        if (brain.speed == 0) brain.speed = 1;
        var walk = z.getBrain().getMemory(MemoryModuleType.WALK_TARGET);
        if (walk.isPresent()) {
            brain.speed = walk.get().getSpeedModifier();
            return walk.get().getTarget().currentPosition();
        }
        if (now >= brain.orderUntil) brain.order = null;
        return z.getTarget() == null ? brain.order : null;
    }

    /** Each tick, where the brain would start its behaviours: after its senses, before its activity is chosen. */
    public static <E extends LivingEntity> void think(ServerLevel level, Mob z, Map<Integer, Map<Activity, Set<BehaviorControl<? super E>>>> behaviors) {
        var brain = RustAi.BRAINS.get(z);
        if (brain == null || RustAi.restrained(z)) return;
        @SuppressWarnings("unchecked")
        E self = (E) z;
        try {
            long now = level.getGameTime();
            if (z instanceof Warden warden) warden(level, warden, brain, now);
            else if (z instanceof Breeze breeze) breeze(breeze, brain, now);
            walked(z, brain, now);
            // As the brain does it: first all that may start, then all that run go on.
            behaviors.values().forEach(by -> by.forEach((activity, all) -> {
                if (!z.getBrain().isActive(activity)) return;
                for (var b : all) if (hand(z, b) && b.getStatus() == Behavior.Status.STOPPED) b.tryStart(level, self, now);
            }));
            behaviors.values().forEach(by -> by.values().forEach(all -> {
                for (var b : all) if (hand(z, b) && b.getStatus() == Behavior.Status.RUNNING) b.tickOrStop(level, self, now);
            }));
        } catch (RuntimeException e) {
            RustAi.fail(z, e.toString());
        }
    }

    private static boolean hand(Mob z, BehaviorControl<?> b) {
        return whole(z) ? !(b instanceof MoveToTargetSink) : HANDS.contains(b.getClass());
    }

    private static final BehaviorControl<Mob> MELEE = MeleeAttack.create(18);

    private static void warden(ServerLevel level, Warden z, Brain brain, long now) {
        var mind = z.getBrain();
        var random = z.getRandom();
        var target = mind.getMemory(MemoryModuleType.ATTACK_TARGET);
        // It looks toward whom it roars at, or what it heard.
        if (target.isEmpty()) mind.getMemory(MemoryModuleType.ROAR_TARGET).map(LivingEntity::blockPosition)
                .or(() -> mind.getMemory(MemoryModuleType.DISTURBANCE_LOCATION))
                .ifPresent(at -> mind.setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(at)));
        var activity = mind.getActiveNonCoreActivity().orElse(Activity.IDLE);
        if ((activity == Activity.IDLE || activity == Activity.INVESTIGATE || activity == Activity.SNIFF)
                && target.isEmpty() && !mind.hasMemoryValue(MemoryModuleType.ROAR_TARGET)) {
            z.getEntityAngryAt().filter(z::canTargetEntity).ifPresent(angry -> {
                mind.setMemory(MemoryModuleType.ROAR_TARGET, angry);
                mind.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
            });
        }
        // One just called up is still idle in its first tick: a walk or a sniff begun then would keep it from coming out.
        if (activity == Activity.IDLE && !mind.hasMemoryValue(MemoryModuleType.IS_EMERGING)) {
            if (!mind.hasMemoryValue(MemoryModuleType.SNIFF_COOLDOWN) && mind.hasMemoryValue(MemoryModuleType.NEAREST_ATTACKABLE)
                    && !mind.hasMemoryValue(MemoryModuleType.DISTURBANCE_LOCATION)) {
                mind.setMemory(MemoryModuleType.IS_SNIFFING, Unit.INSTANCE);
                mind.setMemoryWithExpiry(MemoryModuleType.SNIFF_COOLDOWN, Unit.INSTANCE, 100 + random.nextInt(101));
                mind.eraseMemory(MemoryModuleType.WALK_TARGET);
                z.setPose(Pose.SNIFFING);
            }
            if (!mind.hasMemoryValue(MemoryModuleType.IS_SNIFFING)) stroll(z, brain, 0.5f, 30, 60, now);
        } else if (activity == Activity.INVESTIGATE && target.isEmpty() && !mind.hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
            mind.getMemory(MemoryModuleType.DISTURBANCE_LOCATION).filter(at -> !at.closerThan(z.blockPosition(), 2)).ifPresent(at ->
                    BehaviorUtils.setWalkAndLookTargetMemories(z, at.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1), 0.7f, 2));
        } else if (activity == Activity.FIGHT && target.isPresent()) {
            var who = target.get();
            // While it fights, it will not dig for a minute after.
            net.minecraft.world.entity.monster.warden.WardenAi.setDigCooldown(z);
            if (!z.canAttack(who) || !who.isAlive() || who.level() != level || !z.getAngerLevel().isAngry() || !z.canTargetEntity(who)) {
                if (!z.canTargetEntity(who)) z.clearAnger(who);
                net.minecraft.world.entity.monster.warden.WardenAi.setDigCooldown(z);
                mind.eraseMemory(MemoryModuleType.ATTACK_TARGET);
                return;
            }
            boolean seen = mind.getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES).orElse(NearestVisibleLivingEntities.empty()).contains(who);
            if (seen && !mind.hasMemoryValue(MemoryModuleType.LOOK_TARGET)) mind.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(who, true));
            if (seen && BehaviorUtils.isWithinAttackRange(z, who, 1)) mind.eraseMemory(MemoryModuleType.WALK_TARGET);
            else {
                mind.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(who, true));
                mind.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new EntityTracker(who, false), 1.2f, 0));
            }
            MELEE.tryStart(level, z, now);
        }
    }

    private static void breeze(Breeze z, Brain brain, long now) {
        var mind = z.getBrain();
        var activity = mind.getActiveNonCoreActivity().orElse(Activity.IDLE);
        var target = mind.getMemory(MemoryModuleType.ATTACK_TARGET);
        if (activity == Activity.IDLE) {
            if (target.isEmpty()) mind.getMemory(MemoryModuleType.NEAREST_ATTACKABLE).filter(z::canAttack)
                    .or(() -> z.getHurtBy().filter(z::canAttack)).ifPresent(who -> {
                        var event = CommonHooks.onLivingChangeTarget(z, who, LivingChangeTargetEvent.LivingTargetType.BEHAVIOR_TARGET);
                        if (event.isCanceled() || event.getNewAboutToBeSetTarget() == null) return;
                        mind.setMemory(MemoryModuleType.ATTACK_TARGET, event.getNewAboutToBeSetTarget());
                        mind.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
                    });
            stroll(z, brain, 0.6f, 20, 100, now);
        } else if (target.isPresent() && (!target.get().isAlive() || !z.canAttack(target.get()) || target.get().level() != z.level()
                || !Sensor.isEntityAttackable(z, target.get()))) {
            mind.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }

    /** With nowhere to go: two times in three somewhere near, else a rest. */
    private static void stroll(PathfinderMob z, Brain brain, float speed, int least, int most, long now) {
        if (now < brain.rests || z.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) return;
        if (z.getRandom().nextInt(3) == 0) {
            brain.rests = now + least + z.getRandom().nextInt(most - least + 1);
            return;
        }
        var to = LandRandomPos.getPos(z, 10, 7);
        if (to != null) z.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(to, speed, 0));
    }

    /** A walk ends when there, or after as long as the game would give it; the breeze slides for as long. */
    private static void walked(Mob z, Brain brain, long now) {
        var mind = z.getBrain();
        var walk = mind.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
        boolean slider = z instanceof Breeze;
        if (walk != null) {
            BlockPos at = walk.getTarget().currentBlockPosition();
            if (brain.walk == null) {
                brain.walk = walk;
                brain.walkEnds = now + (slider ? 20 + z.getRandom().nextInt(21) : 150 + z.getRandom().nextInt(101));
                if (slider) {
                    z.playSound(SoundEvents.BREEZE_SLIDE);
                    z.setPose(Pose.SLIDING);
                }
            }
            boolean there = at.distManhattan(z.blockPosition()) <= walk.getCloseEnoughDist();
            boolean stuck = false;
            if (whole(z)) {
                // What the walking behaviour notes, and others read to give up on what cannot be reached.
                // Not at once: Rust may still be answering about the walk before.
                stuck = brain.state == RustAi.NO_WAY && brain.walkEnds - now < 130;
                if (there || brain.state == RustAi.FOLLOW) mind.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
                else if (stuck && !mind.hasMemoryValue(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE)) mind.setMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, now);
            }
            if (!there && !stuck && now < brain.walkEnds) return;
            mind.eraseMemory(MemoryModuleType.WALK_TARGET);
        }
        if (brain.walk == null) return;
        brain.walk = null;
        if (slider) slid(z);
    }

    static void slid(Mob z) {
        if (z.getPose() != Pose.SLIDING) return;
        z.setPose(Pose.STANDING);
        if (z.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) z.getBrain().setMemoryWithExpiry(MemoryModuleType.BREEZE_SHOOT, Unit.INSTANCE, 60);
    }

    private RustAiHands() {}
}
