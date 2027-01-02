package io.github.realhumancraft;

import io.netty.buffer.ByteBuf;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Blows with a wind-up, a strike, a follow-through and a recovery. native/motion/src/strike.rs has the paths; this asks
 * for them, sweeps the blade through bodies during the strike and lets Minecraft's own attack land what it meets.
 * A client only says that it pressed and released.
 */
public final class Fighting {
    /** A player's stance by hand, up (1) or down (0), or left to the game (-1); from them to the server and on to who sees them. */
    record Stance(int body, int raised) implements net.minecraft.network.protocol.common.custom.CustomPacketPayload {
        static final Type<Stance> TYPE = new Type<>(Injuries.id("stance"));
        static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Stance> CODEC = net.minecraft.network.codec.StreamCodec.composite(
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Stance::body, net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Stance::raised, Stance::new);

        @Override
        public Type<Stance> type() {
            return TYPE;
        }
    }

    /** On the server: passed on to everyone who sees the player, never for someone else's body. */
    static void stance(net.minecraft.server.level.ServerPlayer from, Stance said) {
        PacketDistributor.sendToPlayersTrackingEntity(from, new Stance(from.getId(), Math.clamp(said.raised(), -1, 1)));
    }


    /** A set of moves; the order is that of the classes in strike.rs. */
    enum Arm {
        SWORD(3.0, 14, 0.012f, 7), AXE(2.8, 12, 0.02f, 10), KNIFE(2.0, 8, 0.006f, 4), SPEAR(3.8, 22, 0.015f, 10), MACE(2.8, 12, 0.022f, 9),
        GREAT(3.4, 19, 0.03f, 14), SHIELD(2.2, 6, 0.015f, 7), HANDS(2.2, 2, 0.006f, 0), IMPROVISED(2.6, 12, 0.015f, 6), BOW(2.4, 10, 0.006f, 8);

        /** Blocks from the eyes to what it reaches, with the step into the blow; pixels of blade; breath; ticks to draw. */
        final double reach;
        final int blade;
        final float effort;
        final int draw;

        Arm(double reach, int blade, float effort, int draw) {
            this.reach = reach;
            this.blade = blade;
            this.effort = effort;
            this.draw = draw;
        }

        /** Data packs put weapons of other mods into these. */
        private final TagKey<Item> tag = TagKey.create(Registries.ITEM, Injuries.id("weapon/" + name().toLowerCase(java.util.Locale.ROOT)));

        /** By our own tags, then by what Minecraft says it is, then by how hard and fast it hits, and at last a sword. */
        static Arm of(ItemStack stack) {
            if (stack.isEmpty()) return HANDS;
            for (var arm : values()) if (stack.is(arm.tag)) return arm;
            var item = stack.getItem();
            if (item instanceof ShieldItem) return SHIELD;
            if (item instanceof BowItem || item instanceof CrossbowItem) return BOW;
            if (item instanceof TridentItem) return SPEAR;
            if (item instanceof MaceItem) return MACE;
            if (item instanceof AxeItem || stack.is(ItemTags.AXES)) return AXE;
            if (item instanceof SwordItem || stack.is(ItemTags.SWORDS)) return SWORD;
            if (item instanceof ShovelItem || item instanceof PickaxeItem || item instanceof HoeItem
                    || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.HOES)) return IMPROVISED;
            double damage = modified(stack, Attributes.ATTACK_DAMAGE), speed = 4 + modified(stack, Attributes.ATTACK_SPEED);
            if (damage <= 0) return IMPROVISED;
            if (speed >= 2) return KNIFE;
            if (speed <= 1) return damage >= 8 ? GREAT : MACE;
            return speed <= 1.2 ? MACE : SWORD;
        }

        private static double modified(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what) {
            double[] sum = {0};
            stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
                if (attribute.is(what) && modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) sum[0] += modifier.amount();
            });
            return sum[0];
        }
    }

    /** Moves, as strike.rs numbers them. */
    static final int RIGHT = 0, LEFT = 1, OVER = 2, THRUST = 3, RUN = 4, JUMP = 5, LOW = 6, DRAW = 7, ELBOW = 8;
    /** Moves that are no blow, except for the answer to a parry. */
    static final int GUARD = 9, RECOIL = 10, RIPOSTE = 11, BACK = 12, HEAVE = 15, HEADBUTT = 16;
    /** A weapon for both hands carried about while nothing threatens, both hands on its haft: see strike.rs. */
    static final int CARRY = -2;
    /** Putting the weapon away, the draw the other way round (strike.rs). */
    static final int SHEATHE = -3;
    /** Where the numbers of a blow are in what strike.rs reads. */
    static final int CLASS = 0, MOVE = 1, SPEED = 2, CLUMSY = 3, PITCH = 4, DIST = 5, SIDE = 6, SEED = 7, CHARGE = 8, TIME = 9, STOP = 10, BEFORE = 11, WAS = 12;
    static final int IN = 13, OUT = 52;
    /** Where the body is in what strike.rs writes: see there. */
    static final int HEAD = 0, BODY = 3, ARMS = 9, LEGS = 23, WRIST = 37, GRIP = 41, TIP = 44, LENGTHS = 47, NOD = 51;
    /** Presses besides the four directions. */
    static final int ANY = -1, LET_GO = -2, BASH = 4;
    /** The guard key, and out of the way: back, left, right. */
    static final int GUARD_UP = 5, GUARD_DOWN = 6, DODGE = 7;
    /** Ticks before contact in which a guard raised parries, the most that lag adds to them, and for the answer. */
    private static final int PARRY = 6, LATE_MOST = 4, ANSWERS = 25;
    /** Breath a held guard and a dodge cost, and how short of it a guard gives way. */
    private static final float BLOCKS = 0.07f, DODGES = 0.08f, WINDED = 0.3f;
    /** Blow to a forearm, of 20, that opens the hand. */
    private static final float DISARMS = 7;
    /** Samples of the blade in one tick. */
    private static final int STEPS = 8;
    /** Ticks a button may be held, and after which holding charges. */
    private static final int HOLDS = 60, CHARGES = 3, CHARGED = 16;
    /** Blows in one combo. */
    private static final int COMBO = 5;
    /** Ticks in which a second hurt on one body would be swallowed. */
    private static final int HURTS_AGAIN = 10;
    /** Blocks from which a blow is stepped into, and the most of a step. */
    private static final double STEP_FROM = 1.5, KICKS_FROM = 0.9, STEP_MOST = 1.3;

    private static final float PIXEL = 1 / 16f;
    private static final ThreadLocal<ByteBuffer> BUFFER = ThreadLocal.withInitial(() -> Engine.buffer(OUT));

    static boolean enabled() {
        return ServerConfig.COMBAT.get();
    }

    /** The path at one moment, or null. */
    static float[] solve(float[] in) {
        if (!Engine.Part.MOTION.ready()) return null;
        var buffer = BUFFER.get();
        buffer.asFloatBuffer().put(in, 0, IN);
        int written = NativeEngine.motionStrike(buffer);
        if (written != OUT) {
            Engine.Part.MOTION.failed(written);
            return null;
        }
        var out = new float[OUT];
        buffer.asFloatBuffer().get(out);
        return out;
    }

    // --- The wire ------------------------------------------------------------

    record Press(int direction) implements CustomPacketPayload {
        static final Type<Press> TYPE = new Type<>(Injuries.id("press"));
        static final StreamCodec<ByteBuf, Press> CODEC = ByteBufCodecs.VAR_INT.map(Press::new, Press::direction);

        @Override
        public Type<Press> type() {
            return TYPE;
        }
    }

    /**
     * A blow someone makes: the numbers of strike.rs, whether the button is up, and how far the step into it goes.
     * Sent again when any of that changes.
     */
    record Strikes(int entity, List<Float> numbers, boolean released, float step) implements CustomPacketPayload {
        static final Type<Strikes> TYPE = new Type<>(Injuries.id("strikes"));
        static final StreamCodec<ByteBuf, Strikes> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Strikes::entity,
                ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list(IN)), Strikes::numbers, ByteBufCodecs.BOOL, Strikes::released, ByteBufCodecs.FLOAT, Strikes::step, Strikes::new);

        @Override
        public Type<Strikes> type() {
            return TYPE;
        }
    }

    /** Something met something: what the players around feel and hear of it. */
    record Felt(int attacker, int victim, int material, float strength) implements CustomPacketPayload {
        static final int FLESH = 0, BONE = 1, WOOD = 2, METAL = 3, ARMOR = 4;
        static final Type<Felt> TYPE = new Type<>(Injuries.id("hit_felt"));
        static final StreamCodec<ByteBuf, Felt> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Felt::attacker, ByteBufCodecs.VAR_INT, Felt::victim,
                ByteBufCodecs.VAR_INT, Felt::material, ByteBufCodecs.FLOAT, Felt::strength, Felt::new);

        @Override
        public Type<Felt> type() {
            return TYPE;
        }
    }

    // --- The clock of one blow, the same on both sides -------------------------

    static class Blow {
        final float[] numbers;
        boolean released;
        int held;
        /** How far to step into it, in blocks, until the moment of contact. */
        float step;
        private float[] lengths;

        Blow(float[] numbers, boolean released, float step) {
            this.numbers = numbers;
            this.released = released;
            this.step = step;
        }

        float time() {
            return numbers[TIME];
        }

        /** Wind-up, strike, follow-through and recovery, in ticks. */
        float[] lengths() {
            if (lengths == null || lengthsFor != numbers[CHARGE]) {
                var out = solve(numbers);
                // No answer: as last known, and asked again.
                if (out == null) return lengths != null ? lengths : new float[] {5, 3, 1, 6};
                lengths = java.util.Arrays.copyOfRange(out, LENGTHS, LENGTHS + 4);
                lengthsFor = numbers[CHARGE];
            }
            return lengths;
        }

        private float lengthsFor;

        float end() {
            var l = lengths();
            if (numbers[STOP] >= 0) return numbers[STOP] + l[3];
            return numbers[MOVE] == DRAW ? (l[0] + l[1] + l[2] + l[3]) * 0.6f : l[0] + l[1] + l[2] + l[3];
        }

        /** How far this tick goes: a held button waits wound up and gathers strength. */
        float next() {
            float w = lengths()[0];
            if (!released && time() + 1 >= w) {
                // A guard stays up as long as the key, and gathers nothing.
                if (numbers[MOVE] == GUARD) return w;
                if (++held > HOLDS) released = true;
                else {
                    numbers[CHARGE] = Mth.clamp((held - CHARGES) / (float) CHARGED, 0, 1);
                    return w;
                }
            }
            return time() + 1;
        }

        /** How much of the step belongs to this tick, in blocks, along the look. */
        Vec3 stepNow(LivingEntity body) {
            var l = lengths();
            float contact = l[0] + l[1] / 2;
            if (step <= 0 || time() > contact || !released && time() + 1 >= l[0] || !body.onGround()) return Vec3.ZERO;
            float share = step / Math.max(1, contact - time() + 1);
            step -= share;
            var way = Vec3.directionFromRotation(0, body.getYRot()).scale(share);
            // Never over an edge.
            return body.level().noCollision(body, body.getBoundingBox().move(way).move(0, -0.7, 0)) ? Vec3.ZERO : way;
        }
    }

    // --- Server --------------------------------------------------------------

    private static final class Active extends Blow {
        final Set<Entity> done = new HashSet<>();
        /** Hit with damage of its own instead of Minecraft's whole attack: a shield, a shove, the other hand, a leg. */
        boolean other;
        int combo, queued = LET_GO - 1;
        long contact, raised;
        LivingEntity at;
        /** Bodies this blow still goes into. */
        int through = 1;
        Vec3 last;

        Active(float[] numbers, boolean released, float step) {
            super(numbers, released, step);
        }
    }

    /** What the blade has just met, while Minecraft's attack runs. */
    record Landing(Entity attacker, Entity victim, String region, Injuries.Kind kind, Vec3 origin, Vec3 way, float force, float deep) {}

    static Landing landing;
    /** The wound that blow made, if it made one. */
    static Injuries.Result struck;
    /** For tests: the milliseconds a player struck at is behind, or below 0 for what the connection says. */
    static int lag = -1;

    private record Held(long due, Runnable meet) {}

    private static final List<Held> HELD = new ArrayList<>();
    /** Until when whoever has parried may answer. */
    private static final Map<LivingEntity, Long> ANSWER = new WeakHashMap<>();
    private static final Map<LivingEntity, Active> BLOWS = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> DRAWN = new WeakHashMap<>(), CONTACT = new WeakHashMap<>();
    /** Attack events and hits, for the tests. */
    static int started, landed;

    static void clear() {
        BLOWS.clear();
        DRAWN.clear();
        CONTACT.clear();
        ANSWER.clear();
        HELD.clear();
    }

    /** Whether someone has a blow going. */
    static boolean busy(LivingEntity body) {
        return BLOWS.containsKey(body);
    }

    /** The blow going on, or null; for the tests. */
    static Blow of(LivingEntity body) {
        return BLOWS.get(body);
    }

    static void press(ServerPlayer player, int direction) {
        if (!enabled()) return;
        var now = BLOWS.get(player);
        if (direction == GUARD_UP) {
            guard(player);
            return;
        }
        if (direction == GUARD_DOWN) {
            lower(player);
            return;
        }
        if (direction >= DODGE && direction <= DODGE + 2) {
            dodge(player, direction - DODGE);
            return;
        }
        if (direction == LET_GO) {
            if (now != null && !now.released && now.numbers[MOVE] != GUARD) {
                now.released = true;
                tell(player, now);
            }
            return;
        }
        if (direction < ANY || direction > BASH || player.isSpectator() || !player.isAlive() || Vitals.down(player) || Vitals.out(player) || Carry.by(player) != null
                || Grapple.occupied(player) || Throws.winding(player)) return;
        if (now != null && now.numbers[MOVE] == GUARD) {
            BLOWS.remove(player);
            start(player, direction, now);
            return;
        }
        if (now != null && now.numbers[MOVE] == RECOIL) return;
        if (now != null) {
            // Only once the strike is past: a press during it waits, and one before it is lost.
            if (now.time() >= now.lengths()[0]) now.queued = direction;
            return;
        }
        start(player, direction, null);
    }

    /** Raises a weapon or the fists across the body, which also calls off a wind-up. A shield is Minecraft's. */
    static boolean guard(LivingEntity who) {
        if (!enabled() || who.getOffhandItem().getItem() instanceof ShieldItem || !free(who)) return false;
        var now = BLOWS.get(who);
        if (now != null && now.numbers[MOVE] == GUARD && !now.released) return true;
        var blow = pose(who, GUARD, false);
        if (blow != null) {
            blow.raised = who.level().getGameTime();
            tell(who, blow);
        }
        return blow != null;
    }

    /** A mob's guard: it parries only if it means to. */
    static void block(Mob mob, boolean parries) {
        if (guard(mob) && !parries && BLOWS.get(mob) instanceof Active blow && blow.numbers[MOVE] == GUARD) blow.raised = 0;
    }

    static void lower(LivingEntity who) {
        var now = BLOWS.get(who);
        if (now != null && now.numbers[MOVE] == GUARD && !now.released) {
            now.released = true;
            tell(who, now);
        }
    }

    private static void dodge(ServerPlayer player, int way) {
        if (!free(player) || !player.onGround() || player.isPassenger() || Gait.of(player).way() != Gait.Way.WALK || Vitals.get(player, "vital.oxygen") >= WINDED) return;
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        var to = way == 0 ? new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw)) : new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw)).scale(way == 1 ? 1 : -1);
        player.setDeltaMovement(to.scale(0.4).add(0, 0.12, 0));
        player.hurtMarked = true;
        breath(player, DODGES);
        var blow = pose(player, BACK + way, true);
        if (blow != null) tell(player, blow);
    }

    /** Neither down nor in the middle of a strike or thrown back. */
    private static boolean free(LivingEntity who) {
        if (!who.isAlive() || who.isSpectator() || Vitals.down(who) || Vitals.out(who) || Carry.by(who) != null || Grapple.occupied(who)) return false;
        var now = BLOWS.get(who);
        if (now == null) return true;
        var l = now.lengths();
        return now.numbers[MOVE] != RECOIL && (!cuts((int) now.numbers[MOVE]) || now.time() < l[0] || now.time() >= l[0] + l[1] + l[2]);
    }

    /** Whether a move is a blow that meets someone. */
    private static boolean cuts(int move) {
        return move < GUARD || move == RIPOSTE || move == HEADBUTT;
    }

    /** Whatever blow or guard someone had going is over, for everyone who sees them. */
    static void drop(LivingEntity who) {
        var now = BLOWS.remove(who);
        if (now == null) return;
        now.numbers[MOVE] = -1;
        tell(who, now);
    }

    /** Whether someone's guard went up just in time for what arrives now. */
    static boolean parries(LivingEntity who) {
        var guard = BLOWS.get(who);
        return guard != null && guard.numbers[MOVE] == GUARD && who.level().getGameTime() - guard.raised <= PARRY;
    }

    /** Puts a body into a move that winds nothing up, from wherever it is; null when neither arm is any good. */
    private static Active pose(LivingEntity who, int move, boolean released) {
        var main = who.getMainArm();
        boolean right = !useless(who, main);
        if (!right && useless(who, main.getOpposite())) return null;
        var before = BLOWS.get(who);
        float[] numbers = new float[IN];
        numbers[CLASS] = Arm.of(right ? who.getMainHandItem() : who.getOffhandItem()).ordinal();
        numbers[MOVE] = move;
        numbers[SPEED] = speed(who, who.getMainHandItem());
        numbers[CLUMSY] = clumsy(who);
        numbers[DIST] = 36;
        numbers[SIDE] = (main == HumanoidArm.RIGHT) == right ? 1 : -1;
        numbers[SEED] = who.getRandom().nextFloat();
        numbers[STOP] = -1;
        numbers[BEFORE] = before == null ? -1 : before.numbers[MOVE];
        numbers[WAS] = before == null ? 0 : before.time();
        var blow = new Active(numbers, released, 0);
        BLOWS.put(who, blow);
        return blow;
    }

    /** Takes hold of something at a place and hauls at it for {@code ticks}; null if the body can't. */
    static Blow heave(LivingEntity who, Vec3 at, int ticks) {
        if (!free(who)) return null;
        var blow = pose(who, HEAVE, true);
        if (blow == null) return null;
        var to = at.subtract(who.getEyePosition());
        blow.numbers[CLASS] = Arm.HANDS.ordinal();
        blow.numbers[SPEED] = ticks;
        blow.numbers[PITCH] = (float) Math.atan2(-to.y, to.horizontalDistance());
        blow.numbers[DIST] = (float) (to.length() * 16 / scale(who));
        if (who instanceof Mob mob) {
            float yaw = (float) Math.toDegrees(Mth.atan2(-to.x, to.z));
            mob.setYRot(yaw);
            mob.yHeadRot = mob.yBodyRot = yaw;
            mob.getNavigation().stop();
        }
        tell(who, blow);
        return blow;
    }

    /** Thrown back, for longer after a running blow. */
    static void stagger(LivingEntity who, boolean longer) {
        var blow = pose(who, RECOIL, true);
        if (blow == null) return;
        blow.numbers[CHARGE] = longer ? 1 : 0;
        tell(who, blow);
        if (who instanceof Mob mob) mob.getNavigation().stop();
    }

    static void breath(LivingEntity who, float cost) {
        if (!Health.decides(who) || who instanceof Player p && p.getAbilities().instabuild || Bodies.of(who) != Bodies.Kind.FLESH) return;
        var after = Injuries.copy(Injuries.of(who));
        after.merge("vital.oxygen", cost, (a, b) -> Math.max(a, Math.min(0.45f, a + b)));
        who.setData(Injuries.STATE, after);
        Vitals.watch(who);
    }

    private static boolean faces(LivingEntity body, LivingEntity other, double least) {
        var to = other.position().subtract(body.position()).multiply(1, 0, 1).normalize();
        return Vec3.directionFromRotation(0, body.getYHeadRot()).dot(to) > least;
    }

    /** The hand lets go of what it holds; it lies there for anybody. */
    static void disarm(LivingEntity body) {
        var stack = body.getMainHandItem();
        if (stack.isEmpty() || !enabled() || body instanceof Player p && p.getAbilities().instabuild) return;
        // Out of the hand first: it is never in two places.
        body.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var dropped = body.spawnAtLocation(stack, body.getBbHeight() * 0.6f);
        if (dropped != null) dropped.setPickUpDelay(30);
    }

    /** A hard blow on the forearm that holds, or a break anywhere in that arm, loses the weapon. */
    static void wounded(LivingEntity body, String region, float blow, Map<String, Float> before, Map<String, Float> after) {
        if (!region.startsWith(body.getMainArm() == HumanoidArm.RIGHT ? "right_" : "left_") || !region.endsWith("arm")) return;
        boolean broke = after.getOrDefault(region + ".bone", 0f) >= 0.5f && before.getOrDefault(region + ".bone", 0f) < 0.5f;
        if (broke || blow >= DISARMS && region.endsWith("forearm")) disarm(body);
    }

    /** True while a bad arm or none lets only the other one, or a leg, strike. */
    private static boolean useless(LivingEntity body, HumanoidArm arm) {
        return Vitals.armLost(body, arm) || Vitals.limp(body, arm == HumanoidArm.RIGHT ? "right" : "left") > 0.5f;
    }

    /** How badly someone strikes, 0 to 1: tired, hurt, maimed, weak or drunk. */
    static float clumsy(LivingEntity body) {
        float bad = Math.max(Vitals.get(body, "vital.weak"), Vitals.get(body, "vital.oxygen") * 2);
        bad = Math.max(bad, Math.max(Vitals.sick(body), Vitals.get(body, "vital.pain") * 0.5f));
        bad = Math.max(bad, 1 - Gait.of(body).sure());
        if (body.hasEffect(MobEffects.CONFUSION)) bad = Math.max(bad, 0.8f);
        return Mth.clamp(bad, 0, 1);
    }

    /** How winded someone is, 0 to 1. */
    static float winded(LivingEntity body) {
        return Mth.clamp(Vitals.get(body, "vital.oxygen") * 2, 0, 1);
    }

    /**
     * How a weapon's weight shows in a blow (2461): the heavy hit harder and the light cut shallower. Force, then depth.
     */
    static float[] weight(Arm arm) {
        return switch (arm) {
            case GREAT -> new float[] {1.3f, 1.1f};
            case MACE -> new float[] {1.2f, 1};
            case AXE -> new float[] {1.15f, 1.05f};
            case KNIFE -> new float[] {0.8f, 0.7f};
            default -> new float[] {1, 1};
        };
    }

    private static float speed(LivingEntity body, ItemStack weapon) {
        var attribute = body.getAttribute(Attributes.ATTACK_SPEED);
        return (float) (attribute != null ? attribute.getValue() : 4 + Arm.modified(weapon, Attributes.ATTACK_SPEED));
    }

    /** The first thing that can be hit on the look within {@code reach}, and how far it is from the eyes. */
    static LivingEntity aimed(LivingEntity who, double reach, double[] far) {
        Vec3 eyes = who.getEyePosition(), to = eyes.add(who.getLookAngle().scale(reach));
        LivingEntity nearest = null;
        far[0] = reach;
        for (var e : who.level().getEntitiesOfClass(LivingEntity.class, who.getBoundingBox().inflate(reach + 1), e -> e != who && !e.isSpectator() && e.isPickable())) {
            var box = Hitboxes.picked(e).inflate(0.1);
            var hit = box.contains(eyes) ? eyes : box.clip(eyes, to).orElse(null);
            if (hit != null && eyes.distanceTo(hit) < far[0]) {
                far[0] = eyes.distanceTo(hit);
                nearest = e;
            }
        }
        return nearest;
    }

    /** How far along the look the blade has to get to be in the body, not only at the box around it. */
    private static double into(LivingEntity who, LivingEntity at, double box) {
        var anatomy = Anatomy.of(at);
        double met = Double.MAX_VALUE;
        if (anatomy != null) {
            float[] all = Hitboxes.boxes(at, anatomy);
            for (int r = 0; r < anatomy.regions().size(); r++) {
                double along = Hitboxes.entry(all, r, who.getEyePosition().subtract(at.position()), who.getLookAngle(), 8, 0);
                if (along >= 0) met = Math.min(met, along);
            }
        }
        return (met == Double.MAX_VALUE ? box + 0.15 : met) + 0.15;
    }

    private static int follows(int move, Arm arm, int combo) {
        if (arm == Arm.SPEAR || arm == Arm.KNIFE) return combo % 3 == 1 ? RIGHT : combo % 3 == 2 ? LEFT : THRUST;
        if (arm == Arm.HANDS) return combo % 4 == 2 ? RIGHT : combo % 4 == 3 ? OVER : THRUST;
        return switch (combo % 4) {
            case 0 -> RIGHT;
            case 1 -> LEFT;
            case 2 -> OVER;
            default -> THRUST;
        };
    }

    private static void start(LivingEntity who, int direction, Active before) {
        var main = who.getMainArm();
        boolean right = !useless(who, main), left = !useless(who, main.getOpposite());
        float side = main == HumanoidArm.RIGHT ? 1 : -1;
        var weapon = who.getMainHandItem();
        var arm = Arm.of(weapon);
        boolean other = false, kicks = false;
        if (direction == BASH) {
            if (!(who.getOffhandItem().getItem() instanceof ShieldItem) || !left) return;
            arm = Arm.SHIELD;
            side = -side;
            other = true;
        } else if (!right) {
            side = -side;
            other = true;
            arm = left ? Arm.of(who.getOffhandItem()) : Arm.HANDS;
            kicks = !left;
            if (kicks && Gait.of(who).way() != Gait.Way.WALK) return;
        }
        long now = who.level().getGameTime();
        if (before == null && now < DRAWN.getOrDefault(who, 0L)) return;
        int combo = before == null || before.combo + 1 >= COMBO ? 0 : before.combo + 1;

        double range = who instanceof Player p ? p.entityInteractionRange() / 3 : 1;
        var far = new double[1];
        boolean answers = direction != BASH && !kicks && ANSWER.getOrDefault(who, -1L) >= now;
        // Crouched over one who cannot get up: the finisher, not a low sweep.
        if (direction != BASH && who instanceof ServerPlayer p && p.isCrouching() && !other && Grapple.finish(p, arm)) return;
        var at = who instanceof Mob mob ? mob.getTarget() : aimed(who, arm.reach * range, far);
        if (who instanceof Mob) far[0] = at == null ? 1.5 : Math.max(0.3, who.getEyePosition().distanceTo(at.getBoundingBox().getCenter()) - at.getBbWidth() / 2);
        else if (at != null) far[0] = into(who, at, far[0]);

        int move;
        if (kicks) move = JUMP;
        else if (answers) move = RIPOSTE;
        else if (direction == BASH) move = before != null ? RIGHT : THRUST;
        else if (who instanceof Mob) move = arm == Arm.HANDS ? who.getRandom().nextBoolean() ? RIGHT : LEFT : arm == Arm.SPEAR ? THRUST : follows(0, arm, who.getRandom().nextInt(3));
        // Bare hands: from the guard they shove; nose to nose the forehead or the elbow.
        else if (arm == Arm.HANDS && before != null && before.numbers[MOVE] == GUARD) move = RUN;
        else if (arm == Arm.HANDS && at != null && far[0] < 0.7) move = direction == OVER ? HEADBUTT : ELBOW;
        // Looking down at what is near, bare legs do it.
        else if (arm == Arm.HANDS && who.getXRot() > 35 && at != null) move = JUMP;
        else if (who.isSprinting()) move = RUN;
        else if (!who.onGround() && who.getDeltaMovement().y < -0.1 && !who.isInWater() && !who.isPassenger()) move = JUMP;
        else if (who.isCrouching()) move = LOW;
        else if (direction != ANY) move = direction;
        else move = before == null ? arm == Arm.SPEAR || arm == Arm.KNIFE || arm == Arm.HANDS ? THRUST : RIGHT : follows(0, arm, combo);
        // Straight punches come from one fist and then the other.
        if (arm == Arm.HANDS && move == THRUST && right && left && before != null && before.numbers[SIDE] == side) side = -side;

        float pitch = who instanceof Mob && at != null
                ? (float) Math.atan2(who.getEyeY() - at.getY() - at.getBbHeight() * (0.45 + 0.4 * who.getRandom().nextDouble()), Math.max(0.3, at.position().subtract(who.position()).horizontalDistance()))
                : who.getXRot() * Mth.DEG_TO_RAD;
        float[] numbers = new float[IN];
        numbers[CLASS] = arm.ordinal();
        numbers[MOVE] = move;
        // Out of breath from a long fight, every swing is slower (2465).
        numbers[SPEED] = speed(who, weapon) * (1 - TIRED_SLOWS * winded(who));
        // Mobs see badly in the dark as well; a blow at a run goes wide more easily (2464).
        boolean dark = who instanceof Mob && who.level().getMaxLocalRawBrightness(net.minecraft.core.BlockPos.containing(who.getEyePosition())) < 5;
        numbers[CLUMSY] = Math.min(1, clumsy(who) + (dark ? 0.35f : 0) + (move == RUN ? RUN_WIDE : 0));
        numbers[PITCH] = pitch;
        // Pixels of a model, from the eyes.
        numbers[DIST] = (float) (far[0] * 16 / scale(who));
        numbers[SIDE] = side;
        numbers[SEED] = who.getRandom().nextFloat();
        numbers[STOP] = -1;
        numbers[BEFORE] = before == null ? -1 : before.numbers[MOVE];
        numbers[WAS] = before == null ? 0 : before.time();
        // A kick goes out level with the floor, so what counts for it is how far away along the floor that is.
        double gap = arm == Arm.HANDS && move == JUMP ? far[0] * Math.cos(pitch) - KICKS_FROM : far[0] - STEP_FROM;
        var blow = new Active(numbers, who instanceof Mob, at == null || who instanceof Mob ? 0 : (float) Mth.clamp(gap, 0, STEP_MOST));
        blow.other = other;
        blow.combo = combo;
        blow.at = at;
        blow.contact = CONTACT.getOrDefault(who, 0L);
        BLOWS.put(who, blow);
        if (answers) ANSWER.remove(who);
        started++;
        tire(who, arm.effort);
        tell(who, blow);
    }

    /** Blows take breath, as far as short of it and no further: nobody faints from swinging. */
    private static void tire(LivingEntity who, float effort) {
        if (!Health.decides(who) || who instanceof Player p && p.getAbilities().instabuild || Bodies.of(who) != Bodies.Kind.FLESH) return;
        var state = Injuries.of(who);
        float air = state.getOrDefault("vital.oxygen", 0f);
        if (air >= 0.3f) return;
        var after = Injuries.copy(state);
        after.put("vital.oxygen", Math.min(0.3f, air + effort));
        who.setData(Injuries.STATE, after);
        Vitals.watch(who);
    }

    private static void tell(LivingEntity who, Blow blow) {
        var numbers = new ArrayList<Float>(IN);
        for (float n : blow.numbers) numbers.add(n);
        var packet = new Strikes(who.getId(), numbers, blow.released, blow.step);
        if (!(who instanceof FakePlayer)) PacketDistributor.sendToPlayersTrackingEntityAndSelf(who, packet);
    }

    static void tick(MinecraftServer server) {
        knelt(server.overworld().getGameTime());
        for (var held : new ArrayList<>(HELD)) {
            if (server.overworld().getGameTime() < held.due) continue;
            HELD.remove(held);
            held.meet.run();
        }
        // Resting: blows stay where they are.
        if (BLOWS.isEmpty() || !Engine.Part.MOTION.ready()) return;
        for (var who : new ArrayList<>(BLOWS.keySet())) {
            var blow = BLOWS.get(who);
            if (who == null || blow == null) continue;
            if (!who.isAlive() || who.isRemoved() || Vitals.down(who) || Vitals.out(who) || !enabled()) {
                BLOWS.remove(who);
                // The others let go of it as well.
                if (!who.isRemoved()) {
                    blow.numbers[MOVE] = -1;
                    tell(who, blow);
                }
                continue;
            }
            step(who, blow);
        }
    }

    private static void step(LivingEntity who, Active blow) {
        if (who instanceof Mob mob && blow.at != null && blow.time() < blow.lengths()[0]) {
            // Follows the one it is after until the strike begins.
            float yaw = (float) Math.toDegrees(Mth.atan2(-(blow.at.getX() - mob.getX()), blow.at.getZ() - mob.getZ()));
            mob.setYRot(yaw);
            mob.yHeadRot = mob.yBodyRot = yaw;
        }
        boolean was = blow.released;
        float from = blow.time(), to = blow.next();
        if (was != blow.released) tell(who, blow);
        var l = blow.lengths();
        float start = l[0], end = l[0] + l[1] + l[2] * 0.5f;
        int move = (int) blow.numbers[MOVE];
        if (cuts(move) && blow.numbers[STOP] < 0 && to > start && from < end && blow.through > 0) sweep(who, blow, Math.max(from, start), Math.min(to, end));
        // Parried or clashed: something else is going on now.
        if (BLOWS.get(who) != blow) return;
        // A player's own game moves them into a blow; only a made-up one has none.
        if (who instanceof FakePlayer) who.move(MoverType.SELF, blow.stepNow(who));
        blow.numbers[TIME] = to;
        l = blow.lengths();
        // The next blow of a combo starts once this one is through, and not so soon that it would be swallowed.
        if (blow.queued >= ANY && to >= Math.max(l[0] + l[1] + l[2], l[1] / 2 + HURTS_AGAIN) && blow.combo + 1 < COMBO && blow.numbers[STOP] < 0) {
            BLOWS.remove(who);
            start(who, blow.queued, blow);
        } else if (to >= blow.end()) {
            BLOWS.remove(who);
            if (blow.queued >= ANY) start(who, blow.queued, null);
        }
    }

    // --- The blade -----------------------------------------------------------

    static float scale(LivingEntity body) {
        return (body instanceof Player ? 0.9375f : 1) * body.getScale() * (body.isBaby() ? 0.5f : 1);
    }

    /** A point of the model of someone striking, in the world. */
    static Vec3 world(LivingEntity body, float[] out, int at) {
        float scale = scale(body) * PIXEL, yaw = body.getYRot() * Mth.DEG_TO_RAD;
        double right = -out[at] * scale, up = (24 - out[at + 1]) * scale - (body.isCrouching() ? 0.15 : 0), ahead = -out[at + 2] * scale;
        return body.position().add(-Mth.cos(yaw) * right - Mth.sin(yaw) * ahead, up, -Mth.sin(yaw) * right + Mth.cos(yaw) * ahead);
    }

    private record Contact(Entity victim, String region, double along, Vec3 point) {}

    private static void sweep(LivingEntity who, Active blow, float from, float to) {
        var arm = Arm.values()[(int) blow.numbers[CLASS]];
        var near = who.level().getEntities(who, who.getBoundingBox().inflate(arm.reach + 2),
                e -> e instanceof LivingEntity && !e.isSpectator() && !e.isRemoved() && !blow.done.contains(e) && e != who.getVehicle() && !who.getPassengers().contains(e)
                        && (((LivingEntity) e).isAlive() || Fallen.of((LivingEntity) e) != null));
        var boxes = new java.util.HashMap<Entity, float[]>();
        var time = blow.numbers[TIME];
        // Where the tip was as this tick's part of the strike began, so that even a first meeting has a speed.
        if (blow.last == null) {
            blow.numbers[TIME] = from;
            var out = solve(blow.numbers);
            if (out != null) blow.last = world(who, out, TIP);
        }
        for (int i = 1; i <= STEPS && blow.through > 0; i++) {
            blow.numbers[TIME] = from + (to - from) * i / STEPS;
            var out = solve(blow.numbers);
            if (out == null) break;
            Vec3 grip = world(who, out, GRIP), tip = world(who, out, TIP);
            Vec3 shoulder = world(who, out, ARMS + (blow.numbers[SIDE] < 0 ? 7 : 0));
            var wall = who.level().clip(new ClipContext(shoulder, tip, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
            double free = wall.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : shoulder.distanceTo(wall.getLocation());
            var was = blow.last;
            blow.last = tip;
            if (arm.blade >= 4 && clashes(who, near, grip, tip)) break;
            var contact = first(who, near, boxes, grip, tip, arm == Arm.HANDS ? 0.12f : 0.04f);
            // The tip can pass a thin part between two looks.
            if (contact == null && was != null && (contact = first(who, near, boxes, was, tip, 0)) != null) contact = new Contact(contact.victim, contact.region, 1, contact.point);
            if (contact != null && !blow.done.contains(contact.victim) && shoulder.distanceTo(contact.point) <= free) {
                Vec3 way = was == null || tip.distanceToSqr(was) < 1e-6 ? tip.subtract(grip) : tip.subtract(was);
                land(who, blow, contact, way.normalize(), was == null ? 0 : tip.distanceTo(was) * STEPS / (to - from));
                if (blow.numbers[STOP] >= 0) {
                    time = blow.numbers[STOP];
                    tell(who, blow);
                    break;
                }
            } else if (free < Double.MAX_VALUE) {
                catches(who, blow, wall, was == null ? Vec3.ZERO : tip.subtract(was), STEPS / (to - from));
                blow.numbers[STOP] = blow.numbers[TIME];
                time = blow.numbers[TIME];
                tell(who, blow);
                break;
            }
        }
        blow.numbers[TIME] = time;
    }

    /** A swing that met nobody and comes into wood at speed may stay there. */
    private static void catches(LivingEntity who, Active blow, net.minecraft.world.phys.BlockHitResult wall, Vec3 moved, double perTick) {
        if (blow.other || !blow.done.isEmpty() || moved.lengthSqr() < 1e-6 || !who.level().getBlockState(wall.getBlockPos()).is(Wedged.CATCHES)) return;
        float quick = Mth.clamp((float) (moved.length() * perTick - 0.1) / 0.5f, 0, 1);
        int move = (int) blow.numbers[MOVE];
        float depth = Wedged.stays(who, Arm.values()[(int) blow.numbers[CLASS]], Wedged.WOOD, move == THRUST, quick, blow.numbers[CHARGE]);
        if (depth >= 0) Wedged.intoWood(who, wall.getBlockPos(), wall.getLocation(), moved.normalize(), depth);
    }

    /** Two strikes whose blades meet: both are thrown back, and the much weaker one loses the weapon. */
    private static boolean clashes(LivingEntity who, List<Entity> near, Vec3 grip, Vec3 tip) {
        for (var e : near) {
            var other = BLOWS.get((LivingEntity) e);
            if (other == null) continue;
            int move = (int) other.numbers[MOVE];
            var l = other.lengths();
            if (move >= GUARD && move != RIPOSTE || Arm.values()[(int) other.numbers[CLASS]].blade < 4) continue;
            var them = (LivingEntity) e;
            Vec3 at = null;
            float now = other.time();
            // Their clock may not have run yet this tick, so their blade counts from now to a tick on.
            for (float on = 0; on <= 1 && at == null; on += 0.5f) {
                if (now + on <= l[0] || now + on >= l[0] + l[1] + l[2]) continue;
                other.numbers[TIME] = now + on;
                var out = solve(other.numbers);
                if (out == null) break;
                Vec3 from = world(them, out, GRIP), to = world(them, out, TIP);
                for (int i = 0; i <= 8 && at == null; i++) {
                    var mine = grip.lerp(tip, i / 8.0);
                    for (int j = 0; j <= 8; j++) if (mine.distanceToSqr(from.lerp(to, j / 8.0)) < 0.35 * 0.35) at = mine;
                }
            }
            other.numbers[TIME] = now;
            if (at == null) continue;
            double a = strength(who), b = strength(them);
            stagger(who, false);
            stagger(them, false);
            push(who, them, 0.35);
            push(them, who, 0.35);
            if (who.level() instanceof net.minecraft.server.level.ServerLevel level) level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.05, 0.05, 0.05, 0.3);
            feel(who, them, Felt.METAL, 1);
            if (a < b * 0.6) disarm(who);
            else if (b < a * 0.6) disarm(them);
            return true;
        }
        return false;
    }

    /** By the weapon, the size and the breath left. */
    static double strength(LivingEntity body) {
        var damage = body.getAttribute(Attributes.ATTACK_DAMAGE);
        return (1 + (damage == null ? 1 : damage.getValue())) * body.getBbHeight() * body.getBbWidth() * (1 - Math.min(0.8, Vitals.get(body, "vital.oxygen") * 2));
    }

    /** Only as far up as it takes to come unstuck from the ground, about a tenth of a block. */
    public static void grounded(LivingEntity who) {
        var way = who.getDeltaMovement();
        if (enabled() && way.y > 0.1) who.setDeltaMovement(way.x, 0.1, way.z);
    }

    private static void push(LivingEntity who, LivingEntity from, double hard) {
        who.knockback(hard, from.getX() - who.getX(), from.getZ() - who.getZ());
        who.hurtMarked = true;
    }

    private static void feel(LivingEntity who, LivingEntity victim, int material, float strength) {
        if (!(who instanceof FakePlayer)) PacketDistributor.sendToPlayersTrackingEntityAndSelf(who, new Felt(who.getId(), victim.getId(), material, strength));
    }

    private static Contact first(LivingEntity who, List<Entity> near, Map<Entity, float[]> boxes, Vec3 from, Vec3 to, float thick) {
        Contact first = null;
        for (var e : near) {
            var body = (LivingEntity) e;
            var anatomy = Anatomy.of(body);
            float[] all = anatomy == null ? null : boxes.computeIfAbsent(e, k -> Hitboxes.boxes(body, anatomy));
            if (all == null) {
                var hit = body.getBoundingBox().inflate(thick).clip(from, to).orElse(body.getBoundingBox().contains(from) ? from : null);
                if (hit != null) {
                    double along = from.distanceTo(hit) / Math.max(1e-6, from.distanceTo(to));
                    if (first == null || along < first.along) first = new Contact(e, null, along, hit);
                }
                continue;
            }
            Vec3 a = from.subtract(body.position()), way = to.subtract(from);
            for (int r = 0; r < anatomy.regions().size(); r++) {
                if (Vitals.get(body, anatomy.regions().get(r) + ".lost") > 0) continue;
                double along = Hitboxes.entry(all, r, a, way, 1, thick);
                if (along >= 0 && (first == null || along < first.along)) first = new Contact(e, anatomy.regions().get(r), along, from.add(way.scale(along)));
            }
        }
        return first;
    }

    /** Sharp ones cut where they slash and go in where they stab; the rest bruises and breaks. */
    static Injuries.Kind kind(ItemStack weapon, Arm arm, int move, double along) {
        boolean stabs = move == THRUST || move == RIPOSTE || move == LOW && arm == Arm.KNIFE || move == RUN && (arm == Arm.SWORD || arm == Arm.KNIFE || arm == Arm.SPEAR);
        if (arm == Arm.HANDS || arm == Arm.SHIELD || arm == Arm.BOW || move == ELBOW) return Injuries.Kind.BLUNT;
        boolean sharp = arm == Arm.SWORD || arm == Arm.KNIFE || arm == Arm.AXE || weapon.is(Injuries.CUTS);
        // The shaft, the hilt and the back of the head are dull.
        if (arm == Arm.SPEAR) return stabs || move == OVER || move == JUMP ? Injuries.Kind.PIERCE : Injuries.Kind.BLUNT;
        if (along < 0.15 && arm.blade >= 8) return Injuries.Kind.BLUNT;
        if (sharp) return stabs ? arm == Arm.AXE ? Injuries.Kind.BLUNT : Injuries.Kind.PIERCE : Injuries.Kind.CUT;
        return weapon.is(Injuries.PIERCES) && move != RIGHT && move != LEFT ? Injuries.Kind.PIERCE : Injuries.Kind.BLUNT;
    }

    /**
     * How deep an edge or point goes, by where along it and how fast (blocks per tick) it met: the middle of a blade at
     * speed is deep, its very tip only grazes. A stab enters by its point, so only speed counts there.
     */
    static float deep(Injuries.Kind kind, Arm arm, double along, double speed, float charge, float clumsy) {
        float quick = Mth.clamp((float) (speed - 0.1) / 0.5f, 0, 1), met = quick;
        if (kind == Injuries.Kind.CUT && arm.blade >= 8) met = along > 0.9 ? -1 : along > 0.75 || along < 0.3 ? quick * 0.4f : quick;
        return Mth.clamp(met + 0.3f * charge - 0.5f * clumsy, -1, 1);
    }

    private static void land(LivingEntity who, Active blow, Contact contact, Vec3 way, double speed) {
        var arm = Arm.values()[(int) blow.numbers[CLASS]];
        int move = (int) blow.numbers[MOVE];
        var victim = (LivingEntity) contact.victim;
        long now = who.level().getGameTime();
        // A heavy or wide blow goes on into a second body, with less behind it.
        boolean second = !blow.done.isEmpty();
        float force = 1 + 0.5f * blow.numbers[CHARGE];
        if (move == RUN) force *= 1.15f;
        if (second) force *= 0.4f + (float) Math.min(0.5, who.getAttributes().hasAttribute(Attributes.SWEEPING_DAMAGE_RATIO) ? who.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO) : 0);
        if (!second) blow.through = blow.numbers[CHARGE] > 0.5f || (arm == Arm.GREAT || arm == Arm.AXE) && move != THRUST ? 2 : 1;
        blow.done.add(victim);
        blow.through--;
        var weapon = blow.other ? ItemStack.EMPTY : who.getMainHandItem();
        var kind = kind(weapon, arm, move, contact.along);
        var heavy = weight(arm);
        force *= heavy[0];
        float cut = deep(kind, arm, contact.along, speed, blow.numbers[CHARGE], blow.numbers[CLUMSY]);
        final float deep = kind != Injuries.Kind.BLUNT ? Math.min(1, cut * heavy[1]) : cut;
        if (move == RIPOSTE) force *= 1.6f;
        float hard = force;
        // Someone far from the server sees the blow late: give their key the time to arrive.
        int late = victim instanceof ServerPlayer p && p.connection != null ? Math.min(LATE_MOST, (lag >= 0 ? lag : p.connection.latency()) / 50) : 0;
        var with = who.getMainHandItem();
        Runnable meet = () -> {
            // A hit that arrives late lands with what struck it, or not at all.
            if (blow.other || (with.isEmpty() ? who.getMainHandItem().isEmpty() : who.getMainHandItem() == with)) meet(who, blow, victim, contact, way, kind, hard, deep, late);
        };
        var guard = BLOWS.get(victim);
        if (late > 0 && (guard == null || guard.numbers[MOVE] != GUARD)) HELD.add(new Held(now + late, meet));
        else meet.run();
        blow.contact = now;
        CONTACT.put(who, now);
    }

    /** The blade has arrived: parried, blocked, or in. */
    private static void meet(LivingEntity who, Active blow, LivingEntity victim, Contact contact, Vec3 way, Injuries.Kind kind, float force, float deep, int late) {
        if (!who.isAlive() || victim.isRemoved()) return;
        var arm = Arm.values()[(int) blow.numbers[CLASS]];
        int move = (int) blow.numbers[MOVE];
        var guard = BLOWS.get(victim);
        // A shield raised just before contact parries too; held longer it is Minecraft's plain block.
        if (victim.isUsingItem() && victim.getUseItem().getItem() instanceof ShieldItem && victim.getTicksUsingItem() <= PARRY + late && faces(victim, who, 0.35)) {
            parried(who, blow, victim, Felt.WOOD);
            return;
        }
        if (guard != null && guard.numbers[MOVE] == GUARD && faces(victim, who, 0.35)) {
            long now = who.level().getGameTime();
            var wood = victim.getMainHandItem().getItem() instanceof net.minecraft.world.item.TieredItem t && t.getTier() == net.minecraft.world.item.Tiers.WOOD;
            int sound = wood ? Felt.WOOD : Felt.METAL;
            if (now - guard.raised <= PARRY + late) {
                parried(who, blow, victim, sound);
                return;
            }
            if (!guard.released) {
                if (Vitals.get(victim, "vital.oxygen") < WINDED) {
                    breath(victim, BLOCKS * force);
                    push(victim, who, 0.3);
                    feel(who, victim, sound, force);
                    blow.through = 0;
                    blow.numbers[STOP] = blow.time();
                    // Running into a guard leaves the runner open.
                    if (move == RUN) stagger(who, false);
                    return;
                }
                stagger(victim, false);
                force *= 0.6f;
            }
        }
        // On their knees from a blow to the legs, they are easy to finish (2467).
        if (KNELT.getOrDefault(victim, 0L) > who.level().getGameTime()) {
            force *= 1.3f;
            deep = Math.min(1, deep + 0.15f);
        }
        // From behind, or in their sleep, nothing is braced; worse while they are busy with another in front (2469).
        if (victim.isSleeping() || !faces(victim, who, -0.3)) {
            force *= 1.35f;
            deep = Math.min(1, deep + 0.25f);
            if (who.level().getGameTime() - CONTACT.getOrDefault(victim, -100L) < BUSY) {
                force *= 1.2f;
                deep = Math.min(1, deep + 0.1f);
            }
        }
        var head = contact.region != null && contact.region.equals("head");
        boolean armoured = contact.region != null && Armor.SLOTS.stream().anyMatch(s -> Armor.covers(s, contact.region) && victim.getItemBySlot(s).getItem() instanceof net.minecraft.world.item.ArmorItem);
        feel(who, victim, armoured ? Felt.ARMOR : kind == Injuries.Kind.BLUNT && head ? Felt.BONE : Felt.FLESH, force);
        // A shove at one who already reels puts them on the ground.
        if (arm == Arm.HANDS && move == RUN && guard != null && guard.numbers[MOVE] == RECOIL) Tumbles.fall(victim, DeathPayload.Manner.STAGGER, way.scale(0.25), Orders.Act.GUARD, "");
        landing = new Landing(who, victim, contact.region, kind, contact.point.subtract(way.scale(0.6)), way, force, deep);
        struck = null;
        boolean shielded = victim.isBlocking() && faces(victim, who, 0);
        var with = who.getMainHandItem();
        try {
            if (who instanceof Mob mob) {
                if (mob.doHurtTarget(victim)) landed++;
            } else if (who instanceof Player player) {
                if (blow.other) {
                    float damage = arm == Arm.SHIELD ? 1 : move == JUMP ? 2.5f : 1;
                    if (victim.hurt(player.damageSources().playerAttack(player), damage)) landed++;
                    victim.knockback(arm == Arm.SHIELD ? 0.7 : 0.4, player.getX() - victim.getX(), player.getZ() - victim.getZ());
                } else {
                    // The blade has its own timing: Minecraft's charge is always full.
                    ((io.github.realhumancraft.mixin.ChargeAccessor) player).rhc$setCharge(1000);
                    player.attack(victim);
                    landed++;
                    // A shoulder at a run drives them back, over an edge if there is one (2468).
                    if (move == ELBOW || arm == Arm.HANDS && move == RUN) victim.knockback(move == RUN ? SHOULDER : 0.6, player.getX() - victim.getX(), player.getZ() - victim.getZ());
                }
            }
        } finally {
            landing = null;
        }
        if (!blow.other && who.getMainHandItem() == with) sticks(who, blow, victim, kind, deep, shielded);
        if (contact.region != null && legs(contact.region) && (deep > KNEELS_DEEP || force > KNEELS_FORCE)) kneel(victim);
        // Wood and stone give on bone and metal (2466).
        if (!blow.other && who.getMainHandItem() == with && (armoured || kind == Injuries.Kind.BLUNT && head || shielded)) snaps(who, with);
        if (arm == Arm.HANDS && move == JUMP) Wedged.kicked(who, victim);
    }

    /** Blows that bring one to the knees: a cut this deep or a hit this hard on a leg, and for how long. */
    private static final float KNEELS_DEEP = 0.35f, KNEELS_FORCE = 1.25f, TIRED_SLOWS = 0.35f, RUN_WIDE = 0.25f;
    private static final int KNEELS_FOR = 50, BUSY = 20;
    /** How hard a shoulder at a run shoves. */
    private static final double SHOULDER = 1.1;
    /** Chances that a weapon of wood or of stone breaks on bone or metal. */
    private static final float WOOD_SNAPS = 0.08f, STONE_SNAPS = 0.04f;
    static final Map<LivingEntity, Long> KNELT = new java.util.WeakHashMap<>();

    static boolean legs(String region) {
        return region.contains("thigh") || region.contains("shin") || region.contains("knee") || region.contains("foot") || region.contains("leg");
    }

    /** Down on one knee for a while: they cannot walk, and they are easy to finish. */
    static void kneel(LivingEntity victim) {
        if (victim instanceof Player || !victim.isAlive() || Posture.move(victim) != 0) return;
        KNELT.put(victim, victim.level().getGameTime() + KNEELS_FOR);
        Posture.set(victim, new Posture(Posture.KNEEL, -1, victim.level().getGameTime(), 0, 0, 0, 0));
        if (victim instanceof Mob mob) mob.getNavigation().stop();
    }

    /** Each tick: who knelt from a blow gets up again when it is over. */
    static void knelt(long now) {
        if (KNELT.isEmpty()) return;
        KNELT.entrySet().removeIf(e -> {
            var body = e.getKey();
            if (now < e.getValue() && body.isAlive()) {
                if (body instanceof Mob mob) mob.getNavigation().stop();
                return false;
            }
            if (!body.hasData(Grapple.GIVEN) && !body.hasData(Grapple.BOUND)) Posture.clear(body, Posture.KNEEL);
            return true;
        });
    }

    /** A weapon of wood or stone that met bone or metal may break. */
    static void snaps(LivingEntity who, ItemStack weapon) {
        if (!(weapon.getItem() instanceof net.minecraft.world.item.TieredItem t)) return;
        float chance = t.getTier() == net.minecraft.world.item.Tiers.WOOD ? WOOD_SNAPS : t.getTier() == net.minecraft.world.item.Tiers.STONE ? STONE_SNAPS : 0;
        if (chance == 0 || who.getRandom().nextFloat() >= chance) return;
        who.level().playSound(null, who.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1, 0.9f);
        weapon.shrink(1);
    }

    private static void parried(LivingEntity who, Active blow, LivingEntity victim, int sound) {
        ANSWER.put(victim, who.level().getGameTime() + ANSWERS);
        blow.through = 0;
        stagger(who, blow.numbers[MOVE] == RUN);
        push(who, victim, 0.4);
        feel(who, victim, sound, 1);
    }

    /** Whether the blade stays in the body or the shield it has just met. */
    private static void sticks(LivingEntity who, Active blow, LivingEntity victim, Injuries.Kind kind, float deep, boolean shielded) {
        var arm = Arm.values()[(int) blow.numbers[CLASS]];
        float charge = blow.numbers[CHARGE];
        boolean stabs = kind == Injuries.Kind.PIERCE;
        var wound = struck;
        if (shielded) {
            float depth = Wedged.stays(who, arm, Wedged.SHIELD, stabs, deep, charge);
            if (depth < 0) return;
            Wedged.intoShield(who, victim, depth);
        } else if (wound != null && (kind == Injuries.Kind.CUT || stabs) && wound.letIn() > 0.3f) {
            // A chopping edge stops in the bone of a limb or the skull.
            boolean bone = !stabs && !wound.region().equals("chest") && !wound.region().equals("belly") && !wound.region().equals("neck");
            float depth = Wedged.stays(who, arm, bone ? Wedged.BONE : Wedged.FLESH, stabs, deep, charge);
            if (depth < 0) return;
            Wedged.intoBody(who, victim, wound, depth, bone);
            stagger(victim, false);
        } else return;
        // The arm stops where it is and comes back empty.
        blow.through = 0;
        blow.numbers[STOP] = blow.time();
        tell(who, blow);
    }

    // --- Events --------------------------------------------------------------

    static void onIncoming(LivingIncomingDamageEvent e) {
        if (landing != null && e.getEntity() == landing.victim && e.getSource().getDirectEntity() == landing.attacker) e.setAmount(e.getAmount() * landing.force);
    }

    /** Minecraft's sweep would hit who the blade never met. */
    static void onSweep(SweepAttackEvent e) {
        if (landing != null) e.setSweeping(false);
    }

    /** A client can't claim a hit: a body is only ever met by the blade. True when this attack was turned away. */
    static boolean refuse(AttackEntityEvent e) {
        if (landing != null || !enabled() || !(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer
                || !(e.getTarget() instanceof LivingEntity body) || Anatomy.of(body) == null) return false;
        e.setCanceled(true);
        return true;
    }

    /** Whether this mob strikes with a blade's path instead of hurting at once; if so it has begun. */
    public static boolean swings(Mob mob, Entity target) {
        // Held, tied or given up: nothing lands.
        if (landing == null && Undead.biting == null && Grapple.harmless(mob)) return true;
        // Over someone in bed there is no swing from where they stand: they bend down and bite.
        if (Undead.biting == null && mob instanceof Zombie && target instanceof LivingEntity asleep && asleep.isSleeping() && Undead.thinks()) return true;
        if (landing != null || Undead.biting != null || !enabled() || mob.level().isClientSide || mob.isBaby() || !(target instanceof LivingEntity) || !strikes(mob)) return false;
        // Not its turn: nothing lands.
        if (Clever.waits(mob)) return true;
        if (!BLOWS.containsKey(mob)) {
            if (mob.getTarget() == null) mob.setTarget((LivingEntity) target);
            start(mob, ANY, null);
        }
        return BLOWS.containsKey(mob);
    }

    private static boolean strikes(Mob mob) {
        return mob instanceof Zombie || mob instanceof AbstractSkeleton || mob instanceof AbstractPiglin || mob instanceof AbstractIllager;
    }

    /** A weapon just taken in the hand has to come out first. */
    static void onChange(LivingEquipmentChangeEvent e) {
        if (e.getSlot() == EquipmentSlot.MAINHAND && !ItemStack.isSameItem(e.getFrom(), e.getTo())) {
            DRAWN.put(e.getEntity(), e.getEntity().level().getGameTime() + Arm.of(e.getTo()).draw);
        }
    }

    private Fighting() {}
}
