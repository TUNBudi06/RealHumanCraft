package io.github.realhumancraft;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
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

    /** Fails every part of Rust on purpose: each must answer with a code, and the game must go on with the fallback. */
    @GameTest(template = "empty")
    public static void rustErrorsNeverStopTheGame(GameTestHelper test) {
        var in = Engine.buffer(64);
        var out = Engine.buffer(64);
        in.asFloatBuffer().put(new float[] {0.6f, 1.8f, 0, 0, 0});
        for (var part : Engine.Part.values()) {
            NativeEngine.panicNext(part.ordinal());
            int result = switch (part) {
                case BODIES -> NativeEngine.step(in, out, 1);
                case HITS -> NativeEngine.bodyHit(in, 5, out, 64);
                case VITALS -> NativeEngine.bodiesLive(in, 5, out, 64);
                case SKIN -> NativeEngine.skinPaint(in, 5, out, 64);
                case RAGDOLLS -> NativeEngine.ragdollTick(in, 5, out, 64);
            };
            test.assertTrue(result == Engine.PANICKED && NativeEngine.lastPanic().contains("on purpose"), part + " gave " + result);
        }
        NativeEngine.panicNext(Engine.Part.BODIES.ordinal());
        Engine.step(in, out, 1);
        test.assertTrue(Math.abs(out.getFloat(0) - 70) < 0.1f && !Engine.Part.BODIES.ready() && Engine.Part.VITALS.ready() && Engine.isRust(), "one part must rest alone");
        var told = new ArrayList<Component>();
        Engine.report(told::add);
        Engine.Part.BODIES.rest(0);
        test.assertTrue(told.size() == 1 && Engine.Part.BODIES.ready(), "players heard " + told);
        test.succeed();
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
                    if (kind == Injuries.Kind.SEVER) continue;
                    var result = Injuries.hit(victim, new Injuries.Blow(kind, 5 * victim.getMaxHealth() / 20, region, null, null));
                    test.assertTrue(result.region().equals(region), type + ": aimed at " + region + ", hit " + result.region());
                    hits++;
                }
            }
            for (int i = 0; i < 60; i++, hits += anatomy.regions().size()) {
                for (String region : anatomy.regions()) Injuries.hit(victim, new Injuries.Blow(Injuries.Kind.PROJECTILE, 5 * victim.getMaxHealth(), region, null, null));
            }
            for (String organ : anatomy.keys().subList(anatomy.regions().size() * Anatomy.CHANNELS.size(), anatomy.keys().size() - anatomy.organs())) {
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

    private static ServerPlayer person(GameTestHelper test) {
        // Has no connection, so nothing can refuse the mod's packets.
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "test")) {
            @Override
            public boolean isInvulnerableTo(DamageSource source) {
                return false;
            }
        };
        player.moveTo(test.absoluteVec(new Vec3(1, 1, 1)));
        try {
            // New players can't be hurt for three seconds, and this one never ticks.
            var protection = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            protection.setAccessible(true);
            protection.setInt(player, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return player;
    }

    private static void wound(LivingEntity body, String key) {
        var state = new HashMap<>(Injuries.of(body));
        state.put(key, 1f);
        body.setData(Injuries.STATE, state);
    }

    @GameTest(template = "empty")
    public static void bleedingKillsSlowlyAndCanBeStopped(GameTestHelper test) {
        for (boolean rust : new boolean[] {true, false}) {
            Engine.select(rust);
            var victim = person(test);
            wound(victim, rust ? "artery_thigh_left" : "left_thigh.lost");
            wound(victim, "left_thigh.bleed");
            int faint = 0, dead = 0;
            float last = victim.getHealth();
            while (victim.isAlive() && dead < 600) {
                Vitals.live(List.of(victim), 1, 0, Vitals.NOTHING);
                dead++;
                if (faint == 0 && Vitals.out(victim)) faint = dead;
                test.assertTrue(victim.getHealth() <= last + 0.01f, "health rose while bleeding after " + dead + " s: " + last + " to " + victim.getHealth() + Injuries.of(victim));
                last = victim.getHealth();
            }
            RealHumanCraft.LOG.info("Rust {}: torn artery, faint after {} s, dead after {} s", rust, faint, dead);
            test.assertTrue(faint > 30 && dead > faint + 5 && dead < 300, "faint " + faint + ", dead " + dead);
        }
        Engine.select(true);

        var saved = person(test);
        wound(saved, "artery_thigh_left");
        Vitals.live(List.of(saved), 40, 0, Vitals.NOTHING);
        Vitals.stabilise(saved);
        Vitals.live(List.of(saved), 600, 2, Vitals.NOTHING);
        test.assertTrue(saved.getHealth() > 19 && Injuries.describe(Injuries.of(saved)).isEmpty(), "not recovered: " + saved.getHealth() + Injuries.of(saved));

        saved.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        wound(saved, "artery_thigh_left");
        Vitals.live(List.of(saved), 300, 0, Vitals.NOTHING);
        test.assertTrue(saved.isAlive() && !Vitals.bleeding(saved) && saved.getOffhandItem().isEmpty(), "the totem did not help");

        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        for (String region : Anatomy.of(cow).regions()) wound(cow, region + ".bleed");
        Vitals.live(List.of(cow), 20, 0, Vitals.NOTHING);
        test.assertTrue(cow.isAlive() && cow.getHealth() < cow.getMaxHealth(), "the cow does not weaken: " + cow.getHealth());
        var herd = IntStream.range(0, 100).mapToObj(i -> {
            var one = EntityType.COW.create(test.getLevel());
            wound(one, Anatomy.of(one).regions().getFirst() + ".cut");
            return one;
        }).toList();
        long start = 0;
        for (int i = 0; i < 150; i++) {
            if (i == 50) start = System.nanoTime();
            Vitals.live(herd, 0.5f, 0, Vitals.NOTHING);
        }
        RealHumanCraft.LOG.info("100 wounded cows: {} us per round, one round every 10 ticks", (System.nanoTime() - start) / 100_000);
        Vitals.live(List.of(cow), 600, 0, Vitals.NOTHING);
        test.assertTrue(!cow.isAlive(), "the cow does not bleed to death");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void disabilitiesLast(GameTestHelper test) {
        var player = person(test);
        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.SEVER, 1, "left_thigh", null, null));
        wound(player, "eye_right");
        Vitals.stabilise(player);
        Vitals.live(List.of(player), 1200, 2, Vitals.NOTHING);
        var state = Injuries.of(player);
        test.assertTrue(state.containsKey("left_thigh.lost") && state.containsKey("left_shin.lost") && state.getOrDefault("eye_right", 0f) > 0.9f, "healed what never heals: " + state);
        test.assertTrue(Vitals.crawls(player) && !Vitals.bleeding(player), "one leg must crawl");

        // Leaving the game and coming back.
        var saved = player.saveWithoutId(new CompoundTag());
        var back = person(test);
        back.load(saved);
        test.assertTrue(Injuries.of(back).equals(state), "a relog changed the body: " + Injuries.of(back));

        // Respawning: kept unless the world says otherwise.
        var reborn = person(test);
        Vitals.keepDisabilities(player, reborn);
        test.assertTrue(Injuries.of(reborn).keySet().containsAll(List.of("left_thigh.lost", "eye_right")) && !Injuries.of(reborn).containsKey("vital.pulse"), "kept: " + Injuries.of(reborn));
        test.assertTrue(ServerConfig.KEEP_DISABILITIES.get(), "must be on by default");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void foodSleepAndHardBlows(GameTestHelper test) {
        var player = person(test);
        for (String need : List.of("protein", "carbs", "vitamins", "water", "sleep")) wound(player, "vital." + need);
        Vitals.live(List.of(player), 0, 0, Nutrition.of(new ItemStack(Items.RABBIT_STEW)));
        test.assertTrue(Vitals.get(player, "vital.protein") < 0.7f && Vitals.get(player, "vital.water") < 0.8f, "a stew feeds nobody: " + Injuries.of(player));
        test.assertTrue(Nutrition.of(new ItemStack(Items.POTION)).water() > 0.3f && Nutrition.of(new ItemStack(Items.STONE)) == null, "wrong food list");
        Vitals.live(List.of(player), 500, 2, Vitals.NOTHING);
        test.assertTrue(Vitals.get(player, "vital.sleep") == 0, "a night in bed is no rest");

        var sources = test.getLevel().damageSources();
        player.hurt(sources.fall(), 6);
        test.assertTrue(player.isAlive() && player.getHealth() > 15, "a small fall costs too much: " + player.getHealth());
        player.invulnerableTime = 0;
        player.hurt(sources.fall(), 40);
        test.assertTrue(!player.isAlive(), "a fall from a tower is survived: " + player.getHealth() + Injuries.of(player));
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void arrowsStayAndWoundsScar(GameTestHelper test) {
        var level = test.getLevel();
        var victim = person(test);
        var arrow = EntityType.ARROW.create(level);
        arrow.pickup = AbstractArrow.Pickup.ALLOWED;
        arrow.setPos(victim.position().add(0, 1.2, 0.5));
        arrow.setDeltaMovement(0, 0, -0.8);
        victim.hurt(level.damageSources().arrow(arrow, null), 3);
        var stuck = Stuck.of(victim);
        test.assertTrue(stuck.size() == 1 && Math.abs(stuck.getFirst().point().y - 1.2) < 0.2 && stuck.getFirst().region().equals("chest"), "an arrow in the chest: " + stuck);
        test.assertTrue(Vitals.get(victim, "chest.stuck") == 1 && !Marks.of(victim).isEmpty(), "body and skin don't know about it: " + Injuries.of(victim));
        Vitals.live(List.of(victim), 200, 2, Vitals.NOTHING);
        test.assertTrue(Vitals.get(victim, "chest.hole") > 0, "it healed around the arrow");

        var back = person(test);
        back.load(victim.saveWithoutId(new CompoundTag()));
        test.assertTrue(Stuck.of(back).size() == 1 && ItemStack.matches(Stuck.of(back).getFirst().item(), stuck.getFirst().item()) && Marks.of(back).equals(Marks.of(victim)), "a relog lost arrows or marks");

        // It never ticks, so the blow would stay fresh forever and break off every action.
        victim.hurtTime = 0;
        int now = level.getServer().getTickCount();
        test.assertTrue(Actions.start(victim, victim, Actions.Kind.SNAP), "could not snap it");
        Actions.tick(now + 200);
        test.assertTrue(Stuck.of(victim).size() == 1 && !Stuck.of(victim).getFirst().whole(), "the tip must stay");
        Actions.start(victim, victim, Actions.Kind.TOOL);
        Actions.tick(now + 400);
        test.assertTrue(Stuck.of(victim).isEmpty() && Vitals.get(victim, "chest.stuck") == 0, "tongs don't get the tip");
        Actions.start(back, back, Actions.Kind.PULL);
        Actions.tick(now + 400);
        test.assertTrue(Stuck.of(back).isEmpty() && back.getInventory().contains(new ItemStack(Items.ARROW)) && Vitals.get(back, "chest.bleed") > 0.3f, "pulling by hand: " + Injuries.of(back));

        Injuries.hit(victim, new Injuries.Blow(Injuries.Kind.CUT, 4, "left_forearm", null, null));
        // Everything heals at once.
        victim.setData(Injuries.STATE, new HashMap<>(Map.of("vital.protein", 0f)));
        Vitals.live(List.of(victim), 1, 0, Vitals.NOTHING);
        test.assertTrue(Marks.of(victim).stream().anyMatch(m -> m.region().equals("left_forearm") && m.peak() == 0), "no scar is left: " + Marks.of(victim));
        Actions.clear();
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void poisonGoesIntoTheBlood(GameTestHelper test) {
        var player = person(test);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 900));
        test.assertTrue(!player.hasEffect(MobEffects.POISON) && Vitals.get(player, "vital.venom") > 0.4f, "venom: " + Injuries.of(player));
        // The same cloud a tick later adds nothing to speak of.
        float once = Vitals.get(player, "vital.venom");
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 900));
        test.assertTrue(Vitals.get(player, "vital.venom") < once + 0.01f, "counted twice");
        Things.ANTIDOTE.finishUsingItem(new ItemStack(Things.ANTIDOTE), test.getLevel(), player);
        test.assertTrue(Vitals.get(player, "vital.venom") < 0.1f, "the antidote does nothing");

        Injuries.hit(player, new Injuries.Blow(Injuries.Kind.BLUNT, 1, "left_shin", null, null));
        player.addEffect(new MobEffectInstance(MobEffects.WITHER, 200));
        test.assertTrue(Vitals.get(player, "left_shin.wither") > 0.2f, "wither: " + Injuries.of(player));
        Vitals.live(List.of(player), 600, 0, Vitals.NOTHING);
        test.assertTrue(Vitals.get(player, "belly.wither") > 0, "it does not spread: " + Injuries.of(player));

        var cow = test.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
        cow.addEffect(new MobEffectInstance(MobEffects.POISON, 900));
        test.assertTrue(cow.hasEffect(MobEffects.POISON), "animals keep Minecraft's poison");
        test.succeed();
    }

    private ServerTests() {}
}
