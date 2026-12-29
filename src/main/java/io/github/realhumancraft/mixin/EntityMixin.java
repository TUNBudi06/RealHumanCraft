package io.github.realhumancraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.realhumancraft.OwnBody;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** And so are blocks. */
@Mixin(Entity.class)
abstract class EntityMixin {
    @ModifyExpressionValue(method = "pick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getEyePosition(F)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 rhc$sight(Vec3 eye) {
        return OwnBody.sight((Entity) (Object) this, eye);
    }
}
