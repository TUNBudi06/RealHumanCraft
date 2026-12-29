package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Shows someone who treats a wound, their own or another's. This finds out where on the body the work is; Rust
 * (native/motion/src/work.rs) says where both hands and the tool are at that moment. The posture under it is an
 * animation from Blockbench. Your own eyes and everyone else see the same pose.
 */
public final class Works {
    /** Must match WORK_IN and WORK_OUT in Rust. */
    private static final int SIZE = 24;
    /** Places in what Rust answers. */
    private static final int TIP = 10, FIXED = 13, FREE = 14, CAP = 17, PLUNGER = 18, SLIDE = 19, STRAIN = 20, LOOK = 21, SHOWN = 22;
    /** Size of a tool in the hand compared to its model, its pixels from tip to hand, and how far down a plunger goes. */
    private static final float TOOL = 0.85f, PRESSED = 4.3f, BAG = 0.65f, ROLL = 0.7f;
    /** Pixels from the middle of a hand up to the tool on its fingers, and to its tip; must match LIFT and TOOL in Rust. */
    private static final float LIFT = 2.4f, REACH = 6;
    /** Minecraft draws people a little smaller than their pixels. */
    private static final float PERSON = 0.9375f / 16;
    /** The steepest look down. */
    private static final float STEEP = 89;
    /** Blocks your head leans forward to see your own body. */
    private static final float LEAN = 0.2f;
    /** Blocks your head also goes up, over your chest, to see your own leg. */
    private static final float RAISE = 0.25f;

    private static final class Work {
        final Actions.Working what;
        double since = Motion.clock;
        /** What Rust said for the last picture, and where the work was in it, in pixels of the model. */
        final float[] now = new float[SIZE];
        final Vector3f site = new Vector3f();
        boolean drawn;

        Work(Actions.Working what) {
            this.what = what;
        }

        float time(double clock) {
            float time = (float) ((clock - since) * 20 / what.ticks());
            // A step by hand takes as long as it takes: the hands stay at it, moving to and fro.
            return what.held() && time > 0.3f ? 0.38f - 0.08f * (float) Math.cos((time - 0.3f) * what.ticks() / 6) : time;
        }
    }

    /** @param at in the pixels of the part, {@code out} of the skin and {@code along} the limb */
    record Spot(String part, Vector3f at, Vector3f out, Vector3f along, float thick, float wide) {}

    private static final Map<Integer, Work> ALL = new HashMap<>();
    private static final ByteBuffer BUFFER = Engine.buffer(SIZE);

    static void receive(Actions.Working what) {
        if (what.ticks() == 0) {
            ALL.remove(what.entity());
            return;
        }
        var work = new Work(what);
        // The end of a step carries on from where the hands are.
        if (ALL.get(what.entity()) instanceof Work old && old.what.held() && !what.held()) work.since = old.since;
        ALL.put(what.entity(), work);
    }

    /** Puts a work {@code at} this share of its time, without a server; for the pictures of the self-test. */
    static void show(Actions.Working what, float at) {
        var work = new Work(what);
        work.since -= at * what.ticks() / 20.0;
        ALL.put(what.entity(), work);
    }

    static void tick(Minecraft mc) {
        var own = mc.player == null ? null : ALL.get(mc.player.getId());
        // Listened to the end: what was found out stays known.
        if (own != null && own.what.kind() == Actions.Kind.EXAMINE && own.time(Motion.clock) >= 1 && mc.level.getEntity(own.what.target()) instanceof LivingEntity body) BodyScreen.examined(body);
        ALL.entrySet().removeIf(e -> e.getValue().time(Motion.clock) >= 1 || mc.level.getEntity(e.getKey()) == null);
    }

    static void clear() {
        ALL.clear();
    }

    private static Work of(Entity body) {
        return body == null ? null : ALL.get(body.getId());
    }

    static boolean busy(LivingEntity body) {
        return of(body) != null;
    }

    /** True while someone puts a tourniquet or a splint on this body, which then shows bit by bit. */
    static boolean treated(LivingEntity body) {
        for (var w : ALL.values()) if (w.what.target() == body.getId() && (w.what.kind() == Actions.Kind.TOURNIQUET || w.what.kind() == Actions.Kind.SPLINT || w.what.kind() == Actions.Kind.CAST)) return true;
        return false;
    }

    /** How far that work on this place is, 0 to 1, or -1 for none. */
    static float progress(LivingEntity body, Actions.Kind kind, String region) {
        for (var w : ALL.values()) {
            if (w.what.target() == body.getId() && w.what.kind() == kind && w.what.region().equals(region)) return Mth.clamp(w.time(Motion.now()), 0, 1);
        }
        return -1;
    }

    // --- What the rest of the body does ------------------------------------------

    /** The animation under the work, or "". */
    static String posture(LivingEntity body) {
        var w = of(body);
        if (w == null || !Engine.Part.MOTION.ready()) return "";
        String region = w.what.region();
        if (w.what.kind().work < 0) return w.what.kind().name().toLowerCase(java.util.Locale.ROOT);
        if (w.what.target() != w.what.entity()) return low(body.level().getEntity(w.what.target()), body) ? "treat_leg" : "treat_other";
        if (region.contains("arm")) return "treat_arm";
        return region.contains("thigh") || region.contains("shin") ? "treat_leg" : "treat_body";
    }

    /** Whoever has to be helped lies there, or is no bigger than a sheep. */
    private static boolean low(Entity target, LivingEntity helper) {
        // On a table, or on a stretcher that is being carried, they are about waist high: stand there.
        if (target instanceof LivingEntity on && (OperatingTable.under(on) || Stretcher.carrying(on) instanceof Stretcher s && s.getY() > helper.getY() + 0.4)) return false;
        return target instanceof LivingEntity body && (Ragdolls.of(body) != null || Vitals.down(body) || body.getBbHeight() < 0.75f * helper.getBbHeight());
    }

    static boolean mirrored(LivingEntity body) {
        var w = of(body);
        if (w == null) return false;
        boolean leg = posture(body).equals("treat_leg") && w.what.target() == w.what.entity();
        return leg ? w.what.region().startsWith("left_") : w.what.left();
    }

    /** How hard someone strains right now, holding their breath: 0 to 1. */
    static float strain(LivingEntity body) {
        var w = of(body);
        return w == null || !w.drawn ? 0 : w.now[STRAIN];
    }

    /** The tool is drawn here, not where Minecraft holds items. */
    public static boolean hides(LivingEntity body) {
        var w = of(body);
        return w != null && w.what.kind().work > 1 && Engine.Part.MOTION.ready();
    }

    /** How far the arrow that is being pulled has come out of {@code body}, in pixels. */
    static float slide(LivingEntity body, Stuck arrow) {
        for (var w : ALL.values()) {
            if (w.what.target() != body.getId() || w.what.kind().work > 1 || w.what.kind().work < 0) continue;
            var helper = body.level().getEntity(w.what.entity());
            if (helper instanceof LivingEntity l && arrow == Actions.next(body, l.getMainHandItem())) return w.now[SLIDE];
        }
        return 0;
    }

    // --- Where the work is ---------------------------------------------------------

    /** The usual place on a region of a person. A tool in the left hand comes from the other side. */
    static Spot spot(Actions.Kind kind, String region, boolean left) {
        float side = region.startsWith("left_") ? 1 : -1, hand = left ? 1 : -1;
        boolean needle = kind.isItem() && kind.work < 5;
        var down = new Vector3f(0, 1, 0);
        String limb = side > 0 ? "left_" : "right_";
        if (region.contains("upper_arm")) return new Spot(limb + "arm", new Vector3f(side * 1.4f, 2.6f, -2), new Vector3f(side * 0.35f, 0, -1), down, 2, 2);
        if (region.contains("forearm")) return new Spot(limb + "arm", new Vector3f(side, needle ? 4.6f : 7, -2), new Vector3f(0, 0, -1), down, 2, 2);
        if (region.contains("thigh")) return needle ? new Spot(limb + "leg", new Vector3f(side * 2, 3.6f, -0.8f), new Vector3f(side, 0, -0.55f), down, 2, 2)
                : new Spot(limb + "leg", new Vector3f(0, 3.5f, -2), new Vector3f(0, 0, -1), down, 2, 2);
        if (region.contains("shin")) return new Spot(limb + "leg", new Vector3f(0, 8.4f, -2), new Vector3f(0, 0, -1), down, 2, 2);
        return switch (region) {
            case "head" -> new Spot("head", new Vector3f(0, kind == Actions.Kind.MASK ? -2.5f : -5.5f, -4), new Vector3f(0, 0, -1), down, 4, 4);
            case "neck" -> new Spot("head", new Vector3f(0, -0.4f, -3), new Vector3f(0, 0, -1), down, 3, 3);
            case "chest" -> new Spot("body", new Vector3f(hand * 0.5f, 4.5f, -2), new Vector3f(0, 0, -1), down, 2, 4);
            default -> new Spot("body", new Vector3f(needle ? hand * 2.2f : hand * 0.5f, 9.3f, -2), new Vector3f(0, 0, -1), down, 2, 4);
        };
    }

    /** The part of a person's model that a region belongs to. */
    static String partOf(String region) {
        String side = region.startsWith("left_") ? "left_" : "right_";
        if (region.contains("arm")) return side + "arm";
        if (region.contains("thigh") || region.contains("shin") || region.contains("leg")) return side + "leg";
        return region.equals("head") || region.equals("neck") ? "head" : "body";
    }

    private static ModelPart part(HumanoidModel<?> m, String name) {
        return switch (name) {
            case "head" -> m.head;
            case "left_arm" -> m.leftArm;
            case "right_arm" -> m.rightArm;
            case "left_leg" -> m.leftLeg;
            case "right_leg" -> m.rightLeg;
            default -> m.body;
        };
    }

    /** From a part's pixels to the model's. */
    private static Matrix4f place(ModelPart p, float y) {
        var m = new Matrix4f().translation(p.x, p.y, p.z).rotateZYX(p.zRot, p.yRot, p.xRot);
        return PartPoser.bend(p, y, m);
    }

    /** From a model's pixels to the world, seen from {@code from}. */
    private static Matrix4f world(LivingEntity body, Vec3 from, float partial) {
        Vec3 at = body.getPosition(partial).subtract(from);
        float size = PERSON * body.getScale();
        return new Matrix4f().translation((float) at.x, (float) at.y, (float) at.z)
                .rotateY((float) Math.toRadians(180 - Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot))).scale(-size, -size, size).translate(0, -24.016f, 0);
    }

    /** Fills in site, out, along, thickness and width as Rust wants them; false when nothing is there. */
    private static boolean locate(Work w, LivingEntity body, HumanoidModel<?> m, float partial, Vector3f[] to, float[] size) {
        var target = w.what.target() == body.getId() ? body : body.level().getEntity(w.what.target()) instanceof LivingEntity l ? l : null;
        if (target == null) return false;
        var arrow = w.what.kind().work < 2 ? Embedded.place(target, Actions.next(target, body.getMainHandItem())) : null;
        var spot = arrow != null ? arrow : spot(w.what.kind(), w.what.region(), w.what.left());
        size[0] = spot.thick;
        size[1] = spot.wide;
        Matrix4f there;
        if (target == body) there = place(part(m, spot.part), spot.at.y);
        else {
            Vec3 from = body.getPosition(partial);
            var back = world(body, from, partial).invert();
            var lies = Ragdolls.of(target);
            var on = lies == null ? standing(target, spot, from, partial) : lies.on(spot.part, spot.at.y, from, partial);
            // A villager has no arm of its own to find: on one that lies, its trunk is closer than where the arm would stand.
            if (on == null && lies != null) on = lies.on("body", spot.at.y, from, partial);
            if (on == null) {
                // No person: about where a person has it, on the side that is turned to the helper.
                Vec3 way = from.subtract(target.position()).multiply(1, 0, 1).normalize();
                Vec3 at = target.getPosition(partial).subtract(from).add(0, target.getBbHeight() * Bodies.height(w.what.region()), 0).add(way.scale(target.getBbWidth() * 0.4));
                if (w.what.region().contains("arm")) at = at.add(way.yRot((float) Math.PI / 2).scale(target.getBbWidth() * (w.what.region().startsWith("left_") ? 0.55 : -0.55)));
                to[0] = back.transformPosition(at.toVector3f());
                to[1] = back.transformDirection(way.toVector3f()).normalize();
                to[2] = new Vector3f(0, 1, 0);
                return true;
            }
            there = back.mul(on);
        }
        to[0] = there.transformPosition(new Vector3f(spot.at));
        to[1] = there.transformDirection(new Vector3f(spot.out)).normalize();
        to[2] = there.transformDirection(new Vector3f(spot.along)).normalize();
        return true;
    }

    private static Matrix4f standing(LivingEntity target, Spot spot, Vec3 from, float partial) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(target) instanceof LivingEntityRenderer<?, ?> r) || !(r.getModel() instanceof HumanoidModel<?> model)) return null;
        var rest = part(model, spot.part).getInitialPose();
        return world(target, from, partial).translate(rest.x, rest.y, rest.z);
    }

    // --- Moving the arms -------------------------------------------------------------

    /** Turns the arms of someone at work, after everything else has moved them. */
    static void arms(LivingEntity body, HumanoidModel<?> m, float partial) {
        var w = of(body);
        if (w == null || !Engine.Part.MOTION.ready()) return;
        var place = new Vector3f[3];
        float[] size = new float[2];
        if (!locate(w, body, m, partial, place, size)) return;
        w.site.set(place[0]);
        float time = Mth.clamp(w.time(Motion.now()), 0, 1);
        if (w.what.kind().work < 0) {
            // The animation has the arms; only your eyes follow them.
            w.now[LOOK] = w.what.kind() == Actions.Kind.WASH ? 0 : Mth.clamp(Math.min(time, 1 - time) * 12, 0, 1);
            w.drawn = true;
            return;
        }
        boolean other = !Vitals.armLost(body, w.what.left() ? HumanoidArm.RIGHT : HumanoidArm.LEFT);
        boolean onIt = w.what.target() == w.what.entity() && w.what.region().startsWith(w.what.left() ? "right_" : "left_") && w.what.region().contains("arm");
        var in = BUFFER.asFloatBuffer();
        in.put(new float[] {w.what.kind().work, time, time * w.what.ticks() / 20f, w.what.left() ? 1 : 0, !other ? -1 : onIt ? 0 : 1});
        for (var v : place) in.put(v.x).put(v.y).put(v.z);
        in.put(m.rightArm.x).put(m.rightArm.y).put(m.rightArm.z).put(m.leftArm.x).put(m.leftArm.y).put(m.leftArm.z);
        in.put(w.what.depth() * 16).put(size[0]).put(size[1]).put(w.what.target() == w.what.entity() ? 1 : 0);
        int written = NativeEngine.motionWork(BUFFER);
        if (written != SIZE) {
            Engine.Part.MOTION.failed(written);
            return;
        }
        BUFFER.asFloatBuffer().get(w.now);
        w.drawn = true;
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? m.rightArm : m.leftArm;
            float much = w.now[i * 5];
            arm.xRot = Mth.lerp(much, arm.xRot, w.now[i * 5 + 1]);
            arm.yRot = Mth.lerp(much, arm.yRot, w.now[i * 5 + 2]);
            arm.zRot = Mth.lerp(much, arm.zRot, w.now[i * 5 + 3]);
            PartPoser.bend(arm, Mth.lerp(much, PartPoser.bendOf(arm), -w.now[i * 5 + 4]));
        }
    }

    /** First person: turns your view towards what your hands do. */
    static Vec3 look(LivingEntity body, Vec3 eyes, Vector3f angles, float partial) {
        var w = of(body);
        if (w == null || !w.drawn || w.now[LOOK] <= 0) return eyes;
        boolean leg = own(w) && (w.what.region().contains("thigh") || w.what.region().contains("shin"));
        if (own(w)) {
            var forward = Vec3.directionFromRotation(0, Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot));
            // At the usual height your own leg fills the view; the head goes up and further over, as far as camera effects are on.
            float much = w.now[LOOK] * (leg ? Minecraft.getInstance().options.damageTiltStrength().get().floatValue() : 1);
            eyes = eyes.add(forward.scale(LEAN * (leg ? 1 + much : much))).add(0, leg ? RAISE * much : 0, 0);
        }
        Vec3 way = new Vec3(world(body, eyes, partial).transformPosition(new Vector3f(w.site)));
        // Sitting down to reach your own leg lowers the whole model, which the place in it does not know.
        if (own(w) && body instanceof AbstractClientPlayer player) way = way.add(0, Reactions.offset(player, "body", dev.kosmx.playerAnim.api.TransformType.POSITION, partial).getY(), 0);
        float much = w.now[LOOK], facing = (float) Math.toRadians(Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot));
        // Nobody turns around to look at their own belly.
        Vec3 ahead = own(w) ? way.add(-Math.sin(facing) * 2 * LEAN, 0, Math.cos(facing) * 2 * LEAN) : way;
        float yaw = (float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z)), pitch = (float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance()));
        angles.x += Mth.wrapDegrees(yaw - angles.x) * much;
        angles.y += (Math.min(pitch, STEEP) - angles.y) * much;
        return eyes;
    }

    private static boolean own(Work w) {
        return w.what.target() == w.what.entity();
    }

    /** First person: the parts of your own body that you work on, which the animation library leaves out. */
    static List<ModelPart> bare(LivingEntity body, PlayerModel<?> m) {
        var w = of(body);
        if (w == null || !own(w) || !Engine.Part.MOTION.ready() || w.what.region().contains("arm")) return List.of();
        String region = w.what.region();
        if (region.equals("head") || region.equals("neck")) return List.of();
        return List.of(m.body, m.jacket, m.leftLeg, m.leftPants, m.rightLeg, m.rightPants);
    }

    // --- Drawing the tool --------------------------------------------------------------

    /** Every part of a tool is a model of its own. */
    static void models(ModelEvent.RegisterAdditional e) {
        Minecraft.getInstance().getResourceManager().listResources("models/item/work", p -> p.getNamespace().equals(RealHumanCraft.ID) && p.getPath().endsWith(".json"))
                .keySet().forEach(p -> e.register(ModelResourceLocation.standalone(p.withPath(p.getPath().substring("models/".length(), p.getPath().length() - ".json".length())))));
    }

    static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float a, float b, float partial, float c, float d, float e) {
            Works.draw(getParentModel(), pose, buffers, light, player);
        }
    }

    static void draw(PlayerModel<?> model, PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player) {
        var w = of(player);
        if (w != null && w.drawn && hides(player) && w.what.kind() == Actions.Kind.TRANSPLANT) holdLimb(w, pose, buffers, light, player);
        // A splint takes a second thing into the hand: the cloth that ties it.
        if (w == null || !w.drawn || !hides(player) || w.now[SHOWN] != 1 && !((w.what.kind() == Actions.Kind.SPLINT || w.what.kind() == Actions.Kind.CAST || w.what.kind().prosthetic()) && w.now[SHOWN] == 2)) return;
        new Drawing(w, pose, buffers, light, model, player).draw();
    }

    /** The limb that is being sewn on lies at the place where the hands work. */
    private static void holdLimb(Work w, PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player) {
        var stack = player.getMainHandItem().is(Things.SEVERED) ? player.getMainHandItem() : player.getOffhandItem();
        if (!stack.is(Things.SEVERED)) return;
        pose.pushPose();
        pose.translate(w.site.x / 16, w.site.y / 16, w.site.z / 16);
        // Models have y down, and the limb is drawn the right way up.
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        pose.mulPose(Axis.ZP.rotationDegrees(60));
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, net.minecraft.world.item.ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, player.level(), 0);
        pose.popPose();
    }

    /** One picture of a tool. Everything is in the pixels of the model. */
    private record Drawing(Work w, PoseStack pose, MultiBufferSource buffers, int light, PlayerModel<?> model, AbstractClientPlayer player) {
        private Vector3f hand(boolean left) {
            var arm = left ? model.leftArm : model.rightArm;
            return place(arm, 9).transformPosition(new Vector3f(left ? 1 : -1, 9, 0));
        }

        private Vector3f read(int at) {
            return new Vector3f(w.now[at], w.now[at + 1], w.now[at + 2]);
        }

        void draw() {
            // Bare hands: there is no tool to draw.
            if (w.what.kind() == Actions.Kind.RESET) return;
            // Nor when a prosthetic is taken off.
            if (w.what.kind() == Actions.Kind.UNTIE && Minecraft.getInstance().level.getEntity(w.what.target()) instanceof LivingEntity target && Prosthetics.on(target, w.what.region())) return;
            var hand = hand(w.what.left()).sub(0, LIFT, 0);
            String name = switch (w.what.kind()) {
                case BLOOD -> "blood_bag";
                case UNWRAP, KIT -> "bandage";
                case UNTIE -> "tourniquet";
                case SPLINT -> w.now[SHOWN] == 2 ? "bandage" : "splint";
                // First the prosthetic itself, then the strap that holds it.
                case PROSTHETIC_ARM, PROSTHETIC_LEG -> w.now[SHOWN] == 2 ? "bandage" : "";
                case SALVE -> "salve";
                case SUTURE -> "suture_kit";
                // The same syringe goes into the arm.
                case LOCAL -> "painkiller";
                case MASK -> "anaesthetic_mask";
                case SURGERY, TRANSPLANT -> "surgical_kit";
                case SAW -> "bone_saw";
                case EXAMINE -> "stethoscope";
                default -> w.what.kind().name().toLowerCase(java.util.Locale.ROOT);
            };
            float pressed = w.now[PLUNGER];
            var free = read(FREE);
            if (name.isEmpty()) {
                pose.pushPose();
                pose.translate(hand.x / 16, hand.y / 16, hand.z / 16);
                pose.mulPose(Axis.ZP.rotationDegrees(180));
                Minecraft.getInstance().getItemRenderer().renderStatic(player.getItemInHand(player.getMainHandItem().getItem() instanceof Prosthetics.Prosthetic ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND),
                        net.minecraft.world.item.ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, player.level(), 0);
                pose.popPose();
                return;
            }
            if (name.equals("bandage")) {
                bandage(hand, free, pressed);
                return;
            }
            boolean bag = w.what.kind().work == 4;
            var tip = new Vector3f(hand).add(new Vector3f(free).mul(REACH)).lerp(read(TIP), w.now[FIXED]);
            var way = bag ? free : new Vector3f(tip).sub(hand).normalize();
            if (bag) {
                hang(hand, name, pressed);
                part(name + "_needle", tip, way, TOOL, 0, 1, 1);
                ribbon(new Vector3f(hand).add(0, 13.6f * BAG, 0), new Vector3f(tip).sub(new Vector3f(way).mul(4.4f * TOOL)), new Vector3f(0.35f, 0, 0), 2.5f, name.equals("blood_bag") ? 0xFF6B0B0E : 0xFFD8E8F0);
                return;
            }
            part(name + "_body", tip, way, TOOL, 0, 1, 1);
            // The thread runs from the needle back into the skin.
            if (w.what.kind() == Actions.Kind.SUTURE) ribbon(tip, w.site, new Vector3f(0.12f, 0, 0), 0.8f, 0xFF141416);
            if (w.what.kind() == Actions.Kind.EXAMINE) {
                // From the ears over the chest down to the hand.
                // Your own eyes are too close to what hangs from your ears.
                boolean own = Motion.drawingWorld && player == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
                var neck = own ? place(model.body, 0).transformPosition(new Vector3f(0, 5, -2.4f)) : place(model.head, 0).transformPosition(new Vector3f(0, 0.4f, -3.2f));
                for (int side = -1; side < 2 && !own; side += 2) ribbon(place(model.head, -4).transformPosition(new Vector3f(4.2f * side, -3.4f, -0.4f)), neck, new Vector3f(0.28f, 0, 0), 0.8f, 0xFF2B2B2F);
                ribbon(neck, new Vector3f(tip).sub(new Vector3f(way).mul(2.6f)), new Vector3f(0.3f, 0, 0), 2, 0xFF2B2B2F);
                return;
            }
            // Only syringes and pens have more than a body.
            if (w.what.kind().work > 3) return;
            if (w.what.kind().work == 2) {
                part(name + "_liquid", tip, way, TOOL, 3.3f * pressed, 1, Math.max(0.02f, 1 - pressed));
                part(name + "_plunger", tip, way, TOOL, -PRESSED * pressed, 1, 1);
            }
            if (w.now[CAP] == 0) part(name + "_cap", tip, way, TOOL, 0, 1, 1);
            else if (w.now[CAP] == 1) part(name + "_cap", hand(!w.what.left()).sub(0, LIFT, 0), way, TOOL, -1.2f, 1, 1);
        }

        /** @param tip where the lowest point of the part goes, {@code way} where it points, {@code up} pixels along itself */
        private void part(String name, Vector3f tip, Vector3f way, float size, float up, float wide, float high) {
            pose.pushPose();
            pose.translate(tip.x / 16, tip.y / 16, tip.z / 16);
            pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), way));
            pose.scale(size, size, size);
            pose.translate(0, up / 16, 0);
            pose.scale(wide, high, wide);
            pose.translate(-0.5, 0, -0.5);
            model(name);
            pose.popPose();
        }

        private void model(String name) {
            var mc = Minecraft.getInstance();
            var baked = mc.getModelManager().getModel(ModelResourceLocation.standalone(Injuries.id("item/work/" + name)));
            mc.getItemRenderer().renderModelLists(baked, ItemStack.EMPTY, light, OverlayTexture.NO_OVERLAY, pose, buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS)));
        }

        /** The bag hangs straight down from the hand and gets empty. */
        private void hang(Vector3f hand, String name, float empty) {
            pose.pushPose();
            pose.translate(hand.x / 16, hand.y / 16, hand.z / 16);
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            pose.scale(BAG, BAG, BAG);
            pose.translate(-0.5, -14.8 / 16, -0.5);
            model(name + "_body");
            pose.translate(0, 3.2 / 16 * empty, 0);
            pose.scale(1, Math.max(0.02f, 1 - empty), 1);
            model(name + "_liquid");
            pose.popPose();
        }

        private void bandage(Vector3f hand, Vector3f along, float gone) {
            float wide = ROLL * (1 - 0.55f * gone);
            pose.pushPose();
            pose.translate(hand.x / 16, hand.y / 16, hand.z / 16);
            pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), along));
            pose.scale(wide, ROLL, wide);
            pose.translate(-0.5, -0.5, -0.5);
            model("bandage_body");
            pose.popPose();
            if (gone > 0.02f && gone < 0.98f) ribbon(hand, w.site, new Vector3f(along).mul(1.5f), 0, 0xFFE4DDCD);
        }

        /** A band or tube between two points that hangs down by {@code sag} pixels in the middle. */
        private void ribbon(Vector3f from, Vector3f to, Vector3f half, float sag, int color) {
            var out = buffers.getBuffer(RenderType.leash());
            var at = pose.last().pose();
            for (var way : sag > 0 ? List.of(half, new Vector3f(0, 0, half.x)) : List.of(half)) {
                for (int i = 0; i <= 12; i++) {
                    float t = i / 12f;
                    var p = new Vector3f(from).lerp(to, t).add(0, sag * 4 * t * (1 - t), 0);
                    out.addVertex(at, (p.x - way.x) / 16, (p.y - way.y) / 16, (p.z - way.z) / 16).setColor(color).setLight(light);
                    out.addVertex(at, (p.x + way.x) / 16, (p.y + way.y) / 16, (p.z + way.z) / 16).setColor(color).setLight(light);
                }
            }
        }
    }

    private Works() {}
}
