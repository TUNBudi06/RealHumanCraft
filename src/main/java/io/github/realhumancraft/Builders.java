package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A village with no bed to spare builds a house (the start of "villagers build for themselves"): Rust chooses the place
 * by the bell and the order of the blocks, and one villager does the work. They fell trees for the wood, one log at a
 * time, and plant a sapling where each stood; then they walk to each block in turn and put it there, so the house
 * goes up course by course as the wood comes in.
 */
final class Builders {
    /** Ticks between looks at what each village needs; the ground looked at around the bell. */
    private static final int LOOKS = 400, AROUND = 16;
    /** Ticks a blow of the axe takes, and the blows to cut through a trunk; ticks to set one block. */
    private static final int BLOW = 10, BLOWS = 4, SETS = 12;
    /** Blocks from the work the builder may stand; ticks after which a block they cannot get to is set anyway. */
    private static final double REACH = 3.2;
    private static final int STUCK = 400;
    private static final int FOUNDATION = 0;

    record Piece(BlockPos at, int kind) {}

    static final class Project {
        final GlobalPos bell;
        final List<Piece> pieces;
        final BlockPos corner;
        final int wide, deep;
        int next;
        /** Planks and logs cut and not yet used; the wood they are of. */
        float planks;
        int logs;
        String wood = "oak";
        Villager builder;
        BlockPos tree;
        int blows, since;

        Project(GlobalPos bell, BlockPos corner, int wide, int deep, List<Piece> pieces) {
            this.bell = bell;
            this.corner = corner;
            this.wide = wide;
            this.deep = deep;
            this.pieces = pieces;
        }

        boolean done() {
            return next >= pieces.size();
        }
    }

    static final Map<GlobalPos, Project> PROJECTS = new HashMap<>();
    private static final ByteBuffer IN = Engine.buffer(4 + (2 * AROUND + 1) * (2 * AROUND + 1) * 2), OUT = Engine.buffer(2000);

    static void clear() {
        PROJECTS.clear();
    }

    /** Whether this villager is building and the village mind must wait; asked through Patrol.drives. */
    static boolean drives(LivingEntity body) {
        // One who sees a zombie runs first and builds later.
        if (!(body instanceof Villager v) || v.isSleeping() || !day(v.level()) || v.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).isPresent()) return false;
        for (var p : PROJECTS.values()) if (p.builder == v) return true;
        return false;
    }

    private static boolean day(net.minecraft.world.level.Level level) {
        long t = level.getDayTime() % 24000;
        return t > 500 && t < 11500;
    }

    static void tick(MinecraftServer server) {
        if (!ServerConfig.VILLAGE_BUILDS.get() || !Engine.Part.MIND.ready()) return;
        for (var level : server.getAllLevels()) {
            long now = level.getGameTime();
            if (now % LOOKS == 0) look(level);
            for (var project : List.copyOf(PROJECTS.values())) {
                if (project.bell.dimension() != level.dimension()) continue;
                if (project.done()) {
                    if (project.builder != null) rest(project.builder);
                    PROJECTS.remove(project.bell);
                    continue;
                }
                if (project.builder != null && (!project.builder.isAlive() || project.builder.isRemoved())) project.builder = null;
                if (project.builder != null && day(level) && !project.builder.isSleeping()) work(level, project);
            }
        }
    }

    // --- What a village needs --------------------------------------------------------

    private static void look(ServerLevel level) {
        Map<GlobalPos, List<Villager>> folk = new HashMap<>();
        for (var v : level.getEntities(net.minecraft.world.entity.EntityType.VILLAGER, Villager::isAlive)) {
            var bell = v.getBrain().getMemory(MemoryModuleType.MEETING_POINT);
            if (bell.isPresent() && bell.get().dimension() == level.dimension()) folk.computeIfAbsent(bell.get(), k -> new ArrayList<>()).add(v);
        }
        for (var e : folk.entrySet()) {
            var project = PROJECTS.get(e.getKey());
            if (project == null) {
                long beds = level.getPoiManager().getCountInRange(p -> p.is(PoiTypes.HOME), e.getKey().pos(), 48, PoiManager.Occupancy.ANY);
                // Nobody builds for a village with a bed to spare.
                if (e.getValue().size() < 2 || beds > e.getValue().size()) continue;
                project = plan(level, e.getKey(), e.getValue().size() < 6 ? 5 : 7, 5, 3);
                if (project == null) continue;
                PROJECTS.put(e.getKey(), project);
            }
            if (project.builder == null) project.builder = choose(e.getValue());
        }
    }

    /** Whoever has least else to do: no trade, then a mason, never a guard. */
    private static Villager choose(List<Villager> folk) {
        Villager best = null;
        int bestRank = 9;
        for (var v : folk) {
            if (v.isBaby() || Patrol.on(v) || v.hasData(Grapple.BOUND)) continue;
            var job = v.getVillagerData().getProfession();
            int rank = job == VillagerProfession.NONE ? 0 : job == VillagerProfession.NITWIT ? 1 : job == VillagerProfession.MASON ? 2 : 5;
            if (rank < bestRank) {
                best = v;
                bestRank = rank;
            }
        }
        return best;
    }

    /** The place and blocks of a house, by Rust; null where the land has no room. */
    static Project plan(ServerLevel level, GlobalPos bell, int wide, int deep, int high) {
        var centre = bell.pos();
        var f = IN.asFloatBuffer();
        f.put(AROUND).put(wide).put(deep).put(11);
        for (int z = -AROUND; z <= AROUND; z++) {
            for (int x = -AROUND; x <= AROUND; x++) {
                int bx = centre.getX() + x, bz = centre.getZ() + z;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1;
                var at = new BlockPos(bx, top, bz);
                int what = 0;
                // A trunk: the ground is under it, and it has to be felled first.
                while (level.getBlockState(at).is(BlockTags.LOGS) && at.getY() > level.getMinBuildHeight()) {
                    at = at.below();
                    what |= Rust_TREE;
                }
                var state = level.getBlockState(at);
                if (level.getFluidState(at).is(FluidTags.WATER) || level.getFluidState(at).is(FluidTags.LAVA)) what |= Rust_WATER;
                else if (!natural(state)) what |= Rust_TAKEN;
                f.put(at.getY() - centre.getY()).put(what);
            }
        }
        int used = 4 + (2 * AROUND + 1) * (2 * AROUND + 1) * 2;
        int written = NativeEngine.mindSite(IN, used, OUT, 4);
        if (written != 4) return null;
        var o = OUT.asFloatBuffer();
        return house(level, bell, centre.offset((int) o.get(0), (int) o.get(2) + 1, (int) o.get(1)), wide, deep, high);
    }

    /** The blocks of a house with its floor's level and front corner there, by Rust. */
    static Project house(ServerLevel level, GlobalPos bell, BlockPos corner, int wide, int deep, int high) {
        IN.asFloatBuffer().put(new float[] {wide, deep, high});
        int written = NativeEngine.mindHouse(IN, 3, OUT, 2000);
        if (written <= 0 || written % 4 != 0) {
            Engine.Part.MIND.failed(written);
            return null;
        }
        var p = OUT.asFloatBuffer();
        List<Piece> pieces = new ArrayList<>();
        // Under the floor where the ground is lower, logs down to it.
        for (int x = 0; x < wide; x++) {
            for (int z = 0; z < deep; z++) {
                for (int y = corner.getY() - 2; y > corner.getY() - 6; y--) {
                    var at = new BlockPos(corner.getX() + x, y, corner.getZ() + z);
                    if (natural(level.getBlockState(at)) && !level.getBlockState(at).isAir()) break;
                    pieces.add(new Piece(at, FOUNDATION));
                }
            }
        }
        // Lowest first, so each stands on the last.
        pieces.sort(java.util.Comparator.comparingInt(a -> a.at().getY()));
        for (int i = 0; i < written / 4; i++) {
            pieces.add(new Piece(corner.offset((int) p.get(i * 4), (int) p.get(i * 4 + 1), (int) p.get(i * 4 + 2)), (int) p.get(i * 4 + 3)));
        }
        return new Project(bell, corner, wide, deep, pieces);
    }

    private static final int Rust_WATER = 1, Rust_TAKEN = 2, Rust_TREE = 4;

    /** Ground that is there by nature and may be built on. */
    private static boolean natural(BlockState state) {
        return state.isAir() || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW)
                || state.is(Blocks.SNOW_BLOCK) || state.is(BlockTags.REPLACEABLE) || state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(Blocks.CLAY);
    }

    // --- The work --------------------------------------------------------------------

    /** Planks a block takes. */
    private static float cost(int kind) {
        return switch (kind) {
            case FOUNDATION, 2 -> 4; // a log
            case 4 -> 0.5f; // a slab of the roof
            case 5 -> 2; // the door
            case 6 -> 3; // the bed
            default -> 1;
        };
    }

    private static void work(ServerLevel level, Project project) {
        var v = project.builder;
        var piece = project.pieces.get(project.next);
        float needs = cost(piece.kind);
        if (project.planks + project.logs * 4 < needs) {
            fell(level, project, v);
            return;
        }
        // Wood in the way is cut first, and counts.
        var there = level.getBlockState(piece.at);
        hold(v, item(project, piece.kind));
        if (v.distanceToSqr(piece.at.getCenter()) > REACH * REACH && project.since < STUCK) {
            if (level.getGameTime() % 10 == 0) v.getNavigation().moveTo(piece.at.getX() + 0.5, piece.at.getY(), piece.at.getZ() + 0.5, 0.6);
            project.since++;
            return;
        }
        v.getNavigation().stop();
        v.getLookControl().setLookAt(piece.at.getCenter());
        if (++project.blows < SETS) {
            if (project.blows == SETS / 2) v.swing(InteractionHand.MAIN_HAND);
            return;
        }
        project.blows = 0;
        // Never a block into somebody: whoever stands there is asked to step aside, and the block waits.
        if (blocked(level, piece)) return;
        project.since = 0;
        if (there.is(BlockTags.LOGS)) project.logs++;
        set(level, project, piece);
        // Logs go to planks as they are needed, four to one.
        while (project.planks < needs && project.logs > 0) {
            project.logs--;
            project.planks += 4;
        }
        project.planks -= needs;
        project.next++;
    }

    /** True if a creature is where this piece goes; a villager there is sent two blocks off. */
    static boolean blocked(ServerLevel level, Piece piece) {
        // A torch on the wall takes no room.
        if (piece.kind == 7) return false;
        var room = new net.minecraft.world.phys.AABB(piece.at);
        if (piece.kind == 5) room = room.expandTowards(0, 1, 0);
        if (piece.kind == 6) room = room.expandTowards(0, 0, -1);
        var inWay = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, room, net.minecraft.world.entity.LivingEntity::isAlive);
        for (var e : inWay) {
            if (e instanceof net.minecraft.world.entity.PathfinderMob mob) {
                var away = e.position().subtract(piece.at.getCenter()).multiply(1, 0, 1);
                away = away.lengthSqr() < 1e-4 ? new net.minecraft.world.phys.Vec3(1, 0, 0) : away.normalize();
                mob.getNavigation().moveTo(e.getX() + away.x * 2, e.getY(), e.getZ() + away.z * 2, 0.7);
            }
        }
        return !inWay.isEmpty();
    }

    /** Puts one block of the house there. */
    static void set(ServerLevel level, Project project, Piece piece) {
        var wood = project.wood;
        BlockState state = switch (piece.kind) {
            case FOUNDATION, 2 -> block(wood + "_log").defaultBlockState();
            case 4 -> block(wood + "_slab").defaultBlockState().trySetValue(SlabBlock.TYPE, SlabType.BOTTOM);
            case 5 -> block(wood + "_door").defaultBlockState().trySetValue(DoorBlock.FACING, Direction.NORTH).trySetValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
            case 6 -> Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD);
            case 7 -> Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH);
            default -> block(wood + "_planks").defaultBlockState();
        };
        level.setBlock(piece.at, state, Block.UPDATE_ALL);
        if (piece.kind == 5) level.setBlock(piece.at.above(), state.trySetValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        if (piece.kind == 6) level.setBlock(piece.at.north(), state.setValue(BedBlock.PART, BedPart.FOOT), Block.UPDATE_ALL);
        level.playSound(null, piece.at, state.getSoundType(level, piece.at, null).getPlaceSound(), SoundSource.BLOCKS, 0.8f, 0.9f);
    }

    private static Block block(String name) {
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(name));
        return block == Blocks.AIR ? BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace("oak" + name.substring(name.indexOf('_')))) : block;
    }

    private static ItemStack item(Project project, int kind) {
        return switch (kind) {
            case FOUNDATION, 2 -> new ItemStack(block(project.wood + "_log"));
            case 4 -> new ItemStack(block(project.wood + "_slab"));
            case 5 -> new ItemStack(block(project.wood + "_door"));
            case 6 -> new ItemStack(Items.RED_BED);
            case 7 -> new ItemStack(Items.TORCH);
            default -> new ItemStack(block(project.wood + "_planks"));
        };
    }

    private static void hold(Villager v, ItemStack stack) {
        if (!ItemStack.isSameItem(v.getMainHandItem(), stack)) v.setItemSlot(EquipmentSlot.MAINHAND, stack);
    }

    private static void rest(Villager v) {
        v.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    /** Out to the nearest tree, a few blows of the axe, and it comes down; a sapling goes where it stood. */
    private static void fell(ServerLevel level, Project project, Villager v) {
        hold(v, new ItemStack(Items.IRON_AXE));
        if (project.tree == null || !level.getBlockState(project.tree).is(BlockTags.LOGS)) {
            project.tree = tree(level, project.corner);
            project.blows = 0;
            if (project.tree == null) return;
        }
        var trunk = project.tree;
        if (v.distanceToSqr(trunk.getCenter()) > REACH * REACH) {
            if (level.getGameTime() % 10 == 0) v.getNavigation().moveTo(trunk.getX() + 0.5, trunk.getY(), trunk.getZ() + 0.5, 0.6);
            return;
        }
        v.getNavigation().stop();
        v.getLookControl().setLookAt(trunk.getCenter());
        if (level.getGameTime() % BLOW != 0) return;
        v.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, trunk, SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.9f, 0.8f);
        if (++project.blows < BLOWS) return;
        project.blows = 0;
        var log = level.getBlockState(trunk).getBlock();
        var name = BuiltInRegistries.BLOCK.getKey(log).getPath();
        if (name.endsWith("_log")) project.wood = name.substring(0, name.length() - 4);
        // The whole trunk comes down: every log of it, up through the crown.
        List<BlockPos> felled = new ArrayList<>();
        felled.add(trunk);
        for (int i = 0; i < felled.size() && felled.size() < 40; i++) {
            for (var near : BlockPos.betweenClosed(felled.get(i).offset(-1, 0, -1), felled.get(i).offset(1, 1, 1))) {
                if (near.getY() >= trunk.getY() && level.getBlockState(near).is(BlockTags.LOGS) && !felled.contains(near)) felled.add(near.immutable());
            }
        }
        for (var at : felled) level.destroyBlock(at, false, v);
        project.logs += felled.size();
        project.tree = null;
        // A sapling of the same wood where it stood.
        var sapling = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(project.wood + "_sapling"));
        if (sapling != Blocks.AIR && level.getBlockState(trunk.below()).is(BlockTags.DIRT) && level.getBlockState(trunk).isAir()) level.setBlock(trunk, sapling.defaultBlockState(), Block.UPDATE_ALL);
    }

    /** The foot of the nearest tree within reach of the work: a log on the ground under leaves. */
    private static BlockPos tree(ServerLevel level, BlockPos near) {
        BlockPos best = null;
        double far = Double.MAX_VALUE;
        for (int x = -28; x <= 28; x += 1) {
            for (int z = -28; z <= 28; z += 1) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, near.getX() + x, near.getZ() + z) - 1;
                var at = new BlockPos(near.getX() + x, top, near.getZ() + z);
                if (!level.getBlockState(at).is(BlockTags.LOGS)) continue;
                // Down to the foot of the trunk; a house of logs is not a tree.
                while (level.getBlockState(at.below()).is(BlockTags.LOGS)) at = at.below();
                if (!level.getBlockState(at.below()).is(BlockTags.DIRT)) continue;
                double d = at.distSqr(near);
                if (d < far) {
                    far = d;
                    best = at;
                }
            }
        }
        return best;
    }

    private Builders() {}
}
