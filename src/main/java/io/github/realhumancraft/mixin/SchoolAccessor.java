package io.github.realhumancraft.mixin;

import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractSchoolingFish.class)
public interface SchoolAccessor {
    @Accessor("leader")
    AbstractSchoolingFish rhc$leader();
}
