package com.lumina.twinstar.algorithm.model;

import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;

/**
 * Sparse id → amount (missing list, a job's inventory, ...). Zero entries are removed. Iteration is
 * in ascending id order so the same input always gives the same output.
 */
public final class AmountMap {
    private static final int[] EMPTY_KEYS = new int[0];
    private TreeMap<Integer, Amount> map;
    private int singleKey;
    private Amount single = Amount.ZERO;

    public AmountMap() {
        this(false);
    }

    private AmountMap(boolean inline) {
        if (!inline)
            map = new TreeMap<>();
    }

    /** A return ledger typically alternates between zero and one key every tick.
     * Keep that entry inline until two keys coexist or a live entry view is requested. */
    public static AmountMap forReturns() {
        return new AmountMap(true);
    }

    private TreeMap<Integer, Amount> tree() {
        if (map == null) {
            map = new TreeMap<>();
            if (!single.isZero()) {
                map.put(singleKey, single);
                single = Amount.ZERO;
            }
        }
        return map;
    }

    /** Java memory of the inline entry or the sorted map (see {@link Mem}). */
    public long memoryBytes() {
        if (map == null)
            return Mem.obj(12) + single.memoryBytes();
        long b = Mem.obj(12) + Mem.treeMap(map.size());
        for (Map.Entry<Integer, Amount> e : map.entrySet())
            b += Mem.boxedInt(e.getKey()) + e.getValue().memoryBytes();
        return b;
    }

    /** Sets the bit of every id in the map (kinds of items, counted without allocating a key array). */
    public void markKeys(java.util.BitSet into) {
        if (map == null) {
            if (!single.isZero())
                into.set(singleKey);
            return;
        }
        for (Integer k : map.keySet())
            into.set(k);
    }

    public Amount get(int id) {
        if (map == null)
            return singleKey == id ? single : Amount.ZERO;
        return map.getOrDefault(id, Amount.ZERO);
    }

    public void set(int id, Amount v) {
        if (map == null) {
            if (single.isZero() || singleKey == id) {
                singleKey = id;
                single = v;
                return;
            }
            if (v.isZero())
                return;
            tree();
        }
        if (v.isZero())
            map.remove(id);
        else
            map.put(id, v);
    }

    public void add(int id, Amount v) {
        if (!v.isZero())
            set(id, get(id).add(v));
    }

    public void sub(int id, Amount v) {
        if (!v.isZero())
            set(id, get(id).sub(v));
    }

    /** Deduct a positive machine input if present, without boxing its amount on the long path. */
    public boolean trySubtract(int id, long amount) {
        Amount have = get(id);
        if (amount <= 0 || have.signum() <= 0)
            return false;
        if (have.isBig())
            set(id, have.sub(Amount.of(amount)));
        else if (have.longValue() >= amount)
            set(id, Amount.of(have.longValue() - amount));
        else
            return false;
        return true;
    }

    public Amount remove(int id) {
        if (map == null) {
            Amount old = get(id);
            if (singleKey == id)
                single = Amount.ZERO;
            return old;
        }
        Amount v = map.remove(id);
        return v == null ? Amount.ZERO : v;
    }

    public boolean contains(int id) {
        return map == null ? singleKey == id && !single.isZero() : map.containsKey(id);
    }

    public boolean isEmpty() {
        return map == null ? single.isZero() : map.isEmpty();
    }

    public int size() {
        return map != null ? map.size() : single.isZero() ? 0 : 1;
    }

    public int[] keys() {
        if (map == null)
            return single.isZero() ? EMPTY_KEYS : new int[]{singleKey};
        if (map.isEmpty())
            return EMPTY_KEYS;
        int[] keys = new int[map.size()];
        int i = 0;
        for (int key : map.keySet())
            keys[i++] = key;
        return keys;
    }

    public void forEach(BiConsumer<Integer, Amount> action) {
        if (map != null)
            map.forEach(action);
        else if (!single.isZero())
            action.accept(singleKey, single);
    }

    public Iterable<Map.Entry<Integer, Amount>> entries() {
        return tree().entrySet();
    }

    public Amount total() {
        if (map == null)
            return single;
        Amount t = Amount.ZERO;
        for (Amount v : map.values())
            t = t.add(v);
        return t;
    }

    public AmountMap copy() {
        AmountMap r = new AmountMap();
        if (map == null)
            r.set(singleKey, single);
        else
            r.map.putAll(map);
        return r;
    }

    public void clear() {
        if (map != null)
            map.clear();
        else
            single = Amount.ZERO;
    }

    @Override
    public String toString() {
        if (map != null)
            return map.toString();
        return single.isZero() ? "{}" : "{" + singleKey + "=" + single + "}";
    }
}
