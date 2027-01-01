package io.github.realhumancraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.realhumancraft.FightingView;
import io.github.realhumancraft.Flies;
import io.github.realhumancraft.Limbs;
import io.github.realhumancraft.Motion;
import io.github.realhumancraft.OwnBody;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Between the last animation and the drawing. */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
    private void rhc$move(LivingEntity body, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        Limbs.apply((EntityModel<?>) ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), body);
        Motion.apply(body, (EntityModel<?>) ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), pose, partial);
        io.github.realhumancraft.Folk.gestures(body, ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), partial);
        io.github.realhumancraft.Clutch.pose(body, ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), partial);
        FightingView.tip(body, pose, partial);
        OwnBody.after(body, (EntityModel<?>) ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), pose, partial);
        FightingView.apply(body, (EntityModel<?>) ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), pose, partial);
        rhc$drawn = body;
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("TAIL"))
    private void rhc$done(LivingEntity body, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        OwnBody.done(((LivingEntityRenderer<?, ?>) (Object) this).getModel());
    }

    @Unique
    private LivingEntity rhc$drawn;

    /** The dead turn a sickly green. */
    @ModifyArg(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"), index = 4)
    private int rhc$rot(int color) {
        return Flies.tint(rhc$drawn, color);
    }
}
