package com.lumina.bridge.modern;

import appeng.api.config.Actionable;
import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import appeng.api.storage.cells.StorageCell;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.parts.AEBasePart;
import appeng.parts.storagebus.StorageBusPart;
import com.lumina.bridge.Place;
import com.lumina.bridge.Positions;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.modern.mixin.ProviderAccessor;
import com.lumina.bridge.network.Network.Holder;
import com.lumina.bridge.port.IBigStorage;
import com.lumina.bridge.port.StorageAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Where a network's machines stand, and what lies in which. */
public final class Places {
    private Places() {
    }

    private static @Nullable Place at(@Nullable BlockEntity block) {
        return block != null && block.getLevel() instanceof ServerLevel level ? Worlds.of(level).place(Positions.of(block.getBlockPos())) : null;
    }

    /** Null for what is no block, or none that is known. */
    public static @Nullable Place of(@Nullable Object machine) {
        if (machine instanceof Ae2Node ours)
            return Worlds.of(ours.level).place(ours.at());
        if (machine instanceof AEBasePart part)
            return at(part.getBlockEntity());
        if (machine instanceof PatternProviderLogic logic)
            return at(((ProviderAccessor) logic).lumina$host().getBlockEntity());
        return machine instanceof BlockEntity block ? at(block) : null;
    }

    static List<Holder> holders(IGrid grid, Key key) {
        List<Holder> out = new ArrayList<>();
        AEKey what = Keys.toAe(key);
        for (Class<?> kind : grid.getMachineClasses())
            for (Object machine : grid.getActiveMachines(kind))
                if (machine instanceof IChestOrDrive drive) {
                    for (int i = 0; i < drive.getCellCount(); i++) {
                        StorageCell inside = drive.getOriginalCellInventory(i);
                        if (inside != null && drive.getCellItem(i) != null)
                            add(out, of(machine), Keys.of(AEItemKey.of(drive.getCellItem(i))), inside, what, key, false);
                    }
                } else if (machine instanceof StorageBusPart bus && of(bus) != null && bus.getSide() != null) {
                    // it reads the block it faces: that is the place, and what it looks like
                    ServerLevel level = (ServerLevel) bus.getBlockEntity().getLevel();
                    BlockPos faced = bus.getBlockEntity().getBlockPos().relative(bus.getSide());
                    mounted(bus, storage -> add(out, Worlds.of(level).place(Positions.of(faced)), Worlds.of(level).blockItem(Positions.of(faced)), storage, what, key, true));
                } else if (machine instanceof IStorageProvider provider) {
                    Place at = of(machine);
                    mounted(provider, storage -> add(out, at, at != null && machine instanceof BlockEntity block ? Worlds.of((ServerLevel) block.getLevel()).blockItem(at.pos()) : null, storage, what, key, false));
                }
        return out;
    }

    private static void mounted(IStorageProvider provider, java.util.function.Consumer<MEStorage> to) {
        provider.mountInventories(new IStorageMounts() {
            @Override
            public void mount(MEStorage storage, int priority) {
                to.accept(storage);
            }
        });
    }

    private static void add(List<Holder> to, @Nullable Place at, @Nullable Key look, MEStorage storage, AEKey what, Key key, boolean outside) {
        BigInteger amount;
        boolean endless;
        if (storage instanceof CellItem.Inside ours) {
            endless = ours.open.isEndless(key);
            amount = ours.exact() != null ? ours.exact().getAmount(key) : BigInteger.valueOf(listed(storage, what));
        } else {
            IBigStorage big = StorageAdapters.of(storage);
            amount = BigInteger.valueOf(listed(storage, what));
            endless = look != null && Drives.isEndlessCell(look) && storage.extract(what, 1, Actionable.SIMULATE, IActionSource.empty()) > 0;
            if (big != null) {
                amount = amount.max(big.getAmount(key));
                endless |= big.isEndless(key);
            }
        }
        if (endless || amount.signum() > 0)
            to.add(new Holder(at, look, amount, endless, outside));
    }

    private static long listed(MEStorage storage, AEKey what) {
        KeyCounter all = new KeyCounter();
        storage.getAvailableStacks(all);
        return all.get(what);
    }
}
