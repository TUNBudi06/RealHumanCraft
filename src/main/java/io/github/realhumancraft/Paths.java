package io.github.realhumancraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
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
        // As near as Rust gets: the game's own search takes over, which also knows how to break a door.
        if (next == null) {
            HEADING.remove(mob);
            mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
            return;
        }
        mob.getNavigation().stop();
        HEADING.put(mob, next);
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
        int cell = NativeEngine.mindStep(FLOORS, SIDE, REACH * SIDE + REACH, gz * SIDE + gx,
                (float) (mob.getX() - at.getX() - 0.5), (float) (mob.getZ() - at.getZ() - 0.5));
        if (cell < 0) Engine.Part.MIND.failed(cell);
        if (cell < 0 || cell >= SIDE * SIDE) return null;
        return new Vec3(at.getX() + cell % SIDE - REACH + 0.5, at.getY() + floors.get(cell), at.getZ() + cell / SIDE - REACH + 0.5);
    }

    /**
     * The height to stand at in a column, counted from the mob's feet, or NaN: something that carries with two
     * blocks of room above, and nothing there that hurts, drowns or is too high to get over.
     */
    static float floor(Level level, BlockPos.MutableBlockPos at, int x, int y, int z) {
        int free = 0, deep = 0;
        for (int dy = UP + 1; dy >= -DOWN - 1; dy--) {
            at.set(x, y + dy, z);
            var block = level.getBlockState(at);
            if (dy <= 1 && hurts(block)) return Float.NaN;
            var shape = block.getCollisionShape(level, at);
            // An open door stands to the side.
            if (shape.isEmpty() || block.getBlock() instanceof DoorBlock && block.getValue(DoorBlock.OPEN)) {
                free++;
                deep = block.getFluidState().is(FluidTags.WATER) ? deep + 1 : 0;
                continue;
            }
            double top = shape.max(Direction.Axis.Y);
            if (free >= 2) {
                // Fences and walls reach into the block above; water over the head drowns.
                return top > 1 || deep >= 2 ? Float.NaN : (float) (dy + top);
            }
            // Nothing under what stands at the feet can be walked to.
            if (dy <= 0) return Float.NaN;
            free = deep = 0;
        }
        return Float.NaN;
    }

    private static boolean hurts(BlockState block) {
        return WalkNodeEvaluator.isBurningBlock(block) || block.is(Blocks.CACTUS) || block.is(Blocks.SWEET_BERRY_BUSH) || block.is(Blocks.POWDER_SNOW) || block.is(Blocks.WITHER_ROSE);
    }

    private Paths() {}
}
