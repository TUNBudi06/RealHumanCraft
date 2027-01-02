package io.github.realhumancraft.mixin;

import io.github.realhumancraft.GhostView;
import io.github.realhumancraft.FightingView;
import io.github.realhumancraft.OwnBody;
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

/** First person: the view is at the eyes of your own head, in every animation and when you fall. */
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
        if (GhostView.floats(entity)) {
            setRotation(entity.getViewYRot(partialTick), entity.getViewXRot(partialTick), 0);
            setPosition(GhostView.eyes(partialTick, detached));
            return;
        }
        if (detached) return;
        // Yaw, pitch and roll; both steps change them in place.
        Vector3f angles = new Vector3f(getYRot(), getXRot(), getRoll());
        Vec3 eye = Reactions.view(entity, partialTick, OwnBody.eyes(entity, partialTick, getPosition()), angles);
        eye = Ragdolls.headView(entity, partialTick, eye, angles);
        FightingView.jolt(entity, angles, partialTick);
        io.github.realhumancraft.Clutch.pull(entity, angles, partialTick);
        eye = GhostView.back(entity, eye, angles, partialTick);
        setRotation(angles.x, Mth.clamp(angles.y, -90, 90), angles.z);
        setPosition(eye);
        OwnBody.aim(entity, partialTick, eye);
    }
}
