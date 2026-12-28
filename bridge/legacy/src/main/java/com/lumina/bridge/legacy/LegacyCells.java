package com.lumina.bridge.legacy;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.Cells;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
//? if >=1.8 {
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
//?} else {
/*import net.minecraft.block.BlockDispenser;
import net.minecraft.block.BlockFurnace;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.util.AxisAlignedBB;
*///?}

final class LegacyCells implements Cells {
    private final LegacyWorld world;
    private final LegacyHands hands;

    LegacyCells(LegacyWorld world, LegacyHands hands) {
        this.world = world;
        this.hands = hands;
    }

    @Override
    public boolean isLoaded(Pos cell) {
        return world.isLoaded(cell);
    }

    @Override
    public List<Heap> lying(Pos c) {
        //? if >=1.8 {
        AxisAlignedBB box = new AxisAlignedBB(c.x(), c.y(), c.z(), c.x() + 1, c.y() + 1, c.z() + 1);
        //?} else {
        /*AxisAlignedBB box = AxisAlignedBB.getBoundingBox(c.x(), c.y(), c.z(), c.x() + 1, c.y() + 1, c.z() + 1);
        *///?}
        List<Heap> out = new ArrayList<>();
        for (Object each : world.world.getEntitiesWithinAABB(EntityItem.class, box)) {
            EntityItem e = (EntityItem) each;
            if (!e.isDead && !Stacks.isEmpty(Lying.stack(e)))
                out.add(new Lying(e));
        }
        return out;
    }

    private record Lying(EntityItem e) implements Heap {
        static @Nullable ItemStack stack(EntityItem e) {
            //? if >=1.8 {
            return e.getItem();
            //?} else {
            /*return e.getEntityItem();
            *///?}
        }

        @Override
        public Key key() {
            return Keys.of(stack(e));
        }

        @Override
        public int count() {
            return Stacks.count(stack(e));
        }

        @Override
        public void setCount(int count) {
            if (count <= 0) {
                e.setDead();
                return;
            }
            //? if >=1.8 {
            e.setItem(Stacks.withCount(stack(e), count));
            //?} else {
            /*e.setEntityItemStack(Stacks.withCount(stack(e), count));
            *///?}
        }

        @Override
        public void keep() {
            stay(e);
        }
    }

    private static void stay(EntityItem e) {
        //? if >=1.8 {
        e.setNoDespawn();
        //?} else {
        /*e.lifespan = Integer.MAX_VALUE;
        *///?}
    }

    @Override
    public void lay(Pos cell, Key key, int count) {
        EntityItem e = new EntityItem(world.world, cell.x() + 0.5, cell.y() + 0.05, cell.z() + 0.5, Stacks.of(key, count));
        e.motionX = e.motionY = e.motionZ = 0;
        stay(e);
        //? if >=1.8 {
        e.setPickupDelay(40);
        world.world.spawnEntity(e);
        //?} else {
        /*e.delayBeforeCanPickup = 40;
        world.world.spawnEntityInWorld(e);
        *///?}
    }

    @Override
    public int mostInHeap(Key key) {
        return Math.max(1, key.stackLimit());
    }

    @Override
    public @Nullable Key block(Pos cell) {
        ItemStack item = world.item(cell);
        return item == null ? null : Keys.of(item);
    }

    @Override
    public boolean hasContents(Pos cell) {
        //? if >=1.8 {
        return world.world.getTileEntity(Positions.toMc(cell)) != null;
        //?} else {
        /*return world.world.getTileEntity(cell.x(), cell.y(), cell.z()) != null;
        *///?}
    }

    @Override
    public boolean remove(Pos cell) {
        //? if >=1.8 {
        return world.world.setBlockToAir(Positions.toMc(cell));
        //?} else {
        /*return world.world.setBlockToAir(cell.x(), cell.y(), cell.z());
        *///?}
    }

    @Override
    public boolean isBlockItem(Key key) {
        Keys.ItemHandle item = key.handle(Keys.ItemHandle.class);
        return item != null && item.item() instanceof ItemBlock;
    }

    /** As the item does it when a player clicks the floor of the cell, without asking what the floor is. */
    @Override
    public boolean place(Pos cell, Key key) {
        ItemStack stack = Stacks.of(key, 1);
        ItemBlock item = (ItemBlock) stack.getItem();
        GuiFakePlayer p = hands.player(cell.offset(0, 1, 0));
        LegacyHands.hold(p, stack);
        try {
            //? if >=1.8 {
            BlockPos at = Positions.toMc(cell);
            Block block = item.getBlock();
            if (!world.world.mayPlace(block, at, false, EnumFacing.UP, p))
                return false;
            IBlockState state = block.getStateForPlacement(world.world, at, EnumFacing.UP, 0.5f, 0, 0.5f, item.getMetadata(stack.getMetadata()), p, EnumHand.MAIN_HAND);
            return item.placeBlockAt(stack, p, world.world, at, EnumFacing.UP, 0.5f, 0, 0.5f, state);
            //?} else {
            /*int x = cell.x(), y = cell.y(), z = cell.z();
            Block block = item.field_150939_a;
            if (!world.world.canPlaceEntityOnSide(block, x, y, z, false, 1, p, stack))
                return false;
            int meta = block.onBlockPlaced(world.world, x, y, z, 1, 0.5f, 0, 0.5f, item.getMetadata(stack.getItemDamage()));
            return item.placeBlockAt(stack, p, world.world, x, y, z, 1, 0.5f, 0, 0.5f, meta);
            *///?}
        } catch (RuntimeException e) {
            return false;
        } finally {
            LegacyHands.hold(p, Stacks.EMPTY);
        }
    }

    @Override
    public @Nullable Face facing(Pos pos) {
        //? if >=1.8 {
        IBlockState state = world.world.getBlockState(Positions.toMc(pos));
        for (IProperty<?> p : state.getPropertyKeys())
            if (p.getName().equals("facing") && state.getValue(p) instanceof EnumFacing f)
                return Positions.of(f);
        return null;
        //?} else {
        /*// blocks have only a number, which each reads in its own way: these are the ones known to keep a side in it
        Block block = world.block(pos);
        int side = world.world.getBlockMetadata(pos.x(), pos.y(), pos.z()) & 7;
        boolean known = block instanceof BlockFurnace || block instanceof BlockDispenser || block instanceof BlockPistonBase;
        return known && side < 6 ? Face.values()[side] : null;
        *///?}
    }
}
