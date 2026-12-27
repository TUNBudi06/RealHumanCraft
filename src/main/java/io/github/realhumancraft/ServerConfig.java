package io.github.realhumancraft;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Rules of the world; the server decides them for everyone. */
final class ServerConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue KEEP_DISABILITIES;
    static final ModConfigSpec.DoubleValue HEALING_SPEED;
    static final ModConfigSpec.BooleanValue SCARS_FADE, MILK_CURES_POISON;
    static final ModConfigSpec.IntValue ZOMBIE_MINUTES, BANDWIDTH, BODY_MEMORY;

    static {
        var b = new ModConfigSpec.Builder();
        b.translation("realhumancraft.configuration.keepDisabilities");
        KEEP_DISABILITIES = b.comment("Lost limbs and other lasting damage stay after you respawn").define("keepDisabilities", true);
        b.translation("realhumancraft.configuration.healingSpeed");
        HEALING_SPEED = b.comment("How fast bodies heal; 2 is twice as fast").defineInRange("healingSpeed", 1.0, 0, 20);
        b.translation("realhumancraft.configuration.scarsFade");
        SCARS_FADE = b.comment("Scars slowly disappear instead of staying forever").define("scarsFade", false);
        b.translation("realhumancraft.configuration.milkCuresPoison");
        MILK_CURES_POISON = b.comment("Milk takes away all poison, as in Minecraft").define("milkCuresPoison", false);
        b.translation("realhumancraft.configuration.zombieMinutes");
        ZOMBIE_MINUTES = b.comment("Minutes from zombie infection to death").defineInRange("zombieMinutes", 40, 1, 1000);
        b.translation("realhumancraft.configuration.bandwidth");
        BANDWIDTH = b.comment("Most kilobytes per second sent to each player about other bodies; near ones go first").defineInRange("bandwidth", 32, 1, 10000);
        b.translation("realhumancraft.configuration.bodyMemory");
        BODY_MEMORY = b.comment("Most megabytes for the wounds of creatures; the ones hurt longest ago heal at once when there are more").defineInRange("bodyMemory", 16, 1, 1024);
        SPEC = b.build();
    }

    private ServerConfig() {}
}
