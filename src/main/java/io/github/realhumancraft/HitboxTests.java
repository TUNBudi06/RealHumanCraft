package io.github.realhumancraft;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Arrows and thrown things meet a body where it is drawn, not where it would stand. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class HitboxTests {
    private interface Setup {
        LivingEntity in(GameTestHelper test);
    }

    @SuppressWarnings("unchecked")
    private static Mob mob(GameTestHelper test, EntityType<?> type) {
        var mob = test.spawnWithNoFreeWill((EntityType<Mob>) type, 2, 1, 4);
        mob.setPersistenceRequired();
        return mob;
    }

    private static LivingEntity out(LivingEntity body) {
        Fallen.tumble((Mob) body, DeathPayload.quiet(body, DeathPayload.Manner.LIMP));
        Fallen.mark(body, "vital.out", 1000);
        return body;
    }

    private static LivingEntity dead(LivingEntity body) {
        body.kill();
        return body;
    }

    // Given 400 ticks: the chunks of a test can take more than the usual 100 to start ticking on a busy server.

    /** Lets it come to rest, then shoots through the air it would stand in, and down onto one part. */
    private static void check(GameTestHelper test, Setup setup) {
        ServerTests.alive(test, () -> {
            ServerTests.floor(test, 0);
            var body = setup.in(test);
            test.runAfterDelay(60, () -> {
                // Only a player stays resting by itself, so it is said again right before the shots.
                if (body.getTags().contains("rests")) Fallen.mark(body, Vitals.REST, 1);
                var anatomy = Anatomy.of(body);
                float high = body.getDimensions(net.minecraft.world.entity.Pose.STANDING).height() * 0.93f;
                for (var way : new Vec3[] {new Vec3(3, 0, 0), new Vec3(0, 0, 3)}) {
                    var middle = body.position().add(0, high, 0);
                    test.assertTrue(arrow(test, body, middle.subtract(way), middle.add(way)) == null, "an arrow met the air at " + high + ", ragdoll " + Fallen.of(body) + " box " + body.getBoundingBox().move(body.position().scale(-1)) + " drawn " + Hitboxes.picked(body).move(body.position().scale(-1)) + " state " + Injuries.of(body));
                    var met = Throws.meet(test.getLevel(), middle.subtract(way), middle.add(way), body, null, false);
                    test.assertTrue(met == null || met.who() != body, "a thrown thing met the air: " + (met == null ? null : met.region()));
                }
                // A ragdoll may come to rest with the head under the chest or the other way round: one of these is on top.
                float[] all = Hitboxes.boxes(body, anatomy);
                String found = "";
                for (var region : new String[] {"head", "chest", "belly"}) {
                    if (!anatomy.regions().contains(region)) continue;
                    int at = anatomy.regions().indexOf(region) * Hitboxes.BOX;
                    var turned = new Vector3f((all[at] + all[at + 3]) / 2, (all[at + 1] + all[at + 4]) / 2, (all[at + 2] + all[at + 5]) / 2)
                            .rotate(new Quaternionf(all[at + 6], all[at + 7], all[at + 8], all[at + 9]));
                    var middle = body.position().add(turned.x + all[at + 10], turned.y + all[at + 11], turned.z + all[at + 12]);
                    Vec3 from = middle.add(0, 1.5, 0), to = middle.add(0, -0.1, 0);
                    var met = Throws.meet(test.getLevel(), from, to, body, null, false);
                    if (met != null && met.who() == body && region.equals(met.region())) {
                        test.assertTrue(arrow(test, body, from, to) != null, "an arrow missed " + region + " at " + middle.subtract(body.position()));
                        found = region;
                        break;
                    }
                    found += " " + region + " met " + (met == null ? null : met.region()) + " at " + middle.subtract(body.position());
                }
                test.assertTrue(!found.startsWith(" "), "from above:" + found);
                if (body instanceof net.minecraft.server.level.ServerPlayer p) test.getLevel().removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                else body.discard();
                test.succeed();
            });
        });
    }

    private static net.minecraft.world.phys.EntityHitResult arrow(GameTestHelper test, LivingEntity body, Vec3 from, Vec3 to) {
        return ProjectileUtil.getEntityHitResult(test.getLevel(), EntityType.MARKER.create(test.getLevel()), from, to, new net.minecraft.world.phys.AABB(from, to).inflate(1), e -> e == body, 0.3f);
    }

    @GameTest(template = "empty", batch = "hitbox", timeoutTicks = 400)
    public static void anUnconsciousVillagerIsMetOnTheGround(GameTestHelper test) {
        check(test, t -> out(mob(t, EntityType.VILLAGER)));
    }

    @GameTest(template = "empty", batch = "hitbox", timeoutTicks = 400)
    public static void aCorpseIsMetOnTheGround(GameTestHelper test) {
        check(test, t -> dead(mob(t, EntityType.VILLAGER)));
    }

    @GameTest(template = "empty", batch = "hitbox", timeoutTicks = 400)
    public static void aRestingVillagerIsMetOnItsBack(GameTestHelper test) {
        check(test, t -> {
            var villager = mob(t, EntityType.VILLAGER);
            villager.addTag("rests");
            return villager;
        });
    }

    @GameTest(template = "empty", batch = "hitbox", timeoutTicks = 400)
    public static void whoKneelsIsMetLower(GameTestHelper test) {
        check(test, t -> {
            var villager = mob(t, EntityType.VILLAGER);
            villager.setData(Grapple.GIVEN, t.getLevel().getGameTime() + 10000);
            Grapple.settle(villager);
            return villager;
        });
    }

    @GameTest(template = "empty", batch = "hitbox", timeoutTicks = 400)
    public static void whoSitsIsMetLower(GameTestHelper test) {
        check(test, t -> {
            var player = ServerTests.person(t);
            var at = t.absoluteVec(new Vec3(2.5, 1, 4.5));
            player.moveTo(at.x, at.y, at.z, 0, 0);
            player.setOnGround(true);
            Perch.ask(player, Perch.ASK_SIT);
            t.assertTrue(Perch.sitting(player), "did not sit down");
            // A made-up player is not among the entities by itself, and nothing could meet it.
            t.getLevel().addNewPlayer(player);
            return player;
        });
    }

    @GameTest(template = "empty", batch = "hitbox", timeoutTicks = 400)
    public static void anUnconsciousCowIsMetOnItsSide(GameTestHelper test) {
        check(test, t -> out(mob(t, EntityType.COW)));
    }

    @GameTest(template = "empty", batch = "hitbox", timeoutTicks = 400)
    public static void aDeadCowIsMetOnItsSide(GameTestHelper test) {
        check(test, t -> dead(mob(t, EntityType.COW)));
    }
}
