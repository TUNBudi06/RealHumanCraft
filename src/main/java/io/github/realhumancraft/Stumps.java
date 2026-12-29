package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.LivingEntity;

/** The flesh and bone at the end of severed limbs. Rust shapes each kind of end once (native/gore); this keeps and draws it. */
final class Stumps<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    static final ResourceLocation PICTURE = Injuries.id("textures/entity/gore.png");
    /** Must match native/gore/src/lib.rs. */
    private static final int INPUT = 10, HEAD = 3, QUAD = 25, ROOM = 40_000;
    /** The wet blood in the picture, and how far it stands off the skin and the cloth. */
    private static final float WET_U = 0.75f, WET_V = 0.75f, OFF = 0.02f, SLEEVE = 0.25f;
    /** Blocks from which a simpler shape is enough. */
    private static final double FAR = 20;
    /** Width of a neck in pixels, and how far it stands out. */
    private static final float THROAT = 4, NAPE = 0.9f;
    /** Blood that no longer flows, and the flesh of the undead. */
    private static final int DRIED = 0xFF9C8278, ROTTEN = 0xFFA8A078;

    record Key(Limbs.Cut cut, float wide, float deep, int gore, boolean far) {}

    /**
     * One end as Rust made it.
     *
     * @param edges for the skin and for clothes: how far each column around the limb reaches, then how far blood ran up
     */
    record End(int nx, int nz, float[] edges, float[] quads) {
        /** For when Rust is away. */
        static final End FLAT = new End(1, 1, new float[16], new float[0]);

        boolean flat() {
            return quads.length == 0;
        }

        /** Sides: front, back, right, left; as Edge in Rust has them. */
        int columns(int side) {
            return side < 2 ? nx : nz;
        }

        private int at(int side, int k) {
            return k + (side > 0 ? nx : 0) + (side > 1 ? nx : 0) + (side > 2 ? nz : 0);
        }

        float high(int side, int k, boolean worn) {
            return edges[at(side, k) + (worn ? edges.length / 2 : 0)];
        }

        float wet(int side, int k, boolean worn) {
            return edges[at(side, k) + edges.length / 4 + (worn ? edges.length / 2 : 0)];
        }
    }

    private static final Map<Key, End> ENDS = new HashMap<>();
    private static final ByteBuffer IN = Engine.buffer(INPUT), OUT = Engine.buffer(ROOM);

    Stumps(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    static Key key(Limbs.Cut cut, ModelPart.Cube box, boolean far) {
        if (cut.site() == Limbs.NECK) return new Key(cut, THROAT, THROAT, ClientConfig.GORE.get().ordinal(), far);
        return new Key(cut, box.maxX - box.minX, box.maxZ - box.minZ, ClientConfig.GORE.get().ordinal(), far);
    }

    static End end(Key key) {
        var known = ENDS.get(key);
        if (known != null) return known;
        if (!Engine.Part.GORE.ready()) return End.FLAT;
        var c = key.cut;
        IN.asFloatBuffer().put(new float[] {c.site(), key.wide, key.deep, c.rough() / (float) Limbs.ROUGHEST, c.seed(), c.stage(), c.bony() ? 1 : 0, key.gore, key.far ? 1 : 0, c.gone()});
        int written = NativeEngine.goreEnd(IN, OUT, ROOM);
        if (written < HEAD) {
            Engine.Part.GORE.failed(written);
            return End.FLAT;
        }
        var numbers = OUT.asFloatBuffer();
        int nx = (int) numbers.get(1), nz = (int) numbers.get(2);
        float[] edges = new float[8 * (nx + nz)], quads = new float[(int) numbers.get(0) * QUAD];
        numbers.get(HEAD, edges).get(HEAD + edges.length, quads);
        var end = new End(nx, nz, edges, quads);
        ENDS.put(key, end);
        return end;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float a, float b, float partial, float c, float d, float e) {
        draw(getParentModel(), pose, buffers, light, body, getTextureLocation(body));
    }

    static void draw(EntityModel<?> model, PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body, ResourceLocation skin) {
        if (body.isInvisible() || Limbs.of(body).isEmpty()) return;
        RealHumanCraft.timed(Cost.GORE, () -> {
            for (var f : PartPoser.capture(() -> model.renderToBuffer(pose, Ragdoll.NOWHERE, 0, 0, -1)).cut) {
                draw(f, model instanceof PlayerModel<?> p && sleeve(p, f.part()) instanceof ModelPart s && s.visible, model instanceof HumanoidModel<?>, pose, buffers, light, body, skin);
            }
        });
    }

    /** @param upright whether the neck of this body points up instead of to the front */
    static void draw(PartPoser.Found part, boolean sleeve, boolean upright, PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body, ResourceLocation skin) {
        var left = Limbs.leftOf(part.part());
        var box = Limbs.box(part.part());
        if (left == null || box == null) return;
        // Before the next: taking another picture's buffer ends the one that is being filled.
        ProstheticView.draw(part, left, box, pose, buffers, light, body);
        boolean far = body.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > FAR * FAR;
        var show = new Show(part, box, sleeve, tone(body, skin, box), body, far, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PICTURE)), light);
        if (left.head()) {
            show.neck(left.hidden() ? left.lower() : left.upper(), left.hidden(), upright);
            return;
        }
        float high = box.maxY - box.minY;
        if (left.upper() != null) show.end(left.upper(), box.minY + left.from() * high, -1, false);
        if (left.lower() != null) show.end(left.lower(), box.minY + left.to() * high, 1, left.hang() > 0);
        if (left.hang() == 0) return;
        show.end(left.torn(), box.minY + left.hang() * high, 1, false);
        show.end(left.torn().other(), box.minY + left.hang() * high, -1, true);
    }

    private record Show(PartPoser.Found part, ModelPart.Cube box, boolean sleeve, int tone, LivingEntity body, boolean far, PoseStack pose, VertexConsumer out, int light) {
        /** @param way 1 for an end that points down the part, -1 for one at its top */
        void end(Limbs.Cut cut, float y, int way, boolean hangs) {
            pose.pushPose();
            pose.last().pose().set(part.pose());
            pose.last().pose().normal(pose.last().normal());
            PartPoser.end(part.part(), y, hangs, pose.last());
            pose.last().pose().translate(box.minX / 16, y / 16, box.minZ / 16).scale(1, way, 1);
            pose.last().pose().normal(pose.last().normal());
            int color = color(body, cut);
            show(Stumps.end(key(cut, box, far)), tone, color, pose.last(), out, light);
            var edge = Stumps.end(key(cut, box, false));
            float wide = box.maxX - box.minX, deep = box.maxZ - box.minZ, room = way > 0 ? y - box.minY : box.maxY - y;
            wet(edge, wide, deep, room, 0, false, color, pose.last(), out, light);
            if (sleeve) wet(edge, wide, deep, room, SLEEVE, true, color, pose.last(), out, light);
            pose.popPose();
        }

        /** Where the head turns: on the body it points away from it, on the head towards it. */
        void neck(Limbs.Cut cut, boolean onBody, boolean upright) {
            if (cut == null) return;
            pose.pushPose();
            pose.last().pose().set(part.pose());
            PartPoser.end(part.part(), 0, false, pose.last());
            var p = pose.last().pose();
            // From here y points out of the end.
            if (!upright) p.rotateX((float) Math.PI / -2);
            if (onBody == upright) p.scale(1, -1, 1);
            p.translate(-THROAT / 32, NAPE / 16, -THROAT / 32);
            p.normal(pose.last().normal());
            show(Stumps.end(key(cut, box, far)), tone, color(body, cut), pose.last(), out, light);
            pose.popPose();
        }
    }

    static ModelPart sleeve(PlayerModel<?> m, ModelPart limb) {
        return limb == m.body ? m.jacket : limb == m.head ? null : limb == m.leftArm ? m.leftSleeve : limb == m.rightArm ? m.rightSleeve : limb == m.leftLeg ? m.leftPants : m.rightPants;
    }

    static int tone(LivingEntity body, ResourceLocation skin, ModelPart.Cube box) {
        int bgr = body instanceof AbstractClientPlayer p ? Skin.tone(p) : -1;
        if (bgr == -1) {
            // Just above the cut.
            var corner = box.polygons[box.polygons.length - 1].vertices;
            float u = 0, v = 0;
            for (var c : corner) {
                u += c.u / 4;
                v = Math.max(v, c.v);
            }
            bgr = Skin.tone(skin, u, v - 0.02f);
        }
        return FastColor.ARGB32.color(255, bgr & 255, bgr >> 8 & 255, bgr >> 16 & 255);
    }

    private static int color(LivingEntity body, Limbs.Cut cut) {
        int color = cut.stage() == 0 && !cut.bony() && !Vitals.bleeding(body) ? DRIED : -1;
        return Bodies.of(body) == Bodies.Kind.UNDEAD && cut.stage() == 0 ? FastColor.ARGB32.multiply(color, ROTTEN) : color;
    }

    /** The pose has the corner of the box where it is cut, and y pointing out of it. */
    private static void show(End end, int tone, int color, PoseStack.Pose pose, VertexConsumer out, int light) {
        show(end.quads, 0, tone, color, pose, out, light);
    }

    static void show(float[] q, int from, int tone, int color, PoseStack.Pose pose, VertexConsumer out, int light) {
        for (int i = from; i + QUAD <= q.length; i += QUAD) {
            int tint = shade(q[i + 24] > 0 ? tone : color, q[i + 23]);
            for (int k = i; k < i + 20; k += 5) vertex(out, pose, q[k], q[k + 1], q[k + 2], tint, q[k + 3], q[k + 4], light, q[i + 20], q[i + 21], q[i + 22]);
        }
    }

    /** Blood that ran along the outside from the edge, at most {@code room} pixels. */
    private static void wet(End end, float wide, float deep, float room, float grown, boolean worn, int color, PoseStack.Pose pose, VertexConsumer out, int light) {
        if (end.flat()) return;
        float off = grown + OFF;
        for (int side = 0; side < 4; side++) {
            int columns = end.columns(side);
            boolean across = side < 2;
            float step = ((across ? wide : deep) + 2 * grown) / columns, flat = side % 2 == 0 ? -off : (across ? deep : wide) + off;
            float nx = across ? 0 : side == 2 ? -1 : 1, nz = across ? side == 0 ? -1 : 1 : 0;
            for (int k = 0; k < columns; k++) {
                float wet = end.wet(side, k, worn);
                if (wet <= 0) continue;
                float low = end.high(side, k, worn), high = Math.max(-room, low - wet), a = k * step - grown;
                if (high >= low) continue;
                for (int i = 0; i < 4; i++) {
                    float s = i == 1 || i == 2 ? 1 : 0, t = i < 2 ? 0 : 1, along = a + s * step, y = high + (low - high) * t;
                    vertex(out, pose, across ? along : flat, y, across ? flat : along, color, WET_U + (0.5f + (k + s) * step * 4) / 128, WET_V + (0.5f + (low - y) * 4) / 128, light, nx, 0, nz);
                }
            }
        }
    }

    private static int shade(int color, float light) {
        int grey = (int) (light * 255);
        return FastColor.ARGB32.multiply(color, FastColor.ARGB32.color(255, grey, grey, grey));
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, int color, float u, float v, int light, float nx, float ny, float nz) {
        out.addVertex(pose, x / 16, y / 16, z / 16).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
