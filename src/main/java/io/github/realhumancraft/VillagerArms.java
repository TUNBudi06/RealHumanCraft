package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Two arms of their own for a villager whose folded ones will not do: hands up, tied behind, at someone's wrists.
 * {@link FightingView} hides the folded ones and poses these.
 */
final class VillagerArms<T extends LivingEntity> extends RenderLayer<T, VillagerModel<T>> {
    static final ModelPart RIGHT, LEFT;

    static {
        var mesh = new MeshDefinition();
        // The sleeve and the hand of the villager's own texture, long enough to reach what a person's arm does.
        mesh.getRoot().addOrReplaceChild("right", CubeListBuilder.create().texOffs(44, 22).addBox(-3, -2, -2, 4, 8, 4).texOffs(40, 38).addBox(-3, 6, -2, 4, 4, 4), PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("left", CubeListBuilder.create().texOffs(44, 22).mirror().addBox(-1, -2, -2, 4, 8, 4).texOffs(40, 38).addBox(-1, 6, -2, 4, 4, 4), PartPose.ZERO);
        var root = mesh.getRoot().bake(64, 64);
        RIGHT = root.getChild("right");
        LEFT = root.getChild("left");
    }

    VillagerArms(RenderLayerParent<T, VillagerModel<T>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float swing, float amount, float partial, float age, float yaw, float pitch) {
        if (!FightingView.holds(body) || FightingView.weight(body) <= 0 || body.isInvisible()) return;
        var renderer = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body);
        @SuppressWarnings("unchecked")
        var texture = ((net.minecraft.client.renderer.entity.EntityRenderer<T>) renderer).getTextureLocation(body);
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        int overlay = LivingEntityRenderer.getOverlayCoords(body, 0);
        RIGHT.render(pose, vertices, light, overlay);
        LEFT.render(pose, vertices, light, overlay);
    }
}
