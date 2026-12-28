package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.LivingEntity;

/** How the dead look as they rot: greener, and with flies around them. */
public final class Flies {
    /** Most corpses with flies, blocks they are seen from, and from how rotten on they come. */
    private static final int MOST = 8, SEEN = 24;
    private static final float FROM = 0.25f;
    private static final int GREEN = 0xFF8E9E6C;
    static final List<LivingEntity> AROUND = new ArrayList<>();

    static void tick(Minecraft mc) {
        if (mc.player.tickCount % 20 != 0) return;
        AROUND.clear();
        for (var e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity l) || l.distanceToSqr(mc.player) >= SEEN * SEEN) continue;
            boolean old = ZombieLook.fits(l) && ZombieLook.stage(l) == 2;
            if (AROUND.size() < MOST && (old || Vitals.get(l, Rot.ROT) >= FROM)) AROUND.add(l);
            // Drool while it is after something.
            if (l instanceof Zombie z && z.isAggressive() && z.isAlive()) {
                var at = z.getEyePosition().add(z.getViewVector(1).scale(0.3));
                mc.level.addParticle(ParticleTypes.FALLING_WATER, at.x, at.y - 0.2, at.z, 0, 0, 0);
            }
        }
    }

    public static int tint(LivingEntity body, int color) {
        float rot = body == null ? 0 : Vitals.get(body, Rot.ROT);
        return rot <= 0 ? color : FastColor.ARGB32.multiply(color, FastColor.ARGB32.lerp(Math.min(1, rot * 1.3f), -1, GREEN));
    }
}
