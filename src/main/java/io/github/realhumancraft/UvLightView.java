package io.github.realhumancraft;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;

/** The beam of a UV lamp, as a faint violet haze along the look and a spot where it lands. */
final class UvLightView {
    private static final DustParticleOptions HAZE = new DustParticleOptions(new Vector3f(0.55f, 0.25f, 1f), 0.5f), SPOT = new DustParticleOptions(new Vector3f(0.7f, 0.35f, 1f), 1f);

    static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        var random = mc.level.random;
        for (var p : mc.level.players()) {
            if (!UvLight.shines(p) || p.distanceToSqr(mc.player) > 48 * 48) continue;
            var eye = p.getEyePosition();
            var look = p.getLookAngle();
            var end = eye.add(look.scale(UvLight.REACH));
            var hit = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
            var stop = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
            double length = stop.distanceTo(eye);
            // Not right in front of one's own eyes.
            double from = p == mc.player && mc.options.getCameraType().isFirstPerson() ? 1.5 : 0.4;
            for (int i = 0; i < 3 && length > from; i++) {
                double t = from + random.nextDouble() * (length - from);
                double spread = t * Math.tan(Math.toRadians(UvLight.CONE)) * 0.4;
                var at = eye.add(look.scale(t)).add(random.nextGaussian() * spread, random.nextGaussian() * spread, random.nextGaussian() * spread);
                mc.level.addParticle(HAZE, at.x, at.y, at.z, 0, 0, 0);
            }
            if (hit.getType() != HitResult.Type.MISS) mc.level.addParticle(SPOT, stop.x, stop.y, stop.z, 0, 0, 0);
        }
    }

    private UvLightView() {}
}
