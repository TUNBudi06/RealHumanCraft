package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** With F3+B, one box for each region of a body besides Minecraft's own big one. */
final class HitboxView {
    /** Floats for each region. */
    private static final int BOX = 13;
    private static final double FAR = 24;
    private static ByteBuffer in = Engine.buffer(4096), out = Engine.buffer(1024);

    /** shortcut: only in a world of your own, because a server keeps its anatomy files and ragdolls to itself. */
    static void draw(Minecraft mc, PoseStack pose, Vec3 camera, float partial) {
        if (!mc.getEntityRenderDispatcher().shouldRenderHitBoxes() || mc.getSingleplayerServer() == null || !Engine.Part.HITS.ready()) return;
        var world = mc.getSingleplayerServer().getLevel(mc.level.dimension());
        for (var e : mc.level.entitiesForRendering()) {
            boolean own = e == mc.player && mc.options.getCameraType().isFirstPerson();
            // What the server knows about it is what gets hit.
            if (own || e.distanceToSqr(camera) > FAR * FAR || !(world.getEntity(e.getId()) instanceof LivingEntity body)) continue;
            Vec3 at = (Fallen.of(body) == null ? e.getPosition(partial) : body.position()).subtract(camera);
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            draw(body, pose, mc);
            pose.popPose();
        }
        mc.renderBuffers().bufferSource().endBatch(RenderType.lines());
    }

    private static void draw(LivingEntity body, PoseStack pose, Minecraft mc) {
        var anatomy = Anatomy.of(body);
        if (anatomy == null) return;
        var input = Hitboxes.describe(body, anatomy, new Injuries.Blow(Injuries.Kind.BLUNT, 0, null, null, null), 0, false);
        int used = input.size() + anatomy.keys().size(), room = anatomy.regions().size() * BOX;
        if (in.capacity() < used * 4) in = Engine.buffer(used * 2);
        if (out.capacity() < room * 4) out = Engine.buffer(room * 2);
        in.asFloatBuffer().put(input.elements(), 0, input.size()).put(new float[anatomy.keys().size()]);
        if (NativeEngine.bodyPoses(in, used, out, room) != room) return;
        var lines = mc.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        for (int r = 0; r < anatomy.regions().size(); r++) {
            String region = anatomy.regions().get(r);
            if (Vitals.get(body, region + ".lost") > 0) continue;
            float[] b = new float[BOX];
            out.asFloatBuffer().get(r * BOX, b);
            pose.pushPose();
            pose.translate(b[10], b[11], b[12]);
            pose.mulPose(new Quaternionf(b[6], b[7], b[8], b[9]));
            boolean left = region.startsWith("left_"), right = region.startsWith("right_");
            LevelRenderer.renderLineBox(pose, lines, b[0], b[1], b[2], b[3], b[4], b[5], left ? 0.3f : 1, right ? 0.6f : 1, left ? 0.4f : 0.2f, 1);
            pose.popPose();
        }
    }

    private HitboxView() {}
}
