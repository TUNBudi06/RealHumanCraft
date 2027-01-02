package io.github.realhumancraft;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerProfession;

/**
 * Villagers, wandering traders and zombie villagers drawn as people: the body of a player, so that everything that
 * works on players works on them, with a skin put together once per look.
 */
public final class Folk {
    static boolean is(LivingEntity body) {
        return body instanceof AbstractVillager || body instanceof ZombieVillager;
    }

    // --- Who someone is ------------------------------------------------

    record Look(int tone, boolean woman, int style, int hair, int eyes, String cloth, String job) {
        boolean old() {
            return hair == HAIR.length - 1;
        }
    }

    /** Red, green, blue; the last is grey. */
    private static final int[] HAIR = {0x26201C, 0x4A3022, 0x6E4426, 0x96602E, 0xC89A50, 0x8C3A20, 0xB4B0AA};
    private static final int[] EYES = {0x3A2414, 0x5A3A1C, 0x2C5A8C, 0x3A6E3C, 0x55606A};
    private static final java.util.Set<String> JOBS = java.util.Set.of("none", "nitwit", "armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman",
            "fletcher", "leatherworker", "librarian", "mason", "shepherd", "toolsmith", "weaponsmith");

    /** A number from 0 to {@code count - 1} that stays the same for this seed. */
    private static int pick(int seed, int which, int count) {
        return Math.floorMod(Mth.murmurHash3Mixer(seed + which * 0x9E3779B9), count);
    }

    static Look look(LivingEntity body) {
        int seed = FolkSync.seed(body);
        String cloth = "plains", job = "trader";
        if (body instanceof VillagerDataHolder holder) {
            var data = holder.getVillagerData();
            var type = BuiltInRegistries.VILLAGER_TYPE.getKey(data.getType());
            if (type.getNamespace().equals("minecraft")) cloth = type.getPath();
            var id = BuiltInRegistries.VILLAGER_PROFESSION.getKey(data.getProfession());
            job = id.getNamespace().equals("minecraft") && JOBS.contains(id.getPath()) ? id.getPath() : "other:" + id;
        }
        // Few are grey, and no child.
        int hair = !body.isBaby() && pick(seed, 3, 8) == 0 ? HAIR.length - 1 : pick(seed, 4, HAIR.length - 1);
        return new Look(pick(seed, 1, 5), pick(seed, 2, 2) == 1, pick(seed, 5, 4), hair, pick(seed, 6, EYES.length), cloth, job);
    }

    // --- The face ------------------------------------------------------

    static final int CALM = 0, PAIN = 1, FEAR = 2, ANGER = 3, HAPPY = 4;

    /** Mood and how strongly (0 to 2), eyes shut or not. */
    record Face(int mood, int much, boolean shut) {
        static final Face PLAIN = new Face(CALM, 0, false);
    }

    /** What a body is up to in this picture and in the ones before, so that nothing changes at once. */
    static final class State {
        float time = Float.NaN, offer, work, cheer, shake, much;
        int mood;
    }

    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();
    /** Ticks a change of pose takes. */
    private static final float BLEND = 5;

    private static State state(LivingEntity body, float time) {
        var s = STATES.computeIfAbsent(body, b -> new State());
        float passed = Float.isNaN(s.time) ? BLEND : Mth.clamp(time - s.time, 0, BLEND);
        if (passed == 0) return s;
        s.time = time;
        int act = FolkSync.act(body);
        boolean trades = body instanceof AbstractVillager && !body.getMainHandItem().isEmpty() && !body.isUsingItem();
        s.offer = toward(s.offer, trades ? 1 : 0, passed);
        s.work = toward(s.work, act == FolkSync.WORK ? 1 : 0, passed);
        s.cheer = toward(s.cheer, act == FolkSync.CHEER ? 1 : 0, passed);
        boolean refuses = body instanceof AbstractVillager v && v.getUnhappyCounter() > 0;
        s.shake = toward(s.shake, refuses ? 1 : 0, passed);

        float pain = Vitals.get(body, "vital.pain");
        int mood = pain > 0.12f ? PAIN : act == FolkSync.PANIC || body.hurtTime > 0 ? FEAR : refuses ? ANGER : trades || act == FolkSync.CHEER ? HAPPY : CALM;
        float want = mood == CALM ? 0 : mood == PAIN ? (pain > 0.4f ? 2 : 1) : mood == HAPPY && act != FolkSync.CHEER ? 1 : 2;
        // Out of one face and into another by way of the calm one; fear comes fast and goes slowly.
        if (mood != s.mood && mood != CALM && (s.much < 0.3f || mood == FEAR || mood == PAIN)) s.mood = mood;
        if (mood != s.mood) want = 0;
        float speed = want > s.much ? (s.mood == FEAR ? 0.6f : 0.15f) : 0.05f;
        s.much += Mth.clamp(want - s.much, -speed * passed, speed * passed);
        if (s.much < 0.05f && mood != s.mood) s.mood = mood;
        return s;
    }

    private static float toward(float is, float want, float passed) {
        return is + Mth.clamp(want - is, -passed / BLEND, passed / BLEND);
    }

    static boolean shutEyes(LivingEntity body) {
        if (!body.isAlive() || body.isSleeping() || Vitals.down(body)) return true;
        int seed = FolkSync.seed(body), period = 50 + pick(seed, 7, 70);
        int time = body.tickCount + pick(seed, 8, period), turn = time / period;
        // Somewhere else in each stretch of time, so that it is no clockwork.
        int at = pick(seed + turn, 9, period - 3);
        return time % period >= at && time % period < at + 3;
    }

    private static Face face(LivingEntity body) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double far = ClientConfig.FACES.get();
        if (!BodyScreen.drawing && body.distanceToSqr(camera) > far * far) return Face.PLAIN;
        var s = STATES.get(body);
        int much = s == null ? 0 : Math.round(s.much);
        return new Face(much == 0 ? CALM : s.mood, much, shutEyes(body));
    }

    // --- The skin ------------------------------------------------------

    /** shortcut: every look seen is kept until the world is left; throw the oldest out if villages of hundreds show it. */
    private static final Map<Object, ResourceLocation> SKINS = new HashMap<>();
    private static final Map<String, NativeImage> LAYERS = new HashMap<>();
    private static int made;

    private record Key(Look look, Face face) {}

    static ResourceLocation skin(LivingEntity body, boolean plain) {
        return skin(look(body), plain ? Face.PLAIN : face(body));
    }

    static ResourceLocation skin(Look look, Face face) {
        return SKINS.computeIfAbsent(new Key(look, face), k -> {
            var id = Injuries.id("folk/" + made++);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(compose(look, face)));
            return id;
        });
    }

    static void clear() {
        SKINS.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        SKINS.clear();
        LAYERS.values().forEach(NativeImage::close);
        LAYERS.clear();
        STATES.clear();
        Clutch.clear();
        FolkSync.SEEDS.clear();
        FolkSync.ACTS.clear();
    }

    private static NativeImage layer(String name) {
        return LAYERS.computeIfAbsent(name, n -> {
            try (var in = Minecraft.getInstance().getResourceManager().open(Injuries.id("textures/entity/folk/" + n + ".png"))) {
                return NativeImage.read(in);
            } catch (IOException e) {
                // A resource pack that lacks one: nothing on that layer.
                return new NativeImage(64, 64, true);
            }
        });
    }

    /** Pixels of an image are blue, green, red from the top byte down. */
    private static int abgr(int rgb) {
        return 0xFF000000 | (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >> 16 & 0xFF;
    }

    private static int times(int pixel, int tint) {
        int out = pixel & 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) out |= Math.min(255, (pixel >> shift & 255) * (tint >> shift & 255) / 205) << shift;
        return out;
    }

    private static int mix(int a, int b, float k) {
        int out = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) out |= (int) Mth.lerp(k, a >> shift & 255, b >> shift & 255) << shift;
        return out;
    }

    private static void over(NativeImage on, String name, int tint) {
        var from = layer(name);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                int pixel = from.getPixelRGBA(x, y);
                if (pixel >>> 24 > 127) on.setPixelRGBA(x, y, tint == 0 ? pixel : times(pixel, tint));
            }
        }
    }

    private static NativeImage compose(Look look, Face face) {
        var image = new NativeImage(64, 64, true);
        over(image, "skin" + look.tone, 0);
        int skin = image.getPixelRGBA(9, 13);
        over(image, "cloth_" + (layer("cloth_" + look.cloth).getPixelRGBA(21, 25) >>> 24 > 0 ? look.cloth : "plains"), 0);
        int hair = abgr(HAIR[look.hair]);
        over(image, "hair_" + (look.woman ? "f" : "m") + look.style, hair);
        features(image, look, face, skin, hair);
        boolean other = look.job.startsWith("other:");
        over(image, "job_" + (other ? "other" : look.job), other ? abgr(Mth.hsvToRgb(Math.floorMod(look.job.hashCode(), 360) / 360f, 0.55f, 0.8f)) : 0);
        return image;
    }

    /** Eyes, brows and mouth on the eight by eight pixels of the face. */
    private static void features(NativeImage image, Look look, Face face, int skin, int hair) {
        int white = abgr(0xF2F0EC), iris = abgr(EYES[look.eyes]), dark = abgr(0x3A1A18), teeth = abgr(0xE8E0D0);
        int lip = mix(skin, abgr(0x8C3A34), look.woman ? 0.75f : 0.5f), brow = mix(hair, skin, look.old() ? 0.1f : 0.25f), lid = mix(skin, abgr(0x281810), 0.45f);
        int mood = face.mood, much = face.much;
        for (int side = 0; side < 2; side++) {
            // From the outer side of the face inwards, so that both halves are the same.
            int outer = side == 0 ? 1 : 6, inner = side == 0 ? 2 : 5;
            boolean half = mood == PAIN && much == 1;
            if (face.shut || mood == PAIN && much == 2) {
                at(image, outer, 4, lid);
                at(image, inner, 4, lid);
            } else {
                at(image, outer, 4, half ? mix(white, lid, 0.6f) : white);
                at(image, inner, 4, iris);
                if (mood == FEAR && much == 2) {
                    at(image, outer, 3, white);
                    at(image, inner, 3, mix(white, iris, 0.35f));
                }
            }
            int rowOuter = 3, rowInner = 3;
            if (mood == FEAR) rowOuter = rowInner = much == 2 ? 2 : 3;
            if (mood == FEAR && much == 1 || mood == PAIN) rowInner = 2;
            // Down towards the nose in anger.
            if (mood == ANGER) rowOuter = 2;
            at(image, outer, rowOuter, mood == ANGER && much == 2 ? mix(brow, dark, 0.3f) : brow);
            at(image, inner, rowInner, brow);
        }
        if (look.woman) {
            at(image, 0, 4, mix(skin, dark, 0.35f));
            at(image, 7, 4, mix(skin, dark, 0.35f));
        }
        switch (mood) {
            case HAPPY -> {
                at(image, 3, 6, much == 2 ? teeth : lip);
                at(image, 4, 6, much == 2 ? teeth : lip);
                at(image, 2, 6, mix(skin, lip, much == 2 ? 1 : 0.5f));
                at(image, 5, 6, mix(skin, lip, much == 2 ? 1 : 0.5f));
                if (much == 2) {
                    at(image, 2, 5, mix(skin, lip, 0.6f));
                    at(image, 5, 5, mix(skin, lip, 0.6f));
                }
            }
            case PAIN -> {
                at(image, 3, 6, much == 2 ? teeth : lip);
                at(image, 4, 6, much == 2 ? teeth : lip);
                at(image, 2, much == 2 ? 7 : 6, mix(skin, lip, 0.8f));
                at(image, 5, much == 2 ? 7 : 6, mix(skin, lip, 0.8f));
            }
            case FEAR -> {
                at(image, 3, 6, dark);
                at(image, 4, 6, dark);
                if (much == 2) {
                    at(image, 3, 7, dark);
                    at(image, 4, 7, dark);
                }
            }
            case ANGER -> {
                for (int x = 2; x <= 5; x++) at(image, x, 6, x == 2 || x == 5 ? mix(skin, dark, 0.5f) : much == 2 ? dark : lip);
            }
            default -> {
                at(image, 3, 6, lip);
                at(image, 4, 6, lip);
            }
        }
    }

    private static void at(NativeImage image, int x, int y, int pixel) {
        image.setPixelRGBA(8 + x, 8 + y, pixel);
    }

    // --- The body ------------------------------------------------------

    static final class Model<T extends Mob> extends PlayerModel<T> {
        Model(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(T body, float swing, float amount, float age, float yaw, float pitch) {
            int seed = FolkSync.seed(body);
            rightArmPose = leftArmPose = ArmPose.EMPTY;
            boolean right = body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
            if (!body.getMainHandItem().isEmpty()) {
                if (right) rightArmPose = ArmPose.ITEM;
                else leftArmPose = ArmPose.ITEM;
            }
            // Everyone's own stride, swing and pace of standing about.
            float stride = 0.88f + pick(seed, 10, 25) / 100f, reach = 0.8f + pick(seed, 11, 30) / 100f;
            super.setupAnim(body, swing * stride, amount * reach, age * (0.85f + pick(seed, 12, 30) / 100f) + pick(seed, 13, 1000), yaw, pitch);
            if (body instanceof ZombieVillager z) {
                net.minecraft.client.model.AnimationUtils.animateZombieArms(leftArm, rightArm, z.isAggressive(), attackTime, age);
            }
            dress(this);
        }
    }

    private static void dress(PlayerModel<?> m) {
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    /** What a villager does with head and arms, after the walking and standing of anyone. */
    public static void gestures(LivingEntity body, Object model, float partial) {
        if (!(model instanceof Model<?> m) || PartPoser.drawingRagdoll() || !body.isAlive() || Vitals.down(body)) return;
        float time = body.tickCount + partial;
        var s = state(body, time);
        if (body instanceof ZombieVillager || body.isSleeping()) return;
        int seed = FolkSync.seed(body);
        float phase = pick(seed, 14, 628) / 100f;
        boolean right = body.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        ModelPart main = right ? m.rightArm : m.leftArm;
        float side = right ? 1 : -1;
        // Looking about on their own, and the grey stoop a little.
        m.head.yRot += 0.1f * Mth.sin(time * 0.023f + phase) * Mth.sin(time * 0.011f + phase * 2);
        if (look(body).old()) m.head.xRot += 0.1f;
        arm(main, ease(s.offer), -0.75f, 0, -0.08f * side, -0.9f);
        // A reaching, patting hand, and the eyes on it.
        float work = ease(s.work), beat = Mth.sin(time * 0.45f + phase);
        // On the block they work at where it can be seen, else a hand in the air before them.
        var site = work > 0 ? site(body) : null;
        if (site == null || !(m instanceof HumanoidModel<?> hm) || !ToolView.reach(body, hm, site, 0.42f + 0.08f * beat, right, work, partial)) {
            arm(main, work, -0.95f + 0.25f * beat, -0.15f * side, 0, -0.6f - 0.35f * beat);
        }
        m.head.xRot += work * 0.25f;
        float cheer = ease(s.cheer), wave = Mth.sin(time * 0.6f + phase);
        arm(m.rightArm, cheer, -2.6f, 0, -0.55f + 0.2f * wave, -0.2f - 0.2f * wave);
        arm(m.leftArm, cheer, -2.6f, 0, 0.55f + 0.2f * wave, -0.2f + 0.2f * wave);
        m.head.yRot += ease(s.shake) * 0.4f * Mth.sin(time * 0.9f);
        // Eating or drinking: the hand goes to the mouth.
        if (body.isUsingItem()) {
            float up = Mth.clamp((body.getTicksUsingItem() + partial) / BLEND, 0, 1);
            arm(main, up, -1.35f + 0.08f * Mth.sin(time * 1.6f), -0.5f * side, 0, -1.5f);
        }
        dress(m);
    }

    private static final Map<LivingEntity, Object[]> SITES = new WeakHashMap<>();

    /** The nearest point of the block of its trade within reach, looked for once a second; null if none. */
    private static Vec3 site(LivingEntity body) {
        if (!(body instanceof net.minecraft.world.entity.npc.Villager v)) return null;
        var known = SITES.get(body);
        long now = body.level().getGameTime();
        if (known != null && now - (long) known[0] < 20) return (Vec3) known[1];
        var job = v.getVillagerData().getProfession();
        var chest = body.position().add(0, body.getBbHeight() * 0.6, 0);
        Vec3 best = null;
        for (var at : net.minecraft.core.BlockPos.betweenClosed(body.blockPosition().offset(-2, -1, -2), body.blockPosition().offset(2, 1, 2))) {
            var state = body.level().getBlockState(at);
            var poi = net.minecraft.world.entity.ai.village.poi.PoiTypes.forState(state);
            if (poi.isEmpty() || !job.heldJobSite().test(poi.get())) continue;
            var shape = state.getShape(body.level(), at);
            var box = (shape.isEmpty() ? net.minecraft.world.phys.shapes.Shapes.block() : shape).bounds().move(at);
            var near = new Vec3(Mth.clamp(chest.x, box.minX, box.maxX), Mth.clamp(chest.y, box.minY, box.maxY), Mth.clamp(chest.z, box.minZ, box.maxZ));
            if (best == null || near.distanceToSqr(chest) < best.distanceToSqr(chest)) best = near;
        }
        SITES.put(body, new Object[] {now, best});
        return best;
    }

    private static float ease(float x) {
        return x * x * (3 - 2 * x);
    }

    private static void arm(ModelPart arm, float w, float x, float y, float z, float elbow) {
        if (w <= 0) return;
        arm.xRot = Mth.lerp(w, arm.xRot, x);
        arm.yRot = Mth.lerp(w, arm.yRot, y);
        arm.zRot = Mth.lerp(w, arm.zRot, z);
        PartPoser.bend(arm, Mth.lerp(w, PartPoser.bendOf(arm), elbow));
    }

    static final class Renderer<T extends Mob> extends HumanoidMobRenderer<T, Model<T>> {
        Renderer(EntityRendererProvider.Context context) {
            super(context, new Model<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
            addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                    new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
            addLayer(new Brim<>(this));
        }

        @Override
        public void render(T body, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            super.render(body, yaw, partial, pose, buffers, light);
            if (MEASURE && !PartPoser.busy() && !BodyScreen.drawing && body.isAlive()) measure(body, getModel(), body.tickCount);
        }

        @Override
        protected void setupRotations(T body, PoseStack pose, float age, float yaw, float partial, float scale) {
            Clutch.rising(body, pose, yaw, partial, turned -> super.setupRotations(body, pose, age, turned, partial, scale));
        }

        @Override
        public ResourceLocation getTextureLocation(T body) {
            return skin(body, false);
        }

        @Override
        protected boolean isShaking(T body) {
            return super.isShaking(body) || body instanceof ZombieVillager z && z.isConverting();
        }
    }

    /** While filming, -Prhc.film=1 photographs every tick: the largest turn of an arm joint from one tick to the next. */
    private static final boolean MEASURE = System.getProperty("rhc.film") != null;
    private static final Map<LivingEntity, float[]> ARMS = new WeakHashMap<>();
    private static float worst;

    private static void measure(LivingEntity body, PlayerModel<?> m, int tick) {
        float[] now = {m.rightArm.xRot, m.rightArm.yRot, m.rightArm.zRot, PartPoser.bendOf(m.rightArm), m.leftArm.xRot, m.leftArm.yRot, m.leftArm.zRot, PartPoser.bendOf(m.leftArm), tick};
        var was = ARMS.put(body, now);
        if (was == null || tick - was[8] != 1) return;
        for (int i = 0; i < 8; i++) {
            float jump = Math.abs((float) Math.IEEEremainder(now[i] - was[i], Math.PI * 2));
            if (jump <= worst) continue;
            worst = jump;
            System.out.println("RHC arm jump " + worst * Mth.RAD_TO_DEG + " degrees per tick, joint " + i + " of " + body.getType().toShortString() + " at tick " + tick);
        }
    }

    /** The wide brim that tells a farmer or a fisherman from far away. */
    private static final class Brim<T extends Mob> extends RenderLayer<T, Model<T>> {
        private static final ModelPart BRIM;

        static {
            var mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("brim", CubeListBuilder.create().texOffs(0, 0).addBox(-6, -6.6f, -6, 12, 1, 12), PartPose.ZERO);
            BRIM = mesh.getRoot().bake(64, 16).getChild("brim");
        }

        Brim(RenderLayerParent<T, Model<T>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T body, float a, float b, float partial, float c, float d, float e) {
            var head = getParentModel().head;
            if (body.isInvisible() || Limbs.leftOf(head) != null && Limbs.leftOf(head).hidden() || !body.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()) return;
            String job = body instanceof Villager v ? BuiltInRegistries.VILLAGER_PROFESSION.getKey(v.getVillagerData().getProfession()).getPath()
                    : body instanceof ZombieVillager z ? BuiltInRegistries.VILLAGER_PROFESSION.getKey(z.getVillagerData().getProfession()).getPath() : "";
            if (!job.equals("farmer") && !job.equals("fisherman")) return;
            pose.pushPose();
            // A baby's head is drawn bigger than its body, as HumanoidModel has it.
            if (getParentModel().young) {
                pose.scale(0.75f, 0.75f, 0.75f);
                pose.translate(0, 1, 0);
            }
            head.translateAndRotate(pose);
            var out = buffers.getBuffer(RenderType.entityCutoutNoCull(Injuries.id("textures/entity/folk/brim.png")));
            BRIM.render(pose, out, light, LivingEntityRenderer.getOverlayCoords(body, 0), job.equals("fisherman") ? 0xFFF0C040 : -1);
            pose.popPose();
        }
    }

    private Folk() {}
}
