package io.github.realhumancraft;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** Wounds and scars over a player's skin. Rust paints the picture from {@link Marks}; nothing but the marks is ever sent. */
public final class Skin {
    /** Pixels along each side; must match SIZE in native/src/skin.rs. */
    private static final int SIZE = 128;
    /** Ticks until the picture of someone out of sight is dropped. */
    private static final int FORGET = 200;
    /** Blocks from which a skin is painted less often. */
    private static final int FAR = 24;
    private static final Vector3f DOWN = new Vector3f(0, -1, 0);

    static List<Marks.Layout.Area> areas = List.of();
    private static final Map<UUID, Picture> PICTURES = new HashMap<>();
    private static final ByteBuffer OUT = Engine.buffer(SIZE * SIZE);
    private static ByteBuffer in = Engine.buffer(1024);
    private static int last;
    /** The colour of the cheeks of each skin, for the holes in the clothes. */
    private static final Map<ResourceLocation, Integer> TONES = new HashMap<>();
    private static final int USUAL_TONE = 0x7896C8;
    /** Average cost of one painting for the game's own thread. */
    static double micros;

    private static final class Picture {
        final DynamicTexture texture = new DynamicTexture(SIZE, SIZE, true);
        final ResourceLocation id;
        /** Which way is down for each part of the skin, in its own space. */
        final Vector3f[] pulls = new Vector3f[6], painted = new Vector3f[6];
        /** Where the upper and lower half of each part was drawn last, in pixels, seen from {@link #eyes}. */
        final Matrix4f[] places = new Matrix4f[12];
        Vec3 eyes = Vec3.ZERO;
        Object state, marks, grafts;
        /** Skin of donors and the seams, under all wounds; null without a graft. */
        int[] base;
        LivingEntity owner;
        int when = -FORGET, seen;
        boolean blank = true, waiting;
        final int number = ++last;

        Picture(UUID owner) {
            id = Injuries.id("wounds/" + owner);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            for (int i = 0; i < 6; i++) {
                pulls[i] = new Vector3f(DOWN);
                painted[i] = new Vector3f(DOWN);
            }
        }
    }

    /** The picture for a player, or null for a whole and clean skin. */
    private static Picture picture(LivingEntity player) {
        if (!ClientConfig.SKIN.get() || Cost.SKIN.stopped) return null;
        var state = Injuries.of(player);
        var marks = Marks.of(player);
        var picture = PICTURES.get(player.getUUID());
        var grafts = Grafts.of(player);
        if (picture == null) {
            boolean clean = grafts.isEmpty() && marks.isEmpty() && pale(state) == 0 && blue(state) == 0 && face(player, state) == 0 && state.keySet().stream().noneMatch(k -> k.endsWith(".rot") || k.endsWith(".wither") || k.endsWith(".bandage") || k.endsWith(".tourniquet") || k.endsWith(".splint") || k.endsWith(".cast") || k.equals(Vitals.HANDS) || k.startsWith(Clothes.STAIN));
            if (clean || !Engine.Part.SKIN.ready() && grafts.isEmpty()) return null;
            PICTURES.put(player.getUUID(), picture = new Picture(player.getUUID()));
        }
        int now = player.tickCount;
        picture.seen = now;
        picture.owner = player;
        // From far away nobody sees that a wound changed a second ago.
        int every = ClientConfig.skinTicks() * (player.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > FAR * FAR ? 4 : 1);
        if (Math.abs(now - picture.when) < every) return picture;
        boolean turned = false;
        for (int i = 0; i < 6; i++) turned |= picture.pulls[i].dot(picture.painted[i]) < 0.95f;
        if (picture.state != state || picture.marks != marks || picture.grafts != grafts || turned && Vitals.bleeding(player)) {
            picture.when = now;
            picture.state = state;
            picture.marks = marks;
            picture.grafts = grafts;
            picture.base = grafts.isEmpty() ? null : donated(grafts, of(player).model() == PlayerSkin.Model.SLIM);
            // Without Rust there are no wounds to paint, only the new limb.
            if (!Engine.Part.SKIN.ready()) {
                show(picture, null);
                return picture;
            }
            paint(player, picture, state, marks);
        }
        return picture;
    }

    private static float pale(Map<String, Float> state) {
        return Math.clamp((state.getOrDefault("vital.blood", 0f) - 0.08f) * 3.5f, 0, 1);
    }

    private static float blue(Map<String, Float> state) {
        return Math.clamp((state.getOrDefault("vital.oxygen", 0f) - 0.2f) * 2, 0, 1);
    }

    /** Must match looks in native/wounds/src/skin.rs: 1 pain, 2 eyes shut, 3 pain with tears and sweat. */
    private static int face(LivingEntity body, Map<String, Float> state) {
        if (!body.isAlive() || state.containsKey("vital.out")) return 2;
        float pain = state.getOrDefault("vital.pain", 0f);
        return pain >= 0.75f || state.getOrDefault("vital.fever", 0f) >= 0.5f ? 3 : pain >= 0.4f ? 1 : 0;
    }

    /** The colour of a skin, as blue, green and red: of the cheek of a player, or at a place of another creature's picture. */
    static int tone(ResourceLocation skin, float u, float v) {
        return TONES.computeIfAbsent(skin, s -> read(s, u, v));
    }

    /** What a player, or a part of one, looks like. */
    static PlayerSkin of(LivingEntity body) {
        return body instanceof Remains r ? PieceView.skin(r) : ((AbstractClientPlayer) body).getSkin();
    }

    static int tone(LivingEntity player) {
        return tone(of(player).texture(), 21 / 128f, 27 / 128f);
    }

    private static int read(ResourceLocation skin, float u, float v) {
        Minecraft.getInstance().getTextureManager().getTexture(skin).bind();
        int wide = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int high = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        if (wide < 32) return USUAL_TONE;
        try (var image = new NativeImage(wide, high, false)) {
            image.downloadTexture(0, false);
            return image.getPixelRGBA(Math.min(wide - 1, (int) (wide * u)), Math.min(high - 1, (int) (high * v)));
        }
    }

    private static void paint(LivingEntity player, Picture picture, Map<String, Float> state, List<Marks.Mark> marks) {
        long start = System.nanoTime();
        float blood = Math.min(1, ClientConfig.BLOOD.get() / 100f);
        int tone = tone(player);
        var input = FloatArrayList.of(of(player).model() == PlayerSkin.Model.SLIM ? 1 : 0, state.getOrDefault(Vitals.HANDS, 0f) * blood, tone & 255, tone >> 8 & 255, tone >> 16 & 255,
                Math.max(pale(state), state.getOrDefault(Rot.ROT, 0f)), Math.max(blue(state), 0.7f * state.getOrDefault(Rot.ROT, 0f)), face(player, state));
        for (int i = 0; i < 6; i++) {
            var p = picture.painted[i].set(picture.pulls[i]);
            input.addAll(FloatArrayList.of(p.x, p.y, p.z, 1));
        }
        var sick = areas.stream().filter(a -> state.containsKey(a.region() + ".rot") || state.containsKey(a.region() + ".wither") || state.containsKey(a.region() + ".bandage") || state.containsKey(a.region() + ".tourniquet") || state.containsKey(a.region() + ".splint") || state.containsKey(a.region() + ".cast") || state.containsKey(Clothes.STAIN + a.region())).toList();
        input.add(sick.size());
        for (var a : sick) {
            input.addAll(FloatArrayList.of(a.part(), a.top(), a.bottom(), of(state, a.region(), "infection"), of(state, a.region(), "rot"), of(state, a.region(), "wither"),
                    of(state, a.region(), "bandage"), of(state, a.region(), "bleed"), state.getOrDefault(Clothes.STAIN + a.region(), 0f) * blood,
                    state.containsKey(a.region() + ".tourniquet") ? 1 : 0, !state.containsKey(a.region() + ".cast") ? state.containsKey(a.region() + ".splint") ? 1 : 0 : state.get(a.region() + ".cast") > 0.6f ? 2 : 3));
        }
        for (var m : marks) {
            Vec3 at = m.spot();
            input.addAll(FloatArrayList.of(m.part(), (float) at.x, (float) at.y, (float) at.z, m.kind(), m.size(), m.left(state),
                    m.peak() > 0 ? of(state, m.region(), "bleed") * blood : 0, of(state, m.region(), "infection"), m.seed(), m.kind() == 3 && state.containsKey(m.region() + ".salve") ? -of(state, m.region(), "salve") : of(state, m.region(), "iodine")));
        }
        if (in.capacity() < input.size() * 4) in = Engine.buffer(input.size() * 2);
        in.asFloatBuffer().put(input.elements(), 0, input.size());
        PerfLog.doing(Engine.Part.SKIN, "painting wounds", picture.owner);
        Cost.SKIN.batch = PICTURES.size();
        int result = NativeEngine.skinAdd(picture.number, in, input.size());
        picture.waiting = result == 0;
        if (result < 0) {
            Engine.Part.SKIN.failed(result);
            // Painted again after the rest.
            picture.state = null;
        }
        micros += ((System.nanoTime() - start) / 1000.0 - micros) * (micros == 0 ? 1 : 0.1);
    }

    /** Shows every picture that has been finished since the last tick. */
    private static void collect() {
        if (PICTURES.isEmpty() || !Engine.Part.SKIN.ready()) return;
        var game = Ragdolls.game();
        int result = NativeEngine.skinTick(ClientConfig.compute(Cost.SKIN).ordinal(), ClientConfig.SPLIT.get(), game.busy(), game.drawing());
        for (var picture : PICTURES.values()) {
            if (result < 0) picture.state = null;
            if (!picture.waiting || result < 0) continue;
            result = NativeEngine.skinTake(picture.number, OUT, SIZE * SIZE);
            if (result != SIZE * SIZE) continue;
            picture.waiting = false;
            show(picture, OUT);
        }
        if (result < 0) Engine.Part.SKIN.failed(result);
    }

    /** Uploads the wounds over the donated skin. */
    private static void show(Picture picture, ByteBuffer wounds) {
        NativeImage image = picture.texture.getPixels();
        picture.blank = true;
        for (int i = 0; i < SIZE * SIZE; i++) {
            int color = wounds == null ? 0 : wounds.getInt(i * 4);
            if (picture.base != null && picture.base[i] != 0) color = over(color, picture.base[i]);
            picture.blank &= color == 0;
            image.setPixelRGBA(i % SIZE, i / SIZE, color);
        }
        picture.texture.upload();
    }

    private static int over(int top, int under) {
        int a = top >>> 24, result = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) result |= ((top >> shift & 255) * a + (under >> shift & 255) * (255 - a)) / 255 << shift;
        return result;
    }

    // --- Skin of donors ----------------------------------------------------

    /** Per part as in native/wounds/src/skin.rs: where it starts on a skin, its depth, and the way to its outer layer. */
    private static final int[][] LAYOUT = {{0, 0, 8, 32, 0}, {16, 16, 4, 0, 16}, {32, 48, 4, 16, 0}, {40, 16, 4, 0, 16}, {16, 48, 4, -16, 0}, {0, 16, 4, 0, 16}};
    private static final int STITCH = 0xFF161420;
    private static final Map<ResourceLocation, NativeImage> DONORS = new HashMap<>();

    private record Donor(NativeImage image, boolean slim) {}

    private static Donor donor(Grafts.Graft graft) {
        var mc = Minecraft.getInstance();
        ResourceLocation texture;
        boolean slim = false;
        if (graft.owner().isPresent() || graft.type().equals(Injuries.id("remains").toString())) {
            var skin = graft.owner().isPresent() ? mc.getSkinManager().getInsecureSkin(graft.owner().get().gameProfile()) : net.minecraft.client.resources.DefaultPlayerSkin.get(graft.donor());
            texture = skin.texture();
            slim = skin.model() == PlayerSkin.Model.SLIM;
        } else {
            var like = net.minecraft.world.entity.EntityType.byString(graft.type()).map(t -> t.create(mc.level)).orElse(null);
            if (like == null) return null;
            texture = mc.getEntityRenderDispatcher().getRenderer(like).getTextureLocation(like);
        }
        var image = DONORS.computeIfAbsent(texture, t -> {
            mc.getTextureManager().getTexture(t).bind();
            int wide = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int high = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (wide < 64 || high < wide) return null;
            var read = new NativeImage(wide, high, false);
            read.downloadTexture(0, false);
            return read;
        });
        return image == null ? null : new Donor(image, slim);
    }

    /** A face of a part's box on a skin: its corner, its width and its height. Order: top, bottom, right, front, left, back. */
    private static int[] face(int part, int face, boolean slim, boolean outer) {
        int[] l = LAYOUT[part];
        int u = l[0] + (outer ? l[3] : 0), v = l[1] + (outer ? l[4] : 0), d = l[2], h = part == 0 ? 8 : 12;
        int w = part < 2 ? 8 : slim && part < 4 ? 3 : 4;
        return switch (face) {
            case 0 -> new int[] {u + d, v, w, d};
            case 1 -> new int[] {u + d + w, v, w, d};
            case 2 -> new int[] {u, v + d, d, h};
            case 3 -> new int[] {u + d, v + d, w, h};
            case 4 -> new int[] {u + d + w, v + d, d, h};
            default -> new int[] {u + 2 * d + w, v + d, w, h};
        };
    }

    /** The donor's pixel that lies at a share of a face, or 0 where there is none. */
    private static int pixel(Donor donor, int part, int face, boolean outer, float across, float down) {
        var image = donor.image;
        int scale = image.getWidth() / 64;
        // Old skins such as a zombie's have only the right arm and leg, mirrored for the left.
        int[] front = face(part, 3, donor.slim, false);
        boolean mirror = (part == 2 || part == 4) && image.getPixelRGBA((front[0] + 1) * scale, (front[1] + 6) * scale) >>> 24 == 0;
        if (mirror) {
            part++;
            face = face == 2 ? 4 : face == 4 ? 2 : face;
            across = 0.999f - across;
        }
        int[] from = face(part, face, donor.slim, outer);
        int color = image.getPixelRGBA((from[0] * scale + (int) (across * from[2] * scale)), from[1] * scale + (int) (down * from[3] * scale));
        return color >>> 24 < 128 ? 0 : color | 0xFF000000;
    }

    /** The parts of the skin that are someone else's, with a seam where they were joined. */
    private static int[] donated(List<Grafts.Graft> grafts, boolean slimPatient) {
        int[] base = new int[SIZE * SIZE];
        for (var graft : grafts) {
            int part = Marks.PARTS.indexOf(Works.partOf(graft.region()));
            var area = areas.stream().filter(a -> a.region().equals(graft.region())).findFirst().orElse(null);
            var donor = donor(graft);
            if (part < 0 || area == null || donor == null) continue;
            // In fine pixels from the top of the sides.
            int high = face(part, 3, false, false)[3] * 2;
            int top = Math.round((1 - area.top()) * high), bottom = Math.round((1 - area.bottom()) * high);
            int seam = graft.from() < 0 ? -9 : top + Math.round(graft.from() * (bottom - top)), first = Math.max(top, seam);
            for (boolean outer : new boolean[] {false, true}) {
                for (int face = 0; face < 6; face++) {
                    if (face == 0 && first > 0 || face == 1 && bottom < high) continue;
                    int[] to = face(part, face, slimPatient, outer);
                    for (int y = 0; y < to[3] * 2; y++) {
                        if (face > 1 && (y < first || y >= bottom)) continue;
                        for (int x = 0; x < to[2] * 2; x++) {
                            float across = (x + 0.5f) / (to[2] * 2), down = (y + 0.5f) / (to[3] * 2);
                            int color = outer ? pixel(donor, part, face, true, across, down) : 0;
                            if (color == 0) color = pixel(donor, part, face, false, across, down);
                            // A thread along the joint with a stitch across it every few pixels.
                            if (face > 1 && seam >= 0 && (y == first || y <= first + 2 && x % 3 == 1)) color = STITCH;
                            base[(to[1] * 2 + y) * SIZE + to[0] * 2 + x] = color;
                        }
                    }
                }
            }
        }
        return base;
    }

    private static float of(Map<String, Float> state, String region, String channel) {
        return state.getOrDefault(region + "." + channel, 0f);
    }

    /** True once something is painted on this player; for the self-test. */
    static boolean shows(AbstractClientPlayer player) {
        var picture = PICTURES.get(player.getUUID());
        return picture != null && !picture.blank;
    }

    static void tick(Minecraft mc) {
        collect();
        PICTURES.entrySet().removeIf(e -> {
            var body = e.getValue().owner;
            // Someone who respawned is another entity, whose picture goes on.
            if ((!body.isRemoved() || body instanceof AbstractClientPlayer && mc.level.getPlayerByUUID(e.getKey()) != null) && Math.abs(body.tickCount - e.getValue().seen) < FORGET) return false;
            mc.getTextureManager().release(e.getValue().id);
            return true;
        });
    }

    /** From the pixels of a part of a player to the world, seen from {@code from}, as it was drawn last; or null. */
    static Matrix4f where(LivingEntity player, String part, float y, Vec3 from) {
        var picture = PICTURES.get(player.getUUID());
        int i = Marks.PARTS.indexOf(part), half = i > 1 && y > (part.endsWith("arm") ? 4 : 6) ? 1 : 0;
        if (picture == null || i < 0 || picture.places[i * 2 + half] == null || Math.abs(player.tickCount - picture.seen) > 2) return null;
        Vec3 away = picture.eyes.subtract(from);
        return new Matrix4f().translation((float) away.x, (float) away.y, (float) away.z).mul(picture.places[i * 2 + half]);
    }

    private static void feel(Picture picture, int part, ModelPart model, PoseStack pose) {
        pose.pushPose();
        model.translateAndRotate(pose);
        // Turned back into the part's own space; models have y down and look to -z.
        var pull = new Matrix3f(pose.last().pose()).transpose().transform(new Vector3f(DOWN)).normalize();
        // The body screen turns the model about, which must not turn the way the blood runs.
        if (pull.isFinite() && !BodyScreen.drawing) picture.pulls[part].set(pull.x, -pull.y, -pull.z);
        if (Motion.drawingWorld) {
            picture.eyes = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            for (int half = 0; half < 2; half++) picture.places[part * 2 + half] = PartPoser.bend(model, half * 11, new Matrix4f(pose.last().pose()).scale(1 / 16f));
        }
        pose.popPose();
    }

    static final class Layer<T extends LivingEntity> extends RenderLayer<T, PlayerModel<T>> {
        Layer(RenderLayerParent<T, PlayerModel<T>> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T player, float a, float b, float partial, float c, float d, float e) {
            draw(getParentModel(), pose, buffers, light, player);
        }
    }

    private static void draw(PlayerModel<?> m, PoseStack pose, MultiBufferSource buffers, int light, LivingEntity player) {
        if (player.isInvisible()) return;
        var picture = picture(player);
        if (picture == null) return;
        ModelPart[] parts = {m.head, m.body, m.leftArm, m.rightArm, m.leftLeg, m.rightLeg};
        for (int i = 0; i < 6; i++) feel(picture, i, parts[i], pose);
        if (!picture.blank) m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(picture.id)), light, OverlayTexture.NO_OVERLAY);
    }

    /** Your own body in first person, where the animation library leaves out every layer but the one with the held items. */
    public static void drawOwnBody(EntityModel<?> model, PoseStack pose, MultiBufferSource buffers, int light, Entity entity) {
        if (!FirstPersonMode.isFirstPersonPass() || !(entity instanceof LocalPlayer player) || !(model instanceof PlayerModel<?> m)) return;
        var bare = Works.bare(player, m);
        for (var part : bare) {
            part.visible = true;
            part.render(pose, buffers.getBuffer(RenderType.entityTranslucent(player.getSkin().texture())), light, OverlayTexture.NO_OVERLAY);
        }
        draw(m, pose, buffers, light, player);
        Embedded.draw(m, pose, buffers, light, player);
        Stumps.draw(m, pose, buffers, light, player, player.getSkin().texture());
        Wounds3d.draw(m, pose, buffers, light, player, player.getSkin().texture());
        for (var part : bare) part.visible = false;
        Works.draw(m, pose, buffers, light, player);
        WatchView.both(m, pose, buffers, light, player);
    }

    /** First person: the same wounds, and whatever sticks in the arm. */
    public static void drawHand(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, boolean left) {
        var picture = picture(player);
        if (picture != null) {
            feel(picture, left ? 2 : 3, arm, pose);
            if (!picture.blank) {
                var out = buffers.getBuffer(RenderType.entityTranslucent(picture.id));
                arm.render(pose, out, light, OverlayTexture.NO_OVERLAY);
                sleeve.render(pose, out, light, OverlayTexture.NO_OVERLAY);
            }
        }
        var limb = new PartPoser.Found(arm, Embedded.poseOf(arm, pose), -1);
        Embedded.draw(player, List.of(limb), pose, buffers, light);
        Stumps.draw(limb, sleeve.visible, true, pose, buffers, light, player, player.getSkin().texture());
        Wounds3d.draw(List.of(limb), sleeve.visible, pose, buffers, light, player, player.getSkin().texture());
        WatchView.arm(pose, buffers, light, player, arm, left ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
    }

    private Skin() {}
}
