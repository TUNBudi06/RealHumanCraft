package io.github.realhumancraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/** What one portion gives, as shares of a full need: data/realhumancraft/data_maps/item/nutrition.json. */
record Nutrition(float protein, float carbs, float vitamins, float water) {
    static final DataMapType<Item, Nutrition> MAP = DataMapType.builder(Injuries.id("nutrition"), Registries.ITEM,
            RecordCodecBuilder.<Nutrition>create(i -> i.group(
                    Codec.FLOAT.optionalFieldOf("protein", 0f).forGetter(Nutrition::protein),
                    Codec.FLOAT.optionalFieldOf("carbs", 0f).forGetter(Nutrition::carbs),
                    Codec.FLOAT.optionalFieldOf("vitamins", 0f).forGetter(Nutrition::vitamins),
                    Codec.FLOAT.optionalFieldOf("water", 0f).forGetter(Nutrition::water)).apply(i, Nutrition::new))).build();

    /** Null for things that are no food. Food nobody described, such as from another mod, gives a bit of everything. */
    static Nutrition of(ItemStack stack) {
        var own = stack.getItemHolder().getData(MAP);
        if (own != null) return own;
        var food = stack.get(DataComponents.FOOD);
        return food == null ? null : new Nutrition(food.nutrition() * 0.02f, food.nutrition() * 0.04f, food.nutrition() * 0.01f, 0.03f);
    }
}
