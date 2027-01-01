package io.github.realhumancraft.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The side heads' timers and the skulls. */
@Mixin(WitherBoss.class)
public interface WitherAccessor {
    @Accessor("nextHeadUpdate")
    int[] rhc$next();

    @Accessor("idleHeadUpdates")
    int[] rhc$idle();

    @Accessor("bossEvent")
    net.minecraft.server.level.ServerBossEvent rhc$bar();

    @Invoker("performRangedAttack")
    void rhc$skull(int head, double x, double y, double z, boolean dangerous);

    @Invoker("performRangedAttack")
    void rhc$skullAt(int head, LivingEntity target);
}
