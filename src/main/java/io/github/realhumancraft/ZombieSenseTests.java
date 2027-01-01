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

    private ZombieSenseTests() {}
}
