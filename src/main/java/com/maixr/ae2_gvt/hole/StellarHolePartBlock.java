package com.maixr.ae2_gvt.hole;

import com.lumina.ae2_gvt.blocks.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Invisible occupied volume for the real 2x2x2 / 3x3x3 stellar-hole multi-blocks. */
public final class StellarHolePartBlock extends Block {
    // IntegerProperty requires a non-negative minimum; 0..2 encodes the offset -1..1 from part to core.
    public static final IntegerProperty CORE_X = IntegerProperty.create("core_x", 0, 2);
    public static final IntegerProperty CORE_Y = IntegerProperty.create("core_y", 0, 2);
    public static final IntegerProperty CORE_Z = IntegerProperty.create("core_z", 0, 2);
    public static final BooleanProperty L_GATE = BooleanProperty.create("l_gate");

    public StellarHolePartBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CORE_X, 1).setValue(CORE_Y, 1).setValue(CORE_Z, 1).setValue(L_GATE, false));
    }

    public static BlockState forCore(BlockPos part, BlockPos core, boolean lGate) {
        return BlocksHolder.PART.get().defaultBlockState()
                .setValue(CORE_X, core.getX() - part.getX() + 1)
                .setValue(CORE_Y, core.getY() - part.getY() + 1)
                .setValue(CORE_Z, core.getZ() - part.getZ() + 1)
                .setValue(L_GATE, lGate);
    }

    /** Kept as a tiny indirection so this class has no eager block-register initialization cycle. */
    private static final class BlocksHolder {
        private static final net.neoforged.neoforge.registries.DeferredBlock<StellarHolePartBlock> PART = StellarHoles.PART;
    }

    public static BlockPos corePos(BlockPos pos, BlockState state) {
        return pos.offset(state.getValue(CORE_X) - 1, state.getValue(CORE_Y) - 1, state.getValue(CORE_Z) - 1);
    }

    public static boolean isLGate(BlockState state) {
        return state.getValue(L_GATE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block(); // targetable / breakable across the whole occupied volume
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty(); // walking through the gate volume stays possible
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, net.minecraft.world.level.Level level,
                                                                  BlockPos pos, Player player,
                                                                  net.minecraft.world.phys.BlockHitResult hit) {
        if (state.getValue(L_GATE) && !level.isClientSide()) {
            BlockPos core = corePos(pos, state);
            if (level.getBlockEntity(core) instanceof com.maixr.ae2_gvt.lgate.LGateBlockEntity gate) {
                gate.inspectTo(player);
                return net.minecraft.world.InteractionResult.CONSUME;
            }
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    public BlockState playerWillDestroy(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && (player == null || !player.isCreative())) {
            boolean lGate = state.getValue(L_GATE);
            boolean coreStillThere = !lGate || level.getBlockState(corePos(pos, state)).is(StellarHoles.L_GATES.get());
            if (coreStillThere)
                popResource(level, pos, new ItemStack((lGate ? StellarHoles.L_GATES.get() : StellarHoles.ASTRAL_RIFT.get()).asItem()));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, net.minecraft.world.level.Level level, BlockPos pos,
                            BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!newState.is(this))
            StellarHoleStructures.onPartRemoved(level, pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CORE_X, CORE_Y, CORE_Z, L_GATE);
    }
}
