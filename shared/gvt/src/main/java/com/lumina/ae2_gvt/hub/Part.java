package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

/** Some slots of others, from {@code first} on. */
record Part(ItemSlots all, int first, int size) implements ItemSlots {
    @Override
    public @Nullable Key key(int slot) {
        return all.key(first + slot);
    }

    @Override
    public int count(int slot) {
        return all.count(first + slot);
    }

    @Override
    public int limit(int slot) {
        return all.limit(first + slot);
    }

    @Override
    public boolean accepts(int slot) {
        return all.accepts(first + slot);
    }

    @Override
    public boolean takes(int slot, Key key) {
        return all.takes(first + slot, key);
    }

    @Override
    public int insert(int slot, Key key, int amount, boolean simulate) {
        return all.insert(first + slot, key, amount, simulate);
    }

    @Override
    public int insert(Key key, int amount, boolean simulate) {
        int in = 0;
        for (int i = 0; i < size && in < amount; i++)
            in += insert(i, key, amount - in, simulate);
        return in;
    }

    @Override
    public int extract(int slot, int amount, boolean simulate) {
        return all.extract(first + slot, amount, simulate);
    }

    @Override
    public Object source() {
        return all.source();
    }
}
