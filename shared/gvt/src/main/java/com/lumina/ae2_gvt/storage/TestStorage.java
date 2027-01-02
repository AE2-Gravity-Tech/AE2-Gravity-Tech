package com.lumina.ae2_gvt.storage;

import com.lumina.ae2_gvt.hub.Hub;
import com.lumina.ae2_gvt.material.Materials;
import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.data.DataList;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.IBigStorage;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * For tests: any number of kinds of things, any amount of each. A terminal shows it as it does a drive, up to the largest long; the engine reads and moves the exact
 * amounts. Broken, its item keeps all of it, and placing that puts it back.
 */
final class TestStorage implements Machine {
    static final String ID = "big_storage";
    private static final String CONTENTS = "twinstar_contents", KEY = "key", AMOUNT = "amount";
    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);

    private final Site site;
    private final Map<Key, BigInteger> amounts = new LinkedHashMap<>();

    TestStorage(Site site) {
        this.site = site;
    }

    @Override
    public void started() {
        site.node(new NetworkNode.Spec(true, false, false, new NetworkNode.Source(new Heap(), false)));
    }

    private final class Heap implements Contents, IBigStorage {
        @Override
        public boolean isEndless(Key key) {
            return false;
        }

        @Override
        public void forEach(BiConsumer<Key, Long> each) {
            amounts.forEach((key, n) -> each.accept(key, n.min(LONG_MAX).longValue()));
        }

        @Override
        public long insert(Key key, long amount, boolean simulate) {
            return insertBig(key, BigInteger.valueOf(amount), simulate).longValue();
        }

        @Override
        public long extract(Key key, long amount, boolean simulate) {
            return extractBig(key, BigInteger.valueOf(amount), simulate).longValue();
        }

        @Override
        public BigInteger getAmount(Key key) {
            return amounts.getOrDefault(key, BigInteger.ZERO);
        }

        @Override
        public BigInteger insertBig(Key key, BigInteger amount, boolean simulate) {
            if (amount.signum() <= 0)
                return BigInteger.ZERO;
            if (!simulate) {
                amounts.merge(key, amount, BigInteger::add);
                site.changed();
            }
            return amount;
        }

        @Override
        public BigInteger extractBig(Key key, BigInteger amount, boolean simulate) {
            BigInteger take = getAmount(key).min(amount.max(BigInteger.ZERO));
            if (!simulate && take.signum() > 0) {
                amounts.computeIfPresent(key, (k, n) -> n.equals(take) ? null : n.subtract(take));
                site.changed();
            }
            return take;
        }

        @Override
        public void forEachStored(BiConsumer<Key, BigInteger> action) {
            amounts.forEach(action);
        }
    }

    // ── saving ──

    @Override
    public void load(Data saved) {
        amounts.clear();
        for (Data each : saved.getList(CONTENTS)) {
            Key key = Hub.items.read(each.getData(KEY));
            if (key != null && each.getString(AMOUNT).matches("[0-9]+"))
                amounts.put(key, new BigInteger(each.getString(AMOUNT)));
        }
    }

    @Override
    public void save(Data out) {
        DataList all = new DataList();
        amounts.forEach((key, n) -> all.add(new Data().put(KEY, Hub.items.write(key)).putString(AMOUNT, n.toString())));
        out.put(CONTENTS, all);
    }

    @Override
    public void broken(BiConsumer<Key, Long> drops) {
        Key item = Hub.items.named(Materials.full(ID));
        Data kept = new Data();
        save(kept);
        drops.accept(amounts.isEmpty() ? item : Hub.items.with(item, kept), 1L);
    }

    @Override
    public void placed(Data item) {
        load(item);
        site.changed();
    }
}
