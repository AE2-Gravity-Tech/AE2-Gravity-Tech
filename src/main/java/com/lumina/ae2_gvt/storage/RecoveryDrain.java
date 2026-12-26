package com.lumina.ae2_gvt.storage;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import appeng.api.config.Actionable;
import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.GridServices;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridServiceProvider;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.blockentity.AEBaseInvBlockEntity;
import net.minecraft.world.item.ItemStack;

/**
 * A recovery disk in a drive or ME chest empties itself into the rest of the network, and is gone once empty. What the network
 * has no room for stays on it.
 */
public final class RecoveryDrain implements IGridServiceProvider {
    private static final int EVERY_TICKS = 10;

    private final IGrid grid;
    private int ticks;

    public RecoveryDrain(IGrid grid) {
        this.grid = grid;
    }

    /** Before any grid is made (common setup). */
    public static void register() {
        GridServices.register(RecoveryDrain.class, RecoveryDrain.class);
    }

    @Override
    public void onServerEndTick() {
        if (++ticks < EVERY_TICKS)
            return;
        ticks = 0;
        // collected first: taking a disk out changes what the grid lists
        List<AEBaseInvBlockEntity> drives = new ArrayList<>();
        for (Class<?> machine : grid.getMachineClasses())
            if (IChestOrDrive.class.isAssignableFrom(machine))
                for (Object host : grid.getActiveMachines(machine))
                    if (host instanceof AEBaseInvBlockEntity drive)
                        drives.add(drive);
        drives.forEach(this::drain);
    }

    private void drain(AEBaseInvBlockEntity drive) {
        InternalInventory inventory = drive.getInternalInventory();
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!(stack.getItem() instanceof BlackHoleCell cell) || !cell.recovery)
                continue;
            UUID id = BlackHoleCell.diskId(stack);
            if (id == null)
                continue;
            BlackHoleDisk disk = BlackHoleDisk.of(drive.getLevel().getServer(), id);
            if (disk == null)
                continue;
            Map<AEKey, BigInteger> contents = disk.contents;
            var storage = grid.getStorageService().getInventory();
            var source = IActionSource.ofMachine((IActionHost) drive);
            // the disk takes nothing in, so this goes elsewhere
            if (Pouring.pour(contents, (key, amount) -> storage.insert(key, amount, Actionable.MODULATE, source))) {
                disk.setDirty();
                grid.getStorageService().invalidateCache();
            }
            if (contents.isEmpty())
                inventory.setItemDirect(i, ItemStack.EMPTY);
        }
    }
}
