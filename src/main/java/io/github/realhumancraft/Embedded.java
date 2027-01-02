package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws arrows and tridents in the model part they hit, so they move along with it. */
final class Embedded {
    /** How far Minecraft draws a tip in front of a projectile's own position. */
    private static final float TIP = 0.225f;

    /** Pixels of the shaft between the skin and the hand that holds it. */
    private static final float GRIP = 3;

    private record Key(int entity, Vec3 point, Vec3 way) {
        static Key of(Entity body, Stuck s) {
            return new Key(body.getId(), s.point(), s.way());
        }
    }

    /** Place and direction in the part's own space, in blocks; a stinger is no entity to show. */
    private record Spot(ModelPart part, Vector3f at, Quaternionf turn, Entity shown) {}

    private static final Map<Key, Spot> SPOTS = new HashMap<>();

    /** Finds out where new ones belong, from how the body stands at rest. */
    static void tick(Minecraft mc) {
        // Nothing can be drawn to find the parts by before the first frame; they are found on a later tick.
        if (!Ragdoll.drawable()) return;
        // A ragdoll outlives its creature.
        SPOTS.keySet().removeIf(k -> mc.level.getEntity(k.entity) == null && Ragdolls.ALL.stream().noneMatch(r -> r.entity.getId() == k.entity));
        for (var e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity body) || !(mc.getEntityRenderDispatcher().getRenderer(body) instanceof LivingEntityRenderer)) continue;
            List<PartPoser.Found> parts = null;
            for (var s : Stuck.of(body)) {
                var key = Key.of(body, s);
                if (SPOTS.containsKey(key)) continue;
                if (parts == null) parts = Ragdoll.standing(body);
                var shown = shown(body, s);
                if ((shown != null || s.sting() || s.weapon()) && !parts.isEmpty()) SPOTS.put(key, locate(body, s, parts, shown));
            }
        }
    }

    private static Entity shown(LivingEntity body, Stuck s) {
        // A weapon is drawn as its item.
        if (s.sting() || s.weapon()) return null;
        if (s.item().getItem() instanceof ProjectileItem p) return p.asProjectile(body.level(), body.position(), s.item(), Direction.UP);
        return new ThrownTrident(body.level(), body.getX(), body.getY(), body.getZ(), s.item());
    }

    private static Spot locate(LivingEntity body, Stuck s, List<PartPoser.Found> parts, Entity shown) {
        Vector3f point = turn(s.point(), body.yBodyRot), way = turn(s.way(), body.yBodyRot);
        Spot best = null;
        double nearest = Double.MAX_VALUE;
        // Arms hang right beside the chest, so the nearest part may be the wrong one.
        var own = parts.stream().filter(f -> belongs(s.region(), ((PartPoser.Named) (Object) f.part()).rhc$name())).toList();
        for (var f : own.isEmpty() ? parts : own) {
            var inside = new Matrix4f(f.pose()).invert();
            var p = inside.transformPosition(new Vector3f(point)).mul(16);
            var d = inside.transformDirection(new Vector3f(way)).normalize();
            for (var c : f.part().cubes) {
                var box = new AABB(c.minX, c.minY, c.minZ, c.maxX, c.maxY, c.maxZ);
                var middle = new Vec3(p);
                double far = box.distanceToSqr(middle);
                if (far >= nearest) continue;
                nearest = far;
                // On the surface it flew into, or the closest point if it just missed this box.
                var to = new Vec3(d).scale(40);
                Vec3 at = box.clip(middle.subtract(to), middle.add(to))
                        .orElse(new Vec3(Math.clamp(p.x, c.minX, c.maxX), Math.clamp(p.y, c.minY, c.maxY), Math.clamp(p.z, c.minZ, c.maxZ)));
                best = new Spot(f.part(), at.toVector3f().div(16), new Quaternionf().rotationTo(new Vector3f(0, 0, 1), d), shown);
            }
        }
        return best;
    }

    /** Whether a region such as left_forearm is on a model part such as left_arm; creatures with other names just get the nearest. */
    static boolean belongs(String region, String part) {
        if (region.startsWith("left_") || region.startsWith("right_")) {
            return part.startsWith(region.substring(0, region.indexOf('_'))) && part.contains("arm") == region.contains("arm");
        }
        return part.equals(region.equals("head") || region.equals("neck") ? "head" : "body");
    }

    /** From left, up and front of a body to the world's directions. */
    private static Vector3f turn(Vec3 v, float yaw) {
        double a = Math.toRadians(yaw);
        return new Vector3f((float) (Math.cos(a) * v.x - Math.sin(a) * v.z), (float) v.y, (float) (Math.sin(a) * v.x + Math.cos(a) * v.z));
    }

    static Matrix4f poseOf(ModelPart part, PoseStack pose) {
        pose.pushPose();
        part.translateAndRotate(pose);
        var result = new Matrix4f(pose.last().pose());
        pose.popPose();
        return result;
    }

    static void draw(LivingEntity body, List<PartPoser.Found> parts, PoseStack pose, MultiBufferSource buffers, int light) {
        for (var s : Stuck.of(body)) {
            var spot = SPOTS.get(Key.of(body, s));
            if (spot == null) continue;
            for (var f : parts) {
                if (f.part() != spot.part) continue;
                pose.pushPose();
                pose.last().pose().set(f.pose());
                PartPoser.bend(spot.part, spot.at.y * 16, pose.last());
                pose.last().pose().normal(pose.last().normal());
                pose.translate(spot.at.x, spot.at.y, spot.at.z);
                pose.mulPose(spot.turn);
                pose.translate(0, 0, -Works.slide(body, s) / 16);
                if (s.sting()) {
                    Wear.stinger(pose, buffers, light);
                    pose.popPose();
                    break;
                }
                if (s.weapon()) {
                    pose.translate(0, 0, s.depth());
                    LodgedView.draw(pose, buffers, light, s.item(), body.level());
                    pose.popPose();
                    break;
                }
                if (s.whole()) pose.translate(0, 0, s.depth() - TIP);
                else {
                    // Only a stump of the shaft looks out.
                    pose.translate(0, 0, 0.15);
                    pose.scale(1, 1, 0.3f);
                }
                PartPoser.free(() -> Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(spot.shown).render(spot.shown, 0, 1, pose, buffers, light));
                pose.popPose();
                break;
            }
        }
    }

    /** Where on the body one is, for whoever pulls it out; null when it isn't known yet. */
    static Works.Spot place(LivingEntity body, Stuck s) {
        var spot = s == null ? null : SPOTS.get(Key.of(body, s));
        if (spot == null) return null;
        var out = new Vector3f(0, 0, -1).rotate(spot.turn);
        // The other hand presses beside it, up or down the limb.
        var along = new Vector3f(0, 1, 0).sub(new Vector3f(out).mul(out.y));
        return new Works.Spot(((PartPoser.Named) (Object) spot.part).rhc$name(), new Vector3f(spot.at).mul(16), out, along.length() < 0.1f ? new Vector3f(1, 0, 0) : along.normalize(), 2, 2);
    }

    /** Where a hand takes hold of the shaft of the last one, in the pixels of a model that stands at rest, or null. */
    static Vector3f grip(LivingEntity body) {
        for (var s : Stuck.of(body).reversed()) {
            var spot = SPOTS.get(Key.of(body, s));
            if (!s.whole() || s.sting() || spot == null) continue;
            var rest = spot.part.getInitialPose();
            return new Vector3f(0, 0, -GRIP).rotate(spot.turn).add(rest.x, rest.y, rest.z).add(spot.at.x * 16, spot.at.y * 16, spot.at.z * 16);
        }
        return null;
    }

    /** True if every one in this body has its place; for the self-test. */
    static boolean placed(LivingEntity body) {
        return !Stuck.of(body).isEmpty() && Stuck.of(body).stream().allMatch(s -> SPOTS.get(Key.of(body, s)) != null);
    }

    static final class Layer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        Layer(RenderLayerParent<T, M> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float a, float b, float partial, float c, float d, float e) {
            Embedded.draw(getParentModel(), pose, buffers, light, body);
        }
    }

    static void draw(EntityModel<?> model, PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body) {
        if (Stuck.of(body).isEmpty() || body.isInvisible()) return;
        draw(body, PartPoser.capture(() -> model.renderToBuffer(pose, Ragdoll.NOWHERE, 0, 0, -1)).parts, pose, buffers, light);
    }

    private Embedded() {}
}
