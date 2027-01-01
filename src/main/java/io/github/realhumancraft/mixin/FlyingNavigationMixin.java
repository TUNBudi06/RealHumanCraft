package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Led;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A flyer's navigation has a tick of its own; see NavigationMixin. */
@Mixin(FlyingPathNavigation.class)
abstract class FlyingNavigationMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void rhc$tick(CallbackInfo ci) {
        if (((Led) this).rhc$led()) ci.cancel();
    }
}
