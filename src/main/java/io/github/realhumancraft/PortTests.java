package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinArmPose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Piglins, zombified piglins, snow golems, polar bears and brain animals on Rust, beside the game's own where it says so. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class PortTests {
    /** A test of each name run by Rust and by the game's own. */
    @GameTestGenerator
    public static Collection<TestFunction> ports() {
        List<TestFunction> tests = new ArrayList<>();
        for (boolean rust : new boolean[] {true, false}) {
            String by = rust ? "byrust" : "byvanilla";
            tests.add(one("apiglinbarters" + by, test -> barters(test, rust, false)));
            tests.add(one("apiglinfights" + by, test -> fights(test, rust, Items.GOLDEN_SWORD)));
            tests.add(one("apiglinshoots" + by, test -> fights(test, rust, Items.CROSSBOW)));
            tests.add(one("apiglinleavessoulfire" + by, test -> fears(test, rust)));
            tests.add(one("zombifiedpiglinsangertogether" + by, test -> together(test, rust)));
        }
        for (boolean rust : new boolean[] {true, false}) {
            String by = rust ? "byrust" : "byvanilla";
            tests.add(one("agoatistempted" + by, test -> tempted(test, rust, EntityType.GOAT, Items.WHEAT)));
            tests.add(one("acamelistempted" + by, test -> tempted(test, rust, EntityType.CAMEL, Items.CACTUS)));
            tests.add(one("anarmadilloistempted" + by, test -> tempted(test, rust, EntityType.ARMADILLO, Items.SPIDER_EYE)));
            tests.add(one("asnifferistempted" + by, test -> tempted(test, rust, EntityType.SNIFFER, Items.TORCHFLOWER_SEEDS)));
            tests.add(one("anallayfetches" + by, test -> fetches(test, rust)));
            tests.add(one("agoatrams" + by, test -> rams(test, rust)));
        }
        tests.add(one("abarterswitchedhalfway", test -> barters(test, true, true)));
        return tests;
    }

    private static TestFunction one(String name, java.util.function.Consumer<GameTestHelper> run) {
        return new TestFunction(name, name, RealHumanCraft.ID + ":empty", 1600, 0, true, run);
    }

    private static <T extends Mob> T mob(GameTestHelper test, AiTests.Arena arena, EntityType<T> type, int x, int z, boolean rust) {
        var mob = arena.mob(test, type, x, z);
        mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(16);
        mob.setPersistenceRequired();
        if (mob instanceof Piglin p) {
            p.setImmuneToZombification(true);
            p.setBaby(false);
        }
        var vanilla = new ArrayList<String>(ServerConfig.RUST_AI_VANILLA.get());
        vanilla.remove(RustAi.id(type));
        if (!rust) vanilla.add(RustAi.id(type));
        ServerConfig.RUST_AI_VANILLA.set(vanilla);
        return mob;
    }

    /** Lets the other tests have the kind on Rust again. */
    private static void restore(EntityType<?> type) {
        var vanilla = new ArrayList<String>(ServerConfig.RUST_AI_VANILLA.get());
        vanilla.remove(RustAi.id(type));
        ServerConfig.RUST_AI_VANILLA.set(vanilla);
    }

    private static boolean onRust(GameTestHelper test, Mob z, boolean rust) {
        test.assertTrue(RustAi.runs(z) == rust, "Rust's " + RustAi.runs(z) + ", not " + rust);
        return true;
    }

    /** All the gold there is: on the ground, in its hands and in its bag. */
    private static int gold(AiTests.Arena arena, Piglin piglin) {
        int n = 0;
        for (var e : arena.level().getEntitiesOfClass(ItemEntity.class, new AABB(arena.from()).inflate(16))) {
            if (e.getItem().is(Items.GOLD_INGOT)) n += e.getItem().getCount();
        }
        for (var slot : EquipmentSlot.values()) if (piglin.getItemBySlot(slot).is(Items.GOLD_INGOT)) n += piglin.getItemBySlot(slot).getCount();
        return n + piglin.getInventory().countItem(Items.GOLD_INGOT);
    }

    /** Two ingots in one stack: it walks to them, admires one and then the other, and throws something back for each. */
    private static void barters(GameTestHelper test, boolean rust, boolean switched) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var piglin = mob(test, arena, EntityType.PIGLIN, 1, 0, rust);
        piglin.setCanPickUpLoot(true);
        var last = new int[] {2};
        boolean[] thrown = {false};
        var admiring = new int[] {0};
        arena.until(test, 900, tick -> {
            if (tick == 3) {
                var at = arena.at(7, 0, 0);
                arena.level().addFreshEntity(new ItemEntity(arena.level(), at.x, at.y, at.z, new ItemStack(Items.GOLD_INGOT, 2), 0, 0, 0));
            }
            if (tick < 4) return false;
            boolean now = piglin.getArmPose() == PiglinArmPose.ADMIRING_ITEM;
            if (now) admiring[0]++;
            // Halfway through the first one, over to the game's own and back.
            if (switched && now && admiring[0] == 40) {
                ServerConfig.RUST_AI_VANILLA.set(List.of(RustAi.id(EntityType.PIGLIN)));
                RustAi.sync();
                test.assertTrue(!RustAi.runs(piglin) && piglin.getOffhandItem().is(Items.GOLD_INGOT), "lost the ingot going over");
            }
            if (switched && admiring[0] == 60) {
                restore(EntityType.PIGLIN);
                RustAi.sync();
                test.assertTrue(RustAi.runs(piglin) && piglin.getOffhandItem().is(Items.GOLD_INGOT), "lost the ingot coming back");
            }
            int left = gold(arena, piglin);
            test.assertTrue(left == last[0] || left == last[0] - 1, "gold went from " + last[0] + " to " + left);
            last[0] = left;
            thrown[0] |= !arena.level().getEntitiesOfClass(ItemEntity.class, new AABB(arena.from()).inflate(16), e -> !e.getItem().is(Items.GOLD_INGOT)).isEmpty();
            if (left != 0 || now) return false;
            if (!switched) onRust(test, piglin, rust);
            restore(EntityType.PIGLIN);
            return true;
        }, () -> {
            // The second may be taken up the same tick the first is let go, so the time tells: two of about 119 ticks.
            test.assertTrue(thrown[0] && admiring[0] >= 200, "gold " + last[0] + ", admired for " + admiring[0] + " ticks, thrown " + thrown[0]);
            return "gold " + last[0] + ", admired for " + admiring[0] + ServerTests.where(piglin);
        });
    }

    private static void fights(GameTestHelper test, boolean rust, net.minecraft.world.item.Item weapon) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var piglin = mob(test, arena, EntityType.PIGLIN, 0, 0, rust);
        piglin.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon));
        var foe = test.spawnWithNoFreeWill(EntityType.WITHER_SKELETON, 1, 1, 1);
        foe.setPos(arena.at(9, 0, 0));
        foe.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, -1, 4));
        boolean[] shown = {false};
        arena.until(test, 500, tick -> {
            shown[0] |= weapon == Items.CROSSBOW ? piglin.getArmPose() == PiglinArmPose.CROSSBOW_CHARGE : piglin.swinging;
            boolean done = foe.getLastHurtByMob() == piglin && shown[0];
            if (done) {
                onRust(test, piglin, rust);
                restore(EntityType.PIGLIN);
            }
            return done;
        }, () -> "animation " + shown[0] + ", hurt by " + foe.getLastHurtByMob() + ", target " + piglin.getTarget() + ServerTests.where(piglin));
    }

    private static void fears(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {
            level.setBlock(from.offset(0, -1, 0), Blocks.SOUL_SOIL.defaultBlockState(), 3);
            level.setBlock(from.offset(0, 0, 0), Blocks.SOUL_FIRE.defaultBlockState(), 3);
        });
        var piglin = mob(test, arena, EntityType.PIGLIN, 2, 0, rust);
        var fire = arena.from();
        arena.until(test, 900, tick -> {
            boolean done = !piglin.blockPosition().closerThan(fire, 6);
            if (done) {
                onRust(test, piglin, rust);
                restore(EntityType.PIGLIN);
            }
            return done;
        }, () -> "still at " + piglin.blockPosition().subtract(fire) + ServerTests.where(piglin));
    }

    /** One is struck: all three go for whoever did it, are angry for a while, and leave the villager alone. */
    private static void together(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var all = new ArrayList<ZombifiedPiglin>();
        for (int z = -2; z <= 2; z += 2) all.add(mob(test, arena, EntityType.ZOMBIFIED_PIGLIN, 1, z, rust));
        var foe = arena.foe(test, 9, 0);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        villager.setPos(arena.at(5, 0, 3));
        var joined = new java.util.HashSet<ZombifiedPiglin>();
        arena.until(test, 500, tick -> {
            if (tick < 30) test.assertTrue(all.stream().allMatch(z -> z.getTarget() == null && !z.isAngry()), "angry unprovoked at " + tick + ": " + all.stream().map(z -> z.getTarget() + " " + z.getRemainingPersistentAngerTime() + " by " + z.getLastHurtByMob()).toList());
            if (tick == 30) all.get(0).hurt(arena.level().damageSources().mobAttack(foe), 1);
            // Not all on one tick: the game's own only lifts its arms when close.
            all.stream().filter(z -> z.getTarget() == foe && z.getRemainingPersistentAngerTime() > 0 && z.isAggressive()).forEach(joined::add);
            boolean done = joined.size() == all.size() && foe.getLastHurtByMob() != null && villager.getLastHurtByMob() == null;
            if (done) {
                all.forEach(z -> onRust(test, z, rust));
                restore(EntityType.ZOMBIFIED_PIGLIN);
            }
            return done;
        }, () -> "targets " + all.stream().map(z -> z.getTarget() + " anger " + z.getRemainingPersistentAngerTime()).toList() + ServerTests.where(all.get(1)));
    }

    /** Food in a player's hand draws it over: its own brain decides, the walk is Rust's or the game's. */
    private static void tempted(GameTestHelper test, boolean rust, EntityType<? extends Mob> type, net.minecraft.world.item.Item food) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var beast = mob(test, arena, type, 0, 0, rust);
        // Their temptation sense reaches under ten blocks.
        var player = AiTests.player(test, arena, 8, 0);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(food));
        arena.until(test, 1200, tick -> {
            boolean done = beast.distanceTo(player) < 4;
            if (done) {
                onRust(test, beast, rust);
                restore(type);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "apart " + beast.distanceTo(player) + " tempted " + beast.getBrain().getMemory(MemoryModuleType.IS_TEMPTED) + " by " + beast.getBrain().getMemory(MemoryModuleType.TEMPTING_PLAYER) + " cooling " + beast.getBrain().getMemory(MemoryModuleType.TEMPTATION_COOLDOWN_TICKS) + " walk " + beast.getBrain().getMemory(MemoryModuleType.WALK_TARGET) + " pose " + beast.getPose() + " doing " + beast.getBrain().getRunningBehaviors() + ServerTests.where(beast);
        });
    }

    /** It takes up what matches the thing it holds; not one item is made or lost. */
    private static void fetches(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var allay = mob(test, arena, EntityType.ALLAY, 0, 0, rust);
        allay.setCanPickUpLoot(true);
        allay.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND));
        var box = new AABB(arena.from()).inflate(16);
        arena.until(test, 600, tick -> {
            if (tick == 3) {
                var at = arena.at(8, 0, 0);
                arena.level().addFreshEntity(new ItemEntity(arena.level(), at.x, at.y, at.z, new ItemStack(Items.DIAMOND), 0, 0, 0));
            }
            if (tick < 4) return false;
            int lying = arena.level().getEntitiesOfClass(ItemEntity.class, box, e -> e.getItem().is(Items.DIAMOND)).stream().mapToInt(e -> e.getItem().getCount()).sum();
            int carried = allay.getInventory().countItem(Items.DIAMOND);
            test.assertTrue(lying + carried == 1, "diamonds lying " + lying + ", carried " + carried);
            boolean done = carried == 1;
            if (done) {
                onRust(test, allay, rust);
                restore(EntityType.ALLAY);
            }
            return done;
        }, () -> "at " + allay.position().subtract(arena.at(0, 0, 0)) + ServerTests.where(allay));
    }

    private static void rams(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var goat = mob(test, arena, EntityType.GOAT, 1, 0, rust);
        var foe = arena.foe(test, 7, 0);
        arena.until(test, 900, tick -> {
            // A try that finds no run-up sets the long wait anew.
            if (tick % 100 == 3) goat.getBrain().eraseMemory(MemoryModuleType.RAM_COOLDOWN_TICKS);
            // A ram leaves no grudge behind, so the damage itself tells.
            boolean done = foe.getLastDamageSource() != null && foe.getLastDamageSource().getEntity() == goat;
            if (done) {
                onRust(test, goat, rust);
                restore(EntityType.GOAT);
            }
            return done;
        }, () -> "struck by " + foe.getLastHurtByMob() + ", ram target " + goat.getBrain().getMemory(MemoryModuleType.RAM_TARGET) + " cooldown " + goat.getBrain().getMemory(MemoryModuleType.RAM_COOLDOWN_TICKS) + ServerTests.where(goat));
    }

    /** A player in gold is left alone, one without is not: by the game's own senses, walked to by Rust. */
    @GameTest(template = "empty", batch = "apiglinsparesaplayeringold", timeoutTicks = 1600)
    public static void aPiglinSparesAPlayerInGold(GameTestHelper test) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var piglin = mob(test, arena, EntityType.PIGLIN, 1, 0, true);
        var player = AiTests.player(test, arena, 9, 0);
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
        arena.until(test, 500, tick -> {
            // It stops short of striking: a mock player cannot be sent what its wounds would bring.
            piglin.getBrain().setMemoryWithExpiry(MemoryModuleType.ATTACK_COOLING_DOWN, true, 100);
            if (tick < 100) test.assertTrue(piglin.getTarget() == null, "after a player in gold");
            if (tick == 100) player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            boolean done = piglin.getTarget() == player && piglin.distanceTo(player) < 3;
            if (done) {
                onRust(test, piglin, true);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "target " + piglin.getTarget() + ServerTests.where(piglin);
        });
    }

    @GameTest(template = "empty", batch = "apiglinturnsinthisworld", timeoutTicks = 1600)
    public static void aPiglinTurnsInThisWorld(GameTestHelper test) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var piglin = mob(test, arena, EntityType.PIGLIN, 4, 0, true);
        piglin.setImmuneToZombification(false);
        restore(EntityType.ZOMBIFIED_PIGLIN);
        var box = new AABB(arena.from()).inflate(16, 4, 8);
        arena.until(test, 500, tick -> !arena.level().getEntitiesOfClass(ZombifiedPiglin.class, box, RustAi::runs).isEmpty(), () -> "piglin removed " + piglin.isRemoved());
    }

    @GameTest(template = "empty", batch = "asnowgolempeltsahusk", timeoutTicks = 1600)
    public static void aSnowGolemPeltsAHusk(GameTestHelper test) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var golem = mob(test, arena, EntityType.SNOW_GOLEM, 0, 0, true);
        golem.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        var foe = arena.foe(test, 11, 0);
        arena.until(test, 400, tick -> {
            boolean done = foe.getLastHurtByMob() == golem && golem.distanceTo(foe) < 10.5;
            if (done) onRust(test, golem, true);
            return done;
        }, () -> "apart " + golem.distanceTo(foe) + ", struck by " + foe.getLastHurtByMob() + ", target " + golem.getTarget() + ", hurt " + golem.getLastDamageSource() + ServerTests.where(golem));
    }

    @GameTest(template = "empty", batch = "apolarbearrearsatafox", timeoutTicks = 1600)
    public static void aPolarBearRearsAtAFox(GameTestHelper test) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var bear = mob(test, arena, EntityType.POLAR_BEAR, 1, 0, true);
        var fox = test.spawnWithNoFreeWill(EntityType.FOX, 1, 1, 1);
        fox.setPos(arena.at(8, 0, 0));
        fox.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, -1, 4));
        boolean[] reared = {false};
        arena.until(test, 500, tick -> {
            reared[0] |= bear.isStanding();
            boolean done = reared[0] && fox.getLastHurtByMob() == bear;
            if (done) onRust(test, bear, true);
            return done;
        }, () -> "reared " + reared[0] + ", target " + bear.getTarget() + ServerTests.where(bear));
    }

    private PortTests() {}
}
