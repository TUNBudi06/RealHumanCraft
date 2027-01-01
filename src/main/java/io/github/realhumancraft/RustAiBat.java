package io.github.realhumancraft;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ambient.Bat;

/** The bat's flutter and roost, by the game's rules. It keeps its flying target in the brain Rust holds for it. */
public final class RustAiBat {
    private static final TargetingConditions NEAR = TargetingConditions.forNonCombat().range(4);

    public static void think(Bat z) {
        var brain = RustAi.BRAINS.get(z);
        var level = z.level();
        var random = z.getRandom();
        var here = z.blockPosition();
        var above = here.above();
        if (z.isResting()) {
            boolean hangs = level.getBlockState(above).isRedstoneConductor(level, here);
            if (hangs && random.nextInt(200) == 0) z.yHeadRot = random.nextInt(360);
            if (!hangs || level.getNearestPlayer(NEAR, z) != null) {
                z.setResting(false);
                if (!z.isSilent()) level.levelEvent(null, 1025, here, 0);
            }
            return;
        }
        var to = brain.egg;
        if (to != null && (!level.isEmptyBlock(to) || to.getY() <= level.getMinBuildHeight())) to = null;
        if (to == null || random.nextInt(30) == 0 || to.closerToCenterThan(z.position(), 2)) {
            to = BlockPos.containing(z.getX() + random.nextInt(7) - random.nextInt(7), z.getY() + random.nextInt(6) - 2, z.getZ() + random.nextInt(7) - random.nextInt(7));
        }
        brain.egg = to;
        var speed = z.getDeltaMovement();
        var next = speed.add((Math.signum(to.getX() + 0.5 - z.getX()) * 0.5 - speed.x) * 0.1,
                (Math.signum(to.getY() + 0.1 - z.getY()) * 0.7 - speed.y) * 0.1,
                (Math.signum(to.getZ() + 0.5 - z.getZ()) * 0.5 - speed.z) * 0.1);
        z.setDeltaMovement(next);
        float yaw = (float) (Mth.atan2(next.z, next.x) * 180 / Math.PI) - 90;
        z.zza = 0.5f;
        z.setYRot(z.getYRot() + Mth.wrapDegrees(yaw - z.getYRot()));
        if (random.nextInt(100) == 0 && level.getBlockState(above).isRedstoneConductor(level, above)) z.setResting(true);
    }

    private RustAiBat() {}
}
