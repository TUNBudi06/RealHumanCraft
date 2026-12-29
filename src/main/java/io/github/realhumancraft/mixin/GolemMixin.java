package io.github.realhumancraft.mixin;

import net.minecraft.world.entity.animal.IronGolem;
import io.github.realhumancraft.Health;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The cracks show how far the body is broken. */
@Mixin(IronGolem.class)
public abstract class GolemMixin {
    @Redirect(method = "getCrackiness", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/IronGolem;getHealth()F"))
    private float rhc$condition(IronGolem body) {
        return Health.condition(body) * body.getMaxHealth();
    }
}
