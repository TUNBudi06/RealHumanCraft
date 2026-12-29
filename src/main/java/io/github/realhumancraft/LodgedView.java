package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A weapon that is stuck, drawn as the item with its point {@code depth} under the surface. */
final class LodgedView extends EntityRenderer<Lodged> {
    private static final float SIZE = 0.85f;

    LodgedView(EntityRendererProvider.Context context) {
        super(context);
    }

    /** With the tip at the origin, pointing along +z. */
    static void draw(PoseStack pose, MultiBufferSource buffers, int light, ItemStack item, Level level) {
        pose.pushPose();
        // Flat item pictures point from their lower left to their upper right, half a diagonal from the middle.
        pose.translate(0, 0, -0.707f * SIZE);
        pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.mulPose(Axis.ZP.rotationDegrees(45));
        pose.scale(SIZE, SIZE, SIZE);
        Minecraft.getInstance().getItemRenderer().renderStatic(item, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        pose.popPose();
    }

    @Override
    public void render(Lodged one, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (one.item().isEmpty()) return;
        pose.pushPose();
        pose.translate(0, 0.2, 0);
        var way = Vec3.directionFromRotation(one.getXRot(), one.getYRot());
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), way.toVector3f()));
        pose.translate(0, 0, Lodged.OUT + one.depth());
        draw(pose, buffers, light, one.item(), one.level());
        pose.popPose();
        super.render(one, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Lodged one) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
