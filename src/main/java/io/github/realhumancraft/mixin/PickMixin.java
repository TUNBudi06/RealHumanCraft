package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Hitboxes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Arrows, thrown things and the crosshair meet a body where it is drawn, not where it would stand. */
@Mixin(ProjectileUtil.class)
abstract class PickMixin {
    @Redirect(method = "getEntityHitResult*", require = 2,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
    private static AABB rhc$drawn(Entity entity) {
        return Hitboxes.picked(entity);
    }
}
