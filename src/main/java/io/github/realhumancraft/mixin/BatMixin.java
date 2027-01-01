package io.github.realhumancraft.mixin;

import io.github.realhumancraft.RustAi;
import io.github.realhumancraft.RustAiBat;
import net.minecraft.world.entity.ambient.Bat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A bat has neither goals nor paths: its whole mind is one step of the game's, which RustAiBat takes over. */
@Mixin(Bat.class)
abstract class BatMixin {
    @Inject(method = "customServerAiStep", at = @At("HEAD"), cancellable = true)
    private void rhc$mind(CallbackInfo ci) {
        Bat bat = (Bat) (Object) this;
        if (!RustAi.leads(bat)) return;
        ci.cancel();
        RustAiBat.think(bat);
    }
}
