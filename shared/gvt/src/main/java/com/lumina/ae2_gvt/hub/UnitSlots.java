package com.lumina.ae2_gvt.hub;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

/** The controller's two unit slots: black hole, white hole. Each holds one stack of one tier. */
final class UnitSlots implements ItemSlots {
    static final int BLACK = 0, WHITE = 1, LIMIT = 64;
    private static final String[] NAMES = {"black", "white"};

    private final Key[] keys = new Key[2];
    private final int[] counts = new int[2];
    private final Runnable changed;

    UnitSlots(Runnable changed) {
        this.changed = changed;
    }

    @Override
    public boolean takes(int slot, Key key) {
        return (slot == BLACK ? Hub.craftingTier(key) : Hub.computingTier(key)) >= 0;
    }

    void load(Data saved) {
        for (int i = 0; i < keys.length; i++) {
            Data in = saved.getData(NAMES[i]);
            keys[i] = in.contains("item") ? Hub.items.read(in.getData("item")) : null;
            counts[i] = keys[i] == null ? 0 : in.getInt("count");
        }
    }

    void save(Data out) {
        for (int i = 0; i < keys.length; i++)
            if (keys[i] != null)
                out.put(NAMES[i], new Data().put("item", Hub.items.write(keys[i])).putInt("count", counts[i]));
    }

    /** One of the two by itself. */
    ItemSlots only(int slot) {
        return new Part(this, slot, 1);
    }

    @Override
    public int size() {
        return keys.length;
    }

    @Override
    public @Nullable Key key(int slot) {
        return keys[slot];
    }

    @Override
    public int count(int slot) {
        return counts[slot];
    }

    @Override
    public int limit(int slot) {
        return LIMIT;
    }

    @Override
    public boolean accepts(int slot) {
        return true;        // nothing else gets in
    }

    @Override
    public int insert(int slot, Key key, int amount, boolean simulate) {
        if (keys[slot] != null ? !keys[slot].equals(key) : !takes(slot, key))
            return 0;
        int in = Math.min(amount, LIMIT - counts[slot]);
        if (in <= 0)
            return 0;
        if (!simulate) {
            keys[slot] = key;
            counts[slot] += in;
            changed.run();
        }
        return in;
    }

    @Override
    public int insert(Key key, int amount, boolean simulate) {
        return insert(takes(BLACK, key) ? BLACK : WHITE, key, amount, simulate);
    }

    @Override
    public int extract(int slot, int amount, boolean simulate) {
        int out = Math.min(amount, counts[slot]);
        if (out <= 0)
            return 0;
        if (!simulate) {
            counts[slot] -= out;
            if (counts[slot] == 0)
                keys[slot] = null;
            changed.run();
        }
        return out;
    }

    @Override
    public Object source() {
        return this;
    }
}
