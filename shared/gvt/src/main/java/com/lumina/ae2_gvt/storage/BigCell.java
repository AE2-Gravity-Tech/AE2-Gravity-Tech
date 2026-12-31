package com.lumina.ae2_gvt.storage;

import com.lumina.ae2_gvt.Settings;
import com.lumina.bridge.content.Cell;
import com.lumina.bridge.content.Text;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.IBigStorage;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * The black hole storage disk: anything, without limit. It may hold more than an item can carry, so the item has only a number, and the world has a file for it
 * ({@link Disks}). And the recovery disk, which only gives.
 */
final class BigCell implements Cell {
    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);
    /** On the item: its file. */
    static final String DISK = "disk";

    private final String id;
    private final boolean recovery;

    BigCell(String id, boolean recovery) {
        this.id = id;
        this.recovery = recovery;
    }

    @Override
    public double drain() {
        return Settings.BLACK_HOLE_DISK_DRAIN.real();
    }

    @Override
    public boolean poursOut() {
        return recovery;
    }

    @Override
    public List<Text> hint() {
        return List.of(Text.of("item.ae2_gvt." + id + ".tooltip"));
    }

    @Override
    public @Nullable Open open(Held held) {
        String name = held.data().getString(DISK);
        if (name.isEmpty()) {
            if (!Disks.isOpen())
                return null;
            name = UUID.randomUUID().toString();
            Data data = held.data();
            held.remember(data.putString(DISK, name));
        }
        Disks.Disk disk = Disks.of(name);
        return disk == null ? null : new Inside(held, disk);
    }

    private final class Inside implements Open, IBigStorage {
        private final Held held;
        private final Disks.Disk disk;

        Inside(Held held, Disks.Disk disk) {
            this.held = held;
            this.disk = disk;
        }

        @Override
        public IBigStorage exact() {
            return this;
        }

        @Override
        public State state() {
            return disk.amounts.isEmpty() ? State.EMPTY : State.SOME;
        }

        @Override
        public boolean isEndless(Key key) {
            return false;
        }

        private void changed() {
            Disks.changed(disk);
            held.changed();
        }

        /** Not into itself, nor any other: what they hold would be out of reach. */
        private boolean isDisk(Key key) {
            return key.kind() == Key.Kind.ITEM && (key.sameVariety(Storage.item(Storage.BLACK_HOLE_DISK)) || key.sameVariety(Storage.item(Storage.RECOVERY_DISK)));
        }

        @Override
        public BigInteger getAmount(Key key) {
            return disk.amounts.getOrDefault(key, BigInteger.ZERO);
        }

        @Override
        public BigInteger insertBig(Key key, BigInteger amount, boolean simulate) {
            if (recovery || amount.signum() <= 0 || isDisk(key))
                return BigInteger.ZERO;
            if (!simulate) {
                disk.amounts.merge(key, amount, BigInteger::add);
                changed();
            }
            return amount;
        }

        @Override
        public BigInteger extractBig(Key key, BigInteger amount, boolean simulate) {
            BigInteger there = getAmount(key), out = there.min(amount.max(BigInteger.ZERO));
            if (!simulate && out.signum() > 0) {
                BigInteger left = there.subtract(out);
                if (left.signum() == 0)
                    disk.amounts.remove(key);
                else
                    disk.amounts.put(key, left);
                changed();
            }
            return out;
        }

        @Override
        public void forEachStored(BiConsumer<Key, BigInteger> action) {
            disk.amounts.forEach(action);
        }

        // ── for AE2, which counts in longs ──

        @Override
        public void forEach(BiConsumer<Key, Long> each) {
            disk.amounts.forEach((key, amount) -> each.accept(key, amount.min(LONG_MAX).longValue()));
        }

        @Override
        public long insert(Key key, long amount, boolean simulate) {
            return insertBig(key, BigInteger.valueOf(amount), simulate).longValue();
        }

        @Override
        public long extract(Key key, long amount, boolean simulate) {
            return extractBig(key, BigInteger.valueOf(amount), simulate).longValue();
        }
    }
}
