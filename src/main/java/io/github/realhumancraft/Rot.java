package io.github.realhumancraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What time does to the dead: they rot, slower in the cold, animals eat of them, and at last bones are left. */
final class Rot {
    /** 0 fresh, 1 nothing but bones. */
    static final String ROT = "vital.rot";
    /** Share of a corpse's time after which it is bare bones; it lies as a skeleton for the rest. */
    static final float SKELETON = 0.6f;
    /** Ticks between two looks at one corpse. */
    static final int EVERY = 100;
    /** Temperatures of a biome below which nothing rots and above which it goes fast, and how much faster. */
    private static final float FROZEN = 0.15f, HOT = 1.5f, FAST = 1.6f;
    /** Blocks from which animals smell a corpse, share of it a bite takes, and from when they come. */
    private static final double SMELL = 8, BITE = 0.015, RIPE = 0.08;

    static void tick(LivingEntity body, float minutes) {
        if (!(body.level() instanceof ServerLevel level)) return;
        BlockPos at = body.blockPosition();
        if (level.getBlockState(at).is(net.minecraft.tags.BlockTags.FIRE) || level.getBlockState(at).is(net.minecraft.tags.BlockTags.CAMPFIRES) || level.getFluidState(at).is(FluidTags.LAVA)) {
            level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, body.getX(), body.getY() + 0.5, body.getZ(), 8, 0.3, 0.2, 0.3, 0.01);
            Fallen.mark(body, ROT, Math.min(1, Vitals.get(body, ROT) + 0.25f));
            return;
        }
        float warm = level.getBiome(at).value().getBaseTemperature(), rot = Vitals.get(body, ROT);
        float speed = warm < FROZEN ? 0 : warm > HOT || level.getFluidState(at).is(FluidTags.WATER) ? FAST : 1;
        rot += speed * EVERY / (Math.max(1, minutes) * 1200);
        if (rot > RIPE) rot += feed(level, body);
        rot = Math.min(1, Math.round(rot * 100) / 100f);
        if (rot != Vitals.get(body, ROT)) Fallen.mark(body, ROT, rot);
    }

    /** A wolf or a fox with nothing else to do walks over and tears at it. */
    private static float feed(ServerLevel level, LivingEntity body) {
        if (body instanceof Player) return 0;
        for (var animal : level.getEntitiesOfClass(PathfinderMob.class, body.getBoundingBox().inflate(SMELL), a -> a.isAlive() && a.getTarget() == null
                && (a instanceof Fox || a instanceof Wolf w && !w.isTame()))) {
            if (animal.distanceToSqr(body) > 4) {
                animal.getNavigation().moveTo(body, 1);
                continue;
            }
            animal.getLookControl().setLookAt(body);
            level.playSound(null, body.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.6f, 0.7f);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.ROTTEN_FLESH)), body.getX(), body.getY() + 0.2, body.getZ(), 6, 0.2, 0.1, 0.2, 0.05);
            return (float) BITE;
        }
        return 0;
    }

    /** What is left when it is all gone. */
    static void bones(LivingEntity body) {
        if (Vitals.get(body, ROT) >= 0.95f) body.spawnAtLocation(new ItemStack(Items.BONE, 1 + body.getRandom().nextInt(3)));
    }

    private Rot() {}
}
