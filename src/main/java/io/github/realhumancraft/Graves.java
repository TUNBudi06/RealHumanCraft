package io.github.realhumancraft;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;

/**
 * The village's graveyard (2744): a villager who had a name is remembered by a sign with its name and age, in
 * rows a few blocks off the village's meeting place. Stage 8. No body is moved there yet (2743).
 */
final class Graves {
    /** How far off the meeting place the graveyard starts, and how many graves it holds across and deep. */
    static final int OFF = 6, ACROSS = 5, DEEP = 5;

    /** Puts up its grave; where, or null if it had no name, no village or the graveyard is full. */
    static BlockPos bury(Villager dead) {
        var who = Identity.of(dead);
        if (who == null || !(dead.level() instanceof ServerLevel level)) return null;
        var meet = dead.getBrain().getMemory(MemoryModuleType.MEETING_POINT).filter(g -> g.dimension() == level.dimension());
        if (meet.isEmpty()) return null;
        var origin = meet.get().pos().offset(OFF, 0, OFF);
        for (int row = 0; row < DEEP; row++) for (int col = 0; col < ACROSS; col++) {
            var column = origin.offset(col * 2, 0, row * 2);
            for (int dy = 3; dy >= -3; dy--) {
                var at = column.above(dy);
                if (!level.getBlockState(at).isAir() || !level.getBlockState(at.below()).isSolidRender(level, at.below())) continue;
                if (level.getBlockState(at.below()).getBlock() instanceof StandingSignBlock) continue;
                level.setBlockAndUpdate(at, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 8));
                if (level.getBlockEntity(at) instanceof SignBlockEntity sign) {
                    var text = sign.getFrontText().setMessage(0, Component.literal(who.name())).setMessage(1, Component.literal(who.age() + ""));
                    sign.setText(text, true);
                    sign.setWaxed(true);
                }
                return at;
            }
        }
        return null;
    }

    private Graves() {}
}
