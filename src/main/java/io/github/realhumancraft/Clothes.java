package io.github.realhumancraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;

/** Blood on what someone wears, and holes in it: how they come, and how water and a thread get rid of them. */
final class Clothes {
    /** Before the name of a region: how much blood its clothes have soaked up, 0 to 1. */
    static final String STAIN = "vital.stain.";
    /** What the worst wound adds each second, and what rain and swimming wash out. */
    private static final float SOAKS = 0.05f, RAIN = 0.02f, SWIMMING = 0.1f;

    static void live(ServerPlayer player, Map<String, Float> after, float seconds) {
        float washed = (player.isInWater() ? SWIMMING : player.isInWaterOrRain() ? RAIN : 0) * seconds;
        if (washed > 0) {
            after.replaceAll((key, value) -> key.startsWith(STAIN) ? Math.max(0, value - washed) : value);
            after.values().removeIf(value -> value == 0);
            if (player.isInWater() && player.getRandom().nextInt(20) == 0) rinse(player);
        }
        for (String region : Anatomy.of(player).regions()) {
            float bleeds = after.getOrDefault(region + ".bleed", 0f);
            if (bleeds > 0.05f) after.merge(STAIN + region, bleeds * SOAKS * seconds, (a, b) -> Math.min(1, a + b));
        }
    }

    private static boolean bloody(LivingEntity body) {
        return Injuries.of(body).keySet().stream().anyMatch(key -> key.startsWith(STAIN) || key.equals(Vitals.HANDS))
                || Armor.SLOTS.stream().anyMatch(slot -> Armor.dents(body.getItemBySlot(slot)).stream().anyMatch(m -> m.kind() == Armor.BLOOD));
    }

    /** Empty hands at a cauldron with water. True when there was something to wash. */
    static boolean wash(Player player, InteractionHand hand, BlockPos at) {
        var block = player.level().getBlockState(at);
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty() || !block.is(Blocks.WATER_CAULDRON) || !bloody(player)) return false;
        if (player instanceof ServerPlayer p && Actions.start(p, p, Actions.Kind.WASH, hand)) LayeredCauldronBlock.lowerFillLevel(block, p.level(), at);
        return true;
    }

    /** {@code share} of all the blood goes. */
    static void washed(ServerPlayer player, float share) {
        var state = Injuries.copy(Injuries.of(player));
        state.replaceAll((key, value) -> key.startsWith(STAIN) || key.equals(Vitals.HANDS) ? value * (1 - share) : value);
        state.values().removeIf(value -> value < 0.001f);
        player.setData(Injuries.STATE, state);
        if (share == 1) rinse(player);
    }

    private static void rinse(LivingEntity body) {
        for (var slot : Armor.SLOTS) {
            var piece = body.getItemBySlot(slot);
            var clean = Armor.dents(piece).stream().filter(m -> m.kind() != Armor.BLOOD).toList();
            if (clean.size() < Armor.dents(piece).size()) piece.set(Armor.DENTS, clean);
        }
    }

    /** The region with the newest hole in its clothes, or null. */
    static String torn(LivingEntity body) {
        return Marks.of(body).reversed().stream().filter(Marks.Mark::bares).map(Marks.Mark::region).findFirst().orElse(null);
    }

    static void sew(ServerPlayer player, InteractionHand hand) {
        if (torn(player) == null) player.displayClientMessage(Component.translatable("realhumancraft.nothing_torn"), true);
        else Actions.start(player, player, Actions.Kind.SEW, hand);
    }

    /** One thread closes every hole over one region. */
    static void sewn(ServerPlayer player, String region) {
        List<Marks.Mark> marks = new ArrayList<>(Marks.of(player));
        marks.replaceAll(m -> m.region().equals(region) ? m.sewn() : m);
        player.setData(Marks.MARKS, List.copyOf(marks));
    }

    private Clothes() {}
}
