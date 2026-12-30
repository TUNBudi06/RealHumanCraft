package io.github.realhumancraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.realhumancraft.Skin;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your own arm shows its wounds too, and nobody drops a block to get onto their belly. */
@Mixin(PlayerRenderer.class)
abstract class PlayerRendererMixin {
    private static final String ROTATIONS = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V";

    // Minecraft drops the whole block the moment the pose changes, long before the body has turned over, and takes it
    // back just as suddenly. Out of water it goes down with the turn instead, so there is nothing to jump.
    @Redirect(method = ROTATIONS, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void rhc$later(PoseStack pose, float x, float y, float z, AbstractClientPlayer player, PoseStack same, float bob, float yaw, float partial, float scale) {
        if (player.isInWater()) pose.translate(x, y, z);
    }

    @Inject(method = ROTATIONS, at = @At("TAIL"))
    private void rhc$lower(AbstractClientPlayer player, PoseStack pose, float bob, float yaw, float partial, float scale, CallbackInfo ci) {
        float turns = player.getSwimAmount(partial);
        // Lying, the middle of the body is half its thickness above the floor.
        if (turns > 0 && !player.isInWater() && !player.isFallFlying()) pose.translate(0, -turns, 0.12f * turns);
    }

    @Inject(method = "renderHand", at = @At("TAIL"))
    private void rhc$wounds(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        Skin.drawHand(pose, buffers, light, player, arm, sleeve, arm == ((PlayerRenderer) (Object) this).getModel().leftArm);
    }
}
