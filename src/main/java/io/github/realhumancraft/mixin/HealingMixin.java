package io.github.realhumancraft.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Instant Health, drunk, thrown or from a cloud: besides the health it gives, one lost limb grows back. */
@Mixin(targets = "net.minecraft.world.effect.HealOrHarmMobEffect")
abstract class HealingMixin {
    @Shadow
    @Final
    private boolean isHarm;

    @Inject(method = "applyInstantenousEffect", at = @At("HEAD"))
    private void rhc$thrown(Entity source, Entity indirect, LivingEntity target, int amplifier, double health, CallbackInfo ci) {
        if (!isHarm) io.github.realhumancraft.Regrowth.healed(target);
    }

    @Inject(method = "applyEffectTick", at = @At("HEAD"))
    private void rhc$given(LivingEntity target, int amplifier, CallbackInfoReturnable<Boolean> cir) {
        if (!isHarm) io.github.realhumancraft.Regrowth.healed(target);
    }
}
