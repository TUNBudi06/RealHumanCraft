package io.github.realhumancraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Falling off ladders (see Slips and native/motion/src/slip.rs). Each in its own batch: they fix the rolls. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class SlipTests {
    /** A wall at x 3 with a ladder on its west side, seven rungs high. */
    private static void ladder(GameTestHelper test) {
        for (int y = 1; y <= 7; y++) {
            test.setBlock(new BlockPos(3, y, 2), Blocks.STONE);
            test.setBlock(new BlockPos(2, y, 2), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
        }
    }

    private static <T extends LivingEntity> T onLadder(GameTestHelper test, EntityType<T> type) {
        @SuppressWarnings("unchecked")
        var body = (T) test.spawnWithNoFreeWill((EntityType<net.minecraft.world.entity.Mob>) (EntityType<?>) type, 2, 6, 2);
        var at = test.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 6, 2.5));
        body.setPos(at.x, at.y, at.z);
        Slips.ROLLS.put(body, 0f);
        return body;
    }

    @GameTest(template = "empty", batch = "slipcow", timeoutTicks = 200)
    public static void aCowCannotHoldOnToALadder(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            ladder(test);
            var cow = onLadder(test, EntityType.COW);
            test.startSequence().thenWaitUntil(() -> test.assertTrue(Fallen.of(cow) != null, "still on the ladder, at " + cow.position().subtract(test.absoluteVec(net.minecraft.world.phys.Vec3.ZERO))))
                    .thenExecute(() -> {
                        test.assertTrue(!Slips.hangs(cow), "a cow hung by a hand");
                        cow.discard();
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "sliphangs", timeoutTicks = 200)
    public static void someoneWhoSlipsHangsByOneHandBeforeFalling(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            ladder(test);
            var villager = onLadder(test, EntityType.VILLAGER);
            boolean[] hung = {false};
            test.onEachTick(() -> hung[0] |= Slips.hangs(villager) && Vitals.get(villager, Slips.HANG) != 0);
            test.startSequence().thenWaitUntil(() -> test.assertTrue(hung[0], "never hung by one hand"))
                    .thenWaitUntil(() -> test.assertTrue(Fallen.of(villager) != null, "hangs on"))
                    .thenExecute(() -> {
                        test.assertTrue(Vitals.get(villager, Slips.HANG) == 0, "still marked as hanging");
                        villager.discard();
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", batch = "slipspider", timeoutTicks = 200)
    public static void aSpiderNeverFallsOffALadder(GameTestHelper test) {
        ServerTests.alive(test, () -> {
            ladder(test);
            var spider = onLadder(test, EntityType.SPIDER);
            test.startSequence().thenIdle(30).thenExecute(() -> {
                test.assertTrue(Fallen.of(spider) == null && !Slips.hangs(spider), "a spider fell off");
                spider.discard();
            }).thenSucceed();
        });
    }

    private SlipTests() {}
}
