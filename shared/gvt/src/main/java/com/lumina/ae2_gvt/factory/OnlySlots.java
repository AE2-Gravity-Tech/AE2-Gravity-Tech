package com.lumina.ae2_gvt.factory;

import com.lumina.bridge.content.Player;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/** Slots for certain items only, so many in each. */
public final class OnlySlots implements ItemSlots {
    private final Key[] keys;
    private final int[] counts;
    private final int limit;
    private final Predicate<Key> takes;
    private final Runnable changed;

    public OnlySlots(int size, int limit, Predicate<Key> takes, Runnable changed) {
        keys = new Key[size];
        counts = new int[size];
        this.limit = limit;
        this.takes = takes;
        this.changed = changed;
    }

    /** In all slots. */
    public int total() {
        int n = 0;
        for (int count : counts)
            n += count;
        return n;
    }

    /** As with AE2's machines when settings are copied: so many of its cards, out of the player's own slots; those too many go back there. */
    public void setTotal(Key card, int wanted, Player player) {
        wanted = Math.max(0, Math.min(size() * limit, wanted));
        if (wanted > total())
            insert(card, player.fetch(card, wanted - total()), false);
        for (int i = size() - 1; i >= 0; i--)
            while (total() > wanted && count(i) > 0 && player.store(card, 1) == 1)
                extract(i, 1, false);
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
        return limit;
    }

    @Override
    public boolean accepts(int slot) {
        return true;        // nothing else gets in
    }

    @Override
    public boolean takes(int slot, Key key) {
        return takes.test(key);
    }

    @Override
    public int insert(int slot, Key key, int amount, boolean simulate) {
        if (keys[slot] != null ? !keys[slot].equals(key) : !takes.test(key))
            return 0;
        int in = Math.min(amount, limit - counts[slot]);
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
        int in = 0;
        for (int i = 0; i < keys.length && in < amount; i++)
            in += insert(i, key, amount - in, simulate);
        return in;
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
