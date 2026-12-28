package io.github.realhumancraft;

import com.mojang.blaze3d.platform.GlUtil;
import java.util.Arrays;
import org.lwjgl.opengl.ATIMeminfo;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.NVXGPUMemoryInfo;

/** The graphics card that draws the game. */
final class Hardware {
    static final String RENDERER = GlUtil.getRenderer();
    /** Built into the processor; laptops with two cards often draw on this one unless told otherwise. */
    static final boolean INTEGRATED = RENDERER.contains("Intel") && !RENDERER.contains("Arc") || RENDERER.contains("Radeon Graphics") || RENDERER.contains("Radeon(TM) Graphics");
    /** Its own memory in megabytes; 0 when it has none or doesn't tell. */
    static final int MEMORY = memory();
    private static int memory() {
        var can = GL.getCapabilities();
        int kilobytes = INTEGRATED ? 0 : can.GL_NVX_gpu_memory_info ? GL11.glGetInteger(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_DEDICATED_VIDMEM_NVX) : 0;
        if (!INTEGRATED && can.GL_ATI_meminfo) {
            // The first of four numbers is what is still free, which is close enough at the start.
            int[] free = new int[4];
            GL11.glGetIntegerv(ATIMeminfo.GL_TEXTURE_FREE_MEMORY_ATI, free);
            kilobytes = free[0];
        }
        return kilobytes / 1024;
    }

    /** Which of the cards for calculations draws the game, or -1 when none of them looks like it. */
    static int drawing() {
        var cards = Ragdolls.cards;
        if (cards == null) return -1;
        // OpenGL and Vulkan call the same card by names that only begin alike.
        for (int i = 0; i < cards.length; i++) if (RENDERER.contains(cards[i].substring(1).split(" \\(")[0]) && cards[i].startsWith("i") == INTEGRATED) return i;
        for (int i = 0; i < cards.length; i++) if (cards[i].startsWith("i") == INTEGRATED) return i;
        return -1;
    }

    /** The picture comes from the card inside the processor although there is a better one. */
    static boolean wrongCard() {
        return INTEGRATED && Ragdolls.cards != null && Arrays.stream(Ragdolls.cards).anyMatch(c -> c.startsWith("d"));
    }

    private Hardware() {}
}
