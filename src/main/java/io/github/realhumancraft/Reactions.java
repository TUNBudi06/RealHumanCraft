package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/** Plays the files in assets/realhumancraft/player_animations: on the model others see, and on your own hands and view. */
public final class Reactions {
    /** These finish before anything else may start. */
    private static final Set<String> LOCKED = Set.of("stagger", "hard_fall");
    private static final String BURNING = "burning";
    /** Your view follows the body only in part, against motion sickness. */
    private static final float VIEW = 0.5f, HANDS = 0.6f;

    /** Adds the animation to what the body already does, so you can still look around and walk. */
    private static final class Additive extends AbstractModifier {
        @Override
        public @NotNull Vec3f get3DTransform(@NotNull String part, @NotNull TransformType type, float partial, @NotNull Vec3f now) {
            if (type == TransformType.SCALE || type == TransformType.POSITION && !part.equals("body")) return now;
            return now.add(super.get3DTransform(part, type, partial, Vec3f.ZERO));
        }
    }

    static void register() {
        for (String layer : new String[] {"burning", "reaction"}) {
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(Injuries.id(layer), layer.equals("reaction") ? 1500 : 1490,
                    player -> new ModifierLayer<IAnimation>(null, new Additive()));
        }
    }

    static void receive(Level level, Injuries.Reaction reaction) {
        if (level.getEntity(reaction.entity()) instanceof AbstractClientPlayer player) play(player, reaction.animation());
    }

    static void play(AbstractClientPlayer player, String name) {
        var layer = layer(player, "reaction");
        String now = playing(layer);
        if (LOCKED.contains(now) && !LOCKED.contains(name)) return;
        start(layer, name);
    }

    /** Someone who is on fire pats at the flames, unless the hands are busy. */
    static void tick(Minecraft mc) {
        for (AbstractClientPlayer player : mc.level.players()) {
            var layer = layer(player, BURNING);
            boolean pats = player.isOnFire() && player.isAlive() && !player.swinging && !player.isUsingItem();
            if (pats == playing(layer).equals(BURNING)) continue;
            if (pats) start(layer, BURNING);
            else layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(4, Ease.INOUTSINE), null);
        }
    }

    private static void start(ModifierLayer<IAnimation> layer, String name) {
        // A body from a data pack may have parts without a reaction of their own.
        if (!(PlayerAnimationRegistry.getAnimation(Injuries.id(name)) instanceof KeyframeAnimation data)) return;
        var player = new KeyframeAnimationPlayer(data);
        if (name.equals(BURNING)) {
            player.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL).setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, true));
        }
        layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(2, Ease.OUTQUAD), player, true);
    }

    /** Name of the running animation, or "". */
    static String playing(AbstractClientPlayer player) {
        String reaction = playing(layer(player, "reaction"));
        return reaction.isEmpty() ? playing(layer(player, BURNING)) : reaction;
    }

    private static String playing(ModifierLayer<IAnimation> layer) {
        return layer.getAnimation() instanceof KeyframeAnimationPlayer p && p.isActive() ? p.getData().getName() : "";
    }

    @SuppressWarnings("unchecked")
    private static ModifierLayer<IAnimation> layer(AbstractClientPlayer player, String name) {
        return (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(player).get(Injuries.id(name));
    }

    /** How far the animations move one part right now, in radians or blocks. */
    static Vec3f offset(AbstractClientPlayer player, String part, TransformType type, float partial) {
        var sum = Vec3f.ZERO;
        for (String name : new String[] {BURNING, "reaction"}) {
            var layer = layer(player, name);
            if (!layer.isActive()) continue;
            layer.setupAnim(partial);
            sum = sum.add(layer.get3DTransform(part, type, partial, Vec3f.ZERO));
        }
        return sum;
    }

    /** First person: turn (yaw, pitch, roll in degrees) and drop of your view, or null to leave it alone. */
    public static float[] view(Entity entity, float partial) {
        if (!(entity instanceof AbstractClientPlayer player) || !player.isAlive()) return null;
        // Minecraft's own setting for people who don't want a shaking view.
        float strength = VIEW * Minecraft.getInstance().options.damageTiltStrength().get().floatValue();
        Vec3f head = offset(player, "head", TransformType.ROTATION, partial), body = offset(player, "body", TransformType.ROTATION, partial);
        float turn = (float) Math.toDegrees(strength);
        return new float[] {(head.getY() - body.getY()) * turn, (head.getX() - body.getX()) * turn, (head.getZ() - body.getZ()) * turn,
                offset(player, "body", TransformType.POSITION, partial).getY() * strength};
    }

    /** First person: the hand follows the same arm movement that others see. */
    static void moveHand(AbstractClientPlayer player, PoseStack pose, boolean right, float partial) {
        Vec3f arm = offset(player, right ? "rightArm" : "leftArm", TransformType.ROTATION, partial);
        if (arm.getX() == 0 && arm.getY() == 0 && arm.getZ() == 0) return;
        float x = right ? 0.4f : -0.4f;
        pose.translate(x, -0.4f, 0.1f);
        // Models are drawn upside down, so two of the axes run the other way here.
        pose.mulPose(Axis.ZP.rotation(arm.getZ() * HANDS));
        pose.mulPose(Axis.YP.rotation(-arm.getY() * HANDS));
        pose.mulPose(Axis.XP.rotation(-arm.getX() * HANDS));
        pose.translate(-x, 0.4f, -0.1f);
    }

    private Reactions() {}
}
