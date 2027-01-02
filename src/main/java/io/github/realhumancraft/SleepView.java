package io.github.realhumancraft;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Someone asleep in bed lies loose rather than stiff: the head rolled to one side, one hand resting on the belly and
 * the other at the side, a knee a little bent, and the hand on the belly rising and falling with the breath. Which
 * side is theirs stays the same from night to night. The model is drawn lying by the game; this only moves the parts.
 */
final class SleepView {
    static void pose(LivingEntity body, HumanoidModel<?> m, float partial) {
        if (!body.isSleeping() || PartPoser.drawingRagdoll()) return;
        // Someone hurt lies by a keyframe of their own.
        if (body instanceof AbstractClientPlayer p && !Reactions.playing(p).isEmpty()) return;
        float w = body instanceof Player p ? Mth.clamp((p.getSleepTimer() + partial) / 20, 0, 1) : 1;
        w = w * w * (3 - 2 * w);
        // Which way they roll, from who they are.
        float s = (body.getUUID().getLeastSignificantBits() & 1) == 0 ? 1 : -1;
        float breath = Mth.sin((body.tickCount + partial) * 0.21f) * 0.05f;
        m.head.yRot = Mth.lerp(w, m.head.yRot, 0.45f * s);
        m.head.xRot = Mth.lerp(w, m.head.xRot, 0.1f);
        m.head.zRot = Mth.lerp(w, m.head.zRot, 0.12f * s);
        var onBelly = s > 0 ? m.rightArm : m.leftArm;
        var atSide = s > 0 ? m.leftArm : m.rightArm;
        // Forward is up, lying down: the hand comes over onto the belly.
        onBelly.xRot = Mth.lerp(w, onBelly.xRot, -0.55f + breath);
        onBelly.yRot = Mth.lerp(w, onBelly.yRot, 0);
        onBelly.zRot = Mth.lerp(w, onBelly.zRot, 0.2f * s);
        PartPoser.bend(onBelly, Mth.lerp(w, PartPoser.bendOf(onBelly), -1.35f));
        atSide.xRot = Mth.lerp(w, atSide.xRot, 0.05f);
        atSide.yRot = Mth.lerp(w, atSide.yRot, 0);
        atSide.zRot = Mth.lerp(w, atSide.zRot, 0.12f * s);
        PartPoser.bend(atSide, Mth.lerp(w, PartPoser.bendOf(atSide), -0.2f));
        var bent = s > 0 ? m.leftLeg : m.rightLeg;
        var straight = s > 0 ? m.rightLeg : m.leftLeg;
        bent.xRot = Mth.lerp(w, bent.xRot, -0.3f);
        bent.zRot = Mth.lerp(w, bent.zRot, 0.08f * s);
        PartPoser.bend(bent, Mth.lerp(w, PartPoser.bendOf(bent), 0.5f));
        straight.xRot = Mth.lerp(w, straight.xRot, 0);
        straight.zRot = Mth.lerp(w, straight.zRot, 0.04f * s);
        PartPoser.bend(straight, Mth.lerp(w, PartPoser.bendOf(straight), 0.1f));
    }

    private SleepView() {}
}
