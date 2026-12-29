package io.github.realhumancraft;

import java.util.ArrayList;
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
            level.getServer().setPvpAllowed(pvp);
            boolean spared = Injuries.of(friend).keySet().stream().allMatch(k -> k.startsWith("vital."));
            friend.remove(net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            test.assertTrue(spared, "hit although PvP is off: " + Injuries.of(friend));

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

    private FightingTests() {}
}
