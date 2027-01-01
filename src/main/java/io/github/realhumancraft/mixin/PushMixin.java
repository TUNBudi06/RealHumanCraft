package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Holds;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Two who have hold of each other stand in one another; Minecraft would push them apart and away for ever. */
@Mixin(Entity.class)
abstract class PushMixin {
    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void rhc$holding(Entity other, CallbackInfo ci) {
        // Someone in bed is not shoved along by whoever bends over them.
        if (Holds.together((Entity) (Object) this, other) || other instanceof net.minecraft.world.entity.LivingEntity a && a.isSleeping()
                || (Object) this instanceof net.minecraft.world.entity.LivingEntity b && b.isSleeping()) ci.cancel();
    }
}
