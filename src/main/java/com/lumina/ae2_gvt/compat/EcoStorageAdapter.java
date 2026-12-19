package com.lumina.ae2_gvt.compat;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import com.lumina.twinstar.api.IBigStorage;
import com.lumina.twinstar.api.StorageAdapter;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Neo ECO's drives and the storage system's shared domain: grid node owners that mount a storage taking
 * BigInteger amounts. Called by name, so Neo ECO is not needed to compile; without the method the adapter answers
 * "nothing" and AE2's view stays.
 */
public final class EcoStorageAdapter implements StorageAdapter {
    /** more than any storage holds: one that gives all of it never runs out */
    private static final BigInteger PROBE = BigInteger.ONE.shiftLeft(4096);
    /** listing a storage is not free, and the engine asks key by key */
    private static final long LISTING_NANOS = 50_000_000L;

    private static final ClassValue<Optional<Method>> EXTRACT = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            try {
                Method m = type.getMethod("extractBigInteger", AEKey.class, BigInteger.class, Actionable.class,
                        IActionSource.class);
                m.trySetAccessible();
                return Optional.of(m);
            } catch (NoSuchMethodException e) {
                return Optional.empty();
            }
        }
    };

    /** A little under what Neo ECO can send to a terminal for one amount (4096 bytes, 2^32767). */
    private static final BigInteger ECO_LIMIT = BigInteger.ONE.shiftLeft(32700);

    /** Neo ECO's {@code ECOBigIntegerStorage.insertBigInteger}, on the storages that implement it. */
    private static final ClassValue<Optional<Method>> BIG_INSERT = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            try {
                Class<?> api = Class.forName("cn.dancingsnow.neoecoae.api.storage.ECOBigIntegerStorage", false,
                        type.getClassLoader());
                if (!api.isAssignableFrom(type))
                    return Optional.empty();
                Method m = api.getMethod("insertBigInteger", AEKey.class, BigInteger.class, Actionable.class, IActionSource.class);
                m.trySetAccessible();
                return Optional.of(m);
            } catch (ReflectiveOperationException | LinkageError e) {
                return Optional.empty();
            }
        }
    };

    @Override
    public @Nullable IBigStorage adapt(Object storage) {
        return storage instanceof MountedView view ? new Mounted(view) : null;
    }

    private static final class Mounted extends ExactStorage {
        private final MountedView owner;
        private @Nullable MEStorage listedOf;
        private Set<AEKey> saturated = Set.of();
        private long listedAt;

        private Mounted(MountedView owner) {
            this.owner = owner;
        }

        private Set<AEKey> saturated() {
            MEStorage mounted = owner.twinstarCompat$mounted();
            if (mounted == null || EXTRACT.get(mounted.getClass()).isEmpty())
                return Set.of();
            long now = System.nanoTime();
            if (mounted != listedOf || now - listedAt > LISTING_NANOS) {
                saturated = Saturated.keys(mounted);
                listedOf = mounted;
                listedAt = now;
            }
            return saturated;
        }

        private BigInteger take(AEKey key, BigInteger amount, Actionable mode) {
            MEStorage mounted = owner.twinstarCompat$mounted();
            if (mounted == null)
                return BigInteger.ZERO;
            try {
                Method m = EXTRACT.get(mounted.getClass()).orElse(null);
                return m == null ? BigInteger.ZERO
                        : (BigInteger) m.invoke(mounted, key, amount, mode, IActionSource.empty());
            } catch (ReflectiveOperationException e) {
                return BigInteger.ZERO;
            }
        }

        @Override
        public boolean isEndless(AEKey key) {
            return saturated().contains(key) && take(key, PROBE, Actionable.SIMULATE).equals(PROBE);
        }

        /** The exact amount of a key that is past a long; zero for any other, and for an endless one. */
        @Override
        public BigInteger getAmount(AEKey key) {
            if (!saturated().contains(key))
                return BigInteger.ZERO;
            BigInteger all = take(key, PROBE, Actionable.SIMULATE);
            return all.equals(PROBE) ? BigInteger.ZERO : all;
        }

        @Override
        public BigInteger extractBig(AEKey key, BigInteger amount, boolean simulate) {
            if (amount.signum() <= 0 || getAmount(key).signum() == 0)
                return BigInteger.ZERO;
            return take(key, amount, simulate ? Actionable.SIMULATE : Actionable.MODULATE);
        }

        /**
         * Puts an amount past a long in through the storage's own big insert (Neo ECO's bulk and endless cells have one), which
         * keeps it exact. Any other mounted storage, and one that is not a cell, answers 0: the engine then puts it in AE2's way,
         * one long at a time, with AE2's priorities and partitions.
         */
        @Override
        public BigInteger insertBig(AEKey key, BigInteger amount, boolean simulate) {
            MEStorage mounted = owner.twinstarCompat$mounted();
            Method insert = mounted == null ? null : BIG_INSERT.get(mounted.getClass()).orElse(null);
            if (insert == null || amount.signum() <= 0)
                return BigInteger.ZERO;
            // Neo ECO sends the exact amounts to the terminal in at most 4096 bytes each; a storage that holds more crashes the
            // server whenever a terminal of that network is open. So never fill one past that, whatever the amount asked.
            amount = amount.min(ECO_LIMIT.subtract(getAmount(key)));
            if (amount.signum() <= 0)
                return BigInteger.ZERO;
            try {
                BigInteger done = (BigInteger) insert.invoke(mounted, key, amount,
                        simulate ? Actionable.SIMULATE : Actionable.MODULATE, IActionSource.empty());
                return done.signum() < 0 ? BigInteger.ZERO : done.min(amount);
            } catch (ReflectiveOperationException | RuntimeException e) {
                return BigInteger.ZERO;
            }
        }

        @Override
        public void forEachStored(BiConsumer<AEKey, BigInteger> action) {
            for (AEKey key : saturated()) {
                BigInteger amount = getAmount(key);
                if (amount.signum() > 0)
                    action.accept(key, amount);
            }
        }
    }
}
