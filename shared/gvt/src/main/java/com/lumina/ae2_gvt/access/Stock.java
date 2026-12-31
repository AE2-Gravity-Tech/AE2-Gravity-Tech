package com.lumina.ae2_gvt.access;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.MachineStorage;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What an interface keeps in one machine: up to nine things, each with how much of it. */
final class Stock {
    static final int SLOTS = 9;
    private final @Nullable Key[] keys = new Key[SLOTS];
    private final long[] amounts = new long[SLOTS];

    @Nullable Key key(int slot) {
        return keys[slot];
    }

    long amount(int slot) {
        return amounts[slot];
    }

    /** None of it, or nothing, clears the slot. */
    void set(int slot, @Nullable Key key, long amount) {
        boolean none = key == null || amount <= 0;
        keys[slot] = none ? null : key;
        amounts[slot] = none ? 0 : Math.min(Integer.MAX_VALUE, amount);
    }

    Set<Key> keys() {
        Set<Key> out = new HashSet<>();
        for (Key key : keys)
            if (key != null)
                out.add(key);
        return out;
    }

    /** How much there is to be of each. */
    Map<Key, Long> wanted() {
        Map<Key, Long> want = new LinkedHashMap<>();
        for (int i = 0; i < SLOTS; i++)
            if (keys[i] != null)
                want.merge(keys[i], amounts[i], Long::sum);
        return want;
    }

    /**
     * Fills the machine up from the network, through that side; with no side where the machine shows nothing there.
     *
     * @param used told what went in
     */
    void topUp(MachineStorage storage, Pos machine, Face face, Contents network, java.util.function.BiConsumer<Key, Long> used) {
        wanted().forEach((key, amount) -> {
            long missing = amount - storage.count(machine, key::equals);
            if (missing <= 0)
                return;
            List<@Nullable Face> at = Collections.singletonList(storage.opens(machine, face, key) ? face : null);
            long there = network.extract(key, missing, true);
            long fits = there <= 0 ? 0 : storage.room(machine, at, key, there);
            long taken = fits <= 0 ? 0 : network.extract(key, fits, false);
            long in = taken <= 0 ? 0 : storage.insert(machine, at, key, taken);
            used.accept(key, in);
            if (in < taken)
                network.insert(key, taken - in, false);
        });
    }

    DataList save() {
        DataList out = new DataList();
        for (int i = 0; i < SLOTS; i++)
            if (keys[i] != null)
                out.add(new Data().putInt("slot", i).putLong("amount", amounts[i]).put("what", Access.items.write(keys[i])));
        return out;
    }

    void load(DataList saved) {
        for (Data each : saved)
            if (each.getInt("slot") >= 0 && each.getInt("slot") < SLOTS)
                set(each.getInt("slot"), Access.items.read(each.getData("what")), each.getLong("amount"));
    }
}
