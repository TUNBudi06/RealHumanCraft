package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Health;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A perched dragon takes off after enough harm. Its other methods write what they read, so only this one. */
@Mixin(EnderDragon.class)
public abstract class DragonHurtMixin {
    @Redirect(method = "hurt(Lnet/minecraft/world/entity/boss/EnderDragonPart;Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At(value = "INVOKE", target = "getHealth()F"))
    private float rhc$condition(EnderDragon dragon) {
        return Health.number(dragon);
    }
}
