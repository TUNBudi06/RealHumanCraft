package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The client of {@link Throws} and {@link Grapple}: what the keys ask for, the line a throw will fly (only for the one
 * who throws), where two who hold each other stand, ropes, and the thing in the air.
 */
final class HandsView {
    private static boolean aiming, pressed, squeezing, sneaked, jumped;
    private static int held;
    /** For the self-test and films: the last line that was drawn. */
    static List<Vec3> line = List.of();

    static void clear() {
        aiming = pressed = squeezing = sneaked = jumped = false;
        line = List.of();
    }

    static boolean aiming() {
        return aiming;
    }

    /** Whether this player is in a wrestle on the ground. */
    static boolean wrestles(Player player) {
        return Posture.move(player) >= Posture.ASTRIDE;
    }

    static boolean holds(Player player) {
        int move = Posture.move(player);
        return move == Posture.CLINCH || move == Posture.LOCK;
    }

    static boolean gripped(Player player) {
        int move = Posture.move(player);
        return move == Posture.CLINCHED || move == Posture.LOCKED;
    }

    private static void send(int what, int arg) {
        PacketDistributor.sendToServer(new Grapple.Act(what, arg));
    }

    static void use(InputEvent.InteractionKeyMappingTriggered e) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || e.isCanceled()) return;
        if (e.isAttack()) {
            attack(e, player);
            return;
        }
        if (!e.isUseItem()) return;
        if (aiming) {
            stop(e);
        } else if (holds(player)) {
            // With a rope in a hand it is for tying whoever is held.
            if (player.getMainHandItem().is(Grapple.TIES) || player.getOffhandItem().is(Grapple.TIES)) return;
            send(Grapple.THROW, 0);
            stop(e);
        } else if (Grapple.occupied(player)) {
            stop(e);
        } else if (e.getHand() == InteractionHand.MAIN_HAND && Throws.takes(player, mc.hitResult)) {
            aiming = true;
            held = 0;
            PacketDistributor.sendToServer(new Throws.Toss(Throws.WIND, 0, 0, 0));
            stop(e);
        }
    }

    private static void stop(InputEvent.InteractionKeyMappingTriggered e) {
        e.setCanceled(true);
        e.setSwingHand(false);
    }

    /** The attack key while the hands are busy with someone, or winding up. */
    private static void attack(InputEvent.InteractionKeyMappingTriggered e, LocalPlayer player) {
        if (pressAttack(player)) stop(e);
    }

    /** Whether this press was about what the hands are busy with. */
    static boolean pressAttack(LocalPlayer player) {
        boolean wrestles = wrestles(player), holds = holds(player), gripped = gripped(player);
        if (!aiming && !wrestles && !holds && !gripped && !Grapple.occupied(player)) return false;
        if (pressed) return true;
        pressed = true;
        if (aiming) {
            var aim = aim(player, 0);
            PacketDistributor.sendToServer(new Throws.Toss(Throws.THROW, aim[0], aim[1], charge()));
            aiming = false;
        } else if (wrestles) send(Grapple.STRIKE, 0);
        else if (gripped) send(Grapple.STRUGGLE, FightingView.direction());
        else if (Posture.move(player) == Posture.LOCK) {
            squeezing = true;
            send(Grapple.SQUEEZE, 1);
        } else if (holds) send(Grapple.STRIKE, FightingView.direction());
        return true;
    }

    private static float charge() {
        return Math.min(1, held / (float) Throws.FULL);
    }

    /** Yaw and pitch of the aim now: the look, and where it has wandered. */
    private static float[] aim(LocalPlayer player, float partial) {
        var wander = Throws.wander(held + partial, Throws.clumsy(player));
        return new float[] {player.getViewYRot(partial == 0 ? 1 : partial) + wander[0], Mth.clamp(player.getViewXRot(partial == 0 ? 1 : partial) + wander[1], -90, 90)};
    }

    static void tick(Minecraft mc) {
        var player = mc.player;
        if (player == null) {
            clear();
            return;
        }
        if (!mc.options.keyAttack.isDown()) {
            pressed = false;
            if (squeezing) {
                squeezing = false;
                send(Grapple.SQUEEZE, 0);
            }
        }
        if (aiming) {
            held++;
            if (!mc.options.keyUse.isDown() || mc.screen != null || !Throws.can(player) || held > 8 && Posture.move(player) != Posture.AIM) {
                aiming = false;
                PacketDistributor.sendToServer(new Throws.Toss(Throws.CANCEL, 0, 0, 0));
            }
        }
        boolean sneaks = mc.options.keyShift.isDown(), jumps = mc.options.keyJump.isDown();
        if (sneaks && !sneaked && (holds(player) || wrestles(player))) send(Grapple.DOWN, 0);
        if (jumps && !jumped && wrestles(player)) send(Grapple.STRUGGLE, 0);
        sneaked = sneaks;
        jumped = jumps;
    }

    /** Puts one who is held where the holder has them, every tick, so that the two never drift apart on screen. */
    static void place(LivingEntity body, Posture posture) {
        int move = posture.move();
        long left = Grapple.CLOSES - (body.level().getGameTime() - posture.since());
        // Your own eyes go down to the arm across the throat, from either end of it.
        if (body == Minecraft.getInstance().player && (move == Posture.LOCK || move == Posture.LOCKED) && left > 0)
            body.setXRot(Mth.lerp(1f / left, body.getXRot(), move == Posture.LOCK ? 28 : 18));
        if (move != Posture.LOCKED && move != Posture.CLINCHED || !(body.level().getEntity(posture.partner()) instanceof LivingEntity holder)) return;
        int how = move == Posture.LOCKED ? Posture.LOCK : Posture.CLINCH;
        var at = Grapple.spot(holder, how, holder.getYRot());
        float turned = holder.getYRot() + (how == Posture.LOCK ? 0 : 180);
        holder.yBodyRot = holder.yHeadRot;
        // Drawn in over the first ticks, as the server does it.
        if (left > 1) {
            at = body.position().lerp(at, 1.0 / left);
            turned = Mth.rotLerp(1f / left, body.yBodyRot, turned);
        }
        if (!body.level().noCollision(body, body.getBoundingBox().move(at.subtract(body.position())).deflate(0.05))) return;
        body.setPos(at.x, body.getY(), at.z);
        body.yBodyRot = turned;
        if (body == Minecraft.getInstance().player) body.setDeltaMovement(0, body.getDeltaMovement().y, 0);
        else body.yHeadRot = turned;
    }

    // --- Lines ---------------------------------------------------------------

    /** The flight from the hand to the first body or block, by the very function the thing itself flies with. */
    static List<Vec3> flight(LocalPlayer player, Throws.Kind kind, float yaw, float pitch, float charge) {
        float clumsy = Throws.clumsy(player);
        var v = Throws.velocity(player, yaw, pitch, Throws.speed(kind, charge, clumsy));
        var at = Throws.hand(player, yaw);
        return Throws.path(player, kind, at, v);
    }

    static void draw(Minecraft mc, PoseStack pose, Vec3 camera, float partial) {
        var player = mc.player;
        if (player == null || mc.level == null) return;
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = null;
        var shown = ClientConfig.THROW_LINE.get();
        var kind = Throws.kind(player.getMainHandItem());
        if (aiming && kind != null && shown != ClientConfig.ThrowLine.OFF) {
            var aim = aim(player, partial);
            line = flight(player, kind, aim[0], aim[1], Math.min(1, (held + partial) / Throws.FULL));
            lines = buffers.getBuffer(RenderType.lines());
            int segments = line.size() - 1, drawn = shown == ClientConfig.ThrowLine.SHORT ? Math.max(1, segments / 3) : segments;
            for (int i = 0; i < drawn; i++) segment(pose, lines, line.get(i).subtract(camera), line.get(i + 1).subtract(camera), 1, 1, 1, 0.55f);
            if (shown == ClientConfig.ThrowLine.FULL) {
                var end = line.getLast().subtract(camera);
                LevelRenderer.renderLineBox(pose, lines, end.x - 0.05, end.y - 0.05, end.z - 0.05, end.x + 0.05, end.y + 0.05, end.z + 0.05, 1, 0.3f, 0.2f, 0.9f);
            }
        }
        // The rope of whoever is led, from the leader's hand to their wrists.
        for (var e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity body) || Posture.move(body) != Posture.TIED) continue;
            var posture = Posture.of(body);
            if (!(mc.level.getEntity(posture.partner()) instanceof Player leader)) continue;
            var from = leader.getPosition(partial).add(Vec3.directionFromRotation(0, leader.yBodyRot).scale(0.3)).add(0, 0.8, 0);
            var to = body.getPosition(partial).subtract(Vec3.directionFromRotation(0, body.yBodyRot).scale(0.22)).add(0, 0.75 * body.getScale(), 0);
            if (lines == null) lines = buffers.getBuffer(RenderType.lines());
            var last = from;
            double sag = Math.max(0, 2.2 - from.distanceTo(to)) * 0.25 + 0.05;
            for (int i = 1; i <= 8; i++) {
                double t = i / 8.0;
                var next = from.lerp(to, t).add(0, -sag * Math.sin(Math.PI * t), 0);
                segment(pose, lines, last.subtract(camera), next.subtract(camera), 0.6f, 0.45f, 0.25f, 1);
                last = next;
            }
        }
        if (lines != null) buffers.endBatch(RenderType.lines());
    }

    private static void segment(PoseStack pose, VertexConsumer lines, Vec3 a, Vec3 b, float red, float green, float blue, float alpha) {
        var way = b.subtract(a).normalize();
        var last = pose.last();
        lines.addVertex(last, (float) a.x, (float) a.y, (float) a.z).setColor(red, green, blue, alpha).setNormal(last, (float) way.x, (float) way.y, (float) way.z);
        lines.addVertex(last, (float) b.x, (float) b.y, (float) b.z).setColor(red, green, blue, alpha).setNormal(last, (float) way.x, (float) way.y, (float) way.z);
    }

    // --- The thing in the air ------------------------------------------------

    static final class Flying extends EntityRenderer<Thrown> {
        Flying(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(Thrown one, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            if (one.item().isEmpty()) return;
            pose.pushPose();
            pose.translate(0, 0.12, 0);
            var kind = one.kind();
            var way = Vec3.directionFromRotation(one.getViewXRot(partial), one.getViewYRot(partial));
            pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), way.toVector3f()));
            if (kind == Throws.Kind.KNIFE || kind == Throws.Kind.AXE) {
                // End over end.
                if (one.getDeltaMovement().lengthSqr() > 0.01) pose.mulPose(Axis.XP.rotationDegrees((one.tickCount + partial) * 40));
                pose.translate(0, 0, 0.35);
                LodgedView.draw(pose, buffers, light, one.item(), one.level());
            } else if (kind == Throws.Kind.SPEAR) {
                pose.translate(0, 0, 0.5);
                LodgedView.draw(pose, buffers, light, one.item(), one.level());
            } else {
                if (one.getDeltaMovement().lengthSqr() > 0.01) pose.mulPose(Axis.XP.rotationDegrees((one.tickCount + partial) * 25));
                pose.scale(0.6f, 0.6f, 0.6f);
                Minecraft.getInstance().getItemRenderer().renderStatic(one.item(), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, pose, buffers, one.level(), one.getId());
            }
            pose.popPose();
            super.render(one, yaw, partial, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(Thrown one) {
            return TextureAtlas.LOCATION_BLOCKS;
        }
    }

    private HandsView() {}
}
