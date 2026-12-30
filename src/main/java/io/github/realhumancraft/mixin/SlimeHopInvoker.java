package io.github.realhumancraft.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A slime only moves by hopping, which its own move control does when told which way. */
@Mixin(targets = "net.minecraft.world.entity.monster.Slime$SlimeMoveControl")
public interface SlimeHopInvoker {
    @Invoker("setDirection")
    void rhc$turn(float yaw, boolean angry);

    @Invoker("setWantedMovement")
    void rhc$hop(double speed);
}
