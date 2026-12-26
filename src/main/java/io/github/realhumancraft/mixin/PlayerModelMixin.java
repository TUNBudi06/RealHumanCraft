package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Limbs;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Late priority, so it runs after the animation library has posed the model. */
@Mixin(value = PlayerModel.class, priority = 2500)
abstract class PlayerModelMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void rhc$shortenLostLimbs(T entity, float a, float b, float c, float d, float e, CallbackInfo ci) {
        Limbs.shorten((PlayerModel<?>) (Object) this, entity);
    }
}
