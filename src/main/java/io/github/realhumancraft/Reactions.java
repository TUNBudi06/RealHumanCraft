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
import dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier;
import dev.kosmx.playerAnim.api.layered.modifier.SpeedModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector3f;

/** Plays the files in assets/realhumancraft/player_animations: on the model others see, and on your own hands and view. */
public final class Reactions {
    /** These finish before anything else may start. */
    private static final Set<String> LOCKED = Set.of("stagger", "hard_fall", "limb_lost", "wake", "wake_front", "get_up", "snap", "vomit");
    private static final String BURNING = "burning";
    /** What the body does for as long as it is in a state; reactions play on top. */
    private static final String CONDITION = "condition", REACTION = "reaction";
    /** A hit that comes during another one, on top of it. */
    private static final String SECOND = "second";
    private static final String[] LAYERS = {CONDITION, REACTION, SECOND};
    /** Nothing of these fits someone who is not on their own feet. */
    private static final Set<String> STANDING = Set.of("stagger", "hard_fall", "limb_lost");
    /** These bring the whole body down, so your eyes go exactly where the head goes. */
    private static final Set<String> LOW = Set.of("kneel", "faint", "wake", "wake_front", "get_up", "lie_floor", "treat_leg", "saw_kneel", "saw_self", "cpr", "company");
    /** Work for the whole body: what it did before stops for as long. */
    static final Set<String> WORK = Set.of("snap", "vomit");
    /** Both arms are part of these, so first person shows them as others see them. */
    private static final Set<String> BOTH_ARMS = Set.of(BURNING, "hold_wound", "hold_stuck", "sick_belly", "fever", "kneel", "faint", "wake", "wake_front", "get_up", "lie_floor",
            "snap", "treat_arm", "treat_body", "treat_leg", "treat_other", "saw_stand", "saw_kneel", "saw_self", "company", "swat", "scratch", "carry_drag", "carry_shoulder", "carry_catch", "carry_swim", "carry_toss", "crawl", "cpr", "wash", "sew");
    /** What goes on for a while and may grow and shrink, by this share. */
    private static final Set<String> DRIFTING = Set.of(BURNING, "breathless", "shiver_shock", "sick_belly", "poisoned", "dizzy", "shiver_tired");
    private static final float DRIFT = 0.25f;
    /** Height of the point a body turns around, and from there to the eyes. */
    private static final float PIVOT = 0.7f, TO_EYES = 0.92f;
    private static final DustParticleOptions VOMIT = new DustParticleOptions(new Vector3f(0.55f, 0.55f, 0.2f), 1);
    /** Your view follows the body only in part, against motion sickness; Minecraft itself lifts what you eat. */
    private static final float VIEW = 0.5f, JOLT = 0.3f, HANDS = 0.6f, EATING = 0.15f;

    /** Adds the animation to what the body already does, so you can still look around and walk. */
    private static final class Additive extends AbstractModifier {
        /** Grows and shrinks slowly, for something that goes on. */
        boolean drifts;
        /** Turns the movement to the blow that causes it. */
        Push push = Push.NONE;
        /** Leaves legs and height to what the body already does, on its knees. */
        boolean kneels;
        /** How much of its movement each arm can still make, right then left. */
        final float[] arms = {1, 1};
        final int seed;

        Additive(int seed) {
            this.seed = seed;
        }

        @Override
        public @NotNull Vec3f get3DTransform(@NotNull String part, @NotNull TransformType type, float partial, @NotNull Vec3f now) {
            if (type == TransformType.SCALE || type == TransformType.POSITION && !part.equals("body")) return now;
            boolean leg = part.endsWith("Leg");
            if (kneels && (leg || type == TransformType.POSITION)) return now;
            float much = drifts ? 1 + DRIFT * Mth.sin((float) (Motion.clock * 0.9 + seed)) * Mth.sin((float) (Motion.clock * 0.37)) : 1;
            if (part.endsWith("Arm")) much *= arms[part.startsWith("right") ? 0 : 1];
            var one = super.get3DTransform(part, type, partial, Vec3f.ZERO);
            float[] v = {one.getX(), one.getY(), one.getZ()};
            // The first number of a bend says around which line, not how far.
            if (type == TransformType.BEND) v[1] *= push.strength();
            else if (type == TransformType.POSITION) push.shift(v);
            else push.turn(part.equals("head") ? 0 : leg ? 3 : part.endsWith("Arm") ? 2 : 1, v);
            return now.add(new Vec3f(v[0], v[1], v[2]).scale(much));
        }
    }

    /** Files are made for the right hand; the mirror turns them for the left. */
    private static final class Layer extends ModifierLayer<IAnimation> {
        final Additive additive;
        final SpeedModifier speed;
        final MirrorModifier mirror;

        Layer(Additive additive, SpeedModifier speed, MirrorModifier mirror) {
            super(null, additive, speed, mirror);
            this.additive = additive;
            this.speed = speed;
            this.mirror = mirror;
        }
    }

    static void register() {
        for (String layer : LAYERS) {
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(Injuries.id(layer), layer.equals(CONDITION) ? 1490 : layer.equals(REACTION) ? 1500 : 1501,
                    player -> new Layer(new Additive(player.getId()), new SpeedModifier(), new MirrorModifier(false)));
        }
    }

    static void receive(Level level, Injuries.Reaction reaction) {
        if (level.getEntity(reaction.entity()) instanceof AbstractClientPlayer player) play(player, reaction.animation(), reaction.pace(), reaction.from(), reaction.strength());
    }

    static void play(AbstractClientPlayer player, String name, float pace) {
        play(player, name, pace, 0, 1);
    }

    static void play(AbstractClientPlayer player, String name, float pace, float from, float strength) {
        var layer = layer(player, REACTION);
        String now = playing(layer);
        if (LOCKED.contains(now) && !LOCKED.contains(name)) return;
        if (name.isEmpty()) {
            // Only what goes on until someone says so.
            if (!now.startsWith("wear_")) return;
            layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(5, Ease.INOUTSINE), null);
            return;
        }
        if (name.equals("cough_blood") || name.equals("vomit")) {
            Vec3 mouth = player.getEyePosition().subtract(0, 0.2, 0), way = player.getLookAngle();
            if (name.equals("cough_blood")) Blood.receive(new Splash(player.getId(), mouth.add(way.scale(0.3)).toVector3f(), way.scale(1.2).toVector3f(), 5, Splash.RED));
            else for (int i = 0; i < 14; i++) {
                double far = 0.3 + 0.05 * i;
                player.level().addParticle(VOMIT, mouth.x + way.x * far + player.getRandom().nextGaussian() * 0.06, mouth.y + way.y * far - 0.02 * i,
                        mouth.z + way.z * far + player.getRandom().nextGaussian() * 0.06, 0, 0, 0);
            }
        }
        boolean rises = name.equals("wake") || name.equals("get_up");
        if (name.equals("wake") && Ragdolls.turnTowards(player)) name = "wake_front";
        if (player == Minecraft.getInstance().player) Senses.felt(name);
        boolean hit = name.startsWith("hit_");
        if ((hit || STANDING.contains(name)) && offFeet(player)) return;
        // Reflexes differ in size as well, and the pace that came along makes it the same for all who watch; what has
        // to end at an exact place doesn't.
        Push push = LOW.contains(name) || WORK.contains(name) || name.startsWith("watch_") ? Push.NONE
                : Push.of(from, strength, Float.floatToIntBits(pace) ^ player.getId());
        // Only where the head doesn't have to look at the wound.
        if (!(name.equals("hit_head") || name.equals("hit_chest") || name.equals("hit_belly") || name.equals("stagger"))) push = new Push(push.back(), push.left(), push.strength(), 1);
        if (hit && now.startsWith("hit_")) {
            var second = layer(player, SECOND);
            var other = layer;
            if (!playing(second).startsWith("hit_") || done(second) > done(layer)) layer = second;
            else other = second;
            if (playing(other).startsWith("hit_")) push = push.after(other.additive.push.strength() * (1 - done(other)));
        }
        layer.additive.push = push;
        layer.additive.kneels = hit && posture(player).equals("kneel");
        // A light touch is over sooner.
        layer.speed.speed = hit ? pace * (1.2f - 0.2f * push.strength()) : pace;
        // Someone who already lies there gets up from there, without standing first.
        start(layer, name, rises ? 0 : 3);
    }

    /** Lying, sitting, carried, or bent over someone: nothing that only someone standing does. */
    private static boolean offFeet(AbstractClientPlayer player) {
        String posture = posture(player);
        return player.getPose() != Pose.STANDING && player.getPose() != Pose.CROUCHING || player.isPassenger() || Carry.of(player) != null
                || posture.startsWith("lie_") || posture.equals("faint") || Vitals.get(player, Vitals.REST) > 0 || !Works.posture(player).isEmpty();
    }

    /** How far what one layer plays has come, 0 to 1. */
    private static float done(Layer layer) {
        return layer.getAnimation() instanceof KeyframeAnimationPlayer p && p.isActive() ? (float) p.getTick() / p.getStopTick() : 1;
    }

    /** Keeps everyone in the pose their condition asks for. */
    static void tick(Minecraft mc) {
        for (AbstractClientPlayer player : mc.level.players()) {
            // Minecraft never expects someone back.
            if (player.isAlive()) player.deathTime = 0;
            for (String name : LAYERS) {
                var arms = layer(player, name).additive.arms;
                for (var side : HumanoidArm.values()) arms[side == HumanoidArm.RIGHT ? 0 : 1] = useless(player, side) ? 0.15f : 1;
            }
            var layer = layer(player, CONDITION);
            String now = playing(layer), next = condition(player);
            if (next.equals(now)) continue;
            layer.mirror.setEnabled(mirrored(player, next));
            layer.additive.drifts = DRIFTING.contains(next);
            // Getting up is an animation of its own.
            boolean rises = LOW.contains(now) && !now.equals("kneel") && !now.equals("treat_leg") && !now.startsWith("saw_") && !now.equals("cpr") && !now.equals("company");
            if (!next.isEmpty()) start(layer, next, 5);
            else layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(rises ? 1 : 5, Ease.INOUTSINE), null);
        }
    }

    /** The most pressing thing a body shows, or "". */
    static String condition(AbstractClientPlayer player) {
        if (player.getVehicle() instanceof Wheelchair) return "";
        // A ragdoll already shows how someone lies there, and Rust how they sink to their knees.
        if (Vitals.falling(player) || !player.isAlive() || player.isSpectator() || Ragdolls.of(player) != null && Vitals.out(player)) return "";
        if (Vitals.out(player)) return "faint";
        if (Vitals.get(player, Vitals.REST) > 0) return "lie_floor";
        if (player.isSleeping()) return Vitals.injured(player) ? "lie_bed" : "";
        if (WORK.contains(playing(layer(player, REACTION)))) return "";
        String work = Works.posture(player);
        if (!work.isEmpty()) return work;
        if (Vitals.get(player, Company.KEEPING) > 0) return "company";
        if (Carry.by(player) instanceof Carry.Hold h) return h.mode() == Carry.Mode.DRAG && player.isInWater() ? "carry_swim" : "carry_" + h.mode().name().toLowerCase(Locale.ROOT);
        if (Vitals.crawls(player) && !player.isInWater() && !Gait.armless(player) && !player.isUsingItem()) return "crawl";
        boolean busy = player.swinging || player.isUsingItem();
        if (player.isUsingItem() && !Vitals.armHurt(player)) {
            if (player.getUseItem().is(Things.ANTIDOTE)) return "drink_antidote";
            if (player.getUseItem().is(Things.CHARCOAL)) return "eat_charcoal";
        }
        if (player.isUsingItem() && RealHumanCraft.isMeal(player.getUseItem()) && Vitals.injured(player)) {
            return (player.getUseItem().getUseAnimation() == UseAnim.DRINK ? "drink" : "eat") + (Vitals.armHurt(player) ? "_one_hand" : "_hurt");
        }
        // Someone on fire pats at the flames, unless the hands are busy.
        if (player.isOnFire() && !busy) return BURNING;
        float blood = Vitals.get(player, "vital.blood");
        if (blood > 0.3f && !busy && Vitals.still(player) && !Vitals.crawls(player)) return "kneel";
        if (Vitals.get(player, "vital.oxygen") > 0.25f) return "breathless";
        if (Vitals.handsFree(player) && Stuck.of(player).stream().anyMatch(s -> s.whole() && !s.sting())) return "hold_stuck";
        if (Vitals.pressing(player)) return "hold_wound";
        if (blood > 0.22f) return "shiver_shock";
        if (Vitals.get(player, "vital.food") > 0.3f && !busy) return "sick_belly";
        if (Vitals.sick(player) > 0.3f) return "poisoned";
        if (Vitals.get(player, "vital.fever") > 0.4f) return "fever";
        if (blood > 0.12f) return "dizzy";
        if (Vitals.get(player, "vital.sleep") > 0.7f) return "shiver_tired";
        return Vitals.armLost(player, HumanoidArm.LEFT) || Vitals.armLost(player, HumanoidArm.RIGHT) ? "arm_lost" : "";
    }

    /** A lost or limp arm neither grasps nor protects. */
    private static boolean useless(AbstractClientPlayer player, HumanoidArm side) {
        return Vitals.armLost(player, side) || Motion.limp(player, side == HumanoidArm.RIGHT ? "right" : "left") > 0.5f;
    }

    static boolean mirrored(AbstractClientPlayer player, String name) {
        if (name.startsWith("treat_") || name.startsWith("saw_")) return Works.mirrored(player);
        if (name.equals("arm_lost")) return !Vitals.armLost(player, HumanoidArm.RIGHT);
        // The other hand has to reach an arrow in the right arm.
        if (name.equals("hold_stuck")) return !Vitals.armLost(player, HumanoidArm.LEFT)
                && (Vitals.armLost(player, HumanoidArm.RIGHT) || Stuck.of(player).getLast().region().startsWith("right_"));
        if (!name.startsWith("eat") && !name.startsWith("drink")) return false;
        return (player.getUsedItemHand() == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.LEFT);
    }

    private static void start(ModifierLayer<IAnimation> layer, String name, int fade) {
        // A body from a data pack may have parts without a reaction of their own.
        if (!(PlayerAnimationRegistry.getAnimation(Injuries.id(name)) instanceof KeyframeAnimation data)) return;
        var player = new KeyframeAnimationPlayer(data);
        if (BOTH_ARMS.contains(name) || name.startsWith("watch_") || name.startsWith("wear_")) {
            player.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL).setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, true));
        }
        if (fade == 0) layer.setAnimation(player);
        else layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fade, Ease.OUTQUAD), player, true);
    }

    /** How far a reaction has come, 0 to 1, or -1 when something else goes on. */
    static float progress(AbstractClientPlayer player, String name, float partial) {
        return layer(player, REACTION).getAnimation() instanceof KeyframeAnimationPlayer p && p.isActive() && p.getData().getName().startsWith(name)
                ? Mth.clamp((p.getTick() + partial) / p.getStopTick(), 0, 1) : -1;
    }

    /** How far the keyframes bend a knee (above 0) or elbow (below 0), in radians. */
    static float bend(AbstractClientPlayer player, String limb, float partial) {
        return offset(player, limb, TransformType.BEND, partial).getY();
    }

    /** Name of the running animation, or "". */
    static String playing(AbstractClientPlayer player) {
        String reaction = playing(layer(player, REACTION));
        if (reaction.isEmpty()) reaction = playing(layer(player, SECOND));
        return reaction.isEmpty() ? playing(layer(player, CONDITION)) : reaction;
    }

    /** The whole body goes down, legs included. */
    static boolean low(AbstractClientPlayer player) {
        return LOW.contains(playing(layer(player, REACTION))) || LOW.contains(playing(layer(player, CONDITION)));
    }

    /** What the body is doing under any reaction. */
    static String posture(AbstractClientPlayer player) {
        return playing(layer(player, CONDITION));
    }

    private static String playing(ModifierLayer<IAnimation> layer) {
        return layer.getAnimation() instanceof KeyframeAnimationPlayer p && p.isActive() ? p.getData().getName() : "";
    }

    private static Layer layer(AbstractClientPlayer player, String name) {
        return (Layer) PlayerAnimationAccess.getPlayerAssociatedData(player).get(Injuries.id(name));
    }

    /** How far the animations move one part right now, in radians or blocks. */
    static Vec3f offset(AbstractClientPlayer player, String part, TransformType type, float partial) {
        var sum = Vec3f.ZERO;
        for (String name : LAYERS) {
            var layer = layer(player, name);
            if (!layer.isActive()) continue;
            layer.setupAnim(partial);
            var one = layer.get3DTransform(part, type, partial, Vec3f.ZERO);
            // The mirror also turns bends around, but a knee bends the same way on both sides.
            sum = sum.add(type == TransformType.BEND && layer.mirror.isEnabled() ? new Vec3f(one.getX(), -one.getY(), one.getZ()) : one);
        }
        return sum;
    }

    /** First person: turns {@code angles} (yaw, pitch, roll in degrees) with your body and returns where your eyes are. */
    public static Vec3 view(Entity entity, float partial, Vec3 camera, Vector3f angles) {
        if (!(entity instanceof AbstractClientPlayer player) || !player.isAlive() && !Vitals.falling(player)) return camera;
        Vec3f head = offset(player, "head", TransformType.ROTATION, partial), body = offset(player, "body", TransformType.ROTATION, partial);
        float drop = offset(player, "body", TransformType.POSITION, partial).getY();
        // Forward is negative here.
        double lean = -body.getX();
        // Minecraft puts your eyes in the bed itself.
        if (player.isSleeping()) return lean == 0 ? camera : camera.add(0, TO_EYES * Math.sin(lean), 0);
        boolean low = low(player);
        float[] own = Motion.head(player, partial);
        head = head.add(new Vec3f(0, 0, own[0]));
        drop += own[1];
        float[] sway = Motion.sway(player, partial);
        drop += low ? 0 : sway[2] * 2;
        // Minecraft's own setting for people who don't want a shaking view.
        // A blow only jolts the view a little.
        String reacts = playing(layer(player, REACTION));
        float strength = low ? 1 : (reacts.startsWith("hit_") || reacts.equals("stagger") ? JOLT : VIEW) * Minecraft.getInstance().options.damageTiltStrength().get().floatValue();
        float turn = (float) Math.toDegrees(strength);
        // A model's head turns the other way around z than a view rolls.
        angles.add((head.getY() - body.getY()) * turn, (head.getX() - body.getX()) * turn, (body.getZ() - head.getZ()) * turn);
        if (!low) angles.add(0, sway[1] * turn, -sway[0] * turn);
        Senses.view(player, angles, partial);
        if (!low) {
            Vec3 eyes = drop == 0 && angles.equals(0, 0, 0) ? camera : camera.add(0, drop * strength, 0);
            return Works.look(player, eyes, angles, partial);
        }

        Vec3 feet = player.getPosition(partial);
        Vec3 eyes = feet.add(0, PIVOT + drop + TO_EYES * Math.cos(lean), 0)
                .add(Vec3.directionFromRotation(0, Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot)).scale(TO_EYES * Math.sin(lean)));
        // Never through a wall behind you.
        Vec3 middle = feet.add(0, 0.4, 0);
        var wall = player.level().clip(new ClipContext(middle, eyes, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        eyes = wall.getType() == HitResult.Type.MISS ? eyes : wall.getLocation().lerp(middle, 0.15);
        return Works.look(player, eyes, angles, partial);
    }

    /** First person: the hand follows the same arm movement that others see. */
    static void moveHand(AbstractClientPlayer player, PoseStack pose, boolean right, float partial) {
        Vec3f arm = offset(player, right ? "rightArm" : "leftArm", TransformType.ROTATION, partial);
        float[] own = Motion.arm(player, right, partial);
        arm = arm.add(new Vec3f(own[0], 0, own[1]));
        if (arm.getX() == 0 && arm.getY() == 0 && arm.getZ() == 0) return;
        float x = right ? 0.4f : -0.4f;
        boolean eats = player.isUsingItem() && right == ((player.getUsedItemHand() == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT));
        float strength = eats ? EATING : HANDS;
        pose.translate(x, -0.4f, 0.1f);
        // Models are drawn upside down, so two of the axes run the other way here.
        pose.mulPose(Axis.ZP.rotation(arm.getZ() * strength));
        pose.mulPose(Axis.YP.rotation(-arm.getY() * strength));
        pose.mulPose(Axis.XP.rotation(-arm.getX() * strength));
        pose.translate(-x, 0.4f, -0.1f);
    }

    private Reactions() {}
}
