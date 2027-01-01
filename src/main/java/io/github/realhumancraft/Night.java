package io.github.realhumancraft;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

/**
 * Night as it is outside a town (2481, 2482, 2490): without a light only shapes are seen, a full moon lights more
 * than a thin one, and eyes that come from the light need some seconds before they see in the dark. At daybreak a
 * thin mist lies on the land and the grass is wet.
 */
public final class Night {
    /** How used the eyes are to the dark, 0 to 1. */
    private static float adapted = 1;
    /** Of the light the night sky gives, what is left with no moon, and what a full moon and adapted eyes add. */
    private static final float NO_MOON = 0.18f, FULL_MOON = 0.32f, EYES = 0.25f;

    static void tick(Minecraft mc) {
        var player = mc.player;
        if (player == null || mc.level == null) return;
        float bright = mc.level.getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition())) / 15f;
        // The light blinds at once; getting used to the dark takes seconds, and longer the darker it is.
        if (bright > 0.55f) adapted = Math.max(0, adapted - 0.06f);
        else adapted = Math.min(1, adapted + (0.6f - bright) * 0.01f);
    }

    /** Called for each pixel of the light map; `block` and `sky` are its column and row, 0 to 15. */
    public static void adjust(ClientLevel level, float skyDarken, int block, int sky, Vector3f colors) {
        if (!ClientConfig.DARK_NIGHTS.get() || level.dimension() != Level.OVERWORLD) return;
        // Minecraft's sky darkens from 1 by day to 0.2 at midnight.
        float night = 1 - Mth.clamp((skyDarken - 0.2f) / 0.6f, 0, 1);
        if (night <= 0) return;
        float left = NO_MOON + FULL_MOON * level.getMoonBrightness() + EYES * adapted;
        // Only what comes from the sky goes dark, and not where a lamp is near.
        float lamp = Mth.clamp(block / 15f * 1.5f, 0, 1);
        float keep = 1 - (1 - Math.min(1, left)) * night * (sky / 15f) * (1 - lamp);
        colors.mul(keep);
    }

    // --- Daybreak -------------------------------------------------------------

    /** 0 to 1: how much of the morning mist there is now, the thickest at sunrise. */
    static float dawn(Level level) {
        if (level.dimension() != Level.OVERWORLD || level.isRaining()) return 0;
        long t = level.getDayTime() % 24000;
        // From a little before sunrise until the sun is well up.
        float from = t >= 22500 ? (t - 22500) / 1500f : t < 2500 ? 1 - t / 2500f : 0;
        return Mth.clamp(from, 0, 1);
    }

    /** Dew on the grass underfoot at daybreak, as slick as half of snow. */
    static float dew(net.minecraft.world.entity.LivingEntity body) {
        float mist = dawn(body.level());
        if (mist <= 0 || !body.onGround()) return 0;
        var under = body.level().getBlockState(BlockPos.containing(body.getX(), body.getY() - 0.2, body.getZ()));
        var feet = body.level().getBlockState(body.blockPosition());
        boolean grass = under.is(Blocks.GRASS_BLOCK) || feet.is(Blocks.SHORT_GRASS) || feet.is(Blocks.TALL_GRASS) || feet.is(Blocks.FERN);
        float warm = body.level().getBiome(body.blockPosition()).value().getBaseTemperature();
        return grass && warm < 1.5f ? 0.25f * mist : 0;
    }

    static void fog(ViewportEvent.RenderFog e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !ClientConfig.DARK_NIGHTS.get() || e.getCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) return;
        float mist = dawn(mc.level);
        if (mist <= 0) return;
        float far = Mth.lerp(mist, e.getFarPlaneDistance(), Math.min(e.getFarPlaneDistance(), 56));
        e.setFarPlaneDistance(far);
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(), far * 0.1f));
        e.setCanceled(true);
    }

    static void fogColour(ViewportEvent.ComputeFogColor e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !ClientConfig.DARK_NIGHTS.get()) return;
        float mist = dawn(mc.level) * 0.5f;
        if (mist <= 0) return;
        e.setRed(Mth.lerp(mist, e.getRed(), 0.82f));
        e.setGreen(Mth.lerp(mist, e.getGreen(), 0.84f));
        e.setBlue(Mth.lerp(mist, e.getBlue(), 0.87f));
    }

    private Night() {}
}
