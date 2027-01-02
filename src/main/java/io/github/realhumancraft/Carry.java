package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Who drags, carries, throws or catches a limp body. The server decides; both sides pull their ragdoll the same way. */
final class Carry {
    enum Mode { NONE, DRAG, SHOULDER, CATCH, TOSS }

    /** The key to grab a body and to go on from there, or to let go of it at once. */
    record Ask(boolean toss) implements CustomPacketPayload {
        static final Type<Ask> TYPE = new Type<>(Injuries.id("carry"));
        static final StreamCodec<ByteBuf, Ask> CODEC = ByteBufCodecs.BOOL.map(Ask::new, Ask::toss);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    record Told(int carrier, int body, int mode, float mass) implements CustomPacketPayload {
        static final Type<Told> TYPE = new Type<>(Injuries.id("carried"));
        static final StreamCodec<ByteBuf, Told> CODEC = Net.Traffic.REACTIONS.counted(StreamCodec.composite(ByteBufCodecs.VAR_INT, Told::carrier, ByteBufCodecs.VAR_INT, Told::body,
                ByteBufCodecs.VAR_INT, Told::mode, ByteBufCodecs.FLOAT, Told::mass, Told::new));

        @Override
        public Type<Told> type() {
            return TYPE;
        }
    }

    /** Heaviest body one person gets on a shoulder, in kilograms. */
    static final float HEAVY = 90;
    /** How far a hand reaches for a body, and how far it may slip away. */
    private static final double REACH = 2.4, SLIPS = 3.4;
    /** Ticks to lay down someone who was caught, and those a throw lasts. */
    private static final int LOWER = 34, SWING = 3;
    /** Ticks a fall may be old to still be caught. */
    private static final int FRESH = 24;

    record Hold(LivingEntity carrier, LivingEntity body, Mode mode, float mass, long since) {
        /** Pulls the ragdoll of the body, seen from {@code origin}, to where the hands are. */
        void grip(Orders o, Vec3 origin, ToIntFunction<String> bodyOf) {
            double yaw = Math.toRadians(carrier.yBodyRot), scale = carrier.getScale(), passed = carrier.level().getGameTime() - since;
            Vec3 feet = carrier.position().subtract(origin), front = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
            int chest = Math.max(0, bodyOf.applyAsInt("chest")), belly = bodyOf.applyAsInt("belly"), thigh = bodyOf.applyAsInt("right_thigh"), other = bodyOf.applyAsInt("left_thigh");
            switch (mode) {
                case DRAG -> o.grip(chest, feet.add(front.scale(0.6 * scale)).add(0, (carrier.isInWater() ? 1.15 : 0.62) * scale, 0), 0.8f);
                case CATCH -> o.grip(chest, feet.add(front.scale(0.55 * scale)).add(0, Mth.lerp(Math.min(1, passed / LOWER), 1.05, 0.2) * scale, 0), 0.85f);
                case SHOULDER -> {
                    o.act = Orders.Act.HANG;
                    o.strength = 0.5f;
                    Vec3 shoulder = feet.add(right.scale(0.27 * scale));
                    o.grip(chest, shoulder.add(front.scale(-0.42 * scale)).add(0, 1.3 * scale, 0), 0.95f);
                    if (belly > 0) o.grip(belly, shoulder.add(0, 1.62 * scale, 0), 0.95f);
                    for (int leg : new int[] {thigh, other}) if (leg > 0) o.grip(leg, shoulder.add(front.scale(0.36 * scale)).add(right.scale(leg == thigh ? 0.08 : -0.08)).add(0, 1.3 * scale, 0), 0.6f);
                }
                case TOSS -> {
                    Vec3 way = carrier.getLookAngle().add(0, 0.35, 0).normalize().scale(0.75 * Math.min(1, 55 / mass)), from = feet.add(right.scale(0.27)).add(0, 1.4 * scale, 0);
                    o.grip(chest, from.add(way.scale(1 + passed)), 1);
                    if (belly > 0) o.grip(belly, from.add(way.scale(1 + passed)), 1);
                }
                case NONE -> { }
            }
        }
    }

    private static final Map<LivingEntity, Hold> SERVER = new HashMap<>(), CLIENT = new HashMap<>();

    private static Map<LivingEntity, Hold> all(Level level) {
        return level.isClientSide ? CLIENT : SERVER;
    }

    static Hold of(LivingEntity body) {
        return all(body.level()).get(body);
    }

    /** What someone has in their arms, or null. */
    static Hold by(LivingEntity carrier) {
        for (var h : all(carrier.level()).values()) if (h.carrier == carrier && h.mode != Mode.TOSS) return h;
        return null;
    }

    static Collection<Hold> held(Level level) {
        return all(level).values();
    }

    // --- Server -------------------------------------------------------------

    static void ask(ServerPlayer player, boolean toss) {
        var now = by(player);
        if (now != null) {
            boolean fits = now.mass <= HEAVY && !player.isInWater();
            if (!toss && Conveyance.looked(player) instanceof Conveyance onto && onto.put(player)) return;
            if (!toss && OperatingTable.looked(player) instanceof net.minecraft.core.BlockPos table && OperatingTable.lay(player, table)) return;
            if (toss) set(player, now.body, now.mode == Mode.SHOULDER ? Mode.TOSS : Mode.NONE);
            else if (now.mode == Mode.DRAG && fits) set(player, now.body, Mode.SHOULDER);
            else {
                if (now.mode == Mode.DRAG && now.mass > HEAVY) player.displayClientMessage(Component.translatable("realhumancraft.tooHeavy", Math.round(now.mass)), true);
                set(player, now.body, Mode.NONE);
            }
            return;
        }
        if (toss || !canHold(player)) return;
        var body = nearest(player);
        if (body == null || Pieces.take(player, body)) return;
        var fallen = Fallen.of(body);
        set(player, body, fallen != null && fallen.falling(FRESH) ? Mode.CATCH : Mode.DRAG);
    }

    private static boolean canHold(ServerPlayer player) {
        return !Actions.busy(player) && hands(player);
    }

    /** What both sides know of whether someone can take a body. */
    static boolean hands(Player player) {
        return !Vitals.down(player) && !Vitals.out(player) && !player.isSpectator() && player.isAlive() && Gait.of(player).way() == Gait.Way.WALK && Conveyance.of(player) == null
                && !(Vitals.armLost(player, HumanoidArm.LEFT) && Vitals.armLost(player, HumanoidArm.RIGHT));
    }

    /** How far a body is from where the hands would take it, squared. */
    private static double far(Player player, LivingEntity body) {
        Vec3 middle = body.position().add(0, 0.3, 0), aim = player.getEyePosition().add(player.getLookAngle().scale(1.6));
        return Math.min(middle.distanceToSqr(aim), middle.distanceToSqr(player.position()) + 0.5);
    }

    static boolean near(Player player, LivingEntity body) {
        return far(player, body) < REACH * REACH;
    }

    /** The limp body nearest to where the player looks. */
    private static LivingEntity nearest(ServerPlayer player) {
        LivingEntity best = null;
        double least = REACH * REACH;
        for (var f : Fallen.ALL.values()) {
            if (f.body == player || f.body.level() != player.level() || SERVER.containsKey(f.body)) continue;
            double far = far(player, f.body);
            if (far < least) {
                least = far;
                best = f.body;
            }
        }
        return best;
    }

    static void set(ServerPlayer carrier, LivingEntity body, Mode mode) {
        float mass = mass(body);
        if (mode == Mode.NONE) SERVER.remove(body);
        else {
            SERVER.put(body, new Hold(carrier, body, mode, mass, body.level().getGameTime()));
            OperatingTable.lifted(body);
        }
        Net.tell(carrier, new Told(carrier.getId(), body.getId(), mode.ordinal(), mass));
        var speed = carrier.getAttribute(Attributes.MOVEMENT_SPEED);
        float load = Gait.load(carrier, mass);
        float slow = switch (mode) {
            case DRAG -> Math.clamp(0.3f + load / 260, 0.35f, 0.8f);
            case CATCH -> 0.8f;
            case SHOULDER -> Math.clamp(0.12f + load / 260, 0.15f, 0.6f);
            default -> 0;
        };
        if (slow > 0) speed.addOrUpdateTransientModifier(new AttributeModifier(Injuries.id("carry"), -slow, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else speed.removeModifier(Injuries.id("carry"));
        if (mode != Mode.TOSS) body.level().playSound(null, body.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), carrier.getSoundSource(), 0.7f, mode == Mode.NONE ? 0.7f : 0.9f);
        String told = switch (mode) {
            case DRAG -> "realhumancraft.dragging";
            case SHOULDER -> "realhumancraft.carrying";
            case CATCH -> "realhumancraft.caught";
            default -> null;
        };
        if (mode == Mode.TOSS) Vitals.react(carrier, "carry_toss", 1);
        if (told != null) carrier.displayClientMessage(Component.translatable(told, KeyPlan.keys()), true);
    }

    static float mass(LivingEntity body) {
        var known = BodyBatch.SERVER.read(body);
        float whole = known == null ? 70 : known.mass();
        return Pieces.is(body) ? Pieces.mass(body, whole) : whole;
    }

    /** A brace round the neck (tahap 6, L3-7.141); without it a broken neck is hurt worse when the body is moved. */
    static final String BRACE = "neck.brace";

    /** Moving one whose neck is broken without a brace harms the spine there, once a second. */
    private static void jolts(LivingEntity body, Mode mode) {
        if (mode == Mode.NONE || body.level().getGameTime() % 20 != 0) return;
        var state = Injuries.of(body);
        if (state.containsKey(BRACE) || state.getOrDefault("neck.bone", 0f) < 0.3f) return;
        var after = Injuries.copy(state);
        float shaken = mode == Mode.SHOULDER || mode == Mode.TOSS ? 0.04f : 0.015f;
        after.merge("spine_neck", shaken, (a, b) -> Math.min(1, a + b));
        after.merge("vital.pain", 0.05f, (a, b) -> Math.min(1, a + b));
        body.setData(Injuries.STATE, after);
        Vitals.watch(body);
    }

    /** A villager shoulders a body, or puts it down with NONE (2743). */
    static void bear(LivingEntity carrier, LivingEntity body, Mode mode) {
        if (mode == Mode.NONE) SERVER.remove(body);
        else SERVER.put(body, new Hold(carrier, body, mode, mass(body), body.level().getGameTime()));
        Net.tell(carrier, new Told(carrier.getId(), body.getId(), mode.ordinal(), mass(body)));
        body.level().playSound(null, body.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), carrier.getSoundSource(), 0.7f, mode == Mode.NONE ? 0.7f : 0.9f);
    }

    static void tick() {
        for (var h : List.copyOf(SERVER.values())) {
            jolts(h.body, h.mode);
            if (!(h.carrier instanceof ServerPlayer carrier)) {
                if (!h.carrier.isAlive() || h.body.isRemoved() || Fallen.of(h.body) == null || h.body.level() != h.carrier.level() || h.body.distanceTo(h.carrier) > SLIPS) bear(h.carrier, h.body, Mode.NONE);
                continue;
            }
            long passed = h.body.level().getGameTime() - h.since;
            boolean over = h.mode == Mode.TOSS && passed > SWING || h.mode == Mode.CATCH && passed > LOWER;
            if (over || !canHold(carrier) || h.body.isRemoved() || Fallen.of(h.body) == null || h.body.level() != carrier.level() || h.body.distanceTo(carrier) > SLIPS) set(carrier, h.body, Mode.NONE);
            else carrier.setSprinting(false);
        }
    }

    static void release(LivingEntity body) {
        if (SERVER.get(body) instanceof Hold h) {
            if (h.carrier instanceof ServerPlayer p) set(p, body, Mode.NONE);
            else bear(h.carrier, body, Mode.NONE);
        }
    }

    /** Someone new sees a carrier. */
    static void onSeen(ServerPlayer player, LivingEntity carrier) {
        if (by(carrier) instanceof Hold h) PacketDistributor.sendToPlayer(player, new Told(carrier.getId(), h.body.getId(), h.mode.ordinal(), h.mass));
    }

    static void clear(boolean client) {
        (client ? CLIENT : SERVER).clear();
    }

    // --- Client -------------------------------------------------------------

    static void receive(Level level, Told told) {
        if (!(level.getEntity(told.body) instanceof LivingEntity body)) return;
        if (told.mode == Mode.NONE.ordinal() || !(level.getEntity(told.carrier) instanceof LivingEntity carrier)) CLIENT.remove(body);
        else CLIENT.put(body, new Hold(carrier, body, Mode.values()[told.mode], told.mass, level.getGameTime()));
    }

    private Carry() {}
}
