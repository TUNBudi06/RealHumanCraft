package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Senses;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hurt ears hear the world less; buttons and music are not part of it. */
@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), cancellable = true)
    private void rhc$hear(float volume, SoundSource source, CallbackInfoReturnable<Float> ci) {
        if (source != SoundSource.MASTER && source != SoundSource.MUSIC) ci.setReturnValue(ci.getReturnValue() * Senses.hearing());
    }
}
