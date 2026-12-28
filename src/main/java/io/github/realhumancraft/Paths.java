package io.github.realhumancraft;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The way there: this reads the ground around a mob, Rust picks the next step over it. */
final class Paths {
    /** Columns from the mob to the edge of what is looked at, and blocks up and down. */
    private static final int REACH = 12, SIDE = 2 * REACH + 1, UP = 2, DOWN = 3;
    private static final java.nio.ByteBuffer FLOORS = Engine.buffer(SIDE * SIDE);

    /** Where each one walking by Rust heads until its next think. */
    static final java.util.Map<PathfinderMob, Vec3> HEADING = new java.util.WeakHashMap<>();

    /** The game forgets where it was going after one tick, so it is told every tick. */
    static void tick() {
        HEADING.forEach((mob, to) -> {
            if (mob.isAlive() && mob.getNavigation().isDone()) mob.getMoveControl().setWantedPosition(to.x, to.y, to.z, 1);
        });
    }

    /** Towards the goal, by the game's own search or by Rust's, as set. */
    static void walk(PathfinderMob mob, Vec3 goal) {
        if (!ServerConfig.RUST_PATHS.get() || !Engine.Part.MIND.ready()) {
            mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
            return;
        }
        var next = next(mob, goal);
        mob.getNavigation().stop();
        if (next != null) HEADING.put(mob, next);
        else HEADING.remove(mob);
    }

    /** Where to head next, or null when it can get no nearer. */
    static Vec3 next(PathfinderMob mob, Vec3 goal) {
        var level = mob.level();
        var at = mob.blockPosition();
        var floors = FLOORS.asFloatBuffer();
        var cursor = new BlockPos.MutableBlockPos();
        for (int z = 0; z < SIDE; z++) {
            for (int x = 0; x < SIDE; x++) floors.put(floor(level, cursor, at.getX() + x - REACH, at.getY(), at.getZ() + z - REACH));
        }
        int gx = Math.clamp(BlockPos.containing(goal).getX() - at.getX(), -REACH, REACH) + REACH;
        int gz = Math.clamp(BlockPos.containing(goal).getZ() - at.getZ(), -REACH, REACH) + REACH;
        int cell = NativeEngine.mindStep(FLOORS, SIDE, REACH * SIDE + REACH, gz * SIDE + gx);
        if (cell < 0) Engine.Part.MIND.failed(cell);
        if (cell < 0 || cell >= SIDE * SIDE) return null;
        return new Vec3(at.getX() + cell % SIDE - REACH + 0.5, at.getY() + floors.get(cell), at.getZ() + cell / SIDE - REACH + 0.5);
    }

    /** The height to stand at in a column, counted from the mob's feet, or NaN: something solid with two blocks free above. */
    private static float floor(Level level, BlockPos.MutableBlockPos at, int x, int y, int z) {
        int free = 0;
        for (int dy = UP + 1; dy >= -DOWN - 1; dy--) {
            at.set(x, y + dy, z);
            var block = level.getBlockState(at);
            if (block.getCollisionShape(level, at).isEmpty()) {
                free = block.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) ? 0 : free + 1;
            } else {
                if (free >= 2) return dy + 1;
                free = 0;
            }
        }
        return Float.NaN;
    }

    private Paths() {}
}
