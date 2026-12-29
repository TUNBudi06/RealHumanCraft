package io.github.realhumancraft;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Two blocks long like a bed; FACING points from the foot to the head. Someone awake lies down on it, a limp body is laid
 * on it, and an operation on either goes better.
 */
final class OperatingTable extends HorizontalDirectionalBlock {
    static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
    /** {@link Vitals#REST} from here up means lying on a table, and which way: this plus the facing's 2D number. */
    static final int ON = 2;
    private static final double TOP = 13 / 16.0;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 13, 16);
    private static final MapCodec<OperatingTable> CODEC = simpleCodec(OperatingTable::new);
    static final OperatingTable BLOCK = new OperatingTable(BlockBehaviour.Properties.of().strength(3).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK));

    private OperatingTable(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, BedPart.FOOT));
    }

    @Override
    protected MapCodec<OperatingTable> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    private static Direction toOther(BlockState state) {
        return state.getValue(PART) == BedPart.FOOT ? state.getValue(FACING) : state.getValue(FACING).getOpposite();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var facing = context.getHorizontalDirection();
        var head = context.getClickedPos().relative(facing);
        return context.getLevel().getBlockState(head).canBeReplaced(context) && context.getLevel().getWorldBorder().isWithinBounds(head)
                ? defaultBlockState().setValue(FACING, facing) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        level.setBlockAndUpdate(pos.relative(state.getValue(FACING)), state.setValue(PART, BedPart.HEAD));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction != toOther(state)) return state;
        return neighbor.is(this) && neighbor.getValue(PART) != state.getValue(PART) ? state : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // In creative the foot, which drops the table, must go without doing so.
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == BedPart.HEAD) {
            var foot = pos.relative(toOther(state));
            if (level.getBlockState(foot).is(this)) level.setBlock(foot, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 35);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) lie(p, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // --- Where on it -------------------------------------------------------

    /** The middle of the top of the table that has a block here. */
    private static Vec3 middle(BlockState state, BlockPos pos) {
        return Vec3.atBottomCenterOf(pos).add(Vec3.atLowerCornerOf(toOther(state).getNormal()).scale(0.5)).add(0, TOP, 0);
    }

    /** The way someone on it looks: the feet point there, the head lies behind. */
    static float yaw(float rest) {
        return Direction.from2DDataValue(Math.round(rest) - ON).getOpposite().toYRot();
    }

    /** The table this body lies on, or null. */
    private static BlockPos at(LivingEntity body) {
        if (body.isAlive() && !Vitals.down(body)) return null;
        var pos = BlockPos.containing(body.getX(), body.getY() - 0.05, body.getZ());
        if (body.level().getBlockState(pos).is(BLOCK)) return pos;
        // Lying high on it, the entity can be a little above the block.
        return body.level().getBlockState(pos.below()).is(BLOCK) && body.getY() - pos.getY() < 0.3 ? pos.below() : null;
    }

    static boolean under(LivingEntity body) {
        return at(body) != null;
    }

    /** The table where a player looks, or null. */
    static BlockPos looked(Player player) {
        return player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && player.level().getBlockState(hit.getBlockPos()).is(BLOCK) ? hit.getBlockPos() : null;
    }

    private static boolean taken(Level level, Vec3 middle, LivingEntity but) {
        return !level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(middle, 1.2, 0.8, 1.2), e -> e != but && under(e)).isEmpty();
    }

    private static void rest(ServerPlayer player, float value) {
        Map<String, Float> state = Injuries.copy(Injuries.of(player));
        if (value > 0) state.put(Vitals.REST, value);
        else state.remove(Vitals.REST);
        player.setData(Injuries.STATE, state);
    }

    /** Someone awake gets on and lies there until they get up. */
    static boolean lie(ServerPlayer player, BlockPos pos) {
        var state = player.level().getBlockState(pos);
        if (!state.is(BLOCK) || !player.isAlive() || player.isSpectator() || Vitals.down(player) || player.isPassenger() || player.isSleeping() || Carry.by(player) != null) return false;
        var middle = middle(state, pos);
        if (taken(player.level(), middle, player)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("realhumancraft.tableTaken"), true);
            return false;
        }
        float rest = ON + state.getValue(FACING).get2DDataValue();
        rest(player, rest);
        place(player, middle, yaw(rest));
        Journal.note(player, "note.table");
        return true;
    }

    private static void place(LivingEntity body, Vec3 at, float yaw) {
        body.moveTo(at.x, at.y, at.z, yaw, 0);
        if (body instanceof ServerPlayer p) p.connection.teleport(at.x, at.y, at.z, yaw, 0);
        body.yBodyRot = body.yBodyRotO = body.yHeadRot = body.yHeadRotO = yaw;
    }

    /** What someone carries is put down on the table: centred, lengthwise, and on its back. */
    static boolean lay(ServerPlayer carrier, BlockPos pos) {
        var held = Carry.by(carrier);
        var state = carrier.level().getBlockState(pos);
        if (held == null || !state.is(BLOCK)) return false;
        var body = held.body();
        var middle = middle(state, pos);
        if (taken(carrier.level(), middle, body)) {
            carrier.displayClientMessage(net.minecraft.network.chat.Component.translatable("realhumancraft.tableTaken"), true);
            return true;
        }
        Carry.set(carrier, body, Carry.Mode.NONE);
        float rest = ON + state.getValue(FACING).get2DDataValue(), yaw = yaw(rest);
        if (body instanceof ServerPlayer p && p.isAlive()) rest(p, rest);
        place(body, middle, yaw);
        if (Fallen.of(body) instanceof Fallen f) f.lieAt(body.position());
        Journal.note(body, "note.table");
        return true;
    }

    /** Lifted off it: nothing holds the old place any more. */
    static void lifted(LivingEntity body) {
        if (body instanceof ServerPlayer p && Vitals.get(p, Vitals.REST) >= ON) rest(p, 0);
    }

    /** Waking up, the body is moved to the middle, where the lying pose is drawn around. */
    static void settle(ServerPlayer player) {
        var pos = at(player);
        if (pos != null) place(player, middle(player.level().getBlockState(pos), pos), yaw(Vitals.get(player, Vitals.REST)));
    }

    /** Hands a limp body on a table towards its middle, head to the head end, so that it stays there and lies straight. */
    static void hold(Orders orders, LivingEntity body, Vec3 origin, ToIntFunction<String> bodyOf) {
        if (Carry.of(body) != null || body.isAlive() && !Vitals.limp(body)) return;
        var pos = at(body);
        if (pos == null) return;
        var state = body.level().getBlockState(pos);
        Vec3 middle = middle(state, pos).add(0, 0.16, 0).subtract(origin), toHead = Vec3.atLowerCornerOf(state.getValue(FACING).getNormal());
        Vec3 aside = new Vec3(-toHead.z, 0, toHead.x);
        double tall = body.getType().getDimensions().height() * body.getScale();
        for (var grip : List.of(new Grip("head", 0.36, 0), new Grip("chest", 0.16, 0), new Grip("left_shin", -0.34, 0.07), new Grip("right_shin", -0.34, -0.07))) {
            int part = bodyOf.applyAsInt(grip.region);
            if (part >= 0) orders.grip(part, middle.add(toHead.scale(grip.along * tall)).add(aside.scale(grip.aside * tall)), 0.3f);
        }
    }

    private record Grip(String region, double along, double aside) {}
}
