package com.maixr.ae2_gvt.hole;

import com.lumina.ae2_gvt.hole.GravityHole;
import com.lumina.ae2_gvt.hole.GravityHoleBlockEntity;
import com.lumina.ae2_gvt.payload.HoleBurstPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Decorations only: the Astral Rift (blue) and L-Gate (green) black holes. They share
 * {@link GravityHoleBlockEntity} and therefore the whole {@code client.HoleRenderer} pipeline
 * (lensing, tinted starfield, disc and ripples), but have no nutrients, crystal growth, item
 * swallowing or graviton release.
 */
public final class StellarHoleBlock extends Block implements EntityBlock {
    private static final double LO = 0.5 - GravityHole.RADIUS, HI = 0.5 + GravityHole.RADIUS;
    private static final VoxelShape HOLE = Shapes.box(LO, LO, LO, HI, HI, HI);

    private final HoleVariant variant;

    public StellarHoleBlock(HoleVariant variant, Properties properties) {
        super(properties);
        this.variant = variant;
    }

    public HoleVariant variant() {
        return variant;
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer,
                            net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide())
            StellarHoleStructures.placeParts(level, pos, variant);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        // L-Gate core removal only takes the core itself: the huge framework and its 26 placeholders stay for repair.
        if (!newState.is(this) && variant != HoleVariant.L_GATE)
            StellarHoleStructures.onCoreRemoved(level, pos, variant);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (variant == HoleVariant.L_GATE)
            return new com.maixr.ae2_gvt.lgate.LGateBlockEntity(pos, state);
        return new GravityHoleBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                                                      net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide || variant != HoleVariant.L_GATE || type != StellarHoles.L_GATE_BLOCK_ENTITY.get())
            return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof com.maixr.ae2_gvt.lgate.LGateBlockEntity gate)
                gate.tickGate();
        };
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                                  Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (variant == HoleVariant.L_GATE && !level.isClientSide() && level.getBlockEntity(pos) instanceof com.maixr.ae2_gvt.lgate.LGateBlockEntity gate) {
            gate.inspectTo(player);
            return net.minecraft.world.InteractionResult.CONSUME;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return HOLE;
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && (player == null || !player.isCreative()))
            popResource(level, pos, new ItemStack(asItem()));
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Blown up: a theme-coloured ripple, and none of the black hole's graviton / nutrient logic. */
    @Override
    public void wasExploded(Level level, BlockPos pos, Explosion explosion) {
        if (level instanceof ServerLevel server)
            PacketDistributor.sendToPlayersNear(server, null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    160, new HoleBurstPayload(pos, 48, variant.tintRgb()));
    }
}
