package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Limbs;
import net.minecraft.client.renderer.entity.BlazeRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Blaze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A wounded blaze glows less and less. */
@Mixin(BlazeRenderer.class)
abstract class BlazeRendererMixin {
    @Inject(method = "getBlockLightLevel(Lnet/minecraft/world/entity/monster/Blaze;Lnet/minecraft/core/BlockPos;)I", at = @At("RETURN"), cancellable = true)
    private void rhc$dim(Blaze blaze, BlockPos at, CallbackInfoReturnable<Integer> light) {
        light.setReturnValue(Math.round(light.getReturnValue() * Limbs.flame(blaze)));
    }
}
