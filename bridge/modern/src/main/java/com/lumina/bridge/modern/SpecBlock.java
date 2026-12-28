package com.lumina.bridge.modern;

import com.lumina.bridge.content.BlockSpec;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.List;

/** A block made of its {@link BlockSpec}. */
class SpecBlock extends Block {
    static final Property<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** For the pictures only: in the world it is always false. */
    static final BooleanProperty FORMED = BooleanProperty.create("formed");

    // the game asks for the properties while the block is made, before its own fields are set
    private static BlockSpec making;

    final BlockSpec spec;

    static SpecBlock of(BlockSpec spec, BlockBehaviour.Properties properties) {
        making = spec;
        return spec.machine() == null ? new SpecBlock(spec, properties) : new MachineBlock(spec, properties);
    }

    SpecBlock(BlockSpec spec, BlockBehaviour.Properties properties) {
        super(properties);
        this.spec = spec;
        BlockState state = defaultBlockState();
        if (turns())
            state = state.setValue(FACING, Direction.NORTH);
        if (spec.formed())
            state = state.setValue(FORMED, false);
        registerDefaultState(state);
    }

    private boolean turns() {
        return spec.turn() == BlockSpec.Turn.FRONT;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        if (making.turn() == BlockSpec.Turn.FRONT)
            builder.add(FACING);
        if (making.formed())
            builder.add(FORMED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return turns() ? defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()) : defaultBlockState();
    }

    @Override
    public BlockState rotate(BlockState state, Rotation by) {
        return turns() ? state.setValue(FACING, by.rotate(state.getValue(FACING))) : state;
    }

    @Override
    public BlockState mirror(BlockState state, Mirror by) {
        return turns() ? state.setValue(FACING, by.mirror(state.getValue(FACING))) : state;
    }

    /** Itself; so there is no loot table to keep for each version. */
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder with) {
        return List.of(new ItemStack(this));
    }
}
