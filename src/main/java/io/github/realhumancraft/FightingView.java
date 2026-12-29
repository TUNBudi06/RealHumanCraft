package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;

/** The client of {@link Fighting}: asks for blows, draws them and the fighting stance from the same numbers. */
public final class FightingView {
    /** Only for those who choose to raise their guard by hand. */
    static final KeyMapping STANCE = new Keys.Shared("stance", -1);
    /** Held: the weapon across the body. With a direction of walking: out of the way. */
    static final KeyMapping GUARD = new Keys.Shared("guard", org.lwjgl.glfw.GLFW.GLFW_KEY_R);
    /** Ticks the stance stays after a blow, and takes to come up or go down. */
    private static final int STAYS = 160, RISES = 6;
    /** Blocks from which an enemy puts someone on guard. */
    private static final int NEAR = 8;
    /** Mouse turn over a few ticks, in degrees, that picks a direction. */
    private static final float TURNED = 5;

    private static final class View {
        Fighting.Blow blow;
        /** How far the guard is up, and was a tick before. */
        float up, was;
        long struck = -STAYS;
        boolean threatened;
        net.minecraft.world.item.Item held;
        /** What was drawn last, and how much of it shows. */
        float[] out;
        float weight;
        /** Ticks the picture still stands after a hit, and whether it did this tick. */
        float frozen;
        boolean stopped;
    }

    private static final Map<LivingEntity, View> VIEWS = new HashMap<>();
    private static final float[][] LOOKS = new float[5][2];
    private static boolean pressed, raised, bashed, guarding;
    private static int ticks;

    static void clear() {
        VIEWS.clear();
        pressed = raised = guarding = false;
    }

    static void receive(Level level, Fighting.Strikes told) {
        if (!(level.getEntity(told.entity()) instanceof LivingEntity body)) return;
        var view = VIEWS.computeIfAbsent(body, b -> new View());
        var numbers = new float[Fighting.IN];
        for (int i = 0; i < numbers.length; i++) numbers[i] = told.numbers().get(i);
        if (numbers[Fighting.MOVE] < 0) {
            view.blow = null;
            return;
        }
        var old = view.blow;
        // The same blow again only says what changed; the clock here goes on as it was.
        if (old != null && old.numbers[Fighting.SEED] == numbers[Fighting.SEED]) {
            old.released = told.released();
            old.numbers[Fighting.STOP] = numbers[Fighting.STOP];
            return;
        }
        view.blow = new Fighting.Blow(numbers, told.released(), told.step());
        view.struck = ticks;
    }

    /** Something met something: both stand for a moment, it is heard, and your own view is knocked. */
    static void felt(Level level, Fighting.Felt told) {
        var mc = Minecraft.getInstance();
        LivingEntity attacker = level.getEntity(told.attacker()) instanceof LivingEntity a ? a : null, victim = level.getEntity(told.victim()) instanceof LivingEntity v ? v : null;
        if (attacker == null || victim == null) return;
        if (ClientConfig.HIT_STOP.get()) {
            // 50 to 90 ms. Only the picture stands; the server goes on.
            for (var body : new LivingEntity[] {attacker, victim}) {
                var view = VIEWS.get(body);
                if (view != null) view.frozen = Mth.clamp(told.strength(), 1, 1.8f);
            }
        }
        float volume = ClientConfig.HIT_SOUNDS.get() / 100f;
        if (volume > 0) {
            var sound = switch (told.material()) {
                case Fighting.Felt.BONE -> SoundEvents.SKELETON_HURT;
                case Fighting.Felt.WOOD -> SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR;
                case Fighting.Felt.METAL -> SoundEvents.ANVIL_LAND;
                case Fighting.Felt.ARMOR -> SoundEvents.ARMOR_EQUIP_IRON.value();
                default -> SoundEvents.PLAYER_ATTACK_STRONG;
            };
            boolean rings = told.material() == Fighting.Felt.METAL;
            level.playLocalSound(victim.getX(), victim.getY(0.6), victim.getZ(), sound, victim.getSoundSource(), volume * (rings ? 0.35f : 0.6f), rings ? 1.7f : 0.9f, false);
        }
        if (mc.player == attacker || mc.player == victim) {
            // Which way across your own view the blow went.
            float side = Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(-(victim.getX() - attacker.getX()), victim.getZ() - attacker.getZ())) - mc.player.getYRot());
            Senses.jolt(side, mc.player == victim);
        }
    }

    // --- Input ---------------------------------------------------------------

    /** Whether the attack key strikes here, instead of doing what Minecraft would. */
    private static boolean strikes(Minecraft mc) {
        var player = mc.player;
        if (player == null || !Fighting.enabled() || player.isSpectator() || Vitals.down(player) || Vitals.out(player) || Carry.by(player) != null || Works.busy(player) || Hints.gripped) return false;
        var hit = mc.hitResult;
        if (hit instanceof EntityHitResult e) return e.getEntity() instanceof LivingEntity body && Anatomy.of(body) != null || e.getEntity() instanceof Mob;
        // A block in reach is mined, unless the guard is up against someone.
        if (hit instanceof BlockHitResult && hit.getType() == HitResult.Type.BLOCK) {
            var view = VIEWS.get(player);
            var arm = Fighting.Arm.of(player.getMainHandItem());
            return view != null && view.threatened && view.up > 0.5f && arm != Fighting.Arm.HANDS && arm != Fighting.Arm.IMPROVISED;
        }
        return true;
    }

    static void click(InputEvent.InteractionKeyMappingTriggered e) {
        var mc = Minecraft.getInstance();
        if (!e.isAttack()) return;
        // Held on a block, Minecraft asks again every tick; only the first time is a new blow.
        if (!pressed) {
            if (!strikes(mc)) return;
            pressed = true;
            send(direction());
        }
        e.setCanceled(true);
        e.setSwingHand(false);
    }

    /** Right after the input of a tick has been read. */
    private static void keys(Minecraft mc) {
        var player = mc.player;
        boolean down = mc.options.keyAttack.isDown() && mc.screen == null;
        System.arraycopy(LOOKS, 1, LOOKS, 0, LOOKS.length - 1);
        LOOKS[LOOKS.length - 1] = new float[] {player.getYRot(), player.getXRot()};
        // While a shield is up Minecraft swallows the key.
        if (player.isBlocking() && down && !bashed && Fighting.enabled()) send(Fighting.BASH);
        bashed = down;
        if (pressed && !down) {
            pressed = false;
            send(Fighting.LET_GO);
        }
        while (STANCE.consumeClick()) raised = !raised;
        boolean guard = GUARD.isDown() && mc.screen == null && Fighting.enabled();
        if (guard != guarding) {
            var walks = mc.options;
            int dodge = walks.keyDown.isDown() ? 0 : walks.keyLeft.isDown() ? 1 : walks.keyRight.isDown() ? 2 : -1;
            send(!guard ? Fighting.GUARD_DOWN : dodge < 0 ? Fighting.GUARD_UP : Fighting.DODGE + dodge);
            guarding = guard;
        }
    }

    private static void send(int direction) {
        PacketDistributor.sendToServer(new Fighting.Press(direction));
    }

    /** From how the mouse moved just before. */
    static int direction() {
        if (LOOKS[0] == null) return Fighting.ANY;
        float yaw = Mth.wrapDegrees(LOOKS[LOOKS.length - 1][0] - LOOKS[0][0]), pitch = LOOKS[LOOKS.length - 1][1] - LOOKS[0][1];
        if (Math.max(Math.abs(yaw), Math.abs(pitch)) < TURNED) return Fighting.ANY;
        // Moved to the left, the blade goes left: it comes from the right.
        if (Math.abs(yaw) > Math.abs(pitch)) return yaw < 0 ? Fighting.RIGHT : Fighting.LEFT;
        return pitch > 0 ? Fighting.OVER : Fighting.THRUST;
    }

    // --- Time ----------------------------------------------------------------

    static void tick(Minecraft mc) {
        ticks++;
        if (mc.player == null) return;
        keys(mc);
        if (!Fighting.enabled()) {
            VIEWS.clear();
            return;
        }
        for (var e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity body) || body.distanceToSqr(mc.player) > 40 * 40) continue;
            if (body instanceof net.minecraft.world.entity.player.Player || body instanceof Mob) watch(mc, body);
        }
        VIEWS.keySet().removeIf(b -> b.isRemoved() || !b.isAlive());
    }

    private static void watch(Minecraft mc, LivingEntity body) {
        var stack = body.getMainHandItem();
        var view = VIEWS.computeIfAbsent(body, b -> {
            var v = new View();
            v.held = b.getMainHandItem().getItem();
            return v;
        });
        var arm = Fighting.Arm.of(stack);
        if (view.held != stack.getItem()) {
            view.held = stack.getItem();
            // A blade that stayed behind, or one just hauled out: the arm goes on as it was.
            boolean goesOn = stack.isEmpty() || view.blow != null && view.blow.numbers[Fighting.MOVE] == Fighting.HEAVE;
            if (!goesOn) {
                view.blow = null;
                view.up = view.was = 0;
            }
            if (!goesOn && arm.draw > 0 && arm != Fighting.Arm.BOW && arm != Fighting.Arm.IMPROVISED) {
                var numbers = numbers(body, arm, Fighting.DRAW);
                numbers[Fighting.SPEED] = 20f / Math.max(arm.draw, 8);
                view.blow = new Fighting.Blow(numbers, true, 0);
            }
        }
        var blow = view.blow;
        if (blow != null) {
            if (body == mc.player) {
                var step = blow.stepNow(body);
                if (step.lengthSqr() > 0) body.move(MoverType.SELF, step);
            }
            float stop = Math.min(1, view.frozen);
            view.frozen -= stop;
            view.stopped = stop > 0;
            blow.numbers[Fighting.TIME] = Mth.lerp(stop, blow.next(), blow.time());
            if (blow.time() >= blow.end()) view.blow = null;
            else if (blow.numbers[Fighting.MOVE] != Fighting.DRAW) {
                // The body faces where the blow goes.
                body.yBodyRot = body.yHeadRot;
                if (body == mc.player) body.yBodyRot = body.yHeadRot = body.getYRot();
            }
        }
        if ((ticks + body.getId()) % 10 == 0) view.threatened = threatened(mc, body);
        view.was = view.up;
        view.up = Mth.clamp(view.up + (guards(mc, body, view, arm) ? 1f : -1f) / RISES, 0, 1);
    }

    private static boolean threatened(Minecraft mc, LivingEntity body) {
        var around = body.getBoundingBox().inflate(NEAR, 3, NEAR);
        // Whoever is one of the enemies is on guard against the players instead.
        if (body instanceof Enemy) return body instanceof Mob mob && mob.isAggressive();
        return !mc.level.getEntitiesOfClass(Mob.class, around, m -> m.isAlive() && (m instanceof Enemy && !(m instanceof net.minecraft.world.entity.monster.EnderMan) || m.isAggressive())).isEmpty();
    }

    private static boolean guards(Minecraft mc, LivingEntity body, View view, Fighting.Arm arm) {
        // Zombies have no stance of their own.
        if (body instanceof Zombie || arm == Fighting.Arm.BOW || body.isUsingItem() || body.isSprinting() || body.isSleeping() || body.isPassenger()
                || body.isVisuallySwimming() || body.getPose() == Pose.FALL_FLYING || Vitals.down(body)) return false;
        var mode = body == mc.player ? ClientConfig.STANCE.get() : ClientConfig.Guard.AUTOMATIC;
        if (ClientConfig.STANCE.get() == ClientConfig.Guard.OFF || ClientConfig.NO_STANCE.get().contains(BuiltInRegistries.ITEM.getKey(body.getMainHandItem().getItem()).toString())) return false;
        if (mode == ClientConfig.Guard.MANUAL) return raised;
        boolean fought = ticks - view.struck < STAYS;
        // Bare hands, tools and things only go up once used.
        return arm == Fighting.Arm.HANDS || arm == Fighting.Arm.IMPROVISED ? fought : fought || view.threatened;
    }

    private static float[] numbers(LivingEntity body, Fighting.Arm arm, int move) {
        var n = new float[Fighting.IN];
        n[Fighting.CLASS] = arm.ordinal();
        n[Fighting.MOVE] = move;
        n[Fighting.SPEED] = 1.6f;
        n[Fighting.CLUMSY] = Fighting.clumsy(body);
        n[Fighting.DIST] = 36;
        n[Fighting.SIDE] = body.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        n[Fighting.STOP] = n[Fighting.BEFORE] = -1;
        return n;
    }

    // --- Drawing -------------------------------------------------------------

    /** Whether the arms are this class's to move, so nothing else puts a thing in them. */
    static boolean holds(LivingEntity body) {
        var view = VIEWS.get(body);
        return view != null && Fighting.enabled() && (view.blow != null || view.up > 0 || view.was > 0);
    }

    /** Whether a leg is what strikes: then the view is to see the legs, not the arms. */
    static boolean kicks(LivingEntity body) {
        var view = VIEWS.get(body);
        return view != null && view.blow != null && view.blow.numbers[Fighting.CLASS] == Fighting.Arm.HANDS.ordinal() && view.blow.numbers[Fighting.MOVE] == Fighting.JUMP;
    }

    /** How much of the fighting pose shows on a body, 0 to 1. */
    static float weight(LivingEntity body) {
        var view = VIEWS.get(body);
        return view != null && holds(body) ? view.weight : 0;
    }

    /** The turn of the wrist that points what {@code arm} holds where the blade is, or null. */
    public static Quaternionf wrist(LivingEntity body, HumanoidArm arm) {
        var view = VIEWS.get(body);
        if (view == null || view.out == null || view.weight <= 0 || !holds(body)) return null;
        boolean right = view.blow != null ? view.blow.numbers[Fighting.SIDE] > 0 : body.getMainArm() == HumanoidArm.RIGHT;
        if (right != (arm == HumanoidArm.RIGHT)) return null;
        var o = view.out;
        return new Quaternionf().slerp(new Quaternionf(o[Fighting.WRIST], o[Fighting.WRIST + 1], o[Fighting.WRIST + 2], o[Fighting.WRIST + 3]), view.weight);
    }

    /** After every other pose: the last word on a fighting body. */
    public static void apply(LivingEntity body, EntityModel<?> model, PoseStack pose, float partial) {
        var view = VIEWS.get(body);
        if (view == null || !holds(body) || PartPoser.drawingRagdoll()) return;
        var blow = view.blow;
        float[] numbers;
        float weight;
        if (blow != null) {
            numbers = blow.numbers.clone();
            float w = blow.lengths()[0];
            if (view.stopped) partial = 0;
            // A held button waits wound up.
            numbers[Fighting.TIME] = !blow.released ? Math.min(w, blow.time() + partial) : blow.time() + partial;
            // In and out of it softly, from and back to whatever the body was doing.
            float left = blow.end() - numbers[Fighting.TIME];
            weight = Math.max(Mth.lerp(partial, view.was, view.up), Mth.clamp(Math.min(numbers[Fighting.TIME] / 3, left / 4), 0, 1));
        } else {
            numbers = numbers(body, Fighting.Arm.of(body.getMainHandItem()), -1);
            numbers[Fighting.TIME] = (body.tickCount % 100000) + partial;
            weight = Mth.lerp(partial, view.was, view.up);
        }
        var out = Fighting.solve(numbers);
        if (out == null || weight <= 0) return;
        view.out = out;
        view.weight = weight = weight * weight * (3 - 2 * weight);
        float walks = Math.min(1, body.walkAnimation.speed(partial) * 2);
        float legs = weight * (1 - walks * (blow == null ? 1 : 0.5f));
        boolean crouched = body.isCrouching() && body instanceof net.minecraft.world.entity.player.Player;
        if (model instanceof HumanoidModel<?> m) {
            put(out, weight, legs, crouched, m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg);
            m.hat.copyFrom(m.head);
            if (m instanceof PlayerModel<?> p) {
                p.jacket.copyFrom(p.body);
                p.rightSleeve.copyFrom(p.rightArm);
                p.leftSleeve.copyFrom(p.leftArm);
                p.rightPants.copyFrom(p.rightLeg);
                p.leftPants.copyFrom(p.leftLeg);
            }
        } else if (model instanceof IllagerModel<?> illager) {
            var root = illager.root();
            // Crossed arms give way to the two that hold.
            root.getChild("arms").visible = false;
            var right = root.getChild("right_arm");
            var left = root.getChild("left_arm");
            right.visible = left.visible = true;
            put(out, weight, legs, false, root.getChild("head"), root.getChild("body"), right, left, root.getChild("right_leg"), root.getChild("left_leg"));
        }
    }

    private static void put(float[] o, float w, float legs, boolean crouched, ModelPart head, ModelPart body, ModelPart right, ModelPart left, ModelPart rightLeg, ModelPart leftLeg) {
        // Minecraft lowers whoever crouches.
        float low = crouched ? 3 : 0;
        head.x = Mth.lerp(w, head.x, o[Fighting.HEAD]);
        head.y = Mth.lerp(w, head.y, o[Fighting.HEAD + 1] + low);
        head.z = Mth.lerp(w, head.z, o[Fighting.HEAD + 2]);
        head.yRot *= 1 - w;
        body.x = Mth.lerp(w, body.x, o[Fighting.BODY]);
        body.y = Mth.lerp(w, body.y, o[Fighting.BODY + 1] + low);
        body.z = Mth.lerp(w, body.z, o[Fighting.BODY + 2]);
        turn(body, o, Fighting.BODY + 3, w);
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? right : left;
            int at = Fighting.ARMS + i * 7;
            arm.x = Mth.lerp(w, arm.x, o[at]);
            arm.y = Mth.lerp(w, arm.y, o[at + 1] + low);
            arm.z = Mth.lerp(w, arm.z, o[at + 2]);
            turn(arm, o, at + 3, w);
            PartPoser.bend(arm, Mth.lerp(w, PartPoser.bendOf(arm), -o[at + 6]));
            var leg = i == 0 ? rightLeg : leftLeg;
            at = Fighting.LEGS + i * 7;
            if (!crouched) {
                leg.x = Mth.lerp(legs, leg.x, o[at]);
                leg.y = Mth.lerp(legs, leg.y, o[at + 1]);
                leg.z = Mth.lerp(legs, leg.z, o[at + 2]);
                turn(leg, o, at + 3, legs);
                PartPoser.bend(leg, Mth.lerp(legs, PartPoser.bendOf(leg), o[at + 6]));
            }
        }
    }

    private static void turn(ModelPart part, float[] o, int at, float w) {
        part.xRot = Mth.rotLerp(w, part.xRot * Mth.RAD_TO_DEG, o[at] * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        part.yRot = Mth.rotLerp(w, part.yRot * Mth.RAD_TO_DEG, o[at + 1] * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        part.zRot = Mth.rotLerp(w, part.zRot * Mth.RAD_TO_DEG, o[at + 2] * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
    }

    /** For the self-test and photos: what is drawn for someone right now. */
    static Fighting.Blow blow(LivingEntity body) {
        var view = VIEWS.get(body);
        return view == null ? null : view.blow;
    }

    private FightingView() {}
}
