package io.github.realhumancraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Watches on the arm, their face on the screen while you look at one, and their places in the inventory. */
final class WatchView {
    static final KeyMapping LOOK = new Keys.Shared("watch", GLFW.GLFW_KEY_B);
    private static final ResourceLocation FACES = Injuries.id("textures/gui/watch.png"), HEART = Injuries.id("textures/gui/heart.png");
    /** Size on the screen; the pictures have twice as many pixels. The heart has one frame per tick of a second. */
    private static final int SIZE = 80, HEART_SIZE = 9, FRAMES = 20;
    /** Where the wrists are in the inventory: beside the armour, over the other hand. */
    private static final int SLOT_X = 77, SLOT_Y = 44, SLOT_STEP = -18;
    private static final int INK = 0xFF1C281C, PALE = 0xFFE8F0FF, RED = 0xFFFF4B57, GREEN = 0xFF46D08A, BLUE = 0xFF6FB4FF;
    /** The wrist, in pixels from the shoulder. */
    private static final float WRIST = 7.4f;

    /** How far the face is up, 0 to 1. */
    private static float up, upBefore;
    private static float beat;
    private static HumanoidArm side = HumanoidArm.LEFT;
    /** The face in the last picture, for the self-test. */
    static boolean shown;

    static boolean wears(Player player) {
        return Arrays.stream(HumanoidArm.values()).anyMatch(arm -> !Vitals.armLost(player, arm) && !Watches.on(player, arm).isEmpty());
    }

    static void tick(Minecraft mc) {
        String now = Reactions.playing(mc.player);
        boolean looks = now.startsWith("watch_") && (now.endsWith("_look") || now.endsWith("_buzz"));
        if (looks) side = now.contains("left") ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        upBefore = up;
        up += ((looks ? 1 : 0) - up) * 0.35f;
        beat = (beat + Math.max(Vitals.get(mc.player, "vital.pulse"), 20) / 60 / 20) % 1;
    }

    static void draw(GuiGraphics g, float partial) {
        var mc = Minecraft.getInstance();
        shown = false;
        float high = upBefore + (up - upBefore) * partial;
        if (high < 0.02f || mc.options.hideGui || mc.player == null) return;
        var watch = Watches.on(mc.player, side);
        if (!(watch.getItem() instanceof Watches.Watch item)) return;
        shown = true;
        String danger = Watches.works(watch, Watches.Kind.SMART) ? Watches.danger(mc.player) : "";
        // On the side of the arm it is on; a warning shakes it.
        int shake = danger.isEmpty() ? 0 : mc.player.tickCount % 2 * 2 - 1;
        int x = (side == HumanoidArm.LEFT ? g.guiWidth() / 2 - 100 - SIZE - 50 : g.guiWidth() / 2 + 120) + shake, y = g.guiHeight() - (int) (high * (SIZE + 6));
        g.blit(FACES, x, y, SIZE, SIZE, item.kind.ordinal() * SIZE * 2, 0, SIZE * 2, SIZE * 2, SIZE * 6, SIZE * 2);
        long time = mc.level.getDayTime();
        int hour = (int) ((time / 1000 + 6) % 24), minute = (int) (time % 1000 * 60 / 1000);
        if (Watches.broken(watch)) {
            broken(g, x, y, item.kind == Watches.Kind.TIME);
        } else if (item.kind == Watches.Kind.TIME) {
            hands(g, x, y, hour + minute / 60f, minute);
        } else {
            digits(g, x, y, item.kind, watch, "%02d:%02d".formatted(hour, minute), danger);
        }
    }

    private static void hands(GuiGraphics g, int x, int y, float hour, float minute) {
        hand(g, x, y, hour / 12, 17, 3, 0xFF2A2A2E);
        hand(g, x, y, minute / 60, 26, 2, 0xFF2A2A2E);
        g.fill(x + SIZE / 2 - 2, y + SIZE / 2 - 2, x + SIZE / 2 + 2, y + SIZE / 2 + 2, 0xFF8A1C1C);
    }

    private static void hand(GuiGraphics g, int x, int y, float turn, int length, int width, int color) {
        g.pose().pushPose();
        g.pose().translate(x + SIZE / 2f, y + SIZE / 2f, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(turn * 360));
        g.pose().translate(-width / 2f, 0, 0);
        g.fill(0, -length, width, 4, color);
        g.pose().popPose();
    }

    private static void digits(GuiGraphics g, int x, int y, Watches.Kind kind, ItemStack watch, String time, String danger) {
        var mc = Minecraft.getInstance();
        boolean smart = kind == Watches.Kind.SMART;
        int ink = smart ? PALE : INK, left = x + (smart ? 9 : 12), top = y + (smart ? 9 : 19);
        g.pose().pushPose();
        g.pose().translate(x + SIZE / 2f - mc.font.width(time) * 0.75f, top, 0);
        g.pose().scale(1.5f, 1.5f, 1);
        g.drawString(mc.font, time, 0, 0, ink, false);
        g.pose().popPose();
        int row = y + (smart ? 29 : 43), pulse = Math.round(Vitals.get(mc.player, "vital.pulse"));
        g.blit(HEART, left, row - 1, HEART_SIZE, HEART_SIZE, (int) (beat * FRAMES) * 18, 0, 18, 18, 18 * FRAMES, 18);
        List<Component> lines = new ArrayList<>(List.of(Component.literal(pulse == 0 ? "--" : pulse + "")));
        if (smart) {
            lines.add(Component.literal("SpO2 " + Math.round(Watches.oxygen(mc.player)) + "%"));
            lines.add(Component.literal("%.1f°C".formatted(Watches.temperature(mc.player))));
        }
        lines.add(Component.translatable("realhumancraft.watch.steps", watch.getOrDefault(Watches.STEPS, 0)));
        // The warning takes the place of the steps.
        if (!danger.isEmpty()) lines.set(lines.size() - 1, Component.translatable("realhumancraft.watch.danger." + danger));
        int[] colors = {ink, BLUE, GREEN, PALE};
        for (int i = 0; i < lines.size(); i++) {
            boolean warns = !danger.isEmpty() && (i == lines.size() - 1 || i == (danger.equals("oxygen") ? 1 : 0));
            g.drawString(mc.font, lines.get(i), left + (i == 0 ? HEART_SIZE + 3 : 0), row + i * (smart ? 11 : 12), warns ? RED : smart ? colors[i] : INK, false);
        }
    }

    /** Cracks over a dead face. */
    private static void broken(GuiGraphics g, int x, int y, boolean dial) {
        if (dial) hands(g, x, y, 10.2f, 9);
        int[][] cracks = {{40, 38, 62, 20}, {40, 38, 20, 26}, {40, 38, 47, 62}, {40, 38, 22, 56}};
        for (var c : cracks) {
            float dx = c[2] - c[0], dy = c[3] - c[1];
            g.pose().pushPose();
            g.pose().translate(x + c[0], y + c[1], 0);
            g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
            g.fill(0, 0, (int) Math.hypot(dx, dy), 1, dial ? 0xFF6B6B70 : 0xFFB8C4D0);
            g.pose().popPose();
        }
    }

    // --- On the arm -----------------------------------------------------------

    static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float a, float b, float partial, float c, float d, float e) {
            if (!player.isInvisible()) both(getParentModel(), pose, buffers, light, player);
        }
    }

    static void both(PlayerModel<?> model, PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player) {
        arm(pose, buffers, light, player, model.leftArm, HumanoidArm.LEFT);
        arm(pose, buffers, light, player, model.rightArm, HumanoidArm.RIGHT);
    }

    static void arm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, HumanoidArm side) {
        var watch = Watches.on(player, side);
        if (watch.isEmpty() || Vitals.armLost(player, side) || arm.cubes.isEmpty()) return;
        var box = arm.cubes.getFirst();
        pose.pushPose();
        arm.translateAndRotate(pose);
        pose.translate((box.minX + box.maxX) / 32, WRIST / 16, 0);
        // Models are drawn upside down. The strap is made for a wrist of four pixels.
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.scale((box.maxX - box.minX) / 4, 1, 1);
        Minecraft.getInstance().getItemRenderer().renderStatic(watch, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, player.level(), 0);
        pose.popPose();
    }

    // --- In the inventory -------------------------------------------------------

    private static int slotY(HumanoidArm side) {
        return SLOT_Y + (side == HumanoidArm.LEFT ? SLOT_STEP : 0);
    }

    /** The wrist at a place in the inventory's own coordinates, or null. */
    private static HumanoidArm under(double x, double y) {
        for (var side : HumanoidArm.values()) if (x >= SLOT_X - 1 && x < SLOT_X + 17 && y >= slotY(side) - 1 && y < slotY(side) + 17) return side;
        return null;
    }

    static void onRender(ContainerScreenEvent.Render.Foreground e) {
        if (!(e.getContainerScreen() instanceof InventoryScreen screen) || !Watches.ownSlots()) return;
        var g = e.getGuiGraphics();
        var mc = Minecraft.getInstance();
        for (var side : HumanoidArm.values()) {
            int y = slotY(side);
            // The empty place of any other item in the same picture.
            g.blit(InventoryScreen.INVENTORY_LOCATION, SLOT_X - 1, y - 1, 7, 83, 18, 18);
            var watch = Watches.on(mc.player, side);
            g.renderItem(watch, SLOT_X, y);
            g.renderItemDecorations(mc.font, watch, SLOT_X, y);
            if (under(e.getMouseX() - screen.getGuiLeft(), e.getMouseY() - screen.getGuiTop()) != side) continue;
            g.fill(SLOT_X, y, SLOT_X + 16, y + 16, 0x80FFFFFF);
            if (!mc.player.containerMenu.getCarried().isEmpty()) continue;
            int x = e.getMouseX() - screen.getGuiLeft(), at = e.getMouseY() - screen.getGuiTop();
            if (watch.isEmpty()) g.renderTooltip(mc.font, Component.translatable("realhumancraft.watch.slot." + side.getSerializedName()), x, at);
            else g.renderTooltip(mc.font, watch, x, at);
        }
    }

    static void onClick(ScreenEvent.MouseButtonPressed.Pre e) {
        if (!(e.getScreen() instanceof InventoryScreen screen) || !Watches.ownSlots()) return;
        var side = under(e.getMouseX() - screen.getGuiLeft(), e.getMouseY() - screen.getGuiTop());
        if (side == null) return;
        PacketDistributor.sendToServer(new Watches.Swap(side == HumanoidArm.RIGHT));
        e.setCanceled(true);
    }

    private WatchView() {}
}
