package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The mod's key actions, most urgent first. Of those that share a key, a press runs the first that is possible, and
 * {@link Hints} shows the same one. What is possible here is only a guess: the server still decides.
 */
final class Keys {
    /** A key of this mod: Controls must not paint it red for sharing with another one of ours, that is meant. */
    static final class Shared extends KeyMapping {
        /** Only in the world, not in a screen: the body screen's keys may share one with it. */
        Shared(String name, int key) {
            super("key.realhumancraft." + name, net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, key,
                    KeyPlan.category(name));
        }

        @Override
        public boolean same(KeyMapping other) {
            return !(other instanceof Shared) && super.same(other);
        }
    }

    /** @param hint label of what a press would do now, "" if not worth showing, null if it would do nothing */
    record Action(String name, KeyMapping key, Function<LocalPlayer, String> hint, Consumer<LocalPlayer> run) {}

    static final List<Action> ALL = List.of(
            new Action("put_down", Senses.CARRY, Keys::carrying, p -> PacketDistributor.sendToServer(new Carry.Ask(p.isShiftKeyDown()))),
            // Sneaking, at someone tied up: go through what they carry.
            new Action("frisk", Senses.CARRY, p -> p.isShiftKeyDown() && frisked(p) != null ? "frisk" : null,
                    p -> PacketDistributor.sendToServer(new Grapple.Act(Grapple.FRISK, frisked(p).getId()))),
            new Action("pull_weapon", Senses.GRAB, Keys::weapon, p -> PacketDistributor.sendToServer(new Actions.Grab(false))),
            new Action("pull", Senses.GRAB, p -> !busy(p) && !Grapple.occupied(p) && Actions.next(p, net.minecraft.world.item.ItemStack.EMPTY) != null ? p.isShiftKeyDown() ? "snap" : "pull" : null,
                    p -> PacketDistributor.sendToServer(new Actions.Grab(p.isShiftKeyDown()))),
            // Someone held: the key opens the wheel of what to do with them (GrabWheel); a tap lets go.
            new Action("grapple", Senses.CARRY, p -> HandsView.holds(p) ? "wheel" : Grapple.reach(p) != null ? "grab" : null,
                    p -> {
                        if (HandsView.holds(p)) GrabWheel.show();
                        else PacketDistributor.sendToServer(new Grapple.Act(Grapple.GRAB, 0));
                    }),
            new Action("drag", Senses.CARRY, Keys::reach, p -> PacketDistributor.sendToServer(new Carry.Ask(false))),
            // Before lying down: sneaking, the same key sits.
            new Action("sit", Senses.LIE, p -> Perch.sitting(p) ? "stand_up" : p.isShiftKeyDown() && p.onGround() && !Vitals.down(p) && !Vitals.out(p) && !p.isPassenger() && !Prone.down(p) ? "sit_down" : null,
                    p -> PacketDistributor.sendToServer(new Perch.Ask(Perch.sitting(p) ? Perch.ASK_STAND : Perch.ASK_SIT))),
            new Action("lie", Senses.LIE, p -> Vitals.out(p) || Perch.of(p) != null ? null : Vitals.get(p, Vitals.REST) > 0 ? "get_up" : "",
                    p -> PacketDistributor.sendToServer(new Vitals.LieDown(Vitals.get(p, Vitals.REST) == 0))),
            new Action("prone", Senses.PRONE, p -> Vitals.down(p) || Vitals.out(p) || p.isPassenger() || Perch.of(p) != null ? null : Prone.down(p) ? "rise" : "",
                    p -> PacketDistributor.sendToServer(new Prone.Ask(0))),
            new Action("wipe", OnLens.WIPE, p -> OnLens.bloodied() && !Vitals.out(p) ? "wipe" : null, p -> OnLens.wipe(p)),
            // Only tips are left: nothing to show, but the server says what is needed.
            new Action("tips", Senses.GRAB, p -> Stuck.of(p).isEmpty() ? null : "", p -> PacketDistributor.sendToServer(new Actions.Grab(p.isShiftKeyDown()))),
            new Action("watch", WatchView.LOOK, p -> !Vitals.down(p) && !busy(p) && WatchView.wears(p) ? "watch" : null,
                    p -> PacketDistributor.sendToServer(new Watches.Look())),
            new Action("panel", RealHumanCraftClient.PANEL, p -> "", p -> RealHumanCraftClient.turnPage()),
            new Action("pick_item", PickView.KEY, PickView::hint, PickView::press),
            // Last on its key: an empty hand by someone who is hurt, oneself included.
            new Action("bag", Senses.CARRY, Keys::bag, p -> PacketDistributor.sendToServer(new Bags.Open())));

    /** The last action that ran and how many did, for the self-test. */
    static String last = "";
    static int ran;

    /** Which side keys are down, and when each was pressed last. */
    private static final boolean[] held = new boolean[2];
    private static final long[] tapped = new long[2];

    /** A side key tapped twice rolls someone who lies on their belly. */
    private static void roll(Minecraft mc) {
        var keys = new KeyMapping[] {mc.options.keyLeft, mc.options.keyRight};
        long now = mc.player.level().getGameTime();
        for (int i = 0; i < 2; i++) {
            boolean down = keys[i].isDown();
            if (down && !held[i] && Prone.flat(mc.player)) {
                if (now - tapped[i] <= TWICE) {
                    int side = i == 0 ? -1 : 1;
                    PacketDistributor.sendToServer(new Prone.Ask(side));
                    // The player's own movement is the client's to decide.
                    var left = net.minecraft.world.phys.Vec3.directionFromRotation(0, mc.player.getYRot() - 90);
                    mc.player.addDeltaMovement(left.scale(-side * ROLL_PUSH));
                    tapped[i] = 0;
                } else tapped[i] = now;
            }
            held[i] = down;
        }
    }

    private static final int TWICE = 6;
    private static final double ROLL_PUSH = 0.25;

    static void tick(Minecraft mc) {
        roll(mc);
        List<Object> pressed = new ArrayList<>();
        // Drained all together, so none of the others on a key fires later.
        for (var a : ALL) while (a.key.consumeClick()) if (!pressed.contains(a.key.getKey())) pressed.add(a.key.getKey());
        for (var key : pressed) {
            var bound = ALL.stream().filter(a -> a.key.getKey().equals(key)).toList();
            // Nothing seems possible: the first one asks anyway and the server says why not.
            var action = bound.stream().filter(a -> a.hint.apply(mc.player) != null).findFirst().orElse(bound.getFirst());
            String hint = action.hint.apply(mc.player);
            if (hint != null && !hint.isEmpty()) Hints.used(hint);
            last = action.name;
            ran++;
            action.run.accept(mc.player);
        }
    }

    /** Someone tied up in front of empty hands. */
    static LivingEntity frisked(LocalPlayer player) {
        if (!(Minecraft.getInstance().crosshairPickEntity instanceof LivingEntity target) || !player.getMainHandItem().isEmpty() || player.distanceTo(target) > 3 || HandsView.holds(player)) return null;
        var posture = Posture.of(target);
        return posture != null && posture.move() == Posture.TIED && (posture.act() & Grapple.FIGHTS) == 0 ? target : null;
    }

    private static boolean busy(Player player) {
        return Works.busy(player) || Vitals.get(player, Dressing.KEY) > 0;
    }

    private static String weapon(LocalPlayer player) {
        // Hands that hold someone, or are held, let go first: the same key does that.
        return !busy(player) && !Fighting.busy(player) && !Grapple.occupied(player) && Wedged.aimed(player) != null ? "pull_weapon" : null;
    }

    private static String carrying(LocalPlayer player) {
        var held = Carry.by(player);
        if (held == null) return null;
        if (player.isShiftKeyDown()) return held.mode() == Carry.Mode.SHOULDER ? "throw" : "let_go";
        if (OperatingTable.looked(player) != null || Conveyance.looked(player) != null) return "lay_body";
        return held.mode() == Carry.Mode.DRAG && held.mass() <= Carry.HEAVY && !player.isInWater() ? "shoulder" : "put_down";
    }

    private static String bag(LocalPlayer player) {
        if (Bags.worn(player).isEmpty() || !player.getMainHandItem().isEmpty() || busy(player) || Vitals.down(player) || Vitals.out(player)) return null;
        var aimed = Minecraft.getInstance().hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity() instanceof LivingEntity l ? l : player;
        return Vitals.injured(aimed) || Vitals.bleeding(aimed) ? "bag" : null;
    }

    /** A limp body close enough to take; sneaking asks to let go, so it takes nothing. */
    private static String reach(LocalPlayer player) {
        if (player.isShiftKeyDown() || Carry.by(player) != null || busy(player) || !Carry.hands(player)) return null;
        var bodies = player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(4),
                b -> b != player && (!b.isAlive() || Vitals.limp(b) || Pieces.is(b)) && Carry.of(b) == null && Carry.near(player, b));
        return bodies.isEmpty() ? null : bodies.stream().allMatch(Pieces::is) ? "pick_up" : "drag";
    }

    private Keys() {}
}
