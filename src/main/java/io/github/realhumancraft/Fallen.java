package io.github.realhumancraft;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Bodies that nothing holds up, as the server sees them: the dead, the unconscious, whoever was knocked over. A ragdoll
 * made of the regions of their anatomy decides where they end up and what they hit on the way. Clients show ragdolls of
 * their own that are drawn to the same place.
 */
final class Fallen {
    static final Map<LivingEntity, Fallen> ALL = new LinkedHashMap<>();
    private static final Int2ObjectOpenHashMap<Fallen> BY_ID = new Int2ObjectOpenHashMap<>();
    private static final FloatArrayList INPUT = new FloatArrayList();
    static double micros;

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
    /** Speed down from which a falling body hurts whoever is below. */
    private static final double CRUSHES = 5;
    /** Ticks after which a corpse begins to stiffen, is stiff, softens again and is soft. */
    private static final int[] RIGOR = {1200, 4800, 24000, 30000};

    final LivingEntity body;
    DeathPayload how;
    private final Orders orders = new Orders();
    private final Map<String, Integer> sore = new HashMap<>();
    private Vec3 origin, last;
    private List<String> regions = List.of();
    private int[] bodyOf = {};
    private float[] places = {};
    private AABB reach;
    int id = -1;
    private int wait, age, acting, calm;
    boolean asleep;

    private Fallen(LivingEntity body) {
        this.body = body;
    }

    /** Creatures whose death is something special, or which have no bones, go as Minecraft lets them. */
    static boolean suits(LivingEntity body) {
        var made = Bodies.of(body);
        return Engine.Part.RAGDOLLS.ready() && made != Bodies.Kind.SLIME && made != Bodies.Kind.FLAME && !(body instanceof WitherBoss) && !body.isPassenger()
                && (body instanceof Player || body instanceof Mob) && Anatomy.of(body) != null;
    }

    /** Someone goes down now; everyone who sees it hears how. */
    static void start(LivingEntity body, DeathPayload how) {
        Net.now(body);
        Net.tell(body, how);
        if (!body.isAddedToLevel() || !suits(body) || !body.isAlive() && ServerConfig.CORPSE_MINUTES.get() == 0) return;
        var f = ALL.computeIfAbsent(body, Fallen::new);
        boolean first = f.how == null;
        f.how = how;
        f.acting = 0;
        f.age = 0;
        if (first) f.wait = body.onGround() ? how.manner().ticks : 0;
        makeRoom(body.level());
    }

    /** Knocks someone over who is awake. */
    static boolean tumble(LivingEntity body, DeathPayload how) {
        if (Vitals.limp(body) || !body.isAlive() || !suits(body) || body instanceof Player p && (p.getAbilities().invulnerable || p.isSpectator()) || body.isSleeping()) return false;
        mark(body, Vitals.TUMBLE, 1);
        if (body instanceof ServerPlayer p) p.stopUsingItem();
        start(body, how);
        return true;
    }

    static void mark(LivingEntity body, String key, float value) {
        var state = Injuries.copy(Injuries.of(body));
        if (value > 0) state.put(key, value);
        else state.remove(key);
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
    }

    static Fallen of(LivingEntity body) {
        return ALL.get(body);
    }

    /** Minecraft may not clear this body away yet. */
    static boolean keeps(LivingEntity body) {
        return !body.isAlive() && ALL.containsKey(body);
    }

    /** The oldest corpses go first, never a player's. */
    private static void makeRoom(Level level) {
        var dead = ALL.values().stream().filter(f -> f.body.level() == level && !f.body.isAlive() && !(f.body instanceof Player)).toList();
        dead.stream().limit(Math.max(0, dead.size() - ServerConfig.CORPSES.get())).forEach(Fallen::leave);
    }

    static void tick(MinecraftServer server) {
        for (var p : server.getPlayerList().getPlayers()) if (p.isAlive() && Vitals.limp(p) && !ALL.containsKey(p) && !p.isSpectator()) start(p, Dying.faint(p));
        for (var f : List.copyOf(ALL.values())) if (f.over()) f.leave();
        if (!Engine.Part.RAGDOLLS.ready()) clear();
        if (ALL.isEmpty()) return;
        Carry.tick();
        long start = System.nanoTime();
        var input = INPUT;
        input.clear();
        // The CPU alone, with the most steps: this is what counts.
        input.addAll(FloatArrayList.of(3, 0, 0, -1, 0));
        int room = RagdollWorld.HEAD;
        Map<Level, Vec3> common = new HashMap<>();
        for (var f : ALL.values()) {
            f.age++;
            if (f.id < 0 && f.wait-- <= 0) f.fall();
            if (f.id < 0) continue;
            f.describe(input, common.computeIfAbsent(f.body.level(), l -> f.origin.add(1e5 * common.size(), 0, 0)));
            room += RagdollWorld.REPORT + f.places.length;
        }
        float[] result = BY_ID.isEmpty() ? null : RagdollWorld.SERVER.tick(input, room);
        for (int i = 0, at = RagdollWorld.HEAD; result != null && i < result[2]; i++) {
            var f = BY_ID.get((int) result[at]);
            if (f != null) f.follow(result, at);
            at += RagdollWorld.REPORT + 7 * (int) result[at + 10];
        }
        micros += ((System.nanoTime() - start) / 1000.0 - micros) * 0.1;
    }

    private boolean over() {
        if (body.isRemoved()) return true;
        if (body.isAlive()) return !Vitals.limp(body);
        return !(body instanceof Player) && age > ServerConfig.CORPSE_MINUTES.get() * 1200;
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

    static void clear() {
        // Also while the fallback is at work: Rust would still count them later.
        if (!BY_ID.isEmpty()) RagdollWorld.SERVER.remove(-1);
        ALL.clear();
        BY_ID.clear();
        Carry.clear(false);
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
            Vec3 at = feet.add(left.scale(pivot[0] * width)).add(down.scale(-pivot[1] * height)).add(back.scale(-pivot[2] * width));
            for (int turn = 0; turn < 2; turn++) {
                add(in, left);
                add(in, down);
                add(in, back);
                if (turn == 0) add(in, at);
            }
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

    /** Where the middle of a part is in the world. */
    Vec3 at(int part) {
        return origin.add(places[part * 7], places[part * 7 + 1], places[part * 7 + 2]);
    }

    private void describe(FloatArrayList input, Vec3 common) {
        if (!body.isAlive() && age % 20 == 0) stiffen();
        orders.look(body, how, acting++, this::bodyOf);
        var hold = Carry.of(body);
        if (hold != null) hold.grip(orders, origin, this::bodyOf);
        orders.walkers(body, reach, origin, hold == null ? List.of() : List.of(hold.carrier()));
        // A sleeping one only needs to notice when its floor disappears.
        orders.write(input, id, 0, body.level(), reach, origin, at(0), common, !asleep || (age + id) % 10 == 0);
    }

    /** One tick of {@link #RIGOR}. */
    private void stiffen() {
        float stiff = age < RIGOR[1] ? (age - RIGOR[0]) / (float) (RIGOR[1] - RIGOR[0]) : 1 - (age - RIGOR[2]) / (float) (RIGOR[3] - RIGOR[2]);
        stiff = Math.round(Math.clamp(stiff, 0, 1) * 10) / 10f;
        if (stiff != Vitals.get(body, "vital.rigor")) mark(body, "vital.rigor", stiff);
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
            if (way.y * 20 < -CRUSHES) land(way.scale(20));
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
        if (over <= 0 || Carry.of(body) != null) return;
        Injuries.hit(body, new Injuries.Blow(Injuries.Kind.BLUNT, over * HARM * body.getMaxHealth() / 20, region, null, null));
    }

    /** Falls on whoever is below, and takes them along. */
    private void land(Vec3 speed) {
        for (var other : body.level().getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(0.35, 0.6, 0.35), e -> e != body && e.isAlive() && !Vitals.limp(e))) {
            var hold = Carry.of(body);
            if (hold != null && hold.carrier() == other) continue;
            float mass = (float) (body.getBbWidth() * body.getBbWidth() * body.getBbHeight());
            other.hurt(other.damageSources().fallingBlock(body), (float) (Math.abs(speed.y) - CRUSHES) * Math.min(1.5f, 0.6f + mass));
            tumble(other, DeathPayload.quiet(other, DeathPayload.Manner.LIMP).pushed(speed.scale(0.02), DeathPayload.NONE, other.position(), Vec3.ZERO, 0)
                    .acting(DeathPayload.Manner.LIMP, Orders.Act.GUARD, "", 0.6f, 1.5f));
        }
    }

    private void rise(Vec3 way) {
        calm = asleep || way.length() * 20 < 0.5 ? calm + 1 : 0;
        if (Carry.of(body) != null || calm < BREATHER * (1 + 2 * Vitals.get(body, "vital.pain")) && age < LONGEST) return;
        mark(body, Vitals.TUMBLE, 0);
        if (body instanceof ServerPlayer p) Vitals.react(p, "wake", 1.6f * Vitals.pace(p));
        leave();
    }
}
