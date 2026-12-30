package com.lumina.ae2_gvt.assembly;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

/** Encoded patterns, one in a slot. */
final class PatternSlots implements ItemSlots {
    private final Key[] patterns;
    private final Runnable changed;

    PatternSlots(int size, Runnable changed) {
        patterns = new Key[size];
        this.changed = changed;
    }

    @Override
    public int size() {
        return patterns.length;
    }

    @Override
    public @Nullable Key key(int slot) {
        return patterns[slot];
    }

    @Override
    public int count(int slot) {
        return patterns[slot] == null ? 0 : 1;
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
    public boolean takes(int slot, Key key) {
        return Hub.items.isPattern(key);
    }

    @Override
    public int insert(int slot, Key key, int amount, boolean simulate) {
        if (amount <= 0 || patterns[slot] != null || !Hub.items.isPattern(key))
            return 0;
        if (!simulate) {
            patterns[slot] = key;
            changed.run();
        }
        return 1;
    }

    @Override
    public int insert(Key key, int amount, boolean simulate) {
        int in = 0;
        for (int i = 0; i < patterns.length && in < amount; i++)
            in += insert(i, key, amount - in, simulate);
        return in;
    }

    @Override
    public int extract(int slot, int amount, boolean simulate) {
        if (amount <= 0 || patterns[slot] == null)
            return 0;
        if (!simulate) {
            patterns[slot] = null;
            changed.run();
        }
        return 1;
    }

    @Override
    public Object source() {
        return this;
    }

    DataList save() {
        DataList out = new DataList();
        for (int i = 0; i < patterns.length; i++)
            if (patterns[i] != null)
                out.add(new Data().putInt("slot", i).put("key", Hub.items.write(patterns[i])));
        return out;
    }

    void load(DataList saved) {
        java.util.Arrays.fill(patterns, null);
        for (Data each : saved)
            if (each.getInt("slot") >= 0 && each.getInt("slot") < patterns.length)
                patterns[each.getInt("slot")] = Hub.items.read(each.getData("key"));
    }
}
