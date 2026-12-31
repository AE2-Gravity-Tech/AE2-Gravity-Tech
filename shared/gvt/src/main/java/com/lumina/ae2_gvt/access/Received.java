package com.lumina.ae2_gvt.access;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.FluidTanks;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/** What machines and pipes put into an interface, until a job or the network takes it: nine stacks and three tanks. */
final class Received implements ItemSlots {
    private static final int SLOTS = 9, TANKS = 3, TANK = 16_000, STACK = 64;

    private final Runnable changed;
    /** the tanks behind the slots */
    private final @Nullable Key[] keys = new Key[SLOTS + TANKS];
    private final int[] counts = new int[SLOTS + TANKS];

    Received(Runnable changed) {
        this.changed = changed;
    }

    boolean isEmpty() {
        for (int n : counts)
            if (n > 0)
                return false;
        return true;
    }

    private int put(int at, Key key, int amount, int most, boolean simulate) {
        if (amount <= 0 || counts[at] > 0 && !key.equals(keys[at]))
            return 0;
        int in = Math.min(amount, most - counts[at]);
        if (in <= 0)
            return 0;
        if (!simulate) {
            keys[at] = key;
            counts[at] += in;
            changed.run();
        }
        return in;
    }

    private int get(int at, int amount, boolean simulate) {
        int out = Math.max(0, Math.min(amount, counts[at]));
        if (out > 0 && !simulate) {
            counts[at] -= out;
            if (counts[at] == 0)
                keys[at] = null;
            changed.run();
        }
        return out;
    }

    /** All of it. */
    void take(BiConsumer<Key, Long> taken) {
        for (int i = 0; i < counts.length; i++) {
            Key key = keys[i];
            int got = get(i, counts[i], false);
            if (got > 0)
                taken.accept(key, (long) got);
        }
    }

    /** As far as that takes it. */
    void moveTo(Contents to) {
        for (int i = 0; i < counts.length; i++)
            if (counts[i] > 0)
                get(i, (int) to.insert(keys[i], counts[i], false), false);
    }

    // ── items ──

    @Override
    public int size() {
        return SLOTS;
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
        return keys[slot] == null ? STACK : keys[slot].stackLimit();
    }

    @Override
    public boolean accepts(int slot) {
        return true;
    }

    @Override
    public int insert(int slot, Key key, int amount, boolean simulate) {
        return key.kind() != Key.Kind.ITEM ? 0 : put(slot, key, amount, key.stackLimit(), simulate);
    }

    @Override
    public int insert(Key key, int amount, boolean simulate) {
        int in = 0;
        for (boolean empty : new boolean[]{false, true})
            for (int i = 0; i < SLOTS && in < amount; i++)
                if (empty == (counts[i] == 0))
                    in += insert(i, key, amount - in, simulate);
        return in;
    }

    @Override
    public int extract(int slot, int amount, boolean simulate) {
        return get(slot, amount, simulate);
    }

    @Override
    public Object source() {
        return this;
    }

    // ── fluids ──

    final FluidTanks tanks = new FluidTanks() {
        @Override
        public int size() {
            return TANKS;
        }

        @Override
        public @Nullable Key key(int tank) {
            return keys[SLOTS + tank];
        }

        @Override
        public int amount(int tank) {
            return counts[SLOTS + tank];
        }

        @Override
        public boolean accepts(int tank) {
            return true;
        }

        /** One tank for each fluid. */
        @Override
        public int fill(Key key, int amount, boolean simulate) {
            if (key.kind() != Key.Kind.FLUID)
                return 0;
            int free = -1;
            for (int i = SLOTS; i < SLOTS + TANKS; i++) {
                if (counts[i] > 0 && key.equals(keys[i]))
                    return put(i, key, amount, TANK, simulate);
                if (counts[i] == 0 && free < 0)
                    free = i;
            }
            return free < 0 ? 0 : put(free, key, amount, TANK, simulate);
        }

        @Override
        public int drain(Key key, int amount, boolean simulate) {
            for (int i = SLOTS; i < SLOTS + TANKS; i++)
                if (counts[i] > 0 && key.equals(keys[i]))
                    return get(i, amount, simulate);
            return 0;
        }

        @Override
        public Object source() {
            return Received.this;
        }
    };

    // ── saving ──

    DataList save() {
        DataList out = new DataList();
        for (int i = 0; i < counts.length; i++)
            if (counts[i] > 0)
                out.add(new Data().putInt("at", i).putInt("count", counts[i]).put("what", Access.items.write(keys[i])));
        return out;
    }

    void load(DataList saved) {
        for (int i = 0; i < counts.length; i++) {
            keys[i] = null;
            counts[i] = 0;
        }
        for (Data each : saved) {
            Key key = Access.items.read(each.getData("what"));
            int at = each.getInt("at");
            if (key != null && at >= 0 && at < counts.length) {
                keys[at] = key;
                counts[at] = each.getInt("count");
            }
        }
    }
}
