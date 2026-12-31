package com.lumina.bridge.modern;

import com.lumina.bridge.content.BlockSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
//? if >=26.1
/*import net.minecraft.util.RandomSource;*/
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
//? if >=26.1 {
/*import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
*///?} else {
import net.minecraft.world.level.LevelAccessor;
//?}
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.List;

/** A block made of its {@link BlockSpec}. */
class SpecBlock extends Block implements Ours {
    static final Property<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Six ways, for those that look up and down too. */
    static final Property<Direction> LOOKS = BlockStateProperties.FACING;
    /** For the pictures only: in the world it is always false. */
    static final BooleanProperty FORMED = BooleanProperty.create("formed");
    static final BooleanProperty WORKING = BooleanProperty.create("working");
    private static final Property<Direction.Axis> AXIS = BlockStateProperties.AXIS;

    enum Part implements StringRepresentable {
        SINGLE, LOW, MIDDLE, HIGH;

        static Part of(boolean above, boolean below) {
            return above && below ? MIDDLE : above ? LOW : below ? HIGH : SINGLE;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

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
        if (looksAnywhere())
            state = state.setValue(LOOKS, Direction.UP);
        if (hasAxis())
            state = state.setValue(AXIS, Direction.Axis.Y);
        if (spec.band())
            state = state.setValue(PART, Part.SINGLE);
        if (spec.formed())
            state = state.setValue(FORMED, false);
        if (spec.nature().works())
            state = state.setValue(WORKING, false);
        registerDefaultState(state);
    }

    @Override
    public BlockSpec spec() {
        return spec;
    }

    // ── one that is drawn by nothing but its effect ──

    private boolean isCore() {
        return spec.nature().shape() == BlockSpec.Shape.CORE;
    }

    private boolean isGhost() {
        return spec.nature().shape() == BlockSpec.Shape.GHOST;
    }

    @Override
    public net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return isCore() || isGhost() ? net.minecraft.world.level.block.RenderShape.INVISIBLE : super.getRenderShape(state);
    }

    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        double from = spec.nature().margin(), to = 16 - from;
        return isGhost() ? net.minecraft.world.phys.shapes.Shapes.empty() : isCore() ? box(from, from, from, to, to, to) : super.getShape(state, level, pos, context);
    }

    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return isCore() ? net.minecraft.world.phys.shapes.Shapes.block() : super.getBlockSupportShape(state, level, pos);
    }

    @Override
    //? if >=26.1 {
    /*public void wasExploded(net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
    *///?} else {
    public void wasExploded(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
    //?}
        if (spec.nature().blown() != null && level instanceof net.minecraft.server.level.ServerLevel server)
            spec.nature().blown().blown(Worlds.of(server), com.lumina.bridge.Positions.of(pos));
    }

    // ── one that is seen through, as glass is ──

    @Override
    public boolean skipRendering(BlockState state, BlockState beside, Direction side) {
        return spec.nature().clear() && beside.is(this) || super.skipRendering(state, beside, side);
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return spec.nature().clear() ? 1 : super.getShadeBrightness(state, level, pos);
    }

    //? if >=26.1 {
    /*@Override
    public boolean propagatesSkylightDown(BlockState state) {
        return spec.nature().clear() || super.propagatesSkylightDown(state);
    }
    *///?} else {
    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return spec.nature().clear() || super.propagatesSkylightDown(state, level, pos);
    }
    //?}

    @Override
    public void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        Ours.grow(spec, level, pos, random);
    }

    private boolean turns() {
        return spec.turn() == BlockSpec.Turn.FRONT;
    }

    private boolean looksAnywhere() {
        return spec.turn() == BlockSpec.Turn.FACING;
    }

    private boolean hasAxis() {
        return spec.turn() == BlockSpec.Turn.AXIS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        if (making.turn() == BlockSpec.Turn.FRONT)
            builder.add(FACING);
        if (making.turn() == BlockSpec.Turn.FACING)
            builder.add(LOOKS);
        if (making.turn() == BlockSpec.Turn.AXIS)
            builder.add(AXIS);
        if (making.band())
            builder.add(PART);
        if (making.formed())
            builder.add(FORMED);
        if (making.nature().works())
            builder.add(WORKING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (hasAxis())
            return banded(defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis()), context.getLevel(), context.getClickedPos());
        if (looksAnywhere())
            return defaultBlockState().setValue(LOOKS, context.getNearestLookingDirection().getOpposite());
        return turns() ? defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()) : defaultBlockState();
    }

    @Override
    public BlockState rotate(BlockState state, Rotation by) {
        if (looksAnywhere())
            return state.setValue(LOOKS, by.rotate(state.getValue(LOOKS)));
        return turns() ? state.setValue(FACING, by.rotate(state.getValue(FACING))) : hasAxis() ? RotatedPillarBlock.rotatePillar(state, by) : state;
    }

    //? if >=26.1 {
    /*@Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos next, BlockState beside,
                                     RandomSource random) {
        return banded(state, level, pos);
    }
    *///?} else {
    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos next) {
        return banded(state, level, pos);
    }
    //?}

    /** Which part of its band it is, by the two beside it along its axis. The pictures' "up" is up, north or east. */
    private BlockState banded(BlockState state, BlockGetter level, BlockPos pos) {
        if (!spec.band())
            return state;
        Direction up = switch (state.getValue(AXIS)) {
            case Y -> Direction.UP;
            case Z -> Direction.NORTH;
            case X -> Direction.EAST;
        };
        return state.setValue(PART, Part.of(isSame(state, level.getBlockState(pos.relative(up))), isSame(state, level.getBlockState(pos.relative(up.getOpposite())))));
    }

    private static boolean isSame(BlockState state, BlockState other) {
        return other.is(state.getBlock()) && other.getValue(AXIS) == state.getValue(AXIS);
    }

    @Override
    public BlockState mirror(BlockState state, Mirror by) {
        if (looksAnywhere())
            return state.setValue(LOOKS, by.mirror(state.getValue(LOOKS)));
        return turns() ? state.setValue(FACING, by.mirror(state.getValue(FACING))) : state;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder with) {
        return Ours.drops(spec, this, 1, with);
    }
}
