package com.lumina.bridge.legacy;

import com.lumina.bridge.Face;
import com.lumina.bridge.ModId;
import com.lumina.bridge.content.BlockSpec;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.World;
//? if >=1.8 {
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import com.google.common.base.Optional;

import com.lumina.bridge.Positions;
import com.lumina.bridge.look.Dress;

import net.minecraft.block.SoundType;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyHelper;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.property.ExtendedBlockState;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
//?} else {
/*import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
*///?}

/** A block made of its {@link BlockSpec}. The number the world keeps for one that turns is its {@link Face}'s. */
//? if >=1.8 {
public class SpecBlock extends Block implements Ours {
//?} else {
/*public class SpecBlock extends Block implements Ours, com.gtnewhorizon.gtnhlib.api.IBlockModelProvider {
*///?}
    //? if >=1.8 {
    static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
    /** For the pictures only: in the world it is always false. */
    static final PropertyBool FORMED = PropertyBool.create("formed");
    static final PropertyBool WORKING = PropertyBool.create("working");
    private static final PropertyEnum<EnumFacing.Axis> AXIS = PropertyEnum.create("axis", EnumFacing.Axis.class);
    /** By the number the world keeps. */
    private static final List<EnumFacing.Axis> AXES = Arrays.asList(EnumFacing.Axis.Y, EnumFacing.Axis.Z, EnumFacing.Axis.X);
    /** Never kept by the world: worked out from what is beside it. */
    private static final IProperty<String> PART = new PropertyHelper<String>("part", String.class) {
        @Override
        public Collection<String> getAllowedValues() {
            return Arrays.asList("single", "low", "middle", "high");
        }

        @Override
        public Optional<String> parseValue(String value) {
            return getAllowedValues().contains(value) ? Optional.of(value) : Optional.absent();
        }

        @Override
        public String getName(String value) {
            return value;
        }
    };

    /** What it is drawn as in a formed structure; only its picture's model asks. */
    static final IUnlistedProperty<Dress> DRESS = new IUnlistedProperty<Dress>() {
        @Override
        public String getName() {
            return "dress";
        }

        @Override
        public boolean isValid(Dress value) {
            return true;
        }

        @Override
        public Class<Dress> getType() {
            return Dress.class;
        }

        @Override
        public String valueToString(Dress value) {
            return value.toString();
        }
    };

    private static final java.util.Map<Integer, net.minecraft.block.properties.PropertyInteger> LEVELS = new java.util.HashMap<>();

    /** Which part of a tower a block is, from 0 up. */
    private static net.minecraft.block.properties.PropertyInteger level(BlockSpec spec) {
        return LEVELS.computeIfAbsent(spec.nature().tower().size(), high -> net.minecraft.block.properties.PropertyInteger.create("part", 0, high - 1));
    }

    /** Where a crystal points. */
    static final PropertyDirection POINTS = PropertyDirection.create("facing");
    //?}

    // the game asks for the properties and more while the block is made, before its own fields are set
    private static BlockSpec making;

    final BlockSpec spec;

    static SpecBlock of(BlockSpec spec) {
        making = spec;
        return spec.machine() == null ? new SpecBlock(spec) : new MachineBlock(spec);
    }

    SpecBlock(BlockSpec spec) {
        super(material(spec));
        this.spec = spec;
        Ours.set(this, spec);
        setLightOpacity(clear() ? 0 : 255);
        setTickRandomly(spec.nature().growth() != null);
        //? if >=1.8 {
        setSoundType(sound(spec));
        IBlockState state = blockState.getBaseState();
        if (turns())
            state = state.withProperty(FACING, EnumFacing.NORTH);
        if (hasAxis())
            state = state.withProperty(AXIS, EnumFacing.Axis.Y);
        if (points())
            state = state.withProperty(POINTS, EnumFacing.UP);
        if (spec.band())
            state = state.withProperty(PART, "single");
        if (spec.formed())
            state = state.withProperty(FORMED, false);
        if (spec.nature().works())
            state = state.withProperty(WORKING, false);
        if (isTower())
            state = state.withProperty(level(spec), 0);
        setDefaultState(state);
        //?} else {
        /*setStepSound(sound(spec));
        *///?}
    }

    /** None of the game's own unless it needs the tool: those of metal and stone give nothing to a bare hand, and with the newer versions these do. */
    static Material material(BlockSpec spec) {
        //? if >=1.8 {
        return spec.material() == BlockSpec.Material.GLASS ? Material.GLASS : spec.needsTool() || spec.material() == BlockSpec.Material.CRYSTAL ? Material.ROCK : new Material(MapColor.IRON);
        //?} else {
        /*return spec.material() == BlockSpec.Material.GLASS ? Material.glass : spec.needsTool() || spec.material() == BlockSpec.Material.CRYSTAL ? Material.rock : new Material(MapColor.ironColor);
        *///?}
    }

    //? if >=1.8 {
    static SoundType sound(BlockSpec spec) {
        return switch (spec.material()) {
            case METAL -> SoundType.METAL;
            case STONE -> SoundType.STONE;
            case GLASS, CRYSTAL -> SoundType.GLASS;
        };
    }
    //?} else {
    /*static SoundType sound(BlockSpec spec) {
        return switch (spec.material()) {
            case METAL -> soundTypeMetal;
            case STONE -> soundTypeStone;
            case GLASS, CRYSTAL -> soundTypeGlass;
        };
    }
    *///?}

    @Override
    public BlockSpec spec() {
        return spec;
    }

    final boolean clear() {
        return (spec == null ? making : spec).nature().clear();
    }

    private boolean isCore() {
        return spec.nature().shape() == BlockSpec.Shape.CORE;
    }

    private boolean isGhost() {
        return spec.nature().shape() == BlockSpec.Shape.GHOST;
    }

    final boolean isBud() {
        return spec.nature().shape() == BlockSpec.Shape.BUD;
    }

    /** Its picture has six ways: a crystal, or one that looks up and down too. */
    final boolean points() {
        return isBud() || spec.turn() == BlockSpec.Turn.FACING;
    }

    /** Whether tools with silk touch bring it whole; those that give themselves do with any. */
    private boolean isSilky() {
        return spec.nature().loot() == null || spec.nature().loot().silk();
    }

    /** How far a crystal reaches: x, y, z, then the far corner. */
    private double[] reach(Face points) {
        double h = spec.nature().height() / 16.0, m = spec.nature().margin() / 16.0;
        double[] out = new double[6];
        int[] d = {points.dx, points.dy, points.dz};
        for (int i = 0; i < 3; i++) {
            out[i] = d[i] == 0 ? m : d[i] > 0 ? 0 : 1 - h;
            out[i + 3] = d[i] == 0 ? 1 - m : d[i] > 0 ? h : 1;
        }
        return out;
    }

    /** Several blocks high: the number of each is its part, from 0 up. */
    final boolean isTower() {
        return !spec.nature().tower().isEmpty();
    }

    final int part(int number) {
        return isTower() ? Math.min(number, spec.nature().tower().size() - 1) : 0;
    }

    final boolean turns() {
        return spec.turn() == BlockSpec.Turn.FRONT;
    }

    final boolean hasAxis() {
        return spec.turn() == BlockSpec.Turn.AXIS;
    }

    /** The axis a number stands for: y, z, x; by the face at its upper end in the pictures. */
    static Face axis(int number) {
        return number == 1 ? Face.NORTH : number == 2 ? Face.EAST : Face.UP;
    }

    private static int axisNumber(int side) {
        return side < 2 ? 0 : side < 4 ? 1 : 2;
    }

    /** Which part of its band it is, by whether the ones beside it along the axis are of the same. */
    static String part(boolean above, boolean below) {
        return above && below ? "middle" : above ? "low" : below ? "high" : "single";
    }

    /** In the number of one that works, besides where its front is. */
    static final int WORKS = 8;

    static Face front(int number) {
        number &= WORKS - 1;
        return number >= Face.NORTH.ordinal() && number <= Face.EAST.ordinal() ? Face.values()[number] : Face.NORTH;
    }

    //? if >=1.8 {
    @Override
    protected BlockStateContainer createBlockState() {
        List<IProperty<?>> properties = new ArrayList<>();
        if (making.turn() == BlockSpec.Turn.FRONT)
            properties.add(FACING);
        if (making.turn() == BlockSpec.Turn.AXIS)
            properties.add(AXIS);
        if (making.nature().shape() == BlockSpec.Shape.BUD || making.turn() == BlockSpec.Turn.FACING)
            properties.add(POINTS);
        if (making.band())
            properties.add(PART);
        if (making.formed())
            properties.add(FORMED);
        if (making.nature().works())
            properties.add(WORKING);
        if (!making.nature().tower().isEmpty())
            properties.add(level(making));
        return new ExtendedBlockState(this, properties.toArray(new IProperty<?>[0]), new IUnlistedProperty<?>[]{DRESS});
    }

    @Override
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return dressed(state, world, pos, this);
    }

    static IBlockState dressed(IBlockState state, IBlockAccess world, BlockPos pos, Block block) {
        Dress dress = LegacyLooks.dress(world, pos.getX(), pos.getY(), pos.getZ(), block);
        return dress == null ? state : ((IExtendedBlockState) state).withProperty(DRESS, dress);
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return !clear();
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return !clear();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return !(clear() && world.getBlockState(pos.offset(side)).getBlock() == this) && super.shouldSideBeRendered(state, world, pos, side);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, java.util.Random random) {
        if (spec.nature().growth() != null && world instanceof net.minecraft.world.WorldServer server)
            spec.nature().growth().grow(Worlds.of(server), Positions.of(pos), random::nextInt);
    }

    @Override
    public void getDrops(net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        if (part(getMetaFromState(state)) > 0)
            return;
        if (spec.nature().loot() == BlockSpec.Loot.NONE)
            return;
        net.minecraft.item.ItemStack loot = Ours.loot(spec, fortune, world instanceof World in ? in.rand : RANDOM);
        drops.add(loot != null ? loot : new net.minecraft.item.ItemStack(this));
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, net.minecraft.entity.player.EntityPlayer player) {
        return isSilky();
    }

    // ── one that is drawn by nothing but its effect ──

    @Override
    public net.minecraft.util.EnumBlockRenderType getRenderType(IBlockState state) {
        return isCore() || isGhost() ? net.minecraft.util.EnumBlockRenderType.INVISIBLE : super.getRenderType(state);
    }

    @Override
    public boolean isSideSolid(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return isCore() || !isGhost() && super.isSideSolid(state, world, pos, side);
    }

    @Override
    public boolean canCollideCheck(IBlockState state, boolean liquids) {
        return !isGhost();
    }

    @Override
    public net.minecraft.util.math.AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return isGhost() ? NULL_AABB : super.getCollisionBoundingBox(state, world, pos);
    }

    @Override
    public boolean isPassable(IBlockAccess world, BlockPos pos) {
        return isGhost() || super.isPassable(world, pos);
    }

    @Override
    public void onExplosionDestroy(World world, BlockPos pos, net.minecraft.world.Explosion explosion) {
        if (spec.nature().blown() != null && world instanceof net.minecraft.world.WorldServer server)
            spec.nature().blown().blown(Worlds.of(server), Positions.of(pos));
    }

    /** An explosion takes most of what it breaks; not what only it can bring. */
    @Override
    public void dropBlockAsItemWithChance(World world, BlockPos pos, IBlockState state, float chance, int fortune) {
        super.dropBlockAsItemWithChance(world, pos, state, isCore() ? 1 : chance, fortune);
    }

    // ── a crystal on the side of another block ──

    @Override
    public net.minecraft.util.math.AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (isCore()) {
            double from = spec.nature().margin() / 16.0;
            return new net.minecraft.util.math.AxisAlignedBB(from, from, from, 1 - from, 1 - from, 1 - from);
        }
        if (isTower()) {
            double in = spec.nature().tower().get(part(getMetaFromState(state))) / 16.0;
            return new net.minecraft.util.math.AxisAlignedBB(in, 0, in, 1 - in, 1, 1 - in);
        }
        if (!isBud())
            return FULL_BLOCK_AABB;
        double[] r = reach(Positions.of(state.getValue(POINTS)));
        return new net.minecraft.util.math.AxisAlignedBB(r[0], r[1], r[2], r[3], r[4], r[5]);
    }

    private static boolean holds(World world, BlockPos pos, EnumFacing points) {
        return world.isSideSolid(pos.offset(points.getOpposite()), points);
    }

    @Override
    public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side) {
        return super.canPlaceBlockOnSide(world, pos, side) && (!isBud() || holds(world, pos, side));
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block from, BlockPos there) {
        if (isBud() && !holds(world, pos, state.getValue(POINTS)))
            world.destroyBlock(pos, true);
        int part = part(getMetaFromState(state));
        if (isTower() && (part > 0 && !isPart(world, pos.down(), part - 1) || part < spec.nature().tower().size() - 1 && !isPart(world, pos.up(), part + 1)))
            world.destroyBlock(pos, true);      // without the part above or below it, it is no more
    }

    // ── several blocks high ──

    private boolean isPart(World world, BlockPos pos, int part) {
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() == this && getMetaFromState(state) == part;
    }

    /** The others onto the lowest. */
    final void raise(World world, BlockPos pos) {
        int high = spec.nature().tower().size();
        for (int i = 1; i < high; i++)
            world.setBlockState(pos.up(i), getStateFromMeta(i), 2);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        for (int i = 1; i < spec.nature().tower().size(); i++)
            if (pos.getY() + i >= world.getHeight() || !world.getBlockState(pos.up(i)).getBlock().isReplaceable(world, pos.up(i)))
                return false;
        return super.canPlaceBlockAt(world, pos);
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, net.minecraft.item.ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        raise(world, pos);
    }

    /** In creative mode nothing is given, whichever part is broken. */
    @Override
    public void onBlockHarvested(World world, BlockPos pos, IBlockState state, net.minecraft.entity.player.EntityPlayer player) {
        int part = part(getMetaFromState(state));
        if (part > 0 && player.capabilities.isCreativeMode && isPart(world, pos.down(part), 0))
            world.setBlockToAir(pos.down(part));
        super.onBlockHarvested(world, pos, state, player);
    }

    @Override
    public net.minecraft.block.state.BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) {
        return isBud() ? net.minecraft.block.state.BlockFaceShape.UNDEFINED : super.getBlockFaceShape(world, state, pos, side);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return isTower() ? state.getValue(level(spec)) : points() ? state.getValue(POINTS).ordinal() : turns() ? state.getValue(FACING).ordinal() | (spec.nature().works() && state.getValue(WORKING) ? WORKS : 0) : hasAxis() ? AXES.indexOf(state.getValue(AXIS)) : spec.nature().works() && state.getValue(WORKING) ? WORKS : 0;
    }

    @Override
    public IBlockState getStateFromMeta(int number) {
        return isTower() ? getDefaultState().withProperty(level(spec), part(number)) : points() ? getDefaultState().withProperty(POINTS, EnumFacing.values()[number % 6]) : turns() ? (spec.nature().works() ? getDefaultState().withProperty(WORKING, (number & WORKS) != 0) : getDefaultState()).withProperty(FACING, Positions.toMc(front(number)))
                : hasAxis() ? getDefaultState().withProperty(AXIS, AXES.get(number > 2 ? 0 : number))
                : spec.nature().works() ? getDefaultState().withProperty(WORKING, (number & WORKS) != 0) : getDefaultState();
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (!spec.band())
            return state;
        EnumFacing up = Positions.toMc(axis(getMetaFromState(state)));
        return state.withProperty(PART, part(isSame(state, world.getBlockState(pos.offset(up))), isSame(state, world.getBlockState(pos.offset(up.getOpposite())))));
    }

    private boolean isSame(IBlockState state, IBlockState other) {
        return other.getBlock() == this && other.getValue(AXIS) == state.getValue(AXIS);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int number, EntityLivingBase placer, EnumHand hand) {
        if (isBud())
            return getDefaultState().withProperty(POINTS, side);
        if (points())
            return getDefaultState().withProperty(POINTS, EnumFacing.getDirectionFromEntityLiving(pos, placer));
        return turns() ? getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite())
                : getStateFromMeta(hasAxis() ? axisNumber(side.ordinal()) : 0);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation by) {
        if (hasAxis() && state.getValue(AXIS) != EnumFacing.Axis.Y && by != Rotation.NONE && by != Rotation.CLOCKWISE_180)
            return state.withProperty(AXIS, state.getValue(AXIS) == EnumFacing.Axis.X ? EnumFacing.Axis.Z : EnumFacing.Axis.X);
        return turns() ? state.withProperty(FACING, by.rotate(state.getValue(FACING))) : state;
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror by) {
        return turns() ? state.withProperty(FACING, by.mirror(state.getValue(FACING))) : state;
    }

    /** The pictures have clear places, as the newer versions' models say themselves. */
    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getRenderLayer() {
        return spec.material() == BlockSpec.Material.GLASS ? BlockRenderLayer.TRANSLUCENT : BlockRenderLayer.CUTOUT;
    }
    //?} else {
    /*@Override
    public int onBlockPlaced(World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ, int number) {
        return isBud() ? side : hasAxis() ? axisNumber(side) : number;
    }

    @Override
    public boolean isOpaqueCube() {
        return !clear();
    }

    @Override
    public boolean renderAsNormalBlock() {
        return !clear();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderBlockPass() {
        return spec.material() == BlockSpec.Material.GLASS ? 1 : 0;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldSideBeRendered(net.minecraft.world.IBlockAccess world, int x, int y, int z, int side) {
        return !(clear() && world.getBlock(x, y, z) == this) && super.shouldSideBeRendered(world, x, y, z, side);
    }

    @Override
    public void updateTick(World world, int x, int y, int z, java.util.Random random) {
        if (spec.nature().growth() != null && world instanceof net.minecraft.world.WorldServer server)
            spec.nature().growth().grow(Worlds.of(server), com.lumina.bridge.Pos.of(x, y, z), random::nextInt);
    }

    @Override
    public java.util.ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int number, int fortune) {
        ItemStack loot = Ours.loot(spec, fortune, world.rand);
        java.util.ArrayList<ItemStack> out = new java.util.ArrayList<>();
        if (part(number) > 0 || spec.nature().loot() == BlockSpec.Loot.NONE)
            return out;
        out.add(loot != null ? loot : new ItemStack(this));
        return out;
    }

    @Override
    public boolean canSilkHarvest(World world, net.minecraft.entity.player.EntityPlayer player, int x, int y, int z, int number) {
        return isSilky();
    }

    @Override
    public int damageDropped(int number) {
        return 0;
    }

    // ── one that is drawn by nothing but its effect ──

    private static final int FLAT = 1;      // the game's number for flowers: their items are a picture, not a block

    @Override
    public int getRenderType() {
        return isGhost() ? -1 : isBud() ? FLAT : super.getRenderType();     // in the world its model is drawn whatever this says
    }

    // in the world only: the item is a cube
    @Override
    public boolean canRenderInPass(int pass) {
        return !isCore() && super.canRenderInPass(pass);
    }

    @Override
    public boolean isSideSolid(net.minecraft.world.IBlockAccess world, int x, int y, int z, net.minecraftforge.common.util.ForgeDirection side) {
        return isCore() || !isGhost() && super.isSideSolid(world, x, y, z, side);
    }

    @Override
    public boolean canCollideCheck(int number, boolean liquids) {
        return !isGhost();
    }

    @Override
    public boolean getBlocksMovement(net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        return isGhost() || super.getBlocksMovement(world, x, y, z);
    }

    @Override
    public void onBlockDestroyedByExplosion(World world, int x, int y, int z, net.minecraft.world.Explosion explosion) {
        if (spec.nature().blown() != null && world instanceof net.minecraft.world.WorldServer server)
            spec.nature().blown().blown(Worlds.of(server), com.lumina.bridge.Pos.of(x, y, z));
    }

    // an explosion takes most of what it breaks; not what only it can bring
    @Override
    public void dropBlockAsItemWithChance(World world, int x, int y, int z, int number, float chance, int fortune) {
        super.dropBlockAsItemWithChance(world, x, y, z, number, isCore() ? 1 : chance, fortune);
    }

    // ── a crystal on the side of another block ──

    @Override
    public void setBlockBoundsBasedOnState(net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        if (isCore()) {
            float from = spec.nature().margin() / 16f;
            setBlockBounds(from, from, from, 1 - from, 1 - from, 1 - from);
        }
        if (isTower()) {
            float in = spec.nature().tower().get(part(world.getBlockMetadata(x, y, z))) / 16f;
            setBlockBounds(in, 0, in, 1 - in, 1, 1 - in);
        }
        if (!isBud())
            return;
        double[] r = reach(Face.values()[world.getBlockMetadata(x, y, z) % 6]);
        setBlockBounds((float) r[0], (float) r[1], (float) r[2], (float) r[3], (float) r[4], (float) r[5]);
    }

    @Override
    public net.minecraft.util.AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        setBlockBoundsBasedOnState(world, x, y, z);
        return isGhost() ? null : super.getCollisionBoundingBoxFromPool(world, x, y, z);
    }

    private static boolean holds(World world, int x, int y, int z, int points) {
        Face to = Face.values()[points % 6];
        return world.isSideSolid(x - to.dx, y - to.dy, z - to.dz, net.minecraftforge.common.util.ForgeDirection.getOrientation(points % 6));
    }

    @Override
    public boolean canPlaceBlockOnSide(World world, int x, int y, int z, int side) {
        return super.canPlaceBlockOnSide(world, x, y, z, side) && (!isBud() || holds(world, x, y, z, side));
    }

    @Override
    public void onNeighborBlockChange(World world, int x, int y, int z, Block from) {
        if (isBud() && !holds(world, x, y, z, world.getBlockMetadata(x, y, z)))
            world.func_147480_a(x, y, z, true);
        int part = part(world.getBlockMetadata(x, y, z));
        if (isTower() && (part > 0 && !isPart(world, x, y - 1, z, part - 1) || part < spec.nature().tower().size() - 1 && !isPart(world, x, y + 1, z, part + 1)))
            world.func_147480_a(x, y, z, true);      // without the part above or below it, it is no more
    }

    // ── several blocks high ──

    private boolean isPart(World world, int x, int y, int z, int part) {
        return world.getBlock(x, y, z) == this && world.getBlockMetadata(x, y, z) == part;
    }

    // the others onto the lowest
    final void raise(World world, int x, int y, int z) {
        for (int i = 1; i < spec.nature().tower().size(); i++)
            world.setBlock(x, y + i, z, this, i, 2);
    }

    @Override
    public boolean canPlaceBlockAt(World world, int x, int y, int z) {
        for (int i = 1; i < spec.nature().tower().size(); i++)
            if (y + i >= world.getHeight() || !world.getBlock(x, y + i, z).isReplaceable(world, x, y + i, z))
                return false;
        return super.canPlaceBlockAt(world, x, y, z);
    }

    // in creative mode nothing is given, whichever part is broken
    @Override
    public void onBlockHarvested(World world, int x, int y, int z, int number, net.minecraft.entity.player.EntityPlayer player) {
        int part = part(number);
        if (part > 0 && player.capabilities.isCreativeMode && isPart(world, x, y - part, z, 0))
            world.setBlockToAir(x, y - part, z);
        super.onBlockHarvested(world, x, y, z, number, player);
    }

    private static final Face[] AGAINST_YAW = {Face.NORTH, Face.EAST, Face.SOUTH, Face.WEST};

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (turns())
            world.setBlockMetadataWithNotify(x, y, z, AGAINST_YAW[MathHelper.floor_double(placer.rotationYaw * 4 / 360 + 0.5) & 3].ordinal(), 2);
        raise(world, x, y, z);
        if (points() && !isBud())
            world.setBlockMetadataWithNotify(x, y, z, net.minecraft.block.BlockPistonBase.determineOrientation(world, x, y, z, placer), 2);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public com.gtnewhorizon.gtnhlib.client.model.baked.BakedModel getModel(com.gtnewhorizon.gtnhlib.client.model.BakedModelQuadContext context) {
        return DressedModel.of(this, context);
    }

    // drawn from its model, see BlockPictures; this is for what does not know of those
    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        blockIcon = register.registerIcon(spec.material() == BlockSpec.Material.METAL ? "iron_block" : spec.material() == BlockSpec.Material.GLASS ? "glass" : "stone");
        DressedModel.pictures(spec, register);
    }
    *///?}
}
