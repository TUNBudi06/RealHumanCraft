package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Limbs;
import io.github.realhumancraft.Motion;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lost limbs of everything that walks like a person, and no armour hangs in the air where a limb is gone. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void rhc$straighten(T body, float a, float b, float c, float d, float e, CallbackInfo ci) {
        Motion.straighten((HumanoidModel<?>) (Object) this);
    }

    /** Zombies, skeletons and the like; players have sleeves as well and are done after their own animations. */
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void rhc$shortenLostLimbs(T body, float a, float b, float c, float d, float e, CallbackInfo ci) {
        if (!((Object) this instanceof PlayerModel<?>)) Limbs.shorten((HumanoidModel<?>) (Object) this, body);
    }

    @Inject(method = "copyPropertiesTo(Lnet/minecraft/client/model/HumanoidModel;)V", at = @At("TAIL"))
    private void rhc$shortenArmour(HumanoidModel<?> worn, CallbackInfo ci) {
        Limbs.follow((HumanoidModel<?>) (Object) this, worn);
    }
}
