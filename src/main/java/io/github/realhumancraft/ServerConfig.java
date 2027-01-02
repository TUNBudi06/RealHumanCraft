package io.github.realhumancraft;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Rules of the world; the server decides them for everyone. */
final class ServerConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue KEEP_DISABILITIES, AUTO_PICKUP, VILLAGE_BUILDS, VILLAGER_DAYS, MAGIC_HEALING;
    static final ModConfigSpec.DoubleValue BEE_ALLERGY, HEALING_SPEED, DYING_SECONDS, PATROL_WINS, GUARD_SHARE;
    static final ModConfigSpec.BooleanValue VILLAGE_GUARDS, SCARS_FADE, MILK_CURES_POISON, TUMBLES, CUT_PLACES, ZOMBIE_AI, HORDES, SUN_BURNS, SUN_BLINDS, ZOMBIES_RISE, RUST_PATHS, COMBAT, TIE_PLAYERS, CLEVER, RUST_AI;
    static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> RUST_AI_KINDS, RUST_AI_MORE, RUST_AI_VANILLA, RUST_AI_FARM;
    static final ModConfigSpec.IntValue DAY_MINUTES, NIGHT_MINUTES, ZOMBIE_BITES, ZOMBIES_NEAR, ZOMBIE_MINUTES, BANDWIDTH, BODY_MEMORY, PIECES, PIECE_MINUTES, CORPSE_MINUTES, CORPSES, GHOST_MINUTES;

    static {
        var b = new ModConfigSpec.Builder();
        b.translation("realhumancraft.configuration.keepDisabilitiesOnRespawn");
        KEEP_DISABILITIES = b.comment("Lost limbs and other lasting damage stay on the new body after you respawn. Off, a respawn is a new and healthy body;"
                + " a ghost brought back to life keeps its own body, wounds and all, either way").define("keepDisabilitiesOnRespawn", false);
        b.translation("realhumancraft.configuration.healingSpeed");
        HEALING_SPEED = b.comment("How fast bodies heal; 2 is twice as fast").defineInRange("healingSpeed", 1.0, 0, 20);
        b.translation("realhumancraft.configuration.scarsFade");
        SCARS_FADE = b.comment("Scars slowly disappear instead of staying forever").define("scarsFade", false);
        b.translation("realhumancraft.configuration.milkCuresPoison");
        MILK_CURES_POISON = b.comment("Milk takes away all poison, as in Minecraft").define("milkCuresPoison", false);
        b.translation("realhumancraft.configuration.beeAllergyPercent");
        BEE_ALLERGY = b.comment("Percent of players who are allergic to bee stings; 0 for nobody").defineInRange("beeAllergyPercent", 5.0, 0, 100);
        b.translation("realhumancraft.configuration.zombieMinutes");
        b.translation("realhumancraft.configuration.dayMinutes");
        DAY_MINUTES = b.comment("Real minutes that a day lasts; 10 as in Minecraft").defineInRange("dayMinutes", 60, 10, 600);
        b.translation("realhumancraft.configuration.nightMinutes");
        NIGHT_MINUTES = b.comment("Real minutes that a night lasts; 10 as in Minecraft").defineInRange("nightMinutes", 30, 10, 600);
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
        b.translation("realhumancraft.configuration.hordes");
        HORDES = b.comment("Few zombies spawn on their own; hordes come for blood, noise and the dead").define("hordes", true);
        b.translation("realhumancraft.configuration.zombiesBurnInSun");
        SUN_BURNS = b.comment("Zombies catch fire in the sun as in the game itself; off, the sun only dazzles them blind").define("zombiesBurnInSun", false);
        b.translation("realhumancraft.configuration.zombiesSunBlind");
        SUN_BLINDS = b.comment("Direct sunlight dazzles zombies blind: they only hear and smell until they are out of it").define("zombiesSunBlind", true);
        b.translation("realhumancraft.configuration.villageGuards");
        VILLAGE_GUARDS = b.comment("Villages with a bell keep villagers as guards, who walk rounds day and night, ring the bell and fight zombies").define("villageGuards", true);
        b.translation("realhumancraft.configuration.patrolWinChance");
        PATROL_WINS = b.comment("How often a village's guards beat an ordinary zombie raid: the village keeps and trains just enough guards for it."
                + " A bigger horde than it is used to can still beat it; a village with an iron golem wins more often").defineInRange("patrolWinChance", 0.76, 0.05, 0.99);
        b.translation("realhumancraft.configuration.guardShare");
        GUARD_SHARE = b.comment("Most of a village's grown villagers that may be guards at once").defineInRange("guardShare", 0.5, 0, 1);
        b.translation("realhumancraft.configuration.zombiesNear");
        ZOMBIES_NEAR = b.comment("Zombies in one area from which no more spawn on their own").defineInRange("zombiesNear", 2, 0, 64);
        b.translation("realhumancraft.configuration.zombiesRise");
        ZOMBIES_RISE = b.comment("Players who die of the zombie infection get up as zombies").define("zombiesRise", false);
        b.translation("realhumancraft.configuration.rustPaths");
        RUST_PATHS = b.comment("Zombies walk to noises and smells by the path search in Rust instead of the game's own").define("rustPaths", true);
        b.translation("realhumancraft.configuration.rustAi");
        RUST_AI = b.comment("Mobs are run by Rust altogether instead of by the game's own goals, except the kinds in rustAiVanillaKinds").define("rustAi", true);
        b.translation("realhumancraft.configuration.rustAiKinds");
        RUST_AI_KINDS = b.comment("No longer used: a kind taken out of this list is moved to rustAiVanillaKinds")
                .defineListAllowEmpty("rustAiKinds", java.util.List.of("minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager"), () -> "minecraft:zombie", o -> o instanceof String);
        // The two lists of earlier builds stay defined only so that a choice made in them is carried over.
        b.translation("realhumancraft.configuration.rustAiMoreKinds");
        RUST_AI_MORE = b.comment("No longer used, like rustAiKinds")
                .defineListAllowEmpty("rustAiMoreKinds", java.util.List.of("minecraft:skeleton", "minecraft:stray", "minecraft:bogged", "minecraft:wither_skeleton",
                        "minecraft:creeper", "minecraft:spider", "minecraft:cave_spider"), () -> "minecraft:skeleton", o -> o instanceof String);
        b.translation("realhumancraft.configuration.rustAiVanillaKinds");
        RUST_AI_VANILLA = b.comment("Kinds left on the game's own AI, such as minecraft:witch").defineListAllowEmpty("rustAiVanillaKinds", java.util.List.of(), () -> "minecraft:zombie", o -> o instanceof String);
        b.translation("realhumancraft.configuration.rustAiFarmKinds");
        RUST_AI_FARM = b.comment("No longer used: every kind is Rust's unless it is in rustAiVanillaKinds")
                .defineListAllowEmpty("rustAiFarmKinds", java.util.List.of(), () -> "minecraft:cow", o -> o instanceof String);
        b.translation("realhumancraft.configuration.combat");
        COMBAT = b.comment("Blows wind up and the blade hits what it meets; off for Minecraft's own attack").define("combat", true);
        b.translation("realhumancraft.configuration.autoPickup");
        AUTO_PICKUP = b.comment("Walking over things on the ground picks them up, as in Minecraft. Off, they are taken with the pick-up key or from the list beside the inventory;"
                + " each player can still turn it on for themselves with sneak and the pick-up key").define("autoPickup", false);
        b.translation("realhumancraft.configuration.villageBuilds");
        VILLAGE_BUILDS = b.comment("A village with no bed to spare builds a house: one villager fells trees for the wood and puts the house up block by block").define("villageBuilds", true);
        b.translation("realhumancraft.configuration.magicHealing");
        MAGIC_HEALING = b.comment("Instant Health grows back one lost limb and an enchanted golden apple heals everything, limbs included. Off for a realistic world, where they only heal as in Minecraft").define("magicHealing", true);
        b.translation("realhumancraft.configuration.villagerDays");
        VILLAGER_DAYS = b.comment("Villagers follow what Rust says they would rather do where it differs from the game's own day: they rest when worn out, work as long as their diligence says, meet at the bell when lonely and go to water to drink and wash").define("villagerDays", true);
        b.translation("realhumancraft.configuration.tiePlayers");
        TIE_PLAYERS = b.comment("Whether players who are knocked out or held can have their hands tied").define("tiePlayers", true);
        b.translation("realhumancraft.configuration.cleverMobs");
        CLEVER = b.comment("Armed skeletons, piglins and illagers read your blows, take turns and flee when badly hurt").define("cleverMobs", true);
        SPEC = b.build();
    }

    /** A kind taken out of an old list stays on vanilla; the old list is then filled again, so it is asked only once. */
    static void migrate() {
        var vanilla = new java.util.ArrayList<String>(RUST_AI_VANILLA.get());
        boolean moved = false;
        for (var old : java.util.List.of(RUST_AI_KINDS, RUST_AI_MORE)) {
            var left = old.getDefault().stream().filter(k -> !old.get().contains(k)).toList();
            if (left.isEmpty()) continue;
            left.stream().filter(k -> !vanilla.contains(k)).forEach(vanilla::add);
            old.set(old.getDefault());
            moved = true;
        }
        if (moved) RUST_AI_VANILLA.set(vanilla);
    }

    private ServerConfig() {}
}
