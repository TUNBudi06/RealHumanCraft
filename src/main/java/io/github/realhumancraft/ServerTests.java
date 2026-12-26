package io.github.realhumancraft;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runs on a real server without any client code: ./gradlew runGameTestServer */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class ServerTests {
    @GameTest(template = "empty")
    public static void serverComputesBodiesInRust(GameTestHelper test) {
        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        test.runAfterDelay(5, () -> {
            var body = BodyBatch.SERVER.read(cow);
            test.assertTrue(Engine.isRust(), "Rust not loaded: " + Engine.error());
            test.assertTrue(body != null && Math.abs(body.mass() - 122.47f) < 0.1f, "wrong cow mass: " + body);
            test.assertTrue(Skeletons.loaded.files().size() > 80, "skeleton files missing");
            // Runs the death message code, which must not touch client classes.
            cow.hurt(test.getLevel().damageSources().generic(), 1000);
            test.assertTrue(cow.isDeadOrDying(), "cow survived");
            RealHumanCraft.LOG.info("Server batch: {} bodies, {} us", BodyBatch.SERVER.count(), BodyBatch.SERVER.micros());
            test.succeed();
        });
    }

    private ServerTests() {}
}
