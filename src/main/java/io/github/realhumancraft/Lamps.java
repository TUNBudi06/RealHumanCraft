package io.github.realhumancraft;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Torches, lanterns and campfires that are put out and lit again by hand (2486), with no fuel to run out: sneak and
 * use with an empty hand. A put-out light is a block of its own that gives no light and drops the lit one.
 */
final class Lamps {
    private static BlockBehaviour.Properties dark(Block like) {
        return BlockBehaviour.Properties.ofFullCopy(like).lightLevel(s -> 0);
    }

    /** A torch that gives no light and no smoke. */
    private static final class Torch extends TorchBlock {
        private final Block lit;

        Torch(Block lit) {
            super(ParticleTypes.SMOKE, dark(lit));
            this.lit = lit;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}

        @Override
        public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
            return new ItemStack(lit);
        }
    }

    private static final class WallTorch extends WallTorchBlock {
        private final Block lit;

        WallTorch(Block lit, Block item) {
            super(ParticleTypes.SMOKE, dark(lit));
            this.lit = item;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}

        @Override
        public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
            return new ItemStack(lit);
        }
    }

    private static final class Lantern extends LanternBlock {
        private final Block lit;

        Lantern(Block lit) {
            super(dark(lit));
            this.lit = lit;
        }

        @Override
        public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
            return new ItemStack(lit);
        }
    }

    static final Block TORCH = new Torch(Blocks.TORCH), WALL_TORCH = new WallTorch(Blocks.WALL_TORCH, Blocks.TORCH), SOUL_TORCH = new Torch(Blocks.SOUL_TORCH),
            SOUL_WALL_TORCH = new WallTorch(Blocks.SOUL_WALL_TORCH, Blocks.SOUL_TORCH), LANTERN = new Lantern(Blocks.LANTERN), SOUL_LANTERN = new Lantern(Blocks.SOUL_LANTERN);

    /** Each light and its put-out self. */
    private static Map<Block, Block> out() {
        return Map.of(Blocks.TORCH, TORCH, Blocks.WALL_TORCH, WALL_TORCH, Blocks.SOUL_TORCH, SOUL_TORCH, Blocks.SOUL_WALL_TORCH, SOUL_WALL_TORCH, Blocks.LANTERN, LANTERN,
                Blocks.SOUL_LANTERN, SOUL_LANTERN);
    }

    static void register(RegisterEvent e) {
        e.register(Registries.BLOCK, Injuries.id("unlit_torch"), () -> TORCH);
        e.register(Registries.BLOCK, Injuries.id("unlit_wall_torch"), () -> WALL_TORCH);
        e.register(Registries.BLOCK, Injuries.id("unlit_soul_torch"), () -> SOUL_TORCH);
        e.register(Registries.BLOCK, Injuries.id("unlit_soul_wall_torch"), () -> SOUL_WALL_TORCH);
        e.register(Registries.BLOCK, Injuries.id("unlit_lantern"), () -> LANTERN);
        e.register(Registries.BLOCK, Injuries.id("unlit_soul_lantern"), () -> SOUL_LANTERN);
    }

    /** Whether the block is a light that can be put out, or one that is out and can be lit. */
    static boolean toggles(BlockState state) {
        return state.getBlock() instanceof CampfireBlock || out().containsKey(state.getBlock()) || out().containsValue(state.getBlock());
    }

    static boolean lit(BlockState state) {
        return state.getBlock() instanceof CampfireBlock ? state.getValue(CampfireBlock.LIT) : out().containsKey(state.getBlock());
    }

    /** Puts out or lights the light there, by hand; for players and villagers alike. True if it did. */
    static boolean toggle(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        BlockState next = null;
        if (state.getBlock() instanceof CampfireBlock) {
            if (state.getValue(CampfireBlock.WATERLOGGED)) return false;
            next = state.setValue(CampfireBlock.LIT, !state.getValue(CampfireBlock.LIT));
        } else {
            for (var e : out().entrySet()) {
                if (state.is(e.getKey())) next = e.getValue().withPropertiesOf(state);
                else if (state.is(e.getValue())) next = e.getKey().withPropertiesOf(state);
            }
        }
        if (next == null) return false;
        boolean lights = lit(next);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        level.playSound(null, pos, lights ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, lights ? 0.8f : 0.4f, lights ? 1.1f : 1.8f);
        if (!lights && level instanceof ServerLevel server) server.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 6, 0.08, 0.08, 0.08, 0.01);
        return true;
    }

    /** Sneaking, with nothing in the hand: the player puts out or lights what they use. */
    static boolean used(Player player, BlockPos pos) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !toggles(player.level().getBlockState(pos))) return false;
        if (!player.level().isClientSide) toggle(player.level(), pos);
        return true;
    }

    private Lamps() {}
}
