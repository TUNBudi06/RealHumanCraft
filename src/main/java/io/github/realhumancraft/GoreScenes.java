package io.github.realhumancraft;

import static io.github.realhumancraft.DevChecks.ARM_OFF;
import static io.github.realhumancraft.DevChecks.CLOSE;
import static io.github.realhumancraft.DevChecks.TREAT;

import io.github.realhumancraft.DevChecks.Scene;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pictures of wounds, stumps and what came off; see {@link DevChecks}. */
final class GoreScenes {
    private static final String CLEAN = "kill @e[type=!player]", DAY = "time set 2000", SWEEP = "bodysim corpses clear", CLEAR = "fill ~-9 ~ ~-9 ~9 ~4 ~9 minecraft:air";

    /** Creatures side by side in front of the player, each cut at another place. */
    private static String[] row(double far, String... cuts) {
        List<String> all = new ArrayList<>(List.of("gore ALL", DAY, CLEAN, SWEEP, CLEAR));
        for (int i = 0; i < cuts.length; i++) {
            String[] words = cuts[i].split(" ");
            all.add(String.format(Locale.ROOT, "summon %s ~%.2f ~ ~%.2f {NoAI:1b,Silent:1b,Tags:[\"k%d\"],Rotation:[180f,0f]}", words[0], (cuts.length - 1) * 0.5 - i, far, i));
            for (int w = 1; w < words.length; w++) all.add("bodysim amputate %s @e[tag=k%d,limit=1]".formatted(words[w], i));
        }
        return all.toArray(String[]::new);
    }

    /** Husks side by side, each with one wound, and the player with some of them on the arm. */
    private static String[] hurt(String mine, String... hits) {
        List<String> all = new ArrayList<>(List.of("gore ALL", DAY, SWEEP, CLEAR, "bodysim heal"));
        for (int i = 0; i < hits.length; i++) {
            all.add(String.format(Locale.ROOT, "summon husk ~%.2f ~ ~2.2 {NoAI:1b,Invulnerable:1b,Silent:1b,Tags:[\"k%d\"],Rotation:[180f,0f]}", (hits.length - 1) * 0.55 - i * 1.1, i));
            all.add("bodysim hit " + hits[i] + " @e[tag=k" + i + ",limit=1]");
        }
        all.add("bodysim hit " + mine);
        return all.toArray(String[]::new);
    }

    private static String[] step(String words) {
        return new String[] {DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "summon villager ~ ~ ~1.6 {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[180f,0f]}", DevChecks.DRAW + words};
    }

    private static Scene film(String name, int ticks, String cause) {
        return new Scene(name, ticks, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "attribute @s minecraft:generic.knockback_resistance base set 1", "item replace entity @s weapon.mainhand with minecraft:iron_sword", cause);
    }

    /** A blow or a stance against a husk: {@code what} is held, {@code strikes} asked one after the other. */
    private static Scene fight(String name, int ticks, String what, String strikes) {
        return new Scene("fight_" + name, ticks, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "gamemode survival", "item replace entity @s weapon.mainhand with " + what,
                "summon husk ~ ~ ~" + (strikes.length() == 1 || what.endsWith("air") && strikes.equals("-1") ? "2" : "1.5") + " {NoAI:1b,Silent:1b,Rotation:[180f,0f]}", "summon armor_stand ~-3 ~1.2 ~0.7 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[-90f,8f]}",
                strikes.isEmpty() ? "gore ALL" : DevChecks.STRIKE + strikes);
    }

    /** Throwing, holding and rope: someone {@code far} ahead who does nothing of their own, and a script of keys. */
    private static Scene hands(String name, int ticks, String what, String who, float far, String words) {
        return new Scene("fight_" + name, ticks, "close", "gore ALL", DAY, "wipe", CLEAR, "bodysim heal", "gamemode survival", "item replace entity @s weapon.mainhand with " + what,
                "summon " + who + " ~ ~ ~" + far + " {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[" + (name.equals("choke") ? "0f" : "180f") + ",0f]}",
                "summon armor_stand " + (name.equals("tied_me") || name.equals("tied_walk") ? "~ ~1.1 ~-2.6 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[0f,8f]}" : name.startsWith("tied") ? "~ ~1.1 ~3.2 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[180f,8f]}" : "~-" + (name.startsWith("throw") || name.startsWith("line") || name.equals("cancel") ? "5 ~1.2 ~1.4" : name.equals("collar") ? "4.5 ~1.2 ~1.4" : name.equals("choked") || name.equals("stamp") || name.equals("backbutt") ? "3 ~1.2 ~-0.4" : "3 ~1.2 ~0.7") + " {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[-90f,8f]}"),
                DevChecks.STRIKE + words);
    }

    /** Five hundred swords on the ground in view, to see what drawing them costs. */
    private static final String[] MIXED = {"iron_sword", "iron_axe", "apple", "bread", "cooked_beef", "bucket", "potion", "book", "iron_ingot", "stick"};

    private static String[] heap() {
        String[] all = new String[501];
        for (int i = 0; i < 500; i++) {
            // The delay of 32767 keeps like ones from joining into one stack.
            all[i] = String.format(Locale.ROOT, "summon item ~%.2f ~0.3 ~%.2f {PickupDelay:32767,Item:{id:\"minecraft:%s\"}}", (i % 25 - 12) * 0.45, 2.5 + (i / 25) * 0.5, MIXED[i % MIXED.length]);
        }
        all[500] = "low";
        return all;
    }

    /** Items hung in the air, as an item frame draws them. */
    private static String[] row3d(double far, String... items) {
        String[] all = new String[items.length];
        for (int i = 0; i < items.length; i++) {
            all[i] = String.format(Locale.ROOT, "summon item_display ~%.2f ~1.45 ~%.2f {item:{id:\"minecraft:%s\",count:1},item_display:\"fixed\",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[0.6f,0.6f,0.6f]}}",
                    (items.length - 1) * 0.33 - i * 0.66, far, items[i]);
        }
        return all;
    }

    /** How one moves oneself, seen from the side: what is held, a script of keys, and what is set up before. */
    private static Scene moves(String name, int ticks, String what, String words, String... before) {
        List<String> all = new ArrayList<>(List.of("close", "gore ALL", DAY, "wipe", CLEAR, "bodysim heal", "gamemode survival",
                "item replace entity @s weapon.mainhand with " + what,
                // Whoever goes somewhere needs more room to be seen in.
                "summon armor_stand " + (name.equals("crawl_top") ? "~-2.8 ~1.7 ~1.2 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[-90f,34f]}" : (name.equals("jump_run") || name.equals("land_roll") ? "~-7 ~1 ~5" : name.startsWith("side_") ? "~-2.2 ~1.1 ~0.6" : "~-3.4 ~0.3 ~0.7") + " {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[-90f,6f]}")));
        all.addAll(List.of(before));
        all.add(DevChecks.STRIKE + words);
        return new Scene("fight_" + name, ticks, all.toArray(String[]::new));
    }

    /** Husks with their whole AI coming for the viewer over what {@code built} puts up, seen from the side and above. */
    private static Scene mobs(String name, int ticks, int husks, int far, String... built) {
        List<String> all = new ArrayList<>(List.of("close", "gore ALL", DAY, "wipe", CLEAR,
                "fill ~-9 ~ ~-2 ~9 ~5 ~18 minecraft:air", "fill ~-9 ~-3 ~-2 ~9 ~-2 ~18 minecraft:dirt", "fill ~-9 ~-1 ~-2 ~9 ~-1 ~18 minecraft:grass_block", "bodysim heal", "gamemode survival", "item replace entity @s weapon.mainhand with minecraft:air",
                "summon armor_stand ~-10 ~6 ~7 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[-90f,34f]}"));
        all.addAll(List.of(built));
        for (int i = 0; i < husks; i++) all.add(String.format(Locale.ROOT, "summon husk ~%.1f ~ ~%.1f {Silent:1b,CanPickUpLoot:0b}", husks == 1 ? 0 : i % 4 * 1.1 - 1.6, far + i / 4 * 1.0));
        all.add(DevChecks.STRIKE + "w");
        return new Scene("fight_ai_" + name, ticks, all.toArray(String[]::new));
    }

    /** Up walls, off them and onto seats, seen from the side; whatever an earlier one built goes first. */
    private static Scene perch(String name, int ticks, double eyes, String words, String... before) {
        List<String> all = new ArrayList<>(List.of("close", "gore ALL", DAY, "tp @e[type=!player] ~ -500 ~", CLEAN, SWEEP,
                "fill ~-9 ~-5 ~-9 ~9 ~6 ~9 minecraft:air replace minecraft:stone_bricks", "fill ~-9 ~-5 ~-9 ~9 ~6 ~9 minecraft:air replace #minecraft:stairs",
                "fill ~-9 ~-5 ~-9 ~9 ~6 ~9 minecraft:air replace #minecraft:slabs", "execute at @s positioned over motion_blocking align xz run tp @s ~0.5 ~ ~0.5", CLEAR,
                "bodysim heal", "gamemode survival", "item replace entity @s weapon.mainhand with minecraft:air", "item replace entity @s armor.chest with minecraft:air",
                "item replace entity @s armor.legs with minecraft:air"));
        all.addAll(List.of(before));
        // After whatever lifted the player, so that the camera is level with what happens.
        all.add("summon armor_stand ~-4.8 ~" + eyes + " ~0.6 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[-90f,0f]}");
        all.add(DevChecks.STRIKE + words);
        return new Scene("fight_" + name, ticks, all.toArray(String[]::new));
    }

    /** Seen from your own eyes: what is held, how the body moves and what it lacks. */
    private static Scene own(String name, int ticks, String... commands) {
        List<String> all = new ArrayList<>(List.of("close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal"));
        all.addAll(List.of(commands));
        return new Scene("own_" + name, ticks, all.toArray(String[]::new));
    }

    /** Not given: the hand would take it, and lose it to the weapon. */
    private static final String QUIVER = "item replace entity @s inventory.0 with minecraft:arrow 8";

    private static String held(String item) {
        return "item replace entity @s weapon.mainhand with minecraft:" + item;
    }

    private static String left(String item) {
        return "item replace entity @s weapon.offhand with minecraft:" + item;
    }

    /** Villagers to be looked at: who stands where, seen by a camera at {@code eye}, and a script of words. */
    private static Scene folk(String name, int ticks, String eye, String words, String... who) {
        List<String> all = new ArrayList<>(List.of("close", "gore ALL", DAY, "wipe", CLEAR, "bodysim heal", "gamemode survival", "item replace entity @s weapon.mainhand with minecraft:air",
                "fill ~-9 ~ ~-1 ~9 ~4 ~9 minecraft:air", "summon armor_stand " + eye.substring(0, eye.indexOf('|')) + " {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[" + eye.substring(eye.indexOf('|') + 1) + "]}"));
        all.addAll(List.of(who));
        all.add(DevChecks.STRIKE + words);
        return new Scene("fight_folk_" + name, ticks, all.toArray(String[]::new));
    }

    /** With their wits but no legs to speak of: without any AI the game holds them to be in the air, and they stand like it. */
    private static final String STAYS = ",NoAI:0b,attributes:[{id:\"minecraft:generic.movement_speed\",base:0}]";

    private static String villager(double x, double z, int turned, String job, String type, String more) {
        return String.format(Locale.ROOT, "summon villager ~%.2f ~ ~%.2f {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[%df,0f],VillagerData:{profession:\"minecraft:%s\",type:\"minecraft:%s\",level:5}%s}", x, z, turned, job, type, more);
    }

    private static String[] jobs(int half) {
        String[] jobs = {"farmer", "fisherman", "shepherd", "fletcher", "librarian", "cartographer", "cleric", "armorer", "weaponsmith", "toolsmith", "butcher", "leatherworker", "mason", "nitwit", "none"};
        List<String> all = new ArrayList<>();
        for (int i = half * 8; i < Math.min(jobs.length, half * 8 + 8); i++) all.add(villager(3.5 - i % 8, 3.6, 180, jobs[i], "plains", STAYS));
        if (half == 1) all.add("summon wandering_trader ~-3.5 ~ ~3.6 {NoAI:1b,Silent:1b,Rotation:[180f,0f]}");
        return all.toArray(String[]::new);
    }

    private static String[] people() {
        String[] types = {"plains", "desert", "jungle", "savanna", "snow", "swamp", "taiga"};
        List<String> all = new ArrayList<>();
        for (int i = 0; i < 14; i++) all.add(villager(i < 7 ? 2.7 - i * 0.9 : 2.25 - (i - 7) * 0.9, i < 7 ? 5.4 : 3.6, 180, "none", types[i % 7], STAYS));
        for (int i = 0; i < 3; i++) all.add(villager(1 - i, 2.4, 180, "none", types[i * 2], ",Age:-24000"));
        return all.toArray(String[]::new);
    }

    private static final String ONE = "@e[tag=d]";
    private static final String GIVE = "/item+replace+entity+" + ONE + "+weapon.mainhand+with+minecraft:emerald", TAKE = "/item+replace+entity+" + ONE + "+weapon.mainhand+with+minecraft:air";

    static final List<Scene> ALL = List.of(
            folk("jobs", 24, "~ ~2 ~0|0f,20f", "w", jobs(0)),
            folk("jobs2", 24, "~ ~2 ~0|0f,20f", "w", jobs(1)),
            folk("people", 24, "~ ~2 ~0|0f,20f", "w", people()),
            folk("sides", 24, "~ ~0.5 ~0.9|0f,6f", "w", villager(1.65, 3, 180, "butcher", "plains", ""), villager(0.55, 3, 90, "farmer", "plains", ""), villager(-0.55, 3, 0, "librarian", "plains", ""), villager(-1.65, 3, -90, "weaponsmith", "plains", "")),
            folk("face", 180, "~ ~0.2 ~1.15|0f,0f", "w w w w " + GIVE + " w w w w " + TAKE + " w w /damage+" + ONE.replace("]", ",limit=1]") + "+1 w w w /bodysim+hit+chest+blunt+9+@e[tag=d,limit=1] w w w w w w",
                    villager(0, 1.15, 180, "none", "plains", "")),
            folk("walk", 90, "~ ~0.4 ~0.2|0f,8f", "goto w w w w w w w w w", villager(3.2, 3, 90, "farmer", "plains", ",NoAI:0b"), villager(4.6, 3.8, 90, "librarian", "desert", ",NoAI:0b")),
            folk("cycle", 250, "~ ~0.5 ~0.6|0f,6f", "w " + ("work w w cheer w w idle w " + GIVE + " w w " + TAKE + " w /data+merge+entity+@e[tag=d,limit=1]+{VillagerData:{profession:\"minecraft:mason\"}} work w w idle w ").repeat(3),
                    villager(0, 2.6, 160, "toolsmith", "plains", STAYS)),
            // The hand on the block of the trade, not in the air.
            folk("site", 60, "~1.6 ~0.8 ~1.8|60f,8f", "w work w w w w", "setblock ~0 ~ ~1.8 minecraft:smithing_table", villager(0, 2.9, 180, "toolsmith", "plains", STAYS)),
            folk("hurt", 110, "~ ~0.4 ~0.2|0f,8f", "/bodysim+hit+left_shin+blunt+8+@e[tag=d,limit=1] w w goto w w w w w w w w w w", villager(3.2, 3, 90, "shepherd", "taiga", ",NoAI:0b")),
            folk("cut", 80, "~ ~0.5 ~0.6|0f,8f", "w /bodysim+amputate+left_forearm+@e[tag=d,limit=1] w w w w w w w w w", villager(0, 2.6, 180, "butcher", "snow", STAYS)),
            folk("die", 80, "~ ~0.6 ~0.3|0f,14f", "w /damage+@e[tag=d,limit=1]+1000+minecraft:generic w w w w w w w w", villager(0, 2.8, 150, "cartographer", "savanna", ",NoAI:0b,NoGravity:0b")),
            // A villager asleep at night, and a husk that comes to the bedside.
            new Scene("fight_bed_bite", 200, "close", "gore ALL", "time set 13000", "wipe", CLEAR, "bodysim heal", "gamemode creative", "item replace entity @s weapon.mainhand with minecraft:air",
                    "summon armor_stand ~0.4 ~1.2 ~0.2 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[8f,32f]}", villager(0, 3, 180, "farmer", "plains", ",NoAI:0b"),
                    DevChecks.STRIKE + "sleep w w w /summon+husk+~0+~+~4.2+{Silent:1b,CanPickUpLoot:0b}" + " w".repeat(20)),
            // Struck by a husk, then bled to death: after a while it rises.
            new Scene("fight_turn", 520, "close", "gore ALL", DAY, "wipe", CLEAR, "bodysim heal", "gamemode creative", "item replace entity @s weapon.mainhand with minecraft:air",
                    "summon armor_stand ~ ~0.9 ~0.2 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[0f,22f]}", villager(0, 3, 180, "librarian", "plains", ",NoAI:0b,NoGravity:0b" + STAYS.substring(8)),
                    "summon husk ~0.9 ~ ~3 {NoAI:1b,Silent:1b,Tags:[\"h\"]}",
                    DevChecks.STRIKE + "/difficulty+hard w /damage+@e[tag=d,limit=1]+3+minecraft:mob_attack+by+@e[tag=h,limit=1] w w /tp+@e[tag=h]+~+-500+~ /damage+@e[tag=d,limit=1]+1000+realhumancraft:bled_out" + " w".repeat(70) + " /difficulty+normal"),
            folk("sleep", 60, "~-0.5 ~1.6 ~0.7|0f,40f", "sleep w w w w w w", villager(0.5, 2.6, 180, "cleric", "swamp", "")),
            // Nothing forced: they look for work at the blocks there, do it, and run when a zombie comes.
            folk("live", 560, "~ ~2 ~0.6|0f,20f", "w ".repeat(38) + "/summon+zombie+~3+~+~6+{IsBaby:0b} w", "time set 2500", "fill ~-5 ~ ~1 ~5 ~2 ~9 minecraft:barrier outline", "fill ~-4 ~ ~2 ~4 ~2 ~8 minecraft:air",
                    "setblock ~2 ~ ~5 minecraft:composter", "setblock ~-2 ~ ~5 minecraft:lectern", "setblock ~0 ~ ~7 minecraft:smithing_table",
                    villager(3, 3.5, 180, "none", "plains", ",NoAI:0b"), villager(0, 3.5, 180, "none", "savanna", ",NoAI:0b"), villager(-3, 3.5, 180, "none", "taiga", ",NoAI:0b")),
            folk("twin", 40, "~ ~0.5 ~0.7|0f,8f", "twin w w w", villager(0.55, 2.4, 180, "armorer", "jungle", ""), "fill ~-3 ~3 ~1 ~3 ~3 ~4 minecraft:oak_slab",
                    "summon zombie_villager ~-0.55 ~ ~2.4 {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[180f,0f],VillagerData:{profession:\"minecraft:armorer\",type:\"minecraft:jungle\",level:5}}"),
            mobs("round", 90, 1, 15, "fill ~-1 ~ ~9 ~3 ~1 ~9 minecraft:stone_bricks", "fill ~-3 ~ ~5 ~0 ~ ~5 minecraft:oak_fence", "setblock ~2 ~ ~3 minecraft:campfire"),
            mobs("door", 90, 1, 14, "fill ~-5 ~ ~6 ~5 ~1 ~6 minecraft:stone_bricks", "setblock ~ ~ ~6 minecraft:oak_door[facing=south,open=true,half=lower]", "setblock ~ ~1 ~6 minecraft:oak_door[facing=south,open=true,half=upper]"),
            mobs("stairs", 90, 1, 8, "fill ~-2 ~ ~-1 ~2 ~2 ~1 minecraft:stone_bricks", "fill ~-2 ~ ~2 ~2 ~1 ~2 minecraft:stone_bricks", "fill ~-2 ~ ~3 ~2 ~ ~3 minecraft:stone_bricks",
                    "fill ~-2 ~2 ~2 ~2 ~2 ~2 minecraft:stone_brick_stairs[facing=north]", "fill ~-2 ~1 ~3 ~2 ~1 ~3 minecraft:stone_brick_stairs[facing=north]", "fill ~-2 ~ ~4 ~2 ~ ~4 minecraft:stone_brick_stairs[facing=north]", "tp @s ~ ~3 ~"),
            mobs("archer", 90, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon skeleton ~ ~ ~3.5 {HandItems:[{id:\"minecraft:bow\",count:1},{}],ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}"),
            mobs("cover", 120, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "fill ~1 ~ ~7 ~3 ~2 ~7 minecraft:stone_bricks", "summon skeleton ~ ~ ~10 {HandItems:[{id:\"minecraft:bow\",count:1},{}],ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}"),
            mobs("creeper", 100, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon creeper ~ ~ ~10"),
            mobs("spider", 100, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "fill ~-4 ~ ~4 ~4 ~1 ~4 minecraft:stone_bricks", "fill ~ ~ ~4 ~ ~1 ~4 minecraft:air", "summon spider ~ ~ ~8", "time set 14000", "effect give @s minecraft:night_vision infinite"),
            mobs("band", 160, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "fill ~2 ~ ~8 ~3 ~1 ~8 minecraft:stone_bricks", "summon pillager ~1 ~ ~11 {HandItems:[{id:\"minecraft:crossbow\",count:1},{}]}", "summon pillager ~2 ~ ~11 {HandItems:[{id:\"minecraft:crossbow\",count:1},{}]}",
                    "summon vindicator ~-2 ~ ~12 {HandItems:[{id:\"minecraft:iron_axe\",count:1},{}]}"),
            mobs("witch", 130, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon witch ~ ~ ~7"),
            mobs("enderman", 90, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "time set 14000", "effect give @s minecraft:night_vision infinite", "summon enderman ~ ~ ~9",
                    "damage @e[type=enderman,limit=1] 1 minecraft:player_attack by @s"),
            mobs("golem", 130, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon iron_golem ~2 ~ ~4 {PlayerCreated:1b}", "summon husk ~-2 ~ ~11 {Silent:1b,CanPickUpLoot:0b}"),
            mobs("drowned", 140, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "time set 14000", "effect give @s minecraft:night_vision infinite", "fill ~-3 ~-2 ~5 ~3 ~-1 ~10 minecraft:water", "summon drowned ~ ~-2 ~9 {ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}"),
            mobs("phantom", 400, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "time set 13000",
                    // A phantom circles above sea level, too far up to be seen from the ground of a flat world.
                    "fill ~-9 ~99 ~-2 ~9 ~99 ~18 minecraft:stone", "tp @s ~ ~100 ~", "tp @e[type=armor_stand,limit=1] ~-12 ~1 ~1 -90 -22",
                    "summon phantom ~ ~6 ~9 {Size:6}", "effect give @e[type=phantom] minecraft:fire_resistance infinite"),
            mobs("blaze", 160, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "effect give @s minecraft:fire_resistance infinite", "summon blaze ~ ~ ~9"),
            mobs("slime", 100, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon slime ~ ~ ~9 {Size:2}"),
            mobs("evoker", 220, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon evoker ~ ~ ~8", "tp @e[type=armor_stand,limit=1] ~-7 ~1.5 ~5 -90 10"),
            mobs("ravager", 140, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "fill ~-3 ~ ~5 ~3 ~2 ~5 minecraft:oak_leaves[persistent=true]", "setblock ~ ~1 ~5 minecraft:air", "setblock ~ ~2 ~5 minecraft:air", "summon ravager ~ ~ ~9", "tp @e[type=armor_stand,limit=1] ~-8 ~2 ~5 -90 12"),
            mobs("shulker", 160, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon shulker ~ ~ ~5", "tp @e[type=armor_stand,limit=1] ~-3.5 ~0.6 ~4 -90 8"),
            mobs("zoglin", 110, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon zoglin ~ ~ ~8", "tp @e[type=armor_stand,limit=1] ~-7 ~1.2 ~2 -90 8"),
            mobs("brute", 120, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon piglin_brute ~ ~ ~8 {IsImmuneToZombification:1b}", "tp @e[type=armor_stand,limit=1] ~-7 ~1.2 ~2 -90 8"),
            mobs("hoglin", 110, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon hoglin ~ ~ ~8 {IsImmuneToZombification:1b}", "tp @e[type=armor_stand,limit=1] ~-7 ~1.2 ~2 -90 8"),
            // Hit from afar: angry, it roars, then comes and strikes.
            mobs("warden", 180, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "effect give @s minecraft:night_vision infinite", "attribute @s minecraft:generic.knockback_resistance base set 1", "summon warden ~ ~ ~8", "tp @e[type=armor_stand,limit=1] ~-5.5 ~1.4 ~4 -90 4",
                    "damage @e[type=warden,limit=1] 1 minecraft:thrown by @e[type=armor_stand,limit=1] from @s"),
            mobs("breeze", 200, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", // Boxed in by what is not seen, or it leaps out of the picture; the player is not to be blown about.
                    "attribute @s minecraft:generic.explosion_knockback_resistance base set 1", "effect clear @s minecraft:darkness",
                    "fill ~-2 ~ ~-1 ~-2 ~6 ~10 minecraft:barrier", "fill ~2 ~ ~-1 ~2 ~6 ~10 minecraft:barrier", "fill ~-1 ~ ~10 ~1 ~6 ~10 minecraft:barrier", "fill ~-1 ~ ~-1 ~1 ~6 ~-1 minecraft:barrier",
                    "summon breeze ~ ~ ~8", "tp @e[type=armor_stand,limit=1] ~-6.5 ~1.6 ~4.5 -90 6"),
            // Those that came to Rust with the animals: bartering, snowballs, and a bear up on its hind legs.
            mobs("barter", 220, 0, 0, "summon piglin ~ ~ ~6 {IsImmuneToZombification:1b,CannotHunt:1b,HandItems:[{id:\"minecraft:golden_sword\",count:1},{}]}", "item replace entity @s armor.head with minecraft:golden_helmet",
                    "summon item ~ ~ ~3.5 {Item:{id:\"minecraft:gold_ingot\",count:1},PickupDelay:20}", "tp @e[type=armor_stand,limit=1] ~-4.5 ~1.4 ~2.6 -90 8"),
            mobs("snowman", 120, 0, 0, "summon snow_golem ~ ~ ~2", "summon husk ~ ~ ~9", "tp @e[type=armor_stand,limit=1] ~-5 ~0.8 ~5 -90 6"),
            mobs("bear", 140, 0, 0, "effect give @s minecraft:resistance infinite 4", "effect give @s minecraft:regeneration infinite 4", "summon polar_bear ~ ~ ~7", "summon polar_bear ~1.5 ~ ~8 {Age:-24000}", "tp @e[type=armor_stand,limit=1] ~-6 ~1 ~3.5 -90 6"),
            mobs("wolf", 180, 0, 0, held("bone"), "summon wolf ~ ~ ~8", "data modify entity @e[type=wolf,limit=1] Owner set from entity @s UUID", "tp @e[type=armor_stand,limit=1] ~-6 ~1 ~4 -90 8"),
            mobs("cat", 180, 0, 0, held("cod"), "summon cat ~ ~ ~7", "tp @e[type=armor_stand,limit=1] ~-4 ~0.6 ~3 -90 10"),
            mobs("fox", 200, 0, 0, "summon fox ~-2 ~ ~8", "summon chicken ~8 ~ ~10", "tp @e[type=armor_stand,limit=1] ~-7 ~1 ~8 -90 8"),
            mobs("horse", 200, 0, 0, held("golden_carrot"), "summon horse ~ ~ ~9", "tp @e[type=armor_stand,limit=1] ~-6 ~1.2 ~4 -90 8"),
            mobs("bee", 240, 0, 0, "setblock ~3 ~1 ~7 minecraft:oak_fence", "setblock ~3 ~2 ~7 minecraft:beehive", "fill ~-3 ~ ~5 ~-1 ~ ~7 minecraft:poppy", "summon bee ~ ~1 ~6", "tp @e[type=armor_stand,limit=1] ~-6 ~1.4 ~6 -90 8"),
            mobs("fish", 240, 0, 0, "fill ~-4 ~ ~4 ~4 ~4 ~10 minecraft:glass", "fill ~-3 ~ ~5 ~3 ~3 ~9 minecraft:water", "summon cod ~-2 ~1 ~7", "summon cod ~ ~1 ~7", "summon cod ~2 ~1 ~7", "summon salmon ~ ~2 ~6", "summon tropical_fish ~1 ~2 ~8", "summon pufferfish ~-1 ~1 ~6", "effect give @s minecraft:night_vision infinite", "tp @e[type=armor_stand,limit=1] ~-3.1 ~1.8 ~7.5 -90 8"),
            mobs("dolphin", 240, 0, 0, "fill ~-4 ~ ~4 ~4 ~4 ~10 minecraft:glass", "fill ~-3 ~ ~5 ~3 ~3 ~9 minecraft:water", "summon dolphin ~ ~1 ~7", "summon item ~1 ~3 ~7 {Item:{id:\"minecraft:cod\",count:1}}", "effect give @s minecraft:night_vision infinite", "tp @e[type=armor_stand,limit=1] ~-3.1 ~1.8 ~7.5 -90 8"),
            mobs("guardian", 240, 0, 0, "fill ~-4 ~ ~4 ~4 ~4 ~10 minecraft:glass", "fill ~-3 ~ ~5 ~3 ~3 ~9 minecraft:water", "summon guardian ~-2 ~1 ~6", "summon squid ~2 ~1 ~8", "effect give @s minecraft:night_vision infinite", "tp @e[type=armor_stand,limit=1] ~-3.1 ~1.8 ~7.5 -90 8"),
            // Farm animals, the camera close to them.
            mobs("tempt", 160, 0, 0, "bodysim ai minecraft:cow rust", held("wheat"), "summon cow ~ ~ ~7", "tp @e[type=armor_stand,limit=1] ~-4 ~0.6 ~3 -90 10"),
            mobs("pigs", 200, 0, 0, "bodysim ai minecraft:pig rust", "summon pig ~ ~ ~4 {InLove:600}", "summon pig ~ ~ ~7 {InLove:600}", "tp @e[type=armor_stand,limit=1] ~-3.5 ~0.4 ~5.5 -90 14"),
            mobs("graze", 260, 0, 0, "bodysim ai minecraft:sheep rust", "fill ~-1 ~ ~3 ~1 ~1 ~3 minecraft:barrier", "fill ~-1 ~ ~7 ~1 ~1 ~7 minecraft:barrier", "fill ~-2 ~ ~4 ~-2 ~1 ~6 minecraft:barrier", "fill ~2 ~ ~4 ~2 ~1 ~6 minecraft:barrier", "summon sheep ~ ~ ~5 {Age:-24000,Sheared:1b}", "tp @e[type=armor_stand,limit=1] ~-3 ~0.9 ~5 -90 18"),
            mobs("hen", 240, 0, 0, "bodysim ai minecraft:chicken rust", "fill ~-1 ~ ~3 ~1 ~1 ~3 minecraft:barrier", "fill ~-1 ~ ~7 ~1 ~1 ~7 minecraft:barrier", "fill ~-2 ~ ~4 ~-2 ~1 ~6 minecraft:barrier", "fill ~2 ~ ~4 ~2 ~1 ~6 minecraft:barrier", "summon chicken ~ ~ ~5", "tp @e[type=armor_stand,limit=1] ~-3 ~0.9 ~5 -90 18"),
            mobs("horde", 80, 12, 13, "fill ~-5 ~ ~7 ~-2 ~1 ~7 minecraft:stone_bricks", "fill ~1 ~ ~7 ~5 ~1 ~7 minecraft:stone_bricks"),
            moves("crouch", 50, "minecraft:air", "sneak w w w off"), moves("crouch_sword", 50, "minecraft:iron_sword", "sneak w w w off"), moves("crouch_look", 60, "minecraft:air", "look w sneak w w go w w off"), moves("creep", 66, "minecraft:air", "sneak w go w w w w w w off"), moves("crouch_half", 50, "minecraft:iron_sword", "stance w sneak w w off"),
            moves("crouch_stairs", 44, "minecraft:air", "sneak w w w off", "setblock ~ ~ ~ minecraft:stone_stairs[facing=east]", "tp @s ~ ~1.05 ~"),
            moves("crouch_hurt", 50, "minecraft:air", "sneak w w w off", "bodysim hit left_thigh blunt 30"),
            moves("prone", 66, "minecraft:air", "prone w w w w prone"), moves("crawl", 72, "minecraft:air", "prone w w go w w w w off prone"),
            moves("crawl_top", 72, "minecraft:air", "prone w w go w w w w w w off"),
            moves("crawl_bow", 66, "minecraft:bow", "prone w w w aim w w w cancel", QUIVER), moves("prone_roll", 60, "minecraft:air", "prone w w w rolls w w w rolls"),
            moves("jump_stand", 30, "minecraft:air", "hop off"), moves("jump_run", 36, "minecraft:iron_sword", "sprint hop w w off"),
            moves("land_soft", 30, "minecraft:air", "up2"), moves("land_hard", 56, "minecraft:air", "up5"), moves("land_roll", 66, "minecraft:air", "sprint up5 w w w off"),
            perch("climb2", 92, 1.7, "go hop w w w w w w w w off", "fill ~ ~ ~1 ~1 ~1 ~2 minecraft:stone_bricks"),
            perch("climb15", 86, 1.4, "go hop w w w w w w w off", "fill ~ ~ ~1 ~1 ~ ~2 minecraft:stone_bricks", "fill ~ ~1 ~1 ~1 ~1 ~2 minecraft:stone_brick_slab"),
            perch("climb_heavy", 104, 1.7, "go hop w w w w w w w w w w off", "fill ~ ~ ~1 ~1 ~1 ~2 minecraft:stone_bricks", "item replace entity @s armor.chest with minecraft:netherite_chestplate", "item replace entity @s armor.legs with minecraft:netherite_leggings"),
            perch("climb_hurt", 56, 1.5, "go hop w w w off", "fill ~ ~ ~1 ~1 ~1 ~2 minecraft:stone_bricks", "bodysim hit right_forearm blunt 30"),
            perch("hang", 150, -1.0, "w sneak lower off w w w w w w w w left w w off w w sneak off w", "fill ~ ~ ~ ~1 ~2 ~ minecraft:stone_bricks", "tp @s ~ ~3 ~-0.35"),
            perch("hang_up", 140, -0.6, "w sneak lower off w w w w w w w w hop off w w w w w w w w", "fill ~ ~ ~ ~1 ~2 ~ minecraft:stone_bricks", "tp @s ~ ~3 ~-0.35"),
            perch("grab", 80, 1.0, "aim up5 w w w w w w off", "fill ~ ~ ~1 ~1 ~2 ~2 minecraft:stone_bricks"),
            perch("sit", 110, 0.4, "w sit w w w w w w w stand w w w"),
            perch("sit_weak", 120, 0.4, "w sit w w w w w w w stand w w w w w", "bodysim hit left_thigh blunt 8"),
            perch("sit_edge", 100, -0.6, "w w sit w w w w look w w w", "fill ~ ~ ~ ~1 ~2 ~ minecraft:stone_bricks", "tp @s ~ ~3 ~0.35"),
            perch("sit_stairs", 90, 0.2, "w w sit w w w w w stand w w", "setblock ~ ~ ~ minecraft:stone_brick_stairs[facing=north]", "tp @s ~ ~1 ~-0.25"),
            fight("sword", 80, "minecraft:iron_sword", "0 1 2"), fight("axe", 80, "minecraft:iron_axe", "0 1"), fight("knife", 44, "minecraft:shears", "3"),
            fight("spear", 46, "minecraft:trident", "3"), fight("mace", 56, "minecraft:mace", "2"), fight("hook", 44, "minecraft:air", "0"), fight("kick", 44, "minecraft:air", "-1"),
            fight("bash", 44, "minecraft:shield", "-1"),
            // One blow each, short enough to film every tick.
            fight("cut", 42, "minecraft:iron_sword", "0"), fight("hew", 46, "minecraft:iron_axe", "0"), fight("stab", 42, "minecraft:trident", "3"), fight("punch", 40, "minecraft:air", "-1"),
            fight("guard", 34, "minecraft:iron_sword", "5"), fight("dodge", 34, "minecraft:iron_sword", "7"),
            new Scene("fight_mob", 90, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "gamemode survival", "summon vindicator ~ ~ ~2 {Silent:1b,Johnny:1b,HandItems:[{id:\"minecraft:iron_axe\",count:1},{}]}",
                    "summon armor_stand ~-3 ~1.2 ~0.7 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[-90f,8f]}"),
            fight("wedge_body", 130, "minecraft:iron_sword", "h3 w w go w w grab"), fight("wedge_lying", 200, "minecraft:iron_sword", "h3 w w go w kill w w w w w w w near w w grab"),
            new Scene("fight_wedge_log", 140, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "gamemode survival", held("iron_axe"), "setblock ~ ~ ~1 minecraft:oak_log", "setblock ~ ~1 ~1 minecraft:oak_log", "tp @s ~ ~ ~-0.45",
                    "summon armor_stand ~-3 ~1.2 ~0.7 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[-90f,8f]}", DevChecks.STRIKE + "h0 w w go w w grab"),
            new Scene("fight_wary", 90, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "gamemode survival", held("iron_sword"),
                    "summon vindicator ~ ~ ~2.4 {Silent:1b,HandItems:[{id:\"minecraft:iron_axe\",count:1},{}]}", "summon armor_stand ~-3.5 ~1.4 ~1 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[-90f,12f]}", DevChecks.STRIKE + "0 w w 1 w w 2 w w 0"),
            new Scene("fight_three", 100, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "gamemode survival", held("iron_sword"),
                    "summon vindicator ~ ~ ~3 {Silent:1b,HandItems:[{id:\"minecraft:iron_axe\",count:1},{}]}", "summon vindicator ~2 ~ ~3 {Silent:1b,HandItems:[{id:\"minecraft:iron_axe\",count:1},{}]}",
                    "summon vindicator ~-1 ~ ~3.5 {Silent:1b,HandItems:[{id:\"minecraft:iron_axe\",count:1},{}]}", "summon armor_stand ~-5 ~3.5 ~0.5 {Invisible:1b,NoGravity:1b,Marker:1b,Rotation:[-90f,30f]}"),
            fight("stance_sword", 40, "minecraft:iron_sword", ""), fight("stance_axe", 40, "minecraft:iron_axe", ""), fight("stance_spear", 40, "minecraft:trident", ""),
            fight("stance_shield", 40, "minecraft:mace", ""),
            hands("throw_axe", 70, "minecraft:iron_axe", "husk", 4, "aim w w w w throw"), hands("throw_spear", 70, "minecraft:trident", "husk", 5, "aim w w w w throw"),
            hands("cancel", 50, "minecraft:iron_axe", "husk", 4, "aim w w w cancel"), hands("line_short", 14, "minecraft:iron_axe", "husk", 7, "aim"), hands("line_long", 40, "minecraft:iron_axe", "husk", 7, "aim w w w"),
            hands("choke", 70, "minecraft:air", "vindicator", 1.2f, "g w w hold w w w w w w off"), hands("choked", 100, "minecraft:air", "vindicator", 1.2f, "lockme w w sqme w throw w w throw w w throw w w w"),
            hands("collar", 100, "minecraft:air", "villager", 1.2f, "g w w throw w w butt w w use"), hands("wrestle", 130, "minecraft:air", "vindicator", 1.2f, "g w w sneak off w w throw w w throw w roll w w throw w w throw"),
            hands("free", 60, "minecraft:air", "vindicator", 1.2f, "lockme w w hold off w w"),
            hands("fin_stab", 100, "minecraft:iron_sword", "villager", 1.3f, "drop w sneak 0"), hands("fin_smash", 100, "minecraft:iron_axe", "villager", 1.3f, "drop w sneak 0"),
            hands("fin_slash", 100, "minecraft:iron_sword", "villager", 1.3f, "weak w sneak 0"), hands("fin_club", 100, "minecraft:iron_axe", "vindicator", 1.3f, "weak w sneak 0"),
            hands("yield", 50, "minecraft:iron_sword", "vindicator", 1.6f, "yield"), hands("yield_villager", 50, "minecraft:iron_sword", "villager", 1.6f, "yield"),
            hands("shove", 60, "minecraft:air", "villager", 1.3f, "5 w 0"), hands("headbutt", 60, "minecraft:air", "villager", 0.9f, "w 2"),
            hands("stamp", 60, "minecraft:air", "vindicator", 1.2f, "lockme w w stamp w w w"), hands("backbutt", 60, "minecraft:air", "vindicator", 1.2f, "lockme w w backbutt w w w"),
            hands("lead", 200, "minecraft:lead", "villager", 1.2f, "yield w w tie w w w w w w w w w w w tie ai w walk w w w w w w w off"),
            hands("untie", 180, "minecraft:lead", "villager", 1.2f, "yield w w tie w w w w w w w w w w w sneak tie w w w w w w w off"),
            hands("tied_back", 90, "minecraft:air", "vindicator", 1.2f, "w bind w w w w w w"),
            hands("tied_walk", 200, "minecraft:lead", "villager", 1.2f, "yield w w tie w w w w w w w w w w w tie ai w walk w w w w w w w off"),
            hands("tied_me", 110, "minecraft:air", "villager", 2.2f, "w tieme w w w w go w w w off w freeme"),
            hands("tie", 120, "minecraft:lead", "vindicator", 1.2f, "yield w w tie"), hands("tie_villager", 120, "minecraft:lead", "villager", 1.2f, "yield w w tie"),
            own("empty", 20), own("empty_down", 20, "down"), own("empty_up", 20, "up"), own("empty_feet", 20, "feet"),
            own("sword", 20, held("iron_sword")), own("sword_down", 20, held("iron_sword"), "down"),
            own("pickaxe_swing", 24, held("iron_pickaxe")), own("fist_swing", 24),
            own("bow_0", 20, held("bow")), own("bow_50", 11, QUIVER, DevChecks.USE + "minecraft:bow"),
            own("bow", 30, QUIVER, DevChecks.USE + "minecraft:bow"), own("crossbow_loaded", 20, held("crossbow[minecraft:charged_projectiles=[{id:\"minecraft:arrow\"}]]")),
            own("crossbow", 16, QUIVER, DevChecks.USE + "minecraft:crossbow"),
            own("shield", 20, DevChecks.USE + "minecraft:shield"),
            own("trident", 24, DevChecks.USE + "minecraft:trident"),
            own("spyglass", 24, DevChecks.USE + "minecraft:spyglass"),
            own("map", 30, held("filled_map")), own("map_down", 30, held("filled_map"), "down"), own("map_one", 30, held("filled_map"), left("torch")),
            own("food", 20, held("golden_apple")), own("food_eat", 20, DevChecks.USE + "minecraft:golden_apple"), own("potion", 20, held("potion")),
            own("drink", 20, DevChecks.USE + "minecraft:potion"),
            own("block", 20, held("cobblestone")), own("torch_left", 20, left("torch")), own("bucket", 20, held("water_bucket")),
            own("rod", 20, held("fishing_rod")), own("brush", 20, held("brush")), own("horn", 24, DevChecks.USE + "minecraft:goat_horn"),
            // The 3D weapons and tools: in either hand, side by side, on the ground and in the slots.
            moves("side_sword", 14, "minecraft:iron_sword", "w"), moves("side_axe", 14, "minecraft:iron_axe", "w"), moves("side_pick", 14, "minecraft:iron_pickaxe", "w"), moves("side_mace", 14, "minecraft:mace", "w"),
            moves("side_crossbow", 14, "minecraft:crossbow", "w"),
            own("item_axe", 20, held("iron_axe"), left("iron_sword")), own("item_shovel", 20, held("iron_shovel"), left("iron_pickaxe")),
            own("item_hoe", 20, held("iron_hoe"), left("mace")), own("item_shears", 20, held("shears"), left("flint_and_steel")),
            own("item_arrow", 20, held("arrow"), left("torch")), own("item_bow", 7, QUIVER, DevChecks.USE + "minecraft:bow"),
            own("item_row", 20, row3d(2.1, "wooden_sword", "stone_sword", "iron_sword", "golden_sword", "diamond_sword", "netherite_sword")),
            own("item_row2", 20, row3d(1.9, "iron_axe", "iron_pickaxe", "iron_shovel", "iron_hoe", "mace", "trident")),
            own("item_row3", 20, row3d(1.9, "bow", "crossbow", "arrow", "shears", "flint_and_steel", "fishing_rod", "torch")),
            own("goods_row", 20, row3d(1.9, "apple", "golden_apple", "bread", "carrot", "potato", "baked_potato", "beetroot", "melon_slice", "cookie")),
            own("goods_row2", 20, row3d(1.9, "beef", "cooked_beef", "porkchop", "chicken", "mutton", "rabbit", "cod", "salmon", "rotten_flesh")),
            own("goods_row3", 20, row3d(1.9, "sweet_berries", "book", "writable_book", "written_book", "enchanted_book", "paper", "map", "stick", "bone")),
            own("goods_row4", 20, row3d(1.9, "bucket", "water_bucket", "lava_bucket", "milk_bucket", "powder_snow_bucket", "glass_bottle", "potion", "splash_potion", "lingering_potion")),
            own("goods_row5", 20, row3d(1.9, "bowl", "mushroom_stew", "beetroot_soup", "string", "lead", "iron_ingot", "gold_ingot", "diamond", "emerald", "coal")),
            own("drop_fall", 30, "down", "summon item ~-0.9 ~1.8 ~2 {PickupDelay:999,Item:{id:\"minecraft:iron_sword\",count:1}}", "summon item ~-0.3 ~1.8 ~2 {PickupDelay:999,Item:{id:\"minecraft:cobblestone\",count:1}}", "summon item ~0.3 ~1.8 ~2 {PickupDelay:999,Item:{id:\"minecraft:apple\",count:1}}", "summon item ~0.9 ~1.8 ~2 {PickupDelay:999,Item:{id:\"minecraft:iron_ingot\",count:64}}"),
            own("drop_rest", 50, "setblock ~-1 ~ ~3 minecraft:oak_stairs[facing=south]", "setblock ~ ~ ~3 minecraft:oak_slab", "setblock ~1 ~-1 ~3 minecraft:water", "setblock ~1 ~-1 ~2 minecraft:water",
                    "summon item ~-1.2 ~1.4 ~3.2 {PickupDelay:999,Item:{id:\"minecraft:iron_sword\",count:1}}", "summon item ~-0.9 ~1.4 ~2.7 {PickupDelay:999,Item:{id:\"minecraft:apple\",count:1}}", "summon item ~-0.7 ~1.4 ~3.35 {PickupDelay:999,Item:{id:\"minecraft:cobblestone\",count:1}}", "summon item ~0 ~1.2 ~3 {PickupDelay:999,Item:{id:\"minecraft:iron_axe\",count:1}}", "summon item ~0.3 ~1.2 ~2.55 {PickupDelay:999,Item:{id:\"minecraft:bread\",count:64}}", "summon item ~1 ~0.6 ~3 {PickupDelay:999,Item:{id:\"minecraft:stick\",count:1}}", "summon item ~1.15 ~0.6 ~2.3 {PickupDelay:999,Item:{id:\"minecraft:apple\",count:1}}", "summon item ~-0.3 ~0.5 ~2 {PickupDelay:999,Item:{id:\"minecraft:bucket\",count:1}}", "summon item ~0.4 ~0.5 ~2 {PickupDelay:999,Item:{id:\"minecraft:potion\",count:1}}", "summon item ~-1 ~0.5 ~2 {PickupDelay:999,Item:{id:\"minecraft:diamond\",count:20}}", "setblock ~ ~1 ~ minecraft:glass", "tp @s ~ ~2 ~", "down"),
            own("item_glint", 30, held("iron_sword[enchantments={levels:{sharpness:5}}]")),
            own("item_checks", 30, held("iron_sword[enchantments={levels:{sharpness:5}}]"), "item replace entity @s hotbar.2 with minecraft:iron_sword[damage=180]",
                    "item replace entity @s armor.head with minecraft:iron_sword"),
            own("book", 20, held("book"), left("enchanted_book")), own("meat", 20, held("cooked_beef"), left("bread")),
            own("item_ground", 40, "down", "summon item ~-1 ~0.3 ~1.6 {PickupDelay:999,Item:{id:\"minecraft:iron_sword\"}}", "summon item ~ ~0.3 ~1.4 {PickupDelay:999,Item:{id:\"minecraft:iron_axe\"}}",
                    "summon item ~1 ~0.3 ~1.6 {PickupDelay:999,Item:{id:\"minecraft:bow\"}}", "item replace entity @s hotbar.1 with minecraft:diamond_sword", "item replace entity @s hotbar.2 with minecraft:trident",
                    "item replace entity @s hotbar.3 with minecraft:crossbow", "item replace entity @s hotbar.4 with minecraft:golden_pickaxe", "item replace entity @s hotbar.5 with minecraft:torch"),
            new Scene("crowd_items", 300, java.util.stream.Stream.concat(java.util.stream.Stream.of("close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal"), java.util.Arrays.stream(heap())).toArray(String[]::new)),
            own("walk", 24, held("iron_sword"), "walk"), own("run", 24, "run"), own("sneak", 20, held("iron_sword"), "sneak"),
            own("swim", 40, "swim"),
            own("wheelchair", 30, "chair sit iron", "forward"), own("wheelchair_down", 30, "chair sit iron"), own("wheelchair_push_down", 30, "chair push iron", "forward"),
            own("stretcher", 40, "stretcher lie"),
            own("arm_lost", 30, "bodysim amputate right_forearm", "bodysim stabilize"),
            own("arm_lost_down", 30, "bodysim amputate right_forearm", "bodysim stabilize", "down"),
            own("peg", 60, "bodysim amputate left_shin", "bodysim stabilize", CLEAN, "peg left_shin 1"), own("peg_down", 60, "bodysim amputate left_shin", "bodysim stabilize", CLEAN, "peg left_shin 1"),
            own("bandaged", 30, "bodysim hit left_forearm cut 5", "bodysim stabilize", "old bandage", left("torch")),
            own("block_narrow", 30, "narrow", held("cobblestone")), own("trident_narrow", 30, "narrow", held("trident")), own("torch_narrow", 30, "narrow", left("torch")),
            own("elytra", 30, "item replace entity @s armor.chest with minecraft:elytra", "item replace entity @s armor.head with minecraft:iron_helmet", held("iron_sword"), "down"),
            own("armour", 30, "item replace entity @s armor.chest with minecraft:iron_chestplate", "item replace entity @s armor.head with minecraft:carved_pumpkin", "item replace entity @s armor.legs with minecraft:iron_leggings", held("iron_sword"), "down"),
            own("fire", 30, "effect give @s minecraft:fire_resistance 10", "setblock ~ ~ ~ minecraft:fire", held("iron_sword")),
            new Scene("gore_clean", 6, "gore ALL", "time set 2000", "kill @e[type=!player]", ARM_OFF, "bodysim amputate right_shin"),
            new Scene("gore_torn", 10, "bodysim hit left_forearm blast 60", "bodysim hit right_upper_arm blast 60"),
            new Scene("gore_dry", 40, "bodysim amputate left_upper_arm", "bodysim amputate right_forearm", CLOSE),
            new Scene("gore_bandaged", 130, ARM_OFF, CLOSE, TREAT + "bandage"),
            new Scene("gore_healed", 20, ARM_OFF, CLOSE, "bodysim pass 1500"),
            new Scene("gore_mobs", 20, "time set 13500", "summon zombie ~-1 ~ ~2.5 {NoAI:1b,Tags:[\"k\"],Rotation:[180f,0f]}", "summon skeleton ~1 ~ ~2.5 {NoAI:1b,Tags:[\"k\"],Rotation:[180f,0f]}",
                    "bodysim amputate left_forearm @e[tag=k,type=zombie,limit=1]", "bodysim amputate right_upper_arm @e[tag=k,type=skeleton,limit=1]"),
            new Scene("gore_dead", 40, "kill @e[tag=k]"),
            new Scene("gore_near", 10, "gore ALL", "time set 2000", "kill @e[type=!player]", "summon husk ~1.1 ~ ~1.9 {NoAI:1b,Invulnerable:1b,Silent:1b,Tags:[\"k\"],Rotation:[180f,0f]}", "bodysim amputate left_forearm @e[tag=k,limit=1]", "bodysim amputate right_upper_arm @e[tag=k,limit=1]"),
            new Scene("gore_near_torn", 10, "kill @e[type=!player]", "bodysim corpses clear", "summon husk ~1.1 ~ ~1.9 {NoAI:1b,Invulnerable:1b,Silent:1b,Tags:[\"k\"],Rotation:[180f,0f]}", "bodysim hit left_forearm blast 60 @e[tag=k,limit=1]", "bodysim hit right_forearm blast 60 @e[tag=k,limit=1]"),
            new Scene("gore_near_plain", 10, "gore SKIN_ONLY", "kill @e[type=!player]", "bodysim corpses clear", "summon husk ~1.1 ~ ~1.9 {NoAI:1b,Invulnerable:1b,Silent:1b,Tags:[\"k\"],Rotation:[180f,0f]}", "bodysim hit left_forearm blast 60 @e[tag=k,limit=1]", "bodysim amputate right_forearm @e[tag=k,limit=1]"),
            new Scene("cut_arms", 3, row(2.4, "husk left_shoulder", "husk left_upper_arm", "husk left_elbow", "husk left_forearm", "husk left_wrist", "husk left_fingers")),
            new Scene("cut_arms_then", 40),
            new Scene("cut_legs", 3, row(3, "zombified_piglin left_hip", "zombified_piglin left_thigh", "zombified_piglin left_knee")),
            new Scene("cut_legs_then", 40),
            new Scene("cut_feet", 3, row(3, "zombified_piglin left_shin", "zombified_piglin left_ankle", "zombified_piglin left_toes")),
            new Scene("cut_feet_then", 40),
            new Scene("cut_middle", 3, row(3, "villager neck", "zombified_piglin waist", "cow neck", "iron_golem left_shoulder", "villager left_elbow")),
            new Scene("cut_middle_then", 40),
            new Scene("cut_self", 6, "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim amputate left_elbow", "bodysim amputate right_ear"),
            new Scene("cut_self_then", 40, "pick up"),
            new Scene("cut_bag_then", 10, "inventory"),
            new Scene("cut_hang", 30, "close", "gore ALL", CLEAN, SWEEP, CLEAR, "bodysim hit left_forearm blunt 30", "bodysim hit right_upper_arm blunt 30"),
            new Scene("cut_blast", 40, "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "summon villager ~ ~ ~2.8 {NoAI:1b,Silent:1b,Tags:[\"k\"],Rotation:[180f,0f]}", "bodysim hit left_upper_arm blast 60 @e[tag=k,limit=1]", "bodysim hit right_shin blast 60 @e[tag=k,limit=1]"),
            new Scene("cut_head", 30, "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim amputate neck"),
            new Scene("wound_empty", 60, "respawn", CLEAN, CLEAR),
            new Scene("wound_cuts", 20, hurt("left_forearm cut 5", "chest cut 7", "right_upper_arm cut 9", "chest projectile 6")),
            new Scene("wound_empty", 60, "respawn", CLEAN, CLEAR),
            new Scene("wound_burns", 20, hurt("left_forearm burn 7", "chest burn 4", "chest burn 9", "chest bite 7")),
            new Scene("wound_empty", 60, "respawn", CLEAN, CLEAR),
            new Scene("wound_deep", 20, hurt("left_forearm bite 6", "chest cut 16", "belly cut 16", "left_thigh blunt 16")),
            new Scene("blood_lens", 8, "gore ALL", DAY, SWEEP, CLEAR, "bodysim heal", "summon husk ~ ~ ~1.5 {NoAI:1b,Invulnerable:1b,Silent:1b,Tags:[\"k\"],Rotation:[180f,0f]}",
                    "bodysim hit left_upper_arm blast 40 @e[tag=k,limit=1]", "bodysim hit chest cut 14 @e[tag=k,limit=1]"),
            new Scene("blood_pool", 60, "bodysim hit left_thigh cut 14"),
            new Scene("dead_rot", 80, "respawn", DAY, CLEAR, "summon husk ~-0.8 ~ ~2.4 {NoAI:1b,Silent:1b,Tags:[\"k\"]}", "summon husk ~1.2 ~ ~2.4 {NoAI:1b,Silent:1b,Tags:[\"f\"]}", "kill @e[tag=k]", "kill @e[tag=f]"),
            new Scene("dead_rot_then", 30, "bodysim rot 85"),
            new Scene("marks_world", 30, "respawn", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "fill ~-2 ~ ~2 ~2 ~3 ~2 minecraft:oak_planks", "bodysim hit left_forearm cut 6", "bodysim hit chest cut 6",
                    "summon arrow ~-0.3 ~1.4 ~1 {Motion:[0.0,0.0,1.5]}", "summon arrow ~0.4 ~1.2 ~1 {Motion:[0.0,0.0,1.5]}"),
            new Scene("marks_bandaged", 130, TREAT + "bandage"),
            new Scene("zombie_grab", 24, "respawn", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "give @s realhumancraft:zombie_serum", "give @s realhumancraft:wound_serum", "give @s realhumancraft:blood_test",
                    "summon husk ~ ~ ~1.1 {Silent:1b,Invulnerable:1b,Tags:[\"z\"]}"),
            new Scene("zombie_bitten", 40, "kill @e[tag=z]"),
            new Scene("zombie_looks", 30, "kill @e[tag=z]", "bodysim heal", CLEAR, "bodysim corpses clear",
                    "summon zombie ^-1.5 ^ ^3 {NoAI:1b,Silent:1b,Tags:[\"z\"],Rotation:[180f,0f],UUID:[I;1,2,3,4]}", "summon husk ^ ^ ^3 {NoAI:1b,Silent:1b,Tags:[\"z\"],Rotation:[180f,0f]}", "summon zombie ^1.5 ^ ^3 {NoAI:1b,Silent:1b,Tags:[\"z\"],Rotation:[180f,0f]}"),
            new Scene("first_aid", 45, "respawn", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "give @s realhumancraft:tourniquet", "give @s realhumancraft:splint", "give @s realhumancraft:antiseptic", "give @s realhumancraft:suture_kit", "bodysim bleed left_thigh"),
            new Scene("bee_stingers", 12, "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "gamemode survival", "bodysim heal", "summon bee ~ ~1 ~1 {NoAI:1b}", "damage @s 1 minecraft:sting by @e[type=bee,limit=1]", "inventory"),
            new Scene("treat_salve", 45, CLEAN, "bodysim heal", "bodysim hit left_forearm burn 5", TREAT + "burn_salve"),
            new Scene("treat_cast", 90, "bodysim heal", "bodysim hit left_forearm blunt 14", TREAT + "cast"),
            new Scene("treat_kit", 110, "bodysim heal", "bodysim hit left_forearm cut 5", TREAT + "first_aid_kit"),
            new Scene("treat_local", 45, CLEAN, "bodysim heal", "bodysim hit left_forearm cut 5", TREAT + "local_anaesthetic"),
            new Scene("treat_mask", 60, CLEAN, "bodysim heal", TREAT + "anaesthetic_mask"),
            new Scene("treat_surgery", 140, CLEAN, "bodysim heal", "bodysim bleed liver", TREAT + "surgical_kit"),
            new Scene("table", 60, "respawn", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient"),
            new Scene("treat_saw", 120, DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient", TREAT + "bone_saw other"),
            new Scene("treat_saw_self", 90, DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", TREAT + "bone_saw"),
            // The whole of a sawing, one moment each.
            new Scene("saw_take", 100, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient piglin", "near", TREAT + "bone_saw other"),
            new Scene("saw_groove", 132, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient piglin", "near", TREAT + "bone_saw other"),
            new Scene("saw_deep", 220, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient piglin", "near", TREAT + "bone_saw other"),
            new Scene("saw_through", 285, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient piglin", "near", TREAT + "bone_saw other"),
            new Scene("saw_lay", 315, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient piglin", "near", TREAT + "bone_saw other"),
            new Scene("saw_finish", 356, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient piglin", "near", TREAT + "bone_saw other"),
            new Scene("saw_self_leg", 150, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "saw leg"),
            new Scene("saw_body", 50, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "summon piglin ~-0.6 ~ ~0.7 {NoAI:1b,Silent:1b,IsImmuneToZombification:1b,Tags:[\"d\"],Rotation:[-90f,0f]}", "kill @e[tag=d]"),
            new Scene("saw_corpse", 80, "saw corpse"),
            // For a film with -Prhc.film.
            film("film_light", 22, "bodysim hit chest blunt 1"),
            film("film_heavy", 22, "bodysim hit chest blunt 7"),
            film("film_side", 22, "damage @s 6 minecraft:player_attack at ~-3 ~1.2 ~"),
            film("film_leg", 22, "bodysim hit left_thigh blunt 6"),
            film("film_stagger", 28, "bodysim hit chest blast 4"),
            film("film_fall", 32, DevChecks.REACT + "hard_fall"),
            new Scene("film_fall_then", 56, DevChecks.REACT + "get_up"),
            new Scene("saw_film", 414, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient piglin", "near", TREAT + "bone_saw other"),
            // Films of the treatments: the work's own ticks and a few more.
            new Scene("work_bandage_own", 122, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "bodysim hit left_forearm cut 5", TREAT + "bandage"),
            new Scene("work_tourniquet_own", 42, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "bodysim hit left_thigh cut 14", TREAT + "tourniquet"),
            new Scene("work_syringe_other", 97, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "summon villager ~ ~ ~1.1 {NoAI:1b,Silent:1b,Tags:[\"d\"],Rotation:[180f,0f]}", TREAT + "painkiller other"),
            new Scene("work_splint_other", 112, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "summon piglin ~ ~ ~1.1 {NoAI:1b,Silent:1b,IsImmuneToZombification:1b,Tags:[\"d\"],Rotation:[180f,0f]}", "bodysim hit left_forearm blunt 14 @e[tag=d,limit=1]", TREAT + "splint other"),
            new Scene("work_stitch_lain", 222, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient piglin", "near", "bodysim hit left_forearm cut 6 @e[tag=d,limit=1]", TREAT + "suture_kit other"),
            new Scene("work_surgery_lain", 472, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient piglin", "near", "bodysim bleed liver @e[tag=d,limit=1]", TREAT + "surgical_kit other"),
            new Scene("work_dab_other", 62, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "summon piglin ~ ~ ~1.1 {NoAI:1b,Silent:1b,IsImmuneToZombification:1b,Tags:[\"d\"],Rotation:[180f,0f]}", "bodysim hit right_forearm cut 5 @e[tag=d,limit=1]", TREAT + "antiseptic other"),
            new Scene("work_mask_lain", 192, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient piglin", "near", TREAT + "anaesthetic_mask other"),
            new Scene("work_pull_other", 62, "close", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "summon piglin ~ ~ ~1.1 {NoAI:1b,Silent:1b,IsImmuneToZombification:1b,Tags:[\"d\"],Rotation:[180f,0f]}", "bodysim embed arrow chest @e[tag=d,limit=1]", TREAT + "pull other"),
            new Scene("treat_tweezers", 34, DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "patient", "tip", TREAT + "tweezers other"),
            new Scene("stretcher", 40, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "stretcher ground", "down"),
            new Scene("stretcher_carried", 40, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "stretcher carried", "down"),
            new Scene("medical_bag_worn", 20, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "bag paramedic"),
            new Scene("medical_bag_open", 20, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "bag leather open"),
            new Scene("company", 30, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "company", "down"),
            new Scene("swat", 11, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "react swat"),
            new Scene("scratch", 20, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "react scratch"),
            new Scene("treat_own_leg", 60, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "bodysim hit left_thigh cut 8", TREAT + "bandage"),
            // The drawings of the steps in the body screen, half way through.
            new Scene("step_mask", 72, step("anaesthetic_mask head 0")),
            new Scene("step_cut", 50, step("surgical_kit chest 0")),
            new Scene("step_find", 80, step("surgical_kit chest 1")),
            new Scene("step_close", 110, step("surgical_kit chest 2")),
            new Scene("step_saw", 60, step("bone_saw left_forearm 0")),
            new Scene("step_tweezers", 50, step("tweezers left_thigh 0")),
            new Scene("step_transplant", 60, step("transplant left_forearm 0")),
            new Scene("step_transplant_all", 900, step("transplant left_forearm 2")),
            new Scene("transplant_zombie_arm", 40, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "graft minecraft:zombie left_forearm", "item replace entity @s weapon.mainhand with minecraft:filled_map", "down"),
            new Scene("transplant_player_leg", 40, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "graft realhumancraft:remains left_shin", "item replace entity @s weapon.mainhand with minecraft:air", "feet"),
            new Scene("autoclave", 40, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "autoclaves", "down"),
            new Scene("medical_cooler", 40, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "coolers", "down"),
            new Scene("prosthetic_leg_wood", 90, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "bodysim amputate left_shin", "bodysim stabilize", CLEAN, "peg left_shin 1", "walk", "feet"),
            new Scene("prosthetic_leg_iron", 90, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "bodysim amputate right_thigh", "bodysim stabilize", CLEAN, "peg right_thigh 2", "walk", "feet"),
            new Scene("prosthetic_arm_wood", 20, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "bodysim amputate right_forearm", "bodysim stabilize", CLEAN, "peg right_forearm 1"),
            new Scene("prosthetic_arm_iron", 20, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "bodysim amputate right_upper_arm", "bodysim stabilize", CLEAN, "peg right_upper_arm 2"),
            new Scene("wheelchair_wood", 24, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "bodysim amputate left_shin", "bodysim stabilize", "chair sit wood", "forward"),
            new Scene("wheelchair_iron", 24, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "chair sit iron", "forward"),
            new Scene("wheelchair_iron_then", 10, "down"),
            new Scene("wheelchair_push", 24, "close", "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "chair push iron", "forward", "down"),
            new Scene("look_pale", 6, "gore ALL", DAY, CLEAN, SWEEP, CLEAR, "bodysim heal", "respawn", "bodysim heal", "bodysim set blood 72", "bodysim set oxygen 66"),
            new Scene("look_pain", 30, "bodysim heal", "bodysim hit chest cut 8", "bodysim hit left_forearm blunt 14", "bodysim hit left_thigh cut 8"));

    private GoreScenes() {}
}
