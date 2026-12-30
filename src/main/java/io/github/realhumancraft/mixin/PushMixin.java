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
        if (Holds.together((Entity) (Object) this, other)) ci.cancel();
    }
}
