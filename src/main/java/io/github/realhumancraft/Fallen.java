package io.github.realhumancraft;

import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.server.level.ServerLevel;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.floats.FloatArrays;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Bodies that nothing holds up, as the server sees them: the dead, the unconscious, whoever was knocked over. A ragdoll
 * made of the regions of their anatomy decides where they end up and what they hit on the way. Clients show ragdolls of
 * their own that are drawn to the same place.
 */
final class Fallen {
    static final Map<LivingEntity, Fallen> ALL = new LinkedHashMap<>();
    private static final Int2ObjectOpenHashMap<Fallen> BY_ID = new Int2ObjectOpenHashMap<>();
    private static final FloatArrayList INPUT = new FloatArrayList();
    /** Of each tick, and the part of it in Rust. */
    static double micros, rust;

    /** Must match rig.rs. */
    private static final int PART = 44;
    /** Middle of a lying torso above the floor, and how far the entity may be off before it is moved. */
    private static final double THICK = 0.16, ASTRAY = 0.06, PLAYER_ASTRAY = 0.3;
    /** Blocks per second a part has to lose at once to be hurt, less for a head; and the damage for each more. */
    private static final float HARD = 6.8f, HARD_HEAD = 4.8f, HARM = 0.85f, THUD = 3.2f;
    /** Ticks before the same part can be hurt again. */
    private static final int SORE = 8;
    /** Ticks someone knocked over lies still before getting up, and after which they do anyway. */
    private static final int BREATHER = 14, LONGEST = 160;
    /** Ticks after which someone gets out from under a block alone. */
    private static final int WRIGGLES = 600;
    /** Blocks per tick someone staggers back, and the ticks before the fall in which they no longer do. */
    private static final double STEP_BACK = 0.055;
    private static final int STAGGER_ENDS = 10;
    /** Blocks per second a blow gives a body. */
    private static final double KICK = 18;
    /** How far behind the middle of a part a block holds it: half of the longest part, for a body that lies endwise. */
    private static final double WEDGED = 0.35;
    /** Speed down from which a falling body hurts whoever is below. */
    private static final double CRUSHES = 5;
    /** Ticks after which a corpse begins to stiffen, is stiff, softens again and is soft. */
    private static final int[] RIGOR = {1200, 4800, 24000, 30000};

    /** What is left of a bleeding after two seconds. */
    private static final float DRAINS = 0.88f;

    final LivingEntity body;
    DeathPayload how;
    private float[] like;
    private final Orders orders = new Orders();
    private final Map<String, Integer> sore = new HashMap<>();
    private Vec3 origin, last;
    private List<String> regions = List.of();
    private int[] bodyOf = {};
    private float[] places = {}, before = {};
    /** From a body at rest to how each region stood or lay when it became a ragdoll: a quaternion and a place. */
    private float[] stood = {};
    private AABB reach;
    int id = -1;
    private int wait, age, acting, calm;
    boolean asleep;
    /** A block that fell on it and holds it down, and the ticks it has been there. */
    private Entity weight;
    private BlockPos pinned;
    private int pinnedFor;

    private Fallen(LivingEntity body) {
        this.body = body;
    }

    /**
     * Everyone with an anatomy: slimes and magma cubes bounce and sag, the rods of a blaze come apart, a wither falls
     * heavily, and whoever rides or is ridden is thrown off first.
     */
    static boolean suits(LivingEntity body) {
        return (body instanceof Player || body instanceof Mob) && Anatomy.of(body) != null;
    }

    /** Whose cut-off parts lie there as parts of a body: not jelly, flame or a wither. */
    static boolean breaksUp(LivingEntity body) {
        return suits(body) && stands(body);
    }

    /** Jelly and flame do not fall over while they live: they only lie there dead. */
    private static boolean stands(LivingEntity body) {
        var made = Bodies.of(body);
        return made != Bodies.Kind.SLIME && made != Bodies.Kind.FLAME && !(body instanceof WitherBoss);
    }

    /**
     * A slime that splits lies for this many ticks, bouncing and sagging, before the small ones come out of it;
     * Minecraft splits it only when the body goes.
     */
    private static final int SPLITS = 50;

    /** Someone goes down now; everyone who sees it hears how. */
    static void start(LivingEntity body, DeathPayload how) {
        start(body, how, null);
    }

    /** A corpse that was saved with the world lies there as it did, and goes on getting older. */
    static void back(LivingEntity body, DeathPayload how) {
        start(body, how);
        if (!(ALL.get(body) instanceof Fallen f)) return;
        f.last = body.position();
        f.age = (int) Pieces.age(body, body.level());
    }

    /** @param like how the body it came off lay there, as {@link #poses} gives it, or null if it stood */
    static void start(LivingEntity body, DeathPayload how, float[] like) {
        Net.now(body);
        Net.tell(body, how);
        if (!body.isAddedToLevel() || !suits(body) || !body.isAlive() && !Pieces.is(body) && ServerConfig.CORPSE_MINUTES.get() == 0) return;
        // Nobody lies on a saddle, and nothing that lies carries a rider.
        if (body.isPassenger()) body.stopRiding();
        body.ejectPassengers();
        // A wither that lies dead has no bar over the world.
        if (body instanceof WitherBoss wither && !wither.isAlive()) ((io.github.realhumancraft.mixin.WitherAccessor) wither).rhc$bar().setVisible(false);
        var f = ALL.computeIfAbsent(body, Fallen::new);
        boolean first = f.how == null;
        f.how = how;
        f.like = like;
        f.acting = 0;
        f.age = 0;
        if (first) f.wait = body.onGround() ? how.manner().ticks : 0;
        makeRoom(body.level());
    }

    /** Knocks someone over who is awake. */
    static boolean tumble(LivingEntity body, DeathPayload how) {
        if (Vitals.limp(body) || !body.isAlive() || !suits(body) || !stands(body) || body instanceof Player p && (p.getAbilities().invulnerable || p.isSpectator()) || body.isSleeping()) return false;
        mark(body, Vitals.TUMBLE, 1);
        if (body instanceof ServerPlayer p) p.stopUsingItem();
        start(body, how);
        return true;
    }

    /** A fist or foot hits a body that lies there: it goes the way of the blow, the more the faster they come. */
    static boolean struck(LivingEntity attacker, LivingEntity target) {
        if (!(ALL.get(target) instanceof Fallen f) || f.id < 0) return false;
        Vec3 way = attacker.getLookAngle();
        // From behind the part that is hit, so that it goes the way of the blow.
        Vec3 at = f.nearest(attacker.getEyePosition(), way).subtract(way.multiply(1, 0, 1).normalize().scale(0.2));
        Vec3 speed = way.multiply(1, 0, 1).normalize().scale(KICK).add(Orders.speed(attacker).scale(0.8)).add(0, 3, 0);
        f.strike(at, speed);
        Net.tell(target, new Struck(target.getId(), at, speed));
        if (attacker instanceof ServerPlayer p && p.getMainHandItem().isEmpty()) Vitals.react(p, "kick");
        else if (attacker instanceof ServerPlayer p && !target.isAlive()) chop(p, target);
        target.level().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, attacker.getSoundSource(), 0.6f, 0.7f);
        return true;
    }

    /** The dead feel nothing, but weapons still do to them what they do. */
    private static void chop(ServerPlayer attacker, LivingEntity target) {
        var source = attacker.damageSources().playerAttack(attacker);
        float damage = (float) attacker.getAttributeValue(Attributes.ATTACK_DAMAGE) * attacker.getAttackStrengthScale(0.5f);
        attacker.resetAttackStrengthTicker();
        Injuries.hit(target, new Injuries.Blow(Injuries.kind(source), damage, null, attacker.getEyePosition(), attacker.getLookAngle()));
    }

    /** Clients let their ragdoll feel the same blow. */
    record Struck(int entity, Vec3 at, Vec3 speed) implements CustomPacketPayload {
        static final Type<Struck> TYPE = new Type<>(Injuries.id("struck"));
        static final StreamCodec<ByteBuf, Struck> CODEC = Net.Traffic.REACTIONS.counted(StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Struck::entity, DeathPayload.VEC, Struck::at, DeathPayload.VEC, Struck::speed, Struck::new));

        @Override
        public Type<Struck> type() {
            return TYPE;
        }
    }

    static void mark(LivingEntity body, String key, float value) {
        var state = Injuries.copy(Injuries.of(body));
        if (value > 0) state.put(key, value);
        else state.remove(key);
        body.setData(Injuries.STATE, state);
        body.refreshDimensions();
        Vitals.watch(body);
    }

    static Fallen of(LivingEntity body) {
        return ALL.get(body);
    }

    /** Minecraft may not clear this body away yet. */
    static boolean keeps(LivingEntity body) {
        return !body.isAlive() && ALL.containsKey(body);
    }

    /** From now on a block holds it down, until someone digs it away. */
    void pin(Entity block) {
        weight = block;
        pinnedFor = 0;
    }

    /** Which way someone would face who lay on their back as this body lies. */
    float lyingYaw() {
        int head = bodyOf("head"), chest = bodyOf("chest");
        if (id < 0 || head < 0 || chest < 0) return body.yBodyRot;
        return (float) Math.toDegrees(Math.atan2(places[head * 7] - places[chest * 7], places[chest * 7 + 2] - places[head * 7 + 2]));
    }

    /** What the body does from now on while it lies there, as a new order for the ragdoll. */
    void act(Orders.Act act, float strength, float seconds) {
        if (how == null) return;
        how = how.acting(how.manner(), act, how.wound(), strength, seconds);
        acting = 0;
    }

    /** How the body lies: 0 on its back, 1 on its belly, 2 on a side; on its back while there is no ragdoll yet. */
    int lies() {
        int chest = bodyOf("chest");
        if (id < 0 || chest < 0 || places.length < chest * 7 + 7) return 0;
        // The front of the chest, turned as the ragdoll has it.
        var front = new org.joml.Vector3f(0, 0, 1).rotate(quat(places, chest * 7));
        return front.y > 0.5f ? 0 : front.y < -0.5f ? 1 : 2;
    }

    /** Laid down on its back at a place: the ragdoll is made again there, the way the body is turned. */
    void lieAt(Vec3 at) {
        drop();
        how = DeathPayload.quiet(body, DeathPayload.Manner.LIMP).pushed(Vec3.ZERO, DeathPayload.NONE, at, Vec3.ZERO, 0);
        like = null;
        last = at;
        wait = 0;
    }

    /** Under a block, or where a body does not fit upright. */
    private boolean stuck() {
        if (weight != null && !weight.isRemoved()) return true;
        if (weight != null) pinned = weight.blockPosition();
        weight = null;
        if (pinned != null && (++pinnedFor > WRIGGLES || body.level().getBlockState(pinned).getCollisionShape(body.level(), pinned).isEmpty())) pinned = null;
        // The weight on the chest leaves little room for air.
        if (pinned != null && pinnedFor % 4 == 0) mark(body, "vital.oxygen", Math.max(Vitals.get(body, "vital.oxygen"), Math.min(0.7f, Vitals.get(body, "vital.oxygen") + 0.04f)));
        return pinned != null;
    }

    /** The oldest corpses go first, never a player's. */
    private static void makeRoom(Level level) {
        for (boolean pieces : new boolean[] {false, true}) {
            var dead = ALL.values().stream().filter(f -> f.body.level() == level && !f.body.isAlive() && !(f.body instanceof Player) && Pieces.is(f.body) == pieces).toList();
            dead.stream().limit(Math.max(0, dead.size() - (pieces ? ServerConfig.PIECES : ServerConfig.CORPSES).get())).forEach(Fallen::leave);
        }
    }

    /** Takes all corpses out of a world except those of players. Returns how many. */
    static int sweep(Level level) {
        var dead = ALL.values().stream().filter(f -> f.body.level() == level && !f.body.isAlive() && !(f.body instanceof Player)).toList();
        for (var f : dead) {
            f.leave();
            f.body.discard();
        }
        return dead.size();
    }

    /** Moving bodies from which all are worked out as coarsely as those this many blocks off; see STEPS in native/ragdoll/src/world.rs. */
    private static final int CROWD = 16, CROWD_AS_FAR = 24;

    static void tick(MinecraftServer server) {
        for (var p : server.getPlayerList().getPlayers()) if (p.isAlive() && Vitals.limp(p) && !ALL.containsKey(p) && !p.isSpectator()) start(p, Dying.faint(p));
        // Other creatures only lose consciousness from an anaesthetic.
        for (var mob : List.copyOf(Vitals.wounded())) if (mob.isAlive() && Vitals.limp(mob) && Vitals.get(mob, "vital.anaesthesia") > 0 && !ALL.containsKey(mob) && suits(mob) && stands(mob)) start(mob, Dying.faint(mob));
        for (var f : List.copyOf(ALL.values())) if (f.over()) {
            if (!f.body.isRemoved() && !f.body.isAlive()) Rot.bones(f.body);
            f.leave();
        }
        // Resting: everyone lies as they lay.
        if (ALL.isEmpty() || !Engine.Part.RAGDOLLS.ready()) return;
        Carry.tick();
        long start = System.nanoTime();
        var input = INPUT;
        input.clear();
        // The CPU alone, with the most steps: this is what counts.
        input.addAll(FloatArrayList.of(3, 0, 0, -1, 0));
        int room = RagdollWorld.HEAD;
        Map<Level, Vec3> common = new HashMap<>();
        Map<Level, List<LivingEntity>> walking = new HashMap<>();
        boolean crowded = ALL.values().stream().filter(f -> !f.asleep).limit(CROWD + 1).count() > CROWD;
        for (var f : ALL.values()) {
            f.age++;
            if (f.id < 0 && f.wait-- <= 0) f.fall();
            if (f.id < 0) {
                f.stepBack();
                continue;
            }
            f.describe(input, common.computeIfAbsent(f.body.level(), l -> f.origin.add(1e5 * common.size(), 0, 0)), walking.computeIfAbsent(f.body.level(), l -> ((ServerLevel) l)
                    .getEntities(EntityTypeTest.forClass(LivingEntity.class), Orders::walks).stream().map(LivingEntity.class::cast).toList()), crowded);
            room += RagdollWorld.REPORT + f.places.length;
        }
        float[] result = BY_ID.isEmpty() ? null : RagdollWorld.SERVER.tick(input, room);
        if (result != null) rust += (result[0] - rust) * 0.1;
        for (int i = 0, at = RagdollWorld.HEAD; result != null && i < result[2]; i++) {
            var f = BY_ID.get((int) result[at]);
            if (f != null) f.follow(result, at);
            at += RagdollWorld.REPORT + 7 * (int) result[at + 10];
        }
        micros += ((System.nanoTime() - start) / 1000.0 - micros) * 0.1;
    }

    /** Whoever was shot in the chest takes a few steps back. The own game of a player would not know of them. */
    private void stepBack() {
        if (how.manner() != DeathPayload.Manner.STAGGER || body instanceof Player || wait < STAGGER_ENDS) return;
        double yaw = Math.toRadians(body.yBodyRot);
        body.move(MoverType.SELF, new Vec3(Math.sin(yaw) * STEP_BACK, -0.08, -Math.cos(yaw) * STEP_BACK));
    }

    private boolean over() {
        if (body.isRemoved()) return true;
        if (body.isAlive()) return !Vitals.limp(body);
        if (body instanceof net.minecraft.world.entity.monster.Slime slime && slime.getSize() > 1 && age > SPLITS) return true;
        return !(body instanceof Player) && age > (Pieces.is(body) ? ServerConfig.PIECE_MINUTES : ServerConfig.CORPSE_MINUTES).get() * 1200;
    }

    /** From now on Minecraft does with it what it likes. */
    private void leave() {
        drop();
        ALL.remove(body);
        Carry.release(body);
    }

    private void drop() {
        if (id < 0) return;
        BY_ID.remove(id);
        RagdollWorld.SERVER.remove(id);
        id = -1;
    }

    /** Rust has dropped its bodies after an error: each is made again where it lay, when Rust is asked again. */
    static void lost() {
        for (var f : ALL.values()) {
            var anatomy = Anatomy.of(f.body);
            if (f.id < 0 || anatomy == null) continue;
            f.like = f.poses(anatomy);
            f.drop();
            f.wait = 0;
        }
    }

    static void clear() {
        if (!BY_ID.isEmpty()) RagdollWorld.SERVER.remove(-1);
        ALL.clear();
        BY_ID.clear();
        Carry.clear(false);
        Tumbles.clear();
        Slips.clear();
        Feast.clear();
    }

    /** Someone who comes back into the world as a corpse already lies there. */
    private boolean lay() {
        return body.getPose() == Pose.SLEEPING || Vitals.get(body, Vitals.REST) > 0 || last != null;
    }

    /** Makes the ragdoll out of the boxes of the anatomy, as the body stands or lies now. */
    private void fall() {
        var anatomy = Anatomy.of(body);
        origin = body.position();
        double width = body.getDimensions(Pose.STANDING).width(), height = body.getDimensions(Pose.STANDING).height(), yaw = Math.toRadians(body.yBodyRot);
        // Axes of a model: to the left, down and to the back.
        Vec3 left = new Vec3(Math.cos(yaw), 0, Math.sin(yaw)), back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw)), down = new Vec3(0, -1, 0), feet = Vec3.ZERO;
        if (lay()) {
            feet = back.scale(-height / 2).add(0, THICK, 0);
            down = back.scale(-1);
            back = new Vec3(0, -1, 0);
        }
        regions = anatomy.regions().stream().filter(r -> Vitals.get(body, r + ".lost") == 0).toList();
        if (regions.isEmpty()) return;
        Vec3 speed = how.velocity();
        // Whoever stood until now goes on over the side or forward.
        double side = body.getRandom().nextBoolean() ? 1.5 : -1.5;
        Vec3 topple = lay() ? Vec3.ZERO : how.manner() == DeathPayload.Manner.TRIP ? back.scale(-2.6) : how.manner().ticks > 0 ? left.scale(side).add(back.scale(-0.8)) : Vec3.ZERO;
        var all = new Quaternionf().setFromNormalized(new Matrix3f(left.toVector3f(), down.scale(-1).toVector3f(), back.scale(-1).toVector3f()));
        var in = new FloatArrayList();
        in.addAll(FloatArrayList.of(regions.size(), (float) width, (float) height, 0));
        add(in, speed);
        in.add(how.kind());
        add(in, how.origin().subtract(origin));
        add(in, how.direction());
        in.add(how.damage());
        in.add(regions.indexOf(regions.contains("chest") ? "chest" : regions.contains("body") ? "body" : regions.getFirst()));
        add(in, topple);
        for (String region : regions) {
            int i = anatomy.regions().indexOf(region), inner = (int) anatomy.inner()[i];
            float[] box = anatomy.box(i);
            double[] pivot = inner < 0 ? new double[] {(box[0] + box[3]) / 2, box[4], (box[2] + box[5]) / 2} : joint(region, box, anatomy.box(inner));
            // What is missing at one end of it.
            float at = Vitals.get(body, region + ".at");
            if (at > 0) box[4] -= at * (box[4] - box[1]);
            var turn = like == null ? all : quat(like, i * 7 - 3);
            var foot = like == null ? feet.toVector3f() : new Vector3f(like[i * 7 + 4], like[i * 7 + 5], like[i * 7 + 6]);
            stood = FloatArrays.grow(stood, (i + 1) * 7);
            System.arraycopy(new float[] {turn.x, turn.y, turn.z, turn.w, foot.x, foot.y, foot.z}, 0, stood, i * 7, 7);
            var axes = new Vector3f[] {turn.transform(new Vector3f(1, 0, 0)), turn.transform(new Vector3f(0, -1, 0)), turn.transform(new Vector3f(0, 0, -1))};
            for (var axis : axes) add(in, new Vec3(axis));
            add(in, new Vec3(turn.transform(new Vector3f((float) (pivot[0] * width), (float) (pivot[1] * height), (float) (pivot[2] * width))).add(foot)));
            for (var axis : new Vec3[] {left, down, back}) add(in, axis);
            in.addAll(FloatArrayList.of((float) ((box[0] - pivot[0]) * width), (float) ((pivot[1] - box[4]) * height), (float) ((pivot[2] - box[5]) * width),
                    (float) ((box[3] - pivot[0]) * width), (float) ((pivot[1] - box[1]) * height), (float) ((pivot[2] - box[2]) * width), -1,
                    inner >= 0 && anatomy.parts().get(inner).equals(anatomy.parts().get(i)) ? regions.indexOf(anatomy.regions().get(inner)) : -1, 0, 1 | Orders.role(region)));
            in.addAll(FloatArrayList.wrap(new float[PART - 31]));
        }
        float[] out = RagdollWorld.SERVER.add(in, 1 + regions.size() + 48 * 7);
        if (out == null) return;
        id = (int) out[0];
        bodyOf = new int[regions.size()];
        for (int i = 0; i < bodyOf.length; i++) bodyOf[i] = (int) out[2 + i];
        places = Arrays.copyOfRange(out, 2 + regions.size(), 2 + regions.size() + 7 * (int) out[1]);
        before = places.clone();
        reach = body.getBoundingBox().inflate(1.5);
        BY_ID.put(id, this);
        if (body instanceof Mob mob && !body.isAlive()) mob.setPersistenceRequired();
    }

    /** Where two boxes meet; arms hang from the top of theirs. */
    private static double[] joint(String region, float[] own, float[] other) {
        double[] at = new double[3];
        for (int i = 0; i < 3; i++) {
            double lo = Math.max(own[i], other[i]), hi = Math.min(own[i + 3], other[i + 3]);
            at[i] = i == 1 && region.contains("upper_arm") ? own[4] - 0.03 : Math.clamp((lo + hi) / 2, own[i], own[i + 3]);
        }
        return at;
    }

    private static void add(FloatArrayList in, Vec3 v) {
        in.addAll(FloatArrayList.of((float) v.x, (float) v.y, (float) v.z));
    }

    int bodyOf(String region) {
        int i = regions.indexOf(region);
        return i < 0 || i >= bodyOf.length ? -1 : bodyOf[i];
    }

    /** Still on the way down, and only for {@code ticks}. */
    boolean falling(int ticks) {
        return !asleep && age < ticks + how.manner().ticks;
    }

    /** For every region of the anatomy how the ragdoll carries it from a body at rest to around the entity: a quaternion and a place. Null while there is no ragdoll. */
    float[] poses(Anatomy anatomy) {
        if (id < 0) return null;
        var out = new FloatArrayList();
        Vec3 off = origin.subtract(body.position());
        for (int r = 0; r < anatomy.regions().size(); r++) {
            // Regions that are gone move with the first one.
            int own = bodyOf(anatomy.regions().get(r)), i = Math.max(0, own) * 7, from = (own < 0 ? anatomy.regions().indexOf(regions.getFirst()) : r) * 7;
            var turn = quat(places, i).mul(quat(before, i).conjugate());
            var at = new Vector3f(stood[from + 4], stood[from + 5], stood[from + 6]).sub(before[i], before[i + 1], before[i + 2]).rotate(turn).add(places[i], places[i + 1], places[i + 2]).add(off.toVector3f());
            turn.mul(quat(stood, from - 3));
            out.addAll(FloatArrayList.of(turn.x, turn.y, turn.z, turn.w, at.x, at.y, at.z));
        }
        return out.toFloatArray();
    }

    private static Quaternionf quat(float[] places, int at) {
        return new Quaternionf(places[at + 3], places[at + 4], places[at + 5], places[at + 6]);
    }

    /** Blocks stand right behind some part of it, so a push this way moves it nowhere. */
    boolean jammed(Vec3 way) {
        for (int i = 0; i < places.length / 7; i++) {
            // Looked at a little above the part, so that the floor it lies on does not count.
            if (!body.level().noCollision(AABB.ofSize(at(i).add(way.scale(WEDGED)).add(0, 0.1, 0), 0.1, 0.1, 0.1))) return true;
        }
        return false;
    }

    /** Where the middle of a part is in the world. */
    Vec3 at(int part) {
        return origin.add(places[part * 7], places[part * 7 + 1], places[part * 7 + 2]);
    }

    /** The middle of the part closest to where someone looks. */
    private Vec3 nearest(Vec3 eye, Vec3 way) {
        Vec3 best = at(0);
        double least = Double.MAX_VALUE;
        for (int i = 0; i < places.length / 7; i++) {
            Vec3 to = at(i).subtract(eye);
            double off = to.subtract(way.scale(Math.max(0, to.dot(way)))).lengthSqr();
            if (off < least) {
                least = off;
                best = at(i);
            }
        }
        return best;
    }

    private void describe(FloatArrayList input, Vec3 common, List<LivingEntity> walking, boolean crowded) {
        if (!body.isAlive() && age % 20 == 0) stiffen();
        if (!body.isAlive() && age % Rot.EVERY == 0 && !(body instanceof Player)) Rot.tick(body, (Pieces.is(body) ? ServerConfig.PIECE_MINUTES : ServerConfig.CORPSE_MINUTES).get() * Rot.SKELETON);
        orders.look(body, how, acting++, this::bodyOf);
        var hold = Carry.of(body);
        if (hold != null) hold.grip(orders, origin, this::bodyOf);
        OperatingTable.hold(orders, body, origin, this::bodyOf);
        Stretcher.hold(orders, body, origin, this::bodyOf);
        if (pinned != null) {
            int leg = Math.max(bodyOf("right_shin"), 0);
            orders.grip(leg, Vec3.atCenterOf(pinned).subtract(origin), 0.5f);
        }
        orders.walkers(body, reach, origin, Stretcher.carriers(body, hold == null ? List.of() : List.of(hold.carrier())), walking);
        // A sleeping one only needs to notice when its floor disappears.
        // Fewer steps for a body nobody is near, and for all of them in a pile-up.
        var where = at(0);
        var watcher = body.level().getNearestPlayer(where.x, where.y, where.z, -1, false);
        double far = watcher == null ? 0 : Math.sqrt(watcher.distanceToSqr(where));
        orders.write(input, id, (float) (crowded ? Math.max(far, CROWD_AS_FAR) : far), body.level(), reach, origin, at(0), common, !asleep || (age + id) % 10 == 0);
    }

    /** One tick of {@link #RIGOR}. */
    private void stiffen() {
        float stiff = age < RIGOR[1] ? (age - RIGOR[0]) / (float) (RIGOR[1] - RIGOR[0]) : 1 - (age - RIGOR[2]) / (float) (RIGOR[3] - RIGOR[2]);
        stiff = Math.round(Math.clamp(stiff, 0, 1) * 10) / 10f;
        if (stiff != Vitals.get(body, "vital.rigor")) mark(body, "vital.rigor", stiff);
        if (age % 40 == 0) drain();
    }

    /** Without a heart only what is left in the vessels runs out. */
    private void drain() {
        var state = Injuries.of(body);
        if (state.entrySet().stream().noneMatch(e -> (e.getKey().endsWith(".bleed") || e.getKey().startsWith("artery")) && !e.getKey().endsWith(Anatomy.LASTING))) return;
        state = Injuries.copy(state);
        state.replaceAll((k, v) -> k.endsWith(".bleed") || k.startsWith("artery") && !k.endsWith(Anatomy.LASTING) ? v * DRAINS : v);
        state.entrySet().removeIf(e -> (e.getKey().endsWith(".bleed") || e.getKey().startsWith("artery")) && e.getValue() < 0.03f);
        body.setData(Injuries.STATE, state);
    }

    /** Turns the body over, here and on every screen. */
    boolean roll() {
        if (id < 0) return false;
        RagdollWorld.SERVER.roll(id);
        // A strike that moves nothing means this.
        Net.tell(body, new Struck(body.getId(), Vec3.ZERO, Vec3.ZERO));
        return true;
    }

    void strike(Vec3 at, Vec3 speed) {
        if (id >= 0) orders.strike(at.subtract(origin), speed);
    }

    /** Takes over what Rust says about it: the entity goes where the body is, and what it hit hurts. */
    private void follow(float[] result, int from) {
        asleep = result[from + 1] != 0;
        reach = new AABB(result[from + 2], result[from + 3], result[from + 4], result[from + 5], result[from + 6], result[from + 7]).move(origin);
        Vec3 before = at(0);
        System.arraycopy(result, from + RagdollWorld.REPORT, places, 0, places.length);
        Vec3 now = at(0), way = now.subtract(before);
        // Somebody else moved the entity, such as a command or a pearl.
        if (last != null && body.position().distanceToSqr(last) > (body instanceof Player ? 9 : 1)) {
            drop();
            wait = 0;
            last = body.position();
            return;
        }
        body.resetFallDistance();
        body.setDeltaMovement(Vec3.ZERO);
        move(now.subtract(0, THICK, 0));
        if (!asleep) {
            hurt(result[from + 8], (int) result[from + 9]);
            // An arm knocks nobody over.
            if (way.y * 20 < -CRUSHES && !Pieces.is(body)) land(way.scale(20));
        }
        if (body.isAlive() && Vitals.get(body, Vitals.TUMBLE) > 0 && !Vitals.out(body)) rise(way);
    }

    private void move(Vec3 to) {
        double off = body.position().distanceTo(to);
        if (body instanceof ServerPlayer p) {
            // Their own game says where players are, so it has to be told.
            if (off > PLAYER_ASTRAY && (age % 3 == 0 || off > 1)) p.connection.teleport(to.x, to.y, to.z, p.getYRot(), p.getXRot());
            last = off > PLAYER_ASTRAY ? to : body.position();
            return;
        }
        if (off > ASTRAY || last == null) body.setPos(to);
        last = body.position();
    }

    private void hurt(float lost, int part) {
        if (lost < THUD || age < 3) return;
        String region = null;
        for (int i = 0; i < bodyOf.length; i++) if (bodyOf[i] == part) region = regions.get(i);
        if (region == null || age < sore.getOrDefault(region, 0)) return;
        sore.put(region, age + SORE);
        body.level().playSound(null, body.blockPosition(), lost > HARD ? SoundEvents.PLAYER_BIG_FALL : SoundEvents.PLAYER_SMALL_FALL, body.getSoundSource(), Math.min(1, lost / 9), 0.7f);
        float over = lost - (region.equals("head") ? HARD_HEAD : HARD);
        if (over <= 0 || Carry.of(body) != null || Stretcher.carrying(body) != null || Pieces.is(body)) return;
        Injuries.hit(body, new Injuries.Blow(Injuries.Kind.BLUNT, over * HARM * body.getMaxHealth() / 20, region, null, null));
    }

    /** Falls on whoever is below, and takes them along. */
    private void land(Vec3 speed) {
        for (var other : body.level().getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(0.35, 0.6, 0.35), e -> e != body && e.isAlive() && !e.isInvulnerable() && !Vitals.limp(e))) {
            var hold = Carry.of(body);
            if (hold != null && hold.carrier() == other) continue;
            float mass = (float) (body.getBbWidth() * body.getBbWidth() * body.getBbHeight());
            other.hurt(other.damageSources().fallingBlock(body), (float) (Math.abs(speed.y) - CRUSHES) * Math.min(1.5f, 0.6f + mass));
            tumble(other, DeathPayload.quiet(other, DeathPayload.Manner.LIMP).pushed(speed.scale(0.02), DeathPayload.NONE, other.position(), Vec3.ZERO, 0)
                    .acting(DeathPayload.Manner.LIMP, Orders.Act.GUARD, "", 0.6f, 1.5f));
        }
    }

    /** A ragdoll may lie closer to a wall than someone on their feet fits. A player's own game steps them out. */
    static void stepOut(LivingEntity body) {
        if (body instanceof Player || body.level().noCollision(body)) return;
        var middle = body.getBoundingBox().getCenter();
        float wide = body.getBbWidth(), high = body.getBbHeight();
        body.level().findFreePosition(body, Shapes.create(AABB.ofSize(middle.add(0, 0.25, 0), 1.4, 0.6, 1.4)), middle, wide, high, wide)
                .ifPresent(free -> body.setPos(free.subtract(0, high / 2, 0)));
    }

    private void rise(Vec3 way) {
        calm = asleep || way.length() * 20 < 0.5 ? calm + 1 : 0;
        if (stuck() || Feast.pinned(body) || Carry.of(body) != null || calm < BREATHER * (1 + 2 * Vitals.get(body, "vital.pain")) && age < LONGEST) return;
        stepOut(body);
        mark(body, Vitals.TUMBLE, 0);
        if (body instanceof ServerPlayer p) Vitals.react(p, "wake", 1.6f * Vitals.pace(p));
        leave();
    }
}
