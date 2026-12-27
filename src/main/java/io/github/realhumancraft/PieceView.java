package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** What {@link Pieces} look like: those of players on the ground, and all of them in a hand. */
final class PieceView {
    static PlayerSkin skin(Remains piece) {
        var owner = piece.owner();
        return owner == null ? DefaultPlayerSkin.get(piece.getUUID()) : Minecraft.getInstance().getSkinManager().getInsecureSkin(owner);
    }

    static final class Renderer extends LivingEntityRenderer<Remains, PlayerModel<Remains>> {
        private final PlayerModel<Remains> wide = model, slim;

        Renderer(EntityRendererProvider.Context context) {
            super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0);
            slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            addLayer(new Skin.Layer<>(this));
            addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)), new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                    context.getModelManager()));
        }

        @Override
        public void render(Remains piece, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            model = skin(piece).model() == PlayerSkin.Model.SLIM ? slim : wide;
            super.render(piece, yaw, partial, pose, buffers, light);
        }

        @Override
        protected void scale(Remains piece, PoseStack pose, float partial) {
            pose.scale(0.9375f, 0.9375f, 0.9375f);
        }

        @Override
        public ResourceLocation getTextureLocation(Remains piece) {
            return skin(piece).texture();
        }

        @Override
        protected boolean shouldShowName(Remains piece) {
            return false;
        }
    }

    /** Draws the creature that is in the item, moved so that what is left of it is in the middle. */
    static final class Item extends BlockEntityWithoutLevelRenderer implements IClientItemExtensions {
        private static final int KNOWN = 32;
        private final Map<CustomData, LivingEntity> known = new IdentityHashMap<>();

        Item() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            return this;
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = Minecraft.getInstance().level;
            var data = stack.get(DataComponents.ENTITY_DATA);
            if (level == null || data == null) return;
            if (known.size() > KNOWN || known.values().stream().anyMatch(e -> e != null && e.level() != level)) known.clear();
            var piece = known.computeIfAbsent(data, d -> Pieces.of(stack, level));
            if (piece == null) return;
            piece.deathTime = piece.hurtTime = 0;
            piece.yBodyRot = piece.yBodyRotO = piece.yHeadRot = piece.yHeadRotO = 0;
            Vec3 middle = Pieces.middle(piece);
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            if (context == ItemDisplayContext.GUI) {
                float fit = 0.95f / (float) Math.max(0.5, Pieces.length(piece));
                pose.scale(fit, fit, fit);
                pose.mulPose(Axis.ZP.rotationDegrees(-35));
                pose.mulPose(Axis.YP.rotationDegrees(25));
            }
            pose.translate(-middle.x, -middle.y, -middle.z);
            Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(piece).render(piece, 0, 1, pose, buffers, light);
            pose.popPose();
        }
    }

    private PieceView() {}
}
