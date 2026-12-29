package io.github.realhumancraft.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Minecraft's charge of an attack. */
@Mixin(LivingEntity.class)
public interface ChargeAccessor {
    @Accessor("attackStrengthTicker")
    void rhc$setCharge(int ticks);
}
