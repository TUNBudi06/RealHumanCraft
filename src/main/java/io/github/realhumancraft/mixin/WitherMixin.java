package io.github.realhumancraft.mixin;

import net.minecraft.world.entity.boss.wither.WitherBoss;
import io.github.realhumancraft.Health;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The boss bar and the armour below half go by the condition of the body. */
@Mixin(WitherBoss.class)
public abstract class WitherMixin {
    @Redirect(method = {"customServerAiStep", "isPowered"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/wither/WitherBoss;getHealth()F"))
    private float rhc$condition(WitherBoss body) {
        return Health.condition(body) * body.getMaxHealth();
    }
}
