package com.lumina.bridge.legacy;

import com.lumina.bridge.Pos;
import com.lumina.bridge.network.NetworkNode;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.energy.IAEPowerStorage;
import appeng.api.storage.ICellContainer;
import appeng.api.storage.IMEInventoryHandler;
import net.minecraft.world.WorldServer;
import org.jetbrains.annotations.Nullable;

//? if >=1.8 {
import appeng.api.storage.ICellInventory;
import appeng.api.storage.IStorageChannel;
//?} else {
/*import appeng.api.storage.IMEInventory;
import appeng.api.storage.data.IAEStackType;
import appeng.util.item.AEFluidStackType;
import appeng.util.item.AEItemStackType;
*///?}

import java.util.Collections;
import java.util.List;

/** One of our blocks that adds something to its network: things, and power without end. */
final class Ae2Source extends Ae2Node implements ICellContainer, IAEPowerStorage {
    /** What AE2 is told it holds: it wants a number. */
    private static final double SHOWN = 1e15;

    Ae2Source(WorldServer world, Pos pos, NetworkNode.Spec spec) {
        super(world, pos, spec);
    }

    //? if >=1.8 {
    @Override
    public List<IMEInventoryHandler> getCellArray(IStorageChannel<?> channel) {
        return channel != Ae2Stacks.items() && channel != Ae2Stacks.fluids() ? Collections.emptyList() : Collections.singletonList(new CellItem.View<>(spec.source().storage(), channel));
    }

    @Override
    public void blinkCell(int slot) {
    }

    @Override
    public void saveChanges(@Nullable ICellInventory<?> cell) {
    }
    //?} else {
    /*@Override
    public List<IMEInventoryHandler> getCellArray(IAEStackType<?> type) {
        return type != AEItemStackType.ITEM_STACK_TYPE && type != AEFluidStackType.FLUID_STACK_TYPE ? Collections.emptyList() : Collections.singletonList(new CellItem.View(spec.source().storage(), type));
    }

    @Override
    public void saveChanges(@Nullable IMEInventory cell) {
    }
    *///?}

    @Override
    public int getPriority() {
        return 0;
    }

    private boolean powers() {
        return spec.source().endlessPower();
    }

    @Override
    public double injectAEPower(double amount, Actionable mode) {
        return amount;      // it takes none
    }

    @Override
    public double extractAEPower(double amount, Actionable mode, PowerMultiplier multiplier) {
        return powers() ? amount : 0;
    }

    @Override
    public double getAEMaxPower() {
        return powers() ? SHOWN : 0;
    }

    @Override
    public double getAECurrentPower() {
        return getAEMaxPower();
    }

    @Override
    public boolean isAEPublicPowerStorage() {
        return powers();
    }

    @Override
    public AccessRestriction getPowerFlow() {
        return AccessRestriction.READ;
    }
}
