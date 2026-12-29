package io.github.realhumancraft;

import static io.github.realhumancraft.Wear.ROD;
import static io.github.realhumancraft.Wear.STRAP;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Two poles with handles, the canvas between them, and short feet. */
final class StretcherView extends EntityRenderer<Stretcher> {
    private static final int CANVAS = 13;

    StretcherView(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.6f;
    }

    @Override
    public void render(Stretcher stretcher, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        // From here y points up and -z to the feet.
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.mulPose(Axis.XP.rotation((float) Math.atan(stretcher.slope())));
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(Wear.PICTURE));
        for (int side = -1; side < 2; side += 2) {
            Wear.box(pose, out, light, side * 6 - 0.6f, 1.2f, -19, side * 6 + 0.6f, 2.4f, 19, ROD, -1);
            for (int end = -1; end < 2; end += 2) Wear.box(pose, out, light, side * 6 - 0.5f, 0, end * 11 - 0.5f, side * 6 + 0.5f, 1.2f, end * 11 + 0.5f, ROD, -1);
        }
        Wear.box(pose, out, light, -5.4f, 1.6f, -15, 5.4f, 2.3f, 15, CANVAS, -1);
        for (int z : new int[] {-9, 9}) Wear.box(pose, out, light, -5.6f, 2.3f, z - 0.8f, 5.6f, 2.5f, z + 0.8f, STRAP, -1);
        pose.popPose();
        super.render(stretcher, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Stretcher stretcher) {
        return Wear.PICTURE;
    }
}
