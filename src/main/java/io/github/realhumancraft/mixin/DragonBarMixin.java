package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Health;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The boss bar goes by the condition of the body. */
@Mixin(EndDragonFight.class)
public abstract class DragonBarMixin {
    @Redirect(method = "updateDragon", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;getHealth()F"))
    private float rhc$condition(EnderDragon dragon) {
        return Health.condition(dragon) * dragon.getMaxHealth();
    }
}
