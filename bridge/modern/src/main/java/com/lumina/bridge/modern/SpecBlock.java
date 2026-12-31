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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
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

    private static final java.util.Map<Integer, IntegerProperty> LEVELS = new java.util.HashMap<>();

    /** Which part of a tower a block is, from 0 up. */
    private static IntegerProperty level(BlockSpec spec) {
        return LEVELS.computeIfAbsent(spec.nature().tower().size(), high -> IntegerProperty.create("part", 0, high - 1));
    }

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
        if (isTower())
            state = state.setValue(level(spec), 0);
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
        if (isTower()) {
            double in = spec.nature().tower().get(part(state));
            return box(in, 0, in, 16 - in, 16, 16 - in);
        }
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

    // ── several blocks high ──

    private boolean isTower() {
        return !spec.nature().tower().isEmpty();
    }

    /** From 0 up; 0 for one that is no tower. */
    final int part(BlockState state) {
        return isTower() ? state.getValue(level(spec)) : 0;
    }

    private boolean isPart(BlockState state, int part) {
        return state.is(this) && part(state) == part;
    }

    /** The others onto the lowest. */
    final void raise(net.minecraft.world.level.Level level, BlockPos pos) {
        for (int i = 1; i < spec.nature().tower().size(); i++)
            level.setBlock(pos.above(i), defaultBlockState().setValue(level(spec), i), UPDATE_ALL);
    }

    private boolean hasRoom(BlockPlaceContext context) {
        for (int i = 1; i < spec.nature().tower().size(); i++) {
            BlockPos above = context.getClickedPos().above(i);
            if (context.getLevel().isOutsideBuildHeight(above) || !context.getLevel().getBlockState(above).canBeReplaced(context))
                return false;
        }
        return true;
    }

    /** Without the part above or below it, it is no more. */
    private boolean stands(BlockState state, Direction side, BlockState beside) {
        int part = part(state);
        return !isTower() || !(side == Direction.UP && part < spec.nature().tower().size() - 1 && !isPart(beside, part + 1) || side == Direction.DOWN && part > 0 && !isPart(beside, part - 1));
    }

    @Override
    public void setPlacedBy(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.@org.jetbrains.annotations.Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        raise(level, pos);
    }

    /** In creative mode nothing is given, whichever part is broken. */
    private void goneFor(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        BlockPos lowest = pos.below(part(state));
        if (!level.isClientSide() && player.isCreative() && part(state) > 0 && isPart(level.getBlockState(lowest), 0))
            level.setBlock(lowest, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
    }

    //? if >=1.21 {
    @Override
    public BlockState playerWillDestroy(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        goneFor(level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }
    //?} else {
    /*@Override
    public void playerWillDestroy(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        goneFor(level, pos, state, player);
        super.playerWillDestroy(level, pos, state, player);
    }
    *///?}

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
        if (!making.nature().tower().isEmpty())
            builder.add(level(making));
    }

    @Override
    public @org.jetbrains.annotations.Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!hasRoom(context))
            return null;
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
        return stands(state, side, beside) ? banded(state, level, pos) : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
    }
    *///?} else {
    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos next) {
        return stands(state, side, beside) ? banded(state, level, pos) : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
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
        return part(state) > 0 ? List.of() : Ours.drops(spec, this, 1, with);
    }
}
