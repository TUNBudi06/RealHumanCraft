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
    /** Room for the question, which is longer than the answer written over it. */
    private static final ThreadLocal<ByteBuffer> BUFFER = ThreadLocal.withInitial(() -> Engine.buffer(Math.max(IN, OUT)));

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

    /**
     * A hand taken to a spot in the world by the arm's two bones, as a block is put down: {@code t} from 0 (at rest)
     * through 0.5 (on the spot). False if Rust could not say.
     */
    static boolean reach(LivingEntity body, HumanoidModel<?> m, Vec3 spot, float t, boolean rightHand, float weight, float partial) {
        if (!Engine.Part.MOTION.ready() || weight <= 0) return false;
        double yaw = Math.toRadians(Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot));
        var d = spot.subtract(body.getPosition(partial));
        double scale = 16 / body.getScale();
        float right = (float) ((-Math.cos(yaw) * d.x - Math.sin(yaw) * d.z) * scale), ahead = (float) ((-Math.sin(yaw) * d.x + Math.cos(yaw) * d.z) * scale), up = (float) (d.y * scale);
        var buffer = BUFFER.get();
        buffer.asFloatBuffer().put(new float[] {PLACE, t, right, up, ahead, rightHand ? 1 : -1}, 0, IN);
        int written = NativeEngine.motionTool(buffer);
        if (written != OUT) {
            Engine.Part.MOTION.failed(written);
            return false;
        }
        var o = new float[OUT];
        buffer.asFloatBuffer().get(o);
        var arm = rightHand ? m.rightArm : m.leftArm;
        float w = weight;
        arm.xRot = Mth.lerp(w, arm.xRot, o[0]);
        arm.yRot = Mth.lerp(w, arm.yRot, o[1]);
        arm.zRot = Mth.lerp(w, arm.zRot, o[2]);
        PartPoser.bend(arm, Mth.lerp(w, PartPoser.bendOf(arm), -o[3]));
        return true;
    }

    /** A bow drawn to the cheek where one looks, a shield raised before the face, or food and drink brought to the mouth. */
    static void aim(LivingEntity body, HumanoidModel<?> m, float partial) {
        if (!Engine.Part.MOTION.ready() || !body.isUsingItem() || FightingView.holds(body) || Prone.flat(body) || body.isVisuallySwimming() || body.isFallFlying()) return;
        var use = body.getUseItem().getUseAnimation();
        int kind = use == net.minecraft.world.item.UseAnim.BOW ? 1 : use == net.minecraft.world.item.UseAnim.BLOCK ? 2
                : use == net.minecraft.world.item.UseAnim.EAT ? 3 : use == net.minecraft.world.item.UseAnim.DRINK ? 4
                : use == net.minecraft.world.item.UseAnim.CROSSBOW && !body.isPassenger() ? 5 : 0;
        if (kind == 0) return;
        // Someone hurt eats or drinks by a keyframe of their own.
        if (kind >= 3 && (body.isPassenger() || body instanceof net.minecraft.client.player.AbstractClientPlayer p && !Reactions.playing(p).isEmpty())) return;
        boolean right = body.getMainArm() == HumanoidArm.RIGHT == (body.getUsedItemHand() == InteractionHand.MAIN_HAND);
        var buffer = AIMS.get();
        float t = body.getTicksUsingItem() + partial;
        // A crossbow is spanned in its own time, given as CRANKED (25) ticks.
        if (kind == 5) t *= 25f / Math.max(1, net.minecraft.world.item.CrossbowItem.getChargeDuration(body.getUseItem(), body));
        buffer.asFloatBuffer().put(new float[] {kind, t, (float) Math.toRadians(body.getViewXRot(partial)), right ? 1 : -1}, 0, 4);
        int written = NativeEngine.motionAim(buffer);
        if (written != 8) {
            Engine.Part.MOTION.failed(written);
            return;
        }
        var o = new float[8];
        buffer.asFloatBuffer().get(o);
        // In over the first few ticks.
        float w = Mth.clamp((body.getTicksUsingItem() + partial) / 3, 0, 1);
        var arms = right ? new net.minecraft.client.model.geom.ModelPart[] {m.rightArm, m.leftArm} : new net.minecraft.client.model.geom.ModelPart[] {m.leftArm, m.rightArm};
        // Food takes one hand; the other is left as it was.
        for (int i = 0; i < (kind >= 3 ? 1 : 2); i++) {
            var arm = arms[i];
            arm.xRot = Mth.lerp(w, arm.xRot, o[i * 4]);
            arm.yRot = Mth.lerp(w, arm.yRot, o[i * 4 + 1]);
            arm.zRot = Mth.lerp(w, arm.zRot, o[i * 4 + 2]);
            PartPoser.bend(arm, Mth.lerp(w, PartPoser.bendOf(arm), -o[i * 4 + 3]));
        }
        if (kind == 5 && body.walkAnimation.speed(partial) < 0.15f && body.onGround()) {
            // Standing still, a foot in the stirrup, forward and bent.
            var leg = right ? m.rightLeg : m.leftLeg;
            leg.xRot = Mth.lerp(w, leg.xRot, -0.55f);
            leg.zRot = Mth.lerp(w, leg.zRot, 0);
            PartPoser.bend(leg, Mth.lerp(w, PartPoser.bendOf(leg), 0.7f));
        }
    }

    private static final ThreadLocal<ByteBuffer> AIMS = ThreadLocal.withInitial(() -> Engine.buffer(8));

    private ToolView() {}
}
