package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Two bodies that have hold of each other (collar, neck lock, wrestling on the ground), finishers for whoever cannot
 * get up, giving up, and tying. The server decides all of it; {@link Posture} and {@link Carry} show it.
 */
final class Grapple {
    /** What ties hands: a lead or string; data packs add to it. */
    static final TagKey<Item> TIES = TagKey.create(Registries.ITEM, Injuries.id("ties_hands"));
    /** Blocks a hand reaches to take hold. */
    static final double REACH = 1.9;
    /** For tests: what every roll of a struggle or a resisted finisher comes out as, or below 0. */
    static float roll = -1;

    /** Pixels of a model to the side and ahead where whoever is held stands; hold.rs poses both for exactly this. */
    private static final double LOCK_SIDE = -2.5, LOCK_AHEAD = 4, CLINCH_AHEAD = 14;
    /** Pixels toward the head of the one below where whoever kneels astride them has their feet. */
    private static final double ASTRIDE_AHEAD = 1;
    /** Ticks in which the two come together when one takes hold. */
    static final int CLOSES = 6;
    private static final int TRY_EVERY = 16, CONTACT = 6, MOB_TRIES = 30, BITES = 40, WRESTLE_TICKS = 200, TIES_IN = 60, UNTIES_IN = 40;
    /** Ticks to snap on handcuffs, to unlock them, and to cut a rope; ticks between two tries of one who fights the
     * rope as it goes on; blocks a tied one may get from the post. */
    private static final int CUFFS_IN = 30, UNLOCKS_IN = 20, CUTS_IN = 16, FIGHT_EVERY = 20;
    private static final double POST_SLACK = 2.5;
    /** Ticks someone who gave up stays on their knees with no player near. */
    private static final int WAITS = 3600;
    /** Share of a bond that works loose each tick, at full strength: about five minutes. */
    private static final float LOOSENS = 1f / 6000;

    // --- Who is who ----------------------------------------------------------

    private static final class Hold {
        final LivingEntity holder, held;
        final int move;
        boolean squeeze, dragging;
        long next, tries, hits;
        int act;
        /** The part being torn off, how far it has gone, and when it was pulled last. */
        String tearing;
        float torn;
        long pulled;
        /** The region chosen on the wheel, pulled at again and again until it comes off or something else is done; -1 none. */
        int keeps = -1;
        /** Pulls so far, for the way each one looks. */
        int pulls;
        /** Where and when the one held was taken hold of: they are drawn in from there. */
        final Vec3 from;
        final float turned;
        final long since;

        Hold(LivingEntity holder, LivingEntity held, int move) {
            this.holder = holder;
            this.held = held;
            this.move = move;
            this.from = held.position();
            this.turned = held.getYRot();
            this.since = holder.level().getGameTime();
        }
    }

    /** Two on the ground: one on their back, one kneeling astride. */
    private static final class Wrestle {
        LivingEntity top, bottom;
        final long since;
        /** Where the hips of the one below are, and which way their head lies from there. */
        final Vec3 at;
        final float yaw;
        long next, hits;
        LivingEntity puncher;

        Wrestle(LivingEntity top, LivingEntity bottom, long since, Vec3 at, float yaw) {
            this.top = top;
            this.bottom = bottom;
            this.since = since;
            this.at = at;
            this.yaw = yaw;
        }

        LivingEntity other(LivingEntity one) {
            return one == top ? bottom : top;
        }
    }

    private record Finish(LivingEntity victim, int move, long since, String region, Injuries.Kind kind, ItemStack with) {}

    /** @param does what the work is: one of TIE_HANDS, TIE_FEET, UNTIE, UNLOCK, CUT */
    private record Tie(LivingEntity target, long since, int does, int hand, int how) {
        boolean unties() {
            return does == UNTIE || does == UNLOCK || does == CUT;
        }
    }

    static final int TIE_HANDS = 0, TIE_FEET = 1, UNTIE = 2, UNLOCK = 3, CUT = 4;
    /** How the hands are bound, as flags: in front of the body, the feet too, with handcuffs. Sent to the client in the
     * act of the TIED posture, with FIGHTS while someone still fights the one who ties them. */
    static final int FRONT = 1, FEET = 2, FIGHTS = 4, CUFFS = 8, HOOD = 16;
    /** No post. */
    static final long NO_POST = Long.MIN_VALUE;

    /**
     * Hands tied: how far they have worked loose, who leads by the rope, the rope or cuffs on the wrists, how they are
     * bound (FRONT, FEET, CUFFS) and the fence post they are tied to, or NO_POST.
     */
    record Bound(float loose, String leader, ItemStack rope, int how, long post) {
        Bound(float loose, String leader, ItemStack rope) {
            this(loose, leader, rope, 0, NO_POST);
        }

        Bound with(float loose, String leader) {
            return new Bound(loose, leader, rope, how, post);
        }

        boolean cuffed() {
            return (how & CUFFS) != 0;
        }

        static final Codec<Bound> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.FLOAT.fieldOf("loose").forGetter(Bound::loose),
                Codec.STRING.fieldOf("leader").forGetter(Bound::leader), ItemStack.OPTIONAL_CODEC.fieldOf("rope").forGetter(Bound::rope),
                Codec.INT.optionalFieldOf("how", 0).forGetter(Bound::how), Codec.LONG.optionalFieldOf("post", NO_POST).forGetter(Bound::post)).apply(i, Bound::new));
    }

    static final AttachmentType<Bound> BOUND = AttachmentType.<Bound>builder(() -> new Bound(0, "", ItemStack.EMPTY)).serialize(Save.stored("bound", Bound.CODEC)).build();
    /** Who tied them up, and since when in game time (Prisoners). */
    static final AttachmentType<String> CAPTOR = AttachmentType.<String>builder(() -> "").serialize(Codec.STRING).build();
    static final AttachmentType<Long> CAPTIVE = AttachmentType.<Long>builder(() -> 0L).serialize(Codec.LONG).build();
    /** When someone gave up, in game time. */
    static final AttachmentType<Long> GIVEN = AttachmentType.<Long>builder(() -> 0L).serialize(Save.stored("given_up", Codec.LONG)).build();

    private static final Map<LivingEntity, Hold> HOLDS = new HashMap<>();
    private static final Map<LivingEntity, Wrestle> WRESTLES = new HashMap<>();
    private static final Map<LivingEntity, Finish> FINISHES = new HashMap<>();
    private static final Map<ServerPlayer, Tie> TIERS = new HashMap<>();
    /** Whoever is tied or has given up, so that nobody else is looked at. */
    private static final Set<LivingEntity> ACTIVE = new HashSet<>();
    /** Postures that end by themselves. */
    private static final Map<LivingEntity, Long> ENDS = new HashMap<>();

    static void clear() {
        HOLDS.clear();
        WRESTLES.clear();
        FINISHES.clear();
        TIERS.clear();
        ACTIVE.clear();
        ENDS.clear();
        roll = -1;
    }

    /** Whether this body is held, holds, is tied or otherwise not free to strike and use; both sides know. */
    static boolean occupied(LivingEntity body) {
        return Posture.move(body) >= Posture.CLINCH;
    }

    static boolean person(LivingEntity e) {
        return e instanceof Player || e instanceof AbstractVillager || e instanceof AbstractIllager || e instanceof AbstractPiglin;
    }

    private static boolean grabbable(LivingEntity e) {
        return (person(e) || e instanceof AbstractSkeleton || e instanceof Zombie) && e.isAlive() && !e.isSpectator() && !e.isPassenger() && Anatomy.of(e) != null
                && !(e instanceof Player p && p.getAbilities().invulnerable) && !Vitals.down(e);
    }

    /** What both sides know of whether someone's hands are free to take hold. */
    static boolean hands(LivingEntity who) {
        return who.getMainHandItem().isEmpty() && who.getOffhandItem().isEmpty() && who.isAlive() && !who.isSpectator() && !Vitals.down(who) && !Vitals.out(who)
                && Carry.by(who) == null && !Vitals.armLost(who, net.minecraft.world.entity.HumanoidArm.LEFT) && !Vitals.armLost(who, net.minecraft.world.entity.HumanoidArm.RIGHT)
                && Vitals.limp(who, "left") <= 0.5f && Vitals.limp(who, "right") <= 0.5f;
    }

    /** Holds, finishers and rope keep to the server's PvP setting and to teams, as blows do. */
    private static boolean allowed(LivingEntity who, LivingEntity target) {
        return !(who instanceof Player a && target instanceof Player b) || a.canHarmPlayer(b);
    }

    /** Whom a press would take hold of, or null; both sides. */
    static LivingEntity reach(LivingEntity who) {
        if (!Fighting.enabled() || !hands(who) || occupied(who)) return null;
        var at = Fighting.aimed(who, REACH, new double[1]);
        return at != null && grabbable(at) && allowed(who, at) && (Posture.move(at) == 0 || Posture.move(at) == Posture.AIM) ? at : null;
    }

    private static Hold holding(LivingEntity held) {
        for (var h : HOLDS.values()) if (h.held == held) return h;
        return null;
    }

    private static float chance(LivingEntity who) {
        return roll >= 0 ? roll : who.getRandom().nextFloat();
    }

    // --- The wire ------------------------------------------------------------

    static final int GRAB = 0, STRIKE = 1, SQUEEZE = 2, THROW = 3, DOWN = 4, STRUGGLE = 5, TEAR = 6, FRISK = 7;

    record Act(int what, int arg) implements CustomPacketPayload {
        static final Type<Act> TYPE = new Type<>(Injuries.id("grapple"));
        static final StreamCodec<ByteBuf, Act> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Act::what, ByteBufCodecs.VAR_INT, Act::arg, Act::new);

        @Override
        public Type<Act> type() {
            return TYPE;
        }
    }

    static void act(ServerPlayer player, Act act) {
        var wrestle = WRESTLES.get(player);
        if (wrestle != null) {
            if (act.what == STRIKE || act.what == SQUEEZE && act.arg == 1) punch(wrestle, player);
            // Whoever is on top gets up when they like; the one below has to fight for it.
            else if ((act.what == STRUGGLE || act.what == DOWN) && player == wrestle.top) end(wrestle);
            else if (act.what == STRUGGLE || act.what == DOWN) wriggle(wrestle, player);
            return;
        }
        var hold = HOLDS.get(player);
        var in = holding(player);
        // Anything else done with the hands stops pulling.
        if (hold != null && act.what != TEAR && hold.keeps >= 0) {
            hold.keeps = -1;
            unstretch(hold.held);
            endPull(hold);
        }
        switch (act.what) {
            case FRISK -> {
                if (player.level().getEntity(act.arg) instanceof LivingEntity target) Prisoners.frisk(player, target);
            }
            case GRAB -> {
                if (hold != null) release(hold);
                else if (reach(player) instanceof LivingEntity target && !Fighting.busy(player) && !Actions.busy(player)) grab(player, target);
            }
            case STRIKE -> {
                if (hold != null && hold.move == Posture.CLINCH) strike(hold, act.arg == Fighting.OVER ? Posture.BUTTED : Posture.KNEED);
            }
            case SQUEEZE -> {
                if (hold != null && hold.move == Posture.LOCK) squeeze(hold, act.arg == 1);
            }
            case THROW -> {
                if (hold != null && !hold.dragging) hurl(hold);
            }
            case DOWN -> {
                if (hold != null && !hold.dragging) takeDown(hold);
            }
            case STRUGGLE -> {
                if (in != null && !Vitals.down(player) && !Vitals.out(player)) struggle(in, act.arg);
            }
            case TEAR -> {
                if (hold != null && !hold.dragging) {
                    if (act.arg >= 0) hold.keeps = act.arg;
                    tear(hold, player, act.arg);
                }
            }
            default -> { }
        }
    }

    // --- Holding -------------------------------------------------------------

    /** From behind, or while they reel, round the neck; face to face, by the collar. */
    static void grab(LivingEntity who, LivingEntity target) {
        if (holding(target) != null || HOLDS.containsKey(target) || holding(who) != null || HOLDS.containsKey(who)) return;
        var to = who.position().subtract(target.position()).multiply(1, 0, 1).normalize();
        boolean behind = Vec3.directionFromRotation(0, target.getYHeadRot()).dot(to) < -0.3;
        var blow = Fighting.of(target);
        boolean reels = blow != null && blow.numbers[Fighting.MOVE] == Fighting.RECOIL;
        var hold = new Hold(who, target, behind || reels ? Posture.LOCK : Posture.CLINCH);
        // A mob takes a moment before it starts to fight; a player's key answers at once.
        if (target instanceof Mob) hold.tries = who.level().getGameTime() + MOB_TRIES;
        HOLDS.put(who, hold);
        Fighting.drop(who);
        Fighting.drop(target);
        if (target instanceof ServerPlayer p) p.stopUsingItem();
        long now = who.level().getGameTime();
        Posture.set(who, new Posture(hold.move, target.getId(), now, 0, 0, 0, 0));
        Posture.set(target, new Posture(hold.move == Posture.LOCK ? Posture.LOCKED : Posture.CLINCHED, who.getId(), now, 0, 0, 0, 0));
        slow(who, -0.55f, false);
        slow(target, -1, true);
        place(hold);
        sound(target, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.8f);
    }

    private static void release(Hold hold) {
        HOLDS.remove(hold.holder);
        unstretch(hold.held);
        Posture.clear(hold.holder, Posture.CLINCH, Posture.LOCK);
        Posture.clear(hold.held, Posture.CLINCHED, Posture.LOCKED);
        quick(hold.holder);
        if (!ACTIVE.contains(hold.held)) quick(hold.held);
    }

    private static void slow(LivingEntity body, float by, boolean grounds) {
        modify(body, Attributes.MOVEMENT_SPEED, by);
        modify(body, Attributes.JUMP_STRENGTH, grounds ? -1 : 0);
    }

    private static void quick(LivingEntity body) {
        modify(body, Attributes.MOVEMENT_SPEED, 0);
        modify(body, Attributes.JUMP_STRENGTH, 0);
    }

    private static void modify(LivingEntity body, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, float by) {
        var attribute = body.getAttribute(what);
        if (attribute == null) return;
        if (by == 0) attribute.removeModifier(Injuries.id("grapple"));
        else attribute.addOrUpdateTransientModifier(new AttributeModifier(Injuries.id("grapple"), by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Where whoever is held by {@code holder} stands; the client uses the same. */
    static Vec3 spot(LivingEntity holder, int move, float yaw) {
        double s = Fighting.scale(holder) / 16, r = yaw * Mth.DEG_TO_RAD;
        double right = move == Posture.LOCK ? LOCK_SIDE * s : 0, ahead = (move == Posture.LOCK ? LOCK_AHEAD : CLINCH_AHEAD) * s;
        return holder.position().add(-Math.cos(r) * right - Math.sin(r) * ahead, 0, -Math.sin(r) * right + Math.cos(r) * ahead);
    }

    private static void place(Hold hold) {
        var held = hold.held;
        float yaw = hold.holder.getYRot(), turned = hold.move == Posture.LOCK ? yaw : yaw + 180;
        var at = spot(hold.holder, hold.move, yaw);
        float near = Math.min(1, (held.level().getGameTime() - hold.since) / (float) CLOSES);
        at = hold.from.lerp(at, near);
        turned = Mth.rotLerp(near, hold.turned, turned);
        // Never into a wall: there they stay where they are.
        if (!held.level().noCollision(held, held.getBoundingBox().move(at.subtract(held.position())).deflate(0.05))) at = held.position();
        if (held instanceof ServerPlayer p) {
            // Their own game moves them there; this only catches one that has drifted off.
            if (p.position().distanceToSqr(at) > 0.16) p.connection.teleport(at.x, at.y, at.z, 0, 0, Set.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT));
        } else {
            held.setPos(at);
            // Held up again each tick, it would otherwise add up a fall that never was.
            held.resetFallDistance();
            held.setYRot(turned);
            held.yHeadRot = held.yBodyRot = turned;
            if (held instanceof Mob mob) mob.getNavigation().stop();
        }
        if (hold.holder instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.yBodyRot = mob.getYRot();
        }
    }

    private static void both(Hold hold, int what) {
        for (var body : new LivingEntity[] {hold.holder, hold.held}) {
            var p = Posture.of(body);
            if (p != null) Posture.set(body, p.acting(what));
        }
    }

    /** A knee or the forehead into who is held by the collar. */
    private static void strike(Hold hold, int what) {
        long now = hold.holder.level().getGameTime();
        if (now < hold.next) return;
        hold.next = now + TRY_EVERY;
        hold.act = what;
        hold.hits = now + CONTACT;
        both(hold, what);
        Fighting.breath(hold.holder, 0.02f);
    }

    private static void squeeze(Hold hold, boolean on) {
        if (hold.squeeze == on) return;
        hold.squeeze = on;
        if (hold.dragging && !on) {
            HOLDS.remove(hold.holder);
            return;
        }
        var p = Posture.of(hold.holder);
        if (p != null) Posture.set(hold.holder, p.with(on ? 1 : 0, p.height()));
        if (on) sound(hold.held, SoundEvents.PLAYER_HURT_DROWN, 0.5f);
    }

    /** For films and tests: what {@code holder} does with a neck lock it has. */
    static void squeeze(LivingEntity holder, boolean on) {
        var hold = HOLDS.get(holder);
        if (hold != null && hold.move == Posture.LOCK) squeeze(hold, on);
    }

    /** The air someone is left with while an arm is across their throat, for the physiology; 0 when none is. */
    static float air(LivingEntity body) {
        if (HOLDS.isEmpty() || Bodies.of(body) != Bodies.Kind.FLESH) return 0;
        var hold = holding(body);
        return hold != null && hold.squeeze && hold.move == Posture.LOCK ? 0.85f : 0;
    }

    /** The held one's try to get loose. */
    private static void struggle(Hold hold, int direction) {
        long now = hold.held.level().getGameTime();
        if (now < hold.tries) return;
        hold.tries = now + TRY_EVERY;
        int what = hold.move == Posture.CLINCH ? Posture.BUTTED
                : direction == Fighting.OVER ? Posture.STAMPED : direction == Fighting.THRUST ? Posture.BUTTED_BACK : Posture.ELBOWED;
        hold.act = -what;
        hold.hits = now + CONTACT;
        both(hold, what);
        Fighting.breath(hold.held, 0.03f);
    }

    private static void contact(Hold hold) {
        boolean own = hold.act > 0;
        int what = Math.abs(hold.act);
        LivingEntity from = own ? hold.holder : hold.held, to = own ? hold.held : hold.holder;
        String region = what == Posture.KNEED || what == Posture.ELBOWED ? "belly" : what == Posture.STAMPED ? "right_toes" : "head";
        blow(from, to, region, what == Posture.KNEED ? 3 : what == Posture.STAMPED ? 2 : 2.5f);
        if (what == Posture.BUTTED && own) blow(from, from, "head", 0.5f);
        sound(to, SoundEvents.PLAYER_ATTACK_STRONG, 0.9f);
        if (own || !HOLDS.containsKey(hold.holder)) return;
        double mine = Fighting.strength(hold.held), theirs = Fighting.strength(hold.holder);
        double escapes = Mth.clamp(0.7 * mine / (mine + theirs) - 0.05, 0.05, 0.6) * (hold.squeeze ? 0.8 : 1);
        if (chance(hold.held) >= escapes) return;
        release(hold);
        Fighting.stagger(hold.holder, false);
        sound(hold.held, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.3f);
    }

    /** A blunt blow of a body against a body, through the usual wounds. */
    static void blow(LivingEntity from, LivingEntity to, String region, float amount) {
        var way = to.position().subtract(from.position());
        way = way.lengthSqr() < 1e-4 ? from.getLookAngle() : way.normalize();
        Fighting.landing = new Fighting.Landing(from, to, region, Injuries.Kind.BLUNT, to.getBoundingBox().getCenter().subtract(way.scale(0.6)), way, 1, 0);
        to.invulnerableTime = 0;
        // Those who have hold of each other are not knocked apart; one's own head on the other's knocks nobody anywhere.
        var moving = to.getDeltaMovement();
        try {
            to.hurt(from instanceof Player p ? from.damageSources().playerAttack(p) : from.damageSources().mobAttack(from), amount);
        } finally {
            Fighting.landing = null;
            to.setDeltaMovement(moving);
        }
    }

    // --- Tearing a part off -------------------------------------------------

    /** Ticks between two pulls, and how far a pull reaches for the part aimed at. */
    private static final int PULLS = 14;
    private static final double TEAR_REACH = 3;
    private static final String TEAR_PAIN = "vital.pain";
    /** How far a part being torn is drawn out of its place, 0 to 1, for the model (Limbs): skin and muscle give first. */
    static final String STRETCH = ".stretch";
    /** As hold.rs: pull after pull for as long as the act lasts, and letting go. */
    static final int TORE = 9, TORE_END = 10;
    private static final java.nio.ByteBuffer TEARING = Engine.buffer(14);

    /**
     * One pull at the part of the one held that the holder looks at, or at {@code region} (an index of their anatomy,
     * from the tests): the joint gives, then muscle and skin, and at last it comes off in the hands with its bones. How
     * far each pull gets is Rust's (tear.rs); a head that comes off kills.
     */
    static void tear(Hold hold, LivingEntity who, int region) {
        var held = hold.held;
        var anatomy = Anatomy.of(held);
        long now = who.level().getGameTime();
        if (anatomy == null || now - hold.pulled < PULLS || !Engine.Part.HITS.ready()) return;
        String name = region >= 0 && region < anatomy.regions().size() ? anatomy.regions().get(region) : aimedPart(who, held);
        if (name == null) return;
        int r = anatomy.regions().indexOf(name);
        int comes = anatomy.comes(r);
        var state = Injuries.of(held);
        if (comes == 0 || comes == 4 || state.containsKey(name + ".lost")) {
            hold.keeps = -1;
            endPull(hold);
            if (who instanceof ServerPlayer p) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("realhumancraft.tear.cannot"), true);
            return;
        }
        hold.pulled = now;
        if (!name.equals(hold.tearing)) {
            hold.tearing = name;
            hold.torn = 0;
        }
        // A head is held on by the neck: that is what has to give.
        String holds = comes == 5 && anatomy.regions().contains("neck") ? "neck" : name;
        var gait = Gait.of(who);
        float strength = (gait == null ? 1 : gait.strength()) * (1 - 0.6f * Vitals.get(who, "vital.weak"));
        var might = who.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST);
        if (might != null) strength += 0.3f * (might.getAmplifier() + 1);
        boolean fights = !Vitals.out(held) && !Vitals.down(held) && held.isAlive();
        var f = TEARING.asFloatBuffer();
        f.put(comes).put(anatomy.layer(r, 0)).put(anatomy.layer(r, 1)).put(anatomy.layer(r, 2))
                .put(state.getOrDefault(holds + ".cut", 0f)).put(state.getOrDefault(holds + ".bone", 0f)).put(state.getOrDefault(holds + ".dislocated", 0f)).put(hold.torn)
                .put(strength).put(hands(who) ? 2 : 1).put(fights ? 1 - Vitals.get(held, "vital.weak") : 0).put(1).put(state.getOrDefault(holds + ".rot", 0f)).put(chance(who));
        int written = NativeEngine.bodyTear(TEARING);
        if (written != 6) {
            Engine.Part.HITS.failed(written);
            return;
        }
        var o = TEARING.asFloatBuffer();
        hold.torn = o.get(0);
        boolean off = o.get(1) > 0, kills = o.get(5) > 0;
        boolean left = name.startsWith("left");
        // How both bodies go is hold.rs: the hands locked on the part, pull after pull, and the one held fighting it.
        pulling(hold, name, off ? 0.99f : hold.torn);
        if (off) {
            Vitals.react(who, "tear_rip");
            endPull(hold);
        } else if (!fights) Vitals.react(held, left ? "hit_left_arm" : "hit_right_arm", Mth.randomBetween(held.getRandom(), 1.1f, 1.4f));
        var joint = joint(held, name);
        var out = joint.subtract(held.position().add(0, joint.y - held.getY(), 0)).normalize();
        sound(held, off ? SoundEvents.SLIME_BLOCK_BREAK : SoundEvents.ARMOR_EQUIP_LEATHER.value(), off ? 1 : 0.6f + 0.5f * hold.torn);
        if (!off) {
            // Blood starts at the joint as the skin splits, more with each pull.
            if (hold.torn > 0.3f) Splash.send(held, joint, out.scale(0.4).add(0, 0.1, 0), 0.6f + 2.5f * hold.torn, Splash.RED);
            var after = Injuries.copy(state);
            after.put(name + STRETCH, Math.min(1, hold.torn));
            after.put(holds + ".dislocated", Math.min(1, o.get(2)));
            if (o.get(3) > 0) after.merge(holds + ".bleed", o.get(3), (a, b) -> Math.min(1, a + b));
            after.merge(TEAR_PAIN, o.get(4), (a, b) -> Math.min(1, a + b));
            held.setData(Injuries.STATE, after);
            Vitals.watch(held);
            Net.now(held);
            return;
        }
        // It gives all at once: a spurt from what is left, all over the one who pulled.
        for (int i = 0; i < 5; i++) {
            var way = out.scale(0.5 + 0.2 * i).add(who.getRandom().nextGaussian() * 0.25, 0.25 + 0.1 * i, who.getRandom().nextGaussian() * 0.25);
            Splash.send(held, joint, way, 2 + 1.5f * i, Splash.RED);
        }
        unstretch(held);
        // The neck goes with the head; a limb comes off at its top, where the joint gave.
        String at = holds;
        var came = new java.util.ArrayList<LivingEntity>();
        Pieces.held = came;
        try {
            Injuries.hit(held, new Injuries.Blow(Injuries.Kind.SEVER, (comes >= 3 ? 0.5f : 0.02f) * held.getMaxHealth() / 20, at, null, null, null, false, 1f), false);
        } finally {
            Pieces.held = null;
        }
        hold.tearing = null;
        hold.torn = 0;
        hold.keeps = -1;
        for (var piece : came) if (!(who instanceof ServerPlayer p && Pieces.take(p, piece))) Pieces.drop(piece);
        if (kills && held.isAlive()) Health.end(held, who instanceof Player p ? who.damageSources().playerAttack(p) : who.damageSources().mobAttack(who));
        if (!held.isAlive() || Vitals.down(held)) release(hold);
    }

    /** Where a part meets the body: the shoulder, the hip or the neck, near enough for blood. */
    private static Vec3 joint(LivingEntity held, String region) {
        float h = held.getBbHeight();
        double up = region.contains("arm") || region.contains("front") ? 0.72 : region.equals("head") || region.equals("neck") ? 0.82 : 0.45;
        double side = region.startsWith("left") ? 1 : region.startsWith("right") ? -1 : 0;
        var across = Vec3.directionFromRotation(0, held.yBodyRot - 90).scale(side * held.getBbWidth() * 0.55);
        return held.position().add(across).add(0, h * up, 0);
    }

    /** The part (1 left arm, 2 right arm, 3 left leg, 4 right leg, 5 head) and how far it is torn, as hold.rs reads them. */
    private static float code(String region, float torn) {
        int part = region.equals("head") || region.equals("neck") ? 5 : (region.contains("thigh") || region.contains("shin") || region.contains("leg") ? 3 : 1) + (region.startsWith("right") ? 1 : 0);
        return part + Math.min(0.99f, Math.max(0, torn));
    }

    /** Both take up the pull, the first time; after that only how far it has torn changes, and the pulls run on. */
    private static void pulling(Hold hold, String region, float torn) {
        for (var body : new LivingEntity[] {hold.holder, hold.held}) {
            var p = Posture.of(body);
            if (p == null) continue;
            float dist = code(region, torn);
            Posture.set(body, p.act() == TORE ? new Posture(p.move(), p.partner(), p.since(), p.act(), p.acts(), p.charge(), dist, p.height())
                    : new Posture(p.move(), p.partner(), p.since(), TORE, p.acts() + 1, p.charge(), dist, p.height()));
        }
    }

    /** The hands let go of the part. */
    private static void endPull(Hold hold) {
        for (var body : new LivingEntity[] {hold.holder, hold.held}) {
            var p = Posture.of(body);
            if (p != null && p.act() == TORE) Posture.set(body, p.acting(TORE_END));
        }
    }

    /** Whatever was drawn out of its place goes back, the pulling over. */
    private static void unstretch(LivingEntity held) {
        var state = Injuries.of(held);
        if (state.keySet().stream().noneMatch(k -> k.endsWith(STRETCH))) return;
        var after = Injuries.copy(state);
        after.keySet().removeIf(k -> k.endsWith(STRETCH));
        held.setData(Injuries.STATE, after);
        Net.now(held);
    }

    /** The part of the one held that is in front of the eyes, if any. */
    private static String aimedPart(LivingEntity who, LivingEntity held) {
        var eye = who.getEyePosition();
        var met = Throws.meet(who.level(), eye, eye.add(who.getLookAngle().scale(TEAR_REACH)), held, who, false);
        return met != null && met.who() == held ? met.region() : null;
    }

    static float torn(LivingEntity holder) {
        var hold = HOLDS.get(holder);
        return hold == null ? 0 : hold.torn;
    }

    /** Over the hip and away: the one time a body leaves the ground by someone's hands. */
    private static void hurl(Hold hold) {
        var who = hold.holder;
        var held = hold.held;
        release(hold);
        var way = Vec3.directionFromRotation(0, who.getYRot()).scale(0.3).add(0, 0.32, 0);
        Posture.set(who, new Posture(Posture.HURL, -1, who.level().getGameTime(), 0, 1, 0, 0));
        ENDS.put(who, who.level().getGameTime() + 15);
        Tumbles.fall(held, DeathPayload.Manner.LIMP, way, Orders.Act.GUARD, "");
        Fighting.breath(who, 0.06f);
        sound(held, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8f);
    }

    private static void takeDown(Hold hold) {
        var who = hold.holder;
        var held = hold.held;
        release(hold);
        // Over backwards, with their head away from whoever puts them there.
        var wrestle = new Wrestle(who, held, who.level().getGameTime(), new Vec3(held.getX(), who.getY(), held.getZ()), who.getYRot());
        WRESTLES.put(who, wrestle);
        WRESTLES.put(held, wrestle);
        arrange(wrestle);
        sound(held, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.6f);
    }

    /** Puts one on their back and the other astride, and turns each to their part. */
    private static void arrange(Wrestle w) {
        long now = w.top.level().getGameTime();
        for (var body : new LivingEntity[] {w.top, w.bottom}) {
            boolean below = body == w.bottom;
            float yaw = Mth.wrapDegrees(below ? w.yaw + 180 : w.yaw);
            Posture.set(body, new Posture(below ? Posture.PINNED : Posture.ASTRIDE, w.other(body).getId(), now, 0, 0, yaw, 0));
            slow(body, -1, true);
            var at = below ? w.at : w.at.add(Vec3.directionFromRotation(0, w.yaw).scale(ASTRIDE_AHEAD * Fighting.scale(w.top) / 16));
            body.setDeltaMovement(Vec3.ZERO);
            if (body instanceof ServerPlayer p) {
                // Up at the face above, or down at the face below.
                if (p.connection != null) p.connection.teleport(at.x, at.y, at.z, yaw, below ? -44 : 62);
            } else {
                body.setPos(at);
                body.setYRot(yaw);
                body.yHeadRot = body.yBodyRot = yaw;
                if (body instanceof Mob mob) mob.getNavigation().stop();
            }
        }
    }

    private static void both(Wrestle w, LivingEntity who, int mine, int theirs) {
        var own = Posture.of(who);
        var other = Posture.of(w.other(who));
        if (own != null) Posture.set(who, own.acting(mine));
        if (other != null) Posture.set(w.other(who), other.acting(theirs));
    }

    private static void punch(Wrestle w, LivingEntity who) {
        long now = who.level().getGameTime();
        if (now < w.next) return;
        w.next = now + TRY_EVERY;
        w.puncher = who;
        w.hits = now + CONTACT - 1;
        both(w, who, Posture.PUNCHED, Posture.STRUCK);
        Fighting.breath(who, 0.03f);
    }

    private static void wriggle(Wrestle w, LivingEntity who) {
        long now = who.level().getGameTime();
        if (now < w.next) return;
        w.next = now + TRY_EVERY;
        Fighting.breath(who, 0.03f);
        both(w, who, Posture.BUCKED, Posture.BUCKED);
        double mine = Fighting.strength(who), theirs = Fighting.strength(w.other(who));
        if (who == w.bottom && chance(who) < Mth.clamp(0.7 * mine / (mine + theirs), 0.05, 0.6)) roll(w);
    }

    /** Over they go: whoever was below is on top. */
    private static void roll(Wrestle w) {
        var was = w.top;
        w.top = w.bottom;
        w.bottom = was;
        w.puncher = null;
        arrange(w);
        sound(was, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.9f);
    }

    /** For films: the two roll over now. */
    static void roll(LivingEntity body) {
        var w = WRESTLES.get(body);
        if (w != null) roll(w);
    }

    private static void end(Wrestle w) {
        WRESTLES.remove(w.top);
        WRESTLES.remove(w.bottom);
        for (var body : new LivingEntity[] {w.top, w.bottom}) {
            Posture.clear(body, Posture.ASTRIDE, Posture.PINNED);
            quick(body);
            if (ACTIVE.contains(body)) settle(body);
        }
    }

    // --- Finishers -----------------------------------------------------------

    /** Kneeling, down or very weak, and neither a child nor one who has given up or is tied. */
    static boolean helpless(LivingEntity e) {
        return e.isAlive() && !e.isBaby() && !e.hasData(GIVEN) && !e.hasData(BOUND) && !e.isSpectator() && !(e instanceof Player p && p.getAbilities().invulnerable)
                && (grabbable(e) || person(e)) && Anatomy.of(e) != null && (Vitals.down(e) || Vitals.out(e) || Fallen.of(e) != null || Health.condition(e) < 0.3f);
    }

    /** The one a finisher would be made on, or null. */
    private static LivingEntity helplessNear(LivingEntity who) {
        var at = Fighting.aimed(who, 2.5, new double[1]);
        if (at != null && helpless(at) && allowed(who, at)) return at;
        // One lying at your feet is below the crosshair more often than under it.
        var ahead = who.position().add(Vec3.directionFromRotation(0, who.getYRot()).scale(0.9));
        LivingEntity near = null;
        for (var e : who.level().getEntitiesOfClass(LivingEntity.class, who.getBoundingBox().inflate(2), e -> e != who && Fallen.of(e) != null && helpless(e) && allowed(who, e))) {
            if (e.position().distanceToSqr(ahead) < 1.3 * 1.3 && (near == null || e.position().distanceToSqr(ahead) < near.position().distanceToSqr(ahead))) near = e;
        }
        return near;
    }

    /** Starts the finisher this weapon has, if there is someone to make it on. True when the press is used up. */
    static boolean finish(ServerPlayer who, Fighting.Arm arm) {
        if (arm == Fighting.Arm.HANDS || arm == Fighting.Arm.BOW || FINISHES.containsKey(who) || occupied(who)) return false;
        var victim = helplessNear(who);
        if (victim == null) return false;
        var anatomy = Anatomy.of(victim);
        var lies = Fallen.of(victim);
        boolean blade = arm == Fighting.Arm.SWORD || arm == Fighting.Arm.KNIFE || arm == Fighting.Arm.SPEAR;
        int move = lies != null ? blade ? Posture.FINISH_DOWN : Posture.FINISH_SMASH
                : arm == Fighting.Arm.SPEAR ? Posture.FINISH_DOWN : blade ? Posture.FINISH_SLASH : Posture.FINISH_SMASH;
        String region = move == Posture.FINISH_DOWN ? "chest" : move == Posture.FINISH_SLASH ? "neck" : "head";
        if (!anatomy.regions().contains(region)) region = "head";
        // Whoever still has strength knocks it aside.
        if (!Vitals.down(victim) && !Vitals.out(victim) && chance(victim) < 0.7f * Health.condition(victim)) {
            Fighting.stagger(who, false);
            sound(victim, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1);
            return true;
        }
        Vec3 mark = lies != null ? lies.at(anatomy.regions().indexOf(region)) : part(victim, anatomy, region);
        var to = mark.subtract(who.position()).multiply(1, 0, 1);
        var way = to.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, who.getYRot()) : to.normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        double s = Fighting.scale(who) / 16, far = lies != null ? Mth.clamp(to.length() / s, 9, 12) : move == Posture.FINISH_DOWN ? 13 : 16;
        // A step up to them, or back, and square to them.
        var stand = new Vec3(mark.x, who.getY(), mark.z).subtract(way.scale(far * s));
        if (!who.level().noCollision(who, who.getBoundingBox().move(stand.subtract(who.position())).deflate(0.05))) stand = who.position();
        who.connection.teleport(stand.x, stand.y, stand.z, yaw, lies != null ? 42 : 10);
        who.setYRot(yaw);
        who.yHeadRot = who.yBodyRot = yaw;
        long now = who.level().getGameTime();
        var kind = move == Posture.FINISH_SMASH ? Fighting.kind(who.getMainHandItem(), arm, Fighting.OVER, 0.5)
                : move == Posture.FINISH_DOWN ? Fighting.kind(who.getMainHandItem(), arm, Fighting.THRUST, 0.8) : Injuries.Kind.CUT;
        if (arm == Fighting.Arm.AXE && move == Posture.FINISH_SMASH) kind = Injuries.Kind.CUT;
        FINISHES.put(who, new Finish(victim, move, now, region, kind, who.getMainHandItem()));
        Fighting.drop(who);
        Posture.set(who, new Posture(move, victim.getId(), now, 0, 0, (float) (stand.distanceTo(new Vec3(mark.x, stand.y, mark.z)) / s), (float) ((mark.y - stand.y) / s)));
        slow(who, -1, true);
        return true;
    }

    private static Vec3 part(LivingEntity body, Anatomy anatomy, String region) {
        var size = body.getDimensions(body.getPose());
        float y = region.equals("head") ? 0.9f : region.equals("neck") ? 0.76f : 0.62f;
        return body.position().add(0, size.height() * y, 0);
    }

    private static int contactAt(int move) {
        return move == Posture.FINISH_SLASH ? 21 : 20;
    }

    private static void finishing(LivingEntity who, Finish f, long now) {
        var victim = f.victim;
        boolean broken = !who.isAlive() || who.isRemoved() || who.level() != victim.level() || Vitals.down(who) || Vitals.out(who) || victim.isRemoved() || victim.distanceTo(who) > 3
                || who.getMainHandItem() != f.with || Posture.move(who) != f.move || victim.hasData(GIVEN);
        if (!broken && now - f.since == contactAt(f.move) && victim.isAlive()) {
            var way = victim.position().subtract(who.position()).multiply(1, 0, 1).normalize();
            var damage = who.getAttributeValue(Attributes.ATTACK_DAMAGE);
            var down = f.move == Posture.FINISH_DOWN ? new Vec3(0, -1, 0) : f.move == Posture.FINISH_SMASH ? way.add(0, -1, 0).normalize() : new Vec3(-way.z, 0, way.x);
            var at = Fallen.of(victim) != null ? Fallen.of(victim).at(Anatomy.of(victim).regions().indexOf(f.region)) : part(victim, Anatomy.of(victim), f.region);
            Fighting.landing = new Fighting.Landing(who, victim, f.region, f.kind, at.subtract(down.scale(0.6)), down, 3, 1);
            Fighting.struck = null;
            victim.invulnerableTime = 0;
            try {
                victim.hurt(who instanceof Player p ? who.damageSources().playerAttack(p) : who.damageSources().mobAttack(who), (float) damage * 3);
            } finally {
                Fighting.landing = null;
            }
            sound(victim, SoundEvents.PLAYER_ATTACK_CRIT, 0.7f);
        }
        if (broken || now - f.since >= 36) {
            FINISHES.remove(who);
            Posture.clear(who, f.move);
            quick(who);
        }
    }

    // --- Giving up -----------------------------------------------------------

    private static boolean yields(LivingEntity e) {
        return (e instanceof AbstractVillager || e instanceof AbstractIllager || e instanceof AbstractPiglin) && e.isAlive() && !e.isBaby()
                && !e.hasData(GIVEN) && !e.hasData(BOUND) && !Vitals.down(e) && !Vitals.out(e) && Fighting.enabled() && Anatomy.of(e) != null;
    }

    /**
     * Beaten, with whoever did it close by: the weapon drops, the knees bend, the hands go up. How much it takes goes by
     * the same courage that decides in melee.rs who flees, and sooner for one who fights and has lost the weapon.
     */
    static void beaten(LivingEntity victim, Entity by) {
        if (!(by instanceof LivingEntity foe) || !person(foe) || foe.distanceToSqr(victim) > 36 || !yields(victim)) return;
        var mob = (Mob) victim;
        float courage = Clever.courage(mob);
        float least = 0.2f + 0.35f * (1 - courage) + (!(mob instanceof AbstractVillager) && mob.getMainHandItem().isEmpty() ? 0.15f : 0);
        if (Health.condition(victim) >= least) return;
        giveUp(mob);
    }

    static void giveUp(Mob mob) {
        Fighting.drop(mob);
        Fighting.disarm(mob);
        var hold = holding(mob);
        if (hold != null) release(hold);
        mob.setData(GIVEN, mob.level().getGameTime());
        settle(mob);
        sound(mob, mob instanceof AbstractVillager ? SoundEvents.VILLAGER_NO : SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.7f);
    }

    /** Puts the pose and the slowness of one who gave up or is tied, after it happens and after a load. */
    static void settle(LivingEntity body) {
        boolean tied = body.hasData(BOUND), given = body.hasData(GIVEN);
        if (!tied && !given) return;
        ACTIVE.add(body);
        slow(body, tied && !given && (body.getData(BOUND).how() & FEET) == 0 ? -0.6f : -1, true);
        Posture.set(body, new Posture(tied ? Posture.TIED : Posture.KNEEL, -1, body.level().getGameTime(), tied ? body.getData(BOUND).how() : 0, tied && given ? 1 : 0, 0, 0));
        if (tied) {
            // Whatever the hands were at ends here.
            body.stopUsingItem();
            if (body instanceof ServerPlayer p) p.closeContainer();
        }
        if (body instanceof Mob mob) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
    }

    static void freed(LivingEntity body) {
        Prisoners.freed(body);
        ACTIVE.remove(body);
        body.removeData(BOUND);
        body.removeData(GIVEN);
        Posture.clear(body, Posture.TIED, Posture.KNEEL);
        quick(body);
    }

    /** A held, tied or yielded one hurts nobody by Minecraft's own ways. */
    static boolean harmless(Entity attacker) {
        return attacker instanceof LivingEntity body && occupied(body);
    }

    // --- Rope ----------------------------------------------------------------

    private static boolean tieable(ServerPlayer who, LivingEntity target) {
        if (!person(target) || !target.isAlive() || target.isBaby() || target.hasData(BOUND) || target instanceof Player && !ServerConfig.TIE_PLAYERS.get() || !allowed(who, target)) return false;
        var hold = holding(target);
        return target.hasData(GIVEN) || Vitals.out(target) || Vitals.down(target) || hold != null && hold.holder == who;
    }

    /** A blade that cuts a rope: a knife, sword or axe, or shears. */
    static boolean cuts(ItemStack stack) {
        var arm = Fighting.Arm.of(stack);
        return stack.getItem() instanceof net.minecraft.world.item.ShearsItem || arm == Fighting.Arm.KNIFE || arm == Fighting.Arm.SWORD || arm == Fighting.Arm.AXE;
    }

    /** Right click on someone, both sides: whether it is rope work, and then on the server it begins. */
    static boolean use(Player player, Entity entity, InteractionHand hand) {
        if (!(entity instanceof LivingEntity target) || !Fighting.enabled() || Vitals.down(player) || Vitals.out(player)) return false;
        var stack = player.getItemInHand(hand);
        // The client only knows the posture: tied, and how, unless the tying still goes on.
        var posture = Posture.of(target);
        boolean tied = player.level().isClientSide ? posture != null && posture.move() == Posture.TIED && (posture.act() & FIGHTS) == 0 : target.hasData(BOUND);
        int boundHow = !tied ? 0 : player.level().isClientSide ? posture.act() : target.getData(BOUND).how();
        var bound = tied && !player.level().isClientSide ? target.getData(BOUND) : new Bound(0, "", ItemStack.EMPTY, boundHow, NO_POST);
        boolean cuffs = stack.is(Things.HANDCUFFS);
        boolean ties = !tied && (stack.is(TIES) || cuffs) && person(target) && !target.isBaby()
                && (Posture.move(target) == Posture.KNEEL || Posture.move(target) >= Posture.CLINCHED && Posture.move(target) <= Posture.LOCKED || Vitals.out(target) || Vitals.down(target));
        // Once the hands are bound, a second rope goes round the feet.
        boolean feet = tied && stack.is(TIES) && (bound.how() & FEET) == 0;
        boolean unlocks = tied && bound.cuffed() && stack.is(Things.HANDCUFF_KEY);
        boolean cutting = tied && !bound.cuffed() && player.isShiftKeyDown() && cuts(stack);
        boolean handles = tied && hand == InteractionHand.MAIN_HAND && stack.isEmpty();
        boolean hoods = tied && stack.is(Things.SACK) && (bound.how() & HOOD) == 0;
        if (!ties && !feet && !unlocks && !cutting && !handles && !hoods) return false;
        if (!(player instanceof ServerPlayer who) || TIERS.containsKey(who) || occupied(who) && !HOLDS.containsKey(who)) return true;
        if (ties) {
            if (!tieable(who, target)) return true;
            var hold = holding(target);
            if (hold != null) release(hold);
            // Whoever is being tied keeps still for it, or fights it.
            slow(target, -1, true);
            int how = (who.isShiftKeyDown() ? FRONT : 0) | (cuffs ? CUFFS : 0);
            boolean fights = !target.hasData(GIVEN) && !Vitals.out(target) && !Vitals.down(target);
            // One who fights it has the arms wrenched back as it goes on; one who gave up keeps kneeling.
            if (fights) Posture.set(target, new Posture(Posture.TIED, who.getId(), who.level().getGameTime(), how | FIGHTS, 0, 0, 0));
            work(who, target, TIE_HANDS, hand, how);
        } else if (hoods) Prisoners.hood(who, target, stack);
        else if (feet) work(who, target, TIE_FEET, hand, bound.how());
        else if (unlocks) work(who, target, UNLOCK, hand, bound.how());
        else if (cutting) work(who, target, CUT, hand, bound.how());
        else if (who.isShiftKeyDown() && (bound.how() & HOOD) != 0) Prisoners.unhood(who, target);
        else if (who.isShiftKeyDown()) {
            if (bound.cuffed()) who.displayClientMessage(Component.translatable("realhumancraft.rope.locked", target.getDisplayName()), true);
            else work(who, target, UNTIE, hand, bound.how());
        } else {
            boolean led = bound.leader().equals(who.getStringUUID()), hobbled = (bound.how() & FEET) != 0;
            // Taken off the post to be led; the feet have to be free for that.
            if (!hobbled || led) target.setData(BOUND, new Bound(bound.loose(), led ? "" : who.getStringUUID(), bound.rope(), bound.how(), led ? bound.post() : NO_POST));
            if (led && target instanceof Mob mob) mob.getNavigation().stop();
            String says = !led && (bound.how() & FEET) != 0 ? "realhumancraft.rope.feet_tied" : led ? "realhumancraft.rope.stopped" : "realhumancraft.rope.leading";
            who.displayClientMessage(Component.translatable(says, target.getDisplayName()), true);
        }
        return true;
    }

    /** Right click on a fence while leading someone who is tied: ties them to it. True if it did. */
    static boolean post(Player player, BlockPos pos) {
        if (!(player.level().getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.FenceBlock)) return false;
        boolean any = false;
        for (var body : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(8), b -> b.hasData(BOUND) && b.getData(BOUND).leader().equals(player.getStringUUID()))) {
            if (player.level().isClientSide) return true;
            var bound = body.getData(BOUND);
            body.setData(BOUND, new Bound(bound.loose(), "", bound.rope(), bound.how(), pos.asLong()));
            sound(body, SoundEvents.LEASH_KNOT_PLACE, 1);
            any = true;
        }
        return any;
    }

    private static void work(ServerPlayer who, LivingEntity target, int does, InteractionHand hand, int how) {
        long now = who.level().getGameTime();
        TIERS.put(who, new Tie(target, now, does, hand.ordinal(), how));
        var stand = who.position();
        boolean lies = Vitals.down(target) || Vitals.out(target);
        if (!lies) {
            // Round behind them, where the wrists are.
            var behind = target.position().subtract(Vec3.directionFromRotation(0, target.yBodyRot).scale(0.85));
            behind = new Vec3(behind.x, who.getY(), behind.z);
            if (who.level().noCollision(who, who.getBoundingBox().move(behind.subtract(stand)).deflate(0.05))) stand = behind;
        }
        var to = target.position().subtract(stand);
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        boolean low = lies || Posture.move(target) == Posture.KNEEL || target.hasData(GIVEN) || does == TIE_FEET;
        // The hands go to the wrists, or to the ankles for the feet.
        Posture.set(who, new Posture(Posture.TYING, target.getId(), now, 0, 0, (float) (Math.hypot(to.x, to.z) / (Fighting.scale(who) / 16) - 3.5), does == TIE_FEET ? 4 : low ? 6 : 12.5f));
        slow(who, -1, true);
        who.connection.teleport(stand.x, stand.y, stand.z, yaw, 45);
        who.yHeadRot = who.yBodyRot = yaw;
        sound(target, SoundEvents.LEASH_KNOT_PLACE, 0.8f);
    }

    /** Ticks the work takes. */
    private static int takes(Tie tie) {
        return switch (tie.does) {
            case TIE_HANDS -> (tie.how & CUFFS) != 0 ? CUFFS_IN : TIES_IN;
            case TIE_FEET -> TIES_IN;
            case UNLOCK -> UNLOCKS_IN;
            case CUT -> CUTS_IN;
            default -> UNTIES_IN;
        };
    }

    /** What the hand must hold while the work goes on. */
    private static boolean holds(ItemStack stack, Tie tie) {
        return switch (tie.does) {
            case TIE_HANDS -> (tie.how & CUFFS) != 0 ? stack.is(Things.HANDCUFFS) : stack.is(TIES);
            case TIE_FEET -> stack.is(TIES);
            case UNLOCK -> stack.is(Things.HANDCUFF_KEY);
            case CUT -> cuts(stack);
            default -> stack.isEmpty();
        };
    }

    /**
     * One who is not beaten, asleep or given up fights the rope as it goes on: how often they tear free depends on how
     * strong both are and how hurt; cuffs snap shut quicker and give less time.
     */
    private static boolean tearsFree(ServerPlayer who, LivingEntity target, Tie tie, long now) {
        if (tie.does != TIE_HANDS || target.hasData(GIVEN) || Vitals.out(target) || Vitals.down(target) || (now - tie.since) % FIGHT_EVERY != FIGHT_EVERY - 1) return false;
        double mine = Fighting.strength(target) * Health.condition(target), theirs = Fighting.strength(who) * Health.condition(who);
        double odds = Mth.clamp(0.35 * mine / (mine + theirs + 1e-3) - ((tie.how & CUFFS) != 0 ? 0.05 : 0), 0.02, 0.4);
        return chance(target) < odds;
    }

    private static void tying(ServerPlayer who, Tie tie, long now) {
        var target = tie.target;
        var stack = who.getItemInHand(InteractionHand.values()[tie.hand]);
        boolean gone = tie.unties() || tie.does == TIE_FEET ? !target.hasData(BOUND) : target.hasData(BOUND);
        boolean broken = !who.isAlive() || who.isRemoved() || Vitals.down(who) || Vitals.out(who) || !target.isAlive() || target.isRemoved() || who.level() != target.level() || target.distanceTo(who) > 2.6
                || gone || !holds(stack, tie);
        boolean free = !broken && tearsFree(who, target, tie, now);
        boolean done = !broken && !free && now - tie.since >= takes(tie);
        if (!broken && !free && !done) {
            if ((now - tie.since) % 12 == 6) sound(target, tie.does == CUT ? SoundEvents.SHEEP_SHEAR : (tie.how & CUFFS) != 0 ? SoundEvents.CHAIN_HIT : SoundEvents.LEASH_KNOT_PLACE, 1.2f);
            return;
        }
        TIERS.remove(who);
        Posture.clear(who, Posture.TYING);
        quick(who);
        if (tie.does == TIE_HANDS && !target.hasData(BOUND)) Posture.clear(target, Posture.TIED);
        if (!target.hasData(BOUND) && !target.hasData(GIVEN)) quick(target);
        if (free) {
            // Torn out of their hands, and a shove to get away.
            var away = target.position().subtract(who.position()).multiply(1, 0, 1).normalize().scale(0.5);
            target.push(away.x, 0.2, away.z);
            target.hurtMarked = true;
            sound(target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1);
            who.displayClientMessage(Component.translatable("realhumancraft.rope.tore_free", target.getDisplayName()), true);
            return;
        }
        if (!done) return;
        var bound = target.hasData(BOUND) ? target.getData(BOUND) : null;
        switch (tie.does) {
            case UNTIE, UNLOCK -> {
                freed(target);
                Wedged.give(who, bound.rope());
                sound(target, tie.does == UNLOCK ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.LEASH_KNOT_BREAK, 1);
            }
            case CUT -> {
                // The rope is in pieces: nothing comes back.
                freed(target);
                sound(target, SoundEvents.SHEEP_SHEAR, 1);
                stack.hurtAndBreak(1, who, InteractionHand.values()[tie.hand] == InteractionHand.MAIN_HAND ? net.minecraft.world.entity.EquipmentSlot.MAINHAND : net.minecraft.world.entity.EquipmentSlot.OFFHAND);
            }
            case TIE_FEET -> {
                if (!who.getAbilities().instabuild) stack.shrink(1);
                target.setData(BOUND, new Bound(bound.loose(), bound.leader(), bound.rope(), bound.how() | FEET, bound.post()));
                settle(target);
                sound(target, SoundEvents.LEASH_KNOT_PLACE, 0.6f);
            }
            default -> {
                // The rope or the cuffs move from the hand onto the wrists; in creative the hand keeps them.
                var rope = who.getAbilities().instabuild ? ItemStack.EMPTY : stack.split(1);
                target.setData(BOUND, new Bound(0, "", rope, tie.how & (FRONT | CUFFS), NO_POST));
                Prisoners.taken(who, target);
                Fighting.drop(target);
                Fighting.disarm(target);
                settle(target);
                sound(target, (tie.how & CUFFS) != 0 ? SoundEvents.CHAIN_PLACE : SoundEvents.LEASH_KNOT_PLACE, 0.6f);
            }
        }
    }

    /** The rope falls where a tied one dies or is removed for good. */
    static void gone(LivingEntity body) {
        if (!body.hasData(BOUND)) return;
        var rope = body.getData(BOUND).rope();
        if (!rope.isEmpty()) Wedged.fall(body, rope, 0.3);
        freed(body);
    }

    private static void bound(LivingEntity body, long now) {
        if (body.hasData(BOUND)) {
            var bound = body.getData(BOUND);
            var leader = bound.leader().isEmpty() ? null : body.level().getPlayerByUUID(UUID.fromString(bound.leader()));
            // Whoever sees them sees the rope go to who holds it.
            var tied = Posture.of(body);
            int hand = leader == null ? -1 : leader.getId();
            if (tied != null && (tied.partner() != hand || tied.act() != bound.how())) Posture.set(body, new Posture(Posture.TIED, hand, tied.since(), bound.how(), tied.charge(), 0, 0));
            // Tied to a post: as far as the rope goes, and loose again if the post is gone.
            if (bound.post() != NO_POST) {
                var post = BlockPos.of(bound.post());
                if (!(body.level().getBlockState(post).getBlock() instanceof net.minecraft.world.level.block.FenceBlock)) {
                    body.setData(BOUND, new Bound(bound.loose(), "", bound.rope(), bound.how(), NO_POST));
                } else if (body.position().distanceTo(Vec3.atBottomCenterOf(post)) > POST_SLACK) {
                    var back = Vec3.atBottomCenterOf(post).subtract(body.position()).multiply(1, 0, 1).normalize().scale(0.15);
                    body.setDeltaMovement(back.x, body.getDeltaMovement().y, back.z);
                    body.hurtMarked = true;
                }
            }
            // With the feet tied nobody walks: they have to be carried.
            if ((bound.how() & FEET) != 0 && leader != null) {
                body.setData(BOUND, bound.with(bound.loose(), ""));
                leader = null;
            }
            if (leader != null && leader.distanceTo(body) > 2.2 && !Vitals.down(body)) {
                if (leader.distanceTo(body) > 8) {
                    // Torn out of the hand.
                    body.setData(BOUND, bound.with(bound.loose(), ""));
                } else if (body instanceof Mob mob) {
                    // A body on its knees gets up to be led.
                    if (body.hasData(GIVEN)) {
                        body.removeData(GIVEN);
                        settle(body);
                    }
                    if (now % 5 == 0) mob.getNavigation().moveTo(leader, 1);
                } else {
                    var pull = leader.position().subtract(body.position()).multiply(1, 0, 1).normalize().scale(0.12);
                    body.setDeltaMovement(pull.x, body.getDeltaMovement().y, pull.z);
                    body.hurtMarked = true;
                }
            } else if (body instanceof Mob mob && leader == null) mob.getNavigation().stop();
            // Cuffs never give.
            if (now % 20 == 0) Prisoners.held(body, bound, now);
            if (!body.hasData(BOUND)) return;
            if (now % 20 == 0 && !Vitals.out(body) && !bound.cuffed()) {
                float loose = bound.loose() + 20 * LOOSENS * (0.3f + Health.condition(body)) * (body instanceof Mob mob && leader == null || body instanceof Player ? 1 : 0.4f) * Prisoners.watched(body, bound);
                if (loose >= 1) {
                    var rope = bound.rope();
                    freed(body);
                    if (!rope.isEmpty()) Wedged.fall(body, rope, 0.5);
                    sound(body, SoundEvents.LEASH_KNOT_BREAK, 1);
                } else body.setData(BOUND, body.getData(BOUND).with(loose, body.getData(BOUND).leader()));
            }
            return;
        }
        if (!(body instanceof Mob mob)) return;
        mob.getNavigation().stop();
        mob.setTarget(null);
        if (now % 10 != 0) return;
        // Nobody who fights cleverly goes on at one who has given up.
        for (var other : body.level().getEntitiesOfClass(Mob.class, body.getBoundingBox().inflate(12), m -> m.getTarget() == body)) other.setTarget(null);
        if (now - body.getData(GIVEN) > WAITS && body.level().getNearestPlayer(body, 8) == null) freed(body);
    }

    // --- Time ----------------------------------------------------------------

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (!ENDS.isEmpty()) ENDS.entrySet().removeIf(e -> {
            if (now < e.getValue()) return false;
            Posture.clear(e.getKey(), Posture.HURL);
            return true;
        });
        if (!HOLDS.isEmpty()) for (var hold : List.copyOf(HOLDS.values())) held(hold, hold.holder.level().getGameTime());
        if (!WRESTLES.isEmpty()) for (var wrestle : Set.copyOf(WRESTLES.values())) wrestling(wrestle, wrestle.top.level().getGameTime());
        if (!FINISHES.isEmpty()) for (var entry : List.copyOf(FINISHES.entrySet())) finishing(entry.getKey(), entry.getValue(), entry.getKey().level().getGameTime());
        if (!TIERS.isEmpty()) for (var entry : List.copyOf(TIERS.entrySet())) tying(entry.getKey(), entry.getValue(), entry.getKey().level().getGameTime());
        if (!ACTIVE.isEmpty()) {
            ACTIVE.removeIf(b -> b.isRemoved() || !b.isAlive() || !b.hasData(BOUND) && !b.hasData(GIVEN));
            for (var body : List.copyOf(ACTIVE)) bound(body, body.level().getGameTime());
        }
    }

    private static void held(Hold hold, long now) {
        LivingEntity who = hold.holder, held = hold.held;
        boolean gone = !who.isAlive() || who.isRemoved() || !held.isAlive() || held.isRemoved() || who.level() != held.level() || Vitals.down(who) || Vitals.out(who)
                || !who.getMainHandItem().isEmpty() || who.distanceTo(held) > 2.5 || !Fighting.enabled();
        if (hold.dragging) {
            var carried = Carry.of(held);
            if (gone || carried == null || carried.carrier() != who || !hold.squeeze) HOLDS.remove(who);
            return;
        }
        if (gone) {
            release(hold);
            return;
        }
        if (Vitals.down(held) || Vitals.out(held)) {
            release(hold);
            // Held on to as they go limp: the arm stays where it is and takes the weight.
            if (hold.squeeze && who instanceof ServerPlayer p) {
                hold.dragging = true;
                HOLDS.put(who, hold);
                Carry.set(p, held, Carry.Mode.DRAG);
            }
            return;
        }
        place(hold);
        if (hold.keeps >= 0 && now - hold.pulled >= PULLS) {
            tear(hold, who, hold.keeps);
            if (HOLDS.get(who) != hold) return;
        }
        if (hold.hits != 0 && now >= hold.hits) {
            hold.hits = 0;
            contact(hold);
            if (HOLDS.get(who) != hold) return;
        }
        if (held instanceof Mob mob && now >= hold.tries) {
            hold.tries = now;
            struggle(hold, new int[] {Fighting.ANY, Fighting.OVER, Fighting.THRUST}[mob.getRandom().nextInt(3)]);
            hold.tries = now + MOB_TRIES + mob.getRandom().nextInt(MOB_TRIES);
        }
        // A zombie cannot be choked, and bites what is in front of its mouth.
        if (held instanceof Zombie z && now % BITES == 0) {
            Undead.biting = z;
            who.invulnerableTime = 0;
            who.hurt(who.damageSources().mobAttack(z), 2);
            Undead.biting = null;
        }
        // The one in the arm shows how much is left in them.
        if (now % 10 == 0) {
            var p = Posture.of(held);
            var holds = Posture.of(who);
            if (p != null && holds != null) Posture.set(held, p.with(holds.charge(), Mth.clamp(Vitals.get(held, "vital.oxygen") / 0.6f, 0, 1)));
        }
    }

    private static void wrestling(Wrestle w, long now) {
        boolean over = now - w.since > WRESTLE_TICKS || !Fighting.enabled();
        for (var body : new LivingEntity[] {w.top, w.bottom}) over |= !body.isAlive() || body.isRemoved() || Vitals.down(body) || Vitals.out(body) || Fallen.of(body) != null;
        if (over || w.top.level() != w.bottom.level() || w.top.distanceTo(w.bottom) > 2) {
            end(w);
            return;
        }
        // Neither walks out of it.
        for (var body : new LivingEntity[] {w.top, w.bottom}) {
            if (!(body instanceof Mob mob)) continue;
            mob.getNavigation().stop();
            var at = body == w.bottom ? w.at : w.at.add(Vec3.directionFromRotation(0, w.yaw).scale(ASTRIDE_AHEAD * Fighting.scale(w.top) / 16));
            mob.setPos(at.x, mob.getY(), at.z);
            mob.yBodyRot = mob.yHeadRot = body == w.bottom ? w.yaw + 180 : w.yaw;
        }
        if (w.puncher != null && now >= w.hits) {
            var other = w.other(w.puncher);
            blow(w.puncher, other, "head", 2);
            sound(other, SoundEvents.PLAYER_ATTACK_STRONG, 0.8f);
            w.puncher = null;
        }
        for (var body : new LivingEntity[] {w.top, w.bottom}) {
            if (body instanceof Mob && now >= w.next + body.getRandom().nextInt(20)) {
                if (body == w.bottom && body.getRandom().nextInt(3) != 0) wriggle(w, body);
                else punch(w, body);
                return;
            }
        }
    }

    private static void sound(LivingEntity at, SoundEvent sound, float pitch) {
        at.level().playSound(null, at.blockPosition(), sound, SoundSource.PLAYERS, 0.8f, pitch);
    }

    private Grapple() {}
}
