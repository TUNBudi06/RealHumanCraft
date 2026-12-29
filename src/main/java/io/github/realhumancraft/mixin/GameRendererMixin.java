package io.github.realhumancraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.realhumancraft.OwnBody;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Entities under the crosshair are looked for along the camera's own ray. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @ModifyExpressionValue(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getEyePosition(F)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 rhc$sight(Vec3 eye, Entity entity) {
        return OwnBody.sight(entity, eye);
    }
}
