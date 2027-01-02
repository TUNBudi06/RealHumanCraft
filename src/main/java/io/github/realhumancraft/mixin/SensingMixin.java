package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Undead;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.sensing.Sensing;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A zombie dazzled by the sun sees nobody: the game's own targeting and the mind's alike go by this. */
@Mixin(Sensing.class)
abstract class SensingMixin {
    @Shadow
    @Final
    private Mob mob;

    @Inject(method = "hasLineOfSight", at = @At("HEAD"), cancellable = true)
    private void rhc$dazzled(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (Undead.blind(mob) || Undead.unseen(mob, entity)) cir.setReturnValue(false);
    }
}
