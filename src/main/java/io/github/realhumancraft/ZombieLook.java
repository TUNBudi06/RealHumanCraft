package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.monster.ZombifiedPiglin;

/** Rot, dark veins, broken teeth and clouded eyes over the zombie's own picture. */
final class ZombieLook<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    /** Ticks in which one gets a stage worse, and the block light its eyes are never darker than. */
    private static final int STAGE = 12000, GLOW = 7;
    private static final ResourceLocation[] DECAY = textures("decay"), EYES = textures("eyes");

    private static ResourceLocation[] textures(String kind) {
        var all = new ResourceLocation[3];
        for (int i = 0; i < all.length; i++) all[i] = Injuries.id("textures/entity/zombie_" + kind + i + ".png");
        return all;
    }

    /** The kinds whose picture is laid out like a player's. */
    static boolean fits(LivingEntity body) {
        return body instanceof Zombie && !(body instanceof ZombieVillager) && !(body instanceof ZombifiedPiglin);
    }

    /** shortcut: age counts from when this client first saw it; store it on the server if that shows. */
    static int stage(LivingEntity body) {
        return Math.min(2, (body.getUUID().hashCode() & 1) + body.tickCount / STAGE);
    }

    ZombieLook(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float a, float b, float partial, float c, float d, float e) {
        if (!fits(body) || body.isInvisible()) return;
        int stage = stage(body), overlay = LivingEntityRenderer.getOverlayCoords(body, 0);
        getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(DECAY[stage])), light, overlay);
        int glow = LightTexture.pack(Math.max(LightTexture.block(light), GLOW), LightTexture.sky(light));
        getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(EYES[stage])), glow, overlay);
    }
}
