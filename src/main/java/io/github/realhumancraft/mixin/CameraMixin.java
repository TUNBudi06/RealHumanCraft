package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Ragdolls;
import io.github.realhumancraft.Reactions;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First person: the view follows your own head, in a reaction to a hit and when you fall dead. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch, float roll);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    public abstract float getYRot();

    @Shadow
    public abstract float getXRot();

    @Shadow(remap = false)
    public abstract float getRoll();

    @Shadow
    public abstract Vec3 getPosition();

    @Inject(method = "setup", at = @At("TAIL"))
    private void rhc$followHead(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo ci) {
        if (detached) return;
        Vector3f angles = new Vector3f();
        Vec3 eye = Ragdolls.headView(entity, partialTick, angles);
        if (eye != null) {
            setRotation(angles.x, angles.y, angles.z);
            setPosition(eye);
            return;
        }
        float[] view = Reactions.view(entity, partialTick);
        if (view == null) return;
        setRotation(getYRot() + view[0], Mth.clamp(getXRot() + view[1], -90, 90), getRoll() + view[2]);
        setPosition(getPosition().add(0, view[3], 0));
    }
}
