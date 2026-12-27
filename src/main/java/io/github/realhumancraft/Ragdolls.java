package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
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
    /** Blocks handed over per ragdoll and tick at most; a dragon needs a few thousand. */
    private static final int MAX_BOXES = 6000;

    static final List<Ragdoll> ALL = new ArrayList<>();
    private static final Map<Entity, Ragdoll> BY_ENTITY = new IdentityHashMap<>();

    /** Names of the graphics cards, "i" or "d" in front; null until the search is done. */
    static volatile String[] cards;
    /** Cards that got work last tick, one bit each; 0 for the CPU alone. */
    static int used;
    static double micros;

    private static final ByteBuffer LOAD = Engine.buffer(64);
    private static ByteBuffer in = Engine.buffer(4096), out = Engine.buffer(4096);

    public static Ragdoll of(Entity entity) {
        return BY_ENTITY.get(entity);
    }

    /**
     * What the game itself asks of the graphics cards.
     *
     * @param onIntegrated the integrated card draws the picture
     */
    record Game(boolean busy, boolean onIntegrated) {}

    static Game game() {
        return new Game(Shaders.active() || Minecraft.getInstance().getFps() < 40, Hardware.INTEGRATED);
    }

    /** What the panel shows about one card. */
    record Load(int state, double share, double millis, double megabytes, double busy, boolean cuda) {}

    static List<Load> loads = List.of();
    /** Pictures of wounds painted on a graphics card. */
    static int painted;
    private static double[] worked = {};
    private static long asked;

    /** Asks the cards how they are doing, once a second. */
    private static void measure() {
        if (cards == null || !Engine.Part.RAGDOLLS.ready() || System.nanoTime() - asked < 1_000_000_000L) return;
        double seconds = (System.nanoTime() - asked) / 1e9;
        asked = System.nanoTime();
        NativeEngine.graphicsLimit(ClientConfig.VIDEO_MEMORY.get() * 1024L * 1024, ClientConfig.CUDA.get().ordinal(), ClientConfig.CUDA_FROM.get());
        int room = cards.length * 6 + 1;
        if (NativeEngine.graphicsLoad(LOAD, 64) != room) return;
        if (worked.length != cards.length) worked = new double[cards.length];
        List<Load> now = new ArrayList<>();
        for (int i = 0; i < cards.length; i++) {
            int at = i * 24;
            double all = LOAD.getFloat(at + 16);
            now.add(new Load((int) LOAD.getFloat(at), LOAD.getFloat(at + 4), LOAD.getFloat(at + 8), LOAD.getFloat(at + 12) / (1 << 20), (all - worked[i]) / seconds, LOAD.getFloat(at + 20) > 0));
            worked[i] = all;
        }
        loads = List.copyOf(now);
        painted = (int) LOAD.getFloat((room - 1) * 4);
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

    static void onDeath(LivingEntity entity, DeathPayload death) {
        if (!Engine.Part.RAGDOLLS.ready() || of(entity) != null || !ClientConfig.allows(entity.getType())) return;
        try {
            var r = Ragdoll.create(entity, death, Skeletons.of(entity.getType()));
            if (r == null) return;
            // The oldest dead one makes room, before someone who only fainted.
            while (ALL.size() >= ClientConfig.ragdolls()) remove(ALL.stream().filter(o -> !o.entity.isAlive()).findFirst().orElse(ALL.getFirst()), true);
            ALL.add(r);
            BY_ENTITY.put(entity, r);
        } catch (RuntimeException e) {
            // A strange model from another mod must not end the game; vanilla's death shows instead.
            RealHumanCraft.LOG.error("No ragdoll for {}", entity.getType(), e);
        }
    }

    /** Sends one new ragdoll. Returns its id followed by what Rust wrote, or null. */
    static float[] add(FloatArrayList input, int room) {
        send(input, room);
        int id = NativeEngine.ragdollAdd(in, input.size(), out, room);
        if (id < 0) {
            // One strange model is no reason to stop all the others.
            if (id == Engine.PANICKED) Engine.Part.RAGDOLLS.failed(id);
            else RealHumanCraft.LOG.warn("Rust refused a ragdoll ({})", id);
            return null;
        }
        float[] result = new float[room + 1];
        result[0] = id;
        out.asFloatBuffer().get(result, 1, room);
        return result;
    }

    static void tick(Minecraft mc) {
        measure();
        // Catches deaths the server didn't announce, such as the dragon's.
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof LivingEntity l && ((e instanceof EnderDragon d ? d.dragonDeathTime : l.deathTime) == 1 || l instanceof Player && l.isAlive() && Vitals.out(l) && !l.isSleeping())) onDeath(l, DeathPayload.quiet(l));
        }
        for (var r : List.copyOf(ALL)) if (expired(r, mc)) remove(r, !r.entity.isAlive());
        if (ALL.isEmpty() || !Engine.Part.RAGDOLLS.ready()) {
            clear();
            return;
        }

        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        var game = game();
        var input = FloatArrayList.of(ClientConfig.COMPUTE.get().ordinal(), ClientConfig.SPLIT.get(), game.busy ? 1 : 0, game.onIntegrated ? 1 : 0);
        int room = 3;
        for (var r : ALL) {
            input.add(r.id);
            input.add((float) camera.distanceTo(r.position()));
            input.add(surface(mc.level, r));
            int count = input.size();
            input.add(-1);
            // A sleeping one only needs to notice when its floor disappears.
            if (!r.asleep || (r.age + r.id) % 10 == 0) input.set(count, addBoxes(mc.level, r, input));
            room += 9 + r.bodies() * 7;
        }
        send(input, room);
        int written = NativeEngine.ragdollTick(in, input.size(), out, room);
        if (written < 0) {
            Engine.Part.RAGDOLLS.failed(written);
            clear();
            return;
        }
        float[] result = new float[written];
        out.asFloatBuffer().get(result);
        micros += (result[0] - micros) * 0.1;
        used = (int) result[1];
        int at = 3;
        // Rust keeps them in the order they were added, as ALL does.
        for (var r : ALL) {
            r.asleep = result[at + 1] != 0;
            r.reach = new AABB(result[at + 2], result[at + 3], result[at + 4], result[at + 5], result[at + 6], result[at + 7]);
            r.update(result, at + 9);
            r.age++;
            at += 9 + r.bodies() * 7;
        }
    }

    private static boolean expired(Ragdoll r, Minecraft mc) {
        if (r.entity instanceof Player && r.entity.isAlive()) {
            // Fainted: it lies there until it wakes, then turns back into the standing model.
            r.risen = Vitals.out(r.entity) ? 0 : r.risen + 1;
            return r.risen > Ragdoll.RISING || r.entity.isRemoved();
        }
        if (r.entity instanceof EnderDragon) return r.entity.isRemoved();
        // Your own view hangs on it until you respawn.
        return r.entity != mc.player && r.age > ClientConfig.seconds() * 20;
    }

    private static int addBoxes(Level level, Ragdoll r, FloatArrayList input) {
        int count = 0;
        for (var shape : level.getBlockCollisions(null, r.reach.move(r.origin))) {
            for (AABB b : shape.move(-r.origin.x, -r.origin.y, -r.origin.z).toAabbs()) {
                if (++count > MAX_BOXES) return MAX_BOXES;
                input.addAll(FloatArrayList.of((float) b.minX, (float) b.minY, (float) b.minZ, (float) b.maxX, (float) b.maxY, (float) b.maxZ));
            }
        }
        return count;
    }

    /** Height of the water or lava surface at the ragdoll, relative to its origin. */
    private static float surface(Level level, Ragdoll r) {
        var pos = BlockPos.containing(r.position()).mutable();
        float top = -1e9f;
        for (int i = 0; i < 16; i++, pos.move(0, 1, 0)) {
            var fluid = level.getFluidState(pos);
            if (fluid.isEmpty()) break;
            top = (float) (pos.getY() + fluid.getHeight(level, pos) - r.origin.y);
        }
        return top;
    }

    private static void send(FloatArrayList input, int room) {
        if (in.capacity() < input.size() * 4) in = Engine.buffer(input.size() * 2);
        if (out.capacity() < room * 4) out = Engine.buffer(room * 2);
        in.asFloatBuffer().put(input.elements(), 0, input.size());
    }

    private static void remove(Ragdoll r, boolean smoke) {
        ALL.remove(r);
        BY_ENTITY.remove(r.entity);
        NativeEngine.ragdollRemove(r.id);
        if (!smoke) return;
        Level level = r.entity.level();
        Vec3 p = r.position();
        for (int i = 0; i < 12; i++) {
            level.addParticle(ParticleTypes.POOF, p.x + level.random.nextGaussian() * 0.3, p.y + level.random.nextFloat() * 0.3, p.z + level.random.nextGaussian() * 0.3, 0, 0.02, 0);
        }
    }

    static void clear() {
        if (ALL.isEmpty()) return;
        ALL.clear();
        BY_ENTITY.clear();
        NativeEngine.ragdollRemove(-1);
    }

    static void draw(Minecraft mc, Camera camera, Frustum frustum, float partial) {
        if (ALL.isEmpty()) return;
        var buffers = mc.renderBuffers().bufferSource();
        for (var r : ALL) {
            if (!frustum.isVisible(r.reach.move(r.origin))) continue;
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(r.position().add(0, 0.3, 0)));
            boolean mine = r.entity == camera.getEntity() && !camera.isDetached() && ClientConfig.HEAD_CAMERA.get();
            r.draw(new PoseStack(), buffers, camera.getPosition(), light, partial, mine);
        }
        buffers.endBatch();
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
