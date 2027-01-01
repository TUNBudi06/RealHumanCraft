package io.github.realhumancraft;

import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The swing of a hand at work on a block, in place of Minecraft's own: a pick, an axe or a fist swung down onto the
 * block, a shovel pushed into the ground, a block reached out and put down. The hand goes to the very spot by the arm's
 * two bones (native/motion/src/tool.rs). For the player it is where they look; for anyone else a little ahead of
 * their eyes.
 */
final class ToolView {
    private static final int MINE = 1, DIG = 2, PLACE = 3, IN = 6, OUT = 5;
    /** Blocks ahead of the eyes that someone else is taken to work at. */
    private static final double AHEAD = 2.5;
    private static final ThreadLocal<ByteBuffer> BUFFER = ThreadLocal.withInitial(() -> Engine.buffer(OUT));

    static void pose(LivingEntity body, HumanoidModel<?> m, float partial) {
        if (!Engine.Part.MOTION.ready() || !body.swinging || FightingView.holds(body) || Works.busy(body)) return;
        var mc = Minecraft.getInstance();
        var stack = body.getItemInHand(body.swingingArm == null ? InteractionHand.MAIN_HAND : body.swingingArm);
        int kind;
        Vec3 spot;
        if (body == mc.player) {
            if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
            if (mc.options.keyAttack.isDown()) kind = stack.getItem() instanceof ShovelItem ? DIG : MINE;
            else if (mc.options.keyUse.isDown() && stack.getItem() instanceof BlockItem) kind = PLACE;
            else return;
            spot = hit.getLocation();
        } else {
            kind = stack.getItem() instanceof BlockItem ? PLACE : stack.getItem() instanceof ShovelItem ? DIG : MINE;
            spot = body.getEyePosition(partial).add(body.getViewVector(partial).scale(AHEAD));
        }
        double yaw = Math.toRadians(Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot));
        var d = spot.subtract(body.getPosition(partial));
        double scale = 16 / body.getScale();
        float right = (float) ((-Math.cos(yaw) * d.x - Math.sin(yaw) * d.z) * scale), ahead = (float) ((-Math.sin(yaw) * d.x + Math.cos(yaw) * d.z) * scale), up = (float) (d.y * scale);
        boolean rightHand = body.getMainArm() == HumanoidArm.RIGHT == (body.swingingArm != InteractionHand.OFF_HAND);
        var buffer = BUFFER.get();
        buffer.asFloatBuffer().put(new float[] {kind, body.getAttackAnim(partial), right, up, ahead, rightHand ? 1 : -1}, 0, IN);
        int written = NativeEngine.motionTool(buffer);
        if (written != OUT) {
            Engine.Part.MOTION.failed(written);
            return;
        }
        var o = new float[OUT];
        buffer.asFloatBuffer().get(o);
        var arm = rightHand ? m.rightArm : m.leftArm;
        float w = o[4];
        arm.xRot = Mth.lerp(w, arm.xRot, o[0]);
        arm.yRot = Mth.lerp(w, arm.yRot, o[1]);
        arm.zRot = Mth.lerp(w, arm.zRot, o[2]);
        PartPoser.bend(arm, Mth.lerp(w, PartPoser.bendOf(arm), -o[3]));
    }

    private ToolView() {}
}
