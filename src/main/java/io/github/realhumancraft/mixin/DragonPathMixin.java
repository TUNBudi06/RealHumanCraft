package io.github.realhumancraft.mixin;

import io.github.realhumancraft.RustAiBoss;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The dragon's way round its ring of nodes, from Rust. Its phases, its steering and the fight stay the game's. */
@Mixin(EnderDragon.class)
abstract class DragonPathMixin {
    @Shadow
    @Final
    private Node[] nodes;
    @Shadow
    @Final
    private int[] nodeAdjacency;
    @Shadow
    private EndDragonFight dragonFight;

    @Inject(method = "findPath", at = @At("HEAD"), cancellable = true)
    private void rhc$route(int start, int finish, Node then, CallbackInfoReturnable<Path> cir) {
        var dragon = (EnderDragon) (Object) this;
        if (!RustAiBoss.routes(dragon)) return;
        // Without crystals the outer ring is left out, as the game does.
        int first = dragonFight == null || dragonFight.getCrystalsAlive() == 0 ? 12 : 0;
        cir.setReturnValue(RustAiBoss.route(dragon, nodes, nodeAdjacency, first, start, finish, then));
    }
}
