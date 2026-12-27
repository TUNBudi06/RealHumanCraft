package io.github.realhumancraft;

import java.util.List;
import java.util.Locale;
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

    static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue RAGDOLLS, HEAD_CAMERA;
    static final ModConfigSpec.IntValue MAX, SECONDS, SPLIT, VIDEO_MEMORY;
    static final ModConfigSpec.EnumValue<Compute> COMPUTE;
    static final ModConfigSpec.ConfigValue<List<? extends String>> EXCEPT, ONLY;

    static {
        var b = new ModConfigSpec.Builder();
        b.translation("realhumancraft.configuration.ragdolls");
        RAGDOLLS = b.comment("Dead creatures fall as ragdolls").define("ragdolls", true);
        b.translation("realhumancraft.configuration.headCamera");
        HEAD_CAMERA = b.comment("In first person, your view falls with your head when you die").define("headCamera", true);
        b.translation("realhumancraft.configuration.maxRagdolls");
        MAX = b.comment("The oldest ragdoll disappears when there are more than this").defineInRange("maxRagdolls", 40, 1, 500);
        b.translation("realhumancraft.configuration.ragdollSeconds");
        SECONDS = b.comment("Seconds before a ragdoll disappears").defineInRange("ragdollSeconds", 30, 1, 3600);
        b.translation("realhumancraft.configuration.compute");
        COMPUTE = b.comment("Where ragdolls are calculated").defineEnum("compute", Compute.AUTO);
        b.translation("realhumancraft.configuration.split");
        SPLIT = b.comment("Percent of the work for the discrete card when compute is SPLIT").defineInRange("split", 70, 0, 100);
        b.translation("realhumancraft.configuration.videoMemory");
        VIDEO_MEMORY = b.comment("Most megabytes this mod uses on a graphics card with its own memory; beyond that the other card or the CPU works").defineInRange("videoMemory", 512, 0, 8192);
        b.translation("realhumancraft.configuration.exceptMobs");
        EXCEPT = b.comment("Creatures without ragdoll, such as minecraft:cow").defineListAllowEmpty("exceptMobs", List.of(), () -> "", String.class::isInstance);
        b.translation("realhumancraft.configuration.onlyMobs");
        ONLY = b.comment("If not empty, only these creatures get a ragdoll").defineListAllowEmpty("onlyMobs", List.of(), () -> "", String.class::isInstance);
        SPEC = b.build();
    }

    static boolean allows(EntityType<?> type) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        return RAGDOLLS.get() && !EXCEPT.get().contains(id) && (ONLY.get().isEmpty() || ONLY.get().contains(id));
    }

    private ClientConfig() {}
}
