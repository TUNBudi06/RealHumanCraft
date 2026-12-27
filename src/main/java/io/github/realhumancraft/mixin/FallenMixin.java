package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Corpses;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Corpses stay for a while, and whoever lies there limp can't move. */
@Mixin(LivingEntity.class)
abstract class FallenMixin {
    @Shadow
    public int deathTime;

    @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
    private void rhc$stay(CallbackInfo ci) {
        if (!Corpses.stays((LivingEntity) (Object) this)) return;
        // Clients look for the first tick of a death.
        deathTime = Math.min(deathTime + 1, 10);
        ci.cancel();
    }

    @Inject(method = "isImmobile", at = @At("HEAD"), cancellable = true)
    private void rhc$limp(CallbackInfoReturnable<Boolean> ci) {
        if (Corpses.limp((LivingEntity) (Object) this)) ci.setReturnValue(true);
    }
}
