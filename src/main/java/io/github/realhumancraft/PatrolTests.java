package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.HashMap;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Village guards: enough of them for the odds the server wants, on their rounds, and at the zombies. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class PatrolTests {
    private static Villager villager(GameTestHelper test, GlobalPos bell) {
        var v = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
        v.getBrain().setMemory(MemoryModuleType.MEETING_POINT, bell);
        return v;
    }

    @GameTest(template = "empty")
    public static void aVillageKeepsJustEnoughGuardsForTheOddsItIsGiven(GameTestHelper test) {
        var level = test.getLevel();
        var bell = GlobalPos.of(level.dimension(), test.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)));
        var folk = new ArrayList<Villager>();
        for (int i = 0; i < 12; i++) folk.add(villager(test, bell));
        var village = Patrol.VILLAGES.computeIfAbsent(bell, Patrol.Village::new);
        Patrol.plan(level, village, folk);
        var guards = folk.stream().filter(Patrol::on).toList();
        test.assertTrue(guards.size() == village.wanted && village.wanted >= 1 && village.wanted <= 6, "guards: " + guards.size() + " of " + village.wanted);
        test.assertTrue(Math.abs(village.odds - 0.76f) < 0.05f, "odds: " + village.odds);
        test.assertTrue(guards.stream().allMatch(g -> g.getMainHandItem().is(Items.IRON_SWORD) && g.getOffhandItem().is(Items.SHIELD)), "unarmed guards");
        test.assertTrue(guards.stream().map(g -> g.getData(Patrol.WATCH)).distinct().count() == Math.min(2, guards.size()), "everyone on the same watch");

        // A village that is used to bigger raids keeps more of them.
        village.raid = 12;
        Patrol.plan(level, village, folk);
        long more = folk.stream().filter(Patrol::on).count();
        test.assertTrue(more > guards.size(), "bigger raids, no more guards: " + more);
        // And one that may lose more often fewer, or trains them less.
        village.raid = 0;
        ServerConfig.PATROL_WINS.set(0.5);
        try {
            Patrol.plan(level, village, folk);
        } finally {
            ServerConfig.PATROL_WINS.set(0.76);
        }
        long fewer = folk.stream().filter(Patrol::on).count();
        test.assertTrue(fewer < guards.size() || fewer == guards.size() && village.vigour < 1, "the odds do nothing: " + fewer + " " + village.vigour);
        folk.stream().filter(Patrol::on).forEach(Patrol::dismiss);
        test.assertTrue(folk.stream().noneMatch(v -> v.getMainHandItem().is(Items.IRON_SWORD)), "the sword stays with someone let go");
        Patrol.VILLAGES.remove(bell);
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void aGuardFightsTheZombieRingsTheBellAndGoesBackHurt(GameTestHelper test) {
        var level = test.getLevel();
        var bellAt = new net.minecraft.core.BlockPos(0, 2, 0);
        test.setBlock(bellAt, Blocks.BELL);
        var bell = GlobalPos.of(level.dimension(), test.absolutePos(bellAt));
        var guard = villager(test, bell);
        Patrol.recruit(guard, 0);
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 1, 1);
        long now = level.getGameTime();
        Patrol.think(level, guard, now);
        test.assertTrue(Patrol.act(guard) == Patrol.FIGHTS && Patrol.drives(guard), "does not fight: " + Patrol.act(guard));
        var village = Patrol.village(guard);
        test.assertTrue(village != null && village.alarmed(now), "the bell stays silent");
        var before = Injuries.copy(Injuries.of(zombie));
        Patrol.act(level, guard, now + 100);
        test.assertTrue(!Injuries.of(zombie).equals(before) || !zombie.isAlive(), "no blow: " + Injuries.of(zombie));

        var hurt = new HashMap<>(Injuries.of(guard));
        hurt.put("vital.hurt", 0.85f);
        guard.setData(Injuries.STATE, hurt);
        Patrol.think(level, guard, now + 110);
        test.assertTrue(Patrol.act(guard) == Patrol.TREATED, "a badly hurt guard fights on: " + Patrol.act(guard) + " at " + Health.condition(guard));
        Patrol.dismiss(guard);
        Patrol.VILLAGES.remove(bell);
        test.succeed();
    }

    private PatrolTests() {}
}
