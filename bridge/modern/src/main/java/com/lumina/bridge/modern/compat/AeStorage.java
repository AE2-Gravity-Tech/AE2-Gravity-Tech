package com.lumina.bridge.modern.compat;

import appeng.api.stacks.AEKey;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.Keys;
import com.lumina.bridge.port.IBigStorage;
import com.lumina.bridge.port.StorageAdapters;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.function.BiConsumer;

/** An {@link IBigStorage} in AE2's own words: storage of another mod that counts beyond a long. */
interface AeStorage {
    interface Adapter {
        @Nullable AeStorage adapt(Object storage);
    }

    static void register(Adapter adapter) {
        StorageAdapters.register(storage -> {
            AeStorage found = adapter.adapt(storage);
            return found == null ? null : new Counted(found);
        });
    }

    BigInteger getAmount(AEKey key);

    default boolean isEndless(AEKey key) {
        return false;
    }

    BigInteger insertBig(AEKey key, BigInteger amount, boolean simulate);

    BigInteger extractBig(AEKey key, BigInteger amount, boolean simulate);

    void forEachStored(BiConsumer<AEKey, BigInteger> action);

    record Counted(AeStorage in) implements IBigStorage {
        @Override
        public BigInteger getAmount(Key key) {
            return in.getAmount(Keys.toAe(key));
        }

        @Override
        public boolean isEndless(Key key) {
            return in.isEndless(Keys.toAe(key));
        }

        @Override
        public BigInteger insertBig(Key key, BigInteger amount, boolean simulate) {
            return in.insertBig(Keys.toAe(key), amount, simulate);
        }

        @Override
        public BigInteger extractBig(Key key, BigInteger amount, boolean simulate) {
            return in.extractBig(Keys.toAe(key), amount, simulate);
        }

        @Override
        public void forEachStored(BiConsumer<Key, BigInteger> action) {
            in.forEachStored((key, amount) -> action.accept(Keys.of(key), amount));
        }
    }
}
