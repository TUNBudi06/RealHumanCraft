package io.github.realhumancraft.mixin;

import net.minecraft.world.entity.monster.Blaze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The fire a blaze wears while it looses a volley. */
@Mixin(Blaze.class)
public interface BlazeInvoker {
    @Invoker("setCharged")
    void rhc$charged(boolean charged);
}
