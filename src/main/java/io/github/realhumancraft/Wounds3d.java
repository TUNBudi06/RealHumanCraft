package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import org.joml.Matrix4f;

/** Wounds with depth on the skin, where the marks of a body are; Rust shapes them. */
final class Wounds3d<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    /** Must match native/gore/src/wound.rs. */
    private static final int INPUT = 9, ROOM = 60_000, KEPT = 512;
    private static final int BRUISED = 0xFF604070, UNDEAD = 0xFF7A6250;
    /** Pixels a wound stands off the skin, and more when a second layer of the skin is worn. */
    private static final float OFF = 0.03f, SLEEVE = 0.25f;

    private record Key(int kind, int size, int depth, int left, int flags, int seed, int gore, int bone, int inside) {}

    private static final Map<Key, float[]> SHAPES = new HashMap<>();
    private static final ByteBuffer IN = Engine.buffer(INPUT), OUT = Engine.buffer(ROOM);
    /** The picture being drawn, and how many bodies got depth in it. */
    private static long picture;
    private static int drawn;
    /** How far a shape reaches across, so that it is not looked for again each picture. */
    private static final Map<float[], Float> REACH = new java.util.IdentityHashMap<>();
    /** For when Rust is away. */
    private static final float[] NONE = {0};

    Wounds3d(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float a, float b, float partial, float c, float d, float e) {
        draw(getParentModel(), pose, buffers, light, body, getTextureLocation(body));
    }

    static void draw(EntityModel<?> model, PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body, ResourceLocation skin) {
        if (body.isInvisible() || Marks.of(body).isEmpty() && !Works.treated(body)
                && Injuries.of(body).keySet().stream().noneMatch(k -> k.endsWith(".bandage") || k.endsWith(".tourniquet") || k.endsWith(".splint") || k.endsWith(".cast"))) return;
        var parts = PartPoser.capture(() -> model.renderToBuffer(pose, Ragdoll.NOWHERE, 0, 0, -1)).parts;
        draw(parts, model instanceof PlayerModel<?> p && Stumps.sleeve(p, p.body).visible, pose, buffers, light, body, skin);
    }

    static void draw(List<PartPoser.Found> parts, boolean sleeve, PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body, ResourceLocation skin) {
        var marks = Marks.of(body);
        if (body.isInvisible() || !ClientConfig.DEPTH.get()) return;
        // From afar the painted wound is enough; nearer still when pictures come slowly.
        int seen = Cost.GORE.pick(20, 14, 10, 6);
        if (body.distanceToSqr(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > seen * seen) return;
        // A crowd of the wounded would cost more than anyone sees: only so many each picture.
        if (picture != Cost.Side.CLIENT.pictures) {
            picture = Cost.Side.CLIENT.pictures;
            drawn = 0;
        }
        if (++drawn > Cost.GORE.pick(16, 10, 6, 3)) return;
        RealHumanCraft.timed(Cost.GORE, () -> {
            var state = Injuries.of(body);
            // A broken bone and what is inside show at one wound of a region only.
            var shown = new HashSet<String>();
            var out = buffers.getBuffer(RenderType.entityCutoutNoCull(Stumps.PICTURE));
            for (var e : state.entrySet()) {
                if (!e.getKey().endsWith(".bandage") || e.getValue() <= 0) continue;
                String region = e.getKey().substring(0, e.getKey().length() - 8);
                if (state.containsKey(region + ".lost")) continue;
                for (var f : parts) {
                    if (Wear.cube(f, Works.partOf(region)) instanceof ModelPart.Cube box) wrap(region, state.getOrDefault(region + ".bleed", 0f) > 0.05f, f, box, pose, out, light);
                }
            }
            for (var mark : marks) {
                if (mark.part() > 0 && state.containsKey(mark.region() + ".lost") || covered(body, mark.part())) continue;
                String name = Marks.PARTS.get(mark.part());
                for (var f : parts) {
                    if (!(Wear.cube(f, name) instanceof ModelPart.Cube box)) continue;
                    draw(mark, state, shown, f, box, sleeve && mark.part() > 0, pose, out, light, body, skin);
                    break;
                }
            }
            Wear.draw(parts, sleeve, pose, buffers, light, body);
        });
    }

    /** A band of cloth around the part of the limb that is this region, soaked while it still bleeds. */
    private static void wrap(String region, boolean soaked, PartPoser.Found found, ModelPart.Cube box, PoseStack pose, VertexConsumer out, int light) {
        // Where along the part it lies, from its top.
        float from = region.endsWith("forearm") || region.endsWith("shin") ? 0.55f : region.equals("belly") ? 0.55f : region.equals("head") ? 0.1f : region.equals("neck") ? 0.8f : 0.15f;
        float top = box.minY + from * (box.maxY - box.minY), bottom = top + 0.3f * (box.maxY - box.minY), out1 = SLEEVE + 0.12f;
        pose.pushPose();
        pose.last().pose().set(found.pose());
        PartPoser.bend(found.part(), (top + bottom) / 2, pose.last());
        float x0 = box.minX - out1, x1 = box.maxX + out1, z0 = box.minZ - out1, z1 = box.maxZ + out1;
        float[][] corners = {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
        float u = soaked ? 0.5f : 0.25f;
        for (int side = 0; side < 4; side++) {
            float[] a = corners[side], b = corners[(side + 1) % 4];
            float nx = side == 1 ? 1 : side == 3 ? -1 : 0, nz = side == 0 ? -1 : side == 2 ? 1 : 0;
            for (int i = 0; i < 4; i++) {
                float[] p = i == 1 || i == 2 ? b : a;
                out.addVertex(pose.last(), p[0] / 16, (i < 2 ? top : bottom) / 16, p[1] / 16).setColor(-1).setUv(u + (i == 1 || i == 2 ? 0.24f : 0.01f), i < 2 ? 0.76f : 0.99f)
                        .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), nx, 0, nz);
            }
        }
        pose.popPose();
    }

    static boolean covered(LivingEntity body, int part) {
        if (BodyScreen.bare()) return false;
        var slot = part == 0 ? EquipmentSlot.HEAD : part < 4 ? EquipmentSlot.CHEST : EquipmentSlot.LEGS;
        return Dressing.worn(body, slot).getItem() instanceof ArmorItem;
    }

    private static void draw(Marks.Mark m, Map<String, Float> state, HashSet<String> shown, PartPoser.Found found, ModelPart.Cube box, boolean sleeve, PoseStack pose, VertexConsumer out, int light, LivingEntity body, ResourceLocation skin) {
        String region = m.region();
        float left = m.left(state), muscle = state.getOrDefault(region + ".muscle", 0f), broken = state.getOrDefault(region + ".bone", 0f);
        boolean open = left > 0 && (m.kind() == 1 || m.kind() == 2 || m.kind() == 4);
        int inside = !open ? 0 : region.equals("chest") && muscle >= 0.7f ? 1 : region.equals("belly") && muscle >= 0.7f ? 2 : region.equals("head") && broken >= 0.5f ? 3 : 0;
        int bone = open && broken >= 1 && m.part() > 0 ? 1 : 0;
        if ((bone > 0 || inside > 0) && !shown.add(region)) bone = inside = 0;
        int flags = (m.seed() >> 20 & 1) | ((m.seed() & Marks.CLAWS) != 0 ? 2 : 0) | (m.stitched() ? 4 : 0);
        float[] quads = shape(new Key(m.kind(), Math.round(m.size() * 16), Math.round(Math.clamp(Math.max(m.peak(), muscle), 0, 1) * 8),
                (int) Math.ceil(left * 8), flags, m.seed(), ClientConfig.GORE.get().ordinal(), bone, inside));
        if (quads.length <= 1) return;

        float x = (float) m.spot().x, y = 1 - (float) m.spot().y, z = 1 - (float) m.spot().z;
        // Models have y down and the back at z; the wound goes on the nearest side.
        float[] away = {x, 1 - x, z, 1 - z};
        int side = 0;
        for (int i = 1; i < 4; i++) if (away[i] < away[side]) side = i;
        boolean front = side > 1;
        float sign = side % 2 == 0 ? -1 : 1;
        float lo = front ? box.minX : box.minZ, hi = front ? box.maxX : box.maxZ;
        // Narrowed to fit the face, so that nothing hangs in the air beside the limb.
        float reach = REACH.computeIfAbsent(quads, q -> {
            float most = 0;
            for (int i = 1; i + 25 <= q.length; i += 25) for (int k = i; k < i + 20; k += 5) most = Math.max(most, Math.abs(q[k]));
            return most;
        });
        float narrow = Math.min(1, (hi - lo) / 2 / reach), along = Math.clamp(lo + (front ? x : z) * (hi - lo), lo + reach * narrow, Math.max(lo + reach * narrow, hi - reach * narrow)), down = inset(box.minY + y * (box.maxY - box.minY), box.minY, box.maxY);
        float flat = (sign < 0 ? (front ? box.minZ : box.minX) : (front ? box.maxZ : box.maxX)) + sign * (OFF + (sleeve ? SLEEVE : 0));

        pose.pushPose();
        pose.last().pose().set(found.pose());
        PartPoser.bend(found.part(), down, pose.last());
        // The patch has x across the face, y out of it and z down the limb.
        var basis = front ? new Matrix4f(1, 0, 0, 0, 0, 0, sign, 0, 0, 1, 0, 0, along / 16, down / 16, flat / 16, 1)
                : new Matrix4f(0, 0, 1, 0, sign, 0, 0, 0, 0, 1, 0, 0, flat / 16, down / 16, along / 16, 1);
        pose.mulPose(basis);
        pose.scale(narrow, 1, 1);
        int tone = Stumps.tone(body, skin, box);
        if (m.kind() == 0) tone = FastColor.ARGB32.lerp(0.45f * left, tone, BRUISED);
        // A zombie's wounds are dark and dry inside: old blood that no longer runs.
        Stumps.show(quads, 1, tone, Bodies.of(body) == Bodies.Kind.UNDEAD ? UNDEAD : -1, pose.last(), out, light);
        pose.popPose();
    }

    private static float inset(float at, float lo, float hi) {
        return hi - lo <= 2 ? (lo + hi) / 2 : Math.clamp(at, lo + 1, hi - 1);
    }

    private static float[] shape(Key k) {
        var known = SHAPES.get(k);
        if (known != null) return known;
        if (!Engine.Part.GORE.ready()) return NONE;
        IN.asFloatBuffer().put(new float[] {k.kind, k.size / 16f, k.depth / 8f, k.left / 8f, k.flags, k.seed & 0xFFFFF, k.gore, k.bone, k.inside});
        int written = NativeEngine.goreWound(IN, OUT, ROOM);
        if (written < 1) {
            Engine.Part.GORE.failed(written);
            return NONE;
        }
        var made = new float[written];
        OUT.asFloatBuffer().get(made);
        if (SHAPES.size() >= KEPT) {
            SHAPES.clear();
            REACH.clear();
        }
        SHAPES.put(k, made);
        return made;
    }
}
