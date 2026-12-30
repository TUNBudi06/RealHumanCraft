package io.github.realhumancraft;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Going flat on the belly, how loud a step is and what a hurt leg costs a jump. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class ProneTests {
    private static final BlockPos AT = new BlockPos(2, 2, 2);

    private static ServerPlayer player(GameTestHelper test, Block floor) {
        test.setBlock(AT.below(), floor);
        var player = ServerTests.person(test);
        var at = test.absoluteVec(AT.getBottomCenter());
        player.moveTo(at.x, at.y, at.z, 0, 0);
        player.setOnGround(true);
        return player;
    }

    /** Past the knees, and then what every tick would do. */
    private static void flat(GameTestHelper test, ServerPlayer player, Runnable then) {
        Prone.ask(player, 0);
        test.startSequence().thenWaitUntil(() -> test.assertTrue(Prone.flat(player), "still on the knees")).thenExecute(() -> {
            Prone.tick(player);
            Vitals.checkSize(player);
            then.run();
        }).thenSucceed();
    }

    private static void leave(GameTestHelper test, ServerPlayer player) {
        test.getLevel().removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
    }

    private static void state(ServerPlayer player, String key, float value) {
        Map<String, Float> state = new HashMap<>(Injuries.of(player));
        state.put(key, value);
        player.setData(Injuries.STATE, state);
    }

    @GameTest(template = "empty", batch = "prone")
    public static void proneFitsAOneBlockGapAndNeverGetsUpIntoIt(GameTestHelper test) {
        var player = player(test, Blocks.STONE);
        flat(test, player, () -> {
            test.assertTrue(player.getForcedPose() == Pose.SWIMMING, "not as low as a swimmer");
            player.setPose(Pose.SWIMMING);
            test.setBlock(AT.above(), Blocks.STONE);
            test.assertTrue(player.level().noCollision(player, player.getDimensions(Pose.SWIMMING).makeBoundingBox(player.position()).deflate(1e-7)), "does not fit");
            Prone.ask(player, 0);
            test.assertTrue(Prone.down(player), "got up into the ceiling");
            test.setBlock(AT.above(), Blocks.AIR);
            Prone.ask(player, 0);
            test.assertTrue(!Prone.down(player), "can't get up in the open");
        });
    }

    @GameTest(template = "empty", batch = "prone")
    public static void nothingLeavesABodyStuckProne(GameTestHelper test) {
        var player = player(test, Blocks.STONE);
        down(test, player);
        // Made-up players can't ride; tied stands for whatever holds someone.
        Posture.set(player, new Posture(Posture.TIED, -1, 0, 0, 0, 0, 0));
        ends(test, player, "tied");
        Posture.clear(player, Posture.TIED);
        down(test, player);
        state(player, "vital.out", 10);
        ends(test, player, "knocked out");
        player.setData(Injuries.STATE, new HashMap<>());
        down(test, player);
        player.kill();
        ends(test, player, "dead");
        test.succeed();
    }

    private static void down(GameTestHelper test, ServerPlayer player) {
        player.setOnGround(true);
        Prone.ask(player, 0);
        test.assertTrue(Prone.down(player), "did not get down");
    }

    private static void ends(GameTestHelper test, ServerPlayer player, String by) {
        Prone.tick(player);
        Vitals.checkSize(player);
        test.assertTrue(!Prone.down(player) && player.getForcedPose() != Pose.SWIMMING, "still prone when " + by);
        test.assertTrue(player.getAttributeValue(Attributes.JUMP_STRENGTH) > 0.1, "can't jump when " + by);
    }

    @GameTest(template = "empty", batch = "prone")
    public static void waterEndsProne(GameTestHelper test) {
        var player = player(test, Blocks.STONE);
        down(test, player);
        test.setBlock(AT, Blocks.WATER);
        player.baseTick();
        test.assertTrue(player.isInWater(), "stayed dry");
        ends(test, player, "in water");
        test.setBlock(AT, Blocks.AIR);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "prone")
    public static void beingCarriedEndsProne(GameTestHelper test) {
        var player = player(test, Blocks.STONE);
        down(test, player);
        var carrier = ServerTests.person(test);
        // Put in the hands straight away: taking hold needs a limp body, which would end it by itself.
        Carry.set(carrier, player, Carry.Mode.DRAG);
        ends(test, player, "carried");
        Carry.set(carrier, player, Carry.Mode.NONE);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pronebite", timeoutTicks = 1200)
    public static void aZombieBitesSomeoneProne(GameTestHelper test) {
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) test.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        ServerTests.alive(test, () -> {
            var player = ServerTests.person(test);
            var at = test.absoluteVec(new BlockPos(1, 1, 1).getBottomCenter());
            player.moveTo(at.x, at.y, at.z, 0, 0);
            test.getLevel().addNewPlayer(player);
            player.setOnGround(true);
            Prone.ask(player, 0);
            var zombie = test.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 1));
            zombie.igniteForSeconds(60);
            test.succeedWhen(() -> {
                player.setOnGround(true);
                Prone.tick(player);
                Vitals.checkSize(player);
                test.assertTrue(Prone.down(player), "got up");
                test.assertTrue(Vitals.get(player, "vital.bites") > 0, "not bitten: " + zombie.distanceTo(player) + " blocks off, " + Injuries.of(player));
                zombie.discard();
                leave(test, player);
            });
        });
    }

    @GameTest(template = "empty", batch = "prone")
    public static void proneSurvivesASaveAndWakesUpFlat(GameTestHelper test) {
        var player = player(test, Blocks.STONE);
        down(test, player);
        var saved = player.saveWithoutId(new CompoundTag());
        var back = ServerTests.person(test);
        back.load(saved);
        test.assertTrue(Prone.flat(back), "got up by being saved");
        // Without the flag, in a gap, it is put back rather than stood up.
        back.setData(Prone.TYPE, new Prone(false, 0, 0, 0));
        test.setBlock(AT.above(), Blocks.STONE);
        back.setPose(Pose.SWIMMING);
        back.setOnGround(true);
        Prone.tick(back);
        test.assertTrue(Prone.down(back), "left standing under a block");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "prone")
    public static void creepingOnWoolIsNotHeardWhereAStepIs(GameTestHelper test) {
        var player = player(test, Blocks.WHITE_WOOL);
        // Blocks away, against how far a zombie hears someone as loud as can be.
        float there = 11f / 32;
        player.setShiftKeyDown(true);
        test.assertTrue(Undead.loudness(player) < there, "wool " + Undead.loudness(player));
        test.setBlock(AT.below(), Blocks.GRAVEL);
        test.assertTrue(Undead.loudness(player) > there, "gravel " + Undead.loudness(player));
        float onGravel = Undead.loudness(player);
        test.setBlock(AT.below(), Blocks.GRASS_BLOCK);
        float onGrass = Undead.loudness(player);
        player.setShiftKeyDown(false);
        float walking = Undead.loudness(player);
        player.setShiftKeyDown(true);
        test.assertTrue(walking > onGrass + 0.2f && onGravel > onGrass + 0.2f, "walk on grass " + walking + ", creep " + onGrass + ", on gravel " + onGravel);
        test.setBlock(AT.below(), Blocks.STONE);
        test.assertTrue(walking < 0.45f, "grass is not quieter than stone");
        test.assertTrue(Undead.loudness(player) < there, "creeping on stone " + Undead.loudness(player));
        player.setShiftKeyDown(false);
        test.assertTrue(Undead.loudness(player) > there, "walking on stone " + Undead.loudness(player));
        test.succeed();
    }

    @GameTest(template = "empty", batch = "prone")
    public static void aHurtLegJumpsLower(GameTestHelper test) {
        var player = player(test, Blocks.STONE);
        double sound = player.getAttributeValue(Attributes.JUMP_STRENGTH);
        state(player, "left_shin.bone", 0.8f);
        Gait.apply(player);
        test.assertTrue(player.getAttributeValue(Attributes.JUMP_STRENGTH) < sound * 0.95, "jumps " + player.getAttributeValue(Attributes.JUMP_STRENGTH));
        test.succeed();
    }

    @GameTest(template = "empty", batch = "prone")
    public static void crawlingOnAWoundInGravelDirtiesIt(GameTestHelper test) {
        var player = player(test, Blocks.GRAVEL);
        state(player, "belly.cut", 0.4f);
        Prone.rub(player);
        test.assertTrue(Vitals.get(player, "belly.infection") > 0 && Vitals.get(player, "belly.bleed") > 0, "clean: " + Injuries.of(player));
        test.succeed();
    }
}
