package com.lumina.bridge.legacy;

import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Place;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Positions;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.ContainerStorage;
import com.lumina.bridge.port.MachineStorage;
import com.lumina.bridge.port.PlayerActions;
import com.lumina.bridge.port.World;
import com.lumina.bridge.port.WorldActions;

import net.minecraft.block.Block;
//? if >=1.8 {
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
//?} else {
/*import net.minecraft.init.Blocks;
*///?}
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;
import net.minecraftforge.oredict.OreDictionary;

/** One {@link WorldServer} as the engine sees it. */
final class LegacyWorld implements World {
    /** The block state properties machines show that they run with. */
    private static final Set<String> RUNNING = Set.of("lit", "active", "working", "running");

    final WorldServer world;
    private final MachineStorage storage;
    private final WorldActions actions;
    private final LegacyLife life;

    LegacyWorld(WorldServer world) {
        this.world = world;
        this.life = new LegacyLife(world);
        this.storage = new ContainerStorage(new LegacyContainers(world));
        LegacyHands hands = new LegacyHands(world);
        this.actions = new PlayerActions(this, hands, new LegacyCells(this, hands));
    }

    @Override
    public String name() {
        //? if >=1.8 {
        return LegacyLand.name(world.provider.getDimension());
        //?} else {
        /*return LegacyLand.name(world.provider.dimensionId);
        *///?}
    }

    @Override
    public MachineStorage storage() {
        return storage;
    }

    @Override
    public WorldActions actions() {
        return actions;
    }

    @Override
    public com.lumina.bridge.content.Life life() {
        return life;
    }

    @Override
    public boolean isLoaded(Pos pos) {
        //? if >=1.8 {
        return world.isBlockLoaded(Positions.toMc(pos));
        //?} else {
        /*return world.blockExists(pos.x(), pos.y(), pos.z());
        *///?}
    }

    @Override
    public com.lumina.bridge.network.@Nullable Channels channels(Pos pos) {
        return OwnController.channels(world, pos);
    }

    @Override
    public long getGameTime() {
        return world.getTotalWorldTime();
    }

    Block block(Pos pos) {
        //? if >=1.8 {
        return world.getBlockState(Positions.toMc(pos)).getBlock();
        //?} else {
        /*return world.getBlock(pos.x(), pos.y(), pos.z());
        *///?}
    }

    /** The block as the item that stands for it, with its number; null when it has none. */
    @Nullable ItemStack item(Pos pos) {
        Block block = block(pos);
        Item item = Item.getItemFromBlock(block);
        if (item == null)
            return null;
        //? if >=1.8 {
        IBlockState state = world.getBlockState(Positions.toMc(pos));
        ItemStack stack = block.getItem(world, Positions.toMc(pos), state);
        //?} else {
        /*// a furnace that burns is another block here, as is a lamp that shines: both drop the one they are made of
        int number = world.getBlockMetadata(pos.x(), pos.y(), pos.z());
        Block made = Block.getBlockFromItem(block.getItemDropped(number, world.rand, 0));
        boolean other = made != block && made.getClass() == block.getClass() && Item.getItemFromBlock(made) != null;
        ItemStack stack = other ? new ItemStack(made, 1, block.damageDropped(number))
                : new ItemStack(item, 1, block.getDamageValue(world, pos.x(), pos.y(), pos.z()));
        *///?}
        return Stacks.isEmpty(stack) ? null : stack;
    }

    @Override
    public int signalAt(Pos pos) {
        Block block = block(pos);
        //? if >=1.8 {
        BlockPos at = Positions.toMc(pos);
        IBlockState state = world.getBlockState(at);
        int near = world.getRedstonePowerFromNeighbors(at);
        return block.hasComparatorInputOverride(state) ? Math.max(near, block.getComparatorInputOverride(state, world, at)) : near;
        //?} else {
        /*int near = world.getStrongestIndirectPower(pos.x(), pos.y(), pos.z());
        return block.hasComparatorInputOverride() ? Math.max(near, block.getComparatorInputOverride(world, pos.x(), pos.y(), pos.z(), 0)) : near;
        *///?}
    }

    @Override
    public boolean isWorking(Pos pos) {
        //? if >=1.8 {
        IBlockState state = world.getBlockState(Positions.toMc(pos));
        if (state.getBlock() == net.minecraft.init.Blocks.LIT_FURNACE)
            return true;
        for (IProperty<?> p : state.getPropertyKeys())
            if (p instanceof PropertyBool on && RUNNING.contains(p.getName()) && state.getValue(on))
                return true;
        return false;
        //?} else {
        /*return block(pos) == Blocks.lit_furnace;     // blocks have no named properties yet
        *///?}
    }

    /** What tags are now was the ore dictionary: a name in it ("ingotIron"). */
    @Override
    public boolean hasTag(Key key, String tag) {
        Keys.ItemHandle item = key.handle(Keys.ItemHandle.class);
        if (item == null)
            return false;
        for (int id : OreDictionary.getOreIDs(item.toStack(1)))
            if (OreDictionary.getOreName(id).equals(tag))
                return true;
        return false;
    }

    @Override
    public @Nullable String blockVariety(Pos pos) {
        ItemStack item = item(pos);
        return item == null ? null : Keys.of(item).variety();
    }

    @Override
    public @Nullable Key blockItem(Pos pos) {
        ItemStack item = item(pos);
        return item == null ? null : Keys.of(item);
    }

    @Override
    public String blockId(Pos pos) {
        //? if >=1.8 {
        return String.valueOf(Block.REGISTRY.getNameForObject(block(pos)));
        //?} else {
        /*return String.valueOf(Block.blockRegistry.getNameForObject(block(pos))) + ":" + world.getBlockMetadata(pos.x(), pos.y(), pos.z());
        *///?}
    }

    @Override
    public @Nullable Machine machine(Pos pos) {
        if (!isLoaded(pos))
            return null;
        //? if >=1.8 {
        return world.getTileEntity(Positions.toMc(pos)) instanceof MachineTile tile ? tile.machine() : null;
        //?} else {
        /*return world.getTileEntity(pos.x(), pos.y(), pos.z()) instanceof MachineTile tile ? tile.machine() : null;
        *///?}
    }

    @Override
    public @Nullable Machine machine(Pos pos, com.lumina.bridge.@Nullable Face side) {
        MachinePart part = side == null || !isLoaded(pos) ? null : MachinePart.at(world, pos.x(), pos.y(), pos.z(), side.ordinal());
        return side == null ? machine(pos) : part == null ? null : part.machine();
    }

    @Override
    public Place place(Pos pos) {
        return Positions.place(world, pos);
    }
}
