package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The rope on the wrists of a tied body, and from there to whoever leads them. It is measured off the arms as they are
 * drawn, so it cannot lag behind them. No rope is simulated.
 * shortcut: a tied body lying as a ragdoll shows none, until the ragdoll's arms can be asked where they are.
 */
final class RopeView<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/lead_knot.png");
    /** Steel for handcuffs. */
    private static final ResourceLocation STEEL = ResourceLocation.withDefaultNamespace("textures/block/iron_block.png");
    /** One cube a pixel long, stretched into each piece of rope. */
    private static final ModelPart PIECE;
    /** A sack over a prisoner's head, a little larger than the head, tied off at the neck. */
    private static final ModelPart SACK;
    private static final ResourceLocation BURLAP = Injuries.id("textures/entity/sack.png");

    static {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("piece", CubeListBuilder.create().texOffs(8, 8).addBox(-0.5f, -0.5f, 0, 1, 1, 1), PartPose.ZERO);
        PIECE = mesh.getRoot().bake(32, 32).getChild("piece");
        var sack = new MeshDefinition();
        sack.getRoot().addOrReplaceChild("sack", CubeListBuilder.create().texOffs(0, 0).addBox(-4.6f, -8.9f, -4.6f, 9.2f, 9.4f, 9.2f), PartPose.ZERO);
        SACK = sack.getRoot().bake(64, 32).getChild("sack");
    }

    private static final float THICK = 0.5f;

    RopeView(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float swing, float amount, float partial, float age, float yaw, float pitch) {
        if (Posture.move(body) != Posture.TIED || body.isInvisible() || PartPoser.drawingRagdoll() || FightingView.weight(body) < 0.6f) return;
        ModelPart right, left;
        var model = getParentModel();
        // The sack, drawn whatever the body is, so long as it has a head (2471).
        if ((Posture.of(body).act() & Grapple.HOOD) != 0 && model instanceof net.minecraft.client.model.HeadedModel headed
                && !(body == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson())) {
            pose.pushPose();
            headed.getHead().translateAndRotate(pose);
            SACK.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(BURLAP)), light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        if (model instanceof HumanoidModel<?> m) {
            right = m.rightArm;
            left = m.leftArm;
        } else if (model instanceof IllagerModel<?> illager) {
            right = illager.root().getChild("right_arm");
            left = illager.root().getChild("left_arm");
        } else return;
        boolean slim = model instanceof PlayerModel<?> && body instanceof AbstractClientPlayer p && p.getSkin().model() == PlayerSkin.Model.SLIM;
        int how = Posture.of(body).act();
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull((how & Grapple.CUFFS) != 0 ? STEEL : TEXTURE));
        // Bound feet: two turns round both ankles.
        if ((how & Grapple.FEET) != 0 && model instanceof HumanoidModel<?> legs) {
            for (var leg : new ModelPart[] {legs.rightLeg, legs.leftLeg}) {
                var at = new PoseStack();
                leg.translateAndRotate(at);
                for (float y : new float[] {9.5f, 10.5f}) {
                    var a = point(at, -2.2f, y, -2.2f);
                    var b = point(at, 2.2f, y + 0.2f, -2.2f);
                    var c = point(at, 2.2f, y + 0.4f, 2.2f);
                    var d = point(at, -2.2f, y + 0.6f, 2.2f);
                    piece(pose, vertices, light, a, b, THICK);
                    piece(pose, vertices, light, b, c, THICK);
                    piece(pose, vertices, light, c, d, THICK);
                    piece(pose, vertices, light, d, point(at, -2.2f, y + 0.8f, -2.2f), THICK);
                }
            }
        }
        var wrists = new Vector3f[2];
        // How far back and forward the forearms' ends reach, where they are tilted.
        float back = -99, front = 99;
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? right : left;
            // Across the arm, in its own pixels, a little proud of the sleeve.
            float side = i == 0 ? -1 : 1, wide = slim ? 3 : 4, from = side < 0 ? 1 - wide : -1;
            float x0 = from - 0.2f, x1 = from + wide + 0.2f, z = 2.2f;
            var at = new PoseStack();
            // The elbow bend comes with it (ModelPartMixin), which is right for the forearm.
            arm.translateAndRotate(at);
            // Three turns round the wrist.
            for (float y : new float[] {6.6f, 7.3f, 8}) {
                var a = point(at, x0, y, -z);
                var b = point(at, x1, y + 0.2f, -z);
                var c = point(at, x1, y + 0.4f, z);
                var d = point(at, x0, y + 0.6f, z);
                piece(pose, vertices, light, a, b, THICK);
                piece(pose, vertices, light, b, c, THICK);
                piece(pose, vertices, light, c, d, THICK);
                piece(pose, vertices, light, d, point(at, x0, y + 0.8f, -z), THICK);
            }
            wrists[i] = point(at, from + wide / 2, 8, 0);
            for (float x : new float[] {from, from + wide}) {
                for (float side2 : new float[] {-2, 2}) {
                    for (float y : new float[] {6, 10}) {
                        float deep = point(at, x, y, side2).z;
                        back = Math.max(back, deep);
                        front = Math.min(front, deep);
                    }
                }
            }
        }
        // Still on their way behind the back: nothing to knot yet.
        if (wrists[0].distance(wrists[1]) > 7) return;
        // Where they cross, each arm hides the other's turns: a lashing goes round both, the knot behind (+z).
        var mid = new Vector3f(wrists[0]).add(wrists[1]).mul(0.5f);
        back += 0.2f;
        front -= 0.3f;
        for (float x = -0.7f; x < 0.8f; x += 0.7f) {
            var a = new Vector3f(mid.x + x, mid.y - 2.2f, front);
            var b = new Vector3f(mid.x + x, mid.y - 2.2f, back);
            var c = new Vector3f(mid.x + x, mid.y + 2.2f, back + 0.1f);
            var d = new Vector3f(mid.x + x, mid.y + 2.2f, front);
            piece(pose, vertices, light, a, b, THICK);
            piece(pose, vertices, light, b, c, THICK);
            piece(pose, vertices, light, c, d, THICK);
        }
        var knot = new Vector3f(mid.x, mid.y, back + 0.2f);
        piece(pose, vertices, light, new Vector3f(knot).sub(0.6f, 0, 0), new Vector3f(knot).add(0.6f, 0, 0), 1.3f);
        for (int end = -1; end <= 1; end += 2) {
            var bend = new Vector3f(knot).add(end * 1.1f, 1.8f, 0.3f);
            piece(pose, vertices, light, knot, bend, THICK);
            piece(pose, vertices, light, bend, new Vector3f(bend).add(end * 0.3f, 1.8f, -0.1f), THICK);
        }
        if (Minecraft.getInstance().level.getEntity(Posture.of(body).partner()) instanceof Player leader) lead(pose, vertices, light, leader, knot, partial);
    }

    /** From the knot to the leader's hand, sagging while there is slack. */
    private static void lead(PoseStack pose, VertexConsumer vertices, int light, Player leader, Vector3f knot, float partial) {
        // The picture is drawn around the eye, turned as the world is.
        var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var hand = leader.getPosition(partial).add(net.minecraft.world.phys.Vec3.directionFromRotation(0, leader.yBodyRot).scale(0.3)).add(0, 0.8, 0).subtract(eye).toVector3f();
        var from = pose.last().pose().transformPosition(new Vector3f(knot).div(16));
        var back = pose.last().pose().invert(new org.joml.Matrix4f());
        float sag = Math.max(0, 2.2f - from.distance(hand)) * 0.25f + 0.05f;
        var last = knot;
        for (int i = 1; i <= 10; i++) {
            float t = i / 10f;
            var next = new Vector3f(from).lerp(hand, t).sub(0, sag * (float) Math.sin(Math.PI * t), 0);
            back.transformPosition(next).mul(16);
            piece(pose, vertices, light, last, next, THICK);
            last = next;
        }
    }

    private static Vector3f point(PoseStack at, float x, float y, float z) {
        return at.last().pose().transformPosition(new Vector3f(x, y, z).div(16)).mul(16);
    }

    /** A straight piece between two points, in the model's pixels. */
    private static void piece(PoseStack pose, VertexConsumer vertices, int light, Vector3f a, Vector3f b, float thick) {
        var way = new Vector3f(b).sub(a);
        float length = way.length();
        if (length < 0.01f) return;
        pose.pushPose();
        pose.translate(a.x / 16, a.y / 16, a.z / 16);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), way.div(length)));
        // A little over at both ends, so that corners close.
        pose.translate(0, 0, -thick / 64);
        pose.scale(thick, thick, length + thick / 4);
        PIECE.render(pose, vertices, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
