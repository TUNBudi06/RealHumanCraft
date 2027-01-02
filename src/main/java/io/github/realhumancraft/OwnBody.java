package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * First person is a camera at the eyes of your own model. The model is drawn once, by the same code as everyone else's;
 * only its head is left out, and its arms are raised to where your hands belong.
 */
public final class OwnBody {
    /** Mods that draw your body in first person themselves. */
    private static final boolean OTHERS = ModList.get().isLoaded("firstperson") || ModList.get().isLoaded("realcamera");
    /** Eyes in the pixels of the head, whose cube ends 4 ahead of the neck. */
    private static final float EYE_UP = 4, EYE_AHEAD = 4.2f;
    /** Pixels the camera draws back while the arms fight. */
    private static final float FIGHT_BACK = 5.5f;
    private static final float WALL_BACK = 8;
    /** Seconds in which the calm head catches up with the moving one, and how far the crosshair's ray may move. */
    private static final double CALM = 0.15, ASIDE = 0.6;
    /** Right, up and ahead of the eyes. */
    private static final Vector3f SHOULDER = new Vector3f(0.38f, -0.5f, 0.12f);
    /** The field of view Minecraft draws hands with. */
    private static final float HAND_FOV = 70;
    /** Looking down: how far the body comes forward, in blocks, and the trunk goes back again, in pixels. */
    private static final float FORWARD = 0.55f, TRUNK = 6.5f;
    private static final Vector3f[] anchors = {new Vector3f(0.56f, -0.52f, -0.72f), new Vector3f(-0.56f, -0.52f, -0.72f)};
    private static final boolean[] carried = new boolean[2];
    /** How often your body was drawn and how many hands of Minecraft, in this picture and in the last whole one. */
    private static int drawing, handing;
    static int drawn, hands;
    private static boolean headless;
    /** Where the neck and the eyes were when the body was drawn last, from the feet. */
    private static Vec3 neck, eyes, calm;
    private static double calmAt;
    private static Vec3 aside = Vec3.ZERO;
    private static final ByteBuffer REACH = Engine.buffer(4);

    static boolean on() {
        return ClientConfig.FIRST_PERSON_BODY.get() && !OTHERS;
    }

    /** Whether the world is drawn with your body although the camera is yours. */
    public static boolean shown() {
        var mc = Minecraft.getInstance();
        return on() && mc.player != null && mc.getCameraEntity() == mc.player && !mc.player.isSpectator() && !mc.player.isScoping();
    }

    /** Whether the camera goes where your head is. Work is watched from where Minecraft has your eyes, which shows more of it. */
    static boolean atHead(Entity entity) {
        return shown() && !(entity instanceof LocalPlayer player && Works.over(player));
    }

    /** Your body around your own camera: no flames or boxes of it belong in the view. */
    public static boolean around(Entity entity) {
        var mc = Minecraft.getInstance();
        return entity == mc.player && Motion.drawingWorld && shown() && mc.options.getCameraType().isFirstPerson();
    }

    /** A new picture of the world begins. */
    static void picture() {
        drawn = drawing;
        hands = handing;
        drawing = handing = 0;
        carried[0] = carried[1] = false;
        PerfLog.ownBody(drawn, hands);
    }

    static void hand() {
        handing++;
    }

    /** After every animation, before the model is drawn. */
    public static void after(LivingEntity body, Object model, PoseStack pose, float partial) {
        var mc = Minecraft.getInstance();
        if (body != mc.player || !Motion.drawingWorld || PartPoser.capturing() || shadows()) return;
        drawing++;
        if (!on() || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != mc.player || GhostView.floats() || !(model instanceof PlayerModel<?> m)) return;
        var player = mc.player;
        boolean ragdoll = PartPoser.drawingRagdoll();
        if (!ragdoll) {
            var camera = mc.gameRenderer.getMainCamera().getPosition();
            var feet = player.getPosition(partial).subtract(camera);
            pose.pushPose();
            // Looking down, the eyes do not sink on with the head, or they would be in the chest.
            float nod = m.head.xRot;
            m.head.xRot = Posture.move(player) == Posture.PINNED ? 0 : Math.min(nod, 0);
            // A posture that leans the head out of the other one's takes the eyes along.
            float x = m.head.x, y = m.head.y, z = m.head.z;
            var shift = FightingView.lean(player);
            m.head.x += shift[0];
            m.head.y += shift[1];
            m.head.z += shift[2];
            m.head.translateAndRotate(pose);
            m.head.setPos(x, y, z);
            m.head.xRot = nod;
            var at = pose.last().pose();
            neck = new Vec3(at.transformPosition(new Vector3f())).subtract(feet);
            // Fighting, the camera draws back behind the eyes, or what is wound up beside you could never be seen.
            // Wrestling, behind the eyes is the floor or whoever is there.
            float back = FightingView.kicks(player) || Posture.move(player) >= Posture.ASTRIDE ? 0 : FIGHT_BACK * FightingView.weight(player);
            // Against a wall the eyes would be in it, and the hands on the rim out of sight.
            back += WALL_BACK * PerchView.against(player, partial);
            eyes = new Vec3(at.transformPosition(new Vector3f(0, -EYE_UP / 16, (back - EYE_AHEAD) / 16))).subtract(feet);
            pose.popPose();
        }
        // Without size, whatever sits on the head is gone with it: hat, helmet, a pumpkin, its wounds.
        headless = true;
        size(m, 0);
        if (ragdoll) return;
        // At work the eyes are over the middle of the chest, so the trunk steps back to show the job.
        if (Works.over(player)) {
            trunk = m.body.z;
            m.body.z += 8;
            m.jacket.z = m.body.z;
        }
        // The body goes a little out of the way of the eyes; this moves it, not them.
        float low = Motion.crawling(player, partial), busy = Works.over(player) ? 1 : Motion.holding(player, partial);
        // The eyes are over the chest, which would hide the rest. Looking down, the legs come forward and the trunk
        // stays back, so that you see yourself as you would by leaning your head out.
        float down = player.isPassenger() || player.isVisuallySwimming() || player.isSleeping() || PerchView.holds(player) || Works.over(player) || FightingView.holds(player) && !FightingView.kicks(player) ? 0
                : Mth.clamp((player.getViewXRot(partial) - 20) / 25, 0, 1) * (1 - low);
        if (down > 0) {
            if (Float.isNaN(trunk)) trunk = m.body.z;
            m.body.z += TRUNK * down;
            m.jacket.z = m.body.z;
        }
        pose.translate(0, 0.05f * busy - 0.1f * low, 0.05f * busy - 0.16f * low - FORWARD * down);
        // Arms that only hang go back too, or their shoulders would be all you see, with the hands a little ahead.
        for (var arm : new ModelPart[] {m.rightArm, m.leftArm}) {
            arm.x += (arm == m.rightArm ? -1 : 1) * down;
            arm.z += 5 * down;
            arm.xRot -= 0.35f * down;
        }
        // On the belly the forearms are put a little ahead, where they can be seen low in the view.
        if (low > 0 && !player.isUsingItem()) for (var arm : new ModelPart[] {m.rightArm, m.leftArm}) {
            arm.y -= 7 * low;
            arm.z += 2.5f * low;
            arm.x += (arm == m.rightArm ? -1.5f : 1.5f) * low;
        }
        // Your own chest would hide the foot that kicks, or what you pull out of whoever lies there.
        // Bent right over someone, the chest would be all you see.
        // On a wall the chest is against the eyes, and sitting it hides the legs.
        if (PerchView.holds(player) && (!Perch.sitting(player) || player.getViewXRot(partial) > 30) || FightingView.kicks(player) || Posture.move(player) >= Posture.TYING || Works.over(player) && !Works.hides(player)) for (var part : new ModelPart[] {m.body, m.jacket}) part.xScale = part.yScale = part.zScale = 0;
        // Digging down, the chest, and at your feet the legs, would be over the block you mine; they make way for it.
        if (digsDown(player, partial)) {
            for (var part : new ModelPart[] {m.body, m.jacket}) part.xScale = part.yScale = part.zScale = 0;
            if (player.getViewXRot(partial) > 70) for (var part : new ModelPart[] {m.rightLeg, m.leftLeg, m.rightPants, m.leftPants}) part.xScale = part.yScale = part.zScale = 0;
        }
        hold(player, m, pose, partial);
        for (var pair : new ModelPart[][] {{m.rightSleeve, m.rightArm}, {m.leftSleeve, m.leftArm}}) {
            pair[0].copyFrom(pair[1]);
            PartPoser.bend(pair[0], PartPoser.bendOf(pair[1]));
        }
    }

    private static float trunk = Float.NaN;

    /** Looking steeply down at a block no higher than your feet, as when mining down. */
    static boolean digsDown(net.minecraft.world.entity.player.Player player, float partial) {
        if (player.getViewXRot(partial) < 50 || player.isSleeping() || player.isVisuallySwimming() || Motion.crawling(player, partial) > 0.5f) return false;
        var hit = net.minecraft.client.Minecraft.getInstance().hitResult;
        return hit instanceof net.minecraft.world.phys.BlockHitResult block && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && block.getBlockPos().getY() < player.getY() + 0.5;
    }

    /** All players share the model, so the head comes back at once. */
    public static void done(Object model) {
        if (headless && model instanceof PlayerModel<?> m) {
            size(m, 1);
            m.body.xScale = m.body.yScale = m.body.zScale = m.jacket.xScale = m.jacket.yScale = m.jacket.zScale = 1;
            for (var part : new ModelPart[] {m.rightLeg, m.leftLeg, m.rightPants, m.leftPants}) part.xScale = part.yScale = part.zScale = 1;
        }
        if (!Float.isNaN(trunk) && model instanceof PlayerModel<?> m) m.jacket.z = m.body.z = trunk;
        trunk = Float.NaN;
        headless = false;
    }

    private static void size(PlayerModel<?> m, float size) {
        for (var part : new ModelPart[] {m.head, m.hat}) part.xScale = part.yScale = part.zScale = size;
    }

    /** The camera: at the eyes of the head as it was drawn last, never behind a wall. */
    public static Vec3 eyes(Entity entity, float partial, Vec3 camera) {
        if (neck == null || entity != Minecraft.getInstance().player || !atHead(entity)) return camera;
        double now = Motion.now();
        double step = 1 - Math.exp(-Math.max(0, now - calmAt) / CALM);
        calm = calm == null || calm.distanceToSqr(neck) > 1 ? neck : calm.lerp(neck, step);
        calmAt = now;
        float effects = ClientConfig.EFFECTS.get() / 100f;
        var to = entity.getPosition(partial).add(calm.lerp(neck, effects)).add(eyes.subtract(neck));
        // A head on a stretcher is propped up, to see over the chest.
        if (entity.getVehicle() instanceof Stretcher) to = to.add(0, 0.18, 0);
        // Pulled back toward Minecraft's own eyes, as its third person camera is.
        double far = 1, length = to.distanceTo(camera);
        for (int i = 0; i < 8 && length > 1e-3; i++) {
            var off = new Vec3((i & 1) * 0.16 - 0.08, (i >> 1 & 1) * 0.16 - 0.08, (i >> 2 & 1) * 0.16 - 0.08);
            var from = camera.add(off);
            var hit = entity.level().clip(new ClipContext(from, to.add(off), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) far = Math.min(far, hit.getLocation().distanceTo(from) / length);
        }
        return camera.lerp(to, far);
    }

    /** How far the camera sits beside the look from your eyes; what the crosshair is on is looked for from there. */
    public static void aim(Entity entity, float partial, Vec3 camera) {
        aside = Vec3.ZERO;
        if (entity != Minecraft.getInstance().player || !shown()) return;
        var off = camera.subtract(entity.getEyePosition(partial));
        var view = entity.getViewVector(partial);
        off = off.subtract(view.scale(off.dot(view)));
        if (off.lengthSqr() < ASIDE * ASIDE) aside = off;
    }

    /** Where your own look starts, for picking only: the server keeps your eye height and reach. */
    public static Vec3 sight(Entity entity, Vec3 eye) {
        var mc = Minecraft.getInstance();
        return entity instanceof LocalPlayer && entity == mc.player && mc.options.getCameraType().isFirstPerson() && shown() ? eye.add(aside) : eye;
    }

    // --- Hands ---------------------------------------------------------------

    /** Puts the arms where your hands belong in your view; whatever else an arm does is left alone. */
    private static void hold(LocalPlayer player, PlayerModel<?> m, PoseStack pose, float partial) {
        if (!Engine.Part.MOTION.ready() || Works.over(player) || player.isSleeping() || Reactions.low(player) || player.isVisuallyCrawling() && !player.isVisuallySwimming()) return;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Matrix4f back = pose.last().pose().invert(new Matrix4f());
        float pitch = player.getViewXRot(partial);
        float zoom = (float) (Math.tan(Math.toRadians(Minecraft.getInstance().options.fov().get() / 2.0)) / Math.tan(Math.toRadians(HAND_FOV / 2)));
        boolean bow = m.rightArmPose == HumanoidModel.ArmPose.BOW_AND_ARROW || m.leftArmPose == HumanoidModel.ArmPose.BOW_AND_ARROW;
        boolean crossbow = aimed(m, HumanoidModel.ArmPose.CROSSBOW_CHARGE) || aimed(m, HumanoidModel.ArmPose.CROSSBOW_HOLD);
        // Fighting arms are where the blade is.
        if (FightingView.holds(player) || PerchView.holds(player)) return;
        for (int i = 0; i < 2; i++) {
            var side = i == 0 ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
            // An animation or a chair has the arm.
            var keyed = Reactions.offset(player, i == 0 ? "rightArm" : "leftArm", dev.kosmx.playerAnim.api.TransformType.ROTATION, partial);
            boolean main = side == player.getMainArm(), right = i == 0;
            boolean uses = player.isUsingItem() && (player.getUsedItemHand() == InteractionHand.MAIN_HAND) == main;
            if (!uses && Math.abs(keyed.getX()) + Math.abs(keyed.getY()) + Math.abs(keyed.getZ()) > 0.3f && !Reactions.playing(player).equals("arm_lost")) continue;
            var stack = main ? player.getMainHandItem() : player.getOffhandItem();
            var other = main ? player.getOffhandItem() : player.getMainHandItem();
            float s = player.swinging && (player.swingingArm == InteractionHand.MAIN_HAND) == main ? player.getAttackAnim(partial) : 0;
            float strike = Mth.sin(Mth.sqrt(s) * Mth.PI), weight = 1;
            var mine = right ? m.rightArmPose : m.leftArmPose;
            var theirs = right ? m.leftArmPose : m.rightArmPose;
            float out = i == 0 ? 1 : -1;
            // Right, up and ahead of the eyes, in blocks; right is out to the arm's own side.
            Vector3f to;
            // The item is where Minecraft draws it, so the hand goes to it.
            boolean item = !stack.isEmpty() && !(stack.getItem() instanceof MapItem) && !Vitals.armLost(player, side);
            boolean string = bow && mine != HumanoidModel.ArmPose.BOW_AND_ARROW || crossbow && theirs == HumanoidModel.ArmPose.CROSSBOW_CHARGE;
            if (stack.getItem() instanceof MapItem) to = new Vector3f(main && other.isEmpty() ? 0.24f : 0.5f, -0.48f, 0.72f);
            else if (!main && player.getMainHandItem().getItem() instanceof MapItem && stack.isEmpty()) to = new Vector3f(0.24f, -0.48f, 0.72f);
            else if (string) {
                // The other hand is at the string and comes back with it.
                var at = anchors[1 - i];
                float pull = Math.min(1, player.getTicksUsingItem() / 20f);
                to = new Vector3f(out * at.x * zoom - 0.1f, at.y * zoom - 0.03f, -at.z - 0.05f - 0.2f * pull);
            }
            // A raised trident is by the face; the hand stays low and far enough not to fill the view.
            else if (item) to = new Vector3f(out * anchors[i].x * zoom - 0.02f, Math.min(anchors[i].y * zoom + 0.03f, -0.28f), Math.max(-anchors[i].z, 0.62f));
            else {
                // Empty hands: Minecraft shows the main one. Looking down, the arm hangs as it likes.
                boolean stump = Vitals.armLost(player, side), swims = player.isVisuallySwimming();
                if (!main && s == 0 && !stump && !swims || player.isPassenger() || Conveyance.of(player) != null) continue;
                // What is left of a lost arm is short, so it is held higher to show.
                to = new Vector3f(0.5f, stump ? -0.15f : -0.33f, 0.65f);
                if (swims) stroke(to, player.walkAnimation.position(partial) % 26);
                else if (s == 0) weight = Mth.clamp((55 - pitch) / 25, 0, 1);
            }
            if (player.getVehicle() instanceof Wheelchair && stack.isEmpty()) continue;
            if (weight <= 0) continue;
            // Each step jogs the hands.
            float ahead = Vitals.armLost(player, side) && stack.isEmpty() ? 0.25f : 0;
            float walk = player.walkAnimation.position(partial) * 0.6662f, speed = Math.min(1, player.walkAnimation.speed(partial));
            if (!item && !string) {
                to.add((right ? 0.02f : -0.02f) * Mth.sin(walk) * speed - 0.2f * strike, -0.04f * Math.abs(Mth.cos(walk)) * speed + 0.08f * Mth.sin(s * Mth.TWO_PI), 0.1f * strike);
            }
            var target = new Vector3f(out * to.x, to.y, -to.z).rotate(camera.rotation());
            back.transformPosition(target).mul(16);
            var arm = i == 0 ? m.rightArm : m.leftArm;
            // The shoulder keeps its place in the view, so that what you hold looks the same up and down.
            var shoulder = back.transformPosition(new Vector3f(out * SHOULDER.x, SHOULDER.y, -SHOULDER.z - ahead).rotate(camera.rotation())).mul(16);
            arm.x = Mth.lerp(weight, arm.x, shoulder.x + out);
            arm.y = Mth.lerp(weight, arm.y, shoulder.y);
            arm.z = Mth.lerp(weight, arm.z, shoulder.z);
            target.sub(arm.x - out, arm.y, arm.z);
            REACH.asFloatBuffer().put(target.x).put(target.y).put(target.z).put(out);
            if (NativeEngine.armReach(REACH) != 4) return;
            var turn = REACH.asFloatBuffer();
            arm.xRot = Mth.lerp(weight, arm.xRot, turn.get(0));
            arm.yRot = Mth.lerp(weight, arm.yRot, turn.get(1));
            arm.zRot = Mth.lerp(weight, arm.zRot, turn.get(2));
            // A strike stretches the arm, which tips what it holds forward.
            PartPoser.bend(arm, Mth.lerp(weight, PartPoser.bendOf(arm), -turn.get(3) * (1 - 0.7f * strike)));
            carried[i] = item;
        }
    }

    /** A breast stroke as your eyes see it: reach, sweep out, bring back; in the model's own 26 steps. */
    private static void stroke(Vector3f to, float at) {
        float[][] way = {{0, 0.2f, -0.25f, 0.9f}, {14, 0.85f, -0.4f, 0.4f}, {22, 0.3f, -0.55f, 0.35f}, {26, 0.2f, -0.25f, 0.9f}};
        int i = at < 14 ? 0 : at < 22 ? 1 : 2;
        float t = (at - way[i][0]) / (way[i + 1][0] - way[i][0]);
        to.set(Mth.lerp(t, way[i][1], way[i + 1][1]), Mth.lerp(t, way[i][2], way[i + 1][2]), Mth.lerp(t, way[i][3], way[i + 1][3]));
    }

    private static boolean aimed(PlayerModel<?> m, HumanoidModel.ArmPose pose) {
        return m.rightArmPose == pose || m.leftArmPose == pose;
    }

    /** Where Minecraft puts what a hand holds, in the view: right, up, back. */
    public static void anchor(boolean left, PoseStack pose) {
        if (!shown()) return;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        var camera = mc.gameRenderer.getMainCamera();
        // Minecraft lets held things hang out of the picture; with a body under them they are brought wholly in,
        // further in a narrow window. Not while used: then it brings them to the middle itself.
        if (!player.isUsingItem()) {
            var stack = player.getMainArm() == HumanoidArm.LEFT == left ? player.getMainHandItem() : player.getOffhandItem();
            // The trident stands furthest out of all.
            float in = Math.max(0, 0.56f - 0.2f * mc.getWindow().getWidth() / mc.getWindow().getHeight()) + (stack.getUseAnimation() == UseAnim.SPEAR ? 0.2f : 0);
            var model = mc.getItemRenderer().getModel(stack, player.level(), player, 0);
            // Not the weapons drawn in 3D: those lie as flat pictures do, and are lit as such.
            boolean cube = model.isGui3d() && (model.isCustomRenderer() || model.usesBlockLight());
            pose.translate(left ? in : -in, cube ? 0.2f : 0.08f, 0);
        }
        pose.last().pose().getTranslation(anchors[left ? 1 : 0]).rotate(camera.rotation().conjugate(new Quaternionf()));
    }

    /** Whether Minecraft's own pass draws what this arm holds: items look as they always did, and the arm is yours. */
    static boolean carries(HumanoidArm arm) {
        return shown() && carried[arm == HumanoidArm.RIGHT ? 0 : 1];
    }

    /** Whether the model must not draw what this hand holds. */
    public static boolean carried(HumanoidArm arm) {
        return headless && carried[arm == HumanoidArm.RIGHT ? 0 : 1];
    }

    /** A map in your own hand is drawn large enough to read; true when it was. */
    public static boolean map(LivingEntity body, ItemStack stack, HumanoidArm arm, MultiBufferSource buffers, int light) {
        if (!headless || !(body instanceof LocalPlayer player) || !(stack.getItem() instanceof MapItem)) return false;
        var mc = Minecraft.getInstance();
        boolean both = arm == player.getMainArm() && player.getOffhandItem().isEmpty();
        var camera = mc.gameRenderer.getMainCamera();
        var at = new Vector3f(both ? 0 : arm == HumanoidArm.RIGHT ? 0.3f : -0.3f, -0.21f, -0.55f).rotate(camera.rotation());
        var pose = new PoseStack();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(camera.rotation());
        pose.mulPose(Axis.XP.rotationDegrees(180));
        float size = both ? 0.36f : 0.26f;
        pose.scale(size / 128, size / 128, size / 128);
        pose.translate(-64, -64, 0);
        var id = stack.get(net.minecraft.core.component.DataComponents.MAP_ID);
        var data = MapItem.getSavedData(stack, player.level());
        var out = buffers.getBuffer(RenderType.text(net.minecraft.resources.ResourceLocation.withDefaultNamespace(
                data == null ? "textures/map/map_background.png" : "textures/map/map_background_checkerboard.png")));
        var last = pose.last().pose();
        for (int[] c : new int[][] {{-7, 135}, {135, 135}, {135, -7}, {-7, -7}})
            out.addVertex(last, c[0], c[1], 0).setColor(-1).setUv(c[0] < 0 ? 0 : 1, c[1] < 0 ? 0 : 1).setLight(light);
        if (data != null) mc.gameRenderer.getMapRenderer().render(pose, buffers, id, data, false, light);
        return true;
    }

    /** Iris draws everyone once more for the shadows, with the head on. */
    private static boolean shadows() {
        if (shadowTest == null) return false;
        try {
            return (boolean) shadowTest.invoke(shadowApi);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static final Object shadowApi;
    private static final java.lang.reflect.Method shadowTest;

    static {
        Object api = null;
        java.lang.reflect.Method test = null;
        try {
            var type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            api = type.getMethod("getInstance").invoke(null);
            test = type.getMethod("isRenderingShadowPass");
        } catch (ReflectiveOperationException e) {
            // No shader mod.
        }
        shadowApi = api;
        shadowTest = test;
    }

    private OwnBody() {}
}
