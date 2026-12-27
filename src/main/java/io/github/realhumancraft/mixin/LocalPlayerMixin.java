package io.github.realhumancraft.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Minecraft takes your own body out of your world a second after death, but someone may still bring it back. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
    private void rhc$stay(CallbackInfo ci) {
        var self = (LocalPlayer) (Object) this;
        self.deathTime = Math.min(self.deathTime + 1, 19);
        ci.cancel();
    }
}
