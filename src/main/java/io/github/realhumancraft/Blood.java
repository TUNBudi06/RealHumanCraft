package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Blood outside of bodies, for your own eyes only. Rust (native/blood) knows how much leaves each wound, how it falls,
 * flows together and dries; this tells it where the wounds are and what a drop hits, and draws the result.
 */
public final class Blood {
    /** Must match the numbers in native/blood/src/lib.rs and drops.rs. */
    private static final int DROP = 8, STAIN = 11, ROOM = 16384;
    /** How far away blood still falls, and how far away it is drawn. */
    private static final int NEAR = 40, SEEN = 56;
    /** Most bodies that bleed at once. */
    private static final int BODIES = 24;
    /** Shares of a stain that go away per second in rain, and in water. */
    private static final float RAIN = 0.025f, WATER = 0.25f;
    private static final ResourceLocation PICTURE = Injuries.id("textures/misc/blood.png");
    /** Tiles in the picture: spots, then one pool. How much of a tile each fills. */
    private static final int SPOTS = 3;
    private static final float SPOT = 0.58f, POOL = 0.88f;

    /** Millilitres from which a splash mists and from which it reaches the eyes, and how near those must be. */
    private static final float MIST = 15, SPATTER = 4, NEAR_EYES = 2.5f;
    /** Steps that bloody shoes print, and blocks between two. */
    private static final int PRINTS = 14;
    private static final double STEP = 0.7;
    /** Per walker: steps left, and where the last one was. */
    private static final Map<LivingEntity, double[]> SHOES = new java.util.WeakHashMap<>();

    /** Whoever walked through a wet pool leaves prints that get fainter. */
    private static void prints(LivingEntity body) {
        if (!body.onGround() || body.isInWater()) return;
        var feet = body.position().subtract(origin);
        var shoes = SHOES.get(body);
        boolean wet = STAINS.values().stream().anyMatch(s -> s.face == Direction.UP && s.radius > 0.15f && s.dry < 0.6f && Math.abs(s.at.y - feet.y) < 0.1
                && Math.hypot(s.at.x - feet.x, s.at.z - feet.z) < s.radius);
        if (wet) {
            SHOES.put(body, new double[] {PRINTS, feet.x, feet.z});
            return;
        }
        boolean limps = Injuries.of(body).keySet().stream().anyMatch(k -> (k.endsWith("_shin.bone") || k.endsWith("_thigh.bone")));
        if (shoes == null || Math.hypot(feet.x - shoes[1], feet.z - shoes[2]) < (limps && shoes[0] % 2 == 0 ? STEP / 3 : STEP)) return;
        double yaw = Math.toRadians(body.yBodyRot), side = shoes[0] % 2 == 0 ? 0.12 : -0.12;
        var at = body.position().add(Math.cos(yaw) * side, 0.05, Math.sin(yaw) * side);
        SPLASHES.add(new Splash(body.getId(), at.toVector3f(), new Vector3f(0, -1, 0), 0.2f + 1.2f * (float) shoes[0] / PRINTS, COLORS.getOrDefault(body.getId(), Splash.RED)));
        shoes[1] = feet.x;
        shoes[2] = feet.z;
        if (--shoes[0] <= 0) SHOES.remove(body);
    }

    static void receive(Splash s) {
        if (s.color() == Splash.SCRATCH) {
            Scratches.add(new Vec3(s.at()), s.way());
            return;
        }
        COLORS.put(s.entity(), s.color());
        var mc = Minecraft.getInstance();
        if (mc.level != null) {
            // Much blood at once leaves a mist, and near the eyes some of it lands there.
            if (s.volume() >= MIST) dust(mc.level, s);
            if (s.volume() >= SPATTER && mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(s.at().x, s.at().y, s.at().z) < NEAR_EYES * NEAR_EYES) OnLens.splash(s.volume(), s.color());
        }
        if (SPLASHES.size() < 32) SPLASHES.add(s);
    }

    private static final class Stain {
        final Vector3f at = new Vector3f();
        Direction face;
        float radius, run, dry, faded, light;
        int seed, color;
        /** Corners and places in the picture, already cut where the ground ends: x, y, z, u, v. */
        List<float[]> pieces = List.of();
    }

    private record Fall(Vector3f from, Vector3f to, float volume, int color) {}

    private static final List<Splash> SPLASHES = new ArrayList<>();
    private static final Map<Integer, Integer> COLORS = new HashMap<>();
    static final Map<Integer, Stain> STAINS = new HashMap<>();
    private static List<Fall> falling = List.of();
    /** Which drops hit something since the last tick, as Rust wants them. */
    private static final FloatArrayList HITS = new FloatArrayList();
    private static final ByteBuffer OUT = Engine.buffer(ROOM);
    private static ByteBuffer in = Engine.buffer(2048);
    /** Rust counts from here, because its numbers are small. */
    private static Vec3 origin = Vec3.ZERO;
    private static int ticks;
    static double micros;
    static int drops;

    static void clear() {
        Scratches.ALL.clear();
        STAINS.clear();
        SPLASHES.clear();
        COLORS.clear();
        HITS.clear();
        falling = List.of();
        NativeEngine.bloodClear();
    }

    // --- Where wounds are -----------------------------------------------------------

    /** Where a wound is and which way it opens, seen from the origin; null if nobody knows. */
    private static Vector3f[] place(LivingEntity body, String region) {
        String part = Works.partOf(region);
        var mark = Marks.of(body).stream().filter(m -> m.region().equals(region) && m.peak() > 0 && m.kind() > 0).findFirst().orElse(null);
        Vector3f at, out;
        if (mark == null) {
            var spot = Works.spot(Actions.Kind.BANDAGE, region, false);
            at = new Vector3f(spot.at());
            out = new Vector3f(spot.out());
        } else {
            var on = onPart(mark, part);
            at = on[0];
            out = on[1];
        }
        var lies = Ragdolls.of(body);
        // Other creatures may have parts of the same name, but not the same size.
        Matrix4f there = !Marks.USUAL.contains(region) ? null : lies != null ? lies.on(part, at.y, origin, 1) : Skin.where(body, part, at.y, origin);
        if (there != null) return new Vector3f[] {there.transformPosition(at), there.transformDirection(out).normalize()};
        // Some other creature: about as high as people have it, in front.
        double yaw = Math.toRadians(body.yBodyRot), wide = lies == null ? body.getBbWidth() * 0.45 : 0;
        var ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 middle = lies == null ? body.position().add(0, body.getBbHeight() * Bodies.height(region), 0) : lies.position();
        return new Vector3f[] {middle.add(ahead.scale(wide)).subtract(origin).toVector3f(), ahead.toVector3f()};
    }

    /** Where a mark is on its part, and which way it opens, in the pixels of the part. */
    static Vector3f[] onPart(Marks.Mark mark, String part) {
        float[] b = BOXES.get(part);
        Vec3 s = mark.spot();
        var at = new Vector3f(b[0] + (float) s.x * b[3], b[1] + (1 - (float) s.y) * b[4], b[2] + (1 - (float) s.z) * b[5]);
        // The nearest of the four sides, as in native/wounds/src/skin.rs.
        float side = Math.min((float) s.x, 1 - (float) s.x) * b[3], front = Math.min((float) s.z, 1 - (float) s.z) * b[5];
        return new Vector3f[] {at, side < front ? new Vector3f(s.x < 0.5 ? -1 : 1, 0, 0) : new Vector3f(0, 0, s.z < 0.5 ? 1 : -1)};
    }

    /** First corner and size of the parts of a person, in pixels. */
    static final Map<String, float[]> BOXES = Map.of("head", new float[] {-4, -8, -4, 8, 8, 8}, "body", new float[] {-4, 0, -2, 8, 12, 4},
            "left_arm", new float[] {-1, -2, -2, 4, 12, 4}, "right_arm", new float[] {-3, -2, -2, 4, 12, 4},
            "left_leg", new float[] {-2, 0, -2, 4, 12, 4}, "right_leg", new float[] {-2, 0, -2, 4, 12, 4});

    /** What every bleeding region of a body gives; returns how many. */
    private static int wounds(LivingEntity body, FloatArrayList input) {
        var state = Injuries.of(body);
        if (state.isEmpty() || body.isInWater()) return 0;
        Map<String, float[]> open = new HashMap<>();
        for (var e : state.entrySet()) {
            String key = e.getKey();
            if (key.endsWith(".bleed")) open.computeIfAbsent(key.substring(0, key.length() - 6), r -> new float[2])[0] = e.getValue();
            else if (key.startsWith("artery_") && !key.endsWith(Anatomy.LASTING)) open.computeIfAbsent(artery(key), r -> new float[2])[1] = e.getValue();
        }
        int count = 0;
        boolean pressed = Vitals.pressing(body), alive = body.isAlive();
        for (var e : open.entrySet()) {
            String region = e.getKey();
            float[] flows = e.getValue();
            var place = flows[0] < 0.05f && flows[1] < 0.02f ? null : place(body, region);
            if (place == null) continue;
            input.add(body.getId() * 16 + Math.floorMod(region.hashCode(), 16));
            for (var v : place) input.addAll(FloatArrayList.of(v.x, v.y, v.z));
            input.addAll(FloatArrayList.of((float) (body.getX() - body.xo) * 20, (float) Math.max(-1, body.getY() - body.yo) * 20, (float) (body.getZ() - body.zo) * 20, flows[0], flows[1],
                    of(state, region + ".lost"), of(state, region + ".stuck"), of(state, region + ".bandage"), pressed ? 1 : 0, of(state, "vital.blood"), of(state, "vital.pulse"),
                    alive ? 1 : 0, COLORS.getOrDefault(body.getId(), Splash.RED)));
            count++;
        }
        return count;
    }

    private static float of(Map<String, Float> state, String key) {
        return state.getOrDefault(key, 0f);
    }

    /** The region an artery is in: artery_thigh_left is in left_thigh. */
    private static String artery(String key) {
        String[] words = key.split("_");
        return words.length < 3 ? words[1] : words[2] + "_" + (words[1].equals("arm") ? "upper_arm" : words[1]);
    }

    // --- Time ----------------------------------------------------------------------

    private static boolean toldBad;

    static void tick(Minecraft mc) {
        long start = System.nanoTime();
        float much = ClientConfig.BLOOD.get() / 100f;
        // Resting: drops, stains and new splashes wait.
        if (much > 0 && !Engine.Part.BLOOD.ready()) return;
        if (much == 0) {
            STAINS.clear();
            SPLASHES.clear();
            HITS.clear();
            falling = List.of();
            return;
        }
        Vec3 eyes = mc.gameRenderer.getMainCamera().getPosition();
        if (eyes.distanceTo(origin) > 2000) {
            clear();
            origin = Vec3.atLowerCornerOf(BlockPos.containing(eyes));
        }
        var input = FloatArrayList.of(much, ClientConfig.stains(), 0, SPLASHES.size(), HITS.size() / 5f, 0);
        List<LivingEntity> bodies = new ArrayList<>();
        int near = Cost.BLOOD.pick(NEAR, 28, 20, 14), most = Cost.BLOOD.pick(BODIES, 16, 10, 6);
        for (var e : mc.level.entitiesForRendering()) if (e instanceof LivingEntity l && Ragdolls.of(l) == null && l.distanceToSqr(eyes) < near * near) bodies.add(l);
        for (var r : Ragdolls.ALL) if (r.position().distanceToSqr(eyes) < near * near) bodies.add(r.entity);
        int wounds = 0, bleeding = 0;
        for (var body : bodies) {
            prints(body);
            int count = bleeding < most ? wounds(body, input) : 0;
            wounds += count;
            if (count > 0) bleeding++;
        }
        input.set(2, wounds);
        for (var s : SPLASHES) {
            var at = new Vec3(s.at()).subtract(origin).toVector3f();
            input.addAll(FloatArrayList.of(at.x, at.y, at.z, s.way().x, s.way().y, s.way().z, s.volume(), s.color()));
        }
        input.addAll(HITS);
        input.set(5, weather(mc.level, input));
        // One number that is none would make Rust refuse the whole tick: it is told, and made nothing.
        for (int i = 0; i < input.size(); i++) if (!Float.isFinite(input.getFloat(i))) {
            if (!toldBad) RealHumanCraft.LOG.warn("Blood was to be given something that is no number, at {} of {} ({} wounds, {} splashes, {} hits); it is taken as 0", i, input.size(), wounds, SPLASHES.size(), HITS.size() / 5);
            toldBad = true;
            input.set(i, 0);
        }
        if (in.capacity() < input.size() * 4) in = Engine.buffer(input.size() * 2);
        in.asFloatBuffer().put(input.elements(), 0, input.size());
        PerfLog.doing(Engine.Part.BLOOD, "a tick with " + wounds + " wounds, " + SPLASHES.size() + " splashes and " + HITS.size() / 5 + " drops landing, " + input.size() + " numbers", null);
        int written = NativeEngine.bloodTick(in, input.size(), OUT, ROOM);
        if (written < 0) {
            Engine.Part.BLOOD.failed(written);
            return;
        }
        SPLASHES.clear();
        HITS.clear();
        float[] result = new float[written];
        OUT.asFloatBuffer().get(result);
        int at = 1 + (drops = (int) result[0]) * DROP;
        fall(mc.level, result);
        for (int i = 0; i < (int) result[at]; i++) stain(mc.level, result, at + 1 + i * STAIN);
        ticks++;
        micros += ((System.nanoTime() - start) / 1000.0 - micros) * 0.05;
    }

    /** Finds out what each drop hits on its way. */
    private static void fall(Level level, float[] result) {
        List<Fall> now = new ArrayList<>(drops);
        for (int i = 0, at = 1; i < drops; i++, at += DROP) {
            Vec3 to = origin.add(result[at], result[at + 1], result[at + 2]), from = to.subtract(result[at + 3] / 20.0, result[at + 4] / 20.0, result[at + 5] / 20.0);
            var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
            if (hit.getType() == HitResult.Type.BLOCK) {
                to = hit.getLocation();
                boolean stays = level.getFluidState(hit.getBlockPos()).isEmpty();
                HITS.addAll(FloatArrayList.of(i, (float) (to.x - origin.x), (float) (to.y - origin.y), (float) (to.z - origin.z), stays ? hit.getDirection().get3DDataValue() : -1));
            }
            now.add(new Fall(from.subtract(origin).toVector3f(), to.subtract(origin).toVector3f(), result[at + 6], (int) result[at + 7]));
        }
        falling = now;
    }

    private static void stain(Level level, float[] r, int at) {
        int id = (int) r[at];
        if (r[at + 8] >= 1) {
            STAINS.remove(id);
            return;
        }
        var s = STAINS.computeIfAbsent(id, i -> new Stain());
        s.at.set(r[at + 1], r[at + 2], r[at + 3]);
        s.face = Direction.from3DDataValue((int) r[at + 4]);
        s.radius = r[at + 5];
        s.run = r[at + 6];
        s.dry = r[at + 7];
        s.faded = r[at + 8];
        s.seed = (int) r[at + 9];
        s.color = (int) r[at + 10];
        cut(level, s);
    }

    /** Looks at a twentieth of all stains: rain, water, changed light, and blocks that are gone. Returns how many get washed. */
    private static int weather(Level level, FloatArrayList input) {
        int count = 0;
        for (var e : STAINS.entrySet()) {
            if ((e.getKey() + ticks) % 20 != 0) continue;
            var s = e.getValue();
            cut(level, s);
            var pos = BlockPos.containing(world(s).add(Vec3.atLowerCornerOf(s.face.getNormal()).scale(0.05)));
            float gone = s.pieces.isEmpty() ? 1 : !level.getFluidState(pos).isEmpty() ? WATER : level.isRainingAt(pos) ? RAIN : 0;
            if (gone == 0) continue;
            input.addAll(FloatArrayList.of(e.getKey(), gone));
            count++;
        }
        return count;
    }

    private static Vec3 world(Stain s) {
        return origin.add(s.at.x, s.at.y, s.at.z);
    }

    // --- Shape ----------------------------------------------------------------------

    /** Cuts a stain into one piece for each block it lies on, so that nothing hangs over an edge. */
    private static void cut(Level level, Stain s) {
        List<float[]> pieces = new ArrayList<>();
        Vec3 at = world(s);
        // Two ways across the surface; on a wall the second is down.
        var normal = s.face.getAxis();
        var first = normal == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        var second = normal == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
        boolean pool = s.radius > 0.1f;
        double half = s.radius / (pool ? POOL : SPOT), low1 = at.get(first) - half, high1 = at.get(first) + half, low2 = at.get(second) - half - s.run, high2 = at.get(second) + half;
        double plane = at.get(normal);
        int out = s.face.getAxisDirection().getStep(), behind = Mth.floor(plane - out * 0.01);
        for (int a = Mth.floor(low1); a <= Mth.floor(high1); a++) {
            for (int b = Mth.floor(low2); b <= Mth.floor(high2); b++) {
                var pos = normal == Direction.Axis.X ? new BlockPos(behind, b, a) : normal == Direction.Axis.Y ? new BlockPos(a, behind, b) : new BlockPos(a, b, behind);
                if (level.getBlockState(pos.relative(s.face)).isSolidRender(level, pos.relative(s.face))) continue;
                for (AABB box : level.getBlockState(pos).getCollisionShape(level, pos).toAabbs()) {
                    if (Math.abs((out > 0 ? box.max(normal) : box.min(normal)) + pos.get(normal) - plane) > 0.02) continue;
                    double from1 = Math.max(low1, a + box.min(first)), to1 = Math.min(high1, a + box.max(first)), from2 = Math.max(low2, b + box.min(second)), to2 = Math.min(high2, b + box.max(second));
                    if (from1 >= to1 || from2 >= to2) continue;
                    pieces.add(piece(s, pool, normal, first, second, plane + out * 0.002, from1, to1, from2, to2, low1, high1, low2, high2));
                }
            }
        }
        s.pieces = pieces;
        var pos = BlockPos.containing(at.add(Vec3.atLowerCornerOf(s.face.getNormal()).scale(0.05)));
        var dimension = level.dimensionType();
        s.light = Math.max(LightTexture.getBrightness(dimension, level.getBrightness(LightLayer.BLOCK, pos)), LightTexture.getBrightness(dimension, level.getBrightness(LightLayer.SKY, pos))
                * (level instanceof net.minecraft.client.multiplayer.ClientLevel c ? c.getSkyDarken(1) : 1));
    }

    private static float[] piece(Stain s, boolean pool, Direction.Axis normal, Direction.Axis first, Direction.Axis second, double plane, double from1, double to1, double from2, double to2,
            double low1, double high1, double low2, double high2) {
        float[] out = new float[20];
        double[][] corners = {{from1, from2}, {to1, from2}, {to1, to2}, {from1, to2}};
        // Seen from the front, corners go around to the left.
        boolean turned = s.face.getAxisDirection() == Direction.AxisDirection.POSITIVE == (normal != Direction.Axis.Z);
        int tile = pool ? SPOTS : s.seed % SPOTS;
        for (int i = 0; i < 4; i++) {
            double[] c = corners[turned ? 3 - i : i];
            var p = new Vector3f().setComponent(normal.ordinal(), (float) (plane - origin.get(normal))).setComponent(first.ordinal(), (float) (c[0] - origin.get(first)))
                    .setComponent(second.ordinal(), (float) (c[1] - origin.get(second)));
            float u = (float) ((c[0] - low1) / (high1 - low1)), v = (float) ((c[1] - low2) / (high2 - low2));
            // No two look the same way.
            if ((s.seed & 1) > 0) u = 1 - u;
            if ((s.seed & 2) > 0) v = 1 - v;
            if ((s.seed & 4) > 0 && s.run == 0) {
                float w = u;
                u = v;
                v = w;
            }
            System.arraycopy(new float[] {p.x, p.y, p.z, (tile + u) / (SPOTS + 1), v}, 0, out, i * 5, 5);
        }
        return out;
    }

    // --- Drawing ---------------------------------------------------------------------

    static void draw(Minecraft mc, PoseStack pose, Camera camera, float partial) {
        if (STAINS.isEmpty() && falling.isEmpty() && Flies.AROUND.isEmpty() && Scratches.ALL.isEmpty()) return;
        var buffers = mc.renderBuffers().bufferSource();
        var type = RenderType.entityShadow(PICTURE);
        var out = buffers.getBuffer(type);
        var eyes = camera.getPosition().subtract(origin).toVector3f();
        int seen = Cost.DRAW_BLOOD.pick(SEEN, 44, 32, 24);
        pose.pushPose();
        pose.translate(-eyes.x, -eyes.y, -eyes.z);
        var last = pose.last();
        for (var s : STAINS.values()) {
            if (s.at.distanceSquared(eyes) > seen * seen) continue;
            int color = shade(s.color, s.dry, s.light, (0.93f - 0.2f * s.dry) * (1 - s.faded));
            for (float[] p : s.pieces) for (int i = 0; i < 20; i += 5) corner(out, last, p[i], p[i + 1], p[i + 2], p[i + 3], p[i + 4], color);
        }
        for (var d : falling) {
            var at = new Vector3f(d.from).lerp(d.to, partial);
            var pos = BlockPos.containing(origin.add(at.x, at.y, at.z));
            float light = Math.max(0.15f, LightTexture.getBrightness(mc.level.dimensionType(), mc.level.getMaxLocalRawBrightness(pos)));
            // A little box that its own speed draws out.
            var way = new Vector3f(d.to).sub(d.from);
            float size = 0.008f + 0.006f * (float) Math.cbrt(d.volume), long_ = Math.min(size + way.length() * 0.35f, 0.12f);
            var along = way.length() < 1e-3f ? new Vector3f(0, 1, 0) : way.normalize();
            var side = along.orthogonalize(new Vector3f(Math.abs(along.y) < 0.9f ? 0 : 1, Math.abs(along.y) < 0.9f ? 1 : 0, 0), new Vector3f()).normalize(size);
            var up = along.cross(side, new Vector3f()).normalize(size);
            along.mul(long_);
            // The middle of the pool is all blood.
            float u = (SPOTS + 0.5f) / (SPOTS + 1);
            for (int face = 0; face < 6; face++) {
                // Two faces across each of its three ways; the ones seen from above are lighter.
                var axes = new Vector3f[] {side, up, along};
                Vector3f n = axes[face / 2], a = axes[(face / 2 + 1) % 3], b = axes[(face / 2 + 2) % 3];
                float out1 = face % 2 == 0 ? 1 : -1;
                int color = shade(d.color, 0, light * (n.y * out1 > 0 ? 1 : 0.7f), 1);
                for (int k = 0; k < 4; k++) {
                    float s = k == 1 || k == 2 ? 1 : -1, t = k < 2 ? -1 : 1;
                    corner(out, last, at.x + n.x * out1 + a.x * s + b.x * t, at.y + n.y * out1 + a.y * s + b.y * t, at.z + n.z * out1 + a.z * s + b.z * t, u, 0.5f, color);
                }
            }
        }
        Scratches.draw(mc.level, last, out, origin, (SPOTS + 0.5f) / (SPOTS + 1));
        float time = (mc.level.getGameTime() % 24000 + partial) / 20f;
        for (var body : Flies.AROUND) {
            var at = body.getPosition(partial).subtract(origin);
            float rot = Vitals.get(body, Rot.ROT);
            for (int i = 0; i < 2 + rot * 8; i++) {
                float a = time * (2.3f + 0.4f * i) + i * 2.1f, b = time * (3.7f - 0.2f * i) + i;
                box(out, last, (float) at.x + 0.45f * Mth.cos(a), (float) at.y + 0.75f + 0.25f * Mth.sin(b), (float) at.z + 0.45f * Mth.sin(a * 0.8f), 0.022f);
            }
        }
        pose.popPose();
        buffers.endBatch(type);
    }

    /** A black speck with three sides, seen from above and two ways. */
    private static void box(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float r) {
        float u = (SPOTS + 0.5f) / (SPOTS + 1);
        for (int face = 0; face < 3; face++) {
            for (int k = 0; k < 4; k++) {
                float s = k == 1 || k == 2 ? r : -r, t = k < 2 ? -r : r;
                corner(out, pose, x + (face == 0 ? 0 : s), y + (face == 0 ? s : face == 1 ? 0 : t), z + (face == 2 ? 0 : t), u, 0.5f, 0xFF101010);
            }
        }
    }

    private static void corner(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    /** Dry blood is dark and brown. */
    private static int shade(int color, float dry, float light, float alpha) {
        float r = (color >> 16 & 255) / 255f, g = (color >> 8 & 255) / 255f, b = (color & 255) / 255f;
        float bright = Mth.lerp(dry, 1, 0.42f) * light;
        return Mth.floor(alpha * 255) << 24 | channel(r * bright) << 16 | channel((g + 0.05f * dry) * bright) << 8 | channel((b + 0.02f * dry) * bright);
    }

    private static int channel(float x) {
        return Mth.clamp((int) (x * 255), 0, 255);
    }

    /** The mist of much blood at once, from Minecraft's own particles. */
    private static void dust(Level level, Splash s) {
        var stuff = new DustParticleOptions(new Vector3f((s.color() >> 16 & 255) / 255f, (s.color() >> 8 & 255) / 255f, (s.color() & 255) / 255f), 1);
        for (int i = 0; i < Math.min(12, 2 + s.volume()); i++) level.addParticle(stuff, s.at().x, s.at().y, s.at().z, s.way().x / 20, s.way().y / 20, s.way().z / 20);
    }

    private Blood() {}
}
