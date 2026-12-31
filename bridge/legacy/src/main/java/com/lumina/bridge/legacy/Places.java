package com.lumina.bridge.legacy;

import appeng.api.implementations.tiles.IChestOrDrive;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.storage.ICellProvider;
import appeng.api.storage.IMEInventoryHandler;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.helpers.DualityInterface;
import appeng.helpers.IInterfaceHost;
import appeng.parts.AEBasePart;
import appeng.parts.misc.PartStorageBus;
import com.lumina.bridge.Place;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.network.Network.Holder;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Where a network's machines stand, and what lies in which. */
final class Places {
    private Places() {
    }

    private static @Nullable Place at(@Nullable TileEntity tile) {
        //? if >=1.8 {
        return tile != null && tile.getWorld() instanceof WorldServer world ? Worlds.of(world).place(Pos.of(tile.getPos().getX(), tile.getPos().getY(), tile.getPos().getZ())) : null;
        //?} else {
        /*return tile != null && tile.getWorldObj() instanceof WorldServer world ? Worlds.of(world).place(Pos.of(tile.xCoord, tile.yCoord, tile.zCoord)) : null;
        *///?}
    }

    /** Null for what is no block, or none that is known. */
    static @Nullable Place of(@Nullable Object machine) {
        if (machine instanceof Ae2Node ours)
            return Worlds.of(ours.world).place(ours.at());
        if (machine instanceof AEBasePart part)
            return at(part.getTile());
        if (machine instanceof DualityInterface logic)
            return at(logic.getTile());
        if (machine instanceof IInterfaceHost host)
            return at(host.getInterfaceDuality().getTile());
        return machine instanceof TileEntity tile ? at(tile) : null;
    }

    static List<Holder> holders(IGrid grid, Key key) {
        List<Holder> out = new ArrayList<>();
        new Drives(grid).cells((stack, drive) -> {
            Place at = of(drive);
            Key look = Keys.of(new ItemStack(stack.getItem(), 1, stack.getItemDamage()));
            if (stack.getItem() instanceof CellItem) {
                CellItem.Inside inside = CellItem.open(stack, null);
                if (inside != null)
                    add(out, at, look, inside.open.exact() != null ? inside.open.exact().getAmount(key) : BigInteger.valueOf(inside.open.extract(key, Long.MAX_VALUE, true)), inside.open.isEndless(key), false);
            } else
                add(out, at, look, BigInteger.valueOf(Drives.inside(stack, key)), Drives.neverRunsOut(stack, key), false);
        });
        for (Class<? extends IGridHost> kind : grid.getMachinesClasses())
            if (ICellProvider.class.isAssignableFrom(kind) && !IChestOrDrive.class.isAssignableFrom(kind))
                for (IGridNode node : grid.getMachines(kind)) {
                    if (!node.isActive())
                        continue;
                    Place at = of(node.getMachine());
                    boolean outside = node.getMachine() instanceof PartStorageBus && at != null;
                    if (outside) {      // it reads the block it faces: that is the place, and what it looks like
                        //? if >=1.8 {
                        net.minecraft.util.EnumFacing side = ((PartStorageBus) node.getMachine()).getSide().getFacing();
                        at = new Place(at.dimension(), Pos.of(at.pos().x() + side.getXOffset(), at.pos().y() + side.getYOffset(), at.pos().z() + side.getZOffset()));
                        //?} else {
                        /*net.minecraftforge.common.util.ForgeDirection side = ((PartStorageBus) node.getMachine()).getSide();
                        at = new Place(at.dimension(), Pos.of(at.pos().x() + side.offsetX, at.pos().y() + side.offsetY, at.pos().z() + side.offsetZ));
                        *///?}
                    }
                    long there = 0;
                    for (IMEInventoryHandler<?> each : handlers((ICellProvider) node.getMachine(), key))
                        there += listed(each, key);
                    com.lumina.bridge.port.World world = at == null ? null : LegacyEntry.self.world(at.dimension());
                    add(out, at, world == null ? null : world.blockItem(at.pos()), BigInteger.valueOf(there), false, outside);
                }
        return out;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<IMEInventoryHandler<?>> handlers(ICellProvider of, Key key) {
        boolean fluid = key.kind() == Key.Kind.FLUID;
        //? if >=1.8 {
        return (List) of.getCellArray(fluid ? Ae2Stacks.fluids() : Ae2Stacks.items());
        //?} else {
        /*return (List) of.getCellArray(fluid ? appeng.util.item.AEFluidStackType.FLUID_STACK_TYPE : appeng.util.item.AEItemStackType.ITEM_STACK_TYPE);
        *///?}
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static long listed(IMEInventoryHandler of, Key key) {
        //? if >=1.8 {
        IItemList all = of.getChannel().createList();
        of.getAvailableItems(all);
        //?} else {
        /*IItemList all = key.kind() == Key.Kind.FLUID ? appeng.api.AEApi.instance().storage().createFluidList() : appeng.api.AEApi.instance().storage().createItemList();
        of.getAvailableItems(all);
        *///?}
        for (Object each : all)
            if (key.equals(Ae2Stacks.key((IAEStack<?>) each)))
                return ((IAEStack<?>) each).getStackSize();
        return 0;
    }

    private static void add(List<Holder> to, @Nullable Place at, @Nullable Key look, BigInteger amount, boolean endless, boolean outside) {
        if (endless || amount.signum() > 0)
            to.add(new Holder(at, look, amount, endless, outside));
    }
}
