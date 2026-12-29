package io.github.realhumancraft;

import static io.github.realhumancraft.Wear.CLOTH;
import static io.github.realhumancraft.Wear.STRAP;
import static io.github.realhumancraft.Wear.WHITE;
import static io.github.realhumancraft.Wear.WOOD;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** The wheelchair, and the arms and legs of whoever sits in it or pushes it. */
final class WheelchairView {
    private static final int STEEL = 8;
    private static final int TYRE = 0xFF26221F;

    static final class Renderer extends EntityRenderer<Wheelchair> {
        Renderer(EntityRendererProvider.Context context) {
            super(context);
            shadowRadius = 0.45f;
        }

        @Override
        public void render(Wheelchair chair, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            // From here y points up and -z ahead.
            pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            if (chair.tipped()) {
                pose.translate(0, 0.4, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(80));
            }
            var out = buffers.getBuffer(RenderType.entityCutoutNoCull(Wear.PICTURE));
            int frame = chair.iron() ? STEEL : WOOD, seat = chair.iron() ? STRAP : CLOTH;
            float roll = Mth.lerp(partial, chair.rollBefore, chair.roll);
            for (int side = -1; side < 2; side += 2) {
                // The big wheels at the back and the small ones ahead.
                wheel(pose, out, light, side * 6.6f, 5.5f, 1.5f, 5.5f, roll, frame);
                wheel(pose, out, light, side * 4, 1.6f, -6, 1.6f, roll * 3.4f, frame);
                box(pose, out, light, side * 4 - 0.4f, 1.6f, -6.4f, side * 4 + 0.4f, 7, -5.6f, frame);
                // The side of the seat with its arm rest, the post of the back and the handle.
                box(pose, out, light, side * 5 - 0.5f, 6, -6, side * 5 + 0.5f, 7, 5, frame);
                box(pose, out, light, side * 5 - 0.5f, 9.5f, -3, side * 5 + 0.5f, 10.5f, 4, frame);
                box(pose, out, light, side * 5 - 0.4f, 7, -2.6f, side * 5 + 0.4f, 9.5f, -1.8f, frame);
                box(pose, out, light, side * 5 - 0.5f, 6, 4.5f, side * 5 + 0.5f, 17, 5.5f, frame);
                Wear.box(pose, out, light, side * 5 - 0.6f, 15.8f, 5.4f, side * 5 + 0.6f, 16.9f, 8.6f, WHITE, TYRE);
            }
            box(pose, out, light, -0.5f - 6, 5, 1, 6.5f, 6, 2, frame);
            box(pose, out, light, -4.5f, 6.4f, -6, 4.5f, 7.2f, 4.5f, seat);
            box(pose, out, light, -4.5f, 8, 4.6f, 4.5f, 16, 5.4f, seat);
            // The foot board.
            box(pose, out, light, -4, 0.8f, -9.5f, 4, 1.6f, -6.5f, frame);
            pose.popPose();
            super.render(chair, yaw, partial, pose, buffers, light);
        }

        private static void box(PoseStack pose, VertexConsumer out, int light, float x0, float y0, float z0, float x1, float y1, float z1, int tile) {
            Wear.box(pose, out, light, x0, y0, z0, x1, y1, z1, tile, -1);
        }

        /** A rim of twelve pieces with four spokes, turned by how far it has rolled. */
        private static void wheel(PoseStack pose, VertexConsumer out, int light, float x, float y, float z, float radius, float roll, int frame) {
            pose.pushPose();
            pose.translate(x / 16, y / 16, z / 16);
            // Rolling ahead, the top goes to -z.
            pose.mulPose(Axis.XP.rotation(-roll));
            float half = radius * 0.29f, thick = radius * 0.16f;
            for (int i = 0; i < 12; i++) {
                pose.pushPose();
                pose.mulPose(Axis.XP.rotationDegrees(i * 30));
                Wear.box(pose, out, light, -0.55f, radius - thick, -half, 0.55f, radius, half, WHITE, TYRE);
                if (i % 3 == 0) Wear.box(pose, out, light, -0.25f, 0, -0.25f, 0.25f, radius - thick, 0.25f, frame, -1);
                pose.popPose();
            }
            Wear.box(pose, out, light, -0.8f, -0.6f, -0.6f, 0.8f, 0.6f, 0.6f, frame, -1);
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(Wheelchair chair) {
            return Wear.PICTURE;
        }
    }

    private static Wheelchair pushedBy(LivingEntity body) {
        return Conveyance.of(body) instanceof Wheelchair chair ? chair : null;
    }

    /** One stroke of the hands goes with this much of a turn of the wheel. */
    private static float stroke(Wheelchair chair) {
        return Mth.sin(Mth.lerp(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), chair.rollBefore, chair.roll) * 1.4f);
    }

    /** After Minecraft's own pose: hands on the wheels or on the handles. */
    public static void pose(HumanoidModel<?> m, LivingEntity body) {
        var chair = body.getVehicle() instanceof Wheelchair w ? w : null;
        if (chair != null) {
            boolean out = Vitals.out(body);
            float push = out ? 0 : stroke(chair);
            for (int i = 0; i < 2; i++) {
                var arm = i == 0 ? m.rightArm : m.leftArm;
                var leg = i == 0 ? m.rightLeg : m.leftLeg;
                float side = i == 0 ? 1 : -1;
                arm.xRot = out ? 0 : 0.25f + 0.5f * push;
                arm.yRot = 0;
                arm.zRot = side * (out ? 0.12f : 0.22f);
                PartPoser.bend(arm, out ? 0 : -0.35f + 0.25f * push);
                leg.xRot = -1.5f;
                leg.yRot = side * 0.1f;
                leg.zRot = side * 0.04f;
                PartPoser.bend(leg, 1.4f);
            }
            // Nothing holds the head of someone who is out.
            if (out) m.head.xRot = 0.6f;
        } else if (Conveyance.of(body) instanceof Conveyance held) {
            // To the handles of a chair ahead, or down to the poles of a stretcher.
            boolean down = held instanceof Stretcher;
            for (int i = 0; i < 2; i++) {
                var arm = i == 0 ? m.rightArm : m.leftArm;
                arm.xRot = down ? -0.2f : -0.85f;
                arm.yRot = 0;
                arm.zRot = i == 0 ? -0.04f : 0.04f;
                PartPoser.bend(arm, down ? -0.08f : -0.25f);
            }
        } else return;
        // Minecraft has already laid the clothes over the limbs, and here the limbs moved.
        if (m instanceof PlayerModel<?> p) {
            ModelPart[] limbs = {m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}, cloth = {p.rightSleeve, p.leftSleeve, p.rightPants, p.leftPants};
            for (int i = 0; i < 4; i++) {
                cloth[i].copyFrom(limbs[i]);
                PartPoser.bend(cloth[i], PartPoser.bendOf(limbs[i]));
            }
            p.hat.copyFrom(m.head);
        }
    }

    /** First person: the empty hands on the rims or on the handles. */
    static boolean hand(RenderHandEvent e, LocalPlayer player, boolean right) {
        var riding = player.getVehicle() instanceof Wheelchair w ? w : null;
        boolean down = Conveyance.of(player) instanceof Stretcher;
        if (riding == null && pushedBy(player) == null && !down) return false;
        if (!(e.getHand() == InteractionHand.MAIN_HAND ? player.getMainHandItem() : player.getOffhandItem()).isEmpty()) return false;
        e.setCanceled(true);
        float f = right ? 1 : -1, push = riding == null || Vitals.out(player) ? 0 : stroke(riding);
        var pose = e.getPoseStack();
        pose.pushPose();
        // Down beside the seat and along the rim, or out ahead to the handles.
        if (riding != null) pose.translate(f * 0.18f, -0.22f - 0.04f * push, -0.12f * push);
        else if (!down) pose.translate(-f * 0.12f, 0.1f, -0.1f);
        else pose.translate(-f * 0.1f, -0.12f, 0);
        // As Minecraft holds an empty hand.
        pose.translate(f * 0.64f, -0.6f, -0.72f);
        pose.mulPose(Axis.YP.rotationDegrees(f * 45));
        pose.translate(-f, 3.6f, 3.5f);
        pose.mulPose(Axis.ZP.rotationDegrees(f * 120));
        pose.mulPose(Axis.XP.rotationDegrees(200));
        pose.mulPose(Axis.YP.rotationDegrees(f * -135));
        pose.translate(f * 5.6f, 0, 0);
        var renderer = (PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        if (right) renderer.renderRightHand(pose, e.getMultiBufferSource(), e.getPackedLight(), player);
        else renderer.renderLeftHand(pose, e.getMultiBufferSource(), e.getPackedLight(), player);
        pose.popPose();
        return true;
    }

    private WheelchairView() {}
}
