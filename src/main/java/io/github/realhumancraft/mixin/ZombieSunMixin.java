package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Undead;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The sun burns a zombie only when the mind says so (zombie.rs, which asks the server's config); otherwise it dazzles. */
@Mixin(Zombie.class)
abstract class ZombieSunMixin {
    @Inject(method = "isSunSensitive", at = @At("HEAD"), cancellable = true)
    private void rhc$sun(CallbackInfoReturnable<Boolean> cir) {
        var zombie = (Zombie) (Object) this;
        if (!zombie.level().isClientSide) cir.setReturnValue(Undead.burns(zombie));
    }
}
