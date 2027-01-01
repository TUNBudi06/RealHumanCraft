package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;

/** What is left of each part of a body that something came off, drawn with whatever is worn over it. */
public final class Limbs {
    /**
     * The end of a part. Everyone sees the same, because all of it follows from the state of the body.
     *
     * @param site what is inside, as in native/gore/src/site.rs
     * @param rough from 0 for a clean cut to {@link #ROUGHEST}
     * @param stage 0 open, 1 grown over, 2 bandaged, 3 bandaged and bleeding
     * @param gone  one bit for each finger or toe that is missing
     */
    public record Cut(int site, int rough, int seed, int stage, boolean bony, int gone) {
        Cut other() {
            return new Cut(site, rough, seed + SEEDS, stage, bony, gone);
        }
    }

    /**
     * What is left of a part, in shares of its length from the top.
     *
     * @param upper the end at the top, or null; a head has its neck there
     * @param lower the one at the bottom; for a part that is gone the stump on what it sat on
     * @param hang  where it is cut almost through and hangs by its skin, or 0
     */
    public record Left(float from, float to, Cut upper, Cut lower, float hang, Cut torn) {
        boolean hidden() {
            return from >= to;
        }

        boolean head() {
            return upper != null && upper.site == NECK || lower != null && lower.site == NECK;
        }
    }

    static final int NECK = 4, WAIST = 5, HAND = 6, ROUGHEST = 3;
    /** Different ends of the same kind; more would only fill the memory. */
    static final int SEEDS = 16;
    /** Fingers of a hand, as bits. */
    static final int FIVE = 31;
    /** From here a bandage is one and no leftover. */
    private static final float CROOKED = 0.25f;
    private static final float BANDAGED = 0.02f, BLEEDS = 0.02f;

    /** The boxes of a part as they came, and what is left of them. */
    private record Boxes(List<ModelPart.Cube> whole, Map<Shape, List<ModelPart.Cube>> cut) {}

    private record Shape(Left left, int gore, boolean lower) {}

    private record Look(Map<String, Float> state, Map<String, Left> parts) {}

    private static final Map<ModelPart, Boxes> BOXES = new WeakHashMap<>();
    private static final Map<LivingEntity, Look> LOOKS = new WeakHashMap<>();
    /** The parts of models that do not belong to people, by name. */
    private static final Map<EntityModel<?>, Map<String, ModelPart>> NAMED = new WeakHashMap<>();

    // --- What is left --------------------------------------------------------

    /** For each part of the model that is no longer whole what is left of it. */
    static Map<String, Left> of(LivingEntity body) {
        var state = Injuries.of(body);
        var known = LOOKS.get(body);
        if (known != null && known.state == state) return known.parts;
        var parts = look(body, state);
        LOOKS.put(body, new Look(state, parts));
        return parts;
    }

    private static Map<String, Left> look(LivingEntity body, Map<String, Float> state) {
        if (state.keySet().stream().noneMatch(k -> k.endsWith(".lost") || k.endsWith(".digits") || k.endsWith(".hang"))) return Map.of();
        var anatomy = Anatomy.of(body);
        if (anatomy == null) return Map.of();
        boolean person = Gait.likePerson(body);
        Map<String, List<String>> groups = new HashMap<>();
        for (int i = 0; i < anatomy.regions().size(); i++) {
            String region = anatomy.regions().get(i);
            groups.computeIfAbsent(person ? Works.partOf(region) : anatomy.parts().get(i), p -> new ArrayList<>()).add(region);
        }
        Map<String, Left> result = new HashMap<>();
        var eye = new Eye(state, body.getUUID().hashCode(), Bodies.of(body) == Bodies.Kind.BONE);
        groups.forEach((part, regions) -> {
            boolean limb = part.startsWith("left_") || part.startsWith("right_");
            if (!limb && !part.equals("head") && !(person && part.equals("body"))) return;
            var left = part.equals("head") ? head(eye) : along(eye, regions, part.equals("body") ? WAIST : part.endsWith("arm") ? 0 : regions.size() > 1 ? 2 : 3);
            if (left != null) result.put(part, left);
        });
        return result;
    }

    private record Eye(Map<String, Float> state, int owner, boolean bony) {
        boolean lost(String region) {
            return state.containsKey(region + ".lost");
        }

        float of(String region, String channel) {
            return state.getOrDefault(region + channel, 0f);
        }

        Cut cut(String region, int site) {
            float piece = of(Pieces.PIECE, "");
            int packed = (int) piece - 1, seed = (piece > 0 ? packed : owner) ^ region.hashCode();
            boolean bleeds = of(region, ".bleed") > BLEEDS;
            int stage = bony || piece > 0 ? 0 : of(region, ".bandage") > BANDAGED ? bleeds ? 3 : 2 : lost(region) && of(region, ".lost") <= Vitals.GROWN_OVER ? 1 : 0;
            int rough = piece > 0 ? packed / SEEDS : Math.round(of(region, ".bite") * ROUGHEST);
            return new Cut(site, Math.min(rough, ROUGHEST), Math.floorMod(seed, SEEDS), stage, bony, 0);
        }
    }

    /** A head is there or not; what stays is the neck, on either side. */
    private static Left head(Eye eye) {
        boolean gone = eye.lost("head"), body = !eye.lost("chest");
        if (gone) return new Left(1, 0, null, body ? eye.cut("neck", NECK) : null, 0, null);
        return body ? null : new Left(0, 1, eye.cut("neck", NECK).other(), null, 0, null);
    }

    /** @param regions from the top down, each an equal share of the part */
    private static Left along(Eye eye, List<String> regions, int site) {
        int n = regions.size(), first = 0;
        while (first < n && eye.lost(regions.get(first))) first++;
        if (first == n) {
            float at = eye.of(regions.getFirst(), ".at") / n;
            return new Left(0, at, null, at > 0 ? eye.cut(regions.getFirst(), site) : null, 0, null);
        }
        String top = regions.get(first);
        float hang = eye.of(top, ".hang") > 0 ? (first + eye.of(top, ".at")) / n : 0, from = hang > 0 ? 0 : (first + eye.of(top, ".at")) / n;
        int last = first;
        while (last + 1 < n && !eye.lost(regions.get(last + 1))) {
            last++;
            if (eye.of(regions.get(last), ".hang") > 0) hang = (last + eye.of(regions.get(last), ".at")) / n;
        }
        boolean off = last + 1 < n;
        float to = off ? (last + 1 + eye.of(regions.get(last + 1), ".at")) / n : 1;
        int inside = site + (n > 1 ? 1 : 0), gone = Math.round(eye.of(regions.get(last), ".digits") * FIVE);
        var lower = off ? eye.cut(regions.get(last + 1), site == WAIST ? site : inside) : null;
        if (gone > 0 && lower == null) {
            var c = eye.cut(regions.get(last), HAND + (site < 2 ? 0 : 1));
            lower = new Cut(c.site, c.rough, c.seed, c.stage, c.bony, gone);
        }
        boolean whole = from == 0 && lower == null && hang == 0;
        if (whole && !eye.state.containsKey(Pieces.PIECE)) return null;
        var upper = from > 0 || eye.state.containsKey(Pieces.PIECE) && site != WAIST ? eye.cut(top, site == WAIST || first == 0 ? site : inside).other() : null;
        return new Left(from, to, upper, lower, hang, hang > 0 ? new Cut(site == WAIST ? site : hang * n < 1 ? site : inside, 2, 3, 0, eye.bony, 0) : null);
    }

    // --- Models --------------------------------------------------------------

    /** All players share one model, so this also puts back what the last one was missing. */
    public static void shorten(PlayerModel<?> model, LivingEntity body) {
        shorten((HumanoidModel<?>) model, body);
        // What was moved here after the game set the sleeves goes for the sleeves too.
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
        set(leftOf(model.body), true, model.jacket);
        set(leftOf(model.leftArm), true, model.leftSleeve);
        set(leftOf(model.rightArm), true, model.rightSleeve);
        set(leftOf(model.leftLeg), true, model.leftPants);
        set(leftOf(model.rightLeg), true, model.rightPants);
    }

    public static void shorten(HumanoidModel<?> model, LivingEntity body) {
        WheelchairView.pose(model, body);
        var left = of(body);
        set(left.get("head"), false, model.head);
        set(hat(left.get("head")), true, model.hat);
        set(left.get("body"), false, model.body);
        set(left.get("left_arm"), false, model.leftArm);
        set(left.get("right_arm"), false, model.rightArm);
        set(left.get("left_leg"), false, model.leftLeg);
        set(left.get("right_leg"), false, model.rightLeg);
        var state = Injuries.of(body);
        model.leftArm.zRot -= crooked(state, "left_forearm") + crooked(state, "left_upper_arm");
        model.rightArm.zRot += crooked(state, "right_forearm") + crooked(state, "right_upper_arm");
        model.leftLeg.zRot -= crooked(state, "left_shin") + crooked(state, "left_thigh");
        model.rightLeg.zRot += crooked(state, "right_shin") + crooked(state, "right_thigh");
        // Drawn out of its place by someone tearing at it: the skin and muscle stretch and shake before they give.
        float arm = stretch(state, "left_upper_arm", "left_forearm"), other = stretch(state, "right_upper_arm", "right_forearm");
        float leg = stretch(state, "left_thigh", "left_shin"), otherLeg = stretch(state, "right_thigh", "right_shin"), neck = stretch(state, "head", "neck");
        float shake = Mth.sin(body.tickCount * 3.1f) * 0.06f;
        if (arm > 0) {
            model.leftArm.zRot -= 0.4f * arm + shake * arm;
            model.leftArm.x += 1.3f * arm;
            model.leftArm.y += 0.8f * arm;
        }
        if (other > 0) {
            model.rightArm.zRot += 0.4f * other + shake * other;
            model.rightArm.x -= 1.3f * other;
            model.rightArm.y += 0.8f * other;
        }
        if (leg > 0) {
            model.leftLeg.y += 1.6f * leg;
            model.leftLeg.zRot -= 0.18f * leg + shake * leg;
        }
        if (otherLeg > 0) {
            model.rightLeg.y += 1.6f * otherLeg;
            model.rightLeg.zRot += 0.18f * otherLeg + shake * otherLeg;
        }
        if (neck > 0) {
            model.head.y -= 1.8f * neck;
            model.hat.y = model.head.y;
            model.head.zRot += shake * neck;
        }
        // A lamp that shines is held out along the look, as one aims it.
        for (var hand : net.minecraft.world.InteractionHand.values()) {
            if (!UvLight.on(body.getItemInHand(hand))) continue;
            boolean right = (hand == net.minecraft.world.InteractionHand.MAIN_HAND) == (body.getMainArm() == HumanoidArm.RIGHT);
            var aims = right ? model.rightArm : model.leftArm;
            aims.xRot = model.head.xRot - (float) Math.PI / 2;
            aims.yRot = model.head.yRot + (right ? -0.1f : 0.1f);
            aims.zRot = 0;
        }
        // Shaking with much blood gone or in great pain.
        if (body.isAlive() && (state.getOrDefault("vital.blood", 0f) > 0.25f || state.getOrDefault("vital.pain", 0f) > 0.75f)) {
            float shiver = 0.035f * Mth.sin(body.tickCount * 2.3f);
            model.leftArm.zRot += shiver;
            model.rightArm.zRot += shiver;
            model.head.zRot += shiver / 2;
        }
    }

    private static float stretch(Map<String, Float> state, String a, String b) {
        return Math.min(1, Math.max(state.getOrDefault(a + Grapple.STRETCH, 0f), state.getOrDefault(b + Grapple.STRETCH, 0f)));
    }

    /** How far a badly set bone turns its limb away from the body. */
    private static float crooked(Map<String, Float> state, String region) {
        float out = state.getOrDefault(region + ".crooked", 0f);
        // A joint out of place shows the same way; a finger does not.
        if (state.getOrDefault(region + ".dislocated", 0f) >= 1) out = 1;
        return CROOKED * Math.min(1, out);
    }

    /** A second layer is hidden with the head, but has no neck of its own. */
    private static Left hat(Left head) {
        return head == null || !head.hidden() ? null : NOTHING;
    }

    /** Every model that is not built like a person's. */
    public static void apply(EntityModel<?> model, LivingEntity body) {
        if (model instanceof HumanoidModel<?>) return;
        var left = of(body);
        if (left.isEmpty() && !NAMED.containsKey(model)) return;
        var parts = NAMED.computeIfAbsent(model, m -> PartPoser.capture(() -> m.renderToBuffer(new PoseStack(), Ragdoll.NOWHERE, 0, 0, -1)).visited.stream()
                .collect(Collectors.toMap(p -> ((PartPoser.Named) (Object) p).rhc$name(), p -> p, (a, b) -> a)));
        // Of a piece nothing is there but itself, what sits on it, and what holds it.
        var kept = !Pieces.is(body) ? null : parts.entrySet().stream().filter(e -> left.get(e.getKey()) instanceof Left l && !l.hidden()).map(Map.Entry::getValue).toList();
        parts.forEach((name, part) -> {
            boolean there = kept == null || kept.stream().anyMatch(k -> k.getAllParts().anyMatch(p -> p == part) || part.getAllParts().anyMatch(p -> p == k));
            set(there ? left.get(name) : NOTHING, false, part);
        });
    }

    /** How bright a blaze still burns, 0 to 1. */
    public static float flame(LivingEntity body) {
        return Math.clamp(Health.condition(body), 0.15f, 1);
    }

    /** Armour takes over the pose of the body under it, and here also what is missing. */
    public static void follow(HumanoidModel<?> body, HumanoidModel<?> worn) {
        set(hat(leftOf(body.head)), true, worn.head);
        set(hat(leftOf(body.head)), true, worn.hat);
        set(leftOf(body.body), true, worn.body);
        set(leftOf(body.leftArm), true, worn.leftArm);
        set(leftOf(body.rightArm), true, worn.rightArm);
        set(leftOf(body.leftLeg), true, worn.leftLeg);
        set(leftOf(body.rightLeg), true, worn.rightLeg);
    }

    public static boolean armLost(LivingEntity body, HumanoidArm arm) {
        return Vitals.armLost(body, arm);
    }

    static Left leftOf(ModelPart part) {
        return ((PartPoser.Named) (Object) part).rhc$left();
    }

    /** @param worn whether this is clothing over the part, which tears elsewhere */
    private static void set(Left left, boolean worn, ModelPart part) {
        if (left == null && leftOf(part) == null) return;
        ((PartPoser.Named) (Object) part).rhc$left(left);
        var boxes = BOXES.computeIfAbsent(part, l -> new Boxes(l.cubes, new HashMap<>()));
        part.cubes = left == null ? boxes.whole : left.hidden() || boxes.whole.isEmpty() ? List.of() : cut(boxes, left, worn, false);
    }

    /** The boxes below the place where a part hangs. */
    static List<ModelPart.Cube> hanging(ModelPart part, boolean worn) {
        var left = leftOf(part);
        return left == null || left.hang == 0 ? List.of() : cut(BOXES.get(part), left, worn, true);
    }

    /** The first box of a part as it was, or null. */
    static ModelPart.Cube box(ModelPart part) {
        var boxes = BOXES.get(part);
        return boxes == null || boxes.whole.isEmpty() ? null : boxes.whole.getFirst();
    }

    private static List<ModelPart.Cube> cut(Boxes boxes, Left left, boolean worn, boolean below) {
        var shape = new Shape(left, ClientConfig.GORE.get().ordinal(), below);
        var made = boxes.cut.get(shape);
        if (made != null) return made;
        var box = boxes.whole.getFirst();
        boolean hangs = left.hang > 0;
        var upper = hangs && below ? left.torn.other() : left.upper;
        var lower = hangs && !below ? left.torn : left.lower;
        float from = hangs && below ? left.hang : left.from, to = hangs && !below ? left.hang : left.to;
        var ends = new Stumps.End[] {end(left, upper, box), end(left, lower, box)};
        made = boxes.whole.stream().map(c -> shell(c, from, to, ends, worn)).toList();
        // Made while Rust rests, the ends are flat: made again when it is back.
        if (Engine.Part.GORE.ready()) boxes.cut.put(shape, made);
        return made;
    }

    private static Stumps.End end(Left left, Cut cut, ModelPart.Cube box) {
        return cut == null || left.head() ? null : Stumps.end(Stumps.key(cut, box, false));
    }

    /**
     * What is left of a box: its sides end where the skin or the cloth is torn, in as many columns as Rust says.
     *
     * @param ends at the top and at the bottom, or null where the box is whole
     */
    private static ModelPart.Cube shell(ModelPart.Cube c, float from, float to, Stumps.End[] ends, boolean worn) {
        float high = c.minY + (c.maxY - c.minY) * from, low = c.minY + (c.maxY - c.minY) * to;
        var any = ends[0] != null ? ends[0] : ends[1];
        List<ModelPart.Polygon> faces = new ArrayList<>();
        for (var face : c.polygons) {
            var n = face.normal;
            float top = Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
            for (var v : face.vertices) {
                top = Math.min(top, v.pos.y);
                bottom = Math.max(bottom, v.pos.y);
            }
            if (bottom - top < 0.01f) {
                var end = ends[n.y <= 0 ? 0 : 1];
                if (end == null) faces.add(face);
                // A flat end: no more than a side of the box.
                else if (end.flat()) faces.add(part(face, 0, 1, 0, 0, n.y <= 0 ? high : low, n.y <= 0 ? high : low));
                continue;
            }
            boolean across = Math.abs(n.z) > 0.5f;
            int side = across ? n.z < 0 ? 0 : 1 : n.x < 0 ? 2 : 3, columns = any == null ? 1 : any.columns(side);
            for (int k = 0; k < columns; k++) {
                float up = Math.max(top, ends[0] == null ? high : high - ends[0].high(side, k, worn)), down = Math.min(bottom + 2, ends[1] == null ? low : low + ends[1].high(side, k, worn));
                if (down > up) faces.add(part(face, k / (float) columns, (k + 1) / (float) columns, top, bottom, up, down));
            }
        }
        var cube = new ModelPart.Cube(0, 0, c.minX, high, c.minZ, c.maxX - c.minX, low - high, c.maxZ - c.minZ, 0, 0, 0, false, 64, 64, Set.of());
        cube.polygons = faces.toArray(ModelPart.Polygon[]::new);
        return cube;
    }

    /** The piece of a side between two shares of its width and two heights, with the same picture on it. */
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

    private static final Left NOTHING = new Left(1, 0, null, null, 0, null);

    private Limbs() {}
}
