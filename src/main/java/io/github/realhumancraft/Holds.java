package io.github.realhumancraft;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** What the mixin that runs on both sides may ask. */
public final class Holds {
    public static boolean together(Entity a, Entity b) {
        return a instanceof LivingEntity one && b instanceof LivingEntity two && (partner(one, two) || partner(two, one));
    }

    private static boolean partner(LivingEntity of, LivingEntity other) {
        var p = Posture.of(of);
        return p != null && p.partner() == other.getId() && (p.move() >= Posture.CLINCH && p.move() <= Posture.LOCKED || p.move() >= Posture.ASTRIDE);
    }

    private Holds() {}
}
