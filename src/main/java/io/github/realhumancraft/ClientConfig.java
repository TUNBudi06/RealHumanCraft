package io.github.realhumancraft;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

final class ClientConfig {
    /** The order matches the mode numbers in native/gpu/src/schedule.rs. */
    enum Compute implements TranslatableEnum {
        AUTO, INTEGRATED_GPU, DISCRETE_GPU, CPU, SPLIT;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("realhumancraft.compute." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Its order matches Cuda in native/gpu/src/schedule.rs. */
    enum Cuda implements TranslatableEnum {
        AUTO, ALWAYS, NEVER;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("realhumancraft.cuda." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** What a severed limb shows; the order is that of the gore number in native/gore/src/lib.rs. */
    enum Gore implements TranslatableEnum {
        SKIN_ONLY, SOME, ALL;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("realhumancraft.gore." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** When the keys that can be used are shown. */
    enum Hinting implements TranslatableEnum {
        ALWAYS, NEW_ONLY, OFF;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("realhumancraft.hinting." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** How much of a throw's flight the thrower is shown. */
    enum ThrowLine implements TranslatableEnum {
        OFF, SHORT, FULL;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("realhumancraft.configuration.throwLine." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    /** When the fighting stance goes up. */
    enum Guard implements TranslatableEnum {
        AUTOMATIC, MANUAL, OFF;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("realhumancraft.guard." + name().toLowerCase(Locale.ROOT));
        }
    }

    enum Corner implements TranslatableEnum {
        BOTTOM_RIGHT(false, false), BOTTOM_LEFT(false, true), TOP_RIGHT(true, false), TOP_LEFT(true, true);

        final boolean top, left;

        Corner(boolean top, boolean left) {
            this.top = top;
            this.left = left;
        }

        @Override
        public Component getTranslatedName() {
            return Component.translatable("realhumancraft.corner." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** A set of values for all settings that cost frames or memory. */
    enum Preset implements TranslatableEnum {
        LAPTOP_LOW(12, 10, 128, 12, 200), LAPTOP_MEDIUM(40, 30, 2048, 5, 600), STRONG_PC(150, 90, 4096, 2, 1500);

        final int ragdolls, seconds, videoMemory, skinTicks, stains;

        Preset(int ragdolls, int seconds, int videoMemory, int skinTicks, int stains) {
            this.ragdolls = ragdolls;
            this.seconds = seconds;
            this.videoMemory = videoMemory;
            this.skinTicks = skinTicks;
            this.stains = stains;
        }

        @Override
        public Component getTranslatedName() {
            return Component.translatable("realhumancraft.preset." + name().toLowerCase(Locale.ROOT));
        }
    }

    static final ModConfigSpec SPEC;
    static final ModConfigSpec.EnumValue<Preset> PRESET;
    static final ModConfigSpec.IntValue EFFECTS, SHAKE, BODY_SOUNDS, HIT_SOUNDS;
    static final ModConfigSpec.IntValue BLOOD, STAINS, SKIN_TICKS, STRONG_MEMORY, FPS;
    static final ModConfigSpec.BooleanValue RAGDOLLS, HEAD_CAMERA, MOTION, SKIN, LENS, DEPTH, DARK_NIGHTS;
    static final ModConfigSpec.IntValue MAX, SECONDS, SPLIT, VIDEO_MEMORY, CUDA_FROM;
    static final ModConfigSpec.EnumValue<Compute> COMPUTE;
    /** One for each system of {@link Cost} that a graphics card can do; AUTO follows {@link #COMPUTE}. */
    private static final Map<Cost, ModConfigSpec.EnumValue<Compute>> OWN = new EnumMap<>(Cost.class);
    static final ModConfigSpec.BooleanValue NO_CPU_FALLBACK;
    static final ModConfigSpec.EnumValue<Cuda> CUDA;
    static final ModConfigSpec.EnumValue<Gore> GORE;
    static final ModConfigSpec.ConfigValue<List<? extends String>> EXCEPT, ONLY;
    static final ModConfigSpec.EnumValue<Hinting> HINTS;
    static final ModConfigSpec.BooleanValue FOLK;
    static final ModConfigSpec.IntValue FACES;
    static final ModConfigSpec.BooleanValue SIMPLE_STEPS, HIGHLIGHT, FIRST_PERSON_BODY, HIT_STOP, ITEMS_LIE;
    static final ModConfigSpec.EnumValue<Corner> HINT_PLACE;
    static final ModConfigSpec.EnumValue<Guard> STANCE;
    static final ModConfigSpec.EnumValue<ThrowLine> THROW_LINE;
    static final ModConfigSpec.ConfigValue<List<? extends String>> NO_STANCE;
    static final ModConfigSpec.IntValue HINT_SIZE;

    static {
        var b = new ModConfigSpec.Builder();
        b.translation("realhumancraft.configuration.preset");
        PRESET = b.comment("Choosing one sets the number and time of ragdolls, the video memory, stains of blood and how often wounds are painted").defineEnum("preset", Preset.LAPTOP_MEDIUM);
        b.translation("realhumancraft.configuration.fps");
        FPS = b.comment("Pictures per second below which this mod shows less detail").defineInRange("fps", 60, 20, 240);
        b.translation("realhumancraft.configuration.motion");
        MOTION = b.comment("Everyone breathes, leans and swings between their animations").define("motion", true);
        b.translation("realhumancraft.configuration.skin");
        SKIN = b.comment("Wounds are painted onto the skin of players").define("skin", true);
        b.translation("realhumancraft.configuration.gore");
        GORE = b.comment("What severed limbs show: the same shapes in the colour of the skin, flesh and bone, or every flap and thread as well").defineEnum("gore", Gore.SOME);
        b.translation("realhumancraft.configuration.viewEffects");
        EFFECTS = b.comment("Blur, faded colours, moments of black and swaying when your body is in trouble, in percent; 0 for none").defineInRange("viewEffects", 100, 0, 100);
        b.translation("realhumancraft.configuration.shake");
        SHAKE = b.comment("How much blows shake your view, in percent; 0 for not at all").defineInRange("shake", 100, 0, 100);
        b.translation("realhumancraft.configuration.hitStop");
        HIT_STOP = b.comment("Whether the picture stands for an instant when a blow lands").define("hitStop", true);
        b.translation("realhumancraft.configuration.itemsLie");
        ITEMS_LIE = b.comment("Dropped items fall, bounce and lie on the ground; off, Minecraft's spinning ones").define("itemsLie", true);
        b.translation("realhumancraft.configuration.hitSounds");
        HIT_SOUNDS = b.comment("Sounds of flesh, bone, wood, metal and armour when a blow lands, in percent; 0 for none").defineInRange("hitSounds", 100, 0, 100);
        b.translation("realhumancraft.configuration.bodySounds");
        BODY_SOUNDS = b.comment("Your own heartbeat and ringing ears, in percent; 0 for none").defineInRange("bodySounds", 100, 0, 100);
        b.translation("realhumancraft.configuration.strongMemory");
        STRONG_MEMORY = b.comment("Megabytes of video memory from which a graphics card may count as strong").defineInRange("strongMemory", 6000, 0, 100000);
        b.translation("realhumancraft.configuration.ragdolls");
        RAGDOLLS = b.comment("Dead creatures fall as ragdolls").define("ragdolls", true);
        b.translation("realhumancraft.configuration.darkNights");
        DARK_NIGHTS = b.comment("Nights are dark without a light, lighter under a full moon, eyes need a while to get used to the dark, and mornings are misty").define("darkNights", true);
        b.translation("realhumancraft.configuration.headCamera");
        HEAD_CAMERA = b.comment("In first person, your view falls with your head when you die").define("headCamera", true);
        b.translation("realhumancraft.configuration.maxRagdolls");
        MAX = b.comment("The oldest ragdoll disappears when there are more than this").defineInRange("maxRagdolls", 40, 1, 500);
        b.translation("realhumancraft.configuration.ragdollSeconds");
        SECONDS = b.comment("Seconds before a ragdoll disappears").defineInRange("ragdollSeconds", 30, 1, 3600);
        b.translation("realhumancraft.configuration.compute");
        COMPUTE = b.comment("Where everything is calculated that a graphics card can do").defineEnum("compute", Compute.AUTO);
        for (var system : Cost.values()) {
            if (!system.gpu) continue;
            var name = "compute_" + system.name().toLowerCase(Locale.ROOT);
            b.translation("realhumancraft.configuration." + name);
            OWN.put(system, b.comment("Where this one is calculated; AUTO follows compute").defineEnum(name, Compute.AUTO));
        }
        b.translation("realhumancraft.configuration.noCpuFallback");
        NO_CPU_FALLBACK = b.comment("A forced graphics card that fails stops its system with an error instead of using the processor").define("noCpuFallback", false);
        b.translation("realhumancraft.configuration.split");
        SPLIT = b.comment("Percent of the work for the discrete card when compute is SPLIT").defineInRange("split", 70, 0, 100);
        b.translation("realhumancraft.configuration.videoMemory");
        VIDEO_MEMORY = b.comment("Most megabytes this mod uses on a graphics card with its own memory; beyond that the other card or the CPU works").defineInRange("videoMemory", 2048, 0, 8192);
        b.translation("realhumancraft.configuration.cuda");
        CUDA = b.comment("Whether an NVIDIA card does heavy work through CUDA; AUTO measures first which way is faster").defineEnum("cuda", Cuda.AUTO);
        b.translation("realhumancraft.configuration.cudaFrom");
        CUDA_FROM = b.comment("Moving ragdolls from which the work counts as heavy").defineInRange("cudaFrom", 50, 1, 10000);
        b.translation("realhumancraft.configuration.skinTicks");
        SKIN_TICKS = b.comment("Ticks between two paintings of one player's wounds").defineInRange("skinTicks", 5, 1, 100);
        b.translation("realhumancraft.configuration.blood");
        BLOOD = b.comment("How much blood is shown, in percent of what a body really loses; 0 shows none").defineInRange("blood", 100, 0, 200);
        b.translation("realhumancraft.configuration.deepWounds");
        DEPTH = b.comment("Wounds and bandages have depth; off, they are only painted on the skin, which costs less").define("deepWounds", true);
        b.translation("realhumancraft.configuration.cameraBlood");
        LENS = b.comment("Blood from close by lands on your view until it runs off or you wipe it").define("cameraBlood", true);
        b.translation("realhumancraft.configuration.maxStains");
        STAINS = b.comment("The oldest stain of blood disappears when there are more than this").defineInRange("maxStains", 600, 0, 5000);
        b.translation("realhumancraft.configuration.exceptMobs");
        EXCEPT = b.comment("Creatures without ragdoll, such as minecraft:cow").defineListAllowEmpty("exceptMobs", List.of(), () -> "", String.class::isInstance);
        b.translation("realhumancraft.configuration.onlyMobs");
        ONLY = b.comment("If not empty, only these creatures get a ragdoll").defineListAllowEmpty("onlyMobs", List.of(), () -> "", String.class::isInstance);
        b.translation("realhumancraft.configuration.simpleSteps");
        SIMPLE_STEPS = b.comment("Treating in the body screen only takes holding the button, with a fair result").define("simpleSteps", false);
        b.translation("realhumancraft.configuration.firstPersonBody");
        FIRST_PERSON_BODY = b.comment("In first person you see your own body from the eyes of its head; off, Minecraft's own hands and camera").define("firstPersonBody", true);
        b.translation("realhumancraft.configuration.regionHighlight");
        FOLK = b.comment("Villagers, wandering traders and zombie villagers look like people; reload resources (F3+T) after a change").define("humanVillagers", true);
        FACES = b.comment("How near, in blocks, a villager's face blinks and shows how they feel").defineInRange("villagerFaces", 24, 0, 128);
        HIGHLIGHT = b.comment("With a treatment in hand, the part of a patient under the crosshair lights up faintly").define("regionHighlight", true);
        b.translation("realhumancraft.configuration.keyHints");
        HINTS = b.comment("Keys that can be used now; NEW_ONLY hides a hint once you know it").defineEnum("keyHints", Hinting.NEW_ONLY);
        b.translation("realhumancraft.configuration.keyHintPlace");
        HINT_PLACE = b.comment("The corner of the screen for key hints").defineEnum("keyHintPlace", Corner.BOTTOM_RIGHT);
        b.translation("realhumancraft.configuration.keyHintSize");
        HINT_SIZE = b.comment("Size of the key hints, in percent").defineInRange("keyHintSize", 100, 50, 200);
        b.translation("realhumancraft.configuration.stance");
        STANCE = b.comment("When the fighting stance goes up: by itself, by its key, or never").defineEnum("stance", Guard.AUTOMATIC);
        b.translation("realhumancraft.configuration.throwLine");
        THROW_LINE = b.comment("The line a throw will fly, while winding up: all of it, its start, or none").defineEnum("throwLine", ThrowLine.FULL);
        b.translation("realhumancraft.configuration.noStance");
        NO_STANCE = b.comment("Items that never raise a stance, such as minecraft:stick").defineListAllowEmpty("noStance", List.of(), () -> "", String.class::isInstance);
        SPEC = b.build();
    }

    static boolean allows(EntityType<?> type) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        return RAGDOLLS.get() && !EXCEPT.get().contains(id) && (ONLY.get().isEmpty() || ONLY.get().contains(id));
    }

    /** Where a system is to be calculated: its own setting, or else the one for everything. */
    static Compute compute(Cost system) {
        var own = OWN.containsKey(system) ? OWN.get(system).get() : Compute.AUTO;
        return own == Compute.AUTO ? COMPUTE.get() : own;
    }

    /** True where the player asked for a graphics card rather than leaving the choice to us. */
    static boolean forced(Compute mode) {
        return mode != Compute.AUTO && mode != Compute.CPU;
    }

    private static Preset applied;

    /** Writes the values of a preset once, right after someone chose it; they can be changed one by one afterwards. */
    static void followPreset() {
        var chosen = PRESET.get();
        if (applied != null && chosen != applied) {
            MAX.set(chosen.ragdolls);
            SECONDS.set(chosen.seconds);
            VIDEO_MEMORY.set(chosen.videoMemory);
            SKIN_TICKS.set(chosen.skinTicks);
            STAINS.set(chosen.stains);
            SPEC.save();
        }
        applied = chosen;
    }

    // While the game is slow everything gets a part of its setting.
    static int ragdolls() {
        return Math.max(1, MAX.get() * Math.min(Cost.RAGDOLLS.pick(100, 70, 45, 25), Cost.DRAW_RAGDOLLS.pick(100, 70, 45, 25)) / 100);
    }

    static int seconds() {
        return SECONDS.get();
    }

    static int skinTicks() {
        return SKIN_TICKS.get() * Cost.SKIN.pick(1, 2, 3, 5);
    }

    static int stains() {
        return STAINS.get() * Cost.BLOOD.pick(100, 60, 35, 15) / 100;
    }

    /** Megabytes of video memory to take at most: half of the card stays for Minecraft, when its size is known. */
    static int videoMemory(int card) {
        return card > 0 ? Math.min(VIDEO_MEMORY.get(), card / 2) : VIDEO_MEMORY.get();
    }

    private ClientConfig() {}
}
