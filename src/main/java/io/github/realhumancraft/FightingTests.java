package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Blows that wind up, and the blade that has to meet what it hurts. */
@GameTestHolder(RealHumanCraft.ID)
@PrefixGameTestTemplate(false)
public final class FightingTests {
    /** Where the villagers stand, and the one who strikes in front of them, looking back. */
    private static final Vec3 THERE = new Vec3(2, 1, 4);
    private static final double APART = 1.3;

    /** A made-up player with a weapon, whose attributes count although it never ticks. */
    private static ServerPlayer striker(GameTestHelper test, ItemStack weapon) {
        var player = ServerTests.person(test);
        var at = test.absoluteVec(THERE.add(0, 0, APART));
        player.moveTo(at.x, at.y, at.z, 180, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        var held = player.getMainHandItem();
        held.forEachModifier(EquipmentSlot.MAINHAND, (what, modifier) -> player.getAttribute(what).addOrUpdateTransientModifier(modifier));
        return player;
    }

    @SuppressWarnings("unchecked")
    private static Mob mob(GameTestHelper test, EntityType<?> type) {
        return ServerTests.facing(test, (EntityType<Mob>) type);
    }

    private static LivingEntity target(GameTestHelper test, Vec3 at) {
        var villager = ServerTests.facing(test, EntityType.VILLAGER);
        var place = test.absoluteVec(at);
        villager.moveTo(place.x, place.y, place.z, 0, 0);
        return villager;
    }

    /** The middle of a region's box, in the world. */
    private static Vec3 middle(LivingEntity body, String region) {
        var anatomy = Anatomy.of(body);
        float[] all = Hitboxes.boxes(body, anatomy);
        int at = anatomy.regions().indexOf(region) * Hitboxes.BOX;
        var p = new Vector3f((all[at] + all[at + 3]) / 2, (all[at + 1] + all[at + 4]) / 2, (all[at + 2] + all[at + 5]) / 2);
        new Quaternionf(all[at + 6], all[at + 7], all[at + 8], all[at + 9]).transform(p);
        return body.position().add(p.x + all[at + 10], p.y + all[at + 11], p.z + all[at + 12]);
    }

    private static void look(ServerPlayer player, Vec3 at) {
        var way = at.subtract(player.getEyePosition());
        player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        player.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        player.yHeadRot = player.yBodyRot = player.getYRot();
    }

    /** One whole blow, at once. */
    private static void strike(ServerPlayer player, int direction, Runnable each) {
        Fighting.press(player, direction);
        Fighting.press(player, Fighting.LET_GO);
        for (int i = 0; i < 80 && Fighting.busy(player); i++) {
            each.run();
            Fighting.tick(player.server);
        }
    }

    private static void strike(ServerPlayer player, int direction) {
        strike(player, direction, () -> {});
    }

    private static boolean hurt(LivingEntity body, String region) {
        return Injuries.of(body).keySet().stream().anyMatch(k -> k.startsWith(region + ".") || region.equals("arm") && (k.contains("_forearm.") || k.contains("_upper_arm."))
                || region.equals("trunk") && (k.startsWith("chest.") || k.startsWith("belly.")));
    }

    @GameTest(template = "empty", batch = "fight1")
    public static void aimedBlowsHitWhatTheyAreAimedAt(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var wrong = new ArrayList<String>();
        var cases = new Object[][] {{"head", "head", Fighting.THRUST}, {"head", "head", Fighting.RIGHT}, {"head", "head", Fighting.OVER},
                {"chest", "trunk", Fighting.THRUST}, {"left_forearm", "arm", Fighting.THRUST}, {"left_upper_arm", "arm", Fighting.THRUST}};
        for (boolean walks : new boolean[] {false, true}) {
            for (var c : cases) {
                var villager = target(test, THERE);
                var player = striker(test, new ItemStack(Items.IRON_SWORD));
                look(player, middle(villager, (String) c[0]));
                int[] tick = {0};
                strike(player, (int) c[2], () -> {
                    if (!walks) return;
                    // Sideways at a walk, with swinging legs and arms; the striker keeps looking at it.
                    villager.setPos(villager.position().add(0.03, 0, 0));
                    villager.walkAnimation.update(1, 0.4f);
                    tick[0]++;
                    look(player, middle(villager, (String) c[0]));
                });
                if (!hurt(villager, (String) c[1])) wrong.add(c[0] + " by move " + c[2] + (walks ? " walking: " : ": ") + Injuries.of(villager).keySet());
                villager.discard();
            }
        }
        // Looking down with bare hands kicks.
        var villager = target(test, THERE);
        var player = striker(test, ItemStack.EMPTY);
        // A made-up player does not step into a blow, so it starts where the step would end.
        player.setPos(player.position().add(0, 0, -0.4));
        look(player, middle(villager, "left_thigh"));
        strike(player, Fighting.ANY);
        if (Injuries.of(villager).keySet().stream().noneMatch(k -> k.contains("_thigh.") || k.contains("_shin."))) wrong.add("kick: " + Injuries.of(villager).keySet() + " pitch " + player.getXRot());
        villager.discard();
        test.assertTrue(wrong.isEmpty(), "missed: " + wrong);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "fight2")
    public static void wallsStopBladesAndOnlyWideCutsReachAside(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var villager = target(test, THERE);
        var player = striker(test, new ItemStack(Items.IRON_SWORD));
        player.moveTo(player.getX(), player.getY(), player.getZ() + 0.4, 180, 0);
        look(player, middle(villager, "chest"));
        var wall = new BlockPos(2, 1, 5);
        test.setBlock(wall.getX(), 1, wall.getZ(), Blocks.STONE);
        test.setBlock(wall.getX(), 2, wall.getZ(), Blocks.STONE);
        strike(player, Fighting.THRUST);
        test.assertTrue(Injuries.of(villager).isEmpty(), "hit through a wall: " + Injuries.of(villager));
        test.setBlock(wall.getX(), 1, wall.getZ(), Blocks.AIR);
        test.setBlock(wall.getX(), 2, wall.getZ(), Blocks.AIR);
        villager.discard();

        // Nothing in front, someone off to the right.
        var found = new boolean[2];
        for (int i = 0; i < 2; i++) {
            var one = striker(test, new ItemStack(Items.IRON_SWORD));
            one.setXRot(10);
            var right = Vec3.directionFromRotation(0, one.getYRot() + 55).scale(1.2);
            var side = target(test, THERE);
            side.setPos(one.position().add(right));
            strike(one, i == 0 ? Fighting.RIGHT : Fighting.THRUST);
            found[i] = !Injuries.of(side).isEmpty();
            side.discard();
        }
        test.assertTrue(found[0] && !found[1], "a wide cut reaches aside " + found[0] + ", a thrust " + found[1]);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "fight3")
    public static void theBladeKeepsMinecraftsRules(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var level = test.getLevel();
        var enchantments = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        float[] amount = {0};
        int[] attacks = {0};
        Consumer<LivingIncomingDamageEvent> damage = e -> {
            // Without what the blade adds for how it met.
            if (Fighting.landing != null) amount[0] = e.getAmount() / Fighting.landing.force();
        };
        Consumer<AttackEntityEvent> attack = e -> attacks[0]++;
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingIncomingDamageEvent.class, damage);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, AttackEntityEvent.class, attack);
        try {
            var villager = target(test, THERE);
            var plain = striker(test, new ItemStack(Items.IRON_SWORD));
            look(plain, middle(villager, "chest"));
            strike(plain, Fighting.THRUST);
            float usual = amount[0];
            test.assertTrue(usual > 4 && attacks[0] == 1, "no vanilla attack: " + usual + ", events " + attacks[0]);
            test.assertTrue(plain.getMainHandItem().getDamageValue() > 0, "no wear");
            villager.discard();

            var sword = new ItemStack(Items.IRON_SWORD);
            sword.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), 5);
            sword.enchant(enchantments.getOrThrow(Enchantments.FIRE_ASPECT), 2);
            villager = target(test, THERE);
            var keen = striker(test, sword);
            look(keen, middle(villager, "chest"));
            strike(keen, Fighting.THRUST);
            test.assertTrue(amount[0] > usual + 2 && villager.isOnFire(), "enchantments: " + amount[0] + " against " + usual + ", burns " + villager.isOnFire());
            villager.discard();

            villager = target(test, THERE);
            var maker = striker(test, new ItemStack(Items.IRON_SWORD));
            maker.getAbilities().instabuild = true;
            look(maker, middle(villager, "chest"));
            strike(maker, Fighting.THRUST);
            test.assertTrue(maker.getMainHandItem().getDamageValue() == 0 && hurt(villager, "trunk"), "creative");
            villager.discard();

            boolean pvp = level.getServer().isPvpAllowed();
            level.getServer().setPvpAllowed(false);
            var friend = striker(test, ItemStack.EMPTY);
            friend.moveTo(test.absoluteVec(THERE));
            var bully = striker(test, new ItemStack(Items.IRON_SWORD));
            look(bully, friend.getEyePosition().subtract(0, 0.5, 0));
            // A made-up player is in no list of the level.
            level.addNewPlayer(friend);
            strike(bully, Fighting.THRUST);
            bully.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            // Within reach of a hand, which is shorter than a sword's.
            bully.moveTo(test.absoluteVec(THERE.add(0, 0, 1.3)));
            look(bully, friend.getEyePosition().subtract(0, 0.5, 0));
            boolean held = Grapple.reach(bully) != null;
            level.getServer().setPvpAllowed(true);
            boolean could = Grapple.reach(bully) == friend;
            level.getServer().setPvpAllowed(pvp);
            boolean spared = Injuries.of(friend).keySet().stream().allMatch(k -> k.startsWith("vital."));
            friend.remove(net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            test.assertTrue(spared, "hit although PvP is off: " + Injuries.of(friend));
            test.assertTrue(!held && could, "taken hold of with PvP off: " + held + ", with PvP on: " + could);

            // Pressing all the time strikes no faster than one blow after the other.
            var spammer = striker(test, new ItemStack(Items.IRON_SWORD));
            int before = Fighting.started;
            for (int i = 0; i < 20; i++) Fighting.press(spammer, Fighting.ANY);
            test.assertTrue(Fighting.started == before + 1, "blows at once: " + (Fighting.started - before));
            for (int i = 0; i < 100; i++) {
                Fighting.press(spammer, Fighting.ANY);
                Fighting.press(spammer, Fighting.LET_GO);
                Fighting.tick(level.getServer());
            }
            int blows = Fighting.started - before;
            RealHumanCraft.LOG.info("A sword, clicked every tick for 100 ticks, strikes {} times", blows);
            test.assertTrue(blows <= 10, "too fast: " + blows);
            for (int i = 0; i < 100 && Fighting.busy(spammer); i++) Fighting.tick(level.getServer());

            // What a client says it hit does not count.
            villager = target(test, THERE);
            var cheat = test.makeMockServerPlayerInLevel();
            cheat.attack(villager);
            boolean refused = Injuries.of(villager).isEmpty();
            level.getServer().getPlayerList().remove(cheat);
            test.assertTrue(refused, "a claimed hit counted");
            // Out of reach, a press hits nothing.
            var far = striker(test, new ItemStack(Items.IRON_SWORD));
            far.moveTo(far.getX(), far.getY(), far.getZ() + 3, 180, 0);
            look(far, middle(villager, "chest"));
            strike(far, Fighting.THRUST);
            test.assertTrue(Injuries.of(villager).isEmpty(), "too far and hit");

            // Switched off, Minecraft's own attack is back.
            ServerConfig.COMBAT.set(false);
            var old = test.makeMockServerPlayerInLevel();
            old.attack(villager);
            boolean hit = !Injuries.of(villager).isEmpty();
            level.getServer().getPlayerList().remove(old);
            ServerConfig.COMBAT.set(true);
            test.assertTrue(hit, "nothing hit with combat off");
            villager.discard();
        } finally {
            ServerConfig.COMBAT.set(true);
            NeoForge.EVENT_BUS.unregister(damage);
            NeoForge.EVENT_BUS.unregister(attack);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "fight4", timeoutTicks = 1200)
    public static void mobsWindUpBeforeTheyHurt(GameTestHelper test) {
        ServerTests.floor(test, 0);
        ServerTests.alive(test, () -> {
            var villager = target(test, THERE);
            var zombie = ServerTests.facing(test, EntityType.ZOMBIE);
            zombie.moveTo(test.absoluteVec(THERE.add(0, 0, 1)));
            zombie.setTarget(villager);
            test.assertTrue(!zombie.doHurtTarget(villager) && Injuries.of(villager).isEmpty() && Fighting.busy(zombie), "hurt at once");
            var far = target(test, THERE.add(-2, 0, 3));
            var reaching = ServerTests.facing(test, EntityType.ZOMBIE);
            reaching.moveTo(test.absoluteVec(THERE.add(1.5, 0, 3)));
            reaching.setTarget(far);
            reaching.doHurtTarget(far);
            test.runAfterDelay(40, () -> {
                test.assertTrue(!Injuries.of(villager).isEmpty(), "the claw never met it");
                test.assertTrue(Injuries.of(far).isEmpty(), "hurt from too far");
                for (var one : List.of(villager, zombie, far, reaching)) one.discard();
                test.succeed();
            });
        });
    }

    /** Twenty that fight at once, each striking again as soon as it can. */
    @GameTest(template = "empty", batch = "fight5", timeoutTicks = 1200)
    public static void twentyFightersStayFast(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var weapons = List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.AIR, Items.IRON_SHOVEL, Items.TRIDENT);
        var fighters = new ArrayList<Mob>();
        var targets = new ArrayList<LivingEntity>();
        ServerTests.alive(test, () -> {
            for (int i = 0; i < 10; i++) {
                var villager = target(test, new Vec3(0.5 + i % 5, 1, 2 + i / 5 * 3));
                villager.setInvulnerable(true);
                targets.add(villager);
                var zombie = mob(test, i % 2 == 0 ? EntityType.ZOMBIE : EntityType.SKELETON);
                zombie.moveTo(villager.position().add(0, 0, 0.9));
                zombie.setInvulnerable(true);
                zombie.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapons.get(i % weapons.size())));
                fighters.add(zombie);
            }
            long[] spent = {0, 0};
            int[] ticks = {0};
            test.onEachTick(() -> {
                for (int i = 0; i < fighters.size(); i++) {
                    fighters.get(i).setTarget(targets.get(i));
                    Fighting.swings(fighters.get(i), targets.get(i));
                }
                // The mod's clock of this system starts again now and then, so what each tick adds is summed.
                long now = Cost.FIGHTING.spent;
                if (now > spent[0]) spent[1] += now - spent[0];
                spent[0] = now;
                if (++ticks[0] != 100) return;
                double micros = spent[1] / 1000.0 / ticks[0];
                RealHumanCraft.LOG.info("20 fighting: blows cost {} us per tick, the whole mod {} us", (int) micros, (int) RealHumanCraft.tickMicros);
                for (var one : fighters) one.discard();
                for (var one : targets) one.discard();
                test.assertTrue(micros < 5000, "blows take " + micros + " us per tick");
                test.succeed();
            });
        });
    }

    /** Prints the table of docs/tahap-7.md. */
    @GameTest(template = "empty", batch = "fight6")
    public static void blowsUntilDownAndDead(GameTestHelper test) {
        ServerTests.floor(test, 0);
        boolean tumbles = ServerConfig.TUMBLES.get();
        ServerConfig.TUMBLES.set(false);
        var weapons = List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.AIR, Items.TRIDENT, Items.MACE, Items.SHIELD, Items.IRON_SHOVEL, Items.BOW);
        var table = new ArrayList<String>();
        for (var item : weapons) {
            var stack = new ItemStack(item);
            var arm = Fighting.Arm.of(stack);
            var holder = striker(test, stack);
            float speed = (float) holder.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            float damage = (float) holder.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            var numbers = new float[Fighting.IN];
            numbers[Fighting.CLASS] = arm.ordinal();
            numbers[Fighting.SPEED] = speed;
            numbers[Fighting.SIDE] = 1;
            numbers[Fighting.DIST] = 30;
            numbers[Fighting.STOP] = numbers[Fighting.BEFORE] = -1;
            var out = Fighting.solve(numbers);
            var line = new StringBuilder(String.format(java.util.Locale.ROOT, "| %s | %.1f | %.1f | %.1f | %.1f | %.1f | %.1f |", arm, out[47], out[48], out[49], out[50], arm.reach, damage));
            for (var type : List.of(EntityType.VILLAGER, EntityType.ZOMBIE, EntityType.PLAYER)) {
                line.append(' ');
                for (String region : List.of("chest", "head", "right_forearm")) {
                    LivingEntity victim = type == EntityType.PLAYER ? ServerTests.person(test) : mob(test, type);
                    var move = region.equals("head") ? Fighting.OVER : Fighting.RIGHT;
                    var kind = Fighting.kind(stack, arm, move, 0.6);
                    int down = 0, blows = 0;
                    while (victim.isAlive() && blows < 99) {
                        blows++;
                        // A full hit: the middle of the blade at speed.
                        Injuries.hit(victim, new Injuries.Blow(kind, damage, region, null, null, null, false, -1, Fighting.deep(kind, arm, 0.55, 1, 0, 0)));
                        Health.settle(victim, victim.damageSources().generic());
                        if (victim.isAlive()) Vitals.live(List.of(victim), 0.5f, 0, Vitals.NOTHING);
                        if (down == 0 && (Vitals.out(victim) || !victim.isAlive())) down = blows;
                    }
                    line.append(down == 0 ? ">99" : down).append('/').append(victim.isAlive() ? ">99" : blows).append(region.equals("right_forearm") ? " |" : ", ");
                    victim.discard();
                }
            }
            table.add(line.toString());
        }
        ServerConfig.TUMBLES.set(tumbles);
        RealHumanCraft.LOG.info("class | wind | strike | follow | recover | reach | damage | villager chest, head, arm (down/dead) | zombie | player\n{}", String.join("\n", table));
        test.succeed();
    }

    /** An iron sword met squarely on a bare chest: down in a few blows, dead soon after if left so. Armour matters. */
    @GameTest(template = "empty", batch = "fight6", timeoutTicks = 200)
    public static void aSwordWoundsDeep(GameTestHelper test) {
        ServerTests.floor(test, 0);
        boolean tumbles = ServerConfig.TUMBLES.get();
        ServerConfig.TUMBLES.set(false);
        int[] down = new int[3];
        var kinds = List.of(Items.AIR, Items.IRON_CHESTPLATE, Items.DIAMOND_CHESTPLATE);
        var villagers = new ArrayList<LivingEntity>();
        for (int i = 0; i < 3; i++) {
            var victim = mob(test, EntityType.VILLAGER);
            victim.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(kinds.get(i)));
            while (down[i] < 40 && victim.isAlive() && !Vitals.out(victim)) {
                down[i]++;
                Injuries.hit(victim, new Injuries.Blow(Injuries.Kind.CUT, 6, "chest", null, null, null, false, -1, 1));
                Health.settle(victim, victim.damageSources().generic());
                if (victim.isAlive()) Vitals.live(List.of(victim), 0.5f, 0, Vitals.NOTHING);
            }
            villagers.add(victim);
        }
        var victim = villagers.getFirst();
        int seconds = 0;
        while (victim.isAlive() && seconds < 600) {
            seconds++;
            Vitals.live(List.of(victim), 1, 0, Vitals.NOTHING);
            Health.settle(victim, victim.damageSources().generic());
        }
        ServerConfig.TUMBLES.set(tumbles);
        RealHumanCraft.LOG.info("sword on the chest: down after {} bare, {} iron, {} diamond; left alone dead after {} s", down[0], down[1], down[2], seconds);
        for (var one : villagers) one.discard();
        test.assertTrue(down[0] >= 2 && down[0] <= 5 && down[1] > down[0] && down[2] >= down[1] && seconds < 600, "down " + down[0] + " " + down[1] + " " + down[2] + ", dead after " + seconds);
        test.succeed();
    }

    /** Knocked off their feet with Minecraft's own knockback, a person goes down a step or two on and is never flung up. */
    @GameTest(template = "empty", batch = "fight7", timeoutTicks = 1200)
    public static void aBlowDropsAndNeverFlings(GameTestHelper test) {
        ServerTests.floor(test, 0);
        ServerTests.alive(test, () -> {
            var villager = target(test, THERE);
            int chest = Anatomy.of(villager).regions().indexOf("chest");
            Tumbles.fall(villager, DeathPayload.Manner.LIMP, new Vec3(0.4, 0.42, 0.4), Orders.Act.GUARD, "");
            test.assertTrue(Fallen.of(villager) != null, "not down");
            Vec3[] first = new Vec3[1];
            double[] worst = {0, 0};
            int[] ticks = {0};
            test.onEachTick(() -> {
                var f = Fallen.of(villager);
                if (++ticks[0] > 80) return;
                if (f != null) {
                    var at = f.at(chest);
                    if (first[0] == null) first[0] = at;
                    worst[0] = Math.max(worst[0], at.subtract(first[0]).horizontalDistance());
                    worst[1] = Math.max(worst[1], at.y - first[0].y);
                }
                if (ticks[0] != 80) return;
                villager.discard();
                test.assertTrue(worst[0] < 3 && worst[1] < 0.35, "flung " + worst[0] + " along and " + worst[1] + " up");
                test.succeed();
            });
        });
    }

    private static int move(LivingEntity body) {
        var blow = Fighting.of(body);
        return blow == null ? -1 : (int) blow.numbers[Fighting.MOVE];
    }

    private static long items(LivingEntity near, net.minecraft.world.item.Item item) {
        return near.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, near.getBoundingBox().inflate(4), e -> e.getItem().is(item)).size();
    }

    /** A made-up player that is in the world, so that blades find it; remove it from the server afterwards. */
    private static ServerPlayer present(GameTestHelper test) {
        var player = ServerTests.person(test);
        var at = test.absoluteVec(THERE);
        player.moveTo(at.x, at.y, at.z, 0, 0);
        player.yHeadRot = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        test.getLevel().addNewPlayer(player);
        return player;
    }

    private static void leave(ServerPlayer player) {
        player.serverLevel().removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
    }

    /** A guard raised just before contact throws the attacker back and opens them to a quicker, stronger answer. */
    @GameTest(template = "empty", batch = "fight8", timeoutTicks = 200)
    public static void aParryStaggersAndOpensTheAnswer(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var attacker = striker(test, new ItemStack(Items.IRON_SWORD));
        var defender = present(test);
        look(attacker, middle(defender, "chest"));
        Fighting.press(defender, Fighting.GUARD_UP);
        Fighting.press(attacker, Fighting.THRUST);
        Fighting.press(attacker, Fighting.LET_GO);
        for (int i = 0; i < 40 && move(attacker) != Fighting.RECOIL; i++) Fighting.tick(attacker.server);
        test.assertTrue(move(attacker) == Fighting.RECOIL && Injuries.of(defender).keySet().stream().noneMatch(k -> k.endsWith(".cut") || k.endsWith(".hole")),
                "not parried: " + move(attacker) + " " + Injuries.of(defender));
        Fighting.press(defender, Fighting.ANY);
        test.assertTrue(move(defender) == Fighting.RIPOSTE, "no answer: " + move(defender));
        // Thrown back, nothing can be begun.
        Fighting.press(attacker, Fighting.THRUST);
        test.assertTrue(move(attacker) == Fighting.RECOIL, "struck while staggered");
        Fighting.clear();
        attacker.discard();
        leave(defender);
        test.succeed();
    }

    /** A held guard stops what comes from the front at a cost of breath, not from behind and not when out of breath. */
    @GameTest(template = "empty", batch = "fight9", timeoutTicks = 200)
    public static void aHeldGuardBlocksOnlyInFrontAndWithBreath(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var villagers = new ArrayList<LivingEntity>();
        for (int i = 0; i < 3; i++) {
            var villager = target(test, THERE.add(i * 3, 0, 0));
            villager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            Fighting.guard(villager);
            villagers.add(villager);
        }
        // Long enough that it is no parry any more.
        test.startSequence().thenIdle(12).thenExecute(() -> {
            for (int i = 0; i < 3; i++) {
                var villager = villagers.get(i);
                // The second one has its back to the blow, the third no breath left.
                if (i == 1) villager.yHeadRot = villager.yBodyRot = 180;
                if (i == 2) villager.setData(Injuries.STATE, Map.of("vital.oxygen", 0.35f));
                var attacker = striker(test, new ItemStack(Items.IRON_SWORD));
                attacker.setPos(attacker.position().add(i * 3, 0, 0));
                look(attacker, middle(villager, "chest"));
                strike(attacker, Fighting.THRUST);
                boolean wounded = Injuries.of(villager).keySet().stream().anyMatch(k -> !k.startsWith("vital."));
                float air = Injuries.of(villager).getOrDefault("vital.oxygen", 0f);
                test.assertTrue(i == 0 ? !wounded && air > 0 && move(villager) == Fighting.GUARD : wounded, i + ": " + Injuries.of(villager) + " move " + move(villager));
                attacker.discard();
            }
            Fighting.clear();
            villagers.forEach(net.minecraft.world.entity.Entity::discard);
        }).thenSucceed();
    }

    /** Two blades meeting throw both back and hurt neither. */
    @GameTest(template = "empty", batch = "fight10", timeoutTicks = 200)
    public static void bladesThatMeetClash(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var one = striker(test, new ItemStack(Items.IRON_SWORD));
        var other = present(test);
        look(one, middle(other, "head"));
        look(other, middle(one, "head"));
        for (var p : List.of(one, other)) {
            Fighting.press(p, Fighting.RIGHT);
            Fighting.press(p, Fighting.LET_GO);
        }
        for (int i = 0; i < 40 && move(one) != Fighting.RECOIL; i++) Fighting.tick(one.server);
        test.assertTrue(move(one) == Fighting.RECOIL && move(other) == Fighting.RECOIL, "no clash: " + move(one) + " " + move(other));
        Fighting.clear();
        one.discard();
        leave(other);
        test.succeed();
    }

    /** A hard blow on the forearm loses the weapon, which then lies there once. */
    @GameTest(template = "empty", batch = "fight11", timeoutTicks = 200)
    public static void aHitArmDropsTheWeaponOnce(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var villager = target(test, THERE);
        villager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
        for (int i = 0; i < 2; i++) Injuries.hit(villager, new Injuries.Blow(Injuries.Kind.BLUNT, 10, "right_forearm", null, null, null, false, -1, 0));
        long dropped = items(villager, Items.GOLDEN_SWORD);
        test.assertTrue(villager.getMainHandItem().isEmpty() && dropped == 1, "in hand " + villager.getMainHandItem() + ", on the ground " + dropped);
        villager.discard();
        test.succeed();
    }

    /** With the right arm gone the left one strikes; a dodge moves and takes breath; without combat the key does nothing. */
    @GameTest(template = "empty", batch = "fight12", timeoutTicks = 200)
    public static void oneArmDodgingAndCombatOff(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var player = striker(test, new ItemStack(Items.IRON_SWORD));
        player.setData(Injuries.STATE, Map.of("right_upper_arm.lost", 1f, "right_forearm.lost", 1f));
        Fighting.press(player, Fighting.ANY);
        var blow = Fighting.of(player);
        test.assertTrue(blow != null && blow.numbers[Fighting.SIDE] < 0, "the lost arm struck");
        Fighting.clear();
        player.setData(Injuries.STATE, Map.of());
        player.setOnGround(true);
        Fighting.press(player, Fighting.DODGE);
        test.assertTrue(player.getDeltaMovement().horizontalDistance() > 0.3 && Vitals.get(player, "vital.oxygen") > 0, "no dodge: " + player.getDeltaMovement());
        Fighting.clear();
        boolean combat = ServerConfig.COMBAT.get();
        ServerConfig.COMBAT.set(false);
        Fighting.press(player, Fighting.GUARD_UP);
        boolean busy = Fighting.busy(player);
        ServerConfig.COMBAT.set(combat);
        test.assertTrue(!busy, "a guard without combat");
        player.discard();
        test.succeed();
    }

    /** Held until it has gathered all it can, then let go. */
    private static void heavy(ServerPlayer player, int direction) {
        Fighting.press(player, direction);
        for (int i = 0; i < 40; i++) Fighting.tick(player.server);
        Fighting.press(player, Fighting.LET_GO);
        for (int i = 0; i < 80 && Fighting.busy(player); i++) Fighting.tick(player.server);
    }

    /** A sword nobody could mistake for another: worn nearly to breaking, enchanted and named. */
    private static ItemStack marked(GameTestHelper test) {
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(enchantment(test, Enchantments.LOOTING), 2);
        sword.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Mine"));
        sword.setDamageValue(sword.getMaxDamage() - 4);
        return sword;
    }

    private static net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment(GameTestHelper test, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> which) {
        return test.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(which);
    }

    /** How many of this very sword there are: in hands, inventories, bodies, lodged and on the ground. */
    private static int copies(GameTestHelper test, LivingEntity... people) {
        var around = new net.minecraft.world.phys.AABB(test.absoluteVec(THERE), test.absoluteVec(THERE)).inflate(8);
        java.util.function.Predicate<ItemStack> mine = i -> i.getHoverName().getString().equals("Mine");
        int n = 0;
        for (var who : people) {
            if (who instanceof ServerPlayer p) for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += mine.test(p.getInventory().getItem(i)) ? 1 : 0;
            else n += mine.test(who.getMainHandItem()) ? 1 : 0;
            if (!who.isRemoved()) n += (int) Stuck.of(who).stream().filter(x -> mine.test(x.item())).count();
        }
        n += test.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around, e -> mine.test(e.getItem())).size();
        n += test.getLevel().getEntitiesOfClass(Lodged.class, around, e -> mine.test(e.item())).size();
        return n;
    }

    private static void sweep(GameTestHelper test) {
        var around = new net.minecraft.world.phys.AABB(test.absoluteVec(THERE), test.absoluteVec(THERE)).inflate(8);
        for (var e : test.getLevel().getEntities((net.minecraft.world.entity.Entity) null, around, e -> e instanceof net.minecraft.world.entity.item.ItemEntity || e instanceof Lodged)) {
            if (e instanceof Lodged l) l.take();
            e.discard();
        }
        Wedged.clear();
        Fighting.clear();
    }

    /** A heavy blow leaves the sword in the body, the only one there is; pulling gives that same one back. */
    @GameTest(template = "empty", batch = "wedge1", timeoutTicks = 400)
    public static void aStuckSwordIsOneSwordUntilItIsPulled(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var villager = target(test, THERE);
        villager.setInvulnerable(false);
        var attacker = striker(test, marked(test));
        look(attacker, middle(villager, "chest"));
        Wedged.roll = 0;
        heavy(attacker, Fighting.THRUST);
        Wedged.roll = -1;
        var in = Wedged.in(villager);
        test.assertTrue(in != null && attacker.getMainHandItem().isEmpty() && copies(test, attacker, villager) == 1,
                "not stuck: " + Stuck.of(villager) + " in hand " + attacker.getMainHandItem() + " " + Injuries.of(villager));
        test.assertTrue(in.item().getDamageValue() > in.item().getMaxDamage() - 4 && in.item().getEnchantmentLevel(enchantment(test, Enchantments.LOOTING)) == 2 && Vitals.get(villager, in.region() + ".stuck") > 0,
                "what is in: " + in);
        // Saved and loaded with the body, as when its chunk or a player's session goes.
        var tag = villager.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        var back = mob(test, EntityType.VILLAGER);
        back.load(tag);
        test.assertTrue(Wedged.in(back) != null && ItemStack.matches(Wedged.in(back).item(), in.item()), "lost in a save: " + Stuck.of(back));
        back.removeData(Stuck.STUCK);
        back.discard();

        // Someone else takes hold of it, with a full inventory but the hand in use.
        var helper = striker(test, ItemStack.EMPTY);
        look(helper, middle(villager, "chest"));
        String region = in.region();
        float bled = Vitals.get(villager, region + ".bleed");
        test.assertTrue(Wedged.aimed(helper) == villager && Wedged.grab(helper) && (Fighting.busy(helper) || Actions.busy(helper)), "nothing to pull " + Vitals.down(villager) + " " + Fallen.of(villager));
        boolean kneels = Actions.busy(helper);
        if (kneels) Actions.tick(helper.server.getTickCount() + Actions.ticks(helper) + 1);
        test.startSequence().thenWaitUntil(() -> test.assertTrue(!helper.getMainHandItem().isEmpty(), "still in")).thenExecute(() -> {
        test.assertTrue(Stuck.of(villager).isEmpty() && helper.getMainHandItem().getHoverName().getString().equals("Mine") && copies(test, attacker, villager, helper) == 1,
                "not pulled: " + Stuck.of(villager) + " " + helper.getMainHandItem());
        test.assertTrue(Vitals.get(villager, region + ".bleed") > bled, "no blood as it came out");
        villager.discard();
        attacker.discard();
        sweep(test);
        }).thenSucceed();
    }

    /** Whatever takes the body away, or the limb, leaves the sword on the ground once; a healed body too. */
    @GameTest(template = "empty", batch = "wedge2", timeoutTicks = 400)
    public static void aStuckSwordOutlivesItsBody(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var attacker = striker(test, ItemStack.EMPTY);
        for (int way = 0; way < 3; way++) {
            var villager = target(test, THERE);
            var anatomy = Anatomy.of(villager);
            var wound = Injuries.hit(villager, new Injuries.Blow(Injuries.Kind.PIERCE, 3, "left_forearm", null, null, null, false, -1, 1));
            attacker.setItemInHand(InteractionHand.MAIN_HAND, marked(test));
            Wedged.intoBody(attacker, villager, wound, 0.2f, false);
            test.assertTrue(attacker.getMainHandItem().isEmpty() && copies(test, attacker, villager) == 1, "stuck " + way);
            if (way == 0) villager.discard();
            else if (way == 1) villager.kill();
            else BodySimCommand.sever(villager, "left_upper_arm");
            test.runAfterDelay(1, () -> {});
            villager.discard();
            test.assertTrue(copies(test, attacker, villager) == 1, "after " + way + ": " + copies(test, attacker, villager) + " of them, " + anatomy.regions().size());
            sweep(test);
        }
        // Never for one who only builds.
        var villager = target(test, THERE);
        var maker = striker(test, marked(test));
        maker.getAbilities().instabuild = true;
        look(maker, middle(villager, "chest"));
        Wedged.roll = 0;
        heavy(maker, Fighting.THRUST);
        test.assertTrue(Wedged.in(villager) == null && maker.getMainHandItem().getHoverName().getString().equals("Mine"), "stuck in creative");
        villager.discard();
        maker.discard();
        attacker.discard();
        sweep(test);
        test.succeed();
    }

    /** A missed swing stays in planks, stays through an explosion and a save, comes out by hauling, and falls when the block goes. */
    @GameTest(template = "empty", batch = "wedge3", timeoutTicks = 600)
    public static void aMissedSwingStaysInWood(GameTestHelper test) {
        ServerTests.floor(test, 0);
        ServerTests.alive(test, () -> staysInWood(test));
    }

    private static void staysInWood(GameTestHelper test) {
        for (int x = 1; x <= 3; x++) for (int y = 1; y <= 3; y++) test.setBlock(x, y, 3, Blocks.OAK_PLANKS);
        var player = striker(test, marked(test));
        player.setXRot(5);
        Wedged.roll = 0;
        heavy(player, Fighting.THRUST);
        Wedged.roll = -1;
        var near = new net.minecraft.world.phys.AABB(test.absoluteVec(THERE), test.absoluteVec(THERE)).inflate(8);
        var lodged = test.getLevel().getEntitiesOfClass(Lodged.class, near);
        test.assertTrue(lodged.size() == 1 && player.getMainHandItem().isEmpty() && copies(test, player) == 1, "not in the wood: " + lodged.size() + " " + player.getMainHandItem());
        var one = lodged.getFirst();
        var saved = one.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        var again = Lodged.TYPE.create(test.getLevel());
        again.load(saved);
        test.assertTrue(ItemStack.matches(again.item(), one.item()) && again.depth() == one.depth(), "a save changed it");
        test.getLevel().explode(null, one.getX(), one.getY() + 1, one.getZ() + 1, 0.5f, net.minecraft.world.level.Level.ExplosionInteraction.NONE);
        test.assertTrue(!one.isRemoved() && copies(test, player) == 1, "an explosion took it");
        look(player, one.position().add(0, 0.2, 0));
        test.assertTrue(Wedged.grab(player) && Fighting.of(player) != null && (int) Fighting.of(player).numbers[Fighting.MOVE] == Fighting.HEAVE, "no hauling");
        // The server's own ticks haul.
        test.startSequence().thenIdle(120).thenExecute(() -> {
            test.assertTrue(one.isRemoved() && player.getMainHandItem().getHoverName().getString().equals("Mine") && copies(test, player) == 1,
                    "not out: " + one.isRemoved() + " " + player.getMainHandItem());
            // Once more, and the block goes.
            var two = Lodged.in(test.getLevel(), test.absolutePos(new BlockPos(2, 2, 3)), one.position(), new Vec3(0, 0, -1), 0.15f, player.getMainHandItem().copyAndClear());
            // Its own ticks, however late a busy computer lets them come.
            test.startSequence().thenWaitUntil(() -> test.assertTrue(two.tickCount > 1, "never ticked")).thenExecute(() -> {
                test.assertTrue(!two.isRemoved(), "fell out of a standing block");
                test.setBlock(2, 2, 3, Blocks.AIR);
            }).thenWaitUntil(() -> test.assertTrue(two.isRemoved(), "still in the air where the block was")).thenExecute(() -> {
                test.assertTrue(copies(test, player) == 1, "the block is gone: " + copies(test, player));
                for (int x = 1; x <= 3; x++) for (int y = 1; y <= 3; y++) test.setBlock(x, y, 3, Blocks.AIR);
                player.discard();
                sweep(test);
            }).thenSucceed();
        });
    }

    /** A heavy blow stays in a raised shield; a shield raised just before contact parries instead. */
    @GameTest(template = "empty", batch = "wedge4", timeoutTicks = 400)
    public static void shieldsCatchBladesAndCanParry(GameTestHelper test) {
        ServerTests.floor(test, 0);
        ServerTests.alive(test, () -> staysInShield(test));
    }

    private static void staysInShield(GameTestHelper test) {
        var defender = present(test);
        defender.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        defender.startUsingItem(InteractionHand.OFF_HAND);
        var attacker = striker(test, new ItemStack(Items.IRON_SWORD));
        look(attacker, middle(defender, "chest"));
        // Just raised.
        Fighting.press(attacker, Fighting.THRUST);
        Fighting.press(attacker, Fighting.LET_GO);
        for (int i = 0; i < 40 && move(attacker) != Fighting.RECOIL; i++) Fighting.tick(attacker.server);
        test.assertTrue(move(attacker) == Fighting.RECOIL, "no parry with a shield: " + move(attacker) + " using " + defender.isUsingItem() + " " + defender.getTicksUsingItem() + " " + Injuries.of(defender));
        Fighting.clear();
        attacker.discard();
        // Held a while, it only blocks.
        for (int i = 0; i < 20; i++) defender.doTick();
        test.assertTrue(defender.isBlocking() && defender.getTicksUsingItem() > 10, "not blocking: " + defender.getTicksUsingItem());
        var second = striker(test, marked(test));
        look(second, middle(defender, "chest"));
        Wedged.roll = 0;
        heavy(second, Fighting.THRUST);
        Wedged.roll = -1;
        var near = defender.getBoundingBox().inflate(4);
        var lodged = test.getLevel().getEntitiesOfClass(Lodged.class, near);
        test.assertTrue(lodged.size() == 1 && second.getMainHandItem().isEmpty() && copies(test, second, defender) == 1, "not in the shield: " + lodged.size() + " " + second.getMainHandItem());
        test.startSequence().thenWaitUntil(() -> test.assertTrue(lodged.getFirst().tickCount > 1, "never ticked")).thenExecute(() -> {
            test.assertTrue(!lodged.getFirst().isRemoved(), "fell out of a shield in the hand");
            defender.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }).thenWaitUntil(() -> test.assertTrue(lodged.getFirst().isRemoved(), "stuck in a shield nobody holds")).thenExecute(() -> {
            test.assertTrue(copies(test, second, defender) == 1, "the shield is put away: " + copies(test, second, defender));
            second.discard();
            leave(defender);
            sweep(test);
        }).thenSucceed();
    }

    /** A mob whose sword stays in someone hauls it out again. */
    @GameTest(template = "empty", batch = "wedge5", timeoutTicks = 800)
    public static void mobsPullTheirWeaponsOut(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var villager = target(test, THERE);
        var skeleton = mob(test, EntityType.SKELETON);
        skeleton.moveTo(test.absoluteVec(THERE.add(0, 0, 1)));
        skeleton.setNoAi(true);
        skeleton.setItemSlot(EquipmentSlot.MAINHAND, marked(test));
        var wound = Injuries.hit(villager, new Injuries.Blow(Injuries.Kind.PIERCE, 3, "chest", null, null, null, false, -1, 1));
        Wedged.intoBody(skeleton, villager, wound, 0.2f, true);
        test.assertTrue(skeleton.getMainHandItem().isEmpty() && copies(test, skeleton, villager) == 1, "not stuck");
        test.startSequence().thenWaitUntil(() -> {
            test.assertTrue(skeleton.getMainHandItem().getHoverName().getString().equals("Mine"), "still in");
        }).thenExecute(() -> {
            test.assertTrue(copies(test, skeleton, villager) == 1, "copied");
            villager.discard();
            skeleton.discard();
            sweep(test);
        }).thenSucceed();
    }

    /** A blow that arrives late lands with what struck it, or not at all; lag counts for at most four ticks. */
    @GameTest(template = "empty", batch = "wedge6", timeoutTicks = 200)
    public static void aLateBlowNeedsTheWeaponThatStruck(GameTestHelper test) {
        ServerTests.floor(test, 0);
        // A made-up player can't be hurt by another, so a mob strikes.
        var defender = present(test);
        Fighting.lag = 100000;
        // Put back also when this fails: it would change every later test.
        test.runAfterDelay(199, () -> Fighting.lag = -1);
        long[] met = {0};
        boolean[] swap = {false};
        java.util.function.BooleanSupplier unhurt = () -> Injuries.of(defender).keySet().stream().allMatch(k -> k.startsWith("vital."));
        var skeleton = mob(test, EntityType.SKELETON);
        // Only the blows asked for.
        skeleton.setNoAi(true);
        Runnable begin = () -> {
            defender.removeData(Injuries.STATE);
            skeleton.moveTo(test.absoluteVec(THERE.add(0, 0, 1.2)));
            skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            skeleton.setTarget(defender);
            Fighting.swings(skeleton, defender);
            for (int i = 0; i < 80 && Fighting.busy(skeleton); i++) Fighting.tick(test.getLevel().getServer());
            test.assertTrue(unhurt.getAsBoolean(), "no wait: " + Injuries.of(defender));
            if (swap[0]) skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
            met[0] = test.getLevel().getGameTime();
        };
        test.startSequence().thenExecute(begin).thenWaitUntil(() -> test.assertTrue(!unhurt.getAsBoolean(), "never landed: " + Injuries.of(defender))).thenExecute(() -> {
            test.assertTrue(test.getLevel().getGameTime() - met[0] <= 5, "waited " + (test.getLevel().getGameTime() - met[0]));
            swap[0] = true;
            Fighting.clear();
            begin.run();
        }).thenIdle(8).thenExecute(() -> {
            test.assertTrue(unhurt.getAsBoolean(), "another weapon landed: " + Injuries.of(defender));
            Fighting.lag = -1;
            Fighting.clear();
            skeleton.discard();
            leave(defender);
        }).thenSucceed();
    }

    /** Looting and knockback work through the blade, and it is worse from behind and in the dark; a running blow that is parried costs more; a break drops the weapon. */
    @GameTest(template = "empty", batch = "wedge7", timeoutTicks = 200)
    public static void theRestOfTheRules(GameTestHelper test) {
        ServerTests.floor(test, 0);
        float[] force = {0};
        int[] looting = {0};
        Consumer<LivingIncomingDamageEvent> damage = e -> {
            if (Fighting.landing == null) return;
            force[0] = Fighting.landing.force();
            looting[0] = e.getSource().getWeaponItem() == null ? -1 : e.getSource().getWeaponItem().getEnchantmentLevel(enchantment(test, Enchantments.LOOTING));
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingIncomingDamageEvent.class, damage);
        try {
            var sword = new ItemStack(Items.IRON_SWORD);
            sword.enchant(enchantment(test, Enchantments.LOOTING), 3);
            sword.enchant(enchantment(test, Enchantments.KNOCKBACK), 2);
            float[] taken = new float[2];
            for (int behind = 0; behind < 2; behind++) {
                var villager = target(test, THERE);
                villager.setYRot(behind * 180);
                villager.yHeadRot = villager.yBodyRot = behind * 180;
                var player = striker(test, behind == 0 ? sword.copy() : new ItemStack(Items.IRON_SWORD));
                look(player, middle(villager, "chest"));
                strike(player, Fighting.THRUST);
                taken[behind] = force[0];
                if (behind == 0) test.assertTrue(looting[0] == 3 && villager.getDeltaMovement().horizontalDistance() > 0.1, "looting " + looting[0] + ", knocked " + villager.getDeltaMovement());
                villager.discard();
                player.discard();
            }
            test.assertTrue(taken[1] > taken[0] * 1.2f, "from behind: " + Arrays.toString(taken));
        } finally {
            NeoForge.EVENT_BUS.unregister(damage);
        }

        var defender = present(test);
        float[] stands = new float[2];
        for (int runs = 0; runs < 2; runs++) {
            Fighting.clear();
            var attacker = striker(test, new ItemStack(Items.IRON_SWORD));
            look(attacker, middle(defender, "chest"));
            attacker.setSprinting(runs == 1);
            Fighting.press(defender, Fighting.GUARD_UP);
            Fighting.press(attacker, Fighting.THRUST);
            Fighting.press(attacker, Fighting.LET_GO);
            for (int i = 0; i < 40 && move(attacker) != Fighting.RECOIL; i++) Fighting.tick(attacker.server);
            test.assertTrue(move(attacker) == Fighting.RECOIL, "not parried, running " + runs);
            stands[runs] = Fighting.of(attacker).end();
            attacker.discard();
        }
        test.assertTrue(stands[1] > stands[0], "a runner is open longer: " + Arrays.toString(stands));
        Fighting.clear();
        leave(defender);

        var villager = target(test, THERE);
        villager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
        var before = Map.<String, Float>of();
        Fighting.wounded(villager, "right_upper_arm", 1, before, Map.of("right_upper_arm.bone", 0.8f));
        test.assertTrue(villager.getMainHandItem().isEmpty(), "a broken arm holds on");
        villager.discard();
        sweep(test);

        // Under a roof at night a mob aims worse.
        for (int x = 0; x <= 4; x++) for (int z = 2; z <= 8; z++) test.setBlock(x, 4, z, Blocks.STONE);
        for (int y = 1; y <= 3; y++) for (int z = 2; z <= 8; z++) {
            test.setBlock(0, y, z, Blocks.STONE);
            test.setBlock(4, y, z, Blocks.STONE);
        }
        for (int x = 0; x <= 4; x++) for (int y = 1; y <= 3; y++) {
            test.setBlock(x, y, 2, Blocks.STONE);
            test.setBlock(x, y, 8, Blocks.STONE);
        }
        test.runAfterDelay(20, () -> {
            var zombie = mob(test, EntityType.ZOMBIE);
            zombie.moveTo(test.absoluteVec(THERE));
            Fighting.swings(zombie, target(test, THERE.add(0, 0, 1)));
            var blow = Fighting.of(zombie);
            test.assertTrue(blow != null && blow.numbers[Fighting.CLUMSY] >= 0.35f, "sees in the dark: " + (blow == null ? null : blow.numbers[Fighting.CLUMSY]) + " light " + test.getLevel().getMaxLocalRawBrightness(zombie.blockPosition()));
            for (var e : test.getLevel().getEntitiesOfClass(Mob.class, zombie.getBoundingBox().inflate(3))) e.discard();
            for (int x = 0; x <= 4; x++) for (int y = 1; y <= 4; y++) for (int z = 2; z <= 8; z++) test.setBlock(x, y, z, Blocks.AIR);
            Fighting.clear();
            test.succeed();
        });
    }

    /** Forty armed mobs around one: two go in, the rest hold back, the hurt run, and it all costs little. */
    @GameTest(template = "empty", batch = "wedge8", timeoutTicks = 1200)
    public static void cleverMobsTakeTurnsAndStayFast(GameTestHelper test) {
        ServerTests.floor(test, 0);
        ServerTests.alive(test, () -> {
            var villager = target(test, THERE);
            var mobs = new ArrayList<Mob>();
            var types = List.of(EntityType.VINDICATOR, EntityType.PILLAGER, EntityType.SKELETON);
            for (int i = 0; i < 40; i++) {
                var mob = mob(test, types.get(i % 3));
                mob.moveTo(test.absoluteVec(THERE.add((i % 5) - 2, 0, 1.5 + i / 5 * 0.3)));
                mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                Clever.join(mob);
                mob.setTarget(villager);
                mobs.add(mob);
            }
            long spent = 0;
            for (int i = 0; i < 400; i++) {
                Clever.think(mobs);
                if (i >= 200) spent += Clever.nanos;
            }
            RealHumanCraft.LOG.info("40 clever mobs: {} us a think, one think every other tick", spent / 200000);
            long go = mobs.stream().filter(m -> !Clever.waits(m)).count();
            boolean on = ServerConfig.CLEVER.get();
            ServerConfig.CLEVER.set(false);
            long dumb = mobs.stream().filter(Clever::waits).count();
            ServerConfig.CLEVER.set(on);
            test.assertTrue(go == 2 && dumb == 0, go + " go in at once, " + dumb + " wait with the switch off");
            test.assertTrue(spent / 200 < 1_000_000, "a think takes " + spent / 200000 + " us");
            var waiting = mobs.stream().filter(Clever::waits).findFirst().orElseThrow();
            test.assertTrue(Fighting.swings(waiting, villager) && !Fighting.busy(waiting), "struck out of turn");
            // A badly hurt one runs, whoever's turn it is.
            var hurt = mobs.stream().filter(m -> !Clever.waits(m)).findFirst().orElseThrow();
            hurt.setData(Injuries.STATE, Map.of("vital.hurt", 0.95f));
            Clever.think(mobs);
            test.assertTrue(Clever.waits(hurt), "stays in, " + Health.condition(hurt));
            var zombie = mob(test, EntityType.ZOMBIE);
            Clever.join(zombie);
            test.assertTrue(!Clever.waits(zombie), "a clever zombie");
            zombie.discard();
            for (var mob : mobs) mob.discard();
            villager.discard();
            Fighting.clear();
            test.succeed();
        });
    }

    /** No blow takes anybody off the ground: the feet stay low, whatever strikes, and Knockback only pushes along it. */
    @GameTest(template = "empty", batch = "wedge9", timeoutTicks = 200)
    public static void noBlowLiftsAnybody(GameTestHelper test) {
        ServerTests.floor(test, 0);
        var server = test.getLevel().getServer();
        var knocks = new ItemStack(Items.IRON_SWORD);
        knocks.enchant(enchantment(test, Enchantments.KNOCKBACK), 2);
        var weapons = List.of(new ItemStack(Items.IRON_SWORD), knocks, new ItemStack(Items.IRON_AXE), new ItemStack(Items.SHEARS), new ItemStack(Items.TRIDENT),
                new ItemStack(Items.MACE), new ItemStack(Items.SHIELD), ItemStack.EMPTY);
        boolean tumbles = ServerConfig.TUMBLES.get();
        // A made-up player that falls has no body to move here.
        ServerConfig.TUMBLES.set(false);
        var found = new ArrayList<String>();
        double[] along = new double[weapons.size()];
        for (int kind = 0; kind < 3; kind++) {
            for (int w = 0; w < weapons.size(); w++) {
                // Light, heavy, running; with empty hands the last is the kick.
                for (int how = 0; how < 3; how++) {
                    LivingEntity target = kind == 0 ? present(test) : mob(test, kind == 1 ? EntityType.VINDICATOR : EntityType.ZOMBIE);
                    target.moveTo(test.absoluteVec(THERE));
                    for (int i = 0; i < 4; i++) target.travel(Vec3.ZERO);
                    double floor = target.getY(), z = target.getZ(), top = 0;
                    var player = striker(test, weapons.get(w).copy());
                    boolean kick = how == 2 && weapons.get(w).isEmpty();
                    look(player, middle(target, kick ? "left_shin" : "chest"));
                    player.setSprinting(how == 2);
                    if (how == 1) heavy(player, Fighting.THRUST);
                    else strike(player, kick ? -1 : Fighting.THRUST);
                    for (int i = 0; i < 40; i++) {
                        target.travel(Vec3.ZERO);
                        top = Math.max(top, target.getY() - floor);
                    }
                    if (how == 0 && kind == 1) along[w] = Math.abs(target.getZ() - z);
                    if (top > 0.3) found.add(target.getType().toShortString() + " " + weapons.get(w).getItem() + " " + how + " " + top);
                    if (target instanceof ServerPlayer p) leave(p);
                    else target.discard();
                    player.discard();
                    Fighting.clear();
                }
            }
        }
        // A mob's blow as well.
        for (var type : List.of(EntityType.VINDICATOR, EntityType.ZOMBIE)) {
            var victim = present(test);
            for (int i = 0; i < 4; i++) victim.travel(Vec3.ZERO);
            double floor = victim.getY(), top = 0;
            var mob = mob(test, type);
            mob.moveTo(test.absoluteVec(THERE.add(0, 0, 1)));
            mob.doHurtTarget(victim);
            for (int i = 0; i < 40; i++) {
                victim.travel(Vec3.ZERO);
                top = Math.max(top, victim.getY() - floor);
            }
            if (top > 0.3) found.add(type.toShortString() + " lifts " + top);
            leave(victim);
            mob.discard();
        }
        ServerConfig.TUMBLES.set(tumbles);
        sweep(test);
        test.assertTrue(found.isEmpty(), "lifted: " + found);
        test.assertTrue(along[1] > along[0] * 1.2, "Knockback pushes no further: " + along[0] + " " + along[1]);
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void heavyWeaponsHitHarderAndWoodGivesOnBone(GameTestHelper test) {
        float great = Fighting.weight(Fighting.Arm.GREAT)[0], sword = Fighting.weight(Fighting.Arm.SWORD)[0], knife = Fighting.weight(Fighting.Arm.KNIFE)[0];
        test.assertTrue(great > sword && sword > knife && Fighting.weight(Fighting.Arm.KNIFE)[1] < 1, "weight does nothing");
        var villager = test.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.VILLAGER, 1, 1, 1);
        int wood = 0, iron = 0;
        for (int i = 0; i < 400; i++) {
            var w = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WOODEN_SWORD);
            Fighting.snaps(villager, w);
            if (w.isEmpty()) wood++;
            var f = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
            Fighting.snaps(villager, f);
            if (f.isEmpty()) iron++;
        }
        test.assertTrue(wood > 5 && wood < 80 && iron == 0, "breaks: wood " + wood + " iron " + iron);
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void aBlowToTheLegsBringsThemToTheirKneesForAWhile(GameTestHelper test) {
        var villager = test.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.VILLAGER, 1, 1, 1);
        test.assertTrue(Fighting.legs("left_thigh") && Fighting.legs("right_shin") && !Fighting.legs("chest"), "which are legs");
        Fighting.kneel(villager);
        test.assertTrue(Posture.move(villager) == Posture.KNEEL, "still standing");
        test.startSequence().thenWaitUntil(() -> test.assertTrue(Posture.move(villager) == 0, "never gets up")).thenSucceed();
    }

    private FightingTests() {}
}
