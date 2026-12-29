package io.github.realhumancraft;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** A patient who will not hold still: their picture jerks, in the world and in the body screen. */
public final class Struggling {
    /** Ticks one struggle shows. */
    static final int TICKS = 20;

    private static final Map<LivingEntity, Integer> SINCE = new WeakHashMap<>();
    /** Whose matrix was pushed, so that it is popped even if the struggle ends between the two. */
    private static LivingEntity pushed;

    static void receive(Care.Struggle said) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(said.target()) instanceof LivingEntity body)) return;
        SINCE.put(body, body.tickCount);
        BodyScreen.struggled(said.target(), said.over());
    }

    static boolean of(LivingEntity body) {
        Integer since = SINCE.get(body);
        return since != null && body.tickCount - since < TICKS;
    }

    static void before(RenderLivingEvent.Pre<?, ?> e) {
        var body = e.getEntity();
        if (e.isCanceled()) return;
        if (!of(body)) {
            // Under a saw.
            if (Works.shake(body) instanceof net.minecraft.world.phys.Vec3 by) {
                e.getPoseStack().pushPose();
                e.getPoseStack().translate(by.x, by.y, by.z);
                pushed = body;
            }
            return;
        }
        float time = body.tickCount - SINCE.get(body) + e.getPartialTick(), strength = 1 - time / TICKS;
        var pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(Math.sin(time * 2.1) * 0.09 * strength, 0, Math.cos(time * 2.9) * 0.05 * strength);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float) Math.sin(time * 1.7) * 22 * strength));
        pushed = body;
    }

    static void after(RenderLivingEvent.Post<?, ?> e) {
        if (pushed != e.getEntity()) return;
        e.getPoseStack().popPose();
        pushed = null;
    }

    private Struggling() {}
}
