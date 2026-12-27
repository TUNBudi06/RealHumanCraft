package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.List;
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
    private static final int INPUT = 9, HEAD = 3, QUAD = 25, ROOM = 40_000;
    /** The wet blood in the picture, and how far it stands off the skin and the cloth. */
    private static final float WET_U = 0.75f, WET_V = 0.75f, OFF = 0.02f, SLEEVE = 0.25f;
    /** Blocks from which a simpler shape is enough. */
    private static final double FAR = 20;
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
        return new Key(cut, box.maxX - box.minX, box.maxZ - box.minZ, ClientConfig.GORE.get().ordinal(), far);
    }

    static End end(Key key) {
        var known = ENDS.get(key);
        if (known != null) return known;
        if (!Engine.Part.GORE.ready()) return End.FLAT;
        var c = key.cut;
        IN.asFloatBuffer().put(new float[] {c.site(), key.wide, key.deep, c.rough() / (float) Limbs.ROUGHEST, c.seed(), c.stage(), c.bony() ? 1 : 0, key.gore, key.far ? 1 : 0});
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
        if (body.isInvisible() || !(model instanceof HumanoidModel<?> m)) return;
        var limbs = List.of(m.leftArm, m.rightArm, m.leftLeg, m.rightLeg);
        if (limbs.stream().allMatch(l -> Limbs.cutOf(l) == null)) return;
        RealHumanCraft.timed(Cost.GORE, () -> {
            for (var f : PartPoser.capture(() -> model.renderToBuffer(pose, Ragdoll.NOWHERE, 0, 0, -1)).parts) {
                if (limbs.contains(f.part())) draw(f, m instanceof PlayerModel<?> p && sleeve(p, f.part()).visible, pose, buffers, light, body, skin);
            }
        });
    }

    static void draw(PartPoser.Found limb, boolean sleeve, PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body, ResourceLocation skin) {
        var cut = Limbs.cutOf(limb.part());
        if (cut == null) return;
        boolean far = body.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > FAR * FAR;
        var box = limb.part().cubes.getFirst();
        pose.pushPose();
        pose.last().pose().set(limb.pose());
        PartPoser.bend(limb.part(), box.maxY, pose.last());
        pose.last().pose().normal(pose.last().normal());
        show(end(key(cut, box, far)), end(key(cut, box, false)), box, sleeve, tone(body, skin, box), color(body, cut), pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(PICTURE)), light);
        pose.popPose();
    }

    private static ModelPart sleeve(PlayerModel<?> m, ModelPart limb) {
        return limb == m.leftArm ? m.leftSleeve : limb == m.rightArm ? m.rightSleeve : limb == m.leftLeg ? m.leftPants : m.rightPants;
    }

    private static int tone(LivingEntity body, ResourceLocation skin, ModelPart.Cube box) {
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

    /** @param edge the shape near by, which the skin always has */
    private static void show(End end, End edge, ModelPart.Cube box, boolean sleeve, int tone, int color, PoseStack.Pose pose, VertexConsumer out, int light) {
        float[] q = end.quads;
        for (int i = 0; i < q.length; i += QUAD) {
            int tint = shade(q[i + 24] > 0 ? tone : color, q[i + 23]);
            for (int k = i; k < i + 20; k += 5) {
                vertex(out, pose, box.minX + q[k], box.maxY + q[k + 1], box.minZ + q[k + 2], tint, q[k + 3], q[k + 4], light, q[i + 20], q[i + 21], q[i + 22]);
            }
        }
        wet(edge, box, 0, false, color, pose, out, light);
        if (sleeve) wet(edge, box, SLEEVE, true, color, pose, out, light);
    }

    /** Blood that ran up the outside from the edge. */
    private static void wet(End end, ModelPart.Cube box, float grown, boolean worn, int color, PoseStack.Pose pose, VertexConsumer out, int light) {
        if (end.flat()) return;
        float off = grown + OFF, x0 = box.minX - grown, x1 = box.maxX + grown, z0 = box.minZ - grown, z1 = box.maxZ + grown;
        for (int side = 0; side < 4; side++) {
            int columns = end.columns(side);
            boolean across = side < 2;
            float from = across ? x0 : z0, wide = ((across ? x1 : z1) - from) / columns;
            float flat = switch (side) {
                case 0 -> box.minZ - off;
                case 1 -> box.maxZ + off;
                case 2 -> box.minX - off;
                default -> box.maxX + off;
            };
            float nx = across ? 0 : side == 2 ? -1 : 1, nz = across ? side == 0 ? -1 : 1 : 0;
            for (int k = 0; k < columns; k++) {
                float wet = end.wet(side, k, worn);
                if (wet <= 0) continue;
                float low = box.maxY + end.high(side, k, worn), high = Math.max(box.minY, low - wet), a = from + k * wide;
                for (int i = 0; i < 4; i++) {
                    float s = i == 1 || i == 2 ? 1 : 0, t = i < 2 ? 0 : 1, along = a + s * wide, y = high + (low - high) * t;
                    vertex(out, pose, across ? along : flat, y, across ? flat : along, color, WET_U + (0.5f + (k + s) * wide * 4) / 128, WET_V + (0.5f + (low - y) * 4) / 128, light, nx, 0, nz);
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
