package io.github.realhumancraft;

import net.minecraft.world.entity.LivingEntity;

/** What the mixins ask about bodies that lie there. */
public final class Corpses {
    public static boolean stays(LivingEntity body) {
        return !body.level().isClientSide && Fallen.keeps(body);
    }

    public static boolean limp(LivingEntity body) {
        return Vitals.limp(body);
    }

    private Corpses() {}
}
