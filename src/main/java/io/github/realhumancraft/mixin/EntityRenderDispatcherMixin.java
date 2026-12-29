package io.github.realhumancraft.mixin;

import io.github.realhumancraft.OwnBody;
import io.github.realhumancraft.Ragdolls;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The dying entity is hidden while its ragdoll is drawn instead. */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void rhc$hide(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> ci) {
        if (Ragdolls.of(entity) != null) ci.setReturnValue(false);
        // Lying or swimming, the model reaches past its box; left out once, your eyes would stay where its head was.
        else if (OwnBody.around(entity)) ci.setReturnValue(true);
    }

    /** Flames and boxes around your own camera would fill the view. */
    @Inject(method = "renderFlame", at = @At("HEAD"), cancellable = true)
    private void rhc$noFlame(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, Entity entity, org.joml.Quaternionf turn, CallbackInfo ci) {
        if (OwnBody.around(entity)) ci.cancel();
    }

    @Inject(method = "renderHitbox", at = @At("HEAD"), cancellable = true)
    private static void rhc$noBox(com.mojang.blaze3d.vertex.PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer out, Entity entity, float partial, float red, float green, float blue, CallbackInfo ci) {
        if (OwnBody.around(entity)) ci.cancel();
    }
}
