package com.lumina.bridge.port;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.key.PlainKeys;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One machine with an input, a slot that refuses more, a result slot that accepts nothing, and one that says it accepts but takes nothing. */
class ContainerStorageTest {
    private static final Pos AT = Pos.of(0, 0, 0);
    private static final Key ORE = PlainKeys.item("ore"), DUST = PlainKeys.item("dust"), SLAG = PlainKeys.item("slag");

    private final Key[] keys = new Key[3];
    private final int[] counts = new int[3];

    private final class Slots implements ItemSlots {
        private final int from, to;

        Slots(int from, int to) {
            this.from = from;
            this.to = to;
        }

        public int size() { return to - from; }
        public Key key(int s) { return counts[from + s] == 0 ? null : keys[from + s]; }
        public int count(int s) { return counts[from + s]; }
        public int limit(int s) { return 64; }
        /** 1 is a plain result slot; 2 is Mekanism's: valid, but nothing goes in */
        public boolean accepts(int s) { return from + s != 1; }

        public int insert(int s, Key key, int amount, boolean simulate) {
            if (from + s != 0 || counts[0] > 0 && !keys[0].equals(key))
                return 0;
            int n = Math.min(amount, 64 - counts[0]);
            if (!simulate && n > 0) {
                keys[0] = key;
                counts[0] += n;
            }
            return n;
        }

        public int insert(Key key, int amount, boolean simulate) { return from == 0 ? insert(0, key, amount, simulate) : 0; }

        public int extract(int s, int amount, boolean simulate) {
            int n = Math.min(amount, counts[from + s]);
            if (!simulate)
                counts[from + s] -= n;
            return n;
        }

        public Object source() { return this; }
    }

    private final ContainerStorage storage = new ContainerStorage(new Containers() {
        public ItemSlots items(Pos pos, Face face) { return new Slots(0, 3); }
        public FluidTanks fluids(Pos pos, Face face) { return null; }
        public Contents whole(Pos pos, Face face, Key key) { return null; }
        public List<Contents> others(Pos pos, Face face, boolean givesOnly) { return List.of(); }
        public void forget(Pos pos) { }
        public String nameOf(Pos pos) { return ""; }
    });

    private Map<Key, Long> outputs(Set<Key> keep, Set<Key> products) {
        Map<Key, Long> out = new HashMap<>();
        storage.extractOutputs(AT, Set.of(), keep, products, (k, n) -> out.merge(k, n, Long::sum));
        return out;
    }

    private void put(int slot, Key key, int count) {
        keys[slot] = key;
        counts[slot] = count;
    }

    @Test
    void takesBothKindsOfResultSlotsAndLeavesTheInput() {
        put(0, ORE, 10);
        put(1, DUST, 5);
        put(2, SLAG, 2);
        assertEquals(Map.of(DUST, 5L, SLAG, 2L), outputs(Set.of(), Set.of()));
        assertEquals(10, counts[0]);
    }

    @Test
    void whatTheRunsStillNeedStaysEvenWhereItLooksLikeAResult() {
        put(2, ORE, 1);
        assertEquals(Map.of(), outputs(Set.of(ORE), Set.of()));
    }

    @Test
    void aFullStackInAnInputIsAProductOnlyWhenTheRunsMakeIt() {
        put(0, DUST, 64);
        assertEquals(Map.of(), outputs(Set.of(), Set.of()));
        assertEquals(Map.of(DUST, 64L), outputs(Set.of(), Set.of(DUST)));
    }

    @Test
    void aSlotSeenFromEverySideIsCountedOnce() {
        put(0, ORE, 10);
        assertEquals(10, storage.count(AT, ORE::equals));
    }

    @Test
    void insertsWhatFits() {
        assertEquals(64, storage.room(AT, List.of(Face.UP, Face.DOWN), ORE, 100));
        assertEquals(64, storage.insert(AT, List.of(Face.UP, Face.DOWN), ORE, 100));
        assertTrue(storage.holdsAny(AT, Set.of(ORE)));
        assertFalse(storage.holdsAny(AT, Set.of(DUST)));
        assertEquals(30, storage.retrieve(AT, ORE, 30, (k, n) -> { }));
        assertEquals(34, counts[0]);
    }
}
