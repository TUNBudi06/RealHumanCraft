package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One dead or unconscious creature on the client: what Rust simulates, tied to the model parts that show it. */
final class Ragdoll {
    /** A model part tied to a body. {@code lower} is the body after the bend, or -1. */
    static final class Piece {
        final int body, lower;
        final float cut;
        final Matrix4f offset = new Matrix4f(), lowerOffset = new Matrix4f();
        /** Soft bodies: from part coordinates to 0..1 between the corner weights. */
        Matrix4f lattice;

        Piece(int body, int lower, float cut) {
            this.body = body;
            this.lower = lower;
            this.cut = cut;
        }

        boolean isSoft() {
            return lattice != null;
        }

        boolean isWhole() {
            return lattice == null && lower < 0;
        }

        /** In model units. */
        float cut() {
            return cut;
        }
    }

    private static final class Slot {
        final List<Piece> pieces = new ArrayList<>();
        int next;
    }

    static final VertexConsumer NOWHERE = new VertexConsumer() {
        public VertexConsumer addVertex(float x, float y, float z) { return this; }
        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        public VertexConsumer setUv(float u, float v) { return this; }
        public VertexConsumer setUv1(int u, int v) { return this; }
        public VertexConsumer setUv2(int u, int v) { return this; }
        public VertexConsumer setNormal(float x, float y, float z) { return this; }
    };

    final LivingEntity entity;
    final Vec3 origin;
    int id;
    int age;
    /** Ticks since the owner woke up, and how many it takes to become the standing model again. */
    int risen;
    static final int RISING = 20;
    /** Least share of a part on either side of a joint, and the degrees something turns that hangs by its skin. */
    private static final float SHORTEST = 0.12f;
    private static final float[] LOOSE = {-120, -60, -80, 120, 60, 80};
    boolean asleep;
    /** Why it lies there, and the ticks its muscles have worked. */
    DeathPayload how;
    int acting;
    /** Ticks since the entity itself disappeared. */
    int gone;
    final Orders orders = new Orders();
    /** Where the server has it, and the ticks it has been pulled there. */
    Vec3 goal;
    int pulled;
    /** Where blocks matter next tick, relative to {@link #origin}. */
    AABB reach;

    /** Around where its parts are, in the world; null before the first step. */
    AABB extent() {
        if (now == null || now.length < 7) return null;
        AABB box = null;
        for (int b = 0; b < now.length / 7; b++) {
            var part = AABB.ofSize(origin.add(now[b * 7], now[b * 7 + 1], now[b * 7 + 2]), 0.4, 0.4, 0.4);
            box = box == null ? part : box.minmax(part);
        }
        return box;
    }

    private final Map<ModelPart, Slot> slots = new IdentityHashMap<>();
    private final Map<String, Slot> names = new HashMap<>();
    /** Position and rotation of each body: x y z, qx qy qz qw. */
    private float[] before, now;
    private Matrix4f[] frame;
    private Matrix4f rootStart;
    private int head = -1;
    private boolean soft;

    // Only set while drawing.
    private final Matrix4f view = new Matrix4f();
    private boolean hideHead;

    private Ragdoll(LivingEntity entity) {
        this.entity = entity;
        this.origin = entity.position();
        this.reach = entity.getBoundingBox().move(origin.reverse()).inflate(1.5);
    }

    /** Returns null if Rust can't make a body from this creature. {@code owner} is the ragdoll it came off, if any. */
    static Ragdoll create(LivingEntity entity, DeathPayload death, Vec3 topple, Skeleton skeleton, Ragdoll owner) {
        var r = new Ragdoll(entity);
        r.how = death;
        var found = findParts(entity, 1);
        var neutral = findNeutral(entity, found);
        if (owner != null) found.parts.replaceAll(f -> new PartPoser.Found(f.part(), owner.pose(f, r.origin), f.ancestor()));
        int count = Math.max(1, found.parts.size());

        var in = new FloatArrayList();
        float width = entity.getBbWidth(), height = entity.getBbHeight();
        in.addAll(FloatArrayList.of(count, width, height, (skeleton.loose() ? 1 : 0) + (skeleton.soft() ? 2 : 0)));
        add(in, death.manner() == DeathPayload.Manner.TRIP ? death.velocity().scale(1.15) : death.velocity());
        in.add(death.kind());
        add(in, death.origin().subtract(r.origin));
        add(in, death.direction());
        in.add(death.damage());
        in.add(indexOf(found.parts, skeleton.root()));
        add(in, topple);
        float[] cuts = new float[count];
        if (found.parts.isEmpty()) {
            // Drawn by something other than ModelParts: the whole creature topples as one piece.
            addPart(in, new Matrix4f(), new Matrix4f(), new Vector3f(-width / 2, 0, -width / 2), new Vector3f(width / 2, height, width / 2), -1, -1, null, 0);
        }
        for (int i = 0; i < found.parts.size(); i++) {
            var f = found.parts.get(i);
            Vector3f min = new Vector3f(Float.MAX_VALUE), max = new Vector3f(-Float.MAX_VALUE);
            for (var c : f.part().cubes) {
                min.min(new Vector3f(c.minX, c.minY, c.minZ));
                max.max(new Vector3f(c.maxX, c.maxY, c.maxZ));
            }
            var spec = skeleton.part(name(f.part()));
            int parent = spec == null ? -1 : indexOf(found.parts, spec.parent());
            if (spec != null && spec.bend() != null) {
                // Where the whole part would bend; what is left of it may not reach that far.
                var left = Limbs.leftOf(f.part());
                var box = left == null ? null : Limbs.box(f.part());
                float top = box == null ? min.y : box.minY, high = (box == null ? max.y : box.maxY) - top;
                if (left != null) max.y = top + high * left.to();
                boolean hangs = left != null && left.hang() > 0;
                float at = (top + high * (hangs ? left.hang() : spec.bend().at()) - min.y) / (max.y - min.y);
                boolean bends = at > SHORTEST && at < 1 - SHORTEST;
                spec = spec.bent(bends ? new Skeleton.Bend(at, hangs ? LOOSE : spec.bend().limits()) : null);
                if (bends) cuts[i] = min.y + (max.y - min.y) * at;
            }
            addPart(in, f.pose(), neutral.get(i), min.div(16), max.div(16), f.ancestor(), parent, spec, Orders.role(name(f.part())));
        }

        float[] out = RagdollWorld.CLIENT.add(in, 1 + count + 48 * 7);
        if (out == null) return null;
        r.id = (int) out[0];
        int bodies = (int) out[1];
        r.now = new float[bodies * 7];
        System.arraycopy(out, 2 + count, r.now, 0, bodies * 7);
        r.before = r.now.clone();
        r.frame = new Matrix4f[bodies];
        for (int b = 0; b < bodies; b++) r.frame[b] = new Matrix4f();
        r.soft = skeleton.soft();
        r.pose(1);
        r.rootStart = r.rootFrame().invert();
        // Clothes bend where the limb under them does.
        float[] bends = new float[bodies];
        for (int i = 0; i < count; i++) if (cuts[i] != 0) bends[(int) out[2 + i]] = cuts[i];
        for (int i = 0; i < found.parts.size(); i++) {
            int body = (int) out[2 + i];
            boolean cloth = cuts[i] == 0 && bends[body] != 0 && over(found.parts, i, body, out, cuts);
            r.tie(found.parts.get(i), body, cloth ? bends[body] : cuts[i]);
        }
        var head = r.names.get("head");
        if (head != null) r.head = head.pieces.getFirst().body;
        return r;
    }

    /** Where this body has the part that another one lost. */
    private Matrix4f pose(PartPoser.Found f, Vec3 from) {
        Slot slot = names.get(name(f.part()));
        if (slot == null || soft) return f.pose();
        pose(1);
        Piece piece = slot.pieces.getFirst();
        var left = Limbs.leftOf(f.part());
        var box = Limbs.box(f.part());
        boolean second = piece.lower >= 0 && left != null && box != null && box.minY + (box.maxY - box.minY) * left.from() >= piece.cut - 0.01f;
        Vec3 way = origin.subtract(from);
        return new Matrix4f().translation((float) way.x, (float) way.y, (float) way.z).mul(frame[second ? piece.lower : piece.body]).mul(second ? piece.lowerOffset : piece.offset);
    }

    /** Whether a part lies exactly where the bent one with the same body is, as a sleeve does. */
    private static boolean over(List<PartPoser.Found> parts, int i, int body, float[] out, float[] cuts) {
        return IntStream.range(0, cuts.length).anyMatch(k -> cuts[k] != 0 && (int) out[2 + k] == body && parts.get(k).pose().equals(parts.get(i).pose(), 1e-3f));
    }

    /** The body that shows a region of the anatomy, or -1. */
    int bodyOf(String region) {
        var slot = names.get(Works.partOf(region));
        if (slot == null) return -1;
        var piece = slot.pieces.getFirst();
        return piece.lower >= 0 && (region.contains("forearm") || region.contains("shin") || region.equals("belly")) ? piece.lower : piece.body;
    }

    private void tie(PartPoser.Found f, int body, float cut) {
        boolean bent = cut != 0 && body + 1 < frame.length;
        var piece = new Piece(body, bent ? body + 1 : -1, cut);
        if (soft) {
            Vector3f o = corner(now, 0), x = corner(now, 1).sub(o), y = corner(now, 2).sub(o), z = corner(now, 4).sub(o);
            piece.lattice = new Matrix4f(new Matrix3f(x, y, z)).setTranslation(o).invert().mul(f.pose());
        } else {
            frame[body].invert(piece.offset).mul(f.pose());
            if (bent) frame[body + 1].invert(piece.lowerOffset).mul(f.pose());
        }
        slots.computeIfAbsent(f.part(), k -> new Slot()).pieces.add(piece);
        if (!name(f.part()).isEmpty()) names.putIfAbsent(name(f.part()), slots.get(f.part()));
    }

    // --- Reading the model --------------------------------------------------

    /** True once the game can draw creatures: it has a camera. */
    static boolean drawable() {
        return Minecraft.getInstance().getEntityRenderDispatcher().camera != null;
    }

    static PartPoser.Capture findParts(LivingEntity entity, float partial) {
        return findParts(entity, partial, new PoseStack());
    }

    /** As the creature is drawn at {@code pose}, which the body screen uses to pick with the mouse. */
    static PartPoser.Capture findParts(LivingEntity entity, float partial, PoseStack pose) {
        // Before the first frame the game has no camera, and drawing a creature asks it how far away it is.
        if (!drawable()) return new PartPoser.Capture();
        var renderer = renderer(entity);
        Vec3 shift = renderer.getRenderOffset(entity, partial);
        pose.translate(shift.x, shift.y, shift.z);
        MultiBufferSource nowhere = type -> NOWHERE;
        // Armour, wool and held items follow the parts below them, so only the creature itself counts.
        var layers = renderer instanceof LivingEntityRenderer<?, ?> l ? layers(l) : new ArrayList<>();
        var kept = new ArrayList<>(layers);
        layers.clear();
        int dragonDeath = entity instanceof EnderDragon d ? d.dragonDeathTime : 0;
        if (entity instanceof EnderDragon d) d.dragonDeathTime = 0;
        try {
            return PartPoser.capture(() -> asAlive(entity, () -> renderer.render(entity, entity.getYRot(), partial, pose, nowhere, LightTexture.FULL_BRIGHT)));
        } finally {
            layers.addAll(kept);
            if (entity instanceof EnderDragon d) d.dragonDeathTime = dragonDeath;
        }
    }

    /** The same parts in the model's rest pose, which joint limits are measured from. */
    private static List<Matrix4f> findNeutral(LivingEntity entity, PartPoser.Capture found) {
        var fallback = found.parts.stream().map(PartPoser.Found::pose).toList();
        if (!(renderer(entity) instanceof LivingEntityRenderer<?, ?> living)) return fallback;
        record Saved(PartPose pose, float x, float y, float z) {}
        Map<ModelPart, Saved> saved = new IdentityHashMap<>();
        for (var p : found.visited) {
            saved.put(p, new Saved(p.storePose(), p.xScale, p.yScale, p.zScale));
            p.resetPose();
        }
        try {
            var rest = PartPoser.capture(() -> living.getModel().renderToBuffer(new PoseStack(), NOWHERE, 0, 0, -1)).parts;
            return rest.size() == found.parts.size() ? rest.stream().map(PartPoser.Found::pose).toList() : fallback;
        } finally {
            saved.forEach((p, s) -> {
                p.loadPose(s.pose);
                p.xScale = s.x;
                p.yScale = s.y;
                p.zScale = s.z;
            });
        }
    }

    /** Every part where it is on a body that just stands there with its arms down, as Rust sees it. */
    static List<PartPoser.Found> standing(LivingEntity entity) {
        var found = findParts(entity, 1);
        if (found.parts.isEmpty() || !(renderer(entity) instanceof LivingEntityRenderer<?, ?> living)) return found.parts;
        var now = PartPoser.capture(() -> living.getModel().renderToBuffer(new PoseStack(), NOWHERE, 0, 0, -1)).parts;
        var rest = findNeutral(entity, found);
        if (now.size() != rest.size()) return found.parts;
        // From the model's space to the world's. Animations may lean a player, so theirs is worked out instead.
        var base = entity instanceof Player
                ? new Matrix4f().rotateY((float) Math.toRadians(180 - entity.yBodyRot)).scale(0.9375f).scale(-1, -1, 1).translate(0, -1.501f, 0)
                : new Matrix4f(found.parts.getFirst().pose()).mul(new Matrix4f(now.getFirst().pose()).invert());
        return IntStream.range(0, rest.size()).mapToObj(i -> new PartPoser.Found(found.parts.get(i).part(), new Matrix4f(base).mul(rest.get(i)), -1)).toList();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> layers(LivingEntityRenderer<?, ?> renderer) {
        return (List<Object>) (List<?>) renderer.layers;
    }

    @SuppressWarnings("unchecked")
    private static EntityRenderer<LivingEntity> renderer(LivingEntity entity) {
        return (EntityRenderer<LivingEntity>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
    }

    /** Without the vanilla topple and the red tint. */
    private static void asAlive(LivingEntity entity, Runnable work) {
        int death = entity.deathTime, hurt = entity.hurtTime;
        entity.deathTime = entity.hurtTime = 0;
        try {
            work.run();
        } finally {
            entity.deathTime = death;
            entity.hurtTime = hurt;
        }
    }

    private static String name(ModelPart part) {
        return ((PartPoser.Named) (Object) part).rhc$name();
    }

    private static int indexOf(List<PartPoser.Found> parts, String name) {
        for (int i = 0; i < parts.size(); i++) if (name(parts.get(i).part()).equals(name)) return i;
        return -1;
    }

    /** Layout: PART in native/ragdoll/src/rig.rs. */
    private static void addPart(FloatArrayList in, Matrix4f pose, Matrix4f neutral, Vector3f min, Vector3f max, int ancestor, int parent, Skeleton.Part spec, int role) {
        for (int c = 0; c < 4; c++) for (int r = 0; r < 3; r++) in.add(pose.get(c, r));
        for (int c = 0; c < 3; c++) for (int r = 0; r < 3; r++) in.add(neutral.get(c, r));
        in.addAll(FloatArrayList.of(min.x, min.y, min.z, max.x, max.y, max.z, ancestor, parent));
        if (spec == null) {
            in.add(0);
            in.add(role);
            in.addAll(FloatArrayList.wrap(new float[13]));
            return;
        }
        in.add(spec.mass());
        in.add(1 + (spec.rigid() ? 2 : 0) + (spec.limits() != null ? 4 : 0) + role);
        addLimits(in, spec.limits());
        in.add(spec.bend() == null ? 0 : spec.bend().at());
        addLimits(in, spec.bend() == null ? null : spec.bend().limits());
    }

    private static void addLimits(FloatArrayList in, float[] limits) {
        in.addAll(FloatArrayList.wrap(limits == null ? new float[6] : limits));
    }

    private static void add(FloatArrayList in, Vec3 v) {
        in.addAll(FloatArrayList.of((float) v.x, (float) v.y, (float) v.z));
    }

    // --- Following Rust -----------------------------------------------------

    /** Takes the new places from {@code out}, starting at {@code at}. */
    void update(float[] out, int at) {
        System.arraycopy(now, 0, before, 0, now.length);
        System.arraycopy(out, at, now, 0, now.length);
    }

    int bodies() {
        return frame.length;
    }

    Vec3 position() {
        return origin.add(now[0], now[1], now[2]);
    }

    /** Lowest point any body centre reached. */
    float lowest() {
        float y = Float.MAX_VALUE;
        for (int b = 0; b < frame.length; b++) y = Math.min(y, now[b * 7 + 1]);
        return y;
    }

    private void pose(float partial) {
        for (int b = 0; b < frame.length; b++) {
            int i = b * 7;
            var p = new Vector3f(before[i], before[i + 1], before[i + 2]).lerp(new Vector3f(now[i], now[i + 1], now[i + 2]), partial);
            var q = new Quaternionf(before[i + 3], before[i + 4], before[i + 5], before[i + 6])
                    .nlerp(new Quaternionf(now[i + 3], now[i + 4], now[i + 5], now[i + 6]), partial);
            frame[b].translationRotate(p, q);
        }
        if (Works.pulled(entity) instanceof Works.Pull pull) pull(pull);
        if (risen > 0) rise(partial);
    }

    /** Someone who saws draws an arm out from the trunk, or a leg from the other, and it sags when the saw is nearly through. */
    private void pull(Works.Pull pull) {
        if (pull.part().equals("head")) {
            tuck(pull.out());
            return;
        }
        Slot limb = names.get(pull.part()), trunk = names.get("body");
        if (limb == null || trunk == null || soft || pull.out() + pull.sag() == 0) return;
        Piece piece = limb.pieces.getFirst(), chest = trunk.pieces.getFirst();
        var place = new Matrix4f(frame[piece.body]).mul(piece.offset);
        var joint = place.transformPosition(new Vector3f());
        var down = place.transformDirection(new Vector3f(0, 1, 0)).normalize();
        var upper = new Matrix4f(frame[chest.body]).mul(chest.offset);
        var spine = upper.transformDirection(new Vector3f(0, 1, 0)).normalize();
        var out = new Vector3f(joint).sub(upper.transformPosition(new Vector3f(0, 6 / 16f, 0)));
        out.sub(spine.mul(spine.dot(out))).y = 0;
        if (out.lengthSquared() < 1e-6f) return;
        out.normalize();
        // Away from whoever saws, it would go out of reach.
        Vec3 helper = pull.helper().subtract(origin);
        float much = (pull.part().endsWith("arm") ? 0.75f : 0.3f) * (out.x * (helper.x - joint.x) + out.z * (helper.z - joint.z) > 0 ? 1 : 0.4f);
        float flat = (float) Math.hypot(down.x, down.z);
        var target = new Vector3f(down.x, 0, down.z).lerp(new Vector3f(out).mul(Math.max(flat, 0.5f)), much * pull.out());
        target.y = down.y;
        var turn = new Quaternionf().rotationTo(down, target.normalize());
        turn(turn, joint, piece.body);
        if (piece.lower >= 0) turn(turn, joint, piece.lower);
        if (pull.sag() > 0) {
            int hangs = piece.lower >= 0 ? piece.lower : piece.body;
            var at = new Matrix4f(frame[hangs]).mul(piece.lower >= 0 ? piece.lowerOffset : piece.offset);
            var elbow = at.transformPosition(new Vector3f(0, piece.lower >= 0 ? piece.cut / 16 : 0, 0));
            var axis = new Vector3f(target).cross(0, -1, 0);
            if (axis.lengthSquared() > 1e-6f) turn(new Quaternionf().rotationAxis(0.25f * pull.sag(), axis.normalize()), elbow, hangs);
        }
    }

    /** Lays the arms along the trunk, level, and turns the face up, by the share {@code much}. */
    private void tuck(float much) {
        Slot trunk = names.get("body");
        if (trunk == null || soft || much == 0) return;
        Piece chest = trunk.pieces.getFirst();
        var feet = new Matrix4f(frame[chest.body]).mul(chest.offset).transformDirection(new Vector3f(0, 1, 0)).normalize();
        feet.y = 0;
        if (feet.lengthSquared() < 1e-6f) return;
        feet.normalize();
        Slot head = names.get("head");
        if (head != null) {
            // The head rolls on its neck, or the face is on the far side.
            Piece skull = head.pieces.getFirst();
            var place = new Matrix4f(frame[skull.body]).mul(skull.offset);
            var neck = place.transformDirection(new Vector3f(0, 1, 0)).normalize();
            var front = place.transformDirection(new Vector3f(0, 0, -1)).normalize();
            var up = new Vector3f(0, 1, 0).sub(new Vector3f(neck).mul(neck.y));
            if (up.lengthSquared() > 1e-6f) {
                var by = new Quaternionf().rotationAxis(much * front.angleSigned(up.normalize(), neck), neck);
                turn(by, place.transformPosition(new Vector3f()), skull.body);
            }
        }
        for (String name : new String[] {"left_arm", "right_arm"}) {
            if (names.get(name) == null) continue;
            Piece arm = names.get(name).pieces.getFirst();
            var place = new Matrix4f(frame[arm.body]).mul(arm.offset);
            var joint = place.transformPosition(new Vector3f());
            var down = place.transformDirection(new Vector3f(0, 1, 0)).normalize();
            var turn = new Quaternionf().rotationTo(down, new Vector3f(down).lerp(feet, much).normalize());
            turn(turn, joint, arm.body);
            if (arm.lower >= 0) turn(turn, joint, arm.lower);
        }
    }

    private void turn(Quaternionf by, Vector3f about, int body) {
        frame[body].set(new Matrix4f().translation(about).rotate(by).translate(-about.x, -about.y, -about.z).mul(frame[body]));
    }

    float risen(float partial) {
        return risen == 0 ? 0 : (float) Mth.smoothstep(Mth.clamp((risen - 1 + partial) / RISING, 0, 1));
    }

    /** Moves every body towards where the animated model has it now. */
    private void rise(float partial) {
        float t = risen(partial);
        Vec3 way = entity.getPosition(partial).subtract(origin);
        var there = new Matrix4f().translation((float) way.x, (float) way.y, (float) way.z);
        boolean[] done = new boolean[frame.length];
        for (var f : findParts(entity, partial).parts) {
            Slot slot = slots.get(f.part());
            if (slot == null) continue;
            Piece piece = slot.pieces.getFirst();
            blend(piece.body, piece.offset, there, f.pose(), t, done);
            if (piece.lower >= 0) blend(piece.lower, piece.lowerOffset, there, f.pose(), t, done);
        }
    }

    private void blend(int body, Matrix4f offset, Matrix4f there, Matrix4f part, float t, boolean[] done) {
        // Clothes share the body of the limb under them.
        if (done[body]) return;
        done[body] = true;
        var target = new Matrix4f(there).mul(part).mul(new Matrix4f(offset).invert());
        var place = frame[body].getTranslation(new Vector3f()).lerp(target.getTranslation(new Vector3f()), t);
        var turn = frame[body].getNormalizedRotation(new Quaternionf()).slerp(target.getNormalizedRotation(new Quaternionf()), t);
        frame[body].translationRotate(place, turn);
    }

    /** Where the creature as a whole is; a soft one has no single body for that. */
    private Matrix4f rootFrame() {
        if (!soft) return new Matrix4f(frame[0]);
        var middle = new Vector3f();
        for (var f : frame) middle.add(f.getTranslation(new Vector3f()).div(8));
        return new Matrix4f().translation(middle);
    }

    private static Vector3f corner(float[] places, int b) {
        return new Vector3f(places[b * 7], places[b * 7 + 1], places[b * 7 + 2]);
    }

    // --- Drawing ------------------------------------------------------------

    void draw(PoseStack pose, MultiBufferSource buffers, Vec3 camera, int light, float partial, boolean hideHead) {
        pose(partial);
        for (Slot s : slots.values()) s.next = 0;
        this.hideHead = hideHead;
        pose.pushPose();
        pose.translate(origin.x - camera.x, origin.y - camera.y, origin.z - camera.z);
        view.set(pose.last().pose());
        // Whatever no body claims, such as a cape, moves along with the root.
        pose.mulPose(rootFrame().mul(rootStart));
        var renderer = renderer(entity);
        Vec3 shift = renderer.getRenderOffset(entity, 1);
        pose.translate(shift.x, shift.y, shift.z);
        PartPoser.draw(this, () -> asAlive(entity, () -> renderer.render(entity, entity.getYRot(), 1, pose, buffers, light)));
        pose.popPose();
    }

    /** The piece for a part, also for armour and wool models that use the same part names. */
    Piece piece(ModelPart part, boolean advance) {
        Slot slot = slots.get(part);
        if (slot == null) slot = names.get(name(part));
        if (slot == null) return null;
        // The dragon draws one part many times for its neck and tail.
        Piece piece = slot.pieces.get(slot.next % slot.pieces.size());
        if (advance) slot.next++;
        return piece;
    }

    void place(Piece piece, boolean lower, PoseStack.Pose pose) {
        if (piece.isSoft()) return;
        boolean second = lower && piece.lower >= 0;
        pose.pose().set(view).mul(frame[second ? piece.lower : piece.body]).mul(second ? piece.lowerOffset : piece.offset);
        pose.pose().normal(pose.normal());
        // Undo the model's own scale, or shading would change with size.
        float scale = (float) Math.cbrt(Math.abs(pose.normal().determinant()));
        if (scale > 0) pose.normal().scale(1 / scale);
    }

    boolean hidden(Piece piece) {
        return hideHead && piece != null && piece.body == head;
    }

    /** Moves a point of a soft part to where the eight corner weights carry it, in view space. */
    void squash(Piece piece, Vector3f p) {
        piece.lattice.transformPosition(p);
        float x = p.x, y = p.y, z = p.z;
        p.zero();
        for (int k = 0; k < 8; k++) {
            float w = ((k & 1) != 0 ? x : 1 - x) * ((k & 2) != 0 ? y : 1 - y) * ((k & 4) != 0 ? z : 1 - z);
            p.add(frame[k].m30() * w, frame[k].m31() * w, frame[k].m32() * w);
        }
        view.transformPosition(p);
    }

    Vector3f softNormal(Piece piece, Vector3f normal) {
        var tip = new Vector3f(normal).mul(0.05f);
        var base = new Vector3f();
        squash(piece, tip);
        squash(piece, base);
        return tip.sub(base);
    }

    /** Between a camera's turn and its yaw, pitch and roll in degrees. */
    static Vector3f angles(Quaternionf turn) {
        var euler = turn.getEulerAnglesYXZ(new Vector3f());
        float deg = (float) (180 / Math.PI);
        return new Vector3f(180 - euler.y * deg, -euler.x * deg, -euler.z * deg);
    }

    static Quaternionf turn(Vector3f angles) {
        float rad = (float) (Math.PI / 180);
        return new Quaternionf().rotationYXZ((180 - angles.x) * rad, -angles.y * rad, -angles.z * rad);
    }

    /** A direction of the torso's model, in the world. */
    Vector3f torso(float x, float y, float z) {
        var body = names.get("body");
        pose(1);
        return body == null ? new Vector3f(0, 1, 0) : new Matrix4f(frame[body.pieces.getFirst().body]).mul(body.pieces.getFirst().offset).transformDirection(new Vector3f(x, y, z)).normalize();
    }

    /** Eye position, and yaw, pitch and roll in degrees; null without a head. */
    /** From the pixels of a part, where it lies now, to the world seen from {@code from}; null if there is no such part. */
    Matrix4f on(String part, float y, Vec3 from, float partial) {
        Slot slot = names.get(part);
        if (slot == null || soft) return null;
        pose(partial);
        Piece piece = slot.pieces.getFirst();
        boolean second = piece.lower >= 0 && y > piece.cut;
        Vec3 way = origin.subtract(from);
        return new Matrix4f().translation((float) way.x, (float) way.y, (float) way.z).mul(frame[second ? piece.lower : piece.body])
                .mul(second ? piece.lowerOffset : piece.offset).scale(1 / 16f);
    }

    Vec3 headView(float partial, Vector3f angles) {
        if (head < 0) return null;
        pose(partial);
        Piece piece = names.get("head").pieces.getFirst();
        var part = new Matrix4f(frame[head]).mul(piece.offset);
        // Models face -z with y down; cameras face -z with y up.
        var q = part.getNormalizedRotation(new Quaternionf()).rotateZ((float) Math.PI);
        angles.set(angles(q));
        var eye = frame[head].getTranslation(new Vector3f());
        return origin.add(eye.x, eye.y, eye.z);
    }
}
