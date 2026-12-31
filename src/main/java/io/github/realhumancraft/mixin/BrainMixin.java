package io.github.realhumancraft.mixin;

import io.github.realhumancraft.RustAi;
import io.github.realhumancraft.RustAiHands;
import java.util.Map;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A brain whose mob Rust runs keeps sensing and forgetting, but none of its behaviours start or go on by itself.
 * For a warden or a breeze, RustAiHands takes their place.
 */
@Mixin(Brain.class)
abstract class BrainMixin {
    @Shadow
    @Final
    private Map availableBehaviorsByPriority;

    @Inject(method = "startEachNonRunningBehavior", at = @At("HEAD"), cancellable = true)
    @SuppressWarnings("unchecked")
    private void rhc$hands(ServerLevel level, LivingEntity entity, CallbackInfo ci) {
        if (!RustAi.runsBrain(entity)) return;
        ci.cancel();
        if (entity instanceof Warden || entity instanceof Breeze) RustAiHands.think(level, (Mob) entity, availableBehaviorsByPriority);
    }

    @Inject(method = "tickEachRunningBehavior", at = @At("HEAD"), cancellable = true)
    private void rhc$still(ServerLevel level, LivingEntity entity, CallbackInfo ci) {
        if (RustAi.runsBrain(entity)) ci.cancel();
    }
}
