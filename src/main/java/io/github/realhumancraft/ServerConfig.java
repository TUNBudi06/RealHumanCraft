package io.github.realhumancraft;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Rules of the world; the server decides them for everyone. */
final class ServerConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue KEEP_DISABILITIES;
    static final ModConfigSpec.DoubleValue HEALING_SPEED, DYING_SECONDS;
    static final ModConfigSpec.BooleanValue SCARS_FADE, MILK_CURES_POISON, TUMBLES, CUT_PLACES, ZOMBIE_AI;
    static final ModConfigSpec.IntValue ZOMBIE_BITES, ZOMBIE_MINUTES, BANDWIDTH, BODY_MEMORY, PIECES, PIECE_MINUTES, CORPSE_MINUTES, CORPSES, GHOST_MINUTES;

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
        b.translation("realhumancraft.configuration.dyingSeconds");
        DYING_SECONDS = b.comment("Seconds in which dying muscles still react; 0 lets everyone fall like a sack, which costs less").defineInRange("dyingSeconds", 2.5, 0, 20);
        b.translation("realhumancraft.configuration.corpseMinutes");
        CORPSE_MINUTES = b.comment("Minutes a corpse stays in the world, where it can be dragged and carried; 0 for as short as in Minecraft").defineInRange("corpseMinutes", 10, 0, 600);
        b.translation("realhumancraft.configuration.corpses");
        CORPSES = b.comment("Most corpses in each dimension; the oldest disappear first").defineInRange("corpses", 24, 0, 200);
        b.translation("realhumancraft.configuration.ghostMinutes");
        GHOST_MINUTES = b.comment("Minutes in which dead players can float around their corpse and be brought back to life; 0 for never").defineInRange("ghostMinutes", 5, 0, 600);
        b.translation("realhumancraft.configuration.tumbles");
        TUMBLES = b.comment("People can be knocked over, stumble, and be thrown from vehicles").define("tumbles", true);
        b.translation("realhumancraft.configuration.cutPlaces");
        CUT_PLACES = b.comment("Limbs come off at the shoulder, elbow, wrist and everywhere between; off for only their middle").define("cutPlaces", true);
        b.translation("realhumancraft.configuration.pieces");
        PIECES = b.comment("Most severed parts lying in each dimension; the oldest disappear first. 0 for none").defineInRange("pieces", 24, 0, 200);
        b.translation("realhumancraft.configuration.pieceMinutes");
        PIECE_MINUTES = b.comment("Minutes a severed part stays in the world").defineInRange("pieceMinutes", 10, 1, 600);
        b.translation("realhumancraft.configuration.zombieBites");
        ZOMBIE_BITES = b.comment("Zombie bites that start the infection").defineInRange("zombieBites", 3, 1, 20);
        b.translation("realhumancraft.configuration.zombieAi");
        ZOMBIE_AI = b.comment("Zombies see, hear, smell, gather, grab and bite with this mod's own mind").define("zombieAi", true);
        SPEC = b.build();
    }

    private ServerConfig() {}
}
