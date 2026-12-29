package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * What gets into the blood, the belly or the flesh: data/realhumancraft/data_maps/item/poison.json per portion, and
 * data_maps/mob_effect/poison.json per second of the effect. Other mods can add their own there.
 *
 * @param venom  goes into the blood
 * @param food   upsets the stomach
 * @param wither kills the flesh where the body was hit last
 * @param chance how likely one portion is bad at all
 */
record Poison(float venom, float food, float wither, float chance) {
    private static final Codec<Poison> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.optionalFieldOf("venom", 0f).forGetter(Poison::venom), Codec.FLOAT.optionalFieldOf("food", 0f).forGetter(Poison::food),
            Codec.FLOAT.optionalFieldOf("wither", 0f).forGetter(Poison::wither), Codec.FLOAT.optionalFieldOf("chance", 1f).forGetter(Poison::chance)).apply(i, Poison::new));
    static final DataMapType<Item, Poison> ITEMS = DataMapType.builder(Injuries.id("poison"), Registries.ITEM, CODEC).build();
    static final DataMapType<MobEffect, Poison> EFFECTS = DataMapType.builder(Injuries.id("poison"), Registries.MOB_EFFECT, CODEC).build();

    /** Until when each effect has already been counted, so standing in a cloud doesn't count double. */
    private static final Map<LivingEntity, Map<Holder<MobEffect>, Long>> COUNTED = new WeakHashMap<>();

    /** Players carry poison in their blood instead of losing Minecraft's health points. */
    static void onEffect(MobEffectEvent.Applicable e) {
        var effect = e.getEffectInstance();
        if (effect == null || !(e.getEntity() instanceof Player player) || player.level().isClientSide || player.getAbilities().invulnerable) return;
        var poison = effect.getEffect().getData(EFFECTS);
        if (poison == null) return;
        e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        // The sting has already brought its own venom.
        if (effect.getEffect().value() == MobEffects.POISON.value() && Stings.justStung(player)) return;
        long now = player.level().getGameTime(), end = now + (effect.isInfiniteDuration() ? 20 * 60 : effect.getDuration());
        var counted = COUNTED.computeIfAbsent(player, k -> new HashMap<>());
        long from = Math.max(now, counted.getOrDefault(effect.getEffect(), 0L));
        if (end <= from) return;
        counted.put(effect.getEffect(), end);
        take(player, poison, (end - from) / 20f * (effect.getAmplifier() + 1));
    }

    static void onMeal(Player player, ItemStack eaten) {
        var poison = eaten.getItemHolder().getData(ITEMS);
        if (poison != null && player.getRandom().nextFloat() < poison.chance) take(player, poison, 1);
        if (eaten.is(Items.MILK_BUCKET) && ServerConfig.MILK_CURES_POISON.get()) cure(player, 0, 0, 1);
    }

    static void take(LivingEntity body, Poison poison, float times) {
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        mix(state, "vital.venom", poison.venom * times);
        mix(state, "vital.food", poison.food * times);
        if (poison.wither > 0) mix(state, Injuries.lastHit(body) + ".wither", poison.wither * times);
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
    }

    /** Never quite reaches 1, however much is taken. */
    private static void mix(Map<String, Float> state, String key, float dose) {
        if (dose > 0) state.merge(key, 1 - (float) Math.exp(-dose), (a, b) -> 1 - (1 - a) * (1 - b));
    }

    /** What is left of venom, of bad food and, at most, of withered flesh. */
    static void cure(LivingEntity body, float venom, float food, float wither) {
        Map<String, Float> state = Injuries.copy(Injuries.of(body));
        state.computeIfPresent("vital.venom", (k, v) -> v * venom);
        state.computeIfPresent("vital.food", (k, v) -> v * food);
        state.computeIfPresent("vital.nausea", (k, v) -> v * Math.max(venom, food));
        state.replaceAll((k, v) -> k.endsWith(".wither") ? Math.min(v, wither) : v);
        state.values().removeIf(v -> v == 0);
        body.setData(Injuries.STATE, state);
        body.removeEffect(MobEffects.CONFUSION);
    }
}
