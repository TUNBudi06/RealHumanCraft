package io.github.realhumancraft.mixin;

import io.github.realhumancraft.RustAiWither;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** For a wither Rust runs: its side heads and its flight. */
@Mixin(WitherBoss.class)
abstract class WitherMixin {
    /** The end of the side heads' loop: with 1 the game's own does not run. */
    @ModifyConstant(method = "customServerAiStep", constant = @Constant(intValue = 3))
    private int rhc$noHeads(int end) {
        return RustAiWither.runs((WitherBoss) (Object) this) ? 1 : end;
    }

    /** Right after that loop. */
    @Inject(method = "customServerAiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/wither/WitherBoss;getTarget()Lnet/minecraft/world/entity/LivingEntity;", ordinal = 0))
    private void rhc$heads(CallbackInfo ci) {
        RustAiWither.heads((WitherBoss) (Object) this);
    }

    @Redirect(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/boss/wither/WitherBoss;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V", ordinal = 0))
    private void rhc$flight(WitherBoss wither, Vec3 velocity) {
        wither.setDeltaMovement(RustAiWither.flight(wither, velocity));
    }
}
