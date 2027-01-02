package io.github.realhumancraft.mixin;

import io.github.realhumancraft.RustAi;
import io.github.realhumancraft.RustAiHands;
import java.util.Map;
import net.minecraft.world.entity.Mob;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A brain whose mob Rust runs keeps sensing and forgetting, but none of its behaviours start or go on by itself.
 * For those RustAiHands knows, it takes their place.
 */
@Mixin(Brain.class)
abstract class BrainMixin {
    @Shadow
    @Final
    private Map availableBehaviorsByPriority;

    /** Whose brain this is, as last seen; a brain is not told. */
    @org.spongepowered.asm.mixin.Unique
    private LivingEntity rhc$owner;

    /** A villager at what Rust chose is not sent back to the game's timetable. */
    @Inject(method = "updateActivityFromSchedule", at = @At("HEAD"), cancellable = true)
    private void rhc$keep(long dayTime, long gameTime, CallbackInfo ci) {
        if (rhc$owner instanceof Villager v && io.github.realhumancraft.FolkSync.keeps(v)) ci.cancel();
    }

    @Inject(method = "startEachNonRunningBehavior", at = @At("HEAD"), cancellable = true)
    @SuppressWarnings("unchecked")
    private void rhc$hands(ServerLevel level, LivingEntity entity, CallbackInfo ci) {
        rhc$owner = entity;
        // Asleep one sees nobody coming, or no villager would ever be found in bed.
        if (entity instanceof Villager && entity.isSleeping()) ((Brain<?>) (Object) this).eraseMemory(MemoryModuleType.NEAREST_HOSTILE);
        if (io.github.realhumancraft.Patrol.drives(entity)) {
            ci.cancel();
            return;
        }
        if (!RustAi.runsBrain(entity)) return;
        ci.cancel();
        if (entity instanceof Mob mob && RustAiHands.is(mob)) RustAiHands.think(level, mob, availableBehaviorsByPriority);
    }

    @Inject(method = "tickEachRunningBehavior", at = @At("HEAD"), cancellable = true)
    private void rhc$still(ServerLevel level, LivingEntity entity, CallbackInfo ci) {
        if (RustAi.runsBrain(entity) || io.github.realhumancraft.Patrol.drives(entity)) ci.cancel();
    }
}
