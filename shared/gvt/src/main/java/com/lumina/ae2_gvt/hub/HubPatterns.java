package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The encoded patterns in the controller, without gaps: one that is taken out lets the ones after it move up. */
final class HubPatterns {
    static final int MOST = 50_000;

    private final List<Key> stored = new ArrayList<>();
    private final Runnable changed;

    HubPatterns(Runnable changed) {
        this.changed = changed;
    }

    List<Key> all() {
        return Collections.unmodifiableList(stored);
    }

    void load(DataList saved) {
        stored.clear();
        for (int i = 0; i < saved.size() && stored.size() < MOST; i++) {
            Key key = Hub.items.read(saved.getData(i));
            if (key != null)
                stored.add(key);
        }
    }

    DataList save() {
        DataList out = new DataList();
        for (Key key : stored)
            out.add(Hub.items.write(key));
        return out;
    }

    /** So many of them, from {@code first} on, as slots of one each. */
    ItemSlots window(int first, int size) {
        return new Part(slots, first, size);
    }

    /** All, for a player: one put into a slot that has one goes before it, one put in further back goes to the end. */
    private final ItemSlots slots = new ItemSlots() {
        @Override
        public int size() {
            return MOST;
        }

        @Override
        public @Nullable Key key(int slot) {
            return slot < stored.size() ? stored.get(slot) : null;
        }

        @Override
        public int count(int slot) {
            return slot < stored.size() ? 1 : 0;
        }

        @Override
        public int limit(int slot) {
            return 1;
        }

        @Override
        public boolean accepts(int slot) {
            return true;
        }

        @Override
        public int insert(int slot, Key key, int amount, boolean simulate) {
            if (amount <= 0 || stored.size() >= MOST || !Hub.items.isPattern(key))
                return 0;
            if (!simulate) {
                stored.add(Math.min(slot, stored.size()), key);
                changed.run();
            }
            return 1;
        }

        @Override
        public int insert(Key key, int amount, boolean simulate) {
            return insert(stored.size(), key, amount, simulate);
        }

        @Override
        public int extract(int slot, int amount, boolean simulate) {
            if (amount <= 0 || slot >= stored.size())
                return 0;
            if (!simulate) {
                stored.remove(slot);
                changed.run();
            }
            return 1;
        }

        @Override
        public Object source() {
            return HubPatterns.this;
        }
    };

    /** For hoppers and pipes: one slot that is always the next free one; nothing can be pulled out. */
    final ItemSlots hopper = new ItemSlots() {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public @Nullable Key key(int slot) {
            return null;
        }

        @Override
        public int count(int slot) {
            return 0;
        }

        @Override
        public int limit(int slot) {
            return 1;
        }

        @Override
        public boolean accepts(int slot) {
            return true;
        }

        @Override
        public int insert(int slot, Key key, int amount, boolean simulate) {
            if (amount <= 0 || stored.size() >= MOST || !Hub.items.isPattern(key))
                return 0;
            if (!simulate) {
                stored.add(key);
                changed.run();
            }
            return 1;
        }

        @Override
        public int insert(Key key, int amount, boolean simulate) {
            return insert(0, key, amount, simulate);
        }

        @Override
        public int extract(int slot, int amount, boolean simulate) {
            return 0;
        }

        @Override
        public Object source() {
            return HubPatterns.this;
        }
    };
}
