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
                WAITING.put(dead, at.immutable());
                return at;
            }
        }
        return null;
    }

    /** The dead waiting to be carried to their grave, and where it is. Not saved: after a restart they stay where they lie. */
    static final java.util.Map<net.minecraft.world.entity.LivingEntity, BlockPos> WAITING = new java.util.WeakHashMap<>();
    /** Who is bearing whom, so that one body has one bearer. */
    private static final java.util.Map<net.minecraft.world.entity.LivingEntity, Villager> BEARER = new java.util.WeakHashMap<>();

    /**
     * Once a second for a villager that is free: it goes to a body waiting within 16 blocks that no one else is
     * bearing, shoulders it, takes it to its grave and lays it in (2743). True while it is bearing one.
     */
    static boolean bear(Villager v) {
        if (v.isBaby() || !v.isAlive()) return false;
        var held = Carry.by(v);
        if (held != null) {
            var grave = WAITING.get(held.body());
            if (grave == null) {
                Carry.bear(v, held.body(), Carry.Mode.NONE);
                return false;
            }
            if (v.position().distanceTo(grave.getCenter()) > 2.2) {
                v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new net.minecraft.world.entity.ai.memory.WalkTarget(grave, 0.45f, 1));
                return true;
            }
            // Laid in: the body goes into the ground beside its sign.
            var body = held.body();
            Carry.bear(v, body, Carry.Mode.NONE);
            WAITING.remove(body);
            BEARER.remove(body);
            if (v.level() instanceof ServerLevel level) level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), grave.getX() + 0.5, grave.getY(), grave.getZ() + 0.5, 30, 0.5, 0.1, 0.5, 0.1);
            body.discard();
            return false;
        }
        for (var e : java.util.List.copyOf(WAITING.entrySet())) {
            var body = e.getKey();
            if (body.isRemoved() || body.level() != v.level()) {
                WAITING.remove(body);
                continue;
            }
            var bearer = BEARER.get(body);
            if (bearer != null && bearer != v && bearer.isAlive() && bearer.distanceTo(body) < 24) continue;
            if (v.distanceTo(body) > 16 || Carry.of(body) != null) continue;
            BEARER.put(body, v);
            if (v.distanceTo(body) > 1.8) v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new net.minecraft.world.entity.ai.memory.WalkTarget(body, 0.5f, 1));
            else Carry.bear(v, body, Carry.Mode.SHOULDER);
            return true;
        }
        return false;
    }

    private Graves() {}
}
