package io.github.realhumancraft.mixin;

import io.github.realhumancraft.RustAi;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A brain whose mob Rust runs keeps sensing and forgetting, but none of its behaviours start or go on. */
@Mixin(Brain.class)
abstract class BrainMixin {
    @Inject(method = {"startEachNonRunningBehavior", "tickEachRunningBehavior"}, at = @At("HEAD"), cancellable = true)
    private void rhc$still(ServerLevel level, LivingEntity entity, CallbackInfo ci) {
        if (RustAi.runsBrain(entity)) ci.cancel();
    }
}
