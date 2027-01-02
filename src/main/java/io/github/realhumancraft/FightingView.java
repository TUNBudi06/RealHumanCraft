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
    static final KeyMapping STANCE = new Keys.Shared("stance", KeyPlan.key("stance"));
    /** Held: the weapon across the body. With a direction of walking: out of the way. */
    static final KeyMapping GUARD = new Keys.Shared("guard", KeyPlan.key("guard"));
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
        /** How far down a tied one is, eased, and a tick before. */
        float knelt, knelt0;
        long struck = -STAYS;
        boolean threatened;
        net.minecraft.world.item.Item held;
        /** What was in the hand before, and what is being put away while that goes on. */
        net.minecraft.world.item.ItemStack lastHeld = net.minecraft.world.item.ItemStack.EMPTY, away = net.minecraft.world.item.ItemStack.EMPTY;
        /** What was drawn last, and how much of it shows. */
        float[] out;
        float weight;
        /** The posture someone is in or coming out of, what class they held as it began, and when its parts began. */
        Posture posture;
        boolean leaving;
        Fighting.Arm arm;
        int since, acted;
        /** The picture before the posture changed, to come over from. */
        float[] before;
        /** How flat the body lay as this posture began, and whether it is rolling over. */
        float lay;
        boolean rolled;
        /** Ticks the picture still stands after a hit, and whether it did this tick. */
        float frozen;
        boolean stopped;
        /** How far a weapon for both hands is carried in both, and a tick before. */
        float carry, carried;
    }

    private static final Map<LivingEntity, View> VIEWS = new HashMap<>();
    private static final float[][] LOOKS = new float[5][2];
    static boolean raised;
    private static boolean pressed, bashed, guarding;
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
        while (STANCE.consumeClick()) {
            raised = !raised;
            // Others see it too: the server tells whoever sees this body.
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Fighting.Stance(mc.player.getId(), ClientConfig.STANCE.get() == ClientConfig.Guard.MANUAL ? raised ? 1 : 0 : -1));
        }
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
            var before = view.lastHeld;
            var gone = Fighting.Arm.of(before);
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
                view.away = net.minecraft.world.item.ItemStack.EMPTY;
            } else if (!goesOn && stack.isEmpty() && gone.draw > 0 && gone != Fighting.Arm.BOW && gone != Fighting.Arm.IMPROVISED) {
                // A blade put away, not dropped: back to the hip or over the shoulder, still in the hand until there.
                var numbers = numbers(body, gone, Fighting.SHEATHE);
                numbers[Fighting.SPEED] = 20f / Math.max(gone.draw, 8);
                view.blow = new Fighting.Blow(numbers, true, 0);
                view.away = before;
            }
            view.lastHeld = stack.copy();
        } else if (view.lastHeld.isEmpty() && !stack.isEmpty()) view.lastHeld = stack.copy();
        if (view.blow == null || view.blow.numbers[Fighting.MOVE] != Fighting.SHEATHE) view.away = net.minecraft.world.item.ItemStack.EMPTY;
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
            else if (blow.numbers[Fighting.MOVE] != Fighting.DRAW && blow.numbers[Fighting.MOVE] != Fighting.SHEATHE) {
                // The body faces where the blow goes.
                body.yBodyRot = body.yHeadRot;
                if (body == mc.player) body.yBodyRot = body.yHeadRot = body.getYRot();
            }
        }
        if ((ticks + body.getId()) % 10 == 0) view.threatened = threatened(mc, body);
        view.was = view.up;
        var posture = Posture.of(body);
        view.knelt0 = view.knelt;
        if (posture != null && posture.move() == Posture.TIED) view.knelt = view.up == 0 ? posture.charge() : Mth.approach(view.knelt, posture.charge(), 0.2f);
        else view.knelt = view.knelt0 = posture != null && posture.move() == Posture.KNEEL ? 1 : 0;
        if (posture != null) {
            if (view.posture == null || view.leaving || view.posture.move() != posture.move()) {
                view.before = view.up > 0 ? view.out : null;
                boolean was = view.posture != null && view.posture.move() >= Posture.ASTRIDE && !view.leaving;
                view.lay = was && view.posture.move() == Posture.PINNED ? 1 : 0;
                view.rolled = was && posture.move() >= Posture.ASTRIDE;
                view.since = view.acted = ticks;
                view.arm = arm;
            } else if (posture.acts() != view.posture.acts()) view.acted = ticks;
            view.posture = posture;
            view.leaving = false;
            view.blow = null;
            HandsView.place(body, posture);
        } else if (view.posture != null) view.leaving = true;
        view.carried = view.carry;
        view.carry = Mth.approach(view.carry, view.posture == null && carries(body, arm) ? 1 : 0, 0.15f);
        float rises = view.posture != null ? 4 : RISES;
        view.up = Mth.clamp(view.up + (view.posture != null ? view.leaving ? -1 : 1 : guards(mc, body, view, arm) ? 1f : -1f) / rises, 0, 1);
        if (view.leaving && view.up == 0 && view.was == 0) view.posture = null;
    }

    /** Whether both hands carry what is held: a weapon for both, while the body is free to. */
    static boolean carries(LivingEntity body, Fighting.Arm arm) {
        return (arm == Fighting.Arm.AXE || arm == Fighting.Arm.SPEAR || arm == Fighting.Arm.GREAT) && !(body instanceof Zombie) && body.getOffhandItem().isEmpty()
                && !body.isUsingItem() && !body.isSleeping() && !body.isPassenger() && !body.isVisuallySwimming() && !body.onClimbable()
                && body.getPose() != Pose.FALL_FLYING && !Vitals.down(body) && !Injuries.of(body).containsKey("left_forearm.lost") && !Injuries.of(body).containsKey("left_upper_arm.lost")
                && !ClientConfig.NO_STANCE.get().contains(BuiltInRegistries.ITEM.getKey(body.getMainHandItem().getItem()).toString());
    }

    private static boolean threatened(Minecraft mc, LivingEntity body) {
        var around = body.getBoundingBox().inflate(NEAR, 3, NEAR);
        // Whoever is one of the enemies is on guard against the players instead.
        if (body instanceof Enemy) return body instanceof Mob mob && mob.isAggressive();
        return !mc.level.getEntitiesOfClass(Mob.class, around, m -> m.isAlive() && (m instanceof Enemy && !(m instanceof net.minecraft.world.entity.monster.EnderMan) || m.isAggressive())).isEmpty();
    }

    private static final java.util.Map<Integer, Integer> SEEN_STANCE = new java.util.HashMap<>();

    /** What is being put away in that hand right now, shown in it until it is gone; empty otherwise. */
    public static net.minecraft.world.item.ItemStack away(LivingEntity body, net.minecraft.world.entity.HumanoidArm arm) {
        var view = VIEWS.get(body);
        if (view == null || view.away.isEmpty() || arm != body.getMainArm()) return net.minecraft.world.item.ItemStack.EMPTY;
        return view.away;
    }

    static void seen(Fighting.Stance said) {
        if (SEEN_STANCE.size() > 256) SEEN_STANCE.clear();
        SEEN_STANCE.put(said.body(), said.raised());
    }

    private static boolean guards(Minecraft mc, LivingEntity body, View view, Fighting.Arm arm) {
        // Zombies have no stance of their own.
        if (body instanceof Zombie || arm == Fighting.Arm.BOW || body.isUsingItem() || body.isSprinting() || body.isSleeping() || body.isPassenger()
                || body.isVisuallySwimming() || body.getPose() == Pose.FALL_FLYING || Vitals.down(body)) return false;
        // Someone else who keeps their stance by hand: as they set it, as their game told this one.
        if (body != mc.player && SEEN_STANCE.get(body.getId()) instanceof Integer theirs && theirs >= 0) return theirs == 1;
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
        return view != null && Fighting.enabled() && (view.blow != null || view.posture != null || view.up > 0 || view.was > 0 || view.carry > 0 || view.carried > 0);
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

    private static float[] posed(LivingEntity body, View view, float partial) {
        var p = view.posture;
        var n = numbers(body, view.arm, p.move());
        boolean in = p.move() == Posture.LOCKED || p.move() == Posture.CLINCHED;
        // Only throwing is done with either hand; two bodies are posed to fit each other one way round.
        if (p.move() != Posture.AIM && p.move() != Posture.HURL) n[Fighting.SIDE] = 1;
        if (in) n[Fighting.CLUMSY] = p.height();
        n[Fighting.CHARGE] = p.charge();
        n[Fighting.DIST] = p.dist();
        n[Fighting.WAS] = p.height();
        n[Fighting.SEED] = (body.getId() % 97) / 97f;
        n[Fighting.TIME] = ticks - view.since + partial;
        n[Fighting.BEFORE] = p.act();
        n[Fighting.STOP] = p.act() > 0 ? view.acted - view.since : -1;
        if (p.move() == Posture.TIED) {
            // How far into a stride and how much they walk; an illager's trunk is thicker than a person's.
            n[Fighting.DIST] = body.walkAnimation.position(partial) * 0.6662f;
            n[Fighting.WAS] = Math.min(1, body.walkAnimation.speed(partial) * 3);
            n[Fighting.CLUMSY] = body instanceof net.minecraft.world.entity.monster.AbstractIllager ? 1 : 0;
            // Up from their knees to be led, not at once.
            n[Fighting.CHARGE] = Mth.lerp(partial, view.knelt0, view.knelt);
        }
        return n;
    }

    /** How far, in pixels of the model, a posture has moved the head. */
    static float[] lean(LivingEntity body) {
        var view = VIEWS.get(body);
        if (view == null || view.posture == null || view.out == null) return new float[3];
        float w = view.weight;
        return new float[] {view.out[Fighting.HEAD] * w, view.out[Fighting.HEAD + 1] * w, view.out[Fighting.HEAD + 2] * w};
    }

    /**
     * Lays the whole body down for whoever wrestles on their back, and rolls two over. Before anything looks at where
     * the head is, so the eyes of your own go with it.
     */
    public static void tip(LivingEntity body, PoseStack pose, float partial) {
        var view = VIEWS.get(body);
        if (view == null || view.posture == null || PartPoser.drawingRagdoll() || !holds(body)) return;
        int move = view.posture.move();
        boolean wrestles = move >= Posture.ASTRIDE;
        if (!wrestles) return;
        float k = Mth.clamp((ticks - view.since + partial) / 8, 0, 1);
        float lies = move == Posture.PINNED ? 1 : 0, from = view.lay;
        float w = Mth.lerp(k * k * (3 - 2 * k), from, lies) * Mth.clamp(view.leaving ? Mth.lerp(partial, view.was, view.up) : 1, 0, 1);
        // Head toward the right side of the world, whatever Minecraft has done with the body.
        pose.mulPose(com.mojang.math.Axis.YP.rotation((view.posture.dist() - Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot)) * Mth.DEG_TO_RAD));
        // Rolling over, they go round each other and not through.
        float round = view.rolled ? Mth.sin(k * Mth.PI) * (move == Posture.PINNED ? 8 : -8) : 0;
        pose.translate(round / 16, Mth.lerp(w, 12, 21) / 16f, 0);
        pose.mulPose(com.mojang.math.Axis.XP.rotation(-Mth.HALF_PI * w));
        pose.translate(0, -12 / 16f, 0);
    }

    /** A shake of your own view from what is done to you in a hold, in degrees of yaw, pitch and roll. */
    public static void jolt(net.minecraft.world.entity.Entity entity, org.joml.Vector3f angles, float partial) {
        if (!(entity instanceof LivingEntity body)) return;
        // Rolling, the eyes pitch forward and come back; they do not go all the way around.
        float rolled = Motion.rolled(body, partial);
        if (rolled != 0) angles.add(0, 30 * Mth.sin(rolled / 2) * ClientConfig.SHAKE.get() / 100f, 0);
        var view = VIEWS.get(body);
        if (view == null || view.posture == null || view.leaving) return;
        var p = view.posture;
        boolean choked = p.move() == Posture.LOCKED;
        if (!choked && p.move() != Posture.CLINCHED && p.move() < Posture.ASTRIDE) return;
        float t = ticks - view.acted + partial, hit = p.acts() == 0 || t > 10 ? 0 : (1 - t / 10);
        float much = ClientConfig.EFFECTS.get() / 100f, time = ticks + partial;
        float shake = hit * (p.act() == Posture.PUNCHED ? 2 : 6) + (choked ? 0.7f + p.charge() : 0);
        angles.add(shake * much * 0.7f * Mth.sin(time * 1.9f), shake * much * Mth.sin(time * 2.6f + 1), shake * much * 0.5f * Mth.sin(time * 1.3f));
    }

    /** The chest hidden for the picture being drawn, to be given back: models are shared. */
    private static final java.util.List<ModelPart> HIDDEN = new java.util.ArrayList<>(2);

    /** Seen from flat on your back, the chest of whoever kneels over you is all there would be. */
    private static boolean covers(LivingEntity body) {
        var mc = Minecraft.getInstance();
        var p = mc.player == null || body == mc.player ? null : Posture.of(mc.player);
        return p != null && p.move() == Posture.PINNED && p.partner() == body.getId() && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == mc.player;
    }

    private static void hide(ModelPart... parts) {
        for (var part : parts) {
            part.xScale = part.yScale = part.zScale = 0;
            HIDDEN.add(part);
        }
    }

    /** After every other pose: the last word on a fighting body. */
    public static void apply(LivingEntity body, EntityModel<?> model, PoseStack pose, float partial) {
        for (var part : HIDDEN) part.xScale = part.yScale = part.zScale = 1;
        HIDDEN.clear();
        if (covers(body)) {
            if (model instanceof HumanoidModel<?> m) hide(m.body);
            if (model instanceof PlayerModel<?> p) hide(p.jacket);
            if (model instanceof IllagerModel<?> illager) hide(illager.root().getChild("body"));
        }
        var view = VIEWS.get(body);
        if (view == null || !holds(body) || PartPoser.drawingRagdoll()) return;
        var blow = view.blow;
        float carried = Mth.lerp(partial, view.carried, view.carry);
        if (carried > 0 && model instanceof HumanoidModel<?> hm) {
            var n = numbers(body, Fighting.Arm.of(body.getMainHandItem()), Fighting.CARRY);
            n[Fighting.TIME] = (body.tickCount % 100000) + partial;
            n[Fighting.CHARGE] = Math.min(1, body.walkAnimation.speed(partial) * 2);
            n[Fighting.SEED] = (body.getId() * 0.6180339f) % 1;
            var c = Fighting.solve(n);
            if (c != null) {
                boolean low = body.isCrouching() && body instanceof net.minecraft.world.entity.player.Player;
                // The legs go on walking as they do.
                put(c, carried * carried * (3 - 2 * carried), 0, low ? Motion.crouched(body) : null, hm.head, hm.body, hm.rightArm, hm.leftArm, hm.rightLeg, hm.leftLeg);
                sleeves(hm);
            }
            if (blow == null && view.posture == null && view.up == 0 && view.was == 0) return;
        }
        float[] numbers;
        float weight;
        if (view.posture != null) {
            numbers = posed(body, view, partial);
            weight = Mth.lerp(partial, view.was, view.up);
        } else if (blow != null) {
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
        // Straight from one posture or blow into the next: the old picture first, then on towards the new.
        float over = view.posture == null || view.before == null ? 1 : Mth.clamp((ticks - view.since + partial) / 4, 0, 1);
        // Put where they are to tie, finish or wrestle, they do not walk there.
        float walks = view.posture != null && view.posture.move() >= Posture.TYING ? 0 : Math.min(1, body.walkAnimation.speed(partial) * 2);
        // Tied, the legs only half leave the pose: short, careful steps.
        if (view.posture != null && view.posture.move() == Posture.TIED) walks = Math.min(0.55f, walks);
        // Stepping sideways in a guard the feet slide apart and together, and never cross.
        // The legs go on walking under it: held in the guard's stance they slid over the ground.
        float shuffle = view.posture == null && blow == null ? sideways(body) * walks : 0;
        float legs = weight * (1 - walks * (blow == null ? 1 : 0.5f));
        boolean crouched = view.posture == null && body.isCrouching() && body instanceof net.minecraft.world.entity.player.Player;
        float full = weight, fullLegs = legs;
        float[] low = crouched ? Motion.crouched(body) : null;
        if (over < 1) {
            weight *= over;
            legs *= over;
        }
        if (model instanceof HumanoidModel<?> m) {
            if (over < 1) put(view.before, full, fullLegs, low, m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg);
            put(out, weight, legs, low, m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg);
            if (shuffle != 0) shuffle(m, body.walkAnimation.position(partial) * 0.6662f, shuffle * weight);
            sleeves(m);
        } else if (model instanceof IllagerModel<?> illager) {
            var root = illager.root();
            // Crossed arms give way to the two that hold.
            root.getChild("arms").visible = false;
            var right = root.getChild("right_arm");
            var left = root.getChild("left_arm");
            right.visible = left.visible = true;
            put(out, full, fullLegs, null, root.getChild("head"), root.getChild("body"), right, left, root.getChild("right_leg"), root.getChild("left_leg"));
        }
    }

    /** How much of the walk goes to the side of the body: positive to its right, negative to its left. */
    private static float sideways(LivingEntity body) {
        double dx = body.getX() - body.xo, dz = body.getZ() - body.zo;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1e-3) return 0;
        float yaw = body.yBodyRot * Mth.DEG_TO_RAD;
        // The body's right, in the world.
        double right = (-Math.cos(yaw) * dx - Math.sin(yaw) * dz) / length;
        return (float) Mth.clamp((Math.abs(right) - 0.35) / 0.4, 0, 1) * (float) Math.signum(right);
    }

    /** The leading foot goes out, the other comes after it, a little off the ground each time. */
    static void shuffle(HumanoidModel<?> m, float phase, float side) {
        float step = Mth.sin(phase), much = Math.abs(side);
        float lead = Math.max(0, step) * 0.32f * much, follow = Math.max(0, -step) * 0.22f * much;
        var leading = side > 0 ? m.rightLeg : m.leftLeg;
        var trailing = side > 0 ? m.leftLeg : m.rightLeg;
        // Out to the side for the leading leg, in under the body for the other.
        float out = side > 0 ? 1 : -1;
        leading.zRot += out * lead;
        trailing.zRot += out * follow;
        leading.xRot -= 0.18f * lead;
        trailing.xRot -= 0.18f * follow;
    }

    private static void sleeves(HumanoidModel<?> m) {
        m.hat.copyFrom(m.head);
        if (m instanceof PlayerModel<?> p) {
            p.jacket.copyFrom(p.body);
            p.rightSleeve.copyFrom(p.rightArm);
            p.leftSleeve.copyFrom(p.leftArm);
            p.rightPants.copyFrom(p.rightLeg);
            p.leftPants.copyFrom(p.leftLeg);
        }
    }

    private static void put(float[] o, float w, float legs, float[] low, ModelPart head, ModelPart body, ModelPart right, ModelPart left, ModelPart rightLeg, ModelPart leftLeg) {
        // Whoever crouches is lower, and keeps the legs that are under them.
        boolean crouched = low != null;
        float down = crouched ? low[0] : 0, back = crouched ? low[1] : 0;
        head.x = Mth.lerp(w, head.x, o[Fighting.HEAD]);
        head.y = Mth.lerp(w, head.y, o[Fighting.HEAD + 1] + down);
        head.z = Mth.lerp(w, head.z, o[Fighting.HEAD + 2] + back);
        head.yRot *= 1 - w;
        head.xRot += w * o[Fighting.NOD];
        body.x = Mth.lerp(w, body.x, o[Fighting.BODY]);
        body.y = Mth.lerp(w, body.y, o[Fighting.BODY + 1] + down);
        body.z = Mth.lerp(w, body.z, o[Fighting.BODY + 2] + back);
        turn(body, o, Fighting.BODY + 3, w);
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? right : left;
            int at = Fighting.ARMS + i * 7;
            arm.x = Mth.lerp(w, arm.x, o[at]);
            arm.y = Mth.lerp(w, arm.y, o[at + 1] + down);
            arm.z = Mth.lerp(w, arm.z, o[at + 2] + back);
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
