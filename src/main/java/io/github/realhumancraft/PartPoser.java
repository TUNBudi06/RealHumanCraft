package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Takes over model drawing: to note where every part is, or to put the parts where a ragdoll says. */
public final class PartPoser {
    /** Implemented by every ModelPart through a mixin. */
    public interface Named {
        String rhc$name();

        void rhc$name(String name);
    }

    /** A drawn part, its pose and the index of the drawn part it hangs from (-1: none). */
    record Found(ModelPart part, Matrix4f pose, int ancestor) {}

    static final class Capture {
        final List<Found> parts = new ArrayList<>();
        /** Includes parts without cubes. */
        final Set<ModelPart> visited = new LinkedHashSet<>();
        private int ancestor = -1;
    }

    private static Capture capture;
    private static Ragdoll ragdoll;

    /** True while this class draws instead of ModelPart. Only ever set on the render thread. */
    public static boolean busy() {
        return capture != null || ragdoll != null;
    }

    static boolean drawingRagdoll() {
        return ragdoll != null;
    }

    static Capture capture(Runnable draw) {
        var result = capture = new Capture();
        try {
            draw.run();
        } finally {
            capture = null;
        }
        return result;
    }

    /** Draws something that is no part of the ragdoll. */
    static void free(Runnable draw) {
        var r = ragdoll;
        ragdoll = null;
        try {
            draw.run();
        } finally {
            ragdoll = r;
        }
    }

    /** On a ragdoll's bent limb, moves {@code pose} to the half that {@code y} is on. */
    static void bend(ModelPart part, float y, PoseStack.Pose pose) {
        Ragdoll.Piece piece = ragdoll == null ? null : ragdoll.piece(part, false);
        if (piece != null) ragdoll.place(piece, y > piece.cut(), pose);
    }

    static void draw(Ragdoll r, Runnable draw) {
        ragdoll = r;
        try {
            draw.run();
        } finally {
            ragdoll = null;
        }
    }

    public static void attach(ModelPart part, PoseStack pose) {
        Ragdoll.Piece piece = ragdoll == null ? null : ragdoll.piece(part, false);
        if (piece != null) ragdoll.place(piece, true, pose.last());
    }

    public static void render(ModelPart part, PoseStack pose, VertexConsumer out, int light, int overlay, int color) {
        if (!part.visible || part.cubes.isEmpty() && part.children.isEmpty()) return;
        pose.pushPose();
        part.translateAndRotate(pose);
        boolean draws = !part.skipDraw && !part.cubes.isEmpty();
        if (capture != null) {
            int above = capture.ancestor;
            capture.visited.add(part);
            if (draws) {
                capture.parts.add(new Found(part, new Matrix4f(pose.last().pose()), above));
                capture.ancestor = capture.parts.size() - 1;
            }
            for (ModelPart child : part.children.values()) render(child, pose, out, light, overlay, color);
            capture.ancestor = above;
        } else {
            Ragdoll.Piece piece = ragdoll.piece(part, true);
            if (piece != null) ragdoll.place(piece, false, pose.last());
            if (draws && !ragdoll.hidden(piece)) {
                if (piece == null || piece.isWhole()) {
                    for (var cube : part.cubes) cube.compile(pose.last(), out, light, overlay, color);
                } else {
                    drawShaped(part, piece, pose, out, light, overlay, color);
                }
            }
            for (ModelPart child : part.children.values()) render(child, pose, out, light, overlay, color);
        }
        pose.popPose();
    }

    /** Draws a soft part vertex by vertex, or a bent part as two halves that meet at the bend. */
    private static void drawShaped(ModelPart part, Ragdoll.Piece piece, PoseStack pose, VertexConsumer out, int light, int overlay, int color) {
        if (piece.isSoft()) {
            Vector3f[] at = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
            Vector3f normal = new Vector3f();
            for (var cube : part.cubes) {
                for (var face : cube.polygons) {
                    for (int i = 0; i < 4; i++) ragdoll.squash(piece, face.vertices[i].pos.div(16, at[i]));
                    at[1].sub(at[0], normal).cross(new Vector3f(at[2]).sub(at[0])).normalize();
                    // Mirrored cubes list their corners the other way round.
                    if (normal.dot(ragdoll.softNormal(piece, face.normal)) < 0) normal.negate();
                    for (int i = 0; i < 4; i++) {
                        var v = face.vertices[i];
                        out.addVertex(at[i].x, at[i].y, at[i].z, color, v.u, v.v, overlay, light, normal.x, normal.y, normal.z);
                    }
                }
            }
            return;
        }
        var upper = pose.last();
        pose.pushPose();
        var lower = pose.last();
        ragdoll.place(piece, true, lower);
        drawHalf(part, piece.cut(), false, upper, lower, out, light, overlay, color);
        drawHalf(part, piece.cut(), true, lower, upper, out, light, overlay, color);
        pose.popPose();
    }

    private static void drawHalf(ModelPart part, float cut, boolean lower, PoseStack.Pose pose, PoseStack.Pose other, VertexConsumer out, int light, int overlay, int color) {
        Vector3f p = new Vector3f(), q = new Vector3f(), n = new Vector3f();
        for (var cube : part.cubes) {
            for (var face : cube.polygons) {
                pose.transformNormal(face.normal, n);
                // Every face is a rectangle, so moving its corners to the cut keeps it a quad.
                var vs = face.vertices;
                boolean any = false;
                for (var v : vs) any |= lower ? v.pos.y > cut : v.pos.y < cut;
                if (!any) continue;
                for (int i = 0; i < 4; i++) {
                    var v = vs[i];
                    float x = v.pos.x, y = v.pos.y, z = v.pos.z, tu = v.u, tv = v.v;
                    boolean atCut = lower ? y < cut : y > cut;
                    if (atCut) {
                        // The neighbour straight across the cut has the same x and z.
                        var a = vs[(i + 1) % 4];
                        var b = vs[(i + 3) % 4];
                        var o = a.pos.y != y && a.pos.x == x && a.pos.z == z ? a : b;
                        float t = o.pos.y == y ? 0 : (cut - y) / (o.pos.y - y);
                        y = cut;
                        tu += (o.u - tu) * t;
                        tv += (o.v - tv) * t;
                    }
                    pose.pose().transformPosition(x / 16, y / 16, z / 16, p);
                    // Both halves share the points halfway between them, so the bend has no gap.
                    if (atCut) p.lerp(other.pose().transformPosition(x / 16, y / 16, z / 16, q), 0.5f);
                    out.addVertex(p.x, p.y, p.z, color, tu, tv, overlay, light, n.x, n.y, n.z);
                }
            }
        }
    }

    private PartPoser() {}
}
