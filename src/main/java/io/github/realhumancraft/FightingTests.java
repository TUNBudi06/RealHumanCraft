package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.level.GameType;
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

    @GameTest(template = "empty", batch = "fight4", timeoutTicks = 200)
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
    @GameTest(template = "empty", batch = "fight5", timeoutTicks = 300)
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
                        Injuries.hit(victim, new Injuries.Blow(kind, damage, region, null, null));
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

    private FightingTests() {}
}
