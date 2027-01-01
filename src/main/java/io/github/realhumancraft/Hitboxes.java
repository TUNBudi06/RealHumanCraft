package io.github.realhumancraft;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.nio.ByteBuffer;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A box for every region of a body, where it is right now. This tells Rust how the body stands; Rust does the rest. */
public final class Hitboxes {
    /** Must match hit.rs. */
    static final int HEADER = 28, RESULT = 17;
    /** Postures in native/wounds/src/stance.rs. */
    private static final int UPRIGHT = 0, PRONE = 1, SUPINE = 2, CROUCHED = 3, SEATED = 4, LIMP = 5, BED = 6, KNEELING = 7, SAT = 8;

    /** Floats for each region's box in bodyPoses: corners, turn and place from the feet. */
    static final int BOX = 13;
    private static final double REACH = 5;
    private static ByteBuffer in = Engine.buffer(4096), out = Engine.buffer(1024);

    /** Where every region's box is now, or null. Both the server and the picture thread ask. */
    static synchronized float[] boxes(LivingEntity body, Anatomy anatomy) {
        if (!Engine.Part.HITS.ready()) return null;
        var input = describe(body, anatomy, new Injuries.Blow(Injuries.Kind.BLUNT, 0, null, null, null), 0, false);
        int used = input.size() + anatomy.keys().size(), room = anatomy.regions().size() * BOX;
        if (in.capacity() < used * 4) in = Engine.buffer(used * 2);
        if (out.capacity() < room * 4) out = Engine.buffer(room * 2);
        in.asFloatBuffer().put(input.elements(), 0, input.size()).put(new float[anatomy.keys().size()]);
        if (NativeEngine.bodyPoses(in, used, out, room) != room) return null;
        float[] result = new float[room];
        out.asFloatBuffer().get(result);
        return result;
    }

    /** The region of {@code body} that {@code who} looks at, or null. */
    static String aimed(LivingEntity body, LivingEntity who) {
        var anatomy = Anatomy.of(body);
        float[] all = anatomy == null ? null : boxes(body, anatomy);
        if (all == null) return null;
        Vec3 eyes = who.getEyePosition().subtract(body.position()), look = who.getLookAngle();
        String nearest = null;
        double best = REACH;
        for (int r = 0; r < anatomy.regions().size(); r++) {
            if (Vitals.get(body, anatomy.regions().get(r) + ".lost") > 0) continue;
            double near = entry(all, r, eyes, look, best, 0);
            if (near < 0) continue;
            best = near;
            nearest = anatomy.regions().get(r);
        }
        return nearest;
    }

    /**
     * Where the line from {@code start} along {@code along} enters the box of a region grown by {@code thick}, in lengths
     * of {@code along} up to {@code most}, or -1. {@code start} is from the feet of the body.
     */
    static double entry(float[] all, int region, Vec3 start, Vec3 along, double most, float thick) {
        int at = region * BOX;
        var back = new Quaternionf(all[at + 6], all[at + 7], all[at + 8], all[at + 9]).invert();
        var from = back.transform(new Vector3f((float) start.x - all[at + 10], (float) start.y - all[at + 11], (float) start.z - all[at + 12]));
        var way = back.transform(along.toVector3f());
        double near = 0, far = most;
        for (int axis = 0; axis < 3; axis++) {
            double a = (all[at + axis] - thick - from.get(axis)) / way.get(axis), b = (all[at + 3 + axis] + thick - from.get(axis)) / way.get(axis);
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        return near > far ? -1 : near;
    }

    /**
     * What the edge that struck is, as native/wounds/src/blade.rs reads it: the kind of blade (0 not known, 1 knife, 2
     * sword, 3 axe, 4 spear), what it is made of (1 wood, 2 stone, 3 iron, 4 gold, 5 diamond, 6 netherite, 0 anything
     * else) and how worn it is, 0 to 1.
     */
    private static void blade(ItemStack weapon, FloatArrayList to) {
        if (weapon == null || weapon.isEmpty()) {
            to.addAll(FloatArrayList.of(0, 0, 0));
            return;
        }
        int kind = switch (Fighting.Arm.of(weapon)) {
            case KNIFE -> 1;
            case SWORD, GREAT -> 2;
            case AXE -> 3;
            case SPEAR -> 4;
            default -> 0;
        };
        int made = weapon.getItem() instanceof TieredItem t && t.getTier() instanceof Tiers tier ? switch (tier) {
            case WOOD -> 1;
            case STONE -> 2;
            case IRON -> 3;
            case GOLD -> 4;
            case DIAMOND -> 5;
            case NETHERITE -> 6;
        } : 0;
        float worn = weapon.isDamageableItem() ? (float) weapon.getDamageValue() / weapon.getMaxDamage() : 0;
        to.addAll(FloatArrayList.of(kind, made, worn));
    }

    /** The place that ends this body at once: 1 the core of a slime or a magma cube, 2 the heart of a warden, 0 none. */
    private static int weak(LivingEntity body) {
        if (Bodies.of(body) == Bodies.Kind.SLIME) return 1;
        return body instanceof Warden ? 2 : 0;
    }

    /** Everything about a blow but the state of the body, as hit() in native/wounds/src/hit.rs reads it. */
    static FloatArrayList describe(LivingEntity body, Anatomy anatomy, Injuries.Blow blow, float seed, boolean armor) {
        // As it stands, however small Minecraft makes it now: the poses are Rust's.
        var size = body.getDimensions(Pose.STANDING);
        float[] limp = Fallen.of(body) instanceof Fallen f ? f.poses(anatomy) : null;
        int posture = limp != null ? LIMP : posture(body);
        Vec3 from = blow.origin() == null ? new Vec3(Double.NaN, 0, 0) : blow.origin().subtract(body.position()), way = blow.direction() == null ? Vec3.ZERO : blow.direction();
        float pace = Math.min(1, body.walkAnimation.speed()), walked = body.walkAnimation.position();
        // A server never sees the legs of a player move, only how fast they go.
        if (body instanceof ServerPlayer && BodyBatch.SERVER.read(body) instanceof BodyBatch.Reading b) {
            pace = Math.min(1, b.speed() / 5);
            walked = body.tickCount * pace;
        }
        var input = FloatArrayList.of(blow.kind().ordinal(), blow.damage() * 20 / body.getMaxHealth(), posture, yaw(body, posture), size.width(), size.height(),
                seed, blow.aimed() == null ? -1 : anatomy.regions().indexOf(blow.aimed()), (float) from.x, (float) from.y, (float) from.z,
                (float) way.x, (float) way.y, (float) way.z, anatomy.regions().size(), anatomy.organs(), walked, pace,
                Mth.wrapDegrees(body.getYHeadRot() - body.yBodyRot), body.getXRot(), body instanceof Zombie || body instanceof AbstractSkeleton s && s.isAggressive() ? 1 : 0, ServerConfig.CUT_PLACES.get() ? 1 : 0, blow.deep());
        blade(Injuries.weapon, input);
        input.addAll(FloatArrayList.of(weak(body), anatomy.heart()));
        input.addElements(input.size(), anatomy.shape());
        if (armor) Armor.shells(body, anatomy, input);
        else input.addElements(input.size(), new float[anatomy.regions().size() * Armor.SHELL]);
        if (limp != null) input.addElements(input.size(), limp);
        return input;
    }

    private static int posture(LivingEntity body) {
        if (bed(body) != null) return BED;
        int held = Posture.move(body);
        if (body.getPose() == Pose.SLEEPING || Vitals.get(body, Vitals.REST) > 0 || held == Posture.PINNED) return SUPINE;
        if (body.isVisuallySwimming() || body.getPose() == Pose.FALL_FLYING || Vitals.crawls(body)) return PRONE;
        if (body.isPassenger()) return SEATED;
        if (body instanceof Player p && Perch.sitting(p)) return SAT;
        if (held == Posture.KNEEL || held == Posture.ASTRIDE || held == Posture.TIED && Posture.of(body).charge() >= 1 || Prone.kneeling(body)) return KNEELING;
        return body.isCrouching() ? CROUCHED : UPRIGHT;
    }

    private static float yaw(LivingEntity body, int posture) {
        if (posture == BED) return bed(body).toYRot();
        // On the floor someone lies down backwards.
        return posture == SUPINE ? body.yBodyRot + 180 : body.yBodyRot;
    }

    // --- What aims, picks and hits: the body where it is drawn. The physical box stays, so nothing gets stuck in a wall. ---

    private record Picked(long time, AABB box) {}

    private static final java.util.Map<Entity, Picked> PICKED = new java.util.WeakHashMap<>();

    /**
     * The box to aim at. Of a body that is not on its feet it is one that only a line through some part of the body
     * enters; worked out when asked, once a tick.
     */
    public static AABB picked(Entity entity) {
        if (!(entity instanceof LivingEntity body)) return entity.getBoundingBox();
        boolean client = body.level().isClientSide;
        // The client draws a ragdoll of its own, and aims at that one; the server then says which part was met.
        if (client && Ragdolls.of(body) instanceof Ragdoll limp && limp.extent() instanceof AABB drawn) return drawn;
        if ((client || Fallen.of(body) == null) && (posture(body) == UPRIGHT || posture(body) == CROUCHED)) return body.getBoundingBox();
        synchronized (PICKED) {
            var known = PICKED.get(body);
            if (known != null && known.time == body.level().getGameTime()) return known.box;
            var anatomy = Anatomy.of(body);
            float[] all = anatomy == null ? null : boxes(body, anatomy);
            AABB box = all == null ? body.getBoundingBox() : BodyBox.of(body, anatomy, all);
            PICKED.put(body, new Picked(body.level().getGameTime(), box));
            return box;
        }
    }

    /** Around all the regions, but entered only through one of them. */
    private static final class BodyBox extends AABB {
        private final float[] all;
        private final boolean[] gone;
        private final Vec3 feet;
        private final float thick;

        private BodyBox(AABB around, float[] all, boolean[] gone, Vec3 feet, float thick) {
            super(around.minX, around.minY, around.minZ, around.maxX, around.maxY, around.maxZ);
            this.all = all;
            this.gone = gone;
            this.feet = feet;
            this.thick = thick;
        }

        static BodyBox of(LivingEntity body, Anatomy anatomy, float[] all) {
            var gone = new boolean[anatomy.regions().size()];
            Vector3f lo = new Vector3f(Float.MAX_VALUE), hi = new Vector3f(-Float.MAX_VALUE), corner = new Vector3f();
            for (int r = 0; r < gone.length; r++) {
                if (gone[r] = Vitals.get(body, anatomy.regions().get(r) + ".lost") > 0) continue;
                int at = r * BOX;
                var turn = new Quaternionf(all[at + 6], all[at + 7], all[at + 8], all[at + 9]);
                for (int c = 0; c < 8; c++) {
                    turn.transform(corner.set(all[at + ((c & 1) == 0 ? 0 : 3)], all[at + ((c & 2) == 0 ? 1 : 4)], all[at + ((c & 4) == 0 ? 2 : 5)]))
                            .add(all[at + 10], all[at + 11], all[at + 12]);
                    lo.min(corner);
                    hi.max(corner);
                }
            }
            var feet = body.position();
            return new BodyBox(new AABB(feet.add(lo.x, lo.y, lo.z), feet.add(hi.x, hi.y, hi.z)), all, gone, feet, 0);
        }

        @Override
        public java.util.Optional<Vec3> clip(Vec3 from, Vec3 to) {
            Vec3 start = from.subtract(feet), way = to.subtract(from);
            double near = 2;
            for (int r = 0; r < gone.length; r++) {
                if (gone[r]) continue;
                double along = entry(all, r, start, way, 1, thick);
                if (along >= 0) near = Math.min(near, along);
            }
            return near > 1 ? java.util.Optional.empty() : java.util.Optional.of(from.add(way.scale(near)));
        }

        @Override
        public boolean contains(double x, double y, double z) {
            return clip(new Vec3(x, y, z), new Vec3(x + 1e-6, y + 1e-6, z + 1e-6)).isPresent();
        }

        /** Arrows grow the box they test by 0.3; around every part of a body that would take in the air over it. */
        @Override
        public AABB inflate(double x, double y, double z) {
            return new BodyBox(new AABB(minX - x, minY - y, minZ - z, maxX + x, maxY + y, maxZ + z), all, gone, feet, thick + (float) Math.min(x, 0.1));
        }
    }

    // --- Lying in bed: one place for where that body is. Other lying poses and creatures belong here too. ---

    /** Towards the pillow, for whoever sleeps in a bed, else null. */
    private static Direction bed(LivingEntity body) {
        return body.getPose() == Pose.SLEEPING ? body.getBedOrientation() : null;
    }

    /** A point on the drawn body of a sleeper, {@code up} blocks from its feet; must match the BED frame in hit.rs. */
    private static Vec3 along(LivingEntity body, Direction bed, double up) {
        double back = Math.min(1.52, body.getDimensions(Pose.STANDING).height() * 0.8);
        return body.position().add(bed.getStepX() * (up - back), 0, bed.getStepZ() * (up - back));
    }

    /** Where teeth and hands go: the neck of the body as it is drawn. */
    static Vec3 neck(LivingEntity body) {
        var bed = bed(body);
        if (bed == null) return body.position().add(0, body.getBbHeight() * 0.72, 0);
        return along(body, bed, Math.min(1.52, body.getDimensions(Pose.STANDING).height() * 0.8) - 0.12);
    }

    /** The box of a sleeper: low and along the bed, where the game's own is a small cube at the pillow. Null otherwise. */
    public static AABB lying(LivingEntity body) {
        var bed = bed(body);
        if (bed == null) return null;
        var size = body.getDimensions(Pose.STANDING);
        Vec3 feet = along(body, bed, 0), head = along(body, bed, size.height() * 0.92);
        double wide = size.width() / 2;
        return new AABB(feet, head).inflate(bed.getStepX() == 0 ? wide : 0, 0, bed.getStepZ() == 0 ? wide : 0).expandTowards(0, 0.25, 0).expandTowards(0, -0.15, 0);
    }

    /** How far from the hips up someone has to bend so that the mouth comes down on {@code at}, in radians. */
    static float lean(LivingEntity who, Vec3 at) {
        double far = Math.hypot(at.x - who.getX(), at.z - who.getZ()), hips = 0.7 * who.getScale();
        // Down to just above it, but never past it.
        double down = Math.acos(Math.clamp((at.y - who.getY() + 0.3 - hips) / hips, 0, 1)), over = Math.asin(Math.clamp((far - 0.15) / hips, 0, 1));
        return (float) Math.min(down, over);
    }

    /** Where the mouth of one bent that far over {@code at} is. */
    static Vec3 mouth(LivingEntity who, Vec3 at) {
        float lean = lean(who, at);
        double hips = 0.7 * who.getScale(), far = hips * Math.sin(lean) + 0.15;
        var way = at.subtract(who.position()).multiply(1, 0, 1).normalize();
        return who.position().add(way.x * far, hips + hips * Math.cos(lean) - 0.15, way.z * far);
    }

    private Hitboxes() {}
}
