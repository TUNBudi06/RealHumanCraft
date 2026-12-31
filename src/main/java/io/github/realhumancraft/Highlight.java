package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** With a treatment in hand, the part of a patient it would go to lights up faintly before it is used. */
final class Highlight {
    /** What is lit: looked up once a tick, drawn every frame. */
    static String region;
    private static float[] box;
    private static LivingEntity patient, measured;
    private static int tick = -1;
    /** The corners of the six sides, each as bits: x, y, z. Wound so that only the near sides show. */
    private static final int[][] FACES = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};

    static void draw(Minecraft mc, PoseStack pose, Vec3 camera, float partial) {
        if (mc.player.tickCount != tick) {
            tick = mc.player.tickCount;
            find(mc);
        }
        if (region == null || mc.screen != null || patient.isRemoved()) return;
        // A ragdoll is where the server says it is.
        Vec3 at = (Ragdolls.of(patient) == null ? patient.getPosition(partial) : measured.position()).subtract(camera);
        pose.pushPose();
        pose.translate(at.x + box[10], at.y + box[11], at.z + box[12]);
        pose.mulPose(new Quaternionf(box[6], box[7], box[8], box[9]));
        var buffers = mc.renderBuffers().bufferSource();
        // Seen through what sticks out in front of it, such as an arm held across the chest.
        var out = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        var at4 = pose.last().pose();
        for (var face : FACES) {
            for (int corner : face) {
                out.addVertex(at4, box[(corner & 1) == 0 ? 0 : 3], box[(corner & 2) == 0 ? 1 : 4], box[(corner & 4) == 0 ? 2 : 5])
                        .setColor(1, 0.9f, 0.5f, 0.16f).setLight(LightTexture.FULL_BRIGHT);
            }
        }
        pose.popPose();
        buffers.endBatch(RenderType.textBackgroundSeeThrough());
    }

    private static void find(Minecraft mc) {
        region = null;
        var player = mc.player;
        if (!ClientConfig.HIGHLIGHT.get() || !(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity body)
                || !body.isAlive() || player.distanceTo(body) > 3.5) return;
        var kind = Actions.kindOf(player.getMainHandItem());
        if (kind == null) kind = Actions.kindOf(player.getOffhandItem());
        var anatomy = kind == null ? null : Anatomy.of(body);
        if (anatomy == null) return;
        patient = measured = body;
        if (Ragdolls.of(body) != null) {
            // shortcut: a lying ragdoll lights up only in a world of your own, like the F3+B boxes; a server would have to send the region.
            if (mc.getSingleplayerServer() == null || !(mc.getSingleplayerServer().getLevel(mc.level.dimension()).getEntity(body.getId()) instanceof LivingEntity real)) return;
            measured = real;
        }
        String aimed = Hitboxes.aimed(measured, player);
        if (aimed == null || !Actions.takes(kind, body, aimed)) return;
        float[] all = Hitboxes.boxes(measured, anatomy);
        if (all == null) return;
        int from = anatomy.regions().indexOf(aimed) * Hitboxes.BOX;
        box = Arrays.copyOfRange(all, from, from + Hitboxes.BOX);
        region = aimed;
    }

    private Highlight() {}
}
