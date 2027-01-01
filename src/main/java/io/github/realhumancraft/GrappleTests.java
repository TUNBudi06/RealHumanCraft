package io.github.realhumancraft;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Throwing, taking hold, giving up and rope. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class GrappleTests {
    private static final Vec3 THERE = new Vec3(2, 1, 4);

    /** A made-up player 1.3 blocks south of {@code THERE}, looking north at it. */
    private static ServerPlayer player(GameTestHelper test, ItemStack held) {
        var player = ServerTests.person(test);
        var at = test.absoluteVec(THERE.add(0, 0, 1.3));
        player.moveTo(at.x, at.y, at.z, 180, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Mob> T other(GameTestHelper test, EntityType<?> type, float yaw) {
        var mob = ServerTests.facing(test, (EntityType<T>) type);
        var at = test.absoluteVec(THERE);
        mob.moveTo(at.x, at.y, at.z, yaw, 0);
        mob.yBodyRot = mob.yHeadRot = yaw;
        return mob;
    }

    /** How many of an item there are, wherever one could be: exactly one holder. */
    private static int count(GameTestHelper test, ServerPlayer player, LivingEntity body, net.minecraft.world.item.Item item) {
        int n = player.getInventory().countItem(item);
        var around = player.getBoundingBox().inflate(12);
        for (var e : test.getLevel().getEntitiesOfClass(ItemEntity.class, around)) if (e.getItem().is(item)) n++;
        for (var e : test.getLevel().getEntitiesOfClass(Lodged.class, around)) if (e.item().is(item)) n++;
        for (var e : test.getLevel().getEntitiesOfClass(Thrown.class, around)) if (e.item().is(item)) n++;
        for (var s : Stuck.of(body)) if (s.item().is(item)) n++;
        return n;
    }

    @GameTest(template = "empty", batch = "throwing", timeoutTicks = 400)
    public static void aThrownAxeWoundsAndHasOneHolder(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            var thrower = player(test, new ItemStack(Items.IRON_AXE));
            thrower.setXRot(4);
            Throws.toss(thrower, new Throws.Toss(Throws.WIND, 0, 0, 0));
            long from = test.getLevel().getGameTime();
            test.startSequence().thenWaitUntil(() -> test.assertTrue(test.getLevel().getGameTime() - from > Throws.FULL, "winding up"))
                    .thenExecute(() -> Throws.toss(thrower, new Throws.Toss(Throws.THROW, thrower.getYRot(), thrower.getXRot(), 1)))
                    .thenWaitUntil(() -> test.assertTrue(thrower.getMainHandItem().isEmpty() && wounded(villager), "nothing hit: " + Injuries.of(villager) + ", held " + thrower.getMainHandItem() + ", at " + villager.position().subtract(thrower.position())
                            + ", flying " + test.getLevel().getEntitiesOfClass(Thrown.class, thrower.getBoundingBox().inflate(12)).stream().map(t -> t.position().subtract(thrower.position())).toList()))
                    .thenExecute(() -> {
                        test.assertValueEqual(count(test, thrower, villager, Items.IRON_AXE), 1, "axes");
                        villager.discard();
                        test.assertValueEqual(count(test, thrower, villager, Items.IRON_AXE), 1, "axes after the body is gone");
                    }).thenSucceed();
        });
    }

    /** Held a little above the ground, whoever is held is put back each tick: that is no fall. */
    @GameTest(template = "empty", batch = "heldaboveground", timeoutTicks = 1200)
    public static void whoIsHeldAboveTheGroundDoesNotFall(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            // Nobody gets loose.
            Grapple.roll = 0.99f;
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 180);
            var holder = player(test, ItemStack.EMPTY);
            // Both stand a block above the ground here; the mock holder does not fall.
            double height = holder.getY();
            Grapple.grab(holder, villager);
            test.assertTrue(Grapple.occupied(villager), "no hold");
            float[] most = {0};
            int[] held = {0};
            test.onEachTick(() -> {
                if (!Grapple.occupied(villager) || Math.abs(villager.getY() - height) > 0.5) return;
                held[0]++;
                most[0] = Math.max(most[0], villager.fallDistance);
            });
            test.startSequence().thenWaitUntil(() -> test.assertTrue(held[0] >= 20, "held up for only " + held[0] + " ticks")).thenExecute(() -> {
                test.assertTrue(most[0] < 1, "gathered a fall of " + most[0]);
                Grapple.roll = -1;
                Grapple.clear();
                villager.discard();
            }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "choke", timeoutTicks = 1200)
    public static void anArmAcrossTheThroatKnocksOutAndLetsLive(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            Grapple.roll = 0.99f;
            // Their back to the one who takes hold.
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 180);
            var holder = player(test, ItemStack.EMPTY);
            Grapple.grab(holder, villager);
            test.assertTrue(Posture.move(holder) == Posture.LOCK && Grapple.occupied(villager), "no lock from behind: " + Posture.move(holder));
            test.assertTrue(Grapple.air(villager) == 0, "choked before a squeeze");
            Grapple.squeeze(holder, true);
            test.assertTrue(Grapple.air(villager) > 0, "no squeeze");
            test.startSequence().thenWaitUntil(() -> test.assertTrue(Vitals.out(villager) || Vitals.down(villager), "still up, air " + Vitals.get(villager, "vital.oxygen")
                    + " squeezed " + Grapple.air(villager) + " held " + Grapple.occupied(villager) + " posture " + Posture.move(holder) + " ticks " + villager.tickCount
                    + " holder ticks " + holder.tickCount + " apart " + holder.distanceTo(villager) + " removed " + villager.getRemovalReason()
                    + " listed " + Vitals.wounded().contains(villager) + " near " + test.getLevel().getNearestPlayer(villager, 48) + " players " + test.getLevel().players().size() + " fell " + villager.fallDistance + " ground " + villager.onGround() + " y " + villager.getY() + "/" + holder.getY() + " vitals " + Engine.Part.VITALS.ready() + " states " + Injuries.of(villager)))
                    .thenExecute(() -> {
                        Grapple.squeeze(holder, false);
                        Carry.release(villager);
                        test.assertTrue(villager.isAlive(), "dead at once");
                        var husk = GrappleTests.<Mob>other(test, EntityType.HUSK, 180);
                        var second = player(test, ItemStack.EMPTY);
                        Grapple.grab(second, husk);
                        Grapple.squeeze(second, true);
                        test.assertTrue(Grapple.air(husk) == 0, "a zombie has no throat to close");
                        Grapple.clear();
                        husk.discard();
                        villager.discard();
                    }).thenSucceed();
        });
    }

    /** Down among zombies: they kneel round the body and bite, it is held down; driven off in time, it gets up alive. */
    @GameTest(template = "empty", batch = "eatenalive", timeoutTicks = 800)
    public static void someoneDownAmongZombiesIsEatenAndCanBeSaved(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            ServerTests.floor(test, 0);
            var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 2, 1, 2);
            test.assertTrue(Fallen.tumble(villager, DeathPayload.quiet(villager, DeathPayload.Manner.LIMP)), "did not go down");
            var husks = new java.util.ArrayList<Mob>();
            for (int[] at : new int[][] {{1, 2}, {3, 2}}) husks.add(test.spawn(EntityType.HUSK, at[0], 1, at[1]));
            boolean[] seen = {false, false};
            test.onEachTick(() -> {
                seen[0] |= Feast.kneeling() >= 2;
                seen[1] |= Injuries.of(villager).getOrDefault("vital.bites", 0f) > 0 || Injuries.of(villager).keySet().stream().anyMatch(k -> k.endsWith(".bite"));
            });
            test.startSequence().thenWaitUntil(() -> test.assertTrue(seen[0] && seen[1] && Feast.pinned(villager), "kneeling " + seen[0] + ", bitten " + seen[1] + ", held " + Feast.pinned(villager) + ": " + Injuries.of(villager)))
                    .thenExecute(() -> husks.forEach(net.minecraft.world.entity.Entity::discard))
                    .thenWaitUntil(() -> test.assertTrue(!Feast.pinned(villager), "still held down"))
                    .thenExecute(() -> {
                        test.assertTrue(villager.isAlive(), "not saved");
                        villager.discard();
                    }).thenSucceed();
        });
    }

    /** Pulled at with both hands, a forearm comes off in a few pulls and stays in the hands, with its bones. */
    @GameTest(template = "empty", batch = "tearlimb", timeoutTicks = 400)
    public static void aForearmIsTornOffInAFewPulls(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            Grapple.roll = 0.99f;
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            var player = player(test, ItemStack.EMPTY);
            Grapple.grab(player, villager);
            int region = Anatomy.of(villager).regions().indexOf("right_forearm");
            int[] pulls = {0};
            float[] before = {0};
            test.onEachTick(() -> {
                if (Injuries.of(villager).containsKey("right_forearm.lost")) return;
                Grapple.act(player, new Grapple.Act(Grapple.TEAR, region));
                float now = Grapple.torn(player);
                if (now != before[0]) pulls[0]++;
                before[0] = now;
            });
            test.startSequence().thenWaitUntil(() -> test.assertTrue(Injuries.of(villager).containsKey("right_forearm.lost"), "still on after " + pulls[0] + " pulls: " + Injuries.of(villager)))
                    .thenExecute(() -> {
                        Grapple.roll = -1;
                        test.assertTrue(pulls[0] <= 4, pulls[0] + " pulls");
                        test.assertTrue(player.getMainHandItem().is(Things.SEVERED), "nothing in the hands: " + player.getMainHandItem());
                        test.assertTrue(villager.isAlive(), "dead of an arm");
                        Grapple.clear();
                        villager.discard();
                    }).thenSucceed();
        });
    }

    /** Chosen once on the wheel, a part is pulled at again and again by itself until it comes off; anything else stops it. */
    @GameTest(template = "empty", batch = "tearwheel", timeoutTicks = 400)
    public static void aPartChosenOnTheWheelIsPulledUntilItComesOff(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            Grapple.roll = 0.99f;
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            var player = player(test, ItemStack.EMPTY);
            Grapple.grab(player, villager);
            var regions = Anatomy.of(villager).regions();
            float[] torn = {0};
            Grapple.act(player, new Grapple.Act(Grapple.TEAR, regions.indexOf("left_forearm")));
            test.startSequence().thenWaitUntil(() -> test.assertTrue(Injuries.of(villager).containsKey("left_forearm.lost"), "still on: " + Injuries.of(villager)))
                    .thenExecute(() -> {
                        // The hands put the forearm away and take hold again; the other one is chosen, and pulled at.
                        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                        Grapple.grab(player, villager);
                        Grapple.act(player, new Grapple.Act(Grapple.TEAR, regions.indexOf("right_forearm")));
                    }).thenWaitUntil(() -> test.assertTrue(Grapple.torn(player) > 0, "the other one was not pulled at")).thenExecute(() -> {
                        // Something else with the hands: the pulling stops where it was.
                        Grapple.act(player, new Grapple.Act(Grapple.STRIKE, Fighting.ANY));
                        torn[0] = Grapple.torn(player);
                    }).thenIdle(60).thenExecute(() -> {
                        Grapple.roll = -1;
                        test.assertTrue(!Injuries.of(villager).containsKey("right_forearm.lost") && Grapple.torn(player) == torn[0], "pulled on after a strike: " + Injuries.of(villager));
                        Grapple.clear();
                        villager.discard();
                    }).thenSucceed();
        });
    }

    /** A sound neck holds the head on against any pull; a ruined one gives, and that kills. */
    @GameTest(template = "empty", batch = "tearhead", timeoutTicks = 600)
    public static void aHeadComesOffOnlyARuinedNeck(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            Grapple.roll = 0.99f;
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            var player = player(test, ItemStack.EMPTY);
            Grapple.grab(player, villager);
            int head = Anatomy.of(villager).regions().indexOf("head");
            long[] started = {test.getTick()};
            test.onEachTick(() -> {
                if (villager.isAlive()) Grapple.act(player, new Grapple.Act(Grapple.TEAR, head));
            });
            test.startSequence().thenIdle(120).thenExecute(() -> {
                test.assertTrue(villager.isAlive() && !Injuries.of(villager).containsKey("head.lost") && Grapple.torn(player) == 0, "a sound neck gave: " + Injuries.of(villager));
                var state = Injuries.copy(Injuries.of(villager));
                state.put("neck.cut", 1f);
                state.put("neck.bone", 1f);
                state.put("neck.rot", 1f);
                villager.setData(Injuries.STATE, state);
                started[0] = test.getTick();
            }).thenWaitUntil(() -> test.assertTrue(!villager.isAlive(), "lives on, torn " + Grapple.torn(player) + ": " + Injuries.of(villager)))
                    .thenExecute(() -> {
                        Grapple.roll = -1;
                        test.assertTrue(player.getMainHandItem().is(Things.SEVERED), "the head is not in the hands");
                        Grapple.clear();
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "free", timeoutTicks = 400)
    public static void whoIsHeldCanStruggleFree(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            Grapple.roll = 0;
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            var held = player(test, ItemStack.EMPTY);
            Grapple.grab(villager, held);
            test.assertTrue(Grapple.occupied(held), "not held");
            Grapple.act(held, new Grapple.Act(Grapple.STRUGGLE, Fighting.ANY));
            test.startSequence().thenWaitUntil(() -> test.assertTrue(!Grapple.occupied(held), "still held"))
                    .thenExecute(() -> {
                        Grapple.roll = -1;
                        villager.discard();
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "finish", timeoutTicks = 600)
    public static void finishersSpareThoseWhoGaveUpAndChildren(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            Grapple.roll = 0.99f;
            var given = GrappleTests.<Mob>other(test, EntityType.VINDICATOR, 0);
            Grapple.giveUp(given);
            test.assertTrue(Grapple.occupied(given) && !Grapple.helpless(given), "one who gave up can be finished");
            given.discard();
            var child = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            ((net.minecraft.world.entity.npc.Villager) child).setBaby(true);
            weaken(child);
            test.assertTrue(!Grapple.helpless(child), "a child can be finished");
            child.discard();
            var beaten = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            var player = player(test, new ItemStack(Items.IRON_SWORD));
            test.assertTrue(!Grapple.finish(player, Fighting.Arm.SWORD), "a hale one can be finished");
            weaken(beaten);
            test.assertTrue(Grapple.finish(player, Fighting.Arm.SWORD), "no finisher on a beaten one");
            test.startSequence().thenWaitUntil(() -> test.assertTrue(Injuries.of(beaten).keySet().stream().anyMatch(k -> k.startsWith("neck")), "the throat is whole: " + Injuries.of(beaten)))
                    .thenExecute(() -> {
                        Grapple.roll = -1;
                        beaten.discard();
                    }).thenSucceed();
        });
    }

    /** One thing in the air, from beside the thrower's hand towards a point of the test's ground. */
    private static Thrown fly(GameTestHelper test, ServerPlayer thrower, net.minecraft.world.item.Item item, Vec3 from, Vec3 velocity) {
        var stack = new ItemStack(item);
        var one = Thrown.of(thrower, stack, Throws.kind(stack), test.absoluteVec(from), velocity, false);
        test.getLevel().addFreshEntity(one);
        return one;
    }

    private static int held(GameTestHelper test, ServerPlayer thrower, LivingEntity body, net.minecraft.world.item.Item item) {
        test.assertValueEqual(count(test, thrower, body, item), 1, item + " holders");
        return 1;
    }

    private static boolean lies(GameTestHelper test, net.minecraft.world.item.Item item) {
        return !test.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(test.absolutePos(new net.minecraft.core.BlockPos(2, 1, 4))).inflate(12),
                e -> e.getItem().is(item)).isEmpty();
    }

    @GameTest(template = "empty", batch = "lands", timeoutTicks = 800)
    public static void aThrownThingHasOneHolderWhereverItEnds(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            var thrower = player(test, ItemStack.EMPTY);
            var at = test.absoluteVec(THERE);
            var log = net.minecraft.core.BlockPos.containing(test.absoluteVec(new Vec3(5, 2, 4)));
            test.getLevel().setBlockAndUpdate(log, net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState());
            // Open ground, wood, and a thrower who is gone before it lands.
            fly(test, thrower, Items.COBBLESTONE, THERE.add(0, 1.5, 0), new Vec3(0, -0.6, 0));
            fly(test, thrower, Items.IRON_AXE, new Vec3(4, 2.5, 4.5), new Vec3(1.2, 0, 0));
            var thrower2 = player(test, ItemStack.EMPTY);
            fly(test, thrower2, Items.BRICK, THERE.add(1, 3, 0), new Vec3(0, -0.2, 0));
            thrower2.discard();
            // Saved and loaded in flight, as a chunk that unloads does.
            var flying = fly(test, thrower, Items.NETHER_BRICK, THERE.add(-1, 4, 0), new Vec3(0, 0, 0));
            var saved = flying.saveWithoutId(new CompoundTag());
            flying.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
            var again = Thrown.TYPE.create(test.getLevel());
            again.load(saved);
            test.getLevel().addFreshEntity(again);
            // Below the world it goes back to whoever threw it.
            var lost = Thrown.of(thrower, new ItemStack(Items.IRON_HOE), Throws.Kind.STONE, new Vec3(at.x, test.getLevel().getMinBuildHeight() - 70, at.z), Vec3.ZERO, false);
            lost.tick();
            lost.checkBelowWorld();
            // A made-up player is in no list, so here it lies where it was thrown from; a real one is handed it.
            test.assertTrue(lost.isRemoved() && thrower.getInventory().countItem(Items.IRON_HOE) + (lies(test, Items.IRON_HOE) ? 1 : 0) == 1, "not given back from the void");
            test.startSequence().thenWaitUntil(() -> test.assertTrue(lies(test, Items.COBBLESTONE) && lies(test, Items.BRICK) && lies(test, Items.NETHER_BRICK)
                            && !test.getLevel().getEntitiesOfClass(Lodged.class, thrower.getBoundingBox().inflate(12)).isEmpty(), "still on the way"))
                    .thenExecute(() -> {
                        for (var item : java.util.List.of(Items.COBBLESTONE, Items.BRICK, Items.NETHER_BRICK, Items.IRON_AXE, Items.IRON_HOE)) held(test, thrower, thrower, item);
                        test.getLevel().removeBlock(log, false);
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "stopped", timeoutTicks = 800)
    public static void aShieldOrAParryStopsAThrow(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            var thrower = player(test, ItemStack.EMPTY);
            // Both face south, toward what comes at them.
            var shield = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            shield.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            shield.startUsingItem(InteractionHand.OFF_HAND);
            var guard = GrappleTests.<Mob>other(test, EntityType.VINDICATOR, 0);
            var at = test.absoluteVec(THERE.add(2, 0, 0));
            guard.moveTo(at.x, at.y, at.z, 0, 0);
            guard.yHeadRot = guard.yBodyRot = 0;
            guard.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            test.startSequence().thenWaitUntil(() -> test.assertTrue(shield.isBlocking(), "no shield up"))
                    .thenExecute(() -> {
                        Fighting.block(guard, true);
                        test.assertTrue(Fighting.parries(guard), "no guard up");
                        fly(test, thrower, Items.COBBLESTONE, THERE.add(0, 1.2, 1), new Vec3(0, 0, -0.8));
                        fly(test, thrower, Items.BRICK, THERE.add(2, 1.2, 1), new Vec3(0, 0, -0.8));
                    })
                    .thenWaitUntil(() -> test.assertTrue(lies(test, Items.COBBLESTONE) && lies(test, Items.BRICK), "not on the ground"))
                    .thenExecute(() -> {
                        test.assertTrue(!wounded(shield) && !wounded(guard), "wounded through a guard");
                        held(test, thrower, shield, Items.COBBLESTONE);
                        held(test, thrower, guard, Items.BRICK);
                        shield.discard();
                        guard.discard();
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "creative", timeoutTicks = 600)
    public static void aCreativeThrowerKeepsWhatIsThrown(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            var thrower = player(test, new ItemStack(Items.IRON_AXE));
            thrower.getAbilities().instabuild = true;
            thrower.setXRot(60);
            Throws.toss(thrower, new Throws.Toss(Throws.WIND, 0, 0, 0));
            long from = test.getLevel().getGameTime();
            var around = thrower.getBoundingBox().inflate(12);
            test.startSequence().thenWaitUntil(() -> test.assertTrue(test.getLevel().getGameTime() - from > Throws.LEAST, "winding up"))
                    .thenExecute(() -> Throws.toss(thrower, new Throws.Toss(Throws.THROW, thrower.getYRot(), thrower.getXRot(), 1)))
                    .thenWaitUntil(() -> test.assertTrue(!test.getLevel().getEntitiesOfClass(Thrown.class, around).isEmpty(), "nothing flies"))
                    .thenWaitUntil(() -> test.assertTrue(test.getLevel().getEntitiesOfClass(Thrown.class, around).isEmpty(), "still flies"))
                    .thenExecute(() -> {
                        test.assertValueEqual(thrower.getInventory().countItem(Items.IRON_AXE), 1, "axes kept");
                        test.assertTrue(!lies(test, Items.IRON_AXE), "a second axe on the ground");
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "line", timeoutTicks = 400)
    public static void theLineIsTheFlight(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            var thrower = player(test, ItemStack.EMPTY);
            var from = test.absoluteVec(THERE.add(0, 6, 0));
            for (var kind : Throws.Kind.values()) {
                var v = new Vec3(0.3, 0.4, 0.2).normalize().scale(kind.speed);
                var line = Throws.path(thrower, kind, from, v);
                net.minecraft.world.entity.Entity one;
                if (kind == Throws.Kind.TRIDENT) {
                    var trident = new net.minecraft.world.entity.projectile.ThrownTrident(test.getLevel(), thrower, new ItemStack(Items.TRIDENT));
                    trident.setPos(from);
                    trident.shoot(v.x, v.y, v.z, (float) v.length(), 0);
                    one = trident;
                } else one = Thrown.of(thrower, new ItemStack(Items.BRICK), kind, from, v, true);
                test.assertTrue(line.size() > 10, "a line of " + line.size());
                // The last point is where it meets something; up to there the two are the same.
                for (int i = 1; i < Math.min(line.size() - 1, 20); i++) {
                    one.tick();
                    test.assertTrue(one.position().distanceTo(line.get(i)) < 0.02, kind + " off the line at tick " + i + " by " + one.position().distanceTo(line.get(i)));
                }
            }
            test.succeed();
        });
    }

    @GameTest(template = "empty", batch = "held_on", timeoutTicks = 2400)
    public static void anArmHeldOnKills(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 180);
            var holder = player(test, ItemStack.EMPTY);
            Grapple.roll = 0.99f;
            Grapple.grab(holder, villager);
            Grapple.squeeze(holder, true);
            test.startSequence().thenWaitUntil(() -> {
                // By the test's own clock: bodies far from players wait for a worker, which this server outruns.
                Vitals.live(java.util.List.of(villager), 0.25f, 0, Vitals.NOTHING);
                test.assertTrue(Vitals.out(villager), "still up");
            })
                    .thenExecute(() -> {
                        test.assertTrue(Grapple.air(villager) > 0, "let go as they went limp");
                        // Minutes of it, at once.
                        for (int i = 0; i < 40 && villager.isAlive(); i++) Vitals.live(java.util.List.of(villager), 10, 0, Vitals.NOTHING);
                        test.assertTrue(!villager.isAlive(), "alive after minutes without air: " + Injuries.of(villager));
                        Grapple.clear();
                        var second = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 180);
                        // Clear of the barrier beside the test's ground, or the one lying there would have no air for that.
                        var clear = test.absoluteVec(THERE.add(0, 0, 0.5));
                        second.moveTo(clear.x, clear.y, clear.z, 180, 0);
                        var other = player(test, ItemStack.EMPTY);
                        Grapple.grab(other, second);
                        Grapple.squeeze(other, true);
                        for (int i = 0; i < 60 && !Vitals.out(second); i++) Vitals.live(java.util.List.of(second), 1, 0, Vitals.NOTHING);
                        test.assertTrue(Vitals.out(second) && second.isAlive(), "not fainted");
                        Grapple.squeeze(other, false);
                        Carry.release(second);
                        Grapple.clear();
                        for (int i = 0; i < 12; i++) Vitals.live(java.util.List.of(second), 10, 0, Vitals.NOTHING);
                        test.assertTrue(second.isAlive() && !Vitals.out(second), "has not come round: " + Injuries.of(second));
                        second.discard();
                    }).thenSucceed();
        });
    }

    private static boolean loose(LivingEntity body) {
        var speed = body.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        return Posture.move(body) == 0 && !speed.hasModifier(Injuries.id("grapple"));
    }

    @GameTest(template = "empty", batch = "leaving", timeoutTicks = 800)
    public static void nobodyStaysHeldWhenAPlayerGoes(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            Grapple.roll = 0.99f;
            var nether = test.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
            java.util.List<java.util.function.Consumer<ServerPlayer>> ways = java.util.List.of(
                    p -> p.discard(), p -> p.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED), p -> p.setServerLevel(nether));
            java.util.List<Runnable> checks = new java.util.ArrayList<>();
            int row = 0;
            for (var way : ways) {
                for (String what : new String[] {"holding", "held", "wrestling", "tying"}) {
                    var at = THERE.add((row % 4) * 2.5 - 2, 0, (row / 4) * 3 - 3);
                    row++;
                    var mob = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
                    var spot = test.absoluteVec(at);
                    mob.moveTo(spot.x, spot.y, spot.z, 0, 0);
                    mob.yHeadRot = mob.yBodyRot = 0;
                    var player = player(test, what.equals("tying") ? new ItemStack(Items.LEAD) : ItemStack.EMPTY);
                    player.moveTo(spot.x, spot.y, spot.z + 1.2, 180, 0);
                    switch (what) {
                        case "holding" -> Grapple.grab(player, mob);
                        case "held" -> Grapple.grab(mob, player);
                        case "wrestling" -> {
                            Grapple.grab(player, mob);
                            Grapple.act(player, new Grapple.Act(Grapple.DOWN, 0));
                        }
                        default -> {
                            Grapple.giveUp(mob);
                            Grapple.use(player, mob, InteractionHand.MAIN_HAND);
                        }
                    }
                    test.assertTrue(Posture.move(mob) != 0 && Posture.move(player) != 0, what + " did not begin");
                    String name = what + " " + ways.indexOf(way);
                    way.accept(player);
                    // One who had given up stays on their knees, and is not tied.
                    checks.add(() -> test.assertTrue(what.equals("tying") ? !mob.hasData(Grapple.BOUND) && Posture.move(mob) == Posture.KNEEL
                            : loose(mob) && (!player.isAlive() || player.isRemoved() || loose(player)), name + ": " + Posture.move(mob) + " " + Posture.move(player)));
                }
            }
            test.startSequence().thenIdle(5).thenWaitUntil(() -> checks.forEach(Runnable::run))
                    .thenExecute(() -> Grapple.roll = -1).thenSucceed();
        });
    }

    private static boolean wounded(LivingEntity body) {
        return Injuries.of(body).keySet().stream().anyMatch(k -> Anatomy.of(body).regions().stream().anyMatch(r -> k.startsWith(r + ".")));
    }

    private static void weaken(LivingEntity body) {
        var state = Injuries.copy(Injuries.of(body));
        state.put("vital.hurt", 0.85f);
        body.setData(Injuries.STATE, state);
    }

    @GameTest(template = "empty", batch = "rope", timeoutTicks = 600)
    public static void tiedHandsStaySoThroughASaveAndGiveTheLeadBack(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            Grapple.giveUp(villager);
            var player = player(test, new ItemStack(Items.LEAD));
            test.assertTrue(Grapple.use(player, villager, InteractionHand.MAIN_HAND), "the lead does nothing");
            test.startSequence().thenWaitUntil(() -> test.assertTrue(villager.hasData(Grapple.BOUND), "not tied"))
                    .thenExecute(() -> {
                        test.assertTrue(player.getMainHandItem().isEmpty() && Grapple.harmless(villager), "lead kept, or hands free");
                        var saved = villager.saveWithoutId(new CompoundTag());
                        var copy = EntityType.VILLAGER.create(test.getLevel());
                        copy.load(saved);
                        test.assertTrue(copy.hasData(Grapple.BOUND) && copy.getData(Grapple.BOUND).rope().is(Items.LEAD), "forgotten on a save");
                        player.setShiftKeyDown(true);
                        Grapple.use(player, villager, InteractionHand.MAIN_HAND);
                    })
                    .thenWaitUntil(() -> test.assertTrue(!villager.hasData(Grapple.BOUND), "still tied"))
                    .thenExecute(() -> {
                        test.assertValueEqual(player.getInventory().countItem(Items.LEAD), 1, "leads given back");
                        villager.discard();
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "cuffs", timeoutTicks = 400)
    public static void cuffsNeverLoosenAndOnlyTheKeyOpensThem(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            Grapple.giveUp(villager);
            var player = player(test, new ItemStack(Things.HANDCUFFS));
            test.assertTrue(Grapple.use(player, villager, InteractionHand.MAIN_HAND), "the cuffs do nothing");
            test.startSequence().thenWaitUntil(() -> test.assertTrue(villager.hasData(Grapple.BOUND), "not cuffed"))
                    .thenExecute(() -> {
                        var bound = villager.getData(Grapple.BOUND);
                        test.assertTrue(bound.cuffed() && (bound.how() & Grapple.FRONT) == 0 && (Posture.of(villager).act() & Grapple.CUFFS) != 0, "not cuffed behind: " + bound);
                        // About to work loose, as rope would.
                        villager.setData(Grapple.BOUND, new Grapple.Bound(0.999f, "", bound.rope(), bound.how(), bound.post()));
                        player.setShiftKeyDown(true);
                        Grapple.use(player, villager, InteractionHand.MAIN_HAND);
                    })
                    .thenIdle(50)
                    .thenExecute(() -> {
                        test.assertTrue(villager.hasData(Grapple.BOUND), "cuffs worked loose or came off by hand");
                        player.setShiftKeyDown(false);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.HANDCUFF_KEY));
                        Grapple.use(player, villager, InteractionHand.MAIN_HAND);
                    })
                    .thenWaitUntil(() -> test.assertTrue(!villager.hasData(Grapple.BOUND), "the key does not open them"))
                    .thenExecute(() -> {
                        test.assertValueEqual(player.getInventory().countItem(Things.HANDCUFFS), 1, "cuffs given back");
                        villager.discard();
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "cut", timeoutTicks = 300)
    public static void aBladeCutsTheRopeAndASecondRopeTiesTheFeet(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            var villager = bind(GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0));
            villager.setData(Grapple.BOUND, new Grapple.Bound(0, "", new ItemStack(Items.LEAD)));
            var player = player(test, new ItemStack(Items.LEAD));
            test.assertTrue(Grapple.use(player, villager, InteractionHand.MAIN_HAND), "the second rope does nothing");
            test.startSequence().thenWaitUntil(() -> test.assertTrue((villager.getData(Grapple.BOUND).how() & Grapple.FEET) != 0, "feet not tied"))
                    .thenExecute(() -> {
                        test.assertTrue((Posture.of(villager).act() & Grapple.FEET) != 0, "the feet look free");
                        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                        Grapple.use(player, villager, InteractionHand.MAIN_HAND);
                        test.assertTrue(villager.getData(Grapple.BOUND).leader().isEmpty(), "led with bound feet");
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                        player.setShiftKeyDown(true);
                        Grapple.use(player, villager, InteractionHand.MAIN_HAND);
                    })
                    .thenWaitUntil(() -> test.assertTrue(!villager.hasData(Grapple.BOUND), "the blade does not cut"))
                    .thenExecute(() -> {
                        test.assertValueEqual(player.getInventory().countItem(Items.LEAD), 0, "a cut rope came back whole");
                        villager.discard();
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "tearfree", timeoutTicks = 200)
    public static void oneWhoFightsTheRopeCanTearFree(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            var villager = GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0);
            var player = player(test, new ItemStack(Items.LEAD));
            Grapple.grab(player, villager);
            test.assertTrue(Grapple.use(player, villager, InteractionHand.MAIN_HAND), "the rope does nothing");
            test.assertTrue(Posture.move(villager) == Posture.TIED && (Posture.of(villager).act() & Grapple.FIGHTS) != 0, "does not fight it");
            Grapple.roll = 0;
            test.startSequence().thenWaitUntil(() -> test.assertTrue(Posture.move(villager) != Posture.TIED, "never tore free"))
                    .thenExecute(() -> {
                        Grapple.roll = -1;
                        test.assertTrue(!villager.hasData(Grapple.BOUND) && player.getMainHandItem().is(Items.LEAD), "tied anyway, or the rope is gone");
                        villager.discard();
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "post")
    public static void someoneLedIsTiedToAFencePost(GameTestHelper test) {
        var villager = bind(GrappleTests.<Mob>other(test, EntityType.VILLAGER, 0));
        var player = player(test, ItemStack.EMPTY);
        villager.setData(Grapple.BOUND, new Grapple.Bound(0, player.getStringUUID(), new ItemStack(Items.LEAD)));
        var pos = new net.minecraft.core.BlockPos(0, 1, 0);
        test.setBlock(pos, net.minecraft.world.level.block.Blocks.OAK_FENCE);
        test.assertTrue(Grapple.post(player, test.absolutePos(pos)), "the post takes nobody");
        var bound = villager.getData(Grapple.BOUND);
        test.assertTrue(bound.leader().isEmpty() && bound.post() == test.absolutePos(pos).asLong(), "not on the post: " + bound);
        villager.discard();
        test.succeed();
    }

    private static <T extends LivingEntity> T bind(T body) {
        body.setData(Grapple.BOUND, new Grapple.Bound(0, "", ItemStack.EMPTY));
        Grapple.settle(body);
        return body;
    }

    @GameTest(template = "empty", batch = "tiedhands")
    public static void tyingSomeoneEndsWhatTheirHandsWereAt(GameTestHelper test) {
        var player = player(test, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        player.containerMenu = net.minecraft.world.inventory.ChestMenu.threeRows(1, player.getInventory());
        test.assertTrue(player.isUsingItem(), "never raised");
        bind(player);
        test.assertTrue(!player.isUsingItem(), "still using an item");
        test.assertTrue(player.containerMenu == player.inventoryMenu, "the chest is still open");
        player.discard();
        test.succeed();
    }

    @GameTest(template = "empty", batch = "tiedhands")
    public static void tiedHandsBreakNoBlock(GameTestHelper test) {
        var player = bind(player(test, ItemStack.EMPTY));
        var at = THERE.add(0, 0, 0);
        var pos = net.minecraft.core.BlockPos.containing(at);
        test.setBlock(pos, net.minecraft.world.level.block.Blocks.DIRT);
        player.gameMode.destroyBlock(test.absolutePos(pos));
        test.assertBlockPresent(net.minecraft.world.level.block.Blocks.DIRT, pos);
        test.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
        player.discard();
        test.succeed();
    }

    @GameTest(template = "empty", batch = "tiedhands")
    public static void tiedHandsPickUpAndSwapNothing(GameTestHelper test) {
        var player = bind(player(test, ItemStack.EMPTY));
        var item = new ItemEntity(test.getLevel(), player.getX(), player.getY(), player.getZ(), new ItemStack(Items.DIAMOND));
        item.setNoPickUpDelay();
        test.getLevel().addFreshEntity(item);
        item.playerTouch(player);
        test.assertTrue(item.isAlive() && player.getInventory().countItem(Items.DIAMOND) == 0, "picked up");
        test.assertTrue(net.neoforged.neoforge.common.CommonHooks.onLivingSwapHandItems(player).isCanceled(), "hands swapped");
        item.discard();
        player.discard();
        test.succeed();
    }

    @GameTest(template = "empty", batch = "tiedhands")
    public static void tiedMobsShootNothingAndWorkAtNothing(GameTestHelper test) {
        var pillager = bind(GrappleTests.<Mob>other(test, EntityType.PILLAGER, 0));
        var arrow = EntityType.ARROW.create(test.getLevel());
        arrow.setOwner(pillager);
        arrow.setPos(pillager.getX(), pillager.getEyeY(), pillager.getZ());
        test.assertTrue(!test.getLevel().addFreshEntity(arrow), "a tied one shoots");
        test.assertTrue(!net.neoforged.neoforge.event.EventHooks.canEntityGrief(test.getLevel(), pillager), "a tied one works at blocks and things");
        pillager.discard();
        test.succeed();
    }
}
