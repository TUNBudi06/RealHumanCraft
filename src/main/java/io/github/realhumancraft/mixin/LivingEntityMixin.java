package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Ragdolls;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No puff of smoke while the body is still lying there. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Inject(method = "makePoofParticles", at = @At("HEAD"), cancellable = true)
    private void rhc$keepBody(CallbackInfo ci) {
        if (Ragdolls.of((Entity) (Object) this) != null) ci.cancel();
    }
}
