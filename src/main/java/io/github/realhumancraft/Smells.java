package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * What zombies smell besides the bleeding themselves: the drops of blood someone leaves behind, and the wind that
 * carries a smell. Only where and when; which smell a zombie follows is Rust's (zombie.rs).
 */
final class Smells {
    record Drop(ServerLevel level, Vec3 at, long time) {}

    /** Ticks a drop is smelt, fewer in the rain under the sky; the most kept; blocks between two of one trail. */
    static final int LASTS = 6000, RAINED = 2000, MOST = 400;
    static final double SPACED = 1.5;
    /** Bleeding under this leaves no trail; blocks a drop is smelt from without wind. */
    static final float BLEEDS = 0.05f, REACH = 16;

    static final List<Drop> DROPS = new ArrayList<>();
    private static final Map<LivingEntity, Vec3> LAST = new WeakHashMap<>();

    static void clear() {
        DROPS.clear();
        LAST.clear();
    }

    /** Someone who bleeds this much leaves a drop where they stand, one every few steps. */
    static void bleed(LivingEntity body, float bleeds) {
        if (bleeds < BLEEDS || body.isInWater() || !(body.level() instanceof ServerLevel level)) return;
        var at = body.position();
        var last = LAST.get(body);
        if (last != null && last.distanceToSqr(at) < SPACED * SPACED) return;
        LAST.put(body, at);
        drop(level, at);
    }

    static void drop(ServerLevel level, Vec3 at) {
        if (DROPS.size() >= MOST) DROPS.removeFirst();
        DROPS.add(new Drop(level, at, level.getGameTime()));
    }

    /** Drops older than they last: sooner where the rain falls on them. */
    static void forget(long now) {
        DROPS.removeIf(d -> now - d.time > (d.level.isRaining() && d.level.canSeeSky(BlockPos.containing(d.at).above()) ? RAINED : LASTS));
    }

    /**
     * The wind over the ground where a level is now: its direction turns slowly through the day and its strength comes
     * and goes, stronger in the rain. x and z; the length is how strong, 0 to 1.
     */
    static float[] wind(ServerLevel level) {
        long t = level.getGameTime() + level.getSeed() % 100000;
        double angle = t / 24000.0 * Math.PI * 2 * 1.3 + Math.sin(t / 3000.0) * 1.2;
        double strength = 0.3 + 0.4 * (0.5 + 0.5 * Math.sin(t / 1700.0)) + (level.isRaining() ? 0.3 : 0);
        strength = Math.min(1, strength);
        return new float[] {(float) (Math.cos(angle) * strength), (float) (Math.sin(angle) * strength)};
    }

    private Smells() {}
}
