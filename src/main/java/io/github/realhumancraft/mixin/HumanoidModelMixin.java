package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Limbs;
import net.minecraft.client.model.HumanoidModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No armour hangs in the air where a limb is gone. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Inject(method = "copyPropertiesTo(Lnet/minecraft/client/model/HumanoidModel;)V", at = @At("TAIL"))
    private void rhc$shortenArmour(HumanoidModel<?> worn, CallbackInfo ci) {
        Limbs.follow((HumanoidModel<?>) (Object) this, worn);
    }
}
