package io.github.realhumancraft.mixin;

import io.github.realhumancraft.RustAi;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class BlockChangeMixin {
    /** Every change, also those that tell no neighbour. */
    @Inject(method = "onBlockStateChange", at = @At("HEAD"))
    private void rhc$paths(BlockPos pos, BlockState old, BlockState state, CallbackInfo ci) {
        RustAi.changed((ServerLevel) (Object) this, pos, state);
    }
}
