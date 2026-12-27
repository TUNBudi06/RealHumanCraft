package io.github.realhumancraft;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Draws lost arms and legs as stumps, with whatever is worn over them. */
public final class Limbs {
    /** Pixels left of 12 when the limb is off above and below the elbow or knee. */
    private static final int SHORT = 4, HALF = 7, WHOLE = 12;

    /** The boxes of a limb as they came, and cut to both lengths. */
    private record Cuts(List<ModelPart.Cube> whole, List<ModelPart.Cube> half, List<ModelPart.Cube> stump) {
        static Cuts of(ModelPart limb) {
            return new Cuts(limb.cubes, cut(limb.cubes, HALF), cut(limb.cubes, SHORT));
        }

        List<ModelPart.Cube> at(int length) {
            return length == WHOLE ? whole : length == HALF ? half : stump;
        }
    }

    private static final Map<ModelPart, Cuts> CUTS = new WeakHashMap<>();

    /** All players share one model, so this also puts back what the last one was missing. */
    public static void shorten(PlayerModel<?> model, LivingEntity body) {
        set(length(body, "left_upper_arm", "left_forearm"), model.leftArm, model.leftSleeve);
        set(length(body, "right_upper_arm", "right_forearm"), model.rightArm, model.rightSleeve);
        set(length(body, "left_thigh", "left_shin"), model.leftLeg, model.leftPants);
        set(length(body, "right_thigh", "right_shin"), model.rightLeg, model.rightPants);
    }

    public static void shorten(HumanoidModel<?> model, LivingEntity body) {
        set(length(body, "left_upper_arm", "left_forearm"), model.leftArm);
        set(length(body, "right_upper_arm", "right_forearm"), model.rightArm);
        set(length(body, "left_thigh", "left_shin"), model.leftLeg);
        set(length(body, "right_thigh", "right_shin"), model.rightLeg);
    }

    /** Golems have a model of their own, so their parts are squeezed instead of cut. */
    static void onRender(RenderLivingEvent.Pre<?, ?> e) {
        if (!(e.getRenderer().getModel() instanceof IronGolemModel<?> golem)) return;
        var body = e.getEntity();
        golem.root().getChild("left_arm").yScale = length(body, "left_upper_arm", "left_forearm") / (float) WHOLE;
        golem.root().getChild("right_arm").yScale = length(body, "right_upper_arm", "right_forearm") / (float) WHOLE;
        golem.root().getChild("left_leg").yScale = length(body, "left_thigh", "left_shin") / (float) WHOLE;
        golem.root().getChild("right_leg").yScale = length(body, "right_thigh", "right_shin") / (float) WHOLE;
    }

    /** How bright a blaze still burns, 0 to 1. */
    public static float flame(LivingEntity body) {
        return Math.clamp(body.getHealth() / body.getMaxHealth(), 0.15f, 1);
    }

    /** Armour takes over the pose of the body under it, and here also what is missing. */
    public static void follow(HumanoidModel<?> body, HumanoidModel<?> worn) {
        set(length(body.leftArm), worn.leftArm);
        set(length(body.rightArm), worn.rightArm);
        set(length(body.leftLeg), worn.leftLeg);
        set(length(body.rightLeg), worn.rightLeg);
    }

    public static boolean armLost(LivingEntity body, HumanoidArm arm) {
        return Vitals.armLost(body, arm);
    }

    private static int length(LivingEntity body, String upper, String lower) {
        return Vitals.get(body, upper + ".lost") > 0 ? SHORT : Vitals.get(body, lower + ".lost") > 0 ? HALF : WHOLE;
    }

    private static int length(ModelPart limb) {
        var cuts = CUTS.get(limb);
        return cuts == null || limb.cubes == cuts.whole ? WHOLE : limb.cubes == cuts.half ? HALF : SHORT;
    }

    private static void set(int length, ModelPart... limbs) {
        for (var limb : limbs) {
            if (length != length(limb)) limb.cubes = CUTS.computeIfAbsent(limb, Cuts::of).at(length);
        }
    }

    /** The same boxes and the same skin, but only the upper {@code length} pixels. */
    private static List<ModelPart.Cube> cut(List<ModelPart.Cube> cubes, int length) {
        return cubes.stream().map(c -> {
            // Where the box is on the skin, and how much it was blown up, can only be read back from its corners.
            float u = 1, v = 1, x = Float.MAX_VALUE;
            for (var face : c.polygons) {
                for (var corner : face.vertices) {
                    u = Math.min(u, corner.u);
                    v = Math.min(v, corner.v);
                    x = Math.min(x, corner.pos.x);
                }
            }
            float grow = c.minX - x;
            // Player skins are 64 by 64 and armour 64 by 32; only the latter is that flat.
            int height = isArmour(c, v) ? 32 : 64;
            return new ModelPart.Cube(Math.round(u * 64), Math.round(v * height), c.minX, c.minY, c.minZ, c.maxX - c.minX,
                    Math.min(length, c.maxY - c.minY), c.maxZ - c.minZ, grow, grow, grow, false, 64, height, EnumSet.allOf(Direction.class));
        }).toList();
    }

    /** The side of a limb is 12 pixels high, which is a larger share of a flatter picture. */
    private static boolean isArmour(ModelPart.Cube c, float top) {
        float bottom = 0;
        for (var face : c.polygons) for (var corner : face.vertices) bottom = Math.max(bottom, corner.v);
        // Depth and height of the box together span the picture from top to bottom.
        return (bottom - top) * 64 > (c.maxZ - c.minZ + c.maxY - c.minY) * 1.5f;
    }

    private Limbs() {}
}
