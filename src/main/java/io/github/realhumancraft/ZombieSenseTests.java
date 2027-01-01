package io.github.realhumancraft;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** docs/indra-zombie.md: the sun dazzles zombies blind and never burns them; the eyes come back slowly; blood leaves a trail. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class ZombieSenseTests {
    /** At midday under the open sky a zombie does not burn and sees nobody; at night it sees again after a few seconds. */
    @GameTest(template = "empty", batch = "zombiesun", timeoutTicks = 800)
    public static void aZombieInTheSunIsBlindButNeverBurns(GameTestHelper test) {
        var level = test.getLevel();
        long before = level.getDayTime();
        level.setDayTime(6000);
        ServerConfig.SUN_BLINDS.set(true);
        var zombie = test.spawn(EntityType.ZOMBIE, 1, 1, 1);
        zombie.setPersistenceRequired();
        long[] night = {0};
        test.startSequence().thenIdle(60).thenExecute(() -> {
            test.assertTrue(!zombie.isOnFire() && zombie.isAlive(), "burns in the sun");
            test.assertTrue(Undead.sunInEyes(level, zombie) > 0.9f, "not in the sun: " + Undead.sunInEyes(level, zombie));
            test.assertTrue(Undead.blind(zombie), "sees in the sun");
            level.setDayTime(18000);
            night[0] = test.getTick();
        }).thenIdle(20).thenExecute(() -> test.assertTrue(Undead.blind(zombie), "its eyes came back at once"))
                .thenWaitUntil(() -> test.assertTrue(!Undead.blind(zombie), "never sees again"))
                .thenExecute(() -> {
                    long took = test.getTick() - night[0];
                    level.setDayTime(before);
                    ServerConfig.SUN_BLINDS.set(false);
                    zombie.discard();
                    test.assertTrue(took <= 120, "took " + took + " ticks");
                }).thenSucceed();
    }

    /** Someone who bleeds leaves a drop every few steps, and none while not bleeding. */
    @GameTest(template = "empty", batch = "zombietrail")
    public static void aBleederLeavesATrail(GameTestHelper test) {
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        Smells.clear();
        var start = villager.position();
        for (int i = 0; i < 10; i++) {
            villager.setPos(start.add(i * 0.5, 0, 0));
            Smells.bleed(villager, 0.5f);
        }
        int drops = Smells.DROPS.size();
        test.assertTrue(drops >= 3 && drops <= 5, drops + " drops over 4.5 blocks");
        villager.setPos(start.add(0, 0, 6));
        Smells.bleed(villager, 0.01f);
        test.assertTrue(Smells.DROPS.size() == drops, "a trail without bleeding");
        test.assertTrue(Smells.DROPS.getLast().at().distanceTo(new Vec3(start.x + 4.5, start.y, start.z)) < 2, "the trail is not where it went");
        Smells.clear();
        villager.discard();
        test.succeed();
    }

    /** A villager shines a UV lamp at a zombie at night: it is dazzled and covers its face; the lamp off, it sees again. */
    @GameTest(template = "empty", batch = "zombieuv", timeoutTicks = 600)
    public static void aUvLampDazzlesAZombieInItsBeam(GameTestHelper test) {
        var level = test.getLevel();
        long before = level.getDayTime();
        level.setDayTime(18000);
        var holder = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 0);
        var lamp = new net.minecraft.world.item.ItemStack(UvLight.LAMP);
        UvLight.set(lamp, true);
        holder.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, lamp);
        var zombie = test.spawn(EntityType.ZOMBIE, 1, 1, 2);
        zombie.setPersistenceRequired();
        // Looking straight at it.
        var way = zombie.getEyePosition().subtract(holder.getEyePosition());
        holder.setYHeadRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        holder.setXRot((float) -Math.toDegrees(Math.atan2(way.y, Math.hypot(way.x, way.z))));
        test.startSequence().thenWaitUntil(() -> test.assertTrue(Undead.blind(zombie) && Undead.hands(zombie) == 1, "not dazzled: " + Undead.hands(zombie)))
                .thenExecute(() -> UvLight.set(holder.getMainHandItem(), false))
                .thenWaitUntil(() -> test.assertTrue(!Undead.blind(zombie), "blind with the lamp off"))
                .thenExecute(() -> {
                    level.setDayTime(before);
                    zombie.discard();
                    holder.discard();
                }).thenSucceed();
    }

    /** A soul torch set down close by dazzles a zombie; a few blocks further it does not. */
    @GameTest(template = "empty", batch = "zombiesoul", timeoutTicks = 600)
    public static void blueFireDazzlesOnlyCloseBy(GameTestHelper test) {
        var level = test.getLevel();
        long before = level.getDayTime();
        level.setDayTime(18000);
        var zombie = test.spawn(EntityType.ZOMBIE, 0, 1, 1);
        zombie.setPersistenceRequired();
        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
        test.setBlock(new net.minecraft.core.BlockPos(2, 1, 1), net.minecraft.world.level.block.Blocks.SOUL_TORCH);
        test.startSequence().thenWaitUntil(() -> test.assertTrue(Undead.blind(zombie), "a soul torch two blocks off did nothing"))
                .thenExecute(() -> test.setBlock(new net.minecraft.core.BlockPos(2, 1, 1), net.minecraft.world.level.block.Blocks.AIR))
                .thenWaitUntil(() -> test.assertTrue(!Undead.blind(zombie), "blind with the torch gone"))
                .thenExecute(() -> {
                    level.setDayTime(before);
                    zombie.discard();
                }).thenSucceed();
    }

    /** A battery from the other hand fills the lamp; an empty lamp does not turn on. */
    @GameTest(template = "empty", batch = "zombietrail")
    public static void aBatteryGoesIntoTheLamp(GameTestHelper test) {
        var player = ServerTests.person(test);
        var lamp = new net.minecraft.world.item.ItemStack(UvLight.LAMP);
        lamp.setDamageValue(lamp.getMaxDamage());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, lamp);
        UvLight.LAMP.use(test.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        test.assertTrue(!UvLight.on(player.getMainHandItem()), "an empty lamp shines");
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(UvLight.BATTERY, 2));
        UvLight.LAMP.use(test.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        test.assertTrue(player.getMainHandItem().getDamageValue() == 0 && player.getOffhandItem().getCount() == 1, "the battery did not go in");
        UvLight.LAMP.use(test.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        test.assertTrue(UvLight.on(player.getMainHandItem()), "a full lamp does not turn on");
        test.succeed();
    }

    private ZombieSenseTests() {}
}
