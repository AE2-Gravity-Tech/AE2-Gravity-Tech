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
public class SpecBlock extends Block {
//?} else {
/*public class SpecBlock extends Block implements com.gtnewhorizon.gtnhlib.api.IBlockModelProvider {
*///?}
    //? if >=1.8 {
    static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
    /** For the pictures only: in the world it is always false. */
    static final PropertyBool FORMED = PropertyBool.create("formed");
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

    // the game asks for the properties while the block is made, before its own fields are set
    private static BlockSpec making;
    //?}

    final BlockSpec spec;

    static SpecBlock of(BlockSpec spec) {
        //? if >=1.8
        making = spec;
        return spec.machine() == null ? new SpecBlock(spec) : new MachineBlock(spec);
    }

    SpecBlock(BlockSpec spec) {
        super(material(spec));
        this.spec = spec;
        setHardness(spec.hardness());
        setResistance(spec.resistance() * 5 / 3);       // the same against explosions as with newer versions' numbers
        setLightLevel(spec.light() / 15f);
        if (spec.material() != BlockSpec.Material.GLASS)
            setHarvestLevel("pickaxe", 0);
        //? if >=1.8 {
        setTranslationKey(ModId.ID + "." + spec.id());
        setSoundType(spec.material() == BlockSpec.Material.METAL ? SoundType.METAL : spec.material() == BlockSpec.Material.GLASS ? SoundType.GLASS : SoundType.STONE);
        IBlockState state = blockState.getBaseState();
        if (turns())
            state = state.withProperty(FACING, EnumFacing.NORTH);
        if (hasAxis())
            state = state.withProperty(AXIS, EnumFacing.Axis.Y);
        if (spec.band())
            state = state.withProperty(PART, "single");
        if (spec.formed())
            state = state.withProperty(FORMED, false);
        setDefaultState(state);
        //?} else {
        /*setBlockName(ModId.ID + "." + spec.id());
        setStepSound(spec.material() == BlockSpec.Material.METAL ? soundTypeMetal : spec.material() == BlockSpec.Material.GLASS ? soundTypeGlass : soundTypeStone);
        *///?}
    }

    /** None of the game's own unless it needs the tool: those of metal and stone give nothing to a bare hand, and with the newer versions these do. */
    private static Material material(BlockSpec spec) {
        //? if >=1.8 {
        return spec.material() == BlockSpec.Material.GLASS ? Material.GLASS : spec.needsTool() ? Material.ROCK : new Material(MapColor.IRON);
        //?} else {
        /*return spec.material() == BlockSpec.Material.GLASS ? Material.glass : spec.needsTool() ? Material.rock : new Material(MapColor.ironColor);
        *///?}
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

    static Face front(int number) {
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
        if (making.band())
            properties.add(PART);
        if (making.formed())
            properties.add(FORMED);
        return new ExtendedBlockState(this, properties.toArray(new IProperty<?>[0]), new IUnlistedProperty<?>[]{DRESS});
    }

    @Override
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        Dress dress = LegacyLooks.dress(world, pos.getX(), pos.getY(), pos.getZ(), this);
        return dress == null ? state : ((IExtendedBlockState) state).withProperty(DRESS, dress);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return turns() ? state.getValue(FACING).ordinal() : hasAxis() ? AXES.indexOf(state.getValue(AXIS)) : 0;
    }

    @Override
    public IBlockState getStateFromMeta(int number) {
        return turns() ? getDefaultState().withProperty(FACING, Positions.toMc(front(number)))
                : hasAxis() ? getDefaultState().withProperty(AXIS, AXES.get(number > 2 ? 0 : number)) : getDefaultState();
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
        return BlockRenderLayer.CUTOUT;
    }
    //?} else {
    /*@Override
    public int onBlockPlaced(World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ, int number) {
        return hasAxis() ? axisNumber(side) : number;
    }

    private static final Face[] AGAINST_YAW = {Face.NORTH, Face.EAST, Face.SOUTH, Face.WEST};

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (turns())
            world.setBlockMetadataWithNotify(x, y, z, AGAINST_YAW[MathHelper.floor_double(placer.rotationYaw * 4 / 360 + 0.5) & 3].ordinal(), 2);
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
        DressedModel.pictures(this, register);
    }
    *///?}
}
