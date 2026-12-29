package io.github.realhumancraft;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Two boxes of a clinic without screens, filled and emptied by right click: the autoclave boils a limb or some tools
 * sterile with water and heat from below, the medical cooler holds limbs and blood bags and, with ice in it, keeps the
 * limbs from going off.
 */
final class Clinic {
    static final BooleanProperty WATER = BooleanProperty.create("water"), FILLED = BooleanProperty.create("filled"), LIT = BlockStateProperties.LIT;
    /** Ticks of one round of the autoclave. */
    static final int BOILS = 400;
    private static final int LIMBS = 6, TOOLS = 4, SLOTS = 10;

    static final Box AUTOCLAVE = new Box(true), COOLER = new Box(false);
    static BlockEntityType<Store> STORE;

    static void register(RegisterEvent e) {
        e.register(Registries.BLOCK, Injuries.id("autoclave"), () -> AUTOCLAVE);
        e.register(Registries.BLOCK, Injuries.id("medical_cooler"), () -> COOLER);
        e.register(Registries.BLOCK_ENTITY_TYPE, Injuries.id("clinic"), () -> STORE = BlockEntityType.Builder.of(Store::new, AUTOCLAVE, COOLER).build(null));
    }

    /** Ticks of cold that one lump gives. */
    private static int cold(ItemStack stack) {
        return stack.is(Items.SNOWBALL) ? 1200 : stack.is(Items.SNOW_BLOCK) ? 4800 : stack.is(Items.ICE) ? 12000 : stack.is(Items.PACKED_ICE) ? 48000 : stack.is(Items.BLUE_ICE) ? 144000 : 0;
    }

    private static boolean instrument(ItemStack stack) {
        return stack.is(Things.SURGICAL_KIT) || stack.is(Things.BONE_SAW) || stack.is(Things.FORCEPS) || stack.is(Things.TWEEZERS) || stack.is(Items.SHEARS) || stack.is(ItemTags.SWORDS);
    }

    static final class Box extends BaseEntityBlock {
        private final boolean boils;

        private Box(boolean boils) {
            super(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion());
            this.boils = boils;
            registerDefaultState(stateDefinition.any().setValue(WATER, false).setValue(FILLED, false).setValue(LIT, false));
        }

        @Override
        protected MapCodec<Box> codec() {
            return simpleCodec(p -> this);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(WATER, FILLED, LIT);
        }

        @Override
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.MODEL;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Store(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide ? null : createTickerHelper(type, STORE, (l, p, s, store) -> store.tick());
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.getBlockEntity(pos) instanceof Store store && !level.isClientSide) store.use(player, hand);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
            if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Store store) {
                store.settle();
                Containers.dropContents(level, pos, store.items);
            }
            super.onRemove(state, level, pos, next, moved);
        }
    }

    static final class Store extends BlockEntity {
        final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        private int boiled;
        /** Until when there is ice, and up to when the limbs have been told about it. */
        private long coldUntil, settled;

        Store(BlockPos pos, BlockState state) {
            super(STORE, pos, state);
        }

        private boolean boils() {
            return ((Box) getBlockState().getBlock()).boils;
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            ContainerHelper.saveAllItems(tag, items, registries);
            tag.putInt("Boiled", boiled);
            tag.putLong("ColdUntil", coldUntil);
            tag.putLong("Settled", settled);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            items.clear();
            ContainerHelper.loadAllItems(tag, items, registries);
            boiled = tag.getInt("Boiled");
            coldUntil = tag.getLong("ColdUntil");
            settled = tag.getLong("Settled");
        }

        /** The cold since the last look keeps the limbs nearly as young as they were. */
        void settle() {
            long now = level.getGameTime(), cold = Math.min(now, coldUntil) - settled;
            // Too short a stretch would round away to nothing.
            if (cold < 20 && now < coldUntil) return;
            settled = now;
            if (cold > 0) for (var stack : items) if (stack.is(Things.SEVERED)) Pieces.older(stack, -cold * 19 / 20);
            setChanged();
        }

        private void say(Player player, String what) {
            player.displayClientMessage(Component.translatable("realhumancraft." + (boils() ? "autoclave." : "cooler.") + what), true);
        }

        private void sound(SoundEvent sound) {
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.7f, 1);
        }

        private boolean heated() {
            var below = level.getBlockState(worldPosition.below());
            return below.getBlock() instanceof AbstractFurnaceBlock && below.getValue(AbstractFurnaceBlock.LIT) || below.getBlock() instanceof CampfireBlock && below.getValue(CampfireBlock.LIT)
                    || below.getBlock() instanceof BaseFireBlock || below.is(Blocks.MAGMA_BLOCK) || below.getFluidState().is(FluidTags.LAVA);
        }

        private void show(boolean water, boolean lit) {
            var state = getBlockState();
            var next = state.setValue(WATER, water).setValue(LIT, lit).setValue(FILLED, items.stream().anyMatch(s -> !s.isEmpty()));
            if (next != state) level.setBlockAndUpdate(worldPosition, next);
        }

        void use(Player player, InteractionHand hand) {
            var held = player.getItemInHand(hand);
            var state = getBlockState();
            settle();
            if (boils() && held.is(Items.WATER_BUCKET)) {
                if (state.getValue(WATER)) return;
                if (!player.getAbilities().instabuild) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                sound(SoundEvents.BUCKET_EMPTY);
                show(true, false);
                say(player, heated() ? "water" : "needHeat");
            } else if (!boils() && cold(held) > 0) {
                coldUntil = Math.max(coldUntil, level.getGameTime()) + cold(held);
                held.consume(1, player);
                sound(SoundEvents.SNOW_PLACE);
                show(false, true);
                say(player, "iced");
            } else if (held.isEmpty()) {
                for (int i = SLOTS - 1; i >= 0; i--) {
                    if (items.get(i).isEmpty()) continue;
                    var stack = items.get(i);
                    items.set(i, ItemStack.EMPTY);
                    player.setItemInHand(hand, stack);
                    sound(SoundEvents.ITEM_FRAME_REMOVE_ITEM);
                    boiled = 0;
                    show(state.getValue(WATER), state.getValue(LIT) && !boils());
                    say(player, !boils() ? "out" : Grafts.sterile(stack, level) ? "outSterile" : "outUnsterile");
                    return;
                }
                say(player, "empty");
            } else if (!put(held)) say(player, "noRoom");
            else {
                sound(SoundEvents.ITEM_FRAME_ADD_ITEM);
                show(state.getValue(WATER), state.getValue(LIT));
                say(player, !boils() ? level.getGameTime() < coldUntil ? "in" : "needIce" : !state.getValue(WATER) ? "needWater" : !heated() ? "needHeat" : "running");
            }
        }

        /** Takes one limb or tool, or a whole stack of blood bags; the stack shrinks by what went in. */
        boolean put(ItemStack stack) {
            boolean limb = stack.is(Things.SEVERED), bags = !boils() && stack.is(Things.BLOOD_BAG);
            if (!limb && !bags && !(boils() && instrument(stack))) return false;
            var in = items.stream().filter(s -> !s.isEmpty()).toList();
            long limbs = in.stream().filter(s -> s.is(Things.SEVERED)).count();
            if (boils() ? limbs > 0 || limb && !in.isEmpty() || in.size() >= TOOLS : limb && limbs >= LIMBS) return false;
            for (int i = 0; i < SLOTS; i++) {
                if (!items.get(i).isEmpty()) continue;
                items.set(i, stack.split(bags ? stack.getCount() : 1));
                setChanged();
                return true;
            }
            return false;
        }

        void tick() {
            var state = getBlockState();
            if (!boils()) {
                if (level.getGameTime() % Grafts.EVERY != 0) return;
                settle();
                show(false, level.getGameTime() < coldUntil);
                return;
            }
            boolean runs = state.getValue(WATER) && heated() && items.stream().anyMatch(s -> !s.isEmpty() && !Grafts.sterile(s, level));
            if (!runs) {
                boiled = 0;
                if (state.getValue(LIT)) show(state.getValue(WATER), false);
                return;
            }
            setChanged();
            if (++boiled % 10 == 0) ((ServerLevel) level).sendParticles(ParticleTypes.CLOUD, worldPosition.getX() + 0.5, worldPosition.getY() + 0.9, worldPosition.getZ() + 0.5, 2, 0.1, 0.05, 0.1, 0.01);
            if (boiled < BOILS) {
                show(true, true);
                return;
            }
            boiled = 0;
            for (var stack : items) if (!stack.isEmpty()) Grafts.sterilise(stack, level);
            sound(SoundEvents.FIRE_EXTINGUISH);
            show(false, false);
        }
    }

    private Clinic() {}
}
