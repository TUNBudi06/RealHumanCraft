package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Undead;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game gets a sleeper out of bed the moment it is hurt; one just bitten is hit where it lies. */
@Mixin(LivingEntity.class)
abstract class SleeperMixin {
    /** The game places the sleeper before it says which bed, so the box is made once more. */
    @Inject(method = "startSleeping", at = @At("TAIL"))
    private void rhc$box(net.minecraft.core.BlockPos pos, CallbackInfo ci) {
        var body = (LivingEntity) (Object) this;
        body.setPos(body.getX(), body.getY(), body.getZ());
    }

    @Inject(method = "stopSleeping", at = @At("HEAD"), cancellable = true)
    private void rhc$stayDown(CallbackInfo ci) {
        var body = (LivingEntity) (Object) this;
        if (!body.level().isClientSide && Undead.abed(body)) ci.cancel();
    }
}
