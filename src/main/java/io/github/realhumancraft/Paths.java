package io.github.realhumancraft;

import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/** The way there: this reads the ground around a mob, Rust picks the next step over it. */
final class Paths {
    /** Columns from the mob to the edge of what is looked at, and blocks up and down. */
    private static final int REACH = 12, SIDE = 2 * REACH + 1, UP = 2, DOWN = 3;
    private static final java.nio.ByteBuffer FLOORS = Engine.buffer(SIDE * SIDE);
    /** No way through: what burns, stings or swallows, and shut doors. */
    private static final Set<PathType> BARRED = EnumSet.of(PathType.LAVA, PathType.DAMAGE_FIRE, PathType.DAMAGE_OTHER, PathType.DAMAGE_CAUTIOUS,
            PathType.POWDER_SNOW, PathType.DOOR_WOOD_CLOSED, PathType.DOOR_IRON_CLOSED);

    /** Where each one walking by Rust heads until its next think. */
    static final java.util.Map<PathfinderMob, Vec3> HEADING = new java.util.WeakHashMap<>();

    /** The game forgets where it was going after one tick, so it is told every tick. */
    static void tick() {
        HEADING.forEach((mob, to) -> {
            if (!mob.isAlive() || !mob.getNavigation().isDone()) return;
            double dx = Math.abs(to.x - mob.getX()), dz = Math.abs(to.z - mob.getZ());
            // An open door leaves hardly more room than a body is wide: caught on its edge, first line up with the way.
            boolean aside = mob.horizontalCollision && Math.min(dx, dz) > 0.01;
            mob.getMoveControl().setWantedPosition(aside && dx > dz ? mob.getX() : to.x, to.y, aside && dx <= dz ? mob.getZ() : to.z, 1);
        });
    }

    /** Towards the goal, by the game's own search or by Rust's, as set. */
    static void walk(PathfinderMob mob, Vec3 goal) {
        // Who is Rust's altogether searches and walks there by itself.
        if (RustAi.go(mob, goal)) return;
        if (!ServerConfig.RUST_PATHS.get()) {
            mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
            return;
        }
        if (!Engine.Part.MIND.ready()) return;
        var next = next(mob, goal);
        // A failed search: it stays with what it was doing.
        if (!Engine.Part.MIND.ready()) return;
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
     * blocks of room above, and nothing there that hurts, drowns, is shut or is too high to get over.
     * What a block is, the game's own path types tell, so blocks of other mods count too.
     */
    static float floor(Level level, BlockPos.MutableBlockPos at, int x, int y, int z) {
        var types = ((ServerLevel) level).getPathTypeCache();
        int free = 0, deep = 0;
        for (int dy = UP + 1; dy >= -DOWN - 1; dy--) {
            at.set(x, y + dy, z);
            var block = level.getBlockState(at);
            var type = types.getOrCompute(level, at);
            // Shut doors are left to the game's own search, which knows how to break a wooden one.
            if (dy <= 1 && BARRED.contains(type)) return Float.NaN;
            var shape = block.getCollisionShape(level, at);
            // An open door or trapdoor stands to the side; tick() steers past its edge.
            boolean aside = (type == PathType.DOOR_OPEN || type == PathType.TRAPDOOR) && block.hasProperty(BlockStateProperties.OPEN) && block.getValue(BlockStateProperties.OPEN);
            if (shape.isEmpty() || aside) {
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

    private Paths() {}
}
