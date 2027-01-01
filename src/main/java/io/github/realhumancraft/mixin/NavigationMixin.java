package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Led;
import io.github.realhumancraft.RustAi;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * For a mob Rust leads, a path is only its destination: the game's goals and behaviours ask for it as ever, Rust finds
 * the way, and each tick the path's one node is where to head next. To them and to the move controls a walk goes on.
 */
@Mixin(PathNavigation.class)
abstract class NavigationMixin implements Led {
    @Shadow
    @Final
    protected Mob mob;
    @Shadow
    protected Path path;
    @Shadow
    protected double speedModifier;
    @Shadow
    private BlockPos targetPos;
    @Shadow
    private int reachRange;
    @Shadow
    protected int tick;

    @Shadow
    protected abstract boolean canUpdatePath();

    @Shadow
    protected abstract Vec3 getTempMobPos();

    @Shadow
    protected abstract void doStuckDetection(Vec3 at);

    @Inject(method = "createPath(Ljava/util/Set;IZIF)Lnet/minecraft/world/level/pathfinder/Path;", at = @At("HEAD"), cancellable = true)
    private void rhc$destination(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy, float followRange, CallbackInfoReturnable<Path> cir) {
        if (targets.isEmpty() || !RustAi.leads(mob) || !canUpdatePath()) return;
        var to = targets.iterator().next();
        // As the game's own, so that a changed block makes it look again towards the same place.
        targetPos = to;
        reachRange = accuracy;
        cir.setReturnValue(new Path(new ArrayList<>(List.of(new Node(to.getX(), to.getY(), to.getZ()))), to, true));
    }

    @Override
    public boolean rhc$led() {
        if (!RustAi.leads(mob)) return false;
        tick++;
        if (path == null || path.isDone()) return true;
        doStuckDetection(getTempMobPos());
        if (path != null && !RustAi.follow(mob, path, speedModifier)) path.advance();
        return true;
    }

    @Shadow
    public abstract Path createPath(BlockPos pos, int accuracy);

    @Override
    public void rhc$again() {
        if (path == null || path.isDone() || targetPos == null) return;
        // Or the old path is handed back as it is.
        path = null;
        path = createPath(targetPos, reachRange);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void rhc$tick(CallbackInfo ci) {
        if (rhc$led()) ci.cancel();
    }
}
