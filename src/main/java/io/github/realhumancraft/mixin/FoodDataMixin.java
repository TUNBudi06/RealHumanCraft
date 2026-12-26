package io.github.realhumancraft.mixin;

import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A full stomach no longer gives health points back; the body heals its wounds instead. */
@Mixin(FoodData.class)
abstract class FoodDataMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean rhc$noInstantHealing(GameRules rules, GameRules.Key<GameRules.BooleanValue> rule) {
        return false;
    }
}
