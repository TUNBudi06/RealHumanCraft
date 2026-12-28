package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Scratches and nicks that blades and arrows left on blocks. */
final class Scratches {
    /** Most at once; the oldest go first. */
    private static final int MOST = 64;

    private record Scratch(Vec3 at, Vector3f out, Vector3f along, Vector3f across) {}

    static final ArrayDeque<Scratch> ALL = new ArrayDeque<>();

    static void add(Vec3 at, Vector3f out) {
        var n = new Vector3f(out).normalize();
        var along = n.orthogonalize(Math.abs(n.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0), new Vector3f()).normalize();
        // Each at a slant of its own.
        along.rotateAxis((float) Math.sin(at.x * 37 + at.y * 17 + at.z * 29), n.x, n.y, n.z);
        if (ALL.size() >= MOST) ALL.removeFirst();
        ALL.add(new Scratch(at, n, along, along.cross(n, new Vector3f()).normalize()));
    }

    /** Three thin dark lines side by side, a hair off the block; a mark whose block is gone goes too. */
    static void draw(Level level, PoseStack.Pose pose, VertexConsumer out, Vec3 origin, float u) {
        ALL.removeIf(s -> level.getBlockState(BlockPos.containing(s.at.subtract(new Vec3(s.out).scale(0.02)))).isAir());
        for (var s : ALL) {
            var at = s.at.subtract(origin).toVector3f().add(s.out.x * 0.003f, s.out.y * 0.003f, s.out.z * 0.003f);
            int light = level.getMaxLocalRawBrightness(BlockPos.containing(s.at.add(new Vec3(s.out).scale(0.05))));
            int color = 0xC0000000 | (int) (light * 1.5f) * 0x010101;
            for (int line = -1; line <= 1; line++) {
                for (int k = 0; k < 4; k++) {
                    float a = (k == 1 || k == 2 ? 0.16f : -0.16f) * (line == 0 ? 1.2f : 0.9f), b = line * 0.045f + (k < 2 ? -0.007f : 0.007f);
                    out.addVertex(pose, at.x + s.along.x * a + s.across.x * b, at.y + s.along.y * a + s.across.y * b, at.z + s.along.z * a + s.across.z * b)
                            .setColor(color).setUv(u, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
                }
            }
        }
    }

    private Scratches() {}
}
