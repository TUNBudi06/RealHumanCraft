package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/** Your own ghost, which carries your eyes while you wait to be brought back, and the ghosts of others. */
public final class GhostView {
    /** Blocks per tick a ghost speeds up by, the share of its speed it keeps, and its size. */
    private static final double PUSH = 0.016, KEEPS = 0.86, SIZE = 0.5;
    /** Ticks it rises by itself after leaving the body, how strongly, and those its way back takes. */
    private static final int RISES = 34, RETURNS = 26;
    private static final double LIFT = 0.0105;
    /** Its eyes above its feet, and the blocks behind it in third person. */
    private static final float EYES = 1.62f, BEHIND = 4;

    private static boolean floats;
    private static Vec3 at = Vec3.ZERO, before = Vec3.ZERO, speed = Vec3.ZERO;
    private static int age, returning, alive;
    /** When the last death was, in ticks of the world. */
    private static long died;
    private static boolean wasDead;

    /** The shape of a ghost: a player that is in no world and that light goes through. */
    private static final class Shape extends RemotePlayer {
        final int whose;
        int leaves = -1;

        Shape(ClientLevel level, Player of) {
            super(level, of.getGameProfile());
            whose = of.getId();
            getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, of.getEntityData().get(DATA_PLAYER_MODE_CUSTOMISATION));
        }

        // Minecraft draws an invisible player see-through for those who may see them.
        @Override
        public boolean isInvisible() {
            return true;
        }

        @Override
        public boolean isInvisibleTo(Player player) {
            return false;
        }
    }

    private static final Map<Integer, Shape> SHAPES = new HashMap<>();
    private static final Map<Integer, Ghost.Drift> WHERE = new HashMap<>();

    /** You are a ghost right now. */
    static boolean floats() {
        return floats;
    }

    public static boolean floats(Entity camera) {
        return floats && camera == Minecraft.getInstance().player;
    }

    static int secondsLeft() {
        var mc = Minecraft.getInstance();
        if (DeathView.last == null || mc.level == null) return 0;
        return Math.max(0, DeathView.last.seconds() - (int) (mc.level.getGameTime() - died) / 20);
    }

    /** Leaves the body and closes the death screen. */
    static void stay() {
        var mc = Minecraft.getInstance();
        if (!floats) {
            floats = true;
            age = 0;
            speed = Vec3.ZERO;
            at = before = body(mc.player).subtract(0, 0.4, 0);
            mc.player.setXRot(35);
            tell(mc.player);
        }
        mc.setScreen(null);
    }

    private static Vec3 body(Player player) {
        var r = Ragdolls.of(player);
        return r == null ? player.position() : r.position();
    }

    static void clear() {
        floats = wasDead = false;
        returning = 0;
        SHAPES.clear();
        WHERE.clear();
    }

    static void receive(Level level, Ghost.Seen seen) {
        if (!(level instanceof ClientLevel l) || !(level.getEntity(seen.entity()) instanceof AbstractClientPlayer of)) return;
        var shape = SHAPES.get(seen.entity());
        if (shape == null) {
            if (seen.leaves()) return;
            shape = new Shape(l, of);
            place(shape, seen.where());
            place(shape, seen.where());
            SHAPES.put(seen.entity(), shape);
            Reactions.play(shape, "ghost_rise", 1);
        }
        WHERE.put(seen.entity(), seen.where());
        if (seen.leaves() && shape.leaves < 0) {
            shape.leaves = RETURNS;
            if (of.isAlive()) Reactions.play(shape, "ghost_return", 1);
        }
    }

    /** Feet under the eyes. */
    private static void place(Shape shape, Ghost.Drift to) {
        shape.setOldPosAndRot();
        shape.yHeadRotO = shape.yHeadRot;
        shape.yBodyRotO = shape.yBodyRot;
        shape.setPos(to.at().subtract(0, EYES, 0));
        shape.setYRot(to.yaw());
        shape.setXRot(to.pitch());
        shape.yHeadRot = to.yaw();
        shape.yBodyRot = Mth.rotLerp(0.15f, shape.yBodyRotO, to.yaw());
    }

    static void tick(Minecraft mc) {
        var player = mc.player;
        boolean dead = player.isDeadOrDying();
        if (dead && !wasDead) died = mc.level.getGameTime();
        alive = dead ? 0 : alive + 1;
        // What killed you last time is over by now.
        if (alive > 40) DeathView.last = null;
        wasDead = dead;
        if (floats && !dead) {
            floats = false;
            returning = RETURNS;
            before = at;
        } else if (returning > 0) returning--;
        if (floats) {
            drift(mc);
            if (++age % 4 == 0) tell(player);
        }
        for (var shape : List.copyOf(SHAPES.values())) {
            var of = mc.level.getEntity(shape.whose);
            if (of == null || shape.leaves == 0) {
                SHAPES.remove(shape.whose);
                WHERE.remove(shape.whose);
                continue;
            }
            shape.tickCount++;
            PlayerAnimationAccess.getPlayerAnimLayer(shape).tick();
            if (Reactions.playing(shape).isEmpty()) Reactions.play(shape, "ghost_float", 1);
            var to = WHERE.get(shape.whose);
            if (shape.leaves > 0) {
                shape.leaves--;
                // Down into the body, or away into the air.
                Vec3 end = of.isAlive() ? body((Player) of).add(0, EYES - 0.4, 0) : to.at().add(0, 0.12, 0);
                to = new Ghost.Drift(to.at().lerp(end, of.isAlive() ? 0.14 : 1), to.yaw(), to.pitch());
                WHERE.put(shape.whose, to);
            }
            Vec3 now = shape.position().add(0, EYES, 0);
            // Four ticks lie between two messages.
            place(shape, new Ghost.Drift(now.lerp(to.at(), 0.3), Mth.rotLerp(0.3f, shape.getYRot(), to.yaw()), to.pitch()));
        }
    }

    private static void tell(Player player) {
        PacketDistributor.sendToServer(new Ghost.Drift(at, player.getYRot(), player.getXRot()));
    }

    private static void drift(Minecraft mc) {
        var keys = mc.options;
        // Whatever these would do, a ghost can't.
        for (var key : List.of(keys.keyDrop, keys.keySwapOffhand, keys.keyInventory)) while (key.consumeClick()) { }
        boolean moves = mc.screen == null && age > RISES;
        double ahead = moves ? key(keys.keyUp.isDown()) - key(keys.keyDown.isDown()) : 0, left = moves ? key(keys.keyLeft.isDown()) - key(keys.keyRight.isDown()) : 0;
        double up = moves ? key(keys.keyJump.isDown()) - key(keys.keyShift.isDown()) : 0;
        Vec3 wish = new Vec3(left, 0, ahead).yRot((float) Math.toRadians(-mc.player.getYRot())).add(0, up, 0);
        speed = speed.scale(KEEPS).add(wish.lengthSqr() > 1 ? wish.normalize().scale(PUSH) : wish.scale(PUSH));
        if (age <= RISES) speed = speed.add(0, LIFT, 0);
        before = at;
        Vec3 step = Entity.collideBoundingBox(null, speed, AABB.ofSize(at, SIZE, SIZE, SIZE), mc.level, List.of());
        at = at.add(step);
        // Tied to its body, also when someone carries that away.
        Vec3 body = body(mc.player), off = at.subtract(body);
        if (off.length() > Ghost.RADIUS) at = body.add(off.normalize().scale(Ghost.RADIUS));
    }

    private static double key(boolean down) {
        return down ? 1 : 0;
    }

    /** Where your eyes are as a ghost. */
    public static Vec3 eyes(float partial, boolean outside) {
        Vec3 eyes = before.lerp(at, partial);
        if (!outside) return eyes;
        var player = Minecraft.getInstance().player;
        Vec3 back = eyes.subtract(player.getViewVector(partial).scale(BEHIND));
        return player.level().clip(new ClipContext(eyes, back, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getLocation().lerp(eyes, 0.05);
    }

    /** On the way back into the body, {@code eye} and {@code angles} are where that has its eyes. */
    public static Vec3 back(Entity camera, Vec3 eye, Vector3f angles, float partial) {
        if (returning == 0 || camera != Minecraft.getInstance().player) return eye;
        float t = Mth.clamp(1 - (returning - partial) / RETURNS, 0, 1);
        t = t * t * (3 - 2 * t);
        angles.set(Ragdoll.angles(Ragdoll.turn(new Vector3f(camera.getViewYRot(partial), camera.getViewXRot(partial), 0)).slerp(Ragdoll.turn(angles), t)));
        return at.lerp(eye, t);
    }

    /** How pale the world is to a ghost. */
    static float pale() {
        return floats ? 0.75f : returning / (float) RETURNS * 0.75f;
    }

    static void drawWorld(Minecraft mc, PoseStack pose, Vec3 camera, float partial) {
        if (SHAPES.isEmpty()) return;
        var buffers = mc.renderBuffers().bufferSource();
        for (var shape : SHAPES.values()) {
            boolean own = shape.whose == mc.player.getId();
            if (own && mc.options.getCameraType().isFirstPerson()) continue;
            Vec3 to = shape.getPosition(partial).subtract(camera);
            float yaw = Mth.rotLerp(partial, shape.yRotO, shape.getYRot());
            // It glows a little by itself.
            int light = LightTexture.pack(11, 11);
            mc.getEntityRenderDispatcher().render(shape, to.x, to.y, to.z, yaw, partial, pose, buffers, light);
            // Minecraft draws it so thin that it nearly gets lost; twice is right.
            mc.getEntityRenderDispatcher().render(shape, to.x, to.y, to.z, yaw, partial, pose, buffers, light);
        }
        buffers.endBatch();
    }

    static void draw(GuiGraphics g) {
        var mc = Minecraft.getInstance();
        // From inside a sack: rough cloth with light coming through the weave (2471).
        if (mc.player != null && mc.player.isAlive() && Prisoners.hooded(mc.player)) {
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xF22A1E12);
            g.blit(Injuries.id("textures/entity/sack.png"), 0, 0, g.guiWidth(), g.guiHeight(), 0f, 0f, 64, 32, 64, 32);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xB0140E08);
        }
        // The world has lost its colour for a ghost: a grey veil over it (2452).
        if (floats) g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x55787C80);
        if (!floats || mc.options.hideGui || mc.screen != null) return;
        int left = secondsLeft();
        g.drawCenteredString(mc.font, Component.translatable("realhumancraft.ghost.left", left / 60, "%02d".formatted(left % 60)), g.guiWidth() / 2, 12, 0xFFE8F4FF);
        g.drawCenteredString(mc.font, Component.translatable("realhumancraft.ghost.keys"), g.guiWidth() / 2, 24, 0xFFA8B4C0);
    }

    /** A ghost sees the distance in grey. */
    static void fog(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor e) {
        if (!floats) return;
        float grey = (e.getRed() * 0.3f + e.getGreen() * 0.59f + e.getBlue() * 0.11f) * 0.9f;
        e.setRed(grey);
        e.setGreen(grey);
        e.setBlue(grey * 1.04f);
    }

    private GhostView() {}
}
