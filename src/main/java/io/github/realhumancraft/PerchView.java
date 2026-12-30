package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/** The client's part of {@link Perch}: what the keys ask for, and how everyone on a ledge or a seat looks. */
final class PerchView {
    private static final ByteBuffer BUFFER = Engine.buffer(12), ARM = Engine.buffer(4);
    /** Pixels of the model in blocks, and the height of the hips in them. */
    private static final float PIXEL = 0.9375f / 16, HIP = 12;

    /** A pose as of the last two ticks, and how much of it there is; it fades instead of ending. */
    private static final class Seen {
        final float[] was = new float[12], now = new float[12];
        float before, weight;
        Perch last;
    }

    private static final Map<Player, Seen> SEEN = new WeakHashMap<>();
    private static double ground;
    private static boolean asked, jumped, sneaked, backed;
    private static int side;

    private static void send(int what) {
        PacketDistributor.sendToServer(new Perch.Ask(what));
    }

    static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        for (var player : mc.level.players()) see(player);
        keys(mc, mc.player);
    }

    private static void see(Player player) {
        var at = Perch.of(player);
        var run = Perch.run(player);
        var seen = SEEN.get(player);
        if (seen == null) {
            if (at == null) return;
            SEEN.put(player, seen = new Seen());
        }
        System.arraycopy(seen.now, 0, seen.was, 0, 12);
        seen.before = seen.weight;
        if (at == null || run == null || !Engine.Part.MOTION.ready()) {
            seen.weight = Math.max(0, seen.weight - 0.2f);
            if (seen.weight == 0 && seen.before == 0) SEEN.remove(player);
            return;
        }
        float ticks = run.ticks;
        if (at.kind() == Perch.CLIMB) ticks /= at.arg();
        if (at.kind() == Perch.LOWER) ticks = Perch.CLIMBED - ticks / at.arg();
        BUFFER.asFloatBuffer().put(at.kind() == Perch.LOWER ? Perch.CLIMB : at.kind()).put(ticks).put((float) (player.tickCount / 20.0))
                .put(Perch.weak(player)).put(at.kind() == Perch.SIT || at.kind() == Perch.RISE ? at.arg() : 0).put(at.dir() != 0 ? 1 : 0);
        if (NativeEngine.motionPerch(BUFFER) != 12) return;
        BUFFER.asFloatBuffer().get(seen.now);
        // Over a drop the hips go to the edge: the player stays put, only the body is drawn there.
        if ((at.kind() == Perch.SIT || at.kind() == Perch.RISE) && at.arg() > 0) {
            var way = Direction.fromYRot(at.yaw());
            double far = (at.edge().x - player.getX()) * way.getStepX() + (at.edge().z - player.getZ()) * way.getStepZ();
            seen.now[1] -= (float) Math.max(0, far - 0.08) / PIXEL * Math.clamp(seen.now[0] / 10, 0, 1);
        }
        seen.weight = Math.min(1, seen.weight + 0.25f);
        seen.last = at;
        if (seen.before == 0) System.arraycopy(seen.now, 0, seen.was, 0, 12);
    }

    /** How much someone is up against a wall, from 0 to 1. */
    static float against(Player p, float partial) {
        var seen = SEEN.get(p);
        return seen == null || seen.last == null || seen.last.kind() == Perch.SIT || seen.last.kind() == Perch.RISE ? 0 : Mth.lerp(partial, seen.before, seen.weight);
    }

    static boolean holds(LivingEntity body) {
        return body instanceof Player p && SEEN.containsKey(p) && SEEN.get(p).weight > 0.3f;
    }

    private static boolean drop(Player p) {
        var back = Direction.fromYRot(p.getYRot()).getOpposite();
        return Perch.clear(p, p.position().add(back.getStepX() * 0.75, -2, back.getStepZ() * 0.75), 2);
    }

    /** Sneaking with a drop behind, so that a jump would let one down to hang. */
    static boolean canLower(Player p) {
        return p.onGround() && Perch.of(p) == null && !Prone.down(p) && !p.isPassenger() && drop(p);
    }

    static void input(MovementInputUpdateEvent e) {
        if (!(e.getEntity() instanceof LocalPlayer player)) return;
        var in = e.getInput();
        if (Perch.of(player) != null) {
            in.forwardImpulse = in.leftImpulse = 0;
            in.up = in.down = in.left = in.right = in.jumping = in.shiftKeyDown = false;
        } else if (in.shiftKeyDown && in.jumping && canLower(player)) {
            in.jumping = false;
        }
    }

    private static void keys(Minecraft mc, LocalPlayer player) {
        var keys = mc.options;
        boolean free = mc.screen == null;
        boolean jump = free && keys.keyJump.isDown(), sneak = free && keys.keyShift.isDown(), back = free && keys.keyDown.isDown(), on = free && keys.keyUp.isDown();
        var at = Perch.of(player);
        var run = Perch.run(player);
        var way = Direction.fromYRot(player.getYRot());
        if (player.onGround() || player.isInWater()) {
            ground = player.getY();
            asked = false;
        }
        if (at == null) {
            if (jump && !jumped && sneak && canLower(player)) {
                send(Perch.ASK_LOWER);
            } else if (!asked && !player.onGround() && !player.getAbilities().flying && !player.isPassenger()) {
                // Only after the leap has not cleared it: past the top, still pushing against it.
                if (jump && on && player.horizontalCollision && player.getDeltaMovement().y <= 0.05) {
                    var edge = Perch.ledge(player, way, player.isInWater() ? 0.6 : 0.05, 2.1);
                    if (edge != null && (player.isInWater() || edge.y - ground > 1.05 && edge.y - ground < 2.05)) {
                        send(Perch.ASK_CLIMB);
                        asked = true;
                    }
                } else if ((jump || free && keys.keyUse.isDown()) && player.getDeltaMovement().y < -0.35 && !player.isInWater() && Perch.ledge(player, way, 1.3, 2.4) != null) {
                    send(Perch.ASK_GRAB);
                    asked = true;
                }
            }
            side = 0;
        } else if (at.kind() == Perch.HANG) {
            if (jump && !jumped) send(Perch.ASK_CLIMB);
            else if (sneak && !sneaked || back && !backed) send(Perch.ASK_LET_GO);
            int to = free && keys.keyLeft.isDown() ? Perch.ASK_LEFT : free && keys.keyRight.isDown() ? Perch.ASK_RIGHT : Perch.ASK_STILL;
            if (to != (side == 0 ? Perch.ASK_STILL : side)) send(to);
            side = to;
        } else if (at.kind() == Perch.SIT && run != null && run.ticks > 8 && (jump || back || on || free && (keys.keyLeft.isDown() || keys.keyRight.isDown()))) {
            send(Perch.ASK_STAND);
        }
        // Hands on a wall one faces it and looks at them, over the rim at where one gets to; after that the head is free.
        if (at != null && run != null && at.kind() != Perch.SIT && at.kind() != Perch.RISE) {
            float u = run.ticks / at.arg();
            boolean climbs = at.kind() == Perch.CLIMB && u < Perch.CLIMBED;
            if (run.ticks < 10) player.setYRot(player.getYRot() + Mth.wrapDegrees(at.yaw() - player.getYRot()) * 0.3f);
            // Climbing, the eyes stay on the rim, which sinks past them.
            float to = !climbs || u < 9 ? -30 : u < 34 ? 48 : 5;
            if (run.ticks < 10 || climbs) player.setXRot(player.getXRot() + (to - player.getXRot()) * 0.18f);
        }
        jumped = jump;
        sneaked = sneak;
        backed = back;
    }

    static void pose(LivingEntity body, HumanoidModel<?> m, float partial) {
        if (!(body instanceof Player player)) return;
        var seen = SEEN.get(player);
        if (seen == null || seen.last == null) return;
        float w = Mth.lerp(partial, seen.before, seen.weight);
        if (w <= 0.001f) return;
        var o = new float[12];
        for (int i = 0; i < 12; i++) o[i] = Mth.lerp(partial, seen.was[i], seen.now[i]);
        float down = o[0] * w, back = o[1] * w, lean = o[2] * w;
        for (var part : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm}) {
            Motion.around(part, lean, 0, 0);
            part.y += down;
            part.z += back;
        }
        m.body.xRot += lean;
        m.head.xRot += o[11] * w;
        m.head.yRot = Mth.clamp(m.head.yRot, -1.4f, 1.4f);
        for (int i = 0; i < 2; i++) {
            var leg = i == 0 ? m.rightLeg : m.leftLeg;
            leg.y = Mth.lerp(w, leg.y, HIP + o[0]);
            leg.z = Mth.lerp(w, leg.z, o[1]);
            leg.xRot = Mth.lerp(w, leg.xRot, o[3 + i * 2]);
            leg.yRot *= 1 - w;
            leg.zRot = Mth.lerp(w, leg.zRot, i == 0 ? 0.04f : -0.04f);
            PartPoser.bend(leg, Mth.lerp(w, PartPoser.bendOf(leg), o[4 + i * 2]));
            var arm = i == 0 ? m.rightArm : m.leftArm;
            arm.xRot = Mth.lerp(w, arm.xRot, o[8]);
            arm.yRot *= 1 - w;
            arm.zRot = Mth.lerp(w, arm.zRot, i == 0 ? o[10] : -o[10]);
            PartPoser.bend(arm, Mth.lerp(w, PartPoser.bendOf(arm), o[9]));
            if (o[7] > 0.01f && seen.last.kind() != Perch.SIT && seen.last.kind() != Perch.RISE) {
                hand(player, seen.last, arm, i == 0 ? 1 : -1, Math.min(1, o[7]) * w, partial);
            }
        }
    }

    /** Puts a hand on the rim itself, wherever the body is by now. */
    private static void hand(Player player, Perch at, ModelPart arm, int out, float weight, float partial) {
        var way = Direction.fromYRot(at.yaw());
        Vec3 feet = player.getPosition(partial);
        boolean alongX = way.getAxis() == Direction.Axis.Z;
        double lift = at.dir() == 0 ? 0 : 0.07 * Math.max(0, out * Math.sin((player.tickCount + partial) * 0.35));
        Vec3 rim = new Vec3(alongX ? feet.x : at.edge().x, at.edge().y + 0.02 + lift, alongX ? at.edge().z : feet.z)
                .add(-way.getStepZ() * 0.3 * out + way.getStepX() * 0.05, 0, way.getStepX() * 0.3 * out + way.getStepZ() * 0.05).subtract(feet);
        double ahead = rim.x * way.getStepX() + rim.z * way.getStepZ(), right = rim.x * -way.getStepZ() + rim.z * way.getStepX();
        var to = new Vector3f((float) -right / PIXEL, 24.016f - (float) rim.y / PIXEL, (float) -ahead / PIXEL).sub(arm.x - out, arm.y, arm.z);
        // The shoulder comes some way towards what the arm cannot quite reach.
        float far = to.length();
        if (far > 10) {
            var shrug = new Vector3f(to).mul(Math.min(3, far - 10) / far * weight);
            arm.x += shrug.x;
            arm.y += shrug.y;
            arm.z += shrug.z;
            to.sub(shrug);
        }
        ARM.asFloatBuffer().put(to.x).put(to.y).put(to.z).put(out);
        if (NativeEngine.armReach(ARM) != 4) return;
        var turn = ARM.asFloatBuffer();
        arm.xRot = Mth.rotLerp(weight, arm.xRot * Mth.RAD_TO_DEG, turn.get(0) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        arm.yRot = Mth.lerp(weight, arm.yRot, turn.get(1));
        arm.zRot = Mth.lerp(weight, arm.zRot, turn.get(2));
        PartPoser.bend(arm, Mth.lerp(weight, PartPoser.bendOf(arm), -turn.get(3)));
    }

    private PerchView() {}
}
