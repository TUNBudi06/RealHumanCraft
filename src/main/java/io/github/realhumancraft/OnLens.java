package io.github.realhumancraft;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

/** Blood that hit your face, seen until it runs off or you wipe it. */
final class OnLens {
    static final KeyMapping WIPE = new Keys.Shared("face", InputConstants.KEY_G);
    private static final ResourceLocation PICTURE = Injuries.id("textures/misc/blood.png");
    /** Ticks a splat stays, and most of them at once. */
    private static final int STAYS = 160, MOST = 24;

    /** Place as shares of the screen, size as a share of its height. */
    private static final class Splat {
        float x, y, size;
        int tile, color, age;
    }

    private static final List<Splat> SPLATS = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();

    static void splash(float volume, int color) {
        if (!ClientConfig.LENS.get() || ClientConfig.BLOOD.get() == 0) return;
        for (int i = 0; i < Math.min(6, 1 + volume / 6); i++) {
            var s = new Splat();
            // Towards the edges, so that you can still see.
            float a = RANDOM.nextFloat() * 6.2832f, far = 0.3f + 0.2f * RANDOM.nextFloat();
            s.x = 0.5f + far * (float) Math.cos(a);
            s.y = 0.5f + far * (float) Math.sin(a);
            s.size = 0.04f + 0.09f * RANDOM.nextFloat();
            s.tile = RANDOM.nextInt(3);
            s.color = color;
            if (SPLATS.size() >= MOST) SPLATS.removeFirst();
            SPLATS.add(s);
        }
    }

    static void tick(Minecraft mc) {
        SPLATS.removeIf(s -> ++s.age > STAYS || mc.player == null || mc.player.isUnderWater());
    }

    static boolean bloodied() {
        return !SPLATS.isEmpty();
    }

    /** The arm comes up over the face; everyone else sees it swing. */
    static void wipe(Player player) {
        if (SPLATS.isEmpty()) return;
        player.swing(InteractionHand.MAIN_HAND);
        SPLATS.clear();
    }

    static void draw(GuiGraphics g) {
        if (SPLATS.isEmpty() || Minecraft.getInstance().options.hideGui) return;
        RenderSystem.enableBlend();
        int wide = g.guiWidth(), high = g.guiHeight();
        for (var s : SPLATS) {
            int size = (int) (s.size * high);
            // It runs down a little as it goes.
            int x = (int) (s.x * wide) - size / 2, y = (int) (s.y * high + s.age * 0.05f) - size / 2;
            g.setColor((s.color >> 16 & 255) / 255f, (s.color >> 8 & 255) / 255f, (s.color & 255) / 255f, 0.8f * Math.min(1, (STAYS - s.age) / 60f));
            g.blit(PICTURE, x, y, size, size, s.tile * 32, 0, 32, 32, 128, 32);
        }
        g.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    private OnLens() {}
}
