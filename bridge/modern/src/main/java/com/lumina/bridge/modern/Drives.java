package com.lumina.bridge.modern;

import appeng.api.config.Actionable;
import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.cells.StorageCell;
import appeng.blockentity.AEBaseInvBlockEntity;
import com.lumina.bridge.content.Cell;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.IBigStorage;
import com.lumina.bridge.port.Pouring;
import com.lumina.bridge.port.StorageAdapters;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** What AE2 does not say of what lies in a network's drives: exact amounts, and what never runs out. Looked at once a tick at most. */
final class Drives {
    private static final int POUR_TICKS = 10;
    private static final String ENDLESS = "#twinstar:endless_cells";
    private final IGrid grid;
    private final List<IBigStorage> big = new ArrayList<>();
    private final List<java.util.function.Predicate<Key>> endless = new ArrayList<>();
    private int ticks, looked = -1;

    Drives(IGrid grid) {
        this.grid = grid;
    }

    static boolean isEndlessCell(Key cell) {
        return new ModernItems().matches(cell, ENDLESS);
    }

    private List<IChestOrDrive> all() {
        List<IChestOrDrive> out = new ArrayList<>();
        for (Class<?> machine : grid.getMachineClasses())
            if (IChestOrDrive.class.isAssignableFrom(machine))
                for (Object drive : grid.getActiveMachines(machine))
                    out.add((IChestOrDrive) drive);
        return out;
    }

    private void look() {
        if (looked == ticks)
            return;
        looked = ticks;
        big.clear();
        endless.clear();
        for (IChestOrDrive drive : all())
            for (int i = 0; i < drive.getCellCount(); i++) {
                StorageCell inside = drive.getOriginalCellInventory(i);
                if (inside == null)
                    continue;
                if (inside instanceof CellItem.Inside ours) {
                    if (ours.exact() != null)
                        big.add(ours.exact());
                    endless.add(ours.open::isEndless);
                    continue;
                }
                IBigStorage exact = StorageAdapters.of(inside);
                if (exact != null) {
                    big.add(exact);
                    endless.add(exact::isEndless);
                }
                // AE2 does not say of a cell that it never runs out, and a large one gives a long's worth, too
                if (drive.getCellItem(i) != null && new ModernItems().matches(Keys.of(appeng.api.stacks.AEItemKey.of(drive.getCellItem(i))), ENDLESS))
                    endless.add(key -> inside.extract(Keys.toAe(key), 1, Actionable.SIMULATE, IActionSource.empty()) > 0);
            }
        for (IGridNode node : grid.getNodes()) {
            if (!node.isActive())
                continue;
            if (node.getOwner() instanceof Ae2Node ours) {
                if (ours.spec.source() != null)
                    endless.add(ours.spec.source().storage()::isEndless);
                if (ours.spec.source() != null && ours.spec.source().storage() instanceof IBigStorage exact)
                    big.add(exact);
                continue;
            }
            IBigStorage exact = StorageAdapters.of(node.getOwner());
            if (exact != null) {
                big.add(exact);
                endless.add(exact::isEndless);
            }
        }
    }

    List<IBigStorage> big() {
        look();
        return big;
    }

    boolean isEndless(Key key) {
        look();
        for (var each : endless)
            if (each.test(key))
                return true;
        return false;
    }

    /** What pours out in its drive does so. */
    void tick(Contents network) {
        if (++ticks % POUR_TICKS != 0)
            return;
        for (IChestOrDrive drive : all()) {
            if (!(drive instanceof AEBaseInvBlockEntity entity))
                continue;
            InternalInventory slots = entity.getInternalInventory();
            for (int i = 0; i < slots.size(); i++) {
                ItemStack stack = slots.getStackInSlot(i);
                if (!(stack.getItem() instanceof CellItem item) || !item.cell.poursOut())
                    continue;
                CellItem.Inside inside = CellItem.open(stack, null);
                if (inside == null)
                    continue;
                if (inside.open.state() != Cell.State.EMPTY) {
                    Pouring.pour(inside.open.exact(), network);
                    grid.getStorageService().invalidateCache();
                }
                if (inside.open.state() == Cell.State.EMPTY)
                    slots.setItemDirect(i, ItemStack.EMPTY);
            }
        }
    }
}
