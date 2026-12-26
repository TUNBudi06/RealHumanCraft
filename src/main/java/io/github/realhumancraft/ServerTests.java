package io.github.realhumancraft;

import java.util.LinkedHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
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

    /** Every wound on every kind of creature, with the data files that ship in the jar. */
    @GameTest(template = "empty")
    public static void everyCreatureCanBeWounded(GameTestHelper test) {
        var level = test.getLevel();
        int kinds = 0, hits = 0;
        long start = System.nanoTime();
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            if (type == EntityType.ARMOR_STAND || !(type.create(level) instanceof LivingEntity victim)) continue;
            kinds++;
            victim.moveTo(test.absoluteVec(new Vec3(1, 1, 1)));
            var anatomy = Anatomy.of(victim);
            for (String region : anatomy.regions()) {
                for (var kind : Injuries.Kind.values()) {
                    var result = Injuries.hit(victim, new Injuries.Blow(kind, 5 * victim.getMaxHealth() / 20, region, null, null));
                    test.assertTrue(result.region().equals(region), type + ": aimed at " + region + ", hit " + result.region());
                    hits++;
                }
            }
            for (int i = 0; i < 60; i++, hits += anatomy.regions().size()) {
                for (String region : anatomy.regions()) Injuries.hit(victim, new Injuries.Blow(Injuries.Kind.PROJECTILE, 5 * victim.getMaxHealth(), region, null, null));
            }
            for (String organ : anatomy.keys().subList(anatomy.regions().size() * Anatomy.CHANNELS.size(), anatomy.keys().size())) {
                test.assertTrue(Injuries.of(victim).getOrDefault(organ, 0f) > 0, type + ": nothing ever reaches the " + organ);
            }
        }
        RealHumanCraft.LOG.info("{} hits on {} creatures, {} us per hit", hits, kinds, (System.nanoTime() - start) / 1000 / hits);
        test.assertTrue(kinds > 80 && Anatomy.count() == 90, kinds + " creatures, " + Anatomy.count() + " files");
        test.succeed();
    }

    /** The way damage travels in play: from Minecraft's own damage to a wound of the right kind. */
    @GameTest(template = "empty")
    public static void damageBecomesTheRightWound(GameTestHelper test) {
        var level = test.getLevel();
        var sources = level.damageSources();
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        var wolf = test.spawnWithNoFreeWill(EntityType.WOLF, 1, 1, 2);
        var arrow = EntityType.ARROW.create(level);
        arrow.setPos(zombie.getEyePosition().add(0, -0.5, 0.4));
        arrow.setDeltaMovement(0, 0, -2);
        var expected = new LinkedHashMap<String, DamageSource>();
        expected.put("bruise", sources.mobAttack(zombie));
        expected.put("hole", sources.mobAttack(wolf));
        expected.put("hole ", sources.arrow(arrow, null));
        expected.put("burn", sources.lava());
        expected.put("bone", sources.fall());
        expected.put("cut", sources.explosion(null, null));
        expected.forEach((wound, source) -> {
            var victim = test.spawnWithNoFreeWill(EntityType.VILLAGER, 1, 1, 1);
            victim.hurt(source, 6);
            var state = Injuries.of(victim);
            test.assertTrue(state.keySet().stream().anyMatch(k -> k.endsWith("." + wound.trim())), source + " left " + state);
            victim.discard();
        });
        zombie.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        test.assertTrue(Injuries.kind(sources.mobAttack(zombie)) == Injuries.Kind.CUT, "a sword does not cut");
        test.assertTrue(Injuries.kind(sources.drown()) == null && Injuries.kind(sources.starve()) == null, "hunger or drowning wounds");

        zombie.setHealth(20);
        zombie.hurt(sources.fall(), 12);
        test.assertTrue(Injuries.of(zombie).getOrDefault("left_shin.bone", 0f) >= 1, "a hard fall broke no leg: " + Injuries.of(zombie));
        var saved = zombie.saveWithoutId(new CompoundTag());
        var copy = EntityType.ZOMBIE.create(level);
        copy.load(saved);
        test.assertTrue(Injuries.of(copy).equals(Injuries.of(zombie)), "wounds are lost when the world is saved");

        // Without Rust there are still wounds, only simpler ones.
        Engine.select(false);
        Injuries.hit(copy, new Injuries.Blow(Injuries.Kind.CUT, 4, "chest", null, null));
        Engine.select(true);
        test.assertTrue(Injuries.of(copy).get("chest.cut") > 0.5f && Injuries.of(copy).containsKey("left_shin.bone"), "fallback: " + Injuries.of(copy));
        test.succeed();
    }

    private ServerTests() {}
}
