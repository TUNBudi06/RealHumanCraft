package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;

/** Dents, cuts, holes and soot, drawn on the armour where it was hit. */
final class Battered<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation PICTURE = Injuries.id("textures/entity/dents.png");
    private static final int LOOKS = 5;
    /** Pixels armour stands off the skin, for trousers and for the rest, and a mark off the armour. */
    private static final float INNER = 0.5f, OUTER = 1, OFF = 0.04f;
    /** Half of the width of a mark in pixels: at least, and as much more for the worst. */
    private static final float LEAST = 0.9f, MORE = 1.7f;

    Battered(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float a, float b, float partial, float c, float d, float e) {
        if (body.isInvisible()) return;
        List<PartPoser.Found> parts = null;
        for (var slot : Armor.SLOTS) {
            for (var mark : Armor.dents(Dressing.worn(body, slot))) {
                if (parts == null) parts = PartPoser.capture(() -> getParentModel().renderToBuffer(pose, Ragdoll.NOWHERE, 0, 0, -1)).parts;
                String name = Marks.PARTS.get(mark.part());
                for (var f : parts) {
                    if (!((PartPoser.Named) (Object) f.part()).rhc$name().equals(name)) continue;
                    pose.pushPose();
                    pose.last().pose().set(f.pose());
                    draw(mark, f.part(), slot == EquipmentSlot.LEGS ? INNER : OUTER, pose, buffers.getBuffer(RenderType.entityTranslucent(PICTURE)), light);
                    pose.popPose();
                    break;
                }
            }
        }
    }

    private static void draw(Marks.Mark m, ModelPart part, float thick, PoseStack pose, VertexConsumer out, int light) {
        var c = part.cubes.getFirst();
        float half = LEAST + MORE * m.size();
        float x = (float) m.spot().x, y = 1 - (float) m.spot().y, z = 1 - (float) m.spot().z;
        // Models have y down and the back at z; the mark goes on the nearest side.
        float[] away = {x, 1 - x, z, 1 - z};
        int side = 0;
        for (int i = 1; i < 4; i++) if (away[i] < away[side]) side = i;
        boolean front = side > 1;
        float sign = side % 2 == 0 ? -1 : 1;
        float lo = front ? c.minX : c.minZ, hi = front ? c.maxX : c.maxZ, share = front ? x : z;
        float along = inside(lo + share * (hi - lo), lo - thick + half, hi + thick - half), down = inside(c.minY + y * (c.maxY - c.minY), c.minY - thick + half, c.maxY + thick - half);
        float flat = (sign < 0 ? (front ? c.minZ : c.minX) - thick - OFF : (front ? c.maxZ : c.maxX) + thick + OFF);
        PartPoser.bend(part, down, pose.last());
        // Turned by its own number, so no two look the same.
        double turn = m.seed() % 360 * Math.PI / 180;
        var normal = front ? new Vector3f(0, 0, sign) : new Vector3f(sign, 0, 0);
        for (int i = 0; i < 4; i++) {
            float u = i == 0 || i == 3 ? -1 : 1, v = i < 2 ? -1 : 1;
            float s = (float) (u * Math.cos(turn) - v * Math.sin(turn)) * half, t = (float) (u * Math.sin(turn) + v * Math.cos(turn)) * half;
            float p = Math.clamp(along + s, lo - thick, hi + thick), q = Math.clamp(down + t, c.minY - thick, c.maxY + thick);
            out.addVertex(pose.last(), (front ? p : flat) / 16, q / 16, (front ? flat : p) / 16).setColor(-1).setUv((m.kind() + (u + 1) / 2) / LOOKS, (v + 1) / 2)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), normal.x, normal.y, normal.z);
        }
    }

    private static float inside(float value, float lo, float hi) {
        return lo > hi ? (lo + hi) / 2 : Math.clamp(value, lo, hi);
    }
}
