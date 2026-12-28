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
import java.util.List;

import com.lumina.bridge.Positions;

import net.minecraft.block.SoundType;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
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
public class SpecBlock extends Block {
    //? if >=1.8 {
    static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
    /** For the pictures only: in the world it is always false. */
    static final PropertyBool FORMED = PropertyBool.create("formed");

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
        if (spec.formed())
            state = state.withProperty(FORMED, false);
        setDefaultState(state);
        //?} else {
        /*setBlockName(ModId.ID + "." + spec.id());
        setStepSound(spec.material() == BlockSpec.Material.METAL ? soundTypeMetal : spec.material() == BlockSpec.Material.GLASS ? soundTypeGlass : soundTypeStone);
        *///?}
    }

    /** None of the game's own: those of metal and stone give nothing to a bare hand, and with the newer versions these do. */
    private static Material material(BlockSpec spec) {
        //? if >=1.8 {
        return spec.material() == BlockSpec.Material.GLASS ? Material.GLASS : new Material(MapColor.IRON);
        //?} else {
        /*return spec.material() == BlockSpec.Material.GLASS ? Material.glass : new Material(MapColor.ironColor);
        *///?}
    }

    final boolean turns() {
        return spec.turn() == BlockSpec.Turn.FRONT;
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
        if (making.formed())
            properties.add(FORMED);
        return new BlockStateContainer(this, properties.toArray(new IProperty<?>[0]));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return turns() ? state.getValue(FACING).ordinal() : 0;
    }

    @Override
    public IBlockState getStateFromMeta(int number) {
        return turns() ? getDefaultState().withProperty(FACING, Positions.toMc(front(number))) : getDefaultState();
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int number, EntityLivingBase placer, EnumHand hand) {
        return turns() ? getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite()) : getDefaultState();
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation by) {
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
    /*private static final Face[] AGAINST_YAW = {Face.NORTH, Face.EAST, Face.SOUTH, Face.WEST};

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (turns())
            world.setBlockMetadataWithNotify(x, y, z, AGAINST_YAW[MathHelper.floor_double(placer.rotationYaw * 4 / 360 + 0.5) & 3].ordinal(), 2);
    }

    // drawn from its model, see BlockPictures; this is for what does not know of those
    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        blockIcon = register.registerIcon(spec.material() == BlockSpec.Material.METAL ? "iron_block" : spec.material() == BlockSpec.Material.GLASS ? "glass" : "stone");
    }
    *///?}
}
