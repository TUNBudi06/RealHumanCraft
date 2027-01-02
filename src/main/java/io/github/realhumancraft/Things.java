package io.github.realhumancraft;

import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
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
    static class Thing extends Item {
        Thing(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".help", KeyPlan.keys()).withStyle(ChatFormatting.GRAY));
        }
    }

    /** Something swallowed for its effect. */
    private static class Medicine extends Thing {
        private final UseAnim how;
        private final Consumer<LivingEntity> effect;
        private final int ticks;

        Medicine(UseAnim how, Consumer<LivingEntity> effect) {
            this(how, effect, 32);
        }

        Medicine(UseAnim how, Consumer<LivingEntity> effect, int ticks) {
            super(new Properties().stacksTo(16));
            this.how = how;
            this.effect = effect;
            this.ticks = ticks;
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return how;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return ticks;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            return ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (!level.isClientSide) effect.accept(user);
            Journal.note(user, "note.used", stack.getHoverName());
            if (user instanceof Player p && !p.getAbilities().instabuild && how == UseAnim.DRINK) p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE));
            stack.consume(1, user);
            return stack;
        }
    }

    /** Something that is given to a body step by step; see {@link Actions}. */
    static class Treatment extends Thing {
        final Actions.Kind kind;

        Treatment(Actions.Kind kind) {
            this(kind, new Properties().stacksTo(16));
        }

        Treatment(Actions.Kind kind, Properties properties) {
            super(properties);
            this.kind = kind;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer p) Actions.start(p, p, kind, hand);
            return InteractionResultHolder.consume(player.getItemInHand(hand));
        }
    }

    /** A tool that takes out what is stuck in one's own body with a click. */
    private static Item puller(int durability) {
        return new Thing(new Item.Properties().durability(durability)) {
            @Override
            public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
                var stack = player.getItemInHand(hand);
                if (Stuck.of(player).stream().noneMatch(one -> Actions.holds(stack, one))) return InteractionResultHolder.pass(stack);
                if (player instanceof ServerPlayer p) Actions.start(p, p, Actions.Kind.PULL, hand);
                return InteractionResultHolder.consume(stack);
            }
        };
    }

    static final Item FORCEPS = puller(64);
    static final Item ANTIDOTE = new Medicine(UseAnim.DRINK, body -> Poison.cure(body, 0.1f, 0.6f, 0.1f));
    static final Item CHARCOAL = new Medicine(UseAnim.EAT, body -> Poison.cure(body, 0.7f, 0.15f, 1));

    /** Into oneself as before; into one who rose from a player and is held still, it may bring them back (Undead.cure). */
    static final Item ZOMBIE_SERUM = new Medicine(UseAnim.BOW, Undead::serum) {
        @Override
        public net.minecraft.world.InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity other, InteractionHand hand) {
            if (!(other instanceof net.minecraft.world.entity.monster.Zombie z)) return net.minecraft.world.InteractionResult.PASS;
            if (!player.level().isClientSide) {
                String said = Undead.cure(player, z);
                player.displayClientMessage(Component.translatable(said, other.getDisplayName()), true);
                if (said.endsWith("started")) stack.consume(1, player);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(player.level().isClientSide);
        }
    }, WOUND_SERUM = new Medicine(UseAnim.BOW, Undead::woundSerum);
    /** Pressed against the thigh, through clothes: a full dose of adrenaline in half a second, for whoever swells up after a sting. */
    static final Item AUTO_INJECTOR = new Medicine(UseAnim.BOW, Stings::injected, 10);
    /** Rubbed on a sting: the itch stops and the swelling eases. */
    static final Item ITCH_CREAM = new Medicine(UseAnim.BRUSH, Stings::soothe, 40);
    /** Put round a broken neck so the body can be moved without harm; put on again to take it off. */
    static final Item NECK_BRACE = new Thing(new Item.Properties().stacksTo(4)) {
        @Override
        public net.minecraft.world.InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity other, InteractionHand hand) {
            if (!player.level().isClientSide) brace(player, other, stack);
            return net.minecraft.world.InteractionResult.sidedSuccess(player.level().isClientSide);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (!level.isClientSide) brace(player, player, player.getItemInHand(hand));
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
        }
    };

    private static void brace(Player player, LivingEntity body, ItemStack stack) {
        var state = Injuries.copy(Injuries.of(body));
        if (state.remove(Carry.BRACE) != null) {
            if (!player.getAbilities().instabuild) player.getInventory().placeItemBackInInventory(new ItemStack(NECK_BRACE));
        } else {
            state.put(Carry.BRACE, 1f);
            stack.consume(1, player);
        }
        body.setData(Injuries.STATE, state);
        Vitals.watch(body);
        body.level().playSound(null, body.blockPosition(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.1f);
    }

    /** Dark blood drawn from a zombie into a bottle: what the zombie serum is made from. */
    static final Item ZOMBIE_SAMPLE = new Thing(new Item.Properties().stacksTo(16));
    /** Tells whether someone carries the infection. */
    static final Item BLOOD_TEST = new Thing(new Item.Properties().stacksTo(16)) {
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (!level.isClientSide) Undead.test(player, player);
            stack.consume(1, player);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public net.minecraft.world.InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity other, InteractionHand hand) {
            if (!player.level().isClientSide) Undead.test(player, other);
            stack.consume(1, player);
            return net.minecraft.world.InteractionResult.sidedSuccess(player.level().isClientSide);
        }
    };

    static final Item BANDAGE = new Treatment(Actions.Kind.BANDAGE), PAINKILLER = new Treatment(Actions.Kind.PAINKILLER), EPINEPHRINE = new Treatment(Actions.Kind.EPINEPHRINE),
            BOOSTER = new Treatment(Actions.Kind.BOOSTER), REVERSAL = new Treatment(Actions.Kind.REVERSAL), ANTIBIOTIC = new Treatment(Actions.Kind.ANTIBIOTIC), SALINE = new Treatment(Actions.Kind.SALINE), BLOOD_BAG = new Treatment(Actions.Kind.BLOOD);

    static final Item TOURNIQUET = new Treatment(Actions.Kind.TOURNIQUET), SPLINT = new Treatment(Actions.Kind.SPLINT), ANTISEPTIC = new Treatment(Actions.Kind.ANTISEPTIC),
            SUTURE_KIT = new Treatment(Actions.Kind.SUTURE),
            CAST = new Treatment(Actions.Kind.CAST), BURN_SALVE = new Treatment(Actions.Kind.SALVE);
    /** Anaesthetics, and what an operation is done with: three of them before it is blunt. */
    static final Item LOCAL_ANAESTHETIC = new Treatment(Actions.Kind.LOCAL), ANAESTHETIC_MASK = new Treatment(Actions.Kind.MASK),
            SURGICAL_KIT = new Treatment(Actions.Kind.SURGERY, new Item.Properties().durability(3));
    /** Four treatments in one box. */
    static final Item FIRST_AID_KIT = new Treatment(Actions.Kind.KIT, new Item.Properties().durability(4));

    static final Item BONE_SAW = new Treatment(Actions.Kind.SAW, new Item.Properties().durability(32));
    /** Small and gentle: only broken-off tips and stingers, never a whole arrow. */
    static final Item TWEEZERS = puller(64);
    static final Item OPERATING_TABLE = new net.minecraft.world.item.BlockItem(OperatingTable.BLOCK, new Item.Properties()) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".help", KeyPlan.keys()).withStyle(ChatFormatting.GRAY));
        }
    };

    /** Cuffs lock the hands and never work loose; only the key opens them, and no blade cuts them (Grapple). */
    static final Item HANDCUFFS = new Thing(new Item.Properties().stacksTo(4));
    /** Pulled over a prisoner's head: they see nothing and their shouts are muffled (Grapple). */
    static final Item SACK = new Thing(new Item.Properties().stacksTo(16));
    static final Item HANDCUFF_KEY = new Thing(new Item.Properties().stacksTo(1));
    /** Brings a stopped heart back with a shock, a few tries to a charge of its battery (Ghost). */
    static final Item DEFIBRILLATOR = new Thing(new Item.Properties().durability(30));
    static final Item STETHOSCOPE = new Thing(new Item.Properties().stacksTo(1)) {
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer p) Actions.start(p, p, Actions.Kind.EXAMINE, hand);
            return InteractionResultHolder.consume(player.getItemInHand(hand));
        }
    };

    static final Item CRUTCH = new Thing(new Item.Properties().stacksTo(1));

    static final Item WATCH = new Watches.Watch(Watches.Kind.TIME, 60), DIGITAL = new Watches.Watch(Watches.Kind.PULSE, 120), SMART = new Watches.Watch(Watches.Kind.SMART, 90);

    /** Cleans one limb in the other hand before it is sewn on; used up. */
    static final Item STERILIZER = new Thing(new Item.Properties().stacksTo(16)) {
        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.BRUSH;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return 60;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (other(player, hand).is(SEVERED)) return ItemUtils.startUsingInstantly(level, player, hand);
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("realhumancraft.sterilizeWhat"), true);
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (user instanceof Player player && !level.isClientSide) {
                var limb = other(player, player.getUsedItemHand());
                if (!limb.is(SEVERED)) return stack;
                Grafts.sterilise(limb, level);
                player.displayClientMessage(Component.translatable("realhumancraft.sterilized"), true);
                stack.consume(1, user);
            }
            return stack;
        }

        private ItemStack other(Player player, InteractionHand hand) {
            return player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        }
    };

    /** Keeps the body from turning against someone else's limb for a day, and fighting germs a little less well. */
    static final Item IMMUNOSUPPRESSANT = new Medicine(UseAnim.DRINK, Grafts::suppress);

    static final Item AUTOCLAVE = block(Clinic.AUTOCLAVE), COOLER = block(Clinic.COOLER);

    private static Item block(net.minecraft.world.level.block.Block block) {
        return new net.minecraft.world.item.BlockItem(block, new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
                lines.add(Component.translatable(getDescriptionId() + ".help", KeyPlan.keys()).withStyle(ChatFormatting.GRAY));
            }
        };
    }

    /** A part of a body, as it was when someone picked it up. */
    static final Item SEVERED = new Item(new Item.Properties().stacksTo(1)) {
        @Override
        public boolean hasCustomEntity(ItemStack stack) {
            return true;
        }

        @Override
        public Entity createEntity(Level level, Entity location, ItemStack stack) {
            return Pieces.put(level, location, stack);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            if (context.level() == null) return;
            if (Grafts.tooltip(stack, context.level(), lines)) return;
            lines.add(Component.translatable("realhumancraft.piece." + (Pieces.age(stack, context.level()) < Pieces.FRESH ? "fresh" : "old")).withStyle(ChatFormatting.GRAY));
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
            if (!level.isClientSide && level.getGameTime() % Grafts.EVERY == 0) Grafts.weather(stack, level, holder.blockPosition());
        }
    };
    static final EntityType<Remains> REMAINS = EntityType.Builder.<Remains>of(Remains::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(8).build("remains");

    static void each(BiConsumer<String, Item> use) {
        use.accept("forceps", FORCEPS);
        use.accept("antidote", ANTIDOTE);
        use.accept("activated_charcoal", CHARCOAL);
        use.accept("bandage", BANDAGE);
        use.accept("painkiller", PAINKILLER);
        use.accept("epinephrine", EPINEPHRINE);
        use.accept("booster", BOOSTER);
        use.accept("anaesthetic_reversal", REVERSAL);
        use.accept("antibiotic", ANTIBIOTIC);
        use.accept("saline", SALINE);
        use.accept("blood_bag", BLOOD_BAG);
        use.accept("tourniquet", TOURNIQUET);
        use.accept("splint", SPLINT);
        use.accept("antiseptic", ANTISEPTIC);
        use.accept("suture_kit", SUTURE_KIT);
        use.accept("cast", CAST);
        use.accept("wooden_prosthetic_leg", Prosthetics.WOODEN_LEG);
        use.accept("iron_prosthetic_leg", Prosthetics.IRON_LEG);
        use.accept("wooden_prosthetic_arm", Prosthetics.WOODEN_ARM);
        use.accept("iron_prosthetic_arm", Prosthetics.IRON_ARM);
        use.accept("burn_salve", BURN_SALVE);
        use.accept("first_aid_kit", FIRST_AID_KIT);
        use.accept("local_anaesthetic", LOCAL_ANAESTHETIC);
        use.accept("anaesthetic_mask", ANAESTHETIC_MASK);
        use.accept("surgical_kit", SURGICAL_KIT);
        use.accept("bone_saw", BONE_SAW);
        use.accept("tweezers", TWEEZERS);
        use.accept("operating_table", OPERATING_TABLE);
        use.accept("sterilizer", STERILIZER);
        use.accept("autoclave", AUTOCLAVE);
        use.accept("medical_cooler", COOLER);
        use.accept("immunosuppressant", IMMUNOSUPPRESSANT);
        use.accept("wooden_wheelchair", Wheelchair.WOODEN_ITEM);
        use.accept("iron_wheelchair", Wheelchair.IRON_ITEM);
        use.accept("stretcher", Stretcher.ITEM);
        use.accept("medical_bag", Bags.CLOTH);
        use.accept("leather_medical_bag", Bags.LEATHER);
        use.accept("paramedic_bag", Bags.PARAMEDIC);
        use.accept("stethoscope", STETHOSCOPE);
        use.accept("crutch", CRUTCH);
        use.accept("zombie_serum", ZOMBIE_SERUM);
        use.accept("zombie_sample", ZOMBIE_SAMPLE);
        use.accept("auto_injector", AUTO_INJECTOR);
        use.accept("itch_cream", ITCH_CREAM);
        use.accept("neck_brace", NECK_BRACE);
        use.accept("wound_serum", WOUND_SERUM);
        use.accept("blood_test", BLOOD_TEST);
        use.accept("watch", WATCH);
        use.accept("digital_watch", DIGITAL);
        use.accept("smartwatch", SMART);
        use.accept("uv_flashlight", UvLight.LAMP);
        use.accept("uv_battery", UvLight.BATTERY);
        use.accept("handcuffs", HANDCUFFS);
        use.accept("sack", SACK);
        use.accept("handcuff_key", HANDCUFF_KEY);
        use.accept("defibrillator", DEFIBRILLATOR);
    }

    static void register(RegisterEvent e) {
        e.register(Registries.BLOCK, Injuries.id("operating_table"), () -> OperatingTable.BLOCK);
        each((name, item) -> e.register(Registries.ITEM, Injuries.id(name), () -> item));
        e.register(Registries.ITEM, Injuries.id("severed_part"), () -> SEVERED);
        e.register(Registries.ENTITY_TYPE, Injuries.id("remains"), () -> REMAINS);
        e.register(Registries.ENTITY_TYPE, Injuries.id("lodged"), () -> Lodged.TYPE);
        e.register(Registries.ENTITY_TYPE, Injuries.id("thrown"), () -> Thrown.TYPE);
        e.register(Registries.ENTITY_TYPE, Injuries.id("wheelchair"), () -> Wheelchair.TYPE);
        e.register(Registries.ENTITY_TYPE, Injuries.id("stretcher"), () -> Stretcher.TYPE);
        // Whatever is not named here is medical, so a new item is never missing.
        var furniture = Set.of("operating_table", "sterilizer", "autoclave", "medical_cooler", "wooden_wheelchair", "iron_wheelchair", "stretcher");
        var gear = Set.of("medical_bag", "leather_medical_bag", "paramedic_bag", "watch", "digital_watch", "smartwatch");
        var tools = Set.of("uv_flashlight", "uv_battery", "handcuffs", "handcuff_key", "sack");
        tab(e, "items", null, FORCEPS, name -> !furniture.contains(name) && !gear.contains(name) && !tools.contains(name));
        tab(e, "furniture", "items", OPERATING_TABLE, furniture::contains);
        tab(e, "gear", "furniture", Bags.PARAMEDIC, gear::contains);
        tab(e, "tools", "gear", UvLight.LAMP, tools::contains);
    }

    private static void tab(RegisterEvent e, String id, String after, Item icon, Predicate<String> holds) {
        e.register(Registries.CREATIVE_MODE_TAB, Injuries.id(id), () -> {
            var tab = CreativeModeTab.builder().title(Component.translatable("itemGroup.realhumancraft." + id)).icon(() -> new ItemStack(icon))
                    .displayItems((p, out) -> each((name, item) -> { if (holds.test(name)) out.accept(item); }));
            if (after != null) tab.withTabsBefore(Injuries.id(after));
            return tab.build();
        });
    }

    private Things() {}
}
