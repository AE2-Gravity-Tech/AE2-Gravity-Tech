package com.lumina.bridge.modern;

import com.lumina.bridge.Positions;
import com.lumina.bridge.content.BlockSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** A block with a machine in it. */
final class MachineBlock extends SpecBlock implements EntityBlock {
    BlockEntityType<MachineEntity> type;

    MachineBlock(BlockSpec spec, BlockBehaviour.Properties properties) {
        super(spec, properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return part(state) > 0 ? null : new MachineEntity(this, pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> of) {
        return level.isClientSide() || of != type ? null : (BlockEntityTicker<T>) (BlockEntityTicker<MachineEntity>) (l, pos, s, entity) -> entity.tick();
    }

    //? if >=1.21 {
    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return used(level, pos, player, hit);
    }
    //?} else {
    /*@Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND ? used(level, pos, player, hit) : InteractionResult.PASS;
    }
    *///?}

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.@Nullable LivingEntity by, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        com.lumina.bridge.data.Data kept = ToolItem.read(stack);
        if (kept.size() > 0 && !level.isClientSide() && level.getBlockEntity(pos) instanceof MachineEntity entity)
            entity.machine().placed(kept);
    }

    private static InteractionResult used(Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide())
            return InteractionResult.SUCCESS;       // the machine is only on the server
        return level.getBlockEntity(pos) instanceof MachineEntity entity && player instanceof ServerPlayer who
                && entity.machine().used(new ModernPlayer(who), Positions.of(hit.getDirection())) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    //? if <26.1 {
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof MachineEntity entity)
            entity.broken();
        super.onRemove(state, level, pos, now, moved);
    }
    //?}
}
