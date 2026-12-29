package io.github.realhumancraft;

import static io.github.realhumancraft.Wear.CLIP;
import static io.github.realhumancraft.Wear.CLOTH;
import static io.github.realhumancraft.Wear.STRAP;
import static io.github.realhumancraft.Wear.WHITE;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The bag on the back, and its place in the inventory above the wrists. */
final class BagView extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final int LEATHER = 6, SLOT_X = 77, SLOT_Y = 8;

    BagView(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float a, float b, float partial, float c, float d, float e) {
        if (player.isInvisible() || !(Bags.worn(player).getItem() instanceof Bags.Bag bag)) return;
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(Wear.PICTURE));
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        int tile = bag.rows == 1 ? CLOTH : bag.rows == 2 ? LEATHER : CLIP;
        float half = 2.6f + 0.5f * bag.rows, top = 4 - bag.rows, deep = 2 + 0.5f * bag.rows;
        // Over a chestplate, which stands a pixel off.
        float back = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? 2.3f : 3.2f;
        // Models are drawn upside down: y runs down from the neck, +z out of the back.
        Wear.box(pose, out, light, -half, top, back, half, 11, back + deep, tile, -1);
        Wear.box(pose, out, light, -half - 0.1f, top - 0.2f, back, half + 0.1f, top + 3, back + deep + 0.2f, tile, 0xFFD8D8D8);
        Wear.box(pose, out, light, -0.6f, top + 2.4f, back + deep + 0.2f, 0.6f, top + 3.8f, back + deep + 0.5f, STRAP, -1);
        if (bag.rows == 3) {
            // The white cross of a paramedic.
            Wear.box(pose, out, light, -0.7f, 5, back + deep, 0.7f, 9.4f, back + deep + 0.25f, WHITE, -1);
            Wear.box(pose, out, light, -2.2f, 6.5f, back + deep, 2.2f, 7.9f, back + deep + 0.25f, WHITE, -1);
        }
        // The straps over the shoulders.
        for (int side = -1; side < 2; side += 2) {
            Wear.box(pose, out, light, side * 2.4f - 0.5f, -0.4f, -back - 0.1f, side * 2.4f + 0.5f, 0, back + 0.2f, STRAP, -1);
            Wear.box(pose, out, light, side * 2.4f - 0.5f, 0, -back - 0.1f, side * 2.4f + 0.5f, 7, -back + 0.2f, STRAP, -1);
        }
        pose.popPose();
    }

    private static boolean under(double x, double y) {
        return x >= SLOT_X - 1 && x < SLOT_X + 17 && y >= SLOT_Y - 1 && y < SLOT_Y + 17;
    }

    static void onRender(ContainerScreenEvent.Render.Foreground e) {
        if (!(e.getContainerScreen() instanceof InventoryScreen screen)) return;
        var g = e.getGuiGraphics();
        var mc = Minecraft.getInstance();
        g.blit(InventoryScreen.INVENTORY_LOCATION, SLOT_X - 1, SLOT_Y - 1, 7, 83, 18, 18);
        var bag = Bags.worn(mc.player);
        g.renderItem(bag, SLOT_X, SLOT_Y);
        int x = e.getMouseX() - screen.getGuiLeft(), y = e.getMouseY() - screen.getGuiTop();
        if (!under(x, y)) return;
        g.fill(SLOT_X, SLOT_Y, SLOT_X + 16, SLOT_Y + 16, 0x80FFFFFF);
        if (!mc.player.containerMenu.getCarried().isEmpty()) return;
        if (bag.isEmpty()) g.renderTooltip(mc.font, net.minecraft.network.chat.Component.translatable("realhumancraft.bag.slot"), x, y);
        else g.renderTooltip(mc.font, bag, x, y);
    }

    static void onClick(ScreenEvent.MouseButtonPressed.Pre e) {
        if (!(e.getScreen() instanceof InventoryScreen screen) || !under(e.getMouseX() - screen.getGuiLeft(), e.getMouseY() - screen.getGuiTop())) return;
        PacketDistributor.sendToServer(new Bags.Swap());
        e.setCanceled(true);
    }
}
