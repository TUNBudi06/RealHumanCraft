package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/**
 * How someone gets about with the arms and legs they have left. native/motion/src/gait.rs decides; this asks, remembers
 * the answer for as long as the body stays the same, and makes Minecraft obey it.
 *
 * @param right how bad the right leg is, 0 to 1; {@code left} the same
 * @param speed share of the usual speed that is left, as {@code jump} and {@code strength} of a blow
 * @param sure how steady the working hand is
 */
record Gait(Way way, float right, float left, float speed, float jump, float strength, float sure) {
    /** In the order of native/motion/src/gait.rs. */
    enum Way {
        WALK, HOP, CRUTCH, CRAWL, PUSH, STILL;

        /** On the belly. */
        boolean low() {
            return ordinal() >= CRAWL.ordinal();
        }
    }

    /** Must match GAIT_IN in gait.rs. */
    private static final int INPUT = 28;
    /** How much of a broken limb a joint is that was just put back. */
    private static final float LOOSE_JOINT = 0.4f;
    static final Gait SOUND = new Gait(Way.WALK, 0, 0, 1, 1, 1, 1);
    static final TagKey<Item> TWO_HANDED = TagKey.create(Registries.ITEM, Injuries.id("two_handed"));
    /** How far the hand that takes over from a lost one has learnt its work, 0 to 1. */
    static final String SKILL = "vital.skill";
    /** Seconds of work until it is as good as the other one was. */
    private static final float LEARNING = 1200;
    /** Mobs don't slow down by themselves on the belly, as players do. */
    private static final float MOB_CRAWLS = 0.5f;
    /** Damage of a kick and of a shove with the shoulder, by whoever has no hands, and how far they push. */
    /** What the best trained body does better: running, and hitting, digging and carrying. */
    private static final float FAST = 0.08f, STRONG = 0.15f, CARRIES = 0.3f;
    /** Radians a shot goes astray, and the pace that is left, with the worst hand. */
    private static final float ASTRAY = 0.16f, SLOW_HANDS = 0.5f;
    private static final float KICK = 2.5f, SHOVE = 0.5f, PUSH = 0.6f;
    private static final String[][] LEGS = {{"right_thigh", "right_shin"}, {"left_thigh", "left_shin"}}, ARMS = {{"right_upper_arm", "right_forearm"}, {"left_upper_arm", "left_forearm"}};
    private static final List<String> HURTS = List.of(".cut", ".hole", ".burn", ".bite", ".stuck");

    /** What a leg without toes and a hand without fingers are worth, as damage of their muscles. */
    private static final float TOES = 0.45f, FINGERS = 0.9f, CAST_STIFF = 0.25f;

    private record Known(Map<String, Float> state, int crutch, Gait gait) {}

    /** The client's and the server's, since both know a body by the same number. */
    private static final List<Map<LivingEntity, Known>> KNOWN = List.of(Collections.synchronizedMap(new WeakHashMap<>()), Collections.synchronizedMap(new WeakHashMap<>()));
    private static final ThreadLocal<ByteBuffer> BUFFER = ThreadLocal.withInitial(() -> Engine.buffer(INPUT));

    static Gait of(LivingEntity body) {
        var state = Injuries.of(body);
        if (state.isEmpty()) return SOUND;
        var known = KNOWN.get(body.level().isClientSide ? 0 : 1);
        int crutch = crutch(body);
        var last = known.get(body);
        if (last != null && last.state == state && last.crutch == crutch) return last.gait;
        var gait = likePerson(body) ? ask(body, state, crutch) : SOUND;
        known.put(body, new Known(state, crutch, gait));
        return gait;
    }

    static boolean likePerson(LivingEntity body) {
        var anatomy = Anatomy.of(body);
        return anatomy != null && anatomy.regions().contains("left_thigh") && anatomy.regions().contains("left_forearm");
    }

    /** 0 for none, 1 right, 2 left. */
    static int crutch(LivingEntity body) {
        boolean main = body.getMainHandItem().is(Things.CRUTCH);
        if (!main && !body.getOffhandItem().is(Things.CRUTCH)) return 0;
        return main == (body.getMainArm() == HumanoidArm.RIGHT) ? 1 : 2;
    }

    private static float worst(Map<String, Float> state, String[] parts, List<String> channels) {
        float worst = 0;
        for (String part : parts) for (String channel : channels) worst = Math.max(worst, state.getOrDefault(part + channel, 0f));
        return worst;
    }

    /** What hangs by its skin carries nothing, and nothing further out does. */
    private static float gone(Map<String, Float> state, String part, String upper) {
        boolean hangs = state.containsKey(part + ".hang") || state.containsKey(upper + ".hang");
        return hangs ? 1 : state.getOrDefault(part + ".lost", 0f);
    }

    private static Gait ask(LivingEntity body, Map<String, Float> state, int crutch) {
        var numbers = BUFFER.get();
        int at = 0;
        float[] in = new float[INPUT];
        for (var leg : LEGS) {
            for (String part : leg) in[at++] = gone(state, part, leg[0]);
            in[at++] = Math.max(worst(state, leg, List.of(".bone", ".dislocated")), LOOSE_JOINT * worst(state, leg, List.of(".loose")));
            in[at++] = Math.max(worst(state, leg, List.of(".muscle")), TOES * state.getOrDefault(leg[1] + ".digits", 0f));
            in[at++] = worst(state, leg, HURTS);
        }
        for (var arm : ARMS) {
            for (String part : arm) in[at++] = gone(state, part, arm[0]);
            in[at++] = Math.max(Math.max(worst(state, arm, List.of(".bone", ".muscle", ".dislocated")), LOOSE_JOINT * worst(state, arm, List.of(".loose"))), Prosthetics.grade(state, arm[1].startsWith("left") ? "left" : "right", false) > 0 ? 0 : FINGERS * (1 - Vitals.fingers(state, arm[1].startsWith("left") ? "left" : "right") / 5f));
            // A whole cast keeps the arm stiff; for legs Rust counts it into the limp.
            if (worst(state, arm, List.of(".cast")) > 0.6f) in[at - 1] = Math.max(in[at - 1], CAST_STIFF);
        }
        for (var e : state.entrySet()) if (e.getKey().startsWith("spine") && !e.getKey().endsWith(Anatomy.LASTING) && e.getValue() >= 0.7f) in[e.getKey().equals("spine_neck") ? 17 : 16] = 1;
        in[18] = crutch;
        // Neither a full dose nor fear for one's life lets much of it through.
        in[19] = 1 - 0.85f * Math.min(1, Math.max(state.getOrDefault("vital.numb", 0f), state.getOrDefault("vital.adrenaline", 0f)));
        in[20] = Bodies.of(body) == Bodies.Kind.FLESH ? 0 : 1;
        in[21] = usual(body) == HumanoidArm.RIGHT ? 0 : 1;
        in[22] = state.getOrDefault(SKILL, 0f);
        int rightLeg = Prosthetics.grade(state, "right", true), leftLeg = Prosthetics.grade(state, "left", true);
        in[23] = rightLeg;
        in[24] = leftLeg;
        in[25] = Prosthetics.grade(state, "right", false);
        in[26] = Prosthetics.grade(state, "left", false);
        in[27] = state.getOrDefault(Prosthetics.ADAPT, 0f);
        numbers.asFloatBuffer().put(in);
        if (Engine.Part.BODIES.ready()) {
            int written = NativeEngine.bodyGait(numbers);
            var n = numbers.asFloatBuffer();
            if (written > 0) return new Gait(Way.values()[(int) n.get(0)], n.get(1), n.get(2), n.get(3), n.get(4), n.get(5), n.get(6));
            Engine.Part.BODIES.failed(written);
        }
        // Without Rust: just enough to get about.
        boolean right = in[0] + in[1] > 0 && rightLeg == 0, left = in[5] + in[6] > 0 && leftLeg == 0, arms = in[10] + in[11] == 0 || in[13] + in[14] == 0 || in[25] + in[26] > 0;
        if (in[16] + in[17] > 0 || right && left) return new Gait(Way.CRAWL, 1, 1, 0.4f, 0, arms ? 1 : 0, 1);
        return right || left ? new Gait(Way.HOP, right ? 1 : 0, left ? 1 : 0, 0.42f, 0.92f, arms ? 1 : 0, 1)
                : new Gait(Way.WALK, 0, 0, Math.min(rightLeg, leftLeg) == 1 || rightLeg + leftLeg == 1 ? 0.65f : rightLeg + leftLeg > 0 ? 0.85f : 1, 1, arms ? 1 : 0, 1);
    }

    /** The hand someone was born to use; the client only needs its own, and that comes from Minecraft's setting. */
    static HumanoidArm usual(LivingEntity body) {
        return body instanceof ServerPlayer p ? p.clientInformation().mainHand() : body.getMainArm();
    }

    static boolean armless(LivingEntity body) {
        return Vitals.armLost(body, HumanoidArm.LEFT) && Vitals.armLost(body, HumanoidArm.RIGHT);
    }

    // --- Server -------------------------------------------------------------

    /** After each round of time. */
    static void apply(LivingEntity body) {
        var gait = of(body);
        boolean person = body instanceof Player;
        change(body, Attributes.MOVEMENT_SPEED, gait.speed * (person || !gait.way.low() ? 1 : MOB_CRAWLS) - 1);
        change(body, Attributes.JUMP_STRENGTH, gait.jump - 1);
        change(body, Attributes.ATTACK_DAMAGE, gait.strength - 1);
        change(body, Attributes.BLOCK_BREAK_SPEED, gait.strength - 1);
        if (person) {
            better(body, Attributes.MOVEMENT_SPEED, body.isSprinting() ? FAST * Vitals.get(body, "vital.fitness") : 0);
            better(body, Attributes.ATTACK_DAMAGE, STRONG * Vitals.get(body, "vital.strength"));
            better(body, Attributes.BLOCK_BREAK_SPEED, STRONG * Vitals.get(body, "vital.strength"));
        }
        // Arms can pull a body up one block, where legs would jump.
        var step = body.getAttribute(Attributes.STEP_HEIGHT);
        if (gait.way == Way.CRAWL && step != null) step.addOrUpdateTransientModifier(new AttributeModifier(Injuries.id("gait"), 0.45, AttributeModifier.Operation.ADD_VALUE));
        else if (step != null) step.removeModifier(Injuries.id("gait"));
        if (!person && body.isAlive() && gait.way.low() != body.getBbHeight() < 0.7f * body.getScale()) body.refreshDimensions();
    }

    private static void change(LivingEntity body, Holder<Attribute> what, float by) {
        var attribute = body.getAttribute(what);
        if (attribute == null) return;
        if (by < -0.01f) attribute.addOrUpdateTransientModifier(new AttributeModifier(Injuries.id("gait"), by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else attribute.removeModifier(Injuries.id("gait"));
    }

    private static void better(LivingEntity body, Holder<Attribute> what, float by) {
        var attribute = body.getAttribute(what);
        if (by > 0.002f) attribute.addOrUpdateTransientModifier(new AttributeModifier(Injuries.id("habit"), by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else attribute.removeModifier(Injuries.id("habit"));
    }

    /** What a load feels like to someone who is used to carrying. */
    static float load(LivingEntity body, float mass) {
        return mass / (1 + CARRIES * Vitals.get(body, "vital.strength"));
    }

    /** How fast the hands work, 1 for sound ones. */
    static float pace(LivingEntity body) {
        return SLOW_HANDS + (1 - SLOW_HANDS) * of(body).sure;
    }

    /** An unsteady hand misses. */
    static void onShot(AbstractArrow shot) {
        if (!(shot.getOwner() instanceof ServerPlayer p) || shot.tickCount > 0 || of(p).sure > 0.98f) return;
        Vec3 way = shot.getDeltaMovement();
        double off = (1 - of(p).sure) * ASTRAY * way.length();
        shot.setDeltaMovement(way.add(p.getRandom().nextGaussian() * off, p.getRandom().nextGaussian() * off, p.getRandom().nextGaussian() * off));
    }

    /** The other hand learns by doing, and a prosthetic is got used to on the move. */
    static void learn(ServerPlayer player, Map<String, Float> after, float seconds) {
        if (Prosthetics.any(after) && (player.swinging || player.isUsingItem() || !Vitals.still(player)))
            after.merge(Prosthetics.ADAPT, seconds / LEARNING, (a, b) -> Math.min(1, a + b));
        if (!Vitals.armLost(player, usual(player)) || armless(player) || !player.swinging && !player.isUsingItem()) return;
        after.merge(SKILL, seconds / LEARNING, (a, b) -> Math.min(1, a + b));
    }

    /** A mob without arms can't hit anyone, and one with a bad arm hits softly by its attribute. */
    static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.getSource().getDirectEntity() instanceof LivingEntity attacker && !(attacker instanceof Player) && likePerson(attacker) && armless(attacker)) e.setCanceled(true);
    }

    /** Whoever has no arms kicks, or shoves with the shoulder when the legs are needed to stand. True when it did. */
    static boolean kick(AttackEntityEvent e) {
        var player = e.getEntity();
        if (!armless(player) || Vitals.down(player)) return false;
        e.setCanceled(true);
        var way = of(player).way;
        if (!(player instanceof ServerPlayer p) || way.low() || p.getAttackStrengthScale(0.5f) < 0.9f) return true;
        p.resetAttackStrengthTicker();
        boolean kicks = way == Way.WALK;
        Vitals.react(p, kicks ? "kick" : "shove");
        if (!(e.getTarget() instanceof LivingEntity target) || Fallen.struck(p, target)) return true;
        target.hurt(p.damageSources().playerAttack(p), kicks ? KICK : SHOVE);
        target.knockback(PUSH, p.getX() - target.getX(), p.getZ() - target.getZ());
        return true;
    }

    /** One arm draws no bow. */
    static void onUse(LivingEntityUseItemEvent.Start e) {
        if (!(e.getEntity() instanceof Player p) || !e.getItem().is(TWO_HANDED) || !Vitals.armLost(p, HumanoidArm.LEFT) && !Vitals.armLost(p, HumanoidArm.RIGHT)) return;
        e.setCanceled(true);
        if (p.level().isClientSide) p.displayClientMessage(Component.translatable("realhumancraft.needs_both_hands"), true);
    }

    /** What the hands held that have just been lost falls down. */
    static void letGo(Player player, Map<String, Float> before) {
        for (var slot : List.of(EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND)) {
            var arm = slot == EquipmentSlot.MAINHAND ? player.getMainArm() : player.getMainArm().getOpposite();
            var held = player.getItemBySlot(slot);
            if (held.isEmpty() || !Vitals.armLost(player, arm) || Vitals.armLost(before, arm)) continue;
            player.setItemSlot(slot, ItemStack.EMPTY);
            player.drop(held, true, false);
        }
    }
}
