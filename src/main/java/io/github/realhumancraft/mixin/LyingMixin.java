package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Hitboxes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The box of one asleep lies along the bed, where the body is drawn. */
@Mixin(Entity.class)
abstract class LyingMixin {
    @Inject(method = "makeBoundingBox", at = @At("HEAD"), cancellable = true)
    private void rhc$lying(CallbackInfoReturnable<AABB> ci) {
        if ((Object) this instanceof LivingEntity body && Hitboxes.lying(body) instanceof AABB box) ci.setReturnValue(box);
    }
}
