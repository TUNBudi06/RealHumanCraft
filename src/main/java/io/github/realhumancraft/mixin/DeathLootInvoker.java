package io.github.realhumancraft.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** What only the dead need: their things fall later, and some of them come back. */
@Mixin(LivingEntity.class)
public interface DeathLootInvoker {
    @Invoker("dropAllDeathLoot")
    void rhc$dropAllDeathLoot(ServerLevel level, DamageSource source);

    @Accessor("dead")
    void rhc$dead(boolean dead);
}
