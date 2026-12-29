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
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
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
    private static final int SIZE = 36;
    /** Places in what Rust answers. */
    private static final int TIP = 10, FIXED = 13, FREE = 14, CAP = 17, PLUNGER = 18, SLIDE = 19, STRAIN = 20, LOOK = 21, SHOWN = 22,
            LEAN_BY = 24, TWIST_BY = 25, NOD = 26, STROKE = 27, ACROSS = 28, GROOVE = 29, CARRIED = 30, TURNED = 31, TURN = 32, HURT = 33,
            BODY_TURN = 34, GLIDE = 35;
    /** Seconds over which hands go back to what they did before, when work breaks off. */
    private static final float LET_GO = 0.45f;
    /** Pixels from the top of a person's model to the hips; HIPS in Rust. */
    private static final float HIPS = 12;
    /** SAW_TWIST in Rust: how far the trunk turns with a stroke. */
    private static final float SAW_TWIST = 0.09f;
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.45f, 0, 0), 0.5f), BONE = new DustParticleOptions(new Vector3f(0.85f, 0.8f, 0.68f), 0.35f);
    /** Size of a tool in the hand compared to its model, its pixels from tip to hand, and how far down a plunger goes. */
    private static final float TOOL = 0.85f, PRESSED = 4.3f, BAG = 0.65f, ROLL = 0.42f, MASK_SIZE = 1.5f;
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
    /** Blocks your eyes are above a cut, and short of it on someone else or on yourself, while you look down at the work. */
    private static final float ABOVE = 1.2f, SHORT = 0.3f, OWN_ABOVE = 1.05f, OWN_SHORT = 0.12f, BESIDE = 0.25f;
    /** The same for other work on someone who lies, and how far away from where you stand your eyes go at most: past that they are beyond your arms. */
    private static final float ABOVE_LAIN = 0.9f, BEYOND = 0.5f;
    /** How far down, in radians, a helper's head is drawn looking at who lies and at who stands: as in tuning.rs. */
    private static final float HEAD_DOWN = 0.6f, HEAD_LEVEL = 0.3f;
    /** Blocks your eyes go back to see your own arm. */
    private static final float BACK = 0.08f;
    /** Blocks the drawn body of a helper glides at most, half the depth of it, and how near it comes to who stands there. */
    private static final double GLIDES = 0.65, HALF_DEEP = 0.12, APART = 0.35;
    /** How much less than for a saw a limb is drawn out for other work. */
    private static final float DRAWN_OUT = 0.7f;
    /** How far you can still look away from the work, in degrees. */
    private static final float AROUND = 70;

    private static final class Work {
        final Actions.Working what;
        double since = Motion.clock, born = since;
        /** When it was broken off, or 0. */
        double broke;
        /** What came off and is in the other hand. */
        ItemStack limb = ItemStack.EMPTY;
        /** The last half stroke a saw has thrown dust for, and the place and the way across it in the world. */
        float stroke;
        Vec3 at;
        Vector3f across;
        /** What Rust said for the last picture, and where the work was in it, in pixels of the model. */
        final float[] now = new float[SIZE];
        final Vector3f site = new Vector3f(), out = new Vector3f(), along = new Vector3f();
        /** How the drawn body is turned and glided towards the site; the places above are as it then sees them. */
        final Matrix4f moved = new Matrix4f();
        /** The side of someone who lies that the work is on, chosen once so that it stays on their skin. */
        Spot face;
        boolean drawn;
        /** Where you looked when you began, so that the mouse still turns your view. */
        float yaw = Float.NaN, pitch;

        Work(Actions.Working what) {
            this.what = what;
        }

        float time(double clock) {
            float time = (float) (((broke > 0 ? broke : clock) - since) * 20 / what.ticks());
            // A saw waits in the flesh, and goes on stroking by the clock.
            if (what.held() && what.kind() == Actions.Kind.SAW) return Math.min(time, Actions.SAW_HELD);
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
            if (ALL.get(what.entity()) instanceof Work old && old.broke == 0) old.broke = Motion.clock;
            return;
        }
        var work = new Work(what);
        // The end of a step carries on from where the hands are.
        if (ALL.get(what.entity()) instanceof Work old && old.what.held() && !what.held()) {
            work.since = what.kind() == Actions.Kind.SAW ? Motion.clock - old.time(Motion.clock) * what.ticks() / 20.0 : old.since;
            work.born = old.born;
            work.yaw = old.yaw;
            work.pitch = old.pitch;
        }
        ALL.put(what.entity(), work);
    }

    static void holds(Actions.Held held) {
        if (ALL.get(held.entity()) instanceof Work work) work.limb = held.piece();
    }

    /** Puts a work {@code at} this share of its time, without a server; for the pictures of the self-test. */
    static void show(Actions.Working what, float at) {
        var work = new Work(what);
        work.since = work.born = work.since - at * what.ticks() / 20.0;
        ALL.put(what.entity(), work);
    }

    static void tick(Minecraft mc) {
        var own = mc.player == null ? null : ALL.get(mc.player.getId());
        // Listened to the end: what was found out stays known.
        if (own != null && own.what.kind() == Actions.Kind.EXAMINE && own.time(Motion.clock) >= 1 && mc.level.getEntity(own.what.target()) instanceof LivingEntity body) BodyScreen.examined(body);
        ALL.entrySet().removeIf(e -> e.getValue().time(Motion.clock) >= 1 || mc.level.getEntity(e.getKey()) == null
                || e.getValue().broke > 0 && Motion.clock - e.getValue().broke > LET_GO);
        ALL.values().forEach(w -> dust(mc, w));
    }

    /** With each stroke of a saw a little blood off the living, or bone dust once it is in the bone. */
    private static void dust(Minecraft mc, Work w) {
        float stroke = w.drawn ? w.now[STROKE] : 0;
        if (stroke == w.stroke || w.broke > 0 || w.at == null) return;
        w.stroke = stroke;
        if (stroke == 0 || !(mc.level.getEntity(w.what.target()) instanceof LivingEntity body)) return;
        var random = body.getRandom();
        boolean bone = stroke < 0, alive = body.isAlive();
        for (int i = 0; i < (bone ? alive ? 5 : 3 : alive ? 2 : 0); i++) {
            double dx = random.nextGaussian() * 0.04, dz = random.nextGaussian() * 0.04;
            mc.level.addParticle(bone && i < 3 ? BONE : BLOOD, w.at.x + dx, w.at.y + 0.03, w.at.z + dz, 0, 0, 0);
        }
    }

    /** How far a patient under a saw is pushed about, in blocks: with each stroke, and pulling away if they feel it. */
    static Vec3 shake(LivingEntity body) {
        float hurt = hurts(body);
        for (var w : ALL.values()) {
            // Away from whoever hurts them, and a tremble.
            if (hurt > 0 && w.what.kind() != Actions.Kind.SAW && w.what.target() == body.getId() && w.what.entity() != body.getId() && body.level().getEntity(w.what.entity()) instanceof Entity helper) {
                Vec3 away = body.position().subtract(helper.position()).multiply(1, 0, 1).normalize().scale(0.035 * hurt);
                return away.add(Mth.sin((float) Motion.now() * 46) * 0.006 * hurt, 0, 0);
            }
            if (w.what.kind() != Actions.Kind.SAW || w.what.target() != body.getId() || w.what.entity() == body.getId() || !w.drawn || w.across == null || w.broke > 0) continue;
            float stroke = w.now[STROKE], x = w.now[ACROSS];
            if (x == 0) return null;
            var moved = new Vector3f(w.across).mul(0.006f * x);
            if (body.isAlive() && !Vitals.out(body)) {
                // Tense and trembling all along, and every few strokes a try to get away.
                float time = (float) (Motion.now() * 20), pull = Math.abs(stroke) % 5 < 1 ? 1 : 0.25f;
                moved.add(Mth.sin(time * 2.3f) * 0.012f * pull, Mth.sin(time * 3.1f) * 0.006f, Mth.cos(time * 1.9f) * 0.02f * pull);
            }
            return new Vec3(moved);
        }
        return null;
    }

    static void clear() {
        ALL.clear();
    }

    /** How much the work on this body hurts it right now, 0 to 1: nothing for the dead, someone out or a numbed place. */
    private static float hurts(LivingEntity body) {
        float most = 0;
        for (var w : ALL.values()) {
            if (w.what.target() != body.getId() || !w.drawn || w.broke > 0 || w.what.kind() == Actions.Kind.SALVE || w.what.kind() == Actions.Kind.SAW) continue;
            if (body.isAlive() && !Vitals.out(body) && Vitals.get(body, w.what.region() + ".numb") < 0.5f) most = Math.max(most, w.now[HURT]);
        }
        return most;
    }

    /** Someone else who feels it draws the part that is worked on back a little. */
    static void flinch(LivingEntity body, HumanoidModel<?> m) {
        float hurt = hurts(body);
        if (hurt == 0) return;
        for (var w : ALL.values()) {
            if (w.what.target() != body.getId() || w.what.entity() == body.getId()) continue;
            var part = part(m, partOf(w.what.region()));
            part.xRot += hurt * (part == m.rightArm || part == m.leftArm ? 0.14f : part == m.head ? -0.1f : part == m.body ? -0.05f : 0.07f);
        }
    }

    private static Work of(Entity body) {
        return body == null ? null : ALL.get(body.getId());
    }

    static boolean busy(LivingEntity body) {
        var w = of(body);
        return w != null && w.broke == 0;
    }

    /** True while someone puts a tourniquet or a splint on this body, which then shows bit by bit. */
    static boolean treated(LivingEntity body) {
        for (var w : ALL.values()) if (w.what.target() == body.getId() && (w.what.kind() == Actions.Kind.TOURNIQUET || w.what.kind() == Actions.Kind.SPLINT || w.what.kind() == Actions.Kind.CAST)) return true;
        return false;
    }

    /** How far that work on this place is, 0 to 1, or -1 for none. */
    static float progress(LivingEntity body, Actions.Kind kind, String region) {
        for (var w : ALL.values()) {
            if (w.broke == 0 && w.what.target() == body.getId() && w.what.kind() == kind && w.what.region().equals(region)) return Mth.clamp(w.time(Motion.now()), 0, 1);
        }
        return -1;
    }

    // --- What the rest of the body does ------------------------------------------

    /** The animation under the work, or "". */
    /** A limb drawn out from the one who lies there, to get the saw to it: how far, how much it sags at the cut, and from where it is sawn. */
    record Pull(String part, float out, float sag, Vec3 helper) {}

    static Pull pulled(LivingEntity patient) {
        for (var w : ALL.values()) {
            if (w.what.target() != patient.getId() || own(w)) continue;
            var helper = patient.level().getEntity(w.what.entity());
            if (helper == null) continue;
            float time = w.time(Motion.now()), fade = fade(w);
            if (w.what.kind() != Actions.Kind.SAW) {
                String name = partOf(w.what.region());
                // For work on the head both arms are laid along the trunk, out of the way of the eyes.
                if (w.what.kind().work < 0 || name.equals("body")) continue;
                // Arms that are out of the way of the eyes are all the way out of it.
                return new Pull(name, (name.equals("head") ? 1 : DRAWN_OUT) * fade * smooth(time / 0.12f) * (1 - smooth((time - 0.86f) / 0.12f)), 0, helper.position());
            }
            // What is left goes back once the limb is off; the hand has closed on it before it is moved.
            float left = fade * (1 - smooth((time - Actions.SAW_OFF) / 0.12f));
            return new Pull(partOf(w.what.region()), smooth((time - 0.04f) / 0.11f) * left, smooth((time - 0.62f) / 0.08f) * left, helper.position());
        }
        return null;
    }

    private static float smooth(float x) {
        return (float) Mth.smoothstep(Mth.clamp(x, 0, 1));
    }

    private static float fade(Work w) {
        return w.broke == 0 ? 1 : 1 - smooth((float) (Motion.now() - w.broke) / LET_GO);
    }

    static String posture(LivingEntity body) {
        var w = of(body);
        if (w == null || w.broke > 0 || !Engine.Part.MOTION.ready()) return "";
        String region = w.what.region();
        if (w.what.kind().work < 0) return w.what.kind().name().toLowerCase(java.util.Locale.ROOT);
        if (w.what.kind() == Actions.Kind.SAW) {
            if (w.what.target() != w.what.entity()) return low(body.level().getEntity(w.what.target()), body) ? "saw_kneel" : "saw_stand";
            return region.contains("arm") ? "saw_stand" : "saw_self";
        }
        if (w.what.target() != w.what.entity()) {
            // Kneel for legs and for whoever is low; stand for the rest.
            var on = body.level().getEntity(w.what.target());
            boolean legs = region.contains("thigh") || region.contains("shin");
            return low(on, body) || legs && !raised(on, body) ? "treat_leg" : "treat_other";
        }
        if (region.contains("arm")) return "treat_arm";
        return region.contains("thigh") || region.contains("shin") ? "treat_leg" : "treat_body";
    }

    /** On a table, or on a stretcher that is being carried: about waist high. */
    private static boolean raised(Entity target, LivingEntity helper) {
        return target instanceof LivingEntity on && (OperatingTable.under(on) || Stretcher.carrying(on) instanceof Stretcher s && s.getY() > helper.getY() + 0.4);
    }

    /** Whoever has to be helped lies there, or is no bigger than a sheep. */
    private static boolean low(Entity target, LivingEntity helper) {
        if (raised(target, helper)) return false;
        return target instanceof LivingEntity body && (Ragdolls.of(body) != null || Vitals.down(body) || body.getBbHeight() < 0.75f * helper.getBbHeight());
    }

    static boolean mirrored(LivingEntity body) {
        var w = of(body);
        if (w == null) return false;
        String posture = posture(body);
        boolean leg = (posture.equals("treat_leg") || posture.equals("saw_self")) && w.what.target() == w.what.entity();
        return leg ? w.what.region().startsWith("left_") : w.what.left();
    }

    /** How hard someone strains right now, holding their breath: 0 to 1. */
    static float strain(LivingEntity body) {
        var w = of(body);
        return Math.max(w == null || !w.drawn ? 0 : w.now[STRAIN], 0.6f * hurts(body));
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
            // Someone who lies has the work on the side that faces up and the helper, where it can be seen.
            if (arrow == null && lies != null && w.what.kind() != Actions.Kind.SAW && w.what.kind() != Actions.Kind.MASK && Marks.USUAL.contains(w.what.region())) {
                if (w.face == null) w.face = facing(w.what.region(), target, spot, lies, from, partial);
                spot = w.face;
                size[0] = spot.thick;
                size[1] = spot.wide;
            }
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

    /** The usual spot moved to the side of its part that is seen best; to a real wound if that one can be seen. */
    private static Spot facing(String region, LivingEntity target, Spot usual, Ragdoll lies, Vec3 from, float partial) {
        var on = lies.on(usual.part, usual.at.y, from, partial);
        if (on == null) return usual;
        float[] box = Blood.BOXES.get(usual.part);
        float middle = box[0] + box[3] / 2, halfX = box[3] / 2, halfZ = box[5] / 2;
        // Where it is seen from: above, and from the side of the helper, who is at the origin.
        var want = on.transformPosition(new Vector3f(middle, usual.at.y, 0)).mul(-1, 0, -1);
        want.normalize().mul(0.8f).add(0, 1, 0);
        var mark = Marks.of(target).stream().filter(m -> m.region().equals(region) && m.peak() > 0 && m.kind() > 0).findFirst().orElse(null);
        if (mark != null) {
            var wound = Blood.onPart(mark, usual.part);
            if (on.transformDirection(new Vector3f(wound[1])).normalize().dot(want) > 0.4f) {
                float thick = wound[1].x != 0 ? halfX : halfZ;
                return new Spot(usual.part, wound[0], wound[1], usual.along, thick, wound[1].x != 0 ? halfZ : halfX);
            }
        }
        var best = usual;
        float most = -Float.MAX_VALUE;
        for (var out : new Vector3f[] {new Vector3f(0, 0, -1), new Vector3f(0, 0, 1), new Vector3f(-1, 0, 0), new Vector3f(1, 0, 0)}) {
            float seen = on.transformDirection(new Vector3f(out)).normalize().dot(want);
            if (seen <= most) continue;
            most = seen;
            var at = new Vector3f(middle + out.x * halfX, usual.at.y, out.z * halfZ);
            best = new Spot(usual.part, at, out, usual.along, out.x != 0 ? halfX : halfZ, out.x != 0 ? halfZ : halfX);
        }
        return best;
    }

    /** How far the drawn body of a helper can glide towards the site without being in a block or in who stands there, in its pixels. */
    private static float room(Work w, LivingEntity body, Vector3f site, float partial) {
        var target = body.level().getEntity(w.what.target());
        if (w.what.target() == w.what.entity() || !(target instanceof LivingEntity patient)) return 0;
        Vec3 at = body.getPosition(partial);
        var toward = world(body, at, partial).transformDirection(new Vector3f(site.x, 0, site.z));
        Vec3 way = new Vec3(toward.x, 0, toward.z).normalize();
        double most = lies(w, body) ? GLIDES
                : Math.min(GLIDES, patient.getPosition(partial).subtract(at).horizontalDistance() - APART);
        double free = 0;
        for (double d = 0.05; d <= most + 1e-6; d += 0.05) {
            Vec3 p = at.add(way.scale(d));
            // Knees to chest; the feet may stay under a table's edge.
            if (!body.level().noCollision(body, new AABB(p.x - HALF_DEEP, p.y + 0.2, p.z - HALF_DEEP, p.x + HALF_DEEP, p.y + 1.2, p.z + HALF_DEEP))) break;
            free = d;
        }
        return (float) (free / (PERSON * body.getScale()));
    }

    private static boolean lies(Work w, LivingEntity body) {
        return body.level().getEntity(w.what.target()) instanceof LivingEntity patient && (Ragdolls.of(patient) != null || raised(patient, body));
    }

    /** The whole drawn body of a helper, turned to the site and nearer to it. Its real place stays. */
    static void move(LivingEntity body, PoseStack pose) {
        var w = of(body);
        if (w == null || !w.drawn || !Engine.Part.MOTION.ready()) return;
        float fade = fade(w);
        pose.mulPose(Axis.YP.rotation(w.now[BODY_TURN] * fade));
        pose.translate(0, 0, -w.now[GLIDE] * fade / 16);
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
        w.out.set(place[1]);
        w.along.set(place[2]);
        float time = Mth.clamp(w.time(Motion.now()), 0, 1);
        w.moved.identity();
        if (w.what.kind().work < 0) {
            // The animation has the arms; only your eyes follow them.
            w.now[LOOK] = w.what.kind() == Actions.Kind.WASH ? 0 : Mth.clamp(Math.min(time, 1 - time) * 12, 0, 1);
            w.drawn = true;
            return;
        }
        boolean other = !Vitals.armLost(body, w.what.left() ? HumanoidArm.RIGHT : HumanoidArm.LEFT);
        boolean onIt = w.what.target() == w.what.entity() && w.what.region().startsWith(w.what.left() ? "right_" : "left_") && w.what.region().contains("arm");
        boolean saw = w.what.kind() == Actions.Kind.SAW;
        // Someone else is not lowered with you when you kneel.
        if (w.what.target() != w.what.entity()) {
            lowered(body, place[0], partial);
            w.site.set(place[0]);
        }
        var lay = saw ? layPlace(w, body, partial) : new Vector3f();
        var in = BUFFER.asFloatBuffer();
        // A saw's strokes go by the clock, also while its work waits.
        float seconds = saw ? (float) ((w.broke > 0 ? w.broke : Motion.now()) - w.born) : time * w.what.ticks() / 20f;
        in.put(new float[] {w.what.kind().work, time, seconds, w.what.left() ? 1 : 0, !other ? -1 : onIt ? 0 : 1});
        for (var v : place) in.put(v.x).put(v.y).put(v.z);
        in.put(m.rightArm.x).put(m.rightArm.y).put(m.rightArm.z).put(m.leftArm.x).put(m.leftArm.y).put(m.leftArm.z);
        in.put(w.what.depth() * 16).put(size[0]).put(size[1]).put(w.what.target() == w.what.entity() ? 1 : 0);
        in.put(Math.floorMod(w.what.entity(), 4093)).put(lay.x).put(lay.y).put(lay.z).put(room(w, body, place[0], partial)).put(lies(w, body) ? 1 : 0);
        int written = NativeEngine.motionWork(BUFFER);
        if (written != SIZE) {
            Engine.Part.MOTION.failed(written);
            return;
        }
        BUFFER.asFloatBuffer().get(w.now);
        w.drawn = true;
        float fade = fade(w);
        float lean = w.now[LEAN_BY] * fade, twist = w.now[TWIST_BY] * fade;
        w.moved.rotationY(w.now[BODY_TURN] * fade).translate(0, 0, -w.now[GLIDE] * fade);
        var back = w.moved.invert(new Matrix4f());
        back.transformPosition(w.site);
        back.transformDirection(w.out);
        back.transformDirection(w.along);
        // The head keeps looking where it did, as far as a neck goes.
        m.head.yRot = Mth.clamp(m.head.yRot - w.now[BODY_TURN] * fade, -1, 1);
        for (var p : new ModelPart[] {m.body, m.head, m.rightArm, m.leftArm}) rock(p, lean, twist);
        // The neck bends back against the lean, or the face would be on the work.
        m.head.xRot += w.now[NOD] * fade - 0.5f * lean;
        m.head.yRot += w.now[TURN] * fade;
        // Looking steeply down would put the face into who is helped; Rust leaves room for this much.
        if (w.what.target() != w.what.entity() && !saw) {
            float down = m.head.xRot - (lies(w, body) ? HEAD_DOWN + 0.5f * lean : HEAD_LEVEL);
            if (down > 0) m.head.xRot -= down * fade * smooth(Math.min(time, 1 - time) * 8);
        }
        // Your own head jerks back when it is you who is hurt.
        if (own(w)) m.head.xRot -= 0.14f * hurts(body) * fade;
        if (saw) {
            var there = world(body, Vec3.ZERO, partial);
            w.at = new Vec3(there.transformPosition(new Vector3f(place[0])));
            if (body instanceof AbstractClientPlayer player) w.at = w.at.add(0, Reactions.offset(player, "body", dev.kosmx.playerAnim.api.TransformType.POSITION, partial).getY(), 0);
            w.across = there.transformDirection(new Vector3f(place[2]).cross(place[1])).normalize();
            // The weight goes from foot to foot with the strokes.
            if (posture(body).equals("saw_stand")) {
                float sway = Mth.clamp(twist / SAW_TWIST, -1, 1);
                m.rightLeg.xRot += 0.08f * sway;
                m.leftLeg.xRot -= 0.08f * sway;
                PartPoser.bend(m.rightLeg, PartPoser.bendOf(m.rightLeg) + 0.22f * Math.max(sway, 0));
                PartPoser.bend(m.leftLeg, PartPoser.bendOf(m.leftLeg) + 0.22f * Math.max(-sway, 0));
            }
        }
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? m.rightArm : m.leftArm;
            float much = w.now[i * 5] * fade;
            arm.xRot = Mth.lerp(much, arm.xRot, w.now[i * 5 + 1]);
            arm.yRot = Mth.lerp(much, arm.yRot, w.now[i * 5 + 2]);
            arm.zRot = Mth.lerp(much, arm.zRot, w.now[i * 5 + 3]);
            PartPoser.bend(arm, Mth.lerp(much, PartPoser.bendOf(arm), -w.now[i * 5 + 4]));
        }
    }

    /** A part of the upper body leans and turns about the hips; rocked() in Rust does the same to the shoulders. */
    private static void rock(ModelPart p, float lean, float twist) {
        float y = p.y - HIPS, z = p.z, up = y * Mth.cos(lean) - z * Mth.sin(lean), on = y * Mth.sin(lean) + z * Mth.cos(lean), x = p.x;
        p.x = x * Mth.cos(twist) + on * Mth.sin(twist);
        p.z = on * Mth.cos(twist) - x * Mth.sin(twist);
        p.y = up + HIPS;
        p.xRot += lean;
        p.yRot += twist;
    }

    /** Kneeling lowers the whole model, which the place of someone else in it does not know. */
    private static void lowered(LivingEntity body, Vector3f place, float partial) {
        if (body instanceof AbstractClientPlayer player) place.y += Reactions.offset(player, "body", dev.kosmx.playerAnim.api.TransformType.POSITION, partial).getY() / PERSON / body.getScale();
    }

    /** Where the hand puts down what it sawed off, in the pixels of the model: beside the patient, or off a corpse to the hip. */
    private static Vector3f layPlace(Work w, LivingEntity body, float partial) {
        float side = w.what.left() ? -1 : 1;
        var target = body.level().getEntity(w.what.target());
        if (!(target instanceof LivingEntity patient) || !patient.isAlive()) return new Vector3f(side * 5.5f, 12, -1.5f);
        Vec3 from = body.getPosition(partial), at = Actions.laySpot(body, patient, w.what.left()).subtract(from);
        var place = world(body, from, partial).invert().transformPosition(at.toVector3f());
        lowered(body, place, partial);
        return place;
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
            // Further over your own chest to your leg, and back a little from your own arm.
            float ahead = leg ? LEAN * (1 + much) : w.what.region().contains("arm") && w.what.kind() != Actions.Kind.SAW ? -BACK * much : LEAN * much;
            eyes = eyes.add(forward.scale(ahead)).add(0, leg ? RAISE * much : 0, 0);
        }
        // The eyes go along with the body that glided nearer.
        var glid = new Vec3(world(body, eyes, partial).transformDirection(w.moved.transformPosition(new Vector3f())));
        eyes = eyes.add(glid);
        boolean saw = w.what.kind() == Actions.Kind.SAW;
        Vec3 way = new Vec3(world(body, eyes, partial).mul(w.moved).transformPosition(new Vector3f(w.site)));
        // Sitting down to reach your own leg lowers the whole model, which the place in it does not know.
        if (body instanceof AbstractClientPlayer player) {
            way = way.add(0, Reactions.offset(player, "body", dev.kosmx.playerAnim.api.TransformType.POSITION, partial).getY(), 0);
            // Your own body is also bent as a whole by the posture, and the place with it.
            if (own(w) && !saw) way = bent(player, way.add(eyes).subtract(body.getPosition(partial)), partial).add(body.getPosition(partial)).subtract(eyes);
        }
        // A saw is watched from above the cut, and so is whatever is done to someone who lies, as far as camera effects are on.
        boolean lies = !own(w) && body.level().getEntity(w.what.target()) instanceof LivingEntity on && (OperatingTable.under(on) || low(on, body));
        if (saw || lies) {
            Vec3 flat = new Vec3(way.x, 0, way.z).normalize();
            // A mask is looked at from higher up, or the face it goes on is seen from the crown.
            Vec3 to = way.add(0, !saw ? w.what.kind() == Actions.Kind.MASK ? ABOVE : ABOVE_LAIN : own(w) ? OWN_ABOVE : ABOVE, 0).subtract(flat.scale(own(w) ? OWN_SHORT : SHORT));
            if (own(w)) {
                // Your other forearm comes over the cut: look in from the side of the tool.
                to = to.add(new Vec3(flat.z, 0, -flat.x).scale(w.what.left() ? -BESIDE : BESIDE));
            }
            Vec3 away = eyes.add(to).subtract(body.getPosition(partial)).subtract(glid).multiply(1, 0, 1);
            if (away.length() > BEYOND) to = to.subtract(away.scale(1 - BEYOND / away.length()));
            to = to.scale(w.now[LOOK] * fade(w) * Minecraft.getInstance().options.damageTiltStrength().get());
            eyes = eyes.add(to);
            way = way.subtract(to);
        }
        float much = w.now[LOOK] * fade(w), facing = (float) Math.toRadians(Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot));
        // Nobody turns around to look at their own belly.
        Vec3 ahead = own(w) ? way.add(-Math.sin(facing) * 2 * LEAN, 0, Math.cos(facing) * 2 * LEAN) : way;
        float yaw = (float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z)), pitch = (float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance()));
        // Only the mouse turns the view away: what an animation does to your head would pull it off the work. Your own
        // arm and a saw are watched with that nod, which brings them to the middle.
        boolean nods = saw || own(w) && w.what.region().contains("arm");
        float lookYaw = nods ? angles.x : body.getViewYRot(partial), lookPitch = nods ? angles.y : body.getViewXRot(partial);
        if (Float.isNaN(w.yaw)) {
            w.yaw = lookYaw;
            w.pitch = lookPitch;
        }
        float turned = Mth.clamp(Mth.wrapDegrees(lookYaw - w.yaw), -AROUND, AROUND), tipped = Mth.clamp(lookPitch - w.pitch, -AROUND, AROUND);
        angles.x += (Mth.wrapDegrees(yaw - angles.x) + turned) * much;
        angles.y += (Math.min(pitch, STEEP) + tipped - angles.y) * much;
        angles.y = Mth.clamp(angles.y, -STEEP, STEEP);
        return eyes;
    }

    /** A place above your feet after the keyframes have turned your whole body, as the animation library does when it draws. */
    private static Vec3 bent(AbstractClientPlayer player, Vec3 at, float partial) {
        var turn = Reactions.offset(player, "body", dev.kosmx.playerAnim.api.TransformType.ROTATION, partial);
        float facing = (float) Math.toRadians(180 - Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot));
        var p = at.toVector3f().rotateY(-facing).sub(0, 0.7f, 0);
        return new Vec3(p.rotateX(turn.getX()).rotateY(turn.getY()).rotateZ(turn.getZ()).add(0, 0.7f, 0).rotateY(facing));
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
        // Looking at your own leg, your chest would be in the way.
        if (w.what.kind() != Actions.Kind.SAW && (region.contains("thigh") || region.contains("shin"))) return List.of(m.leftLeg, m.leftPants, m.rightLeg, m.rightPants);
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
        if (w == null || !w.drawn || !hides(player) || w.now[SHOWN] != 1 && !((w.what.kind() == Actions.Kind.SPLINT || w.what.kind() == Actions.Kind.CAST || w.what.kind().prosthetic()
                || w.what.kind() == Actions.Kind.TOURNIQUET || w.what.kind() == Actions.Kind.UNTIE) && w.now[SHOWN] == 2)) return;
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
            // Once the strap is round the limb, the hand has its rod.
            if ((w.what.kind() == Actions.Kind.TOURNIQUET || w.what.kind() == Actions.Kind.UNTIE) && w.now[SHOWN] == 2) {
                rod(hand(w.what.left()));
                return;
            }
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
                // The roll goes over to the other hand on the far side.
                bandage(new Vector3f(hand).lerp(hand(!w.what.left()).sub(0, LIFT, 0), w.now[FIXED]), free, pressed);
                return;
            }
            boolean bag = w.what.kind().work == 4;
            var tip = new Vector3f(hand).add(new Vector3f(free).mul(REACH)).lerp(read(TIP), w.now[FIXED]);
            if (w.what.kind() == Actions.Kind.SAW) {
                saw(hand, tip);
                return;
            }
            var way = bag ? free : new Vector3f(tip).sub(hand).normalize();
            if (bag) {
                hang(hand, name, pressed);
                part(name + "_needle", tip, way, TOOL, 0, 1, 1);
                ribbon(new Vector3f(hand).add(0, 13.6f * BAG, 0), new Vector3f(tip).sub(new Vector3f(way).mul(4.4f * TOOL)), new Vector3f(0.35f, 0, 0), 2.5f, name.equals("blood_bag") ? 0xFF6B0B0E : 0xFFD8E8F0);
                return;
            }
            // A mask lies on the face, whichever way the hand comes, and clear of a snout.
            if (w.what.kind() == Actions.Kind.MASK) part(name + "_body", new Vector3f(tip).add(new Vector3f(w.out).mul(w.now[FIXED])), way.lerp(free, w.now[FIXED]).normalize(), MASK_SIZE, 0, 1, 1);
            else part(name + "_body", tip, way, TOOL, 0, 1, 1);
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

        /** In the hand that circles over the strap, lying outwards from it, so it turns with the hand. */
        private void rod(Vector3f hand) {
            var way = new Vector3f(hand).sub(w.site);
            way.sub(new Vector3f(w.out).mul(way.dot(w.out))).normalize();
            // Over the fist that holds it, or the fist would hide it; both ends stick out.
            var middle = new Vector3f(hand).add(new Vector3f(w.out).mul(2.4f));
            var end = new Vector3f(way).mul(3.6f);
            var side = way.cross(w.out, new Vector3f()).mul(0.35f);
            for (var half : List.of(side, new Vector3f(w.out).mul(0.35f))) ribbon(new Vector3f(middle).sub(end), new Vector3f(middle).add(end), half, 0, 0xFFAEB3BB);
        }

        /** The blade lies along its stroke, whichever way the limb lies; a groove under it, and what came off in the other hand. */
        private void saw(Vector3f hand, Vector3f tip) {
            var up = new Vector3f(hand).sub(tip).normalize();
            var across = w.along.cross(w.out, new Vector3f());
            across.sub(new Vector3f(up).mul(across.dot(up))).normalize();
            pose.pushPose();
            pose.translate(tip.x / 16, tip.y / 16, tip.z / 16);
            // The model has its blade along x and its handle up y.
            pose.mulPose(new Quaternionf().setFromNormalized(new org.joml.Matrix3f(across, up, across.cross(up, new Vector3f()))));
            pose.scale(TOOL, TOOL, TOOL);
            pose.translate(-0.5, 0, -0.5);
            model("bone_saw_body");
            pose.popPose();
            float deep = w.now[GROOVE];
            if (deep > 0.02f) {
                // Across the skin and down both sides of the limb, wider as it gets deeper.
                var side = w.along.cross(w.out, new Vector3f()).mul(2.1f);
                var skin = new Vector3f(w.site).add(new Vector3f(w.out).mul(0.06f));
                var half = new Vector3f(w.along).mul(0.1f + 0.4f * deep);
                Vector3f near = new Vector3f(skin).sub(side), far = new Vector3f(skin).add(side), down = new Vector3f(w.out).mul(-4 * deep);
                ribbon(near, far, half, 0, 0xFF3A0204);
                ribbon(near, new Vector3f(near).add(down), half, 0, 0xFF4A0608);
                ribbon(far, new Vector3f(far).add(down), half, 0, 0xFF4A0608);
            }
            if (w.now[CARRIED] == 0 || w.limb.isEmpty()) return;
            // It leaves the body as it sat there and turns to lie flat on the way.
            var way = new Vector3f(w.along).lerp(new Vector3f(w.what.left() ? 1 : -1, 0, 0), w.now[TURNED]).normalize();
            var held = hand(!w.what.left());
            pose.pushPose();
            pose.translate(held.x / 16, held.y / 16, held.z / 16);
            pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way));
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            pose.scale(1 / 0.9375f, 1 / 0.9375f, 1 / 0.9375f);
            Minecraft.getInstance().getItemRenderer().renderStatic(w.limb, net.minecraft.world.item.ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, player.level(), 0);
            pose.popPose();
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
            // Its flat ends lie along the limb, and the strip runs from it to the skin.
            var axle = along.cross(w.out, new Vector3f());
            if (axle.lengthSquared() < 1e-4f) axle.set(1, 0, 0);
            pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), axle.normalize()));
            pose.scale(wide, ROLL, wide);
            pose.translate(-0.5, -0.5, -0.5);
            model("bandage_body");
            pose.popPose();
            if (hand.distance(w.site) < 9) ribbon(hand, w.site, new Vector3f(along).mul(0.9f), 0, 0xFFE4DDCD);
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
