package io.github.realhumancraft;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Taking things off the ground, on the side that sees it: the key, the whole body bending down for the thing (by
 * rhc_motion::pick, so the same in first person and from outside), and the list of what lies close beside the
 * inventory, from which a thing is dragged into a slot and onto which one from the inventory is dragged to drop it.
 */
final class PickView {
    static final KeyMapping KEY = new Keys.Shared("pick_item", KeyPlan.key("pick_item"));
    private static final int IN = 5, OUT = 17;
    private static final float HIP = 12;
    /** Blocks around the feet that the list shows: a little less than the server takes, so none is refused. */
    private static final double NEAR = Pickup.REACH - 0.25;
    private static final ThreadLocal<ByteBuffer> BUFFER = ThreadLocal.withInitial(() -> Engine.buffer(OUT));

    private record Pick(long since, Vec3 spot, boolean right) {}

    private static final Map<Integer, Pick> PICKS = new HashMap<>();

    static void receive(Pickup.Seen seen) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (PICKS.size() > 64) PICKS.clear();
        PICKS.put(seen.body(), new Pick(level.getGameTime(), new Vec3(seen.x(), seen.y(), seen.z()), seen.right()));
    }

    // --- The key -------------------------------------------------------------------

    /** What the key would take: the thing looked at, else the nearest one at the feet. */
    static ItemEntity target(LocalPlayer player) {
        if (!player.isAlive() || Vitals.out(player) || Carry.by(player) != null || HandsView.holds(player)) return null;
        var eye = player.getEyePosition();
        var look = player.getViewVector(1);
        ItemEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (var item : near(player)) {
            var to = item.position().add(0, 0.15, 0).subtract(eye);
            double cos = to.normalize().dot(look);
            double feet = player.distanceToSqr(item);
            // Looked at within a cone, or so close to the feet that it is the one meant.
            double score = cos > 0.82 ? 1 - cos : feet < 1.2 ? 1 + feet : Double.MAX_VALUE;
            if (score < bestScore) {
                best = item;
                bestScore = score;
            }
        }
        return best;
    }

    static String hint(LocalPlayer player) {
        if (player.isShiftKeyDown()) return near(player).isEmpty() ? "" : "auto_pickup";
        return target(player) != null ? "take_item" : null;
    }

    static void press(LocalPlayer player) {
        if (player.isShiftKeyDown()) {
            PacketDistributor.sendToServer(new Pickup.Auto(true));
            return;
        }
        var item = target(player);
        if (item != null) PacketDistributor.sendToServer(new Pickup.Take(item.getId(), Pickup.ANY, true));
    }

    static List<ItemEntity> near(LocalPlayer player) {
        var items = new ArrayList<>(player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(NEAR),
                i -> i.isAlive() && !i.getItem().isEmpty() && player.distanceToSqr(i) <= NEAR * NEAR));
        items.sort(Comparator.comparingDouble(player::distanceToSqr));
        return items;
    }

    // --- The bend ------------------------------------------------------------------

    static void pose(LivingEntity body, HumanoidModel<?> m, float partial) {
        var pick = PICKS.get(body.getId());
        if (pick == null || !Engine.Part.MOTION.ready()) return;
        float t = (body.level().getGameTime() - pick.since + partial) / Pickup.TAKES;
        if (t >= 1 || t < -1) {
            PICKS.remove(body.getId());
            return;
        }
        double yaw = Math.toRadians(Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot));
        var d = pick.spot.subtract(body.getPosition(partial));
        double scale = 16 / body.getScale();
        float right = (float) ((-Math.cos(yaw) * d.x - Math.sin(yaw) * d.z) * scale), ahead = (float) ((-Math.sin(yaw) * d.x + Math.cos(yaw) * d.z) * scale), up = (float) (d.y * scale);
        var buffer = BUFFER.get();
        buffer.asFloatBuffer().put(new float[] {Math.max(0, t), right, up, ahead, pick.right ? 1 : -1}, 0, IN);
        int written = NativeEngine.motionPick(buffer);
        if (written != OUT) {
            Engine.Part.MOTION.failed(written);
            return;
        }
        var o = new float[OUT];
        buffer.asFloatBuffer().get(o);
        float w = o[16];
        if (w <= 0.001f) return;
        float drop = o[0] * w, back = o[1] * w, lean = o[2] * w;
        for (var part : new net.minecraft.client.model.geom.ModelPart[] {m.head, m.body, m.rightArm, m.leftArm}) {
            Motion.around(part, lean, 0, 0);
            part.y += drop;
            part.z += back;
        }
        m.body.xRot += lean;
        m.head.xRot = Mth.lerp(w, m.head.xRot, o[3]);
        for (int i = 0; i < 2; i++) {
            var leg = i == 0 ? m.rightLeg : m.leftLeg;
            leg.y = Mth.lerp(w, leg.y, HIP + o[0]);
            leg.z = Mth.lerp(w, leg.z, o[1]);
            leg.xRot = Mth.lerp(w, leg.xRot, o[4 + i * 2]);
            leg.yRot *= 1 - w;
            leg.zRot *= 1 - w;
            PartPoser.bend(leg, Mth.lerp(w, PartPoser.bendOf(leg), o[5 + i * 2]));
        }
        var picks = pick.right ? m.rightArm : m.leftArm;
        var other = pick.right ? m.leftArm : m.rightArm;
        for (int i = 0; i < 2; i++) {
            var arm = i == 0 ? picks : other;
            int at = 8 + i * 4;
            arm.xRot = Mth.lerp(w, arm.xRot, o[at]);
            arm.yRot = Mth.lerp(w, arm.yRot, o[at + 1]);
            arm.zRot = Mth.lerp(w, arm.zRot, o[at + 2]);
            PartPoser.bend(arm, Mth.lerp(w, PartPoser.bendOf(arm), -o[at + 3]));
        }
    }

    /** Whether someone is bent down for a thing now. */
    static boolean picking(LivingEntity body) {
        return PICKS.containsKey(body.getId());
    }

    // --- The list beside the inventory ---------------------------------------------

    private static final int WIDE = 122, ROW = 20, ROWS = 8, TOP = 14;
    private static int scroll;
    private static ItemEntity dragging;

    private static AbstractContainerScreen<?> shown(Screen screen) {
        var player = Minecraft.getInstance().player;
        if (player == null || !player.isAlive() || player.isSpectator() || !(screen instanceof AbstractContainerScreen<?> a) || screen instanceof CreativeModeInventoryScreen) return null;
        return a;
    }

    /** Left, top, width and height of the list: left of the window, or right of it where there is no room. */
    private static int[] box(AbstractContainerScreen<?> a) {
        int x = a.getGuiLeft() - WIDE - 4;
        if (x < 2) x = a.getGuiLeft() + a.getXSize() + 4;
        return new int[] {x, a.getGuiTop(), WIDE, TOP + ROWS * ROW + 4};
    }

    private static boolean inside(int[] b, double x, double y) {
        return x >= b[0] && x < b[0] + b[2] && y >= b[1] && y < b[1] + b[3];
    }

    /** The thing in the row at the pointer, or null. */
    private static ItemEntity row(int[] b, List<ItemEntity> items, double x, double y) {
        if (!inside(b, x, y) || y < b[1] + TOP) return null;
        int i = (int) (y - b[1] - TOP) / ROW + scroll;
        return i >= 0 && i < items.size() ? items.get(i) : null;
    }

    static void drawPanel(ScreenEvent.Render.Post e) {
        var a = shown(e.getScreen());
        if (a == null) return;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        var items = near(player);
        scroll = Mth.clamp(scroll, 0, Math.max(0, items.size() - ROWS));
        if (dragging != null && !items.contains(dragging)) dragging = null;
        GuiGraphics g = e.getGuiGraphics();
        int[] b = box(a);
        int mx = e.getMouseX(), my = e.getMouseY();
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], 0xD0181A1E);
        g.renderOutline(b[0], b[1], b[2], b[3], 0xFF5A6068);
        g.drawString(mc.font, Component.translatable("realhumancraft.pickup.nearby"), b[0] + 4, b[1] + 3, 0xFFE0E4E8, false);
        boolean carrying = !a.getMenu().getCarried().isEmpty();
        if (items.isEmpty()) g.drawString(mc.font, Component.translatable(carrying ? "realhumancraft.pickup.drop_here" : "realhumancraft.pickup.none"), b[0] + 4, b[1] + TOP + 4, 0xFF8A9098, false);
        ItemEntity hovered = null;
        for (int i = 0; i < ROWS && i + scroll < items.size(); i++) {
            var item = items.get(i + scroll);
            int y = b[1] + TOP + i * ROW;
            boolean over = inside(b, mx, my) && my >= y && my < y + ROW;
            if (over) hovered = item;
            if (over || item == dragging) g.fill(b[0] + 1, y, b[0] + b[2] - 1, y + ROW, item == dragging ? 0x603A6EA5 : 0x40FFFFFF);
            var stack = item.getItem();
            g.renderItem(stack, b[0] + 3, y + 2);
            g.renderItemDecorations(mc.font, stack, b[0] + 3, y + 2);
            var name = mc.font.plainSubstrByWidth(stack.getHoverName().getString(), b[2] - 26);
            g.drawString(mc.font, name, b[0] + 23, y + 6, 0xFFE8ECF0, false);
        }
        if (items.size() > ROWS) {
            int track = ROWS * ROW, bar = Math.max(8, track * ROWS / items.size());
            int at = b[1] + TOP + (track - bar) * scroll / Math.max(1, items.size() - ROWS);
            g.fill(b[0] + b[2] - 3, at, b[0] + b[2] - 1, at + bar, 0xFF8A9098);
        }
        // Something from the inventory held over the list: letting go puts it on the ground.
        if (carrying && inside(b, mx, my)) g.renderOutline(b[0], b[1], b[2], b[3], 0xFFE8C040);
        if (dragging != null) {
            g.pose().translate(0, 0, 100);
            g.renderItem(dragging.getItem(), mx - 8, my - 8);
            g.renderItemDecorations(mc.font, dragging.getItem(), mx - 8, my - 8);
        } else if (hovered != null && !carrying) {
            g.renderTooltip(mc.font, hovered.getItem(), mx, my);
        }
        g.pose().popPose();
    }

    static void pressPanel(ScreenEvent.MouseButtonPressed.Pre e) {
        var a = shown(e.getScreen());
        if (a == null || e.getButton() != 0 || !a.getMenu().getCarried().isEmpty()) return;
        int[] b = box(a);
        if (!inside(b, e.getMouseX(), e.getMouseY())) return;
        var item = row(b, near(Minecraft.getInstance().player), e.getMouseX(), e.getMouseY());
        if (item != null && Screen.hasShiftDown()) PacketDistributor.sendToServer(new Pickup.Take(item.getId(), Pickup.ANY, false));
        else dragging = item;
        e.setCanceled(true);
    }

    static void releasePanel(ScreenEvent.MouseButtonReleased.Pre e) {
        var a = shown(e.getScreen());
        if (a == null || e.getButton() != 0) return;
        var mc = Minecraft.getInstance();
        int[] b = box(a);
        if (dragging != null) {
            var slot = a.getSlotUnderMouse();
            if (slot != null && slot.container instanceof Inventory) PacketDistributor.sendToServer(new Pickup.Take(dragging.getId(), slot.getContainerSlot(), false));
            else if (inside(b, e.getMouseX(), e.getMouseY())) PacketDistributor.sendToServer(new Pickup.Take(dragging.getId(), Pickup.ANY, false));
            dragging = null;
            e.setCanceled(true);
            return;
        }
        // Dragged out of the inventory and let go over the list: down on the ground.
        if (!a.getMenu().getCarried().isEmpty() && inside(b, e.getMouseX(), e.getMouseY()) && mc.gameMode != null) {
            mc.gameMode.handleInventoryMouseClick(a.getMenu().containerId, -999, 0, ClickType.PICKUP, mc.player);
            e.setCanceled(true);
        }
    }

    static void scrollPanel(ScreenEvent.MouseScrolled.Pre e) {
        var a = shown(e.getScreen());
        if (a == null || !inside(box(a), e.getMouseX(), e.getMouseY())) return;
        scroll = Math.max(0, scroll - (int) Math.signum(e.getScrollDeltaY()));
        e.setCanceled(true);
    }

    private PickView() {}
}
