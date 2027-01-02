package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.network.chat.Component;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Every ragdoll in the world this client sees. Render thread only. */
public final class Ragdolls {
    static final List<Ragdoll> ALL = new ArrayList<>();
    private static final Map<Entity, Ragdoll> BY_ENTITY = new IdentityHashMap<>();

    /** Names of the graphics cards, "i" or "d" in front; null until the search is done. */
    static volatile String[] cards;
    /** Cards that got work last tick, one bit each; 0 for the CPU alone. */
    static int used;
    static double micros;

    /** Ticks without a card before forced ragdolls are given up. */
    private static final int GIVE_UP = 100;
    /** Numbers per card from graphicsLoad. */
    private static final int CARD = 8, LOAD_ROOM = 256;
    private static final ByteBuffer LOAD = Engine.buffer(LOAD_ROOM);
    /** Used again in every tick, so that Java has less to clean up. */
    private static final FloatArrayList INPUT = new FloatArrayList();
    /** How far a ragdoll may be from where the server has the body, and where it has to hurry. */
    private static final double ASTRAY = 0.35, LOST = 2.5;
    /** Ticks after which it stops trying to get there. */
    private static final int PULLS = 40;
    /** Blows on bodies since the last tick. */
    private static final List<Strike> STRIKES = new ArrayList<>();

    private record Strike(int entity, Vec3 at, Vec3 speed) {}

    public static Ragdoll of(Entity entity) {
        return BY_ENTITY.get(entity);
    }

    /**
     * What the game itself asks of the graphics cards.
     *
     * @param drawing the card that draws the picture, or -1
     */
    record Game(boolean busy, int drawing) {}

    static Game game() {
        return new Game(Minecraft.getInstance().getFps() < 40, Hardware.drawing());
    }

    /**
     * What the panel shows about one card.
     *
     * @param busy share of the last second it worked for this mod
     * @param others the same for everyone else, or not a number
     * @param heat degrees Celsius, or not a number
     */
    record Load(int state, double share, double millis, double megabytes, double busy, boolean cuda, float heat, float others) {}

    static List<Load> loads = List.of();
    /** Pictures of wounds painted on a graphics card. */
    static int painted;
    private static double[] worked = {};
    private static long asked;
    private static boolean warned;

    /** Asks the cards how they are doing, once a second. */
    private static void measure() {
        if (cards == null || !Engine.Part.RAGDOLLS.ready() || System.nanoTime() - asked < 1_000_000_000L) return;
        double seconds = (System.nanoTime() - asked) / 1e9;
        asked = System.nanoTime();
        NativeEngine.graphicsLimit(ClientConfig.videoMemory(Hardware.MEMORY) * 1024L * 1024, ClientConfig.CUDA.get().ordinal(), ClientConfig.CUDA_FROM.get());
        if (!warned && Hardware.wrongCard()) RealHumanCraft.LOG.warn("The game is drawn by {}, although this computer has a stronger card. On Linux, start it with prime-run or with "
                + "__NV_PRIME_RENDER_OFFLOAD=1 __GLX_VENDOR_LIBRARY_NAME=nvidia (AMD: DRI_PRIME=1)", Hardware.RENDERER);
        warned = true;
        int room = cards.length * CARD + 1;
        if (NativeEngine.graphicsLoad(Hardware.drawing(), LOAD, LOAD_ROOM) != room) return;
        if (worked.length != cards.length) worked = new double[cards.length];
        List<Load> now = new ArrayList<>();
        for (int i = 0; i < cards.length; i++) {
            int at = i * CARD * 4;
            double all = LOAD.getFloat(at + 16);
            now.add(new Load((int) LOAD.getFloat(at), LOAD.getFloat(at + 4), LOAD.getFloat(at + 8), LOAD.getFloat(at + 12) / (1 << 20), (all - worked[i]) / seconds, LOAD.getFloat(at + 20) > 0,
                    LOAD.getFloat(at + 24), LOAD.getFloat(at + 28)));
            worked[i] = all;
        }
        loads = List.copyOf(now);
        painted = (int) LOAD.getFloat((room - 1) * 4);
        watch();
    }

    /** Ticks in which forced ragdolls ran on the processor after all, and the choice that goes with them. */
    private static int onCpu;
    private static ClientConfig.Compute chosen;

    /** For the performance log, and stops what may not fall back to the processor. */
    private static void watch() {
        var mode = ClientConfig.compute(Cost.RAGDOLLS);
        if (mode != chosen) onCpu = 0;
        chosen = mode;
        boolean none = cards.length == 0 || loads.size() == cards.length && loads.stream().allMatch(l -> l.state() > 2);
        List<String> where = new ArrayList<>();
        boolean cuda = false, failed = false;
        for (int i = 0; i < loads.size(); i++) {
            var load = loads.get(i);
            int batch = (int) Math.round(load.share() * ALL.size());
            failed |= load.state() > 2;
            cuda |= batch > 0 && load.cuda();
            var name = cards[i].substring(1);
            if (batch > 0) where.add(name);
            PerfLog.card(i, name, cards[i].startsWith("i"), load.state(), load.cuda(), load.millis(), batch, load.megabytes(),
                    cards[i].startsWith("i") ? 0 : ClientConfig.videoMemory(Hardware.MEMORY), load.heat(), load.others(), worked[i]);
        }
        if (!ALL.isEmpty()) {
            PerfLog.moved("ragdolls", where.isEmpty() ? "CPU" : String.join(" + ", where), mode.name(), cuda, failed, game().busy());
            // Not while a card is still opening.
            if (ClientConfig.forced(mode) && where.isEmpty() && onCpu >= GIVE_UP / 2) PerfLog.warn("ragdolls fell back to the CPU although " + mode + " is set");
        }
        for (var system : Cost.values()) {
            if (!system.gpu) continue;
            var wish = ClientConfig.compute(system);
            boolean stop = ClientConfig.NO_CPU_FALLBACK.get() && ClientConfig.forced(wish) && (none || system == Cost.RAGDOLLS && onCpu >= GIVE_UP);
            if (stop && !system.stopped) {
                RealHumanCraft.LOG.error("The graphics card forced for {} does not work, and the processor may not take over: the system stops", system);
                PerfLog.warn(system.name().toLowerCase(Locale.ROOT) + " stopped: no graphics card for " + wish + " and no fallback to the CPU allowed");
                var player = Minecraft.getInstance().player;
                if (player != null) player.displayClientMessage(Component.translatable("realhumancraft.noCard", system.title()).withColor(0xFF6060), false);
            }
            system.stopped = stop;
        }
    }

    static void findCards() {
        var search = new Thread(() -> {
            String found = NativeEngine.graphicsCards();
            cards = found == null || found.isEmpty() ? new String[0] : found.split("\n");
            RealHumanCraft.LOG.info("Graphics cards for ragdolls: {}", String.join(", ", cards));
        }, "rhc-graphics-cards");
        search.setDaemon(true);
        search.start();
    }

    /** Who still stands, and what will push them once they fall. */
    private static final Map<LivingEntity, Sinking> SINKING = new IdentityHashMap<>();

    private static final class Sinking {
        DeathPayload death;
        int ticks;
    }
    /** A blast or speed above this (blocks per tick) leaves no time for that. */
    private static final double SWEPT = 0.35;
    /** Ticks after which the ragdoll starts anyway. */
    private static final int PATIENCE = 30;

    static void onDeath(LivingEntity entity, DeathPayload death) {
        if (Cost.RAGDOLLS.stopped || !ClientConfig.allows(entity.getType())) return;
        if (of(entity) instanceof Ragdoll lies) {
            // Dies or is knocked about while it lies there.
            lies.how = death;
            lies.acting = 0;
            lies.risen = 0;
            return;
        }
        // Without a camera yet the body can't be read, so it waits with those sinking for the first frame.
        if (Ragdoll.drawable() && (death.manner().ticks == 0 || death.velocity().length() > SWEPT || !Motion.canCollapse(entity))) {
            stopSinking(entity);
            fall(entity, death, Vec3.ZERO);
            return;
        }
        boolean fresh = !SINKING.containsKey(entity);
        // Someone who is already going down may be killed by something else on the way.
        SINKING.computeIfAbsent(entity, e -> new Sinking()).death = death;
        if (!fresh) return;
        Vitals.FALLING.add(entity);
        entity.refreshDimensions();
    }

    /** How someone goes down who still stands. */
    static DeathPayload.Manner manner(LivingEntity entity) {
        return SINKING.get(entity) instanceof Sinking s ? s.death.manner() : DeathPayload.Manner.SINK;
    }

    private static void stopSinking(LivingEntity entity) {
        if (SINKING.remove(entity) == null) return;
        Vitals.FALLING.remove(entity);
    }

    /** Whoever has no strength left in the legs becomes a ragdoll, with the speed the body has by then. */
    private static void sink() {
        // Without a camera yet the body can't be read; they go on sinking until the first frame.
        if (!Ragdoll.drawable()) return;
        for (var entity : List.copyOf(SINKING.keySet())) {
            // Minecraft would turn it over and paint it red.
            entity.deathTime = entity.hurtTime = 0;
            boolean woke = entity.isAlive() && !Vitals.limp(entity);
            if (!woke && !Motion.collapsed(entity) && !entity.isRemoved() && ++SINKING.get(entity).ticks < PATIENCE + SINKING.get(entity).death.manner().ticks) continue;
            var death = SINKING.get(entity).death;
            var speed = new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo - Motion.sinking(entity), entity.getZ() - entity.zo);
            if (!woke) fall(entity, death.pushed(speed, death.kind(), death.origin(), death.direction(), death.damage()), Motion.topple(entity));
            stopSinking(entity);
            entity.refreshDimensions();
        }
    }

    private static void fall(LivingEntity entity, DeathPayload death, Vec3 topple) {
        PerfLog.doing(Engine.Part.RAGDOLLS, "making a ragdoll", entity);
        try {
            var r = Ragdoll.create(entity, death, topple, Skeletons.of(entity.getType()), Pieces.is(entity) ? owner(entity) : null);
            if (r == null) return;
            while (ALL.size() >= ClientConfig.ragdolls() && makeRoom()) { }
            ALL.add(r);
            BY_ENTITY.put(entity, r);
        } catch (RuntimeException e) {
            // A strange model from another mod must not end the game; vanilla's death shows instead.
            PerfLog.failed("ragdolls", Engine.Part.RAGDOLLS, null, e);
        }
    }

    /** Whoever lies where a piece has just come off, or null if that body stands. */
    private static Ragdoll owner(LivingEntity piece) {
        return ALL.stream().filter(r -> r.entity != piece && (r.entity.getType() == piece.getType() || piece instanceof Remains && r.entity instanceof Player)
                && r.entity.distanceToSqr(piece) < 0.3).min(Comparator.comparingDouble(r -> r.entity.distanceToSqr(piece))).orElse(null);
    }

    /** The farthest corpse goes first, then whoever only fainted; your own body never does. */
    private static boolean makeRoom() {
        var mc = Minecraft.getInstance();
        Vec3 eyes = mc.gameRenderer.getMainCamera().getPosition();
        var out = ALL.stream().filter(r -> r.entity != mc.player)
                .max(Comparator.comparing((Ragdoll r) -> !r.entity.isAlive()).thenComparingDouble(r -> r.position().distanceToSqr(eyes)));
        if (out.isEmpty()) return false;
        // If the server keeps the corpse, it lies there as Minecraft draws it.
        if (!out.get().entity.isAlive()) out.get().entity.deathTime = 20;
        remove(out.get(), false);
        return true;
    }

    static void tick(Minecraft mc) {
        measure();
        // Catches deaths the server didn't announce, such as the dragon's.
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof LivingEntity l && !SINKING.containsKey(l) && ((e instanceof EnderDragon d ? d.dragonDeathTime : l.deathTime) == 1 || l.isAlive() && Vitals.limp(l) && !l.isSleeping()) && of(l) == null) onDeath(l, DeathPayload.quiet(l, DeathPayload.Manner.LIMP));
        }
        sink();
        for (var r : List.copyOf(ALL)) if (expired(r, mc)) remove(r, !r.entity.isAlive() && !Pieces.is(r.entity));
        if (Cost.RAGDOLLS.stopped) clear();
        // Resting: they lie as they lay.
        if (!Engine.Part.RAGDOLLS.ready()) return;
        if (lost) {
            lost = false;
            // In the same order, each from the pose the old one had.
            var old = List.copyOf(ALL);
            ALL.clear();
            BY_ENTITY.clear();
            for (var r : old) {
                var made = Ragdoll.create(r.entity, DeathPayload.quiet(r.entity, DeathPayload.Manner.LIMP), Vec3.ZERO, Skeletons.of(r.entity.getType()), r);
                if (made == null) continue;
                ALL.add(made);
                BY_ENTITY.put(r.entity, made);
            }
        }
        // A lower limit counts at once, not with the next death.
        while (ALL.size() > ClientConfig.ragdolls() && makeRoom()) { }
        Cost.RAGDOLLS.batch = ALL.size();
        // Someone may still be on the way down.
        if (ALL.isEmpty()) return;

        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        var game = game();
        var input = INPUT;
        input.clear();
        input.addAll(FloatArrayList.of(ClientConfig.compute(Cost.RAGDOLLS).ordinal(), ClientConfig.SPLIT.get(), game.busy ? 1 : 0, game.drawing, Cost.RAGDOLLS.level));
        int room = RagdollWorld.HEAD;
        Vec3 common = ALL.getFirst().origin;
        for (var r : ALL) {
            command(r, mc);
            // A sleeping one only needs to notice when its floor disappears.
            r.orders.write(input, r.id, (float) camera.distanceTo(r.position()), mc.level, r.reach.move(r.origin), r.origin, r.position(), common, !r.asleep || (r.age + r.id) % 10 == 0);
            room += RagdollWorld.REPORT + r.bodies() * 7;
        }
        STRIKES.clear();
        float[] result = RagdollWorld.CLIENT.tick(input, room);
        if (result == null) {
            return;
        }
        micros += (result[0] - micros) * 0.1;
        used = (int) result[1];
        // Cards need a moment to open; after that, work on the processor means they don't take it.
        if (used != 0) onCpu = 0;
        else if (ClientConfig.forced(ClientConfig.compute(Cost.RAGDOLLS)) && ALL.stream().anyMatch(r -> !r.asleep)) onCpu++;
        int at = RagdollWorld.HEAD;
        // Rust keeps them in the order they were added, as ALL does.
        for (var r : ALL) {
            r.asleep = result[at + 1] != 0;
            r.reach = new AABB(result[at + 2], result[at + 3], result[at + 4], result[at + 5], result[at + 6], result[at + 7]);
            r.update(result, at + RagdollWorld.REPORT);
            r.age++;
            at += RagdollWorld.REPORT + r.bodies() * 7;
        }
    }

    /** Muscles, hands and people around it; and the server, which knows where the body really is. */
    private static void command(Ragdoll r, Minecraft mc) {
        var orders = r.orders;
        orders.look(r.entity, r.how, r.acting++, r::bodyOf);
        var hold = Carry.of(r.entity);
        if (hold != null) hold.grip(orders, r.origin, r::bodyOf);
        OperatingTable.hold(orders, r.entity, r.origin, r::bodyOf);
        Stretcher.hold(orders, r.entity, r.origin, r::bodyOf);
        orders.walkers(r.entity, r.reach.move(r.origin), r.origin, Stretcher.carriers(r.entity, hold == null ? List.of() : List.of(hold.carrier())));
        for (var s : STRIKES) if (s.entity == r.entity.getId()) orders.strike(s.at.subtract(r.origin), s.speed);
        if (hold != null || r.risen > 0 || r.entity.isRemoved() || r.age < 10) return;
        Vec3 there = r.entity.position().add(0, 0.16, 0);
        double far = there.distanceTo(r.position());
        // Something may be in the way here that isn't there on the server.
        if (r.goal == null || r.goal.distanceTo(there) > ASTRAY / 2) {
            r.goal = there;
            r.pulled = 0;
        }
        if (far > ASTRAY && r.pulled++ < PULLS) orders.grip(0, there.subtract(r.origin), far > LOST ? 1 : 0.35f);
    }

    static void strike(int entity, Vec3 at, Vec3 speed) {
        if (at.equals(Vec3.ZERO) && speed.equals(Vec3.ZERO)) {
            for (var r : ALL) if (r.entity.getId() == entity) RagdollWorld.CLIENT.roll(r.id);
            return;
        }
        STRIKES.add(new Strike(entity, at, speed));
    }

    private static boolean expired(Ragdoll r, Minecraft mc) {
        if (r.entity.isAlive()) {
            // Fainted or knocked over: it lies there until it wakes, then turns back into the standing model.
            r.risen = Vitals.limp(r.entity) ? 0 : r.risen + 1;
            return r.risen > Ragdoll.RISING || r.entity.isRemoved();
        }
        if (r.entity instanceof EnderDragon) return r.entity.isRemoved();
        // As long as the server keeps the corpse, and your own view hangs on yours until you respawn.
        if (!r.entity.isRemoved()) return false;
        // Picked up, or cleared away.
        if (Pieces.is(r.entity)) return true;
        // A server that keeps no corpses takes them away at once; one that does has cleared this one up.
        return r.entity != mc.player && (++r.gone > ClientConfig.seconds() * 20 || r.gone == 1 && r.age > 60);
    }

    private static void remove(Ragdoll r, boolean smoke) {
        ALL.remove(r);
        BY_ENTITY.remove(r.entity);
        RagdollWorld.CLIENT.remove(r.id);
        if (!smoke) return;
        Level level = r.entity.level();
        Vec3 p = r.position();
        for (int i = 0; i < 12; i++) {
            level.addParticle(ParticleTypes.POOF, p.x + level.random.nextGaussian() * 0.3, p.y + level.random.nextFloat() * 0.3, p.z + level.random.nextGaussian() * 0.3, 0, 0.02, 0);
        }
    }

    private static boolean lost;

    static void lost() {
        lost = true;
    }

    static void clear() {
        for (var entity : List.copyOf(SINKING.keySet())) stopSinking(entity);
        STRIKES.clear();
        if (ALL.isEmpty()) return;
        ALL.clear();
        BY_ENTITY.clear();
        RagdollWorld.CLIENT.remove(-1);
    }

    static void draw(Minecraft mc, Camera camera, Frustum frustum, float partial) {
        if (ALL.isEmpty()) return;
        var buffers = mc.renderBuffers().bufferSource();
        for (var r : ALL) {
            if (!frustum.isVisible(r.reach.move(r.origin))) continue;
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(r.position().add(0, 0.3, 0)));
            boolean mine = r.entity == camera.getEntity() && !camera.isDetached() && ClientConfig.HEAD_CAMERA.get() && !GhostView.floats();
            r.draw(new PoseStack(), buffers, camera.getPosition(), light, partial, mine);
        }
        buffers.endBatch();
    }

    /**
     * Before someone gets up: turns the standing body so that it lies as its ragdoll does. Returns true if that lies on
     * its belly.
     */
    static boolean turnTowards(Player player) {
        var r = of(player);
        if (r == null || !Engine.Part.RAGDOLLS.ready()) return false;
        var front = r.torso(0, 0, -1);
        var head = r.torso(0, -1, 0);
        boolean down = front.y < 0;
        // On the back the feet point where the body will look, on the belly the head does.
        float yaw = (float) Math.toDegrees(Math.atan2(down ? -head.x : head.x, down ? head.z : -head.z));
        player.yBodyRot = player.yBodyRotO = yaw;
        if (player == Minecraft.getInstance().player) {
            player.setYRot(yaw);
            player.yRotO = player.yHeadRot = player.yHeadRotO = yaw;
            player.setXRot(0);
        }
        return down;
    }

    /** Where your eyes are while you lie there, or {@code camera} when you don't; turns {@code angles} the same way. */
    public static Vec3 headView(Entity entity, float partial, Vec3 camera, Vector3f angles) {
        var r = of(entity);
        if (r == null || !ClientConfig.HEAD_CAMERA.get()) return camera;
        var own = new Vector3f();
        var eye = r.headView(partial, own);
        if (eye == null) return camera;
        // Blends over from your own view in the first ticks, and back to it while getting up.
        float t = Mth.clamp((r.age + partial) / 4, 0, 1) * (1 - r.risen(partial));
        // Turned as a whole, because someone on their back has no clear compass direction.
        angles.set(Ragdoll.angles(Ragdoll.turn(angles).slerp(Ragdoll.turn(own), t)));
        return camera.lerp(eye, t);
    }

    private Ragdolls() {}
}
