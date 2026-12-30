package io.github.realhumancraft;

import io.github.realhumancraft.RustAi.Brain;
import java.util.List;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Cows, mooshrooms, pigs, sheep and chickens: the game's goals one by one. Where they walk is decided here and the way
 * is Rust's; floating, looking about and eating grass are the game's own goal objects, used as hands.
 */
final class RustAiFarm {
    enum Doing { NOTHING, PANIC, BREED, TEMPT, FOLLOW, EAT, STROLL, SENT }

    static final class Farm {
        Doing doing = Doing.NOTHING;
        /** Where it walks now; null while it stands. */
        Vec3 to;
        /** Whom it breeds with, follows or is tempted by. */
        net.minecraft.world.entity.LivingEntity who;
        double speed = 1;
        long decided, began, calm;
        /** Rust still holds a way of it, to be told that it is over. */
        boolean told;
        private Goal floats, look, around, looking;
        private EatBlockGoal eat;

        Farm(List<net.minecraft.world.entity.ai.goal.WrappedGoal> goals, long now) {
            decided = now - 2;
            for (var g : goals) {
                if (g.getGoal() instanceof FloatGoal f) floats = f;
                else if (g.getGoal() instanceof LookAtPlayerGoal l) look = l;
                else if (g.getGoal() instanceof RandomLookAroundGoal r) around = r;
                else if (g.getGoal() instanceof EatBlockGoal e) eat = e;
            }
        }
    }

    /** Whether it has goals that are not the game's own for its kind: such a one is left alone. */
    static boolean foreign(Mob z) {
        if (!z.targetSelector.getAvailableGoals().isEmpty()) return true;
        var left = new java.util.ArrayList<Class<?>>(List.of(FloatGoal.class, PanicGoal.class, BreedGoal.class, TemptGoal.class, FollowParentGoal.class,
                WaterAvoidingRandomStrollGoal.class, LookAtPlayerGoal.class, RandomLookAroundGoal.class));
        if (z instanceof Pig) left.add(TemptGoal.class);
        if (z instanceof Sheep) left.add(EatBlockGoal.class);
        return z.goalSelector.getAvailableGoals().stream().anyMatch(g -> !left.remove(g.getGoal().getClass()));
    }

    static void stop(Brain brain) {
        var farm = brain.farm;
        halt(farm);
        if (farm.looking != null) farm.looking.stop();
        farm.looking = null;
    }

    private static void halt(Farm farm) {
        if (farm.doing == Doing.EAT) farm.eat.stop();
        farm.doing = Doing.NOTHING;
        farm.to = null;
        farm.who = null;
    }

    private static void begin(Farm farm, Doing doing, double speed, long now) {
        halt(farm);
        farm.doing = doing;
        farm.speed = speed;
        farm.began = now;
    }

    /** What the goals' canUse and tick would do; asked every two ticks near a player, more rarely far off. */
    static void think(Animal z, Brain brain, long now) {
        var farm = brain.farm;
        // How many of the game's goal ticks have gone by, so that far off it still picks as often.
        int steps = (int) Math.min(10, (now - farm.decided) / 2);
        if (steps == 0) return;
        farm.decided = now;
        // The way is over: arrived, or as near as there is a way to.
        // Not on the first ticks: Rust may still be answering about the way before.
        if (farm.to != null && now - farm.began > 10 && (brain.state == RustAi.ARRIVED || brain.state == RustAi.NO_WAY || now - farm.began > 400)
                && (farm.doing == Doing.PANIC || farm.doing == Doing.STROLL || farm.doing == Doing.SENT)) {
            if (farm.doing == Doing.SENT) brain.order = null;
            halt(farm);
            brain.state = RustAi.IDLE;
        }
        if (farm.doing != Doing.PANIC && panics(z)) {
            var to = safety(z);
            if (to != null) {
                begin(farm, Doing.PANIC, z instanceof net.minecraft.world.entity.animal.Cow ? 2 : z instanceof net.minecraft.world.entity.animal.Chicken ? 1.4 : 1.25, now);
                farm.to = to;
            }
        }
        if (farm.doing == Doing.PANIC) return;
        if (brain.order != null) {
            // Sent somewhere, or fleeing for its wounds (Undead.moods).
            if (now < brain.orderUntil) {
                if (farm.doing != Doing.SENT) begin(farm, Doing.SENT, 1, now);
                farm.speed = now < brain.flees ? 1.3 : 1;
                farm.to = brain.order;
                return;
            }
            brain.order = null;
        }
        if (farm.doing == Doing.SENT) halt(farm);
        if (breeds(z, farm, now) || tempted(z, farm, now) || follows(z, farm, now)) return;
        if (farm.eat != null && eats(farm, steps, now)) return;
        // Not while no player has been near for a while, as the game's own.
        if (farm.doing == Doing.NOTHING && z.getNoActionTime() < 100 && z.getRandom().nextInt(60) < steps) {
            var to = z.isInWaterOrBubble() ? LandRandomPos.getPos(z, 15, 7) : z.getRandom().nextFloat() >= 0.001f ? LandRandomPos.getPos(z, 10, 7) : null;
            if (to == null) to = DefaultRandomPos.getPos(z, 10, 7);
            if (to != null) {
                begin(farm, Doing.STROLL, 1, now);
                farm.to = to;
            }
        }
    }

    private static boolean panics(Mob z) {
        return z.getLastDamageSource() != null && z.getLastDamageSource().is(DamageTypeTags.PANIC_CAUSES);
    }

    /** Water when on fire, else anywhere near. */
    private static Vec3 safety(Animal z) {
        var here = z.blockPosition();
        if (z.isOnFire() && z.level().getBlockState(here).getCollisionShape(z.level(), here).isEmpty()) {
            var water = net.minecraft.core.BlockPos.findClosestMatch(here, 5, 1, at -> z.level().getFluidState(at).is(FluidTags.WATER));
            if (water.isPresent()) return Vec3.atBottomCenterOf(water.get());
        }
        return DefaultRandomPos.getPos(z, 5, 4);
    }

    private static boolean panicking(Animal other) {
        var brain = RustAi.BRAINS.get(other);
        return brain == null ? other.isPanicking() : brain.farm != null && brain.farm.doing == Doing.PANIC;
    }

    private static boolean breeds(Animal z, Farm farm, long now) {
        if (farm.doing == Doing.BREED) {
            var partner = (Animal) farm.who;
            if (!partner.isAlive() || !partner.isInLove() || now - farm.began >= 120 || panicking(partner)) halt(farm);
        } else if (z.isInLove()) {
            Animal partner = null;
            for (var other : z.level().getNearbyEntities(z.getClass(), TargetingConditions.forNonCombat().range(8).ignoreLineOfSight(), z, z.getBoundingBox().inflate(8))) {
                if (z.canMate(other) && !panicking(other) && (partner == null || z.distanceToSqr(other) < z.distanceToSqr(partner))) partner = other;
            }
            if (partner != null) {
                begin(farm, Doing.BREED, 1, now);
                farm.who = partner;
            }
        }
        if (farm.doing != Doing.BREED) return false;
        farm.to = farm.who.position();
        if (now - farm.began >= 60 && z.distanceToSqr(farm.who) < 9) {
            z.spawnChildFromBreeding((net.minecraft.server.level.ServerLevel) z.level(), (Animal) farm.who);
            halt(farm);
        }
        return true;
    }

    private static boolean food(Animal z, ItemStack stack) {
        return z.isFood(stack) || z instanceof Pig && stack.is(Items.CARROT_ON_A_STICK);
    }

    private static boolean tempted(Animal z, Farm farm, long now) {
        if (now < farm.calm) return false;
        Player player = z.level().getNearestPlayer(TargetingConditions.forNonCombat().range(10).ignoreLineOfSight()
                .selector(p -> food(z, p.getMainHandItem()) || food(z, p.getOffhandItem())), z);
        if (player == null) {
            if (farm.doing == Doing.TEMPT) {
                halt(farm);
                farm.calm = now + 100;
            }
            return false;
        }
        if (farm.doing != Doing.TEMPT) begin(farm, Doing.TEMPT, z instanceof net.minecraft.world.entity.animal.Cow ? 1.25 : z instanceof Pig ? 1.2 : z instanceof Sheep ? 1.1 : 1, now);
        farm.who = player;
        farm.to = z.distanceToSqr(player) < 6.25 ? null : player.position();
        return true;
    }

    private static boolean follows(Animal z, Farm farm, long now) {
        if (farm.doing == Doing.FOLLOW) {
            double far = z.distanceToSqr(farm.who);
            if (z.getAge() >= 0 || !farm.who.isAlive() || far < 9 || far > 256) halt(farm);
        } else if (z.getAge() < 0) {
            Animal parent = null;
            for (var other : z.level().getEntitiesOfClass(z.getClass(), z.getBoundingBox().inflate(8, 4, 8), a -> a.getAge() >= 0)) {
                if (parent == null || z.distanceToSqr(other) < z.distanceToSqr(parent)) parent = other;
            }
            if (parent != null && z.distanceToSqr(parent) >= 9) {
                begin(farm, Doing.FOLLOW, z instanceof net.minecraft.world.entity.animal.Cow ? 1.25 : 1.1, now);
                farm.who = parent;
            }
        }
        if (farm.doing != Doing.FOLLOW) return false;
        farm.to = farm.who.position();
        return true;
    }

    private static boolean eats(Farm farm, int steps, long now) {
        for (int i = 0; i < steps; i++) {
            if (farm.doing == Doing.EAT) {
                if (farm.eat.canContinueToUse()) farm.eat.tick();
                else halt(farm);
            } else if (farm.eat.canUse()) {
                begin(farm, Doing.EAT, 1, now);
                farm.eat.start();
            }
        }
        return farm.doing == Doing.EAT;
    }

    /** The hands, each tick: the way Rust found, floating and the head. */
    static void act(Mob z, Brain brain) {
        var farm = brain.farm;
        if (farm.floats != null && farm.floats.canUse()) farm.floats.tick();
        look(z, farm);
        if (!z.getNavigation().isDone()) {
            // Led on a leash, or sent by another: that is the only mover then.
            if (farm.doing != Doing.PANIC && (z.isLeashed() || farm.to == null)) {
                halt(farm);
                return;
            }
            z.getNavigation().stop();
        }
        z.setXxa(0);
        if (farm.who != null && (farm.doing == Doing.TEMPT || farm.doing == Doing.BREED)) {
            z.getLookControl().setLookAt(farm.who, farm.doing == Doing.BREED ? 10 : z.getMaxHeadYRot() + 20, z.getMaxHeadXRot());
        }
        if (farm.to == null || brain.state != RustAi.FOLLOW) return;
        double dx = brain.aim.x - z.getX(), dz = brain.aim.z - z.getZ();
        if (dx * dx + dz * dz > 1e-5) z.getMoveControl().setWantedPosition(brain.aim.x, brain.aim.y, brain.aim.z, farm.speed);
        if (brain.jump) z.getJumpControl().jump();
    }

    private static void look(Mob z, Farm farm) {
        boolean turn = (z.tickCount + z.getId()) % 2 == 0;
        boolean free = farm.doing != Doing.BREED && farm.doing != Doing.TEMPT && farm.doing != Doing.EAT;
        var now = farm.looking;
        // Glancing about holds its legs still in the game, so it gives way to any walk.
        if (now != null && (!free || now == farm.around && farm.to != null || turn && !now.canContinueToUse())) {
            now.stop();
            farm.looking = now = null;
        }
        if (turn && free && now != farm.look && farm.look != null && farm.look.canUse()) {
            if (now != null) now.stop();
            farm.looking = now = farm.look;
            now.start();
        } else if (turn && free && now == null && farm.to == null && farm.around != null && farm.around.canUse()) {
            farm.looking = now = farm.around;
            now.start();
        }
        // Only the glancing about wants every tick.
        if (now != null && (turn || now == farm.around)) now.tick();
    }

    private RustAiFarm() {}
}
