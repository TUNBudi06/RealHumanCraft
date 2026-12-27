package io.github.realhumancraft;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.RegisterEvent;

/** The mod's items. */
final class Things {
    /** Anything that can hold on to an arrow tip. */
    static final TagKey<Item> TONGS = TagKey.create(Registries.ITEM, Injuries.id("tongs"));

    /** A tool or medicine that says in its tooltip what it is for. */
    private static class Thing extends Item {
        Thing(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".help").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Something swallowed for its effect. */
    private static final class Medicine extends Thing {
        private final UseAnim how;
        private final Consumer<LivingEntity> effect;

        Medicine(UseAnim how, Consumer<LivingEntity> effect) {
            super(new Properties().stacksTo(16));
            this.how = how;
            this.effect = effect;
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return how;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return 32;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            return ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (!level.isClientSide) effect.accept(user);
            if (user instanceof Player p && !p.getAbilities().instabuild && how == UseAnim.DRINK) p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE));
            stack.consume(1, user);
            return stack;
        }
    }

    static final Item FORCEPS = new Thing(new Item.Properties().durability(64)) {
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (Stuck.of(player).isEmpty()) return InteractionResultHolder.pass(stack);
            if (player instanceof ServerPlayer p && Actions.start(p, p, Actions.Kind.TOOL)) stack.hurtAndBreak(1, p, LivingEntity.getSlotForHand(hand));
            return InteractionResultHolder.consume(stack);
        }
    };
    static final Item ANTIDOTE = new Medicine(UseAnim.DRINK, body -> Poison.cure(body, 0.1f, 0.6f, 0.1f));
    static final Item CHARCOAL = new Medicine(UseAnim.EAT, body -> Poison.cure(body, 0.7f, 0.15f, 1));

    static final Item WATCH = new Watches.Watch(Watches.Kind.TIME, 60), DIGITAL = new Watches.Watch(Watches.Kind.PULSE, 120), SMART = new Watches.Watch(Watches.Kind.SMART, 90);

    static void each(BiConsumer<String, Item> use) {
        use.accept("forceps", FORCEPS);
        use.accept("antidote", ANTIDOTE);
        use.accept("activated_charcoal", CHARCOAL);
        use.accept("watch", WATCH);
        use.accept("digital_watch", DIGITAL);
        use.accept("smartwatch", SMART);
    }

    static void register(RegisterEvent e) {
        each((name, item) -> e.register(Registries.ITEM, Injuries.id(name), () -> item));
        e.register(Registries.CREATIVE_MODE_TAB, Injuries.id("items"), () -> CreativeModeTab.builder().title(Component.literal("RealHumanCraft"))
                .icon(() -> new ItemStack(FORCEPS)).displayItems((p, out) -> each((name, item) -> out.accept(item))).build());
    }

    private Things() {}
}
