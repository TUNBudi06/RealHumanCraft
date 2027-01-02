package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombifiedPiglin;

/** Rot, dark veins, broken teeth and clouded eyes over the zombie's own picture; a jaw of its own, loose flesh and a cracked skull in 3D. */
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
        return body instanceof Zombie && !(body instanceof ZombifiedPiglin);
    }

    /** shortcut: age counts from when this client first saw it; store it on the server if that shows. */
    static int stage(LivingEntity body) {
        return Math.min(2, (body.getUUID().hashCode() & 1) + body.tickCount / STAGE);
    }

    /** A jaw that hangs from the skull, the dark of the mouth behind it, flaps of flesh, and a crack over the skull. */
    private static final ModelPart JAW, MOUTH, FLAP, CRACK;
    private static final ResourceLocation JAW_SKIN = Injuries.id("textures/entity/zombie_jaw.png"), HUSK_JAW = Injuries.id("textures/entity/zombie_jaw_husk.png"),
            DROWNED_JAW = Injuries.id("textures/entity/zombie_jaw_drowned.png"), MOUTH_SKIN = Injuries.id("textures/entity/zombie_mouth.png"),
            FLESH = Injuries.id("textures/entity/zombie_flesh.png"), CRACKED = Injuries.id("textures/entity/zombie_crack.png");

    static {
        JAW = part("jaw", CubeListBuilder.create().texOffs(0, 0).addBox(-3.5f, 0, -3.1f, 7, 2.6f, 3.2f), 32, 16);
        MOUTH = part("mouth", CubeListBuilder.create().texOffs(0, 0).addBox(-3.2f, -0.2f, -0.2f, 6.4f, 2.4f, 0.2f), 16, 8);
        FLAP = part("flap", CubeListBuilder.create().texOffs(0, 0).addBox(-1, 0, -0.3f, 2, 3.5f, 0.6f), 16, 16);
        CRACK = part("crack", CubeListBuilder.create().texOffs(0, 0).addBox(-4.1f, -8.1f, -4.1f, 8.2f, 8.2f, 8.2f), 64, 32);
    }

    private static ModelPart part(String name, CubeListBuilder cube, int w, int h) {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild(name, cube, PartPose.ZERO);
        return mesh.getRoot().bake(w, h).getChild(name);
    }

    /** How far the jaw hangs open, in radians: a slow chew, wide when it goes for someone, and sometimes slack for good. */
    static float jaw(LivingEntity body, float partial) {
        float t = body.tickCount + partial;
        int seed = body.getUUID().hashCode();
        boolean hunting = body instanceof net.minecraft.world.entity.Mob mob && mob.isAggressive();
        float chew = 0.12f + 0.12f * Mth.sin(t * 0.11f + (seed & 15)) + 0.06f * Mth.sin(t * 0.37f + seed);
        float snap = hunting ? 0.35f + 0.25f * Math.max(0, Mth.sin(t * 0.55f + seed)) : 0;
        // A jaw half torn off hangs wide whatever it does.
        float slack = stage(body) == 2 && (seed & 3) == 0 ? 0.55f : 0;
        return Math.max(Math.max(chew, snap), slack);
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
        if (!(getParentModel() instanceof HumanoidModel<?> m) || PartPoser.drawingRagdoll()) return;
        var head = m.head;
        var lost = Injuries.of(body);
        if (!lost.containsKey("head.lost")) {
            pose.pushPose();
            head.translateAndRotate(pose);
            // The mouth: dark inside behind the lips, the jaw hinged under the ears and dropping forward.
            pose.pushPose();
            pose.translate(0, -2.4f / 16, -4.02f / 16);
            MOUTH.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MOUTH_SKIN)), light, overlay);
            pose.popPose();
            pose.pushPose();
            pose.translate(0, -2.5f / 16, -1.2f / 16);
            JAW.xRot = jaw(body, partial);
            var jawSkin = body instanceof net.minecraft.world.entity.monster.Husk ? HUSK_JAW : body instanceof net.minecraft.world.entity.monster.Drowned ? DROWNED_JAW : JAW_SKIN;
            JAW.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(jawSkin)), light, overlay);
            pose.popPose();
            // A skull that took a hard blow shows it.
            if (Vitals.get(body, "head.bone") > 0.25f) CRACK.render(pose, buffers.getBuffer(RenderType.entityTranslucent(CRACKED)), light, overlay);
            pose.popPose();
        }
        // Flesh that has come loose hangs from the arms and the chest, swinging as they move.
        if (stage >= 1) {
            int seed = body.getUUID().hashCode();
            float t = body.tickCount + partial;
            var parts = new ModelPart[] {m.rightArm, m.leftArm, m.body};
            for (int i = 0; i < parts.length; i++) {
                if ((seed >> i & 1) == 0 && stage < 2) continue;
                var limb = parts[i];
                pose.pushPose();
                limb.translateAndRotate(pose);
                float x = i == 2 ? ((seed >> 4 & 7) - 3.5f) : (i == 0 ? -1.2f : 1.2f), y = i == 2 ? 4 + (seed >> 8 & 3) : 5 + (seed >> 6 & 3), z = i == 2 ? -2.2f : -2.1f;
                pose.translate(x / 16, y / 16, z / 16);
                // It hangs down whatever way the limb points, and sways.
                FLAP.xRot = -limb.xRot + 0.15f * Mth.sin(t * 0.3f + i);
                FLAP.zRot = -limb.zRot + 0.1f * Mth.sin(t * 0.23f + seed);
                FLAP.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(FLESH)), light, overlay);
                pose.popPose();
            }
        }
    }
}
