package com.lumina.ae2_gvt.storage;

import com.lumina.bridge.content.Cell;
import com.lumina.bridge.key.Key;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** As AE2's creative cell: it gives some things without end and swallows any of them. It holds nothing, so there is nothing to save. */
record EndlessCell(Supplier<List<Key>> what) implements Cell, Cell.Open {
    @Override
    public double drain() {
        return 0;
    }

    @Override
    public Open open(Held held) {
        return this;
    }

    @Override
    public List<Key> gives() {
        return what.get();
    }

    @Override
    public State state() {
        return State.SOME;
    }

    @Override
    public boolean isEndless(Key key) {
        return what.get().contains(key);
    }

    @Override
    public void forEach(BiConsumer<Key, Long> each) {
        what.get().forEach(key -> each.accept(key, Long.MAX_VALUE));
    }

    @Override
    public long insert(Key key, long amount, boolean simulate) {
        return isEndless(key) ? Math.max(0, amount) : 0;
    }

    @Override
    public long extract(Key key, long amount, boolean simulate) {
        return insert(key, amount, simulate);
    }
}
