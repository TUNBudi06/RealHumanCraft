package io.github.realhumancraft;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Breath that shows in front of the mouth: a small cloud whenever the chest sinks, thicker in the cold and at night. */
final class Vapour {
    /** Ticks each breath can be seen coming out. */
    private static final int PUFF = 9;
    /** How well it shows on a usual day, how much better at night and where it snows, and the warmth that hides it. */
    private static final float DAY = 0.16f, NIGHT = 0.12f, SNOW = 0.5f, COLD = 0.3f, HOT = 1, OWN = 0.4f;
    private static TextureAtlasSprite puffSprite;
    private static final Map<LivingEntity, Integer> OUT = Collections.synchronizedMap(new WeakHashMap<>());

    /** @param falls how far the chest has sunk in this tick, below 0 when it rises */
    static void breathe(LivingEntity body, float falls) {
        if (falls <= 0) {
            OUT.remove(body);
            return;
        }
        int before = OUT.merge(body, 1, Integer::sum);
        // The dead don't breathe, and neither do the undead.
        if (before > PUFF || !body.isAlive() || Bodies.of(body) != Bodies.Kind.FLESH || body.isUnderWater()) return;
        var mc = Minecraft.getInstance();
        float shows = shows(body);
        // Right before your own eyes a little is plenty.
        if (body == mc.player && mc.options.getCameraType().isFirstPerson()) shows *= OWN;
        if (shows <= 0 || mc.options.particles().get() == ParticleStatus.MINIMAL) return;
        Vec3 way = Vec3.directionFromRotation(body.getXRot(), body.getYHeadRot()), mouth = body.getEyePosition().subtract(0, 0.17 * body.getScale(), 0).add(way.scale(0.34 * body.getScale()));
        if (puffSprite == null) puffSprite = mc.particleEngine.textureAtlas.getSprite(ResourceLocation.withDefaultNamespace("generic_7"));
        mc.particleEngine.add(new Puff((ClientLevel) body.level(), mouth, way.scale(0.035), shows));
    }

    private static float shows(LivingEntity body) {
        float warm = body.level().getBiome(body.blockPosition()).value().getBaseTemperature();
        if (warm > HOT) return 0;
        long hour = body.level().getDayTime() % 24000;
        return DAY + (hour > 13000 && hour < 23500 ? NIGHT : 0) + (warm < COLD ? SNOW : 0);
    }

    /** Grows, thins out and is gone within a second. Minecraft's own clouds are drawn to the feet of players. */
    private static final class Puff extends TextureSheetParticle {
        private final float thick;

        Puff(ClientLevel level, Vec3 at, Vec3 speed, float thick) {
            super(level, at.x, at.y, at.z);
            this.thick = thick;
            setSprite(puffSprite);
            setParticleSpeed(speed.x, speed.y + 0.004, speed.z);
            hasPhysics = false;
            friction = 0.93f;
            quadSize = 0.035f;
            lifetime = 14 + random.nextInt(8);
            setAlpha(thick);
        }

        @Override
        public void tick() {
            super.tick();
            quadSize += 0.006f;
            setAlpha(thick * (1 - (float) age / lifetime));
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    private Vapour() {}
}
