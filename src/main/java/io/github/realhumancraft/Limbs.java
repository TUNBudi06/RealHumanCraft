package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Vector3f;

/** Draws lost arms and legs as stumps, with whatever is worn over them. */
public final class Limbs {
    /** Pixels left of {@link #WHOLE} when the limb is off above and below the elbow or knee. */
    private static final int SHORT = 4, HALF = 7;
    private static final float WHOLE = 12;

    /**
     * Where and how a limb was taken off. Everyone sees the same, because all of it follows from the state of the body.
     *
     * @param site upper arm, forearm, thigh or shin, as in native/gore/src/site.rs
     * @param rough from 0 for a clean cut to {@link #ROUGHEST}
     * @param stage 0 open, 1 grown over, 2 bandaged, 3 bandaged and bleeding
     */
    public record Cut(int site, int length, int rough, int seed, int stage, boolean bony) {}

    static final int ROUGHEST = 3;
    /** Different ends of the same kind; more would only fill the memory. */
    private static final int SEEDS = 16;
    /** From here a bandage is one and no leftover. */
    private static final float BANDAGED = 0.02f, BLEEDS = 0.02f;

    /** The boxes of a limb as they came, and what is left of them. */
    private record Boxes(List<ModelPart.Cube> whole, Map<Stumps.Key, List<ModelPart.Cube>> cut) {}

    private static final Map<ModelPart, Boxes> BOXES = new WeakHashMap<>();

    /** All players share one model, so this also puts back what the last one was missing. */
    public static void shorten(PlayerModel<?> model, LivingEntity body) {
        shorten((HumanoidModel<?>) model, body);
        set(cutOf(model.leftArm), true, model.leftSleeve);
        set(cutOf(model.rightArm), true, model.rightSleeve);
        set(cutOf(model.leftLeg), true, model.leftPants);
        set(cutOf(model.rightLeg), true, model.rightPants);
    }

    public static void shorten(HumanoidModel<?> model, LivingEntity body) {
        set(cut(body, "left_upper_arm", "left_forearm"), false, model.leftArm);
        set(cut(body, "right_upper_arm", "right_forearm"), false, model.rightArm);
        set(cut(body, "left_thigh", "left_shin"), false, model.leftLeg);
        set(cut(body, "right_thigh", "right_shin"), false, model.rightLeg);
    }

    /** Golems have a model of their own, so their parts are squeezed instead of cut. */
    static void onRender(RenderLivingEvent.Pre<?, ?> e) {
        if (!(e.getRenderer().getModel() instanceof IronGolemModel<?> golem)) return;
        var body = e.getEntity();
        golem.root().getChild("left_arm").yScale = left(body, "left_upper_arm", "left_forearm");
        golem.root().getChild("right_arm").yScale = left(body, "right_upper_arm", "right_forearm");
        golem.root().getChild("left_leg").yScale = left(body, "left_thigh", "left_shin");
        golem.root().getChild("right_leg").yScale = left(body, "right_thigh", "right_shin");
    }

    /** How bright a blaze still burns, 0 to 1. */
    public static float flame(LivingEntity body) {
        return Math.clamp(body.getHealth() / body.getMaxHealth(), 0.15f, 1);
    }

    /** Armour takes over the pose of the body under it, and here also what is missing. */
    public static void follow(HumanoidModel<?> body, HumanoidModel<?> worn) {
        set(cutOf(body.leftArm), true, worn.leftArm);
        set(cutOf(body.rightArm), true, worn.rightArm);
        set(cutOf(body.leftLeg), true, worn.leftLeg);
        set(cutOf(body.rightLeg), true, worn.rightLeg);
    }

    public static boolean armLost(LivingEntity body, HumanoidArm arm) {
        return Vitals.armLost(body, arm);
    }

    /** Share of a limb that is left. */
    private static float left(LivingEntity body, String upper, String lower) {
        return Vitals.get(body, upper + ".lost") > 0 ? SHORT / WHOLE : Vitals.get(body, lower + ".lost") > 0 ? HALF / WHOLE : 1;
    }

    private static Cut cut(LivingEntity body, String upper, String lower) {
        var state = Injuries.of(body);
        boolean all = state.containsKey(upper + ".lost");
        if (!all && !state.containsKey(lower + ".lost")) return null;
        String gone = all ? upper : lower;
        boolean bony = Bodies.of(body) == Bodies.Kind.BONE, bleeds = state.getOrDefault(gone + ".bleed", 0f) > BLEEDS;
        int stage = bony ? 0 : state.getOrDefault(gone + ".bandage", 0f) > BANDAGED ? bleeds ? 3 : 2 : state.get(gone + ".lost") <= Vitals.GROWN_OVER ? 1 : 0;
        return new Cut((upper.endsWith("arm") ? 0 : 2) + (all ? 0 : 1), all ? SHORT : HALF, Math.round(state.getOrDefault(gone + ".bite", 0f) * ROUGHEST),
                Math.floorMod(body.getUUID().hashCode() ^ gone.hashCode(), SEEDS), stage, bony);
    }

    static Cut cutOf(ModelPart limb) {
        return ((PartPoser.Named) (Object) limb).rhc$cut();
    }

    /** @param worn whether this is clothing over the limb, which tears elsewhere */
    private static void set(Cut cut, boolean worn, ModelPart limb) {
        if (cut == null && cutOf(limb) == null) return;
        ((PartPoser.Named) (Object) limb).rhc$cut(cut);
        var boxes = BOXES.computeIfAbsent(limb, l -> new Boxes(l.cubes, new HashMap<>()));
        if (cut == null || boxes.whole.isEmpty()) {
            limb.cubes = boxes.whole;
            return;
        }
        var key = Stumps.key(cut, boxes.whole.getFirst(), false);
        limb.cubes = boxes.cut.computeIfAbsent(key, k -> boxes.whole.stream().map(c -> shell(c, cut.length, Stumps.end(k), worn)).toList());
    }

    /** What is left of a box: its sides end where the skin or the cloth is torn, in as many columns as Rust says. */
    private static ModelPart.Cube shell(ModelPart.Cube c, int length, Stumps.End end, boolean worn) {
        float at = c.minY + length;
        List<ModelPart.Polygon> faces = new ArrayList<>();
        for (var face : c.polygons) {
            var n = face.normal;
            float top = Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
            for (var v : face.vertices) {
                top = Math.min(top, v.pos.y);
                bottom = Math.max(bottom, v.pos.y);
            }
            if (bottom - top < 0.01f) {
                // Without Rust a flat end has to do.
                if (n.y <= 0) faces.add(face);
                else if (end.flat()) faces.add(part(face, 0, 1, 0, 0, at, at));
                continue;
            }
            boolean across = Math.abs(n.z) > 0.5f;
            int side = across ? n.z < 0 ? 0 : 1 : n.x < 0 ? 2 : 3, columns = end.columns(side);
            for (int k = 0; k < columns; k++) {
                faces.add(part(face, k / (float) columns, (k + 1) / (float) columns, top, bottom, top, at + end.high(side, k, worn)));
            }
        }
        var cube = new ModelPart.Cube(0, 0, c.minX, c.minY, c.minZ, c.maxX - c.minX, Math.min(length, c.maxY - c.minY), c.maxZ - c.minZ, 0, 0, 0, false, 64, 64, Set.of());
        cube.polygons = faces.toArray(ModelPart.Polygon[]::new);
        return cube;
    }

    /** The piece of a side between two shares of its width that ends at {@code low}, with the same picture on it. */
    private static ModelPart.Polygon part(ModelPart.Polygon face, float from, float to, float top, float bottom, float high, float low) {
        var vs = face.vertices;
        boolean across = Math.abs(face.normal.z) > 0.5f;
        float least = Float.MAX_VALUE, most = -Float.MAX_VALUE;
        for (var v : vs) {
            float along = across ? v.pos.x : v.pos.z;
            least = Math.min(least, along);
            most = Math.max(most, along);
        }
        var result = new ModelPart.Polygon(vs.clone(), 0, 0, 0, 0, 64, 64, false, Direction.UP);
        result.normal.set(face.normal);
        for (int i = 0; i < 4; i++) {
            var v = vs[i];
            if (bottom == top) {
                result.vertices[i] = new ModelPart.Vertex(new Vector3f(v.pos.x, low, v.pos.z), v.u, v.v);
                continue;
            }
            boolean right = (across ? v.pos.x : v.pos.z) > (least + most) / 2, lower = v.pos.y > (top + bottom) / 2;
            // The neighbours of a corner along the side and down it.
            var a = vs[(i + 1) % 4];
            var b = vs[(i + 3) % 4];
            var beside = a.pos.y == v.pos.y ? a : b;
            var below = beside == a ? b : a;
            float s = right ? 1 - to : from, y = lower ? low : high, t = (y - v.pos.y) / (below.pos.y - v.pos.y);
            result.vertices[i] = new ModelPart.Vertex(new Vector3f(v.pos.x + (beside.pos.x - v.pos.x) * s, y, v.pos.z + (beside.pos.z - v.pos.z) * s),
                    v.u + (beside.u - v.u) * s + (below.u - v.u) * t, v.v + (beside.v - v.v) * s + (below.v - v.v) * t);
        }
        return result;
    }

    private Limbs() {}
}
