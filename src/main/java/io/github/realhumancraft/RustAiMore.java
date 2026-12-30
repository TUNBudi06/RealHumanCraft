package io.github.realhumancraft;

import io.github.realhumancraft.RustAi.Brain;
import io.github.realhumancraft.RustAi.Family;
import io.github.realhumancraft.mixin.BlazeInvoker;
import io.github.realhumancraft.mixin.PhantomAccessor;
import io.github.realhumancraft.mixin.SlimeHopInvoker;
import io.github.realhumancraft.mixin.SlimeInvoker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.phys.Vec3;

/** What the drowned, the fliers, the slimes and the silverfish do beyond walking: the hands of what tactics.rs says. */
final class RustAiMore {
    /** Whom it goes for unasked. */
    static LivingEntity look(ServerLevel level, net.minecraft.world.entity.Mob z, Family family, double range) {
        if (z instanceof Vex vex && vex.getOwner() != null && vex.getOwner().getTarget() != null) return vex.getOwner().getTarget();
        var sight = TargetingConditions.forCombat().range(range);
        // As the game's own: a ghast and a slime only mind who is about level with them.
        if (family == Family.GHAST || family == Family.SLIME) sight.selector(e -> Math.abs(e.getY() - z.getY()) <= 4);
        var player = level.getNearestPlayer(sight, z, z.getX(), z.getEyeY(), z.getZ());
        if (player != null || family != Family.SLIME) return player;
        return level.getNearestEntity(level.getEntitiesOfClass(IronGolem.class, z.getBoundingBox().inflate(range, 4, range)), sight, z, z.getX(), z.getEyeY(), z.getZ());
    }

    /** By day a drowned leaves alone who is on dry land. */
    static boolean prey(Drowned z, LivingEntity who) {
        return !z.level().isDay() || who.isInWater();
    }

    /** Where a drowned with nobody to chase is drawn to: water by day, the shore or the surface by night. */
    static Vec3 tide(ServerLevel level, Drowned z) {
        var random = z.getRandom();
        var here = z.blockPosition();
        if (level.isDay()) {
            if (z.isInWater()) return null;
            for (int i = 0; i < 10; i++) {
                var at = here.offset(random.nextInt(20) - 10, 2 - random.nextInt(8), random.nextInt(20) - 10);
                if (level.getFluidState(at).is(FluidTags.WATER)) return Vec3.atBottomCenterOf(at);
            }
            return null;
        }
        if (!z.isInWater()) return null;
        if (z.getY() < level.getSeaLevel() - 2) return new Vec3(z.getX(), level.getSeaLevel(), z.getZ());
        var shore = BlockPos.findClosestMatch(here, 8, 2, at -> level.isEmptyBlock(at) && level.isEmptyBlock(at.above()) && level.getBlockState(at.below()).entityCanStandOn(level, at.below(), z));
        return shore.map(Vec3::atBottomCenterOf).orElse(null);
    }

    /**
     * The push of the game's own swimming: its move control only swims along a path of its navigation, which is not
     * used. It also only lets a drowned swim while it is after land, whatever it really heads for.
     */
    static boolean swim(Drowned z, Brain brain) {
        boolean swims = z.isInWater() && brain.state == RustAi.FOLLOW;
        z.setSearchingForLand(swims);
        if (!swims) return false;
        var way = brain.aim.subtract(z.position());
        double speed = z.getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (way.lengthSqr() < 1e-4) return true;
        // A living thing drops a velocity under 0.003 before it moves: never push weaker than that, slowed or not.
        double flat = Math.hypot(way.x, way.z), push = flat < 0.1 ? 0 : Math.max(0.004, speed * 0.02) / flat;
        z.setDeltaMovement(z.getDeltaMovement().add(way.x * push, speed * Mth.clamp(way.y * 2, -1, 1) * 0.1, way.z * push));
        z.setYRot(Mth.approachDegrees(z.getYRot(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 15));
        z.yBodyRot = z.getYRot();
        return true;
    }

    /** A ghast drifts about whatever it is after. */
    static Vec3 drift(Ghast z, Brain brain, long now) {
        if (brain.order == null || now >= brain.orderUntil || z.position().distanceToSqr(brain.order) < 4) {
            var random = z.getRandom();
            brain.order = z.position().add((random.nextFloat() * 2 - 1) * 16, (random.nextFloat() * 2 - 1) * 16, (random.nextFloat() * 2 - 1) * 16);
            brain.orderUntil = now + 100;
        }
        return brain.order;
    }

    /** The point a phantom circles, set high over its prey as it takes one up; for a vex, where it was called to. */
    static Vec3 anchor(net.minecraft.world.entity.Mob z, Brain brain) {
        if (z instanceof Phantom p) {
            var at = (PhantomAccessor) p;
            var foe = p.getTarget();
            if (foe != null && foe != brain.prey) {
                var high = foe.blockPosition().above(20 + p.getRandom().nextInt(20));
                at.rhc$anchor(high.atY(Math.max(high.getY(), p.level().getSeaLevel() + 1)));
            } else if (at.rhc$anchor().equals(BlockPos.ZERO)) at.rhc$anchor(p.blockPosition().above(5));
            brain.prey = foe;
            return Vec3.atLowerCornerOf(at.rhc$anchor());
        }
        var vex = (Vex) z;
        if (vex.getBoundOrigin() == null) vex.setBoundOrigin(vex.blockPosition());
        return Vec3.atCenterOf(vex.getBoundOrigin());
    }

    static void shoot(net.minecraft.world.entity.Mob z, Brain brain, LivingEntity target) {
        var level = (ServerLevel) z.level();
        if (z instanceof Blaze blaze) {
            if (brain.deed == RustAi.CHARGE) ((BlazeInvoker) blaze).rhc$charged(true);
            else if (brain.deed == RustAi.SHRINK) ((BlazeInvoker) blaze).rhc$charged(false);
            else if (brain.deed == RustAi.SHOOT && target != null) {
                double spread = 2.297 * Math.sqrt(Math.sqrt(blaze.distanceToSqr(target))) * 0.5;
                var random = blaze.getRandom();
                var way = new Vec3(random.triangle(target.getX() - blaze.getX(), spread), target.getY(0.5) - blaze.getY(0.5), random.triangle(target.getZ() - blaze.getZ(), spread));
                if (!blaze.isSilent()) level.levelEvent(null, 1018, blaze.blockPosition(), 0);
                var ball = new SmallFireball(level, blaze, way.normalize());
                ball.setPos(ball.getX(), blaze.getY(0.5) + 0.5, ball.getZ());
                level.addFreshEntity(ball);
            }
        } else if (z instanceof Ghast ghast) {
            ghast.setCharging(brain.memory[0] > 10);
            if (target == null) return;
            if (brain.deed == RustAi.CHARGE && !ghast.isSilent()) level.levelEvent(null, 1015, ghast.blockPosition(), 0);
            else if (brain.deed == RustAi.SHOOT) {
                var view = ghast.getViewVector(1);
                var from = new Vec3(ghast.getX() + view.x * 4, ghast.getY(0.5) + 0.5, ghast.getZ() + view.z * 4);
                var way = new Vec3(target.getX(), target.getY(0.5), target.getZ()).subtract(from);
                if (!ghast.isSilent()) level.levelEvent(null, 1016, ghast.blockPosition(), 0);
                var ball = new LargeFireball(level, ghast, way.normalize(), ghast.getExplosionPower());
                ball.setPos(from);
                level.addFreshEntity(ball);
            }
        } else if (z instanceof Drowned d) {
            if (brain.deed == RustAi.DRAW && !d.isUsingItem()) d.startUsingItem(InteractionHand.MAIN_HAND);
            else if (brain.deed == RustAi.SHOOT && target != null) {
                d.performRangedAttack(target, 1);
                d.stopUsingItem();
            } else if (brain.deed == RustAi.LOWER) d.stopUsingItem();
        }
    }

    /** Phantoms and vexes fly straight where they are told; true when this was all there is to do. */
    static boolean fly(net.minecraft.world.entity.Mob z, Brain brain, LivingEntity target) {
        if (z instanceof Phantom p) {
            if (brain.mode != RustAi.FLY) return true;
            ((PhantomAccessor) p).rhc$flyTo(brain.to);
            if (brain.memory[0] == 0) return true;
            if (target != null && p.getBoundingBox().inflate(0.2).intersects(target.getBoundingBox())) {
                p.doHurtTarget(target);
                brain.memory[0] = 0;
                if (!p.isSilent()) p.level().levelEvent(1039, p.blockPosition(), 0);
            } else if (p.horizontalCollision || p.hurtTime > 0) brain.memory[0] = 0;
            return true;
        }
        if (!(z instanceof Vex vex)) return false;
        if (brain.mode != RustAi.FLY) return true;
        // As the game's own: a charge that came to rest without touching is over, or it would hang above them for good.
        if (vex.isCharging() && !vex.getMoveControl().hasWanted()) {
            brain.memory[0] = 0;
            brain.memory[4] = vex.level().getGameTime() + 20 + vex.getRandom().nextInt(60);
        }
        boolean charging = brain.memory[0] > 0 && target != null;
        if (charging != vex.isCharging()) {
            vex.setIsCharging(charging);
            if (charging) vex.playSound(net.minecraft.sounds.SoundEvents.VEX_CHARGE);
        }
        vex.getMoveControl().setWantedPosition(brain.to.x, brain.to.y, brain.to.z, brain.speed);
        if (target == null) return true;
        vex.getLookControl().setLookAt(target, 30, 30);
        float yaw = (float) Math.toDegrees(Math.atan2(-(target.getX() - vex.getX()), target.getZ() - vex.getZ()));
        vex.setYRot(Mth.approachDegrees(vex.getYRot(), yaw, 20));
        vex.yBodyRot = vex.getYRot();
        if (charging && vex.getBoundingBox().intersects(target.getBoundingBox())) {
            vex.doHurtTarget(target);
            brain.memory[0] = 0;
            brain.memory[4] = vex.level().getGameTime() + 20 + vex.getRandom().nextInt(60);
        }
        return true;
    }

    /** Hops towards where the way or the target leads; with neither, now and then another way, as the game's own. */
    static void hop(Slime z, Brain brain, LivingEntity target, long now) {
        if (!(z.getMoveControl() instanceof Object control && control instanceof SlimeHopInvoker hop)) return;
        boolean going = brain.state == RustAi.FOLLOW;
        if (going || target != null) {
            var to = going ? brain.aim : target.position();
            float want = (float) Math.toDegrees(Math.atan2(-(to.x - z.getX()), to.z - z.getZ()));
            brain.yaw = Mth.approachDegrees(z.getYRot(), want, 10);
        } else if (now >= brain.turns) {
            brain.turns = now + 40 + z.getRandom().nextInt(60);
            brain.yaw = z.getRandom().nextInt(360);
        }
        hop.rhc$turn(brain.yaw, target != null && ((SlimeInvoker) z).rhc$dealsDamage());
        hop.rhc$hop(1);
        if ((z.isInWater() || z.isInLava()) && z.getRandom().nextFloat() < 0.8f) z.getJumpControl().jump();
    }

    /** Struck, it calls those hidden in the blocks about; left alone, it may creep into one. */
    static void silverfish(Silverfish z, Brain brain, LivingEntity target, long now) {
        var level = (ServerLevel) z.level();
        var random = z.getRandom();
        if (brain.wake > 0 && now >= brain.wake) {
            brain.wake = 0;
            boolean grief = net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, z);
            var here = z.blockPosition();
            for (var at : BlockPos.betweenClosed(here.offset(-10, -5, -10), here.offset(10, 5, 10))) {
                if (!(level.getBlockState(at).getBlock() instanceof InfestedBlock block)) continue;
                if (grief) level.destroyBlock(at, true, z);
                else level.setBlock(at, block.hostStateByInfested(level.getBlockState(at)), 3);
                if (random.nextBoolean()) break;
            }
        }
        if (target != null || brain.order != null || brain.state == RustAi.FOLLOW || brain.asked < 20 || random.nextInt(10) != 0 || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        var at = BlockPos.containing(z.getX(), z.getY() + 0.5, z.getZ()).relative(net.minecraft.core.Direction.getRandom(random));
        var state = level.getBlockState(at);
        if (!state.is(Blocks.AIR) && InfestedBlock.isCompatibleHostBlock(state)) {
            level.setBlock(at, InfestedBlock.infestedStateByHost(state), 3);
            z.spawnAnim();
            z.discard();
        }
    }

    private RustAiMore() {}
}
