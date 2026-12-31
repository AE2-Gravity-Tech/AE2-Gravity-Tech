package com.lumina.ae2_gvt.hole;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.MachineStorage;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** What a hole has made of the things put into it and nobody has taken yet; any number of each. */
final class HoleOutput {
    /** Things of different kinds at once. */
    static final int KINDS = 9;

    private final List<Key> keys = new ArrayList<>();
    private final List<Long> counts = new ArrayList<>();
    private final Runnable changed;

    HoleOutput(Runnable changed) {
        this.changed = changed;
    }

    boolean isEmpty() {
        return keys.isEmpty();
    }

    boolean fits(Key key) {
        return keys.size() < KINDS || keys.contains(key);
    }

    void add(Key key, long count) {
        int at = keys.indexOf(key);
        if (at < 0) {
            keys.add(key);
            counts.add(count);
        } else {
            counts.set(at, counts.get(at) + count);
        }
        changed.run();
    }

    @Nullable Key key(int slot) {
        return slot < 0 || slot >= keys.size() ? null : keys.get(slot);
    }

    int count(int slot) {
        return slot < 0 || slot >= keys.size() ? 0 : (int) Math.min(Integer.MAX_VALUE, counts.get(slot));
    }

    int extract(int slot, int amount, boolean simulate) {
        int out = Math.min(amount, count(slot));
        if (out <= 0 || simulate)
            return Math.max(0, out);
        long left = counts.get(slot) - out;
        if (left > 0) {
            counts.set(slot, left);
        } else {
            keys.remove(slot);
            counts.remove(slot);
        }
        changed.run();
        return out;
    }

    /** What there is room for in a container beside it. */
    void pushInto(MachineStorage storage, Pos at, List<@Nullable Face> face) {
        for (int i = keys.size() - 1; i >= 0; i--) {
            long in = storage.insert(at, face, keys.get(i), counts.get(i));
            if (in > 0)
                extract(i, (int) Math.min(Integer.MAX_VALUE, in), false);
        }
    }

    void takeAll(BiConsumer<Key, Long> to) {
        for (int i = 0; i < keys.size(); i++)
            to.accept(keys.get(i), counts.get(i));
        keys.clear();
        counts.clear();
    }

    DataList save() {
        DataList out = new DataList();
        for (int i = 0; i < keys.size(); i++)
            out.add(new Data().put("what", Hub.items.write(keys.get(i))).putLong("count", counts.get(i)));
        return out;
    }

    void load(DataList saved) {
        keys.clear();
        counts.clear();
        for (Data each : saved) {
            Key key = Hub.items.read(each.getData("what"));
            if (key != null) {
                keys.add(key);
                counts.add(each.getLong("count"));
            }
        }
    }
}
