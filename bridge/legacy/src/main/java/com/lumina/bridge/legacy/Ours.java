package com.lumina.bridge.legacy;

import java.util.List;
import java.util.Random;

import com.lumina.bridge.Face;
import com.lumina.bridge.ModId;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.BlockSpec;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.look.Eighths;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
//? if >=1.8 {
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.common.property.ExtendedBlockState;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;
//?} else {
/*import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.texture.IIconRegister;
*///?}
import org.jetbrains.annotations.Nullable;

/** One of our blocks, made of its {@link BlockSpec}: a {@link SpecBlock}, or of the game's own stairs or slabs. */
interface Ours {
    BlockSpec spec();

    static Block make(BlockSpec spec) {
        if (spec.nature().fuse() != null)
            return new Fused(spec);
        return switch (spec.nature().shape()) {
            case STAIRS -> new Stairs(spec);
            case SLAB -> new Slab(spec);
            default -> SpecBlock.of(spec);
        };
    }

    /** Null for a block that is not ours. */
    static @Nullable BlockSpec of(Block block) {
        return block instanceof Ours ours ? ours.spec() : null;
    }

    /** Where stairs lead up to, by the number the world keeps. */
    static Face leads(int number) {
        return switch (number & 3) {
            case 0 -> Face.EAST;
            case 1 -> Face.WEST;
            case 2 -> Face.SOUTH;
            default -> Face.NORTH;
        };
    }

    static int number(@Nullable Face leads, boolean upper) {
        return (leads == Face.EAST ? 0 : leads == Face.WEST ? 1 : leads == Face.SOUTH ? 2 : 3) | (upper ? 4 : 0);
    }

    static void set(Block block, BlockSpec spec) {
        block.setHardness(spec.hardness());
        block.setResistance(spec.resistance() * 5 / 3);       // the same against explosions as with newer versions' numbers
        block.setLightLevel(spec.light() / 15f);
        if (spec.material() != BlockSpec.Material.GLASS)
            block.setHarvestLevel("pickaxe", 0);
        //? if >=1.8 {
        block.setTranslationKey(ModId.ID + "." + spec.id());
        //?} else {
        /*block.setBlockName(ModId.ID + "." + spec.id());
        *///?}
    }

    /** What another item than the block itself it gives; null for itself. */
    static @Nullable ItemStack loot(BlockSpec spec, int fortune, Random random) {
        BlockSpec.Loot loot = spec.nature().loot();
        if (loot == null || loot == BlockSpec.Loot.NONE)
            return null;
        return LegacyItems.INSTANCE.named(loot.item()).handle(Keys.ItemHandle.class).toStack(1 + (loot.fortune() && fortune > 0 ? random.nextInt(fortune + 1) : 0));
    }

    /** Burns as the game's TNT does, and is marked so that {@link LegacyLife.Events#explodes} knows it. */
    //? if >=1.8 {
    final class Fused extends net.minecraft.block.BlockTNT implements Ours {
    //?} else {
    /*final class Fused extends net.minecraft.block.BlockTNT implements Ours, com.gtnewhorizon.gtnhlib.api.IBlockModelProvider {
    *///?}
        private static final String MARK = "ae2_gvt_fuse";
        private final BlockSpec spec;

        Fused(BlockSpec spec) {
            this.spec = spec;
            set(this, spec);
        }

        @Override
        public BlockSpec spec() {
            return spec;
        }

        static @Nullable Block of(net.minecraft.entity.Entity lit) {
            String name = lit.getEntityData().getString(MARK);
            for (Block each : Blocks.all())
                if (each instanceof Fused ours && ours.spec.id().equals(name))
                    return each;
            return null;
        }

        private net.minecraft.entity.item.EntityTNTPrimed light(World world, int x, int y, int z, net.minecraft.entity.@Nullable EntityLivingBase by) {
            //? if >=1.8 {
            net.minecraft.entity.item.EntityTNTPrimed lit = new net.minecraft.entity.item.EntityTNTPrimed(world, x + 0.5, y, z + 0.5, by);
            //?} else {
            /*// there its place is its middle: lower, and it falls through the ground
            net.minecraft.entity.item.EntityTNTPrimed lit = new net.minecraft.entity.item.EntityTNTPrimed(world, x + 0.5, y + 0.5, z + 0.5, by);
            *///?}
            lit.getEntityData().setString(MARK, spec.id());
            return lit;
        }

        //? if >=1.8 {
        @Override
        public void explode(World world, BlockPos pos, IBlockState state, net.minecraft.entity.@Nullable EntityLivingBase by) {
            if (world.isRemote || !state.getValue(EXPLODE))
                return;
            net.minecraft.entity.item.EntityTNTPrimed lit = light(world, pos.getX(), pos.getY(), pos.getZ(), by);
            world.spawnEntity(lit);
            world.playSound(null, lit.posX, lit.posY, lit.posZ, net.minecraft.init.SoundEvents.ENTITY_TNT_PRIMED, net.minecraft.util.SoundCategory.BLOCKS, 1, 1);
        }

        @Override
        public void onExplosionDestroy(World world, BlockPos pos, net.minecraft.world.Explosion explosion) {
            if (world.isRemote)
                return;
            net.minecraft.entity.item.EntityTNTPrimed lit = light(world, pos.getX(), pos.getY(), pos.getZ(), explosion.getExplosivePlacedBy());
            lit.setFuse((short) (world.rand.nextInt(lit.getFuse() / 4) + lit.getFuse() / 8));
            world.spawnEntity(lit);
        }
        //?} else {
        /*@Override
        public void func_150114_a(World world, int x, int y, int z, int number, net.minecraft.entity.EntityLivingBase by) {
            if (world.isRemote || (number & 1) == 0)
                return;
            net.minecraft.entity.item.EntityTNTPrimed lit = light(world, x, y, z, by);
            world.spawnEntityInWorld(lit);
            world.playSoundAtEntity(lit, "game.tnt.primed", 1, 1);
        }

        @Override
        public void onBlockDestroyedByExplosion(World world, int x, int y, int z, net.minecraft.world.Explosion explosion) {
            if (world.isRemote)
                return;
            net.minecraft.entity.item.EntityTNTPrimed lit = light(world, x, y, z, explosion.getExplosivePlacedBy());
            lit.fuse = world.rand.nextInt(lit.fuse / 4) + lit.fuse / 8;
            world.spawnEntityInWorld(lit);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public com.gtnewhorizon.gtnhlib.client.model.baked.BakedModel getModel(com.gtnewhorizon.gtnhlib.client.model.BakedModelQuadContext context) {
            return DressedModel.of(this, context);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void registerBlockIcons(IIconRegister register) {
            blockIcon = register.registerIcon("tnt_side");
        }

        @Override
        @SideOnly(Side.CLIENT)
        public net.minecraft.util.IIcon getIcon(int side, int number) {
            return blockIcon;
        }
        *///?}
    }

    //? if >=1.8 {
    /** What it fills of its place. */
    static int eighths(IBlockAccess world, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof Stairs) {
            state = state.getActualState(world, pos);
            return Eighths.stairs(Positions.of(state.getValue(BlockStairs.FACING)), state.getValue(BlockStairs.HALF) == BlockStairs.EnumHalf.TOP,
                    state.getValue(BlockStairs.SHAPE).getName());
        }
        if (state.getBlock() instanceof Slab slab && !slab.isDouble())
            return state.getValue(BlockSlab.HALF) == BlockSlab.EnumBlockHalf.TOP ? Eighths.UPPER : Eighths.LOWER;
        return Eighths.ALL;
    }

    final class Stairs extends BlockStairs implements Ours {
        private final BlockSpec spec;

        Stairs(BlockSpec spec) {
            super(net.minecraft.init.Blocks.STONE.getDefaultState());
            this.spec = spec;
            set(this, spec);
            setSoundType(SpecBlock.sound(spec));
            useNeighborBrightness = true;
        }

        @Override
        public BlockSpec spec() {
            return spec;
        }

        @Override
        protected BlockStateContainer createBlockState() {
            return new ExtendedBlockState(this, new IProperty<?>[]{FACING, HALF, SHAPE}, new IUnlistedProperty<?>[]{SpecBlock.DRESS});
        }

        @Override
        public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
            return SpecBlock.dressed(state, world, pos, this);
        }
    }

    /** Two of them in one place are a block of their own, as the game's are. */
    final class Slab extends BlockSlab implements Ours {
        /** The game asks what kinds of a slab there are. */
        enum Only implements IStringSerializable {
            ONLY;

            @Override
            public String getName() {
                return "only";
            }
        }

        private static final PropertyEnum<Only> KIND = PropertyEnum.create("kind", Only.class);
        private static boolean makingWhole;
        private final BlockSpec spec;
        private final boolean whole;
        /** For half a one the whole, for that the half. */
        final Slab other;

        Slab(BlockSpec spec) {
            this(spec, null);
        }

        /** The game asks which it is while it is made. */
        private static net.minecraft.block.material.Material making(BlockSpec spec, boolean whole) {
            makingWhole = whole;
            return SpecBlock.material(spec);
        }

        private Slab(BlockSpec spec, @Nullable Slab half) {
            super(making(spec, half != null));
            this.spec = spec;
            whole = half != null;
            set(this, spec);
            setSoundType(SpecBlock.sound(spec));
            useNeighborBrightness = !whole;
            setDefaultState(whole ? blockState.getBaseState() : blockState.getBaseState().withProperty(HALF, EnumBlockHalf.BOTTOM));
            other = whole ? half : new Slab(spec, this);
        }

        @Override
        public BlockSpec spec() {
            return spec;
        }

        @Override
        public boolean isDouble() {
            return spec == null ? makingWhole : whole;
        }

        @Override
        public String getTranslationKey(int number) {
            return getTranslationKey();
        }

        @Override
        public IProperty<?> getVariantProperty() {
            return KIND;
        }

        @Override
        public Comparable<?> getTypeForItem(ItemStack stack) {
            return Only.ONLY;
        }

        @Override
        protected BlockStateContainer createBlockState() {
            return new ExtendedBlockState(this, isDouble() ? new IProperty<?>[]{KIND} : new IProperty<?>[]{HALF, KIND}, new IUnlistedProperty<?>[]{SpecBlock.DRESS});
        }

        @Override
        public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
            return SpecBlock.dressed(state, world, pos, this);
        }

        @Override
        public int getMetaFromState(IBlockState state) {
            return !whole && state.getValue(HALF) == EnumBlockHalf.TOP ? 8 : 0;
        }

        @Override
        public IBlockState getStateFromMeta(int number) {
            return whole ? getDefaultState() : getDefaultState().withProperty(HALF, (number & 8) != 0 ? EnumBlockHalf.TOP : EnumBlockHalf.BOTTOM);
        }

        @Override
        public Item getItemDropped(IBlockState state, Random random, int fortune) {
            return Item.getItemFromBlock(whole ? other : this);
        }

        @Override
        public ItemStack getPickBlock(IBlockState state, RayTraceResult hit, World world, BlockPos pos, EntityPlayer player) {
            return new ItemStack(whole ? other : this);
        }
    }
    //?} else {
    /*// what it fills of its place
    static int eighths(IBlockAccess world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        int number = world.getBlockMetadata(x, y, z);
        if (block instanceof Stairs)
            return Eighths.stairs(leads(number), (number & 4) != 0, Stairs.shape(world, x, y, z, number));
        if (block instanceof Slab slab && !slab.whole)
            return (number & 8) != 0 ? Eighths.UPPER : Eighths.LOWER;
        return Eighths.ALL;
    }

    final class Stairs extends BlockStairs implements Ours, com.gtnewhorizon.gtnhlib.api.IBlockModelProvider {
        private final BlockSpec spec;

        Stairs(BlockSpec spec) {
            super(net.minecraft.init.Blocks.stone, 0);
            this.spec = spec;
            set(this, spec);
            setStepSound(SpecBlock.sound(spec));
            useNeighborBrightness = true;
        }

        @Override
        public BlockSpec spec() {
            return spec;
        }

        // -1 for no stairs of that half
        private static int beside(IBlockAccess world, int x, int y, int z, Face to, int number) {
            int nx = x + to.dx, nz = z + to.dz;
            int there = world.getBlock(nx, y, nz) instanceof BlockStairs ? world.getBlockMetadata(nx, y, nz) : -1;
            return there < 0 || (there & 4) != (number & 4) ? -1 : there;
        }

        private static Face left(Face front) {
            return switch (front) {
                case NORTH -> Face.WEST;
                case WEST -> Face.SOUTH;
                case SOUTH -> Face.EAST;
                default -> Face.NORTH;
            };
        }

        private static boolean goesOn(IBlockAccess world, int x, int y, int z, Face to, int number) {
            int there = beside(world, x, y, z, to, number);
            return there >= 0 && leads(there) == leads(number);
        }

        // as the newer versions name the ways they turn
        static String shape(IBlockAccess world, int x, int y, int z, int number) {
            Face front = leads(number);
            int behind = beside(world, x, y, z, front, number);
            if (behind >= 0 && leads(behind).dx == 0 != (front.dx == 0) && !goesOn(world, x, y, z, leads(behind).opposite(), number))
                return leads(behind) == left(front) ? "outer_left" : "outer_right";
            int before = beside(world, x, y, z, front.opposite(), number);
            if (before >= 0 && leads(before).dx == 0 != (front.dx == 0) && !goesOn(world, x, y, z, leads(before), number))
                return leads(before) == left(front) ? "inner_left" : "inner_right";
            return "straight";
        }

        @Override
        @SideOnly(Side.CLIENT)
        public com.gtnewhorizon.gtnhlib.client.model.baked.BakedModel getModel(com.gtnewhorizon.gtnhlib.client.model.BakedModelQuadContext context) {
            return DressedModel.of(this, context);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void registerBlockIcons(IIconRegister register) {
            blockIcon = register.registerIcon("iron_block");
            DressedModel.pictures(spec, register);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public net.minecraft.util.IIcon getIcon(int side, int number) {
            return blockIcon;
        }
    }

    // two of them in one place are a block of their own, as the game's are
    final class Slab extends BlockSlab implements Ours, com.gtnewhorizon.gtnhlib.api.IBlockModelProvider {
        private final BlockSpec spec;
        final boolean whole;
        final Slab other;

        Slab(BlockSpec spec) {
            this(spec, null);
        }

        private Slab(BlockSpec spec, @Nullable Slab half) {
            super(half != null, SpecBlock.material(spec));
            this.spec = spec;
            whole = half != null;
            set(this, spec);
            setStepSound(SpecBlock.sound(spec));
            useNeighborBrightness = !whole;
            other = whole ? half : new Slab(spec, this);
        }

        @Override
        public BlockSpec spec() {
            return spec;
        }

        @Override
        public String func_150002_b(int number) {
            return getUnlocalizedName();
        }

        @Override
        public Item getItemDropped(int number, Random random, int fortune) {
            return Item.getItemFromBlock(whole ? other : this);
        }

        @Override
        protected ItemStack createStackedBlock(int number) {
            return new ItemStack(whole ? other : this, 2);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public Item getItem(World world, int x, int y, int z) {
            return Item.getItemFromBlock(whole ? other : this);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public com.gtnewhorizon.gtnhlib.client.model.baked.BakedModel getModel(com.gtnewhorizon.gtnhlib.client.model.BakedModelQuadContext context) {
            return DressedModel.of(this, context);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void registerBlockIcons(IIconRegister register) {
            blockIcon = register.registerIcon("iron_block");
            DressedModel.pictures(spec, register);
        }
    }
    *///?}
}
