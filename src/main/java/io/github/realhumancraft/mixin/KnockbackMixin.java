package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Fighting;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Minecraft throws whoever stands a whole block up with every blow; a blow pushes along the ground. */
@Mixin(LivingEntity.class)
abstract class KnockbackMixin {
    @Inject(method = "knockback(DDD)V", at = @At("TAIL"))
    private void rhc$keepFeetDown(double strength, double x, double z, CallbackInfo ci) {
        Fighting.grounded((LivingEntity) (Object) this);
    }
}
