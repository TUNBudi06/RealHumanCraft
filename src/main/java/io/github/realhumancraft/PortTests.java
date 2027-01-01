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
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import io.github.realhumancraft.mixin.WitherAccessor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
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
        for (boolean rust : new boolean[] {true, false}) {
            String by = rust ? "byrust" : "byvanilla";
            for (var type : List.of(EntityType.RABBIT, EntityType.WOLF, EntityType.CAT, EntityType.OCELOT, EntityType.FOX, EntityType.PARROT, EntityType.HORSE, EntityType.DONKEY,
                    EntityType.MULE, EntityType.SKELETON_HORSE, EntityType.ZOMBIE_HORSE, EntityType.LLAMA, EntityType.TRADER_LLAMA, EntityType.TURTLE, EntityType.BEE, EntityType.PANDA,
                    EntityType.STRIDER, EntityType.FROG)) {
                tests.add(one("walks" + type.toShortString().replace("_", "") + by, test -> walks(test, rust, type)));
            }
            tests.add(one("abatflutters" + by, test -> flutters(test, rust)));
            tests.add(one("arabbitrunsfromawolf" + by, test -> shies(test, rust)));
            tests.add(one("atamewolfcomestoitsowner" + by, test -> follows(test, rust, EntityType.WOLF, false)));
            tests.add(one("atamecatcomestoitsowner" + by, test -> follows(test, rust, EntityType.CAT, false)));
            tests.add(one("atameparrotcomestoitsowner" + by, test -> follows(test, rust, EntityType.PARROT, false)));
            tests.add(one("asittingwolfstays" + by, test -> follows(test, rust, EntityType.WOLF, true)));
            tests.add(one("awolfleftfarbehindteleports" + by, test -> teleports(test, rust)));
            tests.add(one("awolfdefendsitsowner" + by, test -> defends(test, rust)));
            tests.add(one("aparrotlandsonashoulder" + by, test -> perches(test, rust)));
            tests.add(one("atamecatsitsonachest" + by, test -> settles(test, rust)));
            tests.add(one("acatcurlsupbyitssleepingowner" + by, test -> curlsUp(test, rust)));
            tests.add(one("anocelothuntsachicken" + by, test -> hunts(test, rust, EntityType.OCELOT)));
            tests.add(one("afoxhuntsachicken" + by, test -> hunts(test, rust, EntityType.FOX)));
            tests.add(one("afoxcarrieswhatitfinds" + by, test -> carries(test, rust)));
            if (rust) tests.add(one("afoxpouncesonachicken" + by, PortTests::pounces));
            tests.add(one("allamaspitsback" + by, test -> spits(test, rust)));
            tests.add(one("allamafollowsthecaravan" + by, test -> caravan(test, rust)));
            tests.add(one("afoxpicksberries" + by, test -> picks(test, rust)));
            tests.add(one("ahorseistempted" + by, test -> tempted(test, rust, EntityType.HORSE, Items.GOLDEN_CARROT)));
            tests.add(one("allamaistempted" + by, test -> tempted(test, rust, EntityType.LLAMA, Items.HAY_BLOCK)));
            tests.add(one("apandaistempted" + by, test -> tempted(test, rust, EntityType.PANDA, Items.BAMBOO)));
            tests.add(one("aturtleistempted" + by, test -> tempted(test, rust, EntityType.TURTLE, Items.SEAGRASS)));
            tests.add(one("afrogistempted" + by, test -> tempted(test, rust, EntityType.FROG, Items.SLIME_BALL)));
            tests.add(one("abeetakesapollenhome" + by, test -> hive(test, rust)));
            tests.add(one("achickenjockeyrides" + by, test -> jockey(test, rust)));
            tests.add(one("apiglinputsongold" + by, test -> dresses(test, rust)));
            tests.add(one("apiglinfleeszombified" + by, test -> shuns(test, rust)));
            tests.add(one("asittingcamelgetsup" + by, test -> rises(test, rust)));
            tests.add(one("anarmadillorollsup" + by, test -> curls(test, rust)));
            tests.add(one("apolarbearguardsitscub" + by, test -> guards(test, rust)));
        }
        for (boolean rust : new boolean[] {true, false}) {
            String by = rust ? "byrust" : "byvanilla";
            for (var type : List.of(EntityType.RABBIT, EntityType.WOLF, EntityType.CAT, EntityType.FOX, EntityType.HORSE, EntityType.LLAMA, EntityType.BEE)) {
                tests.add(one("twobreed" + type.toShortString() + by, test -> breeds(test, rust, type)));
            }
            tests.add(one("aturtlelaysathome" + by, test -> lays(test, rust)));
            tests.add(one("anangrybeestings" + by, test -> stings(test, rust)));
            // Twice the time: whether the game's goal gets round to its 400 ticks on a flower is chance.
            tests.add(new TestFunction("abeegathersnectar" + by, "abeegathersnectar" + by, RealHumanCraft.ID + ":empty", 3200, 0, true, test -> gathers(test, rust)));
            tests.add(one("awolfistamedandbegs" + by, test -> begs(test, rust)));
        }
        for (boolean rust : new boolean[] {true, false}) {
            String by = rust ? "byrust" : "byvanilla";
            for (var type : List.of(EntityType.COD, EntityType.SALMON, EntityType.PUFFERFISH, EntityType.TROPICAL_FISH, EntityType.TADPOLE, EntityType.SQUID,
                    EntityType.GLOW_SQUID, EntityType.DOLPHIN, EntityType.AXOLOTL, EntityType.GUARDIAN, EntityType.ELDER_GUARDIAN)) {
                String name = type.toShortString().replace("_", "");
                // An elder sets out once in 400 ticks, and half its draws miss so small a tank.
                int limit = type == EntityType.ELDER_GUARDIAN ? 6000 : 3000;
                tests.add(new TestFunction("swims" + name + by, "swims" + name + by, RealHumanCraft.ID + ":empty", limit + 200, 0, true, test -> roams(test, rust, type, limit)));
            }
            tests.add(one("acodfleesaplayer" + by, test -> keepsAway(test, rust)));
            tests.add(one("acodflopsondryland" + by, test -> flops(test, rust)));
            tests.add(one("asquidjetsfromwhohurtit" + by, test -> jets(test, rust)));
            tests.add(one("apufferfishpuffs" + by, test -> puffs(test, rust)));
            tests.add(new TestFunction("adolphinbitesback" + by, "adolphinbitesback" + by, RealHumanCraft.ID + ":empty", 3200, 0, true, test -> bitesBack(test, rust)));
            tests.add(one("aguardianburnsasquid" + by, test -> beams(test, rust, EntityType.GUARDIAN)));
            tests.add(one("anelderguardianburnsasquid" + by, test -> beams(test, rust, EntityType.ELDER_GUARDIAN)));
            tests.add(one("atadpoleistempted" + by, test -> follows(test, rust)));
            tests.add(one("codschool" + by, test -> schools(test, rust)));
        }
        for (boolean rust : new boolean[] {true, false}) {
            String by = rust ? "byrust" : "byvanilla";
            tests.add(one("awithershootsfromabove" + by, test -> shoots(test, rust, false)));
            tests.add(one("apoweredwithercomesdown" + by, test -> shoots(test, rust, true)));
            tests.add(one("awitherchargesfirst" + by, test -> charges(test, rust)));
            tests.add(one("awitherturnsonwhohurtit" + by, test -> turns(test, rust)));
        }
        tests.add(one("awitherswitchedmidfight", test -> witherSwitches(test)));
        tests.add(one("awitherstaysrustsafterafailure", test -> witherFails(test)));
        tests.add(one("adragonfindsthesameway", test -> ringRoutes(test)));
        tests.add(one("aguardianswitchedandback", test -> guardianSwitches(test)));
        tests.add(one("awolfswitchedonitsway", test -> switches(test)));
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

    private static void pass(GameTestHelper test, Mob z, boolean rust) {
        onRust(test, z, rust);
        restore(z.getType());
    }

    /** Sent across the trough, round a wall (or over lava, a strider): the same order, the walk Rust's or the game's. */
    private static void walks(GameTestHelper test, boolean rust, EntityType<? extends Mob> type) {
        var arena = AiTests.Arena.build(test, (level, from) -> {
            if (type == EntityType.STRIDER) ServerTests.place(level, from, 5, -1, -3, 5, -1, 3, Blocks.LAVA.defaultBlockState());
            else ServerTests.place(level, from, 5, 0, -3, 5, 1, 1, Blocks.STONE.defaultBlockState());
        });
        var z = mob(test, arena, type, 0, -2, rust);
        var to = arena.at(10, 0, -2);
        arena.until(test, 1200, tick -> {
            // Its own whims would lead it off: told again now and then.
            if (tick % 30 == 3) z.getNavigation().moveTo(to.x, to.y, to.z, 1.2);
            if (tick == 3) test.assertTrue(RustAi.leads(z) == rust, "led " + RustAi.leads(z));
            // A strider off its lava wants straight back: over the far side of it is enough.
            boolean done = type == EntityType.STRIDER ? z.getX() - arena.from().getX() > 6.5
                    : z.position().multiply(1, 0, 1).distanceTo(to.multiply(1, 0, 1)) < 2.2;
            if (done) pass(test, z, rust);
            return done;
        }, () -> "at " + z.position().subtract(arena.at(0, 0, 0)) + " path " + z.getNavigation().getPath() + ServerTests.where(z));
    }

    private static void flutters(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var bat = mob(test, arena, EntityType.BAT, 4, 0, rust);
        var start = arena.at(4, 0, 0);
        arena.until(test, 400, tick -> {
            if (tick == 3) {
                bat.setResting(false);
                test.assertTrue(RustAi.leads(bat) == rust, "led " + RustAi.leads(bat));
            }
            boolean done = bat.position().distanceTo(start) > 3;
            if (done) pass(test, bat, rust);
            return done;
        }, () -> "at " + bat.position().subtract(start) + ServerTests.where(bat));
    }

    private static void shies(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var rabbit = mob(test, arena, EntityType.RABBIT, 3, 0, rust);
        var wolf = test.spawnWithNoFreeWill(EntityType.WOLF, 1, 1, 1);
        wolf.setPos(arena.at(0, 0, 0));
        arena.until(test, 900, tick -> {
            boolean done = rabbit.distanceTo(wolf) > 6;
            if (done) {
                pass(test, rabbit, rust);
            }
            return done;
        }, () -> "apart " + rabbit.distanceTo(wolf) + ServerTests.where(rabbit));
    }

    private static <T extends net.minecraft.world.entity.TamableAnimal> T tame(GameTestHelper test, AiTests.Arena arena, EntityType<T> type, int x, int z, boolean rust, net.minecraft.world.entity.player.Player owner) {
        var pet = mob(test, arena, type, x, z, rust);
        pet.setTame(true, true);
        pet.setOwnerUUID(owner.getUUID());
        return pet;
    }

    private static void follows(GameTestHelper test, boolean rust, EntityType<? extends net.minecraft.world.entity.TamableAnimal> type, boolean sits) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var player = AiTests.player(test, arena, 11, 0);
        var pet = tame(test, arena, type, 0, 0, rust, player);
        pet.setOrderedToSit(sits);
        arena.until(test, sits ? 200 : 900, tick -> {
            if (sits && tick < 200) {
                test.assertTrue(pet.distanceTo(player) > 9, "came though told to sit");
                return false;
            }
            boolean done = sits ? pet.isInSittingPose() : pet.distanceTo(player) < 6;
            if (done) {
                test.assertTrue(pet.isTame() && player.getUUID().equals(pet.getOwnerUUID()), "owner lost");
                pass(test, pet, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "apart " + pet.distanceTo(player) + " sitting " + pet.isInSittingPose() + ServerTests.where(pet);
        });
    }

    private static void bed(AiTests.Arena arena, int x) {
        var foot = net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState()
                .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.EAST);
        // No updates between the halves, or the first one falls apart.
        arena.level().setBlock(arena.from().offset(x, 0, 0), foot, 18);
        arena.level().setBlock(arena.from().offset(x + 1, 0, 0), foot.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 18);
    }

    private static void settles(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        arena.level().setBlock(arena.from().offset(5, 0, 0), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
        var player = AiTests.player(test, arena, 0, 2);
        var cat = tame(test, arena, EntityType.CAT, 1, 0, rust, player);
        arena.until(test, 1500, tick -> {
            boolean done = cat.isInSittingPose() && cat.getY() > arena.from().getY() + 0.3;
            if (done) {
                pass(test, cat, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "sitting " + cat.isInSittingPose() + ServerTests.where(cat);
        });
    }

    private static void curlsUp(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        bed(arena, 5);
        var player = AiTests.player(test, arena, 6, 0);
        player.startSleeping(arena.from().offset(6, 0, 0));
        var cat = tame(test, arena, EntityType.CAT, 1, 0, rust, player);
        arena.until(test, 900, tick -> {
            // Another test may have made it day, and then the sleeper gets up.
            if (!player.isSleeping()) player.startSleeping(arena.from().offset(6, 0, 0));
            boolean done = cat.isRelaxStateOne() || cat.isLying() && cat.distanceTo(player) < 2;
            if (done) {
                pass(test, cat, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "lying " + cat.isLying() + " apart " + cat.distanceTo(player) + ServerTests.where(cat);
        });
    }

    private static void spits(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var llama = mob(test, arena, EntityType.LLAMA, 0, 0, rust);
        var husk = test.spawnWithNoFreeWill(EntityType.HUSK, 1, 1, 1);
        husk.setPos(arena.at(6, 0, 0));
        husk.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, -1, 4));
        arena.until(test, 900, tick -> {
            // A spit may miss: each blow earns another.
            if (tick % 100 == 5) llama.hurt(arena.level().damageSources().mobAttack(husk), 0.1f);
            boolean done = husk.getLastHurtByMob() == llama;
            if (done) pass(test, llama, rust);
            return done;
        }, () -> "not spat at, target " + llama.getTarget() + ServerTests.where(llama));
    }

    private static void caravan(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var player = AiTests.player(test, arena, 9, 0);
        var first = mob(test, arena, EntityType.LLAMA, 8, 0, rust);
        first.setLeashedTo(player, true);
        var second = mob(test, arena, EntityType.LLAMA, 2, 0, rust);
        arena.until(test, 900, tick -> {
            boolean done = second.inCaravan() && second.distanceTo(first) < 4;
            if (done) {
                pass(test, second, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "apart " + second.distanceTo(first) + " in line " + second.inCaravan() + ServerTests.where(second);
        });
    }

    private static void picks(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {
            ServerTests.place(level, from, 7, -1, 0, 7, -1, 0, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
            ServerTests.place(level, from, 7, 0, 0, 7, 0, 0, net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 3));
        });
        var fox = mob(test, arena, EntityType.FOX, 1, 0, rust);
        arena.until(test, 1500, tick -> {
            // No hunting: other tests' chickens are within reach through the walls.
            fox.setTarget(null);
            // The bush, not its mouth: after 600 ticks a fox eats what it picks at once.
            var bush = arena.level().getBlockState(arena.from().offset(7, 0, 0));
            boolean done = bush.is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH) && bush.getValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE) == 1;
            if (done) pass(test, fox, rust);
            return done;
        }, () -> "holds " + fox.getMainHandItem() + " at " + fox.position().subtract(arena.at(0, 0, 0)) + ", target " + fox.getTarget() + ServerTests.where(fox));
    }

    private static void teleports(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var player = AiTests.player(test, arena, 11, 3);
        var wolf = tame(test, arena, EntityType.WOLF, -1, -3, rust, player);
        arena.until(test, 40, tick -> {
            // Further than twelve: no walk is that quick.
            boolean done = wolf.distanceTo(player) < 5;
            if (done) {
                pass(test, wolf, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "apart " + wolf.distanceTo(player) + ServerTests.where(wolf);
        });
    }

    private static void defends(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var player = AiTests.player(test, arena, 1, 2);
        var wolf = tame(test, arena, EntityType.WOLF, 0, 0, rust, player);
        var foe = arena.foe(test, 8, 0);
        arena.until(test, 600, tick -> {
            if (tick == 5) player.setLastHurtByMob(foe);
            boolean done = foe.getLastHurtByMob() == wolf;
            if (done) {
                pass(test, wolf, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "target " + wolf.getTarget() + ServerTests.where(wolf);
        });
    }

    private static void perches(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var player = AiTests.player(test, arena, 5, 0);
        var parrot = tame(test, arena, EntityType.PARROT, 1, 0, rust, player);
        arena.until(test, 1500, tick -> {
            // A player on the ground takes it up; the mock one is not ticked.
            player.setOnGround(true);
            // The goal only sits where the two already touch: it is set down by the owner, who has to stand to take it.
            if (tick > 200 && tick % 20 == 0) parrot.setPos(player.position());
            boolean done = !player.getShoulderEntityLeft().isEmpty() || !player.getShoulderEntityRight().isEmpty();
            if (done) {
                restore(EntityType.PARROT);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "apart " + parrot.distanceTo(player) + " removed " + parrot.isRemoved() + " may sit " + parrot.canSitOnShoulder() + " owner " + (parrot.getOwner() == player) + " goals "
                    + parrot.goalSelector.getAvailableGoals().stream().filter(g -> g.isRunning()).map(g -> g.getGoal().getClass().getSimpleName()).toList() + ServerTests.where(parrot);
        });
    }

    private static void hunts(GameTestHelper test, boolean rust, EntityType<? extends Mob> type) {
        // A pouncing fox clears the walls, and the trough hangs high up.
        var arena = AiTests.Arena.build(test, PortTests::lid);
        var hunter = mob(test, arena, type, 0, 0, rust);
        var prey = test.spawnWithNoFreeWill(EntityType.CHICKEN, 1, 1, 1);
        prey.setPos(arena.at(8, 0, 0));
        prey.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, -1, 4));
        arena.until(test, 1200, tick -> {
            // A fox is only given its taste for chickens when it spawns in the world.
            if (type == EntityType.FOX && tick % 100 == 3) hunter.setTarget(prey);
            boolean done = prey.getLastHurtByMob() == hunter;
            if (done) pass(test, hunter, rust);
            return done;
        }, () -> "apart " + hunter.distanceTo(prey) + ", target " + hunter.getTarget() + ServerTests.where(hunter));
    }

    /** With an untrusted player eight blocks behind it, a fox still creeps up on its prey, pounces and bites it in the leap. */
    private static void pounces(GameTestHelper test) {
        // The trough is drawn out backwards for the player, and left open: a lid is in the way of a pounce.
        var arena = AiTests.Arena.build(test, (level, from) -> {
            ServerTests.place(level, from, -10, -1, -2, -2, 2, 2, Blocks.STONE.defaultBlockState());
            ServerTests.place(level, from, -9, 0, -1, -2, 2, 1, Blocks.AIR.defaultBlockState());
        });
        var fox = mob(test, arena, EntityType.FOX, 0, 0, true);
        var player = AiTests.player(test, arena, -8, 0);
        var prey = test.spawnWithNoFreeWill(EntityType.CHICKEN, 1, 1, 1);
        prey.setPos(arena.at(10, 0, 0));
        prey.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, -1, 4));
        boolean[] crouched = {false};
        arena.until(test, 1200, tick -> {
            if (tick % 100 == 3 && fox.getTarget() == null) fox.setTarget(prey);
            crouched[0] |= fox.isCrouching();
            if (prey.getLastHurtByMob() != fox) return false;
            test.assertTrue(crouched[0] && fox.isPouncing(), "bitten without a pounce, crouched " + crouched[0]);
            AiTests.gone(arena, player);
            ServerTests.place(arena.level(), arena.from(), -10, -1, -2, -3, 2, 2, Blocks.AIR.defaultBlockState());
            pass(test, fox, true);
            return true;
        }, () -> {
            AiTests.gone(arena, player);
            return "crouched " + crouched[0] + ", apart " + fox.distanceTo(prey) + ", target " + fox.getTarget() + ServerTests.where(fox);
        });
    }

    private static void carries(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var fox = mob(test, arena, EntityType.FOX, 0, 0, rust);
        fox.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        fox.setCanPickUpLoot(true);
        var box = new AABB(arena.from()).inflate(16);
        arena.until(test, 1200, tick -> {
            if (tick == 3) {
                var at = arena.at(8, 0, 0);
                arena.level().addFreshEntity(new ItemEntity(arena.level(), at.x, at.y, at.z, new ItemStack(Items.EMERALD), 0, 0, 0));
            }
            if (tick < 4) return false;
            int lying = arena.level().getEntitiesOfClass(ItemEntity.class, box, e -> e.getItem().is(Items.EMERALD)).size();
            boolean held = fox.getMainHandItem().is(Items.EMERALD);
            test.assertTrue(lying + (held ? 1 : 0) == 1, "emeralds lying " + lying + ", held " + held);
            if (held) pass(test, fox, rust);
            return held;
        }, () -> "at " + fox.position().subtract(arena.at(0, 0, 0)) + ServerTests.where(fox));
    }

    /** A bee with nectar flies to the hive it knows and goes in. */
    private static void hive(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> level.setBlock(from.offset(9, 1, 0), Blocks.BEEHIVE.defaultBlockState(), 3));
        var bee = mob(test, arena, EntityType.BEE, 0, 0, rust);
        var at = arena.from().offset(9, 1, 0);
        var saved = new net.minecraft.nbt.CompoundTag();
        arena.until(test, 1200, tick -> {
            if (tick == 3) {
                bee.addAdditionalSaveData(saved);
                saved.putBoolean("HasNectar", true);
                saved.put("hive_pos", net.minecraft.nbt.NbtUtils.writeBlockPos(at));
                bee.readAdditionalSaveData(saved);
            }
            boolean done = tick > 3 && arena.level().getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.BeehiveBlockEntity home && home.getOccupantCount() == 1;
            if (done) restore(EntityType.BEE);
            return done;
        }, () -> "at " + bee.position().subtract(arena.at(0, 0, 0)) + " removed " + bee.isRemoved() + ServerTests.where(bee));
    }

    /** The baby zombie's own goals steer its chicken, whose walk is Rust's or the game's. */
    private static void jockey(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var hen = mob(test, arena, EntityType.CHICKEN, 0, 0, rust);
        var rider = mob(test, arena, EntityType.ZOMBIE, 0, 0, true);
        rider.setBaby(true);
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        villager.setPos(arena.at(10, 0, 0));
        villager.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, -1, 4));
        arena.until(test, 900, tick -> {
            if (tick == 3) {
                rider.startRiding(hen, true);
                rider.setTarget(villager);
            }
            boolean done = tick > 10 && hen.distanceTo(villager) < 2.5;
            if (done) {
                test.assertTrue(rider.getVehicle() == hen && RustAi.leads(hen) == rust, "riding " + rider.getVehicle() + ", led " + RustAi.leads(hen));
                restore(EntityType.CHICKEN);
            }
            return done;
        }, () -> "apart " + hen.distanceTo(villager) + " riding " + rider.getVehicle() + ServerTests.where(hen));
    }

    private static void dresses(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var piglin = mob(test, arena, EntityType.PIGLIN, 1, 0, rust);
        piglin.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        piglin.setCanPickUpLoot(true);
        var box = new AABB(arena.from()).inflate(16);
        arena.until(test, 900, tick -> {
            if (tick == 3) {
                var at = arena.at(7, 0, 0);
                arena.level().addFreshEntity(new ItemEntity(arena.level(), at.x, at.y, at.z, new ItemStack(Items.GOLDEN_HELMET), 0, 0, 0));
            }
            boolean done = piglin.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET);
            if (done) {
                test.assertTrue(arena.level().getEntitiesOfClass(ItemEntity.class, box, e -> e.getItem().is(Items.GOLDEN_HELMET)).isEmpty(), "doubled");
                pass(test, piglin, rust);
            }
            return done;
        }, () -> "wears " + piglin.getItemBySlot(EquipmentSlot.HEAD) + ", holds " + piglin.getOffhandItem() + ServerTests.where(piglin));
    }

    private static void shuns(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var piglin = mob(test, arena, EntityType.PIGLIN, 3, 0, rust);
        var dead = test.spawnWithNoFreeWill(EntityType.ZOMBIFIED_PIGLIN, 1, 1, 1);
        dead.setPos(arena.at(0, 0, 0));
        // Where it runs to is drawn at random, most of it outside the trough: give it many draws.
        arena.until(test, 1500, tick -> {
            boolean done = piglin.distanceTo(dead) > 7;
            if (done) pass(test, piglin, rust);
            return done;
        }, () -> "apart " + piglin.distanceTo(dead) + " at " + piglin.position().subtract(arena.at(0, 0, 0)) + ServerTests.where(piglin));
    }

    private static void rises(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var camel = mob(test, arena, EntityType.CAMEL, 0, 0, rust);
        var player = AiTests.player(test, arena, 8, 0);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.CACTUS));
        boolean[] sat = {false};
        arena.until(test, 1400, tick -> {
            if (tick == 3) camel.sitDown();
            sat[0] |= camel.isCamelSitting();
            boolean done = sat[0] && !camel.isCamelSitting() && camel.distanceTo(player) < 4.5;
            if (done) {
                pass(test, camel, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "sat " + sat[0] + ", sits " + camel.isCamelSitting() + ", apart " + camel.distanceTo(player) + ServerTests.where(camel);
        });
    }

    private static void curls(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var shell = mob(test, arena, EntityType.ARMADILLO, 3, 0, rust);
        var undead = arena.foe(test, 5, 0);
        arena.until(test, 400, tick -> {
            boolean done = shell.isScared();
            if (done) pass(test, shell, rust);
            return done;
        }, () -> "state " + shell.getState() + " apart " + shell.distanceTo(undead) + ServerTests.where(shell));
    }

    private static void guards(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var bear = mob(test, arena, EntityType.POLAR_BEAR, 4, 0, rust);
        var cub = test.spawnWithNoFreeWill(EntityType.POLAR_BEAR, 1, 1, 1);
        cub.setPos(arena.at(2, 0, 0));
        cub.setBaby(true);
        var player = AiTests.player(test, arena, 9, 0);
        arena.until(test, 400, tick -> {
            // It stops short of striking: a mock player cannot be sent what its wounds would bring.
            boolean done = bear.getTarget() == player;
            if (done) {
                pass(test, bear, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "target " + bear.getTarget() + ServerTests.where(bear);
        });
    }

    /** Over to the game's own and back while it walks to its owner: still tame, still the same owner, and it gets there. */
    private static void switches(GameTestHelper test) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var player = AiTests.player(test, arena, 11, 0);
        var wolf = tame(test, arena, EntityType.WOLF, 0, 0, true, player);
        int[] goals = {0};
        boolean[] went = {false};
        arena.until(test, 900, tick -> {
            if (tick == 3) goals[0] = wolf.goalSelector.getAvailableGoals().size();
            if (tick == 20) {
                ServerConfig.RUST_AI_VANILLA.set(List.of(RustAi.id(EntityType.WOLF)));
                RustAi.sync();
                went[0] = !RustAi.runs(wolf);
            }
            if (tick == 30) {
                restore(EntityType.WOLF);
                RustAi.sync();
            }
            boolean done = tick > 30 && wolf.distanceTo(player) < 4;
            if (done) {
                test.assertTrue(went[0] && RustAi.leads(wolf) && wolf.isTame() && player.getUUID().equals(wolf.getOwnerUUID())
                        && wolf.goalSelector.getAvailableGoals().size() == goals[0], "went " + went[0] + " goals " + wolf.goalSelector.getAvailableGoals().size() + " of " + goals[0]);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "apart " + wolf.distanceTo(player) + ServerTests.where(wolf);
        });
    }

    private static <T extends net.minecraft.world.entity.animal.Animal> void breeds(GameTestHelper test, boolean rust, EntityType<T> type) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var owner = AiTests.player(test, arena, 5, 2);
        var pair = List.of(mob(test, arena, type, 2, 0, rust), mob(test, arena, type, 7, 0, rust));
        for (var one : pair) {
            // A llama with no strength, which only a spawn gives, cannot breed at all.
            one.finalizeSpawn(arena.level(), arena.level().getCurrentDifficultyAt(one.blockPosition()), net.minecraft.world.entity.MobSpawnType.COMMAND, null);
            one.setBaby(false);
            // With no owner about, a tame animal sits and will not breed.
            if (one instanceof net.minecraft.world.entity.TamableAnimal pet) {
                pet.setTame(true, true);
                pet.setOwnerUUID(owner.getUUID());
            }
            if (one instanceof net.minecraft.world.entity.animal.horse.AbstractHorse horse) horse.setTamed(true);
        }
        var box = new AABB(arena.from()).inflate(16, 4, 8);
        arena.until(test, 1200, tick -> {
            if (tick == 3) pair.forEach(a -> a.setInLove(null));
            boolean done = !arena.level().getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, box, a -> a.getType() == type && a.isBaby()).isEmpty();
            if (done) {
                pass(test, pair.get(0), rust);
                AiTests.gone(arena, owner);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, owner);
            return "apart " + pair.get(0).distanceTo(pair.get(1)) + " in love " + pair.get(0).isInLove() + ServerTests.where(pair.get(0));
        });
    }

    /** With an egg, a turtle goes to its home sand and lays there. */
    private static void lays(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> ServerTests.place(level, from, 7, -1, -3, 11, -1, 3, Blocks.SAND.defaultBlockState()));
        var turtle = mob(test, arena, EntityType.TURTLE, 6, 0, rust);
        // Home is the nearest sand: elsewhere, going home and going to the sand pull it two ways.
        var home = arena.from().offset(7, 0, 0);
        var saved = new net.minecraft.nbt.CompoundTag();
        arena.until(test, 1500, tick -> {
            if (tick == 3) {
                turtle.addAdditionalSaveData(saved);
                saved.putBoolean("HasEgg", true);
                saved.putInt("HomePosX", home.getX());
                saved.putInt("HomePosY", home.getY());
                saved.putInt("HomePosZ", home.getZ());
                turtle.readAdditionalSaveData(saved);
            }
            boolean done = BlockPos.betweenClosedStream(arena.from().offset(-1, 0, -3), arena.from().offset(11, 0, 3)).anyMatch(at -> arena.level().getBlockState(at).is(Blocks.TURTLE_EGG));
            if (done) pass(test, turtle, rust);
            return done;
        }, () -> "egg " + turtle.hasEgg() + " laying " + turtle.isLayingEgg() + " water " + turtle.isInWater() + " goals " + turtle.goalSelector.getAvailableGoals().stream().filter(g -> g.isRunning()).map(g -> g.getGoal().getClass().getSimpleName()).toList() + " under " + turtle.getBlockStateOn() + " at " + turtle.position().subtract(arena.at(0, 0, 0)) + ServerTests.where(turtle));
    }

    private static void stings(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var bee = mob(test, arena, EntityType.BEE, 0, 0, rust);
        var foe = arena.foe(test, 8, 0);
        arena.until(test, 600, tick -> {
            if (tick == 5) bee.hurt(arena.level().damageSources().mobAttack(foe), 1);
            boolean done = bee.hasStung();
            if (done) pass(test, bee, rust);
            return done;
        }, () -> "apart " + bee.distanceTo(foe) + " target " + bee.getTarget() + ServerTests.where(bee));
    }

    /** The trough full of water, with glass over it. */
    private static AiTests.Arena tank(GameTestHelper test) {
        return AiTests.Arena.build(test, (level, from) -> {
            lid(level, from);
            ServerTests.place(level, from, -1, 0, -3, 11, 2, 3, Blocks.WATER.defaultBlockState());
        });
    }

    /** Left to itself it gets about, and stays in the water. */
    private static <T extends Mob> void roams(GameTestHelper test, boolean rust, EntityType<T> type, int limit) {
        var arena = tank(test);
        var z = mob(test, arena, type, 5, 0, rust);
        var start = arena.at(5, 0, 0);
        arena.until(test, limit, tick -> {
            if (tick == 5) test.assertTrue(RustAi.runs(z) == rust, "on Rust " + RustAi.runs(z));
            boolean done = tick > 5 && z.position().distanceTo(start) > 2.5;
            if (done) {
                test.assertTrue(z.isAlive() && z.isInWater(), "in water " + z.isInWater());
                pass(test, z, rust);
            }
            return done;
        }, () -> "moved " + z.position().subtract(start) + ServerTests.where(z));
    }

    private static void keepsAway(GameTestHelper test, boolean rust) {
        var arena = tank(test);
        var fish = mob(test, arena, EntityType.COD, 3, 0, rust);
        var player = AiTests.player(test, arena, 0, 0);
        arena.until(test, 900, tick -> {
            boolean done = fish.distanceTo(player) > 6;
            if (done) {
                pass(test, fish, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "apart " + fish.distanceTo(player) + ServerTests.where(fish);
        });
    }

    private static void flops(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var fish = mob(test, arena, EntityType.COD, 3, 0, rust);
        var start = arena.at(3, 0, 0);
        arena.until(test, 200, tick -> {
            boolean done = tick > 20 && fish.getY() > start.y + 0.2;
            if (done) pass(test, fish, rust);
            return done;
        }, () -> "at " + fish.position().subtract(start) + ServerTests.where(fish));
    }

    private static void jets(GameTestHelper test, boolean rust) {
        var arena = tank(test);
        var squid = mob(test, arena, EntityType.SQUID, 2, 0, rust);
        var foe = arena.foe(test, 0, 0);
        arena.until(test, 400, tick -> {
            // Hurt anew while near, as it forgets.
            if (tick % 40 == 5 && squid.distanceTo(foe) < 5) squid.setLastHurtByMob(foe);
            boolean done = squid.distanceTo(foe) > 5;
            if (done) pass(test, squid, rust);
            return done;
        }, () -> "apart " + squid.distanceTo(foe) + ServerTests.where(squid));
    }

    private static void puffs(GameTestHelper test, boolean rust) {
        var arena = tank(test);
        var fish = mob(test, arena, EntityType.PUFFERFISH, 5, 0, rust);
        var foe = arena.foe(test, 5, 0);
        arena.until(test, 300, tick -> {
            var at = fish.position();
            foe.setPos(at.x + 1, at.y, at.z);
            boolean done = fish.getPuffState() > 0;
            if (done) pass(test, fish, rust);
            return done;
        }, () -> "puff " + fish.getPuffState() + ServerTests.where(fish));
    }

    private static void bitesBack(GameTestHelper test, boolean rust) {
        var arena = tank(test);
        var dolphin = mob(test, arena, EntityType.DOLPHIN, 0, 0, rust);
        // A squid: a husk left under water turns into a zombie, another mob altogether.
        var foe = test.spawnWithNoFreeWill(EntityType.SQUID, 1, 1, 1);
        // Close by: swimming about outranks biting, so a long chase may take the game's own for ever.
        foe.setPos(arena.at(2, 0, 0));
        arena.until(test, 3000, tick -> {
            // The game's own loses track of it now and then: struck again.
            if (tick % 300 == 5 && dolphin.getTarget() == null) dolphin.hurt(arena.level().damageSources().mobAttack(foe), 1);
            boolean done = foe.getLastHurtByMob() == dolphin;
            if (done) pass(test, dolphin, rust);
            return done;
        }, () -> "apart " + dolphin.distanceTo(foe) + " target " + dolphin.getTarget() + ServerTests.where(dolphin));
    }

    private static <T extends Mob> void beams(GameTestHelper test, boolean rust, EntityType<T> type) {
        var arena = tank(test);
        var guardian = mob(test, arena, type, 0, 0, rust);
        var prey = test.spawnWithNoFreeWill(EntityType.SQUID, 1, 1, 1);
        prey.setPos(arena.at(8, 0, 0));
        arena.until(test, 900, tick -> {
            boolean done = prey.getLastHurtByMob() == guardian;
            if (done) pass(test, guardian, rust);
            return done;
        }, () -> "apart " + guardian.distanceTo(prey) + " target " + guardian.getTarget() + ServerTests.where(guardian));
    }

    private static void follows(GameTestHelper test, boolean rust) {
        var arena = tank(test);
        var tadpole = mob(test, arena, EntityType.TADPOLE, 0, 0, rust);
        var player = AiTests.player(test, arena, 7, 0);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.SLIME_BALL));
        arena.until(test, 1500, tick -> {
            // A tadpole weaves about rather than swimming straight, the game's own too.
            boolean done = tadpole.distanceTo(player) < 3.5;
            if (done) {
                pass(test, tadpole, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "apart " + tadpole.distanceTo(player) + ServerTests.where(tadpole);
        });
    }

    private static void schools(GameTestHelper test, boolean rust) {
        var arena = tank(test);
        var one = mob(test, arena, EntityType.COD, 2, 0, rust);
        var two = mob(test, arena, EntityType.COD, 7, 0, rust);
        arena.until(test, 1200, tick -> {
            boolean done = (one.isFollower() || two.isFollower()) && one.distanceTo(two) < 2.5;
            if (done) pass(test, one, rust);
            return done;
        }, () -> "apart " + one.distanceTo(two) + " following " + one.isFollower() + " " + two.isFollower() + ServerTests.where(one));
    }

    /** To the game's own and back: every goal is there again, and it still gets about. */
    private static void guardianSwitches(GameTestHelper test) {
        var arena = tank(test);
        var z = mob(test, arena, EntityType.GUARDIAN, 5, 0, true);
        int[] goals = {0};
        arena.until(test, 400, tick -> {
            if (tick == 2) goals[0] = z.goalSelector.getAvailableGoals().size();
            if (tick == 10) {
                int led = z.goalSelector.getAvailableGoals().size();
                ServerConfig.RUST_AI_VANILLA.set(List.of(RustAi.id(EntityType.GUARDIAN)));
                RustAi.sync();
                test.assertTrue(!RustAi.runs(z) && z.goalSelector.getAvailableGoals().size() == led + 2, "vanilla goals " + z.goalSelector.getAvailableGoals().size() + " after " + led);
                int all = z.goalSelector.getAvailableGoals().size();
                restore(EntityType.GUARDIAN);
                RustAi.sync();
                test.assertTrue(RustAi.leads(z) && z.goalSelector.getAvailableGoals().size() == led, "led again " + z.goalSelector.getAvailableGoals().size() + " of " + all);
                return true;
            }
            return false;
        }, () -> "goals " + goals[0]);
    }

    private static void lid(net.minecraft.server.level.ServerLevel level, BlockPos from) {
        ServerTests.place(level, from, -1, 3, -3, 11, 3, 3, Blocks.GLASS.defaultBlockState());
    }

    private static void gathers(GameTestHelper test, boolean rust) {
        // A lid and flowers all over: a bee that flies off over the walls may never come by one again.
        var arena = AiTests.Arena.build(test, (level, from) -> {
            lid(level, from);
            ServerTests.place(level, from, -1, 0, -3, 11, 0, 3, Blocks.POPPY.defaultBlockState());
        });
        var bee = mob(test, arena, EntityType.BEE, 0, 0, rust);
        arena.until(test, 3000, tick -> {
            boolean done = bee.hasNectar();
            if (done) pass(test, bee, rust);
            return done;
        }, () -> "at " + bee.position().subtract(arena.at(0, 0, 0)) + ServerTests.where(bee));
    }

    private static void begs(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var player = AiTests.player(test, arena, 4, 0);
        var wolf = mob(test, arena, EntityType.WOLF, 1, 0, rust);
        arena.until(test, 1200, tick -> {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.BONE, 64));
            // A bone tames it one time in three.
            if (!wolf.isTame() && tick % 10 == 0) wolf.mobInteract(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            boolean done = wolf.isTame() && wolf.isOwnedBy(player) && wolf.isInterested();
            if (done) {
                pass(test, wolf, rust);
                AiTests.gone(arena, player);
            }
            return done;
        }, () -> {
            AiTests.gone(arena, player);
            return "tame " + wolf.isTame() + " interested " + wolf.isInterested() + ServerTests.where(wolf);
        });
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
            return "apart " + beast.distanceTo(player) + " walk " + beast.getNavigation().getPath() + ServerTests.where(beast);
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

    private record Skull(long at, boolean middle, boolean dangerous) {}

    /** Takes the wither's skulls out of the world as they are thrown, so that nothing is blown up. */
    private static java.util.function.Consumer<EntityJoinLevelEvent> skulls(WitherBoss wither, List<Skull> thrown) {
        java.util.function.Consumer<EntityJoinLevelEvent> listener = e -> {
            if (!(e.getEntity() instanceof WitherSkull skull) || skull.getOwner() != wither) return;
            // The middle head is 3 up, the others 2.2.
            thrown.add(new Skull(wither.level().getGameTime(), skull.getY() - wither.getY() > 2.6, skull.isDangerous()));
            e.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, listener);
        return listener;
    }

    private static Pig prey(GameTestHelper test, AiTests.Arena arena, int x, int z) {
        var pig = test.spawnWithNoFreeWill(EntityType.PIG, 1, 1, 1);
        pig.setPos(arena.at(x, 0, z));
        return pig;
    }

    private static WitherBoss wither(GameTestHelper test, AiTests.Arena arena, boolean rust) {
        return mob(test, arena, EntityType.WITHER, 1, 0, rust);
    }

    private static void done(java.util.function.Consumer<EntityJoinLevelEvent> listener, Runnable rest) {
        NeoForge.EVENT_BUS.unregister(listener);
        restore(EntityType.WITHER);
        rest.run();
    }

    /** The middle head every 40 ticks, the others when they will; up to 5 above its prey, level with it once powered. */
    private static void shoots(GameTestHelper test, boolean rust, boolean powered) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var wither = wither(test, arena, rust);
        var pig = prey(test, arena, 8, 0);
        List<Skull> thrown = new ArrayList<>();
        var listener = skulls(wither, thrown);
        arena.run(test, tick -> {
            // Its body says how hurt it is, not its health points; healed again each time, as its own healing would.
            if (powered) {
                var state = Injuries.copy(Injuries.of(wither));
                state.put("brain", 0.6f);
                wither.setData(Injuries.STATE, state);
                Vitals.live(List.of(wither), 0, 0, Vitals.NOTHING);
                if (tick > 5) test.assertTrue(wither.isPowered(), "not powered");
            }
            return tick >= 220;
        }, () -> done(listener, () -> {
            var middle = thrown.stream().filter(Skull::middle).map(Skull::at).toList();
            test.assertTrue(middle.size() >= 4, "middle head " + middle);
            for (int i = 1; i < middle.size(); i++) test.assertTrue(middle.get(i) - middle.get(i - 1) == 40, "middle head " + middle);
            var sides = thrown.stream().filter(s -> !s.middle()).count();
            test.assertTrue(sides >= 4 && sides <= 12, "side heads " + sides);
            double up = wither.getY() - pig.getY(), off = Math.hypot(wither.getX() - pig.getX(), wither.getZ() - pig.getZ());
            test.assertTrue(powered ? up < 2 : up > 3.5 && up < 7, "up " + up);
            test.assertTrue(off < 5, "off " + off);
            test.succeed();
        }));
    }

    /** While it charges it throws nothing; the explosion at the end is left out of the test. */
    private static void charges(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var wither = wither(test, arena, rust);
        prey(test, arena, 8, 0);
        wither.makeInvulnerable();
        List<Skull> thrown = new ArrayList<>();
        var listener = skulls(wither, thrown);
        arena.run(test, tick -> {
            if (tick < 150) return false;
            onRust(test, wither, rust);
            test.assertTrue(thrown.isEmpty() && wither.getInvulnerableTicks() > 0, "thrown " + thrown.size() + ", charging " + wither.getInvulnerableTicks());
            return true;
        }, () -> done(listener, test::succeed));
    }

    /** The undead are its own; the nearest else is its prey until another hurts it. A long idle head throws a blue skull. */
    private static void turns(GameTestHelper test, boolean rust) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var wither = wither(test, arena, rust);
        arena.foe(test, 2, 0);
        var near = prey(test, arena, 5, 0);
        var far = prey(test, arena, 10, 2);
        List<Skull> thrown = new ArrayList<>();
        var listener = skulls(wither, thrown);
        arena.run(test, tick -> {
            if (tick == 20) {
                test.assertTrue(wither.getTarget() == near, "after " + wither.getTarget());
                wither.hurt(wither.damageSources().mobAttack(far), 1);
                ((WitherAccessor) wither).rhc$idle()[0] = 16;
            }
            if (tick == 40) test.assertTrue(wither.getTarget() == far, "hurt by the far one, after " + wither.getTarget());
            if (tick < 100) return false;
            onRust(test, wither, rust);
            var difficulty = wither.level().getDifficulty();
            test.assertTrue(difficulty.getId() < 2 || thrown.stream().anyMatch(Skull::dangerous), "no blue skull on " + difficulty);
            return true;
        }, () -> done(listener, test::succeed));
    }

    /** To vanilla and back in the middle of a fight: the same prey, head timers and other goals, and it goes on shooting. */
    private static void witherSwitches(GameTestHelper test) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var wither = wither(test, arena, true);
        var pig = prey(test, arena, 8, 0);
        List<Skull> thrown = new ArrayList<>();
        var listener = skulls(wither, thrown);
        int[] seen = new int[2];
        arena.run(test, tick -> {
            var timers = ((WitherAccessor) wither).rhc$next();
            if (tick == 60 || tick == 140) {
                boolean rust = tick == 140;
                onRust(test, wither, !rust);
                int next = timers[0];
                seen[rust ? 1 : 0] = thrown.size();
                mob(wither, rust);
                test.assertTrue(wither.getTarget() == pig && timers[0] == next, "switched to " + wither.getTarget() + ", timer " + timers[0] + " was " + next);
                onRust(test, wither, rust);
                int goals = wither.goalSelector.getAvailableGoals().size(), targets = wither.targetSelector.getAvailableGoals().size();
                test.assertTrue(rust ? goals == 5 && targets == 1 : goals == 5 && targets == 2, "goals " + goals + " and " + targets);
            }
            if (tick < 220) return false;
            test.assertTrue(thrown.size() > seen[1] && seen[1] > seen[0] && seen[0] > 0, seen[0] + ", " + seen[1] + ", " + thrown.size());
            return true;
        }, () -> done(listener, test::succeed));
    }

    /** A failed answer costs it a moment, not its mind: still Rust's, and shooting again. */
    private static void witherFails(GameTestHelper test) {
        var arena = AiTests.Arena.build(test, (level, from) -> {});
        var wither = wither(test, arena, true);
        var pig = prey(test, arena, 8, 0);
        List<Skull> thrown = new ArrayList<>();
        var listener = skulls(wither, thrown);
        int[] before = new int[1];
        arena.run(test, tick -> {
            if (tick == 60) {
                before[0] = thrown.size();
                RustAi.BRAINS.get(wither).wither.failing = 10;
            }
            if (tick < 200) return false;
            onRust(test, wither, true);
            test.assertTrue(RustAi.BRAINS.get(wither).wither.failing == 0 && wither.getTarget() == pig, "failing still, or after " + wither.getTarget());
            test.assertTrue(thrown.size() > before[0] + 2, before[0] + " then " + thrown.size());
            return true;
        }, () -> done(listener, test::succeed));
    }

    private static void mob(Mob mob, boolean rust) {
        var vanilla = new ArrayList<String>(ServerConfig.RUST_AI_VANILLA.get());
        vanilla.remove(RustAi.id(mob.getType()));
        if (!rust) vanilla.add(RustAi.id(mob.getType()));
        ServerConfig.RUST_AI_VANILLA.set(vanilla);
        RustAi.sync();
    }

    /** Every pair of the dragon's 24 nodes, with and without crystals: Rust's way is the game's, node for node. */
    private static void ringRoutes(GameTestHelper test) {
        var dragon = test.spawnWithNoFreeWill(EntityType.ENDER_DRAGON, 2, 2, 4);
        dragon.findClosestNode();
        var fight = new EndDragonFight(test.getLevel(), 0, EndDragonFight.Data.DEFAULT);
        var after = new net.minecraft.world.level.pathfinder.Node(3, 90, 3);
        int ways = 0;
        try {
            var crystals = EndDragonFight.class.getDeclaredField("crystalsAlive");
            crystals.setAccessible(true);
            dragon.setDragonFight(fight);
            mob(dragon, true);
            RustAiBoss.failing = 1;
            test.assertTrue(dragon.findPath(12, 16, null) == null && dragon.findPath(12, 16, null) != null && RustAiBoss.routes(dragon), "no way once, then Rust's again");
            for (int alive = 0; alive < 2; alive++) {
                crystals.setInt(fight, alive);
                for (int from = 0; from < 24; from++) {
                    for (int to = 0; to < 24; to++) {
                        var then = (from + to) % 3 == 0 ? after : null;
                        mob(dragon, false);
                        var game = route(dragon.findPath(from, to, then));
                        mob(dragon, true);
                        test.assertTrue(RustAiBoss.routes(dragon), "not Rust's");
                        var rust = route(dragon.findPath(from, to, then));
                        test.assertTrue(game.equals(rust), "from " + from + " to " + to + " with " + alive + ": " + game + " and " + rust);
                        if (!game.isEmpty()) ways++;
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            restore(EntityType.ENDER_DRAGON);
        }
        test.assertTrue(ways > 500, "only " + ways + " ways");
        dragon.discard();
        test.succeed();
    }

    private static List<String> route(net.minecraft.world.level.pathfinder.Path path) {
        List<String> nodes = new ArrayList<>();
        if (path == null) return nodes;
        for (int i = 0; i < path.getNodeCount(); i++) nodes.add(path.getNodePos(i).toShortString());
        nodes.add("to " + path.getTarget().toShortString());
        return nodes;
    }
}
