package io.github.realhumancraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.realhumancraft.OwnBody;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Minecraft leaves you out of your own view; with a camera in your head you are drawn like anyone else. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;isDetached()Z"))
    private boolean rhc$ownBody(boolean detached) {
        return detached || OwnBody.shown();
    }
}
