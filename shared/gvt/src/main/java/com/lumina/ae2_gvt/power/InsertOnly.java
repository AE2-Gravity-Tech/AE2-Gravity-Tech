package com.lumina.ae2_gvt.power;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

/** Slots that hoppers and pipes may only fill. */
record InsertOnly(ItemSlots of) implements ItemSlots {
    @Override
    public int size() {
        return of.size();
    }

    @Override
    public @Nullable Key key(int slot) {
        return of.key(slot);
    }

    @Override
    public int count(int slot) {
        return of.count(slot);
    }

    @Override
    public int limit(int slot) {
        return of.limit(slot);
    }

    @Override
    public boolean accepts(int slot) {
        return of.accepts(slot);
    }

    @Override
    public boolean takes(int slot, Key key) {
        return of.takes(slot, key);
    }

    @Override
    public int insert(int slot, Key key, int amount, boolean simulate) {
        return of.insert(slot, key, amount, simulate);
    }

    @Override
    public int insert(Key key, int amount, boolean simulate) {
        return of.insert(key, amount, simulate);
    }

    @Override
    public int extract(int slot, int amount, boolean simulate) {
        return 0;
    }

    @Override
    public void set(int slot, @Nullable Key key, int count) {
        of.set(slot, key, count);
    }

    @Override
    public Object source() {
        return of.source();
    }
}
