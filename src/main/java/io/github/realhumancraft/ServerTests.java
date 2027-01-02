package io.github.realhumancraft;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.inventory.ClickType;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonElement;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import java.util.Collection;
import java.util.function.BiConsumer;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runs on a real server without any client code: ./gradlew runGameTestServer */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class ServerTests {
    @GameTest(template = "empty")
    public static void everyItemIsInOneTab(GameTestHelper test) {
        var params = new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(test.getLevel().enabledFeatures(), false, test.getLevel().registryAccess());
        var shown = new java.util.ArrayList<net.minecraft.world.item.Item>();
        for (String id : new String[] {"items", "furniture", "gear", "tools"}) {
            var tab = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.get(Injuries.id(id));
            tab.buildContents(params);
            test.assertTrue(!tab.getDisplayItems().isEmpty(), "empty tab " + id);
            tab.getDisplayItems().forEach(stack -> shown.add(stack.getItem()));
        }
        Things.each((name, item) -> test.assertTrue(java.util.Collections.frequency(shown, item) == 1, name + " is not in exactly one tab"));
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void serverComputesBodiesInRust(GameTestHelper test) {
        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        test.runAfterDelay(5, () -> {
            var body = BodyBatch.SERVER.read(cow);
            test.assertTrue(body != null && Math.abs(body.mass() - 122.47f) < 0.1f, "wrong cow mass: " + body);
            test.assertTrue(Skeletons.payload().files().size() > 80, "skeleton files missing");
            // Runs the death message code, which must not touch client classes.
            cow.hurt(test.getLevel().damageSources().generic(), 1000);
            test.assertTrue(cow.isDeadOrDying(), "cow survived");
            RealHumanCraft.LOG.info("Server batch: {} bodies, {} us", BodyBatch.SERVER.count(), BodyBatch.SERVER.micros());
            test.succeed();
        });
    }

    /** Where a straight thing comes to rest: level on level ground, leaning on a step, level while its middle is carried. */
    @GameTest(template = "empty")
    public static void aThingRestsOnWhatIsUnderIt(GameTestHelper test) {
        double[] at = {-1, -.5, 0, .5, 1};
        double[][] ground = {{0, 0, 0, 0, 0}, {0, 0, 0, .5, .5}, {-1, -1, 0, 0, 0}, {.5, -1, -1, -1, .5}, {-1, -1, -.5, 0, 0}};
        double[][] want = {{0, 0}, {1 / 3.0, 1 / 3.0}, {0, 0}, {.5, 0}, {-1 / 3.0, 2 / 3.0}};
        for (int i = 0; i < ground.length; i++) {
            var got = Resting.rest(at, ground[i]);
            test.assertTrue(Math.abs(got[0] - want[i][0]) < 1e-9 && Math.abs(got[1] - want[i][1]) < 1e-9, "ground " + i + ": " + got[0] + ", " + got[1]);
        }
        test.succeed();
    }

    /** The resource pack that art-source/items3d.py draws: a model for each item, its own textures there, legal boxes. */
    @GameTest(template = "empty")
    public static void theWeaponModelsAreWhole(GameTestHelper test) {
        var names = new java.util.ArrayList<>(java.util.List.of("mace", "trident", "bow", "bow_pulling_0", "bow_pulling_1", "bow_pulling_2", "crossbow", "crossbow_pulling_0",
                "crossbow_pulling_1", "crossbow_pulling_2", "crossbow_arrow", "crossbow_firework", "arrow", "shears", "flint_and_steel", "fishing_rod", "fishing_rod_cast", "torch"));
        for (var material : new String[] {"wooden", "stone", "iron", "golden", "diamond", "netherite"}) {
            for (var kind : new String[] {"sword", "axe", "pickaxe", "shovel", "hoe"}) names.add(material + "_" + kind);
        }
        java.util.Collections.addAll(names, ("apple golden_apple enchanted_golden_apple bread carrot potato baked_potato beetroot melon_slice cookie beef cooked_beef porkchop cooked_porkchop "
                + "chicken cooked_chicken mutton cooked_mutton rabbit cooked_rabbit cod cooked_cod salmon cooked_salmon rotten_flesh sweet_berries book writable_book written_book enchanted_book "
                + "paper map bucket water_bucket lava_bucket milk_bucket powder_snow_bucket glass_bottle potion splash_potion lingering_potion bowl mushroom_stew suspicious_stew rabbit_stew "
                + "beetroot_soup string lead iron_ingot gold_ingot copper_ingot diamond emerald coal charcoal stick bone").split(" "));
        var pack = "/resourcepacks/item_models/assets/";
        for (var name : names) {
            var in = ServerTests.class.getResourceAsStream(pack + "minecraft/models/item/" + name + ".json");
            test.assertTrue(in != null, "no model for " + name);
            var whole = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject();
            var base = whole.getAsJsonObject("base");
            for (var texture : base.getAsJsonObject("textures").entrySet()) {
                var id = texture.getValue().getAsString().split(":");
                // Minecraft's own icons are not on a server.
                test.assertTrue(id[0].equals("minecraft") || ServerTests.class.getResource(pack + id[0] + "/textures/" + id[1] + ".png") != null, name + " lacks " + texture.getValue());
            }
            var boxes = base.getAsJsonArray("elements").deepCopy();
            boxes.addAll(whole.getAsJsonObject("perspectives").getAsJsonObject("ground").getAsJsonArray("elements"));
            for (var one : boxes) {
                var element = one.getAsJsonObject();
                for (var end : new String[] {"from", "to"}) {
                    for (var at : element.getAsJsonArray(end)) test.assertTrue(at.getAsDouble() >= -16 && at.getAsDouble() <= 32, name + " reaches " + at);
                }
                var turn = element.getAsJsonObject("rotation");
                test.assertTrue(turn == null || Math.abs(turn.get("angle").getAsDouble()) <= 45 && turn.get("angle").getAsDouble() % 22.5 == 0, name + " turns " + turn);
            }
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "bites3")
    public static void theSerumCuresAnEarlyInfection(GameTestHelper test) {
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        for (int i = 0; i < 3; i++) Undead.bitten(villager, "left_forearm");
        for (int i = 0; i < 40 && Vitals.get(villager, "vital.zombie") > 0; i++) Undead.serum(villager);
        test.assertTrue(Vitals.get(villager, "vital.zombie") == 0 && Vitals.get(villager, "left_forearm.rot") == 0, "still infected: " + Injuries.of(villager));
        villager.discard();
        test.succeed();
    }

    /** Three bites infect, and no fewer. */
    @GameTest(template = "empty", batch = "bites")
    public static void theThirdBiteInfects(GameTestHelper test) {
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        for (int i = 1; i <= 3; i++) {
            test.assertTrue(Vitals.get(villager, "vital.zombie") == 0, "infected after " + (i - 1));
            Undead.bitten(villager, "left_forearm");
        }
        test.assertTrue(Vitals.get(villager, "vital.zombie") > 0 && Vitals.get(villager, "left_forearm.rot") > 0, "not infected: " + Injuries.of(villager));
        villager.discard();
        test.succeed();
    }

    /** Rust finds a way towards a place, and the log says how long it and the game each take. */
    @GameTest(template = "empty", batch = "paths", timeoutTicks = ARRIVES + LOADS)
    public static void rustFindsAWay(GameTestHelper test) {
        var zombie = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        // A floor of its own high above, clear of the walls around each test, with a wall in the way.
        var from = zombie.blockPosition().above(30);
        for (var at : net.minecraft.core.BlockPos.betweenClosed(from.offset(-2, -1, -4), from.offset(12, -1, 10))) test.getLevel().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        for (var at : net.minecraft.core.BlockPos.betweenClosed(from.offset(5, 0, -4), from.offset(5, 2, 6))) test.getLevel().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        // Only the test's own chunks tick by themselves: a walker that leaves them freezes where it is.
        var chunks = net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(from.offset(-2, 0, -4)), new net.minecraft.world.level.ChunkPos(from.offset(12, 0, 10)))
                .filter(c -> !test.getLevel().getForcedChunks().contains(c.toLong())).toList();
        chunks.forEach(c -> test.getLevel().setChunkForced(c.x, c.z, true));
        zombie.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(from));
        var goal = zombie.position().add(10, 0, 6);
        boolean usual = ServerConfig.RUST_PATHS.get();
        ServerConfig.RUST_PATHS.set(true);
        test.runAfterDelay(ARRIVES + LOADS - 1, () -> ServerConfig.RUST_PATHS.set(usual));
        long[] awake = {0};
        test.onEachTick(() -> {
            hold(test.getLevel(), chunks);
            // It only sets out once every chunk on the way is alive: a walker that enters a sleeping one freezes there.
            if (!ticks(test.getLevel(), chunks)) return;
            if (awake[0]++ == 0) race(test, zombie, goal);
            // And then it can walk that way.
            else if (test.getTick() % 5 == 0) Paths.walk(zombie, goal);
        });
        test.succeedWhen(() -> {
            test.assertTrue(zombie.position().distanceToSqr(goal) < 4, "only " + Math.sqrt(zombie.position().distanceToSqr(goal)) + " blocks off");
            Paths.HEADING.remove(zombie);
            ServerConfig.RUST_PATHS.set(usual);
            zombie.discard();
            for (var at : net.minecraft.core.BlockPos.betweenClosed(from.offset(-2, -1, -4), from.offset(12, 2, 10))) test.getLevel().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            chunks.forEach(c -> test.getLevel().setChunkForced(c.x, c.z, false));
        });
    }

    private static void race(GameTestHelper test, net.minecraft.world.entity.monster.Zombie zombie, net.minecraft.world.phys.Vec3 goal) {
        var next = Paths.next(zombie, goal);
        test.assertTrue(next != null && next.distanceToSqr(goal) < zombie.position().distanceToSqr(goal), "no way found: " + next);
        long rust = 0, vanilla = 0;
        // The first rounds only warm the game up.
        for (int i = 0; i < 400; i++) {
            long a = System.nanoTime();
            Paths.next(zombie, goal);
            long b = System.nanoTime();
            zombie.getNavigation().createPath(goal.x, goal.y, goal.z, 0);
            if (i >= 200) {
                rust += b - a;
                vanilla += System.nanoTime() - b;
            }
        }
        com.mojang.logging.LogUtils.getLogger().info("Path of 12 blocks: Rust {} us, vanilla {} us", rust / 200000, vanilla / 200000);
    }

    /**
     * One course with everything that used to fool it: a wall with only an open door, a campfire, a fence with a
     * gap at one end, a step up, and deep water that must not count as ground.
     */
    @GameTest(template = "empty", batch = "course", timeoutTicks = 1500)
    public static void rustWalksTheCourse(GameTestHelper test) {
        var zombie = test.spawn(EntityType.HUSK, 1, 1, 1);
        var level = test.getLevel();
        var from = zombie.blockPosition().above(60);
        var chunks = net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(from.offset(-2, 0, -8)), new net.minecraft.world.level.ChunkPos(from.offset(14, 0, 5)))
                .filter(c -> !level.getForcedChunks().contains(c.toLong())).toList();
        chunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        fill(level, from, -2, -1, -3, 13, -1, 3, stone);
        fill(level, from, 9, 0, -3, 13, 0, 3, stone);
        fill(level, from, 3, 0, -3, 3, 2, 3, stone);
        var door = net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.EAST)
                .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, true);
        level.setBlock(from.offset(3, 0, 0), door, 18);
        level.setBlock(from.offset(3, 1, 0), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 18);
        fill(level, from, 5, 0, -1, 5, 0, 0, net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState());
        fill(level, from, 7, 0, -3, 7, 0, 1, net.minecraft.world.level.block.Blocks.OAK_FENCE.defaultBlockState());
        // A pool two deep, walled in so it stays.
        fill(level, from, 0, -1, -8, 2, 2, -6, stone);
        fill(level, from, 1, 0, -7, 1, 2, -7, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
        zombie.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(from));
        var goal = zombie.position().add(11, 1, 0);
        // Just off the middle, where the edge of the open door is in the way.
        zombie.setPos(zombie.position().add(1.9, 0, -0.05));
        var cursor = new net.minecraft.core.BlockPos.MutableBlockPos();
        boolean usual = ServerConfig.RUST_PATHS.get();
        test.runAfterDelay(1499, () -> ServerConfig.RUST_PATHS.set(usual));
        test.onEachTick(() -> {
            hold(level, chunks);
            if (test.getTick() == 5) {
                for (var bad : new int[][] {{1, -7}, {5, 0}, {7, 0}, {3, 1}}) {
                    float floor = Paths.floor(level, cursor, from.getX() + bad[0], from.getY(), from.getZ() + bad[1]);
                    test.assertTrue(Float.isNaN(floor) || floor > 1, "stands at " + bad[0] + "," + bad[1] + ": " + floor);
                }
                test.assertTrue(Paths.floor(level, cursor, from.getX() + 3, from.getY(), from.getZ()) == 0, "the open door is shut to it");
                ServerConfig.RUST_PATHS.set(true);
                // It gets there by its own mind: something loud at the far end.
            }
            // A noise lasts half a minute; light makes them slow.
            if (test.getTick() % 500 == 5) Undead.noise(level, goal);
        });
        test.succeedWhen(() -> {
            test.assertTrue(zombie.position().distanceToSqr(goal) < 3, "stuck at " + zombie.position().subtract(net.minecraft.world.phys.Vec3.atBottomCenterOf(from)));
            test.assertTrue(zombie.getHealth() == zombie.getMaxHealth() && !zombie.isOnFire(), "hurt on the way by " + (zombie.getLastDamageSource() == null ? "?" : zombie.getLastDamageSource().getMsgId()) + " hp " + zombie.getHealth() + " of " + zombie.getMaxHealth() + " " + Injuries.of(zombie) + " fire " + zombie.isOnFire() + " at " + zombie.position().subtract(net.minecraft.world.phys.Vec3.atBottomCenterOf(from)));
            // The noise would draw the zombies of later tests.
            Undead.clear();
            ServerConfig.RUST_PATHS.set(usual);
            zombie.discard();
            var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            fill(level, from, -2, -1, -8, 13, 2, 3, air);
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
        });
    }

    /** Ticks someone has to get along a course of twelve blocks, and most for its chunks to come alive first. */
    static final int ARRIVES = 300, LOADS = 1200;

    /** What Rust is about with a mob, for a failed test. */
    static String where(net.minecraft.world.entity.Mob z) {
        var b = RustAi.BRAINS.get(z);
        return b == null ? "" : ", state " + b.state + " aim " + b.aim.subtract(z.position()) + " looked " + b.looked + " way " + RustAi.way(z).stream().map(p -> BlockPos.containing(p.subtract(z.position())).toShortString()).toList();
    }

    /** A walker that enters a chunk before it is alive freezes there. */
    static boolean ticks(ServerLevel level, List<ChunkPos> chunks) {
        if (chunks.stream().allMatch(c -> level.areEntitiesLoaded(c.toLong()) && level.isPositionEntityTicking(c.getWorldPosition()))) return true;
        // The test server ticks without a pause, so a limit in ticks is no time at all for the threads that load
        // chunks and their entities when the computer is busy. Give them some.
        java.util.concurrent.locks.LockSupport.parkNanos(10_000_000);
        return false;
    }

    /**
     * Runs {@code then} once the chunks around the test tick. On a busy computer a test can start before they do, and
     * what walks or ticks by itself then stands still: any test with such a body has to wait here first.
     */
    static void alive(GameTestHelper test, Runnable then) {
        var chunks = ChunkPos.rangeClosed(new ChunkPos(test.absolutePos(new BlockPos(2, 1, 4))), 1).toList();
        test.onEachTick(() -> hold(test.getLevel(), chunks));
        // A sequence, not the tick: what runs then may ask for ticks of its own.
        test.startSequence().thenWaitUntil(() -> test.assertTrue(ticks(test.getLevel(), chunks), "the chunks do not tick")).thenExecute(then);
    }

    /** What lies across the way in each course, and how it is built around x 5. */
    static Map<String, BiConsumer<ServerLevel, BlockPos>> courses() {
        Map<String, BiConsumer<ServerLevel, BlockPos>> all = new LinkedHashMap<>();
        var stone = Blocks.STONE.defaultBlockState();
        var trapdoor = Blocks.OAK_TRAPDOOR.defaultBlockState();
        var open = trapdoor.setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.NORTH);
        var lid = trapdoor.setValue(TrapDoorBlock.HALF, Half.TOP);
        var gate = Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.EAST);
        all.put("trapdoorShut", (level, from) -> doorway(level, from, trapdoor));
        all.put("trapdoorOpen", (level, from) -> doorway(level, from, open));
        all.put("trapdoorOverAHole", (level, from) -> {
            doorway(level, from, Blocks.AIR.defaultBlockState());
            place(level, from, 5, -5, -3, 5, -1, 3, Blocks.AIR.defaultBlockState());
            place(level, from, 5, -1, 0, 5, -1, 0, lid);
        });
        all.put("openTrapdoorsOverHoles", (level, from) -> {
            place(level, from, 5, -5, -3, 5, -1, 1, Blocks.AIR.defaultBlockState());
            place(level, from, 5, -1, -3, 5, -1, 1, open);
        });
        all.put("gateOpen", (level, from) -> doorway(level, from, gate.setValue(FenceGateBlock.OPEN, true)));
        all.put("gateShut", (level, from) -> place(level, from, 5, 0, -3, 5, 0, 1, gate));
        for (var door : List.of(Blocks.IRON_DOOR, Blocks.OAK_DOOR)) {
            all.put(door == Blocks.IRON_DOOR ? "ironDoorShut" : "woodenDoorShut", (level, from) -> {
                var shut = door.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
                doorway(level, from, shut);
                place(level, from, 5, 1, 0, 5, 1, 0, shut.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
                place(level, from, 5, 0, 3, 5, 1, 3, Blocks.AIR.defaultBlockState());
            });
        }
        all.put("fence", (level, from) -> place(level, from, 5, 0, -3, 5, 0, 1, Blocks.OAK_FENCE.defaultBlockState()));
        all.put("stoneWall", (level, from) -> place(level, from, 5, 0, -3, 5, 0, 1, Blocks.COBBLESTONE_WALL.defaultBlockState()));
        all.put("lava", (level, from) -> place(level, from, 5, -1, -3, 5, -1, 1, Blocks.LAVA.defaultBlockState()));
        all.put("fire", (level, from) -> {
            place(level, from, 5, -1, -3, 5, -1, 1, Blocks.SOUL_SAND.defaultBlockState());
            place(level, from, 5, 0, -3, 5, 0, 1, Blocks.SOUL_FIRE.defaultBlockState());
        });
        all.put("magma", (level, from) -> place(level, from, 5, -1, -3, 5, -1, 1, Blocks.MAGMA_BLOCK.defaultBlockState()));
        all.put("cactus", (level, from) -> {
            // Cacti may not stand side by side, so they take turns in two rows.
            for (int z = -3; z <= 1; z++) {
                int x = 5 + (z & 1);
                place(level, from, x, -1, z, x, -1, z, Blocks.SAND.defaultBlockState());
                place(level, from, x, 0, z, x, 0, z, Blocks.CACTUS.defaultBlockState());
            }
        });
        all.put("berries", (level, from) -> {
            place(level, from, 5, -1, -3, 5, -1, 1, Blocks.GRASS_BLOCK.defaultBlockState());
            place(level, from, 5, 0, -3, 5, 0, 1, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
        });
        all.put("campfire", (level, from) -> place(level, from, 5, 0, -3, 5, 0, 1, Blocks.CAMPFIRE.defaultBlockState()));
        all.put("powderSnow", (level, from) -> place(level, from, 5, -1, -3, 5, -1, 1, Blocks.POWDER_SNOW.defaultBlockState()));
        all.put("deepWater", (level, from) -> place(level, from, 5, -3, -3, 5, -1, 1, Blocks.WATER.defaultBlockState()));
        all.put("cliff", (level, from) -> place(level, from, 5, -5, -3, 6, -1, 1, Blocks.AIR.defaultBlockState()));
        return all;
    }

    /** A wall across the course with one way through, which holds {@code block}. */
    private static void doorway(ServerLevel level, BlockPos from, BlockState block) {
        place(level, from, 5, 0, -3, 5, 2, 3, Blocks.STONE.defaultBlockState());
        // Open to the top: what lies on the floor takes some of the headroom.
        place(level, from, 5, 0, 0, 5, 2, 0, Blocks.AIR.defaultBlockState());
        place(level, from, 5, 0, 0, 5, 0, 0, block);
    }

    /** Like {@link #fill}, but nothing reacts to its new neighbours: no door drops and no cactus breaks. */
    static void place(ServerLevel level, BlockPos from, int x, int y, int z, int x2, int y2, int z2, BlockState block) {
        for (var at : BlockPos.betweenClosed(from.offset(x, y, z), from.offset(x2, y2, z2))) level.setBlock(at, block, 18);
    }

    /** Every course once with the game's own paths and once with those of Rust, each alone as the setting is for all. */
    @GameTestGenerator
    public static Collection<TestFunction> blockRules() {
        List<TestFunction> tests = new ArrayList<>();
        courses().forEach((name, build) -> {
            for (boolean rust : new boolean[] {false, true}) {
                String test = name + (rust ? "ByRust" : "ByVanilla");
                // The game itself walks into these; its result is only for comparison.
                boolean required = rust || !name.equals("openTrapdoorsOverHoles") && !name.equals("powderSnow");
                tests.add(new TestFunction(test, test, RealHumanCraft.ID + ":empty", ARRIVES + LOADS + 20, 0, required, t -> course(t, build, rust)));
            }
        });
        return tests;
    }

    private static void course(GameTestHelper test, BiConsumer<ServerLevel, BlockPos> build, boolean rust) {
        var level = test.getLevel();
        var from = test.absolutePos(new BlockPos(1, 80, 1));
        var chunks = forced(level, from.offset(-2, 0, -4), from.offset(12, 0, 4));
        // Solid ground, so that what is dug out of it holds water and lava, and a fence of stone around.
        place(level, from, -2, -6, -4, 12, -1, 4, Blocks.STONE.defaultBlockState());
        place(level, from, -2, 0, -4, 12, 2, 4, Blocks.STONE.defaultBlockState());
        place(level, from, -1, 0, -3, 11, 2, 3, Blocks.AIR.defaultBlockState());
        build.accept(level, from);
        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        husk.setPos(Vec3.atBottomCenterOf(from));
        var goal = Vec3.atBottomCenterOf(from.offset(10, 0, 0));
        boolean usual = ServerConfig.RUST_PATHS.get();
        ServerConfig.RUST_PATHS.set(rust);
        int[] fallbacks = {0};
        long[] awake = {0};
        test.onEachTick(() -> {
            hold(level, chunks);
            // Only ticks in which the chunks are alive count: they can fall asleep on the way, see forced.
            if (!ticks(level, chunks) && test.getTick() < LOADS) {
                // Whoever walks on into a sleeping chunk never wakes up.
                Paths.HEADING.remove(husk);
                husk.getNavigation().stop();
                husk.setDeltaMovement(Vec3.ZERO);
                return;
            }
            long tick = ++awake[0];
            double far = husk.position().distanceTo(goal);
            boolean unhurt = husk.getHealth() == husk.getMaxHealth() && !husk.isOnFire() && husk.getTicksFrozen() == 0;
            boolean arrived = far < 1.4;
            if (tick > 10 && tick % 5 == 0 && !arrived && unhurt) {
                Paths.walk(husk, goal);
                // By the game's own search after all, which would hide what Rust can't do.
                if (rust && !Paths.HEADING.containsKey(husk)) fallbacks[0]++;
            }
            if (!arrived && unhurt && tick < ARRIVES) return;
            String end = "at " + husk.position().subtract(Vec3.atBottomCenterOf(from)) + " after " + tick + " ticks, unhurt " + unhurt + ", fallbacks " + fallbacks[0];
            ServerConfig.RUST_PATHS.set(usual);
            Paths.HEADING.remove(husk);
            husk.discard();
            place(level, from, -2, -6, -4, 12, 2, 4, Blocks.AIR.defaultBlockState());
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
            test.assertTrue(arrived && unhurt && fallbacks[0] == 0, end);
            test.succeed();
        });
    }

    /**
     * Only the test's own chunks tick by themselves. These stay forced only as long as {@link #hold} is called: the
     * framework lets go of all forced chunks when a batch ends, which may be after the next one began.
     */
    static List<ChunkPos> forced(ServerLevel level, BlockPos from, BlockPos to) {
        var chunks = ChunkPos.rangeClosed(new ChunkPos(from), new ChunkPos(to)).toList();
        hold(level, chunks);
        return chunks;
    }

    static void hold(ServerLevel level, List<ChunkPos> chunks) {
        chunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
    }

    /** A husk that is moved along at a run, there and back, over a floor of its own. */
    private static Husk runner(GameTestHelper test, BlockPos from) {
        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        husk.setCanPickUpLoot(false);
        husk.setPos(Vec3.atBottomCenterOf(from));
        return husk;
    }

    /** One tick of running; past an end it starts over or turns around. */
    private static void run(Husk husk, double x, double y, double z) {
        husk.setPos(x, y, z);
        husk.setOnGround(true);
    }

    /** Over a pile of corpses and items, again and again: they give way, and nobody falls. */
    @GameTest(template = "empty", batch = "trodden", timeoutTicks = 700)
    public static void runnersCrossBodiesWithoutFalling(GameTestHelper test) {
        var level = test.getLevel();
        var from = test.absolutePos(new BlockPos(1, 80, 1));
        var chunks = forced(level, from.offset(-4, 0, -4), from.offset(14, 0, 4));
        place(level, from, -4, -1, -4, 14, -1, 4, Blocks.STONE.defaultBlockState());
        var corpses = new ArrayList<Villager>();
        for (int i = 0; i < 4; i++) {
            var corpse = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
            corpse.setPos(Vec3.atBottomCenterOf(from.offset(4 + i % 2, 0, i / 2 - 1)));
            corpse.hurt(level.damageSources().generic(), 1000);
            corpses.add(corpse);
        }
        var items = new ArrayList<ItemEntity>();
        for (int i = 0; i < 8; i++) {
            var at = Vec3.atBottomCenterOf(from.offset(2 + i, 0, 0));
            var item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.STICK, 1 + i), 0, 0, 0);
            item.setNeverPickUp();
            level.addFreshEntity(item);
            items.add(item);
        }
        var husk = runner(test, from);
        var start = Vec3.atBottomCenterOf(from);
        List<Vec3> lay = new ArrayList<>(), dropped = new ArrayList<>();
        double[] x = {0, 0.28}, moved = {0, 0};
        boolean[] staggered = {false};
        test.onEachTick(() -> {
            hold(level, chunks);
            long tick = test.getTick();
            if (tick == 100) {
                for (var c : corpses) {
                    var f = Fallen.of(c);
                    test.assertTrue(f != null && f.id >= 0, "no corpse lies there");
                    test.assertTrue(!f.jammed(new Vec3(1, 0, 0)) && !f.jammed(new Vec3(-1, 0, 0)), "jammed on open ground");
                    lay.add(f.at(0));
                }
                for (var item : items) dropped.add(item.position());
            }
            if (tick <= 100 || tick > 600) return;
            x[0] += x[1];
            if (x[0] > 10 || x[0] < 0) x[1] = -x[1];
            run(husk, start.x + x[0], start.y, start.z);
            test.assertTrue(!Vitals.limp(husk), "fell over something that gives way at tick " + tick);
            staggered[0] |= husk.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(Injuries.id("stagger")) != null;
            for (int i = 0; i < corpses.size(); i++) if (Fallen.of(corpses.get(i)) instanceof Fallen f) moved[0] = Math.max(moved[0], f.at(0).distanceTo(lay.get(i)));
            for (int i = 0; i < items.size(); i++) moved[1] = Math.max(moved[1], items.get(i).position().distanceTo(dropped.get(i)));
            if (tick < 600) return;
            husk.discard();
            corpses.forEach(Entity::discard);
            items.forEach(Entity::discard);
            place(level, from, -4, -1, -4, 14, -1, 4, Blocks.AIR.defaultBlockState());
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
            test.assertTrue(staggered[0] && moved[0] > 0.1 && moved[1] > 0.5, "staggered " + staggered[0] + ", corpses moved " + moved[0] + ", items " + moved[1]);
            test.succeed();
        });
    }

    /** A body pushed against the end of a narrow way can't give: from then on it is an obstacle like any other. */
    @GameTest(template = "empty", batch = "jammed", timeoutTicks = 700)
    public static void aJammedBodyIsAnObstacle(GameTestHelper test) {
        var level = test.getLevel();
        var from = test.absolutePos(new BlockPos(1, 80, 1));
        var chunks = forced(level, from.offset(-2, 0, -2), from.offset(8, 0, 2));
        place(level, from, -2, -1, -2, 8, -1, 2, Blocks.STONE.defaultBlockState());
        place(level, from, -2, 0, -1, 8, 1, 1, Blocks.STONE.defaultBlockState());
        place(level, from, -1, 0, 0, 6, 1, 0, Blocks.AIR.defaultBlockState());
        var corpse = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        corpse.setPos(Vec3.atBottomCenterOf(from.offset(5, 0, 0)));
        corpse.setYRot(-90);
        corpse.setYBodyRot(-90);
        corpse.hurt(level.damageSources().generic(), 1000);
        var husk = runner(test, from);
        var start = Vec3.atBottomCenterOf(from);
        double[] x = {0};
        test.onEachTick(() -> {
            hold(level, chunks);
            long tick = test.getTick();
            if (tick <= 100 || Vitals.limp(husk) && tick < 600) return;
            var f = Fallen.of(corpse);
            // Back to the start by a jump, which is no run.
            // To the very end each time, so that the body ends up against it.
            x[0] = x[0] < 5.9 ? x[0] + 0.28 : 0;
            run(husk, start.x + x[0], start.y, start.z);
            boolean jammed = f != null && f.jammed(new Vec3(1, 0, 0));
            if (!jammed && tick < 600) return;
            husk.discard();
            corpse.discard();
            place(level, from, -2, -1, -2, 8, 1, 2, Blocks.AIR.defaultBlockState());
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
            test.assertTrue(jammed, "it always gave way: " + (f == null ? "no body" : "at " + f.at(0).subtract(start)));
            test.succeed();
        });
    }

    /** At a run a step up can catch a foot; here it always does. */
    @GameTest(template = "empty", batch = "steps", timeoutTicks = 100)
    public static void aStepCanTripARunner(GameTestHelper test) {
        var level = test.getLevel();
        var from = test.absolutePos(new BlockPos(1, 80, 1));
        var chunks = forced(level, from.offset(-2, 0, -2), from.offset(8, 0, 2));
        place(level, from, -2, -1, -2, 8, -1, 2, Blocks.STONE.defaultBlockState());
        place(level, from, 3, 0, -2, 8, 0, 2, Blocks.STONE_SLAB.defaultBlockState());
        var husk = runner(test, from);
        var start = Vec3.atBottomCenterOf(from);
        float usual = Tumbles.step;
        Tumbles.step = 1;
        test.runAfterDelay(99, () -> Tumbles.step = usual);
        double[] x = {0};
        boolean[] early = {false};
        test.onEachTick(() -> {
            hold(level, chunks);
            long tick = test.getTick();
            // Its chunks have come alive by then.
            if (tick <= 50 || tick > 80) return;
            if (!Vitals.limp(husk)) {
                x[0] += 0.28;
                run(husk, start.x + x[0], start.y + (x[0] > 2.2 ? 0.5 : 0), start.z);
                return;
            }
            early[0] = x[0] < 2.2;
            Tumbles.step = usual;
            husk.discard();
            place(level, from, -2, -1, -2, 8, 0, 2, Blocks.AIR.defaultBlockState());
            chunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
            test.assertTrue(!early[0], "fell on level ground");
            test.succeed();
        });
    }

    private static void fill(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos from, int x, int y, int z, int x2, int y2, int z2, net.minecraft.world.level.block.state.BlockState block) {
        for (var at : net.minecraft.core.BlockPos.betweenClosed(from.offset(x, y, z), from.offset(x2, y2, z2))) level.setBlockAndUpdate(at, block);
    }

    /** Turning and curing each make a new entity, with the same person's face. */
    @GameTest(template = "empty")
    public static void turnedAndCuredKeepTheirFace(GameTestHelper test) {
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        int face = FolkSync.seed(villager);
        var zombie = villager.convertTo(EntityType.ZOMBIE_VILLAGER, false);
        net.neoforged.neoforge.event.EventHooks.onLivingConvert(villager, zombie);
        var cured = zombie.convertTo(EntityType.VILLAGER, false);
        net.neoforged.neoforge.event.EventHooks.onLivingConvert(zombie, cured);
        test.assertTrue(face != 0 && FolkSync.seed(zombie) == face && FolkSync.seed(cured) == face, "face " + face + ", turned " + FolkSync.seed(zombie) + ", cured " + FolkSync.seed(cured));
        cured.discard();
        test.succeed();
    }

    /** A zombie that reaches someone grabs, and bites a moment later, even while it burns. */
    @GameTest(template = "empty", batch = "bites2", timeoutTicks = 1200)
    public static void zombiesGrabAndBite(GameTestHelper test) {
        floor(test, 0);
        alive(test, () -> grabAndBite(test));
    }

    private static void grabAndBite(GameTestHelper test) {
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        var zombie = new Zombie[] {burning(test, villager)};
        villager.setInvulnerable(false);
        test.succeedWhen(() -> {
            // One whose first blow throws the villager out of reach may burn up before it has hold again.
            if (!zombie[0].isAlive()) {
                zombie[0].discard();
                zombie[0] = burning(test, villager);
            }
            test.assertTrue(Vitals.get(villager, "vital.bites") > 0 || !villager.isAlive(), "not bitten yet: " + zombie[0].distanceTo(villager) + " blocks off, wounds " + Injuries.of(villager));
            zombie[0].discard();
            villager.discard();
        });
    }

    private static Zombie burning(GameTestHelper test, LivingEntity by) {
        var zombie = test.spawn(EntityType.ZOMBIE, 1, 1, 1);
        zombie.setPos(by.position().add(0.7, 0, 0));
        zombie.igniteForSeconds(20);
        return zombie;
    }

    /** Fails every part of Rust on purpose: each must answer with a code, rest, and answer again after it. */
    @GameTest(template = "empty")
    public static void rustErrorsNeverStopTheGame(GameTestHelper test) {
        var in = Engine.buffer(64);
        var out = Engine.buffer(64);
        in.asFloatBuffer().put(new float[] {0.6f, 1.8f, 0, 0, 0});
        for (var part : Engine.Part.values()) {
            NativeEngine.panicNext(part.ordinal());
            int result = switch (part) {
                case BODIES -> NativeEngine.step(in, out, 1);
                case HITS -> NativeEngine.bodyHit(in, 5, out, 64);
                case VITALS -> NativeEngine.bodiesLive(in, 5, out, 64);
                case SKIN -> NativeEngine.skinAdd(0, in, 5);
                case RAGDOLLS -> NativeEngine.ragdollTick(true, in, 5, out, 64);
                case MOTION -> NativeEngine.motionTick(in, Motion.INPUT, out, Motion.OUTPUT);
                case BLOOD -> NativeEngine.bloodTick(in, 5, out, 64);
                case BUDGET -> NativeEngine.device(out, 64);
                case CACHE -> NativeEngine.cacheRead(0, "minecraft:cow", in, 0);
                case GORE -> NativeEngine.goreEnd(in, out, 64);
                case MIND -> NativeEngine.mindThink(in, 5, out, 64);
            };
            test.assertTrue(result == Engine.PANICKED && NativeEngine.lastPanic().contains("on purpose"), part + " gave " + result);
        }
        NativeEngine.panicNext(Engine.Part.BODIES.ordinal());
        test.assertTrue(!Engine.step(in, out, 1) && !Engine.Part.BODIES.ready() && Engine.Part.VITALS.ready(), "one part must rest alone");
        var told = new ArrayList<Component>();
        Engine.report(told::add);
        Engine.Part.BODIES.rest(0);
        test.assertTrue(told.size() == 1 && Engine.step(in, out, 1) && Math.abs(out.getFloat(0) - 69.984f) < 0.01f, "players heard " + told + ", then " + out.getFloat(0));
        test.succeed();
    }

    /** What a failing part drives stays as it was, and nothing meant for it is lost. Alone: a resting part rests for every test. */
    @GameTest(template = "empty", batch = "apartfails")
    public static void aFailedPartLeavesTheBodyAsItWasAndGoesOn(GameTestHelper test) {
        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        Map<String, Float> cut = Map.of("chest.cut", 0.5f, "chest.bleed", 0.4f);
        cow.setData(Injuries.STATE, new HashMap<>(cut));
        NativeEngine.panicNext(Engine.Part.VITALS.ordinal());
        Vitals.live(List.of(cow), 10, 0, Vitals.NOTHING);
        test.assertTrue(!Engine.Part.VITALS.ready() && Injuries.of(cow).equals(cut), "changed by a failure: " + Injuries.of(cow));
        Vitals.live(List.of(cow), 10, 0, Vitals.NOTHING);
        test.assertTrue(Injuries.of(cow).equals(cut), "changed while resting: " + Injuries.of(cow));
        Engine.Part.VITALS.rest(0);
        Vitals.live(List.of(cow), 10, 0, Vitals.NOTHING);
        test.assertTrue(Vitals.get(cow, "vital.blood") > 0, "did not go on: " + Injuries.of(cow));

        // One panic: the blow is asked again at once.
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        NativeEngine.panicNext(Engine.Part.HITS.ordinal());
        Injuries.hit(zombie, new Injuries.Blow(Injuries.Kind.CUT, 4, "chest", null, null));
        test.assertTrue(Injuries.of(zombie).containsKey("chest.cut"), "the blow was lost: " + Injuries.of(zombie));

        // While it rests, blows wait; from the damage gate too.
        var other = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        Engine.Part.HITS.rest(5);
        Injuries.hit(other, new Injuries.Blow(Injuries.Kind.CUT, 4, "chest", null, null));
        var hurt = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 1, 1);
        float health = hurt.getHealth();
        hurt.hurt(test.getLevel().damageSources().fall(), 12);
        test.assertTrue(Injuries.of(other).isEmpty() && Injuries.of(hurt).isEmpty() && hurt.getHealth() == health, "not waiting: " + Injuries.of(other) + Injuries.of(hurt) + hurt.getHealth());
        Engine.Part.HITS.rest(0);
        Injuries.again();
        test.assertTrue(Injuries.of(other).containsKey("chest.cut") && !Injuries.of(hurt).isEmpty(), "owed blows lost: " + Injuries.of(other) + Injuries.of(hurt));
        Engine.report(message -> {});
        test.succeed();
    }

    /** Far bodies live beside the server: the result comes later, and never undoes what happened meanwhile. */
    @GameTest(template = "empty", batch = "alone3")
    public static void farBodiesLiveInTheBackground(GameTestHelper test) throws Exception {
        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        Map<String, Float> cut = Map.of("chest.cut", 0.5f, "chest.bleed", 0.4f);
        cow.setData(Injuries.STATE, new HashMap<>(cut));
        for (int i = 0; i < 100 && Injuries.of(cow).equals(cut); i++, Thread.sleep(5)) Vitals.liveFar(List.of(cow), 1);
        test.assertTrue(Vitals.get(cow, "vital.blood") > 0, "nothing arrived: " + Injuries.of(cow));
        Vitals.liveFar(List.of(cow), 1);
        Map<String, Float> healed = new HashMap<>(Map.of("chest.bruise", 0.3f));
        cow.setData(Injuries.STATE, healed);
        for (int i = 0; i < 20; i++, Thread.sleep(5)) Vitals.liveFar(List.of(), 1);
        test.assertTrue(Injuries.of(cow) == healed, "an old result came over a new wound: " + Injuries.of(cow));
        test.assertTrue(Engine.Part.VITALS.ready(), "Rust gave up");
        test.succeed();
    }

    /** A slow game loses detail, a quick one keeps it, and a new world begins with all of it. */
    @GameTest(template = "empty")
    public static void detailFollowsTheLoad(GameTestHelper test) {
        var side = Cost.Side.CLIENT;
        side.reset();
        for (int i = 0; i < 4; i++) {
            side.pictures = 30;
            side.look(1, 60, 0, 33, 0, 0);
        }
        test.assertTrue(side.level == 2 && Cost.MOTION.pick(40, 28, 20, 12) == 20, "after 4 slow seconds the level is " + side.level);
        side.reset();
        for (int i = 0; i < 4; i++) {
            side.pictures = 200;
            Cost.BLOOD.since(System.nanoTime() - 5_000_000);
            side.look(1, 60, 0, 4, 0, 0);
        }
        test.assertTrue(side.level == 0 && Cost.BLOOD.level == 2 && Cost.MOTION.level == 0, "only blood took too long, but the levels are " + side.level + ", " + Cost.BLOOD.level + ", " + Cost.MOTION.level);
        side.reset();
        test.assertTrue(Cost.BLOOD.level == 0, "a new world must begin with every detail");
        test.assertTrue(RealHumanCraft.load(10, 7000, 40) < 40 && RealHumanCraft.load(10, 9000, 40) > 40 && RealHumanCraft.load(45, 1000, 40) == 45,
                "detail must go down when this mod alone takes more than 8 ms");
        test.assertTrue(Device.facts().cores() > 0 && Device.facts().workers() > 0, "the server must know its processor");
        test.succeed();
    }

    /** Every wound on every kind of creature, with the data files that ship in the jar. */
    @GameTest(template = "empty")
    public static void everyCreatureCanBeWounded(GameTestHelper test) {
        var level = test.getLevel();
        int kinds = 0, hits = 0;
        long start = System.nanoTime();
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            if (type == EntityType.ARMOR_STAND || !(type.create(level) instanceof LivingEntity victim)) continue;
            kinds++;
            victim.moveTo(test.absoluteVec(new Vec3(1, 1, 1)));
            var anatomy = Anatomy.of(victim);
            for (String region : anatomy.regions()) {
                for (var kind : Injuries.Kind.values()) {
                    if (kind == Injuries.Kind.SEVER) continue;
                    // Bare bones come off after a few blows, and then something else is hit.
                    if (Vitals.get(victim, region + ".lost") > 0) victim.removeData(Injuries.STATE);
                    var result = Injuries.hit(victim, new Injuries.Blow(kind, 5 * victim.getMaxHealth() / 20, region, null, null));
                    test.assertTrue(result.region().equals(region), type + ": aimed at " + region + ", hit " + result.region());
                    hits++;
                }
            }
            Set<String> reached = new HashSet<>();
            for (int i = 0; i < 60; i++, hits += anatomy.regions().size()) {
                for (String region : anatomy.regions()) {
                    Injuries.hit(victim, new Injuries.Blow(Injuries.Kind.PROJECTILE, 5 * victim.getMaxHealth(), region, null, null));
                    reached.addAll(Injuries.of(victim).keySet());
                    // Enough of them shoot a limb off, with all that is in it.
                    if (Vitals.get(victim, region + ".lost") > 0) victim.removeData(Injuries.STATE);
                }
            }
            for (String organ : anatomy.keys().subList(anatomy.regions().size() * Anatomy.CHANNELS.size(), anatomy.keys().size() - anatomy.organs())) {
                // What lies within no blow reaches by its way; see the Rust tests.
                test.assertTrue(organ.startsWith("vein") || reached.contains(organ), type + ": nothing ever reaches the " + organ);
            }
        }
        RealHumanCraft.LOG.info("{} hits on {} creatures, {} us per hit", hits, kinds, (System.nanoTime() - start) / 1000 / hits);
        test.assertTrue(kinds > 80 && Anatomy.count() == 94, kinds + " creatures, " + Anatomy.count() + " files");
        test.succeed();
    }

    /** The way damage travels in play: from Minecraft's own damage to a wound of the right kind. */
    @GameTest(template = "empty")
    public static void damageBecomesTheRightWound(GameTestHelper test) {
        var level = test.getLevel();
        var sources = level.damageSources();
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        var wolf = test.spawnWithNoFreeWill(EntityType.WOLF, 1, 1, 2);
        var arrow = EntityType.ARROW.create(level);
        arrow.setPos(zombie.getEyePosition().add(0, -0.5, 0.4));
        arrow.setDeltaMovement(0, 0, -2);
        var expected = new LinkedHashMap<String, DamageSource>();
        expected.put("bruise", sources.mobAttack(zombie));
        expected.put("hole", sources.mobAttack(wolf));
        expected.put("hole ", sources.arrow(arrow, null));
        expected.put("burn", sources.lava());
        expected.put("bone", sources.fall());
        expected.put("cut", sources.explosion(null, null));
        expected.forEach((wound, source) -> {
            var victim = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
            victim.hurt(source, 6);
            var state = Injuries.of(victim);
            test.assertTrue(state.keySet().stream().anyMatch(k -> k.endsWith("." + wound.trim())), source + " left " + state);
            victim.discard();
        });
        zombie.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        test.assertTrue(Injuries.kind(sources.mobAttack(zombie)) == Injuries.Kind.CUT, "a sword does not cut");
        test.assertTrue(Injuries.kind(sources.drown()) == null && Injuries.kind(sources.starve()) == null, "hunger or drowning wounds");

        zombie.setHealth(20);
        zombie.hurt(sources.fall(), 12);
        test.assertTrue(Injuries.of(zombie).getOrDefault("left_shin.bone", 0f) >= 1, "a hard fall broke no leg: " + Injuries.of(zombie));
        var saved = zombie.saveWithoutId(new CompoundTag());
        var copy = EntityType.ZOMBIE.create(level);
        copy.load(saved);
        test.assertTrue(Injuries.of(copy).equals(Injuries.of(zombie)), "wounds are lost when the world is saved");

        test.succeed();
    }

    /** New players can't be hurt for three seconds, and made-up ones never tick. */
    static void hurtable(ServerPlayer player) {
        try {
            var protection = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            protection.setAccessible(true);
            protection.setInt(player, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static ServerPlayer person(GameTestHelper test) {
        // Has no connection, so nothing can refuse the mod's packets.
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "test")) {
            @Override
            public boolean isInvulnerableTo(DamageSource source) {
                return false;
            }

            // NeoForge's made-up players never harm others; this one goes by the server's setting, as real ones do.
            @Override
            public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) {
                return server.isPvpAllowed();
            }
        };
        player.moveTo(test.absoluteVec(new Vec3(1, 1, 1)));
        hurtable(player);
        return player;
    }

    private static void wound(LivingEntity body, String key) {
        var state = Injuries.copy(Injuries.of(body));
        state.put(key, 1f);
        body.setData(Injuries.STATE, state);
    }

    @GameTest(template = "empty")
    public static void bleedingKillsSlowlyAndCanBeStopped(GameTestHelper test) {
        var victim = person(test);
        wound(victim, "artery_thigh_left");
        wound(victim, "left_thigh.bleed");
        int faint = 0, dead = 0;
        float last = Health.condition(victim);
        while (victim.isAlive() && dead < 600) {
            Vitals.live(List.of(victim), 1, 0, Vitals.NOTHING);
            dead++;
            if (faint == 0 && Vitals.out(victim)) faint = dead;
            test.assertTrue(Health.condition(victim) <= last + 0.01f, "got better while bleeding after " + dead + " s: " + last + " to " + Health.condition(victim) + Injuries.of(victim));
            last = Health.condition(victim);
        }
        RealHumanCraft.LOG.info("Torn artery: faint after {} s, dead after {} s", faint, dead);
        test.assertTrue(faint > 30 && dead > faint + 5 && dead < 300, "faint " + faint + ", dead " + dead);

        var saved = person(test);
        wound(saved, "artery_thigh_left");
        Vitals.live(List.of(saved), 40, 0, Vitals.NOTHING);
        Vitals.stabilise(saved);
        Vitals.live(List.of(saved), 600, 2, Vitals.NOTHING);
        test.assertTrue(Health.condition(saved) > 0.95f && Injuries.describe(Injuries.of(saved)).isEmpty(), "not recovered: " + Health.condition(saved) + Injuries.of(saved));

        saved.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        wound(saved, "artery_thigh_left");
        Vitals.live(List.of(saved), 300, 0, Vitals.NOTHING);
        test.assertTrue(saved.isAlive() && !Vitals.bleeding(saved) && saved.getOffhandItem().isEmpty(), "the totem did not help");

        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        for (String region : Anatomy.of(cow).regions()) wound(cow, region + ".bleed");
        Vitals.live(List.of(cow), 20, 0, Vitals.NOTHING);
        test.assertTrue(cow.isAlive() && Health.condition(cow) < 1, "the cow does not weaken: " + Health.condition(cow));
        var herd = IntStream.range(0, 100).mapToObj(i -> {
            var one = EntityType.COW.create(test.getLevel());
            wound(one, Anatomy.of(one).regions().getFirst() + ".cut");
            return one;
        }).toList();
        long start = 0;
        for (int i = 0; i < 150; i++) {
            if (i == 50) start = System.nanoTime();
            Vitals.live(herd, 0.5f, 0, Vitals.NOTHING);
        }
        RealHumanCraft.LOG.info("100 wounded cows: {} us per round, one round every 10 ticks", (System.nanoTime() - start) / 100_000);
        Vitals.live(List.of(cow), 600, 0, Vitals.NOTHING);
        test.assertTrue(!cow.isAlive(), "the cow does not bleed to death");
        test.succeed();
    }

    /** What the gate does after a wound: the blow, a look at the body, and the end if that says so. */
    private static void blow(LivingEntity body, Injuries.Kind kind, float damage, String region) {
        Injuries.hit(body, new Injuries.Blow(kind, damage, region, null, null));
        Health.settle(body, body.damageSources().generic());
    }

    /** An arrow from the front at a height, as share of the body's. */
    private static void shoot(GameTestHelper test, LivingEntity body, double height, float damage) {
        var arrow = EntityType.ARROW.create(test.getLevel());
        arrow.setPos(body.position().add(0, body.getBbHeight() * height, 0.5));
        arrow.setDeltaMovement(0, 0, -2);
        body.invulnerableTime = 0;
        body.hurt(body.damageSources().arrow(arrow, null), damage);
    }

    static <T extends net.minecraft.world.entity.Mob> T facing(GameTestHelper test, EntityType<T> type) {
        var mob = test.spawnWithNoFreeWill(type, 1, 1, 1);
        mob.setYRot(0);
        mob.yBodyRot = mob.yHeadRot = 0;
        return mob;
    }

    @GameTest(template = "empty")
    public static void peopleDieOnlyOfARealCause(GameTestHelper test) {
        floor(test, 0);
        var villager = facing(test, EntityType.VILLAGER);
        var parts = List.of("chest", "belly", "left_upper_arm", "left_forearm", "right_upper_arm", "right_forearm");
        for (int i = 0; i < 200; i++) {
            blow(villager, Injuries.Kind.BLUNT, 1, parts.get(i % parts.size()));
            if (i % 20 == 0) Vitals.live(List.of(villager), 1, 0, Vitals.NOTHING);
        }
        test.assertTrue(Vitals.worst(villager, ".bruise") > 0.5f && Vitals.worst(villager, ".bone") >= 0.5f, "nothing broken: " + Injuries.of(villager));
        Vitals.live(List.of(villager), 120, 0, Vitals.NOTHING);
        test.assertTrue(villager.isAlive() && villager.getHealth() == villager.getMaxHealth(), "200 blows of a fist kill: " + Injuries.of(villager));
        villager.discard();

        var stabbed = facing(test, EntityType.VILLAGER);
        double w = stabbed.getBbWidth(), h = stabbed.getBbHeight();
        Injuries.hit(stabbed, new Injuries.Blow(Injuries.Kind.PIERCE, 6, null, stabbed.position().add(0.07 * w, 0.66 * h, 1.5), new Vec3(0, 0, -1)));
        int seconds = 0;
        while (stabbed.isAlive() && seconds++ < 120) Vitals.live(List.of(stabbed), 1, 0, Vitals.NOTHING);
        test.assertTrue(!stabbed.isAlive() && seconds <= 40, "a knife in the heart, " + seconds + " s: " + Injuries.of(stabbed));

        var shot = facing(test, EntityType.VILLAGER);
        shoot(test, shot, 0.93, 8);
        test.assertTrue(!shot.isAlive(), "an arrow in the brain: " + Injuries.of(shot));

        var stunned = facing(test, EntityType.VILLAGER);
        blow(stunned, Injuries.Kind.BLUNT, 9, "head");
        Vitals.live(List.of(stunned), 1, 0, Vitals.NOTHING);
        test.assertTrue(stunned.isAlive() && Vitals.out(stunned), "a hard blow to the head: " + Injuries.of(stunned));
        stunned.discard();
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void eachKindOfBodyDiesOfItsOwnCause(GameTestHelper test) {
        floor(test, 0);
        var zombie = facing(test, EntityType.ZOMBIE);
        var parts = List.of("chest", "belly", "left_upper_arm", "right_forearm", "left_thigh", "right_shin");
        for (int i = 0; i < 200; i++) blow(zombie, Injuries.Kind.BLUNT, 3, parts.get(i % parts.size()));
        test.assertTrue(zombie.isAlive(), "200 blows on the body stop a zombie: " + Injuries.of(zombie));
        zombie.removeData(Injuries.STATE);
        for (int i = 0; i < 6; i++) blow(zombie, Injuries.Kind.BLUNT, 3, parts.get(i));
        shoot(test, zombie, 0.93, 10);
        test.assertTrue(!zombie.isAlive(), "an arrow in the head: brain " + Vitals.get(zombie, "brain") + " " + Injuries.of(zombie).entrySet().stream().filter(e -> e.getKey().startsWith("head") || e.getKey().startsWith("neck")).toList());

        var skeleton = facing(test, EntityType.SKELETON);
        int blows = 0;
        while (skeleton.isAlive() && blows++ < 40) blow(skeleton, Injuries.Kind.BLUNT, 6, "head");
        test.assertTrue(!skeleton.isAlive() && blows > 1 && blows < 12, "skull crushed after " + blows);
        var bones = facing(test, EntityType.SKELETON);
        for (String region : Anatomy.of(bones).regions()) if (!region.equals("head") && !region.equals("neck")) wound(bones, region + ".bone");
        test.assertTrue(bones.isAlive(), "dead before anyone looked");
        Vitals.live(List.of(bones), 1, 0, Vitals.NOTHING);
        test.assertTrue(!bones.isAlive(), "stands on broken bones: " + Injuries.of(bones));

        var golem = facing(test, EntityType.IRON_GOLEM);
        blows = 0;
        while (golem.isAlive() && blows++ < 300) blow(golem, Injuries.Kind.CUT, 6, "chest");
        test.assertTrue(!golem.isAlive() && blows > 8, "the core after " + blows);

        var slime = test.spawnWithNoFreeWill(EntityType.SLIME, 1, 1, 1);
        slime.setSize(2, true);
        blows = 0;
        while (slime.isAlive() && blows++ < 60) {
            slime.invulnerableTime = 0;
            slime.hurt(slime.damageSources().mobAttack(bones), 1);
        }
        test.assertTrue(!slime.isAlive() && blows > 1, "slime after " + blows + " " + Injuries.of(slime));

        var snow = test.spawnWithNoFreeWill(EntityType.SNOW_GOLEM, 1, 1, 1);
        blows = 0;
        while (snow.isAlive() && blows++ < 60) {
            snow.invulnerableTime = 0;
            snow.hurt(snow.damageSources().drown(), 1);
        }
        test.assertTrue(!snow.isAlive() && blows > 1, "a snow golem does not melt: " + blows);

        var blaze = test.spawnWithNoFreeWill(EntityType.BLAZE, 1, 1, 1);
        blows = 0;
        while (blaze.isAlive() && blows++ < 60) blow(blaze, Injuries.Kind.CUT, 6, "body");
        test.assertTrue(!blaze.isAlive(), "a blaze does not go out: " + Injuries.of(blaze));

        var iron = facing(test, EntityType.IRON_GOLEM);
        wound(iron, "chest.bone");
        wound(iron, "belly.bone");
        var cracks = iron.getCrackiness();
        for (String region : Anatomy.of(iron).regions()) wound(iron, region + ".bone");
        var state = Injuries.copy(Injuries.of(iron));
        state.put("heart_core", 0.8f);
        iron.setData(Injuries.STATE, state);
        Vitals.live(List.of(iron), 0, 0, Vitals.NOTHING);
        test.assertTrue(iron.isAlive() && iron.getCrackiness() != cracks, "no cracks: " + iron.getCrackiness());
        iron.discard();

        // The bar and the armour below half go by the body.
        var wither = test.spawnWithNoFreeWill(EntityType.WITHER, 1, 2, 1);
        test.assertTrue(!wither.isPowered() && Health.condition(wither) == 1, "armoured while whole");
        for (int i = 0; i < 6; i++) {
            wither.invulnerableTime = 0;
            wither.hurt(wither.damageSources().generic(), wither.getMaxHealth() / 10);
        }
        float left = Health.condition(wither);
        test.assertTrue(wither.isAlive() && left < 0.5f && left > 0.2f && wither.isPowered() && wither.getHealth() == wither.getMaxHealth(), "the wither's condition " + left);
        wither.heal(wither.getMaxHealth() / 4);
        test.assertTrue(Health.condition(wither) > left, "healing gives nothing back");
        for (int i = 0; i < 20 && wither.isAlive(); i++) {
            wither.invulnerableTime = 0;
            wither.hurt(wither.damageSources().generic(), wither.getMaxHealth() / 10);
        }
        test.assertTrue(!wither.isAlive(), "a wither without end: " + Injuries.of(wither));
        test.succeed();
    }

    /** Blows until it dies, with half a second between them; 999 when it never does. */
    private static int blowsToKill(LivingEntity victim, LivingEntity attacker, float damage, String region, Injuries.Kind kind) {
        for (int blows = 1; blows <= 200; blows++) {
            if (region == null) {
                victim.invulnerableTime = 0;
                victim.hurt(victim.damageSources().mobAttack(attacker), damage);
            } else {
                blow(victim, kind, damage, region);
            }
            if (victim.isAlive()) Vitals.live(List.of(victim), 0.5f, 0, Vitals.NOTHING);
            if (!victim.isAlive()) return blows;
        }
        return 999;
    }

    @GameTest(template = "empty")
    public static void fightsEndAfterASensibleNumberOfBlows(GameTestHelper test) {
        floor(test, 0);
        var fist = facing(test, EntityType.HUSK);
        var sword = facing(test, EntityType.HUSK);
        fist.moveTo(test.absoluteVec(new Vec3(1, 1, 3)));
        sword.moveTo(test.absoluteVec(new Vec3(1, 1, 3)));
        sword.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        // A player without a connection can't be knocked over.
        boolean tumbles = ServerConfig.TUMBLES.get();
        ServerConfig.TUMBLES.set(false);
        for (var type : List.of(EntityType.VILLAGER, EntityType.COW, EntityType.CHICKEN, EntityType.ZOMBIE, EntityType.SKELETON, EntityType.PLAYER)) {
            var counts = new int[4];
            for (int way = 0; way < 4; way++) {
                LivingEntity victim = type == EntityType.PLAYER ? person(test) : (LivingEntity) test.spawnWithNoFreeWill((EntityType<net.minecraft.world.entity.Mob>) type, 1, 1, 1);
                counts[way] = blowsToKill(victim, way < 2 ? fist : sword, way < 2 ? 1 : 6, way % 2 == 0 ? null : "head", way < 2 ? Injuries.Kind.BLUNT : Injuries.Kind.CUT);
                victim.discard();
            }
            String all = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath() + ": fist " + counts[0] + ", fist on the head " + counts[1] + ", sword " + counts[2] + ", sword on the head " + counts[3];
            RealHumanCraft.LOG.info("Blows to kill a {}", all);
            test.assertTrue(counts[3] <= 12, "a sword to the head takes too long, " + all);
            if (type == EntityType.COW || type == EntityType.CHICKEN) test.assertTrue(counts[1] <= 40 && counts[2] <= 60, "no meat, " + all);
        }
        ServerConfig.TUMBLES.set(tumbles);
        test.succeed();
    }

    /** Blows of a fist until someone is out cold, at two a second; 999 when never. */
    private static int blowsToDown(LivingEntity victim, List<String> where) {
        for (int blows = 1; blows <= 100; blows++) {
            blow(victim, Injuries.Kind.BLUNT, 1, where.get(blows % where.size()));
            Vitals.live(List.of(victim), 0.5f, 0, Vitals.NOTHING);
            if (!victim.isAlive()) return 999;
            if (Vitals.out(victim)) return blows;
        }
        return 999;
    }

    @GameTest(template = "empty")
    public static void fistsKnockOutLongBeforeTheyKill(GameTestHelper test) {
        floor(test, 0);
        var body = List.of("chest", "belly", "left_upper_arm", "right_forearm", "left_thigh", "right_shin");
        boolean tumbles = ServerConfig.TUMBLES.get();
        ServerConfig.TUMBLES.set(false);
        // Restored before any assert that may throw, or later tests run without tumbles.
        var seen = new ArrayList<int[]>();
        for (boolean player : new boolean[] {false, true}) {
            Supplier<LivingEntity> one = () -> player ? person(test) : facing(test, EntityType.VILLAGER);
            var a = one.get();
            var b = one.get();
            int head = blowsToDown(a, List.of("head")), trunk = blowsToDown(b, body);
            RealHumanCraft.LOG.info("Fists put {} down: {} on the head, {} on the body", player ? "a player" : "a villager", head, trunk);
            seen.add(new int[] {head, trunk});
            a.discard();
            b.discard();
        }
        ServerConfig.TUMBLES.set(tumbles);
        for (var one : seen) {
            test.assertTrue(one[0] >= 6 && one[0] <= 15, "on the head: " + one[0]);
            test.assertTrue(one[1] >= 20 && one[1] <= 40, "on the body: " + one[1]);
        }
        var zombie = facing(test, EntityType.ZOMBIE);
        int blows = blowsToKill(zombie, zombie, 1, "head", Injuries.Kind.BLUNT);
        RealHumanCraft.LOG.info("Fists crush a zombie's skull after {}", blows);
        test.assertTrue(blows >= 18 && blows <= 32, "a rotten skull: " + blows);
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void specialBodiesBreakTheirOwnWay(GameTestHelper test) {
        floor(test, 0);
        alive(test, () -> breakTheirOwnWay(test));
    }

    private static void breakTheirOwnWay(GameTestHelper test) {
        var creeper = test.spawnWithNoFreeWill(EntityType.CREEPER, 1, 1, 1);
        for (int i = 0; i < 200; i++) Injuries.hit(creeper, new Injuries.Blow(Injuries.Kind.BLUNT, 1, "chest", null, null));
        test.assertTrue(!creeper.isIgnited(), "a fist sets a creeper off");
        int shots = 0;
        while (!creeper.isIgnited() && shots++ < 200) {
            creeper.removeData(Injuries.STATE);
            Injuries.hit(creeper, new Injuries.Blow(Injuries.Kind.PROJECTILE, 8, null, creeper.position().add(0, creeper.getBbHeight() * 0.53, 1.5), new Vec3(0, 0, -1)));
        }
        RealHumanCraft.LOG.info("A creeper went off at arrow {} in its sac", shots);
        test.assertTrue(creeper.isIgnited(), "no arrow reaches the sac: " + Injuries.of(creeper));
        creeper.discard();

        var bee = EntityType.BEE.create(test.getLevel());
        for (var type : List.of(EntityType.SILVERFISH, EntityType.ENDERMITE, EntityType.BAT, EntityType.BEE, EntityType.COD)) {
            var tiny = test.spawnWithNoFreeWill(type, 1, 1, 1);
            test.assertTrue(Anatomy.of(tiny).regions().size() == 1 && Anatomy.of(tiny).organs() == 1, "more than one place in " + type);
            int blows = blowsToKill(tiny, bee, 1, "body", Injuries.Kind.BLUNT);
            RealHumanCraft.LOG.info("Blows to kill a {}: {}", BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath(), blows);
            test.assertTrue(blows <= 20, "a " + type + " takes " + blows);
            tiny.discard();
        }

        var enderman = test.spawnWithNoFreeWill(EntityType.ENDERMAN, 2, 1, 2);
        var from = enderman.position();
        var state = Injuries.copy(Injuries.of(enderman));
        state.put("vital.blood", 0.35f);
        enderman.setData(Injuries.STATE, state);
        enderman.setLastHurtByMob(bee);
        Vitals.live(List.of(enderman), 0.5f, 0, Vitals.NOTHING);
        test.assertTrue(enderman.isAlive() && enderman.getLastHurtByMob() == null && !enderman.position().equals(from), "a dying enderman stays: " + Health.condition(enderman));
        enderman.discard();

        var ghast = test.spawnWithNoFreeWill(EntityType.GHAST, 2, 12, 2);
        var phantom = test.spawnWithNoFreeWill(EntityType.PHANTOM, 2, 8, 2);
        var vex = test.spawnWithNoFreeWill(EntityType.VEX, 2, 8, 4);
        double high = ghast.getY(), wing = phantom.getY(), fairy = vex.getY();
        wound(ghast, "body.muscle");
        wound(phantom, "left_wing.bone");
        wound(vex, "heart");
        test.succeedWhen(() -> {
            test.assertTrue(ghast.getY() < high - 1, "the ghast still floats: " + (high - ghast.getY()));
            test.assertTrue(phantom.getY() < wing - 2 && vex.getY() < fairy - 2, "still flying: " + (wing - phantom.getY()) + " " + (fairy - vex.getY()));
            for (var one : List.of(ghast, phantom, vex)) one.discard();
        });
    }

    /** What Minecraft decides by health points goes by the body. */
    @GameTest(template = "empty")
    public static void minecraftAsksTheBody(GameTestHelper test) throws Exception {
        floor(test, 0);
        var keeper = person(test);
        var horse = test.spawnWithNoFreeWill(EntityType.HORSE, 1, 1, 1);
        horse.setTamed(true);
        keeper.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 5));
        horse.mobInteract(keeper, InteractionHand.MAIN_HAND);
        // A grown horse that is whole only takes it to be calmed, not to be healed.
        test.assertTrue(Health.number(horse) == horse.getMaxHealth(), "a whole horse is hurt: " + Health.number(horse));
        var state = Injuries.copy(Injuries.of(horse));
        state.put("vital.blood", 0.3f);
        horse.setData(Injuries.STATE, state);
        Vitals.live(List.of(horse), 0, 0, Vitals.NOTHING);
        float before = Vitals.get(horse, "vital.blood");
        keeper.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 5));
        horse.mobInteract(keeper, InteractionHand.MAIN_HAND);
        test.assertTrue(keeper.getMainHandItem().getCount() == 4 && Vitals.get(horse, "vital.blood") < before, "wheat heals no horse: " + Vitals.get(horse, "vital.blood"));

        var wolf = test.spawnWithNoFreeWill(EntityType.WOLF, 1, 1, 2);
        wolf.setTame(true, true);
        wolf.setOwnerUUID(keeper.getUUID());
        float up = wolf.getTailAngle();
        keeper.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 5));
        wound(wolf, "left_front_leg.bone");
        test.assertTrue(wolf.getTailAngle() < up, "the tail stays up");
        wolf.mobInteract(keeper, InteractionHand.MAIN_HAND);
        test.assertTrue(keeper.getMainHandItem().getCount() == 4, "a hurt wolf is not fed: " + keeper.getMainHandItem().getCount());

        var eater = person(test);
        state = Injuries.copy(Injuries.of(eater));
        state.put("vital.blood", 0.3f);
        eater.setData(Injuries.STATE, state);
        Vitals.live(List.of(eater), 0, 0, Vitals.NOTHING);
        var board = test.getLevel().getScoreboard();
        var objective = board.addObjective("rhc", net.minecraft.world.scores.criteria.ObjectiveCriteria.HEALTH, Component.literal("h"),
                net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER, false, null);
        eater.doTick();
        int score = board.getOrCreatePlayerScore(eater, objective).get();
        test.assertTrue(score == net.minecraft.util.Mth.ceil(Health.condition(eater) * 20) && score < 20, "score " + score + " for " + Health.condition(eater));
        board.removeObjective(objective);
        // A wounded fish keeps its wound in a bucket, a mooshroom when it is sheared.
        var fish = test.spawnWithNoFreeWill(EntityType.COD, 1, 1, 1);
        wound(fish, "body.muscle");
        var bucket = new ItemStack(Items.COD_BUCKET);
        fish.saveToBucketTag(bucket);
        var freed = EntityType.COD.create(test.getLevel());
        freed.loadFromBucketTag(bucket.getOrDefault(net.minecraft.core.component.DataComponents.BUCKET_ENTITY_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag());
        test.assertTrue(Vitals.get(freed, "body.muscle") > 0, "the bucket healed it: " + Injuries.of(freed));
        fish.discard();
        var mooshroom = test.spawnWithNoFreeWill(EntityType.MOOSHROOM, 1, 1, 1);
        wound(mooshroom, "left_front_leg.bone");
        var at = mooshroom.getBoundingBox().inflate(1);
        mooshroom.shear(net.minecraft.sounds.SoundSource.PLAYERS);
        var cows = test.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, at, c -> c.getType() == EntityType.COW);
        test.assertTrue(!cows.isEmpty() && Vitals.get(cows.get(0), "left_front_leg.bone") > 0, "shearing healed it");
        cows.forEach(Entity::discard);
        // A bee that has stung still dies of it.
        var stinger = test.spawnWithNoFreeWill(EntityType.BEE, 1, 2, 1);
        stinger.hurt(stinger.damageSources().generic(), stinger.getHealth());
        test.assertTrue(!stinger.isAlive(), "a bee that has stung lives on: " + Injuries.of(stinger));
        // Every class that is taught to ask the body must take it.
        for (var taught : List.of("world.entity.animal.Cat", "world.entity.animal.camel.Camel", "world.entity.animal.horse.Llama", "world.entity.monster.Witch",
                "world.entity.monster.Shulker", "world.entity.animal.axolotl.Axolotl", "world.entity.monster.Creeper", "world.entity.raid.Raid",
                "world.effect.RegenerationMobEffect")) {
            try {
                Class.forName("net.minecraft." + taught);
            } catch (Throwable e) {
                test.fail(taught + " does not take it: " + e);
            }
        }
        test.succeed();
    }

    /** Hits on a boss until its body is done for, by a sword or a bow, on the head or the body. */
    private static int fight(GameTestHelper test, LivingEntity boss, boolean bow, boolean head) {
        var player = person(test);
        for (int hits = 1; hits <= 400; hits++) {
            var source = boss.damageSources().playerAttack(player);
            if (bow) {
                var arrow = EntityType.ARROW.create(test.getLevel());
                arrow.setOwner(player);
                double height = head ? 0.92 : 0.6;
                arrow.setPos(boss.position().add(0, boss.getBbHeight() * height, boss.getBbWidth()));
                arrow.setDeltaMovement(0, 0, -3);
                source = boss.damageSources().arrow(arrow, player);
            } else {
                player.moveTo(boss.position().add(0, 0, boss.getBbWidth()));
            }
            boss.invulnerableTime = 0;
            if (boss instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
                dragon.hurt(head ? dragon.head : dragon.getSubEntities()[2], source, bow ? 9 : 7);
                if (dragon.getPhaseManager().getCurrentPhase().getPhase() == net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.DYING) return hits;
            } else {
                boss.hurt(source, bow ? 9 : 7);
            }
            if (!boss.isAlive()) return hits;
        }
        return 999;
    }

    private static Object field(Object of, String name) throws Exception {
        var field = of.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(of);
    }

    @GameTest(template = "empty")
    public static void bossesFallAndTheirBarsShowIt(GameTestHelper test) throws Exception {
        floor(test, 0);
        for (var type : List.of(EntityType.WITHER, EntityType.ENDER_DRAGON)) {
            var counts = new StringBuilder();
            for (int way = 0; way < 4; way++) {
                var boss = test.spawnWithNoFreeWill(type, 2, 2, 4);
                boss.setYRot(0);
                boss.yBodyRot = 0;
                int hits = fight(test, boss, way >= 2, way % 2 == 1);
                // A bow can't touch a wither under half, as in Minecraft.
                if (type != EntityType.WITHER || way < 2) test.assertTrue(hits <= boss.getMaxHealth() / 2, type + " way " + way + " takes " + hits);
                counts.append(List.of("sword body ", ", sword head ", ", bow body ", ", bow head ").get(way)).append(hits);
                boss.discard();
            }
            RealHumanCraft.LOG.info("Hits to beat {}: {}", BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath(), counts);
        }

        var wither = test.spawnWithNoFreeWill(EntityType.WITHER, 2, 2, 4);
        var bar = (net.minecraft.server.level.ServerBossEvent) field(wither, "bossEvent");
        var step = net.minecraft.world.entity.boss.wither.WitherBoss.class.getDeclaredMethod("customServerAiStep");
        step.setAccessible(true);
        step.invoke(wither);
        test.assertTrue(bar.getProgress() == 1, "a whole wither: " + bar.getProgress());
        var state = Injuries.copy(Injuries.of(wither));
        state.put("brain", 0.5f);
        wither.setData(Injuries.STATE, state);
        Vitals.live(List.of(wither), 0, 0, Vitals.NOTHING);
        step.invoke(wither);
        test.assertTrue(bar.getProgress() < 0.55f, "the wither's bar ignores its brain: " + bar.getProgress());
        wither.discard();

        var dragon = test.spawnWithNoFreeWill(EntityType.ENDER_DRAGON, 2, 2, 4);
        var fight = new net.minecraft.world.level.dimension.end.EndDragonFight(test.getLevel(), 0, net.minecraft.world.level.dimension.end.EndDragonFight.Data.DEFAULT);
        var uuid = fight.getClass().getDeclaredField("dragonUUID");
        uuid.setAccessible(true);
        uuid.set(fight, dragon.getUUID());
        var dragonBar = (net.minecraft.server.level.ServerBossEvent) field(fight, "dragonEvent");
        wound(dragon, "vital.venom");
        state = Injuries.copy(Injuries.of(dragon));
        state.put("vital.trauma", 0.5f);
        dragon.setData(Injuries.STATE, state);
        Vitals.live(List.of(dragon), 0, 0, Vitals.NOTHING);
        fight.updateDragon(dragon);
        test.assertTrue(Math.abs(dragonBar.getProgress() - 0.5f) < 0.05f, "the dragon's bar: " + dragonBar.getProgress());
        float left = Health.condition(dragon);
        dragon.nearestCrystal = EntityType.END_CRYSTAL.create(test.getLevel());
        Vitals.live(List.of(dragon), 10, 0, Vitals.NOTHING);
        test.assertTrue(Health.condition(dragon) > left + 0.05f, "the crystal heals nothing: " + left + " " + Health.condition(dragon));
        dragon.discard();
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aKilledAnimalGivesWhatItAlwaysDid(GameTestHelper test) {
        floor(test, 0);
        var player = person(test);
        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        var got = new HashSet<String>();
        java.util.function.Consumer<LivingDropsEvent> drops = e -> {
            if (e.getEntity() == cow && e.getDrops().stream().anyMatch(i -> i.getItem().is(Items.BEEF))) got.add("beef");
        };
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent> experience = e -> {
            if (e.getEntity() == cow && e.getDroppedExperience() > 0) got.add("experience");
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(drops);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(experience);
        // Hurt by the player, then it dies of that wound a moment later.
        test.runAfterDelay(5, () -> {
        cow.hurt(cow.damageSources().playerAttack(player), 6);
        for (String region : Anatomy.of(cow).regions()) wound(cow, region + ".bleed");
        Vitals.live(List.of(cow), 1200, 0, Vitals.NOTHING);
        test.assertTrue(!cow.isAlive(), "the cow does not bleed to death");
        });
        test.succeedWhen(() -> {
            test.assertTrue(got.size() == 2, "dropped only " + got);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(drops);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(experience);
        });
    }

    @GameTest(template = "empty")
    public static void theWorldStillKillsAndATotemSaves(GameTestHelper test) {
        floor(test, 0);
        var sources = test.getLevel().damageSources();
        // Hunger kills as far as the difficulty lets it, as in Minecraft.
        var server = test.getLevel().getServer();
        var difficulty = test.getLevel().getDifficulty();
        server.setDifficulty(net.minecraft.world.Difficulty.HARD, true);
        for (var source : List.of(sources.lava(), sources.inFire(), sources.drown(), sources.starve(), sources.magic(), sources.fellOutOfWorld(), sources.genericKill())) {
            for (var victim : List.of(person(test), test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1))) {
                int blows = 0;
                while (victim.isAlive() && blows++ < 100) {
                    victim.invulnerableTime = 0;
                    victim.hurt(source, 4);
                }
                test.assertTrue(!victim.isAlive(), source.getMsgId() + " does not kill " + victim.getType() + ": " + Injuries.of(victim));
                victim.discard();
            }
        }
        server.setDifficulty(difficulty, true);
        var burnt = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        for (int i = 0; i < 100 && burnt.isAlive(); i++) {
            burnt.invulnerableTime = 0;
            burnt.hurt(sources.lava(), 4);
        }
        test.assertTrue(!burnt.isAlive(), "a zombie walks out of lava: " + Injuries.of(burnt));

        var golden = person(test);
        golden.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(4);
        golden.setAbsorptionAmount(4);
        golden.hurt(sources.magic(), 3);
        test.assertTrue(golden.getAbsorptionAmount() == 1 && Injuries.of(golden).isEmpty(), "absorption: " + golden.getAbsorptionAmount() + Injuries.of(golden));
        golden.invulnerableTime = 0;
        golden.hurt(sources.magic(), 6);
        float hurt = Health.condition(golden);
        test.assertTrue(golden.getAbsorptionAmount() == 0 && hurt < 0.8f && golden.getHealth() == golden.getMaxHealth(), "magic: " + hurt + Injuries.of(golden));
        golden.heal(4);
        test.assertTrue(Health.condition(golden) > hurt + 0.1f, "a potion gives nothing: " + Health.condition(golden));

        var saved = person(test);
        saved.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        for (int i = 0; i < 100 && !saved.getOffhandItem().isEmpty(); i++) {
            saved.invulnerableTime = 0;
            saved.hurt(sources.lava(), 4);
        }
        Vitals.live(List.of(saved), 1, 0, Vitals.NOTHING);
        test.assertTrue(saved.isAlive() && saved.getOffhandItem().isEmpty() && saved.getHealth() == saved.getMaxHealth() && Health.condition(saved) > 0.6f,
                "the totem did not help: " + saved.isAlive() + saved.getHealth() + Injuries.of(saved));
        test.succeed();
    }

    /** Health points are touched in one place only. */
    @GameTest(template = "empty")
    public static void onlyTheGateTouchesHealthPoints(GameTestHelper test) throws Exception {
        // The server runs somewhere under the project.
        var sources = java.nio.file.Path.of("").toAbsolutePath();
        while (!java.nio.file.Files.isDirectory(sources.resolve("src/main/java"))) sources = sources.getParent();
        sources = sources.resolve("src/main/java");
        var forbidden = java.util.regex.Pattern.compile("setHealth\\(|(?<!Marks)\\.heal\\(|hurt\\([^;]*(MAX_VALUE|LETHAL)");
        var found = new ArrayList<String>();
        try (var files = java.nio.file.Files.walk(sources)) {
            for (var file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String name = file.getFileName().toString();
                if (name.equals("Health.java") || name.equals("ServerTests.java") || name.equals("DevChecks.java")) continue;
                for (String line : java.nio.file.Files.readAllLines(file)) if (forbidden.matcher(line).find()) found.add(name + ": " + line.trim());
            }
        }
        test.assertTrue(found.isEmpty(), "health points outside the gate: " + found);
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void disabilitiesLast(GameTestHelper test) {
        var player = person(test);
        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.SEVER, 0, "left_thigh", null, null));
        wound(player, "eye_right");
        Vitals.stabilise(player);
        Vitals.live(List.of(player), 1200, 2, Vitals.NOTHING);
        var state = Injuries.of(player);
        test.assertTrue(state.containsKey("left_thigh.lost") && state.containsKey("left_shin.lost") && state.getOrDefault("eye_right", 0f) > 0.9f, "healed what never heals: " + state);
        test.assertTrue(Gait.of(player).way() == Gait.Way.HOP && !Vitals.bleeding(player), "one leg must hop: " + Gait.of(player));

        // Leaving the game and coming back.
        var saved = player.saveWithoutId(new CompoundTag());
        var back = person(test);
        back.load(saved);
        test.assertTrue(Injuries.of(back).equals(state), "a relog changed the body: " + Injuries.of(back));

        // Respawning: a new, healthy body, unless the world keeps disabilities on respawn.
        test.assertTrue(!ServerConfig.KEEP_DISABILITIES.get(), "must be off by default");
        var reborn = person(test);
        Ghost.reborn(player, reborn);
        test.assertTrue(Injuries.of(reborn).isEmpty(), "a respawn kept the old body: " + Injuries.of(reborn));
        ServerConfig.KEEP_DISABILITIES.set(true);
        var kept = person(test);
        Ghost.reborn(player, kept);
        ServerConfig.KEEP_DISABILITIES.set(false);
        test.assertTrue(Injuries.of(kept).keySet().containsAll(List.of("left_thigh.lost", "eye_right")) && !Injuries.of(kept).containsKey("vital.pulse"), "kept: " + Injuries.of(kept));
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void foodSleepAndHardBlows(GameTestHelper test) {
        var player = person(test);
        for (String need : List.of("protein", "carbs", "vitamins", "water", "sleep")) wound(player, "vital." + need);
        Vitals.live(List.of(player), 0, 0, Nutrition.of(new ItemStack(Items.RABBIT_STEW)));
        test.assertTrue(Vitals.get(player, "vital.protein") < 0.7f && Vitals.get(player, "vital.water") < 0.8f, "a stew feeds nobody: " + Injuries.of(player));
        test.assertTrue(Nutrition.of(new ItemStack(Items.POTION)).water() > 0.3f && Nutrition.of(new ItemStack(Items.STONE)) == null, "wrong food list");
        Vitals.live(List.of(player), 500, 2, Vitals.NOTHING);
        test.assertTrue(Vitals.get(player, "vital.sleep") == 0, "a night in bed is no rest");

        var sources = test.getLevel().damageSources();
        player.hurt(sources.fall(), 6);
        test.assertTrue(player.isAlive() && Health.condition(player) > 0.75f, "a small fall costs too much: " + Health.condition(player));
        player.invulnerableTime = 0;
        player.hurt(sources.fall(), 40);
        test.assertTrue(!player.isAlive(), "a fall from a tower is survived: " + Health.condition(player) + Injuries.of(player));
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void aBlowTurnsAReactionAsFarAndAsHardAsItWas(GameTestHelper test) {
        floor(test, 0);
        // Facing south: a push to the north comes from the front, one to the east throws to the left.
        float front = Push.from(0, -1, 0), behind = Push.from(0, 1, 0), left = Push.from(1, 0, 0), turned = Push.from(-1, 0, 90);
        test.assertTrue(Math.abs(front) < 0.01 && Math.abs(Math.abs(behind) - Math.PI) < 0.01 && Math.abs(left - Math.PI / 2) < 0.01 && Math.abs(Math.abs(turned) - Math.PI) < 0.01,
                "directions " + front + " " + behind + " " + left + " " + turned);
        float scratch = Push.strength(0.5f, 20), heavy = Push.strength(9, 20);
        test.assertTrue(scratch < 0.5f && heavy > 1.2f && Push.strength(100, 20) <= 1.35f, "strength " + scratch + " " + heavy);
        for (float[] way : new float[][] {{front, 1, 0}, {behind, -1, 0}, {left, 0, 1}}) {
            float[] trunk = {-20, 0, 0};
            Push.of(way[0], 1, 7).turn(1, trunk);
            test.assertTrue(Math.abs(trunk[0] + 20 * way[1]) <= 2.1f && Math.abs(trunk[2] + 20 * way[2]) <= 2.1f, "trunk " + trunk[0] + " " + trunk[2]);
        }
        // The legs lean against the trunk, so that the feet stay where they were.
        float[] leg = {20, 0, 0};
        Push.of(left, 1, 7).turn(3, leg);
        test.assertTrue(leg[2] < -17, "leg " + leg[2]);
        test.assertTrue(Push.of(left, 1, 1234).equals(Push.of(left, 1, 1234)), "the same seed, another push");
        test.assertTrue(IntStream.range(0, 16).mapToObj(i -> Push.of(0, 1, i).flip()).distinct().count() == 2, "the head always turns the same way");
        float first = 1.35f, second = Push.of(0, first, 3).after(Push.of(0, first, 3).strength()).strength();
        test.assertTrue(second >= Push.LEAST && second + first <= Push.BOTH + 0.2f, "two hits " + second);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "stings")
    public static void beesLeaveStingers(GameTestHelper test) {
        var level = test.getLevel();
        double before = ServerConfig.BEE_ALLERGY.get();
        ServerConfig.BEE_ALLERGY.set(0.0);
        var victim = person(test);
        var bee = EntityType.BEE.create(level);
        bee.setPos(victim.position().add(0, 1, 0.5));
        victim.hurt(level.damageSources().sting(bee), 2);
        float venom = Vitals.get(victim, "vital.venom");
        test.assertTrue(Stuck.of(victim).size() == 1 && Stuck.of(victim).getFirst().sting() && Vitals.worst(victim, ".bruise") > 0, "no stinger: " + Stuck.of(victim) + Injuries.of(victim));
        test.assertTrue(Vitals.worst(victim, ".stuck") == 0 && Vitals.worst(victim, ".bleed") == 0 && Vitals.get(victim, "vital.allergy") == 0, "more than a sting: " + Injuries.of(victim));
        victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200), bee);
        test.assertTrue(Vitals.get(victim, "vital.venom") == venom && venom > 0, "the poison counted twice: " + Injuries.of(victim));

        var back = person(test);
        back.load(victim.saveWithoutId(new CompoundTag()));
        test.assertTrue(Stuck.of(back).size() == 1 && Stuck.of(back).getFirst().sting() && Vitals.get(back, "vital.stinger") == Vitals.get(victim, "vital.stinger"), "a relog lost the stinger");

        victim.hurtTime = 0;
        test.assertTrue(Actions.start(victim, victim, Actions.Kind.PULL, InteractionHand.MAIN_HAND), "could not pull it");
        Actions.tick(level.getServer().getTickCount() + 200);
        test.assertTrue(Stuck.of(victim).isEmpty() && Vitals.get(victim, "vital.stinger") == 0, "the stinger stayed: " + Injuries.of(victim));
        test.assertTrue(!victim.getInventory().contains(new ItemStack(Items.ARROW)) && !victim.getInventory().contains(new ItemStack(Stuck.STINGER)), "a stinger became an item");

        // Broken off halfway, it stays and tears nothing.
        Stings.sting(victim);
        victim.hurtTime = 0;
        test.assertTrue(Actions.start(victim, victim, Actions.Kind.PULL, InteractionHand.MAIN_HAND), "could not pull it again");
        Actions.tick(level.getServer().getTickCount() + 12);
        victim.setPos(victim.position().add(2, 0, 0));
        Actions.tick(level.getServer().getTickCount() + 13);
        test.assertTrue(Stuck.of(victim).size() == 1 && Vitals.worst(victim, ".hole") == 0 && Vitals.worst(victim, ".bleed") == 0, "half a pull tore: " + Injuries.of(victim));

        // The way a bee itself attacks, with the poison it brings.
        var other = person(test);
        test.assertTrue(bee.doHurtTarget(other) && Stuck.of(other).size() == 1 && Vitals.get(other, "vital.venom") == venom
                && !other.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "a real attack: " + Stuck.of(other) + Injuries.of(other));

        var golem = EntityType.IRON_GOLEM.create(level);
        golem.setPos(victim.position());
        golem.hurt(level.damageSources().sting(bee), 2);
        test.assertTrue(Stuck.of(golem).isEmpty(), "a stinger in iron");

        ServerConfig.BEE_ALLERGY.set(100.0);
        var allergic = person(test);
        Stings.sting(allergic);
        ServerConfig.BEE_ALLERGY.set(before);
        Vitals.live(List.of(allergic, back), 30, 0, Vitals.NOTHING);
        test.assertTrue(Vitals.get(allergic, "vital.anaphylaxis") > 0.1f && Vitals.get(back, "vital.anaphylaxis") == 0, "allergy: " + Injuries.of(allergic) + Injuries.of(back));
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void arrowsStayAndWoundsScar(GameTestHelper test) {
        var level = test.getLevel();
        var victim = person(test);
        var arrow = EntityType.ARROW.create(level);
        arrow.pickup = AbstractArrow.Pickup.ALLOWED;
        arrow.setPos(victim.position().add(0, 1.2, 0.5));
        arrow.setDeltaMovement(0, 0, -0.8);
        victim.hurt(level.damageSources().arrow(arrow, null), 3);
        var stuck = Stuck.of(victim);
        test.assertTrue(stuck.size() == 1 && Math.abs(stuck.getFirst().point().y - 1.2) < 0.2 && stuck.getFirst().region().equals("chest"), "an arrow in the chest: " + stuck);
        test.assertTrue(Vitals.get(victim, "chest.stuck") == 1 && !Marks.of(victim).isEmpty(), "body and skin don't know about it: " + Injuries.of(victim));
        Vitals.live(List.of(victim), 200, 2, Vitals.NOTHING);
        test.assertTrue(Vitals.get(victim, "chest.hole") > 0, "it healed around the arrow");

        var back = person(test);
        back.load(victim.saveWithoutId(new CompoundTag()));
        test.assertTrue(Stuck.of(back).size() == 1 && ItemStack.matches(Stuck.of(back).getFirst().item(), stuck.getFirst().item()) && Marks.of(back).equals(Marks.of(victim)), "a relog lost arrows or marks");

        // It never ticks, so the blow would stay fresh forever and break off every action.
        victim.hurtTime = 0;
        int now = level.getServer().getTickCount();
        test.assertTrue(Actions.start(victim, victim, Actions.Kind.SNAP, InteractionHand.MAIN_HAND), "could not snap it");
        Actions.tick(now + 200);
        test.assertTrue(Stuck.of(victim).size() == 1 && !Stuck.of(victim).getFirst().whole(), "the tip must stay");
        victim.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.FORCEPS));
        Actions.start(victim, victim, Actions.Kind.PULL, InteractionHand.MAIN_HAND);
        Actions.tick(now + 400);
        test.assertTrue(Stuck.of(victim).isEmpty() && Vitals.get(victim, "chest.stuck") == 0, "tongs don't get the tip");
        Actions.start(back, back, Actions.Kind.PULL, InteractionHand.MAIN_HAND);
        Actions.tick(now + 400);
        test.assertTrue(Stuck.of(back).isEmpty() && back.getInventory().contains(new ItemStack(Items.ARROW)) && Vitals.get(back, "chest.bleed") > 0.3f, "pulling by hand: " + Injuries.of(back));

        Injuries.hit(victim, new Injuries.Blow(Injuries.Kind.CUT, 4, "left_forearm", null, null));
        // Everything heals at once.
        victim.setData(Injuries.STATE, new HashMap<>(Map.of("vital.protein", 0f)));
        Vitals.live(List.of(victim), 1, 0, Vitals.NOTHING);
        test.assertTrue(Marks.of(victim).stream().anyMatch(m -> m.region().equals("left_forearm") && m.peak() == 0), "no scar is left: " + Marks.of(victim));
        Actions.clear();
        test.succeed();
    }

    /** Starts a treatment by hand; false when the server refuses it. */
    private static boolean begin(ServerPlayer player, net.minecraft.world.item.Item item, String region) {
        Actions.clear();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        return Actions.ask(player, new Actions.Ask(false, player.getId(), region, -1, true));
    }

    /** A whole treatment by hand with this result, reported after a plausible time. */
    private static void byHand(GameTestHelper test, ServerPlayer player, net.minecraft.world.item.Item item, String region, float quality, float tight) {
        int now = test.getLevel().getServer().getTickCount();
        test.assertTrue(begin(player, item, region) && Actions.waiting(player), "could not start " + item);
        test.assertTrue(Actions.step(player, new Actions.Step(player.getId(), region, quality, tight, false), now + 40), "the step was not taken: " + item);
        Actions.tick(now + 2000);
        test.assertTrue(!Actions.busy(player) && player.getMainHandItem().isEmpty(), item + " did not finish");
    }

    private static ServerPlayer hurt(GameTestHelper test, Map<String, Float> state) {
        var player = person(test);
        player.setData(Injuries.STATE, new HashMap<>(state));
        return player;
    }

    /** A cast sets a bone and takes the splint's place; hard blows crack it, then break it off. */
    @GameTest(template = "empty")
    public static void aCastHoldsUntilItIsHit(GameTestHelper test) {
        String shin = "left_shin";
        for (float quality : new float[] {1, 0}) {
            var player = hurt(test, Map.of(shin + ".bone", 1f));
            byHand(test, player, Things.CAST, shin, quality, 0.5f);
            test.assertTrue(Vitals.get(player, shin + ".cast") == 1 && (quality == 1) == (Vitals.get(player, shin + ".crooked") == 0), quality + ": " + Injuries.of(player));
        }
        var player = hurt(test, Map.of(shin + ".bone", 1f, shin + ".splint", 1f));
        test.assertTrue(!Actions.fits(Actions.Kind.CAST, player, "chest") && !Actions.fits(Actions.Kind.CAST, hurt(test, Map.of(shin + ".lost", 1f)), shin), "a cast anywhere");
        // Not byHand: the splint that comes back may land in the emptied hand.
        int now = test.getLevel().getServer().getTickCount();
        test.assertTrue(begin(player, Things.CAST, shin) && Actions.step(player, new Actions.Step(player.getId(), shin, 1, 0.5f, false), now + 40), "no cast over a splint");
        Actions.tick(now + 2000);
        test.assertTrue(Vitals.get(player, shin + ".splint") == 0 && player.getInventory().countItem(Things.SPLINT) == 1, "the splint: " + Injuries.of(player));
        test.assertTrue(!Actions.fits(Actions.Kind.CAST, player, shin) && !Actions.fits(Actions.Kind.SPLINT, player, shin), "twice");

        var back = person(test);
        back.load(player.saveWithoutId(new CompoundTag()));
        test.assertTrue(Vitals.get(back, shin + ".cast") == 1, "lost in the save: " + Injuries.of(back));

        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.BLUNT, 6, shin, null, null));
        test.assertTrue(Vitals.get(player, shin + ".cast") == 0.5f, "not cracked: " + Injuries.of(player));
        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.BLUNT, 6, shin, null, null));
        test.assertTrue(Vitals.get(player, shin + ".cast") == 0, "not broken off: " + Injuries.of(player));
        Actions.clear();
        test.succeed();
    }

    /** Salve is for burns only, makes them close sooner and can't be put on twice. */
    @GameTest(template = "empty")
    public static void salveHelpsABurn(GameTestHelper test) {
        var bare = hurt(test, Map.of("chest.burn", 0.8f));
        var salved = hurt(test, Map.of("chest.burn", 0.8f));
        test.assertTrue(!Actions.fits(Actions.Kind.SALVE, salved, "belly"), "salve without a burn");
        byHand(test, salved, Things.BURN_SALVE, "chest", 1, 0.5f);
        test.assertTrue(Vitals.get(salved, "chest.salve") == 1 && !Actions.fits(Actions.Kind.SALVE, salved, "chest"), "salve: " + Injuries.of(salved));
        for (var p : List.of(bare, salved)) Vitals.watch(p);
        Vitals.live(List.of(bare, salved), 100, 0, Vitals.NOTHING);
        float a = 0.8f - Vitals.get(bare, "chest.burn"), b = 0.8f - Vitals.get(salved, "chest.burn");
        test.assertTrue(a > 0 && b > 1.6f * a, "no faster: " + a + " " + b);
        Actions.clear();
        test.succeed();
    }

    /** A first aid kit cleans, bandages and numbs in one go, four times, and broken off it costs nothing. */
    @GameTest(template = "empty")
    public static void aFirstAidKitDoesThreeThings(GameTestHelper test) {
        String arm = "left_forearm";
        var player = hurt(test, Map.of(arm + ".cut", 0.5f, arm + ".infection", 0.2f, arm + ".bandage", 0.3f));
        test.assertTrue(!Actions.fits(Actions.Kind.KIT, player, "chest"), "a kit on a whole place");
        var kit = new ItemStack(Things.FIRST_AID_KIT);
        player.setItemInHand(InteractionHand.MAIN_HAND, kit);
        int now = test.getLevel().getServer().getTickCount();
        for (int use = 1; use <= 4; use++) {
            var state = Injuries.copy(Injuries.of(player));
            state.put(arm + ".cut", 0.5f);
            state.remove("vital.numb");
            player.setData(Injuries.STATE, state);
            test.assertTrue(Actions.ask(player, new Actions.Ask(false, player.getId(), arm, -1, true)), "no kit, use " + use);
            test.assertTrue(Actions.step(player, new Actions.Step(player.getId(), arm, 1, 0.5f, false), now + 40), "the step was not taken");
            if (use == 1) {
                player.getInventory().selected = 1;
                Actions.tick(now + 50);
                player.getInventory().selected = 0;
                test.assertTrue(!Actions.busy(player) && kit.getDamageValue() == 0 && Vitals.get(player, arm + ".infection") == 0.2f && Vitals.get(player, "vital.numb") == 0, "broken off: " + Injuries.of(player));
                test.assertTrue(Actions.ask(player, new Actions.Ask(false, player.getId(), arm, -1, true)) && Actions.step(player, new Actions.Step(player.getId(), arm, 1, 0.5f, false), now + 40), "not again");
            }
            Actions.tick(now + 2000);
            test.assertTrue(!Actions.busy(player) && Vitals.get(player, arm + ".infection") == 0 && Vitals.get(player, arm + ".bandage") == 1
                    && Math.abs(Vitals.get(player, "vital.numb") - 0.7f / 3) < 0.001f, "use " + use + ": " + Injuries.of(player));
            test.assertTrue(use < 4 ? kit.getDamageValue() == use : player.getMainHandItem().isEmpty(), "uses left after " + use);
        }
        Actions.clear();
        test.succeed();
    }

    /** What the step by hand in the body screen is worth: well done as a tap, badly done worse. */
    @GameTest(template = "empty")
    public static void aStepDecidesTheResult(GameTestHelper test) {
        String arm = "left_forearm";
        // Bandage: whole and firm, few loose rounds, pulled far too tight.
        var player = hurt(test, Map.of());
        byHand(test, player, Things.BANDAGE, arm, 1, 0.5f);
        test.assertTrue(Vitals.get(player, arm + ".bandage") == 1 && Vitals.get(player, arm + ".tight") == 0, "a good bandage: " + Injuries.of(player));
        byHand(test, player, Things.BANDAGE, arm, 0.2f, 0.1f);
        test.assertTrue(Vitals.get(player, arm + ".bandage") < 0.25f, "a loose bandage holds as much, or the old one stayed: " + Injuries.of(player));
        byHand(test, player, Things.BANDAGE, arm, 1, 1);
        test.assertTrue(Vitals.get(player, arm + ".tight") > 0.9f, "not too tight: " + Injuries.of(player));
        byHand(test, player, Things.BANDAGE, arm, 1, 0.5f);
        test.assertTrue(Vitals.get(player, arm + ".tight") == 0, "changing it does not loosen it: " + Injuries.of(player));
        byHand(test, player, Things.BANDAGE, "chest", 1, 1);
        test.assertTrue(Vitals.get(player, "chest.tight") == 0, "a chest is no limb: " + Injuries.of(player));

        // Tourniquet.
        for (float quality : new float[] {1, 0.3f}) {
            player = hurt(test, Map.of(arm + ".bleed", 0.8f));
            byHand(test, player, Things.TOURNIQUET, arm, quality, 0.5f);
            float slack = Vitals.get(player, arm + ".slack");
            test.assertTrue(Vitals.get(player, arm + ".tourniquet") > 0 && (quality == 1 ? slack == 0 : Math.abs(slack - 0.5f) < 0.01f), quality + ": " + Injuries.of(player));
        }

        // Stitches: neat ones leave a smaller scar, ragged ones a bigger one that may open.
        float[] scar = new float[2];
        for (int i = 0; i < 2; i++) {
            player = hurt(test, Map.of());
            Injuries.hit(player, new Injuries.Blow(Injuries.Kind.CUT, 6, arm, null, null));
            byHand(test, player, Things.SUTURE_KIT, arm, i == 0 ? 1 : 0.1f, 0.5f);
            scar[i] = (float) Marks.of(player).stream().filter(Marks.Mark::stitched).mapToDouble(Marks.Mark::size).max().orElseThrow();
            test.assertTrue(i == 0 == (Vitals.get(player, arm + ".seam") == 0) && Vitals.get(player, arm + ".cut") <= 0.1f, "stitches " + i + ": " + Injuries.of(player));
        }
        test.assertTrue(scar[0] < 0.8f * scar[1], "scars %s and %s".formatted(scar[0], scar[1]));
        // Running opens them, and the threads are gone.
        for (int i = 0; i < 60 && Vitals.get(player, arm + ".seam") > 0; i++) {
            player.setSprinting(true);
            Vitals.live(List.of(player), 1, 0, Vitals.NOTHING);
        }
        test.assertTrue(Vitals.get(player, arm + ".cut") > 0.3f && Marks.of(player).stream().noneMatch(Marks.Mark::stitched), "weak stitches held: " + Injuries.of(player));

        // Needle: close enough bruises, a miss gives nothing and keeps the syringe.
        for (float quality : new float[] {1, 0.4f}) {
            player = hurt(test, Map.of());
            byHand(test, player, Things.PAINKILLER, "left_upper_arm", quality, 0.5f);
            test.assertTrue(Vitals.get(player, "vital.numb") > 0.6f && quality == 1 == (Vitals.get(player, "left_upper_arm.bruise") == 0), quality + ": " + Injuries.of(player));
        }
        player = hurt(test, Map.of());
        int now = test.getLevel().getServer().getTickCount();
        test.assertTrue(begin(player, Things.PAINKILLER, "left_upper_arm"), "no needle");
        Actions.step(player, new Actions.Step(player.getId(), "left_upper_arm", 0, 0.5f, false), now + 40);
        test.assertTrue(!Actions.busy(player) && !player.getMainHandItem().isEmpty() && Vitals.get(player, "vital.numb") == 0 && Vitals.get(player, "left_upper_arm.bruise") > 0,
                "a miss: " + Injuries.of(player));

        // Splint: not pulled straight, the bone sets crooked.
        for (float quality : new float[] {1, 0}) {
            player = hurt(test, Map.of("left_shin.bone", 1f));
            byHand(test, player, Things.SPLINT, "left_shin", quality, 0.5f);
            test.assertTrue(Vitals.get(player, "left_shin.splint") == 1 && (quality == 1) == (Vitals.get(player, "left_shin.crooked") == 0), quality + ": " + Injuries.of(player));
        }

        // Antiseptic: half covered works half.
        for (float quality : new float[] {1, 0.3f}) {
            player = hurt(test, Map.of("chest.infection", 0.25f));
            byHand(test, player, Things.ANTISEPTIC, "chest", quality, 0.5f);
            float germs = Vitals.get(player, "chest.infection");
            test.assertTrue(quality == 1 ? germs == 0 : germs > 0.1f && germs < 0.2f && Vitals.get(player, "chest.iodine") == 0.5f, quality + ": " + Injuries.of(player));
        }

        // Tongs: yanked out, it tears more.
        float[] bleeds = new float[2];
        for (int i = 0; i < 2; i++) {
            player = hurt(test, Map.of());
            Stuck.set(player, List.of(new Stuck(new ItemStack(Items.ARROW), "chest", new Vec3(0, 1.2, 0.2), new Vec3(0, 0, -1), 0.1f, true, false)));
            int start = test.getLevel().getServer().getTickCount();
            test.assertTrue(begin(player, Things.FORCEPS, "chest"), "no pull");
            Actions.step(player, new Actions.Step(player.getId(), "chest", i == 0 ? 1 : 0, 0.5f, false), start + 40);
            Actions.tick(start + 2000);
            bleeds[i] = Vitals.get(player, "chest.bleed");
            test.assertTrue(Stuck.of(player).isEmpty(), "the arrow stayed");
        }
        test.assertTrue(bleeds[1] > 1.5f * bleeds[0], "gently %s, yanked %s".formatted(bleeds[0], bleeds[1]));

        // A tap is still worth what it was.
        player = hurt(test, Map.of(arm + ".bleed", 0.5f, "left_shin.bone", 1f));
        for (var item : List.of(Things.BANDAGE, Things.TOURNIQUET, Things.SPLINT)) {
            Actions.clear();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            test.assertTrue(Actions.ask(player, new Actions.Ask(false, player.getId(), item == Things.SPLINT ? "left_shin" : arm, -1)) && !Actions.waiting(player), "tap " + item);
            Actions.tick(now + 2000);
        }
        test.assertTrue(Vitals.get(player, arm + ".bandage") == 1 && Vitals.get(player, arm + ".tight") == 0 && Vitals.get(player, arm + ".slack") == 0
                && Vitals.get(player, "left_shin.splint") == 1 && Vitals.get(player, "left_shin.crooked") == 0, "a tap changed: " + Injuries.of(player));
        Actions.clear();
        test.succeed();
    }

    /** What a changed client could report: never better than an honest one, and without a running step nothing. */
    @GameTest(template = "empty")
    public static void stepsCannotBeCheated(GameTestHelper test) {
        String arm = "left_forearm";
        var player = hurt(test, Map.of(arm + ".bleed", 0.8f));
        int now = test.getLevel().getServer().getTickCount(), own = player.getId();
        var good = new Actions.Step(own, arm, 1, 0.5f, false);
        test.assertTrue(!Actions.step(player, good, now + 40), "a step without work was taken");
        // A tap waits for no step.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.TOURNIQUET));
        Actions.ask(player, new Actions.Ask(false, own, arm, -1));
        test.assertTrue(!Actions.step(player, new Actions.Step(own, arm, 0, 0.5f, false), now + 40), "a step changed a tap");

        test.assertTrue(begin(player, Things.TOURNIQUET, arm), "no start");
        for (var wrong : List.of(new Actions.Step(own + 1, arm, 1, 0.5f, false), new Actions.Step(own, "right_forearm", 1, 0.5f, false),
                new Actions.Step(own, arm, Float.NaN, 0.5f, false), new Actions.Step(own, arm, 1, Float.NaN, false))) {
            test.assertTrue(!Actions.step(player, wrong, now + 40) && Actions.waiting(player), "taken: " + wrong);
        }
        // Never reported: nothing arrives, and in the end it is broken off with the item kept.
        Actions.tick(now + Actions.MOST / 2);
        test.assertTrue(Actions.waiting(player) && Vitals.get(player, arm + ".tourniquet") == 0, "done without a step");
        Actions.tick(now + Actions.MOST + 5);
        test.assertTrue(!Actions.busy(player) && !player.getMainHandItem().isEmpty(), "never given up");

        // Broken off.
        test.assertTrue(begin(player, Things.TOURNIQUET, arm) && Actions.step(player, new Actions.Step(own, arm, 1, 1, true), now + 40), "no break off");
        test.assertTrue(!Actions.busy(player) && !player.getMainHandItem().isEmpty(), "breaking off used it up");

        // More than the whole is the whole.
        byHand(test, player, Things.BANDAGE, arm, 5, 5);
        test.assertTrue(Vitals.get(player, arm + ".bandage") == 1 && Vitals.get(player, arm + ".tight") == 1, "not clamped: " + Injuries.of(player));

        // At once: no better than a tap, and no sooner done.
        player.setData(Injuries.STATE, new HashMap<>(Map.of(arm + ".cut", 0.8f)));
        test.assertTrue(begin(player, Things.SUTURE_KIT, arm) && Actions.step(player, new Actions.Step(own, arm, 1, 1, false), now + 1), "no start");
        Actions.tick(now + 10);
        test.assertTrue(Actions.busy(player) && Vitals.get(player, arm + ".cut") == 0.8f, "done at once: " + Injuries.of(player));
        Actions.tick(now + 2000);
        double size = Marks.of(player).stream().filter(Marks.Mark::stitched).mapToDouble(Marks.Mark::size).max().orElseThrow();
        test.assertTrue(Math.abs(size - 0.5) < 0.01, "an instant step left a neat scar: " + size);

        // Far from the patient it stops, step or not.
        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 2, 1, 1);
        husk.moveTo(player.position().add(1.5, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.TOURNIQUET));
        test.assertTrue(Actions.ask(player, new Actions.Ask(false, husk.getId(), arm, -1, true)), "refused on another");
        husk.moveTo(player.position().add(8, 0, 0));
        Actions.tick(now + 5);
        test.assertTrue(!Actions.busy(player) && !Actions.step(player, new Actions.Step(husk.getId(), arm, 1, 0.5f, false), now + 40), "still going");

        // Nobody bandages their own back.
        player.setData(Injuries.STATE, new HashMap<>(Map.of("chest.cut", 0.5f)));
        player.setData(Marks.MARKS, List.of(new Marks.Mark("chest", 1, 1, new Vec3(0.5, 0.7, 0), 0.5f, 0.5f, 7)));
        test.assertTrue(!begin(player, Things.BANDAGE, "chest"), "bandaged their own back");
        husk.moveTo(player.position().add(1.5, 0, 0));
        husk.setData(Injuries.STATE, new HashMap<>(Map.of("chest.cut", 0.5f)));
        husk.setData(Marks.MARKS, player.getData(Marks.MARKS));
        test.assertTrue(Actions.ask(player, new Actions.Ask(false, husk.getId(), "chest", -1, true)), "another's back is refused too");
        Actions.clear();
        husk.discard();
        test.succeed();
    }

    /** The body screen's wishes: the chosen place is treated, on yourself and on another. */
    @GameTest(template = "empty")
    public static void aChosenPlaceIsTreated(GameTestHelper test) {
        var player = person(test);
        int now = test.getLevel().getServer().getTickCount();
        player.setData(Injuries.STATE, new HashMap<>(Map.of("left_forearm.bleed", 0.2f, "right_thigh.bleed", 0.8f)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BANDAGE));
        test.assertTrue(Actions.ask(player, new Actions.Ask(false, player.getId(), "left_forearm", -1)), "refused a valid place");
        Actions.tick(now + 1000);
        test.assertTrue(Vitals.get(player, "left_forearm.bandage") == 1 && Vitals.get(player, "right_thigh.bandage") == 0, "not where chosen: " + Injuries.of(player));
        // Without a choice it still goes to the worst place.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BANDAGE));
        test.assertTrue(Actions.ask(player, new Actions.Ask(false, player.getId(), "", -1)), "a tap is refused");
        Actions.tick(now + 1000);
        test.assertTrue(Vitals.get(player, "right_thigh.bandage") == 1, "a tap missed the worst wound: " + Injuries.of(player));

        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 2, 1, 1);
        husk.moveTo(player.position().add(1.5, 0, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.TOURNIQUET));
        test.assertTrue(Actions.ask(player, new Actions.Ask(false, husk.getId(), "right_shin", -1)), "refused on another");
        Actions.tick(now + 1000);
        test.assertTrue(Injuries.of(husk).containsKey("right_shin.tourniquet") && player.getMainHandItem().isEmpty(), "not tied: " + Injuries.of(husk));

        // A tap while looking at a leg that bleeds goes there, not to the worse arm.
        husk.setData(Injuries.STATE, new HashMap<>());
        var shin = husk.position().add(0, 0.3, 0.12);
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, shin);
        String aimed = Hitboxes.aimed(husk, player);
        test.assertTrue(aimed != null && (aimed.endsWith("shin") || aimed.endsWith("thigh")), "looking at the legs aims at " + aimed);
        husk.setData(Injuries.STATE, new HashMap<>(Map.of(aimed + ".bleed", 0.3f, "right_upper_arm.bleed", 0.9f)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BANDAGE));
        test.assertTrue(Actions.ask(player, new Actions.Ask(false, husk.getId(), "", -1)), "a tap on another is refused");
        Actions.tick(now + 1000);
        test.assertTrue(Vitals.get(husk, aimed + ".bandage") == 1 && Vitals.get(husk, "right_upper_arm.bandage") == 0, "not where aimed: " + Injuries.of(husk));

        // Tongs take the arrow that was chosen, not the newest one.
        var arrows = List.of(new Stuck(new ItemStack(Items.ARROW), "chest", new Vec3(0, 1.2, 0.2), new Vec3(0, 0, -1), 0.1f, true, false),
                new Stuck(new ItemStack(Items.ARROW), "left_thigh", new Vec3(0.1, 0.5, 0.2), new Vec3(0, 0, -1), 0.1f, true, false));
        Stuck.set(husk, arrows);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.FORCEPS));
        test.assertTrue(Actions.ask(player, new Actions.Ask(false, husk.getId(), "chest", 0)), "no pull");
        Actions.tick(now + 1000);
        test.assertTrue(Stuck.of(husk).size() == 1 && Stuck.of(husk).getFirst().region().equals("left_thigh"), "the wrong arrow: " + Stuck.of(husk));
        Actions.clear();
        husk.discard();
        test.succeed();
    }

    /** A stitched cut keeps its threads until it has closed; antiseptic leaves a stain that wears off. */
    @GameTest(template = "empty")
    public static void stitchesAndStainsLastAWhile(GameTestHelper test) {
        var player = person(test);
        int now = test.getLevel().getServer().getTickCount();
        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.CUT, 6, "left_forearm", null, null));
        var state = Injuries.copy(Injuries.of(player));
        state.put("right_shin.infection", 0.5f);
        player.setData(Injuries.STATE, state);
        test.assertTrue(Marks.of(player).stream().noneMatch(Marks.Mark::stitched), "stitched by itself: " + Marks.of(player));
        for (var item : List.of(Things.SUTURE_KIT, Things.ANTISEPTIC)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            test.assertTrue(Actions.start(player, player, ((Things.Treatment) item).kind, InteractionHand.MAIN_HAND), "could not start " + item);
            Actions.tick(now + 1000);
        }
        java.util.function.Predicate<Marks.Mark> arm = m -> m.region().equals("left_forearm") && Marks.KINDS.get(m.kind()).equals("cut") && m.stitched();
        test.assertTrue(Marks.of(player).stream().anyMatch(arm), "no threads: " + Marks.of(player));
        test.assertTrue(Vitals.get(player, "right_shin.iodine") == 1, "no stain: " + Injuries.of(player));

        var saved = player.saveWithoutId(new CompoundTag());
        var back = person(test);
        back.load(saved);
        test.assertTrue(Marks.of(back).equals(Marks.of(player)) && Vitals.get(back, "right_shin.iodine") == 1, "lost in the save: " + Marks.of(back));
        // What is sent to others keeps the threads.
        var mark = Marks.of(player).stream().filter(arm).findFirst().orElseThrow();
        var buf = io.netty.buffer.Unpooled.buffer();
        Marks.Mark.PACKED.encode(buf, mark);
        test.assertTrue(Marks.Mark.PACKED.decode(buf).stitched(), "not sent: " + mark);
        // A save from before there were threads, without a version number.
        var old = Marks.Mark.CODEC.listOf().encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, List.of(new Marks.Mark("chest", 1, 1, new Vec3(0.5, 0.5, 1), 0.5f, 0.5f, 7))).getOrThrow();
        var read = Save.numbered(Marks.Mark.CODEC.listOf()).parse(net.minecraft.nbt.NbtOps.INSTANCE, old).getOrThrow();
        test.assertTrue(read.size() == 1 && !read.getFirst().stitched(), "an old save: " + read);

        Vitals.live(List.of(player), 30, 2, Vitals.NOTHING);
        float left = Vitals.get(player, "right_shin.iodine");
        test.assertTrue(left > 0.4f && left < 0.9f, "the stain does not wear off: " + left);
        // Everything heals at once.
        player.setData(Injuries.STATE, new HashMap<>(Map.of("vital.protein", 0f, "right_shin.iodine", 0.1f)));
        Vitals.live(List.of(player), 30, 2, Vitals.NOTHING);
        test.assertTrue(Marks.of(player).stream().noneMatch(Marks.Mark::stitched) && !Injuries.of(player).containsKey("right_shin.iodine"), "still there: " + Marks.of(player) + Injuries.of(player));
        Actions.clear();
        test.succeed();
    }

    /** What a changed client could send: all refused, and nothing is used up or changed. */
    @GameTest(template = "empty")
    public static void wrongWishesDoNothing(GameTestHelper test) {
        var player = person(test);
        var state = new HashMap<>(Map.of("chest.cut", 0.5f, "left_thigh.bleed", 0.5f));
        player.setData(Injuries.STATE, state);
        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 2, 1, 1);
        husk.moveTo(player.position().add(8, 0, 0));
        husk.setData(Injuries.STATE, new HashMap<>(Map.of("left_thigh.bleed", 0.5f)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.TOURNIQUET));
        int own = player.getId();
        var wishes = Map.of("a tourniquet round the chest", new Actions.Ask(false, own, "chest", -1),
                "a region that is none", new Actions.Ask(false, own, "tail", -1),
                "a patient far away", new Actions.Ask(false, husk.getId(), "left_thigh", -1),
                "nobody", new Actions.Ask(false, -5, "left_thigh", -1),
                "an empty hand", new Actions.Ask(true, own, "left_thigh", -1));
        wishes.forEach((what, wish) -> test.assertTrue(!Actions.ask(player, wish) && !Actions.busy(player), what + " was taken"));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.FORCEPS));
        Stuck.set(player, List.of(new Stuck(new ItemStack(Items.ARROW), "chest", new Vec3(0, 1.2, 0.2), new Vec3(0, 0, -1), 0.1f, true, false)));
        for (var wish : List.of(new Actions.Ask(false, own, "chest", 7), new Actions.Ask(false, own, "left_thigh", 0))) {
            test.assertTrue(!Actions.ask(player, wish) && !Actions.busy(player), "a wrong arrow was taken: " + wish);
        }
        test.assertTrue(player.getMainHandItem().is(Things.FORCEPS) && Vitals.get(player, "chest.cut") == 0.5f && Stuck.of(player).size() == 1, "something changed");
        husk.discard();
        test.succeed();
    }

    /** Nothing works at once, breaking off leaves a part of it, and an old bandage comes off before the new one. */
    @GameTest(template = "empty")
    public static void treatmentsTakeTimeAndHalfIsHalf(GameTestHelper test) {
        int now = test.getLevel().getServer().getTickCount();
        for (var item : List.of(Things.PAINKILLER, Things.EPINEPHRINE, Things.BOOSTER, Things.SALINE, Things.BLOOD_BAG)) {
            var kind = ((Things.Treatment) item).kind;
            String vital = switch (kind) {
                case PAINKILLER -> "vital.numb";
                case EPINEPHRINE -> "vital.adrenaline";
                case BOOSTER -> "vital.boost";
                case SALINE -> "vital.saline";
                default -> "vital.transfused";
            };
            float[] got = new float[2];
            for (int i = 0; i < 2; i++) {
                var player = person(test);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                test.assertTrue(Actions.start(player, player, kind, InteractionHand.MAIN_HAND), "could not start " + kind);
                Actions.tick(now + kind.ticks / 10);
                test.assertTrue(Vitals.get(player, vital) == 0 && !player.getMainHandItem().isEmpty(), kind + " works at once");
                Actions.tick(now + kind.ticks / 2);
                // The first one walks away in the middle.
                if (i == 0) player.setPos(player.position().add(2, 0, 0));
                // Nobody works at exactly the same pace.
                Actions.tick(now + kind.ticks * 6 / 5);
                test.assertTrue(!Actions.busy(player) && player.getMainHandItem().isEmpty(), kind + " is not over or not used up");
                got[i] = Vitals.get(player, vital);
            }
            test.assertTrue(got[0] > 0.1f * got[1] && got[0] < 0.9f * got[1], "%s: %s broken off, %s whole".formatted(kind, got[0], got[1]));
        }
        var player = person(test);
        player.setData(Injuries.STATE, new HashMap<>(Map.of("left_forearm.bleed", 0.5f, "left_forearm.cut", 0.4f, "left_forearm.bandage", 0.4f)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BANDAGE));
        Actions.start(player, player, Actions.Kind.BANDAGE, InteractionHand.MAIN_HAND);
        Actions.tick(now + Actions.Kind.UNWRAP.ticks * 6 / 5);
        test.assertTrue(Vitals.get(player, "left_forearm.bandage") == 0 && !player.getMainHandItem().isEmpty(), "the old bandage comes off first: " + Injuries.of(player));
        Actions.tick(now + Actions.Kind.BANDAGE.ticks * 6 / 5);
        test.assertTrue(Vitals.get(player, "left_forearm.bandage") == 1 && player.getMainHandItem().isEmpty(), "the new one is not on: " + Injuries.of(player));
        Actions.clear();
        test.succeed();
    }

    /** The four things that are done at once: each goes where it is needed and only when it is whole. */
    @GameTest(template = "empty")
    public static void theFourThingsOfFirstAid(GameTestHelper test) {
        var player = person(test);
        int now = test.getLevel().getServer().getTickCount();
        player.setData(Injuries.STATE, new HashMap<>(Map.of("left_thigh.bleed", 0.6f, "left_forearm.bone", 1f, "left_forearm.crooked", 0.5f, "right_shin.infection", 0.2f, "chest.cut", 0.6f)));
        for (var item : List.of(Things.TOURNIQUET, Things.SPLINT, Things.ANTISEPTIC, Things.SUTURE_KIT)) {
            var kind = ((Things.Treatment) item).kind;
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            test.assertTrue(Actions.start(player, player, kind, InteractionHand.MAIN_HAND), "could not start " + kind);
            Actions.tick(now + kind.ticks / 2);
            test.assertTrue(!player.getMainHandItem().isEmpty(), kind + " is used up before it is done");
            Actions.tick(now + kind.ticks * 6 / 5);
            test.assertTrue(!Actions.busy(player) && player.getMainHandItem().isEmpty(), kind + " is not over or not used up");
        }
        var after = Injuries.of(player);
        test.assertTrue(after.containsKey("left_thigh.tourniquet") && after.containsKey("left_forearm.splint") && !after.containsKey("left_forearm.crooked")
                && !after.containsKey("right_shin.infection") && after.get("chest.cut") <= 0.1f, "not treated: " + after);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.TOURNIQUET));
        player.setData(Injuries.STATE, new HashMap<>(Map.of("left_thigh.tourniquet", 0.2f)));
        test.assertTrue(Actions.start(player, player, Actions.Kind.TOURNIQUET, InteractionHand.MAIN_HAND), "could not untie");
        Actions.tick(now + Actions.Kind.UNTIE.ticks * 6 / 5);
        test.assertTrue(!Injuries.of(player).containsKey("left_thigh.tourniquet"), "still tied: " + Injuries.of(player));
        Actions.clear();
        player.server.getPlayerList().remove(player);
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void poisonGoesIntoTheBlood(GameTestHelper test) {
        var player = person(test);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 900));
        test.assertTrue(!player.hasEffect(MobEffects.POISON) && Vitals.get(player, "vital.venom") > 0.4f, "venom: " + Injuries.of(player));
        // The same cloud a tick later adds nothing to speak of.
        float once = Vitals.get(player, "vital.venom");
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 900));
        test.assertTrue(Vitals.get(player, "vital.venom") < once + 0.01f, "counted twice");
        Things.ANTIDOTE.finishUsingItem(new ItemStack(Things.ANTIDOTE), test.getLevel(), player);
        test.assertTrue(Vitals.get(player, "vital.venom") < 0.1f, "the antidote does nothing");

        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.BLUNT, 1, "left_shin", null, null));
        player.addEffect(new MobEffectInstance(MobEffects.WITHER, 200));
        test.assertTrue(Vitals.get(player, "left_shin.wither") > 0.2f, "wither: " + Injuries.of(player));
        Vitals.live(List.of(player), 600, 0, Vitals.NOTHING);
        test.assertTrue(Vitals.get(player, "belly.wither") > 0, "it does not spread: " + Injuries.of(player));

        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        cow.addEffect(new MobEffectInstance(MobEffects.POISON, 900));
        test.assertTrue(cow.hasEffect(MobEffects.POISON), "animals keep Minecraft's poison");
        test.succeed();
    }

    /** Bones, iron, fire, slime and rotten flesh each break in their own way. */
    @GameTest(template = "empty")
    public static void everyBodyBreaksInItsOwnWay(GameTestHelper test) {
        var level = test.getLevel();
        var skeleton = test.spawnWithNoFreeWill(EntityType.SKELETON, 1, 1, 1);
        var blunt = new Injuries.Blow(Injuries.Kind.BLUNT, 6, "left_forearm", null, null);
        int blows = 0;
        while (Vitals.get(skeleton, "left_forearm.lost") == 0 && blows++ < 30) Injuries.hit(skeleton, blunt);
        test.assertTrue(blows > 2 && blows < 20 && Injuries.of(skeleton).keySet().stream().noneMatch(k -> k.endsWith(".bleed") || k.endsWith(".bruise")), blows + " blows: " + Injuries.of(skeleton));
        skeleton.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        Injuries.hit(skeleton, new Injuries.Blow(Injuries.Kind.SEVER, 0, "right_forearm", null, null));
        test.assertTrue(skeleton.getMainHandItem().isEmpty(), "holds a bow without a hand");

        var golem = test.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 1, 1, 1);
        Injuries.hit(golem, new Injuries.Blow(Injuries.Kind.BLAST, 40, "chest", null, null));
        Injuries.hit(golem, new Injuries.Blow(Injuries.Kind.SEVER, 0, "left_forearm", null, null));
        float dent = Vitals.get(golem, "chest.bone");
        test.assertTrue(dent > 0 && Vitals.get(golem, "left_forearm.bleed") == 0, "no dent, or iron that bleeds: " + Injuries.of(golem));
        var smith = person(test);
        smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 10));
        while (Bodies.repair(smith, golem, InteractionHand.MAIN_HAND)) blows++;
        test.assertTrue(Injuries.describe(Injuries.of(golem)).isEmpty() && smith.getMainHandItem().getCount() < 9, "not repaired: " + Injuries.of(golem));

        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        double speed = zombie.getAttributeValue(Attributes.MOVEMENT_SPEED);
        wound(zombie, "left_shin.cut");
        Vitals.live(List.of(zombie), 1, 0, Vitals.NOTHING);
        test.assertTrue(zombie.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "the undead feel no pain");
        wound(zombie, "left_shin.bone");
        Vitals.live(List.of(zombie), 1, 0, Vitals.NOTHING);
        test.assertTrue(zombie.getAttributeValue(Attributes.MOVEMENT_SPEED) < speed * 0.6, "walks on a broken leg");

        var slime = test.spawnWithNoFreeWill(EntityType.SLIME, 1, 1, 1);
        slime.setSize(4, true);
        Injuries.hit(slime, new Injuries.Blow(Injuries.Kind.CUT, 6, null, null, null));
        test.assertTrue(slime.getSize() == 2 && level.getEntitiesOfClass(Slime.class, slime.getBoundingBox().inflate(3)).size() == 2, "a sword does not split it: " + slime.getSize());
        // A cut that reaches the core ends a slime (see blade.rs), so the blunt blow goes to one still whole.
        var jelly = test.spawnWithNoFreeWill(EntityType.SLIME, 1, 1, 1);
        jelly.setSize(2, true);
        Injuries.hit(jelly, new Injuries.Blow(Injuries.Kind.BLUNT, 1.5f, null, null, null));
        Vitals.live(List.of(jelly), 1, 0, Vitals.NOTHING);
        test.assertTrue(jelly.getScale() < 1, "it does not shrink: " + Injuries.of(jelly));

        var blaze = test.spawnWithNoFreeWill(EntityType.BLAZE, 1, 1, 1);
        Injuries.hit(blaze, new Injuries.Blow(Injuries.Kind.CUT, 6, "body", null, null));
        test.assertTrue(Injuries.of(blaze).keySet().stream().noneMatch(k -> k.startsWith("body.")), "fire with a wound: " + Injuries.of(blaze));
        for (var one : List.of(skeleton, golem, zombie, slime, jelly, blaze)) one.discard();
        level.getEntitiesOfClass(Slime.class, slime.getBoundingBox().inflate(3)).forEach(Slime::discard);
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void watchesAreWornAndBreak(GameTestHelper test) {
        var player = person(test);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.SMART));
        player.setItemInHand(InteractionHand.MAIN_HAND, Things.SMART.use(test.getLevel(), player, InteractionHand.MAIN_HAND).getObject());
        test.assertTrue(player.getMainHandItem().isEmpty() && Watches.on(player, HumanoidArm.LEFT).is(Things.SMART), "the watch must go on the other wrist");

        if (Watches.ownSlots()) swapWatches(test, player);
        wound(player, "vital.oxygen");
        test.assertTrue(Watches.danger(player).equals("oxygen") && Watches.oxygen(player) < 60, "no warning without air");
        var back = person(test);
        back.load(player.saveWithoutId(new CompoundTag()));
        test.assertTrue(ItemStack.matches(Watches.on(back, HumanoidArm.LEFT), Watches.on(player, HumanoidArm.LEFT)), "a relog lost the watch");

        for (int i = 0; i < 8; i++) Watches.afterHit(back, "left_forearm", 5);
        var watch = Watches.on(back, HumanoidArm.LEFT);
        test.assertTrue(Watches.broken(watch) && !watch.isEmpty() && !Watches.works(watch, Watches.Kind.TIME), "blows on the wrist must break it, not take it away: " + watch);
        Injuries.hit(back, new Injuries.Blow(Injuries.Kind.SEVER, 0, "left_forearm", null, null));
        test.assertTrue(Watches.on(back, HumanoidArm.LEFT).isEmpty(), "worn on an arm that is gone");
        test.assertItemEntityPresent(Things.SMART, new BlockPos(1, 1, 1), 3);
        test.succeed();
    }

    /** The places in the inventory: only watches, and what was there comes back. */
    private static void swapWatches(GameTestHelper test, ServerPlayer player) {
        player.containerMenu.setCarried(new ItemStack(Items.DIRT));
        Watches.swap(player, HumanoidArm.RIGHT);
        test.assertTrue(player.containerMenu.getCarried().is(Items.DIRT) && Watches.on(player, HumanoidArm.RIGHT).isEmpty(), "dirt on the wrist");
        player.containerMenu.setCarried(new ItemStack(Things.WATCH));
        Watches.swap(player, HumanoidArm.LEFT);
        test.assertTrue(player.containerMenu.getCarried().is(Things.SMART) && Watches.on(player, HumanoidArm.LEFT).is(Things.WATCH), "watches did not change places");
        Watches.swap(player, HumanoidArm.LEFT);
        player.containerMenu.setCarried(ItemStack.EMPTY);
    }

    /** Worlds from before the data had a version, and worlds that never had this mod. */
    @GameTest(template = "empty")
    public static void oldWorldsOpenUnchanged(GameTestHelper test) throws Exception {
        // As stage 5 saved it.
        String mark = "{region:\"chest\",part:1,kind:1,spot:[0.5d,0.7d,1.0d],size:0.4f,peak:0.0f,seed:77}";
        String arrow = "{item:{id:\"minecraft:arrow\",count:1},region:\"left_thigh\",point:[0.1d,0.5d,0.1d],way:[0.0d,0.0d,-1.0d],depth:0.1f,whole:1b,returns:1b}";
        var old = TagParser.parseTag("{\"neoforge:attachments\":{\"realhumancraft:injuries\":{\"left_forearm.lost\":1.0f,\"left_thigh.stuck\":1.0f,\"vital.blood\":0.1f},"
                + "\"realhumancraft:marks\":[" + mark + "],\"realhumancraft:stuck\":[" + arrow + "]}}");
        var player = person(test);
        var fresh = player.saveWithoutId(new CompoundTag());
        fresh.merge(old);
        player.load(fresh);
        var state = Injuries.of(player);
        test.assertTrue(state.equals(Map.of("left_forearm.lost", 1f, "left_thigh.stuck", 1f, "vital.blood", 0.1f)), "old wounds: " + state);
        test.assertTrue(Marks.of(player).size() == 1 && Marks.of(player).getFirst().seed() == 77 && Stuck.of(player).size() == 1, "old scars or arrows are gone");
        var now = player.saveWithoutId(new CompoundTag()).getCompound("neoforge:attachments").getCompound("realhumancraft:injuries");
        test.assertTrue(now.getInt("version") == Save.VERSION && now.getCompound("data").size() == 3, "saved without a version: " + now);

        var vanilla = person(test);
        vanilla.setHealth(12);
        vanilla.getFoodData().setFoodLevel(8);
        // Past the mod's own handler, as if it had been there before the mod was.
        vanilla.getActiveEffectsMap().put(MobEffects.POISON, new MobEffectInstance(MobEffects.POISON, 600));
        Vitals.moveIn(vanilla);
        Health.moveIn(vanilla);
        Vitals.live(List.of(vanilla), 0, 0, Vitals.NOTHING);
        test.assertTrue(Math.abs(Vitals.get(vanilla, "vital.hurt") - 0.4f) < 0.02f && vanilla.getHealth() == vanilla.getMaxHealth(), "health points: " + vanilla.getHealth() + Injuries.of(vanilla));
        // A mob saved with half its health, and only once.
        var cow = EntityType.COW.create(test.getLevel());
        cow.setHealth(5);
        Health.moveIn(cow);
        Health.moveIn(cow);
        test.assertTrue(Math.abs(Health.condition(cow) - 0.5f) < 0.02f && cow.getHealth() == cow.getMaxHealth(), "an old cow: " + Health.condition(cow) + Injuries.of(cow));
        test.assertTrue(Math.abs(Vitals.get(vanilla, "vital.carbs") - 0.6f) < 0.01f && Vitals.get(vanilla, "vital.venom") > 0.3f && !vanilla.hasEffect(MobEffects.POISON), "hunger and poison: " + Injuries.of(vanilla));
        // Only once.
        vanilla.getFoodData().setFoodLevel(0);
        Vitals.moveIn(vanilla);
        test.assertTrue(Vitals.get(vanilla, "vital.carbs") < 0.7f, "moved in twice");
        test.succeed();
    }

    /** A creature saved without a format number is brought up to date once, and never again. */
    @GameTest(template = "empty")
    public static void oldDataMovesOnce(GameTestHelper test) {
        floor(test, 0);
        // As saved before there was a number: half its health, no data of the mod's own on the creature.
        var saved = EntityType.COW.create(test.getLevel());
        saved.setHealth(5);
        var nbt = saved.saveWithoutId(new CompoundTag());
        var cow = EntityType.COW.create(test.getLevel());
        cow.load(nbt);
        Save.migrate(cow);
        test.assertTrue(Math.abs(Health.condition(cow) - 0.5f) < 0.02f && cow.getHealth() == cow.getMaxHealth(), "an old cow: " + Health.condition(cow));
        var again = EntityType.COW.create(test.getLevel());
        again.load(cow.saveWithoutId(new CompoundTag()));
        again.setHealth(2);
        Save.migrate(again);
        test.assertTrue(again.getHealth() == 2 && Math.abs(Health.condition(again) - 0.5f) < 0.02f, "moved twice: " + Health.condition(again));
        test.succeed();
    }

    /** What can't be read, or comes from a newer version, survives being loaded and saved. */
    @GameTest(template = "empty")
    public static void unreadableDataIsKept(GameTestHelper test) throws Exception {
        for (String saved : new String[] {"{version:2,data:{\"chest.cut\":0.5f,\"chest.odd\":\"text\"}}", "{version:9,extra:1,data:{\"chest.cut\":0.5f}}"}) {
            var nbt = EntityType.COW.create(test.getLevel()).saveWithoutId(new CompoundTag());
            nbt.put("neoforge:attachments", net.minecraft.nbt.TagParser.parseTag("{\"realhumancraft:injuries\":" + saved + "}"));
            var cow = EntityType.COW.create(test.getLevel());
            cow.load(nbt);
            test.assertTrue(Vitals.get(cow, "chest.cut") == 0.5f, "the good key is gone: " + Injuries.of(cow));
            var written = cow.saveWithoutId(new CompoundTag()).getCompound("NeoForgeData").getCompound("realhumancraft:kept").getCompound("injuries");
            test.assertTrue(written.equals(net.minecraft.nbt.TagParser.parseTag(saved)), "not kept as it was: " + written);
        }
        test.succeed();
    }

    /** The backup holds what the mod stores and the players, only the last few stay, and without one nothing moves. */
    @GameTest(template = "empty")
    public static void worldsAreBackedUp(GameTestHelper test) throws Exception {
        var world = java.nio.file.Files.createTempDirectory(net.neoforged.fml.loading.FMLPaths.GAMEDIR.get(), "backup-test");
        try {
            for (String file : new String[] {"level.dat", "playerdata/a.dat", "DIM-1/entities/r.0.0.mca", "region/r.0.0.mca"}) {
                java.nio.file.Files.createDirectories(world.resolve(file).getParent());
                java.nio.file.Files.writeString(world.resolve(file), file);
            }
            var marker = world.resolve("data/realhumancraft_format.txt");
            var backups = world.resolve("realhumancraft-backups");
            for (int i = 0; i < 4; i++, Thread.sleep(5)) {
                java.nio.file.Files.deleteIfExists(marker);
                Save.open(world);
            }
            Save.open(world);
            test.assertTrue(!Save.held && java.nio.file.Files.readString(marker).equals("" + Save.VERSION), "not marked");
            var made = backups.toFile().listFiles();
            test.assertTrue(made.length == 3, made.length + " backups");
            try (var zip = new java.util.zip.ZipFile(made[0])) {
                var names = zip.stream().map(java.util.zip.ZipEntry::getName).sorted().toList();
                test.assertTrue(names.equals(List.of("DIM-1/entities/r.0.0.mca", "level.dat", "playerdata/a.dat")), "in the backup: " + names);
            }
            java.nio.file.Files.delete(marker);
            for (var file : made) file.delete();
            java.nio.file.Files.delete(backups);
            java.nio.file.Files.writeString(backups, "in the way");
            Save.open(world);
            var cow = EntityType.COW.create(test.getLevel());
            cow.setHealth(5);
            Save.migrate(cow);
            Health.fill(cow);
            test.assertTrue(Save.held && !java.nio.file.Files.exists(marker) && cow.getHealth() == 5, "changed without a backup: " + cow.getHealth());
        } finally {
            Save.held = false;
            try (var all = java.nio.file.Files.walk(world)) {
                all.sorted(java.util.Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
            }
        }
        test.succeed();
    }

    /** Neither the log nor a crash report says who plays or where, and counting costs next to nothing. */
    @GameTest(template = "empty")
    public static void performanceLogIsPrivateAndCheap(GameTestHelper test) {
        var home = System.getProperty("user.home");
        var told = PerfLog.clean("ServerPlayer['Someone'/5, l='world', x=1.00, y=2.00] read " + home + "/notes");
        test.assertTrue(!told.contains("Someone") && !told.contains("x=1") && !told.contains(home), told);
        long start = System.nanoTime();
        for (int i = 0; i < 1000; i++) {
            Cost.WEIGHT.since(System.nanoTime());
            PerfLog.serverTick(0, 0);
        }
        double micros = (System.nanoTime() - start) / 1e6;
        RealHumanCraft.LOG.info("Counting for the performance log takes {} us a tick", micros);
        test.assertTrue(micros < 50, micros + " us a tick");
        test.succeed();
    }

    /** The commands for what the mod costs: a recording ends by itself, and the log can be copied. */
    // Its recording takes a second by the clock, and test ticks can pass far faster than twenty of them a second.
    @GameTest(template = "empty", timeoutTicks = 6000)
    public static void costsCanBeRecordedAndExported(GameTestHelper test) {
        floor(test, 0);
        var said = new java.util.concurrent.atomic.AtomicReference<List<Component>>();
        // Another test may be watching already; then this waits its turn.
        var started = new boolean[1];
        var commands = test.getLevel().getServer().getCommands();
        var source = test.getLevel().getServer().createCommandSourceStack().withSuppressedOutput();
        commands.performPrefixedCommand(source, "bodysim devices");
        PerfLog.note("a line to copy");
        var copy = PerfLog.export();
        test.assertTrue(copy != null && java.nio.file.Files.exists(net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve(copy)), "no copy: " + copy);
        test.succeedWhen(() -> {
            if (!started[0]) started[0] = PerfLog.record(1, said::set);
            test.assertTrue(said.get() != null && said.get().size() > 2, "no summary yet");
        });
    }

    /** Generous limits, and the best of several rounds, so that only a change that makes things far slower fails. */
    @GameTest(template = "empty", batch = "speed")
    public static void crowdsStayWithinBudget(GameTestHelper test) {
        floor(test, 0);
        List<LivingEntity> herd = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            var cow = EntityType.COW.create(test.getLevel());
            cow.moveTo(test.absoluteVec(new Vec3(1, 1, 1)));
            herd.add(cow);
        }
        double blows = Double.MAX_VALUE, rounds = Double.MAX_VALUE;
        for (int round = 0; round < 5; round++) {
            long start = System.nanoTime();
            for (var cow : herd) Injuries.hit(cow, new Injuries.Blow(Injuries.Kind.CUT, 1, "chest", null, null));
            blows = Math.min(blows, (System.nanoTime() - start) / 1e6);
            start = System.nanoTime();
            Vitals.live(herd, 1, 0, Vitals.NOTHING);
            rounds = Math.min(rounds, (System.nanoTime() - start) / 1e6);
        }
        RealHumanCraft.LOG.info("200 blows take {} ms, a round of 200 wounded bodies {} ms", blows, rounds);
        test.assertTrue(blows < 100 && rounds < 60, "too slow: 200 blows " + blows + " ms, a round of 200 bodies " + rounds + " ms");
        test.succeed();
    }

    private ServerTests() {}

    /** One player watches a wounded cow for five seconds: the first look costs something, the rest only its changes. */
    @GameTest(template = "empty", timeoutTicks = 160)
    public static void onlyChangesAreSent(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        player.moveTo(test.absoluteVec(new Vec3(1, 1, 1)));
        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 2);
        var bytes = new long[2];
        test.runAfterDelay(20, () -> {
            bytes[0] = Net.Traffic.BODIES.sent.sum();
            Injuries.hit(cow, new Injuries.Blow(Injuries.Kind.CUT, 3, "chest", null, null));
        });
        // A made-up player never confirms the chunks, so the game would not show them the cow.
        test.runAfterDelay(22, () -> Net.onSeen(player, cow));
        test.runAfterDelay(25, () -> {
            bytes[1] = Net.Traffic.BODIES.sent.sum();
            test.assertTrue(bytes[1] > bytes[0], "nothing was sent about the wound");
        });
        test.runAfterDelay(125, () -> {
            int full = 0;
            for (String key : Injuries.of(cow).keySet()) full += key.length() + 5;
            long later = Net.Traffic.BODIES.sent.sum() - bytes[1];
            RealHumanCraft.LOG.info("Network: {} bytes for a new wound, {} in the next 5 seconds; sending everything took {}", bytes[1] - bytes[0], later, full * 10);
            test.assertTrue(later < full * 10 / 2, "changes cost " + later + " bytes, everything " + full * 10);
            test.assertTrue(Save.size(cow) > 0 && Save.size(cow) < 2048, "a cow's wounds should fit in 2 KB");
            test.getLevel().getServer().getPlayerList().remove(player);
            test.succeed();
        });
    }

    /** What travels must come out the same: numbers, places on the skin, and what healed. */
    @GameTest(template = "empty")
    public static void packedDataSurvives(GameTestHelper test) {
        var names = List.of("chest.cut", "vital.pulse", "chest.bone");
        var buf = io.netty.buffer.Unpooled.buffer();
        for (int i = 0; i < 3; i++) {
            buf.writeByte(i);
            buf.writeShort(Float.floatToFloat16(new float[] {0.4f, 71.3f, 0}[i]));
        }
        byte[] data = new byte[buf.readableBytes()];
        buf.readBytes(data);
        var after = Net.apply(Map.of("chest.bone", 0.5f, "belly.cut", 0.1f), data, names);
        test.assertTrue(after.size() == 3 && Math.abs(after.get("chest.cut") - 0.4f) < 0.001f && Math.abs(after.get("vital.pulse") - 71.3f) < 0.05f && after.containsKey("belly.cut"), "got " + after);
        for (String region : List.of("left_shin", "tentacle_7")) {
            var mark = new Marks.Mark(region, 5, 4, new Vec3(0.2, 0.9, 1), 0.33f, 0.71f, 987654);
            Marks.Mark.PACKED.encode(buf, mark);
            var back = Marks.Mark.PACKED.decode(buf);
            test.assertTrue(back.region().equals(region) && back.part() == 5 && back.kind() == 4 && back.seed() == 987654
                    && back.spot().distanceTo(mark.spot()) < 0.01 && Math.abs(back.peak() - 0.71f) < 0.01f, "got " + back);
        }
        test.succeed();
    }

    /** The compiled anatomy from the disk must be the one in the JSON file, and errors must not stick. */
    @GameTest(template = "empty")
    public static void cachedAnatomyIsTheSame(GameTestHelper test) {
        var manager = test.getLevel().getServer().getResourceManager();
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener.scanDirectory(manager, "anatomy", new com.google.gson.Gson(), files);
        test.assertTrue(files.keySet().equals(Anatomy.FILES.names()), "the cache holds other files");
        for (var e : files.entrySet()) {
            var fresh = Anatomy.parse(e.getValue().getAsJsonObject(), files::get);
            var cached = Anatomy.FILES.read(Anatomy.FILES.page(e.getKey()));
            test.assertTrue(fresh.regions().equals(cached.regions()) && fresh.parts().equals(cached.parts()) && fresh.keys().equals(cached.keys())
                    && fresh.body() == cached.body() && fresh.blood() == cached.blood() && java.util.Arrays.equals(fresh.shape(), cached.shape())
                    && java.util.Arrays.equals(fresh.roles(), cached.roles()) && java.util.Arrays.equals(fresh.inner(), cached.inner())
                    && java.util.Arrays.equals(fresh.loads(), cached.loads()), e.getKey() + " differs in the cache");
        }
        test.succeed();
    }

    /** With too many wounded creatures, those hurt longest ago become well. Alone, because it heals everyone. */
    @GameTest(template = "empty", batch = "alone")
    public static void woundsNeverFillTheMemory(GameTestHelper test) {
        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        Injuries.hit(cow, new Injuries.Blow(Injuries.Kind.CUT, 3, "chest", null, null));
        long size = Vitals.memory();
        test.assertTrue(size > 200 && size < 100_000, "wounds take " + size + " bytes");
        Vitals.makeRoom(size);
        test.assertTrue(cow.hasData(Injuries.STATE), "healed although there was room");
        Vitals.makeRoom(0);
        test.assertTrue(!cow.hasData(Injuries.STATE) && Vitals.memory() == 0, "still there");
        test.succeed();
    }

    /** Twenty players and a hundred creatures, all of them wounded, may cost 8 ms of a tick. */
    @GameTest(template = "empty", batch = "alone2", timeoutTicks = 200)
    public static void aCrowdStaysFast(GameTestHelper test) {
        var kinds = List.of(EntityType.ZOMBIE, EntityType.COW, EntityType.SKELETON, EntityType.VILLAGER, EntityType.SPIDER);
        List<LivingEntity> all = new ArrayList<>();
        for (int i = 0; i < 100; i++) all.add(test.spawnWithNoFreeWill(kinds.get(i % kinds.size()), 1, 1, 1));
        for (int i = 0; i < 20; i++) {
            var player = test.makeMockServerPlayerInLevel();
            // A dying creature may fall on them, and the mark of that would crash the server.
            player.setInvulnerable(true);
            all.add(player);
        }
        for (var body : all) {
            // Not by a blow: made-up players take no pictures of wounds.
            body.setData(Injuries.STATE, new HashMap<>(Map.of("chest.cut", 0.5f, "chest.bleed", 0.1f, "left_forearm.cut", 0.4f, "left_forearm.bruise", 0.6f, "right_thigh.bone", 0.5f)));
            Vitals.watch(body);
        }
        long[] before = new long[Cost.values().length];
        test.runAfterDelay(60, () -> { for (var c : Cost.values()) before[c.ordinal()] = c.spent; });
        test.runAfterDelay(120, () -> {
            RealHumanCraft.LOG.info("{} bodies lie there, Rust needs {} us for them", Fallen.ALL.size(), (int) Fallen.rust);
            RealHumanCraft.LOG.info("Costs in us: {}", java.util.Arrays.stream(Cost.values()).filter(c -> c.spent > 600_000).map(c -> c + " " + (c.spent - before[c.ordinal()]) / 60_000).toList());
            RealHumanCraft.LOG.info("20 players and 100 creatures cost {} us per tick, their bodies {} us of a round", (int) RealHumanCraft.tickMicros, (int) Vitals.micros);
            // Cleared before the verdict: made-up players left lying would crash the server with their next mark.
            double cost = RealHumanCraft.tickMicros;
            for (var body : all) {
                if (body instanceof ServerPlayer player) player.server.getPlayerList().remove(player);
                else body.discard();
            }
            test.assertTrue(cost < 8000, "the mod takes " + cost + " us per tick");
            test.succeed();
        });
    }

    /** A corpse stays, falls to the floor, takes its entity along and comes to rest. */
    @GameTest(template = "empty", batch = "falls", timeoutTicks = 200)
    public static void corpsesFallAndStay(GameTestHelper test) {
        var level = test.getLevel();
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        zombie.setPos(zombie.position().add(0, 0.9, 0));
        double floor = cow.getY();
        for (var body : List.of(zombie, cow)) body.hurt(level.damageSources().generic(), 1000);
        test.runAfterDelay(150, () -> {
            for (var body : List.of(zombie, cow)) {
                var fallen = Fallen.of(body);
                test.assertTrue(!body.isRemoved() && fallen != null && fallen.asleep, body + " is gone or never rests");
                // It may have rolled off the platform of the test, which is one block high.
                test.assertTrue(body.getY() - floor < 0.9 && body.getY() - floor > -1.1, body.getType() + " lies " + (body.getY() - floor) + " above the floor, " + test.relativeVec(body.position()));
            }
            test.assertTrue(Injuries.of(zombie).values().stream().anyMatch(v -> v > 0), "a fall and not a scratch");
            RealHumanCraft.LOG.info("Two corpses cost {} us per tick; the zombie: {}", (int) Fallen.micros, Injuries.of(zombie));
            for (int i = 0; i < 13; i++) Rot.tick(zombie, 1);
            test.assertTrue(Vitals.get(zombie, Rot.ROT) == 1, "not rotten: " + Vitals.get(zombie, Rot.ROT));
            Rot.bones(zombie);
            test.assertTrue(!level.getEntitiesOfClass(ItemEntity.class, zombie.getBoundingBox().inflate(2), e -> e.getItem().is(Items.BONE)).isEmpty(), "no bones are left");
            for (var body : List.of(zombie, cow)) body.discard();
            test.succeed();
        });
    }

    /** Someone who is knocked over lies there, can't act, and gets up again by themselves. */
    @GameTest(template = "empty", batch = "falls", timeoutTicks = 260)
    public static void whoeverIsKnockedOverGetsUpAgain(GameTestHelper test) {
        var villager = test.spawn(EntityType.VILLAGER, 1, 1, 1);
        var push = DeathPayload.quiet(villager, DeathPayload.Manner.LIMP).pushed(new Vec3(0, 0.1, 0.15), DeathPayload.NONE, villager.position(), Vec3.ZERO, 0)
                .acting(DeathPayload.Manner.LIMP, Orders.Act.GUARD, "", 0.8f, 2);
        test.assertTrue(Fallen.tumble(villager, push) && Vitals.limp(villager) && !Fallen.tumble(villager, push), "could not be knocked over once");
        test.runAfterDelay(10, () -> test.assertTrue(Vitals.limp(villager) && Fallen.of(villager).id >= 0, "up at once"));
        test.succeedWhen(() -> {
            test.assertTrue(!Vitals.limp(villager) && Fallen.of(villager) == null && villager.isAlive(), "still lies there");
            villager.discard();
        });
    }

    /** A body follows the one who drags it, goes up on the shoulder, flies when it is thrown, and a cow is too heavy. */
    @GameTest(template = "empty", batch = "falls", timeoutTicks = 300)
    public static void bodiesCanBeDraggedCarriedAndThrown(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        // The body may land on them, and the mark of that would crash the server.
        player.setInvulnerable(true);
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        Vec3 start = zombie.position();
        double[] top = new double[2];
        player.moveTo(start.x, start.y, start.z - 0.9, 0, 30);
        zombie.hurt(test.getLevel().damageSources().generic(), 1000);
        test.runAfterDelay(60, () -> {
            Carry.ask(player, false);
            test.assertTrue(Carry.by(player) != null && Carry.by(player).body() == zombie && Carry.by(player).mode() == Carry.Mode.DRAG, "nothing in the hands");
            test.assertTrue(Vitals.useless(player, InteractionHand.MAIN_HAND), "the hands are free");
        });
        for (int i = 1; i <= 10; i++) test.runAfterDelay(60 + i * 2, () -> player.setPos(player.position().add(0, 0, -0.1)));
        test.runAfterDelay(110, () -> {
            test.assertTrue(zombie.distanceTo(player) < 1.4 && zombie.getZ() < start.z - 0.6, "left behind: " + zombie.position().subtract(start));
            // Away from the wall of the test.
            player.setPos(start.add(0, 0, -0.5));
            Carry.ask(player, false);
            test.assertTrue(Carry.by(player).mode() == Carry.Mode.SHOULDER, "not on the shoulder");
        });
        test.runAfterDelay(150, () -> {
            top[0] = zombie.getY() - player.getY();
            // How it hangs differs a little each time: 0.69 was seen. Dragged it lies far lower.
            test.assertTrue(top[0] > 0.6, "hangs " + top[0] + " above the floor");
            Carry.ask(player, true);
        });
        test.runAfterDelay(158, () -> test.assertTrue(Carry.of(zombie) == null, "still in the hands"));
        // It may roll back from where it lands.
        double[] far = {0};
        for (int i = 158; i < 200; i++) test.runAfterDelay(i, () -> far[0] = Math.max(far[0], zombie.position().subtract(player.position()).horizontalDistance()));
        test.runAfterDelay(200, () -> {
            test.assertTrue(far[0] > 1.2 && zombie.getY() < player.getY() + 0.6, "thrown only " + far[0]);
            zombie.discard();
            player.server.getPlayerList().remove(player);
            test.succeed();
        });
    }

    /** Minecraft's box reaches past a body lying by a wall, and past one that gets up against it. */
    @GameTest(template = "empty", batch = "falls", timeoutTicks = 300)
    public static void aBodyByAWallDoesNotChoke(GameTestHelper test) {
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        test.assertTrue(Fallen.tumble(villager, DeathPayload.quiet(villager, DeathPayload.Manner.LIMP)), "does not fall");
        test.runAfterDelay(5, () -> {
            villager.hurt(test.getLevel().damageSources().inWall(), 1);
            test.assertTrue(Vitals.get(villager, "vital.oxygen") == 0, "chokes on air");
            // Against a wall, its box in the stone and its head out of it.
            var lay = villager.position();
            var wall = BlockPos.containing(villager.getEyePosition()).east();
            var was = test.getLevel().getBlockState(wall);
            test.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            villager.setPos(wall.getX() - 0.02, villager.getY(), villager.getZ());
            boolean touches = villager.isInWall(), chokes = Injuries.smothered(villager);
            villager.setPos(wall.getX() + 0.5, villager.getY(), villager.getZ());
            boolean buried = Injuries.smothered(villager);
            test.getLevel().setBlockAndUpdate(wall, was);
            villager.setPos(lay);
            test.assertTrue(touches && !chokes && buried, "by a wall: touches " + touches + ", chokes " + chokes + "; inside it: " + buried);
        });
        test.succeedWhen(() -> {
            test.assertTrue(!Vitals.limp(villager), "still down");
            // Up, but half inside a wall.
            var side = villager.blockPosition().east();
            test.getLevel().setBlockAndUpdate(side, Blocks.STONE.defaultBlockState());
            test.getLevel().setBlockAndUpdate(side.above(), Blocks.STONE.defaultBlockState());
            villager.setPos(side.getX() - 0.1, villager.getY(), villager.getZ());
            Fallen.stepOut(villager);
            test.assertTrue(test.getLevel().noCollision(villager), "left inside the wall at " + villager.position());
            test.getLevel().removeBlock(side, false);
            test.getLevel().removeBlock(side.above(), false);
        });
    }

    /** Sand buries people until someone digs them out; a golem's blow and a crash throw them; a corpse can be kicked. */
    @GameTest(template = "empty", batch = "falls", timeoutTicks = 300)
    public static void whatTakesPeopleOffTheirFeet(GameTestHelper test) {
        var level = test.getLevel();
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        var above = test.absolutePos(new BlockPos(1, 3, 1));
        level.setBlockAndUpdate(above, Blocks.SAND.defaultBlockState());
        FallingBlockEntity.fall(level, above, Blocks.SAND.defaultBlockState()).setDeltaMovement(0, -0.6, 0);
        float[] choked = {0};
        test.runAfterDelay(60, () -> {
            choked[0] = Vitals.get(villager, "vital.oxygen");
            test.assertTrue(Vitals.limp(villager) && Injuries.of(villager).keySet().stream().anyMatch(k -> k.contains(".bruise") || k.contains(".bone") || k.contains(".muscle")), "sand does nothing: " + Injuries.of(villager));
            test.assertTrue(Vitals.get(villager, "vital.oxygen") > 0.05f, "breathes freely under sand: " + Injuries.of(villager));
            for (var pos : BlockPos.betweenClosed(above.offset(-2, -3, -2), above.offset(2, 1, 2))) if (level.getBlockState(pos).is(Blocks.SAND)) level.removeBlock(pos, false);
        });
        test.runAfterDelay(200, () -> {
            // The sand can crack the head, and then they stay knocked out for up to 40 seconds, dug out or not.
            boolean stunned = Vitals.get(villager, "vital.concussion") > 0.2f;
            test.assertTrue((stunned || !Vitals.limp(villager)) && villager.isAlive() && Vitals.get(villager, "vital.oxygen") <= choked[0],
                    "still held down: " + Journal.causeOf(villager).getString() + ", limp " + Vitals.limp(villager) + ", out " + Vitals.get(villager, "vital.out") + ", concussion " + Vitals.get(villager, "vital.concussion") + ", alive " + villager.isAlive()
                            + ", oxygen " + Vitals.get(villager, "vital.oxygen") + " of " + choked[0] + " when dug out, " + Injuries.of(villager));
            // The golem meets someone whole and on their feet.
            villager.setData(Injuries.STATE, new java.util.HashMap<>());
            var golem = test.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 1, 1, 1);
            villager.setHealth(20);
            villager.hurt(level.damageSources().mobAttack(golem), 6);
            golem.discard();
            test.assertTrue(Vitals.limp(villager), "a golem's fist does not throw anyone");
            villager.kill();
        });
        test.runAfterDelay(230, () -> {
            var player = test.makeMockServerPlayerInLevel();
            player.moveTo(villager.position().add(0, 0, -1), 0, 45);
            var f = Fallen.of(villager);
            var was = java.util.stream.IntStream.range(0, 10).mapToObj(f::at).toList();
            test.assertTrue(Fallen.struck(player, villager), "nothing to kick");
            player.server.getPlayerList().remove(player);
            test.runAfterDelay(8, () -> {
                double most = java.util.stream.IntStream.range(0, 10).mapToDouble(i -> f.at(i).distanceTo(was.get(i))).max().orElse(0);
                test.assertTrue(most > 0.1, "kicked only " + most);
                villager.discard();
                test.succeed();
            });
        });
    }

    /** Whoever lost arms or legs gets about, works and fights with the rest. */
    @GameTest(template = "empty")
    public static void everyoneUsesWhatIsLeft(GameTestHelper test) {
        var player = person(test);
        var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        double usual = speed.getValue();
        for (String part : List.of("right_forearm", "left_shin")) Injuries.hit(player, new Injuries.Blow(Injuries.Kind.SEVER, 0, part, null, null));
        Vitals.stabilise(player);
        Vitals.live(List.of(player), 0.5f, 0, Vitals.NOTHING);
        test.assertTrue(speed.getValue() < 0.5 * usual && player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) < 0.6, "hops too fast or hits too hard: " + Gait.of(player));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.CRUTCH));
        test.assertTrue(Gait.of(player).way() == Gait.Way.CRUTCH && Gait.of(player).speed() > 0.5, "the crutch is no use: " + Gait.of(player));
        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.SEVER, 0, "left_forearm", null, null));
        test.assertTrue(player.getMainHandItem().isEmpty() && Gait.of(player).way() == Gait.Way.HOP, "holds a crutch without hands");

        var zombie = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        float tall = zombie.getBbHeight();
        // Minecraft asks for its size only after its first tick.
        test.runAfterDelay(2, () -> {
            for (String part : List.of("right_forearm", "left_forearm", "left_shin")) Injuries.hit(zombie, new Injuries.Blow(Injuries.Kind.SEVER, 0, part, null, null));
            Vitals.live(List.of(zombie), 0.5f, 0, Vitals.NOTHING);
            test.assertTrue(Vitals.crawls(zombie) && zombie.getBbHeight() < 0.5f * tall, "stands on one leg: " + Gait.of(zombie));
            var victim = test.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 1, 1);
            test.assertTrue(!victim.hurt(zombie.damageSources().mobAttack(zombie), 3) && Injuries.of(victim).isEmpty(), "hits without arms");
            test.succeed();
        });
    }

    /** The dead keep their things while someone may still bring them back, and lose none of them either way. */
    @GameTest(template = "empty")
    public static void theDeadCanComeBack(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        player.moveTo(test.absoluteVec(new Vec3(1.5, 1, 1.5)));
        player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        Runnable dies = () -> {
            player.setHealth(0);
            player.die(player.damageSources().source(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, Injuries.id("bled_out"))));
        };
        Supplier<Integer> dropped = () -> test.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4), i -> i.getItem().is(Items.DIAMOND)).stream().mapToInt(i -> i.getItem().getCount()).sum();
        try {
            wound(player, "artery_thigh_left");
            wound(player, "left_thigh.muscle");
            dies.run();
            test.assertTrue(Journal.causeOf(player).getString().contains("artery_thigh_left") || Journal.causeOf(player).toString().contains("artery_thigh_left"), "died of something else: " + Journal.causeOf(player));
            test.assertTrue(Ghost.seconds(player) > 0 && Ghost.hopeless(player) == null, "no hope for them: " + Ghost.hopeless(player));
            test.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 3 && dropped.get() == 0, "things fell before it was over");
            test.assertTrue(Ghost.revive(player) && player.isAlive() && Vitals.out(player) && !Vitals.bleeding(player), "did not come back");
            test.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 3 && Vitals.get(player, "left_thigh.muscle") > 0, "came back without things or without wounds");
            test.assertTrue(!Ghost.revive(player), "brought back twice");
            dies.run();
            Ghost.onRespawn(player);
            test.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 0 && dropped.get() == 3, "dropped %d of 3".formatted(dropped.get()));
            wound(player, "brain");
            player.getInventory().add(new ItemStack(Items.DIAMOND, 2));
            dies.run();
            test.assertTrue(Ghost.seconds(player) == 0 && dropped.get() == 5, "someone without a brain waits");
            test.succeed();
        } finally {
            player.server.getPlayerList().remove(player);
        }
    }

    /** Practice steadies a medic's hand, an auto-injector gives adrenaline at once, and a dead man's arm sewn on feels nothing and rots. */
    @GameTest(template = "empty")
    public static void medicsLearnAndTheNewRemediesWork(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        try {
            Stings.injected(player);
            test.assertTrue(Vitals.get(player, "vital.adrenaline") > 0.5f, "no adrenaline from the auto-injector");
            var state = Injuries.copy(Injuries.of(player));
            state.put("left_forearm.undead", 1f);
            state.put("left_forearm.graft", 0.5f);
            player.setData(Injuries.STATE, state);
            test.assertTrue(!Vitals.injured(player) || Vitals.get(player, "left_forearm.undead") == 1, "a zombie's arm counts as a wound");
            test.succeed();
        } finally {
            player.server.getPlayerList().remove(player);
        }
    }

    /** Blood for the serum comes from a zombie held still; the serum in one who rose from a player works only if they are held, and lays the body to rest when nobody comes back to it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRisenPlayerIsCuredWithSerumFromZombieBlood(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        player.moveTo(test.absoluteVec(new Vec3(0.5, 1, 0.5)));
        var z = test.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new net.minecraft.core.BlockPos(1, 1, 1));
        z.setNoAi(true);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
        test.assertTrue(!Undead.sample(player, z, net.minecraft.world.InteractionHand.MAIN_HAND), "blood from a zombie that walks free");
        z.setData(Grapple.BOUND, new Grapple.Bound(0, "", net.minecraft.world.item.ItemStack.EMPTY));
        test.assertTrue(Undead.sample(player, z, net.minecraft.world.InteractionHand.MAIN_HAND) && player.getInventory().contains(new net.minecraft.world.item.ItemStack(Things.ZOMBIE_SAMPLE)), "no sample");
        test.assertValueEqual(Undead.cure(player, z), "realhumancraft.cure.not_risen", "cures one who never was a player");
        z.setData(Undead.RISEN, java.util.UUID.randomUUID().toString());
        z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
        z.removeData(Grapple.BOUND);
        test.assertValueEqual(Undead.cure(player, z), "realhumancraft.cure.hold_still", "a needle into one who walks free");
        z.setData(Grapple.BOUND, new Grapple.Bound(0, "", net.minecraft.world.item.ItemStack.EMPTY));
        test.assertValueEqual(Undead.cure(player, z), "realhumancraft.cure.started", "the serum does not go in");
        test.succeedWhen(() -> {
            test.assertTrue(!z.isAlive(), "still a zombie");
            test.assertTrue(!test.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, z.getBoundingBox().inflate(3), i -> i.getItem().is(net.minecraft.world.item.Items.IRON_CHESTPLATE)).isEmpty(), "the gear stayed on it");
            player.server.getPlayerList().remove(player);
        });
    }

    /** A village's house, put up block by block as Rust orders it: it stands, with a door, a roof and a bed that is a home. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aVillageHouseGoesUpBlockByBlock(GameTestHelper test) {
        var level = test.getLevel();
        var corner = test.absolutePos(new net.minecraft.core.BlockPos(0, 30, 0));
        var bell = net.minecraft.core.GlobalPos.of(level.dimension(), corner);
        var project = Builders.house(level, bell, corner, 5, 5, 3);
        test.assertTrue(project != null && project.pieces.size() > 100, "no house planned");
        try {
            // Someone standing where a wall goes keeps it from being put there.
            var wall = project.pieces.stream().filter(p -> p.kind() < 4).findFirst().orElseThrow();
            var standing = test.spawnWithNoFreeWill(EntityType.VILLAGER, 0, 0, 0);
            standing.moveTo(wall.at().getX() + 0.5, wall.at().getY(), wall.at().getZ() + 0.5);
            test.assertTrue(Builders.blocked(level, wall), "a wall would go into a villager");
            standing.discard();
            test.assertTrue(!Builders.blocked(level, wall), "nobody is there any more");
            for (var piece : project.pieces) Builders.set(level, project, piece);
            test.assertTrue(level.getBlockState(corner.offset(2, 0, 0)).getBlock() instanceof net.minecraft.world.level.block.DoorBlock, "no door");
            test.assertTrue(level.getBlockState(corner.offset(1, 0, 3)).getBlock() instanceof net.minecraft.world.level.block.BedBlock, "no bed");
            test.assertTrue(level.getBlockState(corner.offset(0, 2, 0)).is(net.minecraft.tags.BlockTags.LOGS), "no corner post");
            test.assertTrue(level.getBlockState(corner.offset(2, 3, 2)).getBlock() instanceof net.minecraft.world.level.block.SlabBlock, "no roof");
            test.assertTrue(level.getBlockState(corner.offset(2, 1, 4)).isAir(), "no window at the back");
            test.assertTrue(level.getPoiManager().getCountInRange(p -> p.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.HOME), corner, 8, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY) == 1, "the bed is no home");
            test.succeed();
        } finally {
            for (var at : net.minecraft.core.BlockPos.betweenClosed(corner.offset(-2, -6, -2), corner.offset(8, 5, 8))) level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
        }
    }

    /** A torch, a lantern and a campfire are put out and lit again by hand, and a put-out one gives no light. */
    @GameTest(template = "empty")
    public static void lightsArePutOutAndLitByHand(GameTestHelper test) {
        var at = new net.minecraft.core.BlockPos(1, 1, 1);
        for (var light : new net.minecraft.world.level.block.Block[] {net.minecraft.world.level.block.Blocks.TORCH, net.minecraft.world.level.block.Blocks.LANTERN, net.minecraft.world.level.block.Blocks.CAMPFIRE}) {
            test.setBlock(at, light);
            var pos = test.absolutePos(at);
            test.assertTrue(Lamps.toggle(test.getLevel(), pos) && !Lamps.lit(test.getLevel().getBlockState(pos)), light + " not put out");
            test.assertTrue(test.getLevel().getBlockState(pos).getLightEmission(test.getLevel(), pos) == 0, light + " still gives light");
            test.assertTrue(Lamps.toggle(test.getLevel(), pos) && test.getLevel().getBlockState(pos).is(light) && Lamps.lit(test.getLevel().getBlockState(pos)), light + " not lit again");
        }
        test.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
        test.succeed();
    }

    /** A prisoner: the sack blinds them, a search finds what they carry, the rope gives faster unwatched, and a raider kept long enough by a village turns. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aPrisonerIsHoodedSearchedAndMayTurn(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        player.moveTo(test.absoluteVec(new Vec3(0.5, 1, 0.5)));
        var raider = test.spawn(net.minecraft.world.entity.EntityType.PILLAGER, new net.minecraft.core.BlockPos(1, 1, 1));
        try {
            raider.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CROSSBOW));
            raider.setData(Grapple.BOUND, new Grapple.Bound(0, "", new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEAD)));
            Prisoners.taken(player, raider);
            test.assertTrue(raider.getData(Grapple.CAPTOR).equals(player.getStringUUID()), "nobody took them");
            // Watched by the one who took them, the rope gives at the usual speed; under the sack more slowly.
            test.assertTrue(Prisoners.watched(raider, raider.getData(Grapple.BOUND)) == 1, "works at the rope under a guard's eyes");
            var sack = new net.minecraft.world.item.ItemStack(Things.SACK);
            Prisoners.hood(player, raider, sack);
            test.assertTrue(Prisoners.hooded(raider), "no sack on");
            test.assertTrue(Prisoners.watched(raider, raider.getData(Grapple.BOUND)) == Prisoners.BLIND, "sees through the sack");
            test.assertTrue(!Prisoners.muffled("Help me!").contains("Help"), "a shout comes through the sack");
            // Searched: the crossbow comes off, unless they hid it, which they may only now and then.
            int found = 0;
            for (int i = 0; i < 20; i++) {
                raider.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CROSSBOW));
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                Prisoners.frisk(player, raider);
                if (raider.getMainHandItem().isEmpty()) found++;
            }
            test.assertTrue(found >= 8, "searches missed the crossbow " + (20 - found) + " times in 20");
            test.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, raider.getBoundingBox().inflate(4)).forEach(net.minecraft.world.entity.Entity::discard);
            // Kept two days by a village, they lay down the crossbow for good.
            test.setBlock(new net.minecraft.core.BlockPos(2, 1, 0), net.minecraft.world.level.block.Blocks.BELL);
            long now = test.getLevel().getGameTime();
            raider.setData(Grapple.CAPTIVE, now - Prisoners.REPENTS - 1);
            Prisoners.held(raider, raider.getData(Grapple.BOUND), now);
            var turned = test.getLevel().getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, raider.getBoundingBox().inflate(3));
            test.assertTrue(raider.isRemoved() && turned.size() == 1, "never turned: " + turned.size());
            turned.forEach(net.minecraft.world.entity.Entity::discard);
            test.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, raider.getBoundingBox().inflate(4)).forEach(net.minecraft.world.entity.Entity::discard);
            test.succeed();
        } finally {
            player.server.getPlayerList().remove(player);
            raider.discard();
        }
    }

    /** Nothing is taken by walking over it unless one wants that; the key and the list take it into the slot asked for. */
    @GameTest(template = "empty")
    public static void thingsOnTheGroundAreTakenOnPurpose(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        player.moveTo(test.absoluteVec(new Vec3(1.5, 1, 1.5)));
        try {
            var apple = new net.minecraft.world.entity.item.ItemEntity(test.getLevel(), player.getX(), player.getY(), player.getZ(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE, 5));
            apple.setNoPickUpDelay();
            test.getLevel().addFreshEntity(apple);
            apple.playerTouch(player);
            test.assertTrue(apple.isAlive() && !player.getInventory().contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE)), "taken by walking over it");
            test.assertValueEqual(Pickup.into(player, apple, 7), 5, "apples taken");
            test.assertTrue(player.getInventory().getItem(7).is(net.minecraft.world.item.Items.APPLE) && !apple.isAlive(), "not in the slot asked for");

            var bread = new net.minecraft.world.entity.item.ItemEntity(test.getLevel(), player.getX(), player.getY(), player.getZ(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 2));
            bread.setNoPickUpDelay();
            test.getLevel().addFreshEntity(bread);
            Pickup.auto(player, true);
            bread.playerTouch(player);
            test.assertTrue(!bread.isAlive() && player.getInventory().contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD)), "turned on, still not taken by walking over");
            test.succeed();
        } finally {
            player.server.getPlayerList().remove(player);
        }
    }

    /** Bringing someone back takes the bleeding stopped first, and a try can fail; a respawn leaves the old body. */
    @GameTest(template = "empty")
    public static void aRevivalTakesTriesAndTheOldBodyStaysAfterARespawn(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        player.moveTo(test.absoluteVec(new Vec3(1.5, 1, 1.5)));
        try {
            wound(player, "artery_thigh_left");
            player.setHealth(0);
            player.die(player.damageSources().source(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, Injuries.id("bled_out"))));
            test.assertTrue(Ghost.seconds(player) > 0, "no time to wait");
            test.assertValueEqual(Ghost.attempt(player, Ghost.Way.CPR, 0), "bleeding", "brought back bleeding");
            var stopped = Injuries.copy(Injuries.of(player));
            stopped.keySet().removeIf(k -> k.startsWith("artery") || k.endsWith(".bleed"));
            player.setData(Injuries.STATE, stopped);
            test.assertValueEqual(Ghost.attempt(player, Ghost.Way.CPR, 0.99f), "tried", "a try that cannot fail");
            test.assertTrue(Ghost.attempt(player, Ghost.Way.DEFIBRILLATOR, 0).isEmpty() && player.isAlive(), "never comes back");
            test.assertTrue(Vitals.get(player, "vital.frail") > 0 && player.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION), "comes back clear and strong");
            // A worse body has less time.
            var fine = Ghost.whole(player);
            wound(player, "vital.blood");
            test.assertTrue(Ghost.whole(player) < fine, "blood lost costs no time");

            player.setHealth(0);
            player.die(player.damageSources().generic());
            Ghost.onRespawn(player);
            test.assertTrue(!test.getLevel().getEntitiesOfClass(Remains.class, player.getBoundingBox().inflate(3)).isEmpty(), "no body left behind");
            test.succeed();
        } finally {
            player.server.getPlayerList().remove(player);
            test.getLevel().getEntitiesOfClass(Remains.class, player.getBoundingBox().inflate(3)).forEach(net.minecraft.world.entity.Entity::discard);
        }
    }

    /** A plate needs its time until it saves anyone; one that is taken away before that never did. */
    @GameTest(template = "empty")
    public static void armourTakesTimeToPutOn(GameTestHelper test) {
        var player = person(test);
        player.tickCount = 10;
        Supplier<Float> saves = () -> {
            var shells = new it.unimi.dsi.fastutil.floats.FloatArrayList();
            Armor.shells(player, Anatomy.of(player), shells);
            return shells.getFloat(Anatomy.of(player).regions().indexOf("chest") * Armor.SHELL);
        };
        var plate = new ItemStack(Items.IRON_CHESTPLATE);
        player.setItemSlot(EquipmentSlot.CHEST, plate);
        Dressing.onChange(new LivingEquipmentChangeEvent(player, EquipmentSlot.CHEST, ItemStack.EMPTY, plate));
        var boots = new ItemStack(Items.IRON_BOOTS);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        Dressing.onChange(new LivingEquipmentChangeEvent(player, EquipmentSlot.FEET, ItemStack.EMPTY, boots));
        test.assertTrue(Dressing.waits(player, EquipmentSlot.CHEST) && saves.get() == 0, "protects at once: " + saves.get());
        for (int i = 0; i < 70; i++) Dressing.tick();
        test.assertTrue(!Dressing.waits(player, EquipmentSlot.CHEST) && Dressing.waits(player, EquipmentSlot.FEET) && saves.get() > 10, "the plate isn't on, or the boots already are: " + saves.get());
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        Dressing.onChange(new LivingEquipmentChangeEvent(player, EquipmentSlot.FEET, boots, ItemStack.EMPTY));
        Dressing.tick();
        test.assertTrue(!Dressing.busy(player) && Vitals.get(player, Dressing.KEY) == 0, "still busy with boots that are gone");
        test.succeed();
    }

    /** Wounds tear and stain what someone wears; a cauldron and a thread put it right. */
    @GameTest(template = "empty")
    public static void clothesTearStainAndGetClean(GameTestHelper test) {
        var player = person(test);
        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.CUT, 6, "chest", null, null));
        Vitals.live(List.of(player), 10, 0, Vitals.NOTHING);
        test.assertTrue(Vitals.get(player, Clothes.STAIN + "chest") > 0.1f && "chest".equals(Clothes.torn(player)), "clean and whole: " + Injuries.of(player) + Marks.of(player));
        test.assertTrue(Injuries.describe(Injuries.of(player)).stream().noneMatch(l -> l.getString().contains("stain")), "stains are listed as wounds");
        Vitals.stabilise(player);
        var at = test.absolutePos(new BlockPos(1, 1, 2));
        test.getLevel().setBlockAndUpdate(at, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        test.assertTrue(Clothes.wash(player, InteractionHand.MAIN_HAND, at) && Actions.busy(player), "does not wash");
        Actions.tick(player.server.getTickCount() + 1000);
        test.assertTrue(Vitals.get(player, Clothes.STAIN + "chest") == 0 && test.getLevel().getBlockState(at).getValue(LayeredCauldronBlock.LEVEL) == 2, "still dirty: " + Injuries.of(player));
        test.assertTrue(!Clothes.wash(player, InteractionHand.MAIN_HAND, at), "washes clean clothes");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STRING, 2));
        Clothes.sew(player, InteractionHand.MAIN_HAND);
        Actions.tick(player.server.getTickCount() + 1000);
        test.assertTrue(Clothes.torn(player) == null && !Marks.of(player).isEmpty() && player.getMainHandItem().getCount() == 1, "not sewn: " + Marks.of(player));
        test.succeed();
    }

    /** A blow wakes the body's own adrenaline, habits pay off, and a bad hand shoots badly and works slowly. */
    @GameTest(template = "empty")
    public static void bodiesAnswerDangerAndHabit(GameTestHelper test) {
        var player = person(test);
        var arrow = EntityType.ARROW.create(test.getLevel());
        arrow.setPos(player.position().add(0, 1.2, 0.5));
        arrow.setDeltaMovement(0, 0, -1.5);
        player.hurt(test.getLevel().damageSources().arrow(arrow, null), 3);
        Vitals.live(List.of(player), 1, 0, Vitals.NOTHING);
        test.assertTrue(Vitals.get(player, "vital.rush") > 0.5f, "no adrenaline: " + Injuries.of(player));

        var fit = person(test);
        double before = fit.getAttributeValue(Attributes.ATTACK_DAMAGE);
        fit.setData(Injuries.STATE, Injuries.copy(java.util.Map.of("vital.strength", 1f, "vital.fitness", 1f)));
        fit.setSprinting(true);
        Gait.apply(fit);
        test.assertTrue(fit.getAttributeValue(Attributes.ATTACK_DAMAGE) > before * 1.1 && Gait.load(fit, 70) < 60, "training is good for nothing");

        for (boolean hurt : new boolean[] {false, true}) {
            var archer = person(test);
            if (hurt) wound(archer, (Gait.usual(archer) == HumanoidArm.LEFT ? "left" : "right") + "_forearm.bone");
            var shot = EntityType.ARROW.create(test.getLevel());
            shot.setOwner(archer);
            shot.setDeltaMovement(0, 0, 3);
            Gait.onShot(shot);
            test.assertTrue(shot.getDeltaMovement().equals(new Vec3(0, 0, 3)) != hurt && Gait.pace(archer) < 0.95f == hurt, "hurt: " + hurt + ", way " + shot.getDeltaMovement() + ", pace " + Gait.pace(archer));
        }
        test.succeed();
    }

    /** What kills someone decides how they go down. */
    @GameTest(template = "empty")
    public static void everyDeathLooksDifferent(GameTestHelper test) {
        var sources = test.getLevel().damageSources();
        var arrow = EntityType.ARROW.create(test.getLevel());
        for (var c : List.of("head", "chest", "spine", "blast", "drown", "blood", "poison")) {
            var victim = person(test);
            arrow.setPos(victim.position().add(0, c.equals("head") ? 1.65 : 1.2, 0.5));
            arrow.setDeltaMovement(0, 0, -2);
            if (c.equals("head") || c.equals("chest")) Injuries.hit(victim, new Injuries.Blow(Injuries.Kind.PROJECTILE, 2, c, null, null));
            if (c.equals("spine")) wound(victim, "spine_waist");
            if (c.equals("blood")) wound(victim, "left_thigh.bleed");
            var source = switch (c) {
                case "head", "chest" -> sources.arrow(arrow, null);
                case "blast" -> sources.explosion(victim, null);
                case "drown" -> sources.drown();
                case "blood", "poison" -> sources.source(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, Injuries.id(c.equals("blood") ? "bled_out" : "blood_poisoning")));
                default -> sources.generic();
            };
            var how = Dying.of(victim, source);
            var wanted = switch (c) {
                case "head", "blast", "drown" -> DeathPayload.Manner.LIMP;
                case "chest" -> DeathPayload.Manner.STAGGER;
                case "spine" -> DeathPayload.Manner.LEGS;
                default -> DeathPayload.Manner.KNEEL;
            };
            test.assertTrue(how.manner() == wanted, c + " gives " + how);
            test.assertTrue(!c.equals("drown") || how.act() == Orders.Act.FLAIL && how.drowned(), "drowns calmly");
            var buf = io.netty.buffer.Unpooled.buffer();
            DeathPayload.CODEC.encode(buf, how);
            test.assertTrue(DeathPayload.CODEC.decode(buf).equals(how), "changed on the way: " + how);
        }
        test.succeed();
    }

    /** A chestplate saves the chest and nothing else, wears out alone, and is dented where it was hit. A shield doesn't save the arm from a ravager. */
    @GameTest(template = "empty")
    public static void armourProtectsWhatItCovers(GameTestHelper test) {
        var sources = test.getLevel().damageSources();
        float[] muscle = new float[3];
        for (int i = 0; i < 3; i++) {
            var victim = person(test);
            victim.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            if (i > 0) victim.setItemSlot(EquipmentSlot.CHEST, new ItemStack(i == 1 ? Items.IRON_CHESTPLATE : Items.NETHERITE_CHESTPLATE));
            var arrow = EntityType.ARROW.create(test.getLevel());
            arrow.setPos(victim.position().add(0, 1.2, 0.5));
            arrow.setDeltaMovement(0, 0, -1.5);
            victim.hurt(sources.arrow(arrow, null), 7);
            muscle[i] = Vitals.get(victim, "chest.muscle");
            var plate = victim.getItemBySlot(EquipmentSlot.CHEST);
            test.assertTrue(victim.getItemBySlot(EquipmentSlot.HEAD).getDamageValue() == 0, "a hit on the chest wears out the helmet");
            test.assertTrue(i == 0 || plate.isDamaged() && Armor.dents(plate).stream().filter(m -> m.kind() == 2).count() == 1 && Armor.dents(plate).getLast().region().equals("chest"), "no hole in the plate: " + Armor.dents(plate));
            if (i == 0) continue;
            var copy = ItemStack.parseOptional(test.getLevel().registryAccess(), (CompoundTag) plate.save(test.getLevel().registryAccess()));
            test.assertTrue(Armor.dents(copy).equals(Armor.dents(plate)), "holes are lost when saved");
            copy.setDamageValue(0);
            test.assertTrue(Armor.dents(copy).isEmpty(), "a mended plate still has holes");
        }
        test.assertTrue(muscle[0] > muscle[1] * 1.3f && muscle[1] > muscle[2], "bare, iron and netherite: " + java.util.Arrays.toString(muscle));

        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        var bare = Hitboxes.describe(zombie, Anatomy.of(zombie), new Injuries.Blow(Injuries.Kind.CUT, 1, null, null, null), 0, true);
        test.assertTrue(bare.getFloat(bare.size() - 5) == 2, "a zombie's own thick skin counts everywhere");
        zombie.discard();

        var holder = person(test);
        holder.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        holder.startUsingItem(InteractionHand.OFF_HAND);
        for (float blow : new float[] {4, 14}) {
            var container = new net.neoforged.neoforge.common.damagesource.DamageContainer(sources.generic(), blow);
            Armor.onShield(new net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent(holder, container, true));
            test.assertTrue(Vitals.get(holder, "left_forearm.bruise") > 0 == blow > 10, "a blow of " + blow + " on the shield: " + Injuries.of(holder));
        }
        test.succeed();
    }

    /** What lies on its side is hit where it lies. */
    @GameTest(template = "empty", batch = "falls", timeoutTicks = 200)
    public static void aLyingBodyIsHitWhereItLies(GameTestHelper test) {
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        villager.kill();
        test.runAfterDelay(100, () -> {
            var f = Fallen.of(villager);
            for (String region : List.of("head", "left_shin", "chest")) {
                Vec3 at = f.at(f.bodyOf(region));
                var result = Injuries.hit(villager, new Injuries.Blow(Injuries.Kind.CUT, 1, null, at.add(0, 2, 0), new Vec3(0, -1, 0)));
                test.assertTrue(result.place().add(villager.position()).distanceTo(at) < 0.45, "aimed at the " + region + ", hit " + result.region() + " " + result.place().add(villager.position()).subtract(at));
                if (region.equals("head")) test.assertTrue(result.region().equals("head") || result.region().equals("neck"), "aimed at the head, hit the " + result.region());
            }
            villager.discard();
            test.succeed();
        });
    }

    /** Every place where a limb comes off leaves a stump and a part that lies there, which someone can pick up and put down. */
    @GameTest(template = "empty", batch = "pieces", timeoutTicks = 120)
    public static void whatComesOffFallsDown(GameTestHelper test) {
        var level = test.getLevel();
        Map<String, LivingEntity> cut = new HashMap<>();
        for (var place : BodySimCommand.PLACES.keySet()) {
            if (List.of("ear", "neck", "waist").contains(place)) continue;
            var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
            BodySimCommand.sever(husk, "left_" + place);
            cut.put(place, husk);
            var pieces = level.getEntitiesOfClass(Husk.class, husk.getBoundingBox().inflate(2), e -> Pieces.is(e) && !e.getTags().contains("seen"));
            test.assertTrue(pieces.size() == 1, place + " left " + pieces.size() + " pieces: " + Injuries.of(husk));
            var piece = pieces.getFirst();
            piece.addTag("seen");
            test.assertTrue(!piece.isAlive() && Fallen.of(piece) != null && Injuries.of(piece).containsKey("chest.lost"), place + ": the piece is " + Injuries.of(piece));
            float mass = Pieces.mass(piece, 70);
            test.assertTrue(mass > 0.1 && mass < 14, place + " weighs " + mass + " kg");
        }
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        BodySimCommand.sever(villager, "neck");
        test.assertTrue(!villager.isAlive(), "someone lives without a head");
        var head = level.getEntitiesOfClass(Villager.class, villager.getBoundingBox().inflate(2), Pieces::is).getFirst();
        test.assertTrue(!Injuries.of(head).containsKey("head.lost") && Injuries.of(head).containsKey("chest.lost"), "the head is " + Injuries.of(head));
        test.runAfterDelay(60, () -> {
            cut.forEach((place, husk) -> test.assertTrue(husk.isAlive(), place + ": the husk did not stand it: " + Injuries.of(husk)));
            test.assertTrue(Fallen.of(head) != null && head.getY() - test.absoluteVec(Vec3.ZERO).y < 2, "the head does not lie on the ground");
            var before = Injuries.of(head);
            head.addTag("again");
            var player = person(test);
            test.assertTrue(Pieces.take(player, head) && head.isRemoved(), "nobody can pick up a head");
            var item = player.getMainHandItem();
            test.assertTrue(item.is(Things.SEVERED), "the hand holds " + item);
            var dropped = player.drop(item.copy(), false);
            test.assertTrue(dropped != null, "it can't be dropped");
            player.discard();
            test.runAfterDelay(5, () -> {
                var again = level.getEntitiesOfClass(Villager.class, villager.getBoundingBox().inflate(6), e -> e.getTags().contains("again"));
                test.assertTrue(again.size() == 1 && Fallen.of(again.getFirst()) != null && Injuries.of(again.getFirst()).keySet().equals(before.keySet()), "back on the ground: " + again + ", was " + before);
                again.forEach(Entity::discard);
                cut.values().forEach(Entity::discard);
                level.getEntitiesOfClass(Husk.class, villager.getBoundingBox().inflate(6), Pieces::is).forEach(Entity::discard);
                villager.discard();
                test.succeed();
            });
        });
    }

    /** A blade still cuts the dead, and the arm of a corpse falls next to it. */
    @GameTest(template = "empty", batch = "pieces", timeoutTicks = 100)
    public static void theDeadCanBeCutApart(GameTestHelper test) {
        var level = test.getLevel();
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        villager.kill();
        test.runAfterDelay(50, () -> {
            for (int i = 0; i < 6; i++) Injuries.hit(villager, new Injuries.Blow(Injuries.Kind.CUT, 9, "left_forearm", null, null));
            test.assertTrue(Injuries.of(villager).containsKey("left_forearm.lost"), "six cuts left " + Injuries.of(villager));
            var piece = level.getEntitiesOfClass(Villager.class, villager.getBoundingBox().inflate(3), Pieces::is).getFirst();
            test.runAfterDelay(20, () -> {
                double far = piece.position().distanceTo(Fallen.of(villager).at(0));
                test.assertTrue(far < 2.5, "the arm lies " + far + " blocks away");
                piece.discard();
                villager.discard();
                test.succeed();
            });
        });
    }

    /** Puts an operating table a step before {@link #person}, head away from them; the foot's place is returned. */
    private static net.minecraft.core.BlockPos table(GameTestHelper test) {
        var foot = test.absolutePos(new net.minecraft.core.BlockPos(1, 1, 2));
        var state = OperatingTable.BLOCK.defaultBlockState().setValue(OperatingTable.FACING, net.minecraft.core.Direction.SOUTH);
        test.getLevel().setBlockAndUpdate(foot.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        test.getLevel().setBlockAndUpdate(foot, state);
        test.getLevel().setBlockAndUpdate(foot.south(), state.setValue(OperatingTable.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        return foot;
    }

    @GameTest(template = "empty", batch = "table")
    public static void someoneAwakeLiesOnTheTableAndGetsUp(GameTestHelper test) {
        var pos = table(test);
        var player = person(test);
        test.assertTrue(!OperatingTable.under(player), "on a table that they stand by");
        test.assertTrue(OperatingTable.lie(player, pos.south()), "could not lie down");
        test.assertTrue(Vitals.get(player, Vitals.REST) >= OperatingTable.ON && OperatingTable.under(player), "not on it: " + player.position() + " " + Injuries.of(player));

        // Put to sleep there, one stays on it and wakes on it.
        player.setData(Injuries.STATE, new HashMap<>(Map.of(Vitals.REST, Vitals.get(player, Vitals.REST), "vital.out", 3f)));
        Vitals.live(List.of(player), 1, 0, Vitals.NOTHING);
        test.assertTrue(within(player, 60, () -> !Vitals.out(player)), "never wakes");
        test.assertTrue(OperatingTable.under(player), "off the table on waking: " + Injuries.of(player));
        Vitals.lieDown(player, false);
        test.assertTrue(!OperatingTable.under(player) && Vitals.get(player, Vitals.REST) == 0, "still lying: " + Injuries.of(player));
        var sleeper = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        sleeper.setData(Injuries.STATE, new HashMap<>(Map.of("vital.out", 1000f)));
        sleeper.moveTo(Vec3.atBottomCenterOf(pos).add(0, 0.82, 0.5));
        test.assertTrue(OperatingTable.under(sleeper) && !OperatingTable.lie(player, pos), "two on one table");
        sleeper.discard();
        test.succeed();
    }

    @GameTest(template = "empty", batch = "table2", timeoutTicks = 300)
    public static void aCarriedBodyIsLaidOnTheTable(GameTestHelper test) {
        var pos = table(test);
        var healer = person(test);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        villager.kill();
        test.succeedWhen(() -> {
            if (!OperatingTable.under(villager)) {
                test.assertTrue(Fallen.of(villager) != null, "has not fallen yet");
                Carry.set(healer, villager, Carry.Mode.DRAG);
                test.assertTrue(OperatingTable.lay(healer, pos) && Carry.by(healer) == null, "could not lay it down");
                test.assertTrue(OperatingTable.under(villager), "not on the table: " + villager.position());
                villager.addTag("laid");
            }
            // Some seconds later the ragdoll has not slid off.
            test.assertTrue(villager.getTags().contains("laid") && Fallen.of(villager) != null && test.getTick() > 100, "waiting");
            test.assertTrue(OperatingTable.under(villager) && Fallen.of(villager).at(0).y > pos.getY() + 0.7, "it slid off: " + Fallen.of(villager).at(0) + " over " + pos);
            villager.discard();
        });
    }

    /** Saws through the region of a patient and reports a clean run of strokes. */
    private static void saw(GameTestHelper test, ServerPlayer healer, LivingEntity patient, String region) {
        Actions.clear();
        healer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BONE_SAW));
        int now = test.getLevel().getServer().getTickCount();
        // A corpse asks for no strokes by hand.
        test.assertTrue(Actions.ask(healer, new Actions.Ask(false, patient.getId(), region, -1, true))
                && (!patient.isAlive() || Actions.step(healer, new Actions.Step(patient.getId(), region, 1, 0.5f, false), now + 100)), "could not saw " + region);
        Actions.tick(now + 2000);
        test.assertTrue(!Actions.busy(healer) && healer.getMainHandItem().getDamageValue() == 1, "the saw: " + healer.getMainHandItem().getDamageValue());
    }

    @GameTest(template = "empty", batch = "saw")
    public static void aSawTakesOffALimbAndATourniquetSavesBlood(GameTestHelper test) {
        var healer = person(test);
        var level = test.getLevel();
        var bare = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        var tied = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        bare.setData(Injuries.STATE, new HashMap<>(Map.of("vital.out", 1000f)));
        tied.setData(Injuries.STATE, new HashMap<>(Map.of("vital.out", 1000f, "left_upper_arm.tourniquet", 1f, "left_upper_arm.slack", 0f)));
        Actions.clear();
        healer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BONE_SAW));
        test.assertTrue(!Actions.ask(healer, new Actions.Ask(false, bare.getId(), "", -1, false)) && !Actions.busy(healer), "a tap amputates");
        saw(test, healer, bare, "left_forearm");
        test.assertTrue(Injuries.of(bare).containsKey("left_forearm.lost") && !Injuries.of(bare).containsKey("left_upper_arm.lost"), "no stump: " + Injuries.of(bare));
        var pieces = level.getEntitiesOfClass(Villager.class, bare.getBoundingBox().inflate(3), Pieces::is);
        test.assertTrue(pieces.size() == 1, pieces.size() + " pieces");
        pieces.getFirst().discard();
        saw(test, healer, tied, "left_forearm");
        level.getEntitiesOfClass(Villager.class, tied.getBoundingBox().inflate(3), Pieces::is).forEach(net.minecraft.world.entity.Entity::discard);
        Vitals.live(List.of(bare, tied), 20, 0, Vitals.NOTHING);
        float lost = Vitals.get(bare, "vital.blood"), held = Vitals.get(tied, "vital.blood");
        test.assertTrue(lost > 0.02f && held < 0.5f * lost, "blood lost " + lost + ", with a tourniquet " + held);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "saw4")
    public static void theLimbComesOffWhenTheSawIsThroughAndLiesWhereTheHandPutIt(GameTestHelper test) {
        floor(test, 0);
        var healer = person(test);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        villager.setData(Injuries.STATE, new HashMap<>(Map.of("vital.out", 1000f)));
        var box = villager.getBoundingBox().inflate(4);
        java.util.function.IntSupplier pieces = () -> test.getLevel().getEntitiesOfClass(Villager.class, box, Pieces::is).size();
        int now = test.getLevel().getServer().getTickCount();
        Runnable begin = () -> {
            Actions.clear();
            healer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BONE_SAW));
            test.assertTrue(Actions.ask(healer, new Actions.Ask(false, villager.getId(), "left_forearm", -1, false)), "no start");
        };
        // Given up just short of through: the limb stays on.
        begin.run();
        // Nobody works at quite the same pace.
        int ticks = Actions.ticks(healer);
        Actions.tick(now + Math.round(Actions.SAW_OFF * ticks) - 3);
        // Putting the saw away gives it up.
        healer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        Actions.tick(now + Math.round(Actions.SAW_OFF * ticks) - 2);
        test.assertTrue(!Actions.busy(healer) && !Injuries.of(villager).containsKey("left_forearm.lost") && pieces.getAsInt() == 0, "came off: " + Injuries.of(villager));
        // Through: off, and still in the hand.
        begin.run();
        ticks = Actions.ticks(healer);
        Actions.tick(now + Math.round(Actions.SAW_OFF * ticks) + 1);
        test.assertTrue(Injuries.of(villager).containsKey("left_forearm.lost") && pieces.getAsInt() == 0, "in the hand: " + pieces.getAsInt() + " " + Injuries.of(villager));
        Actions.tick(now + Math.round(Actions.SAW_LAID * ticks) + 1);
        var laid = test.getLevel().getEntitiesOfClass(Villager.class, box, Pieces::is);
        var spot = Actions.laySpot(healer, villager, false);
        test.assertTrue(laid.size() == 1 && laid.getFirst().position().add(Pieces.middle(laid.getFirst())).distanceTo(spot) < 0.01, "not where it was laid: " + laid + " " + spot);
        laid.forEach(net.minecraft.world.entity.Entity::discard);
        Actions.clear();
        test.succeed();
    }

    @GameTest(template = "empty", batch = "saw2")
    public static void amputationAboveABiteStopsTheInfection(GameTestHelper test) {
        var healer = person(test);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        villager.setData(Injuries.STATE, new HashMap<>(Map.of("vital.out", 1000f, "left_forearm.bite", 0.5f, "left_forearm.rot", 0.3f, "vital.zombie", 0.1f, "vital.bites", 3f)));
        saw(test, healer, villager, "left_upper_arm");
        Vitals.live(List.of(villager), 30, 0, Vitals.NOTHING);
        test.assertTrue(villager.isAlive() && Vitals.get(villager, "vital.zombie") == 0 && Injuries.of(villager).keySet().stream().noneMatch(k -> k.endsWith(".rot")),
                "still infected: " + Injuries.of(villager));
        test.getLevel().getEntitiesOfClass(Villager.class, villager.getBoundingBox().inflate(3), Pieces::is).forEach(net.minecraft.world.entity.Entity::discard);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "saw3", timeoutTicks = 200)
    public static void aLimbOfACorpseBecomesAnItem(GameTestHelper test) {
        var healer = person(test);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        villager.kill();
        test.succeedWhen(() -> {
            test.assertTrue(Fallen.of(villager) != null && test.getTick() > 20, "has not fallen yet");
            saw(test, healer, villager, "left_forearm");
            test.assertTrue(Injuries.of(villager).containsKey("left_forearm.lost"), "not off: " + Injuries.of(villager));
            var part = healer.getInventory().items.stream().filter(i -> i.is(Things.SEVERED)).findFirst();
            test.assertTrue(part.isPresent() && part.get().has(net.minecraft.core.component.DataComponents.ENTITY_DATA), "no part in the inventory");
            villager.discard();
        });
    }

    @GameTest(template = "empty", batch = "tweezers")
    public static void tweezersTakeOutATipButNoWholeArrow(GameTestHelper test) {
        String thigh = "left_thigh";
        var player = hurt(test, Map.of());
        var arrow = new ItemStack(net.minecraft.world.item.Items.ARROW);
        var whole = new Stuck(arrow, thigh, new Vec3(0, 0, 0), new Vec3(0, 0, 1), 0.3f, true, true);
        Stuck.set(player, List.of(whole));
        test.assertTrue(!begin(player, Things.TWEEZERS, thigh), "tweezers hold a whole arrow");
        Stuck.set(player, List.of(new Stuck(arrow, thigh, new Vec3(0, 0, 0), new Vec3(0, 0, 1), 0.2f, false, false), whole));
        test.assertTrue(begin(player, Things.TWEEZERS, thigh), "cannot start on the tip");
        int now = test.getLevel().getServer().getTickCount();
        var tweezers = player.getMainHandItem();
        test.assertTrue(Actions.step(player, new Actions.Step(player.getId(), thigh, 1, 0.5f, false), now + 100), "the step was not taken");
        Actions.tick(now + 2000);
        test.assertTrue(Stuck.of(player).equals(List.of(whole)) && tweezers.getDamageValue() == 1, "left in: " + Stuck.of(player) + ", used " + tweezers.getDamageValue());
        test.succeed();
    }

    private static boolean wish(ServerPlayer player, LivingEntity patient, String region) {
        Actions.clear();
        return Actions.ask(player, new Actions.Ask(false, patient.getId(), region, -1, true));
    }

    private static String history(LivingEntity body) {
        return Journal.notes(body).toString();
    }

    /** Pain and fear make a patient pull away until the work breaks off; the unconscious and the dead lie still. */
    @GameTest(template = "empty")
    public static void aPatientWhoHurtsStruggles(GameTestHelper test) {
        var healer = person(test);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        villager.setData(Injuries.STATE, new HashMap<>(Map.of("left_forearm.cut", 0.6f, "vital.pain", 0.75f)));
        test.assertTrue(Math.abs(Care.chance(villager) - 0.5f) < 0.01f, "pain alone: " + Care.chance(villager));
        villager.setLastHurtByMob(healer);
        test.assertTrue(Care.chance(villager) == 1, "pain and fear: " + Care.chance(villager));
        Care.calm(villager);
        test.assertTrue(Care.chance(villager) < 1, "treating well does not calm");
        villager.setData(Injuries.STATE, new HashMap<>(Map.of("left_forearm.cut", 0.6f, "vital.pain", 2f)));

        healer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.BANDAGE));
        int now = test.getLevel().getServer().getTickCount();
        test.assertTrue(wish(healer, villager, "left_forearm") && Actions.waiting(healer), "could not start");
        Actions.tick(now + Care.FIRST);
        Actions.tick(now + Care.FIRST + Care.EVERY);
        test.assertTrue(Actions.waiting(healer), "broke off too soon");
        Actions.tick(now + Care.FIRST + 2 * Care.EVERY);
        test.assertTrue(!Actions.busy(healer) && !healer.getMainHandItem().isEmpty() && Vitals.get(villager, "left_forearm.bandage") == 0, "did not break off, or used the item");
        test.assertTrue(history(villager).contains("how.struggled"), "history: " + history(villager));

        // Nobody who is out, dead, undead or a player ever struggles.
        villager.setData(Injuries.STATE, new HashMap<>(Map.of("vital.pain", 2f, "vital.out", 100f)));
        test.assertTrue(Care.chance(villager) == 0, "the unconscious struggle");
        test.assertTrue(wish(healer, villager, "left_forearm"), "could not start on someone out");
        for (int i = 0; i < 5; i++) Actions.tick(now + Care.FIRST + i * Care.EVERY);
        test.assertTrue(Actions.waiting(healer), "the unconscious broke it off");
        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 2, 1, 2);
        husk.setData(Injuries.STATE, new HashMap<>(Map.of("vital.pain", 2f)));
        var other = hurt(test, Map.of("vital.pain", 2f));
        test.assertTrue(Care.chance(husk) == 0 && Care.chance(other) == 0, "the undead or a player struggles");
        villager.setData(Injuries.STATE, new HashMap<>(Map.of("vital.pain", 2f)));
        villager.kill();
        test.assertTrue(Care.chance(villager) == 0, "a corpse struggles");
        Actions.clear();
        test.succeed();
    }

    /** Lets time pass until something holds, a second at a time, and says whether it did. */
    private static boolean within(LivingEntity body, int seconds, java.util.function.BooleanSupplier holds) {
        for (int i = 0; i < seconds && !holds.getAsBoolean(); i++) Vitals.live(List.of(body), 1, 0, Vitals.NOTHING);
        return holds.getAsBoolean();
    }

    /** A numbed place hurts less, is not struggled over, and takes no second dose while the first still works. */
    @GameTest(template = "empty")
    public static void aLocalAnaestheticNumbsOnePlace(GameTestHelper test) {
        String arm = "left_forearm";
        var wounds = Map.of(arm + ".cut", 0.6f, arm + ".muscle", 0.5f);
        var player = hurt(test, wounds);
        var bare = hurt(test, wounds);
        byHand(test, player, Things.LOCAL_ANAESTHETIC, arm, 1, 0.5f);
        test.assertTrue(Vitals.get(player, arm + ".numb") > 0.9f, "not numb: " + Injuries.of(player));
        Vitals.live(List.of(player, bare), 20, 0, Vitals.NOTHING);
        test.assertTrue(Vitals.get(player, "vital.pain") < 0.5f * Vitals.get(bare, "vital.pain"), "hurts as much: " + Vitals.get(player, "vital.pain"));
        test.assertTrue(!begin(player, Things.LOCAL_ANAESTHETIC, arm), "a second dose at once");
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        villager.setData(Injuries.STATE, new HashMap<>(Map.of(arm + ".cut", 0.6f, "vital.pain", 2f)));
        test.assertTrue(Care.chance(villager, arm) > 0, "a hurt villager lies still");
        villager.setData(Injuries.STATE, new HashMap<>(Map.of(arm + ".cut", 0.6f, arm + ".numb", 1f, "vital.pain", 2f)));
        test.assertTrue(Care.chance(villager, arm) == 0, "struggles over a numb arm");
        Actions.clear();
        test.succeed();
    }

    /** A reversal shot wakes someone from the mask much sooner; an antibiotic takes germs out of a wound that is left alone. */
    @GameTest(template = "empty")
    public static void aReversalWakesAndAnAntibioticFightsGerms(GameTestHelper test) {
        int now = test.getLevel().getServer().getTickCount();
        int[] asleep = new int[2];
        for (int i = 0; i < 2; i++) {
            var patient = hurt(test, Map.of("vital.anaesthesia", 1f, "vital.inhaled", 0.6f, "vital.out", 3f));
            Vitals.live(List.of(patient), 1, 0, Vitals.NOTHING);
            test.assertTrue(Vitals.out(patient), "not asleep: " + Injuries.of(patient));
            if (i == 1) {
                var healer = person(test);
                Actions.clear();
                healer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.REVERSAL));
                test.assertTrue(Actions.start(healer, patient, Actions.Kind.REVERSAL, InteractionHand.MAIN_HAND), "could not give the reversal");
                Actions.tick(now + Actions.Kind.REVERSAL.ticks * 6 / 5);
                test.assertTrue(healer.getMainHandItem().isEmpty(), "the reversal was not used");
            }
            while (asleep[i] < 900 && Vitals.out(patient)) {
                Vitals.live(List.of(patient), 1, 0, Vitals.NOTHING);
                asleep[i]++;
            }
            test.assertTrue(patient.isAlive() && !Vitals.out(patient), "never woke: " + Injuries.of(patient));
        }
        test.assertTrue(asleep[1] * 2 < asleep[0], "the reversal did not hurry waking: " + asleep[1] + " s against " + asleep[0] + " s");

        String arm = "left_forearm";
        float[] germs = new float[2];
        for (int i = 0; i < 2; i++) {
            var patient = hurt(test, Map.of(arm + ".cut", 0.3f, arm + ".infection", 0.5f));
            if (i == 1) {
                var healer = person(test);
                Actions.clear();
                healer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.ANTIBIOTIC));
                test.assertTrue(Actions.start(healer, patient, Actions.Kind.ANTIBIOTIC, InteractionHand.MAIN_HAND), "could not give the antibiotic");
                Actions.tick(now + Actions.Kind.ANTIBIOTIC.ticks * 6 / 5);
            }
            for (int s = 0; s < 120; s++) Vitals.live(List.of(patient), 1, 0, Vitals.NOTHING);
            germs[i] = Vitals.get(patient, arm + ".infection");
        }
        test.assertTrue(germs[1] < germs[0] - 0.1f, "the antibiotic did nothing: " + germs[1] + " against " + germs[0]);
        Actions.clear();
        test.succeed();
    }

    /** The mask puts people and animals to sleep for a while; too much for a small one kills it. */
    @GameTest(template = "empty")
    public static void theMaskPutsToSleep(GameTestHelper test) {
        var healer = person(test);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        int now = test.getLevel().getServer().getTickCount();
        Actions.clear();
        healer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.ANAESTHETIC_MASK));
        test.assertTrue(Actions.ask(healer, new Actions.Ask(false, villager.getId(), "head", -1, false)), "a villager cannot be masked");
        Actions.tick(now + 2000);
        test.assertTrue(healer.getMainHandItem().isEmpty() && !Vitals.out(villager), "not used, or asleep at once: " + Injuries.of(villager));
        test.assertTrue(within(villager, 10, () -> Vitals.out(villager)), "the villager stays awake: " + Injuries.of(villager));
        test.assertTrue(within(villager, 300, () -> !Vitals.out(villager)) && villager.isAlive(), "the villager never wakes: " + Injuries.of(villager));

        // A claim of a long hold after a short one counts as the short one.
        var player = hurt(test, Map.of());
        byHand(test, player, Things.ANAESTHETIC_MASK, "head", 1, 0.5f);
        test.assertTrue(Vitals.get(player, "vital.inhaled") < 0.75f, "believed: " + Vitals.get(player, "vital.inhaled"));

        var sleeper = hurt(test, Map.of());
        test.assertTrue(begin(sleeper, Things.ANAESTHETIC_MASK, "head") && Actions.step(sleeper, new Actions.Step(sleeper.getId(), "head", 0.6f, 0.5f, false), now + 80), "no step");
        Actions.tick(now + 2000);
        test.assertTrue(within(sleeper, 10, () -> Vitals.out(sleeper)), "the player stays awake: " + Injuries.of(sleeper));
        test.assertTrue(within(sleeper, 300, () -> !Vitals.out(sleeper)), "the player never wakes");

        // Whoever is awake can fight it off.
        var other = hurt(test, Map.of());
        Actions.clear();
        healer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.ANAESTHETIC_MASK));
        test.getLevel().addFreshEntity(other);
        test.assertTrue(Actions.ask(healer, new Actions.Ask(false, other.getId(), "head", -1, false)), "could not begin on a player");
        other.swinging = true;
        Actions.tick(now + 20);
        test.assertTrue(!Actions.busy(healer) && !healer.getMainHandItem().isEmpty(), "held on to a player who fights");
        other.discard();

        var chicken = test.spawnWithNoFreeWill(EntityType.CHICKEN, 2, 1, 2);
        Actions.clear();
        test.assertTrue(Actions.ask(healer, new Actions.Ask(false, chicken.getId(), "head", -1, true))
                && Actions.step(healer, new Actions.Step(chicken.getId(), "head", 1, 0.5f, false), now + 100), "a chicken cannot be masked");
        Actions.tick(now + 2000);
        test.assertTrue(within(chicken, 600, () -> !chicken.isAlive()), "an overdose did nothing: " + Injuries.of(chicken));
        Actions.clear();
        test.succeed();
    }

    /** An operation repairs what is hurt inside; broken off it leaves the body open and nothing repaired. */
    @GameTest(template = "empty")
    public static void surgeryRepairsAnOrgan(GameTestHelper test) {
        var healer = person(test);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        String organ = Anatomy.of(villager).organsIn("chest").get(0);
        int now = test.getLevel().getServer().getTickCount();
        var kit = new ItemStack(Things.SURGICAL_KIT);
        var ask = new Actions.Ask(false, villager.getId(), "chest", -1, true);
        var step = new Actions.Step(villager.getId(), "chest", 1, 0.5f, false);
        villager.setData(Injuries.STATE, new HashMap<>(Map.of("chest.iodine", 1f, "vital.out", 100f)));
        healer.setItemInHand(InteractionHand.MAIN_HAND, kit);
        Actions.clear();
        test.assertTrue(!Actions.ask(healer, ask), "operates on a whole chest");

        villager.setData(Injuries.STATE, new HashMap<>(Map.of(organ, 0.8f, "chest.iodine", 1f, "vital.out", 1000f)));
        test.assertTrue(Actions.ask(healer, ask), "could not begin");
        Actions.tick(now + Actions.OPENS + 5);
        test.assertTrue(Vitals.get(villager, "chest.cut") >= 0.5f, "not cut open: " + Injuries.of(villager));
        healer.moveTo(healer.position().add(0.5, 0, 0));
        Actions.tick(now + Actions.OPENS + 10);
        test.assertTrue(!Actions.busy(healer) && kit.getDamageValue() == 1, "not broken off, or the use not spent: " + kit.getDamageValue());
        test.assertTrue(Vitals.get(villager, "chest.cut") >= 0.5f && Vitals.get(villager, organ) == 0.8f, "closed or repaired: " + Injuries.of(villager));

        // Luck has a say, so a failure is tried again.
        for (int i = 0; i < 20 && Vitals.get(villager, organ) >= 0.8f; i++) {
            var fresh = new ItemStack(Things.SURGICAL_KIT);
            healer.setItemInHand(InteractionHand.MAIN_HAND, fresh);
            Actions.clear();
            test.assertTrue(Actions.ask(healer, ask) && Actions.step(healer, step, now + 100), "could not operate");
            Actions.tick(now + 1000);
            test.assertTrue(!Actions.busy(healer) && fresh.getDamageValue() == 1, "did not finish");
        }
        test.assertTrue(Vitals.get(villager, organ) < 0.5f, "not repaired: " + Injuries.of(villager));
        test.assertTrue(Vitals.get(villager, "chest.cut") <= 0.3f && Marks.of(villager).stream().anyMatch(m -> (m.seed() & Marks.SEWN) != 0), "not sewn up");
        Actions.clear();
        test.succeed();
    }

    /** A joint out of place is pulled back with bare hands: the right way it rests, the wrong way it grinds. */
    @GameTest(template = "empty")
    public static void aJointIsPutBack(GameTestHelper test) {
        String arm = "left_forearm";
        var player = hurt(test, Map.of(arm + ".dislocated", 1f));
        int now = test.getLevel().getServer().getTickCount();
        Actions.clear();
        test.assertTrue(!Actions.ask(player, new Actions.Ask(false, player.getId(), arm, -1, false)), "a tap put it back");
        test.assertTrue(!wish(player, player, "right_forearm"), "a sound joint was pulled");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        test.assertTrue(!wish(player, player, arm), "with a stick in hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        test.assertTrue(wish(player, player, arm) && Actions.waiting(player), "could not start");
        test.assertTrue(!Actions.step(player, new Actions.Step(player.getId(), arm, Float.NaN, 0.5f, false), now + 40), "NaN taken");
        test.assertTrue(Actions.step(player, new Actions.Step(player.getId(), arm, 0, 0.5f, false), now + 40), "step refused");
        Actions.tick(now + 2000);
        float bone = Vitals.get(player, arm + ".bone");
        test.assertTrue(Vitals.get(player, arm + ".dislocated") == 1 && bone > 0 && Vitals.get(player, "vital.pain") > 0.3f, "wrong way: " + Injuries.of(player));

        test.assertTrue(wish(player, player, arm), "no second try");
        Actions.step(player, new Actions.Step(player.getId(), arm, 1, 0.5f, false), now + 40);
        Actions.tick(now + 2000);
        test.assertTrue(Vitals.get(player, arm + ".dislocated") == 0 && Vitals.get(player, arm + ".loose") == 1 && Vitals.get(player, arm + ".bone") == bone, "right way: " + Injuries.of(player));
        test.assertTrue(history(player).contains("how.badly") && history(player).contains("how.well"), "history: " + history(player));
        test.assertTrue(Actions.fits(Actions.Kind.SPLINT, player, arm) && Actions.urgency(Actions.Kind.SPLINT, player, arm) > 0, "no splint for a loose joint");

        // A hard blunt blow can put one out.
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        boolean out = false;
        for (int i = 0; i < 80 && !out; i++) {
            villager.setData(Injuries.STATE, new HashMap<>());
            Injuries.hit(villager, new Injuries.Blow(Injuries.Kind.BLUNT, 8, "left_shin", null, null));
            out = Vitals.get(villager, "left_shin.dislocated") > 0;
        }
        test.assertTrue(out, "eighty blows and no knee gave: " + Injuries.of(villager));
        test.succeed();
    }

    /** Fingers feel the heart, and nothing beyond what is tied off. */
    @GameTest(template = "empty")
    public static void aPulseIsFelt(GameTestHelper test) {
        var healer = person(test);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        test.assertTrue(Care.felt(villager, "neck").rate() == 70, "an untouched body has no pulse");
        var state = new HashMap<>(Map.of("vital.pulse", 130f, "vital.pressure", 50f, "heart", 0.4f));
        villager.setData(Injuries.STATE, state);
        var neck = Care.felt(villager, "neck");
        test.assertTrue(neck.rate() == 130 && neck.weak() && neck.irregular(), "a failing heart: " + neck);

        state = new HashMap<>(Map.of("vital.pulse", 80f, "vital.pressure", 93f, "left_upper_arm.tourniquet", 1f, "right_forearm.tight", 0.8f, "left_thigh.tourniquet", 1f));
        villager.setData(Injuries.STATE, state);
        test.assertTrue(Care.felt(villager, "left_forearm").rate() == 0, "felt beyond a tourniquet");
        var tight = Care.felt(villager, "right_forearm");
        test.assertTrue(tight.rate() == 80 && tight.weak(), "beyond a tight bandage: " + tight);
        test.assertTrue(!Care.felt(villager, "neck").weak() && !Care.felt(villager, "left_thigh").weak(), "the neck or groin was cut off");
        test.assertTrue(Care.felt(villager, "chest") == null && Care.felt(villager, "tail") == null, "felt where there is nothing to feel");

        test.assertTrue(Care.feel(healer, new Care.Feel(villager.getId(), "neck")) != null && history(villager).contains("note.pulse"), "not felt: " + history(villager));
        test.assertTrue(Care.feel(healer, new Care.Feel(987654, "neck")) == null, "nobody there");
        villager.setPos(villager.position().add(9, 0, 0));
        test.assertTrue(Care.feel(healer, new Care.Feel(villager.getId(), "neck")) == null, "felt from afar");
        test.succeed();
    }

    /** Coloured marks with a note: checked, limited, cleaned and saved. */
    @GameTest(template = "empty")
    public static void marksAreCheckedAndSaved(GameTestHelper test) {
        var healer = person(test);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        int id = villager.getId();
        test.assertTrue(Care.flags(villager).isEmpty(), "marked from the start");
        test.assertTrue(Care.pin(healer, new Care.Pin(id, "chest", 1, "  a\u0007§b\n ")), "refused");
        var one = Care.flags(villager).getFirst();
        test.assertTrue(one.text().equals("ab") && one.color() == 1 && one.by().equals("test"), "not cleaned: " + one);
        test.assertTrue(Care.pin(healer, new Care.Pin(id, "chest", 2, "new")) && Care.flags(villager).size() == 1, "two on one place");
        test.assertTrue(!Care.pin(healer, new Care.Pin(id, "head", 1, "x".repeat(Care.LETTERS + 1))), "too long");
        test.assertTrue(!Care.pin(healer, new Care.Pin(id, "head", 99, "")) && !Care.pin(healer, new Care.Pin(id, "tail", 1, ""))
                && !Care.pin(healer, new Care.Pin(987654, "head", 1, "")) && !Care.pin(healer, new Care.Pin(id, "head", -1, "")), "a wrong wish was taken");
        for (String region : Anatomy.of(villager).regions()) Care.pin(healer, new Care.Pin(id, region, 0, ""));
        test.assertTrue(Care.flags(villager).size() == Care.MOST, "more than " + Care.MOST + ": " + Care.flags(villager).size());
        test.assertTrue(history(villager).contains("note.marked_note"), "history: " + history(villager));

        var saved = villager.saveWithoutId(new CompoundTag());
        var copy = test.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 1, 2);
        copy.load(saved);
        test.assertTrue(Care.flags(copy).equals(Care.flags(villager)), "lost in the save: " + Care.flags(copy));
        copy.discard();

        test.assertTrue(Care.pin(healer, new Care.Pin(id, "chest", -1, "")) && Care.flags(villager).size() == Care.MOST - 1, "not taken off");
        villager.setPos(villager.position().add(9, 0, 0));
        test.assertTrue(!Care.pin(healer, new Care.Pin(id, "chest", 1, "")), "marked from afar");
        test.succeed();
    }

    /** A limp body is rolled over where it lies; a standing one is not. */
    @GameTest(template = "empty", batch = "turning", timeoutTicks = 200)
    public static void aLimpBodyIsTurnedOver(GameTestHelper test) {
        var healer = person(test);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
        test.assertTrue(!Care.turn(healer, villager.getId()), "turned someone who stands");
        var push = DeathPayload.quiet(villager, DeathPayload.Manner.LIMP).pushed(new Vec3(0, 0.1, 0.15), DeathPayload.NONE, villager.position(), Vec3.ZERO, 0)
                .acting(DeathPayload.Manner.LIMP, Orders.Act.GUARD, "", 0.8f, 10);
        test.assertTrue(Fallen.tumble(villager, push), "not knocked over");
        Fallen.mark(villager, "vital.out", 1000);
        test.runAfterDelay(30, () -> {
            var fallen = Fallen.of(villager);
            test.assertTrue(fallen != null && fallen.id >= 0, "nobody lies there");
            healer.moveTo(villager.position().add(1, 0, 0));
            test.assertTrue(Care.turn(healer, villager.getId()) && history(villager).contains("note.turned"), "not turned");
            healer.moveTo(villager.position().add(9, 0, 0));
            test.assertTrue(!Care.turn(healer, villager.getId()), "turned from afar");
            villager.discard();
            test.succeed();
        });
    }

    // --- Limbs for someone else --------------------------------------------

    /** Cuts the left forearm off and returns what one would pick up. */
    private static ItemStack limb(GameTestHelper test, LivingEntity from) {
        Injuries.hit(from, new Injuries.Blow(Injuries.Kind.SEVER, 0, "left_forearm", null, null));
        var piece = test.getLevel().getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(3), Pieces::is).stream()
                .filter(p -> from.getType() == p.getType()).findFirst().orElseThrow();
        var stack = Pieces.stack(piece, 2);
        piece.discard();
        return stack;
    }

    private static LivingEntity amputee(GameTestHelper test) {
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        limb(test, villager);
        Vitals.stabilise(villager);
        return villager;
    }

    /** Sews the limb on by the whole way a client takes, the patient asleep and everything clean. */
    private static boolean transplant(GameTestHelper test, ServerPlayer healer, LivingEntity patient, ItemStack limb, String region) {
        var state = Injuries.copy(Injuries.of(patient));
        state.put("vital.out", 1000f);
        state.put("left_upper_arm.iodine", 1f);
        patient.setData(Injuries.STATE, state);
        var kit = new ItemStack(Things.SURGICAL_KIT);
        Grafts.sterilise(kit, test.getLevel());
        Grafts.sterilise(limb, test.getLevel());
        healer.setItemInHand(InteractionHand.MAIN_HAND, kit);
        healer.setItemInHand(InteractionHand.OFF_HAND, limb);
        int now = test.getLevel().getServer().getTickCount();
        if (!Actions.ask(healer, new Actions.Ask(false, patient.getId(), region, -1, true))) return false;
        test.assertTrue(Actions.step(healer, new Actions.Step(patient.getId(), region, 1, 0.5f, false), now + 200), "the step was not taken");
        Actions.tick(now + 4000);
        test.assertTrue(!Actions.busy(healer) && healer.getOffhandItem().isEmpty(), "the limb was not used");
        return true;
    }

    @GameTest(template = "empty", batch = "graft1")
    public static void aLimbComesBackAndStaysTheDonors(GameTestHelper test) {
        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        var limb = limb(test, husk);
        husk.discard();
        test.assertTrue(Grafts.read(limb, test.getLevel()) != null, "a husk's arm is no donor");
        var patient = amputee(test);
        var healer = person(test);
        test.assertTrue(!transplant(test, healer, patient, limb, "right_forearm"), "sewn on the wrong side");
        test.assertTrue(transplant(test, healer, patient, limb, "left_forearm"), "refused: " + Injuries.of(patient));
        test.assertTrue(Vitals.get(patient, "left_forearm.lost") == 0 && Vitals.get(patient, "left_forearm.graft") == 1 && Vitals.get(patient, "left_forearm.foreign") == 1, "not back: " + Injuries.of(patient));

        var back = EntityType.VILLAGER.create(test.getLevel());
        back.load(patient.saveWithoutId(new CompoundTag()));
        test.assertTrue(Grafts.of(back).equals(Grafts.of(patient)) && Grafts.of(back).getFirst().type().equals("minecraft:husk") && Vitals.get(back, "left_forearm.graft") == 1,
                "saving lost it: " + Grafts.of(back) + Injuries.of(back));

        // Cut off again it is the husk's arm.
        Injuries.hit(patient, new Injuries.Blow(Injuries.Kind.SEVER, 0, "left_forearm", null, null));
        var piece = test.getLevel().getEntitiesOfClass(Villager.class, patient.getBoundingBox().inflate(3), Pieces::is).stream().filter(p -> !Grafts.of(p).isEmpty()).findFirst().orElse(null);
        test.assertTrue(piece != null && Grafts.of(patient).isEmpty() && Vitals.get(patient, "left_forearm.foreign") == 0, "the graft stayed: " + Grafts.of(patient));
        piece.discard();
        patient.discard();
        test.succeed();
    }

    @GameTest(template = "empty", batch = "folk", timeoutTicks = 100)
    public static void aNamedVillagerGetsAGraveOffTheMeetingPlace(GameTestHelper test) {
        var dead = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        var who = Identity.of(dead);
        test.assertTrue(Graves.bury(dead) == null, "a grave with no village");
        dead.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.MEETING_POINT,
                net.minecraft.core.GlobalPos.of(test.getLevel().dimension(), test.absolutePos(new net.minecraft.core.BlockPos(-Graves.OFF, 1, -Graves.OFF))));
        var grave = Graves.bury(dead);
        test.assertTrue(grave != null && test.getLevel().getBlockEntity(grave) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign
                && sign.getFrontText().getMessage(0, false).getString().equals(who.name()), "no grave with its name at " + grave + " for " + who + ", meeting " + dead.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.MEETING_POINT)
                + ", column " + java.util.stream.IntStream.rangeClosed(-2, 4).mapToObj(y -> test.getBlockState(new net.minecraft.core.BlockPos(0, y, 0)).getBlock().toString()).toList());
        var next = Graves.bury(dead);
        test.assertTrue(next != null && !next.equals(grave), "two in one grave");
        // Dead, it is carried to its own grave and laid in.
        var bearer = test.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 1, 1);
        Health.end(dead, test.getLevel().damageSources().generic());
        test.runAfterDelay(2, () -> {
            var own = Graves.WAITING.get(dead);
            test.assertTrue(own != null, "no grave waits for the dead");
            // One digs the grave first, and the one who bears the body waits for it.
            var digger = test.spawnWithNoFreeWill(EntityType.VILLAGER, 0, 1, 0);
            digger.teleportTo(own.getX() + 0.5, own.getY(), own.getZ() + 1.5);
            test.assertTrue(Graves.bear(digger) && Graves.DUG.getOrDefault(own, 0) == 1, "no one digs");
            // A stranger set out for it, but its child takes it over.
            var stranger = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 0);
            stranger.teleportTo(stranger.getX() + 6, stranger.getY(), stranger.getZ());
            test.assertTrue(Graves.bear(stranger), "the stranger does not go");
            Kin.born(dead, bearer, test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2));
            test.assertTrue(Graves.bear(bearer) && Carry.by(bearer) != null, "no one bears the body");
            bearer.teleportTo(own.getX() + 0.5, own.getY(), own.getZ() + 1.5);
            test.assertTrue(Graves.bear(bearer) && !dead.isRemoved(), "laid in before the hole is dug");
            for (int i = 0; i < Graves.DIG_SECONDS; i++) Graves.bear(digger);
            test.assertTrue(!Graves.bear(bearer) && dead.isRemoved() && Carry.by(bearer) == null && !Graves.WAITING.containsKey(dead), "the body is not laid in");
            test.succeed();
        });
    }

    @GameTest(template = "empty", batch = "folk", timeoutTicks = 100)
    public static void aVillagerIsFrightenedByABodyMoreThanByBlood(GameTestHelper test) {
        var one = test.spawnWithNoFreeWill(EntityType.VILLAGER, 0, 1, 1);
        var other = test.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 1, 1);
        test.assertTrue(Identity.sights(one) == 0, "frightened by a living neighbour");
        var state = Injuries.copy(Injuries.of(other));
        state.put("vital.blood", 0.3f);
        other.setData(Injuries.STATE, state);
        test.assertTrue(Identity.sights(one) == 16, "the bleeding go unseen");
        float bled = Identity.live(one, 0.02f, 0).get(5);
        test.assertTrue(bled > 0.15f && bled < 0.5f, "blood frightens it by " + bled);
        // A kind one goes to them, one who is not stays away.
        var was = Identity.of(one);
        var traits = new java.util.ArrayList<>(was.traits());
        traits.set(1, 100);
        one.setData(Identity.IDENTITY, new Identity(was.name(), was.age(), traits, was.like()));
        FolkSync.follow(one, 0);
        test.assertTrue(one.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).isPresent(), "the kind pass by the bleeding");
        one.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
        traits.set(1, 0);
        one.setData(Identity.IDENTITY, new Identity(was.name(), was.age(), traits, was.like()));
        FolkSync.follow(one, 0);
        test.assertFalse(one.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).isPresent(), "the unkind go to the bleeding");
        // Beside them, with a bandage in its pockets, it wraps where they bleed; without one it can't.
        String region = Anatomy.of(other).regions().getFirst();
        state.put(region + ".bleed", 0.5f);
        other.setData(Injuries.STATE, state);
        test.assertTrue(FolkSync.bandage(one, other) == null, "a bandage out of nothing");
        one.getInventory().addItem(new net.minecraft.world.item.ItemStack(Things.BANDAGE));
        test.assertTrue(region.equals(FolkSync.bandage(one, other)) && Vitals.get(other, region + ".bandage") > 0.3f && !one.getInventory().hasAnyOf(java.util.Set.of(Things.BANDAGE)), "not wrapped: " + Injuries.of(other));
        // What the dead one carried goes to its partner.
        var heir = test.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 1, 2);
        Kin.born(heir, other, test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1));
        other.getInventory().addItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 3));
        // And its bed.
        var bed = test.absolutePos(new net.minecraft.core.BlockPos(2, 1, 0));
        test.getLevel().setBlockAndUpdate(bed, net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        var poi = test.getLevel().getPoiManager();
        poi.take(h -> h.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.HOME), (h, p) -> p.equals(bed), bed, 1);
        other.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME, net.minecraft.core.GlobalPos.of(test.getLevel().dimension(), bed));
        test.assertTrue(Kin.inherit(other) == 1 && heir.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME).map(g -> g.pos().equals(bed)).orElse(false), "the bed was not inherited");
        test.assertTrue(heir.getInventory().countItem(net.minecraft.world.item.Items.BREAD) == 3 && other.getInventory().isEmpty(), "nothing inherited");
        var killer = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 0);
        other.setLastHurtByMob(killer);
        Health.end(other, test.getLevel().damageSources().generic());
        test.runAfterDelay(2, () -> {
            test.assertTrue(Identity.sights(one) == 8, "the dead go unseen");
            // The blind see no body.
            var seeing = Injuries.copy(Injuries.of(one));
            var blind = Injuries.copy(seeing);
            blind.put("eye_left", 1f);
            blind.put("eye_right", 1f);
            one.setData(Injuries.STATE, blind);
            test.assertTrue(Identity.eyes(one) == 0 && Identity.sights(one) == 0, "the blind see the dead");
            one.setData(Injuries.STATE, seeing);
            Identity.sights(one);
            float dead = Identity.live(one, 0.02f, 0).get(5);
            test.assertTrue(dead > bled + 0.1f, "a body frightens it by " + dead + ", blood by " + bled);
            // And calls the guard, who comes to it.
            var guard = test.spawn(EntityType.IRON_GOLEM, 2, 1, 2);
            guard.teleportTo(guard.getX() + 8, guard.getY(), guard.getZ());
            test.assertTrue(one.getData(FolkSync.WITNESSED).contains(killer.getUUID()), "the killer was not seen: " + one.getData(FolkSync.WITNESSED));
            // It sleeps badly for days after.
            one.startSleeping(one.blockPosition());
            test.assertTrue(!FolkSync.nightmare(one, 0.5f) && one.isSleeping(), "every night a bad dream");
            test.assertTrue(FolkSync.nightmare(one, 0) && !one.isSleeping(), "it sleeps well after a body");
            // Family does not run: a child born to it and the dead one stays by the body.
            var child = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 2);
            child.setAge(-24000);
            Kin.born(one, other, child);
            test.assertTrue(Kin.family(child, other) && Kin.family(one, other) && one.getData(Kin.KIN).partner().equals(other.getStringUUID()), "no family: " + one.getData(Kin.KIN));
            FolkSync.cry(child);
            Identity.sights(child);
            FolkSync.follow(child, 6);
            var stays = child.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
            test.assertTrue(stays.isEmpty() || stays.get().getTarget().currentPosition().distanceTo(other.position()) < 1, "the child runs from its parent: " + stays);
            // Word goes round to one who saw nothing.
            var neighbour = test.spawnWithNoFreeWill(EntityType.VILLAGER, 0, 1, 2);
            // But not to the deaf.
            var hearing = Injuries.copy(Injuries.of(neighbour));
            var deaf = Injuries.copy(hearing);
            deaf.put("ear_left", 1f);
            deaf.put("ear_right", 1f);
            neighbour.setData(Injuries.STATE, deaf);
            FolkSync.gossip(one);
            test.assertFalse(neighbour.getData(FolkSync.WITNESSED).contains(killer.getUUID()), "the deaf hear the word");
            neighbour.setData(Injuries.STATE, hearing);
            test.assertTrue(FolkSync.gossip(one) >= 1 && neighbour.getData(FolkSync.WITNESSED).contains(killer.getUUID()) && FolkSync.gossip(one) == 0, "word does not go round: " + neighbour.getData(FolkSync.WITNESSED));
            test.assertTrue(FolkSync.guard(one, other.position()) == guard && guard.getTarget() == killer, "the guard does not go for the killer: " + guard.getTarget());
            // A guard with its eyes ruined sees no one, and loses the killer it cannot reach.
            var guardSees = Injuries.copy(Injuries.of(guard));
            var guardBlind = Injuries.copy(guardSees);
            guardBlind.put("eye_left", 1f);
            guardBlind.put("eye_right", 1f);
            guard.setData(Injuries.STATE, guardBlind);
            test.assertFalse(guard.getSensing().hasLineOfSight(killer), "a blind guard sees");
            guard.tickCount = -guard.getId();
            Undead.grope(guard);
            test.assertTrue(guard.getTarget() == null, "a blind guard keeps after the killer");
            // Yet it hears the killer's step and goes that way.
            test.assertTrue(Undead.heard(guard, killer.position(), killer), "a blind guard does not hear the killer");
            guard.setTarget(null);
            guard.getNavigation().stop();
            guard.setData(Injuries.STATE, guardSees);
            test.assertFalse(Undead.heard(guard, killer.position(), killer), "a seeing guard goes by ear");
            // Hiding, it walks away from the body.
            FolkSync.follow(one, 6);
            var to = one.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
            test.assertTrue(to.isPresent() && to.get().getTarget().currentPosition().distanceTo(other.position()) > one.position().distanceTo(other.position()), "it does not get away: " + to);
            test.succeed();
        });
    }

    @GameTest(template = "empty", batch = "folk")
    public static void aVillagerIsSomeoneAndStaysThem(GameTestHelper test) {
        var one = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        var who = Identity.of(one);
        test.assertTrue(who != null && !who.name().isEmpty() && who.age() >= 18 && who.age() <= 80 && who.traits().size() == 7, "no one: " + who);
        test.assertTrue(who.traits().stream().allMatch(t -> t >= 0 && t <= 100), "traits out of range: " + who);
        // Drawn again from nothing, the same number gives the same person.
        one.removeData(Identity.IDENTITY);
        test.assertTrue(who.equals(Identity.of(one)), "became someone else: " + who + " then " + Identity.of(one));
        var child = test.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 1, 1);
        child.setAge(-24000);
        test.assertTrue(Identity.of(child).age() < 18, "a child is grown: " + Identity.of(child));
        child.setAge(0);
        test.assertTrue(Identity.of(child).age() == 18, "grown, still a child: " + Identity.of(child));
        // A long day at work on an empty stomach, then bread in the pockets.
        double fresh = one.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        var worn = Identity.live(one, 14, 1);
        test.assertTrue(worn.get(0) > 0.6f && worn.get(2) > 0.9f, "a day did nothing: " + worn);
        test.assertTrue(one.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) < fresh * 0.85, "the tired walk as fast");
        one.getInventory().addItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 2));
        var fed = Identity.live(one, 0.01f, 0);
        test.assertTrue(fed.get(0) < worn.get(0) - 0.3f && one.getInventory().countItem(net.minecraft.world.item.Items.BREAD) == 1, "did not eat: " + fed);
        var rested = Identity.live(one, 10, 2);
        test.assertTrue(rested.get(2) == 0, "a night did not rest it: " + rested);
        // At ten in the morning, rested and fed, it would be at work.
        test.getLevel().setDayTime(4000);
        one.setData(Identity.NEED, List.of(0f, 0f, 0f, 0f, 0f, 0f, 0f));
        int choice = Identity.choose(one);
        test.assertTrue(choice == 2 || who.traits().get(2) < 20, "at ten it would rather " + choice + ": " + who);
        // Wanting to work, with a place of work, it works whatever the hour says.
        var job = test.absolutePos(new net.minecraft.core.BlockPos(1, 1, 3));
        test.getLevel().setBlock(job, net.minecraft.world.level.block.Blocks.SMITHING_TABLE.defaultBlockState(), 3);
        one.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE, net.minecraft.core.GlobalPos.of(test.getLevel().dimension(), job));
        one.getBrain().setActiveActivityIfPossible(net.minecraft.world.entity.schedule.Activity.IDLE);
        FolkSync.follow(one, 2);
        test.assertTrue(one.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.WORK), "wanted to work but does not");
        // The game's timetable at five in the afternoon would send it off work; while Rust says work, it stays.
        Identity.WANTS.put(one, new float[] {2, 0, 0, 1, 0, 0, 0, 0});
        // The brain learns whose it is as it thinks.
        one.getBrain().tick(test.getLevel(), one);
        one.getBrain().setActiveActivityIfPossible(net.minecraft.world.entity.schedule.Activity.WORK);
        one.getBrain().updateActivityFromSchedule(11000, test.getLevel().getGameTime());
        test.assertTrue(one.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.WORK), "the timetable took it off work");
        // Worn out at the same hour, it leaves work and the timetable does not send it back.
        Identity.WANTS.put(one, new float[] {4, 0, 0, 0, 0, 1, 0, 0});
        FolkSync.follow(one, 4);
        one.getBrain().updateActivityFromSchedule(6000, test.getLevel().getGameTime());
        test.assertTrue(one.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.IDLE), "resting, but the timetable sent it to work");
        Identity.WANTS.remove(one);
        // Lonely, it goes to the bell.
        var bell = test.absolutePos(new net.minecraft.core.BlockPos(3, 1, 3));
        test.getLevel().setBlock(bell, net.minecraft.world.level.block.Blocks.BELL.defaultBlockState(), 3);
        one.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.MEETING_POINT, net.minecraft.core.GlobalPos.of(test.getLevel().dimension(), bell));
        FolkSync.follow(one, 3);
        test.assertTrue(one.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.MEET), "lonely but not going to meet anyone");
        // Dirty, it walks to the water and is clean beside it.
        var pond = test.absolutePos(new net.minecraft.core.BlockPos(4, 0, 1));
        test.getLevel().setBlock(pond, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);
        one.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
        one.tickCount = 20 - one.getId() % 20;
        FolkSync.follow(one, 5);
        test.assertTrue(one.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).map(w -> w.getTarget().currentBlockPosition().equals(pond)).orElse(false), "dirty but not going to the water");
        one.moveTo(pond.getX() + 1.5, pond.getY() + 1, pond.getZ() + 0.5);
        one.setData(Identity.NEED, List.of(0f, 0.8f, 0f, 0.8f, 0f, 0f, 0f));
        var washed = Identity.live(one, 0.1f, 0);
        test.assertTrue(washed.get(1) == 0 && washed.get(3) < 0.7f, "beside the water, still thirsty or dirty: " + washed);
        // Worn out, a lazy one sits the work out: it stops walking.
        one.setData(Identity.NEED, List.of(0f, 0f, 0.9f, 0f, 0f, 0f, 0f));
        if (Identity.choose(one) == 4) {
            one.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET, new net.minecraft.world.entity.ai.memory.WalkTarget(one.position().add(5, 0, 0), 0.5f, 0));
            FolkSync.follow(one, 4);
            test.assertTrue(!one.getBrain().hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET), "a resting villager still walks");
        }
        // Spoken to, it is known by that player from then on.
        var player = test.makeMockServerPlayerInLevel();
        player.interactOn(one, net.minecraft.world.InteractionHand.MAIN_HAND);
        test.assertTrue(one.getData(FolkSync.KNOWN).contains(player.getUUID()), "met but not known: " + one.getData(FolkSync.KNOWN));
        // Left in the list, it would be sent everyone's bodies in the other tests.
        test.getLevel().getServer().getPlayerList().remove(player);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "folk")
    public static void aVillageKeepsItsPeopleAndSurvivesADamagedFile(GameTestHelper test) throws Exception {
        var world = java.nio.file.Files.createTempDirectory("villages");
        try {
            Villages.open(world);
            var one = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
            var bell = net.minecraft.core.GlobalPos.of(test.getLevel().dimension(), test.absolutePos(new net.minecraft.core.BlockPos(3, 1, 3)));
            one.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.MEETING_POINT, bell);
            var who = Identity.of(one);
            Villages.seen(one);
            Villages.save();
            // A second save, then the newest file is spoiled: the one before it is read.
            Villages.seen(one);
            Villages.save();
            var village = Villages.name(bell);
            var file = world.resolve("data/realhumancraft/villages/" + village + ".dat");
            byte[] bytes = java.nio.file.Files.readAllBytes(file);
            bytes[bytes.length - 3] ^= 0x55;
            java.nio.file.Files.write(file, bytes);
            Villages.open(world);
            var people = Villages.people(village);
            test.assertTrue(people.containsKey(one.getUUID()) && people.get(one.getUUID()).getString("name").equals(who.name()), "the village forgot its people: " + people);
            test.succeed();
        } finally {
            Villages.open(test.getLevel().getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize());
        }
    }

    @GameTest(template = "empty", batch = "clock")
    public static void theDayLastsAnHourAndTheNightHalfOfOne(GameTestHelper test) {
        var level = test.getLevel();
        boolean cycle = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT);
        long was = level.getDayTime();
        try {
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(true, level.getServer());
            level.setDayTime(1000);
            test.assertTrue(Math.abs(Clock.rate(level) - 1 / 6.0) < 1e-6, "a day tick goes " + Clock.rate(level));
            level.setDayTime(13000);
            test.assertTrue(Math.abs(Clock.rate(level) - 1 / 3.0) < 1e-6, "a night tick goes " + Clock.rate(level));
            // Six ticks of day, each after the game has moved it on by one, come to one.
            level.setDayTime(1000);
            for (int i = 0; i < 6; i++) {
                level.setDayTime(level.getDayTime() + 1);
                Clock.tick(level);
            }
            test.assertTrue(level.getDayTime() == 1001, "six day ticks went " + (level.getDayTime() - 1000));
            test.succeed();
        } finally {
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(cycle, level.getServer());
            level.setDayTime(was);
        }
    }

    @GameTest(template = "empty", batch = "regrow")
    public static void healingGrowsOneLimbBackAndAnEnchantedAppleEverything(GameTestHelper test) {
        var one = amputee(test);
        Injuries.hit(one, new Injuries.Blow(Injuries.Kind.SEVER, 0, "right_shin", null, null));
        test.assertTrue(Regrowth.roots(one).size() == 2, "two limbs should be off: " + Regrowth.roots(one));
        net.minecraft.world.effect.MobEffects.HEAL.value().applyInstantenousEffect(null, null, one, 0, 1);
        for (int i = 0; i < 20 && Regrowth.growing(one); i++) Regrowth.step(one);
        test.assertTrue(Regrowth.roots(one).size() == 1, "one potion, one limb: " + Regrowth.roots(one));
        Regrowth.whole(one);
        test.assertTrue(Regrowth.growing(one), "the apple grows nothing");
        for (int i = 0; i < 40 && Regrowth.growing(one); i++) Regrowth.step(one);
        test.assertTrue(Injuries.of(one).keySet().stream().noneMatch(k -> k.endsWith(".lost") || k.endsWith(".cut")), "still wounded: " + Injuries.of(one));
        test.succeed();
    }

    @GameTest(template = "empty", batch = "graft2")
    public static void onlySomeoneElsesLimbIsRejected(GameTestHelper test) {
        var healer = person(test);
        // A villager is a donor too: the limb carries whose it was, and so whose skin.
        var own = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        var mine = limb(test, own);
        test.assertTrue(Grafts.read(mine, test.getLevel()) != null, "a villager's arm is no donor");
        own.discard();
        // A limb remembers whose it was, and one's own is never rejected.
        var donor = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        var back = limb(test, donor);
        var tag = back.get(net.minecraft.core.component.DataComponents.ENTITY_DATA).copyTag();
        test.assertTrue(tag.getCompound("NeoForgeData").getUUID(Grafts.FROM).equals(donor.getUUID()), "the limb forgot whose it was: " + tag);
        donor.discard();
        // A husk's limb, told that it was the patient's own.
        var self = amputee(test);
        tag.getCompound("NeoForgeData").putUUID(Grafts.FROM, self.getUUID());
        back.set(net.minecraft.core.component.DataComponents.ENTITY_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        test.assertTrue(transplant(test, healer, self, back, "left_forearm"), "own arm refused: " + Injuries.of(self));
        Vitals.live(List.of(self), 1200, 2, Vitals.NOTHING);
        test.assertTrue(Vitals.get(self, "left_forearm.lost") == 0 && Vitals.get(self, "left_forearm.reject") == 0 && Vitals.get(self, "left_forearm.foreign") == 0, "own arm rejected: " + Injuries.of(self));
        self.discard();

        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        var theirs = limb(test, husk);
        husk.discard();
        var patient = amputee(test);
        var other = person(test);
        test.assertTrue(transplant(test, other, patient, theirs, "left_forearm"), "refused: " + Injuries.of(patient));
        Vitals.live(List.of(patient), 1200, 2, Vitals.NOTHING);
        float reject = Vitals.get(patient, "left_forearm.reject");
        test.assertTrue(reject > 0.3f, "not rejected: " + Injuries.of(patient));
        Grafts.suppress(patient);
        Vitals.live(List.of(patient), 300, 2, Vitals.NOTHING);
        test.assertTrue(Vitals.get(patient, "left_forearm.reject") < reject, "medicine does nothing: " + Injuries.of(patient));
        own.discard();
        patient.discard();
        test.succeed();
    }

    @GameTest(template = "empty", batch = "graft3", timeoutTicks = 600)
    public static void theColdKeepsADonorFresh(GameTestHelper test) {
        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        var warm = limb(test, husk);
        husk.discard();
        var cold = warm.copy();
        var pos = new BlockPos(1, 1, 3);
        test.setBlock(pos.below(), Blocks.STONE);
        test.setBlock(pos, Clinic.COOLER);
        var store = (Clinic.Store) test.getLevel().getBlockEntity(test.absolutePos(pos));
        var player = person(test);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PACKED_ICE));
        store.use(player, InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, cold);
        store.use(player, InteractionHand.MAIN_HAND);
        test.assertTrue(player.getMainHandItem().isEmpty(), "not stored");
        var area = new net.minecraft.world.phys.AABB(test.absolutePos(pos)).inflate(3);
        test.startSequence().thenWaitUntil(() -> {
            long outside = Pieces.age(warm, test.getLevel());
            store.settle();
            var inside = store.items.stream().filter(s -> s.is(Things.SEVERED)).findFirst().orElseThrow();
            test.assertTrue(outside >= 200, "waiting");
            test.assertTrue(Pieces.age(inside, test.getLevel()) < outside / 2, "ages in the cold: " + Pieces.age(inside, test.getLevel()) + " of " + outside);
        }).thenExecute(() -> {
            var saved = store.saveWithoutMetadata(test.getLevel().registryAccess());
            test.assertTrue(saved.getList("Items", 10).size() == 1, "not saved: " + saved);
            test.getLevel().destroyBlock(test.absolutePos(pos), false);
        }).thenWaitUntil(() -> {
            // A limb that falls out lies there as a part of a body again.
            var fallen = test.getLevel().getEntitiesOfClass(LivingEntity.class, area, Pieces::is);
            test.assertTrue(!fallen.isEmpty(), "not dropped");
            fallen.forEach(LivingEntity::discard);
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "graft4")
    public static void theAutoclaveNeedsWaterAndHeat(GameTestHelper test) {
        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        var limb = limb(test, husk);
        husk.discard();
        var pos = new BlockPos(1, 2, 3);
        test.setBlock(pos.below(), Blocks.STONE);
        test.setBlock(pos, Clinic.AUTOCLAVE);
        var store = (Clinic.Store) test.getLevel().getBlockEntity(test.absolutePos(pos));
        test.assertTrue(store.put(limb) && limb.isEmpty(), "not taken");
        Runnable round = () -> {
            for (int i = 0; i < Clinic.BOILS; i++) store.tick();
        };
        java.util.function.BooleanSupplier sterile = () -> store.items.stream().anyMatch(s -> Grafts.sterile(s, test.getLevel()));
        test.setBlock(pos.below(), Blocks.MAGMA_BLOCK);
        round.run();
        test.assertTrue(!sterile.getAsBoolean(), "sterile without water");
        test.setBlock(pos.below(), Blocks.STONE);
        var player = person(test);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        store.use(player, InteractionHand.MAIN_HAND);
        round.run();
        test.assertTrue(!sterile.getAsBoolean() && player.getMainHandItem().is(Items.BUCKET), "sterile without heat");
        test.setBlock(pos.below(), Blocks.MAGMA_BLOCK);
        round.run();
        test.assertTrue(sterile.getAsBoolean(), "never sterile");
        test.succeed();
    }

    // --- Prosthetics and wheelchairs -----------------------------------------

    private static Map<String, Float> stumps(String... regions) {
        var state = new HashMap<String, Float>();
        for (String region : regions) state.put(region + ".lost", Vitals.GROWN_OVER);
        return state;
    }

    private static double speed(ServerPlayer player) {
        Gait.apply(player);
        return player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
    }

    /** Puts it on or, with an empty hand, takes it off. */
    private static boolean strap(GameTestHelper test, ServerPlayer player, net.minecraft.world.item.Item item, String region) {
        if (!begin(player, item, region)) return false;
        Actions.tick(test.getLevel().getServer().getTickCount() + 2000);
        return !Actions.busy(player);
    }

    private static void adapted(ServerPlayer player) {
        var state = Injuries.copy(Injuries.of(player));
        state.put(Prosthetics.ADAPT, 1f);
        player.setData(Injuries.STATE, state);
    }

    @GameTest(template = "empty", batch = "prosthetic")
    public static void aPegLegGivesBackTheWalk(GameTestHelper test) {
        var open = hurt(test, Map.of("left_thigh.lost", 1f, "left_shin.lost", 1f));
        test.assertTrue(!strap(test, open, Prosthetics.WOODEN_LEG, "left_thigh") && !Prosthetics.on(open, "left_thigh"), "put on an open stump");
        double whole = speed(person(test));
        var speeds = new double[3];
        var items = new net.minecraft.world.item.Item[] {Prosthetics.WOODEN_LEG, Prosthetics.IRON_LEG};
        for (int grade = 1; grade <= 2; grade++) {
            var player = hurt(test, stumps("left_thigh", "left_shin"));
            speeds[0] = speed(player);
            test.assertTrue(Gait.of(player).way() == Gait.Way.HOP, "does not hop: " + Gait.of(player));
            test.assertTrue(strap(test, player, items[grade - 1], "left_thigh") && Prosthetics.on(player, "left_thigh") && player.getMainHandItem().isEmpty(), "not put on: " + Injuries.of(player));
            adapted(player);
            speeds[grade] = speed(player);
            test.assertTrue(Gait.of(player).way() == Gait.Way.WALK, "no walking: " + Gait.of(player));
            var saved = new net.minecraft.nbt.CompoundTag();
            player.saveWithoutId(saved);
            var loaded = person(test);
            loaded.load(saved);
            test.assertTrue(Vitals.get(loaded, "left_thigh" + Prosthetics.KEY) == grade, "lost in the save: " + Injuries.of(loaded));
            // Cuts do nothing to wood and iron.
            Injuries.hit(player, new Injuries.Blow(Injuries.Kind.CUT, 3, "left_shin", null, null));
            test.assertTrue(Vitals.get(player, "left_shin.cut") == 0 && Vitals.get(player, "left_shin.bleed") == 0, "it bleeds: " + Injuries.of(player));
            test.assertTrue(strap(test, player, Items.AIR, "left_thigh") && !Prosthetics.on(player, "left_thigh"), "not taken off");
            test.assertTrue(player.getInventory().countItem(items[grade - 1]) == 1, "it did not come back as its item");
        }
        test.assertTrue(speeds[0] < speeds[1] && speeds[1] < speeds[2] && speeds[2] < whole, "speeds " + speeds[0] + " " + speeds[1] + " " + speeds[2] + " " + whole);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "prosthetic")
    public static void aProstheticHandHoldsAndComesOffWithTheRest(GameTestHelper test) {
        var player = hurt(test, stumps("left_forearm"));
        test.assertTrue(Vitals.armLost(player, net.minecraft.world.entity.HumanoidArm.LEFT), "has a hand");
        test.assertTrue(strap(test, player, Prosthetics.IRON_ARM, "left_forearm"), "not put on");
        test.assertTrue(!Vitals.armLost(player, net.minecraft.world.entity.HumanoidArm.LEFT) && !Vitals.useless(player, InteractionHand.OFF_HAND), "cannot hold: " + Injuries.of(player));
        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.SEVER, 0, "left_upper_arm", null, null));
        test.assertTrue(!Prosthetics.any(Injuries.of(player)), "still on: " + Injuries.of(player));
        var dropped = test.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3), e -> e.getItem().is(Prosthetics.IRON_ARM));
        test.assertTrue(dropped.size() == 1, "dropped " + dropped.size());
        dropped.forEach(ItemEntity::discard);
        test.succeed();
    }

    /** Stone under x 0 to 4, z 0 to 8, at this height, and air above. */
    static void floor(GameTestHelper test, int y) {
        // Only the chunks of the test itself tick; what moves over their border would freeze there.
        var middle = new net.minecraft.world.level.ChunkPos(test.absolutePos(new BlockPos(2, y, 4)));
        net.minecraft.world.level.ChunkPos.rangeClosed(middle, 1).forEach(c -> test.getLevel().setChunkForced(c.x, c.z, true));
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 8; z++) {
                test.setBlock(x, y, z, Blocks.STONE);
                for (int up = 1; up <= 3; up++) test.setBlock(x, y + up, z, Blocks.AIR);
            }
        }
    }

    private static Wheelchair chair(GameTestHelper test, boolean iron, double x, double y, double z) {
        var chair = Wheelchair.TYPE.create(test.getLevel());
        var at = test.absoluteVec(new Vec3(x, y, z));
        chair.moveTo(at.x, at.y, at.z, 0, 0);
        var saved = chair.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        saved.putBoolean("Iron", iron);
        chair.load(saved);
        test.getLevel().addFreshEntity(chair);
        return chair;
    }

    /** A made-up player cannot sit, so these are whole ones, to be taken off the server again. */
    private static ServerPlayer whole(GameTestHelper test, List<ServerPlayer> all, Vec3 at) {
        var player = test.makeMockServerPlayerInLevel();
        player.moveTo(at.x, at.y, at.z, 0, 0);
        all.add(player);
        return player;
    }

    private static void leave(GameTestHelper test, List<ServerPlayer> all) {
        all.forEach(p -> {
            p.stopRiding();
            test.getLevel().getServer().getPlayerList().remove(p);
        });
    }

    private static ServerPlayer rider(GameTestHelper test, List<ServerPlayer> all, Wheelchair chair, Map<String, Float> state) {
        var player = whole(test, all, chair.position());
        player.setData(Injuries.STATE, new HashMap<>(state));
        player.setPos(chair.position());
        test.assertTrue(player.startRiding(chair), "could not sit");
        player.zza = 1;
        return player;
    }

    @GameTest(template = "empty", batch = "chair", timeoutTicks = 200)
    public static void aWheelchairIsDrivenByArms(GameTestHelper test) {
        floor(test, 0);
        var chairs = new Wheelchair[] {chair(test, true, 0.5, 1, 1.5), chair(test, true, 2, 1, 1.5), chair(test, true, 3.5, 1, 1.5)};
        var all = new java.util.ArrayList<ServerPlayer>();
        var sitter = whole(test, all, test.absoluteVec(new Vec3(0.5, 1, 2.6)));
        chairs[0].interact(sitter, InteractionHand.MAIN_HAND);
        test.assertTrue(sitter.getVehicle() == chairs[0], "did not sit down");
        sitter.stopRiding();
        test.assertTrue(sitter.getVehicle() == null, "cannot get off");
        rider(test, all, chairs[0], stumps("left_thigh", "left_shin", "right_thigh", "right_shin"));
        rider(test, all, chairs[1], stumps("left_forearm"));
        rider(test, all, chairs[2], stumps("left_forearm", "right_forearm"));
        var from = chairs[0].getZ();
        test.succeedWhen(() -> {
            double both = chairs[0].getZ() - from, one = chairs[1].getZ() - from, none = chairs[2].getZ() - from;
            test.assertTrue(both > 3, "only " + both + " far");
            test.assertTrue(one > 0.5 && one < both * 0.8, "one arm went " + one + " of " + both);
            test.assertTrue(Math.abs(none) < 0.05, "moved without arms: " + none);
            leave(test, all);
            for (var chair : chairs) chair.discard();
        });
    }

    @GameTest(template = "empty", batch = "chair2", timeoutTicks = 200)
    public static void aWheelchairClimbsASlabButNoBlock(GameTestHelper test) {
        floor(test, 0);
        for (int z = 3; z <= 8; z++) test.setBlock(1, 1, z, Blocks.STONE_SLAB);
        test.setBlock(3, 1, 3, Blocks.STONE);
        var slab = chair(test, true, 1.5, 1, 1.5);
        var block = chair(test, true, 3.5, 1, 1.5);
        var all = new java.util.ArrayList<ServerPlayer>();
        rider(test, all, slab, Map.of());
        rider(test, all, block, Map.of());
        var start = slab.position();
        test.succeedWhen(() -> {
            test.assertTrue(slab.getZ() > start.z + 2.5 && slab.getY() > start.y + 0.4, "not up the slab: " + slab.position().subtract(start));
            test.assertTrue(block.getY() < start.y + 0.2 && block.getZ() < start.z + 1.5, "over a full block: " + block.position().subtract(start));
            leave(test, all);
            slab.discard();
            block.discard();
        });
    }

    @GameTest(template = "empty", batch = "chair3", timeoutTicks = 200)
    public static void aBigFallTipsTheWheelchair(GameTestHelper test) {
        floor(test, 0);
        for (int z = 0; z <= 2; z++) {
            for (int x = 1; x <= 3; x++) test.setBlock(x, 2, z, Blocks.STONE);
        }
        var chair = chair(test, true, 2.5, 3, 1.5);
        var all = new java.util.ArrayList<ServerPlayer>();
        var player = rider(test, all, chair, Map.of());
        test.succeedWhen(() -> {
            test.assertTrue(player.getVehicle() == null && chair.tipped(), "still sitting at " + chair.position());
            leave(test, all);
            chair.discard();
        });
    }

    @GameTest(template = "empty", batch = "chair4", timeoutTicks = 200)
    public static void aWheelchairIsPushedFilledAndBroken(GameTestHelper test) {
        floor(test, 0);
        var chair = chair(test, false, 2.5, 1, 2.5);
        var healer = test.makeMockServerPlayerInLevel();
        var behind = test.absoluteVec(new Vec3(2.5, 1, 1.5));
        healer.moveTo(behind.x, behind.y, behind.z, 0, 0);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 6);
        Carry.set(healer, villager, Carry.Mode.DRAG);
        test.assertTrue(chair.put(healer) && villager.getVehicle() == chair && Carry.by(healer) == null, "not put in");
        chair.interact(healer, InteractionHand.MAIN_HAND);
        test.assertTrue(chair.pushedBy(healer), "no hold on the handles");
        var from = chair.getZ();
        healer.setPos(behind.add(0, 0, 1.5));
        test.succeedWhen(() -> {
            test.assertTrue(chair.getZ() > from + 1.2, "pushed only " + (chair.getZ() - from));
            chair.interact(healer, InteractionHand.MAIN_HAND);
            test.assertTrue(!chair.pushedBy(healer), "cannot let go");
            var breaker = person(test);
            breaker.setShiftKeyDown(true);
            chair.hurt(test.getLevel().damageSources().playerAttack(breaker), 1);
            var items = test.getLevel().getEntitiesOfClass(ItemEntity.class, chair.getBoundingBox().inflate(2), e -> e.getItem().is(Wheelchair.WOODEN_ITEM));
            test.assertTrue(chair.isRemoved() && items.size() == 1 && villager.isAlive(), "broke into " + items.size());
            items.forEach(ItemEntity::discard);
            villager.discard();
            test.getLevel().getServer().getPlayerList().remove(healer);
        });
    }

    private static Stretcher stretcher(GameTestHelper test) {
        var stretcher = Stretcher.TYPE.create(test.getLevel());
        var at = test.absoluteVec(new Vec3(2.5, 1, 3.5));
        stretcher.moveTo(at.x, at.y, at.z, 0, 0);
        test.getLevel().addFreshEntity(stretcher);
        return stretcher;
    }

    private static double pace(ServerPlayer player) {
        return player.getAttributeValue(Attributes.MOVEMENT_SPEED) / player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
    }

    @GameTest(template = "empty", batch = "stretcher1", timeoutTicks = 200)
    public static void twoCarryAStretcherWithABodyAndOneDragsSlower(GameTestHelper test) {
        floor(test, 0);
        var stretcher = stretcher(test);
        var all = new java.util.ArrayList<ServerPlayer>();
        var front = whole(test, all, stretcher.position().add(0, 0, 1.3));
        var back = whole(test, all, stretcher.position().add(0, 0, -1.3));
        var villager = whole(test, all, stretcher.position().add(1, 0, 0));
        villager.setData(Injuries.STATE, new HashMap<>(Map.of("vital.out", 600f)));
        Carry.set(front, villager, Carry.Mode.DRAG);
        test.assertTrue(stretcher.put(front) && Carry.by(front) == null && stretcher.body() == villager, "not laid on it");
        test.assertTrue(stretcher.take(front, Stretcher.FEET) && Math.abs(pace(front) - 0.4) < 0.01, "one drags at " + pace(front));
        test.assertTrue(stretcher.take(back, Stretcher.HEAD) && Math.abs(pace(front) - 0.75) < 0.01 && Math.abs(pace(back) - 0.75) < 0.01, "two carry at " + pace(front));
        var from = stretcher.getZ();
        test.startSequence().thenWaitUntil(() -> test.assertTrue(Fallen.of(villager) != null, "no ragdoll yet")).thenExecuteFor(20, () -> {
            // At a walk, as in the game.
            front.setPos(front.position().add(0, 0, 0.075));
            back.setPos(back.position().add(0, 0, 0.075));
        }).thenWaitUntil(() -> {
            test.assertTrue(stretcher.getZ() > from + 1.4 && stretcher.getY() > front.getY() + 0.5, "not carried: " + stretcher.position() + " ends " + stretcher.end(front) + " " + stretcher.end(back) + " ticks " + stretcher.tickCount + " " + front.position() + " " + Injuries.describe(Injuries.of(front)));
            test.assertTrue(stretcher.body() == villager && villager.position().distanceTo(stretcher.position()) < 1.3, "body left behind at " + villager.position().subtract(stretcher.position()));
        }).thenExecute(() -> back.setPos(back.position().add(0, 0, -3))).thenWaitUntil(() -> {
            test.assertTrue(stretcher.end(back) < 0 && stretcher.end(front) == Stretcher.FEET, "the one who strayed did not let go: " + stretcher.end(back) + " " + stretcher.end(front) + " " + front.position().subtract(stretcher.position()) + " " + back.position().subtract(stretcher.position()));
            test.assertTrue(Math.abs(pace(back) - 1) < 0.01 && Math.abs(pace(front) - 0.4) < 0.01, "speeds " + pace(back) + " " + pace(front));
        }).thenExecute(() -> {
            Stretcher.hit(front, 2);
            test.assertTrue(stretcher.end(front) == Stretcher.FEET, "a light blow made them let go");
            Stretcher.hit(front, 6);
            test.assertTrue(stretcher.end(front) < 0 && Math.abs(pace(front) - 1) < 0.01, "a hard blow did not");
            var breaker = person(test);
            breaker.setShiftKeyDown(true);
            stretcher.hurt(test.getLevel().damageSources().playerAttack(breaker), 1);
            test.assertTrue(!stretcher.isRemoved(), "folded with a body on it");
            // Picked up again, it is no longer the stretcher's.
            Carry.set(front, villager, Carry.Mode.DRAG);
        }).thenWaitUntil(() -> test.assertTrue(stretcher.empty(), "still has the body")).thenExecute(() -> {
            var breaker = person(test);
            breaker.setShiftKeyDown(true);
            stretcher.hurt(test.getLevel().damageSources().playerAttack(breaker), 1);
            var items = test.getLevel().getEntitiesOfClass(ItemEntity.class, stretcher.getBoundingBox().inflate(3), e -> e.getItem().is(Stretcher.ITEM));
            test.assertTrue(stretcher.isRemoved() && items.size() == 1, "folded into " + items.size());
            items.forEach(ItemEntity::discard);
            leave(test, all);
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "stretcher2", timeoutTicks = 1200)
    public static void someoneAwakeLiesOnAStretcherAndGetsUp(GameTestHelper test) {
        floor(test, 0);
        var stretcher = stretcher(test);
        var all = new java.util.ArrayList<ServerPlayer>();
        var player = whole(test, all, stretcher.position().add(1, 0, 0));
        // The test server does not wait between ticks, so the forced chunk may need many of them before it lives.
        test.startSequence().thenWaitUntil(() -> test.assertTrue(stretcher.tickCount > 0, "the stretcher does not tick")).thenExecute(() -> {
            test.assertTrue(stretcher.lie(player) && player.getVehicle() == stretcher && Vitals.down(player) && !OperatingTable.under(player), "did not lie down");
            Vitals.lieDown(player, false);
        }).thenWaitUntil(() -> test.assertTrue(player.getVehicle() == null && stretcher.empty(), "still lying")).thenExecute(() -> {
            leave(test, all);
            stretcher.discard();
        }).thenSucceed();
    }

    private static long count(ItemStack bag, net.minecraft.world.item.Item item) {
        return bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyStream().filter(s -> s.is(item)).mapToLong(ItemStack::getCount).sum();
    }

    @GameTest(template = "empty", batch = "bag")
    public static void aMedicalBagKeepsOnlyMedicalThingsAndNeverDoublesThem(GameTestHelper test) {
        var player = person(test);
        var bag = new ItemStack(Bags.LEATHER);
        player.setItemInHand(InteractionHand.MAIN_HAND, bag);
        player.getInventory().setItem(9, new ItemStack(Items.DIRT, 4));
        player.getInventory().setItem(10, new ItemStack(Things.BANDAGE, 3));
        player.getInventory().setItem(11, new ItemStack(Bags.CLOTH));
        java.util.function.Supplier<ItemStack> inHand = () -> player.getItemInHand(InteractionHand.MAIN_HAND);
        var menu = Bags.menu(1, player, inHand, false);
        test.assertTrue(menu.getRowCount() == 2, "rows " + menu.getRowCount());
        // Slot 18 on is the inventory.
        for (int slot = 18; slot <= 20; slot++) menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
        test.assertTrue(count(bag, Things.BANDAGE) == 3 && count(bag, Items.DIRT) == 0 && count(bag, Bags.CLOTH) == 0, "took in " + bag.getComponentsPatch());
        test.assertTrue(player.getInventory().getItem(10).isEmpty() && player.getInventory().getItem(9).getCount() == 4, "inventory changed wrongly");
        var saved = ItemStack.parse(test.getLevel().registryAccess(), bag.save(test.getLevel().registryAccess())).orElseThrow();
        test.assertTrue(count(saved, Things.BANDAGE) == 3, "not saved");
        // Opened a second time: both show the same bag, and what one took out is gone for the other.
        var again = Bags.menu(2, player, inHand, false);
        again.clicked(0, 0, ClickType.QUICK_MOVE, player);
        test.assertTrue(count(bag, Things.BANDAGE) == 0, "not taken out");
        again.clicked(18 + 27 + player.getInventory().selected, 0, ClickType.THROW, player);
        test.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND) == bag, "threw the open bag");
        // Dropped with it open: the screen is no longer valid.
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        test.assertTrue(!menu.stillValid(player) && !again.stillValid(player), "still open without the bag");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "bag")
    public static void aToolFromTheWornBagGoesBackAndTheBagDropsOnDeath(GameTestHelper test) {
        var player = person(test);
        var bag = new ItemStack(Bags.CLOTH);
        bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Things.SPLINT, 2))));
        player.setData(Bags.BACK, bag);
        player.setData(Injuries.STATE, new HashMap<>(Map.of("left_forearm.bone", 1f)));
        var menu = Bags.menu(1, player, () -> Bags.worn(player), true);
        menu.clicked(0, 1, ClickType.PICKUP, player);
        test.assertTrue(player.getMainHandItem().is(Things.SPLINT) && count(bag, Things.SPLINT) == 0, "not taken into the hand");
        Bags.tick(player);
        test.assertTrue(player.getMainHandItem().getCount() == 2, "went back before it was used");
        Actions.clear();
        test.assertTrue(Actions.ask(player, new Actions.Ask(false, player.getId(), "left_forearm", -1, true)), "no treatment");
        Bags.tick(player);
        Actions.clear();
        Bags.tick(player);
        test.assertTrue(player.getMainHandItem().isEmpty() && count(bag, Things.SPLINT) == 2, "the rest did not go back: " + count(bag, Things.SPLINT));

        var drops = new java.util.ArrayList<ItemEntity>();
        Bags.onDrops(new LivingDropsEvent(player, test.getLevel().damageSources().generic(), drops, false));
        test.assertTrue(drops.size() == 1 && count(drops.getFirst().getItem(), Things.SPLINT) == 2 && Bags.worn(player).isEmpty(), "dropped " + drops.size());
        test.succeed();
    }

    @GameTest(template = "empty", batch = "company", timeoutTicks = 100)
    public static void companySlowsDyingALittleAndStopsOnLeaving(GameTestHelper test) {
        floor(test, 0);
        var all = new java.util.ArrayList<ServerPlayer>();
        var at = test.absoluteVec(new Vec3(1.5, 1, 1.5));
        var healer = whole(test, all, at);
        Map<String, Float> dying = Map.of("vital.out", 600f, "left_forearm.bleed", 1f, "left_forearm.cut", 1f);
        var held = hurt(test, dying);
        var alone = hurt(test, dying);
        held.moveTo(at.x + 1, at.y, at.z, 0, 0);
        alone.moveTo(at.x + 2, at.y, at.z, 0, 0);
        // A made-up player is not found by its number, so a villager is the one reached for.
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 1, 1);
        villager.setData(Injuries.STATE, new HashMap<>(Map.of("vital.out", 600f)));
        test.assertTrue(Company.keep(healer, villager.getId()) && Company.held(villager) && Vitals.get(healer, Company.KEEPING) > 0, "no hand held");
        healer.setPos(at.add(0, 0, 1));
        Company.tick();
        test.assertTrue(!Company.held(villager) && Vitals.get(healer, Company.KEEPING) == 0, "still holding after walking away");
        healer.setPos(at);
        test.assertTrue(Company.keep(healer, villager.getId()), "no hand held again");
        Company.clear();
        Company.hold(healer, held);
        for (int i = 0; i < 20; i++) Vitals.live(List.of(held, alone), 1, 0, Vitals.NOTHING);
        float with = Vitals.get(held, "vital.blood"), without = Vitals.get(alone, "vital.blood");
        test.assertTrue(with < without && with > 0.5f * without, "blood lost " + with + " against " + without);
        Company.clear();
        villager.discard();
        leave(test, all);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "bees", timeoutTicks = 100)
    public static void beeGesturesOnlyWithFreeHands(GameTestHelper test) {
        floor(test, 0);
        var player = person(test);
        player.moveTo(test.absoluteVec(new Vec3(1.5, 1, 1.5)));
        var bee = test.spawnWithNoFreeWill(EntityType.BEE, 1, 2, 2);
        bee.setRemainingPersistentAngerTime(400);
        test.succeedWhen(() -> {
            test.assertTrue(test.getLevel().getGameTime() % 5 == 0, "between two looks");
            bee.setPos(player.getEyePosition().add(0.6, -0.2, 0));
            test.assertTrue(begin(player, Things.BANDAGE, "left_forearm"), "no work");
            test.assertTrue(Stings.gestures(player).isEmpty(), "swatted while working");
            Actions.clear();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            test.assertTrue(Stings.gestures(player).equals("swat"), "no swat");
            test.assertTrue(Stings.gestures(player).isEmpty(), "again at once");
            bee.discard();
            var stung = person(test);
            Stings.sting(stung);
            test.assertTrue(Stings.gestures(stung).equals("scratch"), "no scratch");
        });
    }
}
