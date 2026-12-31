package com.lumina.bridge.modern;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.pathing.ChannelMode;
import appeng.api.networking.pathing.ControllerState;
import appeng.block.networking.ControllerBlock;
import appeng.blockentity.networking.ControllerBlockEntity;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.ControllerSpec;
import com.lumina.bridge.network.Channels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** AE2's controller with a look of ours: its machine is AE2's own, so that AE2 takes it for one. */
final class OwnController extends ControllerBlock {
    private static final int SIDES = 6, A_SIDE = 32;
    final ControllerSpec spec;
    BlockEntityType<ControllerBlockEntity> type;

    OwnController(ControllerSpec spec, BlockBehaviour.Properties properties) {
        //? if >=26.1 {
        /*super(properties);
        *///?} else {
        super();
        //?}
        this.spec = spec;
    }

    @SuppressWarnings("unchecked")
    void made(BlockEntityType<ControllerBlockEntity> type) {
        this.type = type;
        setBlockEntity(ControllerBlockEntity.class, type, null, null);
    }

    private BlockState looks(BlockState state, BlockGetter level, BlockPos pos) {
        return state.setValue(CONTROLLER_TYPE, ControllerRenderType.valueOf(ControllerSpec.look(pos.getX(), pos.getY(), pos.getZ(), (x, y, z) -> level.getBlockState(new BlockPos(x, y, z)).getBlock() == this)));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : looks(state, context.getLevel(), context.getClickedPos());
    }

    //? if >=26.1 {
    /*@Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos beside, BlockState there,
                                     net.minecraft.util.RandomSource random) {
        return looks(super.updateShape(state, level, ticks, pos, side, beside, there, random), level, pos);
    }
    *///?} else {
    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState there, LevelAccessor level, BlockPos pos, BlockPos beside) {
        return looks(super.updateShape(state, side, there, level, pos, beside), level, pos);
    }
    //?}

    private InteractionResult used(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer who)
            spec.used().by(new ModernPlayer(who), Worlds.of((ServerLevel) level), Positions.of(pos));
        return InteractionResult.SUCCESS;
    }

    //? if >=1.21 {
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return used(level, pos, player);
    }
    //?} else {
    /*@Override
    public InteractionResult onActivated(Level level, BlockPos pos, Player player, InteractionHand hand, @Nullable ItemStack held, BlockHitResult hit) {
        return player.isShiftKeyDown() ? InteractionResult.PASS : used(level, pos, player);
    }
    *///?}

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder with) {
        return List.of(new ItemStack(this));
    }

    // ── networks of controllers ──

    /** Of a controller, AE2's or ours; null while it has none. */
    static @Nullable IGridNode node(ServerLevel level, Pos pos) {
        BlockPos at = Positions.toMc(pos);
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof ControllerBlockEntity controller ? controller.getMainNode().getNode() : null;
    }

    static @Nullable Channels channels(ServerLevel level, Pos pos) {
        IGridNode node = node(level, pos);
        for (Direction side : Direction.values())
            if (node == null && level.isLoaded(Positions.toMc(pos)))
                node = GridHelper.getExposedNode(level, Positions.toMc(pos), side);
        IGrid grid = node == null ? null : node.getGrid();
        if (grid == null)
            return null;
        var paths = grid.getPathingService();
        ChannelMode mode = paths.getChannelMode();
        boolean whole = paths.getControllerState() == ControllerState.CONTROLLER_ONLINE;
        long all = mode == ChannelMode.INFINITE ? -1 : !whole ? mode.getAdHocNetworkChannels() : (long) grid.getMachines(ControllerBlockEntity.class).size() * SIDES * A_SIDE * mode.getCableCapacityFactor();
        return new Channels(node.isActive() || whole && node.isPowered(), paths.getUsedChannels(), all);
    }
}
