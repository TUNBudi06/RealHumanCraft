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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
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
    private record Arena(ServerLevel level, BlockPos from, List<ChunkPos> chunks, List<Mob> mobs) {
        static Arena build(GameTestHelper test, BiConsumer<ServerLevel, BlockPos> course) {
            var level = test.getLevel();
            var from = test.absolutePos(new BlockPos(1, 80, 1));
            var chunks = forced(level, from.offset(-2, 0, -4), from.offset(12, 0, 4));
            place(level, from, -2, -6, -4, 12, -1, 4, STONE);
            place(level, from, -2, 0, -4, 12, 2, 4, STONE);
            place(level, from, -1, 0, -3, 11, 2, 3, Blocks.AIR.defaultBlockState());
            course.accept(level, from);
            return new Arena(level, from, chunks, new java.util.ArrayList<>());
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
                // The next test stands here at once: whoever flew off, and what they shot, must not reach it.
                level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(from).inflate(48), e -> e instanceof Mob m && mobs.contains(m) || e instanceof net.minecraft.world.entity.projectile.Projectile shot && mobs.contains(shot.getOwner())).forEach(net.minecraft.world.entity.Entity::discard);
                place(level, from, -2, -6, -4, 12, 4, 4, Blocks.AIR.defaultBlockState());
                chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
                end.run();
            });
        }

        /** A husk that notices nobody by itself, so that only the test says where it goes. */
        Husk husk(GameTestHelper test) {
            return mob(test, EntityType.HUSK, 0, 0);
        }

        /** The same for any kind Rust runs; a helmet keeps the sun off. */
        <T extends Mob> T mob(GameTestHelper test, EntityType<T> type, int x, int z) {
            var mob = test.spawn(type, 1, 1, 1);
            mob.setPos(at(x, 0, z));
            mobs.add(mob);
            mob.setCanPickUpLoot(false);
            if (type != EntityType.HUSK) mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(0.1);
            RustAi.fullDetail = true;
            return mob;
        }

        /** Someone to fight who stands still, looks west and, unless told, cannot be hurt. */
        Husk foe(GameTestHelper test, int x, int z) {
            var foe = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
            foe.setPos(at(x, 0, z));
            // Not invulnerable: nobody goes for the invulnerable.
            foe.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, -1, 4));
            foe.setYRot(90);
            foe.yHeadRot = foe.yBodyRot = 90;
            return foe;
        }

        /** Fails with {@code why} unless {@code done} within {@code limit} ticks. */
        void until(GameTestHelper test, int limit, java.util.function.LongPredicate done, java.util.function.Supplier<String> why) {
            boolean[] passed = {false};
            String[] end = {""};
            run(test, tick -> {
                if (tick < 3) return false;
                passed[0] = done.test(tick);
                if (!passed[0] && tick < limit) return false;
                end[0] = why.get();
                return true;
            }, () -> {
                test.assertTrue(passed[0], end[0]);
                test.succeed();
            });
        }
    }

    private static boolean unhurt(Mob husk) {
        return husk.getHealth() == husk.getMaxHealth() && !husk.isOnFire() && husk.getTicksFrozen() == 0;
    }

    /** Fails the test if it is not Rust's, or a goal of the game's own is back. */
    private static void onlyRust(GameTestHelper test, Mob husk) {
        test.assertTrue(RustAi.runs(husk) && husk.goalSelector.getAvailableGoals().stream().allMatch(g -> Clever.ours(g.getGoal())) && husk.targetSelector.getAvailableGoals().isEmpty(),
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
        all.forEach((name, course) -> tests.add(function(name.toLowerCase(java.util.Locale.ROOT) + "byrustai", true, test -> arrives(test, course, EntityType.HUSK, true))));
        for (var type : new EntityType<?>[] {EntityType.SKELETON, EntityType.CREEPER, EntityType.SPIDER, EntityType.CAVE_SPIDER,
                EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.WITCH, EntityType.ENDERMAN,
                EntityType.DROWNED, EntityType.SILVERFISH, EntityType.ENDERMITE, EntityType.BLAZE}) {
            @SuppressWarnings("unchecked")
            var kind = (EntityType<? extends Mob>) type;
            all.forEach((name, course) -> {
                // Nearly three blocks tall: it has no way through a doorway.
                if (kind == (EntityType<?>) EntityType.ENDERMAN && name.toLowerCase(java.util.Locale.ROOT).contains("door")) return;
                String test = name.toLowerCase(java.util.Locale.ROOT) + EntityType.getKey(kind).getPath().replace("_", "") + "byrustai";
                tests.add(function(test, true, t -> arrives(t, course, kind, true)));
            });
        }
        more().forEach((name, course) -> tests.add(function(name.toLowerCase(java.util.Locale.ROOT) + "byvanillaai", false, test -> arrives(test, course, EntityType.HUSK, false))));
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

    private static void arrives(GameTestHelper test, BiConsumer<ServerLevel, BlockPos> course, EntityType<? extends Mob> type, boolean rust) {
        var arena = Arena.build(test, course);
        Mob husk = rust ? arena.mob(test, type, 0, 0) : test.spawnWithNoFreeWill(type, 1, 1, 1);
        husk.setPos(arena.at(0, 0, 0));
        var goal = arena.at(10, 0, 0);
        String[] end = {""};
        boolean[] passed = {false};
        // An idle silverfish may creep into the stone, as the game's own, while the chunks are still loading: it has somewhere to be.
        boolean[] sent = {false};
        if (rust && type == EntityType.SILVERFISH) test.onEachTick(() -> {
            if (sent[0] || !husk.isAlive()) return;
            RustAi.sync();
            RustAi.go(husk, husk.position());
        });
        arena.run(test, tick -> {
            // One tick for it to be taken over.
            if (tick < 3) return false;
            if (rust) onlyRust(test, husk);
            boolean arrived = husk.position().distanceTo(goal) < 1.4;
            sent[0] = true;
            if (rust) RustAi.go(husk, goal);
            else if (tick % 5 == 0) husk.getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
            if (!arrived && unhurt(husk) && tick < ARRIVES) return false;
            passed[0] = arrived && unhurt(husk);
            end[0] = "at " + husk.position().subtract(arena.at(0, 0, 0)) + " after " + tick + " ticks, unhurt " + unhurt(husk) + " health " + husk.getHealth() + "/" + husk.getMaxHealth() + " fire " + husk.getRemainingFireTicks() + " by " + (husk.getLastDamageSource() == null ? null : husk.getLastDamageSource().getMsgId()) + ServerTests.where(husk);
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

    private static final EntityType<?>[] MORE = {EntityType.SKELETON, EntityType.STRAY, EntityType.BOGGED, EntityType.WITHER_SKELETON, EntityType.CREEPER, EntityType.SPIDER, EntityType.CAVE_SPIDER,
            EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.WITCH, EntityType.ENDERMAN, EntityType.IRON_GOLEM,
            EntityType.DROWNED, EntityType.PHANTOM, EntityType.BLAZE, EntityType.GHAST, EntityType.VEX, EntityType.SLIME, EntityType.MAGMA_CUBE, EntityType.SILVERFISH, EntityType.ENDERMITE};

    private static int arrows(Arena arena) {
        return arena.level.getEntitiesOfClass(AbstractArrow.class, new AABB(arena.at(-2, -2, -4), arena.at(12, 4, 4)), a -> true).size();
    }

    private static <T extends AbstractSkeleton> T archer(GameTestHelper test, Arena arena, EntityType<T> type, int x, int z) {
        var archer = arena.mob(test, type, x, z);
        archer.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        archer.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(16);
        return archer;
    }

    private static <T extends Mob> T fighter(GameTestHelper test, Arena arena, EntityType<T> type, int x, int z) {
        var mob = arena.mob(test, type, x, z);
        mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(16);
        return mob;
    }

    private static double off(Arena arena, net.minecraft.world.entity.Entity e) {
        return e.getX() - arena.from.getX();
    }

    @GameTest(template = "empty", batch = "anarcherkeepsitsdistanceandshoots", timeoutTicks = 1600)
    public static void anArcherKeepsItsDistanceAndShootsanArcherKeepsItsDistanceAndShoots(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var archer = archer(test, arena, EntityType.SKELETON, 5, 0);
        var foe = arena.foe(test, 8, 0);
        boolean[] shot = {false}, backed = {false};
        arena.until(test, 200, tick -> {
            archer.setTarget(foe);
            if (tick == 3) onlyRust(test, archer);
            shot[0] |= arrows(arena) > 0;
            backed[0] |= archer.distanceTo(foe) > 5.5;
            return shot[0] && backed[0];
        }, () -> "shot " + shot[0] + ", backed " + backed[0] + " to " + archer.distanceTo(foe));
    }

    @GameTest(template = "empty", batch = "anarcherdoesnotbackoveracliff", timeoutTicks = 1600)
    public static void anArcherDoesNotBackOverACliffanArcherDoesNotBackOverACliff(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> place(level, from, -1, -6, -3, 2, -1, 3, Blocks.AIR.defaultBlockState()));
        var archer = archer(test, arena, EntityType.STRAY, 3, 0);
        var foe = arena.foe(test, 6, 0);
        double[] lowest = {archer.getY()};
        arena.until(test, 120, tick -> {
            archer.setTarget(foe);
            lowest[0] = Math.min(lowest[0], archer.getY());
            return tick >= 120 && lowest[0] > arena.from.getY() - 0.5;
        }, () -> "fell to " + (lowest[0] - arena.from.getY()));
    }

    @GameTest(template = "empty", batch = "anarchertakescoverandcomesoutagain", timeoutTicks = 1600)
    public static void anArcherTakesCoverAndComesOutAgainanArcherTakesCoverAndComesOutAgain(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> place(level, from, 2, 0, 1, 2, 2, 2, STONE));
        var archer = archer(test, arena, EntityType.SKELETON, 0, 0);
        var foe = arena.foe(test, 9, 0);
        var seen = new java.util.HashSet<java.util.UUID>();
        boolean[] hid = {false};
        arena.until(test, 400, tick -> {
            archer.setTarget(foe);
            arena.level.getEntitiesOfClass(AbstractArrow.class, new AABB(arena.at(-2, -2, -4), arena.at(12, 4, 4)), a -> true).forEach(a -> seen.add(a.getUUID()));
            if (!seen.isEmpty() && !foe.hasLineOfSight(archer)) hid[0] = true;
            return hid[0] && seen.size() >= 2;
        }, () -> "arrows " + seen.size() + ", hid " + hid[0] + " at " + archer.position().subtract(arena.at(0, 0, 0)) + ServerTests.where(archer));
    }

    /** In a corridor with a friend in the middle of it there is no shot to be had. */
    @GameTest(template = "empty", batch = "anarcherdoesnotshootthroughafriend", timeoutTicks = 1600)
    public static void anArcherDoesNotShootThroughAFriendanArcherDoesNotShootThroughAFriend(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {
            place(level, from, -1, 0, -1, 11, 2, -1, STONE);
            place(level, from, -1, 0, 1, 11, 2, 1, STONE);
        });
        var archer = archer(test, arena, EntityType.BOGGED, 0, 0);
        var foe = arena.foe(test, 10, 0);
        var friend = arena.foe(test, 5, 0);
        arena.until(test, 120, tick -> {
            archer.setTarget(foe);
            return tick >= 120 && arrows(arena) == 0 && friend.getHealth() == friend.getMaxHealth();
        }, () -> "arrows " + arrows(arena) + ", friend " + friend.getHealth());
    }

    @GameTest(template = "empty", batch = "ahurtarmdrawsnobow", timeoutTicks = 1600)
    public static void aHurtArmDrawsNoBowaHurtArmDrawsNoBow(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var archer = archer(test, arena, EntityType.SKELETON, 0, 0);
        var foe = arena.foe(test, 9, 0);
        arena.until(test, 120, tick -> {
            archer.setTarget(foe);
            if (tick == 3) Injuries.hit(archer, new Injuries.Blow(Injuries.Kind.BLUNT, 9, "left_upper_arm", archer.getEyePosition(), null, null, true));
            return tick >= 100 && Vitals.armHurt(archer) && !archer.isUsingItem() && arrows(arena) == 0;
        }, () -> "arm hurt " + Vitals.armHurt(archer) + ", drawing " + archer.isUsingItem() + ", arrows " + arrows(arena));
    }

    @GameTest(template = "empty", batch = "askeletonwithaswordstrikes", timeoutTicks = 1600)
    public static void aSkeletonWithASwordStrikesaSkeletonWithASwordStrikes(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var skeleton = fighter(test, arena, EntityType.WITHER_SKELETON, 0, 0);
        skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
        var foe = arena.foe(test, 7, 0);
        foe.removeAllEffects();
        arena.until(test, 200, tick -> {
            skeleton.setTarget(foe);
            return !Injuries.of(foe).isEmpty();
        }, () -> "never struck" + ServerTests.where(skeleton));
    }

    @GameTest(template = "empty", batch = "wolvesandcatsarekeptawayfrom", timeoutTicks = 1600)
    public static void wolvesAndCatsAreKeptAwayFromwolvesAndCatsAreKeptAwayFrom(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var skeleton = arena.mob(test, EntityType.SKELETON, 3, -2);
        var creeper = arena.mob(test, EntityType.CREEPER, 3, 2);
        var wolf = test.spawnWithNoFreeWill(EntityType.WOLF, 1, 1, 1);
        wolf.setPos(arena.at(1, 0, -2));
        var cat = test.spawnWithNoFreeWill(EntityType.CAT, 1, 1, 1);
        cat.setPos(arena.at(1, 0, 2));
        arena.until(test, 200, tick -> skeleton.distanceTo(wolf) > 5 && creeper.distanceTo(cat) > 5,
                () -> "from the wolf " + skeleton.distanceTo(wolf) + ", from the cat " + creeper.distanceTo(cat));
    }

    @GameTest(template = "empty", batch = "acreepercomesfrombehindandgivesup", timeoutTicks = 1600)
    public static void aCreeperComesFromBehindAndGivesUpaCreeperComesFromBehindAndGivesUp(GameTestHelper test) {
        // Wider than the other arenas: going round wants room.
        var arena = Arena.build(test, (level, from) -> {
            place(level, from, -2, -1, -8, 12, -1, 8, STONE);
            place(level, from, -2, 0, -7, 12, 2, 7, Blocks.AIR.defaultBlockState());
        });
        var creeper = fighter(test, arena, EntityType.CREEPER, 0, 0);
        var foe = arena.foe(test, 7, 0);
        double[] faced = {2};
        long[] swelled = {0};
        var trace = new StringBuilder();
        arena.until(test, 300, tick -> {
            creeper.setTarget(foe);
            if (tick % 8 == 0) trace.append(creeper.position().subtract(arena.at(0, 0, 0)).multiply(10, 0, 10).toString()).append(ServerTests.where(creeper));
            if (swelled[0] == 0 && creeper.getSwellDir() > 0) {
                swelled[0] = tick;
                // It looks west: the cosine between that and the way to the creeper.
                faced[0] = -(creeper.getX() - foe.getX()) / Math.max(0.01, Math.hypot(creeper.getX() - foe.getX(), creeper.getZ() - foe.getZ()));
                foe.setPos(arena.at(off(arena, creeper) < 5 ? 11 : -1, 0, 0));
            }
            boolean gaveUp = swelled[0] > 0 && tick > swelled[0] + 3 && creeper.getSwellDir() < 0 && creeper.isAlive();
            // Also when it failed: left alive, it would go and blow up in another test.
            if (gaveUp || tick >= 300 || swelled[0] > 0 && faced[0] >= 0.45) {
                creeper.discard();
                foe.discard();
                place(arena.level, arena.from, -2, -6, -8, 12, 2, 8, Blocks.AIR.defaultBlockState());
            }
            return gaveUp;
        }, () -> "swelled at " + swelled[0] + " faced " + faced[0] + ", dir " + creeper.getSwellDir());
        test.onEachTick(() -> {
            if (swelled[0] > 0) test.assertTrue(faced[0] < 0.45, "came from the front, " + faced[0] + " " + trace);
        });
    }

    /** Alone in its batch: it blows up. */
    @GameTest(template = "empty", batch = "acreeperexplodes", timeoutTicks = 1600)
    public static void aCreeperExplodesaCreeperExplodes(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var creeper = fighter(test, arena, EntityType.CREEPER, 0, 0);
        var foe = arena.foe(test, 6, 0);
        arena.until(test, 300, tick -> {
            creeper.setTarget(foe);
            return !creeper.isAlive();
        }, () -> "still there, dir " + creeper.getSwellDir() + " at " + creeper.distanceTo(foe));
    }

    @GameTest(template = "empty", batch = "aspidergoesoverawall", timeoutTicks = 1600)
    public static void aSpiderGoesOverAWallaSpiderGoesOverAWall(GameTestHelper test) {
        overAWall(test, EntityType.SPIDER);
    }

    @GameTest(template = "empty", batch = "acavespidergoesoverawall", timeoutTicks = 1600)
    public static void aCaveSpiderGoesOverAWallaCaveSpiderGoesOverAWall(GameTestHelper test) {
        overAWall(test, EntityType.CAVE_SPIDER);
    }

    private static <T extends Mob> void overAWall(GameTestHelper test, EntityType<T> type) {
        var arena = Arena.build(test, (level, from) -> place(level, from, 5, 0, -3, 5, 2, 3, STONE));
        var spider = arena.mob(test, type, 0, 0);
        var goal = arena.at(9, 0, 0);
        double[] highest = {0};
        arena.until(test, ARRIVES, tick -> {
            RustAi.go(spider, goal);
            highest[0] = Math.max(highest[0], spider.getY() - arena.from.getY());
            return spider.position().distanceTo(goal) < 1.6 && highest[0] > 2.5;
        }, () -> "highest " + highest[0] + " at " + spider.position().subtract(arena.at(0, 0, 0)) + ServerTests.where(spider));
    }

    /** A wall to the roof with a gap in it: a spider wants two wide, a cave spider makes do with one. */
    @GameTestGenerator
    public static Collection<TestFunction> aiGaps() {
        List<TestFunction> tests = new ArrayList<>();
        tests.add(function("aspiderpassesagaptwowide", true, test -> gap(test, EntityType.SPIDER, 1, true)));
        tests.add(function("aspiderdoesnotfitagaponewide", true, test -> gap(test, EntityType.SPIDER, 0, false)));
        tests.add(function("acavespiderfitsagaponewide", true, test -> gap(test, EntityType.CAVE_SPIDER, 0, true)));
        tests.add(function("agolempassesagatetwowide", true, test -> gap(test, EntityType.IRON_GOLEM, 1, 2, true)));
        tests.add(function("agolemdoesnotfitadoorway", true, test -> gap(test, EntityType.IRON_GOLEM, 0, 2, false)));
        tests.add(function("agolemdoesnotduckunderalintel", true, test -> gap(test, EntityType.IRON_GOLEM, 1, 1, false)));
        return tests;
    }

    private static <T extends Mob> void gap(GameTestHelper test, EntityType<T> type, int to, boolean fits) {
        gap(test, type, to, 1, fits);
    }

    /** A wall three high with a hole in it from z 0 to {@code to}, up to height {@code top}. */
    private static <T extends Mob> void gap(GameTestHelper test, EntityType<T> type, int to, int top, boolean fits) {
        var arena = Arena.build(test, (level, from) -> {
            place(level, from, -2, 3, -4, 12, 3, 4, STONE);
            place(level, from, 5, 0, -3, 5, 2, 3, STONE);
            place(level, from, 5, 0, 0, 5, top, to, Blocks.AIR.defaultBlockState());
        });
        var spider = arena.mob(test, type, 0, 0);
        var goal = arena.at(9, 0, 0);
        arena.until(test, ARRIVES, tick -> {
            RustAi.go(spider, goal);
            boolean through = off(arena, spider) > 6;
            test.assertTrue(fits || !through, "squeezed through");
            return fits ? spider.position().distanceTo(goal) < 1.6 : tick >= 150;
        }, () -> "at " + spider.position().subtract(arena.at(0, 0, 0)) + ServerTests.where(spider));
    }

    @GameTest(template = "empty", batch = "aspiderleapsatitsfoe", timeoutTicks = 1600)
    public static void aSpiderLeapsAtItsFoeaSpiderLeapsAtItsFoe(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var spider = fighter(test, arena, EntityType.SPIDER, 2, 0);
        var foe = arena.foe(test, 8, 0);
        double[] most = {0};
        arena.until(test, 200, tick -> {
            spider.setTarget(foe);
            most[0] = Math.max(most[0], spider.getY() - arena.from.getY());
            return most[0] > 0.6;
        }, () -> "rose " + most[0] + ServerTests.where(spider));
    }

    /** Every further kind: Rust's alone, back to the game's own with its goals, and to Rust again. */
    @GameTest(template = "empty", batch = "thefurtherkindsswitchbothways", timeoutTicks = 1600)
    public static void theFurtherKindsSwitchBothWaystheFurtherKindsSwitchBothWays(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        List<Mob> mobs = new ArrayList<>();
        for (int i = 0; i < MORE.length; i++) {
            @SuppressWarnings("unchecked")
            var type = (EntityType<? extends Mob>) MORE[i];
            mobs.add(arena.mob(test, type, i % 11, i % 3 - 1));
        }
        arena.until(test, 10, tick -> {
            if (tick < 5) return false;
            mobs.forEach(m -> onlyRust(test, m));
            var server = arena.level.getServer();
            var source = server.createCommandSourceStack().withSuppressedOutput();
            var first = new ArrayList<String>(ServerConfig.RUST_AI_KINDS.get());
            var more = new ArrayList<String>(ServerConfig.RUST_AI_MORE.get());
            var vanilla = new ArrayList<String>(ServerConfig.RUST_AI_VANILLA.get());
            for (var mob : mobs) {
                server.getCommands().performPrefixedCommand(source, "bodysim ai " + RustAi.id(mob.getType()) + " vanilla");
                test.assertTrue(!RustAi.runs(mob) && !mob.goalSelector.getAvailableGoals().isEmpty() && !mob.targetSelector.getAvailableGoals().isEmpty(), "goals not back: " + mob);
                server.getCommands().performPrefixedCommand(source, "bodysim ai " + RustAi.id(mob.getType()) + " rust");
                onlyRust(test, mob);
            }
            ServerConfig.RUST_AI_KINDS.set(first);
            ServerConfig.RUST_AI_MORE.set(more);
            // A kind taken out of an old list is carried over to the new one, once.
            ServerConfig.RUST_AI_MORE.set(more.stream().filter(k -> !k.equals("minecraft:creeper")).toList());
            ServerConfig.migrate();
            boolean moved = ServerConfig.RUST_AI_VANILLA.get().contains("minecraft:creeper") && ServerConfig.RUST_AI_MORE.get().contains("minecraft:creeper");
            ServerConfig.RUST_AI_VANILLA.set(vanilla);
            test.assertTrue(moved, "an old choice was lost");
            return true;
        }, () -> "did not switch");
    }

    // --- The drowned, the fliers, the hoppers --------------------------------

    /** Forces a wide square about an arena, for those who fly out of it; to be let go of by the caller. */
    private static List<ChunkPos> wide(Arena arena) {
        return forced(arena.level, arena.from.offset(-32, 0, -32), arena.from.offset(40, 0, 32));
    }

    private static <T extends net.minecraft.world.entity.Entity> int seen(Arena arena, Class<T> kind, java.util.Set<Integer> ids) {
        arena.level.getEntitiesOfClass(kind, new net.minecraft.world.phys.AABB(arena.from).inflate(24)).forEach(e -> ids.add(e.getId()));
        return ids.size();
    }

    /** A wall across a pool with a hole near its floor: only a way through the water gets past it. */
    @GameTest(template = "empty", batch = "adrownedswimsthroughagapandout", timeoutTicks = 1600)
    public static void aDrownedSwimsThroughAGapAndOut(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {
            place(level, from, 2, -4, -3, 8, -1, 3, Blocks.WATER.defaultBlockState());
            place(level, from, 5, -4, -3, 5, 2, 3, STONE);
            place(level, from, 5, -4, 1, 5, -2, 1, Blocks.WATER.defaultBlockState());
        });
        var drowned = fighter(test, arena, EntityType.DROWNED, 3, -2);
        drowned.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(32);
        // To the floor of the pool, or it would only fall in.
        drowned.setPos(arena.at(3, -4, -2));
        var foe = arena.foe(test, 10, 0);
        arena.until(test, 900, tick -> {
            drowned.setTarget(foe);
            if (tick == 3) onlyRust(test, drowned);
            return drowned.distanceTo(foe) < 2;
        }, () -> "did not come, at " + drowned.position().subtract(arena.at(0, 0, 0)) + " swims " + drowned.isSwimming() + ServerTests.where(drowned));
    }

    @GameTest(template = "empty", batch = "adrownedthrowsfromadistance", timeoutTicks = 1600)
    public static void aDrownedThrowsFromADistance(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var drowned = armed(test, arena, EntityType.DROWNED, 6, 0, Items.TRIDENT);
        var foe = arena.foe(test, 9, 0);
        var thrown = new java.util.HashSet<Integer>();
        arena.until(test, 300, tick -> {
            drowned.setTarget(foe);
            return seen(arena, net.minecraft.world.entity.projectile.ThrownTrident.class, thrown) >= 2 && drowned.distanceTo(foe) > 4.5;
        }, () -> "thrown " + thrown.size() + ", distance " + drowned.distanceTo(foe));
    }

    @GameTest(template = "empty", batch = "aphantomcirclesandswoops", timeoutTicks = 1600)
    public static void aPhantomCirclesAndSwoops(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var chunks = wide(arena);
        var phantom = arena.mob(test, EntityType.PHANTOM, 2, 0);
        phantom.setPos(arena.at(2, 12, 0));
        // Phantoms burn by day whatever they wear.
        phantom.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1));
        var foe = arena.foe(test, 6, 0);
        double[] high = {0};
        arena.until(test, 900, tick -> {
            hold(arena.level, chunks);
            phantom.setTarget(foe);
            if (tick == 3) onlyRust(test, phantom);
            high[0] = Math.max(high[0], phantom.getY() - foe.getY());
            boolean done = high[0] > 10 && foe.getLastHurtByMob() == phantom;
            if (done || tick >= 899) chunks.forEach(c -> arena.level.setChunkForced(c.x, c.z, false));
            return done;
        }, () -> "height " + high[0] + ", struck " + foe.getLastHurtByMob() + ", at " + phantom.position().subtract(foe.position()) + " alive " + phantom.isAlive() + " rust " + RustAi.runs(phantom));
    }

    @GameTest(template = "empty", batch = "ablazeloosesvolleysfromadistance", timeoutTicks = 1600)
    public static void aBlazeLoosesVolleysFromADistance(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var blaze = fighter(test, arena, EntityType.BLAZE, 1, 0);
        var foe = arena.foe(test, 9, 0);
        var balls = new java.util.HashSet<Integer>();
        arena.until(test, 400, tick -> {
            blaze.setTarget(foe);
            if (tick == 3) onlyRust(test, blaze);
            return seen(arena, net.minecraft.world.entity.projectile.SmallFireball.class, balls) >= 3 && blaze.distanceTo(foe) > 5;
        }, () -> "fireballs " + balls.size() + ", distance " + blaze.distanceTo(foe));
    }

    @GameTest(template = "empty", batch = "aghastdriftsandfires", timeoutTicks = 1600)
    public static void aGhastDriftsAndFires(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var chunks = wide(arena);
        var ghast = arena.mob(test, EntityType.GHAST, 0, 0);
        ghast.setPos(arena.at(-8, 3, 0));
        ghast.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(64);
        var foe = arena.foe(test, 9, 0);
        var start = ghast.position();
        var balls = new java.util.HashSet<Integer>();
        double[] drifted = {0};
        arena.until(test, 600, tick -> {
            hold(arena.level, chunks);
            ghast.setTarget(foe);
            // Its drifting has no bounds; far off or under the floor it sees nobody.
            if (ghast.position().distanceTo(start) > 8) ghast.setPos(start);
            if (tick == 3) onlyRust(test, ghast);
            drifted[0] = Math.max(drifted[0], ghast.position().distanceTo(start));
            boolean done = seen(arena, net.minecraft.world.entity.projectile.LargeFireball.class, balls) > 0 && drifted[0] > 1;
            if (done || tick >= 599) {
                chunks.forEach(c -> arena.level.setChunkForced(c.x, c.z, false));
                ghast.discard();
            }
            return done;
        }, () -> "fireballs " + balls.size() + ", drifted " + drifted[0] + ServerTests.where(ghast));
    }

    @GameTest(template = "empty", batch = "avexcharges", timeoutTicks = 1600)
    public static void aVexCharges(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> place(level, from, 4, 0, -3, 4, 2, 3, STONE));
        // It drifts several blocks about where it was called, past the arena's own chunks.
        var chunks = wide(arena);
        var vex = fighter(test, arena, EntityType.VEX, 1, 0);
        var foe = arena.foe(test, 8, 0);
        arena.until(test, 400, tick -> {
            hold(arena.level, chunks);
            vex.setTarget(foe);
            if (tick == 3) onlyRust(test, vex);
            boolean done = foe.getLastHurtByMob() == vex;
            if (done || tick >= 399) chunks.forEach(c -> arena.level.setChunkForced(c.x, c.z, false));
            return done;
        }, () -> "did not strike through the wall, at " + vex.position().subtract(foe.position()) + " charging " + vex.isCharging() + " alive " + vex.isAlive()
                + " brain " + (RustAi.runs(vex) ? java.util.Arrays.toString(RustAi.BRAINS.get(vex).memory) : "not Rust's"));
    }

    @GameTest(template = "empty", batch = "aslimehopstoitsprey", timeoutTicks = 1600)
    public static void aSlimeHopsToItsPrey(GameTestHelper test) {
        hops(test, EntityType.SLIME);
    }

    @GameTest(template = "empty", batch = "amagmacubehopstoitsprey", timeoutTicks = 1600)
    public static void aMagmaCubeHopsToItsPrey(GameTestHelper test) {
        hops(test, EntityType.MAGMA_CUBE);
    }

    private static <T extends net.minecraft.world.entity.monster.Slime> void hops(GameTestHelper test, EntityType<T> type) {
        var arena = Arena.build(test, (level, from) -> place(level, from, 4, 0, -3, 4, 0, 1, STONE));
        var slime = fighter(test, arena, type, 1, -1);
        slime.setSize(2, true);
        slime.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(16);
        var foe = arena.foe(test, 8, -1);
        boolean[] hopped = {false};
        arena.until(test, 800, tick -> {
            slime.setTarget(foe);
            if (tick == 3) onlyRust(test, slime);
            hopped[0] |= tick > 20 && !slime.onGround();
            return hopped[0] && slime.distanceTo(foe) < 2;
        }, () -> "hopped " + hopped[0] + ServerTests.where(slime));
    }

    @GameTest(template = "empty", batch = "astrucksilverfishcallstheothers", timeoutTicks = 1600)
    public static void aStruckSilverfishCallsTheOthers(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> place(level, from, 6, 0, 0, 6, 0, 0, Blocks.INFESTED_STONE.defaultBlockState()));
        var fish = fighter(test, arena, EntityType.SILVERFISH, 3, 0);
        var foe = arena.foe(test, 1, 2);
        arena.until(test, 200, tick -> {
            if (tick == 5) fish.setLastHurtByMob(foe);
            return tick > 5 && !arena.level.getBlockState(arena.from.offset(6, 0, 0)).is(Blocks.INFESTED_STONE);
        }, () -> "the block still hides it" + ServerTests.where(fish));
    }

    // --- Illagers, witches, endermen, golems --------------------------------

    private static <T extends Mob> T armed(GameTestHelper test, Arena arena, EntityType<T> type, int x, int z, net.minecraft.world.item.Item weapon) {
        var mob = arena.mob(test, type, x, z);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon));
        // It also bounds how far the game's own navigation looks.
        mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(32);
        return mob;
    }

    @GameTest(template = "empty", batch = "apillagerkeepsawayandshoots", timeoutTicks = 1600)
    public static void aPillagerKeepsAwayAndShoots(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var foe = arena.foe(test, 10, 0);
        var pillager = armed(test, arena, EntityType.PILLAGER, 6, 0, Items.CROSSBOW);
        arena.until(test, 400, tick -> {
            onlyRust(test, pillager);
            pillager.setTarget(foe);
            return arrows(arena) > 0 && pillager.distanceTo(foe) > 5.5;
        }, () -> "arrows " + arrows(arena) + ", distance " + pillager.distanceTo(foe) + ", drawn " + pillager.getTicksUsingItem() + ServerTests.where(pillager));
    }

    @GameTest(template = "empty", batch = "apillagerdoesnotshootthroughafriend", timeoutTicks = 1600)
    public static void aPillagerDoesNotShootThroughAFriend(GameTestHelper test) {
        // A passage one wide, so that there is no going round.
        var arena = Arena.build(test, (level, from) -> {
            place(level, from, -1, 0, -1, 11, 2, -1, STONE);
            place(level, from, -1, 0, 1, 11, 2, 1, STONE);
        });
        var foe = arena.foe(test, 10, 0);
        var friend = test.spawnWithNoFreeWill(EntityType.VINDICATOR, 1, 1, 1);
        friend.setPos(arena.at(6, 0, 0));
        var pillager = armed(test, arena, EntityType.PILLAGER, 0, 0, Items.CROSSBOW);
        boolean[] wound = {false};
        arena.until(test, 200, tick -> {
            pillager.setTarget(foe);
            friend.setPos(arena.at(6, 0, 0));
            wound[0] |= net.minecraft.world.item.CrossbowItem.isCharged(pillager.getMainHandItem());
            test.assertTrue(arrows(arena) == 0, "shot through a friend");
            return wound[0] && tick > 100;
        }, () -> "never wound the crossbow" + ServerTests.where(pillager));
    }

    @GameTest(template = "empty", batch = "avindicatorcomesfromthesideandpillagersspread", timeoutTicks = 1600)
    public static void aVindicatorComesFromTheSideAndPillagersSpread(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var foe = arena.foe(test, 8, 0);
        var front = test.spawnWithNoFreeWill(EntityType.VINDICATOR, 1, 1, 1);
        front.setPos(arena.at(7, 0, 0));
        front.setTarget(foe);
        var vindicator = armed(test, arena, EntityType.VINDICATOR, 1, 0, Items.IRON_AXE);
        var one = armed(test, arena, EntityType.PILLAGER, -1, 2, Items.CROSSBOW);
        var two = armed(test, arena, EntityType.PILLAGER, -1, 2, Items.CROSSBOW);
        two.setPos(one.position().add(0.3, 0, 0.3));
        double[] aside = {0, 0};
        arena.until(test, 300, tick -> {
            vindicator.setTarget(foe);
            one.setTarget(foe);
            two.setTarget(foe);
            front.setTarget(foe);
            if (vindicator.distanceTo(foe) < 3) aside[0] = Math.max(aside[0], Math.abs(vindicator.getZ() - foe.getZ()));
            aside[1] = Math.max(aside[1], one.distanceTo(two));
            return aside[0] > 1 && aside[1] > 1.3;
        }, () -> "aside " + aside[0] + ", pillagers apart " + aside[1] + ServerTests.where(vindicator));
    }

    /** Raids, patrols: the game's own goals run them, and Rust has the mob again when they are over. */
    @GameTest(template = "empty", batch = "arraidandapatrolstayonthegamesgoals", timeoutTicks = 1600)
    public static void aRaidAndAPatrolStayOnTheGamesGoals(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var raider = armed(test, arena, EntityType.VINDICATOR, 0, -2, Items.IRON_AXE);
        var leader = armed(test, arena, EntityType.PILLAGER, 0, 2, Items.CROSSBOW);
        var follower = armed(test, arena, EntityType.PILLAGER, 1, 2, Items.CROSSBOW);
        var centre = BlockPos.containing(arena.at(10, 0, -2));
        var raid = new net.minecraft.world.entity.raid.Raid(987654, arena.level, centre);
        // Far off: within ten blocks of it a leader picks another place at random.
        var bound = BlockPos.containing(arena.at(200, 0, 2));
        double[] start = {0, 0};
        boolean[] over = {false};
        arena.until(test, 600, tick -> {
            if (tick == 5) {
                onlyRust(test, raider);
                raider.setCurrentRaid(raid);
                leader.setPatrolLeader(true);
                leader.setPatrolTarget(bound);
                start[0] = raider.getX();
                start[1] = follower.getX();
            }
            if (tick < 8 || over[0]) return over[0] && RustAi.runs(raider);
            test.assertTrue(!RustAi.runs(raider) && !RustAi.runs(leader) && !raider.goalSelector.getAvailableGoals().isEmpty(), "a raider or leader on Rust");
            if (raider.getX() - start[0] > 4 && follower.getX() - start[1] > 3 && !RustAi.runs(follower)) {
                raider.setCurrentRaid(null);
                over[0] = true;
            }
            return false;
        }, () -> "raider " + (raider.getX() - start[0]) + ", follower " + (follower.getX() - start[1]) + ", over " + over[0]);
    }

    @GameTest(template = "empty", batch = "awitchthrowsfromadistance", timeoutTicks = 1600)
    public static void aWitchThrowsFromADistance(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var foe = arena.foe(test, 10, 0);
        var witch = arena.mob(test, EntityType.WITCH, 6, 0);
        witch.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(32);
        boolean[] thrown = {false};
        arena.until(test, 400, tick -> {
            onlyRust(test, witch);
            witch.setTarget(foe);
            thrown[0] |= !arena.level.getEntitiesOfClass(net.minecraft.world.entity.projectile.ThrownPotion.class, new AABB(arena.at(-2, -2, -4), arena.at(12, 4, 4))).isEmpty();
            return thrown[0] && witch.distanceTo(foe) > 5.5;
        }, () -> "thrown " + thrown[0] + ", distance " + witch.distanceTo(foe) + ServerTests.where(witch));
    }

    @GameTest(template = "empty", batch = "anendermanmindsastare", timeoutTicks = 1600)
    public static void anEndermanMindsAStare(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var enderman = arena.mob(test, EntityType.ENDERMAN, 0, 0);
        enderman.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        enderman.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(32);
        var player = test.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var at = arena.at(10, 0, 0);
        player.moveTo(at.x, at.y, at.z, -90, 0);
        boolean[] stared = {false};
        arena.until(test, 100, tick -> {
            onlyRust(test, enderman);
            boolean angry = enderman.getTarget() == player;
            if (tick < 30) {
                test.assertTrue(!angry, "angry unprovoked");
                return false;
            }
            if (!angry) {
                // Facing it, eyes on its eyes.
                double dx = enderman.getX() - player.getX(), dy = enderman.getEyeY() - player.getEyeY(), dz = enderman.getZ() - player.getZ();
                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
                player.moveTo(player.getX(), player.getY(), player.getZ(), yaw, pitch);
                player.setYHeadRot(yaw);
                stared[0] = true;
            }
            if (angry) arena.level.getServer().getPlayerList().remove(player);
            return angry;
        }, () -> {
            if (!player.hasDisconnected() && arena.level.players().contains(player)) arena.level.getServer().getPlayerList().remove(player);
            return "no anger, stared " + stared[0] + ServerTests.where(enderman);
        });
    }

    @GameTest(template = "empty", batch = "anendermanmovesblocksonlywhenallowed", timeoutTicks = 2400)
    public static void anEndermanMovesBlocksOnlyWhenAllowed(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {
            place(level, from, -1, 0, -1, 1, 1, 1, Blocks.DIRT.defaultBlockState());
            place(level, from, 0, 0, 0, 0, 1, 0, Blocks.AIR.defaultBlockState());
        });
        var enderman = arena.mob(test, EntityType.ENDERMAN, 0, 0);
        var rule = arena.level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        arena.until(test, 900, tick -> {
            var by = arena.at(0, 0, 0);
            enderman.setPos(by.x, by.y, by.z);
            if (tick == 3) {
                rule.set(false, arena.level.getServer());
                enderman.setCarriedBlock(null);
            }
            if (tick < 150) {
                test.assertTrue( enderman.getCarriedBlock() == null, "took a block against the rule");
                return false;
            }
            if (tick == 150) rule.set(true, arena.level.getServer());
            return enderman.getCarriedBlock() != null;
        }, () -> {
            rule.set(true, arena.level.getServer());
            return "took nothing";
        });
    }

    @GameTest(template = "empty", batch = "agolemguardsandsparesitsmaker", timeoutTicks = 1600)
    public static void aGolemGuardsAndSparesItsMaker(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var golem = arena.mob(test, EntityType.IRON_GOLEM, 0, 0);
        golem.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        golem.setPlayerCreated(true);
        var player = test.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var at = arena.at(3, 0, 2);
        player.moveTo(at.x, at.y, at.z, 0, 0);
        var foe = arena.foe(test, 9, 0);
        foe.removeAllEffects();
        arena.until(test, 400, tick -> {
            onlyRust(test, golem);
            if (tick == 5) golem.hurt(arena.level.damageSources().playerAttack(player), 1);
            test.assertTrue(golem.getTarget() != player, "turned on its maker");
            // A blow does not send it running, as it does an animal.
            test.assertTrue(RustAi.BRAINS.get(golem).flees == 0, "ran away");
            if (tick == 20) golem.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(16);
            boolean done = tick > 20 && !Injuries.of(foe).isEmpty(); // a dead arm costs no health
            if (done) arena.level.getServer().getPlayerList().remove(player);
            return done;
        }, () -> {
            if (arena.level.players().contains(player)) arena.level.getServer().getPlayerList().remove(player);
            return "did not strike the monster: target " + golem.getTarget() + ", foe " + Injuries.of(foe) + " at " + foe.position().subtract(golem.position())
                    + ", golem " + golem.getHealth() + " down " + Vitals.down(golem) + " out " + Vitals.out(golem) + ServerTests.where(golem);
        });
    }

    @GameTest(template = "empty", batch = "agolemtakesitsvillagersside", timeoutTicks = 1600)
    public static void aGolemTakesItsVillagersSide(GameTestHelper test) {
        var arena = Arena.build(test, (level, from) -> {});
        var golem = arena.mob(test, EntityType.IRON_GOLEM, 0, 0);
        golem.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        golem.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(16);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        villager.setPos(arena.at(3, 0, -2));
        var player = test.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var at = arena.at(6, 0, 0);
        player.moveTo(at.x, at.y, at.z, 0, 0);
        villager.getGossips().add(player.getUUID(), net.minecraft.world.entity.ai.gossip.GossipType.MAJOR_NEGATIVE, 100);
        arena.until(test, 200, tick -> {
            boolean done = golem.getTarget() == player;
            if (done) arena.level.getServer().getPlayerList().remove(player);
            return done;
        }, () -> {
            if (arena.level.players().contains(player)) arena.level.getServer().getPlayerList().remove(player);
            return "did not turn on the villain" + ServerTests.where(golem);
        });
    }

    /** Not a test: tick times of many chasing husks, both ways. Only with RHC_AI_BENCH set; the numbers go to the log. */
    @GameTestGenerator
    public static Collection<TestFunction> aiBench() {
        List<TestFunction> tests = new ArrayList<>();
        if (System.getenv("RHC_AI_BENCH") == null) return tests;
        for (int count : new int[] {100, 300, 500}) {
            for (boolean mixed : new boolean[] {false, true}) {
                for (boolean rust : new boolean[] {false, true}) {
                    String name = "aibench" + (mixed ? "mixed" : "") + count + (rust ? "rust" : "vanilla");
                    tests.add(new TestFunction("z" + name, name, RealHumanCraft.ID + ":empty", 6000, 0, true, test -> bench(test, name, count, mixed, rust)));
                }
            }
        }
        return tests;
    }

    private static void bench(GameTestHelper test, String name, int count, boolean mixed, boolean rust) {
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
                    // Mixed: half husks, the rest archers, creepers and spiders.
                    var type = !mixed || i % 2 == 0 ? EntityType.HUSK : i % 6 == 1 ? EntityType.SKELETON : i % 6 == 3 ? EntityType.CREEPER : EntityType.SPIDER;
                    @SuppressWarnings("unchecked")
                    var husk = test.spawn((EntityType<Mob>) (EntityType<?>) type, 1, 1, 1);
                    if (type != EntityType.HUSK) husk.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    if (type == EntityType.SKELETON) husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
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
