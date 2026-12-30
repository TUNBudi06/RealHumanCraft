package io.github.realhumancraft;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Climbing a ledge, hanging from it and sitting down. The players here do not tick by themselves: the tests tick them. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class PerchTests {
    private static final BlockPos AT = new BlockPos(2, 2, 2);

    /** Facing south on a floor, with a wall of {@code high} blocks in the next cell, {@code up} blocks off the floor. */
    private static ServerPlayer player(GameTestHelper test, int high, double up) {
        // The template is a speck: whatever stood here before goes.
        for (var at : BlockPos.betweenClosed(1, 1, 0, 3, 7, 4)) test.setBlock(at.immutable(), Blocks.AIR);
        for (int z = 1; z <= 4; z++) test.setBlock(new BlockPos(2, 1, z), Blocks.STONE);
        for (int y = 0; y < 5; y++) test.setBlock(AT.above(y).south(), y < high ? Blocks.STONE : Blocks.AIR);
        var player = ServerTests.person(test);
        var at = test.absoluteVec(AT.getBottomCenter()).add(0, up, up > 0 ? 0.19 : 0);
        player.moveTo(at.x, at.y, at.z, 0, 0);
        player.setOnGround(up == 0);
        return player;
    }

    private static void run(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) Perch.tick(player);
    }

    private static double up(GameTestHelper test, ServerPlayer player) {
        return player.getY() - test.absoluteVec(AT.getBottomCenter()).y;
    }

    private static void state(ServerPlayer player, String key, float value) {
        var state = Injuries.copy(Injuries.of(player));
        state.put(key, value);
        player.setData(Injuries.STATE, state);
    }

    @GameTest(template = "empty", batch = "perch")
    public static void aTwoBlockWallIsClimbedButNotWithABrokenArmNorThroughACeiling(GameTestHelper test) {
        var player = player(test, 2, 1.2);
        state(player, "right_forearm.bone", 1);
        Perch.ask(player, Perch.ASK_CLIMB);
        test.assertTrue(Perch.of(player) == null, "climbed on a broken arm");
        state(player, "right_forearm.bone", 0);
        test.setBlock(AT.above(3).south(), Blocks.STONE);
        Perch.ask(player, Perch.ASK_CLIMB);
        test.assertTrue(Perch.of(player) == null, "climbed into a ceiling");
        test.setBlock(AT.above(3).south(), Blocks.AIR);
        Perch.ask(player, Perch.ASK_CLIMB);
        test.assertTrue(Perch.kind(player) == Perch.CLIMB, "did not take hold");
        double highest = up(test, player);
        for (int i = 0; i < 90 && Perch.of(player) != null; i++) {
            Perch.tick(player);
            test.assertTrue(player.level().noCollision(player, player.getBoundingBox().deflate(0.01)), "in the wall at " + up(test, player));
            test.assertTrue(up(test, player) - highest < 0.35, "jumped");
            highest = up(test, player);
        }
        test.assertTrue(Perch.of(player) == null && Math.abs(up(test, player) - 2) < 0.05, "not on top: " + up(test, player));
        test.assertTrue(player.getZ() > test.absoluteVec(AT.south().getCenter()).z - 0.5, "not over the edge");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "perch")
    public static void aRimIsCaughtFallingAndLostWhenTheBlockGoesAndTheFallCountsFromThere(GameTestHelper test) {
        var player = player(test, 3, 1.1);
        player.fallDistance = 30;
        Perch.ask(player, Perch.ASK_GRAB);
        test.assertTrue(Perch.of(player) == null, "caught after thirty blocks");
        Perch.ask(player, Perch.ASK_CLIMB);
        test.assertTrue(Perch.of(player) == null, "a climb broke a fall of thirty blocks");
        var other = player(test, 3, 1.1);
        state(other, "left_forearm.bone", 1);
        Perch.ask(other, Perch.ASK_GRAB);
        test.assertTrue(Perch.of(other) == null, "caught with a broken arm");
        state(other, "left_forearm.bone", 0);
        other.fallDistance = 1.5f;
        Perch.ask(other, Perch.ASK_GRAB);
        test.assertTrue(Perch.kind(other) == Perch.HANG, "missed an easy one");
        run(other, 12);
        test.assertTrue(Math.abs(up(test, other) - (3 - Perch.HANGS)) < 0.05 && other.fallDistance == 0, "hangs at " + up(test, other));
        Perch.ask(other, Perch.ASK_LEFT);
        run(other, 20);
        test.assertTrue(Perch.kind(other) == Perch.HANG && Math.abs(other.getX() - test.absoluteVec(AT.getCenter()).x) < 0.55, "went past the end of the rim");
        Perch.ask(other, Perch.ASK_STILL);
        other.moveTo(test.absoluteVec(AT.getBottomCenter()).x, other.getY(), other.getZ(), 0, 0);
        double was = other.getY();
        test.setBlock(AT.above(2).south(), Blocks.AIR);
        run(other, 1);
        test.assertTrue(Perch.of(other) == null && other.getY() == was && other.fallDistance == 0, "still holds on to nothing");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "perch")
    public static void lettingOneselfDownEndsHangingAndStrengthRunsOut(GameTestHelper test) {
        var player = player(test, 0, 0);
        // On top of a wall, the drop behind.
        for (int y = 0; y < 3; y++) test.setBlock(AT.above(y), Blocks.STONE);
        var on = test.absoluteVec(AT.above(3).getBottomCenter());
        player.moveTo(on.x, on.y, on.z + 0.3, 0, 0);
        for (int y = 0; y < 3; y++) test.setBlock(AT.above(y).south(), Blocks.AIR);
        player.setYRot(180);
        Perch.ask(player, Perch.ASK_LOWER);
        test.assertTrue(Perch.kind(player) == Perch.LOWER, "did not start down");
        for (int i = 0; i < 90 && Perch.kind(player) == Perch.LOWER; i++) Perch.tick(player);
        run(player, 12);
        test.assertTrue(Perch.kind(player) == Perch.HANG && Math.abs(up(test, player) - (3 - Perch.HANGS)) < 0.06, Perch.kind(player) + " at " + up(test, player));
        for (int i = 0; i < 2000 && Perch.of(player) != null; i++) Perch.tick(player);
        test.assertTrue(Perch.of(player) == null, "hangs for ever");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "perch")
    public static void sittingRestsAndEndsWithWhateverShould(GameTestHelper test) {
        var player = player(test, 0, 0);
        Perch.ask(player, Perch.ASK_SIT);
        test.assertTrue(Perch.sitting(player) && Perch.of(player).arg() == 0, "did not sit down on the floor");
        state(player, "vital.oxygen", 0.3f);
        run(player, Perch.SITS + 100);
        test.assertTrue(Vitals.get(player, "vital.oxygen") < 0.2f, "no breath back: " + Vitals.get(player, "vital.oxygen"));

        var other = new CompoundTag();
        player.saveWithoutId(other);
        var loaded = ServerTests.person(test);
        loaded.load(other);
        test.assertTrue(Perch.of(loaded) == null, "sitting came back from the save");

        Perch.hit(player, 0.5f);
        test.assertTrue(Perch.of(player) == null, "sat on through a blow");
        Perch.ask(player, Perch.ASK_SIT);
        state(player, "vital.out", 1);
        run(player, 1);
        test.assertTrue(Perch.of(player) == null, "sat on, knocked out");
        state(player, "vital.out", 0);
        Perch.ask(player, Perch.ASK_SIT);
        run(player, 1);
        test.setBlock(AT, Blocks.WATER);
        player.baseTick();
        run(player, 1);
        test.assertTrue(Perch.of(player) == null, "sat on in water");
        test.setBlock(AT, Blocks.AIR);
        player.baseTick();
        player.setOnGround(true);
        Perch.ask(player, Perch.ASK_SIT);
        run(player, 1);
        test.setBlock(AT.below(), Blocks.AIR);
        run(player, 1);
        test.assertTrue(Perch.of(player) == null, "sat on air");

        // At the end of the floor the legs hang over, and getting up takes a moment.
        test.setBlock(AT.below(), Blocks.STONE);
        test.setBlock(AT.below().south(), Blocks.AIR);
        test.setBlock(AT.below(2).south(), Blocks.AIR);
        player.moveTo(player.getX(), player.getY(), test.absoluteVec(AT.getCenter()).z + 0.3, 0, 0);
        Perch.ask(player, Perch.ASK_SIT);
        test.assertTrue(Perch.sitting(player) && Perch.of(player).arg() > 0.7f, "no drop seen: " + Perch.of(player));
        Perch.ask(player, Perch.ASK_STAND);
        run(player, 1);
        test.assertTrue(Perch.kind(player) == Perch.RISE, "up in no time");
        run(player, Perch.SITS + Perch.WEAKLY + 1);
        test.assertTrue(Perch.of(player) == null, "never got up");
        test.succeed();
    }
}
