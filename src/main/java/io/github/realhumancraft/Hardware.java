package io.github.realhumancraft;

import com.mojang.blaze3d.platform.GlUtil;

/** The graphics card that draws the game. */
final class Hardware {
    static final String RENDERER = GlUtil.getRenderer();
    /** Built into the processor; laptops with two cards often draw on this one unless told otherwise. */
    static final boolean INTEGRATED = RENDERER.contains("Intel") && !RENDERER.contains("Arc") || RENDERER.contains("Radeon Graphics") || RENDERER.contains("Radeon(TM) Graphics");

    private Hardware() {}
}
