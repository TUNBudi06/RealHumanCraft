package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Tourniquets, splints and plaster casts with depth on the limbs, and the antiseptic stain of creatures whose skin is not painted.
 * Drawn by {@link Wounds3d}, so armour, distance and the setting for depth hide them like the wounds. Everything is in
 * the pixels of a model's part.
 */
final class Wear {
    /** Made by art-source/firstaid.py, in tiles of 8 pixels, four to a row. */
    static final ResourceLocation PICTURE = Injuries.id("textures/entity/wear.png");
    static final int STRAP = 0, ROD = 1, CLIP = 2, WOOD = 3, CLOTH = 4, IODINE = 5, WHITE = 11;
    /** How far things stand off the skin, and more over a second layer of the skin. */
    private static final float OFF = 0.3f, SLEEVE = 0.25f;

    /** The part of a model that a region is on, between its top and bottom. */
    record Limb(PartPoser.Found found, float x0, float x1, float z0, float z1, float top, float bottom) {}

    /** The box of a part that carries {@code name}. */
    static ModelPart.Cube cube(PartPoser.Found f, String name) {
        var cubes = f.part().cubes;
        return !cubes.isEmpty() && ((PartPoser.Named) (Object) f.part()).rhc$name().equals(name) ? cubes.getFirst() : null;
    }

    private static Limb limb(List<PartPoser.Found> parts, String region) {
        String name = Works.partOf(region);
        boolean low = region.endsWith("forearm") || region.endsWith("shin");
        for (var f : parts) {
            var box = cube(f, name);
            if (box == null) continue;
            float middle = (box.minY + box.maxY) / 2;
            return new Limb(f, box.minX, box.maxX, box.minZ, box.maxZ, low ? middle : box.minY, low ? box.maxY : middle);
        }
        return null;
    }

    static void draw(List<PartPoser.Found> parts, boolean sleeve, PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body) {
        var anatomy = Anatomy.of(body);
        if (anatomy == null) return;
        var state = Injuries.of(body);
        VertexConsumer out = null;
        for (String region : anatomy.regions()) {
            if (!region.contains("arm") && !region.contains("thigh") && !region.contains("shin") || state.containsKey(region + ".lost")) continue;
            if (Wounds3d.covered(body, Marks.PARTS.indexOf(Works.partOf(region)))) continue;
            // While it is being put on, it appears piece by piece.
            float tying = state.containsKey(region + ".tourniquet") ? -1 : Works.progress(body, Actions.Kind.TOURNIQUET, region);
            float splinting = state.containsKey(region + ".splint") ? -1 : Works.progress(body, Actions.Kind.SPLINT, region);
            float cast = state.getOrDefault(region + ".cast", 0f), casting = cast > 0 ? -1 : Works.progress(body, Actions.Kind.CAST, region);
            float untying = Works.progress(body, Actions.Kind.UNTIE, region);
            // Untied, the strap goes with the hand that draws it away.
            boolean tied = (state.containsKey(region + ".tourniquet") || tying >= 0.5f) && untying < 0.6f;
            boolean plastered = cast > 0 || casting >= 0.5f, splinted = !plastered && (state.containsKey(region + ".splint") || splinting >= 0.25f);
            if (!tied && !splinted && !plastered) continue;
            var limb = limb(parts, region);
            if (limb == null) continue;
            if (out == null) out = buffers.getBuffer(RenderType.entityCutoutNoCull(PICTURE));
            var bone = pose(pose, limb);
            float o = OFF + (sleeve && !region.contains("head") ? SLEEVE : 0);
            // While it is tightened or loosened the rod is in the hand that turns it.
            if (tied) tourniquet(bone, out, light, limb, o, tying >= 0 && tying < 0.9f || untying >= 0, sleeve ? 0 : Stumps.tone(body, texture(body), limb.found.part().cubes.getFirst()));
            if (plastered) cast(bone, out, light, limb, o, tied, cast > 0 ? 1 : Math.clamp((casting - 0.5f) / 0.4f, 0.1f, 1), cast > 0 && cast <= 0.6f);
            // A splint lies over a tourniquet.
            if (splinted) splint(bone, out, light, limb, o + (tied ? 0.1f : 0), splinting);
            pose.popPose();
        }
        // A neck brace: a stiff collar between the chin and the shoulders (L3-7.141).
        if (state.containsKey(Carry.BRACE)) {
            for (var f : parts) {
                var head = cube(f, "head");
                if (head == null) continue;
                if (out == null) out = buffers.getBuffer(RenderType.entityCutoutNoCull(PICTURE));
                var collar = pose(pose, new Limb(f, head.minX, head.maxX, head.minZ, head.maxZ, head.maxY - 1, head.maxY + 1));
                box(collar, out, light, head.minX - 0.5f, head.maxY - 1.8f, head.minZ - 0.5f, head.maxX + 0.5f, head.maxY + 0.7f, head.maxZ + 0.5f, WHITE, 0xFFD9D2C2);
                box(collar, out, light, head.minX - 0.55f, head.maxY - 0.9f, head.minZ - 0.55f, head.maxX + 0.55f, head.maxY - 0.5f, head.maxZ + 0.55f, WHITE, 0xFF3A4A70);
                pose.popPose();
                break;
            }
        }
        // Below a bandage pulled far too tight the limb turns blue.
        for (String region : anatomy.regions()) {
            float tight = state.getOrDefault(region + ".tight", 0f);
            if (tight == 0 || state.containsKey(region + ".lost") || Wounds3d.covered(body, Marks.PARTS.indexOf(Works.partOf(region)))) continue;
            var limb = limb(parts, region);
            if (limb == null) continue;
            var blue = buffers.getBuffer(RenderType.entityTranslucent(PICTURE));
            var bone = pose(pose, limb);
            // From the bandage down to the end of the part.
            boolean upper = !region.endsWith("forearm") && !region.endsWith("shin");
            float o = sleeve ? SLEEVE + 0.05f : 0.05f, end = upper ? 2 * limb.bottom - limb.top : limb.bottom;
            box(bone, blue, light, limb.x0 - o, (limb.top + limb.bottom) / 2 + 1, limb.z0 - o, limb.x1 + o, end + o, limb.z1 + o, WHITE,
                    FastColor.ARGB32.color((int) (60 + 100 * tight), 70, 80, 190));
            pose.popPose();
            // The solid things below need their buffer again.
            out = null;
        }
        // Painted on the skin of players; creatures get a patch.
        if (body instanceof Player || body instanceof Remains || Folk.is(body)) return;
        for (var mark : Marks.of(body)) {
            if (!state.containsKey(mark.region() + ".iodine") || mark.peak() <= 0 || Wounds3d.covered(body, mark.part())) continue;
            var limb = limb(parts, mark.region());
            if (limb == null) continue;
            if (out == null) out = buffers.getBuffer(RenderType.entityCutoutNoCull(PICTURE));
            var bone = pose(pose, limb);
            float middle = (limb.x0 + limb.x1) / 2, y = (limb.top + limb.bottom) / 2, z = limb.z0 - (sleeve ? SLEEVE : 0) - 0.04f;
            box(bone, out, light, middle - 1.8f, y - 2, z, middle + 1.8f, y + 2, z, IODINE, -1);
            pose.popPose();
        }
    }

    private static ResourceLocation texture(LivingEntity body) {
        return net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body).getTextureLocation(body);
    }

    /** Pushes the pose of the half of the part that the limb is on. */
    private static PoseStack pose(PoseStack pose, Limb limb) {
        pose.pushPose();
        pose.last().pose().set(limb.found.pose());
        pose.last().pose().normal(pose.last().normal());
        PartPoser.bend(limb.found.part(), (limb.top + limb.bottom) / 2, pose.last());
        return pose;
    }

    /** A tight strap high on the region, the flesh pushed up beside it, and the rod with its clip in front. */
    private static void tourniquet(PoseStack pose, VertexConsumer out, int light, Limb l, float o, boolean held, int skin) {
        float y = l.top + 0.14f * (l.bottom - l.top), tall = 1.7f, middle = (l.x0 + l.x1) / 2, front = l.z0 - o;
        ring(pose, out, light, l, o, y, tall, STRAP);
        if (skin != 0) {
            int shade = FastColor.ARGB32.multiply(skin, 0xFFC8B4AC);
            box(pose, out, light, l.x0 - 0.14f, y - 0.4f, l.z0 - 0.14f, l.x1 + 0.14f, y, l.z1 + 0.14f, WHITE, shade);
            box(pose, out, light, l.x0 - 0.14f, y + tall, l.z0 - 0.14f, l.x1 + 0.14f, y + tall + 0.4f, l.z1 + 0.14f, WHITE, shade);
        }
        pose.pushPose();
        pose.translate(middle / 16, (y + tall / 2) / 16, (front - 0.45f) / 16);
        // At rest it lies aslant under its clip.
        pose.mulPose(Axis.ZP.rotation(0.45f));
        if (!held) {
            box(pose, out, light, -2.6f, -0.3f, -0.3f, 2.6f, 0.3f, 0.3f, ROD, -1);
            for (int end = -1; end < 2; end += 2) box(pose, out, light, end * 2.6f - 0.4f, -0.45f, -0.4f, end * 2.6f + 0.4f, 0.45f, 0.4f, CLIP, -1);
        }
        pose.popPose();
        box(pose, out, light, middle - 0.7f, y - 0.1f, front - 0.3f, middle + 0.7f, y + tall + 0.1f, front, CLIP, -1);
    }

    /** A wooden slat on each side and three wrappings of cloth around both. */
    private static void splint(PoseStack pose, VertexConsumer out, int light, Limb l, float o, float doing) {
        float top = l.top + 0.15f, bottom = l.bottom - 0.15f, z = (l.z0 + l.z1) / 2;
        // Longer than the region, so that their ends stick out past the wrappings.
        float out0 = l.x0 - o - 1, out1 = l.x1 + o + 1;
        box(pose, out, light, out0, top - 0.6f, z - 1.4f, l.x0 - o, bottom + 0.6f, z + 1.4f, WOOD, -1);
        if (doing < 0 || doing >= 0.45f) box(pose, out, light, l.x1 + o, top - 0.6f, z - 1.4f, out1, bottom + 0.6f, z + 1.4f, WOOD, -1);
        float tall = 0.75f, high = bottom - top;
        float[] at = {top + 0.4f, top + (high - tall) / 2, bottom - 0.4f - tall};
        for (int i = 0; i < 3; i++) {
            if (doing >= 0 && doing < 0.6f + 0.12f * i) continue;
            ring(pose, out, light, new Limb(l.found, out0 - 0.08f + o, out1 + 0.08f - o, l.z0, l.z1, l.top, l.bottom), o, at[i], tall, CLOTH);
        }
    }

    /** A white shell around the limb, below a tourniquet so that this stays in sight; a dark jagged line once cracked. */
    private static void cast(PoseStack pose, VertexConsumer out, int light, Limb l, float o, boolean tied, float share, boolean cracked) {
        float top = l.top + (tied ? 0.14f * (l.bottom - l.top) + 2.2f : 0.3f), bottom = top + (l.bottom - 0.3f - top) * share;
        box(pose, out, light, l.x0 - o - 0.2f, top, l.z0 - o - 0.2f, l.x1 + o + 0.2f, bottom, l.z1 + o + 0.2f, WHITE, 0xFFE8E5DD);
        if (!cracked) return;
        float middle = (l.x0 + l.x1) / 2, step = (bottom - top) / 5, front = l.z0 - o - 0.25f;
        for (int i = 0; i < 4; i++) {
            float x = middle + (i % 2 == 0 ? -0.5f : 0.3f);
            box(pose, out, light, x - 0.45f, top + step * (i + 0.5f), front, x + 0.45f, top + step * (i + 1.5f), front + 0.1f, WHITE, 0xFF4A4640);
        }
    }

    /** A band around the limb. */
    private static void ring(PoseStack pose, VertexConsumer out, int light, Limb l, float o, float y, float tall, int tile) {
        box(pose, out, light, l.x0 - o, y, l.z0 - o, l.x1 + o, y + tall, l.z1 + o, tile, -1);
    }

    /** A bee's stinger: a dark barb in the skin with the sac of venom on it; the way in is +z. */
    static void stinger(PoseStack pose, MultiBufferSource buffers, int light) {
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(PICTURE));
        box(pose, out, light, -0.2f, -0.2f, -1.2f, 0.2f, 0.2f, 0.4f, WHITE, 0xFF2A1A10);
        box(pose, out, light, -0.45f, -0.45f, -2, 0.45f, 0.45f, -1, WHITE, 0xFFD8B040);
    }

    /** Six sides, each with the whole tile on it. */
    static void box(PoseStack pose, VertexConsumer out, int light, float x0, float y0, float z0, float x1, float y1, float z1, int tile, int color) {
        float[][] p = {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] sides = {{0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7}, {3, 2, 1, 0}, {4, 5, 6, 7}};
        int[][] ways = {{0, 0, -1}, {1, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {0, -1, 0}, {0, 1, 0}};
        float u = (tile % 4 * 8 + 0.1f) / 32, v = (tile / 4 * 8 + 0.1f) / 32, size = 7.8f / 32;
        for (int s = 0; s < 6; s++) {
            for (int i = 0; i < 4; i++) {
                float[] c = p[sides[s][i]];
                out.addVertex(pose.last(), c[0] / 16, c[1] / 16, c[2] / 16).setColor(color).setUv(u + (i == 1 || i == 2 ? size : 0), v + (i < 2 ? 0 : size))
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), ways[s][0], ways[s][1], ways[s][2]);
            }
        }
    }

    private Wear() {}
}
