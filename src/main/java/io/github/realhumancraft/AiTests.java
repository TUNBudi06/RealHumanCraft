package io.github.realhumancraft;

import static io.github.realhumancraft.ServerTests.ARRIVES;
import static io.github.realhumancraft.ServerTests.LOADS;
import static io.github.realhumancraft.ServerTests.forced;
import static io.github.realhumancraft.ServerTests.hold;
import static io.github.realhumancraft.ServerTests.place;
import static io.github.realhumancraft.ServerTests.ticks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The mobs Rust runs altogether, on courses of blocks, beside the game's own where there is something to compare. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class AiTests {
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();

    /** A stone trough from x -2 to 12 and z -4 to 4, its floor at y -1. */
    private record Arena(ServerLevel level, BlockPos from, List<ChunkPos> chunks) {
        static Arena build(GameTestHelper test, BiConsumer<ServerLevel, BlockPos> course) {
            var level = test.getLevel();
            var from = test.absolutePos(new BlockPos(1, 80, 1));
            var chunks = forced(level, from.offset(-2, 0, -4), from.offset(12, 0, 4));
            place(level, from, -2, -6, -4, 12, -1, 4, STONE);
            place(level, from, -2, 0, -4, 12, 2, 4, STONE);
            place(level, from, -1, 0, -3, 11, 2, 3, Blocks.AIR.defaultBlockState());
            course.accept(level, from);
            return new Arena(level, from, chunks);
        }

        Vec3 at(int x, int y, int z) {
            return Vec3.atBottomCenterOf(from.offset(x, y, z));
        }

        /** Runs {@code step} on each tick in which everything is alive, counted from one, until it says done. */
        void run(GameTestHelper test, java.util.function.LongPredicate step, Runnable end) {
            long[] tick = {0};
            boolean[] done = {false};
            test.onEachTick(() -> {
                if (done[0]) return;
                hold(level, chunks);
                if (!ticks(level, chunks) && test.getTick() < LOADS) return;
                if (!step.test(++tick[0])) return;
                done[0] = true;
                RustAi.fullDetail = false;
                level.getEntities((net.minecraft.world.entity.Entity) null, net.minecraft.world.phys.AABB.encapsulatingFullBlocks(from.offset(-2, -5, -4), from.offset(12, 4, 4)), e -> true).forEach(net.minecraft.world.entity.Entity::discard);
                place(level, from, -2, -6, -4, 12, 4, 4, Blocks.AIR.defaultBlockState());
                chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
                end.run();
            });
        }

        /** A husk that notices nobody by itself, so that only the test says where it goes. */
        Husk husk(GameTestHelper test) {
            var husk = test.spawn(EntityType.HUSK, 1, 1, 1);
            husk.setPos(at(0, 0, 0));
            husk.setCanPickUpLoot(false);
            husk.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(0.1);
            RustAi.fullDetail = true;
            return husk;
        }
    }

    private static boolean unhurt(Husk husk) {
        return husk.getHealth() == husk.getMaxHealth() && !husk.isOnFire() && husk.getTicksFrozen() == 0;
    }

    /** Fails the test if it is not Rust's, or a goal of the game's own is back. */
    private static void onlyRust(GameTestHelper test, Husk husk) {
        test.assertTrue(RustAi.runs(husk) && husk.goalSelector.getAvailableGoals().isEmpty() && husk.targetSelector.getAvailableGoals().isEmpty(),
                "not Rust's alone: " + husk.goalSelector.getAvailableGoals().size() + " goals");
    }

    private static TestFunction function(String name, boolean required, java.util.function.Consumer<GameTestHelper> run) {
        return new TestFunction(name, name, RealHumanCraft.ID + ":empty", ARRIVES + LOADS + 20, 0, required, run);
    }

    /** Ways that are there: the courses of the path tests, and some more, walked by the whole of the Rust AI. */
    @GameTestGenerator
    public static Collection<TestFunction> aiCourses() {
        List<TestFunction> tests = new ArrayList<>();
        var all = new LinkedHashMap<>(ServerTests.courses());
        all.putAll(more());
        all.forEach((name, course) -> tests.add(function(name.toLowerCase(java.util.Locale.ROOT) + "byrustai", true, test -> arrives(test, course, true))));
        more().forEach((name, course) -> tests.add(function(name.toLowerCase(java.util.Locale.ROOT) + "byvanillaai", false, test -> arrives(test, course, false))));
        return tests;
    }

    private static Map<String, BiConsumer<ServerLevel, BlockPos>> more() {
        Map<String, BiConsumer<ServerLevel, BlockPos>> all = new LinkedHashMap<>();
        var water = Blocks.WATER.defaultBlockState();
        all.put("deepPool", (level, from) -> place(level, from, 4, -3, -3, 6, -1, 1, water));
        all.put("cliff", (level, from) -> place(level, from, 4, -6, -3, 6, -1, 1, Blocks.AIR.defaultBlockState()));
        all.put("stairs", (level, from) -> {
            var up = Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            var down = up.setValue(StairBlock.FACING, Direction.WEST);
            for (int i = 0; i < 2; i++) {
                place(level, from, 3 + i, i, -3, 3 + i, i, 3, up);
                place(level, from, 7 - i, i, -3, 7 - i, i, 3, down);
            }
            place(level, from, 4, 0, -3, 4, 0, 3, STONE);
            place(level, from, 6, 0, -3, 6, 0, 3, STONE);
            place(level, from, 5, 0, -3, 5, 1, 3, STONE);
        });
        // A wall with its end near the start of the way past it, met from the side.
        all.put("corner", (level, from) -> place(level, from, 5, 0, -2, 5, 1, 3, STONE));
        all.put("village", (level, from) -> {
            place(level, from, 2, 0, -3, 2, 2, 1, Blocks.OAK_PLANKS.defaultBlockState());
            place(level, from, 4, 0, -1, 4, 0, 3, Blocks.OAK_FENCE.defaultBlockState());
            place(level, from, 5, 0, 2, 5, 0, 2, Blocks.CAMPFIRE.defaultBlockState());
            place(level, from, 6, 0, -3, 6, 1, 0, Blocks.COBBLESTONE.defaultBlockState());
            place(level, from, 6, 0, 2, 6, 1, 3, Blocks.HAY_BLOCK.defaultBlockState());
            place(level, from, 8, -1, -1, 8, -1, 1, water);
            place(level, from, 8, 0, 2, 8, 0, 3, Blocks.STONE_SLAB.defaultBlockState());
            place(level, from, 9, 0, -3, 9, 1, -1, Blocks.OAK_LOG.defaultBlockState());
        });
        return all;
    }

    private static void arrives(GameTestHelper test, BiConsumer<ServerLevel, BlockPos> course, boolean rust) {
        var arena = Arena.build(test, course);
        var husk = rust ? arena.husk(test) : test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        husk.setPos(arena.at(0, 0, 0));
        var goal = arena.at(10, 0, 0);
        String[] end = {""};
        boolean[] passed = {false};
        arena.run(test, tick -> {
            // One tick for it to be taken over.
            if (tick < 3) return false;
            if (rust) onlyRust(test, husk);
            boolean arrived = husk.position().distanceTo(goal) < 1.4;
            if (rust) RustAi.go(husk, goal);
            else if (tick % 5 == 0) husk.getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
            if (!arrived && unhurt(husk) && tick < ARRIVES) return false;
            passed[0] = arrived && unhurt(husk);
            end[0] = "at " + husk.position().subtract(arena.at(0, 0, 0)) + " after " + tick + " ticks, unhurt " + unhurt(husk) + ServerTests.where(husk);
            return true;
        }, () -> {
            test.assertTrue(passed[0], end[0]);
            test.succeed();
        });
    }

    /** No way there: it walks as near as it can, and there stops, unhurt. */
    @GameTestGenerator
    public static Collection<TestFunction> aiStops() {
        Map<String, BiConsumer<ServerLevel, BlockPos>> all = new LinkedHashMap<>();
        var iron = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        var wood = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        all.put("ironCorridor", (level, from) -> corridor(level, from, iron));
        all.put("shutCorridor", (level, from) -> corridor(level, from, wood));
        all.put("fencePen", (level, from) -> {
            place(level, from, 5, 0, -3, 5, 0, 3, Blocks.OAK_FENCE.defaultBlockState());
            place(level, from, 5, 0, 0, 5, 0, 0, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.EAST));
        });
        all.put("chasm", (level, from) -> place(level, from, 5, -6, -3, 6, -1, 3, Blocks.AIR.defaultBlockState()));
        all.put("moat", (level, from) -> place(level, from, 5, -3, -3, 6, -1, 3, Blocks.WATER.defaultBlockState()));
        all.put("lavaMoat", (level, from) -> place(level, from, 5, -1, -3, 5, -1, 3, Blocks.LAVA.defaultBlockState()));
        List<TestFunction> tests = new ArrayList<>();
        all.forEach((name, course) -> tests.add(function(name.toLowerCase(java.util.Locale.ROOT) + "stopsrustai", true, test -> {
            var arena = Arena.build(test, course);
            var husk = arena.husk(test);
            var goal = arena.at(10, 0, 0);
            String[] end = {""};
            boolean[] passed = {false};
            arena.run(test, tick -> {
                if (tick < 3) return false;
                onlyRust(test, husk);
                RustAi.go(husk, goal);
                double x = husk.getX() - arena.from.getX();
                if (tick < 200 && unhurt(husk) && x < 5.5) return false;
                passed[0] = unhurt(husk) && x < 5.5 && x > 3 && husk.getY() > arena.from.getY() - 0.5;
                end[0] = "at " + husk.position().subtract(arena.at(0, 0, 0)) + ", unhurt " + unhurt(husk) + ServerTests.where(husk);
                return true;
            }, () -> {
                test.assertTrue(passed[0], end[0]);
                test.succeed();
            });
        })));
        return tests;
    }

    private static void corridor(ServerLevel level, BlockPos from, BlockState door) {
        place(level, from, 5, 0, -3, 5, 2, 3, STONE);
        place(level, from, 5, 0, 0, 5, 0, 0, door);
        place(level, from, 5, 1, 0, 5, 1, 0, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    @GameTest(template = "empty", batch = "ai", timeoutTicks = 1600)
    public static void theBlocksAreClassed(GameTestHelper test) {
        var level = test.getLevel();
        var at = test.absolutePos(new BlockPos(1, 1, 1));
        var door = Blocks.OAK_DOOR.defaultBlockState();
        Object[][] cases = {{Blocks.STONE, 0x18}, {Blocks.STONE_SLAB, 0x14}, {Blocks.OAK_STAIRS, 0xa8}, {Blocks.OAK_FENCE, 0x2c}, {Blocks.COBBLESTONE_WALL, 0x2c},
                {Blocks.OAK_FENCE_GATE, 0x2c}, {door, 0x38}, {door.setValue(DoorBlock.OPEN, true), 0x50}, {Blocks.IRON_DOOR, 0x48}, {Blocks.LADDER, 0x60}, {Blocks.WATER, 0x70},
                {Blocks.LAVA, 0x80}, {Blocks.MAGMA_BLOCK, 0x90}, {Blocks.CACTUS, 0x90}, {Blocks.SWEET_BERRY_BUSH, 0x90}, {Blocks.CAMPFIRE, 0x90},
                {Blocks.POWDER_SNOW, 0x90}, {Blocks.SHORT_GRASS, 0x00}};
        for (var c : cases) {
            var state = c[0] instanceof BlockState s ? s : ((net.minecraft.world.level.block.Block) c[0]).defaultBlockState();
            level.setBlock(at, state, 18);
            int got = RustAi.blockClass(level, at, state) & 0xff;
            test.assertTrue(got == (int) c[1], state + " classed " + Integer.toHexString(got));
        }
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 18);
        test.succeed();
    }

    /** A wall put across the way while it walks: it looks again and goes round. */
    @GameTest(template = "empty", batch = "ai", timeoutTicks = 1600)
    public static void aChangedBlockIsWalkedRound(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var husk = arena.husk(test);
        var goal = arena.at(10, 0, 0);
        boolean[] walled = {false}, passed = {false};
        double[] aside = {0};
        arena.run(test, tick -> {
            if (tick < 3) return false;
            RustAi.go(husk, goal);
            if (!walled[0] && husk.getX() > arena.from.getX() + 2.5) {
                walled[0] = true;
                place(arena.level, arena.from, 5, 0, -3, 5, 1, 1, STONE);
            }
            aside[0] = Math.max(aside[0], husk.getZ() - arena.from.getZ());
            passed[0] = husk.position().distanceTo(goal) < 1.4;
            return passed[0] || tick >= ARRIVES;
        }, () -> {
            test.assertTrue(passed[0] && walled[0] && aside[0] > 1.5, "walled " + walled[0] + ", went aside " + aside[0] + " at " + husk.position().subtract(arena.at(0, 0, 0)) + ServerTests.where(husk));
            test.succeed();
        });
    }

    /** By command to the game's own and back at once, with the same target and wounds; then it goes on and strikes. */
    @GameTest(template = "empty", batch = "ai", timeoutTicks = 1600)
    public static void theSwitchKeepsTargetAndWounds(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var husk = arena.husk(test);
        husk.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(16);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        villager.setPos(arena.at(8, 0, 0));
        boolean[] switched = {false};
        arena.run(test, tick -> {
            if (tick == 5) {
                onlyRust(test, husk);
                husk.setTarget(villager);
                Injuries.hit(husk, new Injuries.Blow(Injuries.Kind.CUT, 4, "left_forearm", husk.getEyePosition(), null, null, true));
                var wounds = Injuries.copy(Injuries.of(husk));
                float left = husk.getHealth();
                test.assertTrue(!wounds.isEmpty(), "not wounded");
                var server = arena.level.getServer();
                var source = server.createCommandSourceStack().withSuppressedOutput();
                server.getCommands().performPrefixedCommand(source, "bodysim ai minecraft:husk vanilla");
                test.assertTrue(!RustAi.runs(husk) && !husk.goalSelector.getAvailableGoals().isEmpty() && !husk.targetSelector.getAvailableGoals().isEmpty(), "goals not back");
                test.assertTrue(husk.getTarget() == villager && husk.getHealth() == left && Injuries.of(husk).equals(wounds), "lost on the way to vanilla");
                server.getCommands().performPrefixedCommand(source, "bodysim ai minecraft:husk rust");
                onlyRust(test, husk);
                test.assertTrue(husk.getTarget() == villager && husk.getHealth() == left && Injuries.of(husk).equals(wounds), "lost on the way to Rust");
                switched[0] = true;
            }
            return switched[0] && (!Injuries.of(villager).isEmpty() || tick >= ARRIVES);
        }, () -> {
            test.assertTrue(switched[0] && !Injuries.of(villager).isEmpty(), "never struck, switched " + switched[0] + " target " + husk.getTarget() + " at " + husk.position().subtract(villager.position()) + ServerTests.where(husk));
            test.succeed();
        });
    }

    /** Alone in its batch, as the difficulty is the whole world's. */
    @GameTest(template = "empty", batch = "aihard", timeoutTicks = 1900)
    public static void onHardItBreaksAWoodenDoor(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var usual = server.getWorldData().getDifficulty();
        server.setDifficulty(Difficulty.HARD, true);
        var door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        var arena = Arena.build(test, (level, from) -> corridor(level, from, door));
        var husk = arena.husk(test);
        husk.setCanBreakDoors(true);
        var goal = arena.at(10, 0, 0);
        boolean[] passed = {false};
        long[] broke = {0};
        arena.run(test, tick -> {
            if (tick < 3) return false;
            RustAi.go(husk, goal);
            if (broke[0] == 0 && arena.level.getBlockState(arena.from.offset(5, 0, 0)).isAir()) broke[0] = tick;
            passed[0] = husk.position().distanceTo(goal) < 1.4;
            return passed[0] || tick >= 600;
        }, () -> {
            server.setDifficulty(usual, true);
            test.assertTrue(passed[0] && broke[0] >= 240, "passed " + passed[0] + ", door gone at " + broke[0]);
            test.succeed();
        });
    }

    /** Not a test: tick times of many chasing husks, both ways. Only with RHC_AI_BENCH set; the numbers go to the log. */
    @GameTestGenerator
    public static Collection<TestFunction> aiBench() {
        List<TestFunction> tests = new ArrayList<>();
        if (System.getenv("RHC_AI_BENCH") == null) return tests;
        for (int count : new int[] {100, 300, 500}) {
            for (boolean rust : new boolean[] {false, true}) {
                String name = "aibench" + count + (rust ? "rust" : "vanilla");
                tests.add(new TestFunction("z" + name, name, RealHumanCraft.ID + ":empty", 6000, 0, true, test -> bench(test, name, count, rust)));
            }
        }
        return tests;
    }

    private static void bench(GameTestHelper test, String name, int count, boolean rust) {
        var level = test.getLevel();
        var from = test.absolutePos(new BlockPos(1, 120, 1));
        var chunks = forced(level, from, from.offset(63, 0, 63));
        place(level, from, 0, -1, 0, 63, -1, 63, STONE);
        place(level, from, 0, 0, 0, 63, 2, 63, STONE);
        place(level, from, 1, 0, 1, 62, 2, 62, Blocks.AIR.defaultBlockState());
        // Walls with gaps, so that ways have to be searched.
        for (int x = 8; x < 60; x += 8) {
            for (int z = 2; z < 60; z += 12) place(level, from, x, 0, z + x % 5, x, 1, z + x % 5 + 7, STONE);
        }
        var kinds = new ArrayList<String>(ServerConfig.RUST_AI_KINDS.get());
        var spawned = new ArrayList<net.minecraft.world.entity.Entity>();
        double[] sum = {0, 0}, worst = {0, 0};
        long[] last = {0}, tick = {0};
        test.onEachTick(() -> {
            hold(level, chunks);
            if (!ticks(level, chunks)) return;
            long now = System.nanoTime(), t = ++tick[0];
            if (t == 1) {
                ServerConfig.RUST_AI.set(rust);
                RustAi.fullDetail = true;
                var random = new java.util.Random(7);
                for (int i = 0; i < 8; i++) {
                    var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
                    villager.setPos(Vec3.atBottomCenterOf(from.offset(4 + i % 4 * 18, 0, 6 + i / 4 * 50)));
                    villager.setInvulnerable(true);
                    spawned.add(villager);
                }
                for (int i = 0; i < count; i++) {
                    var husk = test.spawn(EntityType.HUSK, 1, 1, 1);
                    husk.setPos(Vec3.atBottomCenterOf(from.offset(1 + random.nextInt(62), 0, 1 + random.nextInt(62))));
                    husk.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(64);
                    spawned.add(husk);
                }
            }
            if (t > 100) {
                double ms = (now - last[0]) / 1e6, ai = rust ? RustAi.nanos / 1e6 : 0;
                sum[0] += ms;
                worst[0] = Math.max(worst[0], ms);
                sum[1] += ai;
                worst[1] = Math.max(worst[1], ai);
            }
            last[0] = now;
            if (t < 300) return;
            RealHumanCraft.LOG.info(String.format("BENCH %s: tick mean %.1f ms worst %.1f ms; RustAi.tick mean %.2f worst %.2f ms; on Rust %d",
                    name, sum[0] / 200, worst[0], sum[1] / 200, worst[1], RustAi.BRAINS.size()));
            ServerConfig.RUST_AI.set(true);
            ServerConfig.RUST_AI_KINDS.set(kinds);
            RustAi.fullDetail = false;
            spawned.forEach(net.minecraft.world.entity.Entity::discard);
            place(level, from, 0, -1, 0, 63, 2, 63, Blocks.AIR.defaultBlockState());
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
            test.succeed();
        });
    }

    private AiTests() {}
}
