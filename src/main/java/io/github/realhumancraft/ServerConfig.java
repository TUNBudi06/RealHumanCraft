package io.github.realhumancraft;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Rules of the world; the server decides them for everyone. */
final class ServerConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue KEEP_DISABILITIES;
    static final ModConfigSpec.DoubleValue HEALING_SPEED;

    static {
        var b = new ModConfigSpec.Builder();
        b.translation("realhumancraft.configuration.keepDisabilities");
        KEEP_DISABILITIES = b.comment("Lost limbs and other lasting damage stay after you respawn").define("keepDisabilities", false);
        b.translation("realhumancraft.configuration.healingSpeed");
        HEALING_SPEED = b.comment("How fast bodies heal; 2 is twice as fast").defineInRange("healingSpeed", 1.0, 0, 20);
        SPEC = b.build();
    }

    private ServerConfig() {}
}
