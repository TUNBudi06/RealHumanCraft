package io.github.realhumancraft.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a phantom flies to and circles about, which its move control reads. */
@Mixin(Phantom.class)
public interface PhantomAccessor {
    @Accessor("moveTargetPoint")
    void rhc$flyTo(Vec3 to);

    @Accessor("anchorPoint")
    BlockPos rhc$anchor();

    @Accessor("anchorPoint")
    void rhc$anchor(BlockPos at);
}
