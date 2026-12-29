package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Health;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

/** The scoreboard's health is the condition as a share of 20. */
@Mixin(ServerPlayer.class)
public abstract class ScoreMixin {
    // The calls before the slice keep the client's own number up to date.
    @Redirect(method = "doTick", at = @At(value = "INVOKE", target = "getHealth()F"),
            slice = @Slice(from = @At(value = "INVOKE", target = "getAbsorptionAmount()F")))
    private float rhc$condition(ServerPlayer player) {
        return Health.condition(player) * 20;
    }
}
