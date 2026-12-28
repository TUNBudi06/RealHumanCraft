package io.github.realhumancraft;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/** What you see, hear and can still do yourself with a hurt body. */
public final class Senses {
    static final KeyMapping LIE = new KeyMapping("key.realhumancraft.lie", InputConstants.KEY_Z, "key.categories.realhumancraft");
    static final KeyMapping GRAB = new KeyMapping("key.realhumancraft.grab", InputConstants.KEY_G, "key.categories.realhumancraft");
    /** Drags a limp body, then takes it on the shoulder, then puts it down. */
    static final KeyMapping CARRY = new KeyMapping("key.realhumancraft.carry", InputConstants.KEY_V, "key.categories.realhumancraft");
    /** Animations that your legs are too busy for. */
    private static final Set<String> ROOTED = Set.of("wake", "wake_front", "get_up");
    /** How much a movement shakes your view; blows on any part count the same. */
    private static final Map<String, Float> SHAKES = Map.of("stagger", 1f, "hard_fall", 0.9f, "limb_lost", 1f, "armor_hit", 0.3f, "shield_right_hit", 0.25f, "shield_left_hit", 0.25f);
    private static final float SHAKE_HIT = 0.5f, SHAKE_STAYS = 0.82f;
    /** Degrees of the hardest shake, and of the worst dizziness. */
    private static final float SHAKES_BY = 5, SWAYS_BY = 5;
    /** Blood and air lost from which the view goes black for moments; at 0.38 and 0.6 someone faints. */
    private static final float FLICKER_BLOOD = 0.28f, FLICKER_AIR = 0.47f;
    /** Ticks the ears ring after a blast. */
    private static final int RINGS = 120;
    private static final SoundEvent RINGING = SoundEvent.createVariableRangeEvent(Injuries.id("ringing"));
    private static float shake, shakeBefore, beat;
    private static int ringing;
    /** Takes the colour out of the picture; null until it is needed, or when the card can't do it. */
    private static PostChain pale;
    private static boolean noPale;
    private static int paleWidth, paleHeight;

    /** Darkness over the whole view, 0 to 1. */
    static float dark;
    private static float darkBefore;

    /** Ticks the blur at the sight of a wound lasts, and how many bad ones were seen. */
    private static final int SHOCK = 60;
    private static int shock;
    private static long badSeen;

    static void tick(Minecraft mc) {
        var player = mc.player;
        while (LIE.consumeClick()) PacketDistributor.sendToServer(new Vitals.LieDown(Vitals.get(player, Vitals.REST) == 0));
        while (GRAB.consumeClick()) PacketDistributor.sendToServer(new Actions.Grab(player.isShiftKeyDown()));
        while (CARRY.consumeClick()) PacketDistributor.sendToServer(new Carry.Ask(player.isShiftKeyDown()));
        shakeBefore = shake;
        shake *= SHAKE_STAYS;
        if (ringing > 0) ringing--;
        beat(mc, player);
        darkBefore = dark;
        dark += (darkness(player) - dark) * 0.12f;
        // The first sight of a bad wound of your own blurs everything for a moment.
        long bad = Marks.of(player).stream().filter(m -> m.peak() >= 0.6f && m.kind() > 0).count();
        if (bad > badSeen) shock = SHOCK;
        badSeen = bad;
        if (shock > 0) shock--;
        // The head turns only so far on a body that lies still.
        if (Vitals.down(player)) {
            player.setYRot(player.yBodyRot + Mth.clamp(Mth.wrapDegrees(player.getYRot() - player.yBodyRot), -60, 60));
        }
    }

    /** Your own body has just made this movement. */
    static void felt(String movement) {
        float much = movement.startsWith("hit_") || movement.startsWith("stuck_") ? SHAKE_HIT : SHAKES.getOrDefault(movement, 0f);
        shake = Math.max(shake, much * ClientConfig.SHAKE.get() / 100f);
        if (!movement.equals("stagger") || ClientConfig.BODY_SOUNDS.get() == 0) return;
        ringing = RINGS;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(RINGING, 1, 0.5f * ClientConfig.BODY_SOUNDS.get() / 100));
    }

    /** The heart, once the body is in trouble. */
    private static void beat(Minecraft mc, Player player) {
        float worry = Math.max(Vitals.get(player, "vital.blood") * 2, Math.max(Vitals.get(player, "vital.oxygen"), Math.max(Vitals.get(player, "vital.pain") * 0.8f, Vitals.get(player, "vital.adrenaline") * 0.7f))) - 0.25f;
        if (worry <= 0 || !player.isAlive()) return;
        beat += Vitals.get(player, "vital.pulse") / 1200;
        if (beat < 1) return;
        beat = 0;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WARDEN_HEARTBEAT, 1.1f, Math.min(0.7f, 0.2f + worry) * ClientConfig.BODY_SOUNDS.get() / 100));
    }

    /** Turns {@code angles} (yaw, pitch, roll) with a blow, and slowly with fever, poison or too much medicine. */
    static void view(Player player, Vector3f angles, float partial) {
        float hard = Mth.lerp(partial, shakeBefore, shake) * SHAKES_BY;
        double t = Motion.now();
        if (hard > 0.02f) angles.add(hard * Mth.sin((float) (t * 71)), hard * Mth.sin((float) (t * 83 + 1)), hard * 0.7f * Mth.sin((float) (t * 59 + 2)));
        float dizzy = Mth.clamp(Math.max(Vitals.get(player, "vital.fever") - 0.35f, Math.max(Vitals.sick(player) * 0.8f, Vitals.get(player, "vital.numb") - 1)), 0, 1) * ClientConfig.EFFECTS.get() / 100f * SWAYS_BY;
        if (dizzy > 0) angles.add(dizzy * 0.6f * Mth.sin((float) (t * 0.7)), dizzy * 0.5f * Mth.sin((float) (t * 0.53 + 1)), dizzy * Mth.sin((float) (t * 0.41)));
    }

    /** Your eyes give up: no focus and no colour. */
    private static void weaken(Minecraft mc, GuiGraphics g, float waking) {
        var player = mc.player;
        float blood = Vitals.get(player, "vital.blood"), air = Vitals.get(player, "vital.oxygen"), much = player.isAlive() ? ClientConfig.EFFECTS.get() / 100f : 0;
        float blur = Math.max(Math.max((blood - 0.18f) * 20, (air - 0.32f) * 12), (Vitals.get(player, "brain") - 0.1f) * 6) * much;
        blur = Math.max(blur, 3f * shock / SHOCK * much);
        blur(mc, g, Math.min(4, blur), waking);
        float grey = Mth.clamp(Math.max((blood - 0.1f) * 2.8f, (air - 0.3f) * 1.5f) * much, 0, 0.85f);
        fade(mc, g, Math.max(grey, GhostView.pale()));
    }

    private static void blur(Minecraft mc, GuiGraphics g, float blur, float waking) {
        if (waking >= 0) blur = Math.max(blur, 9 * (1 - waking / 0.75f));
        var effect = mc.gameRenderer.blurEffect;
        if (blur < 1 || effect == null) return;
        g.flush();
        effect.setUniform("Radius", blur);
        effect.process(0);
        mc.getMainRenderTarget().bindWrite(false);
    }

    private static void fade(Minecraft mc, GuiGraphics g, float grey) {
        if (grey < 0.02f || noPale) return;
        try {
            if (pale == null) pale = new PostChain(mc.getTextureManager(), mc.getResourceManager(), mc.getMainRenderTarget(), Injuries.id("shaders/post/pale.json"));
        } catch (IOException | RuntimeException e) {
            noPale = true;
            RealHumanCraft.LOG.warn("Colours will not fade", e);
            return;
        }
        int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
        if (w != paleWidth || h != paleHeight) pale.resize(paleWidth = w, paleHeight = h);
        g.flush();
        pale.setUniform("Saturation", 1 - grey);
        pale.process(0);
        mc.getMainRenderTarget().bindWrite(false);
    }

    /** Black for a moment, again and again, more and more often. */
    private static float flicker(Player player) {
        float near = Mth.clamp(Math.max((Vitals.get(player, "vital.blood") - FLICKER_BLOOD) * 9, (Vitals.get(player, "vital.oxygen") - FLICKER_AIR) * 7), 0, 1);
        if (near == 0 || !player.isAlive() || Vitals.out(player)) return 0;
        double t = Motion.now();
        float wave = Mth.sin((float) (t * 2.1)) * Mth.sin((float) (t * 3.7 + 1)) + 0.25f * Mth.sin((float) (t * 9));
        return Mth.clamp((wave - 0.85f + 0.5f * near) * 6, 0, 0.96f) * ClientConfig.EFFECTS.get() / 100;
    }

    private static float darkness(Player player) {
        if (!player.isAlive()) return 0;
        if (Vitals.out(player)) return 0.97f;
        float blood = (Vitals.get(player, "vital.blood") - 0.12f) * 3, air = (Vitals.get(player, "vital.oxygen") - 0.25f) * 2;
        // Heavy eyelids come and go.
        float tired = (Vitals.get(player, "vital.sleep") - 0.7f) * (1.2f + (float) Math.sin(player.tickCount * 0.08f));
        return Mth.clamp(Math.max(blood, Math.max(air, tired)), 0, 0.85f);
    }

    /** Darkness from outside in, and a dark side for a blind eye. */
    static void draw(GuiGraphics g, float partial) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        int w = g.guiWidth(), h = g.guiHeight();
        float waking = Reactions.progress(mc.player, "wake", partial);
        weaken(mc, g, waking);
        if (waking >= 0) wake(g, w, h, waking);
        float now = Math.max(Mth.lerp(partial, darkBefore, dark), flicker(mc.player));
        if (now > 0.01f) {
            g.fill(0, 0, w, h, black(now * now));
            int edge = (int) (h * 0.6f * now);
            g.fillGradient(0, 0, w, edge, black(now), 0);
            g.fillGradient(0, h - edge, w, h, 0, black(now));
        }
        float left = blind(mc, "eye_left"), right = blind(mc, "eye_right");
        for (int i = 0; i < 32; i++) {
            // Black at the outer edge, clear a little past the middle.
            float side = Mth.clamp((0.55f - (i + 0.5f) / 32) * 5, 0, 1);
            float a = Math.max(left * side, right * Mth.clamp(((i + 0.5f) / 32 - 0.45f) * 5, 0, 1));
            // What is left without both eyes is light and shadow.
            if (left > 0 && right > 0) a = 0.97f;
            if (a > 0) g.fill(w * i / 32, 0, w * (i + 1) / 32, h, black(a));
        }
    }

    /** The eyes open and fall shut a few times, and only then see clearly. */
    private static void wake(GuiGraphics g, int w, int h, float progress) {
        float t = progress * 8;
        int lid = (int) (h * 0.52f * Mth.clamp(1 - t * 0.3f + 0.5f * Mth.cos(t * 4.2f), 0, 1));
        if (lid == 0) return;
        g.fill(0, 0, w, lid, black(1));
        g.fill(0, h - lid, w, h, black(1));
        // Lashes have no sharp edge.
        g.fillGradient(0, lid, w, lid + h / 12, black(1), 0);
        g.fillGradient(0, h - lid - h / 12, w, h - lid, 0, black(1));
    }

    private static float blind(Minecraft mc, String eye) {
        return Vitals.get(mc.player, eye) >= 0.7f ? 0.98f : 0;
    }

    private static int black(float alpha) {
        return (int) (alpha * 255) << 24;
    }

    /** Share of every sound that still gets through; both ears count half. */
    public static float hearing() {
        var player = Minecraft.getInstance().player;
        if (player == null || !player.isAlive()) return 1;
        float ears = 1 - 0.45f * (Vitals.get(player, "ear_left") + Vitals.get(player, "ear_right"));
        ears *= 1 - 0.85f * Math.min(1, ringing * 1.6f / RINGS);
        return Vitals.out(player) ? ears * 0.15f : ears;
    }

    static void onMove(MovementInputUpdateEvent e) {
        var player = Minecraft.getInstance().player;
        if (e.getEntity() != player) return;
        var input = e.getInput();
        boolean tries = input.jumping || input.forwardImpulse != 0 || input.leftImpulse != 0;
        if (tries && !Vitals.out(player) && Vitals.get(player, Vitals.REST) > 0) PacketDistributor.sendToServer(new Vitals.LieDown(false));
        // Someone weak doesn't always go where they want to.
        if (tries && Vitals.get(player, "vital.weak") > 0.1f && !Vitals.down(player)) input.leftImpulse += Mth.clamp(Motion.stagger(player), -0.8f, 0.8f);
        var gait = Gait.of(player);
        if (gait.way().low() && player.onGround()) input.jumping = false;
        if (gait.way() == Gait.Way.STILL || Vitals.down(player) || ROOTED.contains(Reactions.playing(player))) {
            input.forwardImpulse = input.leftImpulse = 0;
            input.jumping = input.shiftKeyDown = false;
            player.setSprinting(false);
        } else if (Vitals.get(player, "vital.oxygen") > 0.25f || Vitals.get(player, "vital.blood") > 0.2f || Vitals.get(player, "vital.carbs") >= 1 || gait.way() != Gait.Way.WALK || Math.max(gait.right(), gait.left()) > 0.35f || Carry.by(player) != null) {
            // Just too slow for Minecraft to start a sprint.
            input.forwardImpulse = Math.min(input.forwardImpulse, 0.79f);
            player.setSprinting(false);
        }
    }

    static void onUse(InputEvent.InteractionKeyMappingTriggered e) {
        if (GhostView.floats()) {
            e.setSwingHand(false);
            e.setCanceled(true);
            return;
        }
        // Whoever has a body on the shoulder throws it.
        if (e.isAttack() && Carry.by(Minecraft.getInstance().player) != null) PacketDistributor.sendToServer(new Carry.Ask(true));
        // Without hands one can still kick.
        if (e.isAttack() && Gait.armless(Minecraft.getInstance().player) && !Vitals.down(Minecraft.getInstance().player)) return;
        if (e.isPickBlock() || !Vitals.useless(Minecraft.getInstance().player, e.getHand())) return;
        e.setSwingHand(false);
        e.setCanceled(true);
    }

    /** Your own hands: none where an arm is gone, only its stump. */
    static void onHand(RenderHandEvent e) {
        var player = Minecraft.getInstance().player;
        if (GhostView.floats()) {
            e.setCanceled(true);
            return;
        }
        boolean main = e.getHand() == InteractionHand.MAIN_HAND;
        var arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean right = arm == HumanoidArm.RIGHT;
        if (!Vitals.armLost(player, arm)) {
            Reactions.moveHand(player, e.getPoseStack(), right, e.getPartialTick());
            return;
        }
        e.setCanceled(true);
        var pose = e.getPoseStack();
        float f = right ? 1 : -1;
        pose.pushPose();
        Reactions.moveHand(player, pose, right, e.getPartialTick());
        // As Minecraft holds an empty hand, but pushed up so the short end shows.
        pose.translate(f * 0.5f, -0.35f, -0.72f);
        pose.mulPose(Axis.YP.rotationDegrees(f * 45));
        pose.translate(-f, 3.6f, 3.5f);
        pose.mulPose(Axis.ZP.rotationDegrees(f * 120));
        pose.mulPose(Axis.XP.rotationDegrees(200));
        pose.mulPose(Axis.YP.rotationDegrees(f * -135));
        pose.translate(f * 5.6f, 0, 0);
        var renderer = (PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        if (right) renderer.renderRightHand(pose, e.getMultiBufferSource(), e.getPackedLight(), player);
        else renderer.renderLeftHand(pose, e.getMultiBufferSource(), e.getPackedLight(), player);
        pose.popPose();
    }

    private Senses() {}
}
