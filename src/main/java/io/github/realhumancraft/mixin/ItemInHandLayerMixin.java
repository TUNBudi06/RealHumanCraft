package io.github.realhumancraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.realhumancraft.FightingView;
import io.github.realhumancraft.Limbs;
import io.github.realhumancraft.OwnBody;
import io.github.realhumancraft.Works;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A lost arm holds nothing. */
@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void rhc$noHand(LivingEntity body, ItemStack item, ItemDisplayContext context, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (Limbs.armLost(body, arm) || Works.hides(body) || body instanceof net.minecraft.client.player.LocalPlayer && OwnBody.carried(arm) || OwnBody.map(body, item, arm, buffers, light)) ci.cancel();
    }

    /** A blade being put away stays in the hand until it is at the hip. */
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack rhc$away(ItemStack item, LivingEntity body, ItemStack same, ItemDisplayContext context, HumanoidArm arm) {
        var away = FightingView.away(body, arm);
        return away.isEmpty() ? item : away;
    }

    @org.spongepowered.asm.mixin.Shadow
    protected abstract void renderArmWithItem(LivingEntity body, ItemStack item, ItemDisplayContext context, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light);

    /** With both hands empty Minecraft draws neither; the one putting a blade away still holds it. */
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"))
    private void rhc$putAway(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity body, float a, float b, float c, float d, float e, float f, CallbackInfo ci) {
        if (!body.getMainHandItem().isEmpty() || !body.getOffhandItem().isEmpty() || FightingView.away(body, body.getMainArm()).isEmpty()) return;
        pose.pushPose();
        boolean right = body.getMainArm() == HumanoidArm.RIGHT;
        renderArmWithItem(body, ItemStack.EMPTY, right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, body.getMainArm(), pose, buffers, light);
        pose.popPose();
    }

    /** The wrist turns what a fighting hand holds to where the blade is. */
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V", shift = At.Shift.AFTER))
    private void rhc$wrist(LivingEntity body, ItemStack item, ItemDisplayContext context, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        var turn = FightingView.wrist(body, arm);
        // Around the grip, as native/motion/src/strike.rs has it.
        if (turn != null) pose.rotateAround(turn, (arm == HumanoidArm.RIGHT ? -1 : 1) / 16f, 10 / 16f, -2 / 16f);
    }
}
