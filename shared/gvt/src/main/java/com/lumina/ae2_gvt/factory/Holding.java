package com.lumina.ae2_gvt.factory;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/** Slots that hold far more than a stack of anything a network has: items, or as many buckets. */
public final class Holding {
    /** What a slot holds, in items or buckets. */
    static final long MOST = 262_144;

    private final Key[] keys;
    private final long[] amounts;
    private final Runnable changed;

    public Holding(int size, Runnable changed) {
        keys = new Key[size];
        amounts = new long[size];
        this.changed = changed;
    }

    public int size() {
        return keys.length;
    }

    public @Nullable Key key(int slot) {
        return keys[slot];
    }

    public long amount(int slot) {
        return amounts[slot];
    }

    static long limit(Key key) {
        return MOST * key.amountPerUnit();
    }

    /** What there is of each in all slots together. */
    public Map<Key, Long> all() {
        Map<Key, Long> out = new LinkedHashMap<>();
        for (int i = 0; i < keys.length; i++)
            if (keys[i] != null)
                out.merge(keys[i], amounts[i], Long::sum);
        return out;
    }

    public boolean isEmpty() {
        for (Key key : keys)
            if (key != null)
                return false;
        return true;
    }

    /** Returns how much went in. */
    public long insert(int slot, Key key, long amount, boolean simulate) {
        if (keys[slot] != null && !keys[slot].equals(key))
            return 0;
        long in = Math.min(amount, limit(key) - amounts[slot]);
        if (in <= 0)
            return 0;
        if (!simulate) {
            keys[slot] = key;
            amounts[slot] += in;
            changed.run();
        }
        return in;
    }

    /** Into the slots that hold it already first. */
    public long insert(Key key, long amount, boolean simulate) {
        long in = 0;
        for (int pass = 0; pass < 2; pass++)
            for (int i = 0; i < keys.length && in < amount; i++)
                if (pass == 0 ? key.equals(keys[i]) : keys[i] == null)
                    in += insert(i, key, amount - in, simulate);
        return in;
    }

    /** The same things into the first slot that has them: pipes of old games fill a slot only up to a stack, and would take all slots for one thing. */
    void gather() {
        for (int from = keys.length - 1; from > 0; from--)
            for (int to = 0; to < from && keys[from] != null; to++)
                if (keys[from].equals(keys[to]))
                    extract(from, insert(to, keys[from], amounts[from], false), false);
    }

    /** Whether all of these go in together. */
    public boolean fits(Map<Key, Long> things) {
        int empty = 0;
        for (Key key : keys)
            if (key == null)
                empty++;
        for (Map.Entry<Key, Long> each : things.entrySet()) {
            long left = each.getValue(), limit = limit(each.getKey());
            for (int i = 0; i < keys.length; i++)
                if (each.getKey().equals(keys[i]))
                    left -= limit - amounts[i];
            for (; left > 0; left -= limit)
                if (empty-- <= 0)
                    return false;
        }
        return true;
    }

    public long extract(int slot, long amount, boolean simulate) {
        long out = Math.min(amount, amounts[slot]);
        if (out <= 0)
            return 0;
        if (!simulate) {
            amounts[slot] -= out;
            if (amounts[slot] == 0)
                keys[slot] = null;
            changed.run();
        }
        return out;
    }

    /** Out of any slots. */
    public void take(Key key, long amount) {
        for (int i = 0; i < keys.length && amount > 0; i++)
            if (key.equals(keys[i]))
                amount -= extract(i, amount, false);
    }

    void clear() {
        java.util.Arrays.fill(keys, null);
        java.util.Arrays.fill(amounts, 0);
    }

    DataList save() {
        DataList out = new DataList();
        for (int i = 0; i < keys.length; i++)
            if (keys[i] != null)
                out.add(new Data().putInt("slot", i).put("key", Hub.items.write(keys[i])).putLong("amount", amounts[i]));
        return out;
    }

    void load(DataList saved) {
        clear();
        for (Data each : saved) {
            int slot = each.getInt("slot");
            Key key = slot < 0 || slot >= keys.length ? null : Hub.items.read(each.getData("key"));
            if (key != null && each.getLong("amount") > 0) {
                keys[slot] = key;
                amounts[slot] = each.getLong("amount");
            }
        }
    }
}
