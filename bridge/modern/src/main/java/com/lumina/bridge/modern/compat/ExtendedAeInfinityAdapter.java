package com.lumina.bridge.modern.compat;

//? if <26.1 {
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import com.mojang.logging.LogUtils;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.function.BiConsumer;

/**
 * ExtendedAE's infinity cell hands out any amount of the one item or fluid it is set to, and nothing of any other. The cell inside
 * a drive is found by its item (the tag {@code twinstar:endless_cells}); a cell that a machine of another mod mounts, such as
 * GTL's component hatch, has no item to look up, so it is told by its class. ExtendedAE is called by name, not compiled against.
 */
final class ExtendedAeInfinityAdapter implements AeStorage.Adapter {
    private static final String CELL = "com.glodblock.github.extendedae.common.inventory.InfinityCellInventory";

    private final Class<?> type;

    private ExtendedAeInfinityAdapter(Class<?> type) {
        this.type = type;
    }

    static void register() {
        try {
            AeStorage.register(new ExtendedAeInfinityAdapter(
                    Class.forName(CELL, false, ExtendedAeInfinityAdapter.class.getClassLoader())));
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().warn("ExtendedAE is here but not as expected; its infinity cells are read as AE2 lists them", e);
        }
    }

    @Override
    public @Nullable AeStorage adapt(Object storage) {
        return type.isInstance(storage) && storage instanceof MEStorage cell ? new Endless(cell) : null;
    }

    private static final class Endless extends ExactStorage {
        private final MEStorage cell;

        private Endless(MEStorage cell) {
            this.cell = cell;
        }

        /** Nothing is counted beyond what AE2 already lists: the amount is not real stock. */
        @Override
        public BigInteger getAmount(AEKey key) {
            return BigInteger.ZERO;
        }

        @Override
        public boolean isEndless(AEKey key) {
            return cell.extract(key, 1, Actionable.SIMULATE, IActionSource.empty()) > 0;
        }

        /** All that is asked for, of the one thing it holds; taking from it leaves it as it was. */
        @Override
        public BigInteger extractBig(AEKey key, BigInteger amount, boolean simulate) {
            return isEndless(key) ? amount : BigInteger.ZERO;
        }

        @Override
        public void forEachStored(BiConsumer<AEKey, BigInteger> action) {
        }
    }
}
//?}
