package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Takes over model drawing: to note where every part is, or to put the parts where a ragdoll says. */
public final class PartPoser {
    /** Implemented by every ModelPart through a mixin. */
    public interface Named {
        String rhc$name();

        void rhc$name(String name);

        /** Angle of the knee (above 0) or elbow (below 0) in radians. */
        float rhc$bend();

        void rhc$bend(float angle);

        /** What is left of it, or null for a whole one. */
        Limbs.Left rhc$left();

        void rhc$left(Limbs.Left left);
    }

    /** A drawn part, its pose and the index of the drawn part it hangs from (-1: none). */
    record Found(ModelPart part, Matrix4f pose, int ancestor) {}

    static final class Capture {
        final List<Found> parts = new ArrayList<>();
        /** The parts something came off, also those that are gone. */
        final List<Found> cut = new ArrayList<>();
        /** Includes parts without cubes. */
        final Set<ModelPart> visited = new LinkedHashSet<>();
        private int ancestor = -1;
    }

    private static Capture capture;
    private static Ragdoll ragdoll;

    /** Pixels from the shoulder to the elbow, and from the hip to the knee. */
    private static final float ELBOW = 4, KNEE = 6;
    /** How far a limb that hangs by its skin turns, in radians. */
    private static final float HANGS = 1.9f;
    /** The part this class is drawing right now looks after its bend itself. */
    private static boolean placing;

    static void bend(ModelPart limb, float angle) {
        // Too little to see, and unbent limbs are drawn faster.
        ((Named) (Object) limb).rhc$bend(Math.abs(angle) < 0.02f ? 0 : angle);
    }

    static float bendOf(ModelPart limb) {
        return ((Named) (Object) limb).rhc$bend();
    }

    private static float joint(float bend) {
        return bend < 0 ? ELBOW : KNEE;
    }

    /** From a limb's upper half to the lower one. */
    private static void bendAt(float bend, PoseStack.Pose pose) {
        float at = joint(bend) / 16;
        pose.pose().translate(0, at, 0).rotateX(bend).translate(0, -at, 0);
        pose.normal().rotateX(bend);
    }

    /** True while this class draws instead of ModelPart. Only ever set on the render thread. */
    public static boolean busy() {
        return capture != null || ragdoll != null;
    }

    static boolean capturing() {
        return capture != null;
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

    /** The same in pixels, for a limb that is only looked at. */
    static Matrix4f bend(ModelPart part, float y, Matrix4f pose) {
        float bend = bendOf(part), at = joint(bend);
        return bend == 0 || y <= at ? pose : pose.translate(0, at, 0).rotateX(bend).translate(0, -at, 0);
    }

    /** Turns what hangs by its skin so that it points down, as far as skin lets it. The pose is the one of its part. */
    static void swing(ModelPart part, PoseStack.Pose pose) {
        var left = Limbs.leftOf(part);
        var box = Limbs.box(part);
        float y = (box.minY + (box.maxY - box.minY) * left.hang()) / 16, x = (box.minX + box.maxX) / 32, z = box.maxZ / 16;
        var down = pose.pose().invert(new Matrix4f()).transformDirection(new Vector3f(0, -1, 0)).normalize();
        if (!down.isFinite()) return;
        var turn = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), down);
        if (turn.angle() > HANGS) turn.slerp(new Quaternionf(), 1 - HANGS / turn.angle());
        // Never quite straight: only the skin at the back holds it.
        turn.rotateX(-0.35f);
        pose.pose().translate(x, y, z).rotate(turn).translate(-x, -y, -z);
        pose.normal().rotate(turn);
    }

    /** Moves the pose of a part to one of its ends. */
    static void end(ModelPart part, float y, boolean hangs, PoseStack.Pose pose) {
        if (hangs && ragdoll == null) swing(part, pose);
        else bend(part, y + (hangs ? 0.01f : 0), pose);
    }

    /** On a bent limb, moves {@code pose} to the half that {@code y} is on. */
    static void bend(ModelPart part, float y, PoseStack.Pose pose) {
        if (ragdoll == null) {
            float bend = bendOf(part);
            if (bend != 0 && y > joint(bend)) bendAt(bend, pose);
            return;
        }
        Ragdoll.Piece piece = ragdoll.piece(part, false);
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
        if (placing) return;
        if (ragdoll == null) {
            float bend = bendOf(part);
            if (bend != 0) bendAt(bend, pose.last());
            return;
        }
        Ragdoll.Piece piece = ragdoll.piece(part, false);
        if (piece != null) ragdoll.place(piece, true, pose.last());
    }

    public static void render(ModelPart part, PoseStack pose, VertexConsumer out, int light, int overlay, int color) {
        var left = Limbs.leftOf(part);
        if (!part.visible || left == null && part.cubes.isEmpty() && part.children.isEmpty()) return;
        pose.pushPose();
        placing = true;
        part.translateAndRotate(pose);
        placing = false;
        boolean draws = !part.skipDraw && !part.cubes.isEmpty();
        if (capture != null) {
            int above = capture.ancestor;
            capture.visited.add(part);
            if (left != null) capture.cut.add(new Found(part, new Matrix4f(pose.last().pose()), above));
            if (draws) {
                capture.parts.add(new Found(part, new Matrix4f(pose.last().pose()), above));
                capture.ancestor = capture.parts.size() - 1;
            }
            if (left == null || !left.hidden()) for (ModelPart child : part.children.values()) render(child, pose, out, light, overlay, color);
            capture.ancestor = above;
        } else if (left != null && left.hidden()) {
            // Whatever sat on it is gone as well.
        } else if (ragdoll == null) {
            if (left != null && left.hang() > 0) {
                pose.pushPose();
                swing(part, pose.last());
                drawBoxes(Limbs.hanging(part, false), pose.last(), out, light, overlay, color);
                pose.popPose();
            }
            if (draws) {
                float bend = bendOf(part);
                if (bend == 0) {
                    drawWhole(part, pose.last(), out, light, overlay, color);
                } else {
                    var upper = pose.last();
                    pose.pushPose();
                    bendAt(bend, pose.last());
                    drawHalves(part, joint(bend), upper, pose.last(), out, light, overlay, color);
                    pose.popPose();
                }
            }
            for (ModelPart child : part.children.values()) child.render(pose, out, light, overlay, color);
        } else {
            Ragdoll.Piece piece = ragdoll.piece(part, true);
            if (piece != null) ragdoll.place(piece, false, pose.last());
            if (draws && !ragdoll.hidden(piece)) {
                if (piece == null || piece.isWhole()) {
                    drawWhole(part, pose.last(), out, light, overlay, color);
                } else {
                    drawShaped(part, piece, pose, out, light, overlay, color);
                }
            }
            for (ModelPart child : part.children.values()) render(child, pose, out, light, overlay, color);
        }
        pose.popPose();
    }

    private static void drawBoxes(List<ModelPart.Cube> cubes, PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int color) {
        drawHalf(cubes, Float.MAX_VALUE, false, pose, pose, out, light, overlay, color);
    }

    private static void drawWhole(ModelPart part, PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int color) {
        // Sodium draws boxes from its own copy, which knows nothing about torn sides.
        if (Limbs.leftOf(part) != null) drawBoxes(part.cubes, pose, out, light, overlay, color);
        else for (var cube : part.cubes) cube.compile(pose, out, light, overlay, color);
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
        var left = Limbs.leftOf(part);
        if (left != null && left.hang() > 0) {
            drawBoxes(part.cubes, upper, out, light, overlay, color);
            drawBoxes(Limbs.hanging(part, false), lower, out, light, overlay, color);
        } else drawHalves(part, piece.cut(), upper, lower, out, light, overlay, color);
        pose.popPose();
    }

    private static void drawHalves(ModelPart part, float cut, PoseStack.Pose upper, PoseStack.Pose lower, VertexConsumer out, int light, int overlay, int color) {
        drawHalf(part.cubes, cut, false, upper, lower, out, light, overlay, color);
        drawHalf(part.cubes, cut, true, lower, upper, out, light, overlay, color);
    }

    private static void drawHalf(List<ModelPart.Cube> cubes, float cut, boolean lower, PoseStack.Pose pose, PoseStack.Pose other, VertexConsumer out, int light, int overlay, int color) {
        Vector3f p = new Vector3f(), q = new Vector3f(), n = new Vector3f();
        for (var cube : cubes) {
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
