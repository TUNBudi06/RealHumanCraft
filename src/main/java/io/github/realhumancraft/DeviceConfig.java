package io.github.realhumancraft;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What belongs to this computer, whether it runs a client, a server or both. */
final class DeviceConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.IntValue WORKERS, TICK_LIMIT;
    static final ModConfigSpec.BooleanValue ADAPTIVE;
    static final ModConfigSpec.EnumValue<PerfLog.Level> PERF_LOG;

    static {
        var b = new ModConfigSpec.Builder();
        b.translation("realhumancraft.configuration.workers");
        WORKERS = b.comment("Processor threads for this mod; 0 takes as many as this computer can spare").defineInRange("workers", 0, 0, 64);
        b.translation("realhumancraft.configuration.adaptive");
        ADAPTIVE = b.comment("Less detail while the game is slow, and all of it back when there is time").define("adaptive", true);
        b.translation("realhumancraft.configuration.tickLimit");
        TICK_LIMIT = b.comment("Milliseconds of a server tick above which detail goes down; the game gets slow at 50").defineInRange("tickLimit", 40, 5, 50);
        b.translation("realhumancraft.configuration.performanceLog");
        PERF_LOG = b.comment("What goes into logs/realhumancraft-perf.log").defineEnum("performanceLog", PerfLog.Level.SHORT);
        SPEC = b.build();
    }

    private DeviceConfig() {}
}
