package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Fighting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mob's attack winds up first; it hurts when its blade meets the body. */
@Mixin(Mob.class)
abstract class MobSwingMixin {
    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void rhc$swing(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (Fighting.swings((Mob) (Object) this, target)) cir.setReturnValue(false);
    }
}
