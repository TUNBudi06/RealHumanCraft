package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Kin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A child born to two villagers is theirs, and they each other's. */
@Mixin(Villager.class)
abstract class VillagerBreedMixin {
    @Inject(method = "getBreedOffspring(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/AgeableMob;)Lnet/minecraft/world/entity/npc/Villager;", at = @At("RETURN"))
    private void rhc$born(ServerLevel level, AgeableMob other, CallbackInfoReturnable<Villager> cir) {
        if (cir.getReturnValue() != null && other instanceof Villager partner) Kin.born((Villager) (Object) this, partner, cir.getReturnValue());
    }
}
