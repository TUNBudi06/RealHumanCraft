package io.github.realhumancraft;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Blood that falls from what is carried: a fresh severed part, a weapon that just cut, a bloody hand on a wall. */
final class Drips {
    /** Ticks between two drops, ticks a blade stays wet, and millilitres in a drop or a print. */
    private static final int EVERY = 6, WET = 160;
    private static final float DROP = 0.5f, PRINT = 0.8f, BLOODY = 0.3f;
    private static final Map<LivingEntity, Long> BLADES = new WeakHashMap<>();

    static void cut(LivingEntity attacker) {
        if (!attacker.getMainHandItem().isEmpty()) BLADES.put(attacker, attacker.level().getGameTime() + WET);
    }

    static void tick(Player player) {
        var level = player.level();
        if (level.isClientSide || player.tickCount % EVERY != 0) return;
        var held = player.getMainHandItem();
        boolean piece = held.is(Things.SEVERED) && Pieces.age(held, level) < Pieces.FRESH;
        Long blade = BLADES.get(player);
        if (player.isInWater()) BLADES.remove(player);
        else if (piece || blade != null && blade > level.getGameTime() && !held.isEmpty()) {
            var ahead = Vec3.directionFromRotation(0, player.yBodyRot);
            var side = new Vec3(-ahead.z, 0, ahead.x).scale(player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0.4 : -0.4);
            Splash.send(player, player.position().add(side).add(ahead.scale(0.35)).add(0, player.getBbHeight() * 0.4, 0), new Vec3(0, -0.5, 0), DROP, Splash.RED);
            // What drips is smelt where it fell.
            if (level instanceof net.minecraft.server.level.ServerLevel server) Smells.drop(server, player.position().add(side));
        }
    }

    /** A print on whatever a bloody hand touches. */
    static void touch(Player player, BlockPos pos, Direction face, Vec3 at) {
        if (player.level().isClientSide || Vitals.get(player, Vitals.HANDS) < BLOODY) return;
        var out = Vec3.atLowerCornerOf(face.getNormal());
        Splash.send(player, at.add(out.scale(0.04)), out.scale(-2), PRINT, Splash.RED);
    }

    private Drips() {}
}
