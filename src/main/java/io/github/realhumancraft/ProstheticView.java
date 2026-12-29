package io.github.realhumancraft;

import static io.github.realhumancraft.Wear.CLIP;
import static io.github.realhumancraft.Wear.ROD;
import static io.github.realhumancraft.Wear.STRAP;
import static io.github.realhumancraft.Wear.WHITE;
import static io.github.realhumancraft.Wear.WOOD;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;

/**
 * A prosthetic from the end of a stump down to where the limb used to end, drawn wherever the stump is. Everything is in
 * the pixels of a model's part, and follows its knee or elbow.
 */
final class ProstheticView {
    private static final int STEEL = 8;
    private static final int DARK = 0xFF2A2624;

    /** A box of the model to draw in, bent with the limb: x and z around the middle of the part, y down from its top. */
    private record Pen(PartPoser.Found part, float x, float z, float top, float joint, PoseStack pose, VertexConsumer out, int light) {
        void box(float x0, float y0, float z0, float x1, float y1, float z1, int tile, int color) {
            // What crosses the joint is drawn in two, one half on each side of it.
            if (y0 < joint && y1 > joint) {
                box(x0, y0, z0, x1, joint, z1, tile, color);
                box(x0, joint, z0, x1, y1, z1, tile, color);
                return;
            }
            pose.pushPose();
            pose.last().pose().set(part.pose());
            pose.last().pose().normal(pose.last().normal());
            PartPoser.bend(part.part(), top + (y0 + y1) / 2, pose.last());
            Wear.box(pose, out, light, x + x0, top + y0, z + z0, x + x1, top + y1, z + z1, tile, color);
            pose.popPose();
        }

        void post(float half, float y0, float y1, int tile, int color) {
            if (y1 > y0) box(-half, y0, -half, half, y1, half, tile, color);
        }
    }

    static void draw(PartPoser.Found part, Limbs.Left left, ModelPart.Cube box, PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body) {
        String name = ((PartPoser.Named) (Object) part.part()).rhc$name();
        boolean leg = name.endsWith("_leg");
        if (!leg && !name.equals("left_arm") && !name.equals("right_arm")) return;
        int grade = Prosthetics.grade(Injuries.of(body), name.startsWith("left_") ? "left" : "right", leg);
        if (grade == 0) return;
        float long_ = box.maxY - box.minY, from = long_ * (left.hidden() ? left.from() >= 1 ? 0 : left.to() : left.to());
        var pen = new Pen(part, (box.minX + box.maxX) / 2, (box.minZ + box.maxZ) / 2, box.minY, long_ / 2, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(Wear.PICTURE)), light);
        float wide = (box.maxX - box.minX) / 2 + 0.25f;
        // The cup over the stump and the strap that holds it.
        int shell = grade > 1 ? STEEL : WOOD;
        pen.post(wide, from, Math.min(long_ - 3, from + 2.2f), shell, -1);
        pen.post(wide + 0.15f, from + 0.4f, from + 1.2f, STRAP, -1);
        if (leg) leg(pen, grade, Math.min(long_ - 3, from + 2.2f), long_);
        else arm(pen, grade, Math.min(long_ - 3, from + 2.2f), long_, name.startsWith("left_") ? 1 : -1);
    }

    private static void leg(Pen pen, int grade, float from, float end) {
        if (grade == 1) {
            float waist = from + (end - from) * 0.45f;
            pen.post(1.25f, from, waist, WOOD, -1);
            pen.post(0.75f, waist, end - 1, WOOD, -1);
            pen.post(1.05f, end - 1, end, WHITE, DARK);
            return;
        }
        for (int side = -1; side < 2; side += 2) pen.box(side * 1.5f - 0.35f, from, -0.35f, side * 1.5f + 0.35f, end - 1, 0.35f, STEEL, -1);
        if (from < pen.joint - 1) pen.box(-2.1f, pen.joint - 0.8f, -0.8f, 2.1f, pen.joint + 0.8f, 0.8f, ROD, -1);
        pen.post(0.8f, Math.max(from, pen.joint + 1.5f), end - 1, ROD, -1);
        // The foot points ahead.
        pen.box(-1.6f, end - 1, -3.4f, 1.6f, end, 1.4f, STEEL, -1);
    }

    /** @param out 1 for the left hand, whose thumb points the other way */
    private static void arm(Pen pen, int grade, float from, float end, int out) {
        if (grade == 1) {
            float wrist = end - 3;
            pen.post(1.35f, from, wrist, WOOD, -1);
            pen.post(1.6f, wrist, wrist + 0.8f, CLIP, -1);
            // The hook.
            pen.box(-0.45f, wrist + 0.8f, -0.45f, 0.45f, end - 0.4f, 0.45f, STEEL, -1);
            pen.box(-0.45f, end - 0.4f, -2.2f, 0.45f, end + 0.5f, 0.45f, STEEL, -1);
            pen.box(-0.45f, end - 2.2f, -2.2f, 0.45f, end - 0.4f, -1.4f, STEEL, -1);
            return;
        }
        float wrist = end - 3.2f;
        for (int side = -1; side < 2; side += 2) pen.box(side * 0.8f - 0.3f, from, -0.3f, side * 0.8f + 0.3f, wrist, 0.3f, STEEL, -1);
        pen.post(1.1f, wrist, wrist + 0.8f, ROD, -1);
        pen.box(-1.4f, wrist + 0.8f, -0.9f, 1.4f, end - 1.2f, 0.9f, STEEL, -1);
        for (int finger = -1; finger < 2; finger++) pen.box(finger - 0.35f, end - 1.2f, -0.8f, finger + 0.35f, end + 0.3f, 0, ROD, -1);
        pen.box(out * -1.9f - 0.35f, wrist + 1.2f, -0.6f, out * -1.9f + 0.35f, end - 0.6f, 0.2f, ROD, -1);
    }

    /** First person draws nothing of one's own body; whoever looks down at a prosthetic leg is shown the legs. */
    static void ownLegs(RenderLevelStageEvent e) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != player || player.getXRot() < 30 || player.isSpectator() || !player.isAlive()
                || player.isPassenger() || player.isInvisible() || player.getPose() != Pose.STANDING && player.getPose() != Pose.CROUCHING || !Reactions.playing(player).isEmpty()) return;
        var state = Injuries.of(player);
        if (Prosthetics.grade(state, "left", true) + Prosthetics.grade(state, "right", true) == 0) return;
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        var renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(player);
        var model = renderer.getModel();
        var pose = e.getPoseStack();
        var at = player.getPosition(partial).subtract(e.getCamera().getPosition());
        int light = mc.getEntityRenderDispatcher().getPackedLightCoords(player, partial);
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot)));
        // A little back, so that the eyes are not inside the hips.
        pose.translate(0, 0, 0.12);
        pose.scale(-0.9375f, -0.9375f, 0.9375f);
        pose.translate(0, -1.501f, 0);
        model.riding = false;
        model.crouching = player.isCrouching();
        model.setupAnim(player, player.walkAnimation.position(partial), player.walkAnimation.speed(partial), player.tickCount + partial, 0, 0);
        var others = List.of(model.head, model.hat, model.body, model.jacket, model.leftArm, model.rightArm, model.leftSleeve, model.rightSleeve);
        others.forEach(p -> p.visible = false);
        var skin = player.getSkin().texture();
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(skin)), light, OverlayTexture.NO_OVERLAY);
        Stumps.draw(model, pose, buffers, light, player, skin);
        others.forEach(p -> p.visible = true);
        pose.popPose();
        buffers.endBatch();
    }

    private ProstheticView() {}
}
